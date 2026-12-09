#!/usr/bin/env python3
"""Run independent CARD cases against one immutable snapshot of production files."""
import argparse
import hashlib
import importlib.util
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[3]
BASELINE = '2e3fa29e38924bcfab434135d87958f9be10fa51'
FIXTURES = (
    'test_turn_card_source_integration.py', 'test_primary_turn_callback_revisions.py',
    'test_primary_turn_observer.py', 'test_turn_command_freshness.py',
    'test_stock_maneuver_commands.py',
)
NAMES = ('PrimaryTurnObserver', 'PrimaryTurnSample', 'StockTurnPixelMatcher',
         'ReflectMethods', 'StockTurnTextures', 'StockManeuverCommands',
         'ManeuverDestinationVisibility')


def git_file(revision, path):
    return subprocess.check_output(['git', 'show', revision + ':' + path], cwd=ROOT)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--revision', help='Git revision; omitted means a copied working-tree snapshot')
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    result = {'schema': 1, 'production_revision': args.revision or 'working-tree snapshot',
              'fixture_revision': BASELINE, 'production_sha256': {}, 'fixture_sha256': {},
              'cases': [], 'field_acceptance': 'OPEN'}
    with tempfile.TemporaryDirectory() as directory:
        temp = Path(directory)
        fixtures = temp / 'fixtures'
        fixtures.mkdir()
        for name in FIXTURES:
            body = git_file(BASELINE, 'tools/tests/' + name)
            (fixtures / name).write_bytes(body)
            result['fixture_sha256'][name] = hashlib.sha256(body).hexdigest()
        for name in NAMES:
            path = 'navigator-mod/src/main/java/ru/natro/navigation/' + name + '.java'
            body = git_file(args.revision, path) if args.revision else (ROOT / path).read_bytes()
            target = temp / path
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(body)
            result['production_sha256'][path] = hashlib.sha256(body).hexdigest()
        test = ROOT / 'tools/tests/test_turn_structural_callback_independent.py'
        result['independent_test_sha256'] = hashlib.sha256(test.read_bytes()).hexdigest()
        sys.path.insert(0, str(fixtures))
        spec = importlib.util.spec_from_file_location('independent_structural_pipeline', test)
        module = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(module)
        os.environ['CARD_INDEPENDENT_SOURCE_ROOT'] = str(temp)
        test_class = module.StructuralCallbackIndependentTest
        test_class.setUpClass()
        try:
            for case in module.CASES:
                command = ['java', '-cp', test_class.classpath,
                           'ru.natro.navigation.TurnCardIntegrationReplay', case]
                run = subprocess.run(command, text=True, capture_output=True, timeout=10)
                result['cases'].append({'name': case, 'passed': run.returncode == 0,
                                        'exit_code': run.returncode,
                                        'stdout': run.stdout, 'stderr': run.stderr})
        finally:
            test_class.tearDownClass()
    result['passed'] = sum(case['passed'] for case in result['cases'])
    result['failed'] = len(result['cases']) - result['passed']
    result['skipped'] = 0
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + '\n')
    print(json.dumps({key: result[key] for key in ('passed', 'failed', 'skipped')}))


if __name__ == '__main__':
    main()
