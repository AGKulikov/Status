# Матрица приёмки 3.7.9

09.12.2026. SOURCE/full TEST/APK/PUBLISH PASS; FIELD OPEN.
Exact source51de68d4/tree81a77c45; CI48238167539 и independent recount:
2874Android/536XML+578Python,0failures/errors/skips, twoXMLcopies byte-identical.
[Протокол](README_RU.md), [этапы](../../tasks/2026-12-09-release-closeout-379.md),
[первоначальные критерии](../../tasks/2026-12-09-improvements-379.md).

| Требования | Выполнено / доказательство | Открыто |
|---|---|---|
| CARD-011/017/018/019/020/026; MAP-033/054; GATE-035/041/058/060 | Callback revision acquisition,17independent cases и native integration4scenarios GREEN; fullCI PASS. Native timestamp/identity/route/geometry/ambiguity/ABA/freshness прежние |  оба экрана/30мин/route/cancel/reconnect/visual parity и причинность всех FIELD gaps |
| NAV-019/021; MAP-017/032/034/040; NATRO-023; GATE-075/087/107 | Карта/native boundary и worker budgets не ослаблены; fullCI regressions PASS |  KX11CPU/GC/frame pacing/coldstart/resize/карта |
| NAV-004/005/011/020; NATRO-001/003/004; DIAG | Main IPC bounded worker, immediate clear/latest reconnect state; independent review/replay и fullCI PASS |  physical update/teardown, причинность прежнего ANR |
| ANCS-001…006/012…015; NOTIF; NATRO-031; GATE-061/096 | Runtime logic unchanged, полный regressionCI PASS; current378 READY/ONLINE были bounded positive | Native133, update безreboot/новое notification/штатный Bluetooth, Sprut стабильность |
| UPDATE-CENTER-349; S341 | Direct Android installer сохранён; собственный kill/restart не возвращён, package/signature/SHA/version checks прежние | Update наKX11 |
| REL-001…011/013…017; BASE-001/004/006; GATE-003/004 | Exact public source/tree, scoped tooling review, fullCI/recount/archives PASS; previous signed378 отдельно от packaging358; independent signed pair/API28/v2/v3/one signer/align/install-over378 metadata/native boundary/11DEX pair checks и32native API declarations; publisher14assets/13SUMS, independent anonymous public channel/source inventory PASS | physical install-over отдельно |
| REL-002; backup/S349 |77sources335…411→412/same/reject/schema/no mutation,2owner review/inventory101; required migration case вfullCI PASS | Physical fullrestore/powerloss |
| REL-013/014/016; KNOW-002/003 | Checkpoints/reviews/negative FIELD сохранены; итоговый release closeout подготовлен | Public docs commit/tree verification |

REL-012 N/A: новый дизайн приборки не создаётся. Health production changes N/A:
нового причинного дефектаANCS/Sprut для изменения379 не установлено; это не
закрывает их FIELD. Scoped local/repeated counts не суммируются сCI.

Actual native API: [receipt](native-api-verification.json), [stdout](native-api-verification.txt); runtime callback delivery остаётся FIELD. Publisher48240371532 и independent public readback PASS.

## Итог публичной проверки

[Publisher](publication-verification.json) и [archives](publisher-archive-verification.json) PASS; release474749367/stablelatest379,09:03:36МСК. [Independent anonymous APK/updater](independent-public-channel-verification.json):53Natro/25Navigator manifests, exact signed pair PASS. [Source](source-publication-verification.json):5386files/623dirs/47exec/123489639blob bytes,missing/extra/unsafe0, tag/branch51de доdocs closeout. SOURCE/TEST/APK/PUBLISH PASS; FIELD и remote verification отдельного docs commit остаются отдельными этапами.
