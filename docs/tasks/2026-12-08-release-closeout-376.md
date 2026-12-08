# 3.7.6 — exact-source CI, APK и границы приёмки

08.12.2026. SOURCE/TEST/APK/PUBLISH PASS; независимый public readback/updater50/22 PASS.
Runtime `d272dc9c8a6b6e413d3125cd5004774182ee44c6`, tree
`7ba806ed8e5f8cd3676b40d6e75f39f4c4021e0b`, опубликован в
`release/natro-3.7.6`. Закрытие документов выполняется отдельно от чистого
signing checkout; новые production правки после freeze не вносились.

## Основание и чтение

[Prerecord решения и реализации](2026-12-08-update-ancs-376.md) и
[ANCS checkpoint](2026-12-08-ancs-376.md) сохраняют исходный scope, поиск,
прочитанные требования и RED→GREEN. AGENTS/COMMON/CURRENT/routing/UPDATING,
release reports и профильные S341/S335 прочитаны в своей области; requirements
check24modules/449canonical rows PASS до использования views. Исходная revision
`670a4a4434c12b7f`; full ledger не перечитывался и исчерпывающий исторический
аудит не заявляется. Проверены соответствие рабочего runtime remote-ветке,
точные source/tree/CI identity и хеши доказательств.

В этой документационной работе уточняются существующие UPDATE-CENTER-349,
ANCS-001/002/003/006/012…015, NAV-004/005/006/010/011/012/014/019/020/021,
CARD-011/017/018/019/020/026, MAP-033/054, DIAG и REL/BASE/backup gates,
перечисленные в [матрице](../releases/3.7.6/acceptance-summary.md).
Новых canonical ID и отмены safety/owner/waits/TTL/identity guards нет.
S341 сохраняется как опубликованный prerecord/local history; итог добавлен
отдельной датированной записью без переписывания прежних результатов.

## Проверенный итог

| Этап | Доказательства и границы |
|---|---|
| SOURCE | Прямой ACTION_INSTALL_PACKAGE после прежних security checks; self installer Activity/pause gate/fence удалены. NatroUpdater совпадает с373 blob. ANCS bounded retirement и fail-open diagnostics, exact dead-Messenger teardown, ceiling408→409 для явного backup restore. Public exact runtime указан выше |
| TEST | CI48002248444/run1 SUCCESS, orchestrator c85beb6ef8cb2633058bfea3911727f2998c1fa0. Независимо пересчитаны2853уникальных Android testcase/535XML и528Python,0failures/errors/skips. Candidate/test-reports XML byte-identical. Новый Android migration376 case прошёл в классе73cases; direct installer/UI/cancel/permission tests присутствуют |
| LOCAL | Полный настроенный Python528/142,262с и отдельные updater6tests/14scenarios +8, ANCS54, bridge8. Postmigration core1PASS — повтор, не дополнительный тест CI. Первые environment/prefix failures сохранены и устранены; focused/internal counts не прибавляются к полному CI |
| APK | Stable one signer/v2/v3/exactAPI28/zipalign16KiB, package/label/SDK/permissions/version metadata и install-over375 PASS. Payload1519/17227entries совпал с CI.11actual DEX pair checks PASS. Это не физическая установка/видимость на автомобиле |
| BACKUP | Review4owners/97unchanged, inventory101 и6scanner tests PASS. Только compatibility ceiling408→409; schema/keys/effective defaults прежние. Physical restore/powerloss OPEN |
| PUBLISH | Publisher48004885603/run1 SUCCESS от5180779e5ee6609b86254d9365cbd2b3fe476319; release473337744/stable latest376,14assets, exact d272 target, опубликован08.12.2026 в09:48:29МСК. Workflow public readback и [source inventory](../releases/3.7.6/source-publication-verification.json)5121files/120638591blob bytes/47modes PASS; [независимый channel readback](../releases/3.7.6/independent-public-channel-verification.json)/updater50/22 PASS |
| FIELD | Update без reboot с новым уведомлением/картой, native133 cause, GC ANR375 caller/pressure, CARD initial proof/физическая непрерывность и полный restore OPEN. Прежний отрицательный FIELD не отменён |

Подробные [CI](../releases/3.7.6/independent-ci-test-recount.json),
[архивы](../releases/3.7.6/ci-artifact-verification.json),
[APK](../releases/3.7.6/independent-apk-verification.json),
[подпись](../releases/3.7.6/verification-summary.json) и
[storage review](../backup/2026-12-08-storage-review-376.json) сохранены в Git.
Signing inputs/ключи/оригинальные APK/raw logs в документацию не копируются.
Natro208021409 и Navigator739564653 составляют обязательную пару; Music8/Helper71
и HUD Speed Bridge прежние. На первом переходе375→376 Natro APK открывается
через Android file manager для обхода старого handoff375, затем обновляется
Navigator. Установка поверх не требует удаления данных; Android вправе завершить
старый процесс при package replacement.

## Отдельное исследование CARD — не часть runtime376

[Пакет](../diagnostics/card-proof-research-2026-12-08/README_RU.md) сохраняет
точную копию frozen matcher, synthetic repro, независимый/capture review,
неинтегрированный witness-прототип и hashes. Копировались только12файлов
manifest; полный повтор `run_repro.py` из сохранённого каталога PASS.
На synthetic64×32 единственное верное совпадение среди225alignments оказалось
пятым при равном probe score: strict predicate принимает его, production top4
возвращает false. Это доказанный дефект алгоритма, но не доказанная причина
полевого25с gap: raw pixels/membership/ranks для него отсутствуют.

Прототип200oracle cases и8input guards прошёл в своей области, в APK376 его нет.
Лимит4A относится к strict visits вместе с witness checks; ranking/sort и полный
capture/sweep/trials workload требуют отдельного измерения. Нужны UNKNOWN через
все trials/uniqueness/две подтверждённые отсутствия без продления freshness,
observer/performance/cancellation tests, независимый review, CI/APK и KX11.
Capture review не доказал ошибочный discard текущей текстуры по900мс; TTL и
identity guards не ослабляются. Research tests не добавляются к CI counts.

## Проверка документационной публикации

Локально проверены immutable архивный prefix и весь опубликованный ledger как
prefix новой записи; build/check24/449, reader12tests, local links, JSON,
diff/privacy и неизменность production runtime PASS. Все11manifest hashes
research-пакета совпали. Release source/archive/channel evidence подтверждены.
Сам документационный closeout подготовлен отдельно для review и атомарной
публикации: её exact remote commit/tree нужно подтвердить после push.
Это не новый runtime и не дополнительная FIELD-проверка.
