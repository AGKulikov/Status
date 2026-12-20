#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Fail closed on defects, missing coverage, setup failures or catalog drift."""
from collections import Counter
from concurrent.futures import ThreadPoolExecutor
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys

HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[1]
INDEX = ROOT / "docs/geely-kx11/research-2026-09-05/interfaces"
OUT = ROOT / "build/kx11/host"
IDS = {31385:"GearLvrIndcn", 31414:"PtGearAct", 28995:"PrkgDstCtrlSts",
       29021:"SwtDispOnAndOffStsResp", 29043:"VisnImgDispModResp",
       33278:"ManagerId_cbhuddispmodsetgreq", 33937:"ManagerId_pahuddispmodsetgreq"}


def catalog():
    sys.path.insert(0, str(INDEX))
    from lookup_interfaces import search
    records, count = search(INDEX, "")
    groups = Counter(r['entry']['namespace'] for r in records)
    if count != 4440 or groups != {'ecarx.car.signal':2355, 'ecarx.car.manager':1176, 'adaptapi':909}:
        raise ValueError('Unexpected SDK inventory, review the benchmark profile')
    covered = []
    for number, label in IDS.items():
        space = 'ecarx.car.manager' if number in (33278, 33937) else 'ecarx.car.signal'
        matches = [r['entry']['entry_key'] for r in records if r['entry']['namespace'] == space
                   and str(r['entry']['id']) == str(number) and r['entry']['name'] == label]
        if len(matches) != 1:
            raise ValueError(f'Unexpected catalog mapping: {number} {label}')
        covered.extend(matches)
    sdk = ROOT / "app/libs/geely/ecarx-adaptapi.jar"
    return dict(entries=count, namespaces=dict(groups), mapped=covered,
                sdkSha256=hashlib.sha256(sdk.read_bytes()).hexdigest(),
                scope="Catalog integrity only. Most vehicle signals and commands have no behavior model.")


def validate(group, names, data, code):
    cases = data['cases']
    actual = [case['name'] for case in cases]
    if not names or len(set(names)) != len(names) or sorted(actual) != sorted(names):
        raise ValueError(f'{group}: missing, extra or duplicate tests {actual}')
    if any(type(c['ok']) is not bool or not isinstance(c['detail'],str) or not c['detail'] for c in cases):
        raise ValueError(f'{group}: invalid test result')
    if code != int(any(not c['ok'] for c in cases)):
        raise ValueError(f'{group}: status inconsistent with exit code {code}')
    if not data['production'] or not all(p.startswith(('app/src/', 'navigator-mod/src/'))
            and p.endswith('.java') and (ROOT/p).is_file() for p in data['production']):
        raise ValueError(f'{group}: missing Java source')
    return data


def run_group(pair):
    group, names = pair
    try:
        process = subprocess.run([sys.executable, '-B', HERE/group/'run.py'], cwd=ROOT,
                                 capture_output=True, text=True, timeout=180)
        data = json.loads(process.stdout)
        if process.stderr:
            print(process.stderr[-2000:],file=sys.stderr)
        if any(not c.get('ok') for c in data['cases']):
            print([c for c in data['cases'] if not c.get('ok')], file=sys.stderr)
        return group, validate(group, names, data, process.returncode)
    except Exception as exc:
        print(f'{group} harness failed: {exc}', file=sys.stderr)
        return group, dict(error=str(exc)[:600], cases=[], production=[])


def main():
    OUT.mkdir(exist_ok=True,parents=True)
    result = OUT/'report.json'
    result.unlink(missing_ok=True)
    expected = json.loads((HERE/'cases.json').read_text())
    if set(expected) != {'home','cluster','vehicle','contracts'}:
        raise ValueError('Incomplete KX11 suite')
    report = {'physical':False, 'catalog':catalog(), 'git':{}}
    if (ROOT/'.git').exists():
        for key, command in [('commit','rev-parse HEAD'),('tree','rev-parse HEAD^{tree}'),('status','status --porcelain')]:
            value = subprocess.check_output(['git',*command.split()], cwd=ROOT, text=True).strip()
            report['git'][key] = bool(value) if key == 'status' else value
    with ThreadPoolExecutor(max_workers=3) as pool:
        groups = dict(pool.map(run_group,expected.items()))
    report['groups'] = groups
    java = {p for group in groups.values() for p in group['production']}
    report['sourceSha256'] = {p:hashlib.sha256((ROOT/p).read_bytes()).hexdigest() for p in sorted(java)}
    cases = [case for g in groups.values() for case in g['cases']]
    missing = [name for name, group in groups.items() if 'error' in group]
    passed = sum(c['ok'] for c in cases)
    total = sum(map(len,expected.values()))
    report.update(expected=total, passed=passed, failed=len(cases)-passed, missingGroups=missing)
    result.write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n')
    lines = [f'### KX11 · JVM · {passed}/{total}', '',
             'ECARX and Android events are simulated. No hardware, signed APK or user data.', '',
             '| Group | Passed | Failed |', '| --- | ---: | ---: |']
    for name, group in groups.items():
        ok = sum(c['ok'] for c in group['cases'])
        lines.append(f'| {name} | {ok} | {len(group["cases"])-ok if name not in missing else "INCOMPLETE"} |')
    lines.extend(['','Catalog checked separately · 4,440 entries · 7 mapped IDs.',''])
    for case in cases:
        if not case['ok']:
            lines.append(f'- **{case["name"]}** — {case["detail"]}')
    print('\n'.join(lines))
    if os.getenv('GITHUB_STEP_SUMMARY'):
        with open(os.environ['GITHUB_STEP_SUMMARY'],'a') as out:
            print('\n'.join(lines),file=out)
    return 2 if missing else int(passed != total)


if __name__ == '__main__':
    sys.exit(main())
