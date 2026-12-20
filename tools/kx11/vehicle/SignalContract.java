// SPDX-License-Identifier: GPL-3.0-or-later
package dezz.status.widget.car;

import com.ecarx.xui.adaptapi.ECarXCarProxy;
import ecarx.car.hardware.ECarXCarPropertyValue;
import ecarx.car.hardware.signal.CarSignalManager;
import ecarx.car.hardware.signal.SignalFilter;

/**
 * Compile-only check of the vendor methods exercised through reflection.
 * Compiled against the SDK in app/libs/geely, without any simulated vendor types.
 */
final class SignalContract implements CarSignalManager.CarSignalEventCallback {
    @Override public void onChangeEvent(ECarXCarPropertyValue event) {
        int property = event.getPropertyId();
        Object raw = event.getValue();
    }
    @Override public void onErrorEvent(int property, int area) {}

    void check(ECarXCarProxy proxy, int property) throws Exception {
        CarSignalManager manager = proxy.getCarSignalManager();
        SignalFilter filter = new SignalFilter();
        filter.add(property);
        manager.registerCallback(this, filter);
        int raw = manager.getSignalValue(property);
        manager.unregisterCallback(this);
    }
}
