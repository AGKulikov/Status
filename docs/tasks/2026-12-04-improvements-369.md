# Исправления после FIELD3.6.8 — кандидат3.6.9

USER «Устраняй все» после уточнения warm ANCS отказа. База release/natro-3.6.8
3b00a301d6b866a7409efb327d6e516cc555c199 сверена connector remote git/ref;
исходный checkout чистый, новая ветка release/natro-3.6.9 без reset.
requirements check24/449 PASS, revision7d7918790f03a03c. Root прочитал AGENTS,
COMMON, CURRENT, routing, UPDATING, предыдущий checkpoint368, S122/S316,
backup контракт и actual migration core/tests. Поиск defaults/REL003/006
просмотрен полностью42sections; ранние version/approval результаты исторические,
текущий состав фиксируется здесь. Профильные исполнители ведут отдельные
чекпойнты требований до правок; release executor читает REL/BASE/gates полностью.

| Требования / связи | Критерии | Статус |
|---|---|---|
| ANCS001…015/NOTIF/DIAG,GATE061/096 | warm silent/133 bounded recovery; sole owner, ATT, exact identity, teardown, без удаления bond/reset radio | SOURCE/TEST OPEN, FIELD отрицательный368 |
| NATRO031/DIAG | DNS budget release не теряет pending recovery; stale callback/live socket/TLS/commands guards | SOURCE/TEST OPEN |
| MUSIC-BOOT-MOD342/MUSIC-WAVE-DIAG | обоснованная native race коррекция; честная provenance; offline при реальном отсутствии сети | SOURCE/TEST OPEN |
| NAV019/020/021,MAP/CARD | корректная build identity и точные vendor phases; неизменные cold launch/map/card guards | SOURCE/TEST OPEN, route FIELD OPEN |
| REL001…017,BASE004/006,UPDATE349 | exact source/full CI/stable signature/API28/payload/previous update metadata/public readback | SOURCE/TEST/APK/PUBLISH OPEN |
| Backup defaults |335…401→402; same402;334/403 и schema mismatch rejected; explicit/effective/unknown сохранены | SOURCE/TEST OPEN, full restore FIELD OPEN |

Номера: Natro3.6.9/code208021402, Navigator3.6.9/code739564646,
Music7/code24026528 при фактической правке Music; previous368/Music6.
Helper71, подпись, пакеты, доступы и настройки сохраняются. Новых canonical ID
и отмен требований нет. Старые FIELD отказы не закрываются компиляцией.
[Исходные факты и исправление прежнего вывода](../diagnostics/ANCS_NAV_SPRUT_FIELD_3_6_8_2026_12_04_RU.md).

## Review перед общим CI

Root проверил production diff ANCS route/adapter, Sprut decision/RPC/controller,
Navigator parser/build identity и Music bootstrap/grace/nativepatch. Независимый
Sprut executor повторил ANCS adapter14/14; Navigator executor проверяет Music.
ANCS full8с deadline и3issued retries сохранены; поиск точной enrolled identity
начинается в прежнем retry window. Sprut max1abandoned DNS, coalesced500ms/
20extra checks с current/ticket/open guards. Nav generated identity + wireformat2
устраняют диагностическую привязку к номеру релиза; vendor startup не ускорен.
Music grace ограничена first eligible native race в коротком cold preparation
окне, текущей VALIDATED network и исходным requestdeadline; максимум+5с.
Explicit native offline-only обходит race, новые PLAY/restart/queue switch нет.
Это ограниченная mitigation, не доказательство устранения причины сети/Яндекса.

Root backup actual-core и version2tests PASS; inventory101 PASS после review
двух owners, settings/defaults/roots/adapters без изменений. Новая402migration
регрессия ждёт полного Android CI. Профильные checkpoints:
[ANCS](2026-12-04-ancs-369.md), [Sprut](2026-12-04-sprut-369.md),
[Navigator](2026-12-04-nav-369.md), [Music](2026-12-04-music-369.md),
[release](2026-12-04-release-369.md). Частичные local passes не суммируются сCI.
Два локальных исторических ANCS source-tests требуют workflowfixture tree;
CI восстановит установленный immutable fixture, исходный локальный отказ сохранён.

## Closeout — опубликовано3.6.9

Runtime327ededa8189f2ef9800d7f7ea83a691c3fc1f09/treeef8c3c5184a0874973912c89a66089f73ffc48b6.
CI47396753156:2755Android/383Python,0failures/errors/skipped; root525XMLrecount,
новые regression counts проверены. Stable1cert/v2/v3/exactAPI28/zipalign/previous
SDK/package/version metadata и fullnative/payload/handoff PASS.
Publisher47399414037 SUCCESS; Natro/Nav369 иMusic7 опубликованы наruntime tag.
[Протокол](../releases/3.6.9/README_RU.md), [приёмка](../releases/3.6.9/acceptance-summary.md).
Все строки плана SOURCE/TEST/APK/PUBLISH PASS в указанном ограниченном scope;
FIELD postupdateANCS, actualonline, active route, vendorstartup иfullrestore OPEN.
Следующий шаг — проверить первый запуск после установки; новыйразбор не должен
снова смешивать успешныеcoldboot иwarm postupdate отказ. Подпись/настройки/Helper71 прежние.
