# Natro / Navigator 3.7.6 — кандидат: прямое обновление и безопасное завершение соединений

08.12.2026. SOURCE реализован локально в `release/natro-3.7.6` от
`9b4fe9c2d1619753aac6637663918a2aba0a252c`; точный runtime commit/tree ещё
не зафиксирован и не опубликован. Полный локальный Python528/528 и профильные regressions PASS;
полный CI, проверенные подписанные APK и публикация ещё OPEN. Последний
подтверждённый stable/latest — [3.7.5](../3.7.5/README_RU.md).

| Компонент | Кандидат | Граница изменения |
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
не CI. Android intent/UI tests обновлены, но их полный
Robolectric/Android прогон пока не заявляется выполненным.

Release migration: ceiling408→409 разрешает явный restore копии375 в376;
алгоритм/defaults/schema/keys прежние. Отдельный portable replay фактического
production и нового test body прошёл335…408→409, same409 и reject334/410/schema
без мутации отказавших данных. Новый Android case всё ещё требует полного CI.
Обычная установка поверх не объявляется сбрасывающей настройки.

[Матрица](acceptance-summary.md) сохраняет CI/APK/PUBLISH/FIELD OPEN.
Перед выдачей нужны exact-source freeze, независимый review, полный CI,
stable signing/API28/v2/v3/one-signer/zipalign, install-over375 metadata,
actual DEX/native pair compatibility, public source и download readback.
Физическое обновление без reboot с новым уведомлением и работающей картой,
native133, прежние CARD initial-proof gaps и причина ANR не закрыты.

Source-only кандидат не подменяет опубликованную3.7.5 и её отрицательный FIELD.
Сырые журналы, приватные данные и ключи в этот пакет не входят.
