/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2.android;

import static dezz.status.widget.phone.transport.v2.android.AncsStackEvidenceV2.*;
import static org.junit.Assert.*;

import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.Test;

public final class AncsStackEvidenceV2Test {
    private static final String PEER = "02:00:00:00:00:AD";
    private static final String OTHER = "02:00:00:00:00:AB";
    private static final long NOW = 1797076830201L;
    private static final String STAMP = "1797076830.201   ";
    private static final String CLIENT = STAMP + "678   912 D BluetoothGatt: "
            + "onClientConnectionState() - status=133 clientIf=7 device=" + PEER + "\r\n";
    private static final String NATIVE = STAMP + "431 990 W bt_bta_gattc: ";
    private static final String NOTICE = NATIVE
            + "bta_gattc_conn_cback: cif=7 connected=0 conn_id=0x0107 reason=0x0100\r\n";
    private static final String TIMER = STAMP + "431 990 D bt_stack: "
            + "L2CAP - l2c_link_timeout() link state 3 first CCB (nil) is_bonding:0\n";
    private static final String OPEN = NATIVE
            + "bta_gattc_open_fail: Cannot establish Connection. conn_id=0. Return GATT_ERROR(133)\n";

    private static AncsStackEvidenceV2 window(long rx) {
        return new AncsStackEvidenceV2(rx - 30010L, rx);
    }

    private static int clientIf(String text, int pid, int status, String peer, long rx) {
        return window(rx).clientIf(text, pid, status, peer);
    }

    private static String logcat(String text, int client, long rx) {
        return window(rx).logcat(text, client);
    }

    private static String connectionEvents(String dump, String peer, long rx) {
        return window(rx).connectionEvents(dump, peer);
    }

    @Test public void nearRowsFromBeforeThisWrapperAreNeverBorrowed() {
        AncsStackEvidenceV2 now = new AncsStackEvidenceV2(NOW + 1, NOW + 10);
        assertEquals(-1, now.clientIf(CLIENT, 678, 133, PEER));
        assertTrue(now.logcat(NOTICE, 7).startsWith("native=no_match"));
        assertEquals("events=no_match", new AncsStackEvidenceV2(NEW_YEAR - 99, NEW_YEAR)
                .connectionEvents(HEADER + ROW, PEER));
    }

    @Test public void frameworkIdRequiresOneExactProcessStatusTimeAndPeer() {
        assertEquals(7, clientIf(CLIENT, 678, 133, PEER, NOW + 100));
        assertEquals(7, clientIf(CLIENT.replace("AD", "ad"), 678, 133, PEER, NOW));
        assertEquals(-1, clientIf(CLIENT, 679, 133, PEER, NOW));
        assertEquals(-1, clientIf(CLIENT, 678, 8, PEER, NOW));
        assertEquals(-1, clientIf(CLIENT, 678, 133, OTHER, NOW));
        assertEquals(-1, clientIf(CLIENT, 678, 133, PEER, NOW + 101));
        assertEquals(-1, clientIf(CLIENT, 678, 133, PEER, NOW - 1));
        assertEquals(AMBIGUOUS_CLIENT, clientIf(CLIENT + CLIENT, 678, 133, PEER, NOW));
        assertEquals(-1, clientIf(CLIENT.replace("If=7", "If=256"), 678, 133, PEER, NOW));
        assertEquals(-1, clientIf(CLIENT.replace("BluetoothGatt", "Other"), 678, 133, PEER, NOW));
        assertEquals(-1, clientIf(CLIENT, 678, 133, null, NOW));
    }

    @Test public void nativeNotificationAndOpenFailureCanHaveDifferentIds() {
        String observed = logcat(TIMER + NOTICE + OPEN + CLIENT, 7, NOW + 43);
        assertEquals("native=client_near, native_cif=7, native_conn_id=263, native_reason=256, "
                + "native_age_ms=43, native_notices=1, open_133_near=1, timer_near=1", observed);
        assertEquals(observed.replace("timer_near=1", "timer_near=0"), logcat(NOTICE + OPEN, 7, NOW + 43));
        assertFalse(observed.contains(PEER));
        assertTrue(logcat(OPEN, 7, NOW).startsWith("native=no_match"));
        assertTrue(logcat(NOTICE, -1, NOW).startsWith("native=unassigned, native_cif=7"));
    }

    @Test public void nativeFanOutCannotSelectOneClientOrReason() {
        String second = NOTICE.replace("cif=7", "cif=8").replace("0x0107", "0x0108");
        for (String log : new String[]{NOTICE + second, NOTICE + NOTICE, NOTICE + OPEN + OPEN,
                TIMER + TIMER + NOTICE}) {
            String result = logcat(log, 7, NOW);
            assertTrue(result.startsWith("native=ambiguous"));
            assertFalse(result.contains("native_reason"));
        }
        assertTrue(logcat(second, 7, NOW).startsWith("native=other_client"));
        assertTrue(logcat(NOTICE.replace("0107", "0108"), 7, NOW).startsWith("native=invalid_id"));
        assertTrue(logcat(NOTICE, 7, NOW - 1).startsWith("native=no_match"));
        assertTrue(logcat(NOTICE, 7, NOW + 101).startsWith("native=no_match"));
        assertTrue(logcat(NOTICE.replace("bt_bta_gattc", "Untrusted"), 7, NOW).startsWith("native=no_match"));
    }

    private static final String HEADER = "Connection Events:\r\n";
    private static final String ROW = "  12-31 23:59:59.950 DISCONNECTED " + PEER + " reason=256\r\n";
    private static final long NEW_YEAR = LocalDateTime.of(2027, 1, 1, 0, 0, 0, 50_000_000)
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();

    @Test public void dumpMatchingHandlesYearBoundaryAndKeepsZeroRaw() {
        String dump = "ignored\n" + HEADER + "  01-01 00:00:00.001 CONNECTED    " + OTHER + "\n" + ROW
                + "\r\nSecret\n" + ROW;
        assertEquals("events=peer_near, events_reason=256, events_age_ms=100",
                connectionEvents(dump, PEER, NEW_YEAR));
        assertEquals("events=peer_near, events_reason=0, events_age_ms=100",
                connectionEvents(dump.replace("256", "0").replace("AD", "ad").replace("\r", ""),
                        PEER, NEW_YEAR));
        assertEquals("events=no_match", connectionEvents(dump, PEER, NEW_YEAR + 1));
        assertEquals("events=no_match", connectionEvents(dump, PEER, NEW_YEAR - 101));
        assertEquals("events=other_peer", connectionEvents(dump, OTHER, NEW_YEAR));
    }

    @Test public void repeatedSectionsConcurrentPeersAndDuplicatesAreAmbiguous() {
        String one = HEADER + ROW;
        assertEquals("events=ambiguous", connectionEvents(one + one, PEER, NEW_YEAR));
        assertEquals("events=ambiguous", connectionEvents(one + ROW, PEER, NEW_YEAR));
        assertEquals("events=ambiguous", connectionEvents(one + ROW.replace(PEER, OTHER), PEER, NEW_YEAR));
        assertEquals("events=invalid_reason", connectionEvents(one.replace("256", "65536"), PEER, NEW_YEAR));
        assertEquals("events=no_match", connectionEvents(one.replace("12-31", "13-31"), PEER, NEW_YEAR));
        assertEquals("events=absent", connectionEvents(ROW, PEER, NEW_YEAR));
        assertEquals("events=peer_unknown", connectionEvents(one, null, NEW_YEAR));
    }

    @Test public void unavailableAndOversizedInputsCannotEmitRawData() {
        assertEquals("events=absent", connectionEvents(null, PEER, NEW_YEAR));
        assertEquals("native=absent", logcat(null, 7, NOW));
        assertEquals(-1, clientIf(null, 678, 133, PEER, NOW));
        String big = new String(new char[(1 << 20) + 1]);
        assertEquals("events=oversize", connectionEvents(big, PEER, NEW_YEAR));
        assertEquals("native=oversize", logcat(big, 7, NOW));
        assertEquals(-1, clientIf(big, 678, 133, PEER, NOW));
    }
}
