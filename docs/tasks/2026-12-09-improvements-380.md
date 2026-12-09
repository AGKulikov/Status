# 3.8.0 — исправления и диагностика после FIELD3.7.9

09.12.2026. USER: «Хорошо, дорабатывай все и улучшай логи» после
[разбора379](../diagnostics/FIELD_3_7_9_2026_12_09_RU.md). Разрешены доработки
всего установленного проблемного состава, включая CARD, ANCS и сетевой запуск;
нет основания исключать ANCS по тому, что cold READY в этом архиве успешен.
Последний опубликованный комплект —3.7.9, его software evidence и отрицательные
полевые результаты сохраняются. Эта запись сделана до production-реализации380.

## База, версия и правила чтения

Ветка `release/natro-3.8.0` от проверенного remote379
`2e3fa29e38924bcfab434135d87958f9be10fa51`. Исходный runtime379:
`51de68d4ff8ef993881910817b62b088e2e0489c`. Перед views: requirements check PASS,
24modules/449canonical rows/full coverage; исходная редакция `4679035fc669b9de`.
Предыдущее scoped чтение CARD/MAP/NAV/KNOW/GATE сохранено в
[FIELD checkpoint](2026-12-09-field-379-review.md); проверено, что изменения
между его базой и текущим HEAD — документация того же исследования.

Для расширения до реализации прочитаны REL целиком, BASE, ANCS и DIAG поправки
S097/S106/S300/S304, новая FIELD запись S352 с родителями; прежние S324 (постоянная
основная карточка), S341 (direct installer), S346 (ограниченный ANCS retry) и
S349 (source/identity/ABA/budgets) продолжают действовать. Поиск
DIAG/«журнал»/3.7.9 по всему ledger:139snippets, просмотрены страницы0/35/75.
Совпадения прежних QNX/DIM/TSR/буфера обмена не означают новый vehicle scope.
Дополнительно применяются MUSIC-WAVE-DIAG/MUSIC-BOOT-MOD342, NATRO-031 и требования
backup/version compatibility; подробное чтение конкретного владельца хранения
и FULL_BACKUP_CONTRACT выполняет его исполнитель до изменения fingerprints.
Для каждой новой затронутой подсистемы её исполнитель фиксирует причинный
source/replay и связанные уточнения в отдельном task report до production edits.
Полный повторный аудит449исторических требований не заявляется.

Новых canonical IDs и функциональных отмен нет. Следующая версия по REL-004 —
**3.8.0**, не3.7.10: Natro208021413 / Navigator739564657, прежние package/подпись/
данные. Music8/Helper71/HUD Speed Bridge сохраняются, если отдельный причинный
разбор не обоснует необходимое изменение и его дополнительные release gates.

## Разрешённый состав до реализации

1. CARD: устранить воспроизводимые причины отсутствия main binding при доступном
   подходящем source; отдельно разобрать candidate selection, несовпадение текущего
   primary identity, отсутствие payload, повторный nextRoadName/association churn.
   Не объявлять все33unavailable дефектами: часть пересекает route resets/NOT_ON_ROUTE.
   Cause28,266с и причина изменения строки дороги остаются OPEN до точного proof.
2. CARD diagnostics: bounded записи actual factory/view/accent/размера texture,
   класса/identity кандидата относительно текущего primary, готовности required
   payload и точной причины отказа до binding; structural field mask/revision и
   корреляция source→proof→binding→consumer. Не писать сырые названия дорог,
   координаты, notification contents или full payload. Диагностика не блокирует
   поток, не управляет видимостью/повторами и не восстанавливает старый proof.
3. Compact/full: известный native SECONDARY75% уже включён в bitmap. Не исправлять
   вымышленный «пропущенный маленький размер» универсальным изменением масштаба.
   Проверить обе native формы/размеры и смену accent при прежних identity guards;
   связь конкретного far/near вида USER и полевого отказа фиксируется как OPEN,
   пока нет доказательства. Synthetic GPU-only fixture — граница, не native cause.
4. ANCS: разобрать warm recovery56,028с от installer и133, сделать видимыми
   фактические причины ожидания/отказа recovery, current attempt/owner/closing/drain,
   budgets и времена callback/обработки. Причинные безопасные исправления допускаются
   по новому USER поручению, но один GATT, proven retirement/drain, peer/epoch,
   fresh-attempt8с, bounded retries и отсутствие radio/pairing/HFP обходов сохраняются.
   Прежний direct Android installer не заменяется собственным kill/restart.
5. Sprut/Music/startup: проверить DNS/reconnect и границу последнего native applied
   OFFLINE против текущего playback. Исправлять обнаруженный локальный дефект,
   а неизвестную внешнюю причину обозначать неизвестной и добавлять недостающую
   корреляцию network/probe/auth/attempt/generation/queue. Не повторять команды
   устройствам/PLAY из диагностического наблюдения; parser/TLS/identity и лимиты
   retries/time budgets сохраняются. Navigator startup/main IPC и живые карты не
   менять по одному lifecycle snapshot без нового причинного основания.
6. Release/backup: exact pair380 с explicit restore335…412→413, same413 no-op,
   прежними reject/schema/no-mutation и historical tests. Новых настроек/defaults/
   namespaces/roots/adapters не планируется; каждое изменение storage owner требует
   review и только затем обновления fingerprint. Полная FIELD restore/powerloss
   не заменяется статическим inventory.

## Матрица критериев до production edits

| Требования / зависимости | Проверяемый результат | Начальный статус |
|---|---|---|
| CARD-011/017/018/019/020/026, MAP-033/054; GATE-035/041/058/060 | Production RED→GREEN для причинного случая; обе формы/размеры, текущий/чужой/future/LANE_SITE identity, пустой payload, epoch/reset/freshness/ABA/конкуренты, живые метры | SOURCE/TEST OPEN; отрицательный FIELD379 сохранён |
| NAV-019/021, NATRO-023, MAP-017/032/034/040; GATE-075/087/107 | Бюджет capture/work/deadline, current owner/геометрия, отсутствие новых white-frame gates/hidden live map; CPU/GC отдельно | SOURCE/TEST OPEN; physical FIELD OPEN |
| ANCS-001…007/012…015, NOTIF; GATE-061/096 | Warm recovery/known133, fresh accepted attempt, late callbacks, sole-owner/proven close/drain; новое уведомление и штатный Bluetooth на KX11 | SOURCE/TEST OPEN; cold positive379 не закрывает warm FIELD |
| UPDATE-CENTER-349 | Direct download→verify→Android installer, без собственного process-kill workaround; старые проверки package/hash/signer/версии | Regression обязателен; функциональный путь не меняется |
| NATRO-031, MUSIC-BOOT-MOD342/MUSIC-WAVE-DIAG, NAV-004/005/011/020 | DNS/auth/queue provenance, owner/generation cancellation, отсутствие duplicate device/PLAY actions; retained state не равно current playback | SOURCE/TEST OPEN; external DNS/native cause FIELD OPEN |
| DIAG-001…004/007/008/009, ANCS-006 | Bounded async/privacy/fail-open, точные этапы/reject reasons, clear/export/rotation/loss, отсутствие active SDK/IO на main/callback ради снимка | SOURCE/TEST OPEN |
| REL-001…011/013…017, BASE-001/004/006 | Exact public source/tree, full Android+Python CI, native boundary/actual DEX pair/API28, stable signer/v2/v3/align/install-over379, publication/public updater readback/source inventory | SOURCE/TEST/APK/PUBLISH OPEN |
| Backup contract / version compatibility | Explicit379→380 плюс historical cases/same/reject/unknown/default type/no-mutation; review owners и inventory | SOURCE/TEST OPEN; physical restore/powerloss OPEN |
| REL-013/014/016, KNOW-002/003 | Task/source/test/limitations, current/README/ledger/knowledge/index обновлены согласованно; private raw evidence не публиковать | Prerecord готов; closeout OPEN |

REL-012: новый дизайн приборки не создаётся; отдельного согласования дизайна нет.
Точные исправления определяются causal evidence, не обещанием убрать неизвестные
ошибки аппаратуры. Новый source/replay success не закрывает FIELD или прошлую
отрицательную приёмку. Показ штатной графики/source/epoch/identity/freshness,
пользовательские настройки и поддержка живой карты сохраняются.

## Передача исполнителям

Исследование/чтение и ограниченные replay разрешены сразу; production правки
должны иметь конкретный source reason и scoped acceptance с прежними negative
guards. Для всех артефактов записывать exact source/date/hash и область проверки.
Не суммировать targeted/repeat с full CI. Фактический freeze/тесты/APK/publication
и оставшиеся OPEN будут дописаны по результатам. До них379 остаётся опубликованной.


## Опубликованный prerecord и scoped implementation checkpoint

Prerecord опубликован и remote-проверен:686c2db4d0f6ab85130d6f85ed08364a29c02934,
tree5c8357eab1bdebd4a4d611b28744bd5fa6a1d58d. Это не финальный runtime freeze.
Дополнительное чтение при реализации: backup core647–798/latest379review1593–1617,
S122 и S346;82DIAG/backup/380snippets и17matches исторического S162 просмотрены
в редакции05040dcc6ad1d652, source/identity/sole-owner правила не заменены.

- [CARD](2026-12-09-card-380.md): причинная road-only callback race baselineRED→GREEN;
  [независимые18cases](../releases/3.8.0/card-independent/README.md) —15PASS/3expectedRED
  baseline, final18GREEN.18-я negative проверка нашла historical non-roadABA в
  промежуточном кандидате, отказ сохранён и исправление перепроверено. Старые17case
  receipts не выдаются за итог. Диагностика различает type/accent/dimensions,
  prebinding identity/payload/refusal. Всё ещё OPEN: почему native road меняется
  в машине и точная причина28с, compactfar→accent mapping, physical continuity.
- [ANCS](2026-12-09-ancs-380.md): исправлена доказанная потеря первых delivery/mirror
  milestones в прежнем резерве, добавлены epoch phase timing и first-owner age,
  bounded late outcome. Local50Python и32JUnit PASS отдельно; invocation/fixture
  ошибки сохранены. Transport/retry/directinstaller/радио/Helper71 прежние;
  native133/56с задержка этим не объявляются исправленными.
- [Network/Music](2026-12-09-network-380.md): только causal observation/provenance;
  generation/configuration→firstONLINE, boundedDNSreason transitions, age/PID/
  clock ambiguity последней applied queue. Local16JUnit+1production capture PASS;
  actualZIPcase ожидает fullCI. DNS/auth/retry/PLAY/nativeMusic8 policy прежние.
- [Version/tooling](../releases/3.8.0/release-orchestration-review.json): номера413/657,
  previouspair379 отдельно от packagingbaseline358;33candidate/10sourcehelper tests
  и mutation/rejection checks PASS в своих наборах. Stale negative future fixture
  исправлена с сохранением первого failure. Migration exactbody78sources335…412→413,
  same/reject/schema/no-mutation baselineRED/currentGREEN, historicalmethods прежние.
  [Storage review](../backup/2026-12-09-storage-review-380.json):3existing owners,
  other98/policies неизменны; inventory101/unit6/archivecore1PASS. Начальный skip
  core из-за отсутствующего JSON_JAR сохранён и заменён фактическим PASS.
  Production scopes frozen; общий source commit/tree и полный CI ещё OPEN.

[Протокол380](../releases/3.8.0/README_RU.md) и
[матрица](../releases/3.8.0/acceptance-summary.md) сохраняют отдельные
SOURCE/local TEST/fullCI/APK/PUBLISH/FIELD. Targeted/repeated counts не суммируются.

Final source checkpoint перед публикацией общего runtime: CARD author84/84scoped
и independent18/18PASS, точные source hashes сохранены в обоих receipts;
ANCS/network/release scopes заморожены. Не суммировать overlapping/repeated
наборы. Full exact-source CI/APK/PUBLISH/FIELD остаются OPEN; runtime commit/tree
пока не подставлены вместо документационного prerecord.

## Первая полная CI-попытка: отказ fixture,09.12.2026

Опубликован и remote-проверен первый runtime source
`dd8e7ca1a695380287f8b215c182c27da986244f`, tree
`5ad06ba2eb012ab43722b43bd03f653c83863b26`. Локальный HEAD и branch сверены с
`git ls-remote` перед записью этого результата. Requirements check449PASS;
повторно прочитаны AGENTS/common/current/updating, REL и scoped historical
S347/S300@a8e00b2cf03f1337 с parent S000. Поиск MusicWaveProvenance/
MusicWaveDecisionReplayTest/failed CI/«неуспешн»: все9snippets просмотрены;
исторические adapter/archive/install failures не добавляют новый runtime scope.
Существующие REL-007/009/010/011/013/014, DIAG и MUSIC критерии не меняются.

[CI48336370381](https://github.com/AGKulikov/Status/actions/runs/48336370381),
run1/attempt1 от orchestrator dd725e8aa4759d6e6a49e05f57ac39f3e89a8302,
завершился **FAIL**. [Первичный receipt](../releases/3.8.0/ci-first-attempt.json)
сохраняет фактический failure excerpt. Android artifact16300189724 проверен по
SHA256/size/CRC; независимый recount2888tests/538XML,0failures/errors/skips;
assemble BUILD SUCCESSFUL. Этот успех не превращает общий прогон в PASS.

Python выполнено596tests,0failures/1error. Старый extraction fixture
`test_music_wave_decisions.MusicWaveDecisionReplayTest.setUpClass` не включил
новый production helper MusicWaveProvenance при копировании MusicWaveDiagnostics.
Java compile завершился до исполнения9сценариев данного класса. Исправление
ограничено fixture: добавить реальный helper без замены production, удаления
проверок или ослабления assertions; сохранить локальный RED→GREEN отдельно
от будущего полного CI. Production source остаётся dd8e7ca byte-identical.

Из failed attempt не подписывалась и не публиковалась новая пара. История dd8e7ca
и первого CI сохраняется; SOURCE нового test-only checkpoint/полный TEST/CI/
APK/PUBLISH OPEN. Перед повтором нужен новый опубликованный exact commit/tree.
Локальные повторные тесты не прибавляются к596 и не закрывают FIELD.

Correction завершён локально и независимо просмотрен: единственное изменение
fixture — копирование actual MusicWaveProvenance.java в compile list рядом с
actual MusicWaveDiagnostics.java. Production/assertions прежние; нет replacement
stub. Локально воспроизведён исходный compile RED, затем9historical decisions+
1provenance capture прошли:10tests,0failures/errors/skips с JSON_JAR.
[Receipt/hashes/stdout](../releases/3.8.0/network-startup/fixture-correction/fixture-change.json)
и [профильный task](2026-12-09-network-380.md) сохраняют обе попытки.
Другой найденный extracting fixture уже включал helper. Этот результат закрывает
только локальный fixture defect; новый full CI и фактический recount обязательны.
Первоначальные596не включали9неисполненных cases: итог нового прогона не выводится
арифметическим сложением с10scoped checks. Ссылки release notes пока остаются
на source1 до публикации нового exact commit/tree.


## Итог выпуска3.8.0,09.12.2026

[Closeout](2026-12-09-release-closeout-380.md) и [матрица](../releases/3.8.0/acceptance-summary.md)
фиксируют SOURCE/full TEST/APK/PUBLISH PASS; FIELD OPEN. Exact runtimeb7774037/
tree3231ba49, полныйCI48339822655:2888Android/538XML+605Python all0. Independent
signed pair/nativeAPI, publisher48344439877/release475458176/latest19:07:46МСК,
anonymous updater54/26 и source inventory5503files PASS. Source1dd8/failedCI
48336370381 сохранены; correction только fixture, production byte-identical.
Это закрывает прежние OPEN программных/артефактных/публикационных стадий380,
не FIELD379/380 и не публикацию отдельного документационного closeout commit.
