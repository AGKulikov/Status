/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.shade;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;

import dezz.status.widget.Preferences;
import dezz.status.widget.settings.SettingsEditorLayout;
import dezz.status.widget.settings.SettingsSection;
import dezz.status.widget.settings.SettingsStyle;
import dezz.status.widget.launcher.LauncherElementFrame;

/** Direct move/resize editor for every shade module. */
public final class SystemShadeEditorActivity extends dezz.status.widget.settings.SettingsActivity {
    private SystemShadeStore store;
    private SystemShadeConfig config;
    private FrameLayout canvas;
    private FrameLayout stage;
    @Override public View settingsPreview() { return stage; }
    private LinearLayout elements;
    private LinearLayout controls;
    @Nullable private SystemShadeConfig.Element selected;
    private boolean rebuildingControls;

    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        store = new SystemShadeStore(new Preferences(this));
        config = store.load();
        setTitle("Компоновка системной шторки");

        ScrollView root = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(16), dp(6), dp(16), dp(16));
        root.addView(form);
        elements = new LinearLayout(this);
        elements.setOrientation(LinearLayout.VERTICAL);
        form.addView(SettingsEditorLayout.section(elements, SettingsSection.MAIN, "Элементы"));
        controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.VERTICAL);
        form.addView(SettingsEditorLayout.section(controls, SettingsSection.APPEARANCE));

        // Geometry remains in the same logical space as the live shade. Android handles the
        // inverse transform for local hit-testing. Frames also need it for raw screen deltas.
        stage = new FrameLayout(this) {
            @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
                super.onLayout(changed, left, top, right, bottom);
                if (canvas.getWidth() == 0 || canvas.getHeight() == 0) return;
                float scale = Math.min(getWidth() / (float) canvas.getWidth(),
                        getHeight() / (float) canvas.getHeight());
                canvas.setPivotX(0f);
                canvas.setPivotY(0f);
                canvas.setScaleX(scale);
                canvas.setScaleY(scale);
                canvas.setTranslationX((getWidth() - canvas.getWidth() * scale) * .5f);
                canvas.setTranslationY((getHeight() - canvas.getHeight() * scale) * .5f);
                for (int i = 0; i < canvas.getChildCount(); i++) {
                    ((LauncherElementFrame) canvas.getChildAt(i)).setEditorViewportScale(scale);
                }
            }
        };
        stage.setMinimumWidth(dp(1080));
        stage.setContentDescription("Компоновка шторки");
        stage.setBackground(SettingsStyle.rounded(this, Color.rgb(4, 6, 10), 16));
        canvas = new FrameLayout(this);
        canvas.setClipChildren(false);
        GradientDrawable panel = new GradientDrawable();
        panel.setColor(parse(config.panelColor, Color.rgb(10, 13, 18)));
        canvas.setBackground(panel);
        FrameLayout.LayoutParams canvasParams = new FrameLayout.LayoutParams(
                SystemShadeConfig.LOGICAL_WIDTH, config.panelHeightPx, Gravity.TOP | Gravity.LEFT);
        stage.addView(canvas, canvasParams);
        form.addView(stage);
        setContentView(root);
        dezz.status.widget.settings.SettingsBackNavigation.install(this, root);
        buildFrames();
        selected = state == null ? config.elements.get(0)
                : config.element(SystemShadeConfig.Kind.fromId(state.getString("selectedShadeElement")));
        buildControls();
    }

    @Override protected void onSaveInstanceState(@NonNull Bundle state) {
        if (selected != null) state.putString("selectedShadeElement", selected.kind.id);
        super.onSaveInstanceState(state);
    }

    @Override protected void onPause() {
        store.save(config);
        SystemShadeService.reconcile(this, false);
        super.onPause();
    }

    @Override protected void flushSettingsDraft() { if (config != null) store.save(config); }

    private void buildFrames() {
        canvas.removeAllViews();
        for (SystemShadeConfig.Element element : config.elements) {
            if (!element.visible) continue;
            LauncherElementFrame frame = new LauncherElementFrame(this, element.kind.id,
                    element.kind.title, (id, x, y, width, height) -> {
                        SystemShadeConfig.Element changed = config.element(
                                SystemShadeConfig.Kind.fromId(id));
                        changed.x = x;
                        changed.y = y;
                        changed.width = width;
                        changed.height = height;
                        config.normalize();
                        store.save(config);
                    });
            TextView preview = new TextView(this);
            preview.setText(previewText(element.kind));
            preview.setTextColor(parse(element.textColor, Color.WHITE));
            preview.setTextSize(element.textSizeSp);
            preview.setGravity(Gravity.CENTER);
            preview.setPadding(element.paddingPx, element.paddingPx,
                    element.paddingPx, element.paddingPx);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(parse(element.backgroundColor, Color.DKGRAY));
            bg.setCornerRadius(element.cornerRadiusPx);
            preview.setBackground(bg);
            frame.setContent(preview);
            frame.setEditMode(true, config.editorSnapPx);
            frame.setMinimumGeometryPx(80, 48);
            frame.setOnClickListener(view -> editElement(element));
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(element.width, element.height);
            params.leftMargin = element.x;
            params.topMargin = element.y;
            canvas.addView(frame, params);
        }
        SettingsEditorLayout.setPreviewAvailable(stage, canvas.getChildCount() != 0);
    }

    private void editElement(SystemShadeConfig.Element element) {
        selected = element;
        buildControls();
        SettingsEditorLayout.showField(controls);
    }

    private void buildControls() {
        if (rebuildingControls) return;
        rebuildingControls = true;
        controls.removeAllViews();
        elements.removeAllViews();
        TextView hint = new TextView(this);
        hint.setText("Перетащите элемент на шторке или потяните за угол, чтобы изменить размер.");
        hint.setTextColor(SettingsStyle.muted(this));
        hint.setPadding(0, 0, 0, dp(8));
        elements.addView(hint);
        for (SystemShadeConfig.Element element : config.elements) {
            MaterialSwitch toggle = new MaterialSwitch(this);
            toggle.setText(element.kind.title);
            toggle.setChecked(element.visible);
            toggle.setOnCheckedChangeListener((button, checked) -> {
                element.visible = checked;
                store.save(config);
                buildFrames();
                selected = element;
                buildControls();
            });
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(toggle, new LinearLayout.LayoutParams(0, -2, 1));
            MaterialButton edit = new MaterialButton(this);
            edit.setText("Настроить");
            edit.setContentDescription("Настроить элемент «" + element.kind.title + "»");
            edit.setOnClickListener(view -> editElement(element));
            row.addView(edit);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.bottomMargin = dp(6);
            elements.addView(row, params);
        }
        SystemShadeConfig.Element value = selected;
        if (value != null) {
            title(value.kind.title);
            slider("Шрифт", 10, 120, value.textSizeSp, next -> value.textSizeSp = next);
            slider("Размер иконок", 16, 180, value.iconSizePx, next -> value.iconSizePx = next);
            slider("Внутренний отступ", 0, 100, value.paddingPx, next -> value.paddingPx = next);
            slider("Интервал", 0, 80, value.gapPx, next -> value.gapPx = next);
            slider("Прозрачность", 0, 100, value.opacityPercent,
                    next -> value.opacityPercent = next);
            slider("Скругление", 0, 120, value.cornerRadiusPx,
                    next -> value.cornerRadiusPx = next);
            if (value.kind == SystemShadeConfig.Kind.ACTIONS) {
                slider("Столбцы кнопок", 1, 8, value.columns, next -> value.columns = next);
            }
        }
        rebuildingControls = false;
    }

    private void slider(String name, int min, int max, int current, Change change) {
        TextView label = new TextView(this);
        label.setText(name);
        label.setTextSize(15);
        controls.addView(label);
        SeekBar bar = new dezz.status.widget.settings.SettingsSeekBar(this, min, 1, "");
        bar.setMax(max - min);
        bar.setProgress(current - min);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean user) {
                if (!user) return;
                int value = min + progress;
                change.changed(value);
                config.normalize();
                store.save(config);
                buildFrames();
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) { }
            @Override public void onStopTrackingTouch(SeekBar seekBar) { }
        });
        controls.addView(bar, new LinearLayout.LayoutParams(-1, dp(48)));
    }

    private void title(String text) {
        TextView value = new TextView(this);
        value.setText(text);
        value.setTextSize(20);
        value.setPadding(0, dp(12), 0, dp(6));
        controls.addView(value);
    }

    private static String previewText(SystemShadeConfig.Kind kind) {
        switch (kind) {
            case CLOCK: return "18:36";
            case DATE: return "вторник, 1 сентября";
            case MEDIA: return "Название трека\nИсполнитель\n◀   ▶   ▶▶";
            case VOLUME: return "🔊  Громкость";
            case BRIGHTNESS: return "☀  Яркость";
            case ACTIONS: default: return "Кнопки и действия";
        }
    }

    private static int parse(String value, int fallback) {
        try { return Color.parseColor(value); }
        catch (IllegalArgumentException ignored) { return fallback; }
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private interface Change { void changed(int value); }
}
