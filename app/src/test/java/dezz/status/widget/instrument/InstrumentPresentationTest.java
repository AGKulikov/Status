/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.instrument;
import org.junit.Test;
import static org.junit.Assert.*;

public final class InstrumentPresentationTest {
    private final InstrumentPresentation state = new InstrumentPresentation(s -> {});

    @Test public void fieldTimingsAndBothOrdersOfFrameAndPermission() {
        for (long delay : new long[]{276, 280, 281, 304, 425}) {
            for (boolean replyFirst : new boolean[]{true, false}) {
                long token = state.begin(12000, "test");
                if (replyFirst) state.permission(12000 + delay);
                state.sent(token, true);
                if (!replyFirst) state.drawn(token);
                assertFalse(state.matched());
                if (replyFirst) state.drawn(token);
                else state.permission(12000 + delay);
                assertTrue(state.matched());
            }
        }
    }

    @Test public void vehicleReturnNeedsADrawAfterTheNewSendEvenWhenSdkRepliesSynchronously() {
        long ticket = state.begin(10_000, "vehicle_return");
        state.permission(10_010);
        assertEquals(0, state.currentFrameTicket());
        state.drawn(ticket);
        state.sent(ticket, true);
        assertFalse(state.matched());
        assertEquals(ticket, state.currentFrameTicket());
        state.drawn(ticket);
        assertTrue(state.matched());
    }

    @Test public void staleOrVeryLatePermissionCannotConfirmPresentation() {
        long token = state.begin(12000, "test");
        state.sent(token, true);
        state.drawn(token);
        for (int time : new int[]{100, 11999, 12000, 13501}) state.permission(time);
        state.deadline(token);
        state.permission(12300);
        assertFalse(state.matched());
        assertFalse(state.observing());
    }

    @Test public void delayedColdDrawIsValidOnlyForTheRightAttempt() {
        long old = state.begin(500, "cold");
        state.invalidate(800, "test");
        assertEquals(0, state.begin(700, "stale"));
        long token = state.begin(900, "new");
        state.sent(token, true);
        state.permission(1100);
        state.deadline(token);
        state.drawn(old);
        assertFalse(state.matched());
        state.drawn(token);
        assertTrue(state.matched());
    }

    @Test public void failedLocalSendCannotBeCertifiedByModeOrFrame() {
        long token = state.begin(12000, "test");
        state.sent(token, false);
        state.permission(12280);
        state.drawn(token);
        assertFalse(state.matched());
    }
}
