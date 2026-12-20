// SPDX-License-Identifier: GPL-3.0-or-later
package com.ecarx.xui.adaptapi;

import android.content.Context;
import ecarx.car.ECarXCar;
import ecarx.car.hardware.signal.CarSignalManager;

/** Test-only in-process endpoint. No Binder or network operations. */
public final class ECarXCarProxy {
    public interface ECarXCarProxyMethod {
        void onECarXCarServiceConnected(ECarXCar root, CarSignalManager manager);
        void onECarXCarServiceDeath();
    }

    public static final CarSignalManager signals = new CarSignalManager();
    public static ECarXCarProxyMethod listener;

    public ECarXCarProxy(Context context, ECarXCarProxyMethod callback) { listener = callback; }
    public void initECarXCar() {}
    public CarSignalManager getCarSignalManager() { return signals; }
    public void cleanup() { listener = null; }
}
