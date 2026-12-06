# Natro / Navigator 3.7.2 — проверка выпуска

06.12.2026: **SOURCE / TEST / APK / PUBLISH PASS; FIELD OPEN**. Основная синяя карточка HUD и приборки остаётся при готовой
подсказке у поворота, если данные актуальны и элемент включён пользователем.
Целевая пара: Natro3.7.2/code208021405 и Navigator30.3.0 Natro3.7.2/code739564649.
Music8, Helper71 и HUD Speed Bridge без изменений.
[Выпуск3.7.2](https://github.com/AGKulikov/Status/releases/tag/natro-v3.7.2)
опубликован06.12.2026 в19:46МСК; предыдущая [3.7.1](../3.7.1/README_RU.md) сохранена.

Public source `dfc94a7b4da30d9a8e5d2dec2ddf6763c261767c`, tree
`e48c640589af5ff030f76162c4439e159bcb1612`, ветка `release/natro-3.7.2`.
Remote readback совпал с локальным frozen tree c46fdbd.
[Scope/checkpoint](../../tasks/2026-12-06-primary-card-persistent-372.md) ·
[Матрица приёмки](acceptance-summary.md) · [Provenance](provenance.json) ·
[Изменения Natro](release-notes.md) · [Изменения Navigator](navigator-release-notes.md).

## Поведение и границы CARD-026

Заменено только взаимное исключение основной и map карточек из23–26.11 и
соответствующая часть destination visibility guard. Ready/unready, загрузка,
выход из viewport и legacy destination-visible=false не скрывают актуальную
основную карточку. Неизвестный destination, schema/source/epoch/identity,
оригинальные ресурсы, собственный возраст данных, отмена маршрута и выключение
элемента сохраняют проверки. Метры и полное native содержимое обновляются.

Map card остаётся дополнением и сохраняет собственные placement/upload guards.
Короткий знак полос у той же точки по-прежнему не дублирует полную map card.
Новый нижний левый блок, самодельные стрелки и настройки не добавлены.
Смена destination policy не доказывает устранение отдельной потери source/owner.

F5 учитывает painted footprint основной карточки: HUD/cluster standalone и
composite blue details. Outer bounds защищены при фактическом фоне/обводке;
иначе защищается native content после availability/alpha guards. UnitColor без
непустой видимой road row не создаёт phantom obstacle. Прозрачный padding не
занимает место. Own-card exemption и counterfactual future expanded metrics guard
удалены; защищается текущая values/details area. User geometry/auto-size,
clip/fade, blink/opaque paint, MAP-040 и геоточки камеры/курсора/финиша прежние.
Optional map card уступает защищённой области, не скрывая и не перемещая основную.

Backup ceiling405 сохраняет defaults/types/materialize/explicit/effective/unknown
и namespaces. Проверены335…404→405/same405 и reject334/406/schema mismatch без
мутации. Новых persistent prefs/roots нет; физический restore остаётся OPEN.

## Источники и полный CI

[CI47673337191, attempt1](https://github.com/AGKulikov/Status/actions/runs/47673337191)
SUCCESS на указанном public source. Orchestrator
`e2756f77fb8270ea28dcad4fe853cbd52ae2d410`, tree
`0d1eb00edc144419fa3d11ec74f7371aec7aaa5c`.
[Независимый просмотр CI artifacts](independent-ci-artifact-review.json)
подтвердил hashes архивов, source/tree и следующие фактические результаты:

| Проверка | Результат |
|---|---|
| Android | 2818 tests /532XML,0failures/errors/skips |
| Python | 454 tests,0failures/errors/skips |
| Actual unsigned pair | 11 DEX composition checks PASS |
| Явный состав пары | pairRequired=true, Navigator30.3.0 Natro3.7.2/code739564649 |

Промежуточные core Python16/F5 Python18 и Android StockCard10/Diagnostics7/Backup69
не прибавляются к полному CI. Paint replay удерживает одинаковые draw inputs,
readiness cycles проверяются отдельно; это не единый end-to-end аппаратный тест.
Счётчики2816/452 предыдущей3.7.1 не подменяют текущие2818/454.

## APK и публикация

Подписанная пара проверена [независимыми инструментами](independent-apk-verification.json);
[сводка](verification-summary.json) привязана к exact source/tree и CI47673337191.

| Файл | versionCode | Размер, bytes | SHA256 |
|---|---:|---:|---|
| Natro-3.7.2-signed.apk | 208021405 | 30665458 | `245a5927c2ebff5adaaa49b96c7952ed4cc38e58b4961e8d9e4566b7b754ad04` |
| Navigator-30.3.0-Natro-3.7.2-signed.apk | 739564649 | 156456554 | `e57c3c00cd349bda4f6ed1d7fa0acab5b4dff5d81fa4f0270896ff7aab83a0eb` |

Прежний один signer, v2/v3/exactAPI28 и zipalign16KiB PASS. Cert SHA256:
`6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`.
Пакеты `ru.natro.statuswidget` / `ru.yandex.yandexnavi`, SDK/permissions и все
88Natro/102Navigator labels сверены с предыдущей3.7.1. Embedded Git revision
Natro равен public source dfc94a7b. После подписи1519/17227 CI payload entries
не изменились. У Navigator относительно previous371 изменены только manifest
и classes19.dex; native startup boundary сохранён. Все11 actual signed DEX
composition checks PASS, включая обе стороны capability17/message23.

APK/PUBLISH PASS. [Publisher47674797134](https://github.com/AGKulikov/Status/actions/runs/47674797134)
SUCCESS: commit `9f50a1af4f6f768ac5cea50b07277efa4667e856`, tree
`c5ee1deddf53eb1696e7f2d68e64d7ef76ddc36b`. Runtime source остаётся dfc94a7b.
[Анонимный readback publisher](publisher-public-channel-verification.json)
в19:46:54МСК подтвердил release471357100, draft=false/prerelease=false, exact
source tag, размеры/хэши обоих APK, package/version и прежний cert/API28/v2/v3.
Updater выбрал Natro372 среди46 и Navigator372 среди18 подходящих manifests.
[Повторный независимый анонимный download](independent-public-channel-verification.json)
в19:50:30МСК снова подтвердил фактически скачанные APK, exact hashes/sizes,
package/version, cert/API28/v2/v3, latest/source tag и updater46/18.
Получение signed APK не является физической установкой.

[Независимая инвентаризация](independent-public-inventory-verification.json):
14assets/13SHA256SUMS, public metadata совпали с подписанными inputs. Source
archive SHA256 `3e6ccf666648637beda2611c29e5f48c9f4530d3e3aad7165f1f740354d1582d`,
50589285bytes; все4954 file blobs/modes совпали с точным source tree e48c640.

Navigator packaging baseline3.5.8 отделён от previous signed3.7.1. Previous hashes:
Natro `8813a8824c308c934ec19968151fa78cb0548e34b61dcf1f720cc4349a0eee4e`,
Navigator `52d9be3f428bf813d0dad36017c1b8e0c8480a16fe995cceb3fa29b5b9b01409`.
Обновляются обе программы; один номер базового Navigator30.3.0 не доказывает
совместимость модификации. Physical install и данные пользователя проверяются
отдельно от install-over metadata.

FIELD OPEN: постоянная актуальная основная карточка и живые метры, обе карты и
масштабы/плотные развязки,30мин ведения и возвраты из фона, установка и полный
backup/power-loss/restore. Прежние отрицательные результаты сохраняются.
Crash/ANR исправление и устранение всех source/owner отказов не заявляются.
