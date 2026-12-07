# Матрица приёмки кандидата3.7.5

07.12.2026. SOURCE reviewed и готов к freeze; [локальные проверки](local-verification.md)
PASS:520 Python без ошибок/пропусков и полный Navigator javac+D8.
[Состав](../../tasks/2026-12-07-improvements-375.md),
[протокол](README_RU.md). Старые отрицательные FIELD сохраняются.

| Требования | SOURCE / TEST | APK / PUBLISH | FIELD / ограничения |
|---|---|---|---|
| CARD-011/017/018/019/020/026; MAP-033/054; GATE-035/041/058/060 | SOURCE/local TEST/independent reviews PASS: [source](../../tasks/2026-12-07-card-source-review-375.md), [matcher](../../tasks/2026-12-07-pixel-matcher-review-375.md). FullCI OPEN | OPEN | USER: stock подсказка остаётся. Причина всех gaps, physical continuity и CPU timing OPEN; no stale/fallback arrow |
| ANCS-001/002/003/006/012…015; UPDATE-CENTER-349; GATE-061/096 | SOURCE/focused36 portable (включая18 recovery) PASS; [independent review](../../tasks/2026-12-07-ancs-review-375.md) PASS; отдельно22 installer/3 retirement PASS. FullCI OPEN | OPEN | Только synchronous rejection/exception. Accepted8с прежние; native133 причина и update/recovery на KX11 OPEN |
| NAV-004/005/011/019/020/021; NATRO-031; MUSIC-WAVE-DIAG | Resource-ID cache SOURCE implemented, [independent review](../../tasks/2026-12-07-startup-review-375.md) PASS, focused6replays PASS; fullCI OPEN. Sprut unchanged | OPEN для изменённой области, иначе N/A с обоснованием | Cold-start cause/физические карты OPEN; current Sprut/Music успех не отменяет прошлые отказы |
| DIAG | Bounded transition/sequence/suppression implemented;23 JUnit и [independent review/stress](../../tasks/2026-12-07-diagnostics-review-375.md) PASS. FullCI OPEN | OPEN | Admission/summary не гарантируют запись writer или physical pixels |
| REL-001…011/013…017; BASE-001/004/006; GATE-002/003/004/006 | [Identity/packaging review](../../tasks/2026-12-07-release-review-375.md) PASS; полный local Python520 и final Navigator javac+D8 PASS. Final commit/tree и full CI OPEN | Actual pair OPEN; внешняя публикация BLOCKED автоматической проверкой | Install-over/30мин и OEM effects OPEN |
| Backup/defaults | Review ceiling407→408 и трёх owners PASS; inventory101 PASS. Новая Android regression CI OPEN | OPEN | Полный physical restore/powerloss OPEN |

N/A допускается только с явной причиной вне состава; отсутствие проверки — OPEN.
Частичные проверки не суммируются с полным CI. Поле PUBLISH не закрывается
локальным commit, ключевым handoff или планом публикации.
