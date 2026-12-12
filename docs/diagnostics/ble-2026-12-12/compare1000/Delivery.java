package dezz.status.widget.phone;

import dezz.status.widget.phone.transport.v2.*;
import static org.junit.Assert.*;

/** Thin test access to Natro's package-private gates. Never used in the APK. */
public final class Delivery {
    private final AncsReadinessGateV2 gate = new AncsReadinessGateV2();

    public static long firstRouteStart() {
        // Package replaced and startup requested simultaneously at elapsed time 1000.
        return PackageReplaceBleRecoveryGate.remainingQuietMillis(1000, 1000)
                + AndroidCentralRoute.STARTUP_QUIET_MS;
    }

    public boolean ready() { return gate.isReady(); }

    public boolean accept(AndroidCentralRoute.State s) {
        if (!s.isReady()) return false;
        assertFalse(gate.onRouteLifecycle(s.epoch, IphoneTransportLifecycle.READY));
        return gate.onCoordinatorActive(true, s.epoch);
    }
}
