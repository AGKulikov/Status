# Natro 3.6.4: исправления после полевого архива 3.6.3

## Поручение и база до реализации

02.12.2026 пользователь передал новый диагностический архив и после разбора
поручил: «Исправляй и улучшай». База — удалённая `release/natro-3.6.3`,
`72d8a7d6c77d09aceeddc8c42b55479c297c1891`; новая ветка `release/natro-3.6.4`.
Удалённый tag `natro-v3.6.3` и release465139244 подтверждают опубликованную
пару3.6.3. Текст README/карты на runtime-коммите отстал от этой публикации;
старое описание подготовки не означает, что APK не выпускался.

Реестр до изменений: `a0be44cee0899014`, `requirements.py check` PASS,
24модуля/449канонических строк. Прочитаны AGENTS, COMMON, CURRENT,
README/UPDATING/TASK_READING и прошлый checkpoint3.6.3; REL полностью.
Поиск DIAG/логирован/диагност просмотрен целиком (71раздел); прочитаны
применимые S097/S106/S300/S304 с родительским контекстом. Исторические
разделы QNX/TSR/поездки/медиа не расширяют этот состав: эти функции не меняются.
Профильные поиск/связи ANCS, Sprut и Navigator фиксируются в отдельных
`2026-12-02-364-*.md` перед соответствующими правками.

## Полевые факты и границы

Архив заканчивается02.12.2026 около07:14МСК. Все длительности — монотонные;
настенные часы последнего boot сдвинулись примерно на1секунду.

- ANCS3.6.3: один connect→READY29,067с с двумя8-секундными silent callbacks
  timeout; Service Changed status14 восстановлен повтором. Два последних
  boot READY через10,435/9,925с от старта Natro. Одно новое уведомление
  NS→popup submitted6336мс; CP отправлен раньше C5-sync, поэтому C5 не
  доказанная причина. Основная наблюдаемая пауза — ожидание Data Source.
- Navigator: холодные dispatch→window17,694/16,895с; surface update
 19–21с, MapLoaded26–32с. Ранние записи потеряны, producer_dropped14/13.
  Transparent PixelCopy, renderObjects0 и отсутствие producer ack не
  доказывают пустую физическую карту. Диагностика не управляет видимостью.
- SprutHub: четыре ONLINE с246устройствами; последние9–10с. В одном запуске
 16fresh challenge restarts и17proof; последний KDF около5с. Отправленный
 proof принят; local_parser_guard не равен неверному паролю/потере сети.
- Старые3.6.2 DNS, renderer stall и медленные записи, а также crash3.1.3
  не переносить на3.6.3. Полной причины системных GATT/provider/fsync нет.

## Состав и критерии

| Требования | Изменение / ограничение | Критерий |
|---|---|---|
| ANCS-002/003/006/013/014/015, NOTIF, DIAG-008 | Исправлять подтверждённые очереди/состояния; измерять CP/DS/доставку, backlog и фактические recovery. Один owner, identity,8с окна текущего dispatch, teardown/drain, WAL и quarantine сохраняются | Replay задержек/поздних callbacks/burst, failure isolation; FIELD GATE-061/096 OPEN |
| NATRO-031, DIAG-003/004/009 | Проверить источник parser rejection и стоимость KDF. Guard/wire не менять без доказательства совместимости; отмена поколения, bounded retry45с/24restarts и запрет повторных команд сохраняются | Криптографические vectors, parser-compatible/incompatible, generation/deadline и отсутствие секретов |
| NAV-004/005/011/019/020/021, DIAG-003/007/009 | Сохранить ограниченные ранние события до доступности сборщика; корректно различать содержимое/обновления/готовность. Не менять launch retry/white-frame/live-surface policy ради диагностики | Поздний collector, truncation/dedup/budget, renderer evidence, fail-open и совместимость factory |
| REL-001…011/013…017 | Natro3.6.4/code208021397 и Navigator30.3.0 Natro3.6.4/code739564641; Helper71 прежний. Прежние package/сертификат/настройки | Published source, полный CI, подписьAPI28/v2/v3, alignment, payload и install-over3.6.3 |
| Backup/defaults | Пересмотр каждого изменённого storage owner; новая граница версии без изменения explicit/unknown/defaults | Migration regression и reviewed inventory, FIELD restore OPEN |

Новых канонических ID нет; это исполнение прежних требований по прямому
поручению после новых полевых данных. Конкретный состав профиля записывается
до изменения кода. Допускается исправление доказанных дефектов; неизвестные
внешние причины не объявляются устранёнными. Сырые журналы, ключи и чужой
payload не публикуются.

## Статус

SOURCE реализован и прошёл независимое review; блокеров для CI нет.
ANCS: 68 pure JUnit + 8 actual-adapter replay PASS. Sprut: 21 pure JUnit PASS.
Navigator: 17 pure JUnit + 16 map checks PASS; упаковка: 38 Python checks PASS.
Эти частичные наборы пересекаются с будущим CI и не складываются в его счётчик.
Дополнительно исправлены diagnostic Throwable boundaries и debug-off replay race.
Полный Android/Python CI, подписанные APK и PUBLISH пока OPEN. FIELD и причины
системных задержек остаются OPEN. Production freeze: передача точного tree в CI.

Storage inventory пересмотрен по итоговому diff трёх owners. У migration изменена
только граница397; у DiagnosticJournal — allowlist существующего operations journal;
у AndroidCentralTransportV2 — RAM timing/counters без нового storage. Обновлены
только их SHA-256. Формат/корни/ключи/настройки резервного копирования сохранены.


## Дополнение до финального source freeze: синяя табличка

02.12 владелец расширил задачу проверкой исчезнувшей таблички и удалением
блокирующей проверки версии. CARD прочитан полностью; поиск совместимости,
739564, синей таблички и StockManeuver дал30разделов (revision24daf9b6af02a976),
прочитаны применимые S273/S277/S295. Source regression подтверждена независимо:
installed allowlist≤639 отвергает640. Старый тест ожидает этот неправильный отказ.
Профильный агент меняет runtime-gates и regression tests, сохраняет schema,
identity, signature и проверку ресурсов. Полевая причина каждого кадра не доказана.
Обновлены каноническая CARD-018 и датированное уточнение. Ранее локально
зафиксированный442af78 ещё не опубликован/не собран; итоговая фиксация включает
это расширение. Явное разрешение на source/CI/APK publication получено.
