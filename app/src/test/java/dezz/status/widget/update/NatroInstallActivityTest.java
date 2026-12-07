/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.update;

import android.app.Activity;
import android.app.Application;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Looper;
import dezz.status.widget.phone.PhoneInstallPauseGate;
import java.time.Duration;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowActivity;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class)
public class NatroInstallActivityTest {
    private ActivityController<NatroInstallActivity> controller;
    private PhoneInstallPauseGate.Participant phone;
    private volatile int pauses,resumes;
    @Before public void setup(){
        phone=new PhoneInstallPauseGate.Participant(){public void pauseForInstall(){pauses++;}public void resumeAfterInstall(){resumes++;}};
        assertTrue(PhoneInstallPauseGate.PROCESS.admit(phone));
    }
    @After public void cleanup()throws Exception{
        if(controller!=null)controller.pause().stop().destroy();
        await(()->!PhoneInstallPauseGate.PROCESS.paused());
        PhoneInstallPauseGate.PROCESS.remove(phone);
    }
    private interface Check{boolean done();}
    private static void await(Check check)throws Exception{
        long end=System.nanoTime()+3_000_000_000L;
        while(!check.done()&&System.nanoTime()<end){Shadows.shadowOf(Looper.getMainLooper()).idle();Thread.sleep(5);}
        assertTrue(check.done());
    }
    private void create(){
        Application app=RuntimeEnvironment.getApplication();
        Intent intent=NatroInstallActivity.forVerifiedApk(app,Uri.parse("content://"+app.getPackageName()+".fileprovider/updates/self.apk"));
        controller=Robolectric.buildActivity(NatroInstallActivity.class,intent).setup();
    }
    private ShadowActivity.IntentForResult launched()throws Exception{
        create();await(()->pauses==1);
        // The worker must also have posted the gate acquisition to the UI.
        for(int i=0;i<20;i++){Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));Thread.sleep(5);}
        ShadowActivity.IntentForResult launch=Shadows.shadowOf(controller.get()).getNextStartedActivityForResult();
        assertNotNull(launch);return launch;
    }
    @Test public void verifiedSelfUpdateWaitsForDrainAndCancelRestartsPhone()throws Exception{
        ShadowActivity.IntentForResult launch=launched();
        assertEquals(Intent.ACTION_INSTALL_PACKAGE,launch.intent.getAction());
        assertEquals(0,launch.intent.getFlags()&Intent.FLAG_ACTIVITY_NEW_TASK);
        assertTrue(launch.intent.getBooleanExtra(Intent.EXTRA_RETURN_RESULT,false));
        assertTrue(PhoneInstallPauseGate.PROCESS.paused());assertEquals(0,resumes);
        controller.get().onActivityResult(launch.requestCode,Activity.RESULT_CANCELED,null);
        await(()->resumes==1);assertFalse(PhoneInstallPauseGate.PROCESS.paused());
        assertNull(Shadows.shadowOf(controller.get()).getNextStartedActivityForResult());
    }
    @Test public void cancelPreparationNeverLaunchesLateInstaller()throws Exception{
        create();controller.get().onBackPressed();await(()->!PhoneInstallPauseGate.PROCESS.paused());
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(15));
        assertNull(Shadows.shadowOf(controller.get()).getNextStartedActivityForResult());
    }
    @Test public void configurationRecreationKeepsLeaseAndDoesNotRelaunch()throws Exception{
        ShadowActivity.IntentForResult launch=launched();
        controller.recreate();
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10));Thread.sleep(20);
        assertTrue(PhoneInstallPauseGate.PROCESS.paused());assertEquals(0,resumes);
        assertNull(Shadows.shadowOf(controller.get()).getNextStartedActivityForResult());
        controller.get().onActivityResult(launch.requestCode,Activity.RESULT_CANCELED,null);
        await(()->resumes==1);
    }
    @Test public void processDeathRestoreDoesNotRestartInstaller()throws Exception{
        Bundle saved=new Bundle();saved.putBoolean("consumed",true);
        controller=Robolectric.buildActivity(NatroInstallActivity.class).create(saved).start().resume();
        assertTrue(controller.get().isFinishing());assertFalse(PhoneInstallPauseGate.PROCESS.paused());
        assertNull(Shadows.shadowOf(controller.get()).getNextStartedActivityForResult());
    }
    @Test public void foreignUriCannotAcquirePauseOrLaunch()throws Exception{
        controller=Robolectric.buildActivity(NatroInstallActivity.class,new Intent().setData(Uri.parse("content://other/app.apk"))).setup();
        assertTrue(controller.get().isFinishing());assertFalse(PhoneInstallPauseGate.PROCESS.paused());assertEquals(0,pauses);
    }
    @Test public void sameProcessHostLossRebindsSavedSessionWithoutAnotherLaunch()throws Exception{
        ShadowActivity.IntentForResult launch=launched();Bundle saved=new Bundle();
        controller.saveInstanceState(saved).pause().stop().destroy();
        assertTrue(PhoneInstallPauseGate.PROCESS.paused());
        controller=Robolectric.buildActivity(NatroInstallActivity.class).create(saved).start().resume();
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(10));
        assertTrue(PhoneInstallPauseGate.PROCESS.paused());assertEquals(0,resumes);
        assertNull(Shadows.shadowOf(controller.get()).getNextStartedActivityForResult());
        controller.get().onActivityResult(launch.requestCode,Activity.RESULT_CANCELED,null);
        await(()->resumes==1);
    }
    @Test public void backgroundBeforeDrainCannotOpenInstallerOverAnotherApp()throws Exception{
        create();controller.pause().stop();await(()->!PhoneInstallPauseGate.PROCESS.paused());
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(15));
        assertNull(Shadows.shadowOf(controller.get()).getNextStartedActivityForResult());
    }

}
