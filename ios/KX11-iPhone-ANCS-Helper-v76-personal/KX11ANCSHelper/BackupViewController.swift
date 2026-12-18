// SPDX-License-Identifier: GPL-3.0-or-later
import LocalAuthentication
import UIKit

@available(iOS 16.0, *)
@MainActor
final class BackupViewController: UITableViewController {
    private typealias Copy = BackupHistory.Record
    private var state: DailyBackupStore.State?
    private var message = ""
    private var busy = false
    private let privacy = UIView()

    init() { super.init(style: .insetGrouped) }
    required init?(coder: NSCoder) { fatalError() }

    override func viewDidLoad() {
        super.viewDidLoad()
        title = "Резервные копии"
        navigationItem.largeTitleDisplayMode = .never
        let center = NotificationCenter.default
        center.addObserver(self, selector: #selector(refresh), name: DailyBackup.changed, object: nil)
        center.addObserver(self, selector: #selector(cover), name: UIApplication.willResignActiveNotification, object: nil)
        center.addObserver(self, selector: #selector(uncover), name: UIApplication.didBecomeActiveNotification, object: nil)
        refresh()
    }

    @objc private func cover() {
        guard let window = viewIfLoaded?.window else { return }
        privacy.frame = window.bounds
        privacy.backgroundColor = .systemBackground
        privacy.autoresizingMask = [.flexibleWidth, .flexibleHeight]
        window.addSubview(privacy)
    }

    @objc private func uncover() { privacy.removeFromSuperview() }

    @objc private func refresh() {
        Task {
            do {
                state = try await DailyBackupStore.shared.state()
                if !busy { message = DailyBackup.shared.status }
            } catch { message = DailyBackup.message(error) }
            tableView.reloadData()
        }
    }

    override func numberOfSections(in tableView: UITableView) -> Int { 2 }
    override func tableView(_ tableView: UITableView, numberOfRowsInSection section: Int) -> Int {
        if section == 1 { return state?.copies.count ?? 0 }
        return state?.enabled == true ? 3 : 1
    }

    override func tableView(_ tableView: UITableView, titleForHeaderInSection section: Int) -> String? {
        section == 0 ? "Ежедневно при подключении" : "На iPhone · \(state?.copies.count ?? 0) из 10"
    }

    override func tableView(_ tableView: UITableView, titleForFooterInSection section: Int) -> String? {
        if section == 1 {
            return "Выберите дату, чтобы поделиться архивом или отправить его на проверку. Удаление Helper удалит локальные копии. Сохраните важные архивы и пароли отдельно."
        }
        guard let state = state else { return message }
        if !state.keychainAvailable {
            return "Связка ключей недоступна. Вы можете поделиться зашифрованным архивом и открыть его на магнитоле с исходным паролем."
        }
        if !state.paired { return "Подключите «Файлы» по PIN. Если уже подключены, обновите Natro на магнитоле и выполните привязку заново." }
        let details = "Настройки, профили, ресурсы, параметры модуля Навигатора и ключи интеграций. Без журналов и входящих файлов. Для копирования нужны общая сеть, включённый обмен и время работы Helper в iOS."
        return message.isEmpty ? details : message + "\n\n" + details
    }

    override func tableView(_ tableView: UITableView, cellForRowAt indexPath: IndexPath) -> UITableViewCell {
        let cell = UITableViewCell(style: .default, reuseIdentifier: nil)
        var content = cell.defaultContentConfiguration()
        if indexPath.section == 0 {
            let enabled = state?.enabled == true
            let texts = [enabled ? "Изменить пароль" : "Задать пароль и включить", "Проверить сейчас", "Отключить автокопирование"]
            content.text = texts[indexPath.row]
            content.textProperties.color = state?.paired != true ? .tertiaryLabel :
                (indexPath.row == 2 ? .systemRed : view.tintColor)
            cell.isUserInteractionEnabled = state?.paired == true
        } else if let copy = state?.copies[indexPath.row] {
            content.image = UIImage(systemName: "lock.doc")
            content.text = copy.day + " · " + String(copy.hash.prefix(8))
            cell.accessoryType = .disclosureIndicator
        }
        cell.contentConfiguration = content
        return cell
    }

    override func tableView(_ tableView: UITableView, didSelectRowAt indexPath: IndexPath) {
        tableView.deselectRow(at: indexPath, animated: true)
        guard let state = state, !busy else { return }
        if indexPath.section == 1 { options(state.copies[indexPath.row], at: indexPath); return }
        guard state.paired else { return }
        switch indexPath.row {
        case 0: setPassword()
        case 1:
            work("Проверяю копию…") {
                _ = await DailyBackup.shared.check(force: true)?.value
                return DailyBackup.shared.status
            }
        default:
            let alert = UIAlertController(title: "Отключить автокопирование?",
                message: "Копии и пароли для их восстановления останутся на этом iPhone.", preferredStyle: .alert)
            alert.addAction(UIAlertAction(title: "Отмена", style: .cancel))
            alert.addAction(UIAlertAction(title: "Отключить", style: .destructive) { [weak self] _ in self?.configure(nil) })
            present(alert, animated: true)
        }
    }

    private func work(_ text: String, body: @escaping @MainActor () async throws -> String) {
        guard !busy else { return }
        busy = true
        message = text
        tableView.reloadData()
        Task {
            defer { busy = false; tableView.reloadData() }
            do {
                message = try await body()
                state = try await DailyBackupStore.shared.state()
            } catch { message = DailyBackup.message(error) }
        }
    }

    private func setPassword() {
        let alert = UIAlertController(title: "Пароль копий",
            message: "От 8 символов до 128 байт в UTF-8. Helper сохранит пароль в Связке ключей и передаст его подключённой магнитоле для шифрования. Запишите пароль отдельно. Для старых копий действует прежний пароль.",
            preferredStyle: .alert)
        let save = UIAlertAction(title: "Сохранить", style: .default) { [weak self, weak alert] _ in
            guard let fields = alert?.textFields, let password = fields.first?.text else { return }
            fields.forEach { $0.text = nil }
            self?.configure(password)
        }
        save.isEnabled = false
        for hint in ["Новый пароль", "Повторите пароль"] {
            alert.addTextField { [weak alert, weak save] field in
                field.isSecureTextEntry = true
                field.autocorrectionType = .no
                field.autocapitalizationType = .none
                field.placeholder = hint
                field.addAction(UIAction { [weak alert, weak save] _ in
                    guard let fields = alert?.textFields, let first = fields.first?.text,
                          let second = fields.last?.text else { return }
                    save?.isEnabled = first.unicodeScalars.count >= 8 && first.utf8.count <= 128 &&
                        first.utf8.elementsEqual(second.utf8)
                }, for: .editingChanged)
            }
        }
        alert.addAction(UIAlertAction(title: "Отмена", style: .cancel))
        alert.addAction(save)
        present(alert, animated: true)
    }

    private func configure(_ password: String?) {
        work("Сохраняю…") {
            try await DailyBackupStore.shared.configure(password: password)
            DailyBackup.shared.configurationChanged()
            return password == nil ? "Автокопирование выключено." : "Пароль сохранён. Проверяю подключение…"
        }
    }

    private func options(_ copy: Copy, at indexPath: IndexPath) {
        let menu = UIAlertController(title: copy.day, message: "Архив " + String(copy.hash.prefix(8)), preferredStyle: .actionSheet)
        if state?.paired == true {
            menu.addAction(UIAlertAction(title: "Отправить на магнитолу", style: .default) { [weak self] _ in
                self?.review(copy)
            })
        }
        menu.addAction(UIAlertAction(title: "Поделиться архивом без пароля", style: .default) { [weak self] _ in
            guard let self else { return }
            self.work("Проверяю файл…") {
                let url = try await DailyBackupStore.shared.export(copy)
                let share = UIActivityViewController(activityItems: [url], applicationActivities: nil)
                share.completionWithItemsHandler = { _, _, _, _ in
                    try? FileManager.default.removeItem(at: url.deletingLastPathComponent())
                }
                share.popoverPresentationController?.sourceView = self.view
                share.popoverPresentationController?.sourceRect = self.tableView.rectForRow(at: indexPath)
                self.present(share, animated: true)
                return "Для открытия архива понадобится пароль, действовавший в день создания копии."
            }
        })
        menu.addAction(UIAlertAction(title: "Отмена", style: .cancel))
        menu.popoverPresentationController?.sourceView = view
        menu.popoverPresentationController?.sourceRect = tableView.rectForRow(at: indexPath)
        present(menu, animated: true)
    }

    private func review(_ copy: Copy) {
        work("Проверяю привязку…") {
            let target = try await DailyBackupStore.shared.reviewTarget(copy)
            let changed = try await DailyBackupStore.shared.originChanged(copy, target: target)
            let code = target.certificate.prefix(16).uppercased()
            let alert = UIAlertController(title: changed ? "Сертификат магнитолы изменился" : "Отправить копию за \(copy.day)?",
                message: "Адрес \(target.host) · код \(code)\n\nНа эту магнитолу будут отправлены архив и его пароль. Проверьте получателя. Восстановление подтверждается отдельно в Natro.",
                preferredStyle: .alert)
            alert.addAction(UIAlertAction(title: "Отмена", style: .cancel))
            alert.addAction(UIAlertAction(title: "Подтвердить отправку", style: .default) { [weak self] _ in
                self?.work("Подтвердите отправку на iPhone…") {
                    guard (try? await LAContext().evaluatePolicy(.deviceOwnerAuthentication,
                        localizedReason: "Передать копию и пароль выбранной магнитоле")) == true else {
                        return "Отправка не подтверждена. Для неё нужен код-пароль iPhone."
                    }
                    try await DailyBackupStore.shared.returnForReview(copy, approved: target)
                    let instructions = "В течение 10 минут нажмите «Проверить копию из Helper» в Natro. Изменения ещё не применены."
                    let sent = UIAlertController(title: "Копия передана", message: instructions, preferredStyle: .alert)
                    sent.addAction(UIAlertAction(title: "Готово", style: .default))
                    self?.present(sent, animated: true)
                    return instructions
                }
            })
            self.present(alert, animated: true)
            return ""
        }
    }
}
