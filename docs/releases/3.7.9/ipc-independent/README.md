# Independent navigation invalidation review — 3.7.9

Reviewer scope: payload-free invalidation only. Base/remote-tracking commit
`09fde4549071e0aa2412508d48a818a2c9477728`, local branch `release/natro-3.7.9`.
The implementation and its own tests are owned by a different agent. No
production edits are made by this review.

Read: AGENTS, requirements check (24 modules / 449 canonical rows), COMMON,
CURRENT, routing, NAV, affected NATRO/GATE rows, implementation prerecord and
FIELD378 scope. Ledger discovery `broadcast Binder notifyChanged onUnbind очеред
поток` inspected all 59 matching sections at revision `8d95fdefab691dca`; full
S102/S106/S178/S341/S348/S349 and S162 matching context identify the applicable
conditions. Unrelated vehicle commands, BLE, music and geometry are excluded.

Applicable requirements: NATRO-001/003/004/023/028; NAV-004/005/006/010/011/012/
014/019/020/021; DIAG-001…004; REL-002/007/009/010/011/014. GATE-007/009/021/
075/107 physical acceptance stays OPEN. Runtime RAM must clear immediately;
receivers must read current state, and no delayed callback may replay clear or
an old route snapshot. Storage schema, sources, pixel gates and installer are
outside this patch.

The original repository sends the broadcast while holding its class monitor
from clear/persist/broadcast update. All inspected ACTION_UPDATED consumers
treat it as a signal and reread state. Moving only that signal is compatible
with synchronous endSession/clear, provided the worker does not acquire the
repository monitor and is independent of endpoint destruction.

Review gates: blocked IPC does not block producer/monitor; bounded work with one
in-flight + one latest signal; trailing invalidation; terminal drain race;
submission rejection race; runtime transport/diagnostic failure; unexpected
worker exit recovery; no per-service shutdown; unchanged synchronous clear and
current-state consumer semantics.

The standalone harness compiles the actual production dispatcher, not a model.
Its controlled executor cases test scheduling interleavings; the real executor
case tests bounds and concurrent requests. This is JVM evidence, not Android
Binder or KX11 timing/field acceptance. Full CI/APK/PUBLISH belongs to the main
release report.

## Results

Independent SOURCE/targeted TEST **PASS** for dispatcher SHA-256
`4ebfc3588a639f41310150ed785dcd7ad8a8c908590737b2b713f29a0ec4eb89`.
Repository/endpoint/storage hashes and unchanged method comparisons are in
`source-review.json`. The exact clear/persist/boot bodies, complete endpoint and
runtime preferences are unchanged from base. `notifyChanged` captures only
application context and defers the same package-scoped action without payload.

`initial-review-result.json` preserved the initial 7-case run: 5 PASS, 2 FAIL.
Unchecked `Error` from transport or diagnostics stranded the active claim;
`initial-dispatcher.java.txt` preserves the reviewed source. The author fixed
abnormal-exit cleanup without swallowing Error or moving clear asynchronously.
Two extra cases then checked scheduler Error and diagnostic Error after a
concurrent rejection had reserved a retry claim.

`final-review-result.json`: **9 independent cases PASS**, including 60,000
requests during blocked IPC (one in-flight + one trailing send), 2,000 terminal
drain races, latest reconnect state, concurrent scheduling rejection, bounded
runtime failure, diagnostic failure, four abnormal-exit/recovery cases and
10,000 requests to a shut-down executor (no caller-runs or emergency thread).
The author's separate actual onUnbind/disconnect/clear/notify body replay was
rerun and passed (1 Python test); it is not counted among the nine independent
cases and is not a whole Android runtime test.

No unresolved defect was found within this scope. A permanently blocked Binder
still blocks its dedicated worker; it cannot block producers or accumulate
unbounded pending work. After two transport RuntimeExceptions, the latest dirty
signal waits for the next request. A permanently shut-down executor cannot
deliver; production never shuts this process-lifetime worker on service destroy.
These bounds are deliberate, not guaranteed transport recovery. Android's
uncaught fatal Error may terminate the process; harness recovery proves claim
cleanup only, not survival of a real VM/process failure.

Reproduce with `python docs/releases/3.7.9/ipc-independent/run_review.py` (JDK
on PATH); append `--initial` for the preserved pre-fix helper. Full CI, issued
APK/PUBLISH and KX11/GATE-007/009/021/075/107 remain outside this review and OPEN
until separately evidenced by the release owner.
