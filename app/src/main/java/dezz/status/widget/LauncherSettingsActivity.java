/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package dezz.status.widget;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;

import dezz.status.widget.settings.SettingsEditorLayout;
import dezz.status.widget.settings.SettingsSection;
import dezz.status.widget.settings.SettingsStyle;
import dezz.status.widget.settings.AppleColorPickerDialog;

/** Profile-specific HOME settings. Shared editors inherit this screen's draft and profile. */
public class LauncherSettingsActivity extends SettingsLauncherProfileActivity {
    private interface IntSetter {
        void set(int value);
    }

    private Preferences preferences;
    private LinearLayout content;
    private TextView homeStatus;
    private MaterialButton backgroundColorButton;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        preferences = createLauncherPreferences(true);
        setTitle(isPassengerLauncherProfile() ? "Рабочий стол пассажира" : "Рабочий стол водителя");
        View screen = buildContent();
        setContentView(screen);
        dezz.status.widget.settings.SettingsBackNavigation.install(this, screen);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateHomeStatus();
    }

    @NonNull
    private ScrollView buildContent() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(28), dp(22), dp(28), dp(40));
        content.setBackgroundColor(SettingsStyle.background(this));
        scroll.addView(content, new ScrollView.LayoutParams(match(), wrap()));

        boolean passenger = isPassengerLauncherProfile();
        MaterialButton editor = SettingsEditorLayout.section(
                addButton(passenger ? "Настроить рабочий стол пассажира" : "Настроить рабочий стол",
                        view -> openLayoutEditor(false)), SettingsSection.MAIN);
        SettingsStyle.button(editor, true);
        homeStatus = addHint("");
        addLink(passenger ? "Приложения рабочего стола пассажира" : "Все приложения водителя",
                view -> startActivity(new Intent(this, passenger
                        ? PassengerHomeAllAppsSettingsActivity.class : AllAppsSettingsActivity.class)));
        addLink("Плеер и автозапуск музыки · оба экрана", view ->
                startActivity(new Intent(this, MediaPanelSettingsActivity.class)
                        .putExtra(MediaPanelSettingsActivity.EXTRA_PLAYER, true)));
        addButton(passenger ? "Открыть экран пассажира" : "Открыть рабочий стол",
                view -> startActivity(new Intent(this, LauncherActivity.class)));

        SettingsEditorLayout.section(addButton("Добавить элемент", view -> openLayoutEditor(true)),
                SettingsSection.CONTENT, "Раскладка");
        addHint("Чтобы настроить элемент, нажмите на него при редактировании раскладки.");
        addSwitch("Показывать сетку при редактировании", preferences.launcherShowGrid);
        addIntControl("Шаг привязки", 1, 100,
                clamp(preferences.launcherSnapPx.get(), 1, 100), " px",
                preferences.launcherSnapPx::set);
        addButton("Сбросить только раскладку", view -> confirmLayoutReset());

        backgroundColorButton = SettingsEditorLayout.section(
                addButton("Цвет фона", view -> showBackgroundDialog()), SettingsSection.APPEARANCE);
        AppleColorPickerDialog.decorateButton(backgroundColorButton, "Цвет фона",
                preferences.launcherBackgroundColor.get());

        addSwitch("Полноэкранный режим", preferences.launcherImmersive);
        SettingsEditorLayout.section(addSwitch("Открывать Навигатор при возврате домой",
                preferences.launcherHomeOpensWindowedNavigator), SettingsSection.BEHAVIOR);
        if (passenger) {
            addHint("Навигатор откроется на экране пассажира.");
            addSwitch("Открывать рабочий стол пассажира при запуске Natro",
                    preferences.passengerLauncherAutoStart);
            addHint("Настройка подействует при следующем запуске Natro.");
        } else {
            addHint("Навигатор откроется в окне поверх рабочего стола. Скругление углов задаёт система автомобиля, если используется штатное окно ECARX.");
            SettingsEditorLayout.section(addSwitch("Скрывать строку состояния только на главном экране",
                    preferences.launcherHideTopBarsOnHome), SettingsSection.BEHAVIOR);
            SettingsEditorLayout.section(addHint("Скрывает системную строку и виджеты Natro на рабочем столе, в том числе с Навигатором в окне. В приложениях действуют обычные настройки."),
                    SettingsSection.BEHAVIOR);
            addLink("Выбрать домашний экран по умолчанию", view -> chooseDefaultHome());
        }
        return scroll;
    }

    private void addLink(String label, View.OnClickListener listener) {
        MaterialButton link = addButton(label, listener);
        link.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        link.setIconGravity(MaterialButton.ICON_GRAVITY_END);
        link.setIconResource(R.drawable.ic_fluent_arrow_right);
    }

    private void openLayoutEditor(boolean showCatalog) {
        Intent intent = new Intent(this, LauncherActivity.class)
                .putExtra(LauncherActivity.EXTRA_EDIT_MODE, true);
        if (showCatalog) {
            intent.putExtra(LauncherActivity.EXTRA_SHOW_WIDGET_CATALOG, true);
        }
        startActivity(intent);
    }

    private void chooseDefaultHome() {
        try {
            startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));
        } catch (RuntimeException ignored) {
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME));
        }
    }

    private void updateHomeStatus() {
        if (homeStatus == null) return;
        if (isPassengerLauncherProfile()) {
            homeStatus.setText("Раскладка и список приложений рабочего стола пассажира хранятся отдельно.");
            return;
        }
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        String selected = "";
        try {
            if (getPackageManager().resolveActivity(
                    home, PackageManager.MATCH_DEFAULT_ONLY) != null) {
                selected = getPackageManager().resolveActivity(
                        home, PackageManager.MATCH_DEFAULT_ONLY).activityInfo.packageName;
            }
        } catch (RuntimeException ignored) {
        }
        homeStatus.setText(getPackageName().equals(selected)
                ? "Домашний экран по умолчанию — Natro."
                : "По умолчанию открывается другой домашний экран.");
    }

    private void showBackgroundDialog() {
        String original = preferences.launcherBackgroundColor.get();
        AppleColorPickerDialog.show(this, "Цвет фона", original,
                AppleColorPickerDialog.Options.standard(),
                new AppleColorPickerDialog.Listener() {
                    @Override
                    public void onPreview(@Nullable String value) {
                        AppleColorPickerDialog.decorateButton(backgroundColorButton,
                                "Цвет фона", value);
                    }

                    @Override
                    public void onSelected(@Nullable String value) {
                        if (value != null) preferences.launcherBackgroundColor.set(value);
                        AppleColorPickerDialog.decorateButton(backgroundColorButton,
                                "Цвет фона", preferences.launcherBackgroundColor.get());
                    }
                });
    }

    private void confirmLayoutReset() {
        new dezz.status.widget.settings.SettingsDialogBuilder(this)
                .setTitle("Сбросить раскладку?")
                .setMessage("Координаты, размеры, группы и подложки вернутся к исходным. "
                        + "Состав, действия, шрифты, цвета и параметры медиаплеера сохранятся.")
                .setPositiveButton("Сбросить", (dialog, which) -> {
                    preferences.launcherLayoutJson.set("");
                    preferences.launcherGlobalElementsJson.set("");
                    preferences.launcherHorizontalGroupsJson.set("");
                    preferences.launcherBackdropsJson.set("");
                    Toast.makeText(this, "Компоновка сброшена",
                            Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private MaterialSwitch addSwitch(@NonNull String label,
                                     @NonNull Preferences.Bool preference) {
        MaterialSwitch control = new MaterialSwitch(this);
        control.setText(label);
        control.setTextSize(SettingsStyle.textSp(this));
        control.setTextColor(SettingsStyle.ink(this));
        control.setMinHeight(dp(56));
        control.setChecked(preference.get());
        control.setOnCheckedChangeListener((button, value) -> preference.set(value));
        content.addView(control, new LinearLayout.LayoutParams(match(), wrap()));
        return control;
    }

    private void addIntControl(@NonNull String label, int minimum, int maximum,
                               int current, @NonNull String suffix,
                               @NonNull IntSetter setter) {
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        TextView value = text(label, SettingsStyle.textSp(this), SettingsStyle.ink(this));
        block.addView(value);
        SeekBar seek = new dezz.status.widget.settings.SettingsSeekBar(this, minimum, 1, suffix);
        seek.setMax(maximum - minimum);
        seek.setProgress(current - minimum);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                int selected = minimum + progress;
                if (fromUser) setter.set(selected);
            }

            @Override public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });
        block.addView(seek, new LinearLayout.LayoutParams(match(), dp(42)));
        content.addView(block, rowParams());
    }

    @NonNull
    private MaterialButton addButton(@NonNull String label,
                                     @NonNull View.OnClickListener listener) {
        MaterialButton button = new MaterialButton(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setMinHeight(dp(54));
        button.setOnClickListener(listener);
        content.addView(button, rowParams());
        return button;
    }

    @NonNull
    private TextView addHint(@NonNull String value) {
        TextView hint = text(value, SettingsStyle.textSp(this), SettingsStyle.muted(this));
        LinearLayout.LayoutParams params = rowParams();
        params.bottomMargin = dp(6);
        content.addView(hint, params);
        return hint;
    }

    @NonNull
    private TextView text(@NonNull String value, int size, int color) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color);
        return text;
    }

    @NonNull
    private LinearLayout.LayoutParams rowParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(match(), wrap());
        params.topMargin = dp(7);
        return params;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static int clamp(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private static int match() {
        return ViewGroup.LayoutParams.MATCH_PARENT;
    }

    private static int wrap() {
        return ViewGroup.LayoutParams.WRAP_CONTENT;
    }
}
