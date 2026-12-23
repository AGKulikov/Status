/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;

/**
 * Bounded C5 output queue which protects catalog/session frames and coalesces telemetry state.
 *
 * <p>A complete catalog is the capability contract between Android and Helper. Dropping its
 * oldest frames produces a superficially completed, but mostly disabled, Helper UI. State frames
 * are snapshots and may be replaced safely; catalog, result and sync-boundary frames may not.</p>
 */
public final class CarRemoteFrameQueueV1 {
    // Wire IDs shared by CarRemoteControlRegistryV1 and Helper's companion state table.
    private static final int CATALOG_START = 1;
    private static final int LIVE_ACTIVITY_PROVIDER = 0xfb;
    static final int SOFT_LIMIT = 96;
    static final int HARD_LIMIT = 192;

    public enum OfferResult {
        ENQUEUED,
        REPLACED_STATE,
        EVICTED_STATE,
        REJECTED_INVALID,
        REJECTED_PRESSURE
    }

    private final Deque<byte[]> frames = new ArrayDeque<>();
    private long pausedSyncDeadline;
    // Identity of the actual unsent head, never a second copy outside queue limits.
    private byte[] pausedState;
    private long pausedStateDeadline;

    public OfferResult offer(byte[] raw) {
        IphoneCarRemoteProtocolV1.Frame incoming = IphoneCarRemoteProtocolV1.decode(raw);
        if (incoming == null) return OfferResult.REJECTED_INVALID;

        // A new HELLO starts a full catalog. Never complete the paused generation
        // on its behalf. Keep replies to commands already handled by the controller.
        if (incoming.type == IphoneCarRemoteProtocolV1.Type.CATALOG
                && incoming.controlId == CATALOG_START) {
            if (pausedSyncDeadline != 0L) discardPausedSync();
            if (pausedState != null) discardPausedState();
        }
        boolean replaced = false;
        if (incoming.type == IphoneCarRemoteProtocolV1.Type.STATE) {
            Iterator<byte[]> iterator = frames.iterator();
            while (iterator.hasNext()) {
                byte[] queuedBytes = iterator.next();
                IphoneCarRemoteProtocolV1.Frame queued = IphoneCarRemoteProtocolV1.decode(queuedBytes);
                if (queued != null && queued.type == IphoneCarRemoteProtocolV1.Type.STATE
                        && queued.controlId == incoming.controlId) {
                    // Do not move provider readiness behind SYNC_COMPLETE. Replace the
                    // unsent value in its original sequence slot and rebuild the CRC.
                    if (queued.controlId == LIVE_ACTIVITY_PROVIDER && containsSyncBoundary()) {
                        byte[] updated = IphoneCarRemoteProtocolV1.encode(
                                new IphoneCarRemoteProtocolV1.Frame(incoming.type, incoming.controlId,
                                        incoming.code, incoming.flags, 0, queued.sequence, incoming.value, 0));
                        System.arraycopy(updated, 0, queuedBytes, 0, updated.length);
                        return OfferResult.REPLACED_STATE;
                    }
                    iterator.remove();
                    if (pausedState == queuedBytes) pausedState = null;
                    replaced = true;
                    break;
                }
            }
        }

        boolean evicted = false;
        while (frames.size() >= SOFT_LIMIT && removeOldestState()) evicted = true;
        if (frames.size() >= HARD_LIMIT) {
            // Protected bootstrap/command frames are never silently displaced. This can only be
            // reached after several full bootstrap generations without a draining ATT channel.
            return OfferResult.REJECTED_PRESSURE;
        }
        frames.addLast(raw.clone());
        if (replaced) return OfferResult.REPLACED_STATE;
        return evicted ? OfferResult.EVICTED_STATE : OfferResult.ENQUEUED;
    }

    public byte[] poll() {
        pausedSyncDeadline = 0L;
        byte[] raw = frames.pollFirst();
        if (pausedState == raw) pausedState = null;
        return raw;
    }

    /**
     * One cooldown for a synchronously rejected part of an unfinished catalog. Only
     * Android-to-Helper catalog output can be restored, never an incoming command.
     * The failed head has just been removed on the same serial transport thread.
     */
    public boolean pauseRejectedSync(byte[] raw, long deadline) {
        IphoneCarRemoteProtocolV1.Frame head = IphoneCarRemoteProtocolV1.decode(raw);
        if (head == null || deadline <= 0L || pausedSyncDeadline != 0L) return false;
        switch (head.type) {
            case CATALOG:
            case SYNC_COMPLETE:
                break;
            case STATE:
                // Provider availability is published immediately before SYNC_COMPLETE.
                // A standalone snapshot has its own expiry, independent of this catalog.
                if (!containsSyncBoundary()) return false;
                break;
            default:
                return false;
        }
        if (offerFirst(raw) != OfferResult.ENQUEUED) return false;
        pausedSyncDeadline = deadline;
        return true;
    }

    /**
     * An isolated, synchronously rejected STATE can outlive the cooldown once. The
     * transport owns the reject budget. Never apply this to a command or result.
     */
    public boolean pauseRejectedState(byte[] raw, long deadline) {
        if (deadline <= 0L || !frames.isEmpty() || pausedSyncDeadline != 0L) return false;
        IphoneCarRemoteProtocolV1.Frame head = IphoneCarRemoteProtocolV1.decode(raw);
        if (head == null || head.type != IphoneCarRemoteProtocolV1.Type.STATE) return false;
        pausedState = raw.clone();
        frames.addFirst(pausedState);
        pausedStateDeadline = deadline;
        return true;
    }

    public boolean expirePausedState(long now) {
        if (pausedState == null || now < pausedStateDeadline) return false;
        discardPausedState();
        return true;
    }

    private void discardPausedState() {
        frames.removeFirstOccurrence(pausedState);
        pausedState = null;
    }

    private boolean containsSyncBoundary() {
        for (byte[] raw : frames) {
            IphoneCarRemoteProtocolV1.Frame frame = IphoneCarRemoteProtocolV1.decode(raw);
            if (frame != null && frame.type == IphoneCarRemoteProtocolV1.Type.SYNC_COMPLETE) {
                return true;
            }
        }
        return false;
    }

    public boolean expirePausedSync(long now) {
        if (pausedSyncDeadline == 0L || now < pausedSyncDeadline) return false;
        discardPausedSync();
        return true;
    }

    private void discardPausedSync() {
        pausedSyncDeadline = 0L;
        Iterator<byte[]> iterator = frames.iterator();
        while (iterator.hasNext()) {
            IphoneCarRemoteProtocolV1.Frame frame = IphoneCarRemoteProtocolV1.decode(iterator.next());
            if (frame == null || frame.type != IphoneCarRemoteProtocolV1.Type.RESULT) iterator.remove();
        }
    }

    /** Requeues an ATT operation which was synchronously rejected before reaching the wire. */
    public OfferResult offerFirst(byte[] raw) {
        if (IphoneCarRemoteProtocolV1.decode(raw) == null) {
            return OfferResult.REJECTED_INVALID;
        }
        while (frames.size() >= HARD_LIMIT && removeOldestState()) {
            // Protected frames retain priority over replaceable snapshots.
        }
        if (frames.size() >= HARD_LIMIT) return OfferResult.REJECTED_PRESSURE;
        frames.addFirst(raw.clone());
        return OfferResult.ENQUEUED;
    }

    /** Inspect without removing the frame or consuming a paused synchronization. */
    public boolean catalogAtHead() {
        if (frames.isEmpty() || pausedSyncDeadline != 0L) return false;
        IphoneCarRemoteProtocolV1.Frame head = IphoneCarRemoteProtocolV1.decode(frames.peekFirst());
        return head != null && head.type == IphoneCarRemoteProtocolV1.Type.CATALOG;
    }

    /** Never advance a catalog, command or result on an optional local WRITE hint. */
    public boolean singleStatePending() {
        if (frames.size() != 1 || pausedSyncDeadline != 0L) return false;
        IphoneCarRemoteProtocolV1.Frame head = IphoneCarRemoteProtocolV1.decode(frames.peekFirst());
        return head != null && head.type == IphoneCarRemoteProtocolV1.Type.STATE;
    }

    public boolean isEmpty() {
        return frames.isEmpty();
    }

    public int size() {
        return frames.size();
    }

    public void clear() {
        pausedSyncDeadline = 0L;
        pausedState = null;
        frames.clear();
    }

    private boolean removeOldestState() {
        Iterator<byte[]> iterator = frames.iterator();
        while (iterator.hasNext()) {
            byte[] raw = iterator.next();
            IphoneCarRemoteProtocolV1.Frame queued = IphoneCarRemoteProtocolV1.decode(raw);
            if (queued != null && queued.type == IphoneCarRemoteProtocolV1.Type.STATE
                    && queued.controlId != LIVE_ACTIVITY_PROVIDER) {
                iterator.remove();
                if (pausedState == raw) pausedState = null;
                return true;
            }
        }
        return false;
    }
}
