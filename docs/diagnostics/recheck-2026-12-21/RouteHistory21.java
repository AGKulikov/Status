// SPDX-License-Identifier: GPL-3.0-or-later
package dezz.status.widget.phone.transport.v2;

import static dezz.status.widget.phone.transport.v2.AndroidCentralRoute.*;
import static dezz.status.widget.phone.transport.v2.BleRouteEffect.Type.*;
import java.util.ArrayList;

/** Synthetic listener callbacks. Exercise the public reducer of each tagged build. */
public final class RouteHistory21 {
    static State step(BleRouteTransition<State> t) {
        if (!t.accepted) throw new AssertionError(t.state.phase);
        return t.state;
    }
    static boolean has(BleRouteTransition<State> t, BleRouteEffect.Type effect) {
        return t.effects.stream().anyMatch(e -> e.type == effect);
    }
    static BleRouteTransition<State> inventory(State s, boolean helper) {
        IphoneGattInventoryV2 data = new IphoneGattInventoryV2(
                helper, helper, helper, helper, helper, true, true, true, true, true);
        // Older releases have no exactLiveBond parameter. All cases start before any peer proof.
        var t = servicesDiscovered(s, s.expected, data);
        if (has(t, SUBSCRIBE_GATT_SERVICE_CHANGED)) {
            s = step(t);
            t = serviceChangedSubscribed(s, s.expected, GattResultV2.SUCCESS);
        }
        return t;
    }
    public static void main(String[] args) {
        State s = step(start(new IphoneTransportStartRequest(new BleRouteEpoch(214L, 1L),
                "AA:BB:CC:DD:EE:FF", "", true, 0L, IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY)));
        s = step(startupQuietElapsed(s, s.expected, true));
        s = step(connected(s, s.expected, true));
        long owner = s.activeOwnerId;
        var delays = new ArrayList<Long>();
        long elapsed = 0;
        boolean old = args[0].equals("3.9.0") || args[0].equals("3.8.9");
        for (int n = 1; n <= 23; ++n) {
            assert s.activeOwnerId == owner;
            assert has(inventory(s, true), READ_PEER_PROOF);
            var t = inventory(s, false);
            s = step(t);
            assert !has(t, READ_PEER_PROOF) && !has(t, SUBSCRIBE_ANCS_NOTIFICATION_SOURCE);
            if (has(t, CLOSE_GATT)) {
                assert old && n == 2 && elapsed == 2000 && s.phase == Phase.RETRY_DRAINING;
                var drained = attemptTeardownComplete(s, s.expected);
                assert has(drained, ARM_RETRY);
                System.out.printf("%s checks=%d firstClose=%dms phase=%s afterDrain=%s%n",
                        args[0], n, elapsed, s.phase, step(drained).phase);
                return;
            }
            assert has(t, ARM_DEADLINE);
            long delay = t.effects.stream().filter(e -> e.type == ARM_DEADLINE).findFirst().get().delayMillis;
            if (delays.size() < 7) delays.add(delay);
            if (n == 23) {
                assert !old && s.phase.name().equals("WAIT_HELPER_PUBLICATION");
                assert s.consecutiveFailures == 0 && s.activeOwnerId == owner;
                assert elapsed == (delay == 60000 ? 1262000 : 536000) : elapsed;
                System.out.printf("%s checks=%d nominal=%dms phase=%s sameOwner=true firstDelays=%s next=%dms%n",
                        args[0], n, elapsed, s.phase, delays, delay);
                return;
            }
            s = step(deadline(s, s.expected));
            elapsed += delay;
        }
    }
}
