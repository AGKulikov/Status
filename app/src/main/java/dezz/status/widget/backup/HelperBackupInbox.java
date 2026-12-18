/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.backup;

import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.io.*;
import java.util.Arrays;

/** Single-use handoff to the private :backup UI. No password file, intent, receiver or remote apply. */
public final class HelperBackupInbox {
    private static final long TTL_MS = 10 * 60_000L;
    private static Pending pending;
    private HelperBackupInbox() {}

    public static File directory(Context context) throws IOException {
        File directory = new File(context.getCacheDir(), "helper-return");
        BackupFiles.directory(directory);
        return directory;
    }

    // Runs on the Files worker. The password only crosses the local same-UID Binder boundary.
    public static void offer(Context context, File archive, char[] key, String sha) throws IOException {
        Bundle args = new Bundle();
        args.putString("archive", archive.getName());
        args.putString("sha", sha);
        args.putCharArray("password", key);
        Uri provider = Uri.parse("content://" + context.getPackageName() + ".backup.navigator");
        Bundle response = context.getContentResolver().call(provider, "helperReturn", null, args);
        if (response == null || !response.getBoolean("accepted")) throw new IOException("Не удалось передать копию");
    }

    // Only NavigatorBackupProvider accepts this operation, after checking the caller's UID.
    static synchronized Bundle accept(Context context, Bundle args) {
        Bundle result = new Bundle();
        if (args == null) return result;
        char[] key = args.getCharArray("password");
        try {
            if (dezz.status.widget.servicemode.ServiceModeRuntime.isHidden()) return result;
            String name=args.getString("archive",""), hash=args.getString("sha","");
            if (!name.matches("[a-f0-9-]{36}[.]natrobackup") || !hash.matches("[0-9a-f]{64}")
                    || key == null || key.length < 8 || key.length > 128) return result;
            File archive = BackupFiles.child(directory(context), name);
            if (!archive.isFile()) return result;
            if (pending != null) pending.close();
            Pending item = new Pending(archive, key.clone(), hash, SystemClock.elapsedRealtime() + TTL_MS);
            pending = item;
            new Handler(Looper.getMainLooper()).postDelayed(() -> expire(item), TTL_MS);
            result.putBoolean("accepted", true);
        } catch (IOException ignored) {
            // No new offer is reported as accepted.
        } finally {
            if (key != null) Arrays.fill(key,'\0');
        }
        return result;
    }

    private static synchronized void expire(Pending item) {
        if (pending == item) {
            pending = null;
            item.close();
        }
    }

    public static synchronized void clearPending() {
        if (pending != null) expire(pending);
    }

    public static synchronized Pending take() throws IOException {
        Pending item = pending;
        pending = null;
        if (item != null && item.deadline > SystemClock.elapsedRealtime()) return item;
        if (item != null) item.close();
        throw new IOException("Отправьте копию из Helper ещё раз и откройте её здесь в течение 10 минут.");
    }

    public static final class Pending implements AutoCloseable {
        private final File archive;
        private final String hash;
        private final long deadline;
        private final char[] key;
        Pending(File archive, char[] key, String hash, long deadline) {
            this.archive=archive; this.key=key; this.hash=hash; this.deadline=deadline;
        }
        public Uri verifiedUri() throws IOException {
            if (!hash.equals(BackupFiles.sha256(archive))) throw new IOException("Переданная копия повреждена");
            return Uri.fromFile(archive);
        }
        public char[] password() { return key; }
        @Override public void close() {
            Arrays.fill(key,'\0');
            archive.delete(); // Private encrypted cache entry, also purged on the next transfer.
        }
    }
}
