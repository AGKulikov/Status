// SPDX-License-Identifier: GPL-3.0-or-later
package ecarx.car.hardware.signal;

import ecarx.car.hardware.ECarXCarPropertyValue;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/** A deliberately small simulated slice of the API referenced by EcarxSignalFallback. */
public final class CarSignalManager {
    public interface CarSignalEventCallback {
        void onChangeEvent(ECarXCarPropertyValue event);
        void onErrorEvent(int property, int area);
    }
    public record Registration(CarSignalEventCallback callback, Set<Integer> filter) {}
    public final BlockingQueue<Registration> registered = new LinkedBlockingQueue<>();
    public final BlockingQueue<CarSignalEventCallback> removed = new LinkedBlockingQueue<>();
    public final BlockingQueue<Integer> reads = new LinkedBlockingQueue<>();
    public final java.util.Map<Integer,Integer> initial = new java.util.concurrent.ConcurrentHashMap<>();

    public void registerCallback(CarSignalEventCallback callback, SignalFilter filter) {
        registered.add(new Registration(callback, Set.copyOf(filter.ids)));
    }
    public void unregisterCallback(CarSignalEventCallback callback) { removed.add(callback); }
    public int getSignalValue(int id) {
        reads.add(id);
        Integer value = initial.remove(id);
        if (value == null) throw new IllegalStateException("sample unavailable");
        return value;
    }
}
