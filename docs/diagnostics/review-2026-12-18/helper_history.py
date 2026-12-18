# SPDX-License-Identifier: GPL-3.0-or-later
"""Aggregate iPhone observations without exporting keys, tokens or device identities."""
from collections import Counter
from datetime import datetime
from hashlib import sha256
from pathlib import Path
from statistics import median
import re
import sys
import zipfile

files = []
for folder in map(Path,sys.argv[1:]):
    for name in folder.rglob('Natro-ANCS-*'):
        if name.suffix=='.log':
            files.append(name.read_bytes())
        elif name.suffix=='.zip':
            with zipfile.ZipFile(name) as z:
                files.extend(z.read(f) for f in z.namelist() if re.fullmatch(r'Natro-ANCS-.*\.log',f))
unique = {sha256(data).hexdigest():data for data in files}
print('files, distinct',len(files),len(unique))
print('sorted SHA256 list digest',sha256(('\n'.join(sorted(unique))+'\n').encode()).hexdigest())
events=Counter()
for data in unique.values():
    lines=data.decode('utf-8-sig','replace').splitlines()
    for tag in ('F201','CONTROL','HELLO','C5','ANCS'):
        events[tag]+=sum(tag in line for line in lines)
print('files with overlapping histories, keyword counts only',dict(events))
log = unique['ee6bbe74aad18363d40a1a8e6cd6b07a822d93ed05fee1f2d9ef7e3ed5c04866']
rows=[(datetime.fromisoformat(line[:23]),line[23:]) for line in log.decode().splitlines()
      if line.startswith('2026-12-')]
for token in ['Helper 72.0 (build 72) запущен','CONTROL подписка потеряна']:
    delays=[]
    for i,(t,m) in enumerate(rows):
        if token not in m:
            continue
        next_time=next((s for s,n in rows[i+1:] if 'подтвердил публикацию F201' in n), None)
        if next_time:
            delays.append(round((next_time-t).total_seconds()*1000))
    print(token, len(delays), min(delays), median(delays), max(delays))
