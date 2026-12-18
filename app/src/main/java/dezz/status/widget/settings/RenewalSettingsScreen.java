/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.settings;

import android.content.res.Configuration;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import androidx.appcompat.app.AppCompatActivity;
import dezz.status.widget.R;

/** Presentation only. The :renewal process keeps its own lifecycle and explicit consent dialogs. */
public abstract class RenewalSettingsScreen extends AppCompatActivity {
    protected int BG, CARD, SUB, LIGHT, DIM, MINT, BLUE, AMBER, labelSp, alertTheme;

    @Override protected void onCreate(Bundle state) {
        SettingsAppearance.configure(this);
        super.onCreate(state);
        BG = SettingsStyle.background(this);
        CARD = SettingsStyle.surface(this);
        SUB = SettingsStyle.input(this);
        LIGHT = SettingsStyle.ink(this);
        DIM = SettingsStyle.muted(this);
        MINT = getColor(R.color.settings_success);
        BLUE = SettingsStyle.accent(this);
        AMBER = getColor(R.color.settings_warning);
        labelSp = SettingsStyle.textSp(this);
        alertTheme = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES ? android.R.style.Theme_Material_Dialog_Alert
                : android.R.style.Theme_Material_Light_Dialog_Alert;
    }

    protected final void installScreen(View content, String title, int overlay) {
        setContentView(content);
        // The live ECARX overlay owner is in another process. Preserve the previous safe inset.
        View host = findViewById(android.R.id.content);
        host.setPadding(0, overlay, 0, 0);
        SettingsBackNavigation.install(this, content, title, this::finish);
    }

    protected final void styleAction(Button button, boolean primary) {
        SettingsStyle.button(button, primary);
    }
}
