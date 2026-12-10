/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

/** Recent pre-connection 133s for the sole enrolled phone on the serialized Route A worker. */
public final class EnrolledConnectionRecoveryV2 {
    public static final long PRESENCE_WINDOW_MS = 30_000L;
    private static final long HISTORY_TTL_MS = 120_000L;
    private BleRouteEpoch activeEpoch;
    private String enrollment;

    public void activate(BleRouteEpoch epoch, IphoneAcquisitionModeV2 mode) {
        activeEpoch = epoch;
        if (mode != IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY) clear();
    }

    private BleRouteToken failedOwner;
    private long lastFailureMs;
    private boolean repeated;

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
        if (record == null || owner == null || !owner.epoch.equals(activeEpoch) || now < 0) return;
        boolean recent = current(record, now);
        if (recent && failedOwner.sameOwner(owner)) return;
        repeated = recent;
        failedOwner = owner;
        enrollment = identity(record);
        lastFailureMs = now;
    }

    public long remaining(BleRouteEpoch epoch, IphoneLeEnrollmentRecordV2 record, long now) {
        if (!epoch.equals(activeEpoch)) return 0;
        if (!current(record, now)) {
            clear();
            return 0;
        }
        return repeated ? Math.max(0L, PRESENCE_WINDOW_MS - (now - lastFailureMs)) : 0;
    }

    public void clearFor(BleRouteEpoch epoch) {
        if (epoch.equals(activeEpoch)) clear();
    }

    private void clear() {
        failedOwner = null;
        enrollment = null;
        repeated = false;
    }
}
