// SPDX-License-Identifier: GPL-3.0-or-later
package ru.natro.navigation;

import java.util.*;

/** Paired, precomputed layers. Each policy swaps only the lane host and its own live signal. */
final class Fusion {
    static Pin find(Result r, String kind, int id) {
        for (Pin p : r.pins())
            if (p.kind().equals(kind) && p.id() == id)
                return p;
        return null;
    }
    static Pin host(Frame f, Result r) { return find(r, f.lane() == null ? "turn" : "lane", f.turn()); }
    static Light source(Frame f) {
        if (f.lanes() > 0)
            for (Light l : f.lights())
                if (l.id() == World.primary[f.turn()])
                    return l;
        return null;
    }
    static Frame alternative(Frame f, Light omit, int extra) {
        if (omit == null)
            return f;
        var keep = f.lights().stream().filter(l -> l.id() != omit.id()).toList();
        return new Frame(f.route(), f.family(), f.turn(), f.tick(), true, f.meters(), f.speed(),
                         f.direction(), f.lanes(), f.width(), f.height() + (f.lane() == null ? extra : 0),
                         f.delay(), f.tip(), f.road(), f.clip(), f.fixed(), keep, f.lane(), f.next(),
                         f.alt());
    }
    static boolean ok(Pin p, Frame f, Result r) { return p != null && !Main.conflict(p, f, r.pins()); }
    static boolean same(Pin a, Pin b) {
        return a != null && b != null && a.leg().equals(b.leg()) && a.body().equals(b.body());
    }
    static double delta(Pin a, Pin b) {
        double x = ((double)a.body().x() - a.point().x()) - ((double)b.body().x() - b.point().x());
        double y = ((double)a.body().y() - a.point().y()) - ((double)b.body().y() - b.point().y());
        return Math.hypot(x, y);
    }
    // The old layout is always available. The second traffic light keeps its ID,
    // position, and exact body. A merge never replaces any other object.
    record Swap(Pin partner, Result output) {}
    static Swap swap(Frame f, Result r, Pin base, Pin lamp, Pin candidate, int extra) {
        if (candidate == null || lamp == null)
            return null;
        if (f.lane() == null && base == null && f.meters() < 20)
            return null;
        Box b = candidate.body();
        int height = f.lane() == null ? f.height() : SizeTest.size(48);
        if (Math.abs(b.h() - (height + extra)) > .01 || !b.pad(6).fits(f.clip()))
            return null;
        for (Box fixed : f.fixed())
            if (fixed.kind().equals("app") ? b.hits(fixed) : b.hits(fixed.pad(8)))
                return null;
        List<Pin> out = new ArrayList<>();
        for (Pin p : r.pins())
            if (p != base && p != lamp) {
                if (p.body().pad(8).hits(b))
                    return null;
                out.add(p);
            }
        out.add(candidate);
        Result combined = new Result(out, "joined");
        if (!ok(candidate, f, combined))
            throw new AssertionError("bad union");
        return new Swap(candidate, combined);
    }

    // A small tab hanging under the existing host has its own rectangle.
    // The body above it never moves merely to make the seconds fit.
    static Swap attach(Frame f, Result r, Pin base, Pin lamp, int height) {
        if (base == null || lamp == null)
            return null;
        Swap anchored = swap(f, r, base, lamp, base, 0);
        if (anchored == null || height == 0)
            return anchored;
        Box b = base.body();
        Box tab = new Box("seconds", b.x() - 23, b.b(), b.x() + 23, b.b() + height);
        if (!tab.pad(6).fits(f.clip()))
            return null;
        if (base.leg().equals("BOTTOM_CENTER"))
            return null;
        for (Box fixed : f.fixed())
            if (fixed.kind().equals("app") ? tab.hits(fixed) : tab.hits(fixed.pad(8)))
                return null;
        for (Pin p : r.pins())
            if (p != base && p != lamp && p.body().pad(8).hits(tab))
                return null;
        return anchored;
    }

    static class Meter {
        long turnPairs, signMoves, big, gaps, turnTicks, allFit, clear, visible, laneMoves, laneBig;
        long lampMoves, switches, switchesSeen, joinTicks, joinStarts, quick, joinTurns, joinsInTarget;
        long usablePairs, ownClean, justLiteral, requested, joinedRequest, together, laneClear, signalClear;
        long seen, cleanOnce, pairTurns, pairedTicks, longTransitions, missingTimer, rawInputs;
        long literalJoined, allNeededClear, hostLightHits, joinedMiss, joinedAtTwo, bothInputs,
            inputsWithLamp;
        long tightMoves, tightJumps, tightLampMoves, closeGaps, combinedTicks, soloTicks;
        int turn, last, lastSwitch, lastChange, lastDir;
        boolean seenTurn, cleanTurn, seenPair, joinedTurn, wasMerged, wasOwn;
        Pin prev, prevLane;
        Map<Integer, String> prevLamps = new HashMap<>();
        Map<Integer, Pin> priorShown = new HashMap<>();

        void update(Frame f, Result r, boolean merged, boolean eligible, boolean pressure, boolean literal) {
            if (turn != f.turn()) {
                turn = f.turn();
                prev = prevLane = null;
                last = lastSwitch = lastChange = lastDir = -100;
                seenTurn = cleanTurn = seenPair = joinedTurn = wasMerged = wasOwn = false;
            }
            var own = source(f);
            Pin sign = find(r, "turn", turn);
            Pin lane = find(r, "lane", turn);
            Pin root = f.lane() == null ? sign : lane;
            if (merged) {
                if (own == null || !ok(root, f, r) || find(r, "light", own.id()) != null)
                    throw new AssertionError("lost meaning");
                joinTicks++;
                if (!joinedTurn)
                    joinTurns++;
                joinedTurn = true;
                if (!wasMerged)
                    joinStarts++;
            }
            if (merged != wasMerged && (wasOwn || own != null)) {
                switches++;
                if (lastSwitch >= 0 && f.tick() - lastSwitch <= 10)
                    quick++;
                lastSwitch = f.tick();
                if (wasOwn && own != null)
                    switchesSeen++;
            }
            wasMerged = merged;
            wasOwn = own != null;
            if (sign != null) {
                if (prev != null && f.tick() == last + 1) {
                    turnPairs++;
                    int direction = Integer.signum(Trial.side(sign) - Trial.side(prev));
                    if (direction != 0) {
                        signMoves++;
                        if (own != null)
                            tightMoves++;
                        if (lastChange >= 0 && f.tick() - lastChange <= 10 && direction == -lastDir)
                            longTransitions++;
                        lastChange = f.tick();
                        lastDir = direction;
                    }
                    if (delta(sign, prev) >= 80 - .001) {
                        big++;
                        if (own != null)
                            tightJumps++;
                    }
                } else {
                    if (prev != null) {
                        gaps++;
                        if (own != null)
                            closeGaps++;
                    }
                    lastChange = -100;
                }
                last = f.tick();
                prev = sign;
            }
            if (prevLane != null && lane != null) {
                if (!prevLane.leg().equals(lane.leg()))
                    laneMoves++;
                if (delta(lane, prevLane) >= 80 - .001)
                    laneBig++;
            }
            prevLane = lane;
            for (Pin p : r.pins())
                if (p.kind().equals("light")) {
                    String before = prevLamps.put(p.id(), p.leg());
                    if (before != null && !before.equals(p.leg()))
                        lampMoves++;
                }
            prevLamps.keySet().removeIf(
                id -> (merged && own.id() == id) || f.lights().stream().noneMatch(l -> l.id() == id));
            Map<Integer, Pin> next = new HashMap<>();
            for (Light l : f.lights()) {
                Pin current = merged && own.id() == l.id() ? root : find(r, "light", l.id());
                Pin before = priorShown.get(l.id());
                if (current != null) {
                    next.put(l.id(), current);
                    if (before != null && Math.hypot(current.body().x() - before.body().x(),
                                                     current.body().y() - before.body().y()) >= 40)
                        tightLampMoves++;
                } else
                    missingTimer++;
            }
            priorShown = next;
            if (!Main.target(f))
                return;
            turnTicks++;
            if (sign != null) {
                visible++;
                if (!seenTurn)
                    seen++;
                seenTurn = true;
            }
            boolean turnOK = ok(sign, f, r);
            if (turnOK) {
                clear++;
                if (!cleanTurn)
                    cleanOnce++;
                cleanTurn = true;
            }
            boolean all =
                r.pins().size() + (merged ? 1 : 0) == 1 + f.lights().size() + (f.lane() == null ? 0 : 1);
            if (all)
                for (Pin p : r.pins())
                    if (!ok(p, f, r))
                        all = false;
            if (all)
                allFit++;
            if (f.lanes() > 0 && !f.lights().isEmpty())
                inputsWithLamp++;
            if (own == null)
                return;
            if (f.lights().size() == 2)
                bothInputs++;
            if (merged && f.lights().size() == 2)
                joinedAtTwo++;
            if (merged && literal)
                literalJoined++;
            if (pressure && all)
                allNeededClear++;
            if (merged && !turnOK)
                joinedMiss++;
            if (root != null && !merged) {
                Pin light = find(r, "light", own.id());
                if (light != null && root.body().hits(light.body()))
                    hostLightHits++;
            }
            rawInputs++;
            if (!seenPair)
                pairTurns++;
            seenPair = true;
            if (literal)
                justLiteral++;
            if (pressure)
                requested++;
            if (merged) {
                joinsInTarget++;
                if (pressure)
                    joinedRequest++;
                if (f.lane() == null)
                    combinedTicks++;
                else
                    soloTicks++;
            }
            if (all)
                together++;
            boolean hostOK = ok(root, f, r);
            boolean lampOK = merged || ok(find(r, "light", own.id()), f, r);
            if (hostOK)
                laneClear++;
            if (lampOK)
                signalClear++;
            if (hostOK && lampOK)
                ownClean++;
            if (eligible) {
                usablePairs++;
                if (hostOK && lampOK)
                    pairedTicks++;
            }
        }

        void print(String key) throws Exception {
            System.out.print(key);
            for (var field : Meter.class.getDeclaredFields())
                if (field.getType() == long.class)
                    System.out.print("," + field.getLong(this));
            System.out.println();
        }
    }

    static final class Policy {
        final int height;
        final String mode;
        final Meter meter = new Meter();
        boolean on;
        int streak, turn, since;
        boolean used;
        Policy(int height, String mode) {
            this.height = height;
            this.mode = mode;
        }
        void step(Frame f, Result r, Swap swap, boolean linked, boolean pressure, boolean literal,
                  boolean poor) {
            if (turn != f.turn()) {
                turn = f.turn();
                used = false;
                on = false;
                streak = 0;
                since = 0;
            }
            boolean wanted = switch (mode) {
                case "literal" -> literal;
                case "pin", "tab", "once", "rescue", "pinOnce", "quiet", "solo" -> pressure && poor;
                case "one" -> pressure && f.lights().size() == 1;
                case "start" -> pressure && (host(f, r) == null || literal);
                case "never" -> false;
                default -> pressure;
            };
            boolean capped =
                mode.equals("once") || mode.equals("pinOnce") || mode.equals("quiet") || mode.equals("solo");
            if (swap == null || (capped && used && !on) ||
                ((mode.equals("one") || mode.equals("solo")) && f.lights().size() != 1)) {
                streak = since = 0;
                on = false;
            } else {
                streak = wanted ? streak + 1 : 0;
                since = wanted ? 0 : since + 1;
                if (mode.equals("instant") || mode.equals("literal"))
                    on = wanted;
                else if (streak >= (mode.equals("quiet") || mode.equals("solo") ? 4 : 2))
                    on = true;
                else if (mode.equals("release") && since >= 3)
                    on = false;
            }
            if (on)
                used = true;
            meter.update(f, on ? swap.output() : r, on, linked, pressure, literal);
        }
    }
    public static void main(String[] args) throws Exception {
        int count = Integer.parseInt(args[0]);
        int[] sizes = Arrays.stream(args[1].split(",")).mapToInt(Integer::parseInt).toArray();
        if (sizes[0] != 0)
            throw new IllegalArgumentException("First height must be zero");
        SizeTest.turn = 90;
        SizeTest.light = 70;
        String[] modes = {"never", "literal", "instant", "release", "hold",    "rescue", "one",
                          "start", "once",    "pin",     "tab",     "pinOnce", "quiet",  "solo"};
        List<Policy> policies = new ArrayList<>();
        for (int h : sizes)
            for (String mode : modes) {
                if (mode.equals("never") && h != 0 ||
                    (mode.startsWith("pin") || mode.equals("quiet") || mode.equals("solo")) && h != 0 ||
                    mode.equals("tab") && h != 22)
                    continue;
                policies.add(new Policy(h, mode));
            }
        for (int i = 1; i <= count; i++) {
            List<Frame> frames = World.route(i, true);
            Baseline normal = new Baseline();
            Map<Integer, Baseline> variants = new HashMap<>();
            for (int h : sizes) {
                Baseline test = new Baseline();
                test.laneExtra(h);
                variants.put(h, test);
            }
            for (var p : policies) {
                p.meter.turn = -1;
                p.meter.prevLamps.clear();
                p.meter.priorShown.clear();
                p.turn = -1;
            }
            boolean hasPair = frames.stream().anyMatch(f -> source(f) != null);
            for (Frame input : frames) {
                Frame f = SizeTest.scaled(input);
                Result r = normal.step(f);
                Light own = source(f);
                Pin host = host(f, r);
                Pin lamp = own == null ? null : find(r, "light", own.id());
                Map<Integer, Swap> choices = new HashMap<>();
                boolean literal = host != null && lamp != null && host.body().hits(lamp.body());
                boolean pressure = literal;
                boolean poor = !ok(host, f, r) || !ok(lamp, f, r);
                if (hasPair)
                    for (int h : sizes) {
                        Frame other = alternative(f, own, h);
                        Result alt = variants.get(h).step(other);
                        if (lamp == null)
                            continue;
                        Pin candidate = host(other, alt);
                        if (h == 0 && candidate != null && candidate.body().hits(lamp.body()) &&
                            !same(host, candidate))
                            pressure = true;
                        choices.put(h, swap(f, r, host, lamp, candidate, h));
                    }
                for (Policy p : policies) {
                    Swap selected = choices.get(p.height);
                    if (p.mode.startsWith("pin") || p.mode.equals("quiet") || p.mode.equals("solo") ||
                        p.mode.equals("tab"))
                        selected = attach(f, r, host, lamp, p.height);
                    p.step(f, r, selected, lamp != null, pressure, literal, poor);
                }
            }
        }
        System.out.print("policy");
        for (var field : Meter.class.getDeclaredFields())
            if (field.getType() == long.class)
                System.out.print("," + field.getName());
        System.out.println();
        for (Policy p : policies)
            p.meter.print(p.mode + "_" + p.height);
    }
}
