# Helper 71: подготовка IPA для SideStore

## Область и основание

14.12.2026 владелец поручил установить существующий Natro Helper через SideStore.
После обсуждения установки только с iPhone он выбрал первоначальную установку через Mac.
Задача — упаковать ранее переданный Helper 71.0 / 71 в unsigned IPA для физического
iPhone. Подпись своим Apple Account выполняет владелец через SideStore. Изменение
алгоритмов Helper, Android, настроек, идентификаторов или хранилищ не запрошено.

- Базовый commit/tag: `6a768da31ab77921e17f7a134fe71e82c0cc384c`, `natro-v3.9.1`;
  совпадение с remote tag проверено. Рабочая ветка: `build/helper71-sidestore-20261214`.
- Исходный архив: `Natro-Helper-71-Xcode.zip`, SHA-256
  `25e4497ea58dff864b906bd748c0d76ec2b12f08ef3e92db4e3e0f84f312dc5a`.
  Архив распакован без правок: 51 файл; все бинарные blobs уже присутствуют в Git.
- Прочитаны AGENTS, COMMON, правила выбора/обновления требований; `requirements.py check`
  до чтения выборок: PASS, 24 модуля / 449 канонических строк.
- Уточнение 05.10.2026: `S105@eb55b41cc323d4fd`, HELPER-REL-001; подтверждены разрешение
  публикации Helper 71 и Apple-SDK CI, исходный SHA-256 и сохранение идентичности приложения.
- Номер 71 сохраняется, поскольку содержимое Helper не меняется. Это дополнительный
  формат упаковки существующей версии, не новый функциональный выпуск.

## Требования и критерии до реализации

| Требование | Критерий | Состояние |
|---|---|---|
| HELPER-REL-001 | Побайтное соответствие ранее переданному source71; app/extension 71.0 / 71 | SOURCE manifest подготовлен; проверка в CI OPEN |
| REL-007, REL-010 | Опубликованные исходники и скрипты сборки; привязка IPA к commit и source manifest | PUBLISH OPEN |
| REL-008 | Ветка и артефакт не содержат пользовательских профилей подписи, ключей, Apple Account или секретов | Предварительный source scan PASS; финальная проверка OPEN |
| REL-011, FIELD-001 | Apple-SDK build отделён от установки и проверки Bluetooth на физическом iPhone/KX11 | FIELD OPEN |
| Уточнение 05.10.2026 | Сохранить bundle IDs, restoration IDs, enrollment/WAL и Personal Team policy | Исходники не редактируются; manifest/IPA проверки OPEN |
| Упаковка для SideStore | iphoneos arm64, не Simulator; сохранить Live Activity extension и оба фоновых BLE режима | IPA OPEN |

REL-005/006/015 относятся к подписанию APK, а не к unsigned iOS IPA; Android APK здесь
не выпускается. Политика подписи Android и канал обновлений не затрагиваются.
Проверка backup inventory неприменима: владельцы хранилищ, схемы и defaults не меняются.

## Перенос на SideStore

Исходные bundle IDs: `ru.natro.kx11ancshelper` и
`ru.natro.kx11ancshelper.liveactivity`. Оба source entitlement plist пусты (Personal Team);
APNs/App Groups не добавляются. Текущую установленную копию не удалять.
Одинаковый Apple Account сам по себе не доказывает сохранение Keychain: нужно проверить
фактические идентификаторы, сформированные установщиком. При изменении application-identifier
перенос enrollment/WAL не считать выполненным. Системную Bluetooth-пару не сбрасывать.

## Проверки и передача

План: portable source contracts; unsigned Release build для generic iOS;
проверка Mach-O платформы/архитектуры обоих executable, Info.plist, Live Activity,
отсутствия embedded provisioning profiles, SHA-256 IPA и неизменности исходников.
Итоговые CI/IPA/PUBLISH результаты добавляются после фактического завершения.
Установка через SideStore, ручной refresh и Bluetooth в фоне на устройстве остаются OPEN.

[Дополненное выборочное чтение требований](2026-12-14-helper71-sidestore-reading.md).
