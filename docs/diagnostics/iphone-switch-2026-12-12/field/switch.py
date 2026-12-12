"""Reconstruct selected-device changes without exporting any phone or log identifiers.
Usage: python3 -B switch.py /path/to/diagnostics > switch.json
"""
import collections,datetime as dt,json,re,sys,zipfile
from pathlib import Path
ROW=re.compile(r'^(2026-\d\d-\d\d \d\d:\d\d:\d\d\.\d+)  \[s=(\S+) #(\d+) elapsed_ms=\d+\]  \[(.*?)\]  (.*)$')
OWNER=re.compile(r'iPhone=••:••:••:••:([\dA-F]{2}:[\dA-F]{2})\b',re.I)
CB=re.compile(r'connect_gatt callback elapsedMs=(-?\d+), status=133, newState=0')
DAILY=['2026-10-25','2026-11-07','2026-11-12']
rows={}
for p in sorted(Path(sys.argv[1]).rglob('Natro-diagnostics-*.zip')):
    with zipfile.ZipFile(p) as z:
        for name in z.namelist():
            if Path(name).name not in ('phone.txt','phone-startup.txt','phone-incidents.txt'):continue
            for line in z.read(name).decode(errors='replace').splitlines():
                m=ROW.match(line)
                if not m:continue
                t,s,n,chan,detail=m.groups()
                k=(t,s,int(n),chan)
                if k not in rows or len(rows[k])<len(detail):rows[k]=detail
seq=sorted((t,s,n,c,v) for (t,s,n,c),v in rows.items())
aliases={};changes=[];owners={};days=collections.defaultdict(list)
for r in seq:
    t,s,n,c,v=r;days[t[:10]].append(r)
    if c!='controller' or 'применение настроек' not in v:continue
    match=OWNER.search(v)
    if not match:continue
    a=aliases.setdefault(match[1].upper(),'phone_'+str(len(aliases)+1))
    owners[(t,s,n)]=a
    if not changes or changes[-1]['alias']!=a:changes.append(dict(alias=a,first=t,reports=0))
    changes[-1].update(last=t,reports=changes[-1]['reports']+1)

def metrics(sub):
    def count(s,c):return sum(c==chan and s in v for t,_,n,chan,v in sub)
    return dict(selected=sorted({owners[t,s,n] for t,s,n,c,v in sub if (t,s,n) in owners}),
        reports_with_active_record=count('enrolled_le exact_record=true, pending_recovery=false','v2-platform'),
        pending=count('enrolled_le exact_record=true, pending_recovery=true','v2-platform'),
        setup_rows=count('','le-enrollment'),
        callbacks_133=sum(c=='v2-platform' and bool(CB.search(v)) for t,s,n,c,v in sub),
        inventory_helper_missing_ancs_present=count('service_inventory status=0, helperComplete=false, ancsComplete=true','v2-platform'),
        incomplete_retries=sum(c=='route-a-step' and '→RETRY_DRAINING,' in v and 'incomplete Helper' in v for t,s,n,c,v in sub),
        ready_entries=count('→READY,','route-a-step'),
        presented=count('notification presented','ancs-delivery'))
nov=days['2026-11-07']
target=next(s for t,s,n,c,v in nov if t=='2026-11-07 08:47:59.919' and c=='session' and 'version=3.4.1;' in v)
sub=[r for r in nov if r[1]==target]
nums=[r[2] for r in sub]
events=collections.defaultdict(list)
markers={
 'selected':('controller','применение настроек'),
 'saved_active':('v2-platform','enrolled_le exact_record=true, pending_recovery=false'),
 'matching_ad':('v2-platform','enrolled_recovery_scan exact_saved_identity=true'),
 'refresh_accepted':('v2-platform','gatt_cache_refresh guarded=true, outcome=accepted'),
 'verification_timer_5s':('v2-platform','route_timer_armed phase=VERIFYING_PEER, delayMs=5000'),
 'verification_retry':('route-a-step','phase=VERIFYING_PEER→RETRY_DRAINING'),
 'id_accepted_log':('v2-identity','Helper installation identity accepted'),
 'generic_rejection':('v2-error','peer identity/role/protocol proof rejected'),
 'verify_accepted':('route-a-step','phase=VERIFYING_PEER→SUBSCRIBING_ROUTE_CONTROL'),
 'search_timeout':('v2-error','recovery scan timed out'),
 'discover':('route-a-step','→DISCOVERING,'),
 'ready':('route-a-step','→READY,'),
 'presented':('ancs-delivery','notification presented'),
}
for t,s,n,c,v in sub:
    for label,(ch,mark) in markers.items():
        if c==ch and mark in v:events[label].append(t[11:])
    hit=CB.search(v)
    if c=='v2-platform' and hit:events['callback_133'].append(dict(at=t[11:],elapsed_ms=int(hit[1])))
def ms(a,b):
    return int(round((dt.datetime.fromisoformat('2026-11-07 '+b)-dt.datetime.fromisoformat('2026-11-07 '+a)).total_seconds()*1000))
result=dict(selected_by_masked_suffix=changes,by_day={d:metrics(days[d]) for d in DAILY},
    nov7_first_fragment=dict(presented_before_084752=sum(t[11:]<'08:47:52' and c=='ancs-delivery' and 'notification presented' in v for t,s,n,c,v in nov),
        selected_report_in_fragment=any((t,s,n) in owners for t,s,n,c,v in nov if t[11:]<'08:47:52')),
    nov7_process=dict(version='3.4.1',from_time=sub[0][0],through=sub[-1][0],rows=len(sub),
        consecutive_numbers=sorted(nums)==list(range(1,max(nums)+1)),metrics=metrics(sub),events=events,
        start_to_ready_ms=ms(sub[0][0][11:],events['ready'][0]),
        first_saved_to_ready_ms=ms(events['saved_active'][0],events['ready'][0]),
        retry_to_id_log_ms=ms(events['verification_retry'][0],events['id_accepted_log'][0])))
assert len(changes)==2 and result['nov7_process']['consecutive_numbers']
assert len(events['callback_133'])==5 and len(events['ready'])==1 and not result['nov7_process']['metrics']['setup_rows']
print(json.dumps(result,sort_keys=True,indent=2))
