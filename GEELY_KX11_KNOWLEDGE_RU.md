# Geely KX11 / ECARX — техническая база управления

## 12.12.2026 — повторное использование идентификатора GATT

[Шесть снимков KX11 и стенд Pie](docs/diagnostics/ble-2026-12-12/stale1000/README.md). В трёх снимках с регистрацией Natro Application ID 6 соответствовал трём разным UUID. В журналах обнаружено семь последовательностей повторной выдачи номера с другим UUID, кратчайший видимый интервал 822 мс. Это не нижняя граница. Время очистки при декабрьских обновлениях неизвестно. В стенде точность выбора клиента зависела от времени между наблюдением и командой.

## 12.12.2026 — сравнение повторов ANCS после обновления

[Стенд с кодом Natro](docs/diagnostics/ble-2026-12-12/variants1000/README.md) выявил зависимость результата от времени освобождения стека. Ограничение ожидания 15 секундами может скрыть долгие 133 и прервать будущий успешный ответ. Кандидат scan_mixed включает начальный поиск до 5 с, затем интервалы 5 и 12 с после отказов. В основной серии 478 сценариев с долгим 133 против 483 у базы. Для KX11 это гипотеза, необходимы HCI и реальное уведомление.

## 12.12.2026 — сроки ответа GATT и запуск после обновления

[API 28 и сопоставление с открытыми проектами](docs/diagnostics/ble-2026-12-12/apk-examples/README.md). Фильтр основного BootReceiver Natro подходит для MY_PACKAGE_REPLACED. В 13 исторических сеансах видны 40 успешных ответов, 33 отказа 133 и два запроса без видимого результата. Два повторных открытия дали CONNECTED через 14,327 и 15,520 с. У первого подтверждена последующая готовность ANCS. Проверка нового алгоритма на автомобиле остаётся открытой.

## 12.12.2026 — опрос GATT перед connectGatt на стенде

[На 1 000 входах с 10 вариантами](docs/diagnostics/ble-2026-12-12/compare1000/README.md) сохранение действующего клиента и безопасная проверка общего профиля дали столько же готовых первых сеансов, сколько текущий алгоритм. Пропуск при CONNECTED теряет часть готовых сеансов. Реальное состояние закрытия нативного канала при обновлении остаётся неизвестным. Распределение условий искусственное.

## 12.12.2026 — состояние GATT и активная подписка ANCS

[Проверка системного APK, 13 тегов Natro и AOSP](docs/diagnostics/ble-2026-12-12/reuse/README.md) показала, что GattService KX11 объединяет адреса клиентов и серверов, а gatt=false в журнале Natro отражает только локальное состояние. Android Pie может использовать открытый канал для нового клиента. Наличие такого канала во время замены APK на KX11 не установлено.

## 12.12.2026 — распознавание приватного адреса iPhone

[Анализ журналов и стенд Android 9](docs/diagnostics/ble-2026-12-12/address/README.md) показали, что между августовскими трассами произошло сопряжение и добавление в список распознавания. В AOSP Pie таймер 30 с одинаков при разных состояниях списка. По длительности 133 в приложении нельзя установить потерю записи в контроллере. Для проверки на KX11 нужен синхронный HCI при обновлении.

## 12.12.2026 — системная служба Bluetooth и iPhone

[Проверены шесть дампов](docs/diagnostics/ble-2026-12-12/system/README.md). В системном Bluetooth.apk смерть клиента Binder приводит к снятию регистрации GATT. В августе зафиксированы отмены прямых запросов к публичному адресу на фоне живой связи Classic. В другой сессии успешное подключение использовало распознанный приватный адрес. Связь с декабрьским статусом 133 не доказана.

## 12.12.2026 — PHONE_CARPLAY и данные iPhone

[В библиотеках KX11](docs/diagnostics/phone-profiles-2026-12-12/carplay/README.md) найдены настройки iAP2 для питания и связи. В 56 методах штатного интерфейса и 10 интерфейсах обратного вызова не выявлено явной выдачи произвольных уведомлений iOS. На данном автомобиле права и состав получаемых данных требуют проверки.

## 12.12.2026 — DiPlay-Monjaro и статус 133

[В открытых версиях 1.0.14 и 1.0.15](docs/diagnostics/phone-profiles-2026-12-12/diplay-133/README.md) обнаружены проверка RFCOMM при запуске iAP2 и отключение A2DP Sink выбранного iPhone. Реализация восстановления ANCS после GATT 133 не обнаружена. Применимость к конкретной прошивке и сторонним APK не проверялась.

## 12.12.2026 — BLUETOOTH_COEXISTENCE и сторонняя практика на KX11

В DiPlay для другой KX11 подтверждено отключение A2DP Sink по адресу. В экспериментальном варианте автор наблюдал возврат HFP при сохранении запрета музыки, при загрузке магнитолы возможен сброс запрета. В стендовых проверках DiPlay воспроизведены два риска возврата настройки. В CarService выбор первого и второго телефона отделён от настроек допуска профилей 0 и 100. [Сравнение и результаты](docs/diagnostics/phone-profiles-2026-12-12/third-party/README.md).

## 12.12.2026 — BLUETOOTH_COEXISTENCE, уровни подтверждения

При UID 0 и активном пользователе 0 в модели KX11 ответ может достигнуть границы native. В штатном экране порог восемь и таймер 20 с. В клиентских профилях приоритет 0 ограничивает соединения по адресу, при штатном connect DM запрашивает 100. У CarPlay и CarService тоже есть запись приоритета. Временная пауза автоподключения не гарантирует постоянного запрета. [Стенд, исходные хеши и ограничения](docs/diagnostics/phone-profiles-2026-12-12/offline/README.md).

## 12.12.2026 — сопряжение, ADB и BLUETOOTH_COEXISTENCE

Три из шести снимков ADB за 14–15 августа содержат UID 0, остальные UID 2000. В журнале Natro за 9–10 октября семь отметок проверки root для HUD. Для системного подтверждения числового кода KX11 проверяет пользователя и BLUETOOTH_PRIVILEGED. Занятое сопряжение и заполненный список пар способны прервать путь до отображения запроса. Для конкретного перехода на новый телефон причина не установлена. [Проверка и ограничения](docs/diagnostics/phone-profiles-2026-12-12/pairing.md).

## 12.12.2026 — HFP Client и A2DP Sink, BLUETOOTH_COEXISTENCE

DM 4.5.9.0 поддерживает отдельные команды 5 и 6. В августовском снимке оба разрешения DM имеют уровень normal. В установленном ECARX API булев флаг отклонения HFP передаётся службе, оба метода A2DP возвращают false. В Bluetooth.apk существуют отдельные вызовы native. Адресная блокировка и доступ из Natro не доказаны. [Проверки, хеши, ограничения](docs/diagnostics/phone-profiles-2026-12-12/README.md).

## 12.12.2026 — смена iPhone и BLUETOOTH_COEXISTENCE

В поле меняется окончание выбранного адреса между 25.10 и 07.11. При 3.3.8 до смены уже было три ответа 133. В одном запуске 3.4.1 после смены пять ответов 133 по действующей записи, затем READY. 12 ноября виден ANCS при отсутствии сервиса Helper в 77 проверках. В текущем коде позднее появление нового адреса в списке уже после события BOND_BONDED способно оставить ожидание временного адреса. Это результат стенда. Последовательность событий при реальной замене не записана. [Исследование и проверки](docs/diagnostics/iphone-switch-2026-12-12/README.md).

## 12.12.2026 — BLUETOOTH_COEXISTENCE и первичная привязка iPhone

В 62 уникальных архивах KX11 не обнаружены этапы явной привязки. Все 111 наблюдаемых переходов к READY относятся к сохранённой записи. После отметок замены Natro видны 33 ответа 133 в 8 из 13 запусков. В 10 запусках есть пропуски. На API 28 отдельно воспроизведены потеря отмены и выбор прежнего телефона, на извлечённых методах — отказ после восстановления временной записи. Связь этих ошибок с 133 на машине не установлена. Нужны проверка с двумя телефонами и повторное подключение после обрыва при сохранении. [Методика и результаты](docs/diagnostics/enrollment-2026-12-12/README.md).

## 12.12.2026 — BLE и ANCS, BLUETOOTH_COEXISTENCE

В журнале Natro 3.8.1 после потери готового соединения со статусом 40 клиент при первом положительном подтверждении регистрации был отправлен на закрытие с нулём реальных повторов. Такой переход воспроизведён в коде 3fea6e8. После замены APK в другой выборке 31 из 33 видимых ответов 133 при подключении пришли через 30,007–30,036 с. Для них уже были положительные проверки регистрации. Причина задержки радиоконтроллера и состояние предыдущего клиента по одним журналам приложения неизвестны. [Условия и критерии следующего измерения](docs/diagnostics/ble-2026-12-12/README.md).

## 11.12.2026 — NAV_GUIDANCE и BLUETOOTH_COEXISTENCE

В поездке с 3.8.4 видимый знак у поворота не попал на HUD. Часть результатов `pixel_mismatch` была получена без сравнения изображения, поскольку ни одно допустимое положение не помещалось в области захвата. После установки без перезагрузки ANCS 11 раз получил GATT 133 до обнаружения сервисов. Журнал старой версии по адресу сохранённой пары не подтверждает, допускала ли её реклама подключение. [Полевые данные и хеш выгрузки](docs/diagnostics/FIELD_3_8_4_2026_12_11_RU.md).

Для 3.8.5 добавлены отдельная проверка положения штатной текстуры у верхнего края карты и различение свежей connectable-рекламы и простого обнаружения сохранённого телефона. Оба вопроса требуют проверки на KX11. [Проверки исходников](docs/tasks/2026-12-11-field-fixes-385.md).

## 24.10.2026 — MEDIA gestures, STATIC/SOURCE; FIELD OPEN

В XSF c4e38040 подтверждены физические R коды200085/200087/200088 и
InputImpl cookie0 pressed/released. Готовые media85/87/88 не измеряют hold;
long next/prev даёт90/89, R play/pause —85. Общий распознаватель расширен,
но действие допускается только после NEDIA того же press (call/DIM/gallery
не равны media). 10 новых replay и7 прежних PASS; полный CI40076243146 (2194Android/279tool)
и подписанный APK3.3.6 PASS. FIELD OPEN.
Native LCFG может дать подтверждение позже1000мс, fallback1500мс.
[Полный разбор и источники](docs/geely-kx11/MEDIA_GESTURES_2026_10_24_RU.md).


## 23.10.2026 — media delivery, SOURCE candidate / FIELD OPEN

Лог21.10:26 stale-событий с age26.9–30.2s; до отказа вырос поток светофоров.
XSF APK создаёт свежие uptime KeyEvent и sendBroadcast, точка runtime-задержки
не установлена. Добавлены активный NEDIA receiver и ограничение timestamp-only
уведомлений светофора;6 portable tests PASS, Android/APK/FIELD OPEN.
[Доказательства, SHA и границы](docs/geely-kx11/MEDIA_DELIVERY_2026_10_23_RU.md).

## 18.10.2026 — 3.3.2 SOURCE: OEM-преддиалог и завершённый OFF

STATIC framework/services из KX11 dump20.24.10.23024.41151/539: одиночный
Instrumentation.execStartActivity перед запуском проверяет верхний пакет другого
дисплея; getOtherThanCurrentDisplay(2)=0, поэтому настройки Natro могут вызвать
CSD/PSD-диалог вместо создания окна. Public startActivities с одним собственным
intent проходит в обычный ActivityStarter с теми же options/правами, без этого
преддиалога. SOURCE выделяет данный путь; никакой остановки пакета/переноса settings.
OFF использует BEGIN/exit0/freshness и5ограниченных повторных чтений UNKNOWN;
полный пустой display допускает FREE, видимая собственная панель ждёт удаления.
Production replay/ICU PASS; Android CI/APK ожидаются. FIELD10циклов OPEN.
Точная причина исторического UNKNOWN по отсутствующему raw ответу не установлена;
совпадение JAR с текущей машиной не измерено. Renderer/hide крыльев не реализован.
[Разбор и SHA](docs/geely-kx11/research-2026-10-18-wings/OEM_LAUNCH_332_RU.md).


## 18.10.2026 — 3.3.1 OFF остановился на UNKNOWN

FIELD: собственная Activity закрылась, но CloseCoordinator завершил переход
с owner=UNKNOWN и не отправил stock DIM sequence. Сырой am stack list отсутствует;
неизвестный parser/owner нельзя объявлять свободным экраном. Следующий шаг —
адресный read-only task snapshot сразу после OFF, без QNX и повторного reboot.
[Временная шкала и ограничения](docs/geely-kx11/research-2026-10-18-wings/FIELD_331_CLOSE_UNKNOWN_RU.md).
Production не менялся; причина UNKNOWN и GATE-059/066 OPEN.


## 18.10 после10:00 — освобождение DIM и отмена старого OFF

SOURCE добавляет подтверждённую по mNavi команду DIM(2,8,8,[0]) после mode1
и readback1, только при свободном дисплее. Существующий read-only am stack list
различает собственную панель, OEM dimmenu/HUD и другие видимые Activity.
Другое приложение удерживает режим; отсутствие/неоднозначность данных сохраняет DIM
и сообщается как неподтверждённое выключение штатного режима. Возврат своей панели
на HU не добавлен: её task закрывается согласно CLUSTER-026.
Отдельная отменяемая операция закрытия защищает ON от поздних revoke/DIM callbacks;
авторизация ограничена epoch. Production replay и ICU PASS, Android CI ожидается.
Это SOURCE/TEST, не доказательство причины OEM-диалога или FIELD-исправления.
[Отчёт](docs/geely-kx11/research-2026-10-18-wings/SWITCH_CLOSE_FIX_RU.md).
Ниже сохранены исторические выводы до этой реализации.

## 18.10 08:55/08:58 — первые wings ZIP и перенос без остановки

Два ZIP3.3.0:34/34manifest size/SHA иCRC PASS; mode1/1 и3/3, но bootID разные.
Полный screencap help пришёл с exit1 и был ошибочно отброшен: оба PNG показывают
HU, не DIM. Узкий SOURCE фикс принимает только этот полный help с exit0/1;
10 portable checks PASS. Нового APK/FIELD снимка нет. Before Client / after Device
не разрешают исключать HWC; геометрия/имя слоя не устанавливает renderer крыльев.

USER: эталон переключателя Natro — пункт mNavi переноса активного приложения
между экранами без остановки, не ветка перезапуска выбранного навигатора.
Три сохранённых standalone mNavi2.0 побайтно одинаковы. Для меню «На экран
водителя»/«На центральный экран» установлена resource→handler→nav-specific цепочка,
включающая shell force-stop helper; успех команды/смена PID не наблюдались.
Нельзя обобщать это до всех переносов или опровергать пользовательский сценарий.
Точное соответствие установленной версии нужному пункту остаётся OPEN.

В Natro same-process launcher, в проверенном mNavi внешний caller; гипотеза
происхождения OEM-диалога не доказана одним сравнением. Runtime переключателя
не изменён, self-force-stop не добавлен. [Источники/SHA/anchors/план и ограничения](docs/geely-kx11/research-2026-10-18-wings/FIELD_0859_AND_SWITCHING_RU.md).
CLUSTER-023/024/026, GATE-059/066 и FIELD renderer/hide остаются открытыми.
Поправка пользователя09:35МСК: сравнить именно обратную последовательность.
У Natro off нет display0 запуска, DIM[0] и dashboard-owner gate; закрывается
своя Activity/task и запрашивается mode1. Различие подтверждено исходником,
но физическая причинность ещё OPEN; одним external caller вопрос не объяснён.

## 18.10 — адресный Android collector в Natro

Кандидат3.3.0 переносит следующий шаг поиска владельца в приложение: две
метки состояния, NaviMode и ownership metadata, временные границы, PNG из
обнаруженных built-in IDs на API28 либо явно unmapped default. Без QNX driver
lock/смены режима/root escalation. Это SOURCE/TEST, не новая FIELD атрибуция.
[Инструкция и ограничения](docs/releases/3.3.0/README_RU.md). Renderer/hide OPEN.

## 18.10.2026 — 73 архива, KZB-растры и границы производителя пикселей

Сверены73архивных объекта текущего набора Natro:55загруженных,18прежних
результатов/инструментов,70уникальных SHA. Контейнеры и вложения проверены;
полный смысловой разбор всех программ не заявляется. Исходная encrypted
update.zip покрыта предоставленной clear-копией по размеру/CRC; отдельный
encrypted fixture относится к старому криптоинструменту. Перечень исключает
несвязанные и отсутствующие исторические файлы.

Новый STATIC/IMAGE: в3KZB восстановлены2209табличных записей, декодированы
539PNG+304ASTC6×6,46image-reference lists разрешены внутри контейнеров.
Просмотр415позиций (370немиповых+45семейств mipmaps) и увеличенных кандидатов
не дал подтверждённого совпадения с крыльями. Kanzi mesh/state/property semantics
и отсутствующая native libkanzi.so не объявлены восстановленными. Проверенные
Java DisplayContext usages относятся к local settings/passenger/toast UI.

QNX: screen-gles2 fill/texture draw используют caller rect/alpha и готовую
texture; VideoProcessing/AIS/EGL paths конвертируют/передают буферы. HAB wfd_be
selectors44/45 — stubs, но локальная libopenwfd открывает /dev/openwfd_server,
где handlers реальные. Локальный composition API был известен14.10; новое
уточнение — разница маршрутов и поток UtilityMgr, удерживающий общую critical
section до unlock event. Такой query не превращается в пассивный автосбор.
В двух поздних procnto snapshots RX PT_LOAD идентичен исходному; различается RW.

Renderer и принимающий UART navigation dispatcher не найдены. Идентификация
QDI1/layer16 по config не равна владению крыльями; Screen readback и framework
screenshot не гарантируют конечный HWC/DIM кадр. Следующая развилка — где именно
появляются подтверждённые пиксели: Android producer, QDI1 composition или внешний
DIM. Для конкретного owner затем извлекаются установленный SHA/JNI/сцена либо
HW/SW-идентифицированная прошивка панели. Название поставщика не угадывается.

[Отчёт, адреса и источники](docs/geely-kx11/research-2026-10-18-wings/REPORT_RU.md) ·
[Предметный план и сборщик](docs/geely-kx11/research-2026-10-18-wings/NEXT_STEPS_RU.md).
SOURCE/TEST — исследование; production/APK без изменений; FIELD независимого
скрытия при сохранении карты/приборов OPEN. Полная семантика остаётся отдельным
явным остатком, количество прочитанных файлов её не подменяет.

## 18.10.2026 — SOME/IP dispatch, MAX96755 getter и четыре DSP-таблицы

STATIC по существующему ZIP578306: все шесть регистраций sc_qnx_vip_proxy
сопоставлены с реальными callback и назначением vtable. Прослеженные потребители
обслуживают ACK/питание, heartbeat/health, USB, время и RVC. Display notification
в проверенной ветви относится к камере заднего вида, не к navigation layout.
VsomeipTestService sendFullMapModeReq — уже известный тестовый sender;
дополнительно разобран callback0x3378, не меняющий графическое состояние.
MAX96755_QC_0 GetCustomAttr0x364c возвращает геометрию/параметры строк узла.
Загрузка обеих UART panel libraries в openwfd_server подтверждена старым mapping,
но вызов getter во время анимации не установлен.

Дополнительно прослежен screen-c2d: dlsym binding→blit callback→c2dDraw;
геометрия/alpha поступают от caller, связь с крыльями не установлена. Прежние31
относятся только к direct-import candidates, не ко всему графическому коду.
Четыре прежних DSP dynamic-table ошибки разобраны: данные доступны по
PT_DYNAMIC.p_vaddr через PT_LOAD, хотя p_offset заEOF. Проверены все таблицы
и146relocations; новых Screen/OpenWFD/GLES consumers не выявлено.
Поправка provenance: прямо в ZIP976QNXentries/732ELFpaths/689uniqueSHA,
а977/733/690 ниже — прежний извлечённый корпус. Пятая прежняя exception
не соответствует ELF в этом ZIP. Все31graphics candidates сверены по SHA.
Не считать восстановление metadata полным semantic reverse engineering.
[Подробный разбор и машинные источники](docs/geely-kx11/research-2026-10-17-white-bar/QNX_DISPATCH_AND_DSP_20261018_RU.md).
Renderer/принимающий navigation dispatcher/независимый hide OPEN;
production/APK/FIELD исправления не менялись. Новый полный сбор не требуется.

## 17.10.2026 21:44 МСК — исправлено покрытие ELF, новые дампы не запрошены

USER correction: полный QNX уже передан; продолжать анализ имеющихся байтов.
Проверка файлов/строк не равна полному reverse engineering. Новый сбор не
является условием продолжения; прежний FIELD gap — отдельная проверка гипотезы.

STATIC: section-only import scan пропускал ELF без именованных dynamic sections.
PT_DYNAMIC восстановил таблицы211ELF; в текущем корпусе690uniqueELF,
685parsed/5explicit exceptions,31graphics candidates вместо16. Все прежние
импортные совпадения сохранены. life_cycle_man_demo handlers — display power
и power/sleep events; libivrenderer Screen path — передача готового OMX buffer;
ssplash — image load/post/pause. В этих путях независимый wings control не найден.
BridgeChip loader просмотрен до динамического plugin entry, active binding OPEN.
Два дополнительных raw landscape ресурса визуально не совпали с видео.
Полный смысловой разбор всех функций не заявляется; renderer/hide FIELD OPEN.
[Подробности и машинная карта кандидатов](docs/geely-kx11/research-2026-10-17-white-bar/QNX_COVERAGE_2144_RU.md).

## 17.10.2026 — продолжение21:34: PA_Gauge reader доведён до диагностики

STATIC UDS ELF32ca16b3: GOT0xf1fd8→PA_VS_VehicleSpeedDigital0x102c10,
reader DA2B0x1aaf0 через flock/getValue читает speed; two-byte callback привязан
к SomeIPClient::sendData0x3c498 (service0x000d/event0x000a). Прямой caller
excuteAll0x1b9b8 вызывается после availability service0x000d/0x000f instance1.
Это диагностическая ветвь; mode её аргумента не равен Android NaviMode.
По ограниченному ADRP/GOT анализу другие gauge globals найдены в initializer,
новой связи с renderer/alpha/фоном нет. Нельзя объявлять отсутствие renderer
во всём ELF/системе. Предыдущая PA_Gauge гипотеза уточнена, не удалена.
FIELD vehicle280555: повторно сверены mapping/metadata, PID1175638,16pages
PA_Gauge; sharecnt2 не раскрывает другого consumer. Видео другой минуты.
[Адреса, хеши и ограничения метода](docs/geely-kx11/research-2026-10-17-white-bar/PA_GAUGE_READER_2134_RU.md).
Runtime/APK не менялись; независимое скрытие крыльев OPEN.

## 17.10.2026 21:16 МСК — FIELD VIDEO: крылья, цифры и карта меняются поэтапно

IMG_8808: нижние подложки начинают выходить около10.1с;11.1–11.2с уже видны
без нижних цифр, которые появляются с11.3с. Карты в клипе нет до конца14.23с.
IMG_8809: карта пропадает около6.7с, крылья уходят вниз, цифры гаснут позже;
7.5с нижняя компоновка исчезла,7.7с возвращается обычная дуга/верхняя скорость.
Это поддерживает гипотезу штатного оформления навигационного режима и уточняет
прежнюю поправку о выходе из него после HU reboot. Визуальные стадии не равны
доказанным отдельным слоям или найденному независимому hide API.

SOURCE Natro3.2.9: mode3/wake перед запуском Activity совместим с отсутствием
карты при уже видимых крыльях; выполнение конкретного пути в видео неизвестно.
PA_Gauge даёт направление поиска данных, но renderer/состояние оформления
остаётся отдельной задачей. Уточнён next_step CLUSTER_WINGS: принимать во
внимание переключение компоновки и анимацию background/gauges, не только globals.
Часы21:06/21:09–21:10 не позволяют привязать эти переходы к дампу20:47–20:52.
[Кадры, SHA, статические цепочки и границы выводов](docs/geely-kx11/research-2026-10-17-white-bar/WINGS_VIDEO_2116_RU.md).
Runtime/версия не менялись; renderer/hide/белая полоса и FIELD исправления OPEN.

## 17.10.2026 20:53 МСК — FIELD3.2.9: передача завершена, остаточные имена

Vehicle280555 SHA640b43db,52payload size/SHA PASS.1079examined/965exclusions,
9stable+2changed,4problem paths,13slog2/10mappings. Kernel/logcat exit0;
предыдущий logcat timeout в этом сеансе не повторился. Две ссылки указывают в
недоступный aarch64le/lib; sibling .so.1 уже получены. libpng.so ENOENT;
libclock.so.1 не прошёл consistency gate, его ранее разрешённая цель уже есть
в полном архиве. Новый дефект протокола/чтения содержимого не установлен.
DIM_Slog prefix сохранён, рост5365636→5893358; procnto bytes меняются между
чтениями. Bus-devices partial из-за отсутствующих путей не равен потере QNX.
[Причины/повторная проверка старых bytes/границы](docs/geely-kx11/research-2026-10-17-white-bar/FIELD_2053_RU.md).
Runtime не изменён; wings/white-bar/физические media/title OPEN.


## 17.10.2026 19:11/19:15МСК — новые FIELD3.2.7/3.2.8

System688852/diagnostics674546: ANR/restart plus.monjaro18:48:11, dimmenu
PID4570→9287, затем Global/SDK1 и allow Natro; Sys2038 shown/display2.
Кандидат MConfigInitService усилен временной связью: STATIC46.1/48 пишет1 и,
при AppOp без allow, force-stop dimmenu → allow → MediaButtonReceiver broadcast.
Выполнение ветки в этом эпизоде, installed version и writer/pixel owner не
доказаны. Owner=false/2 overlapping stacks и stale tab/center блокируют repair.
Vehicle3728773.2.8:1080examined/обходзавершён,966exclusions,26resolvedlinks,
8stable+2changedfiles,3ENOENT paths,13slog2/10mappings.50manifest SHA PASS.
Logcat timeout15005ms после QNX не потерял его bytes. Новая сводка3.2.9 и
finite logcat horizon подготовлены; исправление полосы/крыльев FIELD OPEN.
[Разбор и границы](docs/geely-kx11/research-2026-10-17-white-bar/FIELD_1911_1915_RU.md).

3.2.8 опубликована19:03:53МСК: SOURCE5e4f40ce,CI39046959187,
2175Android/265tool/108Java cases PASS; прежний cert/API28/1517payload PASS.
[Выпуск и readback](docs/releases/3.2.8/README_RU.md). Новый FIELD подтверждает
изоляцию QNX, native links и исключения; полный архив и install-over settings OPEN.

## 17.10.2026 — SOURCE исправления досборщика3.2.8

Vehicle QNX перенесён перед всеми Android snapshots, чтобы их timeout не
блокировал основную докачку.15s deadline/ограниченный stdout, остановка после
неподтверждённого exit, stage/elapsed/suppressed cause в ZIP. Это устраняет
доказанный дефект порядка3.2.7 на уровне SOURCE; первичная причина ADB сбоя
и FIELD докачки остаются OPEN. PA_Gauge/renderer/hide крыльев без новых выводов.
[Статус и проверки](docs/releases/3.2.8/README_RU.md).

## 17.10.2026 — FIELD3.2.7: обход подтверждён, докачка прервана ADB

System857396:4772paths/552EOF/13directory failures,10wide mappings и13slog2;
/dev/shmem перечислен после identity collision.41stable QNX файла равны прежним.
Vehicle663180: ADB потерян на channel-log ДО QNX; исключения/readlink не проверены.
Обнаружена зависимость основного сбора от необязательных Android-журналов.
UDS mapping содержит PA_Gauge; initializer старого ELF создаёт speed/RPM/
coolant/fuel AtomicStruct. Это зацепка данных, не найденный renderer/hide.
[Источники, SHA, ограничения и следующие шаги](docs/geely-kx11/research-2026-10-17-white-bar/DUMPS_327_857396_663180_RU.md).

## 17.10.2026 — полный QNX578306 и новый путь ссылок

Получены974double-read файла,29open_failed_or_link и2changing; full ZIP CRC и
1011manifest hashes проверены. Пропуски —28ELOOP/1ENOENT, не29отсутствующих
библиотек. В конкретном qconn найден metadata-only lstat/readlink (typea000),
SOURCE3.2.7 получает canonical target без снятия NOFOLLOW и исключает977ранее
проверенных файлов из двух дампов. Это ещё не FIELD нового протокола.
Исправляется ложная дедупликация /dev/shmem и /dev/tymem по одному inode.
Подробности и точные SHA: [докачка](docs/geely-kx11/research-2026-10-17-white-bar/QCONN_LINKS_RU.md).
[Исследование крыльев](docs/geely-kx11/research-2026-10-17-white-bar/VEHICLE_578306_RU.md):
UDS DIM handlers частично заглушки; PNG/DLT не дали renderer; UART толькоHUD31
с валиднымCRC. Screen screenshot IDs не равны QDI/Android.195HUD callbacks/8HAL
receives не доказывают причину. Renderer/hide, синхронные пиксели и FIELD OPEN.

## 17.10.2026 16:22:38 — QNX снова активно отклоняет TCP8000

Фото IMG_8800.jpeg: ADB Connected127.0.0.1:5555, Android198.18.34.15:35586
SYN16:22:38.080729 →198.18.34.2:8000; ответ .2:8000 RST/ACK16:22:38.081052
(323мкс). nc Connection refused; tcpdump2captured/2received/0dropped.
Код0 относится к команде захвата и не подтверждает qconn. До greeting/file
protocol не дошло. Это packet-level active refusal; по нему нельзя отличить
отсутствующий listener от активного сетевого reject. В14:45 тот же endpoint
отвечал QCONN, значит доступ изменился. Root/shell сами по себе это не лечат.
Пользователю предложена штатная перезагрузка на стоянке и bounded probe
`toybox timeout 5 toybox nc -w 3 198.18.34.2 8000`, затем новый полный архив
через кнопку Natro при QCONN. Reboot не гарантирован; без него доступ раньше
тоже наблюдался13:07. Проверенной команды запуска qconn из Android нет.
Причина/альтернативный административный канал/FIELD полного архива OPEN.

## 17.10.2026 — MConfig48: уведомление режима вождения на HUD

В предоставленном APK подтверждён TextView: верхний центр728×190 HUD,
10sp bold black, белая плашка50dp radius, горизонтальные отступы10dp,
без иконки; keyed3000ms с заменой предыдущего текста. Natro повторяет вид
собственным Canvas и прежним confirmed `vehicle.drive_mode`, без новых ID,
записи режима и независимого SDK owner. Поведение на реальном HUD FIELD OPEN.
[Точный APK SHA, ресурсы/методы и acceptance](docs/geely-kx11/research-2026-10-17-white-bar/HUD_DRIVE_MODE_RU.md).

## 17.10.2026 — расширение сбора на содержимое QNX и каналы

По прямому запросу пользователя новый отдельный SOURCE3.2.5 собирает обычные
файлы выбранных QNX roots целиком, включая /userdata/DLT/DIM_Slog* и /persist;
также metadata интерфейсов/сервисов/маршрутов/сокетов и журналов каналов на шлюзе.
AP/VP `.1`, QNX `.2`, SPI4 bridge, UART/display и SOME/IP/IPCP не смешиваются.
Никакого нового renderer крыльев, remote filesystem другого ECU или физического
hide этим не подтверждено. Full-tree FIELD/NOFOLLOW interoperability ещё OPEN.
[Scope, протокол, тесты и ограничения](docs/geely-kx11/research-2026-10-17-white-bar/FULL_VEHICLE_ARCHIVE_RU.md).

## 17.10.2026 — FIELD после reboot и проверка фактической libopenwfd.so

Пользователь подтвердил reboot ДО QCONN/tcpdump14:45; полоса исчезла после
reboot. Связь успеха с promisc отозвана как неподтверждённая. Root/shell до
reboot одинаково refused; причину listener/сети считать OPEN.
ZIP833791:CRC81/76manifest hashes PASS,QNX33files,13slog2,3193examined,
6wide mappings status=read. `/proc` stat fix получил FIELD-подтверждение;
inventory10failures и non-atomic metadata не скрыты.
OA_Payload dev1/ino2d7bbb74 общий у cluster_controller/vip_proxy; сами ELF
совпали с уже изученными. Это runtime-подтверждение прежнего SPI-маршрута,
не новый hide/renderer. В реально отображённой `/lib64/libopenwfd.so`
SHAa4fc94f6b44a42e0fc53db93ea570f1704de2234f18303517ac633a5d9603556
createMask0xa7cc/0xa7d4 возвращают0,bind0x9fbc/destroy0xa7dc немедленно ret.
Ограничение прежней libopenwfd_qnx.so теперь отдельно проверено на этом ELF;
RGBA-композиция и внешний DIM не исключены. Пиксели крыльев не локализованы.
Диагностика до reboot и скрытый Sys2038 после reboot — разные состояния,
не противоречие и не доказательство окончательной причины полосы.
[Хеши, проверки, уточнения и границы](docs/geely-kx11/research-2026-10-16-qnx/DUMP_324_833791_RU.md).

## 17.10.2026 — FIELD3.2.4: Connection refused до QCONN

Архив792651 проверен по CRC/20manifest hashes. Android uptime312.50/313.53с,
QNX greeting:rx32/tx0,текст nc Connection refused,root examined0. Исправленный
stat parser не достигнут; mappings/files не собраны. Первопричина отказа OPEN.
Sys2038 dimmenu в этом windows snapshot shown=false; имя слоя не равно
видимости и не устанавливает пиксельного владельца полосы.
[Источник, SHA и следующий контроль](docs/geely-kx11/research-2026-10-16-qnx/DUMP_324_792651_RU.md).

## 17.10.2026 — исправление stat и диагностика в APK3.2.4

Подписанный3.2.4 содержит uint64 stat-parser, сохранение частичного ADB stdout
и расширенные owner/battery evidence. CI39026892021,2147 Android/260 tool tests
PASS; APK/source hashes и установочные метаданные:
[протокол3.2.4](docs/releases/3.2.4/README_RU.md).
Это обновление статуса SOURCE/TEST/APK, не новое FIELD-наблюдение. Физический
QNX сбор, причина белой полосы и пропуска уведомления остаются OPEN.
Исторические записи «APK не выпущен» ниже сохраняют состояние на момент записи.

## 17.10.2026 — QNX доступна; stat-parser обрывает inventory, UI-дефекты OPEN

Дамп0f61705b без перезагрузки:812 discovered paths,13 probes,11 directory EOF;
на `/proc` inode=ffffffffffffffff отвергнут12-значным parser3.2.3.
SOURCE исправлен с отдельной uint64 identity и неизвестной all-ones identity,
без ослабления длины payload/descriptor checks. FIELD новой версии не выполнен.
В той же сессии mode1/allow, видимы окна dimmenu и Natro; readback не доказывает
скрытие белой полосы. BAS45→42 exact поступает; причина отсутствия предупреждения
не установлена без пользовательских thresholds/latch/gates. Новая диагностика
этих состояний не равна исправлению обоих UI-симптомов.17focused tests PASS.
[Подробный отчёт и SHA256](docs/geely-kx11/research-2026-10-16-qnx/FIELD_20261017_STAT_AND_UI_RU.md).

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


## 17.10.2026 — FIELD3.2.3: отказ QNX endpoint, архив8283

Первичный ZIP SHA-256`5d07631b4c4de575375092749af37da84d986c886f457a04c4955f8a806edad2`;
25entries/CRC и20manifest payload SHA/size проверены.
[Полный разбор](docs/geely-kx11/research-2026-10-16-qnx/DUMP_323_8283_RU.md).

QNX0/33: nc Connection refused до greeting,tx=0. Каталог содержит только
исходный /,examined=0; ни directory protocol, ни mappings не проверены.
qnx_bad_line вызван LF-строкой nc; это не установленная ошибка ответа qconn.
Android uptime66.69/68.29с; прошлый успешный3.2.2 —131.70/133.75с.
Готовность службы после старта остаётся гипотезой; следующий опыт — тот же
сбор после2–3минут работы с сопоставлением uptime/результата endpoint.

Семь Android firmware файлов совпали с3.2.2. Display2 содержит6HWC layers,
Sys2038 hidden, Natro DIM menu отсутствует. Полноэкранный MConfig+ overlay
имеет текущий parent plus.monjaro; имя/геометрия не определяют его пиксели.
Counter150→150 при flips2574→2642 не доказывает зависание.
Хвост HWC display3 внутренне неполон; целевая таблица display2 сохранена.
Android DLT недоступен; QNX logs и прикладные ANCS/VA/батарея отсутствуют.

FIELD полного QNX каталога/mappings BLOCKED_TRANSPORT; renderer крыльев OPEN.
Новый dump дополняет историю ниже и не опровергает два EOF mappings3.2.2.


## 17.10.2026 — сводка результатов дампа3.2.2 и статуса3.2.3

[Карта исследований](docs/RESEARCH_INDEX_RU.md) связывает требования, отчёты,
отрицательные результаты и следующие шаги. Подробный перенос сохранённого
HTML: [DUMP_322_RU.md](docs/geely-kx11/research-2026-10-16-qnx/DUMP_322_RU.md).
Источник ZIP423934bd SHA-256
`ac1bf086c34110f431acab4dd4f7382b375598b54208c8b575a770085add8f89`.
Эта запись сохраняет результаты предыдущего анализа; первичные байты в данном
аудите заново не проверены.

- Два wfd_be mappings получены до EOF:122888/148993bytes,649/785полных строк.
  Остальные четыре ограничены256KiB; screen содержит только1408stack-строк.
  Предыдущее утверждение о шести невалидных mappings относится к более ранним дампам.
- /lib64/libopenwfd.so, libuhab-qvmhost.so, libdisplay_shim_util.so и
  libbridgechip_client.so не получены в3.2.2; похожее имя/SONAME не заменяет байты.
- В конкретной libopenwfd_qnx.so mask create/bind/destroy — заглушки.
  Это не исключает RGBA-композицию, другую libopenwfd.so или внешний DIM.
- Sys2038 скрыт в двух snapshots; MainActivity dimmenu и MConfig+ overlays
  остаются видимыми. Метаданные слоёв не показывают пиксели крыльев.
- 105 DISPLAY_WARNING в сохранённом кольце не равны105новым сбоям;
  freeNativeImage768×192 не доказывает HUD renderer. display.40986 пропущен cap12.
- Прежний recovery log не даёт нового UBWC incident. Android и QDI IDs различны.
  Отсутствующий Android DLT path не исключает конфигурационный QNX /userdata/DLT.
- System ZIP не содержит прикладного журнала VA/белой полосы/ANCS/батареи.

SOURCE и CI3.2.3 опубликованы, APK передан; ссылки и факты:
[описание3.2.3](docs/releases/3.2.3/README_RU.md).
Новый полный каталог, снятие QNX quotas и чтение missing paths требуют
полевого результата. Старые записи «кандидат/CI в подготовке» ниже исторические;
сам renderer/независимое скрытие крыльев остаётся OPEN.

## 16.10.2026 — каталог всего доступного QNX, кандидат3.2.3

Требование22:39 заменяет прежние квоты QNX. Новый SOURCE выполняет обход от /
через directory-only open o:"path":0:4000, stat дескриптора и page GET type1.
Это не запуск find/shell на QNX и не чтение содержимого каждого найденного
файла. Protocol frames/доступ/разрывы остаются наблюдаемыми ограничениями;
число, глубина, общий объём/время каталога искусственно не ограничены.
Пути/очередь/trace пишутся на диск. Unknown size/type остаются unknown;
числовой e:... не трактуется как ENOTDIR без подтверждения кодировки errno.
Известные dev/inode позволяют пометить повтор каталога. При неизвестной
identity одинаковые списки — лишь возможный цикл, непройденная ветвь явно
отмечена. traversal_finished/EOF не означают атомарный снимок всей машины.

Полные sequential mappings сохраняются отдельными qnx/mappings/PID-wide.txt
до EOF; размер wire request остаётся проверенным256KiB+1. Начальный bounded
probe сохранён отдельно. Все matching процессы/slog2 без счётных/байтовых
квот. Дополнительные exact targets: /lib64/libopenwfd.so,
/lib64/libdisplay_shim_util.so, /lib64/libuhab-qvmhost.so,
/lib64/libbridgechip_client.so, /lib64/libdalconfig-sa8155_adp_star_v1.0.0.so,
/usr/bin/cluster_controller, /bin/sc_qnx_vip_proxy. Основание — реальные пути
в ZIP423934bd3.2.2; byte identity с ранее собранными библиотеками не предполагается.

Офлайн coverage см. docs/geely-kx11/research-2026-10-16-qnx/FULL_INVENTORY_RU.md.
Реальный каталог ещё не получен, безопасность/полнота конкретного server
dialect и identity проверяются по следующему дампу. FIELD крыльев OPEN.


## 16.10.2026 — FIELD3.2.1, slog2 и уточнение путей

ZIP88d3c827 (SHA256d5c726626c5e9e004e76fbeef282c4e2486700861003e7ef7775a8ae8166f0a8):
12 slog2 buffers реально получены, mode0x51b0; wfd_be включён, display.40986
пропущен по cap12.6 mappings всё ещё неполны. Видимость крыльев подтверждена
пользователем, Sys2038 скрыт.56 manifest SHA/size и CRC успешны.
screen пишет Configuration file:/lib64/graphics.conf; PanelLibrary XML также
указывает /lib64/. Собранные /lib копии не считать тождественными без проверки.
STATIC openwfd_server SHA50f52f0714d828ead04227686ea916d488c79562f313c87146ff991e1f3e086c:
ClientMgr_Init0x559d4–0x559ec добавляет1 к layer ID для pipeline ID.
Slog display.40985: pipelines15/16/17/18 связаны с ports1/2/3/4;
соответствующие QDI layers14/15/16/17. В XML слой16→display1/Z6/1920x1080.
106 warning candidates (95 layer16) не доказывают106 сбоев:0x64c44–0x64ccc
сравнивает working/commit buffer addresses и допускает повторную проверку.
Хронология кольца не восстановлена; отдельный renderer крыльев не установлен.
Новый сбор сохраняет исходный prefix при несовпадении и отдельную широкую
попытку mappings; это SOURCE-кандидат, работоспособность на QNX ещё OPEN.

## 16.10.2026 — кандидат QNX включён в APK3.2.1

Сборщик из исследования16октября собран и подписан прежним сертификатом.
CI38911412256,2144 Android-теста и252 tool tests успешны; это TEST/APK,
не FIELD. Следующий шаг — новый явный системный ZIP на стоящем KX11:
проверить mode/содержимое slog2, приоритет wfd_be и валидность mappings.
Не заменять неподтверждённую причину procfs доказанным фактом и не объявлять
владельца/скрытие крыльев установленными. Протокол:docs/releases/3.2.1/README_RU.md.

## 16.10.2026 — FIELD3.2.0 и кандидат исправления чтения

Дамп dad3c5be:22/22 QNX целей, все44 manifest payloads проходят SHA/size,
CRC корректен.6 mappings read_content_invalid; блочные SHA совпадают с
сохранёнными bytes. У двух wfd_be и cluster_controller первый разрыв на
границе137+2048=2185, offsets/counts ответов согласованы. Точная реализация
причины в procfs/qconn не доказана. SOURCE-кандидат читает с перекрытием
хвоста строки и проверкой его совпадения; валидатор сохранён, FIELD OPEN.

Slogger inventory содержит13 разрешённых объектов:12 not_regular,
wfd_be not_selected_limit. QNX headers определяют S_IFNAM0x5000; официальная
документация описывает /dev/shmem как name-special. Исходный mode в дампе
не сохранён. Кандидат принимает regular/name-special только для slog allowlist,
сохраняет исходный stat, устраняет расход file-limit отказами и приоритизирует
process-specific имена перед display. Настоящие slog2 bytes ещё не получены.
Не объявлять определённым renderer крыльев. Подробности/источники:
docs/geely-kx11/research-2026-10-16-qnx/README_RU.md.

## 14.10.2026 — FIELD дампа3.1.9 и повреждённые mappings

22/22 QNX файла,92 PID,6 mappings; все6 содержат нарушения структуры.
Целые строки указывают на screen_QC/openwfd_server_QC/display slog2 buffers;
самих логов нет. /mnt/userdata/DLT недоступен; QNX /userdata/DLT не проверен.
libdalconfig.so.1 SONAME совпадает с наблюдаемым runtime library name;
libplanedef относится к format/stride/buffer layout, не найденным крыльям.
Recovery log побайтно равен историческому, новых событий не даёт.
Gate структуры исправлен в SOURCE, причина пропусков OPEN; FIELD и
независимое скрытие крыльев не закрыты. Подробности:DUMP_319_RU.md в
docs/geely-kx11/research-2026-10-14-dim/.

## 14.10.2026 — SOURCE расширенного сбора3.1.9

Разделены exefile inventory и mappings; cap256KiB сохраняет префикс с явным
status, не обрывает оставшиеся PID. Новые allowlisted QNX targets основаны на
fresh exefile/NEEDED и исторических конфигурациях/логах, не runtime-proof путей.
DLT inventory только /mnt/userdata/DLT, canonical guards, depth2,128entries,
до4 recent logs по2MiB; logger/driver не меняются. Список слоёв Android и clocks
сохраняются отдельно; user label режима не считается vehicle feedback.
CI/APK/FIELD отражаются отдельно в docs/releases/3.1.9/; wings renderer OPEN.

## 14.10.2026 — исторический DLT route

В августовском dlt_logadapter.conf включены graphics buffers screen/display/
wfd_be/openwfd_server (SCRE/DISP/WFDB/WSER), loggerpath /dev/shmem/slogger2/.
Архивный Android init.logqnx.sh экспортирует /mnt/userdata/DLT. Текущая
доступность каталога и наличие blending log-level не подтверждены. Следующая
возможная диагностика — bounded read-only inventory, без запуска экспорта,
logger или изменения прав/маски. SHA/ограничения: OPENWFD_COMPOSITION_RU.md.

## 14.10.2026 — STATIC blending до QDI/DS

configurePipelineBlending (имя из diagnostic string) читает transparency/global
alpha, проверяет alpha pixel format и передаёт QDI_LAYER_PROPERTY_BLEND=9
через QDI_Layer_SetProperty в DS_Layer_SetProperty. Встроенный success log
содержит src_layer/dest_layerid/iTransparency, но gated log-level bit4.
Это кандидат существующего пассивного свидетельства, не полученный runtime
результат. Ни log mask, ни driver state не изменялись. Renderer крыльев OPEN.
Адреса и границы проверки: OPENWFD_COMPOSITION_RU.md.

## 14.10.2026 — уточнение границ GetDisplayCompositionInfo

STATIC: запрос требует AuthenticateClientHandle(type2) и locked driver;
при отсутствии lock возвращает0x7518. Он обходит клиентов данного OpenWFD
server, но видимость внешнего DIM не доказана. Ответ содержит descriptors
источников, клиент вызывает shmem_import. Это не готовый пассивный probe.
Никакой блокировки/подмены клиента/runtime вызова не выполнялось.
Детали: docs/geely-kx11/research-2026-10-14-dim/OPENWFD_COMPOSITION_RU.md.

## 14.10.2026 — STATIC OpenWFD composition и alpha

В свежем openwfd_server сопоставлены0x772e TRANSPARENCY_ENABLE и0x772f
GLOBAL_ALPHA по diagnostic strings и branches. GetDisplayCompositionInfo
читает эти поля, rectangles и input sources. ABI/auth/lifecycle ещё не проверены
для runtime применения; никаких запросов на автомобиль не отправлялось.
Один LA_GVM pipeline не исключает общий слой обоих крыльев с прозрачным центром
или композицию во внешнем DIM. Renderer/независимый hide остаются OPEN.
Адреса, SHA и ограничения: research-2026-10-14-dim/OPENWFD_COMPOSITION_RU.md
в docs/geely-kx11/.

## 14.10.2026 — FIELD сбора новых QNX graphics файлов

Дамп3.1.8 1c4ac026… дал11/11 QNX файлов, включая четыре недостающих ELF,
и свежий variant.cfg=KX11_HIGH. Directory/exefile подтверждены на машине;
mappings screen превысил64KiB и остановил обход после25 PID, отсутствующие
далее имена не являются отрицательным runtime-свидетельством. Новый telltale
описывает себя как OpenWFD test app; client wfdCreateDevice/DeviceCommit ведут
к user_os_utils_send_recv, server main создаёт resource manager/thread pool.
Это уточнение графического пути, не найденный флаг крыльев. [Хеши, call sites,
ограничения и дефект сбора](docs/geely-kx11/research-2026-10-14-dim/DUMP_318_RU.md).

## 14.10.2026 — SOURCE сборщика3.1.8

Старый Deep Evidence inventory подтверждает /bin/openwfd_server,
/bin/openwfd_telltale, /bin/screen, /lib/libopenwfd_qnx.so: добавлены точные GET
цели и /etc/system/config/variant.cfg, прежние6 целей сохранены. Дополнительно
GET-only /proc directory → numeric PID/exefile → mappings для выбранных graphics
процессов. Это метаданные, не чтение process memory или запуск pidin. Format
directory ported из существующего qconn_native.py; новый Java-путь нуждается
в физической проверке. При отказе нет запуска служб/изменения firewall/retry.
Новый дамп должен дать код и runtime-связь; их наличие ещё не доказывает владельца
крыльев. Документация QNX описывает exefile/mappings отдельно от ctl/as:
https://qnx.com/developers/docs/7.1/com.qnx.doc.neutrino.prog/topic/process_proc_filesystem.html

## 14.10.2026 — уточнение firmware-кандидатов

vdh-qnx-boot.img из Cruise Trace — QNX6 persist, а не доказанный boot/DIM image:
оба CRC superblock проверены, 17/17 inode достижимы, /.boot пустой, размер32MiB.
linux.config связывает vdh с hostdev /dev/disk/qnx_persist. Дополнительный
IPCP Evidence 2 содержит QNX_FILES=0 из-за Connection refused, не свидетельство
отсутствия QNX renderer. В историческом Deep Evidence variant.cfg=KX11_HIGH;
в свежем dump файла нет. Receiver/отдельный флаг крыльев остаются OPEN.
[Хеши и границы дополнительного поиска](docs/geely-kx11/research-2026-10-14-dim/FIRMWARE_SEARCH_RU.md).

## 14.10.2026 — свежие QNX-библиотеки и привязка ttyHS2

Проверены CRC/SHA/размеры13 payloads системного дампа2d6041b5… от Natro3.1.6.
Все шесть QNX-целей получены двойным чтением; три конфигурации совпали с прежними
хешами. Android sysfs теперь доказывает ttyHS2→0x890000/QUP4. Это дополняет
предыдущий отчёт13октября, где соответствие было неизвестным.

MAX96755_QC_0_UART читает variant.cfg, запускает worker, ждёт pthread_join;
worker на115200 в ser4 проверяет сериализатор, посылает выбранную init-таблицу,
закрывает порт и завершает поток. KX11_HIGH/MID выбирают dim_high_init; фактический
variant.cfg текущей машины не собран. Init не равен постоянному nav receiver.
Нельзя считать QNXser4 принимающим peer Linux ttyHS2 только по общему QUP.
Хеши, адреса функций, границы выводов и следующий поиск:
[новый разбор](docs/geely-kx11/research-2026-10-14-dim/README_RU.md).

В коде Natro3.1.7 mode3 overlay suppression меняется deny→ignore на основании
AOSP9; белая Android-полоса и штатные DIM-крылья остаются разными задачами.
Причина завершения DimMenu в новом журнале не доказана; аппаратные gates OPEN.

## 13.10.2026 — сбор следующего доказательства в Natro (SOURCE)

В системный сборщик добавлен прежний путь ADB shell→toybox nc→198.18.34.2:8000
и ограниченный qconn file GET. Цели: три /lib panel-библиотеки MAX96755/DP_COMMON,
qcdisplaycfg.xml, startup.sh и linux.config. Протокол проверен локальным replay,
работа этого нового Android-клиента на машине ещё не подтверждена. Сбой QNX
не превращается в утверждение отсутствия файла. Двойное чтение и stat не являются
удалённым криптографическим подтверждением; SHA считается локально.
Новая нижняя полоса bottomFadeEnabled касается renderer Natro, не OEM «крыльев».

## 13.10.2026 — уточнение QNX DIM transport

Активный LA_GVM port3→QDI1/layer16/Z6 DIM+HUD→MAX96755_QC_0_UART.
Библиотека перечислена в QNX inventory, байтов в проверенных архивах нет.
QUP4 passthrough0x890000 подтверждён linux.config; ttyHS2→QUP4 не доказано.
Нельзя отождествлять Android ttyHS2, QNX ser2/ser4 и QDI display IDs.
[Отчёт и хеши](docs/geely-kx11/research-2026-10-13-dim/QNX_PANEL_ROUTE_RU.md).
Добавлен пропущенный QNX graphics report12октября: архивная консолидация теперь
32 отчёта/9 архивов; ниже сохранено описание первоначальной31/8 публикации.

## Индекс исследований12–13.10.2026

[Карта найденных отчётов, происхождения и актуальных уточнений](docs/geely-kx11/research-2026-10-12-13-archive/README_RU.md).
В базу включён31 отчёт из8 архивов: update/Virbox,4 APK, меню/ключи/параметры,
Kanzi, климат/сброс, звук/сиденья, голос, AdaptAPI, сравнение установленного
июльского снимка с update, DIM-протокол/логи/ресурсы/принимающие кандидаты.
Это результаты статического исследования, не набор разрешённых автомобильных
команд. Первичные архивы и границы публикации перечислены в манифесте.
Актуальный приоритет: определить физический peer ttyHS2 и найти его образ;
Android driver и отдельный SPI MCU-диспетчер не являются найденным renderer DIM.

## 13.10.2026 — получен реальный dim_dtc и уточнён кандидат MCU

Новый дамп Natro3.1.4:7/9 целей, su_0, CRC/SHA всех7 PASS. dim_dtc.ko SHA256
3838e73f690c7c0c216f1a5f3e8a5757a0096d8bd954140d88fdad9ffc112796;
ELF AArch64 ET_REL с DWARF. Прослежен ttydim.start_tx→очередь→write ttyHS2.
В этом TX-пути нет разбора навигационных opcode14/8. Сервис DIM и libuart.so
побайтово совпали с предыдущим системным экспортом. Наличие драйвера теперь
подтверждено, прежний пункт о необходимости его получения ниже устарел в этой части.

MPC5746C A: .text127840байт и .rodata50631байт полностью совпали с ELF
04f1ab0f659e147b715de6cbdbdd4edcaf738621b8eb78246df1637a88c0d832.
По VLE разобраны receive_command→spi_transaction и spi_task_fn→process_command.
Диспетчер читает первый байт SPI-буфера и допускает0x81…0x9f, а не трактует
кадр79 6C как навигационный запрос. Это исключает прямое отождествление данного
диспетчера с UART-получателем; отсутствие другого моста/обработчика не доказано.
Для B есть отличия, поэтому адреса и выводы A нельзя переносить без проверки.
Полный receiver/renderer DIM, его физическая аппаратная цель и отключение только
«крыльев» остаются OPEN. Никаких команд автомобилю или изменений прошивки.
Подробности и хэши: docs/geely-kx11/research-2026-10-13-dim/.

Голубой край карты в Natro имеет отдельный программный источник:
InstrumentClusterView.drawMapVignette рисует backgroundBottomColor снизу даже
при transparentBackground=true; fadeEdges default=true не имеет отдельного UI.
Это не основание связывать эффект с ECU или считать патч «крыльев» найденным.

## 13.10.2026 — Android9 ICU и проверка владельца дисплея

Фото IMG_8777…8783, Natro3.1.3,17:28:08 МСК: PatternSyntaxException в
InstrumentDisplayOwner.<clinit>, TOP содержит неэкранированную закрывающую `}`.
Это подтверждённая причина ExceptionInInitializerError, не отказ DIM/Binder.
Исправление экранирует литерал; exact Activity/display и независимые gates
сохранены. JVM Pattern и Android ICU различаются; JVM-only тест недостаточен.
Кнопка системного дампа предназначена для отдельного read-only сбора DIM/UART
и SHA-256 текущей кастомной прошивки. Наличие dim_dtc.ko и получение файлов
этим новым путём ещё требуют запуска на KX11; полный receiver не объявлен найденным.

## 10.10.2026 — полевая приёмка HUD/LCA GUIDE

Пользователь после перезагрузки на Natro3.1.2 подтвердил, что скрытие машинки
работает. Архив1791637719628 до reboot: install GUIDE exit0, hash/metadata/context
readback PASS; следующий1791638539760 содержит новый kernel uptime≈86с.
Это приёмка данного режима на этой магнитоле, не всех режимов/прошивок.
Новые vehicle IDs/setters не добавлялись; обязательность reboot сохраняется.


## 10.10.2026 17:08 МСК — повтор mode3→1 после перезапуска DIM

Архив1791639765764,3.1.2,eb7-37d6: killed891.489с/start892.095с
com.ecarx.dimmenu; SDK/Global1 и AppOp allow892.898с, панель display2 готова.
Первый callback tab5 на20.051с, center0 не является наблюдением: соответствующего
callback не было. Причина завершения процесса неизвестна. Bundled AdaptAPI:
MENU_TAB_MENU_CLOSE=5, NAVIGATION=2, CENTER_STATE_EXIT=0; закрытое меню не
подменяет независимое подтверждение control center. SHA SDK остаётся
33d0c62851e834dbf443f969627973dbc6e00eec3dd1e8fb6fc9dfe5af78e886.

SOURCE: при подтверждённом3→1 обновляется только собственная подписка по прежнему
пути unregister/register/notifyIHUReady; последнее — существующее уведомление
готовности, НЕ read-only getter. Общий root не отключается/не пересоздаётся.
Один refresh на переход, не на каждый polling tick. Старые callbacks отбрасываются,
приоритетные gates не ослабляются. Read-only owner probe теперь независим от idle.
Это исправление восстановления подписки, не доказанное скрытие физической полосы.
Если свежие tab2/center0 не придут, запись режима остаётся запрещена.

## 10.10.2026 — DIM ownership и отказ подготовки HUD/LCA

Архив1791631703384/3.1.1: inspect GUIDE,268424bytes; root/metadata0:0:644/
context vendor_file прошли. Apply завершён exit1 на prepare_original_block,
до remount/target_install. Причина stderr не сохранена старой командой.
Кандидат3.1.2 собирает частный файл prefix+32bytes+suffix без conv=notrunc,
с прежними offsets/allowlist SHA, размером, backup/rollback и отдельным reboot.
Неизвестная прошивка по-прежнему запрещена; аппаратный результат OPEN.

Локальный javap bundled ecarx-adaptapi.jar (SHA-256
33d0c62851e834dbf443f969627973dbc6e00eec3dd1e8fb6fc9dfe5af78e886): DimInteraction.create возвращает
NEW DIMInteractionImpl; его конструктор создаёт NEW DimMenuInteraction;
последний регистрирует mReceiver на MASTER_CLEAR_NOTIFICATION. getDimMenuInteraction
возвращает поле, disconnect DIMInteractionImpl пуст. Следовательно нельзя
создавать AdaptAPI root при каждом5с readNaviMode. Все три Natro DIM factory
пути сведены к process owner с application context; callback unregister
не отключает общий owner, ошибки чтения не создают новый. Это подтверждённый
источник утечки по коду SDK, но состав всех1000 полевых receivers не снят.
Числовые vehicle IDs/режимы и право перехвата экрана не меняются.

## 09.10.2026 — ограниченное восстановление TSR и отрицательная приёмка HUD

Архивы1791550067441/1791553360565: OEM TSR0 был подтверждён, пользователь затем
наблюдал возврат знака. В3.1.0 после однократного readback нет наблюдения за поздним
сбросом до ignition. Кандидат3.1.1 периодически читает прежний getPA_Asy_TSR;
CB_ASY_TSR(0) только при доступном1, с30с ограничением повторных записей.
Идентификаторы, зоны, значения, класслоадер и availability gates не меняются.

Архив1791552844775: inspect GUIDE/exit0 и последующий apply GUIDE/exit1.
Установленный hash/block уже известен как GUIDE; отсутствие эффекта на HUD нельзя
исправлять повторной слепой заменой, ослаблением метаданных или неизвестным setter.
Причина install exit1 остаётся OPEN до поэтапного журнала; SOURCE logging не равно
физическому скрытию машинки. Исходные пользовательские архивы приватны.

## 08.10.2026 — отрицательная приёмка 3.0.9

Экспорт1791434322172:3.0.9/208021342, текущий процесс485c-223e7.
IntellGuide apply=IOException, новый уточнённый operation_stage скрыт как <hidden>;
полный этап уже вытеснен из основного хвоста. Это не доказательство конкретного
UID/PTY/root/remount отказа. Нельзя ослаблять UID/exit/allowlist/backup/rollback.
07:35:51–07:36:24:30 delivery submitted, без attach/pre_draw для этой серии.
07:34:12 другой показ через phone_notifications_icon имел attach/pre_draw;
поэтому общий запрет WindowManager/сломанная любая иконка не установлен.
Кандидат3.1.0 обновляет выбранное окно после полей вне общего debounce;
проверка SprutHub на машине остаётся обязательной. ANCS по поручению не меняется.
Повтор полосы в сохранённом текущем хвосте не установлен: mode3/readback deny.
Старые Bluetooth133, media timeout и Binder registerListener stall относятся3.0.8.
Новых vehicle IDs, команд автомобильным системам или изменения приоритетов нет.

## 07.10.2026 — повтор полосы 3.0.8 и кандидат 3.0.9

В новом журнале 19:27:49 process_killed com.ecarx.dimmenu, затем NaviMode3→1;
Natro подтвердил AppOp allow при включённом скрытии. Причина process_killed
не собрана; близость VA не доказывает причинность. Существующий recovery требует
владельца display2 из Accessibility, но API28 путь Natro публикует только display0.
Кандидат читает `am stack list` вне MAIN, принимает только точный видимый
InstrumentPanelActivity на целевом display и отклоняет чужой/неизвестный/смешанный
ответ. Формат сверён с AOSP android-9.0.0_r1 ActivityManager.StackInfo.toString.
Независимые DIM navigation-tab/control-center gates сохранены; отсутствие
callbacks не превращается в разрешение записи. Их состояние теперь логируется.
Это SOURCE-коррекция проверки владельца, не аппаратная приёмка полосы.
Коды режима/SDK setters, AppOp и firmware patch allowlist не менялись.

В bundled ecarx-adaptapi.jar registerDimMenuInteractionCallback вызывает
DIMProtocolManager.registerCallback и отбрасывает boolean-результат. Само
возвращение public void и getNaviMode не доказывают живую callback-подписку.
Причина отсутствия callback в полевом журнале остаётся открытой; приватные поля
SDK и недоказанные команды для её восстановления не используются.



## 06.10.2026 — подтверждённые ошибки Natro 3.0.6 и кандидат 3.0.7

Источники: debug(20261006-054503), SHA256
`47fc8fc6afaf6878440ad32ee35f6dc5120e470f891bd00dfacc62d0f98019fd`;
diagnostics-1791264903929.zip, SHA256
`3bf1f876c31e2e3999d4280206cdd58b93ea0ca5c7cc1192568b0d229d9e5b1a`;
фото IMG_8735, SHA256
`990bfb429939eaa6330a0afc21604ece77e80ce0e690d17c42fc9dc1ed20db9f`.
Сырые пользовательские данные в публичный Git не включены.

OBSERVED: session da3-33b0, HUD/LCA inspect в 08:33:40 и 08:34:10–12 падает
после connect до shell_result с BufferOverflowException. STATIC: adblib1.3
AdbProtocol.generateOpen выделяет dest.length()+1, затем пишет UTF-8 байты.
Русские сообщения HudLcaPatch воспроизводят переполнение. Причина локальная,
не несовместимость SHA модуля; фактическая установка и изменение картинки отсутствуют.

OBSERVED: свежий main_unresponsive в uptime28655; stack MAIN —
HwgpsIntegration.DrStateSubscription.requestSnapshot → sendBroadcast → Binder.
Восстановление спустя3356мс. Кандидат переносит этот вызов с MAIN; не делает
новых предположений о причинах задержки системного ActivityManager.

OBSERVED: hide=true, SDK/Global=1, readback=allow одновременно с ready Android
окном display2. Это подтверждает незадействованный mode3, не пиксельное владение.
Кандидат не расширяет deny на mode1. Ограниченный возврат mode3 допускается
только при собственном foreground, готовом окне и наблюдённых штатных callback
onTabChanged=STOCK_NAVIGATION_TAB(2), onControlCenterStateChanged=0. Эти значения
взяты из существующего DimMenuPanelConfig/ConflictPolicy, новые IDs не вводятся.
Неизвестный callback/другой foreground не даёт разрешения на возврат.

STATIC: прежний ButtonRouteRestorer принимал любой NATRO_MEDIA_ROUTE за успех
всего batch, даже если присутствовал NATRO_BUTTON_ERROR=VA. Кандидат проверяет
каждый маршрут. Свежий журнал подтверждает обработку VA200231 и готовый reader;
не подтверждает подавление штатного VA или успешное исполнение каждого эффекта.
Старые iterator/InterruptedIOException не являются доказанной гонкой коллекции.
Физические гейты VA, полосы, «машинки» и HUD/LCA остаются OPEN.


## 04.10.2026 — восстановление подписки DIM и граница вывода о VA

SOURCE: опциональный DimMenuVendorBridge ранее выполнял reflection/Binder на MAIN,
после успешного подключения не проверял отказ чтения и принимал поздние callbacks
по одному флагу started. Эти программные пути заменены отдельной последовательной
очередью, read-only getNaviMode через 15 с, backoff и поколениями владельца.
Proxy реализует equals/hashCode/toString для SDK Set/Map. Снятие регистрации
адресовано конкретному callback; общий AdaptAPI не отключается. Новых IDs, зон,
режимов, повторов нажатий или безусловного запрета OEM-наложений нет.
LOCAL: четыре Android/Robolectric-теста проверяют очередь, приём руля во время
ожидания, начальные/поздние события, переподключение после ошибки чтения и cleanup
при частичной регистрации. Если SDK скрывает ошибку и отдаёт закэшированное число,
эта проверка не доказывает свежесть. Зависший vendor-вызов остаётся отдельным
аппаратным случаем. Общая причина FIELD-002/003 по-прежнему не доказана.

Уточнение времён в прежнем журнале b8e7c953…: 09:56:28.664 — отправка Sprut update,
09:56:28.739 — ответ, 74 мс. Между ними нет сведений о физическом исполнении
конкретного назначения VA. Условие deny только при NaviMode=3 не изменялось.

HUD/LCA теперь сохраняет этап и код отказа в DiagnosticJournal без raw shell output
и команд. Exit 40 — неизвестный SHA/блок; 41 — SDK/ABI; 45 — отсутствующий модуль;
46 — symlink; 47 — чтение; 48 — утилита/ошибка чтения; 49 — размер. Перед connected
возможен отказ ADB/RSA/тайм-аут. Эти метки не являются новым наблюдением на KX11.

## 04.10.2026 — повтор VA/белой полосы и диагностика проверки HUD/LCA

OBSERVED, установленная Natro 3.0.2, QUALCOMM KX11 Android 9: журнал из
status-widget-debug 4.zip, SHA-256 распакованного текста
`b8e7c95357d0cb01f251fbb5606bced09273c0b877f2d5b8598d59f7b12f9c78`.
В 09:56:07.504 зарегистрирован session_destroyed com.ecarx.dimmenu;
в 09:56:08.503 — NaviMode=1, denied=false при видимом Android-окне Natro.
В 09:56:27–32 вход VA и dispatch продолжаются; после dispatch 09:56:28.585
также есть ответ Sprut update 09:56:28.664. Поэтому полный отказ входного VA
или всех downstream-действий по этому журналу не доказан. session_destroyed
не равен доказанному падению/перезапуску процесса DIM. Связь физических симптомов
подтверждена пользователем, общая причина остаётся OPEN; правило deny только для
подтверждённого NaviMode=3 не расширялось. Сырые журналы не публикуются.

SOURCE HUD/LCA: read-only проверка сообщает конкретный отказ отсутствующего,
нечитаемого, ссылочного, неподходящего по SDK/ABI/размеру или SHA модуля. После
полного чтения выдаётся однозначный маркер известного режима; UI разрешает запись
только после него, а install повторяет проверку. SHA/32-байтные блоки четырёх
режимов совпадают с прежним исходником побайтно. Отказные shell-сценарии проверены
на изолированных временных файлах; аппаратного запуска/нового подтверждения эффекта
нет. FIELD-005, HUD_PROFILE/CLUSTER_WINGS остаются OPEN.

## 03.10.2026 — mSaver 2.8.1 и новый пассажирский HOME Natro

STATIC: APK dd.monjaro.screensaver 2.8.1, SHA-256 `fce708590d1f24ae61919609ef960fcc9a739232b3d032be9354463edaa67787`.
BootCompletedReceiver проверяет auto_start_on_boot (default false), события
BOOT_COMPLETED/QUICKBOOT_POWERON, NEW_TASK и setLaunchDisplayId через reflection;
порядок поиска [3, 0], затем возможен обычный startActivity при отказе. Подпись UI
связывает дисплей 3 с пассажирским экраном дорестайлового Monjaro. Это статическое
доказательство маршрута, не проверка окна на машине и не универсальная нумерация
всех прошивок. Сам APK и декомпилированный код не публикуются.

Natro использует собственный существующий renderer HOME, отдельный task/profile
и только display 3; fallback на основной экран не перенесён. Локальный JVM
проверяет параметры запуска и отсутствие fallback, аппаратный gate открыт.
[Описание](docs/PASSENGER_LAUNCHER_2026_10_03_RU.md).

## 03.10.2026 — пассажирская панель MonjaroPanel 3.2.1

STATIC: приложенный APK выбирает display 3 на устройстве (0 только в ветке
эмулятора), создаёт display/window context и ждёт подключения дисплея.
Пассажирская геометрия: правый край x=width-panelWidth, без водительского
отрицательного inset. Это свойства референса, не runtime-подтверждение Natro
на конкретной прошивке. Хеши, методы, реализация и аппаратный gate:
[пассажирская панель](docs/PASSENGER_PANEL_2026_10_03_RU.md).


## 03.10.2026 — различать обновление APK и холодный старт кнопок

В журнале 3.0.1 после MY_PACKAGE_REPLACED до холодного старта нет зарегистрированных
code-событий активных MEDIA/vehicle-buttons; пользователь подтвердил отказ кнопок.
После холодного старта активный vehicle-buttons получает крутилку/VA, хотя пассивный
steering-input по-прежнему показывает нулевой счётчик. Не считать пассивный счётчик
доказательством отсутствия событий во всех каналах. Запись маршрута/запрос перезапуска
XSF сами по себе не подтверждают физическую работу. Подробности и пределы проверки:
docs/BUTTON_UPDATE_RECOVERY_2026_10_03_RU.md. Причина на стороне источника не установлена.

## 03.10.2026 — подтверждение HUD/LCA пользователем и граница backup

Пользователь сообщил, что приложенным hud_lca_mode_patch.sh уже скрывал машинку
на своём автомобиле. Статус: user-reported physical effect на его машине; выбранный
вариант и точная прошивка в этом сообщении не уточнялись. Не считать универсальным
подтверждением всех вариантов/прошивок. Будущий перенос сохраняет механику патча.
Контракт полной копии: docs/backup/FULL_BACKUP_CONTRACT_RU.md. Оригиналы внешних
патчей учитываются отдельно; обычный импорт не применяет патчи к автомобилю.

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

## 03.10.2026 — карта и HUD/AR-переключатели mHUD7.1

STATIC: mHUD7.1 SHA256 `2b078d599c426bde333c5b17536d6c6f6440aaebd9f637ab7de8dc989402d71e`
и предоставленный Navigator30.3.0 SHA256
`753360b6d043a011d4c9767034a5edebc051e9239127dd83d0e1d5f482a7482a`
разобраны по целевым DEX-цепочкам. Карта передаётся JPEG60 с интервалом>=150мс,
MapWindow ограничен8fps, первый screenshot задержан800мс. Проверки белого содержимого
в изученном пути нет. Natro использует прямую Surface; локальный replay подтвердил
разрешение известного белого кадра по800мс deadline, но не причину белого буфера на GPU.

Класс s3 управляет `hud_projection_enabled`: базовый AdaptAPI0x20110100,
`CB_VF_HUD_ActvReq`, manager32922. Класс t3 управляет `hud_show_ar_cars`:
AdaptAPI0x27020200, `CB_VF_HUD_ARActvReq`, manager32928; в mHUD показывать=true
преобразуется в0, скрывать — в1. Это факт байткода референса, не универсальное
значение для всех прошивок. Ключи Settings дополнительно пишутся во все три
namespace; API вызываются с несколькими зонами и найденными по имени полями.
Каталог manager_ids:974/975 подтверждает объявления методов, не их физический эффект.

Сохранённый `hud_lca_standalone.sh` прочитан полностью: он меняет32 байта vendor-модуля
по offset124248 для подмены IntellDrv(1) на Simple(3)/Guide(0)/AR(2), с точным whitelist
SHA. Такой патч в HUD/AR-переключателях mHUD не используется. Нельзя отождествлять
AR-машинки HUD, штатную машинку/крылья DIM и изменение HUD/LCA-режима. Старый результат
HUD_AR_ENGINE=notavailable не отменяется новым STATIC-источником.

Полные хэши, методы, replay, сравнение и предложение:
[разбор03.10.2026](docs/MHUD_7_1_MAP_AND_CONTROLS_AUDIT_RU.md).
GATE-107, HUD_PROFILE и CLUSTER_WINGS остаются OPEN. На автомобиль ничего не отправлялось;
исполняемый код не менялся, APK не собирался.

## 03.10.2026 — обновление селектора и отрицательная приёмка кнопок

Upstream monjaro-selector1.1.0: commit b91c2d0b1d49ec717b6ff93a364f80010c6549b6,
исходный переносNatro:2c6c8c010aae6a7eb47c886db4dbd7d76132e959. Автор отдельно
обрабатывает UNKNOWN255 при переходе режима и хранит pending target. В Natro
адаптируется выбор следующей цели; автомобильные записи остаются через существующий
CarIntegration с подтверждением, без второго SDK-владельца и автоматических повторов.
Новые IDs/zones не вводятся. Граница свежести750мс сохраняется для ожидающих действий.

Полный отказ кнопок3.0.1 сообщён пользователем, лог3.0.1 ожидается. Присланный журнал
3.0.0 показывает возраст MEDIA до47312мс до receive при queue0–10мс после receive.
Системные session_send и последующие состояния плеера не идентифицируют источник
задержки до приёмника; ответственность XSF/Android/Natro/MConfig не установлена.
Физическая работоспособность кнопок и нового селектора — OPEN/отрицательная приёмка.


## 16.09.2026 — дополнительный native-вариант VA и кандидат исправлений

Повторно получен ранее предоставленный KX11-HU-Route-20260810-070911-29994-1234567.zip;
член packages/ecarx.xsf.inputservice/XSFInputService.apk имеет SHA256
`c4e380408d952298370ce8f9df177e902233c2a24825f15a02c1dbf371fccc14`, DEX SHA256
`1fe7c6ea33b89881247d9930d454ab015a76dbd8a3000b0a05220ce74b534cfd`.
В ECarXRVoiceAssistAction getKeyCode/code_off0x3ab4e4 возвращает200231;
onKeyDown0x3ab4fc отправляет vr_pressed; onKeyUp0x3ab558 — vr_released;
onShortClick0x3ab634 и onLongPressTriggered0x3ab5b0 —
ecarx.intent.action.ECARX_KEY_RVOICEASSIST_EVENT с типом0/1. Все три литерала
вызваны только этими четырьмя методами в проверенном DEX. KeyPolicyImpl.registerActions
0x3accd4 создаёт ECarXRVoiceAssistAction. Строк handle_voice_action/ask_alice нет.
Это STATIC-доказательство варианта прошивки, объясняющего Missing VA routes;
оно не доказывает совпадение нынешнего системного APK с августовским дампом.

В кандидате3.0.1 новый вариант допущен только при проверке хэша системного APK,
класса-владельца и полного набора DOWN/UP/short-long. Используются обратимые
равнодлинные vr→nr и RVOICEASSIST→NVOICEASSIST, без изменения кода кнопки, зон,
автомобильных функций и общего input service. Старый VDEX восстанавливается при
ошибке записи; неизвестная прошивка отклоняется с её SHA. Предыдущие две VA-пары
из MConfig+46.1 остаются: APK MConfig SHA256
`a1f2f1d486422afd65a47ba06201ed0a87a8dd4f7b9052db860765a5e3fb35e0` содержит
ровно прежние sed-подстановки. Недостающий новый вариант не приписывается MConfig.

Также кандидат применяет readDimMode/getNaviMode существующего AdaptAPI с Global
fallback непосредственно перед AppOp, без записи новых DIM значений. Ограниченная
защита показа карт не зависит от тайлов и имеет800мс fallback. Кнопочные состояния
сохраняются отдельной commit-очередью; свежесть селектора проверяется до эффекта.
Исходники/локальные replay — IMPLEMENTED, аппаратные эффекты VA/полосы/карт — OPEN.

## 16.09.2026, вечер — повторные симптомы на Natro 3.0.0

Источник: `status-widget-debug(20260916-183931).txt`, SHA-256
`4918ba13b240b4553cf523786b8a5f55c79229ddc79a3730d7521b95b8fd42ed`;
4476 строк, QUALCOMM KX11, Android 9. Ревизия сопоставления исходников
`39d4893d258a4808ff7e54f83c424351121c41e2`. Физические симптомы сообщены
пользователем; установленный Navigator и прошивка не идентифицируются по хэшу.

OBSERVED: строка 3246, 21:20:57.721 — белый непрозрачный образец cluster Surface
при alpha=1, white_permille=1000, luma255..255; единственный образец не задаёт
длительность вспышки. В строках 3241/3245 и 3861/3878 раскрытие карты сопровождается
texture timestamp около18–20с; считать его возрастом буфера относительно uptime
нельзя без подтверждения временной базы производителя. JVM replay текущих callback
HUD/cluster допускает раскрытие старого буфера после отправки lease, но это не
доказывает тот же порядок на GPU. Причина белого буфера не локализована до компонента
GPU/MapKit; NAV-019 запрещает возвращать обязательную готовность тайлов/PixelCopy.
Семантика timestamp: [Android SurfaceTexture](https://developer.android.com/reference/android/graphics/SurfaceTexture#getTimestamp()).

OBSERVED: строки 3601–3825 — main BLOCKED в QueuedWork, queued-work-looper в
FileDescriptor.sync при SharedPreferencesImpl.writeToFile, stall7510мс. Во время
эпизода Natro принимает DM DOWN/UP и пишет dispatch (effect=unobserved). Replay
submit + DriveSelectorController.request подтверждает, что переданная на MAIN
команда селектора исполняется после такой задержки без повторной проверки750мс.
Это не доказательство момента физической смены режима и не конфликт с MConfig.

OBSERVED: строки 3324 и 4117 — white_bar NaviMode=1, denied=false, confirmed=true.
Это собственная запись Natro `appops ... allow`; флаг скрытия и действительное
подавление различаются. Уведомление NaviMode не называет инициатора изменения.
Изолированно воспроизведены starvation debounce1500мс, stale allow при смене режима
в очереди shell и отсутствие восстановления после внешнего сброса AppOp без
уведомления режима. Последние два механизма не доказаны как конкретная причина
физического эпизода пользователя. Не вводить безусловный deny во всех режимах
и не приравнивать visible=true Android-окна к владению физическими пикселями DIM.

NEGATIVE: строка1192, 20:53:22.594 — запрос отключения штатного VA завершился
`applied=false`, `IllegalArgumentException: Missing VA routes`. Результат относится
к данной попытке и найденным маршрутам; не доказывает абсолютную невозможность VA.
GATE-107/112 и физическая приёмка CLUSTER-028 открыты. Изменения приложения и новый
APK на этом этапе не выполнялись; подробности нового требования — в реестре.

## 16.09.2026 — исходные команды селектора и сервисный режим

В DezzK/monjaro-selector v1.0.0 (commit 2c6c8c010aae6a7eb47c886db4dbd7d76132e959)
KnobReceiver принимает SHOW и PREV/NEXT_1/2/3: цифра — число шагов по активному
списку, итоговый режим задаётся один раз. ISSHOWING — обратное уведомление о видимости.
На Android 14+ whitelist внешнего приложения не содержит ru.natro.statuswidget;
готовые действия Natro поэтому направляются в собственный контроллер, не подменяют отправителя.
Контроллер использует существующий CarIntegration vehicle.drive_mode SET и runtime-каталог,
без новых CAN/PA значений. SHOW не пишет в автомобиль, неизвестное состояние не заменяется
предположением. Физическая приёмка смены режимов и оформления GATE-104/105 открыта.

Сервисный режим DezzK/stealth 47ca7f6cc02f3edac5a3f4c220852b390f156b82 относится
к PackageManager Android: disable-user/enable, не сервисному диагностическому режиму ECU.
Перенос в Natro не доказывает доставку NEW_OUTGOING_CALL штатной звонилкой KX11.
OEM force-stop остаётся риском возврата по PIN. См. docs/SERVICE_MODE_PORT_RU.md,
GATE-106 открыт; на автомобиле команды при разработке не выполнялись.

## Вечер 14.09.2026 — отрицательная проверка хвостиков и музыки 2.9.4

В status-widget-debug(3).txt подтверждены два разных наблюдения: main Natro в записи
DiagnosticJournal (18:00:00.996; восстановление через 4698 мс) и шесть системных KeyEvent NEXT
с возрастающими eventTime ages вплоть до 88129 мс. Последние пришли уже после восстановления;
их нельзя автоматически приписать этому stall или объявить доказанным overflow MConfig.
Плеер меняет state/metadata вскоре после системного DOWN, но звукового ACK нет.
Все обычные записи DiagnosticJournal вынесены на bounded writer, отделённый от producer lock;
новый journal разделяет исходные pid/tid, известные стадии Android 9 и возраст KeyEvent.
deviceId=-1 является допустимым виртуальным устройством и отличается от отсутствующего поля.
Схема MConfig/Android и системные разрешения не менялись.

Для штатной traffic-light капсулы установлен вырожденный боковой leg: радиус равен половине
высоты, поэтому после ограничения базовых точек остаётся 0–1 пиксель. Новый выбор исключает
такие стороны, не перерисовывая знак. Обновление shadow bounds в 2.9.4 этого не исправляло.
Полная аппаратная приёмка, включая другие исчезновения хвостика, остаётся открытой.
Источник, хэши и разграничение доказательств: [вечерний разбор](docs/FIELD_AUDIT_2026_09_14_EVENING_RU.md).

## Результат после пары 2.8.9 — карты не восстановлены

13.09.2026 пользователь отклонил 2.8.9: на HUD и приборке карта не работает;
раньше она отображалась с белым засветом. Исправление запрещённого readback
внутри TextureView.draw не оказалось достаточным. Точный последний работающий
номер пользователь в этом сообщении не назвал; до 2.8.8 есть сообщения о
видимой карте с засветом, начиная с 2.8.8 — о полном отсутствии карт.
MapLoadedListener означает однократную полную загрузку всех видимых тайлов,
а не обязательное событие первого доступного кадра; обязательное ожидание
этого события способно оставлять готовые частичные карты скрытыми бессрочно.
Источник: https://yandex.com/maps-api/docs/mapkit/com/yandex/mapkit/map/MapLoadedListener.html.
Отсутствие callback в данном новом запуске не доказано журналом; технический
дефект зависимости и отрицательная приёмка пользователя фиксируются отдельно.
GATE-082 провален для 2.8.9. Восстановление 2.9.0 (NAV-019/GATE-087) снимает
скрытие по update текущей surface без ACK/readback; resize сохраняет кадр,
MapLoadedListener — необязательная диагностика. Возможен прежний белый кадр,
отсутствие свечения не объявляется исправленным. Пара 2.9.0 собрана из 15dd691 и проверена по APK/DEX; release CI
34756328599 успешен (1881+114 тестов). Физический результат новой версии пока не получен. Все последующие старые выводы о first-frame gate — история.


Постоянная база проекта по REL-016. Связанные материалы:
[единый реестр требований](PROJECT_REQUIREMENTS_RU.md),
[каталоги и локальный поиск](docs/geely-kx11/README.md),
[расширенная очередь вопросов](docs/geely-kx11/open_questions.json),
[матрица покрытия систем](docs/geely-kx11/research-2026-09-05/COVERAGE_RU.md).

Публичная редакция следует REL-008: полные чужие декомпиляты и дизассемблирования
не опубликованы. Ссылки ниже на внутренние файлы относятся к структуре комплекта;
исключённые файлы и их исходные хэши перечислены в
[манифесте публикации](docs/geely-kx11/PUBLICATION_MANIFEST.json).


Версия 1.8 • дополнение 11 сентября 2026 года • автомобиль и прошивка из переданных пользователем материалов. Исходные разделы и публичный ZIP 1.0 сохраняют результаты 4 сентября, редакция 1.2 — расширенный разбор 5 сентября.
Аппаратные замечания после Natro 2.8.4/2.8.5 и соответствующие изменения подписанных 2.8.6/2.8.7 актуализированы ниже; это не означает аппаратную приёмку до отдельного измерения на KX11.

Назначение: постоянная инструкция для дальнейшей разработки Natro и разбора неизвестных функций автомобиля. Документ объединяет схемы интерфейсов, подтверждённые наблюдения, реальные вызовы приложений, отрицательные результаты опытов и задачи, которые остаются открытыми. Это не эксплуатационная инструкция водителя и не исполнитель команд.


## Дополнение 13.09.2026: полный map-журнал и чтение TextureView

Map-архив 131720 подтвердил точные хеши выданных APK и успешный attach обеих
карт после mapfix. Все 19 диагностических чтений успешны; транспорт сборщика
1.0.0 проверен на KX11. Прежняя ошибка listener встречается 60 раз до установки,
после установки в журнале её нет. Окна и GlLayer видимы по Android, но наличие
карты этим не доказано. ACK и результаты пикселей старая версия не записывала.

В фактическом Natro DEX оба onSurfaceTextureUpdated вызывают getBitmap; в Android 9
callback исполняется из TextureView.draw, а readback внутри рисования запрещён API.
Проверка вынесена из рисования, старые задачи отменяются при смене Surface;
ACK текущей сессии/generation, три квалифицированных кадра и пиксельные пороги
сохранены. Добавлены ограниченные состояния producer/ACK/readback в журнал.
17 локальных проверок прошли; устранение всей аппаратной причины ещё не доказано.
GATE-082 открыт, нового APK нет. [Источники, проверка и границы](docs/map-startup-2026-09-13/MAP_CHECK_131720_RU.md).

## Дополнение 13.09.2026: второй захват поездок и сохраняющийся отказ карт

Архив 121730 от сборщика 1.0.1 физически подтвердил раздельный транспорт: все
40 PCAP-сообщений целые, IPv4/UDP checksums и FILES.json совпали, ремонта нет.
Фото IMG_8379/8380: Trip 2 — 4,9 км / 00:39 / 19,9 / 8; Trip 1 — 7439,7 км /
19:01 / 10,6 / 24. PA33749=104684…104731 секунд, PA33751=3278504. Прямое
соответствие строкам отсутствует; между снимками Trip 1 рост PA на 364 с близок
росту штатного времени на 6 мин. Общий счётчик с базой сброса остаётся допустимой
гипотезой; потребитель, единицы и база не установлены. Фото не являются основанием
для калибровки смещения. GATE-086 открыт. [Проверка и границы](docs/geely-kx11/research-2026-09-13-trip2/SCREEN_RESULTS_121730_RU.md).

Пользователь также сообщил, что после установки Navigator mapfix обе карты
по-прежнему не запускаются. Статически исправленная сигнатура listener не закрыла
аппаратный GATE-082. В trip-архиве нет Android-диагностики; подготовлен отдельный
Mac-сборщик журналов и состояния приложений. Следующий runtime-этап отказа пока
не установлен. [Продолжение](docs/map-startup-2026-09-13/POST_MAPFIX_FAILURE_RU.md).

## Дополнение 13.09.2026: получены оба штатных экрана и 40 текущих сообщений

[Новый архив и IMG_8377/8378](docs/geely-kx11/research-2026-09-13-trip2/SCREEN_RESULTS_RU.md)
дают независимое отрицательное сопоставление PA33749/33751 со штатной строкой.
Все 40 пакетов восстановлены: collector 1.0.0 через exec-out вставил текст stderr
в PCAP; полезные packet bytes не повреждены и сохранены буквально. Подтверждены
размеры, маршрут, IPv4/UDP checksums и совпадение записанного SHA native VHAL.
У «Поездки 2» на фото 4,9 км / 00:32 / 19,9 л/100 км / 9 км/ч; у «Поездки 1» —
7439,7 км / 18:55 / 10,6 л/100 км / 24 км/ч. PA-время равно 104311…104367 секунд
(28:58:31…28:59:27), PA-пробег постоянен, raw=3278504. Исправление секундной единицы
не даёт штатную поездку, а /10 и /1000 для расстояния не совпадают с эталоном.
Фотографии без EXIF не дают точного времени отдельного пакета; reset не наблюдался.

Источник штатных четырёх полей не восстановлен. Этот фильтр захватил только
006e/00c8 и не позволяет исследовать другие сервисы по новому архиву. Следующий
пробел — фактический consumer/producer DIM в уже переданных образах, а не повтор
той же PA-записи. Непроверенная PA-пара не подставляется в HUD/DIM. Исправленный
транспорт collector 1.0.1 и строгий recovery прошли 19 офлайн-тестов; запуск новой
версии на KX11 не заявляется. NATRO-027/GATE-086 остаются открытыми.

Отдельно по команде «Собирай» выпущен [Navigator 2.8.8-mapfix](docs/releases/2.8.8-mapfix/README_RU.md)
с исправлением регистрации MapLoadedListener и прежним сертификатом. Он совместим
с установленным Natro 2.8.8; физическая проверка обеих карт ещё требуется.

## Дополнение 13.09.2026: аппаратный отказ карт 2.8.8

Пользователь сообщил полное отсутствие обеих карт после обновления до 2.8.8.
NAV-018 отмечен ошибкой, GATE-082 не пройден. В текущем коде отсутствие capability
`CAP_MAP_CONTENT_READY` блокирует передачу обеих Surface; после передачи нужны ACK
актуальной session/generation и три прошедших pixel-проверку кадра. Любой из этих
этапов может оставить карту скрытой. Позднее пользователь подтвердил установку обоих APK из пары 2.8.8.
Проверка фактически выданного Navigator установила несовпадение сигнатуры:
Map и native MapBinding принимают `setMapLoadedListener(WeakReference)`, а наш
startRenderer искал `setMapLoadedListener(MapLoadedListener)`. Такой метод отсутствует,
и NoSuchMethodException обрывает запуск до `addSurface` на обоих экранах.
Регистрация и снятие исправлены в исходниках; сильное владение listener, ACK и
проверка кадров сохранены. [Хеши, фактический API и воспроизведение](docs/map-startup-2026-09-13/README_RU.md)
отделяют установленный дефект кода от ещё не выполненной повторной проверки KX11.
Это аппаратный отрицательный результат, а не основание объявить новую формулу
готовности рабочей без проверки. Исследование источника поездки остаётся отдельным.

## Дополнение 13.09.2026: «Поездка 2» сбрасывается автоматически

Пользователь уточнил, что ручного сброса «Поездки 2» нет: она сбрасывается
автоматически. Это учтено в NATRO-027/GATE-086. В исходном XCSettings2
`ComputerClearFragment` разделяет группу `mLlTrip1` с ручными сбросами пробега,
средней скорости, времени и расхода и группу `mRlTrip2` с вариантами условия
автоматического сброса. Русский заголовок второй группы — «Пробег за текущую
поездку». Статические маршруты и SHA сохранены в
[stock-reset-route.json](docs/geely-kx11/research-2026-09-13-trip2/stock-reset-route.json).
Они не устанавливают активное условие или физический момент автоматического сброса.

Суффикс `2` в PA-getter пока нельзя отождествлять с названием строки приборки:
сопоставление PA с ручной либо автоматической поездкой остаётся гипотезой.
Следующий конкретный шаг — два коротких пассивных снимка вместе с фото обеих
штатных строк, без изменения счётчиков. Подготовлен
[сборщик для Mac](tools/geely-trip2/SCREEN_CHECK_RU.md); неизвестный SHA native
не разрешает автоматическую интерпретацию. Аппаратное совпадение, единицы пробега
и совместное поведение при штатном автоматическом сбросе ещё не подтверждены.

## Дополнение 13.09.2026: исходный PA-счётчик найден в IPCP, прежние единицы времени ошибочны

[Повторный разбор прошивки и всех 25 PCAP с trip-сообщениями](docs/geely-kx11/research-2026-09-13-trip2/README_RU.md)
проследил PA33749/33751 до native `0x217083d5/0x217083d7`, IPCP006e/00c8,
712 байт, смещения 0x30/0x50. 1928 сообщений подтверждают секундный масштаб
`PA_TS_EDT_time2`; Natro 2.8.5 ошибочно считал raw минутами. Старые формулировки
ниже о полной непригодности PA — исторический вывод, уточнённый этим разбором:
фото отвергло реализацию 2.8.5, а не все возможные правильные декодеры PA.
Во всех 25 захватах пробег постоянен; `/1000` и соответствие штатному Trip 2/reset
ещё не доказаны. Ненулевой и нулевой пробег в разных захватах не размечают reset.

Добавлено только явное фоновое диагностическое чтение PA с raw/quality/format и
секундным пересчётом, отдельно от HUD/DIM. Старое минутное толкование и деление
PA-пробега на 10 не возвращаются. NATRO-027 уточняет запрет старой PA-диагностики;
NATRO-026/GATE-086 открыты. Полной работающей поездки и нового подписанного APK
этот исходниковый результат не означает.

## Дополнение 11.09.2026: белый bootstrap-буфер карты и стек reader 2.8.5

Видео пользователя `IMG_8363.mov`, SHA-256
`ac43f94a9bc1511076e4c2589a68ff9980e1e01fd49a294c512ad3effbbb2dd4`, длительностью
15,733 с и частотой 30 fps, аппаратно подтверждает белое свечение внутри прямоугольника карты
приборки перед первым тёмным кадром MapKit. Остальная приборная композиция остаётся чёрной,
поэтому это не общая экспозиция камеры и не включение всего display 2. Старый first-frame gate
снимал alpha по первому `onSurfaceTextureUpdated`; Android 9 KX11 вызывает его и для
однородного непрозрачного белого bootstrap-буфера. Подписанная Natro 2.8.7 принимает
первый кадр HUD и приборки только после малой pixel-выборки, отвергающей такой буфер. Resize
существующей surface по-прежнему сохраняет последний готовый кадр. Это изменение исходников;
аппаратное подтверждение обеих поверхностей остаётся за `GATE-080`.

Фото пользователя `IMG_8359.jpeg`, SHA-256
`64ebfb8746e98ebf8f3836a2354a680ac70e0c7433fcc093c21e4286eaf57967`, показывает crash
Natro 2.8.5 в потоке `hud-navigation-reader`: `StackOverflowError`, после которого повторяется
`Collections$UnmodifiableCollection.isEmpty`. В renderer-модели неизменившиеся parsed-списки
переиспользовались, но каждый новый 10-Гц `HudNavigationState` снова оборачивал предыдущий
`unmodifiableList`; делегирование `isEmpty()` росло на один уровень на snapshot. Исправление
использует одну устойчивую immutable-копию и возвращает её по identity при неизменном JSON.
Автотест 20 000 snapshot прошёл в CI; длительная проверка процесса на KX11 закреплена в
`GATE-081`.

Обычные CI `34625307587/34625307479` и защищённый CI `34626014981` / run 272
завершены успешно. Исполняемый commit — `a5cbf6c2d6491cd6158d7be4a95cb555a481815d`,
дерево — `7388f4f8676386b909bbc9b455622940e9db977a`; оба APK подписаны прежним
сертификатом обновления. Это закрывает сборочные, статические и криптографические проверки,
но не аппаратные `GATE-080/081`.

## Дополнение 11.09.2026: подписанная пара 2.8.6 после фото KX11

Фото пользователя сопоставило штатную строку «Поездка 2» — `17,4 км`, `00:43`,
`11,5`, `24 км/ч` — с неверными lifetime-like значениями Natro 2.8.5. Тем самым
`PA_TS_OdometerTripMeter2` и `PA_TS_EDT_time2` отвергнуты как рабочий источник этой
строки на данной KX11. В подписанной 2.8.6 они удалены из runtime-пути и диагностики;
новый путь описан ниже в разделе второй коррекции источника.

По тем же пользовательским материалам исправлены ещё три расхождения: авторазмер синей
карточки теперь инвалидируется по значению размерообразующего содержимого и может снова
расти; линия альтернативы публикуется до и независимо от построения её выноски; свежая
медиакнопка не ждёт Binder проигрывателя, который уже висит дольше 750 мс. Дополнительно
убраны два ранее доказанных main-thread hot path: синхронный preference fsync в boot receiver
и загрузка package icon/uninstallability из `AppsAdapter.getView`. Обычные CI
`34612692293`/`34612692371` и защищённый CI `34613313248` прошли; пара подписана
прежним сертификатом. Аппаратные результаты проверяются `GATE-076…079`.

## Дополнение 11.09.2026: подписанная пара 2.8.5

Исходные изменения после аппаратной проверки 2.8.4 включены в подписанные Natro
**2.8.5 / 208021318** и Navigator **30.3.0 / 739564630**. Исполняемый исходник —
`96155d45e44a8eaa4cdd54924f07f2d4c34b1ed6`, дерево —
`f15006bb1fb5ed64d2aca3c043e428acdc3f4d3a`; полный состав и выпускные доказательства
зафиксированы в [протоколе 2.8.5](docs/releases/2.8.5/README_RU.md).

CI прошёл 1 875 тестов приложения и 56 проверок инструментов. Защищённый запуск подписи
сверил точный исходный Navigator и общий сертификат, v2/v3, 16-КиБ zipalign, CRC и границу
17 222 защищённых записей. Эти результаты доказывают состав артефактов, но не закрывают
`GATE-069…075`: первый кадр карты, визуальные labels/альтернативы/карточка, единицы Trip 2
и числовой CPU-эффект остаются проверкой на физическом KX11.

## Дополнение 10.09.2026: статический аудит CPU перед 2.8.5

Анализ выполнен именно по CPU hot paths Natro и добавленного Navigator DEX, а не по общему
размеру приложения или памяти. В повторяющемся пути кадров обнаружены измерение авторазмера
синей карточки через новые `StaticLayout`/списки, повторная подготовка текста и восьми footprints
выносок альтернатив, reflected fingerprint и defensive copy неизменного retained-списка
альтернатив, копирование неизменного списка дорожных событий, создание массивов в каждом
Liang–Barsky clipping и перерисовка HUD на одинаковом telemetry callback. PA Trip 2 также мог
держать callback при отсутствии видимого потребителя.

В подписанном выпуске 2.8.5 эти операции привязаны к изменению содержимого: авторазмер и footprints
кэшируются с инвалидированием по конфигурации/navigation/palette; однострочный текст рисуется
прямым Canvas-путём с тем же многоточием; retained alternatives и события получают ранний
выход; коэффициенты clipping считаются локальными примитивами; одинаковое telemetry-значение
только продлевает свежесть; PA callback регистрируется по реальному demand и снимается при его
исчезновении. Частоты MapKit/Guidance, предел FPS, разрешение Surface, сглаживание и состав
слоёв не снижались.

Это статически обоснованное устранение лишней работы, но не числовой результат автомобиля.
Процент снижения CPU, allocation/GC и frame pacing сравниваются с 2.8.4 только одинаковыми
прогонами Perfetto/simpleperf на KX11 по `GATE-075`; до этого нельзя обещать конкретный процент
или считать отсутствие визуальной регрессии подтверждённым.

## Дополнение 09.09.2026: текущая поездка, off приборки и кнопки MConfig

### Текущая поездка ECARX

В поставляемом с проектом `app/libs/geely/ecarx-adaptapi.jar`, SHA-256
`33d0c62851e834dbf443f969627973dbc6e00eec3dd1e8fb6fc9dfe5af78e886`, статически
подтверждён публичный маршрут чтения `ICar.getHevManager()` → `IHev.getTripData()` →
`ITripData.registerTripListener(ITripListener)` → `onDrivingInfoUpdate(IDrivingInfo)`.
`IDrivingInfo` предоставляет `getTripDistance(): int` и `getTripDuration(): long`.
В реализации `TripData$1` сигналы `PA_TS_CurTripDis` и `PA_TS_CurTripTime` записываются в
этот объект непосредственно, без преобразования; метаданные единиц в публичный объект не
переносятся. `TRIP_DC_AVERAGE_SPEED=612369922` объявлен, но в этой реализации
`getLatestTripInfo(...)` всегда возвращает `null`, а `getTripInfo(...)` — пустой массив, поэтому
это не подтверждённый источник текущей средней скорости.

Важная граница свежести: `TripData` заранее создаёт zero-filled `DrivingInfo`, а
`getLatestDrivingInfo()` возвращает его и до первого PA-события. Новый код Natro поэтому не
публикует initial object и принимает пробег/время, включая настоящий сброс в ноль, только после
`onDrivingInfoUpdate`. Средняя скорость вычисляется из пробега и длительности одного callback;
деление raw distance на 10 и трактовка raw time как минут пока являются гипотезами по форме
штатного экрана `IMG_8327.jpeg`, а не установленными единицами. Нужен парный raw/API/экранный
замер на KX11; до него `NATRO-021/GATE-065` не закрыты.

Одинаковое повторное значение callback тоже является свидетельством свежести. HUD и приборка
сбрасывают все три зависимых trip-поля в unavailable одновременно через 10 минут без нового
`onDrivingInfoUpdate`; таймер использует monotonic clock и не подменяет stale-значение нулём.

### Историческая коррекция источника после проверки 2.8.4 (отвергнута 2.8.6)

Пользователь проверил подписанную 2.8.4 на KX11: время поездки осталось нулевым, а пробег
совпал с общим одометром автомобиля; фактический общий пробег — 37 278 км. Это аппаратное
отрицательное доказательство для выбранного в NATRO-021 пути `ITripData.IDrivingInfo`: даже
корректная callback/freshness-обвязка не превращает его значения в штатную «Поездку 2».
Прежний раздел выше сохраняется как история исследования, но больше не является источником
этих двух элементов Natro.

В том же комплектном ECARX JAR статически и компиляцией typed-кода подтверждены отдельные
PA-поля `PA_TS_OdometerTripMeter2` и `PA_TS_EDT_time2`, их getters и callbacks, manager ID
33751 (`ManagerId_patsodometertripmeter2`) и 33749 (`ManagerId_patsedttime2`). Новая
read-only обвязка получает оба значения через один `ECarXCarPhevManager`, принимает пару
только при `AvailabilitySts.Active`, сохраняет raw/format для диагностики и обновляет одну
monotonic timestamp. Активный callback любого из двух полей перечитывает всю пару, поэтому
пробег, время и производная скорость принадлежат одному наблюдению.

Связь названий полей со штатной «Поездкой 2» существенно сильнее прежнего общего
`CurTripDis/CurTripTime`, но не устанавливает единицы. Деление distance на 10, трактовка time
как минут, частота обновления, reset и ignition semantics остаются гипотезами до синхронного
снимка raw/format + штатного экрана + Natro по `GATE-073`. Средний расход не переводится на
эти PA-поля и продолжает поступать из отдельного ignition-сигнала.

После фото 2.8.5 этот вывод также опровергнут аппаратно: названия PA-полей оказались
недостаточным основанием, а значения Natro не совпали со штатной строкой. Раздел сохранён как
история и отрицательное доказательство; PA-пара запрещена требованиями `NATRO-024`.

### Вторая коррекция источника для 2.8.6: приборные CarSignal

**Уточнение 12.09.2026 — источник не подтверждён.** Последующее фото
`607F8570-98B8-4ED8-B817-BA58D88262B3.jpeg` показывает прочерки всех трёх полей.
В `research-2026-09-05/interfaces/entries/interfaces-0004.json` запись
`car_signals:483` / `DstTrvld2` содержит 10 экспортов, 0 изменений и
`raw_minus_one_only=true`. Это историческое наблюдение, не свежий замер установленной 2.8.7,
но оно опровергает уверенность, что наличие SDK getter доказывает рабочий источник.
Продолжение аудита 12.09 подтверждает то же для обоих остальных кандидатов:
`interfaces-0014.json`, `car_signals:1763` / unit 30956 и `car_signals:1764` /
average 30957 — каждый имеет 10 экспортов, 10 событий, 0 изменений,
`raw_minus_one_only=true`. Таким образом, старый корпус не содержит работающей
тройки, которую можно просто вернуть вместо дефектного чтения. Это не доказывает
невозможность иного штатного пути на данной прошивке.
Масштаб `/10` также не подтверждён синхронной raw-записью со штатным экраном.
Нельзя объявлять расчёт `distance / rounded indicated average` точным штатным временем:
информация, утраченная при округлении средней скорости, не восстанавливается.

В подписанной 2.8.8 убран отказ от всей тройки при недоступности одного поля, raw=-1
остаётся в диагностике, каждое поле проверяется отдельно, а Binder death инвалидирует
старое значение. Точная штатная поездка остаётся открытой: `NATRO-026/GATE-086` и
`CURRENT_TRIP_DATA`. PA/ITripData/общий одометр не возвращены как замена. Описание ниже
сохраняет историю реализации 2.8.6, а не новое подтверждение её работы на KX11.

**Проверка ID 13.09.2026:** все десять копий каждой из трёх текущих констант
CarSignalManager в опубликованном каталоге 621 DEX содержат соответственно
30878, 30957 и 30956. Конфликт числовых ID этой тройки не найден. Это не определяет
загруженный runtime-класс и не доказывает поддержку сигналов, их масштаб или время.
[Отчёт с SHA-256 входов и DEX-источниками](docs/releases/2.8.8/trip-source-id-audit.json).

В комплектном `ecarx-adaptapi.jar` и публичном каталоге прошивки подтверждены typed read-only
сигналы одного `CarSignalManager`:

| Значение | SDK | Signal ID | Native VHAL | Тип / режим |
|---|---|---:|---:|---|
| Пробег Trip 2 | `getDstTrvld2()` | 30878 | `0x2140789E` | `INT32`, global, on-change |
| Единица средней скорости | `getVehSpdAvgIndcdVeSpdIndcdUnit()` | 30956 | `0x214078EC` | `INT32`, global, on-change |
| Штатная средняя скорость | `getVehSpdAvgIndcdVehSpdIndcd()` | 30957 | `0x214078ED` | `INT32`, global, on-change |

У unit enum `0=km/h`, `1=mph`, неизвестное значение не публикуется. Подписанная 2.8.6
подписывается на все три ID только при видимом потребителе, на callback перечитывает всю
тройку из того же manager generation, хранит одну monotonic timestamp и атомарно скрывает
зависимые значения после 10 минут без наблюдения. Пробег интерпретируется как десятые километра;
средняя скорость берётся напрямую, а не вычисляется из ошибочного PA-времени.

Отдельного typed elapsed-time сигнала Trip 2 в этом SDK не найдено. Поэтому время Natro
восстанавливается из той же пары `distance / stock average speed` и отображает завершённые
минуты: `17,4 / 24 × 60 = 43,5`, на экране — `00:43`. Это совпадает с переданным фото, но
округление штатной средней скорости может давать пограничную разницу в минуту; raw-значения,
reset/reconnect/ignition и обе единицы всё ещё проверяются на KX11 по `GATE-076`. Старый общий
одометр, PA-пара и pre-callback `ITripData` zero object в новый путь не входят. Средний расход
остаётся отдельным ignition-сигналом.

### Включение и выключение Android-приборки

Для переноса на водительский экран подтверждены прежние звенья mNavi/MConfig: DIM mode 3,
`DIMProtocolManager.sendMessageToDIM(2,8,8,[1])`, внешний `START/RESTART` через
`ru.monjaro.helper` и `displayId=2`. Для возврата подтверждён отдельный вызов DIM mode 1;
закрытие Activity само по себе режим DIM не возвращает. Доступные материалы не доказывают
полную внутреннюю последовательность выключения каждой версии mNavi, поэтому неопределённый
self-force-stop не копируется как обязательный шаг.

Текущая исходная реализация Natro сохраняет `enabled=false` до off, отменяет launcher/retry,
закрывает admission generation cluster Surface, очищает lease и отправляет detach, завершает
только Activity/task панели, затем вызывает mode 1 и пишет readback. Повторный вызов запуска
ещё раз читает durable enabled, поэтому поздний layout/recovery callback старого окна не может
самостоятельно включить endpoint. Процесс Natro, HUD, ANCS и медиаканал не останавливаются.
Это проверка архитектуры исходника; симметрия физического экрана относительно mNavi требует
десяти циклов и гонок из `GATE-066` на автомобиле.

### Изоляция мультимедийных кнопок MConfig

После application-visible границы `AccessibilityService.onKeyEvent` код теперь фиксирует
`KeyEvent.eventTime`, `downTime`, время входа callback, постановки, начала/окончания
`TransportControls` и первые playback/metadata callbacks. Выбор MediaSession и её callbacks
выполняются на `steering-media-route`, единственный Binder-вызов команды — на отдельном
`steering-media-command`, запись журнала — на bounded `steering-media-journal`. Очередь команд
ограничена четырьмя ожидающими элементами, сроком 750 мс и поколением выбранной session; старое
поколение и очередь очищаются при close/смене session. Таким образом карта, HUD, приборка, ANCS,
сканирование session и файловый журнал больше не делят исполнительную очередь с уже принятым
нажатием.

Гарантия «никогда не будет задержки» недоказуема только этим изменением: путь до
Accessibility callback принадлежит MConfig/Android, а сам Binder выбранного проигрывателя и
физическое начало звука принадлежат внешним компонентам. Их отделяет аппаратный замер
`GATE-067`; исходная изоляция предотвращает накопление задержек внутри Natro после callback.

## Дополнение 05.09.2026: позиция Navigator вне маршрута

После 2.7.8 пользователь сообщил, что курсор независимых карт застывает на полилинии,
хотя основной Navigator продолжает движение. В нашем publisher найдена безусловная
подмена Guidance location сохранённой RoutePosition; существование маршрута само по себе
не доказывает, что автомобиль всё ещё движется по нему. В оригинальном Navigator 30.3.0
SHA-256 `663018fb66074e001eed7caba8e33bee1bcf78f6798bc84949d253dcb348f27f`
проверены классы Guidance/RouteStatus/RoutePosition (`classes12.dex`), включая отдельные
NOT_ON_ROUTE и ROUTE_LOST. Выбор позиции в моде 2.7.9 учитывает эти состояния и очищает
старый кэш при уходе; привязка к маршруту сохраняется только при положительном статусе.
Это контракт конкретного предоставленного Navigator, не новый CAN/OEM-сигнал KX11.

Фотографии IMG_8278/8279 также подтверждают отсутствие настоящей строки «Еринское ш.»
в нашей карточке. Проверено штатное получение nextRoadName в ContextManeuverView
(`classes8.dex`); ошибочное подавление строки было в direct-renderer Natro.
Подробности и границы проверки: [разбор 2.7.9](docs/NATRO_2_7_9_NAVIGATION_POSITION_RU.md).
Автомобильные GATE-041/050 открыты; тесты политики не заменяют поездку и сравнение экранов.
Последующее MAP-051 уточняет только обычные route traffic light pins: их native sublayer
ставится сразу над маршрутом/подписями, отдельно от живых светофоров с сигналом/секундами.
Проверены разные feature types, позднее создание и сохранение ручных настроек; GATE-019 открыт.

## Дополнение 05.09.2026: HUD, топливо и пауза медиа

Переданный mHUD 6.1, SHA-256
`8ba8da9aea2b6072cd5ec3cb42fc145a82547dc48f5e7b1d9e705cfee9a25d2e`, проверен по реальным
пунктам меню, MediaInfoReceiver и пути HUD Presentation. Медиа скрывается по is_playing=false;
отдельное распознавание телефонного вызова в этом пути не найдено. Нельзя выдавать паузу
воспроизведения за доказательство полного состояния HFP. [Таблица и границы](docs/MHUD_6_1_WIDGET_AUDIT_2026_09_05_RU.md).
Новый Natro использует существующий источник MediaSession/media broadcast; Bluetooth/ANCS
по-прежнему принадлежит PhoneConnectorController, новых команд или ECU-функций нет.

Топливо для остатка/долива продолжает читать ISensor.fuel_level в мл с переводом в литры,
как существующая VehicleDerivedMetrics/InstrumentValuePolicy. Пользовательский режим бака
по умолчанию — 64 л; ручной объём не подменяется ICarInfo. Это настройка расчёта, не измеренная
ёмкость конкретной машины. P использует прежний подтверждённый код ISensor.gear=2097712;
неизвестная передача не считается P. GATE-051/054 требуют проверки на автомобиле.

## Продолжение 1.2: разбор до конкретных файловых пробелов

Итог этого этапа — [готовый комплект досбора для macOS](tools/geely-macos-collector/README_RU.md),
а также [новые доказательства и границы](docs/geely-kx11/research-2026-09-05-next/README_RU.md).
Все 158 зарегистрированных источников теперь доступны и проверены по размеру/SHA;
это не означает полного понимания каждого ECU. Точная глубина анализа указана по направлениям.

- **Климат:** пять runtime-источников подтверждают штатный ряд LO — 16…28°C — HI.
  Изучены validator/grid/NaN, consumer подсветки, press/release сиденья, ключи и профили.
  Отсутствующий production consumer — `XCHvac.apk`, пакет `ecarx.hvac.app`.
- **Bluetooth:** разобраны все шесть архивов. Ошибки GPS client5 отделены от local teardown
  Natro client6. `ts-dm-service.apk` найден в старом архиве и разобран; нужны восемь других
  native/extension файлов. Причина внутреннего решения Natro ещё не установлена.
- **Круиз:** проверены конечные Android/QNX handlers, 42 выбранных DEX, 32 PCAP и LV initramfs.
  Поддержанный MAIN/SET/RES не найден в этой области; статусы и парковочные buttons не становятся
  командами круиза. Досбор OTA привязан к шести точным условным путям производителя.
- **SDK:** структурно обработаны все 621 уникальных DEX; опубликован типизированный каталог
  с вариантами источников и исправлением signed/floating initializers. Отдельно сохранена
  аномалия внутренних SHA1 75 исходных DEX. Это не аппаратная приёмка API.

Читать новые отчёты до исторических чисел/вопросов ниже. Старые версии и 50 прежних постоянных
ID вопросов сохранены; 09.09 добавлен отдельный `CURRENT_TRIP_DATA`, закрытые статические звенья
заменены конкретными остаточными вопросами.
Сборщик имеет hash-baseline, отчёт каждого отказа и офлайн-проверки; реальный запуск Mac/KX11
ещё нужен. `GATE-046`, `GATE-048` и `GATE-049` остаются открытыми.

## Расширение 1.1: охват систем и новые доказательства

Прежние 14 вопросов были приоритетной очередью, а не исчерпывающим перечнем неизвестного. Теперь [матрица 94 областей](docs/geely-kx11/research-2026-09-05/COVERAGE_RU.md) отдельно фиксирует установленное, наличие оборудования, границы управления, неизвестное, источники и следующий шаг. Это 86 карточек нового разбора и 8 продолжений прежних направлений; области пересекаются и не означают 94 ECU. Неизвестная комплектация и неизученные функции остаются явными.

[Журнал исследования](docs/geely-kx11/research-2026-09-05/RESEARCH_LOG_RU.md) содержит новые выводы по MCU, архитектуре, климату, ключам, профилям, телеметрии, питанию, аудио, телефонии и шторке. [План следующих проверок](docs/geely-kx11/research-2026-09-05/DATA_PLAN_RU.md) объясняет, что ещё можно извлечь из уже имеющихся файлов и какие конкретные данные нужны после этого.

Главные поправки к интерпретации прежних каталогов:

- [Аудит неявных нулей](docs/geely-kx11/research-2026-09-05/interfaces/ZERO_CONSTANTS_AUDIT_RU.md) выявил пропущенные статические поля. `OnOff2.On=0`, `Off=1`; отсутствие нуля в старом JSON не доказывает недопустимость нулевого enum. Поля с присваиванием в `<clinit>` учитываются отдельно.
- [4440 исходных записей](docs/geely-kx11/research-2026-09-05/interfaces/README.md) сохранены с поиском, provenance и SHA страниц. Это замороженный набор v1.0. Числа 909 Adapt-деклараций и 16082 извлечённых констант/вариантов не являются полным количеством независимых функций или значений прошивки. Старые 110 route summaries — ограниченная выборка; поздние маршруты и пропущенные поля учтены отдельно.
- [Семантические исправления](docs/geely-kx11/research-2026-09-05/interfaces/SEMANTIC_ERRATA_RU.md) отделяют 20 значений состояний цифрового ключа от идентификаторов функций. Одинаковые числа в разных контекстах не обязательно алиасы; поиск по индексу применяет поправки автоматически.
- `EPB_SWITCH` в исследованном публичном API относится к настройке PEB; прямое применение/отпускание EPB через него не доказано. Имена CB/PA не заменяют проверку обработчика.
- Hvac валидирует 15.5–28.5°C в выбранном системном JAR, тогда как текущий Natro объявляет 16–30°C. Это установленное расхождение, требующее runtime provenance и сверки штатного клиента; runtime LO/HI уточнены в продолжении 1.2; физический эффект крайних режимов этим не подтверждён.
- Восстановлен входящий [канал MCU-журналов](docs/geely-kx11/research-2026-09-05/mcu_log_route/report.md), повторно разобраны 45 сообщений из исходного PCAP. Это новый подтверждённый путь чтения; владелец peer `.1` и физический источник версии MCU остаются открытыми.
- Найдены реальные штатные механизмы питания Bluetooth/Wi-Fi/mute, Binder управления PSD и компонент шторки. Права клиента, условия исполнения и конкретные физические результаты рассматриваются отдельно.

Исторический снимок 1.1 фиксировал 33 материализованных источника и 29 архивов. В продолжении 1.2 [проверены все158 зарегистрированных источников](docs/geely-kx11/research-2026-09-05-next/CORPUS_CHECK.json), завершён целевой разбор всех шести Bluetooth архивов и расширен SDK/consumer/native pass. Инвентаризация и полный аппаратный состав остаются разными задачами.

В нижележащих исходных разделах обозначения `N1`/`HEAD` относятся к закреплённому историческому снимку `c3f83a07…`, а не автоматически к текущему Natro 2.7.7. Дополнение парковочной политики 2.7.7 сохранено: реальная видимость `com.ecarx.parking`, два свежих снимка закрытия, без TTL; GATE-046 открыт. Новая матрица не закрывает GATE-048. Найденные статические команды не являются готовым перечнем разрешённых автомобильных действий.

## Как использовать эту базу в следующей работе

1. Начать с этого документа, затем открыть карточку нужной подсистемы в матрице94 областей, её доказательства и каталог. Проверить дополнения неявных нулей и новые route IDs вместе со старым каталогом. Для новой команды проверить файл `firmware/conflicts.json` и происхождение используемого класса.
2. Сверить версию устройства/прошивки и хэш исходной библиотеки. Дата выгрузки архива не является версией прошивки. Код Natro, штатный APK и системный SDK — разные источники.
3. Установить пространство идентификатора: AdaptAPI, CarSignal, CB/PA manager, native VHAL, IPCP/SOME-IP, QNX SPI либо CAN. Совпадение названия или младших байтов не разрешает перенос ID между слоями.
4. Проверить точный тип, зону, допустимые значения, единицы, поддержку и направление доступа. Пустой ответ, `invalid`, `notavailable` и ошибка соединения не превращаются в OFF или 0.
5. Различать отправку, принятие API, изменение обратного статуса и физический результат. При `SUCCEED` без независимого feedback записывать «API принял», а не «функция работает».
6. Для нового результата приложить источник: исходный файл и SHA-256; строка/JSON pointer; для ELF — символ и виртуальный адрес; для PCAP — поток, номер пакета, время и декодирование. Отрицательный опыт записать с его точной областью, не как абсолютный запрет для всего автомобиля.
7. После sleep, переподключения Binder или смены владельца подписки заново проверить готовность. Не воспроизводить старую очередь команд и не использовать значения от прошлого сеанса как актуальные.
8. Исследовательский сбор развивать в существующем KX11 Research Agent; найденная более поздняя версия — 1.5.6. Пакет обновления агента не доказывает, что именно эта версия сейчас установлена у пользователя.

Эта база должна быть прочитана заново при продолжении разработки: её сохранение не означает, что содержимое всех каталогов автоматически находится в контексте каждого будущего разговора.

## Главные результаты повторного разбора

| Результат | Практическое значение |
|---|---|
| Три ECARX-архива 26–27 июля имеют одинаковые общие бинарники | Полный архив 27 июля содержит 181 файл и покрывает состав ранних выгрузок из 25 и 81 файла. Все общие бинарные файлы побайтно совпадают; отличается `report.txt`. Это расширение выгрузки, а не доказательство трёх прошивок |
| Системный и встроенные в APK SDK содержат 759 конфликтов значений для одинаковых имён (758 CB/PA ID и один DEBUG-флаг) | Слепое копирование чисел из другого APK ненадёжно. Нужно фиксировать runtime classloader и конкретный источник константы |
| Извлечены 2355 CarSignal ID, 1176 manager ID, 909 записей AdaptAPI и 3532 vendor native property config плюс отдельное стандартное свойство | Это статические каталоги схем; категории частично описывают одни и те же сущности на разных уровнях |
| Восстановлен точный Java→VHAL мост, а не предполагаемая формула | 3531 уникальное native-свойство, сопоставленное 3531 SDK ID, из таблиц преобразования найдено в native конфигурации. Единственное дополнение native таблицы — `VgmRxSignals` `0x21707E00` |
| Повторно обработаны 14 экспортов журнала действий | Во всех вместе 1906 уникальных числовых SignalId; 55 менялись хотя бы в одном экспорте. 998 в полных сессиях имели только raw=-1; смысл -1 определяется типом |
| Шесть известных свойств круиза не кодируются исходящим native converter | Нельзя реализовать MAIN/SET/RES через запись в эти статусы. Возврат SDK и наличие setter не заменяют проверку конвертера |
| Штатный MAIN виден в UDP как переход состояния ASDM | Состояние 2→3 и 3→2 подтверждено PCAP; это feedback, не запись сырого нажатия и не шаблон для replay |
| QNX доступ через qconn уже успешно работал | В архиве 15 августа есть QCONN greeting, версия агента, успешные файловые чтения. Старое «доступ не найден» больше не отражает весь корпус |
| QNX host .2 и сетевой peer .1 ранее смешивались | QNX startup подтверждает 198.18.34.2. Peer 198.18.34.1 в Android трактуется как AP/VP; его ОС нельзя объявлять QNX по одному адресу |
| `cluster_controller` содержит реальный SPI/vehicle bridge | Восстановлена структура 125 байт/89 полей. Имя процесса не доказывает, что он только рисует приборку или принимает команды круиза |
| Старый эксперимент с остановкой dimmenu не изолировал результат | Отметка о крыльях сделана после восстановления приложения; вопрос владельца графики остаётся открытым |
| В свежем Natro-логе выявлены три остановки main thread более 8 секунд | Есть конкретные программные причины задержек; преждевременно объяснять всё скоростью автомобильной шины нельзя |

Числа описывают объём извлечённых данных. Они не являются количеством проверенных исполнительных функций и не должны складываться между разными слоями.

## Архитектура и границы управления

```mermaid
flowchart TD
  A["Natro / штатные APK"] --> B["AdaptAPI: функции и сенсоры"]
  A --> C["ECARX CarSignal / CB–PA managers"]
  A --> D["Android UI / media / display"]
  B -->|"часть функций"| C
  B -->|"UI / PAS-ветки"| D
  C --> E["PropertyIdTransformation"]
  E --> F["Native VHAL и IPCP converter"]
  F <-->|"наблюдаемый IPCP транспорт"| G["UDP peer AP/VP .1"]
  H["QNX host .2"] --> I["cluster_controller / SPI4"]
  H --> J["qconn / DLT / системные сервисы"]
  K["VIP и автомобильные сигналы"] -->|"входные статусы"| I
  I -->|"ограниченный OA-набор"| K
```

Диаграмма не утверждает, что peer .1 и QNX .2 — один узел, и не добавляет недоказанную цепочку исполнительного управления круизом. DIM/LVDS, Android display, SPI и UDP являются разными каналами. Их подробные связи и ограничения приведены в разделах ниже.

### Пространства ID

| Пространство | Пример | Что это |
|---|---|---|
| AdaptAPI function | PAC_ACTIVATION `0x23030100` | Высокоуровневая функция автомобильного API |
| CarSignal | `AsyALatIndcr` 28916 | SignalId Java API |
| Manager CB/PA | `CB_HudDispModSetgReq` 33278 | Вызов/состояние manager; значение зависит от точного SDK |
| Native VHAL | `0x214070F4` | Property с типом, зоной, доступом и конфигурацией |
| Сетевое сообщение | service `0x001F`, method `0x0056` | Идентификаторы наблюдаемого IPCP потока |
| QNX сообщение / структура | type `0x96`, opcode `1`, payload 125 байт | Конкретный формат SPI bridge |
| CAN arbitration ID | не восстановлен для управления круизом | Нельзя получить арифметикой из любого номера выше |

Общая документация Android также разделяет access, availability и результат записи. Она полезна для терминологии, но не доказывает реализацию vendor ECARX Android 9. [AOSP: конфигурации свойств](https://source.android.com/docs/automotive/vhal/property-configuration), [AOSP: VHAL interface](https://source.android.com/docs/automotive/vhal/vhal-interface).

## Уровни доказательности

| Метка | Основание | Допустимая формулировка |
|---|---|---|
| STATIC | Извлечён код, enum, ABI, таблица или сигнатура | «Присутствует в данном бинарнике» |
| IMPLEMENTED | Вызывается в Natro/MConfig/штатном приложении | «Так реализован вызов» |
| OBSERVED | Есть валидный runtime callback или raw-запись | «Такое значение/событие наблюдалось» |
| ACCEPTED | API ответил true/SUCCEED | «Запрос принят на данном уровне» |
| EFFECT | Есть независимый физический результат с временной привязкой | «Действие подтверждено в данном опыте» |
| NEGATIVE | Конкретный опыт/ветвь не дали нужного результата | «Этот проверенный путь не сработал при данных условиях» |
| OPEN | Не хватает конкретного звена доказательства | «Доступность/механизм ещё не установлен» |

Метки не обязаны образовывать одну линейную шкалу. Например, отрицательная ветвь нативного конвертера доказана лучше, чем положительная надпись в прежнем отчёте. Для новых сведений хранить несколько независимых признаков: `sdk_present`, `native_access`, `runtime_support`, `request_accepted`, `feedback_changed`, `physical_effect_verified`.

## Что нельзя снова принимать за доказанный путь

- `Carmod/Tr15=0/0` не означает выключенный двигатель: в том же опыте есть `EngSpdDispd` около 1500.
- Наличие значения в `allowed[]` при `notavailable` не делает функцию доступной.
- Getter/Setter, объявленные в SDK, не гарантируют наличие сетевого кодирования в этой сборке.
- Изменение счётчика `ZZZ...SignalEnd` не является нажатием кнопки. Source `steering_key` в исследовательском логе охватывает и обычные автомобильные свойства.
- Статус парковочного ассистента, включение 360 и видимость окна — разные состояния.
- `force-stop` одного Android-пакета не отключает весь физический HUD и не устанавливает владельца всех пикселей.
- `qconn ONLINE` в журнале — не успешное подключение; `QCONN` greeting плюс файловые результаты — существенно более сильное доказательство.
- Чтение любого псевдофайла не обязательно без побочных эффектов. В старом сборе чтение `/proc/net/can/reset_stats` реально сбросило статистику. Новая инструкция использует явный список источников; универсальный `cat /proc/net/can/*` исключён.
- Название `cluster_controller` или `sc_qnx_vip_proxy` не определяет функциональную роль без разбора кода.
- Метка результата после автоматического отката не описывает состояние во время воздействия.

## Объём и пределы этой редакции

Повторно получены все три найденных системных ECARX-архива, 27 уникальных архивов Cruise Trace (дубликаты имён не считались новыми опытами), ключевые QNX/VP архивы 15 августа, восемь HUD Lab журналов, 14 экспортов Action Recorder, KNOWN_FINDINGS, MConfig v45/0.103 и текущие исходники Natro. Для 25 Cruise Trace дополнительно построен индекс 1768 внешних файлов и выполнен текстовый поиск по всем 1069 внешним текстовым файлам; два контрольных архива 09:37 и 10:14 разобраны по пакетам отдельно. Вложенные двоичные архивы и все функции прошивки не объявляются полностью расшифрованными. Список полученных исходников и глубина проверки сохранены в реестрах.

Здесь нет нового испытания на автомобиле. Не отправлялись команды в ECU, не менялась прошивка, не собирался APK. Открытые вопросы имеют конкретные недостающие доказательства и следующий шаг; для них не подставлены выдуманные номера или значения.

Последовательность дальнейшей инженерной работы: устранить доказанные блокировки UI; закрепить runtime происхождение SDK/ID; разделить модель camera/PAS/visibility; затем продолжать узкий разбор отсутствующей команды круиза и графических владельцев приборки по плану открытых вопросов. Изменения приложения и испытания являются отдельной работой, а не результатом составления этой инструкции.

---



---

# ECARX KX11: системный каталог и правила использования

Дата анализа: 2026-09-04. Основание — статический разбор оригинальных файлов из `ecarx-hud-system-20260727-010640.zip`; исполняемые файлы автомобиля не запускались, подключений к автомобилю и отправки команд не было.

## Главное установленное

Получена проверяемая цепочка **3531 SDK ID → точная таблица штатного Java-сервиса → native VHAL property**. Это 2355 CarSignal ID и 1176 ID менеджеров CB/PA. Все 3531 ID уникальны, для каждого есть ровно одна запись направления в Java bridge, и все они найдены в native-конфигурации. Среди них 966 маршрутов записи и 2565 маршрутов чтения. Это характеристика скомпилированного интерфейса, а не 966 проверенных работающих действий автомобиля.

В native обнаружены 3532 vendor-конфигурации: **2563 READ, 969 READ_WRITE**, из них 2668 INT32 и 864 BYTES. Дополнительно зарегистрирована стандартная конфигурация `0x11410A01`, INT32_VEC, WRITE. Одно vendor-свойство `VgmRxSignals = 0x21707E00` отсутствует в Java-таблицах. Поэтому перечень native-свойств и перечень методов SDK закономерно не совпадают.

Обнаружена причина, способная ломать дальнейший reverse engineering: **759 совпадающих имён class+field имеют разные значения в разных копиях SDK внутри одного архива прошивки**. Например:

| Поле | System framework | Копия в DimMenu APK |
|---|---:|---:|
| `ECarXCarActivesafetyManager.ManagerId_paasyaccandtsr` | 33287 / `0x8207` | 33280 / `0x8200` |

Разные библиотеки внутри этого архива нельзя трактовать как разные версии автомобиля. Нельзя брать имя из одного SDK, числовой ID из второго и маршрут из третьего. Основной каталог выбирает один точный DEX-источник на класс и объединяет только совпадающее происхождение констант и тел методов. Для доступных классов framework является статическим справочником; это **не доказательство того, откуда класс загружается во время работы конкретного приложения**. Classloader/runtime origin необходимо устанавливать отдельно. Все варианты сохранены в `conflicts.json` и `constants.json`.

## Охват

| Результат | Количество | Файл |
|---|---:|---|
| Архивные файлы с размером и SHA-256 | 181 | `sources.json` |
| Уникальные константы class/name/type/value во всех архивных DEX | 16082 | `constants.json` |
| Конфликтующие class/name/type | 759 | `conflicts.json` |
| CarSignal ID | 2355 | `catalog.json → car_signals` |
| SDK manager CB/PA ID | 1176 | `catalog.json → manager_ids` |
| AdaptAPI function/sensor/config declarations | 909 | `catalog.json → adaptapi` |
| Android VehiclePropertyIds declarations | 115 | `catalog.json → android_vehicle_properties` |
| Native vendor-конфигурации | 3532 | `native/vhal_properties.json`, `catalog.json` |
| Java write/read bridges | 966 / 2565 | `sdk_to_hal.json` |
| Java protobuf/PA структуры | 188 | `schemas.json` |
| Native protobuf tags / сообщений | 1084 / 179 | `native/protobuf_field_numbers.json` |
| Подробно разобранные Adapt-функции кузова/сидений/света/безопасности/режимов/зеркал | 110 | `mapping/function_routes.json` |

Заявление «все константы» ограничено namespace-фильтрами автомобильного SDK, указанными в `extract_catalog.py`: это не все ресурсы UI, не все приватные внутренние функции каждого APK и не все CAN-фреймы ECU. Архив сам является выборочным экспортом, а не полным образом всех блоков автомобиля.

## Зафиксированная среда

Из `report.txt`:

- Модель `KX11`, device/product `kx11_high`; Android 9, API 28.
- Build `20.24.10.23024.41151`.
- Fingerprint `qti/kx11_high/kx11_high:9/20.24.10.23024.41151/539:userdebug/test-keys`.
- Security patch `2019-01-05`; ABI arm64-v8a, armeabi-v7a, armeabi.
- Основной физический экран 1920×720; в момент экспорта app area 1760×720. Это не геометрия HUD или DIM.
- Штатные `ecarx.settings` и `com.ecarx.dimmenu` имеют version code 20240314; настройки versionName `20240314-main`.
- `com.ecarx.sdk.openapi`: `4.1.5 (26A5CF0)` / 40525040.

`system_inventory.json` хранит build, версии, UID, requested permissions и экспортированные компоненты всех 12 выбранных пакетов, а также 17 init rc, feature XML и SOME/IP config. Большинство штатных сервисов работают под UID1000; AdaptApiTestApp и CarSignalTestApp в report имеют другие UID. Это не означает, что произвольному приложению достаточно имени пакета или exported=true для такого же доступа.

## Слои интерфейса

1. **AdaptAPI**: `ICarFunction` и интерфейсы модулей. `getFunctionValue`/`setFunctionValue` оперируют собственными function ID и Adapt enum. Есть проверки `isFunctionSupported`, `getSupportedFunctionZones`, `getSupportedFunctionValue`, watcher, float/customize-вариант. Само наличие generic setter не делает каждую функцию записываемой.
2. **CarSignal / CB / PA**: `CarSignalManager`, `ECarXCar…Manager`. Getter и setter подтверждены телом метода. CB обычно является командным вызовом, PA — структурой обратной связи; сохранены отдельные ID, payload type и enum validators.
3. **Java bridge**: `com.ecarx.car.hal.PropertyIdTransformation` в `packages/com.ecarx.car/base.apk`, `classes2.dex`. `mMgrtoHalPropIdMap` содержит 1932 ints / 966 пар; `mHaltoMgrPropIdMap` — 5130 ints / 2565 пар. Сохранены SHA payload и позиции. `SignalHalService` использует разные карты для set/get, а семь ARHUD transport-свойств обрабатываются специальной веткой. Общая формула `SDK_ID | mask` не заменяет эту таблицу.
4. **Native VHAL**: полное `prop`, тип, access и changeMode. Access восстановлен из зарегистрированной native-таблицы и подтвержден кодом `checkReadPermission`/`checkWritePermission`.
5. **Транспорт и ECU**: наличие VHAL записи еще не доказывает рабочий исходящий конвертер, наличие опции в комплектации, принятие значения ECU или выполнение физического действия. Для этого нужны следующие независимые доказательства.

**Не смешивать namespace:** Adapt ID ≠ SDK Signal/CB/PA ID ≠ VHAL ID ≠ QNX message/command ≠ CAN arbitration ID. Зоны и enum тоже принадлежат конкретному слою.

## Уточнения, влияющие на реализацию Natro

- `SignalHalService.getPropertyList()` в этой прошивке прямо возвращает `null`. Пустой результат такого API не является доказательством отсутствия сигналов.
- `SignalHalService.getProperty()` сначала возвращает запись из `mPropStore`; вызов HAL происходит только при отсутствии записи. Простое частое чтение SDK не гарантирует свежее измерение. Нужны подписка, timestamp поступления и контроль потери обновлений.
- `SignalHalService.setProperty()` использует write map; при неизвестном ID бросает `IllegalArgumentException`. Исключение от HAL в ветке записи логируется как `property not ready`. Отсутствие внешнего исключения не равно принятию действия ECU.
- Нативные `initialValue` — значения инициализации кэша, часто `-1`; это не данные реальной поездки и не разрешенные значения команд.
- Native ON_CHANGE/STATIC описывают публикацию свойств. В этой таблице нет CONTINUOUS; это не измерение реальной частоты CAN или задержки интерфейса.
- Найдена орфографическая разница SDK: `SignalId_LongitudinalSlop` и `getLongitudinalSlope()`. Обе стороны подтверждены одним literal 32258, поэтому связаны по доказательству, а не потеряны из-за несовпадения имени.
- Системный Binder публикуется под `ecarxcar_service`; `IECarXCarImpl.getCarService` маршрутизирует `car_signal`, `car_publicattribute`, `car_hardkey`, `car_info`, `car_sensor_tmp`, DVR service. Эти имена полезны для чтения архитектуры, но не являются отдельным разрешением на вызов.

Подробности неочевидных кузовных функций находятся в `mapping/report.md`:

- `BCM_FUNC_POWER_ONOFF` в рассматриваемой реализации идет в `CB_SS_Activation`; из названия нельзя выводить команду выключения автомобиля.
- `BCM_FUNC_DISPLAY_ONOFF`: значение0 запускает screensaver; значение1 в найденной ветке ничего не делает и возвращает SUCCEED.
- Поворотники и обычные двери в соответствующих Adapt-функциях подключены только на чтение, несмотря на `active` status.
- Настройка складывания зеркал не равна прямому управлению мотором.
- Положение боковых окон преобразуется между raw1…26 и процентами0…100 с шагом4; EX11 имеет отдельную ветку, которую нельзя переносить на KX11.
- Движение сиденья — направление и stop, а не абсолютная координата.
- Значения зон окон и сидений несовместимы. У функции без явно заданной зоны используется специальная default zone; нельзя автоматически заменять ее на0.

## Как использовать каталог перед новым изменением

Для любого запрошенного действия сначала открыть соответствующую Adapt-запись и реальное тело настройки. Зафиксировать точный source hash и source variant. Найти callback, связанные read/status PA, зоны и преобразование enum. Затем проверить SDK ID в `sdk_to_hal.json` и native type/access. Для BYTES читать реальную структуру сообщения и tag-поля: порядок Java fields не является wire order.

До утверждения «управление работает» нужны отдельные уровни подтверждения: скомпилированный маршрут, поддержка текущего варианта, принятая команда и независимый status/физическое действие. В цифровой инструкции эти статусы должны оставаться раздельными. `READ_WRITE`, `ApiResult.SUCCEED`, `FunctionStatus.active`, `exported=true` и видимость на приборке ни по отдельности, ни вместе не заменяют такую проверку.

Для неизвестного действия сначала анализировать архивы и пассивные записи штатного действия. Массовый перебор ID, enum или PA/CB payload на автомобиле не является способом заполнения пробелов каталога.

## Источники и воспроизводимость

Архив SHA-256: `9bc62950e55910fc6eb59c99bf80439f7e7ac41f853b4c6c486977e14d062edd`.

| Источник внутри архива | SHA-256 |
|---|---|
| `framework/system_framework/ecarx.adaptapi.jar` | `87a6fcf44f2a3a2dab7575d6e7a50396b980794074fd5fb5843162fbbde62ef0` |
| `framework/system_framework/ecarx.car.jar` | `57cb33a0af67c925cab0d1020dbdc9a226504455f46b8022b42313588a86a38b` |
| `packages/com.ecarx.car/base.apk` | `1cab337a3c056d6ba2a7a58f12638c2b7137f672a1613a2fb78305602c6683f3` |
| `packages/com.ecarx.dimmenu/base.apk` | `214193adbfd1f6ee9033c455b4f8f373fdfee95d89a12b3522f445a4ce647820` |
| `vendor-native/_vendor_lib64/vendor.ecarx.xma.automotive.vehicle_1.0-impl-lib.so` | `f33e214a7102409febb40abe8c09ec960903fd869765c5db6940be015c703c85` |

`sources.json` содержит полный манифест, в том числе одинаковые копии `/vendor` и `/system/vendor`. У каждой машинной записи есть member/DEX/class либо ELF offset. `method_evidence.json` и `service_evidence/` сохраняют bytecode. `mapping/` дополнительно содержит декомпиляцию и исходный дизассемблер. Воспроизводимое извлечение: `extract_catalog.py`, затем `native/extract_static_vhal.py`, затем `extract_bridge.py`; зависимостями являются androguard, pyelftools и capstone. Первичные архивы должны быть предоставлены отдельно по указанным хешам.



---

# Geely KX11: климат, кузовные функции, освещение, 360/PAS и шторка

Повторный статический разбор 4 сентября 2026 года. Команды на автомобиле не выполнялись. Данные относятся к доступным материалам ECARX KX11; наличие API не подтверждает наличие оборудования или успешное физическое действие на конкретной комплектации.

## Источники и сила доказательств

- **N1 — код Natro**: GitHub `AGKulikov/Status`, ветка `feature/navigation-hud-v2`, зафиксированный commit `c3f83a07af7f5a81ec39a8df7bc29bc71f80aef8`, tree `1fd88c27e96167c16188aa6bae6da1032a057342` (проверено отдельным commit endpoint; `controls/git_provenance.json`). Это доказательство реализации клиента, а не выполнения команды автомобилем. В каталоге 48 определений, включая два маршрута одного вентилятора.
- **M45 — чужой статически разобранный клиент**: `MConfig+_v45.apk`, SHA-256 `f217534230cada7def4c522c5ca4add694eb9c6936a069ad22a1a61d68baf5b6`. APK не запускался. Androguard 4.x дал DEX-дизассемблирование и DAD-псевдо-Java; типы временных переменных DAD местами ошибочны, поэтому для точных вызовов сохраняются и инструкции. `mconfig_actions.json` содержит 83 именованных действия / 88 вызовов с буквальными аргументами; это неполный перечень всех возможностей APK, потому что вычисляемые аргументы исключены из автоматического извлечения.
- **M103 — исходный текст другого выпуска MConfig**: `MConfig_0.103_src.zip`, SHA-256 `7ca75727f64d3a1bdfb28f33965a98285a0f85fc7c0c04fb027703d018da9d8a`. Его нельзя выдавать за исходники v45: обнаружены разные варианты управления камерой.
- **SDK — дамп библиотек прошивки**: числовые константы повторно извлечены из `ecarx-hud-system-20260727-010640.zip`; для итогового каталога выбран именно `framework/system_framework/ecarx.adaptapi.jar`, SHA-256 `87a6fcf44f2a3a2dab7575d6e7a50396b980794074fd5fb5843162fbbde62ef0`. `selected_sdk_constants.json` сохраняет 1059 деклараций с provenance. Между системными и встроенными в APK SDK есть конфликты одинаковых имён; при переносе требуется точный origin и проверка фактического classloader, а не совпадение имени константы.
- **LOG — наблюдение автомобиля**: общий каталог `observed_signals.json` по 14 action-экспортам содержит фактические изменения 28995/29021/29043. Он подтверждает read path и переходы, но не связывает произвольную запись с физическим результатом.

Каждую функцию считать «разрешённой для реализации» только после проверки конкретных `function + zone + type + enum + текущая доступность + подтверждение результата`. Ни один из приложенных JSON не является списком команд для автоматического исполнения.

## 1. Три разных пространства API

| Уровень | Получение | Чтение | Запись / подтверждение |
|---|---|---|---|
| AdaptAPI | `Car.create(context)` → `getICarFunction()` | `getFunctionValue(id[, zone])` для int; `getCustomizeFunctionValue(id[, zone])` для float | `setFunctionValue(id[, zone], int)` / `setCustomizeFunctionValue(id[, zone], float)`; `boolean` означает принятие вызова, результат подтверждать watcher/readback |
| PublicAttribute PA/CB | `ecarx.car.ECarXCar.createCar(context, ServiceConnection)` → `connect()` → `getCarManager("car_publicattribute")` | менеджер + `getPA_*()`, затем `getAvailability()` и `getData()` | конкретный `CB_*(int)`; у Natro успех — `0` или enum `SUCCEED`, не `true` |
| CarSignal / VHAL | отдельный `car_signal` / property manager | сырой property и callback | запись только при подтверждённых access/type и исходящем конвертере; read-only сигнал не превращается в команду заменой метода |

Пространства **не взаимозаменяемы**: AdaptAPI `0x23030100`, CarSignal `28995`, VHAL `0x21407143` и PA-метод с похожим именем могут относиться к одному процессу, но имеют разные типы и смысл.

`NO_ZONE = 0x7FFFFFFF` в Natro — локальная метка выбора перегрузки **без zone**, её нельзя отправлять в ECARX. `DEFAULT_ZONE = 0x80000000` — реальная константа ECARX. Для default маршрута Natro пробует `[DEFAULT_ZONE, global overload]`; для пассажирской яркости `[DEFAULT_ZONE, 1, global, 4]`. Зоны окон не равны зонам сидений. Источник N1: `GeelyCarIntegration.java:150–199, 666–678, 1517–1566, 4426–4465`.

Практический цикл: после получения manager запросить `isFunctionSupported(id[,zone])` и `getSupportedFunctionValue(id[,zone])`, прочитать int/float соответствующей перегрузкой, для нужных функций вызвать `registerFunctionValueWatcher(id, watcher)` (boolean), обрабатывать `onFunctionValueChanged(id,zone,int)` / `onCustomizeFunctionValueChanged(id,zone,float)` и изменения поддержки. После SET подтвердить актуальную цель по callback либо ограниченному readback. При завершении `unregisterFunctionValueWatcher(watcher)`; после смерти Binder очистить proxy, восстановить соединение, повторно проверить support и подписку. Natro регистрирует каждый ID отдельно и учитывает только успешные регистрации (`GeelyCarIntegration.java:3625–3665`).

Нельзя сохранять ранний `null` как пожизненную недоступность. При старте Binder может ещё не быть готов. Natro повторно создаёт `Car`/manager и очищает proxy после транспортного сбоя. Подписки и управление выполняются вне главного UI-потока.

## 2. Климат: числовая карта

Ниже «global» означает перегрузку без zone. Числа — публичный AdaptAPI, а не PA/raw ordinals.

| Функция | ID | Маршрут Natro | Тип и значения |
|---|---|---|---|
| Климат POWER | `0x10010100` | global; задняя зона `0x80` | int `0/1` |
| AUTO | `0x10010200` | global; задняя зона `0x80` | int `0/1` |
| A/C | `0x10010300` | global | int `0/1` |
| Электрообогрев лобового | `0x10040100` | global | int `0/1` |
| Максимальный обдув лобового | `0x10040200` | global | int `0/1`, отдельная функция от электрического обогрева |
| Обогрев заднего стекла | `0x10040300` | global | int `0/1` |
| Рециркуляция | `0x10030100` | global | `0`; `0x10030101` рециркуляция; `…02` наружный воздух; `…03` AUTO (runtime support обязателен) |
| Температура | `0x10060100` | сиденья `1`, `4`, `0x10`, `0x40` | **float**, клиентский диапазон Natro 16–30 °C / шаг 0,5; это не доказательство аппаратного диапазона |
| SYNC | `0x10060500` | global | int `0/1` |
| Блокировка задней панели | `0x10100200` | default → global | int `0/1` |
| Ручной вентилятор | `0x10020100` | передний ряд `8`; задний `0x80` | `0` off; `0x10020101`…`0x10020109` = 1…9 |
| Интенсивность AUTO | `0x10020200` | передний ряд `8` | отдельные enum, см. ниже |
| Направление обдува | `0x10070100` | передний ряд `8` | отдельные enum, см. ниже |

Источники: N1 `GeelyCarIntegration.java:931–1036`; M103 `MConfigThread.kt:1500–1585` независимо подтверждает front-row `8`, rear `128`, различие manual/AUTO; M45 `DebugM` подтверждает буквальные ID и enum; SDK `IHvac` подтверждает определения.

### AUTO-вентилятор — уже понятная причина ошибок

Нельзя показывать только три режима и нельзя сортировать enum по числовому значению:

| Семантический порядок | Публичный enum | Raw PA, подтверждённый SDK implementation |
|---|---|---|
| QUIETER / тише | `0x10020204` | 10 |
| SILENT / тихо | `0x10020201` | 11 |
| NORMAL / обычно | `0x10020202` | 12 |
| HIGH / интенсивно | `0x10020203` | 13 |
| HIGHER / выше | `0x10020205` | 14 |

Enum и PA-сопоставление повторно подтверждены непосредственно в `sdk_impl/Hvac.java:809–825`: обе функции сходятся к одному переднему PA `33317` (задний `33335`), но public enum переводятся по разным таблицам. Это статическое доказательство реализации SDK, не физический тест. В ручном режиме маршрут `0x10020100`, в AUTO `0x10020200`. Если режим неизвестен, сначала обновить AUTO, не угадывать маршрут по скорости вентилятора. Natro хранит подтверждённый AUTO до 75 секунд; это политика клиента, не свойство прошивки. Источник N1: строки 200–205, 837–896, 3350–3420.

Направления: FACE `0x10070101`, LEG `…02`, FACE+LEG `…03`, WINDOW `…04`, FACE+WINDOW `…05`, LEG+WINDOW `…06`, ALL `…07`. Enum `…08` — AUTO switch, его нельзя считать восьмым ручным положением. Raw PA для семи позиций: `1,0,4,2,5,3,6`, AUTO=7; таблица теперь непосредственно подтверждена `sdk_impl/Hvac.java:1093–1096`. Использовать публичный enum, а не эту перестановку. Источник N1 строки 860–878; SDK IHvac.

### Сиденья и руль

| Действие | ID | Зоны / значения |
|---|---|---|
| Подогрев сидений | `0x10050200` | водитель `1`, пассажир `4`, заднее левое `0x10`, правое `0x40`; off `0`, уровни `0x10050201`…`03` |
| Вентиляция сидений | `0x10050100` | те же зоны; off `0`, уровни `0x10050101`…`03` |
| Подогрев руля | `0x10090100` | global; off `0`, low/mid/high `0x10090101`…`03` |

Natro имеет также AUTO-пункты из SDK; доступность каждого варианта запрашивается. Наличие задней вентиляции в общем коде не подтверждает моторы вентиляции сзади у автомобиля пользователя. M103 и M45 независимо подтверждают вызовы передних сидений `1/4` и задние `16/64` в v45. Источники N1 строки 971–1005; M103 строки 1739–2005, 2065–2119, 2225–2532; M45 `mconfig_actions.json`.

Для переключения уровня не делать последовательность из нескольких независимых toggle. В Natro одна актуальная команда на логическую функцию, разные цели вытесняют предыдущую, подтверждение по watcher или чтению. Таймаут 5 с, запись на confirmation polls 0/3/6, чтение с 140 мс +10 мс/итерацию. Это клиентская стратегия для idempotent SET; её нельзя автоматически переносить на импульсные функции камеры. Источник N1 строки 132–146, 4195–4338.

## 3. Кузов и освещение

| Функция | Точный путь | Что доказано / ограничение |
|---|---|---|
| Багажник | `setFunctionValue(0x21020100, 0x20000000, 1/0)` | M45 `dm.enable.TRUNKOPEN` = 1, `TRUNKCLOSE` = 0; Natro тот же маршрут. Проверять реальный статус, передачу/скорость и окружение; в отчёте физический тест не выполнен |
| Окна | `setCustomizeFunctionValue(0x21030300, zone, float)` | в Natro закрытие = `0.0`; зоны driver `0x10`, passenger `0x20`, rear-left `0x100`, rear-right `0x200`. **Не** seat zones |
| Наклон люка | `setFunctionValue(0x21030400, 0)` global | Natro action закрытия наклона, не универсальная команда закрытия всей крыши/шторки |
| Зеркала сложить | `setFunctionValue(0x21060100, 1)` и вариант `(id, DEFAULT_ZONE, 1)` | M45 `DebugM.e`, строки 1849–1862; оба overload присутствуют |
| Зеркала разложить | то же ID, значение `0` | M45 строки 103–118; это fold, не положение стекла зеркала |
| Режим наружного света | `setFunctionValue(0x20040E00, DEFAULT_ZONE, value)` | M45 off `0`, габариты `0x20040E01`, ближний `…02`, AUTO `…03`; не использовать как импульс дальнего |
| Сервисное положение дворников | `0x200C0100` | M45 пишет global `1`, отдельно есть zoned `1,1`; Natro global action. Требуется эксплуатационный допуск автомобиля |
| Auto Hold | `0x20060400` / `IVehicle.SETTING_FUNC_AUTO_HOLD` | Natro конечный каталог и runtime support; не путать доступность настройки с текущим удержанием тормоза |
| Start/Stop | `0x20020100` | M45 и Natro переключают настройку, не запускают/останавливают двигатель |

Источники N1 строки 163–199, 1065–1104, 4340–4364; M45 `mconfig_actions.json`; M103 `MConfigThread.kt:1590–1603` имеет отдельную **шторку панорамы** с `BCM_FUNC_WINDOW_POS, zone 8, 100.0`. Поэтому фраза «100 = открыть/закрыть все окна» неверна: нужна конкретная зона и функция.

**Двери/центральный замок и регулировка сидений**: в текущем извлечённом каталоге Natro нет подтверждённой write-команды. Не выводить её из названия датчика двери. Следующий шаг — связать штатный PA/CB setter с type/access и использующим его штатным экраном; затем отдельное подтверждение обратной связи на конкретной машине.

### Атмосферная подсветка

Natro использует default → global. Enable `0x21051000` int `0/1`; brightness `0x2A010100` float `0–100`; mode `0x200A0200`; effect `0x2A080100`; color `0x2A010200`; theme `0x2A080400`. Источник N1 строки 181–189, 789–825, 1037–1055.

Mode `0x200A0203` свой цвет, `…04` музыка. Effect `0x2A080101/102/103` статичный/градиент/дыхание. Цвета: red `0x2A010201`, orange `…02`, yellow `…03`, green `…04`, indigo `…05`, blue `…06`, purple `…07`, white `…08`, ice `…09`, sunset `…0A`, garnet `…0B`, lime `…0C`, pink `…0D`. Это список клиента Passenger/Natro, не доказательство runtime-поддержки каждого цвета. Отдельный theme-ID имеет значения из семейства **effect** (`0x2A080101`…`106`), поэтому формула `value = functionId + index` в общем случае неверна.

### Лампы чтения и ароматизация — другой API

`car_publicattribute` → `getECarXCarAmbliManager()`:

| Лампа | Read | Write | Код |
|---|---|---|---|
| Передняя левая | `getPA_ReadLightFrontLeft()` | `CB_ReadLightFrontLeft(int)` | **1 = on, 2 = off** |
| Передняя правая | `getPA_ReadLightFrontRight()` | `CB_ReadLightFrontRight(int)` | 1/2 |
| Второй ряд слева | `getPA_ReadLightSecondRowLeft()` | `CB_ReadLightSecondRowLeft(int)` | 1/2 |
| Второй ряд справа | `getPA_ReadLightSecondRowRight()` | `CB_ReadLightSecondRowRight(int)` | 1/2 |
| Все | `getPA_ReadLightAllOnSwitch()` | `CB_ReadLightAllOnSwitch(int)` | **1 = on, 0 = off** |

`getECarXCarAirqlyandfragraManager()` → `getPA_Fragra_LvlReqSts()`, `CB_Fragra_LvlReq(int)`: `0–3` off/low/medium/high. Natro проверяет availability `1/2` и диапазон данных; это клиентский контракт, отсутствие аппаратной ароматизации не исправляется записью другого кода. Источник N1 `GeelyPassengerControlIntegration.java:43–56, 293–345, 355–381, 412–442`. Все эти paths пока доказаны исходниками Natro, а не наблюдаемым срабатыванием у пользователя.

## 4. 360 и парктроники: разобранное различие

Это три разных вопроса: включён ли парковочный ассистент; открыта ли камера; занят ли экран парковочным изображением/карточкой.

| Назначение | API / signal | Интерпретация |
|---|---|---|
| Активация PAC/360 | AdaptAPI `0x23030100` / `587399424` | M45 callback сохраняет состояние `c`; handler 22 делает `set(id, current==1 ? 0 : 1)`; есть автоматические пути set 1 и 0 |
| Включение PAS | AdaptAPI `0x200D0100` / `537723136` | M45 `dm.enable.safety.PAS` пишет default `1`, disable `0`; это не видимость окна |
| Parking distance control status | CarSignal `28995` / `PrkgDstCtrlSts` | До Natro 2.7.7 удерживал паузу при `2/3`; в 2.7.7 только диагностика, поскольку это не доказательство видимости |
| Переключение дисплея | CarSignal `29021` / `SwtDispOnAndOffStsResp` | Natro active при `3`; закрытые `0/8` зависят от пути прошивки |
| Режим изображения | CarSignal `29043` / `VisnImgDispModResp` | fallback active при `1/2`; может запаздывать при закрытии |

**Главная новая находка — установлены две разные аппаратные ветви камеры.** В `sdk_impl/PAS.java:129–240,790–834` выбор определяется `CarSignal29394/carconfig154`:

| Конфигурация | Реальный исполнитель | Контракт |
|---|---|---|
| `3/6/130/132`: внешняя AVM | `CB_VFC_ParkAssiCtrlForHmiCen(1)` → `CarSignalManager.setSwtDispOnAndOffReq(1)`; при желаемом on дополнительно `EvsCameraService.setAVMPropertyOn()` | публичный desired 0/1 сначала сравнивается с `persist.sys.avmon`; при отличии всегда отправляется один и тот же **импульс переключения 1**, а не сырой desired |
| `134`: внутренняя AVM | Binder service `pas`, `IPasService.startOrStopAvm(0/1)` | прямой start/stop; feedback берётся из `IPasServiceCallBack`/`mExternalAVMState` |

Статический маршрут методов дополнительно извлечён: `setSwtDispOnAndOffReq(int)` → property **28708**, area **1**; `CB_VFC_ParkAssiCtrlForHmiCen(int)` → property **32931**, area **1**; оба валидируют `OnOff1`. Это параметры SDK property manager, не готовый сетевой пакет. Полный bytecode и validators сохранены в `camera_route.json`.

У автомобиля пользователя **в сохранённых логах carconfig154=3**, например `status-action-session(2).json`, `/events/469`, sequence470, timestamp1787588199572; то же видно в других сеансах. Следовательно, для исследованной машины применима **внешняя AVM**. Это связывает статическую ветвь с реальной конфигурацией, хотя сам setter в этом исследовании не вызывался. Внутренний Binder `pas` нельзя использовать как универсальный путь KX11.

Getter PAC внешней AVM преобразует `SwtDispOnAndOffStsResp/29021` **1,2,3,4,5 → 1**, всё остальное →0 (`PAS.java:572–589,803`). Текущий Natro считает активным только raw3. Это реальное расхождение семантики: подтверждённые записи объясняют raw3, но пока не объясняют, следует ли паузе уведомлений охватывать raw1/2/4/5. Не менять policy вслепую; связывать эти состояния с фактическим занятием экрана.

MConfig 0.103 закрывает активную камеру повторным `PAC_ACTIVATION=1` (`//hack`), v45 содержит toggle с0/1. Теперь это нельзя объяснять только «разными версиями»: непосредственно подтверждён внешний импульсный маршрут, зависимый от `persist.sys.avmon`, и отдельная внутренняя ветвь. Старый hack без проверки топологии/актуального состояния переносить нельзя; повтор raw импульса может вернуть прежнее состояние. Источники M103 `MConfigThread.kt:1422–1433`; M45 `nfb.java:20–43`, `wht.java:2466–2540`, `fn.java:418–460`; SDK `PAS.disasm.txt`, `avmSwitch`, offsets соответствуют сохранённому DEX.

M45 настройка `disablepas` — отдельная логика: после callback `PAC=0`, при включённой опции `oz`, вызывается `wht.uv(..., 537723136, 0, ...)` — выключение PAS после закрытия камеры. В callback самого PAS печатается `PAS = value`. Источник `nq.java:371–377,563–570`; `wht.java:332`. **Не использовать эту настройку как источник pause/resume уведомлений.**

Историческая политика Natro до 2.7.7: 28995=2/3 удерживал overlay независимо от 29021/29043; затем использовался 29021==3, до первого его значения — 29043=1/2. Источник прежнего исследования N1 `EcarxExternalOverlayPolicy.java:9–52` описывал этот код, а переходы LOG подтверждали состояния сигналов. Они не доказывали видимость изображения во всех случаях. Сообщение пользователя 04.09.2026 о зависании паузы после исчезновения графики опровергло прежнее обобщение; оно заменено NOTIF-009.

### Дополнение 04.09.2026: Natro 2.7.7

Уровень доказательства **IMPLEMENTED + CI**, физическое совпадение с изображением на KX11 пока **OPEN / GATE-046**. Выпуск собран из `c84feb33e9d2d2b90a2d12ca30e6ca466edac7a3`, tree `ea2a0f793101b1fb3b438551393eb1edd97b84f5`; [отчёт сборки и подписи](release-manifests/NATRO-2.7.7.md), [машинный отчёт](release-manifests/NATRO-2.7.7-report.json).

- Парковочная пауза читает список окон штатного ECARX WindowManager: точный владелец `com.ecarx.parking`, основной дисплей 0, тип, `viewVisibility` и пересечение frame с экраном. `PrkgDstCtrlSts` остаётся диагностическим сигналом и больше не удерживает паузу.
- Закрытие подтверждают два свежих снимка отсутствия/скрытия с интервалом 180 мс. Интервал запускает повторный запрос, а не снимает паузу. Произвольного срока удержания или TTL нет.
- Неизвестный результат сохраняет последнее подтверждённое состояние; observer переподключается и повторяет чтение. Повторно возвращённый тот же массив не принимается за новое подтверждение, включая переподключение: исследованный ECARX wrapper возвращает старый массив после скрытого `RemoteException`.
- Камера независимо использует прежнюю семантику 29021/29043; вопрос raw1/2/4/5 остаётся открытым. Парковочное окно и камера объединяются для карточек и системной шторки. Выбранные блокирующие приложения остаются отдельным основанием паузы.
- При аппаратной проверке синхронно сопоставить видео, снимки окон и журнал Natro: закрытие графики при включённых датчиках, два окна, другой дисплей, камера 360, потеря callback/канала и холодный старт. Наличие окна и фактические пиксели ещё требуют этого сопоставления.

Проверяемые исходники данного дополнения (SHA-256 содержимого файла):

| Источник в точном CI-коммите | SHA-256 |
|---|---|
| [EcarxParkingWindowPolicy.java](https://github.com/AGKulikov/Status/blob/c84feb33e9d2d2b90a2d12ca30e6ca466edac7a3/app/src/main/java/dezz/status/widget/EcarxParkingWindowPolicy.java) | `8f91e3ad0a5485951898061c72f5cb0e1a76c68cdd191ed0fbae151a5995eb5d` |
| [EcarxNavigatorWindowObserver.java](https://github.com/AGKulikov/Status/blob/c84feb33e9d2d2b90a2d12ca30e6ca466edac7a3/app/src/main/java/dezz/status/widget/EcarxNavigatorWindowObserver.java) | `46d1785067048b03dfbc64f7d1136a686ce77761f969e82433f5917a512cb5e8` |
| [EcarxExternalOverlayPolicy.java](https://github.com/AGKulikov/Status/blob/c84feb33e9d2d2b90a2d12ca30e6ca466edac7a3/app/src/main/java/dezz/status/widget/car/EcarxExternalOverlayPolicy.java) | `290f6ecf41b0a281c774a599129655106c8d0ff9dd45668d5009f819bd463a68` |
| [WidgetService.java](https://github.com/AGKulikov/Status/blob/c84feb33e9d2d2b90a2d12ca30e6ca466edac7a3/app/src/main/java/dezz/status/widget/WidgetService.java) | `f6bc3493fb349d01d975d17728f5cd436a8f98f25b3a036161b176077c5470e0` |


Что ещё не доказано: однозначная длительность каждого переходного состояния, поведение при потере callback/Binder, старые кешированные значения после смены зажигания, различие отдельных camera/PAS поверхностей в каждой комплектации. Для аппаратной приёмки 2.7.7 нужен совместный журнал `28995+29021+29043`, свежие снимки окон и видео с общей временной шкалой; одно значение `PAC=1` недостаточно.

## 5. Штатное окно климата и системная шторка

**Открытие штатного климата уже имеет конкретный Binder путь:** intent action `ecarx.hvac.app.HvacAppService`, package `ecarx.hvac.app`; interface token `ecarx.hvac.app.IOpenHvacAidlInterface`; transaction `1` / `openHvacMain`, только token, без дополнительных полей, flags `0`, затем `reply.readException()`. Natro проверяет descriptor и использует шестисекундный timeout. Это реализация клиента; «transact accepted» само по себе не является скриншотом открытого окна. Источник N1 `StockHvacPopupClient.java:27–33,145–210`.

**Шторка:** Natro содержит собственные `SystemShade*` классы. Утилита `tools/kx11-shade-component.sh` не знает конкретного штатного компонента; требует точное `ecarx.notificationcenterui/<component>`, сначала проверяет его в package dump, только затем предлагает component disable и обратный enable. Следовательно, по одному наличию этой утилиты нельзя утверждать, что штатная шторка уже корректно отключена на автомобиле. Отдельно требуется снять состав компонентов/окно/gesture ownership и выяснить, что отвечает за свайп сверху. Отключать весь `com.android.systemui` или package шторки вместо одного подтверждённого компонента нельзя выводить из имеющихся доказательств.

## 6. Очередь следующих точечных исследований

| Приоритет | Непонятная функция | Что уже известно | Чего не хватает |
|---|---|---|---|
| 1 | PAC/360 close/toggle на конкретном firmware | SDK внешняя/внутренняя ветви разобраны; у пользователя config3 и внешний импульсный маршрут | свежесть `persist.sys.avmon`, успешный readback/видимость после штатного действия, семантика raw1/2/4/5 |
| 1 | Устойчивая pause/resume при PAS | Natro 2.7.7: парковочное окно, свежие снимки, независимая камера; CI пройден | GATE-046: сопоставление с графикой на KX11, Binder/ignition, длительные/пропущенные callback |
| 1 | Владение системной шторкой | известен package, собственная Natro панель, bounded utility | точный штатный компонент и цепочка жеста; доказательство восстановления |
| 2 | Задний климат/seat ventilation | ID/zone/enum есть в клиентах | runtime supported domain конкретной комплектации |
| 2 | Свет/зеркала в Natro | M45 подтверждает готовые публичные calls | capability/readback; добавить конечные controls только после проверки контракта |
| 2 | Двери/замок/регулировки сидений | API/сигналы нужно связать с рабочим setter | штатный consumer + access/type + обратная связь; не угадывать по PA имени |
| 2 | Подсветка и ароматизация | конечные paths есть; разные кодировки OFF | фактическая поддержка оборудования и enum на машине пользователя |

## Правило для будущей работы

Сначала открыть цифровой каталог и найти точную функцию. Отдельно выписать namespace, id, zone, type, values, evidence, support и способ подтверждения. Для нового неизвестного поведения сначала использовать уже сохранённые исходники и логи. Не повторять сбор тех же данных без конкретного пробела. Изменение клиента считать выполненным после проверки кода; физическое управление считать подтверждённым только по синхронному readback/наблюдению результата на автомобиле.



---

# ECARX AdaptAPI: кузов, окна, сиденья, свет и режимы движения

## Граница доказательств

Источник: `extracted/framework/system_framework/ecarx.adaptapi.jar`, DEX из системной прошивки. Это статическая проверка реализации SDK, а не проверка на подключённом KX11. SDK из сторонних APK не использован: даже одинаковые имена PA/CB между версиями могут иметь разные ID. Считать имеющийся callback доказательством работы оборудования нельзя. Для конкретной машины нужно совместить это соответствие с конфигурацией VHAL, актуальным `FunctionStatus`, разрешениями вызывающего приложения и наблюдаемым ответом машины.

Файлы `.java.txt` созданы DAD для чтения логики; восстановленные типы переменных местами неверны. Авторитетное доказательство инструкций — `.disasm.txt`. В `.annotated.java.txt` добавлены имена числовых констант и цели lambda. `function_routes.json` группирует 110 построенных Adapt-функций по шести модулям, с исходным фрагментом для каждой; массивы PA/CB внутри одного блока не следует автоматически склеивать попарно без учёта зоны.

## Как на самом деле проходит управление

1. `AbsCarFunction.setFunctionValue(functionId, zoneId, apiValue)` выбирает зарегистрированную функцию и `VehicleFunction.getZoneTask(vehicleType, zone)`.
2. Для текущей модели сначала ищется специальная ветка, затем `VehicleType.COMMON`. В `VehicleType.get` число **162 = KX11**, **161 = EX11**. Это не Android display ID и не CAN адрес.
3. `ZoneTask.callSetFunction` вызывает только реально привязанный `onSetFunctionValue`. Если callback отсутствует, результат **ApiResult.INVALID**. Статус `active` сам по себе не делает функцию записываемой.
4. Mapper `Pairs` или отдельная lambda преобразует публичное значение API в низкоуровневый enum. Затем `ECarXCar...Manager.CB_*` проверяет его своим `...isValid` и вызывает `ECarXCarPropertyManagerBase.setIntProperty(commandId, 1, rawValue)`.
5. Возврат `true` из Adapt означает только `ApiResult.SUCCEED` от этого вызова. Подтверждение фактического действия надо получать через отдельно указанный PA/сигнал. **commandId и feedback PA обычно разные.**

`isFunctionSupported` читает свой status task; `getSupportedFunctionValue` возвращает статический либо вычисляемый список. Проверять нужно и статус, и допустимые значения для конкретной зоны. У `setFunctionValue` в этом слое нет предварительного вызова `isFunctionSupported`: потребитель API должен сделать собственную проверку условий. Стандартные AvailabilitySts: 1→active, 2→notactive, 3→notavailable, 4→error; неизвестное значение→notavailable. При `fixStatus(active)` аппаратная доступность этим статусом не доказывается.

Зоны принадлежат разным пространствам имён. Например, `4` — правое переднее сиденье/дверь, но для окон это люк. `16` — переднее левое окно, но второе левое сиденье/дверь. Значение `ZONE_ALL` равно `0x80000000` (Java signed `-2147483648`); overload без явной зоны использует именно его, а не ноль.

## Окна и люк: конкретное соответствие

`BCM_FUNC_WINDOW = 0x21030100` — дискретное управление. `BCM_FUNC_WINDOW_POS=0x21030300` — отдельная custom/float функция позиции.

| Объект | Window zone | CB позиции | Command property | PA позиции | PA доступности позиции |
|---|---:|---|---:|---:|---:|
| Люк | 4 | CB_SunRoofOpenPosnReq | 33197 | 33787 | 33789 |
| Шторка люка | 8 | CB_SunCurtOpenPosnReq | 33198 | 33788 | 33790 |
| Переднее левое | 16 | CB_WinOpenDrvrReq | 33239 | 33837 | 33833 |
| Переднее правое | 32 | CB_WinOpenPassReq | 33240 | 33838 | 33834 |
| Заднее левое | 256 | CB_WinOpenReLeReq | 33241 | 33839 | 33835 |
| Заднее правое | 512 | CB_WinOpenReRiReq | 33242 | 33840 | 33836 |

Позиция не передаётся как произвольный процент: таблица отображает raw 1…26 в 0,4,8,…100%. `convertToWindowSignal(float)`: вход <10 → 0%; от 10 до 100 округляется к шагу 4 через `floor((x+2)/4)*4`; >100 →100%; затем процент переводится в raw 1…26. Неизвестный raw при чтении возвращает **255**, а не реальный процент открытия.

Дискретная функция для боковых окон в non-EX11 ветке переводит API 0→raw1 (закрыть), API1→raw26 (открыть), `WINDOW_HALF=0x21030102`→raw13. У EX11 действует иная ветка, принимающая значения как проценты; **эту ветку нельзя переносить на KX11**. Поддерживаемый список дискретной функции включает 0,1,`WINDOW_OPEN_PAUSE=0x21030103`,`WINDOW_CLOSE_PAUSE=0x21030104`, но поведение паузы реализовано отдельными lambda именно для люка/шторки; боковые окна используют другой mapper. Нельзя назначать одинаковую обработку отпускания всем зонам.

Для люка открытие/закрытие — отдельные `CB_OpenSunRoof_Btn`/`CB_CloseSunRoof_Btn` (commands 33193/33194), для шторки — 33195/33196. Значение 1 имитирует нажатие; соответствующее значение 0 отпускает/останавливает команду. Отдельный наклон люка: `0x21030400` → `CB_SunRoofTiltReq`, command33199, PA33791.

Групповые зоны боковых окон: 48 передние, 768 задние, 272 левые, 544 правые, 816 все четыре. Они выполняют несколько последовательных CB, а успех возвращается лишь при успехе всех. Это **не атомарная транзакция**: общий FAILED не доказывает, что ни одно окно не сдвинулось.

Read-only `BCM_FUNC_WINDOW_CURRENT_POS=0x21030600` использует signal30479 (люк) и30476 (шторка). Read-only `BCM_FUNC_WINDOW_MOVING_STATE=0x21110200` —30477/30475. Не путать желаемую позицию из PA и текущее движение.

## Сиденья

У сидений зарегистрированы длина, высота, наклон подушки, спинка, боковая поддержка, поясничная опора, удлинение подушки, easy ingress/egress, часть функций третьего ряда. Это общий каталог SDK, а не оснащение Monjaro.

| Функция | API ID | Передняя левая zone1: command / availability PA / feedback PA | Передняя правая zone4: command / availability PA / feedback PA |
|---|---|---|---|
| Продольное движение | 0x2d020100 | 32982 /33565 /33566 |32983 /33567 /33568 |
| Высота |0x2d020200|32984 /33569 /33570|32985 /33571 /33572|
| Наклон подушки |0x2d030100|32986 /33573 /33574|32987 /33575 /33576|
| Спинка |0x2d030200|32988 /33577 /33578|32989 /33579 /33580|

Для четырёх перечисленных направлений API enum `...01` и `...02` mapper переводит в raw1/raw2, а API0→raw0 (нейтраль/stop). Это команды движения, не абсолютные координаты и не доказательство «переместить на 1 мм». При реализации удержания нужна явная команда остановки при отпускании/потере фокуса; конкретный допустимый цикл/таймаут должен быть подтверждён штатным клиентом или трассировкой. В этой статической регистрации длительность движения не задана.

`SETTING_FUNC_EASY_INGRESS_EGRESS=0x20170100` использует только zone1: availability33581, callback `CB_EasyInOutDrvrSeatAdjmt`, feedback33582; публичные0/1. Наличие записей второго и третьего ряда не означает наличие моторизованных задних сидений на KX11.

## Зеркала, двери, свет

| Назначение | API | Write callback | Command | Feedback/availability |
|---|---|---|---:|---:|
| Автоскладывание зеркал как настройка |0x20090200|CB_RearMirrorFold_Auto|33035|33644|
| Наклон зеркал при движении назад как настройка |0x20090300|CB_MirrTiltSetg|33036|33645|
| Звуковое подтверждение замка |0x20100300|CB_LockgFbSoundSet|33051|33665|
| Настройка высоты багажника |0x2c010800|CB_ElectricTailgate_PosSetting|33062|33677|
| Follow-me-home |0x20040700|CB_AL_HomeSafeLight|33029|33638|
| Пользовательская кнопка |0x21110100|CB_SelfDefineFuncReq|33063|33679; доступность33680…33685|

Зеркала: `auto folding` — сохранённая настройка, а не доказанная команда немедленно сложить зеркало. Наклон: API0→raw0, DRIVER0x20090301→1, PASSENGER0x20090302→2, BOTH0x20090303→3. Follow-me-home: API30s/60s/90s переводятся **в3/6/9**, не30/60/90. Пользовательская кнопка: API0→raw1,1→2,2→3,3→0,4→4,5→5; доступные функции вычисляются по шести PA.

Багажник нельзя свести к одному универсальному `toggle`. `BCM_FUNC_DOOR=0x21020100`, zone`DOOR_REAR=0x20000000`, проверяет PA33675/33676 и выбирает `CB_ElectricTailgate_Setting` (33060) или `CB_ElectricTailgate_OpenBtn` (33061). Mapper сначала переводит API1→raw1, API0→raw2, `0x21020101`→raw3. В имеющейся lambda есть ветка, возвращающая FAILED при комбинации доступности обоих PA; поведение следует сохранить/проверить по дисассемблеру, а не «починить» угадыванием. Чтение использует PA33678 либо signal30485 в зависимости от доступности. Отдельная высота открытия — совершенно другой callback.

Четыре двери и капот в `BCM_FUNC_DOOR` имеют status=`active` и только read signal30382/30388/30385/30391/30417; setter для этих зон отсутствует. Это не удалённое управление замками дверей.

Левый и правый поворотники `0x21051100/0x21051200` — только чтение signal30421. Его raw0=нет,1=левый,2=правый,3=оба; соответствующие API функции возвращают0/1. Нет `onSetFunctionValue`, следовательно «включить поворотник записью API1» в этих функциях невозможно.

Два особо обманчивых имени:

- `BCM_FUNC_LIGHT_DIPPED_BEAM=0x21050100` фактически пишет `CB_AFSLight_Setting` (33027), PA33636. Этот же callback использует `SETTING_FUNC_LAMP_ADAPTIVE_FRONT_LIGHT=0x20040d00`. Нельзя по первому имени обещать физическое включение ближнего света.
- `BCM_FUNC_POWER_ONOFF=0x21100100` фактически пишет `CB_SS_Activation` (33025), PA33634. В источнике это не доказанная команда выключения питания автомобиля; вероятная семантика start-stop требует сопоставления с PA/штатным UI.
- `BCM_FUNC_DISPLAY_ONOFF=0x21100200`, zone4: API0 стартует `com.ecarx.screensaver` с `android.intent.action.SCREENSAVER`, `isFromPsd=true`. При API1 ничего не делает и всё равно возвращает SUCCEED. Это не симметричный аппаратный выключатель дисплея.

## Режимы движения

`DM_FUNC_DRIVE_MODE_SELECT=0x22010100` → `CB_DM_DriveMode` → command32877, feedbackPA33453. Публичный enum не равен raw:

| Режим | API value | Raw |
|---|---|---:|
| ECO |0x22010101|1|
| COMFORT |0x22010102|2|
| DYNAMIC |0x22010103|3|
| CUSTOM |0x22010140|4|
| OFFROAD |0x22010113|5|
| ADAPTIVE |0x22010116|6|
| PURE |0x22010106|8|
| HYBRID |0x22010107|9|
| POWER |0x22010108|10|
| SNOW |0x22010109|11|
| SAND |0x2201010d|12|
| MUD |0x2201010a|13|
| ROCK |0x2201010b|14|

Эти13 режимов — общий возможный список. `getSupportedDriveMode` включает только те, у которых соответствующий PA не `notavailable`. Наличие enum SPORT_PLUS/преобразования raw7 не означает, что его можно задать через эту функцию: он не включён в write mapper и список13. Отдельные функции с ID самих режимов в `buildFunctions` используются для статуса доступности и не имеют setter.

Пользовательская настройка силовой установки дополнительно зависит от signal29337 (128→ECO/COMFORT/SPORT;3→PURE/HYBRID/POWER). Подвеска — от PA33452 и `carconfig58`:1→3 варианта,3→4 варианта, прочее→пустой список. Отдельная настройка усилия рулевого управления содержит override **EX11**, использующий другой PA/callback и набор значений. KX11 попадает в COMMON, а не EX11.

## Что пока не установлено

- Какие из110 зарегистрированных Adapt-функций разрешены и реально реагируют именно на автомобиле пользователя, с текущей региональной комплектацией и прошивкой.
- Боковые окна: значение pause в перечне поддержки и его фактическая реализация в non-EX11 mapper не согласованы; отдельно подтвердить штатной трассой, не отправлять enum наугад.
- Немедленное моторное складывание/регулировка зеркал: найденные здесь методы задают настройки; полноценный motor-control route не подтверждён.
- Ограничения скорости/передачи/дверей для моторизованных элементов; длительность/повтор команды сиденья; прекращение движения при разрыве Binder.
- CB→PA подтверждение не гарантирует физическое перемещение; SDK callback результат и наблюдаемое состояние фиксировать раздельно.
- Круиз/лимитер этим разделом не разобран; нужен отдельный ADAS/PWR/QNX анализ. Общие drive modes их не заменяют.

## Минимальное правило использования в Natro

Для каждой пользовательской функции хранить `firmwareHash + vehicleType + module + functionId + zoneType/zoneId + apiValue enum + command route + statusPA + feedbackPA/signal`. Показывать управление только при доказанном write route, допустимом runtime-статусе и соответствии VHAL; после действия проверять обновление правильного feedback, отдельно от возврата SDK. Для неразобранной записи интерфейс должен оставаться диагностическим чтением. Не переносить ни IDs, ни raw enum, ни зоны между разными SDK по сходству имён.



---

# Geely KX11: круиз, лимитер, QNX и SPI — повторная проверка первичных материалов

Дата разбора: 2026-09-04. Работа выполнена офлайн с сохранёнными пользователем архивами, логами, PCAP и ELF. Никаких команд автомобилю не отправлялось. Цель этого раздела — дать проверяемые правила разработки, а не объявить неизвестные функции раскрытыми.

## Главные выводы

1. **Поддерживаемая команда SET/RES/MAIN/+/− круиза или лимитера со стороны Android пока не найдена.** Это подтверждается не только отсутствием реакции: в полученном нативном исходящем конвертере все шесть ранее рассматривавшихся свойств ведут в ветвь, обнуляющую IPCP service id и не создающую командный payload.
2. **Наблюдение за активностью продольного ассистента работает.** Повторный разбор сырых PCAP воспроизводит переходы 2→3 и 3→2 в ASDM, service `0x001F`, method `0x0056`, payload byte 2. Поздний архив 15 августа подтверждает три цикла G-Pilot. Полученное состояние нельзя подменять командой нажатия кнопки.
3. **Доступ к QNX через qconn уже был успешно получен 15 августа.** Пытаться заново объяснять старое отсутствие TCP/514, предлагать rsh либо ловить окно загрузки для уже полученных файлов не требуется. Реальные пути — `/usr/bin/cluster_controller` и `/bin/sc_qnx_vip_proxy`; старые предположения про `/proc/boot/...` уступают полученным файлам.
4. **`cluster_controller` нельзя считать универсальным контроллером приборной панели по имени.** Реальный ELF описывает IHU IPCL 2.2, обмен через `/dev/spi4`, сохранение 125-байтной структуры из 89 полей в shared memory. Это конкретный набор дверей, PDC/AVM, скорости, колёс, света, окон, питания и времени. В нём нет именованных полей круиза или лимитера.
5. **`sc_qnx_vip_proxy` также не является доказанным каналом круиза.** Его подтверждённые функции — heartbeat, питание/выключение, RVC, синхронизация времени, health manager и USB update.

## Как читать доказательства

`CQ1`…`CQ13` разрешаются через `sources.json`: там сохранены исходные имена, Library/file ids, размер, SHA-256 архивов и локальный путь. Пути ниже указаны **внутри архива после его верхнего каталога**. Адреса ELF — виртуальные адреса относительно образа, а не адреса текущего процесса автомобиля. Смещения строк `strings -t x` — файловые смещения строк. Эти две системы адресов не смешивать.

| Источник | Что реально использовано |
|---|---|
| CQ1 `KX11-Cruise-Trace-20260809-093747.zip` | Сырые PCAP шести действий, идентификатор владельца UDP socket, маркеры |
| CQ2 `KX11-Cruise-Trace-20260809-101433.zip` | PCAP повторного MAIN ON/OFF и лимитера |
| CQ3 `KX11-QNX-CAN-Inventory.zip` | Qconn handshake/metadata, полученные QNX ELF, CAN-инвентаризация |
| CQ4 `KX11-QNX-Deep-Evidence.zip` | Реальный `cluster_controller`, DWARF, запуск QNX и его адрес, proxy ELF |
| CQ5 `KX11-QNX-IPCP-Evidence 2.zip` | Android VHAL converter/implementation ELF, текущие CarPropertyConfig |
| CQ6 `KX11-VP-Action-Evidence-20260815-190324_83890.zip` | Raw VP PCAP и три цикла G-Pilot с пользовательскими маркерами |
| CQ7 `KX11-VP-Firmware-Evidence.zip` | Инвентаризация полученных образов/фрагментов; это не полный образ всех ECU |
| CQ8 `KX11-QNX-Gap-Evidence-20260815-185143.zip` | Инвентаризация QNX/VM/IO; не найден готовый API круиза |
| CQ9 `KX11-Raw-Ethernet-Evidence-20260815-135547_77986.zip` | Инвентаризация сетевого захвата; самостоятельная расшифровка всех потоков не завершена |
| CQ10 `KX11-Research-Agent-v1.5.6-Update.zip` | Существующий исследовательский агент и его история; не доказательство состояния автомобиля |
| CQ11–CQ13 action-session logs 8–9 августа | Первичные capability/baseline строки, прочитаны окна начала сеансов |

`KNOWN_FINDINGS.txt` использован только как указатель к старой работе. Ни одна гипотеза не становится подтверждением от повторения в этом файле или в коде сборщика.

## 1. Android: доступные наблюдения и тупиковые команды

В CQ11 `status-action-session(6).txt`, строки 5–8, функции AdaptAPI `SPEED_LIMITATION`, `SPEED_CONTROL`, `SPEED_LIMITATION_MODE`, `SPEED_CONTROL_MODE` имеют `notavailable`, текущее значение `255`, `write_enabled=false`. Записи соответствуют 2026-08-09 08:35:58. Аналогичный результат есть в CQ12/CQ13 накануне. Это ограничение проверенной прошивки, а не доказательство невозможности для всех ECARX/Geely.

| Имя | CarSignal ID | VHAL property | Наблюдение/доступ |
|---|---:|---|---|
| `AsyALatIndcr` | 28916 | `0x214070F4` | Состояние поперечного ассистента, READ |
| `AsyALgtIndcr` | 28917 | `0x214070F5` | Состояние продольного ассистента, READ; baseline 2 |
| `TiGapSetForLgtCtrl` | 29024 | `0x21407160` | Установленный интервал, READ; baseline 3 |
| `SteerWhlBtnPsd` | 30469 | `0x21407705` | READ; имя кнопки не делает свойство входом команд |
| `AdjSpdLimnSts` | 31354 | `0x21407A7A` | READ; baseline −1, Invalid |
| `CrsCtrlrSts` | 31363 | `0x21407A83` | READ; baseline −1, Invalid |

Первичный конфиг: CQ5 `android/car-service.txt`, `TiGapSetForLgtCtrl` строка 1475, `AsyALgtIndcr` 1782, `SteerWhlBtnPsd` 2633, `AdjSpdLimnSts` 3598, `CrsCtrlrSts` 3735. В строках `mAccess=1`; это конфигурация read-only. CQ11 baseline: строки 70, 72, 78, 79. Не отображать `−1`/`255` как реальное состояние автомобиля.

### Нативное доказательство отсутствия исходящего кодирования

Источник CQ5: `android/files/ipcp-vhal-exact/65b79b2a691b-vhal_v1_0_net_impl-lib.so`, SHA-256 `b6feed82f777bfa8773c03b78c1f17038e122f492ef85126c095354a29c16756`. Он побайтово совпадает с экземпляром из отдельного vendor-native архива, проверенного параллельно.

Функция `UtilsVehicleValue2IPCP::convertVehicleValue2Ipcp(VehiclePropValue)` находится по VA `0x19C808`. Она читает property из входной структуры на `0x19C838`, затем выбирает обработчик по таблицам.

| Property | Таблица VA | Индекс | Выбранная ветвь VA |
|---|---|---|---|
| `0x214070F4` | `0x250274` | `0xF4` | `0x1A0FB8` |
| `0x214070F5` | `0x250274` | `0xF5` | `0x1A0FB8` |
| `0x21407160` | `0x250274` | `0x160` | `0x1A0FB8` |
| `0x21407705` | `0x250274` | `0x705` | `0x1A0FB8` |
| `0x21407A7A` | `0x2529D8` | `0x3D` | `0x1A0FB8` |
| `0x21407A83` | `0x2529D8` | `0x46` | `0x1A0FB8` |

Ветка содержит `0x1A0FB8: strh wzr, [x19]`, затем `b 0x1A3520` и выход. Точное утверждение: **обнуляется service id; команда для этих свойств не кодируется**. Старую формулировку «service и method нулевые» не повторять без дополнительной проверки инициализации результата.

Сопутствующий CQ5 `510e2264ae3d-vendor.ecarx.xma.automotive.vehicle_1.0-impl-lib.so` содержит `EcarxIpcpComm::queueTxMsg` VA `0x134EE8` и строку `convert vehicle value failed, Invalid service id` по файловому смещению `0x13F91D`. Подробный артефакт проверки: `vhal_switch_audit.json`, `convert_out.disasm.txt`.

**Правило разработки:** не пытаться «разрешить» запись снятием UI-блокировки или послать в эти READ-свойства значения 2/3. Это не реализует отсутствующий транспортный конвертер. `CB_ASY_ACCandTSR`/настройки ассистентов, даже если writable, нельзя выдавать за SET/RES/MAIN.

## 2. Что действительно видно в сети

Из CQ1/CQ2/CQ6 повторно прочитаны сырые PCAP, независимо от старых summary. Парсер `analyze_pcaps.py` только читает локальные файлы. Результат `pcap_reanalysis.json` хранит номер пакета, timestamp, направление, группы и изменения.

Подтверждён двусторонний UDP поток:

`Android/IHU 198.18.34.15:50335 ↔ AP/VP peer 198.18.34.1:50500`.

**Не называть peer `.1` QNX-хостом без отдельного доказательства.** Полученный QNX qconn-хост находится на `.2`, его `startup.sh` и vsomeip config это подтверждают. Название «AP/VP» использует Android VHAL implementation (`ApVpHandler`, `EcarxIpcpComm`). Источник `IPCHubAdapter` из старых обсуждений в проверенном implementation ELF по имени не подтверждён; использовать доказанное имя `EcarxIpcpComm`.

| Захват | Реальный результат |
|---|---|
| CQ1 `actions/06-CRUISE_MAIN/someip.pcap` | Пакет 686, 06:40:52.756296 UTC: ASDM head `0002020000000102`; пакет 692, 06:40:52.796276: `0002030000000102`; byte 2 изменился 2→3 за 39.980 мс между двумя пакетами |
| CQ2 `actions/02-MAIN_OFF_CONFIRM/someip.pcap` | Пакет 708, 07:15:15.475036 UTC: 3; пакет 714, 07:15:15.501869 UTC: 2; интервал 26.833 мс |
| CQ2 `actions/01-MAIN_ON_CONFIRM/someip.pcap` | Один ASDM кадр: пакет 757, 07:15:00.085148 UTC, byte 2=3. Переход 2→3 внутри этого одного файла отсутствует, так как исходного кадра 2 там нет |
| CQ1 `CRUISE_MODE_SELECT` | Изменяется byte 1 (1/2), byte 2 остаётся 2. Это не отдельная команда SET/RES |
| CQ1 `LIMITER_SELECT`, `PLUS`, `MINUS`, `CANCEL`; CQ2 три limiter-действия | В этих PCAP нет ASDM `0x001F/0x0056` кадров. Отсутствие таких кадров не доказывает отсутствие событий на других шинах |

Период 39.980/26.833 мс — **между сетевыми кадрами**, не измеренная задержка от физического нажатия. Пользовательский cue и реальное нажатие не совпадают точно.

В CQ6 `capture/vp-channel.pcap` поздние три включения и выключения подтверждены отдельно:

| Цикл | Active=3, UTC / пакет | Standby=2, UTC / пакет |
|---|---|---|
| 1 | 16:04:39.192526 / 5549 | 16:05:07.099171 / 8605 |
| 2 | 16:06:07.043657 / 15447 | 16:06:33.591983 / 18533 |
| 3 | 16:07:12.386924 / 22833 | 16:07:36.078914 / 25429 |

Пользовательские маркеры `markers/actions.tsv` называют эти действия `GPILOT_ENABLE`/`GPILOT_DISABLE`. **Все `ACC_TSR_ENABLE/DISABLE` в этом архиве помечены SKIPPED**. Нельзя распространять результат трёх G-Pilot циклов на проверку ACC/TSR-настройки.

Исходящие ненулевые payload-пакеты записаны в `pcap_reanalysis.json`; ряд групп повторяется в фоне или других действиях. Устойчивая причинная команда кнопки из них не выведена. ACK статуса не является командой управления.

## 3. QNX: уже полученные реальные объекты

CQ3 `qconn/broker-info.json` содержит greeting hex `51434F4E4E0D0A` (`QCONN\r\n`) и поля:

| Поле | Значение |
|---|---|
| OS / SYSNAME / RELEASE | `nto` / `QNX` / `7.0.X` |
| ARCHITECTURE / ENDIAN | `aarch64le` / `le` |
| MACHINE | `SA8155_ADP_Star_v1.0.0_UFS_NORMAL` |
| QCONN_VERSION | `1.4.207944` |
| VERSION | `2022/02/15-11:36:20EST` |

CQ3 `RESULT.json`: endpoint `198.18.34.2:8000`, `SUCCEEDED`, 5,206,843 байта полученных файлов, `failures=[]`. Манифест фиксирует чтение `sc_qnx_vip_proxy` 2026-08-15 07:53:29 UTC. Проверка SHA-256 локальных ELF против `.kx11.json` прошла; `hash_validation.json` хранит результаты.

CQ4 `qnx/files/scripts/startup.sh`: строка 942 задаёт `emac0 198.18.34.2/16`; строки 973–975 переходят в `/usr/bin` и запускают `cluster_controller`; `qnx/files/etc/vsomeip.json`: строка 2 содержит тот же QNX unicast `.2`.

| Полученный объект | Размер / SHA-256 | Подтверждённое назначение |
|---|---|---|
| `/usr/bin/cluster_controller` | 3,916,064; `d9b7573cf3933d5a58f6c6132b1f76902f52ea108dadb91d5b76a59a474273d8` | IPCL/SPI → shared memory; см. ниже |
| `/bin/sc_qnx_vip_proxy` | 335,440; `c367be16ebdc7da9e55bf6575cfceb8f4a9f900d5146ef743d0d0b6527513d55` | Питание, heartbeat, health/RVC/time/update |
| `/bin/can_driver` | 18,360 | Бинарник QNX CAN resource manager, содержит `/dev/can0` и `/dev/spi9`; наличие файла не доказывает работающий маршрут на этом авто |
| `/etc/firmware/mpc5746c_firmware.elf` | 2,125,940; `04f1ab0f659e147b715de6cbdbdd4edcaf738621b8eb78246df1637a88c0d832` | Реальный ELF32 big endian PowerPC, entry `0x1000000`; по имени/типу не установлена роль в основном круизном контуре |

Старые отказы rsh/пустой `/proc/boot/...` не отменяют более поздний успешный qconn и точные полученные пути. В найденном наборе есть Research Agent **v1.5.6**; v1.1.9 нельзя называть последней найденной версией. Наличие пакета v1.5.6 не доказывает, что именно он сейчас установлен у пользователя. Не запускать старые collector/agent-скрипты автоматически только потому, что они попали в архив.

## 4. Восстановленная часть SPI/IPCL

Источник CQ4 `qnx/files/usr/bin/cluster_controller`, содержит символы и DWARF. Основные точки:

| Символ | VA | Смысл по прочитанному коду |
|---|---|---|
| `IPCLModule::spi_handle()` | `0x52AB0` | Обмен SPI; строки состояния no_sync/idle/synced и ошибок CRC |
| `IPCLModule::spi_transfer(int)` | `0x53800` | SPI передача |
| `IPCLModule::parsePayload()` | `0x53CF0` | Разбор полученных payload |
| `IPCLModule::savePayloadToMA(payload&)` | `0x54478` | Сохранение входного набора в shared memory MA |
| `IPCLModule::packPayload()` | `0x55D14` | Формирование ограниченного исходящего набора OA |
| `IPCLModule::saveSettingsToMA(settings&)` | `0x55C90` | Входная настройка `AVMThemeMod` |

Строки бинарника: `/dev/spi4` file offset `0x697E0`; `IHU IPCL Ver 2.2` `0x63FB0`; `SPIPROTOCOL::check_frame` и ошибки header/CRC/counter `0x64240`–`0x642D0`. Проверяются счётчик, CRC и состояние синхронизации; произвольное повторение payload без анализа этого состояния не является корректным клиентом.

DWARF описывает `payload` в `ma.h:73`, размер **125 байт, 89 полей**. Полная таблица хранится в `cluster_payload.tsv`; первичное дерево DWARF — `cluster_structures.json`. Это смещения структуры, не CAN IDs и не гарантированные смещения кадра Ethernet.

| Поле | Смещение структуры | Связь с функцией автомобиля |
|---|---:|---|
| `DoorDrvrSts`, `DoorLeReSts`, `DoorPassSts`, `DoorRiReSts` | 0–3 | Двери |
| `DrvrAsscSysSts` | 4 | Статус ассистента; не команда круиза |
| `GearLvrIndcn` | 9 | Передача |
| `PinionSteerAgGroupPinionSteerAg1` | 43 | Угол рулевого механизма; отдельный quality flag |
| `PrkgDstCtrlSts`, `PrkgEmgyBrkSysSts` | 53, 54 | Парктроник / аварийное торможение при парковке |
| `VehSpdLgtA`, `VehSpdLgtQf` | 58, 61 | Скорость и её качество |
| `WinPosnStsAtDrvr` … `WinPosnStsAtReRi` | 90–93 | Положение окон |
| `PrkgDstCtrlSts1` | 97 | Второе именованное состояние PDC |
| `VehModMngtGlbSafe1UsgModSts`, `CarModSts1`, `EgyLvlElecMai` | 100, 101, 102 | Режим использования / автомобиля / энергия |
| `AVMSwt` | 103 | Состояние AVM switch |
| `PdcMuteBtnSts1` | 114 | Состояние кнопки mute PDC |
| `IndcrSts` | 124 | Индикаторное состояние; семантику значений отдельно доказывать |

В `parsePayload` VA `0x53E04` выбирается type `0x96`, затем проверяется big endian opcode `1`; полученные данные копируются в `payload` и вызывается `savePayloadToMA` по `0x53F24`. Другие подтверждённые ветви:

| Type / opcode | Результат |
|---|---|
| `0x01 / 0x0001` | `settings` → `AVMThemeMod` |
| `0x03 / 0x0001` | `carconfig`, 264 байта → MA и сохранение конфигурации |
| `0x07 / 0x0009` | `FanFunction` → `FanCurentStatus` |
| `0x99 / 0x0001` | `RoutineControl` → `PA_306D_Roution` |

Это тип/opcode внутренней структуры IPCL, **не готовые байты команды в автомобиль**.

Исходящий `packPayload()` разрешён по GOT relocations и символам (`cluster_pack_fields.json`): `OA_MonrSysSts1`, `OA_PdcLoMuteBtnReq`, 29 `OA_Dtc...`, `OA_CB_306D_Roution`, `OA_heartBeatStatus`. Здесь не обнаружено `DrvrCrs...`, `CrsCtrl...` или `Limiter`-поля. Весь список имён сохранён. Это существенно сужает старую гипотезу «найдём cluster_controller и получим управление круизом»: изученный SPI-канал ориентирован на конкретные статусы и диагностику IHU, его полноту относительно всех транспортов автомобиля утверждать нельзя.

`sc_qnx_vip_proxy` по первичным символам имеет `onRecvHealthMenagerHeartBeat`, `onRecvUsbupdateReq`, `onRecvRegRvcEvent`, `onRecvLocalTimeSyncEvent`, `sendEvent(android_state)`; строки `PowerIHU`, GPIO и `SHUTDOWN_PREPARE`. Название VIP не даёт оснований посылать через него команды продольного управления.

## 5. Ошибки прежнего подхода, которые больше не повторять

- Не смешивать **статус**, **пользовательскую настройку**, **сырую кнопку** и **исполнительную команду ECU**. Название свойства и реакция индикатора недостаточны для переноса между этими уровнями.
- Не использовать `Carmod/Tr15` из PWR как единственное доказательство запущенного двигателя. Первичные значения двигателя/скорости и временная привязка требуются отдельно. Старый вывод о конкретных 1500 об/мин здесь не переутверждается без соответствующего полного окна.
- Не считать отсутствие ASDM payload отсутствием нажатия. Часть действий видна приборке, но не выбранному Android потоку.
- Не называть весь материал CQ7 полным firmware dump всех доменов: он содержит разные блоковые фрагменты и VM images, а также крупные нерелевантные ресурсы; MCU/ECU ownership нужно устанавливать по манифесту и коду.
- **Не читать `/proc/net/can/*` без отбора.** CQ3 `android/passive-interface-inventory.txt` реально содержит чтение `/proc/net/can/reset_stats` и ответ `Scheduled statistic reset #1.` Даже это чтение изменило счётчики. Следующие нули `stats` не являются историческим доказательством отсутствия CAN. Отсутствие net-interface типа 280 и пустые receive lists — отдельные наблюдения.
- Не запускать `canflasher`, `MercuryFlasher`, диагностические routine controls, запись shared memory, device nodes или прошивку для проверки догадки. Статический объект/символ не равен безопасному публичному API.
- Не повторять rsh/boot-window циклы и не создавать новый сборщик для уже полученных объектов. Продолжать существующую доказательную базу и существующий Research Agent только в рамках явно согласованной задачи.

## 6. Остаточные вопросы и точный следующий предмет исследования

| Неизвестное | Чего именно не хватает | Что уже исключено/получено |
|---|---|---|
| Где рождается штатное событие MAIN/SET/RES/+/−/LIMITER | Конкретный ECU/MCU-владелец, полная входная схема кнопок и production chain до продольного контроллера | Android input/AdaptAPI гипотезы не дали команду; ASDM статус наблюдается |
| Можно ли запрашивать круиз из IHU | Поддержанный writable property и его полный конвертер/получатель либо штатный клиент другого сервиса | Шесть READ свойств доказательно не кодируются исходящим VHAL |
| Чем является peer `198.18.34.1` | Первичная привязка MAC/IP к процессу/домену и его образу, а не название из прежнего отчёта | QNX `.2` подтверждён; `.1:50500` — реальный VP peer Android |
| Содержит ли иной SPI/VIP маршрут кнопки/лимитер | Схема другого канала и точная связь с пользовательскими маркерами | Полученный `cluster_controller` `/dev/spi4` уже разобран частично; его payload 89 полей не содержит нужной команды |
| Реальная роль `mpc5746c_firmware.elf` | Связь с запускаемым firmware/конфигом железа и маршрутом CAN, затем извлечение нужного протокола | Реальный PowerPC ELF получен; имя `can_driver` или `mpc5746` недостаточно |
| Как меняется установленная скорость лимитера | Сигнал и шкала значения, сопряжённые с визуальным изменением и несколькими повторениями | `AdjSpdLimnSts=-1` нельзя выдавать за найденное состояние |

Самый полезный следующий шаг — **привязать домен VP `.1` к уже имеющимся образам/конфигам и искать реализацию входа кнопок там**, а не снова опрашивать те же READ свойства Android или считать `/usr/bin/cluster_controller` универсальным решением. До такой привязки честный статус функции — «наблюдение ASDM подтверждено; программное управление круизом/лимитером не установлено».



---

# Приборка, HUD, дисплеи и мультимедиа Geely KX11 / ECARX

Дата повторного разбора: 2026-09-04. Область применимости — конкретная головная система из пользовательских дампов июля–сентября 2026 года. Идентификаторы и геометрия не объявляются универсальными для всех прошивок Geely. Ничего не отправлялось в автомобиль, APK не собирался.

## Что теперь установлено точнее

1. **HUD и Android-область приборки используют один displayId=2, но разные прямоугольники.** Display 2 имеет 1920×1080 и 30 Гц. Android-страница приборки при штатном режиме размещения занимает верхние 1920×720. Плоскость HUD в текущей реализации Natro — [0,720]–[728,910], то есть 728×190. Нельзя приравнивать весь displayId=2 к поверхности только одного устройства.
2. **Параметр `android.activity.SplitScreenShownPosition=0` действительно меняет доступную Activity геометрию.** Тест F даёт decor 1920×720; тест K3 без этого параметра даёт decor 1920×1080. Это подтверждено first layout, layout через 300/1000 мс и нулевыми insets. Это сильнее прежней догадки, что Android «всегда имеет только 720 пикселей». Но полноэкранный Activity сам по себе не подтверждает исчезновение штатных крыльев и может затронуть область HUD.
3. **Вывод, что остановка `com.ecarx.dimmenu` доказанно не влияет на крылья, прежним тестом не обоснован.** В тесте I ручная метка поступила после автоматического восстановления dimmenu. Тест загрязнён таймером. У теста J остановки HUD отсутствует синхронная ручная метка результата. Вопрос владельца крыльев остаётся открытым.
4. **Успешный возврат HUD API не равен смене физического HUD.** CB33278 возвращал SUCCEED и PA33937 менял dataValue, но availability был `invalid`; независимый PA_HUD_DispModSet продолжал показывать Active/IntellDrv. CB33284 также возвращал SUCCEED, а feedback33943 оставался 0.
5. **Найдены конкретные UI-зависания 8–9,8 секунды в Natro.** Два — fsync из синхронного SharedPreferences.commit при запуске HUD/приборки; третий — загрузка иконки в getView на main thread. Это не предположение о «медленной шине автомобиля».
6. **Текущая метрика `input→dispatch` не измеряет полную задержку кнопки руля.** Natro записывает input=SystemClock.uptimeMillis уже внутри Accessibility callback вместо event.getEventTime. Задержка до callback, включая заблокированный main looper, выпадает из измерения.

## Правила доказательности для этой подсистемы

| Уровень | Что означает | Чего не доказывает |
|---|---|---|
| Код / SDK | Символ, сигнатура или алгоритм существуют | Функция доступна на автомобиле |
| API accepted | Возврат SUCCEED/true или отправка Binder без исключения | Физическое действие завершилось |
| Подтверждённое чтение | Есть валидный feedback/Callback с изменением | Причину изменения без временной привязки |
| Подтверждённый UI | Activity создана на требуемом display, известны bounds/layout | Физически отображаемую QNX-композицию или отсутствие крыльев |
| Подтверждено на экране | Синхронная ручная метка/видео внутри изолированного воздействия | Эффект после перезагрузки, на другой прошивке |

`-1`, `notavailable`, `invalid`, null и значения-заглушки нельзя подменять состоянием OFF. Сырой `0` тоже требует проверки валидности и единиц. Пакет `com.ecarx.hud` — не вся физическая цепочка вывода HUD; наличие/отсутствие Android Activity не доказывает отключение проектора.

## Дисплеи и композиция

По dumpsys в HUD Lab 22:01, строки 2995–3037:

| local / display | Режим | Частота | Логическая density | Touch | Доказанная роль |
|---|---:|---:|---:|---|---|
| local:0 / 0 | 1920×720 | 60.000004 Гц | 160 dpi | INTERNAL | Основной Android экран; HUD Lab и launcher Activity видны здесь |
| local:1 / 1 | 1920×720 | 60.000004 Гц | 213 dpi | NONE | Отдельный HDMI-выход; физическую роль не выводить только из имени |
| local:2 / 2 | 1920×1080 | 30 Гц | 320 dpi | NONE | Совмещённая плоскость Android DIM/HUD, Presentation-capable |
| local:3 / 3 | 1920×720 | 60.000004 Гц | 160 dpi | EXTERNAL | Отдельный HDMI-экран; в дампе работает dd.monjaro.screensaver |

У display 2 FLAG_PRESENTATION, FLAG_OWN_CONTENT_ONLY, FLAG_SECURE, FLAG_SUPPORTS_PROTECTED_BUFFERS; в тестах также public flags=0xb и state=2/ON. `dumpsys display` для local:2 сообщает layerStack=2. Не выбирать дисплей по позиции в массиве `getDisplays()`: в Natro `HudDisplaySelector` выбирает точный id=2 и при его отсутствии ждёт. Не переносить найденные числовые IDs на неподтверждённую прошивку без проверки fingerprint и набора дисплеев.

`#2` в имени SurfaceFlinger слоя — часть имени/счётчик, а не достаточная привязка к display 2. Привязку доказывают поля layerStack, DisplayInfo и parent; отдельные выводы старых трасс содержат `Display Root#2` с layerStack=1. Поэтому имя слоя отдельно не является надёжным идентификатором физического выхода.

В базовом состоянии K3:

- `com.ecarx.hud/.hud.HomeActivity`: task bounds [0,720]–[728,906]. Это 728×186 task bounds; не смешивать с отдельным буфером HUD 728×190 или Natro safe plane 728×190.
- `com.ecarx.dimmenu/.MainActivity`: [728,720]–[1568,1032], freeform.
- Видны `ecarx_daemon_OverlayDisplay#0..4`, включая активную RGBA поверхность 1920×720 с очень высоким z. Наличие surface не устанавливает, какие её пиксели являются крыльями.
- Нативные безымянные слои, OEM overlay и Android task сосуществуют. Удаление одной Activity не позволяет объявить всю графику «нарисованной QNX».

Текущий `HudViewportPolicy.java` фиксирует: displayId=2, layerStack fallback=2, full surface1920×1080, editor1760×720, HUD safeLeft=0, safeTop=720, safeWidth=728, safeHeight=190. Это контракт текущего Natro, со ссылками в исходнике на mHUD6.1. Прямое поведение mHUD APK в этом подразделе отдельно не декомпилировалось.

## Запуск своей страницы на приборке

Сигнатуры подтверждены текущим Natro и последовательностями в оригинальных логах:

```java
DimInteraction.create(context).getDimMenuInteraction()
IDimMenuInteraction.switchNaviMode(int mode)
IDimMenuInteraction.getNaviMode()
DIMProtocolManager.getInstance(context)
DIMProtocolManager.sendMessageToDIM(byte, byte, byte, byte[])
ActivityOptions.makeBasic().setLaunchDisplayId(2)
```

Имя первого класса — `com.ecarx.xui.adaptapi.diminteraction.DimInteraction`; менеджера протокола — `ecarx.dimprotocol.DIMProtocolManager`. Natro вызывает их reflection. Сами названия DIM, opcode, service/field в обозначении `(2,8,8,[1])` не следует расширять до выдуманного описания транспорта без исходника SDK.

| Воздействие | Параметры | Подтверждение | Ограничение |
|---|---|---|---|
| Навигационный режим DIM | switchNaviMode(3) | true, затем getNaviMode=3 | Это режим DIM, не HUD ProfileTransfer mode3 |
| Режим DIM2 | switchNaviMode(2) после запуска F | true, readback=2 в H | Визуальное значение режима не определено этим логом |
| Возврат DIM | switchNaviMode(1) | true | Независим от закрытия/остановки Activity |
| Протокольное пробуждение | sendMessageToDIM(2,8,8,new byte[]{1}) | OK в тестах | Нет отдельного ACK физического DIM |
| Тестовый возврат протокола | (2,8,8,[0]) | OK | В MConfig0.103 для ветви возврата используется [1]; это разные реализации, не единый универсальный рецепт |
| Запуск Activity | MAIN + NEW_TASK + display2 + windowingMode5 + SplitScreenShownPosition0 | onCreate/onResume, decor1920×720 | Проверен на отдельном пакете ClusterProbe |
| K3 без SplitScreenShownPosition | Остальная подготовка F сохранена | onCreate, decor1920×1080; NaviMode3 | Ручного визуального результата о крыльях нет |

Историческая работающая последовательность F в HUD Lab: mode3 → ожидаемая пауза100мс → DIM[1] → ожидаемая пауза200мс → три force-stop **только тестового пакета** с паузами50мс → новый task. Это описание проведённого теста, не рекомендация трижды force-stop Natro или заводские приложения. Реальные интервалы логов больше заданных пауз из-за исполнения и диагностики. Ни necessity трёх остановок, ни оптимальность пауз не доказаны A/B-сравнением.

В MConfig0.103 `KeysConfigReceiver.kt:156–220` после mode3 и DIM[1] отправляет явный broadcast `action.RESTART` пакету `ru.monjaro.helper` с extras `packageName`, `packageActivity`, `displayId=2`. Другая ветвь отправляет `action.START`. Разделять внешнего владельца перезапуска и само перезапускаемое приложение: приложение не может надёжно продолжить свою цепочку после собственного force-stop.

В Natro HEAD `InstrumentDisplayLauncher` есть последовательная очередь `instrument-dim-launch`, паузы100/200мс, до10 попыток появления display через1500мс, запуск NavigationHudEndpointService перед handoff. Это реализация HEAD, не доказательство, что она присутствовала в APK из более раннего лога. При доставке необходимо хранить и сравнивать commit/version установленного APK.

## Повторный запуск после обновления Natro 2.7.7 — 05.09.2026

Новые наблюдения относятся к пользовательскому KX11 и не меняют таблицу display/zone/ID.
В `status-widget-debug(20260905-113110).txt` (SHA-256
`f1dbe32dd42f62ac3e70211da75453c7bc0865ef6ea525b342a944571fd0c6c0`)
первый HUD attach 2.7.7 происходит в 14:28:00.149. Cluster lease 1920×720 появляется
только в 14:29:22.748 после SettingsHubActivity, attach — 14:29:23.017.
Это подтверждает раздельную готовность поверхностей: работа HUD не доказывает запуск DIM.
В host-пути WidgetService отсутствовал `InstrumentDisplayLauncher.reconcileAutomatic`;
его добавление использует существующий прямой launcher и рабочий поток DIM, без новых OEM
значений или остановки Natro. Приёмка на автомобиле остаётся открытой (CLUSTER-022/GATE-043).

Тот же журнал сообщает Navigator hello `capabilities=3fe7`, без бита `0x4000`, необходимого
для штатного изображения манёвра. Фото 14:33 показывает исходную синюю карточку «налево 100 м»
в головном Navigator и её отсутствие на HUD. Это несовместимость установленной пары, а не
доказательство потери HUD Surface. Нужен мод Navigator с artwork IPC; повторять handoff
или переключать DIM для исправления этой несовместимости не следует (CARD-013/REL-017).

Подробности ANCS, возврата HOME, исходников и проверки APK:
[разбор 05.09.2026](docs/STARTUP_RECOVERY_2026_09_05.md). Сырые пользовательские журналы,
координаты, идентификаторы телефона и приватные ключи в репозитории не публикуются.

## Пересмотр неудачных исследований крыльев

| Тест / источник | Что реально произошло | Корректный вывод |
|---|---|---|
| 07:53 / HUD Lab0.31 | Foreground fallback заявил LAUNCH API OK; нет подтверждения жизненного цикла целевой Activity | API OK недостаточно. Позднейший лог указывает PSD MessageDialog как перехватчик |
| 18:08 / 0.32 D | Служба запуска не подключена; LAUNCH НЕ ОТПРАВЛЕН | Это не проверка успешного запуска на DIM |
| 18:21 / 0.32 D | Accessibility Context отправил запрос; за3с нет onCreate/onResume | Смена режима3 сама по себе не гарантирует создание Activity |
| 19:14 / F | Отдельный ClusterProbe успешно создан display2/decor1920×720; ручная метка «крылья видны» внутри теста | Появление своей Activity и режим3 не убирают крылья в этой конфигурации |
| 21:30 / H | После F mode2 true/readback2, затем mode3 readback3; Activity сохранена | Управление режимом работает; визуальный эффект на крылья не задокументирован |
| 22:01 / I | dimmenu остановлен22:02:09.612, отсутствие процесса доказано22:02:12.031; восстановление22:02:16.555; ручная метка22:02:18.135 | Метка относится уже к восстановленному состоянию. Нельзя заключать, что крылья не принадлежали dimmenu |
| 22:27 / J | com.ecarx.hud остановлен, отсутствует в snapshots; восстановлен boot receiver, HUD_RESTORE_CONFIRMED | Остановка/восстановление приложения подтверждены. Нет ручного/видео результата по трём отдельным объектам: крылья, машинка, проекция |
| 22:44 / K3 | Без SplitScreenShownPosition Activity1920×1080, insets0, NaviMode3 | Подтверждена большая Android геометрия. Скрытие OEM графики не подтверждено |

Следующее корректное исследование: воспроизвести один тест на стоящей машине, заранее зафиксировать исходный режим и состояние поверхностей, собрать синхронное видео, поставить ручную метку до восстановления, фиксировать фактическое время каждого изменения. Не повторять широкий перебор DIM/HUD полей как замену изолированному тесту.

## Штатные HUD режимы и выбор содержимого

`hudlab-runtime.txt` из `ecarx-hud-system-20260727-010640.zip` — самостоятельный первичный runtime источник, 123 строки, прочитан полностью.

| Интерфейс / ID | Значения / ответ | Уровень знания |
|---|---|---|
| ProfileTransfer `CB_HudDispModSetgReq` CB33278; `getPA_HudDispModSetgReq` PA33937 | 0 IntellGude (в подписи теста IntellGuide),1 IntellDrv,2 AR,3 Simple | Все4 команды SUCCEED, dataValue меняется; availability=invalid. Реальный HUD эффект не доказан |
| Независимый `PA_HUD_DispModSet` | availability=Active,dataValue=IntellDrv | Валидное чтение; не совпадает с выбранным AR в другом PA |
| `HUD_ACTIVE` 0x20110100 | support=active,value1,allowed[1,0] | Функция и допустимые значения подтверждены чтением |
| `HUD_AR_ENGINE` 0x27020200 | notavailable,value0,allowed[1,0] | Недоступно на этом снимке, наличие allowed не отменяет notavailable |
| SAFETY 0x27030100 | notavailable,value255,allowed=null | Не подтверждённый write path |
| MEDIA 0x27030200 | то же | Не считать настройкой, работающей на KX11 |
| NAVI 0x27030300 | то же | Не считать выключателем оригинальной навигации |
| BTPHONE 0x27030400 | то же | Не считать выключателем звонков |
| DRIVE_ENVIRONMENT 0x27030500 | то же | Не считать способом убрать машинку/крылья |
| Vehicle model clear CB33284 / PA33943 | SUCCEED для ON/OFF; feedback33943=0 | Нет подтверждённого изменения состояния |
| DIM information mode signal30792 | 0..3, SUCCEED | API accepted; feedback/визуальная семантика не установлены |
| Individual DIM theme signal30785 | ON/OFF, SUCCEED | API accepted; эффект не установлен |
| Visual mask signal30816 / VHAL0x21707860 | Тест посылал20 полей F00..F19 и PEN15 | Записанный TX, не доказанная маска отображения |

Profile/PEN противоречие: UI показывал `Active profile / PEN:13 / ERROR PEN=-1`, ожидал валидный PEN1..13, затем тест использовал локальное PEN15. Нельзя переносить15 как универсальный active-profile ID. Прежде чем интерпретировать visual mask, необходимо установить реальное назначение PEN, валидность соответствующего PA и адресуемого профиля. Из логов не следует, что PEN15 — разрешённый broadcast profile.

В старых трассах вспомогательный reader возвращал `CarNotConnectedException: Invalid property Id:0x70d2` для NetIHU28882, `-1` для NetDIM30937/30938, остальных priority/resource; DIM NaviMode отдельного reader — `не подключён`, хотя команда и отдельный readback срабатывали. Значит reader и управляющий объект имели разную готовность; эти `-1` не доказывают отсутствие соответствующего автомобильного сигнала.

## Собственная HUD Surface Natro

Текущая реализация состоит из обычного WindowManager fallback и отдельного `app_process` владельца SurfaceControl (`HudSurfaceBridgeMain`). В исходнике явно предусмотрено: fallback остаётся до ACK первого полного кадра; при потере bridge можно восстановить обычное окно. Это локальный UI-механизм, не управление автомобилем.

В bridge: unparented SurfaceControl, PixelFormat.TRANSLUCENT, initial HIDDEN0x4, setOpaque(false), setLayerStack выбранного display, z=Integer.MAX_VALUE−1, setPosition(left,top), crop(0,0,width,height). Перед кадром Canvas очищается CLEAR. Плоскость ограничена728×190 на(0,720). Получатель принимает соединение только loopback, nonce и готовый размер; MAX_FRAME_BYTES4MiB, accept15с, frame timeout5с. Клиент имеет double-buffer/coalescing последнего кадра и отдельную I/O очередь. У этих констант нет отношения к CAN IDs.

Важно: разрешение SurfaceControl 1920×1080 для теста K3 не даёт основания растянуть рабочую HUD Surface до всего дисплея. Это затронет зоны, не принадлежащие HUD. Дочерние SDK View, системные overlays и прямой SurfaceControl имеют разные z-order/permission/lifecycle модели.

## Телеметрия: быстрый путь без очереди устаревших кадров

Числовые sensor IDs из повторно извлечённого SDK (`priority_constants.json`, отдельный каталог прошивки): speed `0x100100` /1048832; speed_from_IPK `0x101a00` /1055232; rpm `0x100900` /1050880; gear `0x200200` /2097664; odometer `0x100700` /1050368; fuel_level `0x100600` /1050112; total range `0x100800` /1050624; fuel range `0x101800` /1054720; coolant temperature `0x100f00` /1052416; ambient `0x100b00` /1051392; indoor `0x100c00` /1051648; EV battery `0x100a00` /1051136. Это ISensor IDs, их нельзя подставлять вместо PA/CB IDs либо VHAL property IDs. Полная машиночитаемая выборка HUD/ISensor — `display_sensor_sdk_constants.json`.

Дополнительные HUD SDK поля: brightness `0x27010100`, min/max/step `0x27010300`/`0x27010200`/`0x27010400`, brightness adjust `0x27010500`, position adjust `0x27010600`, angle adjust/reset `0x27010700`/`0x27010800`, snow mode `0x27020100`, calibration `0x20110200`. Диапазоны, единицы и runtime support в этих новых полях здесь не установлены: их наличие в SDK не делает функции проверенными переключателями. Точное имя SDK для media содержит опечатку `SETTING_FUNC_HUD_DISPLAY_MEIDA`.

`InstrumentTelemetryRepository` в HEAD — один общий процессный singleton с union-demand видимых panel/editor owners. Он подписывает только необходимые метрики через `CarIntegration.subscribeRealtimeTelemetry`, держит volatile primitives и будит соответствующих UI owners; при последнем release снимает подписки. Источник `GeelyCarIntegration` создаёт ISensor.ISensorListener с `onSensorValueChanged(type,float)`, `onSensorEventChanged(type,int)`, `onSensorSupportChanged(type,status)`. На callback он выдаёт observedAt=`elapsedRealtimeNanos`, без main-looper hop; это время получения, не время измерения ECU.

Обычный telemetry путь и realtime путь в GeelyCarIntegration сосуществуют. Singleton InstrumentTelemetryRepository гарантирует одну demand-сессию среди своих клиентов, **не одну-единственную vendor подписку для всей программы**. Нельзя утверждать, что уже устранены все дубли, если отдельные HUD/плитки подписываются обычным API. Удалять listener следует с того же manager, на котором его регистрировали; binder death требует повторного связывания и восстановления по фактическому demand.

Поддерживаемые текущим repository metric IDs: ISensor.speed, rpm, gear, odometer, fuel_level, range_fuel, range_total, ambient_temp, indoor_temp, coolant_temp, ev_battery_level, instant_fuel_consumption, avg_fuel_consumption, avg_fuel_consumption_ignition. Их названия — ключи Natro, не wire IDs и не доказательство доступности всех датчиков двигателя/EV на данном авто.

Рекомендация по архитектуре: один источник и кэш для каждой метрики; быстрые speed/rpm/gear доставлять без ожидающего FIFO старых кадров, UI читать последний snapshot на VSync; медленные значения обновлять по callback. Не просить повышенный rate для всех полей без измерения. Display2 физически30Гц, поэтому нельзя обещать60 уникальных показанных кадров/с только изменением Android renderer.

## Кнопки руля и маршрутизация музыки

### Реально найденные входы

В MConfig0.103 `KeysConfigReceiver.kt` присутствуют следующие **точные** действия:

| Action | Payload / ветка | Что известно |
|---|---|---|
| `android.intent.action.IEDIA_BUTTON` | Parcelable KeyEvent в `android.intent.extra.KEY_EVENT` | Именно IEDIA в исходнике. Перенаправляется в AudioManager или стандартный MEDIA_BUTTON |
| `android.intent.action.MEDIA_BUTTON` | Тот же KeyEvent | Стандартный media broadcast, принимается с учётом SRC_mode_default |
| `ecarx.intent.action.ECARX_KEY_RSRC_EVENT_DOWN/UP` | Нажатие/отпускание SRC | Обрабатываются если включён SRC remap |
| `ecarx.intent.action.ECARX_KEY_ISRC_EVENT_DOWN/UP` | Альтернативный SRC вход | В том же receiver |
| `ecarx.intent.action.ECARX_KEY_RSRC_EVENT` | Extra `ecarx.extra.ECARX_KEY_EVENT_TYPE` = KEYCODE_R_SRC | Legacy/rebroadcast путь |
| `ecarx.intent.action.ECARX_KEY_ISRC_EVENT` | Legacy input | Может rebroadcast в RSRC |
| `ecarx.intent.action.vr_pressed` / `vr_released` | Voice assist press/release | Отдельная логика одиночных/двойных/долгих |

Это доказательство кода стороннего референса. Не доказано, что каждая ветвь уже приходит в Natro на текущей конфигурации. Нужна запись фактического receiver/key callback без смешения с `ECARX_ADAS_SIGNAL_CHANGE`: source=`steering_key` в research logs использовался для общей разведки сотен свойств, а не только физических кнопок.

В MConfig deliberate delay: обычный SRC/VA single/double/triple ждёт900мс после отпускания, long1400мс, блок после некоторых действий500мс; legacy single SRC ждёт1200мс. Обычные next/previous KeyEvent в media ветви пересылаются сразу. Поэтому нельзя объяснять задержку next/previous цифрой900мс из SRC-кода.

### Текущий Natro

`WidgetAccessibilityService.onKeyEvent` поддерживает MEDIA_NEXT, MEDIA_PREVIOUS, MEDIA_PLAY, MEDIA_PAUSE, MEDIA_PLAY_PAUSE, HEADSETHOOK. На первом ACTION_DOWN передаёт команду cached `SteeringMediaKeyRouter`, повторные DOWN не повторяют команду, соответствующий UP поглощается только если DOWN был обработан. Если маршрут не готов или возник RuntimeException — возвращает false/штатная обработка, не делает широкую рассылку самостоятельно.

Маршрутизатор заранее выбирает MediaController с учётом закреплённого package, слушает active sessions, хранит volatile route. Отдельный `steering-media-route` looper обслуживает выбор и callbacks session, `steering-media-command` — только bounded очередь и один TransportControls: skipToNext/skipToPrevious/play/pause, `steering-media-journal` — файловую диагностику. Вызов без исключения записывается как `accepted`; Android TransportControls не даёт здесь подтверждения начала звука. OnPlaybackStateChanged и OnMetadataChanged больше не проходят через main Handler, но их частоты всё равно нельзя считать скоростью исполнения команды руля.

В подписанной 2.8.6 resolver дополнительно сверяет список активных сессий каждые 2 минуты,
чтобы восстановиться при потерянном vendor callback. Пока command looper находится внутри
Binder выбранного проигрывателя, фиксируются sequence и время начала. Если через 750 мс приходит
новая физическая команда, она не добавляется позади зависшей: route сбрасывается/обновляется,
а `dispatch` возвращает `false`, позволяя Android выполнить свежее событие штатным media path.
Уже зависший Binder-вызов Java прервать безопасно нельзя; ограничение предотвращает рост очереди
и позднее воспроизведение новой пачки, но не доказывает исправность внешнего проигрывателя.

AccessibilityService по контракту Android всё ещё принимает KeyEvent на main. Поэтому блокировка main до входа в callback остаётся внешней для выделенного command looper и измеряется разницей `eventTime→callbackEntry`. После callback выбор session, журнал, HUD/карта/приборка/ANCS не должны задерживать команду; задержка Binder самого MediaController проверяется отдельно.

### Доказанные зависания и пределы измерений

Latest source log `status-widget-debug(20260904-172755).txt`:

| Время | Watchdog | Стек main | Вывод |
|---|---:|---|---|
| 2026-09-03 17:17:46.793 | 9432мс | FileDescriptor.sync → SharedPreferences.Editor.commit → HudModeFallbackBootReceiver.onReceive:48 | Main занят синхронным сохранением на диск |
| 2026-09-04 08:07:21.306 | 8002мс | FileDescriptor.sync → commit → InstrumentPanelStore.issueLaunchToken:129 → InstrumentDisplayLauncher.startPanel:125 | Запуск приборки может блокировать UI до открытия |
| 2026-09-04 19:38:53.267 | 9830мс | nativeOpenXmlAsset → VectorDrawable/AdaptiveIconDrawable → HighResolutionAppIconLoader → DriverPanelOverlayController.AppsAdapter.getView:1930 | Иконки грузятся на UI в момент прокрутки |

У третьего события steering-media-route находится в MessageQueue.nativePollOnce; это не свидетельство забитой очереди resolver. Фоновый поток ожидания не исправляет main, на который придёт Accessibility callback.

В просмотренном старом журнале есть selected/destroyed/playback_callback/metadata_callback для ru.yandex.music, но отсутствуют строки dispatch с input/key. Следовательно, по нему нельзя вычислить p95 задержки или доказать, что эти stalls совпали с конкретным нажатием кнопки. Исходная правка 09.09 уже разделяет `event.getEventTime()`, `getDownTime()`, callback-entry, queue, dispatch begin/end, session token/package и первые playback/metadata callbacks. До нового журнала KX11 эта полнота существует только в коде; физическое начало звука Android callback не сообщает.

## Неизвестные функции: конкретный следующий шаг

| Пробел | Уже известно | Чего не хватает / следующий минимальный шаг |
|---|---|---|
| Владение крыльями и серой машинкой | F их не убирает; K3 увеличивает Android-area; существуют OEM/native layers | Видеопривязка к I/J/K3, маркер до restore; owner/buffer pixel attribution |
| Реальные эффекты NaviMode1/2/3 | Управление/чтение подтверждены | Снимки физических DIM/HUD отдельно на стабильном Activity/task |
| HUD ProfileTransfer0..3 | CB accepted/data echo | Независимый валидный статус, физическое изображение, сохранение после sleep/boot |
| PEN/profile masks | Есть signal30816 и protobuf fields; reader PEN=-1 | Валидный активный профиль и декодирование profile exchange; не подставлять15 |
| Selective HUD content | SDK symbols существуют, runtime notavailable | Поддержка в точной прошивке/другой штатный call path; до этого не показывать как рабочие переключатели |
| Высокая задержка руля | После callback route/command/journal изолированы; старые UI stalls доказаны | Сопоставить hardware event time→callback→command lane→Binder→player→audio; измерить p50/p95/maxima и владельца каждого интервала |
| Быстрота телеметрии | Есть realtime callbacks и demand-union | Межприходовые интервалы, единицы/raw/scale, end-to-end latency, число активных vendor subscriptions |
| Текущая поездка | ITripData 2.8.4 и PA-пара 2.8.5 отвергнуты аппаратно. Для 2.8.6 статически подтверждены `DstTrvld2` 30878 и stock average/unit 30957/30956; фото 17,4 км / 00:43 / 24 км/ч согласуется с `/10` и завершёнными минутами производного времени | Синхронные raw/штатный экран/Natro, reset, reconnect, ignition и km/h/mph; пограничное округление времени, GATE-076 |
| CPU Natro/HUD/DIM | Статически удалены повторные layout/list/reflection/allocation hot paths и callbacks без demand; 2.8.6 дополнительно убирает snapshot identity churn, boot fsync и package-icon work из `getView`; разрешение/FPS/AA/частоты не снижались | Три парных 10-минутных прогона 2.8.4/2.8.5/2.8.6 с Perfetto/simpleperf, allocation/GC и frame pacing; процент снижения не объявлять до GATE-075 |
| Системная шторка | В слоях CSD.ShadeBg, PSD.ShadeBg и CarNavigationBar | Владельцы IPC/gesture trigger и OEM suppress API; имён Surface недостаточно для безопасной замены |

## Где искать доказательства

Полные восемь `hudlab-cluster-*.txt` в конце исследования получены в `research/shared`; критические номера строк проверены на оригинальных байтах и совпадают с Library read. SHA256 и полные локальные пути находятся в `sources.json`. Ключевые точки: K3 geometry строки585–674; F22:27 geometry551–640; I stop2986–2989, restore3991–3996, поздняя метка4698–4701; J stop2841–2842, snapshot отсутствия2869–2874, восстановление4996–5004.

Важное предупреждение версионирования: параллельный разбор нашёл различающиеся числовые CB/PA константы между системным SDK и SDK, встроенным в `com.ecarx.dimmenu/base.apk`. Числа в этом тексте для CB33278/PA33937 — ровно числа наблюдавшегося runtime теста и текущего Natro. Перед новым внедрением сверить системные классы и `firmware_catalog/conflicts.json`; нельзя подменять их одноимённым полем из произвольного встроенного SDK.

- `display/sources.json` фиксирует исходные журналы, хэши и критические диапазоны строк. Полные оригиналы были повторно получены для проверки этих диапазонов.
- Исходники Natro перечислены в `display/sources.json` по адресам GitHub `AGKulikov/Status`, commit `c3f83a07af7f5a81ec39a8df7bc29bc71f80aef8`; это не гарантия соответствия установленному APK.
- Окна watchdog взяты из исходного `status-widget-debug(20260904-172755).txt`; ссылки и диапазоны приведены в `display/sources.json`.
- Реальный `hudlab-runtime.txt` взят из архива ECARX27.07. MConfig0.103 — отдельный исходный референс, его версию не смешивать с MConfig+v45.
- `sources.json` фиксирует Library IDs/пути, диапазоны и GitHub URLs для повторного аудита.



---

# Наблюдения по журналам действий

Это каталог зарегистрированных наблюдений, не список разрешённых команд. Совпадающие имена TXT/JSON не означают один сеанс.

| Экспорт | Сеанс | События | Числовые сигналы | Менялись | Только raw=-1 |
|---|---|---:|---:|---:|---:|
| status-action-session(1).json | 20260808-120225-2e5bd | 1290 | 0 | 0 | 0 |
| status-action-session(1).txt | 20260808-144623-3547d | 460 | 0 | 0 | 0 |
| status-action-session(2).json | 20260824-191638-557db | 5526 | 1906 | 30 | 998 |
| status-action-session(2).txt | 20260808-152237-21774 | 5577 | 1906 | 19 | 998 |
| status-action-session(3).json | 20260824-205033-58b93 | 8205 | 1906 | 27 | 998 |
| status-action-session(3).txt | 20260808-165037-2839d | 5758 | 1906 | 15 | 998 |
| status-action-session(4).json | 20260824-215714-349d1 | 6108 | 1906 | 26 | 998 |
| status-action-session(4).txt | 20260808-175129-30191 | 4762 | 1906 | 15 | 998 |
| status-action-session(5).json | 20260825-191401-4bc63 | 11124 | 1906 | 43 | 998 |
| status-action-session(5).txt | 20260808-185641-2f8fd | 4452 | 1906 | 16 | 998 |
| status-action-session(6).json | 20260901-181011-5b8df | 5591 | 1906 | 19 | 998 |
| status-action-session(6).txt | 20260809-083558-fe3ca | 29443 | 1906 | 21 | 998 |
| status-action-session.json | 20260808-110343-56195 | 466 | 11 | 1 | 4 |
| status-action-session.txt | 20260808-134307-2bcbf | 604 | 11 | 1 | 4 |

Различных SignalId во всех экспортах: **1906**.

raw=-1 сохранён буквально. Его значение, единицы и допустимость требуют проверки конкретного типа; отсутствие изменений не доказывает отсутствие поддержки. Для каждой записи JSON содержит исходный SHA-256, строку либо JSON pointer и примеры значений.



---

# Реестр открытых вопросов

Приоритет P1 — основной порядок следующей инженерной работы; P2 — после него. Это очередь исследований, задачи автоматически не выполняются.

| Код | Функция | Недостающее доказательство | Следующий шаг |
|---|---|---|---|
| CRUISE_WRITE | Программные MAIN/SET/RES/+/− и лимитер | Конкретный поддержанный command route и получатель ECU/MCU | Связать VP .1 с полученными образами и production обработчиком кнопок; не повторять set READ свойств |
| LIMITER_VALUE | Режим и заданная скорость лимитера | Сигнал режима и числовая шкала скорости из правильного домена | Найти сообщение, коррелирующее с независимым визуальным изменением; исходящие кадры не воспроизводить |
| VP_IDENTITY | Кто владеет 198.18.34.1 | Привязка IP/MAC к домену, образу и процессу | Разобрать уже выгруженные VM/network конфиги и регистрацию endpoint |
| RUNTIME_SDK | Какой SDK реально загружает приложение | Runtime class origin для конкретного приложения/класса | Фиксировать loader/source/version и runtime constants существующим Research Agent; не выбирать ID по одному имени |
| CAMERA_STATE | Видимость 360 и переходы внешней AVM | Визуальный смысл 1, 2, 4, 5 и полный жизненный цикл callback | Сопоставить PAC watcher, 29021, 29043 и 28995 с видимостью и конфигурацией; считать 3 только частным подтверждённым случаем |
| PAS_PAUSE | Пауза и возобновление уведомлений | Совпадение снимков окна 2.7.7 с реальной графикой и восстановление на KX11 | GATE-046: синхронные видео/окна/пауза при включённых датчиках, камера, Binder, холодный старт; без TTL |
| CLUSTER_WINGS | Владелец крыльев и штатной машинки | Синхронная привязка к владельцу surface и физическим пикселям | Повторить один изолированный вариант с меткой до восстановления и отдельным наблюдением DIM/HUD |
| HUD_PROFILE | Режимы HUD, PEN и маски содержимого | Валидный active profile/PEN и независимый физический эффект | Сначала установить причину invalid PA и неизвестного профиля; не подставлять 15 и не повторять перебор enum |
| MEDIA_LATENCY | Полная задержка кнопок руля | Нажатие → callback → отдельная command lane → player → audio на общей временной шкале; отдельно сценарий stale route и Binder дольше 750 мс после 10/20 минут | На KX11 снять 30-минутный журнал с eventTime/downTime/callback/queue/dispatch/fallback/callback метками и синхронным звуком; отделить MConfig/Android до callback от Binder плеера, GATE-079 |
| SHADE_OWNER | Штатная шторка и жест открытия | Конкретный component/gesture owner и надёжное восстановление | Изучить component и IPC перед адресным изменением; не отключать SystemUI целиком |
| WINDOW_SEAT | Остановка окон и движения сидений | Таймаут и stop при потере фокуса/Binder; runtime support комплектации | Подтвердить цикл в штатном клиенте и физический feedback; не приписывать единицы миллиметров команде направления |
| TELEMETRY_SCALE | Единицы и свежесть телеметрии | Шкалы, качество и timestamps для нужных метрик | Выбирать точный typed decoder и callback; не трактовать initialValue как измерение |
| CURRENT_TRIP_DATA | Единицы и reset текущей поездки | Raw `DstTrvld2` 30878, `VehSpdAvgIndcdVehSpdIndcd` 30957, unit 30956 и штатная строка 0,1 км / hh:mm / km/h на одной временной шкале; PA/ITripData отвергнуты | `GATE-076`: записать raw/экран/Natro при 0, движении, сбросе, reconnect и ignition; проверить `/10`, unit и минутное округление производного времени |
| BODY_SUPPORT | Оснащение: подсветка, задние сиденья, ароматизация | Поддержка каждой зоны и enum на комплектации пользователя | Запрашивать support и allowed values, затем независимый feedback; наличие enum не доказывает наличие оборудования |
| CAN_OWNERSHIP | Роль MPC5746/CAN и другие SPI-каналы | Связь образа с работающей прошивкой и исполнительным доменом | Продолжить офлайн-анализ ownership/config; исключить чтение reset_stats; не выполнять прошивку и перебор команд |


# Состав цифрового комплекта

`START_HERE.md` объясняет порядок чтения и локальный поиск. Полный архив содержит статические каталоги, конфликты SDK, реальные клиентские вызовы, 1906 наблюдаемых сигналов, QNX/PCAP доказательства, SHA-256 источников и офлайн-скрипты. Полные прошивки и исходный Git-репозиторий в этот комплект не дублируются; реестр содержит точные исходные имена, идентификаторы и адреса файлов.

Итоговая граница: интерфейсы и многие неочевидные преобразования восстановлены; программное управление круизом и лимитером остаётся неподтверждённым. Наличие цифрового каталога не подменяет аппаратное подтверждение действия.


## Дополнение 07.09.2026: восстановление всей Android-страницы приборки

Пользователь уточнил, что при загрузке не появилась вся приборка. В журнале
`status-widget-debug(20260907-152526).txt`, SHA-256
`dc0319e68768bf47638c18b2610499098cab7ca0ff55a8c73b04a149e4c7510b`, есть ранний
cluster lease, но он не доказывает видимость страницы на физической приборке.
В исходнике 2.8.1 проверка isActive использует лишь ссылку на незавершённую Activity;
эта ветвь пропускает повторную DIM-последовательность и вывод скрытого окна.
Идентификаторы и протокол из таблицы выше сохраняются. Новый код отдельно проверяет
readback getNaviMode, выбранный display, STARTED/attached/visible и первый draw,
ограничивает повторный запуск и сбрасывает только задачу приборки при потере дисплея
или QuickBoot. RESUMED/focus не являются обязательным признаком видимости на Android 9.
Ручной внешний self-force-stop удалён. Это завершённые изменения исходника, а не
подтверждение физической причины конкретного эпизода или приёмка на KX11.
Подробности: [запуск приборки](docs/INSTRUMENT_PANEL_STARTUP_FIX_2026_09_07_RU.md).


## Дополнение 13.09.2026 после 2.9.1: порядок подключения карты

Пользователь подтвердил, что карта в 2.9.0 заработала, но белый старт сохранился.
Это уточняет прежнее «результат 2.9.0 отсутствует»: восстановление показа принято,
устранение засвета не принято. В исходнике 2.9.1 `HudMapRenderer.startRenderer`
сначала подключал Surface, затем вызывал `applyProfile`, который ещё и применял
ночной/прозрачный фон после необязательных FPS/слоёв внутри общей try-ветки.
Кандидат применяет фон независимо и полностью настраивает карту до `addSurface`.
Первый update текущей TextureView по NAV-019 остаётся единственным условием показа;
ACK, ожидания тайлов и bitmap readback не возвращаются. Это статически проверяемый
порядок вызовов, не доказательство цвета первого native/GPU-буфера на KX11.

Продолжение поиска «Поездки 2»: проверены вложенные DIM-журналы старого архива
135239 (260 элементов / 82 уникальных SHA) и все 143 обычных файла LV initramfs.
Совпадений по выбранным именованным Trip-полям нет; числовые кадры и неизвестные
алиасы этим не исключены. `DIM_Slog` — название выгрузки, не доказательство наличия
в ней процесса, который рисует четыре штатных значения. Android init.visteon-dim.sh
содержит UART-команды и загрузку dim_dtc; это не подтверждённый getter поездки.
Эти команды не выполнялись и не добавлены в Natro. Граница поиска и SHA:
[остаточный источник Trip2](docs/geely-kx11/research-2026-09-13-trip2/DIM_SOURCE_GAP_RU.md).

Перед выдачей 2.9.2 обнаружено, что `GeelyCarIntegration` всё ещё публиковал
`distance*60/roundedAverage` в штатный ID времени при валидной CarSignal-паре.
NATRO-026 называл это оценкой, но поле карточки не отличало её от штатного таймера.
В итоговом кандидате оба emit-пути инвалидируют время; оценка остаётся только
в явной диагностике. Нового источника таймера этим не получено. Это уточняет
прежнее слишком широкое утверждение об отсутствии расчётной подстановки.

Итоговая пара 2.9.2 собрана из `950bd32f157eb3a631dad9acf3db3cbe5c653770`,
CI `34767329139` успешен. Проверены подпись и фактические DEX обоих изменений;
[протокол](docs/releases/2.9.2/README_RU.md). Это программная проверка,
не подтверждение устранения засвета или восстановления четырёх штатных полей.

### 13.09.2026 — KX11: новые свидетельства 2.9.2, без изменения vehicle-интерфейсов

Поступили status-widget-debug(1).txt (SHA-256 `50ee300fb72a9bf4737b30dda675ff97fe7e202c479f0b1a87090289e413e6ce`) и Natro-ANCS-2026-09-13_19-54-31.log (SHA-256 `73000579863e813d5db8fc40c16975b0d44033aa0baf9c9066873523ec36738f`), фото IMG_8391/8392/8393(1). Версия Natro 2.9.2 / 208021325 подтверждена session-маркером, установленный Navigator не хеширован. Подробная хронология и требования — в новом разделе PROJECT_REQUIREMENTS_RU.md «повторный отказ на KX11 после 2.9.2».

Белый старт пользователем повторно отклонён: локальный update приборки записан до bind/отправки surface Навигатору, поэтому TextureView update нельзя считать доказательством нового кадра текущего MapWindow. Это не измерение пикселей и не основание возвращать обязательную полную загрузку тайлов. Watchdog main фиксирует QueuedWork-ожидание 5367 мс и чтение полного ActionRecorder-файла в DiagnosticsActivity.onResume 3342 мс; записей физических медиакнопок нет, связь с задержкой конкретного нажатия не доказана.

ANCS после package replacement действительно стартует и выдерживает 8-секундную паузу. Сохранённая exact LE identity находится, HFP подключён, но GATT выдаёт 133 и не достигает READY до перезагрузки. Такие ошибки присутствуют и до обновления. После BOOT: READY 19:46:42.507, временный link status=22, самостоятельное READY 19:47:01.176, затем реальная доставка уведомлений. Нет доказательств потери сопряжения или необходимости его пересоздания; внутреннюю причину Bluetooth-стека app-level журнал не раскрывает. Отдельно найден путь STOPPING с уже пустым owner, который без немедленной maybeCompleteTeardown может ждать ложный 4-секундный timeout; устранение этого пути не гарантирует устранения 133.

Двойной камерный слой подтверждён route inventory POLICE=51 и реплеем фактического RouteRoadEventMapLayer на 80 смешанных записях: удаление control-тегов оставляет POLICE-пины; после исчезновения списка камер впереди возвращаются обычные control-пины полного маршрута. Синий знак выбирается нашим detailDrawableName по любому LANE_CONTROL/ROAD_MARKING_CONTROL, без сверки выбранного штатного варианта. Исправления камеры/старта/ANCS/медиа и новые APK в этом диагностическом аудите не выполнялись. Новых vehicle ID, зон, управляющих команд или источника Trip2 нет.

### 13.09.2026 — сопоставление iPhone и KX11 при отказе ANCS

Журнал iPhone Helper 70.0/build 70 (iOS 26.6.1): Natro-ANCS-2026-09-13T17-17-21Z.log, SHA-256 `23e46ff210b5557d7cae84e6269a75c483d1f2b133ec5c7598b13af7d4e085b2`, 262 967 байт. Суффикс Z относится к моменту экспорта; строки записаны локальным DateFormatter. Соответствующие Android callback-строки примерно на 2,6 с позже iPhone, без общего синхронного clock source.

После CONTROL loss в 19:03:34 Helper завершил старого владельца и подтвердил публикацию/advertising примерно за 1,24 с. Во всём журнале 30 drain fired, максимальная lateness 109 мс; старый многоминутный провал самого drain здесь не подтверждается. Затем почти 43 минуты нет записей до нового session ID/запуска Helper в 19:46:35.859. Успешная аутентификация/ANCS наступает после BOOT Android и нового запуска Helper, поэтому успех нельзя причинно приписывать только перезагрузке KX11. Причина новой сессии Helper неизвестна.

В Helper выявлена конкретная ошибка смысловой готовности: UI связывает C5 transportReady с локальным phase=active, хотя peerReady ещё false и реальный sendCarRemoteFrame блокирует передачу. Строки C5 «маршрут аутентифицирован» и «HELLO отправлен» до encrypted CONTROL не являются доказательствами ни обмена, ни готовности ANCS. Отдельно различать local published, exact peer authenticated и Android ANCS subscriptions ready; сопряжение/криптографические ограничения сохранять. Последний iPhone CONTROL loss 19:54:40 произошёл за пределами переданного Android-журнала, причину этого эпизода не утверждать.

Подробности добавлены в PROJECT_REQUIREMENTS_RU.md. Это новый результат диагностики, без изменений приложения, новых vehicle-команд/ID, сборки или установки.

Уточнение со слов пользователя: около 19:46 Helper на iPhone вручную не открывался и не перезапускался. Новая сессия Helper подтверждена журналом, но не была отдельным ручным действием: она могла возникнуть автоматически вслед за перезагрузкой KX11 и восстановлением BLE. Это уточняет прежнюю причинную оговорку: наличие новых сессий на обеих сторонах само по себе не означает два независимых вмешательства. Точный механизм запуска iOS не установлен; считать ручной запуск Helper необходимым условием восстановления нельзя. Выводы о ложной готовности C5 до аутентифицированного CONTROL и о неустановленной причине GATT 133 сохраняются.

### 13.09.2026 — уточнение BASE-MEDIAKEY и автозапуска cluster-map

Источник тот же status-widget-debug(1).txt, SHA256 50ee300fb72a9bf4737b30dda675ff97fe7e202c479f0b1a87090289e413e6ce; сопоставлены исходники Natro 2.9.2 без их изменения. Пользователь сообщает: после обновления обоих приложений достаточно открыть настройки Natro, чтобы карта приборки появилась.

1. В 2.9.2 окно display=2/task=15756 готово уже 19:44:50.738, Navigator/HUD подключены 19:44:59, а первая передача cluster generation=2 — только 19:45:36.330 после SettingsHubActivity/ui-bootstrap/reload. Аналогичный порядок в 2.9.1: SettingsHub 19:04:08.978 → cluster lease 19:04:09.482. Подтверждено разделение готовности окна и карты; отсутствие запуска всего Natro не объясняет эпизод.
2. SettingsHub вызывает повторное updateConfig живой панели, включая геометрию/requestLayout/invalidate/publishLeaseIfReady. Таймер холодной surface уже существует, но лишь проверяет готовность; он не повторяет этот layout-путь и не объясняет в журнале, чего ждёт. Нельзя выбирать причиной alpha=0, размеры 1×1, отсутствие callback или задержку GPU без соответствующего наблюдения. Дополнительно источник допускает устаревший leasePublished после замены mapSurface в onSurfaceTextureAvailable; это отдельный статический риск, не установленная последовательность в данном логе.
3. Приёмка окна должна оставаться независимой от готовности карты, но восстановление самой карты требует отдельного контроля действующей Surface/поколения и переподключения производителя. Полные тайлы, старый ACK/pixel gate и ожидание открытия Settings не являются допустимой зависимостью. Исправная карта должна сохраняться; выключенная пользователем панель не должна оживать от запоздалого callback.
4. По музыке подтверждены main stalls 5367 мс (QueuedWork; поток-исполнитель отсутствует в ограниченном дампе) и 3342 мс (полное чтение ActionRecorder под LOCK при открытии DiagnosticsActivity). Во время первого снимка потоки steering-media-route/command свободны в MessageQueue. В файле нет фактических steering-input/dispatch, поэтому источник задержки конкретного нажатия и обход Accessibility штатным hardkey-путём остаются открытыми. Существующий каталог BASE-MEDIAKEY и разбор ECarXCarHardKeyService/XSFInputService подтверждают необходимость различать штатный путь и Natro, но не доказывают маршрут каждого нажатия пользователя.
5. Повторные 11 fixture-replay проходят, но не моделируют полный холодный Android/GPU lifecycle. Следующие согласуемые изменения: фоновое ограниченное чтение хвоста журнала, информативный дамп блокировки и безопасная диагностика мультимедийного входа, самостоятельное восстановление карты с проверкой живой Surface и геометрии. Сборка, установка, новые автомобильные команды/ID, изменение разрешений и удалённая публикация не выполнялись.

Подробный план и временные отметки сохранены в PROJECT_REQUIREMENTS_RU.md; программная и аппаратная готовность по этим замечаниям не объявляются.

### 13.09.2026 — BASE-MEDIAKEY: фактический вход MConfig v45 и граница Accessibility

Повторно прочитаны оригинальный MConfig_0.103_src.zip и DEX двух идентичных пользовательских копий MConfig+ v45. SHA256 архива 7ca75727f64d3a1bdfb28f33965a98285a0f85fc7c0c04fb027703d018da9d8a; SHA256 APK f217534230cada7def4c522c5ca4add694eb9c6936a069ad22a1a61d68baf5b6. Подробные локаторы методов и матрица ветвей сохранены в PROJECT_REQUIREMENTS_RU.md. APK/системные команды не выполнялись.

1. У v45 plus.monjaro.KeysConfigReceiver — экспортированный BroadcastReceiver для IEDIA_BUTTON и MEDIA_BUTTON. При mediaKeysCfg=true и src_mode_default=0 он передаёт исходный KeyEvent в AudioManager.dispatchMediaKeyEvent. При режиме 1 входящий IEDIA пересылается обычным MEDIA_BUTTON; полученный обычный MEDIA при ненулевом режиме игнорируется, что исключает собственную повторную пересылку этой ветвью. При выключенном mediaKeysCfg только IEDIA преобразуется в обычный MEDIA. В этой функции нет ограничения конкретным плеером и задержек распознавания SRC/VA.
2. unbindArrows — отдельный от mediaKeysCfg переключатель. Его v45-реализация меняет MEDIA_BUTTON ↔ IEDIA_BUTTON в кэше XSFInputService и затем перезапускает системный inputservice. Это проверенная возможность кода, не установленное состояние пользовательской магнитолы. Не считать любое включение медиакнопок автоматическим применением этого патча; не применять системную модификацию по аналогии без разрешения.
3. AudioManager направляет ручную кнопку текущему системному медиаполучателю. Поддержка разных плееров означает стандартную обработку Android media keys, не одновременное управление всеми и не гарантию для несовместимого приложения. MConfig не выбирает Яндекс Музыку в проверенной ветви.
4. Natro SteeringMediaKeyRouter универсален по MediaSession, но начинается с Accessibility.onKeyEvent, а не с этих broadcast. Строка MEDIA_BUTTON в манифесте Natro относится к queries; receiver IEDIA/MEDIA для руля в текущем коде отсутствует. Уточнение прежних записей про изоляцию MConfig: обязательный переход MConfig → Accessibility → Natro не доказан и из кода не следует. Потоки steering-media-* не ускоряют автоматически внешнюю пересылку, которая вообще не попала в их вход. Отсутствие steering-input в журнале не локализует задержку физической кнопки.
5. Следующий этап после согласования — наблюдение фактического входа и выбор одного владельца передачи. Не добавлять конкурирующую пересылку поверх MConfig: одна кнопка должна вызывать ровно одну команду. Сохранить явно фиксированный плеер и раздельность ручных кнопок/адресного автозапуска MUSIC-009; исключить неожиданный запуск музыки на iPhone. Аппаратная проверка необходима с несколькими плеерами, их переключением, паузой и продолжительной работой.

Это уточнение источников и требований, не реализация устранения задержки; функциональные исходники и APK не менялись.

### 13.09.2026 — граница ответственности Natro в штатной схеме кнопок

Пользователь исключил подмену существующего маршрута MConfig/Android новым обработчиком Natro: задача — не мешать штатному управлению разными плеерами и локализовать задержку. Ранее предложенный выбор нового владельца обработки не является согласованным планом.

- Текущий Natro уже вмешивается для событий, которые приходят в его Accessibility: запрошена фильтрация клавиш, поддерживаемый DOWN при успешной постановке в очередь SteeringMediaKeyRouter поглощается, а команда самостоятельно направляется выбранной MediaSession; связанные UP/repeat тоже поглощаются. Это не только наблюдение. В пользовательском журнале нет доказательства доставки спорных нажатий в этот callback, поэтому причинная связь с зависанием пока не установлена.
- Следующее согласуемое изменение должно исключить именно этот дополнительный перехват/пересылку физических медиакнопок, не отключая всю Accessibility-службу, экранные кнопки или адресный автозапуск. Не добавлять receiver-посредник, не выбирать штатный плеер за MConfig/Android и не менять XSFInputService.
- Нужна диагностика существующего пути и вклада нагрузки Natro без дублирования команд и нового синхронного препятствия. Наблюдение main stall Natro не равно доказанному заполнению очереди MConfig. Метки недоступного этапа нельзя выдумывать или заменять временем обработки нашей отдельной очереди.

Ограничение отражено в PROJECT_REQUIREMENTS_RU.md; изменения только документационные, работа со сборками и кодом приложения не выполнялась.

### 13.09.2026 — согласованные локальные исправления; границы результата

После явного разрешения пользователя исходники изменены. Более ранние формулировки «код не менялся» относятся к диагностическому этапу, не к этому пакету. Полный состав и аппаратные критерии — в конце PROJECT_REQUIREMENTS_RU.md.

1. **Кнопки и музыка:** устранён собственный SteeringMediaKeyRouter и Accessibility key-filter. Добавлено только пассивное наблюдение динамических IEDIA/MEDIA broadcast и read-only обратной связи до 16 MediaSession. Низкоприоритетный receiver на отдельном looper не пересылает и не поглощает события; Binder-запросы вынесены в независимый session worker. Временная связь с ближайшей кнопкой — не доказательство исполнения команды; адресная/прерванная рассылка и внутренний AudioManager dispatch могут остаться невидимыми. При выключенной записи/debug подписки снимаются. MConfig/системный inputservice не изменялись. Вывод «канал MConfig забит» по-прежнему не доказан.
2. **Диагностика задержки:** ограниченный tail ActionRecorder читается с конца вне LOCK; экран и экспорт не читают файлы на main. Асинхронная запись имеет bounded queue и identity-fence сессии. В дампе отдельно резервируются queued-work и доступные SharedPreferences/диагностические писатели. Это исключает конкретный найденный полный readTail на main и улучшает следующее наблюдение, но не устанавливает источник всех задержек в движении.
3. **Приборка:** cold retry восстанавливает недостающую геометрию без Settings; late available callback не освобождает опубликованную Surface той же TextureView; stale callbacks отсекаются. Локальный TextureView update до отправки текущей lease в Navigator не раскрывает карту. Журнал различает local_surface_published / IPC sent / awaiting_dispatch / surface_updated. Успешный IPC не является ACK рисования и не подтверждает отсутствие белого native буфера после отправки; старый tile/pixel gate не возвращён.
4. **Дубли камер:** исходная control-запись может нести POLICE-алиас. При её замене единым знаком в обычных route/native on-route слоях исключаются control + этот POLICE, до вызова stock-отрисовки/создания placemark. Самостоятельные POLICE/ACCIDENT и genuine другие теги сохраняются. Свежий пустой ahead-инвентарь сохраняет ownership до истечения свежести/конца маршрута, а не восстанавливает пройденные pins. На входе в ownership обычные pins снимаются раньше единых; на выходе единые убираются раньше fallback. IMG_8390 уточняет приёмку: никакого маленького значка под основным уже при приближении, не только после проезда. Размер/z-index не служат исправлением.
5. **Подтверждённый stock-выбор типа камеры:** read-only исследован пользовательский Navigator-30.3.0-Natro-2.9.2-signed.apk, SHA256 3a59e53618bc86865983ed7dfac45552f0dab4c10f50c2353fc6979ac2189d71; classes7.dex SHA256 d4f0a5f5552bc63662e5167b594cee787eb8f9274e57e0b5d29ec4bf215d285a. `r74.c.provideStyle` выбирает тег с наибольшим приоритетом: SPEED_CONTROL=140 выше LANE_CONTROL=130 и ROAD_MARKING_CONTROL=110; TRAFFIC_CONTROL=141 выбирает camera_pdd, а не cross_road. Это объясняет риск прежнего «contains lane => синяя табличка». Новый код не копирует приватную таблицу: спрашивает установленный stock-провайдер через реальный RoadEventStylingProperties/RoadEventStyle и публичный ImageProvider.getId (`r74.a`: resource:<id>). Для poi_alerts_speed_control_24 добавочная табличка отсутствует; lane_control_26 / cross_road_control_26 / no_stopping_control_24 разрешают только соответствующий проверенный stock-вектор. Отсутствие ресурса не превращается в придуманный тип. Один раз на комбинацию тегов журналируется camera-stock-choice. В classes12.dex проверен интерфейс RoadEventStylingProperties: есть isOnRoute/getTags, но нет event ID/координат; глобально скрывать соседние ALWAYS-камеры вместо отсутствующего per-ID доказательства нельзя.
6. **ANCS:** Android пустой owner при STOPPING проходит существующий exact-owner/process-drain terminal путь сразу; live scan/GATT и чужая process reservation всё ещё блокируют терминальное доказательство. На iPhone local phase active отделён от peerReady в Snapshot/UI/C5; формулировка HELLO означает запрос, не подтверждённую доставку. Это конкретные локальные дефекты, не доказанное исправление GATT 133 или всех случаев post-update reconnect.

Проверки: 147 Python/Java fixture-тестов, 146 passed, один skipped из-за отсутствующего org.json JAR; Helper v70 personal contract script PASS. Продукционные методы выполнялись на инертных коллабораторах, а не реальном Android/GPU/CoreBluetooth; полной компиляции приложений нет. Новые APK/IPA не создавались, версии/подписи и удалённый Git не менялись. Подтверждение на KX11, длительная проверка физического управления музыкой и штатные данные «Поездки 2» остаются открытыми.


### 13.09.2026 — согласованный пакет вошёл в проверенную пару 2.9.3

Предыдущая запись об отсутствии полного Android build/APK относится к локальному этапу и дополнена фактическим выпуском. Source bc9a069460493711d4c51b7f58a752972007ff34, tree 3b12cdf7a66658c8ea566f74940d50afca024208; release CI 34777315541 успешен. 1883 Android unit-теста и 152 tool/production-policy проверки прошли без пропусков, Helper v70 contract PASS. Оба скачанных APK имеют прежний сертификат и проверенные v2/v3; CI zipalign/CRC/KX11 static gates и локальная сверка identity, хешей и DEX успешны. В Navigator относительно 2.9.2 изменён только classes19.dex; 17030 остальных payload entries совпадают побайтно, подписи META-INF исключены. Хеши пары, выбранных методов, исходного дерева и CI-артефактов сохранены в docs/releases/2.9.3.

Это подтверждает включение ранее описанных source-изменений в APK. Новых физических ECARX-измерений, снимка реального звука/канала MConfig или доказанного источника «Поездки 2» нет. Post-update запуск карты и ANCS, белый native/GPU кадр, камеры и ДТП на маршруте остаются аппаратными gates. iOS изменения Helper опубликованы без новой IPA; установки на KX11 не выполнялись.

### 14.09.2026 — отрицательная приёмка 2.9.3 и подтверждённые локальные дефекты

Подробный источник, SHA-256 трёх новых журналов и временная шкала: docs/FIELD_AUDIT_2026_09_14_RU.md. Процесс 2.9.3 отделён от старой истории 2.9.2; в 07:17:14 main стоит в QueuedWork, queued-work-looper в SharedPreferencesImpl/FileDescriptor.sync; восстановление через 8682 мс. Это блокировка Natro, не доказанный overflow MConfig или измеренная задержка физической кнопки. Broadcast observer получил 0 событий при трёх MediaSession. В кандидате 2.9.4 частые телеметрические кэши переведены на последний RAM-снимок и фоновый commit раз в 5 с; управляющие и постоянные данные не переводятся. Добавлен read-only logcat key observer только при имеющемся READ_LOGS; смены input-маршрута, системных настроек и root-команд нет.

После обновления Android получил полный GATT inventory, проверил Helper, подписал CONTROL/телеметрию. Два transient NS CCCD failure в 07:06:36–37 перевели его в WAIT_ANCS без таймера. Это source-дефект recovery: present-service отказ не обязан вызывать Service Changed. В кандидате отдельный same-owner retry с интервалами до 60 с и raw CCCD status; просроченный raw ATT callback не может быть назначен новой операции. GATT 133/причина самих CCCD-отказов не объявлены раскрытыми; bond/радио не сбрасывались.

Коррекция анализа камер 13.09: max-priority выбор обычного pin не описывает полный большой знак. Штатный PlatformIconsProviderImpl/RoadEventPlatformImage компонует независимые controls. Libmaps-mobile.so SHA-256 93e2334589328cbe9d1082925caeb9c2631cde43983aaab112c197fdf4885069 проверена статически, без запуска закрытого APK. Кандидат требует SPEED_CONTROL для круга скорости, сохраняет разметку в combined и не сливает соседние event IDs. Фотографии main/cluster задают три обязательных аппаратных случая; полная parity ещё не доказана.

IMG_8401 добавляет исчезающий хвостик светофора. Обнаружено несовпадение размеров stock getSize и полной bitmap/anchor рамки с тенью; исправлен shadow union и добавлены метки геометрии. Связь именно с пропажей хвоста на фото не доказана. Белая вспышка после правильной отправки lease тоже остаётся открытой; tile/pixel/ACK gate не возвращается. Достоверного нового источника «Поездки 2» нет, отвергнутые PA-значения не используются как её замена.

Выпуск 2.9.4: source 32ad1445df4e9fcd476d52a8a3fee22fe9bd9234, tree 7bdf381c13d75942ddd06e46e170ba648a63cb36. Source CI 34810494239 и release CI 34810494266 успешны; 1893 unit-теста/372 suite, 154 tool tests, актуальный Helper v70 contract прошли. Скачанная пара Natro 2.9.4 / 208021327 и Navigator 30.3.0 / 739564630 проверена по CI hashes/CRC/identity и прежнему одному сертификату; apksigner v2/v3, zipalign и KX11 static gates пройдены. Реальный Navigator отличается от 2.9.3 только classes19.dex, 17030 других payload entries совпадают без META-INF. Новые методы обнаружены в DEX обоих APK. Протокол docs/releases/2.9.4 отделяет эти проверки от ещё открытой физической приёмки; новых записей автомобиля и установок на KX11 не выполнялось.


## MConfig+ v46.1: MEDIA, TSR и белая полоса — 15.09.2026

Точный исходный APK v46.1 (SHA256 a1f2f1d486422afd65a47ba06201ed0a87a8dd4f7b9052db860765a5e3fb35e0) проверен по DEX/manifest/resources. Исторические выводы v45 сохраняются с указанием версии. Выключение mediaKeysCfg не отключает экспортированный IEDIA/MEDIA receiver: остаётся IEDIA → MEDIA bridge. Для запрошенного переноса MEDIA Natro использует отдельный NEDIA адрес той же длины; общий IEDIA адрес дал бы риск двойной команды. Исходный KeyEvent передаётся AudioManager при mode=0; при mode!=0 используется штатный broadcast, системный выбор плеера сохранён. Разрешение пользователя на новую опцию заменяет прежнее пассивное ограничение только при её явном включении.

Скрытие знака в MConfig — CB_ASY_TSR(0), восстановление (1), проверка getPA_Asy_TSR через 300 мс, повтор при ignition_state=2097415 (sensor2097408). Каталог подтверждает CB32770/0x8002, VHAL0x21408002. PA33289 системного SDK и PA33282 из DIM не взаимозаменяемы: новый доступ строго через именованный runtime getter. Compile SDK SHA25633d0c62851e834dbf443f969627973dbc6e00eec3dd1e8fb6fc9dfe5af78e886; AvailabilitySts Active1/NotActive2, NotAvailable3/Error4/invalid0. Успех команды и чтение не заменяют проверку экрана.

Белая полоса: при NaviMode=3 MConfig после1500мс запрещает SYSTEM_ALERT_WINDOW только com.ecarx.dimmenu, при другом режиме возвращает allow; до3 проходов с интервалом100мс. Natro применяет именованный AppOp, проверяет readback и явно восстанавливает allow при OFF; влияние на другие наложения этого пакета нужно проверить на KX11. Никаких QNX-записей/остановки DIM/SystemUI нет.

Фото альтернатив подтверждают отсутствие таблички при видимой линии на приборке. JVM replay воспроизвёл отказ collision по всему bitmap вокруг общей развилки; исправление проверяет тело таблички, сохраняет viewport и нативный MINOR. Успешная передача MapKit не доказывает видимость пикселей. Журнал(4) не доказывает конфликт MConfig и не исключает нагрузку Navigator; белый старт и минутные задержки остаются открытыми.

[Полные источники, матрица и проверки](docs/MCONFIG_MEDIA_OEM_ALTERNATIVES_2026_09_15_RU.md). GATE-090…092 открыты.

Проверенная пара 2.9.6 собрана из source `9e24b4fa5ae02275604c0fe65243b0b615dcf853`, tree `a719b92509b13f0ef432804615b89507a5a05a5c`. 1895 unit-тестов и166 проверок инструментов PASS; фактические DEX подтверждают наличие новых путей MEDIA/TSR/AppOps и collision тела таблички. Это статическая/программная проверка; режимы, задержки и видимость на реальном KX11 не приняты. [Протокол выпуска](docs/releases/2.9.6/README_RU.md).

### 15.09.2026: полный перенос кнопок, уточнение по DEX v46.1

Частный источник MConfig+ v46.1 SHA-256 a1f2f1d486422afd65a47ba06201ed0a87a8dd4f7b9052db860765a5e3fb35e0.
InputImpl даёт onKeyPressed/onKeyReleased с keyCode 210004/200400 (SRC/WeChat),
200231 (VA),119 (★),300001/300002 (DM L/R),26 (POWER). Это не подтверждает, что
неопознанная кнопка левого подрулевого переключателя из записи имеет какой-либо из этих кодов.
Таймер серии600мс существует только при ненулевом назначении следующего количества кликов;
третье отпускание немедленное. Длинное1000мс только SRC/VA/★, подавляет короткое даже при
пустом длинном назначении. ★ имеет дополнительную ветку10000мс → CB_Power_Softkey(3).

DEX slh.y 0x019a…0x01e8 опровергает инвертированные условия JADX: в режиме SRC multimedia
на штатный RSRC отправляется **одиночное** SRC с непустым назначением, отличным от20;
двойное/тройное и длинное исполняют своё назначение. В UI действие20 исключено из SRC1X.
DM при видимом dezz.monjaro.drive_modes отдаёт PREV_1/NEXT_1; иначе регулировка громкости
приоритетна при включённой громкости и (выключенных custom или isMusicActive=true).

Штатное ★: hfp message21 → xgo.cz → setFunctionValue(554762496, Integer.MIN_VALUE,0/1),
0 unbind /1 bind. Темы:538247424, та же зона;538247425DAY →538247426NIGHT →538247427AUTO.
Пассажирский экран:539495936, та же зона,0/1; это другой уровень API, чем raw PSD1OFF/2ON.
Камера360 при глобальной настройке360=true (значение по умолчанию) использует
**двухаргументный** setFunctionValue(587399424,value); альтернативный путь —
com.ecarx.action.avm.openclose. Нельзя переносить default zone на двухаргументную камеру.
Маршруты и значения подтверждены APK; физическая приёмка новых путей GATE-095 открыта.

### 15.09.2026 — уточнение режимов движения и локальный кандидат общего медиа

Фактический switch-payload `xke.f` различает `restoreDriveMode` (boolean, false,
`xgo.kc`) и `restoreDriveModeCfg` (int, −1, `xgo.gi`). Это разрешение сохранения/возврата
режима и необязательный режим после запуска соответственно. Команды кнопок используют
570491136 с DEFAULT_ZONE; значения 570491137/138/139/145/149/155/158. Их допуск зависит
от ignition_state=2097415 и готовности текущего режима. Повтор выбранного возвращает
предыдущий; собственный ответ/внешнее изменение различаются интервалом 2,5 с. Тема из
неизвестного значения переходит в AUTO (538247427), а не сразу в DAY.

В локальном кандидате все отображения медиа получают общий Snapshot. Сверка Android-
уведомлений идёт вне MAIN, результаты запросов/обложек отсеиваются по владельцу и порядку
событий. Громкость HOME/шторки/общего медиа читается и меняется отдельной ограниченной
очередью. Удалены независимые фильтры одинаковой обложки у соседних треков. Контроллер
MEDIA не загружает SharedPreferences на MAIN. Эти изменения адресуют конкретные пути
задержек в журнале (5); конфликт MConfig или исчезновение белого старта ими не доказаны.

Для альтернативной таблички добавлено пять расстояний на каждой из восьми сторон
развилки при точном кончике и запрете перекрытия обязательных объектов. `submitted`
теперь сопровождается стороной/вариантом, но по-прежнему не является ACK видимых пикселей.

Полный каталог 0…34 и дополнительный общий каталог меню Natro 100, параметры, источники
и границы проверок: [аудит кандидата](docs/BUTTONS_MEDIA_MAP_2026_09_15_RU.md).
Программные replay/source gates пройдены; полного Android build/APK на этом этапе нет.
Автоматическая проверка дважды отклонила git push, не признав разрешение на эту внешнюю
публикацию. Удалённые записи другим инструментом не выполнялись. Следующий этап —
разрешённая отправка конкретного кандидата и полный CI, затем подписанная пара и KX11.

### 15.09.2026 — завершённая сборка 2.9.7

Пара 2.9.7 / 208021330 собрана и проверена 15.09.2026. Build source `bf08e40817faa02ddef645a9b09bb19d1ed98b60`, tree `7aa804a487a88f342da8da234493e622b9ced1f5`; source CI `35003875068` и release CI `35003875053` успешны. Обе выгрузки XML: 1896 unit-тестов / 372 suite без ошибок и пропусков; 170 проверок инструментов успешны. Скачанные APK совпали с CI по SHA-256, проверены CRC, package/version/label, прежний один сертификат в v2/v3 и фактические DEX-методы. Natro сохраняет пакет и подпись 2.9.6, код увеличен ровно на один. Navigator отличается от 2.9.6 только classes19.dex; 17030 остальных payload entries совпадают, META-INF подписей исключён.

GATE-090…095 остаются открытыми. Белый старт, ухудшение за поездку, полное совпадение всех физических действий с MConfig и код левой подрулевой кнопки не объявлены подтверждёнными.

Предыдущая блокировка публикации снята прямым разрешением пользователя. [Итоговый протокол](docs/releases/2.9.7/README_RU.md).

## Кандидат 3.0.2 — встроенная операция HUD/LCA

По команде завершить выпуск добавлен HudLcaPatch: только SDK28/arm64, размер268424,
offset124248 и четыре точных SHA/32-байтных блока пользовательского скрипта.
Неизвестный файл запрещает запись. Оригинал проверяется и сохраняется в
/data/local/tmp/natro-hud-lca и рядом с библиотекой; замена через соседний файл,
с сохранением uid/gid/mode/SELinux-контекста. Журнал сохраняется при неподтверждённом
завершении; перезагрузка отдельная. На автомобиль из этой сессии ничего не отправлялось.
Это реализация сервисного пути, а не новое подтверждение физического эффекта;
HUD_PROFILE/CLUSTER_WINGS остаются OPEN.

## 07.10.2026 — транспорт операции HUD/LCA, кандидат 3.0.8

Инспекция 3.0.7 определила GUIDE; два apply завершились IOException, успешного
readback нового режима нет. Это не доказательство несовместимого offset или
неэффективности пользовательского патча. В исходниках adblib1.3 обнаружен ранний
OKAY→потерянный notify→wait; теперь ожидание проверяет acknowledgement, операции
ограничены deadline, уже подтверждённый root не перезапускает adbd. В журнале
применения добавлен этап. Хеши/offsets/режимы/backup/rollback не менялись.
Результат на KX11 остаётся неподтверждённым; см. docs/3.0.8-log-fixes-RU.md.

### 13.10.2026 — полевая проверка сборщика3.1.5

Natro-system-f641de68-7488-49d6-b649-d784f2f04c6a.zip: fingerprint
qti/kx11_high/kx11_high:9/20.24.10.23024.41151/539:userdebug/test-keys,
Android7 файлов, QNX0. UART ttyHS2→/soc/qcom,qup_uart@0x890000,
msm_geni_serial. Это наблюдение Android, не доказательство получателя команд
в QNX и не параметр отключения OEM крыльев. Ошибка QNX в3.1.5 поглощена.
3.1.6 сохраняет протокольный этап и bounded ответ; нормализация служебных строк
сверена с tools/geely-macos-collector/lib/qconn_native.py._line. Физический
успех новых QNX GET ещё не проверен.

### 13.10.2026 — восстановлено первичное подтверждение QNX download

В пользовательском KX11-QNX-Deep-Evidence.zip от15.08 проверены142 успешных
download: фактические SHA256 payload совпадают с sidecars. Архив SHA256
6464fe0b604ae53b3d16c377b6e2dbbb0684a1287369c9022dc9c577e7b7636b.
broker-info: QCONN1.4.207944, QNX7.0.X/aarch64le, greeting QCONN CRLF+FFFD22,
telnet_reply empty, prompt_mode none, read_request_variant with_type_zero.
Маршрут198.18.34.2 dev eth0 table ecarx_ap_vp_route src198.18.34.15 uid2000.
Попытка00450 реально прочитала /bin/qcdisplaycfg.xml (38529байт),00002 —
/usr/bin/cluster_controller,00003 — /bin/sc_qnx_vip_proxy,00436 — startup.sh.
Сентябрьский macOS collector сам по себе этого физического успеха не доказывает.
Новый Android reader проверен локальным replay записанных control headers и
реального qcdisplaycfg payload; на машине ещё не испытан. В3.1.6 отдельный stream
на файл,60с/file и180с/dump, отчёт qnx-diagnostics.txt. No-service/no-route не лечить
запуском демонов или firewall; сохранить ошибку. Это не новое доказательство
способа отключения OEM крыльев или их QNX receiving handler.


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
## 17.10.2026 15:03–15:14 МСК — повтор полосы и MConfig48

System552935 SHA40068fa49471f8b959681d4fbc83064e5ccb550ac6e8d5bff8d9a39fad8c9c5a:
QNX33/33,76/76manifest hashes PASS при наблюдаемой пользователем полосе.
Diagnostics235597 SHA819e3f114ac630681f6fd1e0a4fa1e30848b4c9430b91c1635a0fa6e42812e6d:
14:58:03 Global/SDK3→1/allow. DIM overlay показан, но PID4586/token прежние;
plus.monjaro3515→11031. Инициатор смены режима в журнале не собран.
Основные методы whiteBar и стартового reset MConfig48/46.1 совпали после
переименования обфусцированных symbols. MConfigInitService пишет Global1
вне whiteBar gate и вызывается при Accessibility connect. Это STATIC-кандидат,
не доказанная причина данного FIELD эпизода. Версия APK не равна installed version.

Подтверждён SOURCE-дефект Natro: owner probe требовал единственного visible
Activity на всём объединённом display2, включая нижний HUD. Исправленный parser
сравнивает stack bounds и сохраняет отказ при пересечении/неизвестности;
независимый DIM priority gate сохранён. Fresh tab/center после reset всё ещё
отсутствуют, поэтому патч не объявляет текущую полосу исправленной.

Inventory содержит QNX /userdata/DLT/DIM_Slog.log и DIM_Slog_Boot archives;
это не Android /mnt/userdata/DLT. Также наблюдены dim_config, cartype.cfg,
libopenwfd_core, libscreen, uart-display-config, swdl_display, static_UI_PSD.png,
img_splash.conf. Девять точных путей добавлены в SOURCE collector (42targets),
их содержимое ещё неизвестно. /proc/boot static resources нужно отличать от
live/proc/PID; ENOTDIR не доказывает S_IFREG. Full-content QNX и wing hide OPEN.

Подробности и границы: [новый FIELD и targets](docs/geely-kx11/research-2026-10-17-white-bar/WHITE_BAR_552935_RU.md),
[MConfig48/46.1](docs/geely-kx11/research-2026-10-17-white-bar/MCONFIG_48_COMPARISON_RU.md).



## 18.10.2026 — FIELD двух сборов крыльев 3.3.1

Два ZIP CRC/40 manifest hashes PASS; builtin0..3 и восемь PNG корректны. Исправление принятия OEM screencap help exit1 подтверждено FIELD. visible: NaviMode3, normal:1, но разные boot IDs. В Android builtin2 (1920×1080) крыльев не видно; display2 имеет6 Client слоёв до/после обоих сборов. Полноэкранные безымянные слои принадлежат plus.monjaro; это не атрибуция пикселей крыльев. Нет синхронного физического фото/конечного QDI1 кадра, renderer/hide OPEN. Эти архивы не содержат am stack list отказа OFF; UNKNOWN и GATE-059/066 остаются OPEN. SOURCE/TEST/APK без изменений.

Подробности: [FIELD_331_WINGS_RU.md](docs/geely-kx11/research-2026-10-18-wings/FIELD_331_WINGS_RU.md).


## 18.10.2026 — FIELD3.3.2, Sys2038 и границы вывода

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

## 18.10.2026 — внешний DIM: публичная архитектура и поставщик

SOURCE_DOCUMENT: Geely IPC стр12 различает DIM-контроллер и DIS-экран, IHU→DIM→DIS/HUD. PUBLIC_VENDOR_STATEMENT: Continental описывает такой контроллер для Xingyue L2021, не паспорт пользовательского блока. GLDS DIM1013 — диагностическое имя; номера справа на примере относятся к выбранному VGM. OEM8892940491/ECMC1 на фото дисплея нельзя считать идентичностью DIM. [Источники и ограничения](docs/geely-kx11/research-2026-10-18-wings/WEB_DIM_IDENTITY_RU.md). CLUSTER_WINGS OPEN; следующий поиск — точный отдельный Continental DIM и соответствующий образ/handler, не ещё один HU dump.


## 18.10.2026 — пассивная запись существующего UART logcat

SOURCE: отдельный bounded logcat collector linoverlvds, без ttydim reader/HIDL
callback/root/изменения режима. Уже полученные байты сохраняются отдельно
от ZIP; после перезагрузки возможен экспорт, автоматического старта нет.
TEST portable; APK/Android CI/FIELD OPEN. Содержимое logcat не доказывает
физический эффект; source marker/terminal отражают обрыв, не ACK команды.
[Протокол](docs/geely-kx11/research-2026-10-18-wings/DIM_UART_RECORDING_RU.md).

## 20.10.2026 — CLUSTER_WINGS: сопоставление записи UART19.10

USER: продолжить сопоставление и разбор. Пассивная UART-запись19.10 (Natro3.3.3, KX11 Android9 build20.24.10.23024.41151/539) содержит три выхода/входа: TX14/data2 + TX8/data0 → RX7/data2 через357–365мс; TX14/data1 + TX8/data1 → RX7/data1 через280–304мс. Все6 TX14 и6 TX8 имеют отдельный RX type3 ACK. После каждого выхода TX1/data1 иTX19/data1, затемRX20/data1: соответствует ранее статически разобранным IHU-ready и обоям; значение обоев неизменно. По recvData восстановлены111 RX с верным CRC32, также111 TX с верным CRC32. test-data показывает110RX: RX20 в08:06:22.108 есть в recvData, отсутствие дублирующей строки не является потерей кадра. Нет синхронного видео/идентификатора вызывающего процесса/кода внешнего renderer; независимый hide OPEN.

SOURCE/TEST: анализ и CRC; runtime без изменений. APK: без нового APK. FIELD: пассивный обмен подтверждён, независимый hide OPEN. [Подробный отчёт](docs/geely-kx11/research-2026-10-18-wings/UART_FIELD_2026_10_19_RU.md).


24.10.2026: [Алиса и возврат музыки](docs/geely-kx11/ALICE_2026_10_24_RU.md).
STATIC: mNavi broadcast dd.call_alice; наш Navigator3.1.4 такого receiver не имеет.
Нужна пара APK. Public native entry и dedicated Alice router найдены в30.3.0;
сохранение окна/голос в фоне/finish+2s FIELD OPEN. Новых vehicle IDs нет.

24.10 FIELD3.3.7: [boot отказ музыки/Навигатора](docs/geely-kx11/BOOT_2026_10_24_RU.md).
Navigator dispatch12s→ANR/killed31s; music exact receiver14s→browser unavailable→24waits.
Причина ANR неизвестна, старый crash3.1.3 не текущий. Recovery SOURCE, FIELD OPEN.

24.10.2026: [пара3.3.8](docs/releases/3.3.8/README_RU.md) SOURCE/TEST/APK PASS: CI40096694911,2223Android/279tool. New receiver dd.call_alice и native router completion включены в подписанный Navigator; только classes19.dex изменён. FIELD голоса/фона/окна/музыки/boot OPEN; ANR stack по-прежнему отсутствует.


## 25.10.2026 — Алиса3.3.8: FIELD отказ и Parcel

[Разбор с SHA](docs/geely-kx11/ALICE_2026_10_25_RU.md): три вызова →
process_died через656/1647/1072ms; видео показывает потерю карты и нет ACK.
SOURCE дефект: в Intent передавался подкласс ResultReceiver, отсутствующий
в Navigator; AOSP Parcel требует его загрузки. Заменён framework proxy,
защищён полный lazy decode. Точный FIELD exception отсутствует; исправление
не доказывает устранение всех native сбоев/ANR. TEST/APK/FIELD3.3.9 OPEN.
Music boot waits в новом ZIP относятся к периоду до установки3.3.8.

25.10.2026: [ALICE-339](docs/releases/3.3.9/README_RU.md) SOURCE/TEST/APK PASS:
CI40171265473:2228Android/279tool/108Java; подписанная пара, точный API28.
Foreign-loader negative/real Binder round-trip подтверждены; FIELD голоса/окна
и finish+2s OPEN. Предыдущий FIELD3.3.8 остаётся FAILED.


## 06.11.2026 — Алиса: voice finish и задержка закрытия окна

[Разбор актуального APK3.3.9](docs/geely-kx11/ALICE_2026_11_06_RU.md):
STATIC IO IDLE → native FINISHED → cloud2 timer20s/7s → закрытие UI.
FIELD USER опровергает прежнюю эквивалентность router0=конец разговора.
NoSpeech тоже FINISHED; TTS complete отдельно; Quark и runtime timing OPEN.
Новая реализация ещё не выпущена, нужен native listener с отменой PLAY при
повторном разговоре в течение2s и сохранением прежних media guards.

06.11 SOURCE3.4.1: глобальный pre-focus hook AliceKit/Quark и native idle stream
вместо списка триггеров. Голосовой вызов включён в контракт. [Точки и ограничения](docs/geely-kx11/ALICE_2026_11_06_RU.md).
TEST/APK/FIELD на данном checkpoint OPEN.

## 07.11.2026 — Алиса / запуск Музыки

Кандидат3.4.2: повторный pre-focus handshake и отмена при потере heartbeat; native idle +2s сохраняется. Мод Music2026.10.2 использует own-app MediaBrowser UID, подпись/пакет клиента проверяются, PLAY остаётся в Natro. Полный CI2275Android/283tool PASS, три APK подписаны, FIELD OPEN. Логи3.4.1 не доказывают точный момент завершения диалога и источник PLAY; не выдавать найденный source defect за однозначно подтверждённую причину каждого отказа. [Доказательства](docs/geely-kx11/ALICE_MUSIC_2026_11_07_RU.md), [выпуск](docs/releases/3.4.2/README_RU.md).


07.11.2026: [Navigator ANR/recovery candidate](docs/geely-kx11/NAVIGATOR_ANR_2026_11_07_RU.md), branch fix/navigator-anr-20261107. SOURCE candidate; TEST/APK/FIELD OPEN; native root cause UNKNOWN.


07.11.2026 — 3.4.3 SOURCE/TEST/APK: [матрица](docs/releases/3.4.3/README_RU.md).
Подтверждённое завершение процесса может снять30s retry delay, но не guards.
Системный Reason и доступный DropBox стек сохраняются отдельно; denied/missing
явны. 2279Android tests/полный tool suite и7host replay PASS, stable signer/API28
проверены. READ_LOGS/журнал нужны для ускоренного пути; без них прежний30s fallback.
FIELD и native root cause остаются OPEN. Совместимый Navigator3.4.2 не изменён.


07.11.2026 11:31:05 МСК:3.4.3 опубликована stable/latest, publisher42355757026 SUCCESS.
Все7публичных файлов проверены; [протокол](docs/releases/3.4.3/publication-verification.json).
Это подтверждение выпуска/подписи, не FIELD устранения native ANR.


07.11.2026: [FIELD3.4.3 холодный запуск](docs/geely-kx11/BOOT_343_FIELD_2026_11_07_RU.md) FAILED.
ANR main stack впервые сохранён: native library open во время Firebase init;40% iowait.
Music paired bootstrap timeout не освобождает legacy browser reservation.
Причина I/O задержек и gate отсутствующего Navigator retry OPEN; исправление не выпущено.

3.4.4 SOURCE candidate: ограниченные повторные Music prepare после cold provider acquisition;
Navigator fresh-evidence wakeup с прежними guards. Native I/O root cause/FIELD OPEN.

3.4.4 опубликована07.11:2281Android/285tool PASS,7assets readback PASS.
Cold-boot FIELD и native I/O остаются OPEN; [протокол](docs/releases/3.4.4/README_RU.md).

07.11 FIELD3.4.4: Navigator2boot успешны по USER; Music3prepare/boot → endpoint_timeout.
[Причина выбора сервиса ещё OPEN](docs/geely-kx11/BOOT_344_FIELD_2026_11_07_RU.md).


## 07.11.2026 — Music Natro 2 / Natro 3.4.5: подготовка перед PLAY

Источник: Natro-diagnostics-1100753096801331388.zip, Music code24026523, Android9
ECARX KX11. ANR Main/onGetRoot и Media3Looper/onPlay совпадает с преждевременным
exact_session_play до bootstrap token. SOURCE/replay подтверждают путь и барьер
на стороне Natro; native deadlock cause полностью не доказана. В3.4.5 SOURCE/
TEST/APK PASS, FIELD OPEN. Music2/protocol1 остаётся совместимой без нового APK.
[Подробности и ограничения](docs/geely-kx11/MUSIC_PREPARE_PLAY_RACE_2026_11_07_RU.md).


07.11.2026: [FIELD3.4.5 — Music timeout и native Navigator ANR](docs/geely-kx11/BOOT_345_FIELD_2026_11_07_RU.md).
FIELD FAILED; candidate3.4.6/Music3, повторная аппаратная проверка OPEN.

## 12.11.2026 — Music3.4.7 boot observation
Подтверждены повторные PLAY после session dispatch при NONE/BUFFERING.
Offline root cause OPEN, отсутствие сети не доказано.
[Разбор](docs/geely-kx11/MUSIC_OFFLINE_2026_11_12_RU.md).

Music observation CI43243646046 PASS. Native prefetch-trigger can select
offline separately from connectivity; no field reason captured. See report.

Native wave diagnostics candidate: decision/selection events intercepted at exact
pinned telemetry/logger entries; journal export independent of boot. APK/FIELD OPEN.

13.11: targeted CI43365616986 PASS. Observer tail-replay rate loss corrected; native reason/online-result hooks checked against pinned Music3. Native body canonical restoration is a packaging gate. Full3.4.8/Music4 APK and ECARX gates remain OPEN until the release report.

### 26.11.2026. SSH для диагностики приборки

В индексе проверенных октябрьских архивов совпали SHA-256 имён /usr/sbin/sshd и /etc/ssh/sshd_config. Индекс подтверждает наличие файлов в образе. Активная служба SSH, ключ сервера, учётная запись и разрешение пересылки на конкретном автомобиле требуют отдельной проверки. В Natro она доступна в разделе «Диагностика → Доступ к QNX». [Подробности](docs/releases/3.5.8/README_RU.md).

### 27.11.2026. Регрессия доступа в 3.5.8

В журнале e18-305e скрытие полосы остановлено до чтения режима приборки, 253 результата no_transport. Проверка исходников выявила отклонение нормального ADB CNXN без AUTH и обязательный SSH для существующего QNX-сборщика. Прежний прямой канал к qconn 198.18.34.2:8000 восстановлен в кандидате 3.5.9. Причину конкретного отказа TCP/AUTH на машине журнал не содержит. Физическая проверка нового соединения остаётся открытой. [Протокол](docs/releases/3.5.9/README_RU.md).


### 27.11.2026 — опубликовано исправление ADB и QNX 3.5.9

Источник 269256bcafbb791f8bcb47a044ced39877aa6002. После исправления CNXN и выбора прямого QNX пройдены автоматические проверки и проверка публичного APK с прежним сертификатом. Для KX11 / ECARX Android 9 остаются открытыми фактическое подключение, сбор QNX и отсутствие белой полосы после установки. Доказательства выпуска и исходный отрицательный результат 3.5.8 сохранены в [протоколе](docs/releases/3.5.9/README_RU.md).

## ANCS и задержки — 01.12.2026

На ECARX Android 9 повторяются независимые случаи незавершённой регистрации, неполного Helper и раннего disconnect 22. [Сравнение исторических журналов](docs/ANCS_HISTORY_2026_12_01_RU.md) отделяет их от ложного READY при radio-off и задержки показа из-за main/QueuedWork. Системная причина остаётся OPEN; частые reassert и отключение C5 не доказаны как универсальное решение. Исправления 3.6.0 проверяются отдельно от FIELD, один owner и pairing сохраняются.


## 04.12.2026 — Natro3.6.6: новые прикладные FIELD-наблюдения

[Архив и границы](docs/diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_6_2026_12_04_RU.md):
ECARX Android9/KX11, ANCS initial READY3/3, APP_NAME pre-monitor до582мс,
Sprut DNS10–15с/cache до1.136с перед ONLINE, Navigator cold16–17с при сохранённых
startup milestones. Активный маршрут принят обоими CARD parser, HUD вызывает
renderer; физические пиксели и cluster draw OPEN. Music native сообщает
passive-session offline в двухcoldboot; причина/переход online неизвестны.
Новые vehicle ID/команды/маршруты не выбирались; внешний inputservice restart
не интерпретируется как неисправность оборудования. Сырые логи приватны,
runtime/APK прежние. Это ограниченное наблюдение, не общая приёмка автомобиля.


## 04.12.2026 — FIELD3.6.8: warm ANCS отказ и native offline queue

[Разбор](docs/diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_8_2026_12_04_RU.md) исправляет
первоначальное обобщение cold READY: после обновления ANCS не достиг READY
до radio-off, silent GATT/133 и повторный silent wrapper. Music6 подтвердил
native-applied OFFLINE; это не доказательство отсутствия интернета/режима текущего
звучащего трека. Sprut recovery сократил один вход до9.605с, другой20.059с сDNS;
полная стабильность OPEN. Navigator endpoint~16с и inactive route не закрывают
startup/active-card FIELD. Новых vehicle IDs/команд и физических выводов нет.

Комплект3.6.9/Music7 опубликован: [протокол](docs/releases/3.6.9/README_RU.md),
runtime327ededa,CI47396753156,publisher47399414037. SOURCE/TEST/APK/PUBLISH PASS,
FIELD остаётсяOPEN; новые vehicle IDs/маршруты и физические результаты не заявлены.

## 05.12.2026 — FIELD3.6.9

[Новый разбор](docs/diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_9_2026_12_05_RU.md):
KX11 Android9, warmANCS подключился безreboot,2coldREADY,Music2appliedONLINE,
Sprut3ONLINE/246devices. Новыеrecoveryветки не испытаны, причинностьgrace
не доказана (online<5с). Navформат2 принят, coldstartup~17с остаётся.
Старые133/offline/ANR отделены от369; новыйinputservice lifecycle не равен
Natrocrash. Новыхvehicle IDs/команд и подтверждённых физических пикселей нет.


## 05.12.2026 — SOURCE после FIELD3.6.9, кандидат3.7.0

[Разбор](docs/diagnostics/STARTUP_FIXES_3_7_0_2026_12_05_RU.md) связывает
повторное окно ANCS после второго процесса, лишние PM lookup Music и фоновый
приоритет Sprut KDF с конкретными исходниками. Nav native/XML startup остаётся
неразрешённым; sampler дополняется CPU и собственной задержкой, прозрачный
readback не означает отсутствия карты. Новых команд/ID/значений автомобиля нет.
SOURCE/локальные TEST отдельно от полного CI/APK и реального ускорения FIELD.

### Итог 05.12.2026 — 3.7.0 опубликована

[Протокол](docs/releases/3.7.0/README_RU.md): runtime6f799e88,
CI47509787384 (2808 Android / 396 Python, без ошибок и пропусков),
publisher47511195606 и независимый public readback PASS. Опубликованы
ANCS same-install/same-boot cooldown, Music lookup/deadline, Sprut KDF priority,
Nav CPU/probe diagnostics и bounded startup history; исправлена гонка общей
папки диагностических writers. SOURCE/TEST/APK/PUBLISH подтверждены отдельно.
Новых vehicle ID/команд/маршрутов нет; реальные скорости, vendor startup,
активная карточка, пиксели и полный restore на KX11 остаются FIELD OPEN.

## 09.12.2026 — FIELD3.7.8: различать source proof, consumer и экран

[Отчёт](docs/diagnostics/FIELD_3_7_8_2026_12_09_RU.md), KX11/Android9/API28,
архив SHA256256794080be7b28f5e632d9440f60f4e1a33b1591ef097c357f2a833c02c9d44.
USER подтверждает видимую подсказку у поворота при отсутствии основной HUD.
Consumer gap6,205с нельзя заменять source proof gap8,798с: fixed_command частично
поддерживает карточку. Приборка PARSE с layout cards=0 не доказывает её показ.
First-proof/revision change cause OPEN; source guards и исходная графика прежние.
ANCS восстановился в одном uptime, но отсчёт от второго процесса9,567с меньше
полного отсчёта от первого~16,7с; причина restart неизвестна. Только preExisting
уведомления не принимаются за успешную доставку нового popup. Sprut ONLINE3,126с.
Это прикладные наблюдения, не новые vehicle IDs/команды и не доказательство
физического эффекта shell/SDK. NAV_GUIDANCE/BLUETOOTH_COEXISTENCE остаются OPEN.


## 09.12.2026 — кандидат3.7.9: воспроизведённая software-причина первого proof

[Независимый source replay](docs/releases/3.7.9/card-independent/README.md) выявил
race: GPU readback может содержать новую native texture между request и callback,
когда request-time candidates ещё не включают её. Baseline378:2positiveRED и
15negativePASS; исправленный observer379:17/17PASS. Source SHA256
`8b0d736674aef1f1bc9b1a2c2f9ea1a6d591b127317240767c4d72bfdf28fb1d`.
Callback same-owner/association/geometry revisions учитываются в прежнем bounded
capture; новые competitor/geometry/later-tile unknown и исходные guards сохранены.
Это SOURCE/local TEST, не физическое измерение KX11 и не установленная причина
каждого FIELD gap. Main IPC notification вынесен из main без изменения vehicle
IDs/команд или route persistence. Full CI/APK/PUBLISH/FIELD ещё OPEN;
NAV_GUIDANCE и прежний отрицательный378 остаются OPEN.


## 09.12.2026 — 3.7.9: полный CI и фактическая signed APK-пара

[Release closeout](docs/tasks/2026-12-09-release-closeout-379.md) подтверждает
source51de68d4/tree81a77c45, полный CI48238167539 и independent recount:
2874Android/536XML+578Python,0failures/errors/skips. Окончательная signed пара
прошла independent signer/API28/payload/native boundary/11DEX pair checks.
[Actual native API](docs/releases/3.7.9/native-api-verification.json):32declarations
в signed Navigator379 и previous378 PASS. SOURCE/TEST/APK PASS; publisher48240371532
in progress, PUBLISH/readback OPEN на этой стадии. Это дополнение к scoped local
replay выше; прежние checkpoints и отрицательный FIELD378 не переписаны.
Новых vehicle IDs/команд нет. NAV_GUIDANCE/BLUETOOTH_COEXISTENCE остаются OPEN;
доставка callbacks, непрерывность pixels/карты и физическая установка не доказаны
метаданными APK или CI.


## 09.12.2026 — опубликованная3.7.9 и границы приёмки

09.12.2026 опубликован stable/latest **Natro/Navigator3.7.9**, release474749367/tag
`natro-v3.7.9`,09:03:36МСК. Runtime51de68d4/tree81a77c45; полный
CI48238167539:2874Android/536XML+578Python,0failures/errors/skips.
Independent signedAPK/API28/stable signer/payload/native boundary/11DEX pair
и32actual native API declarations PASS. Publisher48240371532 SUCCESS,
14assets/13SUMS; independent anonymous APK/updater readback53Natro/25Navigator
и every-path/blob/mode source5386files/623dirs/47exec/123489639blob bytes PASS.
SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN. Music8/Helper71/HUD Speed Bridge прежние.

[Public proof и FIELD limits](docs/releases/3.7.9/README_RU.md) дополняют предыдущие
SOURCE/APK checkpoints. NAV_GUIDANCE/BLUETOOTH_COEXISTENCE остаются OPEN;
отрицательный378 не отменён. Новых vehicle IDs/команд, физически подтверждённых
callback/rendering/latency или полной причинности прежних gaps эти проверки не дают.


## 09.12.2026 — FIELD3.7.9: размер подсказки не равен типу factory

[Новый отчёт](docs/diagnostics/FIELD_3_7_9_2026_12_09_RU.md), KX11/Android9/API28,
SHA2567f0ec71229317ee74f2acdb956cf63646cd4fdc0c79a7aee96d1916ca9f47960.
USER уточнил компактную дальнюю и более крупную ближнюю подсказку, не разделение
по наличию полос. Поддержка обоих известных Java factories не доказывает покрытие
этих визуальных вариантов. В33closed HUD unavailable(max28,266с) есть промежуток
подтверждённого native visual без main binding: proof может относиться к другому
будущему манёвру/LANE_SITE или не иметь raw payload. Identity/equality/поля перед
binding не записаны. Повторные association invalidations с mask2 указывают на
реально изменяющийся nextRoadName; причина изменения значения неизвестна.
Диагностические состояния не равны физическим пикселям; приборка с cards0 не
принимается по PARSE. NAV_GUIDANCE остаётся OPEN, старые отрицательные FIELD и
software evidence379 сохранены. Новых vehicle ID/команд/физических эффектов нет.

[Source-boundary replay](docs/diagnostics/card-variants-379-2026-12-09/README.md)
6/6PASS уточнил предел: native16×12 принимается, дополнительное fixtureGPU уменьшение
32×24→16×12 не распознаётся. Но actual379APK уже масштабирует SECONDARY75%
при создании bitmap (setAccent→setScale→BalloonTextureImpl.create), поэтому
известный native-путь не равен GPU-only fixture. SECONDARY→дальний поворот
в данной поездке и точная причина source/binding отказа не установлены.
ANCS warm379 восстановился после133 за56,028с от installer wall time; cold
READY13,223с monotonic и6Androidmirror notifications. Это не physical popup или
закрытие Bluetooth coexistence. Sprut после2DNS отказов ONLINE; последний native
Music queueOFFLINE не устанавливает текущий playback. Полный FIELD остаётся OPEN.


## 09.12.2026 — кандидат3.8.0: причина road callback и наблюдаемость

[Source-stage protocol](docs/releases/3.8.0/README_RU.md) и
[независимый replay](docs/releases/3.8.0/card-independent/README.md) связывают
road-only structural replacement между async GPU request/callback с доказанным
отказом получения нового proof379. Candidate проверяет актуальную новую texture
при прежних identity/route/owner/geometry/competitor/time/budget ограничениях,
сохраняет old trials конкурентами и non-road monotonic fence. Baseline15PASS/3RED,
final18independentGREEN; авторский scoped84PASS отдельно.18-я проверка выявила
промежуточный historical-rebox non-roadABA, отказ сохранён, исправление проверено.
Это причинный SOURCE result, не объяснение всех33fieldintervals или28с.

Диагностика CARD показывает native type/accent/dimensions, proof/current identity
relation, payloadmask и точную причину prebinding отказа без географии/roadtext.
Native SECONDARY75% уже включён в bitmap; far/near→accent FIELD mapping OPEN.
ANCS сохраняет первые delivery/mirror milestones в прежнем резерве, bounded
phase/first-owner timing и late outcomes; transport/retry/радио/Helper71 прежние.
Network/Music различают generation→ONLINE и историческую applied queue/возраст/PID;
нет новых network/BLE/PLAY/device действий ради снимка, nativeMusic8 не меняется.

ANCS50Python/32JUnit и network16JUnit/1capture scopedPASS; полныйCI/actualAPK/
публикация380/FIELD ещё OPEN. Новых vehicleID/команд/физических эффектов нет.
NAV_GUIDANCE/BLUETOOTH_COEXISTENCE остаются OPEN; native133/56с/DNS/physicalpixels
не объявлены исправленными. Старые отрицательные FIELD сохранены.


## 09.12.2026 — выпуск3.8.0: подтверждённые software gates, FIELD открыт

[Протокол](docs/releases/3.8.0/README_RU.md) и
[closeout](docs/tasks/2026-12-09-release-closeout-380.md): exact runtimeb7774037/
tree3231ba49, CI48339822655:2888Android/538XML+605Python all0, independent actual
signed pair/11DEX IPCchecks/native13classes32declarations PASS. Publisher48344439877,
release475458176/latest3.8.0,19:07:46МСК. Independent anonymous updater/APK54Natro/
26Navigator и every-path/blob/mode source5503files/636dirs/47exec/124412810bytes PASS
до docs branch advance. SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN.

Это дополняет scoped source доказательства CARD road-only first-proof race и
ANCS milestone retention. Первый failedCI48336370381/source dd8 не превращается
в PASS: fixture-only correction сохранён, production b777 byte-identical.
Новые native accent/bitmap/prebinding и ANCS/network/Music поля улучшают
наблюдаемость, но не доказывают far/near mapping, причину28,266с/всех33интервалов,
native133/56с или текущий режим Музыки. NAV_GUIDANCE и BLUETOOTH_COEXISTENCE OPEN:
непрерывность HUD/приборки/карты, callback delivery, CPU/GC/frame pacing,
новое уведомление/update безreboot/штатный Bluetooth и fullrestore/powerloss
требуют физических данныхKX11. Новых vehicle IDs/команд/физических эффектов нет;
старые отрицательные FIELD сохранены. Последующий docs commit не меняет runtime tag.


## 10.12.2026 — FIELD380: fixed→map acquisition и ограниченная положительная health-проверка

[Отчёт](docs/diagnostics/FIELD_3_8_0_2026_12_10_RU.md), архив SHA256
`4cd0bfde15aca9b3d6220f9dbd2c00de314937386c7d2974eb6fbc5bd732ec8a`,11channel hashes PASS.
USER подтвердил отсутствие основной при переходе к turn-adjacent подсказке;
время/целевой экран неизвестны. Три log gaps16,466/24,576/28,392с имеют active
route epoch4: fixed HIDDEN→stale, нового map proof нет. Это software-state,
не physical-duration. Native SECONDARY187×93 захвачен, затем PRIMARY322×163,
ещё12,930с до proof. Small factory не пропущен; причина candidate/pattern/pixel
verification OPEN. no_on_screen и pixel_mismatch имеют несколько source причин,
включая pattern=null, READY/no_proof после binding не означает исчезновение.
Cluster main cards0 не подтверждает физическую карточку по PARSE.

Currentwarm380 ANCS READY15,434с latest/24,239с firstprocess/31,555с installer,
свежая доставка с2submission одного delivery_id; late milestone после120с trace
сохранён. Нет current133/reassert; historical133/cold379 отдельно. Причина двух380
процессов неизвестна. CurrentSprut ONLINE3,632с configuration, Music freshappliedONLINE
age23,371с/currentplaybackUNKNOWN. ColdMusic33,138с379 включает mandatedWiFigate.
Новых retained ANR/crash нет; slowcache4248/4472мс не доказывают UI/CARD cause.
Retention253,928с/60,8%lifecycle+causal bytes и редактирование harmless timing_origin
ограничивают анализ; writer loss не установлен. NAV_GUIDANCE FIELD отрицательный,
BLUETOOTH_COEXISTENCE/physicalpopup/performance/restore OPEN. Новых vehicle IDs,
команд или runtime изменений нет; software release380 PASS не отменён.


## 10.12.2026 — кандидат 3.8.1: source geometry и границы диагностики

[Протокол](docs/releases/3.8.1/README_RU.md) и
[CARD production replay](docs/releases/3.8.1/card-callback/README_RU.md): смена
native размера/anchor во время первого readback ранее безусловно отклонялась,
даже если новая полная геометрия помещалась в старый capture. Кандидат проверяет
точные native pixels всех eligible current/future turns, сохраняя старых
конкурентов; непокрытая motion/shift область или конкурент оставляет UNKNOWN.
Не меняются TTL, scaling, opacity/details, route/owner/non-road ABA, freshness,
work/deadline limits. Author 117 PASS и отдельные independent 13 PASS
(baseline 8 PASS / 5 RED) доказывают source boundary, не все FIELD380 gaps.
Native compact bitmap уже захватывался; direct current-owner identity API не
найден, handoff по сходству текста/стрелки не добавлен. Семь field geometry-unknown
samples — корреляция; физическая причина остальных mismatch неизвестна.

Новые bounded acquisition/pattern/pixel причины различают непригодность образца,
projection/full-bounds exclusions и результаты matcher. Actual writer/TXT-export
сохранил полную synthetic CARD строку 1471 символ; Binder runtime не исполнялся.
[Journal review](docs/releases/3.8.1/journal-independent/README.md) подтверждает
агрегацию только трёх точных receipt-форматов, counts/firstlast, causal/transition
сохранность, clear/disable/export и operations reserve без ANCS transport changes.
Снижение bytes на 35,184% измерено replay старого FIELD380 input, а не поездкой381;
новая CARD нагрузка и потеря незавершённого RAM окна при process death отдельно.
Short Sprut origin сохраняет прежнюю redaction; DNS/auth/Music policy прежние.

Exact source publication/full CI/APK/public channel и FIELD ещё OPEN. Новых
vehicle IDs/команд/физических эффектов нет; NAV_GUIDANCE/BLUETOOTH_COEXISTENCE,
непрерывность HUD/приборки, CPU/GC/frame pacing, update/notification/BT/restore
не приняты. Отрицательный FIELD380 и старые133/DNS findings сохранены.


## 10.12.2026 —3.8.1: SOURCE/TEST/APK/PUBLISH PASS, FIELD отдельно

[Closeout](docs/tasks/2026-12-10-release-closeout-381.md): runtime317ec1db/
tree88214ad1, CI48486058783 и independent recount PASS:2894Android/540XML+
618Python,0failures/errors/skips. Actual signed pair/native API/IPC PASS;
publisher48581683163/release476897914/stable latest18:35:34МСК,14assets/13SUMS,
independent anonymous updater/APK55/27 и source5610files/647dirs/48exec/
125264584blob bytes PASS. Новый software evidence дополняет source checkpoint
выше; physical NAV_GUIDANCE/BLUETOOTH_COEXISTENCE не закрываются.
Новых vehicleIDs/команд/измеренных физических эффектов нет. Отрицательный FIELD380,
точная причина всех gaps,30мин/нагрузка/update/notification/BT/restore остаются OPEN.

## 10.12.2026 — KX11 с парой 3.8.1

Во время штатного обновления на Android 9 зарегистрированы шесть отказов GATT 133 до поиска сервисов iPhone. В следующей загрузке подписка ANCS достигла READY. Для карточки документация различает потерю подтверждения подсказки у поворота и смену самого манёвра. [Доказательства с точным временем и ограничениями проверки](docs/diagnostics/FIELD_3_8_1_2026_12_10_RU.md).
