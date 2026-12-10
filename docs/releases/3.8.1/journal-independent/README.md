# Independent journal review — 3.8.1

**PASS for the frozen source scope and scoped executions; no blocking finding.**
See [review.md](review.md) for the counting, loss, severity, clear/disable, clocks,
lock ordering, export, ANCS retention and privacy review. Production source hashes
are recorded there and in [manifest.json](manifest.json).

| Evidence | Result | Scope |
|---|---:|---|
| [journal-repeat.txt](journal-repeat.txt) | 16/16 | Independent repeat of the author's real-journal portable suites |
| [junit-review.json](junit-review.json) | 7/7 | Actual aggregation and Sprut JVM JUnit methods |
| [extra-review.json](extra-review.json) | 2/2 | Independent queue saturation/severity ordering and ANCS operations rotation/clear scenarios |
| [journal-line-review.json](journal-line-review.json) | 1/1 | Complete synthetic CARD message through actual journal writer and TXT export |

These are separate executions, not additional tests to add to the full-CI count.
Android platform seams are stubbed in the portable journal runners. Actual journal,
queue, sanitizer, file IO, rotation and TXT export code executes. Android ZIP tests
were source-reviewed here; full Android CI, signed APK and FIELD acceptance belong
to the release acceptance record. No native133 fix, physical popup/READY proof or
unmeasured vehicle retention improvement is claimed. The CARD Bundle/Binder route
was source-reviewed; Binder was not executed. No field records or private values
are copied into this directory.

## Reproduce

Use Python 3 and a JDK supporting the source fixture (JDK 17 is suitable), with
`java` and `javac` available. The two scripts reuse
`tools/tests/test_journal_retention.py` and its Android seam stubs in this checkout;
they need no downloaded jar. Run from the repository root:

```sh
python docs/releases/3.8.1/journal-independent/reproduce_extra_checks.py
python docs/releases/3.8.1/journal-independent/reproduce_journal_line.py
```

Both print a JSON result and accept `--repo` and `--output`. Output files are created
exclusively, so an existing receipt cannot be overwritten. The CARD script obtains
its default line from [candidate-green.json](../card-callback/candidate-green.json)
and verifies the archived message hash. `--input` permits a separate synthetic
text input containing the same required fields. That is a new execution and must
not be attributed to this recorded input. The default synthetic message is 1471
characters, SHA-256
`284ddf9a28853654c40b3e5e13d4dffbbd42439c444375a4bb02a2ab3d78f4db`;
the newline-terminated input file hash is retained in the receipt.

The existing 16-test repeat can be reproduced with:

```sh
python -m unittest tools.tests.test_journal_retention tools.tests.test_journal_async
```

The seven-method JUnit receipt uses the real `RoutineReceiptAggregation`,
`SprutStartupTrace` and their corresponding test classes. Its pinned dependencies
are JUnit 4.13.2 and Hamcrest Core 1.3; their SHA-256 values are in the manifest.
Compile those four Java files together and run `org.junit.runner.JUnitCore` for
`dezz.status.widget.diagnostics.RoutineReceiptAggregationTest` and
`dezz.status.widget.sprut.SprutStartupTraceTest` with both jars on the classpath.

The checks were completed before this evidence was moved into the repository.
The four receipts are byte-identical to the original outputs. Relocation changed
only harness path/argument handling; the embedded Java scenario bodies were
verified unchanged and the scripts were syntax-checked. The already passing
scenarios were not rerun solely for relocation. The manifest records source and
artifact hashes so future executions can be compared without changing history.
