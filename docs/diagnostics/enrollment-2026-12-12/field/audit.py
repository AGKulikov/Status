"""Aggregates only, no source messages. Usage: python3 -B audit.py DIAGNOSTICS_ROOT"""
import hashlib, re, sys, json
from pathlib import Path
from collections import Counter
# Phone log parser. Scalar outputs and known phases only.
import zipfile
from collections import defaultdict
PHONE = re.compile(r'^(\d{4}-\d\d-\d\d \d\d:\d\d:\d\d\.\d+)  \[s=(\S+) #(\d+) elapsed_ms=(\d+)\]  \[(.*?)\]  (.*)$')
CALLBACK = re.compile(r'detail=connect_gatt callback elapsedMs=(-?\d+), status=(-?\d+), newState=(\d+)')
def read_bundles(root):
    catalog, counts, rows = set(), Counter({'explicit_raw_mentions_including_duplicates':0}), defaultdict(dict)
    files = sorted(root.rglob('Natro-diagnostics-*.zip'))
    for path in files:
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        if digest in catalog:
            continue
        catalog.add(digest)
        with zipfile.ZipFile(path) as z:
            for name in z.namelist():
                if name not in {'phone.txt', 'phone-startup.txt', 'phone-incidents.txt'}:
                    continue
                counts['phone_files']+=1
                for line in z.read(name).decode(errors='replace').splitlines():
                    if '[le-enrollment]' in line or 'explicit_le_enrollment' in line:
                        counts['explicit_raw_mentions_including_duplicates']+=1
                    m = PHONE.match(line)
                    if not m and line.strip():
                        counts['unparsed_nonempty_lines_including_duplicates']+=1
                    if not m:
                        continue
                    stamp, session, num, t, component, message = m.groups()
                    # Repeated snapshots may truncate the same line at different lengths.
                    k = int(num), int(t), stamp, component
                    if k not in rows[session] or len(rows[session][k]) < len(message):
                        rows[session][k] = message
    return files, catalog, counts, rows


PHASES="IDLE WAITING_FOR_GATT_OWNER SCANNING CONNECTING NEGOTIATING_MTU DISCOVERING SENDING_HELLO READING_RESPONSE WAITING_FOR_SAS_CONFIRMATION SENDING_CONFIRM WAITING_FOR_HELPER_SAS_CONFIRMATION READING_ENCRYPTED_H WAITING_FOR_BOND STAGING_FINAL_COMMIT SENDING_FINAL_COMMIT READING_FINAL_ACK SENDING_PENDING_ROUTINE_HELLO READING_PENDING_ROUTINE_PROOF SENDING_PENDING_ROUTINE_CONFIRM READING_PENDING_ROUTINE_ACK READING_PENDING_ROUTINE_H SUCCEEDED FAILED CANCELLED".split()
ERRORS="NONE PREREQUISITE TIMEOUT SCAN_FAILED NO_CANDIDATE MULTIPLE_CANDIDATES GATT MTU_UNAVAILABLE PROTOCOL SAS_REJECTED HFP_LOST BOND_FAILED HELPER_ID_CONFLICT PERSISTENCE".split()
marks='explicit exact active pending missing_record forced_reenrollment route_using_saved_record entered_verification proof_accepted ready ready_with_saved peer_retry peer_hello_failure peer_hello_generic_gatt peer_hello_other peer_proof_rejected peer_att_failure peer_link_lost peer_deadline peer_unspecified discovery_retries discovery_incomplete_graph discovery_mtu_failure c4_report c4_key_rejection c4_ack_rejection callbacks_133'.split()
def classify(channel,msg):
    if channel=='le-enrollment':
        yield 'explicit'
        m=re.search(r'phase=([A-Z_]+), error=([A-Z_]+)',msg)
        if m and m[1] in PHASES and m[2] in ERRORS:
            yield 'explicit_stage_'+m[1]+'.'+m[2]
        else:
            yield 'explicit_other'
    if channel=='v2-platform':
        if 'enrolled_le exact_record=true' in msg:
            yield 'exact'
            if 'pending_recovery=true' in msg:yield 'pending'
            if 'pending_recovery=false' in msg:yield 'active'
        cb=CALLBACK.search(msg)
        if cb and int(cb[2])==133:yield 'callbacks_133'
    if 'no exact device-local LE enrollment record' in msg:yield 'missing_record'
    if 'explicit enrollment required' in msg or 'explicit re-enroll required' in msg:yield 'forced_reenrollment'
    if 'routine C4' in msg:yield 'c4_report'
    if 'routine C4 Helper key/identity proof rejected' in msg:yield 'c4_key_rejection'
    if 'routine C4 Helper ACK rejected' in msg:yield 'c4_ack_rejection'
    if channel!='route-a-step':return
    enrolled='acquisition=ENROLLED_LE_IDENTITY' in msg
    if enrolled:yield 'route_using_saved_record'
    if '→READY,' in msg:
        yield 'ready'
        if enrolled:yield 'ready_with_saved'
    if '→VERIFYING_PEER,' in msg:yield 'entered_verification'
    if 'phase=VERIFYING_PEER→SUBSCRIBING_ROUTE_CONTROL,' in msg:yield 'proof_accepted'
    if 'phase=VERIFYING_PEER→RETRY_DRAINING,' in msg:
        yield 'peer_retry'
        if 'routine C4 hello write failed' in msg:
            yield 'peer_hello_failure'
            if re.search(r'routine C4 hello write failed: status=133\b',msg):yield 'peer_hello_generic_gatt'
            else:yield 'peer_hello_other'
        elif 'peer identity/role/protocol proof rejected' in msg:yield 'peer_proof_rejected'
        elif 'transient GATT failure during' in msg:yield 'peer_att_failure'
        elif 'link lost:' in msg:yield 'peer_link_lost'
        elif 'deadline' in msg or 'timeout' in msg:yield 'peer_deadline'
        else:yield 'peer_unspecified'
    if 'phase=DISCOVERING→RETRY_DRAINING,' in msg:
        yield 'discovery_retries'
        if 'incomplete Helper-v2 service graph' in msg:yield 'discovery_incomplete_graph'
        if 'routine C4 MTU negotiation failed' in msg:yield 'discovery_mtu_failure'
def replacement(e):
    return e[0][3]=='ancs-startup' and e[1].startswith('event=PACKAGE_REPLACED_RECEIVED,')
def link_counts(seq,tally):
    # Hold correlation keys in memory during the read, emit only closed counters.
    route=None; pending={}; prev_num=None; gaps=0
    for (num,elapsed,wall,chan),msg in seq:
        if prev_num is not None and num>prev_num+1:gaps+=1
        prev_num=num
        if chan=='v2-platform':
            cb=CALLBACK.search(msg)
            if cb and int(cb[2])==133:
                if route in {'CONNECTING','WAIT_SYSTEM_CONNECTION','WAIT_REASSERT'}:tally['last_seen_connect_phase']+=1
                elif route is None:tally['unknown_phase']+=1
                else:tally['other_phase_'+(route if route in {'DISCOVERING','VERIFYING_PEER','SUBSCRIBING_NOTIFICATION_SOURCE','SUBSCRIBING_DATA_SOURCE','READY','RETRY_WAIT','STOPPING','FAILED','RETRY_DRAINING','WAIT_ENROLLED_PRESENCE','SCANNING','WAIT_RADIO','WAIT_HELPER_REDISCOVERY','WAIT_SERVICE_CHANGED_RETRY'} else 'other')]+=1
            continue
        if chan!='route-a-step':continue
        m=re.search(r'epoch=([^,]+), acquisition=ENROLLED_LE_IDENTITY, phase=([A-Za-z_]+)→([A-Za-z_]+), .*?owner=(\d+),',msg)
        if not m:continue
        _,old,route,owner=m.groups()
        k=m[1],owner
        if route=='VERIFYING_PEER':
            pending[k]=(gaps,1)
        elif old=='VERIFYING_PEER' and route=='SUBSCRIBING_ROUTE_CONTROL':
            if k in pending and pending[k][1]==1:pending[k]=(pending[k][0],2)
        elif route=='SUBSCRIBING_NOTIFICATION_SOURCE' and k in pending and pending[k][1]==2:
            pending[k]=(pending[k][0],3)
        elif route=='SUBSCRIBING_DATA_SOURCE' and k in pending and pending[k][1]==3:
            pending[k]=(pending[k][0],4)
        elif route=='READY':
            if k in pending and pending[k][1]==4:
                tally['same_owner_verified_both_subscriptions_ready']+=1
                if gaps==pending[k][0]:tally['same_owner_verified_both_subscriptions_ready_no_gaps']+=1
            pending.pop(k,None)
        elif route in {'STOPPING','RETRY_DRAINING','FAILED','STOPPED','WAIT_RADIO'}:
            pending.pop(k,None)

def group(rows,subset):
    nc=Counter({k:0 for k in marks})
    ns=Counter(nc)
    sums=Counter()
    for events in rows.values():
        seq=sorted(events.items())
        marker=next((i for i,e in enumerate(seq) if replacement(e)),None)
        if seq[0][0][0]>1 and (subset=='all' or marker is not None):sums['head_incomplete']+=1
        if subset!='all':
            if marker is None:continue
            if subset=='after':seq=seq[marker:]
        sums['sessions']+=1
        if marker is not None:sums['sessions_with_replacement']+=1
        link_counts(seq,sums)
        if any(b[0][0]-a[0][0]>1 for a,b in zip(seq,seq[1:])):sums['numbering_gaps']+=1
        entries=[set(classify(key[3],msg)) for key,msg in seq]
        c=Counter(k for item in entries for k in item)
        nc.update(c)
        ns.update(c.keys())
        for prior in ['explicit','peer_hello_failure','peer_retry','callbacks_133','active','proof_accepted','discovery_mtu_failure']:
            if c[prior] and c['ready']:
                first=next(i for i,item in enumerate(entries) if prior in item)
                if any('ready' in item for item in entries[first+1:]):
                    sums['ready_later_than_'+prior]+=1
    return {'coverage':sums,'sessions_including_event':ns,'event_rows':nc}
files,catalog,counts,rows=read_bundles(Path(sys.argv[1]))
s={'archives':len(files),'distinct_archives':len(catalog),'input':counts,'all':group(rows,'all'),'replacement_session':group(rows,'replacement'),'after_observed_replacement':group(rows,'after')}
for k in ('all','replacement_session','after_observed_replacement'):
    t=s[k]['event_rows']
    assert t['peer_retry']==sum(t[field] for field in ('peer_hello_failure','peer_proof_rejected','peer_att_failure','peer_link_lost','peer_deadline','peer_unspecified'))
    assert t['ready_with_saved']<=t['ready']
print(json.dumps(s,sort_keys=True,indent=2))
