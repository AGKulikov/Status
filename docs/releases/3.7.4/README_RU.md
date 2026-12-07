# Natro / Navigator 3.7.4 — подготовка выпуска

07.12.2026: SOURCE IN PROGRESS; TEST / APK / PUBLISH / FIELD OPEN.
Кандидат: Natro 3.7.4 / 208021407 и Navigator 30.3.0 Natro 3.7.4 / 739564651.
Последний опубликованный выпуск — [3.7.3](../3.7.3/README_RU.md).
Music 8, Helper 71 и HUD Speed Bridge не меняются. Пара Natro/Navigator обязательна.

[Общий состав](../../tasks/2026-12-07-improvements-374.md) ·
[Подготовка и критерии](../../tasks/2026-12-07-release-374.md) ·
[Natro](release-notes.md) · [Navigator](navigator-release-notes.md).

## Реализация и границы

[ANCS](../../tasks/2026-12-07-ancs-374.md) и
[независимый review](../../tasks/2026-12-07-ancs-review-374.md): process-only
admission pause, остановка controllers и exact GATT drain reservation перед
собственным installer. Подготовка ограничена 10 с, drain 2 с; подтверждение
результата установки отделено от onResume/configuration/таймера. Отмена,
ошибка запуска, rebind той же session и поздние callbacks проверены replay.
Native release и причина 133 этим не измерены. Первый переход из 3.7.3 и
внешний installer не получают новый preflight. При отсутствии OEM result
сохраняется reservation; FIELD не закрыт. Поддерживается production Route A,
активный enrollment и экспериментальный Route B не выдаются за остановленные.

[Карточка](../../tasks/2026-12-07-card-374.md) и
[независимый review](../../tasks/2026-12-07-card-review-374.md): ограниченная
история native текстур до первого точного pixel proof и сохранение проверенной
геометрии при смене ревизий. История не продлевает source TTL и не является
proof. Свежие метры связанного источника не зависят от HUD viewport.
Изменение декодированной структуры источника требует новой привязки; одинаковые
повторные setters не мешают обновлению метров. Полностью одинаковая структура
при неизвестном порядке native reuse не даёт Java API дополнительной identity;
полная аппаратная гарантия не заявляется.

[Ревизия размещения и health](../../tasks/2026-12-07-health-layout-374.md)
не выявила дополнительного воспроизводимого дефекта. Неизвестные причины
холодного native startup и медленного асинхронного IO не объявляются устранёнными.
Новых настроек/roots/schema нет; backup ceiling 406→407 сохраняет прежние данные.
Общие CI/APK/PUBLISH ещё OPEN, отдельные focused результаты не суммируются.

## Публикационная цепочка

1. Review/freeze и публикация exact runtime commit/tree в `release/natro-3.7.4`.
2. Отдельный orchestration checkout на предыдущем проверенном publisher
   `4f971de4a83523392a29034d0e65b782027d6f91`; inactive шаблоны `tools/release374`
   создают request для `ci/natro-3.7.4` без автоматического запуска из runtime.
3. Полные Android/Python suites, actual DEX pair и native packaging boundary.
4. Подпись прежним сертификатом и независимый прямой APK review: package/version,
   labels, API 28, v2/v3, zipalign, SDK/permissions, exact payload/source и +1.
5. Key-free signature handoff, byte-exact reconstruction, draft readback,
   stable публикация и независимое анонимное скачивание/updater readback.

Предыдущая подписанная пара 3.7.3 закреплена отдельно от packaging baseline
Navigator 3.5.8 в `tools/release374/inputs.json`. Ключ и пароль в Git не входят.
Физическая установка поверх, полный backup/restore, ANCS без reboot,
синхронные карточки основного Navigator/HUD/приборки и длительная стабильность
требуют отдельной проверки на KX11; автоматические проверки её не заменяют.
