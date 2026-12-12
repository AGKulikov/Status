# Что меняет доступ ADB при сопряжении iPhone с KX11

[Дополнительные проверки по коду KX11 и тесты Android 9](offline/README.md). Для системного экрана обнаружен отдельный порог восьми элементов. Возможность ответа через UID 0 подтверждена до границы нативного вызова при заданных условиях стенда.

12.12.2026 · Natro 4a025af8b51b8356a6df1a1cd6943edbf20a34c3 · Android 9. Уточнение владельца о возможностях ADB. Анализ имеющихся исходников, журналов и файлов прошивки. Никаких команд на машину не отправляли.

**Вывод.** Есть основания сделать Natro единым экраном для добавления и замены телефона, выбора профилей и подтверждения запросов со стороны машины. Последний пункт требует отдельной проверки. Решения на стороне iOS, в том числе согласие на доступ к уведомлениям, сохраняются за владельцем. Существующий интерфейс Natro выбирает уже сопряжённый телефон и открывает штатные настройки для новой пары.

## Как проверяли права

- [Состояние ADB в шести архивах](adb_identity.json). При сборе 14.08 в 21:01, 15.08 в 09:00 и 13:46 файл META/device_identity.txt содержит UID 0. В 10:42, 11:45 и 13:29 15.08 там UID 2000. Для августа указано время из имён архивов. Повторный запуск требует проверки фактической учётной записи.
- [История Natro](natro_root_events.json). В 62 уникальных архивах из 64 найдено 17 записей hud-lca со stage=root_identity_confirmed, семь разных временных меток 9–10 октября по Москве. Повторные выгрузки журналов не считаются отдельными проверками. В [HudLcaPatchActivity](../../../app/src/main/java/dezz/status/widget/HudLcaPatchActivity.java) это событие следует за успешным daemonRoot(true). [AdbConsoleSession](../../../app/src/main/java/dezz/status/widget/adb/AdbConsoleSession.java) проверяет UID до запроса и после необходимого переподключения. Из этих строк нельзя заключить, что было семь перезапусков adbd или что root доступен сейчас. UID уведомления ANCS к правам процесса отношения не имеет.
- [MediaButtonController](../../../app/src/main/java/dezz/status/widget/media/MediaButtonController.java) уже использует отдельный процесс для привилегированной операции. У APK свой [UID приложения](https://source.android.com/docs/security/app-sandbox). В PhoneConnectorController BLUETOOTH_PRIVILEGED проверяет отправителя событий, само приложение это разрешение не запрашивает. Даже для привилегированного исполнителя остаются проверки службы, текущего пользователя и [SELinux](https://source.android.com/docs/security/features/selinux).
- В версии KX11 из [августовского архива](evidence.json) AdapterServiceBinder.setPairingConfirmation (0x1bc594) проверяет Utils.checkCaller (0x18ca44), включая активного пользователя. Затем AdapterService.setPairingConfirmation (0x1be8a0) проверяет BLUETOOTH_PRIVILEGED. В framework-res.apk уровень 0x12, signature|privileged. Обычная выдача разрешений приложения этого не обеспечивает. См. [Android](https://developer.android.com/reference/android/Manifest.permission#BLUETOOTH_PRIVILEGED). Доступность подтверждения через отдельный процесс остаётся гипотезой до проверки на KX11.

Штатное окно проверено отдельно. В августовском Cruise-архиве XCSettings2.apk (SHA-256 4fe63822f44d6f6dfb77564d1b0f9b4aec9fb725c6e1a590862efc1c0ac570e5) содержит BtPairingListFragment. Метод onStart (0x507248) регистрирует PAIRING_REQUEST, обработчик (0x506388) получает запрос, setPairingConfirmation (0x507438) вызывает Android для ответа. В package-dump-ecarx_settings.txt (SHA-256 60b9bf3bb23117eb65352cdc0a92e9c9a6cc0ee31329a92dddb7a5937d1ab14b) у ecarx.settings версии 20240314-main UID 1000 и BLUETOOTH_PRIVILEGED granted=true. Это подтверждает штатный путь через Настройки. Наличие доступного Natro интерфейса для передачи подтверждения в этот обработчик не установлено.

## Где обрывается сопряжение

1. Установленный BtExtension передаёт startBtDiscovery, cancelBtDiscovery и reqBtPairedDevices службе PSD. Для старта поиска, создания пары, отмены и удаления в AdapterService проверяется BLUETOOTH_ADMIN. Название reqBtPair вводит в заблуждение, его реализация вызывает requestConnect. Отправка запроса не подтверждает создание пары. [Жизненный цикл Android](https://developer.android.com/reference/android/bluetooth/BluetoothDevice#createBond()).
2. Если устройство уже имеет состояние пары, отличное от BOND_NONE, или нативный стек уже занят сопряжением, createBond (0x1bdab4) может вернуть false до отправки задания. В sendDisplayPinIntent (0x1c2ae4) при заполненном списке пар есть выход до PAIRING_REQUEST. В исследованном nForeBluetooth.properties нет MaxBondedDevice, при отсутствии свойства в loadProperties (0x1be0a8) Java-порог по умолчанию равен 20. MaxDeviceNum относится к другому параметру. Нет доказательства, что при замене iPhone список был заполнен или что шло второе сопряжение.
3. [Мастер Helper](../iphone-switch-2026-12-12/classic/README.md) отдельно сверяет восемь цифр после установления HFP и обмена с Helper. После сверки возможен ещё один системный запрос LE. BlePairBridgeSignal.arm вызывается после сверки, его результат сейчас не проверяется. Наличие и права внешнего обработчика на машине не установлены. [iPhone управляет своей парой](https://support.apple.com/en-us/105108), [ANCS требует авторизации](https://developer.apple.com/library/archive/documentation/CoreBluetooth/Reference/AppleNotificationCenterServiceSpecification/Specification/Specification.html).
4. [Профили HFP и A2DP Sink](README.md) допускают отдельные штатные запросы. Произвольный адресный запрет входящего подключения не подтверждён. Удаление пары через reqBtUnpair вызывает requestUnboundPair. В DM 4.5.9.0 deleteDevice требует CHANGE_DM_STATE, помечает запись для удаления и затрагивает проекцию. При соответствующих условиях выполняется removeBond через foundation. Удалять только по явной команде владельца. Сброс привязки Helper, отключение профиля и удаление системной пары имеют разные последствия.

## Следующая проверка на машине

Сначала сверить UID исполнителя, доступ к списку пар и состояние двух профилей без изменений. Затем на стоянке при явном добавлении телефона сверить событие запроса, выбранный аппарат и подтверждение владельцем только для данной попытки. Сравнить ответ службы, событие о завершении, перечень пар и результат HFP. При недоступности привилегий сохранить переход в штатное окно. Не принимать незнакомые устройства автоматически, не хранить код в диагностике. Проверить перенос привязки с сохранением старой до успеха. При GATT 133 не сбрасывать системную пару.

SOURCE/TEST и исторический FIELD для ADB-006/007. Для ANCS-001/006/012/013 и BLUETOOTH_COEXISTENCE актуальная проверка Bluetooth с этим исполнителем остаётся открытой. REL-007/008/011/013/016 применены к публикации исследования. Приложения и требования не менялись. Новая сборка и выпуск вне рамок вопроса.

## Воспроизведение

Python 3.11+, Android Build Tools 36.0.0, из корня проекта. [Проверка методов](pairing_check.py) сверяет SHA-256, контрольные инструкции и порядок отдельных веток. Это статическая проверка. [Сбор UID](adb_identity.py) и [подсчёт событий](natro_root_events.py) печатают только ограниченные сводки.

```sh
D=docs/diagnostics/phone-profiles-2026-12-12
python3 -B "$D/pairing_check.py" "$ANDROID_HOME/build-tools/36.0.0" \
  "$CAPTURES/KX11_Bluetooth_Collect_20260815-134614_76337.tar.gz" \
  "$CAPTURES/KX11-Cruise-Trace-20260809-001402.zip"
python3 -B "$D/adb_identity.py" "$AUGUST_ARCHIVES"
python3 -B "$D/natro_root_events.py" "$DIAGNOSTICS"
```
