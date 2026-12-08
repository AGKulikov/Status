# Reproduce the CARD377 full-observer review

Read `REVIEW.md` for conclusions, cap selection and limitations. This bundle contains code, source receipts and numeric summaries only; no pixel captures, device identifiers, APKs or compiled classes.

Requirements: Python3, JDK21 (the benchmark uses `Thread.threadId()`), and a Natro checkout containing Git commit `fd2be23bd6ebc1c08b542c2157f5a785092a6a91`. The runner reuses the existing Android/native `JAVA` fixture strings from that commit's `tools/tests/test_primary_turn_observer.py`; it does not require a duplicate fixture tree.

Run baseline and current **serially**, with other CPU-heavy checks paused if comparing timings:

```sh
python3 run_observer_bench.py --repo /path/to/natro --out /tmp/card377-baseline --variant baseline
python3 run_observer_bench.py --repo /path/to/natro --out /tmp/card377-current --variant current
python3 run_observer_bench.py --repo /path/to/natro --out /tmp/card377-deadline --real-clock
```

The first two default to21 cases,15 warmup sequences and30 measured sequences. Each output directory contains immutable copied Java sources, build output and `results.json`. Compare source/fixture/probe hashes with the committed receipts before comparing results. Output directories are disposable scratch; do not commit their `.class` files.

The final source receipt is observer `cbbaa1c0baf6a711059ecfa8a3a5f1f97d1d8419779ff589b75052ad9d07fc15`, matcher `c165b69fcc76d7bfb8e3c9a23e87297b7578eb8a0b129a36687e174c211f5aad`; other production class hashes are unchanged in the result JSONs. A different source hash is a new experiment.

To reproduce why the smaller budgets were rejected:

```sh
python3 run_observer_bench.py --repo /path/to/natro --out /tmp/card377-cap8 --cap-multiplier 8 --cases twosegment64 --count 3 --warmup 1
python3 run_observer_bench.py --repo /path/to/natro --out /tmp/card377-cap12 --cap-multiplier 12 --cases coldlarge8history --count 3 --warmup 1
```

`--cap-multiplier` changes only the copied observer in the output directory. It never edits production. Expected fresh/retained outcomes are0/3 fresh +3 retained forcap8 and0/3 fresh +0 retained forcap12. The committed finalcap48 receipts have630/630 fresh and0 retained.

`matches` in JSON means fresh timestamps, not merely non-null samples. `retained` counts older proof separately. In dual-segment scenarios CPU/allocation include a priming and measured capture; `workUsed` belongs only to the latter. Controlled-clock benchmark timing cannot validate the900ms deadline; `--real-clock` runs the separate real-monotonic cancellation probe. It intentionally holds raster extraction beyond the deadline and verifies that the worker stops after release without requiring the main timeout.

Timings are executor observations, not KX11/Android UI latency or ANR guarantees. The final result is bounded work and preserved fresh proofs on this fixed corpus. Report CPU overhead as well as improvements; see the complete paired table in `REVIEW.md`.
