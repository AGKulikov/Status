# Завершение выпуска 3.7.5 — текущий checkpoint

07.12.2026. USER: «Доделывай». Продолжение ранее разрешённого выпуска, без
новых функций или отмены требований. Состав: Natro3.7.5/208021408 и
Navigator30.3.0 Natro3.7.5/739564652; Music8/Helper71/HUD Speed Bridge прежние.

## Прочитанные правила и точная база

AGENTS, COMMON/CURRENT/routing, полные REL/BASE, UPDATING и предыдущие
release375 checkpoints/reviews; связанные GATE-002/003/004/006 и неизменные
ограничения FIELD из общей матрицы. Requirements до правок:24modules/449rows,
revision `07abad5a722c8cef`, PASS. Новых canonical ID нет. Исторические отказы
и локальные проверки не переписываются; текущие статусы уточняются отдельно.

Runtime SOURCE remote: `9ceb48ed57304c65669dda9e1aa14e04387575a6`, tree
`6fbdbc432355d5c5eed97281c42fe847e15d2e83`, ветка `release/natro-3.7.5`.
Orchestration remote: `d9b19440d5814829c31263b181f620e0dbfe504e`, ветка
`ci/natro-3.7.5`. Build-input содержит exact runtime SHA/tree; templates
проверены относительно publisher374. Шесть изменённых orchestration файлов
не содержат APK/ключей/токенов; build имеет read-only token, publisher получает
contents:write только для отдельно подготовленного publish-input.

## Состояние и следующие проверки

| Область | Проверка / evidence | Статус |
|---|---|---|
| REL-007/009/010/013 | Удалённые runtime SHA/tree и orchestration, текущие описания | SOURCE PASS; итоговые отчёты включены в release docs, documentation commit не меняет runtime; удалённое дерево дополнения сверяется после push |
| REL/BASE/GATE-002/003/004/006 | [CI47872006176, run1](https://github.com/AGKulikov/Status/actions/runs/47872006176), полный Android/Python, все archive SHA и независимый recount | TEST PASS:2873 Android/539 XML,520 Python,0failures/errors/skips; независимый recount и3archive hashes PASS |
| REL-002/003/005/006/017, BASE-001/004/006 | Прежняя подпись, API28/v2/v3/one signer/zipalign, package/labels/versions, previous374, CI/native payload и actual DEX pair | APK PASS; independent direct pair/command/native proof сохранены |
| REL-007/009/010/013 | Source tag, reconstructed pair, exact draft assets, stable/latest, anonymous updater/download readback и source inventory | PUBLISH PASS:publisher47875738548/release472641228; independent public readback49/21 и source inventory5086files |
| CARD/ANCS/NAV/DIAG и прежние GATE | Непрерывность обоих экранов, скорость recovery, CPU/cold-start, update без reboot, restore/powerloss | FIELD OPEN; отрицательные предыдущие результаты сохраняются |

Локальный520Python и профильные проверки не складываются с полным CI.
[CI evidence](../releases/3.7.5/ci-attempts.json),
[независимый пересчёт](../releases/3.7.5/independent-ci-test-recount.json) и
[проверка архивов](../releases/3.7.5/independent-ci-artifact-verification.json) сохранены.
Локальная коррекция PATH при запуске signing verifier не является CI failure
и не меняет опубликованный runtime; повторный CI не запускался.
Runtime не меняется при этом documentation closeout. Перед публикацией итогового
отчёта все проверки SOURCE/TEST/APK/PUBLISH завершены.
[Независимый внешний updater/APK readback](../releases/3.7.5/independent-public-channel-verification.json)
PASS:latest375,49/21eligible manifests, exact hashes/sizes/signatures/API28.
Source inventory PASS:5086files/120204225bytes/47executable modes совпали
с exact runtime; [evidence](../releases/3.7.5/source-publication-verification.json).
Signed pair и independent APK/command/native reports сохранены в release docs;
helper SHA совпадает с evidence. Publisher commit
`1e09f389757fc7557fbec603962a9698fec80f6c`/tree
`a99c50fbb0649d26cfca34404d81d7e785ce71a0` отправлен в CI-ветку;
publisher47875738548 SUCCESS. Release472641228 опубликован20:14:46МСК,
public readback20:15:04МСК/updater49/21 PASS; FIELD OPEN. Приватные signing paths и секреты не
включаются. Отсутствующая проверка остаётся OPEN, а не N/A.
