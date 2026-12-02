/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import org.junit.Test;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import okhttp3.Dns;

import static org.junit.Assert.*;

public final class SprutTransportTraceTest {
    @Test public void reportsResolverTimeWithoutSamplingOverheadAndPreservesFailure() throws Exception {
        AtomicLong clock = new AtomicLong(100);
        List<String> events = new ArrayList<>();
        SprutTransportTrace trace = new SprutTransportTrace(7, 12, clock::get, () -> true,
                () -> { clock.addAndGet(500); return "network_state=active"; }, events::add);
        UnknownHostException original = new UnknownHostException("private.example 192.0.2.3 secret");
        AtomicInteger calls = new AtomicInteger();
        Dns dns = trace.observe(host -> {
            calls.incrementAndGet();
            assertEquals("private.example", host);
            clock.addAndGet(20_036);
            throw original;
        });
        trace.enqueued();
        trace.workerStarted();
        try { dns.lookup("private.example"); fail("DNS must fail"); }
        catch (UnknownHostException actual) { assertSame(original, actual); }
        trace.failed(original, -1);
        assertEquals(1, calls.get());
        String joined = String.join("\n", events);
        assertTrue(joined, joined.contains("stage=dns_failed"));
        assertTrue(joined, joined.contains("dns_ms=20036"));
        assertTrue(joined, joined.contains("generation=7, connection_id=12"));
        assertTrue(joined, joined.contains("failure=dns"));
        assertTrue(joined, joined.contains("post_dns_diagnostic_ms=500"));
        assertTrue(joined, joined.contains("since_dns_continuation_ms=0"));
        assertFalse(joined.contains("private.example"));
        assertFalse(joined.contains("192.0.2.3"));
        assertFalse(joined.contains("secret"));
    }

    @Test public void lookupKeepsOriginalAddressOrderAndListIdentity() throws Exception {
        List<InetAddress> addresses = new ArrayList<>();
        addresses.add(InetAddress.getByAddress(new byte[] {127, 0, 0, 2}));
        addresses.add(InetAddress.getByAddress(new byte[] {127, 0, 0, 1}));
        List<String> events = new ArrayList<>();
        SprutTransportTrace trace = trace(events);
        assertSame(addresses, trace.observe(host -> addresses).lookup("private"));
        trace.opened(101);
        String joined = String.join("\n", events);
        assertTrue(joined.contains("address_count=2"));
        assertTrue(joined.contains("http_status=101"));
        assertFalse(joined.contains("127.0.0"));
    }

    @Test public void eventAndSampleBoundsReserveTheTerminalOutcome() throws Exception {
        List<String> events = new ArrayList<>();
        AtomicInteger samples = new AtomicInteger();
        SprutTransportTrace trace = new SprutTransportTrace(1, 2, () -> 100L, () -> true,
                () -> "network_state=active, sample=" + samples.incrementAndGet(), events::add);
        Dns dns = trace.observe(host -> Collections.emptyList());
        trace.enqueued();
        trace.workerStarted();
        for (int i = 0; i < 100; i++) dns.lookup("private");
        trace.opened(101);
        trace.failed(new UnknownHostException("late"), -1);
        dns.lookup("late");
        assertEquals(SprutTransportTrace.MAX_EVENTS, events.size());
        assertEquals(SprutTransportTrace.MAX_NETWORK_SAMPLES, samples.get());
        assertTrue(events.get(events.size() - 1).contains("stage=websocket_open"));
        assertTrue(events.get(events.size() - 1).contains("dns_attempts=100"));
        assertTrue(events.get(events.size() - 1).contains("sample=6"));
    }

    @Test public void disabledDiagnosticsDoNotReadNetworkOrAlterLookup() throws Exception {
        AtomicInteger observations = new AtomicInteger();
        SprutTransportTrace trace = new SprutTransportTrace(1, 1, () -> 100L, () -> false,
                () -> { observations.incrementAndGet(); return "unknown"; },
                line -> observations.incrementAndGet());
        List<InetAddress> addresses = Collections.emptyList();
        trace.enqueued();
        trace.workerStarted();
        assertSame(addresses, trace.observe(host -> addresses).lookup("private"));
        trace.opened(101);
        assertEquals(0, observations.get());
    }

    @Test public void brokenClockSinkNetworkAndGateNeverChangeDnsResult() throws Exception {
        List<InetAddress> addresses = Collections.emptyList();
        SprutTransportTrace clock = new SprutTransportTrace(1, 1,
                () -> { throw new AssertionError("clock"); }, () -> true,
                () -> "unknown", line -> {});
        SprutTransportTrace sink = new SprutTransportTrace(1, 1, () -> 1L, () -> true,
                () -> { throw new LinkageError("network"); },
                line -> { throw new AssertionError("sink"); });
        SprutTransportTrace gate = new SprutTransportTrace(1, 1, () -> 1L,
                () -> { throw new LinkageError("gate"); }, () -> "unknown", line -> {});
        for (SprutTransportTrace trace : new SprutTransportTrace[] {clock, sink, gate}) {
            trace.enqueued(); trace.workerStarted();
            assertSame(addresses, trace.observe(host -> addresses).lookup("private"));
            trace.opened(101);
        }
    }

    @Test public void noDnsBoundaryRemainsUnknownForLiteralAddressOrProxy() {
        List<String> events = new ArrayList<>();
        SprutTransportTrace trace = trace(events);
        trace.enqueued(); trace.workerStarted(); trace.opened(101);
        String terminal = events.get(events.size() - 1);
        assertTrue(terminal.contains("dns_attempts=0"));
        assertTrue(terminal.contains("since_last_dns_end_ms=-1"));
        assertTrue(terminal.contains("connect_tls_upgrade_combined"));
    }

    @Test public void enablingDiagnosticsMidAttemptKeepsTheOriginalEnqueueTime() {
        boolean[] enabled = {false};
        AtomicLong now = new AtomicLong(100);
        List<String> events = new ArrayList<>();
        SprutTransportTrace trace = new SprutTransportTrace(1, 2, now::get, () -> enabled[0],
                () -> "network_state=unknown", events::add);
        trace.enqueued();
        now.set(20_100); enabled[0] = true;
        trace.opened(101);
        assertEquals(1, events.size());
        assertTrue(events.get(0).contains("elapsed_ms=20000"));
    }

    @Test public void hiddenSecondDnsInvalidatesTheEarlierContinuationPair() throws Exception {
        boolean[] enabled = {true};
        AtomicLong now = new AtomicLong(100);
        List<String> events = new ArrayList<>();
        SprutTransportTrace trace = new SprutTransportTrace(1, 2, now::get, () -> enabled[0],
                () -> "network_state=unknown", events::add);
        Dns dns = trace.observe(host -> { now.addAndGet(20_000); return Collections.emptyList(); });
        trace.enqueued();
        dns.lookup("first");
        enabled[0] = false;
        dns.lookup("second");
        enabled[0] = true;
        trace.opened(101);
        String terminal = events.get(events.size() - 1);
        assertTrue(terminal.contains("elapsed_ms=40000"));
        assertTrue(terminal.contains("since_last_dns_end_ms=-1"));
        assertTrue(terminal.contains("post_dns_diagnostic_ms=-1"));
        assertTrue(terminal.contains("since_dns_continuation_ms=-1"));
    }

    @Test public void errorsHaveOnlyFiniteCategories() {
        assertEquals("tls", SprutTransportTrace.failureKind(new javax.net.ssl.SSLException("secret")));
        assertEquals("timeout", SprutTransportTrace.failureKind(new java.net.SocketTimeoutException()));
        assertEquals("connect", SprutTransportTrace.failureKind(new java.net.ConnectException()));
        assertEquals("io", SprutTransportTrace.failureKind(new java.io.IOException()));
        assertEquals("other", SprutTransportTrace.failureKind(new AssertionError("private")));
    }

    private static SprutTransportTrace trace(List<String> events) {
        return new SprutTransportTrace(1, 2, () -> 100L, () -> true,
                () -> "network_state=unknown", events::add);
    }
}
