# Natro / Navigator 3.7.8

Дата подготовки: 08.12.2026. Ветка `release/natro-3.7.8`.
**Кандидат: первый CI48105447188 завершился FAILURE в трёх source-contract
assertions; новый полный CI после test-only correction ожидается. APK/PUBLISH не выполнены.**
Текущий опубликованный выпуск — [3.7.7](../3.7.7/README_RU.md).

| Приложение | Версия кандидата | versionCode |
|---|---|---|
| Natro | 3.7.8 | 208021411 |
| Navigator | 30.3.0 Natro 3.7.8 | 739564655 |
| Music / Helper | 8 / 71, без нового выпуска | прежние |

## Что изменено

Табличка сохраняет исходное свежее подтверждение, если исчез только уже проверенный
отрицательный конкурент. Новый/изменённый источник, исчезновение победителя,
смена маршрута или истечение1500мс по-прежнему отзывают подтверждение. Сравнение
двух совпадений учитывает action манёвра.

Для основной карточки допускается общий неизменяемый payload нескольких независимо
подтверждённых источников, только если совпадают identity/position/action, полный
payload, geometry/anchor/combined и все пиксели. Не выбирается владелец будущих
setters. Любой UNKNOWN/отличающийся конкурент блокирует выдачу; изменение участника
или полного набора источников отзывает proof. Сохранены исходные native timestamps,
проверки смены и возврата значений (ABA), срок подтверждения и приоритет новой fixed
команды. Группа не используется для map placemark/artwork. Pixel loops выполняются
на worker в прежних общих work/deadline limits; качество живой карты не изменено.

ANCS больше не открывает дополнительное8с окно после позднего133, когда exact
зарегистрированный owner уже получил две реальные reassert попытки без CONNECTION
progress. В CONNECTING сохраняется остаток текущих8с; ранний133/unknown owner и
close/drain/sole-owner/peer guards прежние. Счётчик запланированных попыток не
подменяет фактически выданные вызовы. Direct Android installer из376 сохранён.

Явное восстановление резервных копий335…410 в411 поддержано минимальным поднятием
ceiling. Схема, ключи, defaults, ресурсы и настройки не изменены. Обычная установка
поверх сохраняет прежний механизм Android; полная физическая restore/powerloss
приёмка остаётся отдельной.

## Доказательства и ограничения

- [Состав, предварительные решения и матрица требований](../../tasks/2026-12-08-improvements-378.md).
- [Дополнительный FIELD377](../../diagnostics/FIELD_3_7_7_EXTRA_2026_12_08_RU.md):
  CRC/11channel hashes PASS; прежний interval101,270с и34новых closed unavailable.
  Это состояния журнала, не длительность измеренного исчезновения пикселей.
- [CARD source/pipeline review](card-independent-review.md),
  [source-bound repro](card-review/README.md), [performance](performance/README.md).
- [ANCS](../../tasks/2026-12-08-ancs-378.md), [независимый replay](ancs-review/README_RU.md).
- [Storage review](../../backup/2026-12-08-storage-review-378.json),
  [migration replay](migration-verification.json), [release tooling review](tooling-review.md).
- [Матрица приёмки](acceptance-summary.md), [локальные проверки](local-verification.md).

Полный локальный Python:568tests,0failures/errors/skips, stable source/test hashes.
Independent CARD/performance review и tooling review выполнены в своих границах.

SOURCE/локальные TEST не заменяют Android CI, проверку реальных подписанных APK,
публичный readback или FIELD. Причина всех пропаданий, native133 и физическая
непрерывность HUD/приборки не объявлены доказанными/устранёнными. Успех synthetic
worker benchmark не равен CPU/frame pacing/latency на KX11. Старые отрицательные
полевые результаты сохраняются.

## Первый полный Android CI

[Failed run1](failed-ci-run1/failure-diagnosis.json):2859Android/535XML,
3assertion failures,0errors/skips. Все три ожидают прежний textual двухаргументный
вызов registeredSilentConnection; runtime передаёт согласованный actual issued
owner-scoped counter третьим аргументом. Python CI не начался; APK не публиковались.
Исправление проверок сохраняет timers/sole-owner/order/no scan/radio/unpair;
полный новый CI обязателен. Runtime/performance hashes не меняются.

[Test-only correction](ci-contract-review/README.md) завершена: actual29methods
RED29/3→GREEN29/0,22behavioral повтор PASS, production byte-identical к545d2949.
[Независимый review](ancs-review/ci-contract-review.md) scoped PASS; полный новый
CI не заменяется этим результатом.
