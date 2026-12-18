// SPDX-License-Identifier: GPL-3.0-or-later
import BackgroundTasks
import FileProvider
import Network
import UIKit

/// Bluetooth, local-network and foreground events provide opportunities,
/// never a guarantee that iOS will wake the process at a particular time.
@available(iOS 16.0, *)
@MainActor
final class DailyBackup: NSObject {
    static let shared = DailyBackup()
    static let changed = Notification.Name("NatroBackupChanged")
    private let identifier = "ru.natro.kx11ancshelper.backup"
    private let network = NWPathMonitor()
    private var operation: Task<Bool, Never>?
    private var peerReady = false
    private var nextTry: Date = .distantPast
    private var lastAttemptDay: String?
    private var verifiedDay: String?
    private var refreshRegistered = false
    private(set) var status = ""

    func start() {
        let center = NotificationCenter.default
        for name in [UIApplication.didBecomeActiveNotification, UIApplication.protectedDataDidBecomeAvailableNotification,
                     UIApplication.significantTimeChangeNotification, NSNotification.Name.NSCalendarDayChanged] {
            center.addObserver(self, selector: #selector(opportunity), name: name, object: nil)
        }
        network.pathUpdateHandler = { path in
            if path.status == .satisfied {
                Task { @MainActor in DailyBackup.shared.check() }
            }
        }
        network.start(queue: DispatchQueue(label: "ru.natro.kx11ancshelper.backup.path"))
        refreshRegistered = BGTaskScheduler.shared.register(forTaskWithIdentifier: identifier, using: .main) { task in
            Task { @MainActor in
                let manager = DailyBackup.shared
                let operation = manager.check(force: true)
                task.expirationHandler = { operation?.cancel() }
                let success = await operation?.value ?? true
                task.setTaskCompleted(success: success)
            }
        }
        check()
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
        status = text
        NotificationCenter.default.post(name: Self.changed, object: nil)
    }

    private func schedule(complete: Bool) {
        guard refreshRegistered else { return }
        let request = BGAppRefreshTaskRequest(identifier: identifier)
        if complete {
            var calendar = Calendar(identifier: .gregorian)
            calendar.timeZone = .current
            request.earliestBeginDate = calendar.date(byAdding: .day, value: 1, to: calendar.startOfDay(for: Date()))
        } else {
            request.earliestBeginDate = Date().addingTimeInterval(60 * 60)
        }
        // A disabled Background App Refresh setting leaves the BLE/foreground triggers intact.
        try? BGTaskScheduler.shared.submit(request)
    }

    @discardableResult
    func check(force: Bool = false) -> Task<Bool, Never>? {
        if let operation = operation { return operation }
        let now = Date()
        let today = BackupHistory.day(now)
        guard force || (verifiedDay != today && (lastAttemptDay != today || now >= nextTry)) else { return nil }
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
                        self.publish("Копия за \(day) сохранена и проверена на iPhone.")
                        self.schedule(complete: true)
                    } else {
                        self.publish("")
                        BGTaskScheduler.shared.cancel(taskRequestWithIdentifier: self.identifier)
                    }
                    return true
                } catch {
                    if Task.isCancelled { break }
                    self.publish(Self.message(error))
                    // Retry transient network failures only. Never retry bad
                    // credentials, local storage failures or damaged archives.
                    let issue = error as NSError
                    if issue.domain != NSFileProviderError.errorDomain ||
                        issue.code != NSFileProviderError.Code.serverUnreachable.rawValue { break }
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
