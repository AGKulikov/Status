#!/usr/bin/env python3
"""Offline structural verification of the staged IPA. macOS CI checks codesign separately."""
import argparse
import hashlib
import plistlib
import re
import stat
import struct
import zipfile
from pathlib import Path, PurePosixPath

APP = 'ru.natro.kx11ancshelper'
ROOT = 'Payload/KX11ANCSHelper.app'
EXPECTED = {
    ROOT: APP,
    ROOT + '/PlugIns/NatroFiles.appex': APP + '.fileprovider',
    ROOT + '/PlugIns/NatroLiveActivityExtension.appex': APP + '.liveactivity',
}


def verify(archive, sha=None):
    if not __debug__:
        raise RuntimeError('Run without Python optimization to enable assertions')
    digest = hashlib.sha256(archive.read_bytes()).hexdigest()
    if sha:
        assert sha == digest, 'SHA-256 mismatch'
    with zipfile.ZipFile(archive) as ipa:
        assert ipa.testzip() is None
        names = ipa.namelist()
        assert len(names) == len(set(names))
        for item in names:
            p = PurePosixPath(item)
            assert item.startswith("Payload/") and ".." not in p.parts and "\\" not in item
            assert not item.endswith(('.mobileprovision', '.p12', '.pem', '.key'))
        bundles = {name[:-11] for name in names if name.endswith(('.app/Info.plist', '.appex/Info.plist'))}
        assert bundles == set(EXPECTED), bundles
        for folder, ident in EXPECTED.items():
            info = plistlib.loads(ipa.read(folder + '/Info.plist'))
            assert info['CFBundleIdentifier'] == ident
            assert info['CFBundleShortVersionString'] == '76.0'
            assert info['CFBundleVersion'] == '76.2'
            exe = info['CFBundleExecutable']
            assert exe == PurePosixPath(folder).stem
            assert (ipa.getinfo(folder + '/' + exe).external_attr >> 16) & stat.S_IXUSR
            assert folder + '/_CodeSignature/CodeResources' in names
            binary = ipa.read(folder + '/' + exe)
            magic, cpu = struct.unpack_from('<II', binary)
            assert magic == 0xfeedfacf and cpu == 0x100000c
            if ident == APP:
                assert info['NSLocalNetworkUsageDescription']
            elif ident.endswith('.fileprovider'):
                ext = info['NSExtension']
                assert ext['NSExtensionPointIdentifier'] == 'com.apple.fileprovider-nonui'
                assert ext['NSExtensionPrincipalClass'] == 'NatroFiles.DriveProvider'
            else:
                assert info['NSExtension']['NSExtensionPointIdentifier'] == 'com.apple.widgetkit-extension'
            print('Archive metadata, executable and code resources present:', ident)
    print(digest, archive.name)


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('ipa', type=Path)
    parser.add_argument('--sha256', help='64 hex characters, e.g. from the macOS build log')
    parser.add_argument('--commit', help='expected workflow commit, requires extracted artifact siblings')
    parser.add_argument('--tree', help='expected Helper tree, requires extracted artifact siblings')
    args = parser.parse_args()
    base = args.ipa.parent
    for value, filename in [(args.commit, 'source-commit.txt'), (args.tree, 'helper-tree.txt')]:
        if value:
            assert re.fullmatch('[0-9a-f]{40}', value)
            assert (base / filename).read_text().strip() == value
    checksum = base / 'SHA256SUMS'
    expected = args.sha256 or (checksum.read_text().split()[0] if checksum.is_file() else None)
    verify(args.ipa, expected)
