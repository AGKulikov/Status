# Natro / Navigator 3.7.8

Дата выпуска: 08.12.2026. Ветка `release/natro-3.7.8`.
**Stable/latest3.7.8 опубликован; SOURCE/TEST/APK/PUBLISH PASS.
Независимые public readback и source inventory завершены; FIELD OPEN.**
[Скачать пару](https://github.com/AGKulikov/Status/releases/tag/natro-v3.7.8).
Предыдущий выпуск — [3.7.7](../3.7.7/README_RU.md).

SOURCE после test-only correction опубликован и remote verified:
`4ade5d32623fc1b84a29fef648db3aa62695f81d`, tree
`ab36e63eda08855a5eae5e7c302a996267743358`.
[Build48108638189](https://github.com/AGKulikov/Status/actions/runs/48108638189)
завершён SUCCESS от orchestrator `94a7fd83dec01afa8f872b18c835de9a9c8223a4`, tree
`048a6966985eb873bae8f7d973cc815302aa2cad`:2859 Android/535 XML и568 Python,
0failures/errors/skips. Независимый [recount](independent-ci-test-recount.json)
подтвердил уникальные Android cases, совпадение двух XML копий и migration case;
[три прежних failures](previously-failed-contracts-ci2.json) теперь PASS.
Первый CI48105447188 остаётся FAILURE в истории.
[Checkpoint выпуска](../../tasks/2026-12-08-release-closeout-378.md).

[Publisher48112337375](https://github.com/AGKulikov/Status/actions/runs/48112337375)
завершён SUCCESS от `7e9bcf9af86cbd8797736578ba0725c257b399b0`, tree
`c33461914e3b343697311742de81f6fe6148b26e`, runNumber1/attempt1.
Release474052483/tag natro-v3.7.8, stable/latest **08.12.2026 в19:59:43МСК**,
14assets; tag/target указывают на exact runtime4ade5d32.
[Publisher archives](publisher-archive-verification.json) и
[14assets/13SUMS](publication-verification.json) PASS.
[Anonymous source inventory](source-publication-verification.json) совпал с exact
runtime до docs closeout:5309files/613directories/122755787blob bytes/47executable,
0symlinks/missing/extra/unsafe paths. Source asset51541439bytes SHA256
`4a02e54fa03b53373f8fc4455b4334af80eb6fe496f9ce16c8410273ca5c4665`.
[Независимый anonymous APK/updater readback](independent-public-channel-verification.json)
подтвердил exact release474052483/source4ade5d32, оба APK SHA/size/API28/stable signer,
latest и выбор378 из52Natro/24Navigator manifests. Публичная выдача совпадает с
проверенной подписанной парой; SOURCE/TEST/APK/PUBLISH PASS.

| Приложение | Версия | versionCode |
|---|---|---|
| Natro | 3.7.8 | 208021411 |
| Navigator | 30.3.0 Natro 3.7.8 | 739564655 |
| Music / Helper | 8 / 71, без нового выпуска | прежние |

## Что изменено

Табличка сохраняет исходное свежее подтверждение, если исчез только уже проверенный
отрицательный конкурент. Новый/изменённый источник, исчезновение победителя,
смена маршрута или истечение1500мс по-прежнему отзывают подтверждение. Сравнение
двух совпадений учитывает action манёвра.

Для основной карточки допускается общий неизменяемый payload нескольких независимо
подтверждённых источников, только если совпадают identity/position/action, полный
payload, geometry/anchor/combined и все пиксели. Не выбирается владелец будущих
setters. Любой UNKNOWN/отличающийся конкурент блокирует выдачу; изменение участника
или полного набора источников отзывает proof. Сохранены исходные native timestamps,
проверки смены и возврата значений (ABA), срок подтверждения и приоритет новой fixed
команды. Группа не используется для map placemark/artwork. Pixel loops выполняются
на worker в прежних общих work/deadline limits; качество живой карты не изменено.
Partial native setter failure отзывает соответствующее cached поле до успешного
decoded того же setter; createTexture или другой setter не снимает poison.
Original throwable сохраняется, callback cleanup сбалансирован.

ANCS больше не открывает дополнительное8с окно после позднего133, когда exact
зарегистрированный owner уже получил две реальные reassert попытки без CONNECTION
progress. В CONNECTING сохраняется остаток текущих8с; ранний133/unknown owner и
close/drain/sole-owner/peer guards прежние. Счётчик запланированных попыток не
подменяет фактически выданные вызовы. Direct Android installer из376 сохранён.

Явное восстановление резервных копий335…410 в411 поддержано минимальным поднятием
ceiling. Схема, ключи, defaults, ресурсы и настройки не изменены. Обычная установка
поверх сохраняет прежний механизм Android; полная физическая restore/powerloss
приёмка остаётся отдельной.

## Доказательства и ограничения

- [Состав, предварительные решения и матрица требований](../../tasks/2026-12-08-improvements-378.md).
- [Дополнительный FIELD377](../../diagnostics/FIELD_3_7_7_EXTRA_2026_12_08_RU.md):
  CRC/11channel hashes PASS; прежний interval101,270с и34новых closed unavailable.
  Это состояния журнала, не длительность измеренного исчезновения пикселей.
- [CARD source/pipeline review](card-independent-review.md),
  [source-bound repro](card-review/README.md), [performance](performance/README.md).
- [ANCS](../../tasks/2026-12-08-ancs-378.md), [независимый replay](ancs-review/README_RU.md).
- [Storage review](../../backup/2026-12-08-storage-review-378.json),
  [migration replay](migration-verification.json), [release tooling review](tooling-review.md).
- [Матрица приёмки](acceptance-summary.md), [локальные проверки](local-verification.md).

Полный локальный Python:568tests,0failures/errors/skips, stable source/test hashes
исходного snapshot до трёх test-contract правок. Source2 дополнительно имеет
29-method GREEN и22behavioral repeat; эти результаты не прибавляются к новому полному CI.
Independent CARD/performance review и tooling review выполнены в своих границах.

SOURCE/локальные TEST и полный CI не заменяют проверку реальных подписанных APK,
публичный readback или FIELD. Причина всех пропаданий, native133 и физическая
непрерывность HUD/приборки не объявлены доказанными/устранёнными. Успех synthetic
worker benchmark не равен CPU/frame pacing/latency на KX11. Старые отрицательные
полевые результаты сохраняются.

## Подписанная пара

[Независимая проверка APK](independent-apk-verification.json) и
[native boundary](independent-native-boundary-verification.json) PASS: один stable
signer, v2/v3, exact API28, 16KiB alignment, labels/permissions/SDK metadata,
install-over377 metadata, signed payload equality и actual protected-area DEX pair.
Фактическая установка на KX11 этим не подтверждается. Первичный local preflight
не нашёл javac до подписания; восстановлен PATH к уже имеющемуся Java21 compiler
без изменения кода, candidate или проверок ([receipt](artifact-local-verification.json)).

| APK | Байты | SHA256 |
|---|---:|---|
| Natro-3.7.8-signed.apk | 30673650 | `f8234af3599a25468f5037fc4c05e58ee80a5c4ed2cf3740a27ff7a45c3b9d1d` |
| Navigator-30.3.0-Natro-3.7.8-signed.apk | 156472938 | `91caa8cead82448b71a9ebc8f0f09880b98aa40ea38a8b63745b5c774a54e530` |

Stable certificate SHA256:
`6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`.

## Первый полный Android CI

[Failed run1](failed-ci-run1/failure-diagnosis.json):2859Android/535XML,
3assertion failures,0errors/skips. Все три ожидают прежний textual двухаргументный
вызов registeredSilentConnection; runtime передаёт согласованный actual issued
owner-scoped counter третьим аргументом. Python CI не начался; APK не публиковались.
Исправление проверок сохраняет timers/sole-owner/order/no scan/radio/unpair;
потребовался полный новый CI; он завершён выше. Runtime/performance hashes не меняются.

[Test-only correction](ci-contract-review/README.md) завершена: actual29methods
RED29/3→GREEN29/0,22behavioral повтор PASS, production byte-identical к545d2949.
[Независимый review](ancs-review/ci-contract-review.md) scoped PASS; полный новый
CI не заменяется этим результатом.

## FIELD 09.12.2026

[Разбор нового архива](../../diagnostics/FIELD_3_7_8_2026_12_09_RU.md) фиксирует
отрицательный результат по непрерывности основной HUD-карточки, подтверждённый
пользователем при видимой подсказке у поворота. Четыре consumer intervals
0,631/3,530/1,235/6,205с; source-proof8,798с — отдельная величина. ANCS восстановился
в том же uptime, но новое уведомление и late133 не проверены; Sprut ONLINE3,126с.
Исходники/CI/APK/PUBLISH выше прежние; новый FIELD не закрыт успешными тестами.
