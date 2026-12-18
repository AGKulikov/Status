#!/usr/bin/env python3
"""Audit target membership and signing boundaries. Darwin can also inspect an actual app."""
import argparse
import datetime
import fnmatch
import plistlib
import re
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parent
APP = "ru.natro.kx11ancshelper"
GROUP = APP + ".files"
NETWORKS = {"10.0.0.0/8", "172.16.0.0/12", "192.168.0.0/16", "169.254.0.0/16"}


def plist(path):
    return plistlib.loads(path.read_bytes())


def validate_plists(app, files):
    assert app["NSLocalNetworkUsageDescription"]
    assert files["CFBundleDisplayName"] == "Natro"
    extension = files["NSExtension"]
    assert extension["NSExtensionPointIdentifier"] == "com.apple.fileprovider-nonui"
    assert extension["NSExtensionPrincipalClass"].endswith(".DriveProvider")
    assert extension["NSExtensionFileProviderSupportsEnumeration"] is True
    for info in (app, files):
        ats = info["NSAppTransportSecurity"]
        assert set(ats) == {"NSAllowsLocalNetworking", "NSExceptionDomains"}
        assert ats["NSAllowsLocalNetworking"] is True
        assert ats["NSExceptionDomains"] == {
            host: {"NSExceptionAllowsInsecureHTTPLoads": True} for host in NETWORKS
        }


def source():
    tabs = (ROOT / "KX11ANCSHelper/CarControlUI.swift").read_text()
    assert "func applicationWillEnterForeground()" in tabs
    assert "settingsController.applicationWillEnterForeground()" in tabs
    project = (ROOT / "KX11ANCSHelper.xcodeproj/project.pbxproj").read_text()
    # Resolve the written references rather than counting detached source declarations.
    text = re.sub(r"/\*.*?\*/", "", project)
    objects = re.findall(r"^\t\t([0-9A-F]{24})\s*=\s*\{([^\n]+|\n.*?\n\t\t)\};$", text, re.S | re.M)
    assert len(objects) == len(dict(objects)), "Duplicate project object"
    graph = dict(objects)
    assert graph and set(re.findall(r"\b[0-9A-F]{24}\b", text)) == set(graph), "Dangling project reference"
    def ref(body, key):
        return re.search(r"\b" + key + r"\s*=\s*([0-9A-F]{24})\s*;", body).group(1)
    def refs(body, key):
        value = re.search(r"\b" + key + r"\s*=\s*\((.*?)\);", body, re.S).group(1)
        return re.findall(r"\b[0-9A-F]{24}\b", value)
    targets = {re.search(r"\bname = (\w+);", body).group(1): ident
               for ident, body in graph.items() if "isa = PBXNativeTarget;" in body}
    assert set(targets) == {"KX11ANCSHelper", "NatroFiles", "NatroLiveActivityExtension"}
    assert set(refs(graph[ref(text, "rootObject")], "targets")) == set(targets.values())
    for name, ident in targets.items():
        target = graph[ident]
        phases = [graph[key] for key in refs(target, "buildPhases")]
        def members(phase):
            return [ref(graph[obj], "fileRef") for body in phases
                    if "isa = PBX" + phase + "BuildPhase;" in body for obj in refs(body, "files")]
        swift = [re.search(r"path = (\S+\.swift);", graph[file]).group(1) for file in members("Sources")]
        assert len(swift) == len(set(swift))
        if name == "NatroFiles":
            assert set(swift) == {"DriveClient.swift", "DriveProvider.swift"}
        elif name == "KX11ANCSHelper":
            assert "DriveClient.swift" in swift and "DriveSettingsViewController.swift" in swift
            assert "DriveProvider.swift" not in swift
            assert {"BackupHistory.swift", "DailyBackupStore.swift", "DailyBackup.swift",
                    "BackupViewController.swift"}.issubset(swift)
            expected = {value for key, value in targets.items() if key != name}
            assert {ref(graph[dep], "target") for dep in refs(target, "dependencies")} == expected
            assert set(members("CopyFiles")) == {ref(graph[ext], "productReference") for ext in expected}
        else:
            assert all(not file.startswith("Drive") and "Backup" not in file for file in swift)
        configs = refs(graph[ref(target, "buildConfigurationList")], "buildConfigurations")
        assert len(configs) == 2
        for config in configs:
            settings = graph[config]
            assert "CURRENT_PROJECT_VERSION = 75;" in settings and "MARKETING_VERSION = 75.0;" in settings
            assert f"CODE_SIGN_ENTITLEMENTS = {name}/{name}.entitlements;" in settings
            assert f"INFOPLIST_FILE = {name}/Info.plist;" in settings
            if name == "NatroFiles":
                assert "APPLICATION_EXTENSION_API_ONLY = YES;" in settings
                assert "IPHONEOS_DEPLOYMENT_TARGET = 16.0;" in settings
                assert f"PRODUCT_BUNDLE_IDENTIFIER = {APP}.fileprovider;" in settings
        grants = plist(ROOT / name / (name + ".entitlements"))
        if name == "NatroLiveActivityExtension":
            assert "keychain-access-groups" not in grants
        else:
            assert grants == {"keychain-access-groups": [
                "$(AppIdentifierPrefix)$(PRODUCT_BUNDLE_IDENTIFIER)", "$(AppIdentifierPrefix)" + GROUP
            ]}
    validate_plists(plist(ROOT / "KX11ANCSHelper/Info.plist"), plist(ROOT / "NatroFiles/Info.plist"))
    client = (ROOT / "NatroFiles/DriveClient.swift").read_text()
    ui = (ROOT / "KX11ANCSHelper/DriveSettingsViewController.swift").read_text()
    provider = (ROOT / "NatroFiles/DriveProvider.swift").read_text()
    assert "NSFileProviderReplicatedExtension" in provider and "class DriveProvider" in provider
    for code in ("https://", ".TLSv12", "SecCertificateCopyData", "SHA256.hash", "kSecAttrAccessGroup",
                 "kSecAttrAccessibleWhenUnlockedThisDeviceOnly", "willPerformHTTPRedirection", GROUP):
        assert code in client
    assert "http://" not in client and "UserDefaults" not in client
    assert "try DriveClient.domainID()" in ui and "existing.identifier == identity" in ui
    assert "DriveClient.fingerprint(host:" in ui and "DriveClient.pair(host:" in ui
    assert 'displayName: "Natro"' in ui and "NSFileProviderManager.add(domain)" in ui
    assert ui.index(".waitForChanges(") < ui.index("NSFileProviderManager.remove(") < ui.index("DriveClient.unpair()")
    assert "DriveClient.changeHost(" in ui and "signalEnumerator(for: .workingSet)" in ui
    backup = (ROOT / "KX11ANCSHelper/DailyBackupStore.swift").read_text()
    controller = (ROOT / "KX11ANCSHelper/BackupViewController.swift").read_text()
    triggers = (ROOT / "KX11ANCSHelper/DailyBackup.swift").read_text()
    app_info = plist(ROOT / "KX11ANCSHelper/Info.plist")
    assert app_info["NSFaceIDUsageDescription"]
    assert app_info["BGTaskSchedulerPermittedIdentifiers"] == [APP + ".backup"]
    assert "fetch" in app_info["UIBackgroundModes"]
    assert "DailyBackup.shared.connection(snapshot.phase == .active && snapshot.peerReady)" in (
        ROOT / "KX11ANCSHelper/ViewController.swift").read_text()
    assert "DailyBackup.shared.start()" in (ROOT / "KX11ANCSHelper/AppDelegate.swift").read_text()
    for code in ("BGAppRefreshTaskRequest", "NWPathMonitor", "NSCalendarDayChanged", "operation?.cancel()"):
        assert code in triggers
    for code in ("kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly", "kSecAttrAccessGroup as String: group",
                 "isExcludedFromBackup = true", "digest(incoming) == hash", "config() == active",
                 "reviewTarget(copy) == approved", "NATROBK1", "rename(incoming.path", "try writeIndex(index)"):
        assert code in backup
    assert backup.index("digest(incoming) == hash") < backup.index("index.prepare") < backup.index("rename(incoming.path")
    assert "UserDefaults" not in backup and "print(" not in backup and "UIPasteboard" not in controller
    assert controller.index("evaluatePolicy(.deviceOwnerAuthentication") < controller.index("shared.returnForReview")
    for code in ("token != grant.token", "backupToken", 'perform("backup-return"', 'perform("backup"',
                 'http.value(forHTTPHeaderField: "X-Natro-SHA256")', "password.utf8.count <= 128"):
        assert code in client
    assert "backupToken" not in provider and "DailyBackup" not in provider
    print("PASS: Helper backup wiring, private Keychain, scoped TLS requests, archive validation and local approval")
    print("PASS: Helper 75 target graph, extension membership, local network, pairing and Keychain declarations")


def signed_info(bundle, info):
    subprocess.run(["codesign", "--verify", "--strict", str(bundle)], check=True)
    actual = plistlib.loads(subprocess.check_output(["codesign", "-d", "--entitlements", "-", str(bundle)],
                                                   stderr=subprocess.DEVNULL))
    profile = plistlib.loads(subprocess.check_output(["security", "cms", "-D", "-i",
                                                     str(bundle / "embedded.mobileprovision")]))
    assert profile["ExpirationDate"] > datetime.datetime.now(datetime.timezone.utc).replace(tzinfo=None)
    permitted = profile["Entitlements"]
    own = actual["application-identifier"]
    assert own.endswith("." + info["CFBundleIdentifier"])
    assert fnmatch.fnmatchcase(own, permitted["application-identifier"])
    assert own.split(".", 1)[0] in profile["ApplicationIdentifierPrefix"]
    team = actual["com.apple.developer.team-identifier"]
    assert team in profile["TeamIdentifier"]
    groups = actual.get("keychain-access-groups", [])
    for group in groups:
        assert any(fnmatch.fnmatchcase(group, pattern) for pattern in permitted["keychain-access-groups"])
    return team, own, groups


def built(path, check_signatures):
    packages = [path, path / "PlugIns/NatroFiles.appex", path / "PlugIns/NatroLiveActivityExtension.appex"]
    metadata = [plist(bundle / "Info.plist") for bundle in packages]
    validate_plists(*metadata[:2])
    assert metadata[1]["NSExtension"]["NSExtensionPrincipalClass"] == "NatroFiles.DriveProvider"
    assert metadata[2]["NSExtension"]["NSExtensionPointIdentifier"] == "com.apple.widgetkit-extension"
    assert len({row["CFBundleIdentifier"] for row in metadata}) == 3
    for bundle, info in zip(packages, metadata):
        assert info["CFBundleVersion"] == "75" and info["CFBundleShortVersionString"] == "75.0"
        assert (bundle / info["CFBundleExecutable"]).is_file()
    print("PASS: Helper 75 product with File Provider and Live Activity")
    if check_signatures:
        identities = [signed_info(bundle, info) for bundle, info in zip(packages, metadata)]
        assert len({row[0] for row in identities}) == 1
        shared = identities[0][1].split(".", 1)[0] + "." + GROUP
        for (_, own, groups), base in zip(identities[:2], (APP, APP + ".fileprovider")):
            # A signing tool may retain the original private group suffix while
            # rewriting the bundle ID. Check it still belongs to this target.
            original = own.split(".", 1)[0] + "." + base
            assert groups and groups[0] in (own, original) and shared in groups[1:]
            assert len(groups) == 2
        assert shared not in identities[2][2]
        print("PASS: signed app and both extensions, profiles, group order and shared Keychain access")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    flavor = parser.add_mutually_exclusive_group()
    flavor.add_argument("--built", type=Path)
    flavor.add_argument("--signed", type=Path)
    args = parser.parse_args()
    source()
    if args.built or args.signed:
        built(args.built or args.signed, bool(args.signed))
