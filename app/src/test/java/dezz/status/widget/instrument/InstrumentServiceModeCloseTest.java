/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.instrument;

import org.junit.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import static dezz.status.widget.instrument.InstrumentPanelCloseCoordinator.Owner;
import static org.junit.Assert.*;

/** A process transition must wait for the real close result, including asynchronous failures. */
public final class InstrumentServiceModeCloseTest {
    private static final class Panel implements InstrumentPanelCloseCoordinator.Host,
            InstrumentPanelLaunchCoordinator.Scheduler {
        final InstrumentPanelCloseCoordinator close = new InstrumentPanelCloseCoordinator(this, this);
        final ArrayDeque<Runnable> deadlines = new ArrayDeque<>(), retries = new ArrayDeque<>();
        final List<Boolean> results = new ArrayList<>();
        Consumer<Owner> owner;
        Consumer<Boolean> release;
        BooleanSupplier allowed;
        boolean removed, tokenRevoked, unavailable;
        int reads;

        public long now() { return 0L; }
        public void after(long delay, Runnable task) {
            (delay == InstrumentPanelCloseCoordinator.DEADLINE_MS ? deadlines : retries).add(task);
        }
        public void finishPanel() { removed = true; }
        public void revokeToken(BooleanSupplier current, Runnable done) {
            assertTrue(removed && current.getAsBoolean());
            tokenRevoked = true;
            done.run();
        }
        public void readOwner(BooleanSupplier current, Consumer<Owner> done) {
            assertTrue(tokenRevoked && current.getAsBoolean());
            if (unavailable) throw new java.util.concurrent.RejectedExecutionException();
            reads++;
            owner = done;
        }
        public void restoreDim(BooleanSupplier current, Consumer<Boolean> done) {
            allowed = current;
            release = done;
        }
        public void trace(String message) {}
        void start() { close.close(results::add); }
    }

    @Test public void completionWaitsForReleaseAndReportsReadback() {
        for (boolean verified : new boolean[]{true, false}) {
            Panel panel = new Panel();
            panel.start();
            assertTrue(panel.removed);
            assertTrue(panel.close.isPending());
            panel.owner.accept(Owner.FREE);
            assertTrue(panel.results.isEmpty());
            panel.release.accept(verified);
            panel.deadlines.remove().run();
            assertFalse(panel.close.isPending());
            assertEquals(Collections.singletonList(verified), panel.results);
        }
    }

    @Test public void knownOtherOwnerIsPreservedWithoutAWrite() {
        Panel panel = new Panel();
        panel.start();
        panel.owner.accept(Owner.UNKNOWN);
        panel.retries.remove().run();
        panel.owner.accept(Owner.OTHER);
        assertNull(panel.release);
        assertEquals(Collections.singletonList(true), panel.results);
    }

    @Test public void unreadableOwnerAndUnavailableQueueReportFailure() {
        for (boolean unavailable : new boolean[]{true, false}) {
            Panel panel = new Panel();
            panel.unavailable = unavailable;
            panel.start();
            if (!unavailable) {
                panel.owner.accept(Owner.UNKNOWN);
                while (!panel.retries.isEmpty()) {
                    panel.retries.remove().run();
                    panel.owner.accept(Owner.UNKNOWN);
                }
                assertEquals(InstrumentPanelCloseCoordinator.MAX_OWNER_READS, panel.reads);
            }
            assertNull(panel.release);
            assertEquals(Collections.singletonList(false), panel.results);
        }
    }

    @Test public void cancelOrTimeoutRejectsLateDimCallback() {
        for (boolean timeout : new boolean[]{true, false}) {
            Panel panel = new Panel();
            panel.start();
            panel.owner.accept(Owner.FREE);
            if (timeout) panel.deadlines.remove().run();
            else panel.close.cancel();
            assertFalse(panel.allowed.getAsBoolean());
            panel.release.accept(true);
            assertEquals(Collections.singletonList(false), panel.results);
        }
    }

    @Test public void replacementInvalidatesPreviousOwnerQueryAndDeadline() {
        Panel panel = new Panel();
        panel.start();
        Consumer<Owner> old = panel.owner;
        panel.start();
        old.accept(Owner.FREE);
        panel.deadlines.remove().run();
        assertNull(panel.release);
        panel.owner.accept(Owner.OTHER);
        assertEquals(Arrays.asList(false, true), panel.results);
    }
}
