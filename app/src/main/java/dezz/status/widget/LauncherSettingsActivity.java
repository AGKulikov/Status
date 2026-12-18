/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package dezz.status.widget;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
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

import dezz.status.widget.settings.SettingsAppearance;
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
        setTitle(isPassengerLauncherProfile() ? "Лаунчер пассажира" : "Лаунчер водителя");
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

        homeStatus = SettingsEditorLayout.section(addHint(""), SettingsSection.MAIN);
        boolean passenger = isPassengerLauncherProfile();
        String open = passenger ? "Открыть экран пассажира" : "Открыть главный экран";
        addButton(open, view -> startActivity(new Intent(this, LauncherActivity.class)));
        if (!passenger) {
            addButton("Выбрать домашний экран по умолчанию", view -> chooseDefaultHome());
        }
        addSwitch("Полноэкранный режим", preferences.launcherImmersive);

        // The passenger's launcher and side panel have distinct catalogs. Only the driver
        // uses one list for both. A child save must still be cancellable from this screen.
        String apps = passenger ? "Все приложения на экране пассажира" : "Все приложения водителя";
        addButton(apps, view -> startActivity(new Intent(this, passenger
                ? PassengerHomeAllAppsSettingsActivity.class : AllAppsSettingsActivity.class)));
        String player = "Медиаплеер и автозапуск музыки";
        addButton(player, view -> startActivity(new Intent(this, MediaPanelSettingsActivity.class)
                .putExtra(SettingsAppearance.EXTRA_FOCUS, MediaPanelSettingsActivity.PLAYER_CONTROL)));

        SettingsEditorLayout.section(addButton("Добавить элемент", view -> openLayoutEditor(true)),
                SettingsSection.CONTENT);
        addButton("Режим компоновки", view -> openLayoutEditor(false));
        addHint("Чтобы настроить элемент, нажмите на него в режиме компоновки.");
        addSwitch("Показывать сетку в режиме компоновки", preferences.launcherShowGrid);
        addIntControl("Шаг привязки", 1, 100,
                clamp(preferences.launcherSnapPx.get(), 1, 100), " px",
                preferences.launcherSnapPx::set);
        addButton("Сбросить только компоновку", view -> confirmLayoutReset());

        backgroundColorButton = SettingsEditorLayout.section(
                addButton("Цвет фона", view -> showBackgroundDialog()), SettingsSection.APPEARANCE);
        AppleColorPickerDialog.decorateButton(backgroundColorButton, "Цвет фона",
                preferences.launcherBackgroundColor.get());

        SettingsEditorLayout.section(addSwitch("Открывать Навигатор при возврате домой",
                preferences.launcherHomeOpensWindowedNavigator), SettingsSection.BEHAVIOR);
        if (passenger) {
            addHint("Навигатор откроется на экране пассажира.");
            addSwitch("Автоматически открывать лаунчер пассажира при запуске Natro",
                    preferences.passengerLauncherAutoStart);
            addHint("Настройка подействует при следующем запуске Natro.");
        } else {
            addHint("Навигатор откроется в окне поверх главного экрана. Скругление углов задаёт система автомобиля.");
        }
        return scroll;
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
            homeStatus.setText("Изменения на экране пассажира не затронут экран водителя.");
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
                .setTitle("Сбросить компоновку?")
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
