/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.navigation;

/** UI-thread observation only. It never selects an element or changes rendering policy. */
public final class ManeuverCardLayoutState {
    public enum Pass { NONE, EMPTY_VIEW, ENTERED, COMPLETE }
    int layoutRevision;
    int configured;
    int enabled;
    int visited;
    int eligible;
    int dispatched;
    int alphaPositiveDispatched;
    private int visitedEnabled;
    Pass pass = Pass.NONE;
    long drawElapsed = -1L;

    public void setLayout(int cards, int enabledCards) {
        if (layoutRevision < Integer.MAX_VALUE) layoutRevision++;
        configured = bucket(cards);
        enabled = Math.min(configured, bucket(enabledCards));
        clearTraversal();
    }

    /** A new configuration, surface size or attachment must not inherit an earlier draw. */
    public void clearTraversal() {
        pass = Pass.NONE;
        visited = visitedEnabled = eligible = dispatched = alphaPositiveDispatched = 0;
        drawElapsed = -1L;
    }

    public void beginDraw(boolean sized, long elapsed) {
        clearTraversal();
        pass = sized ? Pass.ENTERED : Pass.EMPTY_VIEW;
        drawElapsed = elapsed;
    }

    public void visit(boolean elementEnabled, boolean elementEligible) {
        visited = increment(visited);
        if (elementEnabled) visitedEnabled = increment(visitedEnabled);
        if (elementEligible) eligible = increment(eligible);
    }

    /** The existing view dispatch was reached; this is not renderer completion or pixels. */
    public void dispatch() { dispatched = increment(dispatched); }

    /** Called only after the existing content/geometry guards, without probing resources again. */
    public void contentAvailable() { eligible = increment(eligible); }

    /** Input alpha, not evidence of renderer completion or physical pixels. */
    public void dispatch(boolean alphaPositive) {
        dispatch();
        if (alphaPositive) alphaPositiveDispatched = increment(alphaPositiveDispatched);
    }

    public void completeDraw() {
        pass = Pass.COMPLETE;
        // Reflect in-place enabled edits as well as setConfig, using the existing draw traversal.
        configured = visited;
        enabled = visitedEnabled;
    }

    int key(boolean attached, boolean windowVisible, boolean sized, boolean editor) {
        return configured | (enabled << 2) | (visited << 4) | (eligible << 6)
                | (dispatched << 8) | (pass.ordinal() << 10)
                | (attached ? 1 << 12 : 0) | (windowVisible ? 1 << 13 : 0)
                | (sized ? 1 << 14 : 0) | (editor ? 1 << 15 : 0)
                | (alphaPositiveDispatched << 16);
    }

    long drawAge(long elapsed) {
        return drawElapsed < 0L || elapsed < drawElapsed ? -1L : elapsed - drawElapsed;
    }

    static String count(int bucket) { return bucket >= 2 ? "2plus" : Integer.toString(bucket); }
    private static int bucket(int count) { return Math.max(0, Math.min(2, count)); }
    private static int increment(int count) { return Math.min(2, count + 1); }
}
