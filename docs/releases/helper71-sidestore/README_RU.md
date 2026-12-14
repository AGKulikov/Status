# Helper 71 для SideStore

## Назначение

Дополнительная упаковка существующего Natro Helper 71.0 / 71 для установки через
SideStore. Исходники побайтно соответствуют архиву от 04.10.2026; новая логика приложения
не добавляется. [Область и критерии](../../tasks/2026-12-14-helper71-sidestore.md).

Файл `Natro-Helper-71-SideStore-unsigned.ipa` после успешной Apple-SDK сборки будет
содержать приложение для физического iPhone arm64 и расширение Live Activity.
Это unsigned IPA: личную подпись и provisioning profile выпускает SideStore при
установке с Apple Account владельца. Сборка в CI не требует его пароля или сертификата.

## Установка через Mac

1. Скачать iloader только с [официального сайта](https://iloader.app/) или
   [официального universal DMG](https://github.com/nab138/iloader/releases/latest/download/iloader-darwin-universal.dmg).
2. Подключить разблокированный iPhone кабелем к Mac, подтвердить доверие компьютеру.
   Открыть iloader, выбрать iPhone и установить актуальную официальную сборку SideStore.
3. Подтвердить разработчика и Developer Mode в настройках iPhone. При необходимости
   перезагрузить телефон. [Инструкция SideStore](https://docs.sidestore.io/docs/installation/install).
4. Настроить поддерживаемый локальный VPN. Если LocalDevVPN недоступен в App Store,
   используется WireGuard с конфигурацией SideStore и включённым EMProxy в SideStore.
   [Альтернативная конфигурация](https://docs.sidestore.io/docs/advanced/alternative).
5. Войти в SideStore, сначала выполнить ручное продление самого SideStore, затем
   импортировать IPA через My Apps → +. Сохранить расширение приложения —
   Keep App Extensions — для Live Activity.
6. Проверить запуск Helper, версию 71.0 / 71 и ручное продление. Физическую
   проверку Bluetooth и Live Activity провести на стоящем автомобиле.

Текущую копию Helper не удалять автоматически. SideStore может изменить итоговые
идентификаторы при переподписи: одинаковый Apple Account ещё не доказывает перенос
данных и Keychain. Если появляется отдельная копия, сохранность прежней привязки
проверяется отдельно; новые credentials/enrollment не создаются автоматически этим CI.
Запрос об отзыве прежнего сертификата требует внимания к уже установленным приложениям.

Бесплатная подпись действует семь дней и требует продления. Успешное формирование IPA
не подтверждает установку, продление, Bluetooth recovery или поведение Live Activity
на конкретном iPhone.

## Доказательства

- [Исходный архив и инвентарь](source-manifest.json).
- [Требования и открытые проверки](../../tasks/2026-12-14-helper71-sidestore.md).
- Workflow: `.github/workflows/build-helper71-sidestore.yml`.
- Проверка артефакта: `tools/verify_helper71_sidestore.py`.

SOURCE подготовлен. Apple SDK / IPA / PUBLISH / пользовательская установка / FIELD
пока OPEN; результаты добавляются только после фактических проверок.
