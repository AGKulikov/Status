#!/usr/bin/env python3
"""Targeted API 28 tests. Never package an APK or use release credentials."""
import json
import os
import subprocess
from pathlib import Path
import shutil
from route import generate
from xml.etree import ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
FOCUS = """instrument.Kx11ScreensTest
launcher.Kx11HomeCaptureTest
hud.Kx11HudCaptureTest
instrument.Kx11ClusterCaptureTest
instrument.InstrumentWakeRecoveryTest
instrument.InstrumentPanelLaunchCoordinatorTest
instrument.InstrumentColdWindowQueryTest
instrument.InstrumentPanelTaskLauncherTest
instrument.InstrumentServiceModeCloseTest
instrument.InstrumentPresentationTest
launcher.PassengerHomeOverlayTest
launcher.HomeTopBarPolicyTest
DriverHomeWindowTest
navigation.HomeWindowWireTest
navigation.HudFixedCardTest
hud.HudDisplaySelectorTest
hud.HudViewportPolicyTest
hud.StockManeuverCardRowsTest
servicemode.ServiceModeBatchTest
servicemode.ServiceResumeTest
systemui.SystemStatusBarServiceModeTest
phone.transport.v2.AncsConsumerCoreV2Test
phone.transport.v2.AncsRegisteredRecoveryV2Test""".split()
CLASSES = ['dezz.status.widget.'+name for name in FOCUS]
SCREENS = {'independentRoutesOnOneBoot', 'passengerSleepAndDimRemovalNeverRedirectHud',
           'hudWritesOnlyItsPlaneOverLiveCluster'}


def read_results(directory):
    passed = {}
    for name in CLASSES:
        root = ET.parse(directory / ('TEST-' + name + '.xml')).getroot()
        tests = root.findall('testcase')
        methods = {node.attrib['name'] for node in tests}
        if (not tests or len(methods) != len(tests) or int(root.attrib['tests']) != len(tests)
                or root.attrib['name'] != name or any(int(root.attrib[k]) for k in ('failures','errors','skipped'))
                or any(t.get('classname') != name or list(t) for t in tests)):
            raise ValueError('Failed, missing, duplicate or skipped tests in ' + name)
        passed[name] = sorted(methods)
    if not SCREENS.issubset(passed[CLASSES[0]]):
        raise ValueError('Missing required multi-display test')
    return passed


def main():
    os.chdir(ROOT)
    target = ROOT / 'build/kx11/android'
    if target.exists():
        shutil.rmtree(target)
    target.mkdir(parents=True)
    samples = generate(target)
    summary = target / 'android.json'
    frame = target / 'display-2.png'
    env = dict(os.environ, KX11_FRAMES=str(target))
    if not env.get('VERSION_NAME') and not env.get('VERSION_CODE'):
        manifests = [json.loads(p.read_text()) for p in ROOT.glob('tools/release[0-9]*/inputs.json')]
        meta = max((m for m in manifests if 'natroVersionCode' in m and 'version' in m),
                   key=lambda m: int(m['natroVersionCode']))
        env.update(VERSION_NAME=meta['version'], VERSION_CODE=str(meta['natroVersionCode']))
    if not env.get('VERSION_NAME') or not env.get('VERSION_CODE'):
        raise ValueError('Set VERSION_NAME and VERSION_CODE together')
    print('Testing', env['VERSION_NAME'], env['VERSION_CODE'], flush=True)
    # UI and state tests never load the native iPhone renewal libraries. No app assembly here.
    cmd = ['./gradlew', ':app:testGeelyDebugUnitTest', '-x', ':app:prepareNatroRenewal',
           '--no-daemon', '--no-configuration-cache', '--max-workers=2', '--rerun-tasks']
    for name in CLASSES:
        cmd.extend(['--tests', name])
    subprocess.run(cmd, env=env, check=True)
    results = read_results(ROOT / 'app/build/test-results/testGeelyDebugUnitTest')
    if not frame.read_bytes().startswith(b'\x89PNG\r\n\x1a\n'):
        raise ValueError('Missing composite frame')
    homes = [f'{name}{suffix}.png' for name in ('main','passenger')
             for suffix in ['']+['-'+str(t) for t in range(10,341,10)]]
    for file in ['main-shell.png',*homes]+[f'{layer}/{row[0]}.png' for layer in ('dim','hud') for row in samples]:
        png = target/file
        with png.open('rb') as stream:
            header = stream.read(24)
        size = (int.from_bytes(header[16:20],'big'), int.from_bytes(header[20:24],'big'))
        expected = (728,190) if file.startswith('hud/') else (1760,720) if file.startswith('main') else (1920,720)
        if header[:8]!=b'\x89PNG\r\n\x1a\n' or size!=expected:
            raise ValueError(f'Invalid recording {file} {size}')
    count = sum(map(len,results.values()))
    commit = subprocess.check_output(['git','rev-parse','HEAD'],text=True).strip()
    summary.write_text(json.dumps(dict(commit=commit, version=env['VERSION_NAME'], code=env['VERSION_CODE'],
                                       passed=count, classes=results, physical=False, samples=len(samples), meters=5000), indent=2)+'\n')
    print('KX11 Android PASS', count, 'tests in',len(results),'classes')
    if os.environ.get('GITHUB_STEP_SUMMARY'):
        with open(os.environ['GITHUB_STEP_SUMMARY'],'a') as out:
            print(f'### KX11 · Android 9 · {count} passed\n',file=out)
            print('Robolectric and native Canvas. Synthetic HUD fill over the Natro cluster. No device or APK.\n',file=out)
            for name, methods in results.items():
                print(f'- {name.rsplit(".",1)[1]} · {len(methods)}',file=out)


if __name__ == '__main__':
    main()
