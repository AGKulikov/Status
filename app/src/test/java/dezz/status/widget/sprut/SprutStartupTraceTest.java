/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import org.junit.Test;
import static org.junit.Assert.*;

public class SprutStartupTraceTest {
    @Test public void firstOnlineKeepsActualStartAcrossRetriesAndLateJournalEnable() {
        SprutStartupTrace trace = new SprutStartupTrace();
        trace.configured(4, 1000);
        trace.attempt(4, 8, 1200); // diagnostics may still be disabled at this point
        trace.attempt(4, 9, 4000);
        trace.attempt(4, 10, 6000);
        String online = trace.online(4, 10, 9000);
        assertTrue(online.contains("since_configuration_ms=8000"));
        assertTrue(online.contains("since_first_connect_ms=7800"));
        assertTrue(online.contains("configuration_attempts=3"));
        assertTrue(online.contains("first_online_for_configuration=true"));
        assertTrue(online.contains("timing_origin=configuration"));
        assertTrue(online.contains("configured_elapsed_ms=1000"));
        assertFalse(online.contains("timing_origin=process"));
        assertTrue(trace.online(4, 10, 9500).contains("first_online_for_configuration=false"));
    }
    @Test public void oldGenerationAndConnectionCannotClaimFirstOnline() {
        SprutStartupTrace trace = new SprutStartupTrace();
        trace.configured(4, 1000); trace.attempt(4, 10, 1200);
        assertTrue(trace.online(3, 10, 2000).contains("stale_owner"));
        assertTrue(trace.online(4, 9, 2000).contains("stale_owner"));
        assertTrue(trace.attempt(3, 9, 2000).contains("stale_generation"));
        assertTrue(trace.online(4, 10, 2200).contains("first_online_for_configuration=true"));
    }
    @Test public void reconfigurationStartsIndependentTimingAndAttempts() {
        SprutStartupTrace trace = new SprutStartupTrace();
        trace.configured(4, 1000); trace.attempt(4, 10, 1200); trace.online(4, 10, 2000);
        trace.configured(5, 3000); trace.attempt(5, 11, 3400);
        String result = trace.online(5, 11, 4000);
        assertTrue(result.contains("since_configuration_ms=1000"));
        assertTrue(result.contains("configuration_attempts=1"));
        assertTrue(result.contains("first_online_for_configuration=true"));
    }
    @Test public void backwardsClockIsUnknownInsteadOfZeroLatency() {
        SprutStartupTrace trace = new SprutStartupTrace();
        trace.configured(4, 1000); trace.attempt(4, 10, 1200);
        assertTrue(trace.online(4, 10, 900).contains("since_configuration_ms=-1"));
        assertTrue(trace.online(4, 10, 900).contains("since_first_connect_ms=-1"));
    }
}
