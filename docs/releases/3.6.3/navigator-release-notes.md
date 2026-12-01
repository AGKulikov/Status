# Навигатор 30.3.0 Natro 3.6.3

Совместимая пара с Natro 3.6.3. Для установки поверх Навигатора 30.3.0 Natro 3.5.8: прежний package и сертификат сохранены, versionCode повышен с 739564639 до 739564640.

Добавлена ограниченная ранняя диагностика создания компонентов и main-потока. Собственная фабрика наследует исходную AndroidX CoreComponentFactory и сохраняет вызовы super, compat wrappers и исключения. Новые providers не добавлены. Compile-only AndroidX stub в APK отсутствует.

От подписанной 3.5.8 изменены только AndroidManifest.xml (две версии и appComponentFactory) и собственный classes19.dex. Остальные payload entries, providers, permissions, ресурсы, vendor DEX и native libraries сохранены. Manifest semantic allowlist, DEX superclass, отсутствие AndroidX definitions в мосте, v2/v3, API 28 и 16 KiB alignment проверены.

Протокол карт 2 и совместимость с прежним мостом сохранены. Диагностика не добавляет повторных запусков карты, не меняет surface/white-frame gate или правила показа. Ранний producer ограничен 20 секундами, пятью снимками и 12 KiB; Natro сохраняет события при подробной диагностике и READ_LOGS. Отсутствующие этапы явно остаются unknown.

Источник `72d8a7d6c77d09aceeddc8c42b55479c297c1891`, CI 46701443089. Подписанный SHA-256: `db86f0f147acdcfd8a5cf0fc5c25ed004132174d62224f71b39ded4157fe7d36`. Физическая проверка KX11 и причина исходного provider timeout остаются открытыми.
