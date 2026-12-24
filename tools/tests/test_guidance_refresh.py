"""Use the production timer state. A missed callback may only request newer data."""
from pathlib import Path
import subprocess
import tempfile
import unittest

NAV = Path(__file__).resolve().parents[2] / "navigator-mod/src/main/java/ru/natro/navigation"


class GuidanceRefreshTest(unittest.TestCase):
    def test_freshness_budget_and_lifecycle(self):
        with tempfile.TemporaryDirectory() as d:
            p = Path(d) / 'Probe.java'
            p.write_text('''package ru.natro.navigation;
public class Probe {
    public static void main(String[] args) {
        GuidanceRefresh r = new GuidanceRefresh();
        assert r.delay(0) < 0;
        r.observed(7,1000,11,false);
        assert r.delay(1100)==450;
        assert !r.due(7,1549) && !r.due(8,1550);
        assert r.due(7,1550);
        for(double v : new double[]{Double.NaN,Double.POSITIVE_INFINITY,0,9,11})
            assert !r.takeNewFix(7,v);
        assert !r.takeNewFix(6,12) && r.takeNewFix(7,12) && !r.takeNewFix(7,12);
        assert !r.due(7,11387) && !r.due(7,11387);
        assert r.delay(11387)<0 && !r.takeNewFix(7,13);
        r.observed(7,12000,12,false);
        // A delayed task can skip a stale slot but still use a later timely one.
        assert !r.due(7,12800) && r.delay(12800)==450;
        assert r.due(7,13499) && !r.due(7,13499);
        r.clear();
        r.observed(7,12000,12,true);
        int n=0;
        for(long t=12000;t<30000;t+=5) if(r.due(7,t)) n++;
        assert n==5;
        r.observed(7,30000,13,true);
        r.observed(7,30050,13,false);
        assert !r.due(7,30075);
        r.clear();
        assert !r.due(7,32000) && !r.takeNewFix(7,19);
        r.observed(9,40000,Double.NaN,false);
        assert r.delay(40001)<0;
        r.observed(10,41000,10,false);
        assert r.due(10,41550) && r.takeNewFix(10,11);
        NavigationPositionPolicy.FixOrder order = new NavigationPositionPolicy.FixOrder();
        r.clear();
        assert order.accept(true,11);
        r.observed(7,1000,11,false);
        // The 30 Hz renderer already received fix 12 without a 10 Hz snapshot.
        assert order.accept(true,12);
        r.recordFix(7,12);
        assert order.accept(true,12) && r.due(7,1550);
        assert !r.takeNewFix(7,12) && r.takeNewFix(7,13);
        assert r.delay(1550)==700;
        r.observed(7,1700,Double.NaN,false);
        r.observed(7,1800,11,false);
        assert r.due(7,2350) && !r.takeNewFix(7,13);
        r.observed(8,2600,10,true);
        assert r.due(8,2675) && r.takeNewFix(8,11);
        // Cold startup has no native timestamp yet. Establish a baseline only,
        // then require a strictly newer measurement even if the status changed.
        r.clear(); r.observed(11,0,Double.NaN,true,true);
        assert r.due(11,75) && !r.takeNewFix(11,Double.NaN);
        assert r.due(11,200) && !r.takeNewFix(11,500);
        assert r.due(11,480) && !r.takeNewFix(11,500);
        assert r.due(11,1000) && r.takeNewFix(11,501);
        r.observed(11,1100,Double.NaN,true,true);
        assert r.due(11,1175) && !r.takeNewFix(11,500);
        assert r.due(11,1300) && r.takeNewFix(11,502);
        r.observed(12,1400,Double.NaN,true,true);
        assert r.due(12,1475) && !r.takeNewFix(12,503);
        // A briefly corroborated fixed-only row cannot stop reacquisition.
        r.observed(12,1600,504,false,true);
        assert r.due(12,1675) && r.takeNewFix(12,505);
        assert r.due(12,13100) && r.takeNewFix(12,506);
        assert !r.due(12,21000) && r.delay(21000)<0;
        // Earlier and 23 December source gaps, simulated missed callbacks. No projection or
        // command can be acquired until the native clock advances.
        for (int gap : new int[]{4596,1159,1361,2042,14616,12038,1008,5237,3056,11993,12750,9006,1728,1277}) {
            r.clear(); r.observed(12,0,100,true,true);
            int first=-1, probes=0;
            for(int t=0;t<=20000;t+=5) {
                if (!r.due(12,t)) continue;
                probes++;
                assert !r.takeNewFix(12,100);
                if (t>=gap && r.takeNewFix(12,101)) {
                    assert first<0;
                    first=t;
                }
            }
            assert first>=gap && first-gap<1000 && probes==25 && r.delay(20000)<0;
        }
        // Evening drive on Dec 23. The first two durations are relative
        // to the *new* route epoch (449-340 and 1367-1252). Assume the
        // callback is lost; the old fix and a stale epoch must never win.
        for (int gap : new int[]{109,115,208,449,1367,1694}) {
            r.clear(); r.observed(21,0,30,true,true);
            int first = -1, reads = 0;
            for (int t=0; t<=18000; t+=5) {
                if (t%40==0) r.observed(21,t,30,true,true);
                if (!r.due(21,t)) continue;
                reads++;
                assert !r.takeNewFix(20,31) && !r.takeNewFix(21,30);
                if (t>=gap && r.takeNewFix(21,31)) {
                    assert first<0;
                    first=t;
                }
            }
            assert first>=gap && first-gap<=85 && reads==25 && r.delay(18000)<0;
            r.recordFix(21,32);
            r.observed(21,18005,32,true,true);
            assert r.delay(18005)==75;
            r.observed(21,18010,32,false,false);
            assert r.delay(18010)==550;
        }
        // Dec 24: synthetic lost-callback windows with the observed durations.
        // Native timestamps can be absent on every notification at cold start.
        // They must neither starve the probe nor grant a new deadline.
        for (int gap : new int[]{3329, 5955, 8869, 12019}) {
            r.clear();
            int probes=0, first=-1;
            for(int t=0;t<=18000;t+=5) {
                if (t%40==0) r.observed(25,t,Double.NaN,true,true);
                if (!r.due(25,t)) continue;
                probes++;
                if (t<gap) {
                    assert !r.takeNewFix(25,Double.NaN);
                } else if (first<0) {
                    first=t;
                    assert !r.takeNewFix(25,300); // establish the native baseline
                    assert r.takeNewFix(25,301);
                    assert !r.takeNewFix(25,301);
                    break;
                }
            }
            assert first>=gap && first-gap<1000 && probes<=25;
        }
        r.clear();
        int readsWithoutFix=0;
        for(int t=0;t<=20000;t+=5) {
            if (t%40==0) r.observed(26,t,Double.NaN,true,true);
            if (r.due(26,t)) readsWithoutFix++;
        }
        assert readsWithoutFix==25 && r.delay(20000)<0;
        // Sleep over the final slot. Neither a stale fix nor an empty callback
        // should resurrect a second budget. A genuinely new fix is independent.
        r.clear(); r.observed(27,0,600,true,true);
        assert !r.due(27,17000) && !r.takeNewFix(27,601);
        r.observed(27,17001,Double.NaN,true,true);
        r.observed(27,17002,600,true,true);
        assert r.delay(17002)<0;
        r.observed(27,17003,601,true,true);
        assert r.due(27,17078) && r.takeNewFix(27,602);
        r.observed(13,0,1,true,true);
        assert r.due(13,75) && !r.takeNewFix(14,2);
        r.clear();
        assert !r.due(13,4500) && !r.takeNewFix(13,2);
        r.observed(15,0,1,true,true);
        assert !r.due(15,32000) && r.delay(32000)<0;
    }
}''')
            subprocess.run(['javac','-d',d,str(NAV / 'GuidanceRefresh.java'),
                            str(NAV / 'NavigationPositionPolicy.java'),str(p)],check=True)
            subprocess.run(['java','-ea','-cp',d,'ru.natro.navigation.Probe'],check=True)

    def test_snapshot_submitted_before_rendering_and_order_fence_retained(self):
        source=(NAV / 'NavigationBridgeClient.java').read_text().split(
            '@Override public void onNavigationState(',1)[1].split('@Override public void onDiagnostic',1)[0]
        self.assertEqual(1,source.count('sendState(MSG_NAVIGATION_SNAPSHOT'))
        self.assertLess(source.index('inputOrder.accept('),source.index('ManeuverDestinationVisibility.prepare('))
        for target in ['mainMapController','hudMapRenderer','clusterMapRenderer']:
            self.assertLess(source.index('sendState(MSG_NAVIGATION_SNAPSHOT'),source.index(target+'.updateRoute('))
        self.assertLess(source.index('clusterMapRenderer.updateNavigationState('),source.index('prepared.decision('))
        publisher=(NAV / 'NavigatorStatePublisher.java').read_text()
        self.assertIn('private void resetCardSources() {\n        stopProbes();',publisher)
        self.assertIn('private void scheduleRouteReconcile(String eventName) {\n        stopProbes();',publisher)
        self.assertIn('refresh.recordFix(routeEpoch, nativeFixTime);',
                      publisher.split('private SnapshotInputs readSnapshotInputs(',1)[1].split('return new SnapshotInputs',1)[0])
        self.assertIn('snapshotDue ? submitArtwork : null',publisher)
        self.assertNotIn('if (snapshotDue) dispatchManeuverArtwork();',publisher)

    def test_artwork_only_follows_an_admitted_snapshot_to_the_same_endpoint(self):
        source = (NAV / 'NavigationBridgeClient.java').read_text()
        admission = source.split('@Override public void onNavigationState(', 1)[1].split(
            'Runnable submitArtwork) {', 1)[1].split('mainMapController.updateRoute(', 1)[0]
        harness = '''package ru.natro.navigation;
public class Dispatch {
    static class Messenger {}
    static class PrimaryTurnSample { static final long FRESH_MS = 1500; }
    static class android { static class os { static class SystemClock {
        static long elapsedRealtime() { return 2000; }
    } } }
    static class ManeuverDestinationVisibility {
        static class Prepared { String payload; Prepared(String s) { payload=s; } }
        static Prepared prepare(String s) { return new Prepared(s); }
    }
    NavigationPositionPolicy.FrameOrder inputOrder = new NavigationPositionPolicy.FrameOrder();
    Messenger remote = new Messenger();
    int MSG_NAVIGATION_SNAPSHOT, KEY_SNAPSHOT_JSON;
    long sampleSequence, sampledAtElapsedMs;
    boolean replaced;
    String order = "";
    void sendState(int code, int key, String s) {
        if (remote == null || s.isEmpty()) return;
        order += "snapshot ";
        if (replaced) remote = new Messenger();
    }
    void frame(long seq, long at, String snapshotJson) {
        Dispatch navigationFrame = this;
        sampleSequence = seq;
        sampledAtElapsedMs = at;
        long routeEpoch = 1;
        Runnable submitArtwork = () -> order += "artwork ";
        PRODUCTION
    }
    public static void main(String[] args) {
        Dispatch d = new Dispatch();
        d.frame(1,500,"stale");
        d.frame(2,1900,"current");
        d.frame(2,1901,"duplicate");
        d.frame(3,1902,null);
        d.frame(4,1903,"");
        assert d.order.equals("snapshot artwork ");
        d.replaced = true;
        d.frame(5,1904,"dead");
        d.remote = null;
        d.frame(6,1905,"lost");
        assert d.order.equals("snapshot artwork snapshot ");
    }
}'''
        with tempfile.TemporaryDirectory() as d:
            p = Path(d) / 'Dispatch.java'
            p.write_text(harness.replace('PRODUCTION', admission))
            subprocess.run(['javac', '-d', d, str(NAV / 'NavigationPositionPolicy.java'), str(p)], check=True)
            subprocess.run(['java', '-ea', '-cp', d, 'ru.natro.navigation.Dispatch'], check=True)
