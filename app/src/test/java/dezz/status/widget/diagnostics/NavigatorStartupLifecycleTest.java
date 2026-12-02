/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

import android.app.Application;
import android.content.Context;
import java.lang.reflect.Field;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class)
public class NavigatorStartupLifecycleTest {
    @Test public void readBeforeDisableCannotPoisonReplayDedupAfterReenable() throws Exception {
        Context context=RuntimeEnvironment.getApplication();
        DiagnosticJournal.initializeEarly(context);DiagnosticJournal.initialize(context,true);
        MainThreadWatchdog.setEnabled(false);DiagnosticJournal.clear();
        Field generation=SystemProcessDiagnostics.class.getDeclaredField("generation");generation.setAccessible(true);
        NavigatorStartupEvent event=NavigatorStartupEvent.parse("1.000 71 71 I NatroNavStartup: v=1;mod=3.6.4;role=main;pid=71;elapsed=10000;uptime=9900;start=2000;seq=3;phase=main_stack;component=example.Provider;sample=1;count=1;truncated=0;dropped=0;frames=example.Provider.onCreate:9");
        assertNotNull(event);long stale=generation.getLong(null);
        try {
            DiagnosticJournal.setEnabled(context,false);
            DiagnosticJournal.setEnabled(context,true);MainThreadWatchdog.setEnabled(false);
            // Model a reader which parsed a valid line immediately before disable's epoch change.
            NavigatorStartupCaptureBudget budget=new NavigatorStartupCaptureBudget(7000);
            assertFalse(SystemProcessDiagnostics.captureStartup(event,stale,7000,21000,21000,budget));
            long current=generation.getLong(null);
            assertTrue(SystemProcessDiagnostics.captureStartup(event,current,7000,21000,21000,budget));
            assertFalse(SystemProcessDiagnostics.captureStartup(event,current,7000,21000,21000,budget));
            assertTrue(DiagnosticJournal.awaitPendingWrites());
            int count=0;
            for(DiagnosticJournal.Entry row:DiagnosticJournal.read())
                if(row.component.equals("navigator-startup")&&row.message.contains("example.Provider.onCreate:9"))count++;
            assertEquals(1,count);
        } finally {DiagnosticJournal.setEnabled(context,false);}
    }
}
