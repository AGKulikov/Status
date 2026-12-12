"""Offline branch replay for a fixed KX11 snapshot. Does not talk to Android or a phone."""
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys
import tarfile
import tempfile
import zipfile

HERE = Path(__file__).parent
FILES = {
    'BOOTCLASSPATH_framework.jar': 'f97f15765c2ff9ac6d4ffd9c30f42d7fb277bf5ccab1bac59fee1bc72ada99b6',
    'SYSTEMSERVERCLASSPATH_services.jar': '4dabfeb1740bb12544d86c668c3f32c204057133eef111f46114f5f20670b441',
    'Bluetooth.apk': 'e16dd214f4967d8870d54d08c6d8b483cbf68286dcbbb695605ccce6faf93f95',
    'ts-dm-foundation-lib.jar': '0d16660234e6eab5ed615155fafeb087dabb6618d87ba6fe8922826f5c338617'
}
LOCATIONS = {
    'app_rule':'1c3f28', 'client':'295e6c', 'enforce':'1eb1e4', 'who':'1e9c78',
    'permission':'1e9d70', 'ams':'258ff4', 'ams_rule':'258b08',
    'caller':'18ca44', 'binder':'1bc594', 'response':'1be8a0',
    'HFP':'1eb3a0', 'A2DP':'1957f0', 'dm':'0121d0',
    'HFP_write':'1e72f0', 'A2DP_write':'1932ac',
    'HFP_read':'1e7d08', 'A2DP_read':'1937b4',
    'HFP_reject':'29d4c4', 'A2DP_reject':'28ced8',
    'HFP_native':'1e7220', 'A2DP_native':'193264'
}


def need(condition, reason):
    if not condition:
        raise ValueError(reason)


def methods(dx, bluetooth, cruise):
    selected = {}
    locations = {v: k for k, v in LOCATIONS.items()}
    with tempfile.TemporaryDirectory() as tmp:
        folder = Path(tmp)
        with tarfile.open(bluetooth, 'r|gz') as archive:
            for entry in archive:
                name = Path(entry.name).name
                if name in FILES and entry.isfile():
                    need(entry.size < 50000000, name)
                    (folder / name).write_bytes(archive.extractfile(entry).read())
        with zipfile.ZipFile(cruise) as archive:
            for name in list(FILES)[:2]:
                path, = [s for s in archive.namelist() if s.endswith('/' + name)]
                (folder / name).write_bytes(archive.read(path))
        for name, digest in FILES.items():
            f = folder / name
            need(hashlib.sha256(f.read_bytes()).hexdigest() == digest, name)
            # Build Tools 36 rejects legacy field flags on framework.jar. Read-only disassembly.
            options = ['-j'] if name == 'BOOTCLASSPATH_framework.jar' else []
            active = None
            with subprocess.Popen([dx, *options, '-d', f], stdout=subprocess.PIPE) as proc:
                for line in proc.stdout:
                    if b'|[' in line:
                        key = re.search(rb'\|\[([a-f0-9]+)\] ', line)
                        if key:
                            active = locations.get(key[1].decode())
                            if active:
                                prefixes = {'app_rule':'android.app.ActivityManager.', 'client':'android.bluetooth.BluetoothDevice.',
                                            'enforce':'android.app.ContextImpl.', 'who':'android.app.ContextImpl.',
                                            'permission':'android.app.ContextImpl.', 'ams':'com.android.server.am.',
                                            'ams_rule':'com.android.server.am.', 'dm':'com.ts.car.dm.fsdk.',
                                            'HFP_reject':'android.bluetooth.BluetoothHeadsetClient.',
                                            'A2DP_reject':'android.bluetooth.BluetoothA2dpSink.'}
                                if prefixes.get(active, 'com.android.bluetooth.').encode() not in line:
                                    active = None
                                    continue
                                need(active not in selected, 'duplicate ' + active)
                                selected[active] = {}
                    elif active and b'      catches' in line:
                        active = None
                    elif active and b'|' in line:
                        match = re.search(rb'\|([a-f0-9]+): (.*)', line)
                        if match:
                            selected[active][int(match[1], 16)] = match[2].split(b' //')[0].decode()
                need(proc.wait() == 0, name)
    need(set(selected) == set(LOCATIONS), 'missing method')
    for key, token in [('client','IBluetooth;.setPairingConfirmation:'), ('enforce','checkCallingOrSelfPermission:'),
                       ('who','getCallingUid:'), ('permission','IActivityManager;.checkPermission:'),
                       ('ams','checkComponentPermission:'), ('ams_rule','ActivityManager;.checkComponentPermission:'),
                       ('HFP_reject','IBluetoothHeadsetClient;.setAutoRejectConnStatus:(Z)Z'),
                       ('A2DP_reject','IBluetoothA2dpSink;.setAutoRejectConnStatus:(Z)Z'),
                       ('HFP_native','setAutoRejectConnNative:(Z)Z'), ('A2DP_native','AutoRejectConnNative:(Z)Z')]:
        need(any(token in op for op in selected[key].values()), key)
    return selected


def run(program, calls, fields=None, **values):
    """Interpret only the instruction subset reached in these pinned methods.
    All external calls and object fields are fixtures. Unknown operations stop the replay.
    """
    fields = fields or {}
    pcs = list(program)
    pc, last = 0, None
    for _ in range(120):
        line = program[pc]
        op, _, arg = line.partition(' ')
        dest = arg.split(', ')[0]
        if op == 'return':
            return values[dest]
        if op == 'goto':
            pc = int(arg, 16)
            continue
        if op.startswith('if-'):
            args = arg.split(', ')
            a = values[args[0]]
            b = 0 if len(args) == 2 else values[args[1]]
            relation = op[3:].rstrip('z')
            if {'eq': a == b, 'ne': a != b, 'lt': a < b, 'gt': a > b}[relation]:
                pc = int(args[-1], 16)
                continue
        elif op.startswith('invoke-'):
            method = arg.split(';.')[1].split(':')[0]
            if method in ('<init>', 'append', 'toString', 'd', 'e', 'w', 'logw'):
                last = 1  # logging only
            else:
                names = re.search(r'\{(.*?)\}', arg)[1]
                regs = names.split(', ') if names else []
                last = calls[method](*(values[x] for x in regs))
        elif op.startswith('move-result'):
            values[dest] = last
        elif op.startswith('const/'):
            values[dest] = int(arg.split('#int ')[1])
        elif op in ('new-instance', 'const-string', 'iget-object', 'sget-object'):
            values[dest] = 1  # non-null fixture
        elif op == 'sget':
            values[dest] = fields[arg.split(';.')[1].split(':')[0]]
        else:
            raise ValueError(line)
        pc = pcs[pcs.index(pc) + 1]
    raise ValueError('unexpected loop')


def pairing(p, uid=0, foreground=0, service=1, properties=1, bond=11, choice=1, native=1, grant=-1):
    events = []
    def permission(*_):
        rc = run(p['app_rule'], dict(getAppId=lambda n:n % 100000, isIsolated=lambda n:0,
                 getPackageManager=lambda:1, checkUidPermission=lambda *_:grant),
                 v4=1, v5=uid, v6=-1, v7=1)
        if rc != 0:
            raise PermissionError
    def reply(_service, phone, decision):
        def native_reply(_instance, _device, _variant, action, _pin):
            events.append(action)
            return native
        return run(p['response'], dict(enforceCallingOrSelfPermission=permission,
                   getDeviceProperties=lambda *_:properties, getBondState=lambda _:bond,
                   getAddress=lambda _:1, getBytesFromAddress=lambda _:1, sspReplyNative=native_reply),
                   v4=1, v5=phone, v6=decision)
    def caller():
        return run(p['caller'], dict(getCallingUserId=lambda:uid // 100000, getCallingUid=lambda:uid),
                   dict(sForegroundUserId=foreground, sSystemUiUid=10007))
    try:
        result = run(p['binder'], dict(checkCaller=caller, getService=lambda _:service,
                     setPairingConfirmation=reply), v3=1, v4=1, v5=choice)
    except PermissionError:
        result = 'denied'
    return [result, events]


def profile(p, role, priority, bond):
    return run(p[role], dict(getAdapterService=lambda:1, getPriority=lambda *_:priority,
               getBondState=lambda _:bond), v4=1, v5=1)


def preferences(p, role, store, phone, value=None, write_ok=True):
    def put(_resolver, key, n):
        if write_ok:
            store[key] = n
        return int(write_ok)
    return run(p[role + ('_read' if value is None else '_write')],
               dict(enforceCallingOrSelfPermission=lambda *_:None, getContentResolver=lambda _:1,
                    getAddress=lambda n:n, getBluetoothHeadsetPriorityKey=lambda n:('HFP', n),
                    getBluetoothA2dpSrcPriorityKey=lambda n:('A2DP', n), putInt=put,
                    getInt=lambda _, key, default:store.get(key, default)),
               v3=1, v4=phone if value is not None else 1, v5=value if value is not None else phone)


def check(p):
    cases = [('root_foreground_0', {}, [1,[1]]),
             ('root_other_foreground', dict(foreground=10), [0,[]]),
             ('ordinary_no_grant', dict(uid=10123), ['denied',[]]),
             ('shell_without_grant', dict(uid=2000), ['denied',[]]),
             ('shell_with_grant_fixture', dict(uid=2000,grant=0), [1,[1]]),
             ('system', dict(uid=1000), [1,[1]]),
             ('service_absent', dict(service=0), [0,[]]),
             ('no_device', dict(properties=0), [0,[]]),
             ('not_pairing', dict(bond=10), [0,[]]),
             ('already_paired', dict(bond=12), [0,[]]),
             ('user_declined', dict(choice=0), [1,[0]]),
             ('native_failed', dict(native=0), [0,[1]])]
    pairs = {}
    for name, options, expected in cases:
        pairs[name] = pairing(p, **options)
        need(pairs[name] == expected, name)
    grid = []
    profiles = ['HFP','A2DP']
    for role in profiles:
        for bond in (10, 11, 12):
            values = [profile(p,role,q,bond) for q in (-1,0,100)]
            need(values == [int(bond != 10),0,1], role)
            grid.append(dict(profile=role, bond=bond, admitted=values))
    memories = []
    for role in profiles:
        other = profiles[1 - profiles.index(role)]
        store = {}
        def read(r=role, phone=1):
            return preferences(p, r, store, phone)
        def write(n, ok=True):
            return preferences(p, role, store, 1, n, ok)
        write(0)
        need((read(), read(other), read(role,2)) == (0,-1,-1), 'isolated preference')
        def reconnect(enabled, ok):
            calls = []
            def set_preference(_svc, _phone, n):
                calls.append(n)
                return write(n, ok)
            def connect(*_):
                calls.append('connect')
                return profile(p,role,read(),12)  # substitute the priority gate only
            result = run(p['dm'], dict(isEnabled=lambda _:enabled, setPriority=set_preference,
                         connect=connect), v3=1, v4=1)
            return [result,calls,read()]
        need(reconnect(0,True) == [0,[],0], 'disabled profile')
        need(write(100,False) == 1 and read() == 0, 'write reply versus readback')
        failed = reconnect(1,False)
        allowed = reconnect(1,True)
        need(failed == [0,[100,'connect'],0] and allowed == [1,[100,'connect'],100], role)
        memories.append(dict(role=role, isolated=True, setter_true_after_failed_write=True,
                             dm_failed_storage=failed, dm_working_storage=allowed))
    return dict(sha256=FILES, offsets=LOCATIONS, pairing_result_and_native_choices=pairs,
                priority_columns=[-1,0,100], incoming=grid, settings=memories, live_radio=False)


if __name__ == '__main__':
    print(json.dumps(check(methods(*sys.argv[1:])), indent=2))
