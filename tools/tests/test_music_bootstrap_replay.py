"""Compile the production coordinator and replay slow IPC, expiry and duplicate callbacks."""
import subprocess
import tempfile
import unittest
from pathlib import Path
ROOT = Path(__file__).resolve().parents[2]

class MusicBootstrapReplayTest(unittest.TestCase):
 @classmethod
 def setUpClass(cls):
  cls.tmp=tempfile.TemporaryDirectory(); cls.root=Path(cls.tmp.name)
  sources={
   'dezz/status/widget/launcher/MediaAutoResumeWifi.java':'''package dezz.status.widget.launcher;
    public final class MediaAutoResumeWifi {
     public static volatile boolean online=true;
     public static boolean connected(android.content.Context c){return online;}
     static Runnable sample=()->{};
     public static String snapshot(android.content.Context c){sample.run();return "fixture_network_snapshot";}
    }''',
   'android/os/SystemClock.java':'package android.os; public class SystemClock {public static volatile long now; public static long elapsedRealtime(){return now;}}',
   'android/os/Looper.java':'''package android.os; import java.util.concurrent.*;
    public class Looper {
     static final Looper MAIN=new Looper("main");
     final ScheduledThreadPoolExecutor queue;
     Looper(String name){
      queue=new ScheduledThreadPoolExecutor(1,r->new Thread(r,name));
      queue.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
     }
     public static Looper getMainLooper(){return MAIN;}
    }''',
   'android/os/HandlerThread.java':'''package android.os;
    public class HandlerThread {
     private final Looper looper;
     public HandlerThread(String name){looper=new Looper(name);}
     public void start(){looper.queue.prestartCoreThread();}
     public Looper getLooper(){return looper;}
     public boolean quitSafely(){looper.queue.shutdown();return true;}
    }''',
   'android/os/Handler.java':'''package android.os; import java.util.concurrent.*;
    public class Handler {
     public final Looper looper;
     public Handler(Looper l){looper=l;}
     public boolean postDelayed(Runnable r,long d){
      try{looper.queue.schedule(r,d,TimeUnit.MILLISECONDS);return true;}
      catch(RejectedExecutionException closed){return false;}
     }
     public boolean stopped(){return looper.queue.isTerminated();}
    }''',
   'android/os/RemoteException.java':'package android.os; public class RemoteException extends Exception {}',
   'android/os/Bundle.java':'''package android.os; public class Bundle extends java.util.HashMap<String,Object> {
    public void putLong(String k,long v){put(k,v);} public long getLong(String k){return (Long)get(k);}
    public void putParcelable(String k,Object v){put(k,v);} public <T>T getParcelable(String k){return (T)get(k);}
    public void putBoolean(String k,boolean v){put(k,v);}
    public String getString(String k){return (String)get(k);} public boolean getBoolean(String k){return Boolean.TRUE.equals(get(k));}}''',
   'android/os/Parcel.java':'package android.os; public class Parcel {Object value; public static Parcel obtain(){return new Parcel();} public void setDataPosition(int i){} public void recycle(){}}',
   'android/os/ResultReceiver.java':'''package android.os; public class ResultReceiver {
    public final Handler handler;
    public ResultReceiver(Handler h){handler=h;} protected void onReceiveResult(int c,Bundle b){}
    public void send(int c,Bundle b){handler.postDelayed(()->onReceiveResult(c,b),0);}
    public void writeToParcel(Parcel p,int f){p.value=this;} public static Creator CREATOR=new Creator();
    public static class Creator {public ResultReceiver createFromParcel(Parcel p){return (ResultReceiver)p.value;}}}''',
   'android/net/Uri.java':'package android.net; public class Uri {public static Uri parse(String s){return new Uri();}}',
   'android/media/session/MediaSession.java':'package android.media.session; public class MediaSession {public static class Token{}}',
   'android/content/pm/ProviderInfo.java':'package android.content.pm; public class ProviderInfo {public boolean enabled,exported;public String packageName;}',
   'android/content/pm/PackageManager.java':'package android.content.pm; public class PackageManager {public static int SIGNATURE_MATCH=0;public ProviderInfo resolveContentProvider(String s,int f){return null;} public int checkSignatures(String a,String b){return 0;}}',
   'android/content/Context.java':'''package android.content; public class Context {
    public ContentResolver resolver=new ContentResolver(); public Context getApplicationContext(){return this;}
    public android.content.pm.PackageManager getPackageManager(){return new android.content.pm.PackageManager();}
    public String getPackageName(){return "ru.natro.statuswidget";} public ContentResolver getContentResolver(){return resolver;}}''',
   'android/content/ContentResolver.java':'''package android.content; public class ContentResolver {
    public Runnable acquire=()->{}; public ContentProviderClient client=new ContentProviderClient();
    public ContentProviderClient acquireUnstableContentProviderClient(android.net.Uri u){acquire.run();return client;}}''',
   'android/content/ContentProviderClient.java':'''package android.content; import android.os.*; public class ContentProviderClient {
    public volatile int calls;public volatile boolean closed;public Bundle args;public String id;
    public Bundle call(String m,String id,Bundle args)throws RemoteException {this.args=args;this.id=id;calls++;Bundle b=new Bundle();b.put("accepted",true);return b;}
    public void close(){closed=true;}}''',
   'dezz/status/widget/phone/PhoneConnectionJournal.java':'''package dezz.status.widget.phone;
    public class PhoneConnectionJournal {
      public static boolean fail;
      public static java.util.List<String> lines=new java.util.concurrent.CopyOnWriteArrayList<>();
      public static void append(String component,String line){
       if(fail)throw new IllegalStateException();
       lines.add(component+":"+line);
      }
    }''',
   'dezz/status/widget/diagnostics/DiagnosticJournal.java':'package dezz.status.widget.diagnostics; public class DiagnosticJournal {public static boolean isEnabled(){return true;} public static java.util.List<String> lines=new java.util.concurrent.CopyOnWriteArrayList<>();public static void infoAsync(String c,String m){lines.add(m);}}',
   'dezz/status/widget/launcher/MediaResumeCommand.java':'''package dezz.status.widget.launcher; public class MediaResumeCommand {
    static volatile int plays;static volatile String playThread;
    enum Result { SESSION_COMMAND, WAITING_FOR_WIFI, WAITING_FOR_SESSION }
    static class DispatchTrace{Result result=Result.SESSION_COMMAND;String detail="test";}
    static DispatchTrace playBrowserSession(android.content.Context c,android.media.session.MediaSession.Token t,String p,java.util.function.BooleanSupplier permit){
     DispatchTrace result=new DispatchTrace();
     if(BootPlayPermit.beforePlay(permit)==BootPlayPermit.Decision.WAIT_FOR_WIFI){
      result.result=Result.WAITING_FOR_WIFI;return result;
     }
     playThread=Thread.currentThread().getName();plays++;return result;}}''',
   'dezz/status/widget/launcher/MediaAutoResumeController.java':'''package dezz.status.widget.launcher;public class MediaAutoResumeController {
    static volatile int waits;
    static Runnable onWait=()->{};
    static void waitForBrowserWifi(android.content.Context c,java.util.function.BooleanSupplier p){
      if(p.getAsBoolean()) { waits++; onWait.run(); }
    }
    static MediaResumeCommand.DispatchTrace guardedBrowserDispatch(android.content.Context c,java.util.function.BooleanSupplier p,java.util.function.Supplier<MediaResumeCommand.DispatchTrace>d){return p.getAsBoolean()?d.get():null;}}''',
   'dezz/status/widget/launcher/Replay.java':r'''package dezz.status.widget.launcher;
import dezz.status.widget.phone.PhoneConnectionJournal;
import android.content.*;import android.os.*;import java.lang.reflect.*;import java.util.concurrent.*;import java.util.concurrent.atomic.*;
public class Replay {
 static Object req;static Context context=new Context();static AtomicBoolean permit=new AtomicBoolean(true);
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 static Object request(int attempt)throws Exception{
  Class<?> c=Class.forName("dezz.status.widget.launcher.NatroMusicBootstrap$Request");
  Constructor<?> ctor=c.getDeclaredConstructors()[0];ctor.setAccessible(true);
  Object r=ctor.newInstance(context,(java.util.function.BooleanSupplier)permit::get,attempt);
  Field f=NatroMusicBootstrap.class.getDeclaredField("current");f.setAccessible(true);f.set(null,r);return r;
 }
 static void invoke(Object r,String name)throws Exception{Method m=r.getClass().getDeclaredMethod(name);m.setAccessible(true);m.invoke(r);}
 static void finish(Object r)throws Exception{Method m=r.getClass().getDeclaredMethod("finish",String.class);m.setAccessible(true);m.invoke(r,"test_failure");}
 static void callback(ContentProviderClient c)throws Exception{
  Bundle b=new Bundle();b.put("id",c.id);b.putParcelable("token",new android.media.session.MediaSession.Token());
  ((ResultReceiver)c.args.getParcelable("callback")).send(34201,b);
 }
 static Handler replies(){return ((ResultReceiver)context.resolver.client.args.getParcelable("callback")).handler;}
 static void flushReplies()throws Exception{
  CountDownLatch flushed=new CountDownLatch(1);
  check(replies().postDelayed(flushed::countDown,0) && flushed.await(2,TimeUnit.SECONDS),"reply not processed");
 }
 static void await(java.util.function.BooleanSupplier p)throws Exception{long end=System.nanoTime()+2_000_000_000L;while(!p.getAsBoolean()&&System.nanoTime()<end)Thread.sleep(5);check(p.getAsBoolean(),"worker timeout");}
 public static void main(String[] a)throws Exception{
  try{
   switch(a[0]){
    case "retained_timing":
     req=request(1);context.resolver.acquire=()->SystemClock.now=2000;invoke(req,"prepare");
     SystemClock.now=4732;
     callback(context.resolver.client);
     await(()->PhoneConnectionJournal.lines.size()==1);
     finish(req);
     String summary=PhoneConnectionJournal.lines.get(0);
     check(PhoneConnectionJournal.lines.size()==1 && MediaResumeCommand.plays==1,"one request and one terminal sample");
     check(summary.contains("event=paired_bootstrap_finished") && summary.contains("end=dispatch_returned")
         && summary.contains("result=SESSION_COMMAND") && summary.contains("acquisitionMs=2000")
         && summary.contains("tokenAfterRequestMs=4732") && summary.contains("sessionCallMs=0")
         && summary.contains("audio_output=unobserved"),"incorrect terminal timing");
     check(!summary.contains(context.resolver.client.id) && !summary.contains("test"),"no token or dispatch details");
     break;
    case "retained_failure":
     req=request(1);invoke(req,"prepare");
     Bundle rejection=new Bundle();rejection.put("id",context.resolver.client.id);rejection.put("stage","private_stage");
     ((ResultReceiver)context.resolver.client.args.getParcelable("callback")).send(34202,rejection);
     await(()->PhoneConnectionJournal.lines.size()==1);
     String failed=PhoneConnectionJournal.lines.get(0);
     check(failed.contains("end=remote_failure") && failed.contains("tokenAfterRequestMs=-1")
         && failed.contains("sessionCallMs=-1") && !failed.contains("private_stage") && MediaResumeCommand.plays==0,
         "unavailable milestones or remote stage leakage");
     break;
    case "timing_failure":
     PhoneConnectionJournal.fail=true;
     req=request(1);invoke(req,"prepare");callback(context.resolver.client);
     await(()->dezz.status.widget.diagnostics.DiagnosticJournal.lines.toString().contains("play_SESSION_COMMAND"));
     check(MediaResumeCommand.plays==1 && replies().stopped(),"sink cannot affect dispatch or teardown");
     break;
    case "slow_network_diagnostic":
     CountDownLatch releaseSample=new CountDownLatch(1), enteredSample=new CountDownLatch(1);
     java.util.concurrent.atomic.AtomicBoolean stalled=new java.util.concurrent.atomic.AtomicBoolean();
     MediaAutoResumeWifi.sample=()->{
       enteredSample.countDown();
       try { if(!releaseSample.await(5,TimeUnit.SECONDS))stalled.set(true); }
       catch(InterruptedException ex){Thread.currentThread().interrupt();}
     };
     req=request(1);invoke(req,"prepare");
     check(enteredSample.await(2,TimeUnit.SECONDS),"sample entered");
     callback(context.resolver.client);
     await(()->MediaResumeCommand.plays==1);
     check(!stalled.get() && releaseSample.getCount()==1,"slow diagnostics must not delay PLAY");
     releaseSample.countDown();break;
    case "local":
     AtomicInteger acquisitions=new AtomicInteger();
     context.resolver.acquire=acquisitions::incrementAndGet;
     NatroMusicBootstrap.prepareLocal();NatroMusicBootstrap.prepareLocal();
     check(acquisitions.get()==0 && context.resolver.client.calls==0 && MediaResumeCommand.plays==0,
           "local preparation cannot start player or prepare its session");
     check(!NatroMusicBootstrap.blocksColdPlay(),"local preparation cannot reserve a request");
     SystemClock.now=170000; // wait longer than both the request and cold-start windows
     req=request(1);invoke(req,"prepare");String first=context.resolver.client.id;
     check(context.resolver.client.args.getLong("deadline")==185000,"fresh deadline after waiting");
     check(!context.resolver.client.args.getBoolean("cold_boot_wave_v1"),"no stale cold flag");
     finish(req);req=request(2);invoke(req,"prepare");
     check(acquisitions.get()==2 && !first.equals(context.resolver.client.id),"correlation ID consumed once");
     String log=dezz.status.widget.diagnostics.DiagnosticJournal.lines.toString();
     check(log.contains("request_no=1") && log.contains("request_no=2")
            && !log.contains(first) && !log.contains(context.resolver.client.id),"no wire IDs in retained logs");
     break;
    case "wave_handover":
     SystemClock.now=18774;req=request(1);context.resolver.acquire=()->SystemClock.now=21429;
     invoke(req,"prepare");
     check(context.resolver.client.args.getBoolean("cold_boot_wave_v1"),"cold window must be armed");
     check(context.resolver.client.args.getLong("deadline")==41429,"20 s Music 8 provider budget");
     check(context.resolver.client.args.getLong("deadline")-36054>=5000,"room at Wi-Fi return");
     check(MediaResumeCommand.plays==0,"window cannot issue PLAY");break;
    case "reconnect_during_wait":
    case "manual_during_wait":
     boolean pause=a[0].equals("manual_during_wait");
     AtomicInteger acquisitionsAfterDrop=new AtomicInteger();
     context.resolver.acquire=()->{
       if(acquisitionsAfterDrop.incrementAndGet()==1)MediaAutoResumeWifi.online=false;
     };
     AtomicReference<String> rearmed=new AtomicReference<>();
     MediaAutoResumeController.onWait=()->{
       MediaAutoResumeWifi.online=true;
       rearmed.set(NatroMusicBootstrap.request(context,permit::get));
       if(pause)permit.set(false);
     };
     check(NatroMusicBootstrap.request(context,permit::get).equals("bootstrap_scheduled"),"first prepare");
     await(()->rearmed.get()!=null && context.resolver.client.closed);
     check("bootstrap_scheduled".equals(rearmed.get()),"worker lost Wi-Fi wake");
     if(pause){
       await(()->dezz.status.widget.diagnostics.DiagnosticJournal.lines.toString().contains("cancelled_before_prepare"));
       check(context.resolver.client.calls==0 && MediaResumeCommand.plays==0,"pause must revoke queued work");
     } else {
       await(()->context.resolver.client.calls==1);
       check(acquisitionsAfterDrop.get()==2 && MediaAutoResumeController.waits==1,"one fresh prepare");
       callback(context.resolver.client);await(()->MediaResumeCommand.plays==1);
       check(MediaResumeCommand.plays==1,"one PLAY after prompt handover");
     }
     break;
    case "cold":
     req=request(1);context.resolver.acquire=()->SystemClock.now=30000;invoke(req,"prepare");
     check(NatroMusicBootstrap.blocksColdPlay(),"native session must not bypass pending preparation");
     check(context.resolver.client.calls==1,"cold startup must still prepare");
     check(context.resolver.client.args.getLong("deadline")==45000,"fresh short budget, bounded overall");
     check(context.resolver.client.closed,"provider released");break;
    case "expired":
     req=request(1);context.resolver.acquire=()->SystemClock.now=45000;invoke(req,"prepare");
     check(NatroMusicBootstrap.blocksColdPlay(),"expiry does not make the native session ready");
     check(context.resolver.client.calls==0,"expired acquisition cannot prepare");check(context.resolver.client.closed,"release late provider");break;
    case "manual":
     req=request(1);context.resolver.acquire=()->permit.set(false);invoke(req,"prepare");
     check(!NatroMusicBootstrap.blocksColdPlay(),"manual cancellation releases the cold-start barrier");
     check(context.resolver.client.calls==0,"manual cancellation");break;
    case "late":
     req=request(1);invoke(req,"prepare");ContentProviderClient old=context.resolver.client;
     request(2);callback(old);flushReplies();check(MediaResumeCommand.plays==0,"old callback cannot play");break;
    case "duplicate":
     req=request(1);invoke(req,"prepare");callback(context.resolver.client);callback(context.resolver.client);
     await(()->replies().stopped());
     check(!NatroMusicBootstrap.blocksColdPlay(),"valid token releases preparation barrier");
     check(MediaResumeCommand.plays==1,"duplicate PLAY");break;
    case "blocked_main":
     CountDownLatch blocked=new CountDownLatch(1),unblock=new CountDownLatch(1);
     new Handler(Looper.getMainLooper()).postDelayed(()->{
      blocked.countDown();try{unblock.await();}catch(InterruptedException e){throw new RuntimeException(e);}
     },0);
     check(blocked.await(2,TimeUnit.SECONDS),"main queue was not stalled");
     SystemClock.now=32851;
     req=request(1);invoke(req,"prepare");
     check(replies().looper!=Looper.getMainLooper(),"ready is not queued behind HOME");
     SystemClock.now=33697;
     callback(context.resolver.client);
     await(()->replies().stopped());
     check(MediaResumeCommand.plays==1 && "natro-music-bootstrap".equals(MediaResumeCommand.playThread),
           "one guarded PLAY via IPC while main queue remains blocked");
     unblock.countDown();break;
    case "queued_cancel":
    case "queued_expiry":
     req=request(1);invoke(req,"prepare");
     CountDownLatch resume=new CountDownLatch(1);
     replies().postDelayed(()->{try{resume.await();}catch(InterruptedException e){throw new RuntimeException(e);}},0);
     callback(context.resolver.client);
     if("queued_cancel".equals(a[0]))permit.set(false);else SystemClock.now=45000;
     resume.countDown();flushReplies();
     check(MediaResumeCommand.plays==0,"late replies cannot dispatch");
     finish(req);await(()->replies().stopped());break;
    case "progress":
     req=request(1);invoke(req,"prepare");Bundle progress=new Bundle();progress.put("id",context.resolver.client.id);progress.put("stage","native_bound");
     ((ResultReceiver)context.resolver.client.args.getParcelable("callback")).send(34200,progress);
     flushReplies();check(NatroMusicBootstrap.blocksColdPlay(),"progress is not readiness");
     callback(context.resolver.client);await(()->MediaResumeCommand.plays==1);break;
    case "source_timing":
     req=request(1);context.resolver.acquire=()->SystemClock.now=2000;invoke(req,"prepare");
     check(dezz.status.widget.diagnostics.DiagnosticJournal.lines.toString().contains("acquisition_ms=2000"),"provider acquisition timing");
     Bundle timing=new Bundle();timing.put("id",context.resolver.client.id);timing.put("stage","native_bound");
     timing.putLong("source_elapsed_ms",2500);timing.putLong("preparation_age_ms",500);timing.putLong("phase_ms",350);SystemClock.now=2800;
     ((ResultReceiver)context.resolver.client.args.getParcelable("callback")).send(34200,timing);
     flushReplies();String timingLog=dezz.status.widget.diagnostics.DiagnosticJournal.lines.toString();
     check(timingLog.contains("callback_delay_ms=300") && timingLog.contains("phase_ms=350"),"source phase separate from delivery");
     check(MediaResumeCommand.plays==0 && NatroMusicBootstrap.blocksColdPlay(),"timing is not permission to play");
     timing.putLong("source_elapsed_ms",3000);
     ((ResultReceiver)context.resolver.client.args.getParcelable("callback")).send(34200,timing);
     flushReplies();check(dezz.status.widget.diagnostics.DiagnosticJournal.lines.toString().contains("remote_timing=invalid"),"future clock rejected");break;
    case "partial_timing":
     req=request(1);invoke(req,"prepare");Bundle partial=new Bundle();partial.put("id",context.resolver.client.id);partial.put("stage","native_bound");
     partial.putLong("source_elapsed_ms",0);
     ((ResultReceiver)context.resolver.client.args.getParcelable("callback")).send(34200,partial);
     flushReplies();check(dezz.status.widget.diagnostics.DiagnosticJournal.lines.toString().contains("remote_timing=invalid"),"missing duration is not measured zero");
     check(NatroMusicBootstrap.blocksColdPlay(),"partial diagnostics do not grant readiness");break;
    case "missing_token":
     req=request(1);invoke(req,"prepare");Bundle missing=new Bundle();missing.put("id",context.resolver.client.id);
     ((ResultReceiver)context.resolver.client.args.getParcelable("callback")).send(34201,missing);
     await(()->replies().stopped());
     check(NatroMusicBootstrap.blocksColdPlay(),"missing token cannot release barrier");check(MediaResumeCommand.plays==0,"no token no play");break;
    case "wifi_before_acquire":
    case "wifi_during_acquire":
     AtomicInteger opens=new AtomicInteger();
     context.resolver.acquire=()->{opens.incrementAndGet();MediaAutoResumeWifi.online=false;};
     boolean initiallyOnline=a[0].equals("wifi_during_acquire");
     MediaAutoResumeWifi.online=initiallyOnline;
     req=request(3);invoke(req,"prepare");
     check(MediaAutoResumeController.waits==1,"no Wi-Fi wait requested");
     check(opens.get()==(initiallyOnline?1:0),"provider started while offline");
     check(!initiallyOnline || context.resolver.client.closed,"provider not closed after Wi-Fi loss");
     check(context.resolver.client.calls==0 && MediaResumeCommand.plays==0,"prepared or played offline");
     check(NatroMusicBootstrap.blocksColdPlay(),"unprepared session incorrectly allowed");
     context.resolver.acquire=()->{};MediaAutoResumeWifi.online=true;
     check(NatroMusicBootstrap.request(context,permit::get).equals("bootstrap_scheduled"),"Wi-Fi loss spent retry");
     await(()->context.resolver.client.calls==1);
     callback(context.resolver.client);await(()->MediaResumeCommand.plays==1);
     check(MediaResumeCommand.plays==1,"one fresh PLAY expected");break;
    case "wifi_lost":
     req=request(3);invoke(req,"prepare");MediaAutoResumeWifi.online=false;
     callback(context.resolver.client);await(()->replies().stopped());
     check(MediaResumeCommand.plays==0,"offline callback played");
     check(NatroMusicBootstrap.blocksColdPlay(),"expired token must not clear barrier");
     MediaAutoResumeWifi.online=true;
     await(()->NatroMusicBootstrap.request(context,permit::get).equals("bootstrap_scheduled"));
     await(()->context.resolver.client.calls==2);
     callback(context.resolver.client);await(()->MediaResumeCommand.plays==1);
     check(MediaResumeCommand.plays==1,"one fresh token after Wi-Fi reconnected");break;
    case "retry":
     req=request(1);finish(req);check(NatroMusicBootstrap.request(context,permit::get).equals("bootstrap_scheduled"),"retry admitted");
     await(()->context.resolver.client.calls==1);break;
    case "limit":
     req=request(3);finish(req);check(NatroMusicBootstrap.request(context,permit::get).equals("attempt_limit"),"bounded retries");break;
    case "preparation_timer":
     req=request(3);invoke(req,"prepare");
     MediaAutoResumeWifi.online=false;
     // The two backup timers can deliver the same tick. Neither may move
     // the second deadline, spend a PLAY attempt, or create another request.
     SystemClock.now=2000;
     PreparationTimer.tick(context,1,false);
     check(PreparationTimer.next==1 && PreparationTimer.planned==4000,"fast poll");
     SystemClock.now=2100;
     PreparationTimer.tick(context,1,false);
     check(PreparationTimer.count==1 && PreparationTimer.planned==4000,"duplicate poll");
     for(int t=5000;t<45000;t+=5000){
       SystemClock.now=t;
       PreparationTimer.tick(context,23,false);
       check(PreparationTimer.next==23 && PreparationTimer.planned==t+5000,"last attempt");
     }
     check(PreparationTimer.offline==0 && PreparationTimer.count==9,"preparation only");
     SystemClock.now=45000;
     PreparationTimer.tick(context,23,false);
     check(PreparationTimer.offline==1 && PreparationTimer.count==9,"original deadline restores Wi-Fi gate");
     check(context.resolver.client.calls==1 && MediaResumeCommand.plays==0,"no restart or PLAY");
     finish(req);break;
    case "blocked":
     CountDownLatch entered=new CountDownLatch(1),release=new CountDownLatch(1);
     context.resolver.acquire=()->{entered.countDown();try{release.await();}catch(Exception e){throw new RuntimeException(e);}};
     check(NatroMusicBootstrap.request(context,permit::get).equals("bootstrap_scheduled"),"initial request");check(entered.await(2,TimeUnit.SECONDS),"entered acquire");
     check(NatroMusicBootstrap.preparing(),"in-flight request is read-only on retry");
     permit.set(false);check(!NatroMusicBootstrap.preparing(),"manual cancellation");
     permit.set(true);SystemClock.now=45000;
     check(!NatroMusicBootstrap.preparing(),"an expired provider must not be coalesced");
     check(NatroMusicBootstrap.request(context,permit::get).equals("worker_busy"),"no queued requests behind hung IPC");
     release.countDown();await(()->context.resolver.client.closed);check(context.resolver.client.calls==0,"late worker cannot prepare");break;
    default:throw new AssertionError(a[0]);
   }
   System.exit(0);
  }catch(Throwable t){t.printStackTrace();System.exit(1);}
 }
}'''
  }
  sources['dezz/status/widget/launcher/BootPlayPermit.java']=(ROOT/'app/src/main/java/dezz/status/widget/launcher/BootPlayPermit.java').read_text()
  sources['dezz/status/widget/launcher/NatroMusicBootstrap.java']=(ROOT/'app/src/main/java/dezz/status/widget/launcher/NatroMusicBootstrap.java').read_text()
  # Compile the controller's actual eligibility, network gate, re-arm and interval
  # with the real asynchronous Request and a recording alarm and Wi-Fi wait.
  controller=(ROOT/'app/src/main/java/dezz/status/widget/launcher/MediaAutoResumeController.java').read_text()
  gate=controller.index('boolean preparing = !observing')
  wait=controller.index('if (preparing) {', controller.index('if (trace.result == MediaResumeCommand.Result.PLAY_CANCELLED'))
  delay=controller.index('private static long retryDelayMillis(')
  sources['dezz/status/widget/launcher/PreparationTimer.java']='''package dezz.status.widget.launcher;
import android.content.Context;
import android.os.SystemClock;
class PreparationTimer {
 static int count, offline, next;
 static long planned;
 static void schedule(Context c,long token,int attempt,long delay,String source){
  if(token!=7 || !"paired_preparation_wait".equals(source)) throw new AssertionError();
  count++;next=attempt;planned=SystemClock.now+delay;
 }
 static void waitForWifi(Context c,Object state,long token,int attempt,String target){offline++;}
 static void tick(Context app,int attempt,boolean observing){
  long executeAt=SystemClock.now, bootToken=7;String target=YANDEX_MUSIC_PACKAGE;Object state=null;
  MediaResumeCommand.DispatchTrace trace=new MediaResumeCommand.DispatchTrace();
  trace.result=MediaResumeCommand.Result.WAITING_FOR_SESSION;
''' + controller[gate:controller.index('String wifiTiming =',gate)] + controller[wait:controller.index('long dispatchFinishedAt =',wait)] + '''
  throw new AssertionError("unexpected dispatch");
 }
''' + controller[controller.index('private static final long RETRY_DELAY_MS'):controller.index(';',controller.index('private static final String YANDEX_MUSIC_PACKAGE'))+1] + '''
''' + controller[delay:controller.index('private static long elapsedSince(',delay)].replace('@NonNull ','') + '}'
  for name,data in sources.items():
   p=cls.root/name;p.parent.mkdir(parents=True,exist_ok=True);p.write_text(data)
  subprocess.run(['java','com.sun.tools.javac.Main','-d',str(cls.root),*[str(cls.root/x) for x in sources]],check=True,capture_output=True)
 @classmethod
 def tearDownClass(cls):cls.tmp.cleanup()
 def test_preparation_preserves_attempt_and_deadline_during_network_loss(self):
  subprocess.run(['java','-cp',str(self.root),'dezz.status.widget.launcher.Replay','preparation_timer'],check=True,timeout=8)
 def test_replay(self):
  for case in ['retained_timing','retained_failure','timing_failure','slow_network_diagnostic','local','wave_handover','reconnect_during_wait','manual_during_wait','cold','expired','manual','late','duplicate','progress','source_timing','partial_timing','missing_token','wifi_before_acquire','wifi_during_acquire','wifi_lost','retry','limit','blocked']:
   with self.subTest(case=case):
    subprocess.run(['java','-cp',str(self.root),'dezz.status.widget.launcher.Replay',case],check=True,capture_output=True,timeout=8)
 def test_reply_lifecycle(self):
  for case in ['blocked_main','queued_cancel','queued_expiry']:
   with self.subTest(case=case):
    subprocess.run(['java','-cp',str(self.root),'dezz.status.widget.launcher.Replay',case],check=True,timeout=8)
