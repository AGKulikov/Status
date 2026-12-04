/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import java.util.Objects;
import java.util.function.LongSupplier;

/** Sampled default-route metadata, not a reachability probe or a routing decision. */
final class SprutNetworkDiagnostics {
    interface Reader { Reading read(); }
    enum Event { AVAILABLE, LOST, CAPABILITIES, LINK_PROPERTIES }

    static final class Reading {
        final Object networkIdentity;
        final int transports, internet, validated, captivePortal, dnsServers;

        Reading(Object networkIdentity, int transports, int internet, int validated,
                int captivePortal, int dnsServers) {
            this.networkIdentity = networkIdentity;
            this.transports = transports;
            this.internet = internet;
            this.validated = validated;
            this.captivePortal = captivePortal;
            this.dnsServers = dnsServers;
        }
    }

    private final Reader reader;
    private final LongSupplier clock;
    private Object lastNetwork;
    private boolean sampled;
    private long networkSequence;
    private long availabilitySequence;
    private long availableAt = -1;
    private int failures;
    private long eventSequence, eventNetworkSequence, eventAt = -1, eventGeneration = -1;
    private Object eventNetwork;
    private Event lastEvent;

    SprutNetworkDiagnostics(Reader reader, LongSupplier clock) {
        this.reader = reader;
        this.clock = clock;
    }

    /** Existing Wi-Fi callback hint only; no binder calls or log writes on the callback thread. */
    synchronized void availableHint() {
        availabilitySequence++;
        try { availableAt = clock.getAsLong(); }
        catch (Throwable ignored) { availableAt = -1; failures++; }
    }

    /** Observer worker only; at most one last identity retained, never serialized. */
    synchronized String event(long generation, Event kind, Reading reading) {
        if (generation < eventGeneration) return "stage=stale_network_event";
        long now = clock.getAsLong();
        if (lastEvent == null || !Objects.equals(eventNetwork, reading.networkIdentity))
            eventNetworkSequence++;
        eventNetwork = reading.networkIdentity;
        lastEvent = kind;
        eventGeneration = generation;
        eventAt = now;
        eventSequence++;
        return "stage=default_network_event, default_event_seq=" + eventSequence
                + ", event_network_seq=" + eventNetworkSequence + ", event=" + kind.name().toLowerCase(java.util.Locale.ROOT)
                + ", callback_elapsed_ms=" + now + ", transport_mask=" + reading.transports
                + ", internet=" + reading.internet + ", validated=" + reading.validated
                + ", captive_portal=" + reading.captivePortal
                + ", configured_dns_count=" + reading.dnsServers;
    }

    /** Called only from the transport worker. Identity is retained, never serialized. */
    String sample() {
        try {
            Reading reading = reader.read();
            long now = clock.getAsLong();
            synchronized (this) {
                if (!sampled || !Objects.equals(lastNetwork, reading.networkIdentity)) {
                    networkSequence++;
                    lastNetwork = reading.networkIdentity;
                    sampled = true;
                }
                return "network_state=" + (reading.networkIdentity == null ? "none" : "active")
                        + ", default_network_seq=" + networkSequence
                        + ", transport_mask=" + reading.transports
                        + ", internet=" + reading.internet + ", validated=" + reading.validated
                        + ", captive_portal=" + reading.captivePortal
                        + ", configured_dns_count=" + reading.dnsServers
                        + ", available_hint_seq=" + availabilitySequence
                        + ", available_hint_age_ms="
                        + (availableAt < 0 ? -1 : Math.max(0, now - availableAt))
                        + ", network_diagnostic_failures=" + failures
                        + ", network_observer_generation=" + eventGeneration
                        + ", default_event_seq=" + eventSequence
                        + ", default_event=" + (lastEvent == null ? "unknown" : lastEvent.name().toLowerCase(java.util.Locale.ROOT))
                        + ", default_event_age_ms=" + (eventAt < 0 ? -1 : Math.max(0, now - eventAt))
                        + ", event_matches_sampled_default=" + (lastEvent == null ? -1
                                : (Objects.equals(eventNetwork, reading.networkIdentity) ? 1 : 0));
            }
        } catch (Throwable ignored) {
            synchronized (this) {
                failures++;
                return "network_state=unknown, available_hint_seq=" + availabilitySequence
                        + ", network_diagnostic_failures=" + failures;
            }
        }
    }
}
