/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import javax.net.ssl.SSLException;

import okhttp3.Dns;
import dezz.status.widget.diagnostics.DiagnosticJournal.RecordingState;

/** Finite, metadata-only connection trace. It never decides retries, routing or authentication. */
final class SprutTransportTrace {
    static final int MAX_EVENTS = 24;
    static final int MAX_NETWORK_SAMPLES = 6;
    private final long generation, connection;
    private final LongSupplier clock;
    private final Supplier<RecordingState> recordingState;
    private final Supplier<String> network;
    private final Consumer<String> sink;
    private Consumer<Runnable> observationScope = Runnable::run;
    private long started = -1, lastDnsEnd = -1, dnsContinuation = -1;
    private int dnsAttempts, events, samples, suppressed, failures;
    private boolean terminal;

    SprutTransportTrace(long generation, long connection, LongSupplier clock,
                        Supplier<RecordingState> recordingState,
                        Supplier<String> network, Consumer<String> sink) {
        this.generation = generation;
        this.connection = connection;
        this.clock = clock;
        this.recordingState = recordingState;
        this.network = network;
        this.sink = sink;
    }

    /** Installed before connect; the scope classifies diagnostics without controlling transport. */
    synchronized void setObservationScope(Consumer<Runnable> scope) { observationScope = scope; }

    synchronized void enqueued() {
        // Preserve the attempt origin even if opt-in changes while this connection is pending.
        try { started = clock.getAsLong(); }
        catch (Throwable ignored) { failures++; }
        emit("enqueued", "", false, false);
    }
    synchronized void workerStarted() { emit("worker_started", "", true, false); }

    Dns observe(Dns delegate) {
        return hostname -> {
            long dnsBegin = dnsStart();
            try {
                List<InetAddress> result = delegate.lookup(hostname);
                dnsEnd(dnsBegin, result.size(), null);
                return result;
            } catch (UnknownHostException | RuntimeException | Error failure) {
                dnsEnd(dnsBegin, -1, failure);
                throw failure;
            }
        };
    }

    private synchronized long dnsStart() {
        try {
            if (recordingState.get() == RecordingState.DISABLED || terminal) return -1L;
            dnsAttempts++;
            emit("dns_start", "dns_attempt=" + dnsAttempts, true, false);
            // Start after diagnostic sampling so binder/sink time is not charged to DNS.
            return clock.getAsLong();
        } catch (Throwable ignored) { failures++; return -1L; }
    }

    private synchronized void dnsEnd(long dnsStarted, int addresses, Throwable failure) {
        boolean captured = false;
        try {
            if (recordingState.get() == RecordingState.DISABLED || terminal) return;
            long now = clock.getAsLong();
            lastDnsEnd = now;
            captured = true;
            emit(failure == null ? "dns_complete" : "dns_failed",
                    "dns_attempt=" + dnsAttempts + ", dns_ms="
                            + (dnsStarted < 0 ? -1 : Math.max(0, now - dnsStarted))
                            + ", address_count=" + addresses + ", failure=" + failureKind(failure),
                    true, false);
        } catch (Throwable ignored) { failures++; }
        finally {
            // Sampling/sink time belongs to diagnostics, not the following connect/TLS/upgrade.
            if (captured) {
                try { dnsContinuation = clock.getAsLong(); }
                catch (Throwable ignored) { dnsContinuation = -1; failures++; }
            } else {
                // An unobserved later DNS must not reuse an earlier attempt's timing pair.
                lastDnsEnd = -1;
                dnsContinuation = -1;
            }
        }
    }

    synchronized void opened(int statusCode) { finish("websocket_open", statusCode, null); }
    synchronized void failed(Throwable failure, int statusCode) {
        finish("websocket_failed", statusCode, failure);
    }

    private void finish(String stage, int statusCode, Throwable failure) {
        try {
            if (terminal) return;
            long now = clock.getAsLong();
            emit(stage, "http_status=" + statusCode + ", failure=" + failureKind(failure)
                    + ", dns_attempts=" + dnsAttempts
                    + ", since_last_dns_end_ms="
                    + (lastDnsEnd < 0 ? -1 : Math.max(0, now - lastDnsEnd))
                    + ", post_dns_diagnostic_ms="
                    + (lastDnsEnd < 0 || dnsContinuation < 0 ? -1
                            : Math.max(0, dnsContinuation - lastDnsEnd))
                    + ", since_dns_continuation_ms="
                    + (lastDnsEnd < 0 || dnsContinuation < 0 ? -1
                            : Math.max(0, now - dnsContinuation))
                    + ", remaining_stage=connect_tls_upgrade_combined", true, true);
        } catch (Throwable ignored) { failures++; }
        finally { terminal = true; }
    }

    private void emit(String stage, String details, boolean sampleNetwork, boolean finishing) {
        try {
            RecordingState state = recordingState.get();
            if (terminal || state == null || state == RecordingState.DISABLED) return;
            // One slot is reserved for the terminal outcome even with many alternate addresses.
            if (events >= MAX_EVENTS - (finishing ? 0 : 1)) { suppressed++; return; }
            long now = clock.getAsLong();
            String networkMetadata = "";
            if (sampleNetwork && state == RecordingState.PENDING) {
                networkMetadata = ", network_state=pending_opt_in";
            } else if (sampleNetwork && samples < MAX_NETWORK_SAMPLES - (finishing ? 0 : 1)) {
                samples++;
                try { networkMetadata = ", " + network.get(); }
                catch (Throwable ignored) { failures++; networkMetadata = ", network_state=unknown"; }
            } else if (sampleNetwork) {
                networkMetadata = ", network_state=not_sampled_budget";
            }
            events++;
            String message = "scope=transport, generation=" + generation + ", connection_id=" + connection
                    + ", stage=" + stage + ", elapsed_ms=" + (started < 0 ? -1 : Math.max(0, now - started))
                    + ", recording_state=" + (state == RecordingState.PENDING ? "pending" : "enabled")
                    + ", suppressed=" + suppressed + ", diagnostic_failures=" + failures
                    + (details.isEmpty() ? "" : ", " + details) + networkMetadata;
            observationScope.accept(() -> sink.accept(message));
        } catch (Throwable ignored) { failures++; }
    }

    static String failureKind(Throwable failure) {
        if (failure == null) return "none";
        if (failure instanceof UnknownHostException) return "dns";
        if (failure instanceof SocketTimeoutException) return "timeout";
        if (failure instanceof SSLException) return "tls";
        if (failure instanceof java.net.ConnectException) return "connect";
        if (failure instanceof java.io.IOException) return "io";
        return "other";
    }
}
