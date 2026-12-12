"""Count only the Natro HUD operation's explicit root confirmation in existing diagnostics."""
from datetime import datetime
import hashlib
import json
from pathlib import Path
import sys
import zipfile
from zoneinfo import ZoneInfo


def aggregate(folder):
    archives = sorted(folder.rglob('Natro-diagnostics-*.zip'))
    seen = set()
    times = set()
    hits = 0
    for path in archives:
        with path.open('rb') as raw:
            digest = hashlib.file_digest(raw, 'sha256').digest()
        if digest in seen:
            continue
        seen.add(digest)
        with zipfile.ZipFile(path) as z:
            for info in z.infolist():
                if Path(info.filename).name not in ('journal.log', 'operations.log'):
                    continue
                with z.open(info) as log:
                    for line in log:
                        if b'hud-lca' not in line or b'stage=root_identity_confirmed' not in line:
                            continue
                        stamp = int(line.split(b'\t', 1)[0])
                        times.add(stamp)
                        hits += 1
    stamps = [datetime.fromtimestamp(t/1000, ZoneInfo('Europe/Moscow')).isoformat(timespec='milliseconds')
              for t in sorted(times)]
    return dict(archives=len(archives), unique=len(seen), matching_rows=hits,
                unique_timestamps=len(times), confirmed_at_msk=stamps)


if __name__ == '__main__':
    print(json.dumps(aggregate(Path(sys.argv[1])), indent=2))
