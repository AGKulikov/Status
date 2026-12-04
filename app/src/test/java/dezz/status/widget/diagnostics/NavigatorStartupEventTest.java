/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;
import org.junit.Test;
import static org.junit.Assert.*;
public class NavigatorStartupEventTest {
    private static final String RECORD="100.000 71 71 I NatroNavStartup: v=1;mod=3.6.3;role=passport;pid=71;elapsed=10000;uptime=9900;start=2000;seq=3;phase=main_stack;component=com.yandex.PassportProvider;sample=3;count=2;truncated=1;dropped=0;frames=com.yandex.PassportProvider.onCreate:10|android.os.BinderProxy.transactNative:-2";
    @Test public void keepsActualProviderFramesAndOriginalClockWithoutClaimingAuthentication() {
        NavigatorStartupEvent event=NavigatorStartupEvent.parse(RECORD);assertNotNull(event);
        assertEquals(10000,event.elapsed);assertEquals(2000,event.start);
        assertTrue(event.summary.contains("since_factory_ms=8000"));
        assertTrue(event.summary.contains("transport=logcat_not_authenticated"));
        assertTrue(event.summary.contains("PassportProvider.onCreate:10"));
    }
    @Test public void malformedSpoofedOversizedAndSensitiveRecordsAreRejected() {
        assertNull(NavigatorStartupEvent.parse(RECORD.replace("pid=71","pid=72")));
        assertNull(NavigatorStartupEvent.parse(RECORD.replace("count=2","count=33")));
        assertNull(NavigatorStartupEvent.parse(RECORD.replace("count=2","count=1")));
        assertNull(NavigatorStartupEvent.parse(RECORD.replace("phase=main_stack","phase=token")));
        assertNull(NavigatorStartupEvent.parse(RECORD.replace("elapsed=10000","elapsed=1")));
        assertNull(NavigatorStartupEvent.parse(RECORD+";password=secret"));
        assertNull(NavigatorStartupEvent.parse(RECORD.replace("PassportProvider.onCreate:10","user@example.org")));
        assertNull(NavigatorStartupEvent.parse(RECORD.replace("mod=3.6.3","mod=3.5.8")));
    }
    @Test public void constructorDoesNotMeanProviderOnCreateCompleted() {
        String line=RECORD.replace("phase=main_stack","phase=provider_constructed").replace("count=2","count=0");
        line=line.substring(0,line.indexOf(";frames="))+";frames=none";
        assertNotNull(NavigatorStartupEvent.parse(line));
        assertFalse(NavigatorStartupEvent.parse(line).summary.contains("oncreate_complete"));
    }
    @Test public void rejectsHaveFixedReasonsWithoutWeakeningFormatClockOrFrameChecks() {
        assertReason(NavigatorStartupRejections.Reason.MISSING,null);
        assertReason(NavigatorStartupRejections.Reason.OVERSIZE,new String(new char[2201]));
        assertReason(NavigatorStartupRejections.Reason.FORMAT,RECORD+";password=secret");
        assertReason(NavigatorStartupRejections.Reason.PID,RECORD.replace("pid=71","pid=72"));
        assertReason(NavigatorStartupRejections.Reason.BEFORE_START,RECORD.replace("elapsed=10000","elapsed=1"));
        assertReason(NavigatorStartupRejections.Reason.CLOCK_ORDER,RECORD.replace("uptime=9900","uptime=10001"));
        assertReason(NavigatorStartupRejections.Reason.FRAME_LIMIT,RECORD.replace("count=2","count=33"));
        assertReason(NavigatorStartupRejections.Reason.FRAME_SHAPE,RECORD.replace("count=2","count=1"));
        assertReason(NavigatorStartupRejections.Reason.FRAME_SHAPE,RECORD.replace("phase=main_stack","phase=provider_enter"));
        for(String version:new String[]{"3.6.3","3.6.4","3.6.5"})
            assertNotNull(NavigatorStartupEvent.parse(RECORD.replace("mod=3.6.3","mod="+version)));
        assertReason(NavigatorStartupRejections.Reason.FORMAT,RECORD.replace("mod=3.6.3","mod=3.6.7"));
    }
    @Test public void newCounterIsVersionedBoundedAndExplicitlySeparateFromStackOwnership() {
        String current=RECORD.replace("mod=3.6.3","mod=3.6.6")
                .replace("dropped=0;frames=","dropped=47;provider_dropped=44;frames=");
        NavigatorStartupEvent event=NavigatorStartupEvent.parse(current);assertNotNull(event);
        assertTrue(event.summary.contains("producer_dropped=47, producer_provider_dropped=44"));
        assertTrue(event.summary.contains("component_scope=last_named_marker, component_ownership=unproven"));
        assertTrue(NavigatorStartupEvent.parse(RECORD).summary.contains("producer_provider_dropped=unknown"));
        assertNotNull(NavigatorStartupEvent.parse(current.replace("dropped=47;provider_dropped=44",
                "dropped=999999;provider_dropped=999999")));
        for(String invalid:new String[]{
                current.replace(";provider_dropped=44",""),
                current.replace("provider_dropped=44","provider_dropped=48"),
                current.replace("provider_dropped=44","provider_dropped=-1"),
                current.replace("provider_dropped=44","provider_dropped=1000000"),
                current.replace("mod=3.6.6","mod=3.6.5"),
                current+";private=secret"})
            assertReason(NavigatorStartupRejections.Reason.FORMAT,invalid);
        assertReason(NavigatorStartupRejections.Reason.CLOCK_ORDER,current.replace("uptime=9900","uptime=10001"));
        assertReason(NavigatorStartupRejections.Reason.FRAME_SHAPE,current.replace("count=2","count=1"));
    }
    @Test public void freshnessReasonsKeepExactPastAndFutureBoundaries() {
        NavigatorStartupEvent event=NavigatorStartupEvent.parse(RECORD);
        assertNull(event.ageRejection(9000));
        assertEquals(NavigatorStartupRejections.Reason.FUTURE,event.ageRejection(8999));
        assertNull(event.ageRejection(130000));
        assertEquals(NavigatorStartupRejections.Reason.STALE,event.ageRejection(130001));
    }
    @Test public void explicitWireFormatDecouplesReleaseMetadataFromFieldSchema() {
        String modern=RECORD.replace("mod=3.6.3;", "mod=3.6.9;format=2;")
                .replace("dropped=0;frames=", "dropped=0;provider_dropped=0;spans=0:0:0|0:0:0|0:0:0;frames=");
        for(String version:new String[]{"3.6.9","3.7.0","4.0.0","999.999.999"}) {
            NavigatorStartupEvent event=NavigatorStartupEvent.parse(modern.replace("3.6.9",version));
            assertNotNull(version,event);
            assertTrue(event.summary.contains("module="+version));
            assertTrue(event.summary.contains("wire_format=2"));
        }
        for(String invalid:new String[]{modern.replace("format=2", "format=3"),
                modern.replace(";format=2", ""), modern.replace(";provider_dropped=0", ""),
                modern.replace(";spans=0:0:0|0:0:0|0:0:0", ""),
                modern.replace("3.6.9","1000.0.0"), modern.replace("3.6.9","3.6.9-secret"),
                modern.replace("3.6.9","account@example.org")})
            assertReason(NavigatorStartupRejections.Reason.FORMAT,invalid);
        assertReason(NavigatorStartupRejections.Reason.PID, modern.replace("pid=71","pid=72"));
        assertReason(NavigatorStartupRejections.Reason.CLOCK_ORDER, modern.replace("uptime=9900","uptime=10001"));
    }
    private static void assertReason(NavigatorStartupRejections.Reason reason,String line) {
        NavigatorStartupEvent.Decoded decoded=NavigatorStartupEvent.decode(line);
        assertNull(decoded.event);assertEquals(reason,decoded.rejection);
    }
}
