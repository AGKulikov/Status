"""Replay exact production updater intent/ownership logic on a JVM.

Android Intent, PackageManager, FileProvider and JSON are small boundary doubles.
The verification boundary is controlled to exercise ordering, refusal and concurrent
ownership changes; this is not an APK signature/parser or Android installer test.
Real API-28 certificate/tamper checks remain in NatroUpdaterAndroid9Test.
"""
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest


ROOT = Path(__file__).resolve().parents[2]
UPDATE = ROOT / 'app/src/main/java/dezz/status/widget/update'
PRODUCTION_SOURCES = [UPDATE / 'NatroUpdater.java', UPDATE / 'UpdateTarget.java', UPDATE / 'UpdateDnsHandover.java']
STUBS = {
    'fixture/Boundary.java': '''package fixture;
import java.util.*;
public final class Boundary {
    public static final List<String> events = new ArrayList<>();
    public static int intents;
    public static void reset() { events.clear(); intents = 0; }
}''',
    'android/content/Context.java': '''package android.content;
import java.io.File;
import android.content.pm.PackageManager;
public class Context {
    public static final String CONNECTIVITY_SERVICE = "connectivity";
    public Object getSystemService(String name) { throw new AssertionError("installation must not use the network"); }
    public final PackageManager pm = new PackageManager();
    private final File cache;
    public Context(File cache) { this.cache = cache; }
    public Context getApplicationContext() { return this; }
    public String getPackageName() { return "ru.natro.statuswidget"; }
    public File getCacheDir() { return cache; }
    public PackageManager getPackageManager() { return pm; }
}''',
    'android/content/Intent.java': '''package android.content;
import android.net.Uri;
import fixture.Boundary;
public final class Intent {
    public static final String ACTION_INSTALL_PACKAGE = "android.intent.action.INSTALL_PACKAGE";
    public static final int FLAG_ACTIVITY_NEW_TASK = 0x10000000, FLAG_GRANT_READ_URI_PERMISSION = 1;
    private final String action;
    private Uri data;
    private String type;
    private int flags;
    public Intent(String action) { this.action = action; Boundary.intents++; Boundary.events.add("intent"); }
    public Intent(String action, Uri data) { this(action); this.data = data; }
    public Intent setDataAndType(Uri data, String type) { this.data = data; this.type = type; return this; }
    public Intent addFlags(int flags) { this.flags |= flags; return this; }
    public String getAction() { return action; }
    public Uri getData() { return data; }
    public String getType() { return type; }
    public int getFlags() { return flags; }
}''',
    'android/net/Network.java': 'package android.net; public final class Network {}',
    'android/net/NetworkCapabilities.java': '''package android.net;
public final class NetworkCapabilities {
    public static final int TRANSPORT_WIFI=1, TRANSPORT_ETHERNET=3, TRANSPORT_CELLULAR=0, TRANSPORT_VPN=4;
    public static final int NET_CAPABILITY_INTERNET=12, NET_CAPABILITY_VALIDATED=16, NET_CAPABILITY_NOT_VPN=15,
        NET_CAPABILITY_NOT_RESTRICTED=13, NET_CAPABILITY_CAPTIVE_PORTAL=17;
    public boolean hasTransport(int id) { throw new AssertionError(); }
    public boolean hasCapability(int id) { throw new AssertionError(); }
}''',
    'android/net/ConnectivityManager.java': '''package android.net;
public final class ConnectivityManager {
    public Network getBoundNetworkForProcess() { throw new AssertionError(); }
    public Network getActiveNetwork() { throw new AssertionError(); }
    public NetworkCapabilities getNetworkCapabilities(Network network) { throw new AssertionError(); }
}''',
    'android/net/Uri.java': '''package android.net;
public final class Uri {
    private final java.net.URI value;
    private Uri(String value) { this.value = java.net.URI.create(value); }
    public static Uri parse(String value) { return new Uri(value); }
    public String getScheme() { return value.getScheme(); }
    public String getAuthority() { return value.getAuthority(); }
    @Override public String toString() { return value.toString(); }
}''',
    'android/provider/Settings.java': '''package android.provider;
public final class Settings {
    public static final String ACTION_MANAGE_UNKNOWN_APP_SOURCES = "android.settings.MANAGE_UNKNOWN_APP_SOURCES";
}''',
    'android/os/Build.java': '''package android.os;
public final class Build { public static final class VERSION { public static final int SDK_INT = 28; } }''',
    'android/content/pm/ApplicationInfo.java': '''package android.content.pm;
public class ApplicationInfo { public int minSdkVersion; }''',
    'android/content/pm/PackageInfo.java': '''package android.content.pm;
public class PackageInfo {
    public String packageName, versionName;
    public ApplicationInfo applicationInfo;
    public SigningInfo signingInfo;
    public long getLongVersionCode() { return 1; }
}''',
    'android/content/pm/Signature.java': '''package android.content.pm;
public class Signature { public byte[] toByteArray() { throw new AssertionError("signature boundary not used"); } }''',
    'android/content/pm/SigningInfo.java': '''package android.content.pm;
public class SigningInfo { public Signature[] getApkContentsSigners() { throw new AssertionError("signature boundary not used"); } }''',
    'android/content/pm/PackageManager.java': '''package android.content.pm;
import fixture.Boundary;
public class PackageManager {
    public static final int GET_SIGNING_CERTIFICATES = 0x08000000, GET_SIGNATURES = 0x40;
    public boolean permission = true;
    public boolean canRequestPackageInstalls() { Boundary.events.add("permission"); return permission; }
    public PackageInfo getPackageInfo(String name, int flags) throws NameNotFoundException { throw new NameNotFoundException(); }
    public PackageInfo getPackageArchiveInfo(String path, int flags) { throw new AssertionError("archive parser not used"); }
    public static class NameNotFoundException extends Exception { }
}''',
    'androidx/core/content/FileProvider.java': '''package androidx.core.content;
import java.io.File;
import android.content.Context;
import android.net.Uri;
import fixture.Boundary;
public final class FileProvider {
    public static File selected;
    public static Uri getUriForFile(Context context, String authority, File file) {
        Boundary.events.add("uri"); selected = file;
        return Uri.parse("content://" + authority + "/updates/" + file.getName());
    }
}''',
    'dezz/status/widget/diagnostics/DiagnosticJournal.java': '''package dezz.status.widget.diagnostics;
public final class DiagnosticJournal {
    public static void infoAsync(String category, String value) { }
    public static void warn(String category, String value) { }
}''',
    'org/json/JSONObject.java': '''package org.json;
import java.util.*;
public class JSONObject {
    private final Map<String, Object> values = new HashMap<>();
    public JSONObject() { }
    public JSONObject(String source) { throw new AssertionError("JSON parsing not used"); }
    public JSONObject put(String key, Object value) { values.put(key, value); return this; }
    public String getString(String key) { return (String)values.get(key); }
    public long getLong(String key) { return ((Number)values.get(key)).longValue(); }
    public int getInt(String key) { return ((Number)values.get(key)).intValue(); }
    public String optString(String key) { return (String)values.getOrDefault(key, ""); }
    public boolean optBoolean(String key) { return (boolean)values.getOrDefault(key, false); }
    public JSONArray getJSONArray(String key) { return (JSONArray)values.get(key); }
}''',
    'org/json/JSONArray.java': '''package org.json;
public class JSONArray {
    public JSONArray(String source) { throw new AssertionError("JSON parsing not used"); }
    public int length() { throw new AssertionError("release selection not used"); }
    public JSONObject getJSONObject(int index) { throw new AssertionError("release selection not used"); }
}''',
    'dezz/status/widget/update/DirectInstallReplay.java': r'''package dezz.status.widget.update;
import android.content.*;
import android.provider.Settings;
import androidx.core.content.FileProvider;
import fixture.Boundary;
import org.json.JSONObject;
import java.io.*;
import java.lang.reflect.Field;
import java.util.*;

public final class DirectInstallReplay {
    static final class Prepared extends NatroUpdater {
        final File selected;
        final JSONObject metadata = new JSONObject();
        int verifies;
        String mutation = "";
        boolean reject;
        Prepared(Context context, UpdateTarget target) throws Exception {
            super(context, target, Runnable::run);
            selected = new File(context.getCacheDir(), target.name() + ".apk");
            if (!selected.createNewFile() && !selected.isFile()) throw new IOException("fixture");
            set(this, "apk", selected); set(this, "candidate", metadata);
        }
        @Override void verify(File apk, JSONObject candidate) throws Exception {
            verifies++; Boundary.events.add("verify");
            same(selected, apk); same(metadata, candidate);
            equal(0, Boundary.intents);
            if (reject) throw new IOException("reverify refused");
            if (mutation.equals("apk")) set(this, "apk", new File(selected.getParent(), "other.apk"));
            if (mutation.equals("candidate")) set(this, "candidate", new JSONObject());
            if (mutation.equals("busy")) set(this, "busy", true);
        }
    }
    static void set(Object target, String name, Object value) throws Exception {
        Field field = NatroUpdater.class.getDeclaredField(name); field.setAccessible(true); field.set(target, value);
    }
    static void equal(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) throw new AssertionError(expected + " != " + actual);
    }
    static void same(Object expected, Object actual) {
        if (expected != actual) throw new AssertionError("selected ownership changed");
    }
    static void refusal(Prepared updater, String message) throws Exception {
        try { updater.installationIntent(); throw new AssertionError("expected refusal"); }
        catch (IOException failure) { equal(message, failure.getMessage()); }
        equal(0, Boundary.intents);
        equal(null, FileProvider.selected);
    }
    public static void main(String[] args) throws Exception {
        String scenario = args[0];
        Context app = new Context(new File(args[1]));
        UpdateTarget target = args.length > 2 ? UpdateTarget.valueOf(args[2]) : UpdateTarget.NATRO;
        Prepared updater = new Prepared(app, target);
        Boundary.reset(); FileProvider.selected = null;
        if (scenario.equals("direct")) {
            Intent intent = updater.installationIntent();
            equal(Intent.ACTION_INSTALL_PACKAGE, intent.getAction());
            equal("application/vnd.android.package-archive", intent.getType());
            equal("content", intent.getData().getScheme());
            equal(app.getPackageName() + ".fileprovider", intent.getData().getAuthority());
            equal(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION, intent.getFlags());
            same(updater.selected, FileProvider.selected);
            equal(List.of("verify", "permission", "uri", "intent"), Boundary.events);
            equal(1, Boundary.intents); equal(1, updater.verifies);
        } else if (scenario.equals("permission")) {
            app.pm.permission = false;
            Intent intent = updater.installationIntent();
            equal(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, intent.getAction());
            equal("package:" + app.getPackageName(), intent.getData().toString());
            equal(Intent.FLAG_ACTIVITY_NEW_TASK, intent.getFlags());
            equal(null, intent.getType()); equal(null, FileProvider.selected);
            equal(List.of("verify", "permission", "intent"), Boundary.events);
        } else if (scenario.equals("verification_failure")) {
            updater.reject = true;
            refusal(updater, "reverify refused");
            equal(List.of("verify"), Boundary.events);
        } else if (scenario.equals("ownership_changed")) {
            updater.mutation = args[3];
            refusal(updater, "Состояние обновления изменилось");
            equal(List.of("verify"), Boundary.events);
        } else if (scenario.equals("not_prepared")) {
            String absent = args[3];
            set(updater, absent, absent.equals("busy") ? true : null);
            refusal(updater, "Нет проверенного APK");
            equal(List.of(), Boundary.events); equal(0, updater.verifies);
        } else if (scenario.equals("reverify_every_request")) {
            updater.installationIntent(); Boundary.reset(); FileProvider.selected = null;
            updater.reject = true;
            refusal(updater, "reverify refused"); equal(2, updater.verifies);
            equal(List.of("verify"), Boundary.events);
        } else throw new AssertionError(scenario);
        System.out.println("PASS " + String.join(" ", args));
    }
}''',
}


class NatroDirectInstallReplay(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.temp = tempfile.TemporaryDirectory(prefix='natro-direct-install-')
        cls.addClassCleanup(cls.temp.cleanup)
        cls.path = Path(cls.temp.name)
        sources = []
        for relative, content in STUBS.items():
            source = cls.path / relative
            source.parent.mkdir(parents=True, exist_ok=True)
            source.write_text(content)
            sources.append(str(source))
        cls.classes = cls.path / 'classes'
        cls.classes.mkdir()
        compiler = [shutil.which('javac')] if shutil.which('javac') else ['java', 'com.sun.tools.javac.Main']
        result = subprocess.run(
            [*compiler, '-d', str(cls.classes), *sources, *map(str, PRODUCTION_SOURCES)],
            capture_output=True, text=True, timeout=30,
        )
        if result.returncode:
            raise AssertionError(result.stdout + result.stderr)

    def scenario(self, name, target='NATRO', detail=None):
        args = [name, str(self.path), target]
        if detail is not None:
            args.append(detail)
        result = subprocess.run(
            ['java', '-cp', str(self.classes), 'dezz.status.widget.update.DirectInstallReplay', *args],
            capture_output=True, text=True, timeout=8,
        )
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)

    def test_all_targets_open_direct_installer(self):
        for target in ('NATRO', 'NAVIGATOR', 'MUSIC'):
            with self.subTest(target=target):
                self.scenario('direct', target)

    def test_unknown_sources_permission_opens_only_settings(self):
        for target in ('NATRO', 'NAVIGATOR', 'MUSIC'):
            with self.subTest(target=target):
                self.scenario('permission', target)

    def test_verification_failure_cannot_build_an_intent(self):
        self.scenario('verification_failure')

    def test_every_explicit_request_reverifies_prepared_bytes(self):
        self.scenario('reverify_every_request')

    def test_rejects_changed_ownership_after_verification(self):
        for field in ('apk', 'candidate', 'busy'):
            with self.subTest(field=field):
                self.scenario('ownership_changed', detail=field)

    def test_missing_preparation_or_busy_does_not_verify_or_build_intent(self):
        for field in ('apk', 'candidate', 'busy'):
            with self.subTest(field=field):
                self.scenario('not_prepared', detail=field)


if __name__ == '__main__':
    unittest.main()
