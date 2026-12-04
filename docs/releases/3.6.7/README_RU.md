# Natro 3.6.7 — подготовка выпуска

Это незавершённый release skeleton. APK 3.6.7 / Music 5 здесь ещё не выпущены.

| Gate | Статус | Что требуется |
|---|---|---|
| SOURCE | PASS | Runtime source опубликован; root подтвердил remote ref/tree и86blobs, peer reviews и inventory101 PASS. |
| TEST | OPEN | Успешный полный CI на frozen source; actual Android/Python counts и artefact digests. |
| APK | OPEN | Stable signer, exact API28, v2/v3, 16 KiB alignment, install-over, native restoration; три byte-exact handoff. |
| PUBLISH | OPEN | Публичные source/теги/assets, Music5 до Natro latest; anonymous three-channel readback. |
| FIELD | OPEN | Физическая KX11 установка, runtime поведение, full backup/restore. |

План: Natro3.6.7/code208021400; Navigator30.3.0 Natro3.6.7/code739564644;
Music5/code24026526. Previous: Natro/Nav3.6.6, Music4. Navigator packaging358;
Music packaging4. Helper71/HUD Speed Bridge прежние.

Runtime source: `ced67fdbabbcc69edd5280485fd8835ce5b16ca1` / tree `aa84a7b8fcaefb102074aaafd5c3ccddfe80f8b3`.
CI orchestrator/run: `ORCHESTRATOR_OPEN` / `BUILD_RUN_OPEN`.
Android/Python counts: OPEN; signed SHA256 и public links: OPEN.
Нельзя заменять эти поля историческими результатами366 или локальными smoke tests.

## Порядок работы

1. Root подтверждает общий source freeze. Заполнить build-input.json точными sourceCommit/sourceTree.
2. Проверить git diff; commit/push только по root trigger. Это запускает build367 workflow.
3. Проверить completed CI, скачать и проверить ZIP digests. Подписывать на clean exact runtime
   через tools/release367/sign_release.py; ключи в этот checkout не копировать.
4. Положить фактические три reports/manifests/signature texts/handoff.gz и verification-summary.json;
   заменить эти skeleton notes фактическими изменениями и границами проверки.
5. Из publish-input.example.json создать publish-input.json с actual IDs/digests только после APK review.
   Commit/push этого файла запускает publisher. Music5 получает отдельный tag natro-music-v5;
   natro-v3.6.7 становится latest после публичной проверки Music5.
6. Сохранить actual readback, source/test/APK/PUBLISH evidence; FIELD не закрывать по CI.

Этот checkout основан на366 orchestration `3bcf364cfcf660422f6852c5adf6bf6f37a65b29`;
внесённые здесь367файлы ещё не закоммичены/не отправлены. Исторические workflows не менялись.

## CI2 после исправления изоляции теста

CI1 `47279118983` на source52b90f43 завершился failure:2716 Android tests,
1failure/0errors/0skipped, ManeuverCardLayoutJournalTest.java:67 (expected1/actual0).
Unsigned candidate не выдавался, signing/PUBLISH не выполнялись. Исправлена только
изоляция fixture; runtime/production/tools сохранены. Новый sourceced67fdb и7changed
blobs проверены root локально и через API; independent fixture review PASS.
Полный CI2 и TEST/APK/PUBLISH остаются OPEN; прежняя ошибка не скрывается.
