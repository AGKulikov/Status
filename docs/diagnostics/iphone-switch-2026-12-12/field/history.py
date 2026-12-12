"""Audit a local collection of Natro logs. Emit counts, dates and allowlisted phases only.
Usage: python3 -B history.py /path/to/diagnostics > history.json
Files are read in memory, never extracted. Do not mix in unrelated archives.
"""
import collections
import datetime as dt
import gzip
import io
import json
from pathlib import Path
import re
import sys
import zipfile

root = Path(sys.argv[1])
start = '2026-10-26'
end = '2026-11-06'
before = '2026-10-25'
after = '2026-11-07'
text_ext = {'.log', '.txt', '.tsv', '.csv', '.json', '.jsonl', '.ndjson'}
archives = {'.zip', '.gz'}
event = re.compile(rb'\[le-enrollment\]\s+phase=([A-Z_]+), error=([A-Z_]+)')
date_line = re.compile(rb'(?m)^\[?(2026-\d\d-\d\d)[ T]\d\d:\d\d:\d\d')
other_formats = re.compile(rb'(?:2026[-./](?:10[-./](?:2[6-9]|3[01])|11[-./]0[1-6])|(?:(?:2[6-9]|3[01])[-./]10|0[1-6][-./]11)[-./]2026)[ T]\d\d:\d\d:\d\d')
phases = set("""SCANNING WAITING_FOR_GATT_OWNER CONNECTING NEGOTIATING_MTU DISCOVERING
    SENDING_HELLO READING_RESPONSE WAITING_FOR_SAS_CONFIRMATION SENDING_CONFIRM
    WAITING_FOR_HELPER_SAS_CONFIRMATION READING_ENCRYPTED_H WAITING_FOR_BOND STAGING_FINAL_COMMIT
    SENDING_FINAL_COMMIT READING_FINAL_ACK SENDING_PENDING_ROUTINE_HELLO READING_PENDING_ROUTINE_PROOF
    SENDING_PENDING_ROUTINE_CONFIRM READING_PENDING_ROUTINE_ACK READING_PENDING_ROUTINE_H
    FAILED CANCELLED SUCCEEDED""".split())
stats = collections.Counter()
dates = collections.Counter()
signals = collections.Counter()
records = set()
delays = set()
adjacent = {before: collections.Counter(), after: collections.Counter()}
limit = 320 * 1024 * 1024
budget = 6 * 1024 * 1024 * 1024

def scan(name, blob):
    stats['read_text_members'] += 1
    marker = b'[le-enrollment]'
    isphone = (name.lower() in ('phone.txt', 'phone-incidents.txt', 'phone-startup.txt')
               or 'iphone' in name.lower() or 'ancs' in name.lower()
               or b'[classic-ancs]' in blob or marker in blob or b'Natro ANCS Helper' in blob)
    if isphone:
        stats['phone_channel_members'] += 1
        counts = collections.Counter(d.decode('ascii') for d in date_line.findall(blob))
        dates.update(counts)
        for day in adjacent:
            if day not in counts:
                continue
            for line in blob.splitlines():
                if not line.startswith(day.encode('ascii')):
                    continue
                if b'exact_saved_identity=true' in line:
                    adjacent[day]['exact_saved_identity_indications_unmerged'] += 1
                if '→READY,'.encode('utf-8') in line:
                    adjacent[day]['ready_entry_rows_unmerged'] += 1
    # Look beyond phone channels for ISO or day-first timestamps during the gap.
    offset = 0
    while True:
        mark = blob.find(b'2026', offset)
        if mark == -1:
            break
        if other_formats.search(blob, max(0, mark - 6), mark + 19):
            stats['window_text_members_with_matching_timestamp'] += 1
            break
        offset = mark + 4
    if marker not in blob:
        return
    stats['members_with_explicit_events'] += 1
    if re.search(rb'(?i)\b(?:HA\d{4}|[123]\.\d\.\d|Helper v?\d+|versionName|versionCode)\b', blob):
        stats['members_with_explicit_events_and_version_hint'] += 1
    stats['raw_event_markers'] += blob.count(marker)
    success = None
    for line in blob.splitlines():
        if marker not in line:
            if (success and date_line.match(line) and b'[v2-switch]' in line and
                    b'phase=ACTIVE' in line and b'failure=NONE, detail=ready' in line):
                active = dt.datetime.strptime(line[:23].decode('ascii'), '%Y-%m-%d %H:%M:%S.%f')
                if success < active < success + dt.timedelta(seconds=60):
                    delays.add((success, round((active - success).total_seconds() * 1000)))
                success = None
            continue
        m = event.search(line)
        if not m or not date_line.match(line):
            continue
        stamp = dt.datetime.strptime(line[:23].decode('ascii'), '%Y-%m-%d %H:%M:%S.%f')
        phase, error = (v.decode('ascii') for v in m.groups())
        if phase not in phases:
            phase = 'OTHER'
        if error not in ('NONE', 'TIMEOUT'):
            error = 'OTHER'
        records.add((stamp, phase, error, b'encrypted H verified' in line))
        success = stamp if phase == 'SUCCEEDED' else None

def visit(name, data, depth):
    global budget
    if depth > 4 or len(data) > limit:
        raise ValueError('input too large or deeply nested')
    budget -= len(data)
    if budget < 0:
        raise ValueError('scan budget exceeded')
    ext = Path(name).suffix.lower()
    if ext == '.zip':
        stats['nested_zips' if depth else 'top_zips'] += 1
        with zipfile.ZipFile(io.BytesIO(data)) as z:
            for info in z.infolist():
                leaf = Path(info.filename)
                if info.is_dir() or '__MACOSX' in leaf.parts or leaf.name.startswith('._'):
                    continue
                if leaf.suffix.lower() not in text_ext | archives:
                    continue
                if info.file_size > limit:
                    raise ValueError('large member')
                visit(leaf.name, z.read(info), depth + 1)
    elif ext == '.gz':
        stats['gzip_members'] += 1
        with gzip.GzipFile(fileobj=io.BytesIO(data)) as z:
            payload = z.read(limit + 1)
        visit(Path(name).stem + '.txt', payload, depth + 1)
    else:
        if not depth:
            stats['top_raw'] += 1
        scan(name, data)

for path in sorted(root.rglob('*')):
    if not path.is_file() or path.suffix.lower() not in text_ext | archives:
        continue
    if not re.match(r'^(Natro|status[ -]widget)', path.name, re.I):
        continue
    if path.stat().st_size > limit:
        raise ValueError('large file')
    visit(path.name, path.read_bytes(), 0)
timeline = []
for stamp, phase, error, confirmed in sorted(records):
    day = str(stamp.date())
    signals[phase] += 1
    if phase == 'WAITING_FOR_BOND' and confirmed:
        signals['waiting_with_verified_H'] += 1
    if not timeline or (timeline[-1]['day'],timeline[-1]['phase'],timeline[-1]['result']) != (day,phase,error):
        timeline.append({'day':day, 'phase':phase,'result':error,'observations':0,
                         'first':str(stamp.time())[:12]})
    timeline[-1]['last'] = str(stamp.time())[:12]
    timeline[-1]['observations'] += 1
report = {
    'input':stats,
    'members_with_explicit_events_and_version_hint':stats['members_with_explicit_events_and_version_hint'],
    'window':{'from':start, 'through':end,
              'phone_timestamp_rows':sum(n for d,n in dates.items() if start <= d <= end),
              'all_text_members_with_matching_timestamp':stats['window_text_members_with_matching_timestamp'],
              'nearest_earlier':max((d for d in dates if d < start),default=None),
              'nearest_later':min((d for d in dates if d > end),default=None)},
    'adjacent_dates':adjacent,
    'unique_time_phase_result_rows':len(records),
    'phase_counts':signals,
    'trace_groups':timeline,
    'first_active_after_success_ms':[ms for _, ms in sorted(delays)],
}
print(json.dumps(report,indent=2,sort_keys=True))
