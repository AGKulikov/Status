"""Verify a downloaded public source asset against every frozen Git blob.

No network or extraction. Input directory contains the exact source asset and
public-source-metadata.json. Independent expected release/asset IDs and SHA-256
are required on the command line; metadata also records the release branch,
lightweight tag and the actual anonymous-download receipt. Run before the
release branch advances to its later documentation-only closeout commit.
"""
import argparse
import hashlib
import json
import pathlib
import posixpath
import re
import stat
import subprocess
import tarfile
import zipfile

SOURCE = None
TREE = None
TAG = 'natro-v3.8.6'
BRANCH = 'release/natro-3.8.6'
PREFIX = 'Natro-3.8.6-source'
RELEASE_URL = 'https://github.com/AGKulikov/Status/releases/download/' + TAG + '/'
ASSETS = (PREFIX + '.tar.gz', PREFIX + '.zip')
SECRET_PATTERNS = [
    re.compile(rb'-----BEGIN (?:RSA |EC |OPENSSH |DSA |ENCRYPTED )?PRIVATE KEY-----[\r\n]+[A-Za-z0-9+/=\r\n]{64,}-----END (?:RSA |EC |OPENSSH |DSA |ENCRYPTED )?PRIVATE KEY-----'),
    re.compile(rb'(?<![A-Za-z0-9_])gh[pousr]_[A-Za-z0-9]{36}(?![A-Za-z0-9])'),
    re.compile(rb'(?<![A-Za-z0-9_])github_pat_[A-Za-z0-9_]{82}(?![A-Za-z0-9_])'),
]


def require(condition, message):
    if not condition:
        raise ValueError(message)


def configure(source, tree, version):
    global SOURCE, TREE, TAG, BRANCH, PREFIX, RELEASE_URL, ASSETS
    require(all(re.fullmatch(r"[0-9a-f]{40}", value) for value in (source, tree)),
            "Full frozen source/tree SHAs are required")
    require(re.fullmatch(r"(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)\.[0-9]", version),
            "Invalid release version")
    SOURCE, TREE = source, tree
    TAG, BRANCH, PREFIX = 'natro-v' + version, 'release/natro-' + version, 'Natro-' + version + '-source'
    RELEASE_URL = 'https://github.com/AGKulikov/Status/releases/download/' + TAG + '/'
    ASSETS = (PREFIX + '.tar.gz', PREFIX + '.zip')


def sha256_file(path):
    digest = hashlib.sha256()
    with path.open('rb') as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b''):
            digest.update(block)
    return digest.hexdigest()


def safe_name(name, directory):
    require(isinstance(name, str) and name and '\\' not in name and '\x00' not in name,
            'Invalid archive path')
    require(not name.startswith('/') and (directory or not name.endswith('/')),
            'Absolute path or file with directory suffix')
    normalized = name[:-1] if name.endswith('/') else name
    require(all(part not in ('', '.', '..') for part in normalized.split('/')),
            'Noncanonical or traversing archive path')
    require(normalized == PREFIX or normalized.startswith(PREFIX + '/'),
            'Unexpected archive root')
    return normalized


def safe_link(name, target):
    require(target and '\\' not in target and '\x00' not in target
            and not target.startswith('/'), 'Unsafe symbolic link')
    resolved = posixpath.normpath(posixpath.join(posixpath.dirname(name), target))
    require(resolved != '..' and not resolved.startswith('../'),
            'Symbolic link escapes source tree')


def validate_metadata(meta, release_id, asset_id, digest):
    require(re.fullmatch('[0-9a-f]{64}', digest) is not None, 'Invalid expected digest')
    require(meta['releaseId'] == release_id and release_id > 0, 'Release ID differs')
    require(meta['tag'] == TAG and meta['target'] == SOURCE, 'Release source target differs')
    require(meta['draft'] is False and meta['prerelease'] is False and meta['publishedAt'],
            'Release is not published stable')
    require(meta['tagObject']['type'] == 'commit' and meta['tagObject']['sha'] == SOURCE,
            'Tag does not point directly to frozen source')
    require(meta['branch'] == BRANCH and meta['branchObject']['type'] == 'commit'
            and meta['branchObject']['sha'] == SOURCE, 'Release branch does not point to frozen source')
    asset = meta['asset']
    require(asset['id'] == asset_id and asset_id > 0 and asset['name'] in ASSETS,
            'Unexpected source asset')
    require(asset['url'] == RELEASE_URL + asset['name'], 'Unexpected public source URL')
    require(asset['digest'] == 'sha256:' + digest and isinstance(asset['size'], int)
            and asset['size'] > 0, 'Asset digest or size differs')
    receipt = meta['anonymousDownload']
    require(receipt['url'] == asset['url'] and receipt['httpStatus'] == 200
            and receipt['sha256'] == digest and receipt['bytes'] == asset['size']
            and receipt['authorizationSent'] is False and receipt['cookiesSent'] is False,
            'Anonymous download receipt absent or differs from asset')
    return asset


class GitBlobs:
    def __init__(self, root):
        self.root = root
        actual_tree = subprocess.check_output(
            ['git', '-C', str(root), 'rev-parse', SOURCE + '^{tree}'], text=True).strip()
        require(actual_tree == TREE, 'Frozen source tree differs')
        index = subprocess.check_output(['git', '-C', str(root), 'ls-tree', '-rz', SOURCE])
        self.tracked = {}
        self.directories = {PREFIX}
        for row in index.split(b'\0'):
            if not row:
                continue
            head, rawname = row.split(b'\t', 1)
            mode, kind, oid = head.decode().split()
            name = rawname.decode('utf-8')
            require(kind == 'blob' and mode in ('100644', '100755', '120000'),
                    'Unsupported tracked submodule or mode')
            safe_name(PREFIX + '/' + name, False)
            self.tracked[name] = (mode, oid)
            parent = posixpath.dirname(PREFIX + '/' + name)
            while parent:
                self.directories.add(parent)
                parent = posixpath.dirname(parent)
        self.process = subprocess.Popen(['git', '-C', str(root), 'cat-file', '--batch'],
                                        stdin=subprocess.PIPE, stdout=subprocess.PIPE)

    def read(self, oid):
        self.process.stdin.write((oid + '\n').encode())
        self.process.stdin.flush()
        header = self.process.stdout.readline().decode().split()
        require(len(header) == 3 and header[0] == oid and header[1] == 'blob',
                'Cannot read expected Git blob')
        data = self.process.stdout.read(int(header[2]))
        require(len(data) == int(header[2]) and self.process.stdout.read(1) == b'\n',
                'Truncated Git blob')
        return data

    def close(self):
        self.process.stdin.close()
        self.process.stdout.close()
        require(self.process.wait() == 0, 'Git blob reader failed')


def compare_archive(archive, git):
    all_names, seen, findings, forbidden = set(), set(), [], []
    totals = dict(files=0, directories=0, executableFiles=0, symbolicLinks=0,
                  totalComparedBlobBytes=0)

    def compare(rawname, directory, kind, mode, size, reader, target=None):
        name = safe_name(rawname, directory)
        require(name not in all_names, 'Duplicate canonical archive path')
        all_names.add(name)
        require(not (mode & 0o7000), 'Special permission bits in archive')
        if directory:
            require(name in git.directories and kind == 'directory', 'Unexpected source directory')
            totals['directories'] += 1
            return
        require(name.startswith(PREFIX + '/'), 'Archive root is not a directory')
        relative = name[len(PREFIX) + 1:]
        require(relative in git.tracked and relative not in seen, 'Unexpected source file')
        seen.add(relative)
        expected_mode, oid = git.tracked[relative]
        expected = git.read(oid)
        if expected_mode == '120000':
            require(kind == 'symlink', 'Git symbolic-link mode differs')
            if target is None:
                require(size == len(expected), 'Symbolic link size differs')
                actual = reader(len(expected) + 1)
            else:
                actual = target.encode('utf-8')
            require(actual == expected, 'Symbolic link blob differs')
            safe_link(relative, actual.decode('utf-8'))
            totals['symbolicLinks'] += 1
        else:
            require(kind == 'file' and size == len(expected), 'Regular file type or size differs')
            # Git records the executable bit, not group-writability. git archive
            # normally emits664/775; those are the same Git modes as644/755.
            require((mode & 0o111) in (0, 0o111)
                    and bool(mode & 0o100) == (expected_mode == '100755'),
                    'Git executable mode or canonical execute bits differ')
            actual = reader(len(expected) + 1)
            require(actual == expected, 'Source blob differs from frozen Git')
            totals['executableFiles'] += int(expected_mode == '100755')
        totals['totalComparedBlobBytes'] += len(actual)
        totals['files'] += 1
        if re.search(r'\.(apk|jks|keystore|p12|pfx|dex|so)$', relative, re.I):
            forbidden.append(relative)
        if any(pattern.search(actual) for pattern in SECRET_PATTERNS):
            findings.append(relative)

    if archive.name.endswith('.tar.gz'):
        with tarfile.open(archive, 'r:gz') as container:
            for member in container:
                kind = ('directory' if member.isdir() else 'symlink' if member.issym()
                        else 'file' if member.type in (tarfile.REGTYPE, tarfile.AREGTYPE) else 'unsupported')
                require(kind != 'unsupported', 'Hard link, device or other unsupported tar member')
                if kind == 'file':
                    with container.extractfile(member) as stream:
                        compare(member.name, False, kind, member.mode, member.size, stream.read)
                else:
                    compare(member.name, member.isdir(), kind, member.mode, member.size,
                            None, member.linkname if member.issym() else None)
    else:
        require(archive.name.endswith('.zip'), 'Unsupported source archive format')
        with zipfile.ZipFile(archive) as container:
            for member in container.infolist():
                # ZipInfo.filename silently truncates a raw name at NUL. Reject
                # that alias before comparing canonical paths or opening content.
                require(member.orig_filename == member.filename, 'ZIP raw filename was normalized')
                require(not (member.flag_bits & 1), 'Encrypted source ZIP')
                require(member.compress_type in (zipfile.ZIP_STORED, zipfile.ZIP_DEFLATED),
                        'Unsupported ZIP compression')
                directory = member.is_dir()
                if member.create_system == 0:
                    # git archive ZIP uses DOS defaults for nonexecutable regular
                    # files and directories; executable/symlink entries carry Unix
                    # modes. Accept only these exact default encodings.
                    require(member.external_attr == (0x10 if directory else 0),
                            'Ambiguous DOS ZIP attributes')
                    mode = (stat.S_IFDIR | 0o755) if directory else (stat.S_IFREG | 0o644)
                else:
                    require(member.create_system == 3, 'Unsupported ZIP mode origin')
                    mode = member.external_attr >> 16
                kind = ('directory' if stat.S_ISDIR(mode) else 'symlink' if stat.S_ISLNK(mode)
                        else 'file' if stat.S_ISREG(mode) else 'unsupported')
                require(kind != 'unsupported' and directory == (kind == 'directory'),
                        'ZIP file type differs from canonical path')
                if directory:
                    require(member.file_size == 0, 'ZIP directory has data')
                    compare(member.filename, True, kind, mode, 0, None)
                else:
                    with container.open(member) as stream:
                        compare(member.filename, False, kind, mode, member.file_size, stream.read)
    require(seen == set(git.tracked), 'Missing source files')
    require(not forbidden and not findings, 'Forbidden binary or high-confidence secret pattern')
    return dict(totals, unsafePaths=0, missingFiles=0, extraFiles=0,
                forbiddenBinaryExtensions=forbidden, highConfidenceSecretPatternPaths=findings)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--checkout', type=pathlib.Path, required=True)
    parser.add_argument('--output-directory', type=pathlib.Path, required=True)
    parser.add_argument('--expected-release-id', type=int, required=True)
    parser.add_argument('--expected-asset-id', type=int, required=True)
    parser.add_argument('--expected-sha256', required=True)
    parser.add_argument('--source', required=True)
    parser.add_argument('--tree', required=True)
    parser.add_argument('--version', default='3.8.6')
    args = parser.parse_args()
    configure(args.source, args.tree, args.version)
    out = args.output_directory.resolve()
    meta = json.loads((out / 'public-source-metadata.json').read_text())
    asset = validate_metadata(meta, args.expected_release_id, args.expected_asset_id,
                              args.expected_sha256)
    archive = out / asset['name']
    require(archive.is_file() and not archive.is_symlink(), 'Downloaded asset missing or symlinked')
    require(archive.stat().st_size == asset['size'], 'Downloaded size differs')
    digest = sha256_file(archive)
    require(digest == args.expected_sha256, 'Downloaded SHA-256 differs')
    git = GitBlobs(args.checkout.resolve())
    try:
        inventory = compare_archive(archive, git)
    finally:
        git.close()
    result = dict(status='PASS', sourceCommit=SOURCE, sourceTree=TREE,
                  releaseId=meta['releaseId'], publishedAtUtc=meta['publishedAt'],
                  tag=TAG, tagType='commit', tagPointsToExactSource=True,
                  releaseBranch=BRANCH, branchPointsToExactSourceAtReadback=True,
                  publishedAsset=asset['name'], publishedAssetId=asset['id'],
                  publicUrl=asset['url'], anonymousPublicDownload=True,
                  anonymousEvidence='Actual download receipt supplied and checked; verifier itself performs no network request',
                  sha256=digest, downloadedBytes=archive.stat().st_size,
                  githubAssetDigestAndSizeMatch=True, **inventory,
                  method='Every tracked path, blob byte and executable/symlink Git mode compared to exact frozen source; no extraction; independently supplied release/asset IDs and digest, public tag and branch metadata, anonymous receipt checked',
                  limits='Pattern scan is not a comprehensive secret/license audit. Existing source JARs/documentation ZIPs and public certificate remain byte-identical to source. Branch assertion describes this readback before documentation closeout. No physical KX11 verification.',
                  verifierSha256=sha256_file(pathlib.Path(__file__)))
    (out / 'source-publication-verification.json').write_text(json.dumps(result, indent=2) + '\n')
    print(json.dumps(result, indent=2))


if __name__ == '__main__':
    main()
