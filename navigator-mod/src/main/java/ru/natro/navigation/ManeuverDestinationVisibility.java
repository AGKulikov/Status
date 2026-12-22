/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import org.json.JSONObject;
import java.util.function.Consumer;

/** Keep the current fixed card alongside each independent map replacement. */
final class ManeuverDestinationVisibility {
    static String apply(String snapshot, String hudReplacement, String clusterReplacement) {
        return apply(snapshot, hudReplacement, clusterReplacement, null);
    }

    static String apply(String snapshot, String hudReplacement, String clusterReplacement,
                        Consumer<String> observe) {
        Prepared prepared = prepare(snapshot);
        if (observe != null) {
            String decision = prepared.decision(hudReplacement, clusterReplacement);
            if (decision != null) observe.accept(decision);
        }
        return prepared.payload;
    }

    static final class Prepared {
        final String payload;
        final String identity, source;
        final boolean current;

        Prepared(String payload, String identity, String source, boolean current) {
            this.payload = payload;
            this.identity = identity;
            this.source = source;
            this.current = current;
        }

        String decision(String hud, String cluster) {
            if (identity == null) return null;
            return "current=" + current + "; maneuver=" + identity + "; source=" + source
                    + "; hud_matches=" + (current && identity.equals(hud))
                    + "; cluster_matches=" + (current && identity.equals(cluster));
        }
    }

    // Only the immutable per-frame decision is used after local map rendering.
    // Its outcome can never hold up delivery of the fixed card to either display.
    static Prepared prepare(String snapshot) {
        try {
            JSONObject root = new JSONObject(snapshot);
            JSONObject card = new JSONObject(root.optString("maneuverCardJson", "{}"));
            if (card.optBoolean("visible") && card.has("primaryVisible")) {
                String identity = card.optString("maneuverIdentity", "");
                boolean current = !identity.isEmpty() && identity.equals(root.optString("maneuverIdentity", ""));
                if (!current) card.put("visible", false);
                card.put("hudVisible", current).put("clusterVisible", current);
                root.put("maneuverCardJson", card.toString());
                return new Prepared(root.toString(), identity,
                        card.optString("source", "fixed_command"), current);
            }
        } catch (Exception invalid) {
            // Preserve the invalid/hidden frame so the receiving parser still rejects it.
        }
        return new Prepared(snapshot, null, null, false);
    }
    private ManeuverDestinationVisibility() {}
}
