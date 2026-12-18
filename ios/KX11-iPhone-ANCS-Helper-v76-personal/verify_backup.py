#!/usr/bin/env python3
"""Backup-specific contract, independent of Files signing and packaging checks."""
import shutil
import subprocess
from verify_files import ROOT, APP, plist


def verify_schedule(triggers):
    # The built app and the re-signed app can have different permitted identifiers.
    source = triggers.split("// BEGIN backup scheduling policy", 1)[1].split("// END backup scheduling policy", 1)[0]
    assert f'"{APP}.backup"' not in triggers
    for code in ('Bundle.main.object(forInfoDictionaryKey: "BGTaskSchedulerPermittedIdentifiers")',
                 "BackupSchedule.identifier(permitted)", "register(forTaskWithIdentifier: identifier",
                 "refreshIdentifier = identifier", "BGAppRefreshTaskRequest(identifier: identifier)",
                 "cancel(taskRequestWithIdentifier: identifier)", "try BGTaskScheduler.shared.submit(request)",
                 "refresh_identifier_missing", "refresh_registration_rejected", "refresh_submission_rejected",
                 "ANCSConnectionJournal.shared.append", "check(networkAvailable: true)",
                 "networkRecovered: networkAvailable && retryOnNetwork", "manager.schedule(complete: false)"):
        assert code in triggers, code
    assert "try? BGTaskScheduler" not in triggers and "try!" not in triggers
    assert triggers.count("BGTaskScheduler.shared.register(") == 1
    assert triggers.index("guard !started") < triggers.index("registerRefresh()") < triggers.index("BGTaskScheduler.shared.register(")
    if not shutil.which("swift"):
        print("SKIP: Swift unavailable. Run scheduling policy cases on macOS.")
        return
    # Execute the production selector, timing and retry policy, with no iOS runtime stubs.
    cases = """
let original = "ru.natro.kx11ancshelper.backup"
let signed = "ru.natro.kx11ancshelper.QATEST1234.backup"
precondition(BackupSchedule.identifier([original]) == original)
precondition(BackupSchedule.identifier([signed]) == signed)
precondition(BackupSchedule.identifier(["unrelated.task", signed]) == signed)
precondition(BackupSchedule.identifier(nil) == nil)
precondition(BackupSchedule.identifier([String]()) == nil)
precondition(BackupSchedule.identifier([original, signed]) == nil)
precondition(BackupSchedule.identifier([".backup"]) == nil)
precondition(BackupSchedule.identifier(["bad value.backup"]) == nil)
precondition(BackupSchedule.identifier([123]) == nil)
precondition(BackupSchedule.identifier(["unrelated.task"]) == nil)
let when = Date(timeIntervalSince1970: 86399)
let gmt = TimeZone(secondsFromGMT: 0)!
let east = TimeZone(secondsFromGMT: 10800)!
precondition(BackupSchedule.earliest(complete: false, now: when) == when.addingTimeInterval(3600))
precondition(BackupSchedule.earliest(complete: true, now: when, zone: gmt).timeIntervalSince1970 == 86400)
precondition(BackupSchedule.earliest(complete: true, now: when, zone: east).timeIntervalSince1970 == 162000)
for bits in 0..<32 {
    let forced = bits & 1 != 0
    let done = bits & 2 != 0
    let attempted = bits & 4 != 0
    let cooldown = bits & 8 != 0
    let online = bits & 16 != 0
    let shouldSkip = !forced && (done || (attempted && cooldown && !online))
    let run = BackupSchedule.shouldCheck(force: forced, verified: done, attempted: attempted,
                                        withinCooldown: cooldown, networkRecovered: online)
    precondition(run != shouldSkip)
}
print("PASS: signed and rewritten backup identifiers, retry and midnight, 32 trigger combinations")
"""
    subprocess.run(["swift", "-"], input="import Foundation\n" + source + cases, text=True, check=True)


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
    verify_schedule(triggers)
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
