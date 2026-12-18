/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.backup;
import java.io.*;
import java.util.*;
import org.json.JSONObject;

/** Compatibility across the verified, contiguous backup schemas. */
final class BackupDefaultsMigration {
    private static final int FIRST_COMPATIBLE_VERSION = 208021335;
    // A build number is not a schema. Bump this only for incompatible defaults changes.
    static final int FORMAT = 1;

    private BackupDefaultsMigration(){}
    static void validate(JSONObject metadata,int target)throws Exception{
        int source=metadata.getInt("sourceVersionCode"),schema=metadata.getInt("defaultsSchema");
        if (!(metadata.get("sourceVersionCode") instanceof Integer)
                || !(metadata.get("defaultsSchema") instanceof Integer)
                || (metadata.has("defaultsFormat") && !Integer.valueOf(FORMAT).equals(metadata.get("defaultsFormat")))
                || source != schema || source > target || source < FIRST_COMPATIBLE_VERSION)
            throw new IOException("Для этой версии копии ещё нет миграции; рабочие данные не изменены");
        BackupPreferencesXml.decode(metadata.getJSONArray("declaredMainDefaults"));
    }
    static void materialize(File snapshot,String packageName,JSONObject metadata,int target)throws Exception{
        validate(metadata,target);
        if(metadata.getInt("defaultsSchema")==target)return;
        // Schema-compatible keys keep the old effective default, even when the old XML omitted
        // it. Explicit values and unknown user keys always win. New target-only keys stay absent.
        Map<String,Object> defaults=BackupPreferencesXml.decode(metadata.getJSONArray("declaredMainDefaults"));
        File file=BackupFiles.child(snapshot,"de_prefs/"+packageName+"_preferences.xml");
        Map<String,Object> values=new LinkedHashMap<>(defaults);
        if(file.isFile())values.putAll(BackupPreferencesXml.read(file));
        BackupPreferencesXml.write(file,values);
        File backup=new File(file.getPath()+".bak");
        if(backup.isFile())throw new IOException("Не завершено восстановление файла настроек в исходной копии");
    }
}
