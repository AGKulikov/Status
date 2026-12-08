# Independent matcher correctness corpus for 3.7.7

This bundle preserves the independent 1,200-case synthetic oracle used by the
read-only review. It contains no real capture pixels, roads, private identifiers,
compiled classes, downloaded dependencies or temporary outputs.

## Exact inputs

- Production path: `navigator-mod/src/main/java/ru/natro/navigation/StockTurnPixelMatcher.java`
- Required production SHA-256: `c165b69fcc76d7bfb8e3c9a23e87297b7578eb8a0b129a36687e174c211f5aad`
- Original helper/oracle definitions were read from the reviewed test file
  `tools/tests/test_stock_turn_pixel_matcher_budget.py`, SHA-256
  `310c1c95d391e67ec482671bc8ae8fb8fa23a13be85ea98e5aea300c975dc28c`.
  This standalone harness retains only the needed synthetic renderer, full
  predicate, exhaustive 225-alignment oracle and independent corpus loop.
- Java seed: `377819`; corpus: 1,200 cases. Dimensions, alpha masks, supported
  phases, border anchors, corruption and shared work caps vary deterministically.
- `sha256.json` pins exactly the Java harness, runner and this recipe.

## Run

Requires Python 3 and JDK 21 (`java com.sun.tools.javac.Main`). From a checkout
containing the exact production source:

```sh
python /path/to/bundle/run_independent_oracle.py --source-checkout .
```

The runner checks all bundle hashes and the exact matcher hash before compiling.
Compilation and execution use an automatically deleted temporary directory;
no repository file is modified. It performs no network request. Do not run this
CPU workload concurrently with a performance measurement.

Expected summary:

```text
Independent synthetic oracle: 1200 cases; MATCH=622, MISMATCH=548, UNKNOWN=30; no wrong proof or budget excess
```

Each MATCH must have at least one full strict oracle match. Each MISMATCH must
have none. UNKNOWN remains inconclusive. Every case checks strict scan visits
plus witness checks <= `4*(w-1)*(h-1)` and the supplied shared work cap. A final
assertion pins all expected deterministic outcome counts.

## Evidence and limits

The original independent replay passed against the exact matcher hash above;
its bounded result is preserved in `independent-matcher-correctness.log` beside
the release review evidence. This extracted standalone bundle was prepared
while performance measurement was running, so its runner was not rerun at bundle
creation. That packaging status does not replace the original successful run.

This corpus and the separate 10 focused tests are local synthetic correctness
evidence, not additional full-CI test counts or a performance benchmark. Observer
aggregation, cross-trial uniqueness/freshness, starvation, physical card
continuity, KX11 CPU and attribution of the original FIELD gap remain separate.
