package dezz.status.widget.phone;
import org.junit.Test;
import static org.junit.Assert.*;

public final class PhoneJournalUiGateTest {
    @Test public void slowReadsCoalesceAndUnchangedRevisionDoesNotReadAgain(){
        PhoneJournalUiGate gate=new PhoneJournalUiGate();gate.resume();
        PhoneJournalUiGate.Ticket first=gate.beginRead(10);assertNotNull(first);
        assertNull(gate.beginRead(11));assertNull(gate.beginRead(12));
        assertTrue(gate.finishRead(first,true));assertNull(gate.beginRead(10));
        assertNotNull(gate.beginRead(12));
    }
    @Test public void clearCannotBeOverwrittenByReadStartedBeforeIt(){
        PhoneJournalUiGate gate=new PhoneJournalUiGate();gate.resume();
        PhoneJournalUiGate.Ticket old=gate.beginRead(10);gate.invalidate();
        assertNull(gate.beginRead(11));assertFalse(gate.finishRead(old,true));
        PhoneJournalUiGate.Ticket fresh=gate.beginRead(11);assertNotNull(fresh);
        assertTrue(gate.finishRead(fresh,true));
    }
    @Test public void pauseResumeRejectsOldReadAndCloseRejectsAllFutureWork(){
        PhoneJournalUiGate gate=new PhoneJournalUiGate();gate.resume();
        PhoneJournalUiGate.Ticket old=gate.beginRead(10);gate.pause();gate.resume();
        assertFalse(gate.finishRead(old,true));assertNotNull(gate.beginRead(10));
        gate.close();assertNull(gate.beginRead(20));assertNull(gate.beginExport());
        gate.resume();assertFalse(gate.isActive());
    }
    @Test public void repeatedExportDoesNotQueueAndOldResultCannotOpenChooser(){
        PhoneJournalUiGate gate=new PhoneJournalUiGate();gate.resume();
        PhoneJournalUiGate.Ticket first=gate.beginExport();assertNotNull(first);
        assertNull(gate.beginExport());gate.pause();assertFalse(gate.finishExport(first));
        gate.resume();PhoneJournalUiGate.Ticket next=gate.beginExport();assertNotNull(next);
        assertTrue(gate.finishExport(next));
    }
    @Test public void rejectedReadCanBeRetriedAndForeignCompletionDoesNotReleaseNewRead(){
        PhoneJournalUiGate gate=new PhoneJournalUiGate();gate.resume();
        PhoneJournalUiGate.Ticket first=gate.beginRead(1);assertFalse(gate.finishRead(first,false));
        PhoneJournalUiGate.Ticket second=gate.beginRead(1);assertNotNull(second);
        assertFalse(gate.finishRead(first,true));assertNull(gate.beginRead(2));
        assertTrue(gate.finishRead(second,true));
    }
    @Test public void manualRefreshDuringReadSurvivesCompletionWithoutCancellingExport(){
        PhoneJournalUiGate gate=new PhoneJournalUiGate();gate.resume();
        PhoneJournalUiGate.Ticket read=gate.beginRead(1),export=gate.beginExport();
        gate.forceRead();assertNull(gate.beginRead(1));
        assertTrue(gate.finishRead(read,true));assertNotNull(gate.beginRead(1));
        assertTrue(gate.finishExport(export));
    }
}
