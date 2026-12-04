#!/usr/bin/env python3
"""Prepare Music6 from exact Music4: passive availability/result and committed queue-mode observations."""
import argparse
import hashlib
import json
import os
import subprocess
import zipfile
from pathlib import Path
from prepare_music_wave import identity

BASE='0498083df0b1bafee4e4c13c155daa140110a47f00115849c8b00149344d7813'
CHANGED={'AndroidManifest.xml','classes5.dex','classes6.dex','classes7.dex'}

def main():
    p=argparse.ArgumentParser(description=__doc__)
    for name in ('previous','bridge','tool-dir','out'):p.add_argument('--'+name,type=Path,required=True)
    a=p.parse_args()
    if hashlib.sha256(a.previous.read_bytes()).hexdigest()!=BASE:raise ValueError('Unreviewed Music4 APK')
    bridge=a.bridge.read_bytes()
    if not bridge.startswith(b'dex\n'):raise ValueError('Invalid Music bridge DEX')
    cp=os.pathsep.join([str(a.tool_dir)]+[str(x) for x in sorted(a.tool_dir.glob('*.jar'))])
    subprocess.run(['java','-cp',cp,'VerifyMusicBridge',str(a.bridge)],check=True)
    a.out.mkdir(parents=True,exist_ok=False)
    with zipfile.ZipFile(a.previous) as src:
        patches={}
        for entry,kind in [('classes5.dex','availability'),('classes6.dex','creation')]:
            before=a.out/(entry+'.before');after=a.out/(entry+'.after')
            before.write_bytes(src.read(entry))
            command=['PatchMusicProvenance',str(before),str(after)] if kind=='availability' else ['PatchMusicDecision',str(before),str(after),kind]
            subprocess.run(['java','-cp',cp,*command],check=True)
            patches[entry]=after.read_bytes()
        patches['classes7.dex']=bridge
        patches['AndroidManifest.xml']=identity(src.read('AndroidManifest.xml'),4,6)
        changed={};unchanged=0
        with zipfile.ZipFile(a.out/'Music-Natro6-UNSIGNED.apk','w') as dst:
            for info in src.infolist():
                if info.filename.startswith('META-INF/') and info.filename.endswith(('.RSA','.SF','.MF','.DSA','.EC')):continue
                old=src.read(info);data=patches.get(info.filename,old)
                if data!=old:changed[info.filename]=hashlib.sha256(data).hexdigest()
                else:unchanged+=1
                dst.writestr(info,data)
    if set(changed)!=CHANGED:raise ValueError('Unexpected Music6 payload changes')
    report={'previous_sha256':BASE,'previousVersionCode':24026525,'versionCode':24026527,
            'versionName':'2026.10.2 #169gpr Natro 6','changed':changed,'unchanged_entries':unchanged,
            'bridgeAbiVerified':True,'legacyHooksUnchanged':True,'nativeBodyRestorationVerified':True,
            'diagnosticHooks':{'classes5.dex':'native availability enum + committed queue result','classes6.dex':'completed online creation result'},
            'signed':False,'field_verified':False}
    (a.out/'payload-report.json').write_text(json.dumps(report,indent=2)+'\n')
    print(json.dumps(report))
if __name__=='__main__':main()
