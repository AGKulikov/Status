/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.*;
import dezz.status.widget.settings.*;

/** A direct preview of menu typography. Does not change any panel or HUD renderer. */
public final class SettingsAppearanceActivity extends SettingsActivity {
    @Override protected boolean usesEditorSections() { return false; }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        SharedPreferences prefs = SettingsAppearance.preferences(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(SettingsStyle.background(this));
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int gap = SettingsStyle.dp(this, 18);
        page.setPadding(gap, 0, gap, gap);
        scroll.addView(page);
        LinearLayout appearance = surface(page, gap);
        appearance.addView(title("Тема меню"));
        RadioGroup modes = new RadioGroup(this);
        boolean compact = getResources().getConfiguration().screenWidthDp < 800;
        modes.setOrientation(compact ? RadioGroup.VERTICAL : RadioGroup.HORIZONTAL);
        String[] labels = {"Как в системе", "Светлая", "Тёмная"};
        int[] values = {-1, 1, 2};
        for (int i = 0; i < values.length; i++) {
            RadioButton option = new RadioButton(this);
            option.setId(4100 + i);
            option.setText(labels[i]);
            option.setPaddingRelative(gap/2, 0, gap, 0);
            modes.addView(option);
            if (prefs.getInt("theme", -1) == values[i]) option.setChecked(true);
        }
        modes.setOnCheckedChangeListener((group, id) -> {
            if (id < 4100 || id > 4102 || prefs.getInt("theme",-1) == values[id - 4100]) return;
            prefs.edit().putInt("theme", values[id - 4100]).apply();
            recreate();
        });
        appearance.addView(modes);
        LinearLayout type = surface(page, gap);
        type.addView(title("Размер текста меню"));
        SettingsSeekBar slider = new SettingsSeekBar(this, 18, 1, " sp");
        slider.setMax(8);
        slider.setProgress(SettingsStyle.textSp(this) - 18);
        type.addView(slider, new LinearLayout.LayoutParams(-1, SettingsStyle.dp(this, 56)));
        TextView sample = new TextView(this);
        sample.setText("Так будут выглядеть названия настроек. Размеры текста на HUD, приборке и панелях сохранятся.");
        sample.setTextSize(SettingsStyle.textSp(this));
        sample.setTextColor(SettingsStyle.muted(this));
        sample.setPadding(0, gap/2, 0, gap/2);
        SettingsStyle.keep(sample);
        type.addView(sample);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onProgressChanged(SeekBar bar, int n, boolean user) { sample.setTextSize(18+n); }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                int value = 18 + bar.getProgress();
                if (SettingsStyle.textSp(SettingsAppearanceActivity.this) == value) return;
                prefs.edit().putInt("textSp", value).apply();
                recreate();
            }
        });
        setContentView(scroll);
        SettingsBackNavigation.install(this, scroll);
    }

    private TextView title(String text) {
        TextView heading = new TextView(this);
        heading.setText(text);
        heading.setTypeface(Typeface.DEFAULT_BOLD);
        heading.setTextSize(SettingsStyle.textSp(this));
        return heading;
    }

    private LinearLayout surface(LinearLayout page, int gap) {
        LinearLayout area = new LinearLayout(this);
        area.setOrientation(LinearLayout.VERTICAL);
        area.setPadding(gap, gap, gap, gap);
        area.setBackground(SettingsStyle.rounded(this, SettingsStyle.surface(this), 16));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = gap/2;
        page.addView(area, params);
        return area;
    }
}
