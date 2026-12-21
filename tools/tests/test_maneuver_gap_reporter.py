"""Exercise opt-in and gap transitions in the actual Navigator producer."""
from pathlib import Path
import subprocess
import tempfile
import unittest

from test_direct_guidance_wiring import body, NAV


HARNESS = r"""
package ru.natro.navigation;
import java.util.HashMap;

public class GapReplay {
    static void check(boolean value,String why) {
        if (!value) throw new AssertionError(why);
    }
    static class Bundle extends HashMap<String,Object> {
        String getString(String k,String absent){return (String)getOrDefault(k,absent);}
        boolean getBoolean(String k,boolean absent){return (boolean)getOrDefault(k,absent);}
    }
    static class Message {
        Bundle data = new Bundle();
        int what=2, sendingUid=1;
        Bundle getData(){return data;}
    }
    final String KEY_MANEUVER_GAP_DEBUG="maneuver_gap_debug", KEY_SESSION_ID="session_id";
    final String sessionId="current";
    final int MSG_CAPABILITIES=2, MSG_APPLY_CONFIGURATION=3;
    Object remote = new Object();
    final ManeuverGapReporter reporter = new ManeuverGapReporter();
    final GapReplay statePublisher = this;
    void setGapDiagnostics(boolean enabled){reporter.setEnabled(enabled);}
    boolean isTrustedNatro(int uid){return uid == 1;}
    SESSION_METHOD
    boolean onMessage(Message message){
        SWITCH_PREFIX
        return true;
    }
    String fail(long t, String why) {
        return reporter.observe(t,7,true,false,false,"NOT_ON_ROUTE",why,2.4,120);
    }
    void run(){
        check(fail(1,"position").isEmpty(),"opt-in required");
        Message m=new Message();
        m.data.put(KEY_MANEUVER_GAP_DEBUG,true);
        onMessage(m);
        check(fail(2,"position").isEmpty(),"wrong session");
        m.data.put(KEY_SESSION_ID,sessionId);
        m.sendingUid=2; onMessage(m);
        check(fail(3,"position").isEmpty(),"wrong sender");
        m.sendingUid=1; m.what=99; onMessage(m);
        check(fail(4,"position").isEmpty(),"unrelated message");
        m.what=2; onMessage(m);
        String initial=fail(100,"position");
        check(initial.equals("maneuver-gap phase=start, status=NOT_ON_ROUTE, reason=position, epoch=7, gap_ms=0, separation_dm=24, progress_age_ms=120"),initial);
        onMessage(m);
        check(fail(200,"position").isEmpty(),"regular heartbeat did not renew start");
        check(fail(230,"stalled").contains("phase=change"),"new reason");
        check(fail(3099,"stalled").isEmpty(),"too early");
        check(fail(3100,"stalled").contains("phase=open"),"long gap");
        check(fail(7000,"stalled").isEmpty(),"one marker only");
        String reroute=reporter.observe(11000,8,true,false,false,"ROUTE_LOST","ROUTE_LOST",3,-1);
        check(reroute.contains("phase=change")&&reroute.contains("reason=route_lost, epoch=8"),"epoch");
        check(fail(11100,"invalid").isEmpty(),"discard late old epoch");
        String recovery=reporter.observe(17756,8,true,true,true,"ON_ROUTE","matched",Double.NaN,-1);
        check(recovery.contains("phase=end")&&recovery.contains("gap_ms=17656, separation_dm=-1"),"duration");
        String factory=reporter.observe(17757,8,true,true,false,"ON_ROUTE","matched",Double.NaN,-1);
        check(factory.contains("reason=card_unavailable"),"accepted but no card");
        String finish=reporter.observe(17758,9,false,false,false,"ROUTE_FINISHED","unavailable",0,0);
        check(finish.contains("reason=route_inactive")&&finish.contains("phase=end"),"terminal gap");
        check(reporter.observe(17759,9,false,false,false,"OTHER","absent",0,0).isEmpty(),"free drive");
        m.what=3; m.data.remove(KEY_MANEUVER_GAP_DEBUG); onMessage(m);
        check(reporter.observe(18000,10,true,false,false,"ON_ROUTE","invalid",0,0).isEmpty(),"legacy default");
        m.data.put(KEY_MANEUVER_GAP_DEBUG,true); onMessage(m);
        String masked=reporter.observe(20000,7,true,false,false,"untrusted raw","private text",1e10,Long.MAX_VALUE);
        check(masked.equals("maneuver-gap phase=start, status=OTHER, reason=unknown, epoch=7, gap_ms=0, separation_dm=-1, progress_age_ms=-1"),masked);
        int records=1;
        for (int i=1;i<=90;i++) if(!fail(20000+i,(i%2==0)?"position":"unconfirmed").isEmpty()) records++;
        check(records==5,"bounded even during churn");
        check(reporter.observe(20100,7,true,true,true,"ON_ROUTE","matched",0,0).contains("phase=end"),
                "terminal record reserved");
        m.data.put(KEY_MANEUVER_GAP_DEBUG,false); onMessage(m);
        check(fail(22000,"position").isEmpty(),"disabled");
        remote=null; m.data.put(KEY_MANEUVER_GAP_DEBUG,true); onMessage(m);
        check(fail(23000,"position").isEmpty(),"detached");
    }
    public static void main(String[] args){new GapReplay().run();}
}
"""


class ManeuverGapTest(unittest.TestCase):
    def test_producer_and_opt_in(self):
        bridge = 'NavigationBridgeClient.java'
        message = body(bridge, 'private boolean onMessage(')
        prefix = message.split('{', 1)[1].split('switch (message.what)', 1)[0]
        harness = HARNESS.replace('SWITCH_PREFIX', prefix).replace('SESSION_METHOD', body(bridge, 'private boolean sessionMatches('))
        publisher = body('NavigatorStatePublisher.java', 'private JSONObject buildSnapshot(')
        self.assertIn('gapReporter.observe(at, routeEpoch, routeActive, accepted, factoryCard.supplied,', publisher)
        self.assertLess(publisher.index('String card = routeCard('), publisher.index('gapReporter.observe('))
        with tempfile.TemporaryDirectory() as work:
            source = Path(work) / 'GapReplay.java'
            source.write_text(harness)
            subprocess.run(['java', 'com.sun.tools.javac.Main', '-source', '8', '-target', '8',
                            '-Xlint:-options', '-d', work, NAV / 'ManeuverGapReporter.java', source],
                           check=True, timeout=30)
            subprocess.run(['java', '-cp', work, 'ru.natro.navigation.GapReplay'],
                           check=True, timeout=10)
