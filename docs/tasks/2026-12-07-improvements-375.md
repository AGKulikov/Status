# 3.7.5 — источник карточки, восстановление ANCS и запуск

**Текущий статус:** SOURCE `9ceb48ed` опубликован, exact-source CI47872006176
SUCCESS:2873Android/539XML и520Python без ошибок/пропусков.
SOURCE/TEST/APK/PUBLISH PASS:publisher47875738548/release472641228,
independent public readback49/21 и source inventory PASS; FIELD OPEN; [checkpoint завершения](2026-12-07-release-closeout-375.md).
Ниже сохранена последовательность подготовки до freeze и её прежние ограничения.

07.12.2026 пользователь поручил исправить все выявленные проблемы и опубликовать
обновление после [FIELD374](../diagnostics/FIELD_3_7_4_2026_12_07_RU.md) и
[дополнительного архива](../diagnostics/FIELD_3_7_4_EXTENDED_2026_12_07_RU.md).
Отдельно подтверждено: штатная подсказка Навигатора остаётся видимой при
исчезновениях нашей. Это USER наблюдение, не pixel capture и не exact timestamp.

Локальная ветка `release/natro-3.7.5` создана от docs commit
`cb48b4825a9061cbca5961ed9981f7f11accf88c`. Проверенный remote374 пока
`248074de8a972e59f54b96952a6691f0832cafb5`; опубликованный runtime374 —
`bb0e35382c3ca50f98174095c0b980aa173036db`. Новый docs commit ещё не опубликован:
автоматическая проверка отклонила внешнюю запись, несмотря на поручение
пользователя. Это блокирует публикацию, но не локальную реализацию/проверки.
Конкретный результат и точный внешний payload будут представлены root перед
следующим запросом разрешения; обход другой записью не выполняется.

## Состав до интеграции

| Требования / зависимости | Работа и критерии | Начальный статус |
|---|---|---|
| CARD-011/017/018/019/020/026; MAP-033/054; GATE-035/041/058/060 | Установить и устранить воспроизводимые повторные сбросы native association одного манёвра; отдельно initial proof после reset. Проверить native owner/epoch/identity, соседние одинаковые манёвры, новые метры, структурные setter-переходы и независимые viewport. Не подменять данные старой картинкой или TTL | SOURCE/TEST IN PROGRESS; точная FIELD причина и физическая непрерывность OPEN |
| ANCS-001/002/003/006/012…015; UPDATE-CENTER-349; GATE-061/096 | Уменьшить воспроизводимые лишние этапы post-update recovery при сохранении sole owner/drain/generation, bounded retry и peer verification. Новый preinstall374 испытывается только при обновлении из374. Без сброса радио или пары | SOURCE/TEST IN PROGRESS; причина native133/physical Bluetooth OPEN |
| NAV-004/005/011/019/020/021; NATRO-031; MUSIC-WAVE-DIAG; DIAG | Исследовать оставшийся cold startup/ограниченные записи причин; менять runtime только при доказанном собственном дефекте. Живые Sprut/Music и долгие фоновые записи не объявляются неисправными по одной длительности | SOURCE review IN PROGRESS; ускорение/системная причина OPEN |
| DIAG; CARD/ANCS | Сохранять важные state transitions, field-change reason и sequence в ограниченном журнале; не путать sampling с pixel duration. Без raw route/phone contents | SOURCE/TEST IN PROGRESS |
| REL-001…011/013…017; BASE-001/004/006; GATE-002/003/004/006 | Natro3.7.5/code208021408 + Navigator3.7.5/code739564652; +1 к374, прежние package/signer/API28. Exact runtime freeze, независимый review, полный CI, actual APK/native boundary, signed-pair checks, source publication и public readback | SOURCE подготовки IN PROGRESS; TEST/APK OPEN; PUBLISH BLOCKED до разрешённой внешней записи |
| Backup/defaults | Review изменения owners; ceiling407→408 с прежними explicit/effective/unknown, same408 и отказами334/409/schema mismatch. Новые roots/settings/schema не планируются | Review/TEST OPEN; FIELD полного restore OPEN |

Новых canonical ID и функциональных отмен нет. Постоянная основная карточка,
штатная графика, пользовательские размеры, MAP-040, freshness/identity/epoch,
родная работа Навигатора и ограничение одного GATT сохраняются. Нельзя просто
отключить structural guard: он также защищает настоящую смену манёвра/owner.
Music8, Helper71 и HUD Speed Bridge остаются прежними при отсутствии отдельного
доказанного изменения. Новых автомобильных команд/ID/дизайна нет.

## Чтение, независимые проверки и выпуск

AGENTS/COMMON/CURRENT/routing/UPDATING и шаблон задачи прочитаны в этом рабочем
дереве; полные REL/BASE, прежние protocol/release checkpoint374 и связанные
GATE-002/003/004/006/035/041/058/060/061/096. Initial requirements check24modules/
449canonical rows PASS, revision9b0cfbf30b2caa80. Broad search REL/BASE/ANCS/
CARD-026/NAV-019/NATRO-031/DIAG-009/публикац просмотрен по242section snippets;
S324/S330/S331/S333/S334 и предыдущие source/field checkpoints дают текущие
границы. Исторические запреты отдельных прежних выпусков не заменяют новое
поручение; hardware gates не закрываются кодом. Профильные исполнители сохраняют
свой дополнительный read scope до правок. Полнота исторического аудита не заявляется.

[Протокол кандидата](../releases/3.7.5/README_RU.md) и
[матрица](../releases/3.7.5/acceptance-summary.md) разделяют SOURCE/TEST/APK/PUBLISH/
FIELD. Before freeze: независимые card/ANCS reviews, новые reproductions и
регрессии, privacy/diff/requirements/storage review. После freeze — единый
exact-source CI; focused наборы не складываются с полным результатом.
APK подписывается прежним ключом; упаковочная база Navigator358 отдельно от
previous signed374. Закрытые ключи/пароли, исходные APK и raw журналы в Git не входят.

Последним опубликованным комплектом остаётся374. Неизвестные причины133,
полное cold-start ускорение, source gaps и физические pixels остаются OPEN,
пока соответствующее доказательство не получено. Новая реализация не стирает
прежние отрицательные FIELD результаты.

## Промежуточные границы реализации

[ANCS375](2026-12-07-ancs-375.md): сокращается ожидание только после фактического
синхронного connect=false/exception при доказанных exact owner/registration.
Accepted8с/3registered attempts/1post133 и teardown/drain сохраняются. Это не
исправляет наблюдавшийся374 accepted30+8с путь и не доказывает причину133.
36/36 focused portable tests PASS, включая18 recovery; отдельные22 installer
и3 retirement PASS. [Независимый review](2026-12-07-ancs-review-375.md) PASS после
исправления найденного исключения diagnostic sink перед ARM_DEADLINE. Accepted
путь сохраняет все8с даже при ошибке passive diagnostics. Эти числа не заменяют
общий CI и не складываются с его будущим результатом.

Startup375: bounded positive Resource-ID cache implemented; независимый
[review](2026-12-07-startup-review-375.md) PASS после устранения key allocation
на каждом cache hit. Current live views/colors/dimensions не кэшируются;
Resources/package/copiedConfiguration инвалидируют IDs. Независимый повтор
6actual-Java replays PASS. Изменение сокращает повторные lookup в нашем
контроллере; общий native startup14–16с и аппаратный результат не закрыты.
Sprut production не менялся по отсутствию нового доказанного дефекта.

[Diagnostics375](2026-12-07-diagnostics-375.md): быстрые transitions допускаются
в bounded budget, при превышении сохраняются sequence/count/times summary.
23 actual-Java JUnit и [независимый review](2026-12-07-diagnostics-review-375.md)
PASS, включая stress/concurrency. Layout/render policy не меняется; запись не
гарантирует pixel proof или flush downstream writer.

[Release identity/storage review](2026-12-07-release-review-375.md) PASS:
29 metadata/version tests,375 native boundary/CLI и inventory101 owners PASS.
Новая backup regression ещё требует Android CI. Full Navigator javac+D8 повторён
на SDK36 после финальных CARD edits и PASS, hash ba5a829a…c48dc.

CARD structural43 tests PASS: возврат raw texture после восстановления прежней
структуры требует нового pixel proof; selected primary owner защищён при cap8,
evicted callbacks не создают orphan captures. Прежний stale proof не принимается.
[Primary proof](2026-12-07-card-proof-375.md) закрывает дробные промежутки sweep;
[дополнительный matcher repair](2026-12-07-card-proof-review-375.md) отсекает
заведомо невалидные opaque edges перед top4 без изменения scoring/tolerance.
6 профильных methods PASS, включая84 positive/84 ambiguous combinations;
внутренние cases не прибавляются к unittest counts. Цена sweep49→81 позиций и
до4 edge checks отражена в профильном отчёте; аппаратная CPU длительность OPEN.
Финальные [structural](2026-12-07-card-source-review-375.md) и
[matcher](2026-12-07-pixel-matcher-review-375.md) independent reviews PASS.
Полный portable discovery520/520 PASS,0failures/errors/skips,171.755s;
focused/internal cases не суммируются. [Локальные evidence](../releases/3.7.5/local-verification.md)
сохранены до freeze. SOURCE реализован/reviewed и готов к фиксации commit/tree.
Android CI/APK/source publication OPEN, внешняя запись BLOCKED; FIELD причина
всех gaps/native133, CPU стоимость и полный cold-start остаются OPEN.
