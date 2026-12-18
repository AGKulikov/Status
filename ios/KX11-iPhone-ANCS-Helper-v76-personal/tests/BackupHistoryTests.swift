// Real BackupHistory policy, compiled with the production source by the contract script.
import Foundation

func runBackupHistoryTests() throws {
    var history = BackupHistory()
    let key = UUID()
    let other = UUID()
    let firstPeer = String(repeating: "a", count: 64)
    let secondPeer = String(repeating: "b", count: 64)
    func certificate(_ id: UUID) -> String { id == other ? secondPeer : firstPeer }
    func hash(_ value: Int) -> String { String(format: "%064d", value) }
    let instant = Date(timeIntervalSince1970: 86_399)
    precondition(BackupHistory.day(instant, timeZone: TimeZone(secondsFromGMT: 0)!) == "1970-01-01")
    precondition(BackupHistory.day(instant, timeZone: TimeZone(secondsFromGMT: 10_800)!) == "1970-01-02")

    for number in 1...10 {
        let date = String(format: "2026-12-%02d", number)
        let item = try history.prepare(day: date, hash: hash(number), key: key, repair: false, certificateForKey: certificate)
        precondition(history.records.count == number - 1)
        try history.recover(hashOnDisk: item.hash)
        precondition(history.records.first == item)
    }
    let original = history.records
    do {
        _ = try history.prepare(day: "2026-12-10", hash: hash(11), key: key, repair: false, certificateForKey: certificate)
        preconditionFailure("duplicate day accepted")
    } catch BackupHistory.Failure.duplicate {}
    precondition(history.records == original && history.pending == nil)
    let key2 = UUID()
    let candidate = try history.prepare(day: "2026-12-11", hash: hash(11), key: key2, repair: false, certificateForKey: certificate)
    precondition(candidate.slot == original.last!.slot)
    let journal = try JSONEncoder().encode(history)
    // Process died before swap. The complete old set must survive.
    var before = try JSONDecoder().decode(BackupHistory.self, from: journal)
    try before.recover(hashOnDisk: original.last!.hash)
    precondition(before.records == original && before.pending == nil)
    // Process died after swap. Validate the new file and complete once.
    var after = try JSONDecoder().decode(BackupHistory.self, from: journal)
    try after.recover(hashOnDisk: candidate.hash)
    try after.recover(hashOnDisk: candidate.hash)
    precondition(after.records.count == 10 && after.records.first == candidate)
    precondition(after.records.last!.day == "2026-12-02")
    precondition(after.records.dropFirst().allSatisfy { $0.key == key })
    // An interrupted write or a bad hash cannot remove any previous entry.
    do {
        try history.recover(hashOnDisk: hash(999))
        preconditionFailure("bad digest accepted")
    } catch BackupHistory.Failure.damaged {}
    precondition(history.records == original && history.pending == candidate)
    history.cancelPending()
    precondition(history.records == original && history.pending == nil)
    let repair = try after.prepare(day: candidate.day, hash: hash(12), key: key, repair: true, certificateForKey: certificate)
    precondition(repair.slot == candidate.slot)
    // A damaged same-day slot was observed before preparing the repair.
    // If the process dies before rename, both missing/bad magic (nil) and
    // a complete but incorrect digest must permit retry without losing a key.
    let repairJournal = try JSONEncoder().encode(after)
    let damagedSet = after.records
    for prior in [nil, hash(999), candidate.hash] as [String?] {
        var retry = try JSONDecoder().decode(BackupHistory.self, from: repairJournal)
        precondition(retry.repairing)
        let acknowledged = try retry.recover(hashOnDisk: prior)
        precondition(!acknowledged && retry.pending == nil && retry.records == damagedSet)
        let retried = try retry.prepare(day: candidate.day, hash: hash(13), key: key,
                                        repair: true, certificateForKey: certificate)
        precondition(retried.slot == candidate.slot)
        try retry.recover(hashOnDisk: retried.hash)
        precondition(retry.records.first == retried && retry.records.count == 10)
        precondition(retry.records.dropFirst().elementsEqual(damagedSet.dropFirst()))
    }
    // If the replacement was already renamed, recovering twice commits once.
    let committed = try after.recover(hashOnDisk: repair.hash)
    let repeated = try after.recover(hashOnDisk: repair.hash)
    precondition(committed && !repeated)
    precondition(after.records.count == 10 && after.records.first == repair)
    // Changing a password on the same unit must not create a second daily
    // archive. Changing the pinned unit must not satisfy today's check.
    do {
        _ = try after.prepare(day: repair.day, hash: hash(14), key: key2,
                              repair: false, certificateForKey: certificate)
        preconditionFailure("changed password bypassed daily limit")
    } catch BackupHistory.Failure.duplicate {}
    let unmatched = try after.record(day: repair.day, certificate: secondPeer, certificateForKey: certificate)
    precondition(unmatched == nil)
    do {
        _ = try after.prepare(day: repair.day, hash: hash(14), key: other,
                              repair: true, certificateForKey: certificate)
        preconditionFailure("another unit's archive was repairable")
    } catch BackupHistory.Failure.invalid {}
    let second = try after.prepare(day: repair.day, hash: String(repeating: "b", count: 64),
                                   key: other, repair: false, certificateForKey: certificate)
    precondition(!after.repairing && second.slot != repair.slot)
    try after.recover(hashOnDisk: second.hash)
    let restored = try JSONDecoder().decode(BackupHistory.self, from: JSONEncoder().encode(after))
    try restored.check()
    let firstMatch = try restored.record(day: repair.day, certificate: firstPeer, certificateForKey: certificate)
    let secondMatch = try restored.record(day: repair.day, certificate: secondPeer, certificateForKey: certificate)
    precondition(firstMatch == repair && secondMatch == second && restored.records.count == 10)
    precondition(firstMatch?.fileName != secondMatch?.fileName)
    // Clock rollback: the oldest entry belongs to the same day on another unit.
    var rolledBack = history
    let oldest = original.last!
    let extra = try rolledBack.prepare(day: oldest.day, hash: hash(15), key: other,
                                       repair: false, certificateForKey: certificate)
    precondition(extra.slot != oldest.slot)
    try rolledBack.recover(hashOnDisk: extra.hash)
    precondition(rolledBack.records.contains(oldest) && rolledBack.records.count == 10)
    print("PASS: day and peer isolation, ten-slot rotation, password change, swap, repair restart, clock rollback")
}

@main
struct BackupHistoryTests {
    static func main() throws { try runBackupHistoryTests() }
}
