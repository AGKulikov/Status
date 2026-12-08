# ANCS378 CI source-contract follow-up — 2026-12-08

The first full CI run failed three source-contract assertions, all requiring the
old literal `registeredSilentConnection(current, token)`. Runtime378 deliberately
passes a third argument: `exact.connectionAttempt.reassertCallsFor(token)`.
The complete actual-owner call no longer contains that old two-argument literal.
This report preserves the failure; it does not relabel the failed CI as a pass.
The exact CI failure metadata/XML is recorded separately in
[`failed-ci-run1`](../failed-ci-run1/).

Parent prerecord and independent pre-edit review approved a test-only correction.
Only the three affected test files changed. Each now requires the full normalized
`AndroidCentralRoute.registeredSilentConnection(current, token,
exact.connectionAttempt.reassertCallsFor(token))` expression. Whitespace is
normalized; the receiver, all arguments and exact-token query are still required.
The scoped transport test retains the reducer-before-diagnostic ordering assertion
and additionally requires the owner-token, process-registration ownership and
current accepted-attempt deadline guards before that reducer call.

All existing8s/3s timer, positive registration, same-wrapper/no-clientIf-churn,
single connectGatt, no scan/radio reset/unpair, bounded/address-free diagnostics
and other assertions remain. No test method was removed, ignored or filtered.
No production, timeout, owner policy or behavioral test was changed. Restoring the
old production call to satisfy the literal would discard the actual-issued-call
proof required by ANCS378-A and is not this fix.

## Local evidence

All stages used base HEAD `545d294910e4e712f733fa083692d0c7fa958285` plus only the
documented test edits for GREEN. Test and production hashes before/after are in
[`summary.json`](summary.json) and both detailed receipts.

| Stage | Actual methods | Outcome |
|---|---:|---|
| Initial portable harness without historical workflow fixtures |29|3 obsolete-literal failures plus2 missing-file errors; preserved as harness history |
| Exact CI fixture setup, original test sources |29|26 PASS, exactly the same3 assertion failures as CI |
| Exact CI fixture setup, corrected test sources |29|29 PASS,0 failures/errors |
| Existing actual adapter behavior regression rerun |22|22 PASS,0 failures/errors; unchanged test source |

The missing workflow errors were local harness omissions, not additional product
regressions; CI passed those historical release-identity methods. The runner now
uses the exact historical fixture tree
`16476dfb949ba0a69b4eb3ff94b9dcf9ceb69219`, temporarily exposes it through the same
workflow path as CI, and removes only its own temporary link/directory in `finally`.
It refuses modified fixtures or an unrelated existing workflow directory.

The portable runner compiles and invokes all real test bodies in the three classes
with minimal JUnit annotation/assertion adapters. It does not copy decision logic,
skip methods, run Gradle or replace the full Android CI. The actual adapter22
regression uses the existing fixture boundary documented in the
[ANCS implementation report](../../../tasks/2026-12-08-ancs-378.md).
These29 and22 counts overlap existing suites and must not be added to full CI.

Production SHA-256 remained unchanged between RED and GREEN:

| Class | SHA-256 |
|---|---|
| AndroidCentralRoute | `6d7730778dfd6f0143fe38401c2e030a784dcd9964fd637bdafb33eef94e09e6` |
| AncsConnectionAttemptV2 | `8fca171cd9e455c9e3515945eb4ac844dc1680b5247feec7c714aea2553da5e9` |
| AndroidCentralTransportV2 | `2b7f66809a07192dbe6736d57bf882631de05403b74a40585744e7d032cb706d` |

## Reproduce

From the repository root:

```sh
python docs/releases/3.7.8/ci-contract-review/run_contract_review.py --repo . --out /tmp/natro378-contract-review
python -m unittest discover -s tools/tests -p 'test_ancs_attempt_recovery.py' -v
```

The first command saves full method results and SHA-bound receipt; compilation or
test failure produces a nonzero exit. Original RED sources are preserved by the
base commit and their hashes in `red29-receipt.json`. The initial failed harness
receipt/log remain in `initial-missing-fixture.*` and are not counted as GREEN.

LOCAL source-contract/behavior evidence is PASS in the stated scope. A new exact
source commit, fresh full CI, independent recount, APK and publication checks are
still required. FIELD/native133/update-without-reboot gates remain separate.
