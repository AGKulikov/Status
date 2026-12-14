/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

/** Bounded renderer-side composition receipt evidence; never geographic or physical-display proof. */
final class MapCompositionDiagnostics {
    private final long[] last = {Long.MIN_VALUE, Long.MIN_VALUE};
    private final int[] suppressed = new int[2];

    // Passive producer evidence. No timer, screen readback or location samples.
    private long lastLayout = -1L, lastInput = -1L, lastCamera = -1L, lastReport = -1L;
    private long longestLayoutGap, longestInputGap;
    private int layouts, inputs, cameraChanges;

    void resetTiming() {
        lastLayout = lastInput = lastCamera = lastReport = -1L;
        clearWindow();
    }

    private void clearWindow() {
        layouts = inputs = cameraChanges = 0;
        longestLayoutGap = longestInputGap = 0L;
    }

    void navigationInput(long now) {
        if (lastInput >= 0) longestInputGap = Math.max(longestInputGap, now - lastInput);
        lastInput = now;
        if (inputs < Integer.MAX_VALUE) inputs++;
    }

    void cameraChanged(long now) {
        lastCamera = now;
        if (cameraChanges < Integer.MAX_VALUE) cameraChanges++;
    }

    /** A quiet map can legitimately have no passes. Only describe observed intervals. */
    String layoutCompleted(long now, String profile, long generation) {
        if (now < lastLayout) resetTiming();
        if (lastLayout >= 0) longestLayoutGap = Math.max(longestLayoutGap, now - lastLayout);
        lastLayout = now;
        if (layouts < Integer.MAX_VALUE) layouts++;
        if (lastReport < 0L) lastReport = now;
        long elapsed = now - lastReport;
        if (elapsed < 5000 || (elapsed < 30000 && longestLayoutGap < 2000
                && longestInputGap < 2000)) return null;
        String message = "map-interval profile=" + profile + ", generation=" + generation
                + ", mono_ms=" + now + ", window_ms=" + elapsed
                + ", layouts=" + layouts + ", max_layout_gap_ms=" + longestLayoutGap
                + ", navigation_inputs=" + inputs + ", max_input_gap_ms=" + longestInputGap
                + ", input_age_ms=" + (lastInput < 0 ? -1 : now - lastInput)
                + ", camera_changes=" + cameraChanges
                + ", camera_age_ms=" + (lastCamera < 0 ? -1 : now - lastCamera)
                + ", producer_only=true, physical_display=unknown";
        lastReport = now;
        clearWindow();
        return message;
    }

    String record(long now, String profile, String result, long generation, long revision,
                  int width, int height, boolean attached, float[] viewport, float[] rectangles) {
        int channel = "accepted".equals(result) ? 0 : 1;
        if (last[channel] != Long.MIN_VALUE && now >= last[channel] && now - last[channel] < 2000) {
            if (suppressed[channel] < Integer.MAX_VALUE) suppressed[channel]++;
            return null;
        }
        last[channel] = now;
        StringBuilder out = new StringBuilder(320);
        out.append("map-composition profile=").append(profile).append(", result=").append(result)
                .append(", generation=").append(generation).append(", revision=").append(revision)
                .append(", size=").append(width).append('x').append(height)
                .append(", renderer_attached=").append(attached)
                .append(", suppressed=").append(suppressed[channel]).append(", clip=");
        suppressed[channel] = 0;
        append(out, viewport, 7);
        out.append(", protected_count=").append(rectangles == null ? 0 : Math.min(64, rectangles.length / 4))
                .append(", protected_hash=").append(Integer.toHexString(hash(rectangles)))
                .append(", first_rects=");
        append(out, rectangles, 16);
        return out.append(", physical_display=unknown").toString();
    }

    static int hash(float[] values) {
        if (values == null) return 0;
        int result = 1;
        for (int i = 0; i < Math.min(values.length, 256); i++)
            result = 31 * result + Float.floatToIntBits(values[i]);
        return result;
    }

    private static void append(StringBuilder out, float[] values, int limit) {
        if (values == null) { out.append("unknown"); return; }
        out.append('[');
        for (int i = 0; i < Math.min(values.length, limit); i++) {
            if (i > 0) out.append(':');
            out.append(Float.isFinite(values[i]) ? Float.toString(values[i]) : "invalid");
        }
        if (values.length > limit) out.append(":...");
        out.append(']');
    }
}
