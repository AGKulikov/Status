/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** One process-wide drain, one active request and one replaceable pending snapshot. */
final class SprutCatalogPersistence {
    static final int MAX_SNAPSHOT_CHARS = 20_000_000;
    enum Outcome { PERSISTED, STALE, FAILED, FROZEN, OVERSIZE }
    static final class Session { private Session() { } }
    interface Frozen extends AutoCloseable { void invalidateSession(); @Override void close(); }
    interface Commit { boolean write(String json, BooleanSupplier current) throws IOException; }

    private final Executor executor;
    private Session session;
    private Request pending;
    private long revision;
    private boolean running, frozen, writeFailed;

    SprutCatalogPersistence(Executor executor) { this.executor = executor; }

    /** Compatibility writes join the active owner; they must never replace a live session. */
    synchronized Session legacySession() {
        if (session == null) session = new Session();
        return session;
    }

    Session beginSession() {
        Request superseded;
        Session next;
        synchronized (this) {
            session = next = new Session();
            revision++;
            superseded = pending;
            pending = null;
        }
        complete(superseded, Outcome.STALE);
        return next;
    }

    void invalidate(Session owner) {
        Request superseded;
        synchronized (this) {
            if (owner == null || owner != session) return;
            session = null;
            revision++;
            superseded = pending;
            pending = null;
        }
        complete(superseded, Outcome.STALE);
    }

    CompletableFuture<Outcome> submit(Session owner, Supplier<String> snapshot, Commit commit) {
        Request request, superseded;
        boolean launch;
        synchronized (this) {
            if (frozen) return CompletableFuture.completedFuture(Outcome.FROZEN);
            if (owner == null || owner != session)
                return CompletableFuture.completedFuture(Outcome.STALE);
            request = new Request(owner, ++revision, snapshot, commit);
            superseded = pending;
            pending = request;
            launch = !running;
            running = true;
        }
        complete(superseded, Outcome.STALE);
        if (launch) {
            try { executor.execute(this::drain); }
            catch (RuntimeException rejected) {
                Request abandoned;
                synchronized (this) {
                    abandoned = pending;
                    pending = null;
                    running = false;
                    writeFailed = true;
                    notifyAll();
                }
                complete(abandoned, Outcome.FAILED);
            }
        }
        return request.result;
    }

    private void drain() {
        while (true) {
            Request request;
            synchronized (this) {
                request = pending;
                pending = null;
                if (request == null) { running = false; notifyAll(); return; }
            }
            Outcome outcome = Outcome.STALE;
            try {
                if (current(request)) {
                    // Serialization belongs to this worker, never ONLINE's producer.
                    String json = request.snapshot.get();
                    if (json == null || json.length() > MAX_SNAPSHOT_CHARS) outcome = Outcome.OVERSIZE;
                    else if (current(request)) outcome = request.commit.write(json,
                            () -> current(request)) ? Outcome.PERSISTED : Outcome.STALE;
                }
            } catch (Throwable failed) {
                outcome = current(request) ? Outcome.FAILED : Outcome.STALE;
            }
            synchronized (this) {
                if (outcome == Outcome.PERSISTED) writeFailed = false;
                else if (outcome == Outcome.FAILED || outcome == Outcome.OVERSIZE) writeFailed = true;
            }
            request.result.complete(outcome);
        }
    }

    private synchronized boolean current(Request request) {
        return request.owner == session && request.revision == revision;
    }

    Frozen freeze(long timeoutMillis, boolean discard) throws IOException {
        Request abandoned = null;
        synchronized (this) {
            if (frozen) throw new IOException("Sprut catalog maintenance is already active");
            frozen = true;
            if (discard) {
                session = null;
                revision++;
                abandoned = pending;
                pending = null;
            }
        }
        complete(abandoned, Outcome.STALE);
        boolean acquired = false;
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
        try {
            synchronized (this) {
                while (running) {
                    long remaining = deadline - System.nanoTime();
                    if (remaining <= 0) throw new IOException("Sprut catalog writer did not drain");
                    try { TimeUnit.NANOSECONDS.timedWait(this, remaining); }
                    catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw new IOException("Sprut catalog drain interrupted", interrupted);
                    }
                }
                if (!discard && writeFailed) throw new IOException("Sprut catalog persistence failed");
                acquired = true;
            }
            return new Frozen() {
                private boolean closed;
                private boolean invalidateOnClose = discard;
                public void invalidateSession() {
                    synchronized (SprutCatalogPersistence.this) {
                        if (closed) throw new IllegalStateException("Catalog barrier is closed");
                        session = null;
                        revision++;
                        invalidateOnClose = true;
                    }
                }
                public void close() {
                    synchronized (SprutCatalogPersistence.this) {
                        if (closed) return;
                        closed = true;
                        if (invalidateOnClose) { session = null; revision++; }
                        frozen = false;
                        SprutCatalogPersistence.this.notifyAll();
                    }
                }
            };
        } finally {
            if (!acquired) synchronized (this) { frozen = false; notifyAll(); }
        }
    }

    synchronized void cleared() { writeFailed = false; }

    private static void complete(Request request, Outcome outcome) {
        if (request != null) request.result.complete(outcome);
    }

    private static final class Request {
        final Session owner;
        final long revision;
        final Supplier<String> snapshot;
        final Commit commit;
        final CompletableFuture<Outcome> result = new CompletableFuture<>();
        Request(Session owner, long revision, Supplier<String> snapshot, Commit commit) {
            this.owner = owner; this.revision = revision; this.snapshot = snapshot; this.commit = commit;
        }
    }
}
