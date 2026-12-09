/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;

/** Small independent startup reserve. Caller serializes access; only already-redacted records. */
final class PhoneStartupHistory {
    static final int MAX_SESSIONS = 4;
    static final int FIRST_LINES = 64, TAIL_LINES = 128, MILESTONE_LINES = 64;
    static final int MAX_LINES = FIRST_LINES + TAIL_LINES + MILESTONE_LINES;
    static final int MAX_RECORD_CHARS = 768;
    static final long WINDOW_MS = 120_000;
    private final String session;
    private final long startedMs;
    private final List<String> first = new ArrayList<>();
    private final ArrayDeque<String> tail = new ArrayDeque<>();
    private final ArrayDeque<String> milestones = new ArrayDeque<>();
    private String firstReady, firstDeliveryReady, firstMirrorSubmitted;
    private long observed, milestoneEvictions, lastMs;
    private boolean closed, cleared;

    PhoneStartupHistory(String session, long startedMs) {
        this.session = session; this.startedMs = startedMs; this.lastMs = startedMs;
    }

    /** Returns true only when a new persistent snapshot is needed. No IO or Android calls. */
    boolean add(String component, String line, long elapsedMs) {
        if (closed) return false;
        lastMs = Math.max(lastMs, elapsedMs);
        if (elapsedMs < startedMs || elapsedMs - startedMs > WINDOW_MS) {
            closed = true;
            return true;
        }
        observed++;
        line = boundedRecord(line);
        if (first.size() < FIRST_LINES) first.add(line);
        else {
            if (tail.size() == TAIL_LINES) tail.removeFirst();
            tail.addLast(line);
        }
        if ("session".equals(component) || "ancs-startup".equals(component)) {
            if (firstReady == null && startupEvent(component, line, "ROUTE_READY")) {
                firstReady = line;
            } else if (firstDeliveryReady == null && startupEvent(component, line, "DELIVERY_READY")) {
                firstDeliveryReady = line;
            } else if (firstMirrorSubmitted == null && startupEvent(component, line, "MIRROR_SUBMITTED")) {
                firstMirrorSubmitted = line;
            } else {
                milestones.addLast(line);
            }
            // All pinned proofs consume the existing milestone budget, never a new reserve.
            int rollingLimit = MILESTONE_LINES - (firstReady == null ? 0 : 1)
                    - (firstDeliveryReady == null ? 0 : 1) - (firstMirrorSubmitted == null ? 0 : 1);
            while (milestones.size() > rollingLimit) { milestones.removeFirst(); milestoneEvictions++; }
        }
        return true;
    }

    private static boolean startupEvent(String component, String line, String event) {
        return "ancs-startup".equals(component)
                && line.contains("]  [ancs-startup]  event=" + event + ",");
    }

    /** The ordinary phone journal retains its existing limit; only the startup reserve is smaller. */
    static String boundedRecord(String line) {
        if (line.length() <= MAX_RECORD_CHARS) return line;
        int originalLength = line.length();
        int componentStart = line.indexOf("]  [") + 4;
        int componentEnd = componentStart >= 4 ? line.indexOf("]  ", componentStart) : -1;
        if (componentEnd - componentStart > 64)
            line = line.substring(0, componentStart + 64) + line.substring(componentEnd);
        int keep = Math.min(line.length(), MAX_RECORD_CHARS - 48);
        return line.substring(0, keep) + " [startup_truncated_chars=" + (originalLength - keep) + "]";
    }

    boolean closeWindow() {
        if (closed) return false;
        closed = true;
        return true;
    }

    void clear() {
        first.clear(); tail.clear(); milestones.clear();
        firstReady = firstDeliveryReady = firstMirrorSubmitted = null;
        observed = 0; milestoneEvictions = 0; cleared = true;
        // Do not reopen an expired startup window because the user cleared the journal.
    }

    Snapshot snapshot() {
        List<String> all = new ArrayList<>(first);
        all.addAll(tail);
        List<String> reserved = new ArrayList<>(milestones);
        if (firstReady != null) reserved.add(firstReady);
        if (firstDeliveryReady != null) reserved.add(firstDeliveryReady);
        if (firstMirrorSubmitted != null) reserved.add(firstMirrorSubmitted);
        List<String> selected = PhoneJournalRecords.merge(all, reserved, MAX_LINES).lines;
        return new Snapshot(session, startedMs, lastMs, observed, milestoneEvictions, closed, cleared, selected);
    }

    static final class Snapshot {
        final String session;
        final long startedMs, lastMs, observed, milestoneEvictions;
        final boolean closed, cleared;
        final List<String> lines;
        Snapshot(String session, long startedMs, long lastMs, long observed, long milestoneEvictions,
                 boolean closed, boolean cleared, List<String> lines) {
            if (session == null || !session.matches("[0-9a-f]+-[0-9a-f]+") || startedMs < 0
                    || lastMs < startedMs || observed < lines.size() || milestoneEvictions < 0 || lines.size() > MAX_LINES)
                throw new IllegalArgumentException("invalid_startup_snapshot");
            this.session = session; this.startedMs = startedMs; this.lastMs = lastMs;
            this.observed = observed; this.milestoneEvictions = milestoneEvictions;
            this.closed = closed; this.cleared = cleared;
            List<String> bounded = new ArrayList<>(lines.size());
            for (String line : lines) bounded.add(boundedRecord(line));
            this.lines = Collections.unmodifiableList(bounded);
        }
        long omitted() { return Math.max(0, observed - lines.size()); }
    }

    static List<Snapshot> merge(List<Snapshot> saved, Snapshot live) {
        LinkedHashMap<String, Snapshot> sessions = new LinkedHashMap<>();
        for (Snapshot snapshot : saved) sessions.put(snapshot.session, snapshot);
        if (live != null) {
            // The current process is always last, irrespective of wall-clock corrections.
            sessions.remove(live.session);
            sessions.put(live.session, live);
        }
        while (sessions.size() > MAX_SESSIONS) sessions.remove(sessions.keySet().iterator().next());
        return new ArrayList<>(sessions.values());
    }
}
