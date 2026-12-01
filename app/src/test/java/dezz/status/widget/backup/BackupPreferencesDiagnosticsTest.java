package dezz.status.widget.backup;

import android.app.Application;
import android.content.SharedPreferences;
import dezz.status.widget.diagnostics.DiagnosticJournal;
import dezz.status.widget.diagnostics.PreferenceWriteDiagnostics;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class)
public final class BackupPreferencesDiagnosticsTest {
    @Test public void observationPreservesEditorCallsResultsAndListenerIdentity() throws Exception {
        withTracing(() -> {
            Fixture f=new Fixture(); SharedPreferences store=f.wrapper();
            SharedPreferences.Editor edit=store.edit();
            assertSame(edit,edit.putString("private-key","private-value").remove("old").clear());
            assertFalse(edit.commit());
            edit.apply();
            assertEquals(1,f.commits); assertEquals(1,f.applies);
            assertEquals(java.util.Arrays.asList("putString","remove","clear"),f.edits);
            SharedPreferences.OnSharedPreferenceChangeListener listener=(p,k)->{};
            store.registerOnSharedPreferenceChangeListener(listener);
            assertSame(listener,f.listener);
            store.unregisterOnSharedPreferenceChangeListener(listener);
            assertSame(listener,f.unregistered);
            String trace=PreferenceWriteDiagnostics.snapshot(100);
            assertTrue(trace.contains("phase=returned_false"));
            assertTrue(trace.contains("phase=apply_returned"));
            assertTrue(trace.contains("disk_completion=unknown"));
            assertFalse(trace.contains("private-key")); assertFalse(trace.contains("private-value"));
        });
    }

    @Test public void failedWritesKeepTheirOriginalExceptionAndReleaseBarrier() throws Exception {
        withTracing(() -> {
            Fixture f=new Fixture(); SharedPreferences store=f.wrapper();
            f.failure=new IllegalStateException("not for diagnostics");
            try { store.edit().commit(); fail(); } catch (IllegalStateException caught) { assertSame(f.failure,caught); }
            try { store.edit().apply(); fail(); } catch (IllegalStateException caught) { assertSame(f.failure,caught); }
            f.failure=null;
            assertFalse(store.edit().commit());
            assertEquals(2,f.commits); assertEquals(1,f.applies);
            String trace=PreferenceWriteDiagnostics.snapshot(100);
            assertTrue(trace.contains("phase=threw"));
            assertFalse(trace.contains("not for diagnostics"));
            // Detect a leaked read barrier without making a regressed test block indefinitely.
            Field barrier=BackupPreferences.class.getDeclaredField("gate"); barrier.setAccessible(true);
            assertEquals(0,((java.util.concurrent.locks.ReentrantReadWriteLock)barrier.get(null)).getReadHoldCount());
        });
    }

    private interface Check { void run() throws Exception; }
    private static void withTracing(Check check) throws Exception {
        Field enabled=DiagnosticJournal.class.getDeclaredField("enabled"); enabled.setAccessible(true);
        boolean previous=enabled.getBoolean(null); enabled.setBoolean(null,true);
        PreferenceWriteDiagnostics.clear(); PreferenceWriteDiagnostics.setEnabled(true);
        try { check.run(); }
        finally { enabled.setBoolean(null,previous); PreferenceWriteDiagnostics.clear(); PreferenceWriteDiagnostics.setEnabled(previous); }
    }

    private static final class Fixture {
        final List<String> edits=new ArrayList<>();
        int commits,applies;
        RuntimeException failure;
        Object listener,unregistered;
        final SharedPreferences.Editor editor=(SharedPreferences.Editor)Proxy.newProxyInstance(
                SharedPreferences.Editor.class.getClassLoader(),new Class<?>[]{SharedPreferences.Editor.class},(p,m,a)->{
                    if(m.getName().equals("commit")){commits++;if(failure!=null)throw failure;return false;}
                    if(m.getName().equals("apply")){applies++;if(failure!=null)throw failure;return null;}
                    edits.add(m.getName());return p;
                });
        final SharedPreferences backing=(SharedPreferences)Proxy.newProxyInstance(
                SharedPreferences.class.getClassLoader(),new Class<?>[]{SharedPreferences.class},(p,m,a)->{
                    switch(m.getName()){
                        case "edit":return editor;
                        case "registerOnSharedPreferenceChangeListener":listener=a[0];return null;
                        case "unregisterOnSharedPreferenceChangeListener":unregistered=a[0];return null;
                        default:throw new AssertionError(m.getName());
                    }
                });
        SharedPreferences wrapper() throws Exception {
            // Avoid adding a synthetic throwing store to the process-wide backup store registry.
            Constructor<BackupPreferences> c=BackupPreferences.class.getDeclaredConstructor(SharedPreferences.class,String.class);
            c.setAccessible(true); return c.newInstance(backing,"DE:preferences");
        }
    }
}
