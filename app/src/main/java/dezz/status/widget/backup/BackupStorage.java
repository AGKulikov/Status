/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.backup;

import android.content.Context;
import android.net.Uri;
import android.os.Environment;
import android.provider.Settings;
import dezz.status.widget.BuildConfig;
import dezz.status.widget.PortableBackupSecrets;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.json.*;

/** Enumerates whole namespaces, not an export key allowlist. No running renderer/controller is constructed. */
public final class BackupStorage {
    private static final String PORTABLE="portable-secrets.json";
    private static final String APNS="ce_no_backup/live_activity_apns_p8_v1.bin";
    private final Context context;
    private final Map<String,File> roots=new LinkedHashMap<>();
    private final Map<String,Set<String>> excluded=new LinkedHashMap<>();
    public BackupStorage(Context context) {
        this.context=context.getApplicationContext();
        if(this.context.isDeviceProtectedStorage())throw new IllegalStateException("The application default must remain credential-protected");
        addContext("ce",context.getApplicationContext());
        addContext("de",context.createDeviceProtectedStorageContext());
        excluded.put("ce_no_backup",new HashSet<>(Arrays.asList("qnx-ssh","natro-renewal")));
        excluded.put("de_no_backup",new HashSet<>(Collections.singletonList("natro-backup")));
        File[] external=context.getExternalFilesDirs(null);
        for(int index=0;index<external.length;index++)if(external[index]!=null)roots.put("external_"+index,external[index]);
        roots.put("shared_ancs",new File(Environment.getExternalStorageDirectory(),"StatusWidget/ANCS-icons"));
    }
    private void addContext(String name,Context storage) {
        roots.put(name+"_prefs",new File(storage.getDataDir(),"shared_prefs"));
        roots.put(name+"_files",storage.getFilesDir());
        roots.put(name+"_no_backup",storage.getNoBackupFilesDir());
        roots.put(name+"_databases",new File(storage.getDataDir(),"databases"));
    }
    // Android package/component states and permission revocations live outside the archive.
    // They can change even on a device whose ANDROID_ID has not changed.
    private Set<String> localRecords() {
        String tracked=context.getPackageName()+"_apps_to_hide.xml";
        String self="natro_service_mode_self.xml";
        Set<String> names=new HashSet<>(Arrays.asList(tracked,
                "natro_service_mode_original.xml",self,"natro_lan_trust_v1.xml"));
        // A third-party package can still be hidden while the user is restoring inside
        // Natro. Its recovery PIN belongs to the live journal until service mode exits.
        // Read DE on disk, including Android's last committed .bak, across processes.
        if(needsServiceExit(tracked,self))names.add(context.getPackageName()+"_pin.xml");
        return names;
    }
    private boolean needsServiceExit(String tracked,String self) {
        try {
            File hidden=localPreference("de_prefs",tracked);
            if(hidden.isFile()&&!BackupPreferencesXml.read(hidden).isEmpty())return true;
            File entries=localPreference("de_prefs",self);
            return entries.isFile()&&BackupPreferencesXml.read(entries).containsKey("recorded");
        } catch(Exception unreadable) {
            // Never replace a possible exit credential when the journal cannot be read.
            return true;
        }
    }
    public BackupTransaction transaction() {
        return new BackupTransaction(new File(BackupMaintenance.control(context),"restore"),roots,excluded,null)
                .preserveLocalRecords(localRecords()).withParticipant(new NavigatorBackup(context));
    }
    public String installation()throws Exception {
        String androidId=Settings.Secure.getString(context.getContentResolver(),Settings.Secure.ANDROID_ID);
        if(androidId==null||androidId.isEmpty())throw new IOException("Cannot identify backup device");
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        byte[] value=digest.digest((context.getPackageName()+":"+androidId).getBytes(StandardCharsets.UTF_8));
        StringBuilder text=new StringBuilder();for(byte b:value)text.append(String.format(Locale.ROOT,"%02x",b&255));return text.toString();
    }

    public JSONObject capture(File snapshot)throws Exception {
        transaction().snapshot(snapshot);
        return describe(snapshot,false);
    }

    static boolean isDaily(JSONObject metadata) {
        return BackupArchive.SETTINGS_SCOPE.equals(metadata.optString("scope"));
    }

    // The inverse of an export list. All future keys, files and preference namespaces
    // participate by default. A restored settings archive must preserve skipped data too.
    private Map<String,Set<String>> dailyExclusions() {
        Map<String,Set<String>> policy=new LinkedHashMap<>();
        for(String root:roots.keySet()) {
            if(root.endsWith("_files"))policy.put(root,new HashSet<>(Arrays.asList(
                    "diagnostics","Natro-Incoming","navigation_graphics","restored-history",
                    "hud-runtime-status-v1.txt","hud-runtime-status-v1.txt.bak","hud-runtime-status-v1.txt.new",
                    "launcher_media_broadcast_artwork.png","launcher_media_broadcast_artwork.png.tmp")));
            if(root.startsWith("external_"))policy.put(root,Collections.singleton(Environment.DIRECTORY_DOWNLOADS+"/Natro-Incoming"));
            if(root.endsWith("_prefs"))policy.put(root,new HashSet<>(Arrays.asList(
                    "natro_lan_trust_v1.xml","natro_lan_trust_v1.xml.bak")));
        }
        return policy;
    }

    public BackupTransaction restoreTransaction(JSONObject metadata)throws Exception {
        transaction().verifyVolumes(metadata);
        return transaction().forRestore(metadata.getJSONArray("namespaces"),
                isDaily(metadata)?dailyExclusions():Collections.emptyMap());
    }

    JSONObject captureDaily(File snapshot,String day)throws Exception {
        JSONObject navigator=new NavigatorBackup(context).dailySnapshot();
        dezz.status.widget.phone.AncsCatalogWrites.flushBeforeSnapshot();
        transaction().forSnapshot(dailyExclusions()).liveSnapshot(snapshot,
                () -> BackupMaintenance.freezeForSnapshot(context));
        return describe(snapshot,true).put("navigator",navigator).put("helperDay",day);
    }

    private JSONObject describe(File snapshot,boolean daily)throws Exception {
        JSONObject metadata=new JSONObject().put("package",context.getPackageName()).put("sourceVersion",BuildConfig.VERSION_NAME)
                .put("sourceVersionCode",BuildConfig.VERSION_CODE).put("installation",installation())
                .put("createdAt",System.currentTimeMillis()).put("defaultsSchema",BuildConfig.VERSION_CODE)
                .put("defaultsFormat",BackupDefaultsMigration.FORMAT)
                .put("consistency",daily?"live-flushed-and-verified":"processes-flushed-and-stopped");
        if(daily)metadata.put("scope",BackupArchive.SETTINGS_SCOPE);
        metadata.put("externalSystemFiles",BackupExternalState.capture(snapshot));
        JSONArray namespaces=new JSONArray();for(String root:roots.keySet())namespaces.put(root);
        metadata.put("namespaces",namespaces).put("removableRoots",transaction().removableRoots());
        metadata.put("declaredMainDefaults",BackupPreferencesXml.encode(dezz.status.widget.PortableBackupDefaults.capture(context)));
        // Android SharedPreferences gives the last completed .bak generation priority.
        // Work only on the isolated snapshot, never touch a live writer's recovery file.
        resolvePreferenceBackups(snapshot);
        JSONObject secrets=new JSONObject();JSONArray records=new JSONArray();JSONObject semantics=new JSONObject();
        for(Map.Entry<String,File> file:BackupFiles.inventory(snapshot).entrySet()) {
            String path=file.getKey();
            if(isPreferences(path)) {
                Map<String,Object> values=BackupPreferencesXml.read(file.getValue());
                metadata.put("preferences:"+path,BackupPreferencesXml.encode(values));
                for(Map.Entry<String,Object> value:values.entrySet())if(value.getValue() instanceof String) {
                    BackupDocuments.validate(value.getKey(),(String)value.getValue());
                    if(documentKey(value.getKey(),(String)value.getValue()))semantics.put(path+":"+value.getKey(),BackupDocumentDecoders.inspect(value.getKey(),(String)value.getValue()));
                }
                for(Map.Entry<String,Object> entry:values.entrySet()) {
                    if(entry.getValue() instanceof String&&((String)entry.getValue()).startsWith("v1:")) {
                        records.put(new JSONObject().put("path",path).put("key",entry.getKey())
                                .put("value",PortableBackupSecrets.unwrapPreference(context,(String)entry.getValue())));
                    }
                }
            }
            if(path.equals(APNS)) {
                byte[] key=PortableBackupSecrets.unwrapApns(BackupFiles.read(file.getValue(),32768));
                try {secrets.put("apns",new JSONObject().put("path",path).put("value",Base64.getEncoder().encodeToString(key)));}
                finally {Arrays.fill(key,(byte)0);}
            }
        }
        secrets.put("preferences",records);
        BackupFiles.atomicWrite(new File(snapshot,PORTABLE),secrets.toString().getBytes(StandardCharsets.UTF_8));
        metadata.put("resourcesFormat",2).put("resources",captureUriResources(snapshot));
        metadata.put("documentSemantics",semantics);
        return metadata;
    }

    private JSONArray captureUriResources(File snapshot)throws Exception {
        Set<String> uris=resourceReferences(snapshot,Collections.emptyMap());
        JSONArray resources=new JSONArray();int index=0;
        for(String uri:uris) {
            File target=BackupFiles.child(snapshot,"resources/uri-"+(index++)+".bin");BackupFiles.directory(target.getParentFile());
            try(InputStream input=context.getContentResolver().openInputStream(Uri.parse(uri));FileOutputStream output=new FileOutputStream(target)) {
                if(input==null)throw new IOException("Пользовательский ресурс недоступен: копия неполная");
                BackupFiles.copy(input,output,BackupFiles.MAX_FILE_BYTES);output.getFD().sync();
            }
            resources.put(new JSONObject().put("uri",uri).put("path","resources/"+target.getName()).put("sha256",BackupFiles.sha256(target)));
        }
        return resources;
    }
    private static void resolvePreferenceBackups(File snapshot)throws Exception {
        for(Map.Entry<String,File> entry:BackupFiles.inventory(snapshot).entrySet()) {
            String path=entry.getKey();
            if(!isPreferences(path)||!path.endsWith(".xml.bak"))continue;
            File retained=entry.getValue();
            BackupPreferencesXml.read(retained);
            File main=BackupFiles.child(snapshot,path.substring(0,path.length()-4));
            BackupFiles.atomicCopy(retained,main);
            BackupFiles.delete(retained);
        }
    }

    private static boolean managedJson(String path) {
        // A transferred JSON attachment is opaque user data, never a settings document.
        return (path.startsWith("ce_files/")||path.startsWith("de_files/"))
                &&path.toLowerCase(Locale.ROOT).endsWith(".json")
                &&!path.contains("/Natro-Incoming/")&&!path.contains("/diagnostics/")
                &&!path.contains("/restored-history/")&&!path.contains("/restored-device-records/");
    }

    private static String uriValue(String key,String text,Set<String> found,Map<String,String> replacements,
                                   int nesting)throws IOException {
        String lower=key.toLowerCase(Locale.ROOT);
        if((lower.endsWith("uri")||lower.endsWith("uris"))&&(text.startsWith("content://")||text.startsWith("file://"))) {
            found.add(text);
            return replacements.getOrDefault(text,text);
        }
        String trimmed=text.trim();
        if(!((trimmed.startsWith("{")&&trimmed.endsWith("}"))||(trimmed.startsWith("[")&&trimmed.endsWith("]"))))
            return text;
        // Presets contain serialized maps of preferences, some of which are themselves JSON.
        // Ordinary captions may start with brackets and are not declared JSON documents.
        if(!documentKey(key,text)) {
            try { BackupJson.validate(text); } catch(IOException plainText) { return text; }
        }
        if(nesting>=8)throw new IOException("Слишком много вложенных документов настройки");
        return BackupJson.mapStrings(text,(field,value)->uriValue(field,value,found,replacements,nesting+1));
    }

    private static Set<String> resourceReferences(File snapshot,Map<String,String> replacements)throws Exception {
        Set<String> found=new LinkedHashSet<>();
        for(Map.Entry<String,File> file:BackupFiles.inventory(snapshot).entrySet()) {
            if(isPreferences(file.getKey())) {
                Map<String,Object> values=BackupPreferencesXml.read(file.getValue());
                boolean changed=false;
                for(Map.Entry<String,Object> entry:values.entrySet()) {
                    Object before=entry.getValue(),after=before;
                    if(before instanceof String)after=uriValue(entry.getKey(),(String)before,found,replacements,0);
                    else if(before instanceof Set) {
                        Set<String> updated=new LinkedHashSet<>();
                        for(Object item:(Set<?>)before)
                            if(!updated.add(uriValue(entry.getKey(),(String)item,found,replacements,0)))
                                throw new IOException("Совпали ссылки на разные ресурсы");
                        after=updated;
                    }
                    if(!before.equals(after)){entry.setValue(after);changed=true;}
                }
                if(changed)BackupPreferencesXml.write(file.getValue(),values);
            } else if(managedJson(file.getKey())) {
                String text=new String(BackupFiles.read(file.getValue(),16*1024*1024),StandardCharsets.UTF_8);
                String updated=BackupJson.mapStrings(text,(key,value)->uriValue(key,value,found,replacements,0));
                if(!text.equals(updated))BackupFiles.atomicWrite(file.getValue(),updated.getBytes(StandardCharsets.UTF_8));
            }
        }
        return found;
    }

    public void validate(File snapshot,JSONObject metadata)throws Exception {
        checkedMigrations(snapshot,metadata);
    }

    /** Dry-run validation returns only the documents whose historical defaults need materializing. */
    private Map<File,Map<String,Object>> checkedMigrations(File snapshot,JSONObject metadata)throws Exception {
        Map<File,Map<String,Object>> migrated=new LinkedHashMap<>();
        if(!context.getPackageName().equals(metadata.getString("package")))throw new IOException("Копия другого приложения");
        BackupDefaultsMigration.validate(metadata,BuildConfig.VERSION_CODE);
        transaction().verifyVolumes(metadata);
        if (isDaily(metadata)) HelperBackupExport.validateDay(metadata.getString("helperDay"));
        if(metadata.has("externalSystemFiles"))BackupExternalState.validate(snapshot,metadata.getJSONArray("externalSystemFiles"));
        else if(metadata.getInt("sourceVersionCode")>=208021337)throw new IOException("В копии отсутствует отчёт о системных оригиналах");
        JSONObject navigator=metadata.getJSONObject("navigator");
        if(navigator.getBoolean("installed"))BackupPreferencesXml.decode(navigator.getJSONArray("values"));
        Set<String> names=new HashSet<>();JSONArray namespaces=metadata.getJSONArray("namespaces");
        for(int index=0;index<namespaces.length();index++) {
            Object item=namespaces.get(index);
            if(!(item instanceof String)||!names.add((String)item))throw new IOException("Invalid or duplicate namespace");
        }
        for(String name:roots.keySet())
            if(!name.startsWith("external_")&&!names.contains(name))throw new IOException("В копии нет хранилища: "+name);
        for(String name:names)
            if(!roots.containsKey(name)&&!name.matches("external_[0-9]+"))throw new IOException("Неизвестное хранилище: "+name);
        boolean upgrade=metadata.getInt("sourceVersionCode")!=BuildConfig.VERSION_CODE;
        Map<String,File> files=BackupFiles.inventory(snapshot);
        Set<String> credentials=new HashSet<>(),resourcePaths=new HashSet<>();
        for(Map.Entry<String,File> file:files.entrySet()) {
            String path=file.getKey();
            if(path.equals(PORTABLE))continue;
            if(path.startsWith("resources/")){resourcePaths.add(path);continue;}
            int slash=path.indexOf('/');
            if(slash<1||!names.contains(path.substring(0,slash)))throw new IOException("Unknown stored namespace");
            if(!roots.containsKey(path.substring(0,slash)))throw new IOException("Подключите хранилище копии: "+path.substring(0,slash));
            if(isPreferences(path)) {
                Map<String,Object> values=BackupPreferencesXml.read(file.getValue());
                if(!values.equals(BackupPreferencesXml.decode(metadata.getJSONArray("preferences:"+path))))
                    throw new IOException("Typed preference read-back differs");
                for(Map.Entry<String,Object> value:values.entrySet())if(value.getValue() instanceof String) {
                    String key=value.getKey(),raw=(String)value.getValue();
                    if(raw.startsWith("v1:"))credentials.add(path+":"+key);
                    BackupDocuments.validate(key,raw);
                    if(documentKey(key,raw)) {
                        JSONObject expected=metadata.getJSONObject("documentSemantics").getJSONObject(path+":"+key);
                        String checked=BackupDocumentDecoders.checkedDocument(key,raw,expected,upgrade);
                        if(!raw.equals(checked)) {
                            value.setValue(checked);
                            migrated.put(file.getValue(),values);
                        }
                    }
                }
            } else if(managedJson(path)) {
                BackupJson.validate(new String(BackupFiles.read(file.getValue(),16*1024*1024),StandardCharsets.UTF_8));
            }
        }
        Iterator<String> properties=metadata.keys();
        while(properties.hasNext()) {
            String property=properties.next();
            if(property.startsWith("preferences:")&&!files.containsKey(property.substring("preferences:".length())))
                throw new IOException("В копии отсутствует файл настроек");
        }
        String rawSecrets=new String(BackupFiles.read(new File(snapshot,PORTABLE),16*1024*1024),StandardCharsets.UTF_8);
        BackupJson.validate(rawSecrets);
        JSONObject secrets=new JSONObject(rawSecrets);
        JSONArray entries=secrets.getJSONArray("preferences");
        for(int i=0;i<entries.length();i++) {
            JSONObject entry=entries.getJSONObject(i);
            String path=entry.getString("path");
            if(!isPreferences(path)||!credentials.remove(path+":"+entry.getString("key"))
                    ||!(entry.get("value") instanceof String)||entry.getString("value").isEmpty())
                throw new IOException("Лишний или повреждённый секрет настройки");
        }
        if(!credentials.isEmpty())throw new IOException("Отсутствует переносимый секрет настройки");
        if(files.containsKey(APNS)!=secrets.has("apns")
                ||(secrets.has("apns")&&!APNS.equals(secrets.getJSONObject("apns").getString("path"))))
            throw new IOException("Неполная копия ключа APNs");
        JSONArray resources=metadata.getJSONArray("resources");
        Set<String> references=new HashSet<>();
        for(int index=0;index<resources.length();index++) {
            JSONObject resource=resources.getJSONObject(index);
            String path=resource.getString("path");
            if(!resourcePaths.remove(path)||!references.add(resource.getString("uri"))
                    ||!BackupFiles.sha256(files.get(path)).equals(resource.getString("sha256")))
                throw new IOException("Пользовательский ресурс отсутствует или повреждён");
        }
        if(!resourcePaths.isEmpty())throw new IOException("Лишний ресурс в копии");
        if(metadata.has("resourcesFormat")&&(!Integer.valueOf(2).equals(metadata.get("resourcesFormat"))
                ||!references.equals(resourceReferences(snapshot,Collections.emptyMap()))))
            throw new IOException("Ресурсы копии не совпадают со ссылками в настройках");
        return migrated;
    }

    /** Transforms only isolated files. Current prefs, credentials and UI remain untouched until apply. */
    public void prepareRestore(File snapshot,JSONObject metadata)throws Exception {
        Map<File,Map<String,Object>> migrated=checkedMigrations(snapshot,metadata);
        for(Map.Entry<File,Map<String,Object>> change:migrated.entrySet())
            BackupPreferencesXml.write(change.getKey(),change.getValue());
        JSONObject secrets=new JSONObject(new String(BackupFiles.read(new File(snapshot,PORTABLE),16*1024*1024),StandardCharsets.UTF_8));
        JSONArray entries=secrets.getJSONArray("preferences");
        for(int index=0;index<entries.length();index++) {
            JSONObject entry=entries.getJSONObject(index);File file=BackupFiles.child(snapshot,entry.getString("path"));
            if(!isPreferences(entry.getString("path")))throw new IOException("Secret targets an invalid source");
            Map<String,Object> values=BackupPreferencesXml.read(file);
            if(!values.containsKey(entry.getString("key")))throw new IOException("Secret has no matching setting");
            String plain=entry.getString("value"),wrapped=PortableBackupSecrets.wrapPreference(context,plain);
            if(!plain.equals(PortableBackupSecrets.unwrapPreference(context,wrapped)))throw new IOException("Ошибка проверки секрета");
            values.put(entry.getString("key"),wrapped);
            BackupPreferencesXml.write(file,values);
        }
        if(secrets.has("apns")) {
            JSONObject apns=secrets.getJSONObject("apns");byte[] plain=Base64.getDecoder().decode(apns.getString("value"));
            byte[] verify=null;
            try {
                byte[] wrapped=PortableBackupSecrets.wrapApns(plain);
                verify=PortableBackupSecrets.unwrapApns(wrapped);
                if(!MessageDigest.isEqual(plain,verify))throw new IOException("Ошибка проверки ключа APNs");
                BackupFiles.atomicWrite(BackupFiles.child(snapshot,APNS),wrapped);
            } finally {
                Arrays.fill(plain,(byte)0);
                if(verify!=null)Arrays.fill(verify,(byte)0);
            }
        }
        resolvePreferenceBackups(snapshot);
        BackupDefaultsMigration.materialize(snapshot,context.getPackageName(),metadata,BuildConfig.VERSION_CODE);
        JSONArray resources=metadata.getJSONArray("resources");Map<String,String> replacements=new LinkedHashMap<>();
        Set<String> assigned=new HashSet<>();
        for(int index=0;index<resources.length();index++) {
            JSONObject resource=resources.getJSONObject(index);String name=resource.getString("sha256")+".bin";
            if(!assigned.add(name))name=resource.getString("sha256")+"-"+index+".bin";
            File file=BackupFiles.child(snapshot,"ce_files/backup-resources/"+name);
            BackupFiles.atomicCopy(BackupFiles.child(snapshot,resource.getString("path")),file);
            replacements.put(resource.getString("uri"),Uri.fromFile(new File(context.getApplicationContext().getFilesDir(),"backup-resources/"+name)).toString());
        }
        if(!replacements.isEmpty())resourceReferences(snapshot,replacements);
        preserveLocalOwnership(snapshot,metadata);
        BackupFiles.delete(new File(snapshot,PORTABLE));BackupFiles.removeTree(new File(snapshot,"resources"));
        Set<String> runtimeStores=new HashSet<>(Arrays.asList("launcher_navigation.xml","launcher_media_broadcast_v1.xml",
                "vehicle_external_state.xml","startup_work_state.xml","phone_package_replace_recovery.xml","hud_fallback_startup_lane.xml",
                context.getPackageName()+"_phone_telemetry.xml",context.getPackageName()+"_automation_state_v1.xml"));
        for(Map.Entry<String,File> entry:BackupFiles.inventory(snapshot).entrySet())if(isPreferences(entry.getKey())) {
            String name=entry.getValue().getName();String canonical=name.endsWith(".bak")?name.substring(0,name.length()-4):name;
            if(runtimeStores.contains(canonical)) {
                if(!isDaily(metadata))BackupFiles.atomicCopy(entry.getValue(),BackupFiles.child(snapshot,"ce_files/restored-history/"+entry.getKey()));
                BackupFiles.delete(entry.getValue());
            }
        }
        // A recorder session and a prior auto-resume attempt are historical, never commands to replay.
        BackupFiles.delete(BackupFiles.child(snapshot,"ce_files/diagnostics/recorder-active.json"));
        for(String namespace:new String[]{"ce_prefs","de_prefs"}) {
            File resume=BackupFiles.child(snapshot,namespace+"/launcher_media_auto_resume_state.xml");
            if(resume.isFile())BackupPreferencesXml.write(resume,Collections.emptyMap());
            BackupFiles.delete(new File(resume.getPath()+".bak"));
            File panel=BackupFiles.child(snapshot,namespace+"/instrument_panel.xml");
            if(panel.isFile()){Map<String,Object> state=BackupPreferencesXml.read(panel);
                state.keySet().removeAll(Arrays.asList("launch_token","launch_token_expires_at","launchToken","launchTokenExpiresAt"));
                BackupPreferencesXml.write(panel,state);BackupFiles.delete(new File(panel.getPath()+".bak"));}
        }
    }
    private void preserveLocalOwnership(File snapshot,JSONObject metadata)throws Exception {
        String source=metadata.getString("installation");
        if(!source.matches("[a-f0-9]{64}"))throw new IOException("Invalid source installation");
        Set<String> boundStores=localRecords();
        Set<String> identityKeys=new HashSet<>(Arrays.asList(
                "phoneDeviceAddress","phoneAncsDeviceAddress","phoneBleExperimentalRouteBEnabled","sprutClientId",
                "phoneBleV2SwitchSnapshot","phoneBleV2HelperInstallationId","phoneBleV2AndroidInstallationId",
                "phoneBleV2EnrollmentRecord","phoneBleV2EnrollmentPendingRecord",
                "systemUiHideStockContentGlobally","systemUiOwnedHiddenSlots",
                "systemUiPendingActive","systemUiPendingEnabled","systemUiPendingRollbackNull","systemUiPendingRollbackRaw",
                "systemUiPendingDesiredNull","systemUiPendingDesiredRaw","systemUiPendingOwnedSlots",
                "launcherSystemStatusBarOriginalPolicy"));
        boolean different=!installation().equals(source);
        if(different)boundStores.add(context.getPackageName()+"_screen_reservation_state_v1.xml");
        if(isDaily(metadata))boundStores.remove("natro_lan_trust_v1.xml");
        for(String owner:new String[]{"ce_prefs","de_prefs"}) {
            // An old archive need not have a trust file. Never erase a new local grant or
            // reactivate a revoked peer, even when ANDROID_ID survived a reinstall.
            for(String name:boundStores) {
                File imported=BackupFiles.child(snapshot,owner+"/"+name);
                File local=localPreference(owner,name);
                if(imported.isFile()&&different)
                    BackupFiles.atomicCopy(imported,BackupFiles.child(snapshot,"ce_files/restored-device-records/"+source+"/"+owner+"/"+name));
                if(local.isFile())BackupFiles.atomicCopy(local,imported);
                else BackupFiles.delete(imported);
            }
            if(!different)continue;
            String name=context.getPackageName()+"_preferences.xml";
            File imported=BackupFiles.child(snapshot,owner+"/"+name),local=localPreference(owner,name);
            Map<String,Object> values=imported.isFile()?BackupPreferencesXml.read(imported):new LinkedHashMap<>();
            Map<String,Object> current=local.isFile()?BackupPreferencesXml.read(local):Collections.emptyMap();
            Map<String,Object> original=new LinkedHashMap<>();
            for(String key:identityKeys) {
                if(values.containsKey(key))original.put(key,values.get(key));
                if(current.containsKey(key))values.put(key,current.get(key));else values.remove(key);
            }
            if(!original.isEmpty())BackupPreferencesXml.write(BackupFiles.child(snapshot,
                    "ce_files/restored-device-records/"+source+"/"+owner+"/identities.xml"),original);
            if(imported.isFile()||!values.isEmpty())BackupPreferencesXml.write(imported,values);
        }
    }

    private File localPreference(String owner,String name)throws IOException {
        File previous=BackupFiles.child(roots.get(owner),name+".bak");
        return previous.isFile()?previous:BackupFiles.child(roots.get(owner),name);
    }

    private static boolean documentKey(String key,String value) {return key.contains("Json")||value.trim().startsWith("{\"schema\"")||value.contains("\"presetId\"");}
    private static boolean isPreferences(String path) {
        return (path.startsWith("ce_prefs/")||path.startsWith("de_prefs/"))&&(path.endsWith(".xml")||path.endsWith(".xml.bak"));
    }
}
