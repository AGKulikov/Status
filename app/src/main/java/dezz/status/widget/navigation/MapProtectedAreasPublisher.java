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
    // Seven legacy body limits. For the cluster also supply a conservative
    // envelope for a leader ending in the transparent end of the vignette.
    private final float[] ordinaryViewport = new float[7];
    private final float[] clusterViewport = new float[11];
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
        boolean separateTip = cluster && (vignetteX > 0 || vignetteTop > 0 || vignetteBottom > 0);
        float[] viewport = separateTip ? clusterViewport : ordinaryViewport;
        if (separateTip) {
            // Worst case: the outermost vignette pixel is opaque. Keep at
            // least 75% of the signal on each axis. Hard parent clipping never
            // changes, even with a partially visible or translated TextureView.
            viewport[7] = Math.max(rect.left, .75f * vignetteX * sx);
            viewport[8] = Math.max(rect.top, .75f * vignetteTop * sy);
            viewport[9] = Math.min(rect.right, width - .75f * vignetteX * sx);
            viewport[10] = Math.min(rect.bottom, height - .75f * vignetteBottom * sy);
        }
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
            if (separateTip) viewport[7] = viewport[8] = viewport[9] = viewport[10] = 0f;
        }
        int written = 0;
        if (viewport[2] > viewport[0] && viewport[3] > viewport[1]) {
            for (int i = 0; i < Math.min(count, MapProtectedAreasCollector.MAX_RECTS); i++) {
                int p = i * 4;
                rect.set(areas[p], areas[p + 1], areas[p + 2], areas[p + 3]);
                toMap(parent, canvas, map, rect, sx, sy);
                // Decorations in the additional strip also veto the leader.
                int j = separateTip ? 7 : 0;
                if (!rect.intersect(viewport[j], viewport[j + 1], viewport[j + 2], viewport[j + 3])) continue;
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
