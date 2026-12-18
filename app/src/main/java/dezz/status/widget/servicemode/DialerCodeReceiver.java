/* Copyright © 2025-2026 Dezz; adapted for Natro. SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.servicemode;

import android.app.Activity;
import java.util.Collections;
import android.widget.Toast;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.util.Log;

public class DialerCodeReceiver extends BroadcastReceiver {
    private static final String TAG = "DialerCodeReceiver";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_NEW_OUTGOING_CALL.equals(intent.getAction())) {
            return;
        }
        // An inactive service mode must never intercept normal outgoing calls.
        if ((!new AppsToHideStorage(context).hasHiddenApps()
                && !new NatroSelfVisibility(context).hasBaseline()) || !new PinStorage(context).hasPin()) return;

        String phoneNumber = getResultData();
        if (phoneNumber == null) {
            phoneNumber = intent.getStringExtra(Intent.EXTRA_PHONE_NUMBER);
        }

        if (phoneNumber == null) {
            return;
        }

        // Strip non-digit characters to get the raw PIN
        String digits = phoneNumber.replaceAll("[^0-9]", "");

        PinStorage pinStorage = new PinStorage(context);
        if (pinStorage.verify(digits)) {
            // Cancel the outgoing call
            setResultData(null);
            NatroSelfVisibility self = new NatroSelfVisibility(context);
            if (!self.hasBaseline() && !self.hasExplicitHistory()) {
                // Only the old implicit launcher hide lacks an exact component baseline.
                context.getPackageManager().setComponentEnabledSetting(
                        new ComponentName(context, LauncherTrampolineActivity.class),
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
            }
            Intent launch = new Intent(context, MainActivity.class);
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            if (self.hasBaseline()) {
                pendingRecovery = java.util.UUID.randomUUID().toString();
                launch.putExtra(RECOVER, pendingRecovery);
            }
            context.startActivity(launch);
        }
    }

    private static final String RECOVER = "service.recover";
    private static String pendingRecovery;

    /** Never pass the PIN to another component or block the outgoing-call receiver on shutdown. */
    static boolean consumeRecovery(Activity activity, Runnable complete) {
        Intent intent = activity.getIntent();
        if (pendingRecovery == null || intent == null
                || !pendingRecovery.equals(intent.getStringExtra(RECOVER))) return false;
        pendingRecovery = null;
        intent.removeExtra(RECOVER);
        ShellExecutor.getInstance(activity).enableApps(Collections.singleton(activity.getPackageName()),
                new ShellExecutor.BatchCallback() {
            @Override public void onResult(ShellExecutor.BatchResult result) {
                if (!result.isFullSuccess()) onConnectionError(String.join("\n", result.getErrors()));
                else activity.runOnUiThread(complete);
            }

            @Override public void onConnectionError(String error) {
                Log.w(TAG, "Recovery incomplete");
                activity.runOnUiThread(() -> {
                    if (!activity.isFinishing() && !activity.isDestroyed()) {
                        Toast.makeText(activity, error, Toast.LENGTH_LONG).show();
                        complete.run();
                    }
                });
            }
        });
        return true;
    }
}
