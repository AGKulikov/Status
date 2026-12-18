/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.backup;

import android.content.Context;
import org.json.JSONObject;
import java.io.*;

/** A validated, private, encrypted export. The caller must close it after streaming. */
public final class HelperBackupExport implements AutoCloseable {
    public final File archive;
    public final String sha256;
    private HelperBackupExport(File archive) throws IOException {
        this.archive = archive;
        sha256 = BackupFiles.sha256(archive);
    }

    public static String validateDay(String text) throws IOException {
        if (text == null || !text.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) throw new IOException("Invalid day");
        try { return java.time.LocalDate.parse(text).toString(); }
        catch (RuntimeException invalid) { throw new IOException("Invalid day"); }
    }

    public static void discardStaging(Context context) throws IOException {
        BackupFiles.removeTree(new File(context.getCacheDir(), "helper-daily"));
    }

    // Invoked by the serialized Files transport, never the main thread.
    public static HelperBackupExport create(Context context, String day, char[] password) throws Exception {
        File work = new File(context.getCacheDir(), "helper-daily");
        BackupFiles.removeTree(work); // clean up any interrupted export, including plaintext staging
        BackupFiles.directory(work);
        File snapshot = new File(work,"snapshot"), check = new File(work,"verify");
        File archive = new File(work,"settings.natrobackup");
        boolean success = false;
        try {
            BackupStorage storage = new BackupStorage(context);
            JSONObject metadata = storage.captureDaily(snapshot,day);
            storage.validate(snapshot,metadata);
            long total = 0;
            for (File file : BackupFiles.inventory(snapshot).values()) total += file.length();
            if (work.getUsableSpace() < 2 * total + 32L * 1024 * 1024)
                throw new IOException("Не хватает места для проверки копии");
            try (FileOutputStream out = new FileOutputStream(archive)) {
                BackupArchive.write(snapshot,metadata,password,out);
            }
            BackupFiles.removeTree(snapshot);
            try (FileInputStream input = new FileInputStream(archive)) {
                JSONObject verified = BackupArchive.read(input,password,check);
                if (!BackupStorage.isDaily(verified) || !day.equals(verified.getString("helperDay")))
                    throw new IOException("Неподходящая копия");
                storage.validate(new File(check,"data"),verified);
            }
            BackupFiles.removeTree(check);
            HelperBackupExport result = new HelperBackupExport(archive);
            success = true;
            return result;
        } finally {
            if (!success) BackupFiles.removeTree(work);
        }
    }
    @Override public void close() throws IOException { BackupFiles.removeTree(archive.getParentFile()); }
}
