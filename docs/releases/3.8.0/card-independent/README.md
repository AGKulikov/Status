# CARD 3.8.0 — независимый structural callback review

Работа по [prerecord380](../../../tasks/2026-12-09-improvements-380.md), после
его подготовки и разрешения USER исправить FIELD379 и улучшить диагностику.
Production-файлы этот проверяющий не менял. Применены CARD-011/017/018/019/020/026,
MAP-033/054, NAV-019, GATE-035/041/058/060: штатные команды, текущий маршрут и
identity, полный набор конкурентов, bounded capture, отсутствие старого proof
и самостоятельной графики. Прочитаны текущий checkpoint379, CARD task379,
native-command specification с поправкой07.12 и scoped prerecord380.

## Причинный эксперимент

База — опубликованный source HEAD379
`2e3fa29e38924bcfab434135d87958f9be10fa51`; runtime соответствует выпущенной379.
Независимый тест использует настоящие `StockTurnTextures`, `StockManeuverCommands`,
`PrimaryTurnObserver`, `PrimaryTurnSample`, `StockTurnPixelMatcher`,
`ReflectMethods` и `ManeuverDestinationVisibility`. Только Android/native
объекты, часы и пиксели синтетические. `PrimaryTurnSample`, binding и payload
не подставляются тестом.

Последовательность: native factory создаёт view; реальные setters и createTexture
регистрируют первоначальный bitmap; запускается asynchronous PixelCopy; до его
callback штатный setter меняет nextRoad, создаётся новый bitmap того же размера,
и именно он оказывается в читаемом GPU-буфере. Новые пиксели относятся к той же
актуальной позиции маршрута. Baseline отвергает такое обновление целиком из-за
association generation; актуальная новая текстура не получает первую привязку.

Candidate разрешает лишь новую проверку текущей road-only generation. Старые
образцы остаются конкурентами, новая графика обязана точно совпасть с фактически
прочитанными пикселями. Она не наследует прежнее доказательство. Независимый
`nonRoadAssociationRevision` не разрешает arrow/lanes/signs/failed-setter ABA.
Размер crop, число trials, worker/deadline и исходное время запроса не увеличены.

Это воспроизводимый SOURCE-дефект, согласующийся с nextRoad churn из FIELD379.
Он не устанавливает причину каждого из33диагностических провалов, не доказывает
точную причину28,266с и не подменяет поездку на KX11.

## Проверки и сохранённые результаты

[`baseline-18-red.json`](baseline-18-red.json): **15 PASS / 3 ожидаемых RED / 0 skipped**.
[`candidate-18-green.json`](candidate-18-green.json): **18 PASS / 0 failures / 0 skipped**
для указанного внутри immutable snapshot производственных файлов. Это отдельный
targeted прогон, а не полный CI; повтор не прибавляется к количеству тестов CI.

| Сценарии | Требование |
|---|---|
| `fresh_road`, `fresh_empty_road` | Новый реальный native bitmap получает fresh proof и соответствующий основной payload; native timestamp и исходное sampledAt сохранены; метры после привязки остаются живыми |
| `future_turn` | Новый bitmap следующего манёвра доказывает только свою позицию; не принимается основной карточкой текущего манёвра; принимается лишь при совпадающей Guidance identity |
| `gpu_old_structure`, `no_native_texture` | Старые GPU-пиксели либо отсутствие новой native texture не доказывают новое содержание |
| `wrong_action`, `arrow_aba`, `old_proof_aba` | Несовпадающий action, возвращённый после изменения arrow и прежний proof после road ABA не обходят ограничения |
| `nonroad_aba_historical_texture` | Историческая texture, повторно подготовленная при возвращении дороги, не скрывает non-road ABA, произошедшее после запроса |
| `two_visible_turns`, `new_competitor` | Неоднозначность и неизвестный новый source не разрешают выдачу |
| `owner_rewrapped`, `window_cleared` | Пересозданный proxy/owner и очищенное окно не наследуют доказательство |
| `route_epoch`, `route_point_changed`, `inactive_route` | Эпоха, положение и активность маршрута проверяются независимо |
| `expired_capture`, `late_road_mutation` | Просроченный запрос и изменение структуры после callback во время worker отвергаются; worker-переход управляется latch, не случайной задержкой |

Обычный CI-тест:
[`test_turn_structural_callback_independent.py`](../../../../tools/tests/test_turn_structural_callback_independent.py).
Для независимого сравнения
[`reproduce_structural_callback.py`](reproduce_structural_callback.py) закрепляет
пять старых fixture-модулей по Git revision379, копирует все семь production-файлов
в отдельный каталог до компиляции и сохраняет SHA256 каждого файла и теста.
Изменение рабочего дерева во время исполнения не меняет проверяемый снимок.

```sh
JSON_JAR=/absolute/path/json-20240303.jar python docs/releases/3.8.0/card-independent/reproduce_structural_callback.py --revision 2e3fa29e38924bcfab434135d87958f9be10fa51 --output /tmp/card-baseline.json
JSON_JAR=/absolute/path/json-20240303.jar python docs/releases/3.8.0/card-independent/reproduce_structural_callback.py --output /tmp/card-candidate.json
```

## Границы review

Проверены callback universe/current association, сохранение request-time
конкурентов, same-owner/type/geometry, non-road fence и проверки перед commit
sample. Universal rescaling, увеличение TTL и перенос old proof отсутствуют.
Встроенный75%-размер SECONDARY подтверждён отдельным actual379APK исследованием;
этот structural replay не доказывает связь SECONDARY с дальностью в поездке.
Compact/full диагностика [независимо повторена](diagnostic-repeat.txt):3/3PASS — реальный source pipeline
различает empty payload, другой current identity и запечённый75%-bitmap с
SECONDARY. В inspected диагностике нет raw road/route identity, output ограничен
числом источников и throttling; ошибки наблюдения native factory не прерывают
исходный factory. Итоговый независимый review текущего snapshot — **PASS**;
выпуск/full CI/APK/PUBLISH выполняет root. Все семь хешей из18-case receipt
совпали с рабочими файлами после исправления замечания ниже.

### Замечание, найденное до freeze

Первоначальные17проверок проходили; их receipts
[`baseline-red.json`](baseline-red.json) и [`candidate-green.json`](candidate-green.json)
сохранены как промежуточная история. Затем review добавил отдельный сценарий:
источник последовательно создаёт roadA/roadB; во время запроса дляB меняет arrow
туда и обратно и восстанавливает roadA без новой createTexture. Historical
reacquisition переносила старый `nonRoadAssociationRevision` в новую association,
из-за чего callback не замечал non-road ABA.

[`review-blocker-nonroad-history.json`](review-blocker-nonroad-history.json)
подтверждает17PASS/1RED на этом промежуточном кандидате. Implementation owner
исправил повторную подготовку texture: текущий non-road fence читается из
source.commands, прежние pixels/payload/native timestamps остаются прежними.
Независимый полный18-case повтор подтвердил устранение обхода и сохранение трёх
новых положительных сценариев. Замечание закрыто; отрицательный FIELD сохраняется.

FIELD непрерывности, physical pixels, CPU/frame pacing и приборка остаются OPEN.
В evidence нет raw журналов, географии, личных идентификаторов, чужого исходного
кода или декомпилированного байткода.
