/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Pure policy for the one logical selected iPhone: Classic up implies ANCS must be acquired.
 *
 * <p>Route-local reducers keep their own bounded scan/GATT retries.  This outer policy replaces
 * a complete route generation only after it is actually down.  Two losses are recovered
 * immediately, then the policy backs off without ever exhausting permanently while the exact
 * selected iPhone still has a Classic profile connected.</p>
 */
public final class ClassicAncsRecoveryPolicy {
    public static final int IMMEDIATE_RECOVERIES = 2;
    public static final long FIRST_BACKOFF_MS = 5_000L;
    public static final long MAX_BACKOFF_MS = 30_000L;

    private static final long[] BACKOFF_MS = {
            FIRST_BACKOFF_MS, 10_000L, 20_000L, MAX_BACKOFF_MS
    };

    /** Injectable decorrelation boundary; production supplies SecureRandom, tests stay exact. */
    public interface DelayJitter {
        long apply(long baseDelayMillis);
    }

    private static final DelayJitter NO_JITTER = delay -> delay;

    public enum Phase {
        NO_CLASSIC,
        ACQUIRING,
        WAIT_SERVICE_CHANGED,
        WAIT_AUTHORIZATION,
        WAIT_ENROLLMENT,
        READY,
        RECOVERY_SCHEDULED
    }

    public enum EffectType {
        ENSURE_ROUTE,
        REQUEST_SAME_ROUTE_RECOVERY,
        SCHEDULE_WAKEUP,
        CANCEL_WAKEUP
    }

    public static final class Effect {
        public final EffectType type;
        public final long timerGeneration;
        public final long deadlineMillis;

        private Effect(EffectType type, long timerGeneration, long deadlineMillis) {
            this.type = Objects.requireNonNull(type, "type");
            this.timerGeneration = timerGeneration;
            this.deadlineMillis = deadlineMillis;
        }

        private static Effect action(EffectType type) {
            return new Effect(type, 0L, -1L);
        }

        private static Effect timer(EffectType type, long generation, long deadlineMillis) {
            return new Effect(type, generation, deadlineMillis);
        }
    }

    public static final class State {
        public final Phase phase;
        public final boolean classicConnected;
        public final IphoneTransportRecoveryStateV2 route;
        public final int recoveryCommands;
        public final long timerGeneration;
        public final long deadlineMillis;

        private State(Phase phase, boolean classicConnected,
                      IphoneTransportRecoveryStateV2 route, int recoveryCommands,
                      long timerGeneration, long deadlineMillis) {
            this.phase = Objects.requireNonNull(phase, "phase");
            this.classicConnected = classicConnected;
            this.route = Objects.requireNonNull(route, "route");
            this.recoveryCommands = Math.max(0, recoveryCommands);
            this.timerGeneration = timerGeneration;
            this.deadlineMillis = deadlineMillis;
        }

        public static State initial() {
            return new State(Phase.NO_CLASSIC, false,
                    IphoneTransportRecoveryStateV2.NO_OWNER, 0, 0L, -1L);
        }

        public boolean hasWakeup() {
            return deadlineMillis >= 0L;
        }
    }

    public static final class Transition {
        public final State state;
        public final List<Effect> effects;

        private Transition(State state, List<Effect> effects) {
            this.state = Objects.requireNonNull(state, "state");
            this.effects = Collections.unmodifiableList(new ArrayList<>(effects));
        }
    }

    private ClassicAncsRecoveryPolicy() { }

    public static Transition observe(State previous, boolean classicConnected,
                                     IphoneTransportRecoveryStateV2 route,
                                     long nowMillis) {
        return observe(previous, classicConnected, route, nowMillis, NO_JITTER);
    }

    public static Transition observe(State previous, boolean classicConnected,
                                     IphoneTransportRecoveryStateV2 route,
                                     long nowMillis, DelayJitter jitter) {
        return observe(previous, classicConnected, route, nowMillis, jitter, false);
    }

    /** One shorter wakeup only after confirmed retirement of the last 133 owner. */
    public static Transition observe(State previous, boolean classicConnected,
            IphoneTransportRecoveryStateV2 route, long nowMillis, DelayJitter jitter,
            boolean drainedAfter133) {
        Objects.requireNonNull(previous, "previous");
        Objects.requireNonNull(route, "route");
        Objects.requireNonNull(jitter, "jitter");
        requireNonNegative(nowMillis);
        switch (route) {
            case READY:
                return settle(previous, Phase.READY, classicConnected, route, 0);
            case WAIT_SERVICE_CHANGED:
                return settle(previous, Phase.WAIT_SERVICE_CHANGED,
                        classicConnected, route, previous.recoveryCommands);
            case WAIT_AUTHORIZATION:
                return settle(previous, Phase.WAIT_AUTHORIZATION,
                        classicConnected, route, previous.recoveryCommands);
            case PROGRESSING:
                return settle(previous, Phase.ACQUIRING,
                        classicConnected, route, previous.recoveryCommands);
            case NO_OWNER:
            case OWNER_DOWN:
                return observeDown(previous, classicConnected, route, nowMillis,
                        drainedAfter133 && route == IphoneTransportRecoveryStateV2.OWNER_DOWN
                                ? base -> Math.min(FIRST_BACKOFF_MS, jitter.apply(FIRST_BACKOFF_MS))
                                : jitter);
            default:
                throw new AssertionError(route);
        }
    }

    /**
     * A typed enrollment refusal is independent of the last GATT lifecycle. An inevitable
     * FAILED/terminal callback must not turn the refusal into a new dial or timer. Keep
     * Classic presence live for media and other consumers without manufacturing a BLE owner.
     */
    public static Transition awaitEnrollment(State previous, boolean classicConnected,
                                              IphoneTransportRecoveryStateV2 route) {
        return settle(previous, Phase.WAIT_ENROLLMENT, classicConnected, route, 0);
    }

    public static Transition wakeup(State previous, long timerGeneration, long nowMillis) {
        return wakeup(previous, timerGeneration, nowMillis, NO_JITTER);
    }

    public static Transition wakeup(State previous, long timerGeneration, long nowMillis,
                                    DelayJitter jitter) {
        Objects.requireNonNull(previous, "previous");
        Objects.requireNonNull(jitter, "jitter");
        requireNonNegative(nowMillis);
        if (!previous.hasWakeup()
                || timerGeneration != previous.timerGeneration
                || nowMillis < previous.deadlineMillis
                || !isDown(previous.route)) {
            return unchanged(previous);
        }
        return commandAndArm(previous, previous.classicConnected,
                previous.route, nowMillis, jitter);
    }

    public static long backoffMillisAfter(int recoveryCommands) {
        int completedFast = Math.max(0, recoveryCommands - IMMEDIATE_RECOVERIES);
        int index = Math.min(completedFast, BACKOFF_MS.length - 1);
        return BACKOFF_MS[index];
    }

    private static Transition observeDown(State previous,
                                          boolean classicConnected,
                                          IphoneTransportRecoveryStateV2 route,
                                          long nowMillis, DelayJitter jitter) {
        if (previous.route == route && previous.hasWakeup()) {
            if (previous.classicConnected == classicConnected) return unchanged(previous);
            return new Transition(new State(previous.phase, classicConnected, route,
                    previous.recoveryCommands, previous.timerGeneration,
                    previous.deadlineMillis), Collections.emptyList());
        }
        if (previous.recoveryCommands < IMMEDIATE_RECOVERIES) {
            return commandAndArm(previous, classicConnected, route, nowMillis, jitter);
        }
        return armOnly(previous, classicConnected, route, nowMillis,
                jittered(jitter, backoffMillisAfter(previous.recoveryCommands)));
    }

    private static Transition commandAndArm(State previous,
                                            boolean classicConnected,
                                            IphoneTransportRecoveryStateV2 route,
                                            long nowMillis, DelayJitter jitter) {
        int commands = previous.recoveryCommands == Integer.MAX_VALUE
                ? Integer.MAX_VALUE : previous.recoveryCommands + 1;
        long generation = nextGeneration(previous.timerGeneration);
        long deadline = saturatingAdd(nowMillis,
                jittered(jitter, backoffMillisAfter(commands)));
        List<Effect> effects = new ArrayList<>();
        if (previous.hasWakeup()) {
            effects.add(Effect.timer(EffectType.CANCEL_WAKEUP,
                    previous.timerGeneration, previous.deadlineMillis));
        }
        effects.add(Effect.action(route == IphoneTransportRecoveryStateV2.NO_OWNER
                ? EffectType.ENSURE_ROUTE : EffectType.REQUEST_SAME_ROUTE_RECOVERY));
        effects.add(Effect.timer(EffectType.SCHEDULE_WAKEUP, generation, deadline));
        return new Transition(new State(Phase.RECOVERY_SCHEDULED, classicConnected, route,
                commands, generation, deadline), effects);
    }

    private static Transition armOnly(State previous,
                                      boolean classicConnected,
                                      IphoneTransportRecoveryStateV2 route,
                                      long nowMillis, long delayMillis) {
        long generation = nextGeneration(previous.timerGeneration);
        long deadline = saturatingAdd(nowMillis, delayMillis);
        List<Effect> effects = new ArrayList<>();
        if (previous.hasWakeup()) {
            effects.add(Effect.timer(EffectType.CANCEL_WAKEUP,
                    previous.timerGeneration, previous.deadlineMillis));
        }
        effects.add(Effect.timer(EffectType.SCHEDULE_WAKEUP, generation, deadline));
        return new Transition(new State(Phase.RECOVERY_SCHEDULED, classicConnected, route,
                previous.recoveryCommands, generation, deadline), effects);
    }

    private static long jittered(DelayJitter jitter, long baseDelayMillis) {
        return Math.max(1L, jitter.apply(baseDelayMillis));
    }

    private static Transition settle(State previous, Phase phase, boolean classicConnected,
                                     IphoneTransportRecoveryStateV2 route, int commands) {
        List<Effect> effects = new ArrayList<>();
        long generation = previous.timerGeneration;
        if (previous.hasWakeup()) {
            effects.add(Effect.timer(EffectType.CANCEL_WAKEUP,
                    previous.timerGeneration, previous.deadlineMillis));
            generation = nextGeneration(generation);
        }
        State next = new State(phase, classicConnected, route, commands, generation, -1L);
        return new Transition(next, effects);
    }

    private static Transition unchanged(State state) {
        return new Transition(state, Collections.emptyList());
    }

    private static boolean isDown(IphoneTransportRecoveryStateV2 route) {
        return route == IphoneTransportRecoveryStateV2.NO_OWNER
                || route == IphoneTransportRecoveryStateV2.OWNER_DOWN;
    }

    private static long nextGeneration(long generation) {
        return generation == Long.MAX_VALUE ? 1L : generation + 1L;
    }

    private static long saturatingAdd(long left, long right) {
        if (Long.MAX_VALUE - left < right) return Long.MAX_VALUE;
        return left + right;
    }

    private static void requireNonNegative(long value) {
        if (value < 0L) throw new IllegalArgumentException("time must be non-negative");
    }
}
