package ru.natro.renewallab;

import android.app.*;
import android.content.*;
import android.net.ConnectivityManager;
import android.net.wifi.WifiManager;
import android.os.*;
import java.io.IOException;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** One foreground observer per process. Only the authenticated hotspot gateway
 * is eligible. The Activity may disappear without cancelling an opted-in visit. */
public final class AutoService extends Service {
    // A process-local fence. Service mode restarts :renewal in a fresh
    // process only after the owner has explicitly resumed Natro.
    private static volatile boolean suspending;
    private static AutoService running;
    public static void suspendForServiceMode(Consumer<Boolean> done) {
        suspending = true;
        if (running != null) running.halt();
        new Thread(() -> {
            Vault.awaitActiveWrite();
            done.accept(true);
        }, "renewal-service-drain").start();
    }

    private static final String CHANNEL="renewal";
    private static final int NOTICE=0x524e57;
    private static final ExecutorService queue=Executors.newSingleThreadExecutor(
        r -> new Thread(null,r,"NatroVisit",8L*1024*1024));
    static volatile String last="";
    // Keep only coarse codes in memory, including while the Activity is hidden.
    private static final java.util.ArrayDeque<String> events=new java.util.ArrayDeque<>();
    private static synchronized void event(String msg) {
        if(events.size()>=36) events.removeFirst();
        String time=new java.text.SimpleDateFormat("HH:mm:ss",java.util.Locale.ROOT).format(new java.util.Date());
        events.addLast(time+"   Авто   "+msg);
    }
    static synchronized String journal() {
        return events.isEmpty()?"":"\n\nФоновая служба • этот запуск\n"+String.join("\n",events);
    }
    static volatile boolean alive;
    static volatile boolean needsLogin;
    private static final int LOGIN_NOTICE=NOTICE+1;
    static void clearLoginReminder(Context context) {
        needsLogin=false;
        try { context.getSystemService(NotificationManager.class).cancel(LOGIN_NOTICE); }
        catch(RuntimeException ignored) { }
    }
    private void rejectedLogin() {
        // Runs on the main thread after atomic revocation. A replacement login
        // may have won the race before this callback ran.
        try { if(stopped || enabled(vault)) return; }
        catch(Exception unreadable) { return; }
        needsLogin=true;
        last="Повторите вход в Apple через «Продлить все» или через «Авто» для Natro Test.";
        event("Авто отключено • требуется вход в Apple");
        try {
            PendingIntent open=PendingIntent.getActivity(this,1,new Intent(this,Lab.class)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE);
            getSystemService(NotificationManager.class).notify(LOGIN_NOTICE,new Notification.Builder(this,CHANNEL)
                .setSmallIcon(android.R.drawable.stat_notify_error).setAutoCancel(true)
                .setContentTitle("Автопродление приостановлено").setContentText("На стоянке откройте Natro и повторите вход в Apple.")
                .setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(open).build());
        } catch(RuntimeException ignored) { }
        halt();
        stopSelf();
    }
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Session sessions=new Session();
    private ConnectivityManager cm;
    private WifiManager wifi;
    private Vault vault;
    private volatile Visit visit;
    private RetryScope pendingRetry;
    private volatile boolean stopped;
    private boolean started;

    private static final String NOW="ru.natro.renewallab.REFRESH_NOW";
    private long lastManual=-1;
    static void refreshNow(Context context) {
        if (!suspending) context.startForegroundService(new Intent(context,AutoService.class).setAction(NOW));
    }
    static boolean enabled(Vault vault) throws Exception {
        BatchState all=vault.batch();
        if(all!=null && all.enabled) return true;
        Cycle cycle=Cycle.decode(vault.cycle());
        return cycle!=null && cycle.enabled;
    }
    static void start(Context c) {
        if (!suspending) c.startForegroundService(new Intent(c,AutoService.class));
    }
    public static final class Boot extends BroadcastReceiver {
        static final String WAKE="ru.natro.renewallab.RESUME_IF_ENABLED";
        private static boolean unlocked(Context c) {
            UserManager users=c.getSystemService(UserManager.class);
            return users!=null && users.isUserUnlocked();
        }
        // Called only on the application's existing boot worker. Never open the
        // keystore here or forward extras from a system/vendor broadcast.
        public static void forward(Context c,String action) {
            if(!Intent.ACTION_BOOT_COMPLETED.equals(action) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)
                    && !Intent.ACTION_USER_UNLOCKED.equals(action)
                    && !"android.intent.action.QUICKBOOT_POWERON".equals(action)) return;
            resumeIfEnabled(c);
        }
        /** Called on a worker after normal startup or explicit exit from service mode. */
        public static void resumeIfEnabled(Context c) {
            try {
                if(unlocked(c) && new Vault(c).exists())
                    c.sendBroadcast(new Intent(c,Boot.class).setAction(WAKE));
            } catch(RuntimeException unavailable) {
                // Optional renewal startup must never abort the normal boot lane.
                android.util.Log.w("NatroRenewal","Не удалось запланировать фоновую проверку");
            }
        }
        @Override public void onReceive(Context c,Intent intent) {
            if(suspending || intent==null || !WAKE.equals(intent.getAction())) return;
            try { if(!alive && unlocked(c) && enabled(new Vault(c))) start(c); }
            catch(Exception e) { last="Фоновый запуск не удался. Откройте автопродление."; }
        }
    }
    @Override public IBinder onBind(Intent intent) { return null; }
    @Override public void onCreate() {
        super.onCreate();
        if (suspending) { stopSelf(); return; }
        running = this;
        vault=new Vault(this);
        cm=getSystemService(ConnectivityManager.class);
        wifi=(WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);
        NotificationManager manager=getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,"Профили iPhone",
            NotificationManager.IMPORTANCE_LOW));
        PendingIntent show=PendingIntent.getActivity(this,0,new Intent(this,Lab.class),PendingIntent.FLAG_IMMUTABLE);
        startForeground(NOTICE,new Notification.Builder(this,CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_sync).setContentTitle("Автопродление на iPhone")
            .setContentText("Проверка при подключении к iPhone. Отключить в Natro.")
            .setContentIntent(show).setOngoing(true).build());
    }
    @Override public int onStartCommand(Intent intent,int flags,int id) {
        if (suspending) { stopSelf(); return START_NOT_STICKY; }
        try {
            if(enabled(vault)) {
                clearLoginReminder(this);
                if(!started) {
                    stopped=false;
                    started=alive=true;
                    last="Жду подключение к точке доступа доверенного iPhone.";
                    handler.post(watch);
                }
                if(intent!=null && NOW.equals(intent.getAction()) && visit==null) {
                    long now=SystemClock.elapsedRealtime();
                    BatchState state=vault.batch();
                    if(state!=null && state.enabled && (lastManual<0 || now-lastManual>=10000)) {
                        lastManual=now;
                        sessions.interrupted();
                        pendingRetry=null;
                        last="Жду устойчивое подключение к iPhone.";
                        event("Ручная проверка всех профилей");
                    }
                }
                return START_STICKY;
            }
        } catch(Exception ex) { last="Запись согласия недоступна. Откройте автопродление."; }
        halt();
        stopSelf();
        return START_NOT_STICKY;
    }
    private void halt() {
        stopped=true;
        started=false;
        alive=false;
        handler.removeCallbacks(watch);
        sessions.interrupted();
        pendingRetry=null;
        if(visit!=null) visit.cancel();
        visit=null;
    }
    @Override public void onDestroy() {
        if (running == this) running = null;
        halt();
        stopForeground(true);
        super.onDestroy();
    }
    private static long sleepTime() {
        return Math.max(0,SystemClock.elapsedRealtime()-SystemClock.uptimeMillis());
    }
    private final Runnable watch=new Runnable() {
        @Override public void run() {
            if(stopped) return;
            if(sessions.resumed(sleepTime())) {
                if(visit!=null) {
                    if(visit.startedSource) sessions.requireReadBack(visit.route.group());
                    visit.cancel();
                    visit=null;
                }
                event("После сна • жду устойчивый маршрут Wi-Fi");
                last="После сна сначала проверю профиль на iPhone.";
            }
            WifiRoute route=WifiRoute.find(cm);
            long now=SystemClock.elapsedRealtime();
            sessions.observe(route==null?null:route.key(),route==null?null:route.group(),now);
            if(pendingRetry!=null && !sessions.retryPending()) {
                pendingRetry=null;
                if(route==null) last="Сеть отключена. Жду подключения к iPhone.";
            }
            if(visit!=null && (route==null || !route.key().equals(visit.key))) {
                if(!visit.startedSource || visit.retry!=null) sessions.interrupted();
                visit.cancel();
                last="Сеть сменилась. При следующем подключении сначала проверю запись.";
                visit=null;
            }
            if(route!=null && visit==null && sessions.due(now)) {
                sessions.handled(now);
                visit=new Visit(route,pendingRetry);
                pendingRetry=null;
                visit.task=queue.submit(visit);
            }
            handler.postDelayed(this,1000);
        }
    };
    // Transferred between the single worker and main handler only at completion
    // and dispatch. Never retain profile bytes, a portal session or a live link.
    private static final class RetryScope {
        final BatchState grant;
        final java.util.Set<String> renewed=new java.util.HashSet<>();
        boolean requested;
        RetryScope(BatchState grant) { this.grant=grant; }
    }
    private final class Visit implements Runnable,Attempt.Ui,Cycle.Link {
        final WifiRoute route;
        final String key;
        final long sleepAtStart=sleepTime();
        final boolean readOnly;
        volatile Attempt live;
        volatile boolean cancelled,startedSource;
        Future<?> task;
        int result;
        volatile RetryScope retry;
        Visit(WifiRoute r,RetryScope retry) {
            route=r; key=r.key(); readOnly=sessions.readBackOnly(r.group());
            this.retry=retry;
        }
        private boolean slept() { return Session.deepSleep(sleepAtStart,sleepTime()); }
        void cancel() {
            cancelled=true;
            Attempt a=live;
            if(a!=null) a.stop();
            if(task!=null) task.cancel(true);
        }
        public boolean current() {
            if(suspending || stopped || cancelled || visit!=this || slept()) return false;
            WifiRoute now=WifiRoute.find(cm);
            return now!=null && now.key().equals(key);
        }
        @Override public void loginRequired() { handler.post(AutoService.this::rejectedLogin); }
        public void report(String safe) { if(current()) last=safe; }
        @Override public void run() {
            try {
                if(current()) {
                    event(retry==null?"Проверка при подключении":"Повтор после временной ошибки");
                    BatchState state=vault.batch();
                    // A delayed attempt must never run under another authorization
                    // or fall back to the single-application mode.
                    if(retry!=null && !retry.grant.sameGrant(state)) return;
                    if(state!=null && state.enabled) {
                        if(retry==null && !readOnly) retry=new RetryScope(state);
                        new BatchPhone(AutoService.this,route,vault,state,null,this::current,this::report,
                            ()->startedSource=true,this::loginRequired,readOnly,retry).run(state.team);
                    } else Cycle.run(vault,this);
                }
            } catch(Exception inaccessible) {
                report("Не удалось прочитать разрешение. Проверьте хранилище на магнитоле.");
            }
            finally {
                // The worker can resume before the main-thread poll. Do not lose
                // an in-flight source request when its completion is dispatched first.
                handler.post(()->{
                    if(visit!=this) return;
                    if(slept()) {
                        if(startedSource) sessions.requireReadBack(route.group());
                    } else if(readOnly) sessions.completedReadBack(route.group());
                    else if(retry!=null && !current()) {
                        // The worker can observe a dropped route before the next watcher tick.
                        sessions.interrupted();
                    } else if(retry!=null && retry.requested) {
                        int delay=sessions.retryLater(key,SystemClock.elapsedRealtime());
                        if(delay>0) {
                            retry.requested=false;
                            pendingRetry=retry;
                            event("Повтор через "+delay+" с");
                            last+="\nПовтор через "+delay+" с, если подключение сохранится.";
                        } else {
                            event("Лимит повторов исчерпан");
                            last+="\nПовторы закончились. Используйте «Продлить сейчас» или подключитесь заново.";
                        }
                    }
                    visit=null;
                });
            }
        }
        private Attempt attempt(Trial trial,boolean apply) {
            Attempt a=new Attempt(wifi,route,vault,this,false);
            a.valid=this::current;
            a.network=cm;
            a.initialKey=key;
            a.trial=trial;
            a.applying=apply;
            result=-1;
            live=a;
            try { if(current()) a.run(); }
            finally { live=null; }
            return a;
        }
        public Inventory read() throws Exception {
            // One bounded retry of discovery only. Never retry a request to
            // the provider or an installation after a communication failure.
            Attempt a=attempt(null,false);
            if((result==43 || result==47) && current()) {
                Thread.sleep(3000);
                a=attempt(null,false);
            }
            return result==0 && current()?a.inventory:null;
        }
        public byte[] obtain(Cycle c,Profiles.Entry last) throws Exception {
            if(!current() || !enabled(vault)) throw new IOException();
            if(readOnly) {
                event("После сна • профиль сверен без повторного запроса");
                throw new Cycle.SourceFailure("Профиль подтверждён до "+Inventory.date(last)+
                    ". После прерванной операции выполнено только чтение.");
            }
            startedSource=true;
            event(c.builtin()?"Запрос профиля Natro Test у Apple":c.host.isEmpty()?"Проверяю локальный обмен":"Запрос к личному серверу");
            try {
                byte[] bytes=obtainOne(c,last);
                event(bytes==null?"Нет более свежего файла":"Получен файл для проверки");
                return bytes;
            } catch(Exception e) {
                event("Источник не вернул профиль");
                throw e;
            }
        }
        private byte[] obtainOne(Cycle c,Profiles.Entry last) throws Exception {
            if(!current() || !enabled(vault)) throw new IOException();
            if(c.builtin()) {
                byte[] auth;
                if(!c.sameGrant(vault)) throw ApplePortal.failure(7);
                try { auth=vault.readPortal(c.token); }
                catch(Exception unavailable) {
                    // Transient Keystore errors are not a rejection by Apple.
                    throw new Cycle.SourceFailure("Не удалось прочитать сеанс. Проверьте хранилище на магнитоле.");
                }
                return ApplePortal.exchange(ApplePortal.NATIVE,last,
                    () -> current() && c.sameGrant(vault),null,null,auth,null);
            }
            if(!c.host.isEmpty()) return ProfileSource.fetch(c.host,c.token);
            if(checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE)!=
                    android.content.pm.PackageManager.PERMISSION_GRANTED) throw new IOException();
            return AutoInbox.pick(Environment.getExternalStorageDirectory(),last);
        }
        public int execute(Trial item,boolean applying) {
            attempt(item,applying);
            return result;
        }
        public void show(Attempt owner,int i,String text) { if(live==owner) report(text); }
        public void code(Attempt owner,String pin) { cancel(); }
        public void finish(Attempt owner,int code,String ignored) { if(live==owner) {
                result=code;
                event((owner.trial==null?"Чтение":owner.applying?"Установка":"Сверка файла")+" • код "+code);
            } }
    }

    static void preview(Context context,String key,String team,byte[] auth,BooleanSupplier valid,
                        Consumer<String> status) {
        try {
            WifiRoute route=WifiRoute.find(context.getSystemService(ConnectivityManager.class));
            if(auth==null || !valid.getAsBoolean() || route==null || !route.key().equals(key)) {
                status.accept("Маршрут изменился. Повторите проверку."); return;
            }
            new BatchPhone(context,route,new Vault(context),null,auth,valid,status,()->{},()->{},false,null).run(team);
        } finally { ApplePortal.wipe(auth); }
    }

    /** All foreground and unattended calls share the same transport and installation checks.
     * An interactive preview holds only an ephemeral session. It has no write-capable Store. */
    private static final class BatchPhone implements Attempt.Ui,Batch.Link {
        final WifiRoute route;
        final Vault vault;
        final BatchState grant;
        final byte[] previewSession;
        final ConnectivityManager cm;
        final WifiManager wifi;
        final BooleanSupplier valid;
        final Consumer<String> status;
        final Runnable started,expired;
        final boolean readback;
        final RetryScope retry;
        final long sleep=sleepTime();
        int result;
        BatchPhone(Context context,WifiRoute route,Vault vault,BatchState grant,byte[] session,
                   BooleanSupplier valid,Consumer<String> status,Runnable started,Runnable expired,boolean readback,
                   RetryScope retry) {
            this.route=route; this.vault=vault; this.grant=grant; this.previewSession=session;
            this.valid=valid; this.status=status; this.started=started; this.expired=expired; this.readback=readback;
            this.retry=retry;
            cm=context.getSystemService(ConnectivityManager.class);
            wifi=(WifiManager)context.getApplicationContext().getSystemService(WIFI_SERVICE);
        }
        void run(String team) { Batch.run(grant==null?null:vault,this,team,grant==null); }
        public boolean current() {
            if(suspending || !valid.getAsBoolean() || Thread.currentThread().isInterrupted() || Session.deepSleep(sleep,sleepTime())) return false;
            WifiRoute live=WifiRoute.find(cm);
            return live!=null && live.key().equals(route.key());
        }
        private boolean authorized() {
            try { return current() && (grant==null ? !enabled(vault) : grant.sameGrant(vault.batch())); }
            catch(Exception unavailable) { return false; }
        }
        public boolean readOnly() { return readback; }
        @Override public void retryLater() {
            if(retry!=null && !readback && grant!=null && authorized()) retry.requested=true;
        }
        @Override public boolean alreadyRenewed(Profiles.Entry installed) {
            return retry!=null && retry.renewed.contains(installed.digest);
        }
        @Override public void renewed(Profiles.Entry installed) {
            if(retry!=null) retry.renewed.add(installed.digest);
        }
        public void report(String safe) { if(current()) status.accept(safe); }
        public void loginRequired() { expired.run(); }
        public void show(Attempt owner,int stage,String text) { }
        public void code(Attempt owner,String pin) { owner.stop(); }
        public void finish(Attempt owner,int code,String ignored) {
            result=code;
            event((owner.trial==null?"Все • чтение":owner.applying?"Все • установка":"Все • проверка")+" • код "+code);
        }
        private Attempt attempt(Trial trial,boolean applying) {
            Attempt a=new Attempt(wifi,route,vault,this,false);
            a.valid=this::current;
            a.network=cm; a.initialKey=route.key();
            a.trial=trial; a.all=true; a.applying=applying;
            result=-1;
            if(authorized() && (!applying || (grant!=null && !readback))) a.run();
            return a;
        }
        public BatchInventory readAll() throws Exception {
            Attempt a=attempt(null,false);
            if((result==43 || result==47) && current()) {
                Thread.sleep(3000);
                a=attempt(null,false);
                if(result==43 || result==47) retryLater();
            }
            return current()?a.batchInventory:null;
        }
        public byte[] request(Profiles.Entry e) throws Exception {
            if(!authorized() || readback) throw ApplePortal.failure(7);
            started.run();
            byte[] session=grant==null?previewSession.clone():vault.batchSession(grant);
            event("Все • запрос профиля у Apple");
            try {
                return ApplePortal.exchangeAll(ApplePortal.NATIVE,e,this::authorized,null,null,session,null);
            } catch(Cycle.SourceFailure failure) {
                event("Все • источник • код "+failure.code);
                throw failure;
            }
        }
        public int execute(Trial trial,boolean applying) {
            if(!trial.all() || readback || (applying && grant==null)) return 55;
            attempt(trial,applying);
            // Only discovery failures that precede any installation handoff.
            if((result==43 || result==47) && !trial.submitted()) retryLater();
            return result;
        }
    }
}
