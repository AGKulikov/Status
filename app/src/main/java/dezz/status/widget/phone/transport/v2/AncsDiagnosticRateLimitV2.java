/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2;

import java.util.LinkedHashMap;
import java.util.Map;

/** Diagnostic-only coalescing. Caller keys must be fixed event/reason names, never peer data. */
public final class AncsDiagnosticRateLimitV2 {
    private static final int MAX_KEYS = 64;
    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private long evictedSuppressed;
    private static final class Entry { long last; long suppressed; Entry(long now) { last = now; } }

    /** -1 means coalesce; otherwise returns count of coalesced records since the previous emit. */
    public synchronized long acquire(String reason, long now, long quietMs) {
        Entry entry = entries.get(reason);
        if (entry == null) {
            if (entries.size() == MAX_KEYS) {
                String first = entries.keySet().iterator().next();
                evictedSuppressed += entries.remove(first).suppressed;
            }
            entries.put(reason, new Entry(now));
            return 0L;
        }
        if (now >= entry.last && now - entry.last < quietMs) {
            entry.suppressed++;
            return -1L;
        }
        long count = entry.suppressed;
        entry.last = now;
        entry.suppressed = 0L;
        return count;
    }

    public synchronized long evictedSuppressed() { return evictedSuppressed; }
    public synchronized int keyCount() { return entries.size(); }
}
