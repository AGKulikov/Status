# Natro Test 1.0 (1) для iPhone

14.12.2026 · iOS 15 и новее · `ru.natro.installtest`

Natro Test проверяет установку через уже настроенный SideStore и реакцию экрана на нажатие.
Приложение хранит счётчик в памяти до завершения процесса. Доступ к Bluetooth, сети,
Keychain и данным Helper ему не нужен.

## Проверка на iPhone

1. Сохраните `Natro-Test-1.0.ipa` в «Файлы». Если скачали архив из GitHub Actions, сначала распакуйте внешний ZIP.
2. Подключитесь к Wi-Fi и включите LocalDevVPN. В SideStore откройте My Apps, нажмите «+» и выберите IPA.
3. Откройте Natro Test. На экране должны появиться «Приложение запущено» и счётчик 0.
4. Нажмите «Проверить кнопку». Ожидаются надпись «Кнопка работает» и счётчик 1. Повторное нажатие увеличит его до 2.

Если SideStore сообщает о лимите приложений, сохраните рабочую копию Helper.
См. [условия установки](https://docs.sidestore.io/docs/installation/prerequisites) и
[ограничения бесплатной подписи](https://docs.sidestore.io/docs/faq.html).

## Сборка и проверка

[Исходный код](https://github.com/AGKulikov/Status/tree/eec2e5709bc4da8a638a9363339df694758b8bd2/ios/NatroInstallTest) · [Сборка Xcode](https://github.com/AGKulikov/Status/actions/runs/49364110656) · [Отчёт](ipa-verification.json) · [SHA-256](SHA256SUMS.txt) · [Инструменты](toolchain.txt)

Xcode 16.4 с iPhoneOS SDK 18.5 собрал приложение для arm64. Внешний архив задания
`16797016909` проверен по SHA-256 GitHub. Контрольная сумма самого IPA
из [отчёта](ipa-verification.json) совпала при повторной проверке скачанного файла.
Размер IPA — 32675 байт. Личной подписи и профиля в пакете нет.
Подпись через SideStore, установка и запуск на телефоне пока не подтверждены.
У приложения нет собственной иконки. На домашнем экране возможна стандартная иконка iOS.

[Проверки и границы задачи](../../tasks/2026-12-14-ios-install-test.md)
