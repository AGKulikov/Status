/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

import org.junit.Test;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import static org.junit.Assert.*;

public class ThreadDumpFormatterTest {
    @Test public void ecarxQueuedWorkRetainsWriterStackBeforeBusyDiagnosticThreads() {
        Thread main = new Thread("main");
        Thread queued = new Thread("queued-work-looper");
        Map<Thread, StackTraceElement[]> stacks = busyStacks();
        stacks.put(main, repeated("Main", 80, 250));
        stacks.put(queued, writerTrace());

        String text = ThreadDumpFormatter.format(main, stacks);

        assertTrue(text.startsWith("THREAD main "));
        assertEquals("THREAD queued-work-looper", secondThread(text));
        assertTrue(text.contains("SharedPreferencesImpl.writeToFile"));
        assertTrue(text.contains("QueuedWork.processPendingWork"));
        assertTrue(text.indexOf("QueuedWork.processPendingWork") < text.indexOf("THREAD NatroPhone0"));
        assertTrue(text.length() <= 14_000);
    }

    @Test public void frameworkStackIdentifiesAnUnfamiliarThreadName() {
        Thread main = new Thread("main");
        Map<Thread, StackTraceElement[]> stacks = busyStacks();
        stacks.put(new Thread("vendor-persistence"), writerTrace());
        stacks.put(main, one("Main"));

        String text = ThreadDumpFormatter.format(main, stacks);

        assertEquals("THREAD vendor-persistence", secondThread(text));
        assertTrue(text.contains("SharedPreferencesImpl.writeToFile"));
    }

    @Test public void knownExecutorPrecedesManyPreferenceCallers() {
        Thread main = new Thread("main");
        Map<Thread, StackTraceElement[]> stacks = new LinkedHashMap<>();
        for (int i = 0; i < 40; i++) {
            stacks.put(new Thread("prefs-caller-" + i), one("android.app.SharedPreferencesImpl"));
        }
        stacks.put(new Thread("queued-work-looper"), writerTrace());
        stacks.put(main, one("Main"));

        String text = ThreadDumpFormatter.format(main, stacks);

        assertEquals("THREAD queued-work-looper", secondThread(text));
        assertTrue(text.contains("SharedPreferencesImpl.writeToFile"));
    }

    @Test public void knownNamesReceivePriorityEvenWhenOnlyNativeFramesAreAvailable() {
        for (String name : new String[]{"queued-work", "queued-work-looper", "queued-work-7", "QueuedWorkWorker"}) {
            Thread main = new Thread("main");
            Map<Thread, StackTraceElement[]> stacks = busyStacks();
            stacks.put(new Thread(name), one("java.io.FileDescriptor"));
            stacks.put(main, one("Main"));
            assertEquals("THREAD " + name, secondThread(ThreadDumpFormatter.format(main, stacks)));
        }
    }

    @Test public void queuedWorkInnerClassAlsoIdentifiesAFrameworkWriter() {
        Thread main = new Thread("main");
        Map<Thread, StackTraceElement[]> stacks = busyStacks();
        stacks.put(new Thread("vendor-queue"), one("android.app.QueuedWork$QueuedWorkHandler"));
        stacks.put(main, one("Main"));
        assertEquals("THREAD vendor-queue", secondThread(ThreadDumpFormatter.format(main, stacks)));
    }

    @Test public void frameLimitIsReportedAndDoesNotHideTheBlockingFrame() {
        Thread main = new Thread("main");
        Map<Thread, StackTraceElement[]> stacks = new LinkedHashMap<>();
        stacks.put(main, repeated("Main", 100, 0));

        String text = ThreadDumpFormatter.format(main, stacks);

        assertEquals(48, occurrences(text, "  at "));
        assertTrue(text.contains("Main.blocked"));
        assertTrue(text.contains("[stack_truncated omitted_frames=52]"));
        assertTrue(text.contains("shown_threads=1, total_threads=1, omitted_threads=0"));
        assertTrue(text.contains("shown_frames=48, omitted_frames=52, truncated_stacks=1"));
    }

    @Test public void charAndThreadCapsStillLeaveExplicitAccounting() {
        Thread main = new Thread("main");
        Map<Thread, StackTraceElement[]> stacks = new LinkedHashMap<>();
        for (int i = 0; i < 80; i++) {
            stacks.put(new Thread("NatroPhone" + i + repeat('n', 100)), repeated("Worker", 100, 200));
        }
        stacks.put(main, repeated("Main", 100, 200));
        stacks.put(new Thread("queued-work-looper"), writerTrace());

        String text = ThreadDumpFormatter.format(main, stacks);

        assertTrue(text.length() <= 14_000);
        assertEquals(24, occurrences(text, "THREAD "));
        assertTrue(text.contains("SharedPreferencesImpl.writeToFile"));
        assertTrue(text.contains("[stack_truncated omitted_frames="));
        assertTrue(text.contains("shown_threads=24, total_threads=82, omitted_threads=58"));
        assertTrue(text.endsWith("\n"));
        assertEquals(1, occurrences(text, "DUMP_SUMMARY "));
    }

    @Test public void singleOversizeFrameCannotConsumeWriterOrOmissionSummary() {
        Thread main = new Thread("main");
        Map<Thread, StackTraceElement[]> stacks = new LinkedHashMap<>();
        stacks.put(main, repeated("Main", 1, 15_000));
        stacks.put(new Thread("queued-work-looper"), writerTrace());

        String text = ThreadDumpFormatter.format(main, stacks);

        assertTrue(text.contains("[stack_truncated omitted_frames=1]"));
        assertTrue(text.contains("SharedPreferencesImpl.writeToFile"));
        assertTrue(text.contains("shown_frames=4, omitted_frames=1, truncated_stacks=1"));
        assertTrue(text.length() <= 14_000);
    }

    @Test public void completeSmallDumpReportsZeroLoss() {
        Thread main = new Thread("main");
        Map<Thread, StackTraceElement[]> stacks = new LinkedHashMap<>();
        stacks.put(main, one("Main"));
        stacks.put(new Thread("worker"), one("Worker"));

        String text = ThreadDumpFormatter.format(main, stacks);

        assertFalse(text.contains("stack_truncated"));
        assertTrue(text.contains("shown_threads=2, total_threads=2, omitted_threads=0"));
        assertTrue(text.contains("shown_frames=2, omitted_frames=0, truncated_stacks=0"));
    }

    @Test public void headersExposeJavaThreadIdForPassiveWriteTraceCorrelation() {
        Thread main = new Thread("main");
        Thread queued = new Thread("queued-work-looper");
        Map<Thread, StackTraceElement[]> stacks = new LinkedHashMap<>();
        stacks.put(main, one("Main"));
        stacks.put(queued, writerTrace());

        String text = ThreadDumpFormatter.format(main, stacks);

        assertTrue(text.contains("THREAD main state=NEW thread_id=" + main.getId() + "\n"));
        assertTrue(text.contains("THREAD queued-work-looper state=NEW thread_id=" + queued.getId() + "\n"));
    }

    private static Map<Thread, StackTraceElement[]> busyStacks() {
        Map<Thread, StackTraceElement[]> result = new LinkedHashMap<>();
        for (int i = 0; i < 40; i++) result.put(new Thread("NatroPhone" + i), repeated("Logger", 80, 150));
        return result;
    }

    private static StackTraceElement[] writerTrace() {
        return new StackTraceElement[]{
                new StackTraceElement("java.io.FileDescriptor", "sync", "FileDescriptor.java", -2),
                new StackTraceElement("android.os.FileUtils", "sync", "FileUtils.java", 197),
                new StackTraceElement("android.app.SharedPreferencesImpl", "writeToFile", "SharedPreferencesImpl.java", 600),
                new StackTraceElement("android.app.QueuedWork", "processPendingWork", "QueuedWork.java", 245)
        };
    }

    private static StackTraceElement[] one(String owner) { return repeated(owner, 1, 0); }

    private static StackTraceElement[] repeated(String owner, int count, int padding) {
        StackTraceElement[] result = new StackTraceElement[count];
        Arrays.fill(result, new StackTraceElement(owner + repeat('x', padding), "blocked", "Owner.java", 1));
        return result;
    }

    private static String repeat(char ch, int count) {
        char[] value = new char[count];
        Arrays.fill(value, ch);
        return new String(value);
    }

    private static String secondThread(String text) {
        int start = text.indexOf("\nTHREAD ") + 1;
        assertTrue(start > 0);
        return text.substring(start, text.indexOf(" state=", start));
    }

    private static int occurrences(String text, String needle) {
        return text.split(java.util.regex.Pattern.quote(needle), -1).length - 1;
    }
}
