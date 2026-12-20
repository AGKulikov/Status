import FileProvider
import UIKit

/// Files has its own grant. Never expose the Bluetooth binding or Safari authorization here.
@available(iOS 16.0, *)
@MainActor
final class DriveSettingsViewController: UIViewController {
    private let address = UITextField()
    private let status = UILabel()
    private let action = UIButton(type: .system)
    private let disconnect = UIButton(type: .system)
    private let instructions = UILabel()
    private let spinner = UIActivityIndicatorView(style: .medium)
    private let domainPrefix = "natro-"
    private var savedHost: String?
    private var hasDomain = false
    private var busy = false

    private enum Stage: String {
        case probe, received, cancelled, pair, saved, folders, provider, root, recentsPending, ready, failed
    }

    // The existing local connection journal receives only enum cases, never
    // localized messages, host, identifiers, secrets or an underlying NSError.
    private func record(_ stage: Stage, failure: DriveClient.Failure? = nil) {
        let suffix = failure.map { " reason=" + $0.rawValue } ?? ""
        ANCSConnectionJournal.shared.append("files-drive", "stage=" + stage.rawValue + suffix)
    }

    override func viewDidLoad() {
        super.viewDidLoad()
        title = "Хранилище Natro"
        navigationItem.largeTitleDisplayMode = .never
        view.backgroundColor = .systemGroupedBackground

        let description = label(
            "Откройте общую память магнитолы и USB-накопители в приложении «Файлы». Вы сможете читать и изменять файлы в пределах разрешений Android.",
            style: .body)
        let fieldTitle = label("IP-адрес магнитолы", style: .headline)
        address.borderStyle = .roundedRect
        address.accessibilityLabel = fieldTitle.text
        address.placeholder = "Например, 172.20.10.2"
        address.keyboardType = .numbersAndPunctuation
        address.autocorrectionType = .no
        address.autocapitalizationType = .none
        address.returnKeyType = .done
        address.clearButtonMode = .whileEditing
        address.font = .preferredFont(forTextStyle: .body)
        address.adjustsFontForContentSizeCategory = true
        address.addAction(UIAction { [weak self] _ in self?.address.resignFirstResponder() },
                          for: .editingDidEndOnExit)
        address.addAction(UIAction { [weak self] _ in self?.render() }, for: .editingChanged)
        address.heightAnchor.constraint(greaterThanOrEqualToConstant: 48).isActive = true
        for text in [status, instructions] {
            text.numberOfLines = 0
            text.adjustsFontForContentSizeCategory = true
            text.font = .preferredFont(forTextStyle: .subheadline)
            text.textColor = .secondaryLabel
        }

        action.configuration = .filled()
        action.addAction(UIAction { [weak self] _ in self?.connectOrRefresh() }, for: .touchUpInside)
        disconnect.configuration = .plain()
        disconnect.tintColor = .systemRed
        disconnect.setTitle("Отключить хранилище", for: .normal)
        disconnect.addAction(UIAction { [weak self] _ in self?.confirmDisconnect() }, for: .touchUpInside)
        for button in [action, disconnect] {
            button.heightAnchor.constraint(greaterThanOrEqualToConstant: 48).isActive = true
        }

        let backup = UIButton(type: .system)
        backup.configuration = .tinted()
        backup.setTitle("Резервные копии на iPhone", for: .normal)
        backup.heightAnchor.constraint(greaterThanOrEqualToConstant: 48).isActive = true
        backup.addAction(UIAction { [weak self] _ in
            self?.navigationController?.pushViewController(BackupViewController(), animated: true)
        }, for: .touchUpInside)
        let list = UIStackView(arrangedSubviews: [
            description, instructions, fieldTitle, address, action, spinner, status, backup, disconnect
        ])
        list.axis = .vertical
        list.spacing = 16
        list.setCustomSpacing(8, after: fieldTitle)
        let scroll = UIScrollView()
        scroll.keyboardDismissMode = .interactive
        scroll.translatesAutoresizingMaskIntoConstraints = false
        list.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(scroll)
        scroll.addSubview(list)
        NSLayoutConstraint.activate([
            scroll.topAnchor.constraint(equalTo: view.safeAreaLayoutGuide.topAnchor),
            scroll.leadingAnchor.constraint(equalTo: view.safeAreaLayoutGuide.leadingAnchor),
            scroll.trailingAnchor.constraint(equalTo: view.safeAreaLayoutGuide.trailingAnchor),
            scroll.bottomAnchor.constraint(equalTo: view.keyboardLayoutGuide.topAnchor),
            list.topAnchor.constraint(equalTo: scroll.contentLayoutGuide.topAnchor, constant: 20),
            list.bottomAnchor.constraint(equalTo: scroll.contentLayoutGuide.bottomAnchor, constant: -20),
            list.leadingAnchor.constraint(equalTo: scroll.contentLayoutGuide.leadingAnchor, constant: 20),
            list.trailingAnchor.constraint(equalTo: scroll.contentLayoutGuide.trailingAnchor, constant: -20),
            list.widthAnchor.constraint(equalTo: scroll.frameLayoutGuide.widthAnchor, constant: -40)
        ])
        performStep("Проверяю место в «Файлах»…") {
            self.savedHost = try DriveClient.currentHost()
            self.address.text = self.savedHost
            self.hasDomain = try await self.activeDomain() != nil
            if self.savedHost != nil {
                self.report(self.hasDomain ? "Адрес сохранён. Нажмите «Обновить», чтобы проверить соединение."
                                          : "Связь сохранена. Нажмите «Обновить», чтобы добавить место Natro.")
            } else if self.hasDomain {
                self.report("У прежнего подключения нет ключа. Отключите его перед новой привязкой.", error: true)
            } else {
                self.report("Для первого подключения понадобятся сверка кода и отдельный PIN на магнитоле.")
            }
        }
    }

    private func label(_ text: String, style: UIFont.TextStyle) -> UILabel {
        let label = UILabel()
        label.text = text
        label.numberOfLines = 0
        label.font = .preferredFont(forTextStyle: style)
        label.adjustsFontForContentSizeCategory = true
        return label
    }

    private var enteredHost: String {
        (address.text ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private func render() {
        let paired = savedHost != nil
        instructions.text = paired
            ? "Откройте «Файлы» → «Обзор» → Natro. Если место скрыто, нажмите «…» → «Править» и включите Natro. При смене адреса введите новый IP той же магнитолы."
            : "Подключите магнитолу к режиму модема iPhone или к той же сети Wi-Fi. В «Локальном обмене» включите сервер и нажмите «Подключить „Файлы“ iPhone». Дождитесь четырёх групп символов и PIN. Введите адрес без порта, пока идёт отсчёт."
        action.setTitle(paired ? (savedHost == enteredHost ? "Обновить" : "Проверить новый адрес")
                               : "Сверить код магнитолы", for: .normal)
        action.isEnabled = !busy && !enteredHost.isEmpty && (paired || !hasDomain)
        address.isEnabled = !busy
        disconnect.isHidden = !paired && !hasDomain
        disconnect.isEnabled = !busy
        if busy { spinner.startAnimating() } else { spinner.stopAnimating() }
    }

    private func report(_ text: String, error: Bool = false) {
        status.textColor = error ? .systemRed : .secondaryLabel
        status.text = text
        UIAccessibility.post(notification: .announcement, argument: text)
    }

    private func performStep(_ message: String, _ work: @escaping @MainActor () async throws -> Void) {
        guard !busy else { return }
        busy = true
        view.endEditing(true)
        report(message)
        render()
        Task { @MainActor in
            defer { self.busy = false; self.render() }
            do { try await work() }
            catch {
                // Do not surface raw network URLs, tokens or server payloads.
                let issue = error as NSError
                let known = issue.domain == NSFileProviderError.errorDomain
                    && (issue.userInfo["NatroDriveMessage"] as? Bool) == true
                let reason = known ? issue.userInfo[NSLocalizedDescriptionKey] as? String : nil
                let category = issue.userInfo["NatroDriveFailure"] as? String
                self.record(.failed, failure: category.flatMap { DriveClient.Failure(rawValue: $0) })
                self.report(reason ?? "Не удалось проверить место Natro в «Файлах». Проверьте расширение NatroFiles и общую группу Связки ключей в подписи Helper.", error: true)
            }
        }
    }

    private func activeDomain() async throws -> NSFileProviderDomain? {
        let domains = try await NSFileProviderManager.domains()
        return domains.first { $0.identifier.rawValue.hasPrefix(domainPrefix) }
    }

    private func connectOrRefresh() {
        let host = enteredHost
        if savedHost != nil {
            performStep("Проверяю подключение…") {
                if self.savedHost != host {
                    _ = try await DriveClient.changeHost(host)
                    self.savedHost = host
                }
                try await self.showStorage()
            }
        } else {
            performStep("Получаю код магнитолы…") {
                guard try DriveClient.currentHost() == nil, try await self.activeDomain() == nil else {
                    self.report("Подключение изменилось. Откройте настройки хранилища заново.", error: true)
                    return
                }
                self.record(.probe)
                let identity = try await DriveClient.fingerprint(host: host)
                self.record(.received)
                guard self.viewIfLoaded?.window != nil else { return }
                self.confirmIdentity(host: host, fingerprint: identity)
            }
        }
    }

    private func confirmIdentity(host: String, fingerprint: String) {
        guard fingerprint.utf8.count == 64, fingerprint.allSatisfy({ $0.isHexDigit }) else {
            report("Магнитола не передала код сверки. Повторите подключение.", error: true)
            return
        }
        let digits = Array(fingerprint.prefix(16).uppercased())
        let code = stride(from: 0, to: 16, by: 4).map { String(digits[$0..<($0 + 4)]) }.joined(separator: " ")
        let alert = UIAlertController(title: code, message:
            "Сравните все четыре группы с экраном магнитолы. Только если они совпали, введите отдельный восьмизначный PIN для «Файлов». Он действует 5 минут.",
            preferredStyle: .alert)
        alert.addTextField { field in
            field.placeholder = "8 цифр"
            field.accessibilityLabel = "PIN для «Файлов»"
            field.isSecureTextEntry = true
            field.keyboardType = .asciiCapableNumberPad
            field.textContentType = .oneTimeCode
        }
        alert.addAction(UIAlertAction(title: "Отмена", style: .cancel) { [weak self] _ in
            self?.record(.cancelled)
            self?.report("Привязка отменена. PIN не отправлен.")
        })
        guard let field = alert.textFields?.first else { return }
        let confirm = UIAlertAction(title: "Код совпадает. Подключить", style: .default) { [weak self] _ in
            guard let self, let pin = field.text else { return }
            field.text = ""
            guard Self.isPIN(pin) else { return }
            self.performStep("Подключаю «Файлы»…") {
                guard try DriveClient.currentHost() == nil, try await self.activeDomain() == nil else {
                    self.report("Подключение изменилось. Откройте настройки хранилища заново.", error: true)
                    return
                }
                self.record(.pair)
                let grant = try await DriveClient.pair(host: host, fingerprint: fingerprint, pin: pin)
                self.record(.saved)
                self.savedHost = host
                self.report("Привязка сохранена. Проверяю доступ к папкам…")
                var backupNotice: String?
                do { try await DailyBackupStore.shared.pair(grant) }
                catch { backupNotice = "Копии недоступны. Проверьте Связку ключей и повторите привязку по PIN." }
                DailyBackup.shared.configurationChanged()
                try await self.showStorage(backupNotice: backupNotice)
            }
        }
        confirm.isEnabled = false
        field.addAction(UIAction { [weak confirm] sender in
            confirm?.isEnabled = Self.isPIN((sender.sender as? UITextField)?.text ?? "")
        }, for: .editingChanged)
        alert.addAction(confirm)
        present(alert, animated: true)
    }

    private static func isPIN(_ text: String) -> Bool {
        text.utf8.count == 8 && text.utf8.allSatisfy { (48...57).contains($0) }
    }

    private func showStorage(backupNotice: String? = nil) async throws {
        record(.folders)
        let page = try await DriveClient.list(id: "root", offset: 0)
        var notice = backupNotice
        if notice == nil {
            do {
                try await DailyBackupStore.shared.synchronizeHost()
                DailyBackup.shared.configurationChanged()
            } catch DailyBackupStore.Problem.notPaired {
                notice = "Чтобы включить копии, обновите Natro и повторите привязку по PIN."
            } catch {
                notice = "Адрес копирования не подтверждён. Проверьте привязку и Связку ключей, затем нажмите «Обновить»."
            }
        }
        record(.provider)
        let domain: NSFileProviderDomain
        let identity = NSFileProviderDomainIdentifier(rawValue: try DriveClient.domainID())
        if let existing = try await activeDomain() {
            guard existing.identifier == identity else {
                report("У места Natro другой ключ. Проверьте прежние передачи и отключите хранилище перед новой привязкой.", error: true)
                return
            }
            domain = existing
        } else {
            domain = NSFileProviderDomain(identifier: identity, displayName: "Natro")
            do { try await NSFileProviderManager.add(domain) }
            catch {
                record(.failed)
                report("Адрес и ключ сохранены. iOS не добавила место Natro. Проверьте расширение NatroFiles в подписи Helper и нажмите «Обновить».", error: true)
                return
            }
        }
        hasDomain = true
        guard let manager = NSFileProviderManager(for: domain) else {
            record(.failed)
            report("iOS пока не открыла место Natro. Включите его в «Файлах» и нажмите «Обновить».", error: true)
            return
        }
        // The root is required to browse storage. A separate failure refreshing
        // recent documents must not block it or be shown as a signing error.
        record(.root)
        do { try await manager.signalEnumerator(for: .rootContainer) }
        catch {
            record(.failed)
            report("Магнитола ответила. iOS пока не обновила список накопителей. Включите Natro в «Файлах» и нажмите «Обновить». Новый PIN не нужен.", error: true)
            return
        }
        do { try await manager.signalEnumerator(for: .workingSet) }
        catch {
            record(.recentsPending)
            notice = [notice, "Список недавних документов пока не обновился."].compactMap { $0 }.joined(separator: " ")
        }
        record(.ready)
        let count = page.items.count
        let result = count == 0 ? "Подключено. Проверьте разрешение на доступ к памяти на магнитоле."
                          : "Подключено. Доступно накопителей — \(count). Откройте «Файлы» → «Обзор» → Natro."
        report(result + (notice.map { " " + $0 } ?? ""))
    }

    private func confirmDisconnect() {
        let alert = UIAlertController(title: "Отключить Natro?",
            message: "Место исчезнет из «Файлов». Убедитесь, что копирование завершено. Автокопирование остановится. Сохранённые копии, данные на магнитоле и связь Bluetooth останутся.",
            preferredStyle: .alert)
        alert.addAction(UIAlertAction(title: "Отмена", style: .cancel))
        alert.addAction(UIAlertAction(title: "Отключить", style: .destructive) { [weak self] _ in
            guard let self else { return }
            self.performStep("Проверяю незавершённые передачи…") {
                if let domain = try await self.activeDomain() {
                    guard let manager = NSFileProviderManager(for: domain) else {
                        self.report("Не удалось проверить передачи. Сохраните изменения в «Файлах» и повторите попытку.", error: true)
                        return
                    }
                    do {
                        try await manager.waitForChanges(below: .rootContainer)
                        try await NSFileProviderManager.remove(domain)
                    } catch {
                        self.report("iOS не завершила передачу или удаление места. Проверьте изменения в «Файлах». Отозвать доступ можно на магнитоле.", error: true)
                        return
                    }
                }
                self.hasDomain = false
                var backupDisconnected = true
                do { try await DailyBackupStore.shared.pair(nil) }
                catch { backupDisconnected = false }
                DailyBackup.shared.configurationChanged()
                do {
                    try await DriveClient.unpair()
                    if backupDisconnected {
                        self.report("Хранилище отключено.")
                    } else {
                        self.report("Нет доступа к ключу копирования. На магнитоле нажмите «Отозвать доступ к файлам и копиям».", error: true)
                    }
                } catch {
                    self.report("Место отключено. Отзыв ключа не подтверждён. На магнитоле нажмите «Отозвать доступ к файлам и копиям».", error: true)
                }
                self.savedHost = try DriveClient.currentHost()
            }
        })
        present(alert, animated: true)
    }
}
