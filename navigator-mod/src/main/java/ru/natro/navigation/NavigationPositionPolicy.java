/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

/** Selects a live vehicle position independently of a retained route's progress point. */
final class NavigationPositionPolicy {
    static final class Position {
        final double latitude, longitude, heading;
        final String source;

        Position(double latitude, double longitude, double heading, String source) {
            this.latitude = latitude;
            this.longitude = longitude;
            this.heading = heading;
            this.source = source;
        }
    }

    static boolean mayUseRoutePosition(boolean routeActive, String status) {
        return routeActive && ("ON_ROUTE".equals(status)
                || "RETURNED_TO_ROUTE".equals(status) || "WAY_POINT_REACHED".equals(status));
    }

    static Position select(boolean routeActive, String status,
                           double latitude, double longitude, double heading,
                           double routeLatitude, double routeLongitude, double routeHeading) {
        // A retained route and the centre of the main map are not vehicle samples.
        if (mayUseRoutePosition(routeActive, status) && validPoint(routeLatitude, routeLongitude)) {
            return new Position(routeLatitude, routeLongitude,
                    finite(routeHeading) ? routeHeading : heading, "ROUTE_POSITION");
        }
        if (validPoint(latitude, longitude)) {
            return new Position(latitude, longitude, heading, "GUIDANCE_LOCATION");
        }
        return new Position(Double.NaN, Double.NaN, Double.NaN, "NO_FIX");
    }

    /** A delayed SDK update gets a new publisher sequence on arrival. Check its
     * own monotonic fix time first, in the SDK's units. Equal stamps are normal
     * for separate maneuver/presenter callbacks on the same position. */
    static final class FixOrder {
        private double latest;
        private boolean delayed;

        void reset() {
            latest = 0d;
            delayed = false;
        }

        boolean delayed() { return delayed; }

        boolean accept(boolean onRoute, double time) {
            if (!onRoute) {
                reset();
                return true;
            }
            if (!(time > 0d) || !finite(time)) return true;
            delayed = time < latest;
            if (!delayed) latest = time;
            return !delayed;
        }
    }

    /** One fence before route installation, both independent maps and snapshot IPC. */
    static final class FrameOrder {
        private long epoch = -1, sequence, sampledAt = -1;

        boolean accept(long routeEpoch, long id, long at, long now, long maxAge) {
            if (routeEpoch < epoch || routeEpoch < 0 || id <= sequence || at < sampledAt
                    || at < 0 || at > now || now - at >= maxAge) return false;
            epoch = routeEpoch;
            sequence = id;
            sampledAt = at;
            return true;
        }
    }

    private static boolean validPoint(double latitude, double longitude) {
        return finite(latitude) && latitude >= -90d && latitude <= 90d
                && finite(longitude) && longitude >= -180d && longitude <= 180d;
    }

    private static boolean finite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }
}
