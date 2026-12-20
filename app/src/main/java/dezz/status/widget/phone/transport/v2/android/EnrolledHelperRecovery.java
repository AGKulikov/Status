// SPDX-License-Identifier: GPL-3.0-or-later
package dezz.status.widget.phone.transport.v2.android;

import dezz.status.widget.phone.transport.v2.IphoneLeEnrollmentProtocolV2;
import dezz.status.widget.phone.transport.v2.IphoneLeEnrollmentRecordV2;
import java.util.UUID;

/** Local read/diagnostic policy only. No result of this class authenticates a peer. */
final class EnrolledHelperRecovery {
    private EnrolledHelperRecovery() {}

    static final String UNAVAILABLE = "storage_unavailable";
    static final String INVALID = "record_invalid";
    static final String MISSING = "record_absent";
    static final String CONTEXT = "record_context_mismatch";

    // Failure to read either stored slot must never look like permission to use the other.
    static String readIssue(boolean hasPending, String pending, boolean hasActive, String active) {
        if (hasPending && pending.isEmpty() || hasActive && active.isEmpty()) return UNAVAILABLE;
        if (!hasPending && !hasActive) return MISSING;
        if (hasPending && IphoneLeEnrollmentRecordV2.parse(pending) == null
                || hasActive && IphoneLeEnrollmentRecordV2.parse(active) == null) return INVALID;
        return "";
    }

    // Only the pre-GATT read is retried. Never retry a peer rejection, write or enrollment.
    static long retryDelay(String issue, int attempt) {
        if (!UNAVAILABLE.equals(issue)) return 0L;
        switch (attempt) {
            case 0: return 500L;
            case 1: return 1500L;
            case 2: return 3000L;
            default: return 0L;
        }
    }

    /** Called only AFTER neither eligible record verified. Never reveal or trust a claimed ID. */
    static String rejection(byte[] response, String connected,
                            IphoneLeEnrollmentRecordV2 pending, IphoneLeEnrollmentRecordV2 active) {
        IphoneLeEnrollmentRecordV2 selected = pending != null ? pending : active;
        if (selected == null) return MISSING;
        if (!selected.leIdentityAddress.equalsIgnoreCase(connected)) return "locator_mismatch";
        try {
            IphoneLeEnrollmentProtocolV2.requireFrame(response,
                    IphoneLeEnrollmentProtocolV2.AUTH_FRAME_BYTES,
                    IphoneLeEnrollmentProtocolV2.KIND_ROUTINE_PROOF, "reply");
            UUID claim = IphoneLeEnrollmentProtocolV2.uuidAt(response, 2);
            if (claim.getLeastSignificantBits() == 0 && claim.getMostSignificantBits() == 0) {
                return "invalid_reply";
            }
            if (!selected.helperInstallationId.equals(claim)) {
                if (pending != null && active != null && active.helperInstallationId.equals(claim)) {
                    return "previous_helper_claim_during_replacement";
                }
                return "other_helper_claim";
            }
            return "proof_not_verified";
        } catch (IllegalArgumentException malformed) {
            return "invalid_reply";
        }
    }
}
