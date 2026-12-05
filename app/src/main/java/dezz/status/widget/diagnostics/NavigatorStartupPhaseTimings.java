/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

/** First-call inclusive wall/CPU intervals; absence/running is never a zero duration. */
final class NavigatorStartupPhaseTimings {
    private static final String[] NAMES = {"application_create", "native_runtime_init", "map_create"};
    private static final String[] STATES = {"unknown", "running", "returned", "failed"};
    static String summary(String wire, long age) {
        return summary(wire, null, age);
    }
    static String summary(String wire, String cpuWire, long age) {
        if (wire == null || !wire.matches("[0-3]:[0-9]{1,5}:[0-9]{1,5}(\\|[0-3]:[0-9]{1,5}:[0-9]{1,5}){2}")) return null;
        if (cpuWire != null && !cpuWire.matches("(?:-1|[0-9]{1,5})(?:\\|(?:-1|[0-9]{1,5})){2}")) return null;
        String[] spans = wire.split("\\|", -1);
        String[] cpus = cpuWire == null ? null : cpuWire.split("\\|", -1);
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < 3; i++) {
            String[] fields = spans[i].split(":", -1);
            int state = Integer.parseInt(fields[0]), start = Integer.parseInt(fields[1]), end = Integer.parseInt(fields[2]);
            if (start >= 20000 || end >= 20000 || start > age || end > age
                    || (state == 0 && (start != 0 || end != 0))
                    || (state == 1 && end != 0) || (state >= 2 && end < start)) return null;
            result.append(", ").append(NAMES[i]).append("_state=").append(STATES[state])
                    .append(", ").append(NAMES[i]).append("_start_ms=").append(state == 0 ? "unknown" : start)
                    .append(", ").append(NAMES[i]).append("_duration_ms=").append(state < 2 ? "unknown" : end - start);
            if (cpus != null) {
                int cpu = Integer.parseInt(cpus[i]);
                if ((state < 2 && cpu != -1) || (state >= 2 && cpu > end - start + 2)) return null;
                result.append(", ").append(NAMES[i]).append("_cpu_ms=").append(cpu < 0 ? "unknown" : cpu)
                        .append(", ").append(NAMES[i]).append("_wall_minus_cpu_ms=")
                        .append(cpu < 0 ? "unknown" : Math.max(0, end - start - cpu));
            }
        }
        result.append(", timing_scope=first_main_call_inclusive");
        if (cpus != null) result.append(", cpu_scope=current_main_thread, wall_minus_cpu_cause=unresolved");
        return result.toString();
    }

    static String probeSummary(String wire, String phase, int sample, long age) {
        if (!"main_stack".equals(phase)) return "none".equals(wire) ? "" : null;
        if (wire == null || !wire.matches("[0-9]{1,5}:[0-9]{1,5}:[0-9]{1,5}:(?:-1|[0-5])")) return null;
        String[] fields = wire.split(":", -1);
        int due = Integer.parseInt(fields[0]), lag = Integer.parseInt(fields[1]);
        int cost = Integer.parseInt(fields[2]), state = Integer.parseInt(fields[3]);
        int[] schedule = {2000, 5000, 8000, 12000, 18000};
        int consumed = 0; boolean scheduled = false;
        for (int at : schedule) { if (at <= age) consumed++; if (at == due) scheduled = true; }
        if (!scheduled || sample != consumed || due + lag + cost != age || age >= 20000) return null;
        String[] states = {"NEW", "RUNNABLE", "BLOCKED", "WAITING", "TIMED_WAITING", "TERMINATED"};
        return ", sampler_due_ms=" + due + ", sampler_lateness_ms=" + lag
                + ", stack_probe_duration_ms=" + cost
                + ", main_thread_state=" + (state < 0 ? "unknown" : states[state])
                + ", thread_state_scope=before_stack_probe";
    }
}
