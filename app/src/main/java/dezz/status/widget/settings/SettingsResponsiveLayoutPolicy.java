/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package dezz.status.widget.settings;

/**
 * Pure geometry policy shared by the settings hub and local JVM tests.
 *
 * <p>The primary regression profile comes from the user's ECARX display dump: the built-in
 * display is 1920x720 at logical 160 dpi; after the permanent 160 px left rail and 64 px top
 * system inset an ordinary Activity receives 1760x656 dp. Keep these constants explicit so new
 * settings UI is checked against the actual wide/low head unit instead of a phone portrait.</p>
 */
public final class SettingsResponsiveLayoutPolicy {
    public static final int TARGET_PHYSICAL_WIDTH_PX = 1920;
    public static final int TARGET_PHYSICAL_HEIGHT_PX = 720;
    public static final int TARGET_LOGICAL_DENSITY_DPI = 160;
    public static final int TARGET_SYSTEM_LEFT_INSET_PX = 160;
    public static final int TARGET_SYSTEM_TOP_INSET_PX = 64;
    public static final int TARGET_APP_WIDTH_DP = 1760;
    public static final int TARGET_APP_HEIGHT_DP = 656;

    public static final int MIN_SPLIT_WIDTH_DP = 760;
    public static final int MIN_CONTENT_WIDTH_DP = 420;
    public static final int MIN_SIDEBAR_WIDTH_DP = 260;
    public static final int MAX_SIDEBAR_WIDTH_DP = 360;

    private SettingsResponsiveLayoutPolicy() {
    }

    public static boolean useSplitPane(int availableWidthDp) {
        return availableWidthDp >= MIN_SPLIT_WIDTH_DP;
    }

    public static int sidebarWidthDp(int availableWidthDp) {
        if (!useSplitPane(availableWidthDp)) return availableWidthDp;
        int preferred = Math.round(availableWidthDp * .30f);
        int maxByContent = Math.max(MIN_SIDEBAR_WIDTH_DP,
                availableWidthDp - MIN_CONTENT_WIDTH_DP);
        return clamp(preferred, MIN_SIDEBAR_WIDTH_DP,
                Math.min(MAX_SIDEBAR_WIDTH_DP, maxByContent));
    }

    /** Reserve a useful preview only when the actual editor can still hold a full controls row.
     * An existing split already owns the second pane. Nested editors always use one column. */
    public static int editorPreviewWidthDp(int editorWidthDp, boolean insideSplit) {
        if (insideSplit || editorWidthDp < 920) return 0;
        return clamp(Math.round(editorWidthDp * .32f), 280, Math.min(560, editorWidthDp - 640));
    }

    private static int clamp(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }
}
