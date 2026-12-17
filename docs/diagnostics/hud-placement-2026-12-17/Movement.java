// SPDX-License-Identifier: GPL-3.0-or-later
package ru.natro.navigation;

import java.io.PrintWriter;

/** Measure movement of the same sign relative to its own moving route anchor. */
final class Movement {
    static final String HEADER = "route,screen,turn,pairs,directSide,gapSide,leg,shift,px40,px80,"
        + "gapPairs,gap40,gap80,maxShift,turnFixed,turnOutside,turnLane,turnSignal,"
        + "clearTicks,clearPairs,clearSide,clear40,clear80,firstJumpTick,reversal";
    Pin last;
    int time = -1, pairs, directSide, gapSide, leg, shift, px40, px80, gapPairs, gap40, gap80;
    int fixed, outside, lane, signal, clear, clearPairs, clearSide, clear40, clear80;
    int firstJump = -1, lastChange = -100, lastDir, reversal;
    boolean wasClear;
    double maxShift;

    void add(Frame f, Result r) {
        for (Pin p : r.pins()) if (p.kind().equals("turn")) {
            Box b = p.body();
            if (!b.fits(f.clip())) outside++;
            for (Box box : f.fixed()) if (box.hits(b)) { fixed++; break; }
            boolean hitLight = false;
            for (Pin x : r.pins()) if (x != p && x.body().hits(b)) {
                if (x.kind().equals("lane")) lane++;
                if (x.kind().equals("light")) hitLight = true;
            }
            if (hitLight) signal++;
            boolean ok = Main.target(f) && !Main.conflict(p, f, r.pins());
            if (ok) clear++;
            if (last != null) {
                double dx = ((double)b.x()-p.point().x())-((double)last.body().x()-last.point().x());
                double dy = ((double)b.y()-p.point().y())-((double)last.body().y()-last.point().y());
                double d = Math.hypot(dx,dy);
                int direction = Integer.signum(Trial.side(p)-Trial.side(last));
                if (time + 1 == f.tick()) {
                    pairs++;
                    if (direction != 0) {
                        directSide++;
                        if (f.tick()-lastChange <= 10 && direction == -lastDir) reversal++;
                        lastChange = f.tick();
                        lastDir = direction;
                    }
                    if (!p.leg().equals(last.leg())) leg++;
                    if (d >= 1 - 1e-3) shift++;
                    if (d >= 40 - 1e-3) px40++;
                    if (d >= 80 - 1e-3) {
                        px80++;
                        if (firstJump < 0) firstJump = f.tick();
                    }
                    maxShift = Math.max(d,maxShift);
                    if (ok && wasClear) {
                        clearPairs++;
                        if (direction != 0) clearSide++;
                        if (d >= 40 - 1e-3) clear40++;
                        if (d >= 80 - 1e-3) clear80++;
                    }
                } else {
                    gapPairs++;
                    if (direction != 0) gapSide++;
                    if (d >= 40 - 1e-3) gap40++;
                    if (d >= 80 - 1e-3) gap80++;
                    lastChange = -100;
                }
            }
            last = p;
            time = f.tick();
            wasClear = ok;
        }
    }

    void emit(Frame f, Main.Counts c, PrintWriter out) {
        if (directSide + gapSide != c.flips || clear != c.visible - c.hitTarget ||
                pairs + gapPairs != Math.max(0,c.signs-1)) throw new AssertionError("lost frame");
        out.println(f.route()+","+(f.hud()?"hud":"cluster")+","+f.turn()+","+pairs+","+directSide+","
            +gapSide+","+leg+","+shift+","+px40+","+px80+","+gapPairs+","+gap40+","+gap80+","
            +maxShift+","+fixed+","+outside+","+lane+","+signal+","+clear+","+clearPairs+","
            +clearSide+","+clear40+","+clear80+","+firstJump+","+reversal);
    }
}
