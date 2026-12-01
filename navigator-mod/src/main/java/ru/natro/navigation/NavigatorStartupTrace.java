/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

/** Pure bounded formatter/state. No contexts, settings, file access, Binder or vendor classes. */
final class NavigatorStartupTrace {
    static final long LIFETIME_MS = 20_000L;
    static final int MAX_BYTES = 12 * 1024, MAX_FRAMES = 32, MAX_STACK_CHARS = 1400;
    static final long[] SAMPLE_AT_MS = {2_000, 5_000, 8_000, 12_000, 18_000};
    final long started;
    final String role;
    private final int pid;
    private int bytes, sequence, sample, dropped;
    private boolean closed;
    private String component = "none";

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
        if (sequence >= 128 || bytes >= MAX_BYTES - 1024) { dropped = Math.min(999999, dropped + 1); return null; }
        if (name != null) component = className(name);
        return line(now, uptime, phase, 0, "none", false);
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
                stack != null && count < stack.length);
    }
    synchronized String finish(long now, long uptime, String reason) {
        if (closed) return null;
        closed = true;
        // Reserved capacity guarantees a terminal record even when component markers fill the cap.
        return line(now, uptime, reason, 0, "none", dropped > 0);
    }
    private String line(long now, long uptime, String phase, int count, String stack, boolean truncated) {
        String result = "v=1;mod=3.6.3;role=" + role + ";pid=" + pid + ";elapsed=" + now
                + ";uptime=" + uptime + ";start=" + started + ";seq=" + (++sequence)
                + ";phase=" + phase + ";component=" + component + ";sample=" + sample
                + ";count=" + count + ";truncated=" + (truncated ? 1 : 0)
                + ";dropped=" + dropped + ";frames=" + stack;
        int limit = closed ? MAX_BYTES : MAX_BYTES - 512;
        if (bytes + result.length() > limit) { dropped = Math.min(999999, dropped + 1); return null; }
        bytes += result.length(); // Entire formatter alphabet is ASCII, so chars == UTF-8 bytes.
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
