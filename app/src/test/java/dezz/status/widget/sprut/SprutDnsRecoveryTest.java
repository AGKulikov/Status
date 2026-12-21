/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import okhttp3.Dns;
import org.junit.Test;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.*;
import static org.junit.Assert.*;

/** Real blocked resolver calls; no sleep, copied retry reducer, or unbounded executor. */
public class SprutDnsRecoveryTest {
    private static SprutDnsRecovery.Route ready(Object network) {
        return new SprutDnsRecovery.Route(true, network, true);
    }

    @Test public void transientRouteReadingsCannotConsumeWifiDropRetry() {
        SprutDnsRecovery.Route wired = new SprutDnsRecovery.Route(true, "wired", true, true, null);
        for (SprutDnsRecovery.Route latest : new SprutDnsRecovery.Route[]{
                SprutDnsRecovery.Route.unknown(), new SprutDnsRecovery.Route(true, null, false),
                new SprutDnsRecovery.Route(true, "wifi", false)}) {
            assertFalse(SprutDnsRecovery.resumeAfterDrop(wired, wired, latest, 1_500L, 981L));
            assertFalse(SprutDnsRecovery.resumeAfterDrop(wired, null, latest, 1_500L, 981L));
        }
        assertTrue(SprutDnsRecovery.resumeAfterDrop(wired, wired, ready("wifi"), 2_000L, 981L));
    }

    @Test public void replacementOfDrainingLookupIsNotAFreeSlotOnSameEthernet() {
        SprutDnsRecovery.Route wired = new SprutDnsRecovery.Route(true, "wired", true, true, null);
        SprutDnsRecovery.Route replacement = new SprutDnsRecovery.Route(true, "wired", true, true, null);
        assertFalse(SprutDnsRecovery.resumeAfterDrop(wired, replacement, wired, 2_000L, 981L));
        assertTrue(SprutDnsRecovery.resumeAfterDrop(wired, null, wired, 2_000L, 981L));
    }

    @Test public void wifiLossDoesNotRepeatPendingEthernetLookupAndReturnWakesRetry() throws Exception {
        SprutDnsRecovery.Budget budget = new SprutDnsRecovery.Budget();
        SprutCloudTransport.Endpoint bound = new SprutCloudTransport.Endpoint() {
            public List<InetAddress> lookup(String host) { throw new AssertionError("extra lookup"); }
            public java.net.Socket socket() { throw new AssertionError("extra socket"); }
            public boolean gone() { return false; }
            public boolean alternate() { return false; }
        };
        SprutDnsRecovery.Route wired = new SprutDnsRecovery.Route(true, "wired", true,
                true, Collections.emptyList(), bound);
        try (Blocked lookup = new Blocked(() -> wired, budget, false)) {
            assertNull(budget.drainingEthernet());
            assertTrue(lookup.recovery.retireIfNetworkImproved(ready("wifi")));
            assertSame(wired, budget.drainingEthernet());
            assertFalse(SprutDnsRecovery.resumeAfterDrop(wired, budget.drainingEthernet(),
                    ready("wifi"), 200L, 981L));
            // KX11 20 December. The first lookup was still running 11 s into the outage.
            assertFalse(SprutDnsRecovery.resumeAfterDrop(wired, budget.drainingEthernet(),
                    wired, 11_000L, 981L));
            assertTrue(SprutDnsRecovery.resumeAfterDrop(wired, budget.drainingEthernet(),
                    ready("wifi-returned"), 11_100L, 981L));
        }
        assertNull(budget.drainingEthernet());
        assertTrue(SprutDnsRecovery.resumeAfterDrop(wired, budget.drainingEthernet(),
                wired, 1_100L, 981L));
    }

    @Test public void ordinaryResultAndExceptionArePreserved() throws Exception {
        SprutDnsRecovery recovery = new SprutDnsRecovery(() -> ready("A"));
        List<InetAddress> result = Collections.singletonList(InetAddress.getLoopbackAddress());
        assertSame(result, recovery.observe(host -> result).lookup("fixture.invalid"));
        assertFalse(recovery.retireIfNetworkImproved(ready("B")));
        UnknownHostException failure = new UnknownHostException("fixture");
        assertSame(failure, assertThrows(UnknownHostException.class,
                () -> recovery.observe(host -> { throw failure; }).lookup("fixture.invalid")));
    }

    @Test public void onlyReadyChangedNetworkCanRetireActiveLookup() throws Exception {
        try (Blocked blocked = new Blocked(() -> ready("A"), new SprutDnsRecovery.Budget(), false)) {
            assertFalse(blocked.recovery.retireIfNetworkImproved(ready("A")));
            assertTrue(blocked.recovery.takeDiagnostic().contains("dns_recovery_reason=same_ready_route"));
            assertFalse(blocked.recovery.retireIfNetworkImproved(SprutDnsRecovery.Route.unknown()));
            assertTrue(blocked.recovery.takeDiagnostic().contains("dns_recovery_reason=latest_route_unknown"));
            assertFalse(blocked.recovery.retireIfNetworkImproved(new SprutDnsRecovery.Route(true, "B", false)));
            assertTrue(blocked.recovery.takeDiagnostic().contains("dns_recovery_reason=default_not_ready"));
            assertFalse(blocked.recovery.retireIfNetworkImproved(new SprutDnsRecovery.Route(true, null, true)));
            assertTrue(blocked.recovery.takeDiagnostic().contains("dns_recovery_reason=no_default_network"));
            assertTrue(blocked.recovery.retireIfNetworkImproved(ready("B")));
            assertTrue(blocked.recovery.takeDiagnostic().contains("dns_recovery_reason=ready_route_improved"));
            assertFalse(blocked.recovery.retireIfNetworkImproved(ready("C")));
            blocked.release.countDown();
            assertTrue(assertThrows(ExecutionException.class,
                    () -> blocked.result.get(2, TimeUnit.SECONDS)).getCause() instanceof UnknownHostException);
            assertThrows(UnknownHostException.class,
                    () -> blocked.recovery.observe(host -> Collections.emptyList()).lookup("fixture.invalid"));
        }
    }

    @Test public void newlyReadySameRouteAndAbsentRouteAreEligible() throws Exception {
        for (Object origin : new Object[]{null, "A"}) {
            try (Blocked blocked = new Blocked(
                    () -> new SprutDnsRecovery.Route(true, origin, false),
                    new SprutDnsRecovery.Budget(), false)) {
                assertTrue(blocked.recovery.retireIfNetworkImproved(ready("A")));
            }
        }
    }

    @Test public void failedNetworkInspectionDoesNotCancelResolver() throws Exception {
        try (Blocked blocked = new Blocked(() -> { throw new SecurityException("unavailable"); },
                new SprutDnsRecovery.Budget(), false)) {
            assertFalse(blocked.recovery.retireIfNetworkImproved(ready("B")));
            blocked.release.countDown();
            assertEquals(1, blocked.result.get(2, TimeUnit.SECONDS).size());
        }
    }

    @Test public void budgetRemainsHeldUntilActualResolverReturnIncludingFailure() throws Exception {
        for (boolean failure : new boolean[]{false, true}) {
            SprutDnsRecovery.Budget budget = new SprutDnsRecovery.Budget();
            try (Blocked first = new Blocked(() -> ready("A"), budget, failure);
                 Blocked second = new Blocked(() -> ready("B"), budget, false)) {
                assertTrue(first.recovery.retireIfNetworkImproved(ready("B")));
                assertEquals(SprutDnsRecovery.Decision.WAITING_FOR_BUDGET,
                        second.recovery.tryRetireIfNetworkImproved(ready("C")));
                assertEquals(SprutDnsRecovery.Decision.UNCHANGED,
                        second.recovery.tryRetireIfNetworkImproved(ready("B")));
                first.release.countDown();
                assertThrows(ExecutionException.class, () -> first.result.get(2, TimeUnit.SECONDS));
                assertTrue(second.recovery.retireIfNetworkImproved(ready("C")));
            }
        }
    }

    @Test public void wifiRetrySucceedsAfterEthernetDnsFailureBeforeRetiredWifiFails() throws Exception {
        SprutDnsRecovery.Budget budget = new SprutDnsRecovery.Budget();
        SprutDnsRecovery.Route wifi = ready("wifi");
        SprutDnsRecovery.Route wired = new SprutDnsRecovery.Route(true, "wired", true, true, null);
        java.util.concurrent.atomic.AtomicReference<SprutDnsRecovery.Route> route =
                new java.util.concurrent.atomic.AtomicReference<>(wifi);
        try (Blocked first = new Blocked(route::get, budget, true)) {
            route.set(wired);
            assertTrue(first.recovery.retireIfNetworkImproved(wired));
            try (Blocked second = new Blocked(route::get, budget, true)) {
                route.set(wifi);
                assertEquals(SprutDnsRecovery.Decision.WAITING_FOR_BUDGET,
                        second.recovery.tryRetireIfNetworkImproved(wifi));
                second.release.countDown();
                ExecutionException failure = assertThrows(ExecutionException.class,
                        () -> second.result.get(2, TimeUnit.SECONDS));
                assertTrue(failure.getCause() instanceof UnknownHostException);
                assertSame(wired, second.recovery.failedRoute());
                assertTrue(wifi.improvesOn(second.recovery.failedRoute()));
            }

            // A completed Ethernet failure permits a normal retry, not a second retirement.
            SprutDnsRecovery current = new SprutDnsRecovery(route::get, budget);
            List<InetAddress> answer = Collections.singletonList(InetAddress.getLoopbackAddress());
            assertEquals(answer, current.observe(host -> answer).lookup("fixture.invalid"));
            assertFalse(first.result.isDone());
            assertFalse(budget.acquire(current));
            first.release.countDown();
            ExecutionException late = assertThrows(ExecutionException.class,
                    () -> first.result.get(2, TimeUnit.SECONDS));
            assertTrue(late.getCause() instanceof UnknownHostException);
            assertNull(first.recovery.failedRoute());
            assertNull(current.failedRoute());
            assertTrue(budget.acquire(current));
            budget.release(current);
        }
    }

    @Test public void racingReturnAndNetworkSignalAlwaysPreserveBound() throws Exception {
        for (int repeat = 0; repeat < 50; repeat++) {
            SprutDnsRecovery.Budget budget = new SprutDnsRecovery.Budget();
            try (Blocked first = new Blocked(() -> ready("A"), budget, false)) {
                first.release.countDown();
                first.recovery.retireIfNetworkImproved(ready("B"));
                try { first.result.get(2, TimeUnit.SECONDS); }
                catch (ExecutionException expectedRetirement) {
                    assertTrue(expectedRetirement.getCause() instanceof UnknownHostException);
                }
                try (Blocked second = new Blocked(() -> ready("B"), budget, false)) {
                    assertTrue("Previous lookup must release its permit", second.recovery.retireIfNetworkImproved(ready("C")));
                }
            }
        }
    }

    @Test public void diagnosticsAreBoundedAndDoNotRetireAnUnreadyLookup() throws Exception {
        try (Blocked blocked = new Blocked(() -> ready("private-origin"), new SprutDnsRecovery.Budget(), false)) {
            int emitted = 0;
            for (int i = 0; i < 40; i++) {
                SprutDnsRecovery.Route route = i % 2 == 0 ? SprutDnsRecovery.Route.unknown()
                        : new SprutDnsRecovery.Route(true, "private-new-route", false);
                assertEquals(SprutDnsRecovery.Decision.UNCHANGED,
                        blocked.recovery.tryRetireIfNetworkImproved(route));
                String record = blocked.recovery.takeDiagnostic();
                if (!record.isEmpty()) emitted++;
                assertFalse(record.contains("private"));
            }
            assertEquals(12, emitted);
            assertTrue("Exhausting diagnostics must not consume retirement budget",
                    blocked.recovery.retireIfNetworkImproved(ready("ready-new-route")));
        }
    }

    @Test public void outerClientGuardsHaveDistinctReasonsWithoutResolverWork() {
        SprutDnsRecovery recovery = new SprutDnsRecovery(() -> { throw new AssertionError("no route read"); });
        recovery.clientGate(true, false);
        assertTrue(recovery.takeDiagnostic().contains("dns_recovery_reason=client_stopped"));
        recovery.clientGate(false, true);
        assertTrue(recovery.takeDiagnostic().contains("dns_recovery_reason=client_open"));
        recovery.clientGate(false, false);
        assertTrue(recovery.takeDiagnostic().contains("dns_recovery_reason=socket_absent"));
        assertEquals("", recovery.takeDiagnostic());
    }

    @Test public void failedValidatedEthernetDoesNotBecomeReadyFromItsOwnRepeatedHint()
            throws Exception {
        SprutDnsRecovery.Route ethernet = new SprutDnsRecovery.Route(true, "wired", true,
                true, Collections.singletonList(InetAddress.getLoopbackAddress()));
        SprutDnsRecovery recovery = new SprutDnsRecovery(() -> ethernet);
        assertThrows(UnknownHostException.class, () -> recovery.observe(host -> {
            throw new UnknownHostException("fixture");
        }).lookup("fixture.invalid"));
        assertSame(ethernet, recovery.failedRoute());
        assertFalse(ethernet.improvesOn(recovery.failedRoute()));
        assertEquals(5_000L, ethernet.retryDelay(925L));
        assertEquals(30_000L, ethernet.retryDelay(30_000L));
        assertEquals(925L, ready("wifi").retryDelay(925L));
        assertTrue(ready("wifi").improvesOn(ethernet));
        assertFalse(new SprutDnsRecovery.Route(true, "wifi", false).improvesOn(ethernet));
        recovery.observe(host -> Collections.singletonList(InetAddress.getLoopbackAddress()))
                .lookup("fixture.invalid");
        assertNull("Do not attribute subsequent TLS/auth failures to DNS", recovery.failedRoute());
    }

    @Test public void firstFailureOnFreshDefaultDoesNotInheritPreviousNetworkBackoff() {
        SprutDnsRecovery.Route wifi = ready("wifi");
        // 18:23:47: lookup on the new route failed in 1 ms, previous retry delay 8115 ms.
        assertEquals(2_500L, wifi.retryDelay(8_115L, ready("wifi")));
        assertEquals(925L, wifi.retryDelay(925L, ready("wifi")));
        assertEquals(30_000L, wifi.retryDelay(30_000L, null));
        assertEquals(30_000L, wifi.retryDelay(30_000L, ready("other")));
        assertEquals(30_000L, wifi.retryDelay(30_000L, SprutDnsRecovery.Route.unknown()));
        assertEquals(30_000L, new SprutDnsRecovery.Route(true, "wifi", false)
                .retryDelay(30_000L, wifi));
        SprutDnsRecovery.Route ethernet = new SprutDnsRecovery.Route(true, "wired", true, true, null);
        assertEquals(5_000L, ethernet.retryDelay(925L, ethernet));
        assertEquals(30_000L, ethernet.retryDelay(30_000L, ethernet));
    }

    @Test public void freshNetworkHintCannotTransferToAnotherDnsConfiguration() throws Exception {
        SprutDnsRecovery.Route previous = new SprutDnsRecovery.Route(true, "wifi", true,
                false, Collections.singletonList(InetAddress.getByAddress(new byte[]{127,0,0,1})));
        SprutDnsRecovery.Route current = new SprutDnsRecovery.Route(true, "wifi", true,
                false, Collections.singletonList(InetAddress.getByAddress(new byte[]{127,0,0,2})));
        assertEquals(30_000L, current.retryDelay(30_000L, previous));
    }

    @Test public void completedOldAnswerCannotCrossNetworkBeforeDeferredCheck() throws Exception {
        java.util.concurrent.atomic.AtomicReference<SprutDnsRecovery.Route> route =
                new java.util.concurrent.atomic.AtomicReference<>(ready("A"));
        java.util.concurrent.atomic.AtomicInteger starts = new java.util.concurrent.atomic.AtomicInteger();
        SprutDnsRecovery recovery = new SprutDnsRecovery(route::get, starts::incrementAndGet);
        assertThrows(UnknownHostException.class, () -> recovery.observe(host -> {
            assertTrue(recovery.resolving());
            route.set(ready("B"));
            return Collections.singletonList(InetAddress.getLoopbackAddress());
        }).lookup("fixture.invalid"));
        assertEquals(1, starts.get());
        assertTrue(route.get().improvesOn(recovery.failedRoute()));
        assertFalse(recovery.resolving());
    }

    @Test public void sameNetworkChangedServersCanRescueButReorderingCannot() throws Exception {
        InetAddress one = InetAddress.getByAddress(new byte[]{127,0,0,1});
        InetAddress two = InetAddress.getByAddress(new byte[]{127,0,0,2});
        SprutDnsRecovery.Route original = new SprutDnsRecovery.Route(true, "A", true,
                false, java.util.Arrays.asList(one, two));
        try (Blocked blocked = new Blocked(() -> original, new SprutDnsRecovery.Budget(), false)) {
            assertFalse(blocked.recovery.retireIfNetworkImproved(
                    new SprutDnsRecovery.Route(true, "A", true, false, java.util.Arrays.asList(two, one))));
            assertFalse(blocked.recovery.retireIfNetworkImproved(ready("A")));
            assertTrue(blocked.recovery.retireIfNetworkImproved(
                    new SprutDnsRecovery.Route(true, "A", true, false, Collections.singletonList(two))));
            assertFalse(blocked.recovery.takeDiagnostic().contains(one.getHostAddress()));
        }
    }

    @Test public void missingWatchSchedulerDoesNotBreakSuccessfulResolution() throws Exception {
        SprutDnsRecovery recovery = new SprutDnsRecovery(() -> ready("A"),
                () -> { throw new RejectedExecutionException(); });
        recovery.observe(host -> Collections.singletonList(InetAddress.getLoopbackAddress()))
                .lookup("fixture.invalid");
        assertFalse(recovery.resolving());
        assertNull(recovery.failedRoute());
    }

    private static final class Blocked implements AutoCloseable {
        final CountDownLatch release = new CountDownLatch(1);
        final SprutDnsRecovery recovery;
        final ExecutorService executor = Executors.newSingleThreadExecutor();
        final Future<List<InetAddress>> result;

        Blocked(java.util.function.Supplier<SprutDnsRecovery.Route> route,
                SprutDnsRecovery.Budget budget, boolean fail) throws Exception {
            recovery = new SprutDnsRecovery(route, budget);
            CountDownLatch entered = new CountDownLatch(1);
            Dns resolver = recovery.observe(host -> {
                entered.countDown();
                try {
                    if (!release.await(5, TimeUnit.SECONDS)) throw new AssertionError("fixture not released");
                } catch (InterruptedException interrupted) { throw new AssertionError(interrupted); }
                if (fail) throw new UnknownHostException("fixture DNS failure");
                return Collections.singletonList(InetAddress.getLoopbackAddress());
            });
            result = executor.submit(() -> resolver.lookup("fixture.invalid"));
            assertTrue(entered.await(2, TimeUnit.SECONDS));
        }

        public void close() throws Exception {
            release.countDown();
            try { result.get(2, TimeUnit.SECONDS); } catch (ExecutionException expected) { }
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(2, TimeUnit.SECONDS));
        }
    }
}
