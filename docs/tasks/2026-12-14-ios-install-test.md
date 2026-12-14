# Natro Test 1.0 / 1: проверка установки IPA через SideStore

Дата: 14.12.2026 (Europe/Moscow). До реализации зафиксированы scope, прочитанные
требования и критерии. Пользователь поручил: «Сделай мне тестовый ipa чтобы
проверить установку без мака».

## База и чтение требований

- База: `58e4c0ca468b3cde66ea089a36b111058a7bbfda`, сверенная с remote
  `build/helper71-sidestore-20261214`; отдельная рабочая ветка
  `build/ios-install-test-20261214` создана от этой базы.
- Незакоммиченные изменения прежней Helper-задачи остаются в её исходном checkout
  и не входят в этот тест.
- Прочитаны `AGENTS.md`, `COMMON_RU.md`, `UPDATING_RU.md`, маршрут модулей,
  релевантные CURRENT и прежний SideStore checkpoint. REL/BASE повторно применены
  в границах нового артефакта; реестр на момент чтения `3ba9f39c30e6bfe3`.
- `python3 tools/requirements.py check`: PASS, 24 modules / 449 canonical rows.
  Поиск по SideStore, тестовой IPA, установке без компьютера и Apple SDK охватил
  весь реестр. Прежние S105/S385 относятся к Helper; они не запрещают отдельный
  тест и не заменяют его критерии. Это scoped review, не аудит всех функций Natro.

## Состав и ограничения

Отдельное приложение **Natro Test**, bundle ID `ru.natro.installtest`, версия
`1.0`, build `1`, iOS 15+. Один экран и локальная кнопка изменяют видимое состояние
в памяти процесса. В составе нет расширений, Bluetooth, сетевых запросов,
Keychain и постоянных настроек. Helper и его данные не используются и не меняются.

Apple SDK CI собирает unsigned IPA для физического iPhone. Пользователь подписывает
и устанавливает файл через уже настроенный SideStore на телефоне. Проверка не
требует Mac у пользователя, но сама сборка выполняется на macOS с Apple SDK.
Новый тест поставки дополняет REL, ничего не отменяет и не является новым выпуском
Helper или Android-пары. Новый функциональный ID для результата сборки не вводится.

## Применимые требования и приёмка

| ID / область | Критерий | Начальный статус |
|---|---|---|
| REL-001, SOURCE | Имя Natro Test, отдельный bundle ID; экран и кнопка соответствуют scope | OPEN |
| REL-007/010, SOURCE/PUBLISH | Собственные исходники, проект, workflow и проверки опубликованы в AGKulikov/Status; IPA привязана к проверенным commit/tree и CI run; remote readback | OPEN |
| REL-008 | Нет пользовательских данных, ключей, Apple Account, provisioning profiles и лишних capabilities | OPEN |
| Apple SDK BUILD / IPA | Успешный generic iphoneos arm64 build; проверить device Mach-O/platform, executable, имя/ID/1.0/1/minimum OS, Payload, отсутствие extensions/profiles, ZIP CRC, размер и SHA-256 | OPEN |
| REL-011/014, установка | Пользователь импортирует IPA в SideStore, запускает приложение и видит результат нажатия кнопки; ошибка фиксируется без объявления успеха | OPEN |
| REL-013, документы | Task report, ledger/CURRENT/README и доказательства отражают фактический уровень; после изменений ledger выполнить build/check | OPEN |

Проверки SOURCE, Apple SDK BUILD, IPA, PUBLISH, подписи и установки учитываются
раздельно. SOURCE/BUILD/IPA/PUBLISH пока OPEN: исходники и артефакт ещё не выданы.
Установка на iPhone остаётся OPEN до пользовательского результата.

Android APK/signing/versionCode/совместимость пары и BASE Android — N/A: таких
артефактов нет. HELPER-REL-001, сохранение его bundle IDs/extension и ANCS gates —
N/A для этого отдельного приложения. Production storage, backup inventory и Geely
interfaces не затрагиваются. FIELD-001/GATE-061/096 и прочие открытые результаты
основного проекта сохраняют прежний статус; тест установки их не закрывает.

## Следующий шаг

Реализовать отдельный проект и scoped macOS workflow, проверить IPA, опубликовать
исходники и доказательства, затем передать файл для установки через SideStore.

## Подготовка к Apple SDK CI

Созданы изолированный SwiftUI-проект, workflow `build-ios-install-test.yml` и
пакер `tools/package_ios_install_test.py`. Проверка XML/plist, Python AST,
`actionlint` 1.7.7 и `git diff --check` прошли. Бинарник actionlint получен из
официального release и сверен с опубликованным SHA-256 архива. Независимый
review контекстов workflow и package-gates блокеров не выявил. Генератор
требований выполнен; `requirements.py check`: 24 модуля / 449 строк PASS.
Это подтверждает готовность исходников, но не Apple SDK BUILD и установку.

## Проверка опубликованных исходников и ожидание macOS

Повторное чтение Git подтвердило commit `eec2e5709bc4da8a638a9363339df694758b8bd2`,
дерево приложения `c36b7b0a0daf81174ef1f9680b784994addbee8f` и раздел S386
редакции `6309dfc195f0a14a`. На 21:51 МСК 14.12.2026
[первый запуск](https://github.com/AGKulikov/Status/actions/runs/49364110656)
на macOS 15 ожидал назначения машины. Для сборки того же приложения на macOS 26
используется отдельная группа очереди. Версия, код, требования к подписи и проверки
формата IPA не меняются. Параллельная проверка конфигурации Helper не собирает Natro Test.
