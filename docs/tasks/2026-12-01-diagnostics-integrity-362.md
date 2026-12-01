# Natro 3.6.2 — целостность журнала и диагностика записи на диск

Поручение пользователя после первого полевого разбора 3.6.1: «Исправляй».
База release/natro-3.6.1: af37aad69759b6afea4d0b606da192e93fe7929f, remote совпал,
рабочее дерево чистое. Источник: [первый полевой архив](../diagnostics/ANCS_FIRST_FIELD_3_6_1_2026_12_01_RU.md).

До реализации прочитаны AGENTS, COMMON, CURRENT, README/UPDATING/TASK_READING_TEMPLATE,
ANCS module, backup contract и полевой отчёт. Requirements check PASS:24modules/449rows,
revision f3fe14af42a6a621. Поиск DIAG-313/телеметри/fsync/queued-work: просмотрены23 результата;
относящиеся уточнения13.09 queued-work/экспорт,04.10 DIAG001…004,09.10 DIAG008/009,
10.10 DIAG313-WAL,01.12 ANCS006/007 прочитаны. Остальные совпадения старых релизов,
данных поездки/карты не расширяют разрешение на изменение транспортных решений.

| Требования | Состав и приёмка | Перед реализацией |
|---|---|---|
| ANCS-006/007,DIAG-001/002/004/008/009 | Восстановление границы частичной записи на фоне; чтение полных строк; безопасное объединение по session/sequence; явные потери/ремонт; тесты torn-tail,restart,duplicate,concurrent read,clear | OPEN |
| DIAG-001…004, уточнение13.09 | Сохранить main и framework writer queued-work-looper/стек QueuedWork/SharedPreferences первыми, ограниченный dump и явное усечение; regression насыщенного списка потоков | OPEN |
| DIAG-313-WAL,ANCS-001/002/012…015 | Не менять commit-before-effect,retry,сопряжение,владение GATT; диагностика не создаёт IO/main,радиозапросы или reentrant coordinator reads | OPEN |
| Backup/defaults | Рассмотреть реальные изменённые storage owners, прежние schemas/defaults, разрешитьcode395 и проверитьmigration; inventory fingerprint только послеreview | OPEN |
| REL-001…011/013…017 | Version3.6.2/code208021395, прежнийpackage/key, полныйCI, подпись и readback канала, исходникипубличны; Helper71/Navigator3.5.8 совместимы | OPEN |

Отдельно исследуется возможность точнее связать pending checkpoint с безопасным owner и
временем без изменения семантики хранения. Точный виновник fsync в архиве неизвестен;
массовая замена apply/commit или отключение сохранения не обоснованы. Навигаторский
cold-start анализируется отдельно:43сек до раскрытия surface не доказывают конкретную
исправимую причину или появление полезной карты. Изменения его политики требуют отдельного
доказательства и проверки соответствующих требований. Никаких новых пользовательских настроек.

SOURCE/TEST/APK/PUBLISH ожидаются. FIELD GATE-061/096, точная причина системных22/133,
дисковых задержек, реальная производительность и полный backup/restore остаются OPEN.

## Уточнение состава до соответствующих правок

Повторное чтение выявило ту же склейку в journal.log:3595. Исправление границ распространяется на DiagnosticJournal и его общий bounded reader/export; phone и общий writer используют общий pure IO helper. DIAG001/002/004/009 и существующие archive gates сохраняются. Проверки: partialtail→restart, doubletimestamp TSV, неполный concurrent read, корректность counters и прежняя ротация.

Пассивный PreferenceWriteDiagnostics подключается через existing BackupPreferences wrapper: bounded RAM pending/recent, allowlisted namespace+CE/DE, phase/wait/delegate/commit result. Apply-returned явно не означает disk-complete. Snapshot подключается к CausalDiagnostics без новыхIO/потоков, values/keys не записываются; ошибкиtracker не меняют реальный результат/исключение storage. Не изменяются apply/commit/locks/semantics. Regression proxy semantics и тесты bounded counters обязательны.

Навигатор: анализ обнаружил основное ожидание доendpointbind, не доказал безопасную смену policy. Таймеры и map gating не меняются. Этот пункт остаётся OPEN с существующей диагностикой.

Независимый review выявил связанную нагрузку: PhoneConnectorSettingsActivity обновляет телефонный журнал каждые500мс и вызывает disk tailText наmain; TXT export также делаетIOнаmain. В составе3.6.2 чтение/подготовкаэкспорта переносятся наограниченный singleworker сcoalescing иlifecycle/generation guards. UI/настройки/намерениеподелитьсяостаютсяmain; кнопки/формат/содержимое/clear прежние. Это применение существующего DIAG001/002 и уточнения13.09 об асинхронном просмотре, не изменениеподключения. Проверитьdestroy/stale callback/rapidrefresh и generationclear; settingsinventory сверитьприизмененииactivity.

## Реализация и локальные проверки

Реализованы phone/general framing и complete-only reader, validatedsession/sequence merge,
контрольclear/readgeneration, резервframeworkwriter сявнымусечением, passiveprefs tracker,
асинхронныйэкран/TXTэкспорт иqualitysnapshotпослечтенияканалов. Независимыйreview выявил
иустранил staleexportcounters,debugoffadmissionrace,manualforceво времяread иqueueadmission.
Replay исходногоархива:1600→1599строк,1malformedсклейкаучтена,последняя#370вместо#1.
НовыйpureJUnit:13phone/IO,10threaddump,4TSV,7prefs,6UIgate PASS; sourcegate2новыхи
прежниеэкспорт/scrollcontractsPASS. PythonIO9,passivemedia8,actionrecorder2PASS.
НовыеRobolectricphone3,bundle2,storageproxy2 иmigration395 ожидаютполныйCI.
Локальныеотказытолькоиз-заотсутствующихисторическихworkflowfixturesбудутпровереныCIс
неизменнымfixturetree16476dfb949ba0a69b4eb3ff94b9dcf9ceb69219. Никакиеassertionsнеотключены.
Storage review7owners выполнен,101owners total; новыеprefs/defaults/roots не добавлены.
SOURCEготовкCI,TESTfull/APK/PUBLISHOPEN,FIELDOPEN.
