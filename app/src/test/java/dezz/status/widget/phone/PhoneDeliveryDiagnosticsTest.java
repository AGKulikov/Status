/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import static org.junit.Assert.*;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public final class PhoneDeliveryDiagnosticsTest {
    private static void emit(PhoneDeliveryDiagnostics diagnostics,
                             PhoneDeliveryDiagnostics.Event event, String key, long now) {
        diagnostics.record(event, key, 100L, 1_000L, now, 3, 2,
                true, true, false, false, true);
    }

    @Test public void separatesQueueDelayFromSourceAgeAndDoesNotClaimPixels() {
        List<String> lines = new ArrayList<>();
        PhoneDeliveryDiagnostics diagnostics = new PhoneDeliveryDiagnostics(lines::add);
        emit(diagnostics, PhoneDeliveryDiagnostics.Event.SNAPSHOT_HANDLED, "42+1600000000000", 7_250L);
        assertEquals(1, lines.size());
        String line = lines.get(0);
        assertTrue(line.contains("delivery_id=42+1600000000000"));
        assertTrue(line.contains("source_age_ms=7150"));
        assertTrue(line.contains("stage_wait_ms=6250"));
        assertTrue(line.contains("pixels_verified=false"));
        assertTrue(line.contains("popup_submitted=true"));
    }

    @Test public void floodIsBoundedWithoutMaskingDifferentFailureReason() {
        List<String> lines = new ArrayList<>();
        PhoneDeliveryDiagnostics diagnostics = new PhoneDeliveryDiagnostics(lines::add);
        for (int i = 0; i < 10_000; i++) {
            emit(diagnostics, PhoneDeliveryDiagnostics.Event.QUEUED, "42+99", 1_001L);
        }
        assertEquals(4, lines.size());
        emit(diagnostics, PhoneDeliveryDiagnostics.Event.QUEUE_OVERFLOW, "43+99", 1_002L);
        assertEquals(5, lines.size());
        assertTrue(lines.get(4).contains("event=QUEUE_OVERFLOW"));
        assertTrue(lines.get(4).contains("suppressed_total=9996"));
        emit(diagnostics, PhoneDeliveryDiagnostics.Event.QUEUED, "44+99", 6_001L);
        assertEquals(6, lines.size());
        assertTrue(lines.get(5).contains("suppressed_event=9996"));
        assertTrue(diagnostics.state().contains("delivery_suppressed=9996"));
    }

    @Test public void sinkFailureNeverEscapesAndIsCounted() {
        PhoneDeliveryDiagnostics diagnostics = new PhoneDeliveryDiagnostics(line -> {
            throw new IllegalStateException("private error never exported");
        });
        emit(diagnostics, PhoneDeliveryDiagnostics.Event.SUBMITTED, "42+99", 1_001L);
        assertTrue(diagnostics.state().contains("delivery_sink_failures=1"));
        assertFalse(diagnostics.state().contains("private"));
    }

    @Test public void rawKeysAndClockMismatchCannotBecomePersonalContentOrNegativeDelay() {
        List<String> lines = new ArrayList<>();
        PhoneDeliveryDiagnostics diagnostics = new PhoneDeliveryDiagnostics(lines::add);
        emit(diagnostics, PhoneDeliveryDiagnostics.Event.STALE_DROPPED,
                "message+from+someone", 50L);
        assertTrue(lines.get(0).contains("delivery_id=invalid"));
        assertFalse(lines.get(0).contains("someone"));
        assertTrue(lines.get(0).contains("source_age_ms=-1"));
        assertTrue(lines.get(0).contains("stage_wait_ms=-1"));
        assertEquals("invalid", PhoneDeliveryDiagnostics.safeKey("42+12\nname"));
        assertEquals("none", PhoneDeliveryDiagnostics.safeKey(null));
        assertEquals(-1L, PhoneDeliveryDiagnostics.elapsed(10L, -1L));
    }
}
