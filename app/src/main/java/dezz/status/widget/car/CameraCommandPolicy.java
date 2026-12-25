/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.car;

/** The external KX11 AVM can translate a desired state into a switch pulse.
 * An unconfirmed write is not a licence to replay it or try a second route. */
public final class CameraCommandPolicy {
    private static final long PRESS_WINDOW_MS = 2_000L;
    static final String REPLACED = "Команда заменена более новой";

    public static boolean superseded(String id, String message) {
        return ID.equals(id) && REPLACED.equals(message);
    }

    static boolean stale(String id, boolean toggle, long submitted, long now) {
        return ID.equals(id) && toggle && (now < submitted || now - submitted >= PRESS_WINDOW_MS);
    }

    private CameraCommandPolicy() {}
    static final String ID = "vehicle.camera_360";

    static boolean mayWrite(String id, int poll, boolean ordinaryWrite) {
        return ID.equals(id) ? poll == 0 : ordinaryWrite;
    }

    // A later intentional button press gets a new read and its own confirmation
    // window. Do not queue a toggling edge to be delivered after the driver left.
    static boolean freshPress(String id, boolean toggle, long sentAt, long now) {
        return ID.equals(id) && toggle && sentAt >= 0 && now >= sentAt
                && now - sentAt >= PRESS_WINDOW_MS;
    }
}
