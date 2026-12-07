/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2.android;

import android.app.Application;
import android.os.Handler;
import android.os.Looper;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class)
public class PackageInstallGattFenceTest {
    private PackageInstallGattFence fence;
    private final AtomicInteger ready=new AtomicInteger(), failed=new AtomicInteger();
    @Before public void setup(){ProcessGattRegistrationGateV2.radioReset();fence=new PackageInstallGattFence(new Handler(Looper.getMainLooper()));}
    @After public void cleanup(){fence.close();ProcessGattRegistrationGateV2.radioReset();}
    private void advance(long millis){Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(millis));}
    @Test public void waitsForExactOldOwnerAndHoldsAdmissionThroughoutInstaller(){
        Object owner=new Object(), next=new Object();assertTrue(ProcessGattRegistrationGateV2.tryAcquire(owner));
        fence.await(ready::incrementAndGet,failed::incrementAndGet);advance(3000);
        assertEquals(0,ready.get());assertTrue(ProcessGattRegistrationGateV2.owns(owner));
        ProcessGattRegistrationGateV2.release(owner);advance(0);advance(1999);
        assertFalse(ProcessGattRegistrationGateV2.tryAcquire(next));assertEquals(0,ready.get());
        advance(1);assertEquals(1,ready.get());assertFalse(ProcessGattRegistrationGateV2.tryAcquire(next));
        advance(20000);assertEquals(0,failed.get());fence.close();
        assertTrue(ProcessGattRegistrationGateV2.tryAcquire(next));ProcessGattRegistrationGateV2.release(next);
    }
    @Test public void unknownOwnerTimeoutNeverFakesCloseOrLaunch(){
        Object owner=new Object();assertTrue(ProcessGattRegistrationGateV2.tryAcquire(owner));
        fence.await(ready::incrementAndGet,failed::incrementAndGet);advance(10001);
        assertEquals(1,failed.get());assertEquals(0,ready.get());assertTrue(ProcessGattRegistrationGateV2.owns(owner));
        ProcessGattRegistrationGateV2.release(owner);advance(5000);assertEquals(0,ready.get());
    }
    @Test public void cancellationDuringDrainRejectsLateReady(){
        fence.await(ready::incrementAndGet,failed::incrementAndGet);advance(0);advance(1000);fence.close();advance(12000);
        assertEquals(0,ready.get());assertEquals(0,failed.get());assertFalse(ProcessGattRegistrationGateV2.acquisitionBlocked());
    }
}
