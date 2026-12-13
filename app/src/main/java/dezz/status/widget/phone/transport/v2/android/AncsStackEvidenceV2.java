/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2.android;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pie-only observations. Neither a notified registration nor a nearby timer identifies a cause. */
final class AncsStackEvidenceV2 {
    private static final int MAX_CHARS = 1 << 20;
    static final int AMBIGUOUS_CLIENT = -2;
    private static final int WINDOW_MS = 100;
    private static final String MAC = "(?:[0-9a-fA-F]{2}:){5}[0-9a-fA-F]{2}";
    private static final Pattern PEER = Pattern.compile(MAC);
    // logcat -v epoch (threadtime layout). Never parse a matching phrase in an unrelated tag.
    private static final Pattern LOG = Pattern.compile(
            "(?m)^[ \\t]*([0-9]{1,12})\\.([0-9]{3})(?:[0-9]{3})?[ \\t]+([0-9]{1,9})[ \\t]+"
            + "[0-9]{1,9}[ \\t]+[A-Z][ \\t]+([\\w.-]{1,64})[ \\t]*:[ \\t]*+([^\\r\\n]{1,1024})$");
    private static final Pattern CLIENT = Pattern.compile(
            "onClientConnectionState\\(\\) - status=([0-9]{1,5}) clientIf=([0-9]{1,3}) device=(" + MAC + ")");
    private static final Pattern NOTICE = Pattern.compile(
            "bta_gattc_conn_cback:\\s+cif=([0-9]{1,3}) connected=0 conn_id=0x([0-9a-fA-F]{1,4})"
            + " reason=0x([0-9a-fA-F]{1,4})$");
    private static final Pattern SECTION = Pattern.compile("(?m)^[ \\t]*Connection Events:[ \\t]*$");
    private static final Pattern ROW = Pattern.compile(
            "\\r?\\n[ \\t]*([0-9]{2}-[0-9]{2} [0-9]{2}:[0-9]{2}:[0-9]{2})\\.([0-9]{3})[ \\t]+"
            + "(CONNECTED|DISCONNECTED)[ \\t]+(" + MAC + ")(?:[ \\t]+reason=([0-9]{1,5}))?[ \\t]*(?=\\r?\\n|$)");
    private static final DateTimeFormatter LOCAL_SECOND =
            DateTimeFormatter.ofPattern("MM-dd HH:mm:ss", Locale.ROOT);

    private final long callbackWallMs;
    private final long windowMs;
    private final long contextMs;

    AncsStackEvidenceV2(long firstWallMs, long callbackWallMs) {
        this.callbackWallMs = callbackWallMs;
        // A fast failure must not borrow a previous registration's last message.
        contextMs = firstWallMs <= 0L || firstWallMs > callbackWallMs ? -1L
                : Math.min(40_000L, callbackWallMs - firstWallMs);
        windowMs = Math.min(WINDOW_MS, contextMs);
    }

    private static long age(Matcher line, long callbackWallMs) {
        return callbackWallMs - (Long.parseLong(line.group(1)) * 1000 + Integer.parseInt(line.group(2)));
    }

    /** Exact process, peer, status and time are necessary. Never infer clientIf from native fan-out. */
    int clientIf(String text, int pid, int status, String peer) {
        if (text == null || text.length() > MAX_CHARS || callbackWallMs <= 0 || pid <= 0
                || peer == null || !PEER.matcher(peer).matches()) return -1;
        int found = -1;
        boolean[] seen = new boolean[256];
        Matcher line = LOG.matcher(text);
        while (line.find()) {
            if (!"BluetoothGatt".equals(line.group(4))) continue;
            long delta = age(line, callbackWallMs);
            if (delta < 0 || delta > windowMs) continue;
            Matcher client = CLIENT.matcher(line.group(5).trim());
            if (!client.matches()) continue;
            int id = Integer.parseInt(client.group(2));
            boolean matches = Integer.parseInt(line.group(3)) == pid
                    && Integer.parseInt(client.group(1)) == status && peer.equalsIgnoreCase(client.group(3));
            if (id < 1 || id > 255) {
                if (matches) return -1;
                continue;
            }
            // A second use of this clientIf, even for another peer/status, makes
            // the native message (which carries no peer) unsafe to single out.
            if (id == found || (matches && (found != -1 || seen[id]))) return AMBIGUOUS_CLIENT;
            if (matches) found = id;
            seen[id] = true;
        }
        return found;
    }

    /** Nearby process/peer context only. A registration or GATT wrapper cannot be inferred. */
    String peerContext(String text, int pid, String peer) {
        if (text == null || text.length() > MAX_CHARS || contextMs < 0 || pid <= 0
                || peer == null || !PEER.matcher(peer).matches()) return "peer_context=unavailable";
        long nearest = Long.MAX_VALUE;
        int count = 0, last = -1;
        Matcher line = LOG.matcher(text);
        while (line.find()) {
            if (!"BluetoothGatt".equals(line.group(4)) || Integer.parseInt(line.group(3)) != pid) continue;
            long delta = age(line, callbackWallMs);
            if (delta < 0 || delta > contextMs) continue;
            Matcher client = CLIENT.matcher(line.group(5).trim());
            if (!client.matches() || !peer.equalsIgnoreCase(client.group(3))) continue;
            count++;
            if (delta < nearest) {
                nearest = delta;
                last = Integer.parseInt(client.group(1));
            } else if (delta == nearest) last = -1;
        }
        return "peer_callbacks=" + count + (count == 0 ? "" : last < 0 ? ", peer_latest=ambiguous"
                : ", peer_last_status=" + last + ", peer_last_age_ms=" + nearest);
    }

    /** Fan-out details require independent framework evidence from this very buffer.
     * A native client number by itself never proves attribution to our callback. */
    String connectionLogcat(String text, int pid, int status, String peer) {
        int client = clientIf(text, pid, status, peer);
        return "client_if=" + (client > 0 ? Integer.toString(client)
                : client == AMBIGUOUS_CLIENT ? "ambiguous" : "unknown")
                + ", " + logcat(text, client, client > 0);
    }

    String logcat(String text, int clientIf) {
        return logcat(text, clientIf, false);
    }

    private String logcat(String text, int clientIf, boolean verified) {
        if (text == null || text.isEmpty()) return "native=absent";
        if (text.length() > MAX_CHARS) return "native=oversize";
        if (callbackWallMs <= 0) return "native=clock_unknown";
        int notices = 0, opens = 0, timers = 0;
        int matched = 0, invalid = 0, nativePid = -1, matchedReason = -1;
        long matchedAge = -1, timerAge = -1, openAge = -1;
        boolean mixed = false;
        String observed = "native=no_match";
        Matcher line = LOG.matcher(text);
        while (line.find()) {
            long delta = age(line, callbackWallMs);
            if (delta < 0 || delta > windowMs) continue;
            String tag = line.group(4);
            if (!tag.startsWith("bt_") && !"bluetooth".equals(tag)) continue;
            String message = line.group(5).trim();
            if (message.contains("L2CAP - l2c_link_timeout() link state 3 ")) {
                timers++;
                timerAge = delta;
            }
            if (message.contains("bta_gattc_open_fail:") && message.contains("GATT_ERROR(133)")) {
                opens++;
                openAge = delta;
            }
            Matcher notice = NOTICE.matcher(message);
            if (!notice.find()) continue;
            notices++;
            int pid = Integer.parseInt(line.group(3));
            if (nativePid != -1 && nativePid != pid) mixed = true;
            nativePid = pid;
            int cif = Integer.parseInt(notice.group(1));
            int connId = Integer.parseInt(notice.group(2), 16);
            int reason = Integer.parseInt(notice.group(3), 16);
            if (cif == 0 || cif > 255 || (connId & 255) != cif) {
                invalid++;
                observed = "native=invalid_id";
            } else if (clientIf > 0 && cif != clientIf) {
                observed = "native=other_client";
            } else {
                matched++;
                matchedReason = reason;
                matchedAge = delta;
                observed = (clientIf > 0 ? "native=client_near" : "native=unassigned")
                        + ", native_cif=" + cif + ", native_conn_id=" + connId
                        + ", native_reason=" + reason + ", native_age_ms=" + delta;
            }
        }
        // The separate open failure can have conn_id=0 even when the notice has a valid ID.
        if (notices > 1 || opens > 1 || timers > 1) observed = "native=ambiguous";
        if (verified && notices > 1) {
            // Keep the aggregate ambiguous. A unique matching row describes only the
            // selected clientIf within the fan-out, never the timer or the root cause.
            boolean unique = matched == 1 && invalid == 0 && !mixed && nativePid > 0;
            observed += ", client_matches=" + matched + ", client_scope="
                    + (unique ? "single_in_fanout" : matched == 0 ? "absent" : "ambiguous");
            if (unique) observed += ", client_notice_reason=" + matchedReason
                    + ", client_notice_age_ms=" + matchedAge;
        }
        if (verified && opens == 1 && timers == 1) {
            observed += ", nearby_signal=l2cap_timer_and_open_133, timer_age_ms=" + timerAge
                    + ", open_age_ms=" + openAge;
        }
        return observed + ", native_notices=" + notices + ", open_133_near=" + opens
                + ", timer_near=" + timers;
    }

    String connectionEvents(String dump, String peer) {
        return connectionEvents(dump, peer, false);
    }

    String connectionEvents(String dump, String peer, boolean distinguishPeers) {
        if (dump == null || dump.isEmpty()) return "events=absent";
        if (dump.length() > MAX_CHARS) return "events=oversize";
        if (peer == null || !PEER.matcher(peer).matches()) return "events=peer_unknown";
        if (callbackWallMs <= 0) return "events=clock_unknown";
        Matcher section = SECTION.matcher(dump);
        if (!section.find()) return "events=absent";
        int start = section.end();
        if (section.find()) return "events=ambiguous";

        // Pie omits year and UTC offset. Compare the two possible local seconds directly, even
        // across midnight on New Year's Eve. Never use today's date to interpret an old callback.
        ZoneId zone = ZoneId.systemDefault();
        long second = callbackWallMs - callbackWallMs % 1000;
        String current = LOCAL_SECOND.format(Instant.ofEpochMilli(second).atZone(zone));
        String previous = LOCAL_SECOND.format(Instant.ofEpochMilli(second - 1000).atZone(zone));
        Matcher row = ROW.matcher(dump);
        int disconnects = 0, peerRows = 0;
        String result = null;
        while (row.region(start, dump.length()).lookingAt()) {
            start = row.end();
            if (!"DISCONNECTED".equals(row.group(3))) continue;
            long offset = Integer.parseInt(row.group(2));
            if (previous.equals(row.group(1))) offset -= 1000;
            else if (!current.equals(row.group(1))) continue;
            long delta = callbackWallMs - second - offset;
            if (delta < 0 || delta > windowMs) continue;
            disconnects++;
            if (!peer.equalsIgnoreCase(row.group(4))) continue;
            peerRows++;
            if (row.group(5) == null || Integer.parseInt(row.group(5)) > 65535)
                result = "events=invalid_reason";
            else result = "events=peer_near, events_reason=" + Integer.parseInt(row.group(5))
                    + ", events_age_ms=" + delta;
        }
        if (disconnects > 1) {
            if (!distinguishPeers) return "events=ambiguous";
            String counts = ", event_rows=" + disconnects + ", peer_rows=" + peerRows;
            // Do not attribute one peer's duplicate disconnects to a particular client.
            if (peerRows == 1) return result + counts;
            return "events=ambiguous" + counts;
        }
        return disconnects == 0 ? "events=no_match" : result == null ? "events=other_peer" : result;
    }
}
