/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

/** Bounded renderer-side composition receipt evidence; never geographic or physical-display proof. */
final class MapCompositionDiagnostics {
    private final long[] last = {Long.MIN_VALUE, Long.MIN_VALUE};
    private final int[] suppressed = new int[2];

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
