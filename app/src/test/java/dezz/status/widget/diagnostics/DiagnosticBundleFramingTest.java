/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

import android.app.Application;
import android.content.Context;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.zip.ZipFile;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class DiagnosticBundleFramingTest {
    @Test public void phoneQualityCountersDescribeThisExportNotThePreviousOne() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        DiagnosticJournal.initializeEarly(context);
        DiagnosticJournal.initialize(context, false);
        dezz.status.widget.phone.PhoneConnectionJournal.initialize(context);
        java.lang.reflect.Field writer = dezz.status.widget.phone.PhoneConnectionJournal.class.getDeclaredField("WRITER");
        writer.setAccessible(true);
        ((java.util.concurrent.ExecutorService) writer.get(null)).submit(() -> {}).get(2, java.util.concurrent.TimeUnit.SECONDS);
        File source = new File(context.getFilesDir(), "diagnostics/phone-connection.log");
        source.getParentFile().mkdirs();
        Files.write(source.toPath(), "unparseable-complete-record\n".getBytes(StandardCharsets.UTF_8));
        // Simulate a file carried from the previous process, rather than an intentionally
        // cleared history which correctly excludes disk evidence in the current process.
        java.lang.reflect.Field cleared = dezz.status.widget.phone.PhoneConnectionJournal.class.getDeclaredField("historyClearedInProcess");
        cleared.setAccessible(true); cleared.setBoolean(null, false);
        long before = counter(dezz.status.widget.phone.PhoneConnectionJournal.writerState(), "merge_malformed_records_observed");
        File bundle = DiagnosticBundle.create(context);
        assertNotNull(bundle);
        try (ZipFile zip = new ZipFile(bundle)) {
            JSONObject manifest = new JSONObject(read(zip, "manifest.json"));
            long reported = counter(manifest.getString("phone_writer"), "merge_malformed_records_observed");
            assertTrue(reported > before);
            assertEquals(counter(dezz.status.widget.phone.PhoneConnectionJournal.writerState(),
                    "merge_malformed_records_observed"), reported);
            assertEquals("after_phone_channels; snapshot_not_atomic", manifest.getString("phone_writer_capture_stage"));
            assertTrue(manifest.getLong("phone_writer_elapsed_ms") >= manifest.getLong("elapsed_ms"));
        } finally { bundle.delete(); }
    }

    @Test public void bundleReportsJoinedHeadersWhileRetainingRedactedEvidence() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        DiagnosticJournal.initializeEarly(context);
        DiagnosticJournal.initialize(context, false);
        DiagnosticJournal.clear();
        File directory = new File(context.getFilesDir(), "diagnostics");
        directory.mkdirs();
        String valid = "10\t20\tINFO\tfixture\tsession=one, valid\n";
        String joined = "30\t40\tINFO\tinterrupted50\t60\tWARN\tfixture\tpassword=private-value\n";
        Files.write(new File(directory, "journal-hud.log").toPath(),
                (valid + joined + "70\t80\tINFO\tpartial").getBytes(StandardCharsets.UTF_8));
        File bundle = DiagnosticBundle.create(context);
        assertNotNull(bundle);
        try (ZipFile zip = new ZipFile(bundle)) {
            String text = read(zip, "journal-hud.log");
            assertTrue(text.contains("interrupted50"));
            assertFalse(text.contains("private-value"));
            assertFalse(text.contains("partial"));
            JSONArray channels = new JSONObject(read(zip, "manifest.json")).getJSONArray("channels");
            JSONObject result = null;
            for (int i = 0; i < channels.length(); i++) {
                if (channels.getJSONObject(i).getString("name").equals("journal-hud.log"))
                    result = channels.getJSONObject(i);
            }
            assertNotNull(result);
            assertEquals(1, result.getInt("malformed_complete_lines"));
            assertTrue(result.getBoolean("malformed_lines_preserved_redacted"));
            assertEquals("70\t80\tINFO\tpartial".length(), result.getInt("partial_tail_bytes_skipped"));
            assertEquals(result.getString("sha256"), DiagnosticBundle.digest(text.getBytes(StandardCharsets.UTF_8)));
        } finally { bundle.delete(); DiagnosticJournal.clear(); }
    }

    @Test public void panelHistoryIsSeparateBoundedByComponentAndClearedWithDebugHistory() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        DiagnosticJournal.initializeEarly(context);
        DiagnosticJournal.initialize(context, true);
        DiagnosticJournal.clear();
        DiagnosticJournal.infoAsync("instrument-panel", "requested password=private-value");
        DiagnosticJournal.infoAsync("dim-subscription", "late-wake");
        DiagnosticJournal.infoAsync("instrument-oem", "probe");
        DiagnosticJournal.infoAsync("instrument-tsr", "retry");
        DiagnosticJournal.infoAsync("ancs-lifecycle", "ble-only");
        File bundle = DiagnosticBundle.create(context);
        assertNotNull(bundle);
        try (ZipFile zip = new ZipFile(bundle)) {
            String text = read(zip, "panel.log");
            assertTrue(text.contains("requested") && text.contains("late-wake"));
            assertTrue(text.contains("probe") && text.contains("retry"));
            assertFalse(text.contains("private-value") || text.contains("ble-only"));
            assertTrue(read(zip, "manifest.json").contains(DiagnosticBundle.digest(text.getBytes(StandardCharsets.UTF_8))));
        } finally {
            bundle.delete();
            DiagnosticJournal.clear();
            DiagnosticJournal.setEnabled(context, false);
        }
        assertFalse(new File(context.getFilesDir(), "diagnostics/panel.log").exists());
    }

    private static String read(ZipFile zip, String name) throws Exception {
        try (InputStream input = zip.getInputStream(zip.getEntry(name));
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[2048];
            int length;
            while ((length = input.read(buffer)) >= 0) output.write(buffer, 0, length);
            return output.toString("UTF-8");
        }
    }

    private static long counter(String state, String name) {
        java.util.regex.Matcher match = java.util.regex.Pattern.compile("(?:^|, )" + name + "=(\\d+)").matcher(state);
        assertTrue(state, match.find());
        return Long.parseLong(match.group(1));
    }
}
