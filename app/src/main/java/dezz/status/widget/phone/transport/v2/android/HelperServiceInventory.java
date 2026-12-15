/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2.android;

import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattService;

import java.util.List;

import dezz.status.widget.phone.transport.v2.IphoneBleProtocolV2;

/** getService(uuid) returns the first matching service, which cannot identify a Helper. */
public final class HelperServiceInventory {
    final int count;
    final BluetoothGattService unique;

    private HelperServiceInventory(int count, BluetoothGattService service) {
        this.count = count;
        unique = count == 1 ? service : null;
    }

    static HelperServiceInventory inspect(BluetoothGatt gatt) {
        try {
            List<BluetoothGattService> services = gatt == null ? null : gatt.getServices();
            if (services != null) {
                int count = 0;
                BluetoothGattService match = null;
                for (BluetoothGattService service : services) {
                    if (service != null && IphoneBleProtocolV2.HELPER_PERIPHERAL_SERVICE
                            .equals(service.getUuid())) {
                        count++;
                        match = service;
                    }
                }
                return new HelperServiceInventory(count, match);
            }
        } catch (RuntimeException unavailable) {
            // An unreadable inventory is not evidence of an absent Helper or a unique one.
        }
        return new HelperServiceInventory(-1, null);
    }

    public static BluetoothGattService uniqueHelper(BluetoothGatt gatt) {
        return inspect(gatt).unique;
    }

    public static boolean ambiguous(BluetoothGatt gatt) {
        return inspect(gatt).count > 1;
    }
}
