"""Reproduce the session-level findings. Python 3, path to the original diagnostics.
Only diagnostic counters, relative timings, app versions, line and owner numbers are printed.
"""
from pathlib import Path
import collections, hashlib, json, re, sys, zipfile
pattern=re.compile(r'^(\d{4}-\d\d-\d\d \d\d:\d\d:\d\d\.\d+)  \[s=(\S+) #(\d+) elapsed_ms=(\d+)\]  \[(.*?)\]  (.*)$')
archives=sorted(Path(sys.argv[1]).rglob('Natro-diagnostics-*.zip'))
rows=collections.defaultdict(dict)
seen=set()
granted=0
for path in archives:
    sha=hashlib.sha256(path.read_bytes()).digest()
    if sha in seen:continue
    seen.add(sha)
    with zipfile.ZipFile(path) as src:
        if "manifest.json" in src.namelist():
            meta=json.loads(src.read("manifest.json"))
            granted+=int(meta.get("dump_granted") is True and meta.get("read_logs_granted") is True)
        for name in ['phone.txt','phone-startup.txt','phone-incidents.txt']:
            if name not in src.namelist():continue
            for line in src.read(name).decode(errors='replace').splitlines():
                m=pattern.match(line)
                if not m:continue
                date,session,num,t,c,msg=m.groups()
                k=int(num),int(t),date,c
                if len(rows[session].get(k,''))<len(msg): rows[session][k]=msg
print('archives',len(archives),'unique',len(seen),'sessions',len(rows),'both diagnostics grants',granted)
counts=collections.Counter()
def val(s,key,unknown='?'):
    m=re.search(r'(?:^|[, ])'+key+r'=(\w+)',s)
    return m[1] if m else unknown
# Markers for the independently observed 3.8.1 session.
targets={
    480: 'status=40, newState=0',
    481: 'READY→RETRY_DRAINING',
    517: 'RETRY_WAIT→CONNECTING',
    523: 'connect_gatt returned=wrapper',
    526: 'CONNECTING→WAIT_SYSTEM_CONNECTION',
    527: 'silent_registration_probe result=not_registered',
    532: 'scan_start mode=',
    541: 'route_timer_armed phase=WAIT_SYSTEM_CONNECTION',
    542: 'optional_presence_scan unavailable code=2',
    544: 'registration_proof=positive_client_if',
    545: 'WAIT_SYSTEM_CONNECTION→RETRY_DRAINING',
    571: 'route_timer_armed phase=RETRY_WAIT',
    575: 'route_timer_fired armedPhase=RETRY_WAIT',
    577: 'RETRY_WAIT→SCANNING',
    598: 'connect_gatt returned=wrapper',
    605: 'status=0, newState=2',
}
for lines in rows.values():
    version=next((v[1] for v in [re.search(r'\bversion=(\d+\.\d+\.\d+)\b',m) for m in lines.values()] if v),'?')
    origin=next((key[1] for key,msg in lines.items() if key[0]==480 and key[2].startswith('2026-12-11 08:0') and 'status=40, newState=0' in msg),None)
    for (num,t,date,c),s in sorted(lines.items()):
        if c=='v2-platform' and 'silent_registration_probe result=not_registered' in s:
            counts['not_registered']+=1
        if c=='ancs-decision' and 'event=silent_registration_probe' in s and 'registration_proof=positive_client_if' in s and 'action=retire' in s:
            counts['positive_retire']+=1
            if 'reassert_calls=0,' in s:
                counts['retire_without_reassert']+=1
                print(version,'#'+str(num),'retire after positive probe',*(k+'='+val(s,k) for k in ['owner','known_133_recovery_active','scheduled_reasserts','connect_calls','reassert_calls','connection_callbacks','owner_first_call_age_ms']))
        if not (origin is not None and date.startswith('2026-12-11 08:0') and 480<=num<=605 and version=='3.8.1'):continue
        if num in targets and targets[num] in s: print('history',t-origin,'ms',version,'#'+str(num),targets[num],*(k+'='+val(s,k) for k in ['owner','reassert_calls','connection_callbacks','delayMs','action'] if val(s,k)!='?'))
print('records',dict(counts))

# Compare events in the same journal segment. A result for the active attempt
# is bounded by the most recent new GATT call and its first visible callback.
groups=collections.Counter()
subs=collections.Counter()
times=[]
u=affected=0
for lines in rows.values():
    update=any(o[3]=='ancs-startup' and v.startswith('event=PACKAGE_REPLACED_RECEIVED,') for o,v in lines.items())
    u+=int(update)
    had=False
    start=None
    nums={key[0] for key in lines}
    for (n,t,d,k),s in sorted(lines.items()):
        if k=='v2-platform' and 'detail=cccd_result ' in s:
            op=val(s,'operation')
            if op in ('SUBSCRIBE_NOTIFICATION_SOURCE','SUBSCRIBE_DATA_SOURCE'):
                subs[(op,val(s,'androidStatus'))]+=1
        if not update:continue
        if k=='ancs-decision' and start is not None and 'event=silent_registration_probe' in s and 'registration_proof=positive_client_if' in s:
            positive+=1
        if k!='v2-platform':continue
        if 'detail=connect_gatt returned=' in s:
            start=n
            reassert=positive=0
        if 'detail=same_wrapper_reassert result=' in s and start is not None:
            reassert+=1
        m=re.search(r'detail=connect_gatt callback elapsedMs=(-?\d+), status=(-?\d+), newState=(\d+)',s)
        if not m:continue
        if m[2]=='133' and m[3]=='0':
            had=True
            if start is None:groups['unpaired']+=1
            else:
                dt=int(m[1])
                kind='29-31s' if 29000<=dt<=31000 else 'other'
                groups[(kind,reassert,positive)]+=1
                if kind=='29-31s':times.append(dt)
                if n-start>5000 or any(i not in nums for i in range(start,n+1)):groups['windows_with_gaps']+=1
        start=None
    affected+=int(had)
print('update sessions',u,'sessions with 133',affected)
print('window, reassertions, visible positive decisions',dict(groups))
if times:print('29-31s delays',len(times),min(times),max(times))
print('CCCD responses',dict(subs))
