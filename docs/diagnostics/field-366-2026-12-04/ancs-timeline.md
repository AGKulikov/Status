# ANCS transport/session support — FIELD 3.6.6, 04.12.2026

Read-only inspection of the private 04.12.2026 diagnostics archive (SHA and filename in the parent report). References below are source filename:line. No production/source changes. Content and device identifiers omitted. Wall times are Moscow; durations use monotonic elapsed milliseconds.

**Result:** all three full 3.6.6 transport sessions reach reducer READY on the first GATT wrapper (owner 2, failures 0). The short installer process never starts a route. No 3.6.6 `v2-error`, `status=133`, same-wrapper reassert effect, or transition to WAIT_SYSTEM_CONNECTION appears in phone.txt:616–1600. Retained phone incidents all belong to 3.6.5. This is a short observation, not a reliability or recovery stress test.

## Session and boot inventory

| Journal/operations session | Phone session | Version evidence | Classification and retained boundaries |
|---|---|---|---|
| e18-32b2 | not retained here | 3.6.5 per previous published FIELD report | Historical 03.12, operations.log:1–446, 18:11:23–18:29:33; elapsed 26,163–1,115,815. |
| d9a-2e9c | not retained | 3.6.5, operations.log:463 | Historical new boot, 03.12 18:33:46–18:37:12, operations.log:447–628, elapsed 12,523–217,959. |
| dc9-2eeb | not retained | 3.6.5, operations.log:646 | Historical new boot, 03.12 18:39:50–18:49:58, operations.log:629–905, elapsed 12,707–620,104. |
| d7d-2f0b | not retained | 3.6.5, operations.log:920 | Historical new boot, 04.12 07:47:30–07:50:16, operations.log:906–1039, elapsed 12,708–178,860. |
| e40-2fa9 | e40-334a | 3.6.5/code 208021398, phone-incidents.txt:219; operations.log:1057 | Pre-install boot 1482, LOCKED_BOOT_COMPLETED at phone-incidents.txt:222. Ordinary phone tail:1–615 (start retained only in incident); journal.log:1–2174; operations.log:1040–1304. |
| 26b2-55fb8 | 26b2-564b9 | 3.6.6/code 208021399, phone.txt:616; operations.log:1315 | Same boot, short package-replacement process. phone.txt:616–622; journal.log:2175–2379; operations.log:1305–1379. BLE explicitly deferred for cleanup, phone.txt:619–620; no route/connect/READY in retained process. |
| 2ac6-57c78 | 2ac6-57d90 | 3.6.6/code 208021399, phone.txt:623; operations.log:1390 | Same boot, full warm post-install process. phone.txt:623–929; journal.log:2380–3615; operations.log:1380–1640. |
| df3-3739 | df3-3a0a | 3.6.6/code 208021399, phone.txt:930; operations.log:1661 | Cold boot 1483, LOCKED_BOOT_COMPLETED at phone.txt:931–933. phone.txt:930–1280; journal.log:3616–4569; operations.log:1641–1851. |
| dcd-343a | dcd-36ac | 3.6.6/code 208021399, phone.txt:1281; manifest.json:3–5; operations.log:1872 | Latest cold boot 1484, LOCKED_BOOT_COMPLETED at phone.txt:1282–1284. phone.txt:1281–1600; journal.log:4570–5450; operations.log:1852–1990. |

Different logger suffixes are not extra processes: PID prefix, monotonic/wall progression and route epoch agree. e40→26b2→2ac6 retain one monotonic boot; then monotonic reset plus incremented bootCount establishes df3/dcd as separate boots. Older boot labels use monotonic resets, not an inferred physical power-cycle cause.

Manifest snapshot is elapsed 75,027 ms (manifest.json:7–8), while phone writer completes at 79,319 ms (:25); phone.txt ends at 78,279 ms. Export is not one atomic instant. Manifest uptime must not be treated as a cutoff for every channel. Wall/elapsed offsets change around one second in the cold boots, so wall subtraction is unsuitable for exact latency.

## Full 3.6.6 transport timelines

All timestamps in this table are elapsed ms. READY means reducer transition, distinct from subsequent controller route status.

| Event | Warm 2ac6 | Cold df3 | Latest cold dcd |
|---|---:|---:|---:|
| Phone session begins | 359829 (phone:623) | 14859 (phone:930) | 13997 (phone:1281) |
| Controller starts session | 367839 (phone:630) | 15641 (phone:941) | 15279 (phone:1292) |
| STARTUP_QUIET | 369056 (phone:662) | 17756 (phone:969) | 17950 (phone:1327) |
| Actual connect call starts | 372274 (phone:678; journal:2938) | 20768 (phone:991) | 21031 (phone:1359) |
| Actual connect returns wrapper | 372276 (phone:678) | 20777 (phone:991) | 21060 (phone:1359) |
| Connection callback received, status 0 | 373783 (phone:681) | 21549 (phone:1005) | 22503 (phone:1366) |
| Reducer CONNECTING→DISCOVERING | 373789 (phone:682) | 21558 (phone:1006) | 22507 (phone:1367) |
| Reducer READY | 377984 (phone:771) | 24443 (phone:1092) | 24437 (phone:1444) |
| Controller reports ANCS ready | 378050 (phone:773) | 24630 (phone:1094) | 24511 (phone:1446) |
| Session→READY | **18.155 s** | **9.584 s** | **10.440 s** |
| Controller start→READY | **10.145 s** | **8.802 s** | **9.158 s** |
| Actual connect start→READY | **5.710 s** | **3.675 s** | **3.406 s** |
| Wrapper return→READY | **5.708 s** | **3.666 s** | **3.377 s** |
| Connected reducer→READY | 4.195 s | 2.885 s | 1.930 s |

Warm session includes explicit 8 s package-replacement cleanup (phone.txt:624,627; start at :630). This explains much of its longer session→READY interval; it is not a GATT connection timeout. Connect API call durations are only 2/9/29 ms; these measure wrapper return, not connection completion.

Same owner 2 progresses through discovery, Service Changed, peer proof, route-control, telemetry, NS and DS subscriptions to READY. `connect_calls=1`, `reassert_calls=0` are captured in all three wrapper-return records (phone.txt:678,991,1359); warm and latest connection callbacks additionally have `exact_wrapper=true`, status 0 (journal.log:2954,4706). The cold df3 connection callback is independently in phone.txt:1005–1007. READY lines explicitly report owner 2/failures 0. No second live application GATT owner is evidenced.

Logged transport callback handling queues remain small: CONNECTION receipt→handler 3/3/2 ms respectively (phone.txt:681,1005,1366). Across all retained `ancs-callback-run` rows for those sessions, observed queue maxima are 8 ms (phone.txt:881, CHANGED), 8 ms (:1074, CHANGED), and 17 ms (:1402, READ); 32/30/32 logged rows respectively. These are maxima of logged samples, not an unsuppressed complete callback histogram.

Warm stays READY for 65.106 s before READY→WAIT_RADIO (phone.txt:894) and radio=false (:900). Cold df3 stays READY for 44.125 s before READY→WAIT_RADIO (:1232), radio=false (:1237), later APP_SHUTDOWN (:1278–1279). Those are radio/shutdown transitions, not a recorded ANCS retry failure. Warm/cold close returns with application owner 0 at journal.log:3584/4501; `native_release=unobserved` explicitly limits native-stack conclusions. Latest dcd has no down transition through phone elapsed 78,279, 53.842 s after READY (50.590 s to manifest snapshot).

## Historical failures, not current 3.6.6 errors

phone-incidents.txt:1 labels frozen pre-failure context; :4 says merged memory/disk, limit 3, current in-memory captured/retained 0. Presence of this file does not establish a current-session failure.

| Frozen incident | Attribution | Verified meaning |
|---|---|---|
| phone-incidents.txt:6–85 | 7042-3c098, 03.12 3.6.5; version :7 | Callbackless registered wrapper; error text at :84. |
| phone-incidents.txt:87–216 | Same historical 3.6.5 session | CONNECTION133 received 287871, handled 287873 while WAIT_SYSTEM_CONNECTION (:189–190). Immediate same-owner reassert transition (:194), then full ~8 s budget exhausted and wrapper retirement (:210–215). This is the previously studied 3.6.5 recovery case. |
| phone-incidents.txt:218–343 | e40-334a, 04.12 pre-install 3.6.5; version :219 | C4 hello WRITE failed status242 (:342); it is not an initial CONNECTION133. |

The ordinary e40 phone tail contains **four** actual pre-install peer-verification handshake failures, so the single frozen snapshot is not an exhaustive failure count:

- status242, owner2, VERIFYING_PEER→RETRY_DRAINING, elapsed24470; phone.txt:47–59.
- WRITE status133 on owner5, received25514/handled25515; phase VERIFYING_PEER, pending READ_PEER_PROOF; phone.txt:94–106. This is a write callback, not first CONNECTION133 in WAIT_SYSTEM_CONNECTION.
- WRITE status6 on owner9, elapsed29746; phone.txt:171–182.
- WRITE status6 on owner12, elapsed35585; phone.txt:240–253.

Application close evidence precedes new owners: operations.log:1094 (owner2 closed)→1099 (owner5 connect); :1121 (5 closed)→1128 (9 connect); :1140 (9 closed)→1152 (12 connect); :1164 (12 closed)→1190 (16 connect). These close records say native_release=unobserved. Recovery ultimately reaches READY owner16 at elapsed46941, phone.txt:369, **33.810 s from e40 phone-session start** (phone-incidents.txt:219). It recovered before the 3.6.6 installation.

## Comparison and limits

Published 03.12 FIELD 3.6.5 report `docs/diagnostics/field-365-2026-12-03/ancs.md` was cross-checked by the parent reviewer: warm actual initial connect→READY **61.608 s**, cold wrapper-return→READY **3.886/4.096 s**, cold phone-session→READY **11.479/10.030 s**. Current 3.6.6 warm connect→READY is 5.710 s; cold wrapper-return→READY 3.666/3.377 s and phone-session→READY 9.584/10.440 s. These runs show successful initial connections and roughly comparable cold startup times. They do not establish causality or a general speedup: conditions differ, only three full 3.6.6 sessions are retained, and the first-CONNECTION133/WAIT_SYSTEM recovery branch is **not exercised by 3.6.6 in this archive**. Notification/UI/APP_NAME stage analysis is intentionally outside this support report.
