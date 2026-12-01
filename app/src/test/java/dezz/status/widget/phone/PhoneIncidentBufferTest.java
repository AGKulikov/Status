/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import org.junit.Test;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

public class PhoneIncidentBufferTest {
    @Test public void failureFreezesBoundedPrehistoryWhenLiveRingContinues() {
        PhoneIncidentBuffer buffer = new PhoneIncidentBuffer();
        List<String> live = new ArrayList<>();
        for (int i = 0; i < 1600; i++) live.add("step-" + i);
        assertTrue(buffer.capture("session/1", "gatt_status_133", 1000, live));
        live.clear(); live.add("after-recovery");
        PhoneIncidentBuffer.Snapshot pinned = buffer.snapshots().get(0);
        assertEquals(128, pinned.lines.size());
        assertEquals("step-1472", pinned.lines.get(0));
        assertEquals("step-1599", pinned.lines.get(127));
        try { pinned.lines.clear(); fail("snapshot is immutable"); }
        catch (UnsupportedOperationException expected) { }
    }

    @Test public void burstFailuresAreCountedAndClearStartsFreshHistory() {
        PhoneIncidentBuffer buffer = new PhoneIncidentBuffer();
        List<String> live = Collections.singletonList("safe-state");
        assertTrue(buffer.capture("a", "timeout", 5000, live));
        for (int i = 1; i <= 20; i++) assertFalse(buffer.capture("ignored", "timeout", 5000 + i, live));
        assertTrue(buffer.state().contains("incident_suppressed=20"));
        assertTrue(buffer.capture("b", "timeout", 35000, live));
        assertTrue(buffer.capture("c", "timeout", 65000, live));
        assertTrue(buffer.capture("d", "timeout", 95000, live));
        assertEquals("b", buffer.snapshots().get(0).id);
        assertTrue(buffer.state().contains("incident_evicted=1"));
        buffer.clear();
        assertTrue(buffer.capture("after-clear", "timeout", 95001, live));
        assertEquals(1, buffer.snapshots().size());
        assertEquals("after-clear", buffer.snapshots().get(0).id);
    }

    @Test public void restartMergeKeepsPreviousSessionWithoutDuplicatingLiveSnapshots() {
        PhoneIncidentBuffer.Snapshot a = snapshot("old/1"), b = snapshot("old/2"), c = snapshot("new/1"), d = snapshot("new/2");
        List<PhoneIncidentBuffer.Snapshot> merged = PhoneIncidentBuffer.merge(Arrays.asList(a, b), Collections.singletonList(c));
        assertEquals(3, merged.size()); assertSame(a, merged.get(0));
        merged = PhoneIncidentBuffer.merge(merged, Arrays.asList(c, d));
        assertEquals(3, merged.size()); assertSame(b, merged.get(0)); assertSame(d, merged.get(2));
    }

    @Test public void oversizedLinesHaveExplicitTruncationEvidence() {
        PhoneIncidentBuffer.Snapshot snapshot = new PhoneIncidentBuffer.Snapshot("a", "failure", 100,
                Collections.singletonList(new String(new char[2000]).replace('\0', 'x')));
        assertTrue(snapshot.lines.get(0).endsWith("[incident_line_truncated=true]"));
        assertTrue(snapshot.lines.get(0).length() < 1100);
    }

    @Test public void cooldownNeverCopiesHistoryAndFailedCopyDoesNotConsumeCapture() {
        PhoneIncidentBuffer buffer = new PhoneIncidentBuffer();
        assertTrue(buffer.capture("first", "timeout", 1000, Collections.emptyList()));
        assertFalse(buffer.capture("ignored", "timeout", 1001, () -> {
            throw new AssertionError("suppressed capture must not touch the history");
        }));
        try {
            buffer.capture("failed", "timeout", 31000, () -> { throw new IllegalStateException("fixture"); });
            fail("copy must fail");
        } catch (IllegalStateException expected) { }
        assertTrue(buffer.capture("retry", "timeout", 31000, Collections.emptyList()));
        assertEquals(2, buffer.snapshots().size());
    }

    private static PhoneIncidentBuffer.Snapshot snapshot(String id) {
        return new PhoneIncidentBuffer.Snapshot(id, "safe-reason", 100, Collections.singletonList("safe-state"));
    }
}
