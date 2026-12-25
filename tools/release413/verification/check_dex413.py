#!/usr/bin/env python3
"""Supplementary Natro 4.1.3 DEX review. Run alongside sign_release and independent_apk_review.
No APK execution, signature validation or physical KX11 claims. Python >=3.11.
"""
import argparse, hashlib, json, re, sys, zipfile
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[2]))
from inspect_dex_declarations import inspect as inspect_dex

APP="Ldezz/status/widget/"
NAV="Lru/natro/navigation/"
STR="Ljava/lang/String;"
RECT="Landroid/graphics/RectF;"
ART="Landroid/graphics/drawable/Drawable;"
HELPER=APP+"phone/transport/v2/AndroidCentralRoute$HelperProgress;"
FOOT=NAV+"MapOverlayPlacementCoordinator$Footprint;"
PINS={
    "natro":("Natro-", "8c4ea2304e754fb00c2821d4311fe1127b15dacd34a09cb698d1138c8e8482ca"),
    "navigator":("Navigator-30.3.0-Natro-", "a444bdd7b483b5918d94691c71aa03d4cf21734399ee84b7a00dfb33e7845c38"),
}
NEW={
 "natro":{
    APP+"car/CameraCommandPolicy;": [
       "stale("+STR+"ZJJ)Z","superseded("+STR+STR+")Z","freshPress("+STR+"ZJJ)Z","mayWrite("+STR+"IZ)Z"],
    APP+"car/GeelyCarIntegration;": ["logCameraCommand("+APP+"car/GeelyCarIntegration$ActiveControlCommand;"+STR+")V"],
    APP+"hud/HudManeuverDistance;": ["metricLabel("+STR+")"+STR,"card("+STR+"ZZ)Ljava/lang/CharSequence;"],
    APP+"navigation/ManeuverArtworkEdge;": ["align("+ART+RECT+"Z"+RECT+")"+RECT, "measure("+ART+"FF)"+RECT],
    APP+"navigation/StockManeuverResources;": ["drawCardEdge(Landroid/graphics/Canvas;"+STR+RECT+"ILjava/lang/Integer;Z"+RECT+")"+RECT],
    APP+"instrument/InstrumentColdWindowQuery;": ["afterUpdate("+STR+")"+APP+"instrument/InstrumentColdWindowQuery;"],
    APP+"instrument/InstrumentDisplayLauncher;": ["verifyUpdatedWindow(Landroid/content/Context;IJLjava/util/function/BooleanSupplier;Ljava/util/function/Consumer;)V"],
    APP+"instrument/InstrumentPresentation;": ["firstLaunchFrame(J)Z"],
    APP+"instrument/InstrumentWakeRecovery;": ["panelDrawn(JJ)V","restoreVehicleWindow(J)V"],
    APP+"sprut/SprutCloudTransport;": ["failedLookupMillis()J"]
 },
 "navigator":{
    NAV+"RouteBalloonFactory;": ["metricLabel("+STR+")"+STR],
    NAV+"MapOverlayPlacementCoordinator;": ["attachmentBlocked("+STR+RECT+")Z"],
    FOOT: ["measureInk()V"],
    NAV+"FactoryTurnRenderer;": ["inspect("+FOOT+")[I"]
 },
}
CHANGED={"natro":{HELPER:["afterWait()"+HELPER,"blocked("+APP+"phone/transport/v2/AndroidCentralRoute$HelperBlock;)"+HELPER]}, "navigator":{}}
MARKERS={
 "natro":(b'physical_image=unobserved',b'package_return early_35=true',b'Helper absent after HELLO 242 and six timed checks',b'SLOW_CHECK_FIRED'),
 "navigator":(b'v=1;mod=4.1.3;format=3;role=',),
}

def must(ok,message):
    if not ok: raise ValueError(message)

def sha(f):
    with f.open('rb') as s: return hashlib.file_digest(s,'sha256').hexdigest()

def scan(f,app,owners=(),markers=()):
    datahashes={}; methods={}; seen=set(); missing=set(markers)
    with zipfile.ZipFile(f) as z:
        must(len(set(z.namelist()))==len(z.namelist()), 'Duplicate ZIP entry: '+f.name)
        for name in sorted(z.namelist()):
            if not re.fullmatch(r"classes[0-9]*\.dex",name): continue
            data=z.read(name)
            datahashes[name]=hashlib.sha256(data).hexdigest()
            if not owners or (app=="navigator" and name!="classes19.dex"): continue
            missing={m for m in missing if m not in data}
            for row in inspect_dex(data,owners):
                cls=row['class']
                must(cls not in seen, "Duplicate class "+cls)
                seen.add(cls)
                for m in row['methods']:
                    key=cls+'->'+m['name']+m['signature']
                    must(key not in methods,'Duplicate method '+key)
                    methods[key]={'dex':name,'instructions':m.get('code_sha256')}
    must(datahashes,'No DEX in '+f.name)
    must(not missing, f.name+' lacks DEX markers '+str(missing))
    return datahashes,methods

def check(app,release,candidate,refs):
    prefix,prev_pin=PINS[app]
    prev=refs/(prefix+'4.1.2-signed.apk')
    new=release/(prefix+'4.1.3-signed.apk')
    unsigned=candidate/(prefix+'4.1.3-unsigned.apk')
    digest=sha(new)
    must(sha(prev)==prev_pin, 'Previous APK pin mismatch: '+prev.name)
    owners=set(NEW[app])|set(CHANGED[app])
    old_dex,old=scan(prev,app,owners)
    signed_dex,current=scan(new,app,owners,MARKERS[app])
    unsigned_dex,_=scan(unsigned,app)
    must(signed_dex==unsigned_dex, 'DEX differ after signing: '+app)
    must(digest==sha(new), 'Signed APK modified during scan')
    if app=="navigator":
        must(signed_dex["classes19.dex"]==sha(candidate/'classes19.dex'),'Bridge DEX differs from CI')
        must(old_dex.keys()==signed_dex.keys() and [k for k in old_dex if old_dex[k]!=signed_dex[k]]==['classes19.dex'],'Navigator DEX changes outside classes19.dex')
    rows={}; changed={}
    for group,output in [(NEW[app],rows),(CHANGED[app],changed)]:
        for cls,signatures in group.items():
            for sig in signatures:
                key=cls+'->'+sig
                must(current.get(key,{}).get('instructions'),'Missing concrete method '+key)
                output[key]=dict(current[key])
                if output is rows:
                    must(key not in old,'Unexpectedly pre-existing method '+key)
                else:
                    before=old.get(key,{}).get('instructions')
                    must(before and before!=current[key]['instructions'],'Missing change in '+key)
                    output[key]['previousInstructions']=before
    return dict(file=new.name,sha256=digest,previous=prev.name,newMethods=len(rows),methods=rows,
                changedInstructions=changed,checkedDexPayloads=len(signed_dex),
                markers=[m.decode() for m in MARKERS[app]],signedDexEqualsCandidate=True)

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--candidate',type=Path,required=True)
    parser.add_argument('--release','--signed',type=Path,required=True)
    parser.add_argument('--references',type=Path,help='Defaults to CANDIDATE/previous')
    parser.add_argument('--output',type=Path,help='New report path (stdout by default)')
    args=parser.parse_args()
    results={app:check(app,args.release,args.candidate,args.references or args.candidate/'previous') for app in PINS}
    content=json.dumps(results,indent=2,ensure_ascii=False)+'\n'
    if args.output:
        with args.output.open('x',encoding='utf-8') as stream: stream.write(content)
        print('PASS',', '.join(f'{app}: {rec["newMethods"]} new declarations, {len(rec["changedInstructions"])} instruction changes' for app,rec in results.items()))
    else: print(content,end='')
if __name__=='__main__': main()
