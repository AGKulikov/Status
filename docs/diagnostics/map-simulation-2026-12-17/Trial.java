// SPDX-License-Identifier: GPL-3.0-or-later
package ru.natro.navigation;

import java.util.*;

/** Laboratory policy only. No access to future frames, device or production SDK. */
final class Trial {
    static final String[] LEGS = {"BOTTOM_LEFT", "BOTTOM_RIGHT", "LEFT_CENTER", "RIGHT_CENTER",
        "BOTTOM_CENTER", "TOP_LEFT", "TOP_RIGHT", "TOP_CENTER"};
    static final int[] SIDE = {22, 38, 54, 70, 30, 46, 62, 18, 14, 78};
    static final int[] CORNER = {16, 24, 32, 40, 48, 56};
    final boolean adapt, buffer, lock, staging;
    Trial(boolean adapt, int mode) {
        this.adapt = adapt;
        buffer = mode >= 1;
        lock = mode == 2;
        staging = mode == 3;
    }
    // Optional cache of geometry only. No previous maneuver or distance bitmap is reused.
    private final Map<Slot, Integer> cached = new LinkedHashMap<>(16, .75f, true);
    int tasks;
    private Slot remember(Slot slot) {
        if (cached.get(slot) == null) {
            cached.put(slot, f.tick() + f.delay());
            tasks++;
            if (cached.size() > 8)
                cached.remove(cached.keySet().iterator().next());
        }
        return slot;
    }
    private boolean available(Slot slot) {
        Integer due = cached.get(slot);
        return due != null && due <= f.tick();
    }
    private static int side(Slot s) {
        return s.leg.endsWith("_LEFT") || s.leg.startsWith("LEFT_")  ? 1
            : s.leg.endsWith("_RIGHT") || s.leg.startsWith("RIGHT_") ? -1
                                                                     : 0;
    }
    // Keep a valid current orientation. A standby with a different side is a
    // last resort, not a reason to alternate between it and the newly ready slot.
    private Pin retained(Plan plan, List<Choice> choices, List<Pin> pins) {
        Slot prior = sign.live;
        Slot first = remember(plan.turn.slot);
        Slot best = null;
        double score = Double.POSITIVE_INFINITY;
        Slot spare = null;
        for (Choice c : choices) {
            Slot slot = c.slot;
            if (conflicts(c.pin.body(), pins))
                continue;
            if (!cached.containsKey(slot) && spare == null && slot.gap <= 22 && side(slot) != side(first))
                spare = slot;
            if (!available(slot))
                continue;
            double cost = c.cost;
            if (prior != null) {
                if (slot.equals(prior))
                    cost -= 450;
                if (side(slot) != side(prior))
                    cost += 550;
            }
            if (cost < score) {
                score = cost;
                best = slot;
            }
        }
        if (best != null)
            cached.get(best);
        cached.get(first);
        if (spare != null && cached.size() < 8)
            remember(spare);
        if (best == null)
            return null;
        if (!best.equals(prior))
            sign.changed = f.tick();
        sign.live = best;
        return turn(best);
    }
    // Staged change. Consider only the measured bodies at the current tick when
    // confirming a switch. A pending or predicted slot cannot force the visible one out.
    private Pin stage(Plan plan, List<Choice> choices, List<Pin> pins) {
        Slot live = sign.live;
        Pin current = live == null ? null : turn(live);
        boolean valid = live != null && !forbidden(current.body()) && !conflicts(current.body(), pins);
        if (valid)
            cached.get(live);
        Slot first = remember(plan.turn.slot);
        if (cached.size() < 8) {
            for (Choice c : choices) {
                if (!cached.containsKey(c.slot) && !c.slot.leg.equals(first.leg)
                    && !conflicts(c.pin.body(), pins)) {
                    remember(c.slot);
                    break;
                }
            }
        }
        if (valid) {
            double amount = covered(current.body(), f.road());
            boolean acceptable = amount <= 12 || f.tick() - sign.changed < 10;
            if (acceptable || !available(first) || conflicts(plan.turn.pin.body(), pins)
                || covered(plan.turn.pin.body(), f.road()) + 12 >= amount)
                return current;
        }
        Slot chosen = null;
        if (available(first) && !conflicts(plan.turn.pin.body(), pins))
            chosen = first;
        else
            for (Choice c : choices) {
                if (available(c.slot) && !conflicts(c.pin.body(), pins)) {
                    chosen = c.slot;
                    break;
                }
            }
        if (chosen == null)
            return valid ? current : null;
        if (!chosen.equals(live))
            sign.changed = f.tick();
        sign.live = chosen;
        return turn(chosen);
    }
    private Pin buffered(Plan plan, List<Choice> choices, List<Pin> pins) {
        if (staging)
            return stage(plan, choices, pins);
        if (lock)
            return retained(plan, choices, pins);
        // Start the same 400 ms clock and wait the same upload delay as the first policy.
        // Prepare the selected position plus one spare each step, no lookahead.
        Slot first = remember(plan.turn.slot);
        for (Choice c : choices)
            if (!cached.containsKey(c.slot) && !c.slot.leg.equals(first.leg)
                && !conflicts(c.pin.body(), pins)) {
                remember(c.slot);
                break;
            }
        Slot selected = null;
        if (available(first) && !conflicts(plan.turn.pin.body(), pins))
            selected = first;
        if (selected == null)
            for (Choice c : choices) {
                if (available(c.slot) && !conflicts(c.pin.body(), pins)) {
                    selected = c.slot;
                    break;
                }
            }
        if (selected == null)
            return null;
        if (!selected.equals(sign.live))
            sign.changed = f.tick();
        sign.live = selected;
        return turn(selected);
    }
    private record Slot(String leg, int gap, boolean compact) {}
    private record Choice(Slot slot, Pin pin, double cost) {}
    private static class State {
        Slot live, waiting;
        int ready, changed;
        void plan(Slot goal, int tick, int delay) {
            if (Objects.equals(live, goal)) {
                waiting = null;
                return;
            }
            if (!Objects.equals(goal, waiting)) {
                waiting = goal;
                ready = tick + delay;
            }
            if (tick >= ready) {
                live = waiting;
                waiting = null;
                changed = tick;
            }
        }
        Slot preferred() {
            return waiting != null ? waiting : live;
        }
    }
    private final Map<Integer, State> lamps = new HashMap<>();
    private State sign = new State();
    private Slot stripe;
    private int maneuver = -1, stable = -1;
    private boolean entered;
    private Pt last;
    private float dx, dy;
    private Frame f;
    private Box safe;
    private List<Box> obstacles;
    static Box safe(Frame f) {
        return f.clip().pad(f.hud() ? -21 : -6);
    }
    static boolean eligible(Frame f, int h) {
        float car = f.road().get(0).y();
        double pitch = Math.abs(car - (car - 5f * World.ppm(f.route(), f.turn(), f.tick(), f.hud()))) / 5d;
        float limit = safe(f).t() + h;
        return f.meters() >= 20 && f.meters() <= 800 && f.tip().y() >= limit && pitch > 0
            && car - f.meters() * pitch >= limit;
    }
    static int side(Pin p) {
        return p.leg().endsWith("_LEFT") || p.leg().startsWith("LEFT_")  ? 1
            : p.leg().endsWith("_RIGHT") || p.leg().startsWith("RIGHT_") ? -1
                                                                         : 0;
    }
    private static boolean high(String leg) {
        return leg.startsWith("BOTTOM_");
    }
    private static int quality(String leg) {
        return high(leg) && !leg.endsWith("CENTER") ? 100 : leg.equals("TOP_CENTER") ? 25 : 75;
    }
    static Box card(String kind, Pt q, String leg, int gap, int w, int h) {
        float x = q.x(), y = q.y();
        boolean left = leg.startsWith("LEFT_") || leg.endsWith("_LEFT");
        boolean right = leg.startsWith("RIGHT_") || leg.endsWith("_RIGHT");
        float l = left ? x + gap : right ? x - gap - w : x - w * .5f;
        float t = leg.startsWith("TOP_") ? y + gap : high(leg) ? y - gap - h : y - h * .5f;
        return new Box(kind, l, t, l + w, t + h);
    }
    private static Pin signal(Light light, Slot slot) {
        Pt q = light.point();
        String leg = slot.leg();
        boolean centre = leg.endsWith("CENTER");
        int w = slot.gap - (centre ? 11 : 0), h = centre ? 86 : 67;
        float x = q.x() - (centre ? w * .5f : leg.endsWith("LEFT") ? 8 : w - 8);
        float y = q.y() - (high(leg) ? h - 16 : 0);
        return new Pin("light", light.id(), leg, q, new Box("light", x, y, x + w, y + h), false);
    }
    private Pin turn(Slot a) {
        int w = f.width() - (a.compact ? 12 : 0), h = f.height() - (a.compact ? 6 : 0);
        Box body = card("turn", f.tip(), a.leg, a.gap, w, h);
        return new Pin("turn", f.turn(), a.leg, f.tip(), body, a.compact);
    }
    private static float overlap(Box a, Box b) {
        float w = Math.min(a.r(), b.r()) - Math.max(a.l(), b.l());
        float h = Math.min(a.b(), b.b()) - Math.max(a.t(), b.t());
        return w > 0 && h > 0 ? w * h : 0;
    }
    private static float outside(Box a, Box b) {
        return a.w() * a.h() - overlap(a, b);
    }
    static boolean collide(Box a, Box b) {
        return a.l() < b.r() + 8 && a.r() > b.l() - 8 && a.t() < b.b() + 8 && a.b() > b.t() - 8;
    }
    private boolean forbidden(Box box) {
        if (!box.fits(safe))
            return true;
        for (Box b : obstacles)
            if (b.hits(box))
                return true;
        return false;
    }
    // Length of a projected polyline inside a rectangle, excluding point contacts.
    static double covered(Box box, List<Pt> road) {
        double sum = 0;
        Pt p = road.get(0);
        for (int i = 1; i < road.size(); i++) {
            Pt a = p;
            p = road.get(i);
            if (Math.min(a.x(), p.x()) >= box.r() || Math.max(a.x(), p.x()) <= box.l()
                || Math.min(a.y(), p.y()) >= box.b() || Math.max(a.y(), p.y()) <= box.t())
                continue;
            double vx = p.x() - a.x(), vy = p.y() - a.y(), start = 0, end = 1;
            if (vx != 0) {
                double m = (box.l() - a.x()) / vx, n = (box.r() - a.x()) / vx;
                start = Math.max(start, Math.min(m, n));
                end = Math.min(end, Math.max(m, n));
            }
            if (vy != 0) {
                double m = (box.t() - a.y()) / vy, n = (box.b() - a.y()) / vy;
                start = Math.max(start, Math.min(m, n));
                end = Math.min(end, Math.max(m, n));
            }
            if (end > start)
                sum += Math.sqrt(vx * vx + vy * vy) * (end - start);
        }
        return sum;
    }
    private double fixedCost(Box b) {
        // Deduplicate the same physical area: use the worst fixed incursion.
        double penalty = 0;
        for (Box x : obstacles)
            if (b.hits(x))
                penalty = Math.max(penalty, 100_000 + overlap(x, b));
        if (!b.fits(safe))
            penalty += 110_000 + outside(b, safe);
        return penalty;
    }
    private static double pair(Pin a, Pin b) {
        if (a == null || b == null || !collide(a.body(), b.body()))
            return 0;
        float area = overlap(a.body(), b.body());
        return area > 0 ? 110_000 + area : 2000;
    }
    private List<Choice> lampChoices(Light light) {
        State s = lamps.computeIfAbsent(light.id(), k -> new State());
        List<Choice> out = new ArrayList<>(6);
        for (String side : LEGS) {
            if (side.startsWith("LEFT_") || side.startsWith("RIGHT_"))
                continue;
            Slot k = new Slot(side, light.seconds() >= 10 ? 107 : 94, false);
            Pin p = signal(light, k);
            double cost = fixedCost(p.body()) + 1.3 * covered(p.body(), f.road());
            if (!k.equals(s.preferred()))
                cost += s.live != null ? (buffer ? (lock ? 2200 : 4800) : 105) : 15;
            if (buffer && s.live != null && !s.live.leg.equals(side) && f.tick() - s.changed < 10)
                cost += lock ? 3300 : 4100;
            out.add(new Choice(k, p, cost));
        }
        return out;
    }
    private List<Choice> lanes() {
        if (f.lane() == null)
            return Collections.singletonList(null);
        List<Choice> out = new ArrayList<>(8);
        for (String name : LEGS) {
            Slot slot = new Slot(name, 16, false);
            Box b = card("lane", f.lane(), name, 16, 100, 48);
            out.add(new Choice(slot, new Pin("lane", f.turn(), name, f.lane(), b, false),
                fixedCost(b) + 2 * covered(b, f.road()) + (slot.equals(stripe) ? 0 : 110)));
        }
        return out;
    }
    private static boolean near(Box box, Box region, float m) {
        return box.l() - region.l() < m || region.r() - box.r() < m || box.t() - region.t() < m
            || region.b() - box.b() < m;
    }
    private boolean exposed(Box box) {
        Box soon = new Box("future", box.l() + dx, box.t() + dy, box.r() + dx, box.b() + dy);
        // No forward projection of an unknown moving object.
        if (!soon.fits(safe))
            return true;
        for (Box b : obstacles)
            if ((b.kind().equals("app") || b.kind().equals("cursor")) && soon.hits(b))
                return true;
        return false;
    }
    private List<Choice> candidates(boolean canStart) {
        List<Choice> out = new ArrayList<>();
        boolean small = adapt && f.lanes() <= 3;
        int age = 200 * (f.tick() - sign.changed);
        boolean original = entered || eligible(f, f.height());
        if (canStart)
            for (int compact = 0; compact <= (small ? 1 : 0); compact++) {
                if (compact == 0 && !original)
                    continue;
                for (String leg : LEGS) {
                    int[] gaps = leg.endsWith("_CENTER") ? SIDE : CORNER;
                    for (int gap : gaps) {
                        Slot slot = new Slot(leg, gap, compact == 1);
                        Pin p = turn(slot);
                        Box b = p.body();
                        if (forbidden(b))
                            continue;
                        double road = covered(b, f.road());
                        if (gap > 22 && road > 0 && !(staging && slot.equals(sign.live)))
                            continue;
                        double cost = 100 - quality(leg) + gap * .7 + Math.min(380, road * 6);
                        if (compact == 1)
                            cost += f.hud() ? 55 : 100;
                        if (near(b, safe, 5))
                            cost += 24;
                        if (exposed(b))
                            cost += f.hud() ? 90 : 130;
                        if (slot.equals(sign.live)) {
                            cost -= 90;
                            if (age < 2000)
                                cost -= 200;
                            else if (age <= 5000 && quality(leg) > 20 && quality(leg) > 60)
                                cost -= 125;
                        }
                        if (slot.equals(sign.waiting))
                            cost -= 130;
                        if (buffer && sign.live != null && !slot.leg.equals(sign.live.leg))
                            cost += 55;
                        if (lock && sign.live != null && side(slot) != side(sign.live))
                            cost += 400;
                        if (lock && gap > 22)
                            cost += 125;
                        if (staging && slot.equals(sign.live) && road <= 12)
                            cost -= 65;
                        out.add(new Choice(slot, p, cost));
                    }
                }
            }
        out.sort(Comparator.comparingDouble(Choice::cost));
        return out;
    }
    private record Plan(Choice turn, Choice lane, Choice a, Choice b) {}
    private Plan select(List<Choice> turns, List<Choice> lanes, List<Choice> a, List<Choice> b) {
        double best = Double.POSITIVE_INFINITY;
        Plan plan = null;
        for (Choice one : a)
            for (Choice two : b) {
                Pin x = one == null ? null : one.pin, y = two == null ? null : two.pin;
                double base = (one == null ? 0 : one.cost) + (two == null ? 0 : two.cost) + pair(x, y);
                if (base - 600 > best)
                    continue;
                for (Choice l : lanes) {
                    Pin line = l == null ? null : l.pin;
                    double sum = base + (l == null ? 0 : l.cost) + pair(x, line) + pair(y, line);
                    if (sum - 600 > best)
                        continue;
                    Choice chosen = null;
                    for (Choice c : turns) {
                        Box t = c.pin.body();
                        if (x != null && collide(x.body(), t) || y != null && collide(y.body(), t)
                            || line != null && collide(line.body(), t))
                            continue;
                        chosen = c;
                        break;
                    }
                    sum += chosen == null ? 8000 : chosen.cost;
                    if (sum < best) {
                        best = sum;
                        plan = new Plan(chosen, l, one, two);
                    }
                }
            }
        return Objects.requireNonNull(plan);
    }
    private static boolean conflicts(Box a, List<Pin> visible) {
        for (Pin p : visible)
            if (collide(a, p.body()))
                return true;
        return false;
    }
    private void clear() {
        stable = -1;
        entered = false;
        sign = new State();
    }
    Result step(Frame frame) {
        f = frame;
        if (f.turn() != maneuver) {
            maneuver = f.turn();
            cached.clear();
            clear();
            stripe = null;
            last = null;
            dx = dy = 0;
        }
        if (last != null) {
            // Exponential damping, about two layout intervals ahead. Soft preference only.
            dx = forecast(dx, f.tip().x() - last.x());
            dy = forecast(dy, f.tip().y() - last.y());
        }
        last = f.tip();
        safe = safe(f);
        obstacles = new ArrayList<>(f.fixed().size());
        for (Box b : f.fixed()) {
            Box v = b.kind().equals("app") ? b : b.pad(8);
            if (!obstacles.contains(v))
                obstacles.add(v);
        }
        List<Light> lights = f.lights();
        if (lights.size() > 2)
            throw new AssertionError("Unsupported signal count");
        lamps.keySet().removeIf(id
            -> lights.isEmpty()
                || (lights.get(0).id() != id && (lights.size() == 1 || lights.get(1).id() != id)));
        List<Choice> none = Collections.singletonList(null);
        List<Choice> a = lights.isEmpty() ? none : lampChoices(lights.get(0));
        List<Choice> b = lights.size() < 2 ? none : lampChoices(lights.get(1));
        boolean visible = f.tip().x() >= 0 && f.tip().y() >= 0 && f.tip().x() < (f.hud() ? 728 : 1920)
            && f.tip().y() < (f.hud() ? 190 : 720) && f.meters() <= 800;
        boolean start = visible && (entered || eligible(f, f.height() - (adapt && f.lanes() <= 3 ? 6 : 0)));
        List<Choice> choices = candidates(start);
        Plan plan = select(choices, lanes(), a, b);
        List<Pin> pins = new ArrayList<>(4);
        for (int j = 0; j < lights.size(); j++) {
            Light light = lights.get(j);
            State m = lamps.get(light.id());
            if (m.waiting != null && f.tick() >= m.ready) {
                m.live = m.waiting;
                m.waiting = null;
                m.changed = f.tick();
            }
            m.plan((j == 0 ? plan.a : plan.b).slot, f.tick(), f.delay());
            if (m.live != null)
                pins.add(signal(light, m.live));
        }
        stripe = plan.lane == null ? null : plan.lane.slot;
        if (plan.lane != null)
            pins.add(plan.lane.pin);
        String reason = "no_room";
        if (plan.turn == null) {
            if (!start)
                reason = "outside_approach";
            clear();
        } else {
            if (stable < 0)
                stable = f.now();
            boolean ready = entered || f.now() - stable >= 400;
            reason = "waiting";
            if (buffer) {
                Pin p = ready ? buffered(plan, choices, pins) : null;
                if (p != null) {
                    pins.add(p);
                    entered = true;
                    reason = "route";
                } else {
                    entered = false;
                    sign.live = null;
                }
                return new Result(pins, reason);
            }
            if (ready)
                sign.plan(plan.turn.slot, f.tick(), f.delay());
            if (sign.live != null) {
                Pin p = turn(sign.live);
                if (!forbidden(p.body()) && !conflicts(p.body(), pins)
                    && (entered || eligible(f, (int) Math.round(p.body().h())))) {
                    pins.add(p);
                    entered = true;
                    reason = "route";
                } else {
                    // A free, chosen replacement may already be uploading. Never show the blocked one.
                    sign.live = null;
                    entered = false;
                    reason = "blocked";
                }
            }
        }
        return new Result(pins, reason);
    }
    private static float forecast(float old, float delta) {
        return Math.abs(delta) > 64 ? 0 : Math.max(-48, Math.min(48, .58f * old + .84f * delta));
    }
}
