package dezz.status.widget.instrument;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.ArrayList;
import java.util.List;

/** Read-only Android 9 `am stack list` snapshot; ambiguity never grants screen ownership. */
final class InstrumentDisplayOwner {
    private static final Pattern STACK = Pattern.compile("(?m)^Stack id=\\d+ [^\\r\\n]*\\bdisplayId=(\\d+)\\b[^\\r\\n]*$");
    // Android 9 uses ICU: unlike the host JVM, an unescaped closing brace is invalid.
    private static final Pattern TOP = Pattern.compile("\\bvisible=true\\s+topActivity=ComponentInfo\\{([^}]+)\\}");
    private static final Pattern BOUNDS = Pattern.compile("\\bbounds=\\[(-?\\d+),(-?\\d+)\\]\\[(-?\\d+),(-?\\d+)\\]");

    /** Counts only: no raw task dump or unrelated application names in logs. */
    static String describe(String output, int display, String packageName) {
        Snapshot value = inspect(output, display, packageName);
        if (value == null) return "snapshot=invalid";
        return "target_stacks=" + value.stacks + ", visible_panel=" + value.own
                + ", visible_other=" + value.other + ", unparsed_visible=" + value.unparsed
                + ", overlapping_other=" + value.overlapping + ", outside_panel=" + value.outside
                + ", unknown_bounds=" + value.unknownBounds + ", scope=panel_stack_bounds";
    }
    static boolean owns(String output, int display, String packageName) {
        Snapshot value = inspect(output, display, packageName);
        return owns(value);
    }

    private static boolean owns(Snapshot value) {
        return value != null && value.own == 1 && value.unparsed == 0
                && value.malformedHeaders == 0 && value.unknownBounds == 0 && value.overlapping == 0;
    }

    /** Only for re-presenting a live KX11 panel in mode 3. Never used for close, mode
     * changes or starting a task. The normal ownership test above remains stack-based. */
    static final class WakeOwner {
        final boolean strict, lowerOemTasks;
        final String description;

        WakeOwner(Snapshot snapshot, int display) {
            strict = owns(snapshot) && snapshot.unknownLines == 0;
            String reason = strict ? "clear_stacks" : classifyOverlap(snapshot, display);
            lowerOemTasks = "lower_oem_tasks".equals(reason);
            StringBuilder text = new StringBuilder("wake_owner=").append(reason);
            if (snapshot != null) {
                text.append(" target_stacks=").append(snapshot.stacks)
                        .append(" target_tasks=").append(snapshot.tasks)
                        .append(" visible_panel=").append(snapshot.own)
                        .append(" visible_other=").append(snapshot.other)
                        .append(" overlapping_other=").append(snapshot.overlapping)
                        .append(" foreign_dashboards=").append(snapshot.foreignDashboard)
                        .append(" unknown_bounds=").append(snapshot.unknownBounds)
                        .append(" unparsed_visible=").append(snapshot.unparsed);
                // Only sanitized roles and rectangles. No package, task IDs, names or raw dump.
                int shown = 0;
                for (VisibleStack row : snapshot.visible) {
                    if (++shown > 4) { text.append(" more_stacks=true"); break; }
                    text.append(" ").append(row.role).append("_stack=").append(row.stack)
                            .append(" tasks=").append(row.tasks).append(" task=").append(row.task);
                }
            }
            description = text.toString();
        }

        private static String classifyOverlap(Snapshot s, int display) {
            if (s == null || s.malformedHeaders != 0 || s.unparsed != 0
                    || s.unknownLines != 0 || s.unknownBounds != 0) return "ambiguous_snapshot";
            if (s.own != 1) return "panel_count";
            if (display != 2 || s.overlapping == 0) return "unsupported_geometry";
            if (s.foreignDashboard != 0) return "foreign_owner";
            // KX11 field observations WHITE_BAR_552935_RU and GEELY_KX11_KNOWLEDGE_RU.
            // StackInfo repeats topActivity on every task. Only a SINGLE task in a stack
            // can unambiguously narrow a full display container to its lower rectangle.
            boolean hud = false, menu = false;
            for (VisibleStack row : s.visible) {
                if (row.tasks != 1 || row.task == null) return "ambiguous_task";
                if (!row.stack.same(row.task) && !row.stack.at(0, 0, 1920, 1080))
                    return "unexpected_stack";
                switch (row.role) {
                    case "panel":
                        if (!row.task.at(0, 0, 1920, 720)) return "panel_bounds";
                        break;
                    case "hud":
                        if (hud || !row.task.at(0, 720, 728, 906)) return "hud_conflict";
                        hud = true;
                        break;
                    case "menu":
                        if (menu || !row.task.at(728, 720, 1568, 1032)) return "menu_conflict";
                        menu = true;
                        break;
                    default:
                        return "unrecognized_activity";
                }
            }
            return hud || menu ? "lower_oem_tasks" : "unproven_overlap";
        }
    }

    static WakeOwner forWake(String output, int display, String packageName) {
        return new WakeOwner(inspect(output, display, packageName, true), display);
    }

    private static final class VisibleStack {
        final String role;
        final Area stack, task;
        final int tasks;

        VisibleStack(String owner, String panel, Area stack, Area task, int tasks) {
            if (owner.equals(panel)) role = "panel";
            else if (owner.equals("com.ecarx.hud/.hud.HomeActivity")
                    || owner.equals("com.ecarx.hud/com.ecarx.hud.hud.HomeActivity")) role = "hud";
            else if (owner.equals("com.ecarx.dimmenu/.MainActivity")
                    || owner.equals("com.ecarx.dimmenu/com.ecarx.dimmenu.MainActivity")) role = "menu";
            else role = "other";
            this.stack = stack;
            this.task = tasks == 1 ? task : null;
            this.tasks = tasks;
        }
    }

    /** A stock DIM/HUD stack may coexist below the panel, never over it. */
    static boolean regionVacant(String output, int display, String pkg, int width, int height) {
        if (width <= 0 || height <= 0 || !"ok".equals(closeReason(output, display, pkg, true)))
            return false;
        Snapshot value = inspect(output.trim(), display, pkg);
        if (value == null || value.foreignDashboard != 0) return false;
        Area panel = new Area(0, 0, width, height);
        for (Area area : value.others) if (area.intersects(panel)) return false;
        return true;
    }

    /** A foreign dashboard must retain DIM even after our own task has been removed. */
    static InstrumentPanelCloseCoordinator.Owner ownerAfterClose(String output, int display,
                                                                  String packageName) {
        return ownerAfterClose(output, display, packageName, false);
    }

    /** Only an exit-framed, complete command can establish an empty display. */
    static InstrumentPanelCloseCoordinator.Owner ownerAfterClose(String output, int display,
                                                                  String packageName, boolean complete) {
        if (!"ok".equals(closeReason(output, display, packageName, complete)))
            return InstrumentPanelCloseCoordinator.Owner.UNKNOWN;
        Snapshot value = inspect(output.trim(), display, packageName);
        return value.foreignDashboard == 0 ? InstrumentPanelCloseCoordinator.Owner.FREE
                : InstrumentPanelCloseCoordinator.Owner.OTHER;
    }

    static String describeClose(String output, int display, String packageName, boolean complete) {
        String reason = closeReason(output, display, packageName, complete);
        Snapshot value = output == null ? null : inspect(output.trim(), display, packageName);
        return "reason=" + reason + ", complete=" + complete
                + (value == null ? "" : ", all_stacks=" + value.allStacks + ", target_tasks="
                    + value.tasks + ", foreign_dashboards=" + value.foreignDashboard
                    + ", malformed_headers=" + value.malformedHeaders + ", unknown_lines=" + value.unknownLines)
                + ", " + describe(output == null ? null : output.trim(), display, packageName);
    }

    private static String closeReason(String output, int display, String packageName, boolean complete) {
        if (output == null || !output.trim().startsWith("Stack id=")) return "missing_stack_header";
        Snapshot value = inspect(output.trim(), display, packageName);
        if (value == null || value.allStacks == 0) return "invalid_snapshot";
        if (value.malformedHeaders != 0) return "malformed_stack_header";
        if (value.unknownLines != 0) return "unknown_snapshot_line";
        if (value.unparsed != 0) return "unparsed_visible_or_task";
        if (value.unknownBounds != 0) return "unknown_bounds";
        if (value.own != 0) return "panel_still_visible";
        if (!complete && (value.stacks == 0 || value.tasks == 0)) return "empty_unconfirmed";
        return "ok";
    }

    private static Snapshot inspect(String output, int display, String packageName) {
        return inspect(output, display, packageName, false);
    }

    private static Snapshot inspect(String output, int display, String packageName, boolean forWake) {
        if (output == null || output.length() > 128 * 1024 || display < 0
                || packageName == null || packageName.isEmpty()) return null;
        Snapshot value = new Snapshot();
        for (String line : output.split("\\r?\\n")) {
            String trimmed = line.trim();
            boolean stack = STACK.matcher(line).matches();
            if (trimmed.startsWith("Stack") && !stack)
                value.malformedHeaders++;
            if (!trimmed.isEmpty() && !stack && !trimmed.startsWith("taskId=")
                    && !trimmed.startsWith("configuration=")) value.unknownLines++;
        }
        Matcher headers = STACK.matcher(output);
        int start = -1;
        boolean target = false;
        String header = "";
        String component = packageName + "/dezz.status.widget.instrument.InstrumentPanelActivity";
        while (true) {
            boolean next = headers.find();
            int end = next ? headers.start() : output.length();
            if (start >= 0 && target) {
                value.stacks++;
                String owner = null;
                int tasks = 0;
                Area taskArea = null;
                for (String line : output.substring(start, end).split("\\r?\\n")) {
                    // A malformed/truncated next stack header must not hide a foreign owner.
                    if (line.trim().startsWith("Stack id=")) value.unparsed++;
                    if (line.contains("taskId=")) {
                        value.tasks++;
                        tasks++;
                        if (!line.contains("visible=true") && !line.contains("visible=false"))
                            value.unparsed++;
                    }
                    if (!line.contains("visible=true")) continue;
                    if (forWake) taskArea = Area.readVisibleTask(line.trim());
                    Matcher top = TOP.matcher(line);
                    if (!top.find()) { value.unparsed++; continue; }
                    String observed = top.group(1);
                    if (top.find() || (owner != null && !owner.equals(observed))) value.unparsed++;
                    owner = observed;
                }
                if (owner != null) {
                    // StackInfo repeats the stack's visible/topActivity for each task.
                    // Use stack bounds, not an arbitrary (possibly background) task's bounds.
                    Area area = Area.read(header);
                    if (forWake) value.visible.add(new VisibleStack(owner, component, area, taskArea, tasks));
                    if (area == null) value.unknownBounds++;
                    if (component.equals(owner)) {
                        value.own++;
                        value.panel = area;
                    } else {
                        value.other++;
                        if (area != null) value.others.add(area);
                        // These are OEM presentation surfaces, not a competing dashboard.
                        // Any other visible activity (including another Natro page) retains DIM.
                        if (!owner.startsWith("com.ecarx.dimmenu/")
                                && !owner.startsWith("com.ecarx.hud/")) value.foreignDashboard++;
                    }
                }
            }
            if (!next) break;
            value.allStacks++;
            header = headers.group();
            start = headers.end();
            target = Integer.toString(display).equals(headers.group(1));
        }
        if (value.panel != null) for (Area area : value.others) {
            if (value.panel.intersects(area)) value.overlapping++;
            else value.outside++;
        }
        return value;
    }

    private static final class Snapshot {
        int allStacks, stacks, tasks, own, other, unparsed, overlapping, outside, unknownBounds, foreignDashboard,
                malformedHeaders, unknownLines;
        Area panel;
        final List<Area> others = new ArrayList<>();
        final List<VisibleStack> visible = new ArrayList<>();
    }

    private static final class Area {
        final int left, top, right, bottom;
        Area(int left, int top, int right, int bottom) {
            this.left = left; this.top = top; this.right = right; this.bottom = bottom;
        }
        static Area readVisibleTask(String line) {
            if (!line.startsWith("taskId=") || line.lastIndexOf("taskId=") != 0
                    || line.indexOf("visible=") != line.lastIndexOf("visible=")
                    || line.indexOf("bounds=") != line.lastIndexOf("bounds=")) return null;
            int end = line.indexOf(':');
            if (end <= 7) return null;
            for (int i = 7; i < end; ++i) {
                if (line.charAt(i) < '0' || line.charAt(i) > '9') return null;
            }
            return read(line);
        }
        static Area read(String header) {
            Matcher bounds = BOUNDS.matcher(header);
            if (!bounds.find()) return null;
            try {
                Area area = new Area(Integer.parseInt(bounds.group(1)), Integer.parseInt(bounds.group(2)),
                        Integer.parseInt(bounds.group(3)), Integer.parseInt(bounds.group(4)));
                if (bounds.find() || area.left >= area.right || area.top >= area.bottom) return null;
                return area;
            } catch (NumberFormatException invalid) { return null; }
        }
        boolean intersects(Area other) {
            return left < other.right && other.left < right && top < other.bottom && other.top < bottom;
        }
        boolean at(int l, int t, int r, int b) {
            return left == l && top == t && right == r && bottom == b;
        }
        boolean same(Area other) {
            return at(other.left, other.top, other.right, other.bottom);
        }
        @Override public String toString() {
            return "[" + left + "," + top + "][" + right + "," + bottom + "]";
        }
    }
}
