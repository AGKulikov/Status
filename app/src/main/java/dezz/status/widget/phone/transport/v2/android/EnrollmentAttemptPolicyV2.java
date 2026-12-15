/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2.android;

import dezz.status.widget.phone.transport.v2.IphoneLeEnrollmentRecordV2;
import java.util.UUID;

/** Decisions for one explicit enrollment. A retry never establishes identity. */
final class EnrollmentAttemptPolicyV2 {
    enum Prior { NEW, REPLACE, FOREIGN, UNREADABLE, PENDING }

    private EnrollmentAttemptPolicyV2() {}

    static Prior prior(String encoded, boolean hasActive, boolean hasPending,
                       String selected, UUID androidId) {
        if (hasPending) return Prior.PENDING;
        if (!hasActive && encoded.isEmpty()) return Prior.NEW;
        IphoneLeEnrollmentRecordV2 prior = IphoneLeEnrollmentRecordV2.parse(encoded);
        if (!hasActive || prior == null) return Prior.UNREADABLE;
        return prior.selectedClassicAddress.equals(selected)
                && prior.androidInstallationId.equals(androidId) ? Prior.REPLACE : Prior.FOREIGN;
    }

    static boolean acceptsConsent(long current, long dialog, String selected, String dialogAddress,
                                  Prior prior, boolean replace) {
        return current != 0 && current == dialog && !selected.isEmpty()
                && selected.equalsIgnoreCase(dialogAddress)
                && (prior == Prior.NEW && !replace || prior == Prior.REPLACE && replace);
    }

    static boolean canRetryBondedH(int status, long elapsedMs, long remainingMs,
                                   boolean bonded, boolean eligible, boolean retried) {
        if (retried || !bonded || !eligible || remainingMs < 1500) return false;
        // Allow one read after native SMP or a delayed stack failure. Never retry a
        // successful read with a bad proof, invalid handle, or explicit ATT rejection.
        if (status == 5 || status == 15) return true;
        return elapsedMs >= 29_000L && (status == 133 || status == 147 || status == 257);
    }
}
