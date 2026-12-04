/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class SprutCatalogSnapshotTest {
    @Test public void parsingAndLiveEventsDoNotMutateTheOwnedRpcTrees() throws Exception {
        JSONObject rooms = new JSONObject(SprutFixtures.ROOMS);
        JSONObject accessories = new JSONObject(SprutFixtures.ACCESSORIES);
        JSONObject types = new JSONObject("{\"service\":{\"types\":{}}}");
        SprutCatalogSnapshot snapshot = new SprutCatalogSnapshot(rooms, accessories, types,
                "captured-session", 123, 456L);
        String encodedBefore = snapshot.encode();
        SprutCatalog catalog = SprutProtocolAdapter.parseCatalog(rooms, accessories);
        assertEquals(1, catalog.find(new SprutPath(101, 201, 301)).currentValue());
        assertEquals(1, SprutProtocolAdapter.applyEventUpdate(catalog,
                new JSONObject(SprutFixtures.COVER_OPENING_EVENT)));
        assertEquals(2, catalog.find(new SprutPath(101, 201, 301)).currentValue());
        assertEquals(encodedBefore, snapshot.encode());
        JSONObject saved = new JSONObject(snapshot.encode());
        assertEquals("captured-session", saved.getString("hubSerial"));
        assertEquals(123, saved.getInt("revision"));
        assertEquals(456L, saved.getLong("savedAt"));
    }
}
