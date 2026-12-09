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
