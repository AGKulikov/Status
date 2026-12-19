/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

import static dezz.status.widget.phone.transport.v2.ClassicAncsRecoveryPolicy.EffectType.CANCEL_WAKEUP;
import static dezz.status.widget.phone.transport.v2.ClassicAncsRecoveryPolicy.EffectType.ENSURE_ROUTE;
import static dezz.status.widget.phone.transport.v2.ClassicAncsRecoveryPolicy.EffectType.REQUEST_SAME_ROUTE_RECOVERY;
import static dezz.status.widget.phone.transport.v2.ClassicAncsRecoveryPolicy.EffectType.SCHEDULE_WAKEUP;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class ClassicAncsRecoveryPolicyTest {
    @Test public void refusalCancelsQueuedRecoveryEvenWhenClassicOrOwnershipChanges() {
        ClassicAncsRecoveryPolicy.State armed = observe(ClassicAncsRecoveryPolicy.State.initial(),
                true, IphoneTransportRecoveryStateV2.OWNER_DOWN, 0).state;
        assertTrue(armed.hasWakeup());
        ClassicAncsRecoveryPolicy.Transition block = ClassicAncsRecoveryPolicy.awaitEnrollment(
                armed, true, IphoneTransportRecoveryStateV2.OWNER_DOWN);
        assertEquals(1, block.effects.size());
        assertEquals(CANCEL_WAKEUP, block.effects.get(0).type);
        assertEquals(armed.timerGeneration, block.effects.get(0).timerGeneration);
        for (int i = 0; i < 1000; i++) {
            block = ClassicAncsRecoveryPolicy.awaitEnrollment(block.state, (i & 1) == 0,
                    (i & 2) == 0 ? IphoneTransportRecoveryStateV2.NO_OWNER
                            : IphoneTransportRecoveryStateV2.OWNER_DOWN);
            assertTrue(block.effects.isEmpty());
            assertFalse(block.state.hasWakeup());
            assertEquals(ClassicAncsRecoveryPolicy.Phase.WAIT_ENROLLMENT, block.state.phase);
            assertTrue(ClassicAncsRecoveryPolicy.wakeup(block.state, armed.timerGeneration,
                    100000L+i).effects.isEmpty());
        }
        ClassicAncsRecoveryPolicy.State resumed = observe(block.state, true,
                IphoneTransportRecoveryStateV2.PROGRESSING, 110000L).state;
        assertEquals(ClassicAncsRecoveryPolicy.Phase.READY, observe(resumed, true,
                IphoneTransportRecoveryStateV2.READY, 110100L).state.phase);
    }

    @Test public void initialNoOwnerWhileClassicUpStartsRouteImmediately() {
        ClassicAncsRecoveryPolicy.Transition transition = observe(
                ClassicAncsRecoveryPolicy.State.initial(), true,
                IphoneTransportRecoveryStateV2.NO_OWNER, 1_000L);

        assertEquals(1, transition.state.recoveryCommands);
        assertEquals(ENSURE_ROUTE, transition.effects.get(0).type);
        assertEquals(SCHEDULE_WAKEUP, transition.effects.get(1).type);
    }

    @Test public void secondOwnerDownIsImmediateThenThirdWaitsForBackoff() {
        ClassicAncsRecoveryPolicy.State state = observe(
                ClassicAncsRecoveryPolicy.State.initial(), true,
                IphoneTransportRecoveryStateV2.NO_OWNER, 1_000L).state;
        state = observe(state, true, IphoneTransportRecoveryStateV2.PROGRESSING, 1_001L).state;

        ClassicAncsRecoveryPolicy.Transition second = observe(
                state, true, IphoneTransportRecoveryStateV2.OWNER_DOWN, 2_000L);
        assertEquals(2, second.state.recoveryCommands);
        assertEquals(REQUEST_SAME_ROUTE_RECOVERY, second.effects.get(0).type);

        state = observe(second.state, true,
                IphoneTransportRecoveryStateV2.PROGRESSING, 2_001L).state;
        ClassicAncsRecoveryPolicy.Transition third = observe(
                state, true, IphoneTransportRecoveryStateV2.OWNER_DOWN, 3_000L);
        assertEquals(2, third.state.recoveryCommands);
        assertEquals(1, third.effects.size());
        assertEquals(SCHEDULE_WAKEUP, third.effects.get(0).type);
        assertEquals(3_000L + ClassicAncsRecoveryPolicy.FIRST_BACKOFF_MS,
                third.state.deadlineMillis);
    }

    @Test public void dueWakeupsContinueIndefinitelyWithCappedBackoff() {
        ClassicAncsRecoveryPolicy.State state = twoCommandsThenDown();
        long now = state.deadlineMillis;
        for (int i = 0; i < 12; i++) {
            ClassicAncsRecoveryPolicy.Transition wake =
                    ClassicAncsRecoveryPolicy.wakeup(state, state.timerGeneration, now);
            assertTrue(wake.effects.stream()
                    .anyMatch(effect -> effect.type == REQUEST_SAME_ROUTE_RECOVERY));
            assertTrue(wake.effects.stream()
                    .anyMatch(effect -> effect.type == SCHEDULE_WAKEUP));
            state = wake.state;
            assertTrue(state.deadlineMillis > now);
            assertTrue(state.deadlineMillis - now <= ClassicAncsRecoveryPolicy.MAX_BACKOFF_MS);
            now = state.deadlineMillis;
        }
        assertEquals(14, state.recoveryCommands);
    }

    @Test public void readyResetsCounterAndCancelsOutstandingWakeup() {
        ClassicAncsRecoveryPolicy.State state = twoCommandsThenDown();
        ClassicAncsRecoveryPolicy.Transition ready = observe(
                state, true, IphoneTransportRecoveryStateV2.READY, 4_000L);

        assertEquals(ClassicAncsRecoveryPolicy.Phase.READY, ready.state.phase);
        assertEquals(0, ready.state.recoveryCommands);
        assertFalse(ready.state.hasWakeup());
        assertEquals(CANCEL_WAKEUP, ready.effects.get(0).type);
    }

    @Test public void retainedOwnerWaitsNeverRequestRecovery() {
        for (IphoneTransportRecoveryStateV2 wait : new IphoneTransportRecoveryStateV2[]{
                IphoneTransportRecoveryStateV2.WAIT_SERVICE_CHANGED,
                IphoneTransportRecoveryStateV2.WAIT_AUTHORIZATION
        }) {
            ClassicAncsRecoveryPolicy.State armed = observe(
                    ClassicAncsRecoveryPolicy.State.initial(), true,
                    IphoneTransportRecoveryStateV2.NO_OWNER, 1_000L).state;
            ClassicAncsRecoveryPolicy.Transition transition = observe(
                    armed, true, wait, 1_001L);
            assertFalse(transition.state.hasWakeup());
            assertFalse(transition.effects.stream().anyMatch(effect ->
                    effect.type == ENSURE_ROUTE
                            || effect.type == REQUEST_SAME_ROUTE_RECOVERY
                            || effect.type == SCHEDULE_WAKEUP));
        }
    }

    @Test public void staleOrEarlyTimerIsIgnored() {
        ClassicAncsRecoveryPolicy.State state = twoCommandsThenDown();
        assertSame(state, ClassicAncsRecoveryPolicy.wakeup(
                state, state.timerGeneration - 1L, state.deadlineMillis).state);
        assertSame(state, ClassicAncsRecoveryPolicy.wakeup(
                state, state.timerGeneration, state.deadlineMillis - 1L).state);
    }

    @Test public void classicLossPreservesAutonomousBackoffAndWakeup() {
        ClassicAncsRecoveryPolicy.State state = twoCommandsThenDown();
        long generation = state.timerGeneration;
        long deadline = state.deadlineMillis;

        ClassicAncsRecoveryPolicy.Transition lost = observe(
                state, false, IphoneTransportRecoveryStateV2.OWNER_DOWN, 4_000L);
        assertEquals(ClassicAncsRecoveryPolicy.Phase.RECOVERY_SCHEDULED, lost.state.phase);
        assertEquals(state.recoveryCommands, lost.state.recoveryCommands);
        assertTrue(lost.state.hasWakeup());
        assertTrue(lost.effects.isEmpty());
        ClassicAncsRecoveryPolicy.Transition due = ClassicAncsRecoveryPolicy.wakeup(
                lost.state, generation, deadline);
        assertTrue(due.effects.stream().anyMatch(effect ->
                effect.type == REQUEST_SAME_ROUTE_RECOVERY));
    }

    @Test public void noClassicNeverGatesInitialOrOwnerDownRecovery() {
        ClassicAncsRecoveryPolicy.Transition initial = observe(
                ClassicAncsRecoveryPolicy.State.initial(), false,
                IphoneTransportRecoveryStateV2.NO_OWNER, 1_000L);
        assertEquals(ENSURE_ROUTE, initial.effects.get(0).type);
        ClassicAncsRecoveryPolicy.Transition down = observe(
                initial.state, false, IphoneTransportRecoveryStateV2.OWNER_DOWN, 2_000L);
        assertTrue(down.effects.stream().anyMatch(effect ->
                effect.type == REQUEST_SAME_ROUTE_RECOVERY));
    }

    private static ClassicAncsRecoveryPolicy.State twoCommandsThenDown() {
        ClassicAncsRecoveryPolicy.State state = observe(
                ClassicAncsRecoveryPolicy.State.initial(), true,
                IphoneTransportRecoveryStateV2.NO_OWNER, 1_000L).state;
        state = observe(state, true,
                IphoneTransportRecoveryStateV2.PROGRESSING, 1_001L).state;
        state = observe(state, true,
                IphoneTransportRecoveryStateV2.OWNER_DOWN, 2_000L).state;
        state = observe(state, true,
                IphoneTransportRecoveryStateV2.PROGRESSING, 2_001L).state;
        return observe(state, true,
                IphoneTransportRecoveryStateV2.OWNER_DOWN, 3_000L).state;
    }

    private static ClassicAncsRecoveryPolicy.Transition observe(
            ClassicAncsRecoveryPolicy.State state, boolean classic,
            IphoneTransportRecoveryStateV2 route, long now) {
        return ClassicAncsRecoveryPolicy.observe(state, classic, route, now);
    }

    @Test public void onlyFirstConfirmedPost133WakeupIsShortened() {
        ClassicAncsRecoveryPolicy.State s = twoCommandsThenDown();
        for (int i = 0; i < 13; i++) {
            s = ClassicAncsRecoveryPolicy.wakeup(s, s.timerGeneration, s.deadlineMillis).state;
        }
        long now = s.deadlineMillis;
        s = observe(s, true, IphoneTransportRecoveryStateV2.PROGRESSING, now).state;
        ClassicAncsRecoveryPolicy.State normal = observe(s, true,
                IphoneTransportRecoveryStateV2.OWNER_DOWN, now).state;
        assertEquals(30_000L, normal.deadlineMillis - now);
        s = ClassicAncsRecoveryPolicy.observe(s,true, IphoneTransportRecoveryStateV2.OWNER_DOWN,
                now, delay -> delay * 12 / 10, true).state;
        assertEquals(5_000L, s.deadlineMillis - now);
        assertSame(s, observe(s, true, IphoneTransportRecoveryStateV2.OWNER_DOWN, now+1).state);
        now = s.deadlineMillis;
        s = ClassicAncsRecoveryPolicy.wakeup(s, s.timerGeneration, now).state;
        assertEquals(30_000L, s.deadlineMillis - now);
    }
}
