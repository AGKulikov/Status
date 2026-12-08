# Natro

Natro — приложение для Geely Monjaro KX11 / ECARX Android9: основной экран, HUD,
приборка, навигация, медиа, уведомления и умный дом. Пакет `ru.natro.statuswidget`.

## Текущий выпуск

**3.7.6 от 08.12.2026**, Natro и Navigator 30.3.0 Natro 3.7.6.
[Скачать пару](https://github.com/AGKulikov/Status/releases/tag/natro-v3.7.6) ·
[Исходники](https://github.com/AGKulikov/Status/tree/release/natro-3.7.6) ·
[Протокол](docs/releases/3.7.6/README_RU.md).

Возвращён прямой запуск Android installer после проверки APK; специальный
installer handoff ради остановки ANCS удалён. Исправлены воспроизведённые
ошибки ANCS cleanup при сбое диагностики и поздней регистрации остановленного
соединения. Navigator больше не повторяет teardown/send для уже отказавшего
Messenger и защищает новый endpoint от поздней ошибки старого. Явное восстановление
резервной копии375 в376 теперь допускается. Прежние проверки подписи/данных,
sole-owner/drain/accepted-wait guards и настройки сохранены.
Обновляются обе программы; Music8, Helper71 и HUD Speed Bridge прежние.

На первом переходе375→376 откройте скачанный Natro APK через файловый менеджер
Android и установите поверх, затем обновите Navigator. Это обходит старый
handoff375 один раз; удалять приложения и данные не нужно. Обычная замена APK
системой Android может завершить старый процесс.

Runtime `d272dc9c8a6b6e413d3125cd5004774182ee44c6`, tree
`7ba806ed8e5f8cd3676b40d6e75f39f4c4021e0b`.
[CI48002248444](https://github.com/AGKulikov/Status/actions/runs/48002248444):
**2853 Android /528 Python**,535 XML, без ошибок и пропусков;
[независимый пересчёт](docs/releases/3.7.6/independent-ci-test-recount.json) PASS.
[Подпись и совместимость APK](docs/releases/3.7.6/independent-apk-verification.json),
11actual DEX pair checks и соответствие CI payload проверены.
[Publisher48004885603](https://github.com/AGKulikov/Status/actions/runs/48004885603)
SUCCESS; stable/latest опубликован **08.12.2026 в09:48:29МСК**,
release473337744/tag natro-v3.7.6,14assets. Workflow public readback PASS;
[Source inventory](docs/releases/3.7.6/source-publication-verification.json) PASS:
5121files/120638591blob bytes/47executable modes совпали с exact runtime.
[Независимое публичное скачивание обоих APK и updater50/22](docs/releases/3.7.6/independent-public-channel-verification.json) PASS.
SOURCE/TEST/APK/PUBLISH PASS; физическая приёмка FIELD остаётся открытой.

[FIELD375](docs/diagnostics/FIELD_3_7_5_2026_12_08_RU.md) сохраняет отрицательные
результаты непрерывности карточки и post-update NavigatorANR. Связь исправленного
bridge с тем ANR не доказана; причина native133 и работа без reboot требуют
проверки на машине. [Новое исследование CARD](docs/diagnostics/card-proof-research-2026-12-08/README_RU.md)
доказало synthetic false-negative: top4 matcher может пропустить валидное
совпадение. В376 matcher/observer прежние, прототип не интегрирован; причинность
полевого gap и физическая непрерывность обоих экранов OPEN.
CPU/cold-start и полный backup/restore/powerloss также требуют FIELD.

## Рабочая ветка

`release/natro-3.7.7`; [текущая работа над карточкой](docs/tasks/2026-12-08-card-377.md):
bounded matcher/UNKNOWN integration реализованы, independent review и LOCAL
Python542 PASS; remote CI/APK/PUBLISH377 пока OPEN.
[Проверки и измеренные ограничения](docs/releases/3.7.7/README_RU.md).
Последний опубликованный выпуск376 сохраняется. [Checkpoint выпуска](docs/tasks/2026-12-08-release-closeout-376.md)
и [решение/реализация](docs/tasks/2026-12-08-update-ancs-376.md).
Docs commits после runtime не меняют проверенные APK. Историческая default-ветка
не является источником текущей сборки. [Предыдущий выпуск375](docs/releases/3.7.5/README_RU.md)
и его отрицательный FIELD сохранены.

## Состав проекта

| Область | Назначение / границы |
|---|---|
| Natro | Настройки, интерфейс основного экрана, HUD/приборка, медиа, уведомления, диагностика и обновления |
| Мод Навигатора | Отдельные карты и передача навигационных данных; версия нашего мода проверяется отдельно от базовой 30.3.0 |
| Музыка | Автозапуск, возобновление после Алисы и диагностика офлайн-переходов; сборка 3.5.7 не доказывает закрытие прежних полевых ошибок Музыки |
| iPhone / ANCS / Helper | Уведомления и состояние телефона; диагностика 3.6.2 и исправления 3.6.0 требуют аппаратной приёмки; системные причины обрывов остаются открытыми |
| Файлы | Локальная память/USB, встроенный файловый менеджер, Яндекс Диск, «Недавние» |
| Умный дом | Прямой Home Assistant, MQTT, Sprut.hub и локальные сценарии |
| Резервное копирование | [Контракт хранения и восстановления](docs/backup/FULL_BACKUP_CONTRACT_RU.md); статический контроль не равен проверке восстановления на машине |
| Исследования автомобиля | [База знаний Geely](GEELY_KX11_KNOWLEDGE_RU.md); неизвестные команды круиза/лимитера не считаются реализованными |

## Документация и требования

- [Порядок выборочного чтения и модули](docs/requirements/README_RU.md) — начать здесь; полное чтение истории не требуется.
- [Порядок обновления требований и описания](docs/requirements/UPDATING_RU.md) — какие записи менять вместе и как сохранять историю.
- [Действующие уточнения и карта статусов](docs/CURRENT_REQUIREMENTS_RU.md) — входная точка перед изменениями.
- [Полный реестр требований](PROJECT_REQUIREMENTS_RU.md) — исходные формулировки, критерии и история; постоянные правила REL-001…017 сохраняются.
- [Архивный индекс 497 ID на момент первой ревизии](docs/REQUIREMENT_INDEX_2026_11_24.csv) — исходный снимок; текущие уточнения искать инструментом по всему реестру.
- [Ревизия документации](docs/DOCUMENTATION_REVIEW_2026_11_24_RU.md) — найденные противоречия, принятые исправления и ограничения проверки.
- [Исследования](docs/RESEARCH_INDEX_RU.md), [история прежнего README](README_HISTORY_RU.md), [первоначальное ТЗ](FORK_SPEC_RU.md).

## Настройка интеграций

[Home Assistant / MQTT](HA_MQTT_SETUP_RU.md), [Sprut.hub](SPRUTHUB_SETUP_RU.md), [сценарии и Android Intent](INTENT_SCENARIOS_RU.md). Инструкции отдельных интеграций не заменяют текущие требования к выпуску, разрешениям и совместимости приложений.

## Разработка и проверка

Прочитать [AGENTS.md](AGENTS.md) и относящиеся к изменению требования. Для сборки использовать закреплённые исходники и явную пару versionName/versionCode; не принимать исторический Gradle default за номер текущего выпуска. Подпись, пакеты и данные пользователя сохраняются. Собственные исходники и доказательства выпуска публикуются; приватные ключи и исходные пользовательские журналы — нет.

SOURCE означает наличие реализации, TEST — выполненные проверки, APK — проверенные установочные файлы, PUBLISH — проверенную публикацию, FIELD — результат на автомобиле. Эти состояния не заменяют друг друга. Ревизия 24.11.2026 меняет только документацию и не выпускает новый APK.
