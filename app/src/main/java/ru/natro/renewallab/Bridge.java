package ru.natro.renewallab;

import java.net.Inet4Address;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;

/** The native runtime is confined to its calling worker. No iOS logs cross JNI. */
final class Bridge {
    interface Observer {
        boolean stopped();
        default boolean routeValid() { return false; }
        void phase(int stage, String safeText);
        void pin(String pin);
    }
    static { System.loadLibrary("renewal"); }
    private final Observer ui;
    private final Inet4Address local, peer;
    private HostAd ad;
    private boolean aborted;
    private byte[] record;
    private final List<byte[]> profiles = new ArrayList<>();
    private Profiles.Report parsed;
    private String lookup;
    private Trial trial;
    boolean all;
    private final List<byte[]> after = new ArrayList<>();
    Bridge(Inet4Address local, Inet4Address peer, Observer ui, Trial trial) {
        this(local,peer,ui);
        this.trial=trial;
    }
    Bridge(Inet4Address local, Inet4Address peer, Observer ui) {
        this.local = local;
        this.peer = peer;
        this.ui = ui;
    }
    private native int run(int local, int peer, int port, String id, String tag, byte[] record);
    private boolean stopped() {
        if (ad != null && ad.isClosed()) aborted = true;
        return aborted || ui.stopped() || (trial!=null && trial.submitted() && !ui.routeValid());
    }
    private void receive(int kind, byte[] bytes) {
        if (stopped()) { Arrays.fill(bytes, (byte)0); return; }
        if (kind == 1) record = bytes;
        else if (kind == 2 && parsed == null && profiles.size()<128) profiles.add(bytes);
        else if (kind==4 && trial!=null && trial.acknowledged() && after.size()<128) after.add(bytes);
        else if (kind == 3) {
            try {
                lookup = lookup==null && parsed!=null && bytes.length<=(all?131072:4096) ?
                        new String(bytes,java.nio.charset.StandardCharsets.US_ASCII) : "BAD";
            } finally { Arrays.fill(bytes,(byte)0); }
        } else { aborted=true; Arrays.fill(bytes,(byte)0); }
    }
    // Native requests exactly these bundle IDs in the same authenticated session.
    private String lookupTargets() {
        if (stopped()) return "";
        return all?BatchInventory.targets(report()):Inventory.targets(report());
    }
    private byte[] approvedProfile(String device) {
        if (trial==null || stopped() || parsed==null || lookup==null) return null;
        try {
            byte[] bytes=all?trial.decideAll(batchInventory(),profiles,device,System.currentTimeMillis(),Trial.tick())
                    :trial.decide(inventory(),profiles,device,System.currentTimeMillis(),Trial.tick());
            if (bytes!=null && (!trial.guarded() || stopped() || !ui.routeValid())) {
                Arrays.fill(bytes,(byte)0);
                return null;
            }
            return bytes;
        } finally { wipe(profiles); }
    }
    private static void wipe(List<byte[]> items) {
        for (byte[] bytes : items) Arrays.fill(bytes,(byte)0);
        items.clear();
    }
    private void event(int kind, String data) {
        // Native checks stopped() after event 11 and before the first write.
        // Latch a refusal even if the Wi-Fi route is restored between callbacks.
        if (stopped()) { if(kind==11) aborted=true; return; }
        switch (kind) {
            case 1:
                try {
                    String[] items = data.split("\n");
                    ad = HostAd.start(local, peer, Integer.parseInt(items[0]), items[1],
                            Arrays.copyOfRange(items, 2, items.length));
                    ui.phase(1, ad.isListening() ? "Жду выбор Natro Auto • до 100 с"
                            : "Только анонсы • приём mDNS недоступен");
                } catch (Exception e) { aborted = true; }
                break;
            case 2:
                // Keep the DNS-SD service visible until the phone completes the PIN exchange.
                ui.phase(1, "Телефон подключился • жду запрос кода"); break;
            case 3:
                if (data.matches("[0-9]{6}")) ui.pin(data);
                else aborted = true;
                break;
            case 4: ui.phase(2, "Метка пары совпала • подключение"); break;
            case 5: ui.phase(2, "TCP подключён • проверяю пару"); break;
            case 6: ui.phase(2, "Пара принята • открываю туннель"); break;
            case 7: ui.phase(2, "Туннель открыт • поиск служб"); break;
            case 8: ui.phase(3, "Службы iPhone доступны • запрос доступа"); break;
            case 9: ui.phase(3, "Читаю профили • CopyAll"); break;
            case 10: ui.phase(3,all?"Проверяю установки и расширения • Lookup":"Проверяю установку Natro Test • Lookup"); break;
            case 11:
                if (trial==null || !ui.routeValid() || !trial.sending()) { aborted=true; break; }
                ui.phase(3,all?"Отправляю один проверенный профиль":"Отправляю один профиль Natro Test"); break;
            case 12:
                if (trial==null || !trial.accepted()) { aborted=true; break; }
                ui.phase(3,"iPhone принял профиль • повторное чтение"); break;
            default: aborted = true;
        }
    }
    private static int ip(Inet4Address address) { return ByteBuffer.wrap(address.getAddress()).getInt(); }
    int execute(int port, String id, String tag, byte[] bytes) {
        try {
            int code = run(ip(local), ip(peer), port, id, tag, bytes);
            if(trial!=null && code==0 && !aborted && !stopped()) {
                if(trial.acknowledged()) return trial.checkReadback(all?Profiles.inspectAll(after):Profiles.inspect(after)) ? 56 : 53;
                if(trial.submitted()) return 52;
                return trial.preview() ? 54 : 55;
            }
            return aborted ? 14 : code;
        } finally {
            if (ad != null) ad.close();
        }
    }
    byte[] takeRecord() {
        byte[] value = record;
        record = null;
        return value;
    }
    Profiles.Report report() {
        if (parsed==null) {
            parsed=all?Profiles.inspectAll(profiles):Profiles.inspect(profiles);
            if(trial==null) wipe(profiles);
        }
        return parsed;
    }
    BatchInventory batchInventory() { return BatchInventory.from(report(),report().entries.isEmpty()?null:lookup); }
    Inventory inventory() { return Inventory.from(report(),lookup); }
    void clear() {
        lookup=null;
        parsed=null;
        if (record != null) Arrays.fill(record, (byte)0);
        wipe(after); wipe(profiles);
    }
    static String error(int code) {
        switch (code) {
            case 10: return "Не удалось открыть порт на Wi-Fi";
            case 11: return "Связь прервалась при подключении";
            case 12: return "Сопряжение не завершено. Проверьте код и версию iOS";
            case 13: return "Не удалось подтвердить пару iPhone";
            case 14: return "Ошибка анонса mDNS на порту 5353";
            case 20: return "Запись пары недействительна";
            case 21: return "Метка службы не совпала с сохранённой парой";
            case 23: return "Служба есть, соединение не установлено";
            case 24: return "Нет ответа на подключение";
            case 25: return "Ошибка обмена Remote Pairing";
            case 26: return "iPhone не подтвердил доверие. Повторите с открытым экраном";
            case 27: return "Порт туннеля не получен. Разблокируйте iPhone и повторите";
            case 28: return "Порт туннеля недоступен";
            case 29: return "Защищённый туннель не установлен";
            case 30: return "Неверные параметры туннеля";
            case 31: case 32: return "Не получен список служб iPhone";
            case 33: return "Служба профилей недоступна";
            case 34: return "iPhone не вернул профили";
            case 35: return "Слишком большой ответ iPhone";
            case 50: return "Служба установки недоступна. Отправки не было.";
            case 51: return "iPhone отклонил установку профиля. Не меняйте сертификаты.";
            case 52: return "Ответ на установку неизвестен. Нажмите «Проверить» для чтения.";
            case 53: return "iPhone принял профиль, но повторное чтение не подтвердило его. Нажмите «Проверить».";
            case 90: return "Нужны разные частные адреса IPv4";
            case 97: return "Время ожидания истекло";
            case 98: return "Проверка остановлена";
            default: return "Ошибка модуля связи";
        }
    }
}
