# Доработка всех пунктов FIELD3.6.7 — кандидат3.6.8

USER04.12.2026: «Дорабатывай все» после разбора архива3.6.7. Дополнительное
подтверждение пользователя: карта видна и на HUD, и на приборке в последнем
запуске. Это частичная FIELD-проверка отображения, не полная приёмка маршрута.
[Исходный разбор](../diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_7_2026_12_04_RU.md).

База `release/natro-3.6.7` / `ced67fdbabbcc69edd5280485fd8835ce5b16ca1`
сверена с remote; локальное исходное дерево чистое. Новый checkout/ветка
`release/natro-3.6.8` сохраняет прежние работы. requirements check24/449 PASS;
прочитаны AGENTS, COMMON, CURRENT, routing, UPDATING, предыдущий checkpoint367.
Release315/BASE144/UPDATE269 прочитаны в revisiond347682b00ad5b44; REL целиком.
Исторические поисковые результаты об отсутствии ключа/старых публикациях не
считаются текущими блокерами. Ключ и pinned baselines восстанавливаются из
действующего выпуска, без смены сертификата или приватных данных в Git.

До реализации root прочитал BackupDefaultsMigration и фактические migration
регрессии, contract sections «Граница полноты»—«Отчёт и критерии» и review367.
Новое представление defaults допускается только при сохранении старых явных,
эффективных и неизвестных значений. Изменения owners рассматриваются по diff.
Профильные executors до правок фиксируют свои IDs/search/amendments/gates в
отдельных checkpoints; root агрегирует их до CI/closeout.

| Область / ID | Критерии до реализации | Исходный статус |
|---|---|---|
| ANCS001/002/003/006/012…015, NOTIF, DIAG; GATE061/096 | Устранить доказанное локальное lock wait; исследовать DS10.8с без потери уведомлений/sole owner/ATT/epoch/teardown; actual concurrency regression | SOURCE/TEST OPEN, внешняя BLE причина OPEN |
| NATRO031, Sprut DIAG | Bounded recovery зависшего DNS; анализ slash guard, без IPpin/внешнего DNS/TLS bypass/повтора команд. Проверить stale callback/network/lifecycle | SOURCE/TEST OPEN |
| NAV004/005/011/019/020/021, MAP, CARD017/018/020/026 | Исправить false diagnostic ready/pixels при работающей карте; безопасная cold-start оптимизация только по evidence; no version allowlist/false map restart | SOURCE/TEST OPEN, active-route FIELD OPEN |
| MUSIC-BOOT-MOD-342/MUSIC-WAVE-DIAG | Реальный тип online-result и источник активной очереди; не приравнивать schedule/PLAYING к offline/online, не менять очередь вслепую | SOURCE/TEST OPEN |
| REL001…017 / BASE004/006 / UPDATE-CENTER349 | Exact source CI, stable sign/API28/zipalign/payload/previous install-over/remote readback трёх приложений при фактическом Music изменении | TEST/APK/PUBLISH OPEN |
| Backup | Migration335…400→401, same401, future/old rejection, сохранение неизвестных ключей; review owners и inventory | SOURCE/TEST OPEN; full restore FIELD OPEN |

Номера кандидата: Natro3.6.8/code208021401, Navigator30.3.0 Natro3.6.8/code739564645,
Music6/code24026527 только при фактическом изменении мода; previous —3.6.7/Music5.
Helper71 и HUD Speed Bridge не затронуты. Настройки, права, подпись и аппаратные
критерии сохраняются. Новых канонических требований и отмен нет. Задача включает
исправления, тесты, сборку и выпуск в прежнем личном канале; неизведанные внешние
причины не объявляются устранёнными.

SOURCE/TEST/APK/PUBLISH нового кандидата OPEN. Полные результаты и checkpoint
передачи будут дополнены. Общие версии/ledger/CURRENT/backup inventory ведёт root;
профильные правки разделены, удалённая публикация после общего review.


## Итог review перед полным CI

Root независимо проверил ANCS store/transport, Sprut route/resolver/RPC/controller
и MAP/CARD diff. Sprut late-validation trigger gap найден и исправлен через
валидированное capabilities событие; live socket/backoff/replay policy прежние.
Независимый ANCS review подтверждает сохранение first/changed names, retry после
failed save и linearizable fast-path. Navigator guards для конкретного изображения,
маршрута, срока, identity и viewport сохранены. Music получает отдельный review.

Root defaults actual-core PASS1; version mapping PASS1; inventory101 PASS и
settings audit PASS. Профильные результаты не суммируются с будущим полным CI.
Планы и точные scope/results:
[ANCS](2026-12-04-ancs-368.md), [transport](2026-12-04-ancs-368-transport.md),
[Sprut](2026-12-04-sprut-368.md), [MAP/CARD](2026-12-04-map-nav-368.md),
[Music](2026-12-04-music-368.md), [release](2026-12-04-release-368.md).
Новых persistent roots/defaults/settings нет; backup contract и fingerprints
трёх рассмотренных владельцев обновлены. Vendor cold-start, точная причина
PixelCopy/внешней DS задержки, auth slash guard и длительная FIELD стабильность
не объявлены устранёнными. QNX/Алиса/кнопки не были испытаны текущим экспортом.


## Source freeze

Все профильные исполнители завершили изменения. Независимый Music review
подтвердил hook после завершения StateFlow commit, общий direct/resume путь,
неизменность native тела после удаления hooks и passive-only чтение final mode.
Future timestamps не обновляют summary. Production changes готовы к общему CI;
полный TEST/APK/PUBLISH пока OPEN. По каждому модулю сохранены local evidence и
отрицательные проверки, они не заменяют Android execution.


## Первый общий CI — частичный результат

[47345450611](../releases/3.6.8/ci-attempts/47345450611.json), runtimecf3fa767,
Android2743 PASS (525XML; root независимо пересчитал testcase и атрибуты),
unsigned Gradle assemble PASS. Python362 выполнено/2setUpClass errors: старые
fixture reporters двух классов ожидали boolean и не содержали нового поля.
Discovery374 без import errors;5+7 случаев не запустились из-за setup failure.
Новый fix ограничен test harness и сохраняет отрицательные сценарии; production
не меняется. Native stages/signing/publish не достигнуты, общий TEST остаётся
OPEN до повторного полного CI с новой exact-source ревизией.


## Closeout — опубликовано3.6.8

SOURCE/TEST/APK/PUBLISH PASS. Runtime65e3ae295b64d71b643b90bee38c237d8ae2d8f7,
CI2/47347898501:2743 Android/374 Python,0failures/errors/skips; root пересчитал
525XML и сверил source/tree/run/артефакты. Независимый review всех3signed APK
подтвердил stable1cert/v2/v3/exactAPI28/zipalign16k/payload/previous metadata.
Publisher47351398487 SUCCESS, Natro/Nav latest и Music6 public readback3/3 PASS.
[Протокол](../releases/3.6.8/README_RU.md), [приёмка](../releases/3.6.8/acceptance-summary.md).
Runtime после fixture fix не менялся; дальнейшие commits — только evidence/docs.
Все перечисленные FIELD ограничения остаются открытыми; новые логи3.6.8 ещё
не получены. Helper71/права/пакеты/подпись/настройки сохранены.
