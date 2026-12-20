# SPDX-License-Identifier: GPL-3.0-or-later
"""Run real Natro + Navigator policies with a virtual clock, PM and process boundary."""
import json
from pathlib import Path
import runpy
import shutil
import subprocess
import sys
import tempfile
import xml.etree.ElementTree as ET

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
HOST = ROOT / "app/src/main/java/dezz/status/widget"
NAV = ROOT / "navigator-mod/src/main/java/ru/natro/navigation"
FIX = ROOT / "tools/tests/runtime_stubs"
PRODUCTION = [HOST / (name + ".java") for name in (
    "DriverHomeWindow", "StatusBarSurfaceContext", "NavigatorWindowFramePolicy",
    "NavigatorWindowSourcePolicy", "launcher/HomeTopBarPolicy",
    "servicemode/ServiceModeJournal", "servicemode/AppsToHideStorage",
    "servicemode/AlwaysIgnoreAppResolver", "servicemode/PinStorage",
    "servicemode/NatroSelfVisibility", "servicemode/ServiceModeComponentFactory",
)] + [NAV / "HomeTopBarPolicy.java"]

HOME = {
    "geometry": "Рамка 1178×661, пассажир, полноэкранное и неопределённое окно",
    "cold": "Холодный старт, рамка через 21071 мс, модель ответа на 21957 мс, повторное HOME",
    "timeout": "Отсутствие ответа до 35000 мс и поздний ответ",
    "renewal": "Опоздание продления на 587 мс, замена через 162 мс, затем потеря связи",
    "exit": "Полный экран, возврат в окно и переход в другое приложение",
    "replacement": "Устаревшее уведомление об уходе с HOME и текущий выход",
    "disabled": "Скрытие обеих строк выключено",
}


def sources(tmp):
    previous = ROOT / "docs/diagnostics/home-row-402-2026-12-19/replay.py"
    stubs = runpy.run_path(str(previous))["STUBS"].copy()
    del stubs["dezz.status.widget.WidgetService"]
    stubs.update({
        "android.os.Handler": """class Handler {
            record Event(long when, Runnable run) {}
            static final java.util.PriorityQueue<Event> q = new java.util.PriorityQueue<>(
                    java.util.Comparator.comparingLong(Event::when));
            public Handler(Looper looper) {}
            public void post(Runnable r) { r.run(); }
            public void postDelayed(Runnable r,long ms) { q.add(new Event(SystemClock.t + ms,r)); }
            public void removeCallbacks(Runnable r) { q.removeIf(e -> e.run() == r); }
            public static void advance(long now) {
                if (now < SystemClock.t) throw new AssertionError("clock reversed");
                while (!q.isEmpty() && q.peek().when() <= now) {
                    Event e = q.remove();
                    SystemClock.t = e.when();
                    e.run().run();
                }
                SystemClock.t = now;
            }
        }""",
        "dezz.status.widget.WidgetService": """class WidgetService {
            static WidgetService getInstance() {return new WidgetService();}
            void onForegroundSurfaceContextChanged() { HomeReplay.onChange(); }
        }""",
        "android.app.Activity": """class Activity extends android.content.Context {
            protected void onCreate(android.os.Bundle state){}
            public void startActivity(android.content.Intent i){}
            public void finish(){}
        }""",
        "android.app.Service": """class Service {
            public static final int START_NOT_STICKY=2;
            public void stopSelf(int id){}
            public android.os.IBinder onBind(android.content.Intent i){return null;}
            public int onStartCommand(android.content.Intent i,int flags,int id){return 0;}
        }""",
        "android.content.BroadcastReceiver": """class BroadcastReceiver {
            public void onReceive(Context c,Intent i){}
        }""",
        "android.content.ContentProvider": """class ContentProvider {
            public boolean onCreate(){return true;}
            public android.database.Cursor query(android.net.Uri u,String[] p,String s,String[] a,String o){return null;}
            public String getType(android.net.Uri u){return null;}
            public android.net.Uri insert(android.net.Uri u,ContentValues v){return null;}
            public int delete(android.net.Uri u,String s,String[] a){return 0;}
            public int update(android.net.Uri u,ContentValues v,String s,String[] a){return 0;}
        }""",
        "androidx.core.app.CoreComponentFactory": """class CoreComponentFactory {
            public android.app.Activity instantiateActivity(ClassLoader l,String n,android.content.Intent i)
                throws InstantiationException, IllegalAccessException, ClassNotFoundException {return new android.app.Activity();}
            public android.app.Service instantiateService(ClassLoader l,String n,android.content.Intent i)
                throws InstantiationException, IllegalAccessException, ClassNotFoundException {return new android.app.Service();}
            public android.content.BroadcastReceiver instantiateReceiver(ClassLoader l,String n,android.content.Intent i)
                throws InstantiationException, IllegalAccessException, ClassNotFoundException {return new android.content.BroadcastReceiver();}
            public android.content.ContentProvider instantiateProvider(ClassLoader l,String n)
                throws InstantiationException, IllegalAccessException, ClassNotFoundException {return new android.content.ContentProvider();}
        }""",
    })
    for name in ("android.os.Bundle", "android.os.IBinder", "android.database.Cursor",
                 "android.net.Uri", "android.content.ContentValues", "dezz.status.widget.SettingsHubActivity",
                 "dezz.status.widget.servicemode.MainActivity", "dezz.status.widget.servicemode.BootReceiver",
                 "dezz.status.widget.servicemode.DialerCodeReceiver", "dezz.status.widget.servicemode.ResumeReceiver"):
        stubs[name] = "class " + name.rsplit(".", 1)[1] + " {}"
    for name, body in stubs.items():
        pkg, cls = name.rsplit(".", 1)
        (tmp / (cls + ".java")).write_text("package " + pkg + "; public " + body)
    # Extend test doubles only. Production files are compiled directly, without edits.
    for path, body in {
        "android/content/Intent.java": """
            public static final int FLAG_ACTIVITY_NEW_TASK=1, FLAG_ACTIVITY_CLEAR_TOP=2;
            public Intent(Context c, Class<?> type){}
            public Intent addFlags(int flags){return this;}
        """,
        "dezz/status/widget/servicemode/ServiceModeRuntime.java": """
            static boolean isHidden(){ return hidden; }
        """,
    }.items():
        file = FIX / path
        (tmp / file.name).write_text(file.read_text().rsplit("}", 1)[0] + body + "}")
    for file in sorted(FIX.rglob("*.java")):
        if file.name in ("ServiceModeComponentFactory.java", "AdbTransport.java", "QnxSshProfile.java"):
            continue
        if not (tmp / file.name).exists():
            yield file
    yield from sorted(tmp.glob("*.java"))
    yield from (HERE / "HomeReplay.java", HERE / "ServiceReplay.java", ROOT / "tools/tests/java/ServiceModeRecoveryReplay.java")
    yield from PRODUCTION


def entries():
    ns = "{http://schemas.android.com/apk/res/android}"
    found = set()
    for variant in ("main", "geely"):
        app = ET.parse(ROOT / f"app/src/{variant}/AndroidManifest.xml").find("application")
        if variant == "main" and app.get(ns + "appComponentFactory") != "dezz.status.widget.servicemode.ServiceModeComponentFactory":
            raise ValueError("ServiceModeComponentFactory not registered")
        for item in app:
            if item.tag in {"activity", "service", "receiver", "provider"}:
                name = item.attrib[ns + "name"]
                if name.startswith("."):
                    name = "dezz.status.widget" + name
                found.add(item.tag + ":" + name)
    for expected in ("service:dezz.status.widget.WidgetService", "service:dezz.status.widget.hud.HudPresentationService",
                     "service:dezz.status.widget.launcher.PassengerHomeService", "activity:dezz.status.widget.instrument.InstrumentPanelActivity",
                     "receiver:dezz.status.widget.servicemode.DialerCodeReceiver", "activity:dezz.status.widget.servicemode.MainActivity"):
        if expected not in found:
            raise ValueError("Missing " + expected)
    return sorted(found)


def main():
    cases = []
    try:
        with tempfile.TemporaryDirectory(prefix="kx11-home-") as d:
            tmp = Path(d)
            compiler = ["javac"] if shutil.which("javac") else ["java", "-m", "jdk.compiler/com.sun.tools.javac.Main"]
            result = subprocess.run([*compiler, "-encoding", "UTF-8", "-d", d, *sources(tmp)],
                                    text=True, capture_output=True, timeout=60)
            if result.returncode:
                raise RuntimeError(result.stderr[:1800])

            def run(name, detail, cls, *args):
                test = subprocess.run(["java", "-cp", d, "dezz.status.widget." + cls, *args],
                                      text=True, capture_output=True, timeout=15)
                ok = test.returncode == 0 and test.stdout.strip() in ("PASS", "Service recovery: PASS")
                cases.append({"name": name, "ok": ok, "detail": detail if ok else (test.stderr or test.stdout)[:900]})

            for name, detail in HOME.items():
                run("home." + name, detail, "HomeReplay", name)
            manifest = entries()
            run("service.components", f"{len(manifest)} компонентов двух исходных манифестов, выбор Natro, повтор и выход",
                "servicemode.ServiceReplay", *manifest, "service:dezz.status.widget.FutureService")
            run("service.recovery", "Журнал, PIN, сбои сохранения и повторное восстановление",
                "servicemode.ServiceModeRecoveryReplay")
    except Exception as exc:
        cases.append({"name": "home.setup", "ok": False, "detail": str(exc)})
    print(json.dumps({"cases": cases, "production": [p.relative_to(ROOT).as_posix() for p in PRODUCTION]},
                     ensure_ascii=False))
    return int(not cases or not all(c["ok"] for c in cases))


if __name__ == "__main__":
    sys.exit(main())
