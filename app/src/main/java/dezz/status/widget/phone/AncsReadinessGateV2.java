/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import java.util.Objects;

import dezz.status.widget.phone.transport.v2.IphoneTransportLifecycle;
import dezz.status.widget.phone.transport.v2.BleRouteEpoch;

/**
 * Joins the independently serialized route lifecycle and dual-role coordinator lifecycle.
 *
 * <p>The route must report READY before the coordinator can commit its target, so callbacks are
 * normally observed as route READY followed by coordinator ACTIVE.  Delivery is allowed only
 * after both facts have arrived, regardless of their callback order.</p>
 */
final class AncsReadinessGateV2 {
    private IphoneTransportLifecycle routeLifecycle = IphoneTransportLifecycle.STOPPED;
    private boolean coordinatorActive;
    private boolean radioEnabled = true;
    private BleRouteEpoch routeEpoch;
    private BleRouteEpoch provenEpoch;
    private BleRouteEpoch coordinatorEpoch;
    private BleRouteEpoch retiredEpoch;

    boolean acceptsRoute(BleRouteEpoch epoch) {
        Objects.requireNonNull(epoch, "epoch");
        if (!radioEnabled) {
            retire(epoch);
            return false;
        }
        return !atOrBefore(epoch, retiredEpoch)
                && (routeEpoch == null || epoch.equals(routeEpoch)
                    || !atOrBefore(epoch, routeEpoch));
    }

    boolean onRouteLifecycle(BleRouteEpoch epoch, IphoneTransportLifecycle lifecycle) {
        if (!acceptsRoute(epoch)) return isReady();
        if (lifecycle == IphoneTransportLifecycle.READY) {
            provenEpoch = epoch;
        } else if (!epoch.equals(provenEpoch)
                || (lifecycle != IphoneTransportLifecycle.AUTHENTICATING
                    && lifecycle != IphoneTransportLifecycle.SUBSCRIBING
                    && lifecycle != IphoneTransportLifecycle.NOTIFICATIONS_ONLY)) {
            provenEpoch = null;
        }
        routeEpoch = epoch;
        routeLifecycle = Objects.requireNonNull(lifecycle, "lifecycle");
        return isReady();
    }

    boolean onCoordinatorActive(boolean active, BleRouteEpoch epoch) {
        if (active && (epoch == null || !acceptsRoute(epoch))) return isReady();
        coordinatorActive = active;
        coordinatorEpoch = active ? epoch : null;
        return isReady();
    }

    boolean isReady() {
        return radioEnabled && coordinatorActive && routeEpoch != null
                && routeEpoch.equals(coordinatorEpoch)
                && (routeLifecycle == IphoneTransportLifecycle.READY
                    || (routeLifecycle == IphoneTransportLifecycle.NOTIFICATIONS_ONLY
                        && routeEpoch.equals(provenEpoch)));
    }

    /** Passive explanation: never retire an epoch or query the runtime/coordinator. */
    String diagnosticState(BleRouteEpoch incoming) {
        String reason = incoming == null ? "missing_epoch"
                : !radioEnabled ? "radio_off"
                : atOrBefore(incoming, retiredEpoch) ? "retired_epoch"
                : routeEpoch != null && !incoming.equals(routeEpoch)
                    && atOrBefore(incoming, routeEpoch) ? "older_route_epoch" : "accepted";
        return "reason=" + reason + ", incoming_epoch=" + incoming
                + ", route_epoch=" + routeEpoch + ", coordinator_epoch=" + coordinatorEpoch
                + ", retired_epoch=" + retiredEpoch + ", radio_enabled=" + radioEnabled
                + ", coordinator_active=" + coordinatorActive + ", route_lifecycle="
                + routeLifecycle + ", delivery_ready=" + isReady();
    }

    void onRadioChanged(boolean enabled) {
        if (!enabled) reset();
        radioEnabled = enabled;
    }

    void reset() {
        retire(routeEpoch);
        retire(coordinatorEpoch);
        routeLifecycle = IphoneTransportLifecycle.STOPPED;
        coordinatorActive = false;
        routeEpoch = null;
        provenEpoch = null;
        coordinatorEpoch = null;
    }

    private void retire(BleRouteEpoch epoch) {
        if (epoch != null && !atOrBefore(epoch, retiredEpoch)) retiredEpoch = epoch;
    }

    private static boolean atOrBefore(BleRouteEpoch epoch, BleRouteEpoch boundary) {
        return boundary != null && epoch.processNonce == boundary.processNonce
                && epoch.sequence.compareTo(boundary.sequence) <= 0;
    }
}
