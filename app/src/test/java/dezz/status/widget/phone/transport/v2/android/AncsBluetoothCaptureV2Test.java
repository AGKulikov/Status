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
        return AncsBluetoothCaptureV2.collect(reader, () -> true, PEER, 133, 678, RECEIVED - 30017, RECEIVED);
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
                () -> false, PEER, 133, 678, RECEIVED - 30017, RECEIVED));
        assertEquals(0, count.get());
        assertEquals("capture=invalidated", AncsBluetoothCaptureV2.collect(reader,
                () -> count.get() == 0, PEER, 133, 678, RECEIVED - 30017, RECEIVED));
        assertEquals(1, count.get());
    }

    @Test public void noQueueOrConcurrentReaderDuringBurst() {
        AncsBluetoothCaptureV2.Gate gate = new AncsBluetoothCaptureV2.Gate();
        assertEquals("scheduled", gate.acquire(1000));
        for (int i = 0; i < 1000; i++) assertEquals("busy", gate.acquire(1001 + i));
        gate.done();
        assertEquals("cooldown", gate.acquire(15999));
        assertEquals("scheduled", gate.acquire(16000));
    }

    @Test public void flagsAndNamesAreCallbackSpecific() {
        assertEquals("SCAN_FAILED_APPLICATION_REGISTRATION_FAILED", AncsBluetoothErrorV2.scanName(2));
        assertEquals("unknown", AncsBluetoothErrorV2.scanName(133));
        assertTrue(AncsBluetoothErrorV2.describe(Event.CONNECTION, 8, 0).contains("GATT_CONN_TIMEOUT"));
        assertTrue(AncsBluetoothErrorV2.describe(Event.DESCRIPTOR, 8, 0).contains("ATT_INSUFFICIENT_AUTHORIZATION"));
        assertTrue(AncsBluetoothErrorV2.describe(Event.READ, 12, 0).contains("ENCRYPTION_KEY_SIZE"));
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
}
