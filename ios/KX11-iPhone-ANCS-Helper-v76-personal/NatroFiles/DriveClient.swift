// SPDX-License-Identifier: GPL-3.0-or-later
import Foundation
import CryptoKit
import Security
import FileProvider

struct DriveEntry: Codable {
    let id, parent, name, version: String
    let folder, writable, volume: Bool
    let size, modified: Int64
}

struct DrivePage: Codable {
    let items: [DriveEntry]
    let next: Int?
}

/// Shared by the foreground pairing UI and the independent File Provider process.
/// Nothing in this protocol grants access to the LAN console or Bluetooth session.
@available(iOS 16.0, *)
enum DriveClient {
    private struct Grant: Codable, Equatable {
        let host, certificate, token: String

        // The token rotates on every pairing, but not on a Wi-Fi address change.
        // A previous Files domain must never write to a newly paired volume.
        var domain: String {
            "natro-" + SHA256.hash(data: Data(token.utf8)).map { String(format: "%02x", $0) }.joined()
        }
    }
    struct BackupGrant: Codable, Equatable {
        let host, certificate, token, filesDomain: String
    }
    private struct PairResult: Decodable {
        let token: String
        let backupToken: String?
    }
    private struct Empty: Decodable {}
    private static let maxBytes: Int64 = 4_294_967_296
    private static let port = 8766

    @TaskLocal static var expectedDomain: String? = nil
    private static let isExtension = Bundle.main.bundleURL.pathExtension == "appex"

    static func domainID() throws -> String { try requiredGrant().domain }

    static func currentHost() throws -> String? {
        if isExtension || expectedDomain != nil { return try requiredGrant().host }
        return try Vault.load()?.host
    }

    /// Discover the public fingerprint without accepting the TLS challenge. No
    /// HTTP body or authorization is sent. The user compares it on both screens.
    static func fingerprint(host: String) async throws -> String {
        guard !isExtension else { throw failure(403, "hello") }
        let address = try localIP(host)
        do {
            return try await DriveReadRecovery.run(.probe) { try await probe(address) }
        } catch let problem as URLError {
            throw transport(problem, operation: "hello")
        }
    }

    private static func probe(_ address: String) async throws -> String {
        try Task.checkCancellation()
        let verifier = Verifier(host: address, expected: nil)
        let session = makeSession(verifier, operation: "hello")
        defer { session.invalidateAndCancel() }
        var request = URLRequest(url: try endpoint(address, "hello"))
        request.timeoutInterval = 10
        request.setValue("1", forHTTPHeaderField: "X-Natro-Drive")
        do {
            _ = try await session.data(for: request)
        } catch {
            try Task.checkCancellation()
            if verifier.mismatch { throw wrongCertificate }
            if verifier.invalidChallenge { throw challengeFailed("hello") }
            if let digest = verifier.observed { return digest }
            if let problem = error as? URLError { throw problem }
            throw challengeFailed("hello")
        }
        throw invalidResponse
    }

    static func pair(host: String, fingerprint: String, pin: String) async throws -> BackupGrant? {
        guard !isExtension else { throw failure(403, "pair") }
        let address = try localIP(host)
        // The UI shows the first 16 hex digits. Bind the POST to all 64
        // digits observed before the user approved the comparison.
        guard hex(fingerprint, 64), pin.utf8.count == 8, pin.utf8.allSatisfy({ (48...57).contains($0) }) else {
            throw error(.notAuthenticated, "Проверьте код сертификата и восемь цифр PIN.")
        }
        let previous = try Vault.load()
        if let saved = previous, saved.certificate != fingerprint {
            throw error(.notAuthenticated, "Сначала отключите прежнюю магнитолу.")
        }
        let verifier = Verifier(host: address, expected: fingerprint)
        let body = try JSONEncoder().encode(["pin": pin])
        let response = try await perform("pair", verifier: verifier, token: nil, body: body)
        let result: PairResult = try decode(response)
        guard let digest = verifier.observed, digest == fingerprint, hex(result.token, 64) else {
            throw invalidResponse
        }
        let grant = Grant(host: address, certificate: digest, token: result.token)
        do {
            try Task.checkCancellation()
            try Vault.save(grant, replacing: previous)
        } catch {
            // If signing prevents Keychain sharing, revoke the unused remote grant.
            if previous?.token != grant.token {
                // A cancelled pairing task cannot make a cleanup request itself.
                // The captured credential can revoke only that one grant.
                await Task {
                    _ = try? await request("unpair", grant: grant)
                }.value
            }
            throw error
        }
        // An older head unit can still serve Files. Never reuse its file grant for backups.
        guard let token = result.backupToken, hex(token, 64), token != grant.token else { return nil }
        return BackupGrant(host: address, certificate: digest, token: token, filesDomain: grant.domain)
    }

    // Detect an older Helper having replaced or removed the Files pairing.
    // Never expose the shared bearer to the private history or change its protection class.
    static func confirmPairing(_ grant: BackupGrant) throws -> String {
        let saved = try requiredGrant()
        guard !isExtension, expectedDomain == nil,
              saved.domain == grant.filesDomain, saved.certificate == grant.certificate else {
            throw failure(401, "backup")
        }
        return saved.host
    }

    static func changeHost(_ host: String) async throws -> String {
        guard !isExtension else { throw failure(403, "list") }
        let old = try requiredGrant()
        let new = Grant(host: try localIP(host), certificate: old.certificate, token: old.token)
        _ = try await rootPage(using: new, saved: old)
        try Task.checkCancellation()
        try Vault.save(new, replacing: old)
        return new.certificate
    }

    static func unpair() async throws {
        guard !isExtension else { throw failure(403, "unpair") }
        guard let saved = try Vault.load() else { return }
        // Invalidate access from Files immediately, including when the car is offline.
        try Vault.remove(saved)
        let _: Empty = try decode(await request("unpair", grant: saved))
    }

    // The main app supplies its own private, backup-only credential. Neither
    // these requests nor their credentials are available to the Files extension.
    private static func backupVerifier(_ grant: BackupGrant, password: String) throws -> Verifier {
        guard !isExtension, expectedDomain == nil, hex(grant.token, 64),
              hex(grant.certificate, 64), password.unicodeScalars.count >= 8,
              password.utf8.count <= 128 else { throw invalidResponse }
        return Verifier(host: try localIP(grant.host), expected: grant.certificate)
    }

    static func backup(_ grant: BackupGrant, day: String, password: String, to target: URL) async throws -> String {
        let verifier = try backupVerifier(grant, password: password)
        let body = try JSONEncoder().encode(["day": day, "password": Data(password.utf8).base64EncodedString()])
        let hash = try await perform("backup", verifier: verifier, token: grant.token,
                                     body: body, destination: target)
        return String(decoding: hash, as: UTF8.self)
    }

    static func returnForReview(_ grant: BackupGrant, file: URL, password: String, sha256: String) async throws {
        let verifier = try backupVerifier(grant, password: password)
        guard hex(sha256, 64) else { throw invalidResponse }
        let response = try await perform("backup-return", verifier: verifier, token: grant.token,
                                         headers: ["Password": Data(password.utf8).base64EncodedString(), "SHA256": sha256], file: file)
        let _: Empty = try decode(response)
    }

    static func list(id: String, offset: Int) async throws -> DrivePage {
        guard offset >= 0 else { throw invalidResponse }
        let grant = try requiredGrant()
        if id == "root" && offset == 0 { return try await rootPage(using: grant, saved: grant) }
        return try await page(id: id, offset: offset, grant: grant)
    }

    private static func rootPage(using grant: Grant, saved: Grant) async throws -> DrivePage {
        try await DriveReadRecovery.run(.root) {
            // A different domain or a revoked/replaced grant cancels even a pending retry.
            guard try requiredGrant() == saved else { throw failure(401, "list") }
            return try await page(id: "root", offset: 0, grant: grant)
        }
    }

    private static func page(id: String, offset: Int, grant: Grant) async throws -> DrivePage {
        let page: DrivePage = try decode(await request("list", grant: grant, headers: ["Id": id, "Offset": String(offset)]))
        guard page.items.count <= 100, page.items.allSatisfy({ valid($0) && $0.parent == id }),
              Set(page.items.map { $0.id }).count == page.items.count else { throw invalidResponse }
        if let next = page.next, next <= offset || next - offset != page.items.count { throw invalidResponse }
        return page
    }

    static func item(id: String) async throws -> DriveEntry {
        if id == "root" {
            _ = try requiredGrant()
            return DriveEntry(id: id, parent: id, name: "Natro", version: "1",
                              folder: true, writable: false, volume: false, size: 0, modified: 0)
        }
        let entry = try checked(await request("item", headers: ["Id": id]))
        guard entry.id == id else { throw invalidResponse }
        return entry
    }

    static func read(id: String, version: String, to url: URL) async throws {
        guard url.isFileURL else { throw invalidResponse }
        _ = try await request("read", headers: ["Id": id, "Version": version], destination: url)
    }

    static func create(parent: String, name: String, folder: Bool, contents: URL?) async throws -> DriveEntry {
        guard !folder || contents == nil else { throw invalidResponse }
        let fields = ["Parent": parent, "Name": try encodedName(name), "Folder": folder ? "1" : "0"]
        return try checked(await request("create", headers: fields, file: contents))
    }

    static func update(id: String, version: String, contents: URL) async throws -> DriveEntry {
        try checked(await request("update", headers: ["Id": id, "Version": version], file: contents))
    }

    static func move(id: String, version: String, parent: String, name: String) async throws -> DriveEntry {
        let fields = ["Id": id, "Version": version, "Parent": parent, "Name": try encodedName(name)]
        return try checked(await request("move", headers: fields))
    }

    static func delete(id: String, version: String) async throws {
        let _: Empty = try decode(await request("delete", headers: ["Id": id, "Version": version]))
    }

    private static func request(_ operation: String, grant: Grant? = nil, headers: [String: String] = [:],
                                file: URL? = nil, destination: URL? = nil) async throws -> Data {
        let saved = try grant ?? requiredGrant()
        return try await perform(operation, verifier: Verifier(host: saved.host, expected: saved.certificate),
                                 token: saved.token, headers: headers, file: file, destination: destination)
    }

    private static func perform(_ operation: String, verifier: Verifier, token: String?,
                                headers: [String: String] = [:], body: Data? = nil,
                                file: URL? = nil, destination: URL? = nil) async throws -> Data {
        try Task.checkCancellation()
        let url = try endpoint(verifier.host, operation)
        var request = URLRequest(url: url)
        request.httpMethod = ["list", "item", "read"].contains(operation) ? "GET" : "POST"
        request.setValue("1", forHTTPHeaderField: "X-Natro-Drive")
        request.setValue("identity", forHTTPHeaderField: "Accept-Encoding")
        if let token = token { request.setValue("Bearer " + token, forHTTPHeaderField: "Authorization") }
        for (key, value) in headers {
            if key == "Password" {
                guard operation == "backup-return", let decoded = Data(base64Encoded: value),
                      value == decoded.base64EncodedString(), decoded.count <= 128 else { throw invalidResponse }
            } else {
                guard header(value, version: key == "Version") else { throw invalidResponse }
            }
            request.setValue(value, forHTTPHeaderField: "X-Natro-" + key)
        }
        if request.httpMethod == "POST" {
            let length = try file.map { try fileSize($0) } ?? Int64(body?.count ?? 0)
            guard length <= maxBytes else { throw failure(413, operation) }
            request.setValue(String(length), forHTTPHeaderField: "Content-Length")
            request.setValue(body == nil ? "application/octet-stream" : "application/json", forHTTPHeaderField: "Content-Type")
            if file == nil { request.httpBody = body ?? Data() }
        }
        // A fresh, non-persistent session binds one TLS challenge to one operation.
        let backup = operation == "backup" || operation == "backup-return"
        if backup { request.timeoutInterval = 180 }
        let session = makeSession(verifier, operation: operation)
        defer { session.invalidateAndCancel() }
        do {
            if let destination = destination {
                let (temporary, response) = try await session.download(for: request)
                defer { try? FileManager.default.removeItem(at: temporary) }
                try validate(response, verifier: verifier, url: url, operation: operation)
                let size = try fileSize(temporary)
                guard size <= maxBytes, size == response.expectedContentLength else { throw invalidResponse }
                var digest = Data()
                if operation == "backup" {
                    guard let http = response as? HTTPURLResponse, size > 56,
                          let hash = http.value(forHTTPHeaderField: "X-Natro-SHA256"),
                          hex(hash, 64) else { throw invalidResponse }
                    digest = Data(hash.utf8)
                }
                try Task.checkCancellation()
                // Foundation's move fails on a collision. Never replace a previous download.
                try FileManager.default.moveItem(at: temporary, to: destination)
                return digest
            }
            let data: Data
            let response: URLResponse
            if let file = file {
                (data, response) = try await session.upload(for: request, fromFile: file)
            } else {
                (data, response) = try await session.data(for: request)
            }
            try validate(response, verifier: verifier, url: url, operation: operation)
            guard data.count <= 2 * 1024 * 1024, Int64(data.count) == response.expectedContentLength else {
                throw invalidResponse
            }
            return data
        } catch let problem as URLError {
            try Task.checkCancellation()
            if verifier.mismatch { throw wrongCertificate }
            if verifier.invalidChallenge { throw challengeFailed(operation) }
            throw transport(problem, operation: operation)
        }
    }

    private static func makeSession(_ verifier: Verifier, operation: String) -> URLSession {
        let backup = operation == "backup" || operation == "backup-return"
        let config = URLSessionConfiguration.ephemeral
        config.urlCache = nil
        config.urlCredentialStorage = nil
        config.httpCookieStorage = nil
        config.httpShouldSetCookies = false
        config.connectionProxyDictionary = [:]
        // A Wi-Fi route may arrive after the local-network prompt. Bound this wait
        // independently of large file transfers. Never queue a PIN or mutation.
        let wait = DriveReadRecovery.connectionWait(operation)
        config.waitsForConnectivity = wait != nil
        config.timeoutIntervalForRequest = backup ? 180 : 30
        config.timeoutIntervalForResource = wait ?? (backup ? 180 : (operation == "pair" ? 30 : 7200))
        config.tlsMinimumSupportedProtocolVersion = .TLSv12
        return URLSession(configuration: config, delegate: verifier, delegateQueue: nil)
    }

    /// The head unit has a device-local self-signed certificate. Pin the exact
    /// leaf before .useCredential. Reject all non-TLS challenges and redirects.
    private final class Verifier: NSObject, URLSessionTaskDelegate, @unchecked Sendable {
        let host: String
        private let expected: String?
        private let lock = NSLock()
        private var digest: String?
        private var rejected = false
        private var invalid = false
        var invalidChallenge: Bool { lock.lock(); defer { lock.unlock() }; return invalid }
        var observed: String? { lock.lock(); defer { lock.unlock() }; return digest }
        var mismatch: Bool { lock.lock(); defer { lock.unlock() }; return rejected }

        init(host: String, expected: String?) {
            self.host = host
            self.expected = expected
            super.init()
        }

        func urlSession(_ session: URLSession, didReceive challenge: URLAuthenticationChallenge,
                        completionHandler: @escaping (URLSession.AuthChallengeDisposition, URLCredential?) -> Void) {
            let site = challenge.protectionSpace
            guard site.authenticationMethod == NSURLAuthenticationMethodServerTrust,
                  site.host == host, site.port == DriveClient.port, site.protocol == "https",
                  let trust = site.serverTrust, let chain = SecTrustCopyCertificateChain(trust) as? [SecCertificate],
                  let leaf = chain.first else {
                lock.lock()
                invalid = true
                lock.unlock()
                completionHandler(.cancelAuthenticationChallenge, nil)
                return
            }
            let bytes = SecCertificateCopyData(leaf) as Data
            let full = SHA256.hash(data: bytes).map { String(format: "%02x", $0) }.joined()
            lock.lock()
            // Discovery records the leaf and deliberately refuses the challenge.
            // Only an identical, previously observed full leaf digest can send data.
            if let previous = digest, previous != full { rejected = true }
            if let expected = expected, expected != full { rejected = true }
            digest = full
            let accept = expected == full && !rejected && !invalid
            lock.unlock()
            if accept { completionHandler(.useCredential, URLCredential(trust: trust)) }
            else { completionHandler(.cancelAuthenticationChallenge, nil) }
        }

        func urlSession(_ session: URLSession, task: URLSessionTask, willPerformHTTPRedirection response: HTTPURLResponse,
                        newRequest request: URLRequest, completionHandler: @escaping (URLRequest?) -> Void) {
            completionHandler(nil)
        }

        func urlSession(_ session: URLSession, task: URLSessionTask, didReceive challenge: URLAuthenticationChallenge,
                        completionHandler: @escaping (URLSession.AuthChallengeDisposition, URLCredential?) -> Void) {
            urlSession(session, didReceive: challenge, completionHandler: completionHandler)
        }
    }

    private static func validate(_ response: URLResponse, verifier: Verifier, url: URL, operation: String) throws {
        guard !verifier.mismatch, !verifier.invalidChallenge, verifier.observed != nil else { throw wrongCertificate }
        guard let http = response as? HTTPURLResponse, response.url == url else { throw invalidResponse }
        guard http.statusCode == 200 else { throw failure(http.statusCode, operation) }
    }

    private static func localIP(_ input: String) throws -> String {
        let address = input.trimmingCharacters(in: .whitespacesAndNewlines)
        let parts = address.split(separator: ".", omittingEmptySubsequences: false).compactMap { UInt8(String($0)) }
        guard parts.count == 4, parts.map({ String($0) }).joined(separator: ".") == address,
              parts[0] == 10 || (parts[0] == 172 && (16...31).contains(parts[1])) ||
              (parts[0] == 192 && parts[1] == 168) || (parts[0] == 169 && parts[1] == 254) else {
            throw error(.serverUnreachable, "Введите локальный IPv4-адрес магнитолы без порта и ссылки.")
        }
        return address
    }

    private static func endpoint(_ host: String, _ operation: String) throws -> URL {
        guard let url = URL(string: "https://\(try localIP(host)):\(port)/v1/\(operation)") else { throw invalidResponse }
        return url
    }

    private static func hex(_ string: String, _ count: Int) -> Bool {
        string.utf8.count == count && string.utf8.allSatisfy { (48...57).contains($0) || (97...102).contains($0) }
    }

    private static func header(_ value: String, version: Bool = false) -> Bool {
        guard !value.isEmpty, value.utf8.count <= 7_500 else { return false }
        return value.utf8.allSatisfy { byte in
            if version { return (33...126).contains(byte) }
            return (48...57).contains(byte) || (65...90).contains(byte) || (97...122).contains(byte) || byte == 45 || byte == 95
        }
    }

    private static func safeName(_ name: String) -> Bool {
        !name.isEmpty && name != "." && name != ".." && !name.contains("/") && !name.contains("\0")
    }

    private static func encodedName(_ name: String) throws -> String {
        guard safeName(name) else { throw error(.cannotSynchronize, "Недопустимое имя файла или папки.") }
        return Data(name.utf8).base64EncodedString().replacingOccurrences(of: "+", with: "-")
            .replacingOccurrences(of: "/", with: "_").replacingOccurrences(of: "=", with: "")
    }

    private static func fileSize(_ url: URL) throws -> Int64 {
        guard url.isFileURL else { throw invalidResponse }
        let attributes = try FileManager.default.attributesOfItem(atPath: url.path)
        guard attributes[.type] as? FileAttributeType == .typeRegular,
              let size = attributes[.size] as? NSNumber else { throw invalidResponse }
        return size.int64Value
    }

    private static func valid(_ entry: DriveEntry) -> Bool {
        entry.id != "root" && entry.id != entry.parent && header(entry.id) && header(entry.parent) &&
        header(entry.version, version: true) && safeName(entry.name) && entry.size >= 0
    }

    private static func decode<T: Decodable>(_ data: Data) throws -> T {
        guard let value = try? JSONDecoder().decode(T.self, from: data) else { throw invalidResponse }
        return value
    }

    private static func checked(_ data: Data) throws -> DriveEntry {
        let entry: DriveEntry = try decode(data)
        guard valid(entry) else { throw invalidResponse }
        return entry
    }

    private static func requiredGrant() throws -> Grant {
        guard let value = try Vault.load() else { throw failure(401, "files") }
        if (isExtension || expectedDomain != nil) && expectedDomain != value.domain {
            throw error(.notAuthenticated, "Эта привязка устарела. Откройте текущее место Natro в «Файлах».")
        }
        return value
    }

    // BEGIN drive read recovery
    enum Failure: String {
        case unavailable, timeout, network, disconnected, tls, certificate, rejected, storage, protocolError
    }

    enum DriveReadRecovery {
        enum Step { case probe, root }

        static func connectionWait(_ operation: String) -> TimeInterval? {
            switch operation {
            case "hello": return 12
            case "list": return 30
            default: return nil
            }
        }

        static func run<T>(_ step: Step, _ read: () async throws -> T) async throws -> T {
            try Task.checkCancellation()
            do { return try await read() }
            catch {
                try Task.checkCancellation()
                switch step {
                case .probe:
                    let transient: [URLError.Code] = [.networkConnectionLost, .notConnectedToInternet, .cannotConnectToHost]
                    guard let problem = error as? URLError, transient.contains(problem.code) else { throw error }
                case .root:
                    let issue = error as NSError
                    let transient: [Failure] = [.unavailable, .network, .disconnected]
                    guard issue.userInfo["NatroDriveMessage"] as? Bool == true,
                          let category = issue.userInfo["NatroDriveFailure"] as? String,
                          let failure = Failure(rawValue: category),
                          transient.contains(failure) else { throw error }
                }
            }
            // A fresh verifier and a new TLS connection. Never loop on a second error.
            try await Task.sleep(nanoseconds: 800_000_000)
            try Task.checkCancellation()
            return try await read()
        }
    }
    // END drive read recovery

    private static func error(_ code: NSFileProviderError.Code, _ text: String, _ status: Int? = nil,
                              reason: Failure = .protocolError) -> NSError {
        var info: [String: Any] = [NSLocalizedDescriptionKey: text, "NatroDriveMessage": true,
                                   "NatroDriveFailure": reason.rawValue]
        if let status = status { info["NatroHTTPStatus"] = status }
        return NSError(domain: NSFileProviderError.errorDomain, code: code.rawValue, userInfo: info)
    }
    private static var invalidResponse: NSError { error(.cannotSynchronize, "Некорректный ответ магнитолы.") }
    private static var wrongCertificate: NSError { error(.notAuthenticated, "Код сертификата магнитолы не совпал. Проверьте адрес и код.", reason: .certificate) }
    private static func step(_ operation: String) -> String {
        switch operation {
        case "hello": return "Сверка кода до ввода PIN"
        case "pair": return "Привязка после ввода PIN"
        case "list": return "Получение списка папок"
        case "backup", "backup-return": return "Передача резервной копии"
        default: return "Обмен с «Файлами»"
        }
    }

    private static func challengeFailed(_ operation: String) -> NSError {
        error(.notAuthenticated, step(operation) + ". Не удалось проверить сертификат TLS службы «Файлы».", reason: .tls)
    }

    // Keep URLs, address, request body and underlying OS diagnostics out of UI and logs.
    private static func transport(_ issue: URLError, operation: String) -> NSError {
        let detail: String
        let reason: Failure
        switch issue.code {
        case .cannotConnectToHost:
            reason = .unavailable
            detail = "Порт 8766 недоступен. Проверьте службу «Файлы» на магнитоле. Для Safari используется другой порт."
        case .timedOut:
            reason = .timeout
            detail = "Служба «Файлы» не ответила вовремя. Проверьте адрес и состояние службы на магнитоле."
        case .networkConnectionLost:
            reason = .disconnected
            detail = "Соединение прервалось. Проверьте, что магнитола осталась в той же сети."
        case .notConnectedToInternet, .dataNotAllowed, .cannotFindHost:
            reason = .network
            detail = "Нет пути к магнитоле. Проверьте сеть, адрес и разрешение «Локальная сеть» для Natro."
        case .secureConnectionFailed, .serverCertificateHasBadDate, .serverCertificateUntrusted,
             .serverCertificateHasUnknownRoot, .serverCertificateNotYetValid, .clientCertificateRejected,
             .clientCertificateRequired, .appTransportSecurityRequiresSecureConnection,
             .userCancelledAuthentication, .userAuthenticationRequired:
            return challengeFailed(operation)
        default:
            reason = .protocolError
            detail = "Обмен с защищённой службой прерван. Проверьте состояние «Файлов» на магнитоле."
        }
        let recovery: String
        switch operation {
        case "pair": recovery = " Результат неизвестен. Откройте новый PIN и повторите сверку."
        case "list": recovery = " Привязка сохранена. Проверьте адрес и повторите обновление без нового PIN."
        default: recovery = ""
        }
        return error(.serverUnreachable, step(operation) + ". " + detail + recovery, reason: reason)
    }

    private static func failure(_ status: Int, _ operation: String) -> NSError {
        switch status {
        case 503 where operation == "pair":
            return error(.cannotSynchronize, "Магнитола не смогла сохранить привязку. Проверьте память магнитолы и откройте новый PIN.", status, reason: .storage)
        case 400 where operation == "pair", 403 where operation == "pair":
            return error(.cannotSynchronize, "Служба «Файлы» отклонила запрос привязки. Проверьте версии Natro и Helper.", status)
        case 424 where operation == "backup":
            return error(.serverUnreachable, "Нет ответа модуля Навигатора. Копия не создана. Откройте Навигатор на магнитоле и повторите проверку.", status)
        case 422 where operation == "backup":
            return error(.cannotSynchronize, "Natro не смог прочитать файл настроек или связанный ресурс. Проверьте доступ к файлам на магнитоле.", status)
        case 503 where operation == "backup":
            return error(.serverUnreachable, "Natro не завершил проверку копии. Прежние архивы сохранены. Повторю при следующем подключении.", status)
        case 404 where operation.hasPrefix("backup"):
            return error(.cannotSynchronize, "Обновите Natro на магнитоле и подключите «Файлы» заново.", status)
        case 409 where operation.hasPrefix("backup"):
            return error(.cannotSynchronize, "Магнитола занята проверкой или копированием. Повторите позже.", status)
        case 401: return error(.notAuthenticated, operation == "pair" ? "PIN неверен или устарел." : "Подключите магнитолу в Natro заново.", status, reason: .rejected)
        case 403: return error(.cannotSynchronize, "Нет прав на это действие.", status)
        case 404: return error(.noSuchItem, "Файл или папка не найдены.", status)
        case 409 where operation == "delete": return error(.directoryNotEmpty, "Папка не пуста.", status)
        case 409: return error(.filenameCollision, "Такое имя уже занято.", status)
        case 412: return error(.cannotSynchronize, "Файл изменился на магнитоле. Обновите список.", status)
        case 413: return error(.cannotSynchronize, "Максимальный размер файла — 4 ГиБ.", status)
        case 429: return error(.serverUnreachable, "Слишком много запросов. Повторите позже.", status)
        case 503: return error(.serverUnreachable, "Магнитола или накопитель недоступны.", status)
        case 507: return error(.insufficientQuota, "На накопителе недостаточно места.", status)
        default: return error(.cannotSynchronize, "Магнитола отклонила запрос.", status)
        }
    }

    /// Only this record is shared. The live activity and BLE keys stay in their
    /// existing private groups. Never fall back to a private or plaintext token.
    private enum Vault {
        private static let service = "ru.natro.kx11ancshelper.files"
        private static let lock = NSLock()
        private static var accessGroup: String?
        private static var denied: NSError {
            error(.notAuthenticated, "Нет доступа к общей связке ключей. Проверьте подпись Natro и расширения «Файлы».", reason: .storage)
        }

        private static func query() throws -> [String: Any] {
            // The signing prefix can change when a personal IPA is re-signed.
            // Discover it from an item in the target's own default access group.
            if accessGroup == nil {
                let marker: [String: Any] = [
                    kSecClass as String: kSecClassGenericPassword, kSecAttrService as String: service + ".prefix",
                    kSecAttrAccount as String: UUID().uuidString
                ]
                var add = marker
                add[kSecAttrAccessible as String] = kSecAttrAccessibleWhenUnlockedThisDeviceOnly
                add[kSecValueData as String] = Data([0])
                add[kSecReturnAttributes as String] = true
                var result: CFTypeRef?
                guard SecItemAdd(add as CFDictionary, &result) == errSecSuccess else { throw denied }
                defer { SecItemDelete(marker as CFDictionary) }
                guard let info = result as? [String: Any], let own = info[kSecAttrAccessGroup as String] as? String,
                      let dot = own.firstIndex(of: "."), dot != own.startIndex else { throw denied }
                accessGroup = String(own[...dot]) + service
            }
            guard let group = accessGroup else { throw denied }
            return [kSecClass as String: kSecClassGenericPassword, kSecAttrService as String: service,
                    kSecAttrAccount as String: "drive-v1", kSecAttrAccessGroup as String: group]
        }

        private static func read() throws -> Grant? {
            var lookup = try query()
            lookup[kSecReturnData as String] = true
            lookup[kSecMatchLimit as String] = kSecMatchLimitOne
            var result: CFTypeRef?
            let status = SecItemCopyMatching(lookup as CFDictionary, &result)
            if status == errSecItemNotFound { return nil }
            guard status == errSecSuccess, let bytes = result as? Data,
                  let value = try? JSONDecoder().decode(Grant.self, from: bytes),
                  hex(value.token, 64), hex(value.certificate, 64), (try? localIP(value.host)) == value.host else { throw denied }
            return value
        }

        static func load() throws -> Grant? {
            lock.lock(); defer { lock.unlock() }
            return try read()
        }

        static func save(_ value: Grant, replacing old: Grant?) throws {
            lock.lock(); defer { lock.unlock() }
            guard try read() == old else { throw denied }
            var item = try query()
            let changes: [String: Any] = [kSecValueData as String: try JSONEncoder().encode(value),
                                          kSecAttrAccessible as String: kSecAttrAccessibleWhenUnlockedThisDeviceOnly]
            if old != nil {
                guard SecItemUpdate(item as CFDictionary, changes as CFDictionary) == errSecSuccess else { throw denied }
            } else {
                item.merge(changes) { _, new in new }
                guard SecItemAdd(item as CFDictionary, nil) == errSecSuccess else { throw denied }
            }
        }

        static func remove(_ old: Grant) throws {
            lock.lock(); defer { lock.unlock() }
            guard try read() == old else { throw denied }
            let status = SecItemDelete(try query() as CFDictionary)
            guard status == errSecSuccess || status == errSecItemNotFound else { throw denied }
        }
    }
}
