# KX11 ANCS Helper v75 Personal Team — Files, Bluetooth vehicle control and local Live Activity

Helper 75 adds a separate Natro location in the iPhone Files app on iOS 16 or later.
Open **Настройки → Хранилище в «Файлах»** while the phone and head unit share a local network.
Enter the IPv4 address, compare all four groups of the TLS fingerprint and then enter the dedicated
eight-digit PIN. The same screen verifies a changed address, refreshes the listing or disconnects.
See [installation and pairing](INSTALL_RU.txt) and the [storage protocol](../../docs/files/drive-v1.md).

The main app and the replicated NatroFiles extension share only the file credential through
Keychain Access Groups. Keep the original private group first when signing. The third bundle
identifier is ru.natro.kx11ancshelper.fileprovider. Keep both embedded extensions when re-signing.
A Personal Team or SideStore installation must be checked for compatible entitlements before use.
The [SideSign revision inspected for this build](https://github.com/SideStore/SideSign/blob/752d1ef602aa792a432ffa1e71646dc1ecf7363c/Sources/CodeSigning/CodeSignerAPI.swift#L95-L124)
maps the team prefix of existing groups if the profile allows them. A bare unsigned device build
can lack those entitlement records. Use a build which retains the entitlements or install
directly with Xcode. The installed signing tool and profiles may differ.
Read and write access depends on Android permissions and the USB volume. The extension relies
on the system-managed local cache. A revoked grant cannot erase copies already exported by a user.
Bluetooth and Safari pairing are independent.

Only DriveClient connects to the network in this project. It uses HTTPS, TLS 1.2 or later,
an ephemeral session and a device-specific certificate pin. It rejects redirects. To permit
manual trust evaluation of the local self-signed certificate on iOS 17+, the two participating
Info.plist files declare the same restricted local IPv4 ranges as the client. The Info.plist
exception does not authenticate a server. The code requires a pin before sending a PIN or token.
See [Apple's ATS guidance](https://developer.apple.com/documentation/bundleresources/information-property-list/nsapptransportsecurity/nsallowslocalnetworking)
and [Keychain access groups](https://developer.apple.com/documentation/security/sharing-access-to-keychain-items-among-a-collection-of-apps).

### Daily settings backups in the backup branch

After pairing, open **Резервные копии на iPhone** and choose a dedicated password.
An older Files pairing needs one new PIN exchange. On iOS 16+, the main app keeps a
separate backup grant and password in its private Keychain group after first unlock.
The extension can still read only the original Files grant while unlocked. Neither
grant is valid as the other. New head-unit certificates require a new password choice.

A BLE peer-ready transition, launch, foreground, network availability, calendar change
or optional iOS background refresh can start a check. A pinned POST to /v1/backup
carries the local day and the password for encryption by Natro. No app wake or daily
transfer is guaranteed when offline, force-quit, suspended or denied background time.
The app retains ten private slots in Application Support, excluded from iCloud backup.
It verifies the downloaded file against the peer's SHA-256 and keeps an atomic pending
record around the rename. An interrupted operation is resolved by rereading the slot.

An encrypted export never includes the password. Direct return via /v1/backup-return
requires confirmation of the current recipient and iPhone owner authentication. The
head unit still requires separate local review and approval. See [steps](INSTALL_RU.txt).
The Apple SDK build, signing, background execution and full restore on KX11 remain open.

Version 74 separates the lifetime of the local F201 database from the authenticated connection.
On a verified routine CONTROL unsubscribe, Helper revokes all peer access immediately. After
250 ms it may keep the same published service if the same manager is advertising and both local
tracking and Core Bluetooth report no subscribers. The next connection requires a fresh routine
proof, C4 acknowledgement, encrypted H and CONTROL subscription. An uncertain disconnect uses
the original owner-release and drain path.

An unprovable restore or opening Helper can request a single check. Opening the app before the
15-second grace ends keeps the request until the grace has elapsed. The check allows another
500 ms for callbacks. A busy exchange defers it until the exchange ends. No periodic timer runs.
A verified CONTROL owner renews the retry budget. A second generation alone cannot renew it.
The local journal distinguishes publication, HELLO, C4, H, disconnect, retention and release.
ANCS delivery still requires verification on the head unit.

Version 72 ends an obsolete pairing window when the same central and Android installation start a different exchange. Explicitly restart on the iPhone and compare the new code. A different peer cannot close the window. C4 ACK and encrypted H are logged separately without identifiers or key material.

This source candidate targets Personal Team provisioning. It contains
no Push Notifications or App Groups entitlement, because Apple does not provision those
capabilities for a Personal Team. Live Activities start locally while Helper is in the foreground;
APNs push-to-start from Natro is unavailable. On iOS 17+, Lock Screen buttons use
`LiveActivityIntent` and deliver commands to the already-running Helper through a finite Darwin
notification channel without opening the app. The card-level URL remains a non-button fallback.

The Shortcuts app exposes both `Запустить Live Activity Natro` and
`Остановить Live Activity Natro`. Start opens Helper because iOS only permits this local
`Activity.request` path in the foreground. Stop ends both cards immediately without APNs.

Minimum supported iOS: 14.0. Helper v75 uses the system CryptoKit HKDF implementation for the
enrollment protocol; devices left on iOS 13.x cannot install this build.

Helper v75 pairs with the Natro C4-enrollment runtime and keeps Route A as the production
topology:

- the car keeps one ordinary system bond and one user-visible iPhone identity for Classic
  HFP/A2DP/PBAP;
- Helper publishes F201 with one plain enrollment-only characteristic plus encrypted peer proof,
  CONTROL and telemetry;
- Android bootstraps the rotating LE facade through explicit ECDH/SAS enrollment and then owns
  ANCS discovery/recovery;
- Helper never creates another Bluetooth name, address identity, pair, or UI row.

The application opens on one dark Live-Activity-style vehicle dashboard. Climate, Seats, Vehicle,
Comfort and Media sections share the same state and demo model as the Lock Screen controls, with
four scenarios and visible three-stage heat/ventilation levels. Route diagnostics, route selection,
first-time C4 enrollment, the detailed ANCS journal/export and binding reset are under Settings.
Everyday control adds no PIN, QR or Wi-Fi server; it reuses the exact authenticated Bluetooth owner.

Classic and BLE remain different Bluetooth bearers. The product contract is one logical phone and
one system bond, not a claim that HFP/A2DP and GATT share one physical bearer.

This source checkpoint is a candidate, not a claim that reconnects are already field-stable. It
has portable source/replay coverage, but still needs an Apple-SDK build and the physical
iPhone/KX11 acceptance matrix below.

The iPhone Simulator intentionally shows a diagnostic screen and does not construct CoreBluetooth
managers. Simulator cannot establish this ANCS accessory topology and otherwise emits the
misleading `XPC connection invalid` console line.

## Why enrollment is required

The supplied KX11 field dump shows a Classic-only iPhone record with no LE identity keys/IRK.
Direct LE `connectGatt` to that public Classic facade repeatedly reaches a bounded status 133.
v63 does not weaken identity to a BLE name, MAC/address equality, nearest RSSI or manufacturer
bytes. Instead, the user opens Helper and Natro and starts one foreground 60-second enrollment.

## C4 ECDH/SAS protocol

F201 adds C4, `D2D9E4C4-47F1-4E44-A8BB-A932FD5AF200`. C4 is the only unencrypted characteristic.
It transports only protocol version, installation UUIDs, fresh nonces, ephemeral P-256 public
keys and HMAC proofs. H, CONTROL, telemetry, ANCS content and long-term keys never travel over C4.
H and telemetry remain `readEncryptionRequired`; CONTROL remains `writeEncryptionRequired`.

Android must request ATT MTU 185 and observe `onMtuChanged` with MTU >= 103 before C4. Enrollment
HELLO and RESPONSE are exact 99-byte frames; no implicit long-write fragmentation is assumed.
Both peers derive a high-entropy secret through ephemeral P-256 ECDH, HKDF-SHA256 and the exact
domain `NATRO-F201-ENROLLMENT-V1`.

Both screens show the same unbiased, zero-padded 8-digit SAS. The user must explicitly confirm all
eight digits on both screens. The SAS, private keys and session master are memory-only and never
logged. Only one session/central is accepted, HELLO is rate-limited, the window is generation-
fenced, and security deadlines use monotonic uptime. Wall time is UI-only.

The two confirmations are order-independent. After a MAC-valid Android 0x03 CONFIRM, C4 returns
an authenticated 0x80 WAITING_SAS frame while the iPhone confirmation is still pending. Once both
users have confirmed, Helper returns authenticated 0x83 PREAUTH_ACK. Android must verify and read
that exact ACK before touching encrypted H. Plain C4 never returns ATT authentication,
authorization, encryption-key-size or encryption-required errors: Android 9 can otherwise start
SMP merely because it sees one of those statuses. Invalid C4 requests fail with a non-auth status.

Only the exact central/generation that actually read 0x83 may read encrypted H. An invalid,
partial or non-zero-offset H read never opens FINAL_COMMIT or CONTROL. Android verifies H and the
selected Classic `BOND_BONDED` state before FINAL_COMMIT. Helper then stages a ThisDeviceOnly
Keychain WAL containing the new pending long-term key while retaining the prior active binding.
The 0x85 ACK is keyed by the pending long-term key and a deterministic transaction ID. A following
routine C4 proof under the pending key returns authenticated 0x84 but does not yet replace the
active key. Only after Android actually reads 0x84 and then completes a new exact encrypted H read
does Helper atomically promote pending to active. ACK/H loss or either process dying is therefore
recoverable without replacing the prior active key too early.

The Helper screen has an explicit “Сбросить связь Natro” action with destructive confirmation.
When no live CONTROL owner or in-memory handshake exists, it atomically deletes both active and
pending Natro Keychain records. It never removes or changes the system Classic pair or Helper
installation identity. No API exports key material.

Exact frames and crypto outputs are frozen in `enrollment_v1_vectors.json` and checked by
`verify_enrollment_v1.py`; Android must consume the same fixture.

## Production behavior

Route A is **iPhone Peripheral / Android Central**. Helper advertises only the F201 service UUID.
It does not advertise a local name, manufacturer alias, Route-B UUID, BLE address, or a second
pairing identity. The Helper installation UUID in the C4 transcript is accepted as identity only
after ECDH/SAS or a long-term-key routine proof. CONTROL ownership must match that proof and an
encrypted H read before telemetry is released.

F201 uses stable Core Bluetooth restoration identifiers and both `bluetooth-peripheral` and
`bluetooth-central` background declarations remain present so the diagnostic route can be safely
reclaimed after an update. When no authenticated Android owner is attached, Route A remains
locally active and advertising. The absence of Android is not a Helper startup error.

Helper cannot observe the car's HFP/A2DP/PBAP state. Natro is authoritative for the policy
“Classic is connected but ANCS is not ready”. Helper does not poll Classic state, delete pairing,
reset the global radio, or invent a proximity-based identity.

An authenticated F201 CONTROL owner is not restarted merely because Android is temporarily
waiting for ANCS. ANCS is a dynamic iOS GATT service: Android keeps the live owner and waits for the GATT Service Changed indication. Radio loss,
pending teardown and an uncertain peer always use the full release boundary.

Helper asks iOS for bounded background execution during cold restoration, disconnect settling
and full same-role recovery. The journal records the 750 ms drain, its actual duration, lateness,
owner-zero-to-start interval and task lifetime. iOS can refuse the request or suspend execution.

Helper continues to treat C5 synchronization as one connection edge. Catalog and state callbacks no
longer retry foreground-only `Activity.request` or resend Live Activity provisioning while the app
is backgrounded. If no local card exists, the one permitted retry occurs when Helper actually
becomes active. This removes the ActivityKit/C5 main-queue storm found in the 2026-08-24 road log.

## Experimental Route B

Route B (iPhone Central / Android Peripheral, F202 + `CBConnectPeripheralOptionRequiresANCS`) is
retained for diagnostics. It is exposed only with:

```text
-KX11ANCSHelper.experimentalRouteB YES
```

Without that explicit developer flag, Route B selection is rejected. v63 never runs both roles
concurrently. Diagnostic switching retains durable BRS2 state, exact C/A token matching, source
terminal confirmation, owner count zero, a fixed drain interval and a fresh target generation.

## Persistence and privacy boundaries

An in-place v51 → v63 update keeps bundle ID `ru.natro.kx11ancshelper`, both stable Core Bluetooth
restoration identifiers, the device-only installation identity, and the active/pending enrollment
WAL unchanged. The v50 → v51 migration rule remains intact: the backup-restorable v50 UUID is
deleted rather than imported. Enrollment keys and active/pending WAL records remain
`ThisDeviceOnly`.

The normal path does **not** delete the system pair, clear Bluetooth/GATT caches, toggle the global
Bluetooth radio, or touch unrelated BLE devices such as the GPS receiver. Corrupt or contradictory
durable evidence fails closed. Re-enrollment preserves the old active key until pending recovery
is authenticated.

## Telemetry

Helper 75 selects the radio class only from the service keyed by CoreTelephony's `dataServiceIdentifier`. It implements `CTTelephonyNetworkInfoDelegate`, so changing the line used for mobile data triggers an immediate bounded refresh even when NWPath remains cellular. An inactive 2G SIM can no longer override the active LTE/5G line. Diagnostics record only whether an active identifier exists, the service count and the resulting class; the identifiers themselves are never logged.


Helper reads battery percentage, charge/external-power state, network class and protected-data
lock state through public iOS APIs. The top-level owner forwards samples only to the exact ACTIVE
generation after encrypted CONTROL ownership is proven. Freeze/failure/generation replacement
clears pending telemetry and resets its sequence namespace.

v63 retains the event-driven telemetry model. Battery, power, path and lock updates are event-driven.
After Android has observed 30 seconds without ANCS or telemetry traffic, it may serialize one
20-byte `R` (`0x52`) frame on the already encrypted CONTROL channel. The frame carries the current
Android role and a fresh non-zero 16-byte request token. Helper coalesces overlapping requests,
re-samples public iOS state, and emits one increasing `T` frame. `R` cannot enroll, switch roles,
open an unauthenticated route, or bypass the exact CONTROL owner/generation fence.

Android owns the 30-second quiet timer and must enqueue `R` behind ANCS discovery/data work; it
must never run a parallel GATT operation. Helper does not create its own poll. On diagnostic Route B
the existing single ATT-with-response queue keeps at most one write in flight and selects queued
C/A before telemetry. On production Route A, pending C/A indications are likewise drained before
the latest coalesced telemetry value.

## Live Activity, Dynamic Island and demo

Helper 75 embeds `NatroLiveActivityExtension` (minimum iOS 16.2) while the main Bluetooth app keeps
its iOS 14.0 deployment target. It maintains two simultaneous Lock Screen activities. The upper
climate panel contains the compact Monjaro asset, cabin/outdoor/set temperatures, +/- and four
user-selectable climate buttons. The lower panel exposes four large configurable favourites; the
complete catalog is kept in contextual in-app sections instead of a tiny ten-button grid.
Three-stage seat heat/ventilation, steering-wheel heat and fragrance show their real levels (plus
Auto where the vehicle supports it) instead of a binary lamp. Dynamic Island has compact, minimal
and expanded presentations for both panels. A Personal Team cannot provision the App Group, so
on iOS 17+ each tile uses `Button(intent:)` and a finite Darwin notification name to reach the
already-running Helper without opening it. Commands that move glass or other protected hardware
still use the system AppIntent confirmation. A card-level URL fallback is validated and confirmed
inside Helper, but is not attached to the control buttons. Controls are enabled by a fully
synchronised C5 vehicle route, independently of ANCS availability.

The dynamic `ContentState` carries only status, three temperatures, four numeric values and four
flag bytes. Vehicle name, chosen IDs, vehicle visibility and the 300×157 image are static activity
attributes/resources. The encoded-state guard is 3.5 KB, below ActivityKit's 4 KB maximum, so one
bad catalog snapshot cannot make all subsequent updates disappear.

Settings contain automatic start, vehicle visibility/name, four upper and four lower swappable
controls, explicit start/stop for both cards and a clearly marked demo mode. In normal mode both
cards are created only after the authenticated C5 catalog reaches `isSynced`, and both are ended
with immediate dismissal as soon as that route is lost. ANCS remains a separate notification
status and never disables vehicle controls. Demo is the explicit exception: it starts without a
car with 19 °C cabin, 7 °C outside and 22 °C set point; both activities and the in-app dashboard
update from that same local state. Every toggle, finite option, range and one-shot command changes
visible demo state. Demo never changes the real ANCS boolean returned to Apple Shortcuts.

Automatic mode reacts to the exact `isSynced` false-to-true edge, not to every subsequent C5 state
update. A background connection records one bounded deferred-start status; opening Helper is the
foreground retry boundary required by ActivityKit.

This Personal Team build never requests or exports ActivityKit push tokens. It creates both cards
locally with `pushType: nil`, only while Helper is in the foreground and the authenticated C5 car
route is connected (or demo mode is explicitly enabled). It still ends existing cards immediately
when that route is lost. Direct APNs push-to-start from Natro is unavailable in this build.

Apple Shortcuts receives four App Intents: `Получить состояние ANCS`, `Ожидать подключения ANCS`
(bounded to 25 seconds), `Запустить Live Activity Natro`, and `Остановить Live Activity Natro`.
The start intent opens Helper for the foreground-only local ActivityKit request; stop ends both
cards without APNs. iOS 26 does not expose an API for a
third-party app to register a new Personal Automation event trigger named “ANCS connected”. The
supported automation is: the system car-Bluetooth trigger → wait for ANCS → condition on the Bool
result → the user's commands. No Shortcuts automation is required for Helper's own Live Activity
autostart.

## Connection journal

Helper keeps an always-on, bounded 1,600-line diagnostic journal covering Core Bluetooth power and
restoration, F201 publication/advertising, enrollment stages, CONTROL/C5 subscriptions, peer-ready
transitions, reducer phases/effects, Live Activity payload sizes and terminal/retry failures. Every
line has a process-session marker and sequence. Notification content, raw protocol payloads, keys,
tokens and device identifiers are filtered out. Settings can hide/show the journal, clear it and
export a plain `.log` file for troubleshooting; hiding affects presentation only, not collection.

## C5 vehicle control

Helper 75 retains C5, `D2D9E4C5-47F1-4E44-A8BB-A932FD5AF200`, without changing the occupied C2 role
protocol, and accepts a session only after the legacy 39 catalog IDs plus the final boundary
arrive. Thirteen v56 IDs are optional, capability-gated additions, so mixed v55/v56 operation does
not strand the session. C5 is encryption-required and is available only to the exact authenticated
CONTROL owner in the ACTIVE route generation. Route A uses indications toward Android and supports
both legacy writes-with-response and locally paced writes-without-response toward Helper;
diagnostic Route B reverses those directions. Both use the existing serialized ATT owner and clear
pending frames on freeze, disconnect or generation replacement.

`natro-car-remote-v1` is a fixed 20-byte frame with CRC-16, transaction ID, monotonic sequence and
bounded command age. It carries a finite one-byte control registry ID, never an arbitrary ECARX
function ID or zone. Values are exact signed 32-bit integers; range fields declare a scale so
temperature and percentage values do not sacrifice low ECARX enum bits to `Float32` rounding.

Natro advertises only runtime-supported entries. Helper disables unavailable controls, confirms
mechanical commands locally, rejects extra flags, and repeats HELLO when a catalog is torn instead
of exposing a partly synchronized UI. Android keeps its capability, vehicle-state and read-back
gates. The 58-entry finite registry adds rear-seat heat/ventilation, ambient mode/effect/color/theme,
close-only commands for four windows plus the sunroof, four individual reading lamps, all cabin
lamps and fragrance level 0–3. The latter six use the exact Passenger 1.14.0 PA methods and remain
capability-gated. Massage is intentionally absent because this vehicle does not have it.
Window/sunroof opening and continuous seat movement were not exposed as unsafe one-tap actions.
The shared protocol reserves four read-only STATE frames outside the command registry: `0xFB` direct APNs
provider readiness, `0xFC` cabin temperature (tenths °C), `0xFD` outdoor temperature (tenths °C),
and `0xFE` exact ANCS readiness. This Personal Team Helper never advertises `0xFB` readiness.
They are never catalog or COMMAND IDs, so the original 39-control baseline remains frozen and older
Helpers can ignore both these states and optional v56 catalog entries.
The shared fixture is `docs/car-remote-v1-vectors.json` and the portable audit is
`verify_car_remote_v1.py`.

## Build and portable verification

Run:

```sh
sh ./verify-v75-personal-contract.sh
```

On macOS the script also runs an unsigned iOS device build using Xcode and checks the embedded
products. Check a separate development-signed build on that Mac using
`python3 verify_files.py --signed /path/to/KX11ANCSHelper.app`. This verifies code signatures,
the bundle identifiers, provisioning grants, expiration dates and Keychain access group order.
The check must use the final signed product. A pre-signing check cannot detect changes
made on the phone by a subsequent signing tool.

The suite executes the unchanged `docs/ancs-v2-wire-vectors-v52.json` H/C/A/R/T fixture and the
new `docs/car-remote-v1-vectors.json` C5 fixture;
deterministic ECDH/SAS/C4 enrollment and routine vectors; strict negative decoding;
switch/recovery replays; restoration inversions; stale-generation fencing; exact owner release;
UUID-only advertising; Route-A enforcement; and Route-B developer gating. It audits the exact
Xcode Sources membership and build version.

The Python tests cover 384 modeled subscription release combinations and check the source
gates. With Swift installed the same script also executes the production retry and retention
policy for early foreground, busy exchanges and 32 disconnect combinations.

The Linux suite cannot compile against Apple's SDK. Its PASS is not a signed IPA or physical test.
Leave Push Notifications and App Groups disabled for all three targets. Check the actual signed
app and both extensions for valid provisioning and confirm shared Keychain access on iPhone.

## Physical acceptance still required

Before calling v75 Personal Team stable:

1. Install over v72, v73 and v74 separately without changing the existing system pair or Natro enrollment. Verify the
   existing protected CONTROL owner reconnects; then repeat a fresh enrollment with matching SAS and
   verify one visible phone identity, Classic HFP/A2DP/PBAP, F201 and ANCS.
2. Test mismatch/cancel/60-second expiry, wrong central, MTU below 103, five-attempt rate limit and
   background cancellation. None may expose H/CONTROL or replace the old binding.
3. Kill Helper/Natro before and after COMMIT/0x85/routine ACK/encrypted H. The pending WAL must
   converge or preserve the old binding without manual pair deletion.
4. Repeat Android restart, Helper restoration, iPhone lock/unlock, Bluetooth off/on and 20 exact
   CONTROL reconnects. Stale callbacks must not cross generation/session fences.
5. Trigger an ANCS service inventory change and verify Service Changed rediscovery instead of a
   reconnect storm. After 30 seconds of quiet, send one serialized R and verify exactly one fresh,
   increasing T response. Repeated R writes while a source callback is pending must coalesce.
6. In an explicitly diagnostic build, run Route A → B → A and prove owner zero before each target.
7. Enable demo away from the car and verify both cards start, show 19°/7°/22°, four upper and four
   lower controls, level indicators, temperature steps, Dynamic Island states and a ДЕМО badge.
8. With demo disabled, run “Получить состояние ANCS” and “Ожидать подключения ANCS” in Shortcuts
   before and after the real C5 ANCS-ready transition; the returned Boolean must never use demo.
9. Enable journal presentation, repeat one successful and one interrupted connection, export the
   log and verify stage/error detail is present without notification text or protocol secrets.

10. Repeat the ordinary disconnect with telemetry and C5 callbacks on either side of CONTROL.
    Verify the old session immediately loses command and telemetry access. A clean release
    preserves one F201 service. A remaining subscriber or a role change forces full teardown.
11. Open the scene during restoration, before 15 s and during routine C4. Verify a single
    deferred check at most, no interruption of live proof or CONTROL and no competing manager.
    Repeat with a locked iPhone and confirm a real test notification reaches Natro. Record
    separately any cases requiring the user to open Helper.
12. Verify ATT write batches reject all entries with a single response on the first request.
    Confirm Android and iPhone traces agree on each of HELLO, C4, H and CONTROL.

## iOS/platform limits

- If the user force-quits Helper, iOS may suppress Bluetooth restoration/background relaunch until
  Helper is opened manually. The app cannot override that rule.
- iOS controls background advertising contents and scheduling. Helper does not depend on a name.
- ANCS characteristic access requires iOS authorization. Helper cannot bypass a user denial.
- Core Bluetooth and the car UI own historical display caches; UUID-only protocol identity cannot
  promise how another UI renders an old row.

## Files acceptance on iPhone

Check the location under Browse with Helper in the background. Test an incorrect comparison
code, expired PIN, rejected local-network permission and a Wi-Fi address change. Open a
document on the head unit, copy it back, edit a separate copy, rename it and check a stale
version conflict. Test an empty folder, a large folder, a read-only volume, unplugging USB
mid-transfer and disconnecting with pending writes. Verify a previous token fails after
revocation. Recheck Bluetooth notifications and Live Activity after enabling Files.
