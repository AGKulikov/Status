/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;
import android.content.*;
import android.os.*;
import android.widget.*;
import dezz.status.widget.adb.AdbRemoteInbox;
import dezz.status.widget.settings.SettingsBackNavigation;
import dezz.status.widget.settings.SettingsStyle;
import dezz.status.widget.settings.SettingsDialogBuilder;
import android.view.View;
import dezz.status.widget.transfer.LanTransferService;
import dezz.status.widget.transfer.LanTrustStore;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

/** Pairing is visible only on the head unit. Server and remote shell permissions are separate. */
public final class LanTransferActivity extends dezz.status.widget.settings.SettingsActivity {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService network = Executors.newSingleThreadExecutor();
    private TextView status, address, code;
    private static final int DRIVE_PERMISSION = 8767;
    private TextView driveStatus, inbox;
    private Button connectDrive, revokeDrive;
    private Button toggle, rotate;
    private Switch commands, autoStart;
    private EditText text;
    private boolean binding;
    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            LanTransferService service = LanTransferService.instance;
            binding = true; toggle.setText(service == null ? "Включить сервер" : "Выключить сервер");
            rotate.setEnabled(service != null);
            commands.setEnabled(service != null); commands.setChecked(service != null && service.commandsAllowed()); binding = false;
            binding=true;autoStart.setChecked(new LanTrustStore(LanTransferActivity.this).autoStart());binding=false;
            status.setText(service == null ? "Сервер выключен" : service.status());
            code.setVisibility(service == null ? View.GONE : View.VISIBLE);
            String folder = service == null ? "Включите сервер, чтобы увидеть папку приёма." : service.folder();
            if (!folder.contentEquals(inbox.getText())) inbox.setText(folder);
            code.setText(service == null ? "" : "Код: " + service.pin() + "  ·  " + service.pinRemainingSeconds() + " с");
            boolean ready = service != null && service.driveReady();
            connectDrive.setEnabled(ready);
            revokeDrive.setEnabled(ready);
            driveStatus.setText(service == null ? "Включите сервер для подключения" : service.driveStatus());
            main.postDelayed(this, 1000);
        }
    };
    @Override protected boolean usesEditorSections() { return false; }

    private LinearLayout group(LinearLayout page, String title) {
        LinearLayout section = new LinearLayout(this);
        section.setOrientation(LinearLayout.VERTICAL);
        int d = SettingsStyle.dp(this, 16);
        section.setPadding(d, d, d, d);
        section.setBackground(SettingsStyle.rounded(this, SettingsStyle.surface(this), 16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = d;
        page.addView(section, lp);
        TextView heading = label(title, 22);
        heading.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        heading.setAccessibilityHeading(true);
        section.addView(heading);
        return section;
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        int pad = SettingsStyle.dp(this, 16);
        page.setPadding(pad, pad, pad, pad);
        LinearLayout root = group(page, "Подключение по Wi-Fi");
        status = label("Сервер выключен", 18); root.addView(status);
        address = label("Поиск локальных адресов…", 20); address.setTextIsSelectable(true); root.addView(address);
        code = label("", 24); root.addView(code);
        root.addView(label("Подключите магнитолу к точке доступа iPhone или общей сети Wi-Fi. В Safari откройте адрес выше и введите код. Код действует 5 минут. Используйте доверенную сеть, обмен по HTTP не зашифрован.", 18));
        LinearLayout actions = new LinearLayout(this);
        if (getResources().getConfiguration().screenWidthDp < 1400) actions.setOrientation(LinearLayout.VERTICAL);
        toggle = button("Включить сервер", () -> {
            if (LanTransferService.instance == null) startForegroundService(new Intent(this, LanTransferService.class));
            else change(() -> {
                if(!new LanTrustStore(this).setAutoStart(false))throw new IllegalStateException("Автозапуск не отключён");
                stopService(new Intent(this, LanTransferService.class));
            });
        }); SettingsStyle.button(toggle, true); actions.addView(toggle);
        actions.addView(rotate = button("Сменить код и отозвать доступ", () ->
                new SettingsDialogBuilder(this).plainContent()
                        .setTitle("Отозвать доступ у телефонов?")
                        .setMessage("Новый код отзовёт все сопряжения и разрешение на команды ADB.")
                        .setNegativeButton("Отмена", null)
                        .setPositiveButton("Сменить код", (dialog, which) -> change(() -> {
                            LanTransferService service = LanTransferService.instance;
                            if (service != null) service.rotate();
                        })).show()));
        actions.addView(button("Обновить адреса", this::addresses)); root.addView(actions);
        autoStart=new Switch(this);autoStart.setText("Автозапуск сервера для сохранённых телефонов");
        autoStart.setOnCheckedChangeListener((view,value)->{if(!binding)change(()->{
            LanTrustStore store=new LanTrustStore(this);
            if(value&&!store.hasPeer())throw new IllegalStateException("Сначала добавьте телефон с сохранением сопряжения");
            if(!store.setAutoStart(value))throw new IllegalStateException("Автозапуск не сохранён");
            if(value)startForegroundService(new Intent(this,LanTransferService.class));
        });});root.addView(autoStart);
        root.addView(label("Выключение сервера отключает автозапуск, но сохраняет сопряжения. При смене адреса Safari может запросить новый код.", 16));
        root = group(page, "Доступ с iPhone");
        root.addView(label("Для приложения «Файлы» используется отдельное зашифрованное соединение.", 17));
        root.addView(label("В Helper укажите IP магнитолы без порта. Сверьте символы на двух экранах и введите отдельный код. В «Файлах» откройте «Обзор» → Natro.", 17));
        driveStatus = label("", 21); root.addView(driveStatus);
        LinearLayout driveActions = new LinearLayout(this);
        if (getResources().getConfiguration().screenWidthDp < 1400) driveActions.setOrientation(LinearLayout.VERTICAL);
        connectDrive = button("Подключить „Файлы“ iPhone", this::confirmDrive);
        revokeDrive = button("Отозвать доступ к файлам и копиям", () -> change(() -> {
            LanTransferService host = LanTransferService.instance;
            if (host != null) host.revokeDrive();
        }));
        driveActions.addView(connectDrive); driveActions.addView(revokeDrive); root.addView(driveActions);
        root = group(page, "Файлы с телефона");
        inbox = label("", 18);
        inbox.setTextIsSelectable(true);
        root.addView(inbox);
        root.addView(button("Полученные с телефона", () -> FileManagerActivity.openInbox(this)));
        root.addView(label("Файлы можно открыть и в Safari. APK автоматически не устанавливаются.", 16));
        root.addView(button("Доступ к папке «Загрузки/Natro»", () -> {
            if (checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 8766);
            } else {
                Toast.makeText(this, "Доступ разрешён. Обновите папку Natro в Safari.", Toast.LENGTH_LONG).show();
            }
        }));
        root.addView(label("В Safari после сопряжения нажмите «Обновить папку Natro» на iPhone. Доступны только файлы из Download/Natro до 256 МиБ каждый, без подпапок и удаления.", 16));
        root = group(page, "Буфер обмена");
        text = new EditText(this); text.setHint("Текст или команда — ничего не запускается при вставке"); text.setMinLines(3); text.setMaxLines(8); root.addView(text);
        LinearLayout clipboard = new LinearLayout(this);
        if (getResources().getConfiguration().screenWidthDp < 1200) clipboard.setOrientation(LinearLayout.VERTICAL);
        clipboard.addView(button("Из буфера Android", () -> {
            ClipboardManager manager = getSystemService(ClipboardManager.class); ClipData data = manager.getPrimaryClip();
            if (data != null && data.getItemCount() > 0 && data.getItemAt(0).getText() != null) text.setText(data.getItemAt(0).getText());
        }));
        clipboard.addView(button("Из клиента iPhone", () -> { if (LanTransferService.instance != null) text.setText(LanTransferService.instance.text()); }));
        clipboard.addView(button("В буфер / для iPhone", () -> {
            try {
                if (LanTransferService.instance != null) LanTransferService.instance.setText(text.getText().toString());
                else getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Natro", text.getText()));
            } catch (RuntimeException error) { Toast.makeText(this, error.getMessage(), Toast.LENGTH_LONG).show(); }
        }));
        root.addView(clipboard);
        root = group(page, "Инструменты ADB");
        root.addView(button("Открыть текст в терминале ADB", () -> {
            AdbRemoteInbox.draft(text.getText().toString());
            startActivity(new Intent(this, AdbSettingsActivity.class));
        }));
        root.addView(label("Текст передаётся без выполнения. Доступ с телефона позволяет выполнять команды, включая root. Сохранённое разрешение действует после перезагрузки. Старые команды не повторяются.", 16));
        commands = new Switch(this);
        commands.setText("Разрешить команды ADB с доверенных телефонов");
        commands.setOnCheckedChangeListener((view, value) -> {
            if (binding) return;
            if (!value) { allowCommands(false); return; }
            binding = true;
            commands.setChecked(false);
            binding = false;
            new SettingsDialogBuilder(this).plainContent()
                    .setTitle("Разрешить команды ADB с телефона?")
                    .setMessage("Доверенный телефон сможет выполнять команды, включая root. Это разрешение сохраняется после перезагрузки.")
                    .setNegativeButton("Отмена", null)
                    .setPositiveButton("Разрешить", (dialog, which) -> allowCommands(true)).show();
        });
        root.addView(commands);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(page);
        setContentView(scroll);
        SettingsBackNavigation.install(this, scroll);
        if (saved != null) text.setText(saved.getString("text", "")); addresses();
    }
    private void allowCommands(boolean value) {
        LanTransferService service = LanTransferService.instance;
        if (service != null) change(() -> {
            if (service == LanTransferService.instance) service.allowCommands(value);
        });
    }
    private void confirmDrive() {
        new SettingsDialogBuilder(this).plainContent().setTitle("Разрешить Helper доступ к файлам и резервным копиям?")
                .setMessage("Разрешите Helper просматривать, создавать, изменять и удалять файлы в общей памяти и на доступных USB-накопителях, включая подключённые позднее. Действуют права Android.\n\nHelper также получит отдельное разрешение на зашифрованные копии настроек, включая ключи интеграций. Копирование включается на iPhone с паролем. Восстановление нужно подтвердить на магнитоле.\n\nНовая привязка отзовёт оба разрешения прежнего iPhone и включит автозапуск сервера. Разрешения Safari и ADB останутся прежними. Код действует 5 минут.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Показать код", (dialog, which) -> {
                    String read = android.Manifest.permission.READ_EXTERNAL_STORAGE;
                    String write = android.Manifest.permission.WRITE_EXTERNAL_STORAGE;
                    if (checkSelfPermission(read) != android.content.pm.PackageManager.PERMISSION_GRANTED
                            || checkSelfPermission(write) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                        requestPermissions(new String[]{read, write}, DRIVE_PERMISSION);
                    else startDrive();
                }).show();
    }
    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode != DRIVE_PERMISSION || results.length == 0) return;
        if (checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this,"Нужен доступ к памяти магнитолы",Toast.LENGTH_LONG).show(); return;
        }
        startDrive();
    }
    private void startDrive() {
        addresses();
        change(() -> {
            LanTransferService host = LanTransferService.instance;
            if (host != null) host.beginDrive();
        });
    }
    private void addresses() { network.execute(() -> {
        String value = String.join("\n", LanTransferService.addresses());
        main.post(() -> { if (!isDestroyed()) address.setText(value.isEmpty() ? "Нет локального IPv4. Проверьте подключение Wi-Fi / модема iPhone." : value); });
    }); }
    private void change(Runnable action) {network.execute(()->{
        try{action.run();}catch(RuntimeException error){main.post(()->{
            if(!isDestroyed())Toast.makeText(this,error.getMessage(),Toast.LENGTH_LONG).show();
        });}
    });}
    @Override protected void onResume() { super.onResume(); main.post(refresh); addresses(); }
    @Override protected void onPause() { main.removeCallbacks(refresh); super.onPause(); }
    @Override protected void onDestroy() { network.shutdownNow(); main.removeCallbacksAndMessages(null); super.onDestroy(); }
    @Override protected void onSaveInstanceState(Bundle state) { super.onSaveInstanceState(state); state.putString("text", text.getText().toString()); }
    private Button button(String title, Runnable action) { Button result = new Button(this); result.setText(title); result.setAllCaps(false); result.setOnClickListener(v -> action.run()); return result; }
    private TextView label(String title, int size) { TextView result = new TextView(this); result.setText(title); result.setTextSize(size); result.setPadding(0, SettingsStyle.dp(this, 5), 0, SettingsStyle.dp(this, 5)); return result; }
}
