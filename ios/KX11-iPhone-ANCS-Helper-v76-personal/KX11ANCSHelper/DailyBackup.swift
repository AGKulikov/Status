// SPDX-License-Identifier: GPL-3.0-or-later
import BackgroundTasks
import FileProvider
import Foundation
import Network
import UIKit

// BEGIN backup scheduling policy
private enum BackupSchedule {
    // SideStore can change both the bundle ID and this array. The installed
    // Info.plist, not the identifier at build time, is authoritative.
    static func identifier(_ value: Any?) -> String? {
        guard let names = value as? [String] else { return nil }
        let matches = names.filter { $0.hasSuffix(".backup") }
        guard matches.count == 1, let name = matches.first,
              name.count > ".backup".count,
              name.rangeOfCharacter(from: .whitespacesAndNewlines) == nil else { return nil }
        return name
    }

    static func earliest(complete: Bool, now: Date, zone: TimeZone = .current) -> Date {
        guard complete else { return now.addingTimeInterval(3600) }
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = zone
        return calendar.date(byAdding: .day, value: 1, to: calendar.startOfDay(for: now))
            ?? now.addingTimeInterval(3600)
    }

    static func shouldCheck(force: Bool, verified: Bool, attempted: Bool, withinCooldown: Bool,
                            networkRecovered: Bool) -> Bool {
        force || (!verified && (!attempted || !withinCooldown || networkRecovered))
    }
}
// END backup scheduling policy

/// Bluetooth, local-network and foreground events provide opportunities,
/// never a guarantee that iOS will wake the process at a particular time.
@available(iOS 16.0, *)
@MainActor
final class DailyBackup: NSObject {
    static let shared = DailyBackup()
    static let changed = Notification.Name("NatroBackupChanged")
    private var refreshIdentifier: String?
    private var started = false
    private var retryOnNetwork = false
    private let network = NWPathMonitor()
    private var operation: Task<Bool, Never>?
    private var peerReady = false
    private var nextTry: Date = .distantPast
    private var lastAttemptDay: String?
    private var verifiedDay: String?
    private var refreshWarning = ""
    private var transferStatus = ""
    var status: String {
        guard !transferStatus.isEmpty, !refreshWarning.isEmpty else { return transferStatus }
        return transferStatus + "\n\n" + refreshWarning
    }

    func start() {
        guard !started else { return }
        started = true
        let center = NotificationCenter.default
        for name in [UIApplication.didBecomeActiveNotification, UIApplication.protectedDataDidBecomeAvailableNotification,
                     UIApplication.significantTimeChangeNotification, NSNotification.Name.NSCalendarDayChanged] {
            center.addObserver(self, selector: #selector(opportunity), name: name, object: nil)
        }
        network.pathUpdateHandler = { path in
            if path.status == .satisfied {
                Task { @MainActor in DailyBackup.shared.check(networkAvailable: true) }
            }
        }
        network.start(queue: DispatchQueue(label: "ru.natro.kx11ancshelper.backup.path"))
        registerRefresh()
        check()
    }

    private func registerRefresh() {
        let permitted = Bundle.main.object(forInfoDictionaryKey: "BGTaskSchedulerPermittedIdentifiers")
        guard let identifier = BackupSchedule.identifier(permitted) else {
            warn("refresh_identifier_missing", "В установленном Helper нет идентификатора фоновой проверки.")
            return
        }
        let accepted = BGTaskScheduler.shared.register(forTaskWithIdentifier: identifier, using: .main) { task in
            Task { @MainActor in
                let manager = DailyBackup.shared
                // Keep a fallback if iOS ends this launch before the transfer
                // finishes. Success replaces it and disabled backups cancel it.
                manager.schedule(complete: false)
                let operation = manager.check(force: true)
                task.expirationHandler = { operation?.cancel() }
                let success = await operation?.value ?? true
                task.setTaskCompleted(success: success)
            }
        }
        guard accepted else {
            warn("refresh_registration_rejected", "iOS не зарегистрировала фоновую проверку.")
            return
        }
        refreshIdentifier = identifier
    }

    func connection(_ ready: Bool) {
        let connected = ready && !peerReady
        peerReady = ready
        if connected { check(force: true) }
    }

    @objc private func opportunity() { check() }

    func configurationChanged() {
        verifiedDay = nil
        operation?.cancel()
        let old = operation
        Task {
            _ = await old?.value
            check(force: true)
        }
    }

    private func publish(_ text: String) {
        transferStatus = text
        NotificationCenter.default.post(name: Self.changed, object: nil)
    }

    private func warn(_ event: String, _ detail: String) {
        let text = detail + " Проверки при подключении и открытии Helper остаются доступны."
        if refreshWarning != text {
            // Keep network addresses, credentials and raw error descriptions out of the journal.
            ANCSConnectionJournal.shared.append("backup", event)
        }
        refreshWarning = text
        NotificationCenter.default.post(name: Self.changed, object: nil)
    }

    private func schedule(complete: Bool) {
        guard let identifier = refreshIdentifier else { return }
        let request = BGAppRefreshTaskRequest(identifier: identifier)
        request.earliestBeginDate = BackupSchedule.earliest(complete: complete, now: Date())
        do {
            try BGTaskScheduler.shared.submit(request)
            if UIApplication.shared.backgroundRefreshStatus == .available {
                refreshWarning = ""
            } else {
                warn("refresh_disabled", "iOS ограничила фоновое обновление. Проверьте «Настройки» → «Основные» → «Обновление контента».")
            }
        } catch {
            let code = (error as NSError).code
            warn("refresh_submission_rejected code=\(code)", "iOS не приняла фоновую проверку (код \(code)). Проверьте «Обновление контента».")
        }
    }

    @discardableResult
    func check(force: Bool = false, networkAvailable: Bool = false) -> Task<Bool, Never>? {
        if let operation = operation { return operation }
        let now = Date()
        let today = BackupHistory.day(now)
        // The modem can acquire a route after the short retries, but before
        // the cooldown ends. Do not lose that event after a network failure.
        guard BackupSchedule.shouldCheck(force: force, verified: verifiedDay == today,
                attempted: lastAttemptDay == today, withinCooldown: now < nextTry,
                networkRecovered: networkAvailable && retryOnNetwork) else { return nil }
        retryOnNetwork = false
        lastAttemptDay = today
        nextTry = now.addingTimeInterval(60)
        let operation = Task { @MainActor in
            let background = UIApplication.shared.beginBackgroundTask(withName: "Natro backup") { [weak self] in
                self?.operation?.cancel()
            }
            defer {
                if background != .invalid { UIApplication.shared.endBackgroundTask(background) }
                self.operation = nil
            }
            for delay in [0, 5, 15] {
                do {
                    if delay > 0 { try await Task.sleep(nanoseconds: UInt64(delay) * 1_000_000_000) }
                    try Task.checkCancellation()
                    if let day = try await DailyBackupStore.shared.run() {
                        self.verifiedDay = day
                        self.retryOnNetwork = false
                        self.schedule(complete: true)
                        self.publish("Копия за \(day) сохранена и проверена на iPhone.")
                    } else {
                        self.retryOnNetwork = false
                        self.publish("")
                        if let identifier = self.refreshIdentifier {
                            BGTaskScheduler.shared.cancel(taskRequestWithIdentifier: identifier)
                        }
                    }
                    return true
                } catch {
                    if Task.isCancelled { break }
                    self.publish(Self.message(error))
                    // Retry transient network failures only. Never retry bad
                    // credentials, local storage failures or damaged archives.
                    let issue = error as NSError
                    self.retryOnNetwork = issue.domain == NSFileProviderError.errorDomain &&
                        issue.code == NSFileProviderError.Code.serverUnreachable.rawValue
                    if !self.retryOnNetwork { break }
                }
            }
            self.schedule(complete: false)
            return false
        }
        self.operation = operation
        return operation
    }

    static func message(_ error: Error) -> String {
        let issue = error as NSError
        if issue.domain == NSFileProviderError.errorDomain { return issue.localizedDescription }
        if let problem = error as? DailyBackupStore.Problem {
            switch problem {
            case .notPaired: return "Подключите «Файлы» заново с PIN магнитолы."
            case .notConfigured: return "Пароль должен содержать от 8 символов до 128 байт в UTF-8."
            case .keychain: return "Нет доступа к паролю. Проверьте Связку ключей и подпись Helper."
            case .changed: return "Привязка или копия изменилась. Повторите выбор."
            case .invalidCopy: return "Повреждён архив или не совпала контрольная сумма."
            case .unavailable: break
            }
        }
        return "Проверка не завершена. Проверьте свободное место на iPhone и доступ к файлам."
    }
}
