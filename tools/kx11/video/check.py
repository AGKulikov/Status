#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Check route continuity, temporal alignment, frame availability and encoded duration."""
import csv
import hashlib
import json
import math
from pathlib import Path
import subprocess
import sys


def verify(folder):
    def rows(file, parse):
        with (folder/file).open() as stream:
            return [tuple(map(parse,r)) for r in csv.reader(stream)]
    stamps = rows('route.csv',int)
    street = rows('path.csv',float)
    turns = rows('turns.csv',int)
    length = sum(math.dist(a[:2],b[:2]) for a,b in zip(street,street[1:]))
    if len(stamps)!=256 or len(street)!=5001 or not abs(length-5000)<0.001:
        raise ValueError('Unexpected synthetic route length or sample count')
    if stamps[0][1:3]!=(0,0) or stamps[-1][1:]!=(5000,0,0,2):
        raise ValueError('Invalid start or finish')
    for index,(i,s,v,d,direction) in enumerate(stamps):
        if i!=index or not 0<=v<=75 or (index and s<=stamps[index-1][1]):
            raise ValueError('Nonmonotone, missing or invalid sample')
        if (s+d,direction)!=next((pair for pair in turns if pair[0]>s), (5000,2)):
            raise ValueError('Inconsistent next maneuver')
    for layer in ['dim','hud']:
        hashes=[hashlib.sha256((folder/layer/f'{k}.png').read_bytes()).digest() for k in range(len(stamps))]
        if len(set(hashes))<10:
            raise ValueError(f'Static {layer} sequence')
    for p in ['main-shell.png','main.png','passenger.png']:
        if (folder/p).stat().st_size <= 0:
            raise ValueError('Empty '+p)
    if (folder/'main-shell.png').read_bytes()==(folder/'main.png').read_bytes():
        raise ValueError('Launcher never progressed')
    meta=json.loads((folder/'android.json').read_text())
    if meta['samples']!=len(stamps) or meta['meters']!=5000 or meta['version']!='4.0.4':
        raise ValueError('This video profile is for the 4.0.4 test run only')
    print(f"{meta['commit']} · {len(stamps)} samples · {length:.3f} m · 340 s", file=sys.stderr)


def video(path):
    result = subprocess.check_output(['ffprobe','-v','error','-count_frames','-select_streams','v:0',
        '-show_entries','stream=width,height,codec_name,r_frame_rate,nb_read_frames,pix_fmt','-of','json',str(path)])
    stream=json.loads(result)['streams'][0]
    expected=dict(width=1920,height=1080,codec_name='h264',pix_fmt='yuv420p',r_frame_rate='24/1',nb_read_frames='1236')
    if any(stream[k]!=v for k,v in expected.items()):
        raise ValueError(stream)
    print('H.264 1920x1080 · 1236 frames · 51.5 s',file=sys.stderr)


if __name__=='__main__':
    verify(Path(sys.argv[1]))
    if len(sys.argv)>2:
        video(Path(sys.argv[2]))
