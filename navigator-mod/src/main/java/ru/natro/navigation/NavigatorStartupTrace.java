/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import java.util.ArrayList;
import java.util.List;

/** Pure bounded formatter/state. No contexts, settings, file access, Binder or vendor classes. */
final class NavigatorStartupTrace {
    static final long LIFETIME_MS = 20_000L;
    static final int MAX_BYTES = 12 * 1024, MAX_FRAMES = 32, MAX_STACK_CHARS = 1280;
    static final long[] SAMPLE_AT_MS = {2_000, 5_000, 8_000, 12_000, 18_000};
    static final long[] REPLAY_AT_MS = {8_000, 20_000};
    // Provider bursts used to spend the entire allowance before the useful main-stack samples.
    // Each sample has a separate worst-case ASCII allowance; terminal is never starved.
    private static final int MAX_SAMPLE_BYTES = 1900, MAX_TERMINAL_BYTES = 576;
    private static final int MAX_MARKER_BYTES = MAX_BYTES
            - SAMPLE_AT_MS.length * MAX_SAMPLE_BYTES - MAX_TERMINAL_BYTES;
    // The first activity enter, completion (success OR failure), and main checkpoint each own
    // one bounded slot. A provider burst may spend only the space left after outstanding slots.
    private static final int MILESTONE_BYTES = 576;
    final long started;
    final String role;
    private final int pid;
    private final int reservedMilestones;
    private int bytes, markerBytes, sequence, sample, dropped, providerDropped, replay, milestones;
    private boolean closed;
    private String component = "none";
    private final List<String> retained = new ArrayList<>();
    private final NavigatorStartupSpans spans = new NavigatorStartupSpans();

    NavigatorStartupTrace(long started, String role, int pid) {
        this.started = started; this.role = role; this.pid = pid;
        // Passport has no Activity; keep its provider budget except for the main checkpoint.
        reservedMilestones = "main".equals(role) ? 7 : 4;
    }
    static String role(String name) {
        if ("ru.yandex.yandexnavi".equals(name)) return "main";
        if ("ru.yandex.yandexnavi:passport".equals(name)) return "passport";
        return null;
    }
    synchronized boolean active(long now) { return !closed && now - started < LIFETIME_MS; }
    synchronized void span(long now, int slot, int event) {
        span(now, slot, event, -1);
    }
    synchronized void span(long now, int slot, int event, long cpu) {
        if (!active(now)) return;
        if (event == 0) spans.begin(slot, now - started, cpu);
        else if (event == 1 || event == 2) spans.end(slot, now - started, event == 2, cpu);
    }
    synchronized long nextSampleAt() {
        return started + (sample < SAMPLE_AT_MS.length ? SAMPLE_AT_MS[sample] : LIFETIME_MS);
    }
    synchronized String marker(long now, long uptime, String phase, String name) {
        if (!active(now)) return null;
        // Even a skipped provider marker must update the context of the next retained stack.
        if (name != null) component = className(name);
        if (sequence >= 128 && (milestone(phase) & reservedMilestones & ~milestones) == 0) {
            drop(phase); return null;
        }
        return line(now, uptime, phase, 0, "none", false, true, "none");
    }
    synchronized String sample(long now, long uptime, StackTraceElement[] stack) {
        return sample(now, uptime, stack, now, 0, -1);
    }
    synchronized String sample(long now, long uptime, StackTraceElement[] stack,
                               long captureStart, long captureMs, int threadState) {
        if (!active(now) || sample >= SAMPLE_AT_MS.length || now < nextSampleAt()) return null;
        if (captureStart < started || captureStart > now || captureMs < 0
                || captureMs != now - captureStart || threadState < -1 || threadState > 5) return null;
        long scheduled = nextSampleAt();
        if (captureStart < scheduled) return null;
        // A delayed worker consumes overdue slots with one capture, not a burst of repeated
        // safepoints. Keep the original due time so the scheduler delay remains observable.
        do { sample++; } while (sample < SAMPLE_AT_MS.length
                && started + SAMPLE_AT_MS[sample] <= now);
        String probe = (scheduled - started) + ":" + (captureStart - scheduled)
                + ":" + captureMs + ":" + threadState;
        StringBuilder frames = new StringBuilder();
        int count = 0;
        if (stack != null) for (StackTraceElement frame : stack) {
            if (frame == null || count >= MAX_FRAMES) break;
            // No filenames, exception text, thread names, arguments or locals.
            String text = className(frame.getClassName()) + "." + methodName(frame.getMethodName())
                    + ":" + frame.getLineNumber();
            if (frames.length() + text.length() + 1 > MAX_STACK_CHARS) break;
            if (frames.length() > 0) frames.append('|');
            frames.append(text); count++;
        }
        return line(now, uptime, "main_stack", count, frames.length() == 0 ? "none" : frames.toString(),
                stack != null && count < stack.length, false, probe);
    }
    synchronized String finish(long now, long uptime, String reason) {
        if (closed) return null;
        closed = true;
        // Reserved capacity guarantees a terminal record even when component markers fill the cap.
        return line(now, uptime, reason, 0, "none", dropped > 0, false, "none");
    }
    synchronized long nextReplayAt() {
        return replay < REPLAY_AT_MS.length ? started + REPLAY_AT_MS[replay] : Long.MAX_VALUE;
    }
    synchronized boolean hasReplay() { return replay < REPLAY_AT_MS.length; }
    /** Immutable copy for background emission; no Log call while holding the producer monitor. */
    synchronized String[] replay(long now) {
        if (now < nextReplayAt() || !hasReplay()) return new String[0];
        // A delayed worker does not burst both historical snapshots at once.
        while (replay < REPLAY_AT_MS.length && now >= started + REPLAY_AT_MS[replay]) replay++;
        String[] snapshot = retained.toArray(new String[0]);
        if (!hasReplay()) retained.clear();
        return snapshot;
    }
    private static int milestone(String phase) {
        if ("activity_enter".equals(phase)) return 1;
        if ("activity_constructed".equals(phase) || "activity_failed".equals(phase)) return 2;
        return "main_checkpoint".equals(phase) ? 4 : 0;
    }
    private void drop(String phase) {
        dropped = Math.min(999999, dropped + 1);
        if ("provider_enter".equals(phase) || "provider_constructed".equals(phase)
                || "provider_failed".equals(phase))
            providerDropped = Math.min(999999, providerDropped + 1);
    }
    private String line(long now, long uptime, String phase, int count, String stack, boolean truncated,
                        boolean marker, String probe) {
        String result = "v=1;mod=" + NavigatorStartupBuildIdentity.VERSION + ";format=3;role=" + role + ";pid=" + pid + ";elapsed=" + now
                + ";uptime=" + uptime + ";start=" + started + ";seq=" + (++sequence)
                + ";phase=" + phase + ";component=" + component + ";sample=" + sample
                + ";count=" + count + ";truncated=" + (truncated ? 1 : 0)
                + ";dropped=" + dropped + ";provider_dropped=" + providerDropped
                + ";spans=" + spans.wire(now - started) + ";cpu=" + spans.cpuWire(now - started)
                + ";probe=" + probe + ";frames=" + stack;
        int limit = closed ? MAX_BYTES : MAX_BYTES - MAX_TERMINAL_BYTES;
        int slot = marker ? milestone(phase) & reservedMilestones & ~milestones : 0;
        int reserved = Integer.bitCount(reservedMilestones & ~(milestones | slot)) * MILESTONE_BYTES;
        int recordLimit = closed ? MAX_TERMINAL_BYTES : marker ? MILESTONE_BYTES : MAX_SAMPLE_BYTES;
        if (result.length() > recordLimit
                || (marker && markerBytes + result.length() > MAX_MARKER_BYTES - reserved)
                || bytes + result.length() > limit) { drop(phase); return null; }
        if (marker) { markerBytes += result.length(); milestones |= slot; }
        bytes += result.length(); // Entire formatter alphabet is ASCII, so chars == UTF-8 bytes.
        retained.add(result);
        return result;
    }
    static String className(String name) {
        return name != null && name.length() <= 192 && name.matches("[a-zA-Z_$][a-zA-Z0-9_.$]*")
                ? name : "other";
    }
    private static String methodName(String name) {
        return name != null && name.length() <= 96 && name.matches("[a-zA-Z_$<>][a-zA-Z0-9_$<>]*")
                ? name : "other";
    }
}
