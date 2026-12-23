/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.instrument;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The process name is only a hint to request fresh evidence, never a priority signal. */
final class DimMenuObservation {
    static final String PID_QUERY = " && if command -v pidof >/dev/null; then "
            + "p=$(pidof com.ecarx.dimmenu 2>/dev/null); "
            + "printf '\\nNATRO_DIM_PID=%s\\n' \"$p\"; fi";
    private static final Pattern PID = Pattern.compile("(?m)^NATRO_DIM_PID=([1-9][0-9]{0,7})?\\r?$");
    private String previous;
    private long buttonAt = -1, pauseAt = -1;

    /** MAIN only. Independent budgets so a key edge cannot suppress the actual pause. */
    boolean admitMedia(boolean pause, long receivedAt, long now) {
        if (receivedAt < 0 || now < receivedAt || now - receivedAt > 1_500) return false;
        long previousAt = pause ? pauseAt : buttonAt;
        if (previousAt >= 0 && now - previousAt < 30_000) return false;
        if (pause) pauseAt = now;
        else buttonAt = now;
        return true;
    }
    private static String pid(String output) {
        if (output == null) return null;
        Matcher m = PID.matcher(output);
        if (!m.find()) return null;
        String value = m.group(1);
        return m.find() ? null : value == null ? "" : value;
    }

    static String processState(String output) {
        String current = pid(output);
        return current == null ? "unknown" : current.isEmpty() ? "absent" : "present";
    }

    boolean restarted(String output) {
        String current = pid(output);
        if (current == null) return false;
        boolean appeared = previous != null && !current.isEmpty() && !current.equals(previous);
        previous = current;
        return appeared;
    }

    // Debug-only. Filter before crossing ADB. No raw titles, tokens, window content or
    // unidentified package names go to the journal. An absent match proves nothing.
    static final String SNAPSHOT = "appops get com.ecarx.dimmenu SYSTEM_ALERT_WINDOW" + PID_QUERY
            + "; printf '\\nNATRO_DIM_GLOBAL='; settings get global NaviMode; "
            + "dumpsys -t 1 SurfaceFlinger --list | grep -E 'com\\.ecarx\\.dimmenu([^A-Za-z0-9_.]|$)'"
            + " | head -n 8 | sed 's/.*/NATRO_DIM_LAYER/'; dumpsys -t 1 window windows"
            + " | grep -B 2 -A 40 'mOwnerUid=.*package=com\\.ecarx\\.dimmenu'"
            + " | grep -E 'Window #[0-9]|mDisplayId=|mOwnerUid=|mAttrs=|mHasSurface=|"
            + "mFrame=|mAppOpVisibility=|mSurfaceShown=|isVisible=|shown=' | head -c 8192";
    private static final Pattern OWNER = Pattern.compile(
            "(?m)^\\s*mOwnerUid=\\d+\\s+.*?\\bpackage=com\\.ecarx\\.dimmenu(?:\\s|$)");
    private static final Pattern DISPLAY = Pattern.compile("(?m)^\\s*mDisplayId=(\\d{1,5})\\b");
    private static final Pattern GLOBAL = Pattern.compile("(?m)^NATRO_DIM_GLOBAL=([1-4])\\r?$");
    private static final Pattern LAYER = Pattern.compile("(?m)^NATRO_DIM_LAYER\\r?$");
    private static final Pattern FIELD = Pattern.compile("\\b(?:(?:mHasSurface|mAppOpVisibility|"
            + "mSurfaceShown|shown|isVisible)=(?:true|false)\\b|ty=(?:APPLICATION_OVERLAY|"
            + "SYSTEM_ALERT|SYSTEM_OVERLAY|[0-9]{1,4})\\b|mFrame=(?:\\[-?\\d{1,5},-?\\d{1,5}\\]){2})");

    static String describe(String output, String expectedPid) {
        String current = pid(output);
        StringBuilder summary = new StringBuilder("process=")
                .append(current == null ? "unknown" : current.isEmpty() ? "absent"
                        : expectedPid == null ? "present" : current.equals(expectedPid) ? "same" : "different")
                .append(" appop=").append(InstrumentOemPolicy.appOpState(output));
        int count = 0;
        if (output != null && output.length() <= 10_000) {
            Matcher global = GLOBAL.matcher(output);
            summary.append(" global_mode=").append(global.find() ? global.group(1) : "unknown");
            summary.append(" sf_name_match=").append(LAYER.matcher(output).find() ? "yes" : "unconfirmed");
            for (String block : output.split("(?m)(?=^[ \\t]*(?:Window #\\d+|mDisplayId=))")) {
                Matcher display = DISPLAY.matcher(block);
                if (!display.find() || !OWNER.matcher(block).find()) continue;
                summary.append(" window={display=").append(display.group(1));
                Matcher field = FIELD.matcher(block);
                while (field.find() && summary.length() < 850) summary.append(' ').append(field.group());
                summary.append('}');
                if (++count >= 4 || summary.length() >= 850) break;
            }
        }
        if (count == 0) summary.append(" window=unconfirmed");
        return summary.append(" physical_pixels=unobserved").toString();
    }
}
