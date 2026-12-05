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
    static final long WINDOW_MS = 120_000;
    private final String session;
    private final long startedMs;
    private final List<String> first = new ArrayList<>();
    private final ArrayDeque<String> tail = new ArrayDeque<>();
    private final ArrayDeque<String> milestones = new ArrayDeque<>();
    private long observed, milestoneEvictions, lastMs;
    private boolean closed, cleared;

    PhoneStartupHistory(String session, long startedMs) {
        this.session = session; this.startedMs = startedMs; this.lastMs = startedMs;
    }

    /** Returns true only when a new persistent snapshot is needed. No IO or Android calls. */
    boolean add(String component, String line, long elapsedMs) {
        if (closed) return false;
        lastMs = Math.max(startedMs, elapsedMs);
        if (elapsedMs < startedMs || elapsedMs - startedMs > WINDOW_MS) {
            closed = true;
            return true;
        }
        observed++;
        if (first.size() < FIRST_LINES) first.add(line);
        else {
            if (tail.size() == TAIL_LINES) tail.removeFirst();
            tail.addLast(line);
        }
        if ("session".equals(component) || "ancs-startup".equals(component)) {
            if (milestones.size() == MILESTONE_LINES) { milestones.removeFirst(); milestoneEvictions++; }
            milestones.addLast(line);
        }
        return true;
    }

    void clear() {
        first.clear(); tail.clear(); milestones.clear();
        observed = 0; milestoneEvictions = 0; cleared = true;
        // Do not reopen an expired startup window because the user cleared the journal.
    }

    Snapshot snapshot() {
        List<String> all = new ArrayList<>(first);
        all.addAll(tail);
        List<String> selected = PhoneJournalRecords.merge(all, new ArrayList<>(milestones), MAX_LINES).lines;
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
            this.lines = Collections.unmodifiableList(new ArrayList<>(lines));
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
