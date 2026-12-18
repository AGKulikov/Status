/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.servicemode;

import org.junit.Test;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

/** Exercises the actual batch loop without a PackageManager or an ADB connection. */
public final class ServiceModeBatchTest {
    private static final String SELF = "ru.natro.statuswidget";
    private static final String FIRST = "third.first";
    private static final String SECOND = "third.second";
    private final List<String> events = new ArrayList<>();

    private boolean applySelf() {
        events.add(SELF);
        return true;
    }

    private ShellTransport open() {
        events.add("open");
        return new ShellTransport() {
            @Override public String describe() { return "fake"; }
            @Override public String exec(String command) { throw new AssertionError("unexpected shell"); }
            @Override public void close() { events.add("close"); }
        };
    }

    @Test public void mixedSelectionCanStartBeforeDiscoveryFinishes() {
        assertFalse(ShellExecutor.requiresConnectionAtStart(Collections.singleton(SELF), SELF));
        assertFalse(ShellExecutor.requiresConnectionAtStart(
                new java.util.LinkedHashSet<>(Arrays.asList(FIRST, SELF)), SELF));
        assertTrue(ShellExecutor.requiresConnectionAtStart(Collections.singleton(FIRST), SELF));
    }

    @Test public void localOnlyNeverOpensAdbEvenForRepeatedEntries() {
        for (boolean hide : new boolean[] {true, false}) {
            events.clear();
            ShellExecutor.BatchResult result = ShellExecutor.runSelection(Arrays.asList(SELF, SELF),
                    SELF, hide, this::applySelf, this::open, (transport, pkg) -> fail(pkg));
            assertTrue(result.isFullSuccess());
            assertEquals(Collections.singleton(SELF), result.getSucceededPackages());
            assertEquals(Collections.singletonList(SELF), events);
        }
    }

    @Test public void unselectedNatroNeverChangesOnSuccessOrFailure() {
        for (boolean hide : new boolean[] {true, false}) {
            events.clear();
            ShellExecutor.BatchResult result = ShellExecutor.runSelection(
                    Arrays.asList(FIRST, SECOND, FIRST), SELF, hide, this::applySelf, this::open,
                    (transport, pkg) -> {
                        events.add(pkg);
                        if (pkg.equals(FIRST)) throw new IllegalStateException("rejected");
                    });
            assertEquals(Arrays.asList("open", FIRST, SECOND, "close"), events);
            assertEquals(Collections.singleton(SECOND), result.getSucceededPackages());
            assertEquals(1, result.getErrors().size());
            assertFalse(result.isFullSuccess());
        }
    }

    @Test public void mixedWithoutAdbConfirmsOnlyTheSelectedLocalChange() {
        for (boolean hide : new boolean[] {true, false}) {
            events.clear();
            ShellExecutor.BatchResult result = ShellExecutor.runSelection(Arrays.asList(FIRST, SELF, SECOND),
                    SELF, hide, this::applySelf, null, (transport, pkg) -> fail(pkg));
            assertEquals(Collections.singletonList(SELF), events);
            assertEquals(Collections.singleton(SELF), result.getSucceededPackages());
            assertEquals(2, result.getErrors().size());
            assertTrue(result.getErrors().get(0).contains(FIRST));
            assertTrue(result.getErrors().get(1).contains(SECOND));
            assertFalse(result.isFullSuccess());
        }
    }

    @Test public void restoreSelfBeforeTryingBrokenTransportAndHideAfterIt() {
        for (boolean hide : new boolean[] {true, false}) {
            events.clear();
            ShellExecutor.BatchResult result = ShellExecutor.runSelection(
                    Arrays.asList(FIRST, SELF, SECOND), SELF, hide, this::applySelf,
                    () -> { events.add("open"); throw new IOException("offline"); },
                    (transport, pkg) -> fail(pkg));
            assertEquals(hide ? Arrays.asList("open", SELF) : Arrays.asList(SELF, "open"), events);
            assertEquals(Collections.singleton(SELF), result.getSucceededPackages());
            assertEquals(2, result.getErrors().size());
        }
    }

    @Test public void disconnectedAdbCannotSkipLocalHideAndNeverRetriesAnUnconfirmedCommand() {
        ShellExecutor.BatchResult result = ShellExecutor.runSelection(
                Arrays.asList(SELF, FIRST, SECOND, "third.skipped"), SELF, true, this::applySelf, this::open,
                (transport, pkg) -> {
                    events.add(pkg);
                    if (pkg.equals(SECOND)) throw new IOException("disconnected");
                });
        assertEquals(Arrays.asList("open", FIRST, SECOND, SELF, "close"), events);
        assertEquals(Arrays.asList(FIRST, SELF), new ArrayList<>(result.getSucceededPackages()));
        assertEquals(2, result.getErrors().size());
        assertTrue(result.getErrors().get(0).contains(SECOND));
        assertTrue(result.getErrors().get(1).contains("third.skipped"));
    }

    @Test public void localFailureIsVisibleAndCannotSuppressRemoteRestoration() {
        for (boolean throwsException : new boolean[] {true, false}) {
            events.clear();
            ShellExecutor.BatchResult result = ShellExecutor.runSelection(
                    Arrays.asList(FIRST, SELF), SELF, false, () -> {
                        events.add(SELF);
                        if (throwsException) throw new IOException("journal");
                        return false;
                    }, this::open, (transport, pkg) -> events.add(pkg));
            assertEquals(Arrays.asList(SELF, "open", FIRST, "close"), events);
            assertEquals(Collections.singleton(FIRST), result.getSucceededPackages());
            assertEquals(1, result.getErrors().size());
            assertTrue(result.getErrors().get(0).contains("Natro"));
            assertFalse(result.isFullSuccess());
        }
    }
}
