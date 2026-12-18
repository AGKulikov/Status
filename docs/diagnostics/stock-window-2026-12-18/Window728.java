// SPDX-License-Identifier: GPL-3.0-or-later
package ru.natro.navigation;
import java.io.*;
import java.util.*;
/** Projected demand only. No claims about actual application layout or final pixels. */
public final class Window728 {
    static final String[] LEGS = {"BOTTOM_LEFT", "BOTTOM_RIGHT", "BOTTOM_CENTER", "LEFT_CENTER",
        "RIGHT_CENTER", "TOP_LEFT", "TOP_RIGHT", "TOP_CENTER"};
    static final int[] SCORES = {100, 100, 75, 75, 75, 75, 75, 25};
    static class Row {
        int steps, good, lost, episodes, tail, unseen, excluded, initial, later;
        int n, valid, near, nearOK, withLight, lightOK, with2, twoOK, combined, combinedOK;
        int holes, worst, isolated, episodes5, turnGaps, turnTails;
        int pairDemand, both, secondNoSlot, firstNoSlot, neither;
        int prevTick = -1;
        boolean gapOnTurn, seenTurn;
        void endWindow() {
            if (seenTurn && holes > 0) {
                tail += holes;
                turnTails++;
            }
            if (!seenTurn)
                initial += holes;
            seenTurn = false;
            holes = 0;
            prevTick = -1;
        }
        void endTurn() {
            endWindow();
            if (n == 0) {
                excluded++;
                return;
            }
            steps++;
            if (valid == 0)
                unseen++;
            if (gapOnTurn)
                turnGaps++;
            n = valid = 0;
            gapOnTurn = false;
        }
        void add(Frame f, boolean a, boolean b) {
            if (prevTick + 1 != f.tick())
                endWindow();
            prevTick = f.tick();
            n++;
            good += a ? 1 : 0;
            lost += a ? 0 : 1;
            valid += a ? 1 : 0;
            if (f.meters() <= 60) {
                near++;
                if (a)
                    nearOK++;
            }
            if (!f.lights().isEmpty()) {
                withLight++;
                if (a)
                    lightOK++;
            }
            if (f.lights().size() == 2) {
                with2++;
                if (a)
                    twoOK++;
            }
            if (f.lanes() > 0 && f.lane() == null) {
                combined++;
                if (a)
                    combinedOK++;
            }
            if (f.next() != null) {
                pairDemand++;
                if (a && b)
                    both++;
                else if (a)
                    secondNoSlot++;
                else if (b)
                    firstNoSlot++;
                else
                    neither++;
            }
            if (!a) {
                holes++;
                return;
            }
            if (holes != 0 && seenTurn) {
                episodes++;
                gapOnTurn = true;
                later += holes;
                worst = Math.max(worst, holes);
                if (holes == 1)
                    isolated++;
                if (holes >= 5)
                    episodes5++;
            }
            if (!seenTurn)
                initial += holes;
            seenTurn = true;
            holes = 0;
        }
        String show() {
            if (lost != initial + later + tail)
                throw new AssertionError();
            return "demand=" + (good + lost) + " fit=" + good + " noSlot=" + lost + " turns=" + steps
                + " excluded=" + excluded + " never=" + unseen + " gaps=" + episodes + " gapTurns="
                + turnGaps + " gapTicks=" + later + " oneTick=" + isolated + " atLeast1s=" + episodes5
                + " worst=" + worst + " tailEvents=" + turnTails + " tailTicks=" + tail
                + " earlyTicks=" + initial + " nearOK=" + nearOK + "/" + near + " lightOK=" + lightOK + "/"
                + withLight + " twoOK=" + twoOK + "/" + with2 + " combinedOK=" + combinedOK + "/" + combined
                + " pairDemand=" + pairDemand + " both=" + both + " onlyFirst=" + secondNoSlot
                + " onlySecond=" + firstNoSlot + " neither=" + neither;
        }
    }
    static List<Box> options(Frame f, Pt p, Frame dims, int mode) {
        List<Box> list = new ArrayList<>();
        if (p == null)
            return list;
        float scale = mode == 3 ? .75f : 1f;
        int w = Math.round(dims.width() * scale), h = Math.round(dims.height() * scale);
        for (int i = 0; i < LEGS.length; i++) {
            TurnBalloonLayout l = new TurnBalloonLayout(w, h, LEGS[i].endsWith("_CENTER") ? 22 : 16, LEGS[i]);
            float x = p.x() - l.tipX + l.left, y = p.y() - l.tipY + l.top;
            Box body = new Box(LEGS[i], x, y, x + w, y + h);
            if (!body.fits(f.clip()))
                continue;
            boolean skip = false;
            if (mode > 0)
                for (Box other : f.fixed()) {
                    if (mode == 1 && other.kind().equals("app"))
                        continue;
                    if (other.hits(body)) {
                        skip = true;
                        break;
                    }
                }
            if (!skip)
                list.add(body);
        }
        return list;
    }
    static void write(DataOutputStream stream, List<Box> opts) throws IOException {
        stream.writeByte(opts.size());
        for (Box b : opts) {
            int leg = Arrays.asList(LEGS).indexOf(b.kind());
            stream.writeByte(leg);
            stream.writeByte(SCORES[leg]);
            stream.writeFloat(b.l());
            stream.writeFloat(b.t());
            stream.writeFloat(b.r());
            stream.writeFloat(b.b());
        }
    }
    public static void main(String[] args) throws Exception {
        Row[] counts = {new Row(), new Row(), new Row(), new Row()};
        long total = 0;
        try (DataOutputStream data =
                 new DataOutputStream(new BufferedOutputStream(new FileOutputStream(args[0])))) {
            for (int route = 1; route <= 1000; route++) {
                List<Frame> frames = World.route(route, true);
                total += frames.size();
                Map<Integer, Frame> byTurn = new HashMap<>();
                for (Frame f : frames) byTurn.putIfAbsent(f.turn(), f);
                int last = 1;
                for (Frame f : frames) {
                    if (last != f.turn()) {
                        for (Row r : counts) r.endTurn();
                        last = f.turn();
                    }
                    Pt p = f.tip();
                    if (f.meters() < 20 || f.meters() > 800 || p.x() < 0 || p.x() >= 728 || p.y() < 0
                        || p.y() >= 190)
                        continue;
                    for (int i = 0; i < counts.length; i++) {
                        List<Box> a = options(f, p, f, i),
                                  b = options(f, f.next(), byTurn.get(f.turn() + 1), i);
                        counts[i].add(f, !a.isEmpty(), !b.isEmpty());
                        if (!a.isEmpty() && !b.isEmpty()) {
                            data.writeByte(i);
                            data.writeShort(route);
                            data.writeByte(f.turn());
                            data.writeShort(f.tick());
                            write(data, a);
                            write(data, b);
                        }
                    }
                }
                for (Row r : counts) r.endTurn();
            }
        }
        System.out.println("ticks=" + total);
        for (int i = 0; i < counts.length; i++) {
            Row r = counts[i];
            if (total != 382693 || r.good + r.lost != 300961 || r.steps != 6936 || r.pairDemand != 176494
                || r.both + r.secondNoSlot + r.firstNoSlot + r.neither != r.pairDemand)
                throw new AssertionError();
            System.out.println(i + " " + r.show());
        }
    }
}
