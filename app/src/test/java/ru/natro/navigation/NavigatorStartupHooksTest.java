/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;
import android.app.Application;
import android.os.SystemClock;
import java.lang.reflect.Field;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowSystemClock;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class)
public class NavigatorStartupHooksTest {
    private static Field traceField()throws Exception {
        Field field=NavigatorStartupDiagnostics.class.getDeclaredField("trace");field.setAccessible(true);return field;
    }
    @Test public void actualMainThreadHooksRecordInclusiveReturnAndFailureWithoutStartingAnotherWorker()throws Exception {
        Field field=traceField();Object previous=field.get(null);long start=SystemClock.elapsedRealtime();
        NavigatorStartupTrace trace=new NavigatorStartupTrace(start,"main",71);field.set(null,trace);
        try {
            NavigatorStartupHooks.applicationEnter();
            ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(100));
            NavigatorStartupHooks.runtimeEnter();
            ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(600));
            NavigatorStartupHooks.runtimeReturn();
            ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(300));
            NavigatorStartupHooks.applicationReturn();NavigatorStartupHooks.mapEnter();
            ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(400));NavigatorStartupHooks.mapThrow();
            String record=trace.finish(SystemClock.elapsedRealtime(),SystemClock.uptimeMillis(),"bridge_connected");
            assertTrue(record,record.contains("spans=2:0:1000|2:100:700|3:1000:1400"));
            assertTrue("main hooks provide CPU instead of unknown",record.matches(".*;cpu=[0-9]+\\|[0-9]+\\|[0-9]+;.*"));
            assertSame(trace,field.get(null));
        } finally {field.set(null,previous);}
    }
    @Test public void backgroundOrAbsentFactoryCallbacksDoNotClaimMainTimingOrBootstrap()throws Exception {
        Field field=traceField();Object previous=field.get(null);
        Field initialized=NavigatorStartupDiagnostics.class.getDeclaredField("initialized");initialized.setAccessible(true);
        Object initializedBefore=initialized.get(null);
        try {
            field.set(null,null);NavigatorStartupHooks.applicationEnter();NavigatorStartupHooks.applicationThrow();
            assertNull(field.get(null));assertEquals(initializedBefore,initialized.get(null));
            long start=SystemClock.elapsedRealtime();NavigatorStartupTrace trace=new NavigatorStartupTrace(start,"main",71);
            field.set(null,trace);
            Thread thread=new Thread(()->{NavigatorStartupHooks.runtimeEnter();NavigatorStartupHooks.runtimeThrow();});
            thread.start();thread.join(2000);assertFalse(thread.isAlive());
            String record=trace.finish(SystemClock.elapsedRealtime(),SystemClock.uptimeMillis(),"bridge_connected");
            assertTrue(record,record.contains("spans=0:0:0|0:0:0|0:0:0"));
        } finally {field.set(null,previous);}
    }
}
