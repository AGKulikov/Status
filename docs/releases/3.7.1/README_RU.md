# Кандидат Natro/Navigator 3.7.1

Технический черновик от 06.12.2026. Целевые версии: Natro3.7.1/code208021404
и Navigator30.3.0 Natro3.7.1/code739564648. Music8, Helper71 и HUD Speed Bridge
не меняются. Последний опубликованный комплект — [3.7.0](../3.7.0/README_RU.md).

Ветка `release/natro-3.7.1`, база `792fa54ab92eb2b9f4f1f9acbda991d52c9f69a9`.
Итоговые runtime commit/tree и CI добавляются после фиксации состава.
[Матрица требований и проверок](../../tasks/2026-12-06-map-placement-fixes-371.md).

## Состав в работе

- Полный auto/manual порядок слоёв, включая root полной карточки манёвра.
- Единый body-footprint при выборе и резервировании, native fallback через общий
  collision, сохранение pending/displayed slots и current-owner проверки uploads.
- Общий отложенный layout без потери последнего кадра; fixed точки, retained live
  светофоры и optional alternatives согласуются в одном проходе.
- Runtime защищённые области интерфейса и clip/fade каждой карты, без изменения
  пользовательской компоновки; стабильные mandatory metrics через handoff.
- Актуальная полная native команда манёвра независимо от viewport назначения,
  защита от позднего старого источника; существующая основная карточка сохраняется.
- Разделение текущего состояния Sprut и поздних событий retired соединения.
- Совместимость копий335…403→404 при неизменных defaults, типах и materialize.

SOURCE реализован и frozen; Sprut и F5 прошли независимый review.
Итоговый commit/tree и полный прогон ещё ожидаются. MAP-040, точные геоточки,
original resources, route identity и независимость карт сохраняются.

## Проверки

| Уровень | Статус |
|---|---|
| SOURCE | Implemented/frozen; итоговый commit/tree ещё не зафиксирован |
| TEST | Промежуточный Python431 PASS; Android2809/1 failure старой source assertion, повтор в работе. Backup68/68, scheduler10, prepare-before-surface6 и другие targeted checks PASS; наборы пересекаются |
| APK | OPEN; реальные устанавливаемые файлы ещё не проверены |
| PUBLISH | OPEN; соответствующий source tree, артефакты и public readback не подтверждены |
| FIELD | OPEN; физическая геометрия/переходы HUD и приборки, установка, длительная стабильность, full backup/restore |

Targeted replays исполняют production методы с синтетическими ownership/Handler/
View fixtures; они не эмулируют GPU. Новая capability bit17/message23 для
composition проверяется на реально выдаваемой паре, наряду с прежними capabilities.
Первое exact native binding требует primary pixel proof; это не заменяется
приближением по расстоянию. Новая нижняя левая карточка не добавляется.

Navigator packaging baseline3.5.8 сохраняется отдельно от previous signed3.7.0:

- Natro SHA256 `f2e1c25bc819aa73a56eac366473fd2695d40f57040868b7a5805b2219b06d2d`.
- Navigator SHA256 `4a78c13a864b212c0c1befa1a9ed4077b90390bee674f5e0e17afd552a2135ae`.

Перед выпуском обязательны exact-tree CI, package/version/label, стабильный signer,
v2/v3/API28/zipalign, payload/native checks, совместимость/install-over и независимое
скачивание опубликованной пары. Локальная сборка не означает публикацию или FIELD.

Native API verifier на pinned Navigator3.7.0 (`4a78c13a…2135ae`) подтвердил
32 declarations, включая camera listener WeakReference ABI и image-upload
callback. Camera bind/remove исправлены под фактический ABI; отдельный
actual-method regression проверяет exact wrapper lifecycle и stale callbacks.

## Sprut: завершённый source review и целевые тесты

SOURCE реализован и независимо пересмотрен; focused TEST50/50 PASS, без пропусков.
Auth/snapshot/cache и оба WARN future-sinks захватывают source owner при регистрации
и применяют его при фактическом emit. Late retired события остаются в истории,
не заменяя текущую сводку нового соединения. RPC/TLS/crypto/DNS/retry и команды
не меняются. Diagnostic lease хранит только identity и переживает opt-out; сообщения
и история очищаются. Старый in-flight scope блокируется до observer и при journal
admission, свежий emit того же живого клиента после opt-in снова разрешён.

Проверены Causal11, Ownership5, Auth8, Contract6, DNS3, Phase4, Socket2, Trace11.
Набор50 пересекается с общими прогонами и не прибавляется к прежним431 Python.
Изменения DiagnosticJournal ограничены admission guards; storage review сохраняет
прежние roots/форматы/defaults/restore и требует итогового inventory exact tree.
Общий final TEST, APK/PUBLISH/FIELD и runtime commit/tree ещё OPEN.

## SOURCE freeze перед фиксацией commit

Реализация и независимый review завершены; SOURCE implemented/frozen, commit/tree
ещё не присвоены. F5:17 targeted checks PASS, включая actual draw replay. Валидный
speed limit, активные paired/left/right turn signals и tyre BLINK_OFF сохраняют
planned bounds во время выключенной фазы; сами изображения продолжают мигать.
Препятствий не создают только действительно неотрисовываемые состояния.
Inactive standalone arrow с dim alpha65 и непрозрачные circle/ring speed-limit
защищаются независимо от text alpha. Pre/post-handoff
mandatory metrics используют стабильный future guard, а не только текущие pixels;
пользовательские позиции/видимость не меняются. Root geometry4 PASS подтверждает
empty mask и согласование clipping/fade/rounding. GPU/physical FIELD этим не закрыт.

Sprut50/50 и peer review PASS; native API verifier32 declarations PASS на pinned
Navigator, включая WeakReference camera listener ABI. Наборы пересекаются с
прежними прогонами и не складываются в итоговый счётчик. Final full TEST и exact
commit/tree ещё ожидаются; APK/PUBLISH/FIELD OPEN.
