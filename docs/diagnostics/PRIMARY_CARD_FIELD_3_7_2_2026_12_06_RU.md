# Карточка и состояние 3.7.2 — FIELD PARTIAL, 06.12.2026

Исследована текущая сессия Natro 3.7.2 / code 208021405; записи Navigator
подтверждают модуль 3.7.2. Все 11 канальных hashes совпали. Сохранённые записи
до обновления отделены: их destination-hide и старые crash/ANR не относятся
к текущему запуску. Точная частная provenance сохранена отдельно от Git.
Проверены исходники на `0720809e69da3b623291a5f8459859bfa423877e`;
[выпущенный runtime](../releases/3.7.2/README_RU.md) не изменён.

## Что подтверждено и что осталось

| Наблюдение текущей сессии | Вывод и предел доказательства |
|---|---|
| Нет `DESTINATION_HIDDEN` / `SOURCE_HIDDEN`; HUD 8 ACCEPTED и 8 SUBMITTED при изменяющейся map readiness | Новая политика работает на уровне producer/parser/draw submission. Это не непрерывная запись физических пикселей |
| После смены маршрута источник ожидался около 40 с и 86 с; со смежным повторным reset второй интервал около 91 с | Основная карточка всё ещё может отсутствовать из-за `OWNER_ABSENT` / `COMMAND_PENDING`. Маршрут во втором интервале уже активен; причина OPEN |
| Карточка у поворота 15 раз скрывалась: 10 подтверждений отсутствия source proof, 4 reset, 1 смена binding | Её собственная нестабильность остаётся отдельно от основной карточки. Эти записи не доказывают пропуск обновлённых данных на основном экране |
| Cluster parser принял 8 кадров; 12 записей layout показывают 0 standalone `NAV_MANEUVER_CARD` | Этот счётчик не охватывает blue details составного `NAVIGATION_INFO`. Физический показ основной карточки на приборке не проверен; настройки не изменялись |
| Alternative callout отвергнут с `occupied; owner:app_overlay` | Защищённые app areas участвуют в размещении. Полнота маски, геометрия и отсутствие всех пересечений не доказаны |

Счётчики относятся к сохранённым диагностическим событиям, а не ко всем кадрам:
повторяющиеся состояния могут подавляться. Пользователь не отслеживал, была ли
во время source gap на основном Navigator актуальная карточка. Сравнение UNKNOWN;
это ограничивает вывод о причине. Старую стрелку через route reset сохранять нельзя.

## SOURCE: почему пока нельзя назвать точную причину

В [StockManeuverCommands](../../navigator-mod/src/main/java/ru/natro/navigation/StockManeuverCommands.java)
route reset очищает состояния; `onChanged`/lanes могут создать owner без полного
`onManeuver`; отдельного replay/snapshot полного состояния в этом пути нет.
`COMMAND_PENDING` означает именно выбранного owner без такой команды
и проверяется до видимости primary. Выбор по revision любого setter также может
условно предпочесть pending owner готовому; наличие нескольких owners здесь неизвестно.
[Publisher](../../navigator-mod/src/main/java/ru/natro/navigation/NavigatorStatePublisher.java)
переносит canonical route read на следующий main-loop turn. Reset после уже
полученной команды возможен по устройству цепочки, но в этом сеансе не доказан.
[StockTurnTextures](../../navigator-mod/src/main/java/ru/natro/navigation/StockTurnTextures.java)
после смены epoch требует новое точное primary pixel proof; его первоначальный
поиск зависит от viewport основного Navigator, а не HUD. Новое proof наблюдается
непосредственно перед восстановлением приёма. Пропуск callback, отсутствие replay
и отсутствие штатной карточки остаются разными гипотезами, не готовым диагнозом.

## Остальные каналы и следующий шаг

Warm post-install Navigator bind занял около 4,7 с; это не cold-boot benchmark.
Sprut вышел ONLINE примерно за 2,35 с. Во время ожидания карточки Natro продолжал
main callbacks и обновление media timeline: общей остановки процесса не видно.
Нового crash/ANR не подтверждено. Основной writer без ошибок/потерь очереди;
телефонный счётчик двух disk failures не содержит времени/причины и не позволяет
отождествить события со старыми. ANCS остаётся не READY (133/неполный Helper graph),
текущий online/offline режим Music неизвестен; timeline не подтверждает слышимый звук.

Далее проверить ограниченную хронологию owner/events/reset и regression до/после
canonical reconcile; затем reacquisition с проверкой epoch/identity. Отдельно
отличить реальное отсутствие map card от провала sampling. Нужна корреляция
с основным экраном, затем аппаратная проверка обоих дисплеев.
[Checkpoint и gates](../tasks/2026-12-06-field-372-review.md).
Это анализ без исправлений, изменения настроек и нового APK; FIELD PARTIAL.
