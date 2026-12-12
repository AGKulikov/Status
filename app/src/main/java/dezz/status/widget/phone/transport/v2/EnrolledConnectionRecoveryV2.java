/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

/** Recent pre-connection 133s for the sole enrolled phone on the serialized Route A worker. */
public final class EnrolledConnectionRecoveryV2 {
    private static final long FIRST_PRESENCE_WINDOW_MS = 30_000L;
    public static final long MAX_PRESENCE_WINDOW_MS = 60_000L;
    private static final long HISTORY_TTL_MS = 120_000L;
    private static final int PERSISTENT_FAILURE_COUNT = 3;
    private BleRouteEpoch activeEpoch;
    private String enrollment;
    private BleRouteToken failedOwner;
    private long lastFailureMs;
    private int distinctFailures;
    private int consecutiveSlowFailures;
    private boolean singleCallProbeUsed;

    public void activate(BleRouteEpoch epoch, IphoneAcquisitionModeV2 mode) {
        activeEpoch = epoch;
        if (mode != IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY) clear();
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
        if (record == null || owner == null || !owner.epoch.equals(activeEpoch) || now < 0) return;
        boolean recent = current(record, now);
        if (recent && failedOwner.sameOwner(owner)) return;
        if (!recent) clear();
        distinctFailures = recent ? Math.min(PERSISTENT_FAILURE_COUNT, distinctFailures + 1) : 1;
        consecutiveSlowFailures = slowFirstResponse ? Math.min(2, consecutiveSlowFailures + 1) : 0;
        failedOwner = owner;
        enrollment = identity(record);
        lastFailureMs = now;
    }

    /** Consume at most one probe per failure series, only after connectGatt returned a wrapper. */
    public boolean takeSingleCallProbe(IphoneLeEnrollmentRecordV2 record, BleRouteToken owner, long now) {
        if (!owner.epoch.equals(activeEpoch) || !current(record, now)
                || singleCallProbeUsed || consecutiveSlowFailures < 2 || failedOwner.sameOwner(owner)) {
            return false;
        }
        singleCallProbeUsed = true;
        return true;
    }

    public long remaining(BleRouteEpoch epoch, IphoneLeEnrollmentRecordV2 record, long now) {
        if (!epoch.equals(activeEpoch)) return 0;
        if (!current(record, now)) {
            clear();
            return 0;
        }
        if (distinctFailures < 2) return 0;
        long window = distinctFailures == PERSISTENT_FAILURE_COUNT
                ? MAX_PRESENCE_WINDOW_MS : FIRST_PRESENCE_WINDOW_MS;
        return Math.max(0L, window - (now - lastFailureMs));
    }

    public void clearFor(BleRouteEpoch epoch) {
        if (epoch.equals(activeEpoch)) clear();
    }

    private void clear() {
        failedOwner = null;
        enrollment = null;
        distinctFailures = 0;
        consecutiveSlowFailures = 0;
        singleCallProbeUsed = false;
    }
}
