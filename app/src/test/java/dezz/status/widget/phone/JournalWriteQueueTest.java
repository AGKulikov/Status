/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.*;

public class JournalWriteQueueTest {
    @Test public void deferredStartRetainsRecordsAndSchedulesExactlyOneDrain() {
        List<Runnable> tasks = new ArrayList<>();
        List<JournalWriteQueue.Operation> saved = new ArrayList<>();
        JournalWriteQueue queue = new JournalWriteQueue(3, tasks::add, saved::addAll, false);
        queue.append("first"); queue.append("second");
        assertTrue(tasks.isEmpty()); assertTrue(saved.isEmpty());
        assertTrue(queue.state().contains("pending=2"));
        queue.start(); queue.start(); queue.append("third");
        assertEquals(1, tasks.size());
        tasks.remove(0).run();
        assertEquals(Arrays.asList("first", "second", "third"), lines(saved));
        assertTrue(queue.state().contains("pending=0"));
        queue.start();
        assertTrue(tasks.isEmpty());
    }

    @Test public void preInitializationClearAndOverflowRetainResetBoundary() {
        List<Runnable> tasks = new ArrayList<>();
        List<JournalWriteQueue.Operation> saved = new ArrayList<>();
        JournalWriteQueue queue = new JournalWriteQueue(2, tasks::add, saved::addAll, false);
        queue.append("old"); queue.resetAndAppend("clear");
        queue.append("after-clear"); queue.append("latest");
        assertTrue(tasks.isEmpty());
        assertTrue(queue.state().contains("pending=2"));
        assertTrue(queue.state().contains("cleared=1"));
        assertTrue(queue.state().contains("dropped=1"));
        queue.start(); tasks.remove(0).run();
        assertEquals(Arrays.asList("after-clear", "latest"), lines(saved));
        assertTrue(saved.get(0).resetBefore);
        assertFalse(saved.get(1).resetBefore);
    }

    @Test public void initializationWithoutTrafficDoesNotScheduleWork() {
        List<Runnable> tasks = new ArrayList<>();
        JournalWriteQueue queue = new JournalWriteQueue(1, tasks::add, batch -> {}, false);
        queue.start(); queue.start();
        assertTrue(tasks.isEmpty());
        queue.append("late");
        assertEquals(1, tasks.size());
    }

    @Test public void failedSinkDoesNotRetryForeverAndLaterRecordsStillDrain() {
        List<Runnable> tasks = new ArrayList<>();
        List<String> saved = new ArrayList<>();
        int[] attempts = {0};
        JournalWriteQueue queue = new JournalWriteQueue(2, tasks::add, batch -> {
            if (++attempts[0] == 1) throw new IllegalStateException("unavailable");
            saved.addAll(lines(batch));
        }, false);
        queue.append("failed"); queue.start(); tasks.remove(0).run();
        assertEquals(1, attempts[0]); assertTrue(tasks.isEmpty());
        assertTrue(queue.state().contains("sink_errors=1"));
        queue.append("recovered"); tasks.remove(0).run();
        assertEquals(Arrays.asList("recovered"), saved);
        assertEquals(2, attempts[0]);
    }

    @Test public void rejectedStartupSchedulingRetainsBatchForNextProducer() {
        List<Runnable> tasks = new ArrayList<>();
        List<JournalWriteQueue.Operation> saved = new ArrayList<>();
        int[] attempts = {0};
        JournalWriteQueue queue = new JournalWriteQueue(2, task -> {
            if (++attempts[0] == 1) throw new IllegalStateException("rejected");
            tasks.add(task);
        }, saved::addAll, false);
        queue.append("first"); queue.start();
        assertTrue(queue.state().contains("pending=1"));
        assertTrue(queue.state().contains("schedule_errors=1"));
        queue.append("second"); tasks.remove(0).run();
        assertEquals(Arrays.asList("first", "second"), lines(saved));
    }

    @Test public void appendDuringSinkWriteStaysWithinTheSameDrain() {
        List<Runnable> tasks = new ArrayList<>();
        List<String> saved = new ArrayList<>();
        JournalWriteQueue[] holder = new JournalWriteQueue[1];
        holder[0] = new JournalWriteQueue(2, tasks::add, batch -> {
            saved.addAll(lines(batch));
            if (saved.size() == 1) holder[0].append("during-write");
        }, false);
        holder[0].append("early"); holder[0].start(); tasks.remove(0).run();
        assertEquals(Arrays.asList("early", "during-write"), saved);
        assertTrue(tasks.isEmpty());
    }

    private static List<String> lines(List<JournalWriteQueue.Operation> operations) {
        List<String> result = new ArrayList<>();
        for (JournalWriteQueue.Operation operation : operations) result.add(operation.line);
        return result;
    }
}
