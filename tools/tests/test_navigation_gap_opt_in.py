"""Exercise the endpoint's real session check, trace opt-in and diagnostic dispatch.

The transport is a JVM fake. No Android Binder timing or rendering is assumed.
"""
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

from tools.tests.test_navigation_change_dispatch import ENDPOINT, method


HARNESS = r"""
package dezz.status.widget.navigation;
import java.util.*;
public class GapOptIn {
    static final long HOST_CAPABILITIES = 456L;
    static class Clock { static long elapsedRealtime() { return 1000L; } }
    static class Bundle extends HashMap<String,Object> {
        void putString(String key,String value){put(key,value);}
        void putBoolean(String key,boolean value){put(key,value);}
        void putInt(String key,int value){put(key,value);}
        void putLong(String key,long value){put(key,value);}
        String getString(String key,String fallback){return (String)getOrDefault(key,fallback);}
    }
    static class Client {
        final int uid=42; final String sessionId="live";
        final Object messenger=new Object();
        boolean gapDiagnostics; long lastSeenElapsedMs;
    }
    static class Message {
        int what=NavigationBridgeContract.MSG_DIAGNOSTIC;
        Object replyTo; Bundle data=new Bundle();
        Bundle getData(){return data;}
    }
    static class DiagnosticJournal {
        static int received; static boolean enabled;
        static boolean isEnabled(){return enabled;}
        static void info(String component,String text){received++;}
    }
    static final Client client=new Client();
    static final List<Bundle> replies=new ArrayList<>();
    static boolean delivery=true;
    static int errors;
    static void replyError(Object remote,String code,String detail){errors++;}
    static String sessionFrom(Message m){return m.data.getString("session_id","");}
    static boolean send(Object target,int what,Bundle data){
        if(target!=client.messenger || what!=NavigationBridgeContract.MSG_CAPABILITIES)
            throw new AssertionError("toggle must not restart or reconfigure maps");
        if(delivery)replies.add(data);
        return delivery;
    }
    CAPABILITY_METHODS
    boolean incoming(Message message, int sendingUid){
        AUTHENTICATED_UPDATE
        switch(message.what){
            TRACE_CASES
        }
        return true;
    }
    public static void main(String[] args){
        GapOptIn endpoint=new GapOptIn();
        Message m=new Message();m.data.putString("error_detail","maneuver-gap phase=start");
        endpoint.replyCapabilities(client);
        if(!Boolean.FALSE.equals(replies.get(0).get("maneuver_gap_debug")))throw new AssertionError("default off");
        DiagnosticJournal.enabled=true;
        endpoint.incoming(m,42);m.data.putString("session_id","live");endpoint.incoming(m,41);
        if(errors!=2||replies.size()!=1||DiagnosticJournal.received!=0)throw new AssertionError("authentication");
        endpoint.incoming(m,42);endpoint.incoming(m,42);
        if(replies.size()!=2||!Boolean.TRUE.equals(replies.get(1).get("maneuver_gap_debug"))
            ||!"live".equals(replies.get(1).get("session_id"))||DiagnosticJournal.received!=2)
            throw new AssertionError("opt-in sent exactly once");
        DiagnosticJournal.enabled=false;delivery=false;endpoint.incoming(m,42);
        delivery=true;endpoint.incoming(m,42);
        if(replies.size()!=3||!Boolean.FALSE.equals(replies.get(2).get("maneuver_gap_debug"))
            ||DiagnosticJournal.received!=2)throw new AssertionError("disable fences in-flight telemetry");
        m.what=NavigationBridgeContract.MSG_HEARTBEAT;DiagnosticJournal.enabled=true;endpoint.incoming(m,42);
        if(replies.size()!=4||!Boolean.TRUE.equals(replies.get(3).get("maneuver_gap_debug")))
            throw new AssertionError("single heartbeat response");
    }
}
"""


class NavigationGapOptInTest(unittest.TestCase):
    def test_live_toggle_and_stale_sender(self):
        source = ENDPOINT.read_text()
        body = method(source, 'private boolean onMessage(')
        update = body[body.index('Client current = client;'):body.index('try {\n            switch')]
        cases = body[body.index('case NavigationBridgeContract.MSG_HEARTBEAT:'):body.index('default:')]
        methods = method(source, 'private void replyCapabilities(') + method(source, 'private static void sendWithDiagnosticState(')
        config = method(source, 'private void sendConfiguration(')
        self.assertIn('sendWithDiagnosticState(target, NavigationBridgeContract.MSG_APPLY_CONFIGURATION, data)', config)
        harness = (HARNESS.replace('CAPABILITY_METHODS', methods).replace('AUTHENTICATED_UPDATE', update)
                   .replace('TRACE_CASES', cases).replace('android.os.SystemClock', 'Clock'))
        compiler = [shutil.which("javac")] if shutil.which("javac") else ["java", "com.sun.tools.javac.Main"]
        with tempfile.TemporaryDirectory() as temp:
            fixture = Path(temp) / "GapOptIn.java"
            fixture.write_text(harness)
            subprocess.run([*compiler, "-d", temp, str(fixture), str(ENDPOINT.with_name("NavigationBridgeContract.java"))],
                           check=True, timeout=30)
            subprocess.run(["java", "-cp", temp, "dezz.status.widget.navigation.GapOptIn"], check=True, timeout=15)
