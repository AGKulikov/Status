/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package dezz.status.widget;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import dezz.status.widget.climate.ClimatePanelService;
import dezz.status.widget.climate.ScreenReservationStateStore;
import dezz.status.widget.driver.DriverPanelService;
import dezz.status.widget.dim.DimMenuPanelService;
import dezz.status.widget.hud.HudPresentationService;
import dezz.status.widget.instrument.InstrumentDisplayLauncher;
import dezz.status.widget.shell.PrivilegedShell;

/**
 * Runtime startup shared by both the unified settings root and the legacy status-row editor.
 *
 * <p>The application icon now opens {@link SettingsHubActivity}, but opening a different screen
 * must not silently skip the recovery work that historically lived in {@link MainActivity}:
 * restarting an enabled overlay after process death, reconciling the global climate reservation,
 * surfacing a crash report once and granting head-unit permissions through the existing trusted
 * loopback shell when the vendor Settings application cannot do it.</p>
 */
public final class AppRuntimeBootstrap {
    private static final String TAG = "AppRuntimeBootstrap";

    private AppRuntimeBootstrap() {
    }

    public static void run(@NonNull AppCompatActivity activity,
                           @NonNull Preferences preferences) {
        if (dezz.status.widget.servicemode.ServiceModeRuntime.isHidden()) return;
        reconcileServices(activity, preferences);
        maybeShowCrashReport(activity);
        tryAutoGrant(activity.getApplicationContext(), preferences);
    }

    /**
     * Re-applies process-independent runtime state after returning from a system permission screen.
     *
     * <p>Starting an already-running foreground service is idempotent, while the climate apply
     * action deliberately asks its live service to retry overlay/reservation setup. This matters
     * when overlay or location access was granted without recreating the settings Activity.</p>
     */
    public static void reconcileServices(@NonNull Context context,
                                         @NonNull Preferences preferences) {
        if (dezz.status.widget.servicemode.ServiceModeRuntime.isHidden()) return;
        Context appContext = context.getApplicationContext();
        boolean integrationHostRequired =
                WidgetServiceStarter.requiresIntegrationHost(preferences);
        boolean headlessHostRequired =
                WidgetServiceStarter.requiresHeadlessHost(preferences);
        WidgetService runningHost = WidgetService.getInstance();
        if (integrationHostRequired) {
            if (runningHost != null) {
                // In particular, wake live smart-home/scenario state when the driver rail is
                // enabled while the status surface is already waiting in WindowManager backoff.
                runningHost.ensureEnabledRuntime();
            } else if (headlessHostRequired
                    || Permissions.allPermissionsGranted(appContext)) {
                WidgetServiceStarter.startIfNeeded(appContext);
            }
        }

        // The driver rail owns the ECARX navigation-bar layer when both surfaces are enabled.
        // Restore it first so the climate reservation can detect occupancy and select its safe
        // fallback instead of replacing the user's primary side panel.
        if (preferences.driverPanelEnabled.get()) {
            try {
                DriverPanelService.apply(appContext);
            } catch (RuntimeException error) {
                Log.w(TAG, "Could not reconcile driver panel service", error);
            }
        }

        if (preferences.passengerPanelEnabled.get() || dezz.status.widget.driver.PassengerPanelService.isRunning()) {
            try {
                dezz.status.widget.driver.PassengerPanelService.apply(appContext);
            } catch (RuntimeException error) {
                Log.w(TAG, "Could not reconcile passenger panel service", error);
            }
        }

        if (preferences.hudPanelEnabled.get()) {
            try {
                HudPresentationService.apply(appContext);
            } catch (RuntimeException error) {
                Log.w(TAG, "Could not reconcile HUD display service", error);
            }
        }

        try {
            DimMenuPanelService.reconcileAutomatic(appContext);
        } catch (RuntimeException error) {
            Log.w(TAG, "Could not reconcile DIM menu service", error);
        }

        try {
            InstrumentDisplayLauncher.reconcileAutomatic(appContext, "ui-bootstrap");
        } catch (RuntimeException error) {
            Log.w(TAG, "Could not reconcile instrument-panel activity", error);
        }

        if (preferences.climatePanelEnabled.get()
                || new ScreenReservationStateStore(appContext).hasManagedReservation()) {
            try {
                ClimatePanelService.apply(appContext);
            } catch (RuntimeException error) {
                Log.w(TAG, "Could not reconcile climate panel service", error);
            }
        }
    }

    private static void tryAutoGrant(@NonNull Context appContext,
                                     @NonNull Preferences preferences) {
        PrivilegedShell.Request.Builder request =
                PrivilegedShell.Request.forPackage(appContext.getPackageName());
        boolean any = false;

        if (!Permissions.checkOverlayPermission(appContext)) {
            request.withOverlay();
            any = true;
        }
        if (!Permissions.checkForMissingForegroundPermissions(appContext).isEmpty()) {
            request.withForegroundLocation();
            any = true;
        }
        if (!Permissions.isBackgroundLocationGranted(appContext)) {
            request.withBackgroundLocation();
            any = true;
        }
        if (!Permissions.isUsageAccessGranted(appContext)) {
            request.withUsageAccess();
            any = true;
        }
        boolean mediaPresent = BrickType.parseOrder(preferences.brickOrder.get())
                .contains(BrickType.MEDIA);
        if (mediaPresent && !Permissions.isNotificationAccessGranted(appContext)) {
            request.withNotificationListener(PrivilegedShell.notificationListenerComponent(
                    appContext.getPackageName(), MediaNotificationListener.class));
            any = true;
        }
        String accessibilityComponent = PrivilegedShell.accessibilityServiceComponent(
                appContext.getPackageName(), WidgetAccessibilityService.class);
        if (!Permissions.isAccessibilityServiceEnabled(appContext, accessibilityComponent)) {
            request.withAccessibility(accessibilityComponent);
            any = true;
        }
        if (!any) return;

        PrivilegedShell.get(appContext).ensurePrivileges(request.build(), result -> {
            if (!result.transportAvailable) {
                Toast.makeText(appContext, R.string.service_mode_no_connection_detected, Toast.LENGTH_LONG).show();
                return;
            }
            if (result.anyGranted()) {
                List<PrivilegedShell.PermissionKind> visibleGrants =
                        successKindsForToast(result.grantedKinds);
                if (!visibleGrants.isEmpty()) {
                    Toast.makeText(appContext,
                            appContext.getString(R.string.privileged_grant_success,
                                    joinPermissionLabels(appContext, visibleGrants)),
                            Toast.LENGTH_LONG).show();
                }
                reconcileServices(appContext, preferences);
            }
            if (result.anyFailed()) {
                Toast.makeText(appContext,
                        appContext.getString(R.string.privileged_grant_failed,
                                joinPermissionLabels(appContext, result.failedKinds)),
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    /**
     * Accessibility is maintained automatically on KX11 and may be restored after every head-unit
     * boot. That background maintenance must not cover the settings screen with a success Toast.
     * Failures remain visible, and unrelated permissions still announce a real first grant.
     */
    @NonNull
    static List<PrivilegedShell.PermissionKind> successKindsForToast(
            @NonNull List<PrivilegedShell.PermissionKind> grantedKinds) {
        List<PrivilegedShell.PermissionKind> visible = new ArrayList<>(grantedKinds.size());
        for (PrivilegedShell.PermissionKind kind : grantedKinds) {
            if (kind != PrivilegedShell.PermissionKind.ACCESSIBILITY) visible.add(kind);
        }
        return visible;
    }

    @NonNull
    private static String joinPermissionLabels(
            @NonNull Context context,
            @NonNull List<PrivilegedShell.PermissionKind> kinds) {
        List<String> labels = new ArrayList<>(kinds.size());
        for (PrivilegedShell.PermissionKind kind : kinds) {
            labels.add(context.getString(permissionLabelRes(kind)));
        }
        return TextUtils.join(", ", labels);
    }

    private static int permissionLabelRes(@NonNull PrivilegedShell.PermissionKind kind) {
        switch (kind) {
            case OVERLAY: return R.string.permission_label_overlay;
            case FOREGROUND_LOCATION: return R.string.permission_label_foreground_location;
            case BACKGROUND_LOCATION: return R.string.permission_label_background_location;
            case USAGE_ACCESS: return R.string.permission_label_usage_access;
            case NOTIFICATION: return R.string.permission_label_notification;
            case ACCESSIBILITY: return R.string.permission_label_accessibility;
            default: throw new IllegalArgumentException("Unknown permission kind " + kind);
        }
    }

    private static void maybeShowCrashReport(@NonNull AppCompatActivity activity) {
        // Reading a large stack/diagnostic tail must not extend Activity.onCreate. Reuse Android's
        // process-shared serial executor; this submits immediately without creating another pool.
        try {
            //noinspection deprecation
            android.os.AsyncTask.SERIAL_EXECUTOR.execute(() -> {
                int tid = android.os.Process.myTid();
                int previousPriority;
                try {
                    previousPriority = android.os.Process.getThreadPriority(tid);
                } catch (RuntimeException ignored) {
                    previousPriority = android.os.Process.THREAD_PRIORITY_DEFAULT;
                }
                try {
                    android.os.Process.setThreadPriority(
                            android.os.Process.THREAD_PRIORITY_BACKGROUND);
                } catch (RuntimeException ignored) {
                }
                try {
                    File crashFile = new File(activity.getCacheDir(), StatusWidgetApplication.CRASH_FILE);
                    if (!crashFile.exists() || !crashFile.canRead()) return;
                    String content = consumeCrashReport(crashFile);
                    if (content == null) return;
                    activity.runOnUiThread(() -> {
                        if (activity.isFinishing() || activity.isDestroyed()) return;
                        showCrashReport(activity, content);
                    });
                } catch (RuntimeException error) {
                    Log.w(TAG, "Could not load crash report", error);
                } finally {
                    try {
                        android.os.Process.setThreadPriority(previousPriority);
                    } catch (RuntimeException ignored) {
                    }
                }
            });
        } catch (RuntimeException rejected) {
            Log.w(TAG, "Could not schedule crash-report load", rejected);
        }
    }

    @Nullable
    private static String consumeCrashReport(@NonNull File crashFile) {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new java.io.FileInputStream(crashFile), StandardCharsets.UTF_8))) {
            StringBuilder value = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) value.append(line).append('\n');
            // Consume before publishing so two restored activities cannot show the same report.
            //noinspection ResultOfMethodCallIgnored
            crashFile.delete();
            return value.toString();
        } catch (IOException error) {
            //noinspection ResultOfMethodCallIgnored
            crashFile.delete();
            return null;
        }
    }

    private static void showCrashReport(@NonNull AppCompatActivity activity,
                                        @NonNull String content) {
        new AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.crash_report_title))
                .setMessage(content)
                .setNeutralButton(activity.getString(R.string.crash_report_copy),
                        (dialog, which) -> {
                    ClipboardManager clipboard =
                            (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (clipboard != null) {
                        clipboard.setPrimaryClip(ClipData.newPlainText(
                                "Natro crash", content));
                    }
                    Toast.makeText(activity, R.string.crash_report_copied,
                            Toast.LENGTH_SHORT).show();
                })
                .setPositiveButton(activity.getString(R.string.crash_report_share),
                        (dialog, which) -> shareCrashReport(activity, content))
                .setNegativeButton(activity.getString(R.string.crash_report_dismiss), null)
                .show();
    }

    private static void shareCrashReport(@NonNull AppCompatActivity activity,
                                         @NonNull String content) {
        try {
            Intent send = new Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, "Natro crash")
                    .putExtra(Intent.EXTRA_TEXT, content);
            activity.startActivity(Intent.createChooser(send,
                    activity.getString(R.string.crash_report_chooser)));
        } catch (RuntimeException error) {
            Log.w(TAG, "Failed to share crash report", error);
        }
    }
}
