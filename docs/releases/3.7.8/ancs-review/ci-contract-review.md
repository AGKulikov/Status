# Независимый review CI follow-up: source contracts ANCS378

08.12.2026. Failed CI run48105447188, attempt1, source
`545d294910e4e712f733fa083692d0c7fa958285`, tree
`499512bb3182eb303484bea44ea7c4bfe17463f0`. Reviewer не меняет production или
исправляемые тесты. **Final scoped review PASS**: pre-edit proposal одобрен до изменений, затем
проверены final diff, exact29-method RED/GREEN и неизменность runtime.

## Установленная причина

Проверены исходные XML трёх упавших методов и соответствующие source lines:

| Тест | Метод | Failing line исходного545 |
|---|---|---:|
| Natro233FastStartupOverlayContractTest | silentRegisteredGattRecoversAtEightSecondFence |46|
| Natro235RoadLogRecoveryContractTest | registeredSilentGattStaysBehindOneOwnerFence |42|
| AndroidCentralTransportV2SourceTest | selectedBondPlatformEvidenceIsBoundedAddressFreeAndSameWrapperOnly |256|

Все три AssertionError относятся к obsolete literal
`registeredSilentConnection(current, token)`. В adapter1996–1997 намеренно
вызывается `AndroidCentralRoute.registeredSilentConnection(current, token,
exact.connectionAttempt.reassertCallsFor(token))`. Это соответствует prerecord
ANCS378-A: scheduled/sentinel count не доказывает фактический native connect().
Старый reducer overload без третьего параметра существует, но делегирует−1 и
не должен выбираться этим production adapter path.

CI остаётся FAIL: независимый XML recount2859tests/3failures/0errors/0skips,
535XML; эти assertion failures не доказывают runtime ANCS defect. Новый378
migration case в том запуске прошёл. Failed history не заменяется результатом
повторной сборки.

## Одобренные изменения до edits

- Заменить obsolete expression только в трёх местах проверки на полный
  whitespace-normalized3arg invocation, включая AndroidCentralRoute и
  exact.connectionAttempt.reassertCallsFor(token). Bare method name не принимается.
- В scoped silent-method contract сохранить порядок reducer call перед
  connectionTransitionDecision(retained), добавить проверки exact owner,
  ProcessGattRegistrationGateV2.owns(exact) и actual-attempt-expiry guard до вызова.
- Сохранить остальные assertions, test methods, timer/same-wrapper/no-scan/
  radio/unpair boundaries. Production, runtime policy и behavioral tests не менять.

Изучен actual adapter method: exact owner/process gate стоят до recovery,
CONNECTING сохраняется до currentConnectionAttemptExpired; доказанная registration
передаётся reducer вместе с owner-scoped actual count. В existing attempt accessor
unknown/mismatched owner даёт−1; mode/epoch/owner проверяются, operationID не
обнуляет lifetime count одного wrapper.

Existing77 Java cases,55 Python cases и4 independent adapter methods с recorded
hashes покрывают поведение; это source-contract follow-up и не основание менять
runtime ради теста. Дополнительного поведенческого пробела этим review не найдено.
Полный новый CI остаётся обязательным.

## Локальная проверка и ограничения

Первый portable29-method RED дал3 нужных assertion failures плюс2
NoSuchFileException из-за неразвёрнутых historical workflow fixtures. Эти2
historical releaseIdentity methods в исходном CI прошли; их assertions не меняются.
Оба окончательных local runs использовали exact CI fixture setup, pinned tree
`16476dfb949ba0a69b4eb3ff94b9dcf9ceb69219`; временный symlink удалён после прогона.
Это fixture gap executor, отдельно от трёх установленных source-contract failures.

## Final diff и независимая сверка

Изменены только три одобренных test files: obsolete2arg literal заменён полной
3arg формой; source-contract сохраняет порядок reducer→diagnostic и добавляет
три guard-before-call проверки. Другие assertions/test methods не удалены и не
ослаблены. Production diff пуст; три ANCS production SHA одинаковы в RED/GREEN
и соответствуют исходному reviewed545.

С pinned historical fixture set: RED29methods/3failures, затем GREEN29/0failures.
Host javac исполняет actual test method bodies через reflection и minimal JUnit
assertion adapters; это не Android/Gradle/JUnit lifecycle runner. Сам runner
рассмотрен: методы не переписывает, проверяет pinned fixture tree и hashes,
созданный временный symlink удаляет в finally. Runner одинаковый, input hashes до/после стабильны, GREEN hashes совпадают с
текущими файлами. Нет дополнительных local fixture failures, пропусков или
подмены real test method bodies. Reviewer проверил результаты и diff, не заявляет
собственный повтор этих29: исходный CI и независимый full CI повтор остаются
отдельными уровнями доказательств.29 не прибавляются к2859.

Публичные receipts и воспроизводимый runner:
[ci-contract-review](../ci-contract-review/). Failed CI48105447188 остаётся FAIL;
этот scoped PASS разрешает test-only follow-up и повтор полного CI, не выпуск APK
и не закрывает native133/KX11 FIELD.

| Финальный test file | SHA-256 |
|---|---|
| `app/src/test/java/dezz/status/widget/Natro233FastStartupOverlayContractTest.java` | `cace05db4cdbf382d9b9cab3fe5ae32c0d4f81f7eccdfcbf3bce2278f89669d8` |
| `app/src/test/java/dezz/status/widget/Natro235RoadLogRecoveryContractTest.java` | `3b4c8a3cc5ead3bad7622b81dccbadcc88c4803d6ea34a5d19871d937506d966` |
| `app/src/test/java/dezz/status/widget/phone/transport/v2/AndroidCentralTransportV2SourceTest.java` | `175eb716e879a11e356170bc92ef7d29e4567cc81687ef4f2d0582de363c77b4` |
