# Natro / Navigator 3.7.1 — проверка выпуска

06.12.2026: **SOURCE / TEST / APK / PUBLISH PASS; FIELD OPEN**. Обновляется пара Natro3.7.1/code208021404
и Navigator30.3.0 Natro3.7.1/code739564648. Music8, Helper71 и HUD Speed Bridge
не меняются. [Выпуск3.7.1](https://github.com/AGKulikov/Status/releases/tag/natro-v3.7.1)
опубликован06.12.2026 в18:11МСК; предыдущий [3.7.0](../3.7.0/README_RU.md) сохранён в истории.

Исходники опубликованы в `release/natro-3.7.1`:
commit `e2e830aafb97b7af17cec8dc6d91dfd7cca32296`,
tree `f103d9de2eca0b5b78d61d5e4f428bcc955102aa`.
Remote fetch подтвердил точное совпадение tree с проверенным локальным7709e2e.
[Матрица требований](../../tasks/2026-12-06-map-placement-fixes-371.md) ·
[Приёмка по областям](acceptance-summary.md) ·
[Изменения Natro](release-notes.md) · [Изменения Навигатора](navigator-release-notes.md).

## Что реализовано

- Primary maneuver root включён в полный auto/manual порядок слоёв. Selection и
  reservation используют одинаковый collision-body; прозрачные поля не занимают
  лишнее место. Native fallback проходит общий placement.
- Отдельные displayed/pending reservations и current-owner/identity/epoch/age
  проверки не позволяют позднему upload показать прежний слот. Невалидный показ
  снимается сразу, актуальная замена появляется в общем проходе.
- Общий layout с coalescing200мс гарантирует последний проход без рекурсии.
  Камеры, финиш, native события и retained live footprints учитываются до primary
  и alternatives. Невидимая камера не создаёт blocker; геоточки сохраняются.
- Composition IPC bit17/message23 передаёт независимые области HUD/приборки,
  generation/revision/размеры и clip/fade. Stable future mandatory metrics guard
  предотвращает смену занятого места при handoff. Пользовательский layout прежний.
- Planned bounds валидного мигающего ограничения скорости, активных указателей
  поворота и tyre warning защищены в off-фазе; изображения продолжают мигать.
  Не участвуют только действительно неотрисовываемые состояния. Dim inactive
  standalone arrow и непрозрачные speed-limit circle/ring остаются защищены.
- После initial exact primary binding синяя карточка получает newest complete
  native command независимо от viewport назначения. Native clock/serial,
  identity/owner/epoch не позволяют старому источнику откатить данные. Initial
  binding требует primary pixel proof; приблизительных стрелок и новой нижней
  левой карточки нет.
- Ordinary/live handoff светофора требует готовой актуальной замены. MAP-040
  сохраняется: валидный светофор не удаляется только из-за коллизии. Предпочтение
  видимой отдельной ветки альтернативы100м и геоточки камер/курсора/финиша прежние.
- Sprut late retired события остаются в истории без замены current state нового
  соединения. Source owner применяется к transport/auth/snapshot/cache/WARN emit.
  Старый scope после opt-out блокируется, свежие same-client события после opt-in
  разрешены. RPC/TLS/crypto/DNS/retry/управляющие команды не меняются.
- Backup compatibility ceiling расширен до404. Прежние defaults, materialize,
  explicit/effective/unknown значения и namespaces сохраняются; новых persistent
  roots, настроек и форматов нет.

## SOURCE и TEST

[CI47663166309, attempt1](https://github.com/AGKulikov/Status/actions/runs/47663166309)
SUCCESS на указанном source tree. Оркестрация:
`6a6a6fffab240366a674cd33bc40d1799b4d6cd1`, tree
`8c129bed4cdcb005e36051b6ddb4f25a07e2ce46`.

| Проверка | Результат |
|---|---|
| Android | 2816 tests, 532 XML;0 failures/errors/skips |
| Python | 452 tests;0 failures/errors/skips |
| CI unsigned pair | 11 фактических DEX проверок composition IPC PASS |
| Независимый просмотр CI artifacts | Source/tree, artifact hashes, test counts и unsigned payload проверены |

[Отчёт CI](independent-ci-artifact-review.json) и
[сводка подписанной пары](verification-summary.json) сохраняют точные значения.
Focused наборы входят в общие или пересекаются с ними и не складываются.
Synthetic actual-method replays проверяют алгоритмы/ownership, но не GPU.

История неудачных проверок сохранена: промежуточный Android2809 имел одну старую
source assertion; первый полный Python443 на локальном ea31114 получил1error
из-за устаревшей CausalDiagnostics fixture в `test_journal_async`. Заглушка
согласована с boolean `journalEvent`/`observationScopeCurrent`, assertions не
ослаблены; targeted9/9 и последующий полный452 PASS. Production app/navigator
после этой поправки не менялись. Эти прежние результаты не выдаются за финальный CI.

Native verifier на pinned Navigator3.7.0 подтвердил32 declarations, включая
Map.add/removeCameraListener(WeakReference) и callback готовности изображения.
Actual-method replay отдельно проверяет exact wrapper lifecycle и stale callback.

## Подписанные APK

| Файл | versionCode | Размер, bytes | SHA256 |
|---|---:|---:|---|
| Natro-3.7.1-signed.apk | 208021404 | 30665458 | `8813a8824c308c934ec19968151fa78cb0548e34b61dcf1f720cc4349a0eee4e` |
| Navigator-30.3.0-Natro-3.7.1-signed.apk | 739564648 | 156456554 | `52d9be3f428bf813d0dad36017c1b8e0c8480a16fe995cceb3fa29b5b9b01409` |

[Независимая проверка APK](independent-apk-verification.json): один прежний signer,
v2/v3, exactAPI28 и zipalign16KiB PASS. Сертификат SHA256:
`6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`.
Пакеты Natro `ru.natro.statuswidget` и Navigator `ru.yandex.yandexnavi` прежние;
SDK/permissions и install-over metadata сверены с предыдущими3.7.0.
[Отдельная проверка labels](independent-apk-label-verification.json) подтвердила
все88 Natro и102 Navigator строки без изменений; default Natro и Yandex Navi.
1519 Natro и17227 Navigator CI payload entries неизменны после подписи.
В Navigator относительно previous370 изменены только manifest и classes19.dex;
native startup boundary сохранён. Фактическая подписанная пара прошла11 DEX
проверок bit17/message23 и соответствующих producer/consumer callpaths.

Navigator packaging baseline3.5.8 отделён от previous signed3.7.0. Previous hashes:
Natro `f2e1c25bc819aa73a56eac366473fd2695d40f57040868b7a5805b2219b06d2d`,
Navigator `4a78c13a864b212c0c1befa1a9ed4077b90390bee674f5e0e17afd552a2135ae`.
Обновлять следует обе программы; прежний Navigator не обеспечивает новый IPC.
Поле `navigatorPairRequired=false` в опубликованном legacy `release-report.json`
является default standalone signing report; runtime и updater его не используют.
Оно не доказывает совместимость старого Navigator с новыми возможностями3.7.1.
Неизменяемые release assets сохранены; фактическая pair compatibility проверена
по DEX и capability17. Физическая установка поверх предыдущего комплекта отдельно FIELD.

## Публикация и FIELD

Publisher commit `eb7b36b4612d3ebb711eae22442b3e2c3cf6e934`, tree
`e9e641a5098fa6a50194eee1e79a6da545f447d5`.
[Run47665010593](https://github.com/AGKulikov/Status/actions/runs/47665010593)
SUCCESS. [Анонимный public readback](publisher-public-channel-verification.json)
в18:11:24МСК подтвердил release471286271, draft=false/prerelease=false, source
e2e830aa, размеры/хэши обоих APK, прежний signer и API28/v2/v3. Updater выбрал
Natro3.7.1 среди45 и Navigator3.7.1 среди17 подходящих manifests; reports и
manifest hashes совпали. PUBLISH PASS. Проверки скачивания не являются установкой
на автомобиле.

[Повторный независимый анонимный download](independent-public-channel-verification.json)
в18:15:40МСК снова скачал оба APK и подтвердил exact hashes/sizes, package/version,
stable signer/API28/v2/v3, latest/source tag и updater45/17.

[Независимая инвентаризация public assets](independent-public-inventory-verification.json)
подтвердила14 файлов,13 записей SHA256SUMS и точные metadata подписанных inputs.
Source archive SHA256 `5744de696245e1de6bee2544f9d98a63d55087009268e53e8a544c51a8aaa795`,
50557515bytes: все4931 file blobs/modes совпали с tree f103d9d.

FIELD OPEN: установка и запуск на KX11, физическая геометрия HUD/приборки,
плотная развязка/разные масштабы, handoff и обновление метров до входа поворота
в viewport, запоздавшие uploads, длительная стабильность и полный
backup/power-loss/restore. Прежние отрицательные FIELD не отменены. Устранение
внутренней загрузки Navigator около17с и сетевых задержек Sprut/Music не заявляется.
