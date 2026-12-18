/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.servicemode;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import dezz.status.widget.AppRuntimeBootstrap;
import dezz.status.widget.Preferences;
import dezz.status.widget.StatusWidgetApplication;
import dezz.status.widget.transfer.LanTrustStore;
import dezz.status.widget.transfer.LanTransferService;

/** Explicit, non-exported handoff to the ordinary process for suspension and recovery. */
public final class ResumeReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (intent != null && intent.getBooleanExtra("suspend", false)) {
            ServiceModeRuntime.shutdown((android.app.Application) context.getApplicationContext(), goAsync(), true);
            return;
        }
        if (ServiceModeRuntime.isHidden()) return;
        Context app = context.getApplicationContext();
        try {
            AppRuntimeBootstrap.reconcileServices(app, new Preferences(app));
            StatusWidgetApplication.notifyFirstUsefulSurface(app);
        } catch (RuntimeException failure) {
            android.util.Log.w("NatroServiceMode", "Could not resume runtime", failure);
            setResultCode(android.app.Activity.RESULT_CANCELED);
            return;
        }
        // Use the ordinary opt-in checks. Never simulate a vehicle boot or replay boot scenarios.
        PendingResult reply = goAsync();
        new Thread(() -> {
            try {
                resumeOptional(() -> {
                    if (new LanTrustStore(app).autoStart())
                        app.startForegroundService(new Intent(app, LanTransferService.class));
                }, () -> ru.natro.renewallab.AutoService.Boot.resumeIfEnabled(app));
                reply.setResultCode(android.app.Activity.RESULT_OK);
            } finally {
                reply.finish();
            }
        }, "service-mode-resume").start();
    }

    // Once ordinary startup has succeeded a failed optional service must not
    // re-hide Natro or prevent the independent opt-in service from returning.
    static void resumeOptional(Runnable lan, Runnable renewal) {
        try { lan.run(); }
        catch (RuntimeException failure) { android.util.Log.w("NatroServiceMode", "LAN resume failed", failure); }
        try { renewal.run(); }
        catch (RuntimeException failure) { android.util.Log.w("NatroServiceMode", "Renewal resume failed", failure); }
    }
}
