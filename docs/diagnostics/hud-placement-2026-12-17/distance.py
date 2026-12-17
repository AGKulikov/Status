# SPDX-License-Identifier: GPL-3.0-or-later
"""Profile the synthetic renderer and group direct movements by end distance.

calls: frames, frames with alternate queries, peak alternate queries/frame,
       total alternate queries, pending image submissions, new inputs.
band:  adjacent pairs, side changes, 80px shifts, left/right crossings,
       changes to/from center. Bin edges (metres) are 20, 50, 100, 200.
The queries include cache hits. These counters do not measure GPU or CPU time.
"""

import sys
from unittest.mock import patch
import compare

original = compare.inputs

counter = """
    static final int[][] motion = new int[5][5];
    static int alternatives, frames, probeFrames, requests, peak, newUploads, changes;
    Pin lastTurn;
    int lastTick = -1;
    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("calls " + frames + " " + probeFrames + " " + peak + " "
                    + requests + " " + newUploads + " " + changes);
            for (int i=0; i<motion.length; i++) {
                System.out.println("band " + i + " " + java.util.Arrays.toString(motion[i]));
            }
        }));
    }
    void record(Frame f, List<Pin> visible) {
        frames++;
        if (alternatives > 0) probeFrames++;
        peak = Math.max(peak, alternatives);
        requests += alternatives;
        for (Pin p : visible) if (p.kind().equals("turn")) {
            if (lastTurn != null && lastTurn.id() == p.id() && lastTick + 1 == f.tick()) {
                int m = f.meters();
                int[] row = motion[m<20 ? 0 : m<50 ? 1 : m<100 ? 2 : m<200 ? 3 : 4];
                row[0]++;
                if (Trial.side(p) != Trial.side(lastTurn)) row[1]++;
                double dx = (p.body().x()-p.point().x())-(lastTurn.body().x()-lastTurn.point().x());
                double dy = (p.body().y()-p.point().y())-(lastTurn.body().y()-lastTurn.point().y());
                if (Math.hypot(dx,dy)>=80-1e-3) row[2]++;
                if (Trial.side(p)*Trial.side(lastTurn)<0) row[3]++;
                else if (Trial.side(p) != Trial.side(lastTurn)) row[4]++;
            }
            lastTick = f.tick();
            lastTurn = p;
        }
    }
"""


def observe(tmp, hud, frozen):
    original(tmp, hud, frozen)
    path = tmp / "Baseline.java"
    code = path.read_text()
    for old, new in [
        (
            "    Result step(Frame f) throws Exception {",
            counter
            + "    Result step(Frame f) throws Exception {\n        alternatives = 0;",
        ),
        (
            "        List<Footprint> get(int variant) {",
            "        List<Footprint> get(int variant) {\n            if (variant > 0) alternatives++;",
        ),
        (
            "            upload = map.pin;",
            "            newUploads++;\n            upload = map.pin;",
        ),
        (
            "        lastMeters = f.meters();",
            "        if (previous == null || previous.texture != sample.texture) changes++;\n        lastMeters = f.meters();",
        ),
        (
            "        return new Result(visible,",
            "        record(f, visible);\n        return new Result(visible,",
        ),
    ]:
        if code.count(old) != 1:
            raise ValueError(old)
        code = code.replace(old, new)
    path.write_text(code)


if __name__ == "__main__":
    sys.argv.extend(["--screen", "hud"])
    with patch.object(compare, "inputs", observe):
        compare.main()
