/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import java.util.function.Consumer;
import java.util.function.Supplier;

/** Finite passive observation; all methods except close() run on one dedicated worker. */
final class SprutNetworkObservation {
    static final int MAX_EVENTS = 24;
    static final long WINDOW_MS = 120_000L;
    enum State { PENDING, ENABLED, DISABLED }
    interface Worker { void post(Runnable task, long delayMs); void stop(); }
    interface Registration { void register(); void unregister(); }
    private final Worker worker;
    private final Registration registration;
    private final Supplier<State> state;
    private final Consumer<String> sink;
    private volatile boolean closed;
    private boolean registered;
    private int events;

    SprutNetworkObservation(Worker worker, Registration registration, Supplier<State> state,
                            Consumer<String> sink) {
        this.worker = worker; this.registration = registration; this.state = state; this.sink = sink;
    }

    void start() {
        worker.post(() -> finish("window_end"), WINDOW_MS);
        worker.post(this::check, 0);
    }

    private void check() {
        if (closed) return;
        try {
            State current = state.get();
            if (current == State.DISABLED) { finish("disabled"); return; }
            if (current == State.ENABLED && !registered) {
                // Mark before registering so a partial registration failure still unregisters.
                registered = true;
                registration.register();
                emit("stage=observer_started", false);
            }
            worker.post(this::check, registered ? 1000 : 250);
        } catch (Throwable ignored) { finish("unavailable"); }
    }

    /** Lazy metadata: no network inspection while opt-in is pending/disabled or after close. */
    void event(Supplier<String> metadata) {
        if (closed || !registered) return;
        try {
            if (state.get() != State.ENABLED) { finish("disabled"); return; }
            if (events >= MAX_EVENTS - 1) { finish("event_limit"); return; }
            String value = metadata.get();
            // Revalidate after extraction, including a concurrent controller generation change.
            if (closed || state.get() != State.ENABLED) { finish("disabled"); return; }
            emit(value, false);
            if (events >= MAX_EVENTS - 1) finish("event_limit");
        } catch (Throwable ignored) { finish("unavailable"); }
    }

    private void emit(String metadata, boolean finishing) {
        if ((!finishing && closed) || events >= MAX_EVENTS || state.get() != State.ENABLED) return;
        events++;
        sink.accept(metadata);
    }

    private void finish(String reason) {
        if (closed) return;
        closed = true;
        try { if (registered) registration.unregister(); }
        catch (Throwable ignored) { }
        try { emit("stage=observer_finished, reason=" + reason + ", observed_records=" + events, true); }
        catch (Throwable ignored) { }
        finally { worker.stop(); }
    }

    void close() {
        // Clear the public gate immediately; queued callbacks cannot extract metadata.
        if (closed) return;
        closed = true;
        worker.post(() -> {
            try { if (registered) registration.unregister(); }
            catch (Throwable ignored) { }
            finally { worker.stop(); }
        }, 0);
    }
}
