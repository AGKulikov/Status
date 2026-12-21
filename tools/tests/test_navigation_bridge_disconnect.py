"""Execute production Messenger send/teardown bodies against reentrant callbacks.

The fixtures model endpoint death and callback ordering, not Android scheduling
or the cause of a recorded KX11 ANR.
"""
from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "navigator-mod/src/main/java/ru/natro/navigation/NavigationBridgeClient.java"


def method(source, signature):
    start = source.index(signature)
    end = source.index("{", start) + 1
    depth = 1
    while depth:
        depth += (source[end] == "{") - (source[end] == "}")
        end += 1
    return source[start:end]


HARNESS = r"""
import java.util.*;
public class BridgeDisconnectReplay {
    static class RemoteException extends Exception {}
    static class Bundle {
        void putString(String k, String v) {}
        void putLong(String k, long v) {}
    }
    static class Message {
        Messenger replyTo;
        static Message obtain(Object h, int what) { return new Message(); }
        void setData(Bundle data) {}
    }
    static class Messenger {
        int sends;
        boolean fail;
        Runnable duringSend;
        void send(Message m) throws RemoteException {
            sends++;
            if (duringSend != null) duringSend.run();
            if (fail) throw new RemoteException();
        }
    }
    static class Renderer {
        int stops;
        boolean reported;
        boolean fail;
        Runnable onStopped;
        void disconnect() {
            stops++;
            // Production readiness deduplicates before invoking its callback.
            if (!reported) {
                reported = true;
                if (onStopped != null) onStopped.run();
            }
            if (fail) throw new IllegalStateException("fixture teardown");
        }
    }
    static class Context {
        static final int BIND_AUTO_CREATE=1;
        int unbinds, binds;
        Runnable onUnbind;
        boolean bindService(Intent intent, Object connection, int flags) { binds++; return true; }
        void unbindService(Object connection) {
            unbinds++;
            if (onUnbind != null) onUnbind.run();
        }
    }
    static class Intent {
        Intent(String action) {}
        Intent setComponent(ComponentName name) { return this; }
    }
    static class ComponentName {
        ComponentName(String p, String c) {}
    }
    static class Handler {
        final Set<Runnable> queued = new HashSet<>();
        int posts;
        long delay;
        void removeCallbacks(Runnable r) { queued.remove(r); }
        void postDelayed(Runnable r, long d) { queued.add(r); posts++; delay=d; }
    }
    static class Publisher {
        boolean debug = true;
        void setGapDiagnostics(boolean enabled) { debug = enabled; }
    }
    static class Client {
        final Publisher statePublisher = new Publisher();
        static final String KEY_SESSION_ID="session", KEY_SURFACE_GENERATION="generation",
                KEY_ERROR_DETAIL="detail";
        static final String BIND_ACTION="bind", NATRO_PACKAGE="package", NATRO_SERVICE="service";
        static final int MSG_DIAGNOSTIC=8;
        static final long MAX_RETRY_MS=10000L;
        String sessionId="fixture";
        final Messenger callbacks = new Messenger();
        Messenger remote;
        boolean binding, bound, disconnecting;
        final Renderer hudMapRenderer=new Renderer(), clusterMapRenderer=new Renderer();
        final Context context=new Context();
        final Object connection=new Object();
        final Handler main=new Handler();
        long retryMs=500L;
        int leaseRefreshes;
        final Runnable retry=this::start;
        void startupMark(String phase) {}
        void refreshBackgroundMapLease() { leaseRefreshes++; }
        PRODUCTION_METHODS
    }
    static void check(boolean good, String why) {
        if (!good) throw new AssertionError(why);
    }
    static Client connected() {
        Client c=new Client();
        c.remote=new Messenger();
        c.bound=true;
        return c;
    }
    public static void main(String[] args) {
        Client c=connected();
        Messenger dead=c.remote;
        dead.fail=true;
        switch (args[0]) {
            case "stopped_callbacks":
                c.hudMapRenderer.onStopped=()->c.sendSurfaceLost(2, 4, "stopped");
                c.clusterMapRenderer.onStopped=()->c.sendSurfaceLost(3, 5, "stopped");
                c.sendState(1, "snapshot", "ready");
                check(dead.sends==1, "teardown must never send to the dead endpoint");
                check(c.hudMapRenderer.stops==1 && c.clusterMapRenderer.stops==1,
                        "each renderer retires once");
                check(c.context.unbinds==1 && c.main.posts==1 && c.main.queued.size()==1,
                        "one unbind and one retry");
                check(c.remote==null && !c.bound && !c.binding, "endpoint detached");
                check(!c.statePublisher.debug, "old endpoint may not retain gap diagnostics");
                break;
            case "duplicate_disconnect":
                c.disconnectAndRetry();
                c.disconnectAndRetry();
                check(c.hudMapRenderer.stops==1 && c.clusterMapRenderer.stops==1,
                        "duplicate disconnect is idempotent");
                check(c.main.posts==1 && c.retryMs==1000L, "no duplicate backoff");
                break;
            case "late_old_failure":
                Messenger replacement=new Messenger();
                dead.duringSend=()->c.remote=replacement;
                c.sendDiagnostic("fixture");
                check(c.remote==replacement && c.bound, "old failure must preserve new endpoint");
                check(c.statePublisher.debug, "late failure must not revoke replacement debug");
                check(c.hudMapRenderer.stops==0 && c.main.posts==0, "no teardown of new endpoint");
                c.sendState(1, "snapshot", "new");
                check(replacement.sends==1, "new endpoint remains usable");
                break;
            case "reentrant_unbind":
                c.context.onUnbind=c::disconnectAndRetry;
                c.disconnectAndRetry();
                check(c.hudMapRenderer.stops==1 && c.clusterMapRenderer.stops==1,
                        "unbind callback cannot reenter teardown");
                check(c.context.unbinds==1 && c.main.posts==1, "one retirement");
                break;
            case "binding_without_endpoint":
                c.remote=null;
                c.bound=false;
                c.binding=true;
                c.disconnectAndRetry();
                check(!c.binding && c.main.posts==1, "failed pending binding retries");
                c.disconnectAndRetry();
                check(c.main.posts==1, "late duplicate does not retry twice");
                break;
            case "healthy_endpoint":
                dead.fail=false;
                c.sendState(1, "snapshot", "ready");
                c.sendDiagnostic("fixture");
                c.sendSurfaceLost(2, 4, "surface");
                check(dead.sends==3 && c.remote==dead && c.bound, "healthy sends preserved");
                check(c.hudMapRenderer.stops==0 && c.main.posts==0, "no unnecessary teardown");
                break;
            case "cleanup_failure":
                c.hudMapRenderer.fail=true;
                try {
                    c.disconnectAndRetry();
                    throw new AssertionError("fixture failure must remain visible");
                } catch (IllegalStateException expected) {}
                check(c.remote==null && !c.disconnecting, "retirement guard released");
                check(c.hudMapRenderer.stops==1 && c.clusterMapRenderer.stops==1
                                && c.leaseRefreshes==1,
                        "both renderers and the background lease receive cleanup");
                check(c.context.unbinds==1 && c.main.posts==1,
                        "cleanup failure cannot strand the binding or recovery");
                break;
            case "reentrant_start":
                c.hudMapRenderer.onStopped=c::start;
                c.clusterMapRenderer.onStopped=c::start;
                c.context.onUnbind=c::start;
                c.disconnectAndRetry();
                check(c.context.binds==0, "teardown callbacks cannot bind before retirement finishes");
                check(c.main.queued.size()==1, "one delayed recovery after cleanup");
                c.retry.run();
                check(c.context.binds==1 && c.binding, "normal retry can bind after retirement");
                break;
            default: throw new AssertionError(args[0]);
        }
    }
}
"""


class NavigationBridgeDisconnectTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        source = SOURCE.read_text()
        signatures = (
            "private void sendSurfaceLost(int what",
            "private void sendState(int what",
            "private void sendDiagnostic(String detail)",
            "private void disconnectAndRetry()",
            "private void scheduleRetry()",
            "private void start()",
        )
        bodies = [method(source, signature) for signature in signatures]
        # Optional only so the regression can run against the unmodified baseline.
        overload = "private void disconnectAndRetry(Messenger"
        if overload in source:
            bodies.append(method(source, overload))
        cls.temp = tempfile.TemporaryDirectory(prefix="natro-bridge-disconnect-")
        folder = Path(cls.temp.name)
        path = folder / "BridgeDisconnectReplay.java"
        path.write_text(HARNESS.replace("PRODUCTION_METHODS", "\n".join(bodies)))
        compiled = subprocess.run(
            ["java", "com.sun.tools.javac.Main", "-d", str(folder), str(path)],
            capture_output=True, text=True, timeout=30)
        if compiled.returncode:
            raise AssertionError(compiled.stderr)

    @classmethod
    def tearDownClass(cls):
        cls.temp.cleanup()

    def replay(self, scenario):
        run = subprocess.run(["java", "-cp", self.temp.name, "BridgeDisconnectReplay", scenario],
                             capture_output=True, text=True, timeout=10)
        self.assertEqual(run.returncode, 0, run.stderr)

    def test_stopped_callbacks_never_reuse_dead_endpoint(self):
        self.replay("stopped_callbacks")

    def test_duplicate_disconnect_is_idempotent(self):
        self.replay("duplicate_disconnect")

    def test_old_send_failure_preserves_replacement(self):
        self.replay("late_old_failure")

    def test_unbind_callback_cannot_reenter_retirement(self):
        self.replay("reentrant_unbind")

    def test_pending_bind_failure_retries_only_once(self):
        self.replay("binding_without_endpoint")

    def test_healthy_endpoint_keeps_sending(self):
        self.replay("healthy_endpoint")

    def test_cleanup_failure_still_unbinds_and_schedules_recovery(self):
        self.replay("cleanup_failure")

    def test_reentrant_start_waits_until_retirement_finishes(self):
        self.replay("reentrant_start")


if __name__ == "__main__":
    unittest.main()
