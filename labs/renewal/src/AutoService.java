package ru.natro.renewallab;

import android.app.*;
import android.content.*;
import android.net.ConnectivityManager;
import android.net.wifi.WifiManager;
import android.os.*;
import java.io.IOException;
import java.util.concurrent.*;

/** One foreground observer per process. Only the authenticated hotspot gateway
 * is eligible. The Activity may disappear without cancelling an opted-in visit. */
public final class AutoService extends Service {
    private static final String CHANNEL="renewal";
    private static final int NOTICE=44;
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
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Session sessions=new Session();
    private ConnectivityManager cm;
    private WifiManager wifi;
    private Vault vault;
    private volatile Visit visit;
    private volatile boolean stopped;
    private boolean started;

    static boolean enabled(Vault vault) throws Exception {
        Cycle cycle=Cycle.decode(vault.cycle());
        return cycle!=null && cycle.enabled;
    }
    static void start(Context c) {
        c.startForegroundService(new Intent(c,AutoService.class));
    }
    public static final class Boot extends BroadcastReceiver {
        @Override public void onReceive(Context c,Intent intent) {
            if(intent==null || !(Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction()) ||
                     Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction()))) return;
            try { if(enabled(new Vault(c))) start(c); }
            catch(Exception e) { last="Фоновый запуск не удался. Откройте Lab."; }
        }
    }
    @Override public IBinder onBind(Intent intent) { return null; }
    @Override public void onCreate() {
        super.onCreate();
        vault=new Vault(this);
        cm=getSystemService(ConnectivityManager.class);
        wifi=(WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);
        NotificationManager manager=getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL,"Профиль Natro Test",
            NotificationManager.IMPORTANCE_LOW));
        PendingIntent show=PendingIntent.getActivity(this,0,new Intent(this,Lab.class),PendingIntent.FLAG_IMMUTABLE);
        startForeground(NOTICE,new Notification.Builder(this,CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_sync).setContentTitle("Natro Test • авторежим")
            .setContentText("Проверка при подключении к iPhone. Отключить в Lab.")
            .setContentIntent(show).setOngoing(true).build());
    }
    @Override public int onStartCommand(Intent intent,int flags,int id) {
        try {
            if(enabled(vault)) {
                if(!started) {
                    started=alive=true;
                    last="Жду подключение к точке доступа доверенного iPhone.";
                    handler.post(watch);
                }
                return START_STICKY;
            }
        } catch(Exception ex) { last="Запись согласия недоступна. Откройте Lab."; }
        halt();
        stopSelf();
        return START_NOT_STICKY;
    }
    private void halt() {
        stopped=true;
        alive=false;
        handler.removeCallbacks(watch);
        if(visit!=null) visit.cancel();
        visit=null;
    }
    @Override public void onDestroy() {
        halt();
        stopForeground(true);
        super.onDestroy();
    }
    private final Runnable watch=new Runnable() {
        @Override public void run() {
            if(stopped) return;
            WifiRoute route=WifiRoute.find(cm);
            long now=SystemClock.elapsedRealtime();
            sessions.observe(route==null?null:route.key(),route==null?null:route.group(),now);
            if(visit!=null && (route==null || !route.key().equals(visit.key))) {
                if(!visit.startedSource) sessions.interrupted();
                visit.cancel();
                last="Сеть сменилась. При следующем подключении сначала проверю запись.";
                visit=null;
            }
            if(route!=null && visit==null && sessions.due(now)) {
                sessions.handled(now);
                visit=new Visit(route);
                visit.task=queue.submit(visit);
            }
            handler.postDelayed(this,1000);
        }
    };
    private final class Visit implements Runnable,Attempt.Ui,Cycle.Link {
        final WifiRoute route;
        final String key;
        volatile Attempt live;
        volatile boolean cancelled,startedSource;
        Future<?> task;
        int result;
        Visit(WifiRoute r) { route=r; key=r.key(); }
        void cancel() {
            cancelled=true;
            Attempt a=live;
            if(a!=null) a.stop();
            if(task!=null) task.cancel(true);
        }
        public boolean current() {
            if(stopped || cancelled || visit!=this) return false;
            WifiRoute now=WifiRoute.find(cm);
            return now!=null && now.key().equals(key);
        }
        public void report(String safe) { if(current()) last=safe; }
        @Override public void run() {
            try {
                if(current()) { event("Проверка при подключении"); Cycle.run(vault,this); }
            }
            finally { handler.post(()->{ if(visit==this) visit=null; }); }
        }
        private Attempt attempt(Trial trial,boolean apply) {
            Attempt a=new Attempt(wifi,route,vault,this,false);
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
            startedSource=true;
            event(c.host.isEmpty()?"Проверяю локальный обмен":"Запрос к личному серверу");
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
}
