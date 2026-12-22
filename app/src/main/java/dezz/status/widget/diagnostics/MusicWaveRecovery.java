/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

/**
 * Correlate Music 8's offline and online queue commits, without controlling the player.
 * A validated default network, a migration attempt and playback state cannot prove
 * a queue change. Caller serializes access with the corresponding log reader.
 */
final class MusicWaveRecovery {
    static final long SAMPLE_MS = 5_000, MAX_READ_MS = 2_000;
    private static final long FRESH_MS = 5_000, MAX_WATCH_MS = 180_000;
    private static final long AFTER_NETWORK_MS = 90_000, LATE_COMMIT_MS = 600_000;

    private long revision, episode, pid = -1, originPid = -1, start = -1, lastOffline, failedAt = -1;
    private long changedAt = -1, end = -1, due, firstSampleAt = -1, lastSampleAt = -1;
    private long lastNative = -1, lastSeq = -1;
    private long firstValidated = -1;
    private boolean stillOffline;
    private long firstFull = -1, migration = -1;
    private boolean watching, timedOut, lastValidated;
    private String result = "NONE", trigger = "NONE";
    private int firstMask = -1, lastMask = -1, changeMask = -1;
    private Object lastNetwork;

    long revision() { return revision; }
    boolean watching() { return watching; }

    /** -1 means no work. Each request carries the episode which scheduled it. */
    long request(long now) {
        expire(now);
        if (!watching || now < due) return -1;
        due = now + SAMPLE_MS;
        return episode;
    }

    void network(long ticket, long requested, long now, Object network, int mask, boolean validated) {
        if (!watching || ticket != episode || now < requested || now - requested > MAX_READ_MS
                || requested < start || requested <= lastSampleAt) return;
        expire(now);
        if (!watching || mask < 0) return; // unavailable reading != network lost
        boolean initial = firstSampleAt < 0;
        boolean changed = !initial && (lastMask != mask || lastValidated != validated
                || !java.util.Objects.equals(lastNetwork, network));
        if (initial) {
            firstSampleAt = now;
            firstMask = mask;
        }
        // Ethernet can be VALIDATED even during DNS failures. Inspect route changes
        // as well as a capability change on the existing default network.
        if (changed && changedAt < 0 && validated && network != null) {
            changedAt = now;
            changeMask = mask;
            result = "AWAITING_COMMIT_AFTER_NETWORK";
        }
        if (validated && network != null) {
            if (firstValidated < 0) {
                firstValidated = now;
                revision++;
            }
            if (!stillOffline && now - firstValidated >= 15_000L) {
                // First validated sample can already be Wi-Fi. A second change
                // is not required to report an unresolved native transition.
                stillOffline = true;
                revision++;
            }
        }
        lastNetwork = network;
        lastValidated = validated;
        lastMask = mask;
        lastSampleAt = now;
        if (initial || changed) revision++;
    }

    void nativeEvent(long sourcePid, long at, long seq, boolean dropped, long now,
                     String event, String reason, String mode) {
        if (at < 0 || at > now || at < lastNative || sourcePid <= 0) return;
        expire(now);
        if (at == lastNative && sourcePid != pid) {
            if (at == end && result.endsWith("ONLINE_COMMIT")) finish("PID_CONFLICT", now);
            else interrupt("PID_CONFLICT", now);
            return;
        }
        boolean stale = now - at > FRESH_MS;
        boolean gap = dropped || seq <= 0 || (sourcePid == pid && lastSeq > 0 && seq != lastSeq + 1);
        if (sourcePid != pid) interrupt("PID_CHANGED", now);
        else if (gap || stale) interrupt(stale ? "STALE_EVENT" : "SEQUENCE_GAP", now);
        lastNative = at;
        lastSeq = seq;
        pid = sourcePid;
        if (stale || seq <= 0) return;
        boolean applied = "QUEUE_APPLIED".equals(event) && "NATIVE_STATE_COMMITTED".equals(reason);
        boolean offline = applied && "OFFLINE".equals(mode);
        boolean failed = "ONLINE_RETRY_FAILED".equals(event) && "KEEP_OFFLINE_RESULT".equals(reason);
        if (offline || failed) {
            // Further retries are part of this unresolved episode. In particular,
            // they must not restart polling or move its origin after a timeout.
            if (!watching && !timedOut) {
                episode++;
                originPid = sourcePid;
                watching = true;
                timedOut = false;
                result = "AWAITING_COMMIT";
                trigger = offline ? "OFFLINE_COMMIT" : "KEEP_OFFLINE_RESULT";
                start = due = at;
                firstSampleAt = lastSampleAt = failedAt = changedAt = end = firstFull = -1;
                firstMask = lastMask = changeMask = -1;
                firstValidated = -1;
                stillOffline = false;
                lastValidated = false;
                lastNetwork = null;
            }
            if (failed) failedAt = at;
            migration = -1;
            lastOffline = at;
            revision++;
        } else if ((watching || timedOut) && "NATIVE_SERVICE_AVAILABILITY".equals(event)) {
            // FULL is the player's report, not a successful queue change or a
            // network test. Preserve its first observation, including late replies.
            if ("FULL".equals(reason) && firstFull < 0) {
                firstFull = at;
                revision++;
            } else if (!"FULL".equals(reason) && migration >= 0) {
                migration = -1;
                revision++;
            }
        } else if ((watching || timedOut) && "ONLINE_MIGRATION_STARTED".equals(event)
                && "ONLINE_SESSION_AVAILABLE".equals(reason)) {
            migration = at;
            revision++;
        } else if (applied && (watching || timedOut)) {
            if (!"ONLINE".equals(mode) || at <= lastOffline) {
                interrupt("AMBIGUOUS_COMMIT", now);
                return;
            }
            // Only a new, ordered commit from the observed process is evidence. A
            // late commit still answers the question without extending network I/O.
            finish(outsideWindow(at) ? "LATE_ONLINE_COMMIT" : "ONLINE_COMMIT", at);
        }
    }

    void interrupt(String why, long now) {
        if (watching || timedOut) finish(why, now);
    }

    private boolean outsideWindow(long now) {
        return now - start >= MAX_WATCH_MS || (changedAt >= 0 && now - changedAt >= AFTER_NETWORK_MS);
    }

    private void expire(long now) {
        if (watching && outsideWindow(now)) {
            finish("UNCONFIRMED_TIMEOUT", now);
            timedOut = true;
        }
        if (timedOut && now - start > LATE_COMMIT_MS) timedOut = false;
    }

    private void finish(String outcome, long now) {
        watching = timedOut = false;
        result = outcome;
        end = now;
        lastNetwork = null;
        revision++;
    }

    String describe() {
        return "wave_return=" + result + ", wave_trigger=" + trigger
                + ", wave_origin_pid=" + originPid + ", wave_start_ms=" + start
                + ", wave_retry_failed_ms=" + failedAt + ", wave_first_network_ms=" + firstSampleAt
                + ", wave_first_transport_mask=" + firstMask + ", wave_last_network_ms=" + lastSampleAt
                + ", wave_last_transport_mask=" + lastMask + ", wave_last_validated="
                + (lastSampleAt < 0 ? "UNKNOWN" : Boolean.toString(lastValidated))
                + ", wave_validated_change_ms=" + changedAt + ", wave_changed_transport_mask=" + changeMask
                + ", wave_first_validated_ms=" + firstValidated
                + ", wave_awaiting_commit_15s=" + stillOffline
                + ", wave_commit_after_first_validated_ms=" + (result.endsWith("ONLINE_COMMIT")
                    && firstValidated >= 0 && end >= firstValidated ? end - firstValidated : -1)
                + ", wave_end_ms=" + end
                + ", wave_commit_after_change_ms=" + (result.endsWith("ONLINE_COMMIT")
                    && changedAt >= 0 && end > changedAt ? end - changedAt : -1)
                + ", wave_first_full_after_start_ms=" + (firstFull < 0 ? -1 : firstFull - start)
                + ", wave_commit_after_migration_ms=" + (result.endsWith("ONLINE_COMMIT")
                    && migration >= 0 && end >= migration ? end - migration : -1)
                + ", wave_commit_after_start_ms=" + (result.endsWith("ONLINE_COMMIT") ? end - start : -1)
                + ", wave_scope=observed_queue_only";
    }
}
