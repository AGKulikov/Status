/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.hud;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.RectF;
import android.graphics.SurfaceTexture;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import dezz.status.widget.diagnostics.DiagnosticJournal;
import dezz.status.widget.navigation.NavigationHudEndpointService;
import dezz.status.widget.navigation.MapEdgeFade;
import dezz.status.widget.navigation.MapStartupDiagnostics;
import dezz.status.widget.navigation.MapProtectedAreasPublisher;

/**
 * One HUD view tree: a producer-owned map Surface below Natro's independently placed widgets.
 *
 * <p>{@link TextureView} is deliberate. Unlike SurfaceView it participates in this window's
 * normal composition, so Canvas widgets may overlap the map without screenshots or frame copies.
 * Navigator receives only the Surface lease and renders its second MapWindow directly into it.</p>
 */
final class HudCompositeView extends FrameLayout
        implements TextureView.SurfaceTextureListener {
    @NonNull private HudPanelConfig config;
    private final HudRuntimeData runtimeData;
    private final boolean localHudViewport;
    @NonNull private final TextureView mapTexture;
    @NonNull private final HudCanvasView canvas;
    @Nullable private Surface leasedSurface;
    @Nullable private SurfaceTexture leasedTexture;
    private int leasedWidth;
    private int leasedHeight;
    @Nullable private HudElementConfig activeMap;
    /** Apply configured opacity on the first update of the currently published surface. */
    private float desiredMapAlpha = 1f;
    private boolean awaitingFirstMapFrame = true;
    private long firstFrameWaitStarted;
    private final MapEdgeFade mapEdgeFade = new MapEdgeFade();
    private final RectF edgeBounds = new RectF();
    private final MapProtectedAreasPublisher protectedAreas = new MapProtectedAreasPublisher();

    HudCompositeView(@NonNull Context context,
                     @NonNull HudPanelConfig config,
                     @NonNull HudRuntimeData data,
                     boolean localHudViewport) {
        super(context);
        this.config = config;
        this.runtimeData = data;
        this.localHudViewport = localHudViewport;
        setBackgroundColor(Color.TRANSPARENT);
        setClipChildren(true);
        setClipToPadding(true);

        mapTexture = new TextureView(context);
        mapTexture.setOpaque(true);
        mapTexture.setAlpha(0f);
        // TextureView rejects every background Drawable on Android 9, including the Drawable
        // produced by setBackgroundColor(). Its opaque producer surface is already black before
        // Navigator submits the first frame, so no View background is needed here.
        mapTexture.setSurfaceTextureListener(this);
        mapTexture.addOnLayoutChangeListener((view, left, top, right, bottom,
                oldLeft, oldTop, oldRight, oldBottom) -> {
            if (right - left <= 1 || bottom - top <= 1) return;
            publishLaidOutSurface();
            invalidateCanvasGeometry();
        });
        addView(mapTexture, new LayoutParams(1, 1));

        canvas = new HudCanvasView(context, config, data, false, null, localHudViewport);
        canvas.setProtectedAreasListener((areas, count, left, top, right, bottom) -> {
            HudElementConfig map = activeMap;
            if (map == null || leasedSurface == null) return;
            float edge = map.options.optBoolean("edgeBlurEnabled", false)
                    && map.options.optInt("edgeBlurStrengthPercent", 100) > 0
                    ? Math.max(0, map.options.optInt("edgeBlurSizePx", 24)) : 0f;
            protectedAreas.publish(this, canvas, mapTexture, leasedSurface, false,
                    leasedWidth, leasedHeight,
                    HudTransientVisibility.visible(map, config, false, runtimeData.volumeVisible()),
                    Math.max(0, map.options.optInt("cornerRadiusPx", 0)), edge, 0f, 0f, 0f,
                    areas, count, left, top, right, bottom);
        });
        addView(canvas, new LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        reconcileMapElement();
    }

    private void invalidateCanvasGeometry() { if (canvas != null) canvas.invalidate(); }

    void updateConfig(@NonNull HudPanelConfig next) {
        config = next;
        canvas.updateConfig(next);
        reconcileMapElement();
    }

    void invalidateHud() {
        canvas.invalidate();
        invalidate();
    }

    boolean hasUsableWindow() {
        return isAttachedToWindow() && (leasedSurface == null || leasedSurface.isValid());
    }

    @Override protected boolean drawChild(Canvas target, View child, long drawingTime) {
        if (child != mapTexture || activeMap == null) return super.drawChild(target, child, drawingTime);
        if (!HudTransientVisibility.visible(activeMap, config, false, runtimeData.volumeVisible()))
            return false;
        edgeBounds.set(child.getLeft(), child.getTop(), child.getRight(), child.getBottom());
        int save = mapEdgeFade.begin(target, edgeBounds,
                activeMap.options.optBoolean("edgeBlurEnabled", false),
                activeMap.options.optInt("edgeBlurSizePx", 24),
                activeMap.options.optInt("edgeBlurStrengthPercent", 100));
        boolean result = super.drawChild(target, child, drawingTime);
        mapEdgeFade.finish(target, save, edgeBounds);
        return result;
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        applyMapGeometry();
    }

    @Override
    protected void onDetachedFromWindow() {
        revokeSurface();
        super.onDetachedFromWindow();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        invalidateCanvasGeometry();
        tracePresentation();
    }

    private void tracePresentation() {
        if (mapTexture == null || leasedSurface == null) return;
        MapStartupDiagnostics.presentation(false, leasedSurface, mapTexture.getAlpha(),
                mapTexture.getVisibility(), getWindowVisibility(), isAttachedToWindow(), mapTexture.isOpaque());
    }

    private void reconcileMapElement() {
        boolean wasAbsent = activeMap == null;
        activeMap = HudDirectMapGeometry.find(config);
        if (activeMap == null) {
            revokeSurface();
            awaitingFirstMapFrame = true;
            firstFrameWaitStarted = android.os.SystemClock.uptimeMillis();
            mapTexture.setAlpha(0f);
            mapTexture.setVisibility(View.GONE);
            return;
        }
        if (wasAbsent) beginFirstFrameGate();
        mapTexture.setVisibility(View.VISIBLE);
        // MapKit emits an alpha substrate in the roads-only mode. TextureView must advertise the
        // same contract or SurfaceFlinger deliberately replaces every alpha pixel with black.
        boolean transparentMap = activeMap.options.optBoolean(
                "transparentBackground", false);
        mapTexture.setOpaque(!transparentMap);
        desiredMapAlpha = activeMap.options.optInt("opacityPercent", 100) / 100f;
        if (!awaitingFirstMapFrame) mapTexture.setAlpha(desiredMapAlpha);
        int radius = activeMap.options.optInt("cornerRadiusPx", 0);
        mapTexture.setOutlineProvider(new RoundedOutline(radius));
        mapTexture.setClipToOutline(radius > 0);
        invalidate();
        applyMapGeometry();
        tracePresentation();
    }

    private void applyMapGeometry() {
        HudElementConfig item = activeMap;
        if (item == null) return;
        // The HUD map geometry is derived from the fixed, verified 728x190 physical plane rather
        // than this View's measured size. Apply it while the overlay tree is still being built so
        // TextureView creates its first producer buffer at the real map size on cold boot. Waiting
        // for this root's onSizeChanged() is unreliable on the KX11 secondary-display overlay: the
        // root can arrive already measured, leaving TextureView at the constructor's 1x1 sentinel
        // until an unrelated Settings update calls updateConfig().
        RectF source = HudDirectMapGeometry.bounds(config, item, localHudViewport);
        int left = Math.round(source.left);
        int top = Math.round(source.top);
        int right = Math.round(source.right);
        int bottom = Math.round(source.bottom);
        LayoutParams params = (LayoutParams) mapTexture.getLayoutParams();
        int width = Math.max(1, right - left);
        int height = Math.max(1, bottom - top);
        boolean sizeChanged = params.width != width || params.height != height;
        params.width = width;
        params.height = height;
        params.leftMargin = left;
        params.topMargin = top;
        mapTexture.setLayoutParams(params);
        if (sizeChanged) mapTexture.requestLayout();
        mapTexture.invalidateOutline();
        // KX11 may keep the producer buffer at the constructor's temporary 1x1 size without
        // issuing onSurfaceTextureSizeChanged(). Reconcile after this geometry traversal as well
        // as from the layout listener above.
        mapTexture.post(this::publishLaidOutSurface);
    }

    @Override
    public void onSurfaceTextureAvailable(@NonNull SurfaceTexture texture,
                                          int width, int height) {
        DiagnosticJournal.infoAsync("map-startup", "profile=hud, stage=texture_available, size="
                + width + "x" + height + ", texture_id=" + System.identityHashCode(texture));
        beginFirstFrameGate();
        publishSurface(texture, width, height);
        mapTexture.post(this::publishLaidOutSurface);
    }

    @Override
    public void onSurfaceTextureSizeChanged(@NonNull SurfaceTexture texture,
                                            int width, int height) {
        publishSurface(texture, width, height);
    }

    @Override
    public boolean onSurfaceTextureDestroyed(@NonNull SurfaceTexture texture) {
        DiagnosticJournal.infoAsync("map-startup", "profile=hud, stage=texture_destroyed, texture_id="
                + System.identityHashCode(texture));
        revokeSurface();
        beginFirstFrameGate();
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(@NonNull SurfaceTexture texture) {
        if (leasedTexture == texture && leasedSurface != null)
            MapStartupDiagnostics.frame(false, leasedSurface, texture.getTimestamp());
        // Recovery: a current surface update must be enough to show the map. Full tile loading
        // and bitmap heuristics can remain pending forever; neither may block presentation.
        if (awaitingFirstMapFrame && leasedTexture == texture && activeMap != null
                && leasedSurface != null && leasedSurface.isValid()) {
            long sentGeneration = NavigationHudEndpointService.sentMapGeneration(leasedSurface, false);
            if (sentGeneration < 0L) return;
            long frameTimestampNs = texture.getTimestamp();
            if (NavigationHudEndpointService.isMapInitialClear(leasedSurface, false, frameTimestampNs)) {
                DiagnosticJournal.infoAsync("map-startup", "profile=hud, initial_clear_ignored=true, generation=" + sentGeneration);
                return;
            }
            final Surface presentationSurface = leasedSurface;
            firstPresentation.onFrame(leasedSurface, frameTimestampNs, () -> {
                if (!awaitingFirstMapFrame || leasedSurface != presentationSurface || leasedTexture != texture || activeMap == null || leasedSurface == null || !leasedSurface.isValid()) return;
                awaitingFirstMapFrame = false;
                mapTexture.setAlpha(desiredMapAlpha);
                invalidateCanvasGeometry();
                tracePresentation();
                DiagnosticJournal.infoAsync("hud-map", "HUD surface updated; presentation enabled, opacity="
                        + desiredMapAlpha + ", first_update_wait_ms="
                        + (android.os.SystemClock.uptimeMillis() - firstFrameWaitStarted)
                        + ", sent_generation=" + sentGeneration
                        + ", texture_timestamp_ns=" + texture.getTimestamp()
                        + ", producer_frame_ack=not_observed, physical_display=unknown");
            });
        }
    }

    private final dezz.status.widget.navigation.MapStartupPresentation firstPresentation =
            new dezz.status.widget.navigation.MapStartupPresentation();

    private void beginFirstFrameGate() {
        firstPresentation.reset();
        awaitingFirstMapFrame = true;
        firstFrameWaitStarted = android.os.SystemClock.uptimeMillis();
        mapTexture.setAlpha(0f);
    }

    private void publishSurface(@NonNull SurfaceTexture texture, int width, int height) {
        // The TextureView is intentionally constructed at 1x1 until the HUD element geometry is
        // known. Publishing that placeholder made Navigator attach a permanent 1x1 MapWindow on
        // cold boot because this Android 9 compositor does not reliably send the resize callback.
        if (activeMap == null || width <= 1 || height <= 1) return;
        if (leasedSurface != null && leasedTexture == texture
                && leasedWidth == width && leasedHeight == height) return;
        // A resize of this live surface keeps its last frame visible during producer rebuild.
        if (leasedSurface == null || leasedTexture != texture) beginFirstFrameGate();
        texture.setDefaultBufferSize(width, height);
        if (leasedSurface != null && leasedTexture == texture) {
            // Reuse the TextureView/Surface and preserve its current presentation.
            // The endpoint nevertheless publishes a new generation: OffscreenMapWindow has
            // immutable creation dimensions and must rebuild its viewport instead of stretching
            // the old raster to this new rectangle.
            long generation = NavigationHudEndpointService.publishHudSurface(
                    leasedSurface, width, height,
                    getResources().getDisplayMetrics().densityDpi);
            if (generation >= 0L) {
                leasedWidth = width;
                leasedHeight = height;
                tracePresentation();
            }
            return;
        }
        Surface previous = leasedSurface;
        Surface replacement = new Surface(texture);
        // Publish the replacement before releasing the previous wrapper. The endpoint replaces
        // the lease atomically, so Navigator never receives a detach-only interval and the last
        // composed TextureView buffer remains visible while MapKit reconciles the new dimensions.
        int dpi = getResources().getDisplayMetrics().densityDpi;
        long generation = NavigationHudEndpointService.publishHudSurface(
                replacement, width, height, dpi);
        if (generation < 0L) {
            try { replacement.release(); } catch (RuntimeException ignored) {}
            return;
        }
        leasedSurface = replacement;
        leasedTexture = texture;
        leasedWidth = width;
        leasedHeight = height;
        tracePresentation();
        if (previous != null) {
            NavigationHudEndpointService.revokeHudSurface(previous);
            try { previous.release(); } catch (RuntimeException ignored) {}
        }
        DiagnosticJournal.infoAsync("hud-map",
                "HUD TextureView surface published; generation=" + generation
                        + ", size=" + width + "x" + height
                        + ", transparent=" + !mapTexture.isOpaque());
    }

    private void publishLaidOutSurface() {
        if (activeMap == null || !mapTexture.isAvailable()) return;
        SurfaceTexture texture = mapTexture.getSurfaceTexture();
        if (texture == null) return;
        publishSurface(texture, mapTexture.getWidth(), mapTexture.getHeight());
    }

    private void revokeSurface() {
        Surface current = leasedSurface;
        leasedSurface = null;
        leasedTexture = null;
        leasedWidth = 0;
        leasedHeight = 0;
        if (current == null) return;
        NavigationHudEndpointService.revokeHudSurface(current);
        try {
            current.release();
        } catch (RuntimeException ignored) {}
    }

    private static final class RoundedOutline extends ViewOutlineProvider {
        private final int radius;

        RoundedOutline(int radius) {
            this.radius = Math.max(0, radius);
        }

        @Override
        public void getOutline(View view, Outline outline) {
            outline.setRoundRect(0, 0, Math.max(1, view.getWidth()),
                    Math.max(1, view.getHeight()), radius);
        }
    }
}
