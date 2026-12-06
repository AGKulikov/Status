/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.navigation;

/** Reused draw-pass geometry, never a screen/bitmap capture. Coordinates belong to the canvas. */
public final class MapProtectedAreasCollector {
    public static final int MAX_RECTS = 64;
    public interface Listener {
        /** Arrays are borrowed for this synchronous call only. */
        void onAreas(float[] rects, int count, float left, float top, float right, float bottom);
    }
    private final float[] rects = new float[MAX_RECTS * 4];
    private int count;
    private float left, top, right, bottom;
    private Listener listener;

    public void setListener(Listener value) { listener = value; }
    public void begin(float l, float t, float r, float b) {
        count = 0; left = l; top = t; right = r; bottom = b;
    }
    public void add(float l, float t, float r, float b) {
        if (listener == null || !finite(l, t, r, b)) return;
        l = Math.max(left, l); t = Math.max(top, t);
        r = Math.min(right, r); b = Math.min(bottom, b);
        if (r <= l || b <= t) return;
        int offset = Math.min(count, MAX_RECTS - 1) * 4;
        if (count >= MAX_RECTS) {
            // Bounded conservative overflow: never silently discard a drawn mandatory region.
            rects[offset] = Math.min(rects[offset], l);
            rects[offset + 1] = Math.min(rects[offset + 1], t);
            rects[offset + 2] = Math.max(rects[offset + 2], r);
            rects[offset + 3] = Math.max(rects[offset + 3], b);
        } else {
            rects[offset] = l; rects[offset + 1] = t;
            rects[offset + 2] = r; rects[offset + 3] = b;
            count++;
        }
    }
    public void finish() {
        if (listener != null) listener.onAreas(rects, count, left, top, right, bottom);
    }
    private static boolean finite(float a, float b, float c, float d) {
        return Float.isFinite(a) && Float.isFinite(b) && Float.isFinite(c) && Float.isFinite(d);
    }
}
