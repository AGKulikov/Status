/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;

/** Bounded memory-only observations. An apply return is never evidence of disk completion. */
public final class PreferenceWriteDiagnostics {
    private static final int ACTIVE_LIMIT = 16, RECENT_LIMIT = 32, TEXT_LIMIT = 3_500;
    private static final Object LOCK = new Object();
    private static final Map<Long, Write> ACTIVE = new LinkedHashMap<>();
    private static final ArrayDeque<Write> RECENT = new ArrayDeque<>();
    private static long sequence, started, completed, activeEvicted, recentEvicted;
    private static boolean enabled;

    private PreferenceWriteDiagnostics() {}

    private static final class Write {
        final long id, startedAt, threadId;
        final String owner, operation;
        long delegatedAt = -1, endedAt = -1;
        String outcome = "active";
        Write(long id, String owner, String operation, long now, long threadId) {
            this.id = id; this.owner = owner; this.operation = operation;
            this.startedAt = now; this.threadId = threadId;
        }
    }

    /** Only fixed source-owned labels are retained; arbitrary namespace names are not logged. */
    public static String owner(String namespace, boolean deviceProtected) {
        String name = namespace;
        if (name != null && name.startsWith("ru.natro.statuswidget_")) {
            name = name.substring("ru.natro.statuswidget_".length());
        }
        String allowed = "unknown";
        if (name != null) switch (name) {
            case "preferences": case "phone_telemetry": case "launcher_navigation":
            case "launcher_media_broadcast_v1": case "automation_state_v1":
            case "mqtt_shortcut_catalog_v1": case "screen_reservation_state_v1":
            case "startup_work_state": case "launcher_media_playback_history":
            case "launcher_media_auto_resume_state": case "phone_package_replace_recovery":
            case "vehicle_external_state": case "vehicle_buttons": case "media_buttons":
            case "instrument_panel": case "natro_settings_ui_v1":
            case "monjaro_drive_modes_prefs": case "live_activity_push_provisioning_v1":
            case "live_activity_apns_metadata_v1": case "natro_file_manager_v1":
            case "natro_service_mode_original": case "natro_service_mode_self":
                allowed = name;
                break;
            default: break;
        }
        return (deviceProtected ? "DE:" : "CE:") + allowed;
    }

    public static long begin(String owner, String operation, long now, long threadId) {
        synchronized (LOCK) {
            if (!enabled) return 0L;
            // Reclassify here too: callers cannot inject an arbitrary diagnostic label.
            boolean device = owner != null && owner.startsWith("DE:");
            String name = owner != null && (owner.startsWith("DE:") || owner.startsWith("CE:"))
                    ? owner.substring(3) : null;
            String op = "apply".equals(operation) ? "apply"
                    : "backup_flush".equals(operation) ? "backup_flush" : "commit";
            long id = ++sequence;
            if (ACTIVE.size() == ACTIVE_LIMIT) {
                ACTIVE.remove(ACTIVE.keySet().iterator().next()); activeEvicted++;
            }
            String classified = owner != null && (owner.startsWith("DE:") || owner.startsWith("CE:"))
                    ? owner(name, device) : "UNKNOWN:unknown";
            ACTIVE.put(id, new Write(id, classified, op, now, threadId));
            started++;
            return id;
        }
    }

    public static void delegated(long id, long now) {
        synchronized (LOCK) {
            Write write = ACTIVE.get(id);
            if (write != null) write.delegatedAt = now;
        }
    }

    public static void finish(long id, String outcome, long now) {
        synchronized (LOCK) {
            Write write = ACTIVE.remove(id);
            if (write == null) return; // Disabled/cleared, or explicitly counted tracking eviction.
            write.endedAt = now;
            write.outcome = "returned_true".equals(outcome) ? "returned_true"
                    : "returned_false".equals(outcome) ? "returned_false"
                    : "apply_returned".equals(outcome) ? "apply_returned" : "threw";
            if (RECENT.size() == RECENT_LIMIT) { RECENT.removeFirst(); recentEvicted++; }
            RECENT.addLast(write); completed++;
        }
    }

    public static void clear() {
        synchronized (LOCK) {
            ACTIVE.clear(); RECENT.clear(); started = completed = activeEvicted = recentEvicted = 0;
            // Keep sequence monotonic so a late pre-clear return cannot match a newer operation.
        }
    }

    public static void setEnabled(boolean value) {
        synchronized (LOCK) {
            enabled = value;
            if (!value) clear();
        }
    }

    /** Called only by the existing diagnostic snapshot worker/export. No preference/SDK reads. */
    public static String snapshot(long now) {
        synchronized (LOCK) {
            StringBuilder out = new StringBuilder("PREF_WRITES source=wrapper_observations; ")
                    .append("async_disk_completion=unknown; fsync_owner_attribution=candidate_only\n")
                    .append("pref_started=").append(started).append(", pref_completed=").append(completed)
                    .append(", pref_active=").append(ACTIVE.size())
                    .append(", pref_active_evicted=").append(activeEvicted)
                    .append(", pref_recent_retained=").append(RECENT.size())
                    .append(", pref_recent_evicted=").append(recentEvicted).append('\n');
            int activeShown = 0, recentShown = 0;
            for (Write write : ACTIVE.values()) {
                if (!append(out, write, now)) break;
                activeShown++;
            }
            // Newest API submissions matter most when correlating a framework QueuedWork stall.
            for (java.util.Iterator<Write> i = RECENT.descendingIterator(); i.hasNext();) {
                if (!append(out, i.next(), now)) break;
                recentShown++;
            }
            out.append("pref_active_omitted=").append(ACTIVE.size() - activeShown)
                    .append(", pref_recent_omitted=").append(RECENT.size() - recentShown).append('\n');
            return out.toString();
        }
    }

    private static boolean append(StringBuilder out, Write write, long now) {
        String line = "PREF_WRITE id=" + write.id + ", owner=" + write.owner
                + ", op=" + write.operation + ", thread_id=" + write.threadId
                + ", started_uptime_ms=" + write.startedAt
                + ", phase=" + (write.endedAt >= 0 ? write.outcome
                    : write.delegatedAt >= 0 ? "delegate_started" : "gate_wait")
                + ", age_ms=" + Math.max(0, now - write.startedAt)
                + ", gate_wait_ms=" + (write.delegatedAt < 0 ? -1 : Math.max(0, write.delegatedAt - write.startedAt))
                + ", api_ms=" + (write.endedAt < 0 || write.delegatedAt < 0 ? -1
                    : Math.max(0, write.endedAt - write.delegatedAt))
                + ("apply".equals(write.operation) ? ", disk_completion=unknown" : "") + '\n';
        if (out.length() + line.length() > TEXT_LIMIT - 100) return false;
        out.append(line); return true;
    }
}
