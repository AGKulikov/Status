/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.transfer;

import android.content.Context;
import android.os.SystemClock;
import dezz.status.widget.diagnostics.DiagnosticJournal;
import org.json.JSONObject;
import java.util.function.Consumer;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Locale;

/** The pinned Files listener shares only the lifecycle of the Safari host. */
final class DriveHost implements AutoCloseable {
    static final int PORT = 8766;
    private final DrivePairing access;
    private final DriveStore store;
    private final HelperBackupRoute backup;
    private volatile LanHttpServer listener;
    private volatile String fingerprint = "";
    private final Object setup = new Object();
    private final long[] lastStage = new long[DriveStage.values().length];
    private volatile String problem = "";
    private volatile boolean closed;
    private boolean recoveryAttempted;
    private volatile boolean windowOpen;
    DriveHost(Context context, LanTrustStore trust) {
        access = new DrivePairing(trust.driveHash(), trust.backupHash(), trust::setDriveGrants);
        backup = new HelperBackupRoute(context.getApplicationContext(), access);
        store = new DriveStore(context);
    }
    boolean paired() { return access.paired(); }
    private void note(DriveStage stage) {
        // Repeated file reads can open many TLS sockets per second.
        boolean routine = !windowOpen && (stage == DriveStage.ACCEPTED || stage == DriveStage.TLS_READY);
        int index = stage.ordinal();
        long now = SystemClock.elapsedRealtime();
        synchronized (lastStage) {
            if (lastStage[index] != 0 && now - lastStage[index] < 1_000) return;
            lastStage[index] = now;
        }
        DiagnosticJournal.infoAsync(routine ? "files-traffic" : "files-drive", "stage=" + stage.name());
    }
    String status() {
        String message = problem;
        if (!message.isEmpty()) return message;
        LanHttpServer server = listener;
        if (server == null || !server.serving()) {
            return server != null || paired()
                    ? "Служба «Файлы» остановлена. Для перезапуска нажмите «Подключить „Файлы“ iPhone»."
                    : "Нет доступа из «Файлов» iPhone";
        }
        long now = SystemClock.elapsedRealtime();
        String code = access.pin(now);
        if (code.isEmpty()) return paired() ? "«Файлы» iPhone · служба готова, доступ сохранён"
                : "Срок действия кода или число попыток исчерпаны. Откройте новый код.";
        return "Доступ к файлам и копиям настроек с ключами. Сверьте на iPhone   " + fingerprint
                + "\nPIN «Файлов»   " + code + "   ·   " + access.seconds(now) + " с";
    }

    void open(boolean pairing) {
        // Key generation and the local handshake run on the caller's worker.
        // Neither service shutdown nor the UI timer waits on this monitor.
        synchronized (setup) {
            synchronized (this) {
                if (closed) throw new IllegalStateException("Сервер выключен");
                if (!pairing && !paired()) return;
                if (listener != null && listener.serving()) {
                    if (pairing) startWindow();
                    return;
                }
                stopListener();
                problem = "Проверяю защищённое соединение «Файлов»…";
            }
            DriveStage failure = DriveStage.KEY_FAILED;
            try {
                DriveIdentity identity = new DriveIdentity(paired(), false);
                failure = DriveStage.TLS_CHECK_FAILED;
                try { identity.verify(); }
                catch (Exception incompatible) {
                    if (closed || !DriveTls.mayUpgrade(incompatible, paired(), pairing,
                            identity.legacyWithoutTlsDigest())) throw incompatible;
                    note(DriveStage.LEGACY_KEY_INCOMPATIBLE);
                    failure = DriveStage.KEY_FAILED;
                    identity = new DriveIdentity(false, true);
                    note(DriveStage.NEW_IDENTITY);
                    failure = DriveStage.TLS_CHECK_FAILED;
                    identity.verify();
                }
                note(DriveStage.TLS_CHECK_OK);
                synchronized (this) {
                    if (closed || (!pairing && !paired())) return;
                    failure = DriveStage.BIND_FAILED;
                    fingerprint = identity.fingerprint.substring(0,16).toUpperCase(Locale.ROOT)
                            .replaceAll("(.{4})(?!$)", "$1 ");
                    listener = new LanHttpServer(PORT, this::request, identity.factory, this::note);
                    if (!listener.serving()) throw new IOException();
                    note(DriveStage.LISTENING);
                    problem = "";
                    if (pairing) startWindow();
                }
            } catch (Exception unavailable) {
                if (closed) return;
                note(failure);
                problem = switch (failure) {
                    case BIND_FAILED -> "Не удалось открыть порт 8766 для «Файлов». Проверьте, не занят ли порт.";
                    case KEY_FAILED -> "Не удалось открыть ключ «Файлов» в хранилище Android.";
                    default -> "Магнитола не прошла проверку TLS для «Файлов».";
                };
                if (paired() && failure != DriveStage.BIND_FAILED)
                    problem += " Сохранённый ключ не заменён. Для новой привязки сначала отзовите доступ к файлам и копиям.";
                throw new IllegalStateException(problem);
            }
        }
    }
    private void startWindow() {
        access.start(SystemClock.elapsedRealtime());
        windowOpen = true;
        recoveryAttempted = false;
        note(DriveStage.PAIRING_OPEN);
    }
    private void stopListener() {
        access.cancel();
        windowOpen = false;
        if (listener != null) {
            listener.close();
            note(DriveStage.STOPPED);
        }
        listener = null;
        fingerprint = "";
    }
    void revoke() {
        synchronized (setup) {
            synchronized (this) {
                if (closed) throw new IllegalStateException("Сервер выключен");
                boolean ok = access.revoke();
                stopListener();
                if (!ok) throw new IllegalStateException("Не удалось сохранить отзыв доступа. Проверьте память магнитолы.");
                note(DriveStage.REVOKED);
                problem = "";
            }
        }
    }
    synchronized void closeIfIdle() {
        if (listener == null || closed) return;
        if (!listener.serving()) {
            stopListener();
            if (paired() && !recoveryAttempted) {
                // One recovery attempt for a saved grant. Never revive or
                // extend a PIN, or retry continuously on an occupied port.
                recoveryAttempted = true;
                new Thread(() -> {
                    try { open(false); } catch (IllegalStateException ignored) { /* status() */ }
                }, "natro-files-reopen").start();
            }
            return;
        }
        if (access.pin(SystemClock.elapsedRealtime()).isEmpty()) {
            if (windowOpen) note(DriveStage.PAIRING_ENDED);
            windowOpen = false;
            if (!paired()) stopListener();
        }
    }
    private static void reply(OutputStream out, int status, String json) throws IOException {
        LanHttpServer.respond(out, status, "application/json", json);
    }
    private void request(LanHttpServer.Request r, OutputStream out) throws Exception {
        dispatch(r, out, access, store, SystemClock::elapsedRealtime, backup, this::note);
    }
    static void dispatch(LanHttpServer.Request r, OutputStream out, DrivePairing access,
                         DriveStore store, java.util.function.LongSupplier clock) throws Exception {
        dispatch(r, out, access, store, clock, null);
    }
    static void dispatch(LanHttpServer.Request r, OutputStream out, DrivePairing access,
                         DriveStore store, java.util.function.LongSupplier clock,
                         LanHttpServer.Handler backup) throws Exception {
        dispatch(r, out, access, store, clock, backup, ignored -> {});
    }
    static void dispatch(LanHttpServer.Request r, OutputStream out, DrivePairing access,
                         DriveStore store, java.util.function.LongSupplier clock,
                         LanHttpServer.Handler backup, Consumer<DriveStage> stages) throws Exception {
        if ("/v1/hello".equals(r.path) && "GET".equals(r.method)) {
            stages.accept(DriveStage.HELLO);
            reply(out, 200, "{}"); return;
        }
        if ("/v1/pair".equals(r.path) && "POST".equals(r.method)) {
            stages.accept(DriveStage.PAIR_REQUEST);
            String entered;
            try { entered = new JSONObject(r.text(512)).getString("pin"); }
            catch (Exception invalid) { stages.accept(DriveStage.PAIR_INVALID); reply(out, 400, "{}"); return; }
            DrivePairing.Credentials grants;
            try { grants = access.pairWithBackup(entered, clock.getAsLong()); }
            catch (IllegalStateException failure) { stages.accept(DriveStage.PAIR_SAVE_FAILED); reply(out, 503, "{}"); return; }
            stages.accept(grants == null ? DriveStage.PAIR_DENIED : DriveStage.PAIR_SAVED);
            reply(out, grants == null ? 401 : 200, grants == null ? "{}" :
                    new JSONObject().put("token", grants.token).put("backupToken",grants.backupToken).toString());
            if (grants != null) stages.accept(DriveStage.PAIR_REPLY_SENT);
            return;
        }
        String token = r.token();
        if ("/v1/backup".equals(r.path) || "/v1/backup-return".equals(r.path)) {
            if (!access.backupAuthorized(token)) { reply(out, 401, "{}"); return; }
            if (!"POST".equals(r.method) || backup == null) { reply(out, 400, "{}"); return; }
            backup.handle(r, out);
            return;
        }
        if ("/v1/unpair".equals(r.path) && "POST".equals(r.method)) {
            int result;
            synchronized (access) {
                result = !access.authorized(token) ? 401 : access.revoke() ? 200 : 503;
            }
            if (result == 200) stages.accept(DriveStage.REVOKED);
            reply(out, result, "{}");
            return;
        }
        if (!access.authorized(token)) { reply(out, 401, "{}"); return; }
        store.handle(r, out, () -> access.authorized(token));
    }
    @Override public synchronized void close() {
        closed = true;
        access.stop();
        stopListener();
    }
}
