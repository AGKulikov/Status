"""Moving a current native lane sign through a sudden collision on a 1920 x 720 cluster."""
from pathlib import Path
import subprocess
import tempfile
import unittest

if __package__:
    from . import test_primary_turn_placemark as recording
else:
    import test_primary_turn_placemark as recording


REPLAY = """
import android.os.SystemClock;
import java.util.List;

public final class TurnRelocation {
    // Replay the leg order and distances from 3.9.5. Obstacle bounds and the delay
    // between setIcon and onTaskFinished were not logged, so both are test inputs.
    private final MapOverlayPlacementCoordinator c = new MapOverlayPlacementCoordinator();
    private final PrimaryTurnPlacemark p = new PrimaryTurnPlacemark();
    private final LaneGuidanceAppearance style = new LaneGuidanceAppearance();
    private final RecordingMap map = new RecordingMap();
    private PrimaryTurnSample sample;
    private String side = "TOP_RIGHT";
    private int readyRequests, callbacks, draws;
    private boolean failDraw;
    static boolean failIcon;
    static RecordingMap.Pin rejected;

    TurnRelocation() {
        RecordingMap.Window window = new RecordingMap.Window();
        window.x = 960;
        window.y = 360;
        c.attach(window,1920,720);
        c.updateNavigationState(true,true,4,0,55.045,37,0);
        p.setFactory(new FactoryTurnRenderer() {
            @Override android.graphics.Bitmap render(MapOverlayPlacementCoordinator.Footprint f) {
                draws++;
                if (failDraw) throw new IllegalStateException("failed to rasterize");
                return super.render(f);
            }
            @Override List<MapOverlayPlacementCoordinator.Footprint> prepare(
                    FactoryTurnArtwork input, boolean lanes, boolean night, LaneGuidanceAppearance appearance,
                    int scale, MapOverlayPlacementCoordinator coordinator) {
                List<MapOverlayPlacementCoordinator.Footprint> result =
                        super.prepare(input,lanes,night,appearance,scale,coordinator);
                result.removeIf(f -> !side.equals(f.legName));
                return result;
            }
        },false);
        RecordingMap.Pin.immediate = false;
    }

    void pass(long now,int meters,boolean blocked) throws Exception {
        if (sample == null || meters != ((FactoryTurnArtwork)sample.texture.provider).meters) {
            sample = RecordingMap.nativeInput(sample,meters,now);
            sample.texture.combined = true;
        }
        SystemClock.now = now;
        c.beginLayout();
        // A previously unoccupied slot becomes unavailable between two passes.
        if ("LEFT_CENTER".equals(side)) c.reserveCentered("cameras","one",55.050,36.925,14,14);
        if ("RIGHT_CENTER".equals(side)) c.reserveCentered("cameras","two",55,37.075,14,14);
        if (blocked) c.reserveCentered("cameras","third",55,37,500,500);
        p.show(map,sample,100,5f,c,style,()->{
            callbacks++;
            if (p.consumeFollowingReady()) readyRequests++;
        });
        p.reserve(c);
    }

    RecordingMap.Pin first() throws Exception {
        pass(1000,89,false);
        pass(1399,87,false);
        check(map.pins.isEmpty());
        pass(1400,85,false);
        RecordingMap.Pin first=map.pin;
        first.loaded.onTaskFinished();
        check(!first.visible && readyRequests==0);
        pass(1600,85,false);
        check(first.visible && p.replacesCard(sample,c));
        return first;
    }

    RecordingMap.Pin move() throws Exception {
        RecordingMap.Pin first=first();
        side="LEFT_CENTER";
        pass(1814,84,false);
        check(!first.visible && map.pins.size()==1 && !map.pin.visible);
        check("loading".equals(p.presentation()) && p.transitionState(sample).contains("image_conflict"));
        check(!p.transitionState(sample).contains("rejected_image="));
        check(p.progress(sample).contains("rejected_image=cameras; replacement_state=none; rejected_variant=0"));
        return map.pin;
    }

    void twoMoves(int callbackMs) throws Exception {
        RecordingMap.Pin left=move();
        SystemClock.now=1814+callbackMs;
        left.loaded.onTaskFinished();
        check(!left.visible && readyRequests==1);
        left.loaded.onTaskFinished();
        check(!left.visible && !p.consumeFollowingReady() && readyRequests==1 && callbacks==2);
        // The callback requests a shared placement pass. It must never publish the pin itself.
        pass(1814+callbackMs+2,84,false);
        check(left.visible && p.replacesCard(sample,c));
        check(!p.progress(sample).contains("rejected_image="));
        check(p.progress(sample).contains("last_icon_callback_ms="+callbackMs+";"));
        check(p.progress(sample).contains("last_ready_to_publish_ms=2"));
        pass(2200,81,false);
        RecordingMap.Pin refresh=map.pin;
        refresh.loaded.onTaskFinished();
        check(readyRequests==1 && left.visible); // ordinary distance update
        pass(2400,81,false);
        check(refresh.visible && !left.visible);
        side="RIGHT_CENTER";
        pass(3336,68,false);
        RecordingMap.Pin right=map.pin;
        check(!refresh.visible && !right.visible);
        SystemClock.now=3336+callbackMs;
        right.loaded.onTaskFinished();
        check(!right.visible && readyRequests==2);
        pass(3336+callbackMs+2,66,false);
        check(right.visible && p.replacesCard(sample,c));
        check(p.transitionState(sample).contains("leg=RIGHT_CENTER"));
    }

    void conflictDuringRefresh(boolean completed) throws Exception {
        RecordingMap.Pin first=first();
        pass(1700,49,false);
        RecordingMap.Pin pending=map.pin;
        check(first.visible && !pending.visible && first!=pending);
        if(completed)pending.loaded.onTaskFinished();
        side="LEFT_CENTER";
        pass(1814,48,false);
        check(!first.visible && !pending.visible && map.pins.size()==1 && !map.pin.visible);
        String detail=p.progress(sample);
        check(detail.contains("rejected_image=cameras; replacement_state="+(completed?"redirected":"uploading")));
        check(!detail.contains("one") && !detail.contains("55.050"));
        String stable=p.transitionState(sample);
        SystemClock.now=1830;
        check(stable.equals(p.transitionState(sample)) && !stable.contains("replacement_state"));
        RecordingMap.Pin next=map.pin;
        next.loaded.onTaskFinished();
        pass(1955,46,false);
        check(next.visible && p.replacesCard(sample,c) && !p.progress(sample).contains("rejected_image="));
    }

    void invalidation(int reason) throws Exception {
        RecordingMap.Pin left=move();
        if (reason==0) p.withdrawInvalid(map,null,c);
        if (reason==1) {
            PrimaryTurnSample changed=RecordingMap.nativeInput(null,83,1816);
            changed.routeEpoch++;
            p.withdrawInvalid(map,changed,c);
        }
        if (reason==2) SystemClock.now=3314; // 1500 ms from the start of this upload
        left.loaded.onTaskFinished();
        if (reason==3) pass(1817,84,true);  // replacement position no longer clear
        if (reason==4) pass(1817,19,false); // already below first-entry cutoff
        check(!left.visible && map.pins.isEmpty() && !p.replacesCard(sample,c));
        check(readyRequests==(reason<3?0:1));
    }

    void slowRefresh(int mode) throws Exception {
        RecordingMap.Pin visible=first();
        sample=RecordingMap.nativeInput(sample,84,1768);
        sample.texture.combined=true;
        pass(1800,84,false);
        RecordingMap.Pin older=map.pin;
        pass(2399,81,false);
        check(map.pin==older && visible.visible && !older.visible);
        pass(2400,80,false);
        RecordingMap.Pin newer=map.pin;
        check(newer!=older && !newer.visible && map.pins.size()==3);
        pass(2600,78,false);
        check(map.pin==newer && map.pins.size()==3);
        if(mode==1 || mode==2) {
            SystemClock.now=2700;
            newer.loaded.onTaskFinished();
            check(!newer.visible);
            pass(2707,77,mode==2);
            check(newer.visible==(mode==1) && !older.visible && !visible.visible);
            older.loaded.onTaskFinished();
            check(!older.visible && map.pins.size()==(mode==1?2:0));
            return;
        }
        if(mode==3) {
            sample.routeEpoch++;
            p.withdrawInvalid(map,sample,c);
            newer.loaded.onTaskFinished();
            older.loaded.onTaskFinished();
            check(map.pins.isEmpty());
            return;
        }
        SystemClock.now=3020;
        older.loaded.onTaskFinished();
        pass(3027,73,false);
        check(!visible.visible && older.visible && !newer.visible);
        check(p.progress(sample).contains("image_age_ms=1259;"));
        check(p.progress(sample).contains("last_icon_callback_ms=1220;"));
        SystemClock.now=3100;
        newer.loaded.onTaskFinished();
        check(!newer.visible);
        pass(3107,72,false);
        check(!older.visible && newer.visible && p.replacesCard(sample,c));
    }

    void optionalFailure(boolean duringDraw,boolean blocked) throws Exception {
        RecordingMap.Pin visible=first();
        pass(1800,84,false);
        RecordingMap.Pin older=map.pin;
        rejected=null;
        failDraw=duringDraw;
        failIcon=!duringDraw;
        pass(2400,80,false);
        failIcon=failDraw=false;
        check(visible.visible && !older.visible && p.replacesCard(sample,c));
        check(map.pins.size()==2 && map.pins.contains(older) && map.pins.contains(visible));
        check(RecordingMap.primaryBounds(c).size()==2 && p.transitionState(sample).contains("refresh_failed=true"));
        if (!duringDraw) {
            check(rejected!=null && !rejected.visible);
            rejected.loaded.onTaskFinished();
            check(callbacks==1 && !rejected.visible);
        }
        pass(2450,80,false);
        check(draws==3 && map.pins.size()==2); // Never retry the same rejected image every pass.
        pass(2500,79,false);
        check(draws==4 && map.pins.size()==3 && !map.pin.visible);
        older.loaded.onTaskFinished();
        check(!older.visible);
        pass(2510,79,blocked);
        check(!visible.visible && older.visible!=blocked);
        check(blocked ? map.pins.isEmpty() : p.replacesCard(sample,c));
    }

    void primaryFailure() throws Exception {
        first();
        failDraw=true;
        try {
            pass(1800,84,false);
            throw new AssertionError("normal upload failure must reach the renderer");
        } catch(IllegalStateException expected) {
            check("failed to rasterize".equals(expected.getMessage()));
        }
    }

    void bounded() throws Exception {
        RecordingMap.Pin left=move();
        left.loaded.onTaskFinished();
        pass(1816,84,false);
        check(left.visible && readyRequests==1);
        side="RIGHT_CENTER";
        RecordingMap.Pin.immediate=true;
        pass(1817,83,false);
        RecordingMap.Pin right=map.pin;
        check(!left.visible && !right.visible && readyRequests==1);
        pass(2017,83,false);
        check(right.visible && readyRequests==1);
    }

    static void check(boolean value) { if (!value) throw new AssertionError(); }

    public static void main(String[] args) throws Exception {
        for (int ms : new int[]{0,8,16,80,195,196}) new TurnRelocation().twoMoves(ms);
        for (int i=0;i<5;i++) new TurnRelocation().invalidation(i);
        for (int i=0;i<4;i++) new TurnRelocation().slowRefresh(i);
        for(boolean draw:new boolean[]{true,false}) for(boolean blocked:new boolean[]{true,false})
            new TurnRelocation().optionalFailure(draw,blocked);
        new TurnRelocation().primaryFailure();
        new TurnRelocation().bounded();
        new TurnRelocation().conflictDuringRefresh(false);
        new TurnRelocation().conflictDuringRefresh(true);
    }
}
"""


class TestTurnRelocation(unittest.TestCase):
    def test_relocate_after_callback_once_and_revalidate_every_reservation(self):
        fixtures = recording.TestPrimaryTurnPlacemark.recording_sources()
        fixtures['ru.natro.navigation.TurnRelocation'] = REPLAY
        key = 'ru.natro.navigation.RecordingMap'
        fixtures[key] = fixtures[key].replace(
            'loaded=c;', 'loaded=c;if(TurnRelocation.failIcon){'
                         'TurnRelocation.rejected=this;throw new IllegalStateException();}', 1)
        with tempfile.TemporaryDirectory() as working:
            root = Path(working)
            paths = []
            for name, body in fixtures.items():
                package, simple = name.rsplit('.', 1)
                destination = root / (simple + '.java')
                destination.write_text(f'package {package};\n{body}')
                paths.append(str(destination))
            sources = [str(recording.SOURCE / (name + '.java')) for name in (
                'ReflectMethods', 'PrimaryTurnPlacemark', 'FactoryTurnArtwork',
                'TurnBalloonLayout', 'MapOverlayPlacementCoordinator')]
            subprocess.run(['java', 'com.sun.tools.javac.Main', '-d', str(root), *paths, *sources], check=True)
            subprocess.run(['java', '-cp', str(root), 'ru.natro.navigation.TurnRelocation'], check=True)
