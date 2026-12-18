/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.transfer;

import android.content.Context;
import android.os.SystemClock;
import org.json.JSONObject;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Locale;

/** The pinned Files listener shares only the lifecycle of the Safari host. */
final class DriveHost implements AutoCloseable {
    static final int PORT = 8766;
    private final DrivePairing access;
    private final DriveStore store;
    private volatile LanHttpServer listener;
    private volatile String fingerprint = "";
    private volatile boolean failed;
    private boolean closed;
    DriveHost(Context context, LanTrustStore trust) {
        access = new DrivePairing(trust.driveHash(), trust::setDriveHash);
        store = new DriveStore(context);
    }
    boolean paired() { return access.paired(); }
    String status() {
        if (failed) return "«Файлы» недоступны. Проверьте хранилище ключей и порт 8766.";
        long now = SystemClock.elapsedRealtime();
        String code = access.pin(now);
        if (code.isEmpty()) return paired() ? "«Файлы» iPhone подключены · доступ сохранён" : "Нет доступа из «Файлов» iPhone";
        return "Сверьте на iPhone   " + fingerprint + "\nКод «Файлов»   " + code + "   ·   " + access.seconds(now) + " с";
    }
    synchronized void open(boolean pairing) {
        if (closed) throw new IllegalStateException("Сервер выключен");
        if (!pairing && !paired()) return;
        try {
            if (listener == null) {
                DriveIdentity identity = new DriveIdentity();
                fingerprint = identity.fingerprint.substring(0,16).toUpperCase(Locale.ROOT)
                        .replaceAll("(.{4})(?!$)", "$1 ");
                listener = new LanHttpServer(PORT, this::request, identity.factory);
            }
            failed = false;
            if (pairing) access.start(SystemClock.elapsedRealtime());
        } catch (Exception unavailable) {
            failed = true;
            throw new IllegalStateException(status());
        }
    }
    synchronized void revoke() {
        if (closed) throw new IllegalStateException("Сервер выключен");
        boolean ok = access.revoke();
        if (listener != null) listener.close();
        listener = null;
        if (!ok) throw new IllegalStateException("Не удалось сохранить отзыв доступа. Проверьте память магнитолы.");
        failed = false;
    }
    synchronized void closeIfIdle() {
        if (listener != null && !paired() && access.pin(SystemClock.elapsedRealtime()).isEmpty()) {
            listener.close();
            listener = null;
        }
    }
    private static void reply(OutputStream out, int status, String json) throws IOException {
        LanHttpServer.respond(out, status, "application/json", json);
    }
    private void request(LanHttpServer.Request r, OutputStream out) throws Exception {
        dispatch(r, out, access, store, SystemClock::elapsedRealtime);
    }
    static void dispatch(LanHttpServer.Request r, OutputStream out, DrivePairing access,
                         DriveStore store, java.util.function.LongSupplier clock) throws Exception {
        if ("/v1/hello".equals(r.path) && "GET".equals(r.method)) {
            reply(out, 200, "{}"); return;
        }
        if ("/v1/pair".equals(r.path) && "POST".equals(r.method)) {
            String entered;
            try { entered = new JSONObject(r.text(512)).getString("pin"); }
            catch (Exception invalid) { reply(out, 400, "{}"); return; }
            String token;
            try { token = access.pair(entered, clock.getAsLong()); }
            catch (IllegalStateException failure) { reply(out, 503, "{}"); return; }
            reply(out, token == null ? 401 : 200, token == null ? "{}" : new JSONObject().put("token", token).toString());
            return;
        }
        String token = r.token();
        if ("/v1/unpair".equals(r.path) && "POST".equals(r.method)) {
            int result;
            synchronized (access) {
                result = !access.authorized(token) ? 401 : access.revoke() ? 200 : 503;
            }
            reply(out, result, "{}");
            return;
        }
        if (!access.authorized(token)) { reply(out, 401, "{}"); return; }
        store.handle(r, out, () -> access.authorized(token));
    }
    @Override public synchronized void close() {
        closed = true;
        access.stop();
        if (listener != null) listener.close();
        listener = null;
    }
}
