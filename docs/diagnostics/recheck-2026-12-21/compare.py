# SPDX-License-Identifier: GPL-3.0-or-later
"""Compare 1–21 Dec 2026 on KX11. Use private input directories as arguments.
No extraction, no addresses, identifiers, routes, notifications or secrets in output.
"""
from collections import defaultdict
from datetime import datetime, timezone, timedelta
from hashlib import sha256
from pathlib import Path
import json
import re
import sys
import zipfile

if not __debug__ or len(sys.argv) < 2:
    raise SystemExit("python3 compare.py /private/directory ... (no -O)")
MSK = timezone(timedelta(hours=3))
sources = {}
processes = {}
events = defaultdict(set)
helper = {}
for source in map(Path, sys.argv[1:]):
    for path in sorted(source.rglob("Natro-*")):
        if path.match("Natro-ANCS-2026-12-*.log"):
            helper[sha256(path.read_bytes()).hexdigest()] = path
            continue
        if not path.match("Natro-diagnostics*.zip"):
            continue
        digest = sha256(path.read_bytes()).hexdigest()
        if digest in sources:
            continue
        with zipfile.ZipFile(path) as z:
            if 'manifest.json' not in z.namelist():
                continue
            m = json.loads(z.read('manifest.json'))
            wall = datetime.fromtimestamp(m['wall_ms']/1000, MSK)
            date = wall.strftime('%Y-%m-%d')
            if not '2026-12-01' <= date <= '2026-12-21':
                continue
            assert z.testzip() is None

            def lines(name):
                meta = next(c for c in m['channels'] if c['name'] == name)
                data = z.read(name)
                assert sha256(data).hexdigest() == meta['sha256']
                return data.decode().splitlines()

            phone, journal = lines('phone.txt'), lines('journal.log')
            version = m['version']
            sources[digest] = (wall, version)
            # The two journals initialise independently in the same Android process.
            session = m['session']
            pid, t = session.split('-')
            t = int(t, 16)
            ps = re.search(r'\[s=(\w+-\w+) ', phone[-1])[1]
            pid2, t2 = ps.split('-')
            assert pid == pid2 and abs(t - int(t2, 16)) < 1200
            log = [s for s in phone if f'[s={ps} ' in s]
            for row in log:
                if "новый процесс Natro;" in row and "version=" in row:
                    assert re.search(r'version=([\d.]+);', row)[1] == version
            modes = [int(re.search(r'\bmode=(\d+)', row)[1]) for row in journal
                     if f'\tcausal\tsession={session},' in row and 'component=dim-health, stage=sdk_value' in row]
            assert modes and set(modes) <= {1, 3}
            ready = any('→READY, recovery=READY' in row for row in log)
            # Only the latest snapshot per process. Confirm overlapping captures have
            # the same day and version. No extrapolation over rotated-out events.
            if session in processes:
                prev = processes[session]
                assert prev[0][:10] == date and prev[1] == version
            if session not in processes or processes[session][0] <= wall.isoformat():
                processes[session] = (wall.isoformat(), version, t, modes[-1], ready)
            # Independent event-level sample. Count each full record just once across
            # overlapping buffers. The date below is the event date, not the APK version.
            for s in phone:
                if s.startswith(date):
                    events[date].add(s)

assert len(sources) == 46 and len(processes) == 42
for h, (wall, version) in sorted(sources.items(), key=lambda p: p[1]):
    print('ZIP', wall.strftime('%Y-%m-%d %H:%M:%S'), version, h)
for digest, path in sorted(helper.items()):
    data = path.read_text().splitlines()
    print('iPhone', data[-1][:10], data[0].split('Helper ')[1], digest)
    if digest.startswith('ee6bbe74aad183'):
        assert 'подтвердил публикацию F201' in data[907]
        assert 'реклама F201 подтверждена' in data[911]
        assert 'принят routine HELLO' in data[967]
        assert 'CONTROL подписка активна' in data[969]

print('group start n last_DIM3 observed_READY')
for name, prior in [('through_392', True), ('after_392', False)]:
    for label, early in [('early', True), ('later', False)]:
        subset = [x for x in processes.values()
                  if (tuple(map(int, x[1].split('.'))) <= (3, 9, 2)) == prior
                  and (x[2] < 30000) == early]
        print(name, label, len(subset), sum(x[3] == 3 for x in subset), sum(x[4] for x in subset))

print("day ANCS_without_Helper full_both cache_refresh_accepted verification_failed READY")
for day in [6, 14, 17, 18, 19, 20, 21]:
    rows = events[f'2026-12-{day:02d}']
    if day == 17:
        rows = {s for s in rows if s[11:19] >= '18:55:00'}
    print(day, *(sum(word in s for s in rows) for word in (
        'service_inventory status=0, helperComplete=false, ancsComplete=true',
        'service_inventory status=0, helperComplete=true, ancsComplete=true',
        'gatt_cache_refresh guarded=true, outcome=accepted',
        'phase=VERIFYING_PEER→FAILED', '→READY, recovery=READY')))
