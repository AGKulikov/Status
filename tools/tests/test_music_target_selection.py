"""Exercise the production PLAY routes with stale, restored and unrelated sessions."""
from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
LAUNCHER = "dezz.status.widget.launcher"
JAVA = ROOT / "app/src/main/java/dezz/status/widget/launcher"

STUBS = {
    'androidx.annotation.NonNull': 'public @interface NonNull {}',
    'android.os.Handler': '''public class Handler {
        public Handler(Looper l){} public boolean postDelayed(Runnable r,long t){throw new AssertionError();}}''',
    'android.os.Looper': 'public class Looper {public static Looper getMainLooper(){return null;}}',
    'android.os.SystemClock': 'public class SystemClock {public static long uptimeMillis(){return 0;}}',
    'android.content.ComponentName': '''public class ComponentName {
        public ComponentName(Object a,Object b){} public String flattenToShortString(){return "";}}''',
    'android.content.Context': '''public class Context {
        public android.media.session.MediaSessionManager sessions = new android.media.session.MediaSessionManager();
        public Context getApplicationContext(){return this;}
        public int processLookups;
        public <T>T getSystemService(Class<T> type){
            if (type == android.app.ActivityManager.class){processLookups++;return null;}
            return type.cast(sessions);}
        public android.content.pm.PackageManager getPackageManager(){return new android.content.pm.PackageManager();}
        public void sendBroadcast(Intent i){throw new AssertionError("unexpected fallback receiver");}}''',
    'android.content.Intent': '''public class Intent {
        public static final String ACTION_MEDIA_BUTTON="", EXTRA_KEY_EVENT="";
        public static final int FLAG_RECEIVER_FOREGROUND=1, FLAG_INCLUDE_STOPPED_PACKAGES=2;
        public Intent(String a){} public Intent setPackage(String p){return this;}
        public Intent setComponent(ComponentName n){return this;} public Intent addFlags(int f){return this;}
        public Intent putExtra(String s,Object v){return this;}}''',
    'android.content.pm.PackageManager': '''public class PackageManager {
        public static class NameNotFoundException extends Exception {}
        public void getApplicationInfo(String p,int flags) throws NameNotFoundException {}
        public java.util.List<ResolveInfo> queryBroadcastReceivers(android.content.Intent i,int flags){return null;}}''',
    'android.content.pm.ResolveInfo': '''public class ResolveInfo {
        public ResolveInfo activityInfo; public String packageName,name;}''',
    'android.app.ActivityManager': '''public class ActivityManager {
        public static class RunningAppProcessInfo {public String[] pkgList;}
        public java.util.List<RunningAppProcessInfo> getRunningAppProcesses(){throw new AssertionError();}}''',
    'android.view.KeyEvent': '''public class KeyEvent {
        public static final int ACTION_DOWN=0,ACTION_UP=1,KEYCODE_MEDIA_PLAY=2,KEYCODE_MEDIA_NEXT=3,KEYCODE_MEDIA_PREVIOUS=4;
        public KeyEvent(long a,long b,int c,int d,int e){}}''',
    'android.media.session.MediaSession': 'public class MediaSession {public static class Token{}}',
    'android.media.session.MediaSessionManager': '''public class MediaSessionManager {
        public java.util.List<MediaController> current;
        public java.util.List<MediaController> getActiveSessions(android.content.ComponentName n){return current;}}''',
    'android.media.session.PlaybackState': '''public class PlaybackState {
        public static long updated; public static final int STATE_NONE=0,STATE_PLAYING=3,STATE_BUFFERING=6,ACTION_PLAY=4,ACTION_PLAY_PAUSE=8;
        final int v; PlaybackState(int s){v=s;} public int getState(){return v;}
        public long getActions(){return ACTION_PLAY;} public long getLastPositionUpdateTime(){return updated;}
        public long getPosition(){return 0;}}''',
    'android.media.session.MediaController': '''public class MediaController {
        String owner; int state; public int reads,plays;
        public MediaController(String p,int s){owner=p;state=s;}
        public MediaController(android.content.Context c,MediaSession.Token t){throw new AssertionError();}
        public String getPackageName(){if(owner==null)throw new IllegalStateException();return owner;}
        public PlaybackState getPlaybackState(){reads++;if(state<0)throw new IllegalStateException();return new PlaybackState(state);}
        public MediaController getTransportControls(){return this;}
        public void play(){plays++;} public void pause(){} public void seekTo(long n){}
        public void skipToNext(){} public void skipToPrevious(){}}''',
    'dezz.status.widget.MediaNotificationListener': 'public class MediaNotificationListener {}',
    'dezz.status.widget.phone.PhoneConnectionJournal': '''public class PhoneConnectionJournal {
        public static void append(String s,String t){}}''',
    LAUNCHER+'.MediaAutoResumeController': '''class MediaAutoResumeController {
        static java.util.function.BooleanSupplier browserPlayPermit(android.content.Context c,boolean boot){
            return () -> true;}}''',
    LAUNCHER+'.NatroMusicBootstrap': '''class NatroMusicBootstrap {
        static boolean busy,paired;
        static java.util.function.BooleanSupplier owner;
        static boolean available(android.content.Context c){return paired;}
        static boolean blocksColdPlay(){return busy;}
        static String request(android.content.Context c,java.util.function.BooleanSupplier p){
            owner=p;return "bootstrap_scheduled";}}''',
    LAUNCHER+'.YandexMusicBrowserStarter': '''class YandexMusicBrowserStarter {
        static String requestGuardedPlay(android.content.Context c,java.util.function.BooleanSupplier p){
            NatroMusicBootstrap.owner=p;return "bootstrap_scheduled";}}''',
    LAUNCHER+'.MusicTargetReplay': '''
        import android.media.session.MediaController;
        import static dezz.status.widget.launcher.MediaResumeCommand.Result.*;
        import static dezz.status.widget.launcher.MediaResumeCommand.*;
        class MusicTargetReplay {
            static final String MUSIC="ru.yandex.music";
            static final android.content.Context context = new android.content.Context();
            static boolean active=true,wifi=true;
            static final BootPlayPermit permit = new BootPlayPermit(()->active,()->wifi);
            static void check(boolean condition){if(!condition)throw new AssertionError();}
            static Result play(MediaController... tokens) {
                context.sessions.current=java.util.Arrays.asList(tokens);
                return playWithTrace(context,MUSIC,true,false,false,false,false,permit).result;
            }
            public static void main(String[] args) {
                MediaController other=new MediaController("phone",-1), dead=new MediaController(null,2),
                    stale=new MediaController(MUSIC,-1), paused=new MediaController(MUSIC,2),
                    live=new MediaController(MUSIC,3), unready=new MediaController(MUSIC,0);
                Result selected=play(other,dead,stale,paused);
                if (selected!=SESSION_COMMAND) throw new AssertionError("target skipped: "+selected+
                        ", unrelated_state_reads="+other.reads+", process_queries="+context.processLookups);
                check(context.processLookups==0);
                check(other.reads==0 && other.plays==0 && paused.reads==1 && paused.plays==1);
                check(play(unready,paused,live)==ALREADY_PLAYING && paused.plays==1);
                check(observePlayback(context,MUSIC).result==ALREADY_PLAYING);
                check(playExactSessionOnly(context,MUSIC,permit).result==ALREADY_PLAYING);
                check(play(unready,paused)==SESSION_COMMAND && unready.plays==0 && paused.plays==2);
                wifi=false;
                check(play(paused)==WAITING_FOR_WIFI && paused.plays==2);
                wifi=true;active=false;
                check(play(paused)==PLAY_CANCELLED && paused.plays==2);
                active=true;
                NatroMusicBootstrap.paired=true;
                check(play(other)==PAIRED_BOOTSTRAP && NatroMusicBootstrap.owner==permit);
                NatroMusicBootstrap.busy=true; NatroMusicBootstrap.owner=null;
                check(play(paused)==WAITING_FOR_SESSION && NatroMusicBootstrap.owner==permit && paused.plays==2);
                NatroMusicBootstrap.busy=false; NatroMusicBootstrap.paired=false; NatroMusicBootstrap.owner=null;
                check(play(other)==BROWSER_BOOTSTRAP && NatroMusicBootstrap.owner==permit);
                active=false;
                check(!NatroMusicBootstrap.owner.getAsBoolean());
                PlayedSession watch=new PlayedSession(1,24598,unready);
                android.media.session.PlaybackState.updated=24815;
                int previous=unready.reads;
                check(watch.observe(2,26142)==null && watch.observe(1,24597)==null);
                check(watch.observe(1,32598)==null && unready.reads==previous);
                check(watch.observe(1,26142).result==WAITING_FOR_SESSION);
                check(watch.observe(1,28146)==null);
                android.media.session.PlaybackState.updated=27340;
                check(watch.observe(1,28146).result==WAITING_FOR_SESSION);
                check(watch.observe(1,30146)==null);
                android.media.session.PlaybackState.updated=31000;
                check(watch.observe(1,30146)==null);
                check(new PlayedSession(1,24598,stale).observe(1,31000)==null);
                check(new PlayedSession(1,24598,paused).observe(1,31000)==null);
                check(new PlayedSession(1,24598,live).observe(1,32000).result==ALREADY_PLAYING);
                check(new PlayedSession(1,24598,new MediaController(MUSIC,6))
                        .observe(1,32000).result==WAITING_FOR_SESSION);
                check(unready.plays==0 && paused.plays==2 && live.plays==0);
            }
        }''',
}


class MusicTargetSelectionTest(unittest.TestCase):
    def test_cold_target_duplicate_tokens_and_original_boot_owner(self):
        with tempfile.TemporaryDirectory() as tmp:
            files = []
            for name, body in STUBS.items():
                package, simple = name.rsplit('.', 1)
                src = Path(tmp, simple + '.java')
                src.write_text(f'package {package};\n{body}', encoding='utf-8')
                files.append(str(src))
            files.extend(str(JAVA / (name + '.java')) for name in
                         ['MediaResumeCommand', 'BootPlayPermit', 'YandexColdSessionPolicy'])
            subprocess.run(['java', 'com.sun.tools.javac.Main', '-d', tmp, *files], check=True)
            subprocess.run(['java', '-cp', tmp, LAUNCHER + '.MusicTargetReplay'], check=True)
