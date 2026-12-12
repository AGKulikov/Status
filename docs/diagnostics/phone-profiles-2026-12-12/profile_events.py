"""Count diagnostic observations for classic Bluetooth, never emit raw log identifiers.
python3 -B profile_events.py /path/to/diagnostics
"""
from pathlib import Path
import collections, json, re, sys, zipfile, hashlib
root=Path(sys.argv[1])
files=sorted(root.rglob('Natro-diagnostics-*.zip'))
rows={}
seen=set()
term_hits=collections.Counter()
for f in files:
    digest=hashlib.sha256(f.read_bytes()).digest()
    if digest in seen:continue
    seen.add(digest)
    with zipfile.ZipFile(f) as z:
        for name in z.namelist():
            if z.getinfo(name).file_size > 320*1024*1024: raise ValueError('oversize file')
            blob=z.read(name)
            lower=blob.lower()
            for word in ('stock ecarx bluetooth connect request is unavailable', 'stock_connection',
                         'stockconnection', 'reqbtpair', 'reqbtunpair', 'reqbtconnect', 'reqbtdisconnect',
                         'psdbluetoothmanager', 'phoneoemconnectionbridge', 'phone_not_registered',
                         'retry_disabled_by_adb_setting', 'profiles.hfp', 'profiles.a2dp', 'a2dp'):
                term_hits[word]+=lower.count(word.encode())
            if Path(name).name not in ('phone.txt','phone-startup.txt','phone-incidents.txt'):continue
            for line in blob.decode(errors='replace').splitlines():
                m=re.match(r'^(2026-\d\d-\d\d [0-9:.]+)  \[s=(\S+) #(\d+) elapsed_ms=\d+\]  \[(.*?)\]  (.*)$',line)
                if not m:continue
                key=m[1],m[2],m[3],m[4]
                if key not in rows or len(rows[key])<len(m[5]):rows[key]=m[5]
counts=collections.Counter()
for (stamp,session,n,channel),message in rows.items():
    if channel!='connection': continue
    values=re.search('acl=(false|true), hfp=(false|true), map=(false|true), gatt=(false|true)',message)
    if values:
        key=', '.join(k for k,v in zip(('acl','hfp','map','gatt'),values.groups()) if v=='true') or 'all_false'
        counts[key]+=1
    elif 'отключён' in message:counts['disconnected']+=1
    else:counts['unparsed']+=1
print(json.dumps(dict(archives=len(files),unique=len(seen),phone_rows=len(rows),session_count=len({k[1] for k in rows}),
                      connection_rows_by_true_flags=counts,terms_in_all_archives=term_hits),indent=2,sort_keys=True))
