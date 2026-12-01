/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.SystemClock;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;
/** Passive existing-permission observer; never grants permissions, runs root or restarts a process. */
public final class SystemProcessDiagnostics {
    private static volatile Context context;
    private static volatile Process reader;
    private static final AtomicBoolean running=new AtomicBoolean();
    private static volatile long generation, nextStart, lastEvent;
    private static volatile String state="not_initialized";
    private static volatile long rateDropped;
    private static volatile long startupCaptured, startupRejected, startupDropped;
    private static final NavigatorStartupTimeline timeline=new NavigatorStartupTimeline();
    private static volatile long navigatorFailureAt = -1;
    public static long navigatorFailureAt(){return navigatorFailureAt;}
    private SystemProcessDiagnostics(){}
    public static void initialize(Context owner){context=owner.getApplicationContext();}
    public static void observeLaunch(Context owner){initialize(owner);poll();}
    public static void navigatorDispatch(Context owner,long attempt,long elapsed){
        try {if(!DiagnosticJournal.isEnabled())return;timeline.dispatch(attempt,elapsed);observeLaunch(owner);}
        catch(Throwable ignored){} // Observation never changes dispatch behavior.
    }
    public static void navigatorEndpoint(String phase){
        try {if(!DiagnosticJournal.isEnabled())return;
            long now=SystemClock.elapsedRealtime();
            DiagnosticJournal.infoAsync("navigator-startup","phase="+phase+", source_elapsed_ms="+now+", "+timeline.launch(now));
        }catch(Throwable ignored){}
    }
    static void disabled(){generation++;Process process=reader;if(process!=null)process.destroy();timeline.clear();state="debug_disabled";}
    static void poll(){
        Context owner=context;long now=SystemClock.uptimeMillis();
        if(owner==null||!DiagnosticJournal.isEnabled()||now<nextStart)return;
        nextStart=now+15000;
        CausalDiagnostics.observe("system-process",state());
        if(running.get())return;
        if(owner.checkSelfPermission("android.permission.READ_LOGS")!=PackageManager.PERMISSION_GRANTED){state="read_logs_missing";return;}
        if(!running.compareAndSet(false,true))return;
        final long expected=++generation;state="starting";
        new Thread(()->read(expected),"diagnostics-system-process").start();
    }
    private static void read(long expected){
        Process process=null;long rateAt=0;int count=0,systemBackfill=0;
        long readerWall=System.currentTimeMillis();
        NavigatorStartupCaptureBudget startupBudget=new NavigatorStartupCaptureBudget(readerWall);
        AnrLogContext anrContext=new AnrLogContext();
        try{
            // Startup may precede diagnostics initialization. Read a bounded current-boot tail.
            double started=(System.currentTimeMillis()-Math.min(SystemClock.elapsedRealtime(),120_000L))/1000d;
            process=new ProcessBuilder("logcat","-b","main","-b","system","-v","epoch","-T","2000","ActivityManager:I","NatroNavStartup:I","*:S").redirectErrorStream(true).start();
            reader=process;
            if(expected!=generation||!DiagnosticJournal.isEnabled())return;
            state="listening";
            DiagnosticJournal.infoAsync("system-process","observer_started; allowlisted_process_lifecycle_and_nav_startup=true; backfill_tail_lines=2000; backfill_max_age_ms=120000; missing_early_record=unknown");
            try(BufferedReader lines=new BufferedReader(new InputStreamReader(process.getInputStream(),StandardCharsets.UTF_8))){
                String line;
                while(expected==generation&&DiagnosticJournal.isEnabled()&&(line=lines.readLine())!=null){
                    String trimmed=line.trim();int space=trimmed.indexOf(' ');if(space<0)continue;
                    double at;try{at=Double.parseDouble(trimmed.substring(0,space));}catch(NumberFormatException ignored){continue;}
                    if(at<started)continue;
                    long now=SystemClock.uptimeMillis();
                    if(now-rateAt>=1000){rateAt=now;count=0;}
                    long sourceWall=(long)(at*1000),age=System.currentTimeMillis()-sourceWall;
                    if(line.contains("NatroNavStartup")) {
                        NavigatorStartupEvent startup=NavigatorStartupEvent.parse(line);
                        if(startup==null||startup.elapsed>SystemClock.elapsedRealtime()+1000L){startupRejected++;continue;}
                        if(!startupBudget.accept(sourceWall,now,startup.phase)){startupDropped++;continue;}
                        startupCaptured++;
                        DiagnosticJournal.infoAsync("navigator-startup",startup.summary+", source_wall_ms="+sourceWall
                                +", source_age_ms="+age+", "+timeline.launch(startup.elapsed));
                        continue;
                    }
                    String detail=anrContext.accept(line);
                    if(detail!=null)DiagnosticJournal.warn("external-anr",detail);
                    SystemProcessEvent.Facts facts=SystemProcessEvent.facts(line);if(facts==null)continue;
                    String event=facts.summary();
                    if(sourceWall<readerWall ? ++systemBackfill>1000 : ++count>20){rateDropped++;continue;}
                    lastEvent=now;
                    if(event.contains("package=ru.yandex.yandexnavi,") &&
                            (event.contains("event=process_killed") || event.contains("event=process_died")))
                        navigatorFailureAt=SystemClock.elapsedRealtime()-Math.max(0L,System.currentTimeMillis()-(long)(at*1000));
                    if(event.contains("event=anr")) {
                        String pkg=event.substring(event.indexOf("package=")+8).split(",")[0];
                        AnrEvidence.capture(context,pkg,(long)(at*1000));
                    }
                    String correlation=facts.name.startsWith("ru.yandex.yandexnavi")
                            ?", "+timeline.launch(SystemClock.elapsedRealtime()-Math.max(0,age))+", dispatch_clock=wall_estimate":"";
                    DiagnosticJournal.warn("system-process",event+", source_wall_ms="+sourceWall+", source_age_ms="+age
                            +", "+timeline.process(facts,sourceWall)+correlation);
                    if(!event.contains("event=process_start"))CausalDiagnostics.capture("external_process_lifecycle",false);
                }
            }
            state="stream_closed";
        }catch(IOException|RuntimeException failure){state="reader_failed:"+CausalDiagnostics.failure(failure);}
        finally{
            if(process!=null)process.destroy();reader=null;running.set(false);
            DiagnosticJournal.warn("system-process","observer_stopped state="+state+", retry_max_ms=15000");
        }
    }
    public static String state(){return "state="+state+", running="+running.get()+", last_event_age_ms="+(lastEvent==0?-1:SystemClock.uptimeMillis()-lastEvent)+", rate_dropped="+rateDropped
            +", nav_startup_captured="+startupCaptured+", nav_startup_rejected="+startupRejected+", nav_startup_rate_dropped="+startupDropped
            +", scope=ActivityManager_allowlist_and_NatroNavStartup; debug_and_READ_LOGS_required=true; early_details_without_new_mod_or_record=unknown; missing_event_is_not_proof_of_alive";}
}
