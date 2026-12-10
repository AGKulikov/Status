# Матрица приёмки3.8.1

10.12.2026. **SOURCE/TEST/APK/PUBLISH PASS; FIELD OPEN.**
Runtime317ec1db/tree88214ad1; CI48486058783:2894Android/540XML+618Python,
0failures/errors/skips, independent recount и required381migrationcase PASS.
Actual signed pair/API28/native API/11DEX IPC checks PASS. Publisher48581683163 /
release476897914/stable latest18:35:34МСК;14assets/13SUMS, independent updater/APK55/27
и source5610files/647dirs/48exec/125264584blob bytes PASS.
[Финальный closeout и receipts](../../tasks/2026-12-10-release-closeout-381.md).
[Протокол](README_RU.md), [local evidence](local-verification.md),
[prerecord](../../tasks/2026-12-10-improvements-381.md).

| Требования / зависимости | Текущее свидетельство | Открыто |
|---|---|---|
| CARD-011/017/018/019/020/026, MAP-033/054; GATE-035/041/058/060 | [Author 117 PASS](card-callback/README_RU.md) и отдельные [independent 13 PASS](card-independent/README.md), baseline 8 PASS / 5 RED: exact native bitmap + whole motion footprint inside original crop, full candidate universe | Actual APK PASS; exact FIELD380 cause/оба экрана/30мин |
| NAV-019/020/021, MAP-017/032/034/040, NATRO-023; GATE-075/082/087/107 | Прежние native graphics/opacity/details/crop/source/epoch/owner/ABA/competitor/freshness/work/deadline guards; no TTL/scaling relaxation | [Selected 30 fresh / 0 retained comparisons и 2 cancellation PASS](card-independent/README.md); fullCI PASS; physical CPU/GC/frame pacing/coldstart/resize OPEN |
| DIAG-001…004/007/008/009; ANCS-006 | [Journal scope](journal-retention/README.md): exact3 families / 30 s aggregation, counts/firstlast, clear/disable/export, causal не агрегируется; 100% causal сохранены в replay старого input, system-process operations protected; baseline 3 FAIL→16 production replay PASS +7JUnit отдельно | Full AndroidCI PASS; новая381 retention/нагрузка на автомобиле |
| NATRO-031; MUSIC-WAVE-DIAG/MUSIC-WIFI-BOOT | Short harmless origin survives real logger; credentials filtered; DNS/auth/retry/Music/PLAY policy unchanged | FullCI/regression PASS; external DNS/native playback FIELD |
| ANCS-001…007/012…015, NOTIF; GATE-061/096; UPDATE-CENTER-349 | Transport/radio/Helper71/direct installer не меняются без causal оснований | Full regressionCI PASS; update безreboot/новое уведомление/штатный Bluetooth/133 FIELD |
| REL-001…011/013…017, BASE-001/004/006; GATE-003/004 | [Release tooling](release-orchestration-review.json):414/658, previous380 отдельно от packaging358,35+10+7 scoped suites/mutation checks PASS отдельно | Exact runtime/fullCI/recount PASS; actual signedAPI28 pair/native API/IPC и publication/updater/APK/source readback PASS; физическая установка остаётся FIELD |
| REL-002; backup contract | [Migration](migration-verification.json):79 sources 335…413→414/same/reject/schema/no mutation; historicalmethods unchanged; [root3 owner review/inventory 101](../../backup/2026-12-10-storage-review-381.json) PASS,98 unchanged/policies preserved | Full Android migrationcase PASS; physical restore/powerloss OPEN |
| REL-013/014/016; KNOW-002/003 | Published prerecord2728eb7b/tree9b8a4b83, component tasks, previous negative FIELD preserved | Consolidated source docs/requirements build/check 24/449 и links/JSON PASS; exact remote runtime checkpoint и все release readbacks PASS; closeout публикуется отдельным документационным коммитом, runtime tag/archive неизменны |

[Полный local Python](local-python-suite.json): 618 PASS, 0 failures/errors/skips;
первая environmental попытка сохранена отдельно. Полный Android/Python CI подтверждён выше; первая local попытка остаётся историей.

REL-012 N/A: новый дизайн приборки не создаётся. Локальные/repeated/synthetic
counts не суммируются с fullCI.35,184% — replay старого journal input, не measured
381 on-car improvement; no fieldcause claim из7geometry-unknown samples.
