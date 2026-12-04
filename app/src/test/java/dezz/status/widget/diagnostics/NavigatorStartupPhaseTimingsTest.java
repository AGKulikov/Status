/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;
import org.junit.Test;
import static org.junit.Assert.*;

public class NavigatorStartupPhaseTimingsTest {
    private static String wire(String spans) {
        return "1.000 71 71 I NatroNavStartup: v=1;mod=3.6.7;role=main;pid=71;elapsed=11000;uptime=10900;start=1000;seq=3;phase=main_stack;component=example.Provider;sample=1;count=0;truncated=0;dropped=39;provider_dropped=39;spans="+spans+";frames=none";
    }
    @Test public void returnedInclusiveDurationIsSeparateFromRunningAndUnknown() {
        NavigatorStartupEvent e=NavigatorStartupEvent.parse(wire("2:100:2500|3:500:1500|1:9000:0"));
        assertNotNull(e);assertTrue(e.summary.contains("application_create_duration_ms=2400"));
        assertTrue(e.summary.contains("native_runtime_init_state=failed"));
        assertTrue(e.summary.contains("native_runtime_init_duration_ms=1000"));
        assertTrue(e.summary.contains("map_create_state=running"));
        assertTrue(e.summary.contains("map_create_duration_ms=unknown"));
        assertTrue(e.summary.contains("timing_scope=first_main_call_inclusive"));
        assertTrue(NavigatorStartupEvent.parse(wire("0:0:0|0:0:0|0:0:0")).summary.contains("application_create_start_ms=unknown"));
    }
    @Test public void malformedOrFutureSpansAreRejectedWithoutRelaxingOtherValidation() {
        for(String spans:new String[]{"0:1:0|0:0:0|0:0:0","1:0:1|0:0:0|0:0:0",
                "2:100:99|0:0:0|0:0:0","2:0:10001|0:0:0|0:0:0","1:10001:0|0:0:0|0:0:0",
                "4:0:0|0:0:0|0:0:0","2:0:20000|0:0:0|0:0:0","2:-1:0|0:0:0|0:0:0",
                "0:0:0|0:0:0","0:0:0|0:0:0|0:0:0|0:0:0","secret@example.test"})
            assertNull(spans,NavigatorStartupEvent.parse(wire(spans)));
        String valid=wire("2:0:10000|0:0:0|0:0:0");
        assertNotNull(NavigatorStartupEvent.parse(valid));
        assertNull(NavigatorStartupEvent.parse(valid.replace("uptime=10900","uptime=11001")));
        assertNull(NavigatorStartupEvent.parse(valid.replace("pid=71","pid=72")));
        assertNull(NavigatorStartupEvent.parse(valid+";token=private"));
    }
    @Test public void newFieldsAreMandatoryOnlyFor367AndLegacyWireShapesStayStrict() {
        String current=wire("0:0:0|0:0:0|0:0:0");
        String old=current.replace(";spans=0:0:0|0:0:0|0:0:0","");
        assertNull(NavigatorStartupEvent.parse(old));
        assertNotNull(NavigatorStartupEvent.parse(old.replace("mod=3.6.7","mod=3.6.6")));
        for(String version:new String[]{"3.6.3","3.6.4","3.6.5"}) {
            assertNotNull(NavigatorStartupEvent.parse(old.replace("mod=3.6.7","mod="+version).replace(";provider_dropped=39","")));
            assertNull(NavigatorStartupEvent.parse(old.replace("mod=3.6.7","mod="+version)));
        }
        for(String version:new String[]{"3.6.3","3.6.4","3.6.5","3.6.6","3.6.8"})
            assertNull(NavigatorStartupEvent.parse(current.replace("mod=3.6.7","mod="+version)));
        assertNull(NavigatorStartupEvent.parse(current.replace(";provider_dropped=39","")));
    }
}
