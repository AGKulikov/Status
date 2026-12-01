/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

import java.util.LinkedHashMap;
import java.util.Map;

/** Always reserves the first stack for main, even in a process with hundreds of workers. */
final class ThreadDumpFormatter {
    private static final int MAX_THREADS = 24;
    private static final int MAX_CHARS = 14_000;
    private static final int MAX_STACK_CHARS = 3_200;
    private static final int MAX_FRAMES = 48;
    // Leave room for every selected thread's header and omission marker, and for a final
    // accounting line even when the first stacks consume their entire budgets.
    private static final int MIN_THREAD_CHARS = 240;
    private static final int STACK_MARKER_CHARS = 64;
    private static final int SUMMARY_CHARS = 256;

    private ThreadDumpFormatter() {}

    static String format(Thread main, Map<Thread, StackTraceElement[]> stacks) {
        Map<Thread, StackTraceElement[]> ordered = new LinkedHashMap<>();
        StackTraceElement[] mainStack = stacks.get(main);
        ordered.put(main, mainStack == null ? main.getStackTrace() : mainStack);
        // Reserve the framework writer before arbitrary Binder/pool workers. A main thread in
        // QueuedWork.waitToFinish is not enough: its executor's stack must survive the dump cap.
        for (Map.Entry<Thread, StackTraceElement[]> entry : stacks.entrySet()) {
            String name = entry.getKey().getName();
            if (name.equals("queued-work") || name.startsWith("queued-work-")
                    || name.startsWith("QueuedWork")) {
                ordered.put(entry.getKey(), entry.getValue());
            }
        }
        // Stack identity is a fallback for vendor-renamed executors. Known QueuedWork names
        // stay ahead of arbitrary callers waiting inside SharedPreferencesImpl.
        for (Map.Entry<Thread, StackTraceElement[]> entry : stacks.entrySet()) {
            if (containsFrameworkWriterFrame(entry.getValue())) {
                ordered.put(entry.getKey(), entry.getValue());
            }
        }
        for (Map.Entry<Thread, StackTraceElement[]> entry : stacks.entrySet()) {
            String name = entry.getKey().getName();
            if (name.startsWith("natro-button-") || name.startsWith("natro-dim-")
                    || name.startsWith("natro-media-") || name.startsWith("instrument-dim-")
                    || name.equals("priv-shell") || name.startsWith("NatroPhone")
                    || name.startsWith("NatroMap") || name.startsWith("steering-media-") || name.startsWith("media-key-observer")
                    || name.startsWith("media-session-observer") || name.equals("status-input-journal")
                    || name.equals("status-journal-writer") || name.equals("media-key-system-log")
                    || name.equals("status-action-journal") || name.startsWith("diagnostics-")
                    || containsWriterFrame(entry.getValue())) {
                ordered.put(entry.getKey(), entry.getValue());
            }
        }
        ordered.putAll(stacks);
        StringBuilder result = new StringBuilder();
        long totalFrames = 0;
        for (StackTraceElement[] stack : ordered.values()) totalFrames += stack.length;
        int count = 0;
        int shownFrames = 0;
        int truncatedStacks = 0;
        int selectedThreads = Math.min(MAX_THREADS, ordered.size());
        int contentLimit = MAX_CHARS - SUMMARY_CHARS;
        for (Map.Entry<Thread, StackTraceElement[]> entry : ordered.entrySet()) {
            if (count == selectedThreads) break;
            Thread thread = entry.getKey();
            String name = thread.getName().replace('\n', ' ').replace('\r', ' ');
            if (name.length() > 100) name = name.substring(0, 100);
            String header = "THREAD " + name + " state=" + thread.getState()
                    + " thread_id=" + thread.getId() + '\n';
            if (result.length() + header.length() + STACK_MARKER_CHARS > contentLimit) break;
            result.append(header);
            count++;
            int stackStart = result.length();
            int remaining = selectedThreads - count;
            int stackBudget = Math.min(MAX_STACK_CHARS,
                    contentLimit - result.length() - remaining * MIN_THREAD_CHARS);
            StackTraceElement[] stack = entry.getValue();
            int frames = 0;
            for (; frames < stack.length && frames < MAX_FRAMES; frames++) {
                String line = "  at " + stack[frames] + '\n';
                if (result.length() - stackStart + line.length()
                        > stackBudget - STACK_MARKER_CHARS) break;
                result.append(line);
            }
            shownFrames += frames;
            if (frames < stack.length) {
                truncatedStacks++;
                result.append("  [stack_truncated omitted_frames=")
                        .append(stack.length - frames).append("]\n");
            }
        }
        result.append("DUMP_SUMMARY shown_threads=").append(count)
                .append(", total_threads=").append(ordered.size())
                .append(", omitted_threads=").append(ordered.size() - count)
                .append(", shown_frames=").append(shownFrames)
                .append(", omitted_frames=").append(totalFrames - shownFrames)
                .append(", truncated_stacks=").append(truncatedStacks).append('\n');
        return result.toString();
    }

    private static boolean containsFrameworkWriterFrame(StackTraceElement[] stack) {
        for (StackTraceElement frame : stack) {
            String owner = frame.getClassName();
            if (owner.equals("android.app.QueuedWork")
                    || owner.startsWith("android.app.QueuedWork$")
                    || owner.equals("android.app.SharedPreferencesImpl")
                    || owner.startsWith("android.app.SharedPreferencesImpl$")) return true;
        }
        return false;
    }

    private static boolean containsWriterFrame(StackTraceElement[] stack) {
        for (StackTraceElement frame : stack) {
            String owner = frame.getClassName();
            if (owner.equals("android.app.QueuedWork")
                    || owner.startsWith("android.app.SharedPreferencesImpl")
                    || owner.endsWith(".ActionRecorder") || owner.endsWith(".DiagnosticJournal")) {
                return true;
            }
        }
        return false;
    }
}
