/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

import org.junit.Test;
import static org.junit.Assert.*;

public class RoutineReceiptAggregationTest {
    private static final String RECEIPT = "service:BROADCAST_RECEIVED {\"receiver\":\"dezz.status.widget.launcher.MediaInfoBroadcastReceiver\",\"action\":\"plus.monjaro.MEDIA_INFO_UPDATE\"}";

    @Test public void resultIsDetachedFromReentrantFlushAndCountsExcludeFirst() {
        RoutineReceiptAggregation policy = new RoutineReceiptAggregation();
        assertFalse(policy.observe("INFO", "lifecycle", RECEIPT, 9000, 1000).omit);
        assertTrue(policy.observe("INFO", "lifecycle", RECEIPT, 9010, 1010).omit);
        assertTrue(policy.observe("INFO", "lifecycle", RECEIPT, 9020, 1020).omit);
        RoutineReceiptAggregation.Summary[] result = policy.flush(1030);
        assertNotNull(result[1]);
        assertNull(policy.flush(1040));
        assertTrue(result[1].message.contains("repeat_count=2"));
        assertTrue(result[1].message.contains("first_repeat_wall_ms=9010"));
        assertTrue(result[1].message.contains("last_repeat_elapsed_ms=1020"));
        assertTrue(result[1].message.contains("first_record_counted=false"));
        assertTrue(result[1].message.contains("payload_equality=unknown"));
    }

    @Test public void countOverflowIsExplicitAndNeverNegative() throws Exception {
        RoutineReceiptAggregation policy = new RoutineReceiptAggregation();
        policy.observe("INFO", "lifecycle", RECEIPT, 1000, 1000);
        java.lang.reflect.Field received = RoutineReceiptAggregation.class.getDeclaredField("received");
        received.setAccessible(true);
        received.setLong(policy, Long.MAX_VALUE);
        assertTrue(policy.observe("INFO", "lifecycle", RECEIPT, 1001, 1001).omit);
        assertTrue(policy.state().contains("receipt_observed=" + Long.MAX_VALUE));
        assertTrue(policy.state().contains("receipt_counts_saturated=true"));
        assertTrue(policy.flush(1002)[1].message.contains("repeat_count=1"));
    }

    @Test public void emptyWindowsUnknownEventsAndExactDeadlineDoNotInventRepeats() {
        RoutineReceiptAggregation policy = new RoutineReceiptAggregation();
        assertNull(policy.flush(0));
        assertFalse(policy.observe("INFO", "lifecycle", RECEIPT, 0, 0).omit);
        assertFalse(policy.observe("INFO", "lifecycle", RECEIPT + " extra=state", 1, 1).omit);
        assertFalse(policy.observe("INFO", "lifecycle", RECEIPT, 30_000, 30_000).omit);
        assertNull(policy.flush(30_001));
        assertTrue(policy.state().contains("receipt_observed=2"));
        assertTrue(policy.state().contains("receipt_aggregated=0"));
    }
}
