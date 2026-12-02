/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

/** Fixed-size metadata only. Never retains an input line, exception, stack or identity. */
final class NavigatorStartupRejections {
    enum Reason {
        MISSING("missing"), OVERSIZE("oversize"), FORMAT("format"), PID("pid"),
        BEFORE_START("before_start"), CLOCK_ORDER("clock_order"), FRAME_LIMIT("frame_limit"),
        FRAME_SHAPE("frame_shape"), NUMBER("number"), FUTURE("future"), STALE("stale");
        final String label;
        Reason(String label) { this.label = label; }
    }
    static final long MAX_COUNT = 1_000_000_000L;
    private final long[] counts = new long[Reason.values().length];
    private long total;

    /** Only the first rejection of each fixed reason warrants a retained event. */
    synchronized boolean record(Reason reason) {
        int index = reason.ordinal();
        boolean first = counts[index] == 0;
        if (counts[index] < MAX_COUNT) counts[index]++;
        if (total < MAX_COUNT) total++;
        return first;
    }
    synchronized long total() { return total; }
    synchronized String summary() {
        StringBuilder result = new StringBuilder("nav_startup_reject_reasons=");
        for (Reason reason : Reason.values()) {
            if (reason.ordinal() > 0) result.append('|');
            result.append(reason.label).append(':').append(counts[reason.ordinal()]);
        }
        return result.append(", nav_startup_reject_counts_saturated=").append(total==MAX_COUNT)
                .append(", nav_startup_reject_unit=received_records_including_replay").toString();
    }
}
