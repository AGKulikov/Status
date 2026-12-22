# SPDX-License-Identifier: GPL-3.0-or-later
"""Extra, static HUD 388 m probe for reproduce.sh. It does not replay a drive.

Keep the four recorded panels and clip. Turn body 152 x 95. Model each of
six double-digit timer placements at 60% as already visible at the same tip.
Exclude invalid timer placements. Check eight ordinary legs independently
against panels, clip, cursor and any timer with its margin. Other unlogged
objects and GPU latency are not inferred. The nine single cases have no timer.
"""
import csv
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory
from test_turn_perspective import REPLAY
from test_primary_turn_placemark import TestPrimaryTurnPlacemark

work = Path(sys.argv[1])
s = REPLAY.replace('? 75 : 100', '? 95 : 100')
assert s.count('? 95 : 100') == 2
head=s[:s.index("    void run(String scenario)")].replace("float tipY;", "float tipY, tipX=364; MapOverlayPlacementCoordinator.Footprint timer;").replace("double x = width/2d", "double x = width/2d + (tipX-364)*t").replace("RecordingMap.frame(turn, map, layout, sample, scale, style);", """
        layout.beginLayout();
        if(timer!=null)layout.reserveExact("traffic_lights","test:displayed",55,37,timer);
        turn.show(map,sample,scale,5f,layout,style,()->{});
        turn.reserve(layout);""")
body = """
    static boolean valid(RectF b, RectF extra) {
        if (b.left<21 || b.top<21 || b.right>707 || b.bottom>169) return false;
        for(float[] a :new float[][] {{673.4f,58.9f,728,110.2f},{0,0,101.92f,38},
             {498.68f,0,728,34.2f},{0,133,313.04f,165.3f},{298,130,346,178}})
            if (b.left<a[2] && b.right>a[0] && b.top<a[3] && b.bottom>a[1])return false;
        if(extra!=null && b.left<extra.right && b.right>extra.left && b.top<extra.bottom && b.bottom>extra.top)return false;
        return true;
    }
    void trial(String leg, int x,int y)throws Exception{
        tipY=y; tipX=x;
        RectF mask=null;
        if(!leg.equals("none")){
            boolean center=leg.endsWith("_CENTER");
            int w=BalloonTextureBounds.pixels(center?96:107,0,0,.6f);
            int h=BalloonTextureBounds.pixels(center?86:67,0,0,.6f);
            float ax=center?.5f:leg.endsWith("LEFT")?8f/107:1f-8f/107;
            float ay=leg.startsWith("TOP")?0f:center?70f/86:51f/67;
            timer = new MapOverlayPlacementCoordinator.Footprint(leg,w,h,ax,ay);
            float l=x-ax*w,t=y-ay*h;
            mask=new RectF(l,t,l+w,t+h);
            if(!valid(mask,null))return;
            mask.inset(-8,-8);
        }
        int count=0;
        for (String sign: MapOverlayPlacementCoordinator.placementLegNames()) {
            TurnBalloonLayout f=new TurnBalloonLayout(152,95,sign.endsWith("_CENTER")?21:15,sign);
            float l=x-f.tipX,t=y-f.tipY;
            if(valid(new RectF(l+f.left,t+f.top,l+f.right,t+f.bottom),mask)) count++;
        }
        frame(1000);frame(1399);absent();frame(1400);
        RecordingMap.Pin pin=map.pin;
        if(pin!=null){assert !pin.visible && !turn.replaces(lane);
            pin.loaded.onTaskFinished();assert !pin.visible && !turn.replaces(lane);}
        frame(1410);
        boolean ready=pin!=null && pin.visible;
        if (ready) {
            assert turn.replaces(lane) && turn.replacesCard(sample,layout);
            assert pin.point.x==55 && pin.point.y==37;
            boolean verified=false;
            for(RectF b:RecordingMap.primaryBounds(layout)){
                if(Math.abs(b.right-b.left-168)>.01f||Math.abs(b.bottom-b.top-111)>.01f)continue;
                assert valid(new RectF(b.left+8,b.top+8,b.right-8,b.bottom-8),mask);
                verified=true;
            }
            assert verified;
        }else absent();
        System.out.println(x+","+y+","+leg+","+count+","+(ready?1:0)+","+turn.placementReason());
    }
    public static void main(String[] args)throws Exception{
        System.out.println("x,y,lightAtTip,freeStandardSlots,shown,reason");
        for(int x:new int[]{310,337,364,391,418})
            for(int y=22;y<=168;y+=2)
              for(String leg:new String[]{"none","TOP_LEFT","TOP_RIGHT","BOTTOM_LEFT","BOTTOM_RIGHT","TOP_CENTER","BOTTOM_CENTER"})
                 new TurnPerspective(true,false).trial(leg,x,y);
    }
}
"""

def run(side, source, cases):
    with TemporaryDirectory(dir=work) as tmp:
        folder = Path(tmp)
        fixtures = TestPrimaryTurnPlacemark.recording_sources()
        fixtures["ru.natro.navigation.TurnPerspective"] = source
        for name, text in fixtures.items():
            package, simple = name.rsplit(".", 1)
            (folder / (simple + ".java")).write_text(f"package {package};\n{text}")
        java = ["java", "-ea", "-XX:-UsePerfData", "-XX:ActiveProcessorCount=2", "-Xmx256m"]
        src = work / side / "src/navigator-mod/src/main/java/ru/natro/navigation"
        subprocess.run([*java, "com.sun.tools.javac.Main", "-encoding", "UTF-8", "-d", folder,
                        *folder.glob("*.java"), *src.glob("*.java")], check=True)
        main = [*java, "-cp", folder, "ru.natro.navigation.TurnPerspective"]
        if cases:
            for case in cases:
                subprocess.run([*main, "hud", case], check=True)
            print("388 m at 95%, single cases passed", len(cases))
            return
        table = work / ("grid-" + side + ".csv")
        with table.open("w") as output:
            subprocess.run(main, stdout=output, check=True)
        with table.open() as data:
            rows = list(csv.DictReader(data))
        for active in (False, True):
            subset = [r for r in rows if (r["lightAtTip"] != "none") == active]
            available = [r for r in subset if int(r["freeStandardSlots"]) > 0]
            shown = sum(int(r["shown"]) for r in available)
            other = sum(int(r["shown"]) for r in subset) - shown
            print(side, "timer" if active else "no timer", "scenes", len(subset),
                  "free standard slots in", len(available), "shown", shown, "other shown", other)
        return [(r["x"], r["y"], r["lightAtTip"], r["freeStandardSlots"]) for r in rows]


run("after", s, ("perspective", "side", "plain", "no-car", "offscreen", "clipped",
                 "masked", "blocked", "clip-after"))
before = run("before", head + body, None)
after = run("after", head + body, None)
assert before == after and len(after) == 1590
