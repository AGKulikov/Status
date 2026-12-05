/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

import org.junit.Test;
import static org.junit.Assert.*;

public class NavigatorStartupCpuProbeTest {
    private static String record() {
        return "1.000 71 71 I NatroNavStartup: v=1;mod=3.7.0;format=3;role=main;pid=71;"
                + "elapsed=10000;uptime=9900;start=1000;seq=10;phase=main_stack;component=example.MapActivity;"
                + "sample=3;count=1;truncated=0;dropped=2;provider_dropped=2;"
                + "spans=2:100:4900|2:1000:2500|1:5000:0;cpu=1000|400|-1;"
                + "probe=8000:900:100:1;frames=android.content.res.AssetManager.nativeOpenXmlAsset:-2";
    }
    @Test public void cpuAndProbeExplainMeasuredWaitWithoutClaimingItsCause() {
        NavigatorStartupEvent event=NavigatorStartupEvent.parse(record());assertNotNull(event);
        assertTrue(event.summary.contains("wire_format=3"));
        assertTrue(event.summary.contains("sample_slots_consumed=3"));
        assertTrue(event.summary.contains("application_create_duration_ms=4800"));
        assertTrue(event.summary.contains("application_create_cpu_ms=1000"));
        assertTrue(event.summary.contains("application_create_wall_minus_cpu_ms=3800"));
        assertTrue(event.summary.contains("native_runtime_init_cpu_ms=400"));
        assertTrue(event.summary.contains("map_create_cpu_ms=unknown"));
        assertTrue(event.summary.contains("wall_minus_cpu_cause=unresolved"));
        assertTrue(event.summary.contains("sampler_lateness_ms=900, stack_probe_duration_ms=100"));
        assertTrue(event.summary.contains("main_thread_state=RUNNABLE, thread_state_scope=before_stack_probe"));
        assertTrue(event.summary.contains("AssetManager.nativeOpenXmlAsset:-2"));
    }
    @Test public void strictVersionedShapesDoNotAllowPrivateOrImpossibleMeasurements() {
        for(String invalid:new String[]{
                record().replace(";cpu=1000|400|-1",""),record().replace(";probe=8000:900:100:1",""),
                record().replace("format=3","format=4"),record().replace("format=3","format=2"),
                record().replace("cpu=1000|400|-1","cpu=1000|400|0"),
                record().replace("cpu=1000|400|-1","cpu=4803|400|-1"),
                record().replace("cpu=1000|400|-1","cpu=-2|400|-1"),
                record().replace("cpu=1000|400|-1","cpu=1000|400|-1|0"),
                record().replace("cpu=1000|400|-1","cpu=secret@example.org"),
                record().replace("probe=8000:900:100:1","probe=8000:900:101:1"),
                record().replace("probe=8000:900:100:1","probe=7500:1400:100:1"),
                record().replace("probe=8000:900:100:1","probe=8000:-1:1001:1"),
                record().replace("probe=8000:900:100:1","probe=8000:900:100:6"),
                record().replace("probe=8000:900:100:1","probe=none"),
                record().replace("sample=3","sample=2"),
                record().replace("pid=71","pid=72"),record()+";password=secret"})
            assertNull(invalid,NavigatorStartupEvent.parse(invalid));
    }
    @Test public void oldShapesStayExactAndUnmeasuredCpuIsNotZero() {
        String old=record().replace("format=3","format=2")
                .replace(";cpu=1000|400|-1;probe=8000:900:100:1","");
        assertNotNull(NavigatorStartupEvent.parse(old));
        assertFalse(NavigatorStartupEvent.parse(old).summary.contains("cpu_ms"));
        String unknown=record().replace("cpu=1000|400|-1","cpu=-1|-1|-1");
        assertTrue(NavigatorStartupEvent.parse(unknown).summary.contains("application_create_cpu_ms=unknown"));
        assertTrue(NavigatorStartupEvent.parse(record().replace("cpu=1000|400|-1","cpu=0|0|-1"))
                .summary.contains("application_create_cpu_ms=0"));
        assertNotNull(NavigatorStartupEvent.parse(record().replace("cpu=1000|400|-1","cpu=4802|1502|-1")));
    }
    @Test public void markersHaveNoProbeAndDelayedSampleIsExplicitlyCoalesced() {
        String marker=record().replace("phase=main_stack","phase=bridge_connected")
                .replace("count=1","count=0").replace("probe=8000:900:100:1","probe=none")
                .replace("frames=android.content.res.AssetManager.nativeOpenXmlAsset:-2","frames=none");
        assertNotNull(NavigatorStartupEvent.parse(marker));
        assertNull(NavigatorStartupEvent.parse(marker.replace("probe=none","probe=8000:900:100:1")));
        String late=record().replace("probe=8000:900:100:1","probe=2000:6000:1000:-1");
        NavigatorStartupEvent event=NavigatorStartupEvent.parse(late);assertNotNull(event);
        assertTrue(event.summary.contains("sampler_due_ms=2000, sampler_lateness_ms=6000"));
        assertTrue(event.summary.contains("main_thread_state=unknown"));
    }
}
