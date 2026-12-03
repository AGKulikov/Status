# Навигатор 30.3.0 Natro 3.6.6

Версия `30.3.0 Natro 3.6.6`, versionCode739564643, пакет `ru.yandex.yandexnavi`. Парный выпуск Natro3.6.6, прежний сертификат подписи.

Поток provider-событий больше не расходует резерв первых основных этапов activity/main. Сохранены пределы 12 KiB уникального журнала, 36 KiB с повторами, 20 секунд и пять stack samples. Поле provider_dropped отдельно показывает потерю provider-маркеров; component обозначает последний именованный marker, не владельца stack.

Упаковка использует подписанный baseline3.5.8. Меняются версия/factory в manifest и bridge classes19.dex точного CI. Компоненты, providers и permissions baseline сохранены. Metadata обновления проверены относительно выданной3.6.5/code739564642.

Исходник `8d2284133d90b5cc73fc2e8636f62345f57cc3e5`, tree `f1bd86acf95f9ab4188aabf390b60911517a018d`, [сборка 47146058690](https://github.com/AGKulikov/Status/actions/runs/47146058690). SHA256 APK `7bfc5aa9c988d41e0fa9502e3171b6d0d99858a2ee2c7d59c2d1cce3aadb3763`. Стабильный signer, API28, v2/v3, zipalign16KiB, provenance и сохранность остального payload проверены.

Холодный запуск, карта и карточка на активном маршруте требуют проверки на KX11. Улучшение журнала не доказывает устранение задержки MapKit или физическое отображение.
