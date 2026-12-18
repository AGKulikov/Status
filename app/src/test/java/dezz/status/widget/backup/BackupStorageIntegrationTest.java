/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.backup;
import android.app.Application;
import android.content.*;
import android.net.Uri;
import dezz.status.widget.PortableBackupSecrets;
import dezz.status.widget.instrument.InstrumentPanelPreset;
import dezz.status.widget.navigation.NavigationIntegrationConfig;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import dezz.status.widget.phone.liveactivity.ApnsCredentialStore;
import java.io.*;
import java.util.*;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class)
public class BackupStorageIntegrationTest {
    @Test public void wholeArchiveRestoresTypedNamespacesResourcesAndSecretsUnderNewKeys()throws Exception{
        Context app=RuntimeEnvironment.getApplication(),device=app.createDeviceProtectedStorageContext();
        android.provider.Settings.Secure.putString(app.getContentResolver(),"android_id","fixture-installation");
        try(TestAndroidKeyStore keys=new TestAndroidKeyStore()){
            byte[] pem=TestAndroidKeyStore.apnsPem();
            new ApnsCredentialStore(app).save("TEAM123456","KEY0123456",ApnsCredentialStore.DEFAULT_TOPIC,false,pem);
            File resource=new File(app.getCacheDir(),"external-icon.bin");BackupFiles.atomicWrite(resource,new byte[]{8,7,6});
            String oldUri=Uri.fromFile(resource).toString();
            SharedPreferences main=BackupPreferences.open(device,app.getPackageName()+"_preferences",0);
            String oldSecret=PortableBackupSecrets.wrapPreference(app,"synthetic-fixture-secret");
            main.edit().putString("fixtureSecret",oldSecret).putString("customIconUri",oldUri)
                    .putString("customConfig","{\"iconUri\":\""+oldUri+"\",\"scale\":1.25}").commit();
            String history = "[[\"/storage/emulated/0/Download/file.pdf\",123]]";
            SharedPreferences manager = BackupPreferences.open(app,"natro_file_manager_v1",0);
            assertTrue(manager.edit().putString("recentFileTypes","APK,TXT")
                    .putString("recentLocalOpens",history).commit());
            Map<String,Object> expected=new LinkedHashMap<>();expected.put("unknown-long",Long.MAX_VALUE);expected.put("float",-0.0f);
            expected.put("set",new HashSet<>(Arrays.asList("я","雪","")));expected.put("empty","");expected.put("disabled",false);
            BackupPreferencesXml.write(new File(device.getDataDir(),"shared_prefs/future_namespace.xml"),expected);
            BackupFiles.atomicWrite(new File(app.getFilesDir(),"custom/sub/file.bin"),new byte[]{1,2,3});
            File source=new File(app.getCacheDir(),"snapshot");BackupStorage storage=new BackupStorage(app);
            JSONObject metadata=storage.capture(source).put("navigator",new JSONObject().put("installed",false));
            ByteArrayOutputStream archive=new ByteArrayOutputStream();char[] password="test-password-only".toCharArray();
            BackupArchive.write(source,metadata,password,archive);
            byte[] bytes=archive.toByteArray();
            assertFalse(new String(bytes,java.nio.charset.StandardCharsets.ISO_8859_1).contains("synthetic-fixture-secret"));
            keys.erase(); // There is no access to either source installation wrapping key.
            File imported=new File(app.getCacheDir(),"imported");
            JSONObject importedMetadata=BackupArchive.read(new ByteArrayInputStream(bytes),password,imported);
            File data=new File(imported,"data");storage.prepareRestore(data,importedMetadata);
            assertTrue(manager.edit().clear().commit());
            Map<String,Object> restored=BackupPreferencesXml.read(new File(data,"de_prefs/"+app.getPackageName()+"_preferences.xml"));
            String newSecret=(String)restored.get("fixtureSecret");assertNotEquals(oldSecret,newSecret);
            assertEquals("synthetic-fixture-secret",PortableBackupSecrets.unwrapPreference(app,newSecret));
            assertArrayEquals(pem,PortableBackupSecrets.unwrapApns(BackupFiles.read(new File(data,"ce_no_backup/live_activity_apns_p8_v1.bin"),32768)));
            assertEquals(expected,BackupPreferencesXml.read(new File(data,"de_prefs/future_namespace.xml")));
            assertNotEquals(oldUri,restored.get("customIconUri"));
            assertEquals(restored.get("customIconUri"),new JSONObject((String)restored.get("customConfig")).getString("iconUri"));
            assertEquals(1.25,new JSONObject((String)restored.get("customConfig")).getDouble("scale"),0);
            storage.transaction().apply(data,new JSONObject());
            assertArrayEquals(new byte[]{8,7,6},BackupFiles.read(new File(Uri.parse((String)restored.get("customIconUri")).getPath()),10));
            assertArrayEquals(new byte[]{1,2,3},BackupFiles.read(new File(app.getFilesDir(),"custom/sub/file.bin"),10));
            assertEquals(expected,BackupPreferencesXml.read(new File(device.getDataDir(),"shared_prefs/future_namespace.xml")));
            Map<String,Object> restoredManager = BackupPreferencesXml.read(
                    new File(app.getDataDir(),"shared_prefs/natro_file_manager_v1.xml"));
            assertEquals("APK,TXT",restoredManager.get("recentFileTypes"));
            assertEquals(history,restoredManager.get("recentLocalOpens"));
            Arrays.fill(pem,(byte)0);Arrays.fill(password,'\0');
        }
    }

    private static Context fixture() {
        Context app=RuntimeEnvironment.getApplication();
        android.provider.Settings.Secure.putString(app.getContentResolver(),"android_id","fixture-installation");
        return app;
    }

    private static JSONObject capture(BackupStorage storage,File snapshot)throws Exception {
        return storage.capture(snapshot).put("navigator",new JSONObject().put("installed",false));
    }

    @Test public void restoresUnknownDocumentsAndNestedPresetResourcesLosslessly()throws Exception {
        Context app=fixture();
        File resource=new File(app.getCacheDir(),"font.ttf");
        BackupFiles.atomicWrite(resource,new byte[]{2,9,7});
        String uri=Uri.fromFile(resource).toString();
        String raw="{\"fontUri\":"+JSONObject.quote(uri)+",\"nonce\":9007199254740993123456789,\"rows\":[1,2]}";
        File preset=new File(app.getFilesDir(),"user_presets/my-home.json");
        String stored=new JSONObject().put("preferences",new JSONObject().put("panelJson",raw)).toString();
        BackupFiles.atomicWrite(preset,stored.getBytes(StandardCharsets.UTF_8));
        File prefs=new File(app.getDataDir(),"shared_prefs/not_known_yesterday.xml");
        Map<String,Object> newSettings=new LinkedHashMap<>();
        newSettings.put("caption","[дом");
        newSettings.put("status","{пробки}");
        newSettings.put("futureJson","{\"rows\":[{\"id\":7},{\"id\":7}]}");
        BackupPreferencesXml.write(prefs,newSettings);
        BackupFiles.atomicWrite(new File(app.getFilesDir(),"Natro-Incoming/file.json"),new byte[]{1,2});
        BackupStorage storage=new BackupStorage(app);
        File snapshot=new File(app.getCacheDir(),"preset-test");
        JSONObject metadata=capture(storage,snapshot);
        assertEquals(1,metadata.getJSONArray("resources").length());
        BackupFiles.delete(resource);
        BackupFiles.delete(preset);
        BackupFiles.delete(prefs);
        storage.prepareRestore(snapshot,metadata);
        storage.restoreTransaction(metadata).apply(snapshot,new JSONObject());
        assertEquals(newSettings,BackupPreferencesXml.read(prefs));
        String result=new JSONObject(new String(BackupFiles.read(preset,8192),StandardCharsets.UTF_8))
                .getJSONObject("preferences").getString("panelJson");
        String rewritten=new JSONObject(result).getString("fontUri");
        assertNotEquals(uri,rewritten);
        assertEquals(raw.replace(JSONObject.quote(uri),JSONObject.quote(rewritten)),result);
        assertArrayEquals(new byte[]{2,9,7},BackupFiles.read(new File(Uri.parse(rewritten).getPath()),100));
    }

    @Test public void missingResourceOrPortableSecretPreventsActivation()throws Exception {
        Context app=fixture();
        try(TestAndroidKeyStore keys=new TestAndroidKeyStore()) {
            File file=new File(app.getCacheDir(),"image.png");
            BackupFiles.atomicWrite(file,new byte[]{0,1,2});
            String uri=Uri.fromFile(file).toString();
            Map<String,Object> values=new HashMap<>();
            values.put("futureSecret",PortableBackupSecrets.wrapPreference(app,"sensitive"));
            values.put("imageUris",Collections.singleton(uri));
            File live=new File(app.getDataDir(),"shared_prefs/future.xml");
            BackupPreferencesXml.write(live,values);
            BackupStorage storage=new BackupStorage(app);
            File snapshot=new File(app.getCacheDir(),"incomplete");
            JSONObject metadata=capture(storage,snapshot);
            assertEquals(1,metadata.getJSONArray("resources").length());
            JSONObject incomplete=new JSONObject(metadata.toString()).put("resources",new JSONArray());
            try { storage.validate(snapshot,incomplete); fail(); } catch(IOException expected) {}
            BackupFiles.atomicWrite(new File(snapshot,"portable-secrets.json"),
                    "{\"preferences\":[]}".getBytes(StandardCharsets.UTF_8));
            try { storage.prepareRestore(snapshot,metadata); fail(); } catch(IOException expected) {}
            assertEquals(values,BackupPreferencesXml.read(live));
        }
    }

    @Test public void allFiveProfilesSurviveAndCompletedXmlWinsOverInterruptedWrite()throws Exception {
        Context app=fixture();
        File panel=new File(app.createDeviceProtectedStorageContext().getDataDir(),"shared_prefs/instrument_panel.xml");
        Map<String,Object> profiles=new LinkedHashMap<>();
        for(InstrumentPanelPreset preset:InstrumentPanelPreset.values())
            profiles.put("preset_config_json_"+preset.id,preset.create().toJson().put("futureField","не удалять").toString());
        assertEquals(5,profiles.size());
        profiles.put("active_preset_id","14");
        profiles.put("launch_token","transient");
        profiles.put("launch_token_expires_at",12345L);
        BackupPreferencesXml.write(new File(panel.getPath()+".bak"),profiles);
        BackupFiles.atomicWrite(panel,"<map>".getBytes(StandardCharsets.UTF_8));
        BackupStorage storage=new BackupStorage(app);
        File snapshot=new File(app.getCacheDir(),"profiles");
        JSONObject metadata=capture(storage,snapshot);
        assertTrue(new File(panel.getPath()+".bak").isFile());
        storage.prepareRestore(snapshot,metadata);
        profiles.remove("launch_token");
        profiles.remove("launch_token_expires_at");
        assertEquals(profiles,BackupPreferencesXml.read(new File(snapshot,"de_prefs/instrument_panel.xml")));
        assertFalse(new File(snapshot,"de_prefs/instrument_panel.xml.bak").exists());
    }

    @Test public void oldArchiveCannotRevokeCurrentFilesAccessOrRestoreAnOldGrant()throws Exception {
        Context app=fixture();
        File live=new File(app.getDataDir(),"shared_prefs/natro_lan_trust_v1.xml");
        BackupStorage storage=new BackupStorage(app);
        File missingTrust=new File(app.getCacheDir(),"pre-drive");
        JSONObject beforeDrive=capture(storage,missingTrust);
        Map<String,Object> grant=Collections.singletonMap("drive_v1",Collections.singleton("current"));
        BackupPreferencesXml.write(live,grant);
        storage.prepareRestore(missingTrust,beforeDrive);
        assertEquals(grant,BackupPreferencesXml.read(new File(missingTrust,"ce_prefs/"+live.getName())));
        File withTrust=new File(app.getCacheDir(),"with-drive");
        JSONObject beforeRevoke=capture(storage,withTrust);
        BackupFiles.delete(live);
        storage.prepareRestore(withTrust,beforeRevoke);
        assertFalse(new File(withTrust,"ce_prefs/"+live.getName()).exists());
    }

    @Test public void oldOrMissingPinCannotReplaceActiveServiceExitCodeOnApplyOrUndo() throws Exception {
        Context app=fixture();
        BackupStorage storage=new BackupStorage(app);
        File de=new File(app.createDeviceProtectedStorageContext().getDataDir(),"shared_prefs");
        File pin=new File(de,app.getPackageName()+"_pin.xml");
        File previous=new File(pin.getPath()+".bak");
        File tracked=new File(de,app.getPackageName()+"_apps_to_hide.xml");
        Map<String,Object> current=Collections.singletonMap("pin_hash","live");
        Map<String,Object> next=Collections.singletonMap("pin_hash","updated");
        Map<String,Object> original=Collections.singletonMap("pin_hash","archived");
        File beforePin=new File(app.getCacheDir(),"before-pin");
        JSONObject noPin=capture(storage,beforePin);
        BackupPreferencesXml.write(pin,original);
        File oldPin=new File(app.getCacheDir(),"old-pin");
        JSONObject archived=capture(storage,oldPin);

        // Natro is still visible. The user hid another package after both backups.
        BackupPreferencesXml.write(tracked,Collections.singletonMap("other.app","Other"));
        BackupPreferencesXml.write(pin,current);
        for(File snapshot:new File[]{beforePin,oldPin}) {
            JSONObject metadata=snapshot==beforePin?noPin:archived;
            storage.prepareRestore(snapshot,metadata);
            storage.restoreTransaction(metadata).apply(snapshot,new JSONObject());
            assertTrue(pin.isFile());
            assertEquals(current,BackupPreferencesXml.read(pin));
            BackupPreferencesXml.write(previous,next);
            BackupTransaction undo=new BackupStorage(app).transaction().forRollback();
            File point=new File(app.getCacheDir(),"undo-"+snapshot.getName());
            undo.copyRollbackPoint(point);
            undo.apply(point,new JSONObject());
            assertEquals(next,BackupPreferencesXml.read(previous));
            assertEquals(current,BackupPreferencesXml.read(pin));
            BackupFiles.delete(previous);
        }
    }

    @Test public void inactiveServiceModeStillRestoresConfiguredPin() throws Exception {
        Context app=fixture();
        BackupStorage storage=new BackupStorage(app);
        File de=new File(app.createDeviceProtectedStorageContext().getDataDir(),"shared_prefs");
        File pin=new File(de,app.getPackageName()+"_pin.xml");
        Map<String,Object> original=Collections.singletonMap("pin_hash","archived");
        BackupPreferencesXml.write(pin,original);
        File snapshot=new File(app.getCacheDir(),"restore-inactive");
        JSONObject metadata=capture(storage,snapshot);
        BackupPreferencesXml.write(new File(de,"natro_service_mode_self.xml"),
                Collections.singletonMap("explicit_history",true));
        BackupPreferencesXml.write(new File(de,app.getPackageName()+"_apps_to_hide.xml"),Collections.emptyMap());
        BackupFiles.delete(pin);
        storage.prepareRestore(snapshot,metadata);
        storage.restoreTransaction(metadata).apply(snapshot,new JSONObject());
        assertEquals(original,BackupPreferencesXml.read(pin));
    }

    @Test public void restoreBeforeServiceEntryAndUndoAfterExitDoNotReplayLocalRecords() throws Exception {
        Context app=fixture();
        BackupStorage storage=new BackupStorage(app);
        File snapshot=new File(app.getCacheDir(),"before-entry");
        File de=new File(app.createDeviceProtectedStorageContext().getDataDir(),"shared_prefs");
        File ce=new File(app.getDataDir(),"shared_prefs");
        File trust=new File(ce,"natro_lan_trust_v1.xml");
        String[] journals={"natro_service_mode_self.xml","natro_service_mode_original.xml",
                app.getPackageName()+"_apps_to_hide.xml"};
        Map<String,Object> active=Collections.singletonMap("recorded",true);
        Map<String,Object> cancelled=Collections.singletonMap("recorded",false);
        Map<String,Object> grant=Collections.singletonMap("helper_backup_v1","previous");
        File ordinary=new File(de,"other.xml");
        BackupPreferencesXml.write(ordinary,cancelled);
        JSONObject before=capture(storage,snapshot);
        // Enter service mode after the archive was made on this very device.
        for(String name:journals) {
            BackupPreferencesXml.write(new File(de,name),cancelled);
            BackupPreferencesXml.write(new File(de,name+".bak"),active);
        }
        BackupPreferencesXml.write(trust,grant);
        BackupPreferencesXml.write(ordinary,active);
        storage.prepareRestore(snapshot,before);
        for(String name:journals)
            assertEquals(active,BackupPreferencesXml.read(new File(snapshot,"de_prefs/"+name)));
        storage.restoreTransaction(before).apply(snapshot,new JSONObject());
        assertEquals(cancelled,BackupPreferencesXml.read(ordinary));
        for(String name:journals) {
            assertEquals(cancelled,BackupPreferencesXml.read(new File(de,name)));
            assertEquals(active,BackupPreferencesXml.read(new File(de,name+".bak")));
            // The user exits service mode and revokes the iPhone before choosing Undo.
            BackupFiles.delete(new File(de,name));
            BackupFiles.delete(new File(de,name+".bak"));
        }
        BackupFiles.delete(trust);
        BackupTransaction undo=new BackupStorage(app).transaction().forRollback();
        File staged=new File(app.getCacheDir(),"undo-after-exit");
        undo.copyRollbackPoint(staged);
        undo.apply(staged,new JSONObject());
        for(String name:journals) {
            assertFalse(new File(de,name).exists());
            assertFalse(new File(de,name+".bak").exists());
        }
        assertFalse(trust.exists());
        assertEquals(active,BackupPreferencesXml.read(ordinary));
    }

    @Test public void rejectMissingCoreAndNonemptyUnavailableVolumeOnly()throws Exception {
        Context app=fixture();
        BackupStorage storage=new BackupStorage(app);
        File snapshot=new File(app.getCacheDir(),"volumes");
        JSONObject metadata=capture(storage,snapshot);
        JSONObject missing=new JSONObject(metadata.toString()).put("namespaces",new JSONArray().put("de_prefs"));
        try {storage.validate(snapshot,missing);fail();} catch(IOException expected) {}
        metadata.getJSONArray("namespaces").put("external_999");
        storage.validate(snapshot,metadata);
        BackupFiles.atomicWrite(new File(snapshot,"external_999/required.dat"),new byte[]{1});
        try {storage.validate(snapshot,metadata);fail();} catch(IOException expected) {}
    }

    @Test public void migrateChangedImplicitHudScaleWithoutReencodingUnknownFields()throws Exception {
        String key="navigationIntegrationConfigJson";
        String raw="{\"schema\":1,\"hudMap\":{\"laneGuidanceScalePercent\":84},\"future\":9007199254740993123456789}";
        JSONObject expected=BackupDocumentDecoders.inspect(key,raw);
        JSONObject old=expected.getJSONObject("effective").getJSONObject("hudMap");
        old.put("trafficLightScalePercent",75);
        old.remove("showRouteTrafficLights");
        String migrated=BackupDocumentDecoders.checkedDocument(key,raw,expected,true);
        assertTrue(migrated.contains("9007199254740993123456789"));
        NavigationIntegrationConfig config=NavigationIntegrationConfig.fromJson(migrated);
        assertEquals(75,config.hudMap.trafficLightScalePercent);
        assertEquals(84,config.hudMap.laneGuidanceScalePercent);
        old.put("laneGuidanceScalePercent",65);
        try {BackupDocumentDecoders.checkedDocument(key,raw,expected,true);fail();} catch(IOException expectedFailure) {}
    }

    @Test public void compatibleReleaseDoesNotNeedManualVersionCeilingChange()throws Exception {
        JSONObject metadata=new JSONObject().put("sourceVersionCode",208021433).put("defaultsSchema",208021433)
                .put("declaredMainDefaults",new JSONArray());
        BackupDefaultsMigration.validate(metadata,208022000);
        BackupDefaultsMigration.validate(metadata.put("defaultsFormat",1),208022000);
        for(Object bad:new Object[]{2,"1",0,JSONObject.NULL}) {
            try {BackupDefaultsMigration.validate(metadata.put("defaultsFormat",bad),208022000);fail();}
            catch(IOException expected) {}
        }
    }
}
