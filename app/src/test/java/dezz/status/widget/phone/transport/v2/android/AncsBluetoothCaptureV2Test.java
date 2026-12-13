/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2.android;

import dezz.status.widget.phone.transport.v2.AncsCallbackDiagnosticsV2.Event;
import dezz.status.widget.phone.transport.v2.AncsConnectionAttemptV2;
import dezz.status.widget.phone.transport.v2.BleRouteEpoch;
import dezz.status.widget.phone.transport.v2.BleRouteToken;
import dezz.status.widget.phone.transport.v2.IphoneBleMode;

import org.junit.Test;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import static dezz.status.widget.phone.transport.v2.android.AncsBluetoothCaptureV2.Trigger.*;
import static org.junit.Assert.*;

public final class AncsBluetoothCaptureV2Test {
    private static final String PEER = "02:00:00:00:00:01";
    private static final long RECEIVED = 1797095344017L;
    private static final String LOG = "1797095344.012  678  912 D BluetoothGatt: "
            + "onClientConnectionState() - status=133 clientIf=7 device=" + PEER
            + "\n1797095344.008 431 990 W bt_bta_gattc: "
            + "bta_gattc_conn_cback: cif=7 connected=0 conn_id=0x0107 reason=0x0100\n";
    private static final String PRIVATE = "raw.message.must.never.appear";

    private static void reply(String command, Consumer<byte[]> sink, String body, boolean ended) {
        Matcher m = Pattern.compile("NATRO_EXIT_[0-9a-f]{32}").matcher(command);
        assertTrue(m.find());
        String key = m.group();
        String framed = PRIVATE + "\n" + key + "_BEGIN\r\n" + body
                + (ended ? "\r\n" + key + ":0\r\n" : "");
        byte[] chunk = framed.getBytes(StandardCharsets.UTF_8);
        for (int p = 0; p < chunk.length; p += 997) {
            sink.accept(java.util.Arrays.copyOfRange(chunk, p, Math.min(chunk.length, p + 997)));
        }
    }

    private static String read(AncsBluetoothCaptureV2.Reader reader) {
        return AncsBluetoothCaptureV2.collect(reader, () -> true, CONNECTION, PEER, 133, 678, RECEIVED - 30017, RECEIVED);
    }

    @Test public void actualAdbFramesGiveOnlyAllowlistedMetadata() {
        AtomicInteger calls = new AtomicInteger();
        String result = read((command, sink, timeout) -> {
            assertTrue(timeout > 0 && timeout <= 5500);
            assertFalse(command.contains(PEER));
            assertFalse(command.contains("su "));
            if (calls.incrementAndGet() == 1) {
                assertTrue(command.contains("logcat -b main -b system -d"));
                reply(command, sink, LOG + PRIVATE, true);
            } else {
                assertTrue(command.contains("dumpsys -t 4 bluetooth_manager"));
                reply(command, sink, PRIVATE + " " + PEER + "\n" + AncsHciSummaryV2Test.CANCEL, true);
            }
        });
        assertEquals(2, calls.get());
        assertTrue(result, result.contains("client_if=7"));
        assertTrue(result, result.contains("native_reason=256"));
        assertTrue(result, result.contains("hci=cancel_sequence"));
        assertFalse(result.contains(PRIVATE));
        assertFalse(result.contains(PEER));
        assertFalse(result.contains("NATRO_EXIT_"));
        assertFalse(result.contains("ApiGm9"));
        assertTrue(result.length() < 1024);
    }

    @Test public void noSuccessFromPartialFramesDeniedOutputOrOversize() {
        String result = read((command, sink, timeout) -> {
            boolean log = command.contains("logcat");
            reply(command, sink, log ? LOG : "Permission Denial " + PRIVATE, !log);
        });
        assertEquals("logcat=incomplete, dump=denied", result);
        result = read((command, sink, timeout) ->
                reply(command, sink, command.contains("logcat") ? LOG + PRIVATE.repeat(6000)
                        : "DUMP TIMEOUT " + PRIVATE, true));
        assertEquals("logcat=truncated, dump=incomplete", result);
    }

    @Test public void transportFailureDoesNotRetryOrRecordExceptionDetails() {
        AtomicInteger calls = new AtomicInteger();
        String result = read((command, sink, timeout) -> {
            calls.incrementAndGet();
            throw new IOException(PRIVATE);
        });
        assertEquals("logcat=read_failed, dump=skipped", result);
        assertEquals(1, calls.get());
        result = read((command, sink, timeout) -> {
            if (command.contains("dumpsys")) throw new IOException(PRIVATE);
            reply(command, sink, LOG, true);
        });
        assertTrue(result.contains("native_reason=256"));
        assertTrue(result.endsWith("dump=read_failed"));
        assertFalse(result.contains(PRIVATE));
    }

    @Test public void invalidationPreventsNextCommandAndDiscardsOldEvidence() {
        AtomicInteger count = new AtomicInteger();
        AncsBluetoothCaptureV2.Reader reader = (command, sink, timeout) -> {
            count.incrementAndGet();
            reply(command, sink, LOG, true);
        };
        assertEquals("capture=invalidated", AncsBluetoothCaptureV2.collect(reader,
                () -> false, CONNECTION, PEER, 133, 678, RECEIVED - 30017, RECEIVED));
        assertEquals(0, count.get());
        assertEquals("capture=invalidated", AncsBluetoothCaptureV2.collect(reader,
                () -> count.get() == 0, CONNECTION, PEER, 133, 678, RECEIVED - 30017, RECEIVED));
        assertEquals(1, count.get());
    }

    @Test public void noQueueOrConcurrentReaderDuringBurst() {
        AncsBluetoothCaptureV2.Gate gate = new AncsBluetoothCaptureV2.Gate();
        AncsBluetoothCaptureV2.Samples owner = new AncsBluetoothCaptureV2.Samples();
        assertEquals("scheduled", gate.acquire(CONNECTION, owner, 1000));
        for (int i = 0; i < 1000; i++) assertEquals("busy", gate.acquire(CONNECTION, owner, 1001 + i));
        gate.done(CONNECTION);
        assertEquals("cooldown", gate.acquire(CONNECTION, owner, 15999));
        assertEquals("scheduled", gate.acquire(CONNECTION, owner, 16000));
    }

    @Test public void silentAndDescriptorNeverConsumeConnectionBudget() {
        AncsBluetoothCaptureV2.Gate gate = new AncsBluetoothCaptureV2.Gate();
        AncsBluetoothCaptureV2.Samples owner = new AncsBluetoothCaptureV2.Samples();
        // Field 3.8.8: a silent registration check and a descriptor error 8,987 ms apart.
        // Assume the first read has still not completed when both other events arrive.
        assertEquals("scheduled", gate.acquire(SILENT, owner, 272983));
        assertEquals("scheduled", gate.acquire(DESCRIPTOR, owner, 281970));
        assertEquals("scheduled", gate.acquire(CONNECTION, owner, 281971));
        gate.done(DESCRIPTOR);
        gate.done(SILENT);
        assertEquals("busy", gate.acquire(CONNECTION, owner, 281972));
        gate.done(CONNECTION);
        assertEquals("cooldown", gate.acquire(CONNECTION, owner, 296970));
        assertEquals("scheduled", gate.acquire(CONNECTION, owner, 296971));
    }

    @Test public void repeatedReassertionsDoNotRenewOwnerSamples() {
        AncsBluetoothCaptureV2.Gate gate = new AncsBluetoothCaptureV2.Gate();
        AncsBluetoothCaptureV2.Samples owner = new AncsBluetoothCaptureV2.Samples();
        AncsBluetoothCaptureV2.Samples next = new AncsBluetoothCaptureV2.Samples();
        assertEquals("scheduled", gate.acquire(SILENT, owner, 3000));
        assertEquals("scheduled", gate.acquire(DESCRIPTOR, owner, 4000));
        assertEquals("busy", gate.acquire(DESCRIPTOR, next, 4100));
        gate.done(SILENT);
        gate.done(DESCRIPTOR);
        assertEquals("cooldown", gate.acquire(SILENT, next, 62999));
        assertEquals("already_sampled", gate.acquire(SILENT, owner, 63000));
        assertEquals("scheduled", gate.acquire(SILENT, next, 63000));
        assertEquals("cooldown", gate.acquire(DESCRIPTOR, next, 63999));
        assertEquals("already_sampled", gate.acquire(DESCRIPTOR, owner, 64000));
        assertEquals("scheduled", gate.acquire(DESCRIPTOR, next, 64000));
        assertEquals("scheduled", gate.acquire(CONNECTION, next, 64000));
    }

    @Test public void descriptorStatusIsNotConnectionEvidence() {
        String result = AncsBluetoothCaptureV2.collect((command, sink, timeout) -> {
            assertFalse(command.contains(PEER));
            assertFalse(command.contains(" su "));
            if (command.contains("logcat")) {
                assertTrue(timeout <= 1500);
                reply(command, sink, LOG.replace("status=133", "status=14") + PRIVATE, true);
            } else {
                assertTrue(timeout <= 3000);
                assertTrue(command.contains("dumpsys -t 2 bluetooth_manager"));
                reply(command, sink, PRIVATE + "\n" + AncsHciSummaryV2Test.CANCEL, true);
            }
        }, () -> true, DESCRIPTOR, PEER, 14, 678, RECEIVED - 30017, RECEIVED);
        assertTrue(result, result.contains("client_if=not_applicable"));
        assertTrue(result, result.contains("peer_callbacks=1, peer_last_status=14, peer_last_age_ms=5"));
        assertTrue(result, result.contains("native=unassigned"));
        assertTrue(result, result.contains("hci=context, hci_last_step=DONE"));
        assertFalse(result.contains("hci=cancel_sequence"));
        assertFalse(result.contains("native=client_near"));
        assertFalse(result.contains(PEER));
        assertFalse(result.contains(PRIVATE));
        assertTrue(result.length() < 1024);
    }

    @Test public void silentCheckExcludesFutureCompletionAndUnrelatedClients() {
        String result = AncsBluetoothCaptureV2.collect((command, sink, timeout) -> {
            String early = LOG.replace("1797095344", "1797095316");
            reply(command, sink, command.contains("logcat")
                    ? LOG + early.replace("678", "123") + early.replace(PEER, "02:00:00:00:00:02")
                            + early.replace("1797095316", "1797095313")
                    : AncsHciSummaryV2Test.CANCEL, true);
        }, () -> true, SILENT, PEER, -1, 678, RECEIVED - 30017, RECEIVED - 27017);
        assertTrue(result, result.contains("peer_callbacks=0"));
        assertTrue(result, result.contains("hci=context, hci_last_step=ACCEPTED"));
        assertTrue(result, result.contains("hci_create_age_ms=3000"));
        assertFalse(result.contains("hci_complete="));
        assertFalse(result.contains("hci_cancel"));
        assertFalse(result.contains(PEER));
    }

    @Test public void flagsAndNamesAreCallbackSpecific() {
        assertEquals("SCAN_FAILED_APPLICATION_REGISTRATION_FAILED", AncsBluetoothErrorV2.scanName(2));
        assertEquals("unknown", AncsBluetoothErrorV2.scanName(133));
        assertTrue(AncsBluetoothErrorV2.describe(Event.CONNECTION, 8, 0).contains("GATT_CONN_TIMEOUT"));
        assertTrue(AncsBluetoothErrorV2.describe(Event.DESCRIPTOR, 8, 0).contains("ATT_INSUFFICIENT_AUTHORIZATION"));
        assertTrue(AncsBluetoothErrorV2.describe(Event.READ, 12, 0).contains("ENCRYPTION_KEY_SIZE"));
        String descriptor = AncsBluetoothErrorV2.describe(Event.DESCRIPTOR, 14, 0);
        assertTrue(descriptor.contains("status=14, status_hex=0xe, status_name=ATT_UNLIKELY_ERROR"));
        assertTrue(descriptor.contains("cause=unknown"));
        assertTrue(AncsBluetoothErrorV2.describe(Event.CONNECTION, 14, 0).contains("status_name=unknown"));
        assertTrue(AncsBluetoothErrorV2.describe(Event.SERVICES, 8, 0).contains("status_name=unknown"));
        assertTrue(AncsBluetoothErrorV2.describe(Event.MTU, 42, 23).contains("mtu=23"));
        String error = AncsBluetoothErrorV2.describe(Event.CONNECTION, 133, 0);
        assertTrue(error.contains("status_hex=0x85"));
        assertTrue(error.contains("new_state=0"));
        assertTrue(error.contains("cause=unknown"));
        assertFalse(error.contains("timeout"));
    }

    @Test public void onlyActiveExactOwnerEligible() {
        assertEquals("stale_wrapper", AncsBluetoothErrorV2.scope(false, true, false, false, false));
        assertEquals("stale_epoch", AncsBluetoothErrorV2.scope(true, false, false, false, false));
        assertEquals("closing", AncsBluetoothErrorV2.scope(true, true, true, false, false));
        assertEquals("inactive", AncsBluetoothErrorV2.scope(true, true, false, true, false));
        assertEquals("predates_last_call", AncsBluetoothErrorV2.scope(true, true, false, false, true));
        assertEquals("current_wrapper", AncsBluetoothErrorV2.scope(true, true, false, false, false));
    }

    @Test public void repeatedCallsDoNotResetFirstClockOrImplyCausation() {
        AncsConnectionAttemptV2 facts = new AncsConnectionAttemptV2();
        for (int i = 0; i < 3; i++) facts.started(new BleRouteToken(IphoneBleMode.ANDROID_CENTRAL,
                new BleRouteEpoch(1, 2), 3, 4 + i), 100 + 8000L * i, i != 0);
        String before = facts.snapshot(34500);
        String text = facts.failureTiming(30109);
        assertTrue(text.contains("first_call_to_rx_ms=30009"));
        assertTrue(text.contains("last_call_to_rx_ms=14009"));
        assertTrue(text.contains("connect_calls=3, reassert_calls=2"));
        assertTrue(text.contains("attribution=wrapper_only"));
        assertTrue(facts.failureTiming(16000).contains("last_call_to_rx_ms=-1"));
        assertEquals(before, facts.snapshot(34500));
    }

    @Test public void newOwnerOrReassertDuringReadFencesPostCallbackPackets() {
        // The fixed trace ends with a controller completion 2 ms before RECEIVED.
        // Move Android's failure 3 ms earlier. Its pre-receipt prefix is incomplete.
        for (int mode = 0; mode < 3; mode++) {
            final int change = mode;
            AncsBluetoothCaptureV2.Samples current = new AncsBluetoothCaptureV2.Samples();
            AtomicInteger reads = new AtomicInteger();
            String report = AncsBluetoothCaptureV2.collect((command, sink, timeout) -> {
                reads.incrementAndGet();
                if (command.contains("logcat")) reply(command, sink, LOG, true);
                else {
                    if (change == 1) new AncsBluetoothCaptureV2.Samples();
                    if (change == 2) current.beforeReassert();
                    reply(command, sink, AncsHciSummaryV2Test.CANCEL, true);
                }
            }, () -> true, CONNECTION, PEER, 133, 678, RECEIVED - 30017,
                    RECEIVED - 3, current.attempt());
            assertEquals(2, reads.get());
            assertTrue(report, report.contains("client_if=7"));
            assertFalse(report.contains(PEER));
            assertFalse(report.contains("ApiGm9"));
            if (change == 0) {
                assertTrue(report, report.contains("hci_after_callback_ms=1"));
                assertTrue(report, report.contains("hci=cancel_sequence"));
            } else {
                assertTrue(report, report.contains("hci_post=attempt_changed"));
                assertTrue(report, report.contains("hci=incomplete"));
                assertFalse(report.contains("hci_after_callback_ms"));
            }
        }
    }

    @Test public void invalidationDuringDumpDropsResultAndNoOtherStatusHasPostWindow() {
        AtomicInteger reads = new AtomicInteger();
        AncsBluetoothCaptureV2.Reader reader = (command, sink, timeout) -> {
            reads.incrementAndGet();
            reply(command, sink, command.contains("logcat") ? LOG : AncsHciSummaryV2Test.CANCEL, true);
        };
        long attempt = new AncsBluetoothCaptureV2.Samples().attempt();
        assertEquals("capture=invalidated", AncsBluetoothCaptureV2.collect(reader, () -> reads.get() < 2,
                CONNECTION, PEER, 133, 678, RECEIVED - 30017, RECEIVED - 3, attempt));
        assertEquals(2, reads.get());
        String result = AncsBluetoothCaptureV2.collect(reader, () -> true, CONNECTION, PEER,
                8, 678, RECEIVED - 30017, RECEIVED - 3, attempt);
        assertTrue(result, result.contains("hci=incomplete"));
        assertFalse(result.contains("hci_post"));
        assertFalse(result.contains("hci_after_callback"));
        assertEquals(4, reads.get());
    }
}
