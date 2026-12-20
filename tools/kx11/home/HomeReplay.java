// SPDX-License-Identifier: GPL-3.0-or-later
package dezz.status.widget;

import android.app.Activity;
import android.os.Handler;
import android.os.SystemClock;
import dezz.status.widget.launcher.HomeTopBarPolicy;
import java.util.List;
import ru.natro.navigation.MapProbe;
import static dezz.status.widget.NavigatorWindowFramePolicy.*;
import static dezz.status.widget.StatusBarSurfaceContext.*;

/** Host + Navigator top-bar decisions. Synthetic delivery, no UI or Binder. */
public final class HomeReplay {
    static final Activity home = new Activity();
    static final Frame area = new Frame(0, 0, 1760, 720);
    static boolean continuous;
    static int changes;

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what + " at " + SystemClock.t + " ms");
    }

    static boolean hidden(boolean enabled, int display, boolean row) {
        return HomeTopBarPolicy.hideRow(enabled, display, row,
                isLauncherHomeForeground(), hideRowForDriverNavigator());
    }

    static void row(boolean expected) {
        check(hidden(true, 0, true) == expected, "expected driver row hidden=" + expected);
        check(!hidden(false, 0, true) && !hidden(true, 0, false), "disabled or another widget");
        for (int display = 1; display <= 3; display++)
            check(!hidden(true, display, true), "leaked to display " + display);
    }

    static void onChange() {
        ++changes;
        if (continuous) row(true);
    }

    static long launch(boolean enabled) {
        setDriverHomeResumed(home, true);
        setLauncherHomeForeground(true);
        row(true);
        continuous = enabled;
        long ticket = beginDriverWindow(home, enabled);
        check((ticket > 0) == enabled, "launch ticket");
        setNavigatorWindowForeground(true);
        markNavigatorWindowOptimistic();
        setDriverHomeResumed(home, false);
        row(enabled);
        return ticket;
    }

    static WindowSample sample(int display, Frame frame) {
        return new WindowSample("ru.yandex.yandexnavi", display, 1, 0, true, frame);
    }

    static void geometry() {
        WindowSample map = sample(0, new Frame(182, 31, 1360, 692));
        Result actual = classify(area, 0, List.of(map, sample(3, area)));
        check(actual.state == State.WINDOWED &&
                NavigatorWindowSourcePolicy.decisionFor(actual, false)
                        == NavigatorWindowSourcePolicy.VendorDecision.WINDOWED, "KX11 tall window");
        check(classify(area, 0, List.of(sample(3, area))).state == State.ABSENT, "passenger");
        check(classify(area, 0, List.of(map, sample(0, area))).state == State.FULLSCREEN, "fullscreen");
        check(classify(area, 0, List.of(map, sample(0, null))).state == State.UNKNOWN, "missing frame");
    }

    static void report(MapProbe map, long at, boolean floating, boolean expected) {
        Handler.advance(at);
        check(map.report(at, floating, "map") == expected, "Navigator grant");
        row(expected);
    }

    static void mainScenario(String name) {
        // One JVM per case resets static process state. All times relative to launch.
        if (name.equals("geometry")) {
            geometry();
            return;
        }
        long ticket = launch(!name.equals("disabled"));
        MapProbe map = new MapProbe();
        switch (name) {
            case "cold":
                Handler.advance(21071); // measured first ECARX frame, synthetic grant below
                geometry();
                row(true);
                report(map, 21957, true, true);
                Handler.advance(22000);
                setDriverHomeResumed(home, true);
                setLauncherHomeForeground(true);
                reportNavigatorFocus("map", -1, true);
                launch(true);
                report(new MapProbe(), 22500, true, true);
                check(changes >= 4, "missing visibility callbacks");
                break;
            case "timeout":
                Handler.advance(34999);
                row(true);
                continuous = false;
                int before = changes;
                Handler.advance(35000);
                check(changes > before, "timer did not notify");
                row(false);
                report(map, 35001, true, false);
                break;
            case "renewal":
                report(map, 100, true, true);
                Handler.advance(4100);
                row(true);
                report(map, 4687, true, true);  // 587 ms after expiry
                Handler.advance(4700);
                reportNavigatorFocus("map", -1, true);
                report(new MapProbe(), 4862, true, true);  // 162 ms after release
                Handler.advance(9711);
                row(true);
                continuous = false;
                Handler.advance(9712);
                row(false);
                break;
            case "exit":
                report(map, 100, true, true);
                continuous = false;
                report(map, 200, false, false);
                report(map, 300, true, true);
                onOtherApplication();
                row(false);
                report(map, 1400, true, false);
                break;
            case "replacement":
                Handler.advance(1000);
                long fresh = launch(true);
                check(ticket != fresh, "ticket reused");
                foreignDriverWindow(ticket);
                row(true);
                continuous = false;
                foreignDriverWindow(fresh);
                row(false);
                report(map, 1100, true, false);
                break;
            case "disabled":
                check(!reportNavigatorFocus("map", 1, false), "opt-out");
                row(false);
                break;
            default: throw new AssertionError(name);
        }
    }

    public static void main(String[] args) {
        mainScenario(args[0]);
        System.out.println("PASS");
    }
}
