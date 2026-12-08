# CARD378 full-observer performance evidence

This directory is a new measurement of the complete production observer, sample,
matcher and reflection helper. It does not rewrite the377 evidence. Runtime baseline
is `7adf411583b4d0a9244364d88d84e0ac46ca33f3`. The current variant reads the four
complete files from the working tree and checks their SHA-256 before and after
every scenario. All Android/native APIs are synthetic fixtures, not KX11 measurements.

Scope and gates are preregistered in
[`2026-12-08-improvements-378.md`](../../../tasks/2026-12-08-improvements-378.md):
CARD378-C, NATRO-023/GATE-075, NAV-019/021/GATE-087/107 and DIAG/REL privacy/evidence
boundaries. No production file, frequency, resolution, strict predicate, work cap
or deadline is modified by this runner.

## Reproduce

Run from the repository root with a Java JDK supporting `Thread.threadId()` and
HotSpot `com.sun.management.ThreadMXBean`. Keep compilation/class outputs outside
the repository. Pause other heavy jobs for comparative timing.

```sh
python docs/releases/3.7.8/performance/run_observer_bench.py --repo . --variant baseline --out /tmp/natro378-bench-baseline
python docs/releases/3.7.8/performance/run_observer_bench.py --repo . --variant current --out /tmp/natro378-bench-current
python docs/releases/3.7.8/performance/run_observer_bench.py --repo . --variant current --out /tmp/natro378-cancel-deadline --cancel deadline --cancel-group
python docs/releases/3.7.8/performance/run_observer_bench.py --repo . --variant current --out /tmp/natro378-cancel-generation --cancel generation --cancel-group
```

Each ordinary scenario is a separate JVM with15 warmup and30 measured sequences.
Repeat cancellation with `--variant baseline` and without `--cancel-group` to cover
all eight combinations. `--cases` selects comma-separated scenarios; it does not
change a scenario's geometry. The supplied results contain full30-iteration runs.

The extra counter capability check reuses the compiled current benchmark:

```sh
java com.sun.tools.javac.Main -cp /tmp/natro378-bench-current -d /tmp/natro378-bench-current docs/releases/3.7.8/performance/CounterCapabilityProbe.java
java -XX:-UsePerfData -cp /tmp/natro378-bench-current ru.natro.navigation.CounterCapabilityProbe
python docs/releases/3.7.8/performance/verify_receipts.py
```

The counter probe is a separate availability check, not another timed row. The
audit checks the published receipts against the current four source files, their
probe hashes, exact case selection, bounds and outcomes; it fails after relevant
source changes rather than silently accepting an old benchmark.

The fixed fixture comes from `tools/tests/test_primary_turn_observer.py` at the
baseline commit. Exactly one compatibility addition applies to both variants:
`String card="";` in fixture `StockTurnTextures.Texture`. Baseline ignores it;
legacy scenarios leave it empty. Group scenarios set one identical synthetic
nonempty payload. It is an equality input, not a claim about native serialization
or the downstream consumer. Original and effective fixture hashes are in each
receipt. Current test fixture bodies are deliberately not substituted, because
they invoke APIs unavailable in the old sample. No baseline production class is
shimmed or replaced by a current class.

`ObserverBench.java` derives from the377 benchmark. It preserves all21 old cases
and adds11 exact-content group cases. Group textures have distinct source objects,
identical complete pixels/card/anchors/combined flags, and one matching route
position. The32×24,192×96 and900×450 geometry and1280×720 viewport are synthetic.
Group64 means8 sources ×8 route positions, with7 negative positions and one
positive position. Large-history cases have8 current sources plus one history of
an existing source,9 trials. Group variants do not apply the three differentiating
late pixels used by legacy unique-source cases.

Fresh proof requires `sampledAt == current capture time`. Older non-null proof is
counted separately as retained. `groupFresh` additionally requires multiple proof
owners; `mapAuthorizedFresh` uses actual `forMap()` when available. Captured work
metadata is read from the actual PixelCopy callback's `ObservedScene`, including
baseline ambiguous outcomes which clear `precedingProjection`.

CPU and allocation cover only the raster worker's whole observation sequence,
not main/UI, native hooks, IPC or full-process cost. Dual-segment
cases include the priming capture and the next capture. Work/trial counters refer
to the second capture only. Allocated bytes are per-worker allocation traffic,
not peak or retained process heap. Fixture PixelCopy request lists and diagnostics
retain test records, so this harness is not a long-run leak or Android memory test.
Wall timings include painting, fixture copies and1ms completion polling; they are
not Android UI latency. The ordinary controlled clock deliberately isolates the
work bound; only `CancellationProbe` uses a real monotonic clock.

The cancellation probe blocks worker `getPixels`, expires the900ms deadline or
invalidates the generation, then releases the raster call. It checks no proof,
recycling and unchanged work after cancellation. It does not run the main timeout
while blocked. A native raster call cannot be preempted; cancellation is observed
after it returns. This does not isolate a cancellation in the middle of group
equality, nor prove vehicle scheduling, frame pacing, GC or memory pressure.

Measurement iterations are not additional unit tests and must not be added to
full CI counts. SOURCE/TEST/APK/PUBLISH/FIELD remain separate evidence levels.
