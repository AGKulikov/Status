"""Offline inspection of two preserved KX11 captures. No phone addresses or raw dumps in output."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import tarfile
import tempfile
import zipfile


def require(value, label):
    if not value:
        raise ValueError(label)


def body(dump, method):
    start = dump.index(b"] " + method.encode() + b":(")
    return dump[start:dump.index(b"      catches", start)]


def inspect(tools, root, bt_archive, cruise):
    data = {}
    hashes = {}
    for path in (bt_archive, cruise):
        with path.open('rb') as f:
            hashes[path.name] = hashlib.file_digest(f, 'sha256').hexdigest()
    targets = {"dumpsys_package_com.ts.dm.service.txt", "Bluetooth.apk",
               "ecarx.adaptapi.jar", "ts-dm-foundation-lib.jar"}
    with tarfile.open(bt_archive, 'r|gz') as archive:
        for entry in archive:
            name = Path(entry.name).name
            if name in targets and entry.isfile():
                require(name not in data and entry.size < 50000000, name)
                data[name] = archive.extractfile(entry).read()
    with zipfile.ZipFile(cruise) as z:
        member, = [name for name in z.namelist() if name.endswith('/ts-dm-service.apk')]
        data['ts-dm-service.apk'] = z.read(member)
    for name, blob in data.items():
        hashes[name] = hashlib.sha256(blob).hexdigest()
        (root / name).write_bytes(blob)

    def dex(name):
        return subprocess.check_output([tools / 'dexdump', '-d', root / name])

    manifest = subprocess.check_output([tools / 'aapt', 'dump', 'xmltree',
                                        root / 'ts-dm-service.apk', 'AndroidManifest.xml'])
    service = manifest.split(b'=".DeviceManagerService"', 1)[1][:750]
    require(b'="4.5.9.0"' in manifest and b'android:exported(0x01010010)=(type 0x12)0xffffffff' in service
            and b'com.ts.dm.action.DeviceManagerService' in service, 'DM service')
    package = data['dumpsys_package_com.ts.dm.service.txt']
    app = Path("app/src/main")
    source = app / "java/dezz/status/widget/phone"
    for perm in (b"car.permission.CHANGE_DM_STATE", b"car.permission.ACCESS_DM_STATE"):
        require(perm + b": prot=normal, INSTALLED" in package, perm)
        require(perm not in (app / 'AndroidManifest.xml').read_bytes(), 'recheck app permissions')

    dm = dex("ts-dm-service.apk")
    for action in ('connect', 'disconnect'):
        server = body(dm, 'com.ts.dm.service.d.' + action)
        require(b'car.permission.CHANGE_DM_STATE' in server, action)
        profile = body(dm, 'com.ts.dm.lib.btmanager.a.' + action + 'Profile')
        require(all(v in profile for v in (b'#int 5 ', b'#int 6 ', b'lib/devicemanager/a;.'
                    + action.encode() + b'Profile:(Ljava/lang/String;I)I')), action + 'Profile')
    api = dex("ecarx.adaptapi.jar")
    ext = "com.ecarx.xui.adaptapi.device.ext."
    for prefix in ('get', 'set'):
        music = body(api, ext + 'BtExtension.' + prefix + 'A2dpAutoRejectConnStatus')
        require(b'const/4 v0, #int 0' in music and b'return v0' in music
                and b'invoke-' not in music, prefix + ' A2DP stub')
        method = prefix + 'HfpAutoRejectConnStatus'
        hfp = body(api, ext + 'BtExtension.' + method)
        require(b'IEcarxBluetoothServiceExtension;.' + method.encode()
                + (b':(Z)Z' if prefix == 'set' else b':()Z') in hfp, method)
    for member, action in [('BtExtension.reqBtPair', b'requestConnect'),
                           ('A2dpExtension.reqA2dpConnect', b'requestConnect'),
                           ('A2dpExtension.reqA2dpDisconnect', b'requestDisConnect')]:
        require(b'PSDBluetoothManager;.' + action + b':(Ljava/lang/String;)Z' in body(api, ext + member), member)
    bt = dex("Bluetooth.apk")
    for cls in ('a2dpsink.A2dpSinkService', 'hfpclient.HeadsetClientService'):
        setter = body(bt, 'com.android.bluetooth.' + cls + '.setAutoRejectConnStatus')
        require(b'AutoRejectConnNative:(Z)Z' in setter, cls)
    foundation = dex('ts-dm-foundation-lib.jar')
    stack = (source / "PhoneConnectorController.java").read_bytes()
    sink = b'android.bluetooth.a2dp-sink.profile.action.CONNECTION_STATE_CHANGED'
    require(sink in foundation and sink not in stack, 'sink event')
    require(b'android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED' in stack
            and b'BluetoothProfile.A2DP)' in stack, 'Natro A2DP')
    hfp = b'android.bluetooth.headsetclient.profile.action.CONNECTION_STATE_CHANGED'
    require(hfp in stack and hfp in foundation, 'HFP event')
    require(b'getMethod("reqBtPair", String.class)' in
            (source / 'PhoneOemConnectionBridge.java').read_bytes(), 'Natro Classic request')
    return dict(sha256=hashes, dm_version="4.5.9.0", dm_profile_branches=[5, 6],
                dm_declared_permissions="normal", natro_manifest_requests_dm=False,
                adaptapi_hfp_reject="forwarded, boolean only", adaptapi_a2dp_reject="false stubs",
                bluetooth_apk_calls_native_reject=["A2DP Sink", "HFP Client"],
                natro_watches_sink_action=False, live_test=False)


if __name__ == '__main__':
    args = argparse.ArgumentParser()
    for arg in ('build_tools', 'bluetooth_tar', 'cruise_zip'):
        args.add_argument(arg, type=Path)
    p = args.parse_args()
    with tempfile.TemporaryDirectory() as tmp:
        result = inspect(p.build_tools, Path(tmp), p.bluetooth_tar, p.cruise_zip)
    print(json.dumps(result, indent=2, sort_keys=True))
