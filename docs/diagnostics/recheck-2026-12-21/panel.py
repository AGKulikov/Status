# SPDX-License-Identifier: GPL-3.0-or-later
"""Reconstruct KX11 cold launches. Usage: python -B panel.py past upload
Uses only local Natro diagnostics ZIPs below its arguments. Does not extract archives.
The summary uses Moscow time. A blank cell denotes missing evidence.
"""
import sys,zipfile,hashlib,json,re,datetime,csv
from pathlib import Path
from collections import defaultdict,Counter,namedtuple
OUT=Path.cwd()
TZ=datetime.timezone(datetime.timedelta(hours=3))
def clock(t):
 return datetime.datetime.fromtimestamp(int(t)/1000,TZ).strftime('%m-%d %H:%M:%S.%f')[:-3]
def inputs():
 seen=set()
 for arg in sys.argv[1:]:
  root=Path(arg)
  for p in ([root] if root.is_file() else root.rglob('Natro-diagnostics*.zip')):
   h=hashlib.sha256(p.read_bytes()).hexdigest()
   if h in seen:continue
   seen.add(h)
   with zipfile.ZipFile(p) as z:
    if 'panel.log' not in z.namelist() or 'manifest.json' not in z.namelist(): continue
    m=json.loads(z.read('manifest.json'))
    if not '2026-12-15'<=datetime.datetime.fromtimestamp(m['wall_ms']/1000,TZ).date().isoformat()<='2026-12-21':continue
    yield m['wall_ms'],p,h,m
def write(name,rows):
 with (OUT/(name+'.csv')).open('w',encoding='utf-8',newline='') as out:
  wr=csv.DictWriter(out,fieldnames=list(rows[0]), lineterminator="\n");wr.writeheader();wr.writerows(rows)
def parse(row):
 w,u,l,k,msg=row.split('\t',4)
 s,_,m=msg.partition(', ')
 return int(w),int(u),k,s.removeprefix('session='),m
raw=[]; ph=defaultdict(set); runtimes=defaultdict(set); dims=defaultdict(set); sources=[]
for wall,p,h,m in sorted(inputs()):
 with zipfile.ZipFile(p) as z:
  def get(f):
   if f not in z.namelist():return []
   b=z.read(f); c=next(x for x in m['channels'] if x['name']==f)
   assert len(b)==c['bytes'] and hashlib.sha256(b).hexdigest()==c['sha256']
   return b.decode().splitlines()
  a=get('panel.log')
  offset=raw.index(a[0]) if raw else 0
  overlap=len(raw)-offset
  assert overlap<=len(a) and raw[offset:]==a[:overlap], ('noncontinuous',h[:8])
  raw.extend(a[overlap:])
  sources.append(dict(date=clock(wall),archive=h,version=m['version'],lines=len(a),overlap=overlap,offset=offset))
  for f in ['phone.txt','phone-startup.txt']:
   for row in get(f):
    match=re.search(r'\[s=([^-]+)-.*новый процесс Natro; .*version=([0-9.]+);',row)
    if match: ph[(row[5:10],match[1])].add(match[2])
  for f in ['journal.log','operations.log']:
   for row in get(f):
    w,u,k,s,msg=parse(row)
    if k=='runtime' and (v:=re.search(r'journal enabled; app=([0-9.]+)',msg)): runtimes[s].add(v[1])
    if k=='causal' and (val:=re.search(r'component=dim-health, stage=sdk_value, .*\bmode=(\d+)',msg)):
     dims[s].add((w,u,int(val[1])))
write('sources',sources)
E=namedtuple('E','n w u k s m')
sessions=defaultdict(list)
for i,line in enumerate(raw,1):
 e=E(i,*parse(line));sessions[e.s].append(e)
print(len(sources),'archives',sum(src['lines'] for src in sources),'rows',len(raw),'merged',len(sessions),'process sessions')
out=[]
for sid,events in sessions.items():
 first=events[0]; n=first.n; date=clock(first.w)
 assert events[-1].n-n+1==len(events)
 v1=ph[(date[:5],sid.split('-')[0])];v2=runtimes[sid]; vs=v1|v2
 assert len(vs)<=1,(sid,vs)
 def rows(needle):return [e for e in events if needle in e.m]
 def up(needle):return [e.u for e in rows(needle)]
 def one(xs):return xs[0] if xs else ''
 def times(xs):return ','.join(map(str,xs))
 off=up('wake ignition raw=2097411');drive=up('wake ignition raw=2097415')
 if first.u<30000:
  group='OFF-only' if not drive else 'OFF-DRIVE' if off and off[0]<drive[0] else 'DRIVE-first'
 else:group='warm-replaced' if rows('MY_PACKAGE_REPLACED') else 'warm-host'
 cb=lambda a:[int(re.search(r'received_uptime_ms=(\d+)',e.m)[1]) for e in rows('callback=onDoInteractionAction, value='+str(a)+',')]
 match=up('sdk_and_window_ready=true')
 mode=Counter(t[2] for t in dims[sid])
 offset=sources[-1]['offset']
 out.append(dict(start=date,merged=n,last=n-offset if n>offset else '',end=events[-1].n,version=one(list(vs)),source=('P' if v1 else '')+('R' if v2 else ''),kind=group,first_elapsed=first.u,ign_off=times(off),drive=times(drive),tab5=times(e.u for e in rows('callback=onTabChanged') if ', tab=5,' in e.m),exit33=times(cb(33)),grant35=times(cb(35)),new_window=times(up(' window-ready')),match=times(match),withdraw=times(up('wake yield')),dim_restore=len(up('dim-restored existing-window-ready')),dim_prep=len(up('dim prepared accepted=true')),mode1=mode[1],mode3=mode[3],other_mode=sum(i for k,i in mode.items() if k not in [1,3]),cold_evidence=times(e.m.split()[1] for e in rows('cold_window evidence=')),result=times(e.m.split()[2] for e in rows('wake cold_window result=')),priority_refresh=times(up('priority_refresh ready_sent=true')),driver_choice=len(rows('driver_choice=true'))))
write('sessions',out)
first_cb=min(r['merged'] for r in out if r['grant35'] or r['exit33'])
for subset,a in [('full',out),('tail',[q for q in out if q['last'] or q['end']>offset]),('callback-era',[q for q in out if q['merged']>=first_cb]),('pre-callback',[q for q in out if q['merged']<first_cb])]:
 print(subset,len(a))
 for group in sorted(set(q['kind'] for q in a)):
  g=[q for q in a if q['kind']==group]
  print(group,len(g),*(k+'='+str(sum(bool(r[k]) for r in g)) for k in ('new_window','match','dim_restore','grant35','exit33','withdraw','mode1','mode3','priority_refresh')))
for r in out:
 if not r['source'] or r['other_mode']: print('UNRESOLVED',r['start'],r['merged'],r['other_mode'])

print("tab counters",Counter(re.search(r", tab=([^,]+)",r)[1] for r in raw if "callback=onTabChanged" in r))
for k in ["center_observed=true","callback=onControlCenterStateChanged","priority_refresh ready_sent=true","driver_choice=true","priority_return confirmed_navigation=true"]:
 print(k,sum(k in row for row in raw))
era=[r for r in out if r["merged"]>=first_cb and r["kind"]=="DRIVE-first"]
firstnum=lambda a:int(a.split(",")[0])
def span(label,values):
 print(label,len(values),min(values),max(values))
span("first DRIVE ms",[firstnum(q["drive"]) for q in era])
span("first 33 receipt ms",[firstnum(q["exit33"]) for q in era])
span("33 minus first DRIVE ms",[firstnum(q["exit33"])-firstnum(q["drive"]) for q in era])
for which in ["before","after"]:
 subset=[q for q in era if (bool(q["grant35"]) and firstnum(q["grant35"])<firstnum(q["exit33"]))==(which=="before")]
 print("35 "+which+" 33"+(" or no 35" if which=="after" else ""),len(subset),"windows",sum(bool(q["new_window"]) for q in subset),"matches",sum(bool(q["match"]) for q in subset),"DIM-1",sum(q["mode1"] for q in subset),"DIM-3",sum(q["mode3"] for q in subset))
span("33 receipt ms minus prior SDK+drawn",[firstnum(q["exit33"])-firstnum(q["match"]) for q in era if q["match"] and firstnum(q["exit33"])>firstnum(q["match"])])
print("Pre-callback cold dim restores",[q["dim_restore"] for q in out if q["merged"]<first_cb and q["first_elapsed"]<30000])
