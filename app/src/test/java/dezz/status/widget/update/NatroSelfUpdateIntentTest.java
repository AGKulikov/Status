/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.update;

import android.app.Application;
import android.content.Intent;
import android.provider.Settings;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.IOException;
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
    private int verifications;
    @Before public void setup(){
        clearPathStrategyCache();
        app=RuntimeEnvironment.getApplication();
        verifications=0;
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
            @Override void verify(File file,JSONObject manifest)throws Exception{
                verifications++;
                if(!file.isFile())throw new IOException("Prepared APK disappeared");
            }
            @Override public boolean canInstallPackages(){return permission;}
        };
        File dir=new File(app.getCacheDir(),"updates");assertTrue(dir.isDirectory()||dir.mkdirs());
        File apk=new File(dir,"verified.apk");assertTrue(apk.isFile()||apk.createNewFile());
        ReflectionHelpers.setField(updater,"apk",apk);ReflectionHelpers.setField(updater,"candidate",new JSONObject());
        return updater;
    }
    @Test public void everyAppUsesDirectSystemInstallerAfterVerification()throws Exception{
        for(UpdateTarget target:UpdateTarget.values()){
            Intent intent=ready(target,true).installationIntent();
            assertEquals(Intent.ACTION_INSTALL_PACKAGE,intent.getAction());
            assertNull(intent.getComponent());
            assertEquals("application/vnd.android.package-archive",intent.getType());
            assertEquals("content",intent.getData().getScheme());
            assertEquals(app.getPackageName()+".fileprovider",intent.getData().getAuthority());
            assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_GRANT_READ_URI_PERMISSION,intent.getFlags());
            assertFalse(intent.hasExtra(Intent.EXTRA_RETURN_RESULT));
        }
        assertEquals(UpdateTarget.values().length,verifications);
    }
    @Test public void permissionScreenTargetsThisInstallerSourceForEveryApp()throws Exception{
        for(UpdateTarget target:UpdateTarget.values()){
            Intent intent=ready(target,false).installationIntent();
            assertEquals(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,intent.getAction());
            assertEquals("package:"+app.getPackageName(),intent.getData().toString());
            assertNull(intent.getComponent());
            assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK,intent.getFlags());
        }
        assertEquals(UpdateTarget.values().length,verifications);
    }
    @Test public void failedReverificationNeverReturnsAnInstaller()throws Exception{
        NatroUpdater updater=ready(UpdateTarget.NATRO,true);
        File prepared=ReflectionHelpers.getField(updater,"apk");
        assertTrue(prepared.delete());
        try{updater.installationIntent();fail("Missing APK must not launch an installer");}
        catch(IOException expected){assertEquals("Prepared APK disappeared",expected.getMessage());}
        assertEquals(1,verifications);
    }
}
