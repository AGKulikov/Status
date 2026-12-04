# Приёмка Natro / Navigator 3.6.8 и Music 6

**SOURCE / TEST / APK / PUBLISH — PASS; FIELD — OPEN.**
Профильные тесты ниже не прибавляются к counts полного CI. Новых канонических требований и отмен нет.

## Точный источник и gates

Runtime `65e3ae295b64d71b643b90bee38c237d8ae2d8f7`,
tree `342fb90c8bd5fd2e6b45b8463f4058c588b6dddb`, `release/natro-3.6.8`.
Orchestration `c3bcc3908049eaeea8e73aeedfed39c5a2b063ea`.
[CI 47347898501](https://github.com/AGKulikov/Status/actions/runs/47347898501):
**SUCCESS:2743 Android /374 Python,0failures/errors/skipped.** Три Actions
архива SHA/CRC проверены;525 XML suites/testcase пересчитаны независимо.
[CI](ci-verification.json), [независимая сверка](ci-secondary-verification.json),
[первый отрицательный прогон](ci-attempts/47345450611.json).

| Gate | Подтверждено в этом snapshot | Осталось |
|---|---|---|
| SOURCE | Точный frozen source; профильный и независимый review; requirements 24/449; scope ниже | Нет SOURCE-blocker |
| TEST | Профильные production replay/JUnit и проверки инструментария; defaults/core и mapping; inventory 101, settings audit | Общий CI и независимый разбор PASS |
| APK | Конкретные bytes/SHA; single stable signer/API28/v2/v3/zipalign16KiB, exact CI payload/native restoration/install-over metadata и handoff recreation PASS | Физическая установка — FIELD |
| PUBLISH | Run47351398487 SUCCESS, два тега на runtime65e3ae29, Natro/latest и отдельный Music6; все три anonymous updater/APK readback PASS | Физическая установка — FIELD |
| FIELD | Пользователь подтвердил видимые карты на обоих экранах в последнем 3.6.7 | Физическая проверка нового комплекта; критерии ниже |

## Реализованные требования и проверенные границы

| Область / ID | SOURCE и targeted TEST | FIELD / остаток |
|---|---|---|
| ANCS-001/002/003/005/006/012–015; NOTIF-001–009; GATE-061/096 | Неизменённое имя после load/успешной записи обходит общий monitor; first/changed/failed-save semantics сохранены. Catalog snapshot/stat вне monitor. Optional C5 subscribe уступает ожидающему ANCS DS. Name replay 1, C5 replay 4 и прежние recovery 16 PASS; actual-store15/adapter5 прошли в полном Android CI. | Внутренние 8.366 с до DS и весь popup 10.833 с не объявлены устранёнными. Sole owner, ATT serialization, watchdog, teardown, FIFO/hold/layout прежние. |
| NATRO-031; DIAG-003/004/009 | При изменении/готовности default network можно отозвать только ещё выполняющийся DNS до OPEN. Поздний VALIDATED сигнал повторяет проверку; один дополнительный зависший resolver во всём процессе, owner/generation fencing и cleanup. 41 local tests PASS; actual-controller4/4 прошли в полном Android CI. | Внешняя причина DNS 20.046 с неизвестна; cancel не прерывает гарантированно системный resolver. Dns.SYSTEM/TLS, backoff, live socket и отсутствие replay команд сохранены. Slash auth guard/encoding/лимиты не изменены: причина relay rejection OPEN. |
| NAV-019/020/021; NATRO-030; DIAG; GATE-087/100/107 | Явные readiness evidence вместо ложного общего not_ready; zero optional counter не доказывает невидимость. PixelCopy sample содержит nonzero/max alpha и статус unverified с absence_inference=unsupported. Bounded sampling/opt-in, геометрия и white-frame policy сохранены. | Карты в 3.6.7 физически видны по USER. Точная причина расхождения PixelCopy/GPU/surface/downscale не установлена; отсутствие карты и восстановление пикселей не заявляются. |
| CARD-017/018/019/020/026; MAP-033/054; GATE-058/060 | Удалён лишний optional MapLoaded-count gate handoff. Configured/attached/enabled и текущие route/identity/freshness/image-loaded/viewport guards обязательны. SOURCE_HIDDEN получает finite producer reasons; numeric version gate не возвращён. Совместно MAP/CARD: 15 portable replay + 7 parser/gate JUnit PASS. | Нужен активный маршрут и текущий знак отдельно на HUD/приборке; main fallback и независимый handoff сохранены. Последний no-route запуск не проверял синюю табличку. Причина старых SOURCE_HIDDEN интервалов 3.6.6 не восстановлена. |
| NAV-004/005/011/014; DIAG-007; GATE-007/021 | Startup review завершён; доказанного лишнего локального ожидания не найдено. Прежние native phase hooks/ABI gates сохранены, providers/native bodies/launch policy не менялись. | Vendor cold start порядка 14–15 с и 30-минутная стабильность OPEN; ускорение не заявляется. Вложенные startup spans не суммируются. |
| MUSIC-BOOT-MOD-342; MUSIC-WAVE-DIAG; MUSIC-001/004/005/008/009 | Passive typed mode и QUEUE_APPLIED после успешного native commit; отдельные creation/applied evidence с PID/time/age. Generic/future/старые события не затирают результат. 12 host tests, native fixtures и byte-for-byte canonical restoration PASS; Android parser/export tests прошли в полном CI. | QUEUE_APPLIED — наблюдённая запись очереди, не audible online playback. Причина старого offline OPEN; PLAY/queue/restart policy не менялась. Для новых evidence нужен Natro 3.6.8 + Music 6. |
| REL-001–017; BASE-001/004/006; GATE-001–006; backup | Release tooling и negative tests; defaults 335–400→401, same/future/old/preservation checks; review трёх владельцев и inventory 101. Новых persistent roots/settings/default values/schema нет. | Полный CI/APK/PUBLISH PASS. Static inventory и migration replay не подтверждают полный archive/restore, установку с сохранением данных или power loss. |

## APK и публикация — PASS

| APK | versionCode | SHA256 / APK gate |
|---|---:|---|
| `Natro-3.6.8-signed.apk` | 208021401 | `f8499dde3c08e5196d784f1e540df3b0d266d48428d1aa688782f8c626376a74` |
| `Navigator-30.3.0-Natro-3.6.8-signed.apk` | 739564645 | `0ead073b18c8b8933f4eda763e21000213ff88923ee1724a59d9f19b803dc131` |
| `Yandex-Music-2026.10.2-Natro-6-signed.apk` | 24026527 | `096cae691184f40d1ac8826c9718bbbdfcfd5e39d66d3610c48da8f24c613519` |

Подтверждённый прежний single cert SHA256:
`6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`.
Подтверждены v2/v3, точный API28 и zipalign16KiB всех трёх APK.
Install-over targets: Natro/Nav 3.6.7, Music 5. Packaging baselines отдельные:
Navigator 3.5.8, Music 4. Music payload против 5 ограничен manifest/classes5/classes7;
classes6 совпал побайтно. Helper 71 и HUD Speed Bridge неизменны.

[Публикация47351398487](https://github.com/AGKulikov/Status/actions/runs/47351398487)
SUCCESS, orchestration `ec633dbc9b78e380c809a95e74b7c5ded2210aef`.
Natro/Nav release469254929 опубликован04.12.2026 в17:16:03МСК как stable/latest;
Music release469254550 — в17:15:14МСК без latest, с публичной проверкой до Natro.
Теги `natro-v3.6.8` и `natro-music-v6` указывают на runtime65e3ae295b64d71b643b90bee38c237d8ae2d8f7.
Три updater winners, metadata, bytes/SHA, package/version и подписи проверены
анонимным скачиванием. [Run/releases/tags](publication-run-verification.json),
[публичная проверка CI](publisher-readback-verification.json),
[повторное независимое скачивание](public-channel-verification.json),
[независимая проверка APK](apk-secondary-verification.json).

Отчёты APK: [Natro](release-report.json), [Navigator](navigator-release-report.json),
[Music](music-release-report.json), [сводка](verification-summary.json).

## FIELD OPEN

- ANCS: реальные APP_NAME/DS/popup задержки, C5 progress, reconnect и очередь под нагрузкой.
- Sprut: смена/поздняя validation сети при DNS, ONLINE и auth; slash guard остаётся открытым вопросом совместимости relay.
- NAV/CARD: cold boot отдельно; активный маршрут с двумя близкими манёврами, hiddenReason и current-image handoff на обоих экранах; физические пиксели отдельно от telemetry.
- Music: coldboot ZIP с creation/applied mode, PID/time и фактическим воспроизведением; причина offline остаётся OPEN.
- QNX/Алиса/кнопки не испытаны текущим экспортом; прежние gates не закрыты.
- Установка поверх прежнего комплекта, сохранение настроек/прав, полный backup/restore на KX11, power loss и длительная стабильность OPEN.

Основание: [общий план](../../tasks/2026-12-04-improvements-368.md),
[ANCS](../../tasks/2026-12-04-ancs-368.md), [ATT](../../tasks/2026-12-04-ancs-368-transport.md),
[Sprut](../../tasks/2026-12-04-sprut-368.md), [MAP/NAV/CARD](../../tasks/2026-12-04-map-nav-368.md),
[Music](../../tasks/2026-12-04-music-368.md), [release](../../tasks/2026-12-04-release-368.md),
[FIELD 3.6.7](../../diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_7_2026_12_04_RU.md),
[backup contract](../../backup/FULL_BACKUP_CONTRACT_RU.md).
