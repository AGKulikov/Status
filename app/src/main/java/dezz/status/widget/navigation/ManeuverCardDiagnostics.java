/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.navigation;

import android.os.SystemClock;
import dezz.status.widget.diagnostics.DiagnosticJournal;

/** Opt-in consumer evidence. Canvas submission is not physical display acknowledgement. */
public final class ManeuverCardDiagnostics {
    public enum Target { HUD, CLUSTER }
    public enum Visibility {
        ELIGIBLE, DISABLED, GATED, SNAPSHOT_UNAVAILABLE, PREVIEW,
        TRANSIENT_HIDDEN, MEDIA_UNAVAILABLE, AUTOMATION_HIDDEN, NAVIGATION_UNAVAILABLE,
        INACTIVE, EMPTY, ROUTE_REQUIRED, SPEED_NOT_EXCEEDED, REFILL_HIDDEN,
        FUEL_LEVEL_HIDDEN, ABOVE_THRESHOLD, BLINK_OFF, LANE_DISTANCE,
        SNAPSHOT_ABSENT, ROUTE_INACTIVE, SNAPSHOT_STALE
    }
    public enum SnapshotRejection {
        SNAPSHOT_ABSENT(Visibility.SNAPSHOT_ABSENT),
        ROUTE_INACTIVE(Visibility.ROUTE_INACTIVE),
        SNAPSHOT_STALE(Visibility.SNAPSHOT_STALE);

        public final Visibility visibility;
        SnapshotRejection(Visibility visibility) { this.visibility = visibility; }
    }
    private enum Stage { PARSE, RESOURCE, VISIBILITY, DRAW }
    private static final ManeuverCardDiagnosticGate GATE = new ManeuverCardDiagnosticGate();
    public static final StockManeuverCardState.Observer HUD_PARSER = (reason, epoch, state) ->
            record(Target.HUD, Stage.PARSE, reason.name(), reason.ordinal(), epoch, state, 0, -1);
    public static final StockManeuverCardState.Observer CLUSTER_PARSER = (reason, epoch, state) ->
            record(Target.CLUSTER, Stage.PARSE, reason.name(), reason.ordinal(), epoch, state, 0, -1);

    private ManeuverCardDiagnostics() { }

    public static void noCurrentSnapshot(Target target) {
        record(target, Stage.PARSE, "NO_CURRENT_SNAPSHOT", 100, 0, StockManeuverCardState.HIDDEN, 0, -1);
    }

    public static void noCurrentSnapshot(Target target, SnapshotRejection reason, boolean editor) {
        record(target, Stage.PARSE, reason.name(), 101 + reason.ordinal(), 0,
                StockManeuverCardState.HIDDEN, 0, editor ? 1 : 0);
    }

    public static void resources(Target target, StockManeuverCardState state,
                                 StockManeuverResources.Availability availability, boolean editor) {
        record(target, Stage.RESOURCE, availability.name(), availability.ordinal(), 0, state, 0, editor ? 1 : 0);
    }

    public static void visibility(Target target, StockManeuverCardState state,
                                  Visibility visibility, boolean editor) {
        record(target, Stage.VISIBILITY, visibility.name(), visibility.ordinal(), 0, state, 0, editor ? 1 : 0);
    }

    public static void drawn(Target target, StockManeuverCardState state,
                            boolean clipVisible, boolean alphaVisible, boolean editor) {
        // flags: bit 0 = nonempty Canvas clip, bit 1 = input alpha > 0. No bounds/coordinates.
        record(target, Stage.DRAW, "SUBMITTED", 0, 0, state,
                (clipVisible ? 1 : 0) | (alphaVisible ? 2 : 0), editor ? 1 : 0);
    }

    public static void emptyBounds(Target target, StockManeuverCardState state, boolean editor) {
        record(target, Stage.DRAW, "EMPTY_BOUNDS", 1, 0, state, 0, editor ? 1 : 0);
    }

    public static void clusterLayout(ManeuverCardLayoutState layout, boolean attached,
                                     boolean windowVisible, boolean sized, boolean editor) {
        try {
            if (!DiagnosticJournal.isEnabled()) return;
            long now = SystemClock.elapsedRealtime();
            int skipped = GATE.admit(ManeuverCardDiagnosticGate.CLUSTER_LAYOUT_SLOT,
                    layout.key(attached, windowVisible, sized, editor), now);
            if (skipped < 0) return;
            DiagnosticJournal.info("maneuver-consumer", "target=CLUSTER stage=LAYOUT"
                    + " layout_revision=" + layout.layoutRevision
                    + " cards=" + ManeuverCardLayoutState.count(layout.configured)
                    + " enabled_cards=" + ManeuverCardLayoutState.count(layout.enabled)
                    + " last_pass=" + layout.pass.name()
                    + " last_visited=" + ManeuverCardLayoutState.count(layout.visited)
                    + " last_eligible=" + ManeuverCardLayoutState.count(layout.eligible)
                    + " last_dispatched=" + ManeuverCardLayoutState.count(layout.dispatched)
                    + " last_draw_age_ms=" + layout.drawAge(now)
                    + " attached=" + attached + " window_visible=" + windowVisible
                    + " sized=" + sized + " editor=" + (editor ? 1 : 0)
                    + " suppressed=" + skipped + " physical_pixels=unverified");
        } catch (Throwable ignored) { /* Observation cannot affect layout or drawing. */ }
    }

    /** Composite details are a separate draw path; zero standalone cards does not describe it. */
    public static void clusterCompositeLayout(ManeuverCardLayoutState layout, boolean attached,
                                              boolean windowVisible, boolean sized, boolean editor) {
        try {
            if (!DiagnosticJournal.isEnabled()) return;
            long now = SystemClock.elapsedRealtime();
            int skipped = GATE.admit(ManeuverCardDiagnosticGate.CLUSTER_COMPOSITE_LAYOUT_SLOT,
                    layout.key(attached, windowVisible, sized, editor), now);
            if (skipped < 0) return;
            DiagnosticJournal.info("maneuver-consumer", "target=CLUSTER stage=COMPOSITE_LAYOUT"
                    + " layout_revision=" + layout.layoutRevision
                    + " containers=" + ManeuverCardLayoutState.count(layout.configured)
                    + " enabled_details=" + ManeuverCardLayoutState.count(layout.enabled)
                    + " last_pass=" + layout.pass.name()
                    + " last_visited=" + ManeuverCardLayoutState.count(layout.visited)
                    + " last_content_available=" + ManeuverCardLayoutState.count(layout.eligible)
                    + " last_details_dispatched=" + ManeuverCardLayoutState.count(layout.dispatched)
                    + " last_alpha_positive_dispatches="
                    + ManeuverCardLayoutState.count(layout.alphaPositiveDispatched)
                    + " last_draw_age_ms=" + layout.drawAge(now)
                    + " attached=" + attached + " window_visible=" + windowVisible
                    + " sized=" + sized + " editor=" + (editor ? 1 : 0)
                    + " suppressed=" + skipped + " render_completion=unverified physical_pixels=unverified");
        } catch (Throwable ignored) { /* Observation cannot affect layout or drawing. */ }
    }

    private static void record(Target target, Stage stage, String reason, int reasonCode,
                               long epoch, StockManeuverCardState state, int flags, int editor) {
        try {
            if (!DiagnosticJournal.isEnabled()) return;
            int stateFlags = (state.enabled ? 1 : 0) | (state.visible ? 2 : 0)
                    | (state.hasMain() ? 4 : 0);
            // Revision and distance updates deliberately do not defeat deduplication.
            int key = (reasonCode << 8) | ((editor + 1) << 6) | (flags << 4) | stateFlags;
            ManeuverCardDiagnosticGate.Receipt receipt = GATE.admitTransition(
                    target.ordinal() * 4 + stage.ordinal(), key,
                    SystemClock.elapsedRealtime());
            if (receipt == null) return;
            DiagnosticJournal.info("maneuver-consumer", "target=" + target.name()
                    + " stage=" + stage.name() + " reason=" + reason
                    + " enabled=" + state.enabled + " visible=" + state.visible
                    + " hasMain=" + state.hasMain() + " epoch=" + epoch
                    + " generation=" + state.generation + " revision=" + state.revision
                    + " editor=" + editor + " flags=" + flags + receipt.metadata()
                    + " physical_pixels=unverified");
        } catch (Throwable ignored) { /* Diagnostic failure must not change the UI. */ }
    }
}
