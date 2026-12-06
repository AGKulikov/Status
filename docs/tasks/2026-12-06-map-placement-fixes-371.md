# 3.7.1: размещение карт и актуальность навигационных данных

Технический checkpoint реализации от 06.12.2026. Ветка `release/natro-3.7.1`
создана от опубликованной базы `792fa54ab92eb2b9f4f1f9acbda991d52c9f69a9`.
Опубликованный комплект3.7.1 заменил3.7.0; состав:
Natro 3.7.1 / 208021404 и Navigator 30.3.0 Natro 3.7.1 / 739564648.
Music 8, Helper 71 и HUD Speed Bridge в этот выпуск не изменяются.

Текущий итог06.12: SOURCE/TEST/APK/PUBLISH PASS. Public commit
`e2e830aafb97b7af17cec8dc6d91dfd7cca32296`, tree
`f103d9de2eca0b5b78d61d5e4f428bcc955102aa`; CI47663166309:2816Android/452Python,
0failures/errors/skips. Publisher47665010593/анонимный readback PASS; FIELD OPEN.
[Матрица закрытия каждого scope](../releases/3.7.1/acceptance-summary.md).
Исторические промежуточные результаты ниже не являются текущим статусом.

## Область и обязательные требования

Перед работой проверены AGENTS, COMMON, CURRENT, маршрут требований и применимые
MAP/CARD/NAV/REL/BASE; requirements check: 24 модуля, 449 canonical rows PASS.
Расширение области включает исходные DIAG-001/003/004/009, NATRO-031 и действующий
[контракт резервной копии](../backup/FULL_BACKUP_CONTRACT_RU.md).
Новые canonical ID не создаются: выполняются существующие правила и их уточнения.

| Область | Требования и gates | Критерий |
|---|---|---|
| Полный порядок слоёв | MAP-017/020/034, CARD-026, GATE-019 | Primary maneuver root участвует в auto/manual порядке; пользовательские значения и диапазоны сохранены |
| Геометрия и загрузка primary | MAP-032/033/038/054/062, CARD-018/026, GATE-020/026/058 | Selection/reservation используют один body-footprint; native fallback проходит shared collision; displayed/pending slots разделены, upload не показывает устаревший слот |
| Видимость и обязательные объекты | MAP-037/038/040/051/063, GATE-019/026 | Непоказанная камера не блокирует место; точные точки камеры/курсора/финиша сохраняются; валидный светофор не удаляется из-за занятости |
| App composition и края карты | MAP-017/032/034, CARD-026, SETUI-004, CLIP | Реальные защищаемые области и clip/fade передаются в пикселях отдельной карты; текущие/future mandatory metrics и валидный мигающий speed limit не создают feedback; настройки и пользовательские позиции не меняются |
| Общий layout pass | MAP-032/038/063, GATE-026/063 | Единый порядок проекции/reservations, coalescing200мс с гарантированным deferred pass, отсутствие рекурсии; generation/размеры/revision и поздние callbacks проверяются |
| Нативные события/финиш | MAP-034/055/060/063/064, GATE-019/063/099 | Current-owner upload readiness предшествует показу/резервированию; известная native geometry участвует в общем pass без переноса геоточки |
| Route/live светофор | MAP-040/051/063, GATE-019/026 | Route fallback снимается только при актуальной готовой замене на данном экране; ещё показанные live footprints защищены до primary layout |
| Свежесть основного манёвра | CARD-011/017/018/019/020/026, MAP-033/054, GATE-058/060 | Native данные обновляются независимо от viewport назначения; source age/identity/owner/epoch и newest complete command не позволяют откат к старой подсказке |
| Альтернативы | MAP-055/060/062/066/067/070/071, GATE-063/099/109 | Видимая отдельная ветка и предпочтение100м сохранены; optional callout уступает обязательным объектам, валидная линия остаётся |
| Sprut diagnostic snapshot | NATRO-031, DIAG-001/003/004/009, REL-008/011/014 | Late retired событие остаётся в bounded history, не перезаписывая current state нового owner; RPC/TLS/crypto/DNS/retry/команды не меняются |
| Миграция/выпуск | REL-001…011/013…017, BASE-004/006, SETUI-004 | Stable signer/install-over, exact source tree и capabilities пары;335…403→404/same404/reject334,405/schema mismatch, прежние defaults/explicit/unknown значения |

Дополнительная нижняя левая карточка не вводится. Штатные ресурсы и стрелки,
раздельность HUD/приборки, route identity и пользовательская компоновка сохраняются.
Задержка native startup, скорость на автомобиле и общая FIELD-приёмка не выводятся
из локальной компиляции или synthetic replay.

## История реализации и промежуточных доказательств

Primary root включён в порядок слоёв. Общий проход объединяет камеры, финиш,
нативные события, fixed pins, retained live footprints, primary/lanes, live lights
и optional alternatives. Callback загрузки переводит ресурс в ready, а текущие
identity/epoch/age/projection/slot перепроверяются до показа. Неактуальная primary
подсказка снимается немедленно без ожидания отложенного layout.

Composition IPC использует capability bit17/message23 и generation/revision/W/H.
Отправляются owned immutable copies, changed-only с coalescing80мс. Используются
консервативные rectangles (максимум64 с объединением overflow), реальные clip/fade
и стабильный future mandatory metrics guard. Собственные maneuver details не
блокируют их замену; BACKDROP исключает область карты. Это runtime RAM, без новых
сохраняемых настроек. Speed-limit/turn-signal/tyre blink guards прошли final review.

Свежесть берётся из native command timestamp, а не времени повторной упаковки
snapshot. Первое exact binding остаётся зависимым от primary pixel proof, поскольку
native API не предоставляет route-id. После binding выбор полной команды учитывает
время/serial и не откатывается из-за позднего старого источника.

| Проверка | Промежуточный результат |
|---|---|
| Общий Python набор | 431 PASS, 0 failures/errors/skips; до последних focused исправлений, нужен итоговый прогон |
| Общий Android набор | 2809 tests, 1 failure старой source assertion NavigationHudV2ContractTest; её согласование с текущим контрактом и повтор в работе |
| BackupDefaultsMigration | 68/68 PASS, включая69 source versions335…403→404; same404 и отказ неподдержанных/несовпадающих схем без мутации |
| Scheduler/ownership | 10 actual-method/callback replays PASS: deadline, deferred last frame, reentrancy, forced/cancelled pass, generation/size/revision, early mask, upload ownership |
| Подготовка первого Surface buffer | 6 PASS: прежние appearance/invalid/disabled guards и восстановление early composition после создания native window |
| App composition | 4 PASS, включая byte-identical before/hide/show mask; отдельные visibility recovery7/cold lease5 PASS |
| Primary и freshness | Focused geometry/loading/identity/own-age и17 freshness/command/texture checks PASS; проверки частично пересекаются с общими наборами |
| Release preparation | 24 unit checks PASS; стабильная подпись, pinned baselines, YAML/shell и идентичность version371 проверены подготовительными инструментами |
| Статические контракты | Backup inventory101, settings48/253/3017, requirements24/449 PASS на проверенном промежуточном дереве |

Эти числа не суммируются: наборы пересекаются. Doubles воспроизводят алгоритмы
и ownership, не GPU/MapKit pixels. SOURCE реализован и frozen; Sprut и F5 прошли независимый
review и focused TEST. Итоговый commit/tree и полный TEST ещё ожидаются.

## Версии, данные и выпуск

Navigator packaging baseline3.5.8 отделён от previous signed3.7.0 для install-over.
Миграция меняет только compatibility ceiling404; materialize, ключи, типы,
effective/explicit/unknown значения, namespaces и прежние тесты сохраняются.
Новых persistent owners/roots/adapters не добавляется; fingerprints обновляются
только после final diff review. Статический inventory не закрывает физический restore.

До выдачи требуются полный прогон exact tree, package/version/label/capabilities,
один прежний signer, v2/v3/exactAPI28/zipalign, payload/native restoration,
совместимость реально выдаваемой пары и независимый public readback.
Пока APK/PUBLISH OPEN. FIELD включает разные масштабы HUD/приборки, плотную развязку,
handoff/обновление метров, опоздавшие uploads, длительную стабильность и установку
поверх предыдущей пары. Физический backup/power-loss/restore остаётся OPEN.

[Технический протокол кандидата](../releases/3.7.1/README_RU.md).

Дополнительная проверка native API: `tools/verify_route_event_api.py` подтвердил
32 declarations в публичном Navigator3.7.0, SHA256
`4a78c13a864b212c0c1befa1a9ed4077b90390bee674f5e0e17afd552a2135ae`.
Map.add/removeCameraListener принимают WeakReference; renderer сохраняет proxy
и точный wrapper до detach. Новый synthetic replay actual bind/stop требует
именно этот ABI и проверяет stale owner/late callback, scheduler теперь10 PASS.
Это дополняет проверку фактических declarations, а не заменяет её JVM stub.

## Sprut: завершённый source review и целевые тесты

SOURCE реализован и независимо пересмотрен; focused TEST50/50 PASS, без пропусков.
Auth/snapshot/cache и оба WARN future-sinks захватывают source owner при регистрации
и применяют его при фактическом emit. Late retired события остаются в истории,
не заменяя текущую сводку нового соединения. RPC/TLS/crypto/DNS/retry и команды
не меняются. Diagnostic lease хранит только identity и переживает opt-out; сообщения
и история очищаются. Старый in-flight scope блокируется до observer и при journal
admission, свежий emit того же живого клиента после opt-in снова разрешён.

Проверены Causal11, Ownership5, Auth8, Contract6, DNS3, Phase4, Socket2, Trace11.
Набор50 пересекается с общими прогонами и не прибавляется к прежним431 Python.
Изменения DiagnosticJournal ограничены admission guards; storage review сохраняет
прежние roots/форматы/defaults/restore и требует итогового inventory exact tree.
Общий final TEST, APK/PUBLISH/FIELD и runtime commit/tree ещё OPEN.

На этапе подготовки: SOURCE implemented/frozen, READY_FOR_COMMIT.
Окончательные commit/tree и полный TEST пока не зафиксированы.

## SOURCE freeze перед фиксацией commit

Реализация и независимый review завершены; SOURCE implemented/frozen, commit/tree
ещё не присвоены. F5:17 targeted checks PASS, включая actual draw replay. Валидный
speed limit, активные paired/left/right turn signals и tyre BLINK_OFF сохраняют
planned bounds во время выключенной фазы; сами изображения продолжают мигать.
Препятствий не создают только действительно неотрисовываемые состояния.
Inactive standalone arrow с dim alpha65 и непрозрачные circle/ring speed-limit
защищаются независимо от text alpha. Pre/post-handoff
mandatory metrics используют стабильный future guard, а не только текущие pixels;
пользовательские позиции/видимость не меняются. Root geometry4 PASS подтверждает
empty mask и согласование clipping/fade/rounding. GPU/physical FIELD этим не закрыт.

Sprut50/50 и peer review PASS; native API verifier32 declarations PASS на pinned
Navigator, включая WeakReference camera listener ABI. Наборы пересекаются с
прежними прогонами и не складываются в итоговый счётчик. Final full TEST и exact
commit/tree ещё ожидаются; APK/PUBLISH/FIELD OPEN.


## Итог SOURCE / TEST / APK / PUBLISH — 06.12.2026

Источник и требования выше сохранены без новых canonical ID.
[Протокол](../releases/3.7.1/README_RU.md),
[пообластная матрица](../releases/3.7.1/acceptance-summary.md),
[CI review](../releases/3.7.1/independent-ci-artifact-review.json) и
[прямые APK checks](../releases/3.7.1/independent-apk-verification.json)
заменяют только подготовительные OPEN для SOURCE/TEST/APK/PUBLISH данной3.7.1.

Public source e2e830aa/tree f103d9d совпадает с проверенным local7709e2e.
CI47663166309 SUCCESS: Android2816/532XML и Python452,0failures/errors/skips.
Предшествовавший Python443/1error из stale journal fixture сохранён в протоколе;
исправление не ослабило assertions и не меняло production app/navigator.
Signed Natro8813a882…eee4e и Navigator52d9be3f…01409 проверены независимыми
инструментами: stable signer/API28/v2/v3/zipalign, package/version/SDK/permissions,
CI payload, native boundary и11 actual DEX composition checks PASS.

Publisher47665010593 SUCCESS; [анонимный readback](../releases/3.7.1/publisher-public-channel-verification.json)
подтвердил latest/updater, обе APK/подписи/hashes. PUBLISH PASS. Физическая геометрия, handoff/native
метры, стабильность, установка и full backup/restore остаются FIELD OPEN.
