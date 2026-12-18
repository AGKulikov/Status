/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.widget.NestedScrollView;

import dezz.status.widget.settings.SettingsAppearance;
import dezz.status.widget.settings.SettingsStyle;

/** Human-facing MQTT connection editor. Brick appearance is deliberately kept elsewhere. */
public final class MqttSettingsActivity extends dezz.status.widget.settings.SettingsActivity {
    private Preferences prefs;
    private CheckBox enabled;
    private CheckBox tls;
    private CheckBox keepAwake;
    private EditText host;
    private EditText port;
    private EditText username;
    private EditText password;
    private EditText clientId;
    private EditText deviceId;
    private EditText baseTopic;
    private EditText qos;
    private EditText keepAlive;
    private TextView status;
    private LinearLayout advanced;
    private Button advancedButton;
    private final Runnable statusTick = new Runnable() {
        @Override public void run() {
            refreshStatus();
            status.postDelayed(this, 1000L);
        }
    };

    @Override protected boolean usesEditorSections() { return false; }

    @Override protected void onResume() {
        super.onResume();
        status.removeCallbacks(statusTick);
        status.post(statusTick);
    }

    @Override protected void onPause() {
        status.removeCallbacks(statusTick);
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("advanced", advanced.getVisibility() == View.VISIBLE);
        super.onSaveInstanceState(state);
    }

    @Override protected void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        prefs = new Preferences(this);
        View screen = buildScreen();
        String focus = getIntent().getStringExtra(SettingsAppearance.EXTRA_FOCUS);
        setAdvanced(state != null && state.getBoolean("advanced") || focusesAdvanced(focus));
        setContentView(screen);
        dezz.status.widget.settings.SettingsBackNavigation.install(this, screen);
    }

    private View buildScreen() {
        NestedScrollView scroll = new NestedScrollView(this);
        LinearLayout page = column();
        page.setPadding(dp(20), dp(20), dp(20), dp(40));
        scroll.addView(page, matchWrap());

        enabled = check("Использовать MQTT", prefs.mqttEnabled.get());
        page.addView(enabled, matchWrap());
        status = label("");
        page.addView(status, topMargin(4));
        refreshStatus();
        host = field(page, "Адрес брокера", prefs.mqttHost.get(), false);
        port = field(page, "Порт", String.valueOf(prefs.mqttPort.get()), true);
        tls = check("Защищённое соединение TLS", prefs.mqttTls.get());
        page.addView(tls, topMargin(6));
        username = field(page, "Имя пользователя", prefs.mqttUsername.get(), false);
        password = field(page, "Новый пароль (пусто — оставить текущий)", "", false);
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);

        advancedButton = new Button(this);
        advancedButton.setText("Дополнительные параметры");
        page.addView(advancedButton, topMargin(16));
        advanced = column();
        advanced.setVisibility(View.GONE);
        clientId = field(advanced, "ID клиента (пусто — автоматически)",
                prefs.mqttClientId.get(), false);
        deviceId = field(advanced, "Имя этой магнитолы", prefs.mqttDeviceId.get(), false);
        baseTopic = field(advanced, "Базовая тема", prefs.mqttBaseTopic.get(), false);
        qos = field(advanced, "QoS (0 или 1)", String.valueOf(prefs.mqttQos.get()), true);
        keepAlive = field(advanced, "Проверка связи, секунд",
                String.valueOf(prefs.mqttKeepAliveSeconds.get()), true);
        keepAwake = check("Поддерживать связь при погасшем экране", prefs.mqttKeepAwake.get());
        advanced.addView(keepAwake, topMargin(6));
        page.addView(advanced, matchWrap());
        advancedButton.setOnClickListener(v -> setAdvanced(advanced.getVisibility() != View.VISIBLE));

        TextView hint = label("После сохранения виджет подключится заново. Показания обновятся, когда сервер пришлёт данные.");
        page.addView(hint, topMargin(14));

        Button save = new Button(this);
        save.setText("Сохранить и подключиться");
        dezz.status.widget.settings.SettingsEditSession session =
                dezz.status.widget.settings.SettingsEditSession.find(this);
        if (session != null && session.isNested()) save.setVisibility(View.GONE);
        save.setOnClickListener(v -> save());
        page.addView(save, topMargin(18));
        return scroll;
    }

    private void save() {
        dezz.status.widget.settings.SettingsEditSession session=dezz.status.widget.settings.SettingsEditSession.find(this);
        if(session!=null&&session.apply(this)){
            Toast.makeText(this,session.isNested()?"Подключение выполнится после сохранения в основном редакторе":"Настройки MQTT сохранены",Toast.LENGTH_SHORT).show();
            password.setText("");refreshStatus();
        }
    }
    @Override protected void flushSettingsDraft() {
        if(enabled==null)return;
            String hostValue = text(host);
            if (enabled.isChecked() && (hostValue.isEmpty()||hostValue.length()>255||hostValue.contains("://"))) {
                host.setError("Укажите имя или IP брокера без mqtt://");
                throw new IllegalArgumentException("Укажите имя или IP брокера без mqtt://");
            }
            int portValue=number(port,"Порт",1,65535),qosValue=number(qos,"QoS",0,1),keepAliveValue=number(keepAlive,"Проверка связи",10,600);
            if (!text(password).isEmpty()&&!text(password).equals(prefs.mqttPassword.get())) prefs.mqttPassword.set(text(password));
            prefs.mqttEnabled.set(enabled.isChecked());
            prefs.mqttHost.set(hostValue);
            prefs.mqttPort.set(portValue);
            prefs.mqttTls.set(tls.isChecked());
            prefs.mqttUsername.set(text(username));
            prefs.mqttClientId.set(text(clientId));
            prefs.mqttDeviceId.set(text(deviceId).isEmpty() ? "geely" : text(deviceId));
            prefs.mqttBaseTopic.set(text(baseTopic).isEmpty()
                    ? "statuswidget/v1" : text(baseTopic));
            prefs.mqttQos.set(qosValue);
            prefs.mqttKeepAliveSeconds.set(keepAliveValue);
            prefs.mqttKeepAwake.set(keepAwake.isChecked());
    }

    private void refreshStatus() {
        status.setText(SmartHomeStatus.mqtt(prefs));
    }

    private void setAdvanced(boolean expanded) {
        advanced.setVisibility(expanded ? View.VISIBLE : View.GONE);
        advancedButton.setText(expanded ? "Скрыть дополнительные параметры" : "Дополнительные параметры");
    }

    private boolean focusesAdvanced(String focus) {
        if (focus == null || focus.trim().isEmpty()) return false;
        for (int i = 0; i < advanced.getChildCount(); i++) {
            View child = advanced.getChildAt(i);
            if (child instanceof TextView && !(child instanceof EditText)
                    && focus.equalsIgnoreCase(((TextView) child).getText().toString())) return true;
        }
        return false;
    }

    private EditText field(LinearLayout parent, String title, String value, boolean numeric) {
        TextView caption = label(title);
        parent.addView(caption, topMargin(9));
        EditText edit = new EditText(this);
        edit.setId(View.generateViewId());
        edit.setSaveEnabled(false);
        caption.setLabelFor(edit.getId());
        edit.setContentDescription(title);
        edit.setText(value == null ? "" : value);
        edit.setSingleLine(true);
        if (numeric) edit.setInputType(InputType.TYPE_CLASS_NUMBER);
        parent.addView(edit, matchWrap());
        return edit;
    }

    private CheckBox check(String title, boolean checked) {
        CheckBox view = new CheckBox(this);
        view.setText(title);
        view.setChecked(checked);
        view.setMinHeight(dp(48));
        return view;
    }

    private TextView heading(String text, int size) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTypeface(view.getTypeface(), android.graphics.Typeface.BOLD);
        return view;
    }

    private TextView label(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(SettingsStyle.textSp(this));
        return view;
    }

    private LinearLayout column() { LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL); return v; }
    private LinearLayout row() { LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.HORIZONTAL); return v; }
    private LinearLayout.LayoutParams matchWrap() { return new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); }
    private LinearLayout.LayoutParams weighted() { return new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f); }
    private LinearLayout.LayoutParams topMargin(int value) { LinearLayout.LayoutParams p = matchWrap();
        p.topMargin = dp(value); return p; }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private static String text(EditText value) { return value.getText() == null ? ""
            : value.getText().toString().trim(); }
    private int number(EditText field,String label,int min,int max) {
        try {int value=Integer.parseInt(text(field));if(value<min||value>max)throw new NumberFormatException();field.setError(null);return value;}
        catch(NumberFormatException invalid){if(field.getParent()==advanced)setAdvanced(true); String message=label+": введите целое число от "+min+" до "+max;field.setError(message);throw new IllegalArgumentException(message);}
    }
    private static String safeMessage(Throwable error) { return error.getMessage() == null
            ? error.getClass().getSimpleName() : error.getMessage(); }
}
