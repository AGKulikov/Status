/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.dim;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import androidx.core.content.ContextCompat;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.function.BooleanSupplier;
import dezz.status.widget.diagnostics.DiagnosticJournal;
import dezz.status.widget.diagnostics.CausalDiagnostics;

/** Optional DIM subscription. Vendor Binder calls never occupy the button/UI Looper. */
public final class DimMenuVendorBridge {
    public interface Listener {
        void onPrevious();
        void onNext();
        void onConfirm();
        void onVendorStateChanged();
        /** SDK observations only. Timestamps are uptime at receipt, before the hop to MAIN. */
        default void onNavigationAction(int action, long receivedAt) {}
        default void onNavigationMode(int mode, long receivedAt) {}
        /** A successful background read, never an independent SDK grant or withdrawal. */
        default void onNavigationHealth(int mode, long checkedAt) {}
    }
    interface Events { void state(String method,Object[] args); }
    interface Connection {
        void check() throws Exception;
        default int checkedMode() { return -1; }
        default void checkModeOnly() throws Exception { check(); }
        default boolean refreshIfIdleMode(BooleanSupplier current) throws Exception { return false; }
        void close();
    }
    interface Connector { Connection connect(Events events) throws Exception; }

    static final String ACTION_SCROLL_UP="ecarx.intent.action.ECARX_KEY_DIMSCROLLUP_EVENT";
    static final String ACTION_SCROLL_DOWN="ecarx.intent.action.ECARX_KEY_DIMSCROLLDOWN_EVENT";
    static final String ACTION_CONFIRM="ecarx.intent.action.ECARX_KEY_DIMCONFIRM_EVENT";
    private static final String TAG="DimMenuVendor";
    private static final long[] RETRY_DELAYS_MS={2_000L,5_000L,10_000L,30_000L,60_000L};
    private static final long HEALTH_MS=15_000L;
    private static final Executor VENDOR_LANE=Executors.newSingleThreadExecutor(task->{
        Thread thread=new Thread(task,"natro-dim-subscription");thread.setDaemon(true);return thread;
    });
    private final Context context;
    private final Listener listener;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Connector connector;
    private final Executor worker;
    private final ArrayDeque<Runnable> initialStates=new ArrayDeque<>();
    private boolean started,receiverRegistered,connected,connecting,watchNavigation;
    // Legacy menu visibility allows unknown. Recovery uses only observedEngine().
    private boolean engineOn=true, engineObserved, malformedPriority;
    private static final int MENU_CLOSE = 5;
    private boolean tabObserved,controlCenterObserved;
    // Reconnecting does not mean a previously observed foreign tab/center was closed.
    private boolean tabBusy,centerBusy;
    private int currentTab=-1,controlCenterState,retryIndex;
    private volatile long generation;
    private long tabObservedAt=-1,controlCenterObservedAt=-1;
    private Connection connection;

    private final BroadcastReceiver steeringReceiver=new BroadcastReceiver(){
        @Override public void onReceive(Context ignored,Intent intent){
            if(!started||intent==null)return;
            String action=intent.getAction();
            if(ACTION_SCROLL_UP.equals(action))listener.onPrevious();
            else if(ACTION_SCROLL_DOWN.equals(action))listener.onNext();
            else if(ACTION_CONFIRM.equals(action))listener.onConfirm();
        }
    };
    public DimMenuVendorBridge(Context context,Listener listener){this(context,listener,null,VENDOR_LANE);}
    DimMenuVendorBridge(Context context,Listener listener,Connector connector,Executor worker){
        Context app=context.getApplicationContext();this.context=app==null?context:app;
        this.listener=listener;this.worker=worker;
        this.connector=connector==null?events->ReflectionConnection.open(this.context,events,watchNavigation):connector;
    }
    /** Only the instrument priority monitor opts into the process-wide navigation slot. */
    public void watchNavigation(){
        if(started)throw new IllegalStateException("Enable navigation before start");
        watchNavigation=true;
    }
    public void start(){
        if(started)return;
        started=true;retryIndex=0;
        IntentFilter filter=new IntentFilter();filter.addAction(ACTION_SCROLL_UP);
        filter.addAction(ACTION_SCROLL_DOWN);filter.addAction(ACTION_CONFIRM);
        try {ContextCompat.registerReceiver(context,steeringReceiver,filter,ContextCompat.RECEIVER_EXPORTED);receiverRegistered=true;}
        catch(RuntimeException failure){Log.w(TAG,"Could not register steering receiver",failure);}
        connect();
    }
    public void stop(){
        started=false;generation++;connecting=false;
        main.removeCallbacksAndMessages(this);
        if(receiverRegistered){receiverRegistered=false;try{context.unregisterReceiver(steeringReceiver);}catch(RuntimeException ignored){}}
        release();
    }
    public boolean isConnected(){return connected;}
    public long navigationTabAt(){return tabObservedAt;}
    public long controlCenterAt(){return controlCenterObservedAt;}
    /** A known tab in the current binding, with no other reason to block. A
     * center change, uncertain state or loss of service is not a tab release. */
    public long isolatedTabAt(){
        return connected && !malformedPriority && !centerBusy && (!engineObserved || engineOn)
                && tabObserved && currentTab >= 0 && currentTab <= MENU_CLOSE ? tabObservedAt : -1;
    }
    boolean isEngineOn(){return engineOn;}
    int currentTab(){return currentTab;}
    int controlCenterState(){return controlCenterState;}

    public Boolean observedEngine(){ return engineObserved ? engineOn : null; }
    public boolean menuObserved(){ return tabObserved || controlCenterObserved; }

    /** Only refresh an already owned, still-mode-3 presentation. This is NOT permission to
     * switch away from an OEM mode. A conflicting tab or control center always wins. */
    public boolean permitsCurrentPresentation(){
        return connected && !malformedPriority && !tabBusy && !centerBusy && (!engineObserved || engineOn);
    }

    /** Unknown initial callback values never authorize reclaiming the driver display. */
    public boolean navigationIdleConfirmed(){
        return connected && !malformedPriority && engineOn && tabObserved && controlCenterObserved
                && currentTab==DimMenuPanelConfig.STOCK_NAVIGATION_TAB && controlCenterState==0;
    }

    /** MAIN. Keep the callback slot and all priority observations. The SDK has no
     * getter for the current tab or control center. Only callbacks can supply them. */
    public boolean requestNavigationEvidence(BooleanSupplier current) {
        if (!started || !watchNavigation || !permitsCurrentPresentation() || connection == null)
            return false;
        Connection active = connection;
        long ticket = generation;
        BooleanSupplier valid = () -> ticket == generation && current.getAsBoolean();
        worker.execute(() -> {
            if (!valid.getAsBoolean()) return;
            try {
                boolean sent = active.refreshIfIdleMode(valid);
                DiagnosticJournal.infoAsync("dim-subscription", "priority_refresh ready_sent=" + sent
                        + " generation=" + ticket + " grant=false");
            } catch (Exception | LinkageError failure) {
                DiagnosticJournal.infoAsync("dim-subscription", "priority_refresh unavailable="
                        + failure.getClass().getSimpleName() + " generation=" + ticket);
            }
        });
        return true;
    }

    /** A mode reset invalidates callback evidence even when the cached SDK getter still works. */
    public void navigationModeLost(){
        if(!started)return;
        generation++;connecting=false;main.removeCallbacksAndMessages(this);release();
        DiagnosticJournal.infoAsync("dim-subscription","navigation_mode_lost; callback_evidence_invalidated=true");
        listener.onVendorStateChanged();
        connect();
    }

    public String navigationEvidence(){
        long now=SystemClock.uptimeMillis();
        return "connected="+connected+", generation="+generation+", engine_on="+observedEngine()+", engine_observed="+engineObserved
                +", tab="+currentTab+", tab_observed="+tabObserved
                +", tab_age_ms="+(tabObservedAt<0?-1:now-tabObservedAt)
                +", center="+controlCenterState+", center_observed="+controlCenterObserved
                +", center_age_ms="+(controlCenterObservedAt<0?-1:now-controlCenterObservedAt);
    }

    private void connect(){
        if(!started||connected||connecting)return;
        connecting=true;long epoch=++generation;initialStates.clear();
        Events events=(method,args)->{
            long receivedAt=SystemClock.uptimeMillis();
            Object[] snapshot=args==null?null:args.clone();
            post(()->{
                if(!started||generation!=epoch)return;
                if(connected)handleCallback(method,snapshot,receivedAt);
                // Preserve ordering, including a withdrawal following a grant during registration.
                // Never retain an unbounded queue or silently ignore a withdrawal if Binder hangs.
                else if(initialStates.size()>=64)lost(epoch,"initial_callback_overflow");
                else initialStates.add(()->handleCallback(method,snapshot,receivedAt));
            },0);
        };
        CausalDiagnostics.Span trace=CausalDiagnostics.begin("dim-connect","generation="+epoch,10000);
        worker.execute(trace.wrap(()->{
            try {
                trace.stage("vendor_connect","generation="+epoch);
                Connection candidate=connector.connect(events);
                trace.stage("main_completion_queued","generation="+epoch);
                // Always deliver completion, including after stop: a late registration must be removed.
                main.post(()->{
                    if(!started||epoch!=generation){trace.finish("stale_connection","generation="+epoch);worker.execute(candidate::close);return;}
                    connecting=false;connection=candidate;connected=true;retryIndex=0;
                    while(!initialStates.isEmpty()){
                        initialStates.remove().run();
                        // A mode callback can synchronously invalidate this connection.
                        if(!started||generation!=epoch){trace.finish("replaced_during_registration","generation="+epoch);return;}
                    }
                    listener.onVendorStateChanged();
                    trace.finish("connected","generation="+epoch);
                    DiagnosticJournal.infoAsync("dim-subscription","connected generation="+epoch);
                    scheduleHealth(epoch,candidate);
                });
            }catch(Exception|LinkageError failure){trace.fail("connect",failure);main.post(()->lost(epoch,"connect_"+failure.getClass().getSimpleName()));}
        }));
    }
    private void scheduleHealth(long epoch,Connection current){
        scheduleHealth(epoch, current, null);
    }

    /** Read-only replay on the same worker after a boot poll crossed notifyIHUReady.
     * Do not issue another announcement or create another periodic schedule. */
    public void repeatColdModeRead(BooleanSupplier valid) {
        if (started && watchNavigation && permitsCurrentPresentation() && connection != null)
            scheduleHealth(generation, connection, valid);
    }

    private void scheduleHealth(long epoch,Connection current,BooleanSupplier repeat){
        post(()->{
            if(!started||generation!=epoch||current!=connection)return;
            if(repeat!=null && (!repeat.getAsBoolean() || !permitsCurrentPresentation()))return;
            CausalDiagnostics.Span trace=CausalDiagnostics.begin("dim-health","generation="+epoch,5000);
            worker.execute(trace.wrap(()->{
                try {
                    if (repeat != null && (generation != epoch || !repeat.getAsBoolean())) {
                        trace.finish("stale_repeat", "");
                        return;
                    }
                    trace.stage("sdk_read","generation="+epoch);
                    long checkedAt = SystemClock.elapsedRealtime();
                    if (repeat == null) current.check();
                    else current.checkModeOnly();
                    int mode = current.checkedMode();
                    trace.finish("sdk_returned","physical_effect=unobserved");
                    main.post(()->{
                        if(!started||generation!=epoch||current!=connection)return;
                        if(repeat==null)scheduleHealth(epoch,current);
                        else if(!repeat.getAsBoolean() || !permitsCurrentPresentation())return;
                        if(watchNavigation)listener.onNavigationHealth(mode,checkedAt);
                    });
                }
                catch(Exception|LinkageError failure){trace.fail("sdk_read",failure);main.post(()->lost(epoch,"read_"+failure.getClass().getSimpleName()));}
            }));
        },repeat==null ? HEALTH_MS : 100);
    }
    private void lost(long epoch,String reason){
        if(!started||generation!=epoch)return;
        generation++;connecting=false;main.removeCallbacksAndMessages(this);release();
        listener.onVendorStateChanged();
        DiagnosticJournal.warn("dim-subscription","disconnected reason="+reason+"; physical_cause=unproven");
        int index=Math.min(retryIndex,RETRY_DELAYS_MS.length-1);
        retryIndex=Math.min(RETRY_DELAYS_MS.length-1,retryIndex+1);
        post(this::connect,RETRY_DELAYS_MS[index]);
    }
    private void release(){
        Connection previous=connection;connection=null;connected=false;initialStates.clear();
        engineOn=true;engineObserved=false;clearMenuState();
        if(!started||!watchNavigation)tabBusy=centerBusy=false;
        if(previous!=null){
            CausalDiagnostics.Span trace=CausalDiagnostics.begin("dim-release","generation="+generation,5000);
            worker.execute(trace.wrap(()->{trace.stage("unregister","shared_owner_disconnect=false");previous.close();trace.finish("released","");}));
        }
    }
    private void clearMenuState(){
        malformedPriority=false;currentTab=-1;controlCenterState=0;
        tabObserved=false;controlCenterObserved=false;
        tabObservedAt=-1;controlCenterObservedAt=-1;
    }
    private void post(Runnable task,long delay){main.postAtTime(task,this,SystemClock.uptimeMillis()+delay);}
    private void handleCallback(String method,Object[] args,long receivedAt){
        // Keep the regular steering-menu observer's existing reconciliation on a mode change.
        if("onDoInteractionAction".equals(method)||(watchNavigation&&"onChangeNaviMode".equals(method))){
            if(!watchNavigation)return;
            int value=intArg(args,-1);
            boolean action="onDoInteractionAction".equals(method);
            if(action ? value!=33 && value!=35 && value!=36 : value<1 || value>4)return;
            DiagnosticJournal.infoAsync("dim-subscription","callback="+method+", value="+value
                    +", received_uptime_ms="+receivedAt+", generation="+generation+", physical_effect=unobserved");
            if(action)listener.onNavigationAction(value,receivedAt);
            else listener.onNavigationMode(value,receivedAt);
            return;
        }
        if("onEngineStatusChanged".equals(method)){
            // KX11 AdaptAPI passes IGN_OFF, not engine-running. An initial ON may be silent.
            if(args==null||args.length==0||!(args[0] instanceof Boolean))return;
            engineObserved=true;
            engineOn=!(boolean)args[0];
            if(!engineOn){clearMenuState();tabBusy=centerBusy=false;}
        }
        else if("onTabChanged".equals(method)){
            currentTab=intArg(args,-1);tabObserved=args!=null&&args.length>0&&args[0] instanceof Number;tabObservedAt=receivedAt;
            tabBusy=currentTab!=DimMenuPanelConfig.STOCK_NAVIGATION_TAB && currentTab!=MENU_CLOSE;
        }
        else if("onControlCenterStateChanged".equals(method)){
            controlCenterState=intArg(args,-1);controlCenterObserved=args!=null&&args.length>0&&args[0] instanceof Number;controlCenterObservedAt=receivedAt;
            centerBusy=controlCenterState!=0;
        }
        malformedPriority=currentTab<0 && tabObservedAt>=0
                || controlCenterState<0 && controlCenterObservedAt>=0;
        DiagnosticJournal.infoAsync("dim-subscription", "callback="+method+", "+navigationEvidence());
        listener.onVendorStateChanged();
    }
    private static int intArg(Object[] args,int fallback){return args!=null&&args.length>0&&args[0] instanceof Number?((Number)args[0]).intValue():fallback;}
    /** The optional navigation interface cannot prevent normal menu registration or readback. */
    static final class ReflectionConnection implements Connection {
        private Object menu,callback;
        private Method unregister,read;
        private int lastCheckedMode = -1;
        private Events navigationEvents;
        private DimNavigationSubscription navigation;
        static Connection open(Context context,Events events,boolean watchNavigation)throws Exception{
            Object menu=DimInteractionAccess.menu(context);
            if(menu==null)throw new IllegalStateException("DIM menu missing");
            Class<?> callbackClass=Class.forName("com.ecarx.xui.adaptapi.diminteraction.IDimMenuInteraction$IDimMenuInteractionCallback");
            return open(menu,callbackClass,events,watchNavigation);
        }
        static Connection open(Object menu,Class<?> callbackClass,Events events)throws Exception{
            return open(menu,callbackClass,events,false);
        }
        static Connection open(Object menu,Class<?> callbackClass,Events events,boolean watchNavigation)throws Exception{
            ReflectionConnection result=new ReflectionConnection();result.menu=menu;
            try{
                result.callback=Proxy.newProxyInstance(callbackClass.getClassLoader(),new Class<?>[]{callbackClass},(self,method,args)->{
                    if(method.getDeclaringClass()==Object.class){
                        if("hashCode".equals(method.getName()))return System.identityHashCode(self);
                        if("equals".equals(method.getName()))return args!=null&&args.length==1&&self==args[0];
                        if("toString".equals(method.getName()))return "NatroDimCallback";
                    }
                    events.state(method.getName(),args);return null;
                });
                result.unregister=menu.getClass().getMethod("unregisterDimMenuInteractionCallback",callbackClass);
                result.read=menu.getClass().getMethod("getNaviMode");
                if(watchNavigation){
                    result.navigationEvents=events;
                    result.subscribeNavigation(events);
                }
                menu.getClass().getMethod("registerDimMenuInteractionCallback",callbackClass).invoke(menu,result.callback);
                try{menu.getClass().getMethod("notifyIHUReady").invoke(menu);}
                catch(ReflectiveOperationException optional){Log.i(TAG,"Optional notifyIHUReady unavailable");}
                result.checkMenu();return result;
            }catch(Exception|LinkageError failure){result.close();throw failure;}
        }
        private void subscribeNavigation(Events events){
            try{
                Class<?> type=Class.forName("com.ecarx.xui.adaptapi.diminteraction.INaviInteraction$INavigationInteractionCallback");
                navigation=DimNavigationSubscription.open(DimInteractionAccess.navigation(),type,
                        action->events.state("onDoInteractionAction",new Object[]{action}));
                DiagnosticJournal.infoAsync("dim-subscription","navigation_callback=installed delivery=unconfirmed");
            }catch(Exception|LinkageError unavailable){
                // A transient failure can retry at the next normal health check, never on MAIN.
                if(unavailable instanceof ClassNotFoundException||unavailable instanceof NoSuchMethodException
                        ||unavailable instanceof LinkageError)navigationEvents=null;
                DiagnosticJournal.infoAsync("dim-subscription","navigation_callback=unavailable reason="
                        +unavailable.getClass().getSimpleName()+" retry_on_health="+(navigationEvents!=null));
            }
        }
        private void checkMenu()throws Exception{
            Object observed=read.invoke(menu);
            if(!(observed instanceof Number))throw new IllegalStateException("DIM mode read unavailable");
            lastCheckedMode = ((Number)observed).intValue();
            CausalDiagnostics.current().stage("sdk_value","mode="+lastCheckedMode);
        }
        @Override public int checkedMode(){return lastCheckedMode;}
        @Override public void checkModeOnly() throws Exception { checkMenu(); }
        @Override public void check()throws Exception{
            checkMenu();
            if(navigationEvents!=null&&navigation==null)subscribeNavigation(navigationEvents);
        }
        @Override public boolean refreshIfIdleMode(BooleanSupplier current)throws Exception{
            if(!Integer.valueOf(1).equals(read.invoke(menu))||!current.getAsBoolean())return false;
            menu.getClass().getMethod("notifyIHUReady").invoke(menu);
            return true;
        }
        @Override public void close(){
            navigationEvents=null;
            if(navigation!=null)try{navigation.close();}
            catch(Exception|LinkageError failure){DiagnosticJournal.infoAsync("dim-subscription","navigation_unregister_failed="+failure.getClass().getSimpleName());}
            navigation=null;
            if(unregister!=null&&callback!=null)try{unregister.invoke(menu,callback);}catch(Exception ignored){}
            unregister=null;callback=null;
        }
    }
}
