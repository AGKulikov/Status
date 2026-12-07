# 3.7.5 — независимый review версии, упаковки и backup

07.12.2026. Проверена локальная редакция поверх `cb48b48`, ветка
`release/natro-3.7.5`. Reviewer не менял production или тесты автора.
Применены прочитанные AGENTS/COMMON/CURRENT, полный REL/BASE, backup contract
и [глобальный checkpoint](2026-12-07-improvements-375.md). Область: добавление
новой версии в `build.gradle`, `navigation_startup_candidate.py`, его тесты,
потолок `BackupDefaultsMigration` и review трёх storage owners.

**SOURCE REVIEW PASS для указанной области.** Блокирующих замечаний не найдено.
Это не общий source freeze, полный Android TEST, проверка новых APK или FIELD.

| Граница | Проверенный результат |
|---|---|
| Natro version | Явный `VERSION_NAME=3.7.5` получает code208021408, +1 к374. Исторический default и прочие mapping сохранены; release375 workflow задаёт exact name/code |
| Navigator version | 30.3.0 Natro3.7.5 /739564652, previous374 /739564651. Все действия stage/sign/verify принимают375 и используют один `process` |
| Previous / packaging | Previous SHA374 отделён от неизменного packaging baseline358. Отсутствующий previous, baseline вместо previous и более ранний signed APK отклоняются до SDK |
| Bridge / native |375 требует compiled prefix `mod=3.7.5;format=3`, классы Hooks/Spans и прежний reproducible native boundary. Проверки metadata, candidate native files и boundary evidence применяются к sign/verify |
| Protected payload | Manifest ограничен прежними тремя атрибутами; provider/component/permission guard не изменён. Сверяются все payload entries, включая неизменные resources/assets/renderer; native patcher и protected-pair verifier не изменялись |
| Backup | Единственная production правка migration — потолок407→408. Validation остаётся до записи; explicit/unknown перекрывают старые effective defaults, same-version не создаёт XML. Новые regression проверяют335…407→408, same408,334/409/schema mismatch и неизменность rejected snapshot |
| Storage | Изменения владельцев migration/ANCS/controller не вводят roots, keys, defaults, adapters или persistence для GATT/resource cache. Fingerprints соответствуют прочитанным файлам;101 owners проходят inventory |

## Независимые локальные проверки

`python3 -m unittest tools.tests.test_navigation_startup_candidate -v`:
**28/28 PASS**. Отдельно `tools.tests.test_release_version`: **1/1 PASS**.
Итого29 методов в этих двух наборах, без сложения с будущим общим CI.

Дополнительно существующий native-boundary fixture исполнен временно с
`version=3.7.5` и корректным compiled identity. Stage сохраняет неизменные entries;
verify отвергает каждую подмену native DEX, boundary evidence и отсутствие
реального hook class — PASS. CLI parser проверен отдельно для всех трёх действий;
SDK/signature/signing здесь подменены fixture, настоящих APK не создавалось.
Для375 также отдельно проверен отказ missing/baseline/older previous до SDK.

`python3 tools/check_backup_inventory.py`:101 owners PASS; runtime archive
completeness этим не подтверждается. Requirements24 modules/449 canonical rows
PASS. Новая Android/Robolectric backup regression прочитана, но локально не
запускалась: её исполнение остаётся в полном Android CI.

Root проверил скачанные previous374 bytes по release pins. Локальная полная
компиляция Navigator через официальный SDK36 и D8 уже успешна, но предшествует
последующим CARD/matcher изменениям; этот review не объявляет её final-source
доказательством. Финальный exact-source build и signed pair остаются OPEN.

## Проверенные SHA-256

| Файл | SHA-256 |
|---|---|
| `build.gradle` | `eb6e2277c9eaade98fca6ba40cfabf9369d7ca5f9aef555b0583a5cf72e0c3c9` |
| `tools/navigation_startup_candidate.py` | `e9e2e243286c50b612c5ec2cedd6e45e056d0ae74a5370a36d2735c1b04a2e66` |
| `tools/tests/test_navigation_startup_candidate.py` | `76274b7b216cc11fd75dd7341fd5de52af0d6261a89897bfe89c66d1cfcfed18` |
| `BackupDefaultsMigration.java` | `defdcce198e2f71db6bbbc91be67b29bd92d2cd5b43604067deb0a82e90a74e8` |
| `BackupDefaultsMigrationTest.java` | `03dccf829c6c3f520cf3a6b0fde3ac8a14b6810dc9996c6896338118c4ffa28c` |

REL-001…011/013…017 и BASE-001/004/006: review этой области PASS;
GATE-002/003/004/006, APK/PUBLISH/FIELD отдельно. Новых settings/storage canonical
ID нет. Физический install-over374, restore/powerloss и пользовательский эффект
не выводятся из metadata, source review или inventory.
