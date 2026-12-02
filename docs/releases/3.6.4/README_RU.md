# Natro и Navigator 3.6.4 — опубликованный выпуск

Natro3.6.4/code208021397; Navigator30.3.0 Natro3.6.4/code739564641.
Helper71 не меняется. Ветка `release/natro-3.6.4`.

## Точный источник и проверки

Runtime source `335cd96190a70e1024409325bf6bf5b9e571be57`, tree
`18408a98d392da9d14f2e724fc4db5e4331fc59e`.
Orchestration source `da1b47cabcf6e058073c0b55e9a11af2a1f9d627`.
[Сборка46814424178](https://github.com/AGKulikov/Status/actions/runs/46814424178)
завершена SUCCESS. Полный CI:2560 Android и345 Python проверок,
failures/errors/skipped=0. Счётчик Android дополнительно сверен по495 XML.
Локальные профильные проверки входят в общий состав и не прибавляются к нему.

| Этап | Состояние |
|---|---|
| SOURCE | PASS: точное опубликованное дерево, независимый review |
| TEST | PASS: полный Android/Python CI на указанном runtime |
| APK | PASS: прежний сертификат, v2/v3, API28, zipalign16KiB и install-over metadata3.6.3 |
| PUBLISH | PASS: release465849298, tag на runtime335cd961, анонимный latest/updater readback |
| FIELD | OPEN: физическая установка, табличка, карты и задержки на KX11 |

Packaging baseline Navigator — подписанная3.5.8 с SHA-256
`364e1cd52edf67cf1a735cc589ecfe54db80cccfd8f7a3858485ea489a1ad778`.
Реально предыдущая устанавливаемая пара —3.6.3: Natro208021396,
Navigator739564640. Проверка install-over должна относиться к этой паре,
а не подменяться сравнением с packaging baseline.

## Проверенные APK

| Файл | versionCode | SHA-256 |
|---|---:|---|
| Natro-3.6.4-signed.apk | 208021397 | `6b429b5882e22f232cc89615ae4d97fefab456e228200384e286b4b1cd1b3ed1` |
| Navigator-30.3.0-Natro-3.6.4-signed.apk | 739564641 | `df5dc252b62259a95cac4af6583fee9f93c6546da000aa5e703ecb540ef3b1be` |

Оба APK подписаны прежним сертификатом
`6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`.
Проверены один подписант, v2/v3, совместимость подписи с API28, zipalign16KiB,
пакеты и метаданные обновления поверх3.6.3. Физическая установка не выполнена.

Доказательства: [сводка](verification-summary.json), [Natro](release-report.json),
[Navigator](navigator-release-report.json), [подпись Natro](signature-verification.txt),
[подпись Navigator](navigator-signature-verification.txt).
Опубликованные update manifest: [Natro](natro-update.json),
[Navigator](navigator-update.json). Анонимная проверка подтвердила доступность
и выбор этой пары в публичном канале.

## Публикация и канал обновлений

[Публикация46815943486](https://github.com/AGKulikov/Status/actions/runs/46815943486)
завершена SUCCESS на orchestration commit
`28adedb42c311e36927a0e589b1d47442c9f017a`.
[Release465849298](https://github.com/AGKulikov/Status/releases/tag/natro-v3.6.4)
опубликован02.12.2026 в08:18:49МСК, draft=false/prerelease=false;
tag `natro-v3.6.4` указывает на runtime335cd961, а не на CI/docs commit.

[Public-channel verification](public-channel-verification.json),02.12.2026
08:19:29МСК: публичный latest и выбор updater совпадают с3.6.4.
Проверены38 допустимых manifest Natro и10 Navigator; победители — новая пара.
APK заново скачаны анонимно; размеры/SHA256, package/version, прежний сертификат,
API28 и v2/v3 совпали с проверенными файлами. Это подтверждение публикации,
не физическая установка на магнитолу.

## Изменения

Устранён запрет показа синей таблички по номеру версии Navigator: установленный
мод3.6.3/code739564640 ошибочно не проходил список, заканчивавшийся739564639.
Числовые ограничения удалены для установленного пакета и кадра команд.
Сохраняются проверки подписи, пакета, schema, routeEpoch, назначения,
структуры и фактического наличия оригинальных drawable.

ANCS получил детализацию пути NS→CP→DS, очередей и времён обработки.
SprutHub — точный смысл промежуточной авторизации, CPU/elapsed KDF и этапы
каталога. Navigator — ограниченный replay ранних событий, резерв стеков,
сохранение в operations и точное различение callback/producer sample/
физически видимой карты. Отказ диагностического sink не прерывает транспорт,
криптографию и обработку данных. Новая история/replay startup требует
Navigator3.6.4; совместимость самой таблички не зависит от номера релиза.

## Границы результата

Ускорение ANCS, холодного запуска Навигатора или SprutHub пока не подтверждено.
Внешние GATT22/133, ожидание Data Source, внутренний provider-timeout,
стоимость первого Argon2 и причина повторов remote parser остаются OPEN.
Правила recovery/pairing/teardown, launch retry, white-frame и live-map
сохраняются. FIELD GATE-058/060/061/096 и аппаратные проверки карт остаются
открытыми. Metadata install-over и подпись не равны реальной установке.

Collector позже20с, потеря log buffer, переполнение bounded journal queue
и disk failure не гарантируют доставку ранних событий. Полный backup/restore
на автомобиле не подтверждён статическим inventory.

## История проверок

Прежний локальный345-прогон выявил изменение архивного префикса реестра.
Историческая строка восстановлена, новое требование добавлено отдельным
уточнением; тест не ослаблялся. Префикс1 114 087байт снова совпадает побайтно.
Независимый локальный прогон02.12:336 тестов,1 failure/3 errors из-за
отсутствующих исторических workflow fixtures и4 skips без JSON dependency.
Это не успешный CI. Полный запуск46814424178 восстановил pinned fixtures
и зависимости, выполнил345 Python проверок без ошибок/пропусков.

[Полевые факты3.6.3](../../diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_3_2026_12_02_RU.md),
[состав и критерии](../../tasks/2026-12-02-ancs-nav-sprut-364.md),
[исправление таблички](../../tasks/2026-12-02-364-blue-card.md).


## Полевой результат02.12.2026

[Новый разбор](../../diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_4_2026_12_02_RU.md): FIELD PARTIAL. После установки ANCS не достиг READY до shutdown; два следующих coldboot успешны. Sprut восстанавливается после DNS; Navigator replay работает, но выявлен конфликт меток времени, физическая карта/карточка не подтверждена. Полные FIELD gates остаются OPEN; runtime и выпущенные APK не изменены.
