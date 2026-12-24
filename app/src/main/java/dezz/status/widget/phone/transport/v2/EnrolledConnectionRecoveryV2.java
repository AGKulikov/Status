/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

import java.util.function.BooleanSupplier;

/** Recent pre-connection 133s for the sole enrolled phone on the serialized Route A worker. */
public final class EnrolledConnectionRecoveryV2 {
    private static final long PUBLICATION_PRESENCE_WINDOW_MS = 2_000L;
    private static final long FIRST_PRESENCE_WINDOW_MS = 30_000L;
    public static final long MAX_PRESENCE_WINDOW_MS = 60_000L;
    private static final long HISTORY_TTL_MS = 120_000L;
    private static final int PERSISTENT_FAILURE_COUNT = 3;
    // Two ordinary owners, the single-call control, then one ordinary owner again.
    private static final int REPEATED_TIMEOUT_COUNT = 4;
    private BleRouteEpoch activeEpoch;
    private String enrollment;
    private String disconnectedDuringPublication;
    private BleRouteToken failedOwner;
    private long lastFailureMs;
    private int distinctFailures;
    private int consecutiveSlowFailures;
    private BleRouteToken singleCallOwner;
    private boolean singleCallTimedOut;
    // Sole-use, epoch-local allowance for a series already proven by the control attempt.
    private long scannedBeforeFailureMs;
    private boolean nearbyAdvertisement;

    // Ordinary 133 history may span adapter epochs. The replacement allowance never does.
    private boolean afterReplacement;
    private boolean initialCheckUsed;
    private boolean replacementRetryChecked;
    private BleRouteToken earlyClassicOwner;
    private boolean firstRetrySearch;
    private BleRouteToken classicSuccessor;
    private int replacementSlowOwners;
    private boolean shortScanPending;
    private BooleanSupplier lateReplacement;

    public void activate(BleRouteEpoch epoch, IphoneAcquisitionModeV2 mode) {
        activate(epoch, mode, null);
    }

    public void activate(BleRouteEpoch epoch, IphoneAcquisitionModeV2 mode,
                         BooleanSupplier claimReplacement) {
        activeEpoch = epoch;
        disconnectedDuringPublication = null;
        resetSeriesAllowance();
        resetReplacement();
        if (mode != IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY) {
            clear();
        } else if (claimReplacement != null) {
            afterReplacement = claimReplacement.getAsBoolean();
            // The route may already be starting when MY_PACKAGE_REPLACED arrives.
            if (!afterReplacement) lateReplacement = claimReplacement;
        }
    }

    private void resetReplacement() {
        afterReplacement = false;
        initialCheckUsed = false;
        replacementRetryChecked = false;
        firstRetrySearch = false;
        classicSuccessor = null;
        earlyClassicOwner = null;
        replacementSlowOwners = 0;
        shortScanPending = false;
        lateReplacement = null;
    }

    /** One initial direct call, independent of the later slow-133 scan allowance. */
    public boolean takeInitialReplacementCheck(BleRouteEpoch epoch) {
        if (!epoch.equals(activeEpoch) || failedOwner != null || initialCheckUsed) return false;
        initialCheckUsed = true;
        // The broadcast may race startup. If still absent, leave it for the 133 policy.
        if (lateReplacement != null && lateReplacement.getAsBoolean()) {
            afterReplacement = true;
            lateReplacement = null;
        }
        return afterReplacement;
    }

    /**
     * One earlier registration observation on the *next* registered client after a measured
     * post-update slow 133. Never extends the 32 s late-response window, starts a client, or
     * spends a retry. The normal teardown, process lease and drain precede this admission.
     */
    public boolean takeReplacementRetryCheck(IphoneLeEnrollmentRecordV2 record,
                                             BleRouteToken owner, long now) {
        if (owner == null || !owner.epoch.equals(activeEpoch) || !afterReplacement
                || !initialCheckUsed || replacementRetryChecked || replacementSlowOwners != 1
                || distinctFailures != 1 || consecutiveSlowFailures != 1
                || failedOwner == null || !failedOwner.epoch.equals(activeEpoch)
                || failedOwner.sameOwner(owner)) return false;
        replacementRetryChecked = true;
        // The trace re-entered at 4.55 s. Never transfer this allowance to an unrelated
        // reconnect, stale binding or another owner after a rejected first recovery.
        boolean eligible = current(record, now) && now - lastFailureMs < 12_000L;
        if (eligible && firstRetrySearch) classicSuccessor = owner;
        return eligible;
    }

    /** Record the early Classic edge for a possible later 133. It cannot prove LE availability. */
    public void earlyClassicPrompt(BleRouteToken owner) {
        if (owner != null && owner.epoch.equals(activeEpoch) && afterReplacement
                && initialCheckUsed && failedOwner == null) earlyClassicOwner = owner;
    }

    /**
     * One opportunity to obtain a fresh, connectable LE facade before repeating the
     * failed direct locator. The caller must be in RETRY_WAIT after terminal drain.
     * Spend at most two seconds, and never wait beyond seven seconds from receipt.
     */
    public long takeFirstRetryPresence(BleRouteEpoch epoch, IphoneLeEnrollmentRecordV2 record,
                                       long now) {
        if (!epoch.equals(activeEpoch) || earlyClassicOwner == null) return 0L;
        BleRouteToken prompted = earlyClassicOwner;
        earlyClassicOwner = null;
        if (!afterReplacement || replacementRetryChecked || replacementSlowOwners != 1
                || distinctFailures != 1 || consecutiveSlowFailures != 1
                || !current(record, now) || !prompted.sameOwner(failedOwner)) return 0L;
        long duration = Math.min(2_000L, Math.max(0L, 7_000L - (now - lastFailureMs)));
        firstRetrySearch = duration > 0L;
        return duration;
    }

    /** Only the post-update owner that had an early Classic edge and its admitted successor. */
    public boolean preferReplacementPresence(BleRouteToken scan) {
        return afterReplacement && scan != null && scan.epoch.equals(activeEpoch)
                && ((earlyClassicOwner != null && earlyClassicOwner.sameOwner(scan))
                    || (classicSuccessor != null && classicSuccessor.sameOwner(scan)));
    }

    private void observeReplacementFailure(boolean recent, boolean slow) {
        if (lateReplacement != null) {
            afterReplacement = lateReplacement.getAsBoolean();
            lateReplacement = null;
        }
        if (!afterReplacement) return;
        if (!slow || (!recent && replacementSlowOwners != 0) || replacementSlowOwners >= 3) {
            resetReplacement();
            return;
        }
        replacementSlowOwners++;
        shortScanPending = replacementSlowOwners >= 2;
    }

    // Keep only binding metadata in RAM, never the encryption key or a BluetoothGatt.
    private static String identity(IphoneLeEnrollmentRecordV2 record) {
        return record.selectedClassicAddress + "/" + record.leIdentityAddress + "/"
                + record.helperInstallationId + "/" + record.androidInstallationId + "/"
                + record.committedAtEpochMillis;
    }

    private boolean current(IphoneLeEnrollmentRecordV2 record, long now) {
        return failedOwner != null && record != null && now >= lastFailureMs
                && now - lastFailureMs < HISTORY_TTL_MS && identity(record).equals(enrollment);
    }

    public void failed(IphoneLeEnrollmentRecordV2 record, BleRouteToken owner, long now) {
        failed(record, owner, now, false);
    }

    public void failed(IphoneLeEnrollmentRecordV2 record, BleRouteToken owner, long now,
                       boolean slowFirstResponse) {
        failed(record, owner, now, slowFirstResponse, null, null, false);
    }

    public void failed(IphoneLeEnrollmentRecordV2 record, BleRouteToken owner, long now,
                       boolean slowFirstResponse, AncsConnectionAttemptV2 attempt,
                       BleRouteToken expected, boolean scanRunning) {
        if (record == null || owner == null || !owner.epoch.equals(activeEpoch) || now < 0) return;
        boolean recent = current(record, now);
        if (recent && failedOwner.sameOwner(owner)) return;
        resetSeriesAllowance();
        if (attempt != null && owner.sameOwner(expected) && attempt.repeatedTimeoutSeries()
                && repeatedTimeouts(record, owner, now)) {
            if (slowFirstResponse && scanRunning) {
                scannedBeforeFailureMs = attempt.priorScanMillis(expected);
            }
            nearbyAdvertisement = attempt.failedNearAdvertisement(expected);
        }
        observeReplacementFailure(recent, slowFirstResponse);
        if (!recent) clear();
        distinctFailures = recent ? Math.min(PERSISTENT_FAILURE_COUNT, distinctFailures + 1) : 1;
        consecutiveSlowFailures = slowFirstResponse
                ? Math.min(REPEATED_TIMEOUT_COUNT, consecutiveSlowFailures + 1) : 0;
        if (!slowFirstResponse) {
            // Otherwise a fast error permanently blocks the next control while owners
            // continue failing less than HISTORY_TTL_MS apart, even across route epochs.
            singleCallOwner = null;
            singleCallTimedOut = false;
        }
        else if (singleCallOwner != null && singleCallOwner.sameOwner(owner)) singleCallTimedOut = true;
        failedOwner = owner;
        enrollment = identity(record);
        lastFailureMs = now;
    }

    /** Consume at most one probe per failure series, only after connectGatt returned a wrapper. */
    public boolean takeSingleCallProbe(IphoneLeEnrollmentRecordV2 record, BleRouteToken owner, long now) {
        if (!owner.epoch.equals(activeEpoch) || !current(record, now)
                || singleCallOwner != null || consecutiveSlowFailures < 2 || failedOwner.sameOwner(owner)) {
            return false;
        }
        singleCallOwner = owner;
        return true;
    }

    /**
     * The same first-response timeout with and without retries was observed on KX11.
     * Do not change the first ordinary retry following a failed single-call probe.
     * History belongs to the confirmed enrollment, never to a reused numeric clientIf.
     */
    public boolean repeatedTimeouts(IphoneLeEnrollmentRecordV2 record, BleRouteToken owner, long now) {
        return owner != null && owner.epoch.equals(activeEpoch) && current(record, now)
                && !failedOwner.sameOwner(owner) && singleCallTimedOut && !failedOwner.sameOwner(singleCallOwner)
                && consecutiveSlowFailures >= REPEATED_TIMEOUT_COUNT;
    }

    /** One short scan after a real disconnect in the first publication wait. No 133 credit. */
    public void publicationDisconnected(BleRouteEpoch epoch, IphoneLeEnrollmentRecordV2 record) {
        if (record != null && epoch.equals(activeEpoch)) disconnectedDuringPublication = identity(record);
    }

    public long remaining(BleRouteEpoch epoch, IphoneLeEnrollmentRecordV2 record, long now) {
        if (!epoch.equals(activeEpoch)) return 0;
        if (disconnectedDuringPublication != null) {
            String previous = disconnectedDuringPublication;
            disconnectedDuringPublication = null;
            if (record != null && previous.equals(identity(record)) && failedOwner == null) {
                return PUBLICATION_PRESENCE_WINDOW_MS;
            }
        }
        if (!current(record, now)) {
            // Startup also calls remaining() before the first attempt. Keep the unspent
            // allowance there, but do not transfer a partial series to another identity.
            if (replacementSlowOwners > 0) resetReplacement();
            clear();
            return 0;
        }
        if (distinctFailures < 2) return 0;
        long window = distinctFailures == PERSISTENT_FAILURE_COUNT
                ? MAX_PRESENCE_WINDOW_MS : FIRST_PRESENCE_WINDOW_MS;
        long remaining = Math.max(0L, window - (now - lastFailureMs));
        // Called once on entry to a scan, after the previous owner and drain are released.
        // Keep a shorter existing deadline, and let an eligible advertisement win immediately.
        return shortReplacementScan(epoch)
                ? Math.min(remaining, AndroidCentralRoute.ENROLLED_SCAN_TIMEOUT_MS) : remaining;
    }

    public boolean shortReplacementScan(BleRouteEpoch epoch) {
        return epoch.equals(activeEpoch) && shortScanPending && consecutiveSlowFailures >= 2;
    }

    /**
     * Used only at the existing post-drain retry boundary. No changes to active-call
     * deadlines, admission, owner limits or the two package-replacement allowances.
     */
    public long takeSeriesScan(BleRouteEpoch epoch, IphoneLeEnrollmentRecordV2 record,
                               long now, long remainingMs) {
        if (!epoch.equals(activeEpoch) || !current(record, now)) return remainingMs;
        long reduced = nearbyAdvertisement ? 0L : remainingMs - scannedBeforeFailureMs;
        resetSeriesAllowance();
        return Math.min(remainingMs, Math.max(AndroidCentralRoute.ENROLLED_SCAN_TIMEOUT_MS, reduced));
    }

    private void resetSeriesAllowance() {
        scannedBeforeFailureMs = 0L;
        nearbyAdvertisement = false;
    }

    /** Do not grant the same window again after a null connectGatt or a different failure. */
    public boolean consumeShortReplacementScan(BleRouteEpoch epoch) {
        if (!shortReplacementScan(epoch)) return false;
        shortScanPending = false;
        return true;
    }

    public void clearFor(BleRouteEpoch epoch) {
        if (!epoch.equals(activeEpoch)) return;
        // A late broadcast followed by first-try success must not arm a future reconnect.
        if (lateReplacement != null) lateReplacement.getAsBoolean();
        resetReplacement();
        clear();
    }

    private void clear() {
        resetSeriesAllowance();
        failedOwner = null;
        enrollment = null;
        disconnectedDuringPublication = null;
        distinctFailures = 0;
        consecutiveSlowFailures = 0;
        singleCallOwner = null;
        singleCallTimedOut = false;
    }
}
