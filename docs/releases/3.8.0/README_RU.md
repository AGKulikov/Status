# Natro / Navigator 3.8.0 — опубликованный выпуск

09.12.2026, **19:07:46 МСК** (16:07:46Z): stable/latest, release475458176,
[tag natro-v3.8.0](https://github.com/AGKulikov/Status/releases/tag/natro-v3.8.0).
SOURCE/full TEST/APK/PUBLISH PASS; independent anonymous updater/APK readback
и public source inventory PASS. FIELD OPEN.

[Итоговый checkpoint](../../tasks/2026-12-09-release-closeout-380.md) ·
[поручение и prerecord](../../tasks/2026-12-09-improvements-380.md) ·
[матрица приёмки](acceptance-summary.md) · [release notes](release-notes.md).

| Приложение | Версия | versionCode |
|---|---|---:|
| Natro | 3.8.0 | 208021413 |
| Navigator | 30.3.0 Natro 3.8.0 | 739564657 |
| Music / Helper / HUD Speed Bridge | прежние, Music8 / Helper71 | без нового выпуска |

Оба APK устанавливаются поверх прежних, без удаления данных. Direct
download→verify→Android installer, package/signature, настройки и NAV-019 прежние.

## Состав изменений и ограничения

**Карточка.** [Причинный разбор](../../tasks/2026-12-09-card-380.md) воспроизвёл
в379 отказ первого proof, когда nextRoadName и native texture меняются между
GPU request/callback. Новый callback проверяет текущую road-only generation
по свежим пикселям; старые trials остаются конкурентами, non-road monotonic
fence защищает arrow/lanes/signs/failed-setter ABA. Identity/route/owner/geometry/
freshness/native timing/budgets не ослаблены; старые метры не продлеваются.
[Независимая матрица](card-independent/README.md):15baselinePASS/3expectedRED →
18GREEN.18-я negative проверка выявила historical-rebox non-roadABA в промежуточном
кандидате; [отказ](card-independent/review-blocker-nonroad-history.json) сохранён,
исправление перепроверено. [Author84scoped](card-callback/final-scoped-tests.txt)
и18independent не суммируются с полным CI.

Новые поля различают native type/accent/bitmap size, proof kind/action/identity
относительно primary, payload mask и точную причину prebinding отказа. Сырые
road names/coordinates/payload не записываются. Native SECONDARY75% уже включён
в bitmap; «все маленькие знаки не считывались» не является установленной причиной.
Far/near mapping и конкретная причина всех33FIELD379 интервалов, включая28,266с,
остаются OPEN. Это состояния журнала, не измерение пикселей; часть связана с route reset.

**ANCS.** [Доработка](../../tasks/2026-12-09-ancs-380.md) сохраняет первые delivery/
mirror milestones в прежнем64reserve, разделяет10epoch phase groups/first-owner
age и текущую попытку. Поздние результаты ограничены сводкой текущего процесса;
clear очищает её без нового бюджета. [50Python/32JUnit local](ancs/scoped-verification.json)
PASS отдельно, retentionRED→GREEN. Sole GATT/proven teardown/drain/peer/fresh-attempt8с,
retry, радио, Helper71 и installer прежние. Native133/56с не объявляются устранёнными;
Android mirror submission не доказывает physical popup.

**Sprut/Music.** [Доработка](../../tasks/2026-12-09-network-380.md): configuration→
firstONLINE через все attempts, до12DNS-recovery reason transitions на RPC owner,
queue receipt age/latest-PID relation/same-clock ambiguity. Историческая applied
OFFLINE не равна текущему playback. DNS/retry/auth/nativeMusic8 не меняются,
новых probes/PLAY/device commands нет. [Local16JUnit+1capture](network-startup/local-verification.json)
и новый ZIP export case покрыты профильными и полным CI в своих областях.

**Backup.** [Migration](migration-verification.json):78source versions335…412→413,
same413 без создания отсутствующего XML, reject334/414/schema mismatch без мутации;
historical methods неизменны. Нет новых defaults/schema/keys/roots/adapters.
[Storage review](../../backup/2026-12-09-storage-review-380.json):3existing owners
проверены, other98/policies прежние; inventory101/unit6/archivecore1PASS.
Начальный environment skip сохранён, затем core исполнен без skips. Физический
restore/powerloss не заменяется этой проверкой.

## Точный SOURCE и полный CI

Runtime `b7774037f10cc88e5476e34bf977105d23b1beef`, tree
`3231ba49b17e4f43330db122fbc8c6095c4b052e`, ветка `release/natro-3.8.0`.
[CI48339822655](https://github.com/AGKulikov/Status/actions/runs/48339822655)
SUCCESS, build orchestrator `83db03d8a8eb6d62fdf8775b9831e135e34e2e73`.
[Три actual archives](ci-archive-verification.json): API identity/size/SHA/CRC/safe paths PASS.
[Independent recount](ci-test-recount.json): **2888 Android/538XML +605Python**,
0failures/errors/skips, duplicate testcase identities0, копии XML побайтно совпали.
Required `restores379AndOlderDefaultsOn380WithoutMutatingRejectedSnapshots` PASS.
[Фактический CI log summary](ci-log-summary.json) хранит отдельные строки прогона;
его исторические имена ссылок соответствуют здесь ci-test-recount/ci-archive-verification.
Local/repeated counts к полному CI не прибавляются.

Первый [CI48336370381/source dd8e7ca](ci-first-attempt.json) остаётся FAIL:
Android2888/538XML/assemble PASS отдельно, Python596/errors1;9decision cases не
выполнились из-за пропущенного MusicWaveProvenance в extraction fixture.
[Correction](network-startup/fixture-correction/fixture-change.json): только
actual helper в compile list, без production/assertion changes; localRED→10GREEN.
Новый source b777 production byte-identical кdd8;605 — фактический результат
полного повтора, не сложение596 с10. Прежний prerecord686c2db4 и все отказы сохранены.

## Подписанная пара и публикация

[Independent APK review](independent-apk-verification.json),
[actual DEX pair](map-protected-pair-verification.json) и
[native API](independent-native-api-verification.json) PASS: стабильный единый
signer/v2/v3/exact API28/align/install-over379 metadata/payload кCI, protected-area
bit17/message23, native packaging boundary и13classes/32public declarations.
Проверка объявлений не доказывает доставку callback или physical rendering.

| APK | Байты | SHA256 |
|---|---:|---|
| Natro-3.8.0-signed.apk |30690034|`7becadc62b8b2a45db99d82b87ba6de3bb7c1296a615a10fbe42d07e8810c436`|
| Navigator-30.3.0-Natro-3.8.0-signed.apk |156477034|`91dd3294d58b3a90c9f87bd6a6a0f1b7032029495e22ccee27db8af669202da1`|

[Publisher48344439877](https://github.com/AGKulikov/Status/actions/runs/48344439877)
SUCCESS от `15141e756bed0ab17a6a7f9ec316caaa5a455bdf`.
[Два publisher archives](publisher-archive-verification.json) и
[14public assets/13SUMS](publication-verification.json) PASS. Release475458176,
latest true,19:07:46МСК; notes и подписанные inputs совпали с публикацией.
[Summary](verification-summary.json), [Natro report](release-report.json),
[Navigator report](navigator-release-report.json).
[Independent anonymous updater/APK readback](independent-public-channel-verification.json)
PASS: latest475458176/sourceb777, выбор413/657 из54Natro/26Navigator manifests,
оба фактически downloadedAPK SHA/size/stable signer/v2/v3/API28 совпали.

## Публичные исходники до документационного closeout

[Every-path/blob/mode verification](source-publication-verification.json) PASS
для anonymous source asset856136200:5503files/636dirs/47executable,
124412810compared blob bytes,0symlink/unsafe/missing/extra. Archive51959863bytes,
SHA256 `63b7e810af72828da56cdd1579571cae512d1d1f92be910c7a305f2e2dc3a784`.
[Source metadata](public-source-metadata.json), [anonymous download](source-anonymous-download.json),
[branch API](public-branch-api.json) и [release API](public-release-api.json)
подтверждают frozen branch/tag b777 до каких-либо docs edits. Pattern scan не
является исчерпывающим аудитом секретов/лицензий. Последующий docs commit не меняет
runtime tag, APK или этот source archive; remote docs verification отдельная.

## FIELD остаётся открытым

Отрицательный [FIELD379](../../diagnostics/FIELD_3_7_9_2026_12_09_RU.md) сохранён.
Непрерывность основной карточки HUD/приборки/карты, обе compact/full формы,
30мин/route reset/coldstart/resize, CPU/GC/frame pacing, native133 и update без
reboot/новое уведомление/штатный Bluetooth, DNS/ONLINE/playback и полный
restore/powerloss требуют проверки наKX11. Software/API/publication PASS не
означает устранение всех прежних задержек или подтверждение физических эффектов.
