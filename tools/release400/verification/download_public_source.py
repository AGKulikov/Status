"""Download the requested public source asset anonymously and bind the receipt to its bytes."""
import argparse
import hashlib
import json
import re
from pathlib import Path
import urllib.request

if not __debug__:
    raise RuntimeError('Run without Python optimization; assertions are mandatory gates')

p = argparse.ArgumentParser()
p.add_argument('--version', default='4.0.0')
p.add_argument('--url', required=True)
p.add_argument('--size', type=int, required=True)
p.add_argument('--sha256', required=True)
p.add_argument('--output', type=Path, required=True)
p.add_argument('--receipt', type=Path, required=True)
a = p.parse_args()
assert re.fullmatch(r'(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)\.[0-9]', a.version)
assert a.url == f'https://github.com/AGKulikov/Status/releases/download/natro-v{a.version}/Natro-{a.version}-source.tar.gz'
assert 0 < a.size < 1024**3
assert len(a.sha256) == 64 and all(c in '0123456789abcdef' for c in a.sha256)
assert not a.output.exists() and not a.receipt.exists()
temporary = a.output.with_suffix(a.output.suffix + '.part')
assert not temporary.exists()
request = urllib.request.Request(a.url, headers={'User-Agent': f'Natro-public-source-verification/{a.version}'})
opener = urllib.request.build_opener()
digest = hashlib.sha256()
size = 0
try:
    with opener.open(request, timeout=60) as response, temporary.open('xb') as destination:
        assert response.status == 200
        while chunk := response.read(1024 * 1024):
            size += len(chunk)
            assert size <= a.size, 'Public response exceeds declared asset size'
            digest.update(chunk)
            destination.write(chunk)
    assert size == a.size and digest.hexdigest() == a.sha256
    temporary.rename(a.output)
except BaseException:
    temporary.unlink(missing_ok=True)
    raise
receipt = dict(url=a.url, httpStatus=200, sha256=digest.hexdigest(), bytes=size,
               authorizationSent=False, cookiesSent=False)
a.receipt.write_text(json.dumps(receipt, indent=2)+'\n')
print(json.dumps(receipt))
