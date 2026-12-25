/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.navigation;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import java.util.WeakHashMap;

/** The Navigator drawable may have a large transparent margin inside its own viewport.
 * Measure only the resource, once per cached instance. The card still draws the original
 * drawable at its configured size. No screen capture, bitmap substitution or route input. */
final class ManeuverArtworkEdge {
    private static final int SAMPLE = 128;
    private final WeakHashMap<Drawable, RectF> inkByAsset = new WeakHashMap<>();

    RectF align(Drawable drawable, RectF slot) {
        return align(drawable, slot, false, null);
    }

    RectF align(Drawable drawable, RectF slot, boolean atEnd, RectF ink) {
        float w = drawable.getIntrinsicWidth(), h = drawable.getIntrinsicHeight();
        if (w <= 0 || h <= 0) { w = slot.width(); h = slot.height(); }
        float scale = Math.min(slot.width() / w, slot.height() / h);
        w *= scale;
        h *= scale;
        RectF crop = inkByAsset.get(drawable);
        if (crop == null) {
            crop = measure(drawable, w, h);
            inkByAsset.put(drawable, crop);
        }
        float x = atEnd ? slot.right - crop.right * w : slot.left - crop.left * w;
        if (ink != null) ink.set(Math.max(slot.left, x + crop.left * w), slot.top,
                Math.min(slot.right, x + crop.right * w), slot.bottom);
        return new RectF(x, slot.centerY() - h / 2, x + w, slot.centerY() + h / 2);
    }

    private static RectF measure(Drawable drawable, float w, float h) {
        int width = Math.max(1, Math.round(SAMPLE * w / Math.max(w, h)));
        int height = Math.max(1, Math.round(SAMPLE * h / Math.max(w, h)));
        Rect original = new Rect(drawable.getBounds());
        Bitmap sample = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        try {
            drawable.setBounds(0, 0, width, height);
            drawable.draw(new Canvas(sample));
            int[] pixels = new int[width * height];
            sample.getPixels(pixels, 0, width, 0, 0, width, height);
            int first = width, end = 0;
            for (int at = 0; at < pixels.length; at++) {
                if ((pixels[at] >>> 24) == 0) continue;
                int x = at % width;
                first = Math.min(first, x);
                end = Math.max(end, x + 1);
            }
            if (end > first) return new RectF((float) first / width, 0, (float) end / width, 1);
        } catch (RuntimeException unsupportedSoftwareDrawing) {
            // A hardware-only asset can still be drawn normally in the card.
        } finally {
            drawable.setBounds(original);
            sample.recycle();
        }
        return new RectF(0, 0, 1, 1);
    }
}
