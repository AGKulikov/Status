// Real BackupHistory policy, compiled with the production source by the contract script.
import Foundation

func runBackupHistoryTests() throws {
    var history = BackupHistory()
    let key = UUID()
    func hash(_ value: Int) -> String { String(format: "%064d", value) }
    let instant = Date(timeIntervalSince1970: 86_399)
    precondition(BackupHistory.day(instant, timeZone: TimeZone(secondsFromGMT: 0)!) == "1970-01-01")
    precondition(BackupHistory.day(instant, timeZone: TimeZone(secondsFromGMT: 10_800)!) == "1970-01-02")

    for number in 1...10 {
        let date = String(format: "2026-12-%02d", number)
        let item = try history.prepare(day: date, hash: hash(number), key: key, repair: false)
        precondition(history.records.count == number - 1)
        try history.recover(hashOnDisk: item.hash)
        precondition(history.records.first == item)
    }
    let original = history.records
    do {
        _ = try history.prepare(day: "2026-12-10", hash: hash(11), key: key, repair: false)
        preconditionFailure("duplicate day accepted")
    } catch BackupHistory.Failure.duplicate {}
    precondition(history.records == original && history.pending == nil)
    let key2 = UUID()
    let candidate = try history.prepare(day: "2026-12-11", hash: hash(11), key: key2, repair: false)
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
    let repair = try after.prepare(day: candidate.day, hash: hash(12), key: key, repair: true)
    precondition(repair.slot == candidate.slot)
    try after.recover(hashOnDisk: repair.hash)
    precondition(after.records.count == 10 && after.records.first == repair)
    print("PASS: local day, duplicate suppression, ten-slot rotation, changed password, interrupted swap, corrupted digest, repair")
}

@main
struct BackupHistoryTests {
    static func main() throws { try runBackupHistoryTests() }
}
