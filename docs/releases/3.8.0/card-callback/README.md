# Road-only callback acquisition and precise admission diagnostics

See [scoped task and field dictionary](../../../tasks/2026-12-09-card-380.md).
Runtime baseline379 51de68d4; development base2e3fa29 (docs-only after runtime).

- `baseline-red.txt`: own actual factory→capture→main producer1positive fails.
- `candidate-green.txt`: same scenario passes with original sample/native timestamps.
- `diagnostics-tests.txt`:3 production-chain diagnostic cases PASS, including a
  synthetic implementation of the verified native75% bitmap path.
- `scoped-tests.txt`:84 executed;83pass and1missing-javac environment error.
- `factory-fixture-failure.txt`: after local compiler fallback, isolated old stub
  lacked the newly observed metadata fields. This is fixture compatibility, not
  a production failure or gate relaxation.
- `factory-retry.txt`: the adapted isolated factory test passes. All substantive
  assertions and source guards remain.

Command for the11module scoped run: `JSON_JAR=/path/to/json.jar PYTHONPATH=tools/tests
python -m unittest test_stock_maneuver_commands test_stock_turn_textures
 test_primary_turn_observer test_primary_turn_callback_revisions
 test_primary_turn_callback_pipeline test_turn_command_freshness
 test_turn_card_source_integration test_turn_equivalent_group_pipeline
 test_turn_equivalent_group_consumer test_primary_turn_road_callback
 test_turn_card_admission_diagnostics` (join as one shell command).
Local Java21 compiler/module and org.json20240303; existing native/platform fixtures.
Independent frozen baseline/candidate evidence is adjacent in `../card-independent/`.
Full release CI and vehicle acceptance are separate gates.

Final local result after independent historical-ABA blocker correction:
`final-scoped-tests.txt` **84/84 PASS**, no skips/errors. Exact production/own-test
SHA-256 values are in `source-sha256.json`. The failed interim candidate and the
independent18/18 final result are preserved in `../card-independent/`; see task for
why reboxed raw artwork must carry the current non-road mutation fence.
