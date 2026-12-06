/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import android.app.Application;
import android.content.Context;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
// A separate instrumentation configuration gives this process-start fixture a fresh sandbox;
// other journal tests deliberately initialize process-lifetime static state.
@Config(sdk = 28, application = Application.class,
        instrumentedPackages = {"dezz.status.widget.phone"})
public class PhoneConnectionJournalStartupTest {
    @Test public void earlyMilestonesPersistOnceAfterLateInitializationWithoutFalseDiskFailures() throws Exception {
        Context context = RuntimeEnvironment.getApplication();
        File file = new File(context.getFilesDir(), "diagnostics/phone-connection.log");
        PhoneConnectionJournal.append("application", "early-first-evidence");
        flushOrdinary(); // Previously this drained and discarded the record without a context.
        PhoneConnectionJournal.append("receiver", "early-second-evidence");
        flushOrdinary();
        assertFalse(file.exists());
        String before = PhoneConnectionJournal.writerState();
        assertTrue(before, before.contains("pending=2,"));
        assertTrue(before, before.contains("disk_failures=0,"));
        assertTrue(before, before.contains("started=false"));

        PhoneConnectionJournal.initialize(context);
        PhoneConnectionJournal.initialize(context);
        flushOrdinary();
        String saved = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        assertEquals(1, occurrences(saved, "early-first-evidence"));
        assertEquals(1, occurrences(saved, "early-second-evidence"));
        assertEquals(1, occurrences(saved, "[session]"));
        assertTrue(saved.indexOf("early-first-evidence") < saved.indexOf("early-second-evidence"));
        assertTrue(PhoneConnectionJournal.writerState().contains("pending=0,"));
        assertTrue(PhoneConnectionJournal.writerState().contains("disk_failures=0,"));
        assertTrue(PhoneConnectionJournal.writerState().contains("write_context_unavailable=0,"));
    }

    private static int occurrences(String text, String marker) {
        return text.split(java.util.regex.Pattern.quote(marker), -1).length - 1;
    }

    private static void flushOrdinary() throws Exception {
        Field field = PhoneConnectionJournal.class.getDeclaredField("WRITER");
        field.setAccessible(true);
        ((ExecutorService) field.get(null)).submit(() -> {}).get(5, TimeUnit.SECONDS);
    }
}
