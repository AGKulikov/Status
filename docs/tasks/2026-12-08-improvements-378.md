# 3.7.8 — продолжить исправления CARD и восстановления ANCS

08.12.2026, prerecord до production edits. USER передал ещё один архив и
поручил «Исправляй все». Это продолжает разрешённые исправления и выпуск
проверенного результата; прежняя авторизация публикации сохраняется. Новых
canonical ID и отмен функциональных требований нет. Исследование и диагностика
не выдаются за исправление на автомобиле.

Последний опубликованный комплект — Natro/Navigator3.7.7, Music8/Helper71.
Для кандидата378 SOURCE/TEST/APK/PUBLISH/FIELD пока OPEN. План identity:
Natro3.7.8/code208021411, Navigator30.3.0 Natro3.7.8/code739564655;
Music8, Helper71 и HUD Speed Bridge не меняются без отдельного доказанного scope.

## Проверенная база, новые данные и чтение

Рабочая копия до prerecord чистая; HEAD и remote `release/natro-3.7.7`
подтверждены на `79abb89590eadef0f6c0f891e0c505cdfb168b77`. Кандидат готовится
от этой базы в `release/natro-3.7.8`; наличие будущей ветки/коммита не
предполагается без отдельной сверки. Runtime377 остаётся
`7adf411583b4d0a9244364d88d84e0ac46ca33f3`, tree
`624969380da021be16a335a50dde03d86cc8850f`.

Новый архив SHA-256
`edeb5579d66c821dee3b2d1b3df36a6240bfa561659d72553a89a78c733f7fc8`
проверяется отдельно: его версии, сессии, целостность каналов и новые события
не считаются установленными только по имени/наличию файла. Сырые журналы,
частные времена/IDs, география, пиксели и содержимое уведомлений в Git не идут.
[Первый FIELD377](../diagnostics/FIELD_3_7_7_2026_12_08_RU.md) и
[checkpoint](2026-12-08-field-377-review.md) сохраняют отрицательную приёмку
карточки и частичную приёмку ANCS; второй архив дополняет, а не стирает их.

AGENTS/COMMON/CURRENT/routing/UPDATING и task template прочитаны ранее в этой
задаче; повторный check до generated views:24modules/449canonical rows PASS.
Текущая revision `ab91b8a56cada379`, полный ledger SHA-256
`ab91b8a56cada379e79cd8bead38d1d3700d5c59f9a534fb3c91d8ca6e10aa60`.
Новый S345@ab91b8a56cada379 прочитан полностью. До него prefix прежней
revision2d07b26dc0a1acc2 сохранён побайтно; selective discovery221sections и
80дополнительных новых snippets, длинные S160/S162/S341 и выбранные passages
описаны в checkpoint FIELD377, не объявляются новым полным аудитом.
Поиск «новый FIELD3.7.7»/«3.7.8»/«208021411» дал только S345; более ранней
записи кандидата378 не найдено. Дополнительно прочитаны
[CARD prerecord377](2026-12-08-card-377.md),
[ANCS376](2026-12-08-ancs-376.md), полные модули REL/BASE и относящиеся
release/defaults/ANCS разделы backup contract. Полный contract и source inventory
для каждого изменённого storage owner перечитывает release/storage reviewer
до соответствующей правки и обновления fingerprints.

## Состав и конкретные ограничения до реализации

CARD: воспроизвести потерю unique proof при конкурирующих strict-positive
source/position после route reset; проверить происхождение кандидатов и
retirement старого владельца. Отдельно проверить road-field mutation и
fixed→map reacquisition при стабильной стрелке. В production переносится
исправление собственного воспроизведённого дефекта с RED→GREEN проверкой.
Один только общий статус ambiguous не разрешает выбирать первый кандидат,
удалять живого конкурента или ослаблять source/route/identity/association.

Для неразличимых по текущему архиву вариантов добавить ограниченные признаки
same/different source/position/association/action, возраст и причину отказа.
Не сохранять текст дороги, координаты, raw pixels, стабильные частные IDs или
уведомления. Диагностические счётчики отражают весь ограниченный интервал:
последний напечатанный outcome не должен выдаваться за все captures окна.
Настройки/частота обновления источника/карта NAV-019 остаются прежними.

ANCS: воспроизвести полный путь positive registration без callback → повторные
same-wrapper попытки → поздний133 → retirement → новое подключение/descriptor133.
После воспроизведения разрешено сократить накопительное удержание
зарегистрированного owner без реального прогресса. Это уточняет только
накопительную recovery policy; конкретные признаки прогресса, новый общий предел
и заменяемый прежний лимит записать в профильном checkpoint до production edit.
Сокращение не обрывает текущую принятую connect/reassert попытку до её8с deadline.
Таймер/исчерпание бюджета не доказывает отсутствие owner и не разрешает второй
GATT: прежние exact owner/epoch/peer/lease, close proof, drain/settle обязательны.
Unknown registration сохраняет quarantine, late callbacks не затрагивают новый
owner. Package-replace gate, Helper/ATT/enrollment и работа штатного Bluetooth
не меняются произвольно. Native причина133 по одному коду не устанавливается.

Прямой updater376 сохраняется: download→verify→Android installer, без нового
ANCS preinstall handoff, собственного kill/restart, radio toggle или unpair.
Обычная замена APK системой может завершить старый процесс. Исходящий установщик
375 в FIELD377 не является отрицательной проверкой исходящего direct updater377.

Health: новый архив просмотреть целиком по доступным каналам, отделив старые
ANR/crash/DNS от новых событий. Sprut/Music/Nav startup и callback pacing —
read-only анализ до собственного причинного воспроизведения. Общие DNS ошибки
не доказывают вину конкретного провайдера; transparent readback/редкие callbacks
не доказывают физически пустую/зависшую карту. Новый health production scope
сначала записывается отдельно вместе с доказательством и регрессией.

## Матрица критериев до source freeze

### Конкретный prerecord перед production edits

CARD378-A: воспроизвести ложный сброс уже полученного unique proof, когда
исчезает только отрицательный конкурент. Разрешается сохранить исходный sample
только если winner source/combined/association прежний, все оставшиеся sources
из прежнего набора и не изменены, route/action/window/camera guards выполняются.
Добавление/замена конкурента, исчезновение/изменение winner отзывают proof.
Capture uniqueness остаётся строгой; sampledAt/1500мс не обновляются.
Это узкая поправка проверки lifetime, не разрешение игнорировать новые sources.
CARD378-B: sameMatch обязан учитывать action и для двух MATCH, как уже для
UNKNOWN competitor; противоположные actions не объединяются порядком обхода.
Оба дефекта требуют production RED→GREEN; связь со всеми FIELD gaps не обещается.
Bounded ambiguity metadata/counters дополняют доказательство неизвестной пары.
Эквивалентные группы разных native owners пока только исследуются: выбирать
произвольный owner для будущих live setters данным prerecord не разрешено.

ANCS378-A: для exact ENROLLED owner первый133 после минимум двух уже выданных
same-wrapper reasserts без CONNECTION progress больше не открывает отдельный
post133 retry budget. Это заменяет только прежние2предшествующие+1новый retry
в указанной ветви; ранний133 после0/1retry, unknown registration и прочие
ограниченные ветви прежние. WAIT_SYSTEM_CONNECTION означает, что текущие8с уже
истекли: допустим обычный proven retirement/close/drain. В CONNECTING133 только
фиксируется, remaining actual8с не сокращаются; успех до deadline принимается,
retirement возможен на deadline либо synchronous rejection. WAIT_REASSERT не
используется как доказательство двух выданных попыток: его счётчик может включать
ещё запланированную попытку. post133 счётчик не переименовывает прошлые попытки
в post133. Признак progress — успешный CONNECTION переход, после него эта
recovery policy не применяется. На записанном trace ожидается устранение одного
дополнительного8с окна, а не доказанное устранение native30с/всех78с.

Новая ветка `release/natro-3.7.8` создана от79abb895 и подтверждена API; local
переключён без сброса изменений. Дополнительный архив: CRC и11sizes/SHA PASS,
тот же процесс377, +445,872с elapsed. Семь каналов byte-identical; новый journal
не пересекается с прежним и имеет gap86,843с. Новых health причин для runtime
правки не доказано; SprutRPC47мс/рост media position положительны, фоновые cache
commits1,725…3,766с не приравниваются к main stall.

CARD378-C, уточнение до расширения production scope: разрешён только для основной
командной карточки owner-unbound proof группы независимо подтверждённых источников
с одним routeEpoch/identity/position/action и **полностью одинаковым** immutable
native payload, geometry/anchor/combined и pixel content. Это заменяет безусловный
отказ при различии только Java-owner для данного общего содержимого; не выбирает
owner и не разрешает будущие live setters произвольного представителя. Любой
непроверенный/UNKNOWN либо отличающийся конкурент блокирует группу. Source,
association, payload, route и capture scene каждого участника проверяются снова
перед выдачей; изменение/исчезновение участника или появление конкурента отзывает
весь group proof. Прежние привязки данной identity отзываются до group-выдачи.

MapCard.Frozen/Texture сохраняют исходные native commandUpdatedAtMs/commandRevision
атомарно с payload, включая history/reacquisition. Для freshest выбирается
консервативно самая ранняя пара(time,revision) всех участников. Capture time не
становится временем новой native команды и не позволяет старым GPU-метрам
перекрыть более новый fixed command. Исходный sampledAt задаёт только1500мс
proof expiry; лишь новый полный pixel proof создаёт новый sample. Стационарное
неизменившееся содержимое допустимо по прежнему displayed-content исключению,
только если live payload **каждого** участника всё ещё точно равен frozen;
изменение метров/дороги/знаков между snapshot/proof/publish группу отменяет.

Группа передаётся только в buildSnapshot/currentCard. Map placemark/combined
artwork остаётся без owner-unbound sample до уникального источника: одинаковая
картинка сама по себе не доказывает эквивалентность Picture/layer geometry.
Сравнение пикселей выполняется на PIXELS worker, включая cross-tile aggregation,
с учётом общего25,165,824work/900мс/cancellation; main bitmap loops запрещены.
Прежние source/trial limits и качество карты не меняются.

Дополнительные gates: RED duplicate-owner strict proofs→GREEN frozen MAIN card;
разные positions/actions/identity/road/lanes/signs/aux/distance/full pixels;
UNKNOWN третьего конкурента; mutation после proof перед publish; retired member,
новый competitor, future clock/expiry/route reset; oldGPU/newfixed ordering;
нет arbitrary live binding и map artwork; cancellation cross-tile; whole-observer
performance с group cases. Если эти проверки не проходят, группа остаётся
исследованием и не включается в объявленное исправление. FIELD причина конкретных
ambiguous samples по-прежнему неизвестна до нового bounded pair evidence.

| ID / зависимости | Обязательная проверка и границы | Начальный статус |
|---|---|---|
| CARD-011/017/018/019/020/026; MAP-033/054; S306/324/343/345 | Actual production RED→GREEN для доказанной причины; competing positive source/position, два одинаковых близких манёвра, route/owner смена, отмена/reconnect, late capture. Штатные ресурсы/атомарный кадр/постоянная основная карточка, USER-off и valid-source guards сохраняются. Числовой versionCode allowlist не возвращается | SOURCE/TEST OPEN; FIELD отрицательный377 сохраняется |
| CARD/GATE-035/041/058/060; CARD-025/GATE-077 | Road changed/null/повторный setter, реальная смена дороги, stable source и обновление метров; actual stale/invalid очистка. UNKNOWN не равен MISMATCH/absence/unique proof и не продлевает freshness. На обоих экранах не появляется старый/чужой знак или новый нижний левый блок | SOURCE/TEST OPEN; physical/30мин FIELD OPEN |
| NATRO-023/GATE-075; NAV-019/021/GATE-087/107 | Bounded full-observer CPU/work/cancellation при новых provenance/diagnostics; без снижения resolution/FPS/AA/частоты/качества/latency. Pixel/opacity strict predicate и общий capture budget/deadline377 не ослабляются без отдельного обоснования. Proof не управляет живой картой | TEST/performance OPEN; KX11 FIELD OPEN |
| ANCS-001/002/003/004/006/012…015; NOTIF-001/005/006; GATE-061/096 | Replay accumulated no-progress recovery, callback успеха около deadline, ложный/неизвестный registration, новый owner/epoch, radio-off, late133, descriptor133, повтор stop и diagnostic failure. Сравнить полную длительность цепочки; прежние8с accepted attempts/close/drain/sole owner/peer не ослаблять | SOURCE/TEST OPEN; native133/physical FIELD OPEN |
| UPDATE-CENTER-349; S341; NAV lifecycle376 | Direct install всех3целей, cancel/unknown sources/retry без дубля; APK verification и данные сохранены. Не вернуть специальный phone pause/fence/Activity. Exact failed-endpoint bridge teardown376 сохраняется | SOURCE regression OPEN; direct update без reboot FIELD OPEN |
| NATRO-031; MUSIC-BOOT-MOD-342/MUSIC-WAVE-DIAG; BOOT-338/ANR-343 | Новый архив: versions/epochs/current versus retired, native queue versus playback/audio и startup phases. Исправления только после причинного воспроизведения и отдельного prerecord | ANALYSIS OPEN; новый production scope пока N/A |
| DIAG-001…004/007/008/009; REL-008/011/014 | Bounded opt-in async/privacy; full-window counts/omissions/rotation/repair, callback versus handled times. Ошибка diagnostics не меняет transport/renderer. CRC/channel SHA и границы каждого нового архива; события разных boot не склеивать по elapsed | SOURCE/TEST/анализ OPEN; полнота/physical причины не обещаются |
| REL-001…011/013…017; BASE-001/004/006 | Exact reviewed source commit/tree опубликованы и remote verified до сборки; полный Android/Python CI, независимый recount, actual APK/pair/native boundary, stable signing и public readback. Stable377 остаётся current до подтверждённого PUBLISH378 | SOURCE/TEST/APK/PUBLISH378 OPEN |
| REL-002; backup/defaults contract | Compatibility ceiling410→411 и отдельные explicit restore335…410→411/same411/reject334/412/schema/no-mutation cases; прежние tests/defaults/schema/keys не заменять. Diff каждого изменённого storage owner → независимый review → inventory; hashes не обновлять только ради зелёного check | SOURCE/TEST OPEN; full restore/powerloss FIELD OPEN |

## Выпуск, хранение и передача

План номеров378 не является готовой сборкой. Нужны provenance exact source и
CI, stable one signer с сертификатом
`6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`,
API28/v2/v3/zipalign, package/label/version/SDK/permissions, install-over377
metadata, native payload boundary и actual DEX pair/capability/schema checks.
Стабильный комплект подписи восстанавливается из существующего защищённого
резерва по REL-015; новые ключи не генерируются, секреты/чужие APK не публикуются.
После signing — проверка реально опубликованных файлов/manifest/latest и
полного собственного source archive, а не только успешного CI dispatch.

Новые settings/defaults/roots/adapters не планируются. Даже RAM-only правка
существующего storage owner требует review его diff и корректного inventory;
static inventory не доказывает полный restore. Release ceiling — отдельная
миграционная проверка, обычный install-over не сбрасывает пользовательские данные.

Root ведёт ledger/current/README и release scope; CARD/ANCS owners сохраняют
собственные RED→GREEN evidence и точные границы, независимые reviewers проверяют
отказы/late callbacks/performance. До production edits root добавляет согласованную
запись ledger/current; при расширении scope сначала дополнить checkpoint.
До freeze каждое требование получает доказательство либо явный OPEN/BLOCKED.
Targeted/LOCAL/repeated cases не складываются с полным CI. Старые отрицательные
FIELD, failed experiments и предыдущие SOURCE/TEST/APK/PUBLISH сохраняются.
После выпуска нужны update без reboot/новое уведомление и синхронная поездка
со штатной подсказкой/HUD/приборкой; успех unit tests их не заменяет.

## Реализация и review перед source freeze

Production/tests заморожены после независимого9/9 pipeline run; fingerprint матрица
в [CARD manifest](../releases/3.7.8/card-review/final-source-manifest.json).
CARD-A/B/C source-bound3RED→3GREEN,21observer/matcher methods,10consumer и9integrated
проверены отдельно. Найдены и закрыты новые edge cases: полный candidate universe
до выдачи, cross-member mutation, content ABA, partial native setter exception.
Последний case имеет exact before/after hashes RED→GREEN: poison своего cached
field снимается только успешным decoded тем же native setter; createTexture и
другие setters не оживляют старую команду. Original exception object/finally counters
сохранены. [Independent review](../releases/3.7.8/card-independent-review.md) scoped PASS;
Publisher только source-review, реальные IPC/renderer/пиксели FIELD OPEN.

ANCS финальные файлы/77Java/55focused/22actual subset/независимый replay описаны в
[профильном checkpoint](2026-12-08-ancs-378.md). Unknown/sentinel issue получил свой
RED→GREEN, actual issued query owner-scoped; текущие8с и teardown/drain прежние.
Direct installer и bridge376 сохранены. Нового health runtime scope нет по причинам
в [дополнительном FIELD](../diagnostics/FIELD_3_7_7_EXTRA_2026_12_08_RU.md).

[Полный observer measurement](../releases/3.7.8/performance/REVIEW.md) сохраняет
21legacy×30fresh у обоих вариантов и11group×30fresh у378 при0map-group authorization;
377group остаётся ambiguous.0retained-only;8cancellation configurations PASS.
Все32baseline rows заново измерены без других heavy jobs, initial overlap receipt
сохранён как superseded. Work legacy одинаковый, CPU mixed. Max group/history
22,378,042/25,165,824work,134,869мсworkerCPU и31,085MBallocation на synthetic executor;
новая полная проверка дороже прежнего раннего отказа. Это не KX11/GATE-075 PASS,
не отсутствие GC/latency costs и не обещание полного proof для любой допустимой сцены.

Migration actual new body76source versions/same/reject/schema/no mutation PASS,
старые Android methods byte-identical. Полный backup contract и точно2изменённых
owner diff рассмотрены независимо;2fingerprints обновлены при совпадении reviewed
hash,99прочих/все политики прежние;101owner check и6tests PASS. Static gate не
заменяет runtime restore/powerloss.

[Приёмочная матрица](../releases/3.7.8/acceptance-summary.md) учитывает каждую строку
prerecord: local implementation/reviews, full CI/APK/PUBLISH pending и отдельные
FIELD условия. Новых ID/ослабления quality/FPS/strict predicate/TTL/work/deadline
нет. Full local discover выполняется после production/test freeze и до фиксации Git
source commit; его результат и CI будут
записаны отдельно без сложения targeted/repeated/measurement counts.

Финальный полный LOCAL Python568tests/180,077с:0failures/errors/skips, все source/test
hashes before/after равны; [receipt](../releases/3.7.8/local-python-result.json).
Это discover tools/tests, не Android Gradle CI; targeted/internal/measurement
counts не добавляются к568. Independent CARD/performance/tooling reviews завершены
в записанных границах; source freeze и remote CI/APK/PUBLISH следуют отдельно.

## CI followup: test-only correction, prerecord

SOURCE545d294910e4e712f733fa083692d0c7fa958285 опубликован/remote tree verified.
CI48105447188/run1 FAILED:2859Android/535XML,3assertion failures,0errors/skips;
полный Python CI не начался, candidate/SDK отсутствуют. Verified test artifact
16189030511/SHA309522a1b46c402b9f218e8d8d0dce3dbafa668b9e6c09078e1599bd85b0d585
сохраняется отдельно. Exact failing lines46/42/256 в трёх historical source-contract
классах требуют прежний двухаргументный literal. Runtime намеренно передаёт actual
issued owner-scoped counter; требование таймера/владельца не отменялось.

До test edits разрешён minimal diff только3Android test files: full normalized
three-argument invocation, прежний порядок перед connectionTransitionDecision,
проверки owner/process/deadline и остальные no scan/radio/unpair assertions.
Не возвращать старый runtime вызов ради теста; не удалять failing cases. Независимый
pre-edit review подтвердил stale textual expectation, а не новый runtime defect.
Actual29methods RED→GREEN, прежние workflow fixtures и полный новый CI обязательны.
Local568 receipt сохраняет свой исходный tested snapshot; production/performance
hashes остаются прежними,3изменённых Android source-contract tests проверяются отдельно.

Test-only correction завершена: actual29methods с pinned historical workflow
fixtures дали RED29/3assertions→GREEN29/0; остальные guards/methods сохранены,
owner/process/actual8с ordering дополнен. Runtime files byte-identical к545d2949;
повтор22actual behavioral tests PASS. Independent review final scoped PASS.
[Рецепт/receipts](../releases/3.7.8/ci-contract-review/README.md) сохраняют также initial executor missing-fixture
ошибки отдельно от CI defects. Новая source ревизия меняет только3test files
и evidence/docs; повторный полный CI/APK/PUBLISH остаётся обязательным.


## Завершение software выпуска

[Closeout378](2026-12-08-release-closeout-378.md) фиксирует фактическое завершение:
SOURCE4ade5d32623fc1b84a29fef648db3aa62695f81d/treeab36e63eda08855a5eae5e7c302a996267743358;
CI48108638189 SUCCESS, независимый recount2859Android/535XML+568Python all0;
actual stable signed pair411/655/API28/native boundary/DEX PASS. Publisher48112337375
SUCCESS, release474052483/tag natro-v3.7.8 stable/latest08.12.2026 в19:59:43МСК.
Independent14assets/13SUMS, anonymous APK/updater52/24 и полный source inventory
5309files/122755787blob bytes/47executable modes PASS. SOURCE/TEST/APK/PUBLISH PASS;
FIELD OPEN. Исходный prerecord, failed CI48105447188, local568 snapshot и test-only
correction выше сохраняют свою историю и не переписываются под финальный результат.
