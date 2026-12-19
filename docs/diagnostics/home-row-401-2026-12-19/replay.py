# SPDX-License-Identifier: GPL-3.0-or-later
"""Check timestamps and replay the 4.0.1 top-row decisions. No UI or Binder simulation."""
from pathlib import Path
import re
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parents[3]
HOST = ROOT / 'app/src/main/java/dezz/status/widget'
NAV = ROOT / 'navigator-mod/src/main/java/ru/natro/navigation'

# Placeholders only for the Android runtime. The clock is driven by the probe.
STUBS = {
    'androidx.annotation.Nullable': '@interface Nullable {}',
    'android.os.SystemClock': 'class SystemClock { public static long t; public static long elapsedRealtime(){return t;} }',
    'android.os.Looper': 'class Looper {public static Looper getMainLooper(){return null;}}',
    'android.os.Handler': '''class Handler {
        public Handler(Looper l){} public void post(Runnable r){r.run();}
        public void removeCallbacks(Runnable r){} public void postDelayed(Runnable r,long t){}
    }''',
    'android.app.Activity': 'class Activity {}',
    'android.view.Display': 'class Display {public static final int DEFAULT_DISPLAY=0;}',
    'android.view.View': '''class View {
        public static final int SYSTEM_UI_FLAG_FULLSCREEN=4,SYSTEM_UI_FLAG_LAYOUT_STABLE=256,
           SYSTEM_UI_FLAG_IMMERSIVE_STICKY=4096,SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN=1024,
           SYSTEM_UI_FLAG_HIDE_NAVIGATION=2,SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION=512;
        public int getSystemUiVisibility(){return 0;} public void setSystemUiVisibility(int x){}
        public void requestApplyInsets(){}
    }''',
    'android.view.WindowManager': '''class WindowManager {public static class LayoutParams {
        public static final int FLAG_FULLSCREEN=1024,FLAG_FORCE_NOT_FULLSCREEN=2048; public int flags;
    }}''',
    'android.view.Window': '''class Window {public WindowManager.LayoutParams getAttributes(){return null;}
        public void setFlags(int x,int y){} public View getDecorView(){return null;}
    }''',
    'dezz.status.widget.WidgetService': '''class WidgetService {
        static WidgetService getInstance(){return null;} void onForegroundSurfaceContextChanged(){}
    }''',
    'ru.natro.navigation.MapProbe': '''class MapProbe {
        private final HomeTopBarPolicy map = new HomeTopBarPolicy();
        public boolean report(long time, boolean floating, String owner){
            int mode=HomeTopBarPolicy.mode(true,true,true,0,floating);
            HomeTopBarPolicy.Request r=map.update(mode,time);
            if(r==null)throw new AssertionError();
            boolean ok=dezz.status.widget.StatusBarSurfaceContext.reportNavigatorFocus(owner,r.mode,true);
            if(!map.complete(r,ok))throw new AssertionError();
            return map.hide(time);
        }
    }''',
}

PROBE = """
package dezz.status.widget;
import android.os.SystemClock;
import android.app.Activity;
import dezz.status.widget.launcher.HomeTopBarPolicy;
import ru.natro.navigation.MapProbe;
public class Probe {
    static Activity home = new Activity();
    static boolean hidden(boolean enabled,int display,boolean row) {
        return HomeTopBarPolicy.hideRow(enabled, display, row,
            StatusBarSurfaceContext.isLauncherHomeForeground(),
            StatusBarSurfaceContext.isNavigatorOverHomeForeground());
    }
    static void check(String label, boolean want){
        boolean result=hidden(true,0,true);
        if(result!=want || hidden(false,0,true) || hidden(true,2,true) || hidden(true,0,false))
            throw new AssertionError(label);
        System.out.println(label+" hideRow="+result);
    }
    static void focus(long t,boolean on){
        SystemClock.t=t; StatusBarSurfaceContext.setLauncherHomeForeground(on);
    }
    static void resume(long t,boolean on){
        SystemClock.t=t; StatusBarSurfaceContext.setDriverHomeResumed(home,on);
        if(!on)focus(t,false);
    }
    static void launch(long t){
        SystemClock.t=t;
        StatusBarSurfaceContext.setNavigatorWindowForeground(true);
        StatusBarSurfaceContext.markNavigatorWindowOptimistic();
    }
    static void report(MapProbe m,long t,boolean floating,boolean expected){
        SystemClock.t=t;
        if(m.report(t,floating,"map")!=expected)throw new AssertionError("client decision");
    }
    public static void main(String[] args){
        long[] v=java.util.Arrays.stream(args).mapToLong(Long::parseLong).toArray();
        // First pause not in detailed log. Early and late pauses are alternatives.
        for(int scenario=0;scenario<3;scenario++){
            boolean early=scenario==0, release=scenario!=2;
            System.out.println("earlyPause="+early+" releaseOnReturn="+release);
            StatusBarSurfaceContext.driverHomeDestroyed(home);
            focus(0,false); resume(v[0],true); focus(v[0],true);
            check("HOME",true);
            launch(v[1]); check("accepted launch, before map confirmation",false);
            focus(v[2],false);
            if(early)resume(v[2],false);
            focus(v[3],true); check("focus returns",true);
            if(!early)resume(v[4],false);
            focus(v[5],false); check("HOME loses focus, no report yet",false);
            MapProbe m=new MapProbe();
            report(m,v[5]+1,true,!early);
            check(early?"early pause, synthetic first report":"late pause, synthetic first report",!early);
            for(long t=v[5]+1001;t<v[6];t+=1000)report(m,t,true,!early);
            check("synthetic reports before HOME",!early);
            resume(v[6],true); resume(v[7],false); focus(v[8],true); resume(v[9],true);
            check("explicit HOME returns focus",true);
            if(release) {
                SystemClock.t=v[9]+1;
                StatusBarSurfaceContext.reportNavigatorFocus("map",-1,true);
            }
            launch(v[10]); resume(v[11],false); focus(v[12],false);
            check("second handoff before confirmation",!early && !release);
            report(new MapProbe(),v[13]+1,true,true);
            check("warm launch, synthetic floating report",true);
            report(new MapProbe(),v[13]+2,false,false); check("fullscreen control",false);
            StatusBarSurfaceContext.onOtherApplication();
            report(new MapProbe(),v[13]+3,true,false); check("other activity control",false);
        }
        for(long delta:new long[]{14999,15000,15001}){
            DriverHomeWindow w=new DriverHomeWindow(); w.home(home,true,0); w.home(home,false,10);
            boolean ok=w.report("map",1,true,10+delta);
            if(ok!=(delta<15000))throw new AssertionError();
            System.out.println("pause to first report "+delta+" ms grant="+ok);
        }
    }
}
"""

def trace(directory):
    op, journal = [(directory / f).read_text().splitlines() for f in ('operations.log','journal.log')]
    def at(lines, number, pattern):
        _, elapsed, _, _, message = lines[number - 1].split('\t', 4)
        if not re.search(pattern, message):
            raise ValueError(f'unexpected event at {number}')
        return int(elapsed)
    times = [at(file, n, tag) for file, n, tag in [
        (op,172,'stage=dispatch, attempt=1'), (op,173,'stage=handoff, attempt=1'),
        (op,181,'stage=focus_lost'), (op,183,'stage=focus_gained'),
        (op,344,'state=UNKNOWN'), (op,352,'stage=focus_lost'),
        (journal,5,'activity:RESUMED.*LauncherActivity'), (journal,8,'activity:PAUSED.*LauncherActivity'),
        (op,388,'stage=focus_gained'), (journal,11,'activity:RESUMED.*LauncherActivity'),
        (op,392,'stage=handoff, attempt=2'), (journal,19,'activity:PAUSED.*LauncherActivity'),
        (op,394,'stage=focus_lost'), (op,395,'state=UNKNOWN')]]
    at(op,386,'requested by explicit HOME')
    for number in (344,395):
        at(op,number,r'frame=\[182,31\]\[1360,692\]')
    if times != sorted(times):
        raise ValueError('unexpected sequence')
    return times

def run(directory):
    launcher=(HOST / 'launcher/YandexWindowLauncher.java').read_text()
    if not re.search(r'setNavigatorWindowForeground\(windowed\);\s*if \(windowed\) StatusBarSurfaceContext.markNavigatorWindowOptimistic\(\);',launcher):
        raise ValueError('handoff code changed')
    times=trace(directory)
    print('Recorded elapsed ms:',*times,flush=True)
    with tempfile.TemporaryDirectory() as tmp:
        p=Path(tmp)
        for name, body in STUBS.items():
            pkg, cls=name.rsplit('.',1)
            (p / (cls+'.java')).write_text('package '+pkg+'; public '+body)
        (p/'Probe.java').write_text(PROBE)
        sources=[*p.glob('*.java'),HOST/'DriverHomeWindow.java',HOST/'StatusBarSurfaceContext.java',
                 HOST/'launcher/HomeTopBarPolicy.java',NAV/'HomeTopBarPolicy.java']
        subprocess.run(['java','com.sun.tools.javac.Main','-d',tmp,*sources],check=True)
        subprocess.run(['java','-cp',tmp,'dezz.status.widget.Probe',*map(str,times)],check=True)


def other_events(a,b):
    # The two archives overlap. Keep only one observation per incident.
    found={}
    for directory in (a,b):
        for line in (directory/'incidents.log').read_text().splitlines():
            wall,_,_,kind,msg=line.split('\t',4)
            if kind!='incident-state' or 'reason=operation_overdue' not in msg:
                continue
            info=re.search(r'component=ancs-wal, stage=operation_overdue, elapsed_ms=(\d+),.*?last_stage=commit_started',msg)
            if info:
                incident=re.search(r'incident=([^,]+)',msg)
                found[(int(wall),incident[1])]=int(info[1])
    elapsed=[v for _,v in sorted(found.items())]
    if elapsed != [3353,3087,3024,3245,3295]:
        raise ValueError('different ANCS incident set')
    print('Overdue ANCS commits, ms at capture: before update',elapsed[0],'after',elapsed[1:])
    def verify(directory,file,items):
        lines=(directory/file).read_text().splitlines()
        for number,token in items:
            if token not in lines[number-1]:
                raise ValueError(f'{file} {number}: missing {token}')
    verify(a,'phone-startup.txt',[(14,'version=3.9.9'),(218,'version=4.0.1')])
    verify(a,'incidents.log',[(6,'main_unresponsive')]+[(7,v) for v in
        ('KeyStore.finish','SprutHubController.settingsSignature','SettingsEditSession.cancel','LauncherHomeSurface.leaveHomeEditor')])
    verify(a,'journal.log',[(3113,'stage=readback_matched, elapsed_ms=3550')])
    verify(b,'operations.log',[(199,'wifi_lost_before_play'),(237,'wifi_connected=true'),
        (256,'play_SESSION_COMMAND'),(293,'stage=playing_observed, since_capture_ms=14613'),
        (315,'stage=dns_failed'),(315,'dns_ms=10025'),(357,'246 devices synchronized')])
    print('Editor stack, ANCS readback, music and SprutHub markers verified.')

if __name__=='__main__':
    if len(sys.argv)!=3:
        raise SystemExit('python3 -B replay.py FIRST_DIRECTORY SECOND_DIRECTORY')
    first,second=map(Path,sys.argv[1:])
    run(second)
    other_events(first,second)
