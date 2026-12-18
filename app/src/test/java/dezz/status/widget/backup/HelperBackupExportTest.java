/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.backup;

import android.app.Application;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import dezz.status.widget.PortableBackupSecrets;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class)
public class HelperBackupExportTest {
    private final Context app=RuntimeEnvironment.getApplication();
    private final char[] pass="моя тестовая фраза".toCharArray();

    @Test public void automaticArchiveRoundTripAndUndoKeepCurrentFilesAndGrants() throws Exception {
        Settings.Secure.putString(app.getContentResolver(),"android_id","head-unit");
        Context de=app.createDeviceProtectedStorageContext();
        File prefs=new File(de.getDataDir(),"shared_prefs/futureModule.xml");
        File font=new File(app.getCacheDir(),"font.bin");
        File user=new File(app.getFilesDir(),"new-module/nested/layout.bin");
        File trust=new File(app.getDataDir(),"shared_prefs/natro_lan_trust_v1.xml");
        File log=new File(app.getFilesDir(),"diagnostics/journal.log");
        File incoming=new File(app.getExternalFilesDir(null),"Download/Natro-Incoming/pack.ipa");
        File fallback=new File(app.getFilesDir(),"Natro-Incoming/message.txt");
        File[] ignored={log,incoming,fallback};
        BackupFiles.atomicWrite(font,new byte[]{2,5,3});
        BackupFiles.atomicWrite(user,new byte[]{19,12});
        for(File file:ignored)BackupFiles.atomicWrite(file,new byte[]{3,4});
        BackupPreferencesXml.write(trust,Collections.singletonMap("helper_backup_v1","old-grant"));
        try(TestAndroidKeyStore keys=new TestAndroidKeyStore()) {
            BackupPreferences.open(de,"futureModule",0).edit().putLong("smallLong",1L)
                    .putString("newFontUri",Uri.fromFile(font).toString())
                    .putString("token",PortableBackupSecrets.wrapPreference(app,"private-fixture"))
                    .putString("futureJson","{\"rows\":[\"один\",\"два\"],\"parameter\":42,\"routes\":[\"дом\"],\"panels\":[1,2]}")
                    .putBoolean("off",false).apply();
            FutureTask<HelperBackupExport> task=new FutureTask<>(() -> HelperBackupExport.create(app,"2026-12-18",pass));
            new Thread(task).start();
            byte[] archive;
            File archivePath;
            try(HelperBackupExport created=task.get(60,TimeUnit.SECONDS)) {
                archivePath=created.archive;
                assertEquals(created.sha256,BackupFiles.sha256(archivePath));
                archive=BackupFiles.read(archivePath,1024*1024);
                assertFalse(new String(archive,"ISO-8859-1").contains("private-fixture"));
            }
            assertFalse(archivePath.exists());
            File stage=new File(app.getCacheDir(),"read-daily");
            byte[] broken=archive.clone(); broken[broken.length-1]^=1;
            assertThrows(Exception.class,()->BackupArchive.read(new ByteArrayInputStream(broken),pass,stage));
            assertThrows(Exception.class,()->BackupArchive.read(new ByteArrayInputStream(archive),"wrong-password".toCharArray(),stage));
            JSONObject metadata=BackupArchive.read(new ByteArrayInputStream(archive),pass,stage);
            assertEquals(2,metadata.getInt("format"));
            assertEquals("2026-12-18",metadata.getString("helperDay"));
            File data=new File(stage,"data");
            for(String path:BackupFiles.inventory(data).keySet())
                assertFalse(path,path.contains("diagnostics/")||path.contains("Natro-Incoming/")||path.contains("natro_lan_trust"));
            BackupFiles.delete(font);
            BackupFiles.delete(prefs);
            BackupFiles.delete(user);
            keys.erase();
            BackupPreferencesXml.write(trust,Collections.singletonMap("helper_backup_v1","new-grant"));
            for(File file:ignored)BackupFiles.atomicWrite(file,new byte[]{9});
            BackupStorage storage=new BackupStorage(app);
            storage.prepareRestore(data,metadata);
            storage.restoreTransaction(metadata).apply(data,new JSONObject());
            Map<String,Object> restored=BackupPreferencesXml.read(prefs);
            assertEquals(1L,restored.get("smallLong"));
            assertEquals(false,restored.get("off"));
            assertEquals("дом",new JSONObject((String)restored.get("futureJson")).getJSONArray("routes").getString(0));
            assertEquals(42,new JSONObject((String)restored.get("futureJson")).getInt("parameter"));
            assertEquals("private-fixture",PortableBackupSecrets.unwrapPreference(app,(String)restored.get("token")));
            assertArrayEquals(new byte[]{2,5,3},BackupFiles.read(new File(Uri.parse((String)restored.get("newFontUri")).getPath()),10));
            assertArrayEquals(new byte[]{19,12},BackupFiles.read(user,10));
            assertEquals("new-grant",BackupPreferencesXml.read(trust).get("helper_backup_v1"));
            for(File file:ignored)assertArrayEquals(new byte[]{9},BackupFiles.read(file,10));
            BackupTransaction undo=storage.transaction().forRollback();
            File saved=new File(app.getCacheDir(),"undo");
            undo.copyRollbackPoint(saved);
            for(File file:ignored)BackupFiles.atomicWrite(file,new byte[]{8});
            undo.apply(saved,new JSONObject());
            for(File file:ignored)assertArrayEquals(new byte[]{8},BackupFiles.read(file,10));
            assertFalse(prefs.exists());
            assertFalse(user.exists());
        }
    }

    @Test public void knownLayoutIdsAndSyntaxAreStillStrict() {
        assertThrows(IOException.class,()->BackupDocuments.validate("launcherLayoutJson",
                "{\"panels\":[{\"id\":\"a\"},{\"id\":\"a\"}]}"));
        assertThrows(IOException.class,()->BackupDocuments.validate("futureJson","{\"routes\":[1,]}"));
    }

    @Test public void helperHandoffIsOneUseAndChangedBytesAreRejected() throws Exception {
        String name=UUID.randomUUID()+".natrobackup";
        File file=new File(HelperBackupInbox.directory(app),name);
        BackupFiles.atomicWrite(file,new byte[]{1,2});
        Bundle args=new Bundle();
        args.putString("archive",name);args.putString("sha",BackupFiles.sha256(file));args.putCharArray("password",pass.clone());
        assertTrue(HelperBackupInbox.accept(app,args).getBoolean("accepted"));
        char[] received;
        try(HelperBackupInbox.Pending item=HelperBackupInbox.take()) {
            assertEquals(Uri.fromFile(file),item.verifiedUri());
            received=item.password();
            assertArrayEquals(pass,received);
            assertThrows(IOException.class,HelperBackupInbox::take);
            BackupFiles.atomicWrite(file,new byte[]{1});
            assertThrows(IOException.class,item::verifiedUri);
        }
        assertArrayEquals(new char[pass.length],received);
        assertFalse(file.exists());
    }
}
