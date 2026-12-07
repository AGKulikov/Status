"""Compare an existing downloaded release source archive to every exact Git blob.

The output directory must contain Natro-3.7.5-source.tar.gz and fresh
public-source-metadata.json captured from the GitHub release and tag APIs.
"""
import argparse
import hashlib
import json
import pathlib
import posixpath
import re
import subprocess
import tarfile

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--checkout', type=pathlib.Path, required=True,
                    help='Git checkout containing the exact published source commit')
parser.add_argument('--output-directory', type=pathlib.Path, required=True,
                    help='Directory containing the downloaded archive and fresh API metadata')
args = parser.parse_args()
ROOT = args.checkout.resolve()
OUT = args.output_directory.resolve()
SOURCE = '9ceb48ed57304c65669dda9e1aa14e04387575a6'
TREE = '6fbdbc432355d5c5eed97281c42fe847e15d2e83'
PREFIX = 'Natro-3.7.5-source/'
archive = OUT / 'Natro-3.7.5-source.tar.gz'
meta = json.loads((OUT / 'public-source-metadata.json').read_text())
assert meta['target'] == SOURCE and meta['tagObject']['sha'] == SOURCE
assert meta['tagObject']['type'] == 'commit' and not meta['draft'] and not meta['prerelease']
sha = hashlib.sha256(archive.read_bytes()).hexdigest()
assert meta['asset']['digest'] == 'sha256:' + sha and meta['asset']['size'] == archive.stat().st_size
assert subprocess.check_output(['git', '-C', str(ROOT), 'rev-parse', SOURCE + '^{tree}'], text=True).strip() == TREE
index = subprocess.check_output(['git', '-C', str(ROOT), 'ls-tree', '-rz', SOURCE])
tracked = {}
for row in index.split(b'\0'):
    if not row:
        continue
    head, rawname = row.split(b'\t', 1)
    mode, kind, oid = head.decode().split()
    assert kind == 'blob', 'Unexpected tracked submodule'
    tracked[rawname.decode()] = (mode, oid)
git = subprocess.Popen(['git', '-C', str(ROOT), 'cat-file', '--batch'], stdin=subprocess.PIPE, stdout=subprocess.PIPE)
secret_patterns = [
    re.compile(rb'-----BEGIN (?:RSA |EC |OPENSSH |DSA |ENCRYPTED )?PRIVATE KEY-----[\r\n]+[A-Za-z0-9+/=\r\n]{64,}-----END (?:RSA |EC |OPENSSH |DSA |ENCRYPTED )?PRIVATE KEY-----'),
    re.compile(rb'(?<![A-Za-z0-9_])gh[pousr]_[A-Za-z0-9]{36}(?![A-Za-z0-9])'),
    re.compile(rb'(?<![A-Za-z0-9_])github_pat_[A-Za-z0-9_]{82}(?![A-Za-z0-9_])'),
]
seen, findings, forbidden = set(), [], []
executable = symlinks = directories = content_bytes = 0
with tarfile.open(archive, 'r:gz') as tar:
    allnames = set()
    for member in tar:
        assert member.name not in allnames, 'Duplicate archive path'
        allnames.add(member.name)
        assert not member.name.startswith('/') and '\\' not in member.name
        assert all(part not in ('..', '') for part in member.name.rstrip('/').split('/'))
        if member.name.rstrip('/') == PREFIX.rstrip('/'):
            assert member.isdir()
            directories += 1
            continue
        assert member.name.startswith(PREFIX)
        name = member.name[len(PREFIX):].rstrip('/')
        assert not (member.mode & 0o7000), 'Unexpected special permission bits'
        if member.isdir():
            directories += 1
            continue
        assert name in tracked and name not in seen, 'Unexpected source file'
        seen.add(name)
        mode, oid = tracked[name]
        git.stdin.write((oid + '\n').encode()); git.stdin.flush()
        response = git.stdout.readline().decode().split()
        assert response[0] == oid and response[1] == 'blob'
        expected = git.stdout.read(int(response[2])); assert git.stdout.read(1) == b'\n'
        if mode == '120000':
            assert member.issym()
            actual = member.linkname.encode()
            target = posixpath.normpath(posixpath.join(posixpath.dirname(name), member.linkname))
            assert not member.linkname.startswith('/') and target != '..' and not target.startswith('../')
            symlinks += 1
        else:
            assert member.isfile() and mode in ('100644', '100755')
            assert bool(member.mode & 0o111) == (mode == '100755')
            executable += int(mode == '100755')
            actual = tar.extractfile(member).read()
        assert actual == expected, 'Source bytes differ from Git'
        content_bytes += len(actual)
        if re.search(r'\.(apk|jks|keystore|p12|pfx|dex|so)$', name, re.I):
            forbidden.append(name)
        if any(pattern.search(actual) for pattern in secret_patterns):
            findings.append(name)
assert seen == set(tracked), 'Missing source files'
git.stdin.close(); assert git.wait() == 0
assert not forbidden and not findings, 'Forbidden asset or high-confidence secret pattern found'
result = dict(status='PASS', sourceCommit=SOURCE, sourceTree=TREE, releaseId=meta['releaseId'],
              publishedAtUtc=meta['publishedAt'], tag=meta['tag'], tagType='commit', tagPointsToExactSource=True,
              publishedAsset=meta['asset']['name'], publishedAssetId=meta['asset']['id'],
              publicUrl=meta['asset']['url'], anonymousPublicDownload=True,
              sha256=sha, downloadedBytes=archive.stat().st_size, githubAssetDigestAndSizeMatch=True,
              files=len(seen), directories=directories, executableFiles=executable, symbolicLinks=symlinks,
              totalComparedBlobBytes=content_bytes, unsafePaths=0, missingFiles=0, extraFiles=0,
              forbiddenBinaryExtensions=forbidden, highConfidenceSecretPatternPaths=findings,
              method='Every tracked path, blob byte and executable/symlink mode compared to exact Git source; no extraction; public release/tag and asset digest checked independently',
              limits='Pattern-based secret and forbidden-extension scan is not a comprehensive license or sensitive-data audit; existing tracked JARs/documentation ZIPs and public certificate remain source-tree-identical; no physical KX11 verification',
              verifierSha256=hashlib.sha256(pathlib.Path(__file__).read_bytes()).hexdigest())
(OUT / 'source-publication-verification.json').write_text(json.dumps(result, indent=2) + '\n')
print(json.dumps(result, indent=2))
