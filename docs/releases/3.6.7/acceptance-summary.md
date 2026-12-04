# Приёмка 3.6.7 и Music 5 перед публикацией

## Дополнение 04.12.2026 — публикация подтверждена

Исторический prepublication snapshot ниже восстановлен без переписывания из
CI commit `692bcce96524f48d2924be4935ef0c76c36e5d3f`. Его PUBLISH OPEN описывает
состояние до запуска publisher; актуальный **PUBLISH — PASS**.
[Publisher47284084282](https://github.com/AGKulikov/Status/actions/runs/47284084282)
SUCCESS. Music5 release468788619 опубликован04.12.2026 09:50:49МСК без latest;
Natro3.6.7 release468788939 —09:51:45МСК, stable/latest. Оба тега указывают на
runtime `ced67fdbabbcc69edd5280485fd8835ce5b16ca1`.

[API подтверждение](publication-run-verification.json) и новый независимый
[анонимный byte-readback](publication-verification.json): три updater winners,
manifest/report/APK SHA, package/version, single stable signer, exact API28 и v2/v3
проверены повторным скачиванием. Прежние SOURCE/TEST/APK reports и отрицательный
CI1 сохранены. FIELD установки/restore и функциональной приёмки не закрывается
этим readback; новые полевые выводы находятся в
[разборе3.6.7](../../diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_7_2026_12_04_RU.md).

## Исторический протокол до публикации

**SOURCE / TEST / APK — PASS. PUBLISH — OPEN. FIELD — OPEN.**
Source `ced67fdbabbcc69edd5280485fd8835ce5b16ca1`,
tree `aa84a7b8fcaefb102074aaafd5c3ccddfe80f8b3`.
Build orchestration `c569ed3803c4b81c04fbc08a32b8793ea262fe35`,
tree `5c8b39376c9aba587a3fc35e9aecc65a6c2492dc`.
[CI2 47280856374](https://github.com/AGKulikov/Status/actions/runs/47280856374) SUCCESS:
2716 Android + 364 Python, failures/errors/skipped=0. Независимая проверка:
три artifact SHA/CRC, 521 XML, 23 изменённых Android suites и Python receipt PASS.

SOURCE означает реализацию и review данного изменения, TEST — выполненные
автоматические проверки, APK — конкретные подписанные bytes. Они не закрывают
FIELD-части перечисленных требований. Новых канонических ID и отмен требований
нет. Локальные тесты не прибавляются к CI counts; приведённые ниже suites входят
в общий CI и также не являются дополнительными тестами.

## Требования и доказательства

| Область / ID общего плана и профильных gates | SOURCE | TEST | APK | FIELD / границы |
|---|---|---|---|---|
| ANCS-001/002/003/006/012–015; NOTIF-001–009; DIAG; GATE-061/096 | PASS: read/decode вне общего monitor, owner/revision/file/custom-generation validation; first persistence/known name сохранены. Сопутствующий ANCS-005 path прежний. | PASS: actual PhoneAppIconStoreConcurrencyTest 10, PhoneIconOverridesSelectionTest 4; blocked decoder, concurrent replacement/reset, failure/fallback и остальные transport/notification suites в полном CI. | PASS: exact-source Natro, прежние package/signer и install-over metadata. | OPEN: APP_NAME/late icon и фактические задержки на KX11. Вся пауза 582 ms не объявляется устранённой; transport 8 s, sole owner, teardown, FIFO/TTL/показ прежние. |
| NATRO-031; DIAG-003/004/009; backup; REL-002/007/008/011/014 | PASS: ONLINE до cache, bounded writer/session/revision, AtomicFile admission, freeze/drain/seal/abort; opt-in network observer до 120 s/24 records. | PASS: actual ControllerPersistence 3 и Store 5; Persistence 9, Snapshot 1, NetworkDiagnostics 6, NetworkObservation 8, PhaseTrace 4 и прежние contracts. Проверены stale/failed writes, clear/drain/restore, legacy owner и generation fencing. | PASS: Natro exact source/payload, release inventory и backup checks. | OPEN: время ONLINE/reconnect и восстановление на KX11. Resolver/TLS/crypto, 45 s и 24 повтора прежние; DNS/auth не объявлены исправленными. |
| NAV-004/005/011/019/020/021; NATRO-030; DIAG-007; NAV-014 boundary; GATE-007/021/087/100/107 | PASS: три inclusive first-main-call spans, as-of sampling, strict 3.6.7 и legacy 3.6.3–3.6.6; лимиты 12/36 KiB, 20 s, 5 stacks, milestones/provider drops сохранены. | PASS: actual Hooks 2, Lifecycle 3, PhaseTimings 3, ReplayIntegration 1; Clock 3, MilestoneBudget 5, Spans 5 и прежние decoder/privacy suites. Профильные native return/throw/failing-hook и negative ABI/metadata проверки также PASS. | PASS: Nav manifest/classes4/8/15/19; 3 pinned native boundaries, canonical restoration и signed payload verification. Baseline 3.5.8 отделён от install-over 3.6.6. | OPEN: новые application/native/UI durations, cold launch и карта на KX11. Runtime.init — весь overload; интервалы могут пересекаться. Нет provider/MapKit reorder или доказанного ускорения/пикселей. |
| CARD-017/018/020/026; MAP-033/054; GATE-058/060 | PASS: bounded layout presence/enabled/traversal, lifecycle/editor/age; 9 slots, min 2 s / heartbeat 30 s, opt-in/fail-open. Renderer/geometry/style/handoff прежние. | PASS: actual InstrumentManeuverLayoutDiagnostics 6 и ManeuverCardLayoutJournal 2; LayoutState 8 и Diagnostics 6. CI1 fixture isolation исправлена без production change; opt-in/rate/1000 suppressed/heartbeat assertions сохранены. | PASS: exact-source Natro; изменений render behavior в исправлении CI нет. | OPEN: CARD в активном cluster layout, physical display и same-identity handoff. Dispatch/COMPLETE не означают renderer completion или pixels. |
| MUSIC-BOOT-MOD-342 / MUSIC-WAVE-DIAG; MUSIC-001/004/005/008/009 | PASS: passive availability/result и race/fallback events, старые 3 hooks; 20 events/s, фиксированные categories, no raw IDs/errors. | PASS: actual NativeWaveDiagnostics 7 и MusicWaveExport 3; Python/native replay, ABI negative и canonical restoration checks. Старые hooks воспроизведены до exact Music4 classes.dex. | PASS: Music5/code24026526 поверх Music4; изменены только manifest/classes5/6/7, classes.dex и 4723 остальных payload entries прежние; native restoration и bridge ABI verified. | OPEN: native branch/result и реальное воспроизведение. Completion/VALIDATED/PLAYING не доказывают online; PLAY/queue/reconnect не изменены. |
| REL-001–017; BASE-004/006 (release также BASE-001); GATE-001–006; backup | PASS: defaults400, review 5 storage owners/101-owner inventory, 3-APK release contract; roots/settings/schema/inclusion прежние. | PASS: полный exact-source CI, BackupDefaultsMigrationTest 64, defaults 335–399→400 и boundary/preservation cases; requirements 24/449, editor 48/253/3017, inventory/mapping checks. | PASS: все 3 APK — stable cert/one signer/API28/v2/v3/zipalign16KiB/payload/native/install-over/handoff. Публичная доставка ещё не подтверждена. | OPEN: установка поверх прежних версий с сохранением данных, KX11, полный archive/restore и power loss. Static review не сертифицирует full backup. |

Доказательства: [полный CI](ci-verification.json),
[независимая перепроверка и 23 suites](ci-secondary-verification.json),
[source review](source-review.json), [сводка](verification-summary.json),
[отчёт Natro](release-report.json), [Nav](navigator-release-report.json),
[Music](music-release-report.json). Профильные counts входят в 2716, не суммируются
поверх него. Типы локальных native проверок описаны в checkpoints.

## История CI

| Попытка | Source / orchestration | Результат |
|---|---|---|
| [CI1 47279118983](ci-attempts/47279118983.json) | `52b90f43dabba14e74a2d8c2bf8375f0014a4e8b` / `4345e1389d609882c0dcfe95924e39ac3ec9e285` | FAIL: 2716 Android / 1 failure, ManeuverCardLayoutJournalTest:67, expected 1 / actual 0. Отрицательное доказательство сохранено. |
| [CI2 47280856374](https://github.com/AGKulikov/Status/actions/runs/47280856374) | `ced67fdbabbcc69edd5280485fd8835ce5b16ca1` / `c569ed3803c4b81c04fbc08a32b8793ea262fe35` | SUCCESS: 2716 Android / 364 Python, failures/errors/skipped=0; 521 XML. |

Причина CI1 установлена review fixture и gate: Robolectric сбрасывал часы,
static gate сохранял slot8, одинаковые +60 s setup давали age0 и корректное
подавление следующей записи. Test-only фикс сбрасывает четыре поля только slot8
под прежним monitor; остальные восемь слотов и production не менялись. Assertions
на opt-in, 1001 вызов, одно событие, suppressed=1000, 30 s heartbeat и metadata
сохранены. Независимый review и повторный полный CI2 PASS. Первая попытка
не объявляется успешной задним числом.

## APK PASS и PUBLISH OPEN

Подписаны три файла с одинаковым стабильным сертификатом
`6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`:

| Файл | versionCode | SHA256 |
|---|---:|---|
| `Natro-3.6.7-signed.apk` | 208021400 | `bf5b2f265d790ff6e69d0eaa48e64663c61ac3316be81f0b2ab33a4a31433074` |
| `Navigator-30.3.0-Natro-3.6.7-signed.apk` | 739564644 | `ce66fbcc0574bfc120dd750f01f327562b2b9458cc68f7cf630c1efd4670463a` |
| `Yandex-Music-2026.10.2-Natro-5-signed.apk` | 24026526 | `949a7895a18299fc3771b21c3579b9a2368b986b7ba27511279a3c8380776fe8` |

API28, v2/v3, один signer, zipalign16KiB и signature-only reconstruction PASS.
Install-over metadata: Natro/Nav 3.6.6, Music 4; Navigator packaging baseline 3.5.8
отдельный. Это не физическая установка. Helper71/HUD Speed Bridge неизменны.

| PUBLISH-критерий | Статус |
|---|---|
| Publication run/commit и SUCCESS | OPEN — запуск ещё не выполнен |
| Release IDs/время МСК, tags `natro-v3.6.7` и `natro-music-v5` на окончательный runtime | OPEN |
| Music5 без latest, публичный byte-readback перед Natro/Nav latest | OPEN |
| Updater scan всех 3 приложений и анонимные bytes/SHA/package/version/cert/API28/v2/v3 | OPEN |

## FIELD OPEN

- ANCS: фактические APP_NAME/late-icon задержки, reconnect и сохранённые правила
  транспорта/показа под реальной нагрузкой.
- Sprut: время ONLINE, сетевые переходы, cache/backup при disconnect, смене session,
  clear/restore и write failure; DNS/auth причину устанавливать отдельно.
- NAV: cold boot с модом 3.6.7, три интервальных замера и milestones; готовность
  и физическая видимость карты. Вложенные времена не суммировать.
- CARD: активный пользовательский маршрут, текущий cluster layout и обход;
  parser/resource/draw, same-identity handoff и физический экран проверять раздельно.
- Music: Natro 3.6.7 + Music5, availability/result/race вместе с реальным
  воспроизведением; отсутствие online evidence не подменяет установленную offline cause.
- Общая приёмка: установка поверх прежних APK с сохранением данных,
  полный backup/restore на KX11 и прерывание питания.

Основание: [общий план](../../tasks/2026-12-04-improvements-367.md),
[ANCS](../../tasks/2026-12-04-367-ancs.md), [Sprut](../../tasks/2026-12-04-367-sprut.md),
[NAV](../../tasks/2026-12-04-367-navigation.md), [CARD](../../tasks/2026-12-04-367-card.md),
[Music](../../tasks/2026-12-04-367-music.md), [release](../../tasks/2026-12-04-367-release.md),
[FIELD 3.6.6](../../diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_6_2026_12_04_RU.md).
[README_RU.md](README_RU.md) содержит описание выпуска и границы выводов.
