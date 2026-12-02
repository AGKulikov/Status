/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

import java.util.LinkedHashMap;

/** Bounded process RAM. Replay timestamps do not form part of producer record identity. */
final class NavigatorStartupDeduplicator {
    static final int LIMIT = 512;
    enum Result { NEW, DUPLICATE, CONFLICT }
    private final LinkedHashMap<String, String> seen = new LinkedHashMap<>();
    synchronized Result classify(NavigatorStartupEvent event) {
        String previous = seen.get(event.identity);
        if (event.summary.equals(previous)) return Result.DUPLICATE;
        return previous == null ? Result.NEW : Result.CONFLICT;
    }
    // Remember only accepted records: rate-limited first delivery may be recovered by replay.
    synchronized void accepted(NavigatorStartupEvent event) {
        seen.put(event.identity, event.summary);
        while (seen.size() > LIMIT) seen.remove(seen.keySet().iterator().next());
    }
    synchronized int size() { return seen.size(); }
    synchronized void clear() { seen.clear(); }
}
