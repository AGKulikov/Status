/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.launcher;

import android.view.Display;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

/** The driver HOME window owns its system flags. The service owns only its top row. */
public final class HomeTopBarPolicy {
    private HomeTopBarPolicy() {}

    public static boolean driverHome(boolean passenger, int displayId) {
        return !passenger && displayId == Display.DEFAULT_DISPLAY;
    }

    public static boolean hideRow(boolean enabled, int displayId, boolean topRow,
                                  boolean homeFocused, boolean navigatorOverHomeFocused) {
        return enabled && displayId == Display.DEFAULT_DISPLAY && topRow
                && (homeFocused || navigatorOverHomeFocused);
    }

    static int systemUi(boolean immersive, boolean hideTop) {
        int ui = View.SYSTEM_UI_FLAG_LAYOUT_STABLE;
        if (immersive || hideTop) {
            ui |= View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
        }
        if (immersive) {
            ui |= View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
        }
        return ui;
    }

    public static void apply(Window window, boolean driver, boolean immersive, boolean enabled) {
        boolean hideTop = driver && enabled;
        // The launch theme starts fullscreen. A non-immersive HOME must also release that
        // window flag when the switch is turned off, not just clear decor visibility bits.
        if (driver) {
            int mask = WindowManager.LayoutParams.FLAG_FULLSCREEN;
            int desired = immersive || hideTop ? mask : 0;
            if ((window.getAttributes().flags & mask) != desired) window.setFlags(desired, mask);
        }
        View decor = window.getDecorView();
        int ui = systemUi(immersive, hideTop);
        if (decor.getSystemUiVisibility() != ui) decor.setSystemUiVisibility(ui);
        decor.requestApplyInsets();
    }
}
