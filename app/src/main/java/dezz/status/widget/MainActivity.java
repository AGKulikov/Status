/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package dezz.status.widget;

import android.Manifest;
import android.content.Intent;
import android.content.res.Configuration;
import android.widget.TextView;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import dezz.status.widget.settings.SettingsEditorLayout;
import dezz.status.widget.settings.SettingsSection;
import dezz.status.widget.settings.SettingsStyle;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CompoundButton;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.slider.Slider;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;

import java.util.List;

import dezz.status.widget.car.CarIntegration;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.databinding.ActivityMainBinding;
import dezz.status.widget.systemui.SystemStatusBarContentPolicy;

public class MainActivity extends dezz.status.widget.settings.SettingsActivity {
    private static final String TAG = "MainActivity";

    public static final int FOREGROUND_PERMISSION_REQUEST_CODE = 1001;
    public static final int OVERLAY_PERMISSION_REQUEST_CODE = 1002;
    public static final int BACKGROUND_LOCATION_PERMISSION_REQUEST_CODE = 1003;
    public static final int BACKGROUND_LOCATION_SETTINGS_REQUEST_CODE = 1004;

    private final ActivityResultLauncher<Intent> builtinStyles = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) recreate();
            });
    private Preferences prefs;
    private boolean stockSystemContentChangeInFlight;

    ActivityMainBinding binding;

    private final CompoundButton.OnCheckedChangeListener enableWidgetSwitchListener =
            (buttonView, isChecked) -> {
                if (isChecked) {
                    if (Permissions.allPermissionsGranted(this)) {
                        startWidgetService();
                    } else {
                        requestPermissions();
                    }
                } else {
                    stopWidgetService();
                }
            };

    private void uncheckEnableSwitchSilently() {
        binding.sectionGeneral.enableWidgetSwitch.setOnCheckedChangeListener(null);
        binding.sectionGeneral.enableWidgetSwitch.setChecked(false);
        binding.sectionGeneral.enableWidgetSwitch.setOnCheckedChangeListener(enableWidgetSwitchListener);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        EdgeToEdge.enable(this);
        super.onCreate(savedInstanceState);

        prefs = new Preferences(this);

        binding = ActivityMainBinding.inflate(this.getLayoutInflater());
        setContentView(binding.getRoot());
        View root = binding.getRoot();
        root.getViewTreeObserver().addOnDrawListener(
                new android.view.ViewTreeObserver.OnDrawListener() {
                    private boolean recorded;

                    @Override public void onDraw() {
                        if (recorded) return;
                        recorded = true;
                        root.post(() -> {
                            if (root.getViewTreeObserver().isAlive()) {
                                root.getViewTreeObserver().removeOnDrawListener(this);
                            }
                            StatusWidgetApplication.notifyFirstUsefulSurface(MainActivity.this);
                        });
                    }
                });

        dezz.status.widget.settings.SettingsBackNavigation.install(this, root);

        SettingsEditorLayout.section(binding.sectionGeneral.getRoot(), SettingsSection.MAIN, "Строка");
        SettingsEditorLayout.section(binding.sectionLayout.getRoot(), SettingsSection.CONTENT, "Индикаторы");
        SettingsEditorLayout.section(binding.sectionAppearance.getRoot(), SettingsSection.APPEARANCE);
        SettingsEditorLayout.section(binding.sectionPosition.getRoot(), SettingsSection.POSITION);
        binding.getRoot().setBackgroundColor(SettingsStyle.background(this));
        for (com.google.android.material.card.MaterialCardView card : new com.google.android.material.card.MaterialCardView[]{
                binding.sectionGeneral.getRoot(), binding.sectionLayout.getRoot(),
                binding.sectionAppearance.getRoot(), binding.sectionPosition.getRoot()}) {
            card.setCardBackgroundColor(SettingsStyle.surface(this));
            card.setStrokeColor(SettingsStyle.border(this));
        }
        binding.sectionGeneral.builtinStyles.setOnClickListener(v -> builtinStyles.launch(
                new Intent(this, PresetsActivity.class).putExtra(PresetsActivity.EXTRA_BUILTIN_STYLES, true)));
        SettingsStyle.keep(binding.sectionGeneral.statusExample);

        initializeViews();

        AppRuntimeBootstrap.run(this, prefs);
    }

    private BrickListAdapter brickAdapter;

    private void initializeViews() {
        binding.sectionGeneral.enableWidgetSwitch.setChecked(prefs.widgetEnabled.get());
        binding.sectionGeneral.enableWidgetSwitch.setOnCheckedChangeListener(enableWidgetSwitchListener);
        setupStockSystemContentSwitch();

        bindDropdown(
                binding.sectionAppearance.iconDesignDropdown,
                R.array.icon_designs,
                prefs.iconDesign);

        bindDropdown(
                binding.sectionAppearance.iconStyleDropdown,
                R.array.icon_styles,
                prefs.iconStyle);

        bindDropdown(
                binding.sectionAppearance.widgetThemeDropdown,
                R.array.widget_themes,
                prefs.widgetTheme);

        bindDropdown(
                binding.sectionGeneral.widgetModeDropdown,
                R.array.widget_modes,
                prefs.widgetMode,
                () -> {
                    refreshFloatingControlsEnabled();
                    if (brickAdapter != null) {
                        brickAdapter.notifyDataSetChanged();
                    }
                });

        ViewBinder binder = new ViewBinder(this);

        binder.bindCheckbox(binding.sectionPosition.widgetAlignRightSwitch, prefs.widgetAlignRight);

        binder.bindColorComponentSlider(binding.sectionAppearance.backgroundAlphaSlider, prefs.backgroundAlpha);
        binder.bindPercentSlider(binding.sectionAppearance.backgroundCornerRadiusSlider, prefs.backgroundCornerRadius);
        // Fully transparent background → corner radius has nothing to round; let the existing
        // floating-mode gate know it should now also consider the alpha state.
        binding.sectionAppearance.backgroundAlphaSlider.addOnChangeListener(
                (s, v, fromUser) -> refreshFloatingControlsEnabled());

        binding.sectionGeneral.hideInAppsButton.setOnClickListener(v -> openAppSelection());

        setupPositionSliders(binder);
        setupBrickList();
    }

    private void setupStockSystemContentSwitch() {
        binding.sectionGeneral.hideStockSystemContentSwitch.setChecked(
                prefs.systemUiHideStockContentGlobally.get());
        binding.sectionGeneral.hideStockSystemContentSwitch.setOnCheckedChangeListener(
                (button, enabled) -> {
                    if (stockSystemContentChangeInFlight
                            || enabled == prefs.systemUiHideStockContentGlobally.get()) {
                        return;
                    }
                    stockSystemContentChangeInFlight = true;
                    button.setEnabled(false);
                    SystemStatusBarContentPolicy.apply(this, enabled, (success, detail) -> {
                        if (isFinishing() || isDestroyed() || binding == null) {
                            stockSystemContentChangeInFlight = false;
                            return;
                        }
                        binding.sectionGeneral.hideStockSystemContentSwitch.setChecked(
                                prefs.systemUiHideStockContentGlobally.get());
                        binding.sectionGeneral.hideStockSystemContentSwitch.setEnabled(true);
                        stockSystemContentChangeInFlight = false;
                        if (success) {
                            Toast.makeText(this,
                                    enabled ? R.string.stock_system_content_hidden
                                            : R.string.stock_system_content_restored,
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        String reason = detail == null || detail.trim().isEmpty()
                                ? getString(R.string.system_settings_not_available)
                                : detail.trim();
                        Toast.makeText(this,
                                getString(R.string.stock_system_content_apply_failed, reason),
                                Toast.LENGTH_LONG).show();
                    });
                });
    }

    private void setupPositionSliders(ViewBinder binder) {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        // Static slider bounds derived from screen size. We previously recomputed
        // -(widgetWidth/2)..screenWidth on every overlay state callback, which made the
        // X slider jitter every time the widget's own width animated (minute roll over,
        // new track, icon swap, brick visibility flip). The widget can never be wider
        // than the screen, so allowing -screenWidth/2 on the left and +screenWidth on
        // the right covers every reachable position for any widget width — without the
        // bounds depending on a moving target.
        int xMin = -dm.widthPixels / 2;
        int xMax = Math.max(1, dm.widthPixels);
        int yMin = -dm.heightPixels / 2;
        int yMax = Math.max(1, dm.heightPixels);
        binding.sectionPosition.widgetPositionXSlider.setValueFrom(xMin);
        binding.sectionPosition.widgetPositionXSlider.setValueTo(xMax);
        binding.sectionPosition.widgetPositionYSlider.setValueFrom(yMin);
        binding.sectionPosition.widgetPositionYSlider.setValueTo(yMax);
        binder.bindSizeSlider(binding.sectionPosition.widgetPositionXSlider, prefs.overlayX);
        binder.bindSizeSlider(binding.sectionPosition.widgetPositionYSlider, prefs.overlayY);
        binder.bindSizeSlider(binding.sectionPosition.widgetPaddingLeftSlider, prefs.paddingLeft);
        binder.bindSizeSlider(binding.sectionPosition.widgetPaddingRightSlider, prefs.paddingRight);
        binder.bindSizeSlider(binding.sectionPosition.widgetPaddingTopSlider, prefs.paddingTop);
        binder.bindSizeSlider(binding.sectionPosition.widgetPaddingBottomSlider, prefs.paddingBottom);
        refreshFloatingControlsEnabled();
    }

    /** Position sliders, right-edge anchor switch and corner radius only matter in floating mode. */
    private void refreshFloatingControlsEnabled() {
        boolean floating = prefs.widgetMode.get() != 1;
        boolean backgroundVisible = prefs.backgroundAlpha.get() > 0;
        binding.sectionPosition.widgetAlignRightSwitch.setEnabled(floating);
        binding.sectionPosition.widgetPositionXSlider.setEnabled(floating);
        binding.sectionPosition.widgetPositionYSlider.setEnabled(floating);
        // Corner radius is meaningless both in status-bar mode (no rounded corners drawn) and
        // when the background is fully transparent (nothing to round).
        ViewBinder.setSliderEnabledWithLabel(
                binding.sectionAppearance.backgroundCornerRadiusSlider,
                floating && backgroundVisible);
    }

    private void setupBrickList() {
        brickAdapter = new BrickListAdapter(this, prefs, this::refreshAddBrickChips);
        binding.sectionLayout.brickList.setLayoutManager(new LinearLayoutManager(this));
        binding.sectionLayout.brickList.setAdapter(brickAdapter);

        ItemTouchHelper itemTouchHelper = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView,
                                  @NonNull RecyclerView.ViewHolder source,
                                  @NonNull RecyclerView.ViewHolder target) {
                brickAdapter.moveBrick(source.getBindingAdapterPosition(),
                        target.getBindingAdapterPosition());
                return true;
            }

            @Override
            public boolean isLongPressDragEnabled() {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
                // No swipe-to-dismiss; user removes via the in-card button.
            }
        });
        itemTouchHelper.attachToRecyclerView(binding.sectionLayout.brickList);
        brickAdapter.attachItemTouchHelper(itemTouchHelper);

        refreshAddBrickChips();
    }

    private void refreshAddBrickChips() {
        ChipGroup chipGroup = binding.sectionLayout.addBrickChips;
        chipGroup.removeAllViews();
        List<BrickType> current = brickAdapter.getBricks();
        CarIntegration car = CarIntegrations.get(this);
        boolean anyMissing = false;
        for (BrickType type : BrickType.values()) {
            if (current.contains(type)) continue;
            // Don't offer car-specific bricks this vehicle can't feed — an added brick would
            // just sit as a frozen placeholder.
            if (type.isCarSpecific() && !car.isBrickSupported(type)) continue;
            anyMissing = true;
            Chip chip = new Chip(this);
            chip.setText(brickTitle(type));
            chip.setCheckable(false);
            chip.setChipIcon(ContextCompat.getDrawable(this, R.drawable.ic_add));
            chip.setOnClickListener(v -> brickAdapter.addBrick(type));
            chipGroup.addView(chip);
        }
        updateStatusExample();
        binding.sectionLayout.addBrickLabel.setVisibility(anyMissing ? View.VISIBLE : View.GONE);
        chipGroup.setVisibility(anyMissing ? View.VISIBLE : View.GONE);
    }

    private void updateStatusExample() {
        if (brickAdapter == null) return;
        TextView example = binding.sectionGeneral.statusExample;
        List<String> values = new java.util.ArrayList<>();
        for (BrickType type : brickAdapter.getBricks()) {
            switch (type) {
                case TIME: values.add("12:45"); break;
                case DATE: values.add("18 дек"); break;
                case OUTDOOR_TEMP: values.add("−3 °C"); break;
                case INDOOR_TEMP: values.add("22 °C"); break;
                case PHONE_BATTERY: values.add("82%"); break;
                case PHONE_NETWORK_TYPE: values.add("LTE"); break;
                default: values.add(brickTitle(type));
            }
        }
        example.setText(values.isEmpty() ? "Добавьте индикаторы" : android.text.TextUtils.join("   ·   ", values));
        boolean systemDark = (getApplicationContext().getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        int theme = prefs.widgetTheme.get();
        boolean dark = theme == 2 || (theme == 0 && systemDark) || (theme == 3 && !systemDark);
        example.setTextSize(Math.max(22, SettingsStyle.textSp(this)));
        example.setTextColor(dark ? 0xfff1f5fb : 0xff182231);
        example.setBackground(SettingsStyle.rounded(this, dark ? 0xff182231 : 0xffeef3f9,
                prefs.widgetMode.get() == 1 ? 0 : 14));
    }

    private String brickTitle(BrickType type) {
        switch (type) {
            case TIME:
                return getString(R.string.brick_title_time);
            case DATE:
                return getString(R.string.brick_title_date);
            case MEDIA:
                return getString(R.string.brick_title_media);
            case WIFI:
                return getString(R.string.brick_title_wifi);
            case GPS:
                return getString(R.string.brick_title_gps);
            case BLUETOOTH:
                return getString(R.string.brick_title_bluetooth);
            case INDOOR_TEMP:
                return getString(R.string.brick_title_indoor_temp);
            case OUTDOOR_TEMP:
                return getString(R.string.brick_title_outdoor_temp);
            case HOME_ASSISTANT:
                return getString(R.string.brick_title_home_assistant);
            case PHONE_STATUS:
                return getString(R.string.brick_title_phone_status);
            case PHONE_CELLULAR:
                return getString(R.string.brick_title_phone_cellular);
            case PHONE_BATTERY:
                return getString(R.string.brick_title_phone_battery);
            case PHONE_NETWORK_TYPE:
                return getString(R.string.brick_title_phone_network_type);
            default:
                return "";
        }
    }

    private void bindDropdown(MaterialAutoCompleteTextView dropdown, int arrayRes, Preferences.Int preference) {
        bindDropdown(dropdown, arrayRes, preference, null);
    }

    private void bindDropdown(MaterialAutoCompleteTextView dropdown, int arrayRes,
                              Preferences.Int preference, @Nullable Runnable onChange) {
        String[] items = getResources().getStringArray(arrayRes);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, com.google.android.material.R.layout.m3_auto_complete_simple_item, items);
        dropdown.setAdapter(adapter);
        int current = Math.max(0, Math.min(preference.get(), items.length - 1));
        dropdown.setText(items[current], false);
        dropdown.setOnItemClickListener((parent, view, position, id) -> {
            preference.set(position);
            updateStatusExample();
            if (WidgetService.isRunning()) {
                WidgetService.getInstance().applyPreferences();
            }
            if (onChange != null) {
                onChange.run();
            }
        });
    }

    private final android.os.Handler overlayRegisterHandler = new android.os.Handler(android.os.Looper.getMainLooper());

    @Override
    protected void onResume() {
        super.onResume();
        registerOverlayListener();
    }

    @Override
    protected void onPause() {
        super.onPause();
        overlayRegisterHandler.removeCallbacksAndMessages(null);
        if (WidgetService.isRunning()) {
            WidgetService.getInstance().setOverlayStateListener(null);
        }
    }

    private void registerOverlayListener() {
        if (binding == null) return;
        if (!WidgetService.isRunning()) {
            // Service starts asynchronously after onCreate's startForegroundService; poll
            // until it's up so the position sliders + status-bar padding pick up its state.
            overlayRegisterHandler.postDelayed(this::registerOverlayListener, 200);
            return;
        }
        WidgetService.getInstance().applyPreferences();
        WidgetService.getInstance().setOverlayStateListener((x, y, w, h) ->
                runOnUiThread(() -> updatePositionSliders(x, y, w, h)));
    }

    private void updatePositionSliders(int x, int y, int w, int h) {
        if (binding == null) return;
        Slider sx = binding.sectionPosition.widgetPositionXSlider;
        Slider sy = binding.sectionPosition.widgetPositionYSlider;
        // Range was set once in setupPositionSliders; only the current value moves with
        // the widget. Clamp into the slider's bounds defensively in case the overlay
        // position somehow drifted outside (e.g. saved value from a wider previous screen).
        sx.setValue(clampToSliderRange(sx, x));
        sy.setValue(clampToSliderRange(sy, y));
        dezz.status.widget.settings.SettingsBackNavigation.refreshInsets(this);
    }

    private static float clampToSliderRange(Slider slider, int value) {
        return Math.max(slider.getValueFrom(), Math.min(slider.getValueTo(), value));
    }

    private void openAppSelection() {
        if (!Permissions.isUsageAccessGranted(this)) {
            Toast.makeText(this, R.string.usage_access_required, Toast.LENGTH_LONG).show();
            openUsageAccessSettings();
            return;
        }
        try {
            startActivity(new Intent(this, AppSelectionActivity.class));
        } catch (Throwable t) {
            Log.e(TAG, "Failed to launch AppSelectionActivity", t);
            String message = t.getClass().getSimpleName()
                    + (t.getMessage() != null ? ": " + t.getMessage() : "");
            Toast.makeText(this,
                    getString(R.string.app_selection_load_failed_message, message),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void openUsageAccessSettings() {
        if (!SettingsLauncher.openUsageAccessSettings(this)) {
            Toast.makeText(this, R.string.system_settings_not_available, Toast.LENGTH_LONG).show();
        }
    }

    private void startWidgetService() {
        prefs.widgetEnabled.set(true);
        WidgetService running = WidgetService.getInstance();
        if (running != null) running.applyPreferences();
        else startForegroundService(new Intent(this, WidgetService.class));
    }

    private void stopWidgetService() {
        prefs.widgetEnabled.set(false);
        WidgetService running = WidgetService.getInstance();
        if (running != null) running.applyPreferences();
        else if (prefs.driverPanelEnabled.get()) {
            AppRuntimeBootstrap.reconcileServices(this, prefs);
        } else {
            stopService(new Intent(this, WidgetService.class));
        }
    }

    private void requestPermissions() {
        List<String> foregroundMissing = Permissions.checkForMissingForegroundPermissions(this);

        if (!foregroundMissing.isEmpty()) {
            ActivityCompat.requestPermissions(this,
                    foregroundMissing.toArray(new String[0]),
                    FOREGROUND_PERMISSION_REQUEST_CODE);
        } else if (!Permissions.isBackgroundLocationGranted(this)) {
            requestBackgroundLocationPermission();
        } else if (!Permissions.checkOverlayPermission(this)) {
            requestOverlayPermission();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == FOREGROUND_PERMISSION_REQUEST_CODE) {
            if (!Permissions.checkForMissingForegroundPermissions(this).isEmpty()) {
                uncheckEnableSwitchSilently();
                Toast.makeText(this, R.string.missing_permissions_toast, Toast.LENGTH_LONG).show();
            } else if (!Permissions.isBackgroundLocationGranted(this)) {
                requestBackgroundLocationPermission();
            } else if (!Permissions.checkOverlayPermission(this)) {
                requestOverlayPermission();
            } else {
                Toast.makeText(this, R.string.all_permissions_granted_toast, Toast.LENGTH_SHORT).show();
                startWidgetService();
            }
        } else if (requestCode == BACKGROUND_LOCATION_PERMISSION_REQUEST_CODE) {
            if (!Permissions.isBackgroundLocationGranted(this)) {
                uncheckEnableSwitchSilently();
                Toast.makeText(this, R.string.background_location_required, Toast.LENGTH_LONG).show();
            } else if (!Permissions.checkOverlayPermission(this)) {
                requestOverlayPermission();
            } else {
                Toast.makeText(this, R.string.all_permissions_granted_toast, Toast.LENGTH_SHORT).show();
                startWidgetService();
            }
        }
    }

    private void requestBackgroundLocationPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Toast.makeText(this, R.string.background_location_settings_hint, Toast.LENGTH_LONG).show();
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName()));
            try {
                startActivityForResult(intent, BACKGROUND_LOCATION_SETTINGS_REQUEST_CODE);
            } catch (Throwable t) {
                Log.w(TAG, "Failed to open application details settings", t);
                uncheckEnableSwitchSilently();
                Toast.makeText(this, R.string.system_settings_not_available, Toast.LENGTH_LONG).show();
            }
            return;
        }

        ActivityCompat.requestPermissions(this,
                new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION},
                BACKGROUND_LOCATION_PERMISSION_REQUEST_CODE);
    }

    public void requestOverlayPermission() {
        Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName()));
        try {
            startActivityForResult(intent, OVERLAY_PERMISSION_REQUEST_CODE);
        } catch (Throwable t) {
            Log.w(TAG, "Failed to open overlay permission settings", t);
            uncheckEnableSwitchSilently();
            Toast.makeText(this, R.string.system_settings_not_available, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == OVERLAY_PERMISSION_REQUEST_CODE) {
            if (Permissions.checkOverlayPermission(this)) {
                startWidgetService();
            } else {
                uncheckEnableSwitchSilently();
                Toast.makeText(this, R.string.overlay_permission_required,
                        Toast.LENGTH_LONG).show();
            }
        } else if (requestCode == BACKGROUND_LOCATION_SETTINGS_REQUEST_CODE) {
            if (!Permissions.isBackgroundLocationGranted(this)) {
                uncheckEnableSwitchSilently();
                Toast.makeText(this, R.string.background_location_required, Toast.LENGTH_LONG).show();
            } else if (!Permissions.checkOverlayPermission(this)) {
                requestOverlayPermission();
            } else {
                Toast.makeText(this, R.string.all_permissions_granted_toast, Toast.LENGTH_SHORT).show();
                startWidgetService();
            }
        }
    }
}
