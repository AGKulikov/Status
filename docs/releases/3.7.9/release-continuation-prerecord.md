# 3.7.9 — продолжение проверки и выпуска

09.12.2026. USER после вопроса о готовности поручил «Доделывай». Продолжается
уже разрешённая работа из `docs/tasks/2026-12-09-improvements-379.md`; новые
функциональные требования не вводятся, прежние критерии не ослабляются.
Документ подготовлен до CI/signing/publication; значения результатов ниже
должны быть заполнены только по фактическим receipts.

## Исходная точка и чтение

- Frozen runtime SOURCE: `51de68d4ff8ef993881910817b62b088e2e0489c`, tree
  `81a77c45dd313dce915f3bc3e4fb0a72b437907b`, `release/natro-3.7.9`.
  Parent сверил remote branch; независимая чистая локальная копия имеет те же
  commit/tree и пустой `git status --short`. Локальная исходная staged копия
  на09fde454 не является источником выпуска и не перезаписывается.
- До generated views: `python tools/requirements.py check` PASS:24modules,
  449canonical rows, full section coverage. Ledger revision62034cbc6ff368ca.
- Прочитаны AGENTS, COMMON, CURRENT целиком, routing, UPDATING, task template,
  полные REL/BASE, сохранённые implementation/tooling checkpoints379 и closeout378.
- Новый release discovery по всему ledger: `REL BASE подпись публикац выпуск APK CI`,
  327 разделов, snippets всех страниц0/50/150/250 просмотрены. Для длинных S160/S162
  просмотрены `matches` release/подпись/публикац:19/35полных совпадений. Полностью
  прочитаны S000/S055/S057/S122/S142/S161/S341/S347/S348/S349 этой revision;
  полные строки релевантных GATE-003/004/035/041/058/060/061/075/087/096/107
  и KNOW-002/003. Старые версии/отказы/разрешения не переносятся на379 автоматически.
- Неизменённые функциональные SOURCE/replay reviews наследуются из опубликованного
  prerecord379; повторный построчный функциональный аудит всех449строк здесь
  не выполняется. Старые FIELD результаты сохраняются.

## Область и границы

Издаётся совместимая пара Natro3.7.9/code208021412 и
Navigator30.3.0 Natro3.7.9/code739564656. Music8, Helper71, HUD Speed Bridge прежние.
Новый дизайн приборки не создаётся: REL-012 отдельного approval не требует;
текущая прямая команда продолжить выпуск достаточна. Direct installer сохраняется
по S341; специальный kill/restart/handoff ради ANCS не возвращается.

SOURCE уже содержит причинный CARD callback-revision fix и bounded asynchronous
main IPC dispatch, минимальный backup ceiling411→412 и release tooling.
Не утверждается устранение единственной причины всех FIELD378 gaps/native133.

| ID / связь | Обязательное доказательство | Статус до продолжения |
|---|---|---|
| REL-007/008/009/010, BASE-006 | Exact public source/tree, чистый frozen checkout; нет private/proprietary материала; provenance CI/source/orchestrator/run | SOURCE опубликован; последующие receipts OPEN |
| REL-001…006/015, BASE-001/004; GATE-003/004 | Previous signed378 и packaging358 pins отдельно; stable signer6e9855…c75, package/labels/versions/SDK, one signer/v2/v3/API28/zipalign; payload equality и metadata install-over378 | APK OPEN; физическая установка FIELD OPEN |
| REL-017; CARD/MAP/NAV | Actual paired DEX protected-area bit17/message23 и geometry path; CAP_MANEUVER_COMMANDS/schema; actual native API declarations, wrapper/native boundary, paired source/provenance | APK OPEN |
| REL-006/010/013/014, backup/S349 | Полный exact-source Android+Python CI, zero failures/errors/skips, independent XML/Python recount и archive SHA/size/CRC verification; required migration testcase реально исполнен | Full TEST OPEN; scoped local TEST/review сохранён |
| REL-002, backup contract | required `restores378AndOlderDefaultsOn379WithoutMutatingRejectedSnapshots`; старые tests, inventory101 после review2owners, explicit/effective/unknown/same/reject/schema/no-mutation | SOURCE/local PASS; full CI OPEN; full restore/powerloss FIELD OPEN |
| REL-007…010/013/014/017 | Reviewed publisher exact input, byte-identical draft assets, exact tag/source; fresh public API, latest/updater selection, all public APK/manifests/SHA/size readback, source archive every path/blob/mode | PUBLISH OPEN |
| REL-013/014/016; KNOW-002/003 | README/current/release/acceptance/ledger/index и receipts согласованы; новые данные в исследовательской базе только с фактическим уровнем evidence; remote closeout commit/tree проверены | Documentation closeout OPEN |
| CARD-011/017/018/019/020/026, MAP-033/054; GATE-035/041/058/060 | Контроль свежих манёвров и непрерывности обеих карточек, 30мин/route/cancel/reconnect/native visual parity | SOURCE/local TEST PASS по prerecord; FIELD379 OPEN, FIELD378 отрицательный |
| NAV-019/021, NATRO-023; GATE-075/087/107 | Карта/resize/coldboot, CPU/GC/frame pacing и отсутствие регрессий на KX11 | FIELD OPEN |
| ANCS/NOTIF/NATRO-031; GATE-061/096 | Update без reboot, sole owner/late133, новое уведомление и штатный Bluetooth; Sprut стабильность | Unchanged runtime; FIELD OPEN/PARTIAL |

## Последовательность оставшейся работы

1. В отдельной orchestration копии от pinned publisher7e9bcf9 подготовить379
   templates/request с exact source/tree; review diff и опубликовать CI ветку.
2. Дождаться полного CI. Скачать все три архивa, сначала сверить API identity,
   SHA/size/CRC/safe extraction, затем independent recount XML и actual Python
   evidence. Counts scoped local/внутренних cases/повторов кCI не прибавлять.
3. Подписать exact кандидаты существующим стабильным приватным комплектом внеGit.
   Использовать SDK именно этогоCI; выполнить reconstruction byte equality,
   independent_apk_review.py и native/pairedDEX проверки фактических final APK.
4. После review конкретных APK/notes/publish-input/signature-only handoffs выполнить
   publisher. Проверить metadata/digests двух publisher archives, все14assets/13SUMS,
   exact tag/source/latest и анонимный фактический выбор updater/скачивание обоихAPK.
5. До продвижения release branch документацией независимо проверить anonymous
   source archive против frozen checkout: every blob/path/mode, no extra/missing.
6. В отдельной docs копии записать результаты и открытые FIELD; обновить README,
   docs/CURRENT_REQUIREMENTS_RU.md, docs/releases/3.7.9/README_RU.md,
   acceptance-summary/provenance/receipts, task checkpoint, append ledger и
   RESEARCH_INDEX; профильную Geely/open-question сводку только по новым evidence.
   requirements build/check, links/privacy/append-only review; publish и verify remote.

Исторический immutable ledger prefix (включая старый header3.5.7) не редактировать;
текущий релиз отражают README/current и новый append. Старые FAIL/local/field receipts
не переписывать. После публикации runtime tag/source остаётся frozen, документационный
commit указывается отдельно. Этот prerecord сам по себе не подтверждает CI/APK/PUBLISH.
