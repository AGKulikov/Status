"""Reproduce the sequence of Android system events without returning device identifiers.
Pass six original KX11_Bluetooth_Collect_*.tar.gz files (or extracted metadata directories).
No extraction, HCI access, saved keys, addresses, notification bodies or original log text in output.
"""
from pathlib import Path
import re
import sys
import tarfile

DUMP = 'dumpsys_bluetooth_manager.txt'
LOG = 'logcat_bluetooth_slice.txt'


def metadata(path):
    if path.is_dir():
        return {k:(path/k).read_text(errors='replace') for k in (DUMP, LOG)}
    found = {}
    with tarfile.open(path, 'r|gz') as archive:
        for member in archive:
            leaf = Path(member.name).name
            if (not member.isfile() or not member.name.endswith('/DIAGNOSTICS/'+leaf)
                    or leaf not in (DUMP, LOG)):
                continue
            if leaf in found or member.size > 100_000_000:
                raise ValueError('unexpected metadata')
            found[leaf] = archive.extractfile(member).read().decode(errors='replace')
    return found


def span(heading, events):
    if events:
        print(heading, ' '.join('#%d@%s' % (n, t) for n, t in events))


def report(path):
    data = metadata(path)
    lines = data[LOG].splitlines()
    types = re.findall(r'(?i)\[\s*(BR/EDR|LE|DUAL)\s*\]\s*iphone', data[DUMP])
    print(path.name.split('_')[-1].split('.')[0], len(lines), 'iPhone label types', types)
    checks = [
        ('client6 onConnected', r'\bonConnected\b.*\bclientIf=6\b'),
        ('client6 onDisconnected', r'\bonDisconnected\b.*\bclientIf=6\b'),
        ('bond started', r'BondStateMachine.*\bBOND_NONE\b.*\bBOND_BONDING\b'),
        ('bond failed or cancelled', r'BondStateMachine.*\bBOND_BONDING\b.*\bBOND_NONE\b'),
        ('pairing confirmed', r'\bsetPairingConfirmation\b.*\baccept=true\b'),
        ('bond complete', r'BondStateMachine.*\bBOND_BONDING\b.*\bBOND_BONDED\b'),
        ('clear success', r'\bbtm_ble_clear_resolving_list_complete\b.*\bstatus\s*=\s*0\b'),
        ('add success', r'\bbtm_ble_add_resolving_list_entry_complete\b.*\bstatus\s*=\s*0\b'),
        ('read success', r'\bbtm_ble_read_resolving_list_entry_complete\b.*\bstatus\s*=\s*0\b'),
        ('package replacement', r'\b(?:MY_)?PACKAGE_REPLACED\b'),
    ]
    for label, check in checks:
        match = re.compile(check).search
        span(label, [(i, s[:18]) for i, s in enumerate(lines, 1)
                     if re.match(r'^\d\d-\d\d \d\d:\d\d:\d\d[.]\d{3}', s) and match(s)])


if __name__ == '__main__':
    for filename in sorted(sys.argv[1:], key=lambda f: Path(f).name):
        report(Path(filename))
