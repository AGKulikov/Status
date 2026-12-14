# Helper 71 → unsigned SideStore IPA: scoped requirements reading

Дата: 14.12.2026 (Europe/Moscow). Задача: повторно собрать **неизменённый** Helper 71 для физического iPhone, сохранив app и Live Activity extension. Подпись выполняет пользователь через SideStore; новая функциональность не добавляется.

## Проверенная база и маршрут чтения

- Репозиторий: `/workspace/scratch/ba8743972ce4/natro-helper-sidestore`.
- HEAD и удалённый тег `natro-v3.9.1`: `6a768da31ab77921e17f7a134fe71e82c0cc384c` (проверены локально и через `git ls-remote`). На начало чтения рабочее дерево было чистым.
- `python tools/requirements.py check`: **PASS, 24 modules / 449 canonical rows, full section coverage**. Это проверка структуры требований, не приложения.
- Прочитаны `AGENTS.md`, `COMMON_RU.md`, маршрут `docs/requirements/README_RU.md`, модули REL/BASE, `UPDATING_RU.md`. В `docs/CURRENT_REQUIREMENTS_RU.md` просмотрены заголовки и все Helper/подпись/Personal Team/iPhone совпадения, полностью прочитан блок 349–445 (приоритет, актуальные уточнения, порядок обновления). Остальные автомобильные разделы не составляют функциональный аудит этой задачи.
- Whole-ledger OR-search `Helper SideStore 'Personal Team' Apple IPA подпис iPhone`: просмотрены все 228 найденных разделов в трёх страницах. Дополнительный поиск `хелпер 'Personal Team' Apple iOS '.ipa' учётн аккаунт 'Live Activity' HELPER-REL`: все 24 раздела. Совпадения `IPA` внутри Android `zipalign` исключены по смыслу, а не признаны iOS-требованиями.
- Редакция реестра: **eb55b41cc323d4fd**. Полностью прочитаны S000, S105, S113, S156; в длинных S160/S162 использованы matches и подходящие фрагменты. Прочитан GATE-061. Все GATE подряд не читались.
- Прочитаны относящиеся к Personal Team, установке, идентичности, проверкам и аппаратным границам части исходных `README.md` и `INSTALL_RU.txt` Helper71.

## Решение, которое непосредственно разрешает и ограничивает упаковку

**S105@eb55b41cc323d4fd, L2163–2175, «05.10.2026 — разрешённая публикация Helper 71»:**

> 04.10 в 18:45 МСК пользователь потребовал отдельный выпуск изменённого Helper; 05.10 в 06:39 МСК явно разрешил публикацию в публичном AGKulikov/Status, ветка feature/natro-settings-complete-20261004, и запуск Apple SDK CI.

> HELPER-REL-001: каждое передаваемое изменение Helper получает новый marketing/build номер у app и Live Activity. Прежнее утверждение «v70 обновлять не нужно» отозвано: номер установленного v70 не доказывает наличие поздних исправлений его исходников.

> Helper 71.0 / 71 содержит исправления 98e68647; bundle IDs, restoration IDs, enrollment/WAL и Personal Team entitlement policy сохранены. Android APK не обновляет iOS.

> Пользователю передан Xcode ZIP с инструкцией установки поверх тем же Team. SHA256 ZIP: 25e4497ea58dff864b906bd748c0d76ec2b12f08ef3e92db4e3e0f84f312dc5a. После очистки временного workspace восстановлен именно этот архив без изменения байтов.

> SOURCE, portable TEST, Apple SDK CI и реальный iPhone учитываются раздельно; FIELD-001 остаётся OPEN. Подписанная IPA без пользовательской iOS-подписи не обещается.

Применение: неизменённый источник из этого архива можно собрать в **unsigned iphoneos arm64 IPA** как дополнительный способ доставки того же Helper71. Marketing/build остаются **71.0 / 71** у обоих targets. Если для сборки потребуется функциональная правка Helper, она выходит из текущего «неизменённый» scope и требует нового рассмотрения HELPER-REL-001; номер71 нельзя использовать для замаскированного изменения приложения. Подготовка CI/проверки и инструкции упаковки сама по себе не объявляется новой функцией Helper.

## Применимые ID и границы

| ID / источник | Обязательство в этой задаче |
|---|---|
| REL-007 | Собственные Helper, тесты и build scripts публикуются в AGKulikov/Status. До утверждения PUBLISH проверить удалённый commit/tree против подготовленного дерева. |
| REL-008 | В git/CI/artifacts не включать пользовательские журналы, токены, Apple ID credentials, pairing material, сертификаты с закрытыми ключами, чужие APK/код и базы. Сборка unsigned не требует пользовательских signing secrets. |
| REL-010 | Артефакт соответствует конкретному проверенному и опубликованному source commit/tree. Нельзя выдать прежний бинарник за новую сборку. |
| REL-011, REL-013 | Раздельно указывать SOURCE, portable TEST, Apple SDK/device build, unsigned IPA, PUBLISH, пользовательскую подпись/установку и FIELD. Документировать фактические результаты, сохраняя открытые аппаратные дефекты. |
| HELPER-REL-001; S105 | App и extension 71.0/71; неизменённые bundle IDs, restoration IDs, enrollment/WAL, Personal Team policy. |
| ANCS-002/006/008/009/010/012/013/014; S156 | Сохранить одного владельца GATT, диагностику, обе Live Activity и управление/состояние, ограничения подключения и доверия. Не менять pair, глобальный Bluetooth, enrollment и epoch/drain правила. Побайтовое соответствие источнику — основной regression gate упаковки. |
| FIELD-001; S113/S105 | Восстановление Helper после разрыва/stopTimeout в фоне остаётся аппаратным открытым критерием. Переподпись и новая упаковка не исправляют его автоматически. |
| GATE-061; S160 | Bluetooth off/on в CONNECTING/VERIFYING_PEER/подписках должен завершаться новой эпохой после owner=0/drain, истинным READY и доставкой уведомления без второго GATT/повторного сопряжения. В этой задаче статус не закрывается. |
| CURRENT, строки415–426 | Общие owner/drain, epoch/peer, bounded retry и trust guards действуют; Helper71 не менялся. GATE-061/096 FIELD OPEN сохраняется. Новые device/CI результаты не считаются закрытием этих gates. |

REL-002 формально относится к Natro applicationId/data Android; iOS сохранение идентичности здесь непосредственно следует из **S105 и Helper71 INSTALL_RU.txt**, а не из механического переноса Android-критерия.

## Personal Team и совместимость установленного Helper

Исходные app/extension IDs: `ru.natro.kx11ancshelper` / `ru.natro.kx11ancshelper.liveactivity`. Их нельзя менять в исходнике/unsigned IPA для удобства сборки. Обе `.entitlements` исходного проекта пусты; запрещено случайно добавить APNs/Push Notifications или App Groups. Local Live Activity и extension остаются частью IPA. Исходные README и S105 прямо сохраняют Personal Team policy: foreground local ActivityKit start, без push-to-start. SideStore не добавляет этих возможностей.

`INSTALL_RU.txt` требует установки поверх тем же Team/Apple ID и теми же bundle IDs; удаление приложения/очистка данных не являются первым способом исправления подписи. Переход на SideStore не доказывает, что signer сохранит итоговый application identifier и доступ к прежнему Keychain. Поэтому нельзя обещать перенос enrollment/данных только из-за совпадающего Apple ID: сначала проверить фактические identifiers и отсутствие конфликта установки. При конфликте сохранить точную ошибку и прежнее приложение, а не автоматически удалять его. Исходник содержит device-only identity и active/pending Keychain WAL; их не экспортировать и не изменять.

## Минимальный acceptance plan

1. **SOURCE:** сопоставить исходную загрузку с SHA256 из S105; получить перечень файлов/хешей извлечённого Helper71. В подготовленной ветке все файлы приложения/extension/project должны совпадать с восстановленным источником. Зафиксировать опубликованный commit/tree; build workflow использует его, а не плавающий старый v70 path.
2. **Portable TEST:** выполнить существующий `verify-v71-personal-contract.sh` в предусмотренном им repo-контексте, не переписывая assertions ради PASS. Скрипт проверяет wire/crypto/enrollment/owner/restoration/telemetry/C5/Live Activity и Xcode Sources membership/version. Существующие executable Swift late-stop/owner regression проверки применимы в своих границах. Если fixture/path недоступен, зафиксировать BLOCKED с точной причиной; не заявлять PASS по статическому чтению.
3. **Apple SDK / device build:** сборка схемы KX11ANCSHelper для **generic iOS / iphoneos / arm64** с отключённой подписью. Исторический успешный simulator CI37184234544 (S113) не доказывает этот результат. Сохранить новый CI run, Xcode/SDK, исходный SHA и build log.
4. **IPA:** Payload содержит ровно нужный app и вложенный `PlugIns/NatroLiveActivityExtension.appex`; оба исполняемых Mach-O собраны для iOS device arm64, не Simulator. Проверить zip CRC, Info.plist bundle IDs/71.0/71/minimumOS, исполняемые файлы, extension embedding и ресурсы, Bluetooth background modes и `NSSupportsLiveActivities`, отсутствие APNs/App Groups/signing secrets. Записать размер и SHA256 IPA. Явно назвать артефакт **unsigned**, требующим SideStore signing.
5. **PUBLISH:** проверить public source commit/tree, доступность готового артефакта и совпадение опубликованного SHA/размера. Не требовать Android JKS или Apple credentials для этого этапа.
6. **Пользовательская установка:** Mac первично устанавливает SideStore по официальной актуальной инструкции; пользователь подписывает Helper71 собственным Apple Account. Проверить app+extension, фактический итоговый identifier, запуск Helper71 и работу обновления подписи. Удаление существующего Helper не выполнять как автоматический шаг. Apple Account/parings/сертификаты не отправлять в чат/git.
7. **FIELD:** после установки проверить открытие, обе Live Activity, подключение/отключение/повторное подключение, фон/заблокированный экран и сохранность существующей связи. Это минимальная проверка установки, а не закрытие полной матрицы README или FIELD-001/GATE-061/096. Полная аппаратная стабильность остаётся OPEN без соответствующих независимых результатов.

## Scope exclusions

- Нет изменений функций Helper, wire/crypto, owner/epoch recovery, управления автомобилем, ActivityKit поведения, ключей/enrollment/WAL, хранилищ, defaults/schema и миграций.
- Нет Android/Navigator/Music APK и нового выпуска пары3.9.x. REL-003/004 (Android versionCode), REL-005/006/015 (Android cert/JKS/v2/v3/zipalign), BASE Android/ECARX, Navigator compatibility gates — **N/A по отсутствию такого артефакта/изменений**, не «успешно проверено».
- Нет правок production storage owners; новый backup inventory review — N/A по scope. Существующие данные и restore/FIELD-проблемы не объявляются исправленными.
- Не требуется новая база Geely: IDs/protocol/vehicle behavior не выбираются и не меняются (REL-016 N/A).
- Нет попытки отменить семидневную бесплатную подпись или обещать автоматическое продление без ограничений iOS. SideStore signing/refresh — пользовательский путь доставки; entitlement policy прежняя.

## Документирование и статус на момент чтения

Этот файл — временный reading report, **не изменяет репозиторий/реестр**. Root интегрирует результат. По UPDATING_RU новая упаковка/результат записываются как датированное дополнение существующих REL/HELPER-REL-001 и текущего статуса, без второго канонического ID и без переписывания исторической поставки XcodeZIP. Обновить вместе ledger/CURRENT/task-report; README — только фактическую новую возможность/ссылки. После изменений: requirements.py build, check, содержательный diff; generated COMMON/modules/index вручную не править.

| Уровень | Статус этого review |
|---|---|
| Requirements structure / base provenance | PASS: check449 и remote tag выше |
| Applicable requirement selection | PASS в указанном packaging scope; не полный функциональный аудит449 требований |
| Source identity vs recovered ZIP | OPEN до отчёта root о byte/hash comparison и публикации нового commit/tree |
| Portable TEST / Apple SDK device build | OPEN до фактического выполнения для этой сборки |
| Unsigned IPA / PUBLISH | OPEN до проверки созданного артефакта и public readback |
| User signing / iPhone installation | OPEN: без пользовательской подписи не выполняется |
| FIELD / FIELD-001 / GATE-061/096 | OPEN, прежние отрицательные наблюдения не отменены |
| Android APK/signing/storage review | N/A по перечисленному scope |
