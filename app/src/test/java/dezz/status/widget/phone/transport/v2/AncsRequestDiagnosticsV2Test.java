/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

import static org.junit.Assert.*;
import static dezz.status.widget.phone.transport.v2.AncsRequestDiagnosticsV2.Stage.*;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public final class AncsRequestDiagnosticsV2Test {
    private final List<String> lines = new ArrayList<>();
    private final AncsRequestDiagnosticsV2 trace =
            new AncsRequestDiagnosticsV2((stage, detail) -> lines.add(detail));

    @Test public void fieldDelaySeparatesImmediateDispatchFromSlowDataSourceAndReplay() {
        AncsSessionTokenV2 session = session(1);
        AncsConsumerCoreV2 core = ready(session);
        AncsRequestTokenV2 request = write(core.notificationSource(session, event(0, 4), 25181));
        trace.begin(request, core.diagnosticSnapshot(), 25194);
        trace.record(DISPATCHED, request, 0, core.diagnosticSnapshot(), 25194);
        core.controlPointWriteResult(request, true);
        trace.record(WRITE_RESULT, request, 0, core.diagnosticSnapshot(), 26121);
        for (int i = 0; i < 194; i++) {
            assertNull(write(core.notificationSource(session, event(4, i + 10), 26150 + i)));
        }
        byte[] response = response(4);
        int first = response.length / 3, second = 2 * response.length / 3;
        byte[][] fragments = { Arrays.copyOfRange(response, 0, first),
                Arrays.copyOfRange(response, first, second),
                Arrays.copyOfRange(response, second, response.length) };
        long[] times = {30816, 30940, 31022};
        List<AncsConsumerEffectV2> result = null;
        for (int i = 0; i < fragments.length; i++) {
            trace.fragment(session, fragments[i].length, core.diagnosticSnapshot(), times[i]);
            result = core.dataSource(session, fragments[i]);
        }
        assertTrue(has(result, AncsConsumerEffectV2.Type.NOTIFICATION));
        trace.record(COMPLETED, request, 0, core.diagnosticSnapshot(), 31023);
        String summary = last();
        assertTrue(summary, summary.contains("source_to_selected_ms=13"));
        assertTrue(summary, summary.contains("att_wait_ms=0"));
        assertTrue(summary, summary.contains("write_callback_ms=927"));
        assertTrue(summary, summary.contains("dispatch_to_first_ds_ms=5622"));
        assertTrue(summary, summary.contains("response_wait_ms=4695"));
        assertTrue(summary, summary.contains("source_age_ms=5842"));
        assertTrue(summary, summary.contains("replay_since_selected=194"));
        assertTrue(summary, summary.contains("fragments=3"));
        assertFalse(summary.contains("private-message"));
        assertFalse(summary.contains("private.app"));
        assertTrue(core.isReady(session));
    }

    @Test public void localAttWaitAndSynchronousRejectAreNotMislabelledAsIosWait() {
        AncsSessionTokenV2 session = session(2);
        AncsConsumerCoreV2 core = ready(session);
        AncsRequestTokenV2 request = write(core.notificationSource(session, event(0, 1), 80));
        trace.begin(request, core.diagnosticSnapshot(), 100);
        trace.record(DEFERRED, request, 0, core.diagnosticSnapshot(), 100);
        trace.record(DEFERRED, request, 1, core.diagnosticSnapshot(), 110);
        trace.record(DISPATCHED, request, 0, core.diagnosticSnapshot(), 300);
        trace.record(WRITE_RESULT, request, 0, core.diagnosticSnapshot(), 400);
        trace.fragment(session, 10, core.diagnosticSnapshot(), 500);
        trace.record(COMPLETED, request, 0, core.diagnosticSnapshot(), 550);
        assertTrue(last().contains("att_wait_ms=200"));
        assertTrue(last().contains("response_wait_ms=100"));
        assertTrue(last().contains("deferred=2"));
        assertTrue(last().contains("synchronous_rejects=1"));
        assertTrue(last().contains("suppressed_total=1"));
    }

    @Test public void dataMayBeatWriteCallbackAndKeepsUnknownWaitInsteadOfNegativeLatency() {
        AncsSessionTokenV2 session = session(3);
        AncsConsumerCoreV2 core = ready(session);
        AncsRequestTokenV2 request = write(core.notificationSource(session, event(0, 7), 90));
        trace.begin(request, core.diagnosticSnapshot(), 100);
        trace.record(DISPATCHED, request, 0, core.diagnosticSnapshot(), 105);
        byte[] data = response(7);
        trace.fragment(session, data.length, core.diagnosticSnapshot(), 120);
        assertFalse(has(core.dataSource(session, data), AncsConsumerEffectV2.Type.NOTIFICATION));
        trace.record(WRITE_RESULT, request, 0, core.diagnosticSnapshot(), 150);
        assertTrue(has(core.controlPointWriteResult(request, true), AncsConsumerEffectV2.Type.NOTIFICATION));
        trace.record(COMPLETED, request, 0, core.diagnosticSnapshot(), 151);
        assertTrue(last().contains("response_wait_ms=-1"));
        assertTrue(last().contains("ds_before_write_callback=true"));
        assertTrue(last().contains("dispatch_to_first_ds_ms=15"));
    }

    @Test public void staleRequestAndSessionCannotContaminateReplacement() {
        AncsSessionTokenV2 oldSession = session(4), session = session(5);
        AncsConsumerCoreV2 core = ready(oldSession);
        AncsRequestTokenV2 old = write(core.notificationSource(oldSession, event(0, 1), 50));
        trace.begin(old, core.diagnosticSnapshot(), 55);
        core.begin(session);
        core.subscriptionsReady(session);
        AncsRequestTokenV2 current = write(core.notificationSource(session, event(0, 2), 100));
        trace.begin(current, core.diagnosticSnapshot(), 110);
        trace.record(WRITE_RESULT, old, 133, core.diagnosticSnapshot(), 120);
        trace.fragment(oldSession, 1000, core.diagnosticSnapshot(), 130);
        trace.record(CANCELLED, old, 0, core.diagnosticSnapshot(), 140);
        assertTrue(lines.isEmpty());
        trace.record(DISPATCHED, current, 0, core.diagnosticSnapshot(), 150);
        trace.record(COMPLETED, current, 0, core.diagnosticSnapshot(), 160);
        assertTrue(last().contains("fragments=0"));
        assertTrue(last().contains("write_status=-1"));
        assertTrue(last().contains("source_age_ms=60"));
        int size = lines.size();
        trace.fragment(session, 1000, core.diagnosticSnapshot(), 2000);
        assertEquals(size, lines.size());
    }

    @Test public void failingDiagnosticSinkCannotChangeCoreTimeoutOrDelivery() {
        AncsRequestDiagnosticsV2 broken = new AncsRequestDiagnosticsV2((stage, detail) -> {
            throw new IllegalStateException("diagnostic storage unavailable");
        });
        AncsSessionTokenV2 session = session(6);
        AncsConsumerCoreV2 core = ready(session);
        AncsRequestTokenV2 request = write(core.notificationSource(session, event(0, 1), 100));
        broken.begin(request, core.diagnosticSnapshot(), 100);
        broken.record(DISPATCHED, request, 0, core.diagnosticSnapshot(), 110);
        assertTrue(core.isReady(session));
        broken.record(DEADLINE, request, 0, core.diagnosticSnapshot(), 15100);
        List<AncsConsumerEffectV2> timeout = core.requestDeadline(request);
        broken.record(CANCELLED, request, 0, core.diagnosticSnapshot(), 15100);
        assertEquals(15000, AncsConsumerCoreV2.REQUEST_TIMEOUT_MS);
        assertTrue(has(timeout, AncsConsumerEffectV2.Type.TERMINATE_SESSION));
        assertFalse(core.isActive(session));
        assertEquals(3, broken.sinkFailures());

        core.begin(session);
        core.subscriptionsReady(session);
        request = write(core.notificationSource(session, event(0, 2), 20000));
        broken.begin(request, core.diagnosticSnapshot(), 20000);
        broken.record(DISPATCHED, request, 0, core.diagnosticSnapshot(), 20001);
        core.controlPointWriteResult(request, true);
        assertTrue(has(core.dataSource(session, response(2)), AncsConsumerEffectV2.Type.NOTIFICATION));
        broken.record(COMPLETED, request, 0, core.diagnosticSnapshot(), 20100);
        assertTrue(core.isReady(session));
    }

    @Test public void fragmentBurstIsCoalescedButCompletionRetainsEveryByteAndTime() {
        AncsSessionTokenV2 session = session(7);
        AncsConsumerCoreV2 core = ready(session);
        AncsRequestTokenV2 request = write(core.notificationSource(session, event(0, 1), 100));
        trace.begin(request, core.diagnosticSnapshot(), 101);
        trace.record(DISPATCHED, request, 0, core.diagnosticSnapshot(), 102);
        for (int i = 0; i < 1000; i++) trace.fragment(session, 20, core.diagnosticSnapshot(), 200 + i / 10);
        trace.record(COMPLETED, request, 0, core.diagnosticSnapshot(), 300);
        assertEquals(3, lines.size());
        assertTrue(last().contains("fragments=1000"));
        assertTrue(last().contains("bytes=20000"));
        assertTrue(last().contains("last_ds_ms=299"));
        assertTrue(last().contains("suppressed_total=999"));
        for (String line : lines) assertTrue(line.length() < 2048);
    }

    @Test public void assertionAndLinkageErrorObserversCannotPreventDataSourceParsing() {
        for (Error failure : new Error[] {new AssertionError("observer"), new LinkageError("observer")}) {
            AncsRequestDiagnosticsV2 broken = new AncsRequestDiagnosticsV2((stage, detail) -> {
                throw failure;
            });
            AncsSessionTokenV2 session = session(10);
            AncsConsumerCoreV2 core = ready(session);
            AncsRequestTokenV2 request = write(core.notificationSource(session, event(0, 1), 100));
            broken.begin(request, core.diagnosticSnapshot(), 100);
            broken.record(DISPATCHED, request, 0, core.diagnosticSnapshot(), 110);
            broken.record(WRITE_RESULT, request, 0, core.diagnosticSnapshot(), 120);
            core.controlPointWriteResult(request, true);
            byte[] data = response(1);
            broken.fragment(session, data.length, core.diagnosticSnapshot(), 130);
            List<AncsConsumerEffectV2> parsed = core.dataSource(session, data);
            assertTrue(has(parsed, AncsConsumerEffectV2.Type.NOTIFICATION));
            broken.record(COMPLETED, request, 0, core.diagnosticSnapshot(), 131);
            assertEquals(4, broken.sinkFailures());
            assertTrue(core.isReady(session));
        }
    }

    @Test public void boundedConsumerSnapshotDistinguishesReplayEarlyAndPendingQueues() {
        AncsSessionTokenV2 session = session(8);
        AncsConsumerCoreV2 core = new AncsConsumerCoreV2();
        core.begin(session);
        for (int i = 0; i < 200; i++) core.notificationSource(session, event(4, i + 1), 100);
        for (int i = 0; i < 40; i++) core.notificationSource(session, event(0, i + 1), 200);
        AncsConsumerCoreV2.DiagnosticSnapshot early = core.diagnosticSnapshot();
        assertNull(early.request);
        assertEquals(-1, early.observedAtMillis);
        assertEquals(32, early.early);
        assertEquals(200, early.replay);
        core.subscriptionsReady(session);
        AncsConsumerCoreV2.DiagnosticSnapshot active = core.diagnosticSnapshot();
        assertNotNull(active.request);
        assertEquals(200, active.observedAtMillis);
        assertEquals(0, active.early);
        assertEquals(31, active.notifications);
        assertEquals(0, active.appNames);
        for (int i = 0; i < 100; i++) core.notificationSource(session, event(0, 1000 + i), 300);
        assertEquals(64, core.diagnosticSnapshot().notifications);
    }

    @Test public void closedCoreSnapshotDoesNotInventEmptyQueuesForCancelledRequest() {
        AncsSessionTokenV2 session = session(9);
        AncsConsumerCoreV2 core = ready(session);
        AncsRequestTokenV2 request = write(core.notificationSource(session, event(0, 1), 100));
        trace.begin(request, core.diagnosticSnapshot(), 110);
        core.notificationSource(session, event(0, 2), 120);
        core.close(session);
        trace.record(CANCELLED, request, 0, core.diagnosticSnapshot(), 130);
        assertTrue(last().contains("pending_notifications=-1"));
        assertTrue(last().contains("replay_since_selected=-1"));
        assertTrue(last().contains("source_age_ms=30"));
    }

    private String last() { return lines.get(lines.size() - 1); }
    private static AncsSessionTokenV2 session(long id) {
        return new AncsSessionTokenV2(new BleRouteEpoch(id, 1), id, id);
    }
    private static AncsConsumerCoreV2 ready(AncsSessionTokenV2 session) {
        AncsConsumerCoreV2 core = new AncsConsumerCoreV2();
        core.begin(session); core.subscriptionsReady(session); return core;
    }
    private static AncsRequestTokenV2 write(List<AncsConsumerEffectV2> effects) {
        for (AncsConsumerEffectV2 effect : effects)
            if (effect.type == AncsConsumerEffectV2.Type.WRITE_CONTROL_POINT) return effect.request;
        return null;
    }
    private static boolean has(List<AncsConsumerEffectV2> effects, AncsConsumerEffectV2.Type type) {
        for (AncsConsumerEffectV2 effect : effects) if (effect.type == type) return true;
        return false;
    }
    private static byte[] event(int flags, long uid) {
        return new byte[] {0, (byte) flags, 0, 1, (byte) uid, (byte) (uid >>> 8),
                (byte) (uid >>> 16), (byte) (uid >>> 24)};
    }
    private static byte[] response(long uid) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(0);
        for (int shift = 0; shift < 32; shift += 8) out.write((int) (uid >>> shift) & 255);
        int[] ids = {0, 1, 2, 3, 5};
        String[] values = {"private.app", "private-title", "", "private-message", "20261202T071301"};
        for (int i = 0; i < ids.length; i++) {
            byte[] data = values[i].getBytes(StandardCharsets.UTF_8);
            out.write(ids[i]); out.write(data.length & 255); out.write(data.length >>> 8);
            out.write(data, 0, data.length);
        }
        return out.toByteArray();
    }
}
