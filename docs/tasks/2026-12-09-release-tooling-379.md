# Подготовка release tooling 3.7.9

- Состав: неактивные build/publish templates, подпись/независимые проверки,
  pinned previous APK и packaging/provenance для пары379. Production ANCS,
  права, API, интерфейс updater и настройки этой задачей не меняются.
- База: `release/natro-3.7.9`, HEAD `09fde4549071e0aa2412508d48a818a2c9477728`;
  GitHub read-only ref `release/natro-3.7.8` подтвердил тот же HEAD09.12.2026.
  Новая runtime ветка локальная до публикации root. Рабочие правки соседних задач
  сохраняются; этот агент не commit/push/trigger/sign/publish.
- До edits: AGENTS, requirements check PASS (449canonical rows/24modules),
  COMMON, CURRENT, README маршрутизации, REL, BASE и task template прочитаны.
  Поиск `REL BASE подпись выпуск упаковка` просмотрен по страницам; старые
  статусы выпусков не переносятся на379. Scope pointers S269/S347/S349
  при ревизии `8d95fdefab691dca` прочитаны полностью. S269 задаёт manifest
  identity/version boundary; S347 подтверждает подписанную предыдущую пару378;
  S349 сохраняет gates и задаёт379. Архивные FIELD-отказы не отменяются.
- Точные previous378 pins получены из GitHub release `natro-v3.7.8` metadata:
  Natro `f8234af3599a25468f5037fc4c05e58ee80a5c4ed2cf3740a27ff7a45c3b9d1d`;
  Navigator `91caa8cead82448b71a9ebc8f0f09880b98aa40ea38a8b63745b5c774a54e530`.
  Это read-only metadata, не новая независимая загрузка APK.

| Требования | Критерий | Статус до реализации |
|---|---|---|
| REL-001…006, BASE-001/004 |379:208021412/739564656; прежние package/label/signer/API28/v2/v3/zipalign; install-over378 |SOURCE/TEST/APK OPEN|
| REL-007…010/015 | Exact public source/tree/run, прежний signer внеGit, no secrets/proprietary source, deterministic handoff |SOURCE OPEN; actual APK/PUBLISH root|
| REL-011/013/014/017, BASE-006 |Полный CI/recount без skips, actual DEX paired protocol, native boundary; FIELD отдельно |TEST/APK/PUBLISH/FIELD OPEN|
| UPDATE-CENTER-349, S269/S349 |Previous378 отдельно от packaging358; direct installer unchanged |tooling SOURCE OPEN; production updater N/A|
| Backup/S349 |Новый required testcase `restores378AndOlderDefaultsOn379WithoutMutatingRejectedSnapshots`; full CI проверяет его факт |TEST OPEN; storage edit у persist_research|

Ничего в прежних gates не отменяется. Только локальная подготовка до отдельного
source freeze/root orchestration. Полный CI, actual APK, public readback и FIELD
не могут быть закрыты synthetic preparation checks.

## Реализация и локальная проверка 09.12.2026

Создан отдельный `tools/release379` из проверенных helpers/templates378. Новая
пара: Natro3.7.9/208021412, Navigator30.3.0 Natro3.7.9/739564656. Previous378
и baseline358 заданы отдельно; stable signer и publisher7e9bcf9… сохранены.
Старый `tools/release378` и исторические version mappings не изменены. В
`read_back_public_351.py` добавлена только новая запись379. Сохранены exact
source/tree/run, non-skipped full CI, реальный DEX pair, native payload boundary,
API28/v2/v3/zipalign, byte-exact handoff, независимый recount и public readback.
Required migration case обновлён на379; actual Android execution пока OPEN.

`navigation_startup_candidate.py` явно разрешает379, требует текущую compiled
identity `mod=3.7.9;format=3` и exact previous Navigator378. Добавлен regression
test для identity/provenance/pins. Первый локальный запуск обнаружил устаревший
negative fixture:379 ранее проверялся как неподдерживаемая будущая версия.
Guard сохранён с непросмотренной будущей3.8.0; повторный запуск PASS.

| Проверка | Наблюдённый результат |
|---|---|
| `python -m unittest tools.tests.test_navigation_startup_candidate` |PASS:32 tests,0 failures/errors/skips |
| `python tools/release379/template/.github/scripts/test_release_summary_379.py` |PASS: valid pair; rejected29 evidence mutations and6 summary mutations; pair-only public targets |
| `python -m unittest discover -s tools/release379/verification -p test_check_public_source.py` |PASS:10 tests,0 failures/errors/skips |
| AST parse всех Python файлов нового tooling |PASS:12 files |
| YAML parse обоих workflow templates и `bash -n` каждого run body с заменой GitHub expressions на inert token |PASS:2 workflows,11 shell bodies |
| Scope search stale versions/pins |Оставшиеся378 относятся только к previous release, negative fixtures, required migration name или исторической mapping; предыдущие377 pins/publisher отсутствуют вне истории |
| Сравнение с tooling378 с явной одновременной подстановкой version/code/pins |PASS:15 non-README files точно совпали с scoped transformation; историческая readback mapping сохранена |
| `git diff --check` owned tracked edits |PASS |

Независимый review root: bounded tooling review PASS. Root отдельно сравнил
normalized378→379 diff; изменения ограничены версиями/codes/pins,
baselineOrchestration, новой readback mapping и required migration case;
старые guards/native boundary/baseline358 сохранены. Root также независимо
скачал оба previous378 APK и baseline358 анонимно и подтвердил metadata
SHA/size. Это проверка references; новых379 APK ещё нет.

Статус: tooling SOURCE подготовлен; focused local TEST PASS. Source freeze и
runtime commit/tree ещё не сформированы. Full exact-source CI, actual signed APK,
PUBLISH и FIELD OPEN. Эти42 unittest и35 synthetic rejection mutations не
прибавляются к будущему полному CI. Root выполняет последующие commit/push,
orchestration staging/trigger, private signing и publication; эта задача не
выполняла ни одной из этих операций.
