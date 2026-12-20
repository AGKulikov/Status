# Единый реестр требований Natro

> **Актуальная навигация после ревизии24.11.2026:** [действующие уточнения и статусы](docs/CURRENT_REQUIREMENTS_RU.md), [отчёт ревизии](docs/DOCUMENTATION_REVIEW_2026_11_24_RU.md), [индекс всех ID](docs/REQUIREMENT_INDEX_2026_11_24.csv).
> Текущий опубликованный выпуск —3.5.7, [протокол](docs/releases/3.5.7/README_RU.md). Записи о3.4.0/latest, ожидании прежних сборок и старых блокировках ниже описывают состояние на указанную дату.
> Исходные требования и постоянные правила сохранены. Более позднее явное уточнение заменяет конкретную прежнюю формулировку; успешная сборка не закрывает FIELD. Дата и положение записи сами по себе не отменяют требование.

## Полный реестр: исходные формулировки и хронология


**06.11.2026: Natro3.4.0 опубликована в stable/latest.** Release436867441, publisher42274377501/job128086794811 SUCCESS; все7assets скачаны и побайтно сверены. Публичный APK и natro-update.json проверены отдельно:29952608bytes, SHA256 b11462f99824478df39b486b46f4932dd300492cbb04f112b0bd05dcd8a6afce. Source f974c09df69350a48fa7ada2889bb7d727146d5c; build CI42271336453 PASS2258Android/280tool. FIELD остаётся OPEN. Прежние записи об отсутствии публикации ниже — история.


## 06.11.2026 — FILES-001…003: SOURCE/TEST/APK подтверждены для3.4.0

Source `f974c09df69350a48fa7ada2889bb7d727146d5c`, tree `7619314ef00579b9a53fd615ec88502c49d9a365` опубликованы.
CI42271336453/job128076371826 SUCCESS:2258Android/280tool,0errors/failures/skips.
98storage owners/48editors/253forms/3017labels PASS. Native UI1760×656 просмотрен;
все29новых file manager тестов и defaults migration проходят в общем прогоне.
Natro3.4.0/code208021373, 29952608bytes,
SHA256 `b11462f99824478df39b486b46f4932dd300492cbb04f112b0bd05dcd8a6afce`. Прежний signer, v2/v3/exactAPI28,
zipalign16KiB, identity/+1 против3.3.9 и1517неизменных CI payload entries PASS.
Источник, отчёты и README опубликованы; APK передаётся отдельно. Stable/latest
не меняется этой задачей. Private key не публикуется. Navigator patch exact3.3.9,
Helper прежний. FILES FIELD остаётся OPEN: реальный вход/двунаправленная передача,
KX11 WebView/USB/обрыв/low-space/restore. Прежние автомобильные gates не закрыты.
[Итоговый протокол](docs/releases/3.4.0/README_RU.md). История первого CI ниже сохранена.


### 06.11.2026 — FILES: полный CI выявил интеграционные контракты

CI42270390165/00d3b7ce:2255tests,3failed. Старые проверки сохранены:
добавлены3новых экрана в явный Back/safe-inset contract и менеджер в canonical
catalog; production включает SettingsBackNavigation и LongPressFeedback.
Текущий локальный дополнительный прогон Disk upload/defaults PASS. По DEX
референса force параметр — int0 (не Boolean); wire-type приведён точно,
добавлены3теста PUT/completion/size/cancel. SAF mkdir валидирует возвращённое имя.
Повтор полного CI обязателен; APK/FIELD пока не закрыты.


## 06.11.2026 — FILES-001…003: встроенный файловый менеджер с Яндекс Диском

USER: «Добавь в наше приложение натро полноценный файловый менеджер, а так чтобы
в этом файловом менеджере можно было подключить Яндекс диск с такой же логикой
как это работает в этом приложении». Приложен YD Browser0.5,
SHA256853e33a76c52e82d56e2288913ee2ebc123520cdac3f5437a14c8c55f51bc0e8.

| ID | Требование / принятие | Статус |
|---|---|---|
| FILES-001 | Встроенный менеджер: локальная память/USB, две панели, групповые copy/move/rename/delete/mkdir, поиск/сортировка/закладки/open/share, ZIP | SOURCE;26целевых tests PASS, полный CI/APK ожидаются; FIELD OPEN |
| FILES-002 | Яндекс Диск по логике примера: Passport password/email-code + официальный web fallback, сохранение сессии, личный Диск с чтением/записью и публичные ссылки | SOURCE/fixture TEST PASS; live login/transfer FIELD OPEN |
| FILES-003 | Нет перезаписи при конфликте, удаления недокопированного источника, ZIP traversal, открытых сохранённых паролей; отмена/прогресс; все собственные настройки в backup | SOURCE/fault TEST PASS; backup/defaults review выполнен, полный CI/restore FIELD OPEN |

Подготовка3.4.0/code208021373, после3.3.9. REL-004/005/006/007/008/009/010/011/017
сохраняются. Исходники и отчёты публикуются, чужой APK/декомпиляция/ключи исключены.
Старые автомобильные FIELD gates остаются OPEN. [Полный объём и ограничения](docs/FILE_MANAGER_YANDEX_RU.md),
[протокол выпуска](docs/releases/3.4.0/README_RU.md).


## 18.10.2026 17:34 МСК — прямая авторизация публикации 3.3.2

USER: «Подтверждаю» в ответ на конкретный запрос опубликовать подготовленные
исходники и отчёт в публичном AGKulikov/Status, затем после проверок выпустить
подписанный APK3.3.2 в канал обновлений. Это разрешение текущего диалога.
Возобновить push, полный Android CI, stable signing, exact-payload/install-over
проверки и readback опубликованных assets; прежние отказы auto-review ниже
сохранены как история. Сырые логи/дампы, чужие JAR/DEX и ключи не публикуются.
FIELD переключения и независимое скрытие крыльев остаются OPEN.


## 18.10.2026 17:08 МСК — продолжить исправление переключения и крыльев

USER: «Ну исправляй все давай». Исправить отрицательный FIELD3.3.1:
UNKNOWN при OFF, принятый без окна первый ON и OEM-диалог переноса; продолжить
локализацию крыльев по уже полученным архивам. Сохраняются CLUSTER-023/024/026,
GATE-059/066 и независимое скрытие подложек при сохранении карты/приборов.
Не выдавать UNKNOWN за FREE и не приписывать предыдущий сбой конкретной ветви
parser без исходного ответа. Проверять завершённость нового снимка, переходные
состояния и отмену повторного чтения новым ON; давать причину решения в журнале.
Не переносить основную задачу настроек, не останавливать процессы Natro/Навигатора,
HUD, ANCS и медиа. Изменения реализации проходят SOURCE/TEST/APK отдельно от FIELD.
Готовится3.3.2/code208021365 с прежней подписью и полным install-over protocol.
SOURCE внесён: public single-intent batch launch, BEGIN/exit0/fresh owner query,
переходный UNKNOWN с bounded retry и отменой новым ON. Локальные production
replay/ICU PASS; Android CI/APK/FIELD ожидаются. Точная историческая причина
UNKNOWN не объявляется установленной. Независимый hide крыльев OPEN.
[Обоснование прошивкой и тесты](docs/geely-kx11/research-2026-10-18-wings/OEM_LAUNCH_332_RU.md).
Прежние отрицательные результаты сохраняются.
Публикация3.3.2 BLOCKED: автоматический reviewer дважды отклонил push.
Указание пользователя14.10 «не забывай все исходники выкладывать на гит
и описание менять» восстановлено, но tool-retrieved разрешение reviewer
не принял как direct user message текущего диалога. Требуется подтверждение
именно публикации подготовленных файлов; обход не выполнялся.
16локальных проверок PASS, CI не запускался, APK не выдан.
[Точный локальный статус](docs/releases/3.3.2/local-verification.json).

## 18.10.2026 16:38 МСК — FIELD3.3.1: выключение приборки не прошло

USER: «Не получилось убрать с приборки». ZIP7279984283087651605, CRC/manifest SHA PASS.
В16:34:25 собственная Activity завершена, в16:34:26 close preserved DIM owner=UNKNOWN.
Код завершает OFF без restoreDim: возврат mode1/DIM[0] не выполнен.
Точный ответ am stack list не сохранён, причина UNKNOWN ещё не доказана.
Нужен адресный read-only вывод сразу после OFF, до ON/reboot; полный QNX не нужен.
Повторный ON в16:34:33 помечен manual, не объявлять его поздним автоматическим запуском.
SOURCE production без изменений; FIELD CLUSTER-023/024/026/GATE-059/066 отрицательный,
OPEN; успешная публикация3.3.1 не закрывает этот дефект.
[Разбор](docs/geely-kx11/research-2026-10-18-wings/FIELD_331_CLOSE_UNKNOWN_RU.md).


## 18.10.2026 16:30:30 МСК — 3.3.1 опубликована в stable/latest

USER уточнил: «Ну? Выложил в канал обновления?». Теперь публикация подтверждена:
release416467464/natro-v3.3.1, latest, draft=false/prerelease=false.
Publisher39131800780/job117688327590 SUCCESS. Все7assets скачаны обратно:
SHA256SUMS и побайтный cmp PASS, подпись/API28/exact CI payload проверены повторно.
Манифест stable содержит3.3.1/code208021364 и SHA APK
b12e7c21c5360b7c75fae6f0967e2f36da49ba8f55b98f804e18c37932fc05ba.
Tag указывает на source1ec7f42fbb1f877a177e16fb6432f053f3360d1a.
Helper/Navigator не менялись; FIELD OEM-диалога, десяти циклов, физической
установки и независимого скрытия крыльев OPEN. Это завершение публикации
проверенного APK, не утверждение полного соответствия active-app move mNavi.
[Машинное подтверждение](docs/releases/3.3.1/publication-verification.json).
Предыдущая запись «публикация ожидается» ниже — история подготовки.


## 18.10.2026 — проверка готовности и публикация 3.3.1

USER: «Доделал новую версию 3.3.1? Разместил ее в канале обновлений?»
На начало проверки latest/stable содержал 3.3.0; релиз natro-v3.3.1 отсутствовал.
Готовый подписанный APK восстановлен и проверен без изменения runtime:
source 1ec7f42fbb1f877a177e16fb6432f053f3360d1a,
tree 167e1e4a4215f94268926210a22be2b8cbf19bbc, CI39108683065/job117619936398 SUCCESS.
2185 Android и266 tool tests, failures/errors/skipped0; backup90owners,
settings48editors/253methods/3012labels PASS.
APK SHA b12e7c21c5360b7c75fae6f0967e2f36da49ba8f55b98f804e18c37932fc05ba,
29780576bytes. Stable signer/v2/v3/exactAPI28/identity/zipalign16KiB,
неизменный CI payload и manifest PASS; versionCode208021364=3.3.0+1.
Navigator patch совпал с3.3.0, Helper прежний; WeChat container отличается,
четыре распакованные записи совпадают. Миграция defaults проверена в CI.

Запускается прежняя схема выпуска: exact successful CI + публичный signature
handoff → draft → скачивание и сравнение всех7assets → stable/latest.
Ключи/пароли и proprietary baselines в Git не добавляются. До успешного
readback публикация OPEN. Исходники уже опубликованы; актуализируются README,
release notes, отчёт и этот реестр по REL-007/009/010/013.
CLUSTER-023/024/026/GATE-059/066: SOURCE/TEST/APK выполнены в объёме отменяемого
OFF и owner-aware DIM release, FIELD остаётся OPEN. Причина OEM-окна и полное
соответствие generic active-app move mNavi не доказаны. Независимый hide крыльев
не объявляется исправленным. Новых production storage owners нет.
[Протокол выпуска](docs/releases/3.3.1/README_RU.md).


## 18.10.2026 10:39 МСК — подготовить установочную3.3.1

USER: «Ну так доделывай». Runtime SOURCE ae7a514e67b1c5585242b348c11a8def5b67ccac
прошёл полный Android CI39106885388 SUCCESS. Готовится отдельная версия3.3.1,
code208021364, поверх подписанной3.3.0/code208021363; прежний stable signer,
Helper/Navigator без изменений. Рассмотрена миграция defaults335…363→364,
старые проверки сохранены; новый CI и подпись exact payload обязательны.
Комплект REL-015 восстанавливается из прежнего приватного резерва. Публичный
handoff будет содержать только подпись/заголовки, без ключа или пароля.
Новый APK/канал ещё не объявлены готовыми. FIELD OEM-диалога/GATE-059/066 OPEN.

## 18.10.2026 10:00 МСК — продолжить исправление переключателя (CLUSTER-023/024/026)

USER: «Жду, доделывай». В SOURCE внесено симметричное освобождение DIM:
сначала завершается только panel task/lease; отменяемая операция отзыва token
читает владельцев display через прежний read-only `am stack list`. При свободном
экране запрашивает mode1, проверяет readback и отправляет DIM(2,8,8,[0]).
Другое приложение сохраняет DIM. Неизвестный/устаревший snapshot или timeout
не разрешают изменение DIM; UI сообщает, что штатный режим не подтверждён.
Это уточняет прежний безусловный restore в CLUSTER-026, сохраняя запрет остановки
Natro/HUD/ANCS, поздних запусков и переноса настроек. Shell используется только
для чтения ownership, не для запуска/переноса/остановки задач.

OFF отменяется новым ON; удаление task перенесено из отложенного worker в текущий
MAIN event; отправка unversioned CLOSE убрана, legacy receiver проверяет enabled.
Результат авторизации ограничен panel epoch; OEM mode3 repair дополнительно
проверяет enabled перед записью. Deadline закрытия10с, owner snapshot не старше1.5с.
Новые настройки/схемы/persistent roots отсутствуют, inventory90owners без изменений.
TEST: production close replay (10циклов, поздние revoke/owner/DIM/deadline,
чужой/неизвестный owner, OFF→ON→OFF) и parser/ICU проходят; общий portable набор
collector+backup16tests PASS. Полная Android CI этой runtime-ревизии ещё ожидается.
APK: новой подписанной версии нет. FIELD: причина OEM-диалога и GATE-059/066 OPEN;
эта защита не объявляется доказанным устранением окна или найденным generic mNavi move.
[Изменения и ограничения](docs/geely-kx11/research-2026-10-18-wings/SWITCH_CLOSE_FIX_RU.md).

## 18.10.2026 09:35 МСК — проверить обратный путь DIM, не только caller

USER указывает на последовательность mode3/wake/display2 → display0/mode1
и спрашивает «У нас разве также?». SOURCE-сравнение: включение Natro повторяет
основные mode3/wake/display2 параметры; выключение закрывает свою Activity/task
и вызывает mode1, но не переносит Activity на0, не отправляет DIM(2,8,8,[0])
и не проверяет dashboard owner как прослеженная ветвь mNavi2.0. Это конкретное
различие обратной операции; прежнее объяснение только границей процессов
недостаточно. Причина текущего OEM-диалога всё ещё не доказана. Перенос основной
страницы настроек Natro на приборку, self-force-stop и ослабление FIELD gate
не разрешаются. Проверить освобождение DIM и владение экраном до изменения
алгоритма. Runtime переключателя пока не менялся; SOURCE/TEST/APK/FIELD статусы
сохраняются раздельно в отчёте ниже.

## 18.10.2026 09:26 МСК — CLUSTER-023/026: эталон — перенос активного приложения

USER: «Мнави просто переносит то на приборку то убирает с приборки без остановки
приложения»; «В мнави есть пункт меню переноса активного приложения с основного
экрана на приборку и обратно. Мы должны реализовать включение/отключение приборки
в натро по такому же механизму». Это уточняет прежнее слово «убивания»:
останавливать пакет Natro/Навигатора для обычного переключения нельзя. Не
подменять нужный пункт меню ветками запуска или перезапуска выбранного навигатора.
Сохранить процесс, HUD, ANCS, медиасервисы и центральные настройки; без reboot
и окна «Открыть это приложение на текущем экране?». Требования CLUSTER-023/024/026,
GATE-059/066 не ослабляются. Прежнее обобщение по наличию force-stop в mNavi APK
отозвано: вывод требует точного UI call chain и версии, а не совпадения строк.

SOURCE: сравнение обработчиков продолжается; runtime переключателя ещё не изменён.
Отдельно исправлен разбор screencap -h для полного известного OEM help с exit1,
без общего разрешения ненулевых кодов. TEST: 10 portable collector checks PASS;
полная Android CI ещё не выполнялась для этой ревизии. APK: нового нет.
FIELD: пользовательское фото подтверждает диалог; причина и исправление OPEN.
Дополнительный локальный прогон collector+backup:16tests PASS,34.033с;
storage inventory90owners PASS после отдельного review неизменной политики.

Уточнение после STATIC: три доступных standalone mNavi2.0 имеют одинаковый SHA.
Для «На экран водителя»/«На центральный экран» построена точная resource→handler
цепочка, но она адресует настроенный nav package; соответствие переносу
произвольного активного приложения не подтверждено. Успех shell stop/PID в машине
не наблюдался. До идентификации нужной версии/пункта не заменять переключатель
догадкой. [Полный отчёт, SHA и план](docs/geely-kx11/research-2026-10-18-wings/FIELD_0859_AND_SWITCHING_RU.md).

## 18.10.2026 05:21:21UTC — 3.3.0 stable опубликована

Release416253133/natro-v3.3.0/latest подтверждены. Publisher39100238750,
job117594848294 SUCCESS: exact APK восстановлен из CI39099592113 и public
signature handoff; все7assets скачаны обратно, SHA/cmp PASS, tag→source3a45d75.
APK3813fb212362ef054cea9410508c701b427ec174cf2c8720eae7ac6cd7e84aba,
29780576bytes, сохранён для выдачи.2184Android/266tool tests без ошибок/пропусков.
[Протокол](docs/releases/3.3.0/publication-verification.json). Это завершение
SOURCE/TEST/APK публикации, не закрытие FIELD независимого скрытия крыльев,
атрибуции renderer, съёмки на KX11 или физической install-over приёмки.

## 18.10.2026 — 3.3.0 SOURCE / TEST / APK, публикация ожидается

Окончательный SOURCE3a45d7587c099756d0ea3673fe6fe7156ec10180,
tree83167c81ae0be17ac2fcf274fb13e2c5f32f1238; CI39099592113/job117592998135
SUCCESS.2184Android/266tool tests, failures/errors/skipped0. Backup90owners
и settings48editors/253methods/3012labels PASS. Первый run39099283026 заменён
окончательной ревизией; его APK не выдавался. Повторное обнаружение partial
ZIP включено в финальный replay. Исторический display833791 даёт built-in0…3;
это совместимость parser, не новая атрибуция пикселей.

APK29780576bytes, SHA3813fb212362ef054cea9410508c701b427ec174cf2c8720eae7ac6cd7e84aba.
Stable signer/v2/v3/exactAPI28/zipalign16KiB/identity/release и неизменный CI
payload PASS;208021363=3.2.9+1. Navigator patch SHA совпал с3.2.9, WeChat
entries прежние; Helper без изменений. [Протокол](docs/releases/3.3.0/README_RU.md).
Публичный handoff содержит только подпись, не ключ. Stable/readback ещё OPEN
до отдельной проверки; FIELD wings owner/hide/сбор/install-over OPEN.

## 18.10.2026 — CLUSTER_WINGS: адресный сбор в Natro, кандидат3.3.0

До выпуска review обнаружил отсутствие wings ZIP в восстановлении списка при
повторном открытии диагностики. Добавлен latest() с NOFOLLOW/canonical guard;
replay проверяет повторное обнаружение complete и partial архивов. Первый CI
кандидата заменяется полной проверкой окончательного source, APK не выдавался.

USER: «Давай» — реализовать предложенную диагностику через существующий ADB
Natro и подготовить APK. Mac не требуется. SOURCE: отдельный wings ZIP с
NaviMode/display/layer/window/PID/UID/packages и доступными PNG, временными
границами, SHA, partial/stop semantics. Namespace built-in не подменяется
logical display2; screenshot не доказывает полный HWC. Без смены режима,
root escalation, QNX lock или перезапуска. Фото реальной приборки обязательно.
TEST: production replay проверяет чанки/CRC/SHA, ограничения, ошибки, отмену,
retention. Полная CI/подпись APK ещё OPEN до публикации протокола. FIELD
renderer/hide и приёмка на KX11 OPEN, gates не ослаблены. Нумерация3.3.0
по REL-004, code208021363 (+1). [Инструкция](docs/releases/3.3.0/README_RU.md).

## 18.10.2026 — CLUSTER_WINGS / KNOW-005: все архивы проекта и адресный план

USER: «Не останавливайся в разборе пока не разберешь полностью все архивы.
И даже если ничего а них не найдешь ты должен составить план для продолжения
поиска крыльев и кто их рисует». Разрешение пользователя на сохранение и
публикацию результатов уже дано; новое подтверждение не требуется.

Проверен конечный набор73архивных объектов (55загруженных,18прежних анализов/
инструментов,70уникальных SHA). Сверены вложения и два явно учтённых случая
шифрования с имеющимися clear counterparts. 46421запись/31663уникальных SHA
включают старые результаты: это не процент понимания прошивки. Точный перечень
и границы опубликованы; отсутствующие исторические источники не объявлены
повторно проверенными. Полный смысловой разбор всех функций НЕ заявляется.

STATIC/IMAGE: все2209ресурсных записей трёх KZB проверены по границам;
843изображения декодированы (539PNG+304ASTC6×6),46списков ссылок разрешены.
Визуальный обзор415позиций не установил совпадение с крыльями; native Kanzi,
полные mesh/state semantics и runtime owner остаются открытыми. Дополнительно
прослежены Screen GLES, C2D video, AIS, EGL queue/post, тестовые render paths,
HAB/local OpenWFD dispatch и lock-thread critical section. Уже известный
локальный composition API не выдан за новую находку. В двух поздних QNX kernel
snapshots executable PT_LOAD совпадает, различия находятся в writable PT_LOAD.

SOURCE: исследовательские документы, офлайн KZB-reader и адресный Android
owner collector; production-код не изменён. TEST: целостность/границы/SHA,
декодирование изображений,5офлайн сценариев сборщика. APK: нового выпуска нет.
FIELD: автомобиль не подключался, macOS/KX11 запуск сборщика не выполнен;
renderer/приёмный nav dispatcher/независимый hide OPEN. Gates не ослаблены.

[Отчёт](docs/geely-kx11/research-2026-10-18-wings/REPORT_RU.md) ·
[Все73архива](docs/geely-kx11/research-2026-10-18-wings/ARCHIVE_INVENTORY_RU.md) ·
[План продолжения](docs/geely-kx11/research-2026-10-18-wings/NEXT_STEPS_RU.md).
Первый адресный шаг — producer/layer и валидированная граница изображения;
очередной одинаковый полный QNX архив не является требованием. Публикация
прогресса не закрывает аппаратный вопрос или незавершённую семантику ресурсов.

## 18.10.2026 — CLUSTER_WINGS: продолжать разбор имеющихся байтов

USER: «Разобрал весь новый архив по крыльям?»; затем «Ну так продолжай разбор,
не останавливайся». Продолжение выполнено без нового запроса полного дампа.
Не подменять смысловой разбор проверкой архива и не объявлять задачу закрытой
по отрицательным результатам отдельных функций.

STATIC: разобраны шесть регистраций SOME/IP sc_qnx_vip_proxy и потребители
состояния, включая фактическую RVC camera ветвь; дополнительно проверен
приёмный callback VsomeipTestService, а его известная отправка0x00e0 не выдана
за новую находку. MAX96755 GetCustomAttr читает геометрию узлов.
Дополнительно прослежен screen-c2d: dlsym binding→blit callback→c2dDraw;
геометрия/alpha поступают от caller, связь с крыльями не установлена. Прежние31
относятся только к direct-import candidates, не ко всему графическому коду.
Четыре DSP dynamic tables восстановлены через PT_LOAD/VA с проверкой146relocations.
Точный ZIP578306 содержит976QNXentries/732ELFpaths/689uniqueSHA; прежние
977/733/690 относятся к извлечённому корпусу. Пятая прежняя parser exception
не найдена среди ELF этого ZIP; все31graphics candidate SHA совпали.

SOURCE: исследовательская документация; production-код не менялся.
TEST: таблицы/границы/релокации, происхождение SHA, ссылки и JSON.
APK: нового выпуска нет. FIELD: renderer, принимающий nav dispatcher и
независимое скрытие подложек с сохранением карты/приборов OPEN; gate не ослаблен.
[Новые ветви и точные ограничения](docs/geely-kx11/research-2026-10-17-white-bar/QNX_DISPATCH_AND_DSP_20261018_RU.md).

## 17.10.2026 21:44 МСК — BASE-DIM / CLUSTER_WINGS: разбирать уже полученный QNX

USER: «Я тебе уже скачал весь qnx, что тебе еще надо для полного разбора????».
Дополнительный сбор сейчас не нужен для продолжения статического анализа.
Проверка целостности/строк и отдельных цепочек не означает полный смысловой
разбор всего QNX. Сначала исчерпать имеющиеся ветви, не ставить новый FIELD
предусловием исследования уже полученных файлов. Исторические пробелы
подтверждения пикселей не отменены, но это отдельный этап проверки гипотезы.

STATIC: найден пропуск section-only ELF scanner. PT_DYNAMIC восстановил
динамические таблицы211ELF;685/690обработаны,5исключений явны. Графических
кандидатов31против16; все прежние наборы импортов сохранены. Проверены power/key
life_cycle_man_demo, OMX/Screen буферы libivrenderer, single-post ssplash,
общий BridgeChip loader и ещё2raw-ресурса. Независимый hide/renderer не найден.
TEST: импортный readback, SHA/ссылки; это не тест физического исправления.
APK/runtime без изменений; FIELD крыльев, белой полосы и media/title OPEN.
[Новые результаты, карта покрытия и границы](docs/geely-kx11/research-2026-10-17-white-bar/QNX_COVERAGE_2144_RU.md).

## 17.10.2026 — CLUSTER_WINGS, продолжение после вопроса21:34

USER: «Ну, разобрался?». Не описывать анализ видео/совпадение имён PA_Gauge
как готовое отключение. Продолжен STATIC маршрут реального UDS ELF: найденный
reader VehicleSpeedDigital ведёт в DA2B и sender callback SomeIPClient::sendData.
Это диагностическое использование скорости; отдельного оформления в нём нет.
Ограниченный поиск ссылок не исключает другие ветви/процессы. Новые результаты,
границы и прежняя гипотеза сохранены [в отчёте](docs/geely-kx11/research-2026-10-17-white-bar/PA_GAUGE_READER_2134_RU.md).
SOURCE runtime не изменён; TEST — хеши/ссылки/статический разбор, APK нового нет;
FIELD лишь повторно проверенные mappings из старого сеанса. Независимое скрытие
крыльев при сохранении карты и показателей остаётся OPEN; gate не ослаблен.

## 17.10.2026 21:16 МСК — CLUSTER_WINGS / BASE-DIM: видео входа и выхода

USER: «Есть новости? На всякий случай записал как появляются крылья в момент
переноса приложения и как исчезают в момент перезагрузки магнитолы».
IMG_8808/8809 проверены по SHA и разобраны визуально: крылья входят до появления
карты, на выходе карта исчезает раньше крыльев; фон клиньев и нижние цифры имеют
разные фазы анимации. Обычная круглая компоновка возвращается после ухода нижней.
Это подтверждает прежнюю поправку о выходе из навигационного режима при reboot
HU; не считать похожий пейзаж круглой компоновки уже присутствующими крыльями.
Источник/кадры/границы: [отчёт по двум видео](docs/geely-kx11/research-2026-10-17-white-bar/WINGS_VIDEO_2116_RU.md).

SOURCE review: текущая подготовка mode3/wake в Natro предшествует запуску
Activity; старый SDK разделяет запрос14, callback7, Global и UI. Это согласуется
с видео, но callsite/числовой режим текущего эпизода не записаны. PA_Gauge —
зацепка к данным приборов; теперь отдельно приоритетен контроллер/анимация
навигационной компоновки. Разные визуальные фазы не доказывают отдельный
отключаемый compositor layer. Exact renderer/независимый hide остаются OPEN.

TEST: метаданные/хеши/документация; runtime source не менялся, нового APK нет.
FIELD VIDEO подтверждает только видимые переходы, не исправление. Приёмка
требует исчезновения именно подложек с сохранением карты и нужных показателей.
Видео21:06/21:09–21:10 не синхронизировать со старым дампом20:47–20:52 либо
полосой18:48. Повтор полного QNX-сбора ради этих видео не требуется.

## 17.10.2026 20:53 МСК — FIELD3.2.9, повторная жалоба на неполный архив

USER: «Опять не все файлы скачались!», vehicle280555. CRC53/52manifest SHA PASS,
3.2.9,20:47:08–20:52:29. QNX traversal_finished=true/1079examined;965exclusions,
11payloads=9stable+2changed;4problem paths,25resolvedlinks,13slog2/10mappings.
Оба Android logs exit0:kernel2798ms/logcat1827ms; прежний timeout не повторился.
Partial bus-devices — отсутствующие remoteproc/can/rpmsg paths, вывод сохранён.
Changed procnto сохранён; DIM_Slog prefix совпал дважды, файл вырос5365636→5893358.
Две относительные library links упираются в ENOENT; их sibling .so.1 уже есть
в полном архиве. libpng.so ENOENT. Новый libclock link_changed_or_truncated
не определяет конкретную ветку проверки; предыдущая цель и её bytes уже есть.
Четыре прежних library payloads заново проверены по SHA/size в ZIP578306.
Это не все файлы и не повтор общего срыва; не ослаблять consistency/NOFOLLOW
и не требовать ещё один полный сбор ради тех же имён. Runtime не менялся:
новый дефект чтения содержимого данным архивом не доказан.
[Подробности/границы](docs/geely-kx11/research-2026-10-17-white-bar/FIELD_2053_RU.md).
FIELD QNX-RESULT-329 finite logcat/сохранение/сводка подтверждены в этом сеансе;
all-files/links, wings/white-bar и MEDIA-TOUCH/MUSIC-INFO FIELD остаются OPEN.

## 17.10.2026 19:59:12 МСК — 3.2.9 stable опубликована

Release415942351/natro-v3.2.9/latest подтверждены. Publisher39051732655,
job117451540256 SUCCESS восстановил exact APK без private key и скачал/сверил
все7assets. Tag→030cfecf377d1b0858a59eacffa2ef6aa0fa5b34. Историческое
«публикация выполняется» ниже заменено этим итогом. APK SHA d4235965c6af6910014acf40071c44691932dd8606617a2abbca83a6f2d84f2f.
[Протокол readback](docs/releases/3.2.9/publication-verification.json).


## 17.10.2026 — 3.2.9 SOURCE / TEST / APK приняты

SOURCE `030cfecf377d1b0858a59eacffa2ef6aa0fa5b34` / tree `68e6203b11c54d63ce91321fd348d913f2a9c913` опубликован и сверён.
CI 39050946770/job117449229222 SUCCESS: 2183 Android, 265 tool tests,
108 Java cases, без failures/errors/skips. Первые gesture fixtures были
неattached: run39050129259 с 3 failures заменён итоговым attached API28 тестом,
click assertions не сняты; FIT/CROP/STRETCH и 3 размера проверены.
MEDIA-TOUCH-329, MUSIC-INFO-329 и QNX-RESULT-329 SOURCE/TEST/APK закрыты; FIELD OPEN.
APK 29768288 bytes SHA256 `d4235965c6af6910014acf40071c44691932dd8606617a2abbca83a6f2d84f2f`.
Прежний single cert/v2/v3/exactAPI28/16KiB alignment,1517 неизменных CI payload
entries, package/versionCode+1, DEX media/collector и ресурс977 exclusions PASS.
Navigator patch совпал с3.2.8; Helper source unchanged. Вложенный WeChat APK
имеет те же payload entries при иной упаковке ZIP. Backup89owners и migration
335…361→362 reviewed. Новых settings нет. Signing temp удалён.
Публикация stable/readback выполняется. [Протокол](docs/releases/3.2.9/README_RU.md).

FIELD vehicle3728773.2.8 подтверждает QNX-first isolation/native links/exclusions
в данном сеансе; это уточняет прежний OPEN3.2.8, но не доказывает полный архив
или установку поверх с сохранением всех настроек. Белая полоса/крылья и новая
аппаратная приёмка остаются OPEN; gates не ослаблены.


## 17.10.2026 19:11–19:15МСК — MEDIA-TOUCH-329 / MUSIC-INFO-329 / QNX-RESULT-329

USER: повтор белой полосы, проверить перехват нажатий плеера по фото/видео;
принудительно убрать начальный «i в круге» из всех названий песен. Затем передан
архив докачки372877 с вопросом о неполноте. Это продолжение исправлений.

MUSIC-INFO-329: очищать только начальные ⓘ/ℹ, их variation selectors и отделяющие
Unicode-пробелы, в том числе без пробела после символа. Общий display Snapshot
покрывает HOME/медиапанель, шторку, статус/popup/водительскую панель, HUD/приборку.
Обычная i, внутренний символ, предупреждение⚠, artist/album и raw identity не
меняются. Требование MUSIC-027 «не меняя видимый текст» ЗАМЕНЕНО этим пунктом;
его правила сопоставления session/notification/media ID продолжают действовать.

MEDIA-TOUCH-329: пустая часть перекрывающегося контейнера не забирает DOWN
соседней видимой кнопки. Hit area follows actual glyph and screen transform,
цель 48dp/запас 8dp в пределах самого виджета; отпускание после ухода/отмена не запускает соседнюю
команду. Progress starts only on track; full-frame scrub изHA1178 superseded.
Сохранённые размеры/положение/редактор и назначения кнопок сохраняются. Runtime
регрессии должны использовать настоящий MotionEvent через proxy+frame и прямую
панель, а не только совпадения строк исходников. FIELD повтор видео OPEN.

Белая полоса FIELD-002/CLUSTER-028/DIM-WHITE-317 OPEN. В3.2.7 зафиксированы
ANR/restart plus.monjaro18:48:11, restart dimmenu18:48:15–16, Global/SDK1 и
Natro allow18:48:16.765. Sys2038 dimmenu visible/shown на display2. Это усиливает
кандидата MConfig-init: в ранее проверенных APK46.1/48 инициализация пишет1,
а при AppOp без allow делает force-stop dimmenu, возвращает allow и посылает
MediaButtonReceiver broadcast. Но журнал не доказывает выполнение этого callsite,
инициатора записи или пиксельный источник; installed version неизвестна.
Natro panel live/drawn, owner=false/2 overlapping stacks, свежих tab/center нет;
автоматически обходить OEM-priority gates нельзя. Новый crash Natro не найден,
сохранённый crash относится к3.1.3. Raw tap coordinates18:41 в журнале отсутствуют.

QNX-RESULT-329: FIELD3.2.8 подтверждает QNX-first/сохранение ZIP при15s logcat
failure. Обход1080paths завершён,966исключений,26resolved links/28readlinks,
8stable+2changed files,3unavailable paths,13slog2/10mappings.50payload SHA PASS.
Ошибки глобального inventory вне selected roots не считать недостающими regular
files. Same-size baseline не пересчитывался. Logcat source теперь recent6000
records перед allowlist, real exit/partial output; kernel snapshot идёт до него.
Это заменяет прежнюю попытку фильтровать весь буфер до tail6000: она повторно
не завершилась. Старые релевантные события за горизонтом могут отсутствовать.
QNX quotas/NOFOLLOW/exclusions977/no replay сохраняются. HU/LAN/ZIP показывают
отдельно retained files, exclusions, changed, unavailable и Android failures.

SOURCE подготовлен3.2.9/code208021362;9локальных collector/parser replay tests
PASS. Android CI/APK/FIELD ещё OPEN на момент записи. Новых settings нет;
backup335…361→362 review. Исследование/точные SHA:
[FIELD1911/1915](docs/geely-kx11/research-2026-10-17-white-bar/FIELD_1911_1915_RU.md).

## 17.10.2026 19:03:53МСК — Natro3.2.8 stable опубликована

Release415910302/natro-v3.2.8/latest подтверждены readback. Publisher39047732914
job117439745681 SUCCESS восстановил exact APK без private key и скачал/сверил
все7assets до публикации; tag→5e4f40cee990cda4f5832f7734e5e14d2140ea57.
APK/подпись/source/CI и отчёты опубликованы. QNX-COLLECTOR-328 SOURCE/TEST/APK
приняты; FIELD установки/докачки/native links/exclusions OPEN. Крылья/полоса
этим выпуском не исправлены. Историческое «публикация выполняется» заменено
этим итогом. docs/releases/3.2.8/publication-verification.json.


## 17.10.2026 — QNX-COLLECTOR-328 SOURCE/TEST/APK приняты

SOURCE5e4f40cee990cda4f5832f7734e5e14d2140ea57/tree82d94501627f5e54169eac183d0e0801dcfcc3ab
опубликован и сверён. CI39046959187/job117437547451 SUCCESS:2175Android,
265tool/108Java cases,0fail/skip. Первая сборка80f291 заменена дополнительной
проверкой/исправлением512char truncation: typed partial stdout сохраняется
полностью в пределах capture limit. Это входит в окончательный APK.
APK3.2.8/code208021361,29764192bytes,SHA7eb5b575c9f7e3ee3967b2eba9e5bb9f285b7183c4758b3724af60ce3075976c.
Прежний single cert,v2/v3/exactAPI28/zipalign16KiB,1517неизменных payload entries,
+1 version metadata относительно3.2.7,DEX и977exclusions PASS. Navigator patch
идентичен3.2.7,Helper unchanged. Signing temp удалён. Публикация stable/readback
выполняется; FIELD установки/докачки и крылья/полоса OPEN. Исторические OPEN
и local4skips выше/ниже не являются текущим результатом CI. Протокол:
docs/releases/3.2.8/README_RU.md.


## 17.10.2026 18:45 МСК — QNX-COLLECTOR-328

USER: «Ну так исправляй досборщик». Продолжение QNX-DOWNLOAD-327.
SOURCE: весь QNX этап выполняется до любых необязательных Android-команд,
включая su probe. Каждый snapshot ограничен15s transport deadline/1MiB output.
При exception/неподтверждённом exit остальные команды явно not_attempted;
автоматического reconnect/replay нет. Полученные QNX bytes и частичный stdout
остаются в завершённом ZIP. Stage/elapsed/deadline и suppressed timeout cause
сохраняются. Порядок3.2.7 «журналы до/после» заменён одним post-QNX снимком;
прежнее требование сохраняется здесь как история. 977exclusions, native links,
uncapped QNX, no vehicle writes и full-repeat сохранены. README inode исправлен.
TEST:12 focused production replay tests PASS, включая timeout/missing exit/root
probe failure/QNX failure/исключения. Полный CI/APK/FIELD OPEN до итогового отчёта.
Кандидат3.2.8/code208021361, прежние package/cert. Settings/defaults не меняются;
review335…360→361, explicit/unknown сохранены. Подробности:docs/releases/3.2.8/README_RU.md.


## 17.10.2026 18:30–18:35 МСК — полнота исследования и FIELD3.2.7

USER спросил, весь ли прежний архив разобран и все ли зацепки проверены; затем
передал system857396 и vehicle663180. Не называть целевой анализ исчерпывающим.
Оба ZIP CRC PASS,101 manifest payload size/SHA PASS суммарно. FIELD:4772paths,
10wide mappings/13slog2; identity collision /dev/shmem исправлен. Vehicle потерял
ADB на channel-log до QNX; исключения/native link dialect ещё FIELD OPEN.
Подтверждена проблема изоляции: необязательный snapshot может закрыть общую
сессию и сорвать докачку. Причина первичного ADB обрыва не установлена;60s
deadline совместим с длительностью, не доказан сообщением ошибки. Следующее
исправление должно изолировать журнал и сохранять причину/этап без повторения
неподтверждённых команд. System README alias-фраза устарела относительно journal.
PA_Gauge mapped в UDS; speed/RPM/coolant/fuel структуры найдены в initializer
старого ELF, renderer/consumer/hide не установлены. SOURCE/APK здесь не менялись.
[Полный разбор](docs/geely-kx11/research-2026-10-17-white-bar/DUMPS_327_857396_663180_RU.md).

## 17.10.2026 18:18:44 МСК — Natro3.2.7 опубликована stable/latest

Release415876139/tag natro-v3.2.7 опубликован. Publisher39044443773/job117430265859
SUCCESS восстановил exact APK из проверенного CI-кандидата без private key,
повторил подпись/API28/payload/manifest checks, скачал и побайтно сравнил7assets
до публикации. После публикации прочитаны latest/tag/digests; tag→SOURCE74058cc3,
APK29760096bytes/SHA8b8828c85542f9a126b959e77a1146d520c8cc0a395fc7f9643edcacc63c9434.
2174 Android/265tool/108Java без ошибок и пропусков, source/tree проверены.
Собственные исходники, исследования, README, release notes и протоколы в Git;
подписанный APK и source.tar.gz доступны в Release. Предыдущие записи BLOCKED
и «публикация выполняется» сохранены как история и заменены этим результатом.
QNX-DOWNLOAD-327 SOURCE/TEST/APK приняты, FIELD докачки/native link dialect и
реальная установка поверх OPEN. Полоса/крылья/OEM burst/listener остаются OPEN.
[Итог](docs/releases/3.2.7/README_RU.md),
[readback](docs/releases/3.2.7/publication-verification.json).

## 17.10.2026 — Natro3.2.7: SOURCE/TEST/APK проверены, stable publication выполняется

После явного подтверждения18:06МСК опубликован SOURCE74058cc3c3ebe6c3ae7d1d6b0f52f7ff6388081e,
tree7e1c95f4ef5a16bf2c7dc22bb534844619204e13 совпал с локальным1e31abe.
CI39043771400/job117428317776 SUCCESS:2174 Android/265tool/108Java,0fail/skip.
977исключений проверены в фактическом APK, DEX нового сборщика присутствует.
APK3.2.7/code208021360,29760096bytes,SHA256
8b8828c85542f9a126b959e77a1146d520c8cc0a395fc7f9643edcacc63c9434.
Прежние package/cert, один signer, exactAPI28/v3/v2/zipalign16KiB и1517 неизменных
CI payload entries PASS; metadata install-over3.2.6/code+1 PASS. Временные
извлечённые ключ/пароль удалены. Navigator patch равен3.2.6, Helper unchanged.
Stable-публикация и readback ещё выполняются; FIELD докачки/установки, крылья,
полоса/OEM burst/listener OPEN. Прежние блокировки/локальные SKIP — история,
не текущий статус CI. [Протокол](docs/releases/3.2.7/README_RU.md).

## 17.10.2026 18:06 МСК — подтверждение публикации3.2.7

USER: «Подтверждаю» на явный запрос публикации подготовленных исходников и
технических отчётов в публичном AGKulikov/Status для сборки APK. Предыдущий
блок разрешений снят этим подтверждением. Сырые дампы/журналы, сторонние
бинарники и ключи не публикуются. CI/подпись/remote verification выполняются
после публикации; FIELD остаётся отдельной проверкой.

## 17.10.2026 — QNX-DOWNLOAD-327: локальные проверки, публикация BLOCKED

Код419d8a3554b3022240482be277a2e0cb706aa21b/tree41a42968233093705594009e39f83b358a33606c
готов локально.Локальный unittest: Ran260tests, OK(skipped=4; JSON dependency не настроена),
0 failures/errors;108 Java cases PASS; отдельные9 QNX и10 staging tests PASS.
Проверено977исключений из обоих архивов. CI/APK/FIELD не выполнены.
Автоматическая проверка дважды отклонила git push новой ветки; второй раз —
после проверки прежних постоянных указаний на публикацию и состава28файлов.
Она не приняла прежнее разрешение как явное согласие на данную публикацию
кода/производных технических отчётов. Ограничение не обходилось. Ветку не
называть опубликованной; следующий шаг — подтверждение пользователя, затем
обычные CI/подпись/REL-006/remote verification. Прежние разрешения и требования
сохраняются; новое ограничение не отменяет их и не закрывает SOURCE/TEST/APK gates.
Подробности:[выпуск3.2.7](docs/releases/3.2.7/README_RU.md).

## 17.10.2026 17:35–17:36 МСК — QNX-DOWNLOAD-327 и исключения двух дампов

USER: обновить Natro для недостающих QNX файлов и остальных найденных ошибок;
сразу исключить уже полученное в полном и частичном дампах. Версия3.2.7/code208021360,
прежние REL-001…017/DIAG-SYSTEM-001, no vehicle writes и uncapped QNX сохраняются.
SOURCE:977верифицированных path fingerprints/size/SHA из двух архивов;
повторное чтение известного path+size исключено по явному запросу, свежий remote
SHA не заявляется. Same-size changes требуют «Повторить всё»; live logs/mappings
обновляются. Старые архивы сохранять. Новый ZIP — дополнение, не полная копия.
Native lstat/readlink доказан статически в полученном qconn; старый запрет всех
symlink targets заменён разрешением canonical selected targets через этот GET-only
путь. NOFOLLOW/S_IFREG остаются, нет fallback при denial/unknown protocol.
QNX namespace больше не подавляет разные каталоги по одному dev/inode.
Connection refused классифицируется как transport error, logs фильтруются до
среза и записываются до/после, добавлены mappings трёх наблюдённых graphics clients.
TEST:9локальных production collector/replay tests PASS; полный CI/APK ещё OPEN.
FIELD: докачка и native link dialect в машине OPEN; крылья/полоса, источник
HUD callback burst и причина отказа listener OPEN. Эти OEM-сбои не закрывать
изменением классификации или наличием файла. Исследования обоих дампов, negative
results и новый протокол сохраняются вместе с кодом.
[Подробности/хеши/gates](docs/geely-kx11/research-2026-10-17-white-bar/QCONN_LINKS_RU.md),
[крылья](docs/geely-kx11/research-2026-10-17-white-bar/VEHICLE_578306_RU.md),
[выпуск](docs/releases/3.2.7/README_RU.md).

## 17.10.2026 16:15–16:24 — отказ updater и повтор QNX RST

FIELD: IMG_8799.png показывает установленную3.2.4 и отказ собственного
updater «Подпись APK или установленной Natro не совпадает со стабильной».
Пользователь сообщил, что скачанный APK установился вручную. Это подтверждение
ручной установки со слов пользователя, не приёмка OTA/сохранения всех настроек.
Файлы3.2.4/3.2.5 отдельно проверены apksigner: один прежний стабильный сертификат.

SOURCE-причина: Android9 AOSP getPackageArchiveInfo собирает сертификаты только
при GET_SIGNATURES; Natro передавала лишь GET_SIGNING_CERTIFICATES и ошибочно
называла отсутствие SigningInfo несовпадением. SOURCE3.2.6 запрашивает оба флага,
проверяет только единственный ТЕКУЩИЙ signer против прежнего SHA256. Legacy
signatures/history не являются fallback. Пустой сертификат, несколько подписей
и чужая подпись имеют разные ошибки с указанием APK/установленной Natro.
Все hash/size/package/minSDK/version/HTTPS/Android-consent gates сохранены.
Требование: исправить штатный канал и добавить регрессию на реальном signed APK
под API28. Старый updater3.2.4/3.2.5 потребует однократного ручного install-over
3.2.6; обход подписи или удаление приложения не предлагаются.
TEST/CI/APK/FIELD3.2.6 пока OPEN. Подробности:docs/releases/3.2.6/UPDATER_ANDROID9_RU.md.

FIELD16:22:38, IMG_8800.jpeg: .15:35586 → .2:8000 SYN и ответ .2:8000 RST/ACK
через323мкс, nc Connection refused. ADB Connected127.0.0.1:5555; tcpdump2packets,
0drops; итоговый0 — статус захвата, не успешного nc. Ранее14:45 был QCONN.
Причина закрытого listener/активного reject OPEN; не объявлять это parser,
SELinux/shell privilege или промискуитетом. Перезагрузка раньше предшествовала
успеху, но не доказана как обязательное/гарантированное лечение. Пользователю
дан bounded5s probe и кнопка полного архива после QCONN; проверенного запуска
qconn из Android пока нет. Без доступного file service полный архив не снят.

## 17.10.2026 16:09 — 3.2.5 опубликована, SOURCE/TEST/APK закрыты; FIELD OPEN

Stable/latest [natro-v3.2.5](https://github.com/AGKulikov/Status/releases/tag/natro-v3.2.5)
опубликован16:08:49МСК, release415809635. SOURCE d7daff1b3807b1ba830f60f2dfd2174cec388bbb,
tree032dae00dff3f831fe1a9bec1afc26714fd59eaa. CI39034294601/job117400902131 SUCCESS:
2157 Android tests,264 tool tests,108 Java cases,0fail/skip. Native HUD preview
осмотрен; реальная runtime-подписка/таймер с инертным источником PASS.

APK3.2.5/code208021358,29678104байт, SHA256
d3fed86ca73c76d1ff10eb3a89a22a731abc50df33ab1782e0986aa164a2daf6.
Прежние package/certificate, exactAPI28/v2/v3/zipalign16KiB и1516 неизменных
CI payload entries проверены. Временные ключ/пароль удалены; Navigator patch
совпал с3.2.4, Helper не изменён. Install-over metadata не равна FIELD.

Publisher39035318992/job117403837944 SUCCESS восстановил exact APK без private
key, повторил проверки и скачал/побайтно сравнил все7assets draft до stable.
GitHub latest/tag/размер/SHA прочитаны обратно; tag указывает на SOURCE.
APK, exact source.tar.gz, README, update manifest и протоколы доступны в Release.
Запросы15:21–15:40 реализованы. Записи ниже «CI/APK ещё не приняты» сохраняют
историю и заменены этой записью для технических gate.

FIELD OPEN: реальный HUD вид/3секунды/настройка после reboot; полный QNX archive,
NOFOLLOW/полнота/свободное место; большой Safari download; настоящий install-over.
Белая полоса/крылья и физический battery warning не объявлены исправленными.
Сборщик не означает, что полный архив автомобиля уже снят.
[Протокол](docs/releases/3.2.5/PUBLICATION_RU.md), [изменения](docs/releases/3.2.5/release-notes.md).


## 17.10.2026 15:39–15:40 — вид уведомления MConfig о режиме вождения на HUD

Пользователь попросил уведомление как в MConfig и уточнил: событие брать как
у встроенного переключателя Natro, главное внешний вид. SOURCE3.2.5: белая
скруглённая плашка сверху по центру HUD, чёрное жирное название, без иконки,
показ3секунды. Параметры подтверждены layout/drawable/DEX предоставленного
MConfig48; собственная отрисовка, ресурсы APK не распространяются.
Прежний confirmed `vehicle.drive_mode`/DriveModeCatalog, новых vehicle IDs и
команд нет. Первый sample молчит, дубли не продлевают показ, следующая смена
заменяет текст и перезапускает срок. Stop/disable/unavailable убирают уведомление.
Настройка HUD `showDriveModeNotification` default=true, additive schema6 JSON;
явный opt-out сохраняется в backup. HUD должен быть включён.
Добавлены unit/runtime/native-render проверки; CI/APK/FIELD ещё не приняты
на момент этой записи. [Разбор, реализация и критерии](docs/geely-kx11/research-2026-10-17-white-bar/HUD_DRIVE_MODE_RU.md).

## 17.10.2026 15:21–15:25 — полный QNX архив и другие каналы связи

Пользователь: «скачаем всё что есть в этих каталогах (не андроид)» для будущих
разработок; затем расширил запрос на другие каналы. Требование заменяет прежний
запрет автоматического чтения найденных файлов только внутри выбранных QNX
roots, перечисленных в FULL_VEHICLE_ARCHIVE_RU.md. Прежние общие inventory и
целевой дамп остаются доступными. Android disk image/VM disks не включаются.

SOURCE3.2.5: отдельные кнопки на HU/LAN, streaming полного содержимого обычных
файлов QNX, дисковый manifest с SHA/size/ошибками, double read/stat, partial ZIP,
отмена, две временные копии. Без общего таймера/квот QNX file count/depth/size.
Другие каналы: read-only интерфейсы/VLAN/routes/neighbours/sockets/services,
списки tty/SPI/I2C/rpmsg/remoteproc и текущие журналы. `.1` AP/VP peer не объявлять
QNX `.2`; наличие канала не является доступом к файлам/исполнительной командой.
Содержимое устройств, /proc/PID, команды блокам, новые logger/службы не входят.

Большой архив экспортируется на телефон native HTTP download с короткой
cookie вместо Blob256MiB, long ranges и контролем отзыва сопряжения. Постоянный
ключ телефона не попадает в URL; server update и ADB trust не переопределяются.
Новые settings/defaults не вводятся, migration335…357→358 проходит review.

TEST: синтетический production Java wire/ZIP20MiB подheap64MiB, manifest SHA,
обрыв/partial, changed/empty/special/alias/path cases и download grant/ranges PASS.
Android CI/APK/FIELD ещё не приняты в этой записи. Полноту архива автомобиля,
доступ к другим ECU, исправление крыльев/полосы или Safari download не объявлять
подтверждёнными до соответствующего gate.
[Контракт и ограничения](docs/geely-kx11/research-2026-10-17-white-bar/FULL_VEHICLE_ARCHIVE_RU.md).

## 17.10.2026 — полоса повторилась; сравнение MConfig48 и новые QNX цели

FIELD-002/CLUSTER-028/DIM-WHITE-317 остаются OPEN: пользователь снова поймал
полосу на3.2.4 и передал system552935 + diagnostics235597. QNX33/33files и
76/76manifest SHA PASS при присутствующей полосе; этот эпизод не связан
с обязательным отказом qconn. В14:58:03 Global/SDK3→1, Natro записал allow.
PID4586/token dimmenu не изменились относительно здорового post-reboot дампа;
plus.monjaro сменился3515→11031. Инициатор сброса режима пока не наблюдён.

По запросу пользователя сравнили приложенный MConfig+48 с сохранённым46.1:
ключевой путь whiteBar/Global mode3/deny, иначеallow,1500мс/3прохода/100мс
сохранился. Отдельный MConfigInitService в обеих версиях записывает NaviMode1
независимо от whiteBar; его запускает в том числе Accessibility connect.
Это кандидат источника сброса, не доказательство выполнения в14:58 и не
подтверждение установки48 в машине. Чужие APK/DEX не публикуются.

SOURCE: исправлена проверка владельца области приборки: непересекающиеся
нижние HUD stacks больше не считаются потерей области InstrumentPanelActivity.
Точные Activity/display, неизвестная геометрия, пересечение/неоднозначность,
свежие tab/control-center и OEM приоритет остаются обязательны. Это уточнение
прежнего all-display owner gate, не whitelist OEM и не снятие остальных gates.
В текущем эпизоде tab/center после refresh неизвестны — восстановление всё
ещё запрещено; физическое исправление полосы не заявляется. Пассивный lifecycle
allowlist дополнен plus.monjaro, без управления MConfig/новых разрешений.

Пользователь предложил скачать всё QNX. Уточнение: inventory3193paths уже
получен, содержимое всех путей — нет. Нужны обычные evidence files, а не
бесконтрольные reads устройств/процессов. SOURCE collector сохраняет прежние33
цели и добавляет9 наблюдённых путей: DIM config, core/screen libraries, display
tools, PSD boot resource/config и QNX /userdata/DLT/DIM_Slog.log. Раньше DLT
искался со стороны Android; QNX DIM_Slog_Boot ZIP также обнаружены, но ещё
не получены. Это42targets, НЕ готовая полная копия QNX. Full regular-file
archive и отдельное скрытие OEM-крыльев остаются OPEN; команды/firmware writes
не добавлены. Разбор содержимого новых файлов потребует нового расширенного сбора.

TEST:8collector/parser/native-ICU replay tests и8 Java owner/lifecycle methods
PASS; storage review/88owner inventory PASS. Новый Android CI/APK/FIELD ещё
не выполнены. Старые requirements/acceptance gates не удалены.
Battery20%:14:56:12 warning_presented/accepted/presentation_confirmed по BAS;
это программный UI ack, не подтверждение пользователя, что он видел предупреждение.

Отчёты:docs/geely-kx11/research-2026-10-17-white-bar/WHITE_BAR_552935_RU.md
и MCONFIG_48_COMPARISON_RU.md в той же папке.

## 17.10.2026 — FIELD3.2.4 после перезагрузки, mappings получены; крылья OPEN

Пользователь уточнил в14:51–14:52МСК: перезагрузка была ДО успешной tcpdump
пробы14:45:45; после неё полосы нет. Нельзя приписывать восстановление QNX
режиму promisc или смешивать pre/post reboot snapshots. Root и shell до
перезагрузки получали одинаковый отказ, в присланном Android iptables запрет
не найден; первопричина сетевого отказа остаётся OPEN.

Новый ZIP833791 SHA608f4fbd20e0194034a90f2b6d726d60da282e1bfa97e86519e602f665f821c5:
CRC81entries и76manifest size/SHA PASS; QNX33files,13slog2,3193examined paths,
6wide mappings доEOF. FIELD stat `/proc` и чтения mappings3.2.4 подтверждён
для этого сбора;10 directory_open_failed и live/non-atomic ограничения сохранены.
OA_Payload подтверждён в двух процессах, но его SPI-маршрут уже был изучен,
отдельного hide крыльев там не найдено. Новая libopenwfd.so фактически загружена
wfd_be; её mask create/bind/destroy — заглушки. Не переносить вывод на любой
renderer и не менять global alpha DIM+HUD вслепую. Требование: продолжать
разбор имеющихся файлов, не требовать повторного исправного дампа без причины.
Полоса: до reboot dimmenu restart/mode3→1/allow/gates blocked; после reboot
overlay hidden. Pixel owner и физическое исправление OPEN. Battery26→25%
при thresholds20/10 не подтверждает пропуск предупреждения.
SOURCE/APK изменения поведения в этом исследовании отсутствуют.
Подробности:docs/geely-kx11/research-2026-10-16-qnx/DUMP_324_833791_RU.md.

Уточнение статуса релиза: stable natro-v3.2.4 опубликован17.10 в11:19:59Z,
release415758301, workflow39028262606 SUCCESS, tag→4db858f7337d13e917b90f2faf97787631f3a79e.
Семь assets проверены до публикации. Историческое OPEN14:18 ниже относится
к предшествующему этапу. Это не принятие FIELD всех функций3.2.4.

## 17.10.2026 — FIELD3.2.4, архив792651: снова транспортный отказ

Пользователь прислал Natro-system-7926511661466291750.zip. CRC25entries и
20manifest size/SHA PASS, SHA256bcdfbad2b6ac92923ff6db1ed1ad34d27a8bb63548b61eefca4f6c066049c46f.
Версия3.2.4 подтверждена README; Android7files сохранены,uptime312.50/313.53с.
QNX снова Connection refused наgreeting,tx0/rx32; error=qnx_bad_line — текст
nc попал в CRLF parser. Инвентарь только `/`,examined0. До исправленного
stat `/proc` не дошло; FIELD исправления остаётся OPEN, полного mappings нет.
Нельзя считать source fix подтверждённым или опровергнутым этим отказом.
Нужен read-only контроль текущего endpoint/route/UID, ожидание не обосновано.
Белая полоса/battery warning этим системным архивом не закрываются.
Подробности:docs/geely-kx11/research-2026-10-16-qnx/DUMP_324_792651_RU.md.

## 17.10.2026 14:18 МСК — статус по вопросу «Готово?»

Подписанный3.2.4 уже готов и ссылка передана; полный CI и APK gates PASS.
Публикация39027707947 восстановила точные подписанные байты без ключа,
повторно проверила APK, загрузила7assets и скачала/сверила их побайтно.
Остановка не связана с подписью: draft415758301 ещё не имеет git tag, прежний
порядок проверял tag до publish и получил404. Draft tag_name=natro-v3.2.4,
target_commitish=4db858f7337d13e917b90f2faf97787631f3a79e, APK digest совпадает.
Продолжение только этого draft по ID, без создания дубля/перезаписи assets:
сначала проверяются draft target и все скачанные файлы, затем stable publish
и точный readback tag/source. Полная проверка APK сохраняется. Канал OPEN до
финального успеха; APK готов независимо от этого этапа. FIELD по-прежнему OPEN.

## 17.10.2026 — 3.2.4 собрана и подписана прежним ключом

REL-015 исполнен: прежний сохранённый комплект восстановлен самостоятельно,
ключ/пароль не запрошены повторно и не опубликованы. После подписи временные
копии удалены, исходный приватный резерв сохранён. Прежний вывод «ключа нет»
отозван (история ниже). SOURCE4db858f7337d13e917b90f2faf97787631f3a79e,
tree6bcd0323a53d69293d75f50c92269bd733cef18d, CI39026892021 SUCCESS:
2147 Android tests,260 tool/replay,108 вложенных Java cases, без ошибок/пропусков.
APK3.2.4/code208021357 подписан прежним сертификатом; SHA-256
295d2f09ce2d50fb3fa6eb5a956fe132eb6b2f1bb229ec90d44875d26429618c.
Проверены v2/v3, API28, zipalign, label/package/min/target, +1 к3.2.3,
неизменность1516 payload entries. Navigator patch совпал с3.2.3, Helper прежний.
APK сохранён для выдачи; подробная матрица и артефактный отчёт:
docs/releases/3.2.4/README_RU.md. Это не физический install-over.

SOURCE/TEST/APK новой LAN функциональности, TXT/ZIP/дампа, updater и QNX stat
готовы по указанным проверкам. FIELD boot/Safari/ADB, экспорт, обновление,
полный QNX сбор остаются OPEN. Белая полоса и отсутствие battery warning не
объявляются исправленными; включены диагностические evidence, не доказанный fix.

Для запрошенного канала готовится отдельная stable публикация exact signed APK
и natro-update.json: public signature handoff воспроизводит уже подписанные
байты из pinned CI без передачи ключа; SHA/cert/payload/XML проверяются повторно.
Три дополнительных handoff tests и реальное побайтовое восстановление PASS.
Build permissions/read-only gates не ослаблены, старые Releases не перезаписываются.
Публикация GitHub пока OPEN до успешного readback; наличие workflow не считается
результатом. Требование REL-007 распространяется и на новые release scripts/tests.

## 17.10.2026 — 3.2.4: результат полного CI и совместимость генератора

Run39026333297/source224ee9c: полная Android testGeelyDebugUnitTest и
assembleGeelyRelease PASS, синтаксис LAN JS PASS; Navigator patch SHA-256
710af1b6fa476a5e78c3e19809a59a89de70a698135f4b296c45df98962b0f96 совпал с3.2.3.
Tool/replay259 tests: одна ошибка в генераторе natro-update.json —
hashlib.file_digest отсутствует в Python3.10 runner. Сборка остановлена до
staging/signing, этот unsigned APK не выпускается. SOURCE: потоковый SHA-256
с ограниченным буфером, без Python3.11-only API; добавлена проверка нескольких
блоков и хвоста. Повторный полный CI обязателен, gates не отключены.
REL-015: прежний комплект подписи восстановлен и проверен (см.ниже), блокера
по отсутствию ключа нет. APK/публикация stable manifest/FIELD ещё OPEN.

## 17.10.2026 — исправление ошибочного вывода об отсутствии ключа (REL-015)

USER повторно указал: все ключи уже предоставлены, читать описание проекта.
Проверки только env KEYSTORE_FILE/KEY_PASSWORD и repo/keystore.jks недостаточно.
Объявленный на этом основании блокер подписи ОПРОВЕРГНУТ: восстановлен ранее
сохранённый приватный резервный архив, SHA-256
4fb34ee8aed62dad3896d7aa6240d4066ec9b6ef3da5459bca9d7d1c4c3b7fc0;
контейнер открывается сохранённым паролем, alias status-widget-ha,
PrivateKeyEntry, сертификат совпал с REL-015. Секретные значения не выводились
и в Git не публикуются. Требование самостоятельного восстановления прежнего
комплекта не новое, оно уже действует с02.09.2026. Не запрашивать его повторно
без проверки обеих сохранённых копий. Продолжить подпись точного проверенного
CI-кандидата; новый ключ не создавать, полную проверку/подпись не подменять
одним фактом найденного файла. Получен прежний APK3.2.3 с ожидаемым SHA-256
f3b8b227911d391db175bac1106fd8279c94b23c791950ffd9c4514595a8585c.

## 17.10.2026 13:45 MSK — продолжение выпуска 3.2.4

USER: продолжить до результата. GitHub Actions после задержки появился:
run39025994748 для3197a2a, toolchain установлен, полная сборка началась.
Предыдущая запись «runs пусты» относится к моменту проверки, не к постоянному
отсутствию CI. Локальный Gradle по-прежнему недоступен; сборка идёт штатным CI.
Чтобы не подменять выданную3.2.3, candidate workflow переводится на3.2.4 /
208021357. Права contents:read, полный набор проверок и офлайн-подпись прежние;
никаких обходов разрешений/смены ключа. Defaults335…356→357 рассмотрены,
добавлен тест; CI/подпись/публикация APK/manifest/полевой install-over OPEN.
Сборка старого workflow с номером3.2.3 для новых исходников не выдаётся.
Run39025994748 завершился: Java скомпилирован,2146 тестов/2 failures — новый
UpdateActivity отсутствовал в явных навигационном и destination контрактах.
Добавлен в оба набора без удаления assertions, экран получил safe top inset.
Повторный полный CI версии3.2.4 обязателен; предыдущие27 focused tests не
подменяют эти проверки. Полноценный готовый APK на этом этапе не заявляется.

## 17.10.2026 — постоянный LAN, экспорт с телефона и канал обновления

USER: запомнить телефон после перезагрузки, автоматически запускать локальный
сервер; сохранить также явно выданное разрешение ADB. Дополнительно с телефона
снимать системный дамп, скачивать логи. Уточнение пользователя: TXT и ZIP должны
быть именно двумя существующими экспортами из настроек магнитолы, а не новым
режимом записи. Предложение включать расширенную запись вместо экспорта
SUPERSEDED этим уточнением; регистратор автоматически не запускается.

USER: канал обновления из GitHub, кнопки в настройках Natro и на LAN-странице
«Буфер обмена и файлы». Проверять наличие новой версии, скачивать и обновлять.

SOURCE (не APK/FIELD): CE хеши до четырёх доверенных браузеров, явные флаги
автозапуска и ADB, Safari localStorage вместо только sessionStorage. Boot после
разблокировки/MY_PACKAGE_REPLACED, отзыв ключей, остановка сервера отключает
автозапуск. ADB-разрешение общее для сопряжённых клиентов, не индивидуальные
роли; сохранение разрешения не включает выключенный прошивкой adbd. Старые
команды, root, сборы и установки при загрузке не повторяются. Идентичность ADB
хранится прежним механизмом; аппаратное восстановление adbd отдельно OPEN.
Ключ привязан к origin браузера: смена IP, приватный режим и очистка Safari
могут потребовать нового кода. HTTP остаётся только для доверенной сети.
Чужие LAN credentials/flags из backup архивируются, не становятся активными.

TXT вызывает DiagnosticJournal.copyForExport, ZIP — DiagnosticBundle.create;
это те же содержательные сборщики, что локальные кнопки. Уникальные временные
имена предотвращают коллизии локального/удалённого экспорта. Фоновый сбор,
проверка результата, приватное скачивание с проверкой владельца и ID. Дамп —
прежний SystemFileDump, общий RUNNING gate, прогресс/отмена и честный partial,
без перезагрузки и изменения службы QNX. В браузере скачивание до 256 МиБ;
это не ограничение самого QNX-инвентаря. Больший архив требует другого пути
выгрузки. История задания не восстанавливается после рестарта сервера.

Обновление: общий stable GitHub Releases канал, манифест natro-update.json,
versionCode строго выше установленного, package, SHA-256, размер и стабильная
подпись APK/установленного приложения проверяются. Пререлизы исключены. Две
точки входа используют один backend. Нет GitHub-токена в APK/браузере, root или
тихой установки; Android может запросить разрешение/подтверждение на магнитоле.
Генератор манифеста запускает apksigner verify и aapt для фактического APK.
GitHub Releases проверен 17.10: стабильный Natro 2.2.8, 3.2.3 не опубликован
там; наличие ветки/Actions artifact не равно каналу готовых обновлений.
Пока natro-update.json отсутствует, UI показывает «канал ещё не опубликован»,
а не ложное «установлена последняя версия». Workflow не менялся.

TEST: 27 локальных проверок LAN/core/trust/QNX/ADB/battery/media/manifest прошли;
проверки updater/export wiring статические, generator replay — с фикстурами,
это НЕ проверка реального APK/Android installer/HTTP GitHub на магнитоле.
APK: новая сборка и подпись ещё не проверены; старую 3.2.3 не переименовывать.
BUILD BLOCKER: попытка `./gradlew :app:compileGeelyReleaseJavaWithJavac --offline --no-daemon`
остановилась до компиляции: отсутствует Gradle 8.14.2, загрузка с services.gradle.org
недоступна (Network is unreachable). GitHub Actions runs для 3197a2a при проверке
пусты. Это не ошибка Java-компилятора и не успешная полная сборка.
FIELD OPEN: boot/разрешение adbd, сохранение Safari, экспорт TXT/ZIP с iPhone,
partial/cancel дампа, загрузка/отказ сети, проверенный новый выпуск и install-over
с сохранением настроек. SOURCE не означает, что уже установлено на магнитоле.

## 17.10.2026 — исправление QNX stat и повтор FIELD полосы/аккумулятора

USER: исправить сборщик; снова белая полоса, не показано предупреждение низкого
заряда iPhone. Дамп0f61705b без перезагрузки подтвердил service file/812 discovered
paths, затем qnx_bad_number на16-значном inode `/proc`; это уже не отказ TCP.
SOURCE: stat uint64 identity отдельно от bounded payload parser; неизвестная
all-ones identity не склеивает каталоги, oversized sizes отвергаются.
TEST:17 focused tests PASS, включая новый field-response replay.
APK/FIELD исправления ещё не выполнены; повторный сбор старой3.2.3 не требуется.

FIELD-002/CLUSTER-028/DIM-WHITE-317: mode1/allow и visible dimmenu подтверждены,
сами пиксели полосы и первопричина перехода режима не установлены; OPEN.
SOURCE/TEST: расширены owner-probe evidence, прежние защитные gates сохранены.
NATRO-008/BATTERY-EXACT-317: BAS45→42 приходит, текущие пользовательские пороги
и latch/gates в старом журнале отсутствуют; причина пропуска OPEN, пороги запрошены.
SOURCE/TEST: расширены threshold/latch/queue evidence, coarse source не возвращён.
Полоса и отсутствие предупреждения не объявляются исправленными этим source patch.
Исторические требования и отрицательные результаты сохраняются ниже.
[Хеши архивов, детали и проверки](docs/geely-kx11/research-2026-10-16-qnx/FIELD_20261017_STAT_AND_UI_RU.md).

## 17.10.2026 13:07 МСК — QCONN greeting получен

FIELD 17.10.2026 13:07 МСК: QNX-check-20261017-130706-32456.tar.gz SHA256 8e11bed8e587ba66fbb0114f4db3a9ef24403f873085193c4c0ca72b79c67d1c содержит точные 10 байт 51 43 4f 4e 4e 0d 0a ff fd 22 — QCONN CRLF и начальную negotiation. Прямое подключение теперь удалось; service file/чтение файлов ещё не проверены. Android uptime2835.04с, shell UID2000, маршрут прежний eth0/src198.18.34.15. Причина прежних Connection refused не установлена.
Архив gzip проверен, девять уникальных файлов полностью прочитаны.
Восемь exit_code=0, qconn exit_code=142 после ограниченного запуска;
этот код не отменяет фактически полученное приветствие.
[Подробности и границы проверки](docs/geely-kx11/research-2026-10-16-qnx/QNX_TERMINAL_20261017_RU.md).
Следующий шаг — штатный «Дамп системных файлов» Natro3.2.3 в текущем
сеансе, затем «В Загрузки/Natro» и анализ ZIP. Не ждать произвольный срок,
не менять firewall/маршрут и не перезапускать службу. FIELD полного сбора
пока открыт; новая правка терминала ещё не установлена на HU.

## 17.10.2026 — ADB-PARTIAL-OUTPUT: реализация после «Ну так продолжай»

Сохранение вывода при сбое/отмене реализовано в AdbConsoleSession/AdbShellResult:
типизированная ошибка несёт ограниченный частичный вывод и исходную причину;
общий обработчик отмены больше их не стирает. Завершение не выдаётся за успех.
Отключение transport по таймауту сохранено; повтор команды и auto-reconnect
не добавлены. Следующая операция требует явного Connect.
[Подробности реализации и проверок](docs/geely-kx11/research-2026-10-16-qnx/QNX_TERMINAL_20261017_RU.md).
SOURCE готов; TEST11/11 PASS, включая реальный таймер и200shutdown races.
Новый APK не выдан, FIELD не проверен; исходный Connection refused не исправлен
этим изменением. Настройки, storage, endpoint и QNX-протокол не менялись.
Приёмка: на HU полученный вывод виден после timeout, операция не повторяется,
Connect восстанавливает сессию; подтверждение QCONN и полный сбор отдельны.

## 17.10.2026 — маршрут подтверждён; таймаут терминала не равен отказу QNX

Фото IMG_8797: после Connect route/neigh завершились exit0; маршрут
198.18.34.2 dev eth0 table ecarx_ap_vp_route src198.18.34.15 uid2000,
сосед eth0 MAC02:00:00:00:12:02 REACHABLE. Поля совпадают с историческим
успешным доступом, но TCP8000 этим не проверен.
IMG_8796: nc дошла до 60-секундного таймаута терминала, последующие
ip-команды не исполнились из-за отсутствующей ADB-сессии.
SOURCE: Natro сам закрывает transport по таймауту и может не показать
частичный вывод; это не доказательство остановки adbd или отсутствия QCONN.
Поправка: -w30 не общий timeout; следующий контроль —
toybox timeout 5 toybox nc -w 3 198.18.34.2 8000.
Поддержка timeout на HU ещё не проверена; при ошибке сохранить вывод.
[Фото, SHA, исходники и ограничения вывода](docs/geely-kx11/research-2026-10-16-qnx/QNX_TERMINAL_20261017_RU.md).
FIELD сети получен; TCP/QCONN после reconnect и первопричина OPEN;
полный каталог/mappings BLOCKED_TRANSPORT. Код/APK не изменены.

## 17.10.2026 — прямой nc-контроль: отказ подтверждён вне сборщика

FIELD_SCREENSHOT IMG_8795.jpeg, SHA-256
`41fc7b831a6eb66162f369da6d349a9e11a1eb1523855dbaa2a06a7d41024f59`:
обычный терминал показывает Connected 127.0.0.1:5555, затем прежняя команда
toybox nc -w 30 198.18.34.2 8000 возвращает Connection refused, код 1.
Connected относится к ADB, не к QNX. Контроль выполнен; повторять его как
ещё не выполненный следующий шаг нельзя. Отказ воспроизводится без
collectInventory/qnxStage. Это не доказательство отсутствия любой косвенной
регрессии приложения и не доказательство остановленной службы qconn.

На фото нет версии/fingerprint/времени/uptime; непрерывность boot session
с DD605 не установлена. Следующий шаг — текущие ip route get 198.18.34.2
и ip neigh show 198.18.34.2 в том же терминале. Исторический успешный путь:
eth0, src198.18.34.15, table ecarx_ap_vp_route; текущий путь пока неизвестен.
Не менять маршруты/firewall и не запускать службы по предположению.
Первопричина OPEN, каталог/mappings BLOCKED_TRANSPORT; код/APK не изменены.

[Подробное свидетельство и границы вывода](docs/geely-kx11/research-2026-10-16-qnx/QNX_TERMINAL_20261017_RU.md).

## 17.10.2026 — повторный FIELD3.2.3 DD605 и аудит изменений подключения

USER: «Ничего не изменилось. Может ты логику подключения qnx поменял?»
ZIP dd60559e SHA-256
`19e85edbf690de5e56223fe33dbe93c664ef377fb2e108c3a52ae8b0190d8b4a`:
25 entries/CRC и20 manifest SHA/size проверены.
Android uptime184.25/185.28с; снова nc Connection refused до greeting,
tx=0,elapsed30мс,QNX0/33. Ожидание2–3минут не помогло; ранний старт
не установлен причиной, дальше произвольное ожидание не предлагать.

Diff3.2.2→3.2.3 подтверждает изменение порядка (каталог первым),
общей функции qnxStage и deadlines: вместо60с на этап —30с на read/write;
общий600с отменён. Адрес/порт/команда nc, openBounded, line и handshake
сохранены. Не говорить, что логика вообще не менялась.
Конкретный отказ произошёл до directory/mappings запросов и до expiry
deadline; это не доказательство отсутствия любой регрессии приложения.

[Подробный разбор и контрольный опыт](docs/geely-kx11/research-2026-10-16-qnx/DUMP_323_DD605_RU.md).
Следующий шаг: прежняя nc-команда через обычный терминал Natro в том же
сеансе; по результату разделить недоступность endpoint и различие пути
сборщика. FIELD каталога/mappings BLOCKED_TRANSPORT, первопричина OPEN.


## 17.10.2026 — FIELD3.2.3 / ZIP8283: QNX недоступен до первого запроса

Получен новый пользовательский архив8283f203, SHA-256
`5d07631b4c4de575375092749af37da84d986c886f457a04c4955f8a806edad2`.25entries/CRC и20manifest
size/SHA проверены. Подробности:
[разбор3.2.3](docs/geely-kx11/research-2026-10-16-qnx/DUMP_323_8283_RU.md).

README version3.2.3; Android7/9файлов и10graphics snapshots получены.
QNX0/33: toybox nc сообщил Connection refused на198.18.34.2:8000;
stage=greeting,tx=0. В каталоге только queued seed /,examined=0,
traversal_finished=false; mappings/processes/slog2 отсутствуют.
Полный каталог и новая логика mappings этим запуском не прошли FIELD:
статус BLOCKED_TRANSPORT, не подтверждённый дефект directory/mappings parser.

qnx_bad_line здесь — классификация LF-строки nc строгим CRLF parser.
Исходная причина сохранена; не объявлять malformed reply настоящего QNX.
Отдельное улучшение диагностики должно различать transport отказ и protocol,
сохраняя оригинальный reason; оно не является исправлением недоступной службы.

Android uptime66.69/68.29с против131.70/133.75с в прошлом успешном3.2.2.
Ранний старт службы/сети возможен, но не доказан. Следующий опыт — сбор
той же3.2.3 после2–3минут работы Android с проверкой uptime/endpoint;
при повторном отказе нужны read-only свидетельства сети/службы.

Штатные7Androidфайлов совпали с3.2.2. Наdisplay2 шесть HWC layers,
Sys2038 hidden, Natro DIM menu отсутствует; renderer крыльев не установлен.
Прикладные VA/полоса/ANCS/батарея не проверены этим system ZIP.
Проверка исходников/CI/APK сохраняется, физическая полнота QNX и остальные
открытые gates не закрываются. Код приложения/новый выпуск этим отчётом
не заявляются; исходный архив и проприетарные bytes остаются приватными.


## 17.10.2026 — PROCESS-COMPLIANCE-20261017: выполнять действующие требования проекта

USER: «Ну так веди проект в соответствии с то требованиями которые заложены в него».
Это постоянное поручение соблюдать уже заложенные требования при ведении проекта,
а не только перечислять их или обновлять документацию задним числом.

- Перед изменением сверять актуальный реестр, применимые ID и критерии приёмки.
  Не ослаблять критерий из-за отсутствия доступа к автомобилю или удобства реализации.
- В одном изменении сохранять собственные исходники, применимые требования,
  описание, существенные находки/опровержения и открытые вопросы. Исследования
  сохранять независимо от выпуска APK; частичный исторический аудит так и обозначать.
- До выдачи APK выполнять REL-006 и привязывать проверенные байты к опубликованным
  source commit/tree и CI. Отчёт проверки обязателен, одного успешного CI недостаточно.
- Завершение каждого этапа описывать отдельно как SOURCE / TEST / APK / FIELD,
  с доказательством или явным OPEN/BLOCKED и следующим необходимым действием.
  Непроверенные пункты не закрывать; отсутствие отчёта не называть доказанным дефектом APK.
- После публикации сверять удалённую ветку/коммит и состав файлов. Локальные
  материалы или намерение push не подтверждают выполнение требования Git.
  Код/ключи третьих лиц и пользовательские исходные данные в публичный Git не добавлять.

**Исполнено в этой проверке для уже выданной 3.2.3:** найден исходный протокол подписи,
отсутствовавший в проверенной удалённой ветке, и повторно проверен выданный APK.
Прежний сертификат, один подписант, v2/v3, zipalign, label/package/version и
метаданные обновления поверх3.2.2 подтверждены. Все1516 исходных ZIP entries
unsigned-кандидата побайтно сохранены; добавлены только3 META-INF файла подписи.
CI-архив совпал с GitHub artifact12090982869 по SHA-256/размеру/CRC; его unsigned APK
совпал с проверенным кандидатом. В XML422 suites:2146 тестов,0 failures/errors/skipped.
classes19.dex Navigator совпал с3.2.2: новый Navigator только из-за версии3.2.3 не нужен.

Актуальный протокол: [выпуск3.2.3](docs/releases/3.2.3/README_RU.md),
[машинный отчёт](docs/releases/3.2.3/release-report.json).
Исходный отчёт подписи сохранён отдельно без переписывания; его общий pairRequired
не является доказательством необходимости нового Navigator, см. повторное сравнение patch.
Запись08:32 и publication-audit.json остаются историей более узкой проверки.
Новый результат дополняет её; прежняя нехватка подтверждения в Git не означала
неправильную подпись APK. Исходники приложения, версия и сам APK здесь не менялись.

**Не закрыто:** фактическая установка поверх3.2.2 и сохранность настроек на KX11,
полный live QNX-каталог/mappings, renderer и отключение крыльев, остальные ранее
открытые FIELD gates. Не выполнена построчная сверка всех прежних диалогов с Git.
Это устранение обнаруженного пробела выпуска/ведения проекта, а не объявление
полного соответствия всего проекта всем требованиям.


## 17.10.2026 08:38 МСК — описание, требования и все исследовательские зацепки

USER: «А описание и требования проекта актуализируется? Все что мы находим зацепки разные?»
Это уточняет действующее правило сохранения: фиксировать не только выпуск APK,
но и каждую существенную находку, гипотезу, опровержение, отрицательный опыт,
поправку пользователя и следующий шаг сразу после исследования.
Запись включает дату, источник/доступный SHA, область применимости, силу доказательства,
что уже проверено, что осталось неизвестным и ссылку на подробный отчёт.
Менять выводы с сохранением прежнего состояния в истории; не выдавать код/CI за FIELD.

Аудит выявил рассинхронизацию: подробный HTML-разбор3.2.2 содержал сведения,
которых не было в сводных Git-документах; очередь CLUSTER_WINGS остановилась на
обновлениях14октября, metadata date оставалась13сентября; FULL_INVENTORY ещё
сообщал подготовку CI/APK. FORK_SPEC сохранял историческое имя Status Widget HA.
Исправлено документацией: карта docs/RESEARCH_INDEX_RU.md, перенос отчёта в
docs/geely-kx11/research-2026-10-16-qnx/DUMP_322_RU.md, актуальные краткие выводы
в базе и очереди, ссылки и статус3.2.3. Начальное ТЗ явно обозначено историческим;
актуальный источник требований — этот реестр. История не удалена.

Из сохранённого разбора423934bd перенесены два валидных EOF mappings wfd_be,
четыре префикса по256KiB, реальные missing lib64 paths, mask stubs конкретной
libopenwfd_qnx.so, границы Android/WFD/QDI,105 warning candidates и недостающий
display.40986. При этом первичные бинарники в этом аудите заново не проверялись:
указаны исходный отчёт, SHA ZIP и ограничения вывода. Renderer крыльев не найден.
QNX quotas из раннего HTML заменены прямым запросом16октября22:39 и SOURCE3.2.3.
Белая полоса/VA/ANCS/батарея остаются отдельными вопросами: system ZIP без
прикладных журналов не подтверждает их исправление.

Сверка охватывает названные документы и последний сохранённый разбор, не все
прошлые диалоги построчно. Все прежние52 вопроса сохранены; добавлены конкретные
остаточные задачи QNX. Код приложения и APK не меняются.

## 17.10.2026 08:32 МСК — проверка публикации 3.2.3 и постоянного правила Git

USER: «На гите все исходники и описание обновленное размещено? Ты публикуешь это там всегда?»
Подтверждено прежнее обязательное правило: после каждого выпуска сохранять в
`AGKulikov/Status` все написанные нами исходники и обновлять README, описание
выпуска и этот реестр без отдельного напоминания. REL-007/008/009/010 сохраняются.
Проверять фактический удалённый коммит, а не только локальный commit/push intent;
не утверждать «всегда опубликовано» без проверки конкретного выпуска.

При аудите исходники3.2.3 уже находились в `fix/qnx-reader-20261016`,
source `40524437fe8136b04d1404c14bcb411545bd2315`, tree `62e708214e72fef058e3fb9029fc31bdfb0e457b`.
CI39005817352 SUCCESS: Android build/unit tests, JS syntax, Navigator patch,
settings/backup inventory и tool/production replay steps успешны.
README ещё представлял3.2.2, а docs/releases/3.2.3/README_RU.md содержал устаревшее
«CI, подпись и APK — в подготовке». Эти описания актуализированы данным изменением;
прежние записи ниже сохранены как история промежуточного состояния.

Выданный APK: `Natro-3.2.3-signed.apk`, 29608472 bytes,
SHA-256 `f3b8b227911d391db175bac1106fd8279c94b23c791950ffd9c4514595a8585c`.
Повторно прочитаны manifest: package `ru.natro.statuswidget`, versionName3.2.3,
versionCode208021356; ZIP CRC без ошибок. Эти проверки и успешный unsigned CI
не заменяют отдельный протокол подписи/zipalign/install-over и полевую приёмку.
В данном аудите эти дополнительные проверки не выполнялись и не объявляются закрытыми.
`main` исторический; рабочая ветка и source commit явно указаны в README.
FIELD полного QNX каталога, mappings и крыльев остаётся OPEN.

## 17.10.2026 08:18 МСК — продолжить сборку3.2.3

USER: «Ну так продолжай собирать апк». Завершить публикацию исходников,
полный CI и подпись3.2.3/208021356 прежним ключом, проверить install-over3.2.2.
На момент запроса код и8 локальных tests готовы; публикация/CI/APK ещё не завершены.
FIELD полного QNX каталога и крыльев не считать закрытым результатом сборки.

## 16.10.2026 22:39 МСК — полный доступный каталог QNX, снятие ограничений

USER: «Сними вообще эти ограничения и давай сделаем список всех файлов и папок qnx которые сборщик увидит».
Это заменяет прежние ограничения QNX: 256 PIDs, 8 mappings, 256 KiB полного
результата, 12/32 slog2, 1/8 MiB на файл, 8/32/64 MiB суммарно, число страниц,
глубина и общий600с/stage60с. Предыдущие записи сохранены как история и в этой
части SUPERSEDED настоящим требованием. Ограничения Android/DLT к каталогу QNX
не применяются; прежние границы Android evidence остаются отдельными.

SOURCE: обход от /, включая скрытые имена, directory-only qconn GET. Список
filesystem-paths.txt и журнал filesystem-inventory.tsv содержат все увиденные
представимые пути, статусы открытия/EOF/отказа; непредставимые имена сохраняются
в hex. Не угадывать тип/размер по числовой ошибке; ENOTDIR означает только
non_directory. Содержимое произвольно найденных файлов не скачивать. Отмена,
проверка кадров, предел представимости control frame, I/O timeout30с и защита
от циклов остаются: это обработка протокола/неполноты, не квота общего каталога.
Известные dev/inode не обходить повторно. При неизвестной identity сначала
перечислить имена; повтор одинакового списка пометить как possible cycle,
без утверждения о доказанной ссылке. Необойдённые ветви явно обозначаются.

Полные mappings — независимая последовательная попытка до EOF с сохранением
байтов на диск, структурной проверкой и SHA; первоначальный probe256KiB остаётся
отдельным диагностическим свидетельством, не пределом итогового файла.
Все найденные графические процессы и совпавшие slog2 буферы без квот. Для
33 фиксированных QNX файлов — два чтения с проверкой SHA/stat без size cap.
Добавлены7 фактически наблюдённых путей из разбора3.2.2. Queue/output/trace
записываются в приватный cache/exports и удаляются после упаковки/ошибки.

TEST:8 локальных system-file-dump проверок успешны, включая production Java
replay:300 directory pages, глубина>150, скрытые/UTF8, aliases, неизвестная
identity, отказы/stat denial, повтор страниц, disconnect/interrupt,300 PIDs,
10 mappings, один>8MiB с точным SHA при64MiB heap. ZIP receiver сохранил два
артефакта по65MiB+17 (суммарно>130MiB) с точным SHA; path traversal отклонён.
Это синтетические проверки, не выполненный обход автомобиля.

Следующий выпуск3.2.3/code208021356, прежние package/cert/install-over3.2.2.
APК/CI пока в подготовке; окончательная выдача только после публикации дерева
и проверок REL-005…010. FIELD полного каталога/mappings, renderer крыльев OPEN.


## Выпуск3.2.2 — SOURCE/TEST/APK; FIELD OPEN

CI38926871638 SUCCESS; source3af18fca8b5dc8be2c81fc86eec04c2f9fbd20ab,
tree5ca6f5f36e1dbe2dbc02126b42baa83eb43551b7.2145 Android-тестов/422 suites,
252 tool tests/108 Java cases успешны,0 errors/failures/skips. APK29592088байт,
SHA2560a679034e829368ae6d4bb131859b8b0618460bd7ae28228235bc8e4fa5ca4f8.
Прежний cert/v2/v3/API28/zipalign16KiB/install-over metadata3.2.1 проверены,
1516 payload entries неизменны; новые collector markers присутствуют в DEX.
Navigator patch совпал с3.2.1, Helper не менялся. APK сохранён для выдачи.
Предыдущие записи «нового APK нет» заменены этим результатом. Физическая
проверка wide mappings/lib64 и крылья OPEN. Отчёт docs/releases/3.2.2/.

## 16.10.2026 18:46 МСК — собрать3.2.2

USER: «Ну так собирай новый апк». Цель3.2.2/code208021355, install-over3.2.1,
прежний package/cert/данные. Включить lib64 и независимый wide mappings read
из source70f29d0a57bf0d53766d31de4de9ea7b7d1d658c/tree39013f7f52276e3f58d9bc07744d6114c198531f.
Defaults335…354→355 рассмотрены, Navigator/Helper не меняются; patch сверить.
CI/подпись/публикацию фиксировать по факту; FIELD mappings и крыльев OPEN.

## 16.10.2026 18:35–18:36 МСК — исправить сбор, включая mappings

USER: «Давай и справляй прошлый сбор», «И не забудь про Mappings».
FIELD3.2.1: ZIP88d3c827, SHA256d5c726626c5e9e004e76fbeef282c4e2486700861003e7ef7775a8ae8166f0a8;
56 manifest payloads/CRC проверены,22 QNX files и12 slog2 buffers получены.
Пользователь подтвердил видимые крылья; Sys2038 скрыт в обоих Android snapshots.
Все6 mappings changed_during_read: предыдущий кандидат проблему не устранил.

SOURCE следующий кандидат:26 фиксированных путей, включая наблюдённые
/lib64/graphics.conf и3 PanelLibrary drivers; /lib копии сохраняются отдельно.
При overlap mismatch не заменять полученный хвост спорным ответом: сохранить
исходный prefix, expected/reply hex отдельно в trace. После content-invalid или
overlap mismatch — один независимый wide sequential read, до256KiB+1 sentinel,
без rewind/склейки snapshots, только прежний mappings allowlist. Оба результата
и причины сохранить; структурный валидатор обязателен. Denial/protocol failure
не обходить; общий60с stage/8 процессов/256KiB на попытку/64MiB ZIP неизменны.
FIELD для wide чтения OPEN, больший запрос сервером ещё не проверен.
TEST:7 system-file-dump tests прошли; production Java replay проверяет исходный
prefix при mismatch, отдельный полный wide snapshot, отказ/oversized reply
без продолжения повреждённого stream, прежние limits/denial/invalid cases.
APK3.2.1 остаётся прежним; следующий выпуск при сборке3.2.2, не повторная3.2.1.

## 16.10.2026 — выпуск3.2.1: SOURCE/TEST/APK; FIELD OPEN

CI38911412256 SUCCESS, source0208e154dd4892c0ead471b7339bf058b13a3278,
tree78b37cc8effec2c045b522f4a49c7d0711393d8b.2144 Android-теста/422 suites,
252 tool tests и108 Java policy/source cases успешны, без ошибок/пропусков.
APK3.2.1/code208021354,29592088байт,SHA256
c55257b3611f32d3e0a9236ae9195f4f0679f9c99f8ce6130985689f7bf105a7.
Прежний cert, один подписант, v2/v3/API28,zipalign16KiB и метаданные обновления
поверх3.2.0 проверены;1516 payload entries неизменны после подписи.
Navigator patch совпал с3.2.0, Helper не менялся. APK сохранён для выдачи.
Новый сбор на автомобиле, фактические slog2 mode/bytes и целостность mappings
остаются OPEN; крылья не объявляются устранёнными. Протокол:docs/releases/3.2.1/.
Исторические записи «новый APK ещё не собран» ниже заменены этим результатом.

## 16.10.2026 16:51 МСК — собрать APK3.2.1

USER: «Собирай апк». Выпустить3.2.1/code208021354 поверх3.2.0 прежним
package/cert, без очистки данных. Исправления QNX из опубликованного tree
7a87cdc1426507d73ff85396c9af30b513c18ddb. Новый source/CI/подпись фиксируются
по факту. Прежние defaults сохраняются, миграция335…353→354 рассмотрена явно.
Navigator/Helper не меняются; compiled Navigator patch сверить с3.2.0.
Полные тесты, публичные исходники/описания и release verification обязательны.
Успех сборки не является доказательством устранения потерь mappings или крыльев.

## 16.10.2026 — исправить сбор QNX по дампу dad3c5be

USER: «Ну так исправляй скорее». Выпущенная3.2.0 остаётся неизменной;
новый APK ещё не собран. SOURCE-кандидат для следующего выпуска3.2.1:
- Slog2: только существующие разрешённые имена, принимать QNX S_IFNAM0x5000
  наряду с S_IFREG0x8000. Остальные типы отклонять, исходный stat сохранять
  также при отклонении. Не расширять обычный firmware allowlist/типы.
- Лимит12 относится к выбранным поддерживаемым объектам, а не отказам stat/open;
  максимум128 имён/64 directory pages/60с остаётся. Приоритет process-specific
  журналов перед display, чтобы display buffers не вытесняли wfd_be.
- Mappings: при полном2048-byte блоке продолжать от конца последней полной
  строки; повторно получаемый хвост проверять на совпадение. Изменение overlap,
  EOF с незавершённым хвостом и отказ сохраняют partial/invalid, не успех.
  Это кандидат против наблюдаемой потери частей строк, не доказанный FIELD fix.
  Служебные GET кадры не меняются; trace offsets могут перекрываться намеренно.
- Никакого launcher/devctl/as/ctl, restart, mount, write или обхода отказов.
  Прежние лимиты bytes/time, приватный явный экспорт и отсутствие новых настроек.

FIELD: новый дамп3.2.0 получил22/22 QNX файла;6 mappings повреждены;
12 slog2 объектов отвергнуты not_regular, wfd_be пропущен по лимиту.
Типы отклонённых объектов в3.2.0 не записаны, S_IFNAM — проверяемое объяснение,
а не уже измеренный mode конкретной машины. Пользователь подтвердил крылья
при скрытом Sys2038 в предыдущем дампе4c16f9a5. plus.monjaro — ранее
идентифицированный MConfig+, не новая находка и не доказанный renderer.
SOURCE/TEST/APK/FIELD разделять; детали: docs/geely-kx11/research-2026-10-16-qnx/README_RU.md.

## Выпуск3.2.0 — SOURCE/TEST/APK; FIELD OPEN

Правильный номер по REL-004:3.2.0/code208021353. CI38635938599 SUCCESS;
build source6597996c9ff0342f023eb0667b7642df589a9c42,
tree db1a4ad89a7d846ccecebccbed1d11985d387b7c.2143 Android-теста/422 suites,
252 tool tests успешны,0 failures/errors/skips. Скачанные ZIP hashes сверены.
APK29592088байт SHA2560062dab216dfa0a8e6c4cc4a47e1e583f5a2978d09ab8a665d50e6eec6ea061b.
Stable cert/v2/v3/API28/zipalign16KiB/install-over metadata3.1.9 проверены;
1516 payload entries после подписи неизменны. В DEX подтверждён новый collector.
Navigator patch совпал с3.1.9; Helper не менялся. Исходники и исследования
опубликованы build/qnx-graphics-320. Отчёт docs/releases/3.2.0/.
Новый сбор на машине, renderer крыльев и причина порчи mappings остаются OPEN.

## 14.10.2026 — исправление номера выпуска по REL-004

USER: читать требования; после3.1.9 выпускать3.2.0, а не3.1.10.
Предварительные записи3.1.10 ниже ЗАМЕНЕНЫ этой записью; APK с ошибочным
номером не собирался и не выдавался. Цель3.2.0/code208021353, stable cert,
проверка install-over3.1.9 и публикация исходников/описаний обязательны.
Восстановлен точный Git tree a5921cdf4749b0158745189a69105c87df2de561;
версия исправляется до запуска CI. Проверку номера добавить первым шагом CI.

## 14.10.2026 17:17 МСК — продолжить разбор нового дампа3.1.9

FIELD:22/22 QNX,92 PID,6 mappings; прежний inventory обрыв устранён.
Выявлен новый дефект: повреждённые mappings отмечались read/collected_snapshot.
SOURCE: проверка структуры маркирует read_content_invalid, сохраняет bytes,
не мешает следующим PID.7 replay tests OK,6/6 реальных snapshots отвергнуты.
Первопричина повреждения, чтение QNX slog2 buffers, renderer/hide крыльев OPEN.
Новая Android сборка и FIELD для gate не выполнялись. Не выдавать правку
статуса за восстановление данных. Протокол:docs/geely-kx11/research-2026-10-14-dim/DUMP_319_RU.md.

## 14.10.2026 15:21 МСК — расширенный сбор и исправление потери metadata

Прямая команда пользователя: подготовить расширенный сбор и исправить прошлый
неполный сбор. Кандидат3.1.9/code208021352, прежний package/cert/данные; Helper
и Navigator не меняются. Новый код готовится, CI/APK/FIELD до проверки OPEN.

- Inventory-first: до256 exefile, затем до8 графических mappings по256KiB;
  wfd_be/sc_qnx_vip_proxy включены в выбор. Усечение не останавливает следующие
  процессы; при protocol/transport failure сохранить валидный префикс и явно
  отметить оставшееся, не продолжать повреждённый stream.
- 22 фиксированных QNX файла (вместо11): graphics dependencies/configs и два
  ранее наблюдённых recovery/guest logs. Без произвольной загрузки найденных
  путей, памяти, cmdline/environment, driver lock, setter/режимных команд.
- Android display/layer names/clock; bounded DLT inventory текущего каталога,
  затем до4 свежих dlt/log/txt, хвост до2MiB. Явные offsets/stats/local SHA,
  live non-atomic, не выдавать за полный/неизменный журнал. Отказы не обходить.
- Ручная метка обычного/навигационного режима без автоматического переключения.
  UI описывает состав, лимиты и чувствительность. Прежние600с/64MiB и retention2.

Подробные границы и regression gates: docs/releases/3.1.9/SOURCE_REVIEW_RU.md.
Отключение крыльев НЕ реализовано и не объявляется исправленным этим выпуском.

## 14.10.2026 — архивный путь QNX DLT

Проверка12 доступных ZIP не дала точных blending-сообщений в1051 текстовых
entries. Исторические dlt_logadapter.conf и Android init.logqnx.sh указывают
штатный сбор graphics logs и /mnt/userdata/DLT. Это кандидат bounded read-only
inventory, не подтверждённая текущая доступность и не основание запускать
скрипт экспорта/менять log mask. Старый recovery dump display2/3 не связывать
с текущей белой полосой или крыльями без evidence. Подробности OPENWFD_COMPOSITION_RU.md.

## 14.10.2026 — продолжение пути прозрачности

STATIC: прослежены transparency/global alpha до QDI blend property и DS setter;
найдены встроенные сообщения с src_layer/dest_layerid/iTransparency.
Это не идентифицирует крылья, но сохраняет версию единого слоя с прозрачным
центром. Следующий кандидат — уже записанные сообщения QNX без изменения
log mask/driver state. Runtime доказательства отсутствуют, acceptance OPEN.

## 14.10.2026 — ограничение диагностического composition query

STATIC проверка выявила: GetDisplayCompositionInfo требует client type2 и
locked driver. Не включать этот API как пассивное чтение в автоматический
сбор Natro; не блокировать драйвер и не подменять тип клиента для исследования.
Продолжать статический разбор и существующие read-only metadata. Подробности
в OPENWFD_COMPOSITION_RU.md; отключение крыльев остаётся OPEN.

## 14.10.2026 — проверка единого прозрачного слоя крыльев

Пользователь уточнил: оба крыла могут быть одним слоем с прозрачной серединой.
Версия остаётся OPEN; один LA_GVM pipeline её не исключает. STATIC: сопоставлены
TRANSPARENCY_ENABLE/GLOBAL_ALPHA и чтение их через GetDisplayCompositionInfo.
Никаких команд на машине, изменений alpha или нового APK на этом этапе нет.
Отчёт: docs/geely-kx11/research-2026-10-14-dim/OPENWFD_COMPOSITION_RU.md.
Acceptance прежний: скрыть OEM крылья, сохранив карту и штатные предупреждения;
наличие generic alpha API не закрывает этот gate.

## 14.10.2026 14:45 МСК — пользовательский дамп3.1.8 проверен

Новый ZIP1c4ac026…: CRC и20 payload hashes/размеров сверены. QNX11/11 получены
двойным чтением, свежий variant.cfg=KX11_HIGH. Android7/9, альтернативные пути
модуля недоступны. Directory/exefile работают,25 PID сохранены. Mappings screen
превысил наш64KiB limit (65537 bytes), это не отказ доступа; prefix не сохранён
и дальнейшие PID не прочитаны. Требуется сохранить bounded/truncated mappings
и отделить inventory от этой фазы. Нового APK/патча в этом отчёте нет.
Новые4 graphics ELF получены и первично разобраны; telltale — test application,
OpenWFD client/server сами по себе не доказывают владельца крыльев. Принимающий
nav dispatcher/независимый флаг и полная process metadata остаются OPEN.
Отчёт:docs/geely-kx11/research-2026-10-14-dim/DUMP_318_RU.md.

## 14.10.2026 —3.1.8 собран, подписан и сохранён; FIELD OPEN

Source18520800dd0a91e10c2daa2e2aaf9778e24948a9,
tree88ad65bb156372654bc44793d2d81a6e018e1be5, CI38533352012 SUCCESS.
2141 Android tests/422 suites,246 tool tests,108 Java policy/source cases;
0 failures/errors/skips. ZIP digests и XML totals сверены независимо.
APK3.1.8/code208021351 SHA256
d8936d3329b3bba15aac44a4c2feceb1370be4c48fd3d9d008ed20f43d2794e6.
Stable cert/v2/v3/zipalign16KiB/+1 поверх3.1.7 проверены,1516 payload entries
после подписи неизменны. Navigator patch совпадает с3.1.7; Helper не менялся.
Результат metadata участвует в UI complete, частичный этап не скрывается.
Новый QNX process path и11 файлов требуют пользовательского системного ZIP;
OEM-крылья не объявляются исправленными. Протокол:docs/releases/3.1.8/README_RU.md.

## 14.10.2026 08:55 МСК — расширенный QNX-сбор и APK3.1.8

Пользователь одобрил «Ну давай, собирай» после предложения собрать graphics
executables и read-only связь процессов с библиотеками. SOURCE:11 фиксированных
QNX файлов вместо6, включая variant.cfg, openwfd_server/openwfd_telltale/screen
и libopenwfd_qnx.so из реального старого inventory. Только после файлов —
ограниченный каталог /proc, exefile до256 PID, mappings до8 выбранных graphics
процессов. Ни cmdline/environment, ни память/as/ctl, ни launcher/devctl не читаются.
Произвольные найденные пути не становятся автоматически разрешёнными файлами.
Процессный snapshot отдельный, однократный и неатомарный; не выдавать за двойную
проверку обычных файлов. Отказ не обходить, частичные результаты сохранить.
Общий dump budget600с вместо180, обычная консоль60с, QNX file/process stage60с.
Лимиты8MiB/file и64MiB/ZIP, явный экспорт и отмена сохраняются. Новых настроек нет.
Версия3.1.8/code208021351; reviewed defaults335…350→351. Build/sign/FIELD результаты
фиксируются после проверки. Крылья не объявляются исправленными этим сборщиком.

## 14.10.2026 — дополнительный поиск firmware по поручению пользователя

На «Проверяй и ищи тогда» проверены сохранённые архивы и дополнительный IPCP
архив вне прежнего inventory. vdh-qnx-boot.img установлен как QNX6 persist:
оба superblock CRC верны, 17/17 inode достижимы, /.boot пустой; это не найденная
прошивка DIM. В IPCP QNX_FILES=0 вследствие Connection refused; проверены
внешний каталог и каталоги 10 APK. Исторический variant.cfg=KX11_HIGH подтверждён,
но не подменяет свежий снимок. Receiver и независимое отключение OEM-крыльев
остаются OPEN. Приложение/прошивки не изменены, APK не пересобирался.
Источники, SHA256, ограничения и точные следующие цели:
docs/geely-kx11/research-2026-10-14-dim/FIRMWARE_SEARCH_RU.md.

## Выпуск3.1.7 — SOURCE/TEST/APK; FIELD OPEN

Подписан Natro3.1.7/208021350 из source097af8b880ac56a0c179e0e9af0a2270230a5cf5,
treec9e43fa7b3a1f2c686a35f730f56cf838d3f676b. CI38514899594 SUCCESS:
2140 Android tests/422 suites,246 tool tests,108 Java policy/source cases;
0 failures/errors/skips. XML и artifact digests проверены независимо.
Первый CI38513092817 остановился на пропущенных imports новых тестов; его
результаты не использованы. Исправленные imports включены в build source.

Прежний один сертификат, v2/v3/API28, zipalign16KiB и upgrade metadata поверх
3.1.6 проверены;1516 payload entries неизменны. APK SHA256
fc2db6c080b491a0e9132d3fc074a23d15d0f6e361f2ab910db88f3d243bc273.
Navigator patch побайтно совпал с3.1.6, Helper не менялся. Отчёт/проверки:
docs/releases/3.1.7/. Установка, исчезновение белой полосы и отсутствие повторов
заряда на KX11 ещё требуют полевой приёмки. Новый разбор QNX не является патчем
крыльев; receiver/отдельное отключение остаются OPEN.

## 14.10.2026 — повтор полосы, точный заряд и продолжение крыльев

Пользователь повторно поручил продолжить разбор «крыльев» и исправления после
сообщения о белой полосе и предупреждениях одновременно из обычного канала/ANCS.

- BATTERY-EXACT-317 SOURCE: оба локальных порога используют только свежий целый
  процент от BAS/Android/direct HFP с совпадающей provenance snapshot. Helper/
  coarse HFP не вызывают и не перевооружают предупреждение. Смена источника при
  том же проценте учитывается; очередь перед показом повторно проверяет уровень.
  Прежние persistent latches, гистерезис2%, настройки и ANCS transport сохранены.
  Новый диагностический маршрут local_exact не раскрывает содержание ANCS.
  Отдельное системное ANCS-сообщение не блокируется по предположению; его дубль
  не установлен содержимым доступного журнала. FIELD OPEN.
- DIM-WHITE-317 SOURCE: только в NaviMode3 AppOp меняется с deny на ignore, что
  в AOSP9 скрывает overlay без жёсткого отказа addWindow. Legacy deny мигрирует
  через начальную запись/readback. Mode1/unknown/выключение возвращают allow.
  Приоритет штатного меню, точный owner display и свежие callbacks обязательны.
  Перезапуск DimMenu/3→1 в журнале3.1.6 подтверждён; его причина и устранение
  физической полосы не доказаны. Это уточняет реализацию прежнего «deny»,
  но не отменяет ограничение только mode3. FIELD OPEN.
- DIM-RESEARCH-20261014: CRC/SHA/размеры13 файлов свежего системного дампа
  проверены. sysfs связывает ttyHS2 с0x890000/QUP4. Поток MAX96755_QC_0 выбирает
  variant, инициализирует сериализатор через ser4, закрывает порт и завершается;
  постоянный nav receiver/отдельный renderer крыльев здесь не найден. Предыдущие
  пробелы «нет библиотек» и «нет ttyHS2 mapping» уточнены новым свидетельством.
  Физическое отключение крыльев и принимающий dispatcher остаются OPEN.

Изменения/проверки: docs/releases/3.1.7/SOURCE_REVIEW_RU.md;
исследование: docs/geely-kx11/research-2026-10-14-dim/README_RU.md.
Кандидат3.1.7/code208021350 сохраняет пакет, stable signing и upgrade contract.
Defaults/ключи не изменены; явная миграция335…349→350 прошла source review.
Подписанный APK и полный CI пока не объявляются; итог фиксируется отдельно.

## 13.10.2026 19:38 МСК — QNX-дамп, нижняя полоса и понятное сохранение

Пользователь подтвердил реализацию: расширить существующий дамп прежним qconn
сбором, добавить независимое отключение синей нижней полосы и проверить узкие
колонки/сохранение списка «Все приложения». Общий редизайн сначала согласовать.
SOURCE: GET-only QNX через существующий ADB и фиксированный endpoint; 6 целей,
двойное чтение, SHA локальный, 25 секунд внутри общего60-секундного бюджета.
Android9 целей сохранены; добавлены bounded sysfs/dmesg сведения ttyHS2.
Нет перезапуска служб, firewall/remount/записи прошивки. Download/Natro остаётся
явным действием пользователя после сбора (чувствительные файлы, не автопубликация).
SOURCE: bottomFadeEnabled в options NAV_MAP, default true сохраняет старый вид;
false убирает только нижнюю vignette. Сохранять в copy/JSON/backup/миграции пресета.
SOURCE: «Все приложения» без дополнительного rail; корневой footer «Сохранить»,
вложенный «В общий черновик», объяснение необходимости итогового сохранения.
Отмена/конфликт/ошибка commit сохраняют прежнюю защиту. Это не автосохранение.
Локальные replay проверки отдельно от полного Android CI/APK/KX11 acceptance.
Полный визуальный аудит всех экранов и аппаратная приёмка остаются OPEN.

## 13.10.2026 — продолжение поиска DIM receiver: QNX panel route

По просьбе продолжить поиск проверены display-конфигурация, UART passthrough и
шесть дополнительных архивов. DIM+HUD QDI1 связан с MAX96755_QC_0_UART;
получатель ttyHS2 и отключение «крыльев» остаются OPEN. Старые QNX-снимки требуют
сверки с текущей кастомной прошивкой. Добавлен пропущенный32-й архивный отчёт
QNX graphics за12октября; прежний аудит31 не означал абсолютную полноту.
Доказательства/хеши/следующий read-only сбор:
docs/geely-kx11/research-2026-10-13-dim/QNX_PANEL_ROUTE_RU.md.
Production-код, APK и физические gates без изменений.

## 13.10.2026 — аудит публикации разборов за12–13октября

Пользователь разрешил публикацию отчёта/требований в AGKulikov/Status и потребовал
проверить все разборы последних двух дней, включить их в базу и указать дальнейший
путь. В удалённой ветке подтверждён efc8229a: последний driver/MCU и3.1.4 уже есть,
но накопленные update/Virbox/settings/DIM отчёты отсутствовали. Добавлены31 отчёт
из8 найденных архивов с исходными/публикуемыми SHA256, индексом тем и уточнениями
устаревших выводов: docs/geely-kx11/research-2026-10-12-13-archive/README_RU.md.
Это аудит исследований кастомной прошивки/DIM данного проекта, не всех бесед.
Ключи упаковки из2 строк исключены; бинарники/сырые логи/массовый байткод не
публикуются. Источники остаются в архивах, на которые ссылается манифест.
Production-код/APK не меняются. Полный receiver и физический патч «крыльев» OPEN.

## 13.10.2026 — фактический системный дамп, Git и голубой край карты

- DIAG-SYSTEM-001 FIELD PARTIAL: пользователь прислал Natro-system-66f50cd7-dd2a-4266-b2c6-ec89fa1cde63.zip из Natro3.1.4. Получены7/9 целей, access=su_0; ZIP CRC и SHA256 всех7 файлов проверены. Основной /vendor/lib/modules/dim_dtc.ko получен; два пропуска — альтернативные пути того же модуля, absent_or_inaccessible. Это подтверждает сбор файлов на этой системе, но не способ передачи ZIP, полный Safari acceptance или отсутствие повторного crash.
- DIM-RECEIVER-20261013: продолжить принимающую цепочку с привязкой к кастомной прошивке и нашим дампам. Driver TX ttydim→ttyHS2 прослежен. MCU A .text/.rodata совпали с ранее полученным ELF; его process_command обслуживает отдельный SPI-протокол. Получатель навигационных14/8 и управление только «крыльями» остаются OPEN. Отчёт: docs/geely-kx11/research-2026-10-13-dim/.
- GIT-VERIFY-20261013: пользователь потребовал проверить публикацию требований и исходников. Удалённая ветка feature/system-file-dump-20261013 проверена через ls-remote/fetch:5420389a содержит release docs и требования, source28bc0998 является её предком. Локальный индекс побайтово совпал с опубликованным деревом перед синхронизацией HEAD. Новые результаты публикуются отдельно, без пересборки APK.
- MAP-BOTTOM-TINT-001 OPEN: пользователь не хочет голубую полосу по низу карты, фото C76DA166-EE4E-43F7-A01D-D5D84A016A88. В исходниках3.1.4 drawMapVignette использует backgroundBottomColor для нижней кромки; fadeEdges по умолчанию true, отдельного UI для него нет. transparentBackground отключает фон панели, но не эту кромку. Текущий обход: Панель приборов→Фон→Нижний цвет градиента→чёрный→Применить; цвет исчезнет, затемнение останется. Полное отдельное отключение эффекта не объявляется реализованным. Не путать edgeBlurEnabled («Размыть края карты») с fadeEdges, штатной белой полосой или нижними «крыльями». Менять пользовательские настройки автоматически в этом исследовании не требуется.

Этот раздел дополняет, а не удаляет предыдущие статусы. Код приложения и ранее выпущенные APK в данном изменении не меняются.

## Выпуск3.1.4 — SOURCE/TEST/APK; FIELD OPEN

Собрана и подписана пара из28bc0998d665846b501dd9f5672e3e5189c943e6,
tree b604333452a1c64723f3c837db7dac69d5e4bb0f. CI38419616861 SUCCESS:
2131 Android tests/422 suites,243 tool tests и108 Java policy cases PASS;
0 failures/errors/skips. XML проверены независимо. В подписанном Natro проверены
DEX-маркеры сборщика, общей папки, API, исправленный TOP regex; старого regex нет.

Natro3.1.4/208021347 SHA256 c6789cfc63621a98057a6e75843db897df7777693905fac5a34248086d1d81d8.
Navigator SHA256 a2246263b1749c2511f8d361f9b68e0581e4a81fd29c9bb308db34ce57e470f0.
Прежний общий сертификат, один подписант, v2/v3/API28, zipalign16KiB и metadata
установки Natro поверх3.1.3 проверены. У Navigator заменён толькоclasses19.dex:
сохранена диагностика истории от11.10;17226 остальных payload entries неизменны.
Helper не менялся; новые функции обмена доступны в Safari. Отчёты и порядок
установки: docs/releases/3.1.4/. Физическая установка/работа KX11 и Safari OPEN.
Наличие дампа не означает, что получатель крыльев DIM уже найден или изменён.

## Кандидат3.1.4 /208021347 —13.10.2026

Source77afa41e26a2cc53df4190017a825e418ba4d668 /tree5da10306f1dd1908ff923309d85c1f1ff60133cc:
CI38418162137 SUCCESS: полная Android-компиляция/тесты и13 portable regressions.
Локально238 tool tests,0 failures,4 environment skips;108 Java policy cases PASS.
Для устанавливаемого обновления готовится3.1.4/code208021347; подпись/готовый APK
пока не объявляются. Defaults и ключи неизменны, миграция335…346→347 явная.
Новые поля приложения не меняют протокол Navigator; исходники диагностики истории
от11.10 сохранены. В сборке отдельно проверяется точный compiled Navigator patch;
нельзя заявлять побайтовое повторное использование3.0.2, если DEX отличается.
Все физические KX11/Safari gates остаются OPEN.

## 13.10.2026 — просмотр Загрузки/Natro с iPhone

- LAN-NATRO-FOLDER-001: в существующем локальном обмене после сопряжения по коду
  показывать обычные файлы из публичной папки Download/Natro магнитолы и скачивать
  их в Safari. Не ограничивать список ранее загруженными с телефона файлами.
  Существующую папку входящих и её содержимое сохранить. Без доступа к другим
  каталогам, удаления, автоматического запуска APK и автоматического включения сервера.
  Прямые файлы папки, без обхода подкаталогов/символических ссылок; максимум1000
  объектов в списке и256МиБ на скачивание. PIN/auth/отзыв доступа сохраняются.
  Не помещать токен в URL, имена файлов отображать как текст, не HTML.
- LAN-NATRO-DUMP-001: отдельным явным действием сохранять готовый диагностический
  ZIP в Download/Natro для скачивания телефоном; исходный приватный ZIP сохранять.
  Публичные пользовательские файлы не удалять автоматически и не включать
  в резервную копию настроек. Запросить Android-разрешение при необходимости.

Статус: SOURCE IMPLEMENTED. Локально13 исполняемых тестов collector/ICU/parser,
ADB service и LAN core/shared folder PASS; JavaScript syntax PASS. Android CI,
подписанный новый APK и физические Android9/iPhone Safari acceptance OPEN.

## 13.10.2026 — системный дамп из журнала и падение 3.1.3

- DIAG-SYSTEM-001: отдельная кнопка явного read-only сбора ограниченного набора
  системных файлов через встроенный ADB, включая кандидаты dim_dtc.ko. Отдельный
  ZIP с путями, размерами, SHA-256 и статусом каждой цели; не полный образ прошивки.
  Без /data, секретов, записи в систему, root:/перезапуска adbd, remount, reboot
  и команд автомобилю. Ограничения времени/объёма, отмена и один сбор одновременно.
- FIX-314-REGEX: фото IMG_8777…8783 от 13.10, Natro3.1.3,17:28:08 МСК:
  ExceptionInInitializerError вызван PatternSyntaxException в статическом TOP
  InstrumentDisplayOwner.java:9. Экранировать закрывающую фигурную скобку для ICU
  Android9; сохранить точное сопоставление Activity/display и fail-closed gates.
  Проверка на desktop JVM не заменяет Android ICU. Watchdog FileOutputStream
  при записи аварии — отдельное наблюдение, не доказательство причины падения.

Статус: SOURCE IN PROGRESS; тесты/сборка/подпись и физический KX11 отдельно.
Navigator/Helper, настройки пользователя и команды DIM не меняются.

## Выпуск 3.1.3 / 10.10.2026 — SOURCE/TEST/APK; FIELD OPEN

Подписан и сохранён Natro3.1.3/208021346. Build source
3d0eee2291e38a47dfab019002ce85958dee71c5, tree
fb9b0b47ce9588386f0c860faa0936d0bc494b47. CI38060358690 SUCCESS:
2130 Android tests/422 suites,235 tool tests,108 Java policy cases PASS,
failures/errors/skips=0. XML и новые DEX-маркеры сверены независимо.
Прежний сертификат, один подписант, v2/v3/API28, zipalign16KiB и metadata
установки поверх3.1.2 проверены;1516 payload entries неизменны после подписи.
APK SHA2563332b6c158e2243a9ef6591d1a5bf4f38b4526aa61893c21d47a91c1fd3ae5ea.
Navigator DEX совпал с парой3.0.2; Helper не менялся. Отчёт:
docs/3.1.3-release-report.json. Неуспешный CI38060093651 не использован.

Состав: исправления pending-иконок и music bootstrap, обновление callback-
подписки DIM при подтверждённом3→1; диагностика запуска Yandex, возможностей
ANCS GATT, durable WAL и stop/drain таймеров. Физическое исчезновение полосы,
стабильный ANCS и быстрое воспроизведение/старт Navigator остаются OPEN.
Новая диагностика не считается устранением задержки fsync или чужого процесса.
Подтверждённое пользователем скрытие машинки после reboot на3.1.2 сохраняется.

## 10.10.2026 17:08 МСК — повтор белой полосы и диагностика ANCS

CI38060093651 скомпилировал код, но31 из2130 Android-тестов выявил регрессию
новой диагностики: чтение coordinator.state() внутри non-reentrant effect batch.
Диагностический путь больше не обращается к coordinator; прежний guard сохранён.
Этот неуспешный APK не выпускается. Требуется повтор полного CI. Локально230
tool tests (4 environment skips) и108 Java policy cases PASS.

Пользователь поручил исправить также ошибки архива1791639765764 (3.1.2,
session eb7-37d6). В16:41:19 завершён и перезапущен com.ecarx.dimmenu;
NaviMode3→1, подтверждён AppOp allow при готовом окне Natro. Callback tab=5
был только на20-й секунде; control center не наблюдался. Это не разрешение
перехватить штатное меню. Причина завершения OEM не собрана.

- FIX-313-DIM-REFRESH: после подтверждённого перехода3→1 один раз пересоздать
  собственную callback-подписку через существующий общий SDK owner. Сбросить
  старые сведения о меню, отбрасывать callbacks прежнего поколения. Не создавать
  второй AdaptAPI root и не отключать общий owner. Независимая read-only проверка
  владельца display не должна блокироваться отсутствующим menu callback.
  Запись mode3 по-прежнему требует всех прежних priority/foreground/window gates.
  Добавить observed flags и возраст tab/center в журнал. Без новых callbacks
  физическое скрытие не гарантировано; постоянный deny во всех режимах запрещён.
- DIAG-313-WAL: в позднем incident поток NatroAncsCoordinator находился в fsync
  commitPhoneBleV2SwitchSnapshot. Последний опубликованный статус WAITING_LOCAL_TERMINAL
  сам по себе не доказывает фазу reducer или длительность fsync. Измерять начало,
  окончание и readback WAL; отдельный диагностический deadline3с не отменяет запись.
  Писать owner-count/result и постановку/исполнение stop/drain timers. Не логировать
  snapshot, идентичность телефона, токены или содержание уведомлений. Commit-before-
  effect, точный owner, quarantine и drain остаются обязательными; обход не разрешён.
- Navigator: dispatch15.636с, WINDOWED40.812с, карты55.8с. Ранее добавленная
  диагностика старта сохраняется; устранение задержки пока не доказано.
- SprutHub: DNS failure42.565с→ONLINE60.521с; не добавлять повтор команд.
  HWGPS handshake timeout и медленные фоновые checkpoint не имеют доказанного
  нового исправления. Crash1000receivers относится3.1.0, не текущей сессии.

SOURCE-кандидат дополняет ещё не выданную3.1.3. Новые Android CI/APK и физическая
приёмка OPEN. Диагностика ANCS не объявляется исправлением GATT/диска.

## 10.10.2026 16:27 МСК — исправления запуска и иконок, кандидат 3.1.3

Пользователь подтвердил скрытие машинки после перезагрузки на3.1.2: FIELD для
этого конкретного GUIDE/KX11 сценария принят, прежние OPEN записи заменены этим
результатом только в данной области. Затем поручил исправить все найденные ошибки
и найти вчерашние логи иконок. Публикация исходников/подписанного APK разрешена.

Архив1791638539760, session=e7e-2c43: Navigator dispatch12.302с → окно50.362с,
карты54.755/54.861с. Музыка capture12.445с → command33.723с, browser timeout63.776с;
poll PLAY на STATE_NONE67.997с → browser play_cancelled68.701с. Вчерашние архивы
1791550067441/2138111/2844775/3360565 найдены и сопоставлены: attach/pre_draw
подтверждают передачу карточки, но не последовательность пикселей иконки. Старый
incident hasIcon относится07.10; не выдавать его за новое падение09.10.

- FIX-313-ICON: pending чтение не означает отсутствующую иконку. Не показывать
  стандартную иконку до завершения чтения; сохранять уже декодированную для того же
  приложения, для нового оставить прозрачное место. Текст показывается сразу.
  При фактическом отсутствии/ошибке вернуть fallback. Чтение вне MAIN, поздние
  ответы проверяют поколение. Иконки/пользовательские файлы не менять.
- FIX-313-MUSIC: LOCKED_BOOT допускает план только при фактическом UserManager
  unlocked; отсутствие подтверждения оставляет прежний gate. Явный unlock/BOOT
  сохраняют поведение. Во время запрошенного browser bootstrap опрос STATE_NONE
  не расходует единственную разрешённую раннюю команду PLAY; её выполняет точный
  browser token/существующий timeout path. Ручные действия, отмена, восстановление,
  задержка пользователя и запрет Activity/global media keys сохраняются.
- DIAG-313-NAV: читать ограниченный current-boot ActivityManager tail, включить
  точные пакеты Navigator и Music, запускать наблюдение перед автоматическим
  dispatch; протоколировать завершение наблюдения HOME. Причина38с внутри
  стороннего старта не доказана; не вводить повторные Activity/kill наугад.
- DIAG-313-ANCS: дополнить service_inventory отдельными known capability flags.
  Сводное helperComplete=false не объясняет, чего именно нет. Новые identity/
  pairing/GATT-reducer/таймеры и Helper этим изменением не вводятся.
- SprutHub самостоятельно восстановился после ping timeout; это не доказанный
  дефект таймера клиента. Не повторять автоматически потенциально исполненные
  команды при потере RPC-ответа. Добавление ненужных повторов не является фиксом.

SOURCE: изменения подготовлены. Android CI/APK и полевая приёмка этих новых
изменений OPEN. Версия3.1.3/208021346, подпись прежняя, Navigator/Helper неизменны.
Доказанное физическое исправление машинки не приписывается этому новому кандидату.

## Выпуск 3.1.2 / 10.10.2026 — SOURCE/TEST/APK, FIELD OPEN

Подписанный APK3.1.2/208021345: build source
bbc9ff083c36f188ed1dd1902823f852c7b4e91f, tree493745604724d89d7f1be244dcb8052668ef2d3f.
CI38053346501 SUCCESS:2124 Android tests/421 suites,235 tool tests и108 Java
policy/source cases PASS, без ошибок/пропусков. Сверены XML, DEX-маркеры DIM/
block diagnostics/failed report, прежний сертификат, v2/v3/API28, zipalign16KiB,
install-over metadata3.1.1 и неизменность1516 payload entries при подписи.
APK29514264bytes, SHA25655f0d543976b52ac8544ffa53dca26d59fb81ce3e96111d0346f29f35ff28703.
Файл сохранён для выдачи; отчёт docs/3.1.2-release-report.json.
Navigator DEX совпал с проверенной парой3.0.2; Helper не менялся.

Устранено повторное создание DIM root в трёх production-путях; подготовка
HUD/LCA переписана без conv=notrunc с прежними строгими guards. Это не аппаратная
приёмка скрытия: исходный модуль уже GUIDE, причина отсутствия физического
эффекта не доказана. FIELD по обоим симптомам OPEN. CI38049267499 имеет один
старый source-contract failure; промежуточный38053208426 не использован для
выпуска после добавления сохранения failed shell report. SDK/ключи/журналы приватны.

## 10.10.2026 — исправить HUD/LCA и receiver exhaustion, кандидат 3.1.2

Пользователь повторно сообщил «машинка не работает», приложил архив1791631703384
и шесть фото, затем поручил «Исправляй». Архив текущей3.1.1: root/allowlist/
metadata/context прошли, install остановился exit1 на prepare_original_block
до remount/системной записи. Точная stderr старого dd подавлялась;
несовместимость conv=notrunc — возможная, не доказанная причина.
Снимки/crash.log относятся к3.1.0 от09.10, лимит1000 receivers после5283с.

- FIX-312-HUD: собирать приватный кандидат prefix+те же32bytes+suffix без
  conv=notrunc, проверять размер и прежние SHA; при отказе сохранять исходный
  файл. Экспортировать stage/rc/классифицированную причину, raw stderr только
  в прежнем приватном отчёте. Allowlist, offsets, backup, rollback, root и
  отдельная перезагрузка неизменны. FIELD остаётся OPEN.
- FIX-312-DIM: общий process-wide DimInteraction для проверки режима, подписок
  и запуска через кнопки. SDK create каждый раз создаёт DimMenuInteraction,
  регистрирующий receiver; прежний опрос5с без освобождения создавал новые.
  Успешный owner сохраняется при ошибках чтения; используется application
  context, создание синхронизировано, ошибки конструктора ограничены cooldown.
  Не отключать общий SDK при снятии отдельного callback. Панель из стека —
  место исчерпания лимита, не доказанный источник всех1000 регистраций.
- Версия3.1.2/208021345, прежняя подпись/установка поверх3.1.1; Navigator и
  Helper не меняются. Новых defaults/пользовательских данных нет; явная миграция
  backup335…344→345. Исходники и тесты отдельно от CI/APK и KX11.

Локальные проверки:229 tests,4 environment skips,108 Java policy/source cases PASS;
последующий focused HUD/DIM набор6/6 PASS. Перепроверены ошибки prefix/suffix,
короткое успешное чтение, неизменность исходника, точные32байта всех режимов,
16тысяч конкурентных обращений к общему owner, transient menu failure/cooldown.
Android CI/APK и KX11 ещё OPEN. Сырые пользовательские журналы и SDK не публикуются.

Первый CI38049267499 скомпилировал production/test Java:2124 tests,1 failure.
DimMenuIntegrationContractTest искал строку getDimMenuInteraction в прежнем
владельце. Контракт перенесён на полную цепочку bridge→shared owner→SDK;
добавлены проверки единого synchronized owner и запрета create в bridge.
Поведенческие тесты не отключены. Требуется повтор полного CI перед выпуском.

Дополнительная проверка выявила: last-report.txt обновлялся только при успехе,
поэтому ошибка shell оставляла старый отчёт. Сохранение перенесено перед проверкой
результата; ошибка диска диагностируется отдельно и не подменяет исходный отказ
shell. Raw stderr остаётся приватным, в ZIP — только классификация/stage/rc.

## Выпуск 3.1.1 / 09.10.2026 — SOURCE/TEST/RELEASE, аппаратные gates OPEN

Подписанный Natro3.1.1 /208021344 собран из опубликованного source
`dba07258edf66314be2459cd0200d0c39f34c14a`, tree
`05f1f2cb47ce92f70b0b6ce2bb9172098d6d9195`.
[CI37954405313](https://github.com/AGKulikov/Status/actions/runs/37954405313) SUCCESS:
2123 Android-теста /421 suites и232 tool/regression tests PASS,
failures/errors/skips=0. Проверены прежний сертификат, один подписант, v2/v3/API28,
zipalign16KiB, версия/package/label и metadata установки поверх3.1.0;
1516 ZIP-payload entries не изменились при подписи. DEX содержит новые пути
TSR, ANCS, Navigator, Web Push icon validation и потоковые маркеры HUD/LCA.
APK 29514264 байт, SHA-256 `56a72d864e500cf4a65c26b0fc6856f8a9cc09413084e7a40bd897c32e624e20`.

Реализованы ограниченное восстановление TSR, завершение proven GATT без callback,
один Nav retry после30с по подтверждённому ABSENT и исправление icon64 для web app.
Navigator/Helper не обновляются; точный classes19.dex совпал с проверенной парой3.0.2.
Аппаратная приёмка каждого симптома остаётся отдельной. Для скрытия машинки нет
подтверждённого поведенческого исправления: сохранены строгие guards и новая
поэтапная диагностика. Причина начального ANCS discovery timeout также не установлена;
исправлен последующий бесконечный drain. Сырые журналы/ключи в Git не включены.
Отчёт: docs/3.1.1-release-report.json. Предварительный CI37953846431 отменён
при уточнении Nav-порога; его артефакт для выпуска не использован.

### Уточнение FIX-311-NAV по фактическому успешному запуску

Интервал15с/окно40с из первоначального предложения ниже заменён30с/60с.
Архив1791552138111 содержит handoff16:16:12.010 и WINDOWED16:16:35.083:
успешная загрузка23.073с не должна получать преждевременный повтор. Replay явно
отвергает повтор на23с, допускает только после30с со всеми прежними gates.

## 09.10.2026 18:39 МСК — уведомления web app со своей иконкой

Уточнение пользователя: обычные приложения предположительно работают; пропажа
уведомления со своей иконкой относится к web app. Это сужает воспроизведение,
но не считается доказательством универсальной исправности остальных приложений.
FIX-311-WEBICON: AutomationStateStore ограничивал icon64 символами, тогда как
phone-app: + ANCS ID может занимать522. ID вида com.apple.WebKit.PushBundle.+UUID
превышает64; validatePatch отклонял application-field, общий catch прерывал публикацию
topic/text. Без своей иконки значение пусто и отказ не возникает. Production-replay
старого validator воспроизводит отказ; новый сохраняет весь reference и текст.
Лимит522 допускается только для phone-app: с1…512 символами [A-Za-z0-9._-]; общий
лимит обычных icon64, text8192 и общий payload сохраняются. Имена/содержание
уведомлений не логируются; отказ поля пишет тип исключения и длину ID в incidents.
Источник — код3.1.0 и синтетическое воспроизведение, не точный ID пользователя:
в текущем архиве этот ID не сохранён. Физическая приёмка web app остаётся OPEN.

## 09.10.2026 17:53 МСК — исправления перед разрешённой публикацией 3.1.1

Пользователь требует выполнить доступные исправления, затем прямо разрешает
публикацию в AGKulikov/Status. Одна диагностика не заменяет исправления.
BUILD-310-FREEZE и диагностическое ограничение DIAG-008 заменены этим поручением
только для подтверждённого зависания завершения Android Central; Helper не меняется.

- FIX-311-TSR: сохранять скрытие при позднем сбросе OEM. Читать прежний именованный
  getter вне MAIN каждые5с; писать только при доступном обратном чтении1, не чаще
  раза в30с для восстановления. При недоступном чтении запись запрещена, пауза30с.
  После ACK повторять только чтение (300/1300/2300мс). OFF/close отменяют наблюдение.
- FIX-311-ANCS: registration-proven, exact-owner GATT после disconnect без callback
  закрывается через1с, lease удерживается ещё прежние2с. Это укладывается в4с drain.
  Неподтверждённый владелец остаётся quarantined; старый таймер не закрывает нового.
  Исключение close не является доказательством освобождения: owner/lease сохраняются.
  Общий Bluetooth, пара, reducer и Helper не меняются; причина discovery timeout
  остаётся отдельным аппаратным вопросом.
- FIX-311-NAV: один повтор после15с, только по свежему подтверждённому отсутствию
  vendor-окна на текущем HOME с фокусом; UNKNOWN/FULLSCREEN не основание для повтора.
  Любое наблюдённое окно после запроса, действие пользователя, уход с HOME,
  выключение настройки или конец40с окна прекращают восстановление.
- FIX-311-HUD: переданный inspect подтверждает GUIDE, но install exit1 не имеет
  внутреннего этапа. Не приписывать отказ правам/remount/SELinux без доказательства.
  Правки install наугад запрещены; DIAG-005 собирает этап/exit следующей попытки.

SOURCE: исправлены три воспроизводимые логические уязвимости восстановления.
Локальные production-replay проверки PASS; полная Android-сборка/подпись и KX11
отдельны. Нельзя заявлять все четыре полевых сбоя устранёнными. HUD остаётся OPEN.

## 09.10.2026 17:29 МСК — диагностировать неясную причину до следующего воспроизведения

Пользователь требует: если причина/исправление неясны, улучшать логирование так,
чтобы следующий архив содержал необходимые подробности. DIAG-001…004 сохраняются.
Основание — отрицательная полевая приёмка после 3.1.0: HUD/LCA install exit=1 без
внутреннего этапа, повтор штатного TSR, пропущенный автозапуск Navigator и ANCS
с discovery timeout → незавершённым teardown → STOP_TIMEOUT.

- DIAG-005: HUD/LCA сохраняет внутренние этапы и реальный exit в потоковом режиме;
  обрыв ADB не стирает последний полученный шаг. Числовые права, платформа и
  распознанный режим проходят строгий allowlist; raw stdout/команды не экспортируются.
- DIAG-006: TSR пишет generation/trigger, чтение data/availability, запрос/ответ SDK,
  отсроченное readback, устаревшие callbacks и смерть службы. ACK не равен эффекту.
- DIAG-007: Navigator пишет условия ожидания HOME, dispatch/rejection/handoff;
  существующие наблюдения vendor window сохраняются отдельно от фонового шума.
- DIAG-008: ANCS пишет пассивный снимок owner/pending/closing/drain и длительности
  на discovery, disconnect, close, callbacks и deadline. Новые чтения Bluetooth SDK,
  radio toggle, второй GATT или изменения reducer/таймеров этим не разрешены.
  BUILD-310-FREEZE относится к поведению транспорта; прямое новое поручение
  разрешает диагностические записи. Helper остаётся неизменным.
- DIAG-009: ограниченные operations.log / operations-hud.log переживают ротацию
  обычного журнала и входят в ZIP с checksum/полнотой; opt-in, очистка и асинхронная
  очередь сохранены. Потерянные до включения записи и physical effect — неизвестны.

Кандидат 3.1.1 / 208021344, база e1c1e7231930bfb8e21738774b3b292778db18c4.
Статус SOURCE; TARGET/CI/RELEASE проверяются отдельно. Это расширение диагностики,
не объявление четырёх аппаратных отказов исправленными. Сырые архивы приватны.
Проверки и ограничения: docs/diagnostics/LOGGING_EVIDENCE_2026_10_09_RU.md.


## 08.10.2026 07:47 МСК — повторные отказы, HUD и запрет изменений ANCS

Пользователь: ANCS пока не менять; исправить остальные найденные отказы и добавить
индивидуальное скрытие элементов HUD на время изменения громкости (пример: обложка).
Отрицательная приёмка 3.0.9 сохраняется: машинка не скрывается, уведомления со своей
иконкой не видны. Предыдущие SOURCE/TEST не закрывают эти аппаратные проблемы.

- BUILD-310-FREEZE: transport/reducer/подключение/таймеры ANCS и Helper неизменны.
- BUILD-310-POPUP: после атомарно завершённой публикации полей/двух окон обновлять
  уведомление независимо от общей очереди интерфейса; сохранить условия сценариев,
  блокировки, очереди и пользовательские макеты; диагностировать причины непоказа.
- BUILD-310-ADB: защищённое выделение stdout из возможного shell preamble/echo,
  реальные UID/exit/allowlist/backup/rollback обязательны. Отказ IntellGuide 3.0.9
  подтверждён, но точная причина скрыта экспортом: не объявлять PTY доказанной причиной.
- BUILD-310-LOG: сохранить этап отказа без ослабления защиты секретов, отдельно
  удерживать отказы применения; action tail пометить как последний записанный сеанс,
  не обязательно текущий запуск. Старые ошибки 3.0.8 не приписывать 3.0.9.
- BUILD-310-HUD: переключатель у каждого элемента, default=false; скрытие ровно на
  текущий интервал индикатора громкости (2 с после последнего изменения), возврат
  только при выполнении остальных условий показа. Первый снимок громкости не триггер.
  Редактор не скрывает элементы; хранение в options, копирование/backup сохраняют опцию.
  Плеер и карта не перезапускаются. Группа скрывает своих участников.

Предварительное обозначение 3.0.10 ошибочно и заменено 3.1.0 согласно REL-004
после напоминания пользователя 08.10 в 08:03. APK 3.0.10 не выпускался.
09.10: пользователь повторно поручил завершить выпуск. Статус: SOURCE/TEST/RELEASE;
физическая приёмка KX11 остаётся OPEN. Версия 3.1.0 / 208021343, прежний package/сертификат.
Build source `7fcc4bd51c7ff0c107fe873d4108b75586348c88`, tree
`e25ea8ada360dc865b947bf8b7f1b768b73f9a24`;
[CI 37930284913](https://github.com/AGKulikov/Status/actions/runs/37930284913) SUCCESS.
2122 Android-теста / 421 suite, 224 tool tests и 108 Java policy cases PASS;
failures/errors/skips=0. Исправлены импорт проверки REL-004 в инструментах выпуска
и устаревшая source-проверка условия подписки на громкость; проверки не отключались.
Подписанный APK 29493784 байта, SHA-256
`99ec8faa3f79ac904724f500a90107fe6d664bd1f8b26fa89cf9d54a9b29183b`.
Проверены прежний сертификат, v2/v3/API28, zipalign16KiB, install-over metadata
относительно 3.0.9 и неизменность 1516 payload entries после подписи. APK сохранён.
ANCS/Helper и Navigator не менялись; точный Navigator classes19.dex совпал.
Устранение отказа скрытия машинки и непоказа SprutHub со своей иконкой на KX11
не подтверждено; белая полоса не объявлена устранённой по отсутствию ошибок readback.
Отчёт: docs/3.1.0-release-report.json. Сырые логи не публикуются.

## 07.10.2026 19:35 МСК — повторные отказы 3.0.8, исправления 3.0.9

Пользователь поручил исправить весь новый разбор. Кандидат 3.0.9 / 208021342,
прежний package/сертификат, исходники и подписанный APK; установка на KX11 отдельно.
Предыдущие SOURCE/TEST результаты 3.0.8 не закрывают отрицательную полевую приёмку.

- BUILD-309-ICON: SprutHub со своей иконкой не виден, после удаления иконки показ
  возвращается (пользователь). Watchdog MAIN 2842 мс содержит hasIcon при рендере.
  Устранить ожидание файлов/каталога на MAIN; поздняя иконка не заменяет следующую
  карточку, ошибка изображения не скрывает текст. Проверить оба окна и срок показа.
- BUILD-309-ADB: два применения HUD/LCA остановились на root_identity_before_request.
  Устранить подтверждённые гонки потери последнего ADB payload; UID, exit code,
  allowlist/backup/rollback остаются обязательными. Не называть гонку доказанной
  единственной причиной этих двух отказов без полного результата UID-пробы.
- BUILD-309-ANCS: MY_PACKAGE_REPLACED пришёл после начала GATT и status133.
  Начальный барьер должен работать до позднего broadcast. Один владелец, drain,
  отсутствие глобального radio toggle/удаления пары сохраняются. Реальный reconnect
  после обновления без перезагрузки является отдельным аппаратным gate.
- BUILD-309-DIM: около 19:27:49 завершён com.ecarx.dimmenu; режим 3→1, Natro
  подтвердил allow при включённой настройке. Причина завершения не собрана.
  Нужен работоспособный на Android9 путь подтверждения владения display2;
  недоступный per-display accessibility не заменять догадкой. Не вводить deny
  во всех режимах и не перехватывать штатные приоритетные окна.
- BUILD-309-MUSIC: план исчерпал 24 попытки, точная сессия оставалась STATE_NONE.
  Исправление должно сохранять адресность, ручную отмену и отсутствие forced UI;
  отправленная PLAY не означает слышимый звук и не разрешает шторм повторов.
- BUILD-309-LOG: различать передачу уведомления renderer, attach и фактический draw;
  root probe пишет структурированную причину отказа без raw shell/секретов.
  DNS/HWGPS и медленный фоновый checkpoint не объявлять исправленными без причины.

Статус: SOURCE/TEST/RELEASE. Кандидат собран и подписан; аппаратная приёмка OPEN.
Build source `bb319d9d54fa76880c66642745d0bb80989adef9`, tree
`b5ed6b5d5290a7b9670499be3e009b4779014fcb`;
[CI37655464584](https://github.com/AGKulikov/Status/actions/runs/37655464584) SUCCESS.
2114 Android-тестов /418 suites, 223 tool tests,108 Java policy cases PASS;
failures/errors/skips=0. Подписанный APK29489688 байт, SHA-256
`3f345055562e8914cea9afe708f537559d45a338dec274aa1f413de986c2e28e`.
Прежний сертификат, v2/v3/API28, zipalign16KiB, install-over metadata относительно
3.0.8 и неизменность1516 payload entries проверены; APK сохранён для выдачи.
Navigator/Helper не обновляются; точный Navigator classes19.dex совпал.
Проверки SprutHub со своей иконкой, применения скрытия машинки, ANCS после
обновления без reboot/radio toggle, белой полосы и реального звука требуют KX11.
Отсутствие живых DIM callbacks по-прежнему может блокировать восстановление:
сохранён обязательный gate штатного приоритета, физическое устранение не заявлено.
Сырые журналы приватны. Отчёт: docs/3.0.9-release-report.json.


## 07.10.2026 — исправить ошибки журналов и выпустить 3.0.8

Прямое поручение: «Исправляй все ошибки», включая несрабатывающее скрытие машинки,
ANCS после ручного переключения Bluetooth и остальные ошибки переданного журнала.
База — подписанная 3.0.7 / 208021340; следующая 3.0.8 / 208021341 устанавливается
поверх прежним сертификатом. Разрешение на сборку и публикацию исходников сохраняется.

- BUILD-308-ADB: убрать потерю раннего OKAY в adblib.open, ограничить ожидание OPEN,
  shell и root service с закрытием точного socket; никогда не повторять команду.
  Долгоживущие мосты имеют только deadline открытия. Подтверждённый UID=0 позволяет
  пропустить перезапуск уже привилегированного adbd. HUD/LCA пишет этап отказа,
  сохраняет allowlist, backup, rollback и отдельное явное применение/перезагрузку.
- BUILD-308-ANCS: transient callback Service Changed CCCD допускает максимум две
  same-owner попытки (1/3 с), без второй GATT и без переключения общего Bluetooth.
  Peer proof и NS/DS остаются обязательны. После проваленного restoration drain
  новая switch epoch получает свежий adapter с повторной проверкой owner=0.
- BUILD-308-HUD: AtomicFile/fsync статуса HUD выполняется одним фоновым писателем,
  ожидающие snapshot объединяются до последнего; главный поток не ждёт диск.
- BUILD-308-MUSIC: отказ MediaBrowser без точной MediaSession допускает две попытки
  bind только прежнего сервиса, с прежним разрешением плана/ручного поколения.
  Успешная команда не повторяется этим механизмом и не считается слышимым звуком.
- BUILD-308-BACKUP: явная совместимость схем 208021335…340 с 341, сохранение
  эффективных/явных/неизвестных значений; будущая или неизвестная схема запрещена.
- BUILD-308-EVIDENCE: архив смешивает 3.0.6 и 3.0.7. Ошибки 16:56 и ранние
  музыкальные задержки не приписывать сессии 3.0.7 в 18:00. Временные DNS/TLS
  ошибки SprutHub с последующим ONLINE не объявлять устранённым сетевым дефектом.

Статус: SOURCE; локально 81 исполняемый JVM-тест PASS. Полный Android CI,
подписанный APK и аппаратная приёмка учитываются отдельно. Критерии KX11:
применение режима машинки с readback и отдельным штатным restart/reboot;
ANCS без ручного radio toggle при холодном старте и восстановлении; отсутствие
ожидания ADB сверх deadline и HUD fsync на MAIN; фактическое время PLAY→звук.
Разбор: docs/3.0.8-log-fixes-RU.md. Ранее открытые аппаратные gates не закрыты.



## Выпуск 3.0.8 — проверенный установочный APK

Build source `dcf11ff566568f344263d4ea542e18edddfda4e6`, tree
`c76cf66c62d677af650136b0993349367dbdb66b`;
[CI37647508642](https://github.com/AGKulikov/Status/actions/runs/37647508642) SUCCESS.
2104 Android-теста /413 suites, 223 tool tests и108 Java policy cases PASS,
без failures/errors/skips. Все82 целевых локальных JVM-теста прошли.
APK Natro-3.0.8-signed.apk:29485592 байта, SHA-256
`fbc89886af5ded74ff908825b3b93c50abc7f52b700feb0e2dd4c0439b187e2e`.
Прежний сертификат, v2/v3/API28, zipalign16KiB, install-over metadata относительно
подписанной3.0.7 и неизменность1516 payload entries после подписи проверены.
APK сохранён для выдачи пользователю. Navigator/Helper не обновляются; точный
classes19.dex совместимой пары3.0.2 совпал. Физическая установка/приёмка KX11
не выполнялась: машинка, ANCS без radio toggle и фактический звук остаются
отдельными проверками. Полный отчёт: docs/3.0.8-release-report.json.


## 06.10.2026 — новая сборка по полному разбору логов (3.0.7)

Прямой запрос: «Готовь новую сборку, с учетом ошибок которые ты нашел»;
уточнение: «И не забудь исправить другие ошибки, которые ты нашел в логах».
Основа — выпущенная 3.0.6 / 208021339, опубликованный commit
`9d41766cd9309f84b2449080148b03c465a0f6e8`, tree
`50150562f055b538de22fe194e83f1a01c12e08f`.
Цель — 3.0.7 / 208021340, тот же package и сертификат, установка поверх.
Предыдущие требования и исправления 3.0.6 сохраняются. Паузы «не собирать»
из предыдущих разборов заменены этим прямым поручением.

- BUILD-307-ADB: устранить BufferOverflowException при проверке HUD/LCA и
  тот же дефект при установке/восстановлении. ASCII OPEN, UTF-8 в ограниченных
  WRTE, выполнение только полностью принятой команды; никаких повторов команды.
  Сохранить read-only инспекцию, allowlist, root/backup/rollback и exit marker.
- BUILD-307-UI: убрать подтверждённый watchdog 3356 мс из запроса HWGPS на MAIN.
  Запросить снимок вне UI, не накапливать повторы во время заблокированного Binder,
  ограничить handshake тремя попытками, отсечь completion старой подписки.
- BUILD-307-DIM: CLUSTER-028 остаётся deny только в mode3. В mode1 допустимо
  ограниченно восстановить mode3, когда одновременно подтверждены: включённая
  собственная панель, готовое окно на выбранном display, foreground Natro именно
  этого display, живые DIM callbacks навигационной вкладки и закрытого штатного
  control center. Не выводить владение экраном из одного visible=true.
  При неизвестных данных/другом приложении/штатном звонке/другой вкладке не
  перехватывать экран. Максимум три попытки без пересоздания здоровой Activity.
  Аппаратная приёмка белой полосы остаётся OPEN до KX11.
- BUILD-307-BUTTONS: проверять readback каждой запрошенной кнопки; общий успех
  MEDIA не скрывает NATRO_BUTTON_ERROR=VA. Явный отказ совместимости не вызывает
  повторные рестарты исправных маршрутов; transient transport failure сохраняет
  ограниченные повторы. Не включать подавление VA без сохранённого выбора пользователя.
- BUILD-307-EVIDENCE: старые incident-архивы не приписывать свежей сессии.
  ArrayList iterator в RUNNABLE не является ConcurrentModificationException.
  Штатное закрытие старого reader уже исправлено в 3.0.6. Медленный фоновый fsync
  с live_reads_blocked=false не называть новым зависанием MAIN. Статусы
  command_delivery/audio_output/physical_effect=unobserved не считать отказом.

Гейты: опубликованный tree → полные JVM/tool тесты → APK с прежним сертификатом
(v2/v3, API28, zipalign, payload verification, versionCode+1). Navigator повторно
не менять при совпадении проверенного classes19.dex. Helper не меняется.
Исходники/тесты и физические результаты перечислять отдельно. Подробный разбор
и матрица открытых аппаратных проверок: `docs/3.0.7-log-fixes-RU.md`.


## 05.10.2026 21:48 МСК — довести 3.0.6 до установочного APK

Пользователь ждёт результат после подтверждения, что исходники готовы, но APK
не выпущен. Выпустить 3.0.6 / 208021339 поверх 3.0.5 прежним сертификатом,
проверить точный release payload, тесты и install-over metadata. Сохранить все
аппаратные ограничения предыдущего разбора; не объявлять VA/музыку/полосу/падение
исправленными. Navigator и Helper этим Android-выпуском не обновляются.

APK 3.0.6 выпущен: build commit a736b4f40c59e43dff190501b0f7a3493a5be9a0,
tree 45f496bae2f6edaaa0c4c0ff57297f099ca928cd, CI 37358948141 SUCCESS.
2078 Android-тестов / 406 suites, 223 tool tests и 108 Java cases PASS без
ошибок/пропусков. 29 469 125 байт; SHA-256
912ef895364c0b0ff3e8e5f05c4c3646d122137b24cca82bd9ccb1e0f2994a05.
Прежняя подпись, v2/v3/API28, zipalign16KiB и install-over metadata относительно
3.0.5 проверены; все 1515 payload entries сохранены при подписи. APK сохранён
для выдачи пользователю. Полный provenance: docs/3.0.6-release-report.json.
Физическая приёмка KX11 и перечисленные выше аппаратные дефекты остаются OPEN.

## 05.10.2026 — утренние дефекты и автозапуск HOME пассажира

Пользователь поручил исправить остальные разобранные проблемы и добавить запуск
пассажирского лаунчера при загрузке приложения. Белая вспышка больше не наблюдается
по подтверждению пользователя; принудительная ночь сохраняется, старт карт в этом
пакете не меняется. Это не закрывает отдельный дефект штатной белой полосы.

| ID | Требование | Статус |
|---|---|---|
| PASSHOME-004 | Отдельный выключенный по умолчанию переключатель автозапуска HOME пассажира при старте основного процесса Natro после разблокировки. Один запрос на процесс, только display 3, без переноса водительской Activity. Ожидание позднего дисплея принадлежит существующему сервису; обычное обновление настроек/возврат из внешнего приложения не поднимает HOME снова. Черновик/отмена не запускают окно. | SOURCE + Android CI 37344321047 пройдены; APK не выпущен, нужен KX11. |
| SETUI-008 | Главный каталог настроек сохраняет собственную навигацию и все категории; общий шестисекционный редактор не оборачивает его sidebar/detail повторно. Скриншот DFC86E96 подтверждает двойное «Основное»; вложенные редакторы сохраняют группировку и Apply/Cancel. | Причина найдена в безусловном SettingsEditorLayout.install; SOURCE + Android CI 37344321047 пройдены. Физическая проверка открыта. |

Падение процесса, восстановление кнопок после обновления, белая полоса, VA и
неподтверждённое воспроизведение музыки остаются открытыми до отдельных доказательств.
Прерванный собственным reconnect reader не является доказательством падения Natro.
Новые физические команды/изменения неизвестных firmware не разрешаются этим выводом.

Первый полный Android CI проверил commit 9c614fdfff84892cb44787a0d17c8e4753806c05,
tree f4ac6de32c45985c587d2fa454bf8f40a2f927f2. Дополнительные снимки главного меню
и исправленная подсказка Apply/Cancel проверяются следующим прогоном. Кандидат
использует 3.0.6/208021339 и явную миграцию defaults с 3.0.5; нового APK пока нет.
Ожидаемое закрытие старого logcat reader после смены owner теперь не создаёт
аварийный dump, реальная ошибка текущего reader сохраняет диагностику/reconnect.
Этот дефект наблюдаемости не объявляется исправлением физической работы кнопок.

Повторный CI 37344930410: 2077 тестов, один отказ читаемости позднего списка
«Все приложения» в светлой теме. Найдена независимая гонка: асинхронный каталог
создавал hardcoded тёмные карточки/белые подписи после прохода оформления.
SETUI-009: карточки и переключатели водительского/пассажирского каталога должны
получать текущую тему и шрифт до первого показа, без ожидания очередного layout.
Исправляется источник цветов, добавлен детерминированный тест поздней загрузки
обоих каталогов в двух темах; требование контраста не ослаблено.

Финальный Android CI 37345705299 SUCCESS проверил commit
19341d722498fe46820544383da613218419454c, tree
9bb5cad59702f624c330763e2ea2a894052cae82: 2078 тестов / 406 suites,
0 failures/errors/skips по XML артефакта settings-ui-15. PASSHOME-004,
SETUI-008 и SETUI-009 прошли SOURCE/TEST; просмотрены снимки главного меню,
пассажирской настройки и списка приложений. Проверка inventory: 81 owner.
Это не выпуск подписанного APK и не физическая приёмка на KX11; перечисленные
выше аппаратные дефекты остаются открытыми.

Визуальная проверка этого артефакта дополнительно выявила обрезание «В меню»
в пассажирском списке при шрифте 26 sp: высота переключателя была фиксированной.
SETUI-009 дополнен адаптивной высотой с минимумом 52 dp и проверкой размещения
обоих состояний подписи. Финальный CI 37346477396 SUCCESS: commit
4382cb7323bedcc6c53d5b2fa3965a1067f747fa, tree
392cd133a396c492ffc2f4b4c61ed2a8f696c7c7; 2078 тестов / 406 suites,
0 failures/errors/skips по XML settings-ui-16. Новый снимок пассажирского списка
подтверждает отсутствие обрезания. Локально: 218 tool tests (4 environment skips,
0 failures), 108 Java policy/source cases PASS. APK/FIELD остаются открытыми.

## 05.10.2026 — разрешённая публикация Helper 71

04.10 в 18:45 МСК пользователь потребовал отдельный выпуск изменённого Helper;
05.10 в 06:39 МСК явно разрешил публикацию в публичном AGKulikov/Status,
ветка feature/natro-settings-complete-20261004, и запуск Apple SDK CI.
HELPER-REL-001: каждое передаваемое изменение Helper получает новый marketing/build
номер у app и Live Activity. Прежнее утверждение «v70 обновлять не нужно» отозвано:
номер установленного v70 не доказывает наличие поздних исправлений его исходников.
Helper 71.0 / 71 содержит исправления 98e68647; bundle IDs, restoration IDs,
enrollment/WAL и Personal Team entitlement policy сохранены. Android APK не обновляет iOS.
Пользователю передан Xcode ZIP с инструкцией установки поверх тем же Team.
SHA256 ZIP: 25e4497ea58dff864b906bd748c0d76ec2b12f08ef3e92db4e3e0f84f312dc5a.
После очистки временного workspace восстановлен именно этот архив без изменения байтов.
SOURCE, portable TEST, Apple SDK CI и реальный iPhone учитываются раздельно;
FIELD-001 остаётся OPEN. Подписанная IPA без пользовательской iOS-подписи не обещается.

## 04.10.2026 16:31–16:42 МСК — системная ревизия диагностики

Пользователь поручил доработать логи VA/белой полосы и остальных проблем, затем
уточнил: повторно проанализировать весь механизм записи, чтобы существенные события
не приходилось добавлять после каждого нового воспроизведения. Требуется матрица
запрос → проверка → очередь → исполнитель → ответ/ошибка/тайм-аут/отмена; владельцы,
поколения, монотонные времена, очередь и качество самих диагностических данных.
Простой dispatch не считается исполнением или физическим подтверждением.

DIAG-001: критические записи имеют резерв очереди; обычная запись не ждёт диска на
MAIN/вводе. Потери, переполнение, ошибка записи, ротация, прерывание и неполный экспорт
указываются явно. Последние инциденты сохраняются отдельно от шумного обычного хвоста.
DIAG-002: MAIN и :hud имеют независимые файлы и идентичность процесса/сессии; экспорт
объединяет диагностику, инциденты, состояние подключения телефона и регистратор.
DIAG-003: для VA, полосы/DIM, shell, сценариев/коннекторов, медиа, ANCS, окон/HOME,
запуска, сохранения/восстановления и HUD-проверки фиксировать отсутствующие звенья.
Диагностический тайм-аут ничего не повторяет/не отменяет и не управляет автомобилем.
DIAG-004: сохраняются opt-in подробной записи, скрытие секретов/содержимого уведомлений,
ограниченные объём/частота и отсутствие raw команд/токенов/Intent extras в диагностике.
Недоступность чужого процесса, отсутствие разрешения/ответа либо выключенный канал
обозначаются неизвестностью; внешняя физическая причина не придумывается.

SOURCE ревизии и доработки реализован в кандидате 3.0.5 / 208021338:
docs/diagnostics/LOGGING_AUDIT_2026_10_04_RU.md. LOCAL/CI/APK проверяются отдельно;
аппаратные FIELD-gates остаются открытыми. Разрыв корреляции после process death,
недоступность чужого процесса и ограничения очередей отмечены в матрице и manifest.

### Выпуск диагностики 3.0.5: SOURCE / TEST / APK

Сборка `cc1de05305bdba36410dee8449aae30a3c62d23a`, tree
`24e7e3b25790869d7d9776f37b16121250d84adc`; CI 37209352140 и 37209352111 SUCCESS.
2071 Android test / 403 suites, 220 tool tests и 108 Java replay cases PASS.
Подписанный APK 3.0.5 / 208021338 имеет прежний сертификат; проверен metadata
install-over относительно 3.0.4, v2/v3/API28, zipalign16KiB и неизменность 1515
payload entries при подписи. SHA-256:
`5d4e97923548c000ae42bf9c1f906e7026fee4832a2ce4aabaa225182d04c171`.
Матрица и пределы — в аудите, полный provenance — docs/3.0.5-release-report.json.
FIELD остаётся OPEN: причинность VA/полосы и физическое устранение не доказаны.

## 04.10.2026 — продолжение завершено до подписанного кандидата 3.0.4

По поручению «Продолжай доделывать то что не сделал» исходники HOME overlay,
транзакционных редакторов и переносимого backup опубликованы в build commit
`b2087bee3bd5885e1636c5090777f909b08105ef`, tree
`ecf32a6ca78e77a1083ae1c3d3b89de690213757`. CI 37199934803 и 37199934770 SUCCESS:
2051 Android/JUnit/Robolectric test, 399 suites, 0 failures/errors/skips; 220 tool tests
и 108 Java policy/source cases PASS. Проверены 79 storage owners и 72 варианта UI.
Числа Android-тестов пересчитаны по XML скачанного артефакта exact build tree.

Natro 3.0.4 / 208021337, 29 407 685 байт, SHA-256
`24d38685521dadd84c3f8b2541ba7b4b1237bec62cef013e7c286c58b5daf554`, подписан прежним
сертификатом `6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`.
Один подписант, v2/v3, CRC, zipalign 16 KiB и install-over metadata против выданной
3.0.3 проверены; все 1515 payload entries после подписи сохранены. DEX Navigator
совпал с подписанной парой 3.0.2, повторная сборка/переустановка этой пары не нужна.
Helper v70 не менялся; прежний Apple SDK CI 37184234544 SUCCESS остаётся применим
к его точному дереву. Исторический v57 CI падает на устаревшем Android source-contract;
это отмечено отдельно и не выдаётся за текущую проверку Helper.

Прежние записи об отсутствии исходников HOME/остатка редакторов/миграции backup
заменены составом 3.0.4 и программными результатами, без удаления истории.
FIELD-002/003: общая причина VA/белой полосы не установлена. FIELD-005: точная причина
прежнего отказа модуля ждёт нового результата встроенной проверки на ГУ. KX11 HOME,
редакторы, физические кнопки, многопроцессный restore и iPhone остаются OPEN;
успешные тесты и подпись APK не являются аппаратной приёмкой.
Подробности и хеши: docs/RELEASE_3_0_4_RU.md и docs/3.0.4-release-report.json.
Коммит этого отчёта не меняет build tree, из которого получен APK.

## 04.10.2026 13:06 МСК — продолжить незавершённый состав после 3.0.3

Пользователь поручил «Продолжай доделывать то что не сделал». Продолжается весь
остаток FIELD-001…006, SETUI-005…007 и полного backup/restore, а не только сборка.
FIELD-004 реализуется через отдельного владельца overlay display 3 с общим полным
renderer HOME, без переноса основной задачи приложения и без урезания HOME до панели.
Настройки пассажирского профиля сохраняют независимые ключи; технический рефакторинг
не меняет defaults/схемы данных. SOURCE, исполняемые проверки и KX11/iPhone учитываются
раздельно. Успешные тесты 3.0.3 не принимаются за результат ещё не выполненных изменений.

SOURCE FIELD-004: полный renderer HOME вынесен в LauncherHomeSurface. Основной
LauncherActivity остаётся владельцем водительского task; PassengerHomeService
создаёт отдельную Presentation TYPE_APPLICATION_OVERLAY только на display 3.
Настройки пассажирского профиля открываются на MAIN с прежними ключами; внешние
приложения — явно на PASS. Старый PassengerLauncherActivity лишь совместимый
переход к службе и сразу завершает свою задачу. Он больше не содержит HOME.
При выключении/изменении display сохраняется RAM-черновик, все окна и подписки
старого renderer освобождаются; поздние callbacks не меняют нового владельца.
Повторные неизменённые события display не пересоздают окно. Штатный климат и
последние приложения освобождают HOME после принятого запуска; автоматического
возврата поверх внешнего приложения нет. Вложенные диалоги принадлежат display 3.

LOCAL: полный Android/JUnit/Robolectric-набор — 1991 тест, 389 suites,
0 failures/errors/skips. Включены 8 новых проверок реальных Context/Service/
Presentation: соседство водительского HOME, точный display, отсутствие fallback,
отказ подачи запроса, вложенные окна, display off/on, сохранение/отмена черновика
и отсечение старых владельцев. 26 source-контрактов продолжают проверять тот же
renderer по новому пути; старый stub-replay запуска Activity заменён Android-
проверками overlay. Инвентарь: 48 источников, 253 формы, 2562 подписи; 74 storage
owners без изменения. Это не пиксельная приёмка ECARX. FIELD-002/003/005,
оставшийся SETUI и полнота runtime-backup продолжаются; новый APK пока не собран.

SOURCE продолжения FIELD-002/003: DimMenuVendorBridge выполняет регистрацию,
чтение getNaviMode и снятие callback вне MAIN. После ошибки контрольного чтения
снимает прежнюю подписку и повторяет подключение с ограниченным backoff. Поколение
отсекает callbacks остановленного/заменённого владельца; начальные события не
теряются, их аргументы копируются. Java Object-методы proxy корректны для SDK,
который хранит callbacks в Set/Map. Не выполняются новые switchNaviMode/AppOp/VA
команды, повторы действий автомобиля или disconnect общего AdaptAPI. Числовой
ответ SDK сам по себе не доказывает свежесть; зависший Binder не занимает MAIN,
но восстановление такого vendor-вызова не объявлено гарантированным.
LOCAL: четыре Android-теста соединения/отложенного ответа/реального reflection-
proxy PASS вместе с прежними DIM/HUD-проверками. Это устранение воспроизведённых
программных дефектов, не доказанная общая причина полевого отказа VA/полосы.

HUD/LCA пишет в DiagnosticJournal этапы submitted/connected/shell_result/completed,
код shell, признак truncation, проверенный режим и класс ошибки. Команды, секреты
и raw shell output туда не копируются. Установка по-прежнему требует allowlist;
её байты, хеши, offset и root/remount не менялись. Новый журнал позволит отличить
отказ ADB от exit 40/41/45…49, но причина прежнего аппаратного отказа остаётся OPEN.


SOURCE продолжения SETUI/backup к 3.0.4: MQTT, HA, Sprut, Phone, APNs, назначения
кнопок и оба вида сценариев используют общий черновик с Apply/Cancel. Для связи
и команд runtime-preview выключен, в том числе после Apply вложенного редактора;
некорректный ввод блокирует Apply без падения onPause. Вложенная отмена восстанавливает
также файлы/отложенные операции. APNs-файл и CE metadata сохраняются одной
журналируемой операцией; исправлена передача IV в Android Keystore. В кнопках
сохраняются неактивные назначения и независимое runtime-состояние. Команды штатных
действий выполняются только при итоговом Apply.

36 редакторов открываются в Android-матрице в двух темах при 1760×656 и шрифте 26.
Для выбранных элементов подготовлены реальные документы; проверяются вкладки,
footer, контраст переключателей, отсутствие перекрытия Back, Cancel/onStop.
У телефона разделы заданы явно и не зависят от локализованного текста. Каталог
включает строки ресурсов разных языков; уведомление имеет защищённый от темы
предпросмотр. Полный local Android-прогон до последних backup guards: 2049 tests,
397 suites, 0 failures/errors/skips. Последующие изменения проверяются ещё раз;
эти числа не подменяют итоговый CI exact tree.

BackupPreferences охватывает main и geely stores, включая новые XML и отложенные
записи кнопок. Добавлена явная миграция defaults 3.0.2/3.0.3 -> 3.0.4, сохранение
доступных системных оригиналов как частных файлов без установки, отчёт availability/
SHA-256 и запрет автоматического повторения импортированных системных patch flags.
В исполняемом round-trip удалены исходные ключи Keystore; секреты/APNs/CE/DE/URI и
неизвестные typed keys восстановлены с новыми тестовыми ключами. Подробная ревизия
владельцев и ограничения: docs/backup/FULL_BACKUP_CONTRACT_RU.md. Root, Bluetooth-bond,
действительность внешних токенов и аппаратные эффекты не гарантируются архивом.

Следующий проверяемый кандидат имеет Natro 3.0.4 / 208021337 (+1 к выданной 3.0.3).
Ветка публикации прежняя, сертификат прежний; Navigator 3.0.2 переиспользуется только
при точном совпадении DEX. Helper в этой ревизии не менялся, прежний iPhone gate открыт.
FIELD-002/003: общая физическая причина VA/белой полосы не установлена по имеющимся
логам. FIELD-005: точная причина прежнего отказа библиотеки требует нового результата
проверки на ГУ. Программные изменения не превращают эти пункты в принятую починку.
До сверки CI/подписи/артефакта новый APK и полная приёмка выпуска не объявляются.

LOCAL итог реализации: 2051 Android/JUnit/Robolectric test, 399 suites,
0 failures/errors/skips; 220 tool tests и 108 Java policy/source cases PASS.
Проверены 79 владельцев хранения. После визуальной проверки уточнены граница слова
«фон» (не «телефон») и постоянная доступность «‹ Назад» во вкладках; их Android-матрица
72/72 PASS после исправлений. Чистый CI обязан повторить весь набор на опубликованном дереве.

## 04.10.2026 — Natro 3.0.3 собран и подписан

По текущей команде на сборку получен Natro 3.0.3 / 208021336, 29 354 437 байт.
Build commit e09cdaa1f526027fefcb4a81e4dff4c9785e5e88,
tree 397a7f6175051859a0f5b6a1f73873d54bab69ab. CI 37193441474 и 37193441547 SUCCESS:
1983 Android-теста / 388 suites, 0 failures/errors/skips; 220 tool-тестов PASS.
Числа проверены по XML build-артефакта; хеши скачанных ZIP совпали с GitHub.
Стабильная подпись v2/v3, один подписант, zipalign 16 KiB, CRC, ресурсы,
package/label/min/target 28 и versionCode +1 против фактической 3.0.2 проверены.
Все 1515 payload entries сохранены при подписи. SHA-256 APK:
18bbf1018c92ebf9f23b3b9a070b301d1796f39e88d3bce82977fea1b61d0423.

Navigator из подписанной пары 3.0.2 повторно используется: новый classes19.dex
побайтно совпал. Его повторная установка не нужна, если установлена именно эта пара.
Helper имеет отдельные изменения и не обновляется Android APK. Инструкция,
полные ограничения и доказательства: docs/RELEASE_3_0_3_RU.md и
машиночитаемый docs/3.0.3-release-report.json. Наличие APK заменяет исторические
записи «APK не собран», но НЕ закрывает FIELD/SETUI, полноту backup, HOME пассажира
через overlay, причину VA/белой полосы, реальный HUD/LCA-отказ и KX11/iPhone gates.
Команда выполнена в части сборки и проверки APK; полное исполнение состава выпуска
по SETUI-007 не объявляется.

## 04.10.2026 — команда собрать APK после успешного CI

После публикации исходников и успешного CI 37191717472 пользователь поручил:
«Ну так собирай если все хорошо». Готовится Natro 3.0.3 / 208021336, обновление
поверх 3.0.2 / 208021335 с прежним package и сертификатом. Перед выдачей обязательны
сборка опубликованного дерева, тесты, подпись v2/v3, alignment, проверка версии и
побайтная сохранность payload при подписи. Повторное использование Navigator из
пары 3.0.2 разрешено сборщиком только при точном совпадении classes19.dex с SHA-256
342a80e3e03351828395e3a5603658e07a68fe5ae602e2159d13ea622b31079a.
Изменения Helper существуют отдельно и не устанавливаются Android APK.

Команда на сборку не является приёмкой FIELD/SETUI: пассажирский HOME через
overlay, оставшиеся сложные редакторы, общая причина VA/белой полосы, реальный
HUD/LCA-отказ и сквозная полнота backup/restore не закрыты. Полный выпуск завершённым
не объявляется; SETUI-007 и физические KX11/iPhone gates сохраняются. Доступный
APK и фактический результат его проверки будут отражены отдельной записью.

Первый build CI 37192880469 собрал APK и прошёл Android-набор, но остановлен четырьмя
ошибками среди 219 tool-тестов; выпуск по этому прогону не выдаётся. Изоляция
CandidateStagingTest не сбрасывала новый REUSE_NAVIGATOR_302 из окружения workflow;
исправлена изоляция и добавлены отказы при неверном 3.0.2 DEX/конфликте двух baseline.
Два прежних JVM-replay профилей не компилировали новую зависимость SettingsPreferences.
Все их проверки перенесены без удаления утверждений в PassengerPreferencesIntegrationTest
на Robolectric API 28 с настоящими Preferences/SettingsPreferences; заглушка нового
production wrapper не добавлялась. Локально оба replay и полный набор 220 tool-тестов
PASS (45,272 с, ещё 108 Java policy/source cases); окружение включало release-флаги.
Нужен успешный повтор всего build CI; production-код приложения в этой коррекции
не менялся, незакрытые требования выпуска сохраняются.

## 04.10.2026 — продолжение из нового чата, устранение удержания редакторов

04.10.2026 12:12 МСК пользователь ответил «Разрешаю» на явный запрос публикации
подготовленных коммитов 6c61249/ac30454 в публичный AGKulikov/Status, ветку
feature/natro-settings-complete-20261004. Разрешение снимает описанную ниже
блокировку push; прежняя запись о ней сохраняется как история. Публикация исходников
и результат GitHub CI учитываются отдельно от готовности APK и аппаратной приёмки.

Публикация выполнена через подключённый GitHub (у локального git нет учётных данных).
Удалённые 49e21f4/64ee405/0fb9379 соответствуют локальным 6c61249/ac30454/1ba35a2;
SHA каждого Git blob и каждого дерева совпали. Проверенный опубликованный HEAD:
0fb93794c52e0b1678040e9fffa5db1c41320045, tree 358fc276caa4c06389cabff44fef8b8ce0d931c7.
GitHub CI https://github.com/AGKulikov/Status/actions/runs/37191717472 завершён SUCCESS:
1981 Android/JUnit/Robolectric-тест, 387 suites, 0 failures/errors/skips; все 34
варианта экранов пройдены. Ещё 7 portable-проверок PASS. Количества проверены по
JUnit XML скачанного settings-ui-9.zip, artifact 11299581397, SHA-256
3156786c27487c99d814b0ad9a76879f217136e349aa686e1e8699ebd022edc4.
Запись этого результата меняет только документацию. FIELD/SETUI и аппаратные
проверки, отмеченные ниже OPEN, публикацией и CI не закрываются. APK не собран.

Пользователь поручил продолжить весь незавершённый состав со скриншота последнего
статуса. Опубликованное дерево c4d3ffc/d6ccf16 восстановлено без потери изменений.
Повторный CI 37187298402 завершён OutOfMemoryError после 33 вариантов редакторов;
это не успешный результат матрицы. В SOURCE найден цикл удержания закрытой Activity:
значение WeakHashMap сохраняло её через state/flush/reload. При завершении редактора
запись реестра заменяется закрытым маркером без View/Activity, освобождаются ссылки
на View и callbacks. Маркер запрещает также создание нового writable wrapper из
уничтоженной Activity; слабый ключ затем удаляется сборщиком. При пересоздании
сохраняется черновик, но старые контролы теряют право его менять. Это относится также
к редакторам водительского/пассажирского HOME. Добавлены проверки уничтожения всех
экранов матрицы и переноса черновика без записи/старых callbacks. Для большого
Robolectric-набора ограничены жизнь worker и heap; тесты/утверждения не исключены.
Результат повторного Android-прогона приведён ниже. FIELD-001…006, SETUI-005…007, полная runtime-копия
и итоговая сборка остаются открытыми; физическая проверка не подменяется CI.

Дополнение той же работы: deferred команды штатного HUD/приборки сохраняют
application context для ответа и не удерживают старую Activity вместе с черновиком.
FullBackupActivity имела тот же отказ на ГУ без DocumentsUI, что импорт иконок.
Добавлен встроенный выбор памяти/USB с runtime-разрешением, отменой и отбрасыванием
поздних ответов. Экспорт выбирает внешний Natro-Backups, создаёт уникальный файл
без замены существующего и перечитывает его хеш; неуспешный локальный экспорт
удаляется, если именно эта операция успела создать файл. Выбор импорта не запускает
восстановление. Пароль очищается при отмене/отказе. Формат контейнера, схема и
правила восстановления не меняются. JVM-проверка фактического архиватора и
транзакции (повреждения, неверный пароль, 7 прерываний, откат), а также локальных
путей/ссылок/защиты от перезаписи пройдена. Android picker/lifecycle и полная
матрица прошли локально (результат ниже). Миграция копии между версиями, runtime полнота всех
хранилищ, multi-process/Keystore/Navigator и KX11 остаются отдельными OPEN gates.
Отсутствие ошибки статического inventory не будет считаться их выполнением.

HUD/LCA: SOURCE-проверка теперь различает отсутствие модуля, ссылку, запрет чтения,
несовместимые SDK/ABI, неподходящий размер и неизвестный SHA. Успех требует финального
маркера с одним из четырёх известных режимов; код завершения 0 сам по себе недостаточен.
Кнопки записи заблокированы до проверки и после ошибки/неподтверждённой операции.
Перед фактической записью allowlist проверяется заново. Все четыре SHA, байты, offset,
размер и политика root/remount прежние. Изолированный запуск настоящего read-only
shell-проверщика прошёл отказные случаи без изменения файлов; Android-проверка
начальной блокировки кнопок пройдена. Это диагностика FIELD-005, причина реального
отказа на ГУ пока не установлена.

Локальный полный Android/JUnit/Robolectric-прогон после lifecycle/file-picker
изменений: 1981 тест, 0 failures/errors/skips, включая 34 варианта редакторов без OOM.
При визуальной сверке обнаружен дополнительный дефект светлой темы: подписи Switch
оставались белыми, поскольку CompoundButton наследует Button и исключался из смены
цвета. Исправлена именно подпись переключателя; добавлена проверка контраста
во всех разделах матрицы. Повторный прогон окончательного Java-дерева: 1981 тест,
0 failures/errors/skips, 387 suites, BUILD SUCCESSFUL за 58 секунд. Снимок светлого
Navigator повторно просмотрен: обе подписи видны, Назад не перекрывает разделы.
Ещё 7 Python/JVM/shell-проверок пройдены; inventory — 48 источников редакторов,
252 формы/2562 подписи и 74 проверенных storage owners. Workflow дополнен portable
проверками и backup inventory; YAML и встроенный Python проверены локально.

Публикация этих новых изменений в feature/natro-settings-complete-20261004 ещё
НЕ выполнена: автоматический контроль отклонил push в публичный AGKulikov/Status,
потребовав явного разрешения пользователя на публикацию. Это не ошибка Git/CI
и не основание обходить блокировку другим способом. Успешный локальный прогон
не называется GitHub CI и не заменяет проверки ГУ/iPhone. Новый APK не собран;
пассажирский HOME через overlay, весь остаток SETUI-005…007, общая причина VA/полосы,
аппаратная проверка модуля и полнота backup/restore по-прежнему не завершены.

Продолжение 04.10 после поручения «Ну так продолжай работу»: CI 37184799523
(fcda526e) завершил 1972 теста, 2 failures — NavigatorWindowSettingsActivity
передавала штатное пустое значение в строгий JSON decoder. Зависание MEDIA
в этом прогоне отсутствует; focused icon/recovery шаг PASS. Это не полная приёмка.
SOURCE-кандидат: пустое значение открывает существующие defaults без записи;
повреждённая/будущая схема показывает ошибку и не перезаписывается. Контролы окна
Навигатора подключены к общему Apply/Cancel вместо отдельной кнопки, которая
обходила общий flush. Добавлены Android-проверки сохранения, отмены, повторного
открытия и сохранности независимого HUD-профиля. Формат/defaults не менялись.
Визуальный просмотр снимков выявил перенос названий разделов при 26sp и перекрытие
первой вкладки кнопкой Назад. Расширена навигационная колонка, общий верхний отступ
включает её; проверки строки и непересечения добавлены в матрицу. Новый CI ожидается.
FIELD-001…006, SETUI-005…007 и сборка остаются незавершёнными.

## 04.10.2026 — пять полевых отказов 3.0.2, продолжить исправления

Повторная приёмка 04.10 10:00 МСК: пользователь подтвердил повторение одновременного
отказа VA и белой полосы, приложил status-widget-debug 4.zip. Связь симптомов
считать воспроизводимой, а не единичным совпадением; конкретная общая причина ещё
требует локализации. В новом журнале после white_bar 09:56:08.503 продолжаются
нажатия VA 09:56:27–32 и dispatch=va:1/3:100. Это подтверждает работу входного
распознавания в этом эпизоде, но не исполнение вложенного действия на MAIN.
Проверять общий downstream-путь окон/назначений; не объявлять восстановление
подписки кнопок достаточным исправлением. Сырые журналы не публиковать.
SOURCE-диагностика дополнена main_queued / handler_started / handler_returned /
dropped_expired_or_stale и ошибкой driver_handler_failed. Логируются только тип и
встроенное имя действия, без номеров телефона, адресов, payload сценария и raw target.
Срок действия нажатия не увеличивался, повтор команд не добавлен; это диагностика,
не исправление общей причины FIELD-002/003.

CI редакторов 37184050508 скомпилировал production/test Java, создал восемь снимков
HUD/приборки/HOME, затем завис на MediaPanelSettingsActivity и остановлен timeout
10 минут. Watchdog stack показывает цикл Robolectric idle на главном тестовом
потоке. Следующий стенд ограничивает продвижение vsync конечными интервалами
вместо попытки дождаться завершения бесконечного marquee. Полная UI-проверка OPEN.

Пользователь поручил продолжить исследование и исправление. Эти пункты дополняют,
а не заменяют полную переработку редакторов SETUI-005…007 и разрешённую сборку.
Сырые журналы остаются приватными; программные тесты не закрывают приёмку KX11/iPhone.

| ID | Требование | Состояние / приёмка |
|---|---|---|
| FIELD-001 | После разрыва Bluetooth Helper восстанавливает маршрут без ручного перезапуска. Проверить задержанные фоновые события, тайм-аут остановки и позднее подтверждение owner-zero; не создавать второго владельца и не сбрасывать Bluetooth/сопряжение. | ОШИБКА: журнал Helper 04.10, потеря CONTROL 08:45:23, поздняя обработка 08:49:29 и stopTimeout, ручной retry 08:49:35. Причина приостановки процесса отдельно не доказана. |
| FIELD-002 | Проверить повторное появление белой полосы вместе с отказом VA, восстановление режимов и владельцев после обновления/перезапуска. Совпадение симптомов не считать доказательством одной причины. | ОШИБКА по сообщению пользователя; исходная локализация и регрессии в работе. |
| FIELD-003 | Восстановить исполнение назначений VA, а не только приём нажатий; отделить потерю входного канала от отказа назначенного действия. | ОШИБКА; журнал содержит dispatch VA без подтверждённого результата. GATE-112 остаётся открытым. |
| FIELD-004 | Пассажирский HOME открывается независимо на display 3 без требования вручную переносить всё приложение и без переноса водительского HOME/настроек. Исследовать отдельный overlay-владелец; не заменять полноценный HOME урезанной панелью. | ОТРИЦАТЕЛЬНАЯ ПРИЁМКА PASSHOME-001: launch_submitted не доказывает правильного окна. Прежние source/JVM результаты сохраняются только как программные. |
| FIELD-005 | Проверка модуля управления «машинкой» должна давать явный результат и разблокировать только действительно проверенные операции. Устранить цикл «выполните проверку» после нажатия проверки; неизвестную библиотеку/неуспешную проверку не принимать за поддержанную. | ОШИБКА по сообщению; журнал фиксирует HudLcaPatchActivity, но не результат проверки. Необходимы проверка состояния UI и диагностируемый отказ. |
| FIELD-006 | Импорт своих PNG/JPEG для приложений телефона работает на ГУ без системного DocumentsUI/выбора файлов; доступен встроенный выбор памяти/USB с запросом разрешения и без потери прежней иконки при отказе/отмене. | ОШИБКА подтверждена фотографией 04.10 09:54 МСК: «На устройстве нет выбора файлов». PhoneAppIconsActivity имеет только ACTION_OPEN_DOCUMENT и завершает выбор при ActivityNotFoundException. Исправление и регрессии в работе. |

Последний CI редакторов 37181942921 завершился failure; готовность выпуска не заявляется.

Продолжение 04.10, SOURCE-кандидат: устранены две ошибки компиляции этого CI
(несуществующий public API CE-контекста и локальная вместо поля previewHost).
Для журнала Apply добавлен Android-тест раздельного восстановления одноимённых
CE/DE preferences, в том числе вызова recovery через DE-контекст.
В Helper убрано синхронное ожидание main queue при beginBackgroundTask: Apple
допускает этот API на фоновом потоке. Это устраняет найденную блокирующую зависимость,
но не доказывает причину 246-секундной паузы и не закрывает поздний stopTimeout.
Контрактные Python/source проверки Helper пройдены; Apple-SDK и iPhone ещё OPEN.
Исправление Helper требует отдельного обновления iPhone, не только Android APK.
HUD/LCA теперь различает неуспешную проверку и неизвестный результат установки,
показывает исходную ошибку, блокирует повторные кнопки на время операции и проверяет
ответ reboot вместо безусловного успеха. Причина отказа на машине пока не доказана;
байты патча, allowlist и условия записи не изменялись. Добавлены тесты сообщений.
FIELD-001…005 и SETUI-005…007 остаются открытыми до соответствующей приёмки.

Следующий SOURCE-кандидат FIELD-001 добавляет один автоматический retry после
stopTimeout только для local-only same-role восстановления: нужны freeze,
terminal и ownerCount=0 именно source epoch/generation/role; противоречивые,
чужие callbacks, другой failure и ошибка durable-записи не разрешают retry.
Повтор проходит существующий persisted новый epoch и заново полный drain;
сам expired reducer не превращается в ACTIVE. Лимит сбрасывается только после
точного authenticated peer-ready, не после локального advertising. Добавлены
исполняемые Swift-регрессии задержки 246195 мс и отдельный Apple-SDK CI.
До результатов CI и iPhone это кандидат, не закрытый FIELD-001.

CI Helper 37184234544 / commit 98e68647: PASS portable contracts, исполнение
production Swift late-stop regressions и Apple-SDK компиляция приложения/extension
(unsigned simulator). Это не IPA для установки и не физическая проверка iPhone.
FIELD-006 SOURCE: добавлены ACTION_GET_CONTENT fallback и собственный диалог
памяти ГУ/USB/Natro-Incoming без зависимости от внешней Activity; запрос разрешения,
отмена и поздние результаты не сохраняют иконку. Формат/лимиты PNG/JPEG прежние.
Добавлены проверки списка, выхода за корень/symlink и Android-тест выбора/отмены;
результаты нового Android CI ещё ожидаются. Сохранность override-store не заменяется
обещанием исправления всех ошибок импорта, аппаратная приёмка FIELD-006 OPEN.

CI 37184613997 / commit 0a1ad65f: отдельный шаг Focused icon import and recovery
regressions PASS (LocalImageFilesTest, LocalImagePickerTest, HudLcaPatchMessageTest,
SettingsApplyJournalTest). Полная матрица редакторов этого прогона ещё не пройдена.

## 04.10.2026 — отрицательная приёмка полноты 3.0.2: переделать редакторы полностью

Пользователь отверг выдачу незавершённой работы и поручил полный анализ и переработку.
Это продолжение разрешённого выпуска, включая сборку APK после реализации, а не
перенос SETUI-003 на будущий релиз. Исторические записи о 3.0.2 ниже сохраняются.

| ID | Требование | Состояние / приёмка |
|---|---|---|
| SETUI-005 | Реально переработать все сложные формы и вложенные редакторы HUD, приборки, HOME водителя/пассажира, панелей, шторки, плиток, уведомлений, назначаемых действий, сценариев и подключений. Индекс подписей поверх старой формы не исполняет SETUI-003. | В работе: полный инвентарь форм и контролов; требуется покрытие каждого редактора. |
| SETUI-006 | Разделы содержат сами элементы управления; единые крупные контролы, точные шаги и ввод значений, образцы цвета/прозрачности, доступный предпросмотр. Применить/Отмена проверяются для изменений, вложенных окон, выхода и повторного открытия; отменённые значения не записываются при onStop. | В работе; подтверждение по исполняемым Android-проверкам и снимкам интерфейса, аппаратная проверка KX11 отдельно. |
| SETUI-007 | Не выдавать следующую промежуточную сборку как исполнение поручения. Перед APK сверить инвентарь, документацию, сохранность существующих данных и все известные незакрытые программные части выпуска. | Открыто до завершения реализации и проверок. |

Промежуточная проверка 04.10: CI 37180146892 скомпилировал код и выполнил unit-набор,
включая изменение/отмену вложенной формы HUD; это не приёмка всех редакторов.
Расширенный прогон 37180683094 остановлен лимитом времени: в новом тестовом стенде
пропущен onPostCreate (поэтому не найден footer), затем завис кейс медиаредактора.
Стенд исправляется, результат не объявлен успешным. Добавляются журнал Apply,
отмена HOME, маршруты вложенного поиска и отложенные до итогового Apply штатные
команды: предпросмотр/Cancel не должны отправлять команды автомобилю. IDs, зоны
и значения существующих команд не меняются; аппаратная приёмка отдельно.


## 03.10.2026 22:16 МСК — завершить состав выпуска и собрать APK

Прямая команда пользователя: «Реализовывай все что еще не реализовано для этого
выпуска и собирай апк». Она отменяет прежний временный запрет APK и откладывание
настроек/полной копии для этого выпуска. Реализовать SETUI-001–004, контракт полной
копии/проверки/восстановления и оставшийся согласованный состав; отдельно включить
сервисный HUD/LCA-патчер с точной allowlist, возвратом и без автоматического применения.
Анализ mHUD не означает перенос чужого JPEG-конвейера; прямой Surface сохраняется.
Кандидат Natro 3.0.2, versionCode 208021335, package и стабильная подпись прежние.
Перед выдачей — опубликованные исходники, Android unit/компиляция, проверки
подписанного APK; KX11 не объявлять пройденным без фактического испытания. Если
потребуется новый протокол собственного мода Navigator, выдать совместимую пару.
Статус: В РАБОТЕ; готовность всех блоков и артефакта ещё не заявляется.

### Реализация кандидата 3.0.2 (проверка продолжается)

Добавлены: зашифрованный архив NATROBK1, типизированные CE/DE preferences и файлы,
перенос URI и секретов, изолированная проверка, журнал восстановления, сохранённые
точки отката и отдельный процесс обслуживания. Navigator участвует через проверенный
по подписи канал собственной геометрии; требуется обновлённый мод из этой пары.
Декодеры конфигураций сравнивают записанные поля с фактическим результатом; defaults
и неизвестные сохранённые поля отражаются в манифесте. Старый JSON остаётся неполным.
Меню переведено на 11 разделов, сохранение позиции/поиска, тему и крупный текст;
поиск параметров строится из подписей элементов, добавлен индекс разделов редактора.
HUD/LCA — отдельная операция ADB с точными исходными SHA/байтами, резервным оригиналом
вне Natro, атомарной заменой и повторной проверкой; перезагрузка отдельная.
Статус всех новых блоков: SOURCE IN PROGRESS, Android/артефакт/аппаратная приёмка ещё
не закрыты. Прежние OPEN-гейты не переименовываются в пройденные.

## 03.10.2026 — уточнение состава: структура и оформление настроек

Пользователь указал, что переработка настроек и их оформления пропущена в итоговом
перечне следующей сборки. Восстановлены требования из аудита настроек от 16.09.2026
и обсуждения 03.10.2026. Структура и требования подготовлены; реализация нового UI
не завершена. В текущем SettingsDestinationCatalog остаются 6 групп, поэтому
добавление новых экранов пассажира не считается выполнением полной переработки.

| ID | Требование | Статус / приёмка |
|---|---|---|
| SETUI-001 | Единая структура из 11 разделов: Главный экран; HUD; Экран водителя; Панели и шторка; Навигация и музыка; Автомобиль и кнопки; Телефон и обмен; Умный дом; Сценарии и команды; Копии и профили; Приложение и обслуживание. У параметра один владелец; переходы ведут к тому же редактору. HUD и приборка независимы, телефон отделён от умного дома. | Требования подготовлены; новая структура в коде НЕ реализована. |
| SETUI-002 | Увеличенный шрифт с ориентиром MConfig; единые светлая/тёмная темы, строки, переключатели, поля и диалоги без переписывания размеров текста пользовательских панелей. Разделы слева/содержимое справа; поиск по вложенным параметрам, один понятный «Назад», сохранение выбранного раздела, прокрутки и поиска при возврате. | Требования подготовлены; общий проход экранов, Android/UI и KX11 OPEN. |
| SETUI-003 | Сложные настройки организовать как «Основное / Состав / Оформление / Положение / Поведение / Дополнительно». Цвета и прозрачность — визуально с образцом; размеры/положение — ползунки с точными шагами и живым превью. «Применить» сохраняет; «Отмена» возвращает исходное состояние, включая превью. | Требования подготовлены; единая реализация и приёмка всех редакторов OPEN. |
| SETUI-004 | При реорганизации сохранить файлы, ключи, значения, ID, порядок и связи; обычное обновление не требует очистки/экспорта/импорта. Проверенную полную копию и возврат подготовить до изменения рабочих настроек. Не объявлять контракт backup готовым архиватором или новый UI готовым по добавлению отдельных экранов. | Полная копия и переработка UI ещё не реализованы. APK по-прежнему не собирать. |

Исправлено [итоговое описание](docs/NEXT_BUILD_PREPARATION_2026_10_03_RU.md): этот
блок относится к подготовленным требованиям и ожидающей реализации работе,
а не к уже готовым исходникам нового интерфейса. Предыдущие требования сохранены.

## 03.10.2026 — лаунчер пассажира и «Домой пассажир»

| ID | Требование | Статус / приёмка |
|---|---|---|
| PASSHOME-001 | В следующую накопительную версию после 3.0.1 добавить отдельный лаунчер пассажира — аналог основного HOME, с тем же редактором и возможностями, собственной компоновкой и настройками. Запуск только на пассажирском display 3, отдельная Activity/task, без переноса водительского HOME и без fallback на display 0. | SOURCE/JVM подготовлено; явная Activity/task и проверка недоступного дисплея проходят локально. Android/KX11, одновременные экраны и повторное открытие OPEN. |
| PASSHOME-002 | Во все назначения коротких/долгих действий и физических кнопок добавить «Домой пассажир», открывающее именно пассажирский лаунчер Natro. Сохранить прежние ID и смысл PHOME, открывающего штатный ECARX. | SOURCE: общий каталог, исполнители, физический ID 108 и TapAction виджетов. JVM: старый PHOME/уникальность ID и сохранение действия проверены; аппаратный вызов OPEN. |
| PASSHOME-003 | Настройки, приложения, избранное, редакторы и сценарные оформления пассажирского HOME не изменяют водительскую компоновку; внутренние переходы сохраняют профиль/экран. Новые постоянные значения автоматически включаются в backup inventory и JSON; общая полнота старого backup не заявляется. | SOURCE/JVM: раздельные ключи, миграция, JSON round-trip и будущие ключи проверены. Общие автомобиль/медиа/system-bar политики сохранены. Android/KX11 и полный runtime backup OPEN. |

Пользователь подтвердил рабочую ветку `feature/natro-map-trip-audit-20260912`.
Финальный APK пока не собирать; версии и подпись не менять, публикация с [skip ci].
Пассажирская панель и её избранное из предыдущего поручения остаются в составе.
[Описание реализации и проверок](docs/PASSENGER_LAUNCHER_2026_10_03_RU.md).
Пользователь повторно подтвердил запрет APK и запросил итог всего накопленного:
[состав следующей сборки](docs/NEXT_BUILD_PREPARATION_2026_10_03_RU.md).

## 03.10.2026 — пассажирская боковая панель и сопутствующие окна

Пользователь поручил добавить аналог основной боковой панели на пассажирском
экране: сохранить логику наших настроек, взять размещение из приложенного
MonjaroPanel 3.2.1. Дополнительно явно включить сопутствующие панели избранного
и остальные окна. Настройки, коллекции избранного, каталог приложений и scope
сценариев пассажира независимы от водительских; окна не перенаправляются на
основной экран при недоступном пассажирском.

SOURCE: общий редактор/renderer, отдельные настройки и foreground owner display 3,
DisplayListener/retry, избранное/приложения, короткие/долгие действия, сценарии
PASSENGER, запуск с launchDisplayId, восстановление настроек через существующий
JSON. [Описание, доказательства и ограничения](docs/PASSENGER_PANEL_2026_10_03_RU.md).
Локальные JVM-проверки и Java syntax пройдены; Android compile и проверка на ГУ
OPEN. Не заявлять проверенными штатный климат/оконный Navigator на внешнем
дисплее. APK не собирать, версии/подпись не менять. Старый backup в целом остаётся
неполным; новые постоянные ключи включить в будущий общий адаптер автоматически.


## 03.10.2026 — восстановление кнопок после замены APK и задержки MEDIA

Пользователь уточнил: в 3.0.1 кнопки не работали после обновления до холодного
старта; поручил исправить подключение и отдельно задержки MEDIA. Успех последней
сессии не закрывает дефект обновления. [Разбор и изменения](docs/BUTTON_UPDATE_RECOVERY_2026_10_03_RU.md).
SOURCE: явное переподключение при MY_PACKAGE_REPLACED, повторяемое восстановление
маршрутов с ограничением попыток, повтор READ_LOGS, удаление чтения настроек из
обработки MEDIA, проверка полного возраста события и раздельные замеры задержек.
Сохранённые назначения не меняются, синтетические нажатия не посылаются.
Локальные replay-проверки пройдены; Android/KX11 и точная причина отказа источника
остаются OPEN. Новое поведение отбрасывания устаревших MEDIA не выдавать за
устранение задержки XSF. Не собирать финальный APK.

## 03.10.2026 — ручные иконки телефона и очередь после восстановления

Пользователь потребовал отдельное меню всех сопоставлений приложение/название/
иконка, замену скачанных значков своими JPEG/PNG и добавление для неопознанных
приложений. Дополнительно: в полную копию включить перечень ранее сопоставленных
автоматических иконок и скачивать недостающие сразу после активации восстановления,
без ожидания новых уведомлений. Свои файлы включать непосредственно, приоритет
сохранять; при отсутствии сети список не терять, ошибку сети показывать отдельно
от полноты настроек. Проверка копии не запускает сеть.

SOURCE: новый экран/поиск/ручное добавление/сброс приоритета, отдельный каталог
своих файлов, source_url и манифест автоматических загрузок; фоновая очередь
при старте store и повтор через 15 минут. [Описание и ограничения](docs/PHONE_NOTIFICATION_ICONS_RU.md).
JVM-тест файлового store и синтаксическая проверка прошли. Android/KX11 и полный
архиватор остаются OPEN. Старый JSON новые файлы не сохраняет. APK не собирать.

## 03.10.2026 — полнота копии при любом расширении функционала

Пользователь поручил подготовить гибкий механизм, автоматически включающий все
новые параметры, и потребовал проверить отсутствие пропусков всех настроек.
Новые постоянные ключи/файлы включаются по умолчанию, без ручного export-списка.
Учитываются исходные типы, эффективные defaults, все вложенные поля, секреты,
CE/DE, внешние ресурсы и собственный блок Navigator. Неизвестный ресурс блокирует
заявление о полноте. Системные команды/патчи не исполняются при проверке/импорте.

Подготовлены [контракт](docs/backup/FULL_BACKUP_CONTRACT_RU.md), машиночитаемый
реестр 27 хранилищ приложения + Navigator, 55 владельцев доступа и source-check
с пятью mutation-тестами. Это подготовка реализации, НЕ готовый новый архиватор.
Старый JSON остаётся неполным. Проверки реального архива/аварийного восстановления
и Android/KX11 остаются OPEN; финальный APK не собирать.

Пользователь подтвердил фактическое скрытие машинки приложенным HUD/LCA-патчем
на своём автомобиле. Сохранить эту механику при будущем переносе, отдельно усилить
запись/восстановление; не расширять подтверждение на неизвестные прошивки.

## 03.10.2026 — принудительная ночь HUD/приборки и защита стартового кадра

По указанию пользователя «Давай но не только для худ, но и для панели приборов»
независимые карты HUD и CLUSTER всегда получают ночной режим до подключения
Surface и при повторном применении профиля. Старые сохранённые/импортированные
профили нормализуются в ночь; настройки показывают фиксированное значение.
MAIN сохраняет свой выбор день/ночь/авто. Это заменяет прежнюю возможность выбора
темы именно двух внешних карт, но не тему остальных виджетов или всей системы.

SOURCE/LOCAL TEST: подтверждённый непрозрачный белый кадр больше не открывается
по одному лишь истечению 800 мс; проверка продолжается до пригодного кадра.
Отказ чтения сохраняет ограниченный fallback; отдельный watchdog 400 мс защищает
от зависшего PixelCopy. Поэтому при недоступном readback абсолютное отсутствие
вспышки не гарантируется. Поздние callbacks из старой попытки/Surface игнорируются.
Ожидания тайлов/ACK нет; уже показанная карта повторно не скрывается.

Проверены 6 Python/JVM replay-тестов (включая 12 сценариев владельцев), а также
исполнен новый тест миграции конфигурации на production-классе: все сочетания
старых day/night/auto, round-trip, defaults и независимость MAIN проходят.
Полная Android-сборка и проверка на KX11 не выполнялись; GATE-107 остаётся OPEN.
Финальный APK не собирать, версии/подпись не менять.

Предложение по вопросу переноса HUD/LCA-скрипта во встроенный ADB: отдельная
сервисная операция с выбором режима и восстановлением, а не обычный checkbox.
Требуются root/remount, точные SHA/размер/байты поддерживаемой vendor-библиотеки,
проверенная оригинальная копия вне приватного каталога приложения, атомарная
замена с проверкой метаданных и повторным чтением, безопасное восстановление
после разрыва связи/остановки процесса. Неизвестная версия блокирует запись.
Перезагрузка ГУ — отдельное явное действие. ADB не заменяет root и проверки.
Этот перенос пока только предложение: код патчера и запись в автомобиль не выполнены.

## 03.10.2026 — анализ пары mHUD7.1 и модифицированного Navigator30.3.0

Пользователь поручил разобрать экономию ресурсов карты HUD, возможную связь с
белым стартом и сравнить переключатели HUD/«машинки» с прежним ADB-скриптом.
Запрет финальной сборки APK сохраняется. Результат:
[технический разбор и предложение](docs/MHUD_7_1_MAP_AND_CONTROLS_AUDIT_RU.md).

STATIC: референс использует OffscreenMapWindow8fps, screenshot/JPEG60/broadcast
не чаще150мс, два decode-буфера и последний ожидающий пакет. Это не доказательство
минимального потребления: есть readback, encode/decode и дополнительная bitmap-copy.
Первый screenshot задержан800мс, ночь принудительна; проверки белизны в изученной
цепочке нет. Natro сохраняет прямой Surface-путь и пользовательские FPS/детализацию.

Локальный replay production MapBootstrapPolicy подтверждает: при800мс разрешён
показ даже известного белого кадра. Это ограничение защиты3.0.1, не установленная
физическая причина белого буфера. Переработка старта пока предложение: отделить
известный белый результат от отказа readback, проверить начальный буфер у источника
и ограниченное восстановление. NAV-019/020/021 и GATE-107 не закрываются; бесконечное
ожидание тайлов/ACK и ухудшение качества без выбора пользователя остаются запрещены.

mHUD запрашивает HUD_ACTIVE/AR_ENGINE через Settings/ECARX. Прежний HUD/LCA-скрипт
патчит32 байта точной vendor .so и подменяет IntellDrv; механизмы различны.
AR-пункт не доказывает скрытие штатной машинки DIM. Перенос автомобильных записей
не выполнен, массовый перебор ключей/зон из референса не утверждается. Обновлены
техническая база и открытые вопросы; исполняемый код/версии/подпись не менялись.

## 03.10.2026 — накопление исправлений, APK пока не собирать

Пользователь сообщил полный отказ кнопок в 3.0.1; новый журнал этой версии ожидается.
Журнал status-widget-debug(20261003-112347).txt относится к 3.0.0: события MEDIA
поступали в обработчик с возрастом до47312мс, очередь после получения0–10мс.
Это не устанавливает виновника задержки доставки и не доказывает причину отказа3.0.1.
Отдельно зафиксировано зависание MAIN12241мс при проверке ANCS. Аппаратная приёмка
кнопок отрицательная; заявления о подтверждённом исправлении не допускаются.

После сравнения monjaro-selector1.1.0 пользователь поручил включать изменения в
следующую накопительную версию, «Финально Апк пока не собирай». Исходники/проверки
разрешены; финальная сборка/подпись APK отложены до нового указания. Существующий
3.0.1 не пересобирается. Коммит накопления помечается [skip ci], чтобы push не запустил
workflow с assembleGeelyRelease.

Селектор: выбор цели отдельно от подтверждённого режима; один выполняемый запрос,
последующие свежие щелчки меняют цель от предыдущего выбора. Просроченная ожидающая
цель не отправляется; ошибка сбрасывает её и запускает чтение фактического режима.
Активная подсветка только после подтверждения. Автоповторы записи из upstream
не переносятся. Добавлены «Первый щелчок открывает панель» (defaultOFF), время после
тапа250–5000мс (default500мс), исправление ложной подсветки первого пункта карусели.
UNKNOWN255 и неописанные коды не выдаются адаптером за реальный режим.
Это заменяет прежнее отклонение всех повторных команд во время выполнения из
описания DRIVE-005; подтверждение режима и GATE-104/105 сохраняются.
Статус: исходники следующей версии, локальные проверки; APK и проверка на KX11 не выполнены.


## 16.09.2026 — выпуск 3.0.1 собран, аппаратная приёмка ожидается

Исходники опубликованы: `5c2dd49944da6c16077219108a45c5b3721495c6`, tree
`463db6d54b8db61e18fcf88d408e477a2de30480`. CI 35141843508 и 35141843484 — SUCCESS:
1913 Android unit-тестов, 203 tool/replay-теста (108 Java policy/source cases) без
ошибок. Natro 3.0.1/code208021334 подписан прежним сертификатом; package неизменен,
v2/v3 и zipalign 16 KiB проверены, все 1513 payload entries сохранены при подписи.
SHA-256 APK: `7ffbb0968877ac8897d609f9b56dd0ecb0adaeee6a5663a4e764e0e8dbf75ad3`.
Navigator из пары 3.0.0 совместим: новый DEX побайтно совпал с выпущенным мостом.
Выпускается только обновление Natro; Helper не менялся. Протокол:
[docs/releases/3.0.1/README_RU.md](docs/releases/3.0.1/README_RU.md).
Аппаратные GATE-107/112 и проверка холодного запуска/полосы остаются OPEN; команды
на автомобиль не выполнялись. Настройки/резервное копирование остаются отложенными.

## 16.09.2026 — поручено исправить весь вечерний разбор, кандидат 3.0.1

Пользователь: «Давай, исправляй все что нашел». Настройки/резервное копирование остаются
отложенными. Следующая версия Natro 3.0.1/code208021334 сохраняет package и сертификат;
Navigator из пары3.0.0 совместим, его исходники/протокол в этом изменении не меняются.

Реализовано в кандидате: ранняя подписка дополнительных кнопок после разблокировки
независимо от UI/integrations-ready; единая транзакция восстановления сохранённых XSF
маршрутов с одним запросом перезапуска; отдельная coalesced commit-очередь runtime
настроек без apply-finisher на MAIN; исходный deadline команды селектора сохранён при
переходе на MAIN, в Intent сервиса и до команды после чтения состояния автомобиля.
OEM-полоса читает актуальный DIM/getNaviMode перед выполнением в shell-очереди, использует
Global только как fallback, не переносит первый deadline при серии уведомлений и
сверяет AppOp каждые5с; при реальном уходе из mode3 возвращает allow.

NAV-019 уточнён конечной защитой первого показа: собственная проверка старта отдельно
от диагностического журнала, пауза200мс, отсеивание только практически сплошного
непрозрачного белого образца; прозрачные/частично загруженные карты допустимы. Независимый
deadline800мс раскрывает поверхность при отказе/зависании PixelCopy, без ACK тайлов.
Это не прежний бесконечный content/ACK gate. Живая карта повторно не скрывается.
Гарантия исчезновения белого кадра не заявляется до физической приёмки GATE-107.

VA: найден отсутствовавший вариант в ранее присланном XSF APK SHA256
c4e380408d952298370ce8f9df177e902233c2a24825f15a02c1dbf371fccc14.
ECarXRVoiceAssistAction.getKeyCode=200231; DOWN/UP → vr_pressed/vr_released,
short/long → ECARX_KEY_RVOICEASSIST_EVENT. Добавлены равнодлинные обратимые замены
только при полном наборе трёх маршрутов, идентифицированном классе и совпадении SHA
исходного системного APK. Старые варианты MConfig сохранены. Физическая приёмка GATE-112
открыта. Исходный дамп и закрытые APK в публичный Git не добавляются.

Новые replay проверяют серии mode-уведомлений, устаревший режим в очереди, приоритет
DIM readback, внешний сброс AppOp, OFF в очереди, конечный срок действия селектора,
частичное восстановление batch, write coalescing/ошибку сохранения, зависший readback,
непрозрачный белый/прозрачный кадр, смену владельца Surface и точный VA roundtrip.
На этом checkpoint Android CI, подпись и выдача APK ещё предстоят; source/replay
не закрывают аппаратные gates. Предшествующие записи об этапе без исправлений — история.

## 16.09.2026, вечер — повторная отрицательная приёмка 3.0.0 и разбор журнала

Пользователь отложил обсуждение настроек/резервной копии и сообщил: белый экран карт
сохранился; обработка кнопок поздно начинает работать после холодного запуска; при
активных нажатиях возвращается белая полоса, хотя её скрытие включено. Текущий этап —
анализ этих трёх симптомов, без изменения приложения, нового APK и установки.

Источник: `status-widget-debug(20260916-183931).txt`, SHA-256
`4918ba13b240b4553cf523786b8a5f55c79229ddc79a3730d7521b95b8fd42ed`, 4476 строк,
20:35:58.966–21:30:24.009; Android 9 / QUALCOMM KX11 / Natro 3.0.0. Ревизия разбора
`39d4893d258a4808ff7e54f83c424351121c41e2`; app/navigator-mod/wechat-compat совпадают
с исходниками подписанной 3.0.0. Установленный Navigator побайтно по этому журналу
не идентифицируется. Пользовательский журнал в публичный репозиторий не добавлен.

- NAV-020/021, GATE-107: в 21:20:57.721 приборка уже раскрыта (`alpha=1`), а образец
  поверхности полностью непрозрачный белый (`white_permille=1000`, `luma=255..255`).
  `white_span_ms=0` при одном образце не измеряет длительность вспышки. Source replay
  воспроизводит раскрытие обоих дисплеев при callback старого буфера после отправки
  lease. В журнале это гипотеза: timestamp SurfaceTexture зависит от производителя,
  напрямую сравнивать его с uptime нельзя. Происхождение белого кадра не доказано.
  GATE-107 остаётся открытым с повторным отрицательным результатом; NAV-019 сохраняется:
  нельзя возвращать обязательное ожидание tiles/ACK/PixelCopy, скрывающее карту навсегда.
- Кнопки: обычный запуск VehicleButtonController зависит от first useful surface и
  integrations-ready. MEDIA имеет отдельный cold receiver. Автовосстановление маршрутов
  повторно использует ручной apply с запросами перезапуска XSF. В 21:24:51.903 main
  BLOCKED в QueuedWork; queued-work-looper в SharedPreferencesImpl/FileDescriptor.sync;
  восстановление через 7510 мс. Точный файл настроек и физическая задержка кнопки не
  установлены. Replay подтверждает: DriveSelectorController переносит действие на MAIN
  без повторной проверки срока, поэтому проверка 750 мс в submit не ограничивает его
  фактическое позднее выполнение. Требуется проверять свежесть перед эффектом.
- CLUSTER-028 / GATE-091: Natro сам подтверждает `allow` при NaviMode=1, в том числе
  21:22:33.439 и 21:26:54.125. Ранее окно Natro отмечено видимым; это не доказывает
  фактическое владение пикселями DIM. Replay показывает откладывание команды бесконечно
  возобновляемым debounce 1500 мс, отсутствие сверки при внешнем сбросе AppOp без события
  режима и краткий stale allow из очереди shell. Внешний сброс и связь изменения режима
  с конкретной физической кнопкой в данном журнале не доказаны. Безусловный deny во всех
  режимах не согласован; требуется сверять действительный режим/владение дисплеем.
- BUTTON-001 / GATE-112: 20:53:22.594, отключение штатного VA отклонено с `Missing VA
  routes`, `applied=false`; исполнение собственного действия не подтверждает подавление
  штатного. Gate остаётся открытым.

Изолированные JVM replay выполнили 7 сценариев на извлечённых без изменения методах:
контроль неотправленной поверхности; старый буфер HUD/приборки; allow при включённой
настройке и mode1; starvation debounce; внешний сброс AppOp; stale mode в shell-очереди;
поздняя команда селектора после 7510 мс. Результат — воспроизведение поведения/дефектов,
не приёмка исправления, не GPU-эмуляция и не аппаратный результат. Новых CI/APK нет.

## Выпуск 3.0.0 — итог сборки и подписи 16.09.2026

Подписанная пара **Natro 3.0.0 / 208021333 + Navigator 30.3.0 / 739564630**
собрана из source `53339a110d49e197895ec738893ada628a5f6b87`,
tree `ebc624d994c381f100ef81a7ada55dc23eea9a61`.
CI `35116517157` (кандидат) и `35116517239` (независимая проверка исходников)
успешны: 1913 Android unit-тестов и 200 tool-проверок без ошибок/пропусков,
Navigator bridge собран D8 с min-api 28, клиент JavaScript прошёл syntax check.
Архив скачан и сверен с GitHub digest; исходный APK и classes19 сверены с manifest.

SHA-256 установочных APK:

- Natro: `247b86bf179c8ad25e46b0d12a474eaaefff1e463802a47d05fd6429f488a39c`, 29 067 564 байта.
- Navigator: `f6c3e4a827210c7588cd508e6fc176072c50056944b280473e3bba0d3d981b55`, 156 571 242 байта.

Один прежний сертификат пары, v2/v3 и zipalign 16 KiB проверены официальными SDK
инструментами. Natro min/target 28, не debug, прежний пакет/label, versionCode +1;
все 1513 payload entries совпали с unsigned CI. Navigator сохраняет manifest,
ресурсы и native библиотеки pinned 2.9.8, 17 226 payload entries совпадают;
изменён только classes19.dex, SHA-256
`b73c91580683a0b8ccd85c746f5ee290bd70cc9ea9e54e397839a028be7cf142`.

NAV-020/021, MAP-069…072, MUSIC-025…027, SERVICE-003 и BUTTON-001 имеют статус
**ВКЛЮЧЕНО В ПОДПИСАННУЮ 3.0.0; SOURCE/CI ПРОЙДЕНЫ; НУЖЕН KX11**.
GATE-107…112 остаются открыты: фактическое отсутствие белого старта/мигания/точек,
размещение таблички, время конкретных песен, PIN/HOME и штатные эффекты всех кнопок
требуют проверки на автомобиле. Зависания самого MConfig исключены пользователем.
Протокол и машиночитаемые отчёты: `docs/releases/3.0.0/`.

## Окончательное уточнение выпуска 16.09.2026 — 3.0.0

Пользователь: «Версия должна быть 3.0.0. Зависания мконфиг не интересуют больше».
Текущий готовящийся выпуск переименован в **Natro 3.0.0 / 208021333**;
2.10.0 не выпускался, его упоминания ниже сохраняются как история checkpoint.
Это явное пользовательское исключение из автоматического выбора следующего имени
по REL-004; versionCode остаётся +1 к установленной 2.9.9 / 208021332.
Зависания самого MConfig исключены из активной задачи. Ранее порученные исправления
кнопок Natro и проверенная логика подавления штатных действий остаются в составе
Natro. Новых исследований зависаний MConfig не требуется.
Остальной набор исправлений, стабильная подпись, обновление поверх установленного
приложения и обязательная пара с Navigator сохраняются. Актуальный протокол:
`docs/releases/3.0.0/README_RU.md`; GATE-107…112 не закрываются сменой номера.

## Кандидат 2.10.0 — продолжение полного исправления 16.09.2026

CI первого checkpoint `00dbbb99514023c36bb69a194ed259485314aca3` скомпилировал Android
и выполнил 1913 тестов: один прежний source-contract проверял удалённый комментарий
о камере без направления. Проверка обновлена на фактический цикл направлений и
дополнена исполнением случая без сектора; выпуск до повторного успешного CI запрещён.
Скрипт offline-подписи дополнен сравнением каждого payload ZIP entry; для Navigator
единственное разрешённое изменение — classes19.dex из manifest кандидата.

Последнее поручение пользователя: «Давай, исправляй все». Оно продолжает весь набор
NAV-020/021, MAP-069…072, MUSIC-025…027, SERVICE-003 и BUTTON-001, включая сборку
и передачу установочной пары. Исходники и воспроизводимые проверки подготовлены;
Android CI, подпись и выдача APK на момент этого исходного checkpoint ещё не выполнены.
Ранние строки «В РАБОТЕ» ниже сохраняют историю, актуальная сводка — здесь и в
`docs/FIELD_FIXES_2_10_0_RU.md`. Аппаратные GATE-107…112 остаются открытыми.

Подтверждены локально: notice-title replay, идентичность трека и защита от соседнего
трека; все семь кодов кнопок, 1/2/3 нажатия и поддерживаемые удержания; частичные
варианты VA/SRC и восстановление смешанных hook; реальная shell-проверка root UID 0
без su / UID 2000 через su; self-only и смешанное скрытие, исходные состояния и
отказы журнала/компонентов; прозрачный первый EGL-буфер, очистка ресурсов перед
передачей и все стадии отказа; асинхронные/синхронные/устаревшие callbacks камеры,
сохранение соседей и отсутствие повторной загрузки при relayout. Это проверки кода
и API doubles, не подтверждение графики, ввода или привилегий реального KX11.

Для собственных входов добавлен резервный Android APPLICATION_PREFERENCES на
SettingsHubActivity; доступность этого пункта в OEM Settings остаётся частью GATE-111.
Восстановление после явного self-hide не меняет исходно выключенный launcher на
включённый. Подавление кнопок сообщает проверенное состояние VDEX и число сигналов
перезапуска XSF, но не выдаёт это за физическую приёмку штатного эффекта.

## Уточнение музыки 16.09.2026 — значок перед названием

Пользователь проверил несколько песен: время отсутствует при значке предупреждения
перед названием. Фото IMG_8456 / 2EE207D3-923E-44B7-B137-9D27FB2D4E3E:
«ⓘ Лапами вверх», «Звери». Это наблюдение, не доказательство ошибки проигрывателя.

На вопрос «А в мсайвер разве также реализовано в музыке?» повторно получен и проверен
тот же APK mSaver 2.8.1 HOME, SHA-256 7d24e66c7bd0b404433a5dbfdb77be0ede0d47ae2268af28f42274a1774ccb8c.
MediaNotificationService.y/B/D и callback l1.v2 передают текст/обложку/Like/playing,
но не position/duration. В таблице методов фактического DEX нет вызовов
MediaMetadata.getLong и PlaybackState.getPosition/getPlaybackSpeed/getLastPositionUpdateTime.
Поэтому сравнение строк для временной шкалы — дополнительная логика Natro,
а не воспроизведённая логика mSaver. MUSIC-017 сохраняет общий принцип выбора
живого уведомления/сессии; точная временная шкала Natro проверяется отдельно.

| ID | Требование | Статус / приёмка |
|---|---|---|
| MUSIC-027 | При сопоставлении notification ↔ MediaSession учитывать начальный служебный значок ⓘ/ℹ/⚠ с разделителем, не меняя видимый текст, исполнителя и реальный media ID. Не считать обычную букву i, пунктуацию или символ внутри названия служебным префиксом. Несовпадение ID/владельца/песни по-прежнему запрещает перенос времени. | В РАБОТЕ; найден воспроизводимый путь: прямое сравнение названий отклоняет декорированное уведомление, NFKC превращает ⓘ в i. GATE-110 дополняется этим сценарием. Фактические raw metadata конкретной песни пока не записаны. |

## Уточнение 16.09.2026 — 100 м, полный текст альтернативы и Natro в сервисном режиме

Дополнение: кнопка VA продолжает штатное действие после его отключения. Передан
status-widget-debug(20260916-142535).txt; пользователь повторно потребовал точное
сопоставление с MConfig. Сохранённый флаг не принимается за фактический перехват.

| ID | Требование | Статус / приёмка |
|---|---|---|
| BUTTON-001 | Проверить подавление штатного действия для всех поддерживаемых физических кнопок, отдельно VA; сопоставить реальный путь перехвата MConfig v46.1, не ограничиваться исполнением своего действия и UI-флагом. Если для кнопки требуется недоступный hook/привилегия, явно сообщать это, а не показывать ложное отключение. | В РАБОТЕ; подтверждение результата только по реальному событию/штатному эффекту, GATE-112. |
| GATE-112 | Replay назначения/отключения/кратности/long и удержания, наличия/отказа/потери hook; перечень поддержки всех кнопок с источниками. На KX11 — VA и прочие штатные действия действительно подавлены без двойного вызова Natro. | ОТКРЫТ; новый лог включён в разбор. |

Новые фотографии 1D41D908-A619-4250-AA19-D2E890F69665 и
4D8CA8CD-C877-47DF-A423-9F3E0024522D: основная карта показывает «То же время ·−1,4 км»,
приборка только «То же время». Разница расстояния должна передаваться из штатного
источника, не рассчитываться по приблизительной длине собственной полилинии.

| ID | Требование | Статус / приёмка |
|---|---|---|
| MAP-071 | Предпочтительная геопривязка таблички — 100 м по альтернативной ветке вместо 300 м. Сохранять поиск видимой свободной точки, запрет общего участка и точный хвост. | В РАБОТЕ; заменяет только числовое предпочтение MAP-067/070. GATE-109. |
| MAP-072 | Табличка HUD/приборки сохраняет всю штатную информацию: время, разницу расстояния, их знак, единицы, цвет и смысл. Отсутствующее поле не выдумывать; диагностировать причину пропуска. | В РАБОТЕ; сравнение двух новых фотографий. GATE-109. |
| SERVICE-003 | Сам Natro должен быть отдельным выбираемым пунктом сервисного режима. Скрывать собственные launcher-входы отдельно от остальных пакетов, не отключая целиком пакет, PIN receiver и резервный вход восстановления. Сохранять и восстанавливать исходные состояния компонентов. | В РАБОТЕ; уточняет SERVICE-002 в части self: защита от отключения пакета остаётся. GATE-111. |
| GATE-111 | Проверить self-only, смешанный выбор, повтор, отмену, запись журнала до скрытия, восстановление после перезапуска и отказа; на KX11 отдельно проверить собственную иконку, HOME, PIN/звонилку и резервный вход. | ОТКРЫТ; реальный автомобиль не изменяется при разработке. |

## Продолжение 16.09.2026 — аппаратные отказы карт и времени музыки

Пользователь передал журналы status-widget-debug(7)…(10), IMG_8449(1).mp4,
IMG_8453.mp4 и фотографии IMG_8450(1), IMG_8451, IMG_8452; после разбора поручил
«Делай». Предыдущая приёмка этих симптомов отрицательная. Готовится пара
Natro 2.10.0 / 208021333 + Navigator 30.3.0: после 2.9.9 переносится младший
разряд по REL-004; 2.9.10 не используется. Подпись, данные и остальные функции сохраняются.

| ID | Требование | Статус / приёмка |
|---|---|---|
| NAV-020 | Повторный automatic lifecycle reconcile не уничтожает исправный HUD. Проверять точный дисплей, геометрию и действительность владельца окна; отдельно сохранить восстановление реального QuickBoot/удаления дисплея. | В РАБОТЕ; уточняет NAV-012. Лог 9: уничтожения 16:49:30.717, 16:50:09.286 и 16:50:11.096. GATE-107. |
| NAV-021 | Устранить белый старт обоих независимых окон у источника начального буфера, без ожидания MapLoaded/ACK/bitmap readback и без скрытия живой карты на resize. Диагностика не управляет показом. | В РАБОТЕ; NAV-019 остаётся обязательным. Белый образец 16:49:32.672; transparent из PixelCopy не доказывает отсутствие карты на физическом дисплее. GATE-107. |
| MAP-069 | Инкрементально обновлять знаки по устойчивой идентичности; не очищать весь живой слой при изменении одного объекта. Новый значок показывается только после его собственного image-loaded callback; устаревший callback не воскрешает удалённый объект. Сектор и знак остаются атомарной группой, TTL/смена маршрута соблюдаются. | В РАБОТЕ; IMG_8453: значки исчезают около 2.6–4.1 с, точки остаются, маршрут и полосы видимы. GATE-108. |
| MAP-070 | Искать табличку альтернативы на реально видимой части её первой отдельной ветки, сохраняя предпочтение около 300 м, точную геопривязку хвоста, приоритет обязательных объектов и независимость HUD/приборки. Не ограничиваться пятью процентными точками. | В РАБОТЕ; уточняет MAP-067. На IMG_8452 есть «То же время», на IMG_8451 таблички нет; журналы содержат anchor_outside_viewport. GATE-109. |
| MUSIC-025 | Отделить владельца текста/обложки уведомления от доказанной временной шкалы MediaSession; одинаковый токен сам по себе не доказывает песню. Учитывать media ID, частичные метаданные и оформление исполнителей. Не переносить длительность предыдущей песни. | В РАБОТЕ; журнал 10 не содержит исходных duration/position/ID, точная причина конкретной песни не доказана. GATE-110. |
| MUSIC-026 | Диагностика времени: исходные и выбранные duration/position, источник, результат сопоставления и причина подавления; ограниченная частота, без текста песни/обложек/токенов и иных секретов. | В РАБОТЕ; прежние metadata_callback/state=-1 не считаются ошибкой воспроизведения. GATE-110. |
| GATE-107 | Replay повторных reconcile/создания/утраты окна/QuickBoot и первого буфера, все прежние NAV-019 проверки; затем cold start, resize и QuickBoot на KX11, отдельно HUD и приборка. | ОТКРЫТ. Ни успешная сборка, ни PixelCopy не закрывают физическую проверку. |
| GATE-108 | Replay неизменённых соседей, одной замены, отложенного/синхронного/старого callback, TTL/смены маршрута и ошибки загрузки. Проверить API в реальном APK. На KX11 — отсутствие точек, мигания и отдельных секторов в поездке. | ОТКРЫТ. |
| GATE-109 | Replay узкой видимой ветки между прежними кандидатами, перекрытия знаками, края viewport, повторного соединения веток и устойчивости выбранной точки. На KX11 — читаемая табличка сверху при свободном месте без отрыва хвоста. | ОТКРЫТ. |
| GATE-110 | Replay частичных метаданных той же песни, смены ID/токена/трека, отставшего уведомления и альтернативного оформления исполнителей; журнал причины и исходного времени. На KX11 — последовательность песен, пауза/буферизация и конкретный случай без времени. | ОТКРЫТ. |

## Итог 16.09.2026 — подписанная Natro 2.9.9, аппаратная приёмка открыта

Код ADB, локального обмена, сервисного режима и полного селектора с оригинальными
иконками опубликован в ветке `feature/natro-map-trip-audit-20260912`.
Build source `5fc14a09c265a96903872ad2955a14798b6b07a9`, tree
`b8484fe3515a14d31f04c5a3960ed0f9f808dde8`. CI 35098356029 и 35098355956 успешны:
1906 JUnit-тестов / 374 suite, 193 tool-проверки, без отказов/ошибок/пропусков.
APK 2.9.9 / 208021332 подписан прежним ключом; certificate, v2/v3, zipalign 16 КиБ,
CRC, package/min/target/label, code +1 относительно фактической 2.9.8 проверены.
SHA-256 `a3717d7de01ce519645767f18b0d87e84f28709739496a5d0a4d56089e635dc2`,
29055276 байт. Все 1459 unsigned payload entries сохранились после подписи.
[Итоговый протокол и сверка всех поручений](docs/releases/2.9.9/README_RU.md).

Локально и в CI выполнены 14 профильных проверок: настоящий TCP HTTP/Origin/Host и остановка
сервера, файлы/UTF-8/квоты/прерывание/символические ссылки, PIN/токены, реальный sh с
кодом завершения, обработчик root/unroot с моделируемым adbd и 200 гонок закрытия,
журнал DEFAULT/ENABLED/ошибок записи/PIN с Android test doubles, соответствие 19
оригинальных иконок и семи действий кнопок. Это не аппаратная приёмка.

Добавлены: отмена поиска локальных портов при уходе из сервисного раздела; защита
write-ahead журнала от очистки при обновлении списка; исключение звонилки из выбора;
обработка потери телеметрии AutoHold и устаревшего владельца подписки режимов.
Cloud Browser отказал в доступе к локальному UI-стенду (`ERR_BLOCKED_BY_CLIENT`);
визуальная проверка страницы не выполнена и не засчитывается.

GATE-101…106 остаются открытыми в аппаратной/визуальной части. Следующий APK имеет
версию 2.9.9/code 208021332, прежний package/signing certificate; Navigator от 2.9.8
не меняется и не пересобирается. Подписанный файл проверен и сохранён для выдачи;
установка и команды на пользовательском автомобиле не выполнялись. Прежние
GATE-096…100 этим выпуском не закрываются.

## Дополнение 16.09.2026 — сервисный режим по DezzK/stealth

Пользователь: «И добавь отдельный раздел с сервисным режимом. Логику повтори
полностью из этого приложения https://github.com/DezzK/stealth». Выбран GitHub plugin.

| ID | Требование | Статус / приёмка |
|---|---|---|
| SERVICE-001 | Отдельный раздел «Сервисный режим» в Natro; полностью сопоставить логику с закреплённым исходным commit DezzK/stealth, не ограничиваться переключателем/названием. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.9; Java/UI/resources из 47ca7f6cc02f3edac5a3f4c220852b390f156b82, собственный namespace и GPL-атрибуция. Сопоставление: docs/SERVICE_MODE_PORT_RU.md. GATE-106. |
| SERVICE-002 | Проверить точный набор скрываемых приложений, исключения, механизм скрытия/возврата, сохранение исходного состояния, поведение после перезапуска и путь восстановления. Не допускать потери доступа к Natro/восстановлению и не заявлять успех при частичном выполнении. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.9; write-ahead журнал DEFAULT/ENABLED, read-back, защита системных/своего/ECARX/звонилки. Replay записи/частичного восстановления/PIN пройден; реальный PM и восстановление на KX11 открыты. |
| GATE-106 | Таблица соответствия реализации источнику, тесты прерывания/повтора/восстановления и отдельная приёмка на KX11. Во время разработки не скрывать приложения на пользовательской магнитоле без отдельного явного запуска пользователем. | Android CI и профильный replay журнала/PIN успешны. Аппаратные/визуальные части открыты: реальный PM, уничтожение процесса, штатная звонилка/PIN, reboot/OEM force-stop и собственные поверхности Natro. Команды на автомобиль не отправлялись. |

## Дополнение 16.09.2026 — раздел ADB по MConfig+ v46.1

### Дополнение пользователя — режимы вождения monjaro-selector

Ход переноса 16.09: исходный экран/оверлей/карусель/таймеры, 24 позиции каталога и
19 оригинальных иконок интегрированы в собственный namespace Natro. Общий
DriveModeIcons подключён к пульту, HOME, панелям/DIM и назначениям кнопок.
Мониторинг внешней смены/boot — явно включаемый; кнопки работают без него.
Документ соответствия: `docs/DRIVE_SELECTOR_PORT_RU.md`. GATE-104/105 остаются
открытыми до полного QA и отдельной аппаратной проверки; это не объявление готового APK.

Уточнение пользователя: добавить переключение режимов непосредственно в существующее
меню назначения кнопок, без ручного ввода интентов; учесть несколько вариантов команд.
По `KnobReceiver`/`KnobIntents` v1.0.0 проверены SHOW, PREV_1/2/3, NEXT_1/2/3.
Цифры означают число шагов списка, а не кратность физического нажатия. ISSHOWING —
обратное уведомление о видимости, не пользовательская команда.

| ID | Требование | Статус / приёмка |
|---|---|---|
| DRIVE-004 | В существующем меню назначения кнопок семь готовых действий: показать без смены; назад/вперёд на 1, 2 или 3 режима. Выбор без ручных action/package/extras, понятные подписи сохранённых назначений, независимо от 1X/2X/3X/long жеста. Не менять ранее заданные назначения автоматически. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.9; IDs 101–107, собственный сервис и существующий CarIntegration SET. Семь действий/шаги/параметры проверены replay; физические кнопки и оформление — открытая часть GATE-105. |
| GATE-105 | Проверить все семь команд, сохранение/повторное открытие, независимость кратности жеста и шага, SHOW без записи в автомобиль, отсутствие ISSHOWING среди команд и двойной обработки колеса. Команды Natro должны работать без внешнего monjaro-selector. | Replay семи действий, шага списка, кратности жеста, SHOW без записи и сохранения параметров успешен. Собственный non-exported сервис, без подмены отправителя/внешнего приложения. Кнопка/колесо и реальная геометрия на KX11 остаются открыты. |

Пользователь потребовал отдельный раздел настроек переключения режимов вождения,
как в https://github.com/DezzK/monjaro-selector/releases, взять иконки режимов из этих
исходников и заменить ими иконки режимов **везде** в Natro. Пользователь выбрал GitHub
plugin; исходный релиз и дерево проверяются через подключённый GitHub.

| ID | Требование | Статус / приёмка |
|---|---|---|
| DRIVE-005 | Отдельный раздел настроек режимов вождения по monjaro-selector v1.0.0: состав/порядок режимов, оверлей с активным режимом, параметры расположения/времени скрытия и поведения селектора; точный состав сверить с исходниками релиза. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.9 / НУЖЕН KX11; сопоставление и проверки: docs/DRIVE_SELECTOR_PORT_RU.md, GATE-104. |
| DRIVE-006 | Использовать иконки типов вождения из указанного исходного проекта с сохранением лицензии/авторства. Единое отображение во всех существующих потребителях Natro: пульт, меню водителя, лаунчер, HUD/приборка, кнопки/выбор действий и новый селектор. Не заменять посторонние иконки с похожими именами. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.9 / НУЖЕН KX11; сопоставление и проверки: docs/DRIVE_SELECTOR_PORT_RU.md, GATE-104. |
| DRIVE-007 | Смена режима только существующим проверенным CarIntegration/IDriveMode маршрутом; реальное подтверждение состояния, отсутствие записи при простом открытии оверлея. Физический селектор и вызов кнопкой должны использовать собственный контроллер Natro, без обязательного запущенного MConfig и двойной обработки. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.9 / НУЖЕН KX11; сопоставление и проверки: docs/DRIVE_SELECTOR_PORT_RU.md, GATE-104. |
| GATE-104 | Сопоставить все настройки и иконки с закреплённым исходным релизом; проверить порядок/пустой набор/неизвестный режим/чужую смену режима, скрытие и таймеры, колесо/тач/кнопку, day/night и показ на 1760×720. На KX11 отдельно подтвердить реальную смену режимов и отсутствие конфликтов с MConfig/OEM. | Сопоставление каталога/настроек, Android CI, 19 точных SHA-256 и профильные source/policy проверки успешны. Runtime KX11, физический селектор, конфликты OEM/MConfig, day/night и 1760×720 остаются открыты. |

### Дополнение пользователя — буфер обмена и локальная передача с iPhone

Исправление нумерации 16.09: новым строкам селектора, первоначально ошибочно
присвоенным уже занятым DRIVE-001…003, назначены DRIVE-005…007. Исторические
DRIVE-001…003 (круиз/безопасность/root) и все их ссылки сохранены без изменения.

Пользователь: «Также я хочу, чтобы ты в натро реализовал буфер обмена. Я подключаю магнитолу через режим модема айфона либо они находятся у меня в одной локальной сети. Соответственно натро должен быть сервером, а телефон клиентом, через который я смогу передавать файлы и текстовые команды. И это должно работать и в режиме модема и в одной локальной сети».

| ID | Требование | Статус / приёмка |
|---|---|---|
| CLIP-001 | Natro — локальный сервер, iPhone — клиент через Safari без обязательного дополнительного приложения. Единая функция работает, когда магнитола подключена к Personal Hotspot этого iPhone, и когда оба устройства в одной LAN. Реальные адреса интерфейсов, без фиксированного IP/интернет-сервера; обработать смену сети и обрыв. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.9; Android и профильные тесты успешны. Safari + iPhone Personal Hotspot / Wi-Fi LAN на KX11 не подтверждены, GATE-103. |
| CLIP-002 | Передавать текст с телефона в буфер Natro/Android и в поле команд ADB, отдавать текст с магнитолы клиенту. Вставка/копирование на iOS только через явное действие пользователя; не обещать фоновый доступ Safari к системному буферу. Команды выполняются только отдельным действием «Выполнить», не при вставке или загрузке. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.9; Android и профильные тесты успешны. Safari + iPhone Personal Hotspot / Wi-Fi LAN на KX11 не подтверждены, GATE-103. |
| CLIP-003 | Передавать файлы с iPhone на магнитолу, показывать имя, размер, прогресс и результат; скачивание полученных файлов обратно на телефон. Бounded upload/streaming, безопасные имена, без traversal/перезаписи произвольных путей/автоустановки APK. Прерывание не выдаётся за успешную передачу. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.9; Android и профильные тесты успешны. Safari + iPhone Personal Hotspot / Wi-Fi LAN на KX11 не подтверждены, GATE-103. |
| CLIP-004 | Сервер явно включается/выключается, работает в отдельном foreground-сервисе, доступ защищён сопряжением и сеансовым токеном; выполнение ADB удалённо — отдельное разрешение. Никакого неавторизованного shell, выдачи ADB-ключей, публичного облачного доступа, UPnP/проброса портов или сброса Bluetooth. Подключения только с локальной сети, ограничения размера/частоты запросов, отсутствие секретов в журналах. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.9; Android и профильные тесты успешны. Safari + iPhone Personal Hotspot / Wi-Fi LAN на KX11 не подтверждены, GATE-103. |
| GATE-103 | Проверить аутентификацию, отказ без токена, неверные коды/истечение/отзыв, CSRF/Origin и обход пути, обрыв/повтор загрузки, текст UTF-8/многострочность, отсутствие повторного исполнения команды, отключение сервиса, смену IP. На iPhone+KX11 отдельно проверить Safari через Personal Hotspot и общую Wi-Fi LAN, клавиатуру/вставку/скачивание и реальные root-команды. Изоляция клиентов роутером или iOS не считается исправленной статическими тестами. | Реальные TCP/файловые/shell проверки, replay PIN/токенов и Android CI успешны. Визуальный стенд заблокирован, Safari через Personal Hotspot и общую Wi-Fi LAN, смена IP и реальные команды на KX11 остаются открыты. |

Пользователь поручил изучить раздел ADB MConfig и полностью воссоздать его в Natro,
со всеми деталями и настройками. Эталон — ранее переданный MConfig+_v46.1.apk,
SHA-256 `a1f2f1d486422afd65a47ba06201ed0a87a8dd4f7b9052db860765a5e3fb35e0`.
Основа Natro — опубликованная 2.9.8, commit `739da2a7f56247d3696b32b5e8f040b634a92913`.
Исследование использует APK только локально; чужие исходники/ресурсы в Git не переносятся.

| ID | Требование | Статус / приёмка |
|---|---|---|
| ADB-001 | Отдельный доступный из настроек и поиска раздел ADB: статус подключения, слева общие команды/специальные возможности/параметры разработчика/постоянный ADB/проверка установки, справа ввод и прокручиваемый выделяемый журнал. Сохранить порядок, подписи, OFF/ON/USB и доступность элементов эталона. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.9 / НУЖЕН KX11; сопоставление и проверки: docs/ADB_AND_IPHONE_TRANSFER_RU.md, GATE-101/102. |
| ADB-002 | Локальный ADB 127.0.0.1:5555/7777, собственный сохраняемый RSA-ключ Natro, реальные handshake/ошибки/переподключение. Команды без префикса adb, многострочный результат, код завершения; повторное соединение не повторяет уже отправленную команду. Работа/ожидание не блокируют main или другие подсистемы. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.9 / НУЖЕН KX11; сопоставление и проверки: docs/ADB_AND_IPHONE_TRANSFER_RU.md, GATE-101/102. |
| ADB-003 | Полный перечень общих команд и условий MConfig, включая выдачу разрешений, только установленные GPS-приложения, CHECK/RESET mock_location, служебные пункты и их настройки. Не подменять реально неработающий пункт сохранением неиспользуемого флага. Собственные разрешения выдаются Natro; совместимость с MConfig документируется отдельно. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.9 / НУЖЕН KX11; сопоставление и проверки: docs/ADB_AND_IPHONE_TRANSFER_RU.md, GATE-101/102. |
| ADB-004 | Список установленных выключенных AccessibilityService с понятными названиями, включение выбранного сервиса без потери прежнего списка; полные/сокращённые имена и null обрабатываются корректно. После выполнения перечень и состояние обновляются. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.9 / НУЖЕН KX11; сопоставление и проверки: docs/ADB_AND_IPHONE_TRANSFER_RU.md, GATE-101/102. |
| ADB-005 | Показать/скрыть/открыть параметры разработчика; OFF/ON/USB по двум точным свойствам persist.service.usb.enable и persist.sys.usb.adb; проверка установки persist.install.verify и скрытый Wi-Fi-пункт persist.service.wifi.ipcp. Подтверждать результат чтением, показывать отказ/частичное применение, не сообщать успех по одному API-вызову. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.9 / НУЖЕН KX11; сопоставление и проверки: docs/ADB_AND_IPHONE_TRANSFER_RU.md, GATE-101/102. |
| ADB-006 | Дополнение пользователя: «И проверь, может ли терминал работать в режиме adb root». В MConfig v46.1 aliases root/unroot возвращают Not supported; в Natro проверить отдельный протокольный сервис root:/unroot:, переподключение после перезапуска adbd, отказ production build и фактический UID (`id -u`). `su 0` — отдельный режим; не выдавать наличие su или TCP-соединения за подтверждение root. Не повторять root-запрос при разрыве, не менять boot/verified boot и не обходить ограничения прошивки. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.9; истинные root:/unroot:, ожидание и проверка UID реализованы и пройдены в replay. Историческое принятие root устройством найдено; новый фактический UID локального клиента на KX11 ещё не получен, GATE-102. |
| ADB-007 | Пользователь потребовал сначала найти ранее подготовленные для его ноутбука скрипты, а не спрашивать у него способ root. Проверены KX11_Enable_BLE_Mac.command (25.07), kx11_cruise_trace.sh v22 (09.08), KX11_Bluetooth_Collect.sh (14.08) и hud_lca_mode_patch(1).sh (14.09): все используют именно adb root, ожидание возврата устройства, затем adb shell id / id -u и проверку UID=0; cruise_trace возвращает adb unroot, только если root включён этим сеансом. Сохранённый adb-root.txt от 15.08 содержит restarting adbd as root. Это подтверждение прежнего способа и принятия запроса устройством, не новая аппаратная проверка локального клиента Natro. | Источники повторно найдены и прочитаны 16.09; схема root в Natro должна соответствовать этим скриптам. |
| GATE-101 | Сопоставить каждый видимый элемент, условный пункт, выбранное значение, ручную команду и журнал с точным APK MConfig+ v46.1; проверить открытие из настроек/поиска, возврат, тему, клавиатуру и геометрию на 1760×720. | Сопоставление точному APK и Android CI выполнены; профильные проверки успешны. Визуальная приёмка 1760×720, тема/клавиатура/условные OEM-пункты остаются открыты. |
| GATE-102 | Проверить соединение/отказ авторизации/обрыв/таймаут/отмену, отсутствие повторного исполнения, UTF-8 и большие ответы, сохранение настроек, все привилегированные действия и восстановление. На KX11 отдельно подтвердить фактические свойства и доступы; никаких команд на автомобиль автоматически в процессе разработки. | Профильные root/unroot/UID/отказ/обрыв и 200 shutdown races с моделируемым adbd, реальные shell/UTF-8/exit проверки успешны. Авторизация, реальный UID/свойства/привилегированные действия на KX11 остаются открыты; команды на автомобиль не отправлялись. |


### Продолжение выпуска 16.09.2026 — сверка полноты 2.9.8

**Выпуск завершён:** подписанная пара 2.9.8 / 208021331 собрана из source
`8fd2107d26d5db089032cc05939a264dbc20c077`, tree `01107ab40b4d59848dd6d8fdeff372ebe60c5d0a`.
Source CI 35072691444 и release CI 35072691417 успешны: по 1897 unit-тестов / 372 suite,
176 tool-тестов без отказов и пропусков. Подписи v2/v3, один прежний сертификат, zipalign,
CRC, package/version/label и KX11 static gates пройдены. Скачанные байты сверены с digest
артефакта и SHA256SUMS; 18 групп DEX-методов присутствуют. Natro обновляет 2.9.7 с code +1;
у Navigator изменён только classes19.dex, 17030 других payload entries идентичны.
Оба отдельных APK сохранены для выдачи. [Итоговый протокол](docs/releases/2.9.8/README_RU.md).
GATE-096…100 и перечисленные нерешённые причины остаются открытыми. Следующие записи
о незавершённой сборке описывают исторические этапы этого выпуска.

Первый полный source CI 35072293454 успешно скомпилировал Android-код и выполнил
1897 тестов; четыре проверки не прошли. Три source-контракта ссылались на прежнюю
сигнатуру browser fallback и актуализированы к guardedPlay с проверкой разрешения
после ручной команды. Поведенческий тест ANCS продолжал посылать connect-deadline
после отклонённого объявления во время cooldown; теперь он проверяет отклонение,
180-секундный таймер и продолжение тем же владельцем только после таймера. Запреты
закрытия недоказанного владельца и выделения второго GATT сохранены и усилены.
Неуспешный кандидат не выдавался; требуется повтор полного CI.

Пользователь повторно поручил продолжить выпуск и проверить, не забыты ли изменения.
Сверены последние поручения после 2.9.7 с подготовленными исходниками: ANCS-015,
NATRO-029/030, MUSIC-022…024, MAP-067/068 представлены в кандидате. Шесть профильных
исполняемых проверок очереди, медиаданных, геометрии и диагностики карт пройдены
повторно. Полный Android CI, подпись и сверка конечных файлов на момент этой записи
ещё предстоят; результат будет зафиксирован в docs/releases/2.9.8/README_RU.md.
Это продолжение ранее разрешённой публикации и сборки, без установки на автомобиль.
Белый старт, причина задержки медиасобытий до Natro, роль MConfig, первопричина
системного отказа регистрации Bluetooth и штатная «Поездка 2» не объявляются устранёнными.

## Дополнение 16.09.2026 — исправления после проверки 2.9.7

Пользователь поручил реализовать разобранные исправления, повторно изучить автозапуск
mSaver 2.8.1 HOME, сверить общую раскладку карты с IMG_8342.mov и убрать лишние цветные
точки под объектами. Предложенные 300 м относятся к точке на альтернативной ветке после
подтверждённой развилки, а не к переносу камер/светофоров. Исходники, требования,
описание и подписанная совместимая пара входят в действующее поручение; установка на
автомобиль не выполняется автоматически. Исходное состояние — выпущенная 2.9.7.

| ID | Требование | Статус / приёмка |
|---|---|---|
| ANCS-015 | Прекратить неограниченный same-wrapper recovery при OWNER_UNPROVABLE. Ограниченные попытки и пауза; новый владелец только после доказанного завершения прежнего и drain. BLE-операции не блокируют UI. Не сбрасывать глобальное радио, сопряжение, HFP/A2DP и не ослаблять проверку peer. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.8 / НУЖЕН KX11; GATE-096. Первопричина системного отказа подключения не доказана. |
| NATRO-029 | PendingIntent/AlarmManager операции WidgetServiceWatchdog выполняются вне main последовательно и с объединением повторов. Сохраняются восстановление службы, отмена и запрет устаревшего re-arm после выключения. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.8 / НУЖЕН KX11; GATE-096. Стек 2.9.7 зафиксировал main stall 5837 мс. |
| NATRO-030 | Полноценная диагностика белого старта карт в обычном журнале: раздельные HUD/приборка и поколения поверхности; публикация, IPC, создание рендера, кадры, готовность MapKit, белые/пустые образцы, восстановление и незавершённый старт. Ошибки/отсутствие чтения не выдавать за белый или исправный экран. Сохранять длительности и причины, ограничивать частоту/объём, не сохранять снимки/координаты. При выключенном журнале нет чтения пикселей. Диагностика не управляет видимостью, не ждёт ACK и не читает TextureView в draw/main (NAV-019). | В СОСТАВЕ ПОДПИСАННОЙ 2.9.8 / НУЖЕН KX11; GATE-100. Replay включает два дисплея, зависшую копию, смену поколения/поздний callback, выключение и reconnect. Сам дефект белого старта не закрыт. Пользователь повторно потребовал «нормальное логирование», а не только событие первого кадра. |
| MUSIC-022 | Общая временная шкала не исчезает из-за различия необязательного album/форматирования уведомления и сессии. Длительность сохраняется только для подтверждённого того же трека/владельца; смена трека не наследует прежнюю шкалу. Неизвестная длительность не скрывает доступное прошедшее время и не разрешает ложный seek. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.8 / НУЖЕН KX11; GATE-097. |
| MUSIC-023 | Повторно сверить адресный автозапуск с mSaver 2.8.1 HOME. Запуск без Activity, не раньше задержки пользователя, ограниченное ожидание готовности и подтверждение STATE_PLAYING; не рассылать глобальные media keys/PLAY_PAUSE и не запускать чужой плеер. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.8 / НУЖЕН KX11; GATE-097. |
| MUSIC-024 | В редакторе каждого поддержанного назначения явно показать «Действия Natro», общий каталог меню водителя и сохранённую функцию. Сохранить все назначения/параметры MConfig и отсутствие жестов MEDIA. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.8 / НУЖЕН KX11; GATE-098. |
| MAP-067 | Уточняет и заменяет привязку строго к развилке MAP-066: предпочитать подтверждённую точку альтернативной ветки примерно в 300 м после развилки, измеренных вдоль полилинии. Учитывать длину отличающегося участка, видимость, масштаб и коллизии; разрешён ограниченный поиск ближе к развилке при недоступности дальней точки. Не переносить табличку на общий участок или чужую ветку, не скрывать линию из-за таблички. Сохранить штатные текст/цвет/бейдж, независимость профилей и приоритет обязательных объектов. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.8 / НУЖЕН KX11; GATE-099. |
| MAP-068 | Повторно проверить общий проход раскладки полос/светофоров/камер/альтернатив относительно исходного Navigator и видео. Технические default placemark/anchor точки не должны рисоваться под назначенной текстурой. Удалять или делать прозрачной только доказанную служебную графику; реальные объекты карты и точные координаты событий сохранять. Диагностика отказа размещения различает профиль/viewport/проекцию/занятый объект. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.8 / НУЖЕН KX11; GATE-099. |
| GATE-096 | Replay медленного watchdog IPC, отмены/повторов и ограниченного BLE восстановления; затем обновление без reboot и работа штатного Bluetooth на KX11. | Открыт. |
| GATE-097 | Один трек с неполными/запаздывающими метаданными, смена трека/токена/плеера, неизвестная длительность; холодный/тёплый адресный автозапуск и пользовательская пауза. Реальные задержки до входа Natro не выдавать за исправленные отображением. | Открыт. |
| GATE-098 | Действия Natro доступны сразу из назначения; сохранение/повторное открытие всех прежних параметров и жестов, отсутствие дублирующих команд. | Открыт. |
| GATE-099 | Синхронные основной Navigator/HUD/приборка: длинная/короткая альтернативная ветка, повторное слияние, край viewport, zoom/tilt, загруженная развилка и разные профили. Нет служебных точек, перекрытия обязательных объектов и ложной привязки. | Открыт; source replay не является приёмкой изображения на KX11. |
| GATE-100 | Replay white→content, black/transparent, отсутствие кадров, отказ/таймаут копии, повторный белый эпизод, смена поколения с поздним callback, выключение журнала и лимиты. На KX11 сопоставить журнал с фактическим белым экраном при холодном запуске и переподключении; отдельно подтвердить отсутствие дополнительной задержки/нагрузки. | Открыт; классификация образца не доказывает физическое изображение HUD/приборки. |

Сырые логи/видео и сторонние APK не публикуются. Наличие submitted или успешного
API-вызова не доказывает видимые пиксели/радиосоединение/звук. Белый старт, источник
«Поездки 2» и физическая причина запоздалых входных медиасобытий остаются открытыми.

Это основной и обязательный источник требований для Natro, iPhone Helper, модификации Яндекс
Навигатора, HUD Speed Bridge, HUD и панели приборов. Перед любой разработкой или выпуском нужно
прочитать этот файл целиком. Если сообщение пользователя меняет или добавляет требование, запись
добавляется сюда **до** реализации или одновременно с ней.

- Репозиторий: `AGKulikov/Status`.
- Рабочая ветка текущих исправлений: `feature/natro-map-trip-audit-20260912`;
  выпущенная 2.8.6 сохранена в `feature/natro-2.8.6-trip-ui-media`.
- Первично восстановленный период: **25.08.2026–01.09.2026**.
- Последнее обновление: **16.09.2026**; полный аудит актуальности: **04.09.2026**.
- **Пара 2.9.7 / 208021330 собрана и проверена:** полный каталог кнопок, действия общего меню водителя, единый плеер и таблички альтернатив у развилки. 1896 unit-тестов и 170 tool-тестов успешны; подпись и скачанные APK проверены. [Итоговый протокол 2.9.7](docs/releases/2.9.7/README_RU.md). Аппаратные GATE-090…095 открыты.
- **Пара 2.9.6 / 208021329 собрана и проверена:** MEDIA по выбранной вкладке MConfig+ v46.1, две штатные настройки приборки и исправление collision тела таблички альтернатив. Build source `9e24b4fa5ae02275604c0fe65243b0b615dcf853`, tree `a719b92509b13f0ef432804615b89507a5a05a5c`; source CI `34932425441`, release CI `34932425548` успешны. 1895 unit-тестов/372 suite и 166 проверок инструментов; прежний сертификат v2/v3, один подписант, CRC/zipalign/identity и байты скачанной пары проверены. GATE-090…092 и белый старт/причина задержек открыты. [Протокол 2.9.6](docs/releases/2.9.6/README_RU.md).
- **Пара 2.9.4 / 208021327 собрана, подписана и проверена:** source `32ad1445df4e9fcd476d52a8a3fee22fe9bd9234`, tree `7bdf381c13d75942ddd06e46e170ba648a63cb36`; source CI `34810494239` и release CI `34810494266` успешны. 1893 unit-теста/372 suite и 154 проверки инструментов без отказов/пропусков; Helper v70 contract PASS. Скачанные APK совпадают с CI по хешам, проверены CRC, identity и прежний сертификат; подписи v2/v3, zipalign и KX11 static gates подтверждены в CI. [Протокол 2.9.4](docs/releases/2.9.4/README_RU.md). Белая вспышка, музыка, reconnect, камера/светофор ещё требуют аппаратной приёмки; полная штатная «Поездка 2» не восстановлена.
- **Правки 2.9.4 по отрицательному результату 2.9.3:** исправлены подтверждённые source-дефекты повторной подписки ANCS, частых fsync кэшей, состава камер и размеров светофора с тенью. Добавлены пассивные системные key-записи при уже выданном READ_LOGS, raw CCCD status и метки первого кадра. Полный разбор: [14.09.2026](docs/FIELD_AUDIT_2026_09_14_RU.md); исходники и требования опубликованы по действующему поручению пользователя.
- **Пара 2.9.3 / 208021326 собрана и проверена:** Natro и совместимый Navigator 30.3.0 / 739564630 подписаны прежним сертификатом из опубликованного source `bc9a069460493711d4c51b7f58a752972007ff34`, tree `3b12cdf7a66658c8ea566f74940d50afca024208`. Release CI `34777315541` успешен: 1883 unit-теста и 152 проверки инструментов без отказов/пропусков, актуальный Helper v70 contract PASS. Скачанные APK проверены по SHA-256/CRC, package/version, одному подписанту и наличию v2/v3; zipalign и KX11 static gates пройдены в CI. Аппаратные критерии, штатная «Поездка 2» и первопричина GATT 133 остаются открытыми. [Протокол 2.9.3 и SHA-256](docs/releases/2.9.3/README_RU.md).
- **Восстановительная пара 2.9.0 собрана и проверена:** Natro **2.9.0 / 208021323** и Navigator **30.3.0 / 739564630**, опубликованный build source `15dd69166f96d2cc2311c251c59acd0ac3493c45`, tree `ddca621f9b37ccc794226ab7c025743b4ba404d5`. CI `34756328599`: 1881 тест приложения и 114 проверок инструментов успешны. Оба APK имеют прежний сертификат, v2/v3, одного подписанта, корректные CRC/zipalign и метаданные для обновления поверх 2.8.9. Путь показа обоих экранов в фактическом DEX не зависит от ACK/readback; observer тайлов необязателен. NAV-019/GATE-087 требуют проверки на KX11; белый стартовый кадр пока возможен, GATE-082 открыт. [Протокол и SHA-256](docs/releases/2.9.0/README_RU.md).
- **Отрицательный аппаратный результат 2.8.9:** пользователь после выданной пары сообщает «Нет, не работает» и указывает, что раньше карты работали с белым засветом, а после изменений перестали появляться. Появление карты на HUD и приборке не восстановлено; GATE-082 провален для 2.8.9. Проверяется возврат запуска без блокирующего ожидания MapLoadedListener и без бессрочного скрытия карты. Исправление белого засвета остаётся открытым требованием; повторный успешный CI не считается восстановлением на KX11.
- **Новая пара 2.8.9 собрана и проверена:** по прямому поручению пользователя выпущены Natro **2.8.9 / 208021322** и совместимый Navigator **30.3.0 / 739564630** из опубликованного commit `61f896bebd08c92335877a5af94620beece2e95d`, tree `7cf79cf13277b942956c8c24d048138591460af0`. Release CI `34754670964` успешен: 1881 тест приложения и 108 проверок инструментов. Прежний общий сертификат, v2/v3, один подписант, CRC, zipalign и совместимость поверх 2.8.8/mapfix проверены в фактических APK. Отложенная проверка кадра и диагностика готовности включены в DEX; пользователь затем отклонил результат: карты не работают. NAV-018/GATE-082 и NATRO-027/GATE-086 остаются открытыми. [Протокол выпуска](docs/releases/2.8.9/README_RU.md).
- **Новые отрицательные аппаратные результаты:** белая загрузка на обоих экранах, отличия альтернатив и отсутствие поездки сохраняются после выдачи 2.8.7. Изменения ниже включены в подписанную 2.8.8, но пока не приняты пользователем на KX11. Штатные данные поездки не восстановлены. [Аудит и границы готовности](docs/NATRO_MAP_TRIP_AUDIT_2026_09_12_RU.md).
- **Разбор map-архива 131720:** точные установленные APK и attach обеих карт подтверждены. В установленном Natro найден вызов `TextureView.getBitmap` из пути отрисовки Android 9; он вынесен в отложенную проверку, добавлены состояния producer/ACK/пикселей. 17 локальных проверок успешны; изменения затем включены в подписанную 2.8.9. Аппаратное восстановление карт пока не подтверждено. [Результат](docs/map-startup-2026-09-13/MAP_CHECK_131720_RU.md).
- **После Navigator mapfix карты не восстановились:** пользователь 13.09 сообщил, что обе карты по-прежнему не запускаются после обновления. NAV-018/GATE-082 имеют отрицательный аппаратный результат. Подготовлен отдельный Mac-сборщик журналов Android; конкретный оставшийся этап отказа пока не установлен. [Продолжение диагностики](docs/map-startup-2026-09-13/POST_MAPFIX_FAILURE_RU.md).
- Текущее дополнение: **Navigator 2.8.8-mapfix**, собран 13.09.2026 по прямой команде «Собирай» из опубликованного commit `844e22a0acec8331a32faf13880843dbedebc297`, tree `e318db746af5711d6aa506f32ba25a258d5840e3`, подписан прежним ключом. Исправляет неверную сигнатуру регистрации MapLoadedListener; совместим с установленным Natro 2.8.8. [APK, SHA-256, матрица и проверки](docs/releases/2.8.8-mapfix/README_RU.md). Изменился только classes19.dex; аппаратный GATE-082 открыт.
- Основной комплект 2.8.8: **Natro 2.8.8 / 208021321** и совместимый Navigator **30.3.0 / 739564630**, собраны и подписаны 13.09.2026 прежним общим ключом из опубликованного commit `1ad7e8e1242a4e65a147f21fdf989b14d3183f73`, tree `65f8ec622c8bd025e66b5a4684cb97ed1cdc169f`. CI `34740687264` успешен; фактические APK проверены по SHA-256, подписи v2/v3, одному подписанту, метаданным и zipalign. Требуется обновить оба APK, сначала Navigator. [Состав, матрица и проверки](docs/releases/2.8.8/README_RU.md). GATE-082…086 остаются открытыми.
- Предыдущий выпуск: **Natro 2.8.7 / 208021320** и совместимый Navigator **30.3.0 / 739564630**, собраны и подписаны 11.09.2026 прежним общим ключом. Видео `IMG_8363.mov` отклонило callback-only first-frame gate 2.8.5, а фото `IMG_8359.jpeg` зафиксировало `StackOverflowError` навигационного reader 2.8.5; исправления `NAV-017/NATRO-025`, обычные CI `34625307587/34625307479` и защищённый CI `34626014981` прошли. [Состав, SHA-256 и проверки](docs/releases/2.8.7/README_RU.md). Аппаратные `GATE-080/081` открыты.
- Предыдущая пара **Natro 2.8.6 / 208021319** и Navigator 30.3.0 / 739564630: [состав, матрица, CI и проверки](docs/releases/2.8.6/README_RU.md). Её аппаратная приёмка `GATE-076…079` на KX11 остаётся открытой.
- Предыдущая пара **Natro 2.8.5 / 208021318** и Navigator 30.3.0 / 739564630: [состав, матрица, CI и проверки](docs/releases/2.8.5/README_RU.md). Её исторические `GATE-069…075` не закрыты автоматически выпуском 2.8.6.
- Предыдущая пара **2.8.4 / 208021317**: [альтернативы, отдельная синяя карточка, поездка и медиаканал](docs/releases/2.8.4/README_RU.md).
- Предыдущая пара **2.8.3 / 208021316**: [восстановление ANCS и версия журнала](docs/releases/2.8.3/README_RU.md).
- Предыдущая пара **2.8.2 / 208021315**: [запуск приборки и оформление исходных табличек](docs/releases/2.8.2/README_RU.md).
- Предыдущая пара **2.8.1 / 208021314**: [штатные команды таблички и оригинальные знаки](docs/releases/2.8.1/README_RU.md).
- Предыдущая пара **2.8.0 / 208021313**: [события на маршруте, artwork и единый модуль поворотников](docs/releases/2.8.0/README_RU.md).
- Изменения пары **2.7.9 / 208021312**: [навигация, топливо, громкость, медиа и мягкие края](docs/releases/2.7.9/README_RU.md).
- Изменения пары **2.7.8 / 208021311**: [запуск приборки, ANCS и избранное](docs/STARTUP_RECOVERY_2026_09_05.md); её изменения сохранены, прежние аппаратные критерии не закрыты автоматически.
- Сверка после новых сообщений: [дополнение 05.09.2026](docs/REQUIREMENTS_AUDIT_2026_09_05.md); 235 требований и 60 критериев, прежние ID сохранены.
- Аудит реестра: [docs/REQUIREMENTS_AUDIT_2026_09_04.md](docs/REQUIREMENTS_AUDIT_2026_09_04.md).
- Владелец требований и единственный источник окончательной приёмки: пользователь.

- **Повторный отрицательный результат 2.9.4, вечер 14.09:** пользователь сообщает пропадающие
  хвостики и задержки переключения музыки; IMG_8408/8410/8412 и status-widget-debug(3).txt.
  Это не принятые исправления. Проверяются вырожденные штатные боковые ножки, запись самого
  DiagnosticJournal на main и задержка событий до системной медиаслужбы; см. дополнение ниже.

В первичный реестр включены доступная история разговоров, исправления пользователя, переданные
скриншоты/видео, опубликованные исходники и история выпусков за указанный период. Если точный
визуальный эталон был передан только изображением или видео, словесное требование ниже не заменяет
эталон: при проверке необходимо снова сопоставить результат с исходным вложением.

Техническая база автомобиля: [Geely KX11 / ECARX — цифровая инструкция](GEELY_KX11_KNOWLEDGE_RU.md).
Она дополняет этот реестр проверенными результатами исследования, источниками доказательств и
открытыми вопросами; наличие описанного интерфейса не означает подтверждённую работу на KX11.

## Как вести этот файл

1. Каждое новое требование получает постоянный идентификатор. Идентификаторы не переиспользуются.
2. Старое требование не удаляется. При изменении решения оно получает статус `ЗАМЕНЕНО` и ссылку
   на новое требование.
3. `В КОДЕ` не означает `ГОТОВО`. Для автомобильного интерфейса готовность наступает только после
   проверки на целевом KX11 и подтверждения пользователя.
4. Перед выпуском формируется матрица: требование → исходный файл → автоматическая проверка →
   результат на KX11. Непроверенный пункт нельзя описывать как исправленный без оговорки.
5. После каждого нового сообщения пользователя обновляются разделы требований, открытых дефектов
   и журнал изменений в конце файла.

Статусы:

- `ТРЕБОВАНИЕ` — принято, реализация не подтверждена.
- `В РАБОТЕ` — выполняется сейчас.
- `В КОДЕ / НУЖЕН KX11` — найдено в опубликованном коде и покрыто доступными статическими тестами,
  но не подтверждено на машине.
- `ПОДТВЕРЖДЕНО` — пользователь подтвердил правильную работу на целевом устройстве.
- `ПРОВЕРЕНО ПО АРТЕФАКТУ` — технический факт проверен по исходникам, CI, версии или сертификату; это не аппаратная приёмка.
- `В СОСТАВЕ ПОДПИСАННОЙ … / НУЖЕН KX11` — код включён в указанный выпущенный APK, но работа на машине ещё не подтверждена.
- `ОШИБКА` — пользователь сообщил, что реализация не соответствует требованию.
- `ЗАБЛОКИРОВАНО` — требуется внешняя возможность, оборудование или выбор пользователя.
- `ЗАМЕНЕНО` — действует более поздняя формулировка.

## 1. Неподлежащие изменению правила проекта и выпусков

| ID | Требование | Статус / критерий |
|---|---|---|
| REL-001 | Приложение называется **Natro**, а не Status Widget. | `ТРЕБОВАНИЕ`; проверять label и пользовательские тексты APK. |
| REL-002 | Сохранять прежний `applicationId` Natro и данные пользователя при обновлении. | `ТРЕБОВАНИЕ`; установка только поверх текущей сборки без очистки данных. |
| REL-003 | Каждый новый Natro имеет строго больший `versionCode`, обычно предыдущий +1. | `ТРЕБОВАНИЕ`; проверять через `aapt` и против предыдущего APK. |
| REL-004 | Номер версии содержит цифры патча только `0…9`: после `2.5.9` идёт `2.6.0`, а не `2.5.10`. | `ПРОВЕРЕНО ПО АРТЕФАКТУ` для `2.6.0`; правило действует для будущих выпусков. |
| REL-005 | Все устанавливаемые APK подписываются стабильной общей подписью Natro, чтобы обновляться поверх наших сборок. | `ТРЕБОВАНИЕ`; SHA-256 сертификата `6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`. |
| REL-006 | Перед выдачей проверять подпись, схемы v2/v3, одного подписанта, `zipalign`, пакет, label, `versionName`, `versionCode` и установочную совместимость с предыдущим APK. | `ТРЕБОВАНИЕ`; отчёт должен прилагаться к выпуску. 08.09.2026: пользователь сообщил отказ установки Navigator 2.8.2 и передал скачанный файл в ZIP. Основной APK из вложения побайтно совпадает с выпущенным 2.8.2; CRC, подпись для API 28 и zipalign успешны. Пользователь подтвердил, что на магнитоле открывал сам APK: ZIP и служебный AppleDouble не считаются причиной отказа. Получен только общий текст «Приложение не установлено»; системный код ошибки неизвестен; пользователь подтвердил установленную пару 2.8.1, но её сертификат и байты с магнитолы независимо не считаны. Текущий регистратор Natro не обеспечивает сбор причины отказа PackageManager. Установка на KX11 не подтверждена. |
| REL-007 | Все написанные нами исходники всегда сохраняются в публичном `AGKulikov/Status`, включая Natro, Navigator mod, HUD Speed Bridge, Helper, тесты, патчеры и сценарии сборки. | `ТРЕБОВАНИЕ`; удалённое дерево сверяется с локальным. |
| REL-008 | Оригинальные APK, декомпилированные чужие исходники, базы камер, лицензии, токены и закрытые ключи в публичный Git не помещаются. | `ТРЕБОВАНИЕ`; baseline принимается только по закреплённому SHA-256. |
| REL-009 | Подписанные APK передаются отдельно; наличие APK без опубликованного соответствующего дерева исходников недопустимо. | `ТРЕБОВАНИЕ`. |
| REL-010 | Нельзя выдавать старую версию под видом новой или собирать от непроверенного/неопубликованного дерева. | `ТРЕБОВАНИЕ`; provenance содержит commit и tree SHA. |
| REL-011 | Успешная компиляция и статические тесты не доказывают работу интерфейса на KX11. Это нужно явно указывать до проверки пользователем. | `ТРЕБОВАНИЕ`. |
| REL-012 | При разработке дизайнов панели приборов APK не собирать до одобрения дизайна, если пользователь отдельно не дал прямую команду на сборку. | `ТРЕБОВАНИЕ`; текущая прямая команда на исправление/сборку является разрешением для данного выпуска. |
| REL-013 | Этот реестр является живым: новые требования добавлять при поступлении, статусы менять только с доказательством. | `В РАБОТЕ`; контроль через `AGENTS.md` и историю Git. |
| REL-014 | Все переданные для выпуска логи, видео и скриншоты должны быть просмотрены; необъяснённые падения, критические ошибки и расхождения с визуальным эталоном нельзя молча считать закрытыми. | `ТРЕБОВАНИЕ`; в отчёте указывать источник доказательства или отсутствие проверки. |
| REL-015 | Стабильный комплект подписи уже создан проектом и хранится в защищённом постоянном хранилище: `status-widget-ha-update.jks` и приватный резервный архив с файлом пароля. Перед выводом об отсутствии ключа обязательно проверять это хранилище и восстанавливать комплект самостоятельно; повторно запрашивать ключ у пользователя можно только после доказанной утраты или повреждения обеих копий. | `ПРОВЕРЕНО ПО АРТЕФАКТУ` 02.09.2026; восстановлены alias `status-widget-ha` и сертификат SHA-256 `6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`. |
| REL-016 | Цифровую инструкцию Geely KX11 / ECARX хранить в этом репозитории рядом с реестром требований и использовать при дальнейшей работе с автомобильными интерфейсами. Дополнять её результатами новых дампов и логов, сохраняя источники, уровень доказательности, ограничения и открытые вопросы. | `В РАБОТЕ`: опубликована [база знаний](GEELY_KX11_KNOWLEDGE_RU.md); статические результаты отделены от подтверждения на автомобиле, неизвестные функции не объявлены раскрытыми. |
| REL-017 | Выпуск проверяет совместимость реально выдаваемой пары Natro/Navigator по возможностям протокола. Если Natro требует штатный artwork манёвра, Navigator должен объявлять CAP_MANEUVER_ARTWORK и содержать соответствующий IPC-путь. Для нового пути CARD-017/018 требуется CAP_MANEUVER_COMMANDS (0x8000), schema 1 и штатные обёртки ManeuverView; прежняя проверка artwork относится к прежним сборкам. Одинаковый базовый versionName 30.3.0 не доказывает одинаковую версию нашего мода. При несовместимости передаётся совместимый подписанный Navigator вместе с указанием необходимости его обновления; старый мод не принимается за подходящий только потому, что карта работает. | `ПРОВЕРЕНО ПО АРТЕФАКТАМ 2.7.8`: DEX sendHello объявляет 0x7fe7 вместо старого 0x3fe7, artwork IPC и общий сертификат присутствуют; Navigator включён в выдачу. Отрисовку на KX11 подтверждает отдельный GATE-041. Для 2.8.1 проверены hello 0xbfe7, CAP_MANEUVER_COMMANDS 0x8000 и 14 штатных обёрток; оба подписанных APK включены в выдачу, GATE-058 открыт. Для 2.8.2 повторно проверены эти параметры в фактическом APK, точный classes19 из CI и новые поля оформления полос; обе подписи совпадают с 2.8.1. В 2.8.3 точный classes19 из нового CI и все ZIP-payload Navigator побайтно совпали с проверенной 2.8.2; протокол сохраняется, v2/v3 и стабильная подпись проверены отдельно. В 2.8.4 проверены hello 0xbfe7, capability 0x8000, schema 1, 14 обёрток и точный новый classes19 из CI; оба APK подписаны прежним общим сертификатом и включены в выдачу. В 2.8.5 повторно проверены hello 0xbfe7, capability 0x8000, schema 1, 14 обёрток и точный `classes19.dex` из CI; оба APK подписаны прежним общим сертификатом, v2/v3 подтверждены и включены в выдачу. |

## 2. Целевая платформа и базовые компоненты

| ID | Требование | Статус / критерий |
|---|---|---|
| BASE-001 | Целевая магнитола — ECARX KX11, Android API 28, `arm64-v8a`. | `ТРЕБОВАНИЕ`. |
| BASE-002 | Основная рабочая область — `1760×720`. | `ТРЕБОВАНИЕ`. |
| BASE-003 | HUD: display ID `2`, поверхность `1920×1080`, активная область `x=0, y=720, 728×190`. | `ТРЕБОВАНИЕ`; любое изменение требует нового подтверждения пользователя. |
| BASE-004 | Базовый Яндекс Навигатор — `30.3.0`, пакет `ru.yandex.yandexnavi`, versionCode `739564630`. | `ТРЕБОВАНИЕ`. |
| BASE-005 | Базовый HUD Speed — `76.0-L13`, пакет `air.StrelkaHUDFREE`, versionCode `76000013`. | `ТРЕБОВАНИЕ`. |
| BASE-006 | Наш Navigator APK меняет только проверенные точки интеграции и новый dex; остальные baseline entries должны оставаться идентичными. | `ТРЕБОВАНИЕ`; проверяется boundary verifier. |
| BASE-007 | HUD Speed Bridge является read-only мостом уже загруженных камер и не должен извлекать/публиковать чужую базу. | `ТРЕБОВАНИЕ`. |
| BASE-008 | Оригинальная подпись HUD Speed недоступна. Первый переход с оригинального APK на NatroBridge требует резервной копии настроек и однократного удаления; последующие наши сборки обновляются поверх. | `ТРЕБОВАНИЕ`; миграция допускает root ADB с компьютера. |

## 3. Яндекс Навигатор, отдельные карты, HUD и карта панели приборов

### 3.1 Независимость и жизненный цикл карт

| ID | Требование | Статус / критерий |
|---|---|---|
| NAV-001 | Основной Навигатор, HUD и панель приборов должны иметь отдельные поверхности карты и независимые экземпляры/профили камеры. | `В КОДЕ / НУЖЕН KX11`. |
| NAV-002 | Масштабирование, перемещение, наклон и изменение основной карты не должны менять HUD или карту панели приборов. | `ОШИБКА` по прежним сборкам; текущую реализацию проверять на KX11. |
| NAV-003 | HUD и панель приборов используют общий источник маршрута/позиции, но рисуют карты самостоятельно, а не скриншот основной карты. | `В КОДЕ / НУЖЕН KX11`. |
| NAV-004 | HUD-карта должна запускаться автоматически при холодном старте, а не только после входа в её настройки. | `ОШИБКА` в прошлых сборках; нужен холодный старт на KX11. |
| NAV-005 | Элементы HUD не должны исчезать после обновления; карта, часы и настроенные слои должны восстанавливаться без ручного открытия редактора. | `ОШИБКА`; нужен тест обновления и холодного старта. |
| NAV-006 | После завершения или отмены маршрута на HUD не должен оставаться фантомный маршрут. | `ОШИБКА`; проверять остановку, новый маршрут и потерю Guidance. |
| NAV-007 | Полоса маршрута/пробок не должна мерцать ни с маршрутом, ни без него. | `ОШИБКА`; требуется длительный визуальный тест. |
| NAV-008 | Повороты карты, особенно около 90°, должны быть плавными и не перегружать систему. | `ТРЕБОВАНИЕ`; сравнивать с основной картой и измерять frame pacing. |
| NAV-009 | На основной карте не должно быть двух курсоров/стрелок; карта не должна прыгать из-за конкурирующих владельцев камеры или позиции. | `ОШИБКА` в прежних сборках; нужен маршрутный тест на KX11. |
| NAV-010 | При открытии Музыки, климата или другого приложения независимые карты продолжают движение не менее двух минут; возврат в Навигатор не создаёт второй курсор и не вызывает скачок основной карты. | `В КОДЕ / НУЖЕН KX11`. |
| NAV-011 | Обычный и оконный Навигатор не должны самопроизвольно завершаться после запуска. Automotive `NavigationLayer`/дополнительная `GuidanceCamera` запрещены на независимом `OffscreenMapWindow`, если они приводят к асинхронному падению MapKit. | `ОШИБКА` подтверждена журналом 01.09.2026: три завершения через 13, 10 и 9 с после подключения HUD-карты; безопасный hotfix в коде, нужен тест без маршрута и на маршруте по 30 минут. Дополнение 07.09: в 2.8.1 окно Navigator исчезло и bridge отключился в 18:08:50 через 6,722 с после HELLO; причина завершения по собственному журналу не установлена, требуется системный logcat. [Разбор](docs/STARTUP_LOG_AUDIT_2026_09_07_RU.md). |
| NAV-012 | Вся независимая карта HUD и вся карта панели приборов не должны мерцать, кратко очищаться или показывать пустой кадр при обновлении позиции, маршрута, пробок, настроек либо surface. Последний полностью отрисованный кадр сохраняется до готовности следующего; запрещено периодически пересоздавать `OffscreenMapWindow`, renderer или bitmap только ради обновления данных. | `В КОДЕ / НУЖЕН KX11`; после ошибки 02.09.2026 устранены обновление геометрии маршрута до 10 раз/с, повторная публикация surface при resize и отзыв lease при временной невидимости окна. Пройденный маршрут скрывается одним обратимым `Subpolyline.hide`, lease сохраняет последний кадр. Дополнение 07.09: журнал 2.8.1 подтверждает три закрытия/пересоздания HUD по automatic lifecycle reconcile в 18:08:21, 18:08:59 и 18:09:26; последнее после успешного MapKit attach. Этот дефект жизненного цикла открыт; длительность видимого пустого кадра журнал не измеряет. |
| NAV-013 | При изменении ширины или высоты элемента карты HUD карта перестраивает реальный viewport и композицию под новую геометрию, а не растягивает последний кадр старого размера. Во время resize сохраняется последний готовый кадр до готовности нового, поэтому исправление не должно возвращать мерцание или пустую surface из `NAV-012`. | `В КОДЕ / НУЖЕН KX11`; resize публикует новую неизменяемую generation и пересоздаёт `OffscreenMapWindow` после короткого объединения изменений, требуется `GATE-015`. |
| NAV-014 | Известные аварийные механизмы считаются постоянными запретами для каждого следующего выпуска: независимый `OffscreenMapWindow` не создаёт Automotive `NavigationLayer` и собственную `GuidanceCamera`; оконная identity типа 2038 не применяется до конца `onResumeFragments` и не переотправляется при обновлении несвязанных настроек; смена surface сначала отсоединяет старую поверхность, а все отложенные Natro-callback оконного режима изолируют свои исключения от главного looper Навигатора. | `В КОДЕ / НУЖЕН KX11`: повторный аудит 02.09.2026 не нашёл возвращённых нативных путей, DEX-verifier расширен, новые poll/inset callbacks получили аварийную границу; требуется `GATE-007` и `GATE-021`. |
| NAV-015 | Перед следующими правками оконного интерфейса должна существовать проверяемая карта фактической UI-иерархии Navigator 30.3.0 для `MapActivity`, свободного режима, активного Guidance, верхних уведомлений, штатных контролов и слоя Natro. Для каждого изменяемого узла фиксируются layout/владелец, способ появления, inset/padding/margin, динамическая замена, допустимое вмешательство и восстановление. Утверждение о владельце отступа или координаты без этой цепочки запрещено. | `СТАТИЧЕСКИ ЗАВЕРШЕНО`: точный baseline `663018fb…f27f` разобран в `docs/NAVIGATOR_30_3_UI_CONTAINER_AUDIT_RU.md`; аппаратные свойства vendor WindowManager/анимаций подтверждаются только соответствующими KX11-gates. |
| NAV-016 | Начальный системный буфер `TextureView` карты HUD и приборки не показывается пользователю. При создании или полном восстановлении surface карта остаётся с alpha=0 до первого `onSurfaceTextureUpdated` от точно опубликованного producer lease, после чего получает настроенную прозрачность. Изменение размеров той же живой surface сохраняет последний готовый кадр и не включает холодный gate повторно. | `ОШИБКА НА KX11 / ЗАМЕНЕНО NAV-017` 11.09.2026: видео `IMG_8363.mov` показывает примерно секундный белый прямоугольник карты до первого содержательного кадра. Callback `onSurfaceTextureUpdated` пришёл на служебный белый буфер и не является достаточным подтверждением готовности MapKit; исторический GATE-069 провален. |
| NAV-017 | При создании или полном восстановлении карты HUD и приборки `TextureView` остаётся с alpha=0 до кадра, который одновременно принадлежит текущему опубликованному surface и не является однородным непрозрачным белым bootstrap-буфером Android 9. Каждый ранний `onSurfaceTextureUpdated` проверяет малую выборку реальных пикселей; белый служебный кадр не снимает gate. До принятия содержательного кадра виден только не светящийся фон композиции. После принятия применяется настроенная прозрачность; resize той же живой surface сохраняет прежний кадр и не включает холодный gate. Поведение и критерий обязаны быть одинаковыми для HUD и приборки. | `ЗАМЕНЕНО NAV-018 / АППАРАТНЫЙ ДЕФЕКТ 12.09.2026`. История: `В СОСТАВЕ ПОДПИСАННОЙ 2.8.7 / НУЖЕН KX11` 11.09.2026: реализация `593b711`, исполняемый commit `a5cbf6c`; 1 880 JVM-тестов, обычные CI и защищённый CI `34626014981` прошли, аппаратная приёмка GATE-080 открыта. |

### 3.2 Оконный режим Навигатора

| ID | Требование | Статус / критерий |
|---|---|---|
| WIN-001 | Навигатор должен стабильно запускаться в ограниченном окне из лаунчера и панели приборов, без промежуточного падения. | `ОШИБКА`; проверять холодный/тёплый запуск не менее 10 раз. |
| WIN-002 | Оконный режим не должен сам переходить в полный экран, скрывать HOME, системную строку или нижнее меню. | `ТРЕБОВАНИЕ`. |
| WIN-003 | Вокруг окна не должно быть чёрного непрозрачного фона; фон и углы соответствуют выбранным настройкам. | `ОШИБКА`; нужен визуальный тест. |
| WIN-004 | Должны настраиваться положение, размер, фиксация окна и радиус скругления. | `ТРЕБОВАНИЕ`. |
| WIN-005 | При тапе по карте слева должна появляться кнопка переключения полноэкранного/оконного режима. | `В КОДЕ / НУЖЕН KX11`: реализовано заново через фактический штатный контейнер по `WIN-018`, требуется `GATE-024`. |
| WIN-006 | Верхние элементы в оконном режиме должны располагаться выше; не допускается двойной внутренний отступ от системного inset. | `ОШИБКА В 2.6.8 НА KX11`: именованные контейнеры получили нулевой padding, но штатные inset-listener вложенных `PaddingtonView` снова добавляют root inset; исправление 2.6.9 ведётся по `WIN-014`. |
| WIN-007 | Для оконного режима нужны отдельные переключатели скрытия элементов интерфейса. | `ТРЕБОВАНИЕ`. |
| WIN-008 | Поведение и расположение кнопки сверять с предоставленным рабочим модом 29.4.2. | `ТРЕБОВАНИЕ`; копировать поведение, не чужой код. |
| WIN-009 | Кнопка режима не является постоянным оверлеем: появляется после касания карты третьей в левом столбце штатных контролов, переключает окно/полный экран и затем скрывается по штатному сценарию. | `В КОДЕ ДЛЯ 2.7.3 ПОСЛЕ ОШИБКИ / НУЖЕН KX11`: безусловный `VISIBLE` удалён; перед каждым draw кнопка зеркалирует фактическую видимость exact-pair road-event/voice, а poller выполняет только rebind. Требуется повтор `GATE-024/GATE-025`. |
| WIN-010 | Переключение в обе стороны выполняет один и тот же элемент: в оконном режиме он переводит в полный экран, в полном экране — обратно в окно. Раздельные кнопки и ветвь, отсутствующая в одном режиме, запрещены. | `В КОДЕ / НУЖЕН KX11`: один reparentable-экземпляр сохраняет двусторонний listener; требуется `GATE-016` и `GATE-024`. |
| WIN-011 | Кнопка режима должна быть реальным дочерним элементом штатного левого вертикального блока управления сразу после кнопок дорожного события и Алисы/голоса. Экранный оверлей с вычисляемой координатой, а также сохранённые положения справа/снизу запрещены. | `ЗАМЕНЕНО WIN-013`: аппаратная проверка 2.6.8 доказала, что внедрение дочернего элемента в перестраиваемое дерево Яндекса делает кнопку недоступной. |
| WIN-012 | В оконном режиме нулевой верхний системный inset применяется не только к карте, но и к отдельному штатному `PaddingtonView`/`controls_engine_container` и контейнеру верхних уведомлений; при возврате в полный экран исходные padding/inset восстанавливаются. | `ОШИБКА В 2.6.8 НА KX11`; перечисления именованных контейнеров недостаточно, расширено `WIN-014`. |
| WIN-013 | Единственная кнопка режима принадлежит стабильному слою Natro, после каждого тапа гарантированно выводится поверх интерфейса и визуально занимает третье место в левом штатном столбце сразу после дорожного события и Алисы/голоса. Яндекс не должен удалять, скрывать или переподключать её при перестройке своего дерева; справа и в постоянном виде кнопки нет. | `ЗАМЕНЕНО WIN-018`: пользователь потребовал использовать фактический штатный контейнер, его подложку и цикл появления; стабильный overlay остаётся только безопасным владельцем/fallback до готовности контейнера. |
| WIN-014 | В оконном режиме повторный верхний inset подавляется у каждого фактически созданного `PaddingtonView` в деревьях контролов и верхних уведомлений, включая поздно добавленные вложенные контейнеры. Нельзя ограничиваться разовой записью padding: штатный listener, повторно читающий root inset, должен быть переопределён на всё время жизни оконного Activity; полноэкранный Activity сохраняет штатные insets. | `ОШИБКА НА KX11 03.09.2026`: свободный режим поднялся, но отдельный поздний контейнер активного Guidance сохранил повторный inset; уточнено `WIN-015`. |
| WIN-015 | При активном ведении маршрута верхняя карточка манёвра, группа текущей скорости/ограничения и остальные верхние Guidance-элементы в оконном режиме используют тот же нулевой повторный системный inset, что и свободный режим. Отдельный `PaddingtonView` вокруг `navi_guidance_controls_touch_container` должен находиться заново после каждой поздней замены Guidance-контроллера и удерживаться собственным listener/guard; ссылка на уже отсоединённое дерево недопустима. | `ОШИБКА НА KX11 03.09.2026`: в подписанном Navigator 30.3.0 из пары Natro 2.7.0 реализация ограничивалась внутренним `PaddingtonView`, но по `IMG_8227.jpeg` карточка манёвра и вся группа скорости по-прежнему вместе смещены вниз; исправление продолжено на внешних уровнях в `WIN-017`. |
| WIN-016 | Кнопка оконного режима всегда находится слева непосредственно под штатной парой «дорожное событие + Алиса/голос» и не меняет координату между тапами, появлением/скрытием карточки манёвра, свободным режимом и активным ведением. Позицию нельзя вычислять по глобальному `alice_fab`, нулевым ghost-view или другим плавающим контролам. После первого валидного layout точный третий слот фиксируется на всё время жизни Activity; до layout используется один детерминированный левый fallback. | `ЧАСТИЧНО ЗАМЕНЕНО WIN-018`: запрет на глобальные/ghost-якоря сохраняется, но экранная координата больше не является основным механизмом — третий слот должен принадлежать фактическому левому контейнеру. |
| WIN-017 | Исправление верхнего отступа активного ведения применяется ко всему экрану Guidance, а не к одному составному знаку: в оконном режиме общий `activity_container_controller` и безымянный корень `CarGuidanceController`, содержащий одновременно `contextmaneuverview` и `speed_group`, не получают глобальный status-bar inset. Штатные внутренние отступы элементов (в baseline 30.3.0 — 12 dp сверху) сохраняются; фиксированный отрицательный `translationY` и индивидуальное смещение отдельных знаков запрещены. Поздняя замена контроллера должна переопределяться по фактической identity, полноэкранный режим восстанавливает штатное состояние. | `ОШИБКА В 2.7.2 НА KX11 / ЗАМЕНЕНО WIN-020`: guard точного `PaddingtonView` не убрал большой общий пустой пояс на `IMG_8236.jpeg`; фактический владелец экранной координаты должен быть установлен заново. |
| WIN-018 | Кнопка оконного/полноэкранного режима должна быть третьим визуальным элементом фактического левого вертикального контейнера сразу после точной штатной пары `guidance_add_road_event` + `guidance_open_voice_search` либо `navi_service_add_road_event` + `navi_service_open_voice_search`. Валидируется ближайший общий вертикальный контейнер: для Guidance прямым ребёнком является штатная обёртка `MapControlsFrameLayoutRect`, внутри которой находится `guidance_add_road_event`, а голосовая кнопка является следующим прямым ребёнком; для свободного режима оба штатных контрола являются прямыми детьми. Поиск по глобальным Alice/ghost/координатам запрещён. Кнопка использует штатный прямоугольный фон, размер, внутренние отступы и нажатое состояние семейства `MapControlsFrameLayoutRect`, а появление, скрытие, перемещение, alpha/scale и перестроение наследует от того же штатного контейнера, без отдельного пятиисекундного fade/таймера Natro. После замены свободного режима/Guidance элемент заново подключается только к новой валидной паре; до её появления touch-прозрачный слой Natro может держать кнопку скрытой, но не рисовать отличающийся постоянный дубль. | `В КОДЕ ДЛЯ 2.7.3 ПОСЛЕ ОШИБКИ / НУЖЕН KX11`: точный третий слот сохранён; `StockControlRail` хранит реальные road-event/voice views, pre-draw зеркалирует их объединённую visibility и штатные alpha/scale/translation, не меняя иерархию. Нужен повтор `GATE-024`. |
| WIN-019 | Тап по свободной области карты в оконном и полноэкранном режимах обязан доходить до штатного обработчика Navigator и переключать видимость его vanishing/Guidance-контролов так же, как в неизменённом 30.3.0. Natro не перехватывает жест и не изменяет штатный rail синхронно внутри `ACTION_DOWN`: поиск/подключение кнопки режима выполняется только после штатной диспетчеризации тапа. Полноэкранный touch-прозрачный `controlLayer` принимает события лишь в реальных границах собственных ручек/кнопок; pan, pinch и штатное скрытие/появление элементов карты остаются рабочими. | `В КОДЕ ПОСЛЕ ОШИБКИ 2.7.1 / НУЖЕН KX11`: full-size слой больше не переопределяет `dispatchTouchEvent`; hook только наблюдает полный жест, отменяет rebind при move/multitouch и ставит подключение кнопки в main-queue лишь после завершённого `ACTION_UP`. Poller не меняет иерархию во время жеста; требуется `GATE-025`. |
| WIN-020 | В оконном режиме с активным маршрутом вертикальная координата всей верхней Guidance-группы должна вычисляться относительно фактического верхнего края видимого map viewport. Карточка манёвра и `speed_group` сохраняют только штатный внутренний отступ baseline, без резервирования отсутствующего полноэкранного status/header/banner-контейнера. Исправление обязано воздействовать на реального владельца `top/margin/padding/inset`, найденного по исполняемой цепочке layout, и повторяться после поздней замены контроллера; запрещено маскировать ошибку постоянным `translationY` отдельных элементов. | `В КОДЕ / НУЖЕН KX11`: общий `MATCH_PARENT`-корень сопоставляется с реальным map viewport через `getLocationInWindow`, излишек компенсируется его margin; штатные 12 dp, физический низ/ETA и полноэкранный режим сохраняются. Есть защита от накопления и восстановление по identity; эталон отказа `IMG_8236.jpeg`, критерий `GATE-027`. |
| WIN-021 | Тап по избранному маршруту из Natro открывает точку в уже настроенном окне Navigator, а не переводит Navigator в полный экран. Первичный deep link адресуется точному `MapActivity` с оконным признаком; после обработки ссылки Natro повторно подтверждает оконный режим через аутентифицированный bridge, чтобы поздняя перестройка task не сбросила surface. Полноэкранный fallback допустим только при доказанно недоступном оконном запуске, а не как обычный результат успешного тапа. | `В СОСТАВЕ ПОДПИСАННОЙ 2.7.6 / НУЖЕН KX11`: exact-component launch и два отложенных подтверждения window mode добавлены; требуется `GATE-045`. |

### 3.3 Навигационные слои и визуальные требования

| ID | Требование | Статус / критерий |
|---|---|---|
| MAP-001 | Светофоры с обратным отсчётом должны отображаться. Если приватный stock-view недоступен, резервный слой сохраняет сигнал и секунды. | `В КОДЕ / НУЖЕН KX11`; положение и хвост уточнены в `MAP-032`. |
| MAP-002 | Знаки движения по полосам должны располагаться сбоку от дороги, как в основном Навигаторе, и не перекрывать дорогу впереди. | `В КОДЕ / НУЖЕН KX11`; автоматическая сторона уточнена в `MAP-032`, штатный хвост — в `MAP-033`. |
| MAP-003 | Ограничения камер из MapKit переводятся из м/с в км/ч: около `16,67 → 60`, `25 → 90`. Нельзя рисовать `17` и `25` как готовые км/ч. | `В КОДЕ / НУЖЕН KX11`; `CameraSpeedNormalizer` и Java-регрессия прошли CI 01.09.2026. |
| MAP-004 | HUD Speed передаёт числовой лимит вместе с единицей; `KPH`, `MPH` и `MPS` нормализуются в целые км/ч. | `В КОДЕ / НУЖЕН KX11`; неизвестная/отсутствующая единица сохраняет KPH для обратной совместимости, Java-регрессия прошла CI 01.09.2026. |
| MAP-005 | Камера и её скорость отображаются одним цельным знаком. Отдельная камера плюс отдельный круг скорости рядом запрещены. | `В КОДЕ / НУЖЕН KX11`. |
| MAP-006 | Одна физическая камера не должна порождать несколько соседних знаков. Дубликаты между Yandex/HUD Speed и внутри одного источника объединяются, сохраняется запись с наиболее полной информацией. | `В КОДЕ / НУЖЕН KX11`; правило объединения типов и направлений уточнено в `MAP-031`. |
| MAP-007 | Направление камеры должно иметь отдельные настройки размера и прозрачности; изменения применяются сразу. | `ЗАМЕНЕНО MAP-026`; единый параметр размера больше не используется. |
| MAP-008 | Названия улиц рисуются непосредственно на полосе маршрута отдельным плоским слоем, ориентированным вдоль маршрута, а не отдельной карточкой рядом. | `ЗАМЕНЕНО MAP-024`; аппаратная проверка показала, что самостоятельно нарисованный bitmap не повторяет штатный вид и изгиб подписи Яндекса. |
| MAP-009 | На линии маршрута должны отображаться стрелки предстоящих поворотов, как в основном Навигаторе. | `В КОДЕ / НУЖЕН KX11`; после невидимого результата 2.6.2/2.6.3 найдено, что штатный `createDefaultManeuverStyle` возвращает `enabled=false`, а код повторно присваивал это значение стрелкам. Теперь полный `DrivingRoute.geometry` передаётся в `RouteHelper.addManeuvers`, стиль явно создаётся с `enabled=true`, стрелки явно видимы. |
| MAP-010 | Пользователь может отключить автоматическое изменение масштаба от скорости и задать фиксированный zoom. | `В КОДЕ / НУЖЕН KX11`. |
| MAP-011 | В режиме свободной камеры фиксируется географическая точка, но последующие настройки zoom/tilt продолжают работать. | `В КОДЕ / НУЖЕН KX11`. |
| MAP-012 | В режиме «Только дороги» всё между дорогами прозрачно, но Guidance, знаки, манёвры и обязательные маршрутные элементы не фильтруются. | `ОШИБКА` в прежней версии; исправление требует визуальной проверки. |
| MAP-013 | Фон HUD-панели может быть полностью прозрачным. | `ТРЕБОВАНИЕ`. |
| MAP-014 | Дорожные события имеют отдельное подменю и режимы `всегда`, `только на маршруте`, `скрыто`. | `ОШИБКА`, уточнена MAP-053: прежнее включение общего слоя при свежем маршруте пропускает соседние дороги. Персональный native-фильтр добавлен в код 2.8.0; аппаратный GATE-057 открыт, аварийный automotive-слой запрещён. |
| MAP-015 | При активном маршруте пробки отображаются на маршруте; без маршрута допускается показ всех пробок. Пройденный участок не должен снова выделяться как непройденный. | `В КОДЕ / НУЖЕН KX11`. |
| MAP-016 | Настройки карты HUD и панели приборов должны быть человеческими: переключатели и ползунки вместо обязательного ручного ввода чисел. | `ТРЕБОВАНИЕ`. |
| MAP-017 | Размер, видимость и приоритет каждого пользовательского слоя настраиваются отдельно, без влияния на основную карту. | `ТРЕБОВАНИЕ`. |
| MAP-018 | На HUD и панели приборов отображается конечная точка активного маршрута; после завершения маршрута маркер исчезает вместе с маршрутными элементами. | `В КОДЕ / НУЖЕН KX11`. |
| MAP-019 | Манёвр, расстояние, полосы, маршрутные пробки, светофоры и повороты показываются только при свежем активном маршруте; после завершения маршрута или потери bridge устаревшие элементы очищаются не позднее 3 секунд. | `В КОДЕ / НУЖЕН KX11`. |
| MAP-020 | По умолчанию используется feature-aware порядок MapKit 30.3.0; ручной порядок включается отдельным переключателем и имеет ползунок для каждого независимо переставляемого root-layer. Нативные стрелки не являются отдельным слоем и всегда следуют приоритету маршрутной полилинии. При отключении ручного режима восстанавливается проверенный автоматический порядок без перестановки Yandex-owned слоёв. | `В КОДЕ 2.6.9 / НУЖЕН KX11`; старый отдельный ползунок стрелок удалён как неработающий, JSON-ключ сохранён alias к маршруту. |
| MAP-021 | Для HUD и панели приборов независимо настраиваются размеры курсора, знаков полос, камер и их информации, светофоров и секунд, названий улиц, дорожных событий, конечной точки, а также толщина маршрута и обычных улиц. | `В КОДЕ / НУЖЕН KX11`. |
| MAP-022 | При активном маршруте курсор использует привязанную к маршруту позицию MapKit. Обрезка линии обратима: после ложного скачка GPS вперёд и возврата скрытый участок маршрута восстанавливается сразу. | `В КОДЕ / НУЖЕН KX11`. |
| MAP-023 | Повороты на линии нельзя выводить самостоятельно нарисованными `Canvas`-пиктограммами или угадывать по строке действия. Используются штатные `PolylineMapObject.addArrow` и `RouteHelper.createDefaultManeuverStyle/applyManeuverStyle`, привязанные к точной `PolylinePosition` активного маршрута. | `В КОДЕ / НУЖЕН KX11`; основной путь — штатный `RouteHelper.addManeuvers` на неизменённой полной геометрии маршрута, с клоном штатного стиля и принудительным `enabled=true`; `addArrow` оставлен только совместимым штатным fallback без самодельной графики. Требуется `GATE-011`. |
| MAP-024 | На независимых картах HUD и панели приборов названия улиц отрисовывает штатный дорожный слой MapKit: шрифт, контур, ориентацию по изгибу дороги, плотность и разрешение конфликтов выбирает Яндекс. Самодельные `Bitmap`/`Canvas`-надписи и отдельные placemark-карточки запрещены. Публичный MapKit не фильтрует штатные подписи по принадлежности активному маршруту, поэтому режим «только на маршруте» заменяется включением штатных названий дорог; прежняя сохранённая настройка мигрирует без исчезновения подписей. | `В КОДЕ / НУЖЕН KX11`; Natro 2.6.5 и Navigator собраны из commit `21956ddf1c5b98ad85c1cb901972a5746013e183`, эталон — `IMG_8189.jpeg`, требуется `GATE-012`. |
| MAP-025 | Для штатных стрелок поворотов на полилинии HUD и панели приборов независимо настраиваются цвет заливки, цвет обводки, толщина обводки и длина. Изменение длины пропорционально меняет общую длину и наконечник, но не ширину стрелки и не толщину обводки. Ширина тела стрелки всегда определяется фактической толщиной маршрутной полилинии; отдельный множитель ширины стрелки запрещён. Если пользователь не выбрал цвета, сохраняются штатные цвета `ManeuverStyle` Яндекса. | `ЧАСТИЧНО ЗАМЕНЕНО MAP-030`: цвета, обводка и привязка ширины тела сохраняются, но наконечник больше не обязан меняться вместе с длиной. |
| MAP-026 | Единая настройка размера треугольного сектора направления камеры удаляется. Для HUD и панели приборов независимо задаются длина сектора, ширина только его широкого основания, цвет и прозрачность. Изменение ширины не меняет длину, положение вершины и дальность; изменение длины не растягивает основание. Старое значение размера мигрирует одновременно в длину и ширину. | `В КОДЕ / НУЖЕН KX11`; независимая геометрия, настройки и миграция покрыты статическими регрессиями, требуется `GATE-014`. |
| MAP-027 | Единый знак камеры со скоростью должен быть компактным и максимально близким к штатному виду Яндекс Навигатора: белый круг ограничения с красной окантовкой, число скорости по центру и маленький значок камеры у края. Большая прямоугольная карточка, хвост, подпись источника и дополнительные условные символы внутри запрещены; прозрачное поле bitmap должно быть минимальным. | `ЗАМЕНЕНО MAP-029`; пользователь отдельно уточнил, что маленький значок камеры у круга скорости тоже нужно удалить. |
| MAP-028 | Диапазон настройки длины штатных стрелок поворотов на полилинии начинается с `10%`, а не с `50%`, отдельно для HUD и панели приборов. Остальная геометрия и правила `MAP-025` сохраняются. | `В КОДЕ / НУЖЕН KX11`; диапазон конфигурации, обеих настроек и слоя изменён на 10–250%, требуется обновлённый `GATE-013`. |
| MAP-029 | Если источник передал ограничение скорости камеры, единый знак состоит только из компактного белого круга с красной окантовкой и числом скорости. Дополнительный маленький значок камеры на краю или рядом запрещён. Значок камеры допускается только для камеры без известного ограничения скорости, чтобы такой объект оставался распознаваемым. | `УТОЧНЕНО MAP-031`: для обычной камеры скорости остаётся только круг; если одна физическая камера одновременно контролирует полосы/перекрёсток/остановку, рядом внутри одного составного знака сохраняется штатная пластина соответствующего контроля, но маленькая камера на круг скорости всё равно запрещена. |
| MAP-030 | Для HUD и панели приборов размер треугольного наконечника штатной стрелки поворота на маршрутной полилинии настраивается отдельно от длины тела в диапазоне 10–250%. Изменение наконечника не меняет длину и ширину тела; изменение длины не обязано менять наконечник. При невозможной комбинации MapKit может только ограничить наконечник длиной стрелки. Ширина тела остаётся привязана к толщине маршрутной линии. Старое единое значение длины мигрирует одновременно в длину и наконечник, чтобы сохранить прежний вид. | `В КОДЕ 2.6.9 / НУЖЕН KX11`; отдельное поле, два экрана настроек, миграция и статические контракты добавлены; требуется обновлённый `GATE-013`. |
| MAP-031 | Одна физическая камера может содержать несколько типов контроля и два направления. При объединении записей Yandex и HUD Speed нельзя выбрасывать второй тип или второе направление: метаданные объединяются в один маркер. Для контроля полос/разметки, перекрёстка/светофора или остановки используется точная компактная штатная пластина Яндекса, состыкованная с кругом скорости без большого пустого поля. Внутри круга скорости и у его края дополнительный маленький значок камеры запрещён. Разные последовательные физические камеры одного источника не объединяются только из-за близости дальше 12 м. | `В КОДЕ 2.6.9 / НУЖЕН KX11`; требуется обновлённый `GATE-014` по эталонам `IMG_8208.jpeg`/`IMG_8209.jpeg`. |
| MAP-032 | Табличка полос, светофоры и составные знаки камер на независимых картах HUD/панели участвуют в общем экранном размещении. На каждом движении/масштабировании карты выбирается свободное из восьми положений вокруг точной географической точки с учётом краёв viewport и уже занятых прямоугольников; карточки не должны складываться друг на друга или закрывать маршрут впереди. Светофор всегда находится сбоку от маршрута и имеет видимый штатный хвост к своей координате; региональный fallback также обязан рисовать хвост. | `ЧАСТИЧНО ЗАМЕНЕНО MAP-037/MAP-038`: восемь положений сохраняются только для карточек полос и светофоров; перенос любого знака камеры отклонён аппаратной проверкой 03.09.2026, а фактический коридор и повороты маршрута учитываются по `MAP-038`. |
| MAP-033 | Табличка движения по полосам должна передаваться штатной текстурой Яндекса целиком вместе с хвостиком. Хвост меняет сторону вместе с выбранным свободным положением и остаётся привязан к точной `RoutePosition`; ручной bitmap без хвостика запрещён. | `В КОДЕ 2.6.9 / НУЖЕН KX11`; слой использует `LaneSignBalloonTextureFactory.createTexture`, `BalloonAnchor` и штатный `BalloonGeometry.imageAnchor`, требуется `GATE-018`. |
| MAP-034 | После добавления или изменения любого слоя нужно повторно сверять полный порядок отрисовки HUD и панели приборов со штатным Яндекс Навигатором. Проверка охватывает дорожную подложку и подписи, пробки, маршрут, скрываемый пройденный участок, тело и наконечник стрелок манёвров на маршрутной полилинии, конечную точку, полосы, светофоры, камеры и их сектора/составные пластины, дорожные события, карточки Guidance и курсор. Нельзя считать корректным порядок, проверенный только между старыми слоями до появления новых; ручные приоритеты пользователя должны быть ограничены безопасным диапазоном, не позволяющим спрятать обязательные Guidance-элементы под дорогами или фоном. | `В КОДЕ 2.6.9 / НУЖЕН KX11`: отдельный `MapSublayerOrder` ищет каждый sublayer по `id + SublayerFeatureType`, перемещает только Natro-owned ID через `moveAfter/moveBefore`, делит камеру на `GROUND`-сектор и `PLACEMARKS_AND_LABELS`-знак и связывает стрелки с приоритетом маршрута. Автоматический порядок и безопасные feature-группы ручного режима описаны в `docs/NATRO_2_6_9_LAYER_ORDER_AUDIT_RU.md`; требуется `GATE-019`. |
| MAP-035 | Уменьшение единого/составного знака камеры не должно делать число ограничения или штатную пластину нечёткими. Поскольку MapKit принимает placemark как bitmap-текстуру, знак камеры нужно растрировать с запасом разрешения и уменьшать до выбранного экранного размера через `IconStyle`, а не рисовать текст непосредственно в минимальные 26–40 px. | `ЗАМЕНЕНО MAP-046`: исторический минимум текстуры 80 px не является текущим правилом. Действует единый путь к целевому физическому размеру с одной контролируемой стадией масштабирования; аппаратная проверка — `GATE-020/GATE-032`. |
| MAP-036 | Правило чёткого масштабирования распространяется на все масштабируемые значки независимых карт: камеры и скорость, светофоры и секунды, таблички полос, дорожные события, конечную точку, курсор и будущие placemark/card-слои. Для каждого выбранного размера финальная текстура должна заново формироваться из исходного vector/drawable или штатного фабричного рендера Яндекса в достаточном разрешении; запрещены увеличение ранее уменьшенного bitmap, повторное bitmap→bitmap сжатие и рисование мелкого текста сразу в минимальном растре. Если публичный MapKit принимает только bitmap, допускается один качественный oversampling/downsampling до целевого физического размера; геометрические маршрут, сектора и штатные стрелки остаются нативными объектами MapKit. | `УТОЧНЕНО MAP-046 / В СОСТАВЕ ПОДПИСАННОЙ 2.7.4 / НУЖЕН KX11`: полный охват слоёв и результаты ревизии находятся в `docs/NAVIGATION_SHARPNESS_AUDIT_RU.md`; прежний статус незавершённого аудита provider устарел, но аппаратные `GATE-020/GATE-032` остаются открытыми. |
| MAP-037 | Любой знак камеры — одиночный круг скорости, камера без скорости или составной знак с пластиной — остаётся визуальным центром на точной географической точке камеры и не переносится в одно из восьми положений. На активном маршруте знак не должен съезжать с линии из-за collision-layout; вершина сектора направления и центр placemark используют одну координату. Центрированная рамка камеры первой резервирует место в общем screen-space проходе, а карточки полос/светофоров обходят её. | `В КОДЕ 2.6.9 / НУЖЕН KX11`: все камерные знаки используют anchor `(0.5, 0.5)` через `reserveCentered`, порядок reservation изменён на камера → полосы → светофоры; требуется `GATE-018` и `GATE-022` по `IMG_8214.jpeg`/`IMG_8219.jpeg`. |
| MAP-038 | Автоматическое размещение подвижных карточек полос и светофоров должно учитывать не только viewport и соседние карточки, но и фактический экранный коридор активного маршрута около точки события. Все восемь штатных положений оцениваются после `worldToScreen` для участков до и после точки: участок после точки и ближайший изгиб/поворот имеют повышенный вес, поэтому карточка уходит на свободную сторону и не закрывает дорогу впереди. Азимут, tilt и zoom учитываются самим экранным проектированием; дополнительно защищаются курсор автомобиля и центрированные камерные знаки. Выбор детерминирован и устойчив: hash/id не выбирает сторону, а уже выбранная сторона меняется только при материальном выигрыше. Точечные камеры, курсор, конечная точка и нативные стрелки маршрута не сдвигаются этим механизмом. | `В КОДЕ ПОСЛЕ ОШИБКИ 2.7.1 / НУЖЕН KX11`: для каждой карточки сохраняется точная `PolylinePosition`, маршрут проецируется текущим `MapWindow`, все восемь реальных геометрий оцениваются по viewport, занятым объектам, подходу, участку после события и экранному изгибу. Курсор и центрированные камеры резервируются первыми, смена стороны имеет порог устойчивости. Java-harness проходит прямой, левый/правый поворот и S-участок при 50/75/100% и разных азимутах; аппаратный критерий — `GATE-026`. |
| MAP-039 | У каждого вынесенного светофора должна быть хорошо видимая векторная ножка от края плашки до точной географической координаты светофора. Конец ножки совпадает с `worldToScreen` точки события, направление меняется вместе с выбранной стороной, а сама координата placemark не подменяется смещённой. Требование действует и для приватной штатной текстуры Navigator, и для регионального fallback: если штатный renderer не даёт проверяемую ножку, слой добавляет собственный screen-facing connector, не перенося сигнал с маршрута. | `В КОДЕ ПОСЛЕ ОШИБКИ 2.7.1 / УТОЧНЕНО MAP-046 / НУЖЕН KX11`: штатная `TrafficLightViewImpl` получает выбранный `LegPlacement`, а тот же placemark через `CompositeIcon` всегда содержит отдельную vector-path ножку с tip-anchor в исходной координате; после ревизии 04.09.2026 она растрируется сразу в выбранный физический размер и передаётся с `IconStyle.scale=1`, без второго уменьшения. Named parts заменяются без `removeAll`, региональный fallback сохраняет собственный хвост; эталоны — `IMG_8229.jpeg`/`IMG_8230.jpeg`, критерии — `GATE-026/GATE-032`. |
| MAP-040 | Все одновременно валидные светофоры, полученные из активного маршрута Navigator, должны независимо присутствовать на HUD и панели приборов. Collision/leg-placement меняет только положение карточки и не может исключать событие. Ключ события включает устойчивую identity маршрута и точную позицию на полилинии; одинаковый цвет/секунды, обновление таймера, перестроение маршрута и совпадение экранных прямоугольников не являются причиной удалить соседний светофор. Светофор удаляется только после явного исчезновения из актуального snapshot, прохождения события или смены route epoch. | `В КОДЕ / НУЖЕН KX11`: удалены радиусная дедупликация 30 м, выбор только MAIN/ближайшего, внутреннее усечение опубликованного snapshot и MapKit-conflict `EQUAL`; каждый wrapper изолирован, identity включает route epoch/позицию/секцию/стрелку. Критерий `GATE-028`. |
| MAP-041 | На независимых картах HUD и панели приборов опционально отображаются все искусственные неровности только активного маршрута штатным знаком Navigator. Источник — `DrivingRoute.getSpeedBumps()`, точка вычисляется штатным `PolylineUtils.pointByPolylinePosition()` из точной `PolylinePosition` конкретного маршрута; запрещено искать знак среди POI, подменять неровности глобальными `DANGER`, угадывать координату или подключать аварийный Automotive `NavigationLayer`. Для HUD и панели существуют независимые переключатель, масштаб и приоритет; `mapkit_styling_automotive_route_speed_bump` растрируется сразу под целевой физический размер и передаётся MapKit с `scale=1`. Режим «везде» не создаётся: Navigator 30.3.0 экспортирует неровности только через активный `DrivingRoute` и не имеет `EventTag.SPEED_BUMP`. | `В КОДЕ / НУЖЕН KX11`: отдельный безопасный `SpeedBumpMapLayer`, критерий `GATE-030`. |
| MAP-042 | На независимых картах HUD и панели приборов опционально отображаются маленькие ограничения скорости, относящиеся к участкам активного маршрута, как на `IMG_8242.jpeg`. Источник и позиция должны быть подтверждены публичными данными `DrivingRoute`/его метаданных; запрещено принимать текущий лимит автомобиля за набор маршрутных знаков или дублировать камерные ограничения. Для HUD и панели существуют независимые переключатель и масштаб; слой следует безопасному автоматическому порядку и не закрывает курсор, камеры, манёвры и искусственные неровности. | `ЗАМЕНЕНО MAP-043`: пользователь уточнил, что дополнительные ограничения скорости не нужны. |
| MAP-043 | Дополнительный слой локальных ограничений скорости на HUD и панели приборов не создаётся. Сохраняются только уже предусмотренные текущий разрешённый лимит и камерные знаки; `DrivingRoute.getSpeedLimits()` не используется для новых placemark, чтобы не создавать дубли. | `ТРЕБОВАНИЕ`, уточнено пользователем 03.09.2026. |
| MAP-044 | На HUD и панели приборов доступен отдельный независимо размещаемый модуль прогноза текущей пробки, не являющийся частью карты и не заменяющий общий прогресс маршрута. Единственный источник — структурированное `com.yandex.navikit.guidance.Guidance.leftInTrafficJam()` и его `JamForecast.getDuration()/getMeters()`; OCR, чтение текста с экрана и вычисление разницы ETA запрещены. При наличии `JamForecast` модуль показывает строку вида `Пробка на 10 мин (1,2 км)`, при `null`, неактивном маршруте, смене route epoch или просрочке snapshot полностью скрывается. HUD и панель имеют независимые экземпляры, включение, геометрию, текст, цвет, фон, прозрачность, скругление, рамку и отступы. | `ЗАМЕНЕНО MAP-047`: аппаратная проверка доказала, что одного ненулевого `leftInTrafficJam()` недостаточно для совпадения со штатной видимостью. |
| MAP-045 | Для независимых карт HUD и панели приборов цвет плашки нашего светофора и непрерывного хвостика к его географической точке выбирается пользователем отдельно в каждом `MapProfile`. Один выбранный ARGB-цвет применяется к телу и гарантированному connector, не меняя цвет сигнала, цифры секунд, стрелку направления, точную координату, anchor, collision-рамку или порядок слоя. Изменение настройки немедленно инвалидирует текстуру; старые конфигурации мигрируют на прежний тёмный цвет. | `В ПОДПИСАННОЙ 2.7.4 / НУЖЕН KX11`: Apple color picker в обоих редакторах карт; у точной реализации 30.3.0 меняются внутренние body Paint и leg color штатного `TrafficLightViewImpl`, а при несовместимой региональной реализации используется целевой vector/Canvas fallback. Критерий `GATE-032`. |
| MAP-046 | После изменения размера любого масштабируемого слоя HUD/панели нельзя повторно растягивать или уменьшать уже готовый малый bitmap. Аудит охватывает камеры/скорость/составную пластину, светофоры/секунды/хвост, полосы, штатные дорожные события и подписи, неровности, конечную точку, курсор, исходный знак манёвра и все отдельные Canvas-модули. Vector/drawable и собственный текст строятся из исходника под текущую физическую геометрию; штатные фабрики Яндекса вызываются с текущим scale; Yandex-owned road-event provider сохраняет исходный provider и меняет только нативную zoom-функцию/размер caption; допустим только один контролируемый oversampling/downsampling, без цепочки bitmap→bitmap. Кэш обязан зависеть от физического размера/плотности и сбрасываться при изменении масштаба. | `В ПОДПИСАННОЙ 2.7.4 / НУЖЕН KX11`: уточняет и завершает ревизию `MAP-035/MAP-036`, статический аудит и аппаратная матрица `GATE-020/GATE-032`. |
| MAP-047 | Модуль прогноза пробки на HUD и панели отображается только тогда, когда штатный Navigator выбрал и показывает именно плашку пробки, а не при любом ненулевом `Guidance.leftInTrafficJam()`. Решение о видимости повторяет штатный `StatusPanel`: активный маршрут, свежий forecast, длительность не меньше штатного порога 240 000 мс, фактическая видимость панели и отсутствие вытеснившего её приоритетного состояния. При прекращении любого условия оба независимых модуля скрываются целиком в том же поколении данных; старое значение не удерживается таймером. | `В СОСТАВЕ ПОДПИСАННОЙ 2.7.6 / НУЖЕН KX11`: publisher проверяет активный маршрут, штатный порог и фактически видимую jam-плашку точного `StatusPanel`; иначе публикует пустое значение в том же snapshot. Требуется `GATE-033`. |
| MAP-048 | Знак камеры и треугольник/сектор её направления образуют один атомарный визуальный объект с общей identity, generation, географической точкой, признаком прохождения, TTL и видимостью. Направление никогда не отображается без соответствующего знака: если знак удалён, просрочен, пройден, отсечён viewport или подавлен collision-логикой, сектор скрывается в том же кадре. Разные conflict modes, позволяющие оставить только ground-сектор, запрещены. | `В СОСТАВЕ ПОДПИСАННОЙ 2.7.6 / НУЖЕН KX11`: знак создаётся первым, обе части имеют одну generation/identity/TTL и одинаковый collision mode; любой отказ очищает всё поколение. Требуется `GATE-034`. |
| MAP-049 | Обычные светофоры активного маршрута без доступного сигнала или обратного отсчёта отображаются на независимых картах HUD и панели штатным маршрутным знаком. В основном Navigator это не отдельный пользовательский map-layer, а feature группы route pins внутри `NaviGuidanceLayer`/`ManualGuidanceLayer`, управляемый `setTrafficLightsPinsVisible()` и оформляемый `RoutePinsStyleProvider.provideTrafficLightStyle()`. Эти владельцы запрещено подключать к независимому `OffscreenMapWindow` по `NAV-011/NAV-014`, поэтому Natro безопасно воспроизводит только данный feature собственной коллекцией. Источник — полный список `DrivingRoute.getTrafficLights()` с точными `TrafficLight.id` и `PolylinePosition`; список `Windshield.getTrafficLightsWithSignal()` используется только для живой цветной плашки. Для HUD и панели независимо настраиваются включение, масштаб и безопасный приоритет обычных светофоров. Если для той же route identity/позиции появился живой сигнал, обычный знак скрывается и заменяется одной цветной плашкой без дубля; после потери живого сигнала он может вернуться, пока точка ещё впереди. Все знаки исчезают после прохождения, смены route epoch или окончания маршрута и растрируются из штатных day/night vector-drawable непосредственно в выбранный физический размер. | `В СОСТАВЕ ПОДПИСАННОЙ 2.7.6 / НУЖЕН KX11`: отдельный `RouteTrafficLightMapLayer` читает полный маршрутный список, вычисляет точную точку штатным `PolylineUtils`, подавляет дубль живого сигнала и рисует day/night drawable сразу в целевом размере. Требуется `GATE-037`. |
| MAP-050 | При уходе с активного маршрута курсор и камера на независимых картах HUD и панели продолжают следовать текущему местоположению Navigator вне полилинии. Сохранённый маршрут и его последняя RoutePosition не являются текущей координатой автомобиля. Привязка к RoutePosition допустима только при подтверждённом статусе движения по маршруту; ROUTE_LOST/NOT_ON_ROUTE и неизвестный статус используют живую Guidance location и её heading, без удержания старой маршрутной точки. Возврат на маршрут, пересчёт и отсутствие маршрута обрабатываются без скачка к старой epoch. | `В СОСТАВЕ ПОДПИСАННОЙ 2.7.9 / НУЖЕН KX11`: ошибка после 2.7.8 разобрана; выбор позиции учитывает RouteStatus, 8 исполняемых replay-тестов пройдены. GATE-050 открыт. |
| MAP-051 | Обычные светофоры активного маршрута (без сигнала/обратного отсчёта) на обеих независимых картах находятся в нижней части слоя обозначений: сразу над маршрутной линией и названиями улиц, ниже дорожных событий, камер, неровностей, курсора, табличек полос и активных светофоров с секундами. Автоматический порядок и неизменённый стандартный ручной пресет согласованы; собственные приоритеты пользователя сохраняются. Проверяется реальный native sublayer по ID/feature type, а не только числовой zIndex. | `В СОСТАВЕ ПОДПИСАННОЙ 2.7.9 / НУЖЕН KX11`: native-слой и стандартный пресет обновлены, пользовательские приоритеты сохраняются; уточняет MAP-034. GATE-019 открыт. |
| MAP-052 | У карты есть независимо регулируемые степень размытия (мягкость перехода края в прозрачность) и размер области по краю. Настройки доступны для HUD и панели отдельно, сохраняются и действуют на живую независимую карту Android 9; нулевые степень/размер выключают эффект. Курсор/карта внутри области сохраняют чёткость, отдельные виджеты не размываются. Эффект не вводит копирование кадров/скриншоты, новый чёрный фон, смену Surface lease или перезапуск MapWindow при изменении только мягких краёв. | `В СОСТАВЕ ПОДПИСАННОЙ 2.7.9 / НУЖЕН KX11`: запрос пользователя 05.09.2026, GATE-053 открыт. |
| MAP-053 | Режим знаков «только на маршруте» на панели приборов и HUD фильтрует принадлежность события маршруту, а не просто наличие активного маршрута. Общий RoadEventsLayer не должен показывать события соседних дорог в этом режиме; настройки двух профилей независимы. IMG_8290.jpeg — аппаратное расхождение именно приборки; по уточнению пользователя HUD таких значков не показывает. Версия пары на фото не установлена. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.4 / НУЖЕН KX11` 10.09.2026: одной проверки native `isOnRoute` оказалось недостаточно. Теперь каждый независимый `RoadEventsLayer` получает положительный список из `DrivingRoute.getEvents()` текущей route epoch через `setRoadEventsOnRoute`; неизвестная принадлежность по-прежнему отклоняется, старый список очищается при смене/окончании маршрута и detach. Исполняемые тесты проверяют точное членство, дедупликацию и очистку. HUD Speed остаётся отдельным источником. GATE-057 открыт. |
| MAP-054 | Для таблички движения по полосам на независимых картах HUD и приборки доступны цвет фона, текста/знаков, цвет и толщина обводки, скругление. Направления и выделение рекомендованных полос берутся из Navigator; оригинальные ресурсы не заменяются самодельными стрелками. Стиль независим для двух карт, штатный вид сохраняется до переопределения. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.2 / НУЖЕН KX11` 07.09.2026 по запросу пользователя; GATE-060 открыт. |
| MAP-055 | Альтернативные маршруты Navigator отображаются отдельным отключаемым слоем независимо для карты HUD и карты приборки. Слой содержит все доступные впереди дополнительные полилинии и привязанные к их развилкам выносные таблички с фактической разницей времени, расстояния и доступным названием маршрута, как на `IMG_8319.jpeg`; нажатие не переключает активный маршрут. Для каждого профиля отдельно настраиваются цвет и толщина полилинии, а у таблички — масштаб, фон и прозрачность, цвет/размер текста, цвет/толщина обводки, скругление, внутренние отступы и длина выноса. Цвет выигрыша/проигрыша каждой дельты берётся из живой плашки Navigator с безопасной резервной палитрой. Полилиния не скрывается из-за коллизии таблички. Табличка участвует в общей системе размещения знаков: сохраняет точную географическую точку, перебирает безопасные стороны, не накладывается на курсор и другие таблички Natro и использует нативный conflict layer для согласования с подписями/знаками карты. Устаревшие альтернативы очищаются при смене route epoch, окончании маршрута и потере Guidance. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.4 / НУЖЕН KX11` 10.09.2026; источник — фото пользователя и публичные `Guidance.getAlternatives()`/`Alternative`; GATE-063. |
| MAP-056 | Для HUD и приборки доступен независимый режим «Названия улиц только на линии активного маршрута». В нём все фоновые подписи карты скрываются, а названия берутся только из `DrivingSection.metadata.annotation.toponym` текущего `DrivingRoute`, размещаются нативным текстом MapKit в точках точной геометрии этой полилинии, повторяются на длинных секциях и участвуют в нативных коллизиях. Нельзя отбирать подписи по экранной близости, ближайшей дороге или переносить названия соседних улиц; при отсутствии/смене/окончании маршрута старые подписи очищаются. Обычный режим штатных подписей остаётся отдельным вариантом, масштаб подписей задаётся отдельно для каждого профиля. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.4 / НУЖЕН KX11` 10.09.2026; прямое уточнение пользователя, GATE-068. |
| MAP-057 | Названия улиц на независимых картах рисует только штатный substrate MapKit: текст следует геометрии и изгибам дорог, использует штатные контур, повторы и коллизии. Точечный `RouteStreetLabelMapLayer` и режим его отдельных подписей запрещены. Сохранённый `routeStreetLabelsOnly=true` мигрирует во включённые штатные подписи и больше не сериализуется. | `ЗАМЕНЯЕТ MAP-056 ПО АППАРАТНОМУ РЕЗУЛЬТАТУ / В СОСТАВЕ ПОДПИСАННОЙ 2.8.5 / НУЖЕН KX11` 11.09.2026: точечный слой удалён, восстановлен контракт MAP-024 и добавлена миграция настройки; GATE-070. |
| MAP-058 | Альтернативный маршрут рисуется только при валидных route identity, обеих точках развилки и данных выносной таблички; активный маршрут и дубликаты исключаются. Общий до развилки префикс скрывается, чтобы не образовывать лишние фрагменты. Для нулевой разницы времени табличка выводит точный текст «то же время». Если все свободные позиции заняты, табличка всё равно получает наименее конфликтную стабильную позицию, а не исчезает. | `ЗАМЕНЕНО MAP-059 ПО АППАРАТНОМУ РЕЗУЛЬТАТУ / В СОСТАВЕ ПОДПИСАННОЙ 2.8.5` 11.09.2026: обязательность полной fork/callout metadata могла скрыть всю альтернативу; GATE-071 сохраняет историческую проверку 2.8.5. |
| MAP-059 | Каждая уникальная валидная полилиния альтернативы отображается независимо от наличия названия, дельт времени/расстояния и обеих точек развилки. Ошибка или неполные данные выноски не имеют права скрыть линию. Для каждой показанной альтернативы выноска создаётся при любой доступной географической привязке: сначала точка развилки текущего/альтернативного маршрута, затем безопасная точка геометрии; при отсутствии текста используется стабильное «Вариант N». Название выбирается с ответвившейся секции, а не с общей дороги. Скрытие общего префикса остаётся best-effort: несовместимость регионального `hide(Subpolyline)` сохраняет полную линию. Активный маршрут и дубликаты по-прежнему исключаются, старые объекты очищаются по route epoch. | `ЗАМЕНЕНО MAP-060 / АППАРАТНЫЙ ДЕФЕКТ 12.09.2026`. История: `В СОСТАВЕ ПОДПИСАННОЙ 2.8.6 / НУЖЕН KX11` 11.09.2026: обычные CI `34612692293`/`34612692371` и защищённый CI `34613313248` прошли; статический контракт проверяет независимые line/callout paths, аппаратный GATE-078 открыт. |

## 4. Карточка предупреждений HUD и левая таблица знаков

| ID | Требование | Статус / критерий |
|---|---|---|
| CARD-001 | Макет предупреждений состоит ровно из двух блоков: основное предупреждение и ниже меньший блок «Далее». | `ОШИБКА` в предыдущих вариантах; эталон — переданные изображения. |
| CARD-002 | Главный блок должен повторять согласованный визуальный эталон, а не произвольную большую карточку. | `ТРЕБОВАНИЕ`. |
| CARD-003 | Знаки в левой таблице передаются как есть из источника; нельзя заново перерисовывать или интерпретировать их пиктограммы. | `ЗАМЕНЕНО CARD-013`: аппаратная проверка показала, что даже построение по semantic `Action` не гарантирует точную штатную геометрию знака. |
| CARD-004 | Для левой таблицы нужны расширенные настройки каждого элемента: размер каждого шрифта, внутренние отступы, размеры строк/ячеек, интервалы и видимость. | `В КОДЕ / НУЖЕН KX11`; добавлены независимые размеры шрифтов, четыре группы внутренних отступов, размеры зон/строк, интервалы, фон, рамка и видимость. |
| CARD-005 | Кнопка «Отмена» в редакторе не сохраняет изменения и возвращает состояние, существовавшее до открытия. | `ОШИБКА`; нужен тест снимка настроек. |
| CARD-006 | Изменение масштаба не должно фиксировать обрезанное изображение или делать дальнейшую настройку невозможной. | `ОШИБКА`; границы рассчитывать от исходной геометрии. |
| CARD-007 | Масштаб меняется шагом 1%. Рядом с ползунками масштаба и положения есть `−`/`+`: положение меняется на 1 px, масштаб — на 1%. | `ТРЕБОВАНИЕ`. |
| CARD-008 | Перемещение/масштабирование должно происходить визуально в реальном времени и сохранять возможность последующей правки. | `ТРЕБОВАНИЕ`. |
| CARD-009 | У карточки ближайшего манёвра отдельно настраиваются три размера шрифта, доля и масштаб исходного знака, четыре отступа знака, четыре отступа текста, интервалы, фон, прозрачность, рамка и скругление; при отсутствии bitmap нельзя рисовать предполагаемую стрелку. | `В КОДЕ / НУЖЕН KX11`. |
| CARD-010 | Маршрутная карточка панели приборов отдельно показывает оставшееся расстояние, ETA и оставшееся время; настраивает их шрифты, отступы, знак, прогресс и маркер, использует реальные сегменты пробок и не содержит кнопку завершения маршрута. | `В КОДЕ / НУЖЕН KX11`. |
| CARD-011 | Знак манёвра, его semantic action, расстояние, основная/дополнительная информация и видимость передаются на HUD и панель одним версионированным кадром с общей `routeEpoch` и identity текущего манёвра. Bitmap от прежнего манёвра нельзя присоединять к новым текстам/направлению только потому, что он ещё не просрочен; при отсутствии изображения с совпадающим ключом старый знак очищается немедленно. | `ЧАСТИЧНО ЗАМЕНЕНО CARD-013`: единая identity и атомарная очистка сохраняются, но semantic action больше никогда не используется для самостоятельной отрисовки знака. Требуется `GATE-035/GATE-041`. |
| CARD-012 | Карточка ближайшего манёвра на HUD и панели повторяет структурированное содержание штатного `ManeuverView`, а не сводит его к `descriptionText/toponym`. Отдельно поддерживаются: основной блок знака и дистанции; следующая дорога `RegularManeuverDescription.nextRoadName`; список цветных указателей `DirectionSignItem` (`Road`, `Toponym`, `Exit`, `Icon`) с исходными `bgColor/textColor`; и условный дополнительный блок `ManeuverAuxiliaryContent` (`ExitNumberInfo`, `TurnNumberInfo`, `NextManeuverInfo`, `NextUpcomingManeuver` либо `NextUpcomingLaneSigns`). На эталоне `IMG_8251.jpeg` цветной «Подольск» является отдельной областью указателя, а `2-й съезд` — пристыкованным нижним auxiliary-блоком; при отсутствии каждого типа его область схлопывается без пустого места. | `В СОСТАВЕ ПОДПИСАННОЙ 2.7.6 / НУЖЕН KX11`: publisher безопасно читает фактически показанный `ContextManeuverView`, передаёт цветные items и conditional auxiliary в одном snapshot; оба renderer-а рисуют отдельные схлопывающиеся области. Требуется `GATE-036`. |
| CARD-013 | Знак ближайшего манёвра на HUD и панели приборов берётся только из фактически видимого штатного `image_maneuverballoon_maneuver` Navigator 30.3.0 вместе с его текущей отображаемой дистанцией. Самостоятельная Canvas/vector-отрисовка по semantic `Action`, догадка по тексту и повторное использование прежнего bitmap запрещены. Изображение передаётся отдельным ограниченным IPC-сообщением с `maneuverIdentity` и `sequence`; renderer принимает его только при точном совпадении с текущим snapshot. Если штатный знак временно отсутствует или ещё относится к предыдущей дистанции/identity, весь основной блок знака скрывается, а не показывает неверное направление. Синяя карточка не добавляет synthesized-текст вида «улица · направо»: дополнительные строки допускаются только из реально видимых структурированных stock-полей `CARD-012`. | `ОШИБКА НА СВЯЗКЕ С 2.7.7` 05.09.2026: на фото основной Navigator показывает левый поворот 100 м, HUD — без синей карточки. Его handshake `0x3fe7` не содержит `CAP_MANEUVER_ARTWORK=0x4000`; нужен совместимый Navigator. Самостоятельная отрисовка остаётся запрещена; `GATE-041` открыт. |
| CARD-014 | В каталогах HUD и панели приборов существует отдельный независимо размещаемый элемент «Сводка маршрута · как в Навигаторе», визуально приближенный к верхней части штатного блока на `IMG_8268.jpeg`: тёмная скруглённая плашка, три значения в одной строке (оставшееся расстояние, ETA, оставшееся время) и ниже тонкая полоса фактических сегментов пробок с маркером текущего прогресса. Кнопки варианта маршрута, закрытия и нижние стрелки выбора не переносятся. Элемент доступен как самостоятельная запись и на HUD, и на панели, имеет собственную геометрию/видимость/оформление и целиком скрывается без свежего активного маршрута. | `В СОСТАВЕ ПОДПИСАННОЙ 2.7.6 / НУЖЕН KX11`: отдельные типы, настройки и direct Canvas-renderer добавлены в оба каталога; требуется `GATE-042`. |
| CARD-015 | Карточка ближайшего манёвра сохраняет реально видимую строку следующей дороги и её место под общим рядом знака/дистанции. На IMG_8278.jpeg это «Еринское ш.» под «2,5 км»; HUD на IMG_8279.jpeg обязан показывать ту же строку. Запрет synthesized-текста не разрешает удалять видимое stock-поле. Отсутствующие строки не резервируют пустую площадь; цветные указатели и auxiliary остаются самостоятельными областями. Пользовательские размеры шрифтов/отступы сохраняются, исходная пиктограмма не перерисовывается. | `В СОСТАВЕ ПОДПИСАННОЙ 2.7.9 / НУЖЕН KX11`: после аппаратного расхождения 2.7.8 восстановлена настоящая nextRoad под общим рядом знака/дистанции; 7 тестов состава/геометрии пройдены. Уточняет CARD-012/013; GATE-041 открыт. |
| CARD-016 | Изменение рисунка внутри прежнего Drawable штатного знака должно обновлять artwork HUD/приборки: недопустимо бессрочно сохранять переходный кадр только с наконечником. Исходная пиктограмма передаётся целиком без самостоятельной дорисовки. IMG_8288/8289 сняты в разное время: пользователь исключил различие расстояний из признаков ошибки. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.0 / НУЖЕН KX11`: ограниченный stock ImageView перерисовывается в переиспользуемый буфер; фактическое изменение пикселей создаёт новую immutable-копию и revision. Пять replay-проверок пройдены; причинность конкретного фото не подтверждена. GATE-055 открыт. |

### Уточнение механизма оригинальных знаков 05.09.2026

Пользователь не требовал снимать изображение с видимого ImageView. Его исходное требование —
использовать оригинальные знаки Navigator без собственной перерисовки — остаётся неизменным.
Ограничение способа передачи снимком в CARD-013 было техническим решением ассистента; в этой
части CARD-013/CARD-016 заменяются CARD-017. История дефектов и их аппаратные критерии сохраняются.

| ID | Требование | Статус / критерий |
|---|---|---|
| CARD-017 | Использовать штатные команды ManeuverView и исходные ResourceId, выбранные движком Navigator, для таблички HUD и приборки. Запрещены собственные пиктограммы и сопоставление semantic Action с похожей стрелкой. Оригинальные drawable загружаются из установленного совместимого Navigator и рисуются непосредственно в целевой размер. Снимок видимого ImageView не является обязательным или основным механизмом. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.1 / НУЖЕН KX11`: механизм реализован и описан в docs/NATIVE_MANEUVER_COMMANDS_2026_09_05_RU.md; мост и новые классы ресурсов компилируются. 39 локальных проверок прошли. Ветка опубликована после прямого разрешения; полный Gradle-прогон и 50 проверок инструментов CI 33987507476 прошли, включая исправление подписи следующих полос. GATE-058 открыт. Проверено по APK 2.8.1: CI 33988028400, 1843 теста приложения и 50 проверок инструментов; протокол в docs/releases/2.8.1/. |
| CARD-018 | Захватывать полный набор команд ManeuverView: манёвр/дистанция/auxiliary, основные и следующие указатели, полосы, режим, содержательная видимость, масштаб и screensaver; учитывать штатные правила компоновки и взаимоисключающие области. Состояние передаётся атомарно с source generation и route epoch, без смешивания прежнего знака с новыми текстами. Оригинальный presenter, его подписка и штатный интерфейс продолжают работать; observer не создаёт второй Guidance/NavigationLayer. Смена владельца/маршрута, скрытие, потеря данных и неподдержанная версия очищают устаревшую карточку. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.1 / НУЖЕН KX11`: наблюдаются 8 команд и 6 setter компоновки/владельца; команды и итоговая видимость областей передаются одним кадром. Подключение и replay не означают восстановления C++-алгоритмов или приёмки на KX11. GATE-058 открыт. Проверено по APK 2.8.1: CI 33988028400, 1843 теста приложения и 50 проверок инструментов; протокол в docs/releases/2.8.1/. |
| CARD-019 | При проверке оригинальности полос различать карточку манёвра, отдельный HUD-модуль и знак на карте у линии маршрута. Уточнение пользователя по IMG_8283.jpeg относится именно к последнему. Его графика должна поступать от штатной LaneSignBalloonTextureFactory с исходным LaneSign; собственные стрелки или fallback-перерисовка недопустимы. Оригинальность графики не означает тождественность наших условий показа/размещения штатному NavigationLayer. | `ПРОВЕРЕНО В ИСХОДНИКАХ 05.09.2026`: LaneGuidanceMapLayer уже использует штатную фабрику, масштаб передаёт до растеризации, итоговый IconStyle.scale=1; при ошибке скрывает знак. Аппаратная сверка положения/видимости остаётся открытой. |
| CARD-020 | Для синей навигационной таблички на HUD и приборке настраиваются цвет фона, текста и исходных знаков, цвет/толщина обводки и скругление. Штатная графика и логика видимости сохраняются; без пользовательской настройки остаётся исходное оформление. Изменения видны в редакторе, сохраняются и отменяются штатно. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.2 / НУЖЕН KX11` 07.09.2026; дополняет CARD-017/018, GATE-060 открыт. |
| CARD-021 | У дополнительной нижней области синей карточки отдельно настраиваются цвет фона и цвет текста, без связи с общим синим фоном либо основным текстом. Настроенные размеры шрифта названия улицы, номера съезда/цветных указателей и дополнительной информации являются фиксированными при изменении геометрии/компоновки: renderer не уменьшает glyph size для подгонки. При нехватке места уменьшаются только исходный знак и промежуток до него, а текст сохраняет размер и безопасно обрезается с многоточием/клипом внутри своей области. Поведение одинаково для HUD, составного и независимого элементов приборки и штатного command-card пути. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.4 / НУЖЕН KX11` 10.09.2026; канонические и прежние ключи цвета мигрируют без потери, уточняет CARD-009/012/020, GATE-062. |
| CARD-022 | У каждого из четырёх текстовых компонентов синей карточки — расстояния, улицы/направления, номера съезда/цветного указателя и дополнительной информации — есть независимый переключатель «не переносить текст на новую строку». При включении сохраняются выбранный размер шрифта и одна строка, а переполнение заканчивается многоточием внутри своей области; при выключении допускаются две строки с конечным многоточием. Одинаковые ключи действуют на HUD, составной и отдельный элементы приборки и command-card renderer. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.5 / НУЖЕН KX11` 11.09.2026: независимые ключи, миграция, одна/две строки и конечное многоточие проверены автоматически; GATE-072. |
| CARD-023 | На всё время, пока открыты настройки синей карточки, редактируемая поверхность показывает максимальный синтетический состав этой карточки: расстояние, длинное направление, несколько цветных указателей и дополнительную строку. Предпросмотр применяется только к выбранной карточке в редакторе, не публикуется как маршрутное состояние и снимается при любом закрытии диалога. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.5 / НУЖЕН KX11` 11.09.2026 для HUD и отдельной карточки приборки; ограничение предпросмотра редактором проверено автоматически, GATE-072. |
| CARD-024 | У отдельной синей карточки ближайшего манёвра на HUD и приборке есть независимые настройки «Автоширина» и «Автовысота». Автоширина измеряет фактические строки, указатели и отступы, но никогда не превышает заданную пользователем ширину. Автовысота следует фактическому числу строк и областей и может расти вниз до границы экрана. При любом сочетании настроек левый верхний угол остаётся неизменным; изменение геометрии происходит только вправо и вниз. Без включения настроек сохраняется заданный прямоугольник. | `ЗАМЕНЕНО CARD-025 ПО АППАРАТНОМУ РЕЗУЛЬТАТУ / В СОСТАВЕ ПОДПИСАННОЙ 2.8.5` 11.09.2026: первая реализация могла уменьшиться, но не пересчитать обратный рост при обновлении содержимого; GATE-074 сохраняет историческую матрицу. |
| CARD-025 | Автоширина и автовысота синей карточки обязаны пересчитываться в обе стороны — уменьшаться и снова увеличиваться — при любом изменении реально влияющего на размер содержимого: расстояния, основных и дополнительных строк, следующей улицы, указателей, destination signs и auxiliary. Кэш зависит от значения этих полей и параметров оформления, а не от identity пересоздаваемого snapshot либо mutable command-card. Изменение только скорости/координаты/прочей нерелевантной телеметрии не запускает повторный layout. Левый верхний угол, пользовательские пределы и безопасные границы экрана сохраняются одинаково на HUD и приборке. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.6 / НУЖЕН KX11` 11.09.2026: content fingerprint проверен обычными и защищённым CI в обоих renderer; аппаратный GATE-077 открыт. |

## 5. Панель приборов Natro

| ID | Требование | Статус / критерий |
|---|---|---|
| CLUSTER-001 | В Natro существует отдельный раздел «Панель приборов» для внешнего дисплея с более высоким разрешением, чем HUD. | `В КОДЕ / НУЖЕН KX11`. |
| CLUSTER-002 | Панель редактируется в реальном времени по принципу HUD: элементы можно перемещать, масштабировать, скрывать и настраивать. | `В КОДЕ / НУЖЕН KX11`. |
| CLUSTER-003 | Карта панели приборов является отдельной независимой картой со своим профилем. | `В КОДЕ / НУЖЕН KX11`. |
| CLUSTER-004 | Нужны как цифровые, так и аналоговые варианты спидометров/тахометров; целевой каталог — около 10 вариантов каждого типа. | `ТРЕБОВАНИЕ`. |
| CLUSTER-005 | Визуальные ориентиры: современные панели BMW, Mercedes-Benz и Rolls-Royce; копировать уровень качества и композицию, а не товарные знаки/закрытые ассеты. | `ТРЕБОВАНИЕ`. |
| CLUSTER-006 | Последнее решение: оставить пять новых вариантов панели и удалить прежние варианты из выбора. | `ТРЕБОВАНИЕ`; перечень пяти фиксируется согласованными макетами. |
| CLUSTER-007 | Все пять вариантов модульные. В любом варианте можно убрать отдельный элемент: например спидометр, цифру скорости внутри него, либо добавить слева информационный блок. | `ТРЕБОВАНИЕ`. |
| CLUSTER-008 | Штатные нижние «крылья» KX11 нужно визуально маскировать фоном, потому что перекрасить прошивочные элементы нельзя. | `ТРЕБОВАНИЕ`. |
| CLUSTER-009 | Фон панели настраивается отдельно: сверху чёрный, снизу выбираемый пользователем цвет, регулируется размер/глубина чёрной зоны и переход градиента. | `ТРЕБОВАНИЕ`. |
| CLUSTER-010 | Геометрия и безопасные зоны соответствуют фактической панели KX11; прошивочные участки не должны конфликтовать с нашими элементами. | `ТРЕБОВАНИЕ`. |
| CLUSTER-011 | Скорость, обороты и другие быстрые параметры должны иметь минимальную задержку, сравнимую с переданным референсным дашбордом. | `ТРЕБОВАНИЕ`; измерять задержку, не оценивать только визуально. |
| CLUSTER-012 | Архитектура телеметрии выбирается по принципу максимальной скорости без перегрузки: быстрые сигналы не ждут медленных, тяжёлые данные не должны блокировать UI. | `ТРЕБОВАНИЕ`; допускается один транспорт с разными частотами/очередями данных. |
| CLUSTER-013 | Пользователь должен сначала одобрить макеты панели; сборка APK без одобрения дизайна запрещена, кроме отдельной прямой команды. | `ТРЕБОВАНИЕ`. |
| CLUSTER-014 | Зафиксированные варианты 11–15: **Slate Horizon** — два аналоговых прибора и центральная карта; **Glacier Map** — цифровая скорость, горизонтальный RPM и карта; **Aerowave** — зеркальные дуги; **Steel Vector** — цифровая скорость и вертикальный RPM; **Continuum** — левая полукруглая шкала и отдельный правый навигационный блок. | `В КОДЕ / НОВЫЕ МАКЕТЫ НЕ СОГЛАСОВАНЫ`: сохранён прежний набор; его наличие не подтверждает соответствие новым требованиям и отклонённым эскизам 04.09.2026. Действуют `CLUSTER-019…CLUSTER-021`, финальная композиция требует отдельного одобрения. |
| CLUSTER-015 | Каждый из пяти вариантов хранит собственные положение, размер, слой, видимость, прозрачность, стиль и состав модулей; переключение и миграция не сбрасывают пользовательскую конфигурацию. | `В КОДЕ / НУЖЕН KX11`. |
| CLUSTER-016 | В аналоговом приборе независимо скрываются фон, шкала, цифры, стрелка, цифровое значение и единица; в цифровом — фон, единица и линия значения. Информационный блок имеет три независимо выбираемые строки. | `В КОДЕ / НУЖЕН KX11`. |
| CLUSTER-017 | Включённая карта панели приборов запускается на холодном старте самой панели без предварительного входа в настройки Natro. Панель должна создать Binder endpoint до публикации первой `TextureView` surface и повторно передать сохранённый lease после подключения Navigator. | `ЧАСТИЧНО ЗАМЕНЕНО CLUSTER-018`: ранний endpoint и сохранённый lease остаются обязательными, но аппаратный журнал 04.09.2026 показал, что ожидание внешнего запуска и одного callback `SurfaceTextureListener` не гарантируют холодный старт; требуется `GATE-009/GATE-043`. |
| CLUSTER-018 | После reboot, QuickBoot, замены пакета или обычного перезапуска Natro включённая панель и её карта запускаются тем же автоматическим lifecycle-путём, что и HUD, без открытия настроек и без `force-stop` собственного пакета. Автоматический путь напрямую переключает DIM, будит дисплей и запускает `InstrumentPanelActivity`; Settings-only внешний handoff не участвует. Если Android 9 уже сообщает `TextureView.isAvailable()`, но пропустил начальный `SurfaceTextureListener`, панель обязана сама получить текущий `SurfaceTexture`, создать валидный `Surface` и опубликовать lease. Если Navigator отверг холодное подключение `OffscreenMapWindow`, Natro ограниченно повторяет тот же живой producer с новой generation и экспоненциальной задержкой; старый/отозванный lease не воскресает. | `ОШИБКА НА 2.7.7` 05.09.2026: HUD подключился в 14:28:15, cluster lease появился только после открытия SettingsHubActivity в 14:29:22. Ранее внесённые direct launch и Surface-retry остаются; проверяется недостающий вызов восстановления из обычного integration host, `GATE-043` открыт. Дополнение 07.09: в 2.8.1 cluster lease и attach уже появляются до настроек; вечером первая сессия Navigator оборвалась, следующий успешный attach зафиксирован после HOME. Устойчивый автозапуск не принят. Ручной Settings-only handoff в 18:13:45 по-прежнему принудительно завершил пакет Natro; это отдельный от launchCold механизм. Техническое исключение для Settings-only внешнего handoff заменено CLUSTER-023 от 07.09.2026; наличие lease не является приёмкой видимости всей панели (CLUSTER-024). |
| CLUSTER-019 | Панель приборов и экран магнитолы — разные физические экраны. Новые макеты разрабатываются именно для водительского дисплея KX11, с сохранением штатных неизменяемых элементов, их состава и безопасных зон; композиция экрана магнитолы не принимается как макет приборки. | `ТРЕБОВАНИЕ / НОВЫЕ ЭСКИЗЫ ОТКЛОНЕНЫ 04.09.2026`; сохраняются модульность пяти вариантов и фон `CLUSTER-006…CLUSTER-010`. |
| CLUSTER-020 | Новые варианты должны опираться на изученные реальные автомобильные приборные панели, естественно включать карту и другие информационные данные и существенно отличаться друг от друга композицией. Нельзя сводить все варианты к одной карте или менять обязательные штатные элементы. | `ТРЕБОВАНИЕ`; новые эскизы 04.09.2026 пользователем не приняты, `GATE-047`. |
| CLUSTER-021 | Последний конкретный визуальный ориентир адаптации — изображение пользователя `https://mobile-review.com/all/wp-content/uploads/2021/04/06-19.jpg`. Геометрия и пропорции колодцев должны соответствовать этому изображению при адаптации к реальному экрану KX11; произвольная замена формы не считается выполнением. | `ТРЕБОВАНИЕ / НУЖНО СОГЛАСОВАНИЕ МАКЕТА`; ссылка фиксирует источник, текущий аудит не заменяет отдельный просмотр и визуальное сравнение. Сборка исправления парктроников не является одобрением нового дизайна. |
| CLUSTER-022 | Автоматическое восстановление включённой приборки входит также в обычный запуск integration host, его восстановление watchdog и окончание lifecycle-паузы. Нельзя полагаться только на BootReceiver и открытие настроек. Повторный вызов сохраняет единственного launcher/живую Activity; переключения DIM выполняются вне main thread, без остановки Natro и его ANCS. | `В ПОДПИСАННОЙ 2.7.8 / НУЖЕН KX11`: вызовы из host добавлены и компиляция/CI пройдены; дополняет CLUSTER-018 / GATE-043. |

| CLUSTER-023 | Ручной запуск и повторное открытие приборки сохраняют процесс Natro, HUD, ANCS и фоновые сервисы. Запрещены self-force-stop, ожидание готовности Navigator и внешний перезапуск всего пакета. Переиспользуется выделенная Activity/task приборки; при необходимости удаляется только её устаревшая задача. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.2 / НУЖЕН KX11` 07.09.2026 по прямому «Переводи»: заменяет Settings-only технический handoff в CLUSTER-018; прежняя автоматическая последовательность DIM и параметры дисплея сохраняются. GATE-059 открыт. |
| CLUSTER-024 | Автозапуск восстанавливает всю приборку, а не только карту: существование Activity/Surface lease не считается видимостью. Проверяются выбранный дисплей, прикрепление и видимость окна, lifecycle STARTED и первый draw; RESUMED/focus не обязательны на Android 9. При boot/QuickBoot/восстановлении host повторно подтверждается DIM-режим даже при сохранившейся Activity; скрытый или устаревший task восстанавливается ограниченно. Нет запуска на другом дисплее при отсутствии выбранного, повторные запросы объединяются, отключение/новая попытка отменяют старые callbacks, token commit не блокирует UI. Причины пропуска, DIM readback, Activity/display/окно и исчерпание попыток попадают в журнал, включая ранний старт. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.2 / НУЖЕН KX11` 07.09.2026: пользователь уточнил, что при загрузке не появилась вся приборка. В старом коде isActive проверял только существование Activity и пропускал DIM/запуск; точная физическая причина эпизода по прежнему журналу не доказана. GATE-043/059 открыты. |
| CLUSTER-025 | Каталог приборки содержит независимые размещаемые аналоги всех навигационных элементов HUD, для которых приборка уже получает исходные данные. В частности, «Карточка ближайшего манёвра» с исходным синим знаком доступна отдельной записью и не требует включать составной «Маршрутный блок». Аудит не создаёт дубликаты уже самостоятельных карты, сводки маршрута и прогноза пробки; миграция прежних пресетов сохраняет составной блок и пользовательские элементы. Каждый новый элемент скрывается без свежего маршрутного состояния и использует тот же атомарный snapshot/command-card, что HUD. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.4 / НУЖЕН KX11` 10.09.2026; каталог и renderer дополнены, GATE-064. |
| CLUSTER-026 | Включение, перенос на водительский дисплей, повторное открытие и выключение приборки Natro сверяются именно с mNavi. Отключение является симметричным завершением поколения: отменяет ожидающие launch/retry callbacks, отзывает Surface lease, завершает только Activity/task приборки, возвращает штатный DIM-режим и не оставляет невидимую панель, карту или поздний повторный запуск. Оно не завершает процесс Natro, HUD, ANCS и медиаканал. Включение после полного выключения создаёт одно новое поколение без наследования старого token/surface. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.4 / НУЖЕН KX11` 10.09.2026: добавлена отдельная admission-generation граница Surface, повторная проверка durable enabled перед запуском endpoint и завершение только panel task; уточняет CLUSTER-018/022…024, GATE-066. |

## 5.1 Панель штатной вкладки DIM

| ID | Требование | Статус / критерий |
|---|---|---|
| DIM-001 | Отдельная настраиваемая панель открывается на дисплее водителя в штатной вкладке «Навигация» и управляется прокруткой и подтверждением на руле. | `В КОДЕ / НУЖЕН KX11`. |
| DIM-002 | В панель добавляются сохранённые маршруты, приложения, функции автомобиля, сценарии умного дома, звонки и Android Intent; порядок действий редактируется. | `В КОДЕ / НУЖЕН KX11`. |
| DIM-003 | Настраиваются координаты, размер панели и строк, число видимых строк, отдельные шрифты, иконки, внутренние отступы, интервалы, цвета, рамка и прозрачность. Пользовательские параметры оформления применяются при отключённом точном пресете mNavi. | `В КОДЕ / НУЖЕН KX11`. |
| DIM-004 | Панель автоматически уступает дисплей mNavi, штатному звонку, медиаменю, другой DIM-вкладке и выключенному экрану; при недоступности ECARX API мост восстанавливается в фоне без блокировки Natro. Полная приборная панель Natro не является конфликтом: меню экрана водителя обязано открываться поверх неё и оставаться управляемым кнопками руля. | `В СОСТАВЕ ПОДПИСАННОЙ 2.7.6 / НУЖЕН KX11`: собственная instrument-панель удалена из conflict-policy и controller-gate, реальные внешние конфликты сохранены. Требуется `GATE-038`. |
| DIM-005 | Для действий умного дома меню экрана водителя показывает рядом с названием актуальное состояние из той же явной `stateBinding`, что и HOME/панель водителя: включено/выключено, положение, температура или другое значение с единицей. Недоступное устройство помечается «Недоступно», устаревшее значение — символом обновления, а отсутствие подтверждённого значения — «Нет данных»; последнее старое значение не выдаётся за текущее. Статус обновляется без сброса выбранной строки и не блокирует выполнение действия. | `В СОСТАВЕ ПОДПИСАННОЙ 2.7.6 / НУЖЕН KX11`: overlay подписан на общий connector listener, очищает состояние при смене сервиса и обновляет правую подпись строки без сброса выбора. Требуется `GATE-039`. |
| DIM-006 | Точный пресет оформления меню повторяет mNavi 2.0, включая цвета: прозрачная подложка `#00FFFFFF`, обычный текст/заголовок `#FF6C7984`, выбранная строка `#FF197BC5`, её текст `#FFFFFFFF`; заголовок 14 sp по центру, строки 24 sp bold с отступом 8 dp, скругление выбранной строки 6 dp, без внешней рамки, иконок и счётчика позиции. Старые конфигурации автоматически переходят на этот пресет, а сохранённые пользовательские цвета, рамка и отступы не влияют на него. | `В СОСТАВЕ ПОДПИСАННОЙ 2.7.6 / НУЖЕН KX11`: значения сняты с исполняемых ресурсов и реализации mNavi 2.0, закреплены константами renderer-а и schema-v2 migration. Требуется `GATE-040`. |

## 6. Natro: запуск, производительность и базовый интерфейс

| ID | Требование | Статус / критерий |
|---|---|---|
| NATRO-001 | Ускорить холодную загрузку Natro и убрать длительный период тормозов после старта. | `ОШИБКА`; измерять от подачи питания до готовности UI/телеметрии. Разбор 07.09 повторно фиксирует старые watchdog-стеки от 04.09: 8 002 мс с issueLaunchToken/commit/fsync и 9 830 мс с загрузкой иконок в AppsAdapter.getView. Оба синхронных main-thread пути сохраняются в исходнике 2.8.1; эти стеки не являются доказательством её падения 07.09. |
| NATRO-002 | Не допускать чёрного экрана при первой загрузке и зависания на логотипе. | `ОШИБКА`. |
| NATRO-003 | Тяжёлые подсистемы запускаются параллельно там, где это безопасно; единственный владелец BLE и публикация UI-состояния сохраняют последовательность. | `ТРЕБОВАНИЕ`. |
| NATRO-004 | HUD/панель/медиа не должны перегружать hot path; частоты обновления и перерисовки ограничиваются фактическим изменением данных. | `ТРЕБОВАНИЕ`. |
| NATRO-005 | В статус-баре корректно определяются активная SIM и LTE/2G без обязательной перезагрузки. | `ОШИБКА`. |
| NATRO-006 | Иконка Bluetooth показывает состояние подключения и ANCS; иконка Wi‑Fi соответствует согласованному iOS-подобному стилю. | `ТРЕБОВАНИЕ`. |
| NATRO-007 | Заряд iPhone передаётся точным процентом, а не округлением по 5%. | `ТРЕБОВАНИЕ`. |
| NATRO-008 | Два независимо настраиваемых порога уведомления о низком заряде используют точный процент. | `ТРЕБОВАНИЕ`. |
| NATRO-009 | Последняя цветовая корректировка: при заряде ниже 20% батарея уже красная, а не жёлтая. | `ТРЕБОВАНИЕ`; заменяет прежнюю цветовую градацию для этой зоны. |
| NATRO-010 | Скрытие системных иконок, часов, BT и других выбранных элементов действительно применяется и восстанавливается. | `ОШИБКА`. |
| NATRO-011 | Для медиаплитки есть отдельное скрытие play/pause; прогресс поддерживает прямое перемещение. | `ТРЕБОВАНИЕ`. |
| NATRO-012 | Нужны любимые маршруты/кнопки маршрутов, триггер потери маршрута и геофильтр, где это технически возможно. | `ТРЕБОВАНИЕ`. |
| NATRO-013 | Иконки и элементы не должны показывать пользователю технические состояния «без лицензии», если функция доступна штатно. | `ТРЕБОВАНИЕ`. |
| NATRO-014 | Автоматическое восстановление специальных возможностей после загрузки выполняется без повторного Toast «Разрешения получены автоматически». Уже включённый компонент в полном или сокращённом Android-формате не переписывается и не считается новым разрешением. | `ОШИБКА` подтверждена фото 01.09.2026; исправление в коде, нужен холодный старт KX11 и два входа в настройки. |
| NATRO-015 | Повторное создание информационных плиток и других UI-потребителей не должно бесконтрольно расходовать лимит слушателей значений коннекторов. Плитки используют один мультиплексированный upstream-listener на экземпляр `WidgetService`, каждый прямой владелец отписывается при смене сервиса/остановке, а исчерпание защитного лимита отклоняет только лишнего подписчика и никогда не бросает исключение в главный поток Natro. | `В КОДЕ / НУЖЕН KX11`: hub и lifecycle-контракты сохранены; прежний `IllegalStateException: Too many connector value listeners` заменён безопасным отказом с диагностикой и unit-регрессией, требуется `GATE-021`. |
| NATRO-016 | Избранные маршруты лаунчера не исчезают и не теряют подписи при повторных snapshot/rebind и нажатии системной кнопки «Домой». Неизменившийся список сохраняет существующую view-иерархию и пользовательское состояние; HOME/Работа и пользовательские точки всегда имеют читаемую подпись под иконкой, а изменение размера иконки не схлопывает строку текста. | `ПОВТОРНАЯ ОШИБКА ПОСЛЕ 2.7.7`: 05.09 пользователь подтвердил периодическое исчезновение после «Домой». В подписанной 2.7.8 дополнен пересчёт проекций после реального layout дочерних view, включая неизменные bounds workspace; добавлена диагностика configured/routeActive/frames/visible без названий точек. Приёмка `GATE-044` остаётся открытой. |
| NATRO-017 | У HUD-виджетов остатка топлива и «Долить» доступны визуальные опции по IMG_8276.jpeg: жёлтый ниже (л), красный ниже (л), общий объём бака (л), режим объёма по умолчанию 64 л либо ручной, скрытие остатка выше порогов и показ «Долить» только в подтверждённом P. Начальный пресет нового профиля — 15/10/64 л; выбранный объём реально участвует в расчёте долива. Настройки общие для топливных виджетов этого HUD, подпись сообщает используемый объём/режим. «Отмена» не меняет состояние, применение обновляет редактор и HUD, экспорт/импорт и обновление APK сохраняют выбор; прежние отдельные параметры действуют до явного применения общих. Недоступное топливо не превращается в ноль или полный объём долива. | `В СОСТАВЕ ПОДПИСАННОЙ 2.7.9 / НУЖЕН KX11`: запрос пользователя 05.09.2026, эталон IMG_8276.jpeg; GATE-051 открыт. |
| NATRO-018 | Каталог и поведение HUD-виджетов сверять с переданным mHUD 6.1, SHA-256 `8ba8da9aea2b6072cd5ec3cb42fc145a82547dc48f5e7b1d9e705cfee9a25d2e`: публиковать таблицу соответствия и оставшихся различий. Наличие enum или отдельного значения не означает готовность составного виджета и всех его режимов. APK, извлечённые ресурсы/код и исходные пользовательские материалы не публиковать. | `АУДИТ 05.09.2026`: таблица [mHUD 6.1](docs/MHUD_6_1_WIDGET_AUDIT_2026_09_05_RU.md); оставшиеся различия открыты, полного паритета не заявляем. |
| NATRO-019 | Поворотники HUD — единый составной модуль, как парный блок mHUD 6.1: одна рамка выбора, общие положение/размер/цвет/видимость, две стрелки по сторонам. Левый и правый сигналы читаются независимо; аварийка показывает обе стрелки в общей фазе. Новое меню предлагает один элемент «Поворотники» вместо двух; сохранённые отдельные элементы совместимы и не удаляются автоматически. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.0 / НУЖЕН KX11`: единый тип TURN_SIGNALS, общая рамка и настройки, две read-only подписки, синхронная фаза аварийки. Старые типы импортируются, новое меню предлагает общий модуль. GATE-056 открыт. |
| NATRO-020 | Все пользовательские настройки цвета в приложении предоставляют визуальный выбор с образцом и прозрачностью; одного текстового поля с HEX-кодом недостаточно. Дополнительный ввод точного кода допустим внутри визуального выбора. Проверка охватывает общий интерфейс, HUD, приборку, навигацию, уведомления и редакторы; сохранение и отмена сохраняют прежнюю семантику. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.2 / НУЖЕН KX11` 07.09.2026; GATE-060 открыт. |
| NATRO-021 | И в каталоге HUD, и в каталоге приборки доступны четыре независимых элемента именно текущей поездки: пробег, длительность, средний расход и средняя скорость, как на `IMG_8327.jpeg`. Пробег/время и расход берутся из публичных текущих trip/ignition данных ECARX, не из одометра или навигационного маршрута. Если SDK не предоставляет отдельную среднюю скорость, она явно определяется как производная текущего пробега и текущей длительности, использует те же поколение/свежесть и скрывается при отсутствии любого операнда. Значения не смешиваются с общей средней статистикой или сохранённой поездкой; неизвестное/устаревшее значение не заменяется нулём. Элементы имеют обычные независимые геометрию, оформление и видимость; существующий элемент расхода мигрирует без дубля. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.4 / НУЖЕН KX11` 10.09.2026: публичный путь `ICar→IHev→ITripData→IDrivingInfo` подключён; pre-callback zero object отвергается, одинаковые callbacks продлевают свежесть, а через 10 минут без callback trip-поля одновременно становятся недоступными на HUD и приборке. Единицы raw distance/time пока являются явно помеченной гипотезой и требуют парного аппаратного замера, GATE-065. |
| NATRO-022 | Пробег и время текущей поездки берутся одной свежей парой из штатных PA-полей «Поездка 2»: `PA_TS_OdometerTripMeter2` и `PA_TS_EDT_time2`. Путь `ITripData.IDrivingInfo` для этих двух элементов запрещён: на KX11 он показал общий пробег автомобиля вместо поездки и нулевое время. В диагностике сохраняются raw, manager ID и format обоих PA-полей; неизвестная/неактивная пара не заменяется нулями. Средний расход продолжает использовать отдельный ignition-сигнал, средняя скорость вычисляется только из этой же пары пробег/время. | `ЗАМЕНЕНО NATRO-024 ПО ФОТО ШТАТНОЙ ПРИБОРКИ / В СОСТАВЕ ПОДПИСАННОЙ 2.8.5` 11.09.2026: пользователь подтвердил, что PA-поля снова дают неверные lifetime-like значения; они запрещены в 2.8.6, исторический GATE-073 не закрыт. |
| NATRO-023 | CPU-нагрузка Natro и совместимого Navigator снижается только без ухудшения качества, быстродействия и функциональности. Запрещено ради оптимизации уменьшать разрешение поверхностей, установленный предел FPS, частоту/свежесть навигационных и автомобильных данных, качество сглаживания, состав слоёв либо точность коллизий. Неизменившиеся данные не должны повторно запускать дорогое измерение/компоновку текста, отражённое сканирование альтернатив и событий, создание одинаковых геометрических объектов или перерисовку HUD; callback источника Trip 2 регистрируется только при фактическом потребителе. Каждый кэш обязан инвалидироваться при изменении содержимого, стиля, палитры, геометрии или route epoch. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.5, УСИЛЕНО В ИСХОДНИКАХ 2.8.6 / НУЖЕН KX11` 11.09.2026: content-bound cache карточки/выносок, прямой Canvas-путь одной строки, fast-path alternatives/events, безаллокционный clipping, дедупликация HUD-телеметрии и demand-gate Trip 2 проверены автоматически; 2.8.6 исключает snapshot-identity churn и два доказанных main-thread I/O/resource hot path. Параметры качества не снижены; числовое снижение CPU не заявляется до GATE-075. |
| NATRO-024 | Четыре элемента текущей поездки должны соответствовать именно штатной строке «Поездка 2» на KX11. Пробег читается из `CarSignalManager.getDstTrvld2()` (Signal ID 30878, native `0x2140789E`) с масштабом 0,1 км; средняя скорость — из `getVehSpdAvgIndcdVehSpdIndcd()` (30957 / `0x214078ED`) с единицей `getVehSpdAvgIndcdVeSpdIndcdUnit()` (30956 / `0x214078EC`). Время формируется из той же свежей пары distance/average speed и показывается целыми завершёнными минутами; на эталоне пользователя 17,4 км и 24 км/ч дают 00:43. Неверные `PA_TS_OdometerTripMeter2`, `PA_TS_EDT_time2` и `ITripData.IDrivingInfo` для distance/time запрещены. Значения одной callback-generation атомарны, устаревшее/неизвестное скрывается, reset/reconnect не подменяется нулём. Стабильные ID элементов сохраняются для миграции раскладок; средний расход остаётся отдельным ignition-сигналом. | `ЗАМЕНЕНО NATRO-026 / АППАРАТНЫЙ ДЕФЕКТ 12.09.2026`. История: `В СОСТАВЕ ПОДПИСАННОЙ 2.8.6 / НУЖЕН KX11` 11.09.2026: typed getters/IDs и эталон 17,4/24→00:43 прошли обычные и защищённый CI; runtime raw/reset проверяет аппаратный GATE-076. |
| NATRO-025 | Неизменившиеся списки полос, светофоров, сегментов пробок и указателей в `HudNavigationState` не оборачиваются новым делегирующим `Collections.unmodifiableList` на каждом 10-Гц snapshot. Renderer хранит одну устойчивую неизменяемую копию и повторно использует её по identity, поэтому глубина вызова `isEmpty()/size()/iterator()` не растёт со временем. Не менее 20 000 последовательных одинаковых навигационных snapshot проходят без `StackOverflowError`; потеря одного ошибочного snapshot не завершает процесс. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.7 / НУЖЕН KX11` 11.09.2026: реализация `593b711`, исполняемый commit `a5cbf6c`; CI выполнил регрессию 20 000 snapshot и защищённую сборку, аппаратная приёмка GATE-081 открыта. |

### 6.1 Пользовательская системная шторка

| ID | Требование | Статус / критерий |
|---|---|---|
| SHADE-001 | Вместо штатной верхней шторки KX11 нужна собственная шторка Natro, открываемая тем же жестом сверху вниз поверх лаунчера и других приложений. | `ОШИБКА НА KX11 02.09.2026`; в 2.6.3 стандартный жест не открывает панель. Исправление нельзя считать готовым до аппаратной проверки. |
| SHADE-002 | Состав и геометрия новой шторки редактируются по принципу лаунчера: пользователь добавляет нужные элементы, перемещает и масштабирует их, меняет порядок, видимость и оформление. | `РЕАЛИЗОВАНО В КОДЕ / НЕ ПРОВЕРЕНО НА KX11`; часы, дата, медиа, яркость, громкость и отдельный каталог действий имеют независимую геометрию/оформление и живой редактор. |
| SHADE-003 | Штатная шторка не должна показываться одновременно с Natro или кратко мигать перед ней. Отключается только доказанно относящийся к шторке компонент ECARX; запрещено вслепую отключать весь SystemUI, системную строку либо автомобильные защитные окна. | `В РАБОТЕ`; диагностика 01.09.2026 определила владельца окна как `ecarx.notificationcenterui`, но точный компонент ещё не установлен. |
| SHADE-004 | Отключение штатной шторки должно быть обратимым: перед изменением сохраняется исходное состояние пакета/компонента, предоставляется отдельная команда восстановления, а при неудачном запуске Natro штатная панель может быть возвращена без сброса магнитолы. | `ЧАСТИЧНО / НУЖЕН АУДИТ KX11`; добавлены read-only `kx11-shade-audit.sh` и строгий exact-component disable/restore, применение заблокировано до получения имени компонента. |
| SHADE-005 | Пользовательская шторка запускается после холодной загрузки, плавно открывается сверху вниз, закрывается обратным жестом/Back и не блокирует сенсор после закрытия. | `ОШИБКА НА KX11 02.09.2026`; после попытки открыть 2.6.3 невидимое окно блокирует все касания внутри Natro. Нужны 50 аппаратных циклов после исправления. |
| SHADE-006 | Новая шторка обязана уступать приоритет штатным окнам 360/парктроника, звонка, критическим автомобильным предупреждениям и выключению экрана; её показ не должен менять существующие правила паузы уведомлений. | `РЕАЛИЗОВАНО В КОДЕ / НЕ ПРОВЕРЕНО НА KX11`; используется общее итоговое удержание камеры и парковочного окна (`NOTIF-009`); очередь уведомлений не получает третьего источника паузы. Нужен тест 360/звонка/критических окон. |
| SHADE-007 | Текущий APK Natro работает как обычное приложение UID `10081`, имеет `SYSTEM_ALERT_WINDOW`, но диагностика сообщает `root_available=false`; поэтому бесшовное отключение ECARX-компонента допускает одноразовую подготовку с root ADB либо установку Natro как привилегированного приложения. Имитация замены через мгновенное закрытие уже открывшейся штатной шторки не считается готовым решением. | `В РАБОТЕ / ИССЛЕДОВАНИЕ`; root ADB с компьютера ранее подтверждён в `DRIVE-003`. |
| SHADE-008 | Закрытая шторка никогда не оставляет полноэкранное touch-окно. Во время распознавания жеста окно остаётся узкой верхней полосой; расширение допускается только после принятого решения открыть. `CANCEL` без достигнутого порога, короткий тап, неудачный свайп, подавление автомобильным окном и закрытие всегда физически возвращают высоту окна к зоне жеста, даже если логическое состояние уже было `closed`. Если KX11 завершает настоящий стандартный свайп событием `CANCEL` после достаточного движения вниз, измеренный жест допускается принять как открытие. | `В КОДЕ ПОСЛЕ ОШИБКИ / НУЖЕН KX11`; `SystemShadeRootLayout` и gesture-policy содержат обработку CANCEL и восстановление узкой области; добавлено после критического аппаратного дефекта 2.6.3. Критерий — 50 неудачных/отменённых жестов и 50 открытий/закрытий без единого заблокированного касания. |

## 7. Уведомления, камера 360 и парктроники

| ID | Требование | Статус / критерий |
|---|---|---|
| NOTIF-001 | Уведомления не теряются и не приходят с многоминутной задержкой из-за общей очереди или залипшей паузы. | `ОШИБКА`. |
| NOTIF-002 | Пауза уведомлений допускается только от двух настроенных источников: 360/парктроники и выбранные пользователем приложения. Общая пауза «при любом overlay» удаляется. | `ТРЕБОВАНИЕ`. |
| NOTIF-003 | При показе 360/парктроника новые уведомления принимаются в очередь, но не перекрывают автомобильное изображение. После закрытия показ возобновляется. | `ОШИБКА`; проверять перекрывающиеся удержания. |
| NOTIF-004 | Если 360 и парктроник создают два удержания, закрытие одного не возобновляет показ преждевременно, а закрытие последнего обязательно снимает паузу. | `ТРЕБОВАНИЕ`; нужен reference-count/token test. |
| NOTIF-005 | Уведомления аккумулятора и внутренние уведомления Natro проходят через надёжный диспетчер и не теряются даже без ANCS. | `ОШИБКА`. |
| NOTIF-006 | Одновременные уведомления показываются FIFO; позиция оверлея может быть зафиксирована. | `ТРЕБОВАНИЕ`; ранее зафиксированный интервал очереди — 1 с на элемент, пока пользователь не изменит. |
| NOTIF-007 | После отключения парктроника показ уведомлений должен продолжаться автоматически, без перезагрузки Natro. | `ОШИБКА / УТОЧНЕНО NOTIF-009`: уведомления должны продолжаться уже после исчезновения графики, даже когда датчики остаются включёнными. |
| NOTIF-008 | Удержание 360/парктроника определяется штатными сигналами KX11: `SwtDispOnAndOffStsResp` 29021, `VisnImgDispModResp` 29043 и прежде всего `PrkgDstCtrlSts` 28995 (`2/3` — активно, `1` — закрыто). Медленный сигнал одного источника не должен преждевременно снять удержание другого. | `ОШИБКА / ЗАМЕНЕНО NOTIF-009`: после закрытия парковочного интерфейса уведомления остаются на паузе до принудительного выключения системы; значения `2/3` не доказывают видимость окна. |
| NOTIF-009 | Пауза от парктроника определяется фактически видимым парковочным окном на основном дисплее, а не включением датчиков или `PrkgDstCtrlSts=2/3`. Источник — штатный список окон ECARX с точным владельцем `com.ecarx.parking`, видимостью и пересечением границ с экраном; UID системного процесса, произвольный overlay, имя похожего пакета и окно на HUD/DIM не являются подтверждением. Закрытие подтверждается повторным свежим снимком. Пользователь отдельно запретил снимать паузу по ограниченному сроку/TTL: время само по себе не означает закрытие. Ошибка чтения является неизвестным состоянием; канал восстанавливается, затем запрашивается фактическое состояние. Возвращённый ECARX повторно тот же массив окон после скрытого `RemoteException` не является свежим подтверждением; проверка идентичности массива сохраняется при переподключении. Независимое подтверждённое удержание камеры 360 и выбранные пользователем приложения сохраняются. Очередь и оставшееся время карточки возобновляются после снятия последнего удержания без выключения парковочной системы. | `В СОСТАВЕ ПОДПИСАННОЙ 2.7.7 / НУЖЕН KX11`; 64 локальные проверки и Android CI `33917088264` прошли; выпускной CI `33918568644` выполнил unit-тесты и сборку 2.7.7; аппаратный `GATE-046` открыт. |

## 8. ANCS и iPhone Helper

| ID | Требование | Статус / критерий |
|---|---|---|
| ANCS-001 | После обновления Natro ANCS должен восстанавливаться без перезагрузки магнитолы и без повторного сопряжения. | `ОШИБКА НА 2.7.7` 05.09.2026: после package replacement в 14:28:05 журнал до 14:30:05 не содержит READY; обычное HFP-подключение не означает готовность ANCS. |
| ANCS-002 | Сохраняется один владелец обратного ANCS GATT-канала; Helper не создаёт конкурирующее второе BLE-подключение после handoff. | `ТРЕБОВАНИЕ`. |
| ANCS-003 | Длительный «тихий» владелец не должен задерживать вход в scan примерно на четыре минуты; повторные ступени поиска должны быть короткими и ограниченными. | `ОШИБКА` 05.09.2026: точные LE advertisements постоянно опережают таймер и не увеличивают счётчик reassert, поэтому зарегистрированный owner не достигает уже предусмотренного retirement. Таймер сам по себе не даёт разрешения создать второго владельца. |
| ANCS-004 | Ошибки `encryption key size is insufficient` и `handle is invalid` должны приводить к безопасному восстановлению, а не вечному зависанию. | `ОШИБКА`. |
| ANCS-005 | Телеметрия iPhone: точная батарея, зарядка, блокировка, тип сети и сигнал обновляются без минутной задержки. | `ОШИБКА`. |
| ANCS-006 | В Natro и Helper есть расширенный журнал этапов подключения, причин backoff/quarantine и экспорта диагностик. | `ТРЕБОВАНИЕ`. |
| ANCS-007 | Экспорт логов на магнитоле должен работать даже при отсутствии стороннего файлового приложения. | `ОШИБКА`. |
| ANCS-008 | Helper сохраняет управление климатом/функциями из Live Activity. | `ОШИБКА` в отдельных сборках. |
| ANCS-009 | Live Activity автоматически активируется только при подключении магнитолы по выбранному Bluetooth и выключается после отключения. | `ТРЕБОВАНИЕ`. |
| ANCS-010 | Взаимодействие с кнопками Live Activity не должно обнулять состояние управления; ограничение iOS на время гашения экрана фиксируется отдельно и не выдаётся за исправляемое Android-кодом. | `ТРЕБОВАНИЕ / ОГРАНИЧЕНИЕ ПЛАТФОРМЫ`. |
| ANCS-011 | Helper определяет LTE/5G/3G/2G только по активной линии мобильных данных (`dataServiceIdentifier`); неактивная SIM с 2G не может переопределять активную LTE/5G, смена data-SIM обновляется сразу. | `В КОДЕ / НУЖЕН IPHONE/KX11`; Helper 70. |
| ANCS-012 | Natro остаётся авторитетным источником состояния HFP/A2DP/PBAP; Helper не сбрасывает глобальный Bluetooth, не удаляет системную пару и не подменяет идентичность телефона ради восстановления ANCS. | `ТРЕБОВАНИЕ`; проверять один видимый телефон и один владелец ANCS. |
| ANCS-013 | Внутри одной проверенной BLE-эпохи восстановление соединения сбрасывает временную аутентификацию и подписки, сохраняя уже загруженный проверенный enrollment snapshot до завершения эпохи. Ошибка GATT не должна превращаться в ложное требование повторного сопряжения. Новая эпоха заново загружает запись вне main thread и проверяет выбранную пару и обе установки; доверие не расширяется. | `В ПОДПИСАННОЙ 2.7.8 / НУЖЕН KX11`: RESET_SESSION_STATE теперь очищает handshake отдельно от enrollment snapshot; новая эпоха/остановка сохраняют полный reset. В старом логе transient C4 error сменялся ложным no exact enrollment record. |
| ANCS-014 | При выключении/возврате Bluetooth во время любого этапа установления ANCS терминальное завершение текущего GATT должно освобождать общий STARTING. Автоматическое и ручное восстановление запускают свежую эпоху после подтверждённого owner=0 и drain; не остаются в бесконечном «запускается», не очищают сопряжение и не создают второго владельца. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.3 / НУЖЕН KX11` 08.09.2026: журнал показывает WAIT_RADIO + terminal в 08:08:01, radio=true в 08:08:19 и отсутствие нового запуска до ручного recovery в 08:12:58. Три сценария воспроизвели STARTING на прежнем коде; аппаратная приёмка GATE-061 открыта. |

## 9. Яндекс Музыка и управление медиа

| ID | Требование | Статус / критерий |
|---|---|---|
| MUSIC-001 | Задержка автозапуска из настройки должна соответствовать реальному времени. При выбранных 3 с воспроизведение не должно начинаться через 1–3 минуты. | `ОШИБКА`. |
| MUSIC-002 | Предварительный запуск Яндекс Музыки выполняется в фоне без открытия Activity/интерфейса приложения. | `ТРЕБОВАНИЕ`. |
| MUSIC-003 | Само приложение Яндекс Музыки не должно самопроизвольно открываться при загрузке магнитолы. | `ОШИБКА`. |
| MUSIC-004 | Безопасный prewarm не отправляет PLAY раньше пользовательской задержки; в момент запуска используется готовая media session. | `ТРЕБОВАНИЕ`. |
| MUSIC-005 | После старта воспроизведение не должно сразу переходить на паузу из-за конкурирующих media-button попыток. | `ОШИБКА`. |
| MUSIC-006 | Кнопки руля и управление медиа становятся доступны быстро и не ждут инициализацию HUD-карты или других тяжёлых подсистем. | `ОШИБКА В 2.6.8 НА KX11`: пользователь повторно подтвердил ощутимую задержку кнопок руля; код прямой отправки включён начиная с 2.6.9 (`MUSIC-010`); аппаратный `GATE-017` остаётся открытым. |
| MUSIC-007 | Реализацию сравнивать с предоставленными `mSaver 2.6/2.7 HOME`, используя только допустимое исследование поведения. | `ТРЕБОВАНИЕ`. |
| MUSIC-008 | Лог запуска содержит время boot/unlock, prewarm, обнаружения сервиса/session, первой команды PLAY и фактического состояния playback. | `ТРЕБОВАНИЕ`. |
| MUSIC-009 | Запуск выполняется через целевую MediaSession Яндекс Музыки; запрещены глобальные media-key команды, которые могут запустить или поставить на паузу другой активный проигрыватель. Поиск сессии ограничен тайм-аутом и не блокирует HOME. | `ОШИБКА` в прежних сборках; текущий путь нужен проверить по временному логу KX11. |
| MUSIC-010 | Каждое нажатие предыдущего/следующего трека и play/pause на руле передаётся активной MediaSession без накопления в общей очереди, ожидания запуска карты, HUD, панели приборов, ANCS или фонового поиска сессии. Повторные нажатия не должны исполняться пачкой с задержкой. | `В КОДЕ 2.6.9 / НУЖЕН KX11`: accessibility key-filter отправляет команду прямо в заранее выбранную точную MediaSession; поиск сессии и запись диагностик вынесены из пути нажатия. Если точной сессии нет, событие остаётся штатной системе. Требуется `GATE-017`. |
| MUSIC-011 | Виджет громкости HUD показывает реальные деления системной медиагромкости, а не проценты и не обратный пересчёт из процентов; содержит иконку динамика (mute при нуле). В работе появляется только после фактического изменения громкости, затем скрывается после короткого интервала от последнего изменения. Первый снимок/запуск, повтор одинакового значения и смена трека не вызывают и не продлевают показ. В редакторе элемент остаётся видимым/выбираемым. | `В СОСТАВЕ ПОДПИСАННОЙ 2.7.9 / НУЖЕН KX11`: запрос и IMG_8277.MOV, 05.09.2026; начальная длительность 2 с, GATE-052 открыт. |
| MUSIC-012 | Медиаэлементы HUD скрываются при остановке/паузе воспроизведения, в том числе вызванной телефонным звонком, и возвращаются только при реальном возобновлении. Обложка, общий текст, название, исполнитель, альбом, приложение и таймер используют одну политику; редактор остаётся видимым. Громкость имеет отдельный краткий показ MUSIC-011. Не отправлять PLAY при завершении звонка и не уничтожать media session/настройки. | `В СОСТАВЕ ПОДПИСАННОЙ 2.7.9 / НУЖЕН KX11`: в переданном mHUD подтверждено условие is_playing, а не самостоятельный источник состояния звонка. Сценарий реального звонка проверяет GATE-054; сохранённое playing=true само по себе не является доказательством отсутствия звонка. |
| MUSIC-013 | В режиме MConfig «кнопки мультимедиа» физические previous/next/play-pause обслуживаются отдельным ограниченным каналом Natro. Вход кнопки, команда точной MediaSession, подбор сессии и диагностическая запись не используют одну очередь: медленные HUD/карта/приборка/ANCS, сканирование сессий или запись файла не задерживают уже принятую команду. В очереди команд нет неограниченного FIFO: команда старше заданного срока не исполняется поздно, после закрытия/переподключения старое поколение очищается, один DOWN даёт не более одной команды, повторный DOWN и соответствующий UP не дублируют её. Задержки распознавания SRC в MConfig не приписываются обычным next/previous из media-ветки. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.4 / НУЖЕН KX11` 10.09.2026: route/session callbacks, TransportControls и журнал вынесены на три разные bounded очереди; источник до accessibility callback и Binder самого проигрывателя остаются аппаратными границами, GATE-067. |
| MUSIC-014 | После длительной работы медиакнопки не должны начинать ждать зависшую команду или устаревшую MediaSession. Если Binder вызов проигрывателя остаётся in-flight дольше 750 мс, новое нажатие не ставится за ним: точный route инвалидируется, запускается refresh, а событие возвращается штатному Android media dispatcher без позднего исполнения пачкой. Потерянный vendor callback активных сессий восстанавливается лёгким refresh раз в 2 минуты на resolver-потоке, не при каждом нажатии. Из доказанных watchdog main-stalls синхронный `SharedPreferences.commit` boot receiver заменяется неблокирующим сохранением, а PackageManager/icon/uninstall work каталога приложений выполняется до `GridView.getView` на фоновом catalog executor. Это не подменяет аппаратное измерение задержки до accessibility callback и внутри проигрывателя. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.6 / НУЖЕН KX11` 11.09.2026: bounded queue, Binder-stall fallback, periodic refresh и main-hot-path аудит прошли обычные и защищённый CI; аппаратный GATE-079 открыт. |

## 10. Круиз-контроль и ограничитель скорости KX11

| ID | Требование | Статус / критерий |
|---|---|---|
| DRIVE-001 | В перспективе включать/выключать лимитер и круиз-контроль со штатной ГУ и задавать выбранную скорость, сохраняя штатную индикацию приборки/HUD. | `ТРЕБОВАНИЕ / ИССЛЕДОВАНИЕ`. |
| DRIVE-002 | Любая запись в шину допускается только после доказанного безопасного протокола, проверки модели/года и обратимого стендового теста. | `ЗАБЛОКИРОВАНО` до подтверждения команд. |
| DRIVE-003 | Для диагностики доступен root ADB через компьютер; отсутствие app-level root не считать окончательным ограничением. | `ПОДТВЕРЖДЕНО`. |

## 10.1 Цифровой справочник прошивки Geely

| ID | Требование | Статус / критерий |
|---|---|---|
| KNOW-001 | Повторно разобрать все доступные дампы и логи прошивки Geely и создать полноценный цифровой справочник проекта: какие функции автомобиля существуют, через какие компоненты и API читаются и управляются. Особый приоритет — функции, чей механизм пока не установлен. | `В РАБОТЕ`; опубликована редакция 1.0 [базы знаний](GEELY_KX11_KNOWLEDGE_RU.md) и её каталоги из коммита `a2174b7`. Указаны охват, ограничения и 14 открытых вопросов. Полнота всех механизмов и аппаратная проверка не объявлены завершёнными; `GATE-048` открыт. |
| KNOW-002 | Справочник хранится в публичном `AGKulikov/Status` рядом с `PROJECT_REQUIREMENTS_RU.md`, содержит ссылки на требования и обновляется при новых доказательствах и исправлениях. | `ПРОВЕРЕНО ПО АРТЕФАКТУ` для размещения: корневой [GEELY_KX11_KNOWLEDGE_RU.md](GEELY_KX11_KNOWLEDGE_RU.md) опубликован рядом с реестром (`REL-016`). Ранее намеченное имя `GEELY_KX11_DIGITAL_MANUAL_RU.md` заменено фактическим именем опубликованного документа. Актуализация продолжается; ограничения `REL-008` сохраняются. |
| KNOW-003 | Для каждого механизма справочник различает подтверждённый факт, гипотезу и неизвестное; фиксирует версию/компонент, источник в дампе/логе, точку входа, единицы и значения, ограничения и результат реальной проверки. Включение подсистемы не принимается за доказательство отображения её UI. | `КРИТЕРИЙ ИСПОЛНЕНИЯ KNOW-001`; парковочная ошибка `NOTIF-008/NOTIF-009` — обязательный пример такого разграничения. Команды движения остаются под `DRIVE-002`. |
| KNOW-004 | Вести расширяемую матрицу охвата всех систем целевого Geely KX11 и журнал исследования. Для каждой системы фиксировать подтверждение наличия оборудования и ECU/владельца, имеющиеся и отсутствующие источники, состояния и команды, путь доступа из ГУ, условия/ограничения, способ независимого подтверждения и следующий недостающий факт. Различать неизвестное наличие, неизученную область и недоступный в точно исследованной области путь. Прежние 14 открытых вопросов сохраняются как приоритетная очередь и не считаются исчерпывающим перечнем. Сначала использовать уже полученные дампы/логи; новые данные запрашивать только для конкретного зафиксированного пробела. | `В РАБОТЕ`; подготовлены [матрица охвата](docs/geely-kx11/research-2026-09-05/COVERAGE_RU.md), [журнал исследования](docs/geely-kx11/research-2026-09-05/RESEARCH_LOG_RU.md) и [план недостающих данных](docs/geely-kx11/research-2026-09-05/DATA_PLAN_RU.md). Первичный каталог деклараций и отдельный аудит нулевых значений расширяют доказательную базу, но не подтверждают полноту всех систем, наличие конкретного оборудования или физическое исполнение команд; `GATE-048` остаётся открытым. |
| KNOW-005 | Продолжать доскональный разбор относящегося к задаче доступного корпуса до исчерпания его содержимого; публикация промежуточных результатов не является завершением исследования. Сначала исчерпывать уже полученные файлы, затем для конкретно установленного пробела подготовить адресный скрипт досбора недостающих файлов на macOS и инструкцию запуска. Итог фиксирует точные источники, SHA-256, область проверки, проверенные результаты и статусы недостающих/недоступных данных; количество записей и файлов не превращается в процент понимания автомобиля. | `В КОДЕ / НУЖЕН KX11`; исходники и49 офлайн-проверок адресного сборщика готовы, дальнейшее исследование продолжает `KNOW-004`. Инструкция и исходники сборщика — [tools/geely-macos-collector/README_RU.md](tools/geely-macos-collector/README_RU.md); `GATE-049` открыт. Исчерпание доступных материалов не закрывает аппаратные вопросы и `GATE-048`. |

## 11. Текущие обязательные проверки перед следующим APK

Актуальное дополнение 07.09: [разбор запуска и завершений 2.8.1](docs/STARTUP_LOG_AUDIT_2026_09_07_RU.md). Подтверждены ручной self-force-stop и повторное пересоздание HUD; причина отдельного отключения Navigator в 18:08:50 неизвестна. Старые watchdog-стеки отделены от событий 07.09. GATE-007/009/021/043 остаются открытыми; анализ не является исправлением или аппаратной приёмкой.

| ID | Проверка | Ожидаемый результат |
|---|---|---|
| GATE-001 | Java-тест единиц камеры | MapKit `60/3.6 → 60`, `25 → 90`; HUD `KPH/MPH/MPS` нормализуются. |
| GATE-002 | Сравнение Navigator dex | Новый `classes19.dex` содержит `CameraSpeedNormalizer`, `RouteTurnMapLayer` и настройки направления камеры. |
| GATE-003 | Boundary baseline | В Navigator меняются только разрешённые manifest/hooks/dex entries. |
| GATE-004 | Подпись обновления | Для каждого реально выдаваемого APK пакет и сертификат совпадают с предыдущим нашим опубликованным APK того же приложения. У Natro versionCode строго возрастает; для 2.7.7 сравнение выполняется с 2.7.6 / 208021309. Неизменённый Navigator не пересобирается только ради номера Natro. |
| GATE-005 | Проверка на KX11 | Светофоры/секунды, полосы сбоку, 60/90, единый знак, отсутствие дублей, направление, штатные названия улиц по MAP-024, стрелки поворотов, fixed zoom, верх окна и левая кнопка. |
| GATE-006 | Честный отчёт | Для каждого пункта отдельно указать: проверено автоматически, проверено на KX11 или ещё не проверено. |
| GATE-007 | Длительная стабильность Navigator | По 30 минут без маршрута и с маршрутом, три возврата из фона; нет завершения bridge, исчезновения окна или возврата на HOME. |
| GATE-008 | Тихое восстановление accessibility | После холодной загрузки и двух входов в настройки разрешение действует, success Toast accessibility не появляется. |
| GATE-009 | Холодный старт карты панели | После перезапуска Natro/Navigator карта появляется на панели без единого входа в настройки; повторная публикация surface после изменения размера также работает. |
| GATE-010 | Длительное отсутствие мерцания HUD/панели | HUD и панель по отдельности работают не менее 30 минут без пустых/чёрных кадров с маршрутом и без маршрута; изменение позиции, пробок и surface не пересоздаёт renderer. |
| GATE-011 | Видимые штатные стрелки поворотов | На реальном маршруте видны не менее трёх последовательных стрелок штатного стиля непосредственно на актуальной полилинии; положение соответствует манёврам, после завершения маршрута стрелки очищаются. |
| GATE-012 | Штатные названия улиц MapKit | На HUD и панели приборов подписи имеют штатный вид Яндекса, следуют изгибу дорог, масштабируются настройкой, не заменяются отдельными bitmap-карточками и остаются читаемыми поверх/около линии маршрута. Проверить с маршрутом и без него, в обычном и прозрачном режиме «Только дороги». |
| GATE-013 | Оформление стрелок поворотов | Для HUD и панели приборов отдельно проверить сохранение и применение двух разных цветов, толщины обводки, длины тела 10/50/100/250% и размера треугольного наконечника 10/50/100/250%. Изменение длины не меняет установленный размер наконечника, изменение наконечника не меняет длину; ширина тела и толщина обводки не меняются. При изменении толщины маршрутной линии ширина стрелки следует за ней. Сброс цвета возвращает штатный цвет Яндекса. |
| GATE-014 | Сектор направления и компактный/составной знак камеры | Для HUD и панели приборов отдельно проверить сохранение и применение разных длины, ширины основания, цвета и прозрачности сектора. При изменении ширины обе крайние точки основания расходятся поперёк направления, но вершина и продольная дальность не двигаются; при изменении длины ширина основания сохраняется. Обычная камера с известной скоростью — один компактный круг с числом без маленькой камеры и большого прозрачного поля. На одной физической камере «контроль полос + скорость» должен появиться один составной знак из штатной синей пластины и круга скорости, как на `IMG_8208.jpeg`, без мини-камеры на круге и без второго соседнего маркера. Для двунаправленной камеры видны оба сектора. Камера без скорости сохраняет один штатный знак камеры. На масштабах 50/75/100% число скорости, красная окантовка и штатная пластина остаются чёткими, а фактический размер и collision-рамка уменьшаются вместе с ползунком. |
| GATE-015 | Изменение размеров HUD-карты без растягивания | Последовательно изменить только ширину, только высоту и обе стороны HUD-карты. После каждого изменения геометрия дорог, подписи, курсор и маршрут перекомпонованы новым viewport, круги остаются кругами; старый кадр не растянут, пустого/чёрного кадра и мерцания нет. Повторить во время активного маршрута. |
| GATE-016 | Верх окна и двусторонняя кнопка режима | В оконном режиме сравнить верхний край карты, карточку манёвра и правые элементы с `IMG_8199.jpeg`/`IMG_8200.jpeg`, затем с `IMG_8215.jpeg`/`IMG_8216.jpeg`: повторного системного отступа нет в свободном режиме и при активном ведении ни сразу, ни после 30 с и нескольких перестроений Guidance. После каждого из 10 тапов одна кнопка появляется в одной и той же координате слева непосредственно под дорожным событием и Алиской/голосом; не попадает на карточку манёвра и не прыгает при смене режима. Нажать её окно→полный экран, снова тапнуть карту и той же кнопкой выполнить полный экран→окно. Справа сверху и поверх дороги дубликатов нет; после автоскрытия штатный блок и карта сохраняют работу. |
| GATE-017 | Задержка кнопок музыки на руле | После холодной загрузки, во время запуска HUD/панели и после полного прогрева выполнить по 10 нажатий previous/next/play-pause. В журнале для каждого нажатия сопоставить время входного ECARX-события, выбора MediaSession, отправки команды и изменения playback/metadata; команды не копятся, не меняют чужой проигрыватель и визуально выполняются без ощутимой задержки. |
| GATE-018 | Свободная раскладка и хвостики | На загруженном перекрёстке с табличкой полос, минимум двумя светофорами и камерой проверить HUD и панель при движении, повороте и двух уровнях zoom. Полосы и светофоры выбирают разные свободные стороны, остаются внутри viewport и не складываются в одну кучу; фиксированная камера остаётся центром на своей координате маршрута, а подвижные карточки обходят её. Каждый светофор расположен сбоку, его хвост указывает на собственную точку маршрута. Штатная табличка полос также имеет хвост, который при переносе меняет сторону и остаётся привязан к `RoutePosition`. Сверить с `IMG_8210.png`, `IMG_8206.jpeg`, `IMG_8214.jpeg` и `IMG_8219.jpeg`; отсутствие хвоста или смещение камеры с точки — провал. |
| GATE-019 | Повторная сверка приоритетов всех слоёв | Составить фактическую таблицу штатного порядка Navigator 30.3.0 и порядка независимых карт Natro после `MAP-030…033`; проверить автоматический режим и крайние значения ручного порядка отдельно на HUD и панели. На маршруте и без него ни один новый слой не перекрывает курсор, обязательный манёвр, маршрут впереди или Guidance-карточку вопреки штатной логике; подписи и стрелки не прячутся под дорогами, сектора камер остаются под своими знаками, а взаимное размещение полос/светофоров/камер не меняет правильный порядок их отрисовки. Обычные светофоры маршрута по MAP-051 находятся сразу над маршрутной линией и подписями улиц, ниже остальных навигационных обозначений; светофоры с секундами проверяются отдельно. Любое расхождение сначала исправляется и повторно проходит статический контракт, затем подтверждается на KX11. |
| GATE-020 | Чёткость всех масштабируемых значков | Отдельно на HUD и панели приборов снять близкие кадры при 50/75/100% для камеры со скоростью и составной пластиной, светофора с секундами, таблички полос, дорожного события, конечной точки и курсора. Контуры, цифры, пиктограммы и хвосты остаются чёткими без ступенек, ореолов и размытия; физический размер и collision-рамка совпадают с выбранным масштабом. Проверка исходников подтверждает, что каждый размер получен из vector/drawable или штатного renderer, а не из уже уменьшенного bitmap. |
| GATE-021 | Регрессия известных падений | Статический/DEX-аудит отклоняет `NavigationLayerFactory`, `NavigationLayerSettings`, `createNavigationLayer`, `setUseLayerCamera`, `setUseLayerRoadEvents`, `setRoadEventVisibleOnRoute` и `GuidanceCamera` в добавленном Natro-модулем DEX Navigator; hook оконного режима остаётся в конце `onResumeFragments`, несвязанные конфигурации не повторяют type-2038 `setAttributes`, а отложенные poll/inset callbacks имеют локальную аварийную границу. Unit-тест заполняет весь лимит connector-listener и доказывает, что следующий подписчик не завершает процесс. Аппаратная часть не заменяет `GATE-007`: по 30 минут без маршрута и с маршрутом плюс три возврата из фона. |
| GATE-022 | Аппаратная регрессия исправлений 03.09.2026 | На одиночных камерах, камерах без известной скорости и составных знаках центр совпадает с `worldToScreen` исходной точки и вершиной сектора, а на маршрутных камерах остаётся на линии при движении/zoom. Переключить свободный режим ↔ активное ведение не менее 5 раз: дополнительный верхний отступ Guidance не возвращается. Выполнить 10 тапов карты в обоих состояниях: координата кнопки режима не меняется более чем на 1 px и всегда остаётся третьей слева под штатной парой. Сверить с `IMG_8214.jpeg`, `IMG_8219.jpeg`, `IMG_8215.jpeg`, `IMG_8216.jpeg`, `IMG_8220.jpeg`–`IMG_8223.jpeg`. |
| GATE-023 | Внешний inset активного Guidance | На физическом KX11 в оконном режиме запустить маршрут и сверить с провальным `IMG_8227.jpeg`: верх карты, карточка манёвра и группа текущей/разрешённой скорости начинаются у одной верхней области окна, при этом у двух верхних виджетов остаётся только штатный отступ 12 dp, а не полный глобальный status-bar inset. Проверить сразу после входа, через 30 с, после пяти переключений свободный режим ↔ ведение, перестроения маршрута и возврата из фона. Убедиться, что поднялись все верхние Guidance-элементы вместе, нижняя ETA-панель не сместилась, полноэкранный режим не изменился и 30-минутный прогон `GATE-007` проходит без падения. |
| GATE-024 | Штатный левый контейнер кнопки режима | В свободном режиме и при активном Guidance по 10 раз тапнуть карту и сверить с `IMG_8221.jpeg`: существует ровно одна кнопка режима, она является третьим визуальным элементом того же вертикального контейнера сразу после штатной обёртки дорожного события и кнопки Алисы/голоса и перемещается/появляется/исчезает вместе с ним. Форма, фон, размер, padding, pressed-state, alpha и scale визуально совпадают с соседними штатными кнопками; отдельного круглого чёрного overlay, скачка координаты или собственного запаздывающего fade нет. Выполнить окно→полный экран→окно, пять смен свободный режим ↔ Guidance и перестроение маршрута; после каждой замены кнопка кликабельна, старого экземпляра в отсоединённом дереве и дубля поверх карты нет. |
| GATE-025 | Штатная реакция окна карты на тап | В оконном и полноэкранном режимах, отдельно в свободном режиме и при активном Guidance, выполнить по 10 одиночных тапов по свободной области карты. Каждый тап штатно переключает видимость vanishing/Guidance-контролов, а кнопка режима появляется/исчезает вместе с точным левым rail без отдельного цикла. Затем проверить pan и pinch: жесты доходят до карты, не обрываются при rebind кнопки и не активируют ручки Natro вне их видимых границ. Сверить с поведением baseline 30.3.0 и провалом `IMG_8228.jpeg`. |
| GATE-026 | Маршрутно-зависимое размещение и ножки светофоров | На HUD и панели приборов пройти прямой участок, левый/правый поворот, S-образный участок и развязку при 50/75/100% масштаба карточек. Для полос и светофоров зафиксировать кадры до, во время и после поворота: карточка не закрывает видимый маршрут впереди, не пересекает курсор/центрированную камеру, остаётся в viewport и не прыгает между сторонами без реального конфликта. У каждого светофора видна непрерывная ножка от плашки до точной точки события при всех восьми положениях; её конец совпадает с `worldToScreen`, а при pan/zoom/tilt связь не расходится. Сверить провал `IMG_8233.jpeg`, штатный эталон `IMG_8229.jpeg` и отсутствие ножки на `IMG_8230.jpeg`; 30-минутный прогон `GATE-007` обязателен. |
| GATE-027 | Реальный верх активного Guidance после 2.7.2 | На физическом KX11 в оконном режиме измерить зазор от верхнего края видимого map viewport до верхней границы карточки манёвра и `speed_group`: он равен штатному baseline-отступу, без большого пустого пояса как на `IMG_8236.jpeg`. Проверить сразу, через 30 с, после перестроения, пяти смен свободный режим ↔ Guidance и возврата из фона. Оба верхних элемента перемещаются как одна группа; нижняя ETA и полноэкранный режим не меняются. |
| GATE-028 | Полнота набора светофоров | Для одного маршрута сопоставить snapshot событий Navigator с placemark на HUD и панели приборов: для каждого одновременно валидного светофора существует ровно один объект с той же route identity/позиционной меткой. Проверить два и более близких светофора, одинаковые секунды, смену цвета, pan/zoom, перестроение и прохождение первого события. Collision solver не уменьшает количество объектов; исчезновение допускается только после удаления из нового snapshot, прохождения или смены route epoch. |
| GATE-029 | Искусственные неровности и маршрутные ограничения | `ЗАМЕНЕНО GATE-030`: первоначальная проверка включала дополнительный слой ограничений скорости, который пользователь отклонил. |
| GATE-030 | Искусственные неровности без дублей лимита | На одном маршруте с несколькими искусственными неровностями отдельно включить/выключить слой на HUD и панели приборов. Количество и порядок соответствуют `DrivingRoute.getSpeedBumps()`; хвост каждого знака стоит в точке, полученной `pointByPolylinePosition()`, знак исчезает после прохождения/смены маршрута и не дублирует камеры или текущий лимит. При 50/75/100/150% штатное векторное изображение остаётся чётким, физический размер и footprint совпадают, pan/zoom/поворот не сдвигают хвост с линии. Проверить, что `getSpeedLimits()` и глобальные `DANGER` не создают новый слой, а приоритет неровностей участвует в автоматическом и ручном порядке. Повторить при перестроении и после возврата из фона; `GATE-007/GATE-021` подтверждают отсутствие аварийного `NavigationLayer`. |
| GATE-031 | Отдельный прогноз пробки | На одном маршруте сопоставить значение штатной плашки Navigator с bridge snapshot и двумя отдельными модулями: длительность и расстояние совпадают с `leftInTrafficJam()`, формат читаем на русском, общий ETA/длина маршрута не используются. Независимо включить, разместить, уменьшить и оформить модуль на HUD и панели. При `leftInTrafficJam()==null`, остановке/перестроении маршрута и спустя не более 3 секунд без свежего snapshot оба модуля исчезают целиком без пустой подложки; при новом forecast появляются снова только при выполнении актуального stock visibility-gate `MAP-047/GATE-033`; одного ненулевого значения недостаточно. Проверить возврат из фона и 30-минутный прогон `GATE-007`. |
| GATE-032 | Цвет светофорной плашки и повторная ревизия чёткости | Отдельно для HUD и панели выбрать минимум светлый, тёмный и насыщенный ARGB-цвет. Тело плашки и вся ножка до `worldToScreen` имеют выбранный цвет, а сигнал, секунды, стрелка направления, anchor, географическая точка и collision-рамка не меняются; после перезапуска сохраняются разные цвета двух профилей. Затем при 50/75/100/150% снять близкие кадры всех типов из `MAP-046`: отсутствуют мыло, повторная интерполяция, обрезание и несоответствие footprint. Статический аудит подтверждает путь от vector/drawable/штатной фабрики или единственного исходного Yandex bitmap прямо к текущему физическому размеру. |
| GATE-033 | Точное совпадение видимости пробки | На одном маршруте записать штатный `StatusPanel`, `leftInTrafficJam()` и оба наших модуля при forecast меньше и больше 4 минут, при скрытии штатных контролов, приоритетном сообщении, перестроении и окончании пробки. HUD и панель показывают строку только в кадрах, где штатно выбрана плашка пробки, и скрывают её не позднее следующего snapshot; ненулевой residual forecast сам по себе ничего не рисует. Повторить возврат из фона и потерю свежего bridge-состояния. |
| GATE-034 | Атомарность камеры и направления | На HUD и панели пройти камеры с одним и двумя направлениями, со скоростью и без неё, у края viewport и рядом с конфликтующими объектами. Для камеры с подтверждённым направлением на каждом видеокадре видимость сектора согласована с видимостью её знака с той же identity; камера без данных направления сохраняет самостоятельный знак, сектор не выдумывается; после прохождения, удаления, смены route epoch и TTL оба исчезают одновременно. Кадр с одиночным треугольником, как на `IMG_8250.jpeg`, является провалом. |
| GATE-035 | Единый кадр манёвра без старого знака | На последовательности прямой → правый → левый → съезд сопоставить stock action/image/text/distance с bridge snapshot, HUD и панелью на каждом обновлении, включая момент временно отсутствующего bitmap и перестроение маршрута. Все части имеют один maneuver key и меняются атомарно; старый bitmap не переживает смену ключа ни одного кадра. Сверить `IMG_8255.jpeg`/`IMG_8261.jpeg`. |
| GATE-036 | Полная структура штатной карточки | На маршрутах с обычным названием следующей дороги, цветными `DirectionSignItem`, нумерованным съездом/поворотом, следующим манёвром и следующими полосами сравнить штатную карточку с HUD и панелью. Основной знак/дистанция, отдельные указатели с исходными цветами и условный auxiliary-блок совпадают по значениям и порядку; отсутствующие блоки схлопываются. Обязательный эталон — «Подольск» + «2-й съезд» на `IMG_8251.jpeg` против провала `IMG_8253.jpeg`. |
| GATE-037 | Обычные светофоры без отсчёта | На маршруте сопоставить весь `DrivingRoute.getTrafficLights()` со знаками HUD и панели при отсутствии живого сигнала, затем дождаться `Windshield.getTrafficLightsWithSignal()` для одной и той же точки. До живых данных виден ровно один штатный day/night маршрутный знак, при появлении сигнала он атомарно заменяется одной цветной плашкой с секундами либо без них, без двух соседних объектов и пустого кадра; после исчезновения сигнала обычный знак возвращается только если точка ещё не пройдена. Независимые переключатели, масштабы 50/75/100/150% и приоритеты двух карт сохраняются после перезапуска. После прохождения, перестроения, окончания маршрута и смены route epoch старые знаки отсутствуют; контуры остаются чёткими и совпадают с исходным штатным drawable. |
| GATE-038 | Меню поверх панели приборов Natro | Запустить полную панель приборов Natro, перейти на штатную DIM-вкладку «Навигация» и открыть меню кнопками руля. Меню остаётся поверх панели, прокрутка и подтверждение работают; закрытие/повторный запуск панели не оставляет дублей. Затем открыть mNavi, штатный звонок/медиаменю, другую DIM-вкладку и выключить дисплей — во всех этих реальных конфликтах меню скрывается и после их завершения восстанавливается. |
| GATE-039 | Статусы умного дома в DIM-меню | Для устройств с бинарным состоянием, температурой, положением шторы/ворот и недоступным источником сравнить строку меню с живым connector snapshot. Значение, единица, «Недоступно», признак устаревания и «Нет данных» совпадают с HOME/панелью водителя; изменение приходит без повторного открытия меню и не меняет выбранную строку. После разрыва/смены connector service старое значение очищается, а подтверждение строки по-прежнему выполняет именно выбранное действие. |
| GATE-040 | Точное оформление mNavi | На одном DIM сделать сравнительные снимки mNavi 2.0 и точного пресета Natro при одинаковой геометрии 414×284 и четырёх строках. Пипеткой и измерением подтвердить прозрачную подложку `#00FFFFFF`, текст `#FF6C7984`, выделение `#FF197BC5`, белый выбранный текст, 14/24 sp, внутренний отступ 8 dp и радиус 6 dp; штатная DIM-карточка видна через фон, отсутствуют рамка, иконки и счётчик. Импорт старой конфигурации сразу получает тот же вид, а её сохранённые кастомные цвета не изменяют точный пресет. |
| GATE-041 | Точный исходный знак манёвра без лишнего текста | На последовательности минимум из прямого участка, правого/левого поворота, съезда и перестроения маршрута покадрово сопоставить `image_maneuverballoon_maneuver`, штатную отображаемую дистанцию, `maneuverIdentity`, HUD и панель. Пиктограмма на обоих экранах визуально совпадает со штатной, не строится по semantic action, не переживает смену identity и не появляется без совпавшего bitmap. Состав зависит от реально видимых stock-полей: без следующей дороги остаются знак и дистанция как на `IMG_8266.jpeg`, а при её наличии «Еринское ш.» отображается отдельной строкой под общим рядом знака/«2,5 км» как на `IMG_8278.jpeg`. Пустая строка схлопывается; synthesized-строка «проспект Ленина · направо» с `IMG_8267.jpeg` отсутствует. Реальные `DirectionSignItem`/auxiliary из `CARD-012` при этом сохраняются отдельными областями. |
| GATE-042 | Отдельная сводка маршрута HUD/панели | В обоих редакторах найти отдельную запись «Сводка маршрута · как в Навигаторе», добавить её без карты и без карточки манёвра, затем сравнить с `IMG_8268.jpeg`. Значения расстояния, ETA и остатка времени совпадают с одним свежим snapshot; полоса использует фактические traffic-сегменты и маркер прогресса, а боковых и нижних кнопок нет. Проверить независимые размер/позицию/цвета на HUD и панели, уменьшение без мыла, скрытие после отмены маршрута и потерю snapshot не позднее 3 секунд. |
| GATE-043 | Автозапуск карты панели после перезагрузки | На включённых HUD и панели выполнить минимум пять полных reboot/QuickBoot и по два перезапуска Natro/Navigator без открытия настроек. Для каждого цикла по журналу сравнить boot receiver, прямой DIM launch, создание endpoint, доступность `TextureView`, публикацию cluster lease, аутентификацию bridge и attach MapKit: панель появляется за ограниченное время, карта подключается сразу после готовности Navigator и не требует постороннего window/settings события. Отдельно воспроизвести пропущенный initial callback при `TextureView.isAvailable()==true`, один отказ `MSG_CLUSTER_SURFACE_LOST`, resize и отзыв Surface; восстановление создаёт новую generation не более шести раз и никогда не возвращает отозванный producer. HUD при этом продолжает стартовать как раньше. |
| GATE-044 | Стабильность избранных кнопок | В лаунчере создать HOME, Работу и пользовательскую точку, затем выполнить 50 обновлений данных, три rebind/reload, смену размера иконок, 20 нажатий системной кнопки «Домой» из Navigator и других приложений, возврат после скрытия HOME/очистки графического кэша и перезапуск Natro. В режиме без активного маршрута все плитки и их подписи остаются на месте; при активном маршруте действует установленное переключение общего блока на навигацию. Одинаковый список не создаёт новую view-иерархию, выбранные размеры сохраняются, пустой безымянный синий блок не появляется. Проверить первый layout после возврата при неизменных bounds workspace; сопоставить launcher-favorites configured/routeActive/frames/visible с экраном. |
| GATE-045 | Избранная точка остаётся в окне | По десять раз открыть HOME, Работу и пользовательскую точку из лаунчера при холодном и тёплом Navigator. После deep link остаются видны HOME/системная строка/нижнее меню, bounds Navigator совпадают с настроенным окном, а Activity — точный `MapActivity`; через 0,22 и 0,9 секунды окно не разворачивается. Полный экран считается провалом, кроме отдельно зафиксированного отказа самого оконного запуска. |
| GATE-046 | Закрытый парктроник не удерживает уведомления | При включённой парковочной системе открыть и закрыть её графику минимум десять раз, оставляя `PrkgDstCtrlSts=2/3` после закрытия. Сопоставить видео, снимки окон ECARX и журнал паузы: уведомление и очередь возобновляются после подтверждённого исчезновения последнего парковочного окна без ручного выключения датчиков. Проверить отдельную камеру 360, перекрытие двух удержаний, выбранное блокирующее приложение, два парковочных окна, окно на другом дисплее, потерю callback/канала, холодный старт и повторную инициализацию. Неизвестный снимок не считается достоверным закрытием; никакой TTL, watchdog или максимальное время ожидания не снимают паузу вместо фактического закрытия. Автотесты проверяют эти состояния; аппаратная приёмка остаётся отдельной. |
| GATE-047 | Актуальный дизайн приборки | Сопоставить новый макет с реальным водительским дисплеем KX11, неизменяемыми элементами и последним конкретным изображением `CLUSTER-021`. Подтверждение пользователя относится к конкретному макету; разрешение собрать APK с исправлением парковки не закрывает этот критерий. |
| GATE-048 | Полнота цифрового справочника Geely | Реестр доступных дампов/логов имеет отметку разбора, каждый вывод связан с проверяемым источником, неизвестные механизмы перечислены с конкретными вопросами и способом проверки; корневой документ опубликован рядом с требованиями без закрытых исходных материалов. По `KNOW-004` матрица охватывает также неизученные системы и неизвестное оснащение; каждый пробел связан с источником либо явно отмеченным отсутствием источника и имеет следующий шаг. Журнал различает завершённую проверку, отрицательный результат в точной области и необходимый сбор новых данных. Полнота каталога интерфейсов, число карточек и прежние 14 вопросов не считаются доказательством полноты всех систем автомобиля. `ОТКРЫТО`: создание матрицы само по себе не закрывает этот критерий. |
| GATE-049 | Адресный сбор недостающих файлов на macOS | `ОТКРЫТО`: каждой цели соответствует точный путь/ограниченный перечень и конкретный пробел доказательств; полученные байты проверяются SHA-256 и дедуплицируются с сохранением всех исходных путей. Сборщик формирует проверяемый отчёт для полученных, отсутствующих, запрещённых к чтению и ошибочных целей; отсутствие файла не подменяет отказ доступа. Переносимый macOS launcher и инструкция проверены локальными mock-тестами, включая пути с пробелами, ошибки команд и частичный результат. Успех локальных проверок не означает успешный сбор с KX11 и не закрывает `GATE-046/GATE-048`; точный запуск и полученные источники подтверждаются отдельно. |
| GATE-050 | Курсор вне полилинии | Сравнить основной Navigator, HUD и приборку: обычное движение по маршруту, несколько последовательных позиций вне него при сохранённой старой RoutePosition, обратный выезд, пересчёт, временная потеря RoutePosition, неподвижный автомобиль, отсутствие маршрута. После ROUTE_LOST/NOT_ON_ROUTE старые координаты/heading и их hold-кэш не заменяют текущую Guidance location. При возвращении к подтверждённому ON_ROUTE восстанавливается map matching. Курсор и камера обеих независимых карт используют один выбранный кадр; полилиния не притягивает к себе курсор. |
| GATE-051 | Опции топлива HUD | На 15/10/64 л проверить границы цвета и скрытия, ручной объём (например 70 л), возврат в режим 64 л и правильный долив; switch «только P» проверить в P/D/R/N и при неизвестной передаче. Сопоставить редактор и HUD. Изменить все поля и нажать «Отмена» — исходный экспорт/вид не меняются; применить, перезапустить, экспортировать/импортировать — значения сохраняются. Без данных остатка показывается недоступность, а не выдуманный долив; скрытый в работе топливный элемент остаётся выбираемым в редакторе. |
| GATE-052 | Всплывающая громкость HUD | Сверить реальное деление системной громкости с цифрой/иконкой HUD при увеличении, уменьшении, достижении нуля и быстрых последовательных нажатиях. Без изменения виджета нет; после последнего изменения он скрывается через 2 с. Старт HUD/смена трека/повтор того же значения не вызывают показ и не продлевают его. Редактор показывает выбираемый образец без имитации изменения в живом HUD. |
| GATE-053 | Мягкие края карты | На HUD и приборке отдельно включить эффект, изменить степень и размер, установить ноль, проверить малую карту и перекрывающий её текстовый виджет. Меняется только плавность края, центр остаётся чётким, текст соседних элементов и прозрачность окна сохраняются; Surface/MapWindow не пересоздаются. После сохранения и перезапуска выбор восстанавливается. |
| GATE-054 | Медиа HUD при звонке | При музыке проверить входящий, исходящий, отклонённый и завершённый звонок через подключённый телефон: на переходе источника playback в паузу исчезают обложка/все тексты/таймер HUD. Возвращаются после подтверждённого PLAY, без автокоманды от Natro; отказ от продолжения сохраняет скрытие. Дополнительно обычная пауза/возобновление, исчезновение session, поздняя обложка, смена трека во время паузы, редактор и независимый краткий показ громкости. Если OEM оставляет playing=true во время звонка, фиксировать отдельный дефект источника, не объявлять этот gate пройденным. |
| GATE-055 | Обновление исходного artwork | На KX11 сравнить полную стрелку штатного Navigator и HUD/приборки на последовательных манёврах и во время анимации. Изменение изображения при прежнем Drawable обновляет HUD, переходный наконечник не застывает. Дистанции сравнивать только в синхронных кадрах. |
| GATE-056 | Единый модуль поворотников | Добавить один модуль, изменить его положение/ширину/высоту и сохранить; проверить левый, правый, аварийку, выключение и неизвестные данные. Обе стрелки выбираются одной рамкой, мигают синхронно при аварийке; редактор показывает обе. Старые раскладки загружаются без потери элементов. |
| GATE-057 | Принадлежность знаков маршруту | На развязке как IMG_8290.jpeg сравнить ALWAYS/ROUTE_ONLY/HIDDEN отдельно для HUD и приборки. В ROUTE_ONLY соседние дороги не показывают значки, а подтверждённые события выбранного маршрута сохраняются; после смены/завершения маршрута старые события очищаются. Проверить отдельно Yandex и HUD Speed и отсутствие побочных изменений другого профиля. |

| GATE-058 | Табличка по штатным командам | Сопоставить основной Navigator, HUD и приборку на прямом участке, левых/правых поворотах, развилке, круге, съезде, промежуточной точке, основных/следующих полосах и цветных указателях. Проверить смену режимов и владельца View, скрытие отдельных/всех областей, пересчёт и отмену маршрута, работу в фоне, reconnect и изменение размеров/шрифтов. Ресурсы совпадают с выбранными движком, исходное окно не меняется, старые данные не воскресают. Отдельно проверить несовместимый Navigator и 30-минутную стабильность. Автоматические source/replay проверки не закрывают аппаратную приёмку. |
| GATE-059 | Запуск всей приборки без завершения Natro | На KX11 выполнить 10 ручных запусков из настроек, включая скрытую и устаревшую Activity, и циклы GATE-043 без Settings/HOME. Проверить неизменность процесса Natro/ANCS/HUD, отсутствие self-force-stop и запроса переноса настроек, точный display/прямоугольник, первый кадр всей приборки и дальнейшее обновление данных. При отключении во время ожидания, позднем дисплее, отказе DIM, неверном/просроченном токене нет устаревшего запуска, зависания main или бесконечных повторов; видимое PAUSED-окно Android 9 не перезапускается только из-за потери фокуса. |
| GATE-060 | Оформление табличек и визуальный выбор цвета | На HUD и приборке проверить фон/текст/исходные знаки, контраст рекомендованных полос, обводку с нулевой и ненулевой толщиной, скругление, прозрачность, масштабирование и штатный режим без переопределений. Сравнить редактор и рабочую поверхность, сохранение/повторный вход/отмену. Во всех обнаруженных настройках цвета доступен визуальный выбор; изменение фона не перекрашивает случайно стрелки и наоборот. Штатные условия появления и состав манёвра/полос сохраняются. |
| GATE-061 | Восстановление ANCS после выключения Bluetooth во время запуска | На KX11 прервать подключение на CONNECTING, VERIFYING_PEER и подписках; вернуть Bluetooth до и после terminal callback. Во всех случаях свежая эпоха начинается после owner=0/drain, достигает настоящего READY и доставляет новое уведомление; не требуется перезагрузка/повторное сопряжение. Повторный recovery и поздние callbacks не создают второго GATT. Отдельно проверить исходные ошибки C4, неполный Helper graph и холодный старт; успешный JVM-тест не закрывает этот критерий. |
| GATE-062 | Цвет дополнительной области и фиксированный текст карточки | На HUD, в составном и отдельном элементе приборки последовательно изменить фон/текст auxiliary, размеры названия улицы, номера съезда/указателя и дополнительной информации. Затем уменьшить ширину/высоту и изменить долю знака/зазор: glyph size трёх полей остаётся выбранным, знак и зазор уменьшаются, длинные строки безопасно обрезаются без выхода за границы. Сопоставить редактор и живой command-card, сохранение/отмену и исходный вид без переопределений. |
| GATE-063 | Альтернативные маршруты и коллизии выносок | Отдельно на HUD и приборке включить/выключить слой при 0, 1 и нескольких `Guidance.getAlternatives()`, изменить толщину/цвет линии и все параметры выноски. Сверить разницы времени/расстояния и доступное имя с основным Navigator. На плотной развязке выноска перебирает стороны и не перекрывает курсор, полосы, камеры, светофоры и другие выноски; нативные подписи не накладываются поверх. При невозможной коллизии допускается скрыть только выноску, но не полилинию. Смена маршрута/пересчёт/завершение немедленно очищают старые объекты; никаких обработчиков переключения маршрута нет. |
| GATE-064 | Полнота навигационного каталога приборки | Сопоставить каталог HUD и приборки по всем независимым полям текущего NavigationSnapshot. Добавить и настроить каждую недостающую запись, в том числе отдельную синюю карточку; убедиться, что карта, сводка и пробка не продублированы. Проверить одновременное размещение составного и независимых элементов, скрытие без свежего маршрута, сохранение старого пресета и отсутствие смешения разных route epoch. |
| GATE-065 | Показатели текущей поездки | На KX11 начать новую текущую поездку и сверить HUD/приборку со штатным экраном по пробегу, времени, расходу и средней скорости в начале, при движении, остановке, после Binder reconnect и следующем ignition. Ноль показывается только как реальное свежее значение; неизвестные/просроченные данные скрываются. Производная средней скорости проверяется по тем же пробегу/времени и не выдаётся при отсутствии операнда. Старый элемент расхода и пользовательские раскладки сохраняются без дубля. |
| GATE-066 | Симметричное включение и выключение приборки относительно mNavi | На KX11 сопоставить mNavi и Natro по холодному включению, переносу на display 2, повторному открытию и десяти циклам on/off. После off проверить штатный DIM, отсутствие Activity/task, Surface lease и позднего запуска после всех прежних retry; Natro/HUD/ANCS/медиаканал продолжают работу. Затем включить снова: существует ровно одна Activity, один актуальный token/lease и один renderer нового поколения. Отдельно выключить во время ожидания дисплея, DIM-команды, surface и Navigator attach. |
| GATE-067 | Изолированный медиаканал кнопок MConfig | Включить в MConfig режим «кнопки мультимедиа» и выполнить по 20 previous/next/play-pause: после холодного старта, при интенсивных обновлениях карты/HUD/приборки, при включении/выключении приборки, при активном ANCS и при включённом журнале. Для каждого DOWN сопоставить `KeyEvent.eventTime`, вход callback, постановку, начало/окончание TransportControls и первый metadata/playback callback. Нет двухсекундного ожидания и исполнения пачкой; repeat/UP не создают команду. Искусственно задержать MediaSession и диагностику: очередь остаётся ограниченной, просроченные команды отбрасываются, свежие не ждут выбора сессии/файловой записи. Закрытие сервиса и смена session generation очищают ожидающие команды; при отсутствии точной session событие остаётся штатной системе. |
| GATE-068 | Названия улиц только на активной полилинии | Отдельно на HUD и приборке включить режим на маршруте через плотную сеть параллельных/пересекающихся улиц. На карте остаются только названия из секций выбранного `DrivingRoute`, каждая подпись лежит на его точной геометрии, длинная секция получает повторения, а соседние улицы не переносят свои названия на маршрут. Проверить масштаб, день/ночь, коллизии со знаками и выносками, пересчёт, смену и завершение маршрута, отсутствие старых подписей и независимость двух профилей. После выключения возвращаются обычные штатные подписи Яндекса. |
| GATE-069 | Первый кадр карт без белой вспышки — исторический, провален | Видео `IMG_8363.mov` на KX11 показало белый служебный кадр перед картой: callback-only реализация NAV-016 не прошла этот критерий. Проверка сохранена как отрицательное доказательство; новый content-qualified сценарий — GATE-080. |
| GATE-070 | Штатные названия улиц после 2.8.4 | На одном маршруте сравнить основной Navigator, HUD и приборку в день/ночь и «Только дороги». Названия лежат вдоль тех же дорог, повторяются/изгибаются и сталкиваются как штатные MapKit labels; отдельных точечных текстов Natro нет. Проверить сохранённую конфигурацию 2.8.4 с `routeStreetLabelsOnly=true`: после обновления включены штатные подписи без потери остальных настроек. |
| GATE-071 | Альтернативы без фрагментов и с обязательной выноской | На маршрутах с 0/1/несколькими альтернативами, повторным пересчётом и плотной развязкой сравнить основной Navigator и обе независимые карты. До развилки нет наложенного общего префикса/коротких артефактов, активный маршрут и дубликаты не повторяются. Каждая показанная альтернатива имеет выноску; нулевая дельта показывает «то же время», а занятые позиции приводят к стабильному переносу, но не к исчезновению. |
| GATE-072 | Одна строка и максимальный предпросмотр синей карточки | Для четырёх текстовых областей отдельно включить/выключить запрет переноса на HUD и приборке, использовать заведомо длинные значения и малую рамку. При включении ровно одна строка выбранного размера заканчивается `…`, при выключении доступно до двух строк без выхода из области. При открытии настроек сразу видны расстояние, длинное направление, несколько указателей и auxiliary; после закрытия возвращаются только реальные данные. Сохранение и отмена проверяются отдельно. |
| GATE-073 | PA-поля «Поездка 2» — исторический, заменён GATE-076 | На KX11 одновременно снять диагностические raw/format `PA_TS_OdometerTripMeter2` и `PA_TS_EDT_time2`, штатный экран «Поездка 2» и Natro: до движения, после известного расстояния, после остановки, штатного сброса, Binder reconnect и следующего ignition. Пользовательское фото подтвердило, что путь 2.8.5 неверен; gate сохраняется как отрицательное доказательство и не используется для приёмки нового источника. |
| GATE-074 | Авторазмер отдельной синей карточки | На HUD и приборке проверить четыре сочетания «Автоширина»/«Автовысота» при коротком и длинном тексте, 0/1/нескольких указателях, наличии/отсутствии auxiliary и при разрешённом/запрещённом переносе каждого поля. Левый верхний угол остаётся пиксельно неподвижным; ширина меняется только вправо и не превышает заданный предел, высота меняется только вниз и не выходит за экран. Сопоставить live command-card и максимальный предпросмотр, сохранение, отмену и выключенные по умолчанию настройки. |
| GATE-075 | CPU без потери качества и скорости | На одном KX11 выполнить не менее трёх одинаковых 10-минутных прогонов 2.8.4, 2.8.5 и 2.8.6: без маршрута, с активным маршрутом/альтернативами и одновременно с HUD+приборкой. Снять process/thread CPU time, Perfetto или simpleperf hot paths, allocation/GC и frame pacing. В 2.8.6 дополнительно отсутствуют layout из-за identity churn навигационного snapshot, синхронный boot preference fsync и загрузка package icons из `AppsAdapter.getView`. Разрешение, настроенный FPS, AA, все слои/таблички, частота данных, latency управления и визуальные результаты GATE-069…079 совпадают либо улучшаются. Любой пропуск данных, снижение качества/FPS или рост задержки является провалом независимо от CPU. |
| GATE-076 | Правильная «Поездка 2» приборных сигналов | На KX11 одновременно записать raw `DstTrvld2`, `VehSpdAvgIndcdVehSpdIndcd`, unit, штатный экран и четыре элемента Natro: при 0/0, на эталоне 17,4 км / 00:43 / 24 км/ч, после продолжения движения, штатного сброса Trip 2, Binder reconnect и следующего ignition. Natro совпадает по distance/average speed, время не перескакивает к lifetime values, а старые PA/ITripData значения отсутствуют в диагностике. Проверить km/h и mph; неизвестная единица или stale callback скрывает зависимые поля. |
| GATE-077 | Обратимый авторазмер карточки | На HUD и приборке выполнить последовательности короткое→длинное→короткое→длинное содержимое без переоткрытия настроек: разные расстояния, 0/несколько указателей, auxiliary и destination signs. В каждом из четырёх сочетаний auto width/height карточка сначала уменьшается, затем снова растёт до измеренного размера, не двигая левый верхний угол и не выходя за пользовательский cap/экран. Изменение только скорости не вызывает layout; live и preview совпадают. |
| GATE-078 | Полные линии и выноски альтернатив | На маршрутах с несколькими альтернативами сравнить основной Navigator, HUD и приборку, включая варианты без имени, одной/обеих дельт и одной из fork positions. Каждая уникальная геометрия остаётся видимой даже при невозможности построить богатую выноску; каждая доступная anchor получает плашку с фактическими данными или «Вариант N». Название относится к ответвлению, line не исчезает из-за callout/collision/reflection failure, активный маршрут и дубликаты не добавляются. Проверить региональный MapKit без `hide(Subpolyline)`, пересчёт и очистку route epoch. |
| GATE-079 | Медиакнопки после длительной работы | Выполнить не менее трёх 30-минутных сессий с previous/next/play-pause, особенно после отметок 10 и 20 минут, при HUD+приборке+ANCS и открытии каталога приложений. Сопоставить eventTime→callback→queue→Binder→player→audio. При искусственно зависшей MediaSession свежая кнопка после 750 мс уходит штатному dispatcher, не встаёт в позднюю пачку; route восстанавливается periodic/callback refresh. Main watchdog не показывает boot preference fsync и PackageManager/icon work в `AppsAdapter.getView`. Задержка до callback и плеерный Binder учитываются отдельно; отсутствие аппаратной трассы не закрывает gate. |
| GATE-080 | Исторический pixel-only gate — провален, заменён GATE-082 | На KX11 выполнить по 20 холодных запусков HUD и приборки, затем по 10 disable/enable, уничтожений/восстановлений surface и resize. Покадровое видео с частотой не ниже 30 fps и журнал показывают: callback белого bootstrap-буфера не меняет alpha=0; до реально неоднородного/прозрачного MapKit-кадра виден только не светящийся фон, затем карта появляется без белого промежутка. HUD и приборка проходят независимо; resize сохраняет последний готовый кадр. |
| GATE-081 | Навигационный reader без рекурсивных коллекций | Автотест выполняет не менее 20 000 одинаковых direct navigation snapshot с непустыми полосами, светофорами, traffic-runs и direction-signs, проверяет identity-reuse устойчивых неизменяемых списков и отсутствие растущей цепочки wrappers/`StackOverflowError`. На KX11 провести не менее 30 минут с неизменным маршрутом и 30 минут с обновлениями/перестроениями: процесс Natro жив, поток `hud-navigation-reader` не падает, данные HUD и приборки продолжают обновляться. |

Автоматический прогон выпуска 01.09.2026: `GATE-001…GATE-004` пройдены для CI run 167
и подписанной пары из дерева `7508e7bb81776321f0a4ac997cfaee6c4e61d90f`. `GATE-005` не
пройден без физического KX11 и остаётся обязательной пользовательской приёмкой. `GATE-006`
выполняется в отчёте выдачи: автоматические и аппаратные результаты не смешиваются.

Автоматический прогон исправляющего выпуска 2.6.1: `GATE-001…GATE-004` пройдены в CI run 173
для исходного commit `4abcf578aebf5e2c049ba0acd10fbe1bd794c00d` и дерева
`b0845312145e428fc69ef654fcd2329afb14dd5d`. Подписаны Natro 2.6.1 и Navigator 30.3.0;
сертификат обоих APK имеет SHA-256
`6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`. `GATE-005`,
`GATE-007` и `GATE-008` остаются незакрытыми до проверки на физическом KX11.

Автоматический прогон исправляющего выпуска 2.6.2: CI run 181 полностью прошёл для commit
`36218be1d38c2f0c248ef4a21ba166af6884df48` и дерева
`78c0cf8da42465df4dd825f6c5382cfa8dc264ef`; `GATE-001…GATE-004` пройдены. Подписаны
Natro 2.6.2 (`59cb23f0593d30ba83e317f95411b9db4ade8914ebdd33210ed54266f7369167`),
Navigator 30.3.0 (`cd5831406335dc94e524f1ecfca39fa32a4994adc83439455511cd82812e40bf`)
и неизменённый по функциональности HUD Speed Bridge 76.0-L13
(`3468e987b2f25d569658fd39801bf0a9d1b69ba8d0ef99a614b3480e0b22bf20`). Все три APK
подписаны сертификатом `6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`.
`GATE-005`, `GATE-007`, `GATE-008` и `GATE-009` остаются до проверки на физическом KX11.

Автоматический прогон исправляющего выпуска 2.6.4: CI run 204 полностью прошёл для commit
`f4249ed6ea0e95f8db34f0023b2230e871b59446` и дерева
`63bff38826e076951272e0bde7f0bb0bdff2e30f`. Из этого дерева собраны и стабильным сертификатом
подписаны Natro 2.6.4 (`ae76c55128ce971ddbb744caff012e8f5af567a4c0b4b43a5383441cca6c2735`),
Navigator 30.3.0 (`6f2fbc7853eda1ab090be0cd82f0a3940bacf8b12bd53b416c6d2c7efbd3fec8`)
и функционально неизменённый HUD Speed Bridge 76.0-L13
(`3468e987b2f25d569658fd39801bf0a9d1b69ba8d0ef99a614b3480e0b22bf20`). Статические gates
пройдены; `GATE-010` и `GATE-011` остаются открытыми до длительной проверки на физическом KX11.

Автоматический прогон выпуска 2.6.5: CI run 208 полностью прошёл для commit
`21956ddf1c5b98ad85c1cb901972a5746013e183` и дерева
`91b066ce75d4b1e7905c2b02c7852afa22569071`. Из этого дерева стабильным сертификатом подписаны
Natro 2.6.5 (`08c61c220a7e114d8e2992c9e4632570aef1b1c4df74ceb012a65247003a787f`) и
Navigator 30.3.0 (`e6bb944a18d9f4d6659e61e3be50a863537f1a7c57b4cb4860070c5b6c67dcb5`).
`GATE-001…GATE-004` и статический KX11 compatibility gate пройдены; `GATE-010`, `GATE-011` и
новый визуальный `GATE-012` остаются открытыми до проверки на физическом KX11.

Автоматический прогон выпуска 2.6.6: CI run 212 полностью прошёл для commit
`5277b4b852f7f2b76b82fd4f68ace65b57e7ba4b` и дерева
`588cdbf268c729ead231766d43543fb666063018`. Из этого дерева стабильным сертификатом подписаны
Natro 2.6.6 (`6640d70f4aedea10324dcb003816b3f11f7adbb51b4ba43432b78ee6f5e6bf87`) и
Navigator 30.3.0 (`11ca3bd08dc80b7fa53cb646a6d221396a777e5847314a1a5c7c346192251bd7`).
Автоматические release-gates, общий сертификат и установка поверх подписанной пары 2.6.5
проверены; визуальный `GATE-013` остаётся открытым до проверки на физическом KX11.

Автоматический прогон выпуска 2.6.7: CI run 216 полностью прошёл для commit
`abed6c2353ad17100a811d7a51decca41c664e24` и дерева
`615134b6033fccd6eee9a04d05c5051122d61fb6`. Из этого дерева стабильным сертификатом подписаны
Natro 2.6.7 (`f4c7aa1bdf16a76ebe214f32c752e694da75f06ba89a42cc7e874f836c28a8e5`),
Navigator 30.3.0 (`3517d06b33bba74d9c9a9e108fcbf2b10c6c5b9245342c646535b7b97f0733cd`) и
функционально неизменённый HUD Speed Bridge 76.0-L13
(`3468e987b2f25d569658fd39801bf0a9d1b69ba8d0ef99a614b3480e0b22bf20`). Автоматические
release-gates, общий сертификат и обновление Natro поверх 2.6.6 проверены; визуальные
`GATE-013…GATE-015` остаются открытыми до проверки на физическом KX11.

## 11.1 Уточнения после повторных аппаратных отказов 12.09.2026

Продолжение по команде «давай делай дальше»: исправлена фильтрация деталей составных
камер, в диагностике Trip-2 отдельно сохраняется raw единицы 30956. Повторно проверенный
корпус даёт только -1 по всем трём кандидатам 30878/30957/30956, а не только по пробегу.
Исходники и требования опубликованы в ветке `feature/natro-map-trip-audit-20260912`
с отдельным полным JVM/Android compile-test workflow без assemble/sign/APK.
Первый CI `34708452918` выявил checked `android.car.CarNotConnectedException` у трёх
typed getters: оно теперь обрабатывается отдельно для каждого поля, а test doubles
повторяют фактические throws SDK. Повторный CI `34708642072` скомпилировал Natro и
выполнил 1 881 JVM-тест: два старых source-контракта ещё ожидали lambda без callback
потери телеметрии и кадр без route epoch. Контракты обновлены с проверкой удаления
недоступного значения и отбрасывания кадра другой epoch.

13.09.2026 полный [CI 34739583540](https://github.com/AGKulikov/Status/actions/runs/34739583540)
прошёл на commit `6c20f55ddeabb1972596f608a6924353c0768b17`, tree
`fa8a25f9dbbdf0678a772a714a9ae0d2c5189670`: 1 881 JVM-тест в 369 наборах без ошибок и
пропусков, Java-компиляция всех исходников Navigator с Android 36 / JDK 21 и 70 проверок
инструментов. Отсутствие APK проверено отдельным шагом. Подробные доказательства:
`docs/NATRO_MAP_TRIP_AUDIT_2026_09_12_RU.md`. Это исходниковая проверка, аппаратные gates
и поиск работающего источника поездки остаются открытыми.

13.09.2026 выпускной CI `34740687264` успешно повторил проверки, собрал и подписал
совместимую пару 2.8.8 прежним ключом. Точные SHA-256, исходный commit/tree и матрица
сохранены в `docs/releases/2.8.8/README_RU.md`. Дополнительно проверены все десять
копий каждого из трёх текущих CarSignal ID в опубликованном каталоге 621 DEX:
конфликтов 30878/30957/30956 не найден. Это не подтверждает работающий источник;
`trip-source-id-audit.json` сохраняет входные хеши и источники каждой константы.

Новые критерии заменяют отвергнутые механизмы, но не удаляют их историю. До повторной
проверки пользователем нельзя объявлять белую вспышку, полную визуальную паритетность
альтернатив или штатную «Поездку 2» исправленными на KX11.

| ID | Требование | Статус / критерий |
|---|---|---|
| NAV-018 | Заменяет NAV-017. Готовность каждой карты подтверждается MapKit `MapLoadedListener` для конкретной surface generation после настройки карты и появления render objects. Natro принимает ACK только от текущей авторизованной сессии и текущей generation. До ACK и трёх последовательных содержательных буферов карта скрыта; пустые прозрачные/тёмные, белые, однородные серые и плавные нейтральные градиенты не открывают её. Resize/recreate/reconnect требуют новой проверки. Таймаут не является разрешением показать неизвестный буфер. Протокол объявляет `CAP_MAP_CONTENT_READY=0x10000`, требуются оба обновлённых APK. | `KX11: MAPFIX ПРОХОДИТ ATTACH, КАРТЫ НЕ ПРИНЯТЫ; НОВЫЙ КАНДИДАТ ИСХОДНИКОВ`: архив 131720 подтвердил SHA обоих установленных APK, capability 1bfe7 и подключение двух MapWindow. После mapfix прежней ошибки lookup нет. В фактическом Natro найден readback внутри TextureView.draw; оба потребителя теперь выполняют его отложенно, с отменой старых задач и сохранением ACK/трёх кадров/пиксельных порогов. В журнал добавлены раздельные состояния producer, ACK и пикселей. 17 локальных проверок и полный CI 34752272383 прошли; полная runtime-причина и GATE-082 ещё не подтверждены, новый APK не выпускался. [Разбор](docs/map-startup-2026-09-13/MAP_CHECK_131720_RU.md).  13.09.2026: отложенная проверка первого кадра и диагностика ACK/пикселей включены в проверенную подписанную пару 2.8.9; подтверждения работы новой пары на KX11 ещё нет.  Новый результат пользователя после пары 2.8.9: карты не работают; аппаратная проверка отрицательная.  Архитектура показа заменена NAV-019 после отказа 2.8.9; критерий отсутствия белого засвета остаётся открытым. |
| NAV-019 | Восстановить отображение карты HUD и приборки после регрессии 2.8.8–2.8.9. Первый update текущей опубликованной действительной surface снимает начальное скрытие и применяет настроенную прозрачность. Показ не зависит от MapLoadedListener/полноты тайлов, ready ACK, bitmap readback, трёх последовательных кадров или пиксельных порогов. Update старой/отозванной surface не открывает новую. Resize живой surface сохраняет последний видимый кадр. Observer полной загрузки — только необязательная диагностика и не должен останавливать подключённый renderer при ошибке. Это восстановление прежнего показа; возможный белый стартовый кадр не объявляется устранённым. | `В КОДЕ / НУЖЕН KX11`: шесть replay исполняют фактические callback обоих View и optional observer; 17 профильных локальных проверок пройдены. Для выпуска 2.9.0 / 208021323 сохраняются остальные исправления, прежняя подпись и обновление без удаления данных. GATE-087 открыт; GATE-082 по белому засвету также открыт.  Включено в подписанную пару 2.9.0 из 15dd691; 1881+114 тестов успешны, APK/DEX проверены, фактический результат на машине ещё не получен. |
| MAP-060 | Заменяет MAP-059 и уточняет MAP-055. Альтернатива должна принадлежать текущему маршруту: проверяются route ID, обе позиции развилки и границы сегментов. Произвольные точки геометрии, названия «Вариант N» и собственные добавления вроде «левее»/лишней дистанции не подменяют штатную карточку. Общий префикс не показывается, если его корректное скрытие не удалось. Ошибка необязательного текста не скрывает уже валидную линию. При невозможности безопасного размещения выноска уступает обязательным знакам и курсору; линия остаётся. Текст, нейтральный порог «то же время», смысловой цвет и дополнительный значок определяются штатной AlternativeBalloonTextureFactory точного baseline по metadataAt подтверждённой развилки и относительным весам маршрутов. Нельзя заменять это собственным округлением минут, догадкой о бейдже или текстом чужой View без route ID. Сохраняются настройки корпуса/шрифта и базовый пользовательский цвет нейтральной дельты; оригинальный Drawable копируется с его состоянием day/night. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.8 / НУЖЕН KX11`; адаптер StockAlternativeContent, проверка сигнатур baseline и API-shape replay пройдены; полный визуальный паритет требует GATE-084. |
| MAP-061 | На HUD и приборке все доступные впереди камеры/контроли берутся из `DrivingRoute.getEvents`, без ограничения первыми 8 активными или 32 маршрутными объектами. `Windshield.getActiveSpeedCameras` только обогащает совпадающие ID. Каждый тег соблюдает собственный режим HIDDEN/ROUTE_ONLY/ALWAYS, включая детали внутри составного значка; скрытый SPEED_CONTROL не оставляет число скорости внутри другого видимого контроля. Фоновые ALWAYS-события не теряются при включении маршрутного слоя. Различные ID нельзя объединять только по расстоянию. Между HUD Speed и Yandex соответствие одно-к-одному с сохранением приоритета HUD Speed. Недоступность полного источника не выключает штатный fallback. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.8 / НУЖЕН KX11`; GATE-083. |
| MAP-062 | Корпус и хвост каждой альтернативной карточки имеют общий геометрический контур и одну обводку; база хвоста входит внутрь реального скруглённого корпуса при всех восьми направлениях. Штатная текстура светофора уже содержит хвост: второй независимый коннектор запрещён. Для регионального fallback общий контур рассчитывается по фактической форме: круг без таймера, компактная плашка с таймером, включая 0 секунд. Координатная привязка, footprint и масштаб относятся к одной итоговой текстуре; отступ для обводки не обрезается. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.8 / НУЖЕН KX11`; GATE-085. |
| MAP-063 | Данные всех маршрутных дополнений и прогресс имеют общую route epoch; смена маршрута очищает старые светофоры, камеры, полосы и стрелки до применения нового кадра. Подавление обычного светофора живой карточкой не допускается по близости 24 м при разных известных позициях на маршруте. Приоритет контента не позволяет дополнительной альтернативной карточке насильно занимать область обязательного знака. | `В СОСТАВЕ ПОДПИСАННОЙ 2.8.8 / НУЖЕН KX11`; GATE-083/084/085. |
| NATRO-026 | Заменяет NATRO-024 в части доказанности источника и all-or-nothing публикации. Отказ одного Trip-2 getter/единицы не блокирует raw-диагностику остальных; поле проверяется отдельно, недоступность явно инвалидирует его старое значение. Binder death не оставляет старую поездку свежей. ID раскладок сохраняются, старые PA/ITripData и локальный счётчик поездки не возвращаются в HUD/DIM. Диагностический запрет уточнён NATRO-027 после разбора исходных PCAP. Сигналы 30878/30957/30956 и масштаб расстояния пока кандидаты: исторические raw=-1 и фото с прочерками не подтверждают поддержку на машине. Время из округлённой средней скорости является оценкой, а не доказанным штатным временем. Полное восстановление требует установления реально работающего штатного источника. | `ОБРАБОТКА НЕДОСТУПНОСТИ В ПОДПИСАННОЙ 2.8.8; ИСТОЧНИК НЕ ПОДТВЕРЖДЁН`; GATE-086. |
| NATRO-027 | По требованию 13.09 использовать уже переданные дампы и логи для поиска реально работающего trip-источника. PA33749/33751 вновь доступны только отдельным явным диагностическим чтением с raw/availability/status/format, поскольку исходная VHAL и все 25 PCAP с этим сообщением подтверждают реальную передачу и секундный масштаб времени. Заменяет запрет PA-диагностики в NATRO-024/026 и GATE-076, сохраняя запрет непроверенной подстановки в HUD/DIM. Ошибочный пересчёт времени как минут не возвращать. Единицу расстояния и stock Trip 2/reset не угадывать. Уточнение пользователя 13.09: «Поездка 2» сбрасывается только автоматически; ручной сброс не запрашивать, текущие PA-показания сначала сопоставить с фото обеих штатных поездок. | `ПОЕЗДКА НЕ ВОССТАНОВЛЕНА / ТРАНСПОРТ 1.0.1 ПОДТВЕРЖДЁН`: во втором архиве 13.09 все 40 сообщений целые. PA-время 29:04:44…29:05:31 не равно штатным 00:39 и 19:01; raw пробега 3278504. Между захватами PA-время для Trip 1 выросло на 364 с при росте экранного времени на 6 мин: общий счётчик со смещением допустим, но не доказан. Отвергнута прямая подстановка; единицы/consumer/база сброса остаются неизвестными. Смещение по фото не калибровать, тот же сбор не повторять. [Второй результат](docs/geely-kx11/research-2026-09-13-trip2/SCREEN_RESULTS_121730_RU.md), GATE-086 открыт. |

| ID | Проверка | Приёмка |
|---|---|---|
| GATE-082 | Повторная загрузка без свечения | По 20 холодных запусков каждой карты и по 10 resize/disable-enable/reconnect. Видео ≥30 fps: нет белого/серого промежутка, карта действительно открывается после готовности и не остаётся чёрной. Старые ACK другой generation/session игнорируются; режим дорог на прозрачном фоне и обычная дневная карта работают.  13.09.2026: отложенная проверка первого кадра и диагностика ACK/пикселей включены в проверенную подписанную пару 2.8.9; подтверждения работы новой пары на KX11 ещё нет.  Новый результат пользователя после пары 2.8.9: карты не работают; аппаратная проверка отрицательная. |
| GATE-083 | Несколько событий впереди | На одинаковом маршруте заранее видны несколько последовательных камер и другие события, а не только ближайшее. Проверить >8/32 маршрутных записей в replay, близкие разные ID, HUD Speed/Yandex дубль, все режимы тегов, развязки, проезд, возврат и смену маршрута. Пины и направления появляются/исчезают вместе, фоновые ALWAYS-события сохраняются. |
| GATE-084 | Сопоставление альтернатив | Синхронно сравнить основной Navigator/HUD/приборку: все штатные альтернативы, ветви, текст, нулевая дельта и дополнительные бейджи. Нет выдуманных строк/якорей/лишнего общего префикса. В конфликте с обязательным знаком уступает карточка, не линия. Полный визуальный паритет не считать достигнутым без этого сравнения. |
| GATE-085 | Геометрия и привязка всех выносок | Восемь направлений, крайние масштабы/скругления/обводки, длинный и короткий текст, карта с наклоном/поворотом. Хвост непрерывно примыкает к корпусу и указывает на правильный объект. Светофор: таймер отсутствует/0/1/99, смены цвета и формы, stock и fallback; рядом расположенный другой светофор не исчезает. |
| GATE-086 | Реальная штатная поездка | На одном автомобиле/времени подтвердить raw и единицы штатного источника относительно штатного экрана, затем наблюдать штатный автоматический сброс «Поездки 2», reconnect, ignition и частичную недоступность. Уточнение пользователя 13.09: «Поездка 2» сбрасывается только автоматически; ручной сброс не является этапом приёмки. Наличие методов SDK и совпадение арифметического примера не закрывают критерий. Пока источник не подтверждён, задача восстановления поездки остаётся открытой. |
| GATE-087 | Отображение карты после регрессии 2.8.8–2.8.9 | На KX11 установить восстановительную пару поверх текущей, проверить появление обеих карт при холодном запуске и disable/enable, с маршрутом и без него, с неполной/недоступной сетью и штатной прозрачностью; resize сохраняет видимый кадр. После первого update поверхности карта не скрывается из-за отсутствия полной загрузки тайлов. Устаревшие/отозванные поверхности не открывают новую. Белый засвет проверяется отдельно по GATE-082 и не считается исправленным восстановлением показа. |

## 12. Журнал изменений реестра

- **16.09.2026:** ANCS-015, NATRO-029/030, MUSIC-022…024, MAP-067/068 и GATE-096…100: поручены исправления после 2.9.7, сверены mSaver 2.8.1 и видео; привязка альтернативы перенесена дальше по своей ветке. По повторному поручению добавлена отдельная диагностика белого старта HUD/приборки без блокировки показа. Подробности и ограничения: [разбор 16.09](docs/FIELD_FIXES_2026_09_16_RU.md). Код подготовлен для 2.9.8; аппаратные критерии открыты.

- **13.09.2026, опубликована отложенная проверка кадра и пройден полный CI:** commit `f48692a6385c67af5baef985cdcea01dea01bcdc`, tree `11ee25131588960fb1895b78dbdd52bdaa07b177` побайтно равен локальному. CI `34752272383` успешен: все unit-тесты и компиляция Natro, все исходники Navigator, тесты инструментов, отдельная проверка отсутствия APK. 17 локальных replay также прошли. Это завершённый кандидат исходников для следующей согласованной сборки; повторять текущий map-сбор без обновления диагностических состояний не требуется. GATE-082 остаётся открытым, единственная runtime-причина не объявляется доказанной. [Протокол](docs/map-startup-2026-09-13/deferred-readback-verification.json).

- **13.09.2026, получен полный журнал отказа карт:** `Natro-Map-Check-20260913-131720-b8aa36.zip`, SHA-256 `586b7b5300e0f0666025811fa6d25df34b8178d7f251931b506bfbaa1f17b766`, 196893 байта. CRC и 58 записей FILES проверены; 19 чтений успешны за 11,29 с. Хеши установленных Natro 2.8.8 и Navigator mapfix точно совпали с выданными. После mapfix девять успешных attach; 60 прежних ошибок listener относятся к периоду до установки. Окна и GlLayer присутствуют, но состояния ACK/readback в этой версии не записывались: из отсутствия записей нельзя выводить отсутствие событий. Аудит фактического Natro DEX подтвердил readback внутри Android 9 draw через onSurfaceTextureUpdated. Он вынесен в очередь после отрисовки, отменяется при смене Surface, реентерабельный callback не создаёт цикл; прежние пороги и три кадра сохранены. Добавлена ограниченная диагностика producer/ACK/пикселей. Шесть новых и 11 прежних локальных проверок прошли; все 36 исходников Navigator скомпилированы. Это исправление нарушения API, не доказательство единственной аппаратной причины. Новый APK не выпускается до отдельного разрешения по действующему правилу пользователя. GATE-082 открыт, все 350 ID сохранены. [Разбор и ограничения](docs/map-startup-2026-09-13/MAP_CHECK_131720_RU.md).

- **13.09.2026, выдан отдельный сборщик отказа карт:** `Natro-Map-Check-macOS-v1.0.0.zip`, 16259 байт, SHA-256 `7d45e79ebfd38d95202ea639be72300e16b4b7c45f16ffc2ca61f1919f28abee`. Все пять runtime-файлов ZIP побайтно совпадают с опубликованным commit `cfd750d67affd1f6aa5f480512ec370e5560c59a`, tree `d7b743d36fe0dfb0734968f38f4231eb6e85cae6`. Проверены CRC, хеши, executable mode и упакованный launcher через fake ADB; восемь офлайн-тестов успешны. Сборщик запускается на Mac при текущем отказе и сохраняет Android-диагностику в ZIP до 90 секунд, включая частичные результаты. Проверка на KX11 и восстановление карт не заявляются, GATE-082 открыт. [Протокол выдачи](docs/map-startup-2026-09-13/map-collector-1.0.0-release.json).

- **13.09.2026, карты не запускаются и после mapfix:** пользователь сообщил о сохраняющемся отказе обеих карт после обновления Navigator. Выданный mapfix не прошёл запуск на KX11; NAV-018/GATE-082 остаются открытыми. В фактическом APK сверены обязательные декларации создания окна, Map, WeakReference listener и SurfaceFactory/addSurface, нового несовпадения этих сигнатур не найдено. Журнала Android в trip-архиве нет; runtime-причина следующего отказа пока неизвестна. Подготовлен отдельный Mac-сборщик `tools/geely-map-check` 1.0.0: ограниченные logcat, журнал Natro, хеши/версии APK, службы, окна, дисплеи и графика. Восемь офлайн-тестов, включая запуск упакованного launcher, прошли; на KX11 сборщик ещё не запускался. Приложения и настройки не меняются, новый APK не выпускался. [Подробности](docs/map-startup-2026-09-13/POST_MAPFIX_FAILURE_RU.md).

- **13.09.2026, получен результат сборщика 1.0.1:** архив `Natro-Trip-Check-20260913-121730-3feae8.zip`, SHA-256 `634df4825bf7fbd75a66a9f443b6b7c90c36d3dc11328d304bee279e45365423`, и фото IMG_8379/8380 прочитаны. Все 40 пакетов целые без восстановления, CRC/FILES/IPv4/UDP checksums проверены; stderr отделён. Это закрывает проверку исправленного транспорта на данном KX11. Штатные Trip 2: 4,9 / 00:39 / 19,9 / 8; Trip 1: 7439,7 / 19:01 / 10,6 / 24. PA33749=104684…104731, PA33751=3278504. Прямая подстановка по-прежнему не совпадает; рост PA на 364 с между снимками Trip 1 при росте фото на 6 мин допускает общий счётчик с базой сброса, но не доказывает его. Единицы и база не подбираются по фото, повтор узкого захвата не нужен. NATRO-027/GATE-086 открыты, все 350 ID сохранены. [Сопоставление](docs/geely-kx11/research-2026-09-13-trip2/SCREEN_RESULTS_121730_RU.md).

- **13.09.2026, выдан новый сборщик по требованию пользователя:** после вопроса «Ну и где новый сборщик?» упакован и передан `Natro-Trip-Check-macOS-v1.0.1.zip`, 12933 байта, SHA-256 `8c69f3ed6103c00e0224d0d98946c2268d89df3d5f8a91cf05f67b718c1da9df`. Все четыре исходных файла ZIP побайтно совпадают с опубликованным commit `bdc290e1bcef6ff617815b7a9fcbf35cc4af9fce`, tree `b6fb183c2d566df2d5db316ce7a5609107ba5cd8`; CI `34748601272` успешен. Дополнительно проверены CRC, SHA манифеста, executable mode launcher и запуск `--plan` из распакованного пути с пробелами. В 1.0.1 исправлен транспорт PCAP и добавлена проверка раздельных потоков/кода выхода; фильтр данных остался прежним. Это новый ZIP ранее опубликованного исправления, не найденный штатный trip-источник. Физический запуск версии 1.0.1 на KX11 и GATE-086 остаются открытыми. [Протокол выдачи](docs/geely-kx11/research-2026-09-13-trip2/collector-1.0.1-release.json).

- **13.09.2026, прямое разрешение и выпуск Navigator mapfix:** пользователь ответил «Собирай» на предложение собрать исправленный Navigator. Из опубликованного commit `844e22a0acec8331a32faf13880843dbedebc297`, tree `e318db746af5711d6aa506f32ba25a258d5840e3` заново скомпилирован весь мод и собран APK из точного baseline. Файл `Navigator-30.3.0-Natro-2.8.8-mapfix-signed.apk`, 155145635 байт, SHA-256 `1bb5ba22cd2a60726414779fa9d8ebb37973ee756f4e9f401f9efc5bc63da4a2`, подписан прежним сертификатом. Проверены v2/v3, один подписант, API 26–27/28, zipalign 16 KiB, CRC, badging, ABI, оба вызова нового binding и CAP_MAP_CONTENT_READY в фактическом DEX. От предыдущего подписанного Navigator изменился только classes19, остальные 17226 payload равны. Новый Natro не собирался: установленная 2.8.8 совместима. GATE-082 не закрывается до проверки обеих карт на KX11. [Протокол](docs/releases/2.8.8-mapfix/README_RU.md).

- **13.09.2026, получены записи обеих штатных поездок:** архив `Natro-Trip-Check-20260913-113103-9f194d.zip` и IMG_8377/8378 прочитаны, все SHA из FILES.json проверены. Наш collector 1.0.0 через exec-out смешал tcpdump stderr с PCAP и ошибочно сообщил partial/0 сообщений. Из каждого файла строго удалены только 81 байт стартовой строки и 78 байт конечной статистики; все 40 исходных пакетов сохранены, длины, маршрут и checksums проверены. Штатная «Поездка 2»: 4,9 км / 00:32 / 19,9 / 9; «Поездка 1»: 7439,7 км / 18:55 / 10,6 / 24. PA33749 продолжает 104311…104367 секунд, PA33751=3278504; соответствие обеим строкам не найдено. Нет EXIF времени и события автоматического сброса. Исходник collector 1.0.1 проверяет бинарный транспорт, stderr и exit code до записи; 15 его тестов и четыре строгого восстановления прошли. Рабочий источник поездки не объявляется найденным, GATE-086 открыт. [Сопоставление и границы](docs/geely-kx11/research-2026-09-13-trip2/SCREEN_RESULTS_RU.md). Все 350 прежних ID сохранены.

- **13.09.2026, подтверждена пара 2.8.8 и найден дефект запуска:** пользователь подтвердил, что обновлён и Navigator; гипотеза об оставленном старом моде снята как основной путь расследования. Проверен фактически выданный Navigator SHA-256 `d2620fc5dae6ef05a26aa079ea3d272e498b6a6e0b4d765add772fcf9730a70f`: в classes12.dex оба Map/MapBinding объявляют setMapLoadedListener(WeakReference), перегрузки с MapLoadedListener нет. Прежний вызов бросает NoSuchMethodException до addSurface для HUD и приборки. Исправлены регистрация/очистка через MapLoadedListenerBinding, сохранены сильное владение listener, generation/session ACK и pixel-защита. Четыре новых теста воспроизвели прежнюю ошибку, проверили исправленное связывание/независимость карт/снятие и отказ native-регистрации; вместе с семью прежними map/trip тестами прошли 11 проверок. Подробности и воспроизводимый аудит исходного APK — `docs/map-startup-2026-09-13/README_RU.md`. Исходниковый результат не объявляется аппаратной приёмкой; GATE-082 остаётся открытым. Новая сборка APK требует ранее установленного пользователем отдельного согласования.

- **13.09.2026, карты полностью отсутствуют после 2.8.8:** пользователь сообщил, что карта больше не отображается ни на HUD, ни на приборке. NAV-018 переведён в аппаратную ошибку; прежний успешный CI и проверенная подпись не являются подтверждением запуска карт. Проверка исходников установила два отдельных обязательных условия: совместимый Navigator объявляет CAP_MAP_CONTENT_READY (0x10000), затем MapLoadedListener/текущая generation дают ACK и проходят три содержательных кадра. При отсутствии capability не передаётся ни одна Surface; при отсутствии ACK либо положительной pixel-проверки обе карты остаются скрытыми. Наличие старого Navigator пока не установлено: сначала уточнить установку именно Navigator из пары 2.8.8, не обвинять пользователя и не объявлять гипотезу причиной. Новых логов этого отказа нет. APK по этому сообщению не выпускался; исследование Trip 2 сохраняет открытый GATE-086.

- **13.09.2026, продолжение и уточнение автоматического сброса:** пользователь потребовал конкретного следующего действия («И что дальше?») и уточнил: «Поездка 2» сбрасывается только автоматически. Это уточняет NATRO-027/GATE-086: не требовать ручного сброса «Поездки 2» и не смешивать её со сбросом промежуточного пробега. В уже переданном XCSettings2 разделены ручные сбросы группы `mLlTrip1` и выбор условия автоматического сброса группы `mRlTrip2`; подробности и хеши — в `docs/geely-kx11/research-2026-09-13-trip2/stock-reset-route.json`. Подготовлен Mac-сборщик `tools/geely-trip2/collect_trip_screens.py`: два ограниченных пассивных снимка IPCP одновременно с фото штатных «Поездки 2» и «Поездки 1». Сравнение нужно для установления принадлежности PA-полей и единиц пробега; оно не доказывает их заранее. Исходные дампы повторно не запрашиваются, текущие счётчики не меняются, APK не выпускается. Завершение офлайн-проверок сборщика не означает аппаратную приёмку; GATE-086 остаётся открытым.

- **13.09.2026, найденный исходный PA-путь:** повторно декодированы все 25 PCAP с trip-сообщением из прежнего каталога: 8 архивов, 222088 пакетов, 1928 сообщений (включая дубли событий между интерфейсами). Native VHAL связала PA33749/33751 с IPCP006e/00c8, 712 байт, offset0x30/0x50. Время идёт в секундах: прежняя трактовка минутами неверна в 60 раз. Все захваты имеют постоянный пробег, его единицы и идентичность штатному сбросу остаются открыты. Добавлены воспроизводимые скрипты и отдельное фоновое raw-чтение с частичными отказами и защитой Binder generation. Новый NATRO-027 уточняет PA-диагностику; старые 349 ID сохранены. Это исходниковое исследование, не исправленная аппаратно поездка и не новый APK.


- **13.09.2026, повторное требование восстановить поездку после 2.8.8:** пользователь отверг остановку на raw=-1 и требует использовать ранее переданные дампы прошивки и логи для нахождения реального источника штатной «Поездки 2». Начат целевой разбор пути от штатного DIM-экрана через системные службы и IPC до пробега, времени, средней скорости и единиц. Проверки трёх выбранных SDK-констант недостаточно. NATRO-026/GATE-086 остаются открытыми; запрещено выдавать предположительные IDs, общий одометр или локальный накопитель за штатную поездку.

- **13.09.2026, команда «Ну делай давай, я уже устал умолять и спрашивать тебя»:** завершён выпуск Natro `2.8.8 / 208021321` и совместимого Navigator `30.3.0 / 739564630`. Защищённый CI `34740687264` успешен на опубликованном commit `1ad7e8e1242a4e65a147f21fdf989b14d3183f73`, tree `65f8ec622c8bd025e66b5a4684cb97ed1cdc169f`. Прежний ключ восстановлен и проверен; выданы ровно два APK без HUD Speed. Скачанные файлы проверены по хешам, подписям v2/v3, одному общему сертификату, пакетам/версиям и zipalign. Реестр и отчёты обновлены; 349 постоянных ID сохранены. NAV-018/MAP-060…063 включены в подписанную пару, но аппаратная приёмка GATE-082…085 не получена. Проверка десяти DEX-копий каждого текущего Trip-2 ID не нашла конфликта ID; штатные данные поездки не восстановлены, NATRO-026/GATE-086 открыты. [Файлы, проверки и границы](docs/releases/2.8.8/README_RU.md).

- **13.09.2026, требование закончить именно релиз:** после зелёного полного CI `34739583540` пользователь повторно потребовал готовый релиз. Подготавливается Natro `2.8.8 / 208021321` и обновлённый Navigator `30.3.0 / 739564630` из той же ветки; новая пара обязательна для `CAP_MAP_CONTENT_READY`. Защищённый workflow `.github/workflows/release-natro-2.8.8.yml` повторно выполняет весь JVM/инструментальный набор, затем подписывает прежним сертификатом. Выдаются ровно два APK без HUD Speed. Статус подписи фиксируется только после её успеха. Рабочая штатная «Поездка 2» не восстановлена; NATRO-026/GATE-086 и аппаратные критерии карт не закрываются выпуском.

- **13.09.2026, публикация и полный CI без APK:** ветка `feature/natro-map-trip-audit-20260912`, проверенный commit `6c20f55d`, CI `34739583540` — 1 881 JVM-тест / 369 наборов, 70 тестов инструментов, полная Java-компиляция Navigator с Android 36. Все проверки успешны; APK и подпись не создавались. Все 349 постоянных ID сохранены. Подтверждена обработка недоступности Trip2, но рабочий штатный источник ещё не найден; GATE-082…086 остаются открытыми.

- **12.09.2026, повторная регрессия и команда «ну так исправляй»:** рассмотрены IMG_8371(1).mp4, IMG_8373(2).jpeg, IMG_8374(1).jpeg и фото поездки 607F8570…jpeg. Добавлены NAV-018, MAP-060…063, NATRO-026 и GATE-082…086. Старые NAV-017/MAP-059/NATRO-024 сохранены как заменённые, GATE-080 вновь отмечен отрицательным результатом. Исходниковый кандидат не является выпущенной 2.8.7; новая сборка/подпись не запускалась. Найдена штатная фабрика альтернатив: она сама выбирает текст, цвет и значок по данным конкретного маршрута; вместо собственного округления используется её логика. Источник поездки и аппаратная приёмка всех изменений остаются открытыми.

- **11.09.2026, видео белого первого кадра и падение reader 2.8.5:** видео
  `IMG_8363.mov` (SHA-256 `ac43f94a9bc1511076e4c2589a68ff9980e1e01fd49a294c512ad3effbbb2dd4`)
  аппаратно отклонило NAV-016/GATE-069: область карты приборки становится белой до появления
  тёмного MapKit-кадра, тогда как остальная композиция остаётся чёрной. Первый
  `onSurfaceTextureUpdated` оказался уведомлением служебного буфера, а не подтверждением
  содержимого producer. Фото `IMG_8359.jpeg` (SHA-256
  `64ebfb8746e98ebf8f3836a2354a680ac70e0c7433fcc093c21e4286eaf57967`) отдельно фиксирует
  Natro 2.8.5, поток `hud-navigation-reader`, `StackOverflowError` и повторяющийся
  `Collections$UnmodifiableCollection.isEmpty`. Исходная причина — повторное оборачивание уже
  неизменяемых parsed-списков на каждом snapshot. Добавлены `NAV-017/NATRO-025` и
  `GATE-080/081`; callback gate обеих карт заменяется проверкой малой выборки пикселей, а
  навигационные списки получают один устойчивый immutable snapshot. Исходники опубликованы в
  commit `593b711`; обычные CI `34625307587/34625307479` и защищённый CI
  `34626014981` / run 272 прошли. Исполняемый commit `a5cbf6c2d6491cd6158d7be4a95cb555a481815d`,
  дерево `7388f4f8676386b909bbc9b455622940e9db977a`; Natro и Navigator подписаны прежним
  сертификатом `6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`.
  Аппаратные критерии открыты. Все прежние ID сохранены; всего **338 ID:
  257 требований и 81 критерий**.

- **11.09.2026, подписанная пара 2.8.6 по аппаратным фото и сообщению о задержке:** фото штатной приборки (`17,4 км / 00:43 / 11,5 / 24 км/ч`) и Natro отвергло PA-пару 2.8.5; она заменена typed CarSignal `DstTrvld2` и штатной средней скоростью с единицей. Исправлены identity-cache авторазмера, зависимость полилинии альтернативы от metadata выноски, stale MediaSession/Binder очередь и два доказанных main-thread hot path без снижения качества/FPS. Добавлены `MAP-059`, `CARD-025`, `NATRO-024`, `MUSIC-014` и `GATE-076…079`; прежние ID сохранены, всего 334 ID: 255 требований и 79 критериев. Обычные CI `34612692293` и `34612692371`, затем защищённый CI `34613313248` / run 269 прошли; исполняемый commit `a4e8086a08f1146286c086f5810cb006f302d1fa`, дерево `b8a4e057bead0d81aac3011f3daea67d4b383ae3`. Подписаны ровно Natro и Navigator прежним сертификатом `6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`; аппаратные `GATE-076…079` открыты.

- **11.09.2026, подписанная пара 2.8.5:** опубликованы исполняемый commit
  `96155d45e44a8eaa4cdd54924f07f2d4c34b1ed6` и дерево
  `f15006bb1fb5ed64d2aca3c043e428acdc3f4d3a`. CI 34560271542 прошёл
  1 875 тестов приложения в 368 наборах и 56 проверок инструментов без ошибок и
  пропусков; все 387 файлов манифеста кандидата проверены. Защищённый CI 34560271547
  (попытка 2) повторно собрал и проверил пару, сверил точный исходный Navigator 30.3.0
  и подписал Natro 2.8.5 / 208021318
  (`c96c977ceb036674226b9bad6c8f46c87bda05ceedd513bb7fcb17d22549e1e0`)
  и совместимый Navigator
  (`921359eb05b2ee5ef055dc35aa776498c9fd75255c50b5771b10499bb850626d`)
  прежним общим сертификатом
  `6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`.
  `NAV-016`, `MAP-057/058`, `CARD-022…024`, `NATRO-022/023` переведены
  в состояние «в составе подписанной 2.8.5 / нужен KX11». Все 17 222 защищённые
  записи исходного Navigator сохранены; относительно подписанной пары 2.8.4 изменился
  только payload `classes19.dex`, остальные 17 226 общих payload совпадают.
  Аппаратные `GATE-069…075` не закрывались; числовой эффект CPU не заявляется до
  одинаковых прогонов 2.8.4/2.8.5 на KX11.

- **10.09.2026, CPU и прямое разрешение выпуска 2.8.5:** пользователь поручил включить
  безопасные CPU-оптимизации в следующий выпуск, больше не запрашивать подтверждений, собрать
  и подписать APK прежней подписью и опубликовать исходники с обновлёнными требованиями.
  Добавлены `NATRO-023/GATE-075`. В hot paths кэшируются измерения авторазмера синей карточки
  и подготовленная геометрия выносок; одна строка рисуется без `StaticLayout`; неизменные
  alternatives/events не копируются и не сканируются повторно; Liang–Barsky clipping больше не
  создаёт массивы; одинаковая HUD-телеметрия не вызывает перерисовку; PA Trip 2 callback живёт
  только при наличии потребителя. Разрешение, FPS, AA, частоты данных и функциональный состав не
  изменены. Числовой эффект CPU и отсутствие аппаратной регрессии проверяет KX11 `GATE-075`.
  Следующая идентичность зафиксирована как **Natro 2.8.5 / 208021318**, совместимый Navigator
  сохраняет **30.3.0 / 739564630**. Всего 326 ID: 251 требование и 75 критериев.

- **10.09.2026, доработки после 2.8.4 по аппаратной проверке:** добавлены
  `NAV-016`, `MAP-057/058`, `CARD-022…024`, `NATRO-022` и `GATE-069…074`.
  Исходники вводят first-frame gate двух карт, возвращают штатные MapKit labels вместо
  точечных подписей 2.8.4, фильтруют/дополняют альтернативы, добавляют четыре независимых
  режима одной строки, максимальный предпросмотр и автоширину/автовысоту синей карточки.
  Источник trip distance/time
  заменён на PA «Поездка 2» после сообщения пользователя о подстановке общего одометра
  37 278 км и нулевого времени; единицы всё ещё требуют парной проверки. Локальные Python-
  контракты пройдены, typed Trip 2 source компилируется против комплектного ECARX JAR; полный
  Android Gradle-прогон в текущей среде не выполнен из-за недоступной загрузки Gradle 8.14.2.
  APK не собирался, ничего не публиковалось, аппаратные критерии открыты. Всего 324 ID:
  250 требований и 74 критерия.

- **10.09.2026, подписанная пара 2.8.4:** опубликованы исполняемый commit
  `6f79db61fc9c2bcc0b4be07d61c3eda296f8c4ca` и дерево
  `2790aba52e74447d45e6de6c9051a2022b67927c`; CI 34438474171 прошёл 1 874 теста
  приложения в 368 наборах и 51 проверку инструментов без ошибок и пропусков. Из точного
  CI-кандидата стабильным общим сертификатом подписаны Natro 2.8.4 / 208021317
  (`3389b0c66ebde0026ac7d21c96950e54d7db8a10cc6460711942edcac7f5772a`) и совместимый
  Navigator 30.3.0 (`9bc21097fe8949b52f048d46a96bda98c585ef1ccc47f68b06b1df327400e2f6`).
  `CARD-021`, `MAP-053/055/056`, `CLUSTER-025/026`, `NATRO-021` и `MUSIC-013` переведены
  в состояние «в составе подписанной 2.8.4 / нужен KX11». Все 17 222 защищённые записи
  Navigator сохранены; относительно 2.8.3 изменился только payload classes19. Аппаратные
  `GATE-057` и `GATE-062…GATE-068` не закрывались.

- **10.09.2026, разрешение на сборку:** пользователь дал прямую команду собрать APK со всем
  пакетом изменений 09.09. Поскольку 2.8.3 / 208021316 уже опубликована, следующая совместимая
  версия зафиксирована как **Natro 2.8.4 / 208021317**; Navigator сохраняет пакет и базовую
  версию **30.3.0 / 739564630**, но должен включать новый classes19 и быть подписан тем же общим
  сертификатом. Команда разрешает сборку; аппаратные `GATE-062…GATE-068` остаются открытыми до
  проверки на KX11.

- **09.09.2026, реализация пакета и маршрутные подписи:** `CARD-021`, `MAP-053/055`,
  `CLUSTER-025/026`, `NATRO-021` и `MUSIC-013` переведены в состояние «в коде / нужен KX11»;
  аппаратные критерии не закрыты. По последнему уточнению добавлены `MAP-056/GATE-068`:
  отдельный режим формирует подписи только из named sections активного `DrivingRoute` и ставит
  их нативным текстом MapKit на его геометрию, скрывая фоновые labels. Для приборки добавлена
  повторная durable-проверка enabled на границе endpoint, чтобы поздний callback старого окна не
  отменял off. Для текущей поездки единицы ECARX raw distance/time оставлены явной аппаратной
  гипотезой. APK не собирался. Всего 311 ID: 243 требования и 68 критериев.

- **09.09.2026, карточка, альтернативы, каталог приборки, текущая поездка, lifecycle и медиакнопки:** по новым сообщениям
  пользователя добавлены `CARD-021`, `MAP-055`, `CLUSTER-025/026`, `NATRO-021`, `MUSIC-013` и аппаратные
  `GATE-062…GATE-067`. Зафиксированы отдельные цвета auxiliary, запрет автоматического уменьшения
  трёх шрифтов, отключаемые альтернативные полилинии с выносками и коллизиями, независимая синяя
  карточка/паритет навигационных элементов приборки, а также пробег, время, расход и средняя
  скорость текущей поездки для HUD и приборки. Для средней скорости отдельно зафиксирован
  производный источник при отсутствии публичного vendor callback. Дополнительно закреплены
  симметричный off lifecycle приборки относительно mNavi и отдельный ограниченный канал физических
  медиакнопок MConfig без общей очереди выбора сессии/диагностики. Реализация ведётся без сборки
  APK до отдельного подтверждения пользователя. Всего 309 ID: 242 требования и 67 критериев.

- **01.09.2026:** создан единый реестр; восстановлены требования за 25.08–01.09; зафиксирован
  обязательный разрыв между «есть в коде» и «подтверждено на KX11»; добавлен release gate для
  преобразования скорости камер и правило постоянного обновления файла.
- **01.09.2026:** CI run 167 полностью прошёл; подтверждены автоматические проверки нормализации
  скорости, состава Navigator DEX, границ baseline и общей подписи. Визуальная и аппаратная
  проверка перечисленных функций на KX11 намеренно оставлена незакрытой.
- **01.09.2026:** повторный аудит истории и документов выпусков выявил, что часть точных условий
  была спрятана в общих формулировках. Добавлены отдельные пункты для DIM-панели, пяти панелей
  11–15, второго курсора/скачков карты, фоновой работы карт, кнопки окна, конечной точки,
  свежести маршрута, порядка и размеров слоёв, обратимой линии маршрута, точных карточек,
  сигналов 360/парктроника, активной data-SIM, границ ответственности Bluetooth и MediaSession.
- **01.09.2026:** по журналу `status-widget-debug(20260901-144416).txt` добавлен P0-дефект
  `NAV-011`: три последовательных завершения Navigator через 13/10/9 секунд. Повторно запрещён
  automotive `NavigationLayer` на независимых картах; аппаратный gate увеличен до 30 минут в
  каждом режиме. По `IMG_8179.jpeg` добавлен `NATRO-014`: accessibility восстанавливается тихо,
  а полный и сокращённый форматы компонента считаются одной записью.
- **01.09.2026:** для исправлений `NAV-011` и `NATRO-014` собрана и подписана пара 2.6.1 из
  дерева `b0845312145e428fc69ef654fcd2329afb14dd5d`; CI run 173 пройден. Итог не помечен как
  аппаратно подтверждённый: обязательны `GATE-007` (по 30 минут в двух режимах) и `GATE-008`
  (холодная загрузка и два входа в настройки без повторного Toast).
- **01.09.2026:** аппаратная проверка 2.6.1 по `IMG_8187.jpeg`, `IMG_8185.jpeg`,
  `IMG_433214B6-4907-4D12-93FB-E8D24594356F.jpeg`, `IMG_8184.jpeg` и `IMG_8183.jpeg`
  повторно открыла `WIN-005`, `WIN-006`, `WIN-009`, `MAP-008` и `MAP-009`. Добавлен строгий
  `MAP-023`: самодельные знаки поворотов запрещены, нужен штатный стиль стрелок полилинии MapKit.
  По отдельному сообщению добавлены `CLUSTER-017` и `GATE-009`: карта панели обязана запускаться
  на холодном старте без входа в настройки.
- **01.09.2026:** в 2.6.2 самодельные знаки поворотов заменены на штатные стрелки MapKit с точной
  `PolylinePosition`, ось названий улиц исправлена, показ кнопки перенесён в глобальный touch hook,
  top inset повторно применяется к позднему дереву контролов, а приборная панель сама запускает
  Binder endpoint до первой surface. CI run 181 и статические release-gates пройдены; результат
  честно оставлен `В КОДЕ / НУЖЕН KX11` до аппаратной проверки.
- **01.09.2026:** по `IMG_8188.mp4` и `status-action-session(6).json` добавлены `SHADE-001…007`:
  отдельная редактируемая шторка Natro должна заменить окно `ecarx.notificationcenterui` без
  одновременного показа, не отключая весь SystemUI; отключение обязательно обратимо и требует
  точного component-level исследования и recovery через подтверждённый root ADB.
- **01.09.2026:** пользователь дал прямую команду начать реализацию `SHADE-001…007`; статусы
  переведены в `В РАБОТЕ`. Первоначальный каталог строится из уже поддержанных Natro элементов,
  а отключение ECARX остаётся заблокированным до точного определения безопасного компонента.
- **01.09.2026:** добавлена первая реализация системной шторки: отдельный main-display overlay,
  жест/анимация/Back, часы, дата, медиа, громкость, яркость, независимые действия, живой
  move/resize/style-редактор, boot-autostart и safety-сокрытие при внешних автомобильных окнах.
  Android CI компилирует обе конфигурации и завершает все 1760 unit-тестов; аппаратные пункты не
  переводятся в `ГОТОВО` до проверки KX11. Точный компонент `ecarx.notificationcenterui` всё ещё
  должен быть получен read-only аудитом до любого отключения штатной панели.
- **02.09.2026:** аппаратная проверка 2.6.3 открыла критический дефект `SHADE-008`: стандартный
  жест не открывает панель, а после попытки открытия невидимое полноэкранное overlay-окно
  перехватывает все касания Natro и не позволяет снять лог. `SHADE-001` и `SHADE-005` возвращены
  в статус `ОШИБКА`; до исправления пользователю предписано отключить шторку после перезагрузки.
- **02.09.2026:** пользователь сообщил о мерцании всей карты одновременно на HUD и панели
  приборов и подтвердил отсутствие видимых стрелок поворотов на полилинии. Добавлены `NAV-012`,
  `GATE-010`, `GATE-011`; `MAP-009` и `MAP-023` возвращены в статус аппаратной ошибки до
  доказанного видимого результата на KX11.
- **02.09.2026:** аудит нашёл две конкретные причины: обе независимые карты заменяли геометрию
  маршрута до 10 раз/с и могли пересоздавать `OffscreenMapWindow` при resize/временной
  невидимости, а стрелки копировали документированный штатный флаг `enabled=false`. Геометрия
  маршрута теперь неизменна, прогресс скрывается обратимым `Subpolyline`, lease surface не
  отзывается при кратком скрытии и не публикуется заново при resize; повороты добавляются
  `RouteHelper.addManeuvers` и получают явно включённый штатный стиль. Просроченный маршрут также
  отбрасывается перед повторным включением слоя, поэтому старые стрелки не могут вернуться после
  паузы. Автоматические контракты добавлены, но `GATE-010` и `GATE-011` остаются открытыми до
  проверки на KX11.
- **02.09.2026:** исправлен ошибочный вывод об отсутствии подписи: в постоянном хранилище найдены
  `status-widget-ha-update.jks` и приватный резервный архив с паролем. Сертификат и alias сверены,
  выпуск 2.6.4 подписан тем же ключом; добавлено постоянное правило `REL-015`, запрещающее
  повторно запрашивать комплект у пользователя без проверки обеих сохранённых копий.
- **02.09.2026:** пользователь заменил самодельные подписи улиц на требование брать их штатный
  вид непосредственно из дорожного слоя Яндекса по эталону `IMG_8189.jpeg`. `MAP-008` отмечен
  заменённым, добавлены `MAP-024` и `GATE-012`: bitmap/Canvas-надписи запрещены, прежний режим
  «только на маршруте» мигрирует на нативные дорожные подписи MapKit.
- **02.09.2026:** реализация `MAP-024` собрана в Natro 2.6.5 и Navigator 30.3.0 из commit
  `21956ddf1c5b98ad85c1cb901972a5746013e183`; CI run 208 и все статические release gates
  пройдены. Пункт переведён в `В КОДЕ / НУЖЕН KX11`, а визуальный `GATE-012` намеренно не
  закрыт до проверки штатного вида и изгиба подписей на HUD и панели приборов автомобиля.
- **02.09.2026:** добавлено `MAP-025`: пользователь потребовал отдельные настройки цвета,
  цвета и толщины обводки и длины штатных стрелок поворотов. Уточнено, что длина пропорционально
  меняет наконечник, но не ширину тела; ширина обязана следовать толщине маршрутной линии.
  Добавлен аппаратный критерий `GATE-013`.
- **02.09.2026:** пользователь дал прямое разрешение выпустить подписанную совместимую пару с
  реализацией `MAP-025`. Для следующего выпуска зафиксированы Natro `2.6.6` / `208021299` и
  неизменная идентичность Navigator `30.3.0` / `739564630`; HUD Speed функционально не меняется.
- **02.09.2026:** CI run 212 и окончательная проверка подписанной пары 2.6.6 прошли. Natro и
  Navigator имеют один сертификат `6e9855ae…65c75`, Natro увеличил `versionCode` ровно на один,
  а Navigator сохранил пакет и версию; исходное дерево и контрольные суммы зафиксированы выше.
- **02.09.2026:** по `IMG_8192.jpeg` и `IMG_8196.jpeg` добавлены `MAP-026…028`: общий размер
  сектора камеры заменён независимыми длиной и шириной только дальнего основания, добавлен цвет,
  знак камеры/скорости должен стать одним компактным штатноподобным кругом, а минимальная длина
  стрелок поворота снижена с 50% до 10%. Старое значение сектора мигрирует в обе новые настройки.
- **02.09.2026:** пользователь сообщил, что изменение размеров карты HUD растягивает старый кадр.
  Добавлены `NAV-013` и `GATE-015`; установлено, что прежний resize менял лишь метаданные уже
  созданного viewport. Теперь новая геометрия получает новую generation и отдельный
  `OffscreenMapWindow`, а последний готовый буфер остаётся на экране во время короткой пересборки.
  Это уточнение заменяет более раннее предположение, что surface нельзя повторно публиковать при
  resize: повторная публикация необходима, но выполняется без detach-only интервала.
- **02.09.2026:** пользователь дал прямую команду немедленно собрать APK. Для выпуска зафиксированы
  Natro `2.6.7` / `208021300` и совместимый Navigator `30.3.0` / `739564630`; оба должны быть
  подписаны стабильным сертификатом проекта. HUD Speed Bridge функционально не меняется.
- **02.09.2026:** первый CI run 214 был остановлен до выпуска из-за необъявленной локальной
  переменной только в новом source-contract тесте; ни один APK из него не выдавался. Тест исправлен
  отдельным опубликованным commit, после чего CI run 216 прошёл Android unit-тесты, сборку всех
  трёх DEX, baseline boundary и упаковку кандидата. Финальные Natro, Navigator и неизменённый HUD
  Speed Bridge подписаны сертификатом `6e9855ae…65c75`; версии, схемы подписи, `zipalign`,
  совместимость обновления 2.6.6→2.6.7 и контрольные суммы проверены.
- **02.09.2026:** пользователь уточнил визуальное требование после `IMG_8197.jpeg` и
  `IMG_8198.jpeg`: на знаке камеры с известной скоростью не должно быть даже маленького значка
  камеры. `MAP-027` заменён на `MAP-029`; отдельный значок сохраняется только при отсутствии
  числового ограничения, а `GATE-014` обновлён.
- **02.09.2026:** фото `IMG_8199.jpeg` и `IMG_8200.jpeg` повторно подтвердили три дефекта
  Navigator: большой верхний резерв в оконном режиме, кнопка режима справа сверху вместо штатного
  левого блока и отсутствие обратной кнопки в полном экране. `WIN-005`, `WIN-006`, `WIN-009`
  повторно открыты; добавлены строгие `WIN-010…WIN-012` и аппаратный сценарий `GATE-016`.
- **02.09.2026:** исходное дерево 2.6.8 `eb1b09892c4fb906cc0d6c2265bf5989c8a724e3`
  опубликовано commit `07e1e07aff9166e06fd37fcd010f00a9fd5d6b73`. CI run 218 успешно
  выполнил Android unit-тесты, сборку Natro, трёх изолированных DEX и baseline
  boundary. Natro `2.6.8` (`208021301`) и Navigator `30.3.0` (`739564630`) подписаны
  стабильным сертификатом `6e9855ae…65c75`; SHA-256 APK: Natro
  `debdc86a6823beae55ba66bdfab19a36b5fc313005a3d7d776c695d28c1e5ac7`, Navigator
  `3298bed59d644fc12903c6c64c409ab8b92657ffa425ff338a5ea23ca0837244`. `GATE-014` и
  `GATE-016` остаются открытыми до физической приёмки на KX11.
- **02.09.2026:** аппаратная проверка 2.6.8 провалила обе части `GATE-016`: в оконном режиме
  тап по карте вообще не показывает кнопку режима, а верхние элементы остались слишком низко.
  `WIN-005`, `WIN-006`, `WIN-009`, `WIN-010` и `WIN-012` возвращены в статус ошибки.
  Техническое требование внедрять кнопку дочерним элементом в изменяемый штатный `LinearLayout`
  заменено `WIN-013`: сохраняется точное визуальное место в левом блоке, но владельцем остаётся
  стабильный touch-прозрачный слой Natro. Добавлено `WIN-014`: для окна нужно переопределять
  listener каждого поздно созданного `PaddingtonView`, потому что штатная реализация повторно
  читает глобальный root inset и отменяет разовую коррекцию padding.
- **02.09.2026:** пользователь сообщил о повторной ощутимой задержке кнопок переключения музыки
  на руле в 2.6.8. `MUSIC-006` повторно подтверждён как аппаратная ошибка; добавлены строгие
  `MUSIC-010` и `GATE-017`, запрещающие общей очереди и тяжёлым подсистемам задерживать передачу
  каждого события в активную MediaSession.
- **02.09.2026:** пользователь повторно подтвердил провал `CLUSTER-017/GATE-009` в 2.6.8:
  включённая карта панели приборов не стартует после холодной загрузки и появляется немедленно
  только после открытия настроек Natro. В 2.6.9 boot-путь должен вызывать тот же запуск
  endpoint/lease, который сейчас неявно активирует экран настроек.
- **02.09.2026:** в дереве 2.6.9 реализован единый пакет исправлений по повторной аппаратной
  обратной связи 2.6.8. Кнопка режима остаётся в стабильном слое Natro и переустанавливается из
  глобального touch-hook; вложенные `PaddingtonView` больше не могут поздно вернуть верхний inset.
  Для руля добавлен прямой cached-MediaSession путь без синхронного поиска и общей очереди.
  Холодный старт приборной карты защищён с двух сторон: повтором публикации живой `TextureView`
  поверхности и немедленным восстановлением Binder/HELLO после внешнего DIM-запуска. Автоматические
  контракты проверяют реализацию; `GATE-009`, `GATE-016` и `GATE-017` остаются открыты до KX11.
- **02.09.2026:** по `IMG_8208.jpeg`/`IMG_8209.jpeg` пользователь подтвердил потерю второго типа
  у составной камеры, потребовал отдельный размер наконечника стрелок, а по
  `IMG_8210.png`/`IMG_8207.jpeg`/`IMG_8206.jpeg` — общую раскладку карточек вокруг маршрута и
  штатные хвостики. Добавлены `MAP-030…032`, обновлены `MAP-006`, `MAP-025`, `MAP-029` и
  `GATE-013/014`, создан `GATE-018`. Записи камер теперь объединяют типы и оба направления, а
  светофоры получают восемь штатных `LegPlacement` вместо принудительного `NONE`.
- **02.09.2026:** отдельным уточнением пользователь потребовал хвостик и у таблички движения по
  полосам. Добавлен `MAP-033`: слой больше не вырезает один `View` вручную, а использует полную
  штатную `BalloonTexture` Яндекса с `BalloonAnchor` и точным `imageAnchor`; проверка включена в
  `GATE-018` и остаётся открытой до установки 2.6.9 на KX11.
- **02.09.2026:** перед финальной сборкой пользователь потребовал заново сверить приоритеты всего
  набора слоёв со штатным Navigator после добавления новых слоёв. Добавлены `MAP-034` и
  `GATE-019`; финальная сборка 2.6.9 заблокирована до аудита исходного порядка, текущих
  `zIndex`/collection-приоритетов, безопасного ручного диапазона и повторной проверки на KX11.
- **02.09.2026:** статический аудит `MAP-034` выполнен по исходному APK Navigator 30.3.0
  `SHA-256 663018fb66074e001eed7caba8e33bee1bcf78f6798bc84949d253dcb348f27f` и текущему
  дереву `5fa67eacc6f3`. Выявлены блокирующие расхождения: custom-ID не включены в штатную
  feature-type-aware схему, ручной алгоритм переносит только первый sublayer каждого ID и ставит
  выбранные слои выше всех непереставленных слоёв, камера смешивает ground-сектор и placemark-знак,
  штатные стрелки являются частью маршрутной полилинии, поэтому отдельный priority-slider сейчас
  ничего не меняет. Исправление в рамках аудита не вносилось; `GATE-019` остаётся открытым.
- **02.09.2026:** после разрешения пользователя исправление `MAP-034` внесено для обеих
  независимых карт. Камерный root разделён на ground-сектор (`IGNORE`) и placemark-знак (`EQUAL`),
  все sublayer находятся с явным feature type, а пользовательские ID ставятся относительно
  штатных якорей без перемещения слоёв Яндекса в конец. Стрелки MapKit остаются внутри маршрутной
  полилинии и наследуют её приоритет; ложный отдельный ползунок удалён, точный пресет 2.6.8
  мигрирует на порядок `30/40/50/60/70/80/90`. Статический контракт проходит локально;
  фактическая композиция HUD/панели остаётся на `GATE-019` для KX11.
- **02.09.2026:** по замечанию пользователя проверено качество значков при уменьшении. Штатные
  пластины камер исходно векторные, но MapKit получает уже bitmap; число скорости раньше
  растрировалось прямо в минимальный экранный диаметр 26–40 px. Добавлен `MAP-035`: камера теперь
  создаётся минимум в 80 px и уменьшается `IconStyle.scale` при неизменных видимом размере и
  collision-рамке. Чёткость 50/75/100% добавлена в аппаратный `GATE-014`.
- **02.09.2026:** исходное дерево `bbe3ae6214ed610f2215e528c31672e7869e8902` опубликовано как
  commit `bc6500506fdfc0cd086ff75c17ca51471d369023`; push CI run 228 прошёл полностью. Подписаны
  Natro 2.6.9 (`208021302`, SHA-256 `fa71ecf9…d2527`) и Navigator 30.3.0
  (SHA-256 `9ec2b265…8c347`) стабильным сертификатом `6e9855ae…65c75`. Статическая совместимость
  KX11 пройдена; аппаратные `GATE-007`, `GATE-009…019`, включая верхние элементы оконного
  Navigator, чёткость камеры и фактический порядок слоёв, не закрыты без установки на ГУ.
- **02.09.2026:** пользователь распространил требование чёткого уменьшения камеры на все значки
  карты. Добавлены `MAP-036` и `GATE-020`: каждый размер камеры, светофора/секунд, полос,
  дорожного события, конечной точки и курсора должен формироваться из исходного vector/drawable
  или штатного рендера, а не из уже уменьшенного bitmap. Требование пока не помечено выполненным.
- **02.09.2026:** повторно проверены известные причины падений Navigator и Natro. Automotive
  `NavigationLayer`, дополнительная `GuidanceCamera`, ранний type 2038 и повторная оконная
  транзакция в исполняемый путь не вернулись. Добавлены `NAV-014`, `NATRO-015`, `GATE-021` и
  отдельный отчёт аудита; DEX-запрет расширен, отложенные poll/inset callbacks изолированы от
  главного looper, а полный лимит connector-listener больше не бросает исключение в процесс.
  Аппаратная стабильность остаётся открытой до `GATE-007` на KX11.
- **02.09.2026:** исходный commit `078591241a580067291c0eff33594212a1ab1dc0`, дерево
  `16c01838204a3371771186bf9b21b2b19d67c93f`, прошёл CI run 231: Android unit-тесты, сборку
  Natro, изолированный Navigator `classes19.dex`, HUD Speed bridge и baseline-verifier self-tests.
  Подписанная финальная APK-пара из этого пост-релизного аудита не выпускалась; `GATE-007`,
  `GATE-020` и аппаратная часть `GATE-021` остаются открытыми до KX11.
- **03.09.2026:** аппаратная проверка по `IMG_8214.jpeg`, `IMG_8219.jpeg`, `IMG_8215.jpeg`,
  `IMG_8216.jpeg`, `IMG_8220.jpeg`–`IMG_8223.jpeg` выявила три регрессии: все типы камер
  смещались с маршрута восьмипозиционным anchor, отдельный Guidance `PaddingtonView` возвращал
  верхний inset только при активном ведении, а кнопка оконного режима выбирала разные позиции по
  глобальным Alice/ghost-контролам и моменту layout. Добавлены `MAP-037`, `WIN-015`, `WIN-016` и
  `GATE-022`; `MAP-032`, `WIN-013`, `WIN-014`, `GATE-016` и `GATE-018` уточнены без удаления
  прежней истории. В коде камера закреплена центральным anchor и первой резервирует footprint,
  Guidance-root ищется заново и получает отдельный inset-guard, а третий левый слот блокируется
  до показа только по точной штатной паре. Исходный commit
  `836da17ab359a8d2da3d1d646c84586b31ca541b` (дерево
  `e64dfa5e9597dd0777d5b06ee6150deef06efba5`) прошёл CI run 232: Android unit-тесты, сборку
  Natro, изолированный Navigator `classes19.dex`, HUD Speed bridge, baseline-verifier self-tests
  и упаковку неподписанной пары. Задание подписи пропущено; итог остаётся `НУЖЕН KX11`.
- **03.09.2026:** пользователь дал прямое разрешение на подписанную сборку после исправлений
  `MAP-037`, `WIN-015` и `WIN-016`. Промежуточная подпись с прежней идентичностью Natro 2.6.9
  остановлена до выдачи: после уже выпущенной 2.6.9 в Natro добавлен production safety-fix
  `NATRO-015`, поэтому повторное использование `208021302` нарушило бы `REL-003`. Для финального
  выпуска зафиксированы Natro `2.7.0` / `208021303` и неизменная идентичность Navigator
  `30.3.0` / `739564630`; подписывать разрешено только заново проверенный опубликованный source
  commit, а аппаратные `GATE-007`, `GATE-009…022` остаются открытыми до KX11.
- **03.09.2026:** подписанная пара собрана только из опубликованного commit
  `6395f98e38f5042cdbd747823b651c14dc37e286` (дерево
  `e456c7db089086016d73b3474243d952760d4387`) после успешного push CI run 234
  (`33717713006`); SHA-256 архива кандидата `a4d864cd035d0f678cbe83ea779d83b487e7367569cdd5c50424ff9ef74ed4d5`.
  Итоговые APK: Natro 2.7.0 / `208021303`, SHA-256
  `a8172394dc7cc795dc4ac4eff961e90ebc99384ea80f29d4df8dbc0fe8229d88`; Navigator 30.3.0 /
  `739564630`, SHA-256 `7c598f4e60723ac789aed74b791a62cc7140a6726fb3262a7fc0a8d85f50a22a`.
  Оба подписаны стабильным сертификатом
  `6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`; Natro проверен как
  допустимое обновление поверх выпущенной 2.6.9 (`208021302`, SHA-256
  `fa71ecf9a3a31ebf6bb477afaf7ed7a548885751e0b0dc70bc9f39de2e0d2527`): package и сертификат
  совпадают, новый `versionCode` строго больше. Статический KX11-verifier и контрольные суммы
  пройдены; у Navigator относительно точного baseline изменены только `AndroidManifest.xml`,
  `classes4.dex`, `classes12.dex`, добавлен `classes19.dex`. Аппаратные `GATE-007` и
  `GATE-009…022` остаются открытыми до установки и проверки на KX11.
- **03.09.2026:** аппаратная проверка подписанного Navigator 30.3.0 из пары Natro 2.7.0 по
  `IMG_8227.jpeg` повторно отклонила `WIN-015`: карта начинается у верхней границы окна, но
  карточка манёвра и вся группа скорости сохраняют одинаковый большой отступ. Проверка baseline
  30.3.0 показала, что оба элемента являются прямыми детьми одного безымянного
  `CarGuidanceController` со штатным верхним margin 12 dp; следовательно, смещён не отдельный
  составной знак, а внешний экран активного ведения. Добавлены `WIN-017` и `GATE-023`. В коде
  оконного режима отдельно контролируются общий `activity_container_controller`, динамический
  визуальный корень с `contextmaneuverview` + `speed_group` и все поздние `PaddingtonView` внутри
  Conductor-дерева. Отрицательный `translationY` не используется, полноэкранное состояние
  сохраняется для восстановления; новая APK без отдельного разрешения пользователя не собиралась.
- **03.09.2026:** пользователь потребовал до следующих точечных правок полностью разобрать
  исполняемую UI-цепочку карты Navigator 30.3.0 и отдельно добраться до настоящего контейнера
  левых кнопок. Добавлен `NAV-015`. По `IMG_8221.jpeg` существующая координатная overlay-кнопка
  отклонена не только по положению, но и по подложке и поведению появления. `WIN-013` заменён,
  `WIN-016` уточнён новым `WIN-018`: кнопка должна стать третьим ребёнком точного штатного
  контейнера, использовать его прямоугольный стиль и наследовать его полный цикл видимости и
  анимации без собственного таймера. Добавлен аппаратный `GATE-024`; APK не собиралась.
- **03.09.2026:** статический аудит `NAV-015` завершён и сохранён в
  `docs/NAVIGATOR_30_3_UI_CONTAINER_AUDIT_RU.md`. Он выявил различие landscape Guidance:
  `guidance_add_road_event` вложен в `MapControlsFrameLayoutRect`, поэтому валидируется общий
  вертикальный rail и предыдущая штатная обёртка, а не одинаковый непосредственный parent двух
  ID. Реализован `WIN-018`: координатный overlay, блокировка экранной позиции и собственный
  5-секундный fade удалены; один элемент создаётся в штатной прямоугольной оболочке, получает
  векторную иконку конечного размера 48 dp и вставляется третьим после voice-control в
  free-drive/Guidance. Во время Conductor transition он хранится только скрытым в слое Natro.
  Неактуальные ползунки размера/opacity убраны из двух экранов настроек, wire-поля сохранены для
  совместимости. Пройдено 20 статических тестов (1 platform-skip), baseline boundary self-check
  прошёл; запрещённые аварийные NavigationLayer/GuidanceCamera пути не возвращены. APK не
  собиралась и в git remote ничего не отправлялось до аппаратного `GATE-023/024`.
- **03.09.2026:** пользователь дал прямую команду собрать подписанный APK после `WIN-017/018`.
  Поскольку Natro 2.7.0 / `208021303` уже выпущена, новая пара получает Natro 2.7.1 /
  `208021304`; Navigator сохраняет 30.3.0 / `739564630`. Выдача разрешена только после публикации
  точного source commit, успешной CI-сборки этого commit, локальной подписи стабильным сертификатом
  `6e9855ae…65c75` и всех статических release-gates. `GATE-023/024` остаются аппаратными и не могут
  считаться закрытыми до проверки пользователем на KX11.
- **03.09.2026:** первый CI-прогон 236 для 2.7.1 корректно остановил выпуск на двух устаревших
  Java contract-assertions: они всё ещё требовали удалённый собственный opacity-slider и прежнюю
  текстовую форму условия видимости кнопки. Исполняемый код скомпилировался; тесты приведены к
  `WIN-018` и теперь явно запрещают собственные size/opacity sliders в обоих экранах настроек.
  Кандидат из проваленного run не подписывается и не выдаётся.
- **03.09.2026:** подписанная пара 2.7.1 собрана только из опубликованного source commit
  `ac32d74895623ceb8864649d1fc4c286bf227521` (дерево
  `8179bd30b5b88e884144d59dd5c5faa354ccb1d7`) после полностью успешного push CI run 238
  (`33728895500`); SHA-256 точного CI-архива кандидата
  `78e1f0b2f54e704c17d945b51a4ef69b4670266cfea86d3adbc8cb73f01b593e`. Итоговые APK:
  Natro 2.7.1 / `208021304`, SHA-256
  `e42e00dd900d74bd045a42250fa06b14356be9a74d215b33a3c2caed68fc3cf4`; Navigator 30.3.0 /
  `739564630`, SHA-256 `89f2779bd17da515ee60dacb29f6bec9a56abfc58f1ce6856b92d1fbc83ede25`.
  Оба имеют одного подписанта со стабильным сертификатом `6e9855ae…65c75`; Natro проверен как
  обновление поверх 2.7.0 (`208021303`) с v2+v3, Navigator — v3. Boundary gate сохранил 17 223
  защищённые записи: изменены только `AndroidManifest.xml`, `classes4.dex`, `classes12.dex`,
  добавлен `classes19.dex`. Статические release-gates пройдены; `GATE-023/024` и остальные
  аппаратные проверки остаются открытыми до установки и приёмки на KX11.
- **03.09.2026:** аппаратная проверка подписанной пары 2.7.1 повторно провалила
  `CLUSTER-017/GATE-009`: после обновления HUD-карта запускается автоматически, а карта панели
  приборов появляется только после открытия настроек Natro. Повторная публикация `TextureView`
  и HELLO-reconnect из 2.6.9 не закрыли потерю первого lifecycle-запуска; настройки не могут
  оставаться неявным восстановителем.
- **03.09.2026:** по `IMG_8228.jpeg` пользователь повторно отклонил `WIN-017/GATE-023`: при
  активном маршруте карточка манёвра и группа скорости всё ещё вместе расположены слишком низко.
  Одновременно выявлена регрессия `WIN-019`: после реализации штатного rail по `WIN-018` тап по
  карте перестал скрывать/показывать штатные элементы. Добавлен `GATE-025`; требуется проверить
  синхронное изменение rail внутри `ACTION_DOWN` и реальный touch pass-through `controlLayer`, не
  возвращая отдельный overlay, отрицательный `translationY` или аварийные map-layer механизмы.
- **03.09.2026:** повторный исполняемый аудит локализовал три независимые причины. Для
  `WIN-017` точный Guidance `PaddingtonView` больше не зависит от того, оказался ли он потомком
  общего Conductor-host, его известный нулевой XML-padding не снимается с уже изменённого
  runtime-значения, а late-attach запись перехватывается последним pre-draw guard. При временных
  дубликатах ID выбирается верхний attached/visible controller. Для `WIN-019` удалена синхронная
  перестройка rail из `ACTION_DOWN` и
  полноэкранного `controlLayer`: полный жест только наблюдается, а rebind ставится после
  завершённого одиночного тапа; во время pan/pinch poller иерархию не меняет. Для `CLUSTER-017`
  boot/package-replaced путь сам стартует Binder endpoint и ждёт готовности аутентифицированного
  Navigator до 30 секунд в рамках одного pending-запуска, не полагаясь на вход в настройки.
  Все три изменения остаются аппаратно открытыми до `GATE-009`, `GATE-023` и `GATE-025`.
- **03.09.2026:** по `IMG_8233.jpeg` пользователь уточнил, что размещение карточек обязано
  учитывать изгиб и направление маршрута, а по `IMG_8229.jpeg`/`IMG_8230.jpeg` повторно указал
  на отсутствующую ножку светофора. Добавлены и реализованы `MAP-038/MAP-039`, аппаратный
  `GATE-026`. События сохраняют точную позицию на полилинии; общий screen-space проход оценивает
  все восемь штатных положений по реальным размерам/anchor, текущему viewport, курсору, камерам,
  подходу к событию, участку после него и ближайшему повороту. Светофор остаётся в исходной
  координате и одним `CompositeIcon` получает штатную плашку плюс гарантированную screen-facing
  векторную ножку; обновление named parts не очищает композицию между кадрами. Заодно завершена
  часть `MAP-036`: курсор и конечная точка растрируются из vector-path сразу в целевой размер,
  а расчёт штатного светофора использует фактический масштаб его текстуры. Локальные статические
  и геометрические тесты проходят; фактические кадры и 30-минутная стабильность остаются открыты
  до `GATE-020/GATE-026` на KX11. Следующий кандидат имеет новую идентичность Natro 2.7.2 /
  `208021305`; публикация source commit, CI и подпись выполняются только после полного
  автоматического release-прогона.
- **03.09.2026:** подписанная пара Natro 2.7.2 / Navigator HUD v2 выпущена из source commit
  `075f4a8ec8b879205e6fb66a65b38b45712b7815`, tree
  `25a008144d1f3fa540bd05064d14578ce49a7f5c`. GitHub Actions run `240`
  (`33756426074`) успешно выполнил unit/static tests, сборку Natro, Helper 70, Navigator
  `classes19.dex`, baseline-verifier и упаковку кандидата; SHA-256 архива кандидата
  `1be47cc9ce86d6c0717778a8da164c42d8c217cc33d67171f52eedf1d35bdeb0`. Итоговые APK:
  Natro 2.7.2 / `208021305`, SHA-256
  `b7b453c8e579cac9278e9154a2d4cb91b2f6090cecae3553f435b7cdb9d099cd`; Navigator 30.3.0 /
  `739564630`, SHA-256 `bb100ccabd30c2adce252f168625817956666309a3b995401b59869440231917`.
  Оба APK имеют одного подписанта со стабильным сертификатом `6e9855ae…65c75`; Natro
  автоматически подтверждён как обновление поверх 2.7.1 с тем же package/certificate и
  возрастающим versionCode. Boundary gate сохранил 17 223 защищённые записи: изменены только
  `AndroidManifest.xml`, `classes4.dex`, `classes12.dex`, добавлен `classes19.dex`.
  Автоматические release-gates пройдены; `GATE-007/009/020/023/024/025/026` остаются открытыми
  до установки, маршрутных снимков и 30-минутной приёмки на KX11.
- **03.09.2026:** аппаратная проверка 2.7.2 по `IMG_8236.jpeg` повторно отклонила верх активного
  Guidance: между верхом видимого окна карты и карточкой манёвра/`speed_group` остаётся большой
  общий пустой пояс. `WIN-017/GATE-023` не закрыты и заменены уточнённым `WIN-020/GATE-027`:
  требуется найти реального runtime-владельца вертикальной координаты, а не повторять guard
  вложенного `PaddingtonView`. Пользователь также сообщил, что отображаются не все светофоры.
  Добавлены `MAP-040/GATE-028`: размещение и collision могут выбирать ножку, но не сокращать
  полный snapshot валидных маршрутных событий; жизненный цикл каждого светофора проверяется по
  устойчивой route identity и точной позиции на полилинии. Исправления и новая APK ещё не
  выпускались.
- **03.09.2026:** повторный аудит локализовал обе причины отказа после 2.7.2. Верхняя Guidance-
  группа теперь выравнивается по фактической экранной координате `activity_search_map_view`:
  компенсируется margin единого `MATCH_PARENT`-корня, а не padding предполагаемого контейнера;
  два прямых верхних ребёнка сохраняют штатные 12 dp, низ/ETA не переводится. Коррекция
  пропускает transient-анимацию, не использует `translationY`, восстанавливает исходные margin и
  не накапливает сдвиг, если vendor-parent его игнорирует. Неполный набор светофоров был вызван
  нашим фильтром 30 м с выбором MAIN/ближайшего и режимом конфликтов `EQUAL`. Оба механизма
  удаления исключены: весь опубликованный snapshot рендерится, а screen-space проход меняет
  только сторону ножки. Publisher запрашивает 16 событий, изолирует ошибку одного native-wrapper
  и формирует ключ из route epoch, точной позиции, секции и стрелки. Автоматические контракты
  обновлены. Следующий кандидат имеет новую identity Natro 2.7.3 / `208021306`; аппаратные
  `GATE-027/GATE-028` остаются открытыми.
- **03.09.2026:** по `IMG_8242.jpeg` пользователь добавил два опциональных маршрутных типа для
  обеих независимых карт: штатные синие знаки искусственной неровности и маленькие локальные
  ограничения скорости. Добавлены `MAP-041/MAP-042/GATE-029`. Для неровностей подтверждён
  безопасный публичный источник `DrivingRoute.getSpeedBumps()` с точной `PolylinePosition` и
  штатный drawable Navigator; подключать Automotive `NavigationLayer` запрещено. Для локальных
  ограничений до реализации сначала фиксируется точный route API/metadata-контракт, чтобы не
  перепутать их с текущим лимитом или камерами. HUD и панель получают независимые переключатели
  и масштаб каждого типа; реализация ещё не объявлена готовой и требует KX11.
- **03.09.2026:** пользователь уточнил объём `IMG_8242.jpeg`: дополнительные маленькие
  ограничения скорости не нужны. `MAP-042/GATE-029` заменены `MAP-043/GATE-030`; новый слой не
  читает `DrivingRoute.getSpeedLimits()` и не дублирует текущий лимит либо камерные знаки.
  Текущая реализация ограничена искусственными неровностями из `getSpeedBumps()`; плохие и
  грунтовые участки `getRuggedRoads()` остаются вне задачи до отдельного подтверждения.
- **03.09.2026:** после аудита точного API Navigator 30.3.0 пользователь подтвердил неровности
  только активного маршрута. Режим «везде» исключён: глобальный `RoadEventsLayer` не экспортирует
  `EventTag.SPEED_BUMP`, поэтому соседние `DANGER`/POI не подменяют физические неровности.
  Добавлен отдельный `SpeedBumpMapLayer`: точка берётся из `getSpeedBumps()` через штатный
  `pointByPolylinePosition()`, хвост векторного знака остаётся на маршруте, прошедшие точки
  скрываются, а HUD и панель имеют независимые переключатель, масштаб и приоритет. Дополнительный
  слой ограничений скорости не добавлен. Изменение входит в тот же ещё не выпущенный кандидат
  Natro 2.7.3 / `208021306`; аппаратный результат остаётся за `GATE-030`.
- **03.09.2026:** видео `IMG_8239.MOV` и `IMG_8241.MOV` подтвердили провал `WIN-009/WIN-018`
  и `GATE-024`: после штатного автоскрытия дорожного события и Алисы/голоса третья кнопка режима
  Natro остаётся на экране. Исполняемый аудит локализовал причину в
  `ensureModeButtonAttachedToStockRail()`: принадлежность общему вертикальному `LinearLayout`
  ошибочно считалась достаточной для наследования lifecycle, хотя Navigator скрывает/анимирует
  отдельные штатные слоты. Метод безусловно вызывает `setVisibility(VISIBLE)`, а poller повторяет
  это каждые 1 секунду в окне или 5 секунд в полном экране; скрытый, но attached rail при этом
  остаётся валидным кандидатом. Исполняемый код в рамках диагностики ещё не исправлялся.
- **03.09.2026:** для кандидата 2.7.3 исправлен провал автоскрытия `WIN-009/WIN-018` без
  собственного таймера. Rail теперь хранит точные road-event control, его landscape-wrapper и
  voice control. Покадровый observer только читает их effective visibility до общего
  `LinearLayout`, объединяет состояние пары и копирует alpha/scale/translation с видимого
  штатного слота; при нажатии сохраняется собственный pressed-state штатной оболочки. Поиск и
  reparent остаются вне pre-draw и вне текущего жеста карты, poller больше не вызывает
  безусловный `VISIBLE`, callback изолирован `Throwable` и удаляется в `destroy()`. Статические
  регрессии обновлены; аппаратные `GATE-024/GATE-025` остаются открытыми.
- **03.09.2026:** первая удалённая сборка 2.7.3, GitHub Actions run `33790260857` / №243,
  остановилась на одном устаревшем source-contract assertion в
  `NavigationHudV2ContractTest`: тест продолжал требовать удалённый helper `containsViewId()` и
  глобально запрещал `setTranslationY`, хотя новое зеркалирование кнопки обязано копировать
  translation штатного voice-control. Исполняемый Android-код на этой стадии не был причиной
  отказа, но последующие DEX/release-gates корректно не запускались. Java-контракт приведён к тем
  же exact-pair/pre-draw требованиям, что Python-регрессия; требуется новый полный CI run.
- **03.09.2026:** подписанная пара Natro 2.7.3 / Navigator HUD v2 выпущена только из
  опубликованного source commit `dfc6c050d04d1d4e173fd718256a0591bed03fdb`, tree
  `ebf7867adabbee298d451cfa6f2611cd6a19ec27`. Push GitHub Actions run №244
  (`33790723679`) полностью прошёл Android unit/static tests, сборку Natro, Helper 70,
  изолированную компиляцию Navigator `classes19.dex`, HUD Speed bridge, baseline-verifier и
  упаковку кандидата; SHA-256 точного CI-архива
  `0954d62eafc3c73c106bb772d461a8ccc5d6969853d6530af81c02d26e9bb554`. Итоговые APK:
  Natro 2.7.3 / `208021306`, SHA-256
  `1cd32b39bfc21f42c534ff472cd5b053240f177c49dbe3062c024e8c6a74307c`; Navigator 30.3.0 /
  `739564630`, SHA-256 `20f86afd12349b407054117c913400c56ca3419e4ab11ff151e832896df4fad7`.
  Оба APK имеют одного подписанта со стабильным сертификатом
  `6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`; Natro подтверждён как
  обновление поверх 2.7.2: package/certificate совпадают, `versionCode` повышен с `208021305` до
  `208021306`. Проверены внутренние суммы, zipalign, схемы подписи (Natro v2+v3, Navigator v3) и
  точное совпадение упакованного `classes19.dex` с CI-кандидатом. Boundary gate сохранил 17 223
  защищённые записи Navigator: изменены только `AndroidManifest.xml`, `classes4.dex`,
  `classes12.dex`, добавлен `classes19.dex`. Автоматические и статические release-gates пройдены;
  `GATE-007/009/020/023/024/025/026/027/028/030` остаются открытыми до установки, маршрутных
  кадров и 30-минутной приёмки на KX11.
- **04.09.2026:** пользователь запросил отдельный, не связанный со слоем карты модуль строки
  `Пробка на 10 мин (1,2 км)` для HUD и панели, его автоматическое появление/скрытие, выбор
  цвета тела и хвостика наших светофоров отдельно для двух карт и полную повторную ревизию
  чёткости при уменьшении элементов. Добавлены `MAP-044…MAP-046` и `GATE-031/GATE-032`.
  Источник пробки зафиксирован как nullable `Guidance.leftInTrafficJam()` с
  `JamForecast.getDuration()/getMeters()`, без OCR и вычисления из ETA. APK без отдельной
  команды пользователя не собирается; аппаратная приёмка остаётся открытой до KX11.
- **04.09.2026:** после явной команды на сборку изменения `MAP-044…MAP-046` выделены в новый
  релиз Natro 2.7.4 / `208021307`; опубликованная 2.7.3 / `208021306` остаётся неизменной.
  Navigator сохраняет штатную identity 30.3.0 / `739564630`. Требуются полный CI, общая
  стабильная подпись пары и статические release-gates до выдачи APK.
- **04.09.2026:** подписанная пара Natro 2.7.4 / Navigator HUD v2 выпущена из source commit
  `7f119d8390ee086a9371cdbc98b9689bd9d5b813`, tree
  `62371c055a9b94aab5a84b58255d53a2ed5fc8d8`. GitHub Actions push run №246
  (`33861742269`) полностью прошёл Android unit/static tests, сборку Natro, Helper 70,
  изолированную компиляцию Navigator `classes19.dex`, HUD Speed bridge, baseline-verifier и
  упаковку кандидата; SHA-256 CI-архива
  `79c047d75a4d0947a6214952c4c02bae28c16d1b09a724a58c3875e6311818b0`, `classes19.dex` —
  `a575b75e8c66a4f6546399ca0903ac059cddf39ca9348197ae88d74a00ce0520`. Итоговые APK:
  Natro 2.7.4 / `208021307`, SHA-256
  `2d76cc6ac80018588ba0643ba8027fba5ec496756b982c3f6a8f82a3e6e4977f`; Navigator 30.3.0 /
  `739564630`, SHA-256 `6c4e9be783c19780c30b2abd2c6573690874712329a16bb39a43ce8364fe8324`.
  Оба APK имеют одного подписанта со стабильным сертификатом
  `6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`; Natro подтверждён как
  обновление поверх 2.7.3 с возрастающим `versionCode`, схемами v2+v3, Navigator — v3.
  `zipalign`, внутренние суммы, identity DEX и KX11 static verifier пройдены. Boundary gate
  сохранил 17 223 защищённые записи Navigator: изменены только `AndroidManifest.xml`,
  `classes4.dex`, `classes12.dex`, добавлен `classes19.dex`. `GATE-031/GATE-032` остаются
  открытыми до установки и аппаратной приёмки на KX11.
- **04.09.2026:** аппаратная проверка подписанной пары выявила четыре связанных рассинхрона.
  Модуль пробки сохранялся при уже скрытой штатной плашке (`IMG_8248.jpeg`/`IMG_8249.jpeg`),
  сектор направления камеры мог оставаться без знака (`IMG_8250.jpeg`), а legacy bitmap
  манёвра переживал смену semantic action и показывал старое направление
  (`IMG_8255.jpeg`/`IMG_8261.jpeg`). Кроме того, наша единая синяя плашка на `IMG_8253.jpeg`
  теряет структурированные области штатной карточки на `IMG_8251.jpeg`: цветной указатель
  «Подольск» и отдельный нижний блок «2-й съезд». Добавлены `MAP-047/MAP-048`,
  `CARD-011/CARD-012` и `GATE-033…GATE-036`; `MAP-044` заменено уточнённым правилом.
  Исполняемый аудит локализовал причины: отсутствующий stock StatusPanel visibility-gate,
  разные conflict modes знака/сектора, неключованный трёхминутный bitmap-кэш и уплощённый
  bridge-контракт без `DirectionSignItem`/`ManeuverAuxiliaryContent`. В рамках диагностики
  исполняемый код и APK не изменялись.
- **04.09.2026:** пользователь предположил, что обычные светофоры без отсчёта отсутствуют, и
  указал на отсутствие отдельной настройки. Проверка исполняемого пути подтвердила дефект:
  Natro публикует и рисует только `Windshield.getTrafficLightsWithSignal()`, тогда как полный
  маршрутный набор находится отдельно в `DrivingRoute.getTrafficLights()`. Уточняющая проверка
  показала, что в основном Navigator он отрисовывается не самостоятельным пользовательским
  слоем, а feature внутри route pins `NaviGuidanceLayer` через `provideTrafficLightStyle()`;
  `RoadEventsLayer` соответствующего `EventTag` не имеет. На независимых картах Natro штатный
  Guidance-владелец намеренно отсутствует из-за постоянных запретов `NAV-011/NAV-014`, поэтому
  вместе с текущей ручной полилинией эти pins не появляются. Добавлены `MAP-049/GATE-037`:
  отдельные настройки для HUD и панели, безопасная собственная коллекция, подавление обычного
  знака живой плашкой той же точки, точный lifecycle маршрута и векторная перерисовка без
  размытия. Исполняемый код и APK на этом этапе ещё не изменялись.
- **04.09.2026:** пользователь явно разрешил реализовать весь пакет `MAP-047…MAP-049` и
  `CARD-011/CARD-012` и собрать новую подписанную пару. Рабочая версия повышена до Natro
  2.7.5 / `208021308`; Navigator сохраняет штатную identity 30.3.0 / `739564630`. До
  завершения исходных тестов, release-gates и общей стабильной подписи требования отмечены
  «в работе», аппаратные критерии `GATE-033…GATE-037` остаются открытыми для KX11.
- **04.09.2026:** пользователь добавил в тот же релиз исправление меню экрана водителя: оно
  должно работать поверх запущенной полной панели приборов Natro. `DIM-004` уточнено —
  собственная instrument-панель больше не является конфликтом, тогда как mNavi, штатный
  звонок/медиаменю, другая DIM-вкладка и выключенный дисплей по-прежнему имеют приоритет.
- **04.09.2026:** пользователь потребовал сделать понятными состояния устройств умного дома в
  меню экрана водителя. Добавлены `DIM-005/GATE-039`: live-значение берётся из общей явной
  `stateBinding`, а отсутствие подтверждённых данных отображается отдельным состоянием, без
  сохранения визуально правдоподобного старого значения.
- **04.09.2026:** по прямому требованию пользователя оформление дополнительного меню сверено с
  исполняемой реализацией mNavi 2.0 и закреплено как точный пресет `DIM-006/GATE-040`. Renderer
  использует неизменяемые в этом режиме цвета `#00FFFFFF/#FF6C7984/#FF197BC5`, белый выбранный
  текст, геометрию заголовка и строк 14/24 sp, отступ 8 dp и радиус 6 dp; старые конфигурации
  мигрируют на пресет, а редактор явно отделяет его от пользовательского оформления.
- **04.09.2026:** пользователь отклонил синюю карточку без пиктограммы и с самостоятельно
  добавленной строкой «проспект Ленина · направо» (`IMG_8266.jpeg`/`IMG_8267.jpeg`) и отдельно
  запретил рисовать знаки манёвра по semantic action. `CARD-003/CARD-011` уточнены новым
  `CARD-013/GATE-041`: принимается только точное изображение видимого штатного
  `image_maneuverballoon_maneuver`, ключованное текущими identity/sequence; synthesized-текст
  удаляется. Одновременно по `IMG_8268.jpeg` добавлены `CARD-014/GATE-042`: в обоих каталогах
  требуется отдельная сводка маршрута с тремя значениями и полосой пробок, без штатных кнопок.
- **04.09.2026:** пользователь передал `IMG_8269.zip` и диагностический журнал: избранные кнопки
  лаунчера периодически исчезают, их подписи не видны, а запуск точки разворачивает Navigator на
  весь экран. Добавлены `NATRO-016/WIN-021/GATE-044/GATE-045`; одинаковый набор маршрутов больше
  не пересоздаёт дерево, подписи имеют стабильную геометрию, а exact `MapActivity` после deep link
  дважды получает подтверждение оконного режима через bridge.
- **04.09.2026:** пользователь повторно подтвердил, что после перезагрузки HUD-карта запускается,
  а карта панели приборов — нет. Анализ журнала разделил две причины: Android 9 мог оставить
  `TextureView.isAvailable()==true` без первого callback, а общий со Settings внешний handoff
  останавливал Natro и позволял системе отложить фоновый старт Navigator. Добавлены
  `CLUSTER-018/GATE-043`: boot-путь запускает DIM напрямую, панель восстанавливает `Surface` из
  уже доступного `SurfaceTexture`, а отклонённый холодный attach повторяется ограниченно с новой
  generation. Код 2.7.6 и CI-проверки не заменяют обязательную приёмку на физическом KX11.

- **04.09.2026, NOTIF-009 / GATE-046:** пользователь сообщил о зависании уведомлений после
  исчезновения парктроников и немедленном продолжении при принудительном выключении системы.
  Пользователь отдельно отверг ограниченный срок удержания: пауза должна зависеть от изображения
  на экране. Старое предположение NOTIF-008 (`PrkgDstCtrlSts=2/3` означает видимость) заменено:
  28995 остаётся в диагностике, но не владеет паузой. Общий ECARX observer читает окно
  `com.ecarx.parking`, его display/type/viewVisibility/frame; положительная геометрия только
  на основном дисплее удерживает телефонные карточки и системную шторку. Закрытие требует
  двух свежих отсутствующих/скрытых снимков, разделённых 180 мс; отложенный callback только
  запрашивает новый снимок и не снимает паузу. UNKNOWN сохраняет последнее подтверждённое
  состояние без TTL, перезапускает канал и повторное чтение. Периодический запрос раз в секунду
  восстанавливает события появления/закрытия, если OEM не прислал callback. Независимое
  удержание камеры 360 сохраняется; штатная очередь и оставшееся время карточки не меняются.
  Анализ предоставленного `ecarx.adaptapi.jar` показал: WindowManagerImpl после RemoteException
  возвращает прежний массив, а успешное чтение создаёт новый; повтор массива отклоняется,
  в том числе после повторной инициализации. В журнал попадают переходы parking state и
  метаданные только парковочного окна, без заголовков и содержимого чужих приложений.
  Локально прошли 64 JUnit-проверки политики парковки, камеры, очереди, паузы и общего observer;
  observer скомпилирован против Android 9 API со stub только для двух application helpers.
  Полный Android CI выделен в проверку исходников без assemble/sign APK. Реальное совпадение
  метаданных окна с видимой графикой и восстановление после закрытия пока не проверены
  на KX11; `GATE-046` остаётся открытым.

- **04.09.2026, проверка NOTIF-009:** исходники опубликованы в
  `fix/parking-window-visibility`, commit `c20a86c2bed4a2f4fe408a37307112515af30813`,
  tree `9e552b1df43e488301e837e6dba4092fa35a59a8`; удалённое дерево совпало с локальным.
  GitHub Actions `33917088264` / `Verify parking window visibility source` успешно выполнил
  `testGeelyDebugUnitTest` с компиляцией всего Android-приложения. APK не собирался и
  не подписывался. Документирование результата не меняет проверенный код. `GATE-046`
  остаётся открытым до наблюдения реального открытия/закрытия графики на KX11.

- **04.09.2026, аудит перед Natro 2.7.7:** пользователь прямо разрешил сборку APK с
  парковочным исправлением, повторно потребовал публикацию исходников и проверку актуальности
  всего реестра. Сверены все 250 существовавших строк требований/критериев с доступной историей,
  опубликованным кодом и результатами CI. Устаревшие статусы подготовки 2.7.5/2.7.6 заменены
  отметкой включения в подписанную 2.7.6 без закрытия аппаратных критериев. Уточнены
  MAP-035/MAP-036 относительно MAP-046, NOTIF-007 относительно NOTIF-009, текущий механизм
  SHADE-006/SHADE-008 и устаревшее будущее время MUSIC-006. GATE-004 больше не ссылается
  на неопределённый «вчерашний Navigator», GATE-005 согласован со штатными названиями улиц,
  GATE-031 — со штатной видимостью пробки, GATE-034 — с камерами без известного направления.
  Добавлены последние требования CLUSTER-019…CLUSTER-021, KNOW-001…KNOW-003 и GATE-047/048.
  Технически проверяемые факты версии/сертификата отделены от пользовательской приёмки.
  Старые решения и их история не удалены. Полный результат и границы аудита —
  `docs/REQUIREMENTS_AUDIT_2026_09_04.md`. Новая сборка: 2.7.7 / 208021310; объём
  исполняемых изменений — NOTIF-009 и общее удержание шторки, без нового дизайна приборки
  и без замены Navigator/Helper. GATE-046/047/048 остаются открытыми.


- **04.09.2026:** по прямому запросу пользователя цифровая инструкция Geely KX11 / ECARX
  размещена рядом с реестром требований; добавлено `REL-016`. Опубликованы аналитические
  материалы, справочники и открытые вопросы. Исходные дампы, APK, декомпилированные чужие
  исходники и приватные данные не публикуются согласно `REL-008`. Автомобильные команды,
  исходники приложений и версии APK не изменены; сборка не запускалась, аппаратные проверки
  и открытые дефекты не закрыты.

- **04.09.2026, выпуск Natro 2.7.7 и итоговая сверка:** Android CI `33918568644`
  успешно выполнил `testGeelyDebugUnitTest` и `assembleGeelyRelease` для исходников
  `c84feb33e9d2d2b90a2d12ca30e6ca466edac7a3`, tree
  `ea2a0f793101b1fb3b438551393eb1edd97b84f5`. APK подписан стабильным ключом; проверены
  один подписант, v2/v3, zipalign, Natro / `ru.natro.statuswidget`, Android API 28,
  отсутствие debug-флага и увеличение versionCode с 208021309 до 208021310 относительно
  сохранённого подписанного 2.7.6. SHA-256 нового APK:
  `feb2a2aa258ad681475507d989d99e9f89bf20271a45edb97da3f1871e5a001e`.
  Отчёт: `release-manifests/NATRO-2.7.7.md`, машинные результаты:
  `release-manifests/NATRO-2.7.7-report.json`. Физическая установка и GATE-046 ещё не выполнены.
  В выпускной сценарий добавлены runtime-библиотеки Android build-tools; исправлено повторное
  чтение однострочного файла пароля. Эти изменения сценариев не меняют содержимое приложения.
  При финальной синхронизации найден и сохранён параллельный коммит `a2174b7` с цифровой
  инструкцией и REL-016. После объединения реестр содержит **259 строк: 211 требований
  и 48 критериев**; KNOW-001/002 и аудит исправлены с учётом уже опубликованной базы.
  В базу знаний добавлена новая политика NOTIF-009 с точным источником и открытой аппаратной
  проверкой; прежняя политика 28995 отмечена исторической. Navigator/Helper и дизайн не изменены.

- **05.09.2026, продолжение исследования Geely:** по уточнению пользователя прежние 14
  открытых вопросов признаны приоритетной очередью, а не исчерпывающим перечнем всех систем
  автомобиля. Добавлено `KNOW-004`, расширен `GATE-048` без закрытия аппаратных проверок.
  Подготовлены [матрица охвата](docs/geely-kx11/research-2026-09-05/COVERAGE_RU.md) из
  **94 карточек**: 86 новых (25 — комфорт, 24 — силовая установка/шасси, 25 — архитектура,
  12 — Android/мультимедиа/связь) и 8 продолжений прежнего исследования — камера, PAS,
  HUD, DIM, навигация, медиакнопки, ANCS и голос; [журнал исследования](docs/geely-kx11/research-2026-09-05/RESEARCH_LOG_RU.md)
  и [план недостающих данных](docs/geely-kx11/research-2026-09-05/DATA_PLAN_RU.md).
  Расширена инвентаризация уже полученного корпуса; первичный каталог содержит **4440
  деклараций**, проведён отдельный аудит нулевых значений. Декларация API, живой сервис,
  подтверждённое оснащение и независимый физический эффект остаются разными уровнями
  доказательств; число деклараций не является числом функций или гарантией полного охвата.
  Для дальнейшего разбора сначала используются сохранённые материалы, новый сбор привязан
  к конкретному пробелу. Реестр теперь содержит **260 строк: 212 требований и 48 критериев**.
  Текущий выпуск Natro 2.7.7, политика `NOTIF-009` без TTL, открытые `GATE-046/047/048`,
  ограничения `DRIVE-002` и `REL-008` сохранены; версии, исходники приложений и автомобильные
  настройки в этом исследовании не менялись.

- **05.09.2026, новые аппаратные дефекты после обновления:** получены
  `Natro-ANCS-2026-09-05_14-30-12.log` и `status-widget-debug(20260905-113110).txt`,
  затем два фото основного Navigator и HUD в 14:33. История 2.7.5 отделена от 2.7.7:
  до обновления ANCS достиг READY в 14:25:50, после обновления в предоставленном интервале
  READY отсутствует. Подтверждены запоздалая публикация карты приборки после Settings,
  неучтённый advertisement reassert в ANCS и несовместимость artwork-возможностей Navigator.
  CLUSTER-018 и CARD-013 отмечены аппаратными ошибками, добавлены CLUSTER-022, ANCS-013
  и выпускной критерий REL-017. Ранее открытые проверки не закрываются; изменения
  касаются восстановления и совместимости, оформление приборки не переутверждается.

- **05.09.2026, дополнение NATRO-016 / GATE-044:** после нажатия системной кнопки «Домой» избранные маршруты всё ещё периодически исчезают. Предыдущий статус 2.7.6 не является приёмкой. После layout дочерних view повторно проверяется видимость проекций; отсутствующая исходная геометрия повторно связывается. Поведение при активном маршруте не меняется. В приложенном журнале нет отдельного события исчезновения плиток: привязка этого дефекта к конкретной секунде не установлена.

- **05.09.2026, уточнение пользователя об исчерпании корпуса и досборе:** добавлены
  `KNOW-005/GATE-049`. Пользователь требует продолжать исследование после промежуточной
  публикации до исчерпания относящегося к задаче доступного содержимого. Итоговый инструмент —
  адресный macOS-сборщик недостающих файлов с инструкцией
  `tools/geely-macos-collector/README_RU.md`, точными целями, SHA-256, дедупликацией и
  отчётом отсутствия/отказа доступа; проценты понимания автомобиля не выводятся из счётчиков
  извлечённых записей. Исходники сборщика и49 локальных проверок (включая Bash-launcher,
  synthetic ADB/qconn и проверку архива) готовы; нужен реальный запуск Mac/KX11, `GATE-049` открыт. Текущий выпуск Natro 2.7.7, политика `NOTIF-009`
  без TTL, открытые `GATE-046/GATE-048`, `DRIVE-002` и `REL-008` сохраняются; это исследование
  и подготовка инструмента сбора, без сборки APK или исполнения автомобильных команд.

- **05.09.2026, готовый адресный Mac-сборщик:** опубликован комплект1.0.0 с22 Android-путями,5 QNX-путями и13 проверками пакетов; каждая цель связана с доказательством. База19069 SHA построена из реальных доступных байтов158 зарегистрированных источников;925 SDK-контейнеров/DEX сопоставлены независимо. Повторный разбор включает все6 Bluetooth архивов,621 DEX,25 контрактов комфорта,42 выбранных cruise DEX,32 PCAP и LV initramfs. Найденный ts-dm-service исключён из отсутствующих; подтверждены9 отсутствующих climate/BT файлов. Прошли49 офлайн-проверок, включая запуск через Bash из папки с пробелами и целостность полученного архива. Настоящий запуск на Mac/KX11 ещё не выполнен, GATE-049 открыт. Новые отчёты: `docs/geely-kx11/research-2026-09-05-next/README_RU.md`. Исходные260 строк требований/критериев сохранены, добавлены KNOW-005 и GATE-049: всего262. Natro2.7.7, NOTIF-009 без TTL и остальные аппаратные gates не изменены.

- **05.09.2026, подписанная пара 2.7.8:** исходники выпуска
  `b0c64a5624158887c3f81a6b344f37e0a679c840`, дерево
  `6a476c61a9bec97fe478a569dab8f40082e2ce1e`; CI `33964848193` успешен:
  1796 тестов приложения и 18 проверок инструментов Navigator. Проверены единый прежний
  сертификат, Natro versionCode +1, равная install-over identity Navigator, Android 9,
  artwork IPC/hello 0x7fe7 и неизменность 17223 защищённых записей исходного Navigator.
  Обязательны оба APK: Natro 2.7.8 и Navigator-30.3.0-Natro-2.7.8. Helper 70 не меняется.
  [SHA-256 и протокол проверок](docs/releases/2.7.8/release-verification.json).
  Новые исходники и тесты не закрывают CLUSTER/CARD/NATRO/ANCS на автомобиле;
  GATE-041/043/044 остаются открытыми. Объединены новые записи исследования KNOW-005/GATE-049,
  все прежние ID сохранены: **265 строк, 216 требований и 49 критериев**.

- **05.09.2026, результат проверки 2.7.8:** пользователь передал IMG_8278.jpeg/IMG_8279.jpeg: исходный знак появился, но название «Еринское ш.» и компоновка карточки различаются. Также курсор HUD/приборки застывает на прежнем маршруте при уходе с него, хотя штатный Navigator продолжает движение. Добавлены CARD-015, MAP-050, GATE-050; GATE-041 уточнён. Наличие artwork capability не считается приёмкой всей карточки.

- **05.09.2026, уточнение слоёв перед выдачей 2.7.9:** пользователь запросил низкий приоритет обычных светофоров сразу после маршрутной линии и названий улиц. В интерфейсе это «Обычные светофоры активного маршрута» / RouteTrafficLightMapLayer, отдельный от live-сигнала и секунд TrafficLightMapLayer. Добавлено MAP-051; GATE-019 уточнён; всего 269 строк, 219 требований и 50 критериев. Предварительная сборка карточки/координат прошла CI, но окончательный выпуск должен включать и это уточнение.

- **05.09.2026, опции топлива HUD:** по IMG_8276.jpeg добавлены NATRO-017/GATE-051: пороги в литрах, режим бака 64 л/ручной, скрытие остатка и ограничение «Долить» парковкой, транзакционное применение/отмена. В исходнике найдено, что automaticCapacity ранее не учитывался при расчёте, а числовой Derived.refill_fuel не вычислялся общей numericValue; требуется связать UI и рабочую политику. Всего 271 строка: 220 требований и 51 критерий.

- **05.09.2026, дополнения громкости и мягких краёв карты:** MUSIC-011/GATE-052 уточняют реальные деления, иконку и краткий показ только при изменении (IMG_8277.MOV); MAP-052/GATE-053 добавляют степень и размер мягких краёв карты. Текущая сборка 2.7.9 расширена до этих требований, прежняя промежуточная CI-пара ещё не выдана. Всего 275 строк: 222 требования и 53 критерия.

- **05.09.2026, аудит переданного mHUD 6.1:** добавлены NATRO-018/MUSIC-012/GATE-054. MediaInfoReceiver принимает is_playing; HUD Presentation очищает обложку и медиа-тексты при false, прямой проверки звонка в этом пути нет. Каталог сверяется с реальными пунктами меню и режимами, не только именами enum. Всего 278 строк: 224 требования и 54 критерия.

- **05.09.2026, выпуск 2.7.9 / 208021312:** исходник `9f2b7bd52e847ed3424ac6c7a2fe2149f20e7c9b`,
  дерево `9d8145ab4728a7bd9075665eaf1bd3fdcacdee49`, CI `33971716682`: 1831 тест приложения
  и 32 проверки инструментов пройдены без ошибок/пропусков. Стабильным сертификатом подписаны
  Natro (`62d3324abe9d218ff0c76605a2c28f8ff5868b1b60e1083bb2f7b7c5f480cf74`) и Navigator
  (`e359c7878a7caa7e7495130926a66e39ddd7361d8f42fbf7d64fcba3ead30940`). Проверены реальные
  APK, совместимость с 2.7.8, exact classes19/capabilities и 17223 неизменённых записи baseline.
  Включены карточка/позиция/светофоры, топливо, громкость, мягкие края и медиа-пауза;
  [матрица выпуска](docs/releases/2.7.9/README_RU.md). GATE-019/041/050…054 остаются открытыми.
  Аудит mHUD сохраняет явный список недостающих составных элементов и режимов; он не объявлен
  полным переносом всех функций. Реестр: 224 требования + 54 критерия, все прежние ID сохранены.

- **05.09.2026, уточнения пользователя после 2.7.9:** CARD-016/GATE-055 фиксируют неполную стрелку; фотографии сделаны в разное время, разница расстояний не является дефектом. NATRO-019/GATE-056 требуют единого модуля поворотников вместо двух пунктов добавления. 226 требований + 56 критериев.

- **05.09.2026, IMG_8290.jpeg:** MAP-053/GATE-057 фиксируют события вне маршрута при выбранном ROUTE_ONLY на приборке. 227 требований + 57 критериев.

- **05.09.2026, уточнение по MAP-053:** дефект наблюдается только на приборке, HUD пользователь не считает неисправным. Сохранение/чтение clusterMap и hudMap в коде разделено; точные настройки обоих профилей на момент фото отсутствуют, причина различия проявлений не доказана.

- **05.09.2026, масштаб HUD:** пользователь допускает, что значки были не видны на HUD из-за другого масштаба. Это согласуется с общей реализацией, но не доказано фотографиями. MAP-053 применяется независимо к обоим профилям, отсутствие видимых значков не закрывает проверку HUD. Следующая версия по REL-004 — 2.8.0 / 208021313.

- **05.09.2026, выдача 2.8.0:** исходники 4fc148925e66d0c8e019e29fc8cf06bff4c80762, CI 33978715779 успешен: 1836 тестов приложения + 42 проверки инструментов. Подписаны оба APK стабильным сертификатом, проверены versionCode +1/совместимость/17223 защищённые записи и новые пути в DEX. CARD-016/NATRO-019/MAP-053 включены в подписанную пару; GATE-041/055/056/057 и прежние аппаратные критерии остаются открытыми. [Протокол](docs/releases/2.8.0/README_RU.md).

- **05.09.2026, штатные команды таблички:** пользователь разрешил переход на команды ManeuverView и отдельно исправил трактовку прежнего требования: нужны оригинальные знаки, а не обязательный снимок ImageView. Добавлены CARD-017/CARD-018/GATE-058; прежние технические ограничения способа передачи отмечены заменёнными без отмены оригинальности графики. Разрабатываются исходники и проверки, выпуск 2.8.0 и открытая аппаратная приёмка сохраняются.

- **05.09.2026, IMG_8283.jpeg / полосы на маршруте:** пользователь уточнил, что проверяет знак на карте. CARD-019 фиксирует найденный исходный путь LaneSign → LaneSignBalloon → штатная LaneSignBalloonTextureFactory → map placemark; это не screenshot и не собственные стрелки. Нативный выбор ресурсов не приравнивается к восстановлению полного NavigationLayer.

- **05.09.2026, проверки механизма таблички:** 39 локальных проверок прошли; exact-baseline smali после удаления 14 обёрток восстановлен побайтово, classes8.dex собран и закреплён; все исходники Navigator bridge прошли javac/D8 с Android 36, новые классы загрузки/рисования Natro компилируются. Полный Gradle-прогон остановился на загрузке AGP/Kotlin (Network is unreachable), запуск APK и KX11 не выполнялись. Auto-review дважды остановил source push, не приняв восстановленное прежнее разрешение; дальнейшие попытки публикации прекращены, код и workflow сохранены локально. Отчёт: docs/NATIVE_MANEUVER_COMMANDS_2026_09_05_RU.md.

- **05.09.2026, прямое разрешение публикации:** после запроса на отправку подготовленной ветки fix/maneuver-commands-20260905 с нашими исходниками и тестами в публичный AGKulikov/Status пользователь ответил «Разрешаю». Разрешение применяется к source push и проверкам workflow; сборка и публикация APK этим сообщением не запрошены.

- **05.09.2026, публикация и полный CI таблички:** после прямого «Разрешаю» опубликована fix/maneuver-commands-20260905, первый публичный HEAD ff5b56bd96816296103ed92658c8c3488ec63602, дерево cd91987a2ecc20582da207eea1fcea6655a7e554 совпадает с подготовленным локальным. GitHub CI 33987122595 успешно выполнил компиляцию Navigator bridge, полный testGeelyDebugUnitTest и проверки инструментов без сборки APK. При заключительном просмотре исправлено отображение штатной подписи «Далее» перед следующими полосами; добавлена проверка совместного очищения подписи и полос. Повторный CI проверяет эту правку; GATE-058 остаётся открытым.

- **05.09.2026, итог повторного CI таблички:** commit d5f68456fa8639dc0c2e10c001d7d4cc8c488038, дерево 5d1ff438a18efc18ba7b1402a9199944d3a1bc4b; публикация совпадает с локальным исходником. [CI 33987507476](https://github.com/AGKulikov/Status/actions/runs/33987507476) завершился успешно: компиляция Navigator bridge, полный testGeelyDebugUnitTest и 50 проверок инструментов. Исправление подписи следующих полос включено. APK не собирались; версия выпуска остаётся 2.8.0, GATE-058 требует проверки на KX11.

- **05.09.2026, разрешение на сборку пары 2.8.1:** после публикации исходников штатных команд пользователь прямо написал «Собирай апк». Разрешена сборка совместимой пары Natro 2.8.1 / 208021314 и Navigator 30.3.0 с новым механизмом таблички, со стабильной прежней подписью и проверкой обновления поверх 2.8.0. Подготовлен отдельный workflow release/natro-2.8.1-maneuver-commands; Helper 70 не меняется. CARD-017/018 и GATE-058 не объявляются принятыми на KX11 до реального сопоставления.

- **05.09.2026, подписанная пара 2.8.1:** исполняемый commit 55c46ca1a9a5901d2141cba9b236d17eeeadf203, дерево 1cc5d792e5fc8422f20e747b11ba536b758801a1, CI 33988028400 успешен: 1843 теста приложения в 366 suites и 50 проверок инструментов без ошибок/пропусков. Natro 2.8.1 / 208021314 и совместимый Navigator подписаны прежним сертификатом, проверены установка поверх по метаданным, 14 обёрток ManeuverView, hello 0xbfe7 и 17222 неизменённые защищённые записи исходного Navigator. CARD-017/018 включены в пару; GATE-058 и прежние аппаратные критерии остаются открытыми. Обновляются оба APK, Helper 70 прежний. [Матрица и протокол](docs/releases/2.8.1/README_RU.md).

- **07.09.2026, разбор запуска приборки/карты и падения:** пользователь передал `status-widget-debug(20260907-152526).txt`, SHA-256 `dc0319e68768bf47638c18b2610499098cab7ca0ff55a8c73b04a149e4c7510b`. Журнал объединяет 03/04/05/07 сентября и переход 2.7.9 → 2.8.1. В 2.8.1 подтверждены ручной self-force-stop Natro в 18:13:45 и три сброса HUD по automatic lifecycle reconcile; карта подключается до настроек, но отдельный обрыв bridge в 18:08:50 восстановлен только после следующего HOME в наблюдаемом интервале. Причина обрыва не установлена: строка disconnect объединяет несколько разных причин и crash trace отсутствует. Старые стеки 04.09 показывают блокирующие запись токена и загрузку иконок; пути ещё есть в 2.8.1. Составлен [аудит с хронологией и местами исправлений](docs/STARTUP_LOG_AUDIT_2026_09_07_RU.md), уточнены статусы NAV-011/012, CLUSTER-018 и NATRO-001. Исходные ID сохранены: 230 требований и 58 критериев. Исполняемый код и версия не изменены, сборка APK не выполнялась, аппаратные gates не закрыты.

- **07.09.2026, поручение исправить запуск всей приборки:** пользователь требует перевести ручной запуск без завершения Natro и уточняет, что при загрузке отсутствовала вся приборка. Добавлены CLUSTER-023/024 и GATE-059: выделенный task, готовность реального окна вместо слабой ссылки Activity, повтор DIM на lifecycle-восстановлении, отмена устаревших callbacks, ограниченные попытки и ранняя диагностика. Начата реализация исходников; разрешение на новый APK не запрашивалось и сборка не запускается. Все прежние 288 ID сохранены; теперь 291 (232 требования, 59 критериев).

- **07.09.2026, оформление двух табличек и визуальные цвета:** пользователь добавил настройки цвета таблички/текста/знаков, цвета и толщины обводки, скругления для синего знака и знака полос; потребовал проверить все цветовые настройки приложения. Добавлены CARD-020, MAP-054, NATRO-020 и GATE-060. Работа дополняет исправление запуска приборки; оригинальные знаки сохраняются. Всего 295 ID (235 требований, 60 критериев), прежние ID не удалены.

- **07.09.2026, реализация оформления и результат проверок запуска:** общий путь ручного/автоматического открытия прошёл компиляцию обоих модулей и регрессии в CI #34143931988 на `e42467a`; GATE-043/059 остаются открытыми. Для CARD-020/MAP-054 добавлены параметры фона, исходных знаков, обводки и скругления; для текста синей карточки используются визуальные цветовые поля, предусмотрены отдельные штатные цвета указателей. Стили карт HUD и приборки независимы, без переопределений сохраняется прежний вид. Полосы и контур указателя на маршрут получаются из оригинального Navigator 30.3.0. NATRO-020: оставшиеся текстовые поля цвета HUD заменены общей палитрой; аудит охватил остальные редакторы. [Матрица и аппаратные ограничения](docs/NAVIGATION_SIGN_APPEARANCE_2026_09_07_RU.md). Нового APK нет, прежние 295 ID сохранены.

- **07.09.2026, итог проверки запуска и оформления:** commit `86f67440aaa6096cd0aa4b1f6a3054e532b15103`, [CI #34145783941](https://github.com/AGKulikov/Status/actions/runs/34145783941) — успешно: компиляция Navigator bridge и Natro, весь JUnit-набор и 50 Python-проверок. CARD-020/MAP-054/NATRO-020 отмечены как реализованные в исходниках; GATE-043/059/060 остаются открытыми. Подписанные APK этой работы не выпускались.

- **07.09.2026, разрешение на выпуск 2.8.2:** пользователь прямо поручил «Собирай апк» после отчёта о запуске приборки и оформлении табличек. Разрешена сборка пары Natro **2.8.2 / 208021315** и совместимого Navigator **30.3.0 / 739564630** со стабильной подписью. Исходники перед сборкой публикуются в `release/natro-2.8.2-startup-signs`; точный CI-кандидат и новая пара проверяются по REL-005/006/008/010/017. До фактической сборки и подписи APK не считается готовым; аппаратные GATE-043/059/060 остаются открытыми. Все 295 ID сохранены.

- **07.09.2026, подписанная пара 2.8.2:** исполнено прямое «Собирай апк». Исходник `3a566c6df5f9fbbf76fc1a346c0eb81215d62602`, дерево `6da10b51627f828c69a06b3ec6ebac4883ac66df`, [CI #34147970659](https://github.com/AGKulikov/Status/actions/runs/34147970659): 1868 тестов приложения и 50 проверок инструментов, без ошибок/пропусков. Natro **2.8.2 / 208021315** и совместимый Navigator **30.3.0 / 739564630** подписаны стабильным ключом; проверены метаданные обновления поверх 2.8.1, точный CI classes19, 14 штатных обёрток, hello `0xbfe7` и 17 222 неизменённые записи baseline. CLUSTER-023/024, CARD-020, MAP-054, NATRO-020 включены в APK; GATE-043/059/060 и прежние аппаратные критерии открыты. [Матрица, SHA-256 и отчёт](docs/releases/2.8.2/README_RU.md). Helper 70 не меняется, сырьё и ключи не опубликованы; все 295 ID сохранены.

- **08.09.2026, отказ установки Navigator из пары 2.8.2:** пользователь сообщил «Навигатор не устанавливается у меня» после вопроса о подписи и обновлении поверх прежних версий. Повторно проверены фактически выдаваемые APK и сохранённый Navigator пары 2.8.1: SHA-256 совпадают с выпуском, `apksigner` успешно проверяет текущие подписи для API 28, пакет/версия/сертификат обоих Navigator совпадают. Это сравнение с сохранённым предыдущим APK, а не с реально установленным на магнитоле. Точная ошибка установщика и идентичность установленного пакета пока не получены; причина отказа не установлена, успешное обновление на KX11 не подтверждено. Переустановка с удалением данных не предлагается. [Протокол повторной проверки](docs/releases/2.8.2/signature-recheck-2026-09-08.json). Все 295 ID сохранены.


- **08.09.2026, журнал ANCS и уточнение установщика:** получен `Natro-ANCS-2026-09-08_08-13-10(1).log`, SHA-256 `964bd52cb053d774c67903796146edffbf934ec496652185163fdc399ef6bcd1`, 1600 строк. Предыдущий вечер содержит READY и доставку двух уведомлений; утром READY отсутствует, видны C4 status=1, неполный Helper graph, GATT 133 и затем зависание STARTING после radio-off/terminal. Обнаружен и воспроизведён дефект маршрутизации terminal для target в STARTING; подготовка исходного исправления и диагностики установки ведётся в `fix/ancs-radio-recovery-20260908`. В журнале нет номера Natro, поэтому версия процесса и причина его перезапусков не устанавливаются по имени файла. Код `app/src/main/java/dezz/status/widget/phone/` одинаков в опубликованных исходниках пары 2.8.1 (`55c46ca`) и 2.8.2 (`67e8e66`); дефект не добавлен оформлением знаков. Добавлены ANCS-014 и GATE-061; все прежние 295 ID сохранены, всего 297 (236 требований, 61 критерий). Для Navigator получен только текст «Приложение не установлено»; нужен PackageManager-код, исходные подписи не изменяются. Новый APK в рамках разбора не выпущен.

- **08.09.2026, исходная правка ANCS:** закрытый target в STARTING проходит существующий TARGET_START_FAILED и последующее восстановление через owner=0/drain; три новых регрессионных сценария воспроизвели дефект до правки и проходят после неё. Всего локально прошли 137 JVM-тестов. В будущий журнал добавлены версия/код Natro, первоначально был подготовлен read-only ADB-сбор причины отказа установки Navigator; после прямого отказа пользователя он удалён до публикации. [Доказательства, хронология и ограничения](docs/ANCS_AND_INSTALL_AUDIT_2026_09_08_RU.md). Первичные ошибки C4/Helper, причины перезапусков и установка Navigator пока не закрыты; GATE-061 требует физического KX11.

- **08.09.2026, диагностика Navigator без ПК/ADB:** пользователь прямо отклонил сбор через ADB, потребовал сравнить изменения 2.8.2 с 2.8.1; компьютера под рукой нет. Требование принято: сравниваются сохранённые фактические APK и исходники, сборщик через ADB не публикуется и не предлагается. Среди 17 227 ZIP-записей изменилось только содержимое classes19.dex (+3836 байт); манифест, ресурсы, остальные DEX, нативные библиотеки, параметры упаковки, сертификат и SDK-диапазон подписи совпадают. CRC, zipalign и разбор DEX успешны; дублей классов нет. Причина отказа установки пока не доказана; отчёт не объявляет её устранённой. Все 297 ID сохранены.

- **08.09.2026, полная компиляция исправления ANCS:** первый CI `34191951460` на `37b7f064` выявил отсутствие сгенерированного BuildConfig для новой строки версии журнала. Добавлена явная генерация compile-time-констант в app/build.gradle; это не изменение номера версии и не дополнительное чтение PackageManager на старте. Повторный CI проверяет исправление. Дополнительно прямое сравнение распакованных байтов всех 17 227 записей Navigator подтвердило единственное отличие classes19.dex; набор из 37 частей загрузки совпал с хешем выдаваемого APK. Аппаратные и установочные ограничения остаются открытыми.

- **08.09.2026, итог проверки исходной правки ANCS:** повторный [CI `34192265178`](https://github.com/AGKulikov/Status/actions/runs/34192265178) на commit `dfdf28b5fddc968734b588694286587eee3f6235`, дерево `05cee872a931c70b78c6f2ec6792095e746c555c`, завершён успешно: полная Android-компиляция и весь `testGeelyDebugUnitTest`. Локально отдельно прошли 137 тестов восстановления; три новых сценария до правки воспроизводили STARTING. ANCS-014 реализован в исходниках, GATE-061 открыт; ранее выданный APK не содержит эту правку, новый APK не выпускался. Сравнение исходников Natro 2.8.1/2.8.2 не выявило изменений manifest/app build-конфигурации для конфликта Navigator. Установочный дефект Navigator сравнением APK не доказан; для продолжения без ПК можно сверить именно скачанный пользователем APK. Все 297 ID сохранены.

- **08.09.2026, проверка присланного пользователем Navigator:** получен `Navigator-30.3.0-Natro-2.8.2-signed.apk.zip`, 151 475 704 байта, SHA-256 `2cf9e2fd4f92565517cd982bb90e22449d976de7d926a2905bf26cc2e986ba37`. Основной APK внутри имеет 155 133 347 байт, SHA-256 `7f6b95c73104f8d4c0c2a0f519f3eb84f71dc7441a82e7349aaff4612e21ed16` и побайтно совпадает с сохранённой сборкой 2.8.2. Проверены CRC внешнего архива и всех 17 227 записей APK, подпись стабильным сертификатом для API 28, метаданные пакета и zipalign. Повреждение присланного основного APK при скачивании исключено. Второй файл внешнего ZIP — AppleDouble `__MACOSX/._Navigator-30.3.0-Natro-2.8.2-signed.apk`, 316 байт, не APK; в самом основном APK этих метаданных нет. Не доказано, что пользователь выбирал служебный файл: это уточнение способа установки, а не установленная причина отказа. Фактический установленный пакет и системная ошибка остаются неизвестны; ПК/ADB не требуются, новые APK не выпускались. [Протокол файла пользователя](docs/releases/2.8.2/user-apk-check-2026-09-08.json). Все 297 ID сохранены.

- **08.09.2026, уточнение выбора файла на магнитоле:** пользователь подтвердил, что пробовал открывать именно APK. ZIP и AppleDouble исключены как объяснение отказа по этому подтверждению; повторно предлагать распаковку не требуется. Проверены `DiagnosticsActivity` и `PrivilegedActionCollector` текущего выпуска: обычный экспорт не обеспечивает захват ошибок PackageManager/PackageInstaller, а сертификат установленного Navigator не фиксируется. До уточнения происхождения уже установленной сборки сравнение с сохранённой 2.8.1 не доказывает совместимость именно с ней. Причина отказа остаётся открытой; исполняемый код не менялся, APK не собирался, все 297 ID сохранены.

- **08.09.2026, установленная предыдущая версия и проверка ART:** пользователь уточнил, что на магнитоле установлен Navigator из пары **2.8.1**. Это подтверждение пользователя; сертификат/байты установленного пакета с самой магнитолы не извлечены. Для единственного изменённого `classes19.dex` подготовлен CI-прогон на одноразовом Android 9 / API 28 эмуляторе: точные файлы из CI выпусков 2.8.1 и 2.8.2 сверяются с SHA-256 фактических APK и передаются в штатный ART verifier. Проверка запрещает физические устройства, ничего не устанавливает, APK не собирает и не требует ПК/ADB от пользователя. Аппаратная установка на KX11 остаётся отдельным открытым критерием; результат ART до окончания CI не объявляется успешным. Все 297 ID сохранены.

- **08.09.2026, результат проверки ART Android 9:** [CI `34197630741`](https://github.com/AGKulikov/Status/actions/runs/34197630741) на commit `9c029d433b31b552b6dfd9d94fbd82b6dc100dff`, дерево `eb7f6e226abde1bd08f6b265c0fa61a3a56ad192`, успешен. Точные DEX 2.8.1 и 2.8.2 из фактических APK прошли штатный `dex2oat --compiler-filter=verify --abort-on-hard-verifier-error` на одноразовом API 28 x86_64 эмуляторе. Оба кода возврата 0, OAT-заголовки и SHA-256 подтверждены; [протокол](docs/releases/2.8.2/api28-art/report.json) сохранён. Полный arm64 APK не устанавливался; это не приёмка обновления KX11 и не доказанная причина пользовательского отказа. Пользователь уже подтвердил основной APK и установленную 2.8.1. Полный экран отказа и системный код пока отсутствуют; повторный запрос обычного отладочного лога не обещает получить ошибку установщика. Новый APK не собирался, исполняемый код приложения в этом шаге не менялся; все 297 ID сохранены.

- **08.09.2026, прямое разрешение на новую пару 2.8.3:** пользователь поручил «В любом случае пересобери новую пару с учётом изменений». Разрешены Natro **2.8.3 / 208021316** и совместимый Navigator **30.3.0 / 739564630** от опубликованных исходников `release/natro-2.8.3-ancs-recovery`. В Natro входят подготовленные ANCS-014 и версия журнала; изменения запуска приборки и оформления исходных знаков 2.8.2 сохраняются. Navigator пересобирается с прежним функциональным кодом; к v3 добавляется v2 тем же стабильным сертификатом, с отдельными проверками API 26–27 и API 28. Присланный Navigator 2.8.2 не проходит принудительную проверку API 26–27 (v3-only), но целевая KX11 имеет API 28: это не доказательство причины её отказа. Новый выпуск не объявляется исправлением установки без аппаратного результата. APK ещё не готовы; после CI выполняются подпись, сверка защищённых записей и передача пары. GATE-061 и прежние аппаратные критерии остаются открытыми; все 297 ID сохранены.

- **08.09.2026, сборка и подпись новой пары 2.8.3:** исходник `2289ad27486df79125f3f80436cbe9ebc7bcbcf4`, дерево `80f11d3fb65ad5349797630aa5d55a6330167162`; [CI `34215975686`](https://github.com/AGKulikov/Status/actions/runs/34215975686) успешен: 1871 тест приложения в 368 наборах и 50 проверок инструментов, без ошибок/пропусков. Архив CI и все 387 файлов манифеста сверены. Natro **2.8.3 / 208021316**, SHA-256 `4f974c9a17f738ad67b64a75b2bef7b3075550d2beaf57bae61efa03afab7e3a`; Navigator **30.3.0 / 739564630**, SHA-256 `0a7cf06f5adeadfd0ab1b4340e941b6df5e44595653920b41016447f6a19e6bc`. Оба APK имеют прежний общий сертификат, один подписант, v2/v3 и успешный zipalign; Natro +1 относительно 2.8.2. ANCS-014 и версия журнала включены в APK. Все 17 227 payload Navigator совпадают с 2.8.2; новая подпись добавляет v2, проверенную на API 26–27, v3 отдельно проверена на API 28. Метаданные Navigator сверены с сохранёнными 2.8.1 и 2.8.2, 17 222 записи baseline сохранены; точный classes19 совпал с CI и прежним ART-проверенным DEX. Причина пользовательского отказа установки на KX11 не доказана исправленной. GATE-043/058/059/060/061 и прежняя аппаратная приёмка остаются открытыми; Helper 70 не меняется. [Протокол выпуска и матрица](docs/releases/2.8.3/README_RU.md). Все 297 ID сохранены.

- **13.09.2026, разрешение и подготовка пары 2.8.9:** пользователь повторно требует обновлённый APK. Это авторизация необходимой сборки пары после опубликованного исправления проверки первого кадра; повторное подтверждение не требуется. Natro получает 2.8.9 / 208021322, Navigator сохраняет базовые 30.3.0 / 739564630. Выпуск подписывается прежним общим сертификатом и проверяется для установки поверх 2.8.8/mapfix. Исходники публикуются до сборки. Исправлена выявленная ошибка вызова getBitmap внутри отрисовки Android 9; полная причина отсутствия карты на KX11 ещё не доказана устранённой. Все 350 ID сохранены; GATE-082/GATE-086 остаются открытыми.

- **13.09.2026, фактический выпуск пары 2.8.9:** build source `61f896bebd08c92335877a5af94620beece2e95d`, tree `7cf79cf13277b942956c8c24d048138591460af0`; CI `34754670964` успешен (1881 тест приложения / 369 наборов, 108 проверок инструментов, без ошибок и пропусков). Natro 2.8.9 / 208021322: SHA-256 `4575b28ca91e971d71e998c648b05fdc6354e3cb5d57a97a85cc6bb7f8ead97e`; Navigator 30.3.0 / 739564630: SHA-256 `be2a81b5625dc5a2e4c3e0934ee9fdd3ef0b95ed46692956327b74ab3b7d6745`. Прежняя общая подпись v2/v3, один подписант, CRC, zipalign 16 KiB и обновление поверх фактических 2.8.8/mapfix проверены независимо. В Navigator изменён только classes19.dex; все 17222 защищённые записи baseline сохранены. Фактический DEX подтверждает отложенные callback обоих экранов, WeakReference-регистрацию MapLoadedListener и capabilities 0x1bfe7. [Артефакты и матрица](docs/releases/2.8.9/README_RU.md). Передаются оба APK: сначала Navigator, затем Natro, без очистки данных. Работу на KX11 пользователь ещё не проверял; GATE-082/GATE-086 остаются открытыми, все 350 ID сохранены.

- **13.09.2026, отказ пары 2.8.9:** пользователь сообщает, что после обновления обе карты всё ещё не работают, хотя раньше они появлялись с белым засветом. Приёмка GATE-082 отрицательная. Продолжается разрешённое исправление/сборка с приоритетом восстановления отображения; проводится сравнение с 2.8.7 и изменениями 2.8.8. Полная runtime-причина конкретного запуска без новых журналов не доказана, но обязательная зависимость от одноразовой полной загрузки MapKit признана архитектурным источником бессрочного скрытия. Старые требования и 350 ID сохранены; устранение белого засвета не считается завершённым.

- **13.09.2026, восстановление показа карты после 2.8.9:** введены NAV-019/GATE-087. Сравнение опубликованных 2.8.7 и 2.8.8 подтвердило новые обязательные зависимости ACK/трёх пиксельных выборок и повторное скрытие на resize. Восстановительный код применяет заданную прозрачность при первом update действующей surface без этих зависимостей, сохраняет кадр на resize; ошибки необязательного MapLoadedListener не разрушают renderer. Это сознательный возврат отображения с возможным прежним белым кадром, а не обещание решения белого засвета. Профильные 17 проверок успешны; готовится пара 2.9.0 / 208021323 под прежней подписью. 350 старых ID сохранены, всего 352. Аппаратный результат 2.9.0 пока отсутствует.

- **13.09.2026, выдача восстановительной пары 2.9.0:** после повторного «Долго еще?» работа продолжена без нового запроса разрешения. Release CI `34756328599` успешен: 1881 тест приложения / 369 наборов и 114 проверок инструментов. Build source `15dd69166f96d2cc2311c251c59acd0ac3493c45`, tree `ddca621f9b37ccc794226ab7c025743b4ba404d5`. Natro 2.9.0 / 208021323: SHA-256 `edcf18967578c5cf3dc02d2166ae10140884e934c30997bdc4934822b951d01a`; Navigator: SHA-256 `d84a606f7d158cc59a21571158d531667aee2c3480470a440c5991bea34f2381`. Прежний общий сертификат, v2/v3, один подписант, CRC, zipalign и совместимость с фактическими APK 2.8.9 проверены независимо. В Navigator изменён только classes19, остальные 17226 записей совпадают; 17222 защищённые baseline-записи сохранены. Проверены реальные DEX-пути показа без ACK/readback и optional observer после attach. Установка сначала Navigator, затем Natro, без удаления и очистки. Возможен прежний белый кадр; работу на KX11 пользователь ещё не проверил. GATE-087/GATE-082/GATE-086 открыты, все 352 ID сохранены. [Протокол](docs/releases/2.9.0/README_RU.md).


## 2026-09-13 — Natro 2.9.1: разрешённая сборка пары, события и журнал нажатий

Пользователь подтвердил восстановление карты в 2.9.0, но сообщил о белом экране на старте, двух отсутствующих ДТП, возвращающейся задержке кнопок руля и ожидает исправления «Поездки 2». После разбора старого status-widget-debug.txt прямо разрешил собрать новые APK с доступными исправлениями и новым журналом. Это разрешение включает публикацию собственного исходного кода и подписанную пару; дополнительное согласование сборки не требуется.

| ID | Требование и реализация кандидата | Статус / проверка |
|---|---|---|
| MUSIC-015 | Записывать входящие медиакнопки на границе AccessibilityService: DOWN/UP/repeat, key_code, scan_code, device_id, source, event/down/callback uptime, результат перехвата и причину fallback. Отдельная ограниченная очередь журнала не блокирует обработчик ввода. Записывать dispatch_started перед Binder, результат/длительность, связь с callback и изменение ревизии метаданных без текста трека. Не маскировать безопасные key_code/session_id как секреты; общую защиту секретов сохранить. | Реализуется в 2.9.1; фактическое поступление физических кнопок и задержка KX11 требуют нового журнала. |
| NATRO-028 | Watchdog фиксирует задержки от 2 секунд, обязательно начинает с главного потока, затем media workers; ограничивает dump и держит не более одного heartbeat. Uptime исключает сон устройства. Дублирующие неизменные playback callbacks агрегируются только в диагностике. | Реализуется; это исправление наблюдаемости, не доказательство устранения причины задержки. |
| MAP-064 | В DEX реального Навигатора 30.3.0 подтверждено отсутствие setRoadEventsOnRoute у RoadEventsLayer и RoadEventsManager. Заменить неработающую передачу на полный DrivingRoute.getEvents → собственный root MapObject layer со штатным StyleProvider r74.c и его ImageProvider. Сохранить самостоятельный фон ALWAYS, точное членство ROUTE_ONLY, все теги, независимость HUD/приборки, камеры и отсутствие лимита 8/32. Считать source/unique/invalid/duplicates/captions_unavailable, submitted/hidden/camera_replacements/unavailable по каждому дисплею. Ошибка необязательного описания не удаляет событие. | Исходный дефект подтверждён API APK; синтетический тест несуществующего метода заменяется. Совпадение всех ДТП на KX11 пока не принято. |
| GATE-088 | Входящий event должен иметь outcome, ключевые числовые поля переживают redaction; main остаётся первым даже при более чем 24 потоках; ранний callback связан с командой до возврата Binder. | Автоматическая проверка кандидата + дорожная проверка. |
| GATE-089 | Реальные DEX-декларации API, реплей маршрута более 32 событий, разные профили, конец/замена маршрута, ошибки описания и sink, смешанные теги и stock artwork. | Автоматическая проверка кандидата; submitted означает передачу MapKit, не доказательство видимости каждого пикселя. |

NATRO-025 (защита рекурсивного списка) уже находился в 2.9.0: старый StackOverflow 2.8.5 не объявляется новым исправлением. NAV-019 сохраняется: текущий TextureView update показывает карту без ожидания ACK/bitmap readback. Белый старт NAV-082 остаётся открытым; в 2.9.1 добавляются timings первого update без новых заслонок видимости. NATRO-026/027 остаются открытыми: источник штатной «Поездки 2» не подтверждён, PA 29 часов и расчёт distance/averageSpeed не подставляются за штатные 39 минут. Новые vehicle IDs/команды в этой сборке не вводятся.

Идентичность кандидата: Natro 2.9.1 / 208021324, ru.natro.statuswidget; Навигатор сохраняет 30.3.0 / 739564630 и пакет. Только стабильный сертификат §1, проверка v2/v3, ZIP/CRC/выравнивания и provenance публичного commit/tree. Старые требования и открытые автомобильные gates не отменяются этой сборкой.

Предрелизная проверка 2.9.1 дополнительно подключила новый слой route_events к MapSublayerOrder: автоматически рядом со штатными событиями и ниже камеры/курсора, вручную — с effectiveRoadEventPriority отдельно для HUD и приборки. Общий zIndex коллекции сам по себе не заменяет порядок нативных подслоёв. Добавлен реплей автоматического порядка и изменения приоритета 95 → 10 без перестановки штатных слоёв.


### 2026-09-13 — подтверждение выпуска 2.9.1

MUSIC-015, NATRO-028 и MAP-064 реализованы в опубликованном коде; программная часть GATE-088/089 прошла. Финальная CI 34764111376 — success, 1885 тестов приложения и 119 tools, 23 проверки API реального Навигатора. Обе APK подписаны прежним сертификатом §1 и проверены на v2/v3, ZIP/CRC, alignment, package/version, baseline boundary. Исходный commit APK: 5f56e06d5f7b99c96ac66ae52409492414a77136; tree e9e132f792d449484b15d77b76e96768661cc10b. SHA256 Natro: 22e41504ab0696e523c3832ed1e7d895e903272cd425c5f98effd3db900e7e44; Навигатор: d9b3dd92ae49488b0d051e83cd23c37d8339b7dd4c13d269074e1b8c2d4ebb71. Отчёты сохранены в docs/releases/2.9.1. После скачивания совпадение артефакта с этими отчётами подтверждено. Оба APK подготовлены для передачи пользователю; это не закрывает автомобильную приёмку белого старта, задержки физических кнопок, совпадения ДТП и штатной «Поездки 2».


### 13.09.2026 — продолжение: белый старт и настоящая «Поездка 2»

Пользователь требует довести оба оставшихся результата после пары 2.9.1. Белый прямоугольник карты из прежнего видео относится к карте приборки. Найден исходный порядок `addSurface → applyProfile`: первая публикация могла предшествовать ночному/прозрачному фону. Кандидат переносит подключение поверхности после применения профиля; базовый фон применяется независимо от ошибок необязательных FPS/слоёв. NAV-019 сохраняется: ни ACK, ни полная загрузка тайлов, ни чтение пикселей не задерживают показ. Это устранение гонки подготовки в исходнике; исчезновение белого кадра на KX11 ещё не подтверждено.

NATRO-026/027 и GATE-086 сохраняются: необходим источник всех четырёх штатных полей, единицы и автоматический сброс. PA33749/33751 и расчёт времени по округлённой скорости не подставляются. Продолжается разбор имеющихся архивов DIM/QNX/LV; повтор двух прежних узких PCAP не требуется. «Поездка 2» сбрасывается автоматически; ручной сброс не запрашивается. Исторические требования и результаты сохранены.

Кандидат запуска опубликован в `decaebe62347174a6fb89660fae2c28c2f8da021`, tree `bfe224aa4743f4ae70e2eb791d9d1a028fb4eb7d`; CI `34766490019` успешен: компиляция всех исходников, unit-тесты приложения, 124 проверки инструментов. Включены 5 проверок синхронной выдачи буфера при attach и прежние проверки NAV-019. Готовится подписанная пара 2.9.2 / 208021325 с этим изменением; гарантии отсутствия native/GPU засвета до аппаратного теста нет.

Дополнительно прочитаны 260 вложенных элементов DIM-журналов (82 уникальных SHA, 1 974 211 821 уникальных байт) из архива 135239 и 143 обычных файла initramfs LV. Поиск выбранных именованных Trip-полей совпадений не дал. Это ограниченный байтовый поиск, не доказательство отсутствия числовой передачи этих данных или невозможности чтения Trip2. Точная область и хеши: docs/geely-kx11/research-2026-09-13-trip2/DIM_SOURCE_GAP_RU.md. Сырые журналы/образы не публикуются.

**Уточнение перед выдачей 2.9.2:** проверка реального пути публикации выявила оставшуюся в `emitCurrentTrip` и `emitRealtimeCurrentTrip` подстановку оценочного времени `distance*60/roundedAverage`. Прежнее описание «не подставляется» оказалось неточным для валидной CarSignal-пары; недоступные значения на этой машине лишь скрывали ветку. Подстановка удалена из обоих транспортов и инвалидирует прежнее время, включая случай 0/0. Оценка остаётся только в явной диагностике с существующей пометкой `estimated (not stock)`. Это исправляет достоверность вывода, но не находит штатный таймер. Первый кандидат 2.9.2 из 9587d3f не передаётся; итоговая пара пересобирается из нового опубликованного commit до выдачи.

### 13.09.2026 — проверенная итоговая пара 2.9.2

Выпуск из `950bd32f157eb3a631dad9acf3db3cbe5c653770`, tree `a2fb33dd112927640be8057a4159fca9967004e1`; финальная CI `34767329139` успешна, все unit-тесты приложения, 126 проверок инструментов и 23 проверки API Navigator пройдены. Пара подписана прежним общим сертификатом, проверены v2/v3, установка поверх по package/version, CRC, alignment и baseline boundary. После скачивания независимо совпали artifact SHA и все SHA256SUMS; в реальных DEX найдены изменения начала renderer и обеих публикаций времени. Natro 2.9.2 / 208021325 SHA256 `56ee7b1b4dee6ab9de71cd9d7326f6a88f3505f00a8213d9f79819713c7ebc47`; Navigator SHA256 `3a59e53618bc86865983ed7dfac45552f0dab4c10f50c2353fc6979ac2189d71`. К выдаче подготовлены только эти файлы, ранний кандидат 9587d3f не передавался. [Отчёт](docs/releases/2.9.2/README_RU.md). Белый native/GPU кадр ещё требует проверки на KX11; удаление расчётного таймера не означает восстановления штатной «Поездки 2».

### 13.09.2026 — повторный отказ на KX11 после 2.9.2: аудит новых журналов

Пользователь повторно сообщил о задержке музыки, белом старте, ANCS только после перезагрузки и двух дефектах камер (остаточный обычный значок после проезда; лишняя синяя пластина рядом со скоростью). Это отрицательная аппаратная проверка соответствующих требований, а не основание повторно объявлять их исправленными по прежней CI. Текущий запрос — проверка; функциональные исходники, версии и APK в этом аудите не менялись, новая сборка не разрешена.

Источники: status-widget-debug(1).txt — 1 356 179 байт, SHA-256 `50ee300fb72a9bf4737b30dda675ff97fe7e202c479f0b1a87090289e413e6ce`; Natro-ANCS-2026-09-13_19-54-31.log — 361 855 байт, SHA-256 `73000579863e813d5db8fc40c16975b0d44033aa0baf9c9066873523ec36738f`; изображения IMG_8391.jpeg, IMG_8392.jpeg, IMG_8393(1).jpeg. Сырые пользовательские журналы и изображения не добавляются в репозиторий. ANCS session в 19:44:49.256 подтверждает Natro 2.9.2 / 208021325; журнал приложения содержит также старые версии, которые анализируются отдельно. Хеш установленного Navigator в этой выгрузке отсутствует.

- **MUSIC-006/015, NATRO-028, GATE-017/088:** во всей выгрузке нет записей `steering-input/input_sequence/dispatch_started`; 42 callback-записи после первого маркера 2.9.2 имеют `after_sequence=0, since_dispatch_ms=-1`. Логирование стандартных медиаклавиш присутствует в коде на входе AccessibilityService, XML запрашивает фильтрацию, но фактическое поступление кнопок руля этим не подтверждено. Watchdog 19:46:52.712 → 19:46:55.730 фиксирует 5367 мс: main BLOCKED в QueuedWork.processPendingWork/waitToFinish при handleServiceArgs. Конкретный владелец фоновой записи в ограниченный dump не попал. Второй стопор 19:53:37.136 → 19:53:38.161 — 3342 мс: DiagnosticsActivity.onResume → refreshRecorder → ActionRecorder.latestTimeline/readTail → чтение всего файла на main, несмотря на лимит вывода 24000 символов. Это доказанные стопоры, но второй относится к открытию диагностики; ни один не связан журналом с конкретным нажатием или фактическим переключением звука. Нужны проверка реального входного пути и неблокирующий ограниченный просмотр журнала, а не утверждение, что всё время теряется в MediaSession.
- **NAV-019 / GATE-082:** аппаратная проверка 2.9.2 по белому старту отрицательная. Приборка пишет `map shown` в 19:46:39.071, first_update_wait_ms=6; отправка cluster surface generation=3 фиксируется в 19:46:45.172, bind-запрос Navigator — 19:46:43.270. В 19:45:35.842 также зарегистрирован показ за 3 мс до записи отправки новой lease в 19:45:36.330. InstrumentPanelView допускает показ по локальной leasePublished и TextureView update, не доказывая кадр текущего производителя. Перенос applyProfile перед addSurface не устраняет этот путь. Эти времена — записи разных асинхронных каналов, не измерение цвета или длительности белого буфера. Следующая правка должна различать локальный update и кадр текущей producer-generation; обязательное ожидание полной загрузки тайлов/старый ACK-pixel gate не возвращается, сохранение доступности карты обязательно.
- **MAP-029/031/061/064, GATE-014/083/089:** после включения единого камерного слоя приборка в 19:45:36.723 и 19:46:57.744 продолжает передавать 55 обычных placemark: POLICE=51, RECONSTRUCTION=4. RouteRoadEventMapLayer удаляет только control-теги; POLICE остаётся на той же записи. ScaledRoadEventStyleProvider также сохраняет запись, если есть другой видимый тег. Обычный маршрутный слой хранит полный маршрут без прогресса, тогда как readRouteCameras отбрасывает пройденные камеры. Дополнительно hasRouteInventory становится false при пустом списке камер впереди и вновь включает обычные camera-теги полного маршрута. Реплей реального RouteRoadEventMapLayer на 80 SPEED_CONTROL+POLICE записях подтвердил 80 остаточных POLICE-пинов при unified=true и возврат 80 обычных control-пинов при unified=false; три прежних теста прошли, то есть они не покрывали этот отказ. Это подтверждение дефекта, не исправление. Требуется владение/замещение по точному ID и согласованный жизненный цикл; нельзя глобально скрывать самостоятельные POLICE/ДТП или соседние ALWAYS-события.
- **Уточнение MAP-031:** detailDrawableName выбирает new_pin_alerts_lanecamera_40 при любом LANE_CONTROL **или** ROAD_MARKING_CONTROL; известная скорость безусловно добавляет круг. Выбор не повторяет актуальное приоритетное оформление основного Navigator. Фотографии подтверждают визуальное расхождение, но не содержат точных eventId/активного набора тегов для каждого совпадающего события. Нельзя удалять все составные знаки: ранее согласованный настоящий совместный контроль сохраняется. Нужно сверить выбранный штатный вариант для того же ID/направления и добавлять синюю пластину только при подтверждённом соответствующем отображении.
- **ANCS-001/003/006/014:** package replacement сработал в 19:44:49.261, восьмисекундное окно выдержано, контроллер запущен в 19:44:57.263, GATT wrapper создан в 19:45:02.260. HFP=true и точная сохранённая LE-пара присутствуют; GATT не подключается, после примерно 30 с приходит status=133/newState=0. Зафиксированы silent-registration/reassert, bounded retirement и новая попытка; READY до radio=false в 19:45:58.222 отсутствует. Похожие отказы идут уже с начала доступного ANCS-хвоста 19:30:04, то есть предшествуют обновлению 2.9.2. После перезагрузки есть BOOT, успешный GATT и READY в 19:46:42.507; затем status=22 в 19:46:50.284 и самостоятельное восстановление READY в 19:47:01.176. Доставка уведомлений подтверждена, в том числе в 19:51:31.288. Автозапуск приложения не является отсутствующим звеном; причина системного отказа GATT 133 из app-level журнала не устанавливается. Повторные циклы после исчерпания попыток также содержат FAILED→STOPPING с одним ARM_DEADLINE и через 4 с teardown deadline expired: в stopOnMain нет немедленной проверки завершения уже пустого owner для принятого STOPPING. Это отдельный дефект пути завершения, а не доказанная причина исходного 133. Новая пара/сброс Bluetooth/перезагрузка не объявляются исправлением.

Все прежние требования, ID и положительные программные проверки сохранены; перечисленные аппаратные gates остаются открытыми. Штатная «Поездка 2» этим аудитом не восстановлена и не подменяется оценкой.

### 13.09.2026 — дополнение ANCS: журнал iPhone Helper 70

Новый источник: Natro-ANCS-2026-09-13T17-17-21Z.log, 262 967 байт, 1604 строки с заголовком; SHA-256 `23e46ff210b5557d7cae84e6269a75c483d1f2b133ec5c7598b13af7d4e085b2`. Заголовок подтверждает Helper 70.0/build 70, iOS 26.6.1 (23G83). Проверка выполнена по локальной копии пользователя и исходникам ios/KX11-iPhone-ANCS-Helper-v70-personal. Сырой журнал в Git не добавляется. Время строк iPhone формируется локальным DateFormatter, суффикс Z имени экспорта — отдельный ISO8601 timestamp, их нельзя смешивать. Соответствующие CONTROL/telemetry записи на Android примерно на 2,6 с позже iPhone; общий синхронный источник времени отсутствует, поэтому межплатформенные разницы не считаются точной задержкой радиоканала.

- **Уточнение ANCS-001/003:** в 19:03:34.409 по журналу iPhone потеряна CONTROL-подписка. К 19:03:35.650 подтверждены завершение старого владельца, публикация F201 и запуск рекламы; measured recovery totalMs=1230. После 19:03:35.883 до новой сессии Helper в 19:46:35.859 записей нет, в частности нет нового routine HELLO/proof/CONTROL. Это пробел наблюдаемости, не доказательство непрерывного advertising или того, что iOS всё время держала приложение запущенным. Во всех 30 записанных same_role_drain fired максимальное latenessMs=109: прежний минутный провал drain этим журналом не воспроизводится.
- **Коррекция атрибуции восстановления:** около восстановления Android после BOOT возникла также новая сессия/запуск Helper (новый session ID, счётчик #1, 19:46:35.859). Далее iPhone принял сохранённый routine proof и подтвердил encrypted CONTROL в 19:46:39.505; Android подтвердил ANCS READY в 19:46:42.507. Поэтому нельзя считать этот эпизод контролируемым доказательством, что помогла исключительно перезагрузка магнитолы: изменились состояния обеих сторон. Что именно вызвало новый запуск Helper — пользователь, iOS или иной lifecycle — журнал не указывает.
- **Подтверждённая ошибка Helper, ANCS-006/008:** Snapshot публикует phase=active после одной только локальной BLE-публикации, оставляя private peerReady=false. ViewController передаёт в CarRemoteClient.setTransportReady только snapshot.phase == .active. Поэтому C5 пишет «маршрут аутентифицирован» и «HELLO отправлен», показывает синхронизацию и запускает retry ещё без проверенного Android CONTROL owner. Реальная отправка в HelperSwitchRuntimeCoordinator.sendCarRemoteFrame отдельно ограждена peerReady и в этом состоянии ничего не передаёт. Следовательно, строка «HELLO отправлен» — не доказательство радиопередачи и не готовность ANCS. Нужны отдельный признак подтверждённого peer в Snapshot, правильный момент запуска C5 и различение запроса отправки/принятия транспортом; не ослаблять криптографическую проверку.
- **Последующий эпизод:** потеря CONTROL 19:46:47.718 и новая подписка 19:46:56.155 на iPhone согласуются с Android status=22 и последующим READY 19:47:01.176 с учётом разницы часов/моментов регистрации. В 19:54:40.621 iPhone снова теряет CONTROL и к 19:54:41.816 восстанавливает только локальный advertising; затем C5 опять ложно объявляет аутентификацию, но новой подтверждённой CONTROL-подписки до конца выгрузки нет. Android-лог заканчивается в 19:54:15.546, то есть этот поздний эпизод им не покрыт; нельзя объявлять его новым GATT 133, штатным выключением авто или отказом фонового восстановления без дополнительных сведений.

Прежний вывод «автозапуск Natro после обновления работает, GATT 133 остаётся неатрибутированным» сохраняется. Новый журнал добавляет конкретный дефект готовности Helper, но не доказывает единственную причину системного отказа GATT или необходимости пересоздать пару. Код Helper/Android, версии и APK в этом дополнительном аудите не менялись; разрешение на ранее предложенные исправления этим сообщением не предоставлено.

Уточнение пользователя после сопоставления журналов: на вопрос о ручном открытии или принудительном перезапуске Helper около 19:46 получен ответ «Нет». Ручной перезапуск Helper исключён из объяснения восстановления. Из сообщённых пользователем действий перед восстановлением была перезагрузка магнитолы; новая сессия Helper возникла без его участия и могла быть следствием восстановления связи после этой перезагрузки, а не отдельным вмешательством. Поэтому прежнюю оговорку о двух изменившихся состояниях нельзя трактовать как доказательство двух независимых действий. Конкретный триггер новой сессии iOS журнал не фиксирует; причина GATT 133 по-прежнему не доказана. Ответ «Нет» относится только к уточняющему вопросу и не является ни одобрением реализации/сборки, ни отказом от ранее обсуждавшихся исправлений.

### 13.09.2026 — музыка и карта приборки только после открытия настроек

Новый запрос пользователя: определить дальнейшие действия по задержке управления музыкой и проверить, почему после обновления Навигатора и Natro карта приборки автоматически не стартует, но появляется при простом открытии настроек Natro. Это диагностика и план исправлений, не разрешение на новую реализацию, сборку или публикацию APK.

- **Музыка / BASE-MEDIAKEY / MUSIC-015:** повторная проверка status-widget-debug(1).txt дала 0 записей steering-input, input_sequence и dispatch_started; также отсутствуют сообщения binder_stalled_sequence, stock_fallback, queue_rejected и истечения команд. Это отсутствие наблюдений выбранного входного канала, а не доказательство отсутствия физических нажатий. SteeringMediaKeyRouter уже имеет отдельные route/command/journal потоки, предел 4 ожидающих команд и срок очереди 750 мс. Вход через WidgetAccessibilityService.onKeyEvent остаётся до command-потока; журнал состояния проигрывателя без входных событий не устанавливает задержку «руль → звук».
- **Подтверждённые задержки и граница вывода:** 19:46:52.712 main BLOCKED в QueuedWork.processPendingWork → waitToFinish → ActivityThread.handleServiceArgs; восстановление через 5367 мс. В это наблюдение steering-media-command и steering-media-route ожидают события в MessageQueue, а не исполняют зависший вызов проигрывателя. Это единичный снимок, не оправдание всех последующих задержек. Стек фактического исполнителя queued-work не попал в ограниченный дамп; ThreadDumpFormatter резервирует main и steering-media/status-input, но не queued-work. Второй эпизод, 3342 мс, точно связан с DiagnosticsActivity.refreshRecorder → ActionRecorder.latestTimeline → readTail → чтением всего файла под общим LOCK; он возник при открытии диагностики и не доказывает причину задержки в движении.
- **Предлагаемый пакет музыки:** читать ограниченный хвост журнала в фоне, не удерживая общий LOCK на всём чтении; показывать готовый результат только актуальному экрану. При следующем зависании резервировать в дампе поток queued-work и доступные владельцы диагностической записи. Отличать наличие/готовность службы перехвата от фактического получения кнопок и собирать метаданные реального мультимедийного входа ECARX, сохраняя eventTime/downTime/callback/dispatch/session/metadata и отметки fallback/drop. Не включать root-input и не перехватывать произвольный текст без отдельного разрешения. Не заменять этот разбор очередным переносом уже вынесенного dispatch и не объявлять Яндекс Музыку причиной без временной привязки.
- **Повторяемый сценарий карты:** в 2.9.1 SettingsHubActivity создана в 19:04:08.978; ui-bootstrap обновляет существующее окно, первая запись отправки cluster generation=2 появляется в 19:04:09.482. В 2.9.2 MY_PACKAGE_REPLACED запускает приборку в 19:44:49.543, window-ready получен в 19:44:50.738; Navigator подключён и HUD surface отправлена в 19:44:59.216–.236, но cluster attach до открытия настроек не зарегистрирован. SettingsHubActivity создана в 19:45:35.685, ui-bootstrap/reload выполнен в 19:45:35.793–.799, cluster surface отправлена в 19:45:36.330 и MapWindow attached в .737. Это подтверждает границу «окно приборки уже есть, запуск самой карты не завершён», а не отсутствие автозапуска Natro или общего bridge.
- **Почему настройки помогают:** SettingsHubActivity вызывает AppRuntimeBootstrap, затем InstrumentDisplayLauncher.reconcileAutomatic(ui-bootstrap); для готового окна InstrumentPanelLaunchCoordinator вызывает host.reloadPanel → InstrumentPanelActivity.reload → InstrumentPanelView.updateConfig, который заново задаёт геометрию, вызывает requestLayout/invalidate и ставит publishLeaseIfReady. Отдельная готовность окна намеренно не зависит от карты; её нельзя превращать в блокировку всей приборки на ожидании Navigator/тайлов. Существующий coldLeaseRetry уже проверяет доступность TextureView/Surface и размеры каждые 150 мс, затем раз в секунду, но не выполняет такой же повторный layout и не пишет причину ожидания. Фактические размеры и isAvailable до открытия настроек в файле отсутствуют: выбор между первичной геометрией, созданием TextureView и lifecycle-событием пока не доказан.
- **Дополнительный статический риск surface ownership:** onSurfaceTextureAvailable освобождает прежний mapSurface и создаёт новый, не сбрасывая leasePublished. Если callback приходит после уже выполненной recovery-публикации, publishLeaseIfReady(false) возвращается по старому флагу; при неизменных размерах аналогично возвращается replace-путь. Нужен replay этого порядка событий и исправление проверки тождества живой Surface; наступление такого порядка в пользовательском эпизоде пока не зафиксировано.
- **Предлагаемый пакет карты и приёмка:** отдельное восстановление карты после готовности окна, обновления обоих пакетов и переподключения bridge; при отсутствии действующей surface — проверяемое повторное согласование геометрии/создания/публикации без постоянного пересоздания исправной карты. Журнал должен различать window-ready, фактический размер и доступность TextureView, локальную публикацию, отправку, attach производителя и update, с поколением и причиной ожидания. NAV-019 сохраняется: не возвращать обязательные ACK, полные тайлы или bitmap gate. Проверить обновление пары в обоих порядках и запуск без захода в настройки; при выключенной пользователем панели не восстанавливать её, при живой карте не вызывать мерцание.

Повторно исполнены 11 имеющихся replay-проверок tools.tests.test_map_visibility_recovery и tools.tests.test_map_prepare_before_surface — успешно. Они проверяют фактические тела callback/подготовки renderer на fixtures, не Android/GPU и не весь холодный lifecycle, поэтому аппаратную приёмку не закрывают. Изменены только диагностические записи требований и базы знаний; функциональные исходники, версии, APK и удалённый Git не изменялись.

### 13.09.2026 — повторная сверка MConfig и совместимость медиакнопок

Пользователь потребовал проверить именно механизм мультимедийных кнопок MConfig, чтобы управление поддерживало разные проигрыватели. Предыдущая диагностика Natro/журналов сама по себе такую сверку не заменяла. Новый вопрос не является разрешением на реализацию, сборку APK, изменение MConfig или системного обработчика магнитолы.

- **Проверенные оригиналы:** MConfig_0.103_src.zip, SHA256 7ca75727f64d3a1bdfb28f33965a98285a0f85fc7c0c04fb027703d018da9d8a; MConfig+_v45.apk и MConfig+_v45(3).apk побайтно идентичны, SHA256 f217534230cada7def4c522c5ca4add694eb9c6936a069ad22a1a61d68baf5b6. У v45 package plus.monjaro, versionName 45, versionCode 1; classes.dex SHA256 9b550f8896997494622a758a3283733d019dfac517d4ccc95ef52765b81f7a1d. Архивы и APK только прочитаны, не запускались и не устанавливались; сторонние исходники/декомпиляция не добавлены в репозиторий.
- **Реальный вход v45:** экспортируемый KeysConfigReceiver подписан на android.intent.action.IEDIA_BUTTON и android.intent.action.MEDIA_BUTTON. В Lplus/monjaro/KeysConfigReceiver;->onReceive code_item offset 1136268, SHA256 байтов инструкций 5854a59466320880657a1dd730333f29d2511a8a3b63606a0021f23edcf2c06f, проверены оба action, настройки mediaKeysCfg/src_mode_default и передача исходного android.intent.extra.KEY_EVENT. Внутриметодный offset 0xc6 — AudioManager.dispatchMediaKeyEvent, 0x11a и 0x16c — ветви sendBroadcast. В этой ветви нет выбора пакета плеера, списка разрешённых плееров или искусственной задержки NEXT/PREVIOUS.

| Вход v45 | mediaKeysCfg | src_mode_default | Результат в receiver |
| --- | --- | --- | --- |
| IEDIA_BUTTON | включён | 0 | Исходный KeyEvent в AudioManager.dispatchMediaKeyEvent |
| MEDIA_BUTTON | включён | 0 | Исходный KeyEvent в AudioManager.dispatchMediaKeyEvent |
| IEDIA_BUTTON | включён | 1 | Исходный KeyEvent в обычный MEDIA_BUTTON broadcast |
| MEDIA_BUTTON | любой | 1 | Возврат без дальнейшей передачи |
| IEDIA_BUTTON | выключен | 0 или 1 | Исходный KeyEvent в обычный MEDIA_BUTTON broadcast |
| MEDIA_BUTTON | выключен | 0 | Нет дальнейшей передачи |

- **Границы версий:** исходник 0.103 KeysConfigReceiver.kt подтверждает ту же развилку AudioManager/обычный MEDIA_BUTTON, но детали сохранения режима сверены отдельно по v45: Lrj;->m сохраняет src_mode_default и для SRC-переключения формирует DOWN/UP PLAY_PAUSE. Таймеры распознавания жестов SRC/VA в исходнике 0.103 нельзя приписывать обычным NEXT/PREVIOUS.
- **Отдельная отвязка стрелок:** mediaKeysCfg и unbindArrows — разные настройки v45, что видно в Lmi;->jj. Lmi;->ub (code_item offset 1003576, SHA256 инструкций fc1396dc1fa98bd6c0502081f31ff94dbef759ff3abfa1c788b34a1419fc4c1f) задаёт прямую/обратную замену MEDIA_BUTTON ↔ IEDIA_BUTTON в dalvik-cache XSFInputService. Цепочка pp → Lfc → Luf вызывает shell-helper для этой операции и затем перезапускает процесс ecarx.xsf.inputservice. Наличие этой возможности в APK не доказывает, что переключатель включён и патч сейчас применён на пользовательской магнитоле. Никакие команды патча/перезапуска не исполнялись; не копировать такую системную модификацию в Natro без отдельного согласования.
- **Совместимость с плеерами:** в основной ветви MConfig не выбирает Яндекс Музыку; AudioManager направляет событие текущему системному получателю медиакнопок. Это совместимость со стандартным Android media-key интерфейсом, а не одновременная команда всем приложениям и не гарантия для проигрывателя, который этот интерфейс не поддерживает. Семантика сверена с официальной документацией AudioManager.dispatchMediaKeyEvent: https://developer.android.com/reference/android/media/AudioManager#dispatchMediaKeyEvent(android.view.KeyEvent).
- **Расхождение Natro и уточнение MUSIC-013/BASE-MEDIAKEY:** SteeringMediaKeyRouter получает вход из WidgetAccessibilityService.onKeyEvent и отправляет команды выбранной MediaSession через TransportControls. Он также не ограничен Яндекс Музыкой, но это другой входной путь. MEDIA_BUTTON в AndroidManifest.xml находится только в queries, не объявляет receiver; приём IEDIA_BUTTON в текущем Natro отсутствует. Поэтому цепочку «MConfig/Android → Accessibility → наш command-поток» нельзя считать обязательной. Выделенный command-поток и его журнал могут не участвовать в кнопках, которые MConfig перенаправляет через AudioManager/broadcast. Нулевые steering-input в присланном файле согласуются с непокрытым каналом, но без наблюдения самого входного события не доказывают ни конкретный маршрут на этой магнитоле, ни причину секундной задержки.
- **Требование к следующему согласуемому изменению:** сначала определить фактический источник и единственного владельца передачи медиакоманды — MConfig либо Natro. Простое добавление второго receiver при работающей пересылке MConfig недопустимо: возможны двойной NEXT или взаимная отмена PLAY_PAUSE. Диагностика должна различать action, режим, исходные eventTime/downTime, DOWN/UP/repeat, момент получения/отправки и текущий системный/выбранный получатель. Выбор текущего плеера должен уважать явно включённую фиксацию; совместимость со всеми поддерживаемыми плеерами не означает рассылку всем. Требование MUSIC-009 к адресному автозапуску и отсутствию случайного управления iPhone сохраняется: глобальный путь ручной кнопки нельзя бездумно переносить в boot/autoplay.
- **Приёмка:** не менее двух реальных плееров поочерёдно, смена активного плеера, пауза/возобновление, явно фиксированный плеер, разные поддерживаемые режимы MConfig, длинная работа без нарастания задержки и одна команда на одно нажатие. Нужна временная привязка реального входа к реакции плеера; по исходникам совместимость и устранение зависаний аппаратно не закрыты.

Изменены только записи требований и базы знаний. Функциональные исходники, версии, APK, MConfig, системные файлы магнитолы и удалённый Git не изменялись; разрешение на исправления и сборку не получено.

### 13.09.2026 — уточнение пользователя: не подменять схему мультимедиа MConfig

Пользователь уточнил исходную цель: Natro должен не мешать существующей схеме MConfig/Android и помочь установить причину нарастающей задержки, а не забирать себе обработку кнопок и выбор плеера. Вопрос о полном замыкании схемы на Natro не является разрешением на такой перенос. Предыдущее предложение «выбрать владельцем MConfig либо Natro» сужено этим уточнением: сохраняется существующий владелец MConfig/Android; новая маршрутизация, конкурирующий receiver и изменение системного inputservice не входят в задачу.

- Повторно проверен фактический код: widget_accessibility_service.xml запрашивает flagRequestFilterKeyEvents и canRequestFilterKeyEvents; WidgetAccessibilityService создаёт/запускает SteeringMediaKeyRouter вместе со службой. onKeyEvent передаёт поддерживаемый DOWN в router и возвращает handled=true, если команда принята в его очередь; соответствующий UP и повторы также поглощаются. Router сам выбирает MediaSession и вызывает TransportControls. Это активная альтернативная обработка, не пассивное журналирование; постановка в очередь ещё не означает исполнение команды плеером.
- Из этого следует конкретный предмет следующего согласуемого исправления: исключить собственную фильтрацию/поглощение физических медиакнопок и повторную отправку команд Natro, сохранив другие функции Accessibility, экранное управление музыкой и отдельно согласованный адресный автозапуск. Не переносить настройки выбора плеера Natro на штатные кнопки MConfig. Требования MUSIC-013 и последующие меры изоляции очереди не оправдывают сохранение альтернативного маршрута вопреки этому уточнению.
- Само наличие фильтра не доказывает его участие в присланном эпизоде: steering-input там отсутствует. Также main stall внутри Natro не доказывает заполнение очереди MConfig или блокировку системного медиаканала. Формулировка «забивается их канал» остаётся проверяемой гипотезой; нельзя сообщать её как найденную причину.
- Диагностика должна наблюдать существующую цепочку, не отправляя дополнительные команды и не вставая ради журнала новым обязательным синхронным посредником. Разделять получение исходной кнопки, обработку MConfig, системную передачу и реакцию плеера; при отсутствии доступных меток этапа явно указывать пробел. Проверять вклад Natro в задержку и нагрузку по сопоставимым условиям, в том числе после устранения его вмешательства, а не считать собственную быструю очередь измерением внешней цепочки.
- Аппаратный критерий: один физический жест — одна штатная команда текущему получателю MConfig/Android, работоспособность разных поддерживаемых плееров и отсутствие нарастания задержки при длительной работе Natro. Состояние штатной схемы, MConfig и системных модификаций без согласования не менять.

В этом уточнении изменены только документационные записи; функциональные исходники и APK не изменялись. Реализация и сборка по-прежнему требуют согласования.

### 13.09.2026 — разрешены исправления исходников и наблюдение штатных медиакнопок

Пользователь разрешил внести все обсуждённые правки, отдельно потребовав видеть нажатия и дальнейшие события в журнале. Это разрешение на изменения исходников и безопасные тесты, но не на сборку/подпись APK, установку на магнитолу, изменение системного inputservice, автоматическую выдачу привилегий или публикацию в удалённый Git. Предыдущие записи «исправления не согласованы» описывают более ранние этапы; с этого уточнения разрешение на исходники получено.

Пакет включает исключение самостоятельного перехвата/маршрутизации физических медиакнопок, пассивное наблюдение доступных событий MConfig/Android и откликов MediaSession, ограниченный фоновый просмотр журнала, информативный дамп queued-work/писателей и восстановление cold cluster-map. Также разрешены ранее установленные локальные дефекты камер и завершения/готовности ANCS; неизвестный источник GATT 133, полный путь до фактического звука и штатные поля «Поездки 2» не могут быть объявлены найденными по одному разрешению.

Новый журнал не должен становиться вторым владельцем кнопок. Доступная копия IEDIA_BUTTON/MEDIA_BUTTON — наблюдение, не доказательство физического происхождения/исполнения MConfig. Связь отклика плеера с ближайшим нажатием по времени явно обозначается как корреляция, а не ACK. При адресной доставке, остановленной рассылке или отсутствии доступа к MediaSession фиксируется ограничение наблюдаемости; дополнительные разрешения/root автоматически не включаются. При выключенном журнале и регистраторе наблюдающие подписки должны сниматься. Функции окон Accessibility, экранные кнопки и адресный автозапуск сохраняются.

Реализация и проверки продолжаются; аппаратные gates пока открыты. Версии и подписанные артефакты этим разрешением не меняются.

Уточнение камер по IMG_8390.jpeg: требуется не только отсутствие остатка после проезда. Обычный маленький значок той же камеры вообще не должен создаваться/отображаться под единым основным знаком — до приближения, при приближении и после проезда. Перекрытие размером/z-index, маскировка или позднее удаление не являются выполнением требования. Проверки должны подтверждать отсутствие дублирующего placemark уже при первичной отрисовке и смене владельца слоя; самостоятельные POLICE/ДТП и соседние события не удаляются глобально.

### 13.09.2026 — реализация согласованного пакета; исходники, не новый APK

Предыдущая запись «реализация продолжается» уточняется: подтверждённые локальные изменения внесены и проверены описанными ниже fixtures. Они не являются аппаратной приёмкой, новой подписанной версией или доказательством исчезновения всех пользовательских симптомов.

- **BASE-MEDIAKEY / MUSIC-015:** удалены SteeringMediaKeyRouter и фильтрация клавиш в Accessibility. Экранные органы управления, функции окон/жестов Accessibility и адресный автозапуск не удалены. MConfig/Android остаётся владельцем физических медиакоманд; Natro не меняет его настройки, XSFInputService, разрешения или системного получателя.
- **Журнал кнопок:** SteeringKeyDiagnostics динамически наблюдает IEDIA_BUTTON/MEDIA_BUTTON на отдельном looper с низким приоритетом receiver. Нет пересылки, abort, TransportControls или Binder-запроса к плееру внутри input callback. Фиксируются DOWN/UP/repeat, scan/device/source, исходные event/down timestamps, время наблюдения и последовательность. Отдельный worker наблюдает доступные MediaSession разных приложений, без выбора/управления плеером и без содержимого треков. Корреляция 15 с, максимум 32 нажатия, 32 входных callback/с и 16 сессий; превышения и отсутствие notification access видимы. Физическое происхождение, внутренний dispatch MConfig и реальный звук не объявляются наблюдёнными. Отключение debug и регистратора снимает подписки; старые callbacks проверяются по поколению.
- **Нагрузка журнала:** ActionRecorder читает ограниченный UTF-8 хвост от конца файла вне общего LOCK; чтение/форматирование экрана и экспорт вынесены с main. Экспорт фиксирует границу законченной записи под LOCK, копирует вне него и формирует JSON потоково. Асинхронная очередь регистратора ограничена 128 элементами и привязана к объекту сессии, поэтому позднее событие старой записи не попадает в новую. ThreadDumpFormatter резервирует queued-work и стеки SharedPreferences/писателей, сохраняя пределы 24 потока/14 000 символов.
- **Холодная карта приборки:** восстановление геометрии происходит независимо от входа в Settings, только при отсутствии здоровой surface; доступная TextureView восстанавливается при пропущенном первом callback. Поздний callback той же поверхности не освобождает уже опубликованный Surface; устаревшие callbacks не разрушают замену. Существующий видимый кадр сохраняется при resize. Отключённая панель не восстанавливается запоздалой попыткой.
- **Белый старт:** InstrumentPanelView не снимает alpha-gate на локальном update до успешной отправки именно текущей lease в Navigator. Endpoint журналирует результат IPC и поколение; producer frame ACK при этом явно отсутствует. Это исправляет подтверждённый показ до передачи поверхности, но не доказывает цвет первого последующего native/GPU буфера. NAV-019 соблюдается: полного tile ACK, bitmap/readback gate и обязательного ожидания полной карты нет.
- **Камеры / уточнение IMG_8390:** RouteRoadEventMapLayer не создаёт обычный placemark для control-объекта, заменённого единым знаком; с него убирается также POLICE-алиас той же записи. ScaledRoadEventStyleProvider отвергает соответствующий native on-route pin до stock-отрисовки. Настоящий ACCIDENT/иной остаточный тип той же записи передаётся stock-провайдеру уже без удалённых camera/POLICE-тегов. Отдельная полиция, ДТП и ALWAYS-события соседних дорог остаются. При захвате слоя исключение обычных pins выполняется до создания единых знаков, при отпускании — наоборот. Свежий пустой ahead-инвентарь не возвращает уже пройденные камеры полного маршрута.
- **Синяя табличка:** выбор берётся из фактического stock-провайдера Navigator 30.3.0, а не из простого наличия LANE_CONTROL/ROAD_MARKING_CONTROL. Камерный image ID `resource:<id>` разрешается в имя ресурса; дополнительная табличка допустима только для подтверждённо выбранного lane/crossroad/no-stopping рисунка. SPEED_CONTROL-рисунок не получает синюю табличку; TRAFFIC_CONTROL/PDD не выдаётся за контроль разметки/перекрёстка. При отсутствии stock-доказательства дополнительная табличка не выдумывается. Кэш ограничен 128 комбинациями семи control-тегов; выбор виден как camera-stock-choice.
- **ANCS:** Android stop из уже пустого owner-состояния вызывает существующую проверку teardown сразу, не ожидая отсутствующего GATT callback. Действующие scan/GATT/process-drain fences сохранены. iPhone Snapshot отдельно передаёт peerReady; C5 доступен лишь при active && peerReady. Запрос HELLO/передачи не называется подтверждённой доставкой. Первопричина GATT 133 этим не установлена.

**Проверки исходников:** `PYTHONPATH=tools/tests python -m unittest discover -s tools/tests -q` — 147 тестов, 146 прошли, 1 пропущен (`test_stock_maneuver_commands`: отсутствует внешний org.json JAR). Fixtures компилируют настоящие новые Java-классы наблюдения/регистратора/политик и исполняют извлечённые без изменения тела lifecycle-методов с инертными Android/MapKit/BLE-адаптерами; это не компиляция полного Android-приложения. Включены: отсутствие команд наблюдателя и смена плеера; снятие подписок и старые поколения; read-only хвост sparse 8 GiB и Unicode; потоковый экспорт 1202 JSON-событий с независимой JSON-проверкой; запрет попадания старого async-события в новую сессию; холодная геометрия/late callback/resize/off; порядок владения камерой без overlap, пустой ahead, все 22 категории и 80 событий, независимые полиция/ДТП; пустой ANCS owner при сохранённых live-owner/drain ограничениях. Два старых Java source-contract теста обновлены на запрет собственного роутинга, 7 их методов выполнены через минимальные assertion-адаптеры. Две существующие утилиты тестов получили только fallback к доступному `java com.sun.tools.javac.Main`, без ослабления assertions.

`ios/KX11-iPhone-ANCS-Helper-v70-personal/verify-v70-personal-contract.sh` проходит все имеющиеся wire/crypto/enrollment/role/runtime/telemetry/C5/Live Activity проверки. Xcode/Apple SDK и полный Android SDK/Gradle здесь отсутствуют: Swift/Android приложения не скомпилированы целиком, APK/IPA не собраны/не подписаны. Версии остаются 2.9.2 / 208021325; новых коммитов, push и установок нет.

**Открытые аппаратные gates:** обновить пару в обоих порядках и проверить карту без Settings; снять белый старт на видео; проверить отсутствие малого pin ещё до проезда и после, сравнить тип таблички с основным Навигатором; проехать с несколькими поддерживаемыми плеерами и повторным зависанием, сопоставив реальные наблюдения без выдуманных ACK; проверить ANCS после обновления без reboot. Данные штатной «Поездки 2», внутренний канал MConfig, фактический звук и причина GATT 133 остаются недоказанными. Нельзя выдавать оценки distance/average либо PA-наблюдения за штатные поля поездки.

### 13.09.2026 — разрешены сборка 2.9.3 и публикация исходников

Прямое поручение пользователя: «Собирай апк, не забудь выложить исходники и обновить требования на гит». Оно разрешает сборку/подпись новой пары и публикацию текущих изменений в публичный AGKulikov/Status, рабочую ветку feature/natro-map-trip-audit-20260912. Более раннее ограничение «не собирать/не публиковать в рамках разрешения на исходники» к данному выпуску больше не применяется. Автоматическая установка на магнитолу, изменение MConfig/системных служб или разрешений этим не запрошены.

Natro получает 2.9.3 / 208021326; базовая идентичность совместимого Navigator остаётся 30.3.0 / 739564630, его новая модификация помечается версией пары и точным SHA-256. Требуются прежний сертификат, один подписант, v2/v3, zipalign/CRC и сверка APK с опубликованными commit/tree. История и workflows 2.9.2 сохраняются; для 2.9.3 используется тот же защищённый процесс с отдельным маркером запуска. Изменения Helper v70 тоже публикуются как исходники, но APK не обновляют установленное приложение iPhone. Полная Android-компиляция/проверки и готовые артефакты будут зафиксированы в протоколе после их фактического получения; аппаратные gates, Trip2 и первопричина GATT 133 остаются открытыми.


### 13.09.2026 — уточнение контракта при полной сборке 2.9.3

Первый опубликованный кандидат 27be9fe6482ffd00b6efc7e18e13483a0bebf0e2 и CI 34776786633 не выпущены: полная Android-проверка дала 1883 теста, 1882 успешных и один отказ NavigationHudV2ContractTest на старом расположении строк camera drawable. Имена ресурсов перенесены в RouteCameraPolicy вместе с выбором по настоящему stock image ID. Source-contract исправлен на проверку цепочки stock-провайдер → политика и наличия обоих ресурсов в политике; поведенческие tests speed/lane/crossroad не отключаются. Повторный кандидат должен пройти весь обязательный pipeline до подписи. Эта поправка касается теста, не отменяет требований по камерам и аппаратной приёмке.


### 13.09.2026 — подписанный выпуск 2.9.3 и публикация доказательств

Поручение о сборке и публикации выполнено в части источников и проверенной подписанной пары: source bc9a069460493711d4c51b7f58a752972007ff34, tree 3b12cdf7a66658c8ea566f74940d50afca024208, release CI 34777315541 / run 2 успешен. Natro 2.9.3 / 208021326: SHA256 19133dbabe4e6347897468e7ade8a101d3998b1830f10c3195f717096c508e62; Navigator 30.3.0 / 739564630, модификация пары 2.9.3: SHA256 48aea07ece1c3c6a73a1ce67563ab8741c504c25297f5f047fda13847aef0820. Оба APK сохраняют пакеты и прежний сертификат 6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75, один подписант, v2/v3; CI проверил zipalign/CRC и статическую совместимость KX11. Итоги скачанных XML: 1883 теста, 370 suites, 0 failures/errors/skipped; инструменты с настоящим org.json — 152 успешные проверки без пропусков. Текущий Helper v70 contract прошёл, IPA не собиралась.

После скачивания сверены SHA-256 и размеры CI-архивов, их CRC, весь SHA256SUMS, реальные APK identity/certificates и установленные DEX-классы/ключевые методы. В Navigator относительно 2.9.2 изменён только classes19.dex, прочие 17030 payload entries совпадают; META-INF подписей исключён. Proprietary baseline, ресурсы и независимые приложения не перепубликовывались как исходники. В Git добавлены протокол и машинные отчёты docs/releases/2.9.3. Протокол отделяет исходный build commit от последующего коммита доказательств и сохраняет историю первого отклонённого CI-кандидата.

Пакет содержит согласованные изменения пассивного журнала кнопок и нагрузки журналов, cold-start поверхности, запрета малого camera pin под основным, штатного выбора типа камеры и пустого ANCS owner. Это не аппаратная приёмка: отсутствие белого native кадра/задержек музыки, запуск без Settings после обновления, камеры/ДТП на реальном маршруте и reconnect без reboot требуют KX11. Достоверные штатные поля «Поездки 2» не получены и не заменяются оценкой distance/average. iOS изменения опубликованы только как исходники Helper и не устанавливаются Android APK. Установка на магнитолу не выполнялась.


### 14.09.2026 — аппаратный результат 2.9.3 и уточнение знака контроля

Дополнение IMG_8401: у live-карточки светофора иногда отсутствует хвостик, тогда как у другой карточки он виден. Проверять целостность штатного изображения, соответствие выбранной стороны/якоря и повторное создание текстуры после смены положения; тело и хвост должны оставаться одной композицией, без обрезания и отдельного несовпадающего указателя. По одному фото причина пока не доказана; проверка включена в текущий пакет и не заменяет задачи музыки, ANCS, камер и белого старта.

Пользователь сообщает: белая вспышка сохранилась; ANCS после обновления не подключился; задержка переключения музыки уменьшилась, но остаётся. Эти симптомы не приняты на KX11, предыдущая успешная сборка/CI не закрывает NAV-019/GATE-082, ANCS post-update и MUSIC-015. Новые журналы Android/iPhone и status-widget-debug(2).txt содержат историю нескольких версий; актуальный процесс 2.9.3 начинается 14.09 в 07:05:25, после обновления, и снова в 07:16:45 после перезапуска. Старые stalls нельзя приписывать новой версии.

Дополнительные фото 7B92034B-1EB5-4685-9EAB-EFA7CE03EB8A.jpeg и 45EF265F-8BB5-423E-A88D-F83DCFD92266.jpeg уточняют MAP-005/027 и требование штатного выбора категории: если основной Навигатор показывает только контроль разметки, Natro не должен добавлять к нему круг «110» из положительного speedLimit записи. Выбранный штатным провайдером тип должен определять и наличие добавочной таблички, и сам факт показа ограничения скорости. Соседняя самостоятельная камера скорости сохраняется; обычный малый pin под единым знаком по-прежнему запрещён.

Следующая пара фото 3CBAE1AD-9ACB-4DCB-9F5F-EBB1F9B77AAB.jpeg / F9D34926-250F-4B03-96C8-F30C19ADBBA3.jpeg показывает другой обязательный случай: в основном Навигаторе составной знак «разметка + 110», у Natro только «110». Поэтому приёмка должна покрывать все три варианта (speed-only, lane-only, combined) по фактическому штатному представлению. Правило выбора единственного изображения обычного road-event pin не считается доказательством правильного состава крупного камерного знака; простое принудительное скрытие одной половины не исправляет весь дефект. Эта запись уточняет формулировку предыдущего абзаца о выбранном штатном типе.

Первичные наблюдения: в 2.9.3 в 07:17:14 main ждёт QueuedWork, queued-work-looper выполняет SharedPreferencesImpl.writeToFile/FileDescriptor.sync, восстановление отмечено через 8682 мс. Это подтверждение блокировки Natro, не доказательство полной причины задержек MConfig/плеера. Пассивный журнал видит три MediaSession, но broadcasts_received=0; физические нажатия и время внешнего dispatch остаются ненаблюдаемыми. После обновления CONTROL/телеметрия заработали, но две transient ошибки подписки ANCS Notification Source перевели Android в WAIT_ANCS без таймера; до отключения радио в 07:16 новых попыток подписки нет. Числовой status CCCD в старом журнале не записан, причина самих отказов пока не доказана. Продолжается анализ и исправление подтверждённых локальных дефектов; MConfig/системные службы, пары Bluetooth и реальные данные поездки не подменяются.

### 14.09.2026 — состав кандидата 2.9.4 и уточнение приёмки

1. ANCS: WAIT_ANCS_RETRY отличается от отсутствующего сервиса; один same-owner retry через 1/3/10/30/60 с, затем раз в минуту. Успешные CONTROL/телеметрия сохраняются, READY только после NS+DS. Таймеры и callbacks ограждены epoch/owner/operation. ATT без callback нельзя перезаписать: после 30 с при следующем retry используется существующее завершение точного owner, без параллельного GATT. Числовые отказы/непоставленные CCCD и возраст слота записываются. Это исправление dead-end recovery, не объявление первопричины iOS/Android Bluetooth.
2. Музыка: частые кэши NavigationDataRepository, MediaBroadcastRepository, PhoneTelemetryStore публикуют RAM немедленно, фон сохраняет последний снимок раз в 5 с через commit. Старые снимки не накапливаются при медленном диске; главный поток не ждёт эти записи через QueuedWork. Последний несохранённый кэш может потеряться при kill; freshness и boot/address проверки сохранены. Постоянные пользовательские настройки, enrollment/ownership/команды не меняются.
3. BASE-MEDIAKEY/MUSIC-015: расширено только наблюдение. При существующем READ_LOGS отдельный logcat-reader читает whitelist input/media tags, извлекает медиакод/action и реальные timestamps, отбрасывает произвольный текст. При недоступном разрешении/логировании прошивки отмечает отсутствие покрытия. MConfig/Android остаются владельцем пересылки, Accessibility key-filter, root и новый медиамаршрут не добавляются. Session feedback — временная связь, не audio ACK.
4. MAP-005/027: прежняя интерпретация обычного stock pin как полного крупного знака **заменена** native-аудитом PlatformIconsProviderImpl/RoadEventPlatformImage. Скорость требует SPEED_CONTROL и известного limit. Разметка, перекрёсток и запрет остановки составляются независимо; одинаковые LANE/ROAD_MARKING таблички объединяются только внутри одного event. Контроль скорости нельзя выводить из road limit. Все три фото-сценария и более раннее ложное combined сохраняются в аппаратной приёмке; upstream различия событий/настроек пока не доказаны.
5. IMG_8401: getSize stock-светофора не учитывает shadow union, в отличие от bitmap/getAnchor. Добавлены radius/offset/scale полных границ и метки stock/fallback/leg/размеров/id только при смене геометрии. Тело/хвост остаются одной картинкой. Источник отсутствующего хвостика на фото окончательно не установлен; восемь сторон, обе темы, масштаб и движение требуют KX11.
6. NAV-019: на HUD введена проверка успешной отправки текущей lease, аналогичная приборке; оба первых update логируют SurfaceTexture timestamp. Проверка полного tile load, пиксельный gate и обязательный producer ACK запрещены прежним отрицательным результатом и не возвращаются. Белая вспышка после отправки lease остаётся открытой.
7. Требования по дорожным событиям и штатной «Поездке 2» сохранены. Не считать успешные fixtures доказательством наличия двух конкретных ДТП либо совпадения поездки с приборкой; новые кэши не меняют источники и не фабрикуют отсутствующие поля.
8. Выпуск по действующему поручению: Natro 2.9.4 / 208021327, Navigator 30.3.0 / 739564630 с новой меткой пары; прежняя подпись, один подписант, v2/v3, CRC/zipalign, source commit/tree и proprietary границы обязательны. Итоговые факты сборки добавляются после CI и проверки скачанных APK. Протокол диагностики: docs/FIELD_AUDIT_2026_09_14_RU.md.

### 14.09.2026 — фактический выпуск 2.9.4

Опубликованный build commit `32ad1445df4e9fcd476d52a8a3fee22fe9bd9234`, tree `7bdf381c13d75942ddd06e46e170ba648a63cb36`. Source CI `34810494239` и защищённый release CI `34810494266` завершились успешно. Первый source CI `34810287441` имел один устаревший текстовый контракт; история отказа и его корректировка сохранены. Итог: 1893 unit-теста в 372 suite, failures/errors/skipped=0, 154 tool tests OK, актуальный Helper v70 contract PASS.

Natro-2.9.4-signed.apk — 28376430 байт, SHA-256 `7ff5c2ec100deec83f8e69ec1f1fbe5f93041dfb7b9b5477022401817c0354be`; Navigator-30.3.0-Natro-2.9.4-signed.apk — 155153827 байт, SHA-256 `65ddfcc1f2d32a4059b2a7dc34b8d8f0dd90b2994c5c44cd2579f8511f63f42f`. Прежний сертификат `6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`, один подписант и v2/v3 подтверждены. CI проверил zipalign и KX11 static gates; локально сверены GitHub artifact digests, SHA256SUMS, ZIP CRC, package/version/minSdk, сертификаты и наличие изменённых методов в реальных DEX. В Navigator относительно 2.9.3 отличается только classes19.dex, остальные 17030 payload entries совпадают; META-INF подписи исключены.

Файлы сохранены для выдачи пользователю; отчёты в docs/releases/2.9.4. Этот выпуск подтверждает включение исходных исправлений в APK. Он не закрывает аппаратные gates белой вспышки, ANCS без reboot, фактического времени кнопок/звука, трёх составов камер и исчезающего хвостика. Новых достоверных полей «Поездки 2» нет. Закрытая база, личные журналы/фото и ключи не добавлялись в Git. iOS приложение не переустанавливалось, на магнитолу ничего не устанавливалось.

### 14.09.2026 — повторение хвостиков и музыки после 2.9.4

Приёмка MAP-039/042 и MUSIC-006/015 остаётся отрицательной. В новой выгрузке первый маркер
Natro 2.9.4 — 17:53:57.093; утренние и ранние вечерние зависания 2.9.3 не приписывать ей.
В 18:00:00.996 main находится в DiagnosticJournal.appendLocked → FileOutputStream.write;
восстановление 18:00:01.590, stalled_for_ms=4698. Поэтому асинхронными должны быть **все**
обычные уровни/источники журнала, включая ранние записи, не только журнал кнопок. Файловый
lock записи/ротации/экспорта не должен блокировать producer; очередь ограничена, overflow
считается явно, clear/disable отсекают старый epoch, crash сохраняет отдельный best-effort путь.

Теперь фактически видны шесть system_key_log (три DOWN/UP для NEXT): возраст событий у DOWN
270 / 15816 / 59962 мс; у UP 786 / 41567 / 88129 мс. Это возраст переданной KeyEvent-метки,
не измерение физического нажатия и не задержка чтения logcat. Source timestamp почти совпадает
со временем наблюдения. Смена состояния/метаданных плеера следует за DOWN в пределах секунды,
но это временная связь, не подтверждение звука. Нельзя считать короткий main stall доказанной
причиной минутной задержки или подменять MConfig/Android собственным роутером. Отдельно улучшать
пассивные метки этапа/процесса/возраста и не отбрасывать диагностику старых событий как будто их нет.

Штатный TrafficLightViewImpl задаёт cornerRadius=floor(bodyHeight/2). В BalloonTextureImpl
центральные боковые ножки LEFT_CENTER/RIGHT_CENTER зажимают базу между radius и height-radius:
на капсуле остаётся 0–1 пиксель, при совпадении концов возникает вырожденный Bezier. Такие стороны
выбираются в журнале 17:56, а увеличение shadow bounds в 2.9.4 не меняло саму ножку. Уточнение
MAP-038: проверять все восемь сторон, но выбирать только штатные стороны с невырожденной базой;
отсутствующую измеренную геометрию нельзя заменять предположенной. Штатный рисунок, единая
текстура, точная координата, масштаб, viewport/route/camera collisions и fallback сохраняются.
Новые проверки должны включать запрет повторного выбора недопустимой прежней стороны и
отсутствие проекции. Другие причины исчезновения, в том числе кадр с красным «6», до проверки
фактической текстуры/кадра не объявлять устранёнными. На момент разбора новая APK и её аппаратная приёмка ещё не выполнены; результат последующей сборки указан ниже.

### 14.09.2026 — подписанный выпуск 2.9.5 после вечернего отрицательного результата

Сборка и публикация исходных коррекций выполнены, аппаратная приёмка не выполнена. Source
fa623bd893fe23b04c586b6e7eca868d29a47ccc, tree c7dea83d4ac2f443891b66d72aa3d157b7d29a95;
source CI 34862131335 и release CI 34862131513 успешны. Natro 2.9.5 / 208021328:
SHA-256 ff3b026657e23c10254d07e0d01e408d6d782a441d2e58d3a0f8a45b7d2aadd0; Navigator 30.3.0 /
739564630, модификация 2.9.5: SHA-256 82c046f6fe849d1f93e6099528b44a0b9626ff55d76aa3f41b1d206b6a0b2a53.
Скачанная пара сохраняет пакеты и прежний сертификат, одного подписанта и v2/v3; проверены
архивы, весь SHA256SUMS, реальные identity, source provenance, CRC, новые DEX-методы и статические
KX11 gates. В Navigator относительно 2.9.3 изменён только classes19.dex, 17030 прочих payload
entries совпадают. 1895 unit-тестов / 372 suites, 160 проверок инструментов, без ошибок/пропусков;
Helper v70 Personal Team contract PASS. Протокол и машинные отчёты: docs/releases/2.9.5.

Запрет вырожденных stock ножек, асинхронность всех обычных записей журнала и дополнительные
пассивные стадии кнопок — подтверждённые исходные изменения, не обещание полного устранения
симптомов. Минутное ожидание KeyEvent, остальные исчезающие хвостики, белый старт, штатный Trip2,
ANCS post-update и конкретные отсутствовавшие ДТП остаются под соответствующими открытыми gates.
MConfig/Android routing, XSFInputService, Bluetooth-пары и выданные разрешения не менялись.
На магнитолу ничего не устанавливалось. Сначала устанавливается Navigator, затем Natro,
поверх совместимой пары, без удаления приложений и очистки данных.
# Дополнение 15.09.2026: MEDIA, штатные элементы приборки и альтернативы

Текущий запрос пользователя разрешает перенести поведение MEDIA из MConfig+ v46.1 в Natro для сравнения после отключения этой функции в MConfig. Требуется полная логика выбранной вкладки MEDIA, включая независимое отключение штатного действия, исходные DOWN/UP/repeat и системный выбор плеера. Ранее согласованное 13.09 ограничение «только пассивное наблюдение / не менять XSFInputService» **superseded только для явно включённой новой функции**; при выключенных новых настройках оно сохраняется. Accessibility-фильтр и выбор собственной MediaSession не возвращаются. Экранные кнопки и адресный автозапуск остаются отдельными.

| ID | Требование | Статус и приёмка |
|---|---|---|
| MUSIC-016 | Поведение MEDIA сверяется с оригинальным MConfig+ v46.1: включение обработки независимо от перенаправления XSFInputService, AudioManager с исходным KeyEvent, штатная рассылка в режиме другого SRC-источника и при выключенной обработке. Исключить собственные петли и двойную доставку при оставшемся установленным MConfig. Не создавать очередь минутной давности. | Исходники и JVM replay готовы; сборка/аппаратная приёмка отдельно, GATE-090 открыт. |
| CLUSTER-027 | В настройках панели приборов добавить «Скрыть штатный знак ограничения скорости» с точным TSR-маршрутом MConfig, проверкой ответа/чтения, восстановлением при выключении и после нового подключения/зажигания. Подпись должна объяснять, что изменяется штатная настройка TSR. | Исходники готовы; подтверждение на KX11 отсутствует, GATE-091 открыт. |
| CLUSTER-028 | В том же разделе добавить «Скрыть белую полосу внизу экрана водителя»: при NaviMode=3 временно запретить SYSTEM_ALERT_WINDOW только com.ecarx.dimmenu, восстановить при выходе из режима и выключении. Проверять AppOps и отменять устаревшие задачи. | Исходники готовы; подтверждение на KX11 отсутствует, GATE-091 открыт. |
| MAP-065 | Проверить отсутствующие таблички альтернативных маршрутов: на IMG_8419 основной экран содержит «То же время», на IMG_8420 приборка содержит альтернативную линию без таблички. Линия и подпись — независимые этапы; не подменять штатный текст вычисленной строкой. | Воспроизведён отказ всех позиций из-за полного bitmap bounds; исправление тела collision проходит replay. Нативная отрисовка не подтверждена, GATE-092 открыт. |
| GATE-090 | Несколько Android-плееров, смена активного источника, DOWN/UP/repeat, независимые переключатели MEDIA и штатного действия, восстановление, отсутствие двойных команд и роста задержки не менее 30 минут. | Открыт: программные проверки не заменяют KX11. |
| GATE-091 | На KX11 проверить каждый штатный элемент отдельно: включение/выключение, NaviMode 1/3, холодный старт/QuickBoot, восстановление после ошибки и прекращение конфликтующих настроек MConfig. | Открыт. |
| GATE-092 | В одинаковом маршруте сравнить главный экран, HUD и приборку: «То же время», быстрее/медленнее, смена альтернатив, отсутствие наложения на обязательные указатели. | Открыт. |

Отключение журнала со слов пользователя не устранило задержку. Новый журнал status-widget-debug(4).txt (SHA256 94713485b2a334dba8b548b44abbef1eafbf562887150d996ecbc32fd2c959c2) содержит поздние KeyEvent уже на стороне MediaSessionService, но не доказывает виновность MConfig и не исключает влияние нагрузки нашего Navigator. Белый старт остаётся не принятым; перенос MEDIA не является объявленным исправлением навигации. Фото и закрытые APK/декомпиляты не публикуются.

Подробное сопоставление с оригинальным APK, намеренная изоляция NEDIA, восстановление OFF, первичные SHA-256 и границы тестов: [аудит 15.09.2026](docs/MCONFIG_MEDIA_OEM_ALTERNATIVES_2026_09_15_RU.md). Для выпуска подготовлен workflow 2.9.6 / 208021329; результат сборки фиксируется отдельно.

Первый полный CI кандидата 2.9.6 скомпилировал приложение, но выявил два устаревших списка контрактов нового экрана (1895 тестов, 2 отказа). Списки канонических разделов/возврата актуализированы без удаления проверок; дополнительно прерывание ECARX TSR теперь завершает ожидающий UI callback. Требуется повторный полный CI; первый кандидат не выдавался пользователю.

Результат 2.9.6: подписанные APK проверены по опубликованному build source и фактическим байтам; программные MUSIC-016/CLUSTER-027/028/MAP-065 реализованы. Наличие нужных DEX-методов и source replay не означает аппаратную приёмку. GATE-090…092 открыты. [Итоговый протокол и SHA-256](docs/releases/2.9.6/README_RU.md).

## Дополнение 15.09.2026: единое медиа по mSaver 2.8.1 и табличка у развилки

Пользователь отклонил текущую стабильность отображений: трек/обложка прыгают либо обновляются
поздно, тогда как заставка обновляется своевременно. Переданы IMG_8428.mov (46,6 с;
SHA-256 39a229f611eb89dd3fdec1e5524f9ebb71c70a6afff89060e02f639b4a322d58) и закрытый
mSaver_2.8.1_HOME.apk (7d24e66c7bd0b404433a5dbfdb77be0ede0d47ae2268af28f42274a1774ccb8c).
Повторное отсутствие альтернативной таблички подтверждено пользователем: GATE-092 не принят.

| ID | Требование | Статус / приёмка |
|---|---|---|
| MUSIC-017 | Повторить принцип получения и согласованного обновления плеера mSaver во всех наших медиаотображениях: HOME, панель медиа, шторка, статус/всплывающая/водительская панель, HUD и приборка. Единый снимок; оперативные медиауведомления и их точные session tokens, согласованные title/artist/artwork/playback/timeline, резервный broadcast без отката живого плеера. Сохранить Like, seek, fixed-player, оформление и правила видимости. Не создавать зависимость от установленного mSaver/MConfig. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.7 / НУЖЕН KX11; GATE-093. Прежняя безусловная временная приоритетность конфликтующей MConfig-рассылки заменена этим требованием для плеера с живым медиауведомлением. |
| MUSIC-018 | Убрать подтверждённое ожидание AudioManager.getStreamVolume на главном потоке из пути публикации медиа. Задержка службы громкости не должна блокировать обновление трека и интерфейс. Все отображения используют одно чтение/снимок вместо независимого опроса. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.7 / НУЖЕН KX11; GATE-093. |
| MAP-066 | Показывать штатный текст альтернативной таблички у развилки с текущим маршрутом. Сохранять точную координату кончика; искать свободную сторону и ограниченно увеличенное расстояние от развилки, не перекрывать обязательные указатели/курсор и не выходить за viewport. Не выдумывать текст/альтернативу, не возвращать общий пройденный префикс, не отключать нативное разруливание конфликтов. | ЗАМЕНЕНО MAP-067 в части точки привязки; исторически в подписанной 2.9.7; уточняет MAP-065, GATE-094. Полностью занятый экран не разрешает наложение на обязательные объекты. |
| GATE-093 | На KX11 сравнить все медиаотображения с mSaver: быстрые next/previous, пауза/продолжение, одинаковая обложка у соседних треков, смена session token и приложения, отсутствие/возврат notification access, 30 минут работы. Не должно быть отката трека/поздней обложки, расхождения экранов или ожидания громкости на main. | Открыт; unit/replay не заменяют видео/проверку пользователя. |
| GATE-094 | При штатно существующей альтернативе проверить табличку на HUD/приборке у развилки при повороте/масштабе карты, рядом с полосами, светофорами, камерой, курсором и несколькими альтернативами. Проверить свободные удалённые позиции, край экрана и действительно занятый экран. | Открыт; submitted не означает видимые пиксели. |

Журнал status-widget-debug(5).txt (2d0ead524872c87d0ff7627b916950e778947c813146ade9ffb05f0b0ded68e7)
содержит уже в 2.9.6 main-stall 3,4 с на AudioManager.getStreamVolume и 3,826 с на загрузке
MediaButtonController preferences. Очередь 60 MEDIA-событий 0–22 мс, отдельные события уже
при входе старше на 28,2/7,4 с: первопричина этой задержки и виновность MConfig не доказаны.
TSR=0 и AppOps белой полосы прочитаны успешно; это не полная аппаратная приёмка OFF/ON.
В status-action-session.json (2fe06a246dca549dd3e8d3801cd4e41a57bb2ed346011263135f7ce03ca7776a)
нажатия левой подрулевой кнопки подтверждены пользователем, но однозначный сигнал не выделен;
root EV_KEY не записывались, hardware_key_events=true — устаревшая метка. Перехват этой кнопки
не реализован и не обещан. Белый старт и остальные открытые критерии не закрываются этими правками.

### Уточнение пользователя: все кнопки и полный каталог действий MConfig

Пользователь отклонил дополнительный «Штатный источник SRC»: такого переключателя нет на
вкладке MEDIA. src_mode_default является состоянием действия переключения SRC, а не новым
самостоятельным пользовательским тумблером. Прежнее описание дополнительного тумблера в
аудите 2.9.6 **ЗАМЕНЕНО** MUSIC-019.

| ID | Требование | Статус / приёмка |
|---|---|---|
| MUSIC-019 | Полностью перенести вкладки MEDIA, SRC / WeChat, ★, VA, DM, POWER из MConfig+ v46.1: точные поддержанные 1×/2×/3×/длинное, независимые включение и отключение штатного действия, DM громкость (шаг 1–20) / пользовательские L/R действия. Не добавлять неподдержанные тумблеры/жесты. Источник SRC изменяется соответствующим назначенным действием, а не лишним тумблером MEDIA. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.7 / НУЖЕН KX11; фото IMG_8430…8434 и закрытый исходный APK. |
| MUSIC-020 | Подробно изучить и повторить **все** предлагаемые MConfig назначения кнопок и их параметры, а не заменить ограниченным перечнем функций Natro. Зафиксировать каталог действие → условие/параметры → исполняемый путь → тест. Не заявлять точную эквивалентность непроверенной ветки декомпилята; сверять спорные условия по DEX. Сохранить независимость от службы MConfig при её отключении. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.7 / НУЖЕН KX11; источник MConfig+ v46.1 SHA-256 a1f2f1d486422afd65a47ba06201ed0a87a8dd4f7b9052db860765a5e3fb35e0. |
| GATE-095 | На KX11 проверить все вкладки и доступные действия, тайминги серий/удержания, отсутствие дополнительного короткого после длинного, DM в обоих направлениях с/без музыки, сохранение штатного поведения выключенных функций и восстановление после перезапуска. Отдельно проверить POWER и длительное ★; не выполнять диагностические действия управления автомобилем автоматически. | Открыт; воспроизведение событий в тесте не является физической приёмкой. |

Видео IMG_8435.mov, SHA-256 dd7a34fac44114e3e8351309ab3087cee8b013d87ebe0ff367ef4311dde30014,
длительность 50,167 с, добавлено как свидетельство редактора назначений: SRC 2× запускает
Яндекс Музыку, VA отправляет адресные broadcast ворот/парковки в Natro, DM L-1× — PREV_1
приложению режимов, POWER 2× — заставку на пассажирском экране, POWER 1× — питание этого
экрана. Обрезанный полем полный идентификатор команды не восстанавливать по догадке.

| ID | Требование | Статус / приёмка |
|---|---|---|
| MUSIC-021 | Кроме полного каталога MConfig, дать назначать физическим кнопкам все исполняемые действия, ранее добавленные в меню экрана водителя Natro. Использовать общий редактор и исполнители приложения/готовой функции/автомобиля/умного дома/сценария/телефона/Intent, сохраняя параметры и условия; информационные плитки и разделители не являются командами. | В СОСТАВЕ ПОДПИСАННОЙ 2.9.7 / НУЖЕН KX11; прямое уточнение пользователя 15.09.2026. |

### Локальный кандидат 15.09.2026 — состояние выполнения MUSIC-017…021 и MAP-066

Исходники реализованы; статус «В РАБОТЕ» выше теперь относится к полному Android CI,
подписанной сборке и физической приёмке. [Матрица всех действий и протокол проверок](docs/BUTTONS_MEDIA_MAP_2026_09_15_RU.md).
Редактор физических кнопок использует общий ShortcutActionPicker и DriverPanelActionExecutor,
полные параметры Shortcut сохраняются отдельно для каждого жеста. Добавлены все шесть
вкладок MConfig и каталог 0…34; дополнительный каталог меню Natro имеет ID 100.
Лишний тумблер SRC удалён. Состояния автомобильных действий подписываются для включённых
назначений; подтверждения общего исполнителя сохраняются.

Общий плеер связан со всеми перечисленными отображениями; чтение/запись медиа-громкости
вынесено из MAIN, поздние ответы и обложки имеют проверку владельца. Табличка альтернативы
получила восемь сторон и пять расстояний у развилки при сохранении приоритета обязательных
объектов и native MINOR collision. Локальные Java policy/source и replay проверки пройдены;
разбор Java без ошибок не называется компиляцией Android.

Новые APK ещё не созданы и пользователю не выдавались. Автоматическая проверка отклонила
отправку исходников в публичный AGKulikov/Status как не имеющую подтверждённого разрешения
на эту публикацию; повтор после проверки репозитория, REL-007/008 и состава исходников
также отклонён. Обход отправкой через другой инструмент не выполнялся. До нового разрешения
кандидат сохраняется локальными git-коммитами; полный CI и новая подписанная пара ожидают
допущенной публикации. GATE-090…095, белый старт и идентификация левой подрулевой кнопки открыты.

### Продолжение 15.09.2026 — публикация разрешена, проверка Android началась

Предыдущая блокировка публикации больше не действует: пользователь явно ответил «Разрешаю»,
затем поручил продолжить сборку. Исходники опубликованы в AGKulikov/Status, ветка
feature/natro-map-trip-audit-20260912, commit 908e5fd24e6463610c2edc0634bac58566819b19,
tree a98424f350821c7b565b83254dab5f8deb3b9a08 — дерево побайтно совпадает с локальным кандидатом.
Полный CI 34998857105 обнаружил оставшийся вызов удалённого readSystemVolume в конструкторе
MediaPanelView. Вызов удалён: начальная громкость приходит из общего Snapshot; прямое чтение
AudioManager в конструктор не возвращено. Регрессионная проверка контролирует оба условия.
Новый подписанный APK пока не собран. Продолжаются полные тесты и подготовка версии
2.9.7 / 208021330; старый APK не выдаётся под видом обновления. Реестр, описание выпуска,
исходники и проверки фактических файлов должны быть опубликованы вместе с результатом.

Повторный CI 35003306693 скомпилировал Natro и выполнил 1896 unit-тестов: три проверки
содержимого исходников потребовали актуализации к MUSIC-017. Две ещё требовали старый
запрет повторной обложки по пикселям; вместо него проверяются владелец уведомления,
сброс на смене трека, отклонение позднего декодирования и корреляция сессии. Третья требовала
дублированную запись истории непосредственно из WidgetService; теперь подтверждает общий
LauncherMediaController и сохранение истории для обоих путей публикации. Поведенческие
тесты не отключены; эти три контракта добавлены также в локальный replay. Сценарий пары
2.9.7 и предварительное описание подготовлены; фиксированная историческая default-версия
2.2.10 в build.gradle не переписана, новая сборка задаёт свои versionName/versionCode явно.

### Выпуск 2.9.7 от 15.09.2026 — проверенные APK

Пара 2.9.7 / 208021330 собрана и проверена 15.09.2026. Build source `bf08e40817faa02ddef645a9b09bb19d1ed98b60`, tree `7aa804a487a88f342da8da234493e622b9ced1f5`; source CI `35003875068` и release CI `35003875053` успешны. Обе выгрузки XML: 1896 unit-тестов / 372 suite без ошибок и пропусков; 170 проверок инструментов успешны. Скачанные APK совпали с CI по SHA-256, проверены CRC, package/version/label, прежний один сертификат в v2/v3 и фактические DEX-методы. Natro сохраняет пакет и подпись 2.9.6, код увеличен ровно на один. Navigator отличается от 2.9.6 только classes19.dex; 17030 остальных payload entries совпадают, META-INF подписей исключён.

GATE-090…095 остаются открытыми. Белый старт, ухудшение за поездку, полное совпадение всех физических действий с MConfig и код левой подрулевой кнопки не объявлены подтверждёнными.

Предыдущие записи об ожидании CI/сборки относятся к промежуточным кандидатам и заменены этим результатом. Пользователь явно разрешил публикацию и поручил продолжить. Исходники, требования и описание опубликованы; исходные proprietary APK, декомпиляты, пользовательские журналы и незашифрованный ключ в публичное дерево не помещены.

При финальном сохранении отдельных APK отключилась рабочая среда. Сохранение файлов для выдачи отдельными ссылками не подтверждено. Сам проверенный комплект доступен в [артефакте успешной сборки](https://github.com/AGKulikov/Status/actions/runs/35003875053/artifacts/10411380673); это не старый APK. Разрыв среды не меняет результат сборки или проведённой сверки байтов.

### 04.10.2026 — Android-проверка кандидата 3.0.2

CI 37172326239: Android-компиляция выполнена, 1915 unit-тестов, 11 падений старых
source-contract строк после профильных вызовов и новых экранов. Проверки актуализированы
с сохранением условий: отдельный профиль, системный телефон, видимый Back, порядок
первого кадра и независимая миграция климата. Локально 50 проверок проходят.
Дополнены испытания typed prefs и восстановления участника до/после COMMITTED.
Navigator учитывает backup-файл AtomicFile при аварийном старте. Патчер проверяет
владельца блокировки и возвращает оригинал при неуспешной проверке записи.
Подписанные APK пока не готовы; физические gates KX11 не закрыты. Актуальный состав
и ограничения: docs/NEXT_BUILD_PREPARATION_2026_10_03_RU.md.

### 04.10.2026 — подписанная проверочная пара 3.0.2

Natro 3.0.2 / 208021335 и Navigator 30.3.0 подписаны прежним сертификатом. Build
commit 33c5a1e17ac1eb61e268b1bce1d46f350ccc0a45, tree 77deb1bcbb66dcbf4c370de9b5d6bd2d002094b6,
CI 37173212091 успешен: 1915 unit и 218 tool tests. APK v2/v3, CRC, 16 KiB alignment,
package/version/label проверены; подпись не изменила payload Natro. У Navigator
изменён только classes19.dex, 17226 payload entries сохранены.
Это закрывает Android/artifact этап кандидата, но не все требования выпуска:
SETUI-003, сквозная полнота backup и физические KX11 gates остаются открытыми.
Итоговый состав, ограничения и SHA-256: docs/RELEASE_3_0_2_RU.md. Исторические
записи об отсутствии подписанного APK заменены этим результатом.

### 11.10.2026 — ROUTEDIAG-001: опыт автоматического получения назначения iPhone

Пользователь разрешил диагностическую сборку существующего мода Navigator для проверки
облачной истории назначений. Сохранить текущую интеграцию HUD/оконного режима; Natro
3.1.3 не менять. Открытие диагностики долгим нажатием нашей кнопки оконного режима,
явные Start/Stop, запрос sync, маркеры действий и копирование журнала.

ROUTEDIAG-001: различать исходный baseline, добавление, изменение и удаление записи;
логировать исходный last_used и время обнаружения раздельно. История не доказывает
активный маршрут, его отмену или устройство-источник. Не запускать/заменять маршрут.
ROUTEDIAG-002: использовать открытую авторизованную базу штатного DataSync; не менять
аккаунт, записи, период sync и владельца базы. Только свои listeners/snapshots;
fail-closed при неизвестной структуре/неоднозначной базе/смене аккаунта.
ROUTEDIAG-003: ограниченная RAM-сессия 30 минут, 512 строк/64000 символов, без записи
координат в обычную диагностику. Экспорт явно пользователем. Backup review: только
UI listener в существующем storage owner, persistent данные/ключи/адаптеры без изменений.
SOURCE/TEST и KX11 FIELD раздельны. До реального iPhone→магнитола опыта нельзя
объявлять замену хелпера или автоподхват доказанными. План и ограничения:
docs/ROUTE_HISTORY_DIAGNOSTIC_RU.md. Исходники и точное дерево публикуются до выдачи APK.

## 2026-10-13 — FIELD: список приложений и узкий диалог в 3.1.5

Пользователь прислал IMG_8787.mp4 и IMG_8789.jpeg: выбор приложений сбрасывается,
редактор карты остаётся узким. Acceptance прежних правок не пройден. Видео относится
к LauncherSettingsActivity.showApplicationsDialog, а не AllAppsSettingsActivity.
Старое сообщение о немедленном действии противоречит Savepoint: dismiss без accept
откатывает выбор. Точная причина способа закрытия по видео не доказана; переполнение
формы и недоступность footer должны быть исключены тестом и FIELD.

SOURCE: отдельный список без автоматических разделов и preview; явные «В общий
черновик»/«Отмена» и объяснение корневого сохранения. Ограничить высоту содержимого
диалогов, сохранив место кнопкам. При недостаточной фактической ширине редактора
разделы сверху, preview отдельным окном; параметры, ключи и отмена сохраняются.
Добавлены регрессии узкого редактора и dialog accept → root save. Проверка хранения:
85 owners без изменений. Android CI и повторный опыт на KX11 пока pending.
Не считать эти изменения установленными: выданный APK 3.1.5 их не содержит.

## 2026-10-13 — 3.1.6: отказ QNX должен быть объясним

FIELD дампа Natro-system-f641de68-7488-49d6-b649-d784f2f04c6a.zip: Android7/9,
QNX0/6, доступ su_0. Общий unavailable_or_not_attempted не объясняет причину.
SOURCE: qnx-diagnostics.txt хранит этап, путь, смещение, счётчики RX/TX, время,
последнюю bounded служебную строку, класс/причину исключения и suppressed deadline.
Android payload сохраняется при отказе QNX. Не пробовать другие диалекты/запуск
qconn/изменение firewall. Перенесена из прежнего Python reader нормализация пустых
строк и error linemode-or-echo-not-supported (лимит16), без изменения GET кадров.
Точная причина прежнего отказа неизвестна; её нельзя объявлять устранённой без FIELD.
Версия3.1.6/208021349, прежняя подпись, install-over3.1.5. Settings fixes включены.
Backup review и regressions добавлены. Требуются успешный CI и подпись точного
артефакта; аппаратное чтение QNX и проверка сохранения на KX11 остаются pending.

## 2026-10-13 — сверка QNX с исходными успешными логами пользователя

Проверен KX11-QNX-Deep-Evidence.zip от15.08.2026, SHA256
6464fe0b604ae53b3d16c377b6e2dbbb0684a1287369c9022dc9c577e7b7636b.
Все142 успешных download имеют payload с SHA256, совпавшим с sidecar.
Это реальные пользовательские данные, в отличие от PROVENANCE сентябрьского
macOS collector с physical_mac_kx11_execution=false. Нельзя приписывать физический
успех позднему скрипту только на основании совпадения исходников.
Попытка00450 подтверждает service file / open flags0 / stat / read(offset,count,type0)
для qcdisplaycfg.xml,38529 байт, SHA256
dcf30e51241bb57086c4f814bc8f7c17e96e91f90d19d796b68ae9acbd0a6b1e.

SOURCE3.1.6: свежий qconn stream на каждый из6 allowlisted файлов; отсутствие retry
при протокольной/транспортной ошибке,60с на файл и180с на весь dump, обычная консоль60с.
Остаётся дополнительное двойное чтение Natro, которого старый host download не
гарантирует: это проверка согласованности, не дистанционный SHA256. Физический успех
нынешнего collector не выводится из старого архива; причина отказа3.1.5 неизвестна.
TEST: production parser воспроизвёл записанные control headers с синтетическим
payload и отдельно с реальным38529-byte payload из приватного архива. В Git только
заголовки/хеши, закрытый firmware payload не публикуется. Проверены bounded noise,
отмена, allowlist, manifest failed/not-attempted, сохранение Android и готового QNX
payload при последующем отказе; общий QNX error содержит suppressed deadline.

## 2026-10-14 — выпуск 3.1.6 собран и подписан

Закрыт SOURCE/CI этап предыдущих записей: commit7c0fb5877c927024b324ff2373dd9ef67e762b11,
treea7f7e291182228591523a90c052799967ed57e89; CI38506959645/38506959513 success.
2135 Android tests/422 suites без ошибок/пропусков;245 tool/replay tests OK.
Подписанный APK SHA256d3a1f6f6a31503980efbc1c5206d7d4d39baabaee6d32d08dbfee55bb8c69e27,
прежний сертификат, v2/v3, code208021349=предыдущий+1,1516 payload entries неизменны.
APK сохранён для выдачи пользователю. Source/tests не закрывают FIELD:
проверка чтения QNX, UI и фактического сохранения на KX11 остаются OPEN.
Navigator patch совпал с3.1.5, новая переустановка Navigator/helper не требуется.
Подробный протокол:docs/releases/3.1.6/README_RU.md.


## 2026-10-14 — поправка пользователя: DIM и HUD составляют общий экран

USER: «В натро тоже дисплей такого размера… худ тоже составная часть этого экрана».
Учитывать общий Android display 1920×1080; область приборки 1920×720 и HUD ниже
не являются двумя независимыми полными дисплеями. SOURCE: InstrumentPanelConfig
по умолчанию выбирает displayId=2; HudViewportPolicy задаёт displayId/layerStack=2,
полный размер1920×1080 и HUD [0,720]–[728,910].
Перепроверенный исторический surfaceflinger.txt из ecarx-hud-dump.tar подтверждает
HWC display2/layerStack2 1920×1080 с HUD при y=720. Display Root#1 имеет layerStack2:
суффикс имени Root нельзя использовать как displayId. Прежний вывод в обсуждении
о несовпадении размеров Natro и QNX отозван; это не найденное преобразование изображения.
Размеры сами по себе не доказывают связь Android display2 с QNX display1 или владельца
крыльев. Исторический OverlayDisplay#2 находится на HWC display1/layerStack1 1920×720,
поэтому нельзя объявлять его слоем крыльев только по имени. FIELD отключения крыльев OPEN.


## 2026-10-14 — разбор libslog2parse и повторная проверка владельцев

SOURCE: добавлен офлайн inspect_kx11_slog2 для конкретного архивного ABI: header,
ring bounds, type0 text, raw type1/2, переход записи через конец кольца. TEST:
4 синтетических регрессии проходят. Настоящих slog2 payloads нет; тип1 не
декодирован, хронология не восстановлена, FIELD OPEN. Это не готовый live decoder.
Исторический OverlayDisplay#2 принадлежит другому stack; категоричный комментарий
HudSurfaceBridgeMain исправлен без изменения поведения. Multidisplay APK проверен
до пассажирского power API; HUD JNI зависит от libkx11_lib.so, которой нет в
проверенном июльском ZIP. Renderer/hide крыльев пока не установлен.
Подробности и адреса: docs/geely-kx11/research-2026-10-14-dim/SLOG2_FORMAT_RU.md.

Дополнение SOURCE/TEST: для type1 выделены format_template и отдельно encoded arguments;
подстановки значений ещё нет. Пятый синтетический тест проверяет это различие.


## 2026-10-14 — восстановлены libkx11_lib и qnxslogadapter

STATIC: августовский HU-Route ZIP проверен по отдельному SHA256 и CRC397 entries.
libkx11_lib.so — реальный ELF,285256байт, SHA778a86916dceb94f79b47c939539a13053f9f58dd4c7a5bff5f5a1df5a60138f.
Get_NAVI → JNI NAVIInfoBean → ARHUDFragment → RelativeLayout/rotation прослежен
как расчёт геометрии HUD; это не установленный слой крыльев.
qnxslogadapter содержит подтверждённые system calls umount/fsck/mount и SOME-IP
stop/start logging; не использовать этот export как пассивное чтение.
Недоступность /mnt/userdata/DLT может зависеть от передачи раздела между QNX
и Android; причина именно октябрьского отказа не установлена. FIELD OPEN.
Отчёт: docs/geely-kx11/research-2026-10-14-dim/HUD_NATIVE_AND_LOG_ADAPTER_RU.md.


## 2026-10-14 — WFD guest boundary и частота общего экрана

STATIC: QDI display1 по активному XML1920×1080@30Hz, единственное назначение
LA_GVM0x7815/port3/layer16/Z6. Screen ports в этом XML на display1 не направлены.
Размер/частота совпадают с Android display2; это не самостоятельное доказательство
междоменного route. graphics.conf использует свой display3 для1920×1080@30.
Свежий wfd_be разобран до HAB dispatcher и selected WFD wrappers; handler44/45
пустые, не возвращают composition. Не переносить capability прямого server API
на guest bridge. Get_ADAS_Obj/LD libkx11_lib также возвращают числовые данные.
Независимый renderer/hide крыльев OPEN; alpha layer16 не менять наугад.
Отчёт: docs/geely-kx11/research-2026-10-14-dim/GUEST_DISPLAY_BOUNDARY_RU.md.


## 2026-10-14 — безымянные Android слои и повторный тест I

ARCHIVE: в полном старом SF stack2 полноэкранные #11/#3 имеют родителей
ack48.monjarodev.mhud и plus.monjaro; ещё два слоя принадлежат MDrive.
Это не доказательство, что они рисуют крылья; суффиксы между snapshots не ID.
Повторно прочитан оригинал теста I: метка крыльев после восстановления,
поэтому DimMenu не исключён. STATIC: FullContainerView — контейнер media/call/
WeChat popups с full_pop_bg; custom onDraw у него нет. Пиксельного владельца
эта ветвь не устанавливает. См.HISTORICAL_LAYER_OWNERS_RU.md в research-2026-10-14-dim.
FIELD OPEN; нужен синхронный Android frame/физический DIM/полный composition.


## 2026-10-14 — расширение сборщика для проверки контейнера навигации

USER: доработать сборщик дампа. Уточнение пользователя: перезапуск магнитолы
выводит приборку из навигации в штатный режим. Прежнее утверждение о сохранении
крыльев при перезапуске отозвано; не использовать его как доказательство.
Независимая работа скорости/оборотов и гипотеза виртуального контейнера сами
по себе не устанавливают renderer крыльев.

SOURCE/TEST: добавлены before/after полные dumpsys SurfaceFlinger и window windows,
предел shell capture до 1 МиБ с явным статусом усечения; обычный console limit
остаётся 128 КиБ. QNX GET читает только существующие allowlisted slogger2-файлы:
динамические PID, до 12 файлов, 1 МиБ/файл, 8 МиБ суммарно, отдельное соединение
и deadline 60с. Сохраняются частичные данные, stat до/после и причины отказа;
это не атомарный снимок, совпадение stat не доказывает неизменность содержимого.
Для proc exefile/mappings сохранены offset/requested/received/SHA256/control reply
каждого блока, bounded trace до 2 МиБ. Смещения в дополнительных полях ответа
не интерпретируются без подтверждения протокола. Некорректные mappings остаются
read_content_invalid, первопричина НЕ исправлена и НЕ установлена.

Проверено локально: 12 host tests с production Java replay, включая большие
выводы, отказ доступа, изменяющийся slog2, размерный предел и сохранение prefix
при разрыве; backup inventory после review трёх изменённых owners, новых owners нет. Android build и FIELD нового
сборщика ещё не выполнены. Пиксельный владелец крыльев OPEN. Сборщик не вызывает
qnxslogadapter, mount/umount, запуск slogger, devctl или изменение автомобильных API.


## 2026-10-14 — сборка и публикация 3.1.10

USER: продолжить до готового APK; все исходники выкладывать в Git, описания
обновлять. Кандидат3.1.10/208021353, обновление поверх3.1.9 прежней подписью;
Navigator/Helper без изменений. Исходники и накопленные исследования публикуются
в build/qnx-graphics-3110. Android CI/подпись/install-over требуют результата
сборки; локальные проверки не заменяют FIELD.


## 18.10.2026 — FIELD двух сборов крыльев 3.3.1

Два ZIP CRC/40 manifest hashes PASS; builtin0..3 и восемь PNG корректны. Исправление принятия OEM screencap help exit1 подтверждено FIELD. visible: NaviMode3, normal:1, но разные boot IDs. В Android builtin2 (1920×1080) крыльев не видно; display2 имеет6 Client слоёв до/после обоих сборов. Полноэкранные безымянные слои принадлежат plus.monjaro; это не атрибуция пикселей крыльев. Нет синхронного физического фото/конечного QDI1 кадра, renderer/hide OPEN. Эти архивы не содержат am stack list отказа OFF; UNKNOWN и GATE-059/066 остаются OPEN. SOURCE/TEST/APK без изменений.

Подробности: [FIELD_331_WINGS_RU.md](docs/geely-kx11/research-2026-10-18-wings/FIELD_331_WINGS_RU.md).


## 18.10.2026 — 3.3.2 SOURCE / TEST / APK, публикация

Прямое подтверждение пользователя17:34МСК разрешает публикацию подготовленных исходников и подписанного APK в канал обновления. Первый CI39137261674 выявил ошибку scope в изменённом тесте; она исправлена без изменения production-кода. Полный CI39137621672 PASS:2189Android и266tool tests, inventory90owners/editor audit48 PASS. Source cbd0a5f97bbb9c2eadbcc3ce06fe02bf3331a088, tree8fefeec06934b5ab3244d9ed287eb694357285b2.

APK3.3.2/208021365 подписан прежним сертификатом; v2/v3/exactAPI28, zipalign16KiB, package/label/non-debug, code+1, 1517неизменённых payload entries проверены. SHA256 a7a81acc3b2ecd91b2e7484985cc4bc6b62a914b0f0e535428a29e1e0efa0aec. Navigator patch побайтно совпадает с3.3.1; WeChat compat payload также совпадает; Helper без изменений. Физический install-over не выполнялся. Публичная публикация выполняется отдельным workflow с проверкой exactsource/CI/signature/payload, скачиванием и побайтным сравнением всех7assets до stable/latest.

CLUSTER-023/024/026 и GATE-059/066: SOURCE/TEST/APK завершены; FIELD10циклов, отсутствие OEM-диалога, первый кадр, stockDIM и сохранение PID/HUD/ANCS/media OPEN. Независимое скрытие крыльев не реализовано; отсутствие аппаратного результата сохранено явно. Полного закрытия требований не заявлять. Подробности: docs/releases/3.3.2/README_RU.md и release-report.json.


## 18.10.2026 — выпуск3.3.2 и FIELD18:17; адресный разбор Sys2038

USER: «Переключение приборки вроде работает»;18:33продолжить поиск крыльев. Stable/latest3.3.2 опубликован, CI39137621672:2189Android/266tool PASS; publisher39138540611:all7assets readback PASS. SOURCE cbd0a5f97bbb9c2eadbcc3ce06fe02bf3331a088; APK a7a81acc3b2ecd91b2e7484985cc4bc6b62a914b0f0e535428a29e1e0efa0aec.

Новые visible18:14:49/normal18:16:05 ZIP в одной загрузке: CRC/40manifest hashes PASS,8PNG; тот же PID372/settings task16664, InstrumentPanelActivity16668 исчезает, NaviMode3→1, HUD сохраняется. CLUSTER-023/024/026 и GATE-059/066: первый положительный FIELD эпизод, полный10-cycle/ANCS/media/OEM-dialog gate OPEN.

Display2:7Client в visible и7Device в normal. Sys2038dimmenu в visible уже shown=false/isVisible=false/VisibleRegion empty; при normal возвращается то же окно. STATIC DimMenu SHA214193adbfd1f6ee9033c455b4f8f373fdfee95d89a12b3522f445a4ce647820:MainViewModel.initPresentation→FullMapPresentation(type2038,displays[2]); FullMapFragment.onNavModeChanged показывает свой контейнер только при3, состав — lanes/popups/volume/navigation. Именно Sys2038не участвует в captured visible composition; весь пакет/команды не исключены. Appops suppression согласуется с существующим white-bar кодом, но actual appops trace отсутствует. Client/Device не причина по одному совпадению. Крылья отсутствуют в Android PNG, физический/QDI1 boundary не подтверждён. CLUSTER_WINGS OPEN. Подробности: [docs/geely-kx11/research-2026-10-18-wings/FIELD_332_WINGS_RU.md](docs/geely-kx11/research-2026-10-18-wings/FIELD_332_WINGS_RU.md). Сырые пользовательские данные/декомпиляция не публикуются.

## 18.10.2026 — продолжение от запуска навигационного приложения

USER: проследить цепочку от публикации навигационного приложения, используя разобранный механизм вывода/скрытия приборки. STATIC/SOURCE: запрос switchNaviMode(3), затем wake предшествуют запуску собственной Activity на display2. В архивном SDK opcode14 передаёт data1 для3/4 и data2 для1/2; отдельное управление крыльями не найдено. getNaviMode читает Settings.Global, поэтому прежний readback уточняется как software-state, не ACK физического DIM. Callback7/data0 означает запрет полноэкранной карты, не подтверждение успеха. Положительный FIELD3.3.2 сохраняется отдельно; gates не ослаблены.

Граница поиска — реальный получатель opcode14 за ранее установленным ttydim→ttyHS2, а не Android intent. QNX writeback создаёт/регистрирует буферы и меняет состояние при commit; безопасным финальным снимком QDI1 не признан. Новых автомобильных команд, runtime-правок или APK нет. TEST: статический разбор и сверка исходников; FIELD renderer/независимое скрытие CLUSTER_WINGS OPEN. Хеши, offsets и ограничения: [NAV_LAUNCH_CHAIN_RU.md](docs/geely-kx11/research-2026-10-18-wings/NAV_LAUNCH_CHAIN_RU.md).

## 18.10.2026 после20:03МСК — уточнение положительного ответа DIM

USER: продолжать поиск. STATIC: у opcode7 есть второй потребитель NaviInteraction: data1 при локальном mode3/4 вызывает action35/36 (разрешение полной/AR карты), data2 вызывает action33 (выход). Прежнее описание отказа относилось только к DimMenuInteraction; обобщать его на весь SDK неверно. Публикация updateExtensionInfo рассылает локальные callbacks и opcode8/data1, отдельно от запроса opcode14. Прослежены DimRepository→MainViewModel→FullMapFragment/MainActivity; отдельный флаг физических крыльев не найден. Связь ttyHS2→QUP4 уже доказана14.10, новый поиск boot log её лишь подтверждает. Получатель/renderer/hide OPEN; runtime/APK без изменений. Подробности и SHA: [NAV_LAUNCH_CHAIN_RU.md](docs/geely-kx11/research-2026-10-18-wings/NAV_LAUNCH_CHAIN_RU.md).

## 18.10.2026 после20:08МСК — FULL/AR: граница поддержки

USER: продолжать исследование. STATIC: в четырёх DEX XSFOpenAPIService/EcarxMultidisplayService/AdaptApiTestApp не найдены прямые целевые navigation callback references; native/reflection не исключены. Штатное меню DimMenu переключает1/3; наличие SDK4 не доказывает доступный AR renderer. Текущая Natro запускает панель без прямой регистрации action35/36. Историческое ограничение восстановлено явно: SettingsObserver(fullMap) тоже порождает callback7, поэтому нужен HAL trace для атрибуции физического RX. AR как обход крыльев не подтверждён, runtime/APK/FIELD без изменений. Источники/SHA и пределы: [NAV_LAUNCH_CHAIN_RU.md](docs/geely-kx11/research-2026-10-18-wings/NAV_LAUNCH_CHAIN_RU.md).

## 18.10.2026 после20:11МСК — идентификация внешнего DIM остаётся OPEN

USER: идентифицировать получатель. Проверены config/version-файлы и диагностические part-number symbols в имеющемся полном архиве. KX11_HIGH — конфигурация; ER/ES20.24.10.24031 из QNX не доказаны как версия внешнего DIM. Одиннадцать part-number объектов UDS находятся в .bss, сохранённых идентификаторов не дают. Адресный logcat-поиск дал только Android/DimMenu версии. Производитель/HW/SW внешнего контроллера не установлены; требуется существующий паспорт именно DIM или маркировка, не новый полный HU dump. Никаких запросов/записей автомобилю и APK. SHA/ограничения: [NAV_LAUNCH_CHAIN_RU.md](docs/geely-kx11/research-2026-10-18-wings/NAV_LAUNCH_CHAIN_RU.md).

## 18.10.2026 — поиск внешнего DIM в интернете

USER: «Нет, у меня этого нет. Ищи в интернете»: диагностического паспорта/фото нет, продолжить публичный поиск без требования нового полного дампа. SOURCE: схема Geely разделяет DIM/DIS; корпоративный материал Continental связывает отдельный контроллер приборки/HUD с Xingyue L2021. Точная ревизия/firmware/nav receiver и независимое скрытие крыльев OPEN. [Отчёт](docs/geely-kx11/research-2026-10-18-wings/WEB_DIM_IDENTITY_RU.md); runtime/APK/FIELD без изменений.


## 18.10.2026 — непрерывная пассивная запись DIM

Продолжение согласованного разбора крыльев: явные запуск/остановка, сохранение
полученных байтов до перезагрузки, выгрузка после обрыва, без новых DIM-команд
и автоматического повтора. SOURCE реализован; portable TEST описаны в
[протоколе](docs/geely-kx11/research-2026-10-18-wings/DIM_UART_RECORDING_RU.md).
Лимиты20мин/64МиБ/3сессии; удаление исходных записей только явно.
APK не собран, локальный Android build BLOCKED отсутствием toolchain/сети;
CI и FIELD OPEN. CLUSTER_WINGS и существующие GATE-059/066 не закрыты.

Публикация SOURCE334a5b130f66cc501173db1664fe88135a2167fd заблокирована
автоматической проверкой git push: разрешение на внешнюю публикацию кода
и vehicle-research документации не признано. Обход не выполнялся.
Удалённый source/CI не подтверждены; требуется явное разрешение пользователя
на отправку проверенного набора в AGKulikov/Status. Сырые журналы, APK прошивки
и декомпиляция в набор не включены. Локальные изменения сохранены.

Итог LOCAL TEST: 21/21 unittest PASS (dim_uart_recording, adb_service_replay,
system_file_dump, backup_inventory), 57.243с. Inventory92owners PASS;
git diff --check PASS. Это не Android compilation/APK/FIELD.

18.10.2026 22:38МСК: пользователь явно разрешил отправку кода и отчёта
в AGKulikov/Status для CI. Прежняя блокировка разрешения superseded этим
подтверждением; фактическая публикация и результат CI проверяются отдельно.


## 19.10.2026 — исправление CI записи DIM

USER: «Ну так делай» после отказа CI39159904559. Опубликованный SOURCE
6dbebf000ba04f082109e7ac168f66297222b08e с tree529437ad7ebc69d5cbd6cba8154391081c0ba401
прошёл компиляцию и portable stage; Android suite2189/6failed. Все6 failures
NatroUpdaterAndroid9Test требуют отсутствовавший NATRO_UPDATER_FIXTURE_APK.
В verify-dim-uart перенесён существующий release-workflow шаг: скачать
Natro-3.2.5-signed.apk из natro-v3.2.5, проверить SHA256
d3fed86ca73c76d1ff10eb3a89a22a731abc50df33ab1782e0986aa164a2daf6,
передать путь через GITHUB_ENV. Тесты не отключены и их проверки не ослаблены.
Изменена настройка CI, не код автомобиля/хранения и не defaults.
Повторный CI ожидается. APK не выпускался; FIELD/CLUSTER_WINGS OPEN.


Итог повторного CI от19.10.2026: SOURCE4c03ab7f84d53a68bae85133d21d9b77316a3fe5,
tree9616bbb90aa19a384f4fce1013989decdf039fca, run39196246165 — completed/success.
Контрольный APK скачан, SHA проверен; inventory92owners и23portable tests PASS.
Полный testGeelyDebugUnitTest: BUILD SUCCESSFUL in3m17s; ранее упавшие тесты
не исключались. Протокол: https://github.com/AGKulikov/Status/actions/runs/39196246165 .
Отказ предыдущего CI устранён. Это проверка Android исходников/тестов, не новый
подписанный установочный APK и не FIELD исправления крыльев. APK/FIELD OPEN.


## 19.10.2026 06:52МСК — выпуск Natro3.3.3

USER: «Так выпускай обновленный апк!!!». Выпустить запись DIM с прежней подписью,
пакетом ru.natro.statuswidget, version3.3.3/code208021366 (+1 к3.3.2).
SOURCE включает проверенный регистратор и явную defaults-совместимость335…365→366.
Предыдущий CI39196246165 PASS проверял3.3.2 identity, не этот release candidate.
Нужен полный новый CI/точный APK/signature/install-over metadata/публикация stable.
[Состав](docs/releases/3.3.3/README_RU.md). Крылья/аппаратные gates остаются OPEN.


## 19.10.2026 — APK3.3.3 подписан и проверен

SOURCEd56b438bb79137146d264c406c7102bad69b9941, tree18cd793ded29c2e3da19bb4fafa7b3e721bf78aa;
CI39196882806 PASS:2190Android/268tool,92owners. Прежний резерв подписи найден
и проверен самостоятельно, key/cert совпали; секреты не публикуются.
APK3.3.3/208021366 SHA9f66efaeb9567c7cb969ea47d5aef9049569af2887dd67b0526424d57ecc1eec;
v2/v3/exactAPI28/zipalign16KiB/identity/+1/1517payload entries PASS.
Navigator patch совпадает с3.3.2, Helper не изменён. Signed APK сохранён для выдачи.
[Протокол](docs/releases/3.3.3/README_RU.md). Stable publisher/readback пока OPEN,
FIELD установки и записи на KX11 OPEN; крылья не объявляются исправленными.


## 2026-10-19 — выпуск Natro 3.3.3 завершён

По явному запросу пользователя опубликован stable/latest `natro-v3.3.3`, code208021366.
SOURCE d56b438bb79137146d264c406c7102bad69b9941; TEST CI39196882806 PASS:2190 Android/268 tool.
APK SHA256 9f66efaeb9567c7cb969ea47d5aef9049569af2887dd67b0526424d57ecc1eec; прежний signer/API28/exact payload проверены.
PUBLISH CI39197643251 PASS: все 7 assets прочитаны обратно и побайтно сверены до stable публикации; releases/latest и тег повторно проверены.
Подписанный APK сохранён и готов к выдаче. Navigator/Helper без изменений.
FIELD: установка на автомобиле, запись через обрыв/перезагрузку и независимое скрытие крыльев остаются OPEN. Выпуск добавляет диагностическую запись, не исправление hide.


## 20.10.2026 — 3.3.4, устранение непрозрачной выгрузки DIM

USER: после3.3.3 нажатие выгрузки не показывает результата; фото подтверждают
остановленную запись. Требование20.10 «Ну так делай срочно»: исправить и выпустить3.3.4.
FIELD19.10: TXT976225753111328503 и ZIP4988941289215087373 не содержат событий
DIM-export; общий ZIP имеет9файлов, без uart.log/session.txt/terminal.txt.
Это не доказывает отсутствие записей в приватном каталоге приложения.
SOURCE: убрать автоматическое разделение диагностики по вкладкам, показать
прогресс/готовность/ошибку, дать явную копию ZIP в Download/Natro, логировать
start/create/finish/export/share/save. Не выдавать сбой подключения за успешную
запись. Нормализовать доверенный Android app-data path, сохранив запрет ссылок
внутри сессий. Формат3.3.3 и исходные записи сохранить; не менять автомобильные команды.
TEST: replay через ссылку на app-data root; прежние quota/cancel/symlink/export
проверки; Android API28 и release CI. APK: version3.3.4/code208021367, прежняя
подпись/install-over; публикация после проверок. FIELD: реальная выгрузка OPEN.
Причина конкретного отказа пока UNKNOWN; UI/logging defects подтверждены SOURCE.

LOCAL TEST: 18 tests PASS; inventory92owners PASS; полный Android CI/APK/FIELD OPEN.


20.10.2026 — APK3.3.4 подготовлен: SOURCE12ddfb63f068bfd6934d5906dd66a975ed4212e2;
CI39437320944 PASS:2191 Android/268 tool,92owners. SHA256ac7293233836540f472e8bac350a892edc9f50700d895d74d9f448d35cef6219.
Прежний сертификат, v2/v3, exactAPI28, zipalign16KiB, identity/+1/1517payload entries PASS.
Navigator DEX совпал с3.3.3; Helper unchanged. Stable publisher/readback pending; FIELD OPEN.


20.10.2026 — выпуск3.3.4 завершён. Publisher CI39438958977 completed/success;
все7assets прочитаны обратно и побайтно сверены до публикации stable/latest.
Повторная проверка releases/latest: natro-v3.3.4, draft=false,7assets, SHA256APK
ac7293233836540f472e8bac350a892edc9f50700d895d74d9f448d35cef6219.
APK передан пользователю. SOURCE/TEST/APK/PUBLISH PASS; FIELD выгрузки на KX11 OPEN.

## 20.10.2026 — CLUSTER_WINGS: сопоставление записи UART19.10

USER: продолжить сопоставление и разбор. Пассивная UART-запись19.10 (Natro3.3.3, KX11 Android9 build20.24.10.23024.41151/539) содержит три выхода/входа: TX14/data2 + TX8/data0 → RX7/data2 через357–365мс; TX14/data1 + TX8/data1 → RX7/data1 через280–304мс. Все6 TX14 и6 TX8 имеют отдельный RX type3 ACK. После каждого выхода TX1/data1 иTX19/data1, затемRX20/data1: соответствует ранее статически разобранным IHU-ready и обоям; значение обоев неизменно. По recvData восстановлены111 RX с верным CRC32, также111 TX с верным CRC32. test-data показывает110RX: RX20 в08:06:22.108 есть в recvData, отсутствие дублирующей строки не является потерей кадра. Нет синхронного видео/идентификатора вызывающего процесса/кода внешнего renderer; независимый hide OPEN.

SOURCE/TEST: анализ и CRC; runtime без изменений. APK: без нового APK. FIELD: пассивный обмен подтверждён, независимый hide OPEN. [Подробный отчёт](docs/geely-kx11/research-2026-10-18-wings/UART_FIELD_2026_10_19_RU.md).

## 23.10.2026 — BASE-MEDIAKEY / MEDIA_LATENCY / GATE-079

USER: после старта кнопки работают, затем перестают; продолжить разбор найденного
XSF APK и исправление. FIELD21.10:8 forwarded /26 stale records, age26.9–30.2s.
STATIC XSF создаёт uptime KeyEvent перед sendBroadcast. Нагрузка светофоров
растёт до315–351/20s; связь с задержкой пока гипотеза. SOURCE: динамический NEDIA
приём на выделенном потоке с общей identity дедупликацией; ingress action/thread;
timestamp-only traffic уведомления до1Hz при немедленных содержательных изменениях.
TTL750ms сохранён. Формат данных/настройки/подпись не меняются.
TEST:6 portable tests PASS; backup inventory92owners PASS, git diff check PASS.
Android integration/полная компиляция OPEN; APK не выпущен, FIELD3×30min OPEN.
Источник/границы/следующий сбор: docs/geely-kx11/MEDIA_DELIVERY_2026_10_23_RU.md.

23.10 SOURCE publication verified:5e0c73e0b45dba6d43f5cae108fd188598b00613,
fix/media-broadcast-20261023; tree совпадает с локальным2b49135e.
TEST CI39903305810 SUCCESS:testGeelyDebugUnitTest/65tasks,6 portable replays,
inventory92owners. Android compile gate закрыт; runtime integration/APK/FIELD OPEN.

## 23.10.2026 — выпуск3.3.5 разрешён

USER: «собирай апк и публикуй в ветке обновлений». Version3.3.5/code208021368,
прежняя подпись/install-over3.3.4, verified source/test/candidate/payload;
публикация stable/latest с readback каждого asset. Defaults335…367→368:
ключи/defaults прежние, миграция сохраняет effective/explicit/unknown.
Navigator/Helper без функциональных изменений. SOURCE готов; release TEST/APK/
PUBLISH в процессе. FIELD устранения задержки и3×30min GATE-079 OPEN.


## 23.10.2026 — 3.3.5: проверенный APK, публикация выполняется

USER: «Ну так продолжай работу» после сообщения о готовом неподписанном кандидате.
Продолжена ранее разрешённая подпись и публикация в канале обновлений. SOURCE
ed846b2b7f6514a2b6a1a9392d5769eeb2efe686, tree 0b11b8520a668679005e951b71e86185493b2710.
CI 39904116513 SUCCESS: 2192 Android-теста / 429 XML suites и 269 tool/replay tests,
failures/errors/skipped 0; settings 48/253/3012 и inventory 92 owners PASS.
Повторно локально 8 handoff/update/media-policy tests PASS.

APK 3.3.5 / 208021368, SHA-256
cbd4bf5fa474bbf0c13d5c3d12ea56d9030d777ab3d5dd3a4bc8b0f716510768.
Прежний ключ восстановлен из существующего приватного резерва по REL-015;
новый ключ не создавался, секреты не публикуются, временные копии удалены.
Один signer, v2/v3, точный API 28, identity/non-debug/zipalign 16 KiB,
версия +1 к реальному APK 3.3.4 и все 1517 payload entries проверены.
Defaults 335…367 → 368 покрыты CI, физический install-over не заявляется.
Navigator classes19.dex побайтно равен кандидату 3.3.4; Helper прежний.
Дополнительная установка Navigator для этого обновления не требуется.

SOURCE/TEST/APK PASS в указанном объёме; PUBLISH выполняется через прежний
signature-only handoff, draft и readback всех 7 assets перед stable/latest.
FIELD BASE-MEDIAKEY / MEDIA_LATENCY / GATE-079 (3 × 30 минут), фактическое
устранение задержки, сохранение настроек на KX11 и независимый hide крыльев OPEN.
Исторические результаты выше сохранены. [Матрица и отчёт](docs/releases/3.3.5/README_RU.md).


## 24.10.2026 — MEDIA-GESTURES-336: назначения медиакнопок

USER: «Ну давай, делаю такую же логику как и у других кнопок». Разрешена
реализация 1×/2×/3×/длинного для previous/play-pause/next с общим каталогом
действий. Прежний запрет жестов MEDIA в MUSIC-019/MUSIC-024 ЗАМЕНЁН только
для этой вкладки данным требованием; остальные ограничения сохраняются.
600мс для серии, 1000мс для удержания; предыдущий короткий не выполняется
во время второго удержания. Ненастроенные кнопки сохраняют прежний маршрут
без ожидания серии; обычное одиночное действие — default, явное «Без действия»
сохраняется отдельно. Работа после явного включения MEDIA и проверенного
отключения штатного действия; импорт backup не применяет системный патч.

SOURCE: общие ButtonGestureEngine/редактор/исполнители, физические XSF200085/
200087/200088 cookie0, обязательное подтверждение NEDIA для того же нажатия.
Готовая синтетическая пара85/87/88 не используется для измерения удержания.
События звонка/DIM/gallery без media-подтверждения не запускают назначения.
Защита от дублей, source750ms, ограниченные очереди/эпохи сохранены; изменение
настроек/маршрута, обрыв reader или устаревший ввод отменяют ожидание.
Изменение касается обработки мультимедиа, не команд управления движением.

TEST:10 новых portable replay +7 прежних media/physical checks PASS.
Android compile/полный CI/APK пока OPEN. Планируется3.3.6/code208021369,
прежний signer и install-over3.3.5; Helper/Navigator runtime не меняются.
FIELD OPEN: все три кнопки 1×/2×/3×/hold, нет короткого после long, независимые
кнопки, исходный режим без назначений, SRC Android/штатный, звонок/DIM/gallery,
Apply/Cancel/перезапуск/обновление/backup,3×30min по GATE-079/GATE-095.
1000мс — порог распознавателя, не обещание физической задержки: XSF может
подтвердить длинную media-команду позже (STATIC fallback LCFG1500мс).
[Источники, реализация и ограничения](docs/geely-kx11/MEDIA_GESTURES_2026_10_24_RU.md).


## 24.10.2026 — исправление номера нового выпуска

USER: «3.3.5 уже же есть». GitHub release421672927/natro-v3.3.5 опубликован
23.10.2026 09:44UTC, source ed846b2b7f6514a2b6a1a9392d5769eeb2efe686.
Первоначальный локальный план3.3.5 для жестов ошибочен и заменён3.3.6/code208021369.
База дополнена всей release/natro-3.3.5, прежний выпуск не перезаписывается.
Install-over и payload сравниваются с реально опубликованным APK3.3.5,
SHA cbd4bf5fa474bbf0c13d5c3d12ea56d9030d777ab3d5dd3a4bc8b0f716510768.


## 24.10.2026 — 3.3.6: SOURCE/TEST/APK проверены, FIELD OPEN

SOURCE `dd1a2b78fd86e6dadfffdfc1db2343ba42a987cf`, tree `22a7d0e908fc84af69698926066c15d7c65db623` опубликованы в
feature/media-gestures-20261024; удалённое дерево совпадает с локальным.
CI [40076243146](https://github.com/AGKulikov/Status/actions/runs/40076243146)
SUCCESS:2194 Android-теста /429 XML suites и279 tool/replay tests,
failures/errors/skipped0. Settings audit48/253/3017 иbackup inventory92 PASS.

APK3.3.6/code208021369,29821536bytes, SHA256 `8fb5419e039ba90b0377344e7c684d0178cec9db3ad4ff7352c45fffe0dd8372`.
Один прежний signer, v2/v3/точныйAPI28, package/label/non-debug/zipalign16KiB,
versionCode+1 против фактической3.3.5 и1517 неизменных CI payload entries PASS.
Navigator classes19.dex имеет прежний SHA710af1b6…; Helper не менялся.
Дополнительная установка Navigator/Helper для этого обновления не требуется.
Публичный signature-only handoff не содержит ключа/пароля. Публикация
stable/latest выполняется через draft/readback всех7assets; до её результата
PUBLISH OPEN. Физическая установка/сохранение данных иMEDIA-GESTURES-336,
GATE-079/095 остаются FIELD OPEN: ни повторяемость на руле, ни фактический
отклик под нагрузкой без аппаратной трассы не объявлены подтверждёнными.

[Отчёт выпуска](docs/releases/3.3.6/README_RU.md).


## 24.10.2026 11:11 МСК — 3.3.6 опубликована

Stable/latest: release422602052, natro-v3.3.6, draft=false/prerelease=false.
Publisher40077041237/job120822527435 SUCCESS; tag указывает на source
`dd1a2b78fd86e6dadfffdfc1db2343ba42a987cf`. Все7assets скачаны и побайтно
сверены publisher; затем независимо скачаны по публичным ссылкам и проверены
по SHA256/размеру/SHA256SUMS. Манифест содержит3.3.6/code208021369 и SHA
`8fb5419e039ba90b0377344e7c684d0178cec9db3ad4ff7352c45fffe0dd8372`.
SOURCE/TEST/APK/PUBLISH PASS в указанном объёме. FIELD MEDIA-GESTURES-336,
GATE-079/095 и фактический install-over с сохранением настроек остаются OPEN.
Временные приватные копии комплекта подписи удалены; постоянный резерв сохранён.

[Машинное подтверждение](docs/releases/3.3.6/publication-verification.json).

## 24.10.2026 — доступность «Лайк / убрать лайк» для физической кнопки

USER спросил, есть ли функция лайк/убрать лайк для назначения на физическую
кнопку. SOURCE-проверка3.3.6: LauncherMediaController.like() уже переключает
heart rating соответствующего плеера либо вызывает его живое notification
Like action; экранная MediaPanelView использует этот метод. ButtonAction и
LauncherShortcutStore.Builtin пока не содержат Like, то есть через общий
редактор физических кнопок назначить его сейчас нельзя. Поддержка зависит
от MediaSession/notification action плеера. Это ответ о текущей доступности,
не утверждение добавленного назначения и не аппаратная проверка лайков.


## 24.10.2026 — готовые действия лайка и Алисы

USER разрешил добавить «Лайк / убрать лайк» и вызов Алисы именно в Навигаторе.
Добавлены стабильные builtin keys media_like/navigator_alice в общий каталог,
обработчики HOME и DriverPanelActionExecutor (включая физические назначения).
Лайк использует общий LauncherMediaController.like; неподдерживаемый плеер
даёт явное сообщение. Алиса: адресный ACTION_VIEW yandexnavi://ask_alice,
ru.yandex.yandexnavi; без mNavi и принудительной смены режима окна.
Новые builtin keys сохраняются прежним shortcut JSON, backup adapter прежний.
SOURCE candidate; Android TEST/APK/FIELD OPEN. Выпущенная3.3.6 не изменяется.


## 24.10.2026 — MEDIA-ACTIONS-337: сборка после Android проверки

USER: «Ну так продолжай». SOURCE c14edd9a254e5f7c76df1c9d74d8156c5b615409,
Android CI40079391509 SUCCESS, включая две новые проверки каталога/intent.
Готовится3.3.7/code208021370 с install-over фактической3.3.6, прежним signer.
Добавлена явная defaults migration335…369→370 и отдельная regression;
новых storage roots/defaults нет. Полный release CI/APK/PUBLISH OPEN.
FIELD: лайк/снятие лайка в реальном плеере и голосовой интерфейс Алисы OPEN.


## 24.10.2026 — MEDIA-ACTIONS-337: SOURCE/TEST/APK PASS

В «Действия Natro» добавлены «Лайк / убрать лайк» и «Алиса в Навигаторе».
Назначаются на физические кнопки/жесты, в меню водителя и HOME.
Лайк использует MediaSession/notification action выбранного плеера; поддержка
зависит от плеера. Алиса вызывается через yandexnavi://ask_alice адресно
в ru.yandex.yandexnavi без принудительных window extras.


Source cfcabac4dd2627943e7653076a0c1974a2f71a26; tree a4995218a6f4237ae5b09a4134874da0d10727c6.
CI40081126066 SUCCESS2197Android/279tool,0failures/errors/skips.
APK3.3.7/code208021370 подписан и проверен: прежний signer/v2/v3/exactAPI28,
zipalign16KiB, +1 против3.3.6 и1517 неизменных payload entries.
SHA25649bd6878eac273300194440f79aec7fba164cf77b6f3fa2c8afd16bdf871554a.
Navigator patch прежний, Helper не менялся. PUBLISH OPEN до readback.
FIELD лайк/Алиса/физические назначения и прежние MEDIA gates OPEN.
[Отчёт](docs/releases/3.3.7/README_RU.md).


## 24.10.2026 12:24 МСК — публикация3.3.7 завершена

Stable/latest natro-v3.3.7, release422633894. Publisher40081769491 SUCCESS:
все7assets скачаны и побайтно сверены перед публикацией. SOURCE/TEST/APK/PUBLISH
PASS в указанном объёме; FIELD лайк/Алиса/установка/медиакнопки OPEN.
Временные приватные копии ключа удалены.


## 24.10.2026 — ALICE-338: исправление вызова, сохранение окна

USER: Алиса в3.3.7 не работает. Требуется способ mNavi: работающий
Навигатор сохраняет фон/окно/экран; запуск допускается только если он не запущен.
STATIC mNavi2.0 SHA410d3464af2a1b6ea374e9818e6752f75ff79b837fdb2846e4a7652919180be3:
OverlayService.d декодирует T через g (Base64 dd.call_alice), setPackage,
sendBroadcast. Его foreground/retry ветки намеренно не воспроизводятся.
Natro использует адресный broadcast; полное shell ps подтверждает отсутствие
процесса перед launch. Неизвестное состояние не запускает Activity.
Очередь ограничена поколением и10s deadline; холодный запуск ждёт1500ms.
SOURCE candidate; TEST/APK OPEN. FIELD3.3.7 Alice FAILED по сообщению
пользователя; FIELD нового вызова и сохранения окна OPEN.


## 24.10.2026 — ALICE-338-R2 / MUSIC-ALICE-338

USER требует проверить приём intent нашим Навигатором; дополнительно если музыка
играла перед вызовом, возобновить её через2s после окончания Алисы.
ALICE-338 fixed1500ms и предположение наличия receiver ЗАМЕНЕНЫ этим уточнением:
в последнем APK3.1.4 receiver отсутствует, bare ask_alice требует text. Нужна
новая пара APK. Probe/ACK + штатный public BUTTON entry; состояние окна не меняется,
launch только после полного доказательства отсутствия процесса. STARTED/FINISHED
подтверждаются родным Alice router, ABORTED не считается окончанием.
Музыка снимается до cold launch; только исходный PLAYING token, PLAY через2000ms
после FINISHED, initial paused/ручное управление/другой playing player не запускают
старую музыку. Нет глобальных медиакнопок/запуска Activity плеера.
SOURCE candidate; новые receiver/protocol/music/lifecycle/defaults tests добавлены,
TEST/APK/PUBLISH OPEN. FIELD исходного отказа3.3.7 FAILED; новые FIELD gates OPEN.
[Источники, SHA, ограничения и приёмка](docs/geely-kx11/ALICE_2026_10_24_RU.md).


## 24.10.2026 — BOOT-338: журнал3.3.7 и восстановление после неудачного запуска

USER прислал архив4383534399580358213 и сообщил: музыка/Навигатор не стартуют
при загрузке. FIELD отказ принят. [Разбор с SHA/временами](docs/geely-kx11/BOOT_2026_10_24_RU.md):
команды отправлены, Navigator ANR/killed31s, music browser unavailable и24ожидания
без повторного receiver. Не считать своевременный dispatch успешным запуском.
SOURCE: точный service discovery + bounded receiver retries; HOME stop сохраняет
ограниченный recovery до возврата focus. Не менять фон/окно ради Алисы.
Старый PatternSyntaxException3.1.3 не относится к этому boot; причина ANR OPEN.
TEST: первый CI40093562045 остановлен компилятором из-за опечатки в новом тестовом
планировщике (next.run→next.run.run), production скомпилирован; опечатка исправлена.
Полный повторный CI/APK/PUBLISH OPEN; новый FIELD gate OPEN.


## 24.10.2026 — BOOT-338 / ALICE-338: полный CI и уточнение причин

USER: «Нашел все причины?» Подтверждены dispatch→Navigator ANR/process kill и
music browser unavailable→ожидание без повторной receiver-команды. Первопричина
нативного ANR не установлена: стек отсутствует; не заявлять её устранённой.
CI40094274695:2222 Android tests,5failed. Один реальный дефект — allowlist
backup migration не включал source370; исправлен. Четыре старых source-contract
assertions зависели от перенесённого service literal/имени SERVICE и старого
one-shot требования, заменённого BOOT-338. Обновлены на resolver + bounded policy,
сохранены запреты player UI/global dispatch/прямого startService. Новые runtime
resolver/protocol/music tests прошли в этом CI; полный TEST/APK/PUBLISH ещё OPEN.

MUSIC-ALICE-338 review: закрыто окно отмены между invoke и созданием продолжения:
поколение ручного transport фиксируется до async capture/проверки процесса и
повторно проверяется непосредственно перед PLAY. Ручная пауза в этот период
теперь также запрещает поздний возврат музыки. Только RAM, новый regression.

CI40096031603: Android2222/0failed, release build и Navigator DEX PASS;
tool suite279 остановлена одним compile error в standalone ManualReplay:
fixture не содержала новый NavigatorAliceAction adapter. Добавлен узкий fake с
проверкой немедленной отмены продолжения; прежние no-I/O/manual-generation
assertions сохранены. Локальный targeted replay PASS2. Новый полный CI требуется.


## 24.10.2026 — 3.3.8: SOURCE/TEST/APK PASS, FIELD OPEN

Source 52069153bee7afd9447a88ef6a5ab803bf7fcfe8, tree e9693676836ae6e88dd62c4c5ef8ac460f62618e; CI40096694911/job120880395196 SUCCESS.
2223 Android tests/436XML suites,279tool и108Java cases,0failures/errors/skips.
Settings48/253/3017 иbackup92 PASS. Natro3.3.8/code208021371: прежний signer,
v2/v3/exactAPI28/zipalign16KiB,+1 против3.3.7,1517CI payload entries unchanged.
SHA256 ee7294017a970ed9eb640a87fc1c46bd9a34a4376f5fa5954de4ec656f482d95.
Нужен новый парный Navigator SHA25647484bb4a1fff020d1426638ea8c65e19bb828b544c7f78910e3787521e5c5cd;
только CI classes19.dex (SHA3644ab9af503975b6d129f6a924634ae532ec3f4585eec0dc96fe94644a967f6) заменён,17226payload unchanged.
Прежний Navigator3.1.4 совпадает с закреплённым baseline за пределами classes19.
Оба APK подписаны и проверены, приватные копии ключа удалены. Helper прежний.
ALICE-338-R2/MUSIC-ALICE-338/BOOT-338 SOURCE/TEST/APK PASS в объёме
[матрицы](docs/releases/3.3.8/README_RU.md); PUBLISH OPEN до7asset readback.
FIELD фона/голоса/окна/finish+2s/boot/install-over OPEN; native ANR причина OPEN.

## 24.10.2026 16:22 МСК — 3.3.8 PUBLISH PASS

Stable/latest natro-v3.3.8, release422746080. Publisher40097813509/job120883640002
SUCCESS: источник52069153bee7afd9447a88ef6a5ab803bf7fcfe8, точный CI40096694911,
7assets downloaded/byte-compared before publication. Обе APK сохранены для передачи,
Navigator приватно, прежний Helper. [Протокол](docs/releases/3.3.8/publication-verification.json).
SOURCE/TEST/APK/PUBLISH PASS в матрице3.3.8; FIELD голоса/фона/окна/finish+2s,
cold boot/install-over остаётся OPEN. Причина native ANR не установлена.


## 25.10.2026 — ALICE-339: FIELD3.3.8 FAILED, исправить IPC

USER: «Ну так исправляй». Видео/ZIP подтверждают три process_died через
656/1647/1072ms после вызова; карта исчезает, нет ACK. Точного exception нет.
SOURCE: anonymous ResultReceiver заменён framework proxy через Parcel/CREATOR;
весь receiver decode защищён от malformed extras. Вызов native BUTTON/фон/окно
и launch-only-if-absent сохранены; playing-before и FINISHED+2000ms прежние.
Новые API28 foreign-loader/обратный callback/malformed regressions и migration
335…371→372. Готовится3.3.9/code208021372; stable подпись/install-over обязательны.
TEST/APK/PUBLISH OPEN; FIELD3.3.8 FAILED, новая FIELD OPEN. BOOT-338 не закрыт:
новые boot music waits сняты до обновления до3.3.8. Исторические gates сохранены.
[Источники/разбор/пределы](docs/geely-kx11/ALICE_2026_10_25_RU.md).

ALICE-339 TEST: CI40169664446:2228/1failed. Обнаружен обход Binder в стандартном
Robolectric ShadowResultReceiver; test использует реальную Android реализацию,
не снимает assertions. Повторный CI/APK/FIELD OPEN.


## 25.10.2026 — ALICE-339: SOURCE/TEST/APK PASS

Source 7a10536ae572f425d82d29bca37d9e3478998ffa, tree 4f9f053ca280c42492fab771c8708509a6b593b9; CI40171265473 SUCCESS:
2228Android/279tool/108Java,0failures/errors/skips,settings48/253/3017,backup92.
Воспроизведён отказ прежнего subclass и проверен новый framework proxy/реальный
Binder callback. Две промежуточные ошибки тестовой среды разобраны в отчёте.
Natro3.3.9/code208021372 SHA dcddcaedec1b3e9bd9be8c2f0e8f0d3b4a528f9c84026d8f7b3f66a8a29ac1cd;
Navigator pair3.3.9 SHA 52736b41714bba696cd54442804816741e2834b57a0d880702560667106a89dc, толькоclasses19.dex,
17226прочих payload entries unchanged. Stable signer/v2/v3/exactAPI28/zipalign,
+1 и1517CI payload entries PASS. Helper прежний, временные ключи удалены.
ALICE-339/ALICE-338-R2/MUSIC-ALICE-338 SOURCE/TEST/APK PASS в объёме матрицы;
PUBLISH OPEN до readback; FIELD новой пары OPEN, прежний3.3.8 FAILED.
BOOT-338 FIELD OPEN: music waits до apk_verified3.3.8, не новая cold boot проверка.
[Матрица выпуска](docs/releases/3.3.9/README_RU.md).


## 25.10.2026 10:11 МСК — 3.3.9 PUBLISH PASS

Stable/latest natro-v3.3.9, release423206375. Publisher40171787487/
job121103962418 SUCCESS; все7assets скачаны и побайтно сверены до публикации.
Tag/source7a10536ae572f425d82d29bca37d9e3478998ffa; CI40171265473 PASS.
Оба подписанных APK сохранены для передачи, Navigator приватно; Helper прежний.
SOURCE/TEST/APK/PUBLISH PASS в указанном объёме. FIELD новой пары OPEN;
прежний отказ3.3.8 сохранён. Временные приватные копии ключей удалены.

## 06.11.2026 — публикация3.4.0

USER: «Выкладывай». Разрешена публикация уже проверенного APK3.4.0
в stable/latest, exact CI42271336453 и SHA b11462f99824478df39b486b46f4932dd300492cbb04f112b0bd05dcd8a6afce.
Draft/readback всех7assets обязателен; FIELD остаётся OPEN.


## 06.11.2026 — ALICE-VOICE-END-340: окончание разговора раньше закрытия UI

USER: Natro поздно распознаёт окончание Алисы, окно ещё остаётся после разговора.
Предыдущая эквивалентность router0=конец разговора (ALICE-338-R2/MUSIC-ALICE-338)
ЗАМЕНЕНА этим уточнением; прежние требования+2s/тот же плеер/фон/окно сохраняются.
STATIC: в Navigator3.3.9 IO listener отправляет native FINISHED при переходе IDLE,
а cloud2 отдельно откладывает закрытие UI на20s или7s. NoSpeech также FINISHED;
ошибки/повторная активность требуют отдельной обработки, TTS complete не равен
окончанию разговора. Quark/runtime backend остаётся OPEN.
SOURCE нового адаптера/TEST/APK/FIELD OPEN, исправление не выпущено.
[Доказательства, SHA и дальнейшие проверки](docs/geely-kx11/ALICE_2026_11_06_RU.md).

## 06.11.2026 — ALICE-VOICE-END-341: единая сессия независимо от источника запуска

USER: исправлять; возвращать музыку через2s и при штатной кнопке Навигатора,
и при голосовом вызове. Отслеживать сам голосовой модуль, не перечисление триггеров.
Заменяет ограничение MUSIC-ALICE-338 только нашими вызовами. Загрузка модуля
не означает активный разговор: ожидание wake-word может быть постоянным.
SOURCE candidate3.4.1/code208021374: native engine-idle stream для AliceKit/Quark,
снимок PLAYING до нативного requestAudioFocus, отмена/перезапуск2s при активности,
lease heartbeat против смерти Навигатора, прежние exact-session/manual guards.
Для глобального pre-focus hook требуются точечные изменения classes11.dex и
classes15.dex сверх classes19.dex на pinned Navigator3.3.9. Это замена прежнего
ограничения bridge-only для данной пары, а не разрешение иных изменений: manifest,
resources, native libs и все прочие payload entries должны остаться побайтно прежними.
Правки делаются воспроизводимым собственным Dexlib2-патчером; proprietary baseline
и декомпиляция не публикуются. SHA и отчёт структуры обязательны перед APK.
Native pre-focus handoff ограничен300ms; при недоступном/опоздавшем снимке Алиса
продолжает штатно без автоматического PLAY. TEST/APK/FIELD пока OPEN.


## 07.11.2026 — ALICE-VOICE-END-341 повторные сеансы / BOOT-338

USER: 3.4.1 возобновила музыку только один раз; повторял разные способы вызова,
музыка перед каждым вызовом играла. FIELD повторных сеансов FAILED; прежние
SOURCE/TEST не являются аппаратной приёмкой. Поручено исправить и сделать
мод переданной Яндекс Музыки для устойчивого запуска после boot.
Диагностика7455511269533111895: SHA всех каналов PASS; 09:31:47 МСК Navigator
ANR/process_killed; 24попытки автомузыки за94304ms закончились
attempt_limit_WAITING_FOR_SESSION, process=not_running/browser=service_unavailable.
Точная причина ANR и связь с повторными сеансами не установлены.
Лог Alice шёл только в logcat, события отсутствуют в штатном архиве.
SOURCE candidate: новый pre-focus handshake вместо повторного использования
старого Monitor, перенос разрешения только незавершённого разговора;
истечение heartbeat освобождает launch guard; события coordinator в журнале.
TEST/APK/FIELD новых правок OPEN. Не менять подпись/настройки стабильных APK.
YM baseline SHA2567018cb5ba63248a3b33973d5a32d380b7dfaa287c9a416d072754f2670f47f81,
ru.yandex.music2026.10.2 #169gpr/code24026521/minSDK28. В fm7.invoke обнаружено
динамическое переключение MusicBrowserService/Media3LibraryService. Это STATIC,
не доказательство состояния компонентов установленной версии. Мод ещё OPEN.
[Исследование и следующие проверки](docs/geely-kx11/ALICE_MUSIC_2026_11_07_RU.md).


### 07.11.2026 — MUSIC-BOOT-MOD-342: отдельный bootstrap переданной Музыки
USER повторно поручил продолжить до готовности. Предыдущая отправка исходников
разрешена явно в этом диалоге. CI42348909773 SUCCESS для6b9b64a: целевые Alice
тесты/компиляция Navigator PASS; полный APK/FIELD OPEN.
SOURCE candidate: signature-authenticated ContentProvider внутри ru.yandex.music
запускает только собственный MediaBrowser, возвращает точный framework token Natro.
PLAY остаётся в guardedBrowserDispatch с прежними manual/boot permits. Нет UI
плеера/глобальных медиаклавиш/обхода подписок. Подписанный мод требует стабильной
подписи пары; сертификат исходного APKa4590f… отличается от Natro — install-over
исходного мода нельзя обещать. Самостоятельно удалять приложение/данные запрещено.
Native DEX/resources остаются прежними; добавляются classes7.dex, provider и
идентификатор мода в manifest. Бинарный XML diff проверен с независимым parser.
В FIELD установлен старый DebugMediaButtonReceiver; присланная база имеет новый
MusicMediaButtonReceiver. Переключение Media3 не объявляется причиной старого лога.
Новые TEST/APK/FIELD OPEN; native очередь/готовность и холодный старт требуют проверки.

### Продолжение 2026-11-07: кандидат 3.4.2

SOURCE: исправлена привязка Request.this в асинхронном callback Музыки; добавлена полная сборка 3.4.2 / 208021375. TEST: первый прогон нового bootstrap остановился на компиляции, исправление ожидает повторной CI. Проверки Alice ранее PASS. APK/FIELD: OPEN; публикация обновления допустима только после полного build/test/signing gate.

07.11 дополнение bootstrap: временный отказ bind до выдачи token повторяется через500ms только внутри исходного15s deadline. После token повтор запрещён. Целевой CI42350948501 прошёл21test; новый retry требует повторного CI. APK с предыдущим DEX не выдаётся как финальный.

## 07.11.2026 — 3.4.2 SOURCE/TEST/APK

SOURCE b2434a5804071cf21390c312bb0cf20e5861cec0 опубликован; полный CI42351315865 SUCCESS:2275Android/283tool,0fail/errors/skips; targeted42351315843:23tests. Три APK подписаны общим stable signer, exactAPI28/v2/v3/zipalign проверены. Natro+1 к3.4.1, payload точного CI сохранён; Navigator против3.4.1 меняет только classes19.dex. Music добавляет только provider/version в manifest и собственный DEX,4725native entries неизменны; original signer отличается, install-over исходного Music невозможно. Автоудаление не выполняется. FIELD повторных диалогов/finish+2s/холодной загрузки OPEN. Публикация Natro выполняется workflow release/natro-3.4.2 с readback; собственные исходники/отчёты опубликованы отдельно от проприетарных APK. [Протокол](docs/releases/3.4.2/README_RU.md).


## 07.11.2026 — BOOT-338 / ANR-343: восстановление и причина зависания
USER: «Исправляй все». Сохранять системную причину ANR и доступный стек сразу
при событии, с привязкой к процессу/времени и явным результатом чтения.
Подтверждённое завершение Навигатора снимает только30s ожидание восстановления;
прежние ограничения владения окном/ручного вмешательства сохраняются.
SOURCE candidate, TEST pending, APK/FIELD OPEN. Native root cause UNKNOWN.
[Исследование и пределы](docs/geely-kx11/NAVIGATOR_ANR_2026_11_07_RU.md).


## 07.11.2026 — продолжить до выпуска 3.4.3: BOOT-338 / ANR-343 / REL

USER: «Продолжай, жду» после проверки статуса CI. Выпуск и публикация продолжаются
в рамках ранее разрешённой работы. SOURCE a9bb7c0fcbe1866570024df419bf962af1cacf7b
опубликован, build42354372942 SUCCESS: 2279 Android tests, 0 fail/error/skip,
полный tool regression suite PASS. Дополнительно 7 host replay сценариев AnrEvidence
PASS: denied/missing/unavailable/disabled/matching/bounds/late report; это не FIELD.
APK3.4.3/code208021376 подписан stable signer: v2/v3, exactAPI28, zipalign,
label/package, +1 к3.4.2 и1517неизменных payload entries PASS. Ускорение запуска
требует включённого журнала/доступного lifecycle event; при выключенном остаётся
прежний guarded30s fallback. Native ANR root cause UNKNOWN, не объявлена устранённой.
Navigator3.4.2 повторно проверен: SHA2561e8e3ecaefcc3f205e06eff95d99bfca9a023bf7e9d41bbd7b60df472409f5bb,
classes19/native tools идентичны, повторная установка при уже установленной3.4.2
не требуется. Helper/Music без изменений. FIELD холодной загрузки/DropBox/установки
поверх данных OPEN. Публикация выполняется с readback всех7assets, исходники и
отчёты в release/natro-3.4.3. [Матрица и доказательства](docs/releases/3.4.3/README_RU.md).


### 07.11.2026 11:31:05 МСК — 3.4.3 stable/latest опубликована

REL publication PASS: release437441783/tag natro-v3.4.3, publisher42355757026/job128353392888 SUCCESS.
Все7публичных assets скачаны и проверены по SHA256/SHA256SUMS; APK и update manifest
совпадают с offline-проверенными. Ветка release/natro-3.4.3/85eab366 содержит исходники
и отчёты; APK source a9bb7c0. FIELD и native root cause остаются OPEN.
[Проверка публикации](docs/releases/3.4.3/publication-verification.json).


## 07.11.2026 — BOOT-338 / ANR-343 / MUSIC-BOOT-MOD-342: FIELD3.4.3 FAILED

USER: «Музыка и навигатор не запустились при холодном запуске». Архив1887387747792294962,
SHA256 f6a83c1f9e6c4094cb0922dbc5ae7e7747e8e6508ecc84eb010532dc45920e5a;
9каналов manifest PASS. Navigator main блокируется на open при загрузке Firebase
Crashlytics до Application.onCreate completion;40% iowait. Это место блокировки,
не доказанная причина задержек накопителя. ANR report получен: ANR-343 один FIELD
сценарий подтверждён. Автозапуск FIELD FAILED, нового исправления/APK нет.
Music prepare истёк15s, legacy browser flag блокирует повтор paired bootstrap;
STATIC цепочка подтверждена. Navigator recovery attempt2 отсутствует; HOME resumed
951ms, затем paused; точный gate неизвестен. Не снимать manual/foreground guards.
[Доказательства, ограничения, открытые проверки](docs/geely-kx11/BOOT_343_FIELD_2026_11_07_RU.md).


## 07.11.2026 — исправить все выявленные отказы холодной загрузки (3.4.4 candidate)
USER: «Исправляй все ошибки». BOOT-338/MUSIC-BOOT-MOD-342/ANR-343 сохраняются.
SOURCE: paired Music bootstrap отделён от legacy reservation; до3попыток,
45s общий request budget,15s подготовки после получения provider, без очереди
за зависшим IPC; исходные boot/manual/PLAY permits сохраняются. Navigator получает
fresh-evidence callback вместо ожидания следующего1s tick; ручная отмена,
focus/ABSENT/60s/2attempt guards остаются. Причины отмены/ожидания журналируются.
Firebase — компонент baseline Navigator; его удаление не выполнено и не объявлено
решением I/O. Native root cause по-прежнему OPEN. Проверка defaults migration
расширена до3.4.4 без новых настроек/изменений defaults.
TEST:8production host replay сценариев Music PASS; полный Android CI pending.
APK3.4.4/code208021377 pending, stable signer/install-over обязательны; FIELD OPEN.


### 07.11.2026 — 3.4.4 SOURCE/TEST/APK PASS

SOURCE dffc9dea7e4458dfaae96bbde09d5722af033a71/tree275fc1720efec82e17f5592cfd8ac87352690501;
CI42357581030/job128358946999 SUCCESS2281Android/285tool,0failure/error/skip.
8production Music host сценариев PASS. Signed APK3.4.4/code208021377,
29973088bytes,SHA2569dc7d907eb2a2a972de10f7ccb6fa08b2b059f2beafa3e7975f25f73c575577b;
stable signer/v2/v3/exactAPI28/zipalign/+1/1517payload entries PASS. Navigator3.4.2
patch/native hashes прежние, Music/Helper прежние. PUBLISH выполняется сreadback7assets.
BOOT-338/MUSIC-BOOT-MOD-342 FIELD OPEN: native I/O причина не объявляется исправленной.
[Протокол](docs/releases/3.4.4/README_RU.md). Временные приватные ключи удалены.


### 07.11.2026 12:07:46 МСК — 3.4.4 PUBLISH PASS

Release437459199/tag natro-v3.4.4 stable/latest; publisher42358341071/job128361211723 SUCCESS.
Все7assets прошли publisher readback и независимое скачивание/SHA256; публичный
APK побайтно совпадает с проверенным signed3.4.4. SOURCE/TEST/APK/PUBLISH PASS
в описанном объёме; FIELD холодного запуска и исходная причина I/O OPEN.
[Машинное подтверждение](docs/releases/3.4.4/publication-verification.json).


## 07.11.2026 — FIELD3.4.4: Navigator два запуска успешны, Music FAILED

USER дважды перезапустил магнитолу. Архив5451097757875713262: в обеих сессиях
3prepare accepted → remote_endpoint_timeout, token/PLAY отсутствуют. Повторы
работают; причина теперь локализована в выборе endpoint нашего Music provider,
но0 или несколько кандидатов журнал не различает. Нужен Music fix, не новый
таймаут Natro. Navigator успешен по USER, recovery отменён onUserInteraction;
успех не доказывает работу recovery. [Разбор](docs/geely-kx11/BOOT_344_FIELD_2026_11_07_RU.md).
SOURCE analysis, новый TEST/APK OPEN; MUSIC-BOOT-MOD-342 FIELD FAILED.


## 07.11.2026 — Music endpoint repair candidate
USER: «Исправляй». SOURCE candidate: own-UID explicit discovery двух известных
native endpoints с enabled override, дедупликация и последовательный fallback
внутри прежнего deadline. Старые callbacks/таймеры изолированы generation.
Не меняются component enabled/native queue/account/PLAY permits.
TEST/APK/FIELD pending; не считать выпуском или доказанным исправлением.

## 07.11.2026 — Music Natro 2: завершить упаковку после проверки CI

USER: «Новая сборка Яндекс музыки готова?» Продолжение ранее порученного исправления.
MUSIC-BOOT-MOD-342 SOURCE b04f768e55477934d786fdfbed475f553a3757c0,
tree d38dd5474d22c0d39960eef473bbfe0ec806d8dd; CI42359529024/job128364737506
SUCCESS: 25 целевых tests, failures/errors/skipped 0. Получен classes7.dex
SHA25632c6fe5a2523ae3feaa8770690a2118ee955051a1a1d72b448d9ff4f2635c3e6.
Готовится отдельный Yandex-Music-2026.10.2-Natro-2-signed.apk/code24026523
поверх Natro 1/code24026522; package, signer, provider/protocol и native payload
сохраняются. Изменения manifest независимо проверены aapt: только versionCode
и versionName относительно Natro 1. Повторная установка Natro/Навигатора не требуется.
Упаковщик дополнен pinned previous APK, полной сверкой payload и manifest;
REL-005…011/015 обязательны. APK/signature/install-over metadata до выполнения OPEN.
FIELD холодной загрузки остаётся OPEN; прежняя отрицательная приёмка не отменяется.
[Состав и матрица доказательств](docs/releases/music-natro-2/README_RU.md).

### 07.11.2026 — Music Natro 2: локальный APK PASS, публикация BLOCKED

Упаковщик commit7fd8bb36bab5f4dd17d7b8fec4bc5dcbafbf0206 использует точный DEX
успешного CI42359529024. Подписанный кандидат63564601bytes,
SHA256c2de4f60d5ef2d5019bf0bed57c4a6cf1e48ecae0ff0845c482ff4e2be9de812.
Stable signer/один подписант/v2/v3/exactAPI28/zipalign16KiB/code+1 PASS.
Native4725entries сохранены; manifest семантически меняет только версию против
Natro1; label/SDK/permissions/features/ABI также прежние. Реальная установка
и холодный старт НЕ выполнялись, FIELD OPEN. Natro3.4.4/Navigator3.4.2 подходят.
Автоматическая проверка отклонила push в публичный GitHub: текущий запрос
не принят как разрешение на публикацию. Remote release-ветка отсутствует;
обход/повторная отправка не выполнялись. Runtime-source опубликован ранее,
упаковщик и итоговые отчёты пока локальные. REL-007/009/010 publication gate
OPEN; проверочный APK не означает завершённый публичный выпуск.

## 07.11.2026 — Music Natro 2: публикация прямо разрешена

USER: «Разрешаю» в ответ на запрос опубликовать подготовленные изменения и отчёты
в публичный AGKulikov/Status. Прежний отказ сохранён как история. Публикуется
проверенное дерево упаковщика и отчётов; APK/ключи в Git не добавляются.
Runtime b04f768 и CI42359529024 прежние; FIELD холодного запуска OPEN.

### Music Natro 2 — PUBLISH PASS
Публикация разрешена и выполнена через GitHub connector. Remote branch
release/yandex-music-natro-2 указывает на6d4181f91c1a00c32e30a435632c298c3976ec3d,
tree1cd1cf4cb0eff5db068576b1575ccc5e6be2e466; ref считан обратно.
Собственный упаковщик/исходники/отчёты доступны, proprietary APK и ключи не добавлялись.
Прежний BLOCKED ниже/выше — история. FIELD холодной загрузки остаётся OPEN.

## 07.11.2026 — Music Natro 2 FIELD FAILED: prepare/PLAY race
USER: «Автовоспроизведение музыки так и не началось», затем «Исправляй».
Архив1100753096801331388 содержит Music code24026523/Natro2 и ANR PID4902.
Main ждёт g50.a из h7j.e/onGetRoot; Music:Media3Looper ждёт a7.get
из session.i.u/onPlay. Natro отправляет exact_session_play во время
prepare_accepted до token, затем45s deadline и24попытки без PLAYING.
SOURCE: барьер перед поиском/PLAY сессии, пока paired prepare не выдал token;
истечение срока не считается готовностью. Ручные команды и отмена permit сохранены.
TEST: production host replay дополнен pending/expired/manual/token gates.
APK Natro3.4.5 готовится; MusicNatro2 остаётся прежним. Полная причина native
future требует отдельной проверки; FIELD нового порядка OPEN. Не выдавать ANR
subject PushJobService за доказанную причину — стек блокируется в onGetRoot.


## 07.11.2026 — завершить Natro 3.4.5 и проверить необходимость новой Музыки

USER: «Доделывай натро. А под 3.4.5 не нудна новая версия музыки?» Продолжаются
ранее разрешённые подпись и публикация APK в существующем stable/latest.
MUSIC-BOOT-MOD-342 / BOOT-338: runtime SOURCE a2c6f974e2382684b8bdbd3822bf8d143fd19353,
tree 9fd54e44d760ec9df6145cac3a081732d1a6813c; CI42361490968/job128370646674 SUCCESS.
TEST:2283 Android /445 suites,285 tool/replay,0failure/error/skip; pending/expired/
manual/token guards проверены production replay. APK3.4.5/code208021378,
29973088bytes,SHA256db92b0995856620cfa3d738248672e0a3ca61cac46399bc32487a67453864f18. Один прежний signer,v2/v3,
exactAPI28,zipalign16KiB,+1 против3.4.4,1517payload entries после подписи PASS.
Новый барьер найден в фактическом DEX. Новая Музыка НЕ требуется: `music-mod`
идентичен runtime b04f768 Natro2/code24026523, provider/protocol/callback прежние.
Navigator3.4.2 повторно используется: patch/native tool hashes неизменны; Helper прежний.
PUBLISH подготовлен, результат записывается отдельно после фактической проверки.
FIELD нового порядка cold boot OPEN; прежний Music2/Natro3.4.4 FAILED не отменяется.
[Матрица, установка и доказательства](docs/releases/3.4.5/README_RU.md).


## 07.11.2026 — FIELD3.4.5 FAILED: native Music binding / Navigator recovery

USER: «Музыка так и не запускается сама и один раз опять навигатор не запустился».
Архив6437764059328416449 SHA2567ade6ebb6369cabafb88ab2501d42c15b696183d6d6375bad540d39a6c7ef38b.
MUSIC-BOOT-MOD-342: два холодных старта, по3 endpoint timeout; барьер3.4.5
действует,48попыток не отправили PLAY. Прежняя гонка не объясняет новый отказ.
BOOT-338: второй старт ANR при Runtime.loadLibrary/com.yandex.runtime.Runtime.init,
95%TOTAL/28%iowait; это стек задержки, не доказанная первопричина накопителя.
Оба recovery отменены общим onUserInteraction спустя96/540ms после dispatch;
тип ввода старый журнал не сохраняет, реальное ручное касание не исключено.
SOURCE candidate3.4.6/Music3: modern native bind без legacy onGetRoot, read-only
проверенный adapter штатной сессии и асинхронное подтверждение её looper; PLAY
остаётся адресным в Natro с прежними permit/deadline/manual guards. Навигатор:
реальные touch/navigation DOWN отменяют recovery, UP/media/volume его не отменяют;
причина и код ввода записываются. Условия focus/ABSENT/60s/2attempt прежние.
TEST LOCAL PASS: 10 coordinator + 12 native provider сценариев, production Music
Java source/target8 compile, Navigator input/recovery policies, pinned native
schema5classes/11fields, manifest version-only diff, backup/settings inventories.
Отложенный callback старой попытки не может очистить pending probe новой попытки.
Полный Android CI/APK/PUBLISH pending: auto-review отклонил git push исходников
и workflow в публичный AGKulikov/Status; обход не выполнялся. Требуется явное
разрешение этой публикации. FIELD новой пары OPEN, прежний FAILED сохраняется.
[Доказательства и ограничения](docs/geely-kx11/BOOT_345_FIELD_2026_11_07_RU.md).

## 07.11.2026 — разрешение и сборка 3.4.6

USER явно разрешил публикацию исходников, CI и выпуск APK. SOURCE d0cf73374a6fc5c41a784a801443113f8fd59b08 опубликован; CI42375796537 SUCCESS,2292 Android теста. TEST/APK PASS; прежний signer, code+1, native payload Music сохранён. Navigator3.4.2 повторно используется по совпавшим patch/tool hashes. PUBLISH выполняется; FIELD OPEN. См. docs/releases/3.4.6.

## 08.11.2026 — MUSIC-WIFI-BOOT: задержка и подключение Wi-Fi
USER: после заданной задержки запускать музыку только при подключении Wi-Fi; если его нет, ждать и запускать сразу при подключении без повторного отсчёта. SOURCE: initial attempt zero waits without spending retries; callback executes the same guarded boot plan immediately; 5s fallback only covers missing callback/process restart. Connected Wi-Fi required, internet validation not required. Manual cancellation, disabled setting, superseded boot token remain authoritative. No persisted settings/defaults added. TEST pending CI; APK not built with this change; FIELD OPEN.

MUSIC-WIFI-BOOT verification: SOURCE cc4357e8f3f6e471a675739a1a0b2c4bc195715c published in feature/music-wifi-gate. TEST CI42501515545 SUCCESS: production compilation and MediaAutoResume test selection, including four Wi-Fi runtime tests. APK not built for this change; FIELD OPEN.

## 08.11.2026 — сборка 3.4.7
USER: «Понял, собирай дальше». Готовится Natro3.4.7/code208021380 с MUSIC-WIFI-BOOT и миграцией backup3.4.6. Новая Музыка не нужна, остаётся Natro3. SOURCE candidate; полный CI/APK pending; FIELD OPEN.

3.4.7 full CI42502014072: Android tests/build passed, host manual-command replay exposed new synchronous watcher cleanup on button lane. Removed synchronous cleanup; MANUAL_GENERATION still revokes PLAY immediately, existing scheduled complete releases Wi-Fi subscription. Full rebuild required; prior APK not issued.

3.4.7 SOURCE fc4aa436de4b37bf12356aa65b007a9c20c3319b published; CI42502815612 SUCCESS:2297 Android+286 tool tests. APK code208021380 SHA17121d6c6246cd36732c8bee7142462255321160fc04b0e993eca78484311a3c stable signer, v2/v3/zipalign and install-over metadata PASS. MUSIC-WIFI-BOOT FIELD OPEN; MusicNatro3/Nav3.4.2/Helper unchanged. Stable publication separate.

## 12.11.2026 — MUSIC-BOOT-MOD-342: повторный PLAY и офлайн-волна

USER: «Ну так исправляй». Фото подтверждает offline; лог доказывает повторные
PLAY через разные маршруты, но не причину offline. SOURCE candidate: после
session PLAY только bounded observation; snapshots сети acquire/prepare/play.
TEST CI pending; APK не выпущен; FIELD OPEN. Настройки/backup неизменны.
[Разбор и ограничения](docs/geely-kx11/MUSIC_OFFLINE_2026_11_12_RU.md).

MUSIC-BOOT-MOD-342 observation SOURCE6db5fb18 опубликован. Целевой CI43243646046
SUCCESS; production+Android tests PASS, backup98owners PASS. APK не выпущен,
полный release CI не выполнялся; FIELD offline OPEN. Native prefetch-trigger
имеет самостоятельное решение SWITCHED/KEPT_ONLINE; причина в машине неизвестна.

## 12.11.2026 — MUSIC-WAVE-DIAG: native transition reasons
USER «Ну так доделывай»: record actual native offline decisions and return-online
results, preserve into export after boot completion. SOURCE candidate: pinned
2-method native hooks, privacy-filtered bridge and continuous Natro observer.
Native hook fixture/actual DEX checks PASS; Android/export CI pending.
Requires new Music4 and Natro pair; APK/SIGN/FIELD OPEN. See MUSIC_OFFLINE report.

## 13.11.2026 — завершить MUSIC-WAVE-DIAG
USER: «Доделывай». Продолжить до проверенной пары Natro3.4.8/code208021381 и MusicNatro4/code24026525, с прежней подписью. Найден и добавлен отдельный grouped telemetry путь nz0.b, через который PREFETCH_TRIGGER обходит nz0.a. Добавляются исходные wall/elapsed clocks, threshold type, безопасная классификация исключений и тест реального приёма в ZIP. Ранее подготовленные два hook были недостаточны; старая запись сохранена как история. SOURCE candidate; TEST/APK/PUBLISH/FIELD OPEN до новых результатов.

## 13.11.2026 — MUSIC-WAVE-DIAG: продолжить до установочной пары
USER: «Ну так доделывай». Восстановлен опубликованный SOURCE fbc144d6 и успешный целевой CI43365616986. При ревизии обнаружена потеря отложенных событий: лимит20/с считался по времени чтения хвоста logcat. Исправлено на native PID/elapsed-second; новый replay включает40секунд истории и последующий ONLINE_RESULT_SELECTED. Отключение observer синхронизировано с приёмом. Упаковка Music4 проверяет восстановление полного канонического native DEX после удаления ровно3вставленных вызовов, version-only manifest и неизменность остальных payload entries. Готовится полный release CI3.4.8; APK/FIELD ещё OPEN.


## 14.11.2026 — завершить выпуск Natro 3.4.8 и Music Natro 4

USER: «Ну так доделывай» после проверки неподписанного кандидата. Продолжены
подпись прежним ключом, выдача пары APK и публикация существующего stable-канала.
SOURCE 1ac4f00dfe03448198429de1183136211efe093f, tree 495470363aef9dab6b720fabc47e0df3a04161e5; CI43434257815/job131915199035 SUCCESS:
2311 Android tests / 451 suites, failures/errors/skipped0; 286 tool tests.
Native3hooks, canonical DEX restoration, version-only manifest, ZIP export с
40секундами истории и ONLINE_RESULT_SELECTED PASS. Backup98owners/settings48editors,
253forms/3017labels проверены без новых изменений storage/runtime.
Natro3.4.8/code208021381 SHAcb7142a9cf3243af344b4014097066a68434f4b0341b2b24d1a095e855fb8252;
MusicNatro4/code24026525 SHA0498083df0b1bafee4e4c13c155daa140110a47f00115849c8b00149344d7813.
Один прежний signer/v2/v3/exactAPI28/zipalign16KiB/code+1/install-over metadata PASS.
Natro1517payload entries после подписи неизменны; Music4724entries сохранены,
изменены только manifest/classes.dex/classes7.dex в проверенных границах.
Navigator3.4.2 повторно используется: actual classes19 совпал с exact CI,
Alice hook tool совпал с прежним проверенным; Helper прежний. Служебный staging
pairRequired уточнён отдельным reuse verification, исходный candidate не изменён.
MUSIC-WAVE-DIAG и MUSIC-BOOT-MOD-342: SOURCE/TEST/APK PASS; FIELD OPEN.
Native UNKNOWN остаётся неизвестным; migration-start не означает playing-online;
READ_LOGS/debug/rotation/rate limits отражены. Первопричина FIELD offline не закрыта.
PUBLISH пока OPEN до readback: draft→сравнение всех7assets→stable/latest.
Ключи, пароли, сырые пользовательские логи и proprietary baseline в Git не включаются.
[Матрица и установка](docs/releases/3.4.8/README_RU.md).


## 14.11.2026 — Natro 3.4.8 опубликован и передан с Music Natro 4

PUBLISH PASS: CI43557194045 SUCCESS, commit d287286d3fe43978624a2ca6e635c7064459efd3; tag natro-v3.4.8 закреплён на exact SOURCE1ac4f00d. Все7assets сравнены до публикации draft→stable/latest и независимо повторно скачаны по публичным ссылкам с проверкой SHA-256/размеров/SHA256SUMS. Latest manifest возвращает3.4.8/code208021381 и проверенный APK SHAcb7142a9cf3243af344b4014097066a68434f4b0341b2b24d1a095e855fb8252. Оба подписанных APK отдельно переданы владельцу; Navigator3.4.2/Helper прежние. Временные локальные копии закрытого ключа и пароля удалены. SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN, причина реального offline на KX11 не объявляется устранённой. [Проверка публикации](docs/releases/3.4.8/publication-verification.json).


## 14.11.2026 — UPDATE-CENTER-349: единый раздел обновлений трёх приложений

USER: добавить обновления Навигатора и Музыки в тот же раздел; одна общая кнопка «Проверить обновления», три отдельные «Обновить», каждая сразу скачивает APK и запускает установку. Прежняя последовательность кнопок check/download/install для native UpdateActivity заменена этим требованием; история LAN API сохраняется.

SOURCE в работе: фиксированные каналы Natro/Navigator/Music, независимые состояния и ошибки; общий check, download→verify→Android installer за одно нажатие, восстановление после разрешения unknown sources, отсутствие повторного запуска после отмены/возврата. Пакет/текущий stable signer/SHA-256/размер/minSdk/строго больший versionCode проверяются для каждой цели; Navigator лимит256MiB (проверенный APK150MiB), остальные128MiB. Никаких автоматических проверок/установок при boot. Новых persistent owners/настроек нет.

Navigator: исторические моды сохраняли BASE-004 versionCode739564630 и versionName30.3.0. Для надёжного сравнения обновлений новая упаковка3.4.9 получает code739564631 и отличимую versionName; это версия мода поверх того же закреплённого baseline30.3.0, не новая версия движка. BASE-006 расширен только на проверенные version-атрибуты manifest; DEX/resources неизменны относительно выданного3.4.2. Предыдущая запись BASE-004 сохраняет идентичность оригинального baseline. Нужны canonical manifest diff, payload boundary, stable signing и install-over gates; до них APK OPEN.

SOURCE/TEST/APK/FIELD и каналы Navigator/Music пока OPEN; FIELD требует установки/отмены/повторной попытки на KX11. Готовится Natro3.4.9/code208021382. REL-001…011/013…015/017 сохраняются.


### UPDATE-CENTER-349 — SOURCE/TEST/APK PASS,14.11.2026

SOURCE cbe1644909fab2d94dec3045dd73ed172fde7371/tree61059c7a19ca9ff0d7ff16e546e613cfbaaad2f0 опубликован и побайтно сверен. CI43559635840/job132340203244 SUCCESS:2325Android/289tools,0failures/errors/skips. Новые сценарии проверяют3пакета, ошибки независимых каналов, размер150MiB Navigator, неверные package/cert/URL, downgrade, retry partial download, one-tap install, cancel/no-reopen, permission resume, неблокирующий status во время verifier. Native1760×656 render просмотрен,3кнопки обновления и общийcheck видимы. Backup defaults335…381→382/same382/отказ334,383 PASS;98owners и48editors/253forms/3017labels PASS.
Natro3.4.9/code208021382 SHA219ecf541014d050555178e5552592224915ba04cf22d3341ae536c5a5f69570;1517CI payload entries unchanged. Navigator3.4.9/code739564631 SHAc2524e28f711260d9ed9d4ac563a4f42c69757247f2b669022aad30171f901c0;17226entries unchanged,manifest semantic diff только2versionattrs,bridge exactCI. Stable signer/v2/v3/exactAPI28/zipalign16KiB/install-over PASS. MusicNatro4 переиспользуется побайтно с прежним source1ac4f00d. PUBLISH покаOPEN: подготовлены манифесты трёх каналов; для прикрепления companion APK нужен вход владельца GitHub в браузере (коннектор не имеет upload release asset). Не публиковать stable Natro до успешного readback всех3каналов. FIELD OPEN.

## 14.11.2026 — публикация 3.4.9 через коннектор GitHub

USER: «Через коннектор подключайся». Вход в браузере отменён. Используется
GitHub Actions: одноразовый RSA-ключ остаётся только в runner; публичный ключ
передаётся через artifact, ссылки на два готовых APK — только в AES-GCM/RSA-OAEP
конверте, связанном с run ID. Полные ключи подписи и открытые ссылки в Git не
попадают. Перед upload сверяются размеры/SHA уже подписанных APK. Upload идёт
только в draft; отдельный publisher проверяет подпись/API28/identity и readback.
Публикация и FIELD пока OPEN. Runtime cbe16449 и полный CI не изменяются.

Уточнение transport349: materialize возвращает локальные файлы, без download URL.
Передаются зашифрованные готовые APK через Git blob objects; в дереве Git только
конверт со списком SHA ciphertext chunks. Одноразовый ключ только в runner;
закрытый ключ и незашифрованные APK в Git не отправляются. Это заменяет схему
зашифрованных ссылок выше. Проверенные APK/исходники не меняются.

## 14.11.2026 — 3.4.9: три канала опубликованы через коннектор

Natro3.4.9 stable/latest, Navigator30.3.0 Natro3.4.9 и MusicNatro4 опубликованы.
Transport43562685742 PASS, publisher43562925140/job132350380362 SUCCESS.
Первый transport43561921450: draft tag lookup404 после успешного SHA;
исправлено обращением по ID. Все3APK и3манифеста скачаны публично обратно,
размеры/SHA и локальные манифесты совпали. Исходный runtime cbe16449,
CI43559635840 PASS2325Android/289tools; новая упаковка runtime не выполнялась.
Подпись/v2/v3/API28/zipalign/package/version повторно проверены publisher.
SOURCE/TEST/APK/PUBLISH PASS, FIELD установки/возврата/отмены на KX11 OPEN.
Одноразовые закрытые ключи удалены runner и локально; в Git только ciphertext.
[Машинное подтверждение](docs/releases/3.4.9/publication-verification.json).

## 19.11.2026 — Natro 3.5.0, синяя табличка и недавние файлы

- CARD-017/018, GATE-058. На HUD и приборке разрешить штатные ресурсы подписанных
  Навигаторов 3.4.2 (739564630) и 3.4.9 (739564631). Опубликованный 3.4.9
  по-прежнему отправляет в кадре прежний код. Отвергать неизвестный контракт,
  устаревший кадр и несовпадающую подпись.
- FILES-004. Раздел «Недавние» с экрана файлового менеджера. Собрать новые,
  изменённые и открытые из Natro локальные файлы, включая свежие загрузки и
  доступные USB/SD. Сначала новые, группировка по датам, фильтр, открытие,
  передача и переход к исходной папке с выбором файла. Удалённые файлы исключать.
- История открытий входит в существующую копию настроек. Для 3.5.0
  versionCode 208021383, перенос с 3.4.9. Проверка на ECARX KX11 открыта.

Проверка сборки от 19.11.2026 для CARD-017/018, GATE-058 и FILES-004.
Исходный коммит `a7e2f133c961e99a610703bbe14de5cbd7919d60`, CI 44458257627,
2332 тестов приложения без пропусков и ошибок. SOURCE/TEST/APK PASS.
FIELD по обоим экранам и съёмному носителю остаётся открытой.
[Подписанная сборка и доказательства](docs/releases/3.5.0/README_RU.md).

Публикация 3.5.0 подтверждена 19.11.2026. Stable/latest в GitHub указывает на
`natro-v3.5.0` с исходным коммитом `a7e2f133c961e99a610703bbe14de5cbd7919d60`.
APK и манифест из публичного канала побайтно совпали с локально проверенными файлами.
PUBLISH PASS, FIELD OPEN. [Проверка канала](docs/releases/3.5.0/publication-verification.json).

## 19.11.2026 — уточнение FILES-004 по отбору в «Недавних»

Пользователь отклонил состав выдачи 3.5.0 из-за большого числа лишних файлов и указал ES Проводник как эталон. Прежнее описание FILES-004 выше фиксирует поведение выпущенной версии. Уточнение заменяет правила допуска, давности и показа файлов в этом разделе. Открытие файла, передача, переход в исходную папку и поддержка доступных томов остаются требованиями FILES-004.

В основном журнале ES 4.4.3.9 учитываются подходящие типы файлов и время их изменения за последний 31 день. Файлы объединяются по времени, типу и источнику. TXT и другие необязательные документы изначально выключены. У резервного режима MediaStore есть отличия. В локальном тесте Natro 3.5.0 после записи 230 служебных файлов они заняли все 200 мест, скачанный APK выпал из списка. Повторная приёмка требует, чтобы свежий APK оставался виден в этом сценарии, серия снимков отображалась в одной карточке, а простое открытие старого файла не поднимало его в основную ленту. Проверить на внутренней памяти и USB.

STATIC ES и TEST воспроизведения на Natro 3.5.0 подтверждены. Исправление в SOURCE, тесты исправления, новый APK и проверка на ECARX KX11 открыты. [Версии, правила отбора и сценарии проверки](docs/FILE_MANAGER_RECENTS_ES_RU.md).

## 19.11.2026 — CARD-017/018/019, привязка полной таблички к повороту

По наблюдению владельца, основной Навигатор иногда скрывает закреплённую карточку и показывает полную синюю табличку у конкретного поворота. Приборка в этой ситуации показывает только полосы. Фото основного экрана и приборки подтверждают расхождение для одного перекрёстка. Это уточнение дополняет прежнее требование о штатных ресурсах и самостоятельном знаке полос.

При таком переходе обе независимые карты должны показывать у того же манёвра штатное сочетание полос, расстояния и следующей улицы. Повторный знак полос у этого же манёвра убрать только на время показа объединённой таблички. Сохранить самостоятельные знаки у других манёвров. Источник должен различать смену режима, проезд, пересчёт и отмену маршрута. GATE-058 остаётся открытым до проверки этих переходов на приборке и HUD. [Снимки, разбор логики и условия приёмки](docs/NAVIGATOR_TURN_BALLOON_2026_11_19_RU.md).

FIELD подтверждает расхождение на приборке. STATIC подписанного Навигатора 3.4.9 и код Natro 3.5.0 подтверждают отдельный источник короткого знака. Штатный контекстный маркер имеет собственную позицию и видимость. Источник, однозначно связывающий эти данные с содержанием именно отображаемого манёвра, для нашего моста остаётся открытым. SOURCE/TEST исправления, новый APK и FIELD исправления открыты.

## 19.11.2026 — проверка кандидата 3.5.1, FILES-004 и CARD-017/018/019

| Требование | Подтверждение в кандидате | Осталось проверить |
|---|---|---|
| FILES-004 | SOURCE и целевые TEST пройдены. Служебные файлы по умолчанию отсеиваются. Учитываются локальные и доступные съёмные тома, дата изменения за 31 день, категории, папка и относительный интервал времени. Восемь снимков дают одну карточку с четырьмя миниатюрами и доступом ко всей группе. Отбор выдержал запись 230 служебных файлов рядом со свежим APK. | FIELD внутренней памяти и физического USB на KX11. |
| `FILES-003` | Выбранные типы `recentFileTypes` включены в полную резервную копию. Пройдено восстановление тестового архива в Robolectric. Для Natro 3.5.1 проверены миграции с поддерживаемых исходных версий. | FIELD переноса настроек на машине. |
| CARD-017/018/019, MAP-033 и GATE-058 | SOURCE и целевые TEST пройдены. Фабрика основного окна предоставляет оригинальную текстуру и её точку привязки. Для показа на внешней карте требуется однозначное совпадение рисунка у позиции текущего маршрута на активной и видимой основной карте. Объединённая табличка временно заменяет только знак полос той же позиции. Обычные полосы восстанавливаются после потери подтверждения. | FIELD переходов «верхний угол → поворот → верхний угол» и проезда двух близких поворотов. Одновременно сравнить основной экран, приборку и HUD, затем проверить потерю и возврат подтверждения при сворачивании и повторном открытии Навигатора. |

В локальном Gradle прошли 87 целевых Android-тестов, отдельно прошли четыре проверки кода нового механизма таблички. Исходники опубликованы коммитом [afa773496d](https://github.com/AGKulikov/Status/commit/afa773496d2fab30babbf55f2f5fe6e3e9bdc751) в ветке `release/natro-3.5.1`, кандидат Natro `208021384` и Навигатор `739564632`. Проверки подписанной пары APK, публикации и автомобиля остаются открытыми. [Описание кандидата](docs/releases/3.5.1/README_RU.md) · [Разбор Навигатора](docs/NAVIGATOR_TURN_BALLOON_2026_11_19_RU.md) · [Разбор и проверка файлов](docs/FILE_MANAGER_RECENTS_ES_RU.md).

## 19.11.2026 — исходники обновления интерфейса 3.5.2

После отказа GitHub при публикации 3.5.1 владелец поручил самостоятельно подготовить 3.5.2. Natro (`208021385`) принимает ресурсы установленного Навигатора 30.3.0 Natro 3.5.2 (`739564633`) при совпадении подписи и использует прежний формат кадра для манёвра (CARD-017/018/019). В «Недавних» сохраняются правила отбора и группировки из 3.5.1 (FILES-004). Для восстановления настроек добавлен переход `208021384` → `208021385` (FILES-003). Это состояние исходников. Подписанные APK 3.5.2, получение обоих приложений через публичный канал и проверка на ECARX KX11 ожидают подтверждения. [Описание 3.5.2](docs/releases/3.5.2/README_RU.md) · [Журнал публикации 3.5.1](https://github.com/AGKulikov/Status/actions/runs/44524202133/job/135563337116).

В 3.5.2 владелец подтверждает новые доступы в системных настройках Android. Ранее выданные разрешения сохраняются. Если доступ отсутствует, при открытии настроек Natro видны кнопки перехода к соответствующим экранам Android. Панель климата и медиаконтроллер также учитывают фактическое состояние разрешений. Дополнительные кнопки, которым требуется системное разрешение READ_LOGS, зависят от ранее выданного доступа.

Локальная проверка после изменения подтверждения разрешений: 80 целевых Android-тестов, без ошибок и пропусков. Проверены запуск настроек, табличка манёвра, «Недавние» и перенос настроек. FIELD на KX11 открыт.

## 19.11.2026 — сохранить автоматическую настройку доступа 3.5.0

Пользователь отклонил изменение доступа и потребовал сохранить автоматическую выдачу прав, как в 3.5.0. Предыдущая запись о ручном подтверждении разрешений заменена этим уточнением. В 3.5.2 восстановлены исходные AppRuntimeBootstrap, настройки климата, медиаконтроллер, обработчик кнопок и экран настроек. Их байты совпадают с опубликованным коммитом 3.5.0 a7e2f133c961e99a610703bbe14de5cbd7919d60. Транспортные классы и сервисный режим также совпадают с 3.5.0. Полная сборка и публикация новой пары ожидают проверки. FIELD остаётся открытым.

## 19.11.2026 — мигание привязанной таблички и единое оформление полос

CARD-017/018/019/020, MAP-054, GATE-058/060. Владелец показал чередование малого и полного знаков у поворота в 3.5.2 и потребовал единые настройки оформления с полосами для каждого экрана. Существующие значения профиля должны применяться к полной табличке, включая фон, стрелки и текст, обводку, скругление и масштаб. Новый профиль хранения не требуется. В FIELD проверить, что знак остаётся устойчивым при движении, обновляет расстояние и исчезает после проезда либо подтверждённого скрытия. Соседние самостоятельные знаки сохраняют собственную привязку.

SOURCE: исправлены повторное подтверждение одной текстуры, обработка движения карты и применение общего профиля. TEST: целевые сценарии движения, утраты источника и независимой от стиля идентификации; подробности в отчёте. APK/FIELD исправления открыты. [Разбор записи](docs/NAVIGATOR_TURN_BALLOON_2026_11_19_RU.md).

## 19.11.2026 — выпуск 3.5.3 и подтверждение действующего доступа

Пользователь поручил завершить и опубликовать обновление, затем прямо подтвердил сохранение механизма системных прав. Прежняя остановка выпуска из-за предложенной замены этого механизма отменена. Автоматическая настройка доступа входит в согласованный личный сценарий приложения.

Для CARD-017/018/019/020, MAP-054 и GATE-058/060 готовится пара Natro 3.5.3/208021386 и Navigator 30.3.0 Natro 3.5.3/739564634. Исходники общего оформления и обработки движения карты прошли целевые проверки. Полный CI, APK, подпись и публичный канал проверяются до закрытия выпуска. FIELD плавности знака и установки на KX11 открыт. Миграция принимает копии до 3.5.2, текущие системные права и их получение соответствуют 3.5.2.

## 20.11.2026 — повторная ошибка 3.5.3 и требования к 3.5.4

FIELD 3.5.3 отрицательный: при изменении метров табличка продолжает моргать;
масштаб таблички расходится с полосами; отдельная табличка без полос остаётся синей.
Для CARD-017/018/019/020, MAP-054, GATE-058/060 требуется сохранить подтверждённую
привязку при кратком обновлении текстуры того же штатного объекта, проверять
движущийся кадр, применять общий профиль к обоим штатным типам и убрать повторное
масштабирование основного экрана. Неподтверждённый новый объект не наследует старую
привязку; проезд, смена маршрута, скрытие основного окна и неоднозначность сбрасывают
её. Удержание старого изображения ограничено и не продлевается без нового подтверждения.
Готовится пара 3.5.4: Natro 208021387, Navigator 739564635, прежние пакеты и ключ.
Текущие системные права и их автоматическое получение сохраняются. SOURCE/TEST/APK/
публикация фиксируются отдельно от FIELD; проверка на автомобиле пока открыта.

## 20.11.2026 — FIELD 3.5.4: редкое моргание остаётся

USER: «В 3.5.4 Все равно есть иногда моргание этого знака, редко, но бывает».
CARD-017/018/019/020, MAP-054, GATE-058/060: отсутствие мерцания в 3.5.4
не принято. SOURCE/TEST/APK прошлой сборки остаются историческими фактами.
Нового журнала эпизода нет; точная причина на KX11 не объявляется установленной.

На production Java воспроизведены потеря положительного совпадения при смене
Texture во время PixelCopy/worker и отрицательное сравнение с новой текстурой,
пока GPU показывает старую. 3.5.5 сохраняет совпадение для того же native source
и повторно проверяет предыдущий видимый рисунок. Неподтверждённая новая текстура
не подменяет измеренную. Неоднозначность, проезд, смена маршрута/источника и
скрытие основной карты сохраняют прежние ограничения; 1500 мс без нового
положительного доказательства не продлеваются. В журнал Natro включены причины
скрытия, возраст подтверждения и revision.

Готовится Natro 208021388 + Navigator 739564636, прежние package/signing/bootstrap.
SOURCE и целевой TEST готовых изменений подтверждены; полный CI/APK/PUBLISH
проверяются отдельно, FIELD 3.5.5 OPEN. Миграция прежних копий проверяется без
изменения схем/defaults. [Разбор](docs/NAVIGATOR_TURN_CAPTURE_RACE_2026_11_20_RU.md),
[состояние выпуска](docs/releases/3.5.5/README_RU.md).

## 23.11.2026 — CARD-026: размер стрелок, независимый переход и границы экрана

Первоначальное обозначение этой записи CARD-021 было повторным. Для геометрии
таблички используется CARD-026; прежнее CARD-021 о тексте и дополнительной
области карточки сохраняется без изменений.


USER: размеры знаков полос на приборке различаются; основная табличка исчезает
раньше, чем привязанная табличка входит в HUD с другим масштабом карты; большая
табличка может на две трети оказаться вне экрана. Фото IMG_9005(1).jpeg и
IMG_9006(1).jpeg подтверждают различие размеров; последовательность скрытия
сообщена пользователем, журнал этого эпизода не приложен. Версия установленных
APK по фотографиям не определяется.

CARD-026 дополняет CARD-017/018/019/020, MAP-033/054 и GATE-058/060; заменяет
перенос экранного положения/видимости основной карты как достаточный критерий
для внешних карт. Высота одинаковых стрелок должна совпадать при одном масштабе
профиля независимо от типа таблички. Общая высота карточки с дополнительной
строкой расстояния может отличаться. HUD и приборка независимо выбирают
размещение по своим физическим размерам и проекции. Если актуальная подтверждённая
табличка у манёвра ещё вне кадра либо целиком не помещается, полная подсказка
остаётся в закреплённом режиме на этом экране. Переход к географической привязке
разрешён лишь после готовности текстуры и полного размещения корпуса; края
не обрезаются. Географическая точка манёвра не подменяется. В закреплённом режиме
географический хвост не рисуется. При проезде, смене/отмене маршрута или утрате
валидного источника действуют прежние сроки очистки. Старые FIELD-отказы сохраняются.

SOURCE в работе; TEST/APK/FIELD OPEN. Целевые проверки: две независимые камеры,
все четыре края/угла, 728×190 и карта приборки, 50…250% масштаба, короткая/полная
табличка, несколько полос, дистанция, готовность текстуры и очистка маршрута.

CARD-026: SOURCE кандидата3.5.6 реализован. Нормализация по фактическому native
glyph и ресурсу целевого Context; полный корпус участвует в восьмистороннем
размещении, без подходящего места — fixed в левом нижнем углу области карты
без хвоста. Настройки положения отдельного внешнего виджета не меняются.
7 локальных Java-наборов PASS, включая784 случая viewport. Полный CI, APK,
публикация и FIELD OPEN. [Исходники решения и ограничения](docs/NAVIGATOR_SIGN_VIEWPORT_2026_11_23_RU.md).


### 23.11.2026 — 3.5.6: результат первого полного CI и повторная проверка

CI45208032578/job137808975306 на source c79e0947403df19762d68076631673792ab7e814:
2355 Android-тестов, один отказ. NavigationHudV2ContractTest:1149 проверял
буквальное старое имя переменной `scalePercent / 100f`, хотя нативные полосы
уже получают `effectiveScalePercent / 100f`, общий с полной табличкой масштаб,
ограниченный viewport (CARD-026). Проверка сохранена и уточнена: исходный
профиль должен проходить через effectiveScale, итоговый процент — в native
фабрику. Production-код этим уточнением не меняется. Новый полный CI обязателен;
APK/PUBLISH/FIELD остаются OPEN до соответствующих подтверждений.


### 23.11.2026 — выпуск 3.5.6: SOURCE/TEST/APK/PUBLISH подтверждены, FIELD открыт

CARD-026 дополняет CARD-017/018/019/020, MAP-033/054, GATE-058/060.
SOURCE PASS: source `2eb80ca017ca5c036deb6ca4df52135550eecef4`, tree `6d32b88e99b1d632bec72da58ce364c837263329`;
тег `natro-v3.5.6` указывает на этот исходный код. Последующее обновление
документации и доказательств не меняет состав выпущенных APK. Текущая ветка
`release/natro-3.5.6`, main исторический.

TEST PASS: CI45210040545/job137816066755 — 2355 Android и 307 tool tests,
0 failures/errors/skipped. Геометрический replay — 784 случая, отдельные
проекции экранов, края, углы, размеры и масштабы. Settings audit: 48 editors /
253 form methods / 3017 labels. Backup inventory: 99 владельцев, статически
не изменился; FIELD полного восстановления этим не закрывается.

APK PASS: Natro3.5.6/208021389 (`ru.natro.statuswidget`),
Navigator30.3.0 Natro3.5.6/739564637 (`ru.yandex.yandexnavi`). Прежний общий
сертификат `6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`,
один подписант, v2/v3, exactAPI28, 16KiB alignment, неизменность CI payload,
метаданные установки поверх3.5.5 проверены. SHA256 Natro
`0b1e105ace20dbc377939c2b3c210e96600ace1bb2abafaca5531bd998581b50`,
Navigator `5e286a6498619e8e67befaf55cc4d744a554518c65a6a11a3d5f927314bb48b4`.
От baseline Navigator3.5.5 отличаются manifest/classes19; 17225 иных записей
совпадают. Миграции, defaults и системные доступы production-кодом этого
завершения не менялись. Для изменений обновить оба приложения; Music/Helper прежние.

PUBLISH PASS: [stable/latest](https://github.com/AGKulikov/Status/releases/tag/natro-v3.5.6), release 455660710,
[publisher 45213002181](https://github.com/AGKulikov/Status/actions/runs/45213002181) SUCCESS. Все assets скачаны и побайтно сверены;
публичный readback проверил оба обновления из списка клиента, latest aliases,
скачанные APK, размеры/SHA256, сертификат, версии и API28.
Первый publisher45212725781 не знал3.5.6 в таблице публичного readback;
таблица дополнена, проверка повторена с теми же подписанными APK.

FIELD OPEN: новой поездки/журнала KX11 нет; отсутствие мерцания, равенство стрелок,
видимость при разных zoom/DPI, переход fixed↔route, полный корпус внутри границ,
проезд/пересчёт/отмена и сворачивание основной карты ещё не приняты на машине.
Старые отрицательные FIELD-результаты сохраняются, GATE-058/060 не ослабляются.
Система по-прежнему требует свежего подтверждения штатной таблички на основной
карте; самостоятельное размещение не означает независимый источник данных.
[Матрица и отчёты](docs/releases/3.5.6/README_RU.md).


## 24.11.2026 — CARD-026: FIELD 3.5.6 отрицательный, безусловное primary hide отменяется

USER повторно сообщил исчезновение основной таблички без заменяющего знака у
поворота при свободном месте; два фото и ZIP6171138609118661931 просмотрены.
Natro3.5.6 подтверждён manifest; installed Navigator version неизвестна.
Старый FIELD OPEN3.5.6 дополнен отрицательным результатом по приборке;
проверка HUD новым фото не покрыта. [Доказательства и ограничения](docs/NAVIGATOR_TURN_HANDOFF_2026_11_24_RU.md).

CARD-026 дополняет CARD-017/018/019/020 и MAP-033/054, GATE-058/060.
Правило CARD-018/старой реализации «primary hide сразу скрывает внешнюю карточку»
**заменено**: скрытие привязывается к готовому актуальному заменяющему изображению
каждого целевого экрана. Пока замена не готова/не помещается/не подтверждена,
сохраняются текущие native команды закреплённой подсказки. Старое содержимое
не переносится на новый манёвр без нового native command; epoch/presenter/отмена
и прежние требования свежести сохраняются. Source proof не равен target shown.

SOURCE кандидата3.5.7: раздельный handoff, сохранение bounded upload при обновлении
метров, исключение вторичного native culling полной подсказки после собственного
размещения и диагностика целевого результата. TEST:13 локальных replay PASS,
включая784 геометрических случая. Дополнительная проверка отклоняет замещение
соседними полосами/другим манёвром; navigator-mod javac/D8 PASS. Полный CI/APK OPEN.
PUBLISH BLOCKED автоматической проверкой разрешения на публичный push. FIELD OPEN для
новой пары; точная причина именно снимка по старому журналу не устанавливается.
Готовится Natro3.5.7/code208021390 и Navigator30.3.0 Natro3.5.7/code739564638,
поверх3.5.6 с прежним общим сертификатом; обновить оба приложения.
Новых настроек, владельцев хранения и defaults нет; миграция335…389→390
проверена локально: 55 BackupDefaultsMigration PASS; получатели — 9
StockManeuverCardState PASS; вместе64, 0 skipped. Полный CI этим не заменяется.
REL-001…011/013…017 и системные доступы сохраняются.

### 24.11.2026 — подтверждение публикации кандидата 3.5.7

На вопрос о публикации подготовленных исходников и выпуске пары Natro/Навигатор
3.5.7 после полной проверки сборок пользователь ответил: «Разрешаю».
Предыдущий PUBLISH BLOCKED снят явным подтверждением. Разрешены публикация
исходников, полная CI-проверка, подпись прежним ключом и размещение проверенной
пары в существующем канале обновлений. Это не закрывает TEST/APK/FIELD gates
без фактических результатов; FIELD на KX11 остаётся OPEN.

CI45335363420 проверила2358 Android tests: 2357 PASS, 1 устаревший expectation
StockManeuverPackageTest по новому739564638. В SOURCE тест обновлён:739564638
принимается с подписью проекта и отклоняется с чужой;739564639 остаётся
неизвестным и отклоняется. Это исправление тестовой границы, не ослабление
проверки сертификата. Полный повтор CI обязателен до подписи и публикации APK.


## 24.11.2026 — закрытие выпуска3.5.7, FIELD открыт

CARD-026 / CARD-017/018/019/020 / MAP-033/054 / GATE-058/060: SOURCE/TEST/APK/PUBLISH
подтверждены для кандидата; выполнение требований на реальном KX11 пока OPEN.
Runtime source d7d22321ff68c49d5f1da52db08ce94c568a9679, tree93e14a98832b7cb07cd05604807c08d9a28a146e.
Полный CI45336188430:2358 Android и309 tool tests PASS,0 skipped; publisher45337568028 PASS.
Release456366106/natro-v3.5.7 опубликован24.11.2026 09:04МСК и проверен через
анонимные GET того же списка, что использует updater. Оба APK, JSON-манифесты,
подписиAPI28/v2/v3, размеры и SHA совпали; Natro208021390, Navigator739564638.
Прежний единственный signer6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75.
Проверены метаданные установки поверх3.5.6, не физическая установка. Обновить
оба приложения, сначала Natro. Navigator payload: только manifest versions и
classes19.dex;17225 других записей неизменны. Исходные фото/журналы и ключи
не включались в публикацию. Старые FIELD-отказы и первая неуспешная CI-попытка
не удалены. [Полный протокол](docs/releases/3.5.7/README_RU.md).


## 24.11.2026 — ревизия документации по запросу пользователя

USER потребовал проверить описание и требования на устаревшие сведения.
Введена рабочая карта действующих уточнений, прежний README сохранён отдельно,
проиндексированы все497 встречающихся ID (448 уникальных канонических строк,
49 обозначений только в тексте). Исходные формулировки не удалены.
Статусы старых выпусков отделены от текущего3.5.7; правила скрытия карточки и
системного доступа читаются с явными последующими заменами. Незакрытые FIELD,
ANCS, крылья, Музыка, круиз/лимитер и runtime restore не объявлены выполненными.
Ревизия касается документации; новый APK не создаётся. [Отчёт](docs/DOCUMENTATION_REVIEW_2026_11_24_RU.md).

## 24.11.2026 — выборочное чтение требований и сохранение прежней редакции

Пользователь поручил реорганизовать документацию для уменьшения контекста разработки и сохранить старую версию в архиве. Действующий порядок чтения задают AGENTS.md и docs/requirements/README_RU.md: общие правила и текущие уточнения обязательны; далее полные строки затронутых модулей, зависимости, поправки и критерии приёмки по поиску во всём реестре. Прежнее требование читать весь реестр перед каждой задачей заменено этим порядком. Функциональные требования, ID, подпись, правила версий и критерии приёмки не ослаблены.

Все исходные 448 табличных строк доступны в 24 автоматически создаваемых разделах. Требования вне таблиц остаются в полном источнике и доступны через поиск по ID, семейству и словам задачи. Формальная выборка сама по себе не доказывает полноту прочитанных требований. При неясном охвате расширять поиск и читать связанный контекст. Перед реализацией и завершением учитывать список затронутых ID и незакрытых проверок.

Архив docs/archive/documentation-before-reorganization-2026-11-24.zip содержит восемь прежних документов с исходными путями; рядом сохранены SHA-256. После изменений реестра обязательны tools/requirements.py build и check. Изменены только документы и инструменты работы с ними; новый APK не выпускается, FIELD не закрывается.

## 24.11.2026 — DOC-READ-20261124-R2: повторная проверка инструкций чтения

Пользователь поручил повторно проверить полноту инструкций и необходимость уточнений. Это уточнение записи «выборочное чтение требований и сохранение прежней редакции» от 24.11.2026. Общие правила REL-001…017 и PROCESS-COMPLIANCE-20261017 сохраняются; новые правила относятся к чтению и сопровождению документации, не меняют функции приложения.

- До применения выборок проверить ветку/коммит и свежесть относительно источника; при недоступных данных не выдавать старый снимок за текущий.
- Поиск должен показывать число результатов, фрагменты и место совпадения; для общих/длинных разделов просматривать все совпадения и читать полные относящиеся фрагменты с родительским контекстом. Ссылку на раздел привязать к редакции реестра, отвергать устаревшую.
- Следовать связанным ID и спецификациям; при расширении состава изменений пересматривать охват. Нулевой результат поиска не доказывает отсутствие требования. Неразрешимые конфликты фиксировать с обеими формулировками и уточнять только зависимую часть работы.
- Сохранять краткий отчёт чтения/проверок для передачи задачи между чатами. N/A требует причины неприменимости, отсутствующая проверка остаётся OPEN/BLOCKED.
- Архивную часть не переписывать; новые решения добавлять с ID, датой и ссылкой на заменяемую запись. При новом семействе добавлять маршрут чтения. Текущие выборки формировать и проверять из источника, архив сохранять неизменным.

Подробный охват и результаты: docs/requirements/FOLLOWUP_REVIEW_2026_11_24_RU.md. Runtime, версия приложения, подпись и аппаратная приёмка не меняются.

## 24.11.2026 — DOC-UPDATE-20261124: порядок обновления требований и описания

По запросу пользователя проверен порядок обновления. Уточняются REL-013, раздел «Как вести этот файл» и DOC-READ-20261124-R2: новое самостоятельное требование получает незанятый ID и одну каноническую строку; поправка/отмена/результат проверки — датированное дополнение к прежнему ID без дублирования строки. Указываются точная область замены (или её отсутствие), связи и критерий. Старые решения и архив неизменяемы, действующие уточнения синхронизируются с источником.

README обновляется при изменении фактических возможностей, ограничений, ветки или опубликованного выпуска; план и source-only результат не считаются установленной/доступной функцией. Вопрос о статусе или повтор поручения без нового факта не требует нового ID и дублирования истории — это уточняет прежнее «после каждого нового сообщения». Генератор сохраняет строки и проверяет структуру, но не применяет замены автоматически и не проверяет смысл README. Порядок и матрица обновления: docs/requirements/UPDATING_RU.md. Runtime, APK и аппаратные статусы не меняются.

## 26.11.2026 — CARD-026, две карточки на HUD в 3.5.7

На фото в основной карточке 800 м, в нижней 200 м. В минуту съёмки HUD дважды выбрал режим `docked`. Уточнение пользователя заменяет описанное 23.11 резервное размещение в левом нижнем углу. Если подсказка не помещается у точки манёвра, её актуальные данные должны отображаться в существующей основной карточке. Там, где знак помещается, сохраняется привязка к маршруту. Переход выполняется отдельно для каждого экрана, с проверкой готовности и принадлежности одному манёвру. Проверить обновление метров, два близких манёвра и возврат без пустого промежутка или лишней карточки. Связаны CARD-017/018/019/020, MAP-033/054, GATE-058/060. FIELD текущего HUD отрицательный. Изменение приложений и FIELD после исправления открыты. [Разбор журнала и исходников](docs/HUD_TURN_CARD_2026_11_26_RU.md).

## 26.11.2026 — восстановление облачного сеанса SprutHub

| ID | Требование | Критерий |
|---|---|---|
| NATRO-031 | При временной недоступности хаба или тайм-ауте чтения каталога в живом авторизованном сеансе повторить чтение ограниченное число раз. Закрытое соединение восстанавливать с обычной авторизацией. При повторных заданиях одной авторизации разрешается повторно использовать результат вывода ключа для тех же параметров и учётных данных в пределах текущего диалога. Сохранять этапы в журнале операций. | Проверить восстановление без повторного входа на живом соединении, завершение при обрыве, свежесть каталога, одинаковый результат для новых заданий и отсутствие повторов управляющих команд. FIELD KX11 открыт. |

Основание — журнал от 26.11 с двумя переходами ONLINE. Правило уточняет ранее описанное восстановление SprutHub после сетевой ошибки и сохраняет запрет повторной отправки команд устройствам от 10.10. [Хронология и проверка](docs/SPRUTHUB_START_2026_11_26_RU.md).

26.11.2026, результаты кандидата по CARD-026, MAP-033/054 и NATRO-031. Проверены передача данных подтверждённого знака в существующую карточку и независимость HUD/приборки. При обрыве WebSocket отменяется отложенное чтение SprutHub. Оба набора проверены локальными тестами. Собраны отладочный Natro и DEX Навигатора. Устанавливаемая пара, канал обновлений и фактический результат на KX11 остаются открытыми. Подробности в docs/HUD_TURN_CARD_2026_11_26_RU.md и docs/SPRUTHUB_START_2026_11_26_RU.md.

## 26.11.2026 — подготовка совместимости пары 3.5.8

Уточнение статуса REL-002/003/005/010/017, BASE-004/006, CARD-026 и NATRO-031. В локальном кандидате подготовлены номера Natro 208021391 и Навигатора 739564639, проверка версии и сертификата пакета Навигатора, поддержка восстановления из копий 3.5.7. Публичный выпуск 3.5.7 остаётся действующим. Текущие результаты и открытые проверки приведены в docs/releases/3.5.8/README_RU.md.

26.11.2026 — уточнение ADB-002 для 3.5.8. Владелец подтвердил исключение Telnet из системных операций и сервисного режима. Для передачи команд требуется ADB с разрешённым ключом Natro. Интерактивное подключение в консоли позволяет показать штатный запрос Android. Обновление и восстановление из копии должны игнорировать прежнюю запись Telnet и сохранять существующие ключи ADB. Проверки и состояние выпуска приведены в docs/releases/3.5.8/README_RU.md.

26.11.2026 — граница поправки ADB-002 для 3.5.8. По решению владельца функция сбора файлов QNX должна остаться включённой. Требование об авторизованном ADB для подключения к Android сохраняется. Решение владельца и состояние выпуска зафиксированы в [протоколе 3.5.8](docs/releases/3.5.8/README_RU.md).

26.11.2026 — ADB-002 и QNX-DOWNLOAD-327. Владелец поручил добавить проверку авторизации на приборке с сохранением сбора файлов. Для Natro 3.5.8 прямой диагностический транспорт заменяется проверенным SSH-сеансом. Проверка распространяется на обе формы дампа и локальное управление. Условия приведены в [отчёте](docs/releases/3.5.8/README_RU.md).

## 26.11.2026 — публикация пары 3.5.8

Статус REL-002/003/005/006/007/010/017, CARD-026, MAP-033/054, NATRO-031 и ADB-002 / QNX-DOWNLOAD-327 обновлён по результатам выпуска. SOURCE, TEST, APK и PUBLISH подтверждены. Коммит приложения `8c2e078f8d5715cf79830507450e1c79b877e024`, сборка 45869125778, публикация 45871734121. Канал выдал Natro 208021391 и Навигатор 739564639 с ожидаемыми SHA-256 и прежним сертификатом. Установка поверх 3.5.7 проверена по метаданным. FIELD на KX11 для установки, подсказок, восстановления SprutHub и SSH-доступа остаётся открытым. Связанные критерии и подтверждения приведены в [протоколе 3.5.8](docs/releases/3.5.8/README_RU.md).

## 27.11.2026 — восстановление ADB и QNX после 3.5.8

Пользователь сообщил о регрессии подключения в 3.5.8 и поручил исправить ADB и QNX. Поправка ADB-002 и QNX-DOWNLOAD-327 заменяет условия от 26.11 о необходимости AUTH в каждом ADB-сеансе и обязательном SSH для QNX. Корректный CNXN означает готовность ADB-сервера, включая штатный режим без AUTH. Если сервер запрашивает AUTH, Natro использует сохранённый ключ и штатное подтверждение Android. Прямое чтение QNX через существующий канал 198.18.34.2:8000 снова доступно по умолчанию. Явно сохранённый SSH-профиль используется по выбору владельца, ошибки SSH сохраняют выбранный режим. Сохраняются отмена, отдельные соединения по файлам, тайм-ауты, докачка и проверка ответов службы. Проверка доступа должна работать до настройки SSH. Связаны REL-002/005/006/007/011/017, CLUSTER-028, DIM-WHITE-317 и FIELD-002. Критерии и доказательства — в [протоколе 3.5.9](docs/releases/3.5.9/README_RU.md). FIELD открыт.


## 27.11.2026 — выпуск Natro 3.5.9 после исправления ADB и QNX

Уточнение ADB-002, QNX-DOWNLOAD-327, CLUSTER-028 / DIM-WHITE-317, FIELD-002 и REL-002/003/005/006/007/010/017. Реализовано решение владельца от 27 ноября о восстановлении подключений. Кандидат опубликован как Natro 3.5.9, код 208021392, источник 269256bcafbb791f8bcb47a044ced39877aa6002. SOURCE, TEST, APK и PUBLISH подтверждены. FIELD подключения, QNX и белой полосы остаётся открытым.

Полная сборка 46016682692 прошла 2386 тестов Android и 323 проверки Python. Проверены CNXN без AUTH, успешный AUTH, отказ ключу, неверный challenge, интерактивное подтверждение, прямой канал QNX без профиля, фрагментированный ответ и отказ службы. Профиль SSH и его выбор проверены существующими тестами. Проверены 100 владельцев хранения. [Протокол](docs/releases/3.5.9/README_RU.md)

Публикация 46018401632 проверила исходный коммит, артефакты CI, неизменность содержимого после подписи, стабильный сертификат и повторное скачивание Android APK из канала. SHA-256 8d42ec1365c98ea6e0721f08c4db5776a6de97c645c3d3bb9577ee0cf70bb047. Совместимый Навигатор 30.3.0 Natro 3.5.8, код 739564639. Результат обновляет статус решения от 27 ноября. Физическая проверка на автомобиле выполняется после установки.

## 01.12.2026 — восстановление ANCS после исторического сравнения

Пользователь поручил исправления после обсуждения влияния на работающие функции. Уточняются существующие ANCS-001/002/003/004/005/006/012/013/014/015, NATRO-031 и REL. Ничего из правил единственного GATT-owner, подтверждённого teardown/drain, идентичности телефона, устойчивой подписи и сохранения данных не отменяется.

- Готовность ANCS принадлежит одной эпохе маршрута и ACTIVE координатора. Radio-off отзывает обе части и запрещает принимать старую READY после radio-on.
- При наличии нового сигнала выбранного телефона допустима одна ускоренная попытка на прежнем GATT после исчерпания быстрых попыток, с ограничением раз в 180 с. Регистрацию проверять также при выходе из ожидания. Положительная поздняя регистрация разрешает существующее ограниченное завершение; отсутствие clientIf не разрешает второго владельца.
- Одно повторное обнаружение неполного Helper выполнять после ограниченного ожидания публикации 2 с. Дальнейший отказ проходит прежний teardown. Это не доказывает устранение первопричины неполного GATT-графа.
- SprutHub получает независимый от вычислений авторизации таймер восстановления. Новая доступная сеть может ускорить только ожидающее переподключение; дубли, старые поколения, выключенный коннектор и существующий клиент не создают новую сессию. Повтор управляющих команд запрещён.
- Исторические журналы показывают status 22 также до запуска C5; причинная связь не установлена. Постоянная задержка C5 не вводится. Основной поток ждёт fsync SharedPreferences, но точный файл не установлен; массовое изменение постоянного хранения не обосновано.

[Исследование](docs/ANCS_HISTORY_2026_12_01_RU.md), [задача и gates](docs/tasks/2026-12-01-ancs-recovery.md), [кандидат 3.6.0](docs/releases/3.6.0/README_RU.md). SOURCE в работе; TEST/APK/PUBLISH открыты; FIELD GATE-061/096 открыт.

01.12.2026, результат 3.6.0. SOURCE `2ad638138db8b77869b1a84b793f244db9896f35`, tree `b1bce6f43ada79980da3b4a3cc39059cd12ca38a`. CI46587488725 — 2396 Android-тестов и323 Python, failures/errors/skipped0. APK `bc11871f9d3f003557c52dcec009fe9a250aa5a476aee509f32f66ccf4ba919a`, прежняя подпись v2/v3, один подписант, zipalign, полезное содержимое и совместимость поверх3.5.9 проверены. GATE-061/096 остаются FIELD OPEN. Логика3.6.0 не закрывает системные22/133 и fsync. Отчёты сохранены в docs/releases/3.6.0.

01.12.2026, PUBLISH 3.6.0 подтверждён CI46589135909: public/latest, выбор обновления, скачанные байты и подписьAPI28/v2 совпали. Первый publish46588936659 остановился только на старом списке версий readback; после расширения таблицы проверка пройдена без изменения APK. [Протокол канала](docs/releases/3.6.0/public-channel-verification.json).

## 01.12.2026 — ANCS-006: подробная диагностика неизвестных отказов

После проверки состава журнала 3.6.0 пользователь прямо поручил максимально подробную диагностику ANCS. Это уточнение ANCS-006 и DIAG-001…004/008/009: расширяется наблюдаемость цепочки, ничего из требований единственного владельца, подтверждённого завершения, идентичности, защиты данных и ограниченной асинхронной записи не отменяется. Новая каноническая строка не создаётся.

Нужны раздельные монотонные метки входа Bluetooth callback и его обработки, очередь/длительность, epoch/owner/operation; точная причина отклонения состояния и пропуска восстановления, остаток ожидания/бюджет, безопасная причина невозможности проверки регистрации. События приёма/декодирования/очереди/показа или отклонения уведомления должны сопоставляться без его содержания. Сохраняются этапы обнаружения сервисов/подписок, pending/closing/drain, причины ошибок и предшествующая им ограниченная история. Шум и повторы агрегируются с явным счётчиком; обрезание, потеря, недоступность источника и ошибки самого writer/экспорта обозначаются явно.

Диагностическая ошибка не должна останавливать подключение; запись не выполняет файловый IO на main/Bluetooth callback, не добавляет активных Bluetooth запросов ради снимка и не читает coordinator.state внутри non-reentrant effect batch. Прежние opt-in подробного канала и фильтрованный телефонный хвост сохраняются. Не меняются решения retry/teardown, радио, сопряжение, HFP/A2DP, wire protocol и Helper 71. Максимальная информативность не является обещанием нулевой потери при process death/отказе диска или определения любой внутренней причины iOS/Android.

Связи: ANCS-001…007/012…015, NOTIF-001…009, DIAG-313-WAL, GATE-061/096 и REL. Проверки: искусственная задержка/устаревший callback, radio-off/retired epoch, отказ бюджета presence, недоступная регистрация, burst/фильтры уведомлений, переполнение/ротация/экспорт/очистка, отказ диагностического sink и прежние ANCS-регрессии. [Checkpoint и матрица](docs/tasks/2026-12-01-ancs-diagnostics.md). SOURCE/TEST/APK/PUBLISH OPEN для кандидата 3.6.1; FIELD GATE-061/096 и причины системных 22/133/неизвестного fsync остаются OPEN.

01.12.2026, результат диагностики 3.6.1 — SOURCE/TEST. Runtime `9bf7781fd012dbd233ee9e7e559d9a6534b19ede`, tree `3ef500cf960933738bd852b3497f8367053028f0`; [CI 46619047335](https://github.com/AGKulikov/Status/actions/runs/46619047335) SUCCESS: 2432 Android-теста (включая 6 incident integration), 323 Python-теста, без ошибок/пропусков. Локально 157 JUnit и 4 Python replay PASS. Реализованы раздельные callback/queue метки, причины отказов/пропуска восстановления, delivery_id до UI и ограниченные аварийные снимки 3×128 строк в TXT/ZIP; счётчики ограничений/потерь видны. Действия транспорта/Helper/wire protocol не менялись. Ошибка промежуточного Python test fixture исправлена до финального CI; неуспешная сборка не выдавалась. APK/PUBLISH ожидаются; FIELD GATE-061/096, нагрузка на KX11, системные 22/133 и точная причина fsync OPEN. [Протокол](docs/releases/3.6.1/README_RU.md), [справка диагностики](docs/diagnostics/ANCS_DIAGNOSTICS_3_6_1_RU.md).

01.12.2026, окончательный результат 3.6.1 — APK/PUBLISH PASS. Подписанный APK 30 477 042 байта, SHA-256 `e1fd3574400a534fcc55b768dfa0791dd5783fd2c7f1f65af27404a37c39b987`, code208021394; прежний сертификат `6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`, один подписант, v2/v3/API28, zipalign и неизменность 1519 payload entries проверены. Метаданные обновления поверх 3.6.0 PASS. [Публикация 46620555945](https://github.com/AGKulikov/Status/actions/runs/46620555945) SUCCESS: release464559377, tag natro-v3.6.1 указывает на runtime `9bf7781fd012dbd233ee9e7e559d9a6534b19ede`, asset816764845. Public readback подтвердил выбор code394 среди 35 manifests, скачанные байты/SHA-256 и подпись. Инвентарь хранения100 owners и58 migration tests PASS, полный runtime restore не заявляется. Предшествующие AWAITING/OPEN этапов SOURCE/TEST/APK/PUBLISH относятся к истории подготовки; FIELD GATE-061/096 и внешние GATT/fsync причины остаются OPEN. [Протокол](docs/releases/3.6.1/README_RU.md), [APK](docs/releases/3.6.1/verification-summary.json), [канал](docs/releases/3.6.1/public-channel-verification.json).


## 01.12.2026 — ANCS-006/007, DIAG: первые полевые логи 3.6.1

Результат исследования переданного пользователем архива, SHA-256 `515fbd5cb9a65e2f68ff88719f617b70935d8e88dc7f7bf09a4b74742b95ce94`; runtime 3.6.1 `9bf7781fd012dbd233ee9e7e559d9a6534b19ede`. [Отчёт](docs/diagnostics/ANCS_FIRST_FIELD_3_6_1_2026_12_01_RU.md) сохраняет источник, номера строк, ограничения и следующие шаги. Это уточнение состояния существующих ANCS-006/007, DIAG-001…004/008/009 и связанных ANCS/GATE-061/096; функциональные требования не заменяются, новая каноническая строка не создаётся.

В двух новых сеансах READY достигнут за 1,924 и 8,061 с от GATT; новых 22/133 в их доступных коротких хвостах нет. Вечерний 133 относится к 3.5.9, версия утреннего 22 из этого хвоста неизвестна. После перезагрузки первые уведомления задержаны до контроллера, ожидание первого фрагмента атрибутов после ACK составляет 3,916 с; внутреннюю причину iOS/Android журнал не доказывает. Main stall 3414 мс подтверждён ожиданием QueuedWork и fsync, точный файл/инициатор остаётся неизвестным.

Выявлены пробелы диагностики: append после незавершённой строки и объединение disk/live по полному тексту дают склейку и повтор session header; имя queued-work-looper не получает первого приоритета в ограниченном thread dump, поэтому нужный стек обрезан до двух кадров. Для последующей правки сохранить bounded async, приватность и прежнее поведение транспорта; проверить повреждённый хвост/перезапуск/повторный экспорт и ограниченный дамп с реальным именем framework writer. Пустой phone-incidents при captured=0 согласуется с отсутствием триггера, но не подтверждает полевую сохранность снимков. SOURCE/TEST/APK/PUBLISH прежнего выпуска не изменены; реализации правок, новых тестов приложения и нового APK в этом исследовании нет. FIELD GATE-061/096, точная причина fsync и работа карт по реальным пикселям остаются OPEN.


## 01.12.2026 — ANCS-006/007, DIAG: исправление целостности диагностики 3.6.2

После первого полевого разбора пользователь поручил «Исправляй». Уточняются существующие ANCS-006/007 и DIAG-001…004/008/009: фоновой writer восстанавливает границы незавершённого хвоста с явным учётом потерь, экспорт читает полные записи и объединяет session/sequence без дублирования; ограниченный thread dump резервирует реальный queued-work-looper и стек framework writer до прочих потоков и отмечает усечение. Новых канонических ID нет, прежние privacy/bounded async/clear и ограничения ANCS/WAL сохраняются. Без доказательства не менять глобальное радио, GATT recovery или массовую семантику prefs. [Состав, зависимости и проверки](docs/tasks/2026-12-01-diagnostics-integrity-362.md). SOURCE/TEST/APK/PUBLISH OPEN; FIELD и конкретный владелец неизвестного fsync OPEN.

До реализации уточнён состав3.6.2: та же склейка подтверждена в общем journal.log:3595, поэтому bounded repair/validation распространяются на DiagnosticJournal. Для будущего fsync анализа добавляется только passive boundedRAM история операций BackupPreferences (без ключей/значений, со строго классифицированным owner). Apply-returned не равен завершению записи на диск, pending/recent owner — кандидат корреляции, не доказанный виновник. Storage semantics/locks/retry и запуск Навигатора не изменяются; ожидаются regression proxy и bounded IO tests.

Перед соответствующей правкой3.6.2 scope дополнен применением прежнего DIAG001/002: телефонный экран сейчас вызывает tailText/подготовкуTXT наmain; чтение и созданиеэкспорта переходят наограниченный фон сcoalescing/lifecyclegeneration, UI/shareintent остаютсяmain. Прежние настройки, формат и clear сохраняются; проверяются stale results/destroy/repeatedrefresh. Это устранение связанной нагрузки просмотра, не доказанное исправление неизвестного fsync.


01.12.2026, реализация кандидата 3.6.2 — SOURCE PASS. Runtime `b26dbba9389c360398fd954923caea524b5e3d4d`, tree `a3620a1dcc0b3798d00cbbbe25133d7194b6c244`; полный CI46686098366 запущен (orchestration `5c88d632973dfd93ee12bab34e870ec8e370f895`). Реализованы ремонт незавершённого хвоста телефонного/общего журнала, complete-only reader и TSV-проверка, объединение session/sequence, защита поколений clear/read, приоритет framework writer и явное усечение, пассивная ограниченная история BackupPreferences с существующим debug-gate, асинхронные просмотр/TXT-экспорт и quality snapshot после чтения. Локальные проверки и replay исходного архива PASS; полный Android/Python CI, подпись и публикация пока ожидаются. [Checkpoint](docs/tasks/2026-12-01-diagnostics-integrity-362.md), [справка](docs/diagnostics/DIAGNOSTICS_INTEGRITY_3_6_2_RU.md), [протокол кандидата](docs/releases/3.6.2/README_RU.md).

Существующие ANCS-006/007 и DIAG-001…004/008/009 выполняются в указанном составе без изменения транспортных решений, WAL, семантики apply/commit, Navigator и Helper. Проверены семь затронутых владельцев хранения; всего 101 owner, 48 редакторов, 253 формы и 3017 labels. Граница версии code395 добавлена без новых настроек/defaults. Последний опубликованный выпуск остаётся 3.6.1; SOURCE и локальные тесты не означают готовый APK. FIELD GATE-061/096, нагрузка, полный backup/restore, точная причина fsync, внешние GATT22/133 и первопричина старта Навигатора остаются OPEN. Новых канонических ID нет; прежние требования и ограничения не заменяются.


01.12.2026, кандидат 3.6.2 — TEST/APK PASS. CI46686098366 завершён успешно: 2482 Android-теста и 326 Python-тестов, без ошибок и пропусков. Новые Robolectric phone/bundle/storage proxy и migration code395 прошли; всего 59 migration tests. Подписанный APK 30 497 522 байта, SHA-256 `3a5cf1511f3885be5f4741c73207f27230a0d833e85c5642769ffed9655b74ae`; стабильный сертификат `6e9855aedc008bbdd8a7fbf3f490be07f964b7ac658a837a1592647a08365c75`, один подписант, v2/v3/API28, zipalign, 1519 неизменных payload entries и метаданные обновления поверх3.6.1 проверены. Runtime остаётся `b26dbba9389c360398fd954923caea524b5e3d4d`. [Отчёт](docs/releases/3.6.2/release-report.json), [проверки](docs/releases/3.6.2/verification-summary.json), [совместимость Navigator](docs/releases/3.6.2/navigator-compatibility.json). Публикация запущена commit `e0e7f73ecc039c62658f1e1066b58909bd8b09eb`, PUBLISH/readback пока ожидаются; последняя подтверждённая публикация3.6.1. FIELD, fsync и внешние GATT/Навигатор причины остаются OPEN; прежние pending SOURCE/TEST/APK относятся к истории подготовки.


01.12.2026, окончательный результат 3.6.2 — PUBLISH PASS. Публикация CI46688545474 успешна, orchestration `e0e7f73ecc039c62658f1e1066b58909bd8b09eb`; release465038937, tag natro-v3.6.2 указывает на runtime `b26dbba9389c360398fd954923caea524b5e3d4d`, APK asset818188960. [Public readback](docs/releases/3.6.2/public-channel-verification.json) подтвердил выбор версии 208021395, скачанные 30 497 522 байта, SHA-256 `3a5cf1511f3885be5f4741c73207f27230a0d833e85c5642769ffed9655b74ae`, прежний сертификат и API28/v2/v3. SOURCE/TEST/APK/PUBLISH исправлений журналов и пассивной диагностики выполнены; предыдущие AWAITING/IN PROGRESS — история подготовки. Helper71 и Navigator3.5.8 не изменены. FIELD GATE-061/096, точная причина fsync, внешние22/133, холодный старт Навигатора, нагрузка и полный backup/restore остаются OPEN. [Итоговый протокол](docs/releases/3.6.2/README_RU.md), [checkpoint](docs/tasks/2026-12-01-diagnostics-integrity-362.md).


## 01.12.2026 — ANCS: первый полевой разбор 3.6.2

Пользователь сообщил, что последнее ANCS подключилось не сразу, и поручил разобрать обновлённые логи и другие ошибки. Источник — архив SHA-256 `ba076a2cf6a849dcba3ab2aa5dee1a4a56d20785b80b21f4f1d0698f029f5d00`, manifest 3.6.2 / 208021395; [отчёт с привязками](docs/diagnostics/ANCS_FIELD_3_6_2_2026_12_01_RU.md). Это результат исследования существующих ANCS-003/006/013/015, DIAG-001…004/008/009, NATRO-031 и GATE-061/096. Новых канонических ID и замены функциональных требований нет.

Последнее connectGatt→delivery заняло 36,334 с: получен новый status 133, затем 28,902 с до retirement ушли на три повтора прежнего зарегистрированного объекта. Новый объект разрешил доставку за 3,669 с. Callback/таймеры обработаны быстро; исходная причина системного 133 неизвестна. Отдельно в предыдущем boot подтверждено преждевременное recovery свежего CONNECTING через 20 мс из отложенного Classic presence. Проверять следует оба пути — positive-registration recovery и fallback reassert; положительная регистрация не равна истёкшему тайм-ауту. Два scratch replay неизменённого pure reducer воспроизвели оба перехода, без Android/Bluetooth-эмуляции. Безусловный диагностический action retain/reassert также противоречит фактическому retirement. Это установленные дефекты исходников, не новые реализованные исправления. Короткий бюджет known-133 предложен отдельно; единственный owner, registration proof, close/drain/settle, pairing и unknown-owner quarantine сохраняются.

SprutHub достиг локального proof retry limit, затем ONLINE за 21,368 с после автоматического reconnect; последний boot — 9,731 с. Это локальная parser-compatibility отбраковка, не доказанный неверный пароль. Navigator :passport действительно завершён Android по timeout publishing content providers; причина внутри подпроцесса неизвестна. Два холодных запуска Navigator прошли с одной попытки, около 21 с dispatch→surface. Новых main_unresponsive/Natro crash в коротких сессиях 3.6.2 нет; старые fsync/ANR/crash не переносятся на новую версию.

FIELD целостности улучшился: phone без склеек/дублей/обратного порядка, два incident пережили boot, queued-work находится вторым с полным стеком; writer repaired 2 tails / 2998 bytes. Старые operations NUL-префиксы явно обнаружены. Полный stack/tracker связал синхронный coordinator fsync с BLE WAL, но span завершён за 147 мс; конкретный файл другого async queued-work fsync неизвестен. Счётчики reader/merge не равны числу уникальных потерянных событий.

Runtime `b26dbba9389c360398fd954923caea524b5e3d4d`, опубликованный APK и прежние CI 2482 Android / 326 Python не менялись и не запускались повторно. Анализ не является выпуском правок. Новые implementation/Android tests/APK отсутствуют; FIELD GATE-061/096, системный 133, производительность, внешние процессы и полный backup/restore остаются OPEN.


## 01.12.2026 — разрешённые исправления и диагностика ANCS / Navigator / SprutHub, 3.6.3

После полевого разбора 3.6.2 пользователь прямо поручил исправления и дальнейшее улучшение журналов всех трёх компонентов. Это уточнение существующих ANCS-002/003/006/013/014/015, NATRO-031, DIAG-001…004/007/008/009, NAV-004/005/011/019/020/021 и REL; новых канонических ID нет. [Checkpoint с критериями](docs/tasks/2026-12-01-ancs-nav-sprut-363.md) записан до реализации. Прежний запрет менять recovery в диагностических выпусках заменяется только в данном составе; owner/identity, teardown/drain, pairing, WAL и unknown-owner quarantine сохраняются.

Свежий CONNECTING должен быть защищён от преждевременного silent recovery и fallback reassert по отложенному Classic presence. Учитывать текущую попытку/token, включая новый reassert; положительная регистрация не означает истёкшего ожидания. После известного 133 без прогресса допускается короткий отдельный бюджет с одной реальной повторной попыткой до прежнего proven retirement; общий timeout первичного подключения и защита неопределённого owner не сокращаются. Диагностика сохраняет исходный status, текущую попытку/последний callback, бюджет и фактическое действие reducer вместо безусловного retain/reassert.

SprutHub: ограниченные повторы parser-compatible proof сохраняются внутри текущего диалога авторизации с допустимым cache того же вывода ключа; нужны лимиты количества/общего времени и отмена поколения. Parser guard, wire protocol и запрет повторных команд устройствам остаются. Журнал разделяет очередь, cache/KDF, sign, challenge, отправку/результат, retry и reconnect без секретов. Navigator получает связанную диагностику dispatch/process-start/endpoint/handoff и классификацию системного provider-timeout; изменение мода и точный ранний hook должны быть зафиксированы до соответствующей реализации. Диагностика не меняет launch retry, white-frame gate или условия показа живой карты.

Сохраняются opt-in, bounded async, защита содержимого, отсутствие IO на main/callback и fail-open диагностического sink. Кандидат Natro 3.6.3 / 208021396; последний опубликованный выпуск 3.6.2. SOURCE/TEST/APK/PUBLISH OPEN, FIELD GATE-061/096 и неизвестные системные GATT/provider/fsync причины OPEN. Helper 71 не меняется; состав Navigator уточняется до правок. Реализация, полный CI, подписанные артефакты и канал ещё не подтверждены.


01.12.2026, уточнение 3.6.3 **до реализации ранних Navigator hooks**. Выбран выпуск пары: Natro 3.6.3 / 208021396 и Navigator 30.3.0 Natro 3.6.3 / 739564640 на подписанной базе 3.5.8, SHA-256 `364e1cd52edf67cf1a735cc589ecfe54db80cccfd8f7a3858485ea489a1ad778`. Предварительно неизвестный состав мода заменён этим решением, остальные REL/NAV/DIAG сохраняются. Provider с максимальным initOrder уже существует; новый provider не добавлять. Меняется только точное manifest поле factory с `androidx.core.app.CoreComponentFactory` на собственный подкласс `ru.natro.navigation.NavigatorDiagnosticComponentFactory`, версия и собственный classes19. Неизменённые super Application/Provider/Activity и compat-wrapper semantics/исключения сохраняются; Receiver/Service наследуются. Compile-only ABI stub в APK запрещён, vendor DEX/payload не изменяются.

Ранние ограниченные Log-метки и один конечный worker (до 20 с, до пяти main-stack снимков, до 32 кадров и 12 KiB на процесс) разрешены для локализации process/provider init. Только class/method/line; без аккаунтов, сообщений, Intent extras, содержимого исключений, файлового IO/IPC/vendor init на diagnostic main-step и без новых запусков процессов. Поручение подробной диагностики распространяется на этот эфемерный producer до доступа к настройкам; постоянное сохранение/подписка Natro остаются debug + READ_LOGS, при недоступном сборе источник unknown. Map/launch/surface policy не меняются. Проверить manifest allowlist, superclass/super/compat behavior, отсутствие ABI stub, baseline/payload/provenance и подпись пары. SprutHub получает точные пределы 24 fresh-challenge restarts после начальной попытки (максимум 25 proof attempts) / 45 с на auth context с отменой поколения, прежним parser guard и cache только того же вывода ключа. SOURCE/TEST/APK/PUBLISH ещё OPEN; FIELD и системные причины не объявляются закрытыми.


01.12.2026, узкое уточнение ANCS deadline до соответствующей правки 3.6.3. Если запланированный CONNECTING deadline срабатывает после задержанной фактической отправки текущего connect/reassert, учитывать только остаток окна этой попытки с тем же token: максимум 8 с от actual dispatch; не признавать свежую отправленную попытку отказом раньше срока. Старый token игнорировать, presence не обновляет начало окна. Unstarted/process-gate-blocked попытка не должна получать бесконечные продления: сохранить конечный acquisition budget, явное gate wait и unknown-owner fence. Глобальный connect timeout не уменьшается. Проверить delayed dispatch, остаток deadline, stale token и конечность ожидания gate. Для Sprut уточнена неоднозначная прежняя формулировка «24 challenge»: разрешены 24 повторных fresh-challenge restarts помимо начального, то есть максимум 25 proof attempts, в общем лимите 45 с context. Cache, parser guard, privacy и cancellation не меняются.


01.12.2026, локальная фиксация 3.6.3 после независимого review. SOURCE реализован и frozen, публикация точного дерева ещё ожидается. Проведены ANCS95 JUnit +8 replay реальных adapter methods/process gate, Sprut13, Navigator15 pure-JVM и packaging9 локальных проверок; они не заменяют полный Android/Python CI, подписанные APK или канал. Gate-wait timeout отменяет только заведомо неотправленный waiter без generic teardown/drain и без удаления других waiters; mutation проверка обнаруживает возврат побочного drain. Ранний Navigator producer ограничен пятью стеками по32 кадра, общий объём меток/стеков не более12KiB на процесс и временем20с. Storage review двух изменённых owners не выявил новых постоянных данных/defaults/roots; миграция335…395→396 сохраняет explicit/unknown/effective значения, соответствующая Android регрессия ожидает полного CI. Инвентарь101 owner, settings48/253/3017 и requirements24/449 проверяются отдельно. Полный TEST/APK/PUBLISH и все FIELD gates пока OPEN. [Фиксация и границы доказательств](docs/tasks/2026-12-01-ancs-nav-sprut-363.md).


## 02.12.2026 — полевые логи3.6.3 и разрешённые улучшения3.6.4

Пользователь передал новый архив и после разбора поручил «Исправляй и улучшай».
[Полевой отчёт](docs/diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_3_2026_12_02_RU.md)
содержит hash источника, монотонные длительности и границы доказательств.
Это продолжение ANCS-002/003/006/013/014/015, NOTIF, NATRO-031,
DIAG-001…004/007/008/009, NAV-004/005/011/019/020/021, GATE-061/096 и REL;
новых канонических ID нет. [Checkpoint до реализации](docs/tasks/2026-12-02-ancs-nav-sprut-364.md)
и профильные отчёты фиксируют состав/критерии. База runtime3.6.3
`72d8a7d6c77d09aceeddc8c42b55479c297c1891`, кандидат Natro3.6.4/code208021397
и Navigator30.3.0 Natro3.6.4/code739564641; Helper71 прежний.

ANCS: два последних старта успешны, один более ранний connect29,067с
с двумя silent-timeout восстановился. Новое уведомление NS→popup6336мс;
CP отправлен до C5-sync, поэтому C5-причина не доказана. Сохранять8с окно
фактического dispatch, same-owner recovery, pairing/identity/WAL,
close/drain и unknown-owner quarantine. Улучшить пассивную наблюдаемость
NS/queue/ATT dispatch/write callback/first-lastDS/decode/termination
без содержимого уведомлений, без дополнительных запросов ради журнала.
Не менять таймауты и правила восстановления ради формального ускорения.

Sprut: все четыре соединения ONLINE; до16local-parser повторов, KDF около5с
на последнем boot и около3,5с синхронизации. Промежуточный email/challenge
не считать завершённой авторизацией. Различать стоимость вычисления CPU/elapsed,
cache scope/miss, локальную проверку и этапы каталога. Не снимать parser guard,
не менять Base64/wire/KDF параметры/cache lifetime без доказательства
совместимости;45с/24restarts, отмена поколений и запрет повторных команд сохранены.

Navigator: потеря ранних событий/truncated мешает объяснить17–18с холодный
старт. Уточняется только эфирный лимит ранней диагностики01.12: до12KiB
уникальной metadata-only истории в RAM, с отдельным резервом ≤5стеков
по32кадра и terminal; допустимы ≤2ограниченных replay этой истории,
то есть ≤36KiB суммарного Log-трафика на процесс. Worker≤20с, без файловогоIO,
новых provider/IPC/vendor-init на диагностическом main-step. Natro сохраняет
bounded dedup и debug+READ_LOGS gate; поздний недоступный источник остаётся
unknown. Ранний collector не блокирует запуск. Текущий component обновляется
даже при исчерпании бюджета отдельных marker. Это заменяет прежнее ограничение
12KiB общего Log-трафика только для перечисленных replay; privacy/fail-open
и остальные ограничения остаются.

Surface update, MapLoaded, pixel-copy и физическая видимость отражаются
отдельно. renderObjects0 не равен отсутствию карты, transparent probe не
подавляет живую поверхность. NAV-019, white-frame gate и launch policy
сохранены. Packaging baseline Navigator3.5.8 с прежним SHA остаётся,
install-over дополнительно проверяется относительно реально выданной3.6.3.

Восстановлены выполненные доказательства выпуска3.6.3 из CIcommit3aa51e3:
build46701443089/publish46704541092 SUCCESS,2533 Android/339Python,
release465139244. Старые записи подготовки3.6.3/«последняя3.6.2» сохранены
как история; README/текущая карта исправляются по фактической публикации.
SOURCE/TEST/APK/PUBLISH3.6.4 покаOPEN, FIELD/системные GATT/provider/fsync
причины и полный backup/restore остаютсяOPEN. Успех новых тестов не закрывает
неизвестную внешнюю причину; исходные пользовательские журналы не публикуются.


## 02.12.2026 — CARD-017/018: снять запрет таблички по номеру Navigator

Во время подготовки3.6.4 владелец сообщил об исчезновении нашей синей таблички
и поручил полностью убрать проверку версии, если именно она блокирует показ.
Подтверждён source defect: installed allowlist StockManeuverResources заканчивается
739564639, тогда как опубликованный Navigator3.6.3 имеет739564640, кандидат3.6.4 —
739564641. HudCanvasView/приборка скрывают command card при unavailable resources;
старый тест ошибочно закрепил отказ для640. Журнал подтверждает запуск мода3.6.3,
но не содержит всех visible command payload; это не исчерпывающая полевая причина
каждого отсутствующего кадра.

Разрешено и требуется удалить числовые versionCode allowlist в runtime-пути
таблички: и installed package, и legacy metadata command frame. Schema1, пакет,
подпись проекта, routeEpoch/identity, destination visibility, безопасные имена,
структура/лимиты и фактическое наличие оригинальных drawable сохраняются.
Код выпуска не является версией протокола. Producer metadata можно сохранять для
диагностики, но нельзя блокировать из-за неё совместимую карточку. Отсутствующий
ресурс не заменяется нарисованной предположительной стрелкой.

Проверки: текущие640/641 и будущие release codes принимаются при тех же ресурсах;
несовпадающая подпись, отсутствующий drawable, неверный schema/epoch/destination
или некорректный command остаются отклонёнными. Изменение обоих consumer renderer
покрывается общим ресурсным путём. Packaging/update certificate, versionCode+1,
provenance и API28 gates выпуска не отменяются. FIELD после установки открыт.

Владелец отдельно явно подтвердил: «Да, собрать и опубликовать» — отправку
проверенных source в AGKulikov/Status, CI и публикацию подписанной пары после
успешных проверок. Сырые журналы и закрытые ключи не публикуются.

## 02.12.2026 — выпуск3.6.4: SOURCE/TEST/APK/PUBLISH подтверждены, FIELD открыт

Для существующих REL-001…011/013…017, CARD-017/018, ANCS-006, NATRO-031,
DIAG и NAV подтверждены SOURCE/TEST/APK/PUBLISH на runtime
`335cd96190a70e1024409325bf6bf5b9e571be57`, tree
`18408a98d392da9d14f2e724fc4db5e4331fc59e`.
CI46814424178 SUCCESS:2560 Android/345 Python,0 failures/errors/skipped;
orchestration `da1b47cabcf6e058073c0b55e9a11af2a1f9d627` не заменяет runtime.
[Протокол](docs/releases/3.6.4/README_RU.md) и[итог задачи](docs/tasks/2026-12-02-ancs-nav-sprut-364.md).

Этот результат заменяет только предварительные SOURCE/TEST/APK/PUBLISH OPEN3.6.4
в уточнениях02.12 выше. Подписанная пара проверена: прежний сертификат,
v2/v3/API28/zipalign16KiB, install-over metadata относительно3.6.3.
SHA и точные отчёты в протоколе. Публикация46815943486 SUCCESS,
orchestration `28adedb42c311e36927a0e589b1d47442c9f017a`.
Release465849298/tag natro-v3.6.4 опубликован02.12.2026 08:18:49МСК;
tag указывает на runtime335cd961. Анонимный latest/updater readback08:19:29МСК
подтвердил3.6.4 для обоих приложений, точные APK SHA/identity/cert/API28/v2/v3.
[Проверка канала](docs/releases/3.6.4/public-channel-verification.json).
PUBLISH PASS; FIELD не закрывается.
Числовые запреты таблички для installed package и command frame удалены;
пакет/подпись/schema/routeEpoch/visibility/ресурсы проверяются по-прежнему.
Диагностика ANCS/Sprut/Navigator не доказывает ускорение системного ожидания,
холодного старта, первого KDF или физическое отображение на KX11.
Сохраняются прежние recovery/pairing/teardown, live-map/white-frame и ограничения
позднего collector/ограниченного журнала. Новых канонических ID нет.

Исторический archived-prefix восстановлен, тест не ослаблялся. Независимый
локальный336-прогон с missing workflow fixtures/JSON dependencies не принят
за успешный; полный CI с pinned окружением выполнил345 Python без пропусков.
Архивные исходники, прежние доказательства и FIELD GATE-058/060/061/096,
аппаратные проверки карт и полного backup/restore остаются неизменными.


## 02.12.2026 — FIELD3.6.4: post-update ANCS, DNS и startup diagnostics

По новому архиву c19998b619864a61dec4874152f2879a22cd55bc2ff3d936c4cd801ac9b0082b
зафиксирован FIELD PARTIAL существующих ANCS-003/006/013/015, DIAG-001…004/007/008/009,
NATRO-031, NAV-004/005/011/019/020/021, CARD-017/018/026; новых ID и замены требований нет.
[Полный разбор](docs/diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_4_2026_12_02_RU.md).
После установки ANCS не достиг READY до shutdown (~69,5s с первого connect), status133
пришёл через30s; 8s timers срабатывали, owner/reassert политика увеличивала общий срок.
Два coldboot достигли READY за9,531/9,910s от phone session; NS→UI5,261/1,239/0,350s.
Latest Sprut ONLINE через53,547s от первой попытки, включая40,078s трёх DNS failures;
успешная попытка4,043s. Nav окно через14,253/12,139s от dispatch; replay работает,
но source ordering elapsed-before-stack/uptime-after-stack может отвергать записи.
Конкретные7rejected и физическое содержимое карт/карточки этим не объяснены.
Новых Natro crash/main-stall не доказано; свежие phone-incidents1998 не списываются на старую версию.
SOURCE/TEST/APK/PUBLISH выпуска3.6.4 прежние, runtime не менялся. GATE-061/096 и
полные физические gates остаются OPEN. Следующий шаг — recovery после установки,
согласование startup timestamps/reject причин, DNS readiness и consumer-диагностика карточки.


## 02.12.2026 — продолжить исправления после FIELD3.6.4, кандидат3.6.5

Пользователь после нового разбора поручил «Доделывай». Исполняются существующие
ANCS-003/006/013/014/015, DIAG-001…004/007/008/009, NATRO-031,
NAV-004/005/011/019/020/021, CARD-017/018/026 и REL. Новых ID/отмен требований нет.
[Состав до реализации](docs/tasks/2026-12-02-ancs-nav-sprut-365.md): bounded recovery
для доказанного133 в исчерпанном callbackless WAIT_SYSTEM_CONNECTION; согласованные
часы Navigator startup и причины rejected; DNS/network/connect и consumer/card diagnostics.
Один GATT owner, teardown/drain,8s CONNECTING, stale guards, Sprut auth45s/24restarts,
crypto/parser guard, отсутствие повторных команд, геометрия/оформление/видимость
карты и приватность сохраняются. Внешние причины/физический результат не объявляются
исправленными. Пара Natro3.6.5/208021398 + Navigator30.3.0 Natro3.6.5/739564642;
предыдущая3.6.4, packaging baselineNav3.5.8, Helper71/Music прежние.
SOURCE/TEST/APK/PUBLISH3.6.5 OPEN; полный FIELD остаётся OPEN.


## 02.12.2026 — выпуск3.6.5: SOURCE/TEST/APK/PUBLISH PASS, FIELD открыт

Результат существующих ANCS-001/002/003/006/012/013/014/015,
DIAG-001…004/007/008/009, NATRO-031, NAV-004/005/011/019/020/021,
CARD-017/018/026, MAP-033/054, REL-001…011/013…017 и BASE-004/006.
Новых ID/канонических строк и отмен прежних функциональных требований нет.
[План до реализации](docs/tasks/2026-12-02-ancs-nav-sprut-365.md) и
[протокол](docs/releases/3.6.5/README_RU.md) связывают source/test/APK/publish.

Natro3.6.5/code208021398 + Navigator30.3.0 Natro3.6.5/code739564642;
Helper71/Music/HUD Speed Bridge прежние. Runtime
`dcf17df9e51081f3e5c6fcfbb426a71f507f2726`, tree
`6b35b7cd011e0a116d3a97c74cd847250dc8699d`, ветка release/natro-3.6.5.
SOURCE PASS; полный TEST PASS: build46822285374,
orchestration5df0deb7675e018a2dddcedab714ccc76228fc8f,
2596 Android/350 Python,
failures=0/errors=0/skipped=0.
Профильные локальные тесты не прибавляются к общему счётчику.

APK PASS: Natro SHA256 `4a36b4273af2a3e0d3560eaa664bd1e1c2747b47dbc96c909f2ce41d1536cbd3`, Navigator
`fe7b6d7777b0d0edc99cd8aded7b22bf303a57f1b00d342685842ae0dd10a99b`; стабильный cert,1signer,v2/v3,API28,zipalign16KiB,
install-over metadata относительно фактической3.6.4. Navigator packaging
baseline3.5.8 остаётся отдельным, его SHA не заменяет previous3.6.4.
PUBLISH PASS: run46824247996, release465897529,
tag natro-v3.6.5 подтверждён на runtime dcf17df9e51081f3e5c6fcfbb426a71f507f2726, анонимный readback PASS: latest и выбор updater указывают на пару3.6.5.
Подробные неизменяемые evidence JSON/отчёты размещены с протоколом.

ANCS первый доказанный133 в WAIT_SYSTEM_CONNECTION немедленно выдаёт существующий
единственный same-owner retry; полные8с actual dispatch, stale/ownership/drain
и radio/pairing сохранены. Navigator согласует stack→uptime→elapsed и фиксирует
bounded reject причины; конкретные7rejected3.6.4 этим ретроспективно не объяснены.
Sprut разделяет DNS и собственные диагностические затраты, сохраняет системный
resolver/маршрутизацию/TLS/auth45с/24restarts/guard/cache и запрет повторных команд.
Карточка получила consumer parse/resource/visibility/draw metadata без изменения
геометрии/цветов/handoff/visibility; DRAW SUBMITTED не равен физическим пикселям.
Новые сведения о внешних автомобильных интерфейсах не получены.

FIELD OPEN: внешние GATT/DNS причины, post-update recovery на KX11, задержки
NS→UI/старта/KDF и физические карты/карточка не считаются исправленными только
по автоматическим тестам. GATE-058/060/061/096 и полный backup/restore остаются OPEN.
FIELD3.6.4 PARTIAL сохранён как исходное отрицательное/частичное доказательство;
предыдущие архивы, ledger prefix и отчёты не переписываются.


## 03.12.2026 — FIELD3.6.5: восстановление ANCS и оставшиеся задержки

По запросу пользователя про новые логи исследован архив SHA256
`1530c50e20952ae77a98a90404b7ffd63e30f1bce6c31be21f35641a4913df87`;
10/10 каналов manifest size/SHA и CRC PASS. Новых ID и отмен требований нет.
Это FIELD PARTIAL существующих ANCS-001/002/003/006/012/013/014/015,
NAV-004/005/011/019/020/021, NATRO-030/031, CARD-017/018/020/026, MAP-033/054,
DIAG-001…004/007/008/009 и REL-007/008/011/013/014/017.
[Разбор](docs/diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_5_2026_12_03_RU.md),
[состав/границы](docs/tasks/2026-12-03-field-365-review.md).

Первый поздний133 действительно запустил same-owner reassert через19мс;
READY достигнут до reboot за61,608с отactual connect/73,560с отphone session.
Два coldboot READY11,479/10,030с отphone session; первыеNS→UI SUBMITTED2,245/1,733с.
Post-update latency и внешняя причина133 остаются; APP_NAME handler845мс и
BATTERY queue444мс требуют локализации. C4 status242/1 относится к3.6.4.
Navigator module3.6.5 наблюдается; cold dispatch→окно16,341/18,387с.
Latest captured26/rejected0, но producer marker budget теряет activity milestones.
Sprut ONLINE31,630/11,141с: в первом boot две DNS ошибки и25proof/24local guard
restart с исчерпанием лимита; latest KDF5742мс wall/1548мс CPU.
Source подтверждает потерю раннего transport trace до debug initialize.
Причины guard/новизна challenge и не-CPU задержка пока неизвестны;
снятие guard, увеличение лимита, замена DNS/KDF этим не обоснованы.

USER подтвердил: последний запуск — просто карта, без маршрута. ROUTE_INACTIVE
ожидаем; отсутствие ACCEPTED/RESOURCE/DRAW не доказывает новый дефект таблички
или блокировку версии. Проверка активного маршрута/пикселей остаётся OPEN.
Нового Natro3.6.5 crash/main-stall в доступной выборке не доказано;
старые crash/ANR и фоновые disk saves не смешаны с текущим main.
Ремонт/усечение хвостов учтены; нулевой writer error не доказывает полноту истории.

Runtime `dcf17df9e51081f3e5c6fcfbb426a71f507f2726` и SOURCE/TEST/APK/PUBLISH
пары3.6.5 не меняются. Новые runtime tests/APK не выполнялись (docs-only).
GATE-058/060/061/096, физические карты/штатныйBluetooth/backup restore OPEN;
уточняются наблюдения, полная полевая приёмка не объявляется.


## 03.12.2026 — продолжить после FIELD3.6.5, кандидат3.6.6

Пользователь поручил «Дорабатывай». Применяются прежние ANCS-001/002/003/006/012…015,
NAV-004/005/011/019/020/021, NATRO-030/031, CARD-017/018/020/026, MAP-033/054,
DIAG-001…004/007/008/009, REL и BASE. Новых канонических ID и отмен требований нет.
[Состав до реализации](docs/tasks/2026-12-03-ancs-nav-sprut-366.md): локальная очередь
ANCS/реальные connect origins; bounded ранний Sprut trace и доказательное исследование
auth guard; резерв startup milestones; точные причины прежних CARD guards.
Последний сценарий USER — просто карта, поэтому активная карточка остаётся
отдельной FIELD-проверкой. Новая пара3.6.6/code208021399+739564643, previous3.6.5,
packaging baseline Navigator3.5.8. Прежняя подпись/данные/8с attempt/sole owner/
close/drain, Sprut45с/24restarts/crypto/cache, NAV-019 и правила показа сохраняются.
Функциональные оптимизации допускаются после доказательства и tests, неизвестные
внешние причины не объявляются исправленными. Backup/defaults399 требует
новой regression и содержательного review затронутых owners. SOURCE/TEST/APK/
PUBLISH3.6.6 OPEN; опубликована3.6.5. Полная FIELD/backup restore приёмка OPEN.


## 03.12.2026 — выпуск3.6.6: проверенный итог S312

Уточнение существующих ANCS-001/002/003/005/006/012/013/014/015, NOTIF-001/005/006,
DIAG-001/002/003/004/007/008/009, NATRO-030/031, NAV-004/005/011/019/020/021, CARD-017/018/020/026,
MAP-033/054, BASE-001/004/006 и REL-001…011/013…017; новых ID и замены прежних
требований нет. [Полный состав/критерии](docs/tasks/2026-12-03-ancs-nav-sprut-366.md),
[доказательства](docs/releases/3.6.6/README_RU.md).

Runtime `8d2284133d90b5cc73fc2e8636f62345f57cc3e5`, tree `f1bd86acf95f9ab4188aabf390b60911517a018d` опубликованы. CI47146058690:
2642 Android/354 Python, failures/errors/skipped=0. Первый CI47143854957
с3отказами сохранён; диагностическая метка исправлена без ослабления privacy,
исторические guard contracts адаптированы с сохранением проверок. Оба APK
подписаны стабильным cert, API28/v2/v3/zipalign/payload и install-over3.6.5 PASS.
Публикация47149099436, tag runtime, assets/latest/updater/anonymous download PASS.
SOURCE/TEST/APK/PUBLISH закрыты в этом объёме; FIELD/GATE-058/060/061/096 OPEN.

Подтверждено source/tests: сохранение learned/restored имени ANCS, exact connect
boundaries и bounded work stages; early Sprut trace/guard reasons без смены45с/24;
резерв NAV milestones/strict compatibility и сохранность metadata через redactor;
CARD причины по прежним guards. Defaults335…398→399,101storage owners reviewPASS,
новых roots/adapters/settings/defaults/formats нет. Не заявляется устранение
внешнего133/DNS/auth/startup latency, физическое отображение карточки или полная
приёмка backup/restore. USER: в последних FIELD3.6.5 была карта без маршрута.


## 04.12.2026 — FIELD3.6.6: успешный initial ANCS и оставшиеся задержки

Запрос «Посмотри новые логи». Архив487883bytes SHA256
`4bf2cb9a6b1a9f421052add4681a61626bc70dbe048197b4873dc2cb253ffd51`,
CRC и10/10manifest size/SHA PASS. Это FIELD PARTIAL прежних ANCS-001/002/003/
006/012/013/014/015, NOTIF-001…009, DIAG-001…004/007/008/009, NATRO-030/031,
NAV-004/005/011/019/020/021, CARD-017/018/020/026, MAP-033/054,
MUSIC-BOOT-MOD-342/MUSIC-WAVE-DIAG и REL-007/008/011/013/014/017.
Новых ID, замены поведения и закрытия аппаратных gates нет.
[Отчёт](docs/diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_6_2026_12_04_RU.md),
[матрица](docs/tasks/2026-12-04-field-366-review.md).

Три full3.6.6 session initial READY без133: actual connect5.710/3.675/3.406с.
APP_NAME pre-monitor179/152/582мс, latest controller TELEMETRY queue558мс;
конкретный lock owner неизвестен. Warm6.774с NS→UI включает vehicle hold,
resume→submission30мс; cold NS→UI1.496/1.788с. Исторические ошибки3.6.5 сохранены.
Sprut auth4/4; ONLINE3/4, короткий первый snapshot неизвестен. Cold ONLINE
25.708/21.228с, DNS failures15.032/10.014с;16/16 повторных challenge changed,
15slash+1prefix, noexhaustion. Cache1.136/0.778с до ONLINE — подтверждённый
локальный кандидат для будущей оптимизации, runtime fix не выполнен.
NAV milestones/короткие metadata теперь присутствуют, latest captured23/rejected0;
cold WINDOWED16.048/17.164с. Единственная причина latency не доказана.

Последний producer ON_ROUTE/userActive=true: CLUSTER parse ACCEPTED,
HUD ELIGIBLE/RESOURCE READY/DRAW SUBMITTED. Предыдущее USER «просто карта»
не переносится на новый архив. Физические пиксели/приборка draw/handoff OPEN.
Music OFFLINEWAVE_START/CreateQueueWithPassiveSession в двух coldboot; PLAYING
и VALIDATED не доказывают online. Новый crash/ANR3.6.6 не найден в bounded
экспорте; repaired/evicted/foreign-flush limits явно учтены.

Runtime8d228413 и SOURCE/TEST/APK/PUBLISH3.6.6 прежние; app tests/APK N/A для
этого docs-only исследования. GATE-058/060/061/096, внешние причины и полный
backup/restore OPEN. CURRENT верхняя сводка ошибочно оставалась3.6.5 после
публикации3.6.6; исправлена по протоколу без стирания исторических блоков.


## 04.12.2026 — продолжить все пункты FIELD3.6.6, кандидат3.6.7

USER «Дорабатывай все» разрешает продолжить ANCS/NOTIF/NATRO031/NAV/CARD/MAP/
MUSIC-WAVE-DIAG/MUSIC-BOOT-MOD-342/DIAG и REL/BASE по существующим ID.
[Состав и критерии до реализации](docs/tasks/2026-12-04-improvements-367.md).
План: monitor каталога ANCS, асинхронное сохранение Sprut snapshot и сетевые
correlations, точные bounded NAV фазы, cluster CARD layout/draw evidence,
native passive-session Music review. Неподтверждённые внешние причины не
считаются исправленными; guards/crypto/данные/стабильная подпись сохраняются.
Natro3.6.7/code208021400, Navigator3.6.7/code739564644, previous3.6.6;
packaging baseline Navigator3.5.8. Music новая версия только при изменении
мода, Helper71 прежний. SOURCE/TEST/APK/PUBLISH OPEN; опубликована3.6.6.
Новых канонических ID/отмен нет; полный FIELD/backup restore OPEN.

Фактический состав кандидата уточнён после source review. ANCS read/decode
иконок выполняется вне общего monitor с повторной проверкой RAM revisions;
остальные критические записи сохранены. Sprut cache переносится после ONLINE
в ограниченный writer с AtomicFile/drain/abort/seal; DNS и default-network
сопоставляются пассивно, без смены resolver/маршрутизации/auth guards.
NAV измеряет первые main-thread вызовы Application/native Runtime/MapActivity;
интервалы inclusive, могут пересекаться и не суммируются. Добавлены pinned
native wrappers в classes4/8/15 с полным canonical reverse-restoration gate.
CARD добавляет один bounded layout/traversal slot: завершение обхода или dispatch
не означает подтверждённые пиксели. Правила отрисовки и геометрия прежние.

Source review Music4 выявил разные ветви под CreateQueueWithPassiveSession.
Поэтому кандидат включает Music5/code24026526: allowlisted availability,
результат online creation и race/fallback события; native queue/PLAY не меняются.
Меняются только manifest/classes5/6/7, прежние три hooks сохранены; обязательны
проверка пяти методов bridge ABI, полное восстановление двух native DEX,
стабильная подпись и отдельный tag natro-music-v5 с readback всех трёх каналов.
ONLINE_CREATION_RETURNED не выдаётся за успех или онлайн-воспроизведение.
Defaults400 и пять storage owners рассмотрены по
[контракту](docs/backup/FULL_BACKUP_CONTRACT_RU.md). Локальные профильные проверки
записаны в checkpoints; полный CI/APK/PUBLISH и FIELD ещё не подтверждены.

Первый общий CI3.6.7/47279118983:2716 Android tests,1failure,0errors/skips;
Python/APK этапы не достигнуты. Сохранены
[отрицательный результат и XML](docs/releases/3.6.7/ci-attempts/47279118983.json).
Причина — неизолированное process-static состояние нового LAYOUT gate в
Robolectric fixture при сбросе часов; production min2с правильно подавил событие.
Исправляется изоляция только тестового slot8; guards/privacy/runtime не ослабляются.
До нового exact-source общего CI статус TEST/APK/PUBLISH остаётся OPEN.


## 04.12.2026 — FIELD3.6.7 и продолжение всех доработок3.6.8

USER «Дорабатывай все» относится к [новому разбору](docs/diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_7_2026_12_04_RU.md).
Дополнительно USER подтвердил карты на обоих экранах. Поэтому transparent /
not_ready поверхностей не является полевым отказом отображения: открыта
достоверность диагностики выборки/готовности. Пользовательского маршрута в
последних3.6.7 нет; активная табличка по этим запускам не принята и не отклонена.
ANCS подключается с первой попытки, но один NS→popup10.833с и store lock646мс;
Sprut DNS20.046с при validated network и auth guard retries; Music PLAYING при
неклассифицированном online-result. Старые ANR/crash не приписываются3.6.7.

[План/гейты до реализации](docs/tasks/2026-12-04-improvements-368.md) применяет
прежние ANCS/NOTIF/NATRO031/NAV/MAP/CARD/MUSIC/DIAG/REL/BASE и backup условия.
Новых canonical ID/отмен нет. Natro3.6.8/code208021401, Navigator3.6.8/code739564645;
Music6/code24026527 только при изменении мода. Previous3.6.7/Music5, подпись/данные/
права/штатные guards сохраняются; полный FIELD и restore OPEN. SOURCE/TEST/APK/
PUBLISH нового кандидата OPEN; фактическая3.6.7 не подменяется планом3.6.8.

Продолжение реализации3.6.8: ANCS откладывает optional C5 при активном запросе,
повторное уже сохранённое имя не ждёт store monitor; snapshot каталога исключает
дисковое чтение из monitor. Sprut повторяет только unopened unresolved DNS после
готовности новой default-сети, максимум один не вернувшийся abandoned resolver
на процесс; stale callbacks и команды не переисполняются. Late validation
учитывается отдельно. Системный DNS/TLS/auth slash guard остаются прежними.
MAP observations больше не объявляют нулевую статистику отсутствием карты;
CARD handoff зависит от конкретной готовой и размещённой подсказки, а не optional
счётчика tiles. Музыка6 пассивно разделяет typed creation result и native-applied
queue; scheduling/PLAYING не считаются доказательством режима. Defaults335…400→401,
review трёх owners и101-owner inventory выполнены; форматы/данные прежние.
Профильные replay прошли, полный exact-source CI и новый выпуск ещё OPEN.
Восстановленный [протокол3.6.7](docs/releases/3.6.7/README_RU.md) подтверждает
CI2 и публикацию; прежний отрицательный CI1 сохранён. FIELD остаётся PARTIAL/OPEN.


Первый CI3.6.8/47345450611: Android2743/0failures/errors/skipped и unsigned
assemble PASS; Python362 выполнено,2setUpClass errors,0failures/skipped.
[Сохранён отрицательный протокол](docs/releases/3.6.8/ci-attempts/47345450611.json).
Два старых replay harness не отражали новый String observation API и поля
renderer; исправляются только fixtures, production остаётся прежним. Discovery
подтверждает374 зарегистрированных теста:12 из двух классов не исполнились из-за
setup failures. Native/package/sign/publish этапы не достигнуты. До повторного
полного exact-source CI общий TEST/APK/PUBLISH остаётся OPEN.


## 04.12.2026 — итог выпуска3.6.8

Runtime65e3ae295b64d71b643b90bee38c237d8ae2d8f7, tree342fb90c8bd5fd2e6b45b8463f4058c588b6dddb.
SOURCE/TEST/APK/PUBLISH PASS: CI2/47347898501 —2743 Android и374 Python,
0failures/errors/skipped;525 XML пересчитаны независимо. Первый CI сохранён,
production после него не менялся. Все три APK подписаны прежним singlecert,
API28/v2/v3/zipalign16KiB, exact-source/payload/native restoration, install-over
Natro/Nav3.6.7 и Music5, signature-only reconstruction проверены независимо.
Publisher47351398487 SUCCESS: Natro/Nav release469254929/latest17:16:03МСК,
Music6 release46925455017:15:14МСК04.12.2026, оба тега на runtime выше.
Public manifests/три updater winners/повторное скачивание/подписи PASS.
[Полный протокол и матрица](docs/releases/3.6.8/README_RU.md) закрывают SOURCE/
TEST/APK/PUBLISH профильных ANCS/NATRO031/NAV/MAP/CARD/MUSIC/DIAG/REL/BASE,
не создавая новых canonical IDs. GATE061/096 и прочие физические критерии не
закрываются сборкой. Внешняя DS/DNS/offline причина, slash relay guard, vendor
cold start, PixelCopy mismatch, активный маршрут обоих экранов, установка/
настройки и full backup/power-loss restore на KX11 остаются FIELD OPEN.


## 04.12.2026 — FIELD3.6.8, post-update ANCS и кандидат3.6.9

USER уточнил «Анкс после обновления натро сразу не подключился», затем
«Устраняй все». [Новый разбор](docs/diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_8_2026_12_04_RU.md)
исправляет прежний неполный вывод: два cold READY не отменяют warm silent/133
отказ без READY до shutdown. Music6 подтверждает applied OFFLINE; service FULL
и PLAYING не доказывают интернет/онлайн-очередь. Sprut DNS recovery работает,
но второй network signal может потеряться, пока process budget занят прежним
невернувшимся DNS. Navigator диагностическая версия устарела; endpoint~16с,
active-route FIELD по этим логам неизвестен.

[План3.6.9](docs/tasks/2026-12-04-improvements-369.md) применяет прежние
ANCS/NOTIF/NATRO031/MUSIC-BOOT-MOD342/MUSIC-WAVE-DIAG/NAV/MAP/CARD/DIAG/REL/BASE,
backup условия и открытыеGATE061/096. Новых canonical требований/отмен нет.
Кандидат Natro3.6.9/code208021402, Navigator3.6.9/code739564646, Music7/code24026528.
Previous368/Music6, Helper71/подпись/данные/доступы сохраняются. Exact source CI,
APK и publication проверяются отдельно; vendor/BLE root cause и FIELD OPEN.


Итог3.6.9: SOURCE/TEST/APK/PUBLISH PASS в runtime327ededa8189f2ef9800d7f7ea83a691c3fc1f09,
CI47396753156 —2755Android/383Python,0errors/skips; publisher47399414037 SUCCESS.
[Протокол](docs/releases/3.6.9/README_RU.md) и [приёмка](docs/releases/3.6.9/acceptance-summary.md)
публикуют exact-source/ABI/native-restoration/signature/payload и updater evidence.
ANCS early exact enrolled scan, Sprut deferred DNS budget recheck и Nav diagnostic
format2 подтверждены SOURCE/TEST. Music7 bounded cold grace<=5extra не является
устранением внешнего DNS/backend fault; explicit offline/native cancellation
сохранены. Defaults335…401→402 проверены66migration tests;101owner/2reviewed diff.
Vendorstartup не ускорен; warm reconnect/online race/active route/full restore FIELD OPEN.


## 05.12.2026 — FIELD3.6.9: положительные короткие запуски, recovery ещё не испытан

[Архив и разбор](docs/diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_9_2026_12_05_RU.md):
после обновленияANCS READY безreboot, CONNECTING3.163с, от первого нового
процесса20.451с; дваcold4.429/4.095с без133. Раннийscan не вызван. Music7
дваждыappliedONLINE, grace включилась, но online851/1482мс успевал в прежние5с.
Sprut246devicesONLINE3.977/8.226/8.883с, новыйoccupiedbudget replay не вызван;
keywall5.301с остаётся. Navformat2/module369/rejected0 подтверждены,
coldWINDOWED17.211/16.573с; ROUTE_INACTIVE, physicalpixelsunknown.
НовыхNatrocrash/ANRнет; старые133/offline дообновлений не приписываются369.
ANCS/NOTIF/NATRO031/MUSIC/NAV/MAP/CARD/DIAG: FIELD PARTIAL, без отмен прежних
отказов/гейтов. [Checkpoint](docs/tasks/2026-12-05-field-369-review.md).
Код/APK неизменны; дальнейшие задержки/recovery/fullrestore остаютсяOPEN.


## 05.12.2026 — продолжить исправления запуска и диагностики, кандидат3.7.0

USER «Давай, исправляй все» относится к оставшимся задержкам FIELD3.6.9 и
обсуждённой точечной диагностике. Применяются прежние ANCS/NOTIF/NATRO031,
MUSIC-BOOT-MOD342/MUSIC-WAVE-DIAG/NAV/MAP/CARD/DIAG/REL/BASE и backup правила.
[План до реализации](docs/tasks/2026-12-05-improvements-370.md) уточняет
сохранность начала запуска/перехода версии, причины ожиданий/очереди, CPU и
монотонные метки; bounded async/privacy/opt-in/clear продолжают действовать.
Снимки стека Navigator уже существуют; их дополнение не означает новую
реализацию с нуля или доказанное ускорение vendor init. Ни отсутствие sample,
ни прозрачный readback не доказывают отсутствие видимой карты.

Ничего из функциональных/аппаратных критериев не отменяется; новых canonical ID
нет. Кандидат Natro3.7.0/code208021403, Navigator3.7.0/code739564647,
Music8/code24026529; previous369/Music7, Helper71/подпись/доступы/данные прежние.
Изменения persistent runtime полей требуют backup review; defaults335…402→403
рассматриваются отдельно. SOURCE/TEST/APK/PUBLISH/FIELD OPEN до доказательств.

Реализация кандидата3.7.0: SOURCE и профильные локальныеTEST PASS;
[разбор](docs/diagnostics/STARTUP_FIXES_3_7_0_2026_12_05_RU.md) фиксирует
повторный ANCS cooldown, Music lazylookup и postlookupdeadline, normalpriority
толькоSprut uncachedKDF, NavCPU/samplercoalescing и отдельныйstartup export.
Непроверенныйearlyprewarm не включён; coldNav~17с не объявлен устранённым.
Прежниеfunctional/privacy/storage/route/ATT/PLAY gates сохранены; fullCI/APK/
PUBLISH ещё OPEN.8storageownersreview,101inventory; defaults403/physicalrestore
проверяются раздельно. НовыхканоническихID и отмен требований нет.

Дополнение до выпуска: CI47507229130 выполнил 2804 Android-теста с двумя
отказами нового startup export; выпуск остановлен. Независимый replay выявил
гонку создания общей папки writers, исправляемую повторной проверкой каталога;
Robolectric fixtures отдельно изолируют статическое состояние процесса.
Все пять диагностических writer paths используют общий проверяемый helper.
История startup сохраняется максимум в 7 контрольных точках и при первом READY,
до 8 автоматических попыток; первоначальная запись каждую секунду отклонена
после измерения избыточного IO и не выдавалась в APK. Подробности и отрицательные
результаты сохранены в [checkpoint](docs/tasks/2026-12-05-improvements-370.md).
Дополнительно пересмотрены 4 storage owners (10 различных за весь выпуск),
инвентарь прежний — 101; roots/settings/defaults/schema не расширялись.
Полный повторный CI, APK/PUBLISH и FIELD ещё OPEN; требования не ослаблены.

## 05.12.2026 — итог выпуска 3.7.0

Применены прежние ANCS/NOTIF/NATRO-031/MUSIC-BOOT-MOD342/MUSIC-WAVE-DIAG,
NAV/MAP/CARD/DIAG/REL/BASE и backup критерии. Новых canonical ID и отмен нет.
SOURCE/TEST/APK/PUBLISH PASS: runtime `6f799e88de3f76c0784b44651eed49e029e97502`,
tree `178e07d069aecf6f4dc2fb8c66c4d1b5207e6a05`, CI47509787384 — 2808 Android
и 396 Python, 0 failures/errors/skips. Root пересчитал 531 XML и проверил архивы
Actions, подпись/API28/SDK/permissions/labels/install-over и CI payload всех APK.
Publisher47511195606 SUCCESS; Music8 проверена публично до Natro latest.
Отдельный root readback 13:54:11 МСК снова скачал все три APK, подтвердил source
tags, выбор updater, размеры, SHA и прежний сертификат. [Протокол](docs/releases/3.7.0/README_RU.md),
[матрица приёмки](docs/releases/3.7.0/acceptance-summary.md).

Natro3.7.0/code208021403, Navigator3.7.0/code739564647 и Music8/code24026529
обновляют369/Music7; Helper71 без изменений. ANCS не начинает заново то же
незавершённое окно, Music прекращает просроченный lookup до bind, Sprut меняет
приоритет только на uncached KDF. Startup export ограничен четырьмя сессиями,
7 checkpoints + first READY и8automatic attempts; пять writers используют
race-safe directory check. Проверены 67 migration tests и 10 различных storage
owners при прежнем инвентаре101. Данные, roots/defaults/settings/schema сохраняются.

FIELD не закрыт: ускорение/стабильность на KX11, системные BLE/network причины,
внутренняя загрузка Навигатора около17с, активный маршрут/синяя табличка,
physical install и полный backup/power-loss restore. Сохранены отрицательные
полевые результаты и четыре неудачные CI попытки; ни одна проверка не отключена.

## 06.12.2026 — технический scope кандидата 3.7.1

Ветка release/natro-3.7.1 продолжает опубликованную базу792fa54. Применяются
существующие MAP-017/020/032/033/034/037/038/040/051/054/055/060/062/063/064/
066/067/070/071, CARD-011/017/018/019/020/026, NATRO-031,
DIAG-001/003/004/009, REL/BASE/SETUI и GATE-019/020/026/058/060/063/099/109.
Новых canonical ID и отмен прежних ограничений нет.
[Checkpoint](docs/tasks/2026-12-06-map-placement-fixes-371.md) связывает scope,
критерии и частичные доказательства; [протокол](docs/releases/3.7.1/README_RU.md)
сохраняет отдельные SOURCE/TEST/APK/PUBLISH/FIELD состояния.

Полный primary root участвует в порядке слоёв. Selection и reservation используют
одну геометрию; raw/pending uploads проходят current-owner/identity/epoch/age и
shared-pass проверки. Непоказанная камера не блокирует место, валидный светофор
не удаляется из-за collision. Native события/финиш и ещё показанные live footprints
участвуют в общем проходе до optional alternatives. Composition IPC передаёт
защищённые области, clip/fade и stable mandatory metrics в пикселях конкретного
Surface, без изменения пользовательских настроек. Свежесть полной native команды
отделена от viewport назначения; old-source callback не откатывает новую команду.
Текущая диагностическая сводка Sprut отделяет owner от поздней retired history,
не меняя RPC/TLS/crypto/DNS/retry и не повторяя управляющие команды.

Target Natro3.7.1/code208021404 и Navigator3.7.1/code739564648; Music8/Helper71
прежние. Backup ceiling404 добавляется при прежних defaults/materialize/types,
explicit/unknown/effective значениях;335…403→404, same404 и reject334/405/schema
mismatch покрыты отдельной матрицей без удаления старых тестов. Runtime masks,
upload slots и диагностические owners не становятся переносимым рабочим состоянием.

SOURCE IN PROGRESS: focused Sprut/speed-limit проверки и final review ещё идут.
Промежуточный Python431 PASS; Android2809 получил один отказ старой source assertion,
повтор требует окончательного согласования контракта; migration68/68 PASS.
Статические inventory101/settings48/253/3017/requirements24/449 PASS относятся к
проверенному промежуточному дереву. Они не закрывают full TEST/APK/PUBLISH/FIELD.
Последняя опубликованная пара3.7.0 сохраняет свой прежний статус; новая публикация
требует exact source tree, проверки установочных файлов и независимого readback.

06.12, уточнение готовности SOURCE: реализация выполнена, final review F5 и
runtime freeze ещё ожидаются. Sprut current/history independently reviewed;
focused50/50 PASS. Captured owner для auth/snapshot/cache и WARN futures
защищает current summary от старого completion. Identity-only lease переживает
opt-out, старый in-flight scope блокируется, свежие same-client события после
opt-in разрешены. Рабочие RPC/TLS/crypto/retry/команды и archive policy прежние.
Полный final TEST и exact commit/tree ещё не получены;431 и50 не суммируются.
Новых canonical ID нет; APK/PUBLISH/FIELD остаются OPEN.

06.12, SOURCE final freeze: реализация завершена и независимо пересмотрена.
F5 targeted17 и root geometry4 PASS; planned bounds валидных blink элементов
сохраняются в off-фазе при реальном мигании; исключаются только действительно
неотрисовываемые состояния. Dim standalone arrow при hideWhenInactive=false
и непрозрачные speed-limit circle/ring защищаются независимо от text alpha.
Pre/post-handoff mandatory metrics имеют стабильный future guard; layout и
пользовательские настройки не меняются. Sprut50/50 и peer review PASS; pinned
native API32 declarations PASS, включая WeakReference listener lifecycle.
SOURCE implemented/frozen, pending commit; final full TEST и точный commit/tree
ещё не зафиксированы. Наборы пересекаются и не суммируются. Новых canonical ID
нет; APK/PUBLISH/FIELD остаются OPEN, опубликованный комплект3.7.0 прежний.


## 06.12.2026 — итог source, CI, подписанной пары и публикации 3.7.1

Результат исполнения существующего scope MAP/CARD/NATRO-031/DIAG/REL/BASE/SETUI
и GATE-019/020/026/058/060/063/099/109 из предыдущего раздела. Новых canonical ID,
отмен критериев и новых автомобильных команд нет. Эта запись заменяет только
подготовительные OPEN для SOURCE/TEST/APK/PUBLISH данной3.7.1; FIELD не закрывается.
[Checkpoint](docs/tasks/2026-12-06-map-placement-fixes-371.md),
[матрица по всем областям](docs/releases/3.7.1/acceptance-summary.md),
[протокол и отчёты](docs/releases/3.7.1/README_RU.md).

SOURCE опубликован: e2e830aafb97b7af17cec8dc6d91dfd7cca32296, tree
f103d9de2eca0b5b78d61d5e4f428bcc955102aa, точно совпадающий с проверенным local7709e2e.
CI47663166309/attempt1 SUCCESS: Android2816/532XML и Python452,
0failures/errors/skips. Первые отказы устаревших assertions/fixtures сохранены
в истории; проверки не ослаблены, targeted и полные наборы не суммируются.

APK PASS: Natro3.7.1/code208021404 SHA8813a8824c308c934ec19968151fa78cb0548e34b61dcf1f720cc4349a0eee4e;
Navigator30.3.0 Natro3.7.1/code739564648 SHA52d9be3f428bf813d0dad36017c1b8e0c8480a16fe995cceb3fa29b5b9b01409.
Независимо подтверждены один прежний signer, v2/v3/exactAPI28/zipalign16KiB,
package/version/SDK/permissions/install-over metadata, CI payload/native boundary
и11 фактических DEX checks composition bit17/message23. Music8/Helper71/Bridge
без изменений; для новых правил требуется обновление обеих программ пары.

Сохранены MAP-040, fixed геоточки, independent HUD/cluster, original arrows,
отсутствие дополнительной lower-left карточки и пользовательская компоновка.
Native freshness не зависит от viewport после initial exact binding; собственный
возраст/owner/epoch ресурса не продлевается повторной упаковкой. Stable future
metrics и planned blink bounds не меняют фактический рисунок/фазу виджетов.
Sprut late history отделена от current summary, RPC/TLS/crypto/retry прежние.
Backup335…403→404 проверен68tests при прежних types/defaults/materialize/unknown;
нового сохраняемого состояния нет, физический restore не доказан.

Publisher47665010593 SUCCESS; анонимный public readback подтвердил exact APK
hashes/sizes/signer, latest release471286271 и updater выбор Natro3.7.1 среди45
иNavigator3.7.1 среди17 подходящих manifests. PUBLISH PASS; выпуск опубликован
06.12.2026 в18:11МСК и заменил370 в public latest. FIELD OPEN:
установка, реальные пиксели/метры/handoff, плотная карта, длительная стабильность,
backup/power-loss. Устранение внутренних startup/network задержек не заявляется.

Финальный независимый public download в18:15:40МСК повторно подтвердил обе APK,
source tag, updater45/17, hashes/sizes и stableAPI28/v2/v3. Public inventory:
14assets/13SHA256SUMS, все4931file blobs/modes source archive совпали с f103d9d.
Отдельный aapt review подтвердил88Natro/102Navigator labels unchanged370.
Отчёты включены в протокол371. Legacy report-only navigatorPairRequired=false
не является runtime/updater контрактом совместимости; новыеfeatures требуют
обе3.7.1 и проверены capability17 gate. Immutable release assets не переписаны.


## 06.12.2026 — CARD-026: основная карточка остаётся при подсказке у поворота

Новое прямое решение пользователя заменяет только правило взаимного исключения
основной карточки и готовой подсказки у поворота из уточнений23–26.11 для
CARD-017/018/019/020/026, MAP-033/054. Основная карточка HUD и приборки остаётся
видимой при появлении, загрузке, исчезновении и повторном появлении подсказки
у поворота. Destination readiness больше не управляет видимостью основной
карточки; старые hudVisible/clusterVisible=false по этой причине игнорируются.
Подсказка у поворота сохраняет собственные проверки размещения и актуальности.

Это не отменяет пользовательское отключение элемента, отсутствие маршрута,
проверки routeEpoch/identity/источника, очистку недостоверных или устаревших
данных и использование штатной графики. Источник данных основной карточки
продолжает обновляться независимо от видимости поворота на целевой карте.
Новый нижний левый блок и новые настройки не вводятся. Повторное сообщение
о переключениях в371 означает отрицательный FIELD для прежнего handoff;
ранние SOURCE/TEST/APK/PUBLISH результаты371 сохраняются как история.

Кандидат372: Natro208021405 и Navigator739564649, прежняя подпись и данные.
Связи CARD-011, GATE-035/041/058/060, REL-001…011/013…017, BASE-004/006,
SETUI-004. Проверки: ready/unready циклы обоих экранов и primaryVisible состояний,
обновление метров, отказ старого epoch/identity/invalid source, отмена маршрута,
полный CI и реальные APK/канал. SOURCE/TEST/APK/PUBLISH372 пока OPEN; FIELD OPEN.
[Checkpoint](docs/tasks/2026-12-06-primary-card-persistent-372.md).


06.12.2026, уточнение границ CARD-026 для кандидата372. Замена handoff относится
только к существующей основной карточке и map card, а не к устранению повторного
короткого знака полос у той же точки или к native source validity. В уточнении
02.12 сохраняемый destination visibility guard заменяется лишь в части
подавления по готовой map card; неизвестное имя destination, source/schema/epoch/
identity/ресурсы и пользовательское отключение по-прежнему проверяются.

Зависимость F5: реально рисуемая основная карточка, включая standalone и
composite blue details обоих экранов, входит в protected areas общего placement.
Старое исключение собственной карточки отменяется для постоянного показа;
вместо counterfactual expanded metrics handoff guard защищается текущая область
values/details. Outer bounds нужны при фактическом фоне/обводке, иначе — native
content после availability/alpha guards; прозрачные поля не становятся blocker.
Позиции/размеры пользователя, auto-size, blink/opaque paint и clip/fade сохраняются.
Optional map card уступает защищённой области, не скрывая и не перемещая основную.
MAP-040 и fixed geographic points не ослабляются. Связи MAP-017/032/034, CARD-025,
GATE-007/018/019/020/026/028/063/077 дополняют ранее записанные372 gates.
Семейство CLIP — clipboard, не геометрическое clipping; нового scope CLIP нет.

Проверить actual draw footprint всех вариантов, ready/unready обоих экранов,
legacy false flags, сохранение invalid source/owner/route guards и live metres.
[Checkpoint372](docs/tasks/2026-12-06-primary-card-persistent-372.md) и
[протокол кандидата](docs/releases/3.7.2/README_RU.md) разделяют SOURCE/TEST/APK/
PUBLISH/FIELD. SOURCE IN PROGRESS; final TEST/APK/PUBLISH372 и FIELD OPEN. Новых
canonical ID нет. Новое правило не доказывает устранение самостоятельной потери
источника/владельца и не является заявлением об исправлении crash/ANR.

06.12, кандидату372 перед source commit: producer/parser и F5 реализованы локально;
core Python16, F5 Python18 и Android StockCard10/Diagnostics7/Backup69 PASS.
Readiness cycles и actual paint masks проверяются раздельными наборами, не одним
аппаратным end-to-end тестом; наборы не суммируются. Review/freeze/commit/tree
ещё ожидаются. Полный exact-source TEST/APK/PUBLISH372 и FIELD OPEN.

06.12, итоговый независимый review372 producer/parser/F5 PASS; SOURCE реализован
локально и готов к фиксации commit/tree. Actual draw regression дополнен проверкой
непустой видимой road row: один unitColor при скрытой/пустой дороге не создаёт
фантомный obstacle. Целевой набор F5 остаётся18PASS. Полный TEST/APK/PUBLISH372
и FIELD OPEN; новых требований и ослабления source/visibility guards нет.


## 06.12.2026 — итог SOURCE/TEST/APK/PUBLISH 3.7.2

Результат выполнения существующей поправки CARD-026 и её CARD/MAP/REL/BASE/SETUI
зависимостей; новых canonical ID и отмен source/epoch/identity/ресурсов нет.
Public source dfc94a7b4da30d9a8e5d2dec2ddf6763c261767c, tree
e48c640589af5ff030f76162c4439e159bcb1612 точно совпал с reviewed local c46fdbd.
SOURCE PASS. [Протокол](docs/releases/3.7.2/README_RU.md),
[checkpoint](docs/tasks/2026-12-06-primary-card-persistent-372.md),
[пообластная матрица](docs/releases/3.7.2/acceptance-summary.md).

TEST PASS: CI47673337191/attempt1 на exact public tree,2818Android/532XML
и454Python,0failures/errors/skips. Проверены CI archive hashes и11actual unsigned
DEX pair checks; candidate явно требует Navigator372/code739564649. Прежние
частичные core16/F5 18/Android10+7+69 не суммируются с полными тестами.
APK PASS: подписанная пара независимо проверена. Natro SHA256
245a5927c2ebff5adaaa49b96c7952ed4cc38e58b4961e8d9e4566b7b754ad04,
Navigator SHA256 e57c3c00cd349bda4f6ed1d7fa0acab5b4dff5d81fa4f0270896ff7aab83a0eb.
Package/version,88+102labels, SDK/permissions, один прежний signer, v2/v3/API28/
zipalign16KiB, embedded source dfc94a7b/CI payload/native boundary и11signed DEX
pair checks PASS. Publisher47674797134 SUCCESS, release471357100/source dfc94a7b
опубликован06.12.2026 в19:46МСК. Анонимный readback подтвердил обе APK hashes/sizes/
cert/API28/v2/v3; updater выбрал Natro372 среди46 и Navigator372 среди18 manifests.
PUBLISH PASS:372 заменил371 в public latest. FIELD OPEN.

Основная карточка сохраняется при map readiness и legacy destination flags,
если source актуален и элемент включён. Painted card areas обоих экранов
защищены; current metrics заменяют handoff future guard, прозрачные поля не
блокируют карту. Source/owner loss, длительная стабильность, реальные pixels/
метры, установка и full backup/restore не объявлены принятыми.

Public inventory372:14assets/13SHA256SUMS; source archive
3e6ccf666648637beda2611c29e5f48c9f4530d3e3aad7165f1f740354d1582d,50589285bytes,
все4954file blobs/modes совпали с exact tree e48c640. Неизменяемые release assets
сохранены; source/CI/publisher имеют отдельные идентичности в протоколе.

Повторный независимый anonymous download372 в19:50:30МСК подтвердил фактически
скачанные APK, точные hashes/sizes/versions, cert/API28/v2/v3 и updater46/18.
[Final provenance](docs/releases/3.7.2/provenance.json) связывает public source,
CI, signed pair, publisher, independent readback и inventory; FIELD остаётся OPEN.


## 06.12.2026 — FIELD 3.7.2: основной HUD принят, source gaps открыты

[Отчёт](docs/diagnostics/PRIMARY_CARD_FIELD_3_7_2_2026_12_06_RU.md) и
[checkpoint](docs/tasks/2026-12-06-field-372-review.md) уточняют CARD-017/018/019/020/026,
MAP-033/054, NAV-019/020/021, NATRO-031, DIAG и связанные GATE-058/060.
Новых ID, замены политики и runtime/settings/APK нет; прежний выпуск372 сохранён.
В текущем сеансе нет destination/source-hidden, HUD принимает и подаёт карточку
при изменениях map readiness. После route reset остаются source gaps около40/86с;
собственные потери proof у поворотной карточки и cluster physical draw OPEN.
Пользователь не отслеживал состояние карточки основного Navigator в этот момент:
сравнение UNKNOWN. Event-only повторное получение full command и primary proof
требуют дальнейшей проверки; потеря callback как причина не доказана. Старый
манёвр через reset не сохраняется. FIELD PARTIAL; физические/30мин gates OPEN.
Warm Navigator/Sprut и применение app mask наблюдаются; новой crash/ANR нет в
сохранённых данных. ANCS не READY, текущий Music mode неизвестен. Старые сеансы
отделены; частные журналы/provenance не публикуются. Это результат исследования,
а не аппаратная приёмка, исправление или новый выпуск.


## 06.12.2026 — продолжить доработки после FIELD 3.7.2, кандидат 3.7.3

Пользователь: «Доделывай все». До реализации записан
[scope/checkpoint](docs/tasks/2026-12-06-source-recovery-373.md): восстановление
полного актуального native источника после reset, устойчивость turn proof,
повторная проверка общей композиции и ограниченная недостающая диагностика.
Health/ANCS исправления включаются только с конкретным основанием и regression.
Уточняются существующие CARD/MAP/NAV/ANCS/NATRO/DIAG/REL и связанные gates;
новых ID нет. Постоянная основная карточка CARD-026, epoch/identity/freshness,
штатные ресурсы, MAP-040, геоточки и пользовательские настройки сохраняются.
Кандидат373: Natro208021406, Navigator739564650; Music8/Helper71 прежние.
SOURCE IN PROGRESS; TEST/CI/APK/PUBLISH/FIELD OPEN. Последняя выпущенная пара372.
Конкретная причина FIELD задержек не объявляется доказанной до воспроизведения;
прежние отрицательные результаты и UNKNOWN сравнения экранов не стираются.

Уточнение scope373 до freeze: воспроизведены pending-owner shadow и несовпадение
проекции с предыдущим GPU-кадром. Исправления сохраняют exact binding/freshness,
TTL/two absences и route reset; безопасного passive full getter нет, reset без
новой команды остаётся OPEN. Добавляются bounded source/composition diagnostics
и раздельные standalone/composite counters приборки, без смены renderer policy.
Phone journal до initialize терял записи и ошибочно считал disk failure без IO:
очередь и operation/class/elapsed diagnostics исправлены без новых roots/settings.
Пользователь уточнил: Helper не был запущен или открыт. Его отсутствие ожидаемо;
ANCS с работающим Helper не проверен,133 не объявлен исправленным. Helper71 прежний.
Targeted core24, observer/composition34, cluster diagnostics30 и health/migrationv2 88 PASS; первая
startup fixture isolation failure сохранена. Inventory101 и release-preparation
проверки PASS. Финальные review/full CI/APK/PUBLISH/FIELD OPEN; наборы не складываются.

В core дополнительно воспроизведён sticky-invalid после единичной decode ошибки:
валидность восстанавливается отдельно успешной заменой maneuver+aux/lanes/signs/
following, не onChanged. Latest full attempt сохраняет приоритет; fallback только
к already-bound exactcurrent свежему owner при обоих primaryVisible. Четыре
regression cases FAIL на baseline/PASS на кандидате. Первая composite fixture
ошибочно ожидала dispatch route summary, где details штатно выключены: fixture
исправлен без renderer policy change, итог30 PASS. Финальный review ещё OPEN.

Независимый core/observer review PASS. До общего freeze дополнительно разрешено
исправление MAP-017/033/034/054: пустое прозрачное место иконки composite info
не должно быть obstacle; baseline FAIL воспроизведён, защищаются actual painted
background/bitmap bounds без изменения metrics/layout. В новом composition
reporter устраняется reentrant disconnect до commit маски и изолируется throw.
Оба финальных regression/review ещё OPEN; это не причины конкретного FIELD эпизода.

До production правки зафиксировано ещё одно узкое исправление существующих
CARD-013/017, GATE-041/058: отдельный live NAV_MANEUVER_ARROW приборки не должен
рисовать semantic fallback или брать legacy bitmap при включённых, но недоступных
актуальных native commands. Применяется прежний original-only контракт как у HUD;
semantic preview редактора и отдельный LANES не меняются. Исходные требования
и история проверены, отмены не найдено; новых ID/дизайна/настроек нет. Targeted
regression и review этой добавки OPEN до общего SOURCE freeze.

Итог373 перед commit: SOURCE implemented / READY_FOR_FREEZE, независимый review
всех изменённых production slices PASS. Core24, observer/composition35, app36
и health/migration88 targeted PASS; наборы не складываются. App36 включает
17actual view+7diagnostics+3journal+9state. Arrow baseline17/3FAIL сохранён;
live original-only guard и actual aspect-fit protection исправлены, editor preview
и отдельный LANES прежние. CLUSTER-025/GATE-064 остаются связанными критериями.
Source-level порядок shared placement и app collector/publisher/draw routing
сверен; полной исторической инвентаризации/физической приёмки это не означает.
Ранние SOURCE/review OPEN выше относятся к подготовке и заменены этим итогом.
Targeted TEST PARTIAL; полный exact-source TEST/CI/APK/PUBLISH/FIELD OPEN.
Reset без новой полной native команды и40/86с FIELD gaps не объявлены закрытыми.


## 06.12.2026 — итог SOURCE/TEST/APK/PUBLISH 3.7.3

Результат существующего scope CARD/MAP/CLUSTER/DIAG/REL/BASE/SETUI и связанных
gates; новых ID/замены постоянной main-card policy нет.
[Протокол](docs/releases/3.7.3/README_RU.md),
[checkpoint](docs/tasks/2026-12-06-source-recovery-373.md),
[матрица](docs/releases/3.7.3/acceptance-summary.md).
Public runtime57d9b57c3e939b7bd46e00c0e3ee10e4aba64457 /
tree57311630e7051f0a77f8e8160290de0ce18cd765; source и независимый review PASS.
Исправлены reproduced pending-owner/sticky-invalid, projection/GPU capture,
painted-only footprint и live original-only arrow, pre-init phone journal;
добавлена bounded source/composition/composite telemetry. Guards/MAP-040/
fixed points/settings/epoch и editor preview/LANES сохраняются.

TEST PASS: CI47681056169/attempt1 на exact tree,2840Android/534XML и466Python,
0failures/errors/skips. Initial local466/1failure на2ad8fdb1/tree57425395 сохранён:
только replay fixture dependency исправлена без production/assertions change,
isolated1/full retry466/CI466 PASS. Targeted наборы не суммируются.
APK PASS: stable signed Natro293fc654ecdc680bbd7a5d113eff92cc407f97415c85fda4054d8ac99a05f26d
и Navigator6a7870db31a7a56ecc17cc86acbd39bda52783a1ae00e7f3e35bd5faeff92834.
Package/version/labels/cert/API28/v2/v3/zipalign/embedded source/CI payload/
native boundary,32API declarations и11actual pair checks независимо PASS.

Publisher47682372543 SUCCESS, source57d9b57/release471411619,21:01МСК.
Publisher anonymous updater47/19 и exact APK download PASS; inventory14assets/
13checksum entries и sourcearchive4983file blobs/modes exacttree PASS.
Повторный independent anonymous download21:05:40МСК подтвердил exact signed
APK/cert/API28/v2/v3/version/updater47/19 и совпал с publisher targets.
PUBLISH PASS; source archive SHA256
2a60d542cbb912d9900a6b31b6bd0ffa3d0dc0c75e61b332b1371079aeb5cdc0,50654233bytes.
[Final provenance](docs/releases/3.7.3/provenance.json) связывает reviewed receipts
в документационном пакете; remote readback самого пакета проверяется отдельно.
FIELD OPEN: reset без новой полной native команды, прежние40/86с gaps, pixels/
метры/плотная композиция/30мин, установка и restore. Helper не запускался/не
открывался: ANCS с работающим Helper не проверен,133 не объявлен исправленным.


## 07.12.2026 — FIELD 3.7.3: потеря primary source при переходе к табличке на карте

Результат исследования существующих CARD-011/017/018/019/020/026, MAP-033/054,
NAV-019/020/021, NATRO-031, DIAG и GATE-035/041/058/060. Новых canonical ID,
замены функциональных правил и production изменений нет. Пользователь сообщил
исчезновение основной карточки HUD, когда основной Navigator переносит подсказку
к повороту, ещё отсутствующему на HUD. ANCS исключён по прямой просьбе.
[Отчёт](docs/diagnostics/PRIMARY_CARD_FIELD_3_7_3_2026_12_07_RU.md) и
[checkpoint](docs/tasks/2026-12-07-field-373-review.md) сохраняют доказательства
и границы. Частный архив/точные времена/идентификаторы поездки в Git не публикуются.

Пара373 подтверждена;11присутствующих каналов bytes/SHA PASS. В двух последних
сессиях есть primaryVisible=HIDDEN, остановка полного setter, превышение1500мс,
COMMAND_STALE и SOURCE_HIDDEN обоих consumers. Eligible/complete owner сохранён,
invalidFields=0/pendingCompetitor=false в рассмотренных stale-эпизодах. Новые
full setters либо подтверждённый route_balloon восстанавливают источник. Между
сохранёнными PARSE hidden/accepted есть интервалы около7,18с и13,39с; это не
непрерывный pixel trace. В одном случае основная карточка отправлена на draw
примерно на408мс раньше готовности map card HUD; безусловный viewport gate не
доказан. Revision_changed означает отсутствие pixel hit на изменившейся ревизии,
а не автоматический отказ любого положительного совпадения. Конкретный источник
первичного mismatch и безопасный путь непрерывных данных остаются OPEN.

Cold Nav window около14,76с, Sprut ONLINE initial/replacement11,14/6,57с,
Music native ONLINE применён; причинность startup wall−CPU ожиданий не установлена.
Старые crash/ANR и ранние3.7.2 события отделены; новой crash/ANR не подтверждено.
Writer counters без новых disk failures/drops, фоновые cache writes не доказывают
общую остановку. ANCS не оценивался. SOURCE — анализ существующего кода; новых
TEST/APK N/A, FIELD по непрерывности отрицательный, остальная приёмка OPEN.
Прежние SOURCE/TEST/APK/PUBLISH373 PASS не отменены и не закрывают этот FIELD отказ.
Следующее исправление требует regression primary→map при независимых viewport,
актуальной дистанции/identity, reset/отмене/соседних манёврах; TTL/старый bitmap
не продлеваются без установленного валидного источника.


## 07.12.2026 — поправка к разбору 3.7.3: ANCS не следовало исключать

Пользователь уточнил, что ANCS тоже требовалось проверить. Предыдущие утверждения
в записи07.12 «ANCS исключён по прямой просьбе»/«ANCS не оценивался» описывают
первый неполный анализ; приписывание исключения пользователю было ошибкой
трактовки ассистента. Исправляется именно область анализа, ничего из требований
ANCS не отменяется. Старый текст сохранён как история ошибочного вывода;
рабочие README/current/report/checkpoint исправлены и связаны с
[ANCS-дополнением](docs/diagnostics/ANCS_FIELD_3_7_3_2026_12_07_RU.md) и
[checkpoint](docs/tasks/2026-12-07-ancs-373-review.md).

По тому же архиву373 post-update наблюдение около99,03с не достигло READY:
два status133 примерно через30с на разных wrappers, по одному ограниченному
post133 reassert с8сбюджетом, затем teardown/drain и новые владельцы; третья
попытка завершилась radio-off. Короткий первый процесс показывал только ожидание
cleanup gate; причина его окончания неизвестна. Следующая сессия не начислила
повторные полные8с. В двух последующих cold sessions подтверждены настоящий
DELIVERY_READY примерно за12,46/10,99с от process marker, subscriptions, decoded
notification attributes/accepted/mirror submission и Helper proof/telemetry.
Возраст двух notification events около1,80/1,26с не равен чистой BLE задержке;
mirror submission не доказывает физические pixels.

Прежнее сообщение об отсутствии Helper из разбора06.12 относится к прежнему
архиву и не переносится на эти успешные сессии. Поздний success не закрывает
post-update failure; общий133 не доказывает ни iOS/Helper, ни старого системного
владельца. В исходном пути запуска установщика нет явного ANCS quiesce/drain ack,
а8сgate не измеряет native release; это направление проверки, не доказанная
причина133/регрессия373. Сохраняются ANCS-001/002/003/005/006/012/013/014/015,
GATE-061/096, DIAG и REL-008/011/013/014; новых ID/production/APK нет.
SOURCE — read-only анализ, TEST/APK нового исправления N/A. FIELD PARTIAL:
отрицательный post-update, положительные cold подключения в пределах bounded
retention, причина133/длительная стабильность/аппаратная приёмка OPEN. Старый
ledger prefix сохранён, точные частные времена/идентификаторы/raw logs не публикуются.


## 07.12.2026 — продолжить исправления после FIELD 3.7.3, кандидат 3.7.4

USER «Исправляй все» разрешает [состав 3.7.4](docs/tasks/2026-12-07-improvements-374.md):
ANCS-001/002/003/006/012…015 и UPDATE-CENTER-349 — передача управления установщику
после ограниченного завершения и drain, исключение параллельного старта, возврат
после отмены; CARD-011/017/018/019/020/026, MAP-033/054 — первичная привязка
native источника при отставании GPU, свежие метры независимо от HUD viewport.
Общая placement/health ревизия сохраняет реальные protected areas, MAP-040,
геоточки, текущие настройки, штатную графику, source age/identity/epoch.
Новых canonical ID и замен функциональных требований нет.

Применяются прежние GATE-035/041/058/060/061/096, DIAG, NATRO/NAV и REL/BASE.
Нельзя заменять источник продлённым TTL старой картинки либо восстановление
Bluetooth сбросом радио/пары. Причина native 133 пока неизвестна. Новый pre-install
код не исполняется в старой 3.7.3 при первой установке 3.7.4; это ограничение
сохраняется явно, новый handshake не выдаётся за закрытие post-update FIELD.
Номера кандидатов 208021407/739564651, Music 8 и Helper 71 прежние.
SOURCE IN PROGRESS; полный TEST/APK/PUBLISH и FIELD OPEN. Последний выпущенный
комплект 3.7.3 не подменяется кандидатом. Прежние отрицательные результаты сохранены.


## 07.12.2026 — выпуск 3.7.4: подтверждённый программный результат, FIELD открыт

Итог разрешённого «Исправляй все» и [состава 3.7.4](docs/tasks/2026-12-07-improvements-374.md).
Новых canonical ID, изменений пользовательской геометрии и отмен требований нет.
Этот результат заменяет только прежние SOURCE/TEST/APK/PUBLISH OPEN кандидата;
отрицательные FIELD 3.7.3 и ограничения GATE-058/060/061/096 сохраняются.
[Матрица по требованиям](docs/releases/3.7.4/acceptance-summary.md) учитывает
CARD/MAP/ANCS/UPDATE-CENTER/NAV/NATRO/DIAG/BASE/REL и связанные gates.

SOURCE PASS: public runtime `bb0e35382c3ca50f98174095c0b980aa173036db`, tree
`cec4d6a2a56efe34ebf20821d6566acb8046bdee`. Production ранее заморожен в
`3e94b5bc8a02d996a6a024547371b057bc5a5222`; последующий commit меняет только
FileProvider fixture isolation. Первый CI47761905377: 2865 Android tests,
1 fixture failure, 0 errors/skips; Python-stage не запускался, 502 local PASS —
отдельный прогон. Повтор CI47762843695 SUCCESS: независимо пересчитаны 539 XML /
2865 Android, отдельный report подтвердил 502 Python; оба набора без ошибок и
пропусков. Успех не стирает первый отказ и не складывает focused tests с общим CI.

APK PASS: Natro3.7.4/code208021407 и Navigator30.3.0 Natro3.7.4/code739564651,
+1 к предыдущей паре. Прежний stable signer, exact API28/v2/v3/zipalign,
package/labels/SDK/permissions, install-over metadata и CI payload проверены
непосредственно по signed APK. ANCS7classes/18DEXchecks, card13gates/32nativeAPI
и11actual protected-area pair checks PASS. Music8/Helper71/HUD Speed Bridge прежние.
[Протокол и hashes](docs/releases/3.7.4/README_RU.md) сохраняют точные свидетельства.

PUBLISH PASS: publisher47765412885, commit
`d38d3b5e17044ec1fd3b34ce636182b7f3b714e7`, tree
`f4ef120e56babcc72342d094c21ce1115ec70818`; release471901498/tag natro-v3.7.4
указывает на exact runtime. Опубликовано 09:41:06 МСК, draft=false/prerelease=false,
latest подтверждён. 14 public assets и13SHA256SUMS независимо сверены с artifact
bytes; анонимный public readback обоих APK/updater48/20 PASS. Независимое анонимное
скачивание source archive подтвердило все5028files/modes exact tree без лишних
и пропущенных. Последующие docs commits не меняют runtime/APK/source archive.

CARD-011/017/018/019/020/026, MAP-033/054: основная синяя карточка остаётся и
получает текущие метры источника на главном Навигаторе независимо от появления
поворота на HUD/приборке. Дополнительная табличка не является причиной hide.
Ограниченная история текстур помогает первому точному proof; свежая команда
берётся из проверенного текущего owner. История не является proof и не продлевает
TTL. Семантическая смена стрелки/дороги/полос/указателей сбрасывает привязку;
одинаковые setters и изменения дистанции её сохраняют. Поздний proof старого
поколения не подменяет новое. Полностью одинаковая структура при native reuse
до обновления Guidance остаётся неразличимой границей; физическая непрерывность
и все возможные мерцания не объявлены доказанными.

ANCS-001/002/003/006/012…015, UPDATE-CENTER-349: process-only admission pause,
реальная остановка controllers и exact drain reservation перед собственным
installer; max10с preparation/2сdrain, возврат по результату, guards на отмену,
ошибки, rebind и поздние callbacks. OnResume/таймер не считаются завершением;
при отсутствующем OEM result reservation сохраняется. Production Route A,
без сброса радио/пары и смены Helper; enrollment/experimental B не выдаются за
остановленные. Первый3.7.3→3.7.4 использует старый updater; новый preflight
действует для последующих встроенных обновлений из3.7.4, внешний installer
его не исполняет. Native133 и аппаратное восстановление без reboot OPEN.

Общая placement/health ревизия не выявила дополнительного воспроизводимого
дефекта;55replay/8layer-order PASS, геометрия/настройки/слои прежние. Sprut/Music
ONLINE не закрывают cold Navigator startup около15с, asyncIO и длительную
устойчивость. Backup ceiling406→407 сохраняет данные/defaults/unknown и прежние
101owners, новых roots/schema нет; migration tests PASS. Физические pixels/метры,
плотные развязки/zoom/tilt,30мин с/без маршрута, ANCS, установка поверх,
полный backup/restore и power-loss остаются FIELD OPEN. Ключи и частные логи
в публикацию не включаются; прежний ledger prefix сохранён.

Второй [независимый анонимный public readback](docs/releases/3.7.4/independent-public-channel-verification.json)
в 09:45:17 МСК повторно подтвердил latest/tag/runtime, updater48/20, SHA/size
обоих скачанных APK и exact API28/v2/v3/stable signer. FIELD остаётся OPEN.


## 07.12.2026 — FIELD 3.7.4: ANCS восстановился, первый источник карточки ещё теряется

Результат нового запроса «Посмотри новые логи»; новых canonical ID, production,
настроек, версий и APK нет. Применяются прежние CARD-011/017/018/019/020/026,
MAP-033/054, ANCS-001/002/003/005/006/012…015, NAV-019/020/021, NATRO-031, DIAG,
REL-008/011/013/014 и GATE-035/041/058/060/061/096.
[Разбор](docs/diagnostics/FIELD_3_7_4_2026_12_07_RU.md) и
[checkpoint](docs/tasks/2026-12-07-field-374-review.md) сохраняют archive hash,
line references и ограничения. Частные времена, IDs и сырые журналы не публикуются.

Пара 3.7.4 подтверждена в новых сессиях; 11 content channels bytes/SHA PASS.
После route epoch reset fixed COMMAND_PENDING и native bindings0/awaiting proof
сопровождаются 8 сохранёнными batches / 50 pixel mismatch. Между false/ACCEPTED
19,108 с; это подтверждает длительное ожидание source, но не точную физическую
длительность отсутствия. Historical trials0 не устанавливает причину mismatch.
После binding main ACCEPTED опережает HUD replacement readiness на 351 мс;
безусловный viewport gate не доказан. В коротком переходе recorded hidden есть,
но через 95 мс producer уже имеет current route_balloon при обоих replacement
false. Sampling 2000 мс подавляет даже смену состояний: разница 2 с не является
pixel gap, rollback после proof и ожидание callback7 не доказаны. CARD FIELD
по непрерывной готовности первого источника отрицательный/OPEN; причины mismatch
и физические pixels/метры OPEN. Freshness/identity/epoch и запрет старой стрелки
не отменяются. Primary UI в момент каждого mismatch отдельно не подтверждён.

ANCS после первого перехода из 3.7.3 сам дошёл до DELIVERY_READY и notification
submission без reboot: 57,655 с от первого нового процесса, 50,637 с от второго.
Внутри: 30,018 с до native133, один 8,050 с reassert, 2,623 с drain/retry, затем
3,692 с нового connect/discovery/proof/subscriptions. 8 с deadline срабатывал,
сохраняя тот же positive-client-if wrapper; потеря таймера не подтверждена.
Descriptor14 преодолён retry примерно через 1 с. Два cold boot дали доставку за
12,161/10,616 с от процесса; Helper отвечает. Это положительный observed recovery,
не доказательство причины133, длительной стабильности или нового preinstall
handoff: установку запускала 3.7.3. GATE-061/096 и физические popup pixels OPEN.

Cold Navigator command→trusted bridge 16,175/14,043 с, first surface 19–22 с;
причина и physical appearance не установлены. Sprut replacement ONLINE246 за
4,775/5,271 с, от initial connect 6,439/9,210 с; поздний DNS старого connection
не заменил current ONLINE. Отдельный DNS отказ до обновления (6 попыток / 142,869 с)
не приписывается 3.7.4. Music ONLINE queue/playback progress подтверждены.
Нового crash/ANR нет в сохранённом окне; QNX и физические нажатия не проверены.
Current drops/errors0 не означает отсутствия всех потерь: repair двух хвостов
удалил 3600 байт; bounded retention, неатомарный export и sampling ограничивают выводы.

SOURCE — read-only анализ; TEST/APK нового исправления N/A. Прежние SOURCE/TEST/APK/
PUBLISH 3.7.4 PASS и runtime bb0e3538 сохраняются; новый FIELD не закрывается старым
CI. Функциональные правила не заменяются: уточняется только состояние приёмки
после выпуска. Исходный ledger prefix и прежние отрицательные результаты сохранены.


## 07.12.2026 — FIELD 3.7.4: повторные structural reset после привязки

Дополнительный архив SHA-256
`758b35939b7375f6ff2fa16d59836b5c1906640c3e0097134eaef791c12bc3dc`,11каналов
bytes/SHA PASS, продолжает прежний boot. [Разбор](docs/diagnostics/FIELD_3_7_4_EXTENDED_2026_12_07_RU.md)
и [checkpoint](docs/tasks/2026-12-07-field-374-extended.md) дополняют CARD-011/017/
018/019/020/026, MAP-033/054, DIAG и GATE-035/041/058/060; функциональных замен,
новых canonical ID и runtime/APK нет. Пользователь подтвердил, что штатная
подсказка оставалась видимой при исчезновениях нашей; точная покадровая привязка
неизвестна. Это отдельное USER свидетельство, а не результат pixel capture.

Первая привязка после reset снова задержана:около26,93с между поздними PARSE hidden/
accepted при repeated bindings0; ранний fixed работал, поэтому весь48,5с период
ожидания нельзя считать пустым экраном. После initial proof main принят раньше
готовности map replacement. Две поздние matched_history подтверждают частичную
работу истории, но не устраняют причину первоначальных mismatch.

Новое: после первого принятия одного LEFT сохранены7HUD hidden/7accepted и
14SOURCE_COMMAND_UNAVAILABLE с bindings1/structural_reset. Путь кода отклоняет
несовпавшую association generation раньше image/freshness checks: false-флаги
stale/changed_image не доказывают свежесть и неизменность bitmap. Счётчики
агрегируют текущий набор sources; их дельта не равна сбросам выбранного owner.
Конкретное поле/его setter неизвестны; binding_changed тоже проверяет весь
набор sources. Нельзя безусловно отключать guard или продлевать старые данные.

Текущий ANCS продолжает READY/доставку, Sprut RPC и Music progress положительны;
новой установки/холодного запуска нет. Прежние ANCS GATE-061/096 и NAV startup
не закрыты. Новых crash/ANR в сохранённых каналах нет; retention/sampling остаются
ограничениями. SOURCE/read-only; TEST/APK нового исправления N/A; прежние
SOURCE/TEST/APK/PUBLISH374 PASS сохраняются, FIELD непрерывности отрицательный/OPEN.
Следующий шаг — установить field-specific причину структурных ревизий и отдельно
первый proof, сохранив freshness/owner/route/identity и оригинальную графику.


## 07.12.2026 — исправить выявленные проблемы и подготовить выпуск 3.7.5

USER поручил исправить все выявленные проблемы и опубликовать обновление.
[Состав375](docs/tasks/2026-12-07-improvements-375.md) продолжает существующие
CARD-011/017/018/019/020/026, MAP-033/054, ANCS-001/002/003/006/012…015,
UPDATE-CENTER-349, NAV/NATRO-031/DIAG, REL/BASE и связанные аппаратные gates.
Новых canonical ID и функциональных отмен нет. Рабочая ветка release/natro-3.7.5
от local docs cb48b48; опубликованный runtime374 bb0e3538 прежний. Отдельное
USER наблюдение видимой stock подсказки не равно покадровому capture.

CARD: исследовать и устранить воспроизводимые повторные structural resets
уже найденной связи и отдельную задержку initial proof; сохранить freshness,
route/owner/identity и запрет чужого/устаревшего знака. ANCS: bounded recovery,
sole-owner/drain/generation и исходное сопряжение; native133 причина остаётся
неизвестной. NAV/startup/health: правки только по доказанным собственным дефектам;
не выдавать новую диагностику за ускорение или аппаратное устранение.

Кандидат Natro3.7.5/208021408, Navigator3.7.5/739564652. Music8/Helper71/HUD Speed
Bridge прежние, если отдельный доказанный scope не потребует уточнения. Стабильная
подпись, exact source/CI, actual APK/native boundary, previous374 compatibility,
полный channel/readback и backup/defaults review обязательны. Прежние отрицательные
FIELD и неизвестные системные причины сохраняются. [Протокол кандидата](docs/releases/3.7.5/README_RU.md)
и [матрица](docs/releases/3.7.5/acceptance-summary.md) пока не содержат результатов
freeze/CI/APK. SOURCE IN PROGRESS; TEST/APK OPEN; PUBLISH BLOCKED автоматической
проверкой внешней записи несмотря на поручение пользователя, локальная подготовка
продолжается. Повторный запрос относится к конкретному подготовленному payload;
обход блокировки другим внешним каналом не выполняется. FIELD OPEN.

Промежуточный SOURCE375: bounded raw restoration требует нового pixel proof;
selected primary owner защищён при cap8. Дробный sweep3 и opaque-edge prefilter
устраняют два воспроизводимых software mismatch без изменения pixel tolerance,
fullscan cap4, identity/route/freshness/ambiguity. CARD43 и proof/matcher6 focused
tests PASS, финальные независимые reviews ещё идут. Это не доказательство точной
native/C++ причины всех FIELD374 resets/mismatch; аппаратная CPU цена OPEN.
ANCS synchronous false/exception при exact owner/registration получает прежний
bounded failure reducer раньше, accepted8с/drain/lease/budgets сохраняются:
36 focused tests и независимый review PASS. Startup positive resource-ID cache
и bounded consumer diagnostics:6replays/23JUnit и reviews PASS, без обещания
устранить весь cold startup. Version/packaging/defaults review PASS, inventory101
PASS; Android backup regression/общий TEST/APK ещё OPEN. Подробности и отдельные
ограничения — в [checkpoint375](docs/tasks/2026-12-07-improvements-375.md).
Частичные наборы не суммируются с полным CI, SOURCE freeze пока не выполнен.

Заключительный локальный результат375: все профильные независимые reviews PASS,
включая structural/capacity и дополнительный matcher. Полный Python discovery
520/520 PASS,0failures/errors/skips,171.755s; final Navigator javac+D8 после всех
production edits PASS, classes19 SHA256
`ba5a829acd6fa90cdee29a92a07d22c75a1ac6f5fa0795fbeeec468d210c48dc`.
[Локальные JSON/log и границы](docs/releases/3.7.5/local-verification.md) сохранены
до freeze, не названы CI/APK evidence. SOURCE реализован/reviewed и готов к
фиксации commit/tree. Полный Android CI, backup Robolectric regression, actual
signed pair и публикация ещё OPEN/BLOCKED; FIELD причины/CPU/restore остаются
OPEN. Промежуточные failures и отрицательные FIELD сохранены, targeted counts
не добавлены к520. Фиктивных source SHA/run IDs не создано.


## 07.12.2026 — 3.7.5: исходники опубликованы, полный CI запущен

USER поручил завершить ранее разрешённый выпуск. REL-007/009/010/013 и
существующие CARD/ANCS/NAV/DIAG/BASE уточняются только фактическим статусом;
новых canonical ID и функциональных замен нет. Исторические формулировки
SOURCE freeze OPEN и внешней записи BLOCKED в предыдущем разделе сохранены,
но для текущего source/CI заменяются приведённым результатом.

SOURCE опубликован в `release/natro-3.7.5`:
`9ceb48ed57304c65669dda9e1aa14e04387575a6`, tree
`6fbdbc432355d5c5eed97281c42fe847e15d2e83`; удалённая ветка/дерево проверены.
Orchestration `d9b19440d5814829c31263b181f620e0dbfe504e` опубликован в
`ci/natro-3.7.5`; build-input привязан к exact source/tree. Полный
[CI47872006176, run1](https://github.com/AGKulikov/Status/actions/runs/47872006176)
запущен, результат TEST ещё OPEN. Local520Python/final Navigator compile PASS
остаются отдельными доказательствами и не заменяют Android CI.

Состав по-прежнему Natro3.7.5/code208021408 и Navigator3.7.5/code739564652,
предыдущая signed пара374; Music8/Helper71/HUD Speed Bridge прежние.
Signed APK, install-over metadata/native boundary/actual DEX pair, подписи,
publisher/stable/latest и public readback ещё OPEN. Последний опубликованный
проверенный комплект остаётся3.7.4. Новый CI не закрывает FIELD: причины всех
source gaps/native133, CPU/cold-start, update/restore требуют отдельной приёмки.
[Текущий checkpoint](docs/tasks/2026-12-07-release-closeout-375.md) и
[протокол](docs/releases/3.7.5/README_RU.md) фиксируют дальнейшие gates.


## 07.12.2026 — 3.7.5: полный exact-source CI PASS

Продолжение предыдущего статуса REL-007/009/010/013/017, BASE и существующих
CARD/ANCS/NAV/DIAG: CI47872006176/run1 завершён SUCCESS, orchestration
`d9b19440d5814829c31263b181f620e0dbfe504e`, source
`9ceb48ed57304c65669dda9e1aa14e04387575a6`, tree
`6fbdbc432355d5c5eed97281c42fe847e15d2e83`. Время завершения по GitHub status:
07.12.2026 20:05:16 МСК. Android2873/539XML и Python520,0failures/errors/skips;
[независимый пересчёт](docs/releases/3.7.5/independent-ci-test-recount.json)
подтвердил2873 testcase и byte equality XML с отдельным reports artifact.
[Проверка трёх архивов](docs/releases/3.7.5/independent-ci-artifact-verification.json)
подтвердила metadata SHA и каждый извлечённый файл. [История CI](docs/releases/3.7.5/ci-attempts.json)
содержит единственный успешный run; локальная коррекция PATH при signing review
не считается отказом CI или изменением runtime. Focused/local counts не прибавляются.

Эта запись заменяет только TEST OPEN предыдущего текущего статуса: SOURCE/TEST
PASS. Подписанные APK, независимая проверка пары, publisher/stable/latest и
public readback остаются OPEN. FIELD и прежние отрицательные результаты
не изменены; новых canonical ID или функциональных отмен нет.


## 07.12.2026 — 3.7.5: подписанная пара проверена, publisher отправлен

Продолжение того же exact-source выпуска `9ceb48ed`/tree `6fbdbc43`,
CI47872006176. REL-002/003/005/006/007/009/010/017 и BASE-001/004/006:
SOURCE/TEST/APK PASS. [Независимый direct APK review](docs/releases/3.7.5/independent-apk-verification.json)
подтвердил прежний signer/v2/v3/exactAPI28/one signer/zipalign16KiB,
пакеты/labels/versions/SDK/permissions, metadata install-over374 и совпадение
signed payload с CI. Navigator меняет относительно374 только manifest/classes19.
[Command/native review](docs/releases/3.7.5/independent-command-contract-verification.json)
подтвердил32 native declarations,9required classes, exact375 identity,
CAP_MANEUVER_COMMANDS/schema1 и CI classes19. Review helper сохранён рядом с
совпадающим SHA;11actual protected-area DEX checks PASS. Это APK/metadata proof,
не физическая установка и не подтверждение непрерывности карты.

Natro3.7.5/code208021408:30685938bytes,
SHA256 `d5e2668fad2374bab03c3cb80c905d0072e8c6c63638cab00de2dfd3ff083a85`.
Navigator30.3.0 Natro3.7.5/code739564652:156464746bytes,
SHA256 `d5ca3b3301789b0c113f82b5dbb4c674c9aa734d3ef698770859db8e05a5d172`.
Music8/Helper71/HUD Speed Bridge прежние. Изменённой паре требуется обновить
обе программы; исходный signing key вне репозитория и не передаётся publisher.

Publisher `1e09f389757fc7557fbec603962a9698fec80f6c`, tree
`a99c50fbb0649d26cfca34404d81d7e785ce71a0`, отправлен в `ci/natro-3.7.5`.
PUBLISH остаётся OPEN до successful run, byte comparison draft assets,
stable/latest и независимого public readback. Эта запись заменяет только APK OPEN
предыдущего статуса; FIELD и прежние отрицательные результаты сохранены,
новых canonical ID и функциональных замен нет.


## 07.12.2026 — 3.7.5 опубликована: SOURCE/TEST/APK/PUBLISH PASS

[Publisher47875738548](https://github.com/AGKulikov/Status/actions/runs/47875738548)
завершён SUCCESS, orchestration `1e09f389757fc7557fbec603962a9698fec80f6c`,
tree `a99c50fbb0649d26cfca34404d81d7e785ce71a0`.
Release472641228/natro-v3.7.5 опубликован07.12.2026 в20:14:46МСК:
draft=false,prerelease=false,stable/latest, tag→runtime
`9ceb48ed57304c65669dda9e1aa14e04387575a6`/tree
`6fbdbc432355d5c5eed97281c42fe847e15d2e83`.
[Run/release evidence](docs/releases/3.7.5/publisher-run-verification.json),
[publisher readback](docs/releases/3.7.5/public-channel-verification.json) и
[независимый внешний readback](docs/releases/3.7.5/independent-public-channel-verification.json)
PASS:latest375,49/21eligible updater manifests; оба APK/size/SHA/прежний signer/
v2/v3/exactAPI28 совпали с независимо проверенной парой. Publisher восстановил
точные signed bytes из CI и signature-only handoff, сравнил draft assets до latest;
private signing key не передавался.

[Независимый source inventory](docs/releases/3.7.5/source-publication-verification.json)
PASS:5086files,120204225blob bytes и47executable modes совпали с Git exact runtime;
missing/extra/unsafe paths0. Public source archive50863391bytes, SHA256
`f15abc6a78b5acd970b52ea5da97bed766759f0799e4d8129da7a53d3c56f68f`.
Это проверка полноты точного tracked tree, не утверждение полного исторического
лицензионного аудита. Source commits после runtime описывают результаты и не
изменяют APK. Текущий указатель выпуска в начале реестра обновлён на3.7.5;
исторические записи и архивы не переписываются.

REL-001…011/013…017, BASE-001/004/006 и release GATE-002/003/004/006 закрыты
в границах опубликованного source/test/APK/channel evidence. Новых canonical ID
и функциональных отмен нет. Эта запись заменяет оставшийся PUBLISH OPEN,
а не старые отрицательные FIELD. Обновляются Natro и Navigator; Music8/Helper71/
HUD Speed Bridge прежние. [Матрица](docs/releases/3.7.5/acceptance-summary.md)
оставляет FIELD OPEN: оба экрана/CPU, native133 причина, recovery после update,
полный cold-start и restore/powerloss требуют проверки на автомобиле.


## 08.12.2026 — FIELD 3.7.5: обновление, Navigator ANR и потери карточки

USER выделил «Обновление, табличка». Новый архив SHA-256
`dcd7a0ccf4d06334dc66cf53427e584dff130727770ad775ec9c04a69a954099`,11каналов
bytes/SHA PASS; [разбор](docs/diagnostics/FIELD_3_7_5_2026_12_08_RU.md) и
[checkpoint](docs/tasks/2026-12-08-field-375-review.md). Применяются прежние
CARD-011/017/018/019/020/026, MAP-033/054, UPDATE-CENTER-349, ANCS-001/002/003/
006/012…015, NAV-004/005/011/019/020/021, NATRO-031, MUSIC-WAVE-DIAG, DIAG,
REL-008/011/013/014/017 и GATE-035/041/058/060/061/096. Новых canonical ID,
функциональных отмен, runtime/настроек/версии/APK нет; уточняется только FIELD.

Обе3.7.5 реально запускаются после установки. Впервые наблюдается новый
preinstall handoff: close-request→installer2,214с, drain_ready с
native_release=unobserved. ANCS DELIVERY_READY до reboot подтверждён; далее
отдельный NavigatorANR с input timeout5503мс. Native main-thread stack содержит
GC wait при DeadObjectException/Messenger.send; точный caller/endpoint,
источник allocation pressure и причинность собственного bridge не установлены.
Два Natro process start не доказывают installer failure; их причина OPEN.

Карточка:8HUD NAVIGATION_UNAVAILABLE/7восстановлений; последний эпизод18,111с
до конца хвоста без восстановления. Это программные интервалы, не измеренные
pixel gaps. Fixed перестаёт обновляться→COMMAND_STALE, map proof ещё не готов.
Поздний bit2/setNextRoadName churn установлен, но почти25с до него association
стабильна и положительного proof нет. Причина initial mismatch OPEN; нельзя
заменять её одной гипотезой road churn или обходить freshness/identity старым
изображением. CLUSTER layout cards0 не доказывает ошибочную настройку пользователя.

Последующие ANCS READY14,494/14,395с и notification submission положительны;
пример6,508с задержан преимущественно до decode, physical pixels не проверены.
Sprut recoverable startup faults и Music observed playback/ONLINE queue commit
сохранены в своих границах. Ошибка133 перед обновлением относится к374,
единственный crash — к313. Ротация,
repair3684bytes, startup omission/write failure и неатомарный export ограничивают
полноту. Частные времена/IDs/география/notification contents/raw logs не публикуются.

SOURCE — read-only анализ опубликованного runtime9ceb48ed; прежние TEST/APK/
PUBLISH375 PASS сохраняются. Новый FIELD отрицательный по непрерывности карточки
и post-update Navigator, остальные критерии PARTIAL/OPEN. Следующая работа:
раздельные regressions fixed→map acquisition и dead-endpoint teardown, затем
update без reboot с новым уведомлением/картой без ANR и проверка обоих экранов.
Гипотеза hardening bridge не объявляется доказанным исправлением этого ANR.


## 08.12.2026 — UPDATE-CENTER-349 / ANCS: вернуть прежнее обновление без принудительного завершения

USER: «Надо вернуть старый механизм обновления, такое завершение процесса не
подходит, надо искать нормальный вариант для работы анкс». Уточняются прежние
UPDATE-CENTER-349 и ANCS-001/002/003/006/012/013/014/015; нового canonical ID нет.
Отменяется собственное принудительное завершение/перезапуск Natro как обходной
путь восстановления ANCS при обновлении. Встроенное обновление возвращается
к прежнему прямому download→verify→Android installer, без дополнительного
специального installer handoff ради остановки ANCS. Это заменяет соответствующую
часть preinstall orchestration3.7.4/3.7.5, описанную07.12 в «продолжить
исправления после FIELD3.7.3» и «выпуск3.7.4»; остальные требования не отменяются.

Сохраняются одна общая «Проверить обновления», отдельные «Обновить» для трёх
приложений, один проход скачивание/проверка/установка за нажатие, отсутствие
автоматической установки при boot, обработка unknown sources/отмены/ошибки и
защита от повторного запуска. Прежние package/stable signer/SHA/size/minSdk/
versionCode проверки обязательны; не возвращается старый интерфейс с тремя
раздельными кнопками check/download/install. Штатная замена APK системой Android
может завершить старый процесс: непрерывная работа одного процесса во время
package replacement этим требованием не обещается.

ANCS должен восстанавливаться без reboot/повторного сопряжения штатным
ограниченным lifecycle/recovery. Sole owner, доказанный teardown/drain до нового
GATT, peer/epoch checks, accepted-connect ожидания, bounded retry и отсутствие
BLE-блокировок UI сохраняются. Нельзя компенсировать отмену workaround вторым
GATT, radio toggle, удалением пары, ослаблением доверия или произвольным обнулением
таймеров. Существующий process-only admission pause сам по себе не доказан как
killProcess; причина двух процессов в FIELD375 остаётся неизвестной. Решение
пользователя задаёт новое требуемое поведение, не подменяет причинный вывод логов.

До реализации записан [состав и критерии3.7.6](docs/tasks/2026-12-08-update-ancs-376.md).
SOURCE/TEST/APK/PUBLISH нового изменения OPEN, последний опубликованный375
сохраняется. Проверки: точный direct installer flow для всех трёх целей,
cancel/unknown-source/retry без дубля и собственного kill/restart, безопасное
ANCS-восстановление/поздние callbacks, затем KX11 update без reboot и новое
уведомление при работающих HUD/карте/медиа. GATE-061/096 и прежние CARD/NAV FIELD
отказы остаются OPEN; возврат updater не объявляется исправлением NavigatorANR.

Реализация кандидата3.7.6 уточняет начальные статусы этой записи: SOURCE локально
реализован в release/natro-3.7.6 от9b4fe9c2, exact runtime freeze/publication ещё
OPEN. Direct NatroUpdater возвращён к blob3.7.3; удалены специальная Activity,
installer pause gate/fence и integration. Security/3target UX/cancel/retry/LAN auth
сохранены; dispatch после startActivity не называется завершённой установкой.
ANCS исправляет два воспроизведённых lifecycle дефекта: diagnostic failure
больше не прерывает обязательный cleanup; exact stopped/quarantined owner получает
ограниченный passive probe поздней регистрации8с/max9. Только positive proof
ведёт через прежний close+2сsettle; unknown/lease и accepted/package-replace
waits, peer/retry budgets сохраняются. Navigator отсоединяет exact failed endpoint
до callbacks; повторный teardown/retry и снятие нового endpoint старым failure
предотвращены. Это не доказанное объяснение GC/DeadObjectException ANR375.

[Локальный протокол](docs/releases/3.7.6/local-verification.md): updater6tests/
14JVM scenarios +8существующих tests, ANCS54distinct, bridge8regressions PASS;
baseline failures сохранены, внутренние cases/повторы не складываются с CI.
[Кандидат](docs/releases/3.7.6/README_RU.md): Natro208021409/Navigator739564653,
Music8/Helper71/HUD Speed Bridge прежние. Полный exact-source Android/Python CI,
APK/signing/actual native pair/install-over375, source/channel publication и
readback OPEN. [Матрица](docs/releases/3.7.6/acceptance-summary.md) сохраняет
CARD/NAV/ANCS FIELD и неизвестные native133/GC/initial-proof причины открытыми.

Проверка полного Python набора выявила прежнюю порчу immutable prefix реестра:
динамический указатель выпуска в строке4 менялся уже в базовом9b4fe9c2.
Сравнение всех6469строк с архивом24.11 показало единственное отличие —3.5.7
и ссылка были заменены на3.7.5. Восстановлен точный архивный header; все поздние
добавления сохранены. Header начала файла отражает исторический снимок24.11,
не текущий выпуск: актуальны [карта состояния](docs/CURRENT_REQUIREMENTS_RU.md)
и README — stable375, кандидат376. Прежняя проверка append-only относительно
HEAD не проверяла неизменность более раннего архивного prefix; её нельзя считать
таким доказательством. Архив и regression test не менялись/не ослаблялись.

[Storage review376](docs/backup/2026-12-08-storage-review-376.json) после полного
contract/diff review обновляет4source fingerprints, остальные97owners и
все policies прежние. Inventory101/6tests PASS; новых persistent owners/keys/
defaults/schema/roots нет. Review включает минимальную release version migration
ceiling408→409; physical restore/power-loss OPEN, inventory не закрывает FIELD.

До следующей production правки уточнён обязательный release migration по
REL-002/backup contract: target ceiling408 ошибочно отвергает явный restore
375/code408→376/code409. Разрешён только ceiling409 и отдельная Android
regression335…408→409/same409/reject334/410/schema mismatch; прежние tests,
defaults/schema/keys и исходные bytes при отказе сохраняются. Обычный install-over
этим не объявляется сбрасывающим данные. После правки нужны независимый review
четвёртого source owner и полный Android CI. Это scope до реализации;
итог source/local/review приведён ниже, Android CI остаётся отдельным gate.

Локальный повтор Python после настройки compiler/dependency/CI fixtures и
восстановления архивного prefix:528tests/142,262с,0failures/errors/skips PASS.
Первый прогон472tests/2failures/9errors/6skips сохранён в
[bounded evidence](docs/releases/3.7.6/local-verification.json);108внутренних Java
cases не прибавляются к528. Это LOCAL, не remote CI. Migration затем реализована
только ceiling408→409; portable actual production/new test body PASS для
335…408/same409/reject334/410/schema/no mutation, baseline ожидаемо FAIL.
Независимый четвёртый owner review PASS, старые test methods побайтно сохранены;
targeted `test_full_backup_core` после ceiling PASS1test/2,129с, повтор не
прибавляется к528. Новый Android case/full CI,
APK/PUBLISH/FIELD не объявляются закрытыми.


## 08.12.2026 — 3.7.6: exact-source CI/APK и отдельный CARD research

Итог существующих UPDATE-CENTER-349/ANCS/NAV/DIAG/REL/BASE/backup и
CARD/MAP требований после prerecord08.12 (S341); новых canonical ID нет.
S341 сохраняет этапы до freeze, эта запись уточняет подтверждённые состояния,
не отменяя guards или прежний отрицательный FIELD. [Closeout](docs/tasks/2026-12-08-release-closeout-376.md)
и [матрица](docs/releases/3.7.6/acceptance-summary.md) учитывают весь состав.

SOURCE опубликован: `d272dc9c8a6b6e413d3125cd5004774182ee44c6`, tree
`7ba806ed8e5f8cd3676b40d6e75f39f4c4021e0b`. Прямой проверенный APK→Android
installer заменяет специальный self pause/handoff; прежние3target UX/security
сохранены. ANCS исправляет диагностический cleanup и bounded passive retirement
exact closing owner с8с/max9reads/positive proof/2сsettle; неизвестный owner/lease
не освобождается произвольно. Navigator исправляет воспроизведённые повторные
sends/teardown exact failed Messenger. Migration ceiling408→409 разрешает явный
restore375→376 без смены схемы/defaults;4owners reviewed/97unchanged,
inventory101/6tests PASS. Native133 и причинность GC ANR375 не установлены.

TEST PASS: exact CI48002248444/run1, orchestrator
`c85beb6ef8cb2633058bfea3911727f2998c1fa0`; [независимый recount](docs/releases/3.7.6/independent-ci-test-recount.json)
2853unique Android/535XML и528Python без failures/errors/skips. XML двух архивов
byte-identical; actual Android migration376/direct installer/UI tests PASS.
LOCAL528 и focused updater/54ANCS/8bridge не складываются с CI/internal cases.
APK PASS: [независимый review](docs/releases/3.7.6/independent-apk-verification.json),
stable one signer/v2/v3/exactAPI28/zipalign, metadata install-over375,
CI payload equality1519/17227entries и11actual DEX pair checks.
Natro3.7.6/208021409, Navigator30.3.0 Natro3.7.6/739564653; Music8/Helper71 прежние.
PUBLISH PASS: publisher48004885603/run1 SUCCESS от5180779e5ee6609b86254d9365cbd2b3fe476319;
release473337744/tag natro-v3.7.6, stable/latest08.12.2026 в09:48:29МСК,14assets,
exact d272 target. Workflow public readback и [source inventory](docs/releases/3.7.6/source-publication-verification.json)
PASS:5121files/120638591blob bytes/47executable modes exact runtime.
[Независимый public readback](docs/releases/3.7.6/independent-public-channel-verification.json)
PASS: оба APK SHA/size/signer/exactAPI28/v2/v3, updater выбирает376
среди50Natro/22Navigator допустимых manifest; latest/tag/source совпали. Для первого перехода
Natro376 APK открывается напрямую через Android file manager поверх375,
затем обновляется Navigator; Android package replacement может завершить процесс.

Отдельное [CARD research](docs/diagnostics/card-proof-research-2026-12-08/README_RU.md)
доказало synthetic false-negative frozen top4 matcher: единственное валидное
64×32совпадение среди225alignments имеет rank5 при равном probe score и не доходит
до full predicate. Независимый repro/control PASS; matcher/observer в376 прежние.
Связь с25с FIELD ожиданием OPEN: точные capture pixels/ranks не записаны.
Отдельный witness-прототип не интегрирован,200oracle cases/8guards PASS не равны
готовности production.4A ограничивает strict visits+witness, не весь observer:
ranking/sort/множество sweeps требуют измерения. Следующие gates: tri-state
UNKNOWN во всех trials/uniqueness/двух подтверждённых отсутствиях без продления
freshness, observer/performance/cancellation, review→CI/APK→KX11.
Capture review не доказал ошибочного TTL discard текущей текстуры;900мс относится
к history/reacquisition. Старые guards не ослабляются на основании гипотезы.

FIELD update без reboot/новое уведомление/карта, physical continuity обоих экранов,
CPU/cold-start, native133, ANR caller/GC pressure и полный backup/restore/powerloss
остаются OPEN; SOURCE/TEST/APK не объявляют устранёнными прежние полевые отказы.
Сохранены sanitized reports/repro/hashes; raw logs/география/частные IDs/ключи
не публикуются. Текущие указатели находятся в README/карте требований, исторический
архивный header3.5.7 и все прежние записи реестра не переписываются.


## 08.12.2026 — CARD: продолжить до production исправления, кандидат3.7.7

Продолжается исходное поручение исправить табличку и выпустить результат;
376 не завершил CARD работу. Новых canonical ID нет. Существующие CARD-011/
017/018/019/020/026, MAP-033/054, NATRO-023, NAV-019/021, DIAG/REL/BASE/backup
и связанные gates записаны до реализации в [prerecord377](docs/tasks/2026-12-08-card-377.md).
База — опубликованный docs fd2be23b/runtime d272dc9c; stable376 сохраняется.

S342 доказал rank5 false-negative. Заменяется именно fullscan cap4 из S335:
вместо прекращения после четырёх кандидатов — bounded witness elimination
с прежним strict pixel/opacity predicate и бюджетом4A strict visits+witness
на matcher call. Дополнительно обязателен общий capture budget/deadline,
учитывающий ranking/sort/sweeps/motion/trials;4A не означает полный observer cost.
MISMATCH требует доказанного отказа всех допустимых вариантов; budget/неполный
поиск возвращает UNKNOWN и передаётся через весь production путь. UNKNOWN не
считается pixel_mismatch/two_confirmed_absences, не доказывает uniqueness рядом
с positive другого source/turn и не продлевает freshness старой стрелки.
Route/epoch/owner/association/identity, invalid/stale cleanup, оригинальные
ресурсы, постоянная карточка из S324 и NAV-019 map visibility сохраняются.

До freeze нужны RED→GREEN production/oracle/aggregation regressions,
независимый review и bounded full-observer workload/performance/cancellation
без снижения качества/FPS/частоты данных; затем exact-source full CI, actual
signed pair/install-over376 и public readback. План377: Natro208021410,
Navigator739564654; Music8/Helper71 прежние. Release migration допускает только
ceiling409→410 и отдельные335…409/same410/reject334/411/schema/no-mutation tests,
прежние tests/defaults/schema/keys сохраняются, inventory требует owner review.
SOURCE/TEST/APK/PUBLISH377 пока OPEN. Причинность25с FIELD gap, физическая
непрерывность карточки/карты, CPU/restore и прежние133/ANR вопросы остаются OPEN;
synthetic proof не подменяет аппаратную приёмку.


Локальный итог377 перед freeze уточняет начальный SOURCE/TEST этой записи:
matcher/observer реализованы, независимый correctness review PASS; strict
predicate неизменён. UNKNOWN same-source/position с другим action дополнительно
блокирует uniqueness; новая regression закрывает найденный review edge.
[LOCAL evidence](docs/releases/3.7.7/local-verification.md): matcher10methods,
observer9methods; independent1200oracle (622MATCH/548MISMATCH/30UNKNOWN)
без false proof/budget excess. Packaged oracle runner повторно PASS; повторы
и внутренние cases не прибавляются к полному LOCAL Python542/168,079с,
0failures/errors/skips (528+9matcher+4observer+1packaging, старые tests сохранены).

[Whole-observer review](docs/releases/3.7.7/performance/REVIEW.md):21cases×30,
630/630fresh у baseline/final,0retained-only; меньшие4,194,304/6,291,456caps
вызывали доказанный starvation. Final48×MAX25,165,824 покрывает измеренный
cold9texture case22,302,851, но не обещает завершение каждого допустимого workload.
Per-call4A и общий cooperative900мс deadline сохранены; in-flight raster call
останавливается после возврата, не принудительной preemption. CPU результаты
смешанные: nominal0,237→0,273мс, dual64(two captures)27,772→35,405мс,
largest cold244,945→195,743мс; не заявляется общее ускорение или KX11 latencyPASS.
Benchmark/source/recipe/JSON/hashes сохранены в Git; сырых пользовательских данных нет.

Release/defaults review PASS: ceiling409→410, portable75source versions и
same/reject/schema/no-mutation; старые Android tests/defaults/schema неизменны.
Storage review1owner/100unchanged, inventory101/6tests PASS; release31localtests
и summary/structure checks отделены от полного CI. SOURCE готов к freeze;
exact runtime commit/tree/publication, remote CI (включая новый Android migration
case), actual APK/PUBLISH и FIELD377 пока OPEN. Stable376 не заменён локальной
подготовкой; прежняя причинность25с gap/native133/ANR остаётся неизвестной.


## 08.12.2026 — 3.7.7: полный CI, подписанная пара и публичная выдача

Итог существующего scope S343 — CARD-011/017/018/019/020/026, MAP-033/054,
NATRO-023, NAV-019/021, DIAG/REL/BASE/backup и связанных gates; новых canonical
ID/ослабления guard нет. [Closeout](docs/tasks/2026-12-08-release-closeout-377.md)
и [матрица](docs/releases/3.7.7/acceptance-summary.md) отделяют прежний prerecord/
локальные проверки от фактического exact-source выпуска.

SOURCE опубликован и remote verified:
`7adf411583b4d0a9244364d88d84e0ac46ca33f3`, tree
`624969380da021be16a335a50dde03d86cc8850f`. Исправлен доказанный rank5
false-negative при неизменном strict predicate; UNKNOWN проходит весь observer,
не становится false absence/unique proof и не продлевает freshness. Exact action
в same-source/position исключении сохраняет identity. Cap48×MAX/4A/cooperative
900мс, исходные route/owner/source/scene limits и карта NAV-019 сохранены.

TEST PASS: CI48010991850/run1 от orchestration
`78d8856318624ff5d89b3e0de1dbc72b29ce3e0e`; [независимый recount](docs/releases/3.7.7/independent-ci-test-recount.json)
2854unique Android/535XML и542Python,0failures/errors/skips. Candidate/retained
XML byte-identical; actual Android restore376→377 case PASS. LOCAL542/focused/
1200oracle/21case×30benchmark и повторные runs не складываются с CI. Mixed CPU
в S343 и полном [performance report](docs/releases/3.7.7/performance/REVIEW.md)
сохранён, общего ускорения/KX11 latency PASS не заявлено.

APK PASS: [независимый review](docs/releases/3.7.7/independent-apk-verification.json),
stable one signer/v2/v3/exactAPI28/zipalign16KiB/install-over376 metadata,
CI payload equality/native boundary/embedded source и11actual DEX pair checks.
Natro3.7.7/208021410 и Navigator30.3.0 Natro3.7.7/739564654 — обязательная пара;
Music8/Helper71/HUD Speed Bridge прежние. Migration ceiling409→410 и новый Android
case прошли; storage review1owner/100unchanged, inventory101/6tests PASS без
новых defaults/schema/keys и без ослабления прежних tests.

Publisher48013766613/run1 SUCCESS от
`6b4aab5486dab0f6eba5677c1f86f08a78891fcf`; public release473392342/tag natro-v3.7.7
опубликован08.12.2026 в10:51:15МСК,14assets, exact source target. [Actual public source
inventory](docs/releases/3.7.7/source-publication-verification.json) PASS до
изменения release-ветки: anonymous archive51133804bytes/SHA256
`116d510ae76e57c13f5f6b0c9b60735e3a8fde701c681002e1dccc309d18763f`,
все5197tracked blobs/121179920bytes/47executable modes совпали с frozen source,
0missing/extra/unsafe,0symlink. Это не local smoke; public download receipt и
release/tag/branch metadata проверены. [Publisher verification](docs/releases/3.7.7/publication-verification.json) PASS:
14public asset SHA/size,13SHA256SUMS entries и12signed/notes сравнения;
[workflow anonymous readback](docs/releases/3.7.7/public-channel-verification.json)
выбрал377 среди51Natro/23Navigator manifest и проверил обеAPK. [Отдельный повторный
root anonymous readback](docs/releases/3.7.7/independent-public-channel-verification.json)
PASS: полныеAPK SHA/size/package/exactAPI28/v2/v3/один stable cert совпали,
updater выбрал377 среди51Natro/23Navigator manifest. SOURCE/TEST/APK/PUBLISH377
PASS, stable/latest377 подтверждён; следующий docs commit не меняет runtime.

FIELD физической непрерывности HUD/приборки, CPU/frame pacing/cold-start/update/
restore/powerloss и причинность25с gap/native133/ANR остаются OPEN. Устранённый
synthetic source defect не объявляется доказанным объяснением всех полевых
пропаданий. Private logs/pixels/география/IDs, APK, приватные ключи и пароли не включены
в runtime Git; собственные helpers/repro/receipts сохранены. Исторические S343/research376
и immutable ledger prefix не переписываются.


## 08.12.2026 — новый FIELD 3.7.7: карточка по-прежнему пропадает

Дополнение существующих CARD-011/017/018/019/020/026, MAP-033/054, NATRO-023,
NAV/ANCS/NOTIF/UPDATE-CENTER-349/NATRO-031/MUSIC/DIAG/REL и связанных gates,
без нового canonical ID, изменения runtime или функциональных правил.
[Отчёт](docs/diagnostics/FIELD_3_7_7_2026_12_08_RU.md) и
[checkpoint](docs/tasks/2026-12-08-field-377-review.md) основаны на новом архиве
SHA256 `f79d171e5ecb6b9a924c11c07a2e8247016d5dcf24ad07034d8a311e5130943d`;
все11 channel hashes совпали. Обе module377 версии установлены; старые375
события отделены. Remote docs HEAD перед разбором fa5e15594b60d80c6c98757165bd23e3d0fb01de,
runtime7adf411583b4d0a9244364d88d84e0ac46ca33f3 прежний.

USER подтвердил для377: HUD-табличка пропадала при видимой штатной подсказке.
После первого показа13HUD unavailable,12recoveries; max closed29,764с,
последний24,912с до конца хвоста. Это диагностические интервалы состояний,
не измеренные физические pixel gaps. FIELD CARD отрицательный; прежний
synthetic rank5 fix не объявляется устранением всей проблемы. Fixed HIDDEN→
COMMAND_STALE после1500мс при unbound map сохраняется; отдельно после route
reset14printed summaries ambiguous означают конфликт strict-positive source/
position. Конфликтующая пара неизвестна. Road bit2 churn локально сбрасывает
binding, но не объясняет stable-association mismatch/ambiguity. Max printed
work2,06%budget не подтверждает starvation; выборочные summaries не доказывают
отсутствия непоказанных incomplete outcomes. Нужны provenance/retirement
replay и bounded conflict metadata; source/identity/freshness/NAV-019 не ослабляются.

ANCS восстановился без следующего reboot и обработал новое уведомление, но
DELIVERY_READY через78,441с от outgoing375 installer/72,386с от первого нового
process marker/64,440с от второго. Два callback133 — connection и ServiceChanged
descriptor. Таймеры8с срабатывали вовремя; задержку набрала действующая цепочка
registered same-wrapper recovery и нового подключения, не потерянный watchdog.
Cold READY12,298с, пять popup submissions; физические пиксели отдельно не проверены.
Следующий шаг — replay callbackless registration/reassert/late133/retirement/
CCCD133 и оценка суммарного бюджета owner без progress при прежних8с accepted
attempt, exact owner/peer/epoch/close/drain. Kill/restart Natro не предлагается.
Новые cleanup probe ветки376 здесь не испытаны; native133 cause/GATE-061/096 OPEN.
Special handoff в журнале исполнялся из375, не означает его возврат в377;
direct outgoing377 installer FIELD OPEN. Причина двух новых процессов неизвестна.

Нового вечернего ANR/crash в retained каналах нет; старые375ANR/313crash остаются.
До update25Sprut+15GitHub DNS failures поддерживают общую сетевую гипотезу,
не устанавливают внешнего виновника. Latest Sprut ONLINE8,769с; поздний DNS
принадлежит retired connection. Music ONLINE applied queue и progression;
actual audio не проверен. Cold Navigator window13,788с, surfaces18–19с;
max callback gaps21,976/21,120с не доказывают physical freeze без motion context.
Rotation/non-atomic/4245repaired tail bytes и phone omissions сохранены в отчёте.

SOURCE/TEST/APK/PUBLISH377 PASS остаются результатами прежнего выпуска;
новых production/tests/APK/версии нет. Новый FIELD отрицательный по CARD,
PARTIAL по ANCS/Sprut/Music; общие physical/30мин/cold/update/CPU gates OPEN.
Старый ledger prefix/S343/S344 не переписываются, частные времена/IDs/raw logs/
notification contents/география не публикуются. Новые факты, current/README,
release supplement, research index и checkpoint сохраняются вместе.


## 08.12.2026 — продолжить исправления 3.7.8 по двум FIELD377 архивам

USER передал дополнительный архив и поручил исправить всё; прежняя авторизация
публикации сохраняется. [Prerecord378](docs/tasks/2026-12-08-improvements-378.md)
записан до production edits. Рабочая ветка release/natro-3.7.8 от79abb895;
последний подтверждённый комплект377 прежний. Новых canonical ID нет.
Применяются CARD-011/017/018/019/020/026, MAP-033/054, NATRO-023, NAV-019/021,
ANCS-001…015, UPDATE-CENTER-349, DIAG/REL/BASE/backup и связанные gates.

CARD: допустимо исправить ложный отзыв уже подтверждённого sample при удалении
только отрицательного конкурента: winner/оставшиеся sources неизменны, все
route/action/window/camera guards и исходная freshness сохранены. Новый/изменённый
конкурент или winner по-прежнему отзывают proof; capture uniqueness не ослабляется.
sameMatch включает action для двух MATCH, как для UNKNOWN competitor. Нужны
production RED→GREEN и bounded conflict metadata/full-window counters без
персональных данных. Причина всех initial mismatch/ambiguity не установлена;
выбор первого совпадения/старого знака не разрешён. Группы эквивалентных owners
пока исследуются отдельно, не дают произвольной привязки к будущим setters.

ANCS: первый133 после минимум двух выданных same-wrapper reasserts на том же
доказанно зарегистрированном ENROLLED owner без CONNECTION progress больше
не должен открывать ещё один post133 budget. В WAIT_SYSTEM текущие8с истекли —
обычный proven retirement; в CONNECTING сохраняются remaining actual8с и
возможность success. WAIT_REASSERT не доказывает issued retry. Ранний133 после
0/1retry/unknown registration/прочие policies прежние; soleowner/epoch/peer/
accepted8с/close/drain/settle обязательны. Это заменяет только2pre+1post в данной
ветви, ожидает сокращение одного8с окна в recorded trace, не исправляет native133
по предположению. Direct installer376 сохраняется, kill/radio-reset/unpair не добавляются.

Дополнительный архив SHA256
`edeb5579d66c821dee3b2d1b3df36a6240bfa561659d72553a89a78c733f7fc8`:
CRC/11sizes/SHA PASS, тот же377процесс; health production scope пока не обоснован.
CARD/ANCS анализ дополняет первый FIELD, частные данные не публикуются.
План378: Natro208021411/Navigator739564655, Music8/Helper71 прежние; ceiling410→411
с отдельной migration/storage review. SOURCE/TEST/APK/PUBLISH/FIELD378 OPEN;
negative377 FIELD не отменён. Полный exact-source CI, stable signed pair и
independent public readback/source inventory обязательны до заявления о выпуске.

CARD378-C, дополнительный prerecord до production расширения: общий immutable
native payload группы strict-positive источников допускается только для основной
карточки при совпадении routeEpoch/identity/position/action, всех отображаемых
полей, geometry/anchor/combined и полного pixel content. Это уточняет доказательство
текущего содержимого при различии Java-owner, не выбирает владельца для будущих
setters. UNKNOWN/отличающийся конкурент, изменение любого участника/scene/route
или истечение исходного1500мс proof отзывают результат. Group output отзывает
прежний binding identity и не создаёт новый. Native command time/revision frozen
атомарно, ordering консервативно по самой ранней паре; capture не омолаживает
старую native команду. Fresh pixel proof стационарного содержимого применим
только при exact current frozen payload всех участников. Map artwork/placemark
требует unique owner, group туда не передаётся. Per-pixel equivalence/cross-tile
выполняются на worker в прежнем work/deadline/cancellation бюджете. Полная
матрица negatives/RED→GREEN/end-to-end/performance в prerecord378 обязательна;
без неё group остаётся research. Это не доказательство причины всех FIELD gaps.

Реализация378 и дополнительные результаты08.12 до source freeze: новый архив
закрывает прежний незавершённый HUD diagnostic interval на101,270с и даёт34новых
closed unavailable (max41,406с); это состояния журнала, не physical pixel gaps.
[Детальный delta](docs/diagnostics/FIELD_3_7_7_EXTRA_2026_12_08_RU.md) сохраняет
11channel hashes, retention gap86,843с, отсутствие новых retained ANR/crash/ANCS
connect-error callbacks; SprutRPC47мс и media position не доказывают полный startup
или новый Music ONLINE. Health runtime scope не расширен без причинного proof.

CARD378-A/B/C реализованы:3source-bound defect RED→GREEN,21observer/matcher,
10consumer methods и9independent integrated pipeline PASS в своих границах.
Промежуточный candidate-universe defect и ABA найдены/закрыты, неполностью pinned
ABA RED не переименован в source-bound. Exact-source partial-native-setter RED
сохранён: failed setter отзывает cached field/captures/bindings; лишь успешный
native+decoded тот же setter снимает соответствующий poison. Новый createTexture
или другой setter не возвращает старые команды; original cause/finally balance
сохранены. Смена значений и возврат (ABA) не восстанавливают прежний group proof.
Это исполнение исходных valid-source/атомарности требований, не новый fallback
по таймеру и не разрешение stale/чужого знака.

ANCS actual count берётся только у совпавшего started owner; sentinel/planned
counter не доказывает issued calls.22actual replay входят в55focused Python;
77actual Java methods portable runner и independent4methods/5nested edges PASS,
packaged repeat отдельно. Synthetic полная цепочка retirement/drain/new owner/
descriptor/peer/READY сокращает дополнительное8000мс окно; FIELD78,441с/native133
не объявлены устранёнными. Direct updater376 сохранён, самостоятельный kill не добавлен.

[Матрица378](docs/releases/3.7.8/acceptance-summary.md),
[локальные проверки](docs/releases/3.7.8/local-verification.md) и
[release protocol](docs/releases/3.7.8/README_RU.md) разделяют SOURCE/TEST/APK/PUBLISH/FIELD.
Минимальный ceiling410→411 и actual migration76source versions/same/reject/schema/
no mutation PASS; два frozen storage owner diff reviewed, точно2fingerprints
обновлены,99прочих/политики сохранены,101inventory/6tests PASS. Полный exact-source
CI/signing/APK/PUBLISH пока OPEN; public377 прежний; все прежние FIELD negatives
сохранены. Canonical requirements/архивы не переписаны, новыхID не создано.

Whole-observer378 corpus:21legacy×30fresh у377/378,11group×30fresh только378,
0retained-only/0map-authorized group;8cooperative cancellation configurations PASS.
Все32baseline строки повторены в quiet segments15+17, initial overlap исключён из
сравнения и сохранён. Max group/history22,378,042/25,165,824work (~11,1%headroom),
134,869мсworkerCPU/31,085MBallocated per sequence на synthetic executor. Полный proof
дороже раннего ambiguous отказа; legacy work прежний, CPU mixed. Это не закрывает
GATE-075/KX11 latency/GC/frame pacing и не меняет resolution/FPS/quality/900мс.
[Рецепт и измерения](docs/releases/3.7.8/performance/REVIEW.md) сохраняют hashes,
полные варианты и ограничения. SOURCE-only Publisher/IPC/FIELD не переименованы в
end-to-end physical PASS.

Финальный полный LOCAL Python568tests/180,077с:0failures/errors/skips, все source/test
hashes before/after равны; [receipt](docs/releases/3.7.8/local-python-result.json).
Это discover tools/tests, не Android Gradle CI; targeted/internal/measurement
counts не добавляются к568. Independent CARD/performance/tooling reviews завершены
в записанных границах; source freeze и remote CI/APK/PUBLISH следуют отдельно.

CI followup378, prerecord перед test-only correction: опубликованный source
545d294910e4e712f733fa083692d0c7fa958285/tree499512bb3182eb303484bea44ea7c4bfe17463f0
получил CI48105447188/run1 FAILURE:535XML,2859Android,3assertion failures,
0errors/skips; fullPython/сборка пары не выполнены. Три source-contract tests
Natro233FastStartupOverlayContractTest, Natro235RoadLogRecoveryContractTest и
AndroidCentralTransportV2SourceTest требуют старый literal
registeredSilentConnection(current, token), тогда как согласованный runtime
передаёт third argument exact.connectionAttempt.reassertCallsFor(token).
Это подтверждено точными XML lines46/42/256; данный результат не доказывает runtime
ошибку и не даёт права пропустить полный CI. Разрешена только минимальная замена
трёх textual checks на полный normalized three-argument call и сохранение/усиление
порядка owner/process/actual8с guards перед call/transition. Остальные assertions,
production, таймеры, sole owner, no scan/radio/unpair остаются прежними. Требуются
полные29methods трёх actual классов RED→GREEN с точными историческими workflow
fixtures, independent review и новый полный exact-source CI. Failed545/48105447188
сохраняются как история; APK/PUBLISH не выполнялись, current377 прежний.

Test-only correction завершена: actual29methods с pinned historical workflow
fixtures дали RED29/3assertions→GREEN29/0; остальные guards/methods сохранены,
owner/process/actual8с ordering дополнен. Runtime files byte-identical к545d2949;
повтор22actual behavioral tests PASS. Independent review final scoped PASS.
[Рецепт/receipts](docs/releases/3.7.8/ci-contract-review/README.md) сохраняют также initial executor missing-fixture
ошибки отдельно от CI defects. Новая source ревизия меняет только3test files
и evidence/docs; повторный полный CI/APK/PUBLISH остаётся обязательным.


## 08.12.2026 — 3.7.8: повторный source freeze после исправления test contracts

Статус прежних CARD/ANCS/UPDATE-CENTER-349/DIAG/REL/BASE/backup и связанных gates
по prerecord S346; новых canonical ID и изменений критериев нет.
SOURCE `4ade5d32623fc1b84a29fef648db3aa62695f81d`, tree
`ab36e63eda08855a5eae5e7c302a996267743358` опубликованы в release/natro-3.7.8,
remote branch/tree проверены. Production byte-identical к545d2949; source2 меняет
только три test contracts и evidence/docs. Runtime/signing checkout заморожен;
документационный closeout готовится отдельно.

[Checkpoint378](docs/tasks/2026-12-08-release-closeout-378.md) связывает этапы
с фактическими source/receipts. Failed CI48105447188/run1 source545d2949 остаётся
FAIL:2859Android/535XML/3assertions/0errors/skips, Python не запускался, candidate/
SDK/APK не выданы. Причина и exact29 RED→GREEN correction, independent review,
22behavioral repeat сохранены вместе с initial executor fixture failures.
LOCAL568/1596stable source-test hashes относится к исходному snapshot до трёх
test-only правок; targeted/repeated/benchmark counts не прибавляются к нему.

[Новый CI48108638189](https://github.com/AGKulikov/Status/actions/runs/48108638189)
завершён SUCCESS для exact source4ade5d32 от orchestrator
`94a7fd83dec01afa8f872b18c835de9a9c8223a4`, tree
`048a6966985eb873bae8f7d973cc815302aa2cad`, runNumber2/attempt1. Независимый recount:
2859unique Android/535 XML+568 Python,0failures/errors/skips; две XML копии
byte-identical, required migration case и три former failed contracts PASS.
API archive identity/digest/size, ZIP CRC/safe extraction и candidate provenance PASS.
Stable signed pair411/655, один прежний certificate/v2/v3/exactAPI28/16KiB alignment,
signed payload equality/install-over377 metadata/native boundary и actual DEX pair
независимо проверены PASS. Natro30673650bytes SHA
`f8234af3599a25468f5037fc4c05e58ee80a5c4ed2cf3740a27ff7a45c3b9d1d`,
Navigator156472938bytes SHA
`91caa8cead82448b71a9ebc8f0f09880b98aa40ea38a8b63745b5c774a54e530`.
Первичный local javac/PATH preflight failure до signing сохранён; compiler PATH
восстановлен без изменения code/candidate/проверок. Publisher48112337375 SUCCESS
от7e9bcf9af86cbd8797736578ba0725c257b399b0/treec33461914e3b343697311742de81f6fe6148b26e;
runNumber1/attempt1, release474052483/tag natro-v3.7.8 stable/latest08.12.2026
в19:59:43МСК,14assets, lightweight tag/target exact4ade5d32. Independent publisher
archives/14assets/13SUMS PASS. Anonymous public source inventory совпал с exact
runtime до documentation closeout:5309files/613dirs/122755787blob bytes/47executable,
0symlinks/unsafe/missing/extra;51541439byte archive SHA
`4a02e54fa03b53373f8fc4455b4334af80eb6fe496f9ce16c8410273ca5c4665`.
Независимый anonymous public APK/updater readback PASS: оба APK SHA/size/API28/
stable signer, latest exact release474052483/source4ade5d32, выбор378 из52Natro/
24Navigator manifests. SOURCE/TEST/APK/PUBLISH PASS, FIELD OPEN.
Текущий опубликованный комплект378 — Natro208021411/Navigator739564655,
Music8/Helper71/HUD Speed Bridge прежние. SOURCE опубликован;
REMOTE TEST/APK/PUBLISH PASS; FIELD378 OPEN. KX11 CPU/GC/frame pacing, непрерывность
карточки, native133/update без reboot/уведомление и restore/powerloss не объявлены
принятыми. Immutable source2 prefix/S346 и прежние доказательства не переписываются.

## 09.12.2026 — FIELD 3.7.8: основная карточка не принята

Новый пользовательский архив SHA256
`256794080be7b28f5e632d9440f60f4e1a33b1591ef097c357f2a833c02c9d44`,
CRC и11channel hashes PASS. [Отчёт](docs/diagnostics/FIELD_3_7_8_2026_12_09_RU.md),
[checkpoint](docs/tasks/2026-12-09-field-378-review.md). Обе версии378 подтверждены.
USER подтверждает видимую подсказку у поворота при отсутствии нашей основной.
HUD consumer имеет4closed unavailable:0,631/3,530/1,235/6,205с. Это состояния
журнала, не покадровое измерение physical pixels. Последняя потеря source proof
8,798с отличается от consumer gap6,205с, поскольку fixed_command частично держал
основную. Приборка PARSE не означает показ: layout cards=0/enabled_cards=0.
First-proof/revision churn и точное binding field остаются OPEN; старые знаки,
метры и proof не разрешено удерживать сверх действующих guards.

ANCS READY9,567с от последнего процесса, ~16,7с от первого короткого378;
унаследован остаток cooldown998мс, нового полного8с окна нет. Причина смены
процессов неизвестна. В текущем хвосте нет133/разрыва, телеметрия приходит;
только preExisting notification records, нового popup нет для проверки доставки.
Это частичное подтверждение post-update без наблюдаемого reboot, а не закрытие
late133/нового уведомления/GATE-061/096. Sprut ONLINE3,126с/246devices.
Main IPC watchdog2462мс при замене Navigator зарегистрирован ещё на Natro377;
цепочка sendBroadcast из onUnbind сохранилась в378 и требует отдельного replay.
Новые crash/ANR текущей378 не записаны; retained313crash и вчерашний ANR — история.

Результат дополняет существующие CARD-011/017/018/019/020/026, MAP-033/054,
ANCS/NATRO-031/NAV/DIAG/UPDATE-CENTER-349, REL-013/014/016 и KNOW-002/003.
Новых canonical IDs, изменения требований или runtime нет; предыдущие software
release evidence сохранены. FIELD CARD отрицательный, общий FIELD OPEN/PARTIAL.
Приборка, exact source cause, fresh notification и длинная матрица не закрыты.

## 09.12.2026 — исправить FIELD378, кандидат3.7.9

USER поручил «Исправляй все» и подтвердил видимую подсказку у поворота в
основном Навигаторе при отсутствии нашей основной карточки. Новый
[prerecord379](docs/tasks/2026-12-09-improvements-379.md) задан до version/storage
правок, рабочая ветка release/natro-3.7.9 от09fde454. Последний опубликованный378
сохраняется. Новых IDs, отмены требований или ослабления gates нет.

CARD-011/017/018/019/020/026, MAP-033/054, NAV-019/021, NATRO-023 и связанные
gates: исследовать first-proof/revision/handoff production-причины, доказать
regression RED→GREEN и исправить; сохранить original native resources/timing,
source/route/identity/freshness/ambiguity/ABA guards, worker budgets и качество
карты. Нельзя продлить старый знак/метры или выдавать source hidden за measured
pixel gap. Main IPC stall при clear/onUnbind устраняется с bounded asynchronous
notification без задержки очистки state и потери актуального reconnect state.

ANCS/Sprut logic не меняется без нового причинного proof; current378 READY/ONLINE
не закрывают late133/fresh notification/general FIELD. Пара379 планируется
Natro208021412/Navigator739564656, Music8/Helper71 прежние. Direct installer,
stable signer/package/data и baseline/native boundary rules сохранены.
Backup ceiling411→412 с отдельным explicit378restore тестом, same/reject/schema/
no-mutation и review каждого storage owner до fingerprints. Новый полный
exact-source CI/APK/PUBLISH/readback обязателен; всё перечисленное пока OPEN,
прежний отрицательный FIELD сохраняется.


Checkpoint379 до общего source freeze: Natro version mapping и backup ceiling
SOURCE scoped review PASS; exact new migration body baseline RED/current GREEN,
77sources335…411→412, same/reject/schema/no-mutation, historical methods unchanged.
Inventory unit6/actual backup core1 PASS/no skips. После окончательного IPC source
freeze reviewed2owners, inventory101 PASS; остальные99/policies неизменны.
[Storage evidence](docs/backup/2026-12-09-storage-review-379.json).
Main IPC scoped author/root/independent review и actual production replay PASS;
release tooling focused checks PASS. CARD callback variant/tile checks завершаются,
общий source freeze ещё OPEN. Полный exact-source Android/Python CI, signed pair,
API28/native boundary, publication/readback и physical FIELD остаются OPEN.
Частичные local tests не заменяют эти gates и не закрывают negative FIELD378.


Final scoped source checkpoint379: GPU advance между asynchronous read request
и callback независимо воспроизведён. Callback revisions того же source/association
и geometry добавляются к прежним trials; changed geometry/overflow/later-tile
unknown revision не принимаются как unique proof. Исходный timestamp,64trial cap,
shared work/deadline, identity/route/competitor/native graphics guards сохранены.
[Independent CARD evidence](docs/releases/3.7.9/card-independent/README.md): baseline
15negativePASS/2positiveRED, candidate17/17PASS, root static review PASS; observer
SHA2568b0d736674aef1f1bc9b1a2c2f9ea1a6d591b127317240767c4d72bfdf28fb1d.
Scoped SOURCE/local TEST всего разрешённого состава PASS; дополнительный native
integration replay записывается отдельно, full exact-source CI/APK/PUBLISH/FIELD
по-прежнему OPEN. Это доказанный SOURCE дефект, а не доказательство единственной
причины каждого FIELD378 пропадания; предыдущие negative результаты сохранены.

Actual native factory/StockTurnTextures→observer→currentCard integration replay
тоже GREEN:2метода/4сценария (1positive/3negative), baseline positiveRED/negativePASS;
[receipt](docs/releases/3.7.9/card-callback/local-green.txt). Full CI по-прежнему OPEN.


## 09.12.2026 — 3.7.9: SOURCE и полный exact-source CI подтверждены

Продолжение USER «Доделывай» и prerecord S349, прежние CARD/NAV/NATRO/DIAG/REL/BASE/
backup/gates сохраняются, новых canonical IDs и ослабления критериев нет.
[Checkpoint выпуска](docs/tasks/2026-12-09-release-closeout-379.md).
SOURCE51de68d4ff8ef993881910817b62b088e2e0489c,
tree81a77c45dd313dce915f3bc3e4fb0a72b437907b опубликованы/remote verified;
frozen runtime/signing checkout чистый, docs closeout отдельный.
CI48238167539/runNumber1/attempt1 SUCCESS от orchestrator
aced4f1a2c302f2308040b68d994154a697e01c7/tree737fd84870cb3b4bffc3913ff1e193e18ba55700.
[Independent recount](docs/releases/3.7.9/independent-ci-test-recount.json):
2874unique Android/536XML+578Python,0failures/errors/skips, twoXMLcopies identical,
required restores378AndOlderDefaultsOn379WithoutMutatingRejectedSnapshots PASS.
[3archive provenance/SHA/size/CRC/safe extraction](docs/releases/3.7.9/archive-verification.json)
и дополнительный read-only review PASS; тесты не перезапускались и counts не суммируются.
SOURCE/fullTEST PASS заменяют только прежние текущие OPEN этих этапов; actual
signedAPK/API28/native boundary/PUBLISH/readback/source inventory и physical FIELD
пока OPEN. Последний опубликованный комплект378 и отрицательный FIELD378 сохраняются.
Native133/общая причина ANR/каждого пропадания не объявлены устранёнными.


09.12 последующий APK этап того же source51de68d4/CI48238167539:
[Independent actual APK](docs/releases/3.7.9/independent-apk-verification.json) PASS,
стабильный certificate/v2/v3/one signer/exactAPI28/16KiB alignment,
labels/permissions/SDK/install-over378 metadata/payload equality/embedded source.
Navigator относительно378 меняет manifest/classes19; native startup wrappers/boundary
358 сохранены.11actual protected-area DEX pair checks PASS.
Natro30677746bytes SHA256cb497371cc2ec660e2dd5087e901be7b669be62a7c6371e0984b0e53996a6fac;
Navigator156472938bytes SHA25614d71d103b3fd3dafe980bd5fc0ebe97222528675d4a7c524aeb63198239f13a.
Первый local signing preflight не нашёлjavac, остановился до output; проверенный
JDK21wrapper восстановлен, source/candidate/проверки прежние; повтор PASS.
Это не CI failure. SOURCE/TEST/APK PASS; PUBLISH/readback и physical FIELD OPEN.


## 09.12.2026 — 3.7.9: stable/latest, независимый public readback и source inventory

09.12.2026 опубликован stable/latest **Natro/Navigator3.7.9**, release474749367/tag
`natro-v3.7.9`,09:03:36МСК. Runtime51de68d4/tree81a77c45; полный
CI48238167539:2874Android/536XML+578Python,0failures/errors/skips.
Independent signedAPK/API28/stable signer/payload/native boundary/11DEX pair
и32actual native API declarations PASS. Publisher48240371532 SUCCESS,
14assets/13SUMS; independent anonymous APK/updater readback53Natro/25Navigator
и every-path/blob/mode source5386files/623dirs/47exec/123489639blob bytes PASS.
SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN. Music8/Helper71/HUD Speed Bridge прежние.

Это статус существующих REL-001…011/013…017, BASE-001/004/006, GATE-003/004
и KNOW-002/003; новых canonical IDs нет. Заменяет текущие PUBLISH/readback OPEN
предыдущей стадии379, не переписывает её историю и не заменяет FIELD.
[Итоговый closeout](docs/tasks/2026-12-09-release-closeout-379.md),
[release proof](docs/releases/3.7.9/README_RU.md),
[матрица](docs/releases/3.7.9/acceptance-summary.md).
CARD source race и main IPC исправления причинные в проверенной области;
единственная причина всех FIELD378 gaps/native133/ANR не установлена.
Прежний отрицательный CARD FIELD378 сохранён. Physical обеих карточек/30мин,
map/coldstart/resize/CPU/GC/frame pacing, update безreboot/новое уведомление/
штатный Bluetooth, fullrestore/powerloss остаются OPEN. Документы публикуются
единым closeout отдельно от frozen runtime; remote docs commit/tree проверяется
после push. Исторический ledger prefix/архивы и source tag остаются неизменны.


## 09.12.2026 — FIELD 3.7.9: компактная дальняя подсказка и main binding

Новый архив SHA256
`7f0ec71229317ee74f2acdb956cf63646cd4fdc0c79a7aee96d1916ca9f47960`:
CRC/11channel hashes PASS, обе379 подтверждены по runtime сообщениям.
[Отчёт](docs/diagnostics/FIELD_3_7_9_2026_12_09_RU.md),
[checkpoint](docs/tasks/2026-12-09-field-379-review.md). USER уточнил два вида:
компактная подсказка, когда поворот далеко, и более крупная при приближении;
это не различие standalone/combined с полосами. Оба известных factory hooks
присутствуют. В actual379APK SECONDARY задаёт75% уже при создании bitmap,
поэтому wrapper получает уменьшенный размер. Связь этого accent с дальним
поворотом USER и actual class/layout/identity в эпизоде OPEN.

Текущий HUD:33closed unavailable, sum92,369с/max28,266с — diagnostic states,
не measured pixels. В длиннейшем gap native visual подтверждён на+2,797с,
HUD map replacement ready на+3,149с, matched ещё10раз до+23,519с; bindings0.
Это не доказывает identity текущего primary: observer проверяет будущие
манёвры и LANE_SITE, а currentCard требует совпадение identity и непустой payload.
Сейчас причина pre-binding отказа не видна; invalid_payload=false его не исключает.
18коротких gaps за26,669с связаны с повторными association invalidations;
mask2 локализует изменяющийся nextRoadName, причина изменения значения OPEN.
Приборка с cards0 не принята по PARSE, normal route finish не считается отказом.

Дополняются CARD-011/017/018/019/020/026, MAP-033/054, NAV/DIAG,
REL-013/014/016 и KNOW-002/003; функциональные правила/канонические ID прежние.
SOURCE/TEST/APK/PUBLISH выпущенной379 сохранены, FIELD непрерывности не принят.
Нет нового production/APK. Следующий шаг: связать компактный/крупный вид с
factory/layout/geometry и причиной отказа current-primary binding, затем replay;
source/identity/freshness/ABA/native graphics guards не ослабляются.

Дополнительный scoped [source-boundary replay](docs/diagnostics/card-variants-379-2026-12-09/README.md)
6/6PASS: native16×12 принимается,32×24→16×12GPU-scale не совпадает; оба prebinding
отказа воспроизводят один diagnostic reason. Это не native FIELD reproduction;
дополнительное GPU scaling пока не доказано; native SECONDARY75% уже запечён
в bitmap и не равен искусственному GPU-scale сценарию. ANCS warm восстановился
после133 за56,028с от installer wall time; cold READY13,223с monotonic и6Android
mirror submissions. Sprut после2DNS ошибок ONLINE; последний native Music queue
OFFLINE не равен текущему playback. Новые retained crash/ANR379 не записаны,
outgoing clear/onUnbind snapshot сам по себе не доказываетstall379. Общие FIELD gates OPEN.


## 09.12.2026 — исправить весь FIELD379 и улучшить логи, кандидат3.8.0

USER: «Хорошо, дорабатывай все и улучшай логи». [Prerecord380](docs/tasks/2026-12-09-improvements-380.md)
создан до production edits, ветка release/natro-3.8.0 от2e3fa29e. Применяются
существующие CARD/MAP/NAV/ANCS/NOTIF/NATRO-031/MUSIC/DIAG/REL/BASE и backup/gates;
новых canonical IDs, отмены source guards или нового UI нет.

Разобрать и причинно исправить main binding/candidate identity/пустой payload и
nextRoadName association churn; расширить bounded диагностику actual compact
accent/размера/класса/полей и точного prebinding отказа. Native SECONDARY75% уже
включён в bitmap: неизвестный far/near mapping не заменяется выдуманным GPU fix.
ANCS warm133/recovery и Sprut DNS/Music queue/startup также входят в поручение:
проверить причины, исправить доказанный локальный дефект, неизвестность явно
сохранять. DIAG bounded async/privacy/fail-open и монотонные стадии сохраняются.

Сохраняются current-source/epoch/identity/freshness/ABA/uniqueness, штатная графика,
NAV-019/worker budgets, sole GATT/proven teardown/drain/fresh attempt/peer и
direct Android installer без собственного kill/restart. Нет active network/BLE/
PLAY/device действий лишь ради диагностики. Exact source/полный CI/APK/API28/
stable signer/native boundary/public channel обязательны перед выдачей.
План380: Natro208021413/Navigator739564657; Music8/Helper71 пока прежние;
backup explicit335…412→413 и historical guards, owner review до fingerprints.
SOURCE/TEST/APK/PUBLISH380 OPEN, последний опубликованный379 и его отрицательный
FIELD сохранены; физические графика/плавность/ANCS/update/restore отдельно OPEN.


380 scoped implementation checkpoint, до общего freeze/fullCI. [Матрица](docs/releases/3.8.0/acceptance-summary.md).
CARD road-only structural revision между GPU request/callback получает новое
строгое pixel proof без наследования старого binding. Non-road monotonic fence
защищает arrow/lanes/signs/failed-setter ABA. Independent baseline15PASS/3RED →
18GREEN;18-я проверка выявила historical-rebox non-roadABA, intermediate отказ
сохранён и исправлен. Compact/type/identity/payload/prebinding причины наблюдаемы,
не выводятся из общего invalid_payload=false. FIELD cause всех33интервалов не установлен.

ANCS исправляет loss первых delivery/mirror milestones и пассивно считает этапы/
first-owner age;50Python/32JUnit localPASS, transport/retry/радио/Helper прежние.
Network/Music:16JUnit+1capture localPASS, bounded generation/DNSreason/queuePID+age
без новых probes/PLAY или изменений nativeMusic8/retry. Нет заявления об исправлении
native133/56с/DNS/currentoffline. Backup78sources335…412→413 baselineRED/currentGREEN,
settings/defaults/schema прежние; reviewed3existing owners, other98/policies
неизменны; inventory101/unit6/actualarchivecore1PASS. Начальный environment skip
core сохранён, затем test реально выполнен. FullCI/APK/PUBLISH380 пока OPEN.
Prerecord686c2db4 опубликован; exactruntime freeze и все физические gates отдельно.

Final scoped checkpoint380: CARD84author cases и18independent PASS в отдельных
наборах; ANCS50Python/32JUnit, network16JUnit/1capture, version/tooling/migration
и storage scoped checks PASS. Production scopes frozen, общий runtime commit/tree
ещё публикуется; fullCI/actual signedAPK/public updater/readback и FIELD OPEN.
[Source-stage protocol](docs/releases/3.8.0/README_RU.md) сохраняет receipts/hashes,
intermediate failures и точные границы. Новых canonical IDs/ослабления gates нет.


## 09.12.2026 — 3.8.0: первый полный CI не прошёл fixture

Статус прежних REL-007/009/010/011/013/014, MUSIC/DIAG и release gates:
первый source `dd8e7ca1a695380287f8b215c182c27da986244f`, tree
`5ad06ba2eb012ab43722b43bd03f653c83863b26` опубликован/remote-проверен,
но [CI48336370381](https://github.com/AGKulikov/Status/actions/runs/48336370381)
run1/attempt1 завершился FAIL. [Receipt](docs/releases/3.8.0/ci-first-attempt.json)
сохраняет failure excerpt и независимый Android recount из actual SHA/CRC archive:
2888tests/538XML/0failures/errors/skips, assemble BUILD SUCCESSFUL.
Python596executed/0failures/1error;9сценариев MusicWaveDecisionReplayTest
не выполнились из-за setUpClass: extraction fixture пропустил новый реальный
MusicWaveProvenance. Успех Android не заменяет полный CI.

Разрешено test-only включение зависимости в fixture без изменения production
или ослабления assertions. [Checkpoint](docs/tasks/2026-12-09-improvements-380.md)
фиксирует correction/localRED→GREEN отдельно; перед повтором требуется новый
exact published source. Source1 и failed attempt сохраняются, не переписываются
в PASS. APK этой попытки не подписывались/не публиковались. Final CI/APK/PUBLISH
и FIELD380 OPEN, последний опубликованный комплект379 прежний. Новых canonical
IDs/изменений требований или отмены отрицательной полевой приёмки нет.

Correction outcome: в compile list старого fixture добавлен actual helper,
production/assertions byte-identical; локальный baselineRED сохранён,9historical
decision cases+1provenance capture GREEN,0failures/errors/skips.
[Correction receipt](docs/releases/3.8.0/network-startup/fixture-correction/fixture-change.json).
Эти10scoped checks не прибавляются к596неуспешного полного CI; новый общий счётчик
подтверждается только повторным exact-source CI. Публикация нового source и
final CI/APK/PUBLISH остаются OPEN, прежний failed receipt не изменяется.


## 09.12.2026 — 3.8.0 опубликована: SOURCE/TEST/APK/PUBLISH PASS, FIELD OPEN

Текущий результат прежних CARD/MAP/NAV/ANCS/NOTIF/NATRO-031/MUSIC/DIAG/REL/BASE,
backup и release gates из [prerecord](docs/tasks/2026-12-09-improvements-380.md).
Новых canonical IDs/ослабления source/identity/freshness/ABA/budgets/sole-owner/
radio/directinstaller нет. [Итоговая матрица](docs/releases/3.8.0/acceptance-summary.md)
разделяет выполненные SOURCE/TEST/APK/PUBLISH и оставшийся FIELD; REL-012 N/A,
новый дизайн приборки не создаётся.

Runtime `b7774037f10cc88e5476e34bf977105d23b1beef`, tree
`3231ba49b17e4f43330db122fbc8c6095c4b052e` опубликованы/remote-проверены.
Production byte-identical кdd8e7ca; source2 включает только fixture correction
и evidence/docs. Первый CI48336370381 остаётся FAIL: Android2888/538XML PASS
отдельно, Python596/error1,9decision cases не выполнялись. Actual helper включён
в compile list без stub/assertion/production changes; localRED→10GREEN сохранён.
[Полный CI48339822655](https://github.com/AGKulikov/Status/actions/runs/48339822655)
SUCCESS, build83db03d8a8eb6d62fdf8775b9831e135e34e2e73, run2/attempt1:
[actual recount](docs/releases/3.8.0/ci-test-recount.json)2888Android/538XML+605Python,
0failures/errors/skips; copiesXML byte-identical, required380migrationcase PASS.
[3archives](docs/releases/3.8.0/ci-archive-verification.json) API/SHA/size/CRC PASS.
605 — фактический новый результат; scoped/repeated counts не прибавляются.

[Independent signed pair](docs/releases/3.8.0/independent-apk-verification.json)
и [actual native API](docs/releases/3.8.0/independent-native-api-verification.json)
PASS: stable signer/v2/v3/exactAPI28/align/install-over379 metadata/payload equality,
native packaging boundaries,11actualDEX IPCchecks(bit17/message23),13classes/
32public declarations. Natro208021413, Navigator739564657; Music8/Helper71 прежние.
CARD road-only callback causal fix и ANCS first delivery/mirror retention
подтверждены source/regressions; диагностика compact/prebinding/phase/DNS/queuePID
не объявляет доказанной причину всех33FIELD379 intervals/28,266с/native133/56с/DNS.
Backup78sources335…412→413/same/reject/schema/no mutation,3owner review/inventory101
и migrationcase fullCI PASS; physical restore отдельно OPEN.

[Publisher48344439877](https://github.com/AGKulikov/Status/actions/runs/48344439877)
SUCCESS, commit15141e756bed0ab17a6a7f9ec316caaa5a455bdf, run1/attempt1.
Release475458176/tag natro-v3.8.0→b777, stable/latest09.12.2026 **19:07:46МСК**
(16:07:46Z). [14assets/13SUMS](docs/releases/3.8.0/publication-verification.json)
и [publisherarchives](docs/releases/3.8.0/publisher-archive-verification.json) PASS.
[Independent anonymous updater/APK](docs/releases/3.8.0/independent-public-channel-verification.json)
выбирает413/657 из54Natro/26Navigator manifests; latest/source и оба actualAPK
SHA/size/stable signer/v2/v3/API28 совпали. [Source inventory](docs/releases/3.8.0/source-publication-verification.json)
ДО docs advance:5503files/636dirs/47exec/124412810blob bytes,0symlink/unsafe/missing/extra.
Source asset856136200,51959863bytes SHA256
`63b7e810af72828da56cdd1579571cae512d1d1f92be910c7a305f2e2dc3a784`.
[25postpublication evidence files](docs/releases/3.8.0/postpublication-evidence.json)
сохранены byte-exact. Pattern scan не равен полному secret/license audit.

SOURCE/fullTEST/APK/PUBLISH380 PASS заменяет прежние OPEN только этих стадий.
Отрицательные FIELD379 и первый failedCI сохранены; physical обеих карточек/
30мин/compactfar-near/map/coldstart/resize/CPU/GC/frame pacing, update безreboot/
новое уведомление/штатный Bluetooth, native133/DNS/playback/fullrestore/powerloss
OPEN. [Closeout](docs/tasks/2026-12-09-release-closeout-380.md) публикует docs
отдельно от runtimeb777; tag/source archive/APK не меняются, remote docs commit/tree
проверяется после push. Исторический ledger prefix/архивы не переписываются.


## 10.12.2026 — FIELD3.8.0: основная карточка всё ещё пропадает

USER «Смотри новые логи», затем подтвердил временное исчезновение основной
карточки при переходе штатной подсказки к повороту и её поздний возврат.
HUD/приборка и точное время не уточнены: наблюдение не привязано автоматически
к конкретному log interval. [Отчёт](docs/diagnostics/FIELD_3_8_0_2026_12_10_RU.md),
[checkpoint](docs/tasks/2026-12-10-field-380-review.md). Новых canonical IDs или
замены functional guards нет; CARD/MAP/NAV/ANCS/DIAG/NATRO-031/MUSIC/KNOW/REL
и связанные gates сохраняются. Read-only, без нового production/test/APK.

Архив8319824906983197346, SHA256
`4cd0bfde15aca9b3d6220f9dbd2c00de314937386c7d2974eb6fbc5bd732ec8a`:
CRC/11present-channel hashes PASS, current обе380 подтверждены. Три длинных HUD
unavailable при прежнем active epoch4 —16,466/24,576/28,392с, суммарно69,434с —
показывают fixed HIDDEN→COMMAND_STALE и отсутствие map proof до возврата.
Это logical-source gaps, не measured pixel duration; прочие интервалы содержат
startup/route/identity transitions и не объявляются целиком дефектами.

SECONDARY187×93 действительно захвачен native wrapper с готовыми command fields;
после первого PRIMARY322×163 proof приходит ещё через12,930с. Гипотеза пропущенного
маленького factory-варианта не подтверждается. Новый diagnostic boundary —
candidate acquisition/pixel verification ДО binding, не sampled identity/payload
rejection. READY/no_proof при действующем binding не ошибка. no_on_screen скрывает
несколько preflight причин, pixel_mismatch включает pattern=null; geometry/pixel
cause неизвестна. Следующий шаг — причинный fixed→map replay/точная eligibility
и pattern telemetry либо прямо доказуемая native same-current owner association;
не продлевать старые данные и не выводить identity из похожего текста/стрелки.
Cluster main layout cards0 не принят по PARSE. CARD FIELD отрицательный,
acceptance GATE-035/041/058/060 и физические карта/performance OPEN.

Текущий warm380 ANCS DELIVERY_READY:15,434с от latest process/24,239с от первого
процесса380/31,555с от installer dispatch. Свежая прослеженная доставка имеет
2Android submissions с одним delivery_id; это не2уведомления/physical popup.
Late outcome после120с trace сохранён. В currenttail нет133/reassert; старый133
и cold истории —379. Причина двух380процессов неизвестна; повторы8с защитного
окна согласуются с истечением первого, не доказан prefs/retry defect.
Current Sprut ONLINE3,556с connect/3,632с configuration, DNS2мс; native Music
fresh appliedONLINE age23,371с, currentplayback UNKNOWN. Cold33,138с Music379
включает предусмотренный S261 Wi-Fi gate, не новый timer regression380.
Новых retained ANR/crash нет; cache writes4248/4472мс успешны, live_reads_blocked=false,
причинность CARD/UI freeze не установлена.

Диагностические ограничения: harmless56char timing_origin редактируется как
LONG_CREDENTIAL в O1129; числовые времена сохранены. Lifecycle/causal summaries
занимают60,8% journal bytes, retained window253,928с. Нулевые dropped/errors не
равны полной поездке; writer loss не доказан. Raw logs/адреса/уведомления не
публикуются. Выпущенные SOURCE/TEST/APK/PUBLISH380 PASS неизменны; отрицательные
FIELD379/380 и внешние133/DNS/physical display/restore остаются отдельно.
Docs publication/remote check выполняется после этого локального checkpoint.


## 10.12.2026 — USER «Дорабатывай»: кандидат3.8.1 после FIELD380

[Prerecord381](docs/tasks/2026-12-10-improvements-381.md) создан до production edits;
ветка release/natro-3.8.1 от a2c9d26edf86c41567a2ff55bb05322569cbb93e, remote создан
и проверен. Новое поручение разрешает причинные исправления, улучшение логов и
проверенный выпуск; предыдущий read-only scope остаётся историей исследования.
Применяются прежние CARD/MAP/NAV/DIAG/ANCS/NATRO-031/MUSIC/REL/BASE/backup и gates,
без новых canonical IDs и функциональных отмен.

Нужно воспроизвести и устранить доказанные first-proof/geometry/handoff отказы,
разделить candidate/pattern/pixel причины bounded telemetry, улучшить retention
main journal и сохранить harmless timing_origin при прежней credential redaction.
Маленький SECONDARY уже захвачен; неизвестная geometry причина не объявляется
установленной. Same-current native handoff возможен только при доказанной owner
identity, не по похожим текстам/стрелкам. Не продлевать старые данные; сохранить
source/epoch/identity/freshness/ABA/competitors/opacity/details/work/deadline guards,
NAV-019/постоянную основную карточку, DIAG privacy/async/reserve/clear/rotation/export.
Runtime ANCS/радио/retry/direct installer/DNS/auth/nativeMusic8 не менять без нового
causal основания; старые379 и положительный warm380 не закрывают FIELD133/BT.

План381: Natro208021414/Navigator739564658, Music8/Helper71 прежние. Exact public
source/fullCI/recount/actual stable signed pair/API28/install-over380/native/API/IPC/
public updater+APK+source readback обязательны; packagingbaseline отдельно от
previouspair380. Backup explicit335…413→414/same/reject/schema/no-mutation и review
каждого changed storage owner до fingerprints. SOURCE/TEST/APK/PUBLISH381 OPEN,
последний опубликованный380 и его отрицательный CARD FIELD сохраняются. Scoped
baselineRED→GREEN/negative guards не заменяют physical обоих экранов/30мин/
performance/update/новое уведомление/restore/powerloss. Последующие evidence и
причинные ограничения фиксируются в tasks до общего source freeze/closeout.


## 10.12.2026 — 3.8.1 SOURCE checkpoint: geometry callback и bounded journal

[Задача](docs/tasks/2026-12-10-improvements-381.md) и
[протокол](docs/releases/3.8.1/README_RU.md) дополняют USER «Дорабатывай».
Prerecord 2728eb7b/tree9b8a4b83 опубликован до production edits. Действуют прежние
CARD-011/017/018/019/020/026, MAP-033/054, NAV-019/020/021, MAP-017/032/034/040,
NATRO-023/031, DIAG-001…004/007…009, ANCS/NOTIF/UPDATE, MUSIC, REL/BASE/backup,
KNOW-002/003 и referenced gates; новых canonical IDs/функциональных отмен нет.

SOURCE replay установил избыточный blanket geometry отказ: native размер/anchor
успел измениться до первого callback, но новая полная геометрия уже покрыта старым
capture. Кандидат проверяет точные native pixels полного current/future eligible
universe, сохраняет старых конкурентов, uncovered competitor оставляет UNKNOWN.
Полная motion/shift область должна помещаться в исходном crop; source/route/epoch/
owner/non-road ABA/identity/opacity/details/freshness/TTL/scaling/work/deadline guards
не ослаблены. Native API прямой current identity не дал; handoff по похожим данным
не добавлен. Author 117 scoped PASS и отдельные independent baseline 8 PASS / 5 RED
→ 13 PASS; это не FIELD replay и не доказательство причины всех 69,434 с gaps.
Обе формы уже захватывались; 7 geometry-unknown samples — только корреляция.

Новые bounded acquisition/pattern/pixel reasons различают исключение до копии,
непригодный образец и actual match/unknown; shared throttle, без новых probes/raw
дорог/географии. Actual writer/TXT-export сохранил synthetic CARD line 1471 символ,
Binder runtime отдельно не проверен. Журнал агрегирует только 3 точных INFO
receipt-формата за 30 s, сохраняет counts/firstlast; causal и прочие transitions
не агрегируются. System-process защищён в operations, clear/disable/export/loss
проверены; unfinished RAM window может теряться при process death. Harmless Sprut
origin укорочен при прежнем secret filter; DNS/auth/retry/nativeMusic8/PLAY прежние.

Journal baseline 3 FAIL → 16 production replays PASS + 7 JUnit отдельно,
[independent review](docs/releases/3.8.1/journal-independent/README.md) PASS.
Actual old FIELD380 input replay −35,184% bytes, все 1778 receipts учтены и 1876
прочих records сохранены; это не новая381 поездка/whole-traffic measurement или
гарантия30мин. Два actual Android ZIP cases ждут fullCI. Local/scoped/repeated
счётчики не суммируются с общим набором. [Полный local Python](docs/releases/3.8.1/local-python-suite.json)
618 PASS, 0 failures/errors/skips. Первый запуск 514 tests / 1 failure / 11 errors /
13 skips отклонён из-за пропущенных prerequisites javac/PATH/workflow link/JSON_JAR;
после исправления окружения весь набор повторён без ослабления assertions.
Это local suite, не полный Android/Python CI выпуска.

Пара Natro208021414/Navigator739564658; Music8/Helper71 прежние. Release scoped
35 version/tooling + 10 source helper + 7 backup tests PASS отдельно, invalid
29 evidence/6 summaries отвергнуты. Migration actual body baselineRED→GREEN:
79 source versions335…413→414/same414/reject334/415/schema/no mutation, historical
methods unchanged. [Root storage review](docs/backup/2026-12-10-storage-review-381.json)
3 changed owners/98 unchanged, inventory101/unit6/actual archive core1 PASS;
policies/settings/defaults/schema/roots прежние. ANCS/радио/direct installer
поведение не менялось. Root release-critical/source review не заменяет APK checks.

Scoped SOURCE/local TEST подтверждены в своих границах; exact published runtime/
полный CI/recount/actual signed pair/API28/native/IPC/PUBLISH/readback381 OPEN.
Последний опубликованный380 остаётся прежним. FIELD380 отрицательный сохранён;
FIELD381 оба экрана/compact transitions/30мин/route/coldstart/resize/CPU/GC/frame
pacing/update безreboot/свежая notification/штатный Bluetooth/fullrestore/powerloss
OPEN. Native133/DNS/общая скорость старта и причина всех card gaps не объявлены
исправленными. Исторические release receipts/ledger prefix не переписываются.


## 10.12.2026 — 3.8.1: SOURCE/TEST/APK/PUBLISH PASS, FIELD OPEN

Продолжается прежний разрешённый scope S357/S358 и
[closeout381](docs/tasks/2026-12-10-release-closeout-381.md), без новых canonical
IDs и production changes. Применяются REL-001…011/013…017, BASE-001/004/006,
GATE-003/004/006, существующие CARD/MAP/NAV/DIAG/ANCS/NATRO/MUSIC/backup и
referenced physical gates. REL-012 N/A: новый дизайн приборки не создаётся.

Exact public runtime `317ec1db814dc778b7908f86b401747c52ee70fe`, tree
`88214ad126936e8cfe85d878d851236f292be504` сверены. Полный CI48486058783,
orchestrator `4215cb2f554e8fed085ad7bc83112d7958bf8439`, SUCCESS:
2894Android/540XML+618Python,0failures/errors/skips; independent recount,
совпадениеXML и required381migrationcase подтверждены. Counts local/scoped/
повторных проверок не прибавляются. SOURCE/full TEST PASS заменяют прежние OPEN
только этих стадий381; первая local environmental failure остаётся историей.

Окончательная signed pair/API28/native API/11DEX IPC checks PASS. Publisher
48581683163/commit6aa0a9c02859cc16fdafd18e38bb9e9da9710dca SUCCESS;
stable/latest release476897914/tag natro-v3.8.1 опубликован10.12.2026 в
18:35:34МСК (15:35:34Z).14assets/13SUMS и2publisher archives проверены;
independent anonymous updater/APK55/27 PASS, actual public APK hashes/bytes,
v2/v3/exactAPI28 совпадают с reviewed pair/manifests/reports. Anonymous source
inventory PASS:5610files/647dirs/48exec/125264584blob bytes,0differences;
asset861031515/52166188bytes/SHA256
e50d2a394cbb66d10034f2f57dc1e51001ddb9fd77c169287a0018581b747c37.
Release branch иtag подтверждены на317ec1db до every-path/blob/mode inventory.
SOURCE/TEST/APK/PUBLISH PASS заменяют OPEN только этих стадий381. Closeout
публикуется отдельным документационным коммитом; runtime tag/archive/APK
неизменны. Receipts связаны в протоколе381 и closeout.

Отрицательный FIELD380 сохранён. Исправленный blanket geometry отказ callback
не объявляется причиной всех69,434с software gaps;7geometryunknown samples —
корреляция. Journal35,184% относится к replay старого input, не381 поездке.
Непрерывность HUD/приборки/30мин/compact transitions/coldstart/CPU/GC/frame pacing,
установка/update безreboot/новое уведомление/штатныйBluetooth и fullrestore/
powerloss остаются FIELD OPEN. Native133/DNS/общая скорость старта не объявляются
исправленными. Подробные evidence/limits — в актуальной матрице381 и closeout.

## 10.12.2026 — исправления после отрицательной проверки 3.8.1

По результатам поездки пользователь поручил исправить восстановление ANCS и переключение таблички. Применяются прежние требования CARD-017/018/025/026, MAP-033/054, GATE-061/096, REL-002/005/006/017. Два провала длились 25,831 и 22,615 секунды. В одном случае возвращается подсказка у поворота, в другом закреплённая команда уже относится к новому повороту. До перезагрузки было шесть отказов GATT 133. После сброса лимита и смены внутреннего сеанса повторы продолжились. Полевой результат 3.8.1 по указанным сценариям отрицательный. Повторная проверка в автомобиле требуется после изменения кода. [Журнал наблюдений](docs/diagnostics/FIELD_3_8_1_2026_12_10_RU.md) и [критерии 3.8.2](docs/tasks/2026-12-10-field-fixes-382.md).

## 10.12.2026 — публикация 3.8.2

Комплект 3.8.2 для установки поверх 3.8.1 опубликован 10.12.2026 в 19:26:55 по Москве. Применены REL-001…011/013…017, BASE-001/004/006, GATE-003/004 и ранее записанные критерии ANCS и CARD. SOURCE, TEST, APK и PUBLISH подтверждены. Полная сборка прошла 2895 Android-тестов и 622 Python-тестов. Ошибок и пропусков нет. Проверены обе копии 540 XML-отчётов и профильные тесты восстановления ANCS и переходов таблички. Исходный коммит `4100b84bb878662aaa03dd7637faa4d4b61ea6a3`, дерево `180ba5a6d132b883f0473569d5d76039d87e6f51`, CI 48588623302, публикация 48592207159. На автомобиле остаётся проверить получение нового уведомления после обновления без перезагрузки магнитолы, а также видимость и правильность стрелки при смене формы таблички на HUD и приборке. [Проверки и границы доказательств](docs/releases/3.8.2/README_RU.md).

## 10.12.2026 — сравнительный тест лимита захвата карточки после выпуска 3.8.2

Уточнение свидетельств для действующих требований CARD-011/017/018/019/020/026 и NAV-019/020/021. На опубликованном коде 3.8.2 сравнительный стенд воспроизводит преждевременный отказ `capture_budget` на неподвижной карте. Восемь вариантов изображения в десяти потенциальных позициях расходуют лимит 64 пар ещё до запроса пикселей, в том числе из-за резерва у края экрана. На тех же входах 3.8.1 распознаёт единственный правильный манёвр. Исправление должно восстанавливать такое распознавание при размерах 240 × 100 и 1176 × 597 и сохранять проверку остальных возможных источников при реальном движении, в том числе между участками захвата. Неоднозначность, непроверенный конкурент и фактическое исчерпание ресурса исключают новую привязку. Сохраняются ограничения по времени, пикселям и работе, а также актуальность манёвра.

Предыдущая полная CI опубликованной 3.8.2 остаётся в истории. Отдельный сравнительный тест уточняет её покрытие. Новых полевых записей 3.8.2 среди изученных материалов нет. Физические проверки на HUD, приборке и восстановление ANCS после установки остаются открытыми. [Данные сравнения и история поездок](docs/diagnostics/AUDIT_THROUGH_3_8_2_2026_12_10_RU.md) · [Задача и критерии исправления](docs/tasks/2026-12-10-card-budget-repair.md).

## 11.12.2026 — подготовка 3.8.3

Для установки поверх 3.8.2 выбраны коды Natro 208021416 и Navigator 739564660. В Навигатор входит [исправление пропуска видимой таблички](docs/tasks/2026-12-10-card-budget-repair.md). Для прежних резервных копий Natro обновлена верхняя граница совместимости. [Проверки подготовки](docs/tasks/2026-12-11-383-packaging.md).

## 11.12.2026 — опубликованный комплект 3.8.3

Natro 208021416 и Навигатор 739564660 доступны для установки поверх 3.8.2. Полная сборка исходников `a6165cd7b0b547e8a59aef4302a13c2bad3eefcb` прошла 2896 Android-тестов и 624 Python-тестов. У обоих APK проверены подпись и параметры обновления. Публичные файлы и архив исходников сверены. Полевые проверки подсказки и ANCS остаются открытыми. [Протокол выпуска](docs/releases/3.8.3/README_RU.md).

## 11.12.2026 — полевой результат после установки 3.8.3

На KX11 при прямом обновлении с 3.8.1 без перезагрузки ANCS восстановил доставку и передал новое уведомление окну. Разрыв работающего соединения со статусом 19 был устранён за 7,8 с. При двух манёврах HUD терял входные данные на 36,74 и 29,25 с. Все сохранённые результаты распознавания обходились без отказа по лимиту пар. Полевая непрерывность CARD-018/GATE-107 и физическая видимость уведомления ANCS-001/GATE-096 остаются открытыми. [Полевой разбор](docs/diagnostics/FIELD_3_8_3_2026_12_11_RU.md).

## 11.12.2026 — переход к подсказке у поворота в исходниках 3.8.4

Для CARD-017/018/019/026 и GATE-058/107 исправлена привязка подсказки к позиции на активном маршруте. В стендовом сценарии два маршрута проходят через один перекрёсток. Код 3.8.3 мог присвоить полосам другого маршрута ключ текущего манёвра. Сквозной тест с двумя правыми поворотами подтвердил получение штатной стрелки и обновлённого расстояния для текущего манёвра после скрытия верхней таблички. Дополнительно исправлена гонка при смене положения метки между отрисовкой и чтением её точки крепления. Для просмотра данных до первой привязки журнал теперь различает обновления расстояния у нескольких экземпляров подсказки. Проверенные Java-интерфейсы основного окна Навигатора дают содержимое экземпляра и позицию аннотации раздельно. После смены формы приложение по-прежнему проверяет штатное изображение. Величина перерыва при съезде и развороте на новой версии требует поездки на KX11. [Исправление и проверка координат](docs/tasks/2026-12-11-384-route-annotation.md) · [Проверка источников в подписанном Навигаторе](docs/tasks/2026-12-11-384-native-source.md) · [Данные до первой привязки](docs/tasks/2026-12-11-384-map-command-observation.md).

## 11.12.2026 — опубликованный комплект 3.8.4

Natro 208021417 и Навигатор 739564661 опубликованы для обновления поверх 3.8.3. Проверены тесты сборки `f73f93d0e3b770c7a1f399b4da4a26c6ecd446f8` (2897 Android и 630 Python), подписи обоих APK на Android 9, общедоступные файлы и архив исходников. Исправление маршрутной точки воспроизведено на стенде. Полевой переход к подсказке у поворота на KX11 остаётся открытым для CARD-018/GATE-107. [Протокол 3.8.4](docs/releases/3.8.4/README_RU.md).

## 11.12.2026 — полевая проверка таблички и ANCS на 3.8.4

На KX11 штатная подсказка оставалась видна у поворота, а HUD не получил команду как минимум 21,03 с до выгрузки. Новый журнал зафиксировал свежую дистанцию отдельного экземпляра и несовпадение изображения. После установки без перезагрузки сервис ANCS запустился, но 11 попыток завершились ошибкой GATT 133. CARD-018/GATE-107 и ANCS-001/GATE-096 остаются открытыми. [Разбор поездки](docs/diagnostics/FIELD_3_8_4_2026_12_11_RU.md).

## 11.12.2026 — доработка перехода таблички и восстановления ANCS для 3.8.5

Для CARD-017/018/019/026 и GATE-058/107 добавлено ограниченное сопоставление полной штатной подсказки у верхней границы карты с проверкой конкурентов. Журнал различает непроверяемое расположение и несовпадение изображения. Для ANCS-001/002/003/006/012–015 и GATE-061/096 выделена свежая connectable-реклама сохранённой пары и ограничен темп следующих прямых попыток после повторных 133 с резервной попыткой при недоступном сканировании. Эти исправления относятся к воспроизведённым сценариям. Доставка новой подсказки на HUD и приборку и восстановление ANCS после установки без перезагрузки требуют полевой проверки. [Изменения и проверки](docs/tasks/2026-12-11-field-fixes-385.md).

## 11.12.2026 — опубликованный комплект 3.8.5

Сборка `685be445152f568a8ec614441afbcf307fde13a7` прошла 2898 Android-тестов и 635 Python-тестов. Опубликованная пара скачана независимо. На KX11 остаются открытыми CARD-018/GATE-107 и ANCS-001/GATE-096. В поездке нужно проверить переход от верхней таблички к подсказке у поворота и обратно на HUD и приборке, включая два близких однотипных манёвра. После обновления поверх 3.8.4 без перезагрузки магнитолы нужно дождаться READY, получить новое уведомление с iPhone и проверить штатные Bluetooth-профили. [Протокол выпуска](docs/releases/3.8.5/README_RU.md).

## 12.12.2026 — уточнение по журналам и коду 3.8.5

Для CARD-017/018/019/026 и GATE-058/107 уточнена длительность последнего перерыва на входе HUD 3.8.4 по хвосту операций — 21,876 с. На коде 3.8.5 воспроизведены отказ при малом смещении и подмена дистанции соседнего поворота. Для ANCS-001/002/003/006/012–015 и GATE-061/096 исследованы группировка ошибок 133 и повторные вызовы до первого ответа. Для NATRO-028/031 и UPDATE-CENTER-349 описаны повторный старт интеграций и риски системных запросов. Прежние критерии действуют. Эксперименты ограничены стендом, проверка 3.8.5 на KX11 открыта. [Доказательства и дальнейшие проверки](docs/diagnostics/AUDIT_3_8_5_2026_12_12_RU.md).

## 12.12.2026 — прямые данные манёвра в Навигаторе 3.8.5

Для CARD-017/018/019/026 и GATE-058/107 статически проверены Guidance.getNextManeuver() и интерфейс BackgroundGuidancePanel. Мост 3.8.5 самостоятельно выбирает ближайшую аннотацию Windshield. Открыта проверка выбора NaviKit и привязки штатной графики к участку маршрута без зависимости основной таблички от кадра. Проверить на KX11 переход в обе стороны, соседние похожие повороты и смену маршрута на HUD и приборке. Прежние требования и критерии сохранены. Реализация и полевое подтверждение отсутствуют. [Доказательства и ограничения](docs/diagnostics/AUDIT_3_8_5_2026_12_12_RU.md#прямой-выбор-манёвра-в-navikit).

## 12.12.2026 — источник табличек и переподключение ANCS после установки

Решение владельца для CARD-017/018/019/026 и GATE-058/107 заменяет зависимость от видимости штатной подсказки и подтверждения пикселями основного экрана. Выбор манёвра и расстояния должен опираться на данные активного маршрута и штатные команды. Сохранить исходные ресурсы, отдельное размещение дополнительной подсказки, запрет подмены соседним манёвром, очистку при отмене и независимость основной карточки на HUD и приборке. Для ANCS-001/002/003/006/012–015 и GATE-061/096 требуется восстановление после обновления без перезагрузки. Прочие компоненты не менять. [План и критерии проверки](docs/tasks/2026-12-12-guidance-ancs-386.md).

В исходниках 3.8.6 выбор манёвра и расстояния переведён на NaviKit с проверкой аннотаций текущего маршрута, исходных команд и двух соседних дистанций. Основная карточка и привязка дополнительного знака не требуют чтения пикселей. Повтор 22-секундного интервала прошёл для обоих получателей на моделируемом маршруте. Для ANCS реализована одна попытка без повторного connect после двух медленных 133 в одной серии. Факт реального восстановления после обновления и работа табличек на KX11 остаются открытыми. [Результаты и ограничения 3.8.6](docs/tasks/2026-12-12-guidance-ancs-386.md).

## 12.12.2026 — публикация Natro и Навигатора 3.8.6

Для REL-001–011/013–015/017 подтверждены SOURCE, TEST, APK и PUBLISH. Из коммита `6e8d335634d5d637ac20b631b59fad8fa75da555` собрана и опубликована пара 208021419 и 739564663. Прошли 2 901 тест Android и 659 тестов Python. Сверены стабильный сертификат, параметры обновления с 3.8.5, протокол пары и публичная выдача обоих APK и архива исходников. [Протокол 3.8.6](docs/releases/3.8.6/README_RU.md).

Требования не заменяются. Для CARD-017/018/019/020/026, MAP-033/054 и GATE-058/060/107 на KX11 остаётся проверить смену положения подсказки на HUD и приборке и точность дистанции. Для ANCS-001/002/003/006/012–015 и GATE-061/096 открыты причины 133 и проверка нового уведомления после обновления без перезагрузки. Музыка и Helper без изменений. [Критерии FIELD](docs/tasks/2026-12-12-guidance-ancs-386.md).

## 12.12.2026 — ANCS после замены APK и два коротких ожидания при долгом 133

Уточнение ANCS-001/002/003/004/006/012–015, GATE-061/096 и UPDATE-CENTER-349 по решению владельца. Отдельная ветка от исходников 3.8.6. Только после подтверждённой замены Natro для сохранённой пары ограничить два окна поиска после второго и третьего медленных первых ответов 133 разных клиентов восемью секундами каждое, сохраняя меньший остаток. До соединения 133 не пополняет счётчик проблем кэша. Сохранить штатную установку, обычный запуск, пробу 3.8.6, проверку телефона и завершение клиента до следующей попытки. [Границы, тесты и критерии проверки](docs/tasks/2026-12-12-ancs-update-133.md). Полевой критерий нового уведомления без перезагрузки и пересопряжения открыт.

Исследование 12.12.2026 по ANCS-001/003 и GATE-096. До установки 3.7.2 обнаружены три ответа 133 в прежнем процессе. В 3.8.4 зафиксированы два повторных вызова до первого ответа Android. [Сверка с документацией и проверка гипотезы о сохранении сеанса](docs/tasks/2026-12-12-ancs-update-133.md#как-применять-документацию-android-9-и-apple-ancs). Отдельный пакет остаётся гипотезой. Требования, поведение и состав поставки не изменены.

## 12.12.2026 — проверка управления BLE от запуска до уведомления

Для ANCS-001/002/003/004/006/012–015, GATE-061/096 и BLUETOOTH_COEXISTENCE выполнен [аудит исходников, журналов и API 28](docs/diagnostics/ble-2026-12-12/README.md) на коммите 3fea6e81b93625bb82b9b13bfe4205b36763b261. В 3.8.1 после обрыва со статусом 40 при поздней регистрации клиент закрыт без реального повтора. На стенде воспроизведено смешение ступени ожидания и счётчика попыток. Для 31 долгого 133 после замены пакета видны повторы до первого ответа. Причинная связь с 133 не доказана. Отдельно проверены устаревшие ответы Helper, состояния радио, явная привязка, обратная роль и реакции на ошибки подписки и уведомлений. Штатные 2 910 Android-тестов и 77 профильных проверок прошли. Дополнительные сценарии зафиксировали дефекты. Требования не заменяются. Изменений приложений и нового выпуска нет. FIELD открыт до проверки на KX11 с сохранённой парой, работающими штатными профилями и доставкой нового уведомления без перезагрузки.

## 12.12.2026 — проверка первоначальной и повторной привязки iPhone

Для ANCS-001/002/003/004/006/012–015, GATE-061/096 и BLUETOOTH_COEXISTENCE зафиксированы [проверки регистрации на 1bafa77 и анализ Helper 71](docs/diagnostics/enrollment-2026-12-12/README.md). SOURCE и TEST подтверждают штатный обмен, но выявляют рассогласование выбранного телефона и службы, двух запусков и отмены, устаревшую запись в памяти после восстановления. Журналы 13 запусков после замены пакета показывают использование действующей записи. Причинная связь найденных дефектов с 133 не установлена. Требования не заменяются. Изменений приложений и выпуска нет. FIELD и контрольные проверки на KX11 открыты.

## 12.12.2026 — замена iPhone, отсутствие телефона и кода

Уточнение к ANCS-001/002/003/004/006/012–015, GATE-061/096 и BLUETOOTH_COEXISTENCE. Владелец сообщил о переходе после 26 октября, нескольких разных отказах, включая поиск и отсутствие кода. [Сравнение журналов и моделирование](docs/diagnostics/iphone-switch-2026-12-12/README.md) на 601f02b подтверждает смену выбранного адреса между доступными фрагментами 25.10 и 07.11, но не причину отсутствия кода. После смены запись уже читалась. Проверены конфликт старой записи с новым выбором, очередность запуска окна Helper и задержка появления адреса в Android. Ранее описанное отсутствие событий ручной настройки в 62 уникальных архивах Natro-diagnostics остаётся верным. В отдельном архиве за 15.08 найдена такая последовательность, вне интервала замены. Код и требования не изменялись. FIELD для механизма смены и контрольные проверки на KX11 открыты.

## 12.12.2026 — управление звонками и музыкой на KX11

Уточнение к ANCS-012, ANCS-006, ANCS-001 и BLUETOOTH_COEXISTENCE. [Анализ прошивки и журналов](docs/diagnostics/phone-profiles-2026-12-12/README.md) на 1dc5c4a подтверждает штатные раздельные запросы HFP Client и A2DP Sink. Текущий общий признак подключения не подтверждает готовность обоих. В приложении не запрошены разрешения DM. Отказ конкретному iPhone и доступ из приложения требуют проверки. FIELD открыт. Требования не заменяются, алгоритмы подключения и восстановления ANCS не менялись.

## 12.12.2026 — доступ ADB при сопряжении KX11

Уточнение к ADB-006/007, ANCS-001/006/012/013 и BLUETOOTH_COEXISTENCE по вопросу владельца о дополнительных правах. [Историческая проверка UID и анализ системного сопряжения](docs/diagnostics/phone-profiles-2026-12-12/pairing.md) дополняет прежние данные об ответе adbd. Найдены три снимка UID 0 и семь отметок подтверждения root из Natro в операциях HUD. Эти операции не подтверждают вызов Bluetooth и не дают приложению полномочия iOS. FIELD для Bluetooth остаётся открытым. Ранее принятые правила не заменяются, изменения продукта не вносились.

## 12.12.2026 — офлайн-проверка полномочий и приоритетов KX11

Дополнение к ADB-006/007, ANCS-001/006/012/013 и BLUETOOTH_COEXISTENCE. [Проверена возможность уточнить выводы без автомобиля](docs/diagnostics/phone-profiles-2026-12-12/offline/README.md) на f692733. Для ответа на числовую сверку определены условия до вызова native. Адресное ограничение по профилю работает на уровне проверки приоритета, но DM может его снять. Уточняется прежняя неопределённость об адресной блокировке. Постоянный запрет и режим только для входящих требуют отдельной проверки. Код приложений и требования не менялись. FIELD для Bluetooth открыт.

## 12.12.2026 — сторонние приложения для управления Bluetooth

Уточнение к ADB-006/007, ANCS-001/006/012/013 и BLUETOOTH_COEXISTENCE. [Анализ проектов и тесты правил DiPlay](docs/diagnostics/phone-profiles-2026-12-12/third-party/README.md) на b3b823c подтверждают стороннюю практику временного запрета музыкального профиля для выбранного телефона на KX11. При имитации двух сбоев прежняя настройка не восстанавливается. Это не приёмка Natro, не обоснование сброса профилей при 133 и не замена требований. FIELD для Natro остаётся открытым.

## 12.12.2026 — DiPlay-Monjaro и восстановление ANCS

Уточнение к ANCS-001/006/012/013 и BLUETOOTH_COEXISTENCE. [Аудит исходников DiPlay-Monjaro](docs/diagnostics/phone-profiles-2026-12-12/diplay-133/README.md) не выявил обработчика GATT 133. Проверка RFCOMM и повторное отключение A2DP Sink решают другие задачи. SOURCE и статический TEST ограничены опубликованными деревьями. Условия приёмки Natro без изменений, APK и FIELD открыты.

## 12.12.2026 — возможности CarPlay для данных iPhone

Уточнение к ANCS-001/005/011/012 и NOTIF-001. [Сопоставление CarPlay с ANCS и Helper](docs/diagnostics/phone-profiles-2026-12-12/carplay/README.md) выявило частичное перекрытие телеметрии в сторонних системах. Выдача уведомлений с текстом, блокировки и поколения сети активной SIM на KX11 не подтверждена. SOURCE и статическая проверка. Условия приёмки прежние, APK и FIELD открыты.

## 12.12.2026 — системные дампы Bluetooth KX11

Дополнение к ANCS-001/004/006/012, ADB-007 и BLUETOOTH_COEXISTENCE. [Анализ прошивки и записей HCI](docs/diagnostics/ble-2026-12-12/system/README.md) разделяет отмену соединения, распознавание адреса и сбой ATT после подключения. SOURCE и TEST выполнены по архивам. FIELD для декабрьского 133 открыт, требования к сопряжению и восстановлению прежние.

## 12.12.2026 — распознавание адресов BLE и 133

Уточнение к ANCS-001/002/003/004/006/012–015 и BLUETOOTH_COEXISTENCE. [Проверены 13 сеансов замены APK, шесть архивов KX11, выбор адреса и обработка отказов AOSP Pie](docs/diagnostics/ble-2026-12-12/address/README.md). В семи сеансах первая видимая попытка дала 133, в трёх из них вторая дошла до DELIVERY_READY. Автоматический сброс пары по одному коду не обоснован. Причина на текущей прошивке открыта. Требования и рабочее поведение без изменений.

## 12.12.2026 — повторное использование канала GATT

ANCS-001/002/003/006/013–015 и BLUETOOTH_COEXISTENCE. [Уточнение по 13 тегам и стенду Android 9](docs/diagnostics/ble-2026-12-12/reuse/README.md) заменяет трактовку gatt=false как отсутствия системного соединения. Системный статус общий, доставка требует живого владельца ANCS. Подтверждённое состояние работающего клиента сохраняется при повторном применении тех же настроек. Фактическое состояние канала KX11 при обновлении открыто. Критерии и поведение без изменений.

## 12.12.2026 — 1 000 парных проверок состояния GATT при обновлении

ANCS-001/002/003/004/006/013–015, GATE-096 и BLUETOOTH_COEXISTENCE. [Стенд Natro и Android 9](docs/diagnostics/ble-2026-12-12/compare1000/README.md) сравнил десять правил на 1 000 синтетических входов. Базовый путь и дополнительный опрос совпали в 1 000 парах. Из 350 запросов, пропущенных при общем CONNECTED, в базовом варианте 200 доходили до готовности ANCS. Проверка дескрипторов требует собственного клиента. Результаты касаются первого открытия, полевые показатели остаются открытыми. Рабочий код и требования не изменялись.

## 12.12.2026 — сравнение клиентов ANCS при обновлении Android-приложения

Уточнение к ANCS-001/002/003/004/006/012–015, GATE-096, UPDATE-CENTER-349 и BLUETOOTH_COEXISTENCE. [Исходники, проверка фильтров API 28 и длительности запросов на KX11](docs/diagnostics/ble-2026-12-12/apk-examples/README.md). Фильтр основного BootReceiver Natro принимает событие без URI. В 13 архивных сеансах обновлений два повторных GATT-подключения состоялись через 14,327 и 15,520 с. Сроки из других проектов не приняты за норматив. SOURCE/TEST, прежний FIELD по журналам, проверка доставки на новой версии OPEN. Ничего не заменяется, требования, поведение и условия приёмки сохранены.

## 12.12.2026 — парное моделирование 40 алгоритмов ANCS

Уточнение к ANCS-001/002/003/004/006/012–015, GATE-096, UPDATE-CENTER-349 и BLUETOOTH_COEXISTENCE. [640 000 строк сравнения](docs/diagnostics/ble-2026-12-12/variants1000/README.md) на стенде с виртуальными часами. Из 1 000 попыток основной серии scan_mixed получил 889 событий против 894 у базы, в контрольной серии 875 против 836. Вариант с поиском до 5 с и интервалами 5 и 12 с выбран только для проверки в автомобиле. SOURCE/TEST, действующий FIELD OPEN. Ничего не заменяется. Требования и критерии приёмки сохранены. Изменений APK нет.

## 12.12.2026 — проверка адресного снятия старой регистрации после обновления

Уточнение к ANCS-001/002/003/004/006/012–015, ADB-006/007, GATE-096, UPDATE-CENTER-349 и BLUETOOTH_COEXISTENCE. [Стенд Pie и 1 000 парных входов](docs/diagnostics/ble-2026-12-12/stale1000/README.md) выявили риск ошибочного снятия по повторно выданному номеру. В серии с 20 устранимыми блокировками при идеальной проверке владельца и у базы по 894 тестовых события к 150 с. Исторический FIELD по повторной выдаче номеров, SOURCE/TEST по модели. Причина ошибки при текущем обновлении OPEN. Рабочая реализация не меняется, прежние критерии сохранены.

## 12.12.2026 — ANCS-006, расширенная диагностика ошибок Bluetooth

Владелец запросил [отдельную ветку диагностики Bluetooth](docs/tasks/2026-12-12-bluetooth-error-diagnostics.md). Уточнение ANCS-006 и DIAG-001…004/008/009, ничего не заменяет. При ошибке Android Central сопоставлять код, состояние, время и принадлежность callback. При включённой подробной записи разрешён ограниченный фоновый разбор доступных системных записей о сбое через ранее настроенный локальный ADB. Сохранять только обезличенные метаданные. Отсутствие источника, неоднозначное совпадение, код 133 и локальное завершение не устанавливают причину сбоя. Повторные запросы и завершение GATT без изменений. Связи и проверки ANCS-001…007/012…015, ADB-002/006/007, GATE-061/096/102, NOTIF, DIAG-313-WAL и REL в отчёте. SOURCE и локальные TEST подтверждены, 365 JUnit и 106 проверок из наборов Python. Стенд подтвердил различение доступных сигналов, но не позволяет установить причину полевых 133 по одному коду. Выпуск APK вне задачи, FIELD открыт.

## 13.12.2026 — отрисовка подсказок фабрикой Яндекса в ветке диагностики Bluetooth

По запросу владельца для CARD-017/018/019/020/026 и MAP-033/054 в 3.8.7 допускается получать штатную графику от собственной инстанции фабрики Яндекса по данным текущего манёвра. Это уточняет источник графики и снимает необходимость ожидать создания видимой таблички основного Навигатора. Сохраняются запрет захвата экрана и самодельных стрелок, проверки актуальности, штатные ресурсы, настройки, независимое размещение на HUD и приборке и условия очистки. Владелец подтвердил действующее решение 06.12.2026 по CARD-026. На обоих экранах сохранять и обновлять основную карточку текущего манёвра независимо от появления или исчезновения знака на карте. Знак показывать дополнительно. С 800 м проверять наличие места отдельно на каждом экране. Для появления знака нужны 400 мс устойчивого размещения и запас под тело таблички. Ближе 20 м новый показ не начинать. При потере места убирать только дополнительный знак. Правила очистки при потере актуальности имеют приоритет. Условия телефонной диагностики и восстановления ANCS в выбранной ветке сохраняются. Критерии GATE-018/058/060/096/107 и [контрольный список](docs/tasks/2026-12-13-factory-387.md) требуют проверки на целевом комплекте.

Стенд 15 км и измеренная геометрия дополняют CARD-026 и MAP-032/033/054. В расчёте показ при первом свободном месте вызвал 41 появление знака на HUD и 19 на приборке. С проверкой запаса и ожиданием получилось по 17 появлений при трёх масштабах. Основная карточка сохранялась во всех синтетических кадрах с актуальным манёвром. Проверка не измеряет доставку данных из нативного движка или смену кадра в автомобиле. Состояние FIELD открыто.

## 13.12.2026 — опубликованы Natro и Навигатор 3.8.7

Статус CARD-017–020/026, MAP-032/033/054, ANCS-001/003/004/006/012–015, DIAG-008 и REL-001–011/013–015/017. Условия приёмки не меняются. В [выпуске 3.8.7](https://github.com/AGKulikov/Status/releases/tag/natro-v3.8.7) от 13.12.2026 в 08:53:15 МСК сохранена постоянная основная карточка. Знак у манёвра дополнительный. Исходный коммит [`6fa420cbd3bcbb4d46208fc276552b827d24bd42`](https://github.com/AGKulikov/Status/tree/6fa420cbd3bcbb4d46208fc276552b827d24bd42) содержит код обоих приложений. [Сборка](https://github.com/AGKulikov/Status/actions/runs/49072186707) и [публикация](https://github.com/AGKulikov/Status/actions/runs/49073585223) завершены. Тесты Android (2935) и Python (670) прошли без пропусков. Подтверждены подписи двух APK на API 28, совпадение исходников, контрольных сумм и выбор обеих версий в канале обновлений. Проверка на KX11 остаётся открытой. [Отчёты и оставшиеся проверки](docs/releases/3.8.7/README_RU.md).

## 13.12.2026 — FIELD 3.8.7, нижняя строка карточки на HUD

[Проверка по видео, фотографиям, журналу и коду](docs/diagnostics/FIELD_3_8_7_2026_12_13_RU.md) дополняет CARD-011/012/015/017–020/025/026 и MAP-033/054. Основная карточка на записи сохранялась при обновлении расстояния, нижняя строка с полосами дважды исчезла. Обнаружен визуальный дубль «затем». На стенде воспроизведены оба эффекта. Условие появления на каждом кадре поездки не установлено. Проверки GATE-035/036/041/060/077/107 остаются открыты, включая отдельный следующий манёвр и номер съезда. Действующие решения и выпущенные APK не меняются.

## 13.12.2026 — ANCS-006, проверка 3.8.7 на KX11

[Данные поездки](docs/diagnostics/FIELD_3_8_7_2026_12_13_RU.md) дополняют свидетельства по ANCS-006. Успешный запуск после замены пакета и пять передач на показ до отказа. Далее запись Control Point вернула 162, Natro закрыл соединение. После краткого восстановления получен 22. Готовность обеих подписок восстановлена через 9,27 с от первой ошибки. Свежая доставка после этого открыта. Условия приёмки и версия не меняются.

## 13.12.2026 — уточнения по результатам проверки 3.8.7, подготовка 3.8.8

[Задача 3.8.8](docs/tasks/2026-12-13-fixes-388.md) уточняет CARD-011/012/015/017–020/025/026, MAP-033/054. Заменяется привязка нижней строки к сроку действия команды планшета. Для «затем» проверить штатную связь с последующим манёвром и отдельную позицию маршрута. Дистанцию отсчитывать между манёврами. Учитывать полосы и указатели следующей позиции. Сохранить номер съезда или поворота, оригинальную графику, главную карточку и независимый дополнительный знак. Актуальность маршрута обязательна.

ANCS-001/006/012–015, DIAG-001–004/008/009, ADB-002/006/007. При ответе 162 на запись текущего запроса атрибутов до начала поступления данных отменить только этот запрос и продолжить очередь. Отказы транспорта и потеря связи сохраняют отдельное восстановление. Диагностика при наличии разрешённой подробной записи может использовать известную локальную точку работающего ADB, включая проверенный адрес самого устройства, с имеющимся ключом. Не искать удалённые устройства, не менять привязку, права и состояние ADB. Фиксировать доступность диагностических данных отдельно от причины разрыва. Условия GATE-035/036/041/060/077/096/102/107 и [приёмка на KX11](docs/releases/3.8.8/README_RU.md) остаются открыты до проверки.

## 13.12.2026 — опубликованы Natro и Навигатор 3.8.8

Статус CARD-011/012/015/017–020/025/026, MAP-033/054, ANCS-001/006/012–015, ADB-002/006/007, DIAG-001–004/008/009, REL-001–011/013–017. Условия приёмки не меняются. [Выпуск 3.8.8](https://github.com/AGKulikov/Status/releases/tag/natro-v3.8.8) опубликован 13.12.2026 в 11:32:27 МСК. [Исходный коммит](https://github.com/AGKulikov/Status/tree/baee50eb45487e228616c17f0df22436c23103df) содержит код обоих приложений. [Сборка](https://github.com/AGKulikov/Status/actions/runs/49086244956) и [публикация](https://github.com/AGKulikov/Status/actions/runs/49087336434) завершены. Тесты Android (2952) и Python (672) прошли без пропусков. Подтверждены подписи двух APK на API 28, совпадение исходников, контрольных сумм и выбор обеих версий в канале обновлений. Проверка на KX11 остаётся открытой. [Отчёты и оставшиеся проверки](docs/releases/3.8.8/README_RU.md).

## 13.12.2026 — наблюдения на KX11 после обновления 3.8.8

[Поездка с 3.8.8](docs/diagnostics/FIELD_3_8_8_2026_12_13_RU.md). Частичная FIELD для CARD-017–020/026, MAP-033/054, ANCS-001/003/006, DIAG-008 и ADB-002. Основная карточка HUD сохранялась по журналу. На четырёх манёврах не было повторного «затем». На карте приборки при смене подсказки с полосами между ожиданием места и готовностью знака прошло 596 мс. Надо проверить смену изображения и доступность места на HUD.

После замены пакета обе подписки ANCS готовы за 25,10 с. Первое ожидание соединения заняло 16,83 с от начала вызовов. Повтор записи Service Changed после кода 14 успешен. Новое уведомление передано на показ за 794 мс. Отказ 162, разрыв и системная диагностика при нём в этом сеансе не проверены. Сохраняются критерии GATE-035/041/061/077/096/102/107. Новых требований и изменений поведения нет. SOURCE, TEST, APK и PUBLISH подтверждены только в ранее указанном объёме [проверок выпуска](docs/releases/3.8.8/README_RU.md).

## 13.12.2026 — уточнения по результатам проверки 3.8.8, подготовка 3.8.9

[Задача 3.8.9](docs/tasks/2026-12-13-fixes-389.md) уточняет CARD-017–020/026 и MAP-032–034/038/040/054. Смена полос у того же манёвра сама по себе не требует повторной задержки входа. Ограничения по времени актуальности, защите курсора и другим препятствиям сохраняются. Для тесного окна учитывать фактические границы видимой части знака и штатную графику. GATE-018/019/026/035/036/041/058/060/077/085/107 остаются открыты до проверки на автомобиле.

ANCS-001/003/006/012–015, ADB-002/006/007, DIAG-001–004/008/009. Ранее фиксированное ожидание первого ответа можно сократить только при подтверждённой регистрации без ответа после замены пакета с сохранённым iPhone. Сохранить предел повторов, возможность позднего подключения, защиту от устаревших событий и восстановление после 133. Ограничение запуска системной диагностики от 12 декабря только ошибкой соединения расширено на длительное ожидание и первую ошибку дескриптора. Требуются отдельные лимиты, локальный ADB с известным ключом, защита данных и приоритет сбора при ошибке соединения. Не менять глобальное состояние Bluetooth, настройки сопряжения и права. GATE-061/096/102 остаются открыты. [Приёмка](docs/releases/3.8.9/README_RU.md).

## 13.12.2026 — опубликованы Natro и Навигатор 3.8.9

Статус CARD-011/012/015/017–020/025/026, MAP-032–034/038/040/054, ANCS-001–007/012–015, ADB-002/006/007, DIAG-001–004/008/009, REL-001–011/013–017. Условия приёмки не меняются. [Выпуск 3.8.9](https://github.com/AGKulikov/Status/releases/tag/natro-v3.8.9) опубликован 13.12.2026 в 13:24:00 МСК. [Исходный коммит](https://github.com/AGKulikov/Status/tree/c3c399837097679a16df5ac803ab9c52dad4105d) содержит код обоих приложений. [Сборка](https://github.com/AGKulikov/Status/actions/runs/49096167373) и [публикация](https://github.com/AGKulikov/Status/actions/runs/49097762005) завершены. Тесты Android (2963) и Python (678) прошли без пропусков. Подтверждены подписи двух APK на API 28, совпадение исходников, контрольных сумм и выбор обеих версий в канале обновлений. Проверка на KX11 остаётся открытой. [Отчёты и оставшиеся проверки](docs/releases/3.8.9/README_RU.md).

## 13.12.2026 — проверка 3.8.9 на KX11

[Полевая проверка Natro и Навигатора 3.8.9](docs/diagnostics/FIELD_3_8_9_2026_12_13_RU.md), код c3c399837097679a16df5ac803ab9c52dad4105d. ANCS-001/003/006/012–015, ADB-002/006/007, DIAG-001–004/008/009, GATE-096. Пять ошибок 133 на 3.8.8 до замены пакета и десять на 3.8.9. Проверка через 3,010 с сработала. За 11 мин 14 с ANCS не подключился. Время до 133 от начала вызовов каждого клиента составило 30,005–30,020 с на 3.8.9. Системные данные прочитаны в 15 снимках, связь таймера с конкретным клиентом требует проверки.

CARD-011/012/015/017–020/025/026, MAP-032–034/038/040/054, GATE-035/036/041/058. Основная карточка HUD передавалась во всех 22 контрольных записях. Дважды в данных возвращался прежний манёвр. На приборке новый знак с полосами дважды загружался при сохранении старого. На HUD при левом съезде между снятием и следующей готовностью прошло 9,79 с. Открыты актуальность подсказки, размещение и короткие прерывания на обеих картах.

После Алисы медиасессия вернулась в PLAYING за 2,126 с. Позже во время ошибок DNS у SprutHub Музыка приняла офлайн-очередь и не смогла вернуться онлайн в зарегистрированной повторной попытке. Дальнейший режим и фактический звук неизвестны. SprutHub повторно синхронизировал 246 устройств после возврата Wi‑Fi. FIELD частичный, восстановление ANCS не прошло проверку. SOURCE, TEST, APK, PUBLISH и критерии приёмки не менялись.

## 13.12.2026 — подготовка 3.9.0 по результатам проверки 3.8.9

[Задача и критерии](docs/tasks/2026-12-13-fixes-390.md). CARD-017–020/026 и MAP-032–034/038/040/054. При кратком возврате прежнего манёвра сопоставлять решение движка со свежей аннотацией и положением на маршруте. Проверять будущие пересечения знака с занятыми зонами без отмены текущих ограничений. ANCS-001–007/012–015, ADB-002/006/007, DIAG-001–004/008/009. Ограничить одинаковые повторы при серии таймаутов и проверять завершение HCI с учётом владельца. NATRO-031, MUSIC-WAVE-DIAG. Проверять доступность изменившейся сети для SprutHub и подтверждение реально применённой очереди Музыки. Не подменять автоматическую проверку управлением плеером. Прежние критерии и ограничения сохраняются.

## 14.12.2026 · Поправки 3.9.1 по двум поездкам и фото карточки

CARD-009/022/024/025. Для синей карточки манёвра на HUD и приборке владелец заменил раздельные регуляторы отступов двумя. Внутренние поля задают одну величину по периметру. Интервал между строками задаёт одинаковый зазор для каждой пары фактически показанных соседних строк, без резерва под пропуски и растягивания промежутков. Остальные параметры оформления и независимость профилей сохраняются.

CLUSTER-018/022/024/026–028, DIM, DIAG. При работающей и при отсутствующей приборке одинаково наблюдались готовое окно и режим 3. Они не подтверждают физический показ. Учитывать отложенный запуск автомобиля, повторно предъявлять панель при разрешённых условиях, сохранять историю отдельно от обычной ротации, не прерывать HUD и ANCS. Не вытеснять штатные меню.

ANCS-001–007/012–015, NOTIF, MAP, NAV, NATRO-031, MUSIC. Устранить циклы из-за отсутствия Helper, разделять возможные функции и доказанное доверие, сократить программное ожидание после ошибки 133. Не ослаблять авторизацию телефона. Проверить размещение дополнительных знаков на тесной карте, восстановление SprutHub и задержки по журналам. Условия и границы — docs/tasks/2026-12-14-fixes-391.md. FIELD открыт.

## 14.12.2026 · Выпуск 3.9.1 и границы проверки

REL-001–011/013–017, BASE, CLUSTER, DIM, CARD, MAP, NAV, ANCS, DIAG, MUSIC, NATRO-031. Поправки от 14 декабря реализованы. Пара опубликована 14.12.2026 в 19:35:22 МСК. SOURCE `6a768da31ab77921e17f7a134fe71e82c0cc384c`. TEST 3035 Android и 689 Python. APK и PUBLISH подтверждены для Natro 208021424 и Навигатора 739564668. FIELD по каждому затронутому пункту остаётся открытым. [Матрица и фактические границы](docs/tasks/2026-12-14-fixes-391.md) · [Проверки](docs/releases/3.9.1/README_RU.md). Данные автомобиля 14 декабря относятся к 3.9.0. Они не подтверждают работу 3.9.1. Новых самостоятельных требований нет.

## 15.12.2026 · Проверка привязки второй установки Helper 71 на 3.9.1

ANCS-001/002/004/006/012–015, GATE-061/096, BLUETOOTH_COEXISTENCE, CLUSTER-018/022/024/026–028, CARD-017–020/026, MAP, NAV, DIAG, NATRO-031 и MUSIC. [Журналы Natro и Helper, две фотографии и границы выводов](docs/diagnostics/FIELD_3_9_1_2026_12_15_RU.md). Из 12 сохранённых попыток Natro семь прошли сравнение кода, пять завершились через 30,37–30,51 с на защищённом чтении. Конфликт прежней записи подтверждён на фото отдельно. Три попытки повторного показа приборки остановлены проверкой пересечений. Отмечены три перерыва основной карточки HUD и четыре разрыва SprutHub. FIELD частичный, условия приёмки открыты. Новых требований и изменений приложений нет.

## 15.12.2026 · Привязка нового Helper и восстановление после запуска в 3.9.2

[Матрица задачи](docs/tasks/2026-12-15-fixes-392.md). ANCS-001–007/012–015, NOTIF, DIAG, HELPER-REL-001. Для той же установки Android и выбранного Classic iPhone разрешена замена установки Helper по явному подтверждению владельца при сверке нового кода. Это уточняет прежний безусловный отказ при другом Helper. Сохранить C4, зашифрованное чтение H, HFP, 60 секунд, точную проверку активного и ожидающего ключей и совместимость с прежней привязкой. При изменении попытки заново подтвердить код. Запрещён автоматический перенос доверия. Helper 72 поставляется отдельно.

CLUSTER-018/022/024/026–028, DIM, FIELD-002. Для повтора уже открытого окна в режиме 3 учитывать фактические границы подтверждённых нижних штатных задач. Оставить запрет при неопределённости и приоритетных окнах, сохранить бюджет трёх проверок с возможностью позднего пробуждения. CARD-017–020/026, MAP-032–034/038/040/054, NAV. Краткий сбой статуса допускает основную подсказку только при свежей согласованной аннотации, прогрессе и близости к маршруту. Не увеличивать срок показа непроверенного манёвра. Проверять свободное место для знака перед переключением.

NATRO-031, DIAG, BACKUP. При отказе DNS Ethernet выбирать только однозначную пригодную сеть и использовать её же для подключения к облаку SprutHub. Исключить повтор команд. Снизить частоту фоновых записей навигации после длительного сохранения, сохранить немедленные чтения и принудительную запись. Прочие условия стабильной пары, резервирования, защиты окон и диагностики без изменений. Проверка на машине и iPhone остаётся открытой.

## 15.12.2026 · Публикация 3.9.2 и отдельная сборка Helper 72

REL-001–017, ANCS, CARD, CLUSTER, MAP, NATRO-031. Оба APK опубликованы 15.12.2026 в 09:19:23 МСК. Прошли 3066 тестов Android и 693 теста Python. Ошибок и пропусков в итоговом прогоне нет. [Доказательства](docs/releases/3.9.2/README_RU.md). [Выпуск](https://github.com/AGKulikov/Status/releases/tag/natro-v3.9.2) · [Исходники 61bda99abb](https://github.com/AGKulikov/Status/tree/61bda99abbdf97018c879320f6a42af446e18043) · [Тесты](https://github.com/AGKulikov/Status/actions/runs/49475884810) · [Публикация](https://github.com/AGKulikov/Status/actions/runs/49477882456) · [Проверка после публикации](https://github.com/AGKulikov/Status/actions/runs/49478345626)

HELPER-REL-001 и FIELD-001. [Исходники Helper 72](https://github.com/AGKulikov/Status/tree/2acb87501a5d627cbdca17c167a10c0d7ed65188/ios/KX11-iPhone-ANCS-Helper-v72-personal) · [Проверка Apple SDK](https://github.com/AGKulikov/Status/actions/runs/49474559072). Приложение и расширение 72.0/72. Проверка на подключённом устройстве не проводилась. Вручную подтвердить замену Helper только на том же iPhone. Проверить защищённое чтение, пробуждение приборки, видимость манёвра, переход между сетями SprutHub и длительность фоновых записей. FIELD остаётся открытым.

## 15.12.2026 · Вечерняя проверка привязки Helper, приборки и обновления Навигатора 3.9.2

[Архив KX11, хронология и ограничения](docs/diagnostics/FIELD_3_9_2_2026_12_15_RU.md). FIELD частичный для Android 3.9.2, исходники 61bda99abb. ANCS-001–007/012–015, NOTIF, GATE-061/096. Подтверждены ручная привязка и готовность ANCS в одной сессии. Сохраняются отказы при защищённом чтении, ожидание ответа после системной пары и повторы при отсутствии подтверждённой пары. Повторное подключение после загрузки и показ нового уведомления открыты.

CLUSTER-018/022/024/026–028, DIM, FIELD-002, CARD-017–020/026, MAP-032–034/038/040/054, NAV, NATRO-031, DIAG и MUSIC. При готовом DRIVE отрисовка выполнена с третьей попытки. Обновление Навигатора сопровождалось задержкой интерфейса 5,736 с. После перехода модуля на 3.9.2 основная карточка оставалась доступна до ухода с маршрута, дополнительный знак полос не помещался 8,96 с. Восстановление SprutHub заняло до 55,72 с в одной загрузке. Проверки позднего зажигания, физических экранов, звука и резервной сети открыты. Запись дополняет статус выпуска. Требования и проверки не заменяет.

## 15.12.2026 · 19:49, отсутствие всей приборки при открытом окне 3.9.2

[Наблюдение на KX11 и два прогона логики](docs/diagnostics/FIELD_3_9_2_2026_12_15_1949_RU.md). CLUSTER-018/022–024/026–028, DIM, FIELD-002, GATE-043/059/066. FIELD показа не пройден. При открытом до DRIVE окне видны только штатные крылья и фон. SOURCE 61bda99abb, TEST на двух исходных классах управления запуском с подменой внешних вызовов. Одна проверка пробуждения при принятой команде и три при отказах. Четыре последующих применения настроек к существующему окну. Причина потери изображения и результат пересоздания окна не установлены.

ANCS-001–007/012–015, NOTIF, DIAG, NAV, CARD-017–020/026, MAP, NATRO-031 и MUSIC. Автоподключение после ошибки 133 успешно в этой поездке. Открыты физический показ уведомлений, пропуск подсказки у перекрёстка, тесное размещение, ожидание сети и музыки. Наблюдение дополняет предыдущую поездку. Новых требований, замен, сборок и публикаций APK нет.

## 15.12.2026 · Исследование механизма запуска приборки Mspeed 0.14.5

[Статический разбор предоставленного APK и сравнение с Natro 3.9.2](docs/diagnostics/MSPEED_0_14_5_CLUSTER_2026_12_15_RU.md). CLUSTER-018/022–024/026, DIM, FIELD-002, GATE-043/059/066. Mspeed раздельно проверяет окно, смену режима и входящее разрешение DIM. При раннем запуске возможен повторный вход через режим 1. Нужны синхронные наблюдения сигналов DIM и физического экрана. На KX11 этот APK не запускался, проверка гипотезы открыта. Исследование не изменяет требований и не заменяет сверку с mNavi. Код Natro, состав выпуска и контрольные условия сохранены.

## 15.12.2026 · Повторная проверка API запуска приборки KX11

[Анализ SDK, журнала 19:49 и логики 3.9.2](docs/diagnostics/KX11_CLUSTER_API_REVIEW_2026_12_15_RU.md). CLUSTER-018/022–024/026, DIM-004, FIELD-002, зависимости CLUSTER-027/028 и NAV-019. В поставляемом SDK true при onEngineStatusChanged означает IGN_OFF. Восстановление после DRIVE может быть пропущено. В загрузке 19:49 таких событий не было, обычная подготовка DIM пересеклась со специальной проверкой. Рекомендация учитывать входящее разрешение отдельно от окна и локальной отправки дополняет разбор Mspeed. Установленной причины потери изображения нет. Новых требований и замен нет. GATE-043/059/066 остаются открытыми. Исходники приложения, APK и канал не менялись.

## 15.12.2026 · Согласование показа приборки после DRIVE

[Матрица работы](docs/tasks/2026-12-15-cluster-393.md). По запросу владельца уточнены CLUSTER-018/022–024/026, DIM-004 и FIELD-002. Согласовывать обычную подготовку и восстановление после DRIVE, учитывать OFF в соответствии с проверенным SDK. Отдельно учитывать разрешение, выход, потерю режима и свежую отрисовку. Успешный вызов показа и закрытие меню больше не заменяют подтверждение разрешения. Сохранить бюджет трёх проверок, приоритет штатных и чужих окон и правила отмены при выключении. Автоматический сброс через 1 исключён. GATE-043/059/066/091 остаются открыты.

## 16.12.2026 · Выезд после обновления 3.9.3 и проверка пары 3.9.4

[Подтверждённая пара 3.9.3](docs/releases/3.9.3/README_RU.md) · [Журнал KX11](docs/diagnostics/FIELD_3_9_3_2026_12_16_RU.md) · [Критерии доработки](docs/tasks/2026-12-16-field-394.md). Владелец подтвердил полную приборку после установки 3.9.3 и разрешил выпуск 3.9.4 после тестов и проверки подписей двух APK. Уточнение CLUSTER-018/022–024/026, DIM-004 и FIELD-002 от 15 декабря. Первый сигнал DRIVE внутри текущей подготовки не должен терять её идентификатор. Ограничение времени, проверка приоритета, границы поездки, новое разрешение и новый кадр сохраняются. Сигнал без связи с командой не доказывает физический показ.

CARD-017–020/025/026, MAP, NAV, GATE-035/041/058/107. Проверять движение по исходной точности остатка пути при неизменном манёвре. Не переносить команду на другой маршрут, перекрёсток с неопределённым выбором или потерю источника. На HUD искать дополнительные допустимые позиции у точки манёвра с сохранением масштаба, отступов и защищённых зон. Сохраняется независимая основная подсказка. MUSIC-WIFI-BOOT от 08.11 сохраняется. До Wi-Fi только локальная подготовка Natro, без открытия процесса Музыки, команд воспроизведения и повторной задержки при появлении сети. Сохранить отмену и резервный таймер. Существующие критерии SOURCE, TEST, APK, PUBLISH, FIELD не отменяются. Аппаратная проверка 3.9.4 открыта.

### Выпуск 3.9.4 · Подтверждение REL-001–017, BASE и FIELD

[Стабильная пара 3.9.4](docs/releases/3.9.4/README_RU.md) опубликована 16.12.2026 в 09:11:47 МСК. [Исходники c3abeea0b5](https://github.com/AGKulikov/Status/tree/c3abeea0b550661c1901a800c49f86b38757e4fe) · [Сборка и тесты](https://github.com/AGKulikov/Status/actions/runs/49730139807) · [Публикация](https://github.com/AGKulikov/Status/actions/runs/49732255432). Пройдены все тесты без ошибок и пропусков (Android — 3 091, Python — 698). Проверены подписи обоих APK и совместимость с 3.9.3 по метаданным. Отдельно проверены повторная загрузка через канал обновлений, 14 файлов выпуска и соответствие исходников. [Область проверки и открытые критерии](docs/tasks/2026-12-16-field-394.md). Это запись результата без замены требований. Показ приборки 3.9.3 не закрывает вопрос холодного запуска 3.9.4. FIELD на KX11 открыт для всех четырёх изменений.

## 16.12.2026 · Вечерний выезд 3.9.4 и условия 3.9.5

[Вечерний отчёт](docs/diagnostics/FIELD_3_9_4_2026_12_16_RU.md) · [Область, критерии и результаты](docs/tasks/2026-12-16-field-395.md). Владелец подтвердил две правки на фото и остальные проблемы из вечерней диагностики. Выпускать 3.9.5 после проверки обоих подписанных APK. Поправка CARD-011/017–020/025/026, NAV-019, MAP-033/054 и GATE-035/041/058/060/107. В основной карточке HUD и приборки убрать вводное «затем» и место для него только из нижней секции следующего манёвра, сохранить стрелку, расстояние и другую полезную информацию. У дополнительного знака на карте при отсутствии подписи не резервировать пустую строку под манёвром. Реальные названия, стрелки, масштаб, поля, межстрочный интервал, привязка к манёвру и независимый показ основной карточки сохраняются. Заменены только прежний показ вводного слова и пустой строки. Согласованные ограничения устойчивого места 400 мс, первого появления от 20 м и границы 800 м действуют.

Для CLUSTER-018/022–024/026, DIM-004, FIELD-001/002, GATE-043/059/066/091, ANCS, MUSIC, DIAG, BACKUP и СпрутХаба проверить выход SDK 33, повторное ожидание BLE при установке, медленные фоновые сохранения и повторные отказы DNS. Сохранить приоритет водителя и заводских окон, проверки владения GATT, действующую подписку ANCS, немедленное чтение новых данных и ожидание Wi-Fi до запуска Музыки. Нет поручения переопределять чужие окна, настройки владельца и выбор водителя. Полевую проверку холодного запуска провести отдельно.

### Выпуск 3.9.5 · Результат REL-001–017, BASE и FIELD

[Стабильная пара 3.9.5](docs/releases/3.9.5/README_RU.md) опубликована 16.12.2026 в 20:38:16 МСК. [Исходники b72697c05e](https://github.com/AGKulikov/Status/tree/b72697c05e585736520bfa7ff63ae25239181c50) · [Сборка и тесты](https://github.com/AGKulikov/Status/actions/runs/49857128450) · [Публикация](https://github.com/AGKulikov/Status/actions/runs/49861006631). Все проверки прошли без ошибок и пропусков (Android — 3113, Python — 708). Проверены подписи обоих APK и совместимость с 3.9.4 по метаданным. Отдельно проверены повторная загрузка через канал обновлений, 14 файлов выпуска и соответствие исходников. [Область проверки и открытые критерии](docs/tasks/2026-12-16-field-395.md). На стенде Android 9 для левого поворота через 150 м знак без названия улицы уменьшился со 138 × 77 до 138 × 56 пикселей. Подтверждено удаление «затем» при сохранении стрелок и расстояния. Требования не заменены, FIELD на KX11 открыт.

## 17.12.2026 · Проверка 3.9.5 и условия 3.9.6

[Утренний отчёт](docs/diagnostics/FIELD_3_9_5_2026_12_17_RU.md) · [План и проверки](docs/tasks/2026-12-17-field-396.md). FIELD-001 и ANCS — доставка не восстановилась, 12 ответов 133, подключение для звонков и выбранная пара подтверждены. Для длительных ошибок учитывать уже проведённый поиск и свежий сигнал, сохранять единственного владельца, возможность позднего успеха и штатный повтор при быстром отказе. CARD-017–020/025/026, MAP-033/054, NAV-019 — отдельная потеря места и две паузы основной подсказки при разных состояниях маршрута. Проверить свежий прогресс без переноса неактуального манёвра и перестановку штатного знака без выхода за границы или конфликта. CLUSTER-018/022–024/026, DIM-004 и FIELD-002 — окна после замены готовы, видимость и возврат после 33 в 3.9.5 открыты. Для MUSIC, BOOT и СпрутХаба условия запусков различны. Ускорять только разрешённую подготовку и обработку событий, не запускать музыку до Wi-Fi. Настройки, подпись, REL-001–017 и прежние критерии сохраняются. Принудительная компиляция отложена.

### 17.12.2026 · Проверка пары 3.9.6

Эта запись уточняет статус утренней задачи по REL-001–017, BASE-001–006, ANCS, MAP-054, CARD-026, DIM-004, CLUSTER-018/022–024/026, MUSIC и FIELD-001/002. Условия и запреты не изменены. Собраны и подписаны оба APK 3.9.6. В стабильном канале остаётся 3.9.5. Пройдены все проверки без ошибок и пропусков. Android — 3125, Python — 712, всего — 3837. Подтверждены подписи v2 и v3 на Android 9 (API 28), прежний сертификат, идентификаторы, коды версий, разрешения, соответствие содержимого сборке и передача защищённых областей карты между приложениями. [Исходники 8da2421028](https://github.com/AGKulikov/Status/tree/8da2421028f6b863534450074accbf7e4883aab3) · [Сборка и тесты](https://github.com/AGKulikov/Status/actions/runs/50031087883). [Протоколы](docs/releases/3.9.6/README_RU.md) · [Условия и ограничения](docs/tasks/2026-12-17-field-396.md). В автомобиле остаётся проверить холодный запуск, видимость приборки, время до звука, получение уведомления с заблокированного iPhone, удержание основной подсказки и место знака у съезда. Время следующей попытки на стенде не определяет время подключения телефона.

### 17.12.2026 · Результаты анализа слоёв на маршруте

Уточнение статуса MAP-001/002/032–034/037–040/054/066–072, CARD-011/017–020/025/026, NAV-019, DIAG, FIELD и GATE-018/035/041/058/060/107. Решения и условия отображения не заменены. На приборке зарегистрировано три смены положения за 1995 мс на 3.9.5. На HUD у другого съезда девять записей отказа по месту. Для 3.9.5 и 3.9.6 на стенде воспроизведены отмены готовых изображений при колебаниях прогноза. [Анализ, отрицательные результаты, команды и вопросы для проверки](docs/diagnostics/map-layers-2026-12-17/README_RU.md). Три эксперимента оставлены за пределами приложений. FIELD открыт, факт показа и причина отдельных скачков требуют синхронного наблюдения.

### 17.12.2026 · Как основной Навигатор выбирает место для подсказки

Исследование по MAP-032–034/037–040/054/068–071, CARD-017–020/026, NAV-019, DIAG, REL-007/008/011 и FIELD. Предыдущие решения и ограничения не заменены. В штатной части 30.3.0 подтверждены раздельный порядок подслоёв и выбор сочетания позиций. Для двух подсказок проверены условия сохранения ближайшей, временного удержания и зависимость начального режима от размеров окна. [Границы, источники, изолированный тест ARM64 и открытые вопросы](docs/diagnostics/map-layers-2026-12-17/STOCK_NAVIGATOR_30_3_RU.md). Исследование не меняет APK или канал. Профиль основной карты в поездке неизвестен. Полевая проверка и полная сверка GATE-018/019/035/041/058/060/107 остаются открыты.

### 17.12.2026 · Парная проверка на 1000 маршрутах

Результат исследования по MAP-001/002/032–034/037–040/046/051/054/066–072, CARD-011/017–020/025/026, NAV-019, DIAG и FIELD. Предыдущие решения не заменены. На 6936 синтетических манёврах с подготовкой запасных положений паузы на приборке сократились с 537 до 198, на HUD увеличились с 760 до 2086. Одновременная замена механизма на обоих экранах не рекомендована. [Стенд, открытые вопросы и границы сравнения](docs/diagnostics/map-simulation-2026-12-17/README_RU.md). APK и канал не менялись, GATE-018/019/020/026/035/041/058/060/107 на устройстве не закрыты.

### 17.12.2026 · Размеры слоёв HUD и время устойчивого показа

Исследование по MAP-001/002/017/021/032–040/046/049/051/054/066–072, CARD-011/017–020/025/026, NAV-019, SETUI-002/003, DIAG, REL-007/008/011/013 и FIELD. Решения и настройки не заменены. На прежних 1000 синтетических маршрутах при уменьшении знака поворота с полосами и живого светофора до 90 % исходного размера доля времени показа знака без пересечений выросла с 61,18 до 68,33 %, число пауз — с 760 до 1083. [60 конфигураций, проверка повторяемости, ограничения и следующий полевой тест](docs/diagnostics/hud-size-2026-12-17/README_RU.md). Предел читаемости и значения ползунков в машине не установлены. APK и канал не менялись. GATE-018/019/020/026/032/035/041/058/060/107 на устройстве открыты.

### 17.12.2026 · Уменьшение только живого светофора HUD

Дополнительное исследование по MAP-001/002/017/021/032–040/046/049/051/054/066–072, CARD-011/017–020/025/026, NAV-019, SETUI-002/003, DIAG, FIELD и REL-007/008/011/013. При неизменном знаке поворота и таймере 70 % время показа знака без пересечений составило 70,04 % против 61,18 % в базе. Пауз стало 1315 вместо 760. [Уточнение расчёта пикселей и сценарий двух сигналов](docs/diagnostics/hud-size-2026-12-17/TIMER_70_RU.md). Проверка на синтетических данных. Полевые GATE-005/018/019/020/026/032/035/041/058/060/107 открыты. Решения и настройки не заменены. APK и публикация приложений вне объёма.

### 17.12.2026 · Знаки 90 % при светофорах 70 %

Результат по MAP-001/002/017/021/032–040/046/049/051/054/066–072, CARD-011/017–020/025/026, NAV-019, SETUI-002/003, DIAG, FIELD и REL-007/008/011/013. [Проверка HUD](docs/diagnostics/hud-size-2026-12-17/COMBO_90_70_RU.md) на прежних 1000 синтетических маршрутах. При 90 / 70 вместо 100 / 70 знак показан ещё у 243 манёвров, пауз стало 1623 вместо 1315. Решения и настройки не заменены, APK и канал не менялись. Полевые GATE-005/018/019/020/026/032/035/041/058/060/107 открыты.

### 17.12.2026 · Принят профиль HUD 90 / 70 и поставлена задача снизить прыжки

Уточнение MAP-017/021/032/033/038–040/054 и CARD-017–020/026. Для HUD выбран размер знака манёвра и полос 90 %, живых светофоров с секундами 70 %. Заменяется прежняя пара начальных значений 100 / 100 только для этих настроек HUD. Явно сохранённый выбор не перезаписывать, дать применение пары из настроек. Снизить прыжки и частые смены стороны без скрытия знаков ради метрик. Основную подсказку, привязку, границы, обязательные препятствия, независимый профиль приборки и критерии GATE-005/018/019/020/026/032/035/041/058/060/096/107 сохранить. [Область и проверки](docs/diagnostics/hud-placement-2026-12-17/README_RU.md).

### 17.12.2026 · Проверка удержания позиции HUD

Результат по MAP-001/002/017/021/032–040/046/049/051/054/066–072, CARD-011/017–020/025/026, NAV-019, SETUI-002–006/008, NATRO-023, DIAG, FIELD и REL-002/007/008/011/013/014/017. [Реализация и проверка](docs/diagnostics/hud-placement-2026-12-17/README_RU.md) при 90 / 70. На тысяче синтетических маршрутов прямых смен стороны 1754 вместо 4352, пауз 1485 вместо 1623. При двух сигналах потеряно 55 чистых тактов, на трёх манёврах меньше показов хотя бы раз по сумме. Моделирование приборки без изменений. Другие решения не заменены. APK и стабильный канал прежние. Полевые GATE-005/018/019/020/026/032/035/041/058/060/096/107 остаются открыты.

### 17.12.2026 · Проверки исходников HUD 90 / 70

Статус предыдущего уточнения по MAP, CARD, NAV-019, SETUI, NATRO-023, DIAG, FIELD и REL. У [исходников a19fa58b](docs/diagnostics/hud-placement-2026-12-17/README_RU.md) пройдены сборка мода до DEX, компиляция двух вариантов Geely, 3128 тестов Android и 715 Python. Из 4352 → 1754 прямых смен позиции переходы с одной боковой стороны сразу на другую составляют 295 → 239. Запросы других длин указателя участились на 27,4 %, проверить время кадра в машине. Других изменений требований нет. Стабильные APK не менялись. Полевые проверки открыты.

### 17.12.2026 · Оценка комбинированного знака со светофором и секундами

[Стенд 90 / 70](docs/diagnostics/hud-lane-signal-2026-12-17/README_RU.md) по MAP-001/002/017/019/021/032–040/046/049/051/054/063/068–072, CARD-011/017–020/025/026, NAV-019, DIAG, FIELD, REL-007/008/011/013. Проверили 38 режимов на тысяче синтетических маршрутов. Строка секунд после прямого пересечения сняла 185 из 4227 наложений. Во время выбора позиции строка высотой 22 px улучшила совместную видимость с 7,32 до 18,73 % на подходящих шагах, число перестановок знака манёвра выросло с 1754 до 1817. Обсуждение не меняет требований. Нет подтверждения соответствия конкретным секциям и полосам. Код приложений и канал не менялись. GATE-005/018/019/020/026/035/037/041/058/060/085/096/107 остаются открыты на устройстве.

### 17.12.2026 · HUD 90 / 75 и единицы в основной табличке

Уточнение MAP-017/021/032/033/038–040/046/054, CARD-009/011/017–020/022/024–026, SETUI-002/003. По решению владельца начальная пара размеров карты HUD и кнопка выбора меняются с 90 / 70 на 90 / 75. Сохранять явно записанные проценты. Проверить и стабилизировать размер штатного знака основной таблички при смене данных вблизи манёвра. Надписи «м» и «км» в ней сделать меньше цифр, сохранить выбранный кегль числа. Остальные решения не заменены. [Область и критерии](docs/diagnostics/hud-card-2026-12-17/README_RU.md).

Владелец уточнил в тот же день, что несколько мелких стрелок полос сменяют одну крупную. Только для основной таблички HUD вместо ряда полос выводить штатную стрелку текущего манёвра. Полосы оставлять на карте. Это исключение из прежнего показа полос внутри таблички по CARD-011/017–022/024–026, NAV-019 и MAP-033/054. Убрать и строку исключительно с полосами, без пустой подложки. Сохранить другие строки, включая расстояние до следующего манёвра, номер съезда и дорожные указатели. Не придумывать направление и не брать старое изображение при пропуске ресурса. Уменьшение единиц относится только к основному расстоянию HUD. Приборку, отдельные виджеты и штатный Навигатор не менять. Требуется проверить переход туда и обратно, независимость карты и авторазмер.

### 17.12.2026 · Подготовка пары 3.9.7

По REL-001–017 и BASE-001–006 владелец подтвердил выпуск после проверок. [Объём и критерии](docs/tasks/2026-12-17-hud-397.md). Для прямого обновления с 3.9.5 проверяются два последовательных шага с учётом занятых кодов подписанного кандидата 3.9.6. Дополнительно сверить оба комплекта по фактическим APK. Критерии HUD 90 / 75 и сохранения стрелки действуют. Уточнение CARD-011/017/018/026 и REL-017 сохраняет проверку пакета и подписи также при выводе одного расстояния без обращения к рисунку. Номер установленной версии не ограничивает показ. Новых требований к приборке или связанным приложениям нет.

### 17.12.2026 · Итоги 3.9.7

По REL-001–017, BASE-001–006, CARD, MAP, NAV-019, SETUI, NATRO-023 и FIELD уточнён статус. Действующие критерии сохранены. [Стабильный выпуск 3.9.7](https://github.com/AGKulikov/Status/releases/tag/natro-v3.9.7) опубликован 17.12.2026 в 18:50:24 МСК. Пройдены все проверки без ошибок и пропусков. Android — 3140, Python — 717, всего — 3857. Проверены подписи v2/v3 для Android 9 (API 28), единый сертификат, состав пакетов, коды, разрешения, соответствие содержимого сборке и обмен защищёнными областями карты. Для прямой установки сопоставлены файлы 3.9.5, 3.9.6 и 3.9.7. В Навигаторе изменились только AndroidManifest.xml и classes19.dex. [Исходники f10cfd8cfb](https://github.com/AGKulikov/Status/tree/f10cfd8cfb0c1aac118ba7e0c70755934b6f9ac3) · [Сборка и тесты](https://github.com/AGKulikov/Status/actions/runs/50089219635) · [Публикация](https://github.com/AGKulikov/Status/actions/runs/50092554596). [Проверка](docs/releases/3.9.7/README_RU.md) · [Ограничения](docs/tasks/2026-12-17-hud-397.md). При двух таймерах на HUD в модели реже помещается дополнительная подсказка. Проверка на стекле остаётся открытой. В автомобиле остаётся проверить холодный запуск, видимость приборки, время до звука, получение уведомления с заблокированного iPhone, удержание основной подсказки и место знака у съезда. Время следующей попытки на стенде не определяет время подключения телефона.

## 17.12.2026 · Проверка после перехода с 3.9.5 на 3.9.7

[Вечерний отчёт KX11](docs/diagnostics/FIELD_3_9_7_2026_12_17_RU.md). FIELD-001, ANCS и NOTIF остаются открыты. После холодного запуска Android видит ANCS без Helper, после ручного перезапуска Helper сохранённая привязка и обмен C5 работают. FIELD-002, CLUSTER-018/022–024/026/028, DIM-004 и GATE-091 остаются открыты. Выход 33 при живом окне, 144 чтения режима 1 с разрешённым штатным окном. Запуск DimMenu при нажатии Play/Pause предшествует команде Natro. Источник пикселей требует проверки. CARD-011/017–020/024–026, NAV-019 и MAP-033/054 остаются открыты. Два коротких отключения основной подсказки и почти 7 с без дополнительного знака с полосами на HUD. Полевые результаты не заменяют прежние требования, приоритет штатных функций и критерии проверки. Приложения и стабильный канал без изменений.

## 17.12.2026 · Сравнение размеров HUD 95/60 и 90/75

[Расчёт на 1000 маршрутах](docs/diagnostics/hud-card-2026-12-17/Natro-HUD-95-60.md). TEST для MAP-032/033/038/054, CARD-017–020/026 и SETUI-002/003. 95/60 увеличивает время показа знака без пересечений с 73,99 до 77,27 % и сокращает паузы, но чаще меняет сторону. При 90/60 доля достигает 80,42 %. В четырёх записях отказа из поездки светофора среди препятствий нет. FIELD и GATE-107 открыты, проверить читаемость на стекле. Этот расчёт не заменяет выбор 90/75, сохранённые размеры и требования к независимым слоям.

## 17.12.2026 · Входящие файлы и «Недавние» в 3.9.7

[Причина и проверка](docs/diagnostics/Natro-3.9.7-Incoming.md). FILES-001/003/004 и LAN-NATRO-FOLDER-001. На стенде все 10 завершённых передач доступны в обычной панели, 0 в «Недавних». Пропуск Android/data исключает папку приёма, дополнительный фильтр отсеивает неизвестные расширения. Поведение на KX11 после исправления остаётся открытым. Новых правил отбора не принято.

## 17.12.2026 · Доработки по выезду 3.9.7 и входящим файлам

[План и критерии](docs/tasks/2026-12-17-field-398.md). Владелец поручил доработать весь список. Для MAP-033/054 и SETUI-002/003 новый начальный размер на HUD и кнопка выбора меняются с 90/75 на 95/60. Ранее сохранённые индивидуальные настройки, фиксированная стрелка и профиль приборки независимы. Проверить потерю места у финиша, смену текстур и ранний уход подсказок у близких манёвров. Для FIELD-001, ANCS, FIELD-002, CLUSTER-028 и DIM-004 проверить восстановление Helper и режима приборки, не обходя проверку привязки и приоритеты автомобиля. Записывать причины ожидания, видимые размеры и паузы входных данных.

| ID | Требование | Критерий |
|---|---|---|
| FILES-005 | Отдельно показывать «Полученные с телефона» и включать завершённые передачи из обеих папок Natro в «Недавние» независимо от расширения, включая старые загрузки и APK. Сохранять исходное имя и различать одноимённые файлы. Обновлять после успешной передачи. | Заменяет отбор FILES-004 по каталогу и типу только для собственных входящих. В общем списке сохраняется срок 31 день, в отдельном разделе доступна вся сохранившаяся история. Не раскрывать остальные служебные файлы, не менять существующие данные или доступ LAN. SOURCE/TEST/APK/FIELD открыты. |

17.12.2026. По решению владельца для CARD-026 и MAP-033/054 вводится узкое исключение к порогу 20 м. Если новый манёвр впервые получен на расстоянии от 10 до 20 м, разрешить первый показ при устойчивом месте в течение 400 мс. Не начинать показ ближе 10 м, не возвращать исчезнувший знак старого манёвра. Прежние требования к источнику, границам и приоритету элементов сохраняются.

### 17.12.2026 · Результаты 3.9.8

[Стабильный выпуск 3.9.8](https://github.com/AGKulikov/Status/releases/tag/natro-v3.9.8) опубликован 17.12.2026 в 21:00:02 МСК. Файлы из локального обмена видны в «Недавних» и в «Полученных с телефона». Изменены повторные проверки подключения Helper и состояния приборки, подтверждение манёвров и размещение знаков. Для HUD доступен профиль 95/60. Прошли все 3 873 теста, включая 3 154 теста Android и 719 тестов Python. Пропусков нет. Два подписанных APK проверены ещё раз для Android 9 (API 28). Сопоставлены сертификат v2/v3, увеличение каждого versionCode на один относительно 3.9.7, состав, разрешения, выравнивание и протокол защищённых областей обоих DEX. У Навигатора изменились только AndroidManifest.xml и classes19.dex. Helper 73 для SideStore распространяется отдельно. Музыка 8 остаётся прежней. [Сборка Helper 73](https://github.com/AGKulikov/Status/actions/runs/50118069096) прошла проверку исполняемых файлов arm64 приложения и расширения. Архив проекта сверен с деревом исходников.

Проверки REL-001–017, FILES-005, ANCS, CLUSTER, DIM, CARD, NAV, MAP и SETUI приведены в [журнале задачи](docs/tasks/2026-12-17-field-398.md) и [протоколах выпуска](docs/releases/3.9.8/README_RU.md). Порог первого показа 10–20 м и назначение 95/60 сохраняются в принятых ранее границах. Новых требований не вводится. На KX11 ещё нужно проверить подключение без перезапуска Helper, светлую полосу при паузе, видимость карт и знаков на обоих экранах, задержки данных и открытие переданного APK.

## 18.12.2026 · Первый показ на 20 м и боковое положение знака HUD

[Сравнение с 3.9.8](docs/diagnostics/hud-layout-2026-12-18/README_RU.md). SOURCE и TEST по MAP-032/033/038/054 и CARD-026. Продолжение доработки после проверки 75/75. На HUD допускается завершить уже начатое первое размещение при переходе через 20 м, если данные актуальны и свободное место не терялось. При смене позиции проверять новые 400 мс. Запрет возврата снятого знака, нижняя граница 10 м и правило первого сообщения 10–19 м сохранены. В тесном месте проверяется боковой сдвиг корпуса с неподвижным кончиком штатного указателя. Это уточняет поведение 17.12.2026 только для первого незавершённого показа на HUD. Профили по умолчанию, пользовательский выбор, основная стрелка и приборка без изменений. Стабильная версия 3.9.8 остаётся прежней. FIELD открыт.

## 18.12.2026 · Штатный выбор подсказок в окне 728 × 190

[Проверка геометрии и штатной библиотеки](docs/diagnostics/stock-window-2026-12-18/README_RU.md). TEST в рамках MAP-032/033/038/054, CARD-026 и NAV-019. При высоте 190 пикселей инициализация overlapMode по умолчанию пропускается. На 1 000 маршрутах без препятствий в каждом целевом кадре было место для корпуса ближайшего знака. При добавлении фиксированных объектов и панелей HUD из 6 936 манёвров для 81 не нашлось ни одной позиции при размере 100 %, для 6 при 75 %. Это проверка габаритов без живых таймеров и штатного интерфейса. Итоговая частота пропусков в приложении неизвестна. Не меняет правил показа, масштаба, основной карточки и критериев FIELD.

## 18.12.2026 · Совместное размещение, статические светофоры и пустая выдача телефона

Уточнение реализации MAP-017/032–040/046/049/051/054/063/068–071, CARD-011/017–020/024–026 и NAV-019. [Отчёт и воспроизведение](docs/diagnostics/hud-joint-2026-12-18/README_RU.md). [Зависимости и приёмка](docs/tasks/2026-12-18-hud-joint.md). Ничего в действующих решениях владельца не заменяет. Рабочая ветка учитывает измеренные положения полос, возможность перестановки живого сигнала и повторную проверку после готовности первой текстуры. Занятые области сохраняются при загрузке. Приоритет основной стрелки, неподвижные объекты, 400 мс, допуск 10–20 м и индивидуальные масштабы сохранены. При уверенном совпадении на том же маршруте опубликованный живой светофор замещает обычный до потери свежести. Неоднозначность на пересечении или разные известные идентификаторы не дают такого права. Профиль 75/75 используется в тестах без замены значений по умолчанию.

Для ANCS-006, NOTIF-001/002/005/006, DIAG-001–004/008/009 сброс пустой выдачи завершает обновление реестра без фиктивного входящего сообщения. Некорректные непустые карточки остаются в диагностике. Политика соединения не менялась. Проверены SOURCE и TEST. Съезд с двумя таймерами и камерой сохраняет ограничения по месту. FIELD-001/002 и связанные GATE остаются открытыми до проверки на машине. APK и PUBLISH в эту задачу не входят. Стабильный выпуск 3.9.8 не изменён.

## 18.12.2026 · Подготовка выпуска 3.9.9

Прямое поручение владельца на выпуск и публикацию в стабильном канале. Уточнение статуса REL-001–017 в продолжение MAP, CARD, NAV, ANCS, NOTIF, DIAG и SETUI. [Состав пары](docs/releases/3.9.9/README_RU.md) и [условия выпуска](docs/tasks/2026-12-18-release-399.md). Natro 208021432 и Навигатор 739564676 устанавливаются парой поверх 3.9.8 после проверки APK и общего сертификата. Прежние настройки сохраняются. Верхняя граница восстановления увеличена до 208021432, схема и адаптеры прежние. Музыка и Helper без изменений. Прежние требования не заменяются. Сборка, публикация и FIELD учитываются раздельно.

### 18.12.2026 · Результаты 3.9.9

[Natro и Навигатор 3.9.9](https://github.com/AGKulikov/Status/releases/tag/natro-v3.9.9) опубликованы в стабильном канале 18 декабря 2026 года в 16:35:31 МСК. Пройдены все 3 890 тестов, включая 3 155 тестов Android и 735 тестов Python. Ошибок и пропусков нет. Оба APK проверены для Android 9. Подтверждены прежний сертификат, подписи v2 и v3, выравнивание, неизменность разрешений и увеличение кодов на единицу. В Навигаторе относительно 3.9.8 изменились только AndroidManifest.xml и classes19.dex.

Проверены два независимых чтения канала, 14 файлов выпуска и архив из 6653 исходных файлов. [Протоколы выпуска](docs/releases/3.9.9/README_RU.md) и [учёт критериев REL-001–017](docs/tasks/2026-12-18-release-399.md). Изменён статус подготовки. Правила показа, выбор пользователя, прежние пороги и критерии FIELD не заменяются. Практическая проверка на KX11 остаётся открытой.

## 18.12.2026 · Проверка после установки 3.9.9 на KX11

[Разбор первой поездки](docs/diagnostics/FIELD_3_9_9_2026_12_18_RU.md) и [проверенные условия](docs/tasks/2026-12-18-field-399.md). Полевое уточнение CLUSTER-017–019/022–024, DIM-004, ANCS-001/002/004/006/013/014, NOTIF-001/002/005/006, NAV-019, CARD-026, MAP-032/038/054/068–071, DIAG-001–004/008/009 и FIELD-001/002. Ничего не заменяет. После выхода 33 владелец наблюдал только штатную приборку. Три повторных запроса отложены внутри Natro. После пяти ошибок 133 до перезагрузки и шести поисков без Helper после неё связь восстановилась в интервале ручного перезапуска Helper. Автовосстановление не подтверждено.

На HUD 75/75 три пропуска основной подсказки составили 31,118 с при активном маршруте. TEST воспроизводит три отказа знака полос в одном манёвре без таймеров. Отказ у съезда на 12 м точно не воспроизведён. Подтверждение приоритета, ручной выбор, проверка телефона и защита от устаревшего манёвра остаются обязательными. Условия испытаний и следующие шаги в отчёте. Программная готовность окна не закрывает проверку физического показа. Нового выпуска нет.

## 18.12.2026 · Приоритет данных основного Навигатора при скачке позиции

По уточнению владельца к пункту 5 разбора 3.9.9 для MAP-022, CARD-011/017–019/026 и GATE-035/058/107. На HUD и приборке для того же обновления ведения использовать позицию на маршруте, направление, текущий манёвр и расстояние основного Навигатора. Локальное сглаживание, задержка смены или отсев возврата по скорости, курсу и величине скачка недопустимы, если расходятся с этим выбором. Если Навигатор изменил привязку или вернулся к предыдущей цели, дополнительные экраны должны принять то же изменение. Сохраняются защита от запоздалых кадров, независимая компоновка, масштабы и решение от 12.12 об источнике без чтения пикселей. Снято предложение независимо исправлять навигацию на дополнительных экранах. Прежние критерии актуальности не отменены.

[Сверка исходников и условия проверки](docs/tasks/2026-12-18-navigation-parity.md). В поездке значения 4 и 12 м отражают изменение остатка пути. Сам факт разных позиций на экранах не установлен. Проверить соответствие данных одному обновлению, включая смену цели, кратковременную потерю привязки и перестроение. Изменений приложения нет, приёмка открыта.

## 18.12.2026 · Повторный анализ накопленных отказов вплоть до 3.9.9

[Отчёт, проверки и ограничения](docs/diagnostics/review-2026-12-18/README_RU.md) и [объём проверки](docs/tasks/2026-12-18-recurrence.md). Уточнение фактического статуса CLUSTER-017/018/022–024/026–028, DIM-004, ANCS-001–004/006/012–015, MAP-022/032/038/054/068–071, CARD-011/017–019/026, NAV-019, MUSIC-WIFI-BOOT, DIAG и FIELD-001/002. Семь ранних выходов SDK 33, 37 отложенных автозапросов. Раздельно воспроизведены ограничение повторного входа DIM и гонка первого ответа GATT. В журнале Helper 72 локальная публикация не доказывает доступность сервиса с магнитолы. В старых поездках подтверждена замена нулевой дистанции другой целью при локальной коррекции. Модель ножки знака улучшила результат на трёх снимках, реальное перекрытие дороги и точная привязка требуют проверки. В 8 из 36 пар событий автозапуска PLAY отправлен после утраты Wi-Fi.

Состав прежних требований не меняется. Предложенные изменения проверять раздельно с приоритетом штатных экранов и основного Навигатора, без ослабления авторизации телефона и защиты объектов карты. История сохранена, исходники приложений, APK и стабильный канал не менялись. FIELD открыт.

## 18.12.2026 · Подготовка общей версии 4.0.0 в двух ветках

Владелец поручил подготовить [исправления](docs/tasks/2026-12-18-stability-400.md) в work/natro-4.0.0-stability отдельно от feature/natro-iphone-renewal. До готовности продления приложений iPhone финально не собирать. Затем объединить изменения и после проверок выпустить 4.0.0. Заменяется предложение об отдельном выпуске 3.10.0. Прежние условия REL-001–017, FIELD-001/002 и уточнения MAP-022, CARD-011/017–019/026, ANCS, DIM, CLUSTER и MUSIC-WIFI-BOOT сохраняются. Старый стабильный канал не меняется на этапе подготовки.

## 18.12.2026 · Условие объединения 4.0.0 и результаты отдельной ветки

Владелец подтвердил достаточность стенда автопродления на 4196b0fdaca67bcd23bf042f88e00d38024ac2c5. После готовности исправлений объединить ветки, выполнить общие проверки и выпустить 4.0.0. Это уточняет момент объединения. FIELD на KX11 и iPhone остаётся отдельным. Правила REL, резервирования, явного включения продления и подписи действуют. [SOURCE и TEST исправлений](docs/tasks/2026-12-18-stability-400.md) включают CLUSTER, ANCS, MAP, CARD, MUSIC, DIAG и защиту приоритетов. Актуальное состояние отдельной ветки не является выпуском APK.

## 18.12.2026 · Возврат и структура настроек Natro

По новому поручению владельца уточняются SETUI-001–009. Вместо повторных боковых меню и трёх колонок оставить один список разделов и содержимое в каталоге, в редакторах убрать дополнительную боковую навигацию. Доступ к параметрам, в том числе вложенным, обеспечить без дублирующих настроек и потерянных разделов. Один и тот же возврат слева вверху на всех страницах, единое оформление в обеих темах. Сохранить значения и отдельные профили, поиск, предпросмотр, отмену и сохранение. Поручение заменяет ожидание согласования общей переработки от 13.10.2026. [Условия проверки и результаты](docs/tasks/2026-12-18-settings.md). Приёмка на магнитоле открыта.

## 18.12.2026 · Документ структуры настроек

Владелец уточнил порядок работ. До продолжения полной перестройки настроек зафиксировать исходную структуру отдельным автоматически обновляемым документом. Это дополнение к SETUI-001–009. Хранение и профили не меняются.

| ID | Требование | Статус / критерий |
|---|---|---|
| SETUI-010 | Вести [дерево настроек](docs/settings/SETTINGS_RU.md) из рабочих исходников. Разделы, пункты, внутренние переходы и индексируемые подписи пересобираются автоматически при сборке. | Сверить исходный срез до продолжения переработки, обновить на новом меню. Проверить обнаружение отсутствующего экрана, дубля, устаревшей копии и повторяемость генерации. |

## 18.12.2026 · Отдельная ветка интеграции продления iPhone

| ID | Требование | Статус / критерий |
|---|---|---|
| RENEW-001 | Сначала отдельный APK на KX11, после стабильной полевой работы перенос в Natro. Магнитола подключается к точке доступа iPhone. Цель — продлевать выбранные приложения при каждом новом подключении без порога остатка дней, без дублей при дребезге связи. Сохранять код, описание, исследования и требования в Git. | OPEN. Сначала диагностика без изменения подписей. Проверять доверие, чтение профилей, блокировку и разрывы. Затем только отдельный тестовый пакет, сверка сроков после записи и запуск после старой даты. Перед Helper подтвердить независимость расширения Live Activity и сохранение данных, ключей и ANCS. |
| RENEW-002 | Встроить в Natro получение свежего профиля Apple без отдельного домашнего сервера, автоматически при каждом устойчивом подключении iPhone. Только выбранное приложение и проверенная пара, без создания сертификатов, удаления приложений и повторных записей при обрыве. | OPEN. Проверить авторизацию, выдачу, новый срок, запись и холодный запуск в повторных циклах. При отзыве доступа запросить новый вход. Сохранять на магнитоле только защищённое состояние сеанса, без пароля Apple. |

Уточнение RENEW-001 по запросу владельца. Начать перенос из Lab 0.4.0 в отдельную ветку до завершения всех полевых проверок. Условие стабильности сохраняется для рабочей версии. Чтение профиля и пропуск повтора проверены на API 28 в 16:59. [Область переноса, критерии, ограничения](docs/tasks/2026-12-18-natro-renewal.md). Остальные требования действуют.

## 18.12.2026 · Продлить все совместимые приложения iPhone

Уточнение RENEW-001/002 по прямому решению владельца. В экспериментальной ветке заменить ограничение одним Natro Test возможностью «Продлить все» для приложений с совместимыми профилями разработки владельца на этом iPhone независимо от установщика. Учитывать расширения. Для данного режима требуется отдельное согласие на выбранную команду Apple и проверенную пару. Прежние разрешения остаются узкими. Проверять при каждом новом устойчивом подключении, включая новые подходящие приложения. Сохранять историю отправок по каждой цели. Не выдавать частичную запись за успех всей группы. Нет основания переустанавливать IPA, отзывать сертификаты, создавать идентификаторы или затрагивать другой аккаунт. Не меняются требования к проверке запуска, сохранности данных, Live Activity и ANCS перед стабильным выпуском. [Ход и критерии](docs/tasks/2026-12-18-natro-renewal.md).

18.12.2026 · SOURCE и TEST для RENEW-001/002. В отдельном режиме «Продлить все» реализованы сканирование совместимых приложений и расширений, проверка без записи, ручной и автоматический запуск, сеанс выбранной команды и раздельное подтверждение профилей. [Стендовые результаты и границы](docs/tasks/2026-12-18-natro-renewal.md). FIELD на реальном iPhone открыт, стабильный канал не меняется.

18.12.2026 · RENEW-001/002, SETUI, REL. [Проверена упаковка GeelyDebug](docs/tasks/2026-12-18-natro-renewal.md) с обеими библиотеками ARM64 и поиском «Продлить все». Отладочный пакет не выдавался. FIELD, выпуск и публикация остаются открыты.

18.12.2026 · Уточнение RENEW-001/002, FILES, SETUI в экспериментальной ветке. Сбой до передачи не должен блокировать следующую попытку. Для «Продлить все» при временном сетевом сбое разрешены до четырёх дополнительных попыток в рамках того же подключения и того же согласия. Проверенные результаты продления в этой серии повторно не отправляются. Отсутствие профиля у заявленного iPhone расширения исключает запись всей связанной группы. Запрет повторной отправки при неизвестном результате сохраняется. [Условия и проверка](docs/tasks/2026-12-18-natro-renewal.md).

18.12.2026 · RENEW-001/002, BASE, SETUI, FILES, ANCS, REL. [Устранение трёх сбоев и повторные проверки](docs/tasks/2026-12-18-natro-renewal.md). SOURCE, TEST на модели и контрольная упаковка GeelyDebug подтверждены. Включены короткий обрыв сети во время ожидания и отказ до записи. FIELD открыт. Выдача APK владельцу и стабильная публикация не проводились.

## 18.12.2026 · Хранилище в «Файлах» и две группы локального обмена для 4.0.0

Решение владельца от 18 декабря. Добавить в общую 4.0.0 после объединения с автопродлением и исправлениями. Отдельное разрешение Helper не расширяет доступ из браузера. В LAN-NATRO-FOLDER-001 меняется только представление списка. Сохраняются FILES-001/003/004/005, существующие файлы, отзыв, изоляция ADB, ANCS и Live Activity. [Проверки](docs/tasks/2026-12-18-files-400.md).

| ID | Требование | Статус / критерий |
|---|---|---|
| FILES-006 | Через Helper зарегистрировать отдельное место Natro в «Обзоре» приложения «Файлы» на iPhone. Разрешить чтение и запись в общее хранилище магнитолы и подключённые USB-тома в пределах прав Android. | Новая возможность. Проверить сопряжение, отзыв, отдельные права, список, чтение и запись, конфликт, обрыв, отключение USB, повторное открытие в «Файлах». SOURCE, TEST, APK, IPA, FIELD открыты. |
| FILES-007 | В локальном обмене сворачивать два существующих списка файлов независимо, сохранив отправку, загрузку и обновление. | Проверить два длинных списка, счётчики, пустые группы и сохранение открытой группы после обновления. SOURCE, TEST, APK и FIELD открыты. |

18.12.2026 · FILES-006/007, CLIP-001–004, GATE-103, RENEW-001/002, ANCS и REL. В общем дереве 4.0.0 сведены a094331 и f53855b, добавлены отдельное разрешение «Файлов» и две независимые группы в браузере. [Подтверждение SOURCE, TEST и отладочного APK](docs/tasks/2026-12-18-files-400.md). Проверка в машине и на личном iPhone открыта. Отладочная сборка не переводит стабильный канал на новую версию.

18.12.2026 · FILES-006/007, REL, ANCS. Уточнение статуса без изменения требований. [Стендовые проверки и пакет](docs/tasks/2026-12-18-files-400.md). Сборка 50327411489 дала Helper 75 для переподписи с NatroFiles и Live Activity. Подтверждён состав IPA до переподписи. В WebKit проверены обе группы на трёх размерах экрана, запуск 50327860278. Открыты подпись владельца, физические устройства и выпуск пары APK.

## 18.12.2026 — Автоматические резервные копии Natro в Helper

Решение владельца, дополнение к контракту резервного копирования и FILES-003. Ручное восстановление и ограничения доступа не отменяются. [Проверки](docs/tasks/2026-12-18-backup-helper.md).

| ID | Требование | Статус / критерий |
|---|---|---|
| FILES-008 | Автоматически включать новые настройки, ежедневно сохранять в Helper восстанавливаемую зашифрованную копию Natro через доверенное подключение, хранить максимум десять копий. | Проверить возврат нового поля и ресурса, повторное соединение, сбой передачи, повреждение и одиннадцатый день. Приёмка на автомобиле и iPhone открыта. |

Владелец уточнил FILES-008. Пароль один раз вводится в Helper и сохраняется в связке ключей iPhone. Ежедневно нужны настройки, профили, ресурсы, собственные настройки Навигатора и секреты интеграций. Журналы и входящие файлы в ежедневную копию не входят и при её восстановлении остаются на месте. Условия прежней полной ручной копии сохраняются.

18.12.2026 · FILES-008, FILES-006, SETUI-004, REL. По просьбе владельца проверена совместимость с параллельной сборкой Helper. Основа e6a38f5, скрипты подписи проводника без изменений, отдельный выпуск IPA не создаётся. [Изменения и стендовые проверки](docs/tasks/2026-12-18-backup-helper.md). Проверка на устройствах открыта.

## 18.12.2026 · Сервисный режим охватывает функции Natro по умолчанию

Уточнение SERVICE-003, SERVICE-002, GATE-106/111. Владелец подтвердил, что при выборе самого Natro оставались видны HUD, приборка, строка состояния, пассажирский экран и уведомления. Ограничение собственным значком и HOME заменяется приостановкой обычного интерфейса и функций Natro, включая новые компоненты без пополнения списка скрываемых функций. После перезапуска запрет сохраняется. При снятой галочке Natro работает как раньше. Не отключать весь пакет, штатные приложения, PIN и резервное восстановление. Вернуть сохранённые состояния, отдельно проверять прерывание, смешанный выбор, новые компоненты и реальные экраны KX11. [Требования и результаты](docs/tasks/2026-12-18-service-mode.md). Приёмка на автомобиле открыта.

18.12.2026 · Итог проверки SERVICE-003, GATE-106/111, NATRO-010, CLUSTER-026 и PASSHOME-004. В [ветке исправления](docs/tasks/2026-12-18-service-mode.md) на базе e6a38f5 выполнены 300 локальных Android-тестов и 104 проверки инструментов. Проверен манифест Geely из 106 компонентов, включая отдельный процесс продления. Подтверждены исходники и стенд. Системный PIN после принудительной остановки, физические экраны, сон, перезагрузка и возвращение пользовательских настроек требуют проверки на KX11. Версии и стабильный канал не менялись.

18.12.2026 · FILES-006–008, SERVICE-001–003, GATE-103/106/111, REL и RENEW. По решению владельца включить улучшенные копии acc9e41 и сервисный режим 19a9ec3 в [общую сборку 4.0.0](docs/tasks/2026-12-18-combined-400.md). Сохранить обе группы локального обмена, «Файлы», BLE и Live Activity. Следующая сборка Helper 76 объединяет эти функции с копиями. Дополнительная приёмка охватывает конфликт между сменой режима и снимком и сохранение местного журнала при восстановлении. Отмены прежних требований нет.

18.12.2026 · [Результат совместной проверки](docs/tasks/2026-12-18-combined-400.md). Объединены FILES-008 и SERVICE-003, сохранены локальные права и журналы при восстановлении и откате, согласована остановка обмена. Прошли 3274 теста Android, 749 тестов Python и сборка Helper 76 с двумя расширениями. Эти результаты относятся к стенду и исходникам. Проверка подключения, фоновых попыток и сервисного режима на устройствах остаётся открытой.

18.12.2026 · SERVICE-002/003 и FILES-008. При скрытых приложениях восстановление и откат не должны менять действующий PIN выхода. После выхода штатное восстановление PIN из зашифрованной копии доступно. [На сценарии копии до установки кода воспроизведена и устранена ошибка](docs/tasks/2026-12-18-combined-400.md). Обе проверки обязательны для новой пары.

18.12.2026 · RENEW-001/002 и REL-010. [Исправлена зависимость релизного Lint от подготовки модуля продления](docs/tasks/2026-12-18-combined-400.md) в объединённой 4.0.0. Проверен граф всех 16 потребителей Geely без отключения проверок. Состав приложений и версии не менялись.

18.12.2026 · REL-005/006/007/010/011/017 и SERVICE-003. [Совместная проверка подписанных APK](docs/tasks/2026-12-18-combined-400.md) из e2753d3 завершена, сборка 50340026529. Сверены предыдущая пара, реальные разрешения и защита служебной связи, протокол, установка поверх 3.9.9 по метаданным и подписям. Исправлен отдельный инструмент проверки разрешений. На устройствах и в стабильном канале данных о 4.0.0 пока нет.

## 18.12.2026 · Интерактивный просмотр настроек до APK

Владелец запросил возможность пройти меню без установки приложения. Дополнение к SETUI-001–010 и уточнение порядка SETUI-007. Для варианта 4.0.0 с новым меню прежнее поручение собрать после объединения веток применяется только после согласования интерфейса с владельцем. Условия сохранности данных, выпуска и приёмки на KX11 остаются в силе.

| ID | Требование | Статус / критерий |
|---|---|---|
| SETUI-011 | До сборки APK предоставить интерактивный офлайн-просмотр настроек в браузере с демонстрационными значениями. Без согласования с владельцем APK с новым меню не собирать. | Открыть локальный HTML без сети, пройти разделы, поиск, возврат и изменение демонстрационных значений без доступа к настройкам автомобиля и телефона. Согласование OPEN. |

18.12.2026 · SOURCE и целевые TEST интерфейса по SETUI-001–010, PASSHOME-003, SHADE-002, NATRO-020, RENEW-001/002 и FILES-006/007. Первую версию дерева зафиксировали в `fb503bf`. [Актуальное дерево](docs/settings/SETTINGS_RU.md) учитывает объединение с `f739146` в `a243c0d` и последующие рабочие правки. В рабочих исходниках 11 разделов, 50 пунктов, отдельные переходы к виджетам и вложенным экранам. Прошли 311 целевых тестов Android и 80 тестов стенда продления. [Порядок просмотра и границы проверок](docs/tasks/2026-12-18-settings.md), [сверка данных](docs/settings/STORAGE_REVIEW_RU.md). Сборка APK с новым меню, выпуск и FIELD остаются открытыми. Проверки отдельных веток до переработки сохраняют прежнюю область действия.

## 18.12.2026 · Формы настроек после ревизии

Владелец поручил реализовать предложения [ревизии 59 экранов](docs/tasks/2026-12-18-settings-forms.md). Уточнение SETUI-001–008/010/011. Вместо двух отдельных страниц о донорах сохранить атрибуцию в «О Natro». Убрать лишние промежуточные переходы, разделить задачи совмещённых форм. Внутренние группы из SETUI-003 применять по смыслу, пустые и единственные вкладки не показывать. Сохранить переходы, независимые значения, отмену и подтверждения команд. Проверить светлую и тёмную темы, открытие без изменений, контекст пассажира, исключения показа и сброс только оформления. До согласования просмотра APK не собирать. Другие требования сохраняются.

В части SETUI-001 применять согласованную компоновку из предложения к ревизии экранов. Вместо 11 прежних категорий сделать 10, отделить пассажира от центрального экрана, объединить подключения и сценарии, собрать обслуживание и копии в «Система и копии». Старые идентификаторы разделов остаются рабочими. Варианты общей формы открываются с явным контекстом из меню и поиска. Для виджетов оставить прямые входы.

18.12.2026 · SETUI-001–011. [Результаты проверки форм](docs/tasks/2026-12-18-settings-forms.md) для переработанного меню после `ade31dab`. Подтверждены 339 целевых проверок и переходы по 1 118 записям поиска на стенде. Подготовлен интерактивный просмотр. Старый тест идентичности выпуска требует отсутствующий в исходной ветке файл. Согласование, APK, выпуск и проверка на автомобиле остаются открытыми. Критерии приёмки сохраняются.

## 18.12.2026 · Верхняя строка на главном экране и объединение меню

| ID | Требование | Статус / критерий |
|---|---|---|
| NATRO-032 | В настройках центрального экрана добавить выключенную по умолчанию опцию скрытия верхней системной строки и строки виджетов Natro только на HOME, включая открытое поверх него окно Навигатора. При переходе в приложение или полноэкранный Навигатор вернуть обычное поведение. | Проверить переключение, повторный запуск, окно и переходы туда и обратно, независимость пассажира и нижнего меню. [План приёмки](docs/tasks/2026-12-18-home-bars.md). |

При включении NATRO-032 заменяет WIN-002 и GATE-045 только в части видимости верхней строки над HOME. Не меняет настройки отдельных иконок NATRO-010, исключения приложений, шторку и сервисный режим. После просмотра макетов владелец поручил включить новое меню в эту сборку. Условие SETUI-011 о согласовании для этой сборки выполнено. Объединить 10 разделов и редакторы из 447e99e с проверенной парой 4.0.0, сохранив FILES-006–008 и SERVICE-003. Helper 76 и обе карточки Live Activity оставить без изменений. Это не поручение менять стабильный канал.

18.12.2026. NATRO-032, SETUI-001–011, WIN-002, GATE-045 и REL. Для [проверки на машине](docs/tasks/2026-12-18-home-bars.md) подготовлена подписанная пара 4.0.1 из 0b7e87670572afd575a157365007deb04445f35d, [сборка 50357967528](https://github.com/AGKulikov/Status/actions/runs/50357967528), 3334 тестов Android и 763 проверок Python без ошибок и пропусков. Подписи совпали с 4.0.0. Канал обновлений и Helper не менялись. FIELD открыт. Условия видимости и состав проверок прежние.

18.12.2026. NAV-001/002/003 и GATE-085. [Проверка влияния наклона на подсказки HUD](docs/diagnostics/hud-tilt-2026-12-18/README_RU.md) выполнена на синтетических маршрутах с приближённой перспективой. Вопрос пользователя не изменяет настройки. Актуальность для прошивки KX11 нужно проверить при одинаковом масштабе карты.

## 18.12.2026 · Перспектива объектов карты HUD

Новое решение владельца. Для HUD изучить влияние расстояния на размер и форму наших дорожных знаков и светофоров. Сначала выполнить наглядное сравнение двух вариантов и контроля без сборки. Предыдущие условия MAP-021/032/033/038/054, CARD-026 и GATE-085 сохраняются. Изменения на устройстве пока не согласованы.

| ID | Требование | Статус / критерий |
|---|---|---|
| MAP-073 | На карте HUD оценить уменьшение удалённых объектов по их собственной дальности, сравнить объёмный корпус с ровными надписями и перспективу всего знака вместе с цифрами. | [Эксперимент](docs/diagnostics/hud-depth-2026-12-18/README_RU.md). Сравнить с текущим видом и простым уменьшением на одинаковых маршрутах. Сохранить географические привязки и проверить совместную видимость подсказок, размер цифр и стабильность. Без сборки. |

18.12.2026 · MAP-073, результат TEST. [Сравнили пять вариантов](docs/diagnostics/hud-depth-2026-12-18/README_RU.md) на 1 000 маршрутов. При 55° и 76 % в диапазоне 20–150 м доля успешного совместного размещения выросла с 58,88 до 61,34 % при простом уменьшении и до 62,34 % при наклоне всей выноски. Оценка высоты дальних цифр 84 и 56 % соответственно. В обоих опытах больше исчезновений и возвратов знака. Ограничение прежней областью сохраняет исходное число возвратов и даёт 59,22 %. Моделирование завершено. Предложения для дальнейших проверок ничего не заменяют. Реализация не согласована, FIELD открыт.

## 18.12.2026 · Публикация готовой пары 4.0.1

Владелец подтвердил выпуск подписанных Natro и Навигатора 4.0.1 в стабильный канал без изменений HUD. Эксперимент MAP-073 и изменение дальности отложены. Версия 4.0.0 остаётся тестовой.

REL-001–011/013–015/017, GATE-004/006. SOURCE [0b7e876](https://github.com/AGKulikov/Status/commit/0b7e87670572afd575a157365007deb04445f35d), TEST [сборка 50357967528](https://github.com/AGKulikov/Status/actions/runs/50357967528), APK [публикация 50371741518](https://github.com/AGKulikov/Status/actions/runs/50371741518). [Проверены оба APK и канал после публикации](docs/releases/4.0.1/CHANNEL_RU.md). Манифесты предлагают 208021434 и 739564678. Полученные файлы совпадают с утверждённой парой. Подписи соответствуют предыдущим версиям. FIELD для NATRO-032, SETUI-001–011, GATE-005/045/085 открыт. Установка и поведение на реальной магнитоле этой проверкой не подтверждаются.

## 19.12.2026 · Проверка приборки и ANCS на 4.0.1

[Отрицательный FIELD и проверка исходников](docs/diagnostics/FIELD_4_0_1_2026_12_19_RU.md). CLUSTER-017/018/022–024/026, DIM-004, GATE-059/066/107. Сигнал 33 пришёл до первой заявки. Готового окна для обновления наблюдений нет. ANCS-001/002/004/006/012–014, NOTIF-001, FIELD-001, GATE-061. Владелец открыл около 14:52 тот же Helper, с которым раньше всё работало. После появления обоих сервисов зарегистрированы 15 отказов проверки привязки и 15 автоматических повторов, хотя обработчик требовал явной привязки. Проверить возможность обновить состояние DIM до первого окна, остановку повторов при отклонённой привязке и фактическое получение уведомления. Правила приоритета дисплея и идентификации телефона сохраняются. Результаты не меняют опубликованные APK.

## 19.12.2026 · Оформление лаунчера 4.0.1

SETUI-004/005/006. [Отрицательный FIELD и проверка исходников](docs/diagnostics/FIELD_4_0_1_LAUNCHER_2026_12_19_RU.md). При двух открытиях редактора HOME закрылись настройки, которым принадлежит черновик. После подтверждения во вложенном редакторе доступен предпросмотр до сохранения верхнего уровня. Перезапись после успешной записи на диск не доказана. Сохранить правила отмены и раздельных профилей. В той же загрузке повторились CLUSTER-018/022, DIM-004, ANCS-001/006, FIELD-001. Изменений требований и приложений нет.

## 19.12.2026 · Навигатор и HUD 4.0.1

[Два журнала, проверка последовательностей и моделирование](docs/diagnostics/navigation-401-2026-12-19/README_RU.md). WIN-001/004, NAV-004/011/012/016/017/020, CARD-017–019, MAP-032/033/063/068/069, GATE-058/063/082/085/087. В пяти паузах данных HUD две связаны по времени с потерей маршрута. Статическая проверка повторяет три из пяти отказов размещения знака полос. Высокое окно ECARX классифицируется как UNKNOWN. SOURCE и TEST по указанным частям, FIELD частичный. Физическая проверка и приёмка открыты. Прежние требования сохранены, MAP-073 остаётся экспериментом, APK и публикация без изменений.

## 19.12.2026 · Повторный вход на HOME и сопутствующие задержки 4.0.1

NATRO-032, WIN-001/002/021, GATE-045. [Отрицательный FIELD и три проверки передачи фокуса](docs/diagnostics/home-row-401-2026-12-19/README_RU.md). Владелец подтвердил появление строки виджетов при холодном запуске окна и исчезновение после повторного «Домой». SOURCE и TEST подтверждают разрыв скрытия и возможность пропустить срок 15 с от паузы HOME. Пауза и ответ на первом запуске не зарегистрированы. Физическое поведение системной строки остаётся открытым. SETUI-004–006, ANCS-006, MUSIC-001/004/008. Отдельно зафиксированы задержка интерфейса при отмене редактора, медленные записи состояния ANCS и восстановление музыки после возврата Wi-Fi. Ничего не заменено, приложения и канал без изменений.

## 19.12.2026 · Работа над исправлениями 4.0.2

Владелец поручил устранить ошибки из двух журналов 4.0.1, включая появление строки до повторного «Домой». [Область и результаты](docs/tasks/402-fixes.md). NATRO-031/032, WIN-001/002/021, SETUI-004–006, CLUSTER-017/018/022–024/026, DIM-004, ANCS-001–007/012–015, DIAG-313-WAL, NAV-004/011/012/016/017/020, CARD-017–019, MAP-032/033/063/068/069, MUSIC-001–005/008/009, BASE, BACKUP, REL и связанные GATE. Сохранены условия владения приборкой, проверки Helper и положения знаков. SOURCE и стендовые TEST по указанным сценариям. Приёмка на магнитоле, APK и обновление канала открыты.

## 19.12.2026 · Подготовка к стабильному выпуску 4.0.2

Владелец подтвердил выпуск Natro и Навигатора 4.0.2 после успешной сборки, проверки обеих подписей и обновления поверх стабильной 4.0.1. Разрешение заменяет ограничение на публикацию в первоначальном плане исправлений. Действуют REL-001–017, BASE-001/004/006 и GATE-003–006. [Требования, контрольные точки и связи](docs/tasks/402-fixes.md), [проверки и ограничения](docs/releases/4.0.2/README_RU.md). Helper 76, Музыка и эксперимент MAP-073 в выпуск не включены. До получения доказательств APK и PUBLISH открыты. FIELD проверяется отдельно.

## 19.12.2026 · Результат выпуска 4.0.2

Решение владельца выполнено. REL-001–017, BASE-001/004/006, GATE-003/004/006. SOURCE [a8447e2](https://github.com/AGKulikov/Status/commit/a8447e2424bbef11c3071bfe1223941a34bea55f), TEST [сборка 50498903457](https://github.com/AGKulikov/Status/actions/runs/50498903457), APK и PUBLISH [выпуск 50500815216](https://github.com/AGKulikov/Status/actions/runs/50500815216). [Проверка пары и канала](docs/releases/4.0.2/README_RU.md). Оба APK подписаны прежним сертификатом, манифесты предлагают коды 208021435 и 739564679. Сверка с 4.0.1 подтверждает совместимость по метаданным. Изменён только статус выпуска. Требования и прежние наблюдения сохранены. GATE-005 и FIELD по [плану исправлений](docs/tasks/402-fixes.md) открыты.

## 20.12.2026 · Наблюдения на KX11 после выпуска 4.0.2

[Отчёт и воспроизведение](docs/diagnostics/field-402-2026-12-20/README_RU.md). REL-011/013/014/016, GATE-005/006. Уточняется только статус проверки, ничего не заменено. APK и канал не менялись.

- CLUSTER-017/018/022–024/026, DIM-004, FIELD-002, GATE-059/066. После раннего 33 оба требуемых подтверждения отсутствовали. Автозапуск не состоялся, блокировка воспроизведена на JVM. Приёмка на автомобиле открыта.
- ANCS-001/002/004/006/012–015, NOTIF-001, FIELD-001, GATE-061/096. При сохранённой привязке два запуска завершились отказом проверки ответа Helper до подписки. Нужна сверка с журналом iPhone и реальным уведомлением.
- FILES-006, GATE-103. Код для «Файлов» на магнитоле был открыт, Safari работал. В Helper сбой при первичной привязке. Этап не установлен, проверка доступа к памяти и USB открыта. Смежные GATE-102/107 не закрываются.

## 20.12.2026 · Повторная регистрация Helper, основная карточка и состав указателя

[Две выгрузки 4.0.1 и новая поездка 4.0.2](docs/diagnostics/drive-402-2026-12-20/README_RU.md). REL-011/013/014/016, GATE-005/006. Уточнение наблюдений и областей проверки. Существующие правила и предыдущие результаты не заменяются. Изменений приложений и публикации пакетов нет.

- ANCS-001/002/004/006/012–015, NOTIF-001, FIELD-001. После ручной регистрации подтверждены автоматическое подключение при блокировке и четыре передачи во всплывающее окно. Работа со старой привязкой после обновления остаётся открытой. Доступ Natro к локальной сети подтверждён владельцем, FILES-006 и GATE-103 открыты.
- CLUSTER-017/018/022–024/026, DIM-004, FIELD-002. Вторая холодная загрузка повторила ранний 33 и отсутствие обоих ответов. Четыре отклонённых обращения воспроизведены на JVM. Приоритет машины сохраняется.
- CARD-009/011/012/015/017–026, NAV-019, MAP-032/033/054, GATE-036/041/058/060/077. Владелец подтвердил пустую область на основной синей карточке при автовысоте и отсутствие названия при видимом номере многосоставного указателя. Стенд показывает измерение визуально пустой строки и потерю второго блока при неполном составе маршрутных данных. Проверять переходы с названием и без, несколько блоков в одном указателе и раздельные поля. Нужна сверка каждого этапа с кадром на машине. Паузы данных маршрута и конфликты места на карте проверять отдельно.
- NATRO-031/032, WIN-001/002, MUSIC-001/004/008. Зафиксированы два кратких возврата верхней строки, задержка воспроизведения и восстановления онлайн-очереди, возобновление синхронизации после смены сети. Физическая проверка открыта.
