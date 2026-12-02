/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import java.util.ArrayList;
import java.util.List;

/** Pure bounded formatter/state. No contexts, settings, file access, Binder or vendor classes. */
final class NavigatorStartupTrace {
    static final long LIFETIME_MS = 20_000L;
    static final int MAX_BYTES = 12 * 1024, MAX_FRAMES = 32, MAX_STACK_CHARS = 1400;
    static final long[] SAMPLE_AT_MS = {2_000, 5_000, 8_000, 12_000, 18_000};
    static final long[] REPLAY_AT_MS = {8_000, 20_000};
    // Provider bursts used to spend the entire allowance before the useful main-stack samples.
    // Each sample has a separate worst-case ASCII allowance; terminal is never starved.
    private static final int MAX_SAMPLE_BYTES = 1900, MAX_TERMINAL_BYTES = 512;
    private static final int MAX_MARKER_BYTES = MAX_BYTES
            - SAMPLE_AT_MS.length * MAX_SAMPLE_BYTES - MAX_TERMINAL_BYTES;
    final long started;
    final String role;
    private final int pid;
    private int bytes, markerBytes, sequence, sample, dropped, replay;
    private boolean closed;
    private String component = "none";
    private final List<String> retained = new ArrayList<>();

    NavigatorStartupTrace(long started, String role, int pid) {
        this.started = started; this.role = role; this.pid = pid;
    }
    static String role(String name) {
        if ("ru.yandex.yandexnavi".equals(name)) return "main";
        if ("ru.yandex.yandexnavi:passport".equals(name)) return "passport";
        return null;
    }
    synchronized boolean active(long now) { return !closed && now - started < LIFETIME_MS; }
    synchronized long nextSampleAt() {
        return started + (sample < SAMPLE_AT_MS.length ? SAMPLE_AT_MS[sample] : LIFETIME_MS);
    }
    synchronized String marker(long now, long uptime, String phase, String name) {
        if (!active(now)) return null;
        // Even a skipped provider marker must update the context of the next retained stack.
        if (name != null) component = className(name);
        if (sequence >= 128) { drop(); return null; }
        return line(now, uptime, phase, 0, "none", false, true);
    }
    synchronized String sample(long now, long uptime, StackTraceElement[] stack) {
        if (!active(now) || sample >= SAMPLE_AT_MS.length || now < nextSampleAt()) return null;
        sample++;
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
                stack != null && count < stack.length, false);
    }
    synchronized String finish(long now, long uptime, String reason) {
        if (closed) return null;
        closed = true;
        // Reserved capacity guarantees a terminal record even when component markers fill the cap.
        return line(now, uptime, reason, 0, "none", dropped > 0, false);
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
    private void drop() { dropped = Math.min(999999, dropped + 1); }
    private String line(long now, long uptime, String phase, int count, String stack, boolean truncated,
                        boolean marker) {
        String result = "v=1;mod=3.6.4;role=" + role + ";pid=" + pid + ";elapsed=" + now
                + ";uptime=" + uptime + ";start=" + started + ";seq=" + (++sequence)
                + ";phase=" + phase + ";component=" + component + ";sample=" + sample
                + ";count=" + count + ";truncated=" + (truncated ? 1 : 0)
                + ";dropped=" + dropped + ";frames=" + stack;
        int limit = closed ? MAX_BYTES : MAX_BYTES - MAX_TERMINAL_BYTES;
        if ((marker && markerBytes + result.length() > MAX_MARKER_BYTES)
                || bytes + result.length() > limit) { drop(); return null; }
        if (marker) markerBytes += result.length();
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
