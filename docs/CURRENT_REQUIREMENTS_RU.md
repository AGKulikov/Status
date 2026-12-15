# Действующие уточнения требований Natro

## 15.12.2026 · наблюдения 3.9.1

[Проверка двух журналов и сообщений на экране](diagnostics/FIELD_3_9_1_2026_12_15_RU.md). Для ANCS-001/002/004/006/013 различать смену владельца, занятое окно регистрации, подтверждение кода, системную пару и запись новой связи. Ошибка 133 в проверенных попытках не установлена. Полевая проверка не завершена. Требования и состав выпуска сохранены.

## 14.12.2026 · опубликована пара 3.9.1

[Отчёты проверки](releases/3.9.1/README_RU.md). SOURCE, TEST, APK, PUBLISH подтверждены для пары. Вопросы о дисплее, подключении телефона, реальных зазорах и паузах карты и музыки на KX11 остаются открытыми.

[Задача, условия и критерии](tasks/2026-12-14-fixes-391.md). CARD-009/022/024/025. По уточнению владельца в карточке манёвра два регулятора отступов. Поля едины по периметру, зазор одинаков между соседними показанными строками. Не делить свободную высоту на строки. CLUSTER-024. После раннего запуска Android повторно проверять возможность показа при пробуждении автомобиля. Уровни готовности ANCS и Helper различать. Остальные ограничения доверия, разрешения штатных экранов и защиты обновления сохраняются. [Условия проверки](releases/3.9.1/README_RU.md).

## 13.12.2026 — подготовка 3.9.0

[План исправлений](tasks/2026-12-13-fixes-390.md). Сопоставлять возврат предыдущего манёвра со свежим прогрессом маршрута. Готовить допустимую позицию знака заранее. При серии долгих отказов GATT учитывать свежую рекламу, сохранять поздний успех и раздельно учитывать сигналы после ответа. Для SprutHub перепроверять сеть во время DNS. Для Музыки проверять применение онлайн-очереди по событиям плеера. [Приёмка](releases/3.9.0/README_RU.md).


## 13.12.2026 — проверка 3.8.9 на KX11

[Частичная проверка](diagnostics/FIELD_3_8_9_2026_12_13_RU.md). Пять ошибок 133 на 3.8.8 до замены пакета и десять на 3.8.9. Проверка через 3,010 с сработала. За 11 мин 14 с ANCS не подключился. Время до 133 от начала вызовов каждого клиента составило 30,005–30,020 с на 3.8.9. Системные данные прочитаны в 15 снимках, связь таймера с конкретным клиентом требует проверки.

Основная карточка HUD передавалась во всех 22 контрольных записях. Дважды в данных возвращался прежний манёвр. На приборке новый знак с полосами дважды загружался при сохранении старого. На HUD при левом съезде между снятием и следующей готовностью прошло 9,79 с. Открыты актуальность подсказки, размещение и короткие прерывания на обеих картах. SprutHub восстановился после смены сети. Возврат Музыки в онлайн не подтверждён. Условия приёмки прежние.

## 13.12.2026 — выпуск 3.8.9

[Уточнения CARD, MAP, ANCS и DIAG](tasks/2026-12-13-fixes-389.md). При замене картинки в рамках одного манёвра сохранять показ только пока есть актуальные данные и свободное место. Сохранить постоянную основную карточку. После обновления раньше проверить зарегистрированный клиент без ответа, сохранив возможность принять позднее соединение. Для длительного ожидания и первой ошибки дескриптора дополнительно разрешить ограниченную системную диагностику без блокировки Bluetooth. [Проверки](releases/3.8.9/README_RU.md).

[Выпуск 3.8.9](https://github.com/AGKulikov/Status/releases/tag/natro-v3.8.9) опубликован 13.12.2026 в 13:24:00 МСК. [Исходный коммит](https://github.com/AGKulikov/Status/tree/c3c399837097679a16df5ac803ab9c52dad4105d) содержит код обоих приложений. [Сборка](https://github.com/AGKulikov/Status/actions/runs/49096167373) и [публикация](https://github.com/AGKulikov/Status/actions/runs/49097762005) завершены. Тесты Android (2963) и Python (678) прошли без пропусков. Подтверждены подписи двух APK на API 28, совпадение исходников, контрольных сумм и выбор обеих версий в канале обновлений. Проверка на KX11 остаётся открытой.

## 13.12.2026 — частичная проверка 3.8.8 на KX11

[Журнал поездки](diagnostics/FIELD_3_8_8_2026_12_13_RU.md) подтверждает непрерывность передачи основной карточки на отрисовку HUD и одно новое уведомление после обновления. Проверка знака на карте, связанных поворотов, реакции на код 162 и системной диагностики при разрыве остаётся открытой. Критерии приёмки сохранены.

## 13.12.2026 — выпуск 3.8.8

[Уточнения CARD, MAP, ANCS, DIAG и ADB](tasks/2026-12-13-fixes-388.md) заменяют зависимость нижней строки от возраста команды планшета. Следующая подсказка требует подтверждённой пары манёвров. При однозначном отказе 162 на текущий запрос атрибутов ANCS продолжать очередь. Для системной диагностики ошибок соединения использовать только проверенную локальную точку и известный ключ. [Проверки комплекта](releases/3.8.8/README_RU.md).

[Выпуск 3.8.8](https://github.com/AGKulikov/Status/releases/tag/natro-v3.8.8) опубликован 13.12.2026 в 11:32:27 МСК. [Исходный коммит](https://github.com/AGKulikov/Status/tree/baee50eb45487e228616c17f0df22436c23103df) содержит код обоих приложений. [Сборка](https://github.com/AGKulikov/Status/actions/runs/49086244956) и [публикация](https://github.com/AGKulikov/Status/actions/runs/49087336434) завершены. Тесты Android (2952) и Python (672) прошли без пропусков. Подтверждены подписи двух APK на API 28, совпадение исходников, контрольных сумм и выбор обеих версий в канале обновлений. Проверка на KX11 остаётся открытой.

## 13.12.2026 — ANCS после обновления до 3.8.7

[Полевая проверка](diagnostics/FIELD_3_8_7_2026_12_13_RU.md) показала обе подписки за 7,21 с после события замены пакета. Позже при запросе атрибутов возникла последовательность 162 → READY → 22 → READY. Новая доставка после восстановления остаётся открытой.

## 13.12.2026 — проверка нижней строки 3.8.7 на KX11

[Наблюдения на HUD](diagnostics/FIELD_3_8_7_2026_12_13_RU.md) дополняют CARD-011/012/018/025/026. Зафиксированы повтор основной подсказки в строке «затем» и мигание полос внутри карточки. GATE-036 и проверка на обоих экранах остаются открыты. Требования к основной карточке и отдельному знаку на карте сохраняются.

## 13.12.2026 — комплект 3.8.7 в ветке диагностики Bluetooth

[Задача и критерии](tasks/2026-12-13-factory-387.md) уточняют CARD-017/018/019/020/026 и MAP-033/054. Фабрика Яндекса получает данные текущего манёвра напрямую. Смена подсказки на планшете не управляет показом основной карточки HUD и приборки. Владелец подтвердил CARD-026. Основная карточка остаётся видимой при актуальных данных, знак у манёвра дополнительно показывается там, где для него есть место. Сохраняются диагностика ANCS-006 и условия повторов после замены APK. Модель 15 км воспроизводит геометрию на трёх масштабах. Испытания на KX11 открыты.

В [выпуске 3.8.7](https://github.com/AGKulikov/Status/releases/tag/natro-v3.8.7) от 13.12.2026 в 08:53:15 МСК сохранена постоянная основная карточка. Знак у манёвра дополнительный. Исходный коммит [`6fa420cbd3bcbb4d46208fc276552b827d24bd42`](https://github.com/AGKulikov/Status/tree/6fa420cbd3bcbb4d46208fc276552b827d24bd42) содержит код обоих приложений. [Сборка](https://github.com/AGKulikov/Status/actions/runs/49072186707) и [публикация](https://github.com/AGKulikov/Status/actions/runs/49073585223) завершены. Тесты Android (2935) и Python (670) прошли без пропусков. Подтверждены подписи двух APK на API 28, совпадение исходников, контрольных сумм и выбор обеих версий в канале обновлений. Проверка на KX11 остаётся открытой. [Протокол](releases/3.8.7/README_RU.md).

## 12.12.2026 — ошибки Bluetooth при подключении iPhone

[Диагностическая ветка и критерии ANCS-006](tasks/2026-12-12-bluetooth-error-diagnostics.md) добавляют регистрацию этапа и времени ошибки, а при включённом подробном журнале и доступном локальном ADB — сопоставление со сведениями Android 9. Условия повтора, единственного владельца и успешной подписки ANCS прежние. Код 133, отмена и повторная выдача номера клиента сами по себе не устанавливают причину. Изменения в исходниках, FIELD открыт.

## 12.12.2026 — проверка старой регистрации GATT

[В опыте с 1 000 входами](diagnostics/ble-2026-12-12/stale1000/README.md) номер клиента мог перейти к новой регистрации даже после двух проверок. В архиве подтверждено повторное использование номера. Принудительное вмешательство в системный стек не внедрено, критерии не менялись.

## 12.12.2026 — моделирование повторных открытий ANCS

[На стенде](diagnostics/ble-2026-12-12/variants1000/README.md) проверены 40 алгоритмов с одинаковыми входами. Вариант scan_mixed в основной серии получил 889 тестовых событий против 894 у базы, в контрольной 875 против 836. Выбран только для полевой проверки. Требования, лимиты и реализация приложения без изменений.

## 12.12.2026 — открытые клиенты ANCS после замены APK

[Сравнение реализаций и журналов](diagnostics/ble-2026-12-12/apk-examples/README.md) подтверждает различие между стартом приложения, подключением GATT и доставкой уведомлений. В исторических сеансах есть успешный ответ на повторную попытку через 15,520 с. Перенос чужого таймаута не принят. Критерии без изменений.

## 12.12.2026 — проверка системного состояния до открытия GATT

[На 1 000 синтетических входах](diagnostics/ble-2026-12-12/compare1000/README.md) опрос до регистрации без дополнительной паузы совпал с базой по всем первым открытиям. Пропуск по общему CONNECTED убрал 350 запросов, в том числе 200 случаев готовности ANCS. Опрос не заменяет проверку клиента и подписок. Полевой эффект остаётся открытым, критерии не менялись.

## 12.12.2026 — подключение при открытом GATT

[Уточнение к 13 сеансам обновления](diagnostics/ble-2026-12-12/reuse/README.md) исправляет трактовку gatt=false. Флаг локален для Natro. Общий профиль GATT не доказывает готовность живого клиента ANCS. Проверки действующего владельца сохраняются. Условия приёмки без изменений.

## 12.12.2026 — адрес iPhone после обновления

[Стенд Android 9 и сопоставление журналов](diagnostics/ble-2026-12-12/address/README.md) разделяют первичное сопряжение, выбор адреса, получение CONNECTED и готовность доставки ANCS. В трёх сеансах после 133 вторая попытка с сохранённой записью дошла до DELIVERY_READY. Причина декабрьских отказов остаётся открытой до синхронной записи HCI. Требования не менялись.

## 12.12.2026 — августовские системные дампы BLE

[Повторный анализ HCI](diagnostics/ble-2026-12-12/system/README.md) показал десять отмен BLE при действующем Classic и отдельное успешное соединение с распознанным приватным адресом. Нужна проверка на одном актуальном телефоне в момент 133. Порядок регистрации и условия приёмки без изменений.

## 12.12.2026 — получение данных iPhone через CarPlay

[Проверка iAP2 и интерфейсов KX11](diagnostics/phone-profiles-2026-12-12/carplay/README.md) оставляет открытыми доступ к полям питания и связи на этой машине, выдачу текста уведомлений и определение блокировки. Условия приёмки ANCS и Helper сохранены.

## 12.12.2026 — восстановление ANCS и DiPlay-Monjaro

[Проверка исходников DiPlay для KX11](diagnostics/phone-profiles-2026-12-12/diplay-133/README.md) не выявила обработчика GATT 133. Критерий READY в Natro Android Central остаётся прежним. Нужны обе подписки ANCS текущего сеанса. Состояние музыки и вызовов проверяется отдельно.

## 12.12.2026 — приложения Bluetooth на магнитолах

[Проверка DiPlay и аналогов](diagnostics/phone-profiles-2026-12-12/third-party/README.md) уточняет границы управления музыкой. Владелец другой KX11 проверил временное ограничение A2DP Sink при сохранении HFP. В локальных тестах воспроизведены невосстановимое начальное значение и расхождение подтверждения с повторным чтением. Для Natro FIELD остаётся открытым.

## 12.12.2026 — проверка сопряжения и приоритетов без машины

[Стенд Android 9 и разбор KX11](diagnostics/phone-profiles-2026-12-12/offline/README.md) подтверждают условный путь ответа при UID 0, ограничение штатного экрана и временный запрет по каждому профилю. Штатный сервис может вернуть приоритет 100. Долговременное правило, отсутствие конкурирующего окна и реальный результат сопряжения требуют проверки в автомобиле.

## 12.12.2026 — подтверждение прав ADB и системное сопряжение

[Семь отметок проверки root в Natro за 9–10 октября](diagnostics/phone-profiles-2026-12-12/pairing.md) относятся к HUD. В KX11 у сравнения числового кода есть отдельные проверки прав и пользователя. Возможность управления этой операцией через ADB на машине остаётся открытой.

## 12.12.2026 — возможности управления Bluetooth Classic

[Проверка ANCS-012 и ANCS-006](diagnostics/phone-profiles-2026-12-12/README.md) подтверждает раздельные команды в штатном DM 4.5.9.0. В Natro есть общий запрос. Обнаружен риск пропуска события A2DP Sink. Доступ приложения к раздельным командам и адресный запрет входящего подключения требуют проверки в автомобиле.

## 12.12.2026 — переход на новый iPhone

Уточнение владельца — смена произошла после 26 октября. В журнале 25 октября выбран один адрес, 7 ноября уже другой. 133 встречался при обоих. Во время запуска 3.4.1 с 08:47:59 восстановление ANCS по действующей записи заняло 349,310 с. Первичное добавление в период смены не зафиксировано. На стенде воспроизведены конфликт записи прежнего телефона и тайм-аут при запаздывании списка сопряжённых устройств. [Детали и ограничения](diagnostics/iphone-switch-2026-12-12/README.md). Исправления ещё не выпускались.

## 12.12.2026 — проверка регистрации iPhone

При задержке применения настроек команда может уйти прежнему телефону. При двойном запуске подтверждение первой попытки может получить вторая. После восстановления временной записи может остаться устаревшая копия в памяти. В журналах 13 запусков с отметкой обновления видна действующая привязка. Автоматическое удаление пары по 133 не обосновано. Продукт и политика сопряжения без изменений. [Проверки и ограничения](diagnostics/enrollment-2026-12-12/README.md).

## 12.12.2026 — результат проверки BLE

В 3.8.1 на KX11 после разрыва со статусом 40 обнаружено закрытие при поздней регистрации без реальных повторов. В ветке это решение воспроизведено. Долгие ответы 133 после обновления рассмотрены отдельно. Причина отказа контроллера остаётся открытой. Код приложений и требования сохранены. [Разбор и повторяемые проверки](diagnostics/ble-2026-12-12/README.md).

## 12.12.2026 — ANCS в отдельной ветке после 3.8.6

В `fix/ancs-package-update-133` после подтверждённой замены Natro два периода поиска ограничены восемью секундами при последовательных долгих ответах 133. Отказ до установки соединения исключён из причин очистки кэша GATT. Установщик и настройки прежние. [Исходники, ограничения модели и проверка на KX11](tasks/2026-12-12-ancs-update-133.md). Текущий выпуск 3.8.6 сохранён.

[Разбор работы до замены и правил Android и Apple](tasks/2026-12-12-ancs-update-133.md#как-применять-документацию-android-9-и-apple-ancs) дополняет диагностику. Отдельная служба в другом пакете остаётся гипотезой.

## 12.12.2026 — решение владельца для 3.8.6

Для CARD-017/018/019/026 исключается зависимость табличек от видимости и сравнения кадров основного Навигатора. Требования к подлинности ресурсов, маршруту и непрерывности сохраняются. Второе изменение ограничено восстановлением ANCS после установки. [Оба приложения 3.8.6 опубликованы и проверены](releases/3.8.6/README_RU.md). Пара доступна для обновления с 3.8.5. На KX11 требуется проверить смену подсказок на обоих экранах и новое уведомление с iPhone без перезагрузки. [Результаты и критерии](tasks/2026-12-12-guidance-ancs-386.md).

## 12.12.2026 — проверка кода 3.8.5 и прошлых поездок

В APK 3.8.5 подтверждены прямой запрос точки и дистанции манёвра NaviKit и интерфейс фоновой панели. Использование этих данных при переносе подсказки на карту остаётся открытым для CARD-017/018/019/026 и GATE-058/107. [Что нужно проверить на KX11](diagnostics/AUDIT_3_8_5_2026_12_12_RU.md#прямой-выбор-манёвра-в-navikit).

В журнале 3.8.4 уточнён последний перерыв до восстановления входа HUD — 21,876 с. На коде 3.8.5 воспроизведены потеря привязки при малом смещении и чужая дистанция при повторном использовании одной таблички. Экспериментальные изменения проверены отдельно. Полевые критерии CARD-018/GATE-058/107 и ANCS-001/GATE-096 открыты. [Исследование и ограничения](diagnostics/AUDIT_3_8_5_2026_12_12_RU.md).

## 11.12.2026 — опубликованный комплект 3.8.5

Сборка `685be445152f568a8ec614441afbcf307fde13a7` прошла 2898 Android-тестов и 635 Python-тестов. Опубликованная пара скачана независимо. На KX11 остаются открытыми CARD-018/GATE-107 и ANCS-001/GATE-096. В поездке нужно проверить переход от верхней таблички к подсказке у поворота и обратно на HUD и приборке, включая два близких однотипных манёвра. После обновления поверх 3.8.4 без перезагрузки магнитолы нужно дождаться READY, получить новое уведомление с iPhone и проверить штатные Bluetooth-профили. [Протокол выпуска](releases/3.8.5/README_RU.md).

## 11.12.2026 — переход таблички и восстановление ANCS в исходниках 3.8.5

Мост проверяет полный штатный образец у верхнего края карты в пределах допустимого смещения. Действуют прежние пределы захвата и проверка конкурирующих манёвров. Восстановление ANCS учитывает свежую рекламу сохранённого телефона, допускающую подключение, и ограничивает повторные прямые попытки после серии ошибок 133. Полевые критерии CARD-018/GATE-107 и ANCS-001/GATE-096 открыты. [Изменения и проверки](tasks/2026-12-11-field-fixes-385.md).

## 11.12.2026 — полевая проверка таблички и ANCS на 3.8.4

На KX11 штатная подсказка оставалась видна у поворота, а HUD не получил команду как минимум 21,03 с до выгрузки. Новый журнал зафиксировал свежую дистанцию отдельного экземпляра и несовпадение изображения. После установки без перезагрузки сервис ANCS запустился, но 11 попыток завершились ошибкой GATT 133. CARD-018/GATE-107 и ANCS-001/GATE-096 остаются открытыми. [Разбор поездки](diagnostics/FIELD_3_8_4_2026_12_11_RU.md).

## 11.12.2026 — опубликованный комплект 3.8.4

Natro 208021417 и Навигатор 739564661 опубликованы для обновления поверх 3.8.3. Проверены тесты сборки `f73f93d0e3b770c7a1f399b4da4a26c6ecd446f8` (2897 Android и 630 Python), подписи обоих APK на Android 9, общедоступные файлы и архив исходников. Исправление маршрутной точки воспроизведено на стенде. Полевой переход к подсказке у поворота на KX11 остаётся открытым для CARD-018/GATE-107. [Протокол 3.8.4](releases/3.8.4/README_RU.md).

## 11.12.2026 — переход к подсказке у поворота в исходниках 3.8.4

Для CARD-017/018/019/026 и GATE-058/107 исправлена привязка подсказки к позиции на активном маршруте. В стендовом сценарии два маршрута проходят через один перекрёсток. Код 3.8.3 мог присвоить полосам другого маршрута ключ текущего манёвра. Сквозной тест с двумя правыми поворотами подтвердил получение штатной стрелки и обновлённого расстояния для текущего манёвра после скрытия верхней таблички. Дополнительно исправлена гонка при смене положения метки между отрисовкой и чтением её точки крепления. Для просмотра данных до первой привязки журнал теперь различает обновления расстояния у нескольких экземпляров подсказки. Проверенные Java-интерфейсы основного окна Навигатора дают содержимое экземпляра и позицию аннотации раздельно. После смены формы приложение по-прежнему проверяет штатное изображение. Величина перерыва при съезде и развороте на новой версии требует поездки на KX11. [Исправление и проверка координат](tasks/2026-12-11-384-route-annotation.md) · [Проверка источников в подписанном Навигаторе](tasks/2026-12-11-384-native-source.md) · [Данные до первой привязки](tasks/2026-12-11-384-map-command-observation.md).

## 11.12.2026 — полевой результат после установки 3.8.3

На KX11 при прямом обновлении с 3.8.1 без перезагрузки ANCS восстановил доставку и передал новое уведомление окну. Разрыв работающего соединения со статусом 19 был устранён за 7,8 с. При двух манёврах HUD терял входные данные на 36,74 и 29,25 с. Все сохранённые результаты распознавания обходились без отказа по лимиту пар. Полевая непрерывность CARD-018/GATE-107 и физическая видимость уведомления ANCS-001/GATE-096 остаются открытыми. [Полевой разбор](diagnostics/FIELD_3_8_3_2026_12_11_RU.md).

## 11.12.2026 — опубликованный комплект 3.8.3

Natro 208021416 и Навигатор 739564660 доступны для установки поверх 3.8.2. Полная сборка исходников `a6165cd7b0b547e8a59aef4302a13c2bad3eefcb` прошла 2896 Android-тестов и 624 Python-тестов. У обоих APK проверены подпись и параметры обновления. Публичные файлы и архив исходников сверены. Полевые проверки подсказки и ANCS остаются открытыми. [Протокол выпуска](releases/3.8.3/README_RU.md).

## 11.12.2026 — подготовка 3.8.3

Для установки поверх 3.8.2 выбраны коды Natro 208021416 и Navigator 739564660. В Навигатор входит [исправление пропуска видимой таблички](tasks/2026-12-10-card-budget-repair.md). Для прежних резервных копий Natro обновлена верхняя граница совместимости. [Проверки подготовки](tasks/2026-12-11-383-packaging.md).

## 10.12.2026 — регрессия захвата основной таблички в опубликованной 3.8.2

На неподвижной карте с десятью возможными позициями и восемью вариантами изображения наблюдатель 3.8.2 может прервать поиск по лимиту 64 пар до первого захвата. На том же входе 3.8.1 правильно определяет центральный манёвр. Это результат сравнительного стенда на двух размерах экрана. Из 60 разных проверенных диагностических выгрузок последняя относится к 3.8.1. Частота этого отказа на автомобиле пока неизвестна.

В рамках действующих требований к идентичности и однозначности подсказки исправление должно сохранять общие ограничения работы и времени. Нельзя подтвердить манёвр, если при измеренном смещении возможен непроверенный конкурент. Выпущенной остаётся пара 3.8.2. [Сравнение версий и полевые результаты](diagnostics/AUDIT_THROUGH_3_8_2_2026_12_10_RU.md) · [Исправление и критерии проверки](tasks/2026-12-10-card-budget-repair.md).

## 10.12.2026 — выпуск 3.8.2

Комплект 3.8.2 для установки поверх 3.8.1 опубликован 10.12.2026 в 19:26:55 по Москве. Полная сборка прошла 2895 Android-тестов и 622 Python-тестов. Ошибок и пропусков нет. Проверены обе копии 540 XML-отчётов и профильные тесты восстановления ANCS и переходов таблички. На автомобиле остаётся проверить получение нового уведомления после обновления без перезагрузки магнитолы, а также видимость и правильность стрелки при смене формы таблички на HUD и приборке. [Протокол](releases/3.8.2/README_RU.md).

## 10.12.2026 — проверка 3.8.1 в автомобиле

После штатной установки ANCS шесть раз получил ошибку 133. Первое зарегистрированное успешное соединение относится к следующей загрузке. В том же архиве HUD ждал пригодную команду 25,831 и 22,615 секунды. К концу второго интервала изменился манёвр. При разработке 3.8.2 обязательны проверка первой привязки и смены подсказки, защита от чужого манёвра и восстановление ANCS при обновлении без перезагрузки. [Полевой отчёт](diagnostics/FIELD_3_8_1_2026_12_10_RU.md) и [критерии](tasks/2026-12-10-field-fixes-382.md).

## 10.12.2026 — выпуск 3.8.1: SOURCE/TEST/APK/PUBLISH PASS

**SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN.**
[Протокол381](releases/3.8.1/README_RU.md),
[closeout](tasks/2026-12-10-release-closeout-381.md),
[матрица](releases/3.8.1/acceptance-summary.md).
Runtime `317ec1db814dc778b7908f86b401747c52ee70fe`, tree
`88214ad126936e8cfe85d878d851236f292be504` опубликованы и сверены.
Полный CI48486058783 SUCCESS; independent recount:2894Android/540XML+618Python,
0failures/errors/skips, copiesXML совпали, required381migration case исполнен.
Local/scoped/repeated counts отдельно. Actual signed pair/API28/native API/IPC PASS.
Publisher48581683163 SUCCESS; stable/latest release476897914/tag natro-v3.8.1
опубликован10.12.2026 в18:35:34МСК (15:35:34Z).14assets/13SUMS и оба publisher
archives подтверждены; independent anonymous updater/APK55/27 и every-path/blob/
mode source inventory5610files/647dirs/48exec/125264584blob bytes PASS.
Source branch иtag были317ec1db до source readback; closeout публикуется отдельным
документационным коммитом, runtime tag/archive/APK неизменны.

Geometry callback fix и bounded journal входят в frozen source; source/identity/
freshness/ABA/budgets/полная область проверки не ослаблены. Пара414/658,
backup335…413→414; прежние settings/schema/roots/directinstaller/ANCS/радио/DNS/
Music8/Helper71 сохраняются. История отрицательного FIELD380 и первая local
Python environmental failure не переписываются. Непрерывность обеих карточек,
30мин/performance/update безreboot/новое уведомление/Bluetooth/restore остаются OPEN.

## История статуса до завершения381

Редакция10.12.2026. Текущий опубликованный выпуск —3.8.0.
09.12.2026 опубликован stable/latest **Natro/Navigator3.8.0**, release475458176/tag
`natro-v3.8.0`, **19:07:46МСК**. Runtime `b7774037f10cc88e5476e34bf977105d23b1beef`,
tree `3231ba49b17e4f43330db122fbc8c6095c4b052e`. Полный CI48339822655:
**2888Android/538XML+605Python**,0failures/errors/skips; independent recount и3archives PASS.
Independent signedAPK/API28/stable signer/payload/native boundary/11DEX pair checks
и13classes/32actual native API declarations PASS. Publisher48344439877 SUCCESS,
14assets/13SUMS; independent anonymous APK/updater54Natro/26Navigator и source
5503files/636dirs/47exec/124412810blob bytes PASS до docs branch advance.
**SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN.** Music8/Helper71/HUD Speed Bridge прежние.

[Протокол380](releases/3.8.0/README_RU.md),
[closeout](tasks/2026-12-09-release-closeout-380.md),
[матрица](releases/3.8.0/acceptance-summary.md);449canonical rows.
Первый CI48336370381/dd8e7ca остаётся FAIL, fixture-only correction10localPASS
и новый полный CI605Python сохранены отдельно. Production b777 byte-identical
кdd8. Source guards/direct installer/ANCS retry/радио/nativeMusic8 прежние;
новая диагностика и causal CARD/retention fix не закрывают отрицательный FIELD379.
Документационный commit публикуется отдельно; runtime tag/archive остаютсяb777.

## В работе — 3.8.1 после FIELD380

[Протокол кандидата](releases/3.8.1/README_RU.md),
[поручение и prerecord](tasks/2026-12-10-improvements-381.md). Prerecord 2728eb7b
опубликован до production edits. Scoped SOURCE/local TEST: исправлен blanket
geometry отказ callback при полном покрытии точного native bitmap и motion
footprint исходным crop. Полный current/future candidate universe и прежние
source/identity/owner/epoch/non-road ABA/opacity/details/freshness/budgets сохранены.
117 author tests PASS; отдельная independent матрица baseline 8 PASS / 5 RED →
13 PASS. Новые bounded причины acquisition/pattern/pixel не равны FIELD cause.

Журнал агрегирует три точных receipt-формата за 30 с, сохраняет counts/firstlast,
causal и другие transitions, защищает system-process в operations. Short Sprut
origin проходит прежний secret filter. Baseline 3 FAIL → 16 actual-journal PASS
и 7 JUnit отдельно; independent review и complete CARD line export PASS.
Replay старого input дал −35,184% bytes, не измерение всей нагрузки 381/KX11.
Пара 414/658, backup 79 версий 335…413→414; 3-owner review/inventory 101 PASS,
98 owners/policies/defaults/schema прежние. Music8/Helper71/ANCS/радио/direct
installer/DNS/auth/native Music не менялись.

[Полный local Python](releases/3.8.1/local-python-suite.json): 618 PASS, 0 failures/
errors/skips после восстановления prerequisites; первая environmental попытка
сохранена отдельно. Полный CI/APK/PUBLISH381 и exact published runtime остаются
OPEN до отдельных receipts. [Local evidence](releases/3.8.1/local-verification.md)
не складывается с CI. 380 остаётся опубликованным; отрицательный FIELD380,
физические оба экрана/30мин/performance/update/BT/restore остаются OPEN.

## FIELD10.12.2026 — карточка продолжает пропадать в3.8.0

[Новый разбор](diagnostics/FIELD_3_8_0_2026_12_10_RU.md): USER подтвердил исчезновение
основной при переходе штатной подсказки к повороту; экран/время не уточнены.
Три active epoch4 logical-source gaps16,466/24,576/28,392с: fixed HIDDEN→stale,
map proof ещё отсутствует. Compact SECONDARY187×93 захвачен; даже после первой
PRIMARY322×163 ещё12,930с до proof. Пропущенный small factory не подтверждён;
причина candidate/pattern/pixel verification неизвестна, guards не ослабляются.
CARD FIELD отрицательный; software intervals не равны измеренным pixels.

Текущий warm ANCS380 READY31,555с от installer/15,434с от latest process и свежая
доставка с2Android submissions одного delivery_id; physical popup OPEN.
Sprut ONLINE3,632с от configuration, Music fresh appliedONLINE/currentplaybackUNKNOWN.
Старые133/DNS/coldMusic относятся379. Новых retained ANR/crash нет; slowcache
4,248/4,472с не доказывает UIfreeze. Retention253,928с и redacted harmless field
ограничивают диагностику. [Checkpoint](tasks/2026-12-10-field-380-review.md).
Runtime/релиз не меняются: SOURCE/TEST/APK/PUBLISH380 PASS, FIELD acceptance OPEN.

## История опубликованного выпуска3.7.9

Редакция09.12.2026. 09.12.2026 опубликован stable/latest **Natro/Navigator3.7.9**, release474749367/tag
`natro-v3.7.9`,09:03:36МСК. Runtime51de68d4/tree81a77c45; полный
CI48238167539:2874Android/536XML+578Python,0failures/errors/skips.
Independent signedAPK/API28/stable signer/payload/native boundary/11DEX pair
и32actual native API declarations PASS. Publisher48240371532 SUCCESS,
14assets/13SUMS; independent anonymous APK/updater readback53Natro/25Navigator
и every-path/blob/mode source5386files/623dirs/47exec/123489639blob bytes PASS.
SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN. Music8/Helper71/HUD Speed Bridge прежние.

[Протокол](releases/3.7.9/README_RU.md),
[closeout](tasks/2026-12-09-release-closeout-379.md),
[матрица](releases/3.7.9/acceptance-summary.md);449canonical rows.

## История подготовки3.8.0 после FIELD379

USER поручил доработать все выявленные проблемы и улучшить логи.
[Prerecord380](tasks/2026-12-09-improvements-380.md), ветка release/natro-3.8.0
от2e3fa29e; prerecord686c2db4 опубликован. Scoped SOURCE/local TEST: CARD road-only
callback fix/84author +18independentGREEN отдельно после сохранённого ABA blocker;
ANCS milestone retention+phase timing50Python/32JUnit; network provenance16JUnit+
1capture; backup78sources335…412→413. Номера413/657. Source/identity/freshness,
sole-owner/drain/direct installer прежние; native133/56с/DNS не объявлены устранёнными.
Music8/Helper71 прежние.3owner review/inventory101/unit6/archivecore1PASS;
production scopes frozen; первый source dd8e7ca/tree5ad06ba опубликован и сверён.
CI48336370381 FAIL: Android2888/538XML и assemble PASS, Python596/errors1 из-за
пропущенного MusicWaveProvenance в старом extraction fixture; его9сценариев не
выполнились. [Receipt](releases/3.8.0/ci-first-attempt.json) сохраняет отказ.
Test-only correction выполнен:9historical+1provenance capture PASS, production и
assertions прежние. Новый exact source и полный CI обязательны;
final CI/APK/PUBLISH380 OPEN;
379 остаётся последней опубликованной, прежний отрицательный FIELD не отменён.
[Протокол380](releases/3.8.0/README_RU.md), [матрица](releases/3.8.0/acceptance-summary.md).

## FIELD 09.12.2026 — задержка карточки сохраняется в3.7.9

[Новый разбор](diagnostics/FIELD_3_7_9_2026_12_09_RU.md): USER уточнил компактную
дальнюю подсказку и более крупную при приближении, не вариант с полосами/без.
33closed HUD unavailable, max28,266с; это программные состояния, не измеренные
пиксели. Native matched может существовать без current-primary binding; тип,
identity и готовность payload кандидата в текущем журнале не различены.
Повторный mask2/nextRoadName churn отзывает association, причина смены поля OPEN.
Actual379APK: native SECONDARY75% уже включён в bitmap до observer; его связь
с дальним видом USER не доказана. Конкретная причина задержки и приборка OPEN. Runtime/APK
прежние; SOURCE/TEST/APK/PUBLISH379 сохранены, FIELD непрерывности не принят.
[Checkpoint](tasks/2026-12-09-field-379-review.md).

## История текущей карты до выпуска379

Редакция 09.12.2026. Опубликованы Natro/Navigator3.7.8; Music8/Helper71 прежние.
Runtime `4ade5d32623fc1b84a29fef648db3aa62695f81d`, tree
`ab36e63eda08855a5eae5e7c302a996267743358`. SOURCE/TEST/APK PASS:
CI48108638189 —2859 Android/535 XML и568 Python,0failures/errors/skips;
независимые recount, stable signed pair/API28/native boundary/actual DEX PASS.
Publisher48112337375 SUCCESS, release474052483/tag natro-v3.7.8,
stable/latest08.12.2026 в19:59:43МСК;14assets/13SUMS и anonymous source inventory
5309files/122755787blob bytes/47executable modes PASS. [Независимый anonymous
APK/updater readback](releases/3.7.8/independent-public-channel-verification.json)
подтвердил обаAPK/API28/stable signer и выбор378 из52Natro/24Navigator manifests.
SOURCE/TEST/APK/PUBLISH PASS. [Протокол](releases/3.7.8/README_RU.md),
[closeout](tasks/2026-12-08-release-closeout-378.md);449canonical rows. FIELD открыт.

## Этап подготовки — кандидат3.7.9 (до публикации)

USER поручил исправить весь новый разбор. [Prerecord379](tasks/2026-12-09-improvements-379.md),
ветка release/natro-3.7.9 от09fde454. Scope: причинное исправление CARD first-proof/
revision/handoff и main IPC clear/onUnbind; bounded диагностика, прежние guards.
ANCS/Sprut logic не расширяется без доказанного дефекта. План412/656 и explicit
backup378→379; Music8/Helper71 прежние. Exact SOURCE51de68d4/tree81a77c45 и полный
CI48238167539 PASS:2874Android/536XML+578Python,0failures/errors/skips; независимый
recount/3archives PASS, migration testcase исполнен. [Продолжение выпуска](tasks/2026-12-09-release-closeout-379.md).
На этой стадии independent signedAPK review PASS; PUBLISH/readback/FIELD были OPEN. Итог публикации379 указан в шапке. CARD GPU-advance race подтверждён production replay:
baseline15negativePASS/2positiveRED, candidate17/17PASS, independent/root review
PASS. Это не установленная причина каждого FIELD gap. Backup/main IPC/tooling
scoped checks PASS; inventory101 после review2owners PASS. История опубликованной378
выше и её отрицательный CARD FIELD сохраняются.

## FIELD 09.12.2026 — основная карточка всё ещё пропадает

[Новый разбор](diagnostics/FIELD_3_7_8_2026_12_09_RU.md): обе378 активны; USER
подтверждает отсутствие основной при видимой подсказке у поворота. Четыре
HUD diagnostic unavailable0,631/3,530/1,235/6,205с; это не measured pixel gaps.
Отдельный source-proof interval8,798с не равен отсутствию основной. Приборка
layout cards=0, её физическая карточка по PARSE не принимается. FIELD CARD
отрицательный; first-proof/revision/handoff cause OPEN. ANCS READY9,567с от
последнего процесса /~16,7с от первого, без133 в текущем хвосте; fresh notification
не проверено. Sprut ONLINE3,126с. Main IPC watchdog2,462с относится к outgoing377.
[Checkpoint](tasks/2026-12-09-field-378-review.md); runtime/APK378 прежние.

[Новый FIELD377](diagnostics/FIELD_3_7_7_2026_12_08_RU.md) отрицательный по CARD:
USER подтвердил исчезновение HUD-таблички при видимой штатной подсказке.
13 diagnostic unavailable/12 recoveries, max closed29,764с и последний24,912с
до конца хвоста; это интервалы состояний, не измеренные pixel gaps. Fixed stale/
unbound map, конфликт strict matches после route reset и отдельный road-field
churn различены. ANCS warm READY через78,441с от outgoing375 installer,
с двумя133; новое notification submission до reboot, следующий cold READY12,298с.
Таймеры8с работали. Direct outgoing377 installer не испытан. Нового вечернего
ANR/crash нет в retained каналах; latest Sprut ONLINE/Music ONLINE положительны
в пределах записей. [Checkpoint](tasks/2026-12-08-field-377-review.md): причинные
исправления/общие FIELD gates OPEN, runtime/APK377 прежние.

## Предыдущий выпуск — 3.7.8

Работа378 разрешена USER «Исправляй все» по дополнительному архиву:
[prerecord](tasks/2026-12-08-improvements-378.md), ветка release/natro-3.7.8 от79abb895.
CARD lifetime отрицательных конкурентов/action identity и bounded ambiguity
evidence; ANCS исключает новый late133 retry budget после двух фактически выданных
enrolled reasserts при сохранении8с текущей попытки и close/drain. Direct installer
прежний. Добавлена owner-unbound группа только для основной карточки при полном
равенстве независимо подтверждённых native payload/pixels/identity; карта не
получает group artwork. Полный candidate universe, original native timing,
contentRevision/ABA и mutation guards проверяются до выдачи. Failed native setter
отзывает affected cached field до успешного decoded того же setter. Версии411/655
опубликованы; SOURCE/TEST/APK/PUBLISH PASS, physical FIELD отдельно.
Первый CI48105447188:2859Android/3assertion failures/0errors/skips, fullPython не
начался; [diagnosis](releases/3.7.8/failed-ci-run1/failure-diagnosis.json) установил
три устаревших source-call literal checks. Test-only correction сохраняет runtime
и прежние guards; потребовался новый полный CI.545d2949/failed run остаются историей.
SOURCE после test-only correction — `4ade5d32623fc1b84a29fef648db3aa62695f81d`,
tree `ab36e63eda08855a5eae5e7c302a996267743358`, опубликованы/remote verified.
LOCAL568 сохраняет исходный snapshot до трёх contract правок;29GREEN/22behavioral
repeat не прибавляются к полному CI.
[Новый CI48108638189](https://github.com/AGKulikov/Status/actions/runs/48108638189)
от94a7fd83dec01afa8f872b18c835de9a9c8223a4 завершён SUCCESS:2859 Android/535 XML
и568 Python,0failures/errors/skips. Независимый recount, две byte-identical XML
копии, required migration case и три прежних failed contracts PASS.
APK PASS: stable signer/API28/v2/v3/alignment, install-over377 metadata,
actual DEX pair и native boundary независимо проверены. Publisher48112337375
SUCCESS; независимый PUBLISH/readback PASS. [Closeout378](tasks/2026-12-08-release-closeout-378.md).

[Дополнительный FIELD377](diagnostics/FIELD_3_7_7_EXTRA_2026_12_08_RU.md): тот же
процесс, +445,872с,11channel SHA/size/CRC PASS. Прежний open interval закрыт на
101,270с;34дополнительных closed HUD-unavailable, max41,406с. Это diagnostic
state intervals, не physical pixel gaps. Новых ANCS connect/error callbacks,
ANR/crash/DNS в retained delta нет. SprutRPC47мс и движение media position
положительны; новый ONLINE commit Music не записан. Прежние negative FIELD и
неизвестная причина всех gaps/native133 сохраняются.

## Сохранённая история377

[Состав](tasks/2026-12-08-card-377.md): устранён доказанный rank5 false-negative
matcher; strict pixel predicate прежний, bounded witness/общий capture budget и
cooperative deadline ограничивают работу. UNKNOWN не считается absence/mismatch,
не доказывает uniqueness рядом с неизвестным конкурентом и не обновляет freshness.
Route/owner/association/identity и карта NAV-019 сохраняются. Новый Android
backup case разрешает explicit restore376→377 при ceiling410, defaults/schema прежние.
Versions Natro208021410/Navigator739564654; direct updater, ANCS и bridge376 сохранены.

[Матрица](releases/3.7.7/acceptance-summary.md), [CI](releases/3.7.7/independent-ci-test-recount.json),
[APK](releases/3.7.7/independent-apk-verification.json) и
[closeout](tasks/2026-12-08-release-closeout-377.md) разделяют уровни evidence.
LOCAL542/focused/internal/research counts не прибавляются к полному CI2854/542.
[Observer benchmark](releases/3.7.7/performance/REVIEW.md):21cases×30,
630/630fresh у baseline/final,0retained-only; смешанные CPU результаты не равны
KX11 latency/CPU PASS. Native/raster вызов отменяется после возврата, не preemption.

[FIELD375](diagnostics/FIELD_3_7_5_2026_12_08_RU.md) сохраняет post-update ANR и
8HUD diagnostic unavailable/7recoveries; это не измеренные pixel gaps.
Причинность25с gap/native133/ANR и физическая непрерывность HUD/приборки,
CPU/frame pacing/cold-start/update без reboot/restore/powerloss OPEN.
Source-defect proof и software fix377 не отменяют прежние отрицательные FIELD.

## Приоритет и смысл статусов

Текущая программная работа — [3.7.9](tasks/2026-12-09-release-closeout-379.md):
CARD callback revision и bounded main IPC опубликованы как stable/latest379.
SOURCE/full TEST/APK/PUBLISH PASS; independent public readback и source inventory
завершены. FIELD, KX11 CPU/GC/frame pacing остаются открытыми.
История378 и отрицательные наблюдения не отменены.

Предыдущая программная работа — [3.7.7](tasks/2026-12-08-card-377.md): продолжить CARD
исправление доказанного top4 false-negative с bounded witness/UNKNOWN через весь
observer. SOURCE/correctness/whole-observer executor review и LOCAL Python542 PASS;
SOURCE377 `7adf411583b4d0a9244364d88d84e0ac46ca33f3` опубликован/remote verified;
полный CI48010991850/recount2854Android/535XML+542Python PASS;
APK/PUBLISH377 PASS; stable/latest377 подтверждён public readback/source inventory.
Strict pixel/identity/freshness и карта NAV-019 не ослабляются; полный capture
budget/uniqueness/две подтверждённые отсутствия проверены в bounded corpus.
[Report377](releases/3.7.7/local-verification.md): mixed CPU timings,630/630fresh
на21cases без retained-only; физические CPU/пиксели/непрерывность FIELD OPEN.


Решение и реализация08.12 — [3.7.6](tasks/2026-12-08-update-ancs-376.md).
Пользователь отверг принудительное завершение процесса как решение ANCS при
обновлении и поручил вернуть прежний direct download→verify→Android installer.
Специальный installer handoff ради остановки ANCS отменяется; общие sole-owner,
teardown/drain, epoch/peer, bounded retry/accepted-wait guards сохраняются.
Проверки APK, единая кнопка проверки и по одной «Обновить» для трёх приложений
остаются обязательными. Штатный restart при package replacement не исключается.
SOURCE `d272dc9c8a6b6e413d3125cd5004774182ee44c6` опубликован:
прямой installer, safe ANCS cleanup и exact failed-endpoint teardown Navigator.
[Протокол376](releases/3.7.6/README_RU.md): CI48002248444 SUCCESS,
независимый recount2853 Android/535 XML и528 Python без ошибок/пропусков;
[APK](releases/3.7.6/independent-apk-verification.json) PASS, включая stable signer,
exact API28/v2/v3/one signer/zipalign/install-over375 metadata и11actual DEX checks.
PUBLISH PASS; workflow и независимый public readback/updater50/22 PASS. [LOCAL TEST](releases/3.7.6/local-verification.md)
528Python, updater6tests/14scenarios +8, ANCS54distinct, bridge8 не складываются с CI.
Release migration ceiling408→409 и отдельный новый Android case прошли CI.
[Storage review376](backup/2026-12-08-storage-review-376.json): проверены4изменённых
source owners, остальные97/все политики сохранены; inventory101 и6tests PASS.
Физический full restore/power-loss остаётся отдельным FIELD gate.

[Исследование CARD](diagnostics/card-proof-research-2026-12-08/README_RU.md)
доказало на synthetic capture false-negative в top4 matcher: единственное валидное
совпадение оказалось за четырьмя строго проверяемыми кандидатами. Production
matcher/observer376 были прежними; отдельный research-прототип в376 не интегрирован.
В377 matcher/observer исправлены и проверены по S343/S344, включая UNKNOWN/uniqueness/
absence и executor performance. Причинность полевого25с gap и KX11 FIELD OPEN.
Capture review не доказал ошибочное отбрасывание текущей текстуры по900мс;
изменять TTL/identity по этому исследованию не обосновано.

Сначала действует прямое указание пользователя, затем конкретное более позднее уточнение того же требования. Дата старой записи, номер версии или расположение ниже в файле сами по себе не доказывают отмену требования. Реестр смешивает обратную и прямую хронологию: нельзя автоматически выбирать последнюю строку как актуальную.

Постоянные REL-001…017, ограничения публикации чужих материалов и ключей, стабильная подпись, сохранение данных, правила versionCode и формата версии продолжают действовать. SOURCE/TEST/APK/PUBLISH не закрывают FIELD. Старые отрицательные результаты не исчезают после новой сборки.

## Проверенные уточнения

| Область / ссылки на ID | Действующая формулировка | Подтверждение / остаётся открытым |
|---|---|---|
| Выпуск3.7.1, MAP/CARD/NATRO-031/DIAG/REL | Единый layout/footprint, current-owner readiness, runtime composition и newest native command; retired события Sprut сохраняют историю без замены current state. Настройки, геоточки, MAP-040 и прежние guards сохраняются. | [Матрица](releases/3.7.1/acceptance-summary.md). SOURCE/TEST/APK PASS: public e2e830aa/tree f103d9d, CI2816/452 без ошибок/пропусков; stable signed pair проверена. Publisher47665010593/public readback PASS; FIELD OPEN |
| Выпуск, REL-003/004/005/007/010 | Natro3.7.8/code208021411, Navigator3.7.8/code739564655; Music8/Helper71 прежние. | SOURCE/TEST/APK PASS; CI2859/568, publisher48112337375/release474052483 SUCCESS;14assets/13SUMS/source inventory и independent public APK/updater52/24 readback PASS. [Протокол](releases/3.7.8/README_RU.md). FIELD OPEN |
| ADB-002 | ADB принимает CNXN и штатный AUTH. Сбор QNX по умолчанию использует существующую службу на порту 8000. Сохранённый SSH-профиль выбирает SSH. | Исправление 3.5.9 опубликовано. Автоматические проверки пройдены, FIELD открыт. [Исправление 3.5.9](releases/3.5.9/README_RU.md) |
| Совместимость пары, REL-002/003/017 | Stable signer/exactAPI28/v2/v3/one signer/zipalign, labels/SDK/permissions/install-over377 metadata, actual DEX pair checks PASS; pairRequired=true. | [APK checks](releases/3.7.8/independent-apk-verification.json) и [native boundary](releases/3.7.8/independent-native-boundary-verification.json). Physical installation/maps/notifications/data FIELD OPEN |
| BASE-004/006 | Navigator packaging358 отделён от previous signed377; Music8/Helper71 в378 не меняются. | [378](releases/3.7.8/README_RU.md): actual native boundary/payload pair проверены; исходная3030/739564630 база прежняя |
| CARD-017/018/019/020, CARD-026 | Решение06.12: основная карточка остаётся при готовой подсказке у поворота на обоих экранах; готовность замены больше не скрывает её. Route/epoch/identity/source и пользовательское отключение сохраняются. | Заменяет только прежнее взаимное исключение23–26.11; [выпуск372](tasks/2026-12-06-primary-card-persistent-372.md), SOURCE/TEST/APK/PUBLISH PASS: public dfc94a7b, CI2818/454; FIELD OPEN |
| CARD-025/026, MAP-017/032/033/034/054 | Решение06.12: существующая основная карточка остаётся при готовой map card и защищает фактически рисуемую область при общем placement. Native ресурсы, auto-size, source age/identity и пользовательская геометрия сохраняются; новая lower-left карточка запрещена. | [Checkpoint372](tasks/2026-12-06-primary-card-persistent-372.md): SOURCE/TEST/APK/PUBLISH PASS, FIELD OPEN; самостоятельная потеря source/owner не объявлена исправленной |
| CARD-011/017/018/019/020/026, MAP-033/054 | 3.7.4: история native текстур и семантическая привязка свежих метров; готовая соседняя табличка не скрывает основную. | SOURCE/TEST/APK/PUBLISH PASS; [новый FIELD](diagnostics/FIELD_3_7_4_2026_12_07_RU.md) отрицательный по готовности первого source после reset: около 19 с наблюдаемого ожидания proof. После binding main появляется до HUD replacement. [Продолжение](diagnostics/FIELD_3_7_4_EXTENDED_2026_12_07_RU.md): повторные structural reset уже найденного источника, 7 hidden/7 accepted одного LEFT; исходная подсказка видима по USER. Точное поле/первый mismatch/physical timing OPEN; sampled интервалы не равны pixel gaps |
| CARD-011/017/018/019/020/026, MAP-033/054; FIELD3.7.5 | Новые guarded restoration/owner protection и matcher changes опубликованы; старый proof не переиспользуется. | [FIELD08.12](diagnostics/FIELD_3_7_5_2026_12_08_RU.md):8HUD unavailable/7восстановлений; последний эпизод18,111с до конца хвоста без восстановления. Fixed COMMAND_STALE при неготовом map proof. Поздний bit2/setNextRoadName churn установлен, но proof отсутствовал почти25с при стабильной association ещё до него. Причина initial mismatch/physical pixels OPEN |
| ANCS-001/002/003/006/012…015, UPDATE-CENTER-349 | История3.7.4: требование специального installer handoff заменено решением08.12; в SOURCE376 удалены pause gate/fence/Activity. Общие GATT owner/drain guards сохраняются. ANCS diagnostic failure не прерывает cleanup; exact closing owner получает bounded passive registration probe8с/max9 с прежним2сsettle. | [ANCS376](tasks/2026-12-08-ancs-376.md): SOURCE/TEST/APK PASS,54LOCAL tests в своих границах; accepted/package-replace waits, retry/peer/Helper/ATT прежние. Полный CI и APK PASS; PUBLISH PASS; native133 cause и GATE-061/096 FIELD OPEN |
| UPDATE-CENTER-349, ANCS/NAV; FIELD3.7.5 | Preinstall drain впервые наблюдается при переходе к375; новый FIELD дополняет прежний переход373→374, не меняя его историю. | [FIELD08.12](diagnostics/FIELD_3_7_5_2026_12_08_RU.md): close-request→installer2,214с, READY до reboot; затем отдельный NavigatorANR с GC/DeadObjectException/Messenger стеком. Caller и связь с собственным bridge не установлены. Два следующих READY14,494/14,395с; один notification SUBMITTED6,508с без physical pixels. GATE-061/096 и приёмка обновления OPEN |
| Доступ, уточнения 19.11 | Предложенная ручная настройка доступа отменена пользователем. Сохраняется согласованный автоматический механизм 3.5.0/3.5.2. Эта ревизия не вводит новых подтверждений и не меняет права. | Записи «сохранить автоматическую настройку доступа 3.5.0» и «выпуск 3.5.3» в полном реестре |
| UPDATE-CENTER-349 | Одна общая «Проверить обновления», по одной «Обновить» для трёх целей. SOURCE376 возвращает direct checked APK→Android installer; package/signature/SHA/size/minSdk/version checks и cancel/retry сохраняются. | [Checkpoint376](tasks/2026-12-08-update-ancs-376.md): SOURCE/TEST/APK PASS; PUBLISH PASS, independent readback/updater50/22 PASS. Не возвращены три отдельных этапа на цель; обычный package replacement может завершать старый процесс |
| NAV-004/005/006/010/011/012/014/019/020/021; выпуск376 | Exact failed Messenger отзывается до renderer callbacks; teardown/retry идемпотентны, late failure старого endpoint не снимает новый. | [Протокол376](releases/3.7.6/README_RU.md): SOURCE/TEST/APK PASS,8production-method regressions и полный CI PASS; PUBLISH PASS, FIELD OPEN. Это не доказанная атрибуция/устранение GC ANR375 |
| FILES-001…004 | Сохраняются менеджер, Диск и уточнения отбора «Недавних»19.11. Старые «полный CI/APK ожидаются» относятся к подготовке 3.4.0/3.5.0. | [3.4.0](releases/3.4.0/README_RU.md), [3.5.0](releases/3.5.0/README_RU.md); отсутствие полевой проверки логина/передачи/восстановления не закрыто |
| NATRO-031 | 3.7.0 временно использует обычный приоритет только на uncached KDF и разделяет wall/CPU/queue. DNS recovery 3.6.9, max1 abandoned и прочие guards сохранены. | [Sprut](tasks/2026-12-05-sprut-370.md); auth/TLS/commands прежние, FIELD скорость и стабильность OPEN |
| MUSIC-BOOT-MOD-342, MUSIC-WAVE-DIAG | Music8 сокращает первый lookup и повторно проверяет deadline перед bind. Cold grace0…5s из Music7, currentVALIDATED, explicitoffline и PLAY ownership сохранены; раннего prewarm нет. | [Music](tasks/2026-12-05-music-370.md). SOURCE/TEST/APK/PUBLISH PASS; provider load/online delay/actualFIELD OPEN |
| ANCS / Helper | 3.7.0 наследует остаток незавершённого8с окна только той же установки/загрузки. Unknown/expired сохраняют новое полное окно. Ранний exact scan3.6.9, sole owner/3retries/ATT/teardown и Helper71 прежние. | [ANCS](tasks/2026-12-05-ancs-370.md). FIELD368 warm133 остаётся в истории; short positive369 не закрывает recovery, новый FIELD OPEN |
| ANCS-006 / DIAG, подробная диагностика | Bounded async callback/controller/request/stage журнал и privacy сохранены. | [FIELD04.12](diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_6_2026_12_04_RU.md): APP_NAME pre-monitor179/152/582мс, latest TELEMETRY queue558мс. Конкретный lock owner неизвестен. Warm UI hold штатный; cold NS→UI1.496/1.788с. Физические пиксели/общая FIELD приёмка OPEN |
| ANCS-006/007, DIAG-001…004/008/009, первый FIELD 3.6.1 | Первый архив выявил main/fsync stall 3414 мс и пробелы framing/дампа. Исправления границ журнала, приоритета writer и фонового просмотра/экспорта выпущены в 3.6.2; добавлена пассивная история prefs. | [Исходный архив](diagnostics/ANCS_FIRST_FIELD_3_6_1_2026_12_01_RU.md), [выпуск](releases/3.6.2/README_RU.md). SOURCE/TEST/APK/PUBLISH PASS; точный fsync-владелец и полная FIELD-приёмка OPEN |
| ANCS-003/006/013/015, первый FIELD 3.6.2 | Новый 133 → три повтора прежнего объекта → delivery за 36,334 с. В предыдущем boot свежий CONNECTING ошибочно признан молчащим через 20 мс; action журнала неточен. | [Разбор 3.6.2](diagnostics/ANCS_FIELD_3_6_2_2026_12_01_RU.md). Дефекты исправлены в опубликованной[3.6.3](releases/3.6.3/README_RU.md); последующий[FIELD3.6.3](diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_3_2026_12_02_RU.md) сохраняет задержки и открытые GATE-061/096 |
| CLUSTER / крылья, QNX | Сохранить отдельно исследовательские выводы, работу сборщика и физический результат на приборке. Старый успешный сбор не доказывает независимое скрытие крыльев. | [База знаний](../GEELY_KX11_KNOWLEDGE_RU.md), [индекс исследований](RESEARCH_INDEX_RU.md); аппаратные вопросы не закрывались этой ревизией |
| DRIVE-001/002 | Круиз/лимитер остаются исследовательской задачей; неподтверждённые команды не становятся разрешёнными из-за возраста записи. | Постоянный критерий DRIVE-002 сохранён |
| Backup / defaults |377:335…409→410/same410/reject334/411/schema; explicit/effective/unknown сохранены, новых roots/settings/schema нет. | Новый Android case полного CI48010991850 PASS; [review](backup/2026-12-08-storage-review-377.json)1owner/100unchanged, inventory101 PASS. Full restore/powerloss FIELD OPEN |

## Что нельзя считать актуальным поручением

Исторические «жду», «собрать», «ключ не найден», «не опубликовано», «latest» и «перед следующим APK» читаются вместе с датой, версией и последующим протоколом. Для 3.5.7 прежний блок публикации снят явным подтверждением 24.11; публикация проверена. Это не отменяет условия допуска будущих действий и не закрывает старые FIELD-отказы.

Полнота проверки: выполнена структурная инвентаризация всего реестра и содержательная сверка перечисленных уточнений. Повторная проверка исполнения всех 448 требований в коде и на автомобиле не выполнена. В исходном снимке 49 обозначений без отдельной канонической строки отмечены в индексе как `mentions_only`; они не признаны ни отменёнными, ни исполненными.

## Текущая проверка порядка работы

[Повторная ревизия инструкций](requirements/FOLLOWUP_REVIEW_2026_11_24_RU.md): свежесть выборок, ссылки с редакцией, контекст поиска и передача задач. Правила запуска и ведения приложения этим не меняются.

## Как поддерживать документы

Применять [порядок обновления требований и описания](requirements/UPDATING_RU.md). Новое самостоятельное требование получает новый ID, поправка/результат проверки сохраняют прежний; повторная каноническая строка запрещена. Источник и затронутые строки этой карты обновляются вместе, README меняется при изменении фактического состояния проекта. План не выдавать за готовую функцию; генератор не выбирает действующее правило автоматически. Архив неизменяем.

## 01.12.2026 — текущая работа ANCS / SprutHub

Применяется уточнение ANCS-001…015 и NATRO-031 от 01.12.2026 в реестре. [Задача](tasks/2026-12-01-ancs-recovery.md) и [исторический разбор](ANCS_HISTORY_2026_12_01_RU.md) сохраняют открытые GATE-061/096 и причину системных GATT/дисковых отказов. Опубликованные исправления 3.6.0 и диагностика 3.6.1 не равны аппаратной приёмке.

## Итог работы 3.6.2

Runtime `b26dbba9389c360398fd954923caea524b5e3d4d`: SOURCE/TEST/APK/PUBLISH PASS. CI 46686098366 — 2482 Android и 326 Python, публикация 46688545474 и public readback успешны. [Checkpoint](tasks/2026-12-01-diagnostics-integrity-362.md), [протокол](releases/3.6.2/README_RU.md). Инвентарь: 101 владелец хранения; 48 редакторов, 253 формы, 3017 labels. Внешние GATT 22/133, точная причина fsync, холодный старт Навигатора, нагрузка KX11 и полный backup/restore остаются OPEN.


## Полевой разбор после выпуска 3.6.2

[Новый архив](diagnostics/ANCS_FIELD_3_6_2_2026_12_01_RU.md) подтверждает работу исправлений целостности/дампов, но выявляет fresh-CONNECTING recovery и неверный action. Сокращение known-133 бюджета предлагается отдельно с прежними owner/teardown ограничениями. Navigator :passport provider-timeout реален, его внутренняя причина неизвестна; новых main-stall в 3.6.2 не зафиксировано. Runtime/APK и выпускные тесты не менялись.


## История подготовки3.6.3 (итог опубликован в протоколе3.6.3)

Пользователь разрешил исправления ANCS fresh-attempt recovery и отдельного бюджета известного 133, SprutHub auth retries и улучшение диагностики ANCS/Navigator/SprutHub. [Checkpoint](tasks/2026-12-01-ancs-nav-sprut-363.md) фиксирует состав до реализации; один owner, teardown/drain, parser guard, NAV-019 и bounded async сохранены. До реализации выбран Navigator 30.3.0 Natro 3.6.3 / 739564640: собственный AppComponentFactory поверх прежнего CoreComponentFactory, ограниченные ранние Log-метки и конечный sampler; без нового provider и смены map/launch policy. Подписка/сохранение Natro остаются debug + READ_LOGS. Sprut: 24 fresh-challenge restarts после начальной попытки (максимум 25 proof attempts) / 45 с на auth context. CONNECTING deadline учитывает остаток 8 с от actual dispatch текущей попытки; unstarted/gate-blocked ожидание остаётся конечным, stale token игнорируется. SOURCE реализован локально, независимый review пройден; локальные ANCS95+8, Sprut13, Navigator15 и packaging9 проверки не заменяют полный CI. Публикация точного source, полный TEST/APK/PUBLISH пока OPEN, FIELD OPEN; опубликованный выпуск остаётся 3.6.2. Storage review:101 owner без новых roots/defaults; fingerprints двух изменённых owners обновлены после freeze.


## Итог выпуска3.6.4

[Полевые факты02.12](diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_3_2026_12_02_RU.md)
и [checkpoint](tasks/2026-12-02-ancs-nav-sprut-364.md): ANCS request-stage
наблюдение без смены recovery, достоверная Sprut auth/compute/snapshot
диагностика, ограниченное сохранение/replay ранних Navigator событий и
разделение pixel/sample/map-loaded свидетельств. Уточнение02.12 разрешает
≤12KiB unique RAM startup history/≤2replay/≤36KiB Log и прежний20с worker.
Сохраняются8с ANCS attempt, owner/teardown, Sprut guard/wire/45с/24restarts,
NAV-019, white-frame/live-surface policy, подпись/данные и bounded opt-in.
Опубликованы Natro3.6.4/code208021397 + Navigator30.3.0 Natro3.6.4/code739564641,
Helper71 прежний. SOURCE/TEST/APK/PUBLISH3.6.4 PASS: runtime
`335cd96190a70e1024409325bf6bf5b9e571be57`, CI46814424178,
2560 Android/345 Python, без ошибок/пропусков.
[Протокол](releases/3.6.4/README_RU.md). Публикация46815943486 и анонимный
[readback](releases/3.6.4/public-channel-verification.json) PASS;
FIELD и системные причины не закрываются дополнительными журналами.


### 02.12.2026 — табличка без привязки к номеру выпуска

Для CARD-017/018 удалены runtime allowlist versionCode установленного Navigator
и кадра команд:3.6.3/code640 ошибочно блокировался старым пределом639. Принимать
совместимый schema/identity и реальные ресурсы независимо от номера выпуска;
подпись проекта, безопасная структура, routeEpoch и visibility сохраняются.
SOURCE/TEST/APK/PUBLISH3.6.4 PASS; полный CI, подпись пары и публичный канал проверены.
Packaging/update version checks не отменены; физический показ таблички требует FIELD.


### 02.12.2026 — первые полевые логи3.6.4

[Разбор](diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_4_2026_12_02_RU.md): FIELD PARTIAL.
После установки ANCS не стал READY до перезагрузки; два следующих boot успешны,
но первое NS→UI заняло5,261s. Sprut latest54s в основном ждёт DNS. Navigator
стартует до окна за12–14s; replay работает, найдено условие ошибочного rejected
из-за порядка чтения часов. Физический показ карты/таблички не доказан.
GATE-061/096 и полная FIELD-приёмка OPEN; новый runtime/APK этим разбором не создаётся.


### 02.12.2026 — история подготовки3.6.5

Итог указан в следующем блоке; исторические OPEN ниже относятся к подготовке.

По поручению «Доделывай» выполняется [кандидат3.6.5](tasks/2026-12-02-ancs-nav-sprut-365.md):
ANCS recovery после133/исчерпанного silent wait; согласованные startup timestamps/reject
причины; DNS/network и consumer-состояния карточки. Прежние transport/crypto/privacy/
map invariants сохраняются. Опубликованный выпуск3.6.4 не подменяется кандидатом.
SOURCE/TEST/APK/PUBLISH3.6.5 и FIELD OPEN.

### 02.12.2026 — итог выпуска3.6.5

[Состав/критерии](tasks/2026-12-02-ancs-nav-sprut-365.md) и
[протокол](releases/3.6.5/README_RU.md): SOURCE PASS, TEST PASS,
APK PASS, PUBLISH PASS, FIELD OPEN.
Runtime `dcf17df9e51081f3e5c6fcfbb426a71f507f2726`, tree
`6b35b7cd011e0a116d3a97c74cd847250dc8699d`; build46822285374,
2596 Android/350 Python. Publish46824247996;
[анонимный readback](releases/3.6.5/public-channel-verification.json): PASS: latest и выбор updater указывают на пару3.6.5.

Первый поздний133 в WAIT_SYSTEM_CONNECTION запускает один существующий same-owner
retry сразу; полное8с окно dispatch, stale/owner/teardown/drain сохранены.
Navigator исправляет порядок stack/uptime/elapsed и ограничивает reject причины.
Sprut добавляет DNS/network наблюдаемость при прежнем resolver/TLS/auth/guard/cache;
consumer карточки фиксирует parse/resource/visibility/draw при прежнем отображении.
Снижение сетевой задержки или устранение внешней причины GATT/DNS не заявляется.
Физические карты/карточка, штатный Bluetooth, GATE-058/060/061/096 и полный
backup/restore остаются OPEN. Предыдущий FIELD3.6.4 PARTIAL не отменён.

## 03.12.2026 — новые полевые логи3.6.5

[FIELD PARTIAL](diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_5_2026_12_03_RU.md):
post-update ANCS восстановился до reboot, но61,608с отconnect/73,560с отphone session;
cold READY11,479/10,030с. Navigator окна16,341/18,387с, latest rejected0;
activity milestones теряются из producer budget. Sprut ONLINE31,630/11,141с,
остаются DNS/local guard exhaustion и ранний trace gap. USER подтвердил отсутствие
маршрута, поэтому inactive карточка ожидаема; активный маршрут/физические пиксели
не проверены. Приоритеты и пределы — в[checkpoint](tasks/2026-12-03-field-365-review.md).
Это новые доказательства прежних ANCS/NAV/NATRO-031/CARD/DIAG/REL, без отмен/новых ID.
Runtime/версия/публикация прежние; полная аппаратная приёмка OPEN.


## 03.12.2026 — опубликована пара3.6.6

[Протокол](releases/3.6.6/README_RU.md), [учёт требований](tasks/2026-12-03-ancs-nav-sprut-366.md).
Runtime `8d2284133d90b5cc73fc2e8636f62345f57cc3e5`, CI47146058690: 2642 Android/354 Python,0failures/errors/skips.
Публикация47149099436 и anonymous latest/updater readback PASS; source/tag/APK совпадают.
SOURCE/TEST/APK/PUBLISH PASS, FIELD OPEN. Известные имена ANCS сохраняются;
ранние Sprut records и NAV milestones удерживаются, CARD сообщает прежние guards.
Новое API/настройки/радиополитика/guard/геометрия не вводились. Внешние причины
задержек, физическая карточка на маршруте, обновление и полный restore на KX11 OPEN.
Пользователь подтвердил free-drive без маршрута в FIELD3.6.5; отсутствие карточки ожидаемо.

### 04.12.2026 — FIELD3.6.6 и исправление текущей карты

[Новый архив](diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_6_2026_12_04_RU.md): ANCS
три initial READY без133; APP_NAME pre-monitor582мс остаётся локальной задержкой.
Sprut cold25.708/21.228с в основном ждёт DNS; ранние trace/guard reasons работают,
cache stage перед ONLINE измерен. NAV milestones сохранены, холодное окно16.048/
17.164с; причины задержек не закрыты. В новом запуске активный маршрут, HUD
RESOURCE READY/DRAW SUBMITTED; приборка приняла кадры, физические пиксели и
handoff OPEN. Предыдущее USER «просто карта» относится только к FIELD3.6.5.
Music дважды сообщает passive-session offline; PLAYING не означает online.
Старые crash/ANR не приписаны3.6.6. [Checkpoint](tasks/2026-12-04-field-366-review.md).

Поправка документации: верхняя сводка и текущие строки этой карты оставались
на3.6.5 вопреки опубликованному03.12 итогу3.6.6 ниже; приведены в соответствие
с протоколом3.6.6. Исторические блоки сохранены. Новых правил, runtime/APK,
канонических ID и закрытий аппаратных gates нет.

### 04.12.2026 — продолжить доработки3.6.7

Пользователь поручил все пункты [FIELD366](diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_6_2026_12_04_RU.md).
[План до реализации](tasks/2026-12-04-improvements-367.md): ANCS monitor,
Sprut cache/network, NAV phase evidence, cluster CARD и Music native review.
Рабочая ветка release/natro-3.6.7; SOURCE/TEST/APK/PUBLISH нового кандидата OPEN,
опубликована3.6.6. Права/подпись/guards/данные и аппаратные gates прежние.

Кандидат включает Music5/code24026526 вместе с парой3.6.7: source review
подтвердил несколько native причин одного прежнего offline-события. Новые записи
различают availability/result/race/fallback, не меняя очереди и PLAY. ANCS
сужает monitor, Sprut переносит cache после ONLINE; NAV измеряет реальные
inclusive фазы, CARD уточняет наличие элемента и обход layout. Подробности и
границы — в профильных checkpoints общего плана. Эти SOURCE доработки пока
не являются выданным APK и не закрывают прежние FIELD отказы.


### 04.12.2026 — FIELD3.6.7, работа3.6.8

[Новый FIELD](diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_7_2026_12_04_RU.md) подтверждает
runtime3.6.7/Music5; USER видит карту на HUD и приборке, хотя sampler/ready её
не подтверждает. Активный пользовательский маршрут в этих новых запусках
отсутствует. ANCS READY с первой попытки, но NS→popup до10.833с; Sprut DNS20.046с
при validated network; Music online-result неизвестен. [План3.6.8](tasks/2026-12-04-improvements-368.md)
разрешён USER «Дорабатывай все». Прежние функциональные/релизные требования не
отменены, новые canonical ID не вводятся. Runtime base ced67fd; точные документы
публикации3.6.7 восстанавливаются из отдельной ci-ветки. TEST/APK/PUBLISH3.6.8 OPEN.


## Итог3.6.8 —04.12.2026

[Протокол](releases/3.6.8/README_RU.md): SOURCE/TEST/APK/PUBLISH PASS,
CI47347898501 —2743 Android/374 Python,0failures/errors/skips;
publisher47351398487 SUCCESS, три публичных updater/APK readback PASS.
C5/name priority, bounded DNS recovery, map observations/готовность конкретной
замены карточки и passive queue provenance опубликованы. Отдельный handoff
CARD больше не зависит от optional MapLoaded counter; current identity/image/
freshness/viewport guards сохранены. PixelCopy mismatch и vendor startup не
объявлены исправленными; активный маршрут/latency/полный restore FIELD OPEN.


## FIELD3.6.8 и продолжение3.6.9

[Разбор с исправлением вывода об ANCS](diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_8_2026_12_04_RU.md):
post-update silent GATT/133 без READY доshutdown; два успешных coldboot не
закрывают этот отказ. Music applied OFFLINE подтверждён, online причина OPEN.
Sprut pending DNS recovery и Nav diagnostic version исправляются в
[кандидате3.6.9](tasks/2026-12-04-improvements-369.md). Опубликованный выпуск368
сохраняется до нового verified publish; SOURCE/TEST/APK/PUBLISH369 OPEN.

## Итог3.6.9

[Выпуск](releases/3.6.9/README_RU.md) опубликован: SOURCE/TEST/APK/PUBLISH PASS.
[Кандидат выше](tasks/2026-12-04-improvements-369.md) завершён до автоматических
гейтов. Vendor startup не ускорен; BLE/network root causes и FIELD OPEN.

## FIELD05.12.2026 — 3.6.9

[Разбор](diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_9_2026_12_05_RU.md): warmANCS
подключился безreboot (20.451с от первого процесса,3.163с actualconnect),
2coldREADY/2coldONLINE Music,3SprutONLINE. Recoverybranch/occupiedDNSbudget
не испытаны; grace включилась, но onlineуспевал<5с. ColdNav16.573…17.211с
доWINDOWED; diagnosticversionfix подтверждён. FIELD PARTIAL; active route,
пиксели, длительная стабильность и причины задержекOPEN. Runtime/APK прежние.


## 05.12.2026 — продолжить доработки3.7.0

[Рабочий состав](tasks/2026-12-05-improvements-370.md): ANCS startup,
Music preparation, Sprut auth, Navigator phase CPU/sample quality и bounded
startup/export retention. USER разрешил исправления; SOURCE/TEST/APK/PUBLISH
нового кандидата OPEN, последний выпущенный комплект369. Прежние условия
подписи, хранения, радиополитики, отображения и FIELD остаются в силе.

До выпуска исправляется выявленная в тестах гонка создания общей папки
диагностики; ошибки и результаты повторной проверки сохраняются в checkpoint.
Запись startup ограничена 7 контрольными точками и первым READY (до 8 попыток).
Полный CI с исправленными fixtures и APK/PUBLISH пока OPEN; комплект 369 остаётся
последним выпущенным. Согласованные лимиты журналов и аппаратные критерии сохраняются.

## Итог выпуска 3.7.0 — 05.12.2026

Исторические OPEN в блоках подготовки выше заменены результатом
[SOURCE/TEST/APK/PUBLISH PASS](releases/3.7.0/README_RU.md): runtime6f799e88,
CI47509787384 (2808/396,0failures/errors/skips), publisher47511195606 SUCCESS,
независимый public readback всех трёх APK PASS. ANCS cooldown, Music lookup/deadline,
Sprut KDF priority, Nav format3 и ограниченная startup история опубликованы.
Гонка создания общей папки устранена во всех пяти writers; 7 checkpoints + first
READY, максимум8automatic attempts, generation fence/privacy/partial flags сохранены.
Прежние SOURCE/TEST результаты не стираются; четыре неудачные CI попытки сохранены.
Ускорение на KX11, внутренний Nav startup около17с, активная табличка и полный
backup/restore остаются FIELD OPEN; новых canonical IDs и отмен требований нет.

История подготовки371: SOURCE реализован, final F5 review/freeze тогда pending. Sprut guard
прошёл независимый review и50/50 focused tests: captured owner всех связанных
future sinks, сохранение late history и правильный opt-out/opt-in. Общий final
TEST, точное дерево, APK/PUBLISH/FIELD ещё открыты; старые счётчики не суммируются.

SOURCE371 final freeze: F5 и Sprut прошли независимый review; F5 targeted17,
geometry4 и Sprut50 PASS, native API32 declarations PASS. Planned blink bounds
и stable pre/post-handoff metrics guard сохранены отдельно от фактической фазы
рисования. SOURCE implemented/frozen, commit/tree и final full TEST ожидаются;
частичные наборы не суммируются. APK/PUBLISH/FIELD OPEN.


## 06.12.2026 — SOURCE/TEST/APK/PUBLISH 3.7.1 подтверждены

[Протокол](releases/3.7.1/README_RU.md) и [матрица](releases/3.7.1/acceptance-summary.md):
public runtime e2e830aa/tree f103d9d, CI47663166309 SUCCESS,
2816Android/452Python без ошибок/пропусков. Подписанная пара проверена по прежнему
cert, API28/v2/v3/zipalign, package/version/permissions/SDK, CI payload/native
boundary и11 реальным DEX composition checks. Старые промежуточные OPEN/отказы
подготовки371 выше сохранены как история и не заменяют этот итог.
Publisher47665010593 SUCCESS; анонимное скачивание обоих APK и updater readback
PASS.3.7.1 опубликована06.12 в18:11МСК, заменила370 в public latest. FIELD и
физический backup/restore OPEN. Новых canonical ID нет.


## 06.12.2026 — граница нового постоянного показа основной карточки

[Кандидат372](releases/3.7.2/README_RU.md) заменяет только подавление основной
карточки готовностью map card. Producer и consumer сохраняют source/schema/
routeEpoch/identity/resource и пользовательские guards; старые destination flags
не должны скрывать валидные данные. Protected areas включают фактически рисуемые
standalone/composite blue details, current metrics; own-card exemption и future
expanded handoff guard больше не применяются. Auto-size, blink, opaque paint,
clip/fade, MAP-040 и fixed points сохраняются. SOURCE IN PROGRESS; полный372
TEST/APK/PUBLISH PASS, FIELD OPEN. Последняя опубликованная пара371 прежняя.

372 перед source commit: SOURCE реализован локально, итоговый review/freeze
ожидается. Targeted core Python16/F5 Python18 и Android StockCard10/Diagnostics7/
Backup69 PASS; полный exact-source CI/APK/PUBLISH PASS, FIELD OPEN. Paint и readiness
проверялись раздельно; аппаратная приёмка и самостоятельные source/owner причины
не закрываются.

Итоговый независимый review372 producer/parser/F5 PASS; SOURCE реализован и
готов к commit/tree. Полный TEST/APK/PUBLISH372 и FIELD OPEN; targeted counts
выше не заменяют окончательный CI.


## 06.12.2026 — SOURCE/TEST/APK/PUBLISH 3.7.2 подтверждены

[Протокол372](releases/3.7.2/README_RU.md): SOURCE/TEST/APK/PUBLISH PASS, public
dfc94a7b4da30d9a8e5d2dec2ddf6763c261767c/tree e48c640589af5ff030f76162c4439e159bcb1612.
CI47673337191/attempt1 SUCCESS:2818Android/532XML и454Python,0failures/errors/skips.
Прежние короткие372 SOURCE OPEN/IN PROGRESS относятся к подготовке до freeze и
заменены этим результатом. APK PASS: exact signed pair независимым report
подтверждена. Publisher47674797134 SUCCESS; анонимный readback обоих APK/updater
PASS.3.7.2 опубликована в19:46МСК, заменила371 в public latest. FIELD и physical restore OPEN.

Повторный372 anonymous readback19:50:30МСК и public inventory PASS: обеAPK/
подписи/версии/updater46/18 и source archive exact tree.
[Итоговые доказательства](releases/3.7.2/provenance.json); FIELD остаётся OPEN.


## 06.12.2026 — FIELD 3.7.2: частичное подтверждение

[Разбор](diagnostics/PRIMARY_CARD_FIELD_3_7_2_2026_12_06_RU.md): destination-hide
не наблюдается, основной HUD ACCEPTED/SUBMITTED при map readiness; source gaps
после reset около40/86с и собственные потери map proof остаются. Физическое
сравнение с основным Navigator UNKNOWN, cluster draw/30мин OPEN. FIELD PARTIAL;
SOURCE/TEST/APK/PUBLISH выпущенной372 не изменены, нового кода/настроек/APK нет.
[Checkpoint](tasks/2026-12-06-field-372-review.md) сохраняет границы и следующий шаг.


## 06.12.2026 — разрешены доработки 3.7.3

[Checkpoint373](tasks/2026-12-06-source-recovery-373.md) до production edits:
source/owner reacquisition после reset, turn proof stability, полная композиция
и ограниченная диагностика; health fixes только по конкретному основанию.
Постоянный показ валидной основной карточки, freshness/identity/epoch и MAP-040
не ослабляются. SOURCE IN PROGRESS; TEST/APK/PUBLISH/FIELD OPEN. Выпущенная372
прежняя; новые версии406/650 являются кандидатами, Music8/Helper71 unchanged.

373 промежуточно: pending-owner shadow/GPU projection mismatch воспроизведены;
ограниченные исправления и source/composition diagnostics проходят review.
Targeted core24/observer-composition34/cluster diagnostics30 и health-migration88 PASS; не суммировать.
Первый startup fixture isolation failure сохранён. Reset без новой полной native
команды OPEN;40/86с source gaps не объявлены полностью устранёнными. Пользователь
Helper не запускал/не открывал: ANCS с работающим Helper не проверен.133 не
объявлен исправленным; transport/radio/Helper71 прежние. Full CI/APK/PUBLISH/FIELD OPEN.

До freeze373 дополнительно исправляется прежнее нарушение CARD-013/017:
live отдельная стрелка приборки использует только допустимый штатный знак, без
semantic/недопустимого legacy fallback. Preview редактора и LANES прежние;
GATE-041/058, targeted/review добавки OPEN. Это parity с HUD, не новый дизайн.

373 перед commit: SOURCE implemented / READY_FOR_FREEZE, независимый review PASS.
Targeted core24/nav35/app36/health-migration88 PASS без суммирования. Прежние
короткие SOURCE/review OPEN выше относятся к подготовке и заменены этим итогом.
Live original-only arrow и painted footprint исправлены; editor preview/LANES
и main-card policy прежние. Полный exact-source TEST/CI/APK/PUBLISH/FIELD OPEN.
Reset без новой native команды не закрыт; Helper71/Music8 не изменены.


## 06.12.2026 — SOURCE/TEST/APK/PUBLISH 3.7.3 подтверждены

[Итог373](releases/3.7.3/README_RU.md): exact runtime57d9b57/tree57311630,
CI47681056169/attempt1 SUCCESS,2840Android/534XML и466Python без ошибок/пропусков.
Первая local466/1failure и fixture-only retry сохранены. Signed pair независимо
проверена; helper/Music и пользовательская компоновка прежние. Старые SOURCE/
TEST/APK/PUBLISH OPEN выше относятся к подготовке и заменены этим итогом.
Publisher SUCCESS, release471411619 опубликован21:01МСК; independent anonymous
readback21:05:40МСК/updater47/19 и inventory14assets/13checksums/4983files PASS.
FIELD40/86с/reset без нового setter/physical/ANCS with Helper OPEN.


## 07.12.2026 — FIELD 3.7.3: повторная потеря основной карточки

[Новый разбор](diagnostics/PRIMARY_CARD_FIELD_3_7_3_2026_12_07_RU.md) и
[checkpoint](tasks/2026-12-07-field-373-review.md) дополняют CARD-026/CARD-017/018,
MAP-033/054, NAV/DIAG/NATRO; функциональные правила не заменяются. Пользователь
подтвердил исчезновение основной карточки при переносе подсказки на основную
карту до появления поворота на HUD. В3.7.3 подтверждена цепочка primaryHidden→
остановка full setters→COMMAND_STALE после1500мс→SOURCE_HIDDEN. Затем задерживается
первичное подтверждение резервного map source; owner/invalid дефекты в этих
эпизодах не наблюдаются. Основная карточка также восстанавливалась раньше HUD
turn readiness: безусловный viewport gate не доказан. FIELD по непрерывности
отрицательный, причины задержки pixel proof и новое исправление OPEN.

Предыдущие SOURCE/TEST/APK/PUBLISH373 PASS сохраняются как результаты выпуска,
не подтверждение устранения этого сценария. Новых production/APK нет. Политика
постоянной основной карточки и source guards прежние; простое продление TTL
не является установленным решением. Первоначальный пропуск ANCS был ошибкой
трактовки ассистента, исправленной дополнением ниже.


## 07.12.2026 — исправление области разбора: ANCS также требовался

Пользователь исправил ошибочную трактовку ассистента. Предыдущая формулировка
«ANCS исключён по просьбе пользователя» неверна; исключение было ошибкой анализа,
а не решением пользователя. [Дополнение ANCS](diagnostics/ANCS_FIELD_3_7_3_2026_12_07_RU.md)
и [checkpoint](tasks/2026-12-07-ancs-373-review.md) относятся к тому же архиву.
В post-update окне около99с нет READY, два133 и ограниченные retries/drain; затем
два cold запуска реально достигли DELIVERY_READY и обработали уведомления,
Helper proof/telemetry подтверждены. Нельзя переносить прежнее отсутствие Helper
из архива06.12 или ранний отказ на весь новый архив.

ANCS-001/GATE-096 остаются открытыми по update без reboot; два cold результата
положительные в пределах записей. Причина133 неизвестна. В пути установщика нет
явного ожидания ANCS quiesce/drain acknowledgement;8сgate не доказывает native
release. Это source-level направление проверки, не доказанная причинность и
не новая выпущенная починка. Код/Helper/APK не менялись, FIELD PARTIAL.
