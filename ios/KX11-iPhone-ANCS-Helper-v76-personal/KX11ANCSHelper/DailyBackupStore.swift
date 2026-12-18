// SPDX-License-Identifier: GPL-3.0-or-later
import CryptoKit
import Darwin
import Foundation
import Security
import UIKit

/// The Files extension has neither this code nor access to this Keychain group.
/// A separate credential can only request a copy and return it for local review.
@available(iOS 16.0, *)
actor DailyBackupStore {
    static let shared = DailyBackupStore()
    typealias Grant = DriveClient.BackupGrant
    typealias Record = BackupHistory.Record

    enum Problem: Error { case keychain, notPaired, notConfigured, changed, invalidCopy, unavailable }

    struct State {
        let paired, enabled, keychainAvailable: Bool
        let copies: [Record]
    }

    private struct Config: Codable, Equatable {
        var grant: Grant
        var key: UUID?
    }
    private struct Secret: Codable {
        let certificate, password: String
    }
    private let files = FileManager.default
    private var inFlight = false
    private var privateGroup: String?
    private let service = "ru.natro.kx11ancshelper.backups"

    /// Discover the signed app's private group, never silently accept a
    /// profile that has made the shared Files group the default.
    private func query(_ id: String) throws -> [String: Any] {
        if privateGroup == nil {
            let marker: [String: Any] = [kSecClass as String: kSecClassGenericPassword,
                kSecAttrService as String: service + ".probe", kSecAttrAccount as String: UUID().uuidString]
            var item = marker
            item[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
            item[kSecReturnAttributes as String] = true
            item[kSecValueData as String] = Data([0])
            var result: CFTypeRef?
            guard SecItemAdd(item as CFDictionary, &result) == errSecSuccess else { throw Problem.keychain }
            defer { SecItemDelete(marker as CFDictionary) }
            guard let info = result as? [String: Any], let group = info[kSecAttrAccessGroup as String] as? String,
                  let name = Bundle.main.bundleIdentifier,
                  !group.hasSuffix(".ru.natro.kx11ancshelper.files"),
                  group.hasSuffix("." + name) || group.hasSuffix(".ru.natro.kx11ancshelper") else {
                throw Problem.keychain
            }
            privateGroup = group
        }
        guard let group = privateGroup else { throw Problem.keychain }
        return [kSecClass as String: kSecClassGenericPassword, kSecAttrService as String: service,
                kSecAttrAccessGroup as String: group, kSecAttrAccount as String: id]
    }

    private func load<T: Decodable>(_ id: String, as type: T.Type) throws -> T? {
        var lookup = try query(id)
        lookup[kSecReturnData as String] = true
        lookup[kSecMatchLimit as String] = kSecMatchLimitOne
        var result: CFTypeRef?
        let status = SecItemCopyMatching(lookup as CFDictionary, &result)
        if status == errSecItemNotFound { return nil }
        guard status == errSecSuccess, let data = result as? Data,
              let value = try? JSONDecoder().decode(type, from: data) else { throw Problem.keychain }
        return value
    }

    private func save<T: Encodable>(_ value: T, as id: String) throws {
        var item = try query(id)
        let changes: [String: Any] = [kSecValueData as String: try JSONEncoder().encode(value),
            kSecAttrAccessible as String: kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly]
        let status = SecItemUpdate(item as CFDictionary, changes as CFDictionary)
        guard status != errSecSuccess else { return }
        guard status == errSecItemNotFound else { throw Problem.keychain }
        item.merge(changes) { _, new in new }
        guard SecItemAdd(item as CFDictionary, nil) == errSecSuccess else { throw Problem.keychain }
    }

    private func remove(_ id: String) throws {
        let status = SecItemDelete(try query(id) as CFDictionary)
        guard status == errSecSuccess || status == errSecItemNotFound else { throw Problem.keychain }
    }

    private func config() throws -> Config? { try load("active", as: Config.self) }
    private func secret(_ key: UUID) throws -> Secret {
        guard let secret = try load(key.uuidString, as: Secret.self) else { throw Problem.keychain }
        return secret
    }

    func pair(_ grant: Grant?) throws {
        let old = try config()
        guard let grant = grant else {
            try remove("active")
            try discardIfUnused(old?.key)
            return
        }
        // A different certificate never inherits an old password.
        let keep = old?.grant.certificate == grant.certificate ? old?.key : nil
        try save(Config(grant: grant, key: keep), as: "active")
        try discardIfUnused(old?.key)
    }

    func synchronizeHost() throws {
        guard var saved = try config() else { throw Problem.notPaired }
        let host = try DriveClient.confirmPairing(saved.grant)
        guard saved.grant.host != host else { return }
        saved.grant = Grant(host: host, certificate: saved.grant.certificate,
                            token: saved.grant.token, filesDomain: saved.grant.filesDomain)
        try save(saved, as: "active")
    }

    func configure(password: String?) throws {
        guard var saved = try config() else { throw Problem.notPaired }
        let old = saved.key
        if let password = password {
            guard password.unicodeScalars.count >= 8, password.utf8.count <= 128 else { throw Problem.notConfigured }
            let id = UUID()
            try save(Secret(certificate: saved.grant.certificate, password: password), as: id.uuidString)
            do {
                guard try secret(id).password.utf8.elementsEqual(password.utf8) else { throw Problem.keychain }
                saved.key = id
                try save(saved, as: "active")
            } catch {
                try? remove(id.uuidString)
                throw error
            }
        } else {
            saved.key = nil
            try save(saved, as: "active")
        }
        try discardIfUnused(old)
    }

    private func discardIfUnused(_ key: UUID?) throws {
        guard let key = key, try config()?.key != key else { return }
        let index = try readIndex()
        if index.pending?.key != key && !index.records.contains(where: { $0.key == key }) {
            try remove(key.uuidString)
        }
    }

    private func directory() throws -> URL {
        var url = try files.url(for: .applicationSupportDirectory, in: .userDomainMask,
                                appropriateFor: nil, create: true).appendingPathComponent("DailyBackups", isDirectory: true)
        try files.createDirectory(at: url, withIntermediateDirectories: true,
                                  attributes: [.protectionKey: FileProtectionType.completeUntilFirstUserAuthentication])
        var properties = URLResourceValues()
        properties.isExcludedFromBackup = true
        try url.setResourceValues(properties)
        return url
    }

    private func file(_ copy: Record) throws -> URL {
        try directory().appendingPathComponent("slot-\(copy.slot).natrobackup")
    }

    private func readIndex() throws -> BackupHistory {
        let path = try directory().appendingPathComponent("index.json")
        guard files.fileExists(atPath: path.path) else {
            // A missing index is an empty installation only if no slots exist.
            let names = try files.contentsOfDirectory(atPath: path.deletingLastPathComponent().path)
            guard !names.contains(where: { $0.hasPrefix("slot-") }) else { throw Problem.invalidCopy }
            return BackupHistory()
        }
        let index = try JSONDecoder().decode(BackupHistory.self, from: Data(contentsOf: path))
        try index.check()
        return index
    }

    private func writeIndex(_ index: BackupHistory) throws {
        try index.check()
        try JSONEncoder().encode(index).write(to: directory().appendingPathComponent("index.json"),
            options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
    }

    /// Android has authenticated/decrypted the archive once. Read the actual
    /// closed iPhone file through EOF and compare its digest to the pinned peer.
    private func digest(_ url: URL) throws -> String {
        let input = try FileHandle(forReadingFrom: url)
        defer { try? input.close() }
        let magic = Data("NATROBK1".utf8)
        guard try input.read(upToCount: magic.count) == magic else { throw Problem.invalidCopy }
        var hash = SHA256()
        hash.update(data: magic)
        while let part = try input.read(upToCount: 256 * 1024), !part.isEmpty {
            try Task.checkCancellation()
            hash.update(data: part)
        }
        return hash.finalize().map { String(format: "%02x", $0) }.joined()
    }

    private func recovered(confirming expected: Record? = nil) throws -> BackupHistory {
        var index = try readIndex()
        var committed: Record?
        if let pending = index.pending {
            let path = try file(pending)
            let old = index.records.first { $0.slot == pending.slot }
            let onDisk: String?
            do { onDisk = files.fileExists(atPath: path.path) ? try digest(path) : nil }
            catch Problem.invalidCopy where index.repairing { onDisk = nil }
            if try index.recover(hashOnDisk: onDisk) { committed = pending }
            try writeIndex(index)
            try discardIfUnused(old?.key)
            try discardIfUnused(pending.key)
        }
        if let expected = expected, committed != expected { throw Problem.invalidCopy }
        return index
    }

    func state() throws -> State {
        let copies = try recovered().records
        do {
            let current = try config()
            return State(paired: current != nil, enabled: current?.key != nil, keychainAvailable: true, copies: copies)
        } catch Problem.keychain {
            // The encrypted bytes can still be exported with an independently
            // saved password even when re-signing breaks the private entitlement.
            return State(paired: false, enabled: false, keychainAvailable: false, copies: copies)
        }
    }

    func run() async throws -> String? {
        guard !inFlight, let active = try config(), let key = active.key else { return nil }
        inFlight = true
        defer { inFlight = false }
        // Files uses WhenUnlocked. The separately pinned backup credential remains
        // usable after first unlock, including on a BLE wake with the display locked.
        if await MainActor.run(body: { UIApplication.shared.isProtectedDataAvailable }) {
            guard try DriveClient.confirmPairing(active.grant) == active.grant.host else { throw Problem.changed }
        }
        guard try config() == active else { throw Problem.changed }
        let password = try secret(key)
        guard password.certificate == active.grant.certificate else { throw Problem.changed }
        let day = BackupHistory.day(Date())
        var index = try recovered()
        let incoming = try directory().appendingPathComponent("incoming.part")
        if files.fileExists(atPath: incoming.path) { try files.removeItem(at: incoming) }
        let today = try index.record(day: day, certificate: active.grant.certificate) {
            try secret($0).certificate
        }
        if let today = today {
            let url = try file(today)
            if files.fileExists(atPath: url.path) {
                let present: String?
                do { present = try digest(url) }
                catch Problem.invalidCopy { present = nil }
                if present == today.hash {
                    return day
                }
            }
        }
        try Task.checkCancellation()
        defer { try? files.removeItem(at: incoming) }
        let hash = try await DriveClient.backup(active.grant, day: day, password: password.password, to: incoming)
        try Task.checkCancellation()
        guard try config() == active else { throw Problem.changed }
        try files.setAttributes([.protectionKey: FileProtectionType.completeUntilFirstUserAuthentication],
                                ofItemAtPath: incoming.path)
        do {
            let finished = try FileHandle(forWritingTo: incoming)
            defer { try? finished.close() }
            try finished.synchronize()
        }
        guard try digest(incoming) == hash else { throw Problem.invalidCopy }
        let copy = try index.prepare(day: day, hash: hash, key: key, repair: today != nil) {
            try secret($0).certificate
        }
        let destination = try file(copy)
        try Task.checkCancellation()
        try writeIndex(index)
        guard rename(incoming.path, destination.path) == 0 else {
            index.cancelPending()
            try writeIndex(index)
            throw Problem.unavailable
        }
        _ = try recovered(confirming: copy)
        return day
    }

    /// Return the encrypted bytes only. A separate temporary link ensures
    /// rotation cannot change the file being shared or uploaded.
    func export(_ copy: Record) throws -> URL {
        guard try recovered().records.contains(copy) else { throw Problem.changed }
        let source = try file(copy)
        guard try digest(source) == copy.hash else { throw Problem.invalidCopy }
        let dir = files.temporaryDirectory.appendingPathComponent(UUID().uuidString, isDirectory: true)
        try files.createDirectory(at: dir, withIntermediateDirectories: true)
        let target = dir.appendingPathComponent(copy.fileName)
        try files.linkItem(at: source, to: target)
        return target
    }

    func reviewTarget(_ copy: Record) throws -> Grant {
        guard let current = try config() else { throw Problem.notPaired }
        guard try recovered().records.contains(copy) else { throw Problem.changed }
        guard try DriveClient.confirmPairing(current.grant) == current.grant.host else { throw Problem.changed }
        return current.grant
    }

    func originChanged(_ copy: Record, target: Grant) throws -> Bool {
        try secret(copy.key).certificate != target.certificate
    }

    func returnForReview(_ copy: Record, approved: Grant) async throws {
        guard try reviewTarget(copy) == approved else { throw Problem.changed }
        let value = try secret(copy.key)
        let url = try export(copy)
        defer { try? files.removeItem(at: url.deletingLastPathComponent()) }
        try Task.checkCancellation()
        try await DriveClient.returnForReview(approved, file: url, password: value.password, sha256: copy.hash)
    }
}
