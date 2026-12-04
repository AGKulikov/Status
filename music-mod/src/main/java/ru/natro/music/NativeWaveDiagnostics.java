/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.music;
import android.os.SystemClock;
import android.os.Process;
import android.util.Log;
import java.util.Map;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.concurrent.atomic.AtomicLong;

/** Observes native decisions; never calls the player, network or native analytics. */
public final class NativeWaveDiagnostics {
    private static final AtomicLong sequence=new AtomicLong();
    private static volatile Field groupedName, groupedData;
    private static volatile Field queueOffline, prolongMode;
    private static long window=-1, suppressed;
    private static int windowCount;
    private NativeWaveDiagnostics() {}
    public static void onTelemetry(String event, Map<?,?> data) {
        try { String text=telemetry(event,data); if(text!=null) emit(text); } catch(Throwable ignored) { }
    }
    /** nz0.b is a separate route: prefetch decisions do not call nz0.a. */
    public static void onGroupedTelemetry(Object event) {
        try {
            if(event==null || !"lc0".equals(event.getClass().getName()))return;
            Field name=groupedName, data=groupedData;
            if(name==null || data==null) {
                name=event.getClass().getField("a"); data=event.getClass().getField("b");
                if(name.getType()!=String.class || !Map.class.isAssignableFrom(data.getType()))return;
                groupedName=name; groupedData=data;
            }
            Object attrs=data.get(event);
            if(attrs instanceof Map)onTelemetry((String)name.get(event),(Map<?,?>)attrs);
        } catch(Throwable ignored) { }
    }
    static String telemetry(String event,Map<?,?> data) {
        if(data==null || !("OFFLINEWAVE_START".equals(event)
                || "OFFLINEWAVE_PREFETCH_TRIGGER".equals(event)
                || "OFFLINEWAVE_ERROR".equals(event))) return null;
        // Do not copy track/account/session IDs, URLs, seeds, messages or arbitrary map values.
        String result="event="+event;
        if("OFFLINEWAVE_ERROR".equals(event))return result+" reason=UNSPECIFIED_NATIVE_ERROR";
        result+=" reason="+allowed(data.get("reason"),
                "Prolongation|SkipToOffline|CreateQueueWithSeeds|CreateQueueWithPassiveSession|LOW_RATIO|PREFETCH_FAILED|ABOVE_THRESHOLD|OFFLINE_UNAVAILABLE|RECOMMENDER_ERROR|TIMEOUT");
        if("OFFLINEWAVE_PREFETCH_TRIGGER".equals(event)) {
            result+=" decision="+allowed(data.get("decision"),"SWITCHED|KEPT_ONLINE");
            result+=" thresholdType="+allowed(data.get("thresholdType"),"RATIO|PREFETCHED_DURATION_MS");
            for(String key:new String[]{"prefetchRatio","threshold","offlineBatchWaitMs"}) {
                Object value=data.get(key);
                if(value instanceof Integer || value instanceof Long) {
                    long number=((Number)value).longValue();
                    if(number>=0)result+=" "+key+"="+number;
                }
            }
        }
        return result;
    }
    private static String allowed(Object value,String choices) {
        if(!(value instanceof String))return "UNKNOWN";
        for(String choice:choices.split("\\|"))if(choice.equals(value))return choice;
        return "UNKNOWN";
    }
    public static void onNativeLog(String tag,String message,Throwable failure) {
        try {
            String event=nativeLog(tag,message,failure);
            if(event!=null)emit(event);
        } catch(Throwable ignored) { }
    }
    static String nativeLog(String tag,String message,Throwable failure) {
            String event=null;
            if("WaveProlongationOperation".equals(tag)) {
                if("GetProlongationResult: online prolongation failed after offline, keeping offline result".equals(message))
                    event="event=ONLINE_RETRY_FAILED reason=KEEP_OFFLINE_RESULT";
                else if("GetProlongationResult: online prolongation completed after offline, take online result".equals(message))
                    event="event=ONLINE_RESULT_SELECTED reason=ONLINE_PROLONGATION_COMPLETED";
                else if("Perform migration from offline to online session".equals(message))
                    event="event=ONLINE_MIGRATION_STARTED reason=ONLINE_SESSION_AVAILABLE";
                else if("Online prolongation is failed, fallback to offline prolongation".equals(message))
                    event="event=OFFLINE_FALLBACK reason=ONLINE_PROLONGATION_FAILED";
                else if("Offline prolongation is failed, wait for online prolongation".equals(message))
                    event="event=ONLINE_WAIT reason=OFFLINE_PROLONGATION_FAILED";
                else if("Offline session creation is scheduled".equals(message))
                    event="event=OFFLINE_CREATION_SCHEDULED reason=NATIVE_DELAY";
                else if("Offline session creation is launched".equals(message))
                    event="event=OFFLINE_CREATION_STARTED reason=NATIVE_DELAY_ELAPSED";
                else if("Offline session creation is finished successfully, cancel online session creation".equals(message))
                    event="event=OFFLINE_CREATION_SELECTED reason=OFFLINE_WON_RACE";
                else if("Offline session creation is failed, wait for online session creation".equals(message))
                    event="event=ONLINE_CREATION_WAIT reason=OFFLINE_CREATION_FAILED";
                else if("Online session creation is failed, fallback to offline session creation".equals(message))
                    event="event=OFFLINE_CREATION_FALLBACK reason=ONLINE_CREATION_FAILED";
                // This native message is also reached by an error result when fallback is
                // unavailable. Only the typed result hook below can classify the result.
                else if("Online session creation is completed".equals(message))
                    event="event=ONLINE_CREATION_RETURNED reason=NATIVE_RESULT_UNCLASSIFIED";
                else if("Apply interim offline prolongation and continue online prolongation".equals(message))
                    event="event=OFFLINE_INTERIM_RESULT reason=ONLINE_CONTINUES";
                else if("Offline prolongation is finished successfully, cancel online prolongation".equals(message))
                    event="event=OFFLINE_PROLONGATION_SELECTED reason=OFFLINE_WON_RACE";
            } else if("OfflineWavePrefetchTrigger".equals(tag)) {
                if("canStartOfflineWave failed".equals(message))
                    event="event=PREFETCH_PROBE_FAILED reason=RECOMMENDER_ERROR";
                else if("Timeout canStartOfflineWave".equals(message))
                    event="event=PREFETCH_PROBE_FAILED reason=TIMEOUT";
            }
            return event==null?null:event+" error_kind="+errorKind(failure);
    }
    /** qlx.g reads this native service-availability value before its offline-only gate.
     * It is not Android network validation, a request result, or a playback state. */
    public static void onAvailability(Object value) {
        try { emit(availability(value)); } catch(Throwable ignored) { }
    }
    static String availability(Object value) {
        String state="UNKNOWN";
        if(value instanceof Enum && "as8".equals(value.getClass().getName()))
            state=allowed(((Enum<?>)value).name(),"OUTAGE|WITHOUT_RECOMMENDATIONS|FULL");
        return "event=NATIVE_SERVICE_AVAILABILITY reason="+state;
    }
    /** The completed native online-creation result, before fallback/race selection.
     * A successful result still does not prove that the queue was selected or played. */
    public static void onCreationResult(Object value) {
        try { emit(creationResult(value)); } catch(Throwable ignored) { }
    }
    static String creationResult(Object value) {
        String reason="UNKNOWN_RESULT";
        if(value!=null) {
            String type=value.getClass().getName();
            if("qox".equals(type))reason="QUEUE_RESULT";
            else if("kox".equals(type) || "mox".equals(type))reason="FAILURE_RESULT";
            else if("oox".equals(type))reason="ALTERNATIVE_RESULT";
        }
        return "event=ONLINE_CREATION_RESULT reason="+reason+" queue_mode="+queueMode(value);
    }
    /** Runs only after cr7.m commits its native queue state, including coroutine resume.
     * This proves the mode of that committed result, not subsequent audible playback. */
    public static void onQueueApplied(Object value) {
        try { emit(queueApplied(value)); } catch(Throwable ignored) { }
    }
    static String queueApplied(Object value) {
        return "event=QUEUE_APPLIED reason=NATIVE_STATE_COMMITTED queue_mode="+queueMode(value);
    }
    static String queueMode(Object value) {
        // Exact immutable fields pinned by the native patcher; never read a queue,
        // entity, session ID, Throwable message, toString or native getter.
        try {
            if(value==null)return "UNKNOWN";
            Class<?> type=value.getClass();
            if("qox".equals(type.getName())) {
                Field field=queueOffline;
                if(field==null){field=modeField(type,boolean.class);queueOffline=field;}
                return field.getBoolean(value)?"OFFLINE":"ONLINE";
            }
            if("pox".equals(type.getName())) {
                Field field=prolongMode;
                if(field==null){field=modeField(type,null);prolongMode=field;}
                Object mode=field.get(value);
                if(!(mode instanceof Enum) || !"gox".equals(mode.getClass().getName()))return "UNKNOWN";
                String name=((Enum<?>)mode).name();
                if("Disabled".equals(name))return "ONLINE";
                if("Enabled".equals(name) || "ForceEnabled".equals(name))return "OFFLINE";
            }
        } catch(Throwable ignored) { }
        return "UNKNOWN";
    }
    private static Field modeField(Class<?> owner,Class<?> primitive)throws ReflectiveOperationException {
        Field field=owner.getField("c");int flags=field.getModifiers();
        if(field.getDeclaringClass()!=owner || !Modifier.isPublic(flags) || !Modifier.isFinal(flags)
            || Modifier.isStatic(flags) || (primitive!=null?field.getType()!=primitive:
                !field.getType().isEnum() || !"gox".equals(field.getType().getName())))
            throw new NoSuchFieldException("mode schema");
        return field;
    }
    static String errorKind(Throwable failure) {
        for(int i=0;failure!=null && i<5;i++) {
            if(failure instanceof java.net.UnknownHostException)return "DNS";
            if(failure instanceof java.net.SocketTimeoutException)return "TIMEOUT";
            if(failure instanceof java.net.ConnectException)return "CONNECT";
            if(failure instanceof javax.net.ssl.SSLException)return "TLS";
            if(failure instanceof java.util.concurrent.CancellationException)return "CANCELLED";
            Throwable next=failure.getCause();if(next==failure)break;failure=next;
        }
        return "UNKNOWN";
    }
    static void onCreationDelay(String reason,long nativeDelay,long effectiveDelay) {
        try { if(nativeDelay>=0 && effectiveDelay>=0) emit("event=CREATION_RACE_DELAY reason="+reason
            +" native_delay_ms="+nativeDelay+" effective_delay_ms="+effectiveDelay); }
        catch(Throwable ignored) { }
    }
    private static synchronized void emit(String text) {
        long now=SystemClock.elapsedRealtime(), seq=sequence.incrementAndGet();
        if(!permit(now))return;
        long dropped=suppressed;suppressed=0;
        Log.i("NatroMusicWave","v=1 pid="+Process.myPid()+" elapsed="+now
                +" seq="+seq+" wall="+System.currentTimeMillis()+" "+text+" source_dropped="+dropped);
    }
    private static boolean permit(long elapsed) {
        long next=elapsed/1000;
        if(next!=window){window=next;windowCount=0;}
        if(windowCount<20){windowCount++;return true;}
        if(suppressed<Long.MAX_VALUE)suppressed++;
        return false;
    }
}
