"""Replay the actual repository clear/notify and endpoint disconnect bodies.

The fixtures block the Context IPC and model RAM preferences; they do not claim
Android scheduling, graphics, fsync, or KX11 field acceptance.
"""
from pathlib import Path
import re
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
PACKAGE = ROOT / "app/src/main/java/dezz/status/widget/launcher"
REPOSITORY = PACKAGE / "NavigationDataRepository.java"
ENDPOINT = ROOT / "app/src/main/java/dezz/status/widget/navigation/NavigationHudEndpointService.java"


def method(source, signature):
    start = source.index(signature)
    end = source.index("{", start) + 1
    depth = 1
    while depth:
        depth += (source[end] == "{") - (source[end] == "}")
        end += 1
    return source[start:end].replace("@NonNull ", "").replace("@Nullable ", "")


HARNESS = r"""
package dezz.status.widget.launcher;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
public class NavigationChangeReplay {
    static class Intent {
        final String action; String packageName;
        Intent(String action) { this.action=action; }
        Intent setPackage(String p) { packageName=p; return this; }
    }
    static class Context {
        final CountDownLatch entered=new CountDownLatch(1), release=new CountDownLatch(1);
        final CountDownLatch second=new CountDownLatch(1);
        final AtomicInteger sends=new AtomicInteger();
        volatile boolean heldRepositoryLock;
        volatile boolean block=true;
        volatile String delivered;
        Context getApplicationContext() { return this; }
        String getPackageName() { return "ru.natro.statuswidget"; }
        void sendBroadcast(Intent intent) {
            heldRepositoryLock |= Thread.holdsLock(NavigationDataRepository.class);
            check(intent.action.equals(NavigationDataRepository.ACTION_UPDATED), "same action");
            check(intent.packageName.equals(getPackageName()), "same package restriction");
            int n=sends.incrementAndGet();
            entered.countDown();
            if (block) await(release);
            delivered=NavigationDataRepository.prefs.getString("street", "");
            if(n>=2) second.countDown();
        }
    }
    static class SharedPreferences {
        final Map<String,Object> values=new ConcurrentHashMap<>();
        long getLong(String k,long fallback) { return (Long)values.getOrDefault(k,fallback); }
        String getString(String k,String fallback) { return (String)values.getOrDefault(k,fallback); }
        Editor edit() { return new Editor(); }
        class Editor {
            final List<String> removed=new ArrayList<>();
            Editor remove(String k) { removed.add(k); return this; }
            void apply() { removed.forEach(values::remove); }
        }
    }
    static class NavigationGraphicStore {
        static final String MANEUVER="m",LANES="l",JAM="j",RAINBOW="r";
        static void clear(Context c,String slot) {}
    }
    static class DiagnosticJournal { static void warn(String c,String m) {} }
    static class NavigationDataRepository {
        CONSTANTS
        DISPATCH_FIELD
        static final SharedPreferences prefs=new SharedPreferences();
        static SharedPreferences preferences(Context c) { return prefs; }
        REPOSITORY_METHODS
    }
    static class NavigationSnapshotV2 {}
    static class NavigationBridgeStateStore {
        static boolean ended;
        static NavigationSnapshotV2 snapshot() { return new NavigationSnapshotV2(); }
        static void endSession(String id) { ended=true; }
    }
    static class MapStartupDiagnostics { static void bridgeLost() {} }
    static class Log { static void i(String t,String m) {} }
    static class Remote { void unlinkToDeath(Object r,int f) {} }
    static class Client { final Remote remote=new Remote(); final Object deathRecipient=new Object(); String sessionId="old"; }
    static class Surface { boolean contentReady=true,dispatched=true; }
    static class Endpoint extends Context {
        static final String TAG="fixture";
        Client client=new Client();
        final Object SURFACE_LOCK=new Object();
        Surface publishedSurface=new Surface(),publishedClusterSurface=new Surface();
        ENDPOINT_METHODS
    }
    static void await(CountDownLatch latch) {
        try { if(!latch.await(3,TimeUnit.SECONDS)) throw new AssertionError("latch timeout"); }
        catch(InterruptedException e) { throw new AssertionError(e); }
    }
    static void check(boolean good,String message) { if(!good) throw new AssertionError(message); }
    public static void main(String[] args) throws Exception {
        Endpoint context=new Endpoint();
        NavigationDataRepository.prefs.values.put("updatedAt",1L);
        NavigationDataRepository.prefs.values.put("street","old route");
        CountDownLatch returned=new CountDownLatch(1);
        AtomicReference<Throwable> error=new AtomicReference<>();
        Thread main=new Thread(()-> {
            try { context.onUnbind(new Intent("unbind")); }
            catch(Throwable e) { error.set(e); }
            finally { returned.countDown(); }
        },"fixture-main");
        main.start();
        await(context.entered);
        boolean immediate=returned.await(700,TimeUnit.MILLISECONDS);
        boolean cleared=NavigationDataRepository.prefs.getString("street", "").isEmpty();
        boolean ended=NavigationBridgeStateStore.ended && context.client==null;
        if(!immediate) { context.release.countDown(); main.join(3000); }
        check(immediate,"onUnbind/clear must finish while the broadcast Binder is blocked");
        check(cleared && ended,"authority and RAM clear remain synchronous before dispatch");
        check(!context.heldRepositoryLock,"broadcast cannot own the repository monitor");
        check(error.get()==null,"cleanup did not fail");
        synchronized(NavigationDataRepository.class) {
            NavigationDataRepository.prefs.values.put("street","new route");
            for(int i=0;i<10000;i++) NavigationDataRepository.notifyChanged(context);
        }
        check(context.sends.get()==1,"blocked sender has one in-flight invalidation");
        context.release.countDown();
        await(context.second);
        main.join(3000);
        check(context.sends.get()==2,"burst coalesces into one trailing invalidation");
        check("new route".equals(context.delivered),"late clear signal reads new RAM, not stale snapshot");
        check("new route".equals(NavigationDataRepository.prefs.getString("street", "")),
                "late invalidation cannot mutate the replacement route");
        System.out.println("PASS blocked onUnbind/clear, monitor, synchronous authority, burst and reconnect");
    }
}
"""


class NavigationChangeDispatchTest(unittest.TestCase):
    def test_dispatcher_java_regressions(self):
        """Run the same JUnit methods as Android CI, without an Android SDK."""
        with tempfile.TemporaryDirectory(prefix="natro-nav-dispatcher-") as folder:
            folder = Path(folder)
            annotation = folder / "Test.java"
            annotation.write_text("package org.junit; import java.lang.annotation.*; "
                "@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.METHOD) public @interface Test {}")
            assertion = folder / "Assert.java"
            assertion.write_text("""package org.junit; import java.util.Objects;
                public class Assert {
                    public static void fail(String s) { throw new AssertionError(s); }
                    public static void assertTrue(boolean b) { if(!b) fail("expected true"); }
                    public static void assertFalse(boolean b) { if(b) fail("expected false"); }
                    public static void assertSame(Object a,Object b) { if(a!=b) fail("not same"); }
                    public static void assertEquals(Object a,Object b) {
                        if(!Objects.equals(a,b)) fail("expected " + a + " got " + b);
                    }
                }""")
            runner = folder / "DispatcherTests.java"
            runner.write_text("""import java.lang.reflect.*;
                public class DispatcherTests {
                    public static void main(String[] args) throws Exception {
                        Class<?> type=Class.forName("dezz.status.widget.launcher.NavigationChangeDispatcherTest");
                        int count=0;
                        for(Method method:type.getDeclaredMethods()) {
                            if(method.getAnnotation(org.junit.Test.class)==null) continue;
                            try { method.invoke(type.getConstructor().newInstance()); }
                            catch(InvocationTargetException e) { throw new AssertionError(method.getName(),e.getCause()); }
                            count++;
                        }
                        if(count!=14) throw new AssertionError("expected 14 tests, got " + count);
                        System.out.println("PASS " + count + " production dispatcher JUnit methods");
                    }
                }""")
            sources = [annotation, assertion, runner, PACKAGE / "NavigationChangeDispatcher.java",
                ROOT / "app/src/test/java/dezz/status/widget/launcher/NavigationChangeDispatcherTest.java"]
            compiled = subprocess.run(["javac", "-d", str(folder), *map(str, sources)],
                capture_output=True, text=True, timeout=30)
            self.assertEqual(compiled.returncode, 0, compiled.stderr)
            run = subprocess.run(["java", "-cp", str(folder), "DispatcherTests"],
                capture_output=True, text=True, timeout=30)
            self.assertEqual(run.returncode, 0, run.stderr)

    def test_actual_disconnect_clear_does_not_wait_for_broadcast(self):
        source = REPOSITORY.read_text()
        constants = "\n".join(re.findall(
            r"(?:public|private) static final String ((?:ACTION_UPDATED|PREF_[A-Z_]+)\s*=\s*[^;]+;)", source))
        constants = "\n".join("static final String " + value for value in constants.splitlines())
        # Same production initializer, when present; baseline remains executable and RED.
        field = ""
        if "private static final NavigationChangeDispatcher CHANGE_NOTIFICATIONS" in source:
            start = source.index("private static final NavigationChangeDispatcher CHANGE_NOTIFICATIONS")
            field = source[start:source.index(";", start)+1]
        text = HARNESS.replace("CONSTANTS", constants).replace("DISPATCH_FIELD", field)
        text = text.replace("REPOSITORY_METHODS", "\n".join(method(source, signature) for signature in (
            "public static void clear(", "private static void notifyChanged(")))
        endpoint = ENDPOINT.read_text()
        text = text.replace("ENDPOINT_METHODS", "\n".join(method(endpoint, signature) for signature in (
            "public boolean onUnbind(", "private void disconnectCurrentClient(")))
        with tempfile.TemporaryDirectory(prefix="natro-nav-change-") as folder:
            path = Path(folder)/"NavigationChangeReplay.java"
            path.write_text(text)
            diagnostic = Path(folder)/"DiagnosticJournal.java"
            diagnostic.write_text("package dezz.status.widget.diagnostics; "
                "public class DiagnosticJournal { public static void warn(String c,String m) {} }")
            sources = [str(path), str(diagnostic)]
            helper = PACKAGE / "NavigationChangeDispatcher.java"
            if helper.exists():
                sources.append(str(helper))
            compiled = subprocess.run(["javac", "-d", folder, *sources], capture_output=True, text=True, timeout=30)
            self.assertEqual(compiled.returncode, 0, compiled.stderr)
            run = subprocess.run(["java", "-cp", folder,
                "dezz.status.widget.launcher.NavigationChangeReplay"], capture_output=True, text=True, timeout=12)
            self.assertEqual(run.returncode, 0, run.stderr)


if __name__ == "__main__":
    unittest.main()
