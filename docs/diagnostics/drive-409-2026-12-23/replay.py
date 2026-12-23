# SPDX-License-Identifier: GPL-3.0-or-later
"""Replay 4.0.9 window decisions with recorded results, no actual display or vehicle calls."""
from pathlib import Path
import shutil
import subprocess
import tempfile

ROOT = Path(__file__).resolve().parents[3]
BASE = 'app/src/{}/java/dezz/status/widget/'
REV = 'b6f4bc29057ba7919657817f0e427576a79aaac2'


def source(file, kind='main'):
    return subprocess.check_output(
        ['git', 'show', REV + ':' + BASE.format(kind) + file + '.java'], cwd=ROOT, text=True)


# Retain the original test scheduler and fake host. No JUnit runner is needed.
test = source('instrument/InstrumentWakeRecoveryTest', 'test')
host = test[:test.index('    @Test public void')].replace('import org.junit.Test;', '').replace(
    'import static org.junit.Assert.*;', '').replace('public final class InstrumentWakeRecoveryTest', 'public final class Replay409')
helper = test[test.index('    private static Stand coldExit('):].split('    @Test public void')[0]
fixture = source('instrument/InstrumentColdWindowQueryTest', 'test')
windows = fixture[fixture.index('    private static String activity('):].split('    @Test public void')[0]
windows += fixture[fixture.index('    private static InstrumentColdWindowQuery.Result framed('):].split('    @Test public void')[0]
host = host.replace('import java.util.ArrayList;', 'import java.util.ArrayList; import java.util.regex.*;')
main = r"""
    static void assertTrue(boolean ok) { if (!ok) throw new AssertionError(); }
    static void assertFalse(boolean ok) { assertTrue(!ok); }
    static void assertEquals(long want, long got) { assertTrue(want == got); }
    static void at(Stand s, long t) { assertTrue(s.time <= t); s.advance(t - s.time); }
    // The UI timer was dispatched after its nominal deadline. Retain its
    // recorded order relative to the asynchronous DIM read (journal 3051-3056).
    static void dispatchAt(Stand s, long t) {
        assertTrue(s.time <= t);
        s.time = t;
        while (!s.jobs.isEmpty() && s.jobs.element().due <= t) s.jobs.remove().action.run();
        assertEquals(1, s.refreshes.size());
    }
    static void firstBoot(InstrumentWakeRecovery.FirstWindow first, int expectedReads) {
        Stand s = coldExit(15_924, 16_497, 16_500, 20_036, 20_217, 21_962);
        dispatchAt(s, 28_030);
        at(s, 31_809);
        assertEquals(1, s.refreshes.size());
        s.wake.navigationHealth(1, 31_727, s.time);
        assertEquals(1, s.coldResults.size());
        at(s, 32_177);
        s.coldResults.get(0).accept(first);
        at(s, 32_217);
        assertFalse(s.wake.admitLaunch(true, false, BOOT, true, s.time));
        at(s, 46_863);
        s.wake.navigationHealth(1, 46_830, s.time);
        assertEquals(2, s.coldResults.size());
        at(s, 47_511);
        s.coldResults.get(1).accept(InstrumentWakeRecovery.FirstWindow.OCCUPIED);
        at(s, 51_442);
        assertFalse(s.wake.admitLaunch(true, false, HOST, true, s.time));
        at(s, 61_920);
        s.wake.navigationHealth(1, 61_895, s.time);
        assertEquals(3, s.coldResults.size());
        at(s, 62_223);
        s.coldResults.get(2).accept(InstrumentWakeRecovery.FirstWindow.OCCUPIED);
        assertFalse(s.wake.permitsRepair());
        // Fourth mode 1 in the log. No WindowManager observation accompanied it.
        at(s, 76_937);
        s.wake.navigationHealth(1, 76_928, s.time);
        assertEquals(expectedReads, s.coldResults.size());
        assertEquals(0, s.count());
        assertEquals(0, s.resumes);
        System.out.println(first + ": checks=" + s.coldResults.size() + ", additional checks after third=0");
    }
    static void nextBoot(boolean recorded) {
        Stand s = coldExit(14_737, 15_197, 15_519, 18_145, 18_256, 24_198);
        if (recorded) dispatchAt(s, 30_250);
        else at(s, 30_250);
        s.wake.navigationHealth(1, 30_245, s.time);
        if (!recorded) {
            assertEquals(1, s.coldResults.size());
            System.out.println("ideal timer control: first read eligible 15 s earlier");
            return;
        }
        assertEquals(0, s.coldResults.size());
        at(s, 43_421);
        assertFalse(s.wake.admitLaunch(true, false, BOOT, true, s.time));
        at(s, 45_374);
        s.wake.navigationHealth(1, 45_352, s.time);
        assertEquals(1, s.coldResults.size());
        at(s, 46_833);
        s.coldResults.get(0).accept(InstrumentWakeRecovery.FirstWindow.READY);
        assertTrue(s.wake.permitsRepair());
        System.out.println("second boot: 1 check, supplied READY accepted");
    }
    // Synthetic boundaries only. The original display dump is deliberately not collected.
    static void overlay(String frame, String format) {
        String extra = activity(2, "example.synthetic", ".Layer", frame)
                .replace(" stackId=2", "").replace("ty=BASE_APPLICATION fmt=TRANSLUCENT",
                        "ty=APPLICATION_OVERLAY fmt=" + format + " fl=NOT_FOCUSABLE");
        InstrumentColdWindowQuery q = new InstrumentColdWindowQuery();
        assertTrue(framed(q, START + HUD + MENU + extra + END) == InstrumentColdWindowQuery.Result.OCCUPIED);
        assertTrue(q.conflict() == InstrumentColdWindowQuery.Conflict.OVERLAY);
        System.out.println("synthetic " + frame + " " + format + ": OCCUPIED " + q.conflict());
    }
    public static void main(String[] args) {
        assertTrue(InstrumentColdWindowQuery.inspect(CLEAR) == InstrumentColdWindowQuery.Result.VACANT);
        assertTrue(InstrumentColdWindowQuery.inspect(START + HUD + END) == InstrumentColdWindowQuery.Result.INCOMPLETE);
        overlay("[0,720][728,906]", "TRANSLUCENT");
        overlay("[0,0][1920,720]", "TRANSPARENT");
        overlay("[0,0][1920,720]", "OPAQUE");
        firstBoot(InstrumentWakeRecovery.FirstWindow.UNAVAILABLE, 3);
        // Negative control: a conclusive occupied first read still consumes the same slot.
        firstBoot(InstrumentWakeRecovery.FirstWindow.OCCUPIED, 3);
        nextBoot(true);
        nextBoot(false);
    }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    out = Path(tmp)
    for name in ['driver/DriverClimateIgnitionPolicy', 'instrument/InstrumentPanelLaunchCoordinator',
                 'instrument/InstrumentColdWindowQuery', 'instrument/InstrumentOwnerQuery',
                 'instrument/InstrumentPanelCloseCoordinator', 'instrument/InstrumentDisplayOwner',
                 'adb/AdbShellResult', 'instrument/InstrumentPresentation', 'instrument/InstrumentWakeRecovery']:
        (out / (name.split('/')[-1] + '.java')).write_text(source(name))
    (out / 'Replay409.java').write_text(host + helper + windows + main)
    javac = ['javac'] if shutil.which('javac') else ['java', '-m', 'jdk.compiler/com.sun.tools.javac.Main']
    subprocess.run([*javac, '-encoding', 'UTF-8', '-d', tmp, *map(str, out.glob('*.java'))], check=True)
    subprocess.run(['java', '-ea', '-cp', tmp, 'dezz.status.widget.instrument.Replay409'], check=True)
