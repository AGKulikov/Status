/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

import static org.junit.Assert.*;
import org.junit.Test;

public final class AncsDiagnosticRateLimitV2Test {
    @Test public void reasonChangesAreImmediateAndRepeatsHaveExplicitCounts() {
        AncsDiagnosticRateLimitV2 rate = new AncsDiagnosticRateLimitV2();
        assertEquals(0L, rate.acquire("presence:budget", 1_000L, 5_000L));
        assertEquals(-1L, rate.acquire("presence:budget", 1_001L, 5_000L));
        assertEquals(-1L, rate.acquire("presence:budget", 1_002L, 5_000L));
        assertEquals(0L, rate.acquire("presence:frozen", 1_002L, 5_000L));
        assertEquals(2L, rate.acquire("presence:budget", 6_000L, 5_000L));
    }

    @Test public void boundedKeysRetainDroppedSuppressionAccounting() {
        AncsDiagnosticRateLimitV2 rate = new AncsDiagnosticRateLimitV2();
        for (int i = 0; i < 65; i++) {
            rate.acquire("test" + i, 1_000L, 5_000L);
            rate.acquire("test" + i, 1_001L, 5_000L);
        }
        assertEquals(64, rate.keyCount());
        assertEquals(1L, rate.evictedSuppressed());
    }

    @Test public void rollbackDoesNotSuppressUntilPreviousClockCatchesUp() {
        AncsDiagnosticRateLimitV2 rate = new AncsDiagnosticRateLimitV2();
        assertEquals(0L, rate.acquire("presence", 8_000L, 5_000L));
        assertEquals(0L, rate.acquire("presence", 5L, 5_000L));
    }
}
