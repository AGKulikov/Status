package ru.natro.renewallab;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.wifi.WifiManager;
import android.os.*;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;

/** Visible-only lab. No receiver on boot and no background sign-in, sync or writes to iOS profiles. */
public final class Lab extends Activity implements Attempt.Ui {
    private static final int BG=0xff09121f, CARD=0xff102137, SUB=0xff1a304a,
        LIGHT=0xfff2f8ff, DIM=0xffadbed4, MINT=0xff68e3cb, BLUE=0xff93c7ff, AMBER=0xffffcf87;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor(
        r -> new Thread(null,r,"RenewalLab",8L*1024*1024));
    private final Session sessions=new Session();
    private final Deque<String> events=new ArrayDeque<>();
    private Vault vault;
    private WifiManager wifi;
    private ConnectivityManager cm;
    private WifiRoute route;
    private String target="";
    private String wifiKey=""; // OS route including the original gateway, before a manual override.
    private AlertDialog pending;
    private float scale;
    private boolean visible;
    private Attempt running;
    private int stage;
    private TextView state,summary,message,pair,run,mode;
    private final TextView[] values=new TextView[4];
    private final TextView[] numbers=new TextView[4];

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        vault=new Vault(this);
        cm=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
        wifi=(WifiManager)getApplicationContext().getSystemService(WIFI_SERVICE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().setNavigationBarColor(BG);
        android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
        scale=Math.max(.35f,Math.min(dm.widthPixels/1640f,dm.heightPixels/690f));
        makeUi();
        idle();
    }
    private int px(int v) { return Math.round(v*scale); }
    private GradientDrawable round(int color,int radius) {
        GradientDrawable g=new GradientDrawable();
        g.setColor(color); g.setCornerRadius(px(radius)); return g;
    }
    private LinearLayout box(boolean horiz, int background, int pad) {
        LinearLayout v=new LinearLayout(this);
        v.setOrientation(horiz?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        v.setGravity(Gravity.CENTER_VERTICAL);
        if (background!=0) v.setBackground(round(background,24));
        int n=px(pad); v.setPadding(n,n,n,n);
        return v;
    }
    private TextView text(String s, int size, int color, boolean bold) {
        TextView v=new TextView(this);
        v.setText(s); v.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(size));
        v.setTextColor(color); v.setGravity(Gravity.CENTER_VERTICAL);
        v.setIncludeFontPadding(false);
        if (bold) v.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        return v;
    }
    private void add(LinearLayout parent, View v, int w,int h,int margin,float weight) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w>0?px(w):w,h>0?px(h):h,weight);
        if (parent.getOrientation()==LinearLayout.HORIZONTAL) p.leftMargin=px(margin);
        else p.topMargin=px(margin);
        parent.addView(v,p);
    }
    private TextView button(String s, int bg, View.OnClickListener click) {
        TextView v=text(s,26,bg==MINT?BG:LIGHT,true);
        v.setGravity(Gravity.CENTER); v.setFocusable(true); v.setOnClickListener(click);
        v.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x3cffffff),round(bg,18),null));
        return v;
    }
    private void makeUi() {
        LinearLayout screen=box(false,BG,28);
        screen.setBackgroundColor(BG);
        LinearLayout head=box(true,0,0);
        ImageView icon=new ImageView(this);
        icon.setImageResource(getResources().getIdentifier("renewal","drawable",getPackageName()));
        add(head,icon,62,62,0,0);
        add(head,text("Natro  /  Renewal Lab",36,LIGHT,true),0,-1,17,1);
        add(head,text("0.1.1    •    ТОЛЬКО ЧТЕНИЕ",21,MINT,true),-2,-1,10,0);
        mode=button("Режим модема",SUB,v -> networkDialog());
        add(head,mode,245,62,36,0);
        add(head,button("Журнал",SUB,v -> logDialog()),156,62,14,0);
        add(screen,head,-1,68,0,0);
        LinearLayout body=box(true,0,0);
        LinearLayout steps=box(false,CARD,24);
        String[] names={"Сеть Wi-Fi","Обнаружение","Доверие и туннель","Профили Natro"};
        for (int i=0;i<4;i++) {
            LinearLayout row=box(true,0,0);
            numbers[i]=text("0"+(i+1),25,BLUE,true);
            numbers[i].setGravity(Gravity.CENTER);
            numbers[i].setBackground(round(SUB,18));
            add(row,numbers[i],64,64,0,0);
            LinearLayout details=box(false,0,0);
            add(details,text(names[i],27,LIGHT,true),-1,35,0,0);
            values[i]=text("Ожидание",23,DIM,false);
            add(details,values[i],-1,-2,4,0);
            add(row,details,0,-1,20,1);
            add(steps,row,-1,0,0,1);
            if (i!=3) { View line=new View(this); line.setBackgroundColor(SUB); add(steps,line,-1,1,0,0); }
        }
        add(body,steps,0,-1,0,1.02f);
        LinearLayout result=box(false,CARD,29);
        state=text("ПРОВЕРКА",21,BLUE,true);
        add(result,state,-1,34,0,0);
        summary=text("",38,LIGHT,true);
        add(result,summary,-1,-2,10,0);
        ScrollView scroll=new ScrollView(this);
        message=text("",26,DIM,false);
        message.setLineSpacing(px(5),1);
        scroll.addView(message);
        add(result,scroll,-1,0,15,1);
        LinearLayout actions=box(true,0,0);
        pair=button("Создать пару",SUB,v -> pairing());
        run=button("Проверить",MINT,v -> { if(running==null) begin(false,"ручная"); else cancel("Остановлено", false); });
        add(actions,pair,0,-1,0,1); add(actions,run,0,-1,14,1);
        add(result,actions,-1,79,16,0);
        add(body,result,0,-1,22,1);
        add(screen,body,-1,0,22,1);
        add(screen,text("Проверяйте на стоянке.  Автопроверка работает, пока открыт этот экран.  Сроки приложений не меняются.",22,DIM,false),-1,39,12,0);
        setContentView(screen);
    }
    private void status(String badge,String title,String body,int color) {
        state.setText(badge); state.setTextColor(color);
        summary.setText(title); summary.setTextColor(LIGHT);
        message.setText(body);
        ((ScrollView)message.getParent()).scrollTo(0,0);
    }
    private void buttons() {
        boolean active=running!=null;
        pair.setText(vault.exists()?"Забыть пару":"Создать пару");
        run.setText(active?"Остановить":"Проверить");
        // Pairing can supersede the first automatic discovery.
        boolean allow=!active || (stage==1 && !vault.exists() && !enrolling);
        pair.setEnabled(allow); pair.setAlpha(allow?1f:.48f);
        mode.setEnabled(!active || !enrolling);
        mode.setText(target.isEmpty()?"Режим модема":"Общая сеть");
    }
    private boolean enrolling;
    private void resetRows() {
        for (int i=0;i<4;i++) {
            numbers[i].setTextColor(DIM);
            values[i].setText(i==0?"Жду адрес и шлюз":i==2 && vault.exists()?"Пара сохранена на магнитоле":"Ещё не проверено");
            values[i].setTextColor(DIM);
        }
        if (route!=null) row(0,target.isEmpty()?"Wi-Fi подключён • адрес шлюза получен":"Wi-Fi подключён • адрес выбран вручную",MINT);
    }
    private void row(int n,String label,int color) {
        values[n].setText(label); values[n].setTextColor(color); numbers[n].setTextColor(color);
    }
    private void idle() {
        resetRows(); buttons();
        if (route==null) status("НЕТ СЕТИ","Подключите магнитолу",
            "Включите на iPhone режим модема и подключите магнитолу к его Wi-Fi. Нужен частный адрес IPv4 и шлюз.",AMBER);
        else status("WI-FI ПОДКЛЮЧЁН","Готово к проверке",
            "Для первой связи нажмите «Создать пару». На iPhone откройте настройки режима разработчика. Для повторной проверки нажмите «Проверить».",BLUE);
    }
    private void log(String text) {
        if (events.size()>=100) events.removeFirst();
        events.addLast(new SimpleDateFormat("HH:mm:ss",Locale.ROOT).format(new Date())+"   "+text);
    }
    private void flag(boolean secure) {
        if (secure) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        else {
            if (summary.getText().toString().matches("[0-9]{6}")) summary.setText("");
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
    }
    private void dismissPending() {
        AlertDialog previous=pending;
        pending=null;
        if (previous!=null) previous.dismiss();
    }
    private void present(AlertDialog dialog) {
        dismissPending();
        pending=dialog;
        dialog.setOnDismissListener(d -> { if (pending==d) pending=null; });
        dialog.show();
    }
    private String routeKey() { return route==null?"":route.key(); }
    private void observeRoute() {
        sessions.observe(route==null?null:route.key(),route==null?null:route.group(),SystemClock.elapsedRealtime());
    }
    /** Called on the main thread, including at action and callback boundaries between timer ticks. */
    private boolean refreshRoute() {
        WifiRoute next=WifiRoute.find(cm);
        String key=next==null?"":next.key();
        boolean changed=!wifiKey.equals(key);
        if (changed) {
            dismissPending();
            cancel("Сеть сменилась", true);
            target="";
            route=next;
            wifiKey=key;
            log(route==null?"Wi-Fi отключён":"Получен маршрут Wi-Fi");
            idle();
        }
        observeRoute();
        return changed;
    }
    private boolean currentDialog(DialogInterface dialog,String expected) {
        return visible && pending==dialog && !refreshRoute() && expected.equals(routeKey());
    }
    private boolean currentAttempt(Attempt owner) {
        return visible && running==owner && !refreshRoute();
    }
    private final Runnable watch=new Runnable() {
        public void run() {
            if (!visible) return;
            refreshRoute();
            if (pending==null && running==null && sessions.due(SystemClock.elapsedRealtime()))
                begin(false,"авто");
            handler.postDelayed(this,1000);
        }
    };
    @Override protected void onStart() { super.onStart(); visible=true; watch.run(); }
    @Override protected void onStop() {
        visible=false; handler.removeCallbacks(watch);
        dismissPending();
        cancel("Экран закрыт",true); super.onStop();
    }
    @Override protected void onDestroy() { worker.shutdownNow(); super.onDestroy(); }
    private void release() {
        running=null; enrolling=false;
        flag(false);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        buttons();
    }
    private void cancel(String reason,boolean interrupted) {
        if (running==null) return;
        if (interrupted) sessions.interrupted();
        else sessions.handled(SystemClock.elapsedRealtime());
        running.stop(); release(); log(reason);
        status("ОСТАНОВЛЕНО",reason,"При необходимости повторите проверку.",AMBER);
        row(stage,"Прервано",AMBER);
    }
    private void begin(boolean enroll,String reason) {
        if (!visible || running!=null || refreshRoute()) return;
        if (route==null) { idle(); return; }
        resetRows(); enrolling=enroll; stage=1;
        running=new Attempt(wifi,route,vault,this,enroll);
        log((enroll?"Сопряжение":"Проверка")+" • "+reason+" • "+(target.isEmpty()?"шлюз":"общая сеть"));
        buttons();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (enroll) {
            flag(true);
            status("СОПРЯЖЕНИЕ","Выберите Natro Lab",
                "На разблокированном iPhone откройте Настройки → Конфиденциальность и безопасность → Режим разработчика. Выберите Natro Lab. Здесь появится код.",BLUE);
        } else status("ДИАГНОСТИКА","Проверяю соединение",
                vault.exists()?"Сверю метку пары и запрошу список профилей iPhone.":"Ищу службу iPhone. Для чтения профилей сначала создайте пару с Natro Lab.",BLUE);
        worker.execute(running);
    }
    @Override public void show(Attempt owner,int index,String value) {
        handler.post(() -> {
            if (!currentAttempt(owner)) return;
            if (index>stage) numbers[stage].setTextColor(MINT);
            stage=index; row(stage,value,BLUE); log(value);

        });
    }
    @Override public void code(Attempt owner,String pin) {
        handler.post(() -> {
            if (!currentAttempt(owner)) return;
            if (pin.isEmpty()) {
                flag(false); enrolling=false; buttons();
                status("СОПРЯЖЕНИЕ ЗАВЕРШЕНО","Проверяю новую пару",
                    "Жду объявление iPhone и доступ к его профилям.",MINT);
                return;
            }
            status("КОД СОПРЯЖЕНИЯ",pin,"Введите эти шесть цифр только на своём iPhone. Код действует в текущей попытке.",MINT);
            summary.setTextColor(MINT); log("Запрошено подтверждение на iPhone");
        });
    }
    @Override public void finish(Attempt owner,int result,String detail) {
        handler.post(() -> {
            if (!currentAttempt(owner)) return;
            long now=SystemClock.elapsedRealtime();
            long time=(now-owner.since)/1000;
            sessions.handled(now);
            release();
            String logged=result==0?"получен ответ CopyAll":result==36?"ошибка разбора списка профилей":detail;
            log("Итог "+result+" • "+time+" с • "+logged);
            if (result==0) {
                row(3,"Список профилей получен",MINT);
                status("ОТВЕТ IPHONE   /   "+time+" С","Сроки из профилей",detail+
                    "\n\nДата в профиле не подтверждает запуск приложения после продления.",MINT);
            } else if (result==36) {
                row(3,"Список разобран не полностью",AMBER);
                status("ШАГ 04   /   КОД 36   /   "+time+" С","Ошибка разбора профилей",
                    detail+"\n\nНе все даты удалось проверить. Повторите проверку и сохраните журнал.",AMBER);
            } else {
                row(stage,detail,AMBER);
                String hint;
                if (result==97 && !vault.exists()) hint="Нет завершённого сопряжения. Если Natro Lab не виден, подключите оба устройства к общей сети Wi-Fi и укажите адрес iPhone через «Режим модема».";
                else if (result==40 || result==41 || result==48 || result==14) hint="Сохраните журнал. Эта попытка не подтвердила доступ к профилям.";
                else if (!vault.exists()) hint="Нажмите «Создать пару». До первого сопряжения iPhone может не объявлять службу.";
                else if (result==43 || result==45 || result==97)
                    hint="Разблокируйте iPhone и повторите. Если ответа нет, проверьте в общей сети Wi-Fi. Отсутствие ответа в режиме модема не исключает работу в другой сети.";
                else hint="Оставьте iPhone разблокированным и повторите проверку. Подробности доступны в журнале.";
                status("ШАГ 0"+(stage+1)+"   /   КОД "+result+"   /   "+time+" С",detail,hint,AMBER);
            }
        });
    }
    private void pairing() {
        if (!visible || refreshRoute()) return;
        cancel("Переход к сопряжению",false);
        boolean forget=vault.exists();
        if (!forget && route==null) { idle(); return; }
        String offered=routeKey();
        sessions.suppressCurrent();
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(forget?"Забыть пару Natro Lab?":"Создать пару с iPhone?")
            .setMessage(forget?"Магнитола удалит только свою запись Natro Lab. Доверие на iPhone этим действием не отзывается. Связь Helper и SideStore не меняется.":
                "Подтверждение на iPhone даст магнитоле права доверенного компьютера разработчика. Используйте только свою магнитолу и свою сеть. Запись пары будет зашифрована на магнитоле. Эта версия запрашивает профили только для чтения.")
            .setNegativeButton("Отмена",null)
            .setPositiveButton(forget?"Забыть":"Начать",(d,w) -> {
                if (!currentDialog(d,offered)) return;
                if (!forget) begin(true,"по запросу");
                else {
                    try { vault.forget(); log("Локальная запись удалена"); idle(); }
                    catch (Exception e) { status("ХРАНИЛИЩЕ","Ошибка удаления","Проверьте хранилище Android.",AMBER); }
                }
            }).create();
        present(dialog);
    }
    private void networkDialog() {
        if (!visible) return;
        refreshRoute();
        cancel("Выбор сети",false);
        String offered=routeKey();
        sessions.suppressCurrent();
        final EditText address=new EditText(this);
        address.setHint("IPv4 iPhone в общей сети");
        address.setText(target);
        address.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789."));
        address.setSingleLine();
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Как подключён iPhone?")
            .setMessage("В режиме модема используется шлюз Wi-Fi. Для проверки через общий роутер введите адрес iPhone из настроек Wi-Fi. Он должен быть в той же подсети.")
            .setView(address).setNegativeButton("Отмена",null)
            .setNeutralButton("Режим модема",(d,w)-> { if (currentDialog(d,offered)) select(""); })
            .setPositiveButton("Общая сеть",null).create();
        present(dialog);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (!currentDialog(dialog,offered)) return;
            String ip=address.getText().toString().trim();
            if (!ip.isEmpty() && select(ip)) dialog.dismiss();
            else address.setError("Нужен адрес iPhone в текущей сети Wi-Fi");
        });
    }
    private boolean select(String value) {
        WifiRoute now=WifiRoute.find(cm);
        if (now==null || !wifiKey.equals(now.key())) return false;
        try { now=now.withTarget(value); }
        catch (IOException e) { return false; }
        route=now; target=value; idle();
        observeRoute();
        begin(false,"после выбора сети"); return true;
    }
    private void logDialog() {
        StringBuilder data=new StringBuilder("Natro Renewal Lab 0.1.1 • API "+Build.VERSION.SDK_INT+"\n");
        for (String event:events) data.append("\n").append(event);
        final String text=data.toString();
        new AlertDialog.Builder(this).setTitle("Журнал текущего запуска")
            .setMessage(text).setPositiveButton("Закрыть",null)
            .setNeutralButton("Скопировать",(d,w)->{
                ClipboardManager c=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                if (c!=null) c.setPrimaryClip(ClipData.newPlainText("Natro Lab",text));
                Toast.makeText(this,"Журнал скопирован",Toast.LENGTH_SHORT).show();
            }).show();
    }
}
