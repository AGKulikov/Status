/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.transfer;

import android.content.Context;
import dezz.status.widget.backup.BackupFiles;
import dezz.status.widget.backup.BackupJson;
import dezz.status.widget.backup.HelperBackupExport;
import dezz.status.widget.backup.HelperBackupInbox;
import dezz.status.widget.backup.NavigatorBackup;
import org.json.JSONObject;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/** Only the pinned, paired Helper has this grant. Files, Safari and BLE cannot use it. */
final class HelperBackupRoute implements LanHttpServer.Handler {
    private static final AtomicBoolean busy = new AtomicBoolean();
    private static final long MAX = BackupFiles.MAX_TOTAL_BYTES + 64L * 1024 * 1024;
    private final Context context;
    private final DrivePairing access;

    HelperBackupRoute(Context context, DrivePairing access) {
        this.context = context;
        this.access = access;
    }
    // Caller closes the listeners and stops their in-memory grants before
    // waiting. The persistent hashes must survive a service-mode round trip.
    static boolean drain(Context context, long timeoutMillis) throws IOException, InterruptedException {
        long end = System.nanoTime() + java.util.concurrent.TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
        while (!busy.compareAndSet(false, true)) {
            if (System.nanoTime() >= end) return false;
            Thread.sleep(25);
        }
        try {
            HelperBackupExport.discardStaging(context);
            return true;
        } finally { busy.set(false); }
    }

    static char[] password(String value) throws IOException {
        if (value == null || value.length() > 172) throw new IOException("Invalid password");
        byte[] bytes;
        try { bytes = Base64.getDecoder().decode(value); }
        catch (IllegalArgumentException invalid) { throw new IOException("Invalid password"); }
        try {
            if (bytes.length > 128 || !Base64.getEncoder().encodeToString(bytes).equals(value))
                throw new IOException("Invalid password");
            CharBuffer chars = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes));
            if (Character.codePointCount(chars, 0, chars.length()) < 8) throw new IOException("Short password");
            char[] password = new char[chars.remaining()];
            chars.get(password);
            if (chars.hasArray()) Arrays.fill(chars.array(), '\0');
            return password;
        } finally { Arrays.fill(bytes, (byte)0); }
    }
    private static void reply(OutputStream out, int status) throws IOException {
        LanHttpServer.respond(out,status,"application/json","{}");
    }

    @Override public void handle(LanHttpServer.Request r, OutputStream out) throws Exception {
        if (!access.backupAuthorized(r.token())) { reply(out,401); return; }
        if (!busy.compareAndSet(false,true)) { reply(out,429); return; }
        char[] key = null;
        boolean streaming = false;
        try {
            if (!access.backupAuthorized(r.token())) { reply(out,401); return; }
            boolean send = "/v1/backup".equals(r.path);
            String day = null;
            try {
                if (send) {
                    String body = r.text(1024);
                    BackupJson.validate(body);
                    JSONObject info = new JSONObject(body);
                    day = HelperBackupExport.validateDay(info.getString("day"));
                    key = password(info.getString("password"));
                } else {
                    key = password(r.headers.get("x-natro-password"));
                }
            } catch (Exception invalid) { reply(out,400); return; }
            if (!access.backupAuthorized(r.token())) { reply(out,401); return; }
            if (!send) {
                reply(out, receive(r,key));
                return;
            }
            try (HelperBackupExport export = HelperBackupExport.create(context, day, key);
                 InputStream source = new FileInputStream(export.archive)) {
                if (!access.backupAuthorized(r.token())) { reply(out,401); return; }
                streaming = true;
                LanHttpServer.header(out,200,"application/octet-stream",export.archive.length(),null,
                        "\r\nX-Natro-SHA256: " + export.sha256);
                transfer(r, source, out, export.archive.length());
                out.flush();
            }
        } catch (NavigatorBackup.Unavailable missing) {
            if (!streaming) reply(out,424);
        } catch (FileNotFoundException missing) {
            if (!streaming) reply(out,422);
        } catch (Exception unavailable) {
            // Never echo request headers, local paths, source values or passwords.
            if (!streaming) reply(out,503);
        } finally {
            if (key != null) Arrays.fill(key,'\0');
            busy.set(false);
        }
    }
    private int receive(LanHttpServer.Request r, char[] key) throws Exception {
        String hash = r.headers.get("x-natro-sha256");
        if (hash == null || !hash.matches("[a-f0-9]{64}") || r.length < 56) return 400;
        if (r.length > MAX) return 413;
        File dir = HelperBackupInbox.directory(context);
        File[] old = dir.listFiles();
        if (old != null) for (File file : old)
            if (file.lastModified() < System.currentTimeMillis()-600_000 && file.isFile()) file.delete();
        if (dir.getUsableSpace() < r.length + 16L*1024*1024) return 507;
        File archive = new File(dir, UUID.randomUUID()+".natrobackup");
        boolean offered = false;
        try {
            try (FileOutputStream file = new FileOutputStream(archive)) {
                transfer(r, r.body, file, r.length);
                file.getFD().sync();
            }
            if (!hash.equals(BackupFiles.sha256(archive))) return 400;
            if (!access.backupAuthorized(r.token())) return 401;
            HelperBackupInbox.offer(context, archive, key, hash);
            offered = true;
            return 200;
        } finally { if (!offered) archive.delete(); }
    }
    private void transfer(LanHttpServer.Request r, InputStream in, OutputStream out, long length) throws IOException {
        byte[] buf = new byte[65536];
        while (length > 0) {
            int n = in.read(buf,0,(int)Math.min(buf.length,length));
            if (n < 0 || !access.backupAuthorized(r.token())) throw new EOFException();
            out.write(buf,0,n);
            length -= n;
        }
    }
}
