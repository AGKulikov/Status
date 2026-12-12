# Обрабатывает ли DiPlay для Monjaro ошибку GATT 133

См. также [проверку данных iPhone через iAP2 и CarPlay на KX11](../carplay/README.md).

12.12.2026 · Geely Monjaro KX11, ECARX, Android 9 · SOURCE и статическая проверка · APK и FIELD открыты.

В опубликованных исходниках [DiPlay-Monjaro](https://github.com/harms-danil/DiPlay-Monjaro/blob/v1.0.15/README.ru.md#L1-L6) версий [1.0.14](https://github.com/harms-danil/DiPlay-Monjaro/tree/1563d186e7804302b88f9d2b0e3db4b0387293d2) и [1.0.15](https://github.com/harms-danil/DiPlay-Monjaro/tree/593c55fe1bc4ba2f61577ec18acde523e505d800) не найден клиент BLE GATT, подписка ANCS или обработчик Android GATT 133. В [Android](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/9afa02435692ca52952fe7158fcc162e05cff0fc/system/stack/include/gatt_api.h) 0x85 соответствует GATT_ERROR. Само число не объясняет причину сбоя.

## Что именно восстанавливается

| Место в версии 1.0.15 | Что проверяет или меняет |
|---|---|
| [Запуск беспроводного CarPlay](https://github.com/harms-danil/DiPlay-Monjaro/blob/v1.0.15/shared/src/main/java/com/shilapi/xcertplay/orchestration/CarPlayController.kt#L1564-L1617) | Открывает сокет Bluetooth Classic RFCOMM для iAP2. Проверяет, актуален ли запуск при возврате из асинхронных операций. |
| [Проверка канала](https://github.com/harms-danil/DiPlay-Monjaro/blob/v1.0.15/shared/src/main/java/com/shilapi/xcertplay/transport/BluetoothLinkCheck.kt#L15-L26) и [реакция](https://github.com/harms-danil/DiPlay-Monjaro/blob/v1.0.15/shared/src/main/java/com/shilapi/xcertplay/orchestration/CarPlayController.kt#L2753-L2795) | Подозрительно быстрое соединение без входящих байтов проверяется вторым RFCOMM-запросом к случайному UUID. При столь же быстром успехе контрольного запроса DiPlay диагностирует неработающий канал. Проверка привязана к текущему запуску. |
| [Управление музыкой Geely](https://github.com/harms-danil/DiPlay-Monjaro/blob/v1.0.15/common/src/main/java/com/shilapi/xcertplay/GeelyBluetoothMusic.kt#L69-L160) | Во время CarPlay запрашивает отключение A2DP Sink выбранного телефона до трёх раз за сеанс. Первый вызов возможен сразу при получении профиля. При событиях возврата музыки задержка растёт. Код не удаляет сопряжение и не запрашивает отключение HFP. |

В исходниках приложения десятичное 133 встречается в таблицах аудиокодека CeltTables и SilkTables. [0x85](https://github.com/harms-danil/DiPlay-Monjaro/blob/v1.0.15/shared/src/main/java/com/shilapi/xcertplay/transport/IphoneCarPlayConfiguration.kt#L28) задаёт входную конечную точку USB. Остальные совпадения в проверенных файлах Kotlin относятся к USB и тестам. [№133 в журнале изменений](https://github.com/harms-danil/DiPlay-Monjaro/blob/v1.0.15/CHANGELOG.md#L184) относится к отображению карты.

## Значение для Natro

В [AndroidCentralRoute](../../../../app/src/main/java/dezz/status/widget/phone/transport/v2/AndroidCentralRoute.java) уже есть контроль результата каждой операции. В режиме Android Central состояние READY наступает после успешных подписок Notification Source и Data Source текущей сессии. Пустая очередь уведомлений сама по себе не доказывает обрыв. Нет оснований переносить контрольное соединение RFCOMM или отключать музыку при 133. При следующем полевом сбое после обновления сопоставить фазу первого 133, закрытие прежнего GATT и результаты обеих подписок нового сеанса. Проверка сохранения HFP и музыки на конкретной магнитоле остаётся отдельной задачей.

## Как повторить проверку

[Список 37 ссылок на состояния исходников](sources.json) содержит SHA двух тегов и 35 веток, включая 26 веток kuanysh-baltagarayev/DiPlay. Для каждого репозитория подготовить локальный Git-клон с указанными объектами в каталоге ARCHIVES под именем владельца с расширением .git. Из этого каталога отчёта запустить `python3 check.py ARCHIVES NATRO`, где NATRO — клон Status с коммитом a28b318d2edb852a1b5913b5aa6eadfa6bc1084d.

[Скрипт](check.py) ищет в отслеживаемых текстовых файлах признаки Android BLE, GATT, ANCS и UUID сервиса и характеристик. Совпадений не найдено во всех 37 проверенных состояниях. Сравнение на AndroidCentralTransportV2 в Natro находит и GATT, и числовой статус. Для двух версий Monjaro отдельно проверены числовые совпадения в исходниках. В 1.0.14 было 1 106 файлов Java/Kotlin, в 1.0.15 — 1 108. Это статическая проверка доступных деревьев. Код загружаемых зависимостей, сторонние сборки APK, поведение прошивки и фактическая частота ошибок на машине не проверялись.
