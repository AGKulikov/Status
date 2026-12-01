package dezz.status.widget.phone;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.Test;
import static org.junit.Assert.*;

public final class PhoneJournalBackgroundContractTest {
    private String source() throws Exception {
        String relative="app/src/main/java/dezz/status/widget/PhoneConnectorSettingsActivity.java";
        Path p=Paths.get(relative);if(!Files.exists(p))p=Paths.get("..").resolve(relative);
        return new String(Files.readAllBytes(p),StandardCharsets.UTF_8);
    }
    @Test public void refreshDiskReadIsInWorkerBeforeMainResultDelivery() throws Exception {
        String s=source();s=s.substring(s.indexOf("private void requestConnectionJournalRefresh()"),s.indexOf("private void renderConnectionJournal("));
        assertTrue(s.indexOf("journalWorker.execute(")<s.indexOf("PhoneConnectionJournal.tailText(500)"));
        assertTrue(s.indexOf("PhoneConnectionJournal.tailText(500)")<s.indexOf("diagnosticsHandler.post("));
        assertTrue(s.contains("journalUi.finishRead(ticket, loaded != null)"));
        assertFalse(s.contains("connectionJournal.setText("));
    }
    @Test public void exportReadsCountersAfterDataAndDoesNotStartActivitiesOnWorker() throws Exception {
        String s=source();String prepare=s.substring(s.indexOf("private JournalExport prepareConnectionJournalExport()"),s.indexOf("private File createConnectionJournalShareFile("));
        assertTrue(prepare.indexOf("tailText(1_600)")<prepare.indexOf("incidentText()"));
        assertTrue(prepare.indexOf("incidentText()")<prepare.indexOf("writerState()"));
        assertTrue(prepare.contains("FileProvider.getUriForFile("));assertTrue(prepare.contains("ClipData.newUri("));
        assertFalse(prepare.contains("startActivity("));assertFalse(prepare.contains("Toast.makeText("));
        String dispatch=s.substring(s.indexOf("private void exportConnectionJournal()"),s.indexOf("private static final class JournalExport"));
        assertTrue(dispatch.indexOf("journalWorker.execute(")<dispatch.indexOf("prepareConnectionJournalExport()"));
        assertTrue(dispatch.indexOf("diagnosticsHandler.post(")<dispatch.indexOf("startActivity("));
    }
}
