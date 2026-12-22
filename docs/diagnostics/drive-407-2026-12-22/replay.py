# SPDX-License-Identifier: GPL-3.0-or-later
"""Reproduce the interrupted read in 4.0.7 with no Android, network or vehicle calls."""
from pathlib import Path
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[3]
BASE = 'app/src/{}/java/dezz/status/widget/'
REV = 'd19ea2291abd7b9ca2141dab52e93496bb137a44'


def source(file, kind='main'):
    return subprocess.check_output(
        ['git', 'show', REV + ':' + BASE.format(kind) + file + '.java'], cwd=ROOT, text=True)


# Retain the original test scheduler and fake host. No JUnit runner is needed.
test = source('instrument/InstrumentWakeRecoveryTest', 'test')
host = test[:test.index('    @Test public void')].replace('import org.junit.Test;', '').replace(
    'import static org.junit.Assert.*;', '').replace('public final class InstrumentWakeRecoveryTest', 'public final class Replay407')
helper = test[test.index('    private static Stand coldExit('):].split('    @Test public void')[0]
main = r"""
    static void assertTrue(boolean ok) { if (!ok) throw new AssertionError(); }
    static void assertFalse(boolean ok) { assertTrue(!ok); }
    static void assertEquals(long want, long got) { assertTrue(want == got); }
    static void at(Stand s, long t) { assertTrue(s.time <= t); s.advance(t - s.time); }
    static void run(boolean earlier, InstrumentWakeRecovery.FirstWindow stale) {
        Stand s = coldExit(16_246, 16_493, 16_628, 19_395, 19_515, 22_501);
        at(s, 22_728);
        assertFalse(s.wake.admitLaunch(true, false, HOST, true, s.time));
        at(s, 29_631);
        assertEquals(1, s.refreshes.size());
        if (earlier) { at(s, 31_500); s.wake.vehiclePriority(true); }
        at(s, 31_552);
        s.wake.navigationHealth(1, 31_527, s.time);
        assertEquals(earlier ? 0 : 1, s.coldResults.size());
        if (!earlier) {
            at(s, 32_885);
            s.wake.vehiclePriority(true);
            at(s, 33_017);
            assertFalse(s.coldGuards.get(0).getAsBoolean());
            if (stale != null) s.coldResults.get(0).accept(stale);
        }
        at(s, 35_809);
        assertFalse(s.wake.admitLaunch(true, false, BOOT, true, s.time));
        at(s, 42_778);
        assertFalse(s.wake.admitLaunch(true, false, HOST, true, s.time));
        at(s, 46_636);
        s.wake.navigationHealth(1, 46_634, s.time);
        at(s, 61_838);
        s.wake.navigationHealth(1, 61_838, s.time);
        at(s, 65_639);
        s.wake.vehiclePriority(false);
        int previous = s.coldResults.size();
        at(s, 76_936);
        s.wake.navigationHealth(1, 76_933, s.time);
        at(s, 84_993);
        int fresh = s.coldResults.size() - previous;
        assertEquals(earlier ? 1 : 0, fresh);
        assertEquals(0, s.count());
        System.out.println((earlier ? "control" : "interrupted") + " stale=" + stale
            + " checksBeforeRelease=" + previous + " freshChecks=" + fresh);
    }
    public static void main(String[] args) {
        run(false, null);
        for (InstrumentWakeRecovery.FirstWindow f : InstrumentWakeRecovery.FirstWindow.values())
            run(false, f);
        run(true, null);
    }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    out = Path(tmp)
    for name in ['driver/DriverClimateIgnitionPolicy', 'instrument/InstrumentPanelLaunchCoordinator',
                 'instrument/InstrumentPresentation', 'instrument/InstrumentWakeRecovery']:
        (out / (name.split('/')[-1] + '.java')).write_text(source(name))
    (out / 'Replay407.java').write_text(host + helper + main)
    subprocess.run(['javac', '-encoding', 'UTF-8', '-d', tmp, *map(str, out.glob('*.java'))], check=True)
    subprocess.run(['java', '-ea', '-cp', tmp, 'dezz.status.widget.instrument.Replay407'], check=True)
