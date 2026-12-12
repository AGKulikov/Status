"""Optional supplement to profile_priority.py, with the same three arguments."""
import hashlib
import json
from pathlib import Path
import subprocess
import sys
import tarfile
import tempfile
import zipfile


def audit(dx, bluetooth, cruise):
    results = {}
    with tempfile.TemporaryDirectory() as td:
        root = Path(td)
        xc = root / 'XCSettings2.apk'
        car = root / 'CarService.apk'
        with tarfile.open(bluetooth, 'r|gz') as archive:
            for entry in archive:
                if entry.name.endswith('/XCSettings2.apk') and entry.isfile():
                    xc.write_bytes(archive.extractfile(entry).read())
                    break
        with zipfile.ZipFile(cruise) as z:
            path, = [s for s in z.namelist() if s.endswith('/CarService.apk')]
            car.write_bytes(z.read(path))

        def check(off, method, *ordered):
            start = dump.index(('|[' + off + '] ' + method + ':(').encode())
            body = dump[start:dump.index(b'      catches', start)]
            results[off] = method
            pos = 0
            for piece in ordered:
                pos = body.index(piece.encode(), pos) + len(piece)

        dump = subprocess.check_output([dx, '-d', xc])
        results[xc.name] = hashlib.sha256(xc.read_bytes()).hexdigest()
        proxy = 'ecarx.settings.proxy.branch.BluetoothProxy'
        check('504c08', 'ecarx.settings.ui.connect.bluetooth.BTDeviceListFrag$AvailableDeviceListAdapter.startBound',
              'BREAK_BT_AUTO_CONNECTION', 'sendBroadcast:', 'isHeadsetBondedMax:', 'hasBondingItem:', 'reqPair:')
        check('3d1e84', proxy + '.isHeadsetBondedMax', 'queryDbOrder:', 'size:', '#int 8 ', 'if-lt')
        check('3d2b24', proxy + '.queryDbOrder', 'getBondedDevices:', 'getCachedDevicesCopyMap:')
        check('3d2128', proxy + '.reqPair', 'stopScanning:', 'findDevice:', 'BondTimeOutRunnable;.<init>',
              '#int 20000 ', 'postDelayed:', 'startPairing:')
        check('3d1720', proxy + '$BondTimeOutRunnable.run', 'onBondError:', 'onPairDeviceChanged:')
        screen = 'ecarx.settings.ui.connect.bluetooth.BtPairingListFragment'
        check('507248', screen + '.onStart', 'PAIRING_REQUEST', 'registerReceiver:')
        check('507314', screen + '.onStop', 'unregisterReceiver:')
        check('506388', screen + '$6.onReceive', 'BOND_STATE_CHANGED', 'PAIRING_REQUEST',
              'extra.BOND_STATE', 'sendMessage:', 'getParcelableExtra:', 'access$1302:', 'PAIRING_KEY')
        check('5064e4', screen + '.access$1302', 'iput-object', 'mBluetoothDevice:')
        check('507130', screen + '.onBondStatusChange', '#int 12 ', '#int 10 ', 'dismiss:', 'dismiss:')
        check('507438', screen + '.setPairingConfirmation', 'mBluetoothDevice:', 'setPairingConfirmation:(Z)Z')
        check('507388', screen + '.preCheck', 'haveCpConnectDevice:', 'showCpConnectedDialog:', 'surePinCodeDialog:')
        check('5075a0', screen + '.surePinCodeDialog', '#int 6 ', 'setLeftButton:', 'setRightButton:', 'show:')
        dump = subprocess.check_output([dx, '-d', car])
        results[car.name] = hashlib.sha256(car.read_bytes()).hexdigest()
        policy = 'com.android.car.BluetoothDeviceConnectionPolicy'
        check('1e366c', policy + '.setupBluetoothEventsIntentFilterLocked', 'action.UUID', 'BREAK_BT_AUTO_CONNECTION')
        check('1e048c', policy + '$BluetoothBroadcastReceiver.onReceive', 'BOND_STATE_CHANGED',
              'mBreakConnection.set(false)', 'BREAK_BT_AUTO_CONNECTION', 'access$500:', 'access$300:',
              'RESUME_BT_AUTO_CONNECTION', 'access$1100:', 'PAIRING_REQUEST', 'access$500:', 'access$300:')
        check('1e2b44', policy + '.access$500', 'Stop_AutoReconnectionTimerTask:')
        check('1e2ab4', policy + '.access$1100', 'Restart_AutoReconnectionTimerTask:')
        check('1e18d4', policy + '.findDeviceToConnect', 'const/4 v1, #int 0', 'mBreakConnection:',
              '{v3, v1}', 'getAndSet:', 'return v1')
    return results


if __name__ == '__main__':
    print(json.dumps(audit(*sys.argv[1:]), ensure_ascii=False, indent=2))
