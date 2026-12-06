/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.navigation;

import android.graphics.Matrix;
import android.graphics.RectF;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;

/** Maps actual drawn canvas footprints through sibling view transforms into the leased buffer. */
public final class MapProtectedAreasPublisher {
    private final Matrix inverseMap = new Matrix();
    private final RectF rect = new RectF();
    private final float[] viewport = new float[7];
    private final float[] mapped = new float[MapProtectedAreasCollector.MAX_RECTS * 4];

    public void publish(ViewGroup parent, View canvas, View map, Surface surface,
                        boolean cluster, int width, int height, boolean visible,
                        float cornerRadius, float edgeSize, float vignetteX,
                        float vignetteTop, float vignetteBottom,
                        float[] areas, int count, float l, float t, float r, float b) {
        if (surface == null || width <= 0 || height <= 0
                || map.getWidth() <= 0 || map.getHeight() <= 0) return;
        if (!map.getMatrix().invert(inverseMap)) return;
        float sx = width / (float) map.getWidth(), sy = height / (float) map.getHeight();
        rect.set(l, t, r, b);
        toMap(parent, canvas, map, rect, sx, sy);
        viewport[0] = Math.max(0f, Math.max(rect.left, vignetteX * sx));
        viewport[1] = Math.max(0f, Math.max(rect.top, vignetteTop * sy));
        viewport[2] = Math.min(width, Math.min(rect.right, width - vignetteX * sx));
        viewport[3] = Math.min(height, Math.min(rect.bottom, height - vignetteBottom * sy));
        viewport[4] = Math.max(0f, cornerRadius * Math.min(sx, sy));
        viewport[5] = Math.max(0f, Math.min(width * .4999f, edgeSize * sx));
        viewport[6] = Math.max(0f, Math.min(height * .4999f, edgeSize * sy));
        if (!visible || !parent.isShown() || map.getVisibility() != View.VISIBLE
                || map.getAlpha() <= 0f || canvas.getAlpha() <= 0f
                || viewport[2] <= viewport[0] || viewport[3] <= viewport[1]) {
            viewport[0] = viewport[1] = viewport[2] = viewport[3] = 0f;
        }
        int written = 0;
        if (viewport[2] > viewport[0] && viewport[3] > viewport[1]) {
            for (int i = 0; i < Math.min(count, MapProtectedAreasCollector.MAX_RECTS); i++) {
                int p = i * 4;
                rect.set(areas[p], areas[p + 1], areas[p + 2], areas[p + 3]);
                toMap(parent, canvas, map, rect, sx, sy);
                if (!rect.intersect(viewport[0], viewport[1], viewport[2], viewport[3])) continue;
                int q = written++ * 4;
                mapped[q] = rect.left; mapped[q + 1] = rect.top;
                mapped[q + 2] = rect.right; mapped[q + 3] = rect.bottom;
            }
        }
        NavigationHudEndpointService.publishMapProtectedAreas(surface, cluster, width, height,
                viewport, mapped, written);
    }

    private void toMap(ViewGroup parent, View canvas, View map, RectF target, float sx, float sy) {
        canvas.getMatrix().mapRect(target);
        target.offset(canvas.getLeft(), canvas.getTop());
        // Both siblings share their parent's transform; it cancels. Parent clipping does not.
        if (!target.intersect(parent.getPaddingLeft(), parent.getPaddingTop(),
                parent.getWidth() - parent.getPaddingRight(),
                parent.getHeight() - parent.getPaddingBottom())) {
            target.setEmpty(); return;
        }
        target.offset(-map.getLeft(), -map.getTop());
        inverseMap.mapRect(target);
        target.set(target.left * sx, target.top * sy, target.right * sx, target.bottom * sy);
    }
}
