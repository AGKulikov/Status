# Natro / Navigator 3.7.5 — опубликованный выпуск

## Итог выпуска

07.12.2026. Пользователь поручил завершить выпуск. SOURCE опубликован в
`release/natro-3.7.5`: `9ceb48ed57304c65669dda9e1aa14e04387575a6`, tree
`6fbdbc432355d5c5eed97281c42fe847e15d2e83`. Удалённая ветка и дерево проверены.
Ветка `ci/natro-3.7.5` опубликована коммитом
`d9b19440d5814829c31263b181f620e0dbfe504e`; build-input привязан к этому source/tree.
[CI47872006176, run1](https://github.com/AGKulikov/Status/actions/runs/47872006176)
завершён SUCCESS:2873 Android в539 XML и520 Python, без ошибок/пропусков.
[Независимый пересчёт](independent-ci-test-recount.json) подтвердил2873 testcase
и совпадение XML с отдельным test-reports архивом. [Проверка трёх архивов](independent-ci-artifact-verification.json)
подтвердила metadata SHA и все извлечённые файлы; [история CI](ci-attempts.json)
содержит один успешный run. SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN.
[Release472641228](https://github.com/AGKulikov/Status/releases/tag/natro-v3.7.5)
опубликован07.12.2026 в20:14:46МСК; stable/latest содержит эту пару.

Ниже сохранено состояние до source freeze и прежний отказ внешней записи.
Его `SOURCE/CI/PUBLISH BLOCKED` заменяется только указанными фактическими
результатами публикации source/CI, полного TEST, проверки signed APK
и stable/latest/public readback. FIELD не закрывается результатами выпуска.
[Checkpoint выпуска](../../tasks/2026-12-07-release-closeout-375.md).

## Полевое дополнение 08.12.2026

[Новые логи3.7.5](../../diagnostics/FIELD_3_7_5_2026_12_08_RU.md) подтверждают
установку обеих программ, preinstall drain и ANCS READY до reboot. Однако затем
зафиксирован NavigatorANR; поздний хвост содержит повторные потери готовности
HUD-карточки. Причина конкретного Binder/GC отказа и initial pixel mismatch
не установлена. FIELD этих сценариев отрицательный/OPEN; положительные этапы
установки/телефона не означают общей приёмки. SOURCE/TEST/APK/PUBLISH выше
сохраняются; это исследование без нового runtime/APK.
[Checkpoint разбора](../../tasks/2026-12-08-field-375-review.md).

## Проверенные APK и публикация

| APK | Version code | Размер, bytes | SHA-256 |
|---|---|---|---|
| Natro3.7.5 | 208021408 | 30685938 | `d5e2668fad2374bab03c3cb80c905d0072e8c6c63638cab00de2dfd3ff083a85` |
| Navigator30.3.0 Natro3.7.5 | 739564652 | 156464746 | `d5ca3b3301789b0c113f82b5dbb4c674c9aa734d3ef698770859db8e05a5d172` |

[Независимая прямая проверка](independent-apk-verification.json): прежний signer,
v2/v3/exactAPI28/one signer/zipalign16KiB, packages/labels/versions/SDK/permissions,
previous374 install-over metadata и byte equality с unsigned CI payload PASS.
У Navigator по сравнению с374 изменились только manifest иclasses19.
[Actual DEX command/native proof](independent-command-contract-verification.json)
подтверждает32 native API declarations,9 required classes, exact375 identity,
CAP_MANEUVER_COMMANDS/schema1 и classes19 из CI. Его
[review helper](VerifyCommandContract375.java) сохранён с совпадающим SHA.
[Protected-area pair](map-protected-pair-verification.json) содержит11проверок
реальных путей; [итог](verification-summary.json) связан с hashes пары и CI.

Publisher `1e09f389757fc7557fbec603962a9698fec80f6c`, tree
`a99c50fbb0649d26cfca34404d81d7e785ce71a0`, отправлен в `ci/natro-3.7.5`.
[Publisher47875738548](https://github.com/AGKulikov/Status/actions/runs/47875738548)
SUCCESS; [run/release evidence](publisher-run-verification.json). Он реконструировал
подписанную пару из CI и signature-only handoff, побайтно проверил draft assets
и выполнил stable/latest. Private key не передавался. [Anonymous readback](public-channel-verification.json)
в20:15:04МСК подтвердил hashes/signatures/API28 обеих программ и updater49/21.
[Независимый source inventory](source-publication-verification.json) PASS:5086files,
120204225bytes и47executable modes совпали с exact runtime9ceb48ed; tag указывает
на него. Публичный source archive50863391bytes имеет SHA256
`f15abc6a78b5acd970b52ea5da97bed766759f0799e4d8129da7a53d3c56f68f`.
[Параметризованный verifier](check_public_source.py) и
[проверенные release/tag metadata](public-source-metadata.json) сохранены;
его SHA совпадает с inventory report. Для повтора передаются `--checkout`
и `--output-directory` с публичным архивом и свежими API metadata.
[Независимый внешний повтор updater/APK readback](independent-public-channel-verification.json)
также PASS:latest375,49/21eligible manifests, оба APK/size/SHA/signatures/exactAPI28
совпали с проверенной парой. Физическая установка/работа KX11 OPEN.

## История подготовки до source freeze

07.12.2026. SOURCE реализован и reviewed, готов к freeze; LOCAL TEST PASS;
CI/APK OPEN; PUBLISH BLOCKED; FIELD OPEN.
Подготовлены Natro3.7.5/208021408 и Navigator30.3.0 Natro3.7.5/739564652.
Последняя опубликованная пара — [3.7.4](../3.7.4/README_RU.md).
Music8/Helper71/HUD Speed Bridge прежние. Новые APK здесь пока не заявляются.

[Состав и требования](../../tasks/2026-12-07-improvements-375.md) ·
[Матрица](acceptance-summary.md) ·
[Подготовка выпуска](../../tasks/2026-12-07-release-375.md) ·
[Локальные проверки](local-verification.md) ·
[Исходный FIELD](../../diagnostics/FIELD_3_7_4_EXTENDED_2026_12_07_RU.md).

### Исторические условия закрытия этапов до freeze

| Этап | Проверяемый результат | Состояние |
|---|---|---|
| SOURCE | Final runtime commit/tree, независимые card/ANCS reviews, сохранение guards и актуальной документации | Implemented/reviewed PASS; готов к freeze, exact commit/tree ещё не зафиксированы |
| TEST | Полный CI точного source; XML/отчёты пересчитаны независимо; failed attempts сохранены | LOCAL520 Python и full Navigator javac+D8 PASS; полный Android CI OPEN |
| APK | Actual signed pair: API28, v2/v3, один прежний signer, zipalign, package/labels/version, previous374 install-over, CI payload/native boundary и новый DEX path | OPEN |
| PUBLISH | Разрешённая отправка exact source; tag→runtime, signed bytes, updater, hashes и независимое публичное скачивание/source inventory | BLOCKED автоматической проверкой внешней записи; локальная подготовка продолжается |
| FIELD | Update безreboot, notifications, реальные метры/пиксели обоих экранов, repeated maneuvers, cold startup, длительная поездка и restore | OPEN; прошлые отказы сохранены |

Исходный runtime374 `bb0e35382c3ca50f98174095c0b980aa173036db` не подменяется
локальным кандидатом. Подпись и CI не означают физическую установку или отсутствие
мерцания. Stable certificate SHA256
`6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`.

### Исторически ожидавшиеся доказательства после freeze

Точные source/tree, CI runs и counts, artifact digests, подписи/размеры/SHA APK,
release/tag/publisher, updater/public readback и итоговая field matrix пока
не получены. Ссылки на несуществующие артефакты и номера прогонов не создаются.
