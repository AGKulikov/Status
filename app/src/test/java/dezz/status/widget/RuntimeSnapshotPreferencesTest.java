/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import android.content.SharedPreferences;
import org.junit.Test;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.*;

public final class RuntimeSnapshotPreferencesTest {
    @Test public void editorOpeningSharesOneYieldAndNeverHoldsStopOrCommit() {
        for (boolean navigation : new boolean[]{true, false}) {
            RuntimeSnapshotPreferences.PeerWrites writes = new RuntimeSnapshotPreferences.PeerWrites();
            writes.openingSettings(0);
            assertEquals(2L, writes.editorDelaySeconds(0));
            assertEquals(1L, writes.editorDelaySeconds(TimeUnit.MILLISECONDS.toNanos(1999)));
            assertEquals(0L, writes.editorDelaySeconds(TimeUnit.SECONDS.toNanos(2)));
            assertEquals(0L, writes.editorDelaySeconds(-1));
            Fixture f = new Fixture(navigation, writes);
            f.store.edit().putLong("position", 1L).apply();
            f.checkpoint(0);
            assertEquals(0, f.commits);
            assertTrue(f.messages.get(0).contains("editor_open"));
            f.store.edit().putLong("position", 2L).apply();
            writes.openingSettings(0);
            writes.slowWrite(!navigation, 0);
            f.checkpoint(0);
            assertEquals(2L, f.disk.get("position"));
            f.store.edit().putBoolean(navigation ? "routeActive" : "playing", false).apply();
            f.checkpoint(0);
            assertEquals(2, f.commits);
            assertTrue(f.store.edit().putLong("position", 3L).commit());
            assertEquals(3L, f.disk.get("position"));
            f.store.edit().clear().putLong("position", 4L).apply();
            while (!f.tasks.isEmpty()) f.checkpoint(0);
            assertEquals(4L, f.disk.get("position"));
            assertEquals(1, f.messages.size());
        }
    }

    @Test public void backgroundCheckpointYieldsToAncsAndWritesNewestOnly() {
        Fixture f = new Fixture();
        f.store.edit().putLong("position", 1).apply();
        RuntimeSnapshotPreferences.beginAncsWrite();
        try {
            f.tasks.remove(0).run();
            assertEquals(0, f.commits);
            assertEquals(1, f.tasks.size());
            f.store.edit().putLong("position", 2).apply();
            assertEquals(2, f.store.getLong("position", 0));
        } finally { RuntimeSnapshotPreferences.endAncsWrite(); }
        f.tasks.remove(0).run();
        assertEquals(1, f.commits);
        assertEquals(2L, f.disk.get("position"));
        assertTrue(f.tasks.isEmpty());
    }

    @Test public void blockedAncsCannotStarveCacheOrDeferExplicitCommit() {
        Fixture f = new Fixture();
        RuntimeSnapshotPreferences.beginAncsWrite();
        try {
            f.store.edit().putLong("position", 1).apply();
            for (int i = 0; i < 5; i++) f.tasks.remove(0).run();
            assertEquals(1L, f.disk.get("position"));
            f.store.edit().putLong("position", 3).apply();
            f.tasks.remove(0).run();
            assertTrue(f.store.edit().putLong("position", 4).commit());
            assertEquals(4L, f.disk.get("position"));
            f.tasks.remove(0).run();
            assertEquals(2, f.commits);
        } finally { RuntimeSnapshotPreferences.endAncsWrite(); }
    }

    @Test public void thousandPositionPacketsStayLiveAndCheckpointOnlyNewest() {
        Fixture f = new Fixture();
        for (int i = 0; i < 1000; i++) f.store.edit().putLong("position", i)
                .putLong("observed", 100_000L + i).apply();
        assertEquals(999L, f.store.getLong("position", -1));
        assertEquals(100_999L, f.store.getLong("observed", -1));
        assertEquals(1, f.tasks.size());
        assertEquals(0, f.commits);
        f.tasks.remove(0).run();
        assertEquals(1, f.commits);
        assertEquals(999L, f.disk.get("position"));
        assertTrue(f.tasks.isEmpty());
    }

    @Test public void blockedDiskDoesNotBlockReadsOrAccumulateOldSnapshots() throws Exception {
        Fixture f = new Fixture();
        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        f.beforeCommit = () -> {
            entered.countDown();
            try { if (!release.await(3, TimeUnit.SECONDS)) throw new AssertionError("test release missing"); }
            catch (InterruptedException error) { throw new AssertionError(error); }
        };
        f.store.edit().putString("track", "first").apply();
        Runnable checkpoint = f.tasks.remove(0);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread writer = new Thread(() -> { try { checkpoint.run(); } catch (Throwable e) { failure.set(e); } });
        writer.start();
        try {
            assertTrue(entered.await(2, TimeUnit.SECONDS));
            for (int i = 0; i < 1000; i++) f.store.edit().putLong("position", i).apply();
            f.store.edit().putString("track", "newest").apply();
            assertEquals("newest", f.store.getString("track", ""));
            assertEquals(999L, f.store.getLong("position", -1));
            assertTrue(f.tasks.isEmpty());
        } finally { release.countDown(); writer.join(3000); }
        assertFalse(writer.isAlive());
        assertNull(failure.get());
        assertEquals(1, f.tasks.size());
        f.beforeCommit = () -> {};
        f.tasks.remove(0).run();
        assertEquals("newest", f.disk.get("track"));
        assertEquals(999L, f.disk.get("position"));
        assertTrue(f.tasks.isEmpty());
    }

    @Test public void failedCheckpointRetriesLatestWithoutRollingBackLiveValues() {
        Fixture f = new Fixture();
        f.succeed = false;
        f.store.edit().putString("address", "phone-a").putInt("battery", 20).apply();
        f.tasks.remove(0).run();
        assertEquals(1, f.tasks.size());
        assertEquals(20, f.store.getInt("battery", -1));
        f.store.edit().clear().putString("address", "phone-b").putInt("battery", 70).apply();
        f.succeed = true;
        f.tasks.remove(0).run();
        assertEquals("phone-b", f.disk.get("address"));
        assertEquals(70, f.disk.get("battery"));
        assertTrue(f.tasks.isEmpty());
        assertFalse(f.messages.isEmpty());
    }

    @Test public void clearAndDefensiveSetsCannotResurrectAnOldRecord() {
        Fixture f = new Fixture();
        Set<String> tags = new HashSet<>(); tags.add("one");
        f.store.edit().putStringSet("tags", tags).putLong("old_observation", 5L).apply();
        tags.add("external-mutation");
        f.store.getStringSet("tags", null).add("reader-mutation");
        assertEquals(1, f.store.getStringSet("tags", null).size());
        f.store.edit().clear().putLong("new_boot", 6L).apply();
        f.tasks.remove(0).run();
        assertEquals(1, f.disk.size());
        assertEquals(6L, f.disk.get("new_boot"));
        f.store.edit().putLong("new_boot", 6L).apply();
        assertTrue(f.tasks.isEmpty());
    }

    @Test public void slowNavigationCheckpointBacksOffAndFastWriteResets() {
        assertEquals(10L, RuntimeSnapshotPreferences.nextDelaySeconds(true, 5, true, 3723));
        assertEquals(20L, RuntimeSnapshotPreferences.nextDelaySeconds(true, 10, true, 1000));
        assertEquals(20L, RuntimeSnapshotPreferences.nextDelaySeconds(true, 20, false, 0));
        assertEquals(5L, RuntimeSnapshotPreferences.nextDelaySeconds(true, 20, true, 999));
        Fixture f = new Fixture();
        f.succeed = false;
        f.store.edit().putLong("position", 1).apply();
        f.tasks.remove(0).run();
        f.tasks.remove(0).run();
        assertEquals(java.util.Arrays.asList(5L, 10L, 20L), f.delays);
        assertEquals(1, f.tasks.size());
        f.succeed = true;
        assertTrue(f.store.edit().putLong("position", 2).commit());
        assertEquals(2L, f.disk.get("position"));
        f.store.edit().putLong("position", 3).apply();
        assertEquals(Long.valueOf(5L), f.delays.get(3));
        f.tasks.remove(0).run(); // obsolete long timer
        assertEquals(3, f.commits);
        f.tasks.remove(0).run();
        assertEquals(3L, f.disk.get("position"));
    }

    @Test public void endingRouteDoesNotWaitForLongBackoff() {
        Fixture f = new Fixture();
        f.succeed = false;
        f.store.edit().putBoolean("routeActive", true).apply();
        f.tasks.remove(0).run();
        f.tasks.remove(0).run();
        f.store.edit().remove("routeActive").apply();
        assertEquals(java.util.Arrays.asList(5L, 10L, 20L, 5L), f.delays);
        f.succeed = true;
        f.tasks.remove(1).run();
        f.tasks.remove(0).run();
        assertEquals(3, f.commits);
        assertFalse(f.disk.containsKey("routeActive"));
    }

    @Test public void mediaAndTelemetryBackOffOnSlowDiskThenResume() {
        Fixture media = new Fixture(false);
        Fixture phone = new Fixture(false);
        media.store.edit().putBoolean("playing", true).putLong("position", 0).apply();
        phone.store.edit().putString("address", "a").putInt("battery_level", 70).apply();
        media.beforeCommit = () -> {
            for (int i = 1; i <= 15; i++) media.store.edit().putLong("position", i).apply();
        };
        media.checkpoint(3765);
        assertEquals(15L, media.store.getLong("position", -1));
        assertEquals(0L, media.disk.get("position"));
        assertEquals(1, media.tasks.size());
        assertTrue(media.messages.get(0).contains("newer_revisions=15, next_interval_s=10"));
        media.beforeCommit = () -> {
            for (int i = 16; i <= 31; i++) media.store.edit().putLong("position", i).apply();
        };
        media.checkpoint(3547);
        assertEquals(15L, media.disk.get("position"));
        assertEquals(1, media.tasks.size());
        assertTrue(media.messages.get(1).contains("newer_revisions=16, next_interval_s=20"));
        media.beforeCommit = () -> {};
        media.checkpoint(250);
        assertEquals(31L, media.disk.get("position"));
        assertTrue(media.tasks.isEmpty());
        media.store.edit().putLong("position", 32).apply();
        media.checkpoint(249);
        media.store.edit().putLong("position", 33).apply();
        assertEquals(java.util.Arrays.asList(5L, 10L, 20L, 20L, 5L), media.delays);
        phone.checkpoint(860);
        phone.store.edit().putInt("battery_level", 69).apply();
        phone.checkpoint(15);
        phone.store.edit().putInt("battery_level", 68).apply();
        assertEquals(java.util.Arrays.asList(5L, 10L, 5L), phone.delays);
        assertEquals(69, phone.disk.get("battery_level"));
        assertEquals(68, phone.store.getInt("battery_level", -1));
    }

    @Test public void mediaStopDuringSlowCheckpointKeepsLatestAndNormalDeadline() {
        Fixture f = new Fixture(false);
        f.store.edit().putBoolean("playing", true).putLong("position", 1).apply();
        f.beforeCommit = () -> f.store.edit().putBoolean("playing", false)
                .putLong("position", 2).apply();
        f.checkpoint(3547);
        assertEquals(java.util.Arrays.asList(5L, 5L), f.delays);
        assertFalse(f.store.getBoolean("playing", true));
        assertEquals(true, f.disk.get("playing"));
        f.beforeCommit = () -> {};
        f.checkpoint(9);
        assertEquals(false, f.disk.get("playing"));
        assertEquals(2L, f.disk.get("position"));
        assertTrue(f.tasks.isEmpty());
    }

    @Test public void failedTelemetryRetryCannotRestorePriorPhoneAfterSwitch() {
        Fixture f = new Fixture(false);
        f.succeed = false;
        f.store.edit().putString("address", "a").putInt("battery_level", 40).apply();
        f.checkpoint(50);
        f.checkpoint(50);
        f.store.edit().putString("address", "b").putInt("battery_level", 70).apply();
        assertEquals(java.util.Arrays.asList(5L, 10L, 20L, 5L), f.delays);
        f.succeed = true;
        f.tasks.remove(0).run(); // old retry is inert
        assertEquals(2, f.commits);
        f.checkpoint(1);
        assertEquals("b", f.disk.get("address"));
        assertEquals(70, f.disk.get("battery_level"));
        assertTrue(f.tasks.isEmpty());
    }

    @Test public void clearAndExplicitFlushOverrideLongMediaDelay() {
        Fixture f = new Fixture(false);
        f.store.edit().putString("title", "a").apply();
        f.checkpoint(453);
        f.store.edit().putString("title", "b").apply();
        f.store.edit().clear().apply();
        assertEquals(java.util.Arrays.asList(5L, 10L, 5L), f.delays);
        f.tasks.remove(0).run();
        assertEquals("a", f.disk.get("title"));
        f.checkpoint(479);
        assertTrue(f.disk.isEmpty());
        f.store.edit().putString("title", "c").apply();
        assertEquals(Long.valueOf(10), f.delays.get(3));
        f.diskMs = 10;
        assertTrue(f.store.edit().commit()); // drain the latest revision without waiting
        assertEquals("c", f.disk.get("title"));
        f.store.edit().putString("title", "d").apply();
        assertEquals(Long.valueOf(5), f.delays.get(4));
        f.tasks.remove(0).run();
        assertEquals(3, f.commits);
        f.checkpoint(10);
        assertEquals("d", f.disk.get("title"));
    }

    @Test public void failedExplicitMediaFlushSupersedesShortTimer() {
        Fixture f = new Fixture(false);
        f.succeed = false;
        assertFalse(f.store.edit().putString("title", "a").commit());
        assertEquals(java.util.Arrays.asList(5L, 10L), f.delays);
        f.store.edit().putString("title", "b").apply();
        f.tasks.remove(0).run();
        assertEquals(1, f.commits);
        f.succeed = true;
        f.checkpoint(2);
        assertEquals("b", f.disk.get("title"));
        assertTrue(f.tasks.isEmpty());
    }

    @Test public void longNavigationAndMediaWritesSpaceBackgroundWorkAndKeepNewestOnly() {
        RuntimeSnapshotPreferences.PeerWrites writes = new RuntimeSnapshotPreferences.PeerWrites();
        Fixture nav = new Fixture(true, writes), media = new Fixture(false, writes);
        nav.store.edit().putLong("distance", 100).apply();
        media.store.edit().putLong("position", 1).apply();
        nav.checkpoint(7_997);
        // 22 Dec, 4.0.5. Calculated start of media checkpoint 5,122 ms later.
        media.nowMs = nav.nowMs + 5_122;
        media.checkpoint(7_995);
        assertEquals(0, media.commits);
        assertEquals(java.util.Arrays.asList(5L, 5L), media.delays);
        assertTrue(media.messages.get(0).contains("reason=slow_peer_write"));
        for (int i = 2; i <= 22; i++) media.store.edit().putLong("position", i).apply();
        assertEquals(22L, media.store.getLong("position", -1));
        assertEquals(1, media.tasks.size());
        media.nowMs += 5_000;
        media.checkpoint(7_995);
        assertEquals(22L, media.disk.get("position"));
        assertEquals(1, media.commits);
        nav.store.edit().putLong("distance", 50).apply();
        nav.nowMs = media.nowMs + 5_051;
        nav.checkpoint(1);
        assertEquals(1, nav.commits);
        assertEquals(java.util.Arrays.asList(5L, 10L, 5L), nav.delays);
        nav.nowMs += 5_000;
        nav.checkpoint(1);
        assertEquals(50L, nav.disk.get("distance"));
    }

    @Test public void dec25AlreadyObsoleteMediaSnapshotYieldsOneCheckpoint() {
        for (int[] sample : new int[][]{{3530,7,20}, {4091,10,20}, {4494,10,20},
                {3000,6,20}, {2999,10,10}, {4091,5,10}}) {
            Fixture media = new Fixture(false, new RuntimeSnapshotPreferences.PeerWrites());
            media.store.edit().putBoolean("playing", true).apply();
            media.beforeCommit = () -> {
                for (int i = 1; i <= sample[1]; i++) media.store.edit().putInt("position", i).apply();
            };
            media.checkpoint(sample[0]);
            assertEquals(Long.valueOf(sample[2]), media.delays.get(1));
            assertEquals(sample[1], media.store.getInt("position", -1));
            media.beforeCommit = () -> {};
            media.checkpoint(12);
            assertEquals(sample[1], media.disk.get("position"));
            media.store.edit().putInt("position", 50).apply();
            assertEquals(Long.valueOf(5), media.delays.get(2));
        }
    }

    @Test public void dec24RepeatedStaleMediaWritesSpaceOneCheckpointWithoutDelayingStop() {
        for (long gap : new long[]{115911, 120001}) {
            RuntimeSnapshotPreferences.PeerWrites writes = new RuntimeSnapshotPreferences.PeerWrites();
            Fixture media = new Fixture(false, writes), nav = new Fixture(true, writes);
            int[] pos = {0};
            media.store.edit().putBoolean("playing", true).apply();
            media.beforeCommit = () -> {
                for (int i = 0; i < 10; i++) media.store.edit().putInt("position", ++pos[0]).apply();
            };
            media.checkpoint(2337);
            nav.nowMs = media.nowMs + 50;
            nav.store.edit().putInt("distance", 200).apply();
            nav.checkpoint(1);
            assertEquals(0, nav.commits);
            nav.nowMs += 5000; nav.checkpoint(1);
            assertEquals(1, nav.commits);
            media.nowMs += 10000; media.checkpoint(14);
            // Sub-three-second samples isolate the pair window from the severe single-write rule.
            media.nowMs = 2337 + gap - 2494; media.checkpoint(2494);
            assertEquals(Long.valueOf(gap > 120000 ? 10 : 20), media.delays.get(3));
            assertEquals(30, media.store.getInt("position", -1));
            media.beforeCommit = () -> {};
            media.store.edit().putBoolean("playing", false).apply();
            assertEquals(Long.valueOf(5), media.delays.get(4));
            media.checkpoint(1); // retired long timer
            assertEquals(3, media.commits);
            media.checkpoint(1);
            assertEquals(Boolean.FALSE, media.disk.get("playing"));
            assertEquals(30, media.disk.get("position"));
        }
    }

    @Test public void dec23InterleavedFastCommitsDoNotEraseMediaPressureOrDelayStop() {
        Fixture media = new Fixture(false, new RuntimeSnapshotPreferences.PeerWrites());
        int[] pos = {0};
        media.store.edit().putBoolean("playing", true).apply();
        media.beforeCommit = () -> {
            media.store.edit().putInt("position", ++pos[0]).apply();
            media.store.edit().putInt("position", ++pos[0]).apply();
        };
        media.checkpoint(1366);
        media.checkpoint(35);
        media.nowMs += 40_000;
        media.checkpoint(3614);
        assertEquals(java.util.Arrays.asList(5L,10L,5L,20L), media.delays);
        assertEquals(6, media.store.getInt("position", -1));
        assertEquals(4, media.disk.get("position"));
        media.store.edit().putBoolean("playing", false).apply();
        assertEquals(Long.valueOf(5), media.delays.get(4));
        media.checkpoint(1); // superseded timer
        assertEquals(3, media.commits);
        media.checkpoint(674);
        assertEquals(Boolean.FALSE, media.disk.get("playing"));
        assertEquals(Long.valueOf(10), media.delays.get(5));
        media.beforeCommit = () -> {};
        assertTrue(media.store.edit().putInt("position", 99).commit());
        assertEquals(99, media.disk.get("position"));
    }

    @Test public void superseded408WriteSpacesOnlyOneBackgroundPeerAndNeverManualCommit() {
        RuntimeSnapshotPreferences.PeerWrites writes = new RuntimeSnapshotPreferences.PeerWrites();
        Fixture media = new Fixture(false, writes), nav = new Fixture(true, writes);
        media.store.edit().putLong("position", 0).apply();
        media.beforeCommit = () -> {
            for (int i = 1; i <= 15; i++) media.store.edit().putLong("position", i).apply();
        };
        media.checkpoint(3731);
        nav.nowMs = media.nowMs + 100;
        nav.store.edit().putInt("distance", 684).apply();
        nav.checkpoint(1);
        assertEquals(0, nav.commits);
        assertEquals(java.util.Arrays.asList(5L, 5L), nav.delays);
        nav.store.edit().putInt("distance", 490).apply();
        nav.nowMs += 5_000;
        nav.checkpoint(1);
        assertEquals(490, nav.disk.get("distance"));
        assertTrue(nav.store.edit().putInt("distance", 489).commit());
        assertEquals(489, nav.disk.get("distance"));
        assertEquals(2, nav.commits);
    }

    @Test public void peerDeadlineExpiresAndNeverShortensLocalBackoff() {
        RuntimeSnapshotPreferences.PeerWrites writes = new RuntimeSnapshotPreferences.PeerWrites();
        Fixture nav = new Fixture(true, writes), media = new Fixture(false, writes);
        nav.store.edit().putInt("distance", 12).apply();
        nav.checkpoint(4_999);
        media.nowMs = nav.nowMs;
        media.store.edit().putLong("position", 1).apply();
        media.checkpoint(400);
        assertEquals(1, media.commits);
        nav.store.edit().putInt("distance", 10).apply();
        nav.checkpoint(5_000);
        media.nowMs = nav.nowMs + 9_999;
        media.store.edit().putLong("position", 2).apply();
        media.checkpoint(400);
        assertEquals(1, media.commits);
        assertEquals(Long.valueOf(1), media.delays.get(2));
        media.nowMs += 1_000;
        media.checkpoint(400);
        media.store.edit().putLong("position", 3).apply();
        assertEquals(Long.valueOf(20), media.delays.get(3));
        nav.nowMs = media.nowMs;
        nav.store.edit().putInt("distance", 8).apply();
        nav.checkpoint(5_000);
        media.nowMs = nav.nowMs + 1;
        media.checkpoint(1);
        assertEquals(3, media.commits);
        media.nowMs = nav.nowMs + 10_000;
        media.store.edit().putLong("position", 4).apply();
        media.checkpoint(1);
        assertEquals(4, media.commits);
    }

    @Test public void slowPeerCannotStarveWritesOrUseUpAncsYields() {
        RuntimeSnapshotPreferences.PeerWrites writes = new RuntimeSnapshotPreferences.PeerWrites();
        Fixture nav = new Fixture(true, writes), media = new Fixture(false, writes);
        media.store.edit().putLong("position", 1).apply();
        nav.store.edit().putInt("distance", 3).apply();
        nav.checkpoint(5_000);
        media.nowMs = nav.nowMs;
        RuntimeSnapshotPreferences.beginAncsWrite();
        try {
            media.checkpoint(1);
            // Another slow write arrives before the deferred timer is dispatched.
            writes.slowWrite(true, TimeUnit.MILLISECONDS.toNanos(media.nowMs += 5_000));
            for (int i = 0; i < 4; i++) {
                media.checkpoint(1);
                media.nowMs += 1_000;
            }
            assertEquals(0, media.commits);
            assertEquals(java.util.Arrays.asList(5L, 5L, 1L, 1L, 1L, 1L), media.delays);
            media.checkpoint(1);
            assertEquals(1, media.commits);
            assertTrue(media.tasks.isEmpty());
        } finally { RuntimeSnapshotPreferences.endAncsWrite(); }
    }

    @Test public void stopClearAndExplicitCommitSkipPeerDelayAndRetireOldValues() {
        for (boolean navigation : new boolean[]{false, true}) {
            for (String action : new String[]{"clear", "stop", "commit"}) {
                RuntimeSnapshotPreferences.PeerWrites writes = new RuntimeSnapshotPreferences.PeerWrites();
                Fixture f = new Fixture(navigation, writes);
                String active = navigation ? "routeActive" : "playing";
                f.store.edit().putBoolean(active, true).apply();
                writes.slowWrite(!navigation, 0);
                if (action.equals("clear")) f.store.edit().clear().putInt("boot", 2).apply();
                if (action.equals("stop")) f.store.edit().putBoolean(active, false).apply();
                if (action.equals("commit")) {
                    f.checkpoint(1);
                    assertEquals(0, f.commits);
                    assertTrue(f.store.edit().putBoolean(active, false).commit());
                    assertEquals(1, f.commits);
                }
                f.checkpoint(1);
                assertEquals(1, f.commits);
                assertTrue(f.tasks.isEmpty());
                if (action.equals("clear")) assertEquals(2, f.disk.get("boot"));
                else assertEquals(false, f.disk.get(active));
            }
        }
    }

    private static final class Fixture {
        final Map<String, Object> disk = new HashMap<>();
        final List<Long> delays = new ArrayList<>();
        final List<Runnable> tasks = new ArrayList<>();
        final List<String> messages = new ArrayList<>();
        boolean succeed = true;
        int commits;
        long nowMs, diskMs;
        Runnable beforeCommit = () -> {};
        final SharedPreferences backing = (SharedPreferences) Proxy.newProxyInstance(
                SharedPreferences.class.getClassLoader(), new Class<?>[]{SharedPreferences.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("getAll")) return new HashMap<>(disk);
                    if (method.getName().equals("edit")) return editor();
                    throw new AssertionError("Unexpected disk read " + method.getName());
                });
        final RuntimeSnapshotPreferences store;

        Fixture() { this(true); }

        Fixture(boolean navigation) { this(navigation, null); }

        Fixture(boolean navigation, RuntimeSnapshotPreferences.PeerWrites writes) {
            store = new RuntimeSnapshotPreferences(backing, navigation,
                    (task, delay) -> { tasks.add(task); delays.add(delay); },
                    Runnable::run, messages::add, () -> TimeUnit.MILLISECONDS.toNanos(nowMs), writes);
        }

        void checkpoint(long durationMs) {
            diskMs = durationMs;
            tasks.remove(0).run();
        }

        SharedPreferences.Editor editor() {
            Map<String, Object> next = new HashMap<>(disk);
            return (SharedPreferences.Editor) Proxy.newProxyInstance(
                    SharedPreferences.Editor.class.getClassLoader(), new Class<?>[]{SharedPreferences.Editor.class},
                    (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "apply": throw new AssertionError("Framework QueuedWork must not be used");
                            case "clear": next.clear(); return proxy;
                            case "remove": next.remove(args[0]); return proxy;
                            case "commit":
                                beforeCommit.run(); commits++; nowMs += diskMs;
                                if (succeed) { disk.clear(); disk.putAll(next); }
                                return succeed;
                            default:
                                if (method.getName().startsWith("put")) { next.put((String) args[0], args[1]); return proxy; }
                                throw new AssertionError(method.getName());
                        }
                    });
        }
    }
}
