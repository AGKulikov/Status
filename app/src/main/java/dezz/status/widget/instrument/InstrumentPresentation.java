/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.instrument;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Main-thread evidence for one attempt on one driver display. Timestamps use uptimeMillis,
 * including the timestamp captured by the Binder listener before posting to MAIN.
 * The SDK does not supply a request ID. Never infer physical visibility from this class.
 */
final class InstrumentPresentation {
    static final long OBSERVE_MS = 1_500;
    private final Consumer<String> log;
    private long sequence, id, frameTicket, start = -1, invalidatedAt = -1, firstDriveAt = -1;
    private BooleanSupplier pendingLaunch;
    private long drawnWindow = -1;
    private long unacknowledgedReturnWindow = -1;
    private boolean permission, frame, sent, matched, expired, requireSentFrame, launchAttempt;

    InstrumentPresentation(Consumer<String> log) { this.log = log; }

    void invalidate(long now, String reason) {
        if (start >= 0) log.accept("presentation=" + id + " invalidated=" + reason
                + " age_ms=" + (now - start) + " permission=" + permission + " drawn=" + frame);
        invalidatedAt = now;
        firstDriveAt = -1;
        pendingLaunch = null;
        start = -1;
        unacknowledgedReturnWindow = -1;
        permission = frame = sent = matched = expired = false;
    }

    // The first reading on an already running car can arrive while prepareDim is in flight.
    // Keep the command and its original deadline, never a queued draw or a previous reply.
    void initialDrive(long now) {
        if (start >= 0) {
            if (pendingLaunch == null || !pendingLaunch.getAsBoolean() || permission || frame
                    || expired || now < start || now - start >= OBSERVE_MS) {
                invalidate(now, "drive_boundary");
                return;
            }
            pendingLaunch = null;
            frameTicket = ++sequence;
            log.accept("presentation=" + id + " drive_join=active_launch age_ms=" + (now - start));
        }
        // begin() itself may still be waiting on MAIN behind the ignition callback.
        firstDriveAt = now;
    }

    long begin(long time, String source) {
        return begin(time, source, null);
    }

    long begin(long time, String source, BooleanSupplier current) {
        boolean launch = "launch".equals(source) && current != null;
        boolean queuedBeforeDrive = time < firstDriveAt;
        if (time < invalidatedAt || time < start || (current != null && !current.getAsBoolean())
                || (queuedBeforeDrive && (!launch || firstDriveAt - time >= OBSERVE_MS))) {
            log.accept("presentation ignored=stale_command source=" + source + " uptime=" + time
                    + " invalidated_at=" + invalidatedAt + " first_drive_at=" + firstDriveAt);
            return 0;
        }
        start = time;
        launchAttempt = launch;
        unacknowledgedReturnWindow = -1;
        // An already visible Activity can draw while the worker is still sending.
        // Its verification draw must follow this send, not just the ownership check.
        requireSentFrame = "vehicle_return".equals(source);
        pendingLaunch = launch && firstDriveAt < 0 ? current : null;
        permission = frame = sent = matched = expired = false;
        frameTicket = id = ++sequence;
        log.accept("presentation=" + id + " begin=" + source + " uptime=" + time
                + (queuedBeforeDrive ? " drive_join=queued_launch age_ms=" + (firstDriveAt - time) : ""));
        return id;
    }

    long currentFrameTicket() { return start >= 0 && (!requireSentFrame || sent) ? frameTicket : 0; }
    boolean matched() { return matched; }
    /** permission was correlated within OBSERVE_MS. A later frame still belongs to
     * this one launch until it is invalidated, never to a subsequent presentation. */
    boolean acknowledgedBeforeDraw() { return start >= 0 && sent && permission && !frame; }
    boolean firstLaunchFrame(long ticket) {
        return launchAttempt && ticket != 0 && ticket == currentFrameTicket() && !frame;
    }
    boolean observing() { return start >= 0 && !expired && !matched; }

    void sent(long ticket, boolean success) {
        if (start < 0 || ticket != id) return;
        sent = success;
        if (!sent) pendingLaunch = null;
        log.accept("presentation=" + id + " local_send=" + success);
        check();
    }

    void permission(long receivedAt) {
        if (start < 0 || receivedAt <= start || receivedAt <= invalidatedAt || receivedAt <= firstDriveAt || expired
                || receivedAt - start > OBSERVE_MS) {
            log.accept("sdk_action=35 unmatched=true uptime=" + receivedAt + " command_at=" + start
                    + " first_drive_at=" + firstDriveAt + " invalidated_at=" + invalidatedAt + " expired=" + expired);
            return;
        }
        permission = true;
        log.accept("presentation=" + id + " sdk_action=35 after_ms=" + (receivedAt - start));
        check();
    }

    long confirmedWindow() { return matched ? drawnWindow : -1; }

    /** Only evidence for a new owner inquiry after another real vehicle-priority edge.
     * This window has no SDK grant. A late draw cannot change the deadline snapshot. */
    long unacknowledgedReturnWindow() { return unacknowledgedReturnWindow; }

    void drawn(long ticket) { drawn(ticket, -1); }

    void drawn(long ticket, long window) {
        if (ticket == 0 || ticket != currentFrameTicket() || frame) return;
        drawnWindow = window;
        frame = true;
        log.accept("presentation=" + id + " window_drawn=true physical_pixels=unobserved");
        check();
    }

    void deadline(long ticket) {
        if (start < 0 || ticket != id || matched || expired) return;
        pendingLaunch = null;
        expired = true;
        if (requireSentFrame && sent && frame && !permission)
            unacknowledgedReturnWindow = drawnWindow;
        log.accept("presentation=" + id + " sdk_permission=" + (permission ? "received" : "unknown")
                + " local_send=" + sent + " window_drawn=" + frame + " physical_pixels=unobserved");
    }

    private void check() {
        // A cold window may draw later than the SDK reply. Only the reply has a correlation
        // deadline; late frames still have to carry the same generation and live Activity.
        if (!matched && sent && permission && frame) {
            pendingLaunch = null;
            matched = true;
            log.accept("presentation=" + id + " sdk_and_window_ready=true physical_pixels=unobserved");
        }
    }
}
