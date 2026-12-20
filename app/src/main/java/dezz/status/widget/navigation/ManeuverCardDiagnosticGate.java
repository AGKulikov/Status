/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.navigation;

/** Fixed-size gate: eight consumer slots plus separate layout slots; no route/text keys. */
final class ManeuverCardDiagnosticGate {
    static final int CLUSTER_LAYOUT_SLOT = 8;
    static final int CLUSTER_COMPOSITE_LAYOUT_SLOT = 9;
    static final int CARD_LAYOUT_SLOT = 10;
    static final int SLOT_COUNT = CARD_LAYOUT_SLOT + 2;
    static final long MIN_INTERVAL_MS = 2_000L;
    static final long HEARTBEAT_MS = 30_000L;
    static final int CONSUMER_SLOT_COUNT = 8;
    static final int MAX_TRANSITIONS_PER_INTERVAL = 8;
    private final boolean[] emitted = new boolean[SLOT_COUNT];
    private final int[] keys = new int[SLOT_COUNT];
    private final int[] suppressed = new int[SLOT_COUNT];
    private final long[] times = new long[SLOT_COUNT];
    private final ConsumerSlot[] consumers = new ConsumerSlot[CONSUMER_SLOT_COUNT];

    ManeuverCardDiagnosticGate() {
        for (int i = 0; i < consumers.length; i++) consumers[i] = new ConsumerSlot();
    }

    /** Immutable admission evidence, captured under the same lock as all counters. */
    static final class Receipt {
        final long sequence, transitionSequence, observedElapsedMs;
        final int suppressed, suppressedTransitions;
        final long firstSuppressedTransitionMs, lastSuppressedTransitionMs;
        final boolean clockReset;

        private Receipt(ConsumerSlot slot, long now) {
            sequence = slot.sequence;
            transitionSequence = slot.transitionSequence;
            observedElapsedMs = now;
            suppressed = slot.suppressed;
            suppressedTransitions = slot.suppressedTransitions;
            firstSuppressedTransitionMs = slot.firstSuppressedTransitionMs;
            lastSuppressedTransitionMs = slot.lastSuppressedTransitionMs;
            clockReset = slot.clockReset;
        }

        String metadata() {
            return " sequence=" + sequence + " transition_sequence=" + transitionSequence
                    + " observed_elapsed_ms=" + observedElapsedMs + " suppressed=" + suppressed
                    + " suppressed_transitions=" + suppressedTransitions
                    + " first_suppressed_transition_elapsed_ms=" + firstSuppressedTransitionMs
                    + " last_suppressed_transition_elapsed_ms=" + lastSuppressedTransitionMs
                    + " clock_reset_since_emit=" + clockReset;
        }
    }

    private static final class ConsumerSlot {
        boolean observed, emitted, clockReset;
        int observedKey, emittedKey, suppressed, suppressedTransitions;
        long sequence, transitionSequence, observedMs, emittedMs;
        long firstSuppressedTransitionMs = -1L, lastSuppressedTransitionMs = -1L;
        final long[] admissionTimes = new long[MAX_TRANSITIONS_PER_INTERVAL];
        int count, head;
    }

    /**
     * Consumer transitions are immediate within a fixed sliding-window budget. Dropped
     * transitions remain pending until a later callback can report them, even after a
     * round trip to the last emitted state. No timer, route content or unbounded history.
     */
    synchronized Receipt admitTransition(int slot, int key, long now) {
        if (slot < 0 || slot >= consumers.length || now < 0) return null;
        ConsumerSlot state = consumers[slot];
        boolean changed = state.observed && state.observedKey != key;
        if (state.observed && now < state.observedMs) {
            // Rebase ages, but retain occupied budget: repeated rollback cannot bypass it.
            state.clockReset = true;
            state.emittedMs = now;
            for (int i = 0; i < state.count; i++) state.admissionTimes[i] = now;
        }
        state.sequence = increment(state.sequence);
        if (changed) state.transitionSequence = increment(state.transitionSequence);
        state.observed = true;
        state.observedKey = key;
        state.observedMs = now;
        boolean needed = !state.emitted || state.emittedKey != key
                || state.suppressedTransitions != 0 || state.clockReset
                || now - state.emittedMs >= HEARTBEAT_MS;
        boolean budget = state.count < MAX_TRANSITIONS_PER_INTERVAL
                || now - state.admissionTimes[state.head] >= MIN_INTERVAL_MS;
        if (!needed || !budget) {
            state.suppressed = increment(state.suppressed);
            if (changed) {
                if (state.suppressedTransitions == 0) state.firstSuppressedTransitionMs = now;
                state.lastSuppressedTransitionMs = now;
                state.suppressedTransitions = increment(state.suppressedTransitions);
            }
            return null;
        }
        Receipt receipt = new Receipt(state, now);
        state.emitted = true;
        state.emittedKey = key;
        state.emittedMs = now;
        state.suppressed = state.suppressedTransitions = 0;
        state.firstSuppressedTransitionMs = state.lastSuppressedTransitionMs = -1L;
        state.clockReset = false;
        if (state.count < MAX_TRANSITIONS_PER_INTERVAL) {
            state.admissionTimes[state.count++] = now;
        } else {
            state.admissionTimes[state.head] = now;
            state.head = (state.head + 1) % MAX_TRANSITIONS_PER_INTERVAL;
        }
        return receipt;
    }

    private static int increment(int value) { return value == Integer.MAX_VALUE ? value : value + 1; }
    private static long increment(long value) { return value == Long.MAX_VALUE ? value : value + 1; }

    /** Legacy layout polling: suppressed count when admitted, -1 otherwise. */
    synchronized int admit(int slot, int key, long now) {
        if (slot < 0 || slot >= emitted.length || now < 0) return -1;
        long age = now - times[slot];
        if (emitted[slot] && age >= 0 && (age < MIN_INTERVAL_MS
                || (keys[slot] == key && age < HEARTBEAT_MS))) {
            if (suppressed[slot] < Integer.MAX_VALUE) suppressed[slot]++;
            return -1;
        }
        int skipped = suppressed[slot];
        emitted[slot] = true;
        keys[slot] = key;
        times[slot] = now;
        suppressed[slot] = 0;
        return skipped;
    }
}
