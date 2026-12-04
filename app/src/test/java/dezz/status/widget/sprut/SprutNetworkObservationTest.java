/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

public class SprutNetworkObservationTest {
    @Test public void pendingAndDisabledNeverRegisterOrInspectNetwork() {
        Fixture f = new Fixture();
        f.state = SprutNetworkObservation.State.PENDING;
        f.start(); f.worker.advance(5000);
        assertEquals(0, f.registrations);
        f.observation.event(() -> { throw new AssertionError("private network read"); });
        assertTrue(f.records.isEmpty());
        assertEquals(2, f.worker.tasks.size()); // Deadline + one gate poll, no accumulated work.
        f.state = SprutNetworkObservation.State.DISABLED;
        f.worker.advance(250);
        assertTrue(f.worker.stopped);
        assertEquals(0, f.registrations);
        assertTrue(f.records.isEmpty());
    }

    @Test public void pendingBecomesEnabledThenStopsAtTheOriginalFiniteDeadline() {
        Fixture f = new Fixture(); f.state = SprutNetworkObservation.State.PENDING; f.start();
        f.worker.advance(1000);
        f.state = SprutNetworkObservation.State.ENABLED; f.worker.advance(250);
        assertEquals(1, f.registrations);
        f.worker.advance(SprutNetworkObservation.WINDOW_MS - 1250);
        assertEquals(1, f.unregistrations);
        assertTrue(f.worker.stopped);
        assertTrue(f.records.get(f.records.size() - 1).contains("reason=window_end"));
    }

    @Test public void callbackFloodIsBoundedWithoutPerEventQueuedWork() {
        Fixture f = new Fixture(); f.start();
        AtomicInteger metadata = new AtomicInteger();
        for (int i = 0; i < 10000; i++) f.observation.event(() -> {
            metadata.incrementAndGet(); return "stage=event";
        });
        assertEquals(22, metadata.get());
        assertEquals(SprutNetworkObservation.MAX_EVENTS, f.records.size());
        assertEquals(1, f.unregistrations);
        assertEquals(0, f.worker.tasks.size());
        assertTrue(f.records.get(23).contains("reason=event_limit"));
    }

    @Test public void disabledOrStaleGenerationStopsBeforeMetadataExtraction() {
        Fixture f = new Fixture(); f.start();
        f.state = SprutNetworkObservation.State.DISABLED;
        f.observation.event(() -> { throw new AssertionError("network extraction after disable"); });
        assertEquals(1, f.records.size()); // Only the earlier enabled start.
        assertEquals(1, f.unregistrations);
        assertTrue(f.worker.stopped);
    }

    @Test public void gateIsRecheckedAfterMetadataAndBeforeSink() {
        Fixture f = new Fixture(); f.start();
        f.observation.event(() -> { f.state = SprutNetworkObservation.State.DISABLED; return "must_not_emit"; });
        assertEquals(1, f.records.size());
        assertEquals(1, f.unregistrations);
    }

    @Test public void closeImmediatelyRejectsQueuedCallbacksAndUnregistersOnWorker() {
        Fixture f = new Fixture(); f.start();
        f.observation.close();
        assertEquals(0, f.unregistrations);
        f.observation.event(() -> { throw new AssertionError("late callback"); });
        f.worker.advance(0);
        assertEquals(1, f.unregistrations);
        assertTrue(f.worker.stopped);
        f.observation.close(); f.worker.advance(0);
        assertEquals(1, f.unregistrations);
    }

    @Test public void registrationFailureStillCleansUpAndNeverAffectsCaller() {
        Fixture f = new Fixture(); f.registrationFails = true; f.start();
        assertEquals(1, f.registrations); assertEquals(1, f.unregistrations);
        assertTrue(f.worker.stopped);
        assertEquals(1, f.records.size());
        assertTrue(f.records.get(0).contains("reason=unavailable"));
        assertFalse(f.records.get(0).contains("secret"));
    }

    @Test public void metadataFailureAndUnregisterFailureRemainFailOpen() {
        Fixture f = new Fixture(); f.start(); f.unregisterFails = true;
        f.observation.event(() -> { throw new LinkageError("secret network data"); });
        assertTrue(f.worker.stopped);
        assertEquals(1, f.unregistrations);
        assertTrue(f.records.get(1).contains("reason=unavailable"));
        assertFalse(f.records.get(1).contains("secret"));
    }

    private static final class Fixture {
        final FakeWorker worker = new FakeWorker();
        final List<String> records = new ArrayList<>();
        SprutNetworkObservation.State state = SprutNetworkObservation.State.ENABLED;
        int registrations, unregistrations;
        boolean registrationFails, unregisterFails;
        final SprutNetworkObservation observation = new SprutNetworkObservation(worker,
                new SprutNetworkObservation.Registration() {
                    public void register() { registrations++; if (registrationFails) throw new SecurityException("secret"); }
                    public void unregister() { unregistrations++; if (unregisterFails) throw new LinkageError("secret"); }
                }, () -> state, records::add);
        void start() { observation.start(); worker.advance(0); }
    }
    private static final class FakeWorker implements SprutNetworkObservation.Worker {
        long now; boolean stopped;
        final PriorityQueue<Task> tasks = new PriorityQueue<>(Comparator.comparingLong(t -> t.at));
        public void post(Runnable task, long delay) { if (!stopped) tasks.add(new Task(now + delay, task)); }
        public void stop() { stopped = true; tasks.clear(); }
        void advance(long delta) {
            long end = now + delta;
            while (!tasks.isEmpty() && tasks.peek().at <= end) {
                Task task = tasks.remove(); now = task.at; task.run.run();
            }
            now = end;
        }
    }
    private static final class Task {
        final long at; final Runnable run;
        Task(long at, Runnable run) { this.at = at; this.run = run; }
    }
}
