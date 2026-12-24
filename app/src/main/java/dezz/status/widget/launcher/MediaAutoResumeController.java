/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package dezz.status.widget.launcher;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;

import androidx.annotation.NonNull;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

import dezz.status.widget.Preferences;
import dezz.status.widget.StartupWorkCoordinator;
import dezz.status.widget.diagnostics.DiagnosticJournal;
import dezz.status.widget.phone.PhoneConnectionJournal;

/**
 * Captures the pre-boot media target and schedules a bounded, idempotent MEDIA_PLAY retry.
 *
 * <p>The target is frozen as soon as the boot broadcast arrives. This matters because an OEM
 * player may expose a temporary PAUSED session while Android is still starting; that new callback
 * must not overwrite the "was playing before shutdown" decision for the current boot.</p>
 */
public final class MediaAutoResumeController {
    public static final String ACTION_RESUME =
            "dezz.status.widget.action.RESUME_LAST_MEDIA_AFTER_BOOT";
    public static final String EXTRA_BOOT_TOKEN = "boot_token";
    public static final String EXTRA_ATTEMPT = "attempt";

    private static final String TAG = "MediaAutoResume";
    private static final String PREFS = "launcher_media_auto_resume_state";
    private static final String KEY_CAPTURE_TOKEN = "captureToken";
    private static final String KEY_CAPTURE_ELAPSED = "captureElapsed";
    private static final String KEY_LAST_LIFECYCLE_ELAPSED = "lastLifecycleElapsed";
    private static final String KEY_PLAN_ANCHOR_ELAPSED = "planAnchorElapsed";
    private static final String KEY_CAPTURE_ACTION = "captureAction";
    private static final String KEY_CAPTURE_BOOT_COUNT = "captureBootCount";
    private static final String KEY_CAPTURE_HISTORY_PACKAGE = "captureHistoryPackage";
    private static final String KEY_CAPTURE_HISTORY_WAS_PLAYING = "captureHistoryWasPlaying";
    private static final String KEY_BOOT_TOKEN = "bootToken";
    private static final String KEY_TARGET_PACKAGE = "targetPackage";
    private static final String KEY_TARGET_ELAPSED = "targetElapsed";
    private static final String KEY_NEXT_ATTEMPT = "nextAttempt";
    private static final String KEY_OBSERVATION_KICK_ELAPSED = "observationKickElapsed";
    private static final String KEY_FIRST_COMMAND_ELAPSED = "firstCommandElapsed";
    private static final String KEY_LAST_COMMAND_ELAPSED = "lastCommandElapsed";
    private static final String KEY_YANDEX_BROWSER_BOOTSTRAP_REQUESTED =
            "yandexBrowserBootstrapRequested";
    private static final String KEY_YANDEX_RECEIVER_COMMAND_SENT =
            "yandexReceiverCommandSent";
    private static final String KEY_YANDEX_RECEIVER_COMMAND_ELAPSED =
            "yandexReceiverCommandElapsed";
    private static final String KEY_YANDEX_SESSION_PLAY_ATTEMPTED =
            "yandexSessionPlayAttempted";
    private static final String KEY_YANDEX_RECEIVER_ATTEMPTS = "yandexReceiverAttempts";
    private static final String KEY_COMPLETED = "completed";
    private static final int REQUEST_CODE = 0x4D41;
    /** mSaver's field-proven bounded policy: one initial PLAY plus four 10-second retries. */
    private static final int MAX_ATTEMPTS = 5;
    private static final java.util.concurrent.atomic.AtomicReference<MediaResumeCommand.PlayedSession>
            PLAYED_SESSION = new java.util.concurrent.atomic.AtomicReference<>();
    private static final long RETRY_DELAY_MS = 10_000L;
    /** One initial exact PLAY plus bounded recovery while the Yandex process is cold-starting. */
    private static final int YANDEX_MAX_ATTEMPTS = 24;
    private static final long YANDEX_SESSION_POLL_MS = 5_000L;
    /** Let the exact foreground receiver create Yandex's process/session before browser fallback. */
    private static final long YANDEX_RECEIVER_GRACE_MS = 10_000L;
    private static final int YANDEX_FAST_SESSION_POLL_ATTEMPTS = 8;
    /** A package-scoped PLAY is idempotent, so verify/retry it without a 30-second gap. */
    private static final long YANDEX_FAST_RECEIVER_RETRY_MS = 2_000L;
    private static final String YANDEX_MUSIC_PACKAGE = "ru.yandex.music";
    /**
     * AlarmManager remains the durable process-death fallback. This timer is the hot path: it is
     * not serialized behind WidgetService/startup work and therefore fires at the user-selected
     * boot boundary even while the launcher is still constructing its UI.
     */
    private static final ScheduledExecutorService EXACT_TIMER =
            Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
                @Override public Thread newThread(@NonNull Runnable runnable) {
                    Thread thread = new Thread(runnable, "natro-media-resume");
                    thread.setDaemon(true);
                    thread.setPriority(Thread.NORM_PRIORITY + 1);
                    return thread;
                }
            });
    private static final Object EXECUTION_LOCK = new Object();
    private static final Object TIMER_LOCK = new Object();
    private static ScheduledFuture<?> inProcessTimer;
    private static final java.util.concurrent.atomic.AtomicLong MANUAL_GENERATION =
            new java.util.concurrent.atomic.AtomicLong();
    private static volatile long captureManualGeneration;

    /** User transport controls revoke queued boot PLAY, including a late browser callback. */
    public static void onManualTransportControl(@NonNull Context context) {
        NavigatorAliceAction.onManualTransportControl();
        long manual = MANUAL_GENERATION.incrementAndGet();
        Context app = applicationContext(context);
        // Never wait for SharedPreferences disk loading on the physical MEDIA command lane.
        long capture = captureManualGeneration;
        EXACT_TIMER.execute(() -> {
            if (manual == MANUAL_GENERATION.get() && captureManualGeneration == capture
                    && capture != manual
                    && !state(app).getBoolean(KEY_COMPLETED, true)) complete(app, "manual_transport_control");
        });
    }

    static java.util.function.BooleanSupplier browserPlayPermit(Context context, boolean boot) {
        Context app = applicationContext(context);
        return browserPlayPermit(app, boot, state(app).getLong(KEY_CAPTURE_TOKEN, Long.MIN_VALUE));
    }

    private static java.util.function.BooleanSupplier browserPlayPermit(Context app, boolean boot,
                                                                        long capture) {
        long manual = MANUAL_GENERATION.get();
        java.util.function.BooleanSupplier owner = () -> manual == MANUAL_GENERATION.get() && (!boot
                || (captureManualGeneration == manual
                && state(app).getLong(KEY_CAPTURE_TOKEN, Long.MIN_VALUE) == capture
                && !state(app).getBoolean(KEY_COMPLETED, true)
                && !state(app).getBoolean(KEY_YANDEX_SESSION_PLAY_ATTEMPTED, false)
                && new Preferences(app).launcherMediaAutoResumeEnabled.get()));
        return boot ? new BootPlayPermit(owner, () -> MediaAutoResumeWifi.connected(app)) : owner;
    }

    static MediaResumeCommand.DispatchTrace guardedBrowserDispatch(Context context,
            java.util.function.BooleanSupplier permit,
            java.util.function.Supplier<MediaResumeCommand.DispatchTrace> dispatch) {
        synchronized (EXECUTION_LOCK) {
            SharedPreferences plan = state(applicationContext(context));
            long owner = plan.getLong(KEY_CAPTURE_TOKEN, Long.MIN_VALUE);
            if (!permit.getAsBoolean()) return null;
            MediaResumeCommand.DispatchTrace trace = dispatch.get();
            // Session / transport Binder calls can outlive their boot and manual owner.
            if (owner != plan.getLong(KEY_CAPTURE_TOKEN, Long.MIN_VALUE)
                    || captureManualGeneration != MANUAL_GENERATION.get()) return trace;
            if (trace.result == MediaResumeCommand.Result.WAITING_FOR_WIFI) {
                waitForBrowserWifi(context, permit);
            } else {
                onYandexBrowserSessionDispatch(context, trace.result);
                if (trace.result == MediaResumeCommand.Result.SESSION_COMMAND
                        && trace.playedSession != null && !plan.getBoolean(KEY_COMPLETED, true)
                        && owner == plan.getLong(KEY_CAPTURE_TOKEN, Long.MIN_VALUE)) {
                    long returnedAt = plan.getLong(KEY_LAST_COMMAND_ELAPSED, Long.MIN_VALUE);
                    if (returnedAt >= 0) {
                        MediaResumeCommand.PlayedSession observed = new MediaResumeCommand.PlayedSession(
                                owner, returnedAt, trace.playedSession);
                        PLAYED_SESSION.set(observed);
                        try {
                            EXACT_TIMER.schedule(() -> PLAYED_SESSION.compareAndSet(observed, null),
                                    MediaResumeCommand.PlayedSession.WINDOW_MS, TimeUnit.MILLISECONDS);
                        } catch (RuntimeException unavailable) {
                            PLAYED_SESSION.compareAndSet(observed, null);
                        }
                    }
                }
            }
            return trace;
        }
    }

    /** A lost connection invalidates preparation, not the original startup deadline.
     * A superseded request must not arm callbacks for a newer plan or manual playback. */
    static void waitForBrowserWifi(Context context, java.util.function.BooleanSupplier permit) {
        synchronized (EXECUTION_LOCK) {
            if (!permit.getAsBoolean()) return;
            Context app = applicationContext(context);
            SharedPreferences plan = state(app);
            long token = plan.getLong(KEY_BOOT_TOKEN, Long.MIN_VALUE);
            if (token == Long.MIN_VALUE || token != plan.getLong(KEY_CAPTURE_TOKEN, Long.MIN_VALUE)
                    || plan.getBoolean(KEY_COMPLETED, true)) return;
            plan.edit().putBoolean(KEY_YANDEX_BROWSER_BOOTSTRAP_REQUESTED, false).apply();
            waitForWifi(app, plan, token, plan.getInt(KEY_NEXT_ATTEMPT, 0), YANDEX_MUSIC_PACKAGE);
        }
    }

    private MediaAutoResumeController() {}

    /**
     * Freezes only the tiny device-protected playback edge at the lifecycle boundary. No launcher
     * Preferences migration, PackageManager query or media command is allowed here. LOCKED_BOOT
     * and BOOT_COMPLETED for one kernel boot share the first snapshot. Repeated ECARX QuickBoot
     * broadcasts inside one continuous startup burst also share it and cannot reset the timer.
     */
    public static long captureBootHistorySnapshot(@NonNull Context context,
                                                  @NonNull String action) {
        Context app = applicationContext(context);
        SharedPreferences state = state(app);
        long now = SystemClock.elapsedRealtime();
        int bootCount = currentBootCount(app);
        long previousElapsed = state.getLong(KEY_CAPTURE_ELAPSED, Long.MIN_VALUE);
        long previousLifecycleElapsed = state.getLong(
                KEY_LAST_LIFECYCLE_ELAPSED, previousElapsed);
        int previousBootCount = state.getInt(KEY_CAPTURE_BOOT_COUNT, Integer.MIN_VALUE);
        String previousAction = state.getString(KEY_CAPTURE_ACTION, "");
        long delta = previousLifecycleElapsed == Long.MIN_VALUE
                ? Long.MAX_VALUE : now - previousLifecycleElapsed;
        boolean differentKnownBootCount = bootCount >= 0 && previousBootCount >= 0
                && bootCount != previousBootCount;
        long previousToken = state.getLong(KEY_CAPTURE_TOKEN, 0L);
        if (previousToken != 0L && MediaAutoResumeLifecyclePolicy.shouldCoalesce(
                previousAction, action, differentKnownBootCount, delta)) {
            boolean moveAnchor = MediaAutoResumeLifecyclePolicy.shouldMovePlanAnchor(
                    previousAction, action);
            SharedPreferences.Editor duplicate = state.edit()
                    .putLong(KEY_LAST_LIFECYCLE_ELAPSED, now)
                    .putString(KEY_CAPTURE_ACTION, action);
            if (moveAnchor) duplicate.putLong(KEY_PLAN_ANCHOR_ELAPSED, now);
            duplicate.apply();
            PhoneConnectionJournal.append("media-auto-resume",
                    "trace event=lifecycle_coalesced, action=" + action
                            + ", token=" + previousToken
                            + ", previousAction=" + previousAction
                            + ", sincePreviousMs=" + delta
                            + ", anchorMoved=" + moveAnchor
                            + ", elapsed=" + now);
            return previousToken;
        }

        MediaPlaybackHistoryStore.Snapshot history = MediaPlaybackHistoryStore.read(app);
        MediaAutoResumeWifi.stop();
        long captureToken = previousToken == Long.MAX_VALUE ? 1L : previousToken + 1L;
        captureManualGeneration = MANUAL_GENERATION.get();
        state.edit()
                .putLong(KEY_CAPTURE_TOKEN, captureToken)
                .putLong(KEY_CAPTURE_ELAPSED, now)
                .putLong(KEY_LAST_LIFECYCLE_ELAPSED, now)
                .putLong(KEY_PLAN_ANCHOR_ELAPSED, now)
                .putString(KEY_CAPTURE_ACTION, action)
                .putInt(KEY_CAPTURE_BOOT_COUNT, bootCount)
                .putString(KEY_CAPTURE_HISTORY_PACKAGE, history.packageName)
                .putBoolean(KEY_CAPTURE_HISTORY_WAS_PLAYING, history.wasPlaying)
                .putLong(KEY_OBSERVATION_KICK_ELAPSED, Long.MIN_VALUE)
                .putLong(KEY_FIRST_COMMAND_ELAPSED, Long.MIN_VALUE)
                .putLong(KEY_LAST_COMMAND_ELAPSED, Long.MIN_VALUE)
                .putBoolean(KEY_YANDEX_BROWSER_BOOTSTRAP_REQUESTED, false)
                .putInt(KEY_YANDEX_RECEIVER_ATTEMPTS, 0)
                .putBoolean(KEY_YANDEX_RECEIVER_COMMAND_SENT, false)
                .putLong(KEY_YANDEX_RECEIVER_COMMAND_ELAPSED, Long.MIN_VALUE)
                .putBoolean(KEY_YANDEX_SESSION_PLAY_ATTEMPTED, false)
                .putBoolean(KEY_COMPLETED, false)
                .apply();
        // A queued retry from the previous standard/QuickBoot lifecycle must never cross the new
        // capture boundary. The token check is the second, callback-time barrier.
        cancelInProcessTimer();
        cancelAlarm(app);
        Log.i(TAG, "Frozen media history for lifecycle token=" + captureToken
                + " package=" + history.packageName + " playing=" + history.wasPlaying);
        PhoneConnectionJournal.append("media-auto-resume",
                "trace event=lifecycle_captured, token=" + captureToken
                        + ", action=" + action
                        + ", bootCount=" + bootCount
                        + ", historyPackage=" + history.packageName
                        + ", playing=" + history.wasPlaying
                        + ", elapsed=" + now);
        return captureToken;
    }

    /**
     * Captures and arms the absolute deadline directly at the BroadcastReceiver boundary.
     *
     * <p>This deliberately does not enqueue behind the command/timer lane. Real KX11 traces
     * showed that PackageManager work from an older media attempt could occupy that lane for
     * 5-6 seconds, so a configured three-second delay did not even begin until much later.</p>
     */
    public static void armAtReceiverBoundary(@NonNull Context context,
                                             @NonNull String action) {
        if (!MediaAutoResumeLifecyclePolicy.isLifecycleAction(action)) return;
        Context exactApp = applicationContext(context);
        long receiverAt = SystemClock.elapsedRealtime();
        PhoneConnectionJournal.append("media-auto-resume",
                "trace event=receiver_boundary_enqueue, action=" + action
                        + ", elapsed=" + receiverAt);
        long enteredAt = SystemClock.elapsedRealtime();
        PhoneConnectionJournal.append("media-auto-resume",
                "trace event=receiver_boundary_dequeue, action=" + action
                        + ", queueWaitMs=" + Math.max(0L, enteredAt - receiverAt)
                        + ", route=inline, elapsed=" + enteredAt);
        try {
            captureBootHistorySnapshot(exactApp, action);
            if (playerBoundaryReady(exactApp, action)) {
                scheduleAfterBoot(exactApp);
            }
        } catch (RuntimeException failure) {
            Log.e(TAG, "Could not arm media resume at lifecycle boundary action="
                    + action, failure);
        }
    }

    /** Called at the receiver boundary; the delayed media phase may idempotently re-arm it. */
    public static void scheduleAfterBoot(@NonNull Context context) {
        Context app = applicationContext(context);
        SharedPreferences state = state(app);
        long enteredAt = SystemClock.elapsedRealtime();
        long captureToken = state.getLong(KEY_CAPTURE_TOKEN, 0L);
        if (captureToken == 0L) {
            captureToken = captureBootHistorySnapshot(app, Intent.ACTION_BOOT_COMPLETED);
            state = state(app);
        }
        String captureAction = state.getString(KEY_CAPTURE_ACTION, "");
        if (!playerBoundaryReady(app, captureAction)) {
            PhoneConnectionJournal.append("media-auto-resume",
                    "trace event=plan_deferred, reason=player_boot_gate, token="
                            + captureToken + ", action=" + captureAction
                            + ", sinceCaptureMs=" + elapsedSince(state,
                            KEY_CAPTURE_ELAPSED, enteredAt));
            return;
        }
        if (state.getLong(KEY_BOOT_TOKEN, Long.MIN_VALUE) == captureToken) {
            if (!state.getBoolean(KEY_COMPLETED, false)) {
                long targetElapsed = state.getLong(KEY_TARGET_ELAPSED, 0L);
                int nextAttempt = state.getInt(KEY_NEXT_ATTEMPT, 0);
                if (targetElapsed > 0L) {
                    schedule(app, captureToken, nextAttempt,
                            Math.max(0L, targetElapsed - SystemClock.elapsedRealtime()),
                            "existing_plan_rearm");
                }
            }
            return;
        }
        Preferences preferences = new Preferences(app);
        if (!preferences.launcherMediaAutoResumeEnabled.get()) {
            PhoneConnectionJournal.append("media-auto-resume",
                    "trace event=plan_skipped, reason=disabled, token=" + captureToken
                            + ", sinceCaptureMs=" + elapsedSince(state,
                            KEY_CAPTURE_ELAPSED, enteredAt));
            cancel(app);
            return;
        }
        String frozenHistoryPackage = state.getString(KEY_CAPTURE_HISTORY_PACKAGE, "");
        boolean frozenHistoryWasPlaying = state.getBoolean(
                KEY_CAPTURE_HISTORY_WAS_PLAYING, false);
        boolean fixedPlayer = preferences.launcherMediaFixedPlayerEnabled.get();
        String fixedPackage = preferences.launcherMediaFixedPlayerPackage.get();
        if (!MediaPlaybackTargetPolicy.shouldAutoResume(fixedPlayer, fixedPackage,
                frozenHistoryPackage, frozenHistoryWasPlaying)) {
            Log.i(TAG, "Auto-resume skipped: there is no eligible target player");
            PhoneConnectionJournal.append("media-auto-resume",
                    "trace event=plan_skipped, reason=no_eligible_target, token="
                            + captureToken + ", fixed=" + fixedPlayer
                            + ", historyPlaying=" + frozenHistoryWasPlaying
                            + ", historyPackage=" + frozenHistoryPackage
                            + ", sinceCaptureMs=" + elapsedSince(state,
                            KEY_CAPTURE_ELAPSED, enteredAt));
            cancel(app);
            return;
        }
        String target = MediaPlaybackTargetPolicy.resolve(fixedPlayer, fixedPackage,
                frozenHistoryPackage);
        state.edit()
                .putLong(KEY_BOOT_TOKEN, captureToken)
                .putString(KEY_TARGET_PACKAGE, target)
                .putBoolean(KEY_YANDEX_BROWSER_BOOTSTRAP_REQUESTED, false)
                .putInt(KEY_YANDEX_RECEIVER_ATTEMPTS, 0)
                .putBoolean(KEY_YANDEX_RECEIVER_COMMAND_SENT, false)
                .putLong(KEY_YANDEX_RECEIVER_COMMAND_ELAPSED, Long.MIN_VALUE)
                .putBoolean(KEY_YANDEX_SESSION_PLAY_ATTEMPTED, false)
                .putBoolean(KEY_COMPLETED, false)
                .apply();
        int delaySeconds = clamp(preferences.launcherMediaAutoResumeDelaySeconds.get(), 0, 60);
        long planAnchorElapsed = state.getLong(
                KEY_PLAN_ANCHOR_ELAPSED, SystemClock.elapsedRealtime());
        long targetElapsed = planAnchorElapsed + Math.max(delaySeconds * 1_000L,
                StartupWorkCoordinator.mediaAutoResumeMinimumDelayMillis());
        long delayMillis = Math.max(0L, targetElapsed - SystemClock.elapsedRealtime());
        schedule(app, captureToken, 0, delayMillis, "initial_plan");
        // Warm only local code and one random request ID during the user's delay.
        // No player, provider, token or network is touched before the actual gate.
        if (delayMillis > 0 && YANDEX_MUSIC_PACKAGE.equals(target))
            java.util.concurrent.CompletableFuture.runAsync(NatroMusicBootstrap::prepareLocal);
        Log.i(TAG, "Scheduled auto-resume for " + target
                + " after " + (delayMillis / 1_000L) + " s");
        PhoneConnectionJournal.append("media-auto-resume",
                "trace event=plan_created, token=" + captureToken
                        + ", target=" + target
                        + ", configuredDelayMs=" + (delaySeconds * 1_000L)
                        + ", minimumDelayMs="
                        + StartupWorkCoordinator.mediaAutoResumeMinimumDelayMillis()
                        + ", anchorAgeMs=" + Math.max(0L, enteredAt - planAnchorElapsed)
                        + ", remainingMs=" + delayMillis
                        + ", targetElapsed=" + targetElapsed);
    }

    static void execute(@NonNull Context context, long bootToken, int attempt) {
        synchronized (EXECUTION_LOCK) {
            executeSerialized(context, bootToken, attempt);
        }
    }

    private static void waitForWifi(Context app, SharedPreferences state, long bootToken,
                                    int attempt, String target) {
        long executeAt = SystemClock.elapsedRealtime();
        long planned = state.getLong(KEY_TARGET_ELAPSED, executeAt);
        MediaAutoResumeWifi.Wait wait = MediaAutoResumeWifi.offline(bootToken, executeAt, planned);
        if (wait != MediaAutoResumeWifi.Wait.DUPLICATE) {
            schedule(app, bootToken, attempt, 5_000L, "wifi_wait_fallback");
            PhoneConnectionJournal.append("media-auto-resume",
                    "trace event=waiting_for_wifi, token="+bootToken+", configured_delay_elapsed=true");
        }
        // Re-arm even after a transient connection that vanished before dispatch.
        MediaAutoResumeWifi.await(app, () -> EXACT_TIMER.execute(() -> execute(app, bootToken, attempt)),
                (probe, delay) -> EXACT_TIMER.schedule(probe, delay, TimeUnit.MILLISECONDS));
        if (wait == MediaAutoResumeWifi.Wait.FIRST && YANDEX_MUSIC_PACKAGE.equals(target)) {
            DiagnosticJournal.infoAsync("music-bootstrap", "stage=wifi_wait_started, since_capture_ms="
                    + elapsedSince(state, KEY_CAPTURE_ELAPSED, executeAt));
        }
    }

    private static void executeSerialized(@NonNull Context context, long bootToken, int attempt) {
        if (dezz.status.widget.backup.BackupMaintenance.suppressAutomaticPlayback()) return;
        Context app = applicationContext(context);
        SharedPreferences state = state(app);
        long executeAt = SystemClock.elapsedRealtime();
        boolean completed = state.getBoolean(KEY_COMPLETED, false);
        long plannedBootToken = state.getLong(KEY_BOOT_TOKEN, Long.MIN_VALUE);
        long captureToken = state.getLong(KEY_CAPTURE_TOKEN, Long.MIN_VALUE);
        int plannedAttempt = state.getInt(KEY_NEXT_ATTEMPT, -1);
        if (completed || captureManualGeneration != MANUAL_GENERATION.get()
                || plannedBootToken != bootToken || captureToken != bootToken
                || plannedAttempt != attempt) {
            PhoneConnectionJournal.append("media-auto-resume",
                    "trace event=attempt_rejected, token=" + bootToken
                            + ", attempt=" + (attempt + 1)
                            + ", completed=" + completed
                            + ", plannedToken=" + plannedBootToken
                            + ", captureToken=" + captureToken
                            + ", plannedAttempt=" + (plannedAttempt + 1)
                            + ", elapsed=" + executeAt);
            return;
        }
        Preferences preferences = new Preferences(app);
        if (!preferences.launcherMediaAutoResumeEnabled.get()) {
            complete(app, "disabled_before_dispatch");
            return;
        }
        String target = state.getString(KEY_TARGET_PACKAGE, "").trim();
        if (target.isEmpty()) {
            complete(app, "empty_target_before_dispatch");
            return;
        }

        long planned = state.getLong(KEY_TARGET_ELAPSED, executeAt);
        // All retries before actual PLAY must pass the same connectivity check.
        // Once a session accepted PLAY only observe it, even if Wi-Fi drops later.
        boolean observing = YANDEX_MUSIC_PACKAGE.equals(target)
                && state.getBoolean(KEY_YANDEX_SESSION_PLAY_ATTEMPTED, false);
        // During the provider's asynchronous cold start there is no second command
        // to send. Avoid holding EXECUTION_LOCK across another network enumeration
        // just as the token callback becomes ready. Keep the alarm and retry budget.
        boolean preparing = !observing && YANDEX_MUSIC_PACKAGE.equals(target)
                && attempt > 0 && NatroMusicBootstrap.preparing();
        if (!observing && !preparing && !MediaAutoResumeWifi.connected(app)) {
            waitForWifi(app, state, bootToken, attempt, target);
            return;
        }
        String wifiTiming = null;
        if (!preparing && !observing && YANDEX_MUSIC_PACKAGE.equals(target)) {
            long connectedAt = SystemClock.elapsedRealtime();
            wifiTiming = MediaAutoResumeWifi.release(bootToken, connectedAt, attempt == 0);
            if (wifiTiming != null) {
                DiagnosticJournal.infoAsync("music-bootstrap", "stage=wifi_connected, " + wifiTiming
                        + ", since_capture_ms=" + elapsedSince(state, KEY_CAPTURE_ELAPSED, connectedAt));
            }
        } else if (!preparing) {
            MediaAutoResumeWifi.stop();
        }
        long lateness = Math.max(0L, executeAt - planned);
        long dispatchStartedAt = SystemClock.elapsedRealtime();
        boolean yandexBootRecovery = YANDEX_MUSIC_PACKAGE.equals(target);
        boolean yandexBrowserBootstrapRequested = state.getBoolean(
                KEY_YANDEX_BROWSER_BOOTSTRAP_REQUESTED, false);
        boolean yandexReceiverCommandSent = state.getBoolean(
                KEY_YANDEX_RECEIVER_COMMAND_SENT, false);
        long yandexReceiverCommandElapsed = state.getLong(
                KEY_YANDEX_RECEIVER_COMMAND_ELAPSED, Long.MIN_VALUE);
        boolean yandexReceiverGraceActive = yandexReceiverCommandElapsed != Long.MIN_VALUE
                && dispatchStartedAt >= yandexReceiverCommandElapsed
                && dispatchStartedAt - yandexReceiverCommandElapsed
                < YANDEX_RECEIVER_GRACE_MS;
        boolean yandexSessionPlayAttempted = state.getBoolean(
                KEY_YANDEX_SESSION_PLAY_ATTEMPTED, false);
        boolean yandexColdStartRouteRequested = yandexReceiverCommandSent
                || yandexBrowserBootstrapRequested;
        // mSaver 2.7 uses the exported receiver when it is discoverable and only falls back to
        // MediaBrowser when that route is unavailable. Do the same sequentially: racing both
        // paths made Yandex publish a permanently STATE_NONE session in KX11 road traces.
        boolean requestYandexBrowserBootstrap = yandexBootRecovery
                && yandexReceiverCommandSent
                && !yandexReceiverGraceActive
                && !yandexBrowserBootstrapRequested;
        // Once the exact session accepted PLAY, retries are observations only. In the
        // 12-Nov trace the session remained NONE, then BUFFERING; neither authorizes
        // a second PLAY or a switch to the media-button receiver.
        MediaResumeCommand.DispatchTrace trace;
        if (preparing) {
            trace = MediaResumeCommand.preparationPending();
        } else if (yandexBootRecovery && yandexSessionPlayAttempted) {
            MediaResumeCommand.PlayedSession session = PLAYED_SESSION.get();
            trace = session == null ? null : session.observe(bootToken, dispatchStartedAt);
            if (trace == null) trace = MediaResumeCommand.observePlayback(app, target);
        } else {
            trace = MediaResumeCommand.playWithTrace(
                    app, target, yandexBootRecovery,
                    requestYandexBrowserBootstrap, yandexColdStartRouteRequested,
                    YandexColdSessionPolicy.unreadyPlayReserved(
                            yandexSessionPlayAttempted, yandexBrowserBootstrapRequested),
                    YandexColdSessionPolicy.retryReceiver(yandexReceiverCommandSent,
                            yandexReceiverGraceActive, yandexBrowserBootstrapRequested,
                            yandexSessionPlayAttempted,
                            state.getInt(KEY_YANDEX_RECEIVER_ATTEMPTS, yandexReceiverCommandSent ? 1 : 0)),
                    browserPlayPermit(app, true, bootToken));
        }
        if (trace.result == MediaResumeCommand.Result.PLAY_CANCELLED
                || bootToken != state.getLong(KEY_CAPTURE_TOKEN, Long.MIN_VALUE)
                || bootToken != state.getLong(KEY_BOOT_TOKEN, Long.MIN_VALUE)
                || state.getBoolean(KEY_COMPLETED, true)
                || captureManualGeneration != MANUAL_GENERATION.get()) return;
        if (trace.result == MediaResumeCommand.Result.WAITING_FOR_WIFI) {
            waitForWifi(app, state, bootToken, attempt, target);
            return;
        }
        if (preparing) {
            // This tick did not dispatch or check connectivity. Keep the same attempt,
            // even if Wi-Fi vanished while waiting. The provider's original 45 s
            // deadline in Request.allowed() is independent of these timer deliveries.
            // Both the alarm and the process timer can deliver the same old tick.
            if (executeAt >= planned) {
                schedule(app, bootToken, attempt, retryDelayMillis(target, attempt, trace.result),
                        "paired_preparation_wait");
            }
            return;
        }
        long dispatchFinishedAt = SystemClock.elapsedRealtime();
        SharedPreferences.Editor commandTiming = state.edit();
        recordPlayReturn(state, commandTiming, trace.result, dispatchFinishedAt);
        if (YANDEX_MUSIC_PACKAGE.equals(target)
                && trace.result == MediaResumeCommand.Result.RECEIVER_COMMAND) {
            // Retry only after the grace period when no usable browser endpoint exists.
            // Five exact PLAY presses total; never race an active browser/session command.
            commandTiming.putInt(KEY_YANDEX_RECEIVER_ATTEMPTS,
                            state.getInt(KEY_YANDEX_RECEIVER_ATTEMPTS, yandexReceiverCommandSent ? 1 : 0) + 1)
                    .putBoolean(KEY_YANDEX_RECEIVER_COMMAND_SENT, true)
                    .putLong(KEY_YANDEX_RECEIVER_COMMAND_ELAPSED, dispatchFinishedAt);
        }
        if (YANDEX_MUSIC_PACKAGE.equals(target)
                && trace.result == MediaResumeCommand.Result.BROWSER_BOOTSTRAP) {
            commandTiming.putBoolean(KEY_YANDEX_BROWSER_BOOTSTRAP_REQUESTED, true);
        }
        if (YANDEX_MUSIC_PACKAGE.equals(target)
                && trace.result == MediaResumeCommand.Result.SESSION_COMMAND) {
            commandTiming.putBoolean(KEY_YANDEX_SESSION_PLAY_ATTEMPTED, true);
        }
        commandTiming.apply();
        PhoneConnectionJournal.append("media-auto-resume",
                "trace event=command_dispatched, token=" + bootToken
                        + ", attempt=" + (attempt + 1)
                        + ", target=" + target
                        + ", result=" + trace.result
                        + ", plannedLatenessMs=" + lateness
                        + ", sinceCaptureMs=" + elapsedSince(state,
                        KEY_CAPTURE_ELAPSED, dispatchStartedAt)
                        + ", sincePlanAnchorMs=" + elapsedSince(state,
                        KEY_PLAN_ANCHOR_ELAPSED, dispatchStartedAt)
                        + ", dispatchDurationMs="
                        + Math.max(0L, dispatchFinishedAt - dispatchStartedAt)
                        + (wifiTiming == null ? "" : ", " + wifiTiming)
                        + ", " + trace.detail);
        if (trace.result == MediaResumeCommand.Result.ALREADY_PLAYING) {
            Log.i(TAG, "Playback is already active; no duplicate command sent");
            complete(app, "already_playing_at_dispatch");
            return;
        }

        int nextAttempt = attempt + 1;
        if (nextAttempt < maxAttempts(target)) {
            long retryDelay = retryDelayMillis(target, attempt, trace.result);
            schedule(app, bootToken, nextAttempt, retryDelay,
                    attempt == 0 && YANDEX_MUSIC_PACKAGE.equals(target)
                            ? "cold_start_verification" : "command_retry");
            Log.i(TAG, "Media resume attempt " + (attempt + 1) + " for " + target
                    + " returned " + trace.result + "; retry scheduled");
            return;
        }
        Log.i(TAG, "Media resume attempts finished for " + target + ": " + trace.result);
        complete(app, "attempt_limit_" + trace.result);
    }

    private static void schedule(@NonNull Context app, long bootToken, int attempt,
                                 long delayMillis) {
        schedule(app, bootToken, attempt, delayMillis, "unspecified");
    }

    private static void schedule(@NonNull Context app, long bootToken, int attempt,
                                 long delayMillis, @NonNull String source) {
        long scheduledAt = SystemClock.elapsedRealtime();
        long boundedDelay = Math.max(0L, delayMillis);
        long triggerElapsed = scheduledAt + boundedDelay;
        state(app).edit()
                .putLong(KEY_TARGET_ELAPSED, triggerElapsed)
                .putInt(KEY_NEXT_ATTEMPT, attempt)
                .apply();
        scheduleInProcess(app, bootToken, attempt, delayMillis);
        Intent intent = new Intent(app, MediaAutoResumeReceiver.class)
                .setAction(ACTION_RESUME)
                .putExtra(EXTRA_BOOT_TOKEN, bootToken)
                .putExtra(EXTRA_ATTEMPT, attempt);
        PendingIntent pending = PendingIntent.getBroadcast(app, REQUEST_CODE, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager alarms = app.getSystemService(AlarmManager.class);
        if (alarms == null) {
            Log.w(TAG, "AlarmManager unavailable");
            PhoneConnectionJournal.append("media-auto-resume",
                    "trace event=timer_scheduled, source=" + source
                            + ", token=" + bootToken + ", attempt=" + (attempt + 1)
                            + ", delayMs=" + boundedDelay
                            + ", triggerElapsed=" + triggerElapsed
                            + ", inProcess=true, alarm=unavailable");
            return;
        }
        String alarmRoute = "exact";
        String alarmError = "none";
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    && !alarms.canScheduleExactAlarms()) {
                alarmRoute = "inexact_allow_idle_no_permission";
                alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,
                        triggerElapsed, pending);
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmRoute = "exact_allow_idle";
                alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,
                        triggerElapsed, pending);
            } else {
                alarms.setExact(AlarmManager.ELAPSED_REALTIME_WAKEUP,
                        triggerElapsed, pending);
            }
        } catch (SecurityException exactAlarmDenied) {
            alarmRoute = "inexact_allow_idle_security_fallback";
            try {
                alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,
                        triggerElapsed, pending);
            } catch (RuntimeException fallbackFailure) {
                alarmRoute = "failed";
                alarmError = fallbackFailure.getClass().getSimpleName();
                Log.w(TAG, "Could not schedule media auto-resume fallback", fallbackFailure);
            }
        } catch (RuntimeException failure) {
            alarmRoute = "failed";
            alarmError = failure.getClass().getSimpleName();
            Log.w(TAG, "Could not schedule media auto-resume", failure);
        }
        PhoneConnectionJournal.append("media-auto-resume",
                "trace event=timer_scheduled, source=" + source
                        + ", token=" + bootToken + ", attempt=" + (attempt + 1)
                        + ", delayMs=" + boundedDelay
                        + ", scheduledElapsed=" + scheduledAt
                        + ", triggerElapsed=" + triggerElapsed
                        + ", inProcess=true, alarm=" + alarmRoute
                        + ", alarmError=" + alarmError);
    }

    private static void scheduleInProcess(@NonNull Context app, long bootToken, int attempt,
                                          long delayMillis) {
        synchronized (TIMER_LOCK) {
            boolean replaced = inProcessTimer != null;
            if (inProcessTimer != null) inProcessTimer.cancel(false);
            Context exactApp = applicationContext(app);
            long scheduledAt = SystemClock.elapsedRealtime();
            long triggerElapsed = scheduledAt + Math.max(0L, delayMillis);
            inProcessTimer = EXACT_TIMER.schedule(
                    () -> {
                        long deliveredAt = SystemClock.elapsedRealtime();
                        PhoneConnectionJournal.append("media-auto-resume",
                                "trace event=in_process_timer_delivery, token=" + bootToken
                                        + ", attempt=" + (attempt + 1)
                                        + ", latenessMs="
                                        + Math.max(0L, deliveredAt - triggerElapsed)
                                        + ", elapsed=" + deliveredAt);
                        execute(exactApp, bootToken, attempt);
                    },
                    Math.max(0L, delayMillis), TimeUnit.MILLISECONDS);
            PhoneConnectionJournal.append("media-auto-resume",
                    "trace event=in_process_timer_armed, token=" + bootToken
                            + ", attempt=" + (attempt + 1)
                            + ", replaced=" + replaced
                            + ", delayMs=" + Math.max(0L, delayMillis)
                            + ", triggerElapsed=" + triggerElapsed);
        }
    }

    /** Preparation and observation are not commands. Use the return of the actual
     * dispatch on either path, never a network poll, a bind, or an already-playing session. */
    static void recordPlayReturn(SharedPreferences plan, SharedPreferences.Editor timing,
                                 MediaResumeCommand.Result result, long now) {
        if (result != MediaResumeCommand.Result.SESSION_COMMAND
                && result != MediaResumeCommand.Result.RECEIVER_COMMAND) return;
        if (plan.getLong(KEY_FIRST_COMMAND_ELAPSED, Long.MIN_VALUE) == Long.MIN_VALUE)
            timing.putLong(KEY_FIRST_COMMAND_ELAPSED, now);
        timing.putLong(KEY_LAST_COMMAND_ELAPSED, now);
    }

    /** Records the exact-session PLAY issued from a MediaBrowser callback. */
    static void onYandexBrowserSessionDispatch(@NonNull Context context,
                                               @NonNull MediaResumeCommand.Result result) {
        Context app = applicationContext(context);
        SharedPreferences snapshot = state(app);
        if (snapshot.getBoolean(KEY_COMPLETED, true)
                || !YANDEX_MUSIC_PACKAGE.equals(snapshot.getString(
                KEY_TARGET_PACKAGE, "").trim())) return;
        if (result == MediaResumeCommand.Result.SESSION_COMMAND) {
            SharedPreferences.Editor timing = snapshot.edit();
            recordPlayReturn(snapshot, timing, result, SystemClock.elapsedRealtime());
            timing.putBoolean(KEY_YANDEX_SESSION_PLAY_ATTEMPTED, true).apply();
            onPlaybackObservation(app, YANDEX_MUSIC_PACKAGE, false);
        } else if (result == MediaResumeCommand.Result.ALREADY_PLAYING) {
            onPlaybackObservation(app, YANDEX_MUSIC_PACKAGE, true);
        }
    }

    /** Wakes a due plan as soon as the target player exposes its MediaSession after boot. */
    public static void onPlaybackObservation(@NonNull Context context,
                                             @NonNull String packageName,
                                             boolean playing) {
        Context app = applicationContext(context);
        SharedPreferences state = state(app);
        if (state.getBoolean(KEY_COMPLETED, true)) return;
        String target = state.getString(KEY_TARGET_PACKAGE, "").trim();
        if (!target.equals(packageName.trim())) return;
        if (playing) {
            long observedAt = SystemClock.elapsedRealtime();
            if (YANDEX_MUSIC_PACKAGE.equals(target)) {
                DiagnosticJournal.infoAsync("music-bootstrap", "stage=playing_observed, since_capture_ms="
                        + elapsedSince(state, KEY_CAPTURE_ELAPSED, observedAt)
                        + ", since_first_dispatch_ms=" + elapsedSince(state, KEY_FIRST_COMMAND_ELAPSED, observedAt)
                        + ", timing_point=play_dispatch_returned, wave_mode=unknown, audio_output=unobserved"
                        + dezz.status.widget.diagnostics.MusicWaveDiagnostics.sampleTiming(
                                state.getLong(KEY_FIRST_COMMAND_ELAPSED, -1L), observedAt));
            }
            PhoneConnectionJournal.append("media-auto-resume",
                    "trace event=playing_observed, target=" + target
                            + ", evidence=playback_observation, wave_mode=unknown, applied_queue_relation=unproven"
                            + ", sinceCaptureMs=" + elapsedSince(state,
                            KEY_CAPTURE_ELAPSED, observedAt)
                            + ", sincePlanAnchorMs=" + elapsedSince(state,
                            KEY_PLAN_ANCHOR_ELAPSED, observedAt)
                            + ", sinceFirstCommandMs=" + elapsedSince(state,
                            KEY_FIRST_COMMAND_ELAPSED, observedAt)
                            + ", sinceLastCommandMs=" + elapsedSince(state,
                            KEY_LAST_COMMAND_ELAPSED, observedAt)
                            + ", elapsed=" + observedAt);
            complete(app, "playing_observed");
            return;
        }
        long now = SystemClock.elapsedRealtime();
        long targetElapsed = state.getLong(KEY_TARGET_ELAPSED, Long.MAX_VALUE);
        long lastKick = state.getLong(KEY_OBSERVATION_KICK_ELAPSED, Long.MIN_VALUE);
        boolean waitingForFirstYandexSessionCommand = YANDEX_MUSIC_PACKAGE.equals(target)
                && (state.getBoolean(KEY_YANDEX_RECEIVER_COMMAND_SENT, false)
                || state.getBoolean(KEY_YANDEX_BROWSER_BOOTSTRAP_REQUESTED, false))
                && !state.getBoolean(KEY_YANDEX_SESSION_PLAY_ATTEMPTED, false);
        if ((!waitingForFirstYandexSessionCommand && now < targetElapsed)
                || (lastKick != Long.MIN_VALUE && now - lastKick < 1_000L)) {
            return;
        }
        long bootToken = state.getLong(KEY_BOOT_TOKEN, Long.MIN_VALUE);
        if (bootToken == Long.MIN_VALUE
                || state.getLong(KEY_CAPTURE_TOKEN, Long.MIN_VALUE) != bootToken) return;
        state.edit().putLong(KEY_OBSERVATION_KICK_ELAPSED, now).apply();
        schedule(app, bootToken, state.getInt(KEY_NEXT_ATTEMPT, 0), 100L,
                "media_session_ready_kick");
        PhoneConnectionJournal.append("media-auto-resume",
                "trace event=session_ready_kick, target=" + target
                        + ", overdueMs=" + Math.max(0L, now - targetElapsed)
                        + ", elapsed=" + now);
    }

    /** Re-dispatches a due PLAY as soon as the head unit reports a usable audio/ACL route. */
    public static void onAudioRouteReady(@NonNull Context context, @NonNull String source) {
        Context app = applicationContext(context);
        SharedPreferences state = state(app);
        if (state.getBoolean(KEY_COMPLETED, true)) return;
        long now = SystemClock.elapsedRealtime();
        long targetElapsed = state.getLong(KEY_TARGET_ELAPSED, Long.MAX_VALUE);
        if (now < targetElapsed) return;
        long bootToken = state.getLong(KEY_BOOT_TOKEN, Long.MIN_VALUE);
        if (bootToken == Long.MIN_VALUE
                || state.getLong(KEY_CAPTURE_TOKEN, Long.MIN_VALUE) != bootToken) return;
        int attempt = state.getInt(KEY_NEXT_ATTEMPT, 0);
        String target = state.getString(KEY_TARGET_PACKAGE, "").trim();
        if (attempt >= maxAttempts(target)) return;
        schedule(app, bootToken, attempt, 50L, "audio_route_ready");
        PhoneConnectionJournal.append("media-auto-resume",
                "trace event=audio_route_kick, source=" + source
                        + ", attempt=" + (attempt + 1)
                        + ", overdueMs=" + Math.max(0L, now - targetElapsed)
                        + ", elapsed=" + now);
    }

    static void recordAlarmDelivery(long bootToken, int attempt) {
        long deliveredAt = SystemClock.elapsedRealtime();
        PhoneConnectionJournal.append("media-auto-resume",
                "trace event=alarm_delivery, token=" + bootToken
                        + ", attempt=" + (attempt + 1)
                        + ", elapsed=" + deliveredAt);
    }

    private static void complete(@NonNull Context app, @NonNull String reason) {
        MediaAutoResumeWifi.stop();
        SharedPreferences snapshot = state(app);
        long completedAt = SystemClock.elapsedRealtime();
        PhoneConnectionJournal.append("media-auto-resume",
                "trace event=plan_completed, reason=" + reason
                        + ", token=" + snapshot.getLong(KEY_BOOT_TOKEN, Long.MIN_VALUE)
                        + ", attempts=" + (snapshot.getInt(KEY_NEXT_ATTEMPT, -1) + 1)
                        + ", totalSinceCaptureMs=" + elapsedSince(snapshot,
                        KEY_CAPTURE_ELAPSED, completedAt)
                        + ", elapsed=" + completedAt);
        state(app).edit().putBoolean(KEY_COMPLETED, true).apply();
        cancelInProcessTimer();
        cancelAlarm(app);
    }

    private static void cancel(@NonNull Context app) {
        MediaAutoResumeWifi.stop();
        state(app).edit().putBoolean(KEY_COMPLETED, true).apply();
        cancelInProcessTimer();
        cancelAlarm(app);
    }

    private static void cancelInProcessTimer() {
        synchronized (TIMER_LOCK) {
            if (inProcessTimer != null) inProcessTimer.cancel(false);
            inProcessTimer = null;
        }
    }

    private static void cancelAlarm(@NonNull Context app) {
        Intent intent = new Intent(app, MediaAutoResumeReceiver.class).setAction(ACTION_RESUME);
        PendingIntent pending = PendingIntent.getBroadcast(app, REQUEST_CODE, intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pending == null) return;
        AlarmManager alarms = app.getSystemService(AlarmManager.class);
        if (alarms != null) {
            try {
                alarms.cancel(pending);
            } catch (RuntimeException ignored) {}
        }
        pending.cancel();
    }

    private static int currentBootCount(@NonNull Context context) {
        try {
            return Settings.Global.getInt(context.getContentResolver(), Settings.Global.BOOT_COUNT);
        } catch (Settings.SettingNotFoundException | RuntimeException ignored) {
            return -1;
        }
    }

    @NonNull
    private static SharedPreferences state(@NonNull Context context) {
        return dezz.status.widget.backup.BackupPreferences.open(context.createDeviceProtectedStorageContext(),PREFS, Context.MODE_PRIVATE);
    }

    @NonNull
    private static Context applicationContext(@NonNull Context context) {
        Context app = context.getApplicationContext();
        return app == null ? context : app;
    }

    private static int clamp(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static boolean playerBoundaryReady(Context app, String action) {
        boolean unlocked = false;
        try {
            android.os.UserManager users = app.getSystemService(android.os.UserManager.class);
            unlocked = users != null && users.isUserUnlocked();
        } catch (RuntimeException ignored) { }
        boolean ready = MediaAutoResumeLifecyclePolicy.isUsableBoundary(action, unlocked);
        PhoneConnectionJournal.append("media-auto-resume", "trace event=player_boundary"
                + ", action=" + action + ", userUnlocked=" + unlocked + ", ready=" + ready);
        return ready;
    }

    private static int maxAttempts(@NonNull String target) {
        return YANDEX_MUSIC_PACKAGE.equals(target) ? YANDEX_MAX_ATTEMPTS : MAX_ATTEMPTS;
    }

    private static long retryDelayMillis(@NonNull String target, int attempt,
                                         @NonNull MediaResumeCommand.Result result) {
        if (!YANDEX_MUSIC_PACKAGE.equals(target)) return RETRY_DELAY_MS;
        if (attempt < YANDEX_FAST_SESSION_POLL_ATTEMPTS) {
            return YANDEX_FAST_RECEIVER_RETRY_MS;
        }
        return YANDEX_SESSION_POLL_MS;
    }

    private static long elapsedSince(@NonNull SharedPreferences preferences,
                                     @NonNull String key, long now) {
        long startedAt = preferences.getLong(key, Long.MIN_VALUE);
        if (startedAt == Long.MIN_VALUE || now < startedAt) return -1L;
        return now - startedAt;
    }
}
