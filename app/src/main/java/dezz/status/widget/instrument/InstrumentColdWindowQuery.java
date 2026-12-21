/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.instrument;

import dezz.status.widget.adb.AdbShellResult;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Read-only Android 9 WindowManager evidence before the very first KX11 panel.
 * A full-display activity stack does not describe the actual HUD/menu windows.
 * Never cache the dump, log window titles, or use this for an existing panel.
 */
final class InstrumentColdWindowQuery {
    enum Result { VACANT, OCCUPIED, INCOMPLETE, EXPIRED, TRANSPORT, UNSTABLE }
    /** Only these codes may leave the parser. Never include an owner, title or window contents. */
    enum Conflict { NONE, WINDOW_TYPE, HUD_FRAME, MENU_FRAME, HUD_DUPLICATE, MENU_DUPLICATE,
        OTHER_TASK, OVERLAY }
    private Conflict conflict = Conflict.NONE;

    Conflict conflict() { return conflict; }

    private Result occupied(Conflict cause) {
        conflict = cause;
        return Result.OCCUPIED;
    }

    private static final String HUD = "com.ecarx.hud/com.ecarx.hud.hud.HomeActivity";
    private static final String MENU = "com.ecarx.dimmenu/com.ecarx.dimmenu.MainActivity";
    private static final Pattern HEADER = Pattern.compile("(?m)^  Window #(\\d+) Window\\{[^\\r\\n]+\\}:$");
    private static final Pattern DISPLAY = Pattern.compile(
            "(?m)^    mDisplayId=(\\d+)( stackId=\\d+)? mSession=");
    // Match the graphics collector's bound for the same full WindowManager dump.
    // The generic 128 KiB limit can discard the last windows on a busy head unit.
    private final AdbShellResult frame = new AdbShellResult(1024 * 1024);
    private volatile long startedAt = -1;

    String command(long now) {
        startedAt = now;
        return frame.wrap("dumpsys window windows");
    }

    long age(long now) { return startedAt < 0 ? -1 : now - startedAt; }

    boolean fresh(long now) {
        return startedAt >= 0 && now >= startedAt && now - startedAt <= InstrumentOwnerQuery.MAX_AGE_MS;
    }

    /** Worker parsing and the MAIN queue also spend the freshness budget. Never
     * turn a known conflict into a retry merely because its callback was late. */
    Result atAdmission(Result parsed, long now, long minimumPreparationMs) {
        if (parsed != Result.VACANT) return parsed;
        return fresh(now) && now - startedAt <= InstrumentOwnerQuery.MAX_AGE_MS - minimumPreparationMs
                ? Result.VACANT : Result.EXPIRED;
    }

    Result finish(String output, String error, long now) {
        if (error != null || output == null) return Result.TRANSPORT;
        if (!fresh(now)) return Result.EXPIRED;
        frame.accept(("\n" + output.trim() + "\n").getBytes(StandardCharsets.UTF_8));
        AdbShellResult.Result snapshot = frame.finish();
        if (!snapshot.began || !snapshot.success() || snapshot.truncated) return Result.TRANSPORT;
        return inspectWindows(snapshot.output);
    }

    static Result inspect(String raw) {
        return new InstrumentColdWindowQuery().inspectWindows(raw);
    }

    private Result inspectWindows(String raw) {
        String dump = raw.replace("\r", "");
        if (!dump.startsWith("WINDOW MANAGER WINDOWS (dumpsys window windows)\n")
                || !dump.contains("\n  mSystemBooted=true mDisplayEnabled=true\n")
                || !dump.contains("\n  mDisplayFrozen=false ")
                || dump.contains("DUMP TIMEOUT") || dump.contains("Permission Denial"))
            return Result.INCOMPLETE;
        Matcher headers = HEADER.matcher(dump);
        boolean hud = false, menu = false;
        if (!headers.find()) return Result.INCOMPLETE;
        int index = 0;
        int windows = 0;
        do {
            if (!Integer.toString(index++).equals(headers.group(1))) return Result.INCOMPLETE;
            String title = headers.group();
            int start = headers.end();
            boolean more = headers.find();
            String row = dump.substring(start, more ? headers.start() : dump.length());
            Matcher display = DISPLAY.matcher(row);
            if (!display.find() || row.contains("\n  Window #")) return Result.INCOMPLETE;
            boolean target = "2".equals(display.group(1));
            boolean task = display.group(2) != null;
            if (display.find()) return Result.INCOMPLETE;
            if (target) {
                windows++;
                boolean shown = row.contains("\n    isOnScreen=true\n");
                boolean hidden = row.contains("\n    isOnScreen=false\n");
                if (shown == hidden) return Result.INCOMPLETE;
                if (shown) {
                    if (!row.contains("\n    mHasSurface=true isReadyForDisplay()=true "))
                        return Result.UNSTABLE;
                    if (task) {
                        if (!row.contains(" ty=BASE_APPLICATION ")) return occupied(Conflict.WINDOW_TYPE);
                        if (title.endsWith(" u0 " + HUD + "}:") && row.contains(" package=com.ecarx.hud ")) {
                            if (hud) return occupied(Conflict.HUD_DUPLICATE);
                            if (!row.contains("\n    mFrame=[0,720][728,906] ")) return occupied(Conflict.HUD_FRAME);
                            hud = true;
                        } else if (title.endsWith(" u0 " + MENU + "}:") && row.contains(" package=com.ecarx.dimmenu ")) {
                            if (menu) return occupied(Conflict.MENU_DUPLICATE);
                            if (!row.contains("\n    mFrame=[728,720][1568,1032] ")) return occupied(Conflict.MENU_FRAME);
                            menu = true;
                        } else return occupied(Conflict.OTHER_TASK);
                    } else if (!passiveOverlay(title, row)) return occupied(Conflict.OVERLAY);
                } else if (task && !row.contains("\n    mHasSurface=false ")) {
                    return Result.UNSTABLE;
                }
            }
            if (!more) break;
        } while (true);
        return hud && menu && windows >= 2 ? Result.VACANT : Result.INCOMPLETE;
    }

    private static boolean passiveOverlay(String title, String row) {
        if (!row.contains(" ty=APPLICATION_OVERLAY ")) return false;
        // The stock transparent backing window can coexist with the two lower
        // activities in mode 1. A call, camera or other foreground surface cannot.
        if (title.endsWith(" u0 Sys2038:" + MENU + "}:"))
            return row.contains(" package=com.ecarx.dimmenu ") && row.contains(" fmt=TRANSPARENT")
                    && row.contains("\n    mFrame=[0,0][1920,1080] ");
        return row.contains("NOT_FOCUSABLE") && (row.contains(" package=plus.monjaro ")
                || row.contains(" package=ru.natro.statuswidget "));
    }
}
