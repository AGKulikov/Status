/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2.android;

/** Route worker only. One aggregate at retirement, no addresses, packet contents or device references. */
final class EnrolledScanStatsV2 {
    boolean enrolled, returned, threw;
    int failure, results, missing, other, stale, nonConnectable, bondRejected, selectionRejected, qualified;

    String summary(long ageNanos) {
        return "enrolled_scan_end duration_ms=" + Math.max(0L, ageNanos / 1_000_000L)
                + ", start_returned=" + returned + ", start_threw=" + threw + ", failure=" + failure
                + ", results=" + results + ", missing=" + missing + ", other=" + other
                + ", stale=" + stale + ", non_connectable=" + nonConnectable
                + ", bond_rejected=" + bondRejected + ", selection_rejected=" + selectionRejected
                + ", qualified=" + qualified;
    }
}
