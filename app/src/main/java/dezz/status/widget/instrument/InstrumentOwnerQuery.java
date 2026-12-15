/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.instrument;

import dezz.status.widget.adb.AdbShellResult;
import java.nio.charset.StandardCharsets;

/** One read-only, exit-framed task snapshot. Queue time cannot make an old read fresh. */
final class InstrumentOwnerQuery {
    static final long MAX_AGE_MS = 1_500L;
    private final AdbShellResult frame = new AdbShellResult();
    private volatile long startedAt = -1L;

    String command(long now) {
        startedAt = now;
        return frame.wrap("am stack list");
    }

    Observation finish(String output, String error, long now, int display, String packageName) {
        // Legacy transports trim outer newlines. Restore the boundary, not missing output.
        frame.accept(("\n" + (output == null ? "" : output.trim()) + "\n")
                .getBytes(StandardCharsets.UTF_8));
        AdbShellResult.Result result = frame.finish();
        long age = now - startedAt;
        boolean complete = error == null && result.began && result.success() && !result.truncated
                && startedAt >= 0 && age >= 0 && age <= MAX_AGE_MS;
        InstrumentPanelCloseCoordinator.Owner owner = complete
                ? InstrumentDisplayOwner.ownerAfterClose(result.output, display, packageName, true)
                : InstrumentPanelCloseCoordinator.Owner.UNKNOWN;
        String transport = "exit=" + result.exitCode
                + " began=" + result.began + " truncated=" + result.truncated
                + " transport_ok=" + (error == null)
                + " age_ms=" + age;
        String description = "owner=" + owner + " " + transport + " "
                + InstrumentDisplayOwner.describeClose(result.output, display, packageName, complete);
        InstrumentDisplayOwner.WakeOwner wake = complete
                ? InstrumentDisplayOwner.forWake(result.output.trim(), display, packageName) : null;
        boolean vacant = owner == InstrumentPanelCloseCoordinator.Owner.FREE
                && InstrumentDisplayOwner.regionVacant(result.output, display, packageName, 1920, 720);
        return new Observation(owner, startedAt, description, transport, wake, vacant);
    }

    static final class Observation {
        final InstrumentPanelCloseCoordinator.Owner owner;
        final long observedAt;
        final String description, wakeDescription;
        final boolean panelOwnsDisplay, lowerOemTasks, panelRegionVacant;
        Observation(InstrumentPanelCloseCoordinator.Owner owner, long observedAt, String description,
                    String transport, InstrumentDisplayOwner.WakeOwner wake, boolean panelRegionVacant) {
            this.panelRegionVacant = panelRegionVacant;
            panelOwnsDisplay = wake != null && wake.strict;
            lowerOemTasks = wake != null && wake.lowerOemTasks;
            wakeDescription = transport + " " + (wake == null
                    ? "wake_owner=stale_or_incomplete" : wake.description);
            this.owner = owner; this.observedAt = observedAt; this.description = description;
        }

        boolean mayRefresh(InstrumentPanelLaunchCoordinator.WindowState window, int display) {
            return window.readyFor(display) && (panelOwnsDisplay || (lowerOemTasks
                    && display == 2 && window.width == 1920 && window.height == 720));
        }
    }
}
