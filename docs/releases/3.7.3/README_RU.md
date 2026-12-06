# Natro / Navigator 3.7.3 — кандидат

06.12.2026: SOURCE implemented / опубликован; полный local TEST PARTIAL.
Повторный полный Python / exact-source CI / APK / PUBLISH выпуска / FIELD OPEN.
Целевая пара: Natro 3.7.3 / 208021406 и Navigator 30.3.0 Natro 3.7.3 / 739564650.
Music8, Helper71 и HUD Speed Bridge без изменений. Последний опубликованный
комплект — [3.7.2](../3.7.2/README_RU.md); эта запись не является новым выпуском.

[Scope/checkpoint](../../tasks/2026-12-06-source-recovery-373.md) ·
[Матрица приёмки](acceptance-summary.md).

## Состав работы

Воспроизведены pending owner, затеняющий полный текущий источник, и несовпадение
проекции с предыдущим GPU-кадром PixelCopy. Подготовлены ограниченный выбор уже
привязанного свежего owner и проверка предыдущей capture geometry по новым точным
пикселям с учётом конкурирующих turns. TTL и два подтверждения отсутствия прежние.
Добавлены ограниченная хронология source/reset и composition receipt, отдельные
standalone/composite счётчики приборки. Воспроизведено и исправлено сохранение
invalid после единичной ошибки decode: восстановление теперь учитывает успешную
замену каждого native поля отдельно. Core и observer прошли независимый review.
В финальном review исправлены пустой прозрачный icon-space, ошибочно попавший
в app mask, и безопасность composition diagnostics при reentrant disconnect/throw.
Фактические нарисованные bounds защищаются без изменения пользовательской геометрии.
Узкая дополнительная правка live NAV_MANEUVER_ARROW устраняет semantic fallback
и недопустимую подмену недоступных commands старым bitmap; editor preview прежний.
Baseline17/3FAIL сохранён; пять новых cases PASS, final app36 и независимый
review PASS. Production состав зафиксирован и опубликован; отдельная
fixture/docs поправка после первого полного прогона готова к следующему commit.

Ранняя очередь phone journal теперь ожидает initialize; диагностика ошибки
сохраняет operation/class/elapsed без содержимого и путей. Native Bluetooth,
ANCS транспорт и Helper не меняются. Пользователь уточнил, что Helper не был
запущен или открыт: этот сеанс не проверял ANCS с работающим Helper.

Основная карточка остаётся при актуальных данных и включённом элементе;
turn card показывается дополнительно. Route epoch, точная identity, возраст
данных, исходные ресурсы и очистка старого манёвра сохраняются. Запрещены
привязка по похожей стрелке/дистанции и перенос старого cache через reset.
MAP-040, точные геоточки, пользовательская геометрия, фон/прозрачность/масштаб
и действующие настройки не заменяются новой политикой.

## Доказательства выпуска

| Этап | Статус |
|---|---|
| SOURCE | Независимый review PASS; public `2ad8fdb1d1c46a9f2fd57c8be8ffb11aee126ce3`, tree `57425395dbf81de3deb723e55d1df3b60a4444b7`. Следующий fixture/docs commit ожидается |
| TEST | Local PARTIAL: Android2840/0failures/errors/skips PASS; Navigator javac/D8+7static PASS. Python466/1failure/0errors/0skips; fixture-only isolated retry1PASS, полный повторный Python/CI OPEN |
| APK | OPEN; будущая пара требует стабильной подписи, API28/v2/v3/zipalign, labels, versions, source/payload/native boundary и actual IPC проверки |
| PUBLISH | Выпуск OPEN; исходники опубликованы, release tag/publisher/anonymous readback ещё не выполнены |
| FIELD | OPEN; поведение обоих дисплеев, метры, плотные развязки/масштабы, 30 минут, установка и restore отдельно |

Backup ceiling405→406:70 focused migration tests PASS; explicit/effective/unknown
и отрицательные проверки без мутации сохранены. Первый совместный health-прогон
имел одну ошибку изоляции startup fixture; после исправления88 focused tests PASS.
Первое composite ожидание dispatch для route summary противоречило её штатному
normalize; fixture исправлен без изменения renderer, итоговый набор30 PASS.
Native API не предоставляет безопасного полного getter: reset без следующей
полной команды остаётся OPEN. Устранение всех source gaps около40/86с, причины
внешних ANCS отказов и отсутствие физических пересечений не заявляются.

Первая полная Python-попытка не скомпилировала replay fixture после добавления
composite telemetry: отсутствовал compositeCommandLayout. Подключены реальный
ManeuverCardLayoutState и javac dependency; production и assertions не менялись.
Изолированный retry1PASS не подменяет полный повторный прогон. Неудачная попытка
сохранена в [checkpoint](../../tasks/2026-12-06-source-recovery-373.md).
