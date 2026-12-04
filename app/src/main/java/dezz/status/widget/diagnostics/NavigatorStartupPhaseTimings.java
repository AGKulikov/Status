/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

/** Version367's fixed first-call inclusive intervals; absence/running is never a zero duration. */
final class NavigatorStartupPhaseTimings {
    private static final String[] NAMES = {"application_create", "native_runtime_init", "map_create"};
    private static final String[] STATES = {"unknown", "running", "returned", "failed"};
    static String summary(String wire, long age) {
        if (wire == null || !wire.matches("[0-3]:[0-9]{1,5}:[0-9]{1,5}(\\|[0-3]:[0-9]{1,5}:[0-9]{1,5}){2}")) return null;
        String[] spans = wire.split("\\|", -1);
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
        }
        return result.append(", timing_scope=first_main_call_inclusive").toString();
    }
}
