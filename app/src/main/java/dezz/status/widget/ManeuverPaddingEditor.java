/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;

import org.json.JSONException;
import org.json.JSONObject;

import dezz.status.widget.hud.ManeuverCardInsets;

/** Two independent drafts. The first switch to per-side editing inherits even unsaved changes. */
final class ManeuverPaddingEditor {
    interface Slider {
        SeekBar add(LinearLayout group, String label, int initial);
    }

    private final Switch mode;
    private final SeekBar common;
    private final SeekBar[] sides = new SeekBar[4];
    private boolean initialized;

    ManeuverPaddingEditor(LinearLayout parent, JSONObject options, Switch mode, Slider slider) {
        this.mode = mode;
        LinearLayout group = column(parent);
        group.addView(mode);
        LinearLayout uniform = column(group);
        LinearLayout individual = column(group);
        int initial = options.optInt(ManeuverCardInsets.COMMON, 6);
        common = slider.add(uniform, "Внутренние поля", initial);
        String[] labels = {"Слева", "Сверху", "Справа", "Снизу"};
        for (int i = 0; i < sides.length; i++) {
            String key = ManeuverCardInsets.key(i);
            initialized |= options.has(key);
            sides[i] = slider.add(individual, labels[i], options.optInt(key, initial));
        }
        initialized |= mode.isChecked();
        show(uniform, individual);
        mode.setOnCheckedChangeListener((button, enabled) -> {
            if (enabled && !initialized) {
                for (SeekBar side : sides) side.setProgress(common.getProgress());
                initialized = true;
            }
            show(uniform, individual);
        });
    }

    private static LinearLayout column(LinearLayout parent) {
        LinearLayout group = new LinearLayout(parent.getContext());
        group.setOrientation(LinearLayout.VERTICAL);
        parent.addView(group, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return group;
    }

    private void show(LinearLayout uniform, LinearLayout individual) {
        uniform.setVisibility(mode.isChecked() ? View.GONE : View.VISIBLE);
        individual.setVisibility(mode.isChecked() ? View.VISIBLE : View.GONE);
    }

    void apply(JSONObject options) {
        try {
            options.put(ManeuverCardInsets.COMMON, common.getProgress());
            options.put(ManeuverCardInsets.SEPARATE, mode.isChecked());
            if (initialized) {
                for (int i = 0; i < sides.length; i++) {
                    options.put(ManeuverCardInsets.key(i), sides[i].getProgress());
                }
            }
        } catch (JSONException invalid) {
            throw new IllegalStateException(invalid);
        }
    }
}
