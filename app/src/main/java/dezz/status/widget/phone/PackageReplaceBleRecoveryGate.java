/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.provider.Settings;

import androidx.annotation.NonNull;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Gives the OEM Bluetooth stack a short cleanup window after an in-place APK replacement.
 *
 * <p>The old process can be killed while its GATT client registration is still owned by the
 * system Bluetooth process. Starting the replacement process immediately can then register a new
 * client privately while Android withholds every callback. Only the phone transport is delayed;
 * Natro's visible surface and other boot work remain immediately available.</p>
 */
public final class PackageReplaceBleRecoveryGate {
    static final long QUIET_MS = 8_000L;
    private static final long MAX_VALID_MARK_AGE_MS = 60_000L;
    private static final String PREFS = "phone_package_replace_recovery";
    private static final String KEY_MARK_ELAPSED = "markElapsed";
    private static final String KEY_PACKAGE_UPDATED = "packageUpdated";
    private static final String KEY_BOOT_COUNT = "bootCount";
    private static volatile long inProcessMarkElapsed = Long.MIN_VALUE;
    private static final AtomicLong RECEIVER_MARK = new AtomicLong(Long.MIN_VALUE);
    // Separate from the cleanup barrier: an early PackageManager probe can have armed it
    // before Android sends MY_PACKAGE_REPLACED. Only that broadcast confirms this recovery.
    private static final AtomicLong REPLACED_AT = new AtomicLong(Long.MIN_VALUE);
    private static final long CLAIMED = -1L;
    private static long resolvedReceiverMark = Long.MIN_VALUE;
    private static boolean packageChecked;
    private static long packageUpdated = -1L;
    private static int bootCount = -1;
    private static boolean recentPackageReplacement;
    private static boolean packageProbeFailed;

    private PackageReplaceBleRecoveryGate() {
    }

    /** Called directly at the {@code MY_PACKAGE_REPLACED} receiver boundary. */
    public static void mark(@NonNull Context context) {
        long now = SystemClock.elapsedRealtime();
        REPLACED_AT.compareAndSet(Long.MIN_VALUE, now);
        // The replacement broadcast can arrive after the new process already started.
        // Do not extend the early startup barrier with a delayed duplicate broadcast.
        for (;;) {
            long pending = RECEIVER_MARK.get();
            if (isRecentMark(inProcessMarkElapsed, now) || isRecentMark(pending, now)) return;
            if (RECEIVER_MARK.compareAndSet(pending, now)) break;
        }
        // Receiver MAIN never waits on the worker monitor or calls PackageManager/Settings/prefs.
        // Losing this RAM-only boundary before the phone worker runs safely loses reuse as well.
        AncsStartupDiagnostics.mark(AncsStartupTrace.Event.CLEANUP_BOUNDARY_RECEIVED,
                now, QUIET_MS, 0L);
    }

    /** One enrolled session per replacement process, without disk access or blocking MAIN. */
    public static boolean claimRecentReplacement() {
        long mark = REPLACED_AT.get();
        return mark >= 0L && isRecentMark(mark, SystemClock.elapsedRealtime())
                && REPLACED_AT.compareAndSet(mark, CLAIMED);
    }

    private static boolean isRecentMark(long mark, long now) {
        return mark != Long.MIN_VALUE && now >= mark
                && now - mark <= MAX_VALID_MARK_AGE_MS;
    }

    /** Called only from the serialized phone startup worker, never the receiver MAIN. */
    private static void resolveMark(@NonNull Context context, long boundary) {
        if (isRecentMark(inProcessMarkElapsed, boundary)) return;
        long selected = boundary;
        long savedMark = Long.MIN_VALUE;
        long processStart = Long.MIN_VALUE;
        boolean confirmedReplacement = RECEIVER_MARK.get() == boundary;
        if (confirmedReplacement) {
            try {
                processStart = android.os.Process.getStartElapsedRealtime();
            } catch (RuntimeException | LinkageError unavailable) {
                // Missing timing evidence cannot shorten the original gate.
            }
        }
        try {
            SharedPreferences saved = state(context);
            savedMark = saved.getLong(KEY_MARK_ELAPSED, Long.MIN_VALUE);
            selected = selectMark(savedMark,
                    saved.getLong(KEY_PACKAGE_UPDATED, -1L), saved.getInt(KEY_BOOT_COUNT, -1),
                    boundary, packageUpdated, bootCount, processStart);
        } catch (RuntimeException unavailable) {
            // An unreadable/missing checkpoint never grants an earlier BLE start.
        }
        inProcessMarkElapsed = selected;
        try {
            state(context).edit().putLong(KEY_MARK_ELAPSED, selected)
                    .putLong(KEY_PACKAGE_UPDATED, packageUpdated)
                    .putInt(KEY_BOOT_COUNT, bootCount).apply();
        } catch (RuntimeException unavailable) {
            // Keep the complete in-process barrier; the next process will safely wait again.
        }
        long now = SystemClock.elapsedRealtime();
        try {
            PhoneConnectionJournal.append("controller",
                    "package-replace BLE cleanup window " + (selected == boundary ? "armed" : "inherited")
                            + "; remaining_ms=" + remainingQuietMillis(selected, now)
                            + ", original_window_ms=" + QUIET_MS
                            + ", mark_age_ms=" + Math.max(0L, now - selected)
                            + ", receiver=" + confirmedReplacement
                            + ", saved_age_at_boundary_ms=" + age(savedMark, boundary)
                            + ", saved_age_at_process_start_ms=" + age(savedMark, processStart)
                            + ", process_to_receiver_ms=" + age(processStart, boundary)
                            + ", identity_known=" + (packageUpdated > 0L && bootCount >= 0));
        } catch (RuntimeException unavailable) {
            // The optional journal cannot reject an otherwise valid startup barrier.
        }
        AncsStartupDiagnostics.mark(selected == boundary
                ? AncsStartupTrace.Event.CLEANUP_WINDOW_ARMED
                : AncsStartupTrace.Event.CLEANUP_WINDOW_INHERITED,
                -1L, remainingQuietMillis(selected, now), 0L);
    }

    /** Returns only a bounded same-kernel delay; stale marks can never freeze startup. */
    public static synchronized long remainingQuietMillis(@NonNull Context context) {
        boolean firstProbe = !packageChecked;
        readPackageIdentity(context);
        long receiverBoundary = RECEIVER_MARK.get();
        if (receiverBoundary != Long.MIN_VALUE && receiverBoundary != resolvedReceiverMark) {
            resolveMark(context, receiverBoundary);
            resolvedReceiverMark = receiverBoundary;
        } else if (firstProbe && (recentPackageReplacement || packageProbeFailed)) {
            resolveMark(context, SystemClock.elapsedRealtime());
        }
        return remainingQuietMillis(inProcessMarkElapsed, SystemClock.elapsedRealtime());
    }

    private static void readPackageIdentity(@NonNull Context context) {
        if (!packageChecked) {
            packageChecked = true;
            try {
                android.content.pm.PackageInfo info = context.getPackageManager()
                        .getPackageInfo(context.getPackageName(), 0);
                packageUpdated = info.lastUpdateTime;
                packageProbeFailed = info.firstInstallTime <= 0L || packageUpdated <= 0L;
                recentPackageReplacement = recentReplacement(info.firstInstallTime,
                        info.lastUpdateTime, System.currentTimeMillis());
            } catch (android.content.pm.PackageManager.NameNotFoundException
                     | RuntimeException failure) {
                packageProbeFailed = true;
                try {
                    PhoneConnectionJournal.append("controller", "package replacement probe failed: "
                            + failure.getClass().getSimpleName());
                } catch (RuntimeException unavailable) {
                    // Keep the conservative full window even without its diagnostic sink.
                }
            }
            try {
                bootCount = Settings.Global.getInt(context.getContentResolver(),
                        Settings.Global.BOOT_COUNT, -1);
            } catch (RuntimeException unavailable) {
                bootCount = -1;
            }
        }
    }

    /**
     * A process killed while this gate is still closed cannot have started gated GATT work.
     * Reuse only that unfinished window for the exact same installation and kernel boot.
     * An expired window at process start may have admitted a GATT owner, so restart cleanup.
     * Legacy, restored, missing or unreadable identity is deliberately not proof for reuse.
     */
    static long selectMark(long savedMark, long savedPackage, int savedBoot,
                           long now, long currentPackage, int currentBoot) {
        return selectMark(savedMark, savedPackage, savedBoot, now, currentPackage,
                currentBoot, Long.MIN_VALUE);
    }

    private static long age(long earlier, long later) {
        return earlier >= 0L && later >= earlier ? later - earlier : -1L;
    }

    /**
     * Only the default phone process and its MY_PACKAGE_REPLACED receiver use this gate.
     * Android may start that successor while the previous process's gate was still closed,
     * then deliver the broadcast after the deadline. Compare like elapsed-realtime clocks
     * at process start in that case only. Never backdate a newly created gate, or trust an
     * installation timestamp, an application marker or a mere package probe as a start time.
     */
    static long selectMark(long savedMark, long savedPackage, int savedBoot,
                           long now, long currentPackage, int currentBoot, long processStart) {
        if (currentPackage <= 0L || currentBoot < 0
                || savedPackage != currentPackage || savedBoot != currentBoot
                || savedMark < 0L || now < savedMark || now - savedMark > MAX_VALID_MARK_AGE_MS) {
            return now;
        }
        if (now - savedMark < QUIET_MS) return savedMark;
        boolean closedAtStart = processStart > 0L && processStart >= savedMark
                && processStart - savedMark < QUIET_MS && processStart <= now
                && now - processStart < QUIET_MS;
        return closedAtStart ? savedMark : now;
    }

    static boolean recentReplacement(long firstInstall, long updated, long now) {
        return updated > firstInstall && updated > 0L && now >= updated
                && now - updated <= MAX_VALID_MARK_AGE_MS;
    }

    static long remainingQuietMillis(long markedAtElapsed, long nowElapsed) {
        if (markedAtElapsed == Long.MIN_VALUE || nowElapsed < markedAtElapsed) return 0L;
        long age = nowElapsed - markedAtElapsed;
        if (age > MAX_VALID_MARK_AGE_MS || age >= QUIET_MS) return 0L;
        return QUIET_MS - age;
    }

    @NonNull
    private static SharedPreferences state(@NonNull Context context) {
        Context app = context.getApplicationContext();
        if (app == null) app = context;
        return dezz.status.widget.backup.BackupPreferences.open(app.createDeviceProtectedStorageContext(),PREFS, Context.MODE_PRIVATE);
    }
}
