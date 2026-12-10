#!/usr/bin/env python3
"""Replay exact production Java at a Git ref or current tree; requires JSON_JAR."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile

ROOT = next(p for p in Path(__file__).resolve().parents if (p / 'tools/tests').is_dir())
sys.path.insert(0, str(ROOT / 'tools/tests'))
import test_primary_turn_geometry_callback as replay


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--source-ref')
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--diagnostic-output', type=Path)
    parser.add_argument('--expect-failure', action='store_true')
    args = parser.parse_args()
    names = ('PrimaryTurnObserver', 'PrimaryTurnSample', 'StockTurnPixelMatcher', 'ReflectMethods',
             'StockTurnTextures', 'StockManeuverCommands', 'ManeuverDestinationVisibility')
    prefix = Path('navigator-mod/src/main/java/ru/natro/navigation')
    with tempfile.TemporaryDirectory() as temp:
        snapshot = Path(temp)
        hashes = {}
        for name in names:
            relative = prefix / (name + '.java')
            data = (subprocess.check_output(['git', 'show', args.source_ref + ':' + relative.as_posix()], cwd=ROOT)
                    if args.source_ref else (ROOT / relative).read_bytes())
            destination = snapshot / relative
            destination.parent.mkdir(parents=True, exist_ok=True)
            destination.write_bytes(data)
            hashes[relative.as_posix()] = hashlib.sha256(data).hexdigest()
        replay.ROOT = snapshot
        case = replay.GeometryCallbackPipelineTest
        case.setUpClass()
        try:
            result = subprocess.run(['java', '-Dnatro.card.diagnostic=true', '-cp', case.classpath,
                                     'ru.natro.navigation.TurnCardIntegrationReplay', 'compactDuringFirstCopy'],
                                    text=True, capture_output=True, timeout=10)
        finally:
            case.tearDownClass()
        proof_lines = [line for line in result.stdout.splitlines() if line.startswith('turn-proof ')]
        receipt = {'schema': 1, 'source_ref': args.source_ref or 'working-tree',
                   'base_head': subprocess.check_output(['git', 'rev-parse', 'HEAD'], cwd=ROOT, text=True).strip(),
                   'production_sha256': hashes,
                   'fixture_sha256': {name: hashlib.sha256((ROOT / 'tools/tests' / name).read_bytes()).hexdigest()
                                      for name in ('test_primary_turn_geometry_callback.py',
                                                   'test_turn_card_admission_diagnostics.py',
                                                   'test_turn_card_source_integration.py',
                                                   'test_primary_turn_callback_revisions.py',
                                                   'test_primary_turn_observer.py',
                                                   'test_turn_command_freshness.py')},
                   'case': 'compactDuringFirstCopy', 'exit_code': result.returncode,
                   'passed': result.returncode == 0, 'stdout': result.stdout, 'stderr': result.stderr,
                   'proof_line_lengths': [len(line) for line in proof_lines],
                   'expected_failure': args.expect_failure}
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(json.dumps(receipt, ensure_ascii=False, indent=2) + '\n')
        if args.diagnostic_output:
            args.diagnostic_output.write_text('\n'.join(proof_lines) + '\n')
        correct = (result.returncode != 0) if args.expect_failure else (result.returncode == 0)
        print(json.dumps({'expected_result_observed': correct, 'exit_code': result.returncode,
                          'proof_line_lengths': receipt['proof_line_lengths'], 'receipt': str(args.output)}))
        return 0 if correct else 1


if __name__ == '__main__':
    raise SystemExit(main())
