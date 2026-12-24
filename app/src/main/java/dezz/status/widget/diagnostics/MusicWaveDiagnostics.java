/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.SystemClock;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

/** Passive capture continues after boot PLAY; never binds to or starts Music. */
public final class MusicWaveDiagnostics {
    private static volatile Context context;
    private static volatile Process process;
    private static final AtomicLong generation=new AtomicLong();
    private static final AtomicBoolean running=new AtomicBoolean();
    private static volatile long nextStart, dropped, captured, futureClockEvents, lastNativeElapsed=-1;
    private static volatile String status="not_initialized";
    private static volatile Evidence creation=Evidence.EMPTY, applied=Evidence.EMPTY;
    private static final MusicWaveRecovery recovery = new MusicWaveRecovery();
    private static volatile boolean watchingReturn;
    private static volatile long lastFullSample = -1L;

    /** Temporal proximity only. The native service is sampled during a queue decision.
     * A FULL log line neither signals transport readiness nor grants a playback permit. */
    public static String sampleTiming(long dispatch, long observed) {
        long sample = lastFullSample;
        if (dispatch < 0 || observed < dispatch || sample < dispatch || sample > observed
                || observed - dispatch > 60_000L) return ", full_sample=unknown";
        return ", dispatch_to_last_full_sample_ms=" + (sample - dispatch)
                + ", last_full_sample_to_observation_ms=" + (observed - sample)
                + ", full_sample_scope=temporal_only";
    }
    private static final MusicWaveProvenance provenance=new MusicWaveProvenance();
    private static final LinkedHashSet<String> seen=new LinkedHashSet<>();
    private static long rateWindow=-1, ratePid=-1;
    private static int rateCount;
    private static final Pattern PAYLOAD=Pattern.compile(
        "v=1 pid=[0-9]+ elapsed=[0-9]+ seq=[0-9]+( wall=[0-9]+)? event="
        + "(OFFLINEWAVE_START|OFFLINEWAVE_PREFETCH_TRIGGER|OFFLINEWAVE_ERROR|ONLINE_RETRY_FAILED|ONLINE_RESULT_SELECTED|ONLINE_MIGRATION_STARTED|OFFLINE_FALLBACK|ONLINE_WAIT|PREFETCH_PROBE_FAILED|NATIVE_SERVICE_AVAILABILITY|ONLINE_CREATION_RESULT|OFFLINE_CREATION_SCHEDULED|OFFLINE_CREATION_STARTED|OFFLINE_CREATION_SELECTED|ONLINE_CREATION_WAIT|OFFLINE_CREATION_FALLBACK|ONLINE_CREATION_RETURNED|OFFLINE_INTERIM_RESULT|OFFLINE_PROLONGATION_SELECTED|QUEUE_APPLIED|CREATION_RACE_DELAY)"
        + " reason=(UNKNOWN|UNSPECIFIED_NATIVE_ERROR|Prolongation|SkipToOffline|CreateQueueWithSeeds|CreateQueueWithPassiveSession|LOW_RATIO|PREFETCH_FAILED|ABOVE_THRESHOLD|OFFLINE_UNAVAILABLE|RECOMMENDER_ERROR|TIMEOUT|KEEP_OFFLINE_RESULT|ONLINE_PROLONGATION_COMPLETED|ONLINE_SESSION_AVAILABLE|ONLINE_PROLONGATION_FAILED|OFFLINE_PROLONGATION_FAILED|OUTAGE|WITHOUT_RECOMMENDATIONS|FULL|QUEUE_RESULT|FAILURE_RESULT|ALTERNATIVE_RESULT|UNKNOWN_RESULT|NATIVE_DELAY|NATIVE_DELAY_ELAPSED|OFFLINE_WON_RACE|OFFLINE_CREATION_FAILED|ONLINE_CREATION_FAILED|NATIVE_RESULT_UNCLASSIFIED|ONLINE_CONTINUES|NATIVE_STATE_COMMITTED|NATIVE_UNCHANGED|BUDGET_USED|NOT_ARMED|BOOT_WINDOW_EXPIRED|NATIVE_DELAY_UNREVIEWED|NETWORK_UNVERIFIED|COLD_BOOT_VALIDATED_GRACE)"
        + "( queue_mode=(ONLINE|OFFLINE|UNKNOWN))?"
        + "( decision=(SWITCHED|KEPT_ONLINE|UNKNOWN))?"
        + "( thresholdType=(RATIO|PREFETCHED_DURATION_MS|UNKNOWN))?"
        + "( (prefetchRatio|threshold|offlineBatchWaitMs|native_delay_ms|effective_delay_ms)=[0-9]+)*"
        + "( error_kind=(UNKNOWN|DNS|TIMEOUT|CONNECT|TLS|CANCELLED))?"
        + "( source_dropped=[0-9]+)?");
    private MusicWaveDiagnostics() {}
    public static void initialize(Context owner){context=owner.getApplicationContext();}
    public static synchronized String state(){long now=SystemClock.elapsedRealtime();return "state="+status+", running="+running.get()+", captured="+captured
            +", rate_dropped="+dropped+", future_clock_events="+futureClockEvents+", last_native_elapsed_ms="+lastNativeElapsed
            +provenance.describe(now)+creation.describe("creation",now)+applied.describe("applied",now)
            +", "+recovery.describe()
            +", scope=native_music_hooks, tail_lines=2000, rate_limit=native_pid_second, ring_rotation_loss_possible=true"
            +", transport=logcat_not_authenticated, no_events_is_not_online=true"
            +", creation_result_is_not_playback=true, applied_queue_is_not_current_playback=true"
            +", native_service_availability_is_not_network_validation=true";}
    private static final class Evidence {
        static final Evidence EMPTY=new Evidence("NONE","UNKNOWN",-1,-1,-1);
        final String result,mode;final long pid,elapsed,received;
        Evidence(String r,String m,long p,long e,long at){result=r;mode=m;pid=p;elapsed=e;received=at;}
        String describe(String name,long now){return ", last_"+name+"_result="+result+", last_"+name+"_queue_mode="+mode
            +", last_"+name+"_pid="+pid+", last_"+name+"_elapsed_ms="+elapsed
            +", last_"+name+"_age_ms="+(elapsed<0 || elapsed>now?-1:now-elapsed)
            +provenance.describeEvidence(name,pid,elapsed,received); }
    }
    private static String token(String payload,String key,String absent){
        int start=payload.indexOf(" "+key+"=");if(start<0)return absent;start+=key.length()+2;
        int end=payload.indexOf(' ',start);return payload.substring(start,end<0?payload.length():end);
    }
    static synchronized void disabled(){
        generation.incrementAndGet();
        lastFullSample = -1L;
        recovery.interrupt("READER_STOPPED",SystemClock.elapsedRealtime());
        watchingReturn=false;
        Process owner=process;if(owner!=null)owner.destroy();status="debug_disabled";
    }

    private static void publishReturn(long priorRevision) {
        if (priorRevision == recovery.revision()) return;
        watchingReturn = recovery.watching();
        String summary = recovery.describe();
        DiagnosticJournal.infoAsync("music-wave-return",summary);
        CausalDiagnostics.observe("music-wave-return",summary);
    }

    static synchronized void networkSample(long expected, long ticket, long requested,
                                           long now, Object network, int mask, boolean validated) {
        if (expected != generation.get() || !DiagnosticJournal.isEnabled()) return;
        long before = recovery.revision();
        recovery.network(ticket,requested,now,network,mask,validated);
        publishReturn(before);
    }

    static void pollReturn(Context owner) {
        if (!watchingReturn) return;
        long now = SystemClock.elapsedRealtime();
        long expected, ticket;
        synchronized (MusicWaveDiagnostics.class) {
            if (!DiagnosticJournal.isEnabled()) return;
            expected = generation.get();
            long before = recovery.revision();
            ticket = recovery.request(now);
            publishReturn(before);
        }
        if (ticket >= 0) MusicWaveNetwork.request(owner,expected,ticket,now);
    }

    private static synchronized void readerEnded(long expected) {
        if (expected != generation.get() || !DiagnosticJournal.isEnabled()) return;
        long before = recovery.revision();
        recovery.interrupt("READER_STOPPED",SystemClock.elapsedRealtime());
        publishReturn(before);
    }
    static void poll(){
        Context owner=context;
        if(owner==null || !DiagnosticJournal.isEnabled())return;
        pollReturn(owner);
        if(SystemClock.uptimeMillis()<nextStart)return;
        nextStart=SystemClock.uptimeMillis()+15000;
        if(running.get())return;
        if(owner.checkSelfPermission("android.permission.READ_LOGS")!=PackageManager.PERMISSION_GRANTED){status="read_logs_missing";return;}
        if(!running.compareAndSet(false,true))return;
        long expected=generation.incrementAndGet();status="starting";
        new Thread(()->read(expected),"diagnostics-music-wave").start();
    }
    static String parse(String line){
        if(line==null || line.length()>1000)return null;
        int at=line.indexOf("NatroMusicWave:");if(at<0)return null;
        String payload=line.substring(at+15).trim();
        return PAYLOAD.matcher(payload).matches()?payload:null;
    }
    /** Exact production ingestion path, also exercised by the ZIP export test. */
    static synchronized boolean captureLine(String line,long expected){
        if(expected!=generation.get() || !DiagnosticJournal.isEnabled())return false;
        String payload=parse(line);if(payload==null || seen.contains(payload))return false;
        long nativeElapsed, pid, sequence;
        int start=payload.indexOf(" elapsed=")+9;
        try{
            nativeElapsed=Long.parseLong(payload.substring(start,payload.indexOf(' ',start)));
            pid=Long.parseLong(payload.substring(8,payload.indexOf(" elapsed=")));
            sequence=Long.parseLong(token(payload,"seq","-1"));
        }
        catch(NumberFormatException ignored){return false;}
        seen.add(payload);if(seen.size()>2048)seen.remove(seen.iterator().next());
        // A logcat tail replays many seconds at once after boot/reconnect. Rate-limiting
        // by arrival time used to discard the transition at the end of that tail.
        long sourceWindow=nativeElapsed/1000;
        if(sourceWindow!=rateWindow || pid!=ratePid){rateWindow=sourceWindow;ratePid=pid;rateCount=0;}
        if(++rateCount>20){dropped++;return false;}
        long receivedAt=SystemClock.elapsedRealtime();
        boolean validClock=nativeElapsed<=receivedAt;
        if(validClock){
            lastNativeElapsed=Math.max(lastNativeElapsed,nativeElapsed);
            provenance.observe(pid,nativeElapsed,receivedAt);
        }else futureClockEvents++;
        String event=token(payload,"event","");
        if (validClock && "NATIVE_SERVICE_AVAILABILITY".equals(event)
                && "FULL".equals(token(payload,"reason","")) && nativeElapsed >= lastFullSample)
            lastFullSample=nativeElapsed;
        Evidence evidence=new Evidence(token(payload,"reason","UNKNOWN_RESULT"),token(payload,"queue_mode","UNKNOWN"),pid,nativeElapsed,receivedAt);
        // Preserve typed evidence independently of subsequent unclassified native text.
        // Older logcat replay must not rewind either observation or imply a live session.
        if(validClock && "ONLINE_CREATION_RESULT".equals(event) && nativeElapsed>=creation.elapsed){
            creation=evidence;CausalDiagnostics.observe("music-wave-creation",payload);
        }
        if(validClock && "QUEUE_APPLIED".equals(event) && nativeElapsed>=applied.elapsed){
            applied=evidence;CausalDiagnostics.observe("music-wave-applied",payload);
        }
        captured++;
        DiagnosticJournal.infoAsync("music-wave",payload);
        CausalDiagnostics.observe("music-wave",payload);
        if (validClock) {
            long before = recovery.revision();
            recovery.nativeEvent(pid,nativeElapsed,sequence,!"0".equals(token(payload,"source_dropped","0")),
                    receivedAt,event,evidence.result,evidence.mode);
            publishReturn(before);
        }
        return true;
    }
    static long captureGeneration(){return generation.get();}
    private static void read(long expected){
        Process owned=null;
        try{
            owned=new ProcessBuilder("logcat","-b","main","-v","epoch","-T","2000","NatroMusicWave:I","*:S").redirectErrorStream(true).start();
            process=owned;if(generation.get()!=expected || !DiagnosticJournal.isEnabled())return;
            status="listening";
            try(BufferedReader reader=new BufferedReader(new InputStreamReader(owned.getInputStream(),StandardCharsets.UTF_8))){
                String line;
                while(expected==generation.get() && DiagnosticJournal.isEnabled() && (line=reader.readLine())!=null)
                    captureLine(line,expected);
            }
            if(generation.get()==expected)status="stream_closed";
        }catch(IOException|RuntimeException error){if(generation.get()==expected)status="reader_failed:"+error.getClass().getSimpleName();}
        finally{if(owned!=null)owned.destroy();process=null;readerEnded(expected);running.set(false);}
    }
}
