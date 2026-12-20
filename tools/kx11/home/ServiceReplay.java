// SPDX-License-Identifier: GPL-3.0-or-later
package dezz.status.widget.servicemode;

import android.content.Context;
import java.util.Map;
import static dezz.status.widget.servicemode.ServiceModeComponentFactory.*;

/** Invoke the actual factory for each manifest entry, with a stand-in for process shutdown. */
public final class ServiceReplay {
    private static void check(boolean ok, String component) {
        if (!ok) throw new AssertionError(component);
    }

    static void probe(String[] entries, boolean hidden) throws Exception {
        ServiceModeComponentFactory factory = new ServiceModeComponentFactory();
        ClassLoader loader = ServiceReplay.class.getClassLoader();
        for (String entry : entries) {
            String[] pair = entry.split(":", 2);
            String name = pair[1];
            switch (pair[0]) {
                case "activity":
                    boolean restore = name.equals("dezz.status.widget.servicemode.MainActivity");
                    check((factory.instantiateActivity(loader, name, null) instanceof ClosedActivity)
                            == (hidden && !restore), name);
                    break;
                case "service":
                    check((factory.instantiateService(loader, name, null) instanceof ClosedService)
                            == hidden, name);
                    break;
                case "receiver":
                    boolean recovery = name.matches("dezz\\.status\\.widget\\.servicemode\\.(DialerCode|Boot|Resume)Receiver");
                    check((factory.instantiateReceiver(loader, name, null) instanceof ClosedReceiver)
                            == (hidden && !recovery), name);
                    break;
                case "provider":
                    check((factory.instantiateProvider(loader, name) instanceof ClosedProvider)
                            == hidden, name);
                    break;
                default: throw new AssertionError(entry);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        Context c = new Context();
        c.packages.add(c.getPackageName(), 0, 0);
        AppsToHideStorage selection = new AppsToHideStorage(c);
        selection.save(Map.of("other.app", "Other"));
        NatroSelfVisibility self = new NatroSelfVisibility(c);
        self.reconcileHiddenEntries();
        check(!NatroSelfVisibility.recorded(c), "other package affected Natro");
        probe(args, false);
        self.apply(true);
        check(NatroSelfVisibility.recorded(c), "self not recorded");
        probe(args, true);
        // Simulate reconstructing the process flag from the persisted journal.
        ServiceModeRuntime.hidden = NatroSelfVisibility.recorded(c);
        self = new NatroSelfVisibility(c);
        self.reconcileHiddenEntries();
        probe(args, true);
        self.apply(false);
        check(!NatroSelfVisibility.recorded(c) && selection.load().containsKey("other.app"),
                "restore lost third-party selection");
        probe(args, false);
        System.out.println("PASS");
    }
}
