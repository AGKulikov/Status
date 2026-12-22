/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package dezz.status.widget;

import androidx.annotation.Nullable;

import java.util.Set;

/**
 * Process-local foreground surfaces that cannot be represented by an Android package name.
 *
 * <p>Status Widget's HOME and its settings use the same package, while full-screen and floating
 * Yandex Navigator share another package. Persisting either package alone collapses two distinct
 * places. Their lifecycle/class identity is published here instead; stable synthetic targets can
 * live beside package names in existing hide lists without another preference schema.</p>
 */
public final class StatusBarSurfaceContext {
    /** Stable hide-list id shown as "our launcher · HOME only" in the app picker. */
    public static final String LAUNCHER_HOME = "@surface/launcher_home";
    /** Stable hide-list id for the ECARX floating Navigator window above our HOME. */
    public static final String NAVIGATOR_WINDOW = "@surface/navigator_window";

    private static volatile boolean launcherHomeForeground;
    private static final DriverHomeWindow driverWindow = new DriverHomeWindow();
    private static String lastFocusResult;
    private static final class Main {
        static final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
        static final Runnable expire = () -> {
            if (driverWindow.expire(android.os.SystemClock.elapsedRealtime())) {
                trace("expired");
                notifySurfaceChanged();
            }
        };

        static final Runnable recheck = () -> {
            long now = android.os.SystemClock.elapsedRealtime();
            if (!driverWindow.takeProbe(now)) return;
            schedule(now); // One fallback for a coalesced/failed request, never a lease extension.
            WidgetService service = WidgetService.getInstance();
            if (service != null) service.refreshAutomaticNavigatorEvidence();
        };

        static void schedule(long now) {
            synchronized (driverWindow) {
                handler.removeCallbacks(expire);
                handler.removeCallbacks(recheck);
                long probe = driverWindow.nextProbe(now);
                if (probe > 0) handler.postDelayed(recheck, probe);
                long delay = driverWindow.nextRowCheck(now);
                if (delay > 0) handler.postDelayed(expire, delay);
            }
        }
    }

    // A pending launch can keep the row hidden without claiming actual window focus.
    // The brief grant to MapActivity itself requires its authenticated report.
    static boolean hideRowForDriverNavigator() {
        return driverWindow.keepRowHidden(android.os.SystemClock.elapsedRealtime());
    }

    private static void trace(String event) {
        dezz.status.widget.diagnostics.DiagnosticJournal.infoAsync("launcher-navigation",
                "stage=home_row, " + event);
    }

    static long beginDriverWindow(Object activity, boolean enabled) {
        long ticket = driverWindow.begin(activity, enabled, android.os.SystemClock.elapsedRealtime());
        if (ticket != 0) {
            trace("opening=" + ticket);
            Main.handler.postDelayed(Main.expire, DriverHomeWindow.OPENING_MS);
            notifySurfaceChanged();
        }
        return ticket;
    }

    static long driverGeometryTicket() {
        return driverWindow.geometryTicket(android.os.SystemClock.elapsedRealtime());
    }

    static long driverObservationTicket() {
        return driverWindow.observationTicket(android.os.SystemClock.elapsedRealtime());
    }

    static void driverGeometry(long ticket, long sampled, boolean windowed, boolean left,
                               boolean foreignApp) {
        long now = android.os.SystemClock.elapsedRealtime();
        if (driverWindow.geometry(ticket, sampled, now, windowed, left, foreignApp)) {
            trace(foreignApp ? "frame_other_app" : left ? "frame_left" : "frame_confirmed");
            Main.schedule(now);
            if (left || foreignApp) notifySurfaceChanged();
        }
    }

    static long driverOpening() {
        return driverWindow.opening(android.os.SystemClock.elapsedRealtime());
    }

    static void cancelDriverOpening(long ticket) {
        if (driverWindow.cancel(ticket)) {
            // A pending opening can outlive the previous map's brief release hold.
            // If it is cancelled, wake at that hold's original deadline.
            Main.schedule(android.os.SystemClock.elapsedRealtime());
            trace("cancelled=" + ticket);
            notifySurfaceChanged();
        }
    }

    static void cancelDriverOpeningByHome(Object activity) {
        if (driverWindow.cancelByHome(activity)) {
            Main.schedule(android.os.SystemClock.elapsedRealtime());
            trace("manual_cancel");
            notifySurfaceChanged();
        }
    }

    static void endDriverWindow(Object activity) {
        if (driverWindow.endWindow(activity)) {
            trace("window_ended");
            notifySurfaceChanged();
        }
    }

    static void foreignDriverWindow(long ticket) {
        if (driverWindow.leaveIfOpening(ticket)) {
            trace("other_display0_app, opening=" + ticket);
            notifySurfaceChanged();
        }
    }

    static void setDriverHomeResumed(android.app.Activity activity, boolean resumed) {
        boolean before = hideRowForDriverNavigator();
        driverWindow.home(activity, resumed, android.os.SystemClock.elapsedRealtime());
        trace("resumed=" + resumed + ", opening=" + driverOpening());
        if (before != hideRowForDriverNavigator()) notifySurfaceChanged();
    }

    static void driverHomeDestroyed(android.app.Activity activity) {
        if (driverWindow.destroy(activity)) {
            trace("destroyed");
            notifySurfaceChanged();
        }
    }

    static void onOtherApplication() {
        if (driverWindow.leave()) {
            trace("other_activity");
            notifySurfaceChanged();
        }
    }

    /** Called on Binder workers only after the provider has verified Navigator's UID and signer. */
    public static boolean reportNavigatorFocus(@Nullable String owner, int mode, boolean enabled) {
        synchronized (driverWindow) {
            long now = android.os.SystemClock.elapsedRealtime();
            boolean expired = driverWindow.expire(now);
            boolean before = driverWindow.keepRowHidden(now);
            long opening = driverWindow.opening(now);
            boolean allowed = driverWindow.report(owner, mode, enabled, now);
            boolean after = driverWindow.keepRowHidden(now);
            String result = "mode=" + mode + ", allowed=" + allowed
                    + ", reason=" + driverWindow.reportReason();
            if (opening != 0 || !result.equals(lastFocusResult)) {
                trace(result + ", opening=" + opening);
                lastFocusResult = result;
            }
            if (expired || before != after) Main.handler.post(StatusBarSurfaceContext::notifySurfaceChanged);
            // A release can shorten the presentation hold. Stale reports must not
            // restart it. Timers do not grant a new lease to the foreground app.
            Main.schedule(now);
            return allowed;
        }
    }
    private static volatile boolean navigatorWindowForeground;
    /** True only between a successful startActivity handoff and real a11y/vendor confirmation. */
    private static volatile boolean navigatorWindowOptimistic;

    private StatusBarSurfaceContext() {
    }

    public static boolean isLauncherHomeForeground() {
        return launcherHomeForeground;
    }

    public static boolean isNavigatorWindowForeground() {
        return navigatorWindowForeground;
    }

    public static boolean isNavigatorWindowOptimistic() {
        return navigatorWindowOptimistic;
    }

    /**
     * Called from {@link LauncherActivity}'s window-focus lifecycle on the main thread.
     *
     * <p>The ECARX freeform implementation may resume HOME again while a Yandex window is still
     * visible above it. Window focus, unlike {@code onResume()}, continues to identify the
     * interactive top surface in that configuration.</p>
     */
    public static void setLauncherHomeForeground(boolean foreground) {
        boolean navigatorChanged = foreground
                && (navigatorWindowForeground || navigatorWindowOptimistic);
        if (launcherHomeForeground == foreground && !navigatorChanged) return;
        launcherHomeForeground = foreground;
        // Returning to the resumed HOME Activity is the authoritative close event for the
        // freeform Yandex window that Natro launched above it.
        if (foreground) {
            navigatorWindowForeground = false;
            navigatorWindowOptimistic = false;
        }
        notifySurfaceChanged();
    }

    /**
     * Publishes the actual floating-window surface independently of the Yandex package.
     * Package identity alone cannot distinguish TransparentSplashActivity from full Navigator.
     */
    public static void setNavigatorWindowForeground(boolean foreground) {
        boolean optimisticChanged = navigatorWindowOptimistic;
        navigatorWindowOptimistic = false;
        if (navigatorWindowForeground == foreground && !optimisticChanged) return;
        navigatorWindowForeground = foreground;
        if (foreground) launcherHomeForeground = false;
        notifySurfaceChanged();
    }

    /** Marks the preceding successful launch handoff as bounded, not as durable visibility. */
    public static void markNavigatorWindowOptimistic() {
        if (!navigatorWindowForeground || navigatorWindowOptimistic) return;
        navigatorWindowOptimistic = true;
        notifySurfaceChanged();
    }

    /** Consumes only the launch-owned assertion; confirmed accessibility fallback is untouched. */
    public static boolean consumeNavigatorWindowOptimistic() {
        if (!navigatorWindowOptimistic) return false;
        navigatorWindowOptimistic = false;
        navigatorWindowForeground = false;
        notifySurfaceChanged();
        return true;
    }

    /** Transfers all pre-existing fallback ownership to an already-established vendor decision. */
    public static boolean consumeNavigatorWindowFallback() {
        if (!navigatorWindowForeground && !navigatorWindowOptimistic) return false;
        navigatorWindowForeground = false;
        navigatorWindowOptimistic = false;
        notifySurfaceChanged();
        return true;
    }

    private static void notifySurfaceChanged() {
        WidgetService service = WidgetService.getInstance();
        if (service != null) service.onForegroundSurfaceContextChanged();
    }

    /** Matches a real package or the two independently published synthetic surfaces. */
    static boolean matches(@Nullable Set<String> targets,
                           @Nullable String foregroundPackage,
                           boolean launcherForeground) {
        return matches(targets, foregroundPackage, launcherForeground,
                navigatorWindowForeground);
    }

    /** Matches real packages and both lifecycle-owned display surfaces independently. */
    static boolean matches(@Nullable Set<String> targets,
                           @Nullable String foregroundPackage,
                           boolean launcherForeground,
                           boolean navigatorWindowForeground) {
        if (targets == null || targets.isEmpty()) return false;
        // Synthetic surfaces are disjoint from their hosting package. In particular, choosing
        // the normal Yandex Navigator application must not silently include its ECARX floating
        // window, and choosing the floating window must not hide the full-screen application.
        if (launcherForeground) return targets.contains(LAUNCHER_HOME);
        if (navigatorWindowForeground) return targets.contains(NAVIGATOR_WINDOW);
        return foregroundPackage != null && targets.contains(foregroundPackage);
    }

    /** Synthetic-only lists do not justify UsageStats/accessibility package tracking. */
    public static boolean requiresPackageTracking(@Nullable Set<String> targets) {
        if (targets == null || targets.isEmpty()) return false;
        for (String target : targets) {
            if (!isSyntheticTarget(target)) return true;
        }
        return false;
    }

    /** Known surface ids are allowed beside package names in existing persisted string sets. */
    public static boolean isSyntheticTarget(@Nullable String target) {
        return LAUNCHER_HOME.equals(target) || NAVIGATOR_WINDOW.equals(target);
    }

    /** Exact classifier shared by the safe Android-9 event path and tests. */
    static boolean isNavigatorWindow(@Nullable String packageName,
                                     @Nullable String className) {
        if (packageName == null || className == null) return false;
        String pkg = packageName.trim();
        String cls = className.trim();
        return isYandexPackage(pkg) && ("TransparentSplashActivity".equals(cls)
                || cls.endsWith(".TransparentSplashActivity"));
    }

    /**
     * Applies one concrete Activity transition without confusing Yandex content with its window
     * mode.
     *
     * <p>{@code NavigatorActivity}/{@code MapActivity} runs inside both the full-screen task and
     * the ECARX freeform task after {@code TransparentSplashActivity} hands off. Consequently its
     * class name is not evidence that a previously confirmed freeform window became full-screen.
     * A non-Yandex top Activity remains a valid close/switch signal.</p>
     */
    static boolean navigatorWindowAfterStateChange(boolean current,
                                                   @Nullable String packageName,
                                                   @Nullable String className) {
        if (isNavigatorWindow(packageName, className)) return true;
        if (isYandexPackage(packageName)) return current;
        return false;
    }

    static boolean isYandexPackage(@Nullable String packageName) {
        if (packageName == null) return false;
        String pkg = packageName.trim();
        return "ru.yandex.yandexnavi".equals(pkg)
                || "ru.yandex.yandexmaps".equals(pkg)
                || "com.yandex.yango".equals(pkg);
    }
}
