/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import org.json.JSONException;
import org.json.JSONObject;

/** Owns the RPC response trees from one private snapshot pipeline. None are mutated or exposed. */
final class SprutCatalogSnapshot {
    private final JSONObject rooms, accessories, types;
    private final String serial;
    private final int revision;
    private final long savedAt;

    SprutCatalogSnapshot(JSONObject rooms, JSONObject accessories, JSONObject types,
                         String serial, int revision, long savedAt) {
        this.rooms = rooms; this.accessories = accessories; this.types = types;
        this.serial = serial; this.revision = revision; this.savedAt = savedAt;
    }

    String encode() {
        try {
            return new JSONObject().put("schema", 1).put("savedAt", savedAt)
                    .put("hubSerial", serial).put("revision", revision).put("rooms", rooms)
                    .put("accessories", accessories).put("serviceTypes", types).toString();
        } catch (JSONException malformed) { throw new IllegalStateException("Invalid catalog snapshot", malformed); }
    }
}
