"""Read only archived diagnostic extracts. Never emit addresses, UUIDs, names of other apps or raw logs."""
import hashlib, re, sys, datetime, collections
from pathlib import Path
src=Path(sys.argv[1])
target="ru.natro.statuswidget"
labels={}
for d in sorted(src.iterdir()):
    if not (d.is_dir() and d.name.isdigit()): continue
    f=d/'dumpsys_bluetooth_manager.txt'
    log=d/'logcat_bluetooth_slice.txt'
    if not f.exists() or not log.exists(): continue
    text=f.read_text(errors='replace').split('GATT Client Map',1)[1].split('GATT Server Map',1)[0]
    own=text.split('  '+target,1)
    assert len(own)==2
    reg=own[1].startswith(' (Registered)')
    client=tag=conns='-'
    if reg:
        block=own[1].split('\n\n',1)[0]
        client=re.search(r'Application ID\s*:\s*(\d+)',block)[1]
        uuid=re.search(r'UUID\s*:\s*([\w-]+)',block)[1]
        tag=labels.setdefault(uuid,'R'+str(len(labels)+1))
        conns=re.search(r'Connections:\s*(\d+)',block)[1]
    others=text.count('(Registered)')-int(reg)
    print('snapshot',d.name,'package_seen=1','registered='+str(int(reg)),'slot='+str(client),'label='+tag,
          'connections='+conns,'other_registered='+str(others),hashlib.sha256(f.read_bytes()).hexdigest())
    # Match the most recent registration, then latest unregister before a different registration in the same service PID.
    seen={};removed={}
    pat=re.compile(r'^(\d\d-\d\d \d\d:\d\d:\d\d\.\d+)\s+(\d+)\s+\d+\s+\w\s+BtGatt.GattService: (?:onClientRegistered\(\) - UUID=([0-9a-fA-F-]+), |unregisterClient\(\) - )clientIf=(\d+)')
    for num,line in enumerate(log.open(errors='replace'),1):
        m=pat.search(line)
        if not m:continue
        stamp,pid,uuid,sid=m.groups()
        k=pid,sid
        ts=datetime.datetime.strptime('2026-'+stamp,'%Y-%m-%d %H:%M:%S.%f')
        if not uuid:
            if k in seen:removed[k]=(ts,num)
            continue
        if k in removed and seen[k][0]!=uuid:
            start,row=removed[k]
            print('reused',d.name,'slot='+sid,'lines='+','.join(map(str,[seen[k][1],row,num])),
                  'delay_ms='+str(round((ts-start).total_seconds()*1000)))
        removed.pop(k,None)
        seen[k]=uuid,num

# Name and content presence only. No raw fields or paths are logged.
if len(sys.argv)>2:
    import zipfile
    archives=sorted(Path(sys.argv[2]).rglob('Natro-diagnostics-*.zip'))
    seen=set()
    keys=[b'GATT Client Map',b'GattService: onClientRegistered()',b'GattService: unregisterClient()']
    hits=collections.Counter()
    total=0
    for f in archives:
        h=hashlib.sha256(f.read_bytes()).digest()
        if h in seen:continue
        seen.add(h)
        with zipfile.ZipFile(f) as z:
            found=set()
            for item in z.infolist():
                if not item.filename.lower().endswith(('.txt','.json','.xml','.log')):continue
                total+=1
                raw=z.read(item)
                found.update(k for k in keys if k in raw)
            hits.update(found)
    print('diagnostics',len(archives),'unique',len(seen),'text_members',total)
    for k in keys:print(k.decode(),'archives_with_marker',hits[k])
