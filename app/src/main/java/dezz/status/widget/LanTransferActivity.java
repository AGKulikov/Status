/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;
import android.content.*;
import android.os.*;
import android.widget.*;
import dezz.status.widget.adb.AdbRemoteInbox;
import dezz.status.widget.settings.SettingsBackNavigation;
import dezz.status.widget.settings.SettingsEditorLayout;
import dezz.status.widget.settings.SettingsSection;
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
    private TextView driveStatus;
    private Button connectDrive, revokeDrive;
    private Button toggle;
    private Switch commands, autoStart;
    private EditText text;
    private boolean binding;
    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            LanTransferService service = LanTransferService.instance;
            binding = true; toggle.setText(service == null ? "Включить сервер" : "Выключить сервер");
            commands.setEnabled(service != null); commands.setChecked(service != null && service.commandsAllowed()); binding = false;
            binding=true;autoStart.setChecked(new LanTrustStore(LanTransferActivity.this).autoStart());binding=false;
            status.setText(service == null ? "Сервер выключен" : service.status());
            code.setText(service == null ? "" : "Код: " + service.pin() + "  ·  " + service.pinRemainingSeconds() + " с");
            boolean ready = service != null && service.driveReady();
            connectDrive.setEnabled(ready);
            revokeDrive.setEnabled(ready);
            driveStatus.setText(service == null ? "Включите сервер для подключения" : service.driveStatus());
            main.postDelayed(this, 1000);
        }
    };
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setPadding(24, 16, 24, 24);
        root.addView(SettingsEditorLayout.section(label("Магнитола — сервер. Откройте показанный адрес в Safari и введите код. Подключите магнитолу к режиму модема iPhone или оба устройства к одной Wi-Fi-сети.", 18), SettingsSection.MAIN, "Подключение"));
        status = label("Сервер выключен", 18); root.addView(status);
        address = label("Поиск локальных адресов…", 20); address.setTextIsSelectable(true); root.addView(address);
        code = label("", 24); root.addView(code);
        LinearLayout actions = new LinearLayout(this);
        if (getResources().getConfiguration().screenWidthDp < 1000) actions.setOrientation(LinearLayout.VERTICAL);
        toggle = button("Включить сервер", () -> {
            if (LanTransferService.instance == null) startForegroundService(new Intent(this, LanTransferService.class));
            else change(() -> {
                if(!new LanTrustStore(this).setAutoStart(false))throw new IllegalStateException("Автозапуск не отключён");
                stopService(new Intent(this, LanTransferService.class));
            });
        }); actions.addView(toggle);
        actions.addView(button("Новый код / отозвать доступ", () -> change(() -> { if (LanTransferService.instance != null) LanTransferService.instance.rotate(); })));
        actions.addView(button("Обновить адреса", this::addresses)); root.addView(actions);
        autoStart=new Switch(this);autoStart.setText("Автозапуск сервера для сохранённых телефонов");
        autoStart.setOnCheckedChangeListener((view,value)->{if(!binding)change(()->{
            LanTrustStore store=new LanTrustStore(this);
            if(value&&!store.hasPeer())throw new IllegalStateException("Сначала добавьте телефон с сохранением сопряжения");
            if(!store.setAutoStart(value))throw new IllegalStateException("Автозапуск не сохранён");
            if(value)startForegroundService(new Intent(this,LanTransferService.class));
        });});root.addView(autoStart);
        root.addView(SettingsEditorLayout.section(label("Natro в приложении «Файлы»", 22), SettingsSection.CONTENT, "Файлы iPhone"));
        root.addView(label("В Helper укажите IP магнитолы без порта. Сверьте символы на двух экранах и введите отдельный код. В «Файлах» откройте «Обзор» → Natro.", 17));
        driveStatus = label("", 21); root.addView(driveStatus);
        LinearLayout driveActions = new LinearLayout(this);
        if (getResources().getConfiguration().screenWidthDp < 1000) driveActions.setOrientation(LinearLayout.VERTICAL);
        connectDrive = button("Подключить „Файлы“ iPhone", this::confirmDrive);
        revokeDrive = button("Отозвать доступ к файлам", () -> change(() -> {
            LanTransferService host = LanTransferService.instance;
            if (host != null) host.revokeDrive();
        }));
        driveActions.addView(connectDrive); driveActions.addView(revokeDrive); root.addView(driveActions);
        commands = new Switch(this); commands.setText("Разрешить ADB-команды, включая root · сохранять для доверенных телефонов");
        commands.setOnCheckedChangeListener((view, value) -> { if (!binding)change(()->{
            LanTransferService service=LanTransferService.instance;if(service!=null)service.allowCommands(value);
        }); }); root.addView(SettingsEditorLayout.section(commands, SettingsSection.BEHAVIOR, "Буфер и ADB"));
        root.addView(label("Используйте доверенную сеть. Обмен через Safari по HTTP не шифруется. Для «Файлов» используется отдельное соединение с шифрованием. Сохранённое сопряжение и разрешение ADB действуют после перезагрузки; старые команды не повторяются. Новый код отзывает все телефоны и разрешение ADB. Выключение сервера отключает автозапуск, но сохраняет телефоны. При смене адреса Safari может потребовать сопряжение заново. Код действует 5 минут.", 15));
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
        clipboard.addView(button("В терминал ADB", () -> { AdbRemoteInbox.draft(text.getText().toString()); startActivity(new Intent(this, AdbSettingsActivity.class)); })); root.addView(clipboard);
        root.addView(SettingsEditorLayout.section(button("Полученные с телефона", () -> FileManagerActivity.openInbox(this)), SettingsSection.ADVANCED, "Папки"));
        root.addView(button("Папка полученных файлов", () -> {
            LanTransferService service = LanTransferService.instance;
            new dezz.status.widget.settings.SettingsDialogBuilder(this).plainContent().setTitle("Полученные файлы")
                    .setMessage(service == null ? "Включите сервер, чтобы увидеть папку приёма" : service.folder() + "\n\nФайлы также доступны в списке Safari. APK автоматически не устанавливаются.")
                    .setPositiveButton("Закрыть", null).show();
        }));
        root.addView(button("Доступ к Загрузки/Natro", () -> {
            if (checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, 8766);
            } else new dezz.status.widget.settings.SettingsDialogBuilder(this).plainContent().setTitle("Загрузки / Natro")
                    .setMessage("В Safari после сопряжения доступен отдельный список файлов Download/Natro. "
                            + "Сохраните туда файлы на магнитоле, затем нажмите «Обновить папку Natro» на iPhone. "
                            + "Доступ только к файлам этой папки, без подкаталогов. Ничего не удаляется. До 256 МиБ на файл.")
                    .setPositiveButton("Закрыть", null).show();
        }));
        ScrollView scroll = new ScrollView(this); scroll.addView(root); setContentView(scroll); SettingsBackNavigation.install(this, scroll);
        if (saved != null) text.setText(saved.getString("text", "")); addresses();
    }
    private void confirmDrive() {
        new dezz.status.widget.settings.SettingsDialogBuilder(this).plainContent().setTitle("Открыть хранилище для iPhone?")
                .setMessage("Разрешите Helper просматривать, создавать, изменять и удалять файлы в общей памяти и на доступных USB-накопителях, включая подключённые позднее. Действуют права Android.\n\nПри успешной привязке другой iPhone потеряет доступ к «Файлам», включится автозапуск сервера. Разрешения Safari и ADB останутся прежними. Код действует 5 минут.")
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
    private TextView label(String title, int size) { TextView result = new TextView(this); result.setText(title); result.setTextSize(size); return result; }
}
