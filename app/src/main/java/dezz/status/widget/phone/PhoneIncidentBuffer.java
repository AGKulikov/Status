/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Supplier;

/** Immutable, bounded pre-failure snapshots. Input must already be privacy-filtered. */
final class PhoneIncidentBuffer {
    static final int MAX_INCIDENTS = 3;
    static final int PRECEDING_LINES = 128;
    static final int LINE_CHARACTERS = 1_000;
    static final long COOLDOWN_MS = 30_000L;

    static final class Snapshot {
        final String id, reason;
        final long elapsedMs;
        final List<String> lines;

        Snapshot(String id, String reason, long elapsedMs, List<String> source) {
            this.id = id;
            this.reason = reason;
            this.elapsedMs = elapsedMs;
            List<String> copy = new ArrayList<>();
            for (int i = Math.max(0, source.size() - PRECEDING_LINES); i < source.size(); i++) {
                String line = source.get(i);
                copy.add(line.length() <= LINE_CHARACTERS ? line
                        : line.substring(0, LINE_CHARACTERS) + " [incident_line_truncated=true]");
            }
            this.lines = Collections.unmodifiableList(copy);
        }
    }

    private final ArrayDeque<Snapshot> incidents = new ArrayDeque<>();
    private long lastCapture = -COOLDOWN_MS;
    private long captured, suppressed, evicted, cleared;

    synchronized boolean capture(String id, String reason, long now, List<String> lines) {
        return capture(id, reason, now, () -> lines);
    }

    synchronized boolean capture(String id, String reason, long now, Supplier<List<String>> history) {
        if (now >= lastCapture && now - lastCapture < COOLDOWN_MS) {
            suppressed++;
            return false;
        }
        Snapshot snapshot = new Snapshot(id, reason, now, history.get());
        lastCapture = now;
        captured++;
        if (incidents.size() == MAX_INCIDENTS) { incidents.removeFirst(); evicted++; }
        incidents.addLast(snapshot);
        return true;
    }

    synchronized List<Snapshot> snapshots() { return new ArrayList<>(incidents); }

    synchronized void clear() {
        cleared += incidents.size();
        incidents.clear();
        lastCapture = -COOLDOWN_MS;
    }

    synchronized String state() {
        return "incident_memory_retained=" + incidents.size() + ", incident_captured=" + captured
                + ", incident_suppressed=" + suppressed + ", incident_evicted=" + evicted
                + ", incident_cleared=" + cleared + ", incident_limit=" + MAX_INCIDENTS
                + ", incident_pre_lines=" + PRECEDING_LINES + ", incident_cooldown_ms=" + COOLDOWN_MS;
    }

    /** Saved sessions stay available; the same live snapshot is never exported twice. */
    static List<Snapshot> merge(List<Snapshot> saved, List<Snapshot> live) {
        LinkedHashMap<String, Snapshot> merged = new LinkedHashMap<>();
        for (Snapshot snapshot : saved) merged.put(snapshot.id, snapshot);
        for (Snapshot snapshot : live) merged.put(snapshot.id, snapshot);
        while (merged.size() > MAX_INCIDENTS) merged.remove(merged.keySet().iterator().next());
        return new ArrayList<>(merged.values());
    }
}
