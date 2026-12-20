// SPDX-License-Identifier: GPL-3.0-or-later
package dezz.status.widget;

import java.util.List;
import dezz.status.widget.EcarxParkingWindowPolicy.*;
import dezz.status.widget.NavigatorWindowFramePolicy.Frame;

/** NOTIF-009, GATE-046. The clock below is synthetic and monotonic. */
public final class ParkingReplay {
    private static final Frame MAIN = new Frame(0, 0, 1920, 720);

    private static State classify(String owner, int display, Frame frame) {
        return EcarxParkingWindowPolicy.classify(MAIN, 0,
                List.of(new WindowSample(owner, display, 2038, 0, frame)));
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    public static void run() {
        String parking = "com.ecarx.parking";
        State visible = classify(parking, 0, new Frame(1500, 480, 2300, 840));
        State hidden = classify(parking, 0, new Frame(1920, 0, 2000, 500));
        check(visible == State.VISIBLE && hidden == State.HIDDEN, "intersection");
        for (int other : new int[] {1, 2, 3}) {
            check(classify(parking, other, MAIN) == State.HIDDEN, "wrong display " + other);
        }
        check(classify(parking + ".other", 0, MAIN) == State.HIDDEN, "wrong owner");
        System.out.println("parking.target\tТолько окно com.ecarx.parking на основном дисплее с видимым пересечением");

        var freshness = new FreshSnapshots();
        var state = new VisibilityState();
        Object[] old = {};
        state.observe(visible, 0);
        check(freshness.accept(old), "first read");
        state.observe(hidden, 1);
        check(!freshness.accept(old), "stale array");
        state.observe(EcarxParkingWindowPolicy.classify(MAIN, 0, null), 1_000_000);
        check(state.isActive() && !state.needsAbsenceConfirmation(), "UNKNOWN must not time out");
        check(freshness.accept(new Object[0]), "fresh read");
        state.observe(hidden, 1_000_100);
        state.observe(hidden, 1_000_279);
        check(state.isActive(), "early closure");
        state.observe(hidden, 1_000_280);
        check(!state.isActive(), "missing closure");
        System.out.println("parking.freshness\tПовтор массива и потеря чтения не снимают паузу. Повторное отсутствие подтверждено через 180 мс");
    }
}
