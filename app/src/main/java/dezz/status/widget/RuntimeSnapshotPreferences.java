/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.BiConsumer;
import java.util.function.LongSupplier;

import dezz.status.widget.diagnostics.DiagnosticJournal;

/**
 * Live telemetry cache, never user settings, enrollment, ownership records or a command journal.
 * Reads and apply() publish immediately in memory. One newest snapshot is checkpointed at most
 * every five seconds with commit() on a worker, so Android's process-wide QueuedWork cannot make
 * ActivityThread wait for these fsyncs at every service/broadcast lifecycle boundary.
 * After slow or failed writes each store independently backs off to 10–20s.
 * If a navigation/media write takes a full interval, or consumes half of one
 * while fresh data supersedes the snapshot more than once, its peer's
 * pending background checkpoint can yield once for at most another five seconds.
 * Explicit commit and backup still flush immediately. A killed process can lose the last interval; each caller retains its freshness rules.
 */
public final class RuntimeSnapshotPreferences implements SharedPreferences {
    private static final long NORMAL_SECONDS = 5L, MAX_SECONDS = 20L;
    private static final long SLOW_WRITE_MS = 250L, SLOW_NAVIGATION_MS = 1000L;
    private static final PeerWrites LAUNCHER_WRITES = new PeerWrites();

    // The editor only posts a monotonic hint. The DISK worker owns peer history.
    static void openingSettings() { LAUNCHER_WRITES.openingSettings(System.nanoTime()); }

    // No cross-store locks, data or persistent state. Keep one extra interval at
    // most, even when a newer slow write arrives during this checkpoint's wait.
    static final class PeerWrites {
        private long navigationAt = Long.MIN_VALUE, mediaAt = Long.MIN_VALUE;

        private volatile long editorAt = Long.MIN_VALUE;

        void openingSettings(long now) { editorAt = now; }

        long editorDelaySeconds(long now) {
            long opened = editorAt;
            if (opened == Long.MIN_VALUE) return 0;
            long age = now - opened;
            if (age < 0 || age >= TimeUnit.SECONDS.toNanos(2)) return 0;
            return 2 - TimeUnit.NANOSECONDS.toSeconds(age);
        }

        void slowWrite(boolean navigation, long finishedAt) {
            if (navigation) navigationAt = finishedAt;
            else mediaAt = finishedAt;
        }

        long delaySeconds(boolean navigation, long now) {
            long last = navigation ? mediaAt : navigationAt;
            if (last == Long.MIN_VALUE) return 0;
            long age = now - last;
            long remaining = TimeUnit.SECONDS.toNanos(2 * NORMAL_SECONDS) - age;
            if (age < 0 || remaining <= 0) return 0;
            return Math.min(NORMAL_SECONDS, 1 + TimeUnit.NANOSECONDS.toSeconds(remaining - 1));
        }
    }
    // Timed telemetry snapshots can yield to the BLE coordinator. Never block a live read,
    // hold a lock across stores, or postpone explicit commit/backup. Bound starvation if
    // the device keeps switching roles or the volume is slow.
    private static final java.util.concurrent.atomic.AtomicInteger activeAncsWrites =
            new java.util.concurrent.atomic.AtomicInteger();
    private static final int MAX_YIELDS = 4;

    public static void beginAncsWrite() { activeAncsWrites.incrementAndGet(); }
    public static void endAncsWrite() { activeAncsWrites.decrementAndGet(); }

    private static final Map<String, RuntimeSnapshotPreferences> STORES = new HashMap<>();
    private static final ScheduledExecutorService DISK = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "runtime-snapshot-disk");
        thread.setDaemon(true);
        return thread;
    });
    private final SharedPreferences disk;
    private final BiConsumer<Runnable, Long> schedule;
    private final Consumer<Runnable> callbacks;
    private final boolean navigation;
    private final LongSupplier nanoTime;
    private final PeerWrites peerWrites;
    private long delaySeconds = NORMAL_SECONDS;
    // A fast sync between two superseded media writes used to erase all backoff.
    // Accessed under lock. Not shared across stores, boots or playback owners.
    private long slowMediaAt = Long.MIN_VALUE;
    // Keep only a timestamp. A few fast writes in between two multi-second
    // stale commits do not signal the end of background storage contention.
    private long busyMediaAt = Long.MIN_VALUE;
    private final Consumer<String> report;
    private final Object lock = new Object(), diskLock = new Object();
    private final Map<OnSharedPreferenceChangeListener, Boolean> listeners = new WeakHashMap<>();
    private Map<String, Object> values;
    private long revision, savedRevision, resetRevision, clearRevision;
    private boolean scheduled;
    private long scheduleGeneration;

    public static SharedPreferences open(Context context, String name) {
        // The legacy isolated HUD is a disk reader; preserve its explicit cross-process reload.
        if (AppProcessPolicy.isHudProcess()) {
            return dezz.status.widget.backup.BackupPreferences.open(context,name, AppProcessPolicy.preferenceMode());
        }
        String key = context.getDataDir().getAbsolutePath() + "/" + name;
        synchronized (STORES) {
            RuntimeSnapshotPreferences store = STORES.get(key);
            if (store == null) {
                Handler main = new Handler(Looper.getMainLooper());
                boolean navigation = "launcher_navigation".equals(name);
                store = new RuntimeSnapshotPreferences(dezz.status.widget.backup.BackupPreferences.open(context,name, Context.MODE_PRIVATE),
                        navigation,
                        (task, seconds) -> DISK.schedule(task, seconds, TimeUnit.SECONDS),
                        task -> { if (Looper.myLooper() == main.getLooper()) task.run(); else main.post(task); },
                        detail -> DiagnosticJournal.warn("runtime-cache", "store=" + name + ", " + detail),
                        System::nanoTime, navigation || "launcher_media_broadcast_v1".equals(name) ? LAUNCHER_WRITES : null);
                STORES.put(key, store);
            }
            return store;
        }
    }

    /** Maintenance runs on a worker after settings UI paused; telemetry is checkpointed once. */
    public static void flushForBackup() throws java.io.IOException {
        synchronized (STORES) {
            for (RuntimeSnapshotPreferences store : STORES.values()) {
                if (!store.persistLatest()) throw new java.io.IOException("Runtime checkpoint failed");
            }
        }
    }

    RuntimeSnapshotPreferences(SharedPreferences disk, boolean navigation,
                               BiConsumer<Runnable, Long> schedule,
                               Consumer<Runnable> callbacks, Consumer<String> report,
                               LongSupplier nanoTime) {
        this(disk, navigation, schedule, callbacks, report, nanoTime, null);
    }

    RuntimeSnapshotPreferences(SharedPreferences disk, boolean navigation,
                               BiConsumer<Runnable, Long> schedule,
                               Consumer<Runnable> callbacks, Consumer<String> report,
                               LongSupplier nanoTime, PeerWrites peerWrites) {
        this.disk = disk;
        this.navigation = navigation;
        this.nanoTime = nanoTime;
        this.peerWrites = peerWrites;
        this.schedule = schedule;
        this.callbacks = callbacks;
        this.report = report;
        this.values = copy(disk.getAll());
    }

    private static Map<String, Object> copy(Map<String, ?> source) {
        Map<String, Object> result = new HashMap<>();
        for (Map.Entry<String, ?> entry : source.entrySet()) {
            Object value = entry.getValue();
            result.put(entry.getKey(), value instanceof Set ? new HashSet<>((Set<?>) value) : value);
        }
        return result;
    }

    @Override public Map<String, ?> getAll() { synchronized (lock) { return copy(values); } }
    private Object get(String key, Object fallback) {
        synchronized (lock) { Object value = values.get(key); return value == null ? fallback : value; }
    }
    @Override public String getString(String key, String fallback) { return (String) get(key, fallback); }
    @SuppressWarnings("unchecked")
    @Override public Set<String> getStringSet(String key, Set<String> fallback) {
        synchronized (lock) {
            Set<String> value = (Set<String>) get(key, fallback);
            return value == null ? null : new HashSet<>(value);
        }
    }
    @Override public int getInt(String key, int fallback) { return (Integer) get(key, fallback); }
    @Override public long getLong(String key, long fallback) { return (Long) get(key, fallback); }
    @Override public float getFloat(String key, float fallback) { return (Float) get(key, fallback); }
    @Override public boolean getBoolean(String key, boolean fallback) { return (Boolean) get(key, fallback); }
    @Override public boolean contains(String key) { synchronized (lock) { return values.containsKey(key); } }
    @Override public Editor edit() { return new Update(); }
    @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {
        synchronized (lock) { listeners.put(listener, Boolean.TRUE); }
    }
    @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener) {
        synchronized (lock) { listeners.remove(listener); }
    }

    private void scheduleLocked() {
        if (scheduled || revision == savedRevision) return;
        scheduled = true;
        long token = ++scheduleGeneration;
        schedule.accept(() -> checkpoint(token, 0, false), delaySeconds);
    }

    private void checkpoint(long token, int yields, boolean yieldedToPeer) {
        long extra = 0;
        String reason = "slow_peer_write";
        synchronized (lock) {
            if (token != scheduleGeneration) return;
            if (savedRevision != revision && resetRevision <= savedRevision) {
                if (peerWrites != null && !yieldedToPeer && delaySeconds < MAX_SECONDS
                        && clearRevision <= savedRevision) {
                    long now = nanoTime.getAsLong();
                    extra = peerWrites.delaySeconds(navigation, now);
                    long editorDelay = peerWrites.editorDelaySeconds(now);
                    // Use the same single yield as peer pressure. No chaining on repeated taps.
                    if (editorDelay > extra) {
                        extra = editorDelay;
                        reason = "editor_open";
                    }
                }
                if (extra > 0) {
                    schedule.accept(() -> checkpoint(token, yields, true), extra);
                } else if (activeAncsWrites.get() > 0 && yields < MAX_YIELDS) {
                    schedule.accept(() -> checkpoint(token, yields + 1, yieldedToPeer), 1L);
                    return;
                }
            }
        }
        if (extra > 0) {
            report.accept("checkpoint_deferred_s=" + extra + ", reason=" + reason);
            return;
        }
        try { persistLatest(token); }
        finally {
            synchronized (lock) {
                if (token == scheduleGeneration) { scheduled = false; scheduleLocked(); }
            }
        }
    }

    // An explicit flush may shorten or extend the interval while a timer is pending.
    private void setIntervalLocked(long next) {
        if (delaySeconds == next) return;
        delaySeconds = next;
        scheduleGeneration++;
        scheduled = false;
    }

    static long nextDelaySeconds(boolean navigation, long current, boolean success, long elapsedMs) {
        long limit = navigation ? SLOW_NAVIGATION_MS : SLOW_WRITE_MS;
        if (success && elapsedMs < limit) return NORMAL_SECONDS;
        return Math.min(MAX_SECONDS, current * 2L);
    }

    private boolean persistLatest() {
        return persistLatest(0L);
    }

    private boolean persistLatest(long timerToken) {
        // Serializes disk operations, never held by live getters/apply(). New updates replace the
        // pending snapshot while a slow fsync runs; they cannot accumulate a queue of old records.
        synchronized (diskLock) {
            Map<String, Object> snapshot;
            long saving;
            synchronized (lock) {
                // Check after diskLock: another writer may have invalidated a waiting timer.
                if (timerToken != 0L && timerToken != scheduleGeneration) return true;
                if (savedRevision == revision) return true;
                snapshot = copy(values);
                saving = revision;
            }
            long started = nanoTime.getAsLong();
            boolean success = false;
            try {
                Editor editor = disk.edit().clear();
                for (Map.Entry<String, Object> entry : snapshot.entrySet()) {
                    String key = entry.getKey(); Object value = entry.getValue();
                    if (value instanceof String) editor.putString(key, (String) value);
                    else if (value instanceof Long) editor.putLong(key, (Long) value);
                    else if (value instanceof Integer) editor.putInt(key, (Integer) value);
                    else if (value instanceof Float) editor.putFloat(key, (Float) value);
                    else if (value instanceof Boolean) editor.putBoolean(key, (Boolean) value);
                    else if (value instanceof Set) {
                        @SuppressWarnings("unchecked") Set<String> strings = (Set<String>) value;
                        editor.putStringSet(key, strings);
                    }
                }
                success = editor.commit();
            } catch (RuntimeException failure) {
                report.accept("checkpoint_error=" + failure.getClass().getSimpleName());
            }
            long finished = nanoTime.getAsLong();
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(finished - started);
            long delay, superseded;
            synchronized (lock) {
                if (success) savedRevision = saving;
                superseded = revision - saving;
                // Timed writes share one serial disk worker. On KX11 many commits
                // were stale before fsync returned, yet shorter than five seconds.
                // One bounded peer yield also covers those high-churn intervals.
                long normalMs = TimeUnit.SECONDS.toMillis(NORMAL_SECONDS);
                boolean busyMedia = !navigation && timerToken != 0 && peerWrites != null
                        && success && elapsedMs >= 2_000L && superseded >= 8
                        && resetRevision <= saving && clearRevision <= saving;
                if (timerToken != 0 && peerWrites != null && (busyMedia || elapsedMs >= normalMs
                        || (elapsedMs >= normalMs / 2 && superseded > 1 && resetRevision <= saving)))
                    peerWrites.slowWrite(navigation, finished);
                // A slow old snapshot must not defer a stop, clear or owner change received
                // during the commit. Only the newest snapshot is retained for the next timer.
                if (resetRevision <= saving) {
                    long next = nextDelaySeconds(navigation, delaySeconds, success, elapsedMs);
                    if (!navigation && peerWrites != null && timerToken != 0 && success
                            && clearRevision <= saving && elapsedMs >= SLOW_WRITE_MS && superseded >= 2) {
                        // A single commit can already consume most of the five-second
                        // interval and be many revisions behind. Yield just the next
                        // checkpoint. A stop/clear, explicit flush or fast disk resets it.
                        if (elapsedMs >= 3_000L && superseded >= 6) next = MAX_SECONDS;
                        // KX11 23 Dec: four expensive media commits 31–50 s apart, all
                        // obsolete before completion. Coalesce only the next timed snapshot.
                        long age = finished - slowMediaAt;
                        if (slowMediaAt != Long.MIN_VALUE && age >= 0
                                && age <= TimeUnit.MINUTES.toNanos(1)) next = MAX_SECONDS;
                        slowMediaAt = finished;
                    }
                    if (busyMedia) {
                        // Dec 24: 10 and 11 intervening revisions 116 s apart.
                        // Back off ONE next checkpoint, never a manual commit.
                        long age = finished - busyMediaAt;
                        if (busyMediaAt != Long.MIN_VALUE && age >= 0
                                && age <= TimeUnit.MINUTES.toNanos(2)) next = MAX_SECONDS;
                        busyMediaAt = finished;
                    }
                    setIntervalLocked(next);
                }
                scheduleLocked();
                delay = delaySeconds;
            }
            if (!success || elapsedMs >= SLOW_WRITE_MS) {
                report.accept("checkpoint_success=" + success + ", disk_ms=" + elapsedMs
                        + ", entries=" + snapshot.size() + ", newer_revisions=" + superseded
                        + ", next_interval_s=" + delay + ", live_reads_blocked=false");
            }
            return success;
        }
    }

    private final class Update implements Editor {
        private final Map<String, Object> changes = new HashMap<>();
        private boolean clear;
        @Override public Editor putString(String key, String value) { changes.put(key, value); return this; }
        @Override public Editor putStringSet(String key, Set<String> value) {
            changes.put(key, value == null ? null : new HashSet<>(value)); return this;
        }
        @Override public Editor putInt(String key, int value) { changes.put(key, value); return this; }
        @Override public Editor putLong(String key, long value) { changes.put(key, value); return this; }
        @Override public Editor putFloat(String key, float value) { changes.put(key, value); return this; }
        @Override public Editor putBoolean(String key, boolean value) { changes.put(key, value); return this; }
        @Override public Editor remove(String key) { changes.put(key, null); return this; }
        @Override public Editor clear() { clear = true; return this; }
        @Override public void apply() { publish(); }
        @Override public boolean commit() { publish(); return persistLatest(); }

        private void publish() {
            Set<String> changed = new HashSet<>();
            Set<OnSharedPreferenceChangeListener> targets;
            synchronized (lock) {
                boolean cleared = clear;
                if (clear) { changed.addAll(values.keySet()); values.clear(); clear = false; }
                for (Map.Entry<String, Object> entry : changes.entrySet()) {
                    String key = entry.getKey(); Object value = entry.getValue();
                    Object old = value == null ? values.remove(key) : values.put(key, value);
                    if (!java.util.Objects.equals(old, value)) changed.add(key);
                }
                changes.clear();
                if (changed.isEmpty()) return;
                revision++;
                boolean reset = navigation
                        ? changed.contains("routeActive") && !Boolean.TRUE.equals(values.get("routeActive"))
                        : values.isEmpty() || changed.contains("address")
                            || (changed.contains("playing") && !Boolean.TRUE.equals(values.get("playing")));
                // A full replacement (e.g. new boot markers) must not yield to a
                // peer. Preserve its existing timer unless the owner also reset.
                if (cleared || reset) slowMediaAt = busyMediaAt = Long.MIN_VALUE;
                if (cleared) clearRevision = revision;
                if (reset) {
                    resetRevision = revision;
                    setIntervalLocked(NORMAL_SECONDS);
                }
                scheduleLocked();
                targets = new HashSet<>(listeners.keySet());
            }
            if (!targets.isEmpty()) callbacks.accept(() -> {
                for (OnSharedPreferenceChangeListener listener : targets) {
                    if (listener != null) for (String key : changed) {
                        listener.onSharedPreferenceChanged(RuntimeSnapshotPreferences.this, key);
                    }
                }
            });
        }
    }
}
