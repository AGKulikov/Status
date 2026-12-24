/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.launcher;

import android.content.Context;
import android.content.ContentProviderClient;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.media.session.MediaSession;
import android.net.Uri;
import android.os.*;
import dezz.status.widget.diagnostics.DiagnosticJournal;
import dezz.status.widget.phone.PhoneConnectionJournal;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

/** Authenticated bootstrap of the paired Music mod; playback remains guarded by Natro. */
final class NatroMusicBootstrap {
    static final String AUTHORITY="ru.yandex.music.natro.bootstrap";
    private static final Uri ENDPOINT=Uri.parse("content://"+AUTHORITY);
    private static final ThreadPoolExecutor IPC=new ThreadPoolExecutor(0,1,30,TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(1),r->new Thread(r,"natro-music-bootstrap"),new ThreadPoolExecutor.AbortPolicy());
    // Diagnostic ConnectivityManager calls can block independently of the
    // required Wi-Fi guard. Drop concurrent samples instead of queuing them.
    private static final ThreadPoolExecutor ROUTE_SAMPLE = new ThreadPoolExecutor(
            0, 1, 10, TimeUnit.SECONDS, new SynchronousQueue<>(),
            r -> new Thread(r, "music-network-sample"), new ThreadPoolExecutor.DiscardPolicy());
    private static volatile Request current;
    private static final AtomicLong REQUEST_NUMBER=new AtomicLong();
    private static final AtomicReference<String> SPARE_ID=new AtomicReference<>();

    /** Local class setup and one single-use correlation ID only. No Context, sessions,
     * player IPC, permissions or deadlines are captured while waiting for connectivity. */
    static void prepareLocal() {
        if (SPARE_ID.get() == null) SPARE_ID.compareAndSet(null, UUID.randomUUID().toString());
    }
    private static String takeId() {
        String spare = SPARE_ID.getAndSet(null);
        return spare != null ? spare : UUID.randomUUID().toString();
    }
    /** During authenticated preparation a retry cannot dispatch anything. Return
     * a single read-only answer; never let this branch create another request.
     * Network loss at acquire/prepare/PLAY still goes through canPrepare and the
     * final send guard. A suspended or expired request must use the regular gate. */
    static boolean preparing() {
        Request request = current;
        return request != null && !request.deferredForWifi && !request.delivered
                && request.allowed();
    }
    static boolean blocksColdPlay() {
        Request request = current;
        // A visible native session is not proof that onGetRoot has returned.
        // Expiry is not readiness either: stay closed until a fresh request returns a token.
        return request != null && !request.delivered && request.permit.getAsBoolean();
    }
    static boolean available(Context context){
        try {
            PackageManager pm=context.getPackageManager();
            ProviderInfo p=pm.resolveContentProvider(AUTHORITY,0);
            return p!=null && p.enabled && p.exported && "ru.yandex.music".equals(p.packageName)
                    && pm.checkSignatures(context.getPackageName(),p.packageName)==PackageManager.SIGNATURE_MATCH;
        }catch(RuntimeException e){return false;}
    }
    static synchronized String request(Context context,BooleanSupplier permit){
        if (!permit.getAsBoolean()) return "permit_revoked";
        Request previous=current;
        boolean resumingWifi = previous != null && previous.deferredForWifi;
        if(!resumingWifi && previous!=null && previous.allowed()) return "bootstrap_scheduled";
        // A dropped network invalidates the token, not a preparation attempt.
        int attempt=previous!=null && previous.permit.getAsBoolean()
                ? previous.attempt+(previous.deferredForWifi?0:1) : 1;
        if(attempt>3) return "attempt_limit";
        // A blocked Binder cannot be interrupted safely. Do not queue expired requests behind it.
        // Wi-Fi can return inside waitForBrowserWifi(), before the old worker
        // unwinds. That worker has already abandoned its token. Serialize one
        // fresh preparation behind it, never reuse the stale session or spend a retry.
        if(!IPC.getQueue().isEmpty() || (IPC.getActiveCount()!=0 && !resumingWifi))
            return "worker_busy";
        if(previous!=null)previous.finish("superseded");
        Request next=new Request(context.getApplicationContext(),permit,attempt);current=next;
        try { IPC.execute(next::prepare); }
        catch(RuntimeException busy){next.finish("worker_busy");return "schedule_rejected";}
        return "bootstrap_scheduled";
    }
    private static final class Request {
        final Context context; final BooleanSupplier permit; final String id=takeId();
        final long number=REQUEST_NUMBER.incrementAndGet();
        final long started=SystemClock.elapsedRealtime();
        final long deadline=started+45000;
        final int attempt;
        volatile boolean active=true, delivered, deferredForWifi;
        // Elapsed timings only. A deadline can finish on the reply thread during provider IPC.
        private volatile long acquisitionMs = -1, prepareCallMs = -1, tokenAfterMs = -1;
        private volatile long dispatchQueueMs = -1, guardWaitMs = -1, sessionCallMs = -1;
        private volatile MediaResumeCommand.Result sessionResult;
        private HandlerThread replies;
        Request(Context c,BooleanSupplier p,int attempt){context=c;permit=p;this.attempt=attempt;}
        boolean allowed(){return active && current==this && permit.getAsBoolean() && SystemClock.elapsedRealtime()<deadline;}
        // A cold HOME can hold the main queue for hundreds of milliseconds after Music is
        // already ready. Receive in order, outside both HOME and the potentially blocked
        // provider IPC worker. Start only after the Wi-Fi and boot guards have opened.
        private synchronized Handler startReplies(){
            if(!active || current!=this)return null;
            replies=new HandlerThread("natro-music-replies");
            replies.start();
            Handler handler=new Handler(replies.getLooper());
            long remaining=deadline-SystemClock.elapsedRealtime();
            if(remaining<=0 || !handler.postDelayed(()->finish("deadline"),remaining)){
                finish("deadline");
                return null;
            }
            return handler;
        }
        /** Avoid launching the provider or preparing an unusable session during a route
         * switch. The final PLAY guard is still mandatory even if these checks passed. */
        private boolean canPrepare(String stage) {
            if(!allowed()){finish("cancelled_"+stage);return false;}
            boolean connected=MediaAutoResumeWifi.connected(context);
            if(!allowed()){finish("cancelled_"+stage);return false;}
            if(connected)return true;
            deferredForWifi=true;
            MediaAutoResumeController.waitForBrowserWifi(context, this::allowed);
            finish("waiting_for_wifi_"+stage);
            return false;
        }
        void prepare(){
            if(!allowed()){finish("cancelled_before_prepare");return;}
            Handler receiver;
            try { receiver=startReplies(); }
            catch(RuntimeException error){finish("reply_queue_"+error.getClass().getSimpleName());return;}
            if(receiver==null)return;
            ResultReceiver callback=new ResultReceiver(receiver){
                @Override protected void onReceiveResult(int code,Bundle data){
                    if(!allowed() || data==null || !id.equals(data.getString("id")))return;
                    if(code==34200){journal(remoteStage(data));return;}
                    if(code!=34201){finish(remoteStage(data));return;}
                    if(delivered || deferredForWifi)return;
                    try {
                        MediaSession.Token token=data.getParcelable("token");
                        if(token==null){finish("missing_token");return;}
                        delivered=true;
                        tokenAfterMs = SystemClock.elapsedRealtime() - started;
                        journal(remoteStage(data));
                        final long queuedAt=SystemClock.elapsedRealtime();
                        IPC.execute(()->{
                            if(!allowed()){finish("cancelled_before_play");return;}
                            // The real dispatch checks Wi-Fi under the execution lock.
                            // Avoid a second synchronous enumeration on the token path.
                            dispatchQueueMs = SystemClock.elapsedRealtime() - queuedAt;
                            observeStage("before_play, dispatch_queue_ms="+dispatchQueueMs);
                            long guardAt = SystemClock.elapsedRealtime();
                            MediaResumeCommand.DispatchTrace trace=MediaAutoResumeController.guardedBrowserDispatch(
                                    context,Request.this::allowed,()->{
                                        long sessionAt = SystemClock.elapsedRealtime();
                                        guardWaitMs = sessionAt - guardAt;
                                        MediaResumeCommand.DispatchTrace result=MediaResumeCommand.playBrowserSession(
                                                context,token,"ru.yandex.music",new BootPlayPermit(Request.this::allowed,
                                                        ()->MediaAutoResumeWifi.connected(context)));
                                        sessionCallMs = SystemClock.elapsedRealtime() - sessionAt;
                                        sessionResult = result.result;
                                        if(result.result==MediaResumeCommand.Result.WAITING_FOR_WIFI) {
                                            deferredForWifi=true;
                                            delivered=false;
                                        }
                                        return result;
                                    });
                            finish(trace==null?"play_cancelled":"play_"+trace.result+":"+trace.detail);
                        });
                    }catch(RuntimeException e){finish("callback_"+e.getClass().getSimpleName());}
                }
            };
            Parcel parcel=Parcel.obtain();
            ContentProviderClient client=null;
            try {
                callback.writeToParcel(parcel,0);parcel.setDataPosition(0);
                observeStage("acquire_started");
                if(!canPrepare("before_acquire"))return;
                long acquisitionAt=SystemClock.elapsedRealtime();
                client=context.getContentResolver().acquireUnstableContentProviderClient(ENDPOINT);
                long acquiredAt=SystemClock.elapsedRealtime();
                acquisitionMs = acquiredAt - acquisitionAt;
                if(!allowed()){finish("cancelled_after_acquire");return;}
                if(client==null){finish("provider_unavailable");return;}
                journal("acquired, acquisition_ms="+(acquiredAt-acquisitionAt));
                // Provider acquisition includes cold Application startup. Start its short
                // preparation budget only now; never extend the overall request/boot permit.
                Bundle args=new Bundle();
                args.putBoolean("progress_v2",true);
                args.putParcelable("callback",ResultReceiver.CREATOR.createFromParcel(parcel));
                observeStage("prepare");
                if(!canPrepare("before_prepare_call"))return;
                long callAt=SystemClock.elapsedRealtime();
                boolean cold = callAt <= 120000;
                // Music 8's one-shot grace is clamped to this preparation deadline.
                // A late native bind must not consume its entire online window.
                // Preserve native cancellation, explicit offline mode and the 45 s cap.
                args.putLong("deadline", Math.min(deadline, callAt + (cold ? 20000 : 15000)));
                args.putBoolean("cold_boot_wave_v1", cold);
                Bundle response=client.call("prepare_v1",id,args);
                prepareCallMs = SystemClock.elapsedRealtime() - callAt;
                if(response==null || !response.getBoolean("accepted"))finish("prepare_rejected");
                else journal("prepare_accepted, call_ms="+prepareCallMs);
            }catch(RemoteException | RuntimeException e){finish("prepare_"+e.getClass().getSimpleName());}
            finally{parcel.recycle();if(client!=null)client.close();}
        }
        String remoteStage(Bundle data) {
            String stage="remote_"+data.getString("stage");
            // Same-kernel monotonic clocks; old Music versions omit these optional fields.
            if(!data.containsKey("source_elapsed_ms"))return stage+", remote_timing=unavailable";
            if(!data.containsKey("preparation_age_ms") || !data.containsKey("phase_ms"))
                return stage+", remote_timing=invalid";
            long now=SystemClock.elapsedRealtime(), source=data.getLong("source_elapsed_ms");
            long age=data.getLong("preparation_age_ms"), phase=data.getLong("phase_ms");
            if(source<started || source>now || now-source>60000 || age<0 || age>60000 || phase<0 || phase>60000)
                return stage+", remote_timing=invalid";
            return stage+", source_elapsed_ms="+source+", preparation_age_ms="+age
                    +", phase_ms="+phase+", phase_scope=previous_reported_stage_or_request"
                    +", callback_delay_ms="+(now-source);
        }
        private void observeStage(String stage) {
            journal(stage);
            if (!DiagnosticJournal.isEnabled()) return;
            long requested = SystemClock.elapsedRealtime();
            try {
                ROUTE_SAMPLE.execute(() -> {
                    if (current != this || !DiagnosticJournal.isEnabled()) return;
                    String network = MediaAutoResumeWifi.snapshot(context);
                    long age = SystemClock.elapsedRealtime() - requested;
                    if (current == this && age >= 0 && age <= 1_000L && DiagnosticJournal.isEnabled())
                        journal("network_sample, requested_at=" + stage + ", read_ms=" + age + "," + network);
                });
            } catch (RuntimeException ignored) { /* Optional evidence cannot block playback. */ }
        }
        void journal(String stage){DiagnosticJournal.infoAsync("music-bootstrap","request_no="+number+", attempt="+attempt+", elapsed_ms="+(SystemClock.elapsedRealtime()-started)+", stage="+stage);}
        // The detailed journal may rotate before export. Retain one local, bounded summary
        // with the boot timeline. Never copy remote stage strings, dispatch details or IDs.
        private void recordTiming(String reason) {
            try {
                String end;
                switch (reason) {
                    case "superseded": case "worker_busy": case "deadline": case "missing_token":
                    case "provider_unavailable": case "prepare_rejected": case "play_cancelled":
                        end = reason;
                        break;
                    default:
                        end = reason.startsWith("cancelled_") ? "cancelled"
                                : reason.startsWith("waiting_for_wifi_") ? "wifi_wait"
                                : reason.startsWith("remote_") ? "remote_failure"
                                : reason.startsWith("play_") ? "dispatch_returned" : "failure";
                }
                PhoneConnectionJournal.append("media-auto-resume",
                        "trace event=paired_bootstrap_finished, attempt=" + attempt
                                + ", end=" + end + ", result=" + (sessionResult == null ? "none" : sessionResult.name())
                                + ", totalMs=" + (SystemClock.elapsedRealtime() - started)
                                + ", acquisitionMs=" + acquisitionMs + ", prepareCallMs=" + prepareCallMs
                                + ", tokenAfterRequestMs=" + tokenAfterMs + ", dispatchQueueMs=" + dispatchQueueMs
                                + ", guardWaitMs=" + guardWaitMs + ", sessionCallMs=" + sessionCallMs
                                + ", audio_output=unobserved");
            } catch (RuntimeException ignored) { /* Optional evidence cannot affect the request. */ }
        }

        synchronized void finish(String reason){
            if(!active)return;
            active=false;
            if(replies!=null){
                replies.quitSafely();
                replies=null;
            }
            recordTiming(reason);
            journal(reason);
        }
    }
}
