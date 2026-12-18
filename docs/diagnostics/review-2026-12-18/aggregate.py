# SPDX-License-Identifier: GPL-3.0-or-later
"""Offline counters for December's KX11 review. No raw log or phone identity output."""
import hashlib
import json
import re
import sys
import zipfile
from collections import Counter, defaultdict
from datetime import datetime, timedelta, timezone
from pathlib import Path

MOSCOW = timezone(timedelta(hours=3))
def wall(ts):
    return datetime.fromtimestamp(int(ts) / 1000, MOSCOW).strftime('%Y-%m-%d %H:%M:%S.%f')[:-3]


def field(m, key):
    match = re.search(r'\b' + key + r'=([^,; ]+)', m)
    return match[1] if match else '?'


def digest(data):
    return hashlib.sha256(data).hexdigest()


def read(folders):
    exports = {}
    seen = set()
    phone = {}
    panel = defaultdict(list)
    callbacks_by_pid = defaultdict(list)
    music = {}
    counts = Counter()
    readbacks = Counter()
    corrections, lost, errors = [], Counter(), Counter()
    files = [f for p in folders for f in p.rglob('Natro-diagnostics*.zip')]
    for path in sorted(files):
        archive = digest(path.read_bytes())
        if archive in exports:
            continue
        with zipfile.ZipFile(path) as z:
            assert z.testzip() is None
            manifest = json.loads(z.read('manifest.json'))
            exports[archive] = manifest['version']
            for ch in manifest['channels']:
                if ch.get('sha256'):
                    assert digest(z.read(ch['name'])) == ch['sha256']
                    counts['checked_files'] += 1
            for name in z.namelist():
                for line in z.read(name).splitlines():
                    if name in ('phone.txt','phone-startup.txt','phone-incidents.txt'):
                        row = re.match(r'^(2026-.{18})\s+\[s=(\S+) #(\d+) elapsed_ms=(\d+)\]\s+\[([^]]+)\]\s+(.*)',line.decode('utf-8','replace'))
                        if row:
                            phone.setdefault(row.groups()[:5],row[6])
                        continue
                    if name not in ('journal.log','panel.log','operations.log','crash.log','anr.log','incidents.log'):
                        continue
                    key = digest(line)
                    if key in seen:
                        continue
                    seen.add(key)
                    parts = line.decode('utf-8','replace').split('\t',4)
                    if len(parts)!=5 or not parts[0].isdigit() or len(parts[0])!=13:
                        continue
                    ts, up, level, category, m = parts
                    session = field(m,'session')
                    if name in ('crash.log','anr.log'):
                        errors[name,wall(ts)[:10]] += 1
                    if int(ts) < 1795640400000:  # 26 Nov 2026 Moscow
                        continue
                    if category in ('dim-subscription','instrument-panel') or (
                        category=='causal' and 'component=white-bar' in m
                    ):
                        panel[session].append((int(ts),int(up),m))
                        if 'stage=readback_' in m and wall(ts)>='2026-11-28':
                            readbacks[field(m,'selected_mode'),field(m,'readback')] += 1
                    if category=='music-bootstrap':
                        k = (session,field(m,'request_no'),field(m,'attempt'))
                        music.setdefault(k,[]).append((int(ts), m))
                    if category=='ancs-lifecycle' and 'event=connection_callback,' in m and wall(ts)>='2026-12-06':
                        key = (wall(ts)[:10],session.split('-')[0])
                        callbacks_by_pid[key].append((int(up),field(m,'status')))
                        if field(m,'status')=='133':
                            counts['133'] += 1
                            if 'exact_wrapper=true' in m and 'callback_predates_attempt=false' in m:
                                counts['133_current'] += 1
                    if category=='navigation-runtime' and 'maneuver-progress decision=' in m and wall(ts)>='2026-12-12':
                        if 'decision=reselected' in m:
                            corrections.append((wall(ts),field(m,'raw_m'),field(m,'selected_m')))
                        if 'decision=status_gap_rejected' in m:
                            lost[field(m,'reason')]+=1
    print('archives, distinct, versions',len(files),len(exports),len(set(exports.values())))
    print('sorted SHA256 list digest',digest(('\n'.join(sorted(exports))+'\n').encode()))
    print('matching channels and 133 records',dict(counts))
    for name in ('crash.log','anr.log'):
        print('last date with recorded event',name,max(d for f,d in errors if f==name))
    print('navigation input/output',sorted(corrections),'rejections',dict(lost))
    print('mode and readback',dict(readbacks))
    for events in sorted(panel.values(),key=lambda x:min(x)[0]):
        callbacks = [(field(m,'value'),int(field(m,'received_uptime_ms'))) for ts,up,m in sorted(events)
                     if 'callback=onDoInteractionAction' in m and 'received_uptime_ms=' in m]
        grants = [up for act,up in callbacks if act=='35']
        if not grants:
            continue
        revokes = [up for act,up in callbacks if act=='33' and up>grants[0]]
        mode = Counter(field(m,'selected_mode') for ts,up,m in events if 'stage=mode_resolved' in m)
        deferred = sum('automatic_deferred' in m and 'withdrawn=true' in m for ts,up,m in events)
        print(wall(min(events)[0]),'35 ms',grants[0],'to 33 ms',
              revokes[0]-grants[0] if revokes else None,'deferred',deferred,'mode',dict(mode))
    p = Counter()
    for events in music.values():
        prev=None
        for ts,m in sorted(events):
            if prev and 'stage=play_SESSION_COMMAND' in m and 0<=ts-prev[0]<=1000:
                p[field(prev[1],'wifi_connected')]+=1
            prev=(ts,m) if 'stage=before_play' in m else None
    print('before_play to PLAY with Wi-Fi state',dict(p))
    missing, changed, ready = 0, [], defaultdict(list)
    installs, replies, delivery = {}, defaultdict(list), defaultdict(list)
    for (t,sid,num,ms,comp),m in sorted(phone.items()):
        if t>='2026-12-06':
            if comp=='ancs-startup' and field(m,'event')=='PACKAGE_REPLACED_RECEIVED':
                installs[sid] = (t[:10],int(ms))
            if 'detail=connect_gatt callback ' in m and field(m,'status')!='?':
                replies[sid].append((int(ms),field(m,'status')))
            if comp=='ancs-startup' and field(m,'event')=='DELIVERY_READY':
                delivery[sid].append(int(ms))
        if comp=='ancs-callback-in' and 'event=WRITE,' in m and 'status=242,' in m:
            changed.append((sid,int(ms)))
        if comp=='v2-route' and 'этап=ANCS готов' in m:
            ready[sid].append(int(ms))
        if '2026-12-17 18:55:13'<=t<'2026-12-17 19:22:11' and 'helper_service_count=0' in m:
            missing+=1
    first, recovered = Counter(), 0
    for session, (day, start) in installs.items():
        events = [x for x in replies[session] if x[0] >= start]
        if not events:
            # The phone ring has rotated. Use a same-day PID with matching elapsed time.
            upper = max(int(row[3]) for row in phone if row[1]==session)
            events = [x for x in callbacks_by_pid[day,session.split('-')[0]] if start<=x[0]<=upper+600000]
        if events:
            moment, status = min(events)
            first[status]+=1
            recovered += int(status=='133' and any(q>moment for q in delivery[session]))
    print('replacement processes, first retained callback, 133 then ready',len(installs),dict(first),recovered)
    soon=sum(any(0 < q-t <= 120000 for q in ready[sid]) for sid,t in changed)
    print('17 Dec absent service',missing,'242 total, READY in same session within 120s',len(changed),soon)


if __name__=='__main__':
    if len(sys.argv)<2 or not __debug__:
        raise SystemExit('python -B aggregate.py DIR [DIR ...] with assertions enabled')
    read([Path(p) for p in sys.argv[1:]])
