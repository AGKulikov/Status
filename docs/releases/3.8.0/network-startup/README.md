# Network/startup diagnostics380

See [task and boundaries](../../../tasks/2026-12-09-network-380.md) and
[local source hashes/receipts](local-verification.json).

The implementation improves observation, not Sprut DNS/auth/retry policy or Music
native queue selection. Configuration→ONLINE across retries, bounded reason codes
for unretired DNS, and queue evidence age/process provenance explain previously
ambiguous records without extra network/PLAY/device work.

Local production Java tests:16PASS. Production MusicWaveDiagnostics capture/state
replay:1PASS. The full Android ZIP export scenario is added but remains CI-only;
no physical startup/online/notification claim follows from these local checks.

Reproduce helpers with JUnit4.13.2/Hamcrest1.3, OkHttp4.12.0 and its Kotlin/Okio
runtime on Java21; compile the three production helper classes and corresponding
JUnit classes named in the receipt, then run org.junit.runner.JUnitCore.
Production capture replay has no downloaded dependencies:

```sh
python -m unittest tools.tests.test_music_wave_provenance_capture -v
```
