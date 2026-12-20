#!/usr/bin/env python3
"""Audit target membership and signing boundaries. Darwin can also inspect an actual app."""
import argparse
import datetime
import fnmatch
import plistlib
import re
import shutil
import tempfile
import subprocess
import struct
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


def recovery(client):
    assert client.count("DriveReadRecovery.run(") == 2
    assert 'DriveReadRecovery.run(.probe)' in client and 'DriveReadRecovery.run(.root)' in client
    assert "guard try requiredGrant() == saved" in client
    assert "config.waitsForConnectivity = wait != nil" in client
    assert "config.timeoutIntervalForResource = wait ??" in client
    assert 'makeSession(verifier, operation: "hello")' in client
    assert "makeSession(verifier, operation: operation)" in client
    pair = client[client.index("static func pair(host:"):client.index("static func confirmPairing(")]
    assert "DriveReadRecovery" not in pair
    # Run the actual Swift read-only retry code independently of UIKit and real credentials.
    policy = client.split("// BEGIN drive read recovery", 1)[1].split("// END drive read recovery", 1)[0]
    if not shutil.which("swiftc"):
        print("SKIP: Swift compiler unavailable. Run Drive read recovery on macOS.")
        return
    with tempfile.TemporaryDirectory() as temp:
        src = Path(temp) / "Policy.swift"
        executable = Path(temp) / "verify"
        src.write_text("import Foundation\n" + policy)
        cases = ROOT / "tests/DriveReadRecoveryTests.swift"
        subprocess.run(["swiftc", "-parse-as-library", str(src), str(cases), "-o", str(executable)], check=True)
        subprocess.run([str(executable)], check=True)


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
            expected = {value for key, value in targets.items() if key != name}
            assert {ref(graph[dep], "target") for dep in refs(target, "dependencies")} == expected
            assert set(members("CopyFiles")) == {ref(graph[ext], "productReference") for ext in expected}
        else:
            assert all(not file.startswith("Drive") for file in swift)
        configs = refs(graph[ref(target, "buildConfigurationList")], "buildConfigurations")
        assert len(configs) == 2
        for config in configs:
            settings = graph[config]
            assert "CURRENT_PROJECT_VERSION = 76;" in settings and "MARKETING_VERSION = 76.0;" in settings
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
    recovery(client)
    ui = (ROOT / "KX11ANCSHelper/DriveSettingsViewController.swift").read_text()
    provider = (ROOT / "NatroFiles/DriveProvider.swift").read_text()
    assert "NSFileProviderReplicatedExtension" in provider and "class DriveProvider" in provider
    for code in ("https://", ".TLSv12", "SecCertificateCopyData", "SHA256.hash", "kSecAttrAccessGroup",
                 "kSecAttrAccessibleWhenUnlockedThisDeviceOnly", "willPerformHTTPRedirection", GROUP):
        assert code in client
    assert "http://" not in client and "UserDefaults" not in client
    assert "try DriveClient.domainID()" in ui and "existing.identifier == identity" in ui
    assert "DriveClient.fingerprint(host:" in ui and "DriveClient.pair(host:" in ui
    # The human compares four groups. Only the full leaf from the rejected
    # discovery challenge may authorize the subsequent PIN-bearing POST.
    probe = client[client.index("private static func probe("):client.index("static func pair(host:")]
    pair = client[client.index("static func pair(host:"):client.index("static func confirmPairing(")]
    assert "expected: nil" in probe and "request.httpBody" not in probe and "Authorization" not in probe
    assert "return digest" in probe and "prefix(16)" not in probe and "fingerprint.prefix(16)" in ui
    assert "hex(fingerprint, 64)" in pair and "expected: fingerprint" in pair
    assert pair.count('perform("pair"') == 1
    assert "let accept = expected == full && !rejected && !invalid" in client
    assert "site.host == host" in client and "site.port == DriveClient.port" in client
    assert 'site.protocol == "https"' in client and "completionHandler(.cancelAuthenticationChallenge, nil)" in client
    assert "Сверка кода до ввода PIN" in client and "Привязка после ввода PIN" in client
    assert 'issue.userInfo["NatroDriveMessage"]' in ui and "issue.localizedDescription" not in ui
    assert ui.index("self.record(.probe)") < ui.index("self.record(.received)") < ui.index("self.record(.pair)")
    assert ui.index("self.record(.pair)") < ui.index("self.record(.saved)") < ui.index("record(.ready)")
    assert 'DriveClient.Failure(rawValue: $0)' in ui
    assert 'ANCSConnectionJournal.shared.append("files-drive", "stage=" + stage.rawValue + suffix)' in ui
    assert 'displayName: "Natro"' in ui and "NSFileProviderManager.add(domain)" in ui
    assert ui.index(".waitForChanges(") < ui.index("NSFileProviderManager.remove(") < ui.index("DriveClient.unpair()")
    assert "DriveClient.changeHost(" in ui and "signalEnumerator(for: .workingSet)" in ui
    assert ui.index("signalEnumerator(for: .rootContainer)") < ui.index("signalEnumerator(for: .workingSet)")
    assert ui.index("record(.root)") < ui.index("record(.recentsPending)") < ui.index("record(.ready)")
    print("PASS: Helper 76 target graph, extension membership, local network, pairing and Keychain declarations")


def signed_rights(bundle, info):
    # codesign may render a human-readable dictionary by default. Request XML
    # explicitly and handle old hosts with a binary signature blob prefix.
    raw = subprocess.check_output(["codesign", "-d", "--entitlements", "-", "--xml", str(bundle)])
    if raw.startswith(b"\xfa\xde\x71\x71"):
        raw = raw[8:]
    if raw.lstrip().startswith((b"<?xml", b"<plist", b"bplist")):
        return plistlib.loads(raw.strip())
    # Read the XML entitlement slot of the already verified arm64 signature.
    binary = (bundle / info["CFBundleExecutable"]).read_bytes()
    magic, cpu, _, _, count = struct.unpack_from("<5I", binary)
    assert (magic, cpu) == (0xfeedfacf, 0x100000c)
    at = 32
    for _ in range(count):
        command, length = struct.unpack_from("<II", binary, at)
        if command == 0x1d:
            start, size = struct.unpack_from("<II", binary, at + 8)
            kind, total, slots = struct.unpack_from(">III", binary, start)
            assert kind == 0xfade0cc0 and total <= size
            for n in range(slots):
                slot, offset = struct.unpack_from(">II", binary, start + 12 + n * 8)
                if slot == 5:
                    begin = start + offset
                    tag, length = struct.unpack_from(">II", binary, begin)
                    assert tag == 0xfade7171 and offset + length <= total
                    return plistlib.loads(binary[begin+8:begin+length])
            break
        at += length
    raise ValueError("Missing signed entitlement record")


def signed_info(bundle, info):
    subprocess.run(["codesign", "--verify", "--strict", str(bundle)], check=True)
    actual = signed_rights(bundle, info)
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
        assert info["CFBundleVersion"] == "76" and info["CFBundleShortVersionString"] == "76.0"
        assert (bundle / info["CFBundleExecutable"]).is_file()
    print("PASS: Helper 76 product with File Provider and Live Activity")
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
