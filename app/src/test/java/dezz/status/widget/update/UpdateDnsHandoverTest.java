/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.update;

import org.junit.Test;

import java.io.IOException;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.net.ssl.SSLException;

import static dezz.status.widget.update.UpdateDnsHandover.Path.*;
import static org.junit.Assert.*;

public final class UpdateDnsHandoverTest {
    private long now;
    private int attempts;
    private final UnknownHostException dns = new UnknownHostException("metadata.invalid");

    @Test public void retriesOnlyFailedMetadataHopAfterValidatedWifiWithinOriginalBudget() throws Exception {
        // The evening Wi-Fi recovery was observed 5.8s after the GitHub DNS failure.
        // The actual start of that request wasn't logged, so DNS duration is synthetic.
        List<Integer> timeouts = new ArrayList<>();
        UpdateDnsHandover retry = new UpdateDnsHandover(
                () -> now < 9_000 ? ETHERNET : now < 13_800 ? NOT_READY : WIFI_VALIDATED,
                () -> now, ms -> now += ms);
        assertEquals("list", retry.open(timeout -> "list"));
        String value = retry.open(timeout -> {
            timeouts.add(timeout);
            if (++attempts == 1) {
                now += 8_000;
                throw dns;
            }
            return "manifest";
        });
        assertEquals("manifest", value);
        assertEquals(Arrays.asList(15_000, 1_000), timeouts);
        assertEquals(14_000, now);
        // This budget is shared by all other manifests and redirects in this check.
        now = 0;
        assertSame(dns, assertThrows(UnknownHostException.class,
                () -> retry.open(timeout -> { attempts++; throw dns; })));
        assertEquals(3, attempts);
        assertEquals(0, now);
    }

    @Test public void noRetryForUnchangedEthernetOrExpiredConnectBudget() {
        UpdateDnsHandover retry = new UpdateDnsHandover(() -> ETHERNET, () -> now, ms -> now += ms);
        assertSame(dns, assertThrows(UnknownHostException.class,
                () -> retry.open(timeout -> { attempts++; throw dns; })));
        assertEquals(1, attempts);
        assertEquals(6_500, now);
        now = 0;
        UpdateDnsHandover expired = new UpdateDnsHandover(
                () -> now == 0 ? ETHERNET : WIFI_VALIDATED, () -> now, ms -> fail());
        assertSame(dns, assertThrows(UnknownHostException.class,
                () -> expired.open(timeout -> { attempts++; now += 20_014; throw dns; })));
        assertEquals(2, attempts);
    }

    @Test public void tlsHttpAndOtherNetworksFailWithoutRecovery() {
        for (IOException io : new IOException[]{new SSLException("tls"), new IOException("HTTP 403")}) {
            UpdateDnsHandover retry = new UpdateDnsHandover(() -> ETHERNET, () -> now, ms -> fail());
            assertSame(io, assertThrows(IOException.class,
                    () -> retry.open(timeout -> { attempts++; throw io; })));
        }
        for (UpdateDnsHandover.Path path : new UpdateDnsHandover.Path[]{WIFI_VALIDATED, NOT_READY, OTHER}) {
            UpdateDnsHandover retry = new UpdateDnsHandover(() -> path, () -> now, ms -> fail());
            assertSame(dns, assertThrows(UnknownHostException.class,
                    () -> retry.open(timeout -> { attempts++; throw dns; })));
        }
        assertEquals(5, attempts);
    }

    @Test public void failedRetryCannotReenterOrRunAnotherRead() {
        UpdateDnsHandover retry = new UpdateDnsHandover(
                () -> now == 0 ? ETHERNET : WIFI_VALIDATED, () -> now, ms -> fail());
        UnknownHostException second = new UnknownHostException("still offline");
        assertSame(second, assertThrows(UnknownHostException.class,
                () -> retry.open(timeout -> { now++; throw ++attempts == 1 ? dns : second; })));
        assertEquals(2, attempts);
    }

    @Test public void unobservableRouteAndWorkerInterruptionRetainOriginalDnsError() {
        UpdateDnsHandover blocked = new UpdateDnsHandover(
                () -> { throw new SecurityException(); }, () -> now, ms -> fail());
        assertSame(dns, assertThrows(UnknownHostException.class,
                () -> blocked.open(timeout -> { attempts++; throw dns; })));
        UpdateDnsHandover interrupted = new UpdateDnsHandover(() -> ETHERNET, () -> now,
                ms -> { throw new InterruptedException(); });
        try {
            assertSame(dns, assertThrows(UnknownHostException.class,
                    () -> interrupted.open(timeout -> { attempts++; throw dns; })));
            assertTrue(Thread.currentThread().isInterrupted());
            assertEquals(2, attempts);
        } finally {
            Thread.interrupted();
        }
    }
}
