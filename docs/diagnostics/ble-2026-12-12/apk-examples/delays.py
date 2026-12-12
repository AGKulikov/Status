"""Reproduce the observed callback times after APK updates, even after the first success.
This does not simulate callback times if the app were to close a GATT client earlier.
"""
import contextlib
import csv
from pathlib import Path
import sys
from collections import Counter

root = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(root / "compare1000"))
from field import CALLBACK, is_update, load, summarize, version


def observed(session):
    # Reuse the epoch, listener, ordering and timebase checks from the paired study.
    control = summarize(session)
    start = next(t for _, t, _, k, m in session if k == 'ancs-startup'
                 and m.startswith('event=PACKAGE_REPLACED_RECEIVED,'))
    n = 0
    waiting = False
    for _, t, _, kind, msg in session:
        if t < start or kind != 'v2-platform':
            continue
        if 'detail=connect_gatt returned=wrapper, autoConnect=false' in msg:
            n += 1
            waiting = True
            reassertions = 0
        if waiting and 'detail=same_wrapper_reassert result=' in msg:
            reassertions += 1
        match = CALLBACK.search(msg)
        if waiting and match:
            ms, status, state = map(int, match.groups())
            if n == 1:
                assert (status, ms) == control[2:4]
            yield version(session), n, status, state, ms, reassertions
            waiting = False
    if waiting:
        yield version(session), n, 'NA', 'NA', 'NA', reassertions


if __name__ == '__main__':
    with contextlib.redirect_stdout(sys.stderr):
        updates = [s for s in load(sys.argv[1]) if is_update(s)]
    assert len(updates) == len(set(map(version, updates))) == 13
    rows = sorted(row for s in updates for row in observed(s))
    writer = csv.writer(sys.stdout, delimiter='\t', lineterminator='\n')
    writer.writerow(['version', 'request', 'status', 'state', 'elapsed_ms', 'reassertions_seen'])
    writer.writerows(rows)
    print(Counter(r[2] for r in rows), file=sys.stderr)
    for cut in (8000, 10000, 15000, 30000):
        print('after', cut, Counter(r[2] for r in rows if r[4] != 'NA' and r[4] > cut),
              file=sys.stderr)
