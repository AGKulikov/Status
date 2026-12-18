package ru.natro.renewallab;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.wifi.WifiManager;
import android.os.*;
import android.text.InputType;
import android.util.TypedValue;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;

/** Manual mode and optional, explicitly scoped background renewal of Natro Test. */
public final class Lab extends Activity implements Attempt.Ui {
    private static final String VERSION="0.4.0";
    private static final int BG=0xff09121f, CARD=0xff102137, SUB=0xff1a304a,
        LIGHT=0xfff2f8ff, DIM=0xffadbed4, MINT=0xff68e3cb, BLUE=0xff93c7ff, AMBER=0xffffcf87;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor(
        r -> new Thread(null,r,"RenewalLab",8L*1024*1024));
    private final Session sessions=new Session();
    // Process memory, main thread only. Never retain a View, a network address,
    // pairing material, profile report or Inventory across Activity instances.
    private static final Deque<String> events=new ArrayDeque<>();
    private static int screenCount;
    private final int screenId=++screenCount;
    private long pausedAt=-1;
    private int attemptNumber;
    private AlertDialog journal;
    private TextView journalText;
    private Inventory previous, fresh;
    private Vault vault;
    private WifiManager wifi;
    private ConnectivityManager cm;
    private WifiRoute route;
    private String target="";
    private String wifiKey=""; // OS route including the original gateway, before a manual override.
    private AlertDialog pending;
    private float scale;
    private boolean visible;
    private static final int PICK_PROFILE=741, READ_PROFILE=742;
    private static final String STORAGE=android.Manifest.permission.READ_EXTERNAL_STORAGE;
    private boolean requestingRead;
    private String fileAnchor, fileRoute;
    private int fileGeneration;
    private boolean importing;
    private Trial review;
    private TextView scope,autoButton,footer;
    private boolean automated, storageFault;
    private String lastEvent;
    private Enable permissionRequest;
    private static final int AUTO_STORAGE=743;
    private Attempt running;
    private int stage;
    private TextView state,summary,message,pair,run,mode,compare;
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
        try { automated=AutoService.enabled(vault); }
        catch(Exception e) { storageFault=true; }
        makeUi();
        idle();
        log(automated?"Новый экран • фоновая служба Natro Test":"Новый экран • автопроверка без записи");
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
        // Leave the ECARX music overlay clear of the title and every touch target.
        screen.setPadding(px(28),px(70),px(28),px(12));
        LinearLayout head=box(true,0,0);
        ImageView icon=new ImageView(this);
        icon.setImageResource(getResources().getIdentifier("renewal","drawable",getPackageName()));
        add(head,icon,62,62,0,0);
        add(head,text("Natro  /  Renewal Lab",36,LIGHT,true),0,-1,17,1);
        scope=text(VERSION+"  •  АВТОЧТЕНИЕ",21,MINT,true);
        add(head,scope,-2,-1,10,0);
        autoButton=button("Авто",SUB,v -> autoMenu());
        add(head,autoButton,208,62,18,0);
        mode=button("Режим модема",SUB,v -> networkDialog());
        add(head,mode,245,62,12,0);
        add(head,button("Журнал",SUB,v -> logDialog()),156,62,14,0);
        add(screen,head,-1,64,0,0);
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
        LinearLayout result=box(false,CARD,24);
        state=text("ПРОВЕРКА",21,BLUE,true);
        add(result,state,-1,34,0,0);
        summary=text("",38,LIGHT,true);
        add(result,summary,-1,-2,6,0);
        ScrollView scroll=new ScrollView(this);
        scroll.setScrollbarFadingEnabled(false);
        scroll.setVerticalScrollBarEnabled(true);
        message=text("",25,LIGHT,false);
        message.setLineSpacing(px(6),1);
        message.setPadding(0,0,px(16),px(4));
        scroll.addView(message);
        add(result,scroll,-1,0,11,1);
        LinearLayout actions=box(true,0,0);
        pair=button("Создать пару",SUB,v -> pairing());
        compare=button("Сверить метку",SUB,v -> compareDialog());
        run=button("Проверить",MINT,null);
        add(actions,pair,0,-1,0,1); add(actions,compare,0,-1,12,1); add(actions,run,0,-1,12,1);
        add(result,actions,-1,74,12,0);
        add(body,result,0,-1,22,1);
        add(screen,body,-1,0,14,1);
        footer=text("",22,DIM,false);
        add(screen,footer,-1,34,7,0);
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
        boolean writing=active && running.applying;
        autoButton.setVisibility(automated?View.GONE:View.VISIBLE);
        autoButton.setEnabled(!active && !importing);
        autoButton.setAlpha(autoButton.isEnabled()?1f:.48f);
        footer.setText(automated?"Только Natro Test. Служба работает при свёрнутом Lab. Управляйте на стоянке.":
                "Проверяйте на стоянке. Автопроверка только читает. Установка профиля требует подтверждения.");
        scope.setText(VERSION+(automated?"  •  АВТО":writing?"  •  УСТАНОВКА":"  •  АВТОЧТЕНИЕ"));
        scope.setTextColor(writing?AMBER:MINT);
        run.setEnabled(!importing && !writing);
        run.setAlpha(run.isEnabled()?1f:.55f);
        compare.setVisibility(!importing && !active && fresh!=null ? View.VISIBLE : View.GONE);
        pair.setText(vault.exists()?"Забыть пару":"Создать пару");
        run.setText(writing?"Установка…":active?"Остановить":"Проверить");
        // Pairing can supersede the first automatic discovery.
        boolean allow=!importing && (!active || (stage==1 && !vault.exists() && !enrolling && running.trial==null));
        pair.setEnabled(allow); pair.setAlpha(allow?1f:.48f);
        mode.setEnabled(!importing && (!active || (!enrolling && running.trial==null)));
        if(automated) {
            mode.setEnabled(false);
            pair.setVisibility(View.GONE);
            compare.setVisibility(View.GONE);
            run.setEnabled(true);
            run.setText("Отключить авто");
            run.setOnClickListener(v -> autoMenu());
        } else {
            pair.setVisibility(View.VISIBLE);
            run.setOnClickListener(v -> { if(running==null) begin(false,"ручная"); else cancel("Остановлено",false); });
        }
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
        fresh=null;
        resetRows(); buttons();
        if(automated) { lastEvent=null; showAuto(); return; }
        if(storageFault) {
            status("ХРАНИЛИЩЕ","Запись согласия недоступна","Установка заблокирована. Проверьте хранилище и пару.",AMBER);
            return;
        }
        if (route==null) status("НЕТ СЕТИ","Подключите магнитолу",
            "Включите на iPhone режим модема и подключите магнитолу к его Wi-Fi. Нужен частный адрес IPv4 и шлюз.",AMBER);
        else status("WI-FI ПОДКЛЮЧЁН","Готово к проверке",
            vault.exists()?"Пара сохранена. Проверка начнётся автоматически при новом подключении. Для повторного чтения нажмите «Проверить».":
            "Для первой связи нажмите «Создать пару». На iPhone откройте настройки режима разработчика.",BLUE);
    }
    private void log(String text) {
        if (events.size()>=100) events.removeFirst();
        events.addLast(new SimpleDateFormat("HH:mm:ss",Locale.ROOT).format(new Date())+"   Э"+screenId+"   "+text);
        if (journalText!=null) refreshJournal(false);
    }
    private void flag(boolean secure) {
        if (secure) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        else {
            if (summary.getText().toString().matches("[0-9]{6}")) summary.setText("");
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
    }
    private void dismissPending() {
        AlertDialog old=pending;
        pending=null;
        if (old!=null) old.dismiss();
    }
    private TextView dialogTitle(String title) {
        TextView heading=text(title,29,LIGHT,true);
        heading.setPadding(px(26),px(20),px(26),px(8));
        heading.setBackgroundColor(CARD);
        return heading;
    }
    private AlertDialog.Builder dialog(String title) {
        return new AlertDialog.Builder(this,android.R.style.Theme_Material_Dialog_Alert)
                .setCustomTitle(dialogTitle(title));
    }
    private void showDialog(AlertDialog dialog,int width) {
        dialog.getWindow().setBackgroundDrawable(round(CARD,22));
        dialog.show();
        dialog.getWindow().setLayout(px(width),WindowManager.LayoutParams.WRAP_CONTENT);
        TextView body=dialog.findViewById(android.R.id.message);
        if (body!=null) {
            body.setTextColor(LIGHT);
            body.setBackgroundColor(CARD);
            body.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(24));
        }
        for (int id:new int[]{AlertDialog.BUTTON_NEUTRAL,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_POSITIVE}) {
            Button control=dialog.getButton(id);
            if (control==null || control.getVisibility()!=View.VISIBLE) continue;
            control.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x3cffffff),round(CARD,14),null));
            control.setTextColor(id==AlertDialog.BUTTON_NEGATIVE?LIGHT:MINT);
            control.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(23));
            control.setMinHeight(px(64));
            control.setPadding(px(22),0,px(22),0);
        }
    }
    private void present(AlertDialog dialog) {
        present(dialog,null);
    }
    private void present(AlertDialog dialog,EditText sensitive) {
        dismissPending();
        pending=dialog;
        dialog.setOnDismissListener(d -> {
            if (sensitive!=null) sensitive.getText().clear();
            if (pending==d) pending=null;
        });
        showDialog(dialog,1000);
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
            boolean replaced=route!=null && next!=null;
            permissionRequest=null;
            dropFile();
            dismissPending();
            cancel("Сеть сменилась", true);
            previous=null;
            target="";
            route=next;
            wifiKey=key;
            if (replaced) log("Маршрут Wi-Fi сменился");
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
            if(automated) showAuto();
            else if (!storageFault && !importing && fileAnchor==null && pending==null && running==null && sessions.due(SystemClock.elapsedRealtime()))
                begin(false,"авто");
            handler.postDelayed(this,1000);
        }
    };
    @Override protected void onStart() {
        super.onStart();
        visible=true;
        if(automated && !AutoService.alive) startAuto();
        if (pausedAt>=0) {
            long seconds=(SystemClock.elapsedRealtime()-pausedAt)/1000;
            log("Возврат через "+seconds+" с • сверяю маршрут");
            pausedAt=-1;
        }
        // The screen does not monitor connectivity while stopped. An unchanged
        // route on return is not proof that Wi-Fi was available the whole time.
        if (!refreshRoute())
            log(route==null?"Нет маршрута Wi-Fi":"Маршрут при возврате прежний");
        handler.postDelayed(watch,1000);
    }
    @Override protected void onPause() {
        if (review!=null || pending instanceof ConsentDialog) { dismissPending(); dropReview(); }
        if (running!=null && running.trial!=null) cancel("Экран неактивен",false);
        super.onPause();
    }
    @Override protected void onStop() {
        visible=false; handler.removeCallbacks(watch);
        if(importing) dropFile();
        dropReview();
        pausedAt=SystemClock.elapsedRealtime();
        log(automated?"Экран скрыт • авторежим включён":"Экран скрыт • наблюдение приостановлено");
        if (journal!=null) journal.dismiss();
        dismissPending();
        previous=null;
        if (running!=null) cancel("Экран закрыт",true);
        else idle();
        super.onStop();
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
        boolean uncertain=running.applying;
        running.stop(); release();
        if(uncertain) log("Попытка установки прервана • итог неизвестен • только чтение при возврате");
        log(reason);
        status("ОСТАНОВЛЕНО",reason,"При необходимости повторите проверку.",AMBER);
        row(stage,"Прервано",AMBER);
    }
    private void begin(boolean enroll,String reason) { begin(enroll,reason,null,false); }
    private void begin(boolean enroll,String reason,Trial trial,boolean applying) {
        if (automated || !visible || importing || running!=null || refreshRoute() || route==null) {
            if(trial!=null) trial.close();
            if (visible && route==null) idle();
            return;
        }
        if (pending!=null && fresh!=null) dismissPending();
        fresh=null;
        if (enroll) previous=null;
        resetRows(); enrolling=enroll; stage=1;
        running=new Attempt(wifi,route,vault,this,enroll);
        if(trial!=null) {
            running.trial=trial;
            running.network=cm;
            running.initialKey=wifiKey;
            running.applying=applying;
            if(applying) {
                Attempt owner=running;
                trial.guard((inv,anchor,next)->!owner.stopped() && owner.routeValid() &&
                    Cycle.manual(vault,inv,anchor,next) && !owner.stopped() && owner.routeValid());
            }
        }
        log((enroll?"Сопряжение":"Проверка")+" • "+reason+" • "+(target.isEmpty()?"шлюз":"общая сеть")+" • №"+(++attemptNumber));
        buttons();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (enroll) {
            flag(true);
            status("СОПРЯЖЕНИЕ","Выберите Natro Lab",
                "На разблокированном iPhone откройте Настройки → Конфиденциальность и безопасность → Режим разработчика. Выберите Natro Lab. Здесь появится код.",BLUE);
        } else if(trial!=null) {
            status(applying?"ОДНА УСТАНОВКА":"БЕЗ ЗАПИСИ",applying?"Установка профиля":"Проверка файла",
                    applying?"Снова проверяю пару, установку и подпись. Оставьте Lab открытым.":
                    "Сверяю файл с профилем на iPhone. До подтверждения запись не выполняется.",BLUE);
        } else status("ДИАГНОСТИКА","Проверяю соединение",
                vault.exists()?"Сверю метку пары и запрошу список профилей iPhone.":"Ищу службу iPhone. Для чтения профилей сначала создайте пару с Natro Lab.",BLUE);
        worker.execute(running);
    }
    @Override public void show(Attempt owner,int index,String value) {
        handler.post(() -> {
            if (!currentAttempt(owner)) return;
            if (index>stage) numbers[stage].setTextColor(MINT);
            stage=index; row(stage,value,BLUE);
            // Phase strings are safe protocol labels. Do not let a malformed
            // future phase expose a PIN, profile tag or UUID in the journal.
            if (value.matches("(?is).*(?:[\r\n]|[0-9]{6}|[0-9a-f]{8}|[0-9a-f]{4}[ -][0-9a-f]{4}[ -][0-9a-f]{4}).*"))
                log("Шаг "+(stage+1));
            else log(value);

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
            String time=String.format(Locale.ROOT,"%.1f",(now-owner.since)/1000d).replace('.',',');
            sessions.handled(now);
            if(owner.trial!=null) {
                finishTrial(owner,result,time);
                return;
            }
            Inventory inventory=owner.inventory;
            String delta=result==0 && previous!=null && inventory!=null?inventory.delta(previous):"";
            previous=result==0?inventory:null;
            fresh=(result==0 || result==37) && inventory!=null && inventory.hasTest()?inventory:null;
            release();
            // Never append the report to process memory, even for partial reads.
            String logged=result==0?"CopyAll и Lookup ответили":result==36?"ошибка разбора списка профилей":
                result==37?"CopyAll получен • Lookup недоступен":"шаг "+(stage+1);
            log("Итог "+result+" • "+time+" с • "+logged+" • №"+attemptNumber);
            if (result==0) {
                row(3,"Список профилей получен",MINT);
                status("ОТВЕТ IPHONE   /   "+time+" С","Natro Test",delta+detail+
                    "\n\nДата в профиле не подтверждает запуск приложения после продления.",MINT);
            } else if (result==37) {
                row(3,"Профили прочитаны • установка не проверена",AMBER);
                status("ПРОФИЛИ ПРОЧИТАНЫ   /   КОД 37   /   "+time+" С","Natro Test",detail,AMBER);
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
        AlertDialog dialog=dialog(forget?"Забыть пару Natro Lab?":"Создать пару с iPhone?")
            .setMessage(forget?"Магнитола удалит только свою запись Natro Lab. Доверие на iPhone этим действием не отзывается. Связь Helper и SideStore не меняется.":
                "Подтверждение на iPhone даст магнитоле права доверенного компьютера разработчика. Используйте только свою магнитолу и свою сеть. Запись пары будет зашифрована на магнитоле. Проверки автоматические. Один профиль Natro Test можно установить вручную.")
            .setNegativeButton("Отмена",null)
            .setPositiveButton(forget?"Забыть":"Начать",(d,w) -> {
                if (!currentDialog(d,offered)) return;
                if (!forget) begin(true,"по запросу");
                else {
                    fresh=previous=null;
                    buttons();
                    try { vault.forget(); storageFault=false; stopService(new Intent(this,AutoService.class)); log("Локальная запись удалена"); idle(); }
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
        address.setTextColor(LIGHT);
        address.setHintTextColor(DIM);
        address.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(26));
        address.setText(target);
        address.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789."));
        address.setSingleLine();
        AlertDialog dialog=dialog("Как подключён iPhone?")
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
        previous=null;
        route=now; target=value; idle();
        observeRoute();
        begin(false,"после выбора сети"); return true;
    }
    private void compareDialog() { compareDialog(false); }
    private void compareDialog(boolean forAuto) {
        if (!visible || fresh==null || importing || running!=null || refreshRoute()) return;
        final Inventory source=fresh;
        final String offered=routeKey();
        EditText input=new EditText(this);
        input.setHint("XXXX XXXX XXXX");
        input.setSingleLine();
        input.setSaveEnabled(false);
        input.setSaveFromParentEnabled(false);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        input.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_ACTION_DONE);
        // Block invalid pastes in full. Truncating a longer value could match
        // a profile the user did not mean to compare.
        input.setFilters(new android.text.InputFilter[]{(s,start,end,dest,a,b) -> {
            if (dest.length()-(b-a)+end-start>14 ||
                    !s.subSequence(start,end).toString().matches("[0-9a-fA-F -]*"))
                return dest.subSequence(a,b);
            return null;
        }});
        input.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(29));
        input.setTextColor(LIGHT);
        input.setHintTextColor(DIM);
        AlertDialog d=dialog("Сверить метку Natro Test")
            .setMessage("Введите 12 знаков с экрана Natro Test на iPhone. Допустимы цифры и буквы A–F. Сверка выполняется только на магнитоле.")
            .setView(input).setNegativeButton("Отмена",null).setPositiveButton("Сверить",null).create();
        d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        present(d,input);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (!currentDialog(d,offered) || fresh!=source || running!=null) return;
            String tag=input.getText().toString().toUpperCase(Locale.ROOT);
            if (!tag.matches("[A-F0-9]{4}([ -]?[A-F0-9]{4}){2}")) {
                input.setError("Введите три группы по четыре знака от 0 до 9 и от A до F");
                return;
            }
            String answer=source.compare(tag.replace(" ","").replace("-",""));
            input.getText().clear();
            Profiles.Entry ref=source.reference(tag.replace(" ","").replace("-",""));
            if(forAuto && ref!=null && source.latest(ref.digest)!=null) {
                sourceDialog(source,ref.digest,offered);
                return;
            }
            if(forAuto) {
                input.setError("Нужны точная метка, одна установка 1.1 (2) и однозначные сроки");
                return;
            }
            if(ref!=null) answer+="\n\nНа магнитоле нажмите «Выбрать профиль». При запросе разрешите чтение памяти.";
            AlertDialog.Builder builder=dialog("Сверка метки Natro Test").setMessage(answer)
                .setPositiveButton("Закрыть",null);
            if(ref!=null) {
                builder.setNeutralButton("Выбрать профиль",(window,which) -> {
                    if(currentDialog(window,offered) && fresh==source && running==null)
                        chooseInbox(ref.digest,offered);
                });
                if(systemPickerAvailable()) builder.setNegativeButton("Проводник",(window,which) -> {
                    if(currentDialog(window,offered) && fresh==source && running==null)
                        chooseFile(ref.digest,offered);
                });
            }
            AlertDialog result=builder.create();
            result.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            present(result);
        });
        input.setOnEditorActionListener((v,action,event) -> {
            if (action!=EditorInfo.IME_ACTION_DONE) return false;
            d.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            return true;
        });
    }
    private void showAuto() {
        String event=AutoService.alive?AutoService.last:("Запускаю службу".equals(AutoService.last)?
                "Запускаю службу":"Служба не запущена. Откройте Lab снова или отключите авторежим.");
        if(event.equals(lastEvent)) return;
        lastEvent=event;
        boolean ok=AutoService.alive;
        row(3,ok?"Служба Natro Test включена":"Служба недоступна",ok?MINT:AMBER);
        status("АВТОРЕЖИМ","Natro Test 1.1 (2)",event,ok?BLUE:AMBER);
        // Do not copy the report, dates, endpoint or token into the journal.
        if(event.startsWith("Профиль установлен")) log("Авто • код 56 • полный хеш совпал");
        else if(event.startsWith("Профиль подтверждён до") || event.startsWith("Срок не увеличился"))
            log("Авто • профиль проверен • без повтора");
        else if(event.startsWith("Запись не подтверждена") || event.startsWith("Не подтверждены"))
            log("Авто • нужна сверка записи");
    }
    private void startAuto() {
        try { AutoService.start(this); }
        catch(RuntimeException denied) { log("Android отклонил фоновый запуск"); }
    }
    private void autoMenu() {
        if(!visible || running!=null || importing || pending!=null) return;
        if(automated) {
            try {
                Cycle.disable(vault);
                automated=false;
                stopService(new Intent(this,AutoService.class));
                log("Авторежим отключён • ключ источника удалён");
                sessions.interrupted();
                idle();
                status("ТОЛЬКО ЧТЕНИЕ","Авторежим выключен",
                    "Новых отправок не будет. Если запись уже началась, результат проверьте чтением.",MINT);
            } catch(Exception e) {
                stopService(new Intent(this,AutoService.class));
                status("ХРАНИЛИЩЕ","Отключение не сохранено","Проверьте состояние после перезапуска.",AMBER);
            }
            return;
        }
        if(refreshRoute() || !target.isEmpty() || route==null || fresh==null || !vault.exists() || storageFault) {
            status("НАСТРОЙКА","Сначала проверьте iPhone",
               "Подключитесь к точке доступа сохранённого iPhone и нажмите «Проверить». Нужен Natro Test 1.1 (2).",AMBER);
            return;
        }
        compareDialog(true);
    }
    private final class Enable {
        final Inventory snapshot;
        final String digest,key,host,token;
        Enable(Inventory inv,String digest,String key,String host,String token) {
            snapshot=inv; this.digest=digest; this.key=key; this.host=host; this.token=token;
        }
        boolean valid() {
            return visible && !automated && !refreshRoute() && target.isEmpty() && key.equals(routeKey())
                    && fresh==snapshot && running==null && !importing && vault.exists()
                    && (!host.isEmpty() || checkSelfPermission(STORAGE)==android.content.pm.PackageManager.PERMISSION_GRANTED);
        }
        String summary() {
            return "Сейчас и при подключении этого iPhone, включая после перезагрузки. Только более свежий профиль Natro Test 1.1 (2).\n"+
                (host.isEmpty()?"Локальный обмен Natro":"HTTPS • "+host)+"\nНа iPhone до "+Inventory.date(snapshot.latest(digest));
        }
        void open() {
            if(valid()) new ConsentDialog(null,key,this).open();
        }
        void enable() {
            try {
                if(!valid() || !Cycle.enable(vault,snapshot,digest,host,token)) {
                    status("АВТО","Согласие не сохранено","Изменились условия или отсутствует ожидаемый профиль. Проверьте iPhone.",AMBER);
                    return;
                }
                automated=true;
                fresh=previous=null;
                log("Разрешён авторежим для Natro Test");
                AutoService.last="Запускаю службу";
                startAuto();
                idle();
            } catch(Exception ex) {
                status("АВТО","Ошибка хранилища","Проверьте пару и состояние авторежима при следующем запуске.",AMBER);
            }
        }
    }
    private void sourceDialog(Inventory inv,String digest,String key) {
        AlertDialog choice=dialog("Источник для Natro Test")
            .setMessage("«Локальный обмен» ищет уже переданный файл. «Сервер» запрашивает профиль при подключении. Нужен свой настроенный HTTPS-сервер. Пароль Apple сюда не вводите.")
            .setPositiveButton("Сервер",(d,w)->{
                if(currentDialog(d,key)) privateServer(inv,digest,key);
            })
            .setNeutralButton("Локальный обмен",(d,w)-> {
                if(!currentDialog(d,key)) return;
                Enable offer=new Enable(inv,digest,key,"","");
                if(checkSelfPermission(STORAGE)==android.content.pm.PackageManager.PERMISSION_GRANTED) offer.open();
                else {
                    permissionRequest=offer;
                    try { requestPermissions(new String[]{STORAGE},AUTO_STORAGE); }
                    catch(RuntimeException e) { permissionRequest=null; deniedStorage(); }
                }
            }).setNegativeButton("Отмена",null).create();
        present(choice);
    }
    private void privateServer(Inventory inv,String digest,String key) {
        LinearLayout fields=box(false,0,20);
        EditText domain=new EditText(this), secret=new EditText(this);
        for(EditText input:new EditText[]{domain,secret}) {
            input.setSingleLine();
            input.setSaveEnabled(false);
            input.setSaveFromParentEnabled(false);
            input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
            input.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
            input.setTextColor(LIGHT); input.setHintTextColor(DIM);
            input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS |
                    (input==domain?InputType.TYPE_TEXT_VARIATION_URI:InputType.TYPE_TEXT_VARIATION_PASSWORD));
            add(fields,input,-1,68,0,0);
        }
        domain.setHint("Имя сервера без https://");
        secret.setHint("Ключ сервера из 32 знаков, не пароль Apple");
        AlertDialog d=dialog("Личный сервер • HTTPS").setView(fields)
            .setPositiveButton("Далее",null).setNegativeButton("Отмена",null).create();
        d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        present(d,secret);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(!currentDialog(d,key) || fresh!=inv) return;
            String host=domain.getText().toString(), token=secret.getText().toString();
            try { ProfileSource.validate(host,token); }
            catch(IOException e) { secret.setError("Проверьте имя сервера и ключ из 32 знаков 0–9, a–f"); return; }
            new Enable(inv,digest,key,host,token).open();
        });
    }

    private void dropReview() {
        if (review!=null) { review.close(); review=null; }
    }
    private void dropFile() {
        fileGeneration++;
        fileAnchor=null; fileRoute=null; importing=false; requestingRead=false;
        dropReview();
    }
    private void deniedStorage() {
        dropFile();
        buttons();
        status("БЕЗ ЗАПИСИ","Нет доступа к файлам",
            "Разрешите Lab чтение памяти в настройках приложений и повторите проверку."+
            (systemPickerAvailable()?" Можно также выбрать «Проводник» при сверке метки.":""),AMBER);
    }

    // Only an explicit tap following a unique match can invoke the local picker.
    // Never ask for storage permission from the automatic read path.
    private void chooseInbox(String digest,String key) {
        dropFile();
        sessions.suppressCurrent();
        if(Build.VERSION.SDK_INT>28) {
            status("ИМПОРТ","Откройте «Проводник»","Встроенный список предназначен для Android 9.",AMBER);
            return;
        }
        if(checkSelfPermission(STORAGE)==android.content.pm.PackageManager.PERMISSION_GRANTED) {
            scanInbox(digest,key);
            return;
        }
        requestingRead=true;
        fileAnchor=digest; fileRoute=key;
        status("ИМПОРТ","Доступ к файлам","Для списка профилей из Natro разрешите чтение памяти магнитолы.",BLUE);
        try { requestPermissions(new String[]{STORAGE}, READ_PROFILE); }
        catch(RuntimeException unavailable) { deniedStorage(); }
    }

    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants) {
        super.onRequestPermissionsResult(request,permissions,grants);
        if(request==AUTO_STORAGE) {
            Enable offer=permissionRequest;
            permissionRequest=null;
            if(offer!=null && grants.length==1 && grants[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)
                handler.post(()->offer.open());
            else status("АВТО","Нет доступа к папке","Авторежим выключен.",AMBER);
            return;
        }
        if(request!=READ_PROFILE || !requestingRead || fileAnchor==null) return;
        String digest=fileAnchor, key=fileRoute;
        requestingRead=false;
        fileAnchor=fileRoute=null;
        int generation=++fileGeneration;
        boolean granted=permissions.length==1 && STORAGE.equals(permissions[0]) && grants.length==1 &&
                grants[0]==android.content.pm.PackageManager.PERMISSION_GRANTED;
        handler.post(() -> {
            if(!canImport(generation,key)) return;
            if(!granted || checkSelfPermission(STORAGE)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
                deniedStorage();
            else scanInbox(digest,key);
        });
    }

    private boolean canImport(int generation,String key) {
        return visible && generation==fileGeneration && !refreshRoute() && running==null &&
                route!=null && routeKey().equals(key);
    }

    private void scanInbox(String digest,String key) {
        int generation=++fileGeneration;
        if(!canImport(generation,key)) return;
        importing=true; buttons();
        status("БЕЗ ЗАПИСИ","Ищу профили","Проверяю папку локального обмена Natro и загрузки.",BLUE);
        Thread scan=new Thread(() -> {
            ProfileInbox.Result found;
            try { found=ProfileInbox.scan(Environment.getExternalStorageDirectory()); }
            catch(RuntimeException error) { found=null; }
            final ProfileInbox.Result result=found;
            handler.post(() -> {
                if(!canImport(generation,key)) return;
                importing=false; buttons();
                if(result==null) { deniedStorage(); return; }
                showInbox(result,digest,key,generation);
            });
        },"ProfileList");
        scan.setDaemon(true);
        scan.start();
        importDeadline(generation);
    }

    private void showInbox(ProfileInbox.Result result,String digest,String key,int generation) {
        boolean empty=result.items.isEmpty();
        boolean single=result.items.size()==1 && !result.truncated;
        log(empty?"Список файлов • пусто":single?"Список файлов • один профиль":"Список файлов • выберите строку");
        String hint=empty?"Профили не найдены. Передайте файл .mobileprovision до 1 МиБ через локальный обмен Natro и нажмите «Обновить список».":
                single?"Найден один профиль. Нажмите «Проверить файл» внизу. Установка потребует отдельного подтверждения.":
                "Нажмите на нужный файл для проверки без установки.";
        if(!result.incomingReadable) hint+="\nПапка обмена недоступна. Можно положить файл в «Загрузки».";
        if(result.truncated) hint+="\nПоказана часть списка.";
        status("БЕЗ ЗАПИСИ",empty?"Профили не найдены":"Профили на магнитоле",
            "Для нового поиска нажмите «Сверить метку» или «Проверить».",empty?AMBER:BLUE);
        LinearLayout rows=box(false,0,14);
        add(rows,text(hint,23,empty?AMBER:DIM,false),-1,-2,0,0);
        ScrollView scroll=new ScrollView(this);
        scroll.addView(rows);
        LinearLayout panel=box(false,0,0);
        add(panel,scroll,-1,Math.min(330,Math.max(170,100+result.items.size()*104)),0,0);
        AlertDialog.Builder builder=dialog("Профили на магнитоле").setView(panel)
            .setNegativeButton("Отмена",null);
        DialogInterface.OnClickListener refresh=(d,w) -> {
            if(currentDialog(d,key) && generation==fileGeneration) {
                log("Обновление списка • без проверки файла");
                scanInbox(digest,key);
            }
        };
        if(single) builder.setNeutralButton("Обновить список",refresh).setPositiveButton("Проверить файл",null);
        else builder.setPositiveButton("Обновить список",refresh);
        AlertDialog dialog=builder.create();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        SimpleDateFormat stamp=new SimpleDateFormat("dd.MM.yyyy HH:mm:ss",Locale.ROOT);
        stamp.setTimeZone(TimeZone.getTimeZone("Europe/Moscow"));
        for(ProfileInbox.Item item:result.items) {
            String label=item.name+"\n"+item.location+"  •  "+stamp.format(new Date(item.modified))+" МСК  •  "+item.size+" Б";
            TextView select=button(label,SUB,v ->
                    checkLocal(dialog,item,digest,key,generation,"строка"));
            select.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(23));
            select.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
            select.setPadding(px(20),px(12),px(20),px(12));
            select.setMinHeight(px(90));
            observePreviewTouch(select);
            add(rows,select,-1,-2,12,0);
        }
        present(dialog);
        if(single) {
            Button check=dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            check.setTextColor(BG);
            check.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x40ffffff),round(MINT,14),null));
            check.setOnClickListener(v -> checkLocal(dialog,result.items.get(0),digest,key,generation,"кнопка"));
            observePreviewTouch(check);
        }
    }
    // The list can only request a read-only preview. It has no path to authorize().
    private void observePreviewTouch(View v) {
        v.setOnTouchListener((view,event) -> {
            if(event.getActionMasked()==MotionEvent.ACTION_DOWN &&
                    (event.getFlags() & MotionEvent.FLAG_WINDOW_IS_OBSCURED)!=0)
                log("Касание через другое окно • только проверка");
            return false;
        });
    }
    private void checkLocal(AlertDialog dialog,ProfileInbox.Item item,String digest,String key,int generation,String action) {
        if(!dialog.isShowing() || !currentDialog(dialog,key) || !canImport(generation,key)) return;
        log("Файл выбран • "+action+" • только проверка");
        dismissPending();
        readProfile(digest,key,item::open);
    }

    private void importDeadline(int generation) {
        handler.postDelayed(() -> {
            if(!importing || generation!=fileGeneration) return;
            dropFile(); buttons();
            status("БЕЗ ЗАПИСИ","Чтение прервано","Хранилище не ответило. Нажмите «Проверить».",AMBER);
        },15000);
    }

    private static Intent pickerIntent(String action) {
        return new Intent(action).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                .putExtra(Intent.EXTRA_LOCAL_ONLY,true).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    }
    private boolean systemPickerAvailable() {
        if(Build.VERSION.SDK_INT>28) return true;
        try {
            return pickerIntent(Intent.ACTION_OPEN_DOCUMENT).resolveActivity(getPackageManager())!=null ||
                   pickerIntent(Intent.ACTION_GET_CONTENT).resolveActivity(getPackageManager())!=null;
        } catch(RuntimeException ignored) { return false; }
    }
    private void chooseFile(String digest,String key) {
        dropFile();
        fileAnchor=digest; fileRoute=key;
        sessions.suppressCurrent();
        // System picker uses a temporary content grant only.
        for (String action:new String[]{Intent.ACTION_OPEN_DOCUMENT,Intent.ACTION_GET_CONTENT}) {
            Intent i=pickerIntent(action);
            try { startActivityForResult(i,PICK_PROFILE); return; }
            catch(ActivityNotFoundException | SecurityException ignored) { }
        }
        if(Build.VERSION.SDK_INT<=28) {
            log("Проводник недоступен • открываю список Lab");
            chooseInbox(digest,key);
            return;
        }
        dropFile();
        status("ИМПОРТ","Проводник недоступен",
            "Система не открыла выбор файла. Профиль не отправлен.",AMBER);
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request!=PICK_PROFILE || requestingRead || fileAnchor==null) return;
        String anchor=fileAnchor, key=fileRoute;
        fileAnchor=fileRoute=null;
        android.net.Uri uri=result==RESULT_OK && data!=null ? data.getData() : null;
        if(uri==null) return;
        if(!"content".equals(uri.getScheme()) || data.getClipData()!=null && data.getClipData().getItemCount()>1) {
            status("ИМПОРТ","Не удалось открыть файл","Выберите один локальный файл .mobileprovision.",AMBER);
            return;
        }
        readProfile(anchor,key,() -> getContentResolver().openInputStream(uri));
    }

    private interface Source { java.io.InputStream open() throws IOException; }

    private void readProfile(String anchor,String key,Source source) {
        // Both choices use the same bounded reader and independent phone verification.
        // Activity results may arrive before onResume. Never resume an old confirmation.
        int generation=++fileGeneration;
        handler.post(() -> {
            if(!canImport(generation,key)) return;
            importing=true; fresh=null; buttons();
            status("БЕЗ ЗАПИСИ","Чтение файла","Проверяю выбранный файл .mobileprovision.",BLUE);
            Thread reader=new Thread(() -> {
                byte[] raw=null;
                Trial chosen=null;
                boolean opened=false;
                try(java.io.InputStream in=source.open()) {
                    opened=in!=null;
                    raw=Trial.load(in);
                    chosen=new Trial(anchor,raw);
                } catch(Exception invalid) {
                    if(chosen!=null) chosen.close();
                    chosen=null;
                } finally { if(raw!=null) Arrays.fill(raw,(byte)0); }
                final Trial file=chosen;
                final boolean wasOpened=opened;
                handler.post(() -> {
                    if(!visible || refreshRoute() || generation!=fileGeneration || !routeKey().equals(key)) {
                        if(file!=null) file.close();
                        return;
                    }
                    importing=false; buttons();
                    if(file==null) {
                        log(wasOpened?"Файл открыт • не удалось прочитать профиль":"Файл недоступен • ошибка открытия");
                        status("БЕЗ ЗАПИСИ","Файл не принят",
                            (wasOpened?"Выберите исходный .mobileprovision до 1 МиБ.":"Не удалось открыть файл. Проверьте его наличие и доступ Lab к памяти.")+
                            " Для новой попытки нажмите «Проверить».",AMBER);
                    }
                    else begin(false,"сверка файла",file,false);
                });
            },"ProfileReader");
            reader.setDaemon(true);
            reader.start();
            importDeadline(generation);
        });
    }
    /** No button or touch gesture can grant a write. Only a fresh challenge
     * and a separate action in the trusted keyboard can complete this review. */
    private final class ConsentDialog extends AlertDialog {
        private final Trial item;
        private final Enable offer;
        private final String key;
        private final long expires=SystemClock.elapsedRealtime()+120000L;
        private final EditText input=new EditText(Lab.this) {
            @Override public boolean onTextContextMenuItem(int id) { return false; }
        };
        private final TextView prompt;
        private String expected;
        private boolean focused;
        private long enterDown=-1;
        private final Runnable expire=() -> reject("Время вышло");
        private final Runnable showKeyboard=() -> {
            if(!active() || !input.hasFocus()) return;
            android.view.inputmethod.InputMethodManager ime=getSystemService(android.view.inputmethod.InputMethodManager.class);
            if(ime!=null) ime.showSoftInput(input,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        };

        ConsentDialog(Trial item,String key) { this(item,key,null); }
        ConsentDialog(Trial item,String key,Enable offer) {
            super(Lab.this,android.R.style.Theme_Material_Dialog_Alert);
            this.item=item; this.offer=offer;
            this.key=key;
            expected=String.valueOf(100000+new java.security.SecureRandom().nextInt(900000));
            setCustomTitle(dialogTitle(offer==null?"Установить профиль Natro Test?":"Разрешить фоновую установку?"));
            LinearLayout panel=box(false,0,0);
            panel.setPadding(px(26),0,px(26),0);
            add(panel,text(offer==null?item.summary():offer.summary(),23,LIGHT,false),-1,-2,0,0);
            add(panel,text(offer==null?"Для одной отправки на iPhone введите код и нажмите «Готово» на клавиатуре.":"Для включения введите код и нажмите «Готово». Отключить можно в Lab.",22,LIGHT,false),-1,-2,7,0);
            LinearLayout line=box(true,0,0);
            prompt=text("Код "+expected,34,MINT,true);
            prompt.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            add(line,prompt,0,-2,0,1);
            input.setSingleLine(true);
            input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
            input.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI
                | EditorInfo.IME_FLAG_NO_FULLSCREEN | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
            input.setLongClickable(false);
            input.setSaveEnabled(false);
            input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
            input.setFilterTouchesWhenObscured(true);
            input.setTextColor(LIGHT);
            input.setHintTextColor(DIM);
            input.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(30));
            input.setHint("6 цифр");
            input.setOnEditorActionListener((v,action,event) -> confirm(action,event));
            add(line,input,0,65,12,1);
            add(panel,line,-1,-2,4,0);
            setView(panel);
            setButton(BUTTON_NEGATIVE,"Отмена",(d,w)->reject("Установка отменена"));
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }
        void open() {
            present(this);
            getButton(BUTTON_NEGATIVE).setOnClickListener(v -> reject("Установка отменена"));
            input.requestFocus();
            input.post(showKeyboard);
            handler.postDelayed(expire,120000);
        }
        private boolean active() {
            return expected!=null && isShowing() && review==item && pending==this && visible && running==null;
        }
        private void reject(String reason) {
            if(!active()) return;
            dismiss();
            log(reason+" • профиль не отправлен");
            status("БЕЗ ЗАПИСИ",reason,"Профиль не отправлен. Для новой проверки нажмите «Проверить».",AMBER);
        }
        @Override public void onWindowFocusChanged(boolean hasFocus) {
            super.onWindowFocusChanged(hasFocus);
            if(hasFocus) {
                focused=true;
                input.post(showKeyboard);
            } else if(focused) reject("Окно потеряло фокус");
        }
        @Override public boolean dispatchTouchEvent(MotionEvent event) {
            if((event.getFlags() & MotionEvent.FLAG_WINDOW_IS_OBSCURED)!=0) {
                reject("Окно перекрыто");
                return true;
            }
            return super.dispatchTouchEvent(event);
        }
        @Override public void dismiss() {
            // Invalidate synchronously. Android delivers onDismiss asynchronously.
            if(expected!=null) {
                expected=null;
                handler.removeCallbacks(expire);
                input.removeCallbacks(showKeyboard);
                input.getText().clear();
                prompt.setText("");
                if(review==item) dropReview();
                if(pending==this) pending=null;
            }
            super.dismiss();
        }
        private boolean confirm(int action,KeyEvent event) {
            if(!active() || !focused || !input.hasFocus() || !currentDialog(this,key)) return true;
            if(SystemClock.elapsedRealtime()>=expires) { reject("Время вышло"); return true; }
            if(event==null) {
                if(action!=EditorInfo.IME_ACTION_DONE) return true;
            } else {
                if(action!=EditorInfo.IME_NULL || event.getKeyCode()!=KeyEvent.KEYCODE_ENTER
                    || event.isCanceled() || event.getRepeatCount()!=0) {
                    enterDown=-1;
                    return true;
                }
                if(event.getAction()==KeyEvent.ACTION_DOWN) {
                    enterDown=expected.contentEquals(input.getText())?event.getDownTime():-1;
                    return true;
                }
                boolean complete=event.getAction()==KeyEvent.ACTION_UP && enterDown>=0
                    && event.getDownTime()==enterDown;
                enterDown=-1;
                if(!complete) return true;
            }
            if(!expected.contentEquals(input.getText())) { reject("Неверный код"); return true; }
            if(offer!=null) {
                dismiss();
                offer.enable();
                return true;
            }
            review=null; // Transfer ownership to the one-shot attempt before dismissing.
            dismiss();
            if(!item.authorize(Trial.tick())) {
                status("БЕЗ ЗАПИСИ","Время вышло","Повторите проверку и выберите файл заново.",AMBER);
                return true;
            }
            begin(false,"установка подтверждена кодом",item,true);
            return true;
        }
    }

    private void finishTrial(Attempt owner,int code,String time) {
        Trial item=owner.trial;
        previous=fresh=null;
        release();
        String phase=owner.applying?"Установка":"Проверка файла";
        log(phase+" • итог "+code+" • "+time+" с • №"+attemptNumber);
        if(code==54 && !owner.applying && item.preview()) {
            final String key=routeKey();
            review=item;
            row(3,"Проверки пройдены • жду решения",MINT);
            status("БЕЗ ЗАПИСИ","Профиль подходит",item.summary()+"\nДля повторной проверки нажмите «Проверить».",MINT);
            new ConsentDialog(item,key).open();
            return;
        }
        if(code==56 && owner.applying && item.verified()) {
            row(3,"Новый профиль найден на iPhone",MINT);
            status("ПОВТОРНОЕ ЧТЕНИЕ","Профиль установлен",
                item.summary()+"\nСовпал полный хеш. Запуск после старого срока ещё не проверен.",MINT);
            log("Установка принята • новый профиль подтверждён чтением");
        } else {
            if(item.acknowledged()) code=53;
            else if(item.submitted() && code!=51) code=52;
            String why=code==55?item.error():Bridge.error(code);
            row(3,"Проверка не завершена • код "+code,AMBER);
            status("NATRO TEST  /  КОД "+code,code==53?"Запись не подтверждена":
                   code==52?"Результат неизвестен":code==51?"Установка отклонена":"Профиль не отправлен",why,AMBER);
            log(code==55?"Файл не прошёл проверку":why);
        }
        item.close();
    }

    private String journalSnapshot() {
        StringBuilder data=new StringBuilder("Natro Renewal Lab "+VERSION+" • API "+Build.VERSION.SDK_INT
            +" • текущий экран Э"+screenId+"\n");
        for (String event:events) data.append("\n").append(event);
        return data.append(AutoService.journal()).toString();
    }
    private void refreshJournal(boolean first) {
        ScrollView scroll=(ScrollView)journalText.getParent();
        boolean atEnd=first || !scroll.canScrollVertically(1);
        journalText.setText(journalSnapshot());
        if (atEnd) scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }
    private void logDialog() {
        if (!visible || (journal!=null && journal.isShowing())) return;
        // ECARX may override the system alert theme. Explicit paired foreground
        // and background colours keep both the transcript and controls legible.
        LinearLayout panel=box(false,CARD,22);
        add(panel,text("Журнал текущего запуска",29,LIGHT,true),-1,44,0,0);
        ScrollView scroll=new ScrollView(this);
        scroll.setBackground(round(BG,14));
        scroll.setScrollbarFadingEnabled(false);
        scroll.setVerticalScrollBarEnabled(true);
        journalText=text("",24,LIGHT,false);
        journalText.setPadding(px(19),px(12),px(24),px(12));
        journalText.setLineSpacing(px(6),1);
        scroll.addView(journalText);
        add(panel,scroll,-1,330,12,0);
        AlertDialog d=new AlertDialog.Builder(this,android.R.style.Theme_Material_Dialog_Alert)
            .setView(panel).setPositiveButton("Закрыть",null)
            .setNeutralButton("Скопировать",(dialog,w)->{
                ClipboardManager c=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
                if (c!=null) c.setPrimaryClip(ClipData.newPlainText("Natro Lab",journalSnapshot()));
                Toast.makeText(this,"Журнал скопирован",Toast.LENGTH_SHORT).show();
            }).create();
        journal=d;
        d.setOnDismissListener(item -> {
            if (journal==d) { journal=null; journalText=null; }
        });
        showDialog(d,1220);
        refreshJournal(true);
    }
}
