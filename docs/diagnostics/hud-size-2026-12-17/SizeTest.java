// SPDX-License-Identifier: GPL-3.0-or-later
package ru.natro.navigation;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** One profile at a time in each JVM. Clock and scale belong to the test fixtures. */
final class SizeTest {
    static int turn, light;
    static boolean half, tall, trim;
    static int height(Frame f) {
        int h = size(tall && f.lanes() >= 5 && f.lane() == null ? 96 : f.height());
        return trim && h > 64 ? Math.max(h - 4, 64) : h;
    }
    static String layer;
    static Box reduce(Box b) {
        boolean marker = layer.equals("markers") && (b.kind().equals("event") || b.kind().equals("finish"));
        if (!marker && !layer.equals(b.kind()) && !layer.equals("others"))
            return b;
        boolean main = b.kind().equals("app") && b.l() == 91 && b.t() == 0 && b.r() == 265 && b.b() == 68;
        if (main && layer.equals("app"))
            return new Box("app", 91, 0, 248, 61);
        if (!Set.of("cursor", "event", "finish").contains(b.kind()))
            return b;
        int w = Math.round(b.w() * .9f), h = Math.round(b.h() * .9f);
        float y = b.kind().equals("finish") ? b.b() - h * .5f : b.y();
        return new Box(b.kind(), b.x() - w * .5f, y - h * .5f, b.x() + w * .5f, y + h * .5f);
    }
    static int size(int px) {
        return (turn * px + 50) / 100;
    }
    static int lamp(int px) {
        return (light * px + 50) / 100;
    }
    static Frame scaled(Frame f) {
        List<Box> walls = f.fixed();
        if (layer != null)
            walls = walls.stream().map(SizeTest::reduce).toList();
        if (half)
            walls = walls.stream()
                        .map(b
                            -> b.kind().equals("app") && b.l() == 91 && b.b() == 68
                                ? new Box("app", b.l(), b.t(), b.r(), 68.5f)
                                : b)
                        .toList();
        return new Frame(f.route(), f.family(), f.turn(), f.tick(), true, f.meters(), f.speed(),
            f.direction(), f.lanes(), size(f.width()), height(f), f.delay(), f.tip(), f.road(), f.clip(),
            walls, f.lights(), f.lane(), f.next(), f.alt());
    }
    static void route(int id, String name, PrintWriter csv, PrintWriter demo) throws Exception {
        String[] parts = name.split("_");
        turn = Integer.parseInt(parts[1]);
        light = Integer.parseInt(parts[2]);
        tall = parts[0].equals("tall");
        trim = parts[0].equals("trim");
        half = parts[0].equals("edge") || tall || trim;
        boolean adapt = parts[0].equals("trial");
        boolean staged = adapt || parts[0].equals("full");
        layer = Set.of("app", "cursor", "event", "finish", "others", "markers").contains(parts[0])
            ? parts[0] : null;
        if (layer == null && !half && !staged && !parts[0].equals("old"))
            throw new IllegalArgumentException(name);
        List<Frame> input = World.route(id, true);
        Baseline prod = new Baseline();
        Trial trial = new Trial(adapt, 3);
        Main.Counts c = new Main.Counts(new HashMap<>());
        int streak = 0, longest = 0, stable = 0, side = 0, allFit = 0, jointLit = 0;
        int near = 0, nearClear = 0, bright = 0, brightClear = 0;
        for (int t = 0; t < input.size(); t++) {
            Frame f = scaled(input.get(t));
            Result r = staged ? trial.step(f) : prod.step(f);
            int start = c.visible - c.hitTarget;
            c.add(f, r);
            if (!Main.target(f))
                streak = 0;
            else {
                int clear = c.visible - c.hitTarget - start;
                if (clear == 0)
                    streak = 0;
                else {
                    if (side != c.priorSide)
                        streak = 0;
                    side = c.priorSide;
                    streak++;
                    longest = Math.max(longest, streak);
                    if (streak == 10)
                        stable += 10;
                    else if (streak > 10)
                        stable++;
                    boolean ok = r.pins().size() == 1 + f.lights().size() + (f.lane() == null ? 0 : 1);
                    for (Pin p : r.pins())
                        if (Main.conflict(p, f, r.pins()))
                            ok = false;
                    if (ok) {
                        allFit++;
                        if (!f.lights().isEmpty())
                            jointLit++;
                    }
                }
                if (f.meters() <= 150) {
                    near++;
                    nearClear += clear;
                }
                if (!f.lights().isEmpty()) {
                    bright++;
                    brightClear += clear;
                }
            }
            if (demo != null)
                demo.println(Main.render(f, r, r, r));
            if (t + 1 == input.size() || input.get(t + 1).turn() != f.turn()) {
                if (staged) {
                    c.uploads = trial.tasks;
                    trial.tasks = 0;
                }
                csv.println(c.row(f, name) + "," + f.width() + "," + f.height() + ","
                    + (f.lanes() > 0 && f.lane() == null ? 1 : 0) + "," + near + "," + nearClear + ","
                    + bright + "," + brightClear + "," + longest + "," + stable + "," + allFit + ","
                    + jointLit);
                streak = longest = stable = side = allFit = jointLit = 0;
                near = nearClear = bright = brightClear = 0;
                c = new Main.Counts(c.prevSignals);
            }
        }
    }
    public static void main(String[] args) throws Exception {
        Path out = Files.createDirectories(Path.of(args[0]));
        boolean replay = !args[1].equals("all");
        for (int k = 2; k < args.length; k++) {
            String name = args[k];
            long clock = System.currentTimeMillis();
            try (PrintWriter csv = Main.write(out.resolve(name + ".csv"))) {
                csv.println(Main.Counts.HEADER
                    + (",width,height,combo,near,nearClear,litTarget,litClear,longest,stable,allFit,"
                       + "jointLit"));
                if (replay)
                    for (String key : args[1].split(",")) {
                        try (PrintWriter demo = Main.write(out.resolve(name + "-" + key + ".jsonl"))) {
                            route(Integer.parseInt(key), name, csv, demo);
                        }
                    }
                else
                    for (int id = 1; id <= 1000; id++) route(id, name, csv, null);
                if (csv.checkError())
                    throw new IOException("write failed");
            }
            System.out.println(name + " " + (System.currentTimeMillis() - clock) + " ms");
        }
    }
}
