/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.settings;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;

/** android.jar-only host for the isolated transaction tests. AppCompat chrome is tested in Gradle. */
public abstract class RenewalSettingsScreen extends Activity {
    protected int BG, CARD, SUB, LIGHT, DIM, MINT, BLUE, AMBER, labelSp, alertTheme;

    private static int color(String key) {
        return Color.parseColor(System.getProperty("lab.settings_" + key));
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        BG = color("background");
        CARD = color("group_background");
        SUB = color("search_background");
        LIGHT = color("primary_text");
        DIM = color("secondary_text");
        MINT = color("success");
        BLUE = color("accent");
        AMBER = color("warning");
        labelSp = 20;
        alertTheme = android.R.style.Theme_Material_Dialog_Alert;
    }

    protected final void installScreen(View content, String title) {
        // Simulate the measured safe area supplied by the app's shared header.
        int overlay = Math.round(70 * getResources().getDisplayMetrics().density);
        FrameLayout host = new FrameLayout(this);
        int height = Math.round(64 * getResources().getDisplayMetrics().density);
        FrameLayout.LayoutParams body = new FrameLayout.LayoutParams(-1, -1);
        body.topMargin = overlay + height;
        host.addView(content, body);
        TextView heading = new TextView(this);
        heading.setText(title);
        heading.setTextSize(23);
        heading.setTextColor(LIGHT);
        FrameLayout.LayoutParams header = new FrameLayout.LayoutParams(-1, height);
        header.topMargin = overlay;
        host.addView(heading, header);
        setContentView(host);
    }

    protected final void styleAction(Button button, boolean primary) {
        button.setAllCaps(false);
        button.setTextSize(labelSp);
        button.setMinHeight(Math.round(52 * getResources().getDisplayMetrics().density));
        button.setTextColor(primary ? color("on_accent") : BLUE);
        button.setBackgroundColor(primary ? BLUE : SUB);
    }
}
