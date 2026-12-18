// SPDX-License-Identifier: GPL-3.0-or-later
import Foundation
import FileProvider
import UniformTypeIdentifiers
import CryptoKit

private typealias ItemID = NSFileProviderItemIdentifier
private typealias Fields = NSFileProviderItemFields

private func fileError(_ code: NSFileProviderError.Code) -> NSError {
    NSError(domain: NSFileProviderError.errorDomain, code: code.rawValue)
}

private func digest(_ text: String) -> Data {
    Data(SHA256.hash(data: Data(text.utf8)))
}

private final class DriveFile: NSObject, NSFileProviderItemProtocol {
    let itemIdentifier: ItemID
    let parentItemIdentifier: ItemID
    let entry: DriveEntry?
    let lastUsedDate: Date?

    init(_ id: ItemID, _ parent: ItemID, _ entry: DriveEntry?, used: Date? = nil) {
        itemIdentifier = id
        parentItemIdentifier = parent
        self.entry = entry
        lastUsedDate = used
        super.init()
    }

    static var root: DriveFile { DriveFile(.rootContainer, .rootContainer, nil) }
    var filename: String { entry?.name ?? "Natro" }
    var contentType: UTType {
        guard let entry = entry, !entry.folder else { return .folder }
        return UTType(filenameExtension: (filename as NSString).pathExtension) ?? .data
    }
    var documentSize: NSNumber? {
        guard let entry = entry, !entry.folder else { return nil }
        return NSNumber(value: entry.size)
    }
    var contentModificationDate: Date? {
        guard let millis = entry?.modified, millis > 0 else { return nil }
        return Date(timeIntervalSince1970: Double(millis) / 1000)
    }
    var capabilities: NSFileProviderItemCapabilities {
        guard let entry = entry else { return [.allowsContentEnumerating] }
        var flags: NSFileProviderItemCapabilities = entry.folder
            ? [.allowsContentEnumerating] : [.allowsReading, .allowsEvicting]
        if entry.writable {
            flags.insert(entry.folder ? .allowsAddingSubItems : .allowsWriting)
            if !entry.volume { flags.formUnion([.allowsRenaming, .allowsReparenting, .allowsDeleting]) }
        }
        return flags
    }
    var itemVersion: NSFileProviderItemVersion {
        let content = digest(entry?.version ?? "root")
        let modified = String(entry?.modified ?? 0)
        let writable = String(entry?.writable ?? false)
        let used = String(lastUsedDate?.timeIntervalSince1970 ?? 0)
        let metadata = [entry?.version ?? "root", filename, parentItemIdentifier.rawValue,
                        modified, writable, used].joined(separator: "\u{0}")
        return NSFileProviderItemVersion(contentVersion: content, metadataVersion: digest(metadata))
    }
}

// Remote IDs are path-based. File Provider IDs must survive app restarts, moves
// and renames, including moves of an ancestor. Only a new pairing gets a new domain.
private final class DriveCatalog {
    private struct Use: Codable { var entry: DriveEntry; let date: Date }
    private struct Record: Codable {
        var paths: [String: String] = [:]
        var recent: [Use] = []
        var volumes: [DriveEntry]?
    }

    let domainID: String
    private let queue = DispatchQueue(label: "ru.natro.fileprovider.index")
    private let url: URL
    private var record: Record
    private var ids: [String: String] = [:]
    private var dirty = false

    init(domain: NSFileProviderDomain) throws {
        domainID = domain.identifier.rawValue
        let fm = FileManager.default
        let base = try fm.url(for: .applicationSupportDirectory, in: .userDomainMask,
                              appropriateFor: nil, create: true)
        var directory = base.appendingPathComponent("NatroFiles", isDirectory: true)
        try fm.createDirectory(at: directory, withIntermediateDirectories: true)
        var flags = URLResourceValues()
        flags.isExcludedFromBackup = true
        try directory.setResourceValues(flags)
        let key = digest(domain.identifier.rawValue).map { String(format: "%02x", $0) }.joined()
        url = directory.appendingPathComponent(key + ".plist")
        if fm.fileExists(atPath: url.path) {
            record = try PropertyListDecoder().decode(Record.self, from: Data(contentsOf: url))
        } else {
            record = Record()
        }
        for (local, remote) in record.paths { ids[remote] = local }
    }

    private func save() throws {
        guard dirty else { return }
        try PropertyListEncoder().encode(record).write(to: url, options: [.atomic, .completeFileProtectionUntilFirstUserAuthentication])
        dirty = false
    }

    private func local(_ remote: String) -> ItemID {
        if remote == "root" { return .rootContainer }
        if let id = ids[remote] { return ItemID(rawValue: id) }
        let id = UUID().uuidString
        ids[remote] = id
        record.paths[id] = remote
        dirty = true
        return ItemID(rawValue: id)
    }

    func remote(_ id: ItemID) throws -> String {
        if id == .rootContainer { return "root" }
        return try queue.sync {
            guard let path = record.paths[id.rawValue] else { throw fileError(.noSuchItem) }
            return path
        }
    }

    private func model(_ entry: DriveEntry) -> DriveFile {
        let used = record.recent.first { $0.entry.id == entry.id }?.date
        return DriveFile(local(entry.id), local(entry.parent), entry, used: used)
    }

    func models(_ entries: [DriveEntry]) throws -> [DriveFile] {
        try queue.sync {
            let result = entries.map { model($0) }
            try save()
            return result
        }
    }

    // A detached volume is temporarily offline. Reporting a subtree deletion
    // to Files could discard a pending edit or a locally downloaded document.
    func volumes(_ attached: [DriveEntry]) throws -> [DriveFile] {
        try queue.sync {
            let live = Set(attached.map { $0.id })
            let missing = (record.volumes ?? []).filter { !live.contains($0.id) }.prefix(8)
            let known = attached + Array(missing)
            if record.volumes?.map({ $0.id }) != known.map({ $0.id }) {
                record.volumes = known
                dirty = true
            }
            var files = attached.map { model($0) }
            for old in missing {
                let offline = DriveEntry(id: old.id, parent: old.parent, name: old.name + " (отключён)",
                                         version: "offline", folder: true, writable: false, volume: true,
                                         size: 0, modified: old.modified)
                files.append(model(offline))
            }
            try save()
            return files
        }
    }

    func recent() -> [DriveEntry] { queue.sync { record.recent.map { $0.entry } } }

    // v1 uses unpadded base64url of volume + "/" + the relative path.
    // Compare byte prefixes, since Android can store canonically equivalent names.
    private func pathBytes(_ remote: String) throws -> Data {
        let raw = remote.replacingOccurrences(of: "-", with: "+").replacingOccurrences(of: "_", with: "/")
        guard let bytes = Data(base64Encoded: raw + String(repeating: "=", count: (4 - raw.count % 4) % 4))
        else { throw fileError(.cannotSynchronize) }
        return bytes
    }

    private func relocate(_ source: String, to entry: DriveEntry) throws {
        let before = try pathBytes(source)
        let after = try pathBytes(entry.id)
        var prefix = before
        prefix.append(47)
        var moving: [String: String] = [:]
        for (remote, local) in ids {
            let bytes = try pathBytes(remote)
            guard bytes == before || (entry.folder && bytes.starts(with: prefix)) else { continue }
            let value = after + bytes.dropFirst(before.count)
            moving[local] = value.base64EncodedString().replacingOccurrences(of: "=", with: "")
                .replacingOccurrences(of: "+", with: "-").replacingOccurrences(of: "/", with: "_")
        }
        let obsolete = Set(moving.keys.compactMap { record.paths[$0] })
        for old in obsolete { ids.removeValue(forKey: old) }
        for (local, new) in moving {
            if let stale = ids[new] { record.paths.removeValue(forKey: stale) }
            ids[new] = local
            record.paths[local] = new
        }
        record.recent.removeAll { obsolete.contains($0.entry.id) }
        dirty = true
    }

    func accept(_ entry: DriveEntry, replacing source: String? = nil, used: Bool = false) throws -> DriveFile {
        try queue.sync {
            if let source = source, source != entry.id { try relocate(source, to: entry) }
            if used {
                record.recent.removeAll { $0.entry.id == entry.id }
                record.recent.insert(Use(entry: entry, date: Date()), at: 0)
                if record.recent.count > 24 { record.recent.removeLast() }
                dirty = true
            } else if let i = record.recent.firstIndex(where: { $0.entry.id == entry.id }),
                      record.recent[i].entry.version != entry.version {
                record.recent[i].entry = entry
                dirty = true
            }
            let file = model(entry)
            try save()
            return file
        }
    }

    func remove(_ remote: String) throws {
        try queue.sync {
            if let id = ids.removeValue(forKey: remote) { record.paths.removeValue(forKey: id) }
            record.recent.removeAll { $0.entry.id == remote }
            dirty = true
            try save()
        }
    }
}

// Cancelling a request also cancels the URLSession task awaited by DriveClient.
// One task owns each completion handler, including the invalidation path.
private final class DriveRequests {
    private let domainID: String
    private let lock = NSLock()
    private var active: [UUID: Task<Void, Never>] = [:]
    private var stopped = false

    init(domain: String) { domainID = domain }

    @discardableResult
    func run(_ operation: @escaping () async throws -> Void,
             fail: @escaping (Error) -> Void) -> Progress {
        let progress = Progress(totalUnitCount: 1)
        let id = UUID()
        lock.lock()
        guard !stopped else {
            lock.unlock()
            fail(CocoaError(.userCancelled))
            return progress
        }
        let task = Task<Void, Never> {
            defer {
                self.finish(id)
                progress.cancellationHandler = nil
            }
            do {
                try Task.checkCancellation()
                // The extension can outlive removal of its own domain. Every
                // credential read inside this task must still match that domain.
                try await DriveClient.$expectedDomain.withValue(self.domainID) {
                    guard try DriveClient.currentHost() != nil else { throw fileError(.notAuthenticated) }
                    try await operation()
                }
                progress.completedUnitCount = 1
            } catch {
                if Task.isCancelled || error is CancellationError { fail(CocoaError(.userCancelled)) }
                else { fail(error) }
            }
        }
        active[id] = task
        progress.cancellationHandler = { task.cancel() }
        lock.unlock()
        return progress
    }

    private func finish(_ id: UUID) {
        lock.lock()
        active.removeValue(forKey: id)
        lock.unlock()
    }

    func invalidate() {
        lock.lock()
        stopped = true
        let tasks = Array(active.values)
        lock.unlock()
        tasks.forEach { $0.cancel() }
    }
}

private final class DriveEnumerator: NSObject, NSFileProviderEnumerator {
    private let container: ItemID
    private let catalog: DriveCatalog
    private let requests: DriveRequests
    private let state = DispatchQueue(label: "ru.natro.fileprovider.snapshot")
    private var snapshot: [ItemID: Data] = [:]
    private var anchor = NSFileProviderSyncAnchor(rawValue: Data(UUID().uuidString.utf8))
    private var complete = false
    private var listingVersion: String?
    private var refresh: DispatchSourceTimer?

    init(container: ItemID, catalog: DriveCatalog, manager: NSFileProviderManager?) {
        requests = DriveRequests(domain: catalog.domainID)
        self.container = container
        self.catalog = catalog
        super.init()
        // No APNs dependency. Only ask Files to refresh an active view.
        if container != .workingSet, let manager = manager {
            let timer = DispatchSource.makeTimerSource(queue: state)
            timer.schedule(deadline: .now() + 30, repeating: 30, leeway: .seconds(3))
            timer.setEventHandler { [weak self] in
                guard let self = self else { return }
                if self.complete { manager.signalEnumerator(for: self.container) { _ in } }
            }
            refresh = timer
            timer.resume()
        }
    }

    func invalidate() {
        refresh?.cancel()
        requests.invalidate()
    }

    private func workingFiles() async throws -> [DriveFile] {
        let saved = catalog.recent()
        var files: [DriveFile] = []
        for old in saved {
            try Task.checkCancellation()
            do {
                let entry = try await DriveClient.item(id: old.id)
                files.append(try catalog.accept(entry))
            } catch let error as NSError where error.domain == NSFileProviderError.errorDomain
                && error.code == NSFileProviderError.Code.noSuchItem.rawValue {
                try catalog.remove(old.id)
            } catch let error as NSError where error.domain == NSFileProviderError.errorDomain
                && error.code == NSFileProviderError.Code.serverUnreachable.rawValue {
                // Losing a Wi-Fi connection or unplugging a USB volume isn't a deletion.
                if error.userInfo["NatroHTTPStatus"] as? Int == 503 {
                    files.append(try catalog.accept(old))
                    continue
                }
                return try catalog.models(catalog.recent())
            }
        }
        return files
    }

    private func page(_ offset: Int) async throws -> ([DriveFile], Int?) {
        if container == .workingSet { return (try await workingFiles(), nil) }
        let path = try catalog.remote(container)
        if offset == 0, container != .rootContainer {
            let entry = try await DriveClient.item(id: path)
            if !entry.folder { return ([try catalog.accept(entry)], nil) }
            state.sync { listingVersion = entry.version }
        }
        let result = try await DriveClient.list(id: path, offset: offset)
        // A change between pages can shift offsets. Restart rather than
        // incorrectly report an item as deleted based on an inconsistent list.
        if offset > 0, result.next == nil, container != .rootContainer {
            let after = try await DriveClient.item(id: path)
            guard state.sync(execute: { listingVersion == after.version }) else {
                throw fileError(.pageExpired)
            }
        }
        guard try catalog.remote(container) == path else { throw fileError(.pageExpired) }
        if container == .rootContainer, offset == 0, result.next == nil {
            return (try catalog.volumes(result.items), nil)
        }
        return (try catalog.models(result.items), result.next)
    }

    func enumerateItems(for observer: NSFileProviderEnumerationObserver,
                        startingAt page: NSFileProviderPage) {
        requests.run({ [self] in
            let offset: Int
            if page.rawValue == NSFileProviderPage.initialPageSortedByName as Data ||
                page.rawValue == NSFileProviderPage.initialPageSortedByDate as Data || page.rawValue.isEmpty {
                offset = 0
            } else if let value = Int(String(decoding: page.rawValue, as: UTF8.self)), value > 0 {
                offset = value
            } else { throw fileError(.pageExpired) }
            let (files, next) = try await self.page(offset)
            try Task.checkCancellation()
            state.sync {
                if offset == 0 { snapshot.removeAll() }
                for file in files { snapshot[file.itemIdentifier] = file.itemVersion.metadataVersion }
                complete = next == nil
            }
            if !files.isEmpty { observer.didEnumerate(files) }
            observer.finishEnumerating(upTo: next.map { NSFileProviderPage(rawValue: Data(String($0).utf8)) })
        }, fail: { observer.finishEnumeratingWithError($0) })
    }

    func currentSyncAnchor(completionHandler: @escaping @Sendable (NSFileProviderSyncAnchor?) -> Void) {
        completionHandler(state.sync { anchor })
    }

    func enumerateChanges(for observer: NSFileProviderChangeObserver,
                          from syncAnchor: NSFileProviderSyncAnchor) {
        requests.run({ [self] in
            let prior = try state.sync { () throws -> [ItemID: Data] in
                // A new process cannot safely infer deletions from a partial prior listing.
                guard anchor.rawValue == syncAnchor.rawValue, complete else { throw fileError(.syncAnchorExpired) }
                return snapshot
            }
            var offset = 0
            var fresh: [ItemID: Data] = [:]
            var updates: [DriveFile] = []
            repeat {
                try Task.checkCancellation()
                let (files, next) = try await page(offset)
                for file in files {
                    let id = file.itemIdentifier
                    guard fresh[id] == nil else { throw fileError(.syncAnchorExpired) }
                    let version = file.itemVersion.metadataVersion
                    fresh[id] = version
                    if prior[id] != version { updates.append(file) }
                }
                guard let next = next else { break }
                offset = next
            } while true
            try Task.checkCancellation()
            let removed = prior.keys.filter { fresh[$0] == nil }
            let newAnchor = try state.sync { () throws -> NSFileProviderSyncAnchor in
                guard anchor.rawValue == syncAnchor.rawValue, snapshot == prior else {
                    throw fileError(.syncAnchorExpired)
                }
                if !updates.isEmpty || !removed.isEmpty {
                    snapshot = fresh
                    anchor = NSFileProviderSyncAnchor(rawValue: Data(UUID().uuidString.utf8))
                }
                return anchor
            }
            if !removed.isEmpty { observer.didDeleteItems(withIdentifiers: removed) }
            if !updates.isEmpty { observer.didUpdate(updates) }
            observer.finishEnumeratingChanges(upTo: newAnchor, moreComing: false)
        }, fail: { observer.finishEnumeratingWithError($0) })
    }
}

final class DriveProvider: NSObject, NSFileProviderReplicatedExtension {
    private let manager: NSFileProviderManager?
    private let catalog: Result<DriveCatalog, Error>
    private let requests: DriveRequests

    init(domain: NSFileProviderDomain) {
        requests = DriveRequests(domain: domain.identifier.rawValue)
        manager = NSFileProviderManager(for: domain)
        catalog = Result { try DriveCatalog(domain: domain) }
        super.init()
    }

    func invalidate() { requests.invalidate() }

    func enumerator(for containerItemIdentifier: NSFileProviderItemIdentifier,
                    request: NSFileProviderRequest) throws -> NSFileProviderEnumerator {
        if containerItemIdentifier == .trashContainer { throw CocoaError(.featureUnsupported) }
        return DriveEnumerator(container: containerItemIdentifier, catalog: try catalog.get(), manager: manager)
    }

    private func signal(_ containers: Set<ItemID>) {
        for container in containers.union([.workingSet]) {
            manager?.signalEnumerator(for: container) { _ in }
        }
    }

    private func lookup(_ id: ItemID, version: NSFileProviderItemVersion? = nil) async throws -> DriveFile {
        if id == .rootContainer { return .root }
        let index = try catalog.get()
        let remote = try index.remote(id)
        let entry = try await DriveClient.item(id: remote)
        guard try index.remote(id) == remote else { throw fileError(.cannotSynchronize) }
        let file = try index.accept(entry)
        if let version = version, file.itemVersion.contentVersion != version.contentVersion {
            signal([file.parentItemIdentifier, id])
            throw fileError(.cannotSynchronize)
        }
        return file
    }

    func item(for identifier: NSFileProviderItemIdentifier, request: NSFileProviderRequest,
              completionHandler: @escaping (NSFileProviderItem?, Error?) -> Void) -> Progress {
        requests.run({ [self] in
            let item = try await lookup(identifier)
            try Task.checkCancellation()
            completionHandler(item, nil)
        }, fail: { completionHandler(nil, $0) })
    }

    func fetchContents(for itemIdentifier: NSFileProviderItemIdentifier,
                       version requestedVersion: NSFileProviderItemVersion?, request: NSFileProviderRequest,
                       completionHandler: @escaping (URL?, NSFileProviderItem?, Error?) -> Void) -> Progress {
        requests.run({ [self] in
            let file = try await lookup(itemIdentifier, version: requestedVersion)
            guard let entry = file.entry, !entry.folder else { throw CocoaError(.featureUnsupported) }
            guard let manager = manager else { throw fileError(.serverUnreachable) }
            let url = try manager.temporaryDirectoryURL().appendingPathComponent(UUID().uuidString)
            do {
                try await DriveClient.read(id: entry.id, version: entry.version, to: url)
                try Task.checkCancellation()
                let size = try url.resourceValues(forKeys: [.fileSizeKey]).fileSize
                guard let size = size, Int64(size) == entry.size else { throw fileError(.cannotSynchronize) }
                let index = try catalog.get()
                guard try index.remote(itemIdentifier) == entry.id else { throw fileError(.cannotSynchronize) }
                let updated = try index.accept(entry, used: true)
                completionHandler(url, updated, nil)
                signal([])
            } catch {
                try? FileManager.default.removeItem(at: url)
                throw error
            }
        }, fail: { completionHandler(nil, nil, $0) })
    }

    private func existing(parent: String, name: String, folder: Bool) async throws -> DriveEntry? {
        var offset = 0
        repeat {
            try Task.checkCancellation()
            let page = try await DriveClient.list(id: parent, offset: offset)
            if let match = page.items.first(where: { $0.name.utf8.elementsEqual(name.utf8) }) {
                guard match.folder == folder else { throw fileError(.filenameCollision) }
                return match
            }
            guard let next = page.next else { return nil }
            offset = next
        } while true
    }

    func createItem(basedOn itemTemplate: NSFileProviderItem, fields: NSFileProviderItemFields,
                    contents url: URL?, options: NSFileProviderCreateItemOptions, request: NSFileProviderRequest,
                    completionHandler: @escaping (NSFileProviderItem?, NSFileProviderItemFields, Bool, Error?) -> Void) -> Progress {
        requests.run({ [self] in
            let index = try catalog.get()
            let parent = try index.remote(itemTemplate.parentItemIdentifier)
            let type = itemTemplate.contentType
            let folder = type?.conforms(to: .directory) == true
            guard parent != "root", type != .symbolicLink, type != .aliasFile else {
                throw CocoaError(.featureUnsupported)
            }
            let name = itemTemplate.filename
            guard type != nil else { throw CocoaError(.featureUnsupported) }
            if options.contains(.mayAlreadyExist), url == nil {
                let existingItem = try await existing(parent: parent, name: name, folder: folder)
                let match = try existingItem.map { try index.accept($0) }
                completionHandler(match, [], false, nil)
                return
            }
            guard folder || !fields.contains(.contents) || url != nil else { throw CocoaError(.fileReadUnknown) }
            let entry = try await DriveClient.create(parent: parent, name: name, folder: folder, contents: url)
            let file = try index.accept(entry, used: true)
            completionHandler(file, [], false, nil)
            signal([file.parentItemIdentifier])
        }, fail: { completionHandler(nil, [], false, $0) })
    }

    func modifyItem(_ item: NSFileProviderItem, baseVersion version: NSFileProviderItemVersion,
                    changedFields: NSFileProviderItemFields, contents newContents: URL?,
                    options: NSFileProviderModifyItemOptions, request: NSFileProviderRequest,
                    completionHandler: @escaping (NSFileProviderItem?, NSFileProviderItemFields, Bool, Error?) -> Void) -> Progress {
        requests.run({ [self] in
            let index = try catalog.get()
            let original = try await lookup(item.itemIdentifier, version: version)
            guard let entry = original.entry else { throw CocoaError(.fileWriteNoPermission) }
            let rename = changedFields.intersection([.filename, .parentItemIdentifier])
            let updated: DriveEntry
            var pending: Fields = []
            if changedFields.contains(.contents) {
                guard let url = newContents, !entry.folder, !entry.volume else { throw CocoaError(.fileReadUnknown) }
                // Two independent HTTP mutations cannot commit atomically. Report
                // the content version first, then let Files resubmit the move.
                updated = try await DriveClient.update(id: entry.id, version: entry.version, contents: url)
                pending = rename
            } else if !rename.isEmpty {
                guard !entry.volume else { throw CocoaError(.fileWriteNoPermission) }
                var parent = entry.parent
                if rename.contains(.parentItemIdentifier) { parent = try index.remote(item.parentItemIdentifier) }
                guard parent != "root" else { throw CocoaError(.fileWriteNoPermission) }
                let name = rename.contains(.filename) ? item.filename : entry.name
                updated = try await DriveClient.move(id: entry.id, version: entry.version,
                                                     parent: parent, name: name)
            } else {
                // Last use belongs to the local working set, not the USB filesystem.
                updated = entry
            }
            let file = try index.accept(updated, replacing: entry.id, used: true)
            completionHandler(file, pending, false, nil)
            signal([original.parentItemIdentifier, file.parentItemIdentifier, file.itemIdentifier])
        }, fail: { completionHandler(nil, [], false, $0) })
    }

    func deleteItem(identifier: NSFileProviderItemIdentifier, baseVersion version: NSFileProviderItemVersion,
                    options: NSFileProviderDeleteItemOptions, request: NSFileProviderRequest,
                    completionHandler: @escaping (Error?) -> Void) -> Progress {
        requests.run({ [self] in
            let original = try await lookup(identifier, version: version)
            guard let entry = original.entry, !entry.volume else { throw CocoaError(.fileWriteNoPermission) }
            try await DriveClient.delete(id: entry.id, version: entry.version)
            try catalog.get().remove(entry.id)
            completionHandler(nil)
            signal([original.parentItemIdentifier])
        }, fail: { completionHandler($0) })
    }
}
