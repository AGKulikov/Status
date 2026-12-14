#!/usr/bin/env python3
"""Verify unchanged Helper 71 sources and an unsigned physical-iPhone package.

This tool does not sign or install an application. SideStore supplies the
user's provisioning profile and Apple-authorized signature on the device.
"""

import argparse
import hashlib
import json
import os
import plistlib
from pathlib import Path, PurePosixPath
import struct
import subprocess
import zipfile


ARCHIVE_SHA256 = '25e4497ea58dff864b906bd748c0d76ec2b12f08ef3e92db4e3e0f84f312dc5a'
SOURCE_DIGEST = 'f4c402cbc47829b0194bf8563a62c9613121152f86909e2f4e11a3d4e2d0f3d7'
APP_ID = 'ru.natro.kx11ancshelper'
APP_NAME = 'KX11ANCSHelper.app'
EXTENSION_NAME = 'NatroLiveActivityExtension.appex'


def require(condition, message):
    if not condition:
        raise ValueError(message)


def sha256(data):
    return hashlib.sha256(data).hexdigest()


def write_report(path, report):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(report, ensure_ascii=False, indent=2) + '\n')


def git(*args):
    return subprocess.check_output(['git', *args], text=True).strip()


def verify_source(args):
    source = args.source.resolve()
    inventory = []
    for path in sorted(source.rglob('*'), key=lambda item: item.relative_to(source).as_posix()):
        require(not path.is_symlink(), f'Unexpected source symlink: {path}')
        if path.is_file():
            data = path.read_bytes()
            inventory.append({'path': path.relative_to(source).as_posix(),
                              'sha256': sha256(data), 'size': len(data)})
    digest_text = ''.join(f"{item['sha256']}  {item['path']}\n" for item in inventory)
    digest = sha256(digest_text.encode())
    require(len(inventory) == 51, 'Helper archive must contain exactly 51 files')
    require(sum(item['size'] for item in inventory) == 950914,
            'Helper source byte count differs from the verified archive')
    require(digest == SOURCE_DIGEST, 'Source contents differ from the original Helper 71 archive')
    source_relative = source.relative_to(Path(git('rev-parse', '--show-toplevel'))).as_posix()
    subprocess.run(['git', 'diff', '--exit-code', 'HEAD', '--', source_relative], check=True)
    report = {
        'status': 'PASS',
        'source_commit': git('rev-parse', 'HEAD'),
        'repository_tree': git('rev-parse', 'HEAD^{tree}'),
        'helper_source_path': source_relative,
        'helper_source_tree': git('rev-parse', f'HEAD:{source_relative}'),
        'source_archive': 'Natro-Helper-71-Xcode.zip',
        'source_archive_sha256': ARCHIVE_SHA256,
        'archive_hash_verification': 'Original archive verified before import; exact file inventory verified in CI',
        'source_digest_sha256': digest,
        'source_digest_format': 'SHA256 + two ASCII spaces + POSIX relative path + newline, sorted by path',
        'files': inventory,
        'github_run_id': os.environ.get('GITHUB_RUN_ID'),
        'github_run_attempt': os.environ.get('GITHUB_RUN_ATTEMPT'),
        'signing': 'NOT_PERFORMED',
        'physical_device_test': 'OPEN',
    }
    write_report(args.report, report)
    print(f'SOURCE PASS: {len(inventory)} unchanged files; Helper tree {report["helper_source_tree"]}')


def inspect_macho(data, label):
    require(len(data) >= 32, f'{label}: truncated Mach-O header')
    header = struct.unpack_from('<8I', data, 0)
    magic, cpu, subtype, filetype, ncmds, sizeofcmds, flags, reserved = header
    require(magic == 0xFEEDFACF, f'{label}: expected thin 64-bit Mach-O')
    require(cpu == 0x0100000C, f'{label}: not arm64')
    require(filetype == 2, f'{label}: not a Mach-O executable')
    require(0 < ncmds < 1024 and 32 + sizeofcmds <= len(data), f'{label}: invalid load-command bounds')
    offset, platforms, cryptids = 32, [], []
    for _ in range(ncmds):
        require(offset + 8 <= 32 + sizeofcmds, f'{label}: truncated command')
        cmd, size = struct.unpack_from('<2I', data, offset)
        require(size >= 8 and offset + size <= 32 + sizeofcmds, f'{label}: invalid command size')
        if cmd == 0x32:  # LC_BUILD_VERSION
            require(size >= 24, f'{label}: truncated build-version command')
            platforms.append(struct.unpack_from('<I', data, offset + 8)[0])
        elif cmd == 0x25:  # LC_VERSION_MIN_IPHONEOS
            platforms.append(2)
        elif cmd in (0x21, 0x2C):  # LC_ENCRYPTION_INFO / LC_ENCRYPTION_INFO_64
            require(size >= 20, f'{label}: truncated encryption command')
            cryptids.append(struct.unpack_from('<I', data, offset + 16)[0])
        offset += size
    require(platforms and set(platforms) == {2}, f'{label}: not an iOS device executable: {platforms}')
    require(all(value == 0 for value in cryptids), f'{label}: encrypted executable cannot be re-signed')
    return {'cpu': 'arm64', 'cpu_subtype': subtype, 'platform': 'iOS device',
            'encryption_cryptids': cryptids, 'sha256': sha256(data), 'size': len(data)}


def inspect_bundle(read_bytes, is_executable, root, extension=False):
    info = plistlib.loads(read_bytes(root + '/Info.plist'))
    expected_id = APP_ID + ('.liveactivity' if extension else '')
    require(info.get('CFBundleIdentifier') == expected_id, f'{root}: wrong bundle identifier')
    require(info.get('CFBundleShortVersionString') == '71.0', f'{root}: wrong marketing version')
    require(str(info.get('CFBundleVersion')) == '71', f'{root}: wrong build number')
    require(info.get('CFBundleSupportedPlatforms') == ['iPhoneOS'], f'{root}: not an iPhoneOS bundle')
    require(info.get('DTPlatformName') == 'iphoneos', f'{root}: platform differs from iphoneos')
    expected_minimum = '16.2' if extension else '14.0'
    require(info.get('MinimumOSVersion') == expected_minimum, f'{root}: deployment target changed')
    executable = info.get('CFBundleExecutable')
    require(isinstance(executable, str) and '/' not in executable and executable not in ('', '.', '..'),
            f'{root}: invalid executable name')
    binary = root + '/' + executable
    require(is_executable(binary), f'{root}: executable mode bit missing')
    if extension:
        require(info.get('NSExtension', {}).get('NSExtensionPointIdentifier') == 'com.apple.widgetkit-extension',
                'Live Activity widget extension is missing or changed')
    else:
        require(set(info.get('UIBackgroundModes', [])) == {'bluetooth-central', 'bluetooth-peripheral'},
                'Bluetooth background modes changed')
        require(info.get('NSSupportsLiveActivities') is True, 'Live Activity support is missing')
        require(bool(info.get('NSBluetoothAlwaysUsageDescription')), 'Bluetooth usage explanation is missing')
        require(1 in info.get('UIDeviceFamily', []), 'Bundle does not support iPhone')
    return {'bundle_id': expected_id, 'version': '71.0', 'build': '71',
            'minimum_ios': expected_minimum, 'executable': binary,
            'binary': inspect_macho(read_bytes(binary), binary)}


def verify_package(args):
    app = args.app.resolve()
    require(app.is_dir() and app.name == APP_NAME, 'Expected built KX11ANCSHelper.app')
    require(not list(app.rglob('embedded.mobileprovision')), 'Unexpected provisioning profile in unsigned build')
    source_report = json.loads(args.source_report.read_text())
    require(source_report.get('status') == 'PASS' and source_report.get('source_digest_sha256') == SOURCE_DIGEST,
            'Missing or mismatching exact-source verification')
    app_prefix = 'Payload/' + APP_NAME
    extension_prefix = app_prefix + '/PlugIns/' + EXTENSION_NAME
    args.ipa.parent.mkdir(parents=True, exist_ok=True)
    temporary = args.ipa.with_suffix('.ipa.partial')
    with zipfile.ZipFile(temporary, 'w', compression=zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
        archive.writestr('Payload/', b'')
        archive.write(app, app_prefix)
        for path in sorted(app.rglob('*')):
            require(not path.is_symlink(), f'Unexpected bundle symlink; review packaging explicitly: {path}')
            archive.write(path, app_prefix + '/' + path.relative_to(app).as_posix())
    with zipfile.ZipFile(temporary) as archive:
        require(archive.testzip() is None, 'IPA ZIP CRC check failed')
        names = archive.namelist()
        require(len(names) == len(set(names)), 'Duplicate IPA ZIP paths')
        for name in names:
            parts = PurePosixPath(name).parts
            require(parts and parts[0] == 'Payload' and '..' not in parts and not name.startswith('/'),
                    f'Unsafe IPA ZIP path: {name}')
        require(all(not name.endswith('embedded.mobileprovision') for name in names),
                'IPA unexpectedly contains a provisioning profile')
        is_executable = lambda name: bool((archive.getinfo(name).external_attr >> 16) & 0o111)
        app_report = inspect_bundle(archive.read, is_executable, app_prefix)
        extension_report = inspect_bundle(archive.read, is_executable, extension_prefix, extension=True)
        require(app_report['binary']['sha256'] == sha256((app / Path(app_report['executable']).name).read_bytes()),
                'Packaged app executable differs from the build product')
        extension_binary = app / 'PlugIns' / EXTENSION_NAME / Path(extension_report['executable']).name
        require(extension_report['binary']['sha256'] == sha256(extension_binary.read_bytes()),
                'Packaged extension executable differs from the build product')
        file_count = sum(not entry.is_dir() for entry in archive.infolist())
    os.replace(temporary, args.ipa)
    report = {
        'status': 'PASS', 'artifact_name': args.ipa.name, 'artifact_size': args.ipa.stat().st_size,
        'artifact_sha256': sha256(args.ipa.read_bytes()), 'zip_crc': 'PASS', 'zip_file_count': file_count,
        'source_commit': source_report['source_commit'], 'helper_source_tree': source_report['helper_source_tree'],
        'source_archive_sha256': ARCHIVE_SHA256, 'source_digest_sha256': SOURCE_DIGEST,
        'app': app_report, 'live_activity_extension': extension_report,
        'provisioning_profile': 'ABSENT', 'apple_authorized_signing': 'NOT_PERFORMED',
        'required_next_step': 'SideStore must sign the IPA with the user Apple Account before installation',
        'physical_installation': 'OPEN', 'bluetooth_and_live_activity_field_test': 'OPEN',
    }
    write_report(args.report, report)
    checksums = args.ipa.parent / 'SHA256SUMS.txt'
    checksums.write_text(''.join(f'{sha256(path.read_bytes())}  {path.name}\n'
                                for path in [args.ipa, args.report, args.source_report]))
    print(f'IPA PASS: {args.ipa.name}; arm64 iPhoneOS app and widget; SHA256 {report["artifact_sha256"]}')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    subparsers = parser.add_subparsers(dest='command', required=True)
    source = subparsers.add_parser('source')
    source.add_argument('--source', type=Path, required=True)
    source.add_argument('--report', type=Path, required=True)
    source.set_defaults(function=verify_source)
    package = subparsers.add_parser('package')
    package.add_argument('--app', type=Path, required=True)
    package.add_argument('--ipa', type=Path, required=True)
    package.add_argument('--source-report', type=Path, required=True)
    package.add_argument('--report', type=Path, required=True)
    package.set_defaults(function=verify_package)
    args = parser.parse_args()
    args.function(args)


if __name__ == '__main__':
    main()
