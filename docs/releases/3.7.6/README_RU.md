# Natro / Navigator 3.7.6 — прямое обновление и безопасное завершение соединений

08.12.2026. SOURCE опубликован в `release/natro-3.7.6`:
`d272dc9c8a6b6e413d3125cd5004774182ee44c6`, tree
`7ba806ed8e5f8cd3676b40d6e75f39f4c4021e0b`.
[CI48002248444/run1](https://github.com/AGKulikov/Status/actions/runs/48002248444)
SUCCESS, orchestration `c85beb6ef8cb2633058bfea3911727f2998c1fa0`:
**2853 Android /535 XML и528 Python**, без failures/errors/skips.
[Независимый пересчёт](independent-ci-test-recount.json) подтвердил2853уникальных
testcase и byte equality двух copies XML; новый Android migration376 case PASS.
[Архивы](ci-artifact-verification.json) и [candidate provenance](candidate-provenance-verification.json)
совпали с exact source. SOURCE/TEST/APK/PUBLISH PASS.
[Stable/latest3.7.6](https://github.com/AGKulikov/Status/releases/tag/natro-v3.7.6)
опубликован08.12.2026 в09:48:29МСК; release473337744,14assets.
[Publisher48004885603/run1](https://github.com/AGKulikov/Status/actions/runs/48004885603)
SUCCESS, orchestration `5180779e5ee6609b86254d9365cbd2b3fe476319`.
Tag/target exact runtime d272dc9c; draft=false/prerelease=false.

| Компонент | Проверенный APK | Граница изменения |
|---|---|---|
| Natro |3.7.6 /208021409|Прямой installer, ANCS cleanup и bounded diagnostics|
| Navigator |30.3.0 Natro3.7.6 /739564653|Собственный bridge disconnect/late-failure lifecycle; исходный движок30.3.0 прежний|
| Music / Helper / HUD Speed Bridge |8 /71 / прежний|Production не меняется|

## Что реализовано

По [решению пользователя](../../tasks/2026-12-08-update-ancs-376.md) Natro снова
напрямую открывает Android installer после проверки APK, как до специального
handoff3.7.4. Удалены NatroInstallActivity, installer pause gate/fence и их
controller integration. NatroUpdater совпадает с3.7.3 (Git blob
`1d1bc0004215fb79dde3ffe0b3ba3517a3e016a6`). Сохраняются общая проверка обновлений,
по одной «Обновить» для трёх приложений, package/signer/SHA/size/minSdk/version
проверки, unknown-sources/отмена/повтор и LAN authentication. Dispatch фиксируется
после успешного startActivity как `completion=unobserved`, а не install success.

Прежний handoff останавливал телефонный controller, но явного killProcess в
этом пути не найдено. Его удаление не устанавливает причину двух процессов
FIELD375. Обычная замена APK системой Android может завершить старый процесс;
сохранение одного процесса при package replacement не обещается.

[ANCS](../../tasks/2026-12-08-ancs-376.md): воспроизведены два собственных дефекта.
Ошибка пассивной диагностики могла прервать обязательные settle/terminal действия.
Остановленный owner с неизвестной регистрацией оставался без наблюдения позднего
положительного clientIf. Теперь diagnostic failure не ломает cleanup; exact
closing owner проверяется пассивно сразу и раз в1с до абсолютных8с, максимум9чтений.
Только доказанная положительная регистрация разрешает прежний close+2сsettle.
Без доказательства quarantine/lease сохраняются. Поздний callback также проходит
settle. Sole owner/epoch/lease, peer checks, passive package-replace8с,
accepted-connect/retry budgets, Helper/ATT и настройки сохраняются.

Navigator bridge отсоединяет exact failed Messenger до renderer callbacks,
делает teardown идемпотентным и сохраняет один reconnect. Поздний send failure
старого Messenger не сбрасывает новый. Регрессия выполняет production методы,
включая reentrant start: прежние повторные sends/teardown воспроизведены отдельно
от полевого ANR. Это не доказательство, что именно данный bridge вызвал
GC/DeadObjectException ANR3.7.5; точный caller/GC pressure остаются неизвестны.

## Проверки и открытые критерии

[Локальная проверка](local-verification.md), [bounded JSON](local-verification.json):
полный настроенный локальный Python528tests/142,262с,0failures/errors/skips;
updater6tests/14JVM scenarios плюс
8существующих channel/identity tests; ANCS54различных focused tests;
bridge8regressions. Внутренние cases и повторные запуски не складываются
с этими числами или будущим CI. Первый локальный прогон сохраняет environment
ошибки и реальную ошибку архивного prefix, устранённые перед повтором. Это LOCAL,
не CI. Полный exact-source Android/Python CI теперь проверен независимо выше;
его2853/528не складываются с local/focused/internal cases. Android direct-intent,
UI/cancel/permission и новый migration case присутствуют в успешном CI.

Release migration: ceiling408→409 разрешает явный restore копии375 в376;
алгоритм/defaults/schema/keys прежние. Отдельный portable replay фактического
production и нового test body прошёл335…408→409, same409 и reject334/410/schema
без мутации отказавших данных. Новый Android case прошёл полный CI:
`restores375AndOlderDefaultsOn376WithoutMutatingRejectedSnapshots`.
Обычная установка поверх не объявляется сбрасывающей настройки.

## Проверенная пара APK

[Независимая проверка](independent-apk-verification.json) и
[сводка подписи](verification-summary.json) PASS: стабильный единственный signer,
v2/v3, exact API28, zipalign16KiB, package/label/SDK/permissions/version metadata
для установки поверх375. Содержимое подписанных APK совпадает с CI payload
(1519 Natro /17227 Navigator entries);11 actual DEX pair checks пройдены.
Это проверка совместимости пакетов, не физическая установка на KX11.

| APK | Bytes | SHA-256 |
|---|---:|---|
| Natro-3.7.6-signed.apk |30673650|`fc29a2433f38bc70af9cfc4718d2c09580238acd88d38f1ab0027d092b13d8c5`|
| Navigator-30.3.0-Natro-3.7.6-signed.apk |156464746|`5a9bcb9cc0b69fd086504df5a9e1898370e29c8a29dde8ef81af2fd7246f543f`|

По сравнению с выданным375 Navigator меняет AndroidManifest.xml и classes19.dex;
packaging baseline358 — отдельная база, её native-lane отличия нельзя приписывать
переходу375→376. [Native/command report](navigator-release-report.json) и
[защита областей](map-protected-pair-verification.json) относятся к фактическим APK.

## Публикация и FIELD

[Матрица](acceptance-summary.md): SOURCE/TEST/APK/PUBLISH PASS.
[Публикация14assets](publication-verification.json) и [workflow readback](public-channel-verification.json) PASS;
13entries SHA256SUMS совпали. [Source inventory](source-publication-verification.json) PASS:
анонимно скачанный архив50981885bytes/SHA256
`35920b78210c48e0f2511e28a165853773bcaaac6e975756845e1964b7e698ff`
совпадает со всеми5121tracked blobs/120638591bytes и47executable modes exact runtime,
без missing/extra/unsafe paths. [Verifier](check_public_source.py) сохранён.
[Независимое публичное скачивание](independent-public-channel-verification.json) PASS:
оба APK целиком совпали по SHA/size, signer/exactAPI28/v2/v3 повторно проверены.
Updater выбрал376 среди50Natro/22Navigator допустимых manifest; latest/tag/source совпали.
Для первого перехода375→376 нужно открыть скачанный Natro APK через файловый
менеджер Android и установить поверх, затем обновить Navigator. Так один раз
обходится специальный handoff прежнего375; удалять приложения/данные не требуется.
Обычная замена APK системой может завершить старый процесс.
[Пользовательские примечания](release-notes.md) и [Navigator](navigator-release-notes.md)
содержат тот же порядок и границы результата.

Отдельно [доказан synthetic false-negative top4 matcher](../../diagnostics/card-proof-research-2026-12-08/README_RU.md):
валидное соответствие может не попасть в четыре строго проверяемых кандидата.
Matcher и observer в376 не менялись. Сохранён воспроизводимый контрпример и
неинтегрированный witness-прототип; связь с FIELD25с gap не установлена.
Нужны tri-state UNKNOWN через все trials/uniqueness/две подтверждённые отсутствия,
проверки полного observer workload и физической непрерывности обоих экранов.

Физическое обновление без reboot с новым уведомлением и работающей картой,
native133, прежние CARD initial-proof gaps и причина ANR не закрыты.
SOURCE/TEST/APK376 не отменяют отрицательные FIELD предыдущих выпусков.
Сырые журналы, приватные данные и ключи в этот пакет не входят.
