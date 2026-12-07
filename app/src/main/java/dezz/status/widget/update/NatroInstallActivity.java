/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.update;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;
import dezz.status.widget.diagnostics.DiagnosticJournal;
import dezz.status.widget.phone.PhoneInstallPauseGate;
import dezz.status.widget.phone.transport.v2.android.PackageInstallGattFence;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Non-exported bridge shared by local and paired LAN self-update. No silent installation. */
public final class NatroInstallActivity extends Activity {
    private static final int INSTALL = 374;
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private static Session pendingSession;
    private Session session;
    private AlertDialog progress;
    private boolean resumed;

    static Intent forVerifiedApk(android.content.Context context, Uri uri) {
        return new Intent(context, NatroInstallActivity.class).setData(uri)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Object retained = getLastNonConfigurationInstance();
        if (retained instanceof Session) {
            session = (Session) retained;
            session.attach(this);
            return;
        }
        if (saved != null) {
            // Same-process host recreation rebinds the original request; process death has no
            // matching session and must never replay a consumed installer launch.
            if (pendingSession != null
                    && pendingSession.id.equals(saved.getString("installSession", ""))) {
                session = pendingSession;
                session.attach(this);
            } else finish();
            return;
        }
        Uri uri = getIntent().getData();
        if (uri == null || !"content".equals(uri.getScheme())
                || !(getPackageName()+".fileprovider").equals(uri.getAuthority())) {
            finish(); return;
        }
        if (pendingSession != null) {
            NatroInstallActivity old = pendingSession.activity;
            if (old != null && !old.isFinishing() && !old.isDestroyed()) {
                Toast.makeText(this, "Обновление уже запущено", Toast.LENGTH_LONG).show();
                finish();
            } else {
                session = pendingSession;
                session.attach(this);
            }
            return;
        }
        session = new Session(uri);
        pendingSession = session;
        session.attach(this);
        session.start();
    }

    @Override public Object onRetainNonConfigurationInstance() { return session; }
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (session != null) out.putString("installSession", session.id);
    }
    @Override protected void onPause() {
        resumed = false;
        super.onPause();
    }
    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        // Resume/configuration alone is not an installer result.
        if (session != null && session.phase == Phase.READY) session.launch();
    }
    @Override protected void onStop() {
        if (!isChangingConfigurations() && session != null
                && (session.phase == Phase.PREPARING || session.phase == Phase.READY)) {
            session.finish("prepare_backgrounded", null);
        }
        super.onStop();
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == INSTALL && session != null
                && (session.phase == Phase.INSTALLER || session.phase == Phase.CANCELLING)) {
            session.finish("installer_result", null);
        }
    }
    @Override public void onBackPressed() {
        if (session != null) session.cancel(); else finish();
    }
    @Override protected void onDestroy() {
        if (progress != null) progress.dismiss();
        if (session != null && session.activity == this) {
            session.activity = null;
            if (!isChangingConfigurations()) {
                if (session.phase == Phase.INSTALLER || session.phase == Phase.CANCELLING) {
                    // Destruction does not prove that the external installer has stopped.
                    Session.event("installer_host_destroyed; completion=unobserved");
                } else session.finish("bridge_destroyed", null);
            }
        }
        super.onDestroy();
    }

    enum Phase { PREPARING, READY, INSTALLER, CANCELLING, DONE }

    static final class Session {
        final Handler main = new Handler(Looper.getMainLooper());
        final Uri uri;
        final String id = UUID.randomUUID().toString();
        Phase phase = Phase.PREPARING;
        NatroInstallActivity activity;
        Object pauseToken;
        PackageInstallGattFence fence;
        final Runnable prepareDeadline = () -> finish("prepare_timeout",
                "Не удалось подготовить обновление. Попробуйте ещё раз");

        Session(Uri uri) { this.uri = uri; }
        void attach(NatroInstallActivity next) {
            activity = next;
            if (phase == Phase.PREPARING) {
                next.progress = new AlertDialog.Builder(next).setMessage("Подготовка обновления…")
                        .setCancelable(false).setNegativeButton("Отмена", (d,w) -> cancel()).show();
            } else if (phase == Phase.READY) launch();
            else if (phase == Phase.INSTALLER || phase == Phase.CANCELLING) {
                next.progress = new AlertDialog.Builder(next)
                        .setMessage("Завершите или отмените установку в системном окне")
                        .setCancelable(false).setNegativeButton("Отмена установки", (d,w) -> cancel()).show();
            } else if (phase == Phase.DONE) next.finish();
        }
        void start() {
            try { pauseToken = PhoneInstallPauseGate.PROCESS.begin(); }
            catch (RuntimeException busy) {
                finish("install_already_pending", "Обновление уже запущено"); return;
            }
            main.postDelayed(prepareDeadline, PackageInstallGattFence.PREPARE_TIMEOUT_MS);
            Object exact = pauseToken;
            WORKER.execute(() -> {
                try {
                    PhoneInstallPauseGate.PROCESS.pauseParticipants(exact);
                    main.post(() -> {
                        if (phase != Phase.PREPARING || pauseToken != exact) return;
                        fence = new PackageInstallGattFence(main);
                        fence.await(() -> {
                            if (phase != Phase.PREPARING) return;
                            phase = Phase.READY;
                            event("drain_ready; native_release=unobserved");
                            launch();
                        }, prepareDeadline);
                    });
                } catch (RuntimeException failure) {
                    main.post(() -> finish("prepare_failed",
                            "Не удалось подготовить обновление. Завершите настройку подключения iPhone и повторите"));
                }
            });
        }
        void launch() {
            if (phase != Phase.READY || activity == null || !activity.resumed
                    || activity.isFinishing()) return;
            if (activity.progress != null) activity.progress.dismiss();
            Intent installer = new Intent(Intent.ACTION_INSTALL_PACKAGE)
                    .setDataAndType(uri,"application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    .putExtra(Intent.EXTRA_RETURN_RESULT, true);
            // NEW_TASK would produce an immediate cancelled activity result, releasing the fence.
            phase = Phase.INSTALLER;
            main.removeCallbacks(prepareDeadline);
            try {
                activity.startActivityForResult(installer, INSTALL);
                event("installer_launched");
            } catch (RuntimeException failure) {
                finish("installer_launch_failed", "Установщик недоступен");
            }
        }
        void cancel() {
            if (phase == Phase.DONE) return;
            if (phase == Phase.INSTALLER || phase == Phase.CANCELLING) {
                phase = Phase.CANCELLING;
                if (activity != null) {
                    try { activity.finishActivity(INSTALL); }
                    catch (RuntimeException ignored) { event("installer_cancel_exception"); }
                }
                event("installer_cancel_requested; confirmed=false");
            } else finish("prepare_cancelled", null);
        }
        void finish(String reason, String message) {
            if (phase == Phase.DONE) return;
            phase = Phase.DONE;
            if (pendingSession == this) pendingSession = null;
            main.removeCallbacks(prepareDeadline);
            if (fence != null) fence.close();
            Object exact = pauseToken; pauseToken = null;
            // Keep binder/controller resume off UI. A stale token cannot release a later install.
            Runnable resume = PhoneInstallPauseGate.PROCESS.release(exact);
            if (exact != null) WORKER.execute(() -> {
                try { resume.run(); }
                catch (RuntimeException failure) { event("phone_resume_failed"); }
            });
            event(reason);
            if (activity != null) {
                if (message != null) Toast.makeText(activity, message, Toast.LENGTH_LONG).show();
                activity.finish();
            }
        }
        static void event(String value) {
            DiagnosticJournal.infoAsync("updater", "ancs_install_handoff; " + value);
        }
    }
}
