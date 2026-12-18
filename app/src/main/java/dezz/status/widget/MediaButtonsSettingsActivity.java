/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import dezz.status.widget.launcher.InstalledAppCatalog;
import dezz.status.widget.launcher.LauncherShortcutStore;
import dezz.status.widget.launcher.ShortcutActionPicker;
import dezz.status.widget.media.*;
import dezz.status.widget.settings.SettingsBackNavigation;
import dezz.status.widget.settings.SettingsStyle;

/** Physical button groups share the same gesture/action editor and Apply lifecycle. */
public final class MediaButtonsSettingsActivity extends dezz.status.widget.settings.SettingsActivity {
    private VehicleButtonController buttons;
    private MediaButtonController media;
    private ButtonSettingsDraft draft;
    private LinearLayout body;
    private final java.util.EnumMap<VehicleButton, Button> tabs =
            new java.util.EnumMap<>(VehicleButton.class);
    private VehicleButton selected = VehicleButton.MEDIA;
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        buttons = VehicleButtonController.get(this); media = MediaButtonController.get(this);
        draft=new ButtonSettingsDraft(this);
        if (saved != null) try { selected = VehicleButton.valueOf(saved.getString("tab", "MEDIA")); }
        catch (IllegalArgumentException ignored) {}
        LinearLayout content = column(); content.setPadding(24, 18, 24, 24); content.setBackgroundColor(0xFF0B0D12);
        LinearLayout choices = new LinearLayout(this);
        for (VehicleButton item : VehicleButton.values()) {
            Button choice = button(item.title, () -> {
                selected = item;
                showTab();
            });
            tabs.put(item, choice);
            SettingsStyle.tab(choice, selected == item);
            choices.addView(choice);
        }
        content.addView(horizontal(choices));
        body = column();
        content.addView(body);
        ScrollView scroll = new ScrollView(this); scroll.addView(content); setContentView(scroll);
        SettingsBackNavigation.install(this, scroll);
        body.addView(text("Загрузка настроек…", 16));
        buttons.whenReady(() -> media.whenReady(() -> { if (!isDestroyed()) showTab(); }));
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state); state.putString("tab", selected.name());
    }
    private void showTab() {
        tabs.forEach((item, choice) -> SettingsStyle.tab(choice, selected == item));
        if (!buttons.ready() || !media.isReady()) return;
        body.removeAllViews();
        VehicleButton tab = selected;
        if (tab == VehicleButton.DM) {
            LinearLayout row = new LinearLayout(this);
            Switch volume = toggle("Регулировка громкости", draft.knobVolume());
            row.addView(volume, new LinearLayout.LayoutParams(0, -2, 1));
            NumberPicker steps = new NumberPicker(this); steps.setMinValue(1); steps.setMaxValue(20);
            steps.setValue(draft.volumeSteps()); row.addView(steps);
            steps.setOnValueChangedListener((picker, old, value) -> draft.setVolume(volume.isChecked(), value));
            volume.setOnCheckedChangeListener((view, enabled) -> draft.setVolume(enabled, steps.getValue()));
            body.addView(row);
        }
        Switch enabled = toggle(tab == VehicleButton.DM ? "Пользовательские действия" : "Включить",
                draft.enabled(tab));
        enabled.setOnCheckedChangeListener((view, value) -> {
            draft.setEnabled(tab,value);
        }); body.addView(enabled);
        Switch disable = toggle("Отключить действие по умолчанию",
                dezz.status.widget.settings.SettingsEditSession.pendingBoolean(this,"button-default."+tab.name(),
                        tab == VehicleButton.MEDIA ? media.isDisableDefault() : buttons.disabledDefault(tab)));
        TextView status = text(tab == VehicleButton.MEDIA ? media.status() : buttons.defaultStatus(tab), 15);
        disable.setOnCheckedChangeListener((view, value) -> {
            status.setText("Штатное действие изменится после сохранения настроек");
            android.content.Context app=getApplicationContext();
            dezz.status.widget.settings.SettingsEditSession.afterApply(this,"button-default."+tab.name(),value,()->{
                VehicleButtonController.Result callback=(success,detail)->dezz.status.widget.diagnostics.DiagnosticJournal.infoAsync(
                        "button-settings","default_route group="+tab.name()+", confirmed="+success);
                if(tab==VehicleButton.MEDIA)MediaButtonController.get(app).setDisableDefault(value,callback::finished);
                else VehicleButtonController.get(app).setDisableDefault(tab,value,callback);
            });
        }); body.addView(disable); body.addView(status);
        body.addView(text("Отключите обработку этой кнопки в MConfig, чтобы действия не повторялись.", 15));
        if (tab == VehicleButton.MEDIA) {
            body.addView(text("Для своих назначений включите MEDIA и отключите действие по умолчанию.", 15));
            addGestures("Предыдущий трек", "mediaPrevious", true);
            addGestures("Пуск / пауза", "mediaPlayPause", true);
            addGestures("Следующий трек", "mediaNext", true);
        } else if (tab == VehicleButton.DM) {
            addGestures("Поворот влево", "knobLeft", false);
            addGestures("Поворот вправо", "knobRight", false);
        } else {
            addGestures("Назначения", tab.key, tab.longPress);
        }
        body.addView(button("Интервалы и примеры", () -> showIntervals(tab)));
        body.addView(button("Параметры действий…", this::actionOptions));
    }

    private void addGestures(String title, String group, boolean hold) {
        body.addView(text(title, 18));
        String[] names = {"Одно нажатие", "Два нажатия", "Три нажатия", "Удержание"};
        if (selected == VehicleButton.DM) names = new String[]{"Один шаг", "Два шага", "Три шага"};
        LinearLayout row = new LinearLayout(this);
        for (int index = 0; index < (hold ? 4 : 3); index++) {
            String gesture = index == 3 ? "long" : String.valueOf(index + 1);
            String name = names[index];
            row.addView(button(bindingLabel(name, group, gesture),
                    () -> editBinding(group, gesture, title + " · " + name)));
        }
        body.addView(horizontal(row));
    }

    private void showIntervals(VehicleButton tab) {
        String explanation = tab == VehicleButton.DM
                ? "Например, два шага влево подряд вызывают действие «Два шага»."
                : "Например, два быстрых нажатия вызывают действие «Два нажатия».";
        if (tab.longPress) explanation += " Для удержания нажмите кнопку на "
                + ButtonGestureEngine.LONG_PRESS_MS + " мс или дольше.";
        new dezz.status.widget.settings.SettingsDialogBuilder(this)
                .setTitle("Интервалы и примеры")
                .setMessage("Интервал между действиями в серии — до "
                        + ButtonGestureEngine.MULTI_CLICK_MS + " мс. " + explanation
                        + " Ожидание добавляется только при назначении более длинной серии.")
                .setPositiveButton("Понятно", null).show();
    }

    private void editBinding(String group, String gesture, String title) {
        ButtonBinding original = draft.binding(group, gesture);
        LinearLayout fields = column(); fields.setPadding(20, 12, 20, 12);
        List<Object> actions = new ArrayList<>();
        for (ButtonAction action : ButtonAction.values()) {
            if (action == ButtonAction.MEDIA_DEFAULT && VehicleButton.mediaCode(group) == 0) continue;
            if (DriveSelectorButtonPreset.fromAction(action) != null) continue;
            // MConfig kp/vj.gi/ro excludes source cycling from SRC 1X only.
            if (action == ButtonAction.SOURCE && group.equals("src") && gesture.equals("1")) continue;
            if (action == ButtonAction.MNAVI_ASSISTANT && !installed("dd.monjaro.navi")) continue;
            if (action == ButtonAction.DASHBOARD && !installed("com.auto_soft.monjaro_dashboard")) continue;
            actions.add(action);
        }
        // Typed presets in the same action picker: no action/package text entry required.
        java.util.Collections.addAll(actions, DriveSelectorButtonPreset.values());
        Spinner selector = new Spinner(this);
        selector.setAdapter(new ArrayAdapter<Object>(this, android.R.layout.simple_spinner_dropdown_item, actions) {
            @Override public View getView(int position, View recycled, android.view.ViewGroup parent) {
                return decorateAction(super.getView(position, recycled, parent), getItem(position));
            }
            @Override public View getDropDownView(int position, View recycled, android.view.ViewGroup parent) {
                return decorateAction(super.getDropDownView(position, recycled, parent), getItem(position));
            }
        });
        DriveSelectorButtonPreset originalPreset = DriveSelectorButtonPreset.fromBinding(original);
        selector.setSelection(Math.max(0, actions.indexOf(originalPreset == null ? original.action : originalPreset)));
        fields.addView(selector);
        EditText app = edit(original.application, "Приложение: пакет / Activity");
        Button choose = button("Выбрать приложение…", () -> chooseApp(app));
        EditText command = edit(original.command, "Команда"), target = edit(original.packageName, "Приложение (пакет получателя)");
        TextView help = text("Параметры: es:имя:текст, ei:имя:число, ez:имя:true. Флаги: ef:flags:число.", 14);
        TextView driveHelp = text("Число — шаги по списку режимов, независимо от числа нажатий кнопки. "
                + "Показ меню не меняет режим. Обрабатывает Natro; внешние приложения и ручной ввод интентов не нужны.", 14);
        String[] shortcut = {original.shortcutJson};
        TextView assigned = text(shortcutTitle(shortcut[0]), 16);
        Button driver = button("Выбрать действие меню водителя…", () -> {
            ShortcutActionPicker picker = new ShortcutActionPicker(this, new Preferences(this), value -> {
                try {
                    shortcut[0] = LauncherShortcutStore.encodeAction(value);
                    selector.setSelection(actions.indexOf(ButtonAction.DRIVER_MENU));
                    assigned.setText(value.title);
                }
                catch (org.json.JSONException error) { toast("Не удалось сохранить действие"); }
            });
            if (shortcut[0].isEmpty()) picker.showNew();
            else try { picker.showPrimary(LauncherShortcutStore.decodeAction(shortcut[0])); }
            catch (org.json.JSONException error) { picker.showNew(); }
        });
        driver.setText("Действия Natro…");
        fields.addView(text("Действия Natro — все функции меню экрана водителя", 16), 0);
        fields.addView(driver, 1);
        for (View view : new View[]{app, choose, command, target, help, driveHelp, assigned}) fields.addView(view);
        Runnable visibility = () -> {
            Object selectedAction = selector.getSelectedItem();
            boolean drivePreset = selectedAction instanceof DriveSelectorButtonPreset;
            ButtonAction.Parameter parameter = drivePreset ? ButtonAction.Parameter.NONE
                    : ((ButtonAction) selectedAction).parameter;
            visible(driveHelp, drivePreset);
            visible(app, parameter == ButtonAction.Parameter.APP); visible(choose, parameter == ButtonAction.Parameter.APP);
            boolean intent = parameter == ButtonAction.Parameter.BROADCAST || parameter == ButtonAction.Parameter.ACTIVITY;
            visible(command, intent || parameter == ButtonAction.Parameter.COMMAND || parameter == ButtonAction.Parameter.PHONE);
            visible(target, intent); visible(help, intent);
            visible(driver, true); visible(assigned, parameter == ButtonAction.Parameter.SHORTCUT);
            command.setHint(parameter == ButtonAction.Parameter.PHONE ? "Номер телефона"
                    : parameter == ButtonAction.Parameter.ACTIVITY ? "Полное имя Activity" : "Команда");
        };
        selector.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { visibility.run(); }
            @Override public void onNothingSelected(AdapterView<?> parent) {}
        }); visibility.run();
        ScrollView scroll = new ScrollView(this); scroll.addView(fields);
        AlertDialog dialog = new dezz.status.widget.settings.SettingsDialogBuilder(this).setTitle(title).setView(scroll)
                .setNegativeButton("Отмена", null).setPositiveButton("Сохранить", null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            Object selectedAction = selector.getSelectedItem();
            ButtonBinding assignment;
            if (selectedAction instanceof DriveSelectorButtonPreset) {
                assignment = new ButtonBinding(((DriveSelectorButtonPreset) selectedAction).action.id,
                        app.getText().toString(), command.getText().toString(), target.getText().toString(), shortcut[0]);
            } else {
                assignment = new ButtonBinding(((ButtonAction) selectedAction).id,
                        app.getText().toString(), command.getText().toString(), target.getText().toString(), shortcut[0]);
            }
            String error = assignment.validationError();
            if (!error.isEmpty()) { toast(error); return; }
            draft.saveBinding(group,gesture,assignment);
            dezz.status.widget.settings.SettingsDialogBuilder.commitAndDismiss(dialog);showTab();
        }));
        dialog.show();
    }
    private String bindingLabel(String gesture, String group, String key) {
        ButtonBinding binding = draft.binding(group, key);
        DriveSelectorButtonPreset preset = DriveSelectorButtonPreset.fromBinding(binding);
        if (preset != null) return gesture + "\n" + preset.title;
        return gesture + "\n" + (binding.action == ButtonAction.DRIVER_MENU
                ? shortcutTitle(binding.shortcutJson) : binding.action.toString());
    }
    private boolean installed(String pkg) {
        try { getPackageManager().getApplicationInfo(pkg, 0); return true; }
        catch (android.content.pm.PackageManager.NameNotFoundException ignored) { return false; }
    }
    private void chooseApp(EditText target) {
        AlertDialog loading = new dezz.status.widget.settings.SettingsDialogBuilder(this).setMessage("Загрузка приложений…").create(); loading.show();
        CompletableFuture.supplyAsync(() -> InstalledAppCatalog.load(this)).whenComplete((apps, failure) -> runOnUiThread(() -> {
            if (isDestroyed() || !loading.isShowing()) return; loading.dismiss();
            if (failure != null) { toast("Не удалось загрузить приложения"); return; }
            List<InstalledAppCatalog.App> available = new ArrayList<>();
            for (InstalledAppCatalog.App app : apps) if (app.launchable()) available.add(app);
            String[] labels = new String[available.size()];
            for (int i = 0; i < labels.length; i++) labels[i] = available.get(i).label + " · " + available.get(i).packageName;
            new dezz.status.widget.settings.SettingsDialogBuilder(this).setTitle("Приложение").setItems(labels, (dialog, which) -> {
                InstalledAppCatalog.App app = available.get(which);
                target.setText(app.label + " [" + app.component.getPackageName() + " / " + app.component.getClassName() + "]");
            }).setNegativeButton("Отмена", null).show();
        }));
    }
    private void actionOptions() {
        LinearLayout values = column(); values.setPadding(20, 12, 20, 12);
        EditText wifi = edit(draft.string("wifi.ssid"), "Имя сохранённой сети Wi-Fi (SSID)");
        Switch connect = toggle("Подключение к выбранной сети Wi-Fi", draft.bool("wifi.connect"));
        Switch camera = toggle("Камера 360 через broadcast", draft.bool("camera.use_broadcast"));
        values.addView(connect); values.addView(wifi); values.addView(camera);
        Switch restore = toggle("Запоминать и восстанавливать режим движения", draft.bool("drive.restore"));
        values.addView(restore);
        int[] driveModes = {-1, 570491138, 570491158, 570491137, 570491139, 570491155, 570491149, 570491145};
        Spinner startupMode = new Spinner(this);
        startupMode.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item,
                new String[]{"После запуска: последний режим", "Комфорт", "Адаптивный", "Экономичный", "Спорт", "Внедорожный", "Песок", "Снег"}) {
            @Override public View getView(int position, View recycled, android.view.ViewGroup parent) {
                return decorateDrive(super.getView(position, recycled, parent), driveModes[position] < 0 ? null : driveModes[position]);
            }
            @Override public View getDropDownView(int position, View recycled, android.view.ViewGroup parent) {
                return decorateDrive(super.getDropDownView(position, recycled, parent), driveModes[position] < 0 ? null : driveModes[position]);
            }
        });
        for (int i = 0; i < driveModes.length; i++) if (driveModes[i] == draft.integer("drive.start_mode", -1)) startupMode.setSelection(i);
        values.addView(startupMode);
        values.addView(text("Полноэкранный режим", 16));
        Spinner fullscreen = new Spinner(this); fullscreen.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, new String[]{"Цикл: обычный → скрыть статус → скрыть всё", "Скрыть строку статуса", "Скрыть все панели"}));
        fullscreen.setSelection(draft.integer("fullscreen.mode", 0)); values.addView(fullscreen);
        ScrollView scroll = new ScrollView(this); scroll.addView(values);
        new dezz.status.widget.settings.SettingsDialogBuilder(this).setTitle("Параметры действий").setView(scroll).setNegativeButton("Отмена", null)
                .setPositiveButton("Сохранить", (dialog, which) -> {
                    draft.put("wifi.ssid", wifi.getText().toString().trim()); draft.put("wifi.connect", connect.isChecked());
                    draft.put("camera.use_broadcast", camera.isChecked()); draft.put("fullscreen.mode", fullscreen.getSelectedItemPosition());
                    draft.put("drive.start_mode", driveModes[startupMode.getSelectedItemPosition()]);
                    draft.put("drive.restore", restore.isChecked());
                }).show();
    }
    private View decorateAction(View view, Object choice) {
        ButtonAction action = choice instanceof DriveSelectorButtonPreset
                ? ((DriveSelectorButtonPreset) choice).action : (ButtonAction) choice;
        return decorateDrive(view, dezz.status.widget.drivemode.ui.DriveModeIcons.buttonCode(action));
    }
    private View decorateDrive(View view, Integer code) {
        if (view instanceof TextView) {
            TextView label = (TextView) view;
            android.graphics.drawable.Drawable icon = code == null ? null
                    : dezz.status.widget.drivemode.ui.DriveModeIcons.drawable(this, code);
            int size = Math.round(40 * getResources().getDisplayMetrics().density);
            if (icon != null) icon.setBounds(0, 0, size, size);
            label.setCompoundDrawables(icon, null, null, null);
            label.setCompoundDrawablePadding(size / 3);
            label.setMinHeight(Math.round(56 * getResources().getDisplayMetrics().density));
        }
        return view;
    }
    private String shortcutTitle(String json) {
        try { return json.isEmpty() ? "Не выбрано" : LauncherShortcutStore.decodeAction(json).title; }
        catch (org.json.JSONException error) { return "Выберите действие заново"; }
    }
    private LinearLayout column() { LinearLayout view = new LinearLayout(this); view.setOrientation(LinearLayout.VERTICAL); return view; }
    private View horizontal(View child) { HorizontalScrollView view = new HorizontalScrollView(this); view.addView(child); return view; }
    private TextView text(String value, int size) { TextView view = new TextView(this); view.setText(value); view.setTextSize(size); view.setTextColor(-1); view.setPadding(0, 12, 0, 12); return view; }
    private Button button(String label, Runnable action) { Button view = new Button(this); view.setText(label); view.setOnClickListener(v -> action.run()); return view; }
    private EditText edit(String value, String hint) { EditText view = new EditText(this); view.setText(value); view.setHint(hint); view.setInputType(android.text.InputType.TYPE_CLASS_TEXT); return view; }
    private Switch toggle(String label, boolean checked) { Switch view = new Switch(this); view.setText(label); view.setTextColor(-1); view.setTextSize(18); view.setMinHeight(64); view.setChecked(checked); return view; }
    private static void visible(View view, boolean show) { view.setVisibility(show ? View.VISIBLE : View.GONE); }
    private void toast(String value) { Toast.makeText(this, value, Toast.LENGTH_LONG).show(); }
}
