# Natro и Навигатор 4.0.3

[Изменения и порядок установки](release-notes.md) · [Навигатор](navigator-release-notes.md) · [Разбор и сценарии](../../tasks/403-fixes.md) · [Порядок проверки](../../../tools/release403/README.md)

[Выпуск 4.0.3](https://github.com/AGKulikov/Status/releases/tag/natro-v4.0.3) · [исходники 92261c0](https://github.com/AGKulikov/Status/commit/92261c087a21e6e20680fdcfa10fcc94595cbe25) · [сборка 50621501181](https://github.com/AGKulikov/Status/actions/runs/50621501181) · [публикация 50623671458](https://github.com/AGKulikov/Status/actions/runs/50623671458)

Стабильная пара опубликована 20.12.2026 в 15:16:38 МСК. Установка поверх 4.0.2 без сброса настроек. [Подтверждение проверок](checks.json) охватывает 3391 тестов Android и 772 тестов Python без пропусков и ошибок. Проверены [подписи v2/v3, Android 9 и пакеты](independent-apk-verification.json), [совместимость карт](map-protected-pair-verification.json), [полные итоги](verification-summary.json). Права приложений и сертификат сохранены.

| Приложение | Код | Размер, байт | SHA-256 |
|---|---:|---:|---|
| [Natro-4.0.3-signed.apk](https://github.com/AGKulikov/Status/releases/download/natro-v4.0.3/Natro-4.0.3-signed.apk) | 208021436 | 37526423 | `52a97ac5eb1c261d7f7d319890629b86c6d4032a0c46f070e5fc8e1960696181` |
| [Navigator-30.3.0-Natro-4.0.3-signed.apk](https://github.com/AGKulikov/Status/releases/download/natro-v4.0.3/Navigator-30.3.0-Natro-4.0.3-signed.apk) | 739564680 | 156534378 | `4528b6fdb1bb270c46ecfdc096a6dc5c9da71b8a959025b6c2b38f78779dddc9` |

Проверены [все 14 файлов](publication-verification.json), [суммы](SHA256SUMS.txt), [архивы издателя](publisher-archive-verification.json), [оба обновления без авторизации](publisher-anonymous-channel-verification.json) и [все 7149 файлов опубликованного архива исходников](source-publication-verification.json).

[Helper 76.1](https://github.com/AGKulikov/Status/actions/runs/50619272789) поставляется отдельно для SideStore. На машине и на iPhone установка и пользовательские сценарии ожидают подтверждения.

## Приёмка в автомобиле

1. На стоянке проверить показ приборки после холодного старта, приоритет штатной камеры, меню и звонков, отсутствие мигания верхней строки при открытии карты.
2. Оставить текущую привязку iPhone. Проверить автоматическое получение уведомления при блокировке. Для «Файлов» открыть временный код, сверить отпечаток и отдельно проверить чтение и запись во внутреннюю память и на USB.
3. Сопоставить основную карточку без названия и с составным названием. Проверить у поворота единый фон блоков, с полосами и без них, днём и ночью, в том числе с прозрачностью. Проверить смену маршрута и выход из-под перекрытия карты.
4. Проверить время до первого звука, смену очереди Музыки после Wi-Fi, повторное соединение SprutHub и восстановление настроек.
