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
        var fileName: String { "Natro-\(day).natrobackup" }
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
              Set(records.map(\.day)).count == records.count,
              all.allSatisfy({ record in
                  (0..<Self.limit).contains(record.slot) &&
                  record.day.range(of: #"^[0-9]{4}-[0-9]{2}-[0-9]{2}$"#, options: .regularExpression) != nil &&
                  record.hash.range(of: #"^[0-9a-f]{64}$"#, options: .regularExpression) != nil
              }) else { throw Failure.invalid }
    }

    /// The caller may replace today's copy only after proving it is unreadable.
    mutating func prepare(day: String, hash: String, key: UUID, repair: Bool) throws -> Record {
        guard pending == nil else { throw Failure.invalid }
        let today = records.first { $0.day == day }
        if today != nil && !repair { throw Failure.duplicate }
        let used = Set(records.map(\.slot))
        let free = (0..<Self.limit).first { !used.contains($0) }
        guard let slot = today?.slot ?? free ?? records.last?.slot else { throw Failure.invalid }
        let next = Record(day: day, slot: slot, hash: hash, key: key)
        pending = next
        try check()
        return next
    }

    mutating func cancelPending() { pending = nil }

    /// If neither hash matches, keep the journal and do not evict another slot.
    mutating func recover(hashOnDisk: String?) throws {
        guard let next = pending else { return }
        let old = records.first { $0.slot == next.slot }
        if hashOnDisk == next.hash {
            records.removeAll { $0.slot == next.slot }
            records.insert(next, at: 0)
        } else if hashOnDisk != old?.hash {
            throw Failure.damaged
        }
        pending = nil
        try check()
    }
}
