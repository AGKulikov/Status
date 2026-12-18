#!/usr/bin/env python3
"""Backup-specific contract, independent of Files signing and packaging checks."""
from verify_files import ROOT, APP, plist


def verify():
    project = (ROOT / "KX11ANCSHelper.xcodeproj/project.pbxproj").read_text()
    phases = project.split("/* Begin PBXSourcesBuildPhase section */")[1].split("/* End PBXSourcesBuildPhase section */")[0]
    targets = phases.split("isa = PBXSourcesBuildPhase;")[1:]
    assert len(targets) == 3
    for name in ("BackupHistory.swift", "DailyBackupStore.swift", "DailyBackup.swift", "BackupViewController.swift"):
        member = f"/* {name} in Sources */"
        assert sum(phase.count(member) for phase in targets) == 1
        assert any(member in phase and "/* ViewController.swift in Sources */" in phase for phase in targets)
    client = (ROOT / "NatroFiles/DriveClient.swift").read_text()
    provider = (ROOT / "NatroFiles/DriveProvider.swift").read_text()
    ui = (ROOT / "KX11ANCSHelper/DriveSettingsViewController.swift").read_text()
    assert "try DriveClient.confirmPairing" in (ROOT / "KX11ANCSHelper/DailyBackupStore.swift").read_text()
    assert "saved.domain == grant.filesDomain" in client and "saved.certificate == grant.certificate" in client
    assert "kSecAttrAccessibleWhenUnlockedThisDeviceOnly" in client
    assert "backupNotice" in ui and "synchronizeHost" in ui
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


if __name__ == "__main__":
    verify()
