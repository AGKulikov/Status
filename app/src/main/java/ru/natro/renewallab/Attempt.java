package ru.natro.renewallab;

import android.net.wifi.WifiManager;
import android.os.SystemClock;
import java.io.IOException;
import java.util.Arrays;

/** One bounded operation. Pairing is never started by the discovery loop. */
final class Attempt implements Runnable, Bridge.Observer {
    interface Ui {
        void show(Attempt owner, int stage, String text);
        void code(Attempt owner, String pin);
        void finish(Attempt owner, int code, String message);
    }
    private final WifiManager wifi;
    private final WifiRoute route;
    private final Vault vault;
    private final Ui ui;
    private final boolean enroll;
    private volatile boolean cancelled;
    Trial trial;
    boolean applying,all;
    volatile BatchInventory batchInventory;
    java.util.function.BooleanSupplier valid;
    android.net.ConnectivityManager network;
    @Override public boolean routeValid() {
        if(network==null) return false;
        WifiRoute current=WifiRoute.find(network);
        return current!=null && current.net.equals(route.net) && current.local.equals(route.local)
                && current.bits==route.bits && current.key().equals(initialKey);
    }
    String initialKey;
    volatile Inventory inventory;
    final long since = SystemClock.elapsedRealtime();
    Attempt(WifiManager wifi, WifiRoute route, Vault vault, Ui ui, boolean enroll) {
        this.wifi=wifi; this.route=route; this.vault=vault; this.ui=ui; this.enroll=enroll;
    }
    void stop() {
        cancelled=true;
        if (trial!=null) trial.close();
    }
    @Override public boolean stopped() { return cancelled || (valid!=null && !valid.getAsBoolean()); }
    @Override public void phase(int stage,String text) { if (!cancelled) ui.show(this,stage,text); }
    @Override public void pin(String pin) { if (!cancelled) ui.code(this,pin); }
    private void end(int code,String message) { if (!cancelled) ui.finish(this,code,message); }
    private boolean enroll() {
        phase(1,"Проверяю хранилище ключей");
        try { vault.preflight(); }
        catch (Exception e) { end(40,"Хранилище Android недоступно или пара уже есть"); return false; }
        if (stopped()) return false;
        Bridge bridge=new Bridge(route.local,route.peer,this);
        try {
            int result=bridge.execute(0,"","",new byte[0]);
            if (result!=0) { end(result,Bridge.error(result)); return false; }
            if (stopped()) return false;
            byte[] bytes=bridge.takeRecord();
            try { vault.save(bytes); }
            catch (Exception e) { end(41,"Не удалось сохранить пару на магнитоле"); return false; }
            finally { if(bytes!=null) Arrays.fill(bytes,(byte)0); }
        } finally { bridge.clear(); }
        ui.code(this,"");
        phase(1,"Пара сохранена • ищу службу iPhone");
        return true;
    }
    @Override public void run() {
        WifiManager.MulticastLock lock=null;
        try {
            if (stopped()) return;
            try {
                lock=wifi.createMulticastLock("NatroLab");
                lock.setReferenceCounted(false);
                lock.acquire();
            } catch (RuntimeException failure) {
                phase(1,"Android ограничил multicast • пробую прямой ответ");
            }
            if (enroll && !enroll()) return;
            if (stopped()) return;
            phase(1,"Ищу Remote Pairing • до 12 с");
            Bonjour dns=route.discover(this::stopped);
            if (stopped()) return;
            int port=dns.remotePort();
            if (port<0) { end(42,"Несколько ответов • адрес службы не выбран"); return; }
            if (port==0) {
                end(43,dns.remoteSeen() ? "Есть объявление, нет порта Remote Pairing"
                    : dns.lockdownSeen() ? "Видна только служба Wi-Fi Sync"
                    : "Нет ответа Bonjour от выбранного адреса");
                return;
            }
            phase(1,"Remote Pairing • порт "+port+(dns.lockdownSeen() ? "  +  Wi-Fi Sync" : ""));
            if (!vault.exists()) { end(44,"Служба найдена • создайте пару"); return; }
            if (dns.remoteIdentifier().isEmpty() || dns.remoteAuthTag().isEmpty()) {
                end(45,"Служба без однозначной метки пары"); return;
            }
            phase(2,"Проверяю метку службы");
            byte[] bytes;
            try { bytes=vault.read(); }
            catch (Exception e) { end(46,"Не удалось открыть запись пары"); return; }
            Bridge bridge=new Bridge(route.local,route.peer,this,trial);
            bridge.all=all;
            try {
                if(trial!=null && !routeValid()) { end(98,Bridge.error(98)); return; }
                int result=bridge.execute(port,dns.remoteIdentifier(),dns.remoteAuthTag(),bytes);
                if (result!=0) {
                    if (trial!=null && result==55) end(result,trial.error());
                    else end(result,Bridge.error(result));
                    return;
                }
                if (!stopped()) {
                    if(trial!=null) { end(55,trial.error()); return; }
                    if(all) {
                        batchInventory=bridge.batchInventory();
                        phase(3,batchInventory.complete?"Список приложений проверен":"Не все данные доступны");
                        end(batchInventory.complete?0:37,batchInventory.display());
                        return;
                    }
                    inventory=bridge.inventory();
                    phase(3,inventory.logLine());
                    end(inventory.result(),inventory.display());
                }
            } finally { Arrays.fill(bytes,(byte)0); bridge.clear(); }
        } catch (IOException e) { end(47,"Ошибка обмена mDNS по Wi-Fi"); }
        catch (LinkageError e) { end(48,"Модуль связи ARM64 недоступен"); }
        catch (RuntimeException e) { end(49,"Проверка прервана • внутренняя ошибка"); }
        finally {
            if (lock!=null && lock.isHeld()) {
                try { lock.release(); } catch (RuntimeException ignored) { }
            }
        }
    }
}
