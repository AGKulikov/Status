"""Measure historic adbd user IDs without printing vehicle identifiers or command strings."""
from hashlib import file_digest, sha256
import json
from pathlib import Path
import re
import sys
import tarfile


def snapshot(path):
    with path.open('rb') as raw:
        digest = file_digest(raw, 'sha256').hexdigest()
    with tarfile.open(path, 'r|gz') as archive:
        for member in archive:
            if member.isfile() and member.name.endswith('/META/device_identity.txt'):
                if member.size > 1024 * 1024:
                    raise ValueError('unexpected identity file size')
                identity = archive.extractfile(member).read()
                uid = re.search(rb'(?m)^uid=(\d+)\(', identity)
                if uid is None:
                    raise ValueError('missing uid')
                return dict(archive=path.name, archive_sha256=digest, uid=int(uid[1]),
                            identity_sha256=sha256(identity).hexdigest())
    raise ValueError('missing identity')


if __name__ == '__main__':
    files = sorted(Path(sys.argv[1]).rglob('KX11_Bluetooth_Collect_2026081[45]-*.tar.gz'),
                   key=lambda p: p.name)
    if not files:
        raise ValueError('no matching August archives')
    print(json.dumps([snapshot(p) for p in files], indent=2))
