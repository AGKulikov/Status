/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

/** Historical relay compatibility predicate. It never rewrites or logs the signature. */
final class SprutProofGuard {
    enum Reason {
        SAFE("safe"), EMPTY("empty"), PREFIX("prefix"), SLASH("slash"),
        PREFIX_AND_SLASH("prefix_and_slash");
        final String metadata;
        Reason(String metadata) { this.metadata = metadata; }
    }

    static Reason classify(String proof) {
        if (proof.isEmpty()) return Reason.EMPTY;
        char first = proof.charAt(0);
        boolean prefix = !((first >= 'A' && first <= 'Z')
                || (first >= 'a' && first <= 'z') || (first >= '0' && first <= '9'));
        boolean slash = proof.indexOf('/') >= 0;
        return prefix ? (slash ? Reason.PREFIX_AND_SLASH : Reason.PREFIX)
                : slash ? Reason.SLASH : Reason.SAFE;
    }

    private SprutProofGuard() { }
}
