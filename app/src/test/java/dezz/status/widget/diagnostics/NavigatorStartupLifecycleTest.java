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
    @Test public void rejectedRecordsAreAttributedWithoutRawContentBudgetUseOrStaleReaderWrites() throws Exception {
        Context context=RuntimeEnvironment.getApplication();
        DiagnosticJournal.initializeEarly(context);DiagnosticJournal.initialize(context,true);
        MainThreadWatchdog.setEnabled(false);DiagnosticJournal.clear();
        Field generation=SystemProcessDiagnostics.class.getDeclaredField("generation");generation.setAccessible(true);
        String valid="1.000 71 71 I NatroNavStartup: v=1;mod=3.6.7;role=main;pid=71;elapsed=10000;uptime=9900;start=2000;seq=3;phase=main_stack;component=example.Provider;sample=1;count=1;truncated=0;dropped=0;provider_dropped=0;spans=2:100:5000|2:500:1500|1:7000:0;frames=example.Provider.onCreate:9";
        String clockInvalid=valid.replace("uptime=9900","uptime=10001");
        long stale=generation.getLong(null);
        try {
            DiagnosticJournal.setEnabled(context,false);
            DiagnosticJournal.setEnabled(context,true);MainThreadWatchdog.setEnabled(false);
            NavigatorStartupCaptureBudget budget=new NavigatorStartupCaptureBudget(7000);
            String before=SystemProcessDiagnostics.state();
            assertFalse(SystemProcessDiagnostics.captureStartupLine(clockInvalid,stale,7000,21000,21000,budget));
            // Ignore unrelated state ages: the fixed rejection snapshot must remain unchanged.
            assertEquals(before.substring(before.indexOf("nav_startup_reject_reasons=")),
                    SystemProcessDiagnostics.state().substring(SystemProcessDiagnostics.state().indexOf("nav_startup_reject_reasons=")));
            long current=generation.getLong(null);
            for(int i=0;i<600;i++)
                assertFalse(SystemProcessDiagnostics.captureStartupLine(clockInvalid,current,7000,21000,21000,budget));
            assertFalse(SystemProcessDiagnostics.captureStartupLine("bad NatroNavStartup password=secret@example.org",current,7000,21000,21000,budget));
            assertFalse(SystemProcessDiagnostics.captureStartupLine(valid,current,7000,8999,21000,budget));
            assertFalse(SystemProcessDiagnostics.captureStartupLine(valid,current,7000,130001,21000,budget));
            // Rejected identity was not accepted into dedup and did not spend the replay budget.
            assertTrue(SystemProcessDiagnostics.captureStartupLine(valid,current,7000,21000,21000,budget));
            assertFalse(SystemProcessDiagnostics.captureStartupLine(valid,current,7000,21000,21000,budget));
            assertTrue(DiagnosticJournal.awaitPendingWrites());
            int clockRows=0,acceptedRows=0;
            for(DiagnosticJournal.Entry row:DiagnosticJournal.read()) {
                assertFalse(row.message.contains("secret@example.org"));
                assertFalse(row.message.contains("uptime=10001"));
                if(row.component.equals("navigator-startup")) {
                    if(row.message.contains("phase=record_rejected, reason=clock_order"))clockRows++;
                    if(row.message.contains("example.Provider.onCreate:9")) {
                        acceptedRows++;
                        assertTrue(row.message,row.message.contains("producer_provider_dropped=0"));
                        assertTrue(row.message,row.message.contains("component_scope=last_named_marker"));
                        assertTrue(row.message,row.message.contains("component_ownership=unproven"));
                    }
                }
            }
            assertEquals(1,clockRows);assertEquals(1,acceptedRows);
            java.io.File exported=DiagnosticJournal.copyForExport(context);
            assertNotNull(exported);
            String exportedText=new String(java.nio.file.Files.readAllBytes(exported.toPath()),java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(exportedText,exportedText.contains("application_create_duration_ms=4900"));
            assertTrue(exportedText,exportedText.contains("native_runtime_init_duration_ms=1000"));
            assertTrue(exportedText,exportedText.contains("map_create_duration_ms=unknown"));
            assertTrue(exportedText,exportedText.contains("timing_scope=first_main_call_inclusive"));
            assertFalse(exportedText.contains("secret@example.org"));
            exported.delete();
            String snapshot=SystemProcessDiagnostics.state();
            assertTrue(snapshot.contains("clock_order:600"));
            assertTrue(snapshot.contains("format:1"));
            assertTrue(snapshot.contains("future:1"));
            assertTrue(snapshot.contains("stale:1"));
        } finally {DiagnosticJournal.setEnabled(context,false);}
    }
    @Test public void contextMetadataSurvivesActualPrivacyFilterWithoutExemptingLongTokens() {
        NavigatorStartupEvent event=NavigatorStartupEvent.parse("1.000 71 71 I NatroNavStartup: v=1;mod=3.6.7;role=main;pid=71;elapsed=10000;uptime=9900;start=2000;seq=3;phase=main_checkpoint;component=example.Provider;sample=0;count=0;truncated=0;dropped=0;provider_dropped=0;spans=2:100:5000|2:500:1500|1:7000:0;frames=none");
        assertNotNull(event);
        String credential=new String(new char[64]).replace('\0','a');
        String saved=DiagnosticJournal.redact(event.summary+", opaque="+credential);
        assertTrue(saved,saved.contains("component_scope=last_named_marker"));
        assertTrue(saved,saved.contains("component_ownership=unproven"));
        assertTrue(saved,saved.contains("application_create_duration_ms=4900"));
        assertTrue(saved,saved.contains("native_runtime_init_duration_ms=1000"));
        assertTrue(saved,saved.contains("map_create_state=running"));
        assertTrue(saved,saved.contains("timing_scope=first_main_call_inclusive"));
        assertFalse(saved,saved.contains(credential));
        assertEquals("<hidden>",DiagnosticJournal.redact("component_scope=last_named_marker_not_stack_owner"));
    }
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
