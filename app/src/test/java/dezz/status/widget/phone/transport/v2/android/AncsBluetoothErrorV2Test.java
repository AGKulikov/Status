/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2.android;

import dezz.status.widget.phone.transport.v2.AncsCallbackDiagnosticsV2.Event;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public final class AncsBluetoothErrorV2Test {
    @Test public void requestNotSupportedIsAnAttStatusOnly() {
        for (Event event : new Event[]{Event.READ, Event.WRITE, Event.DESCRIPTOR}) {
            String refusal = AncsBluetoothErrorV2.describe(event, 6, 0);
            assertTrue(refusal.contains("status_name=ATT_REQUEST_NOT_SUPPORTED"));
            assertTrue(refusal.contains("cause=unknown"));
        }
        assertEquals("SCAN_FAILED_SCANNING_TOO_FREQUENTLY", AncsBluetoothErrorV2.scanName(6));
        assertTrue(AncsBluetoothErrorV2.describe(Event.CONNECTION, 6, 0).contains("status_name=unknown"));
        assertTrue(AncsBluetoothErrorV2.describe(Event.WRITE, 133, 0).contains("status_name=GATT_ERROR"));
    }
}
