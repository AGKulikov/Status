/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package dezz.status.widget;

import dezz.status.widget.settings.SettingsDialogBuilder;
import dezz.status.widget.settings.SettingsStyle;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import dezz.status.widget.car.CarControlCommand;
import dezz.status.widget.car.CarControlDescriptor;
import dezz.status.widget.car.CarControlState;
import dezz.status.widget.car.CarIntegration;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.phone.transport.v2.CarRemoteControlRegistryV1;

/**
 * Vehicle-first control center for the head unit.
 *
 * <p>The overview is deliberately short. Controls live behind five contextual category tabs and
 * render as a two-column grid; range and finite-level controls expose their actual values instead
 * of pretending everything is a switch.</p>
 */
public final class VehicleControlActivity extends AppCompatActivity {
    private int cardSurface, activeSurface, accent, muted, ink, menuTextSp;

    private final Map<String, CarControlState> states = new LinkedHashMap<>();
    private final Map<String, ControlTile> tiles = new LinkedHashMap<>();
    private final List<CarControlDescriptor> catalog = new ArrayList<>();
    private final CarIntegration.ControlStateListener stateListener = this::acceptState;
    private CarIntegration car;
    private LinearLayout categories;
    private GridLayout controls;
    private TextView status;
    private Button retry;
    private int request;
    private final Runnable timeout = () -> {
        if (catalog.isEmpty() && !isDestroyed()) {
            status.setText("Автомобиль пока не ответил. Проверьте связь и повторите запрос.");
            retry.setEnabled(true);
        }
    };
    private String selectedCategory = "Климат";

    @Override protected void onCreate(@Nullable Bundle savedInstanceState) {
        dezz.status.widget.settings.SettingsAppearance.configure(this);
        super.onCreate(savedInstanceState);
        cardSurface = SettingsStyle.surface(this);
        activeSurface = SettingsStyle.selected(this);
        accent = SettingsStyle.accent(this);
        muted = SettingsStyle.muted(this);
        ink = SettingsStyle.ink(this);
        menuTextSp = SettingsStyle.textSp(this);
        car = CarIntegrations.get(this);
        View screen = buildScreen();
        setContentView(screen);
        dezz.status.widget.settings.SettingsBackNavigation.install(this, screen);
        requestCatalog();
    }

    @Override protected void onDestroy() {
        request++;
        if (status != null) status.removeCallbacks(timeout);
        if (car != null) car.unsubscribeControlStates(stateListener);
        super.onDestroy();
    }

    @NonNull private View buildScreen() {
        LinearLayout root = vertical();
        root.setBackgroundColor(SettingsStyle.background(this));
        root.setPadding(dp(24), dp(16), dp(24), dp(18));

        LinearLayout summary = horizontal();
        summary.setGravity(Gravity.CENTER_VERTICAL);
        status = label("", 16, ink, false);
        summary.addView(status, new LinearLayout.LayoutParams(0, -2, 1));
        retry = new Button(this);
        retry.setText("Проверить снова");
        SettingsStyle.button(retry, false);
        retry.setOnClickListener(v -> requestCatalog());
        summary.addView(retry);
        root.addView(summary);
        root.addView(label("Команды отправляются сразу после выбора или подтверждения.", 14, muted, false));

        HorizontalScrollView categoryScroller = new HorizontalScrollView(this);
        categoryScroller.setHorizontalScrollBarEnabled(false);
        categories = horizontal();
        categories.setPadding(0, dp(14), 0, dp(10));
        categoryScroller.addView(categories);
        root.addView(categoryScroller);

        ScrollView scroll = new ScrollView(this);
        controls = new GridLayout(this);
        controls.setColumnCount(2);
        controls.setAlignmentMode(GridLayout.ALIGN_BOUNDS);
        controls.setUseDefaultMargins(false);
        scroll.addView(controls, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        return root;
    }

    private void requestCatalog() {
        int serial = ++request;
        status.removeCallbacks(timeout);
        retry.setEnabled(false);
        status.setText("Получаем список функций автомобиля…");
        if (!catalog.isEmpty()) car.unsubscribeControlStates(stateListener);
        catalog.clear();
        states.clear();
        rebuildCategories();
        rebuildControls();
        status.postDelayed(timeout, 8000);
        car.requestControlCatalog(values -> runOnUiThread(() -> {
            if (serial != request || isDestroyed() || isFinishing()) return;
            status.removeCallbacks(timeout);
            retry.setEnabled(true);
            Set<String> ids = new LinkedHashSet<>();
            for (CarControlDescriptor value : values) {
                if (value.availability == CarControlDescriptor.Availability.UNSUPPORTED) continue;
                if (ids.add(value.id)) catalog.add(value);
            }
            if (catalog.isEmpty()) {
                status.setText(values.isEmpty() ? "Автомобиль не передал список функций."
                        : "В полученном списке нет поддерживаемых функций.");
                return;
            }
            rebuildCategories();
            rebuildControls();
            updateStatus();
            car.subscribeControlStates(ids, stateListener);
        }));
    }

    private void updateStatus() {
        int ready = 0;
        String reason = "";
        for (CarControlDescriptor descriptor : catalog) {
            CarControlState state = states.get(descriptor.id);
            if (state != null && !state.available) {
                if (reason.isEmpty()) reason = state.valueLabel;
            } else if (state != null || descriptor.availability == CarControlDescriptor.Availability.SUPPORTED) {
                ready++;
            }
        }
        String message = ready == 0 ? "Ожидаем подтверждения функций автомобиля"
                : "Доступно функций " + ready + " из " + catalog.size();
        status.setText(reason.isEmpty() ? message : message + " · " + reason);
    }

    private void acceptState(@NonNull CarControlState state) {
        runOnUiThread(() -> {
            if (isDestroyed() || isFinishing() || catalog.isEmpty()) return;
            states.put(state.controlId, state);
            ControlTile tile = tiles.get(state.controlId);
            if (tile != null) tile.bind(state);
            updateStatus();
        });
    }

    private void rebuildCategories() {
        categories.removeAllViews();
        LinkedHashSet<String> names = new LinkedHashSet<>();
        for (CarControlDescriptor descriptor : catalog) names.add(descriptor.category);
        categories.setVisibility(names.size() > 1 ? View.VISIBLE : View.GONE);
        if (!names.contains(selectedCategory) && !names.isEmpty()) {
            selectedCategory = names.iterator().next();
        }
        for (String name : names) {
            Button button = new Button(this);
            button.setAllCaps(false);
            button.setText(name);
            SettingsStyle.tab(button, name.equals(selectedCategory));
            button.setOnClickListener(view -> {
                selectedCategory = name;
                rebuildCategories();
                rebuildControls();
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            params.rightMargin = dp(8);
            categories.addView(button, params);
        }
    }

    private void rebuildControls() {
        controls.removeAllViews();
        tiles.clear();
        int row = 0;
        int column = 0;
        for (CarControlDescriptor descriptor : catalog) {
            if (!selectedCategory.equals(descriptor.category)) continue;
            boolean wide = descriptor.kind == CarControlDescriptor.Kind.RANGE;
            if (wide && column != 0) {
                row++;
                column = 0;
            }
            ControlTile tile = new ControlTile(descriptor);
            tiles.put(descriptor.id, tile);
            CarControlState state = states.get(descriptor.id);
            if (state != null) tile.bind(state);
            GridLayout.LayoutParams params = new GridLayout.LayoutParams();
            params.width = 0;
            params.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            tile.setMinimumHeight(dp(wide ? 112 : 94));
            params.rowSpec = GridLayout.spec(row);
            params.columnSpec = wide
                    ? GridLayout.spec(0, 2, 1f)
                    : GridLayout.spec(column, 1, 1f);
            params.setMargins(dp(5), dp(5), dp(5), dp(5));
            controls.addView(tile, params);
            if (wide || ++column == 2) {
                row++;
                column = 0;
            }
        }
    }

    private final class ControlTile extends LinearLayout {
        final CarControlDescriptor descriptor;
        final ImageView icon;
        final TextView value;
        boolean active;

        ControlTile(CarControlDescriptor descriptor) {
            super(VehicleControlActivity.this);
            this.descriptor = descriptor;
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(16), dp(10), dp(14), dp(10));
            setBackground(rounded(cardSurface, 20));
            setClickable(true);
            setFocusable(true);
            icon = new ImageView(VehicleControlActivity.this);
            icon.setImageResource(iconFor(descriptor));
            icon.setColorFilter(accent);
            addView(icon, new LayoutParams(dp(34), dp(34)));
            LinearLayout text = vertical();
            text.setPadding(dp(13), 0, 0, 0);
            TextView name = label(descriptor.label, 15, ink, true);
            name.setMaxLines(2);
            value = label(descriptor.availability == CarControlDescriptor.Availability.UNKNOWN
                    ? "Синхронизация…" : "Готово", 12, muted, false);
            value.setMaxLines(3);
            text.addView(name);
            text.addView(value);
            addView(text, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            setEnabled(descriptor.availability != CarControlDescriptor.Availability.UNSUPPORTED);
            setAlpha(isEnabled() ? 1f : .36f);
            setOnClickListener(view -> activate(descriptor));
        }

        void bind(@NonNull CarControlState state) {
            setEnabled(state.available);
            setAlpha(state.available ? 1f : .76f);
            value.setText(!state.available ? (state.valueLabel.isEmpty() ? "Сейчас недоступно" : state.valueLabel)
                    : !state.known && descriptor.kind != CarControlDescriptor.Kind.ACTION
                    ? "Состояние уточняется" : state.valueLabel);
            active = state.available && state.known && state.active;
            setBackground(rounded(active ? activeSurface : cardSurface, 20));
            icon.setColorFilter(active ? accent : muted);
            if (dezz.status.widget.drivemode.ui.DriveModeIcons.isDrive(descriptor.id)) {
                icon.clearColorFilter();
                icon.setImageDrawable(dezz.status.widget.drivemode.ui.DriveModeIcons.drawable(
                        VehicleControlActivity.this, state.known && state.available ? (int) state.value : 255));
            }
        }
    }

    private void activate(@NonNull CarControlDescriptor descriptor) {
        if (descriptor.kind == CarControlDescriptor.Kind.LEVELS
                || descriptor.kind == CarControlDescriptor.Kind.OPTIONS) {
            chooseOption(descriptor);
        } else if (descriptor.kind == CarControlDescriptor.Kind.RANGE) {
            chooseRange(descriptor);
        } else {
            CarRemoteControlRegistryV1.Entry safety =
                    CarRemoteControlRegistryV1.forControlId(descriptor.id);
            Runnable send = () -> send(descriptor,
                    descriptor.kind == CarControlDescriptor.Kind.ACTION
                            ? CarControlCommand.Operation.ACTIVATE
                            : CarControlCommand.Operation.TOGGLE, 1d);
            if (safety != null && safety.requiresConfirmation) {
                new SettingsDialogBuilder(this).plainContent()
                        .setTitle(descriptor.label)
                        .setMessage("Убедитесь, что рядом с механизмом нет людей и препятствий.")
                        .setNegativeButton("Отмена", null)
                        .setPositiveButton("Выполнить", (dialog, which) -> send.run())
                        .show();
            } else {
                send.run();
            }
        }
    }

    private void chooseOption(@NonNull CarControlDescriptor descriptor) {
        if (descriptor.options.isEmpty()) {
            send(descriptor, CarControlCommand.Operation.CYCLE, 0d);
            return;
        }
        if (dezz.status.widget.drivemode.ui.DriveModeIcons.isDrive(descriptor.id)) {
            android.widget.ArrayAdapter<CarControlDescriptor.Option> adapter = new android.widget.ArrayAdapter<CarControlDescriptor.Option>(
                    this, android.R.layout.simple_list_item_1, descriptor.options) {
                @Override public View getView(int position, View recycled, ViewGroup parent) {
                    TextView row = (TextView) super.getView(position, recycled, parent);
                    android.graphics.drawable.Drawable icon = dezz.status.widget.drivemode.ui.DriveModeIcons.drawable(
                            VehicleControlActivity.this, (int) getItem(position).value);
                    if (icon != null) icon.setBounds(0, 0, dp(48), dp(48));
                    row.setCompoundDrawables(icon, null, null, null); row.setCompoundDrawablePadding(dp(16));
                    row.setMinHeight(dp(64)); return row;
                }
            };
            new SettingsDialogBuilder(this).plainContent().setTitle(descriptor.label).setAdapter(adapter,
                    (dialog, which) -> send(descriptor, CarControlCommand.Operation.SET, descriptor.options.get(which).value))
                    .setNegativeButton("Отмена", null).show();
            return;
        }
        String[] labels = new String[descriptor.options.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = descriptor.options.get(i).label;
        new SettingsDialogBuilder(this).plainContent().setTitle(descriptor.label)
                .setItems(labels, (dialog, which) -> send(descriptor,
                        CarControlCommand.Operation.SET, descriptor.options.get(which).value))
                .setNegativeButton("Отмена", null).show();
    }

    private void chooseRange(@NonNull CarControlDescriptor descriptor) {
        CarControlState state = states.get(descriptor.id);
        double initial = state != null && state.known ? state.value : descriptor.minimum;
        int steps = Math.max(1, (int) Math.round(
                (descriptor.maximum - descriptor.minimum) / descriptor.step));
        LinearLayout body = vertical();
        body.setPadding(dp(24), dp(6), dp(24), 0);
        TextView readout = label(formatValue(descriptor, initial), 24, accent, true);
        readout.setGravity(Gravity.CENTER);
        SeekBar seek = new SeekBar(this);
        seek.setMinimumHeight(dp(52));
        seek.setMax(steps);
        seek.setProgress((int) Math.round((initial - descriptor.minimum) / descriptor.step));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                readout.setText(formatValue(descriptor,
                        descriptor.minimum + progress * descriptor.step));
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        body.addView(readout);
        body.addView(seek);
        new SettingsDialogBuilder(this).plainContent().setTitle(descriptor.label).setView(body)
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Применить", (dialog, which) -> send(descriptor,
                        CarControlCommand.Operation.SET,
                        descriptor.minimum + seek.getProgress() * descriptor.step))
                .show();
    }

    private void send(CarControlDescriptor descriptor, CarControlCommand.Operation operation,
                      double value) {
        car.executeControl(new CarControlCommand(descriptor.id, operation, value),
                (success, message) -> runOnUiThread(() -> Toast.makeText(this,
                        success ? "Команда выполнена"
                                : message == null ? "Команда отклонена" : message,
                        Toast.LENGTH_SHORT).show()));
    }

    private int iconFor(CarControlDescriptor descriptor) {
        String id = descriptor.id;
        if (id.contains("seat_heat")) return R.drawable.ic_car_seat_heat;
        if (id.contains("seat_vent")) return R.drawable.ic_car_seat_vent;
        if (id.contains("wheel_heat")) return R.drawable.ic_car_wheel_heat;
        if (id.contains("defrost_front")) return R.drawable.ic_car_defrost_front;
        if (id.contains("defrost_rear")) return R.drawable.ic_car_defrost_rear;
        if (id.contains("window")) return R.drawable.ic_car_window;
        if (id.contains("sunroof")) return R.drawable.ic_car_sunroof;
        if (id.contains("trunk")) return R.drawable.ic_car_trunk_closed;
        if (id.contains("drive_mode")) return R.drawable.ic_mode_generic;
        if (id.contains("wiper")) return R.drawable.ic_car_wiper;
        if (id.contains("fan")) return R.drawable.ic_car_fan;
        if (id.contains("circulation")) return R.drawable.ic_car_air_recirculation;
        if (id.contains("ac")) return R.drawable.ic_car_ac;
        if (descriptor.category.equals("Климат")) return R.drawable.ic_car_climate;
        if (descriptor.category.equals("Автомобиль")) return R.drawable.ic_smart_car;
        return R.drawable.ic_fluent_settings;
    }

    private String formatValue(CarControlDescriptor descriptor, double value) {
        return String.format(Locale.getDefault(), descriptor.step < 1d ? "%.1f%s" : "%.0f%s",
                value, descriptor.unit);
    }

    @NonNull private LinearLayout vertical() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    @NonNull private LinearLayout horizontal() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        return layout;
    }

    @NonNull private TextView label(String text, float size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(Math.max(size, bold ? menuTextSp : menuTextSp - 2));
        view.setTextColor(color);
        view.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        if (bold) view.setTypeface(view.getTypeface(), android.graphics.Typeface.BOLD);
        return view;
    }

    @NonNull private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
