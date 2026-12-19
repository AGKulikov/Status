# SPDX-License-Identifier: GPL-3.0-or-later
"""Replay the two private 4.0.1 extracts against the current 4.0.2 HOME policies."""
from pathlib import Path
import re
import runpy
import subprocess
import sys
import tempfile

HERE = Path(__file__).resolve().parent
BASE = runpy.run_path(str(HERE.parent / 'home-row-401-2026-12-19/replay.py'))
HOST, NAV = BASE['HOST'], BASE['NAV']
# Reuse the exact 4.0.1 Android stand-ins and time markers. Probe production code again.
STUBS = {
    **BASE['STUBS'],
    'androidx.annotation.NonNull': '@interface NonNull {}',
    'dezz.status.widget.diagnostics.DiagnosticJournal': '''class DiagnosticJournal {
        public static void infoAsync(String c,String m){}
    }''',
    'dezz.status.widget.WidgetService': '''class WidgetService {
        static WidgetService getInstance(){return new WidgetService();}
        void onForegroundSurfaceContextChanged(){Probe.onChange();}
    }''',
}

PROBE = """
package dezz.status.widget;
import android.os.SystemClock;
import android.app.Activity;
import dezz.status.widget.launcher.HomeTopBarPolicy;
import ru.natro.navigation.MapProbe;
import java.util.Collections;

public class Probe {
    static Activity home = new Activity();
    static boolean monitor;
    static int callbacks;
    static boolean hidden(boolean enabled,int display,boolean row) {
        return HomeTopBarPolicy.hideRow(enabled, display, row,
            StatusBarSurfaceContext.isLauncherHomeForeground(),
            StatusBarSurfaceContext.hideRowForDriverNavigator());
    }
    static void check(boolean expected) {
        if (hidden(true,0,true)!=expected || hidden(false,0,true)
                || hidden(true,3,true) || hidden(true,0,false))
            throw new AssertionError("row at " + SystemClock.t);
    }
    static void onChange(){
        if(monitor){callbacks++; check(true);}
    }
    static void focus(long t,boolean on){
        SystemClock.t=t; StatusBarSurfaceContext.setLauncherHomeForeground(on);
    }
    static void resume(long t,boolean on){
        SystemClock.t=t; StatusBarSurfaceContext.setDriverHomeResumed(home,on);
        if(!on)focus(t,false);
    }
    static long launch(long start,long accepted){
        SystemClock.t=start;
        long ticket=StatusBarSurfaceContext.beginDriverWindow(home,true);
        if(ticket==0)throw new AssertionError("not armed");
        SystemClock.t=accepted;
        StatusBarSurfaceContext.setNavigatorWindowForeground(true);
        StatusBarSurfaceContext.markNavigatorWindowOptimistic();
        check(true);
        return ticket;
    }
    static void report(MapProbe map,long time,boolean floating,boolean expected){
        SystemClock.t=time;
        if(map.report(time,floating,"map")!=expected)throw new AssertionError("map");
        check(expected);
    }
    static void reset(){
        StatusBarSurfaceContext.driverHomeDestroyed(home);
        focus(0,false); resume(0,true); focus(0,true);
    }
    public static void main(String[] args){
        long[] v=java.util.Arrays.stream(args).mapToLong(Long::parseLong).toArray();
        for(int i=0;i<3;i++){
            boolean early=i==0, release=i!=2;
            reset(); callbacks=0; monitor=true;
            launch(v[0],v[1]); focus(v[2],false);
            if(early)resume(v[2],false);
            focus(v[3],true); check(true);
            if(!early)resume(v[4],false);
            focus(v[5],false); check(true);
            MapProbe map=new MapProbe();
            report(map,v[5]+1,true,true);
            for(long t=v[5]+1001;t<v[6];t+=1000)report(map,t,true,true);
            resume(v[6],true); resume(v[7],false); focus(v[8],true); resume(v[9],true);
            if(release){
                SystemClock.t=v[9]+1;
                StatusBarSurfaceContext.reportNavigatorFocus("map",-1,true);
            }
            launch(v[14],v[10]); resume(v[11],false); focus(v[12],false); check(true);
            report(new MapProbe(),v[13]+1,true,true);
            monitor=false;
            System.out.println("earlyPause="+early+" releaseOnReturn="+release
                    +" hiddenThroughColdAndWarmHandoffs=true observedCallbacks="+callbacks
                    +" syntheticFirstGrantAfterMs="+(v[5]+1-v[0]));
            report(new MapProbe(),v[13]+2,false,false);
            StatusBarSurfaceContext.onOtherApplication();
            report(new MapProbe(),v[13]+3,true,false);
        }
        reset(); long ticket=launch(10,20); resume(30,false);
        StatusBarSurfaceContext.foreignDriverWindow(ticket);
        report(new MapProbe(),40,true,false);
        reset(); launch(10,20); resume(30,false);
        SystemClock.t=10+DriverHomeWindow.OPENING_MS;
        check(false); report(new MapProbe(),SystemClock.t+1,true,false);
        System.out.println("Fullscreen, foreign app, disabled, passenger, non-row and expired launch restored");
        for(int i=15;i<v.length;i+=4){
            NavigatorWindowFramePolicy.Frame frame=new NavigatorWindowFramePolicy.Frame(
                    (int)v[i],(int)v[i+1],(int)v[i+2],(int)v[i+3]);
            NavigatorWindowFramePolicy.Result result=NavigatorWindowFramePolicy.classify(
                    new NavigatorWindowFramePolicy.Frame(0,0,1760,720),0,Collections.singletonList(
                    new NavigatorWindowFramePolicy.WindowSample("ru.yandex.yandexnavi",0,1,0,true,frame)));
            if(result.state!=NavigatorWindowFramePolicy.State.WINDOWED
                    ||NavigatorWindowSourcePolicy.decisionFor(result,false,
                    NavigatorWindowSourcePolicy.VendorDecision.NONE)
                    !=NavigatorWindowSourcePolicy.VendorDecision.WINDOWED)throw new AssertionError("frame");
        }
        System.out.println("UNKNOWN -> WINDOWED records outside optimistic grace check="+(v.length-15)/4);
    }
}
"""


def run(a, b):
    times = BASE['trace'](b)
    pattern = re.compile(r'state=UNKNOWN .*?display=0 bounds=\[0,0\]\[1760,720\] '
                         r'candidates=1 package=ru.yandex.yandexnavi type=1 visibility=0 '
                         r'frame=\[(\d+),(\d+)\]\[(\d+),(\d+)\]')
    frames = []
    for label, directory in [('A', a), ('B', b)]:
        lines = (directory / 'operations.log').read_text().splitlines()
        rows = []
        for number, line in enumerate(lines, 1):
            match = pattern.search(line)
            if match:
                rows.append(number)
                frames.extend(map(int, match.groups()))
        print(label, 'operations.log matching lines', rows)
        if label == 'B':
            if 'stage=dispatch, attempt=2' not in lines[390]:
                raise ValueError('second dispatch marker')
            times.append(int(lines[390].split('\t')[1]))
    if len(frames) != 8 * 4:
        raise ValueError('unexpected frame count')
    print('Measured dispatch to first ECARX frame, ms', times[4] - times[0], flush=True)
    with tempfile.TemporaryDirectory(prefix='natro402-window-') as tmp:
        p = Path(tmp)
        for name, body in STUBS.items():
            pkg, cls = name.rsplit('.', 1)
            (p / (cls+'.java')).write_text('package '+pkg+'; public '+body)
        (p/'Probe.java').write_text(PROBE)
        sources = [*p.glob('*.java'), HOST/'DriverHomeWindow.java', HOST/'StatusBarSurfaceContext.java',
                   HOST/'NavigatorWindowFramePolicy.java', HOST/'NavigatorWindowSourcePolicy.java',
                   HOST/'launcher/HomeTopBarPolicy.java', NAV/'HomeTopBarPolicy.java']
        subprocess.run(['java', 'com.sun.tools.javac.Main', '-d', tmp, *sources], check=True)
        subprocess.run(['java', '-cp', tmp, 'dezz.status.widget.Probe',
                        *map(str, times + frames)], check=True)


if __name__ == '__main__':
    if len(sys.argv) != 3:
        raise SystemExit('python3 -B replay.py FIRST_DIRECTORY SECOND_DIRECTORY')
    run(*map(Path, sys.argv[1:]))
