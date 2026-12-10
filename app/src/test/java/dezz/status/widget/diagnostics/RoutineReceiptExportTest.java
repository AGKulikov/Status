/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

import android.app.Application;
import android.content.Context;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipFile;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class RoutineReceiptExportTest {
    @Test public void exportFlushesPendingReceiptsAndReportsTheirMeaning() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        DiagnosticJournal.initialize(context, false);
        assertTrue(DiagnosticJournal.awaitPendingWrites());
        DiagnosticJournal.clear();
        DiagnosticJournal.initialize(context, true);
        String receipt = "service:BROADCAST_RECEIVED {\"receiver\":\"dezz.status.widget.launcher.MediaInfoBroadcastReceiver\",\"action\":\"plus.monjaro.MEDIA_INFO_UPDATE\"}";
        try {
            DiagnosticJournal.recordEarly(DiagnosticJournal.Level.INFO, "lifecycle", receipt);
            DiagnosticJournal.recordEarly(DiagnosticJournal.Level.INFO, "lifecycle", receipt);
            DiagnosticJournal.recordEarly(DiagnosticJournal.Level.INFO, "lifecycle", receipt);
            assertTrue(DiagnosticJournal.queueState().contains("receipt_pending=2"));
            File bundle = DiagnosticBundle.create(context);
            assertNotNull(bundle);
            try (ZipFile zip = new ZipFile(bundle)) {
                String journal = read(zip, "journal.log");
                assertEquals(1, journal.split("service:BROADCAST_RECEIVED", -1).length - 1);
                assertTrue(journal, journal.contains("family=media_info, repeat_count=2"));
                assertTrue(journal, journal.contains("payload_equality=unknown"));
                assertTrue(journal, journal.contains("first_record_counted=false"));
                JSONObject manifest = new JSONObject(read(zip, "manifest.json"));
                assertTrue(manifest.getBoolean("main_flush_complete"));
                assertTrue(manifest.getString("journal_writer").contains("receipt_pending=0"));
                assertTrue(read(zip, "README.txt").contains("repeat_count excludes it"));
            } finally { bundle.delete(); }
        } finally {
            DiagnosticJournal.setEnabled(context, false);
            assertTrue(DiagnosticJournal.awaitPendingWrites());
            DiagnosticJournal.clear();
        }
    }

    private static String read(ZipFile zip, String name) throws Exception {
        try (java.io.InputStream input = zip.getInputStream(zip.getEntry(name))) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
