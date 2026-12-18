// SPDX-License-Identifier: GPL-3.0-or-later
package ru.natro.navigation;

import java.io.*;
import java.util.*;

/** Synthetic screen occupancy. The production turn controller and placement coordinator run in Baseline. */
public final class Joint {
    static boolean hud, lateCommit;

    // This models the two outcomes of source matching. Actual matching has separate lifecycle tests.
    // No static pin in "none". In "stuck" force a duplicate at every live light.
    // In "handoff" release the pin upon display, never while the first image is merely pending.
    static Frame ordinary(Frame f, Baseline state, String mode) {
        if (mode.equals("none") || f.lights().isEmpty())
            return f;
        List<Box> fixed = new ArrayList<>(f.fixed());
        for (Light light : f.lights()) {
            if ((lateCommit || mode.equals("handoff")) && state.shownLight(light.id()))
                continue;
            float x = light.point().x(), y = light.point().y();
            float w = hud ? 15 : 22, h = hud ? 25 : 36;
            fixed.add(new Box("route_traffic_lights", x - w / 2, y - h * 34 / 36, x + w / 2, y + h * 2 / 36));
        }
        return new Frame(f.route(), f.family(), f.turn(), f.tick(), f.hud(), f.meters(), f.speed(),
            f.direction(), f.lanes(), f.width(), f.height(), f.delay(), f.tip(), f.road(), f.clip(), fixed,
            f.lights(), f.lane(), f.next(), f.alt());
    }

    static class Extras {
        int near, nearClear, two, twoClear, litTarget, litClear, closeLit, closeLitClear, allFit;
        int litLane, litLaneClear, laneLight, lightLight, duplicate, staticOnly;
        int clearGaps, clearGapTicks, missing, directLightMoves;
        boolean everClear;
        static final String HEADER =
            "near,nearClear,two,twoClear,litTarget,litClear,closeLit,closeLitClear,allFit,"
            + "litLane,litLaneClear,laneLight,lightLight,duplicates,ordinaryOnly,clearGaps,clearGapTicks,"
            + "clearTail,directLightMoves";

        void add(Frame f, Result r, Frame ordinary, Set<Integer> displayed, Map<Integer, String> prevLegs) {
            int n = f.lights().size();
            boolean clear = false, goodLane = false;
            boolean full = r.pins().size() == 1 + n + (f.lane() == null ? 0 : 1);
            int visible = 0;
            displayed.clear();
            for (Pin p : r.pins()) {
                boolean ok = !Main.conflict(p, f, r.pins());
                if (!ok)
                    full = false;
                if (p.kind().equals("turn"))
                    clear = ok;
                if (p.kind().equals("lane"))
                    goodLane = ok;
                if (p.kind().equals("light")) {
                    visible++;
                    displayed.add(p.id());
                    String last = prevLegs.put(p.id(), p.leg());
                    if (last != null && !last.equals(p.leg()))
                        directLightMoves++;
                    for (Pin x : r.pins()) {
                        if (p == x || !p.body().hits(x.body()))
                            continue;
                        if (x.kind().equals("lane"))
                            laneLight++;
                        if (x.kind().equals("light") && x.id() > p.id())
                            lightLight++;
                    }
                }
            }
            prevLegs.keySet().retainAll(displayed);
            int pins = f.fixed().size() - ordinary.fixed().size();
            if (pins != 0) {
                int same = Math.max(0, pins + visible - n);
                duplicate += same;
                staticOnly += pins - same;
            }
            if (!Main.target(f))
                return;
            int seen = clear ? 1 : 0;
            if (clear) {
                if (missing > 0) {
                    clearGaps++;
                    clearGapTicks += missing;
                }
                everClear = true;
                missing = 0;
            } else if (everClear)
                missing++;
            if (full)
                allFit++;
            if (f.meters() <= 150) {
                near++;
                nearClear += seen;
            }
            if (n == 2) {
                two++;
                twoClear += seen;
            }
            if (n > 0) {
                litTarget++;
                litClear += seen;
                if (f.meters() <= 60) {
                    closeLit++;
                    closeLitClear += seen;
                }
                if (f.lane() != null) {
                    litLane++;
                    if (goodLane)
                        litLaneClear++;
                }
            }
        }
        String row() {
            return near + "," + nearClear + "," + two + "," + twoClear + "," + litTarget + "," + litClear
                + "," + closeLit + "," + closeLitClear + "," + allFit + "," + litLane + "," + litLaneClear
                + "," + laneLight + "," + lightLight + "," + duplicate + "," + staticOnly + "," + clearGaps
                + "," + clearGapTicks + "," + missing + "," + directLightMoves;
        }
    }

    public static void main(String[] args) throws Exception {
        hud = args[0].equals("hud");
        SizeTest.turn = SizeTest.light = hud ? 75 : 100;
        String mode = args[1];
        lateCommit = mode.equals("pending");
        if (!Set.of("none", "handoff", "stuck", "pending").contains(mode))
            throw new IllegalArgumentException(mode);
        int step = Integer.parseInt(args[2]);
        PrintWriter out = new PrintWriter(System.out);
        out.println(Main.Counts.HEADER + "," + Movement.HEADER.substring("route,screen,turn,".length()) + ","
            + Extras.HEADER);
        for (int id = 1; id <= 1000; id += step) {
            Baseline state = new Baseline();
            Map<Integer, String> prevLegs = new HashMap<>();
            Set<Integer> visible = new HashSet<>();
            List<Frame> frames = World.route(id, hud);
            Movement moves = new Movement();
            Main.Counts counts = new Main.Counts(new HashMap<>());
            Extras more = new Extras();
            for (int i = 0; i < frames.size(); i++) {
                Frame raw = frames.get(i), base = hud ? SizeTest.scaled(raw) : raw;
                Frame input = ordinary(base, state, mode);
                Result result = state.step(input);
                // State at the end of the pass, without a phantom static pin over a ready image.
                Frame f = (lateCommit || mode.equals("handoff")) ? ordinary(base, state, mode) : input;
                counts.add(f, result);
                moves.add(f, result);
                more.add(f, result, base, visible, prevLegs);
                if (i + 1 < frames.size() && frames.get(i + 1).turn() == f.turn())
                    continue;
                StringWriter tmp = new StringWriter();
                moves.emit(f, counts, new PrintWriter(tmp));
                String motion = tmp.toString().strip().split(",", 4)[3];
                out.println(counts.row(f, mode) + "," + motion + "," + more.row());
                moves = new Movement();
                counts = new Main.Counts(counts.prevSignals);
                more = new Extras();
            }
        }
        if (out.checkError())
            throw new IOException("Failed writing route rows");
    }
}
