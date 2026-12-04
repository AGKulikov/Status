/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import org.junit.Test;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import static org.junit.Assert.*;

public final class SprutNetworkDiagnosticsTest {
    @Test public void lateOldGenerationCannotReplaceTheNewObserversCorrelation() {
        Object current = new Object();
        SprutNetworkDiagnostics d = new SprutNetworkDiagnostics(() -> reading(current, 1), () -> 10L);
        d.event(8, SprutNetworkDiagnostics.Event.AVAILABLE, reading(current, 1));
        assertEquals("stage=stale_network_event",
                d.event(7, SprutNetworkDiagnostics.Event.LOST, reading(new Object(), -1)));
        String sample = d.sample();
        assertTrue(sample.contains("network_observer_generation=8"));
        assertTrue(sample.contains("default_event_seq=1"));
        assertTrue(sample.contains("default_event=available"));
        assertTrue(sample.contains("event_matches_sampled_default=1"));
    }

    @Test public void defaultCallbacksCorrelateWithDnsSamplesWithoutInventingSampledRouteChanges() {
        AtomicLong clock = new AtomicLong(100);
        Object wifi = new Object() { public String toString() { throw new AssertionError("private id"); } };
        Object ethernet = new Object() { public String toString() { throw new AssertionError("private id"); } };
        SprutNetworkDiagnostics.Reading[] current = {reading(wifi, 1)};
        SprutNetworkDiagnostics d = new SprutNetworkDiagnostics(() -> current[0], clock::get);
        assertTrue(d.sample().contains("default_event_seq=0"));
        String event = d.event(7, SprutNetworkDiagnostics.Event.LOST, reading(wifi, -1));
        assertTrue(event.contains("event=lost"));
        assertTrue(event.contains("event_network_seq=1"));
        clock.set(150);
        d.event(7, SprutNetworkDiagnostics.Event.AVAILABLE, reading(ethernet, -1));
        clock.set(175);
        String sample = d.sample();
        assertTrue(sample.contains("default_network_seq=1"));
        assertTrue(sample.contains("default_event_seq=2"));
        assertTrue(sample.contains("network_observer_generation=7"));
        assertTrue(sample.contains("default_event_age_ms=25"));
        assertTrue(sample.contains("event_matches_sampled_default=0"));
        current[0] = reading(ethernet, 1);
        sample = d.sample();
        assertTrue(sample.contains("default_network_seq=2"));
        assertTrue(sample.contains("event_matches_sampled_default=1"));
    }

    @Test public void separatesWifiHintsFromSampledDefaultRouteAndHidesIdentity() {
        AtomicLong clock = new AtomicLong(10);
        Object identity = new Object() {
            @Override public String toString() { throw new AssertionError("identity is private"); }
        };
        SprutNetworkDiagnostics.Reading[] reading = {reading(identity, 0)};
        SprutNetworkDiagnostics diagnostics = new SprutNetworkDiagnostics(() -> reading[0], clock::get);
        String first = diagnostics.sample();
        assertTrue(first.contains("default_network_seq=1"));
        assertTrue(first.contains("available_hint_seq=0"));
        assertTrue(first.contains("available_hint_age_ms=-1"));
        diagnostics.availableHint();
        clock.set(25);
        assertTrue(diagnostics.sample().contains("available_hint_age_ms=15"));
        assertTrue(diagnostics.sample().contains("default_network_seq=1"));
        reading[0] = reading(identity, 1);
        assertTrue(diagnostics.sample().contains("validated=1"));
        assertTrue(diagnostics.sample().contains("default_network_seq=1"));
        reading[0] = reading(null, -1);
        assertTrue(diagnostics.sample().contains("network_state=none"));
        assertTrue(diagnostics.sample().contains("default_network_seq=2"));
        reading[0] = reading(new Object(), 1);
        assertTrue(diagnostics.sample().contains("default_network_seq=3"));
    }

    @Test public void inaccessibleNetworkIsUnknownAndDoesNotInventRouteChange() {
        boolean[] fail = {false};
        Object route = new Object();
        SprutNetworkDiagnostics diagnostics = new SprutNetworkDiagnostics(() -> {
            if (fail[0]) throw new SecurityException("private exception");
            return reading(route, 1);
        }, () -> 10L);
        assertTrue(diagnostics.sample().contains("default_network_seq=1"));
        fail[0] = true;
        assertEquals("network_state=unknown, available_hint_seq=0, network_diagnostic_failures=1",
                diagnostics.sample());
        fail[0] = false;
        assertTrue(diagnostics.sample().contains("default_network_seq=1"));
    }

    @Test public void slowOffMainReaderCannotBlockMainAvailabilityHint() throws Exception {
        CountDownLatch entered = new CountDownLatch(1), release = new CountDownLatch(1);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        SprutNetworkDiagnostics diagnostics = new SprutNetworkDiagnostics(() -> {
            entered.countDown();
            try { if (!release.await(5, TimeUnit.SECONDS)) throw new AssertionError("timeout"); }
            catch (InterruptedException e) { throw new AssertionError(e); }
            return reading(null, -1);
        }, () -> 10L);
        try {
            Future<String> sample = workers.submit(diagnostics::sample);
            assertTrue(entered.await(2, TimeUnit.SECONDS));
            workers.submit(diagnostics::availableHint).get(1, TimeUnit.SECONDS);
            release.countDown();
            assertTrue(sample.get(2, TimeUnit.SECONDS).contains("available_hint_seq=1"));
        } finally { release.countDown(); workers.shutdownNow(); }
    }

    @Test public void clockFailureRemainsUnknown() {
        SprutNetworkDiagnostics diagnostics = new SprutNetworkDiagnostics(
                () -> reading(new Object(), 1), () -> { throw new LinkageError("clock"); });
        diagnostics.availableHint();
        assertTrue(diagnostics.sample().contains("network_state=unknown"));
    }

    private static SprutNetworkDiagnostics.Reading reading(Object identity, int validated) {
        return new SprutNetworkDiagnostics.Reading(identity, 1, 1, validated, 0, 2);
    }
}
