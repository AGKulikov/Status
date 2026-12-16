/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.update;

import java.io.IOException;
import java.net.UnknownHostException;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** One allowance per user-initiated channel scan, across all manifests and redirects.
 * Only the failing HTTPS metadata GET is repeated. No sockets or DNS probes while waiting. */
final class UpdateDnsHandover {
    static final int CONNECT_MS = 15_000;
    private static final int WAIT_MS = 6_500;
    private static final int MIN_CONNECT_MS = 750;

    enum Path { ETHERNET, WIFI_VALIDATED, NOT_READY, OTHER }
    interface Attempt<T> { T open(int connectMs) throws IOException; }
    interface Wait { void pause(long millis) throws InterruptedException; }

    private final Supplier<Path> route;
    private final LongSupplier clock;
    private final Wait wait;
    private boolean used;

    UpdateDnsHandover(Supplier<Path> route) {
        this(route, () -> TimeUnit.NANOSECONDS.toMillis(System.nanoTime()), Thread::sleep);
    }

    UpdateDnsHandover(Supplier<Path> route, LongSupplier clock, Wait wait) {
        this.route = route;
        this.clock = clock;
        this.wait = wait;
    }

    private Path sample() {
        try { return route.get(); }
        catch (RuntimeException unavailable) { return Path.OTHER; }
    }

    <T> T open(Attempt<T> attempt) throws IOException {
        if (used || sample() != Path.ETHERNET) return attempt.open(CONNECT_MS);
        long start = clock.getAsLong();
        try {
            return attempt.open(CONNECT_MS);
        } catch (UnknownHostException failure) {
            used = true;
            long failedAt = clock.getAsLong();
            while (!Thread.currentThread().isInterrupted()) {
                Path latest = sample();
                long now = clock.getAsLong();
                long remaining = CONNECT_MS - (now - start);
                if (remaining < MIN_CONNECT_MS || now < failedAt || failedAt < start) break;
                if (latest == Path.WIFI_VALIDATED) return attempt.open((int) remaining);
                if (latest != Path.NOT_READY && latest != Path.ETHERNET) break;
                long delay = Math.min(remaining - MIN_CONNECT_MS, WAIT_MS - (now - failedAt));
                if (delay <= 0) break;
                try { wait.pause(Math.min(500L, delay)); }
                catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            throw failure;
        }
    }
}
