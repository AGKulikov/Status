/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import android.app.Application;
import dezz.status.widget.Preferences;
import dezz.status.widget.integration.ConnectorValueRegistry;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class)
public class PhoneInstallControllerTest {
    private PhoneConnectorController phone;
    private Preferences prefs;
    private Object lease;
    @Before public void setup(){
        Application app=RuntimeEnvironment.getApplication();prefs=new Preferences(app);
        phone=new PhoneConnectorController(app,prefs,new ConnectorValueRegistry());
    }
    @After public void cleanup(){phone.stop();PhoneInstallPauseGate.PROCESS.end(lease);}
    private boolean field(String name){return ReflectionHelpers.getField(phone,name);}
    @Test public void preparedControllerCannotStartDuringInstallAndStopPreventsLaterResume(){
        lease=PhoneInstallPauseGate.PROCESS.begin();phone.reconfigure();
        assertTrue(field("packageInstallPaused"));assertFalse(field("running"));
        assertNull(ReflectionHelpers.getField(phone,"worker"));
        phone.stop();PhoneInstallPauseGate.PROCESS.end(lease);
        assertFalse(field("packageInstallPaused"));assertFalse(field("running"));
    }
    @Test public void enrollmentReconfigureInterleavingRefusesInstallWithoutClosingEnrollment(){
        PhoneInstallPauseGate.PROCESS.admit(phone);
        ReflectionHelpers.setField(phone,"running",true);
        ReflectionHelpers.setField(phone,"leEnrollmentActive",true);
        lease=PhoneInstallPauseGate.PROCESS.begin();
        phone.reconfigure();
        assertTrue(field("running"));assertTrue(field("leEnrollmentActive"));
        assertTrue(field("packageInstallPaused"));
        try{PhoneInstallPauseGate.PROCESS.pauseParticipants(lease);fail();}
        catch(IllegalStateException expected){}
        assertTrue(field("leEnrollmentActive"));
        // Current prefs are disabled; replaying the deferred reconfigure must apply that change.
        PhoneInstallPauseGate.PROCESS.end(lease);
        assertFalse(field("packageInstallPaused"));assertFalse(field("running"));
    }
    @Test public void experimentalServerModeIsRefusedByClientOnlyFence()throws Exception{
        prefs.phoneBleExperimentalRouteBEnabled.set(true);
        Class<?> configClass=Class.forName(PhoneConnectorController.class.getName()+"$Config");
        Object config=ReflectionHelpers.callStaticMethod(configClass,"from",
                ReflectionHelpers.ClassParameter.from(Preferences.class,prefs));
        ReflectionHelpers.setField(phone,"config",config);
        ReflectionHelpers.setField(phone,"running",true);
        PhoneInstallPauseGate.PROCESS.admit(phone);lease=PhoneInstallPauseGate.PROCESS.begin();
        phone.reconfigure();assertTrue(field("running"));assertTrue(field("packageInstallPaused"));
        try{PhoneInstallPauseGate.PROCESS.pauseParticipants(lease);fail();}
        catch(IllegalStateException expected){}
        assertTrue(field("running"));
        prefs.phoneBleExperimentalRouteBEnabled.set(false);
        PhoneInstallPauseGate.PROCESS.end(lease);assertFalse(field("running"));
    }

}
