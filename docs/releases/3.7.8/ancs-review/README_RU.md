# ANCS378-A — независимый review исправленного кандидата

08.12.2026. SOURCE review PASS для трёх production файлов ниже; runtime/CI/APK/FIELD ещё отдельные этапы. Reviewer не менял production, tests или документы репозитория. Применён concrete prerecord ANCS378-A: первый133 после двух фактически выданных ENROLLED reassert без CONNECTION progress не получает ещё один бюджет, текущая accepted попытка сохраняет8с, новые владельцы только через прежний close/drain.

## Найденный до freeze edge и исправление

`sameOwnerReassertions` не доказывает число вызовов connect(): кроме запланированного WAIT_REASSERT, неизвестная ENROLLED регистрация после первого deadline выставляет sentinel3 ещё при0actual reassert. Поэтому промежуточная проверка phase+counter>=2 могла преждевременно закрыть первый реальный owner после позднего133. Это замечание передано implementer до final review; промежуточный GREEN не принят как итог.

Исправленный вариант получает count от существующего `AncsConnectionAttemptV2.reassertCalls` через exact-owner accessor; unknown/mismatched=-1. У старых reducer overload без proof сохраняется -1 и прежний консервативный путь. Transport передаёт реальный count на callback, deadline registration recovery и queued synchronous rejection; диагностика использует тот же budget helper. Проверен весь production список call sites.

Accessor учитывает owner/mode/epoch, но намеренно не operationID: lifetime count относится к тому же wrapper. `started(..., true)` стоит непосредственно перед native connect(), после допуска exact owner и до вызова; false/throw — тоже реальная попытка, scheduled effect сам по себе не создаёт это доказательство. Нового постоянного состояния/State field нет.

## Проверка сохранённых ограничений

- Scope только ENROLLED, фактических retries>=2, post133Reassertions=0, CONNECTING/WAIT_SYSTEM. Planned/sentinel/unknown0–1 не расходуют новый предел; SELECTED_BOND не меняется.
- В qualifying CONNECTING callback133 только записывает known133; не меняет expected token, deadline или owner. Повторные133 не сокращают окно. На текущем actual deadline registeredSilentConnection получает actual count; callback proof сохраняется даже после утраты reflection-доступа.
- Успешный CONNECTION переводит в DISCOVERING и сбрасывает recovery; старый deadline/133 не возвращают connection policy. Wrong epoch/owner и прежний queued callback до начала текущей попытки отсеиваются.
- В WAIT_SYSTEM предыдущий accepted deadline уже завершён; новый результат — прежний retry→RETRY_DRAINING с STOP_SCAN/close request, без немедленного создания нового GATT. Native lease не освобождается одним запросом. Прежний terminal/drain код не менялся.
- Early133 после0/1actual, post133 реальный retry, unknown registration, синхронный rejection, Helper/CCCD и существующие recovery guards сохранены. Предыдущие actual retries не переименовываются в post133 attempts.
- Изменённые существующие tests заменяют только ожидаемую policy ветвь из concrete prerecord; остальные прежние assertions сохраняются. Профильный полный набор и Android CI считает release owner, этот review не заменяет их.

## Независимые дополнительные проверки

Собственный runner [`replay.py`](replay.py) использует извлечённые без изменения production adapter methods, настоящий reducer/attempt clock/process gate, Android/timer fixtures существующего набора. Новый Java runner вызвал private adapter entry через reflection только в тестовой среде. Это не запуск Bluetooth или Android на автомобиле.

4метода PASS, один содержит5отдельных временных границ (они не прибавляются к4/общему CI):

1. После qualifying late133 reflection перестаёт подтверждать registration: current8с сохраняются, retirement на deadline происходит по callback proof, лишний probe/reassert не выполняется, lease остаётся до teardown.
2. Подставленный count с другой epoch и уже успешный CONNECTION не могут активировать retirement; после progress budget=-1.
3. SELECTED_BOND с двумя actual retries сохраняет прежний post133 retry, новый ENROLLED policy не распространяется на него.
4. Callback на0/1/3999/7999/8000мс текущей второй actual попытки не вызывает close/rearm; только actual deadline ведёт в RETRY_DRAINING один раз.

Первый запуск standalone runner не скомпилировался из-за обращения к private fixture method. Исправлен только runner (reflection), production не менялся; повтор PASS. Это setup failure теста, не падение приложения, и он сохранён в JSON.

Результат: [`result.json`](result.json); время2.081с, production hashes до/после совпали. Source review и synthetic replay не доказывают устранение native133, всех78с задержки или аппаратную приёмку. Цель данной правки — одно лишнее8с окно в подтверждённой ветви. Требуются full CI/exact APK/publish и FIELD update без reboot с новым уведомлением.

## Проверенные production SHA-256

| Файл | SHA-256 |
|---|---|
| `app/src/main/java/dezz/status/widget/phone/transport/v2/AndroidCentralRoute.java` | `6d7730778dfd6f0143fe38401c2e030a784dcd9964fd637bdafb33eef94e09e6` |
| `app/src/main/java/dezz/status/widget/phone/transport/v2/AncsConnectionAttemptV2.java` | `8fca171cd9e455c9e3515945eb4ac844dc1680b5247feec7c714aea2553da5e9` |
| `app/src/main/java/dezz/status/widget/phone/transport/v2/android/AndroidCentralTransportV2.java` | `2b7f66809a07192dbe6736d57bf882631de05403b74a40585744e7d032cb706d` |

## Повтор из опубликованного комплекта

Из корня выбранного checkout:

```sh
python docs/releases/3.7.8/ancs-review/replay.py --repo . --output /tmp/natro-ancs378-review.json
```

Без `--repo` используется корень репозитория, содержащего helper. Без `--output`
JSON выводится только в stdout. Нужны Python3 и JDK с `com.sun.tools.javac.Main`.
Helper импортирует существующие fixtures выбранного checkout и явно задаёт их
ROOT; reducer/adapter production методы не копируются в алгоритм теста.
Все identity/address/time значения внутри fixtures искусственные.

`result.json` — первоначальный успешный независимый replay.
`packaged-replay.json` — проверка этого сохранённого helper после переноса;
повторные4метода не добавляются к первоначальным4 или полному CI.
