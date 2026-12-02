# 3.6.4 — достоверность диагностики карт

Запрос: «Исправляй и улучшай» после разбора новых логов 3.6.3. Область —
только наблюдения HUD/приборки, без изменения показа, белого стартового gate,
MapKit, dispatch/retry или IPC-протокола.

База `72d8a7d6c77d09aceeddc8c42b55479c297c1891`; локальная
`release/natro-3.6.4` совпадает с удалённой `release/natro-3.6.3`, проверено
02.12.2026. Дерево перед работой чистое. `requirements.py check`: 24 модуля,
449 строк, редакция `a0be44cee0899014`.

Прочитаны AGENTS, COMMON/CURRENT, README/template требований; полные NAV,
DIAG-001…004/007/009 (09.10 и 04.10), уточнения NAV-019/020/021 от 13.09,
16.09 и 03.10, GATE-100/107 и состав 3.6.3 от 01.12. Поиск
NAV-019/NAV-020/NAV-021/DIAG-003/DIAG-007/DIAG-009/transparent/PixelCopy/MapLoaded:
22 раздела; просмотрены все фрагменты. Старые NAV-017/018 не возвращаются:
их обязательный ACK/readback gate заменён NAV-019. История прозрачной
кромки/маршрутных карточек вне области: нет правок их рендера/геометрии.

До реализации выбран состав: отделить `surface presentation enabled` от
физически видимой карты; ACK различает отсутствие наблюдения, not-ready и
ready с возрастом; PixelCopy описывает только образец producer buffer;
MapLoaded callback с нулём объектов не называется доказательством пустой карты.
Прежние сообщения `map shown` и неразличимые `mapkit_ready=false` заменяются
точными наблюдениями. Показ/протокол и callback-порядок не меняются.

| ID / связь | Критерий | Статус до реализации |
|---|---|---|
| DIAG-003/004/009 | Наблюдение, источник и unknown разделены; bounded async, без содержимого карты | SOURCE/TEST OPEN |
| NAV-019/020/021, GATE-087/100/107 | Диагностика не скрывает карту; нет нового ACK/PixelCopy gate; resize/live path неизменны | SOURCE/TEST OPEN; FIELD OPEN |
| DIAG-001 | При выключенном журнале нет новых workers/readback; старые generation не меняют successor | Existing replay + расширение OPEN |
| REL-002/008/011 | Нет новых settings/storage/vendor payload; исходные логи не публикуются; тесты не равны KX11 | SOURCE review OPEN; FIELD OPEN |

Сохранность раннего startup producer/collector — отдельная работа родительской
задачи. Версии, общий реестр, выпуск и публикацию ведёт основной исполнитель.

## Локальный результат

SOURCE: изменены только диагностические строки и RAM-состояние наблюдения ACK.
ACK хранит атомарную пару state/time: `unobserved`, `not_ready`, `ready`,
`invalidated_bridge_lost`. Старое поколение не может заменить наблюдение нового.
Логи раскрытия поверхности больше не утверждают факт видимой карты;
PixelCopy и MapLoaded явно ограничены своим источником доказательств.
`HudMapRenderer` получает только изменения строк: порядок, условие и доставка
ACK, MapKit и показ остаются прежними. Новых owners/settings/storage нет.

TEST: 16 локальных Python/JVM проверок PASS:

- `test_map_startup_diagnostics`: 2, включая исполнение production scheduler,
  negative/missing ACK, старое поколение, bridge invalidation, возраст,
  прозрачный образец, зависшую копию, смену generation, выключение и пределы.
- `test_map_visibility_recovery`: 7, включая сохранность видимой карты,
  независимость владельцев, старую поверхность и отказ optional listener.
- `test_map_prepare_before_surface`: 5, включая ошибки необязательных слоёв.
- `test_bounded_map_and_runtime_writes`: 1, bounded presentation/persistence.
- `NavigationModToolsTest.test_kx11_map_presentation_is_not_blocked_by_historical_pixel_gate`: 1.

Запуск bounded-теста через package path сначала получил только import error;
повтор с `PYTHONPATH=tools/tests` прошёл. `git diff --check` PASS.
Проверка diff: нет изменений условий gate, alpha, resize, map settings/renderer
или IPC. SOURCE/локальный TEST закрыты для перечисленного состава; полный CI,
APK/PUBLISH и FIELD GATE-087/100/107 остаются OPEN. Только локально, без commit/push.
