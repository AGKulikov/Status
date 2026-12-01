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
}
