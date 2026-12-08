# Локальные проверки кандидата 3.7.6

08.12.2026. Это focused tests изменённых путей, не полный CI приложения,
не APK/signing report и не физическая приёмка. Фиксируются разные тесты;
повторные исполнения и внутренние сценарии не суммируются.

Полный локальный Python discovery после настройки окружения:528tests/142,262с,
0failures/errors/skips. Дополнительный вывод108Java policy/source cases входит
в этот прогон и не прибавляется к528. [JSON с counts/log SHA и source hashes](local-verification.json).

| Набор | До исправления | Итог на локальном source | Предел доказательства |
|---|---|---|---|
| `tools/tests/test_natro_direct_install.py` |2ожидаемых failure на прежней factory|6tests PASS, внутри14JVM scenarios|Actual NatroUpdater/UpdateTarget; Android Intent/PackageManager/FileProvider/JSON stubs. verify body заменён для проверки ordering/refusal; реальные signer/tamper проверки нужны в Android CI|
| Существующие updater channel/identity tests |Не меняют прошлую историю|8PASS|Не доказывают установку Android или сохранение процесса|
| `test_ancs_retirement_recovery` |11cases:10FAIL/1PASS|15/15PASS: те же11 плюс4safety cases|Actual adapter methods/reducer/process gate/probe; GATT, часы, timer delivery и sinks — fixtures|
| ANCS focused recovery group |Исходные assertions сохранены|40/40PASS = retirement15 + attempt18 + empty-owner4 +311recovery3|Не считать повторно15retirement; проверены late registration/callback/lease/epoch/deadline и diagnostic failures|
| `test_ancs_startup` / `test_ancs_c5_priority` |Прежние constraints|10/10 и4/4PASS; вместе с40выше54distinct ANCS tests|Пассивный package-replace8с, accepted waits/retry/Helper/ATT не ослабляются|
| `tools/tests/test_navigation_bridge_disconnect.py` |6cases:5FAIL/1PASS|8/8PASS|Production send/teardown/start methods в synthetic JVM harness; dead endpoint/reentrancy/late failure/retry. Не полный Android ServiceConnection и не причина FIELD ANR|

Updater NatroUpdater.java SHA-256
`69eb71cb39322e75e20b1e9e4caf17b9d55a79121c8688348b996478acd94b08`;
проверенный Git blob совпадает с3.7.3:
`1d1bc0004215fb79dde3ffe0b3ba3517a3e016a6`. Это возврат factory/direct intent,
а не возврат отменённого интерфейса с раздельными check/download/install.

Проверенный Navigator bridge SHA-256
`11f87da5a474621ffc8d40bf8ab1df344cc67049e950b9430ed8f2fed3df996e`;
regression fixture
`427cc682657b4bc366f8b831fb499975e741be9ea45fc9828dbf512a168b830a`.

ANCS source/test SHA и подробный scope сохранены в
[профильном checkpoint](../../tasks/2026-12-08-ancs-376.md).
Независимый source review и повтор54проверок PASS на AndroidCentralTransportV2
SHA `e049b6de8c0b44511cef9377190d4522376c8483da2d0140fe5f3f9e871177fd`:
exact owner/epoch/lease/closing,8с/max9 без продления, unknown/close failure
с удержанием owner, late callback через2сsettle и прежние accepted gates.
Общая матрица и доimplementation reading —
[основной checkpoint](../../tasks/2026-12-08-update-ancs-376.md).
Удалены tests отменённого installer pause/handoff поведения; проверки safety,
подписи/версии и three-target direct flow сохранены/обновлены.

Полный настроенный Python discovery выполнен локально. Android CI/Robolectric,
signed APK/native pair, публикация и FIELD не объявляются выполненными. Перед
freeze проверить, что финальные source hashes совпадают с проверенными версиями.

Промежуточный полный Python запуск выявил ранее испорченный архивный prefix
реестра: строка4 была изменена уже в исходном HEAD. Сравнение всех6469архивных
строк нашло только замену исторического указателя3.5.7→3.7.5; она отменена без
потери поздних требований. После восстановления1114087байт exact prefix,
requirements build/check24/449 и12requirements-reader tests PASS. Архив и
assertions не менялись. Первый ненастроенный запуск дал472tests/129,563с,
2failures/9errors/6skips: помимо реального prefix дефекта отсутствовали compiler/
JSON/historical-workflow fixtures. После исправления prefix и настройки actual
javac launcher, проверенной Maven org.json20240303 и исторических CI fixtures
повтор дал528/528PASS без ошибок/пропусков. Это полный LOCAL Python, не remote CI.

[Storage review](../../backup/2026-12-08-storage-review-376.json): полный contract
и четыре source diff проверены до обновления fingerprints; inventory101 и6tests
PASS,97прочих owners/все политики неизменны. Ceiling408→409 независимо проверен;
значения defaults/schema/keys не меняются. Это отдельная проверка сохранности,
не физический backup/restore.

Release migration реализована отдельно после этого Python прогона: production
меняет только ceiling408→409. Portable replay exact production/new test body
проходит74source versions335…408→409, same409 без создания отсутствующего XML,
reject334/410/schema с неизменными bytes. Прежний production на том же replay
отказал ожидаемо.74internal cases не становятся74unit-tests и не добавляются к528.
Source SHA `2ab2800edfd32732ccb1c98cc101ed50704fb94882e80b1494e0006c1a77cb0b`,
new test SHA `7172114888011e6225fd8a484e4a4ce4bb00cfa727db88b80bc0353091858bb6`.
Полный Android CI нового case и физический restore/power-loss OPEN.
После финального ceiling повторён `test_full_backup_core`:1test/2,129с PASS
с actual Java/JSON окружением. Этот повтор не прибавляется к528.
