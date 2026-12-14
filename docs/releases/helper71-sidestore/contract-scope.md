# Helper 71 packaging contract scope

This job packages the unchanged Helper 71 release archive. It does not change
Android code, Helper source, or the original Helper test assertions. Signing and
physical iPhone acceptance remain separate gates.

## Historical source contract

The complete original `verify-v71-personal-contract.sh` runs against a separate
checkout of `98e68647ca87e300879221843345d66362e18f10`, the historical commit that
introduced the Helper late-stop recovery fix and Apple SDK gates. The verified
Helper 71 source directory is copied into that checkout and compared byte for
byte before the original script runs. The iPhone build still uses the main
checkout's verified Helper 71 sources.

The complete contract passed locally on 2026-12-14 with this baseline: all nine
Python verifiers and all subsequent shell assertions. The source inventory digest
was `f4c402cbc47829b0194bf8563a62c9613121152f86909e2f4e11a3d4e2d0f3d7`.
The CI result is recorded separately in `historical-source-contracts.log`.

This historical reference is not asserted to be the exact Natro 3.0.5 release
commit. The Helper's original `RELEASE.txt` names Natro 3.0.5 as its paired runtime;
the selected reference is the independently verified compatible fix baseline.

## Current Android 3.9.1 diagnostic result

The complete original contract against Android source
`6a768da31ab77921e17f7a134fe71e82c0cc384c` **FAILED** locally on 2026-12-14.
Independent execution of all nine Python verifiers produced **8 PASS, 1 FAIL**:

| Verifier | Local result |
| --- | --- |
| `verify_wire_protocol.py` | PASS |
| `verify_enrollment_v1.py` | PASS |
| `verify_role_switch_policy.py` | PASS |
| `verify_helper_peripheral_route.py` | PASS |
| `verify_helper_central_route.py` | PASS |
| `verify_helper_telemetry.py` | PASS |
| `verify_car_remote_v1.py` | FAIL, original line 156 |
| `verify_helper_switch_runtime.py` | PASS |
| `verify_live_activity_v71_personal.py` | PASS |

The failing assertion searches both entire Android transport source files:

```python
assert "removeFirst()" not in route_a and "removeFirst()" not in route_b
```

Its only matching call is `callbackOwners.removeFirst()` in
`AndroidCentralTransportV2.java`, inside `rememberCallbackOwner()` (line 3571 at
the recorded Android commit). That deque retains at most eight callback-owner
records for diagnostics; it is separate from C5 output frames. The historical
blanket assertion therefore conflicts with a later diagnostic history queue.
The current full contract is not reported as passing.

Both current `sendCarRemoteFrame()` implementations still use
`CarRemoteFrameQueueV1` and report `REJECTED_PRESSURE` as a protocol error.
The following inputs are byte-identical between the historical reference and
the recorded Android 3.9.1 source:

- `docs/ancs-v2-wire-vectors-v52.json`
- `docs/car-remote-v1-vectors.json`
- `app/src/main/java/dezz/status/widget/phone/transport/switching/ble-role-switch-transition-vectors.json`
- `app/src/main/java/dezz/status/widget/phone/transport/v2/IphoneBleProtocolV2.java`
- `app/src/main/java/dezz/status/widget/phone/transport/v2/IphoneCarRemoteProtocolV1.java`
- `app/src/main/java/dezz/status/widget/phone/transport/v2/CarRemoteFrameQueueV1.java`

This evidence supports running the unchanged archival source contract against
its pinned compatible baseline for an unchanged Helper packaging task. It does
not establish current-runtime or physical-device acceptance. No assertion was
removed, ignored, patched, or rewritten.
