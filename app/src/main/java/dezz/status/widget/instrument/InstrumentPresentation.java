/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.instrument;

import java.util.function.Consumer;

/**
 * Main-thread evidence for one attempt on one driver display. Timestamps use uptimeMillis,
 * including the timestamp captured by the Binder listener before posting to MAIN.
 * The SDK does not supply a request ID. Never infer physical visibility from this class.
 */
final class InstrumentPresentation {
    static final long OBSERVE_MS = 1_500;
    private final Consumer<String> log;
    private long id, start = -1, invalidatedAt = -1;
    private boolean permission, frame, sent, matched, expired;

    InstrumentPresentation(Consumer<String> log) { this.log = log; }

    void invalidate(long now) {
        invalidatedAt = now;
        start = -1;
        permission = frame = sent = matched = expired = false;
    }

    long begin(long time, String source) {
        if (time < invalidatedAt || time < start) return 0;
        start = time;
        permission = frame = sent = matched = expired = false;
        log.accept("presentation=" + (++id) + " begin=" + source + " uptime=" + time);
        return id;
    }

    long current() { return start >= 0 ? id : 0; }
    boolean matched() { return matched; }
    boolean observing() { return start >= 0 && !expired && !matched; }

    void sent(long ticket, boolean success) {
        if (ticket == 0 || ticket != current()) return;
        sent = success;
        log.accept("presentation=" + id + " local_send=" + success);
        check();
    }

    void permission(long receivedAt) {
        if (start < 0 || receivedAt <= start || receivedAt <= invalidatedAt || expired
                || receivedAt - start > OBSERVE_MS) {
            log.accept("sdk_action=35 unmatched=true uptime=" + receivedAt);
            return;
        }
        permission = true;
        log.accept("presentation=" + id + " sdk_action=35 after_ms=" + (receivedAt - start));
        check();
    }

    void drawn(long ticket) {
        if (ticket == 0 || ticket != current() || frame) return;
        frame = true;
        log.accept("presentation=" + id + " window_drawn=true physical_pixels=unobserved");
        check();
    }

    void deadline(long ticket) {
        if (ticket == 0 || ticket != current() || matched) return;
        expired = true;
        log.accept("presentation=" + id + " sdk_permission=" + (permission ? "received" : "unknown")
                + " local_send=" + sent + " window_drawn=" + frame + " physical_pixels=unobserved");
    }

    private void check() {
        // A cold window may draw later than the SDK reply. Only the reply has a correlation
        // deadline; late frames still have to carry the same generation and live Activity.
        if (!matched && sent && permission && frame) {
            matched = true;
            log.accept("presentation=" + id + " sdk_and_window_ready=true physical_pixels=unobserved");
        }
    }
}
