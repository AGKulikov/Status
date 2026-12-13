/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertFalse;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Base64;
import java.util.zip.DeflaterOutputStream;

import org.junit.Test;

/** Synthetic btsnooz v2 fixtures. No phone or vehicle captures. */
public final class AncsHciSummaryV2Test {
    private static final String PEER = "02:00:00:00:00:01";
    private static final long START = 1797095314000L, END = START + 30017L;
    private static final String BEGIN = "--- BEGIN:BTSNOOP_LOG_SUMMARY (";
    private static final String FOOTER = "\n--- END:BTSNOOP_LOG_SUMMARY ---\n";
    // Independently encoded 5-packet transaction, with host cancellation at +30013 ms.
    static final String CANCEL = BEGIN + "109 bytes in) ---\n"
            + "ApiGm91yYgYAeJyTZZBlAAEFXgXJBAYDIIsRxGVikGDQANITwDx2IHzBzMAgwM/CwMirwMLAwpDw6SSj"
            + "Ap8CQoqPhRHIFQNCMNdOmJGJAR0AAOOOCIY=" + FOOTER;
    private static final String CREATE = "0d201960003000000001000000000200180028000000900100000000";
    private static final String ACCEPT = "0f0400010d20";
    private static final String FAIL = "3e13013e0000000000000000000000000000000000";

    private final ByteBuffer records = ByteBuffer.allocate(4096).order(ByteOrder.LITTLE_ENDIAN);

    private void packet(int deltaMs, int type, String payload) {
        short n = (short) (1 + payload.length() / 2);
        records.putShort(n).putShort(n).putInt(deltaMs * 1000).put((byte) type);
        for (int i = 0; i < payload.length(); i += 2) {
            records.put((byte) Integer.parseInt(payload.substring(i, i + 2), 16));
        }
    }

    private String dump() throws IOException { return dump(END); }

    private String dump(long end) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(ByteBuffer.allocate(9).order(ByteOrder.LITTLE_ENDIAN)
                .put((byte) 2).putLong(end * 1000).array());
        try (DeflaterOutputStream zip = new DeflaterOutputStream(out)) {
            zip.write(records.array(), 0, records.position());
        }
        return BEGIN + records.position() + " bytes in) ---\n"
                + Base64.getEncoder().encodeToString(out.toByteArray()) + FOOTER;
    }

    private String summary(String input) {
        return AncsHciSummaryV2.summarize(input, PEER, START, END);
    }

    @Test public void cancelSequenceRequiresAllFiveEventsAndReturnsOnlyWhitelistedFields() {
        String text = "Private name and keys\n" + CANCEL.replace("\n", "\r\n") + "other content";
        assertEquals("hci=cancel_sequence, hci_status=0x00, hci_complete=0x02, "
                + "hci_cancel_after_ms=30013, hci_before_callback_ms=2", summary(text));
    }

    @Test public void mismatchedPeerOldCallbacksAndInvalidClockDoNotBind() {
        assertEquals("hci=unmatched", AncsHciSummaryV2.summarize(CANCEL, "02:00:00:00:00:02", START, END));
        assertEquals("hci=stale", AncsHciSummaryV2.summarize(CANCEL, PEER, START, END + 99));
        assertEquals("hci=unavailable", AncsHciSummaryV2.summarize(CANCEL, PEER, END, START));
        assertEquals("hci=unavailable", AncsHciSummaryV2.summarize(CANCEL, null, START, END));
        assertEquals("hci=ambiguous", AncsHciSummaryV2.summarize(CANCEL, PEER, START + 1, END));
    }

    @Test public void noGuessOnMissingTruncatedOversizeOrMultipleSections() {
        assertEquals("hci=absent", summary("no records"));
        assertEquals("hci=invalid", summary(CANCEL.substring(0, CANCEL.length() - 11)));
        assertEquals("hci=invalid", summary(CANCEL.replace("ApiG", "A!iG")));
        assertEquals("hci=invalid", summary(CANCEL.replace("109 bytes", "10 bytes")));
        assertEquals("hci=invalid", summary(CANCEL.replace("109 bytes", "262145 bytes")));
        assertEquals("hci=invalid", summary(CANCEL.replace("CIY=", "CIYx")));
        assertEquals("hci=ambiguous", summary(CANCEL + CANCEL));
        assertEquals("hci=invalid", summary("unrelated line" + CANCEL));
        assertEquals("hci=invalid", summary(CANCEL.trim() + "unrelated footer"));
    }

    @Test public void rejectionIsNotAConnectionCompleteStatus() throws IOException {
        packet(0, 0x20, CREATE);
        packet(3, 0x10, "0f040c010d20");
        assertEquals("hci=command_rejected, hci_status=0x0c, hci_before_callback_ms=0", summary(dump()));
    }

    @Test public void failureCanHaveAnEmptyAddressAndAnEvictedFirstDelta() throws IOException {
        // The ACL record is deliberately truncated to its header in the ring.
        records.putShort((short) 5).putShort((short) 23).putInt(50000000)
                .put((byte) 0x11).putShort((short) 1).putShort((short) 18);
        packet(1, 0x20, CREATE);
        packet(2, 0x10, ACCEPT);
        packet(100, 0x10, FAIL);
        assertEquals("hci=le_complete, hci_status=0x00, hci_complete=0x3e, hci_before_callback_ms=0",
                summary(dump()));
    }

    @Test public void extendedCreateAndEnhancedCompleteAreMatchedByOpcode() throws IOException {
        packet(0, 0x20, "43201a00000001000000000201" + "00000000000000000000000000000000");
        packet(2, 0x10, "0f0400014320");
        packet(100, 0x10, "3e1f0a0040000000010000000002" + "00000000000000000000000000000000000000");
        assertTrue(summary(dump()).contains("hci_complete=0x00"));
    }

    @Test public void conflictingCreateOrDuplicateCompletionIsAmbiguous() throws IOException {
        packet(0, 0x20, CREATE);
        packet(1, 0x10, ACCEPT);
        packet(1, 0x10, FAIL);
        packet(2, 0x10, FAIL);
        assertEquals("hci=ambiguous", summary(dump()));
        records.clear();
        packet(0, 0x20, CREATE);
        packet(1, 0x20, CREATE);
        assertEquals("hci=ambiguous", summary(dump()));
    }

    @Test public void missingCancelAckAndConflictingTerminalAreNotProof() throws IOException {
        packet(0, 0x20, CREATE);
        packet(1, 0x10, ACCEPT);
        packet(8, 0x20, "0e2000");
        assertEquals("hci=incomplete", summary(dump()));
        packet(1, 0x10, "0e04010e2000");
        packet(1, 0x10, FAIL);
        assertEquals("hci=ambiguous", summary(dump()));
    }

    @Test public void filteredCreateAndMalformedPacketsAreRejected() throws IOException {
        packet(0, 0x20, CREATE.replace("30000000", "30000100"));
        packet(1, 0x10, ACCEPT);
        packet(8, 0x10, FAIL);
        assertEquals("hci=unmatched", summary(dump()));
        packet(1, 0x10, "3e1301");
        assertEquals("hci=invalid", summary(dump()));
    }

    private String post(long end) throws IOException {
        return AncsHciSummaryV2.summarize(dump(end), PEER, START, END, false, true);
    }

    private void pending() {
        packet(0, 0x20, CREATE);
        packet(3, 0x10, ACCEPT);
    }

    @Test public void delayedCancellationTracesEveryStepAcross133WithoutAttributingCause() throws IOException {
        pending();
        packet(30011, 0x20, "0e2000");
        packet(8, 0x10, "0e04010e2000");
        packet(1, 0x10, FAIL.replace("3e13013e", "3e130102"));
        String text = post(END + 6);
        assertTrue(text, text.startsWith("hci=cancel_sequence, hci_status=0x00, hci_complete=0x02"));
        assertTrue(text, text.contains("hci_after_callback_ms=6"));
        assertTrue(text, text.contains("hci_create_at_ms=0, hci_command_status_at_ms=3, "
                + "hci_cancel_at_ms=30014, hci_cancel_ack_at_ms=30022, hci_terminal_at_ms=30023"));
        assertFalse(text.contains("cause="));
        assertEquals("hci=incomplete", summary(dump(END + 6)));
        String context = AncsHciSummaryV2.summarize(dump(END + 6), PEER, START, END, true, true);
        assertTrue(context, context.contains("hci_last_step=CANCEL_SENT"));
        assertFalse(context.contains("complete="));
    }

    @Test public void followOnlyAnAlreadyAcceptedRequestAndStopAtFiveHundredMillis() throws IOException {
        pending();
        packet(30513, 0x10, FAIL);
        assertTrue(post(END + 500).contains("hci_after_callback_ms=500"));
        String beyond = post(END + 501);
        assertTrue(beyond, beyond.startsWith("hci=incomplete, hci_last_step=ACCEPTED"));
        assertFalse(beyond.contains("hci_complete="));
        records.clear();
        packet(0, 0x20, CREATE);
        packet(101, 0x10, ACCEPT);
        packet(1, 0x10, FAIL);
        assertTrue(post(END + 2).startsWith("hci=incomplete, hci_last_step=COMMAND"));
        assertEquals("hci=unmatched", post(END + 200));
    }

    @Test public void newCreateOrForeignPeerCannotCompleteTheEarlierAttempt() throws IOException {
        pending();
        packet(30016, 0x20, CREATE);
        packet(1, 0x10, FAIL);
        assertTrue(post(END + 3).startsWith("hci=ambiguous, hci_conflict=another_create"));
        records.clear();
        pending();
        packet(30016, 0x10, "3e1301004000000002000000000200000000000000");
        String text = post(END + 2);
        assertTrue(text, text.startsWith("hci=ambiguous, hci_conflict=other_peer"));
        assertFalse(text.contains("hci_complete="));
        records.clear();
        pending();
        packet(30016, 0x10, "3e13013e0000000002000000000200000000000000");
        assertTrue(post(END + 2).startsWith("hci=ambiguous, hci_conflict=other_peer"));
    }

    @Test public void duplicateTerminalOrWrongCancelAckCannotReportCancellation() throws IOException {
        pending();
        packet(30015, 0x10, FAIL);
        packet(1, 0x10, FAIL);
        assertTrue(post(END + 2).startsWith("hci=ambiguous, hci_conflict=completion_order"));
        records.clear();
        pending();
        packet(30015, 0x20, "0e2000");
        packet(1, 0x10, "0e04010e200c");
        assertTrue(post(END + 2).startsWith("hci=ambiguous, hci_conflict=cancel_ack"));
    }
}
