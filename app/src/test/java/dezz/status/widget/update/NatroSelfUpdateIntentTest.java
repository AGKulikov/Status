/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.update;

import android.app.Application;
import android.content.Intent;
import android.provider.Settings;
import androidx.core.content.FileProvider;
import java.io.File;
import java.util.Map;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class)
public class NatroSelfUpdateIntentTest {
    private Application app;
    @Before public void setup(){
        clearPathStrategyCache();
        app=RuntimeEnvironment.getApplication();
    }
    @After public void cleanup(){clearPathStrategyCache();}
    private static void clearPathStrategyCache(){
        // FileProvider keys this static cache only by authority. Robolectric gives each test a
        // different dataDir under the same authority, unlike an actual single Android process.
        // Keep real manifest parsing and URI mapping; only discard the preceding test sandbox.
        Map<?,?> cache=ReflectionHelpers.getStaticField(FileProvider.class,"sCache");
        synchronized(cache){cache.clear();}
    }
    private NatroUpdater ready(UpdateTarget target,boolean permission)throws Exception{
        NatroUpdater updater=new NatroUpdater(app,target,Runnable::run){
            @Override void verify(File file,JSONObject manifest){}
            @Override public boolean canInstallPackages(){return permission;}
        };
        File dir=new File(app.getCacheDir(),"updates");assertTrue(dir.isDirectory()||dir.mkdirs());
        File apk=new File(dir,"verified.apk");assertTrue(apk.isFile()||apk.createNewFile());
        ReflectionHelpers.setField(updater,"apk",apk);ReflectionHelpers.setField(updater,"candidate",new JSONObject());
        return updater;
    }
    @Test public void selfUpdateUsesNonExportedBridgeAfterVerification()throws Exception{
        Intent intent=ready(UpdateTarget.NATRO,true).installationIntent();
        assertNotNull(intent.getComponent());assertEquals(NatroInstallActivity.class.getName(),intent.getComponent().getClassName());
        assertEquals(app.getPackageName()+".fileprovider",intent.getData().getAuthority());
        assertFalse(app.getPackageManager().getActivityInfo(intent.getComponent(),0).exported);
    }
    @Test public void otherAppsStillOpenOrdinaryInstaller()throws Exception{
        for(UpdateTarget target:new UpdateTarget[]{UpdateTarget.NAVIGATOR,UpdateTarget.MUSIC}){
            Intent intent=ready(target,true).installationIntent();assertEquals(Intent.ACTION_INSTALL_PACKAGE,intent.getAction());assertNull(intent.getComponent());
        }
    }
    @Test public void permissionScreenNeverAcquiresHandoff()throws Exception{
        assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,ready(UpdateTarget.NATRO,false).installationIntent().getAction());
        assertFalse(dezz.status.widget.phone.PhoneInstallPauseGate.PROCESS.paused());
    }
}
