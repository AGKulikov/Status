/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

import org.junit.Test;
import static org.junit.Assert.*;

public class DiagnosticRecordFormatTest {
    @Test public void escapedMultilineAndUnicodeRemainOneRecord() {
        String[] fields = DiagnosticRecordFormat.fields("1796139209312\t13862\tINFO\tvehicle-buttons\tsession=new, текст\\nsecond");
        assertNotNull(fields);
        assertEquals("vehicle-buttons", fields[3]);
        assertEquals("session=new, текст\\nsecond", fields[4]);
        assertNotNull(DiagnosticRecordFormat.fields("0\t0\tDEBUG\tfixture\t"));
    }
    @Test public void tornPrefixCannotAbsorbAnotherValidHeader() {
        String prefix = "1796139191393\t280621\tINFO\tancs-lifecy";
        String fresh = "1796139209312\t13862\tINFO\tvehicle-buttons\tsession=new, restored";
        assertNull(DiagnosticRecordFormat.fields(prefix + fresh));
        assertEquals(1, DiagnosticRecordFormat.malformedLines(prefix + fresh + "\n" + fresh + "\n"));
    }
    @Test public void rawDelimitersAndNulsAreNotValidEvidence() {
        for (String invalid : new String[]{
                "1\t2\tINFO\tfixture\tfirst\tsecond", "1\t2\tINFO\tfixture\tfirst\0second",
                "1\t2\tINFO\tfixture\tfirst\nsecond", "1\t2\tINFO\tfixture\tfirst\rsecond",
                "1\t2\tINFO\t\tmessage", "1\t2\tINFO\tfixture"}) {
            assertNull(invalid, DiagnosticRecordFormat.fields(invalid));
        }
    }
    @Test public void onlyCompleteNumericHeadersAndKnownLevelsAreAccepted() {
        for (String invalid : new String[]{
                "-1\t2\tINFO\tfixture\tmessage", "1\t-2\tINFO\tfixture\tmessage",
                "1x\t2\tINFO\tfixture\tmessage", "+1\t2\tINFO\tfixture\tmessage",
                "9223372036854775808\t2\tINFO\tfixture\tmessage", "1\t2\tOTHER\tfixture\tmessage"}) {
            assertNull(invalid, DiagnosticRecordFormat.fields(invalid));
        }
        assertNotNull(DiagnosticRecordFormat.fields("9223372036854775807\t2\tERROR\tfixture\tmessage"));
    }
}
