#!/usr/bin/env python3
"""Run actual source-contract test bodies with the exact historical CI fixtures.

Minimal JUnit assertion adapters allow a host JDK run; this does not replace
Android/Gradle CI. No production source is compiled or modified by this runner.
"""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import tempfile

FIXTURE_TREE = '16476dfb949ba0a69b4eb3ff94b9dcf9ceb69219'
NAMES = ['dezz.status.widget.Natro233FastStartupOverlayContractTest',
         'dezz.status.widget.Natro235RoadLogRecoveryContractTest',
         'dezz.status.widget.phone.transport.v2.AndroidCentralTransportV2SourceTest']
RUNTIME = ['AndroidCentralRoute.java', 'AncsConnectionAttemptV2.java',
           'android/AndroidCentralTransportV2.java']

def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--repo', type=Path, required=True)
    parser.add_argument('--out', type=Path, required=True)
    args = parser.parse_args()
    repo, out = args.repo.resolve(), args.out.resolve()
    out.mkdir(parents=True, exist_ok=True)
    def git(*parts):
        return subprocess.check_output(['git', '-C', str(repo), *parts], text=True).strip()
    actual_tree = git('rev-parse', 'HEAD:tests/fixtures/release-workflows')
    if actual_tree != FIXTURE_TREE:
        raise RuntimeError('historical CI fixture tree mismatch')
    if git('diff', '--name-only', 'HEAD', '--', 'tests/fixtures/release-workflows'):
        raise RuntimeError('historical CI fixture files modified')
    tests = [repo / 'app/src/test/java' / (name.replace('.', '/') + '.java') for name in NAMES]
    runtime = [repo / 'app/src/main/java/dezz/status/widget/phone/transport/v2' / name for name in RUNTIME]
    inputs = tests + runtime
    hashes = {str(path.relative_to(repo)): sha(path) for path in inputs}
    link = repo / '.github/workflows'
    made_parent = not link.parent.exists()
    made_link = False
    try:
        if link.exists() or link.is_symlink():
            if link.resolve() != (repo / 'tests/fixtures/release-workflows').resolve():
                raise RuntimeError('existing workflows path is not the pinned CI fixture; preserve it')
        else:
            link.parent.mkdir(exist_ok=True)
            link.symlink_to('../tests/fixtures/release-workflows', target_is_directory=True)
            made_link = True
        with tempfile.TemporaryDirectory(prefix='ancs-contract-javac-') as temporary:
            temp = Path(temporary)
            (temp / 'org/junit').mkdir(parents=True)
            (temp / 'org/junit/Test.java').write_text(
                'package org.junit; @java.lang.annotation.Retention(java.lang.annotation.RetentionPolicy.RUNTIME) public @interface Test {}')
            (temp / 'org/junit/Assert.java').write_text(
                'package org.junit; public class Assert {'
                'public static void assertTrue(boolean v){if(!v)throw new AssertionError("expected true");}'
                'public static void assertTrue(String m,boolean v){if(!v)throw new AssertionError(m);}'
                'public static void assertFalse(boolean v){assertTrue(!v);}'
                'public static void assertFalse(String m,boolean v){assertTrue(m,!v);}'
                'public static void assertEquals(long a,long b){if(a!=b)throw new AssertionError(a+" != "+b);}'
                'public static void assertEquals(Object a,Object b){if(!java.util.Objects.equals(a,b))throw new AssertionError(a+" != "+b);}}')
            (temp / 'Run.java').write_text(
                'public class Run {public static void main(String[] args)throws Exception {'
                'int n=0,failed=0;for(String name:args){Class<?> c=Class.forName(name);Object v=c.getConstructor().newInstance();'
                'for(java.lang.reflect.Method m:c.getDeclaredMethods()){if(m.isAnnotationPresent(org.junit.Test.class)){n++;'
                'try{m.invoke(v);System.out.println("PASS "+name+"."+m.getName());}'
                'catch(java.lang.reflect.InvocationTargetException e){failed++;System.out.println("FAIL "+name+"."+m.getName());'
                'e.getCause().printStackTrace(System.out);}}}}System.out.println("TOTAL="+n+" FAIL="+failed);'
                'if(failed!=0)System.exit(1);}}')
            files = [str(path) for path in temp.rglob('*.java')] + [str(path) for path in tests]
            compile_result = subprocess.run(['java', 'com.sun.tools.javac.Main', '-d', str(temp), *files],
                cwd=repo, capture_output=True, text=True)
            if compile_result.returncode:
                raise RuntimeError(compile_result.stderr)
            result = subprocess.run(['java', '-cp', str(temp), 'Run', *NAMES],
                cwd=repo, capture_output=True, text=True)
        log = (result.stdout + result.stderr).replace(str(repo), '<repo>')
        (out / 'run.txt').write_text(log)
        after = {str(path.relative_to(repo)): sha(path) for path in inputs}
        if hashes != after:
            raise RuntimeError('test or runtime source changed during review')
        receipt = {'head': git('rev-parse', 'HEAD'), 'historicalWorkflowFixtureTree': actual_tree,
            'fixturePreparation': 'temporary .github/workflows symlink to ../tests/fixtures/release-workflows, cleaned in finally',
            'runnerHash': sha(Path(__file__)), 'inputHashes': hashes, 'inputHashesAfter': after,
            'compileExit': compile_result.returncode, 'runExit': result.returncode,
            'summary': result.stdout.splitlines()[-1],
            'failed': [line[5:] for line in result.stdout.splitlines() if line.startswith('FAIL ')],
            'passed': [line[5:] for line in result.stdout.splitlines() if line.startswith('PASS ')]}
        (out / 'receipt.json').write_text(json.dumps(receipt, indent=2) + '\n')
        print(json.dumps({key: receipt[key] for key in ('summary', 'compileExit', 'runExit', 'failed')}, indent=2))
        return result.returncode
    finally:
        if made_link:
            link.unlink()
        if made_parent:
            link.parent.rmdir()

if __name__ == '__main__':
    raise SystemExit(main())
