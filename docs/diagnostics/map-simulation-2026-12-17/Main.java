// SPDX-License-Identifier: GPL-3.0-or-later
package ru.natro.navigation;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Paired measurements on a common clock. One JVM per shard (the fixture uses a static clock). */
public final class Main {
    static final String[] NAMES = {"old", "trial", "full", "initial", "buffer", "lock"};
    static boolean inside(Pt p, Box c) {
        return p != null && p.x() >= c.l() && p.x() < c.r() && p.y() >= c.t() && p.y() < c.b();
    }
    static boolean target(Frame f) {
        return f.meters() >= 20 && f.meters() <= 800 && inside(f.tip(), f.clip());
    }
    static boolean conflict(Pin p, Frame f, List<Pin> pins) {
        Box b = p.body();
        if (!b.fits(f.clip()))
            return true;
        for (Box wall : f.fixed())
            if (wall.hits(b))
                return true;
        for (Pin x : pins)
            if (p != x && x.body().hits(b))
                return true;
        return false;
    }
    static boolean margin(Pin p, Frame f, List<Pin> pins) {
        Box b = p.body();
        if (!b.fits(Trial.safe(f)))
            return true;
        for (Box w : f.fixed())
            if (w.kind().equals("app") ? w.hits(b) : Trial.collide(b, w))
                return true;
        for (Pin x : pins)
            if (x != p && Trial.collide(b, x.body()))
                return true;
        return false;
    }
    static final class Counts {
        int ticks, target, visible, first = -1, last = -1, signs, blocked, flips, rapid, missing, gaps,
                                    insideGap, tail;
        int priorSide, change = -100000, priorDir, anchorChanges, compact, lights, lit, lightConflict,
                       lightMoves;
        int lanes, laneShown, laneBad, failedMargin, covered, guard, delay = -1, guardSeen, firstGuard = -1,
                                                                     firstMeters = -1;
        int deficit, lightOut, lightFixed, lightPair, late, uploads, hitTarget;
        boolean priorOn;
        int firstTick = -1, lastShow = -1, maxGap, firstAt = -1, flipTick = -1, gapTick = -1, unsafeTick = -1;
        String leg;
        Map<Integer, String> prevSignals;
        Counts(Map<Integer, String> previous) {
            prevSignals = previous;
        }
        void add(Frame f, Result r) {
            ticks++;
            Pin sign = null;
            int sub = 0;
            for (Pin p : r.pins()) {
                boolean bad = conflict(p, f, r.pins());
                if (p.body().w() <= 0 || p.body().h() <= 0 || !Float.isFinite(p.body().x() + p.body().y()))
                    throw new AssertionError();
                switch (p.kind()) {
                    case "turn" -> {
                        if (sign != null || p.id() != f.turn() || !p.point().equals(f.tip()))
                            throw new AssertionError("stale turn");
                        sign = p;
                        signs++;
                        if (bad) {
                            blocked++;
                            unsafeTick = f.tick();
                        }
                        if (margin(p, f, r.pins()))
                            failedMargin++;
                        if (Trial.covered(p.body(), f.road()) > 1)
                            covered++;
                        if (p.compact())
                            compact++;
                        int side = Trial.side(p);
                        if (leg != null && !leg.equals(p.leg()))
                            anchorChanges++;
                        if (leg != null && side != priorSide) {
                            flips++;
                            int dir = Integer.signum(side - priorSide);
                            if (f.tick() - change <= 10 && dir != priorDir) {
                                rapid++;
                                flipTick = f.tick();
                            }
                            if (flipTick < 0)
                                flipTick = f.tick();
                            priorDir = dir;
                            change = f.tick();
                        }
                        priorSide = side;
                        leg = p.leg();
                    }
                    case "lane" -> {
                        if (++sub > 1 || f.lane() == null || !p.point().equals(f.lane()))
                            throw new AssertionError("lane");
                        if (bad)
                            laneBad++;
                        laneShown++;
                    }
                    case "light" -> {
                        int id = p.id();
                        boolean ok = false;
                        for (Light l : f.lights())
                            if (id == l.id() && l.point().equals(p.point()))
                                ok = true;
                        if (!ok)
                            throw new AssertionError("stale signal");
                        for (Pin k : r.pins())
                            if (k != p && k.kind().equals("light") && k.id() == id)
                                throw new AssertionError("duplicate light");
                        if (bad)
                            lightConflict++;
                        if (!p.body().fits(f.clip()))
                            lightOut++;
                        for (Box box : f.fixed())
                            if (box.hits(p.body())) {
                                lightFixed++;
                                break;
                            }
                        for (Pin k : r.pins())
                            if (k != p && p.body().hits(k.body())) {
                                lightPair++;
                                break;
                            }
                        // Independent upper bound: is any one measured lamp rectangle
                        // entirely clear of fixed objects and clip, ignoring other pins?
                        if (!freeSignal(f, p))
                            deficit++;
                        String prev = prevSignals.put(id, p.leg());
                        if (prev != null && !prev.equals(p.leg()))
                            lightMoves++;
                        lit++;
                    }
                    default -> throw new AssertionError(p.kind());
                }
            }
            prevSignals.keySet().removeIf(id -> f.lights().stream().noneMatch(q -> q.id() == id));
            lights += f.lights().size();
            if (f.lane() != null)
                lanes++;
            if (f.meters() < 20 && sign != null && !priorOn)
                late++;
            priorOn = sign != null;
            if (!target(f))
                return;
            target++;
            if (first < 0)
                first = f.tick();
            last = f.tick();
            if (Trial.eligible(f, f.height())) {
                guard++;
                if (firstGuard < 0)
                    firstGuard = f.tick();
                if (sign != null)
                    guardSeen++;
            }
            if (sign == null) {
                if (firstTick >= 0)
                    missing++;
                return;
            }
            if (firstTick < 0) {
                firstTick = f.tick();
                delay = (firstTick - first) * 200;
                firstMeters = f.meters();
            }
            if (missing > 0) {
                gaps++;
                insideGap += missing;
                if (missing > maxGap) {
                    maxGap = missing;
                    gapTick = f.tick() - missing;
                }
                missing = 0;
            }
            visible++;
            lastShow = f.tick();
            if (conflict(sign, f, r.pins()))
                hitTarget++;
        }
        static boolean freeSignal(Frame f, Pin p) {
            float w = p.body().w() + (p.leg().endsWith("CENTER") ? 11 : 0);
            float x = p.point().x(), y = p.point().y();
            for (int i = 0; i < 6; i++) {
                boolean center = (i % 3) == 2;
                float width = center ? w - 11 : w, height = center ? 86 : 67;
                float left = x - (center ? width * .5f : i % 3 == 0 ? 8 : width - 8);
                float top = y - (i < 3 ? 0 : height - 16);
                Box b = new Box("light", left, top, left + width, top + height);
                if (!b.fits(f.clip()))
                    continue;
                boolean ok = true;
                for (Box wall : f.fixed())
                    if (b.hits(wall)) {
                        ok = false;
                        break;
                    }
                if (ok)
                    return true;
            }
            return false;
        }
        static final String HEADER =
            "route,family,screen,turn,policy,begin,end,ticks,target,visible,delay,firstMeters,firstTick,"
            + "guard,guardSeen,firstGuard,signs,flips,rapid,legs,gaps,gapTicks,longestGap,tail,compact,"
            + "blocked,margin,covered,lights,lit,lightConflict,lightMoves,lanes,laneShown,laneBad,flipTick,"
            + "gapTick,badTick,lastShow,lightOut,lightFixed,lightPair,deficit,late,uploads,hitTarget";
        String row(Frame f, String policy) {
            return f.route() + "," + f.family() + "," + (f.hud() ? "hud" : "cluster") + "," + f.turn() + ","
                + policy + "," + first + "," + last + "," + ticks + "," + target + "," + visible + "," + delay
                + "," + firstMeters + "," + firstTick + "," + guard + "," + guardSeen + "," + firstGuard
                + "," + signs + "," + flips + "," + rapid + "," + anchorChanges + "," + gaps + ","
                + insideGap + "," + maxGap + "," + missing + "," + compact + "," + blocked + ","
                + failedMargin + "," + covered + "," + lights + "," + lit + "," + lightConflict + ","
                + lightMoves + "," + lanes + "," + laneShown + "," + laneBad + "," + flipTick + "," + gapTick
                + "," + unsafeTick + "," + lastShow + "," + lightOut + "," + lightFixed + "," + lightPair
                + "," + deficit + "," + late + "," + uploads + "," + hitTarget;
        }
    }
    // Context symbols only in diagrams, below all primary objects. Never feed them back into decisions.
    static void context(List<Pin> pins, Frame f, Pt point, String kind, int w, int h) {
        if (point == null)
            return;
    loop:
        for (String name : Trial.LEGS) {
            Box b = Trial.card(kind, point, name, 16, w, h);
            if (!b.fits(Trial.safe(f)))
                continue;
            for (Box x : f.fixed())
                if (Trial.collide(x, b))
                    continue loop;
            for (Pin p : pins)
                if (Trial.collide(p.body(), b))
                    continue loop;
            if (Trial.covered(b, f.road()) > 1)
                continue;
            pins.add(new Pin(kind, f.turn() + 1, name, point, b, false));
            break;
        }
    }
    static String point(Pt p) {
        return "[" + p.x() + "," + p.y() + "]";
    }
    static String bounds(Box b) {
        return b.l() + "," + b.t() + "," + b.r() + "," + b.b();
    }
    static String result(Frame f, Result r) {
        List<Pin> pins = new ArrayList<>(r.pins());
        boolean have = pins.stream().anyMatch(p -> p.kind().equals("turn"));
        if (have)
            context(pins, f, f.next(), "next", 90, 42);
        context(pins, f, f.alt(), "alt", 150, 33);
        String why = have ? "На карте" : switch (r.reason()) {
            case "waiting", "loading", "waiting_for_stable_room" -> "Ожидание";
            case "outside_approach", "approach_height", "late_entry" -> "Вне зоны";
            default -> "Нет места";
        };
        List<String> details =
            pins.stream()
                .map(p
                    -> "[\"" + p.kind() + "\"," + p.id() + ",\"" + p.leg() + "\"," + p.point().x() + ","
                        + p.point().y() + "," + bounds(p.body()) + "," + p.compact() + "]")
                .toList();
        return "{\"reason\":\"" + why + "\",\"pins\":" + details + "}";
    }
    static String render(Frame f, Result old, Result trial, Result initial) {
        return "{\"tick\":" + f.tick() + ",\"turn\":" + f.turn() + ",\"meters\":" + f.meters()
            + ",\"combined\":" + (f.lanes() > 0 && f.lane() == null) + ",\"speed\":" + f.speed()
            + ",\"direction\":" + f.direction() + ",\"lanes\":" + f.lanes() + ",\"tip\":" + point(f.tip())
            + ",\"road\":" + f.road().stream().map(Main::point).toList() + ",\"fixed\":"
            + f.fixed().stream().map(b -> "[\"" + b.kind() + "\"," + bounds(b) + "]").toList()
            + ",\"lights\":"
            + f.lights()
                  .stream()
                  .map(
                      l -> "[" + l.id() + "," + l.point().x() + "," + l.point().y() + "," + l.seconds() + "]")
                  .toList()
            + ",\"old\":" + result(f, old) + ",\"trial\":" + result(f, trial)
            + ",\"initial\":" + result(f, initial) + "}";
    }
    static long mix(long v, int a) {
        return (v ^ a) * 1099511628211L;
    }
    static void process(int id, boolean hud, PrintWriter rows, PrintWriter hashes, PrintWriter replay)
        throws Exception {
        Baseline old = new Baseline();
        Trial trial = new Trial(true, 3), full = new Trial(false, 3), initial = new Trial(true, 0),
              buffer = new Trial(true, 1), lock = new Trial(true, 2);
        Counts[] counts = new Counts[NAMES.length];
        Arrays.setAll(counts, i -> new Counts(new HashMap<>()));
        List<Frame> timeline = World.route(id, hud);
        long track = 1, world = 1;
        for (int t = 0; t < timeline.size(); t++) {
            Frame f = timeline.get(t);
            if (f.tick() != t || f.route() != id || !f.tip().equals(f.road().get(10)))
                throw new AssertionError();
            track = mix(mix(mix(mix(track, f.meters()), f.turn()), f.speed()), f.direction());
            world = mix(world, f.road().hashCode());
            boolean inWindow = inside(f.tip(), new Box("window", 0, 0, hud ? 728 : 1920, hud ? 190 : 720));
            if (Baseline.canEnter(f) != (inWindow && Trial.eligible(f, f.height())))
                throw new AssertionError("entry mismatch");
            Result a = old.step(f), b = trial.step(f), c = full.step(f);
            counts[0].add(f, a);
            counts[1].add(f, b);
            counts[2].add(f, c);
            Result z = initial.step(f);
            counts[3].add(f, z);
            counts[4].add(f, buffer.step(f));
            counts[5].add(f, lock.step(f));
            if (replay != null)
                replay.println(render(f, a, b, z));
            if (t + 1 == timeline.size() || timeline.get(t + 1).turn() != f.turn()) {
                counts[1].uploads = trial.tasks;
                trial.tasks = 0;
                counts[2].uploads = full.tasks;
                full.tasks = 0;
                counts[4].uploads = buffer.tasks;
                buffer.tasks = 0;
                counts[5].uploads = lock.tasks;
                lock.tasks = 0;
                for (int j = 0; j < counts.length; j++) {
                    rows.println(counts[j].row(f, NAMES[j]));
                    counts[j] = new Counts(counts[j].prevSignals);
                }
            }
        }
        hashes.println(
            id + "," + (hud ? "hud" : "cluster") + "," + timeline.size() + "," + track + "," + world);
    }
    static PrintWriter write(Path p) throws IOException {
        return new PrintWriter(Files.newBufferedWriter(p, StandardCharsets.UTF_8));
    }
    public static void main(String[] args) throws Exception {
        if (args.length < 3)
            throw new IllegalArgumentException("outputDirectory firstRoute lastRoute [render]");
        Path dir = Files.createDirectories(Path.of(args[0]));
        int from = Integer.parseInt(args[1]), to = Integer.parseInt(args[2]);
        if (from < 1 || from > to || to > 1000)
            throw new IllegalArgumentException();
        try (PrintWriter out = write(dir.resolve("turns-" + from + ".csv"));
            PrintWriter hashes = write(dir.resolve("hashes-" + from + ".csv"))) {
            out.println(Counts.HEADER);
            hashes.println("route,screen,frames,track,projection");
            Set<Integer> subset = new TreeSet<>();
            for (int i = 4; i < args.length; i++) subset.add(Integer.parseInt(args[i]));
            for (int id = from; id <= to; id++) {
                if (!subset.isEmpty() && !subset.contains(id))
                    continue;
                for (boolean hud : new boolean[] {true, false}) {
                    try (PrintWriter stream = args.length > 3
                            ? write(dir.resolve(id + "-" + (hud ? "hud" : "cluster") + ".jsonl"))
                            : null) {
                        process(id, hud, out, hashes, stream);
                    }
                }
                if (id % 25 == 0) {
                    out.flush();
                    hashes.flush();
                    System.err.println("Finished " + id);
                }
            }
            if (out.checkError() || hashes.checkError())
                throw new IOException("Write failed");
        }
    }
}
