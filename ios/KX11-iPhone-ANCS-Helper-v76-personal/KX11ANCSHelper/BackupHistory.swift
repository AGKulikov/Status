// SPDX-License-Identifier: GPL-3.0-or-later
import Foundation

/// Ten private, fixed slots. Save the intended change before renaming the
/// verified file, so a kill between file and index commits is recoverable.
struct BackupHistory: Codable {
    struct Record: Codable, Equatable {
        let day: String
        let slot: Int
        let hash: String
        let key: UUID
        var fileName: String { "Natro-\(day)-\(hash.prefix(8)).natrobackup" }
    }
    static let limit = 10
    private(set) var records: [Record] = []
    private(set) var pending: Record?

    static func day(_ date: Date, timeZone: TimeZone = .current) -> String {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = timeZone
        let values = calendar.dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", values.year!, values.month!, values.day!)
    }

    enum Failure: Error { case invalid, duplicate, damaged }

    func check() throws {
        let all = records + [pending].compactMap { $0 }
        guard records.count <= Self.limit,
              Set(records.map(\.slot)).count == records.count,
              Set(records.map { $0.day + ":" + $0.key.uuidString }).count == records.count,
              all.allSatisfy({ record in
                  (0..<Self.limit).contains(record.slot) &&
                  record.day.range(of: #"^[0-9]{4}-[0-9]{2}-[0-9]{2}$"#, options: .regularExpression) != nil &&
                  record.hash.range(of: #"^[0-9a-f]{64}$"#, options: .regularExpression) != nil
              }) else { throw Failure.invalid }
    }

    /// Use the original private Keychain binding, including for v75 archives.
    /// Changing a password creates a new key, but not a new head unit.
    func record(day: String, certificate: String,
                certificateForKey: (UUID) throws -> String) throws -> Record? {
        var result: Record?
        for copy in records where copy.day == day {
            guard try certificateForKey(copy.key) == certificate else { continue }
            guard result == nil else { throw Failure.invalid }
            result = copy
        }
        return result
    }

    /// The caller may replace today's matching copy only after proving it is unreadable.
    mutating func prepare(day: String, hash: String, key: UUID, repair: Bool,
                          certificateForKey: (UUID) throws -> String) throws -> Record {
        guard pending == nil else { throw Failure.invalid }
        let today = try record(day: day, certificate: certificateForKey(key), certificateForKey: certificateForKey)
        if today != nil && !repair { throw Failure.duplicate }
        guard !repair || today != nil else { throw Failure.invalid }
        let used = Set(records.map(\.slot))
        let free = (0..<Self.limit).first { !used.contains($0) }
        // A clock change can leave a different unit's copy for this day at the
        // very end. Never mistake it for a repair or rotate over it.
        guard let slot = today?.slot ?? free ?? records.last(where: { $0.day != day })?.slot
        else { throw Failure.invalid }
        let next = Record(day: day, slot: slot, hash: hash, key: key)
        pending = next
        try check()
        return next
    }

    mutating func cancelPending() { pending = nil }

    /// A same-day replacement in the same slot can only be a repair. This
    /// also identifies pre-upgrade journals without adding a new schema field.
    var repairing: Bool {
        guard let next = pending else { return false }
        return records.contains { $0.slot == next.slot && $0.day == next.day }
    }

    @discardableResult
    mutating func recover(hashOnDisk: String?) throws -> Bool {
        guard let next = pending else { return false }
        let old = records.first { $0.slot == next.slot }
        if hashOnDisk == next.hash {
            records.removeAll { $0.slot == next.slot }
            records.insert(next, at: 0)
        } else if hashOnDisk != old?.hash && !repairing {
            // A normal rotation must not dismiss an unexplained hash mismatch.
            throw Failure.damaged
        }
        // Before the repair's rename the original slot may still be missing
        // or corrupt. Keep its record and key, roll back only the intent, and
        // let run() verify it again before another repair. No success is implied.
        pending = nil
        try check()
        return hashOnDisk == next.hash
    }
}
