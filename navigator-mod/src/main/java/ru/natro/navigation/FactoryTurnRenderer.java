/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PointF;
import android.graphics.RectF;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

/**
 * One renderer per destination. The two 30.3.0 factories own detached mutable views.
 * Only materialized bitmaps leave this object; measured geometry and rendering always
 * refer to the same texture, scale, theme, and anchor. No second guidance layer.
 */
final class FactoryTurnRenderer {
    private static final String FACTORIES =
            "com.yandex.mapkit.styling.automotivenavigation.balloons.";
    private static final Class<?>[] EMPTY = new Class<?>[0];
    private final Context context;
    private final int variant;
    private final FactoryTurnRenderer[] alternatives = new FactoryTurnRenderer[11];
    private final HashMap<String, Object> anchors = new HashMap<>();
    private Object factory, texture;
    private boolean combined, night;
    private LaneGuidanceAppearance style;
    private FactoryTurnArtwork prepared;
    private int requestedScale, windowWidth, windowHeight;
    private float scale;
    private List<MapOverlayPlacementCoordinator.Footprint> footprints;
    private final HashMap<MapOverlayPlacementCoordinator.Footprint, Bitmap> inspected = new HashMap<>();

    FactoryTurnRenderer(Context context) {
        this(context, 0);
    }

    private FactoryTurnRenderer(Context context, int variant) {
        this.context = context;
        this.variant = variant;
    }

    void reset() {
        prepared = null;
        inspected.clear();
        texture = factory = null;
        footprints = null;
        style = null;
        java.util.Arrays.fill(alternatives, null);
    }

    List<MapOverlayPlacementCoordinator.Footprint> prepare(FactoryTurnArtwork input,
            boolean withLanes, boolean nightMode, LaneGuidanceAppearance appearance,
            int percent, MapOverlayPlacementCoordinator coordinator) throws Exception {
        int width = coordinator.viewportWidth(), height = coordinator.viewportHeight();
        if (width <= 0 || height <= 0 || percent < 1)
            throw new IllegalArgumentException("Invalid maneuver viewport");
        if (factory == null || combined != withLanes || night != nightMode || !appearance.same(style)) {
            reset();
            combined = withLanes;
            night = nightMode;
            style = appearance;
            Class<?> type = Class.forName(FACTORIES + (combined
                    ? "ManoeuvreWithLaneSignBalloonTextureFactory" : "ManoeuvreBalloonTextureFactory"));
            Class<?> colors = Class.forName("com.yandex.mapkit.styling.automotive.balloons.BalloonColors");
            Object candidate = type.getConstructor(Context.class, colors).newInstance(context, null);
            // 4..6 share one native measurement each for intermediate centre legs
            // and longer diagonals. 7 can fit a narrow slot next to a HUD overlay.
            // After 1/2/3/4 and 1.5/2.5/3.5 lengths, try the remaining tight
            // centre slot or a longer, unmodified native diagonal around a pin.
            float center = variant < 4 ? variant + 1f : variant == 7 ? .75f
                    : variant == 8 ? .5f : variant == 9 ? 4.5f
                    : variant >= 10 ? variant - 4f : variant - 2.5f;
            float corner = variant >= 10 ? 0f : variant >= 8 ? (variant - 4) * .5f
                    : variant >= 4 && variant <= 6 ? (variant - 3) * .5f : 0f;
            style.configureTurnFactory(candidate, center, corner);
            factory = candidate;
        }
        if (prepared == input && requestedScale == percent && width == windowWidth
                && height == windowHeight) return footprints;
        prepared = null;
        inspected.clear();
        scale = percent / 100f;
        footprints = measure(input);
        float maxWidth = 0f, maxHeight = 0f;
        for (MapOverlayPlacementCoordinator.Footprint f : footprints) {
            RectF body = f.collisionBody;
            maxWidth = Math.max(maxWidth, body.width());
            maxHeight = Math.max(maxHeight, body.height());
        }
        float fit = TurnBalloonLayout.fitScale(maxWidth / scale, maxHeight / scale, width, height, scale);
        if (fit <= 0f) throw new IllegalArgumentException("No room for maneuver");
        if (fit < scale) {
            // Let the factory rasterize at the destination size, never crop a native symbol.
            scale = fit;
            footprints = measure(input);
        }
        requestedScale = percent;
        windowWidth = width;
        windowHeight = height;
        prepared = input;
        return footprints;
    }

    /**
     * A second, lazy Yandex texture with a longer centre leg. It must own its own
     * views: creating this texture cannot invalidate the normal one in the same pass.
     * Always measure all eight anchors, including the four unchanged diagonals.
     */
    List<MapOverlayPlacementCoordinator.Footprint> prepareExtended(
            MapOverlayPlacementCoordinator coordinator) throws Exception {
        return prepareOther(coordinator, 1);
    }

    /** The usual far fallback is three times the stock centre-leg height. */
    List<MapOverlayPlacementCoordinator.Footprint> prepareFar(
            MapOverlayPlacementCoordinator coordinator) throws Exception {
        return prepareOther(coordinator, 2);
    }

    /** Last resort for a crowded approach. Leave the body and geographic anchor unchanged. */
    List<MapOverlayPlacementCoordinator.Footprint> prepareOuter(
            MapOverlayPlacementCoordinator coordinator) throws Exception {
        return prepareOther(coordinator, 3);
    }

    List<MapOverlayPlacementCoordinator.Footprint> prepareIntermediate(
            MapOverlayPlacementCoordinator coordinator, int index) throws Exception {
        if (index < 4 || index > alternatives.length) return Collections.emptyList();
        return prepareOther(coordinator, index);
    }

    private List<MapOverlayPlacementCoordinator.Footprint> prepareOther(
            MapOverlayPlacementCoordinator coordinator, int index) throws Exception {
        if (variant != 0 || prepared == null) return Collections.emptyList();
        FactoryTurnRenderer other = alternatives[index - 1];
        if (other == null) alternatives[index - 1] = other = new FactoryTurnRenderer(context, index);
        List<MapOverlayPlacementCoordinator.Footprint> result = other.prepare(
                prepared, combined, night, style, requestedScale, coordinator);
        if (other.scale != scale) return Collections.emptyList();
        return result;
    }

    private List<MapOverlayPlacementCoordinator.Footprint> measure(FactoryTurnArtwork input)
            throws Exception {
        Class<?> balloon = Class.forName("com.yandex.mapkit.navigation.automotive.layer.Balloon");
        texture = factory.getClass().getMethod("createTexture", balloon, boolean.class, float.class)
                .invoke(factory, input.balloon, night, scale);
        ArrayList<MapOverlayPlacementCoordinator.Footprint> result = new ArrayList<>(8);
        for (String side : MapOverlayPlacementCoordinator.placementLegNames()) {
            Object anchor = anchors.get(side);
            if (anchor == null) {
                anchor = balloonAnchor(side);
                anchors.put(side, anchor);
            }
            Object geometry = anchored("getBalloonGeometry", anchor);
            // BalloonTexture.create truncates the scaled dimensions before allocating the bitmap.
            int w = ((Number) get(geometry, "getWidth")).intValue();
            int h = ((Number) get(geometry, "getHeight")).intValue();
            PointF tip = (PointF) get(geometry, "getImageAnchor");
            Object rect = get(geometry, "getBalloonRect");
            PointF min = (PointF) get(rect, "getMin");
            PointF max = (PointF) get(rect, "getMax");
            if (w < 1 || h < 1 || (long) w * h > 4 * 1024 * 1024
                    || !(tip.x >= 0 && tip.x <= 1 && tip.y >= 0 && tip.y <= 1)
                    || !(min.x >= 0 && min.y >= 0 && max.x > min.x && max.y > min.y
                    && max.x < w + 1f && max.y < h + 1f))
                throw new IllegalArgumentException("Malformed native balloon geometry");
            RectF body = new RectF(min.x, min.y, Math.min(max.x, w), Math.min(max.y, h));
            if (body.isEmpty()) throw new IllegalArgumentException("Empty native balloon body");
            MapOverlayPlacementCoordinator.Footprint f =
                    new MapOverlayPlacementCoordinator.Footprint(side, w, h, tip.x, tip.y, body, variant);
            if (combined && !side.endsWith("_CENTER")) f.inkReader = this::inspect;
            result.add(f);
        }
        return result;
    }

    private int[] inspect(MapOverlayPlacementCoordinator.Footprint f) throws Exception {
        Bitmap bitmap = render(f);
        int[] pixels = new int[f.width * f.height];
        bitmap.getPixels(pixels, 0, f.width, 0, 0, f.width, f.height);
        inspected.put(f, bitmap);
        return pixels;
    }

    Bitmap render(MapOverlayPlacementCoordinator.Footprint footprint) throws Exception {
        if (footprint.sideRise() != 0) return tiltSide(render(footprint.nativeCorner), footprint);
        if (footprint.nativeCorner != null) return raiseCorner(render(footprint.nativeCorner), footprint);
        if (variant == 0 && footprint.variant != 0) {
            FactoryTurnRenderer other = alternatives[footprint.variant - 1];
            if (other != null && other.prepared == prepared && prepared != null && other.scale == scale)
                return other.render(footprint);
            throw new IllegalStateException("Maneuver leg changed before draw");
        }
        if (prepared == null || !footprints.contains(footprint))
            throw new IllegalStateException("Maneuver texture changed before draw");
        Bitmap preview = inspected.get(footprint);
        if (preview != null) {
            if (preview.isRecycled()) throw new IllegalStateException("Inspected turn image was recycled");
            return preview;
        }
        Object anchor = anchors.get(footprint.legName);
        View turnView = (View) anchored("getView", anchor);
        style.configureView(turnView);
        style.configureDirectionBlocks(turnView, factory, night);
        Object provider = style.createImage(texture, anchor, scale);
        Bitmap bitmap = (Bitmap) get(provider, "getImage");
        if (bitmap == null || bitmap.isRecycled() || bitmap.getWidth() != footprint.width
                || bitmap.getHeight() != footprint.height)
            throw new IllegalArgumentException("Maneuver image differs from measured footprint");
        return bitmap;
    }

    static Bitmap tiltSide(Bitmap source, MapOverlayPlacementCoordinator.Footprint f) {
        Bitmap target = Bitmap.createBitmap(f.width, f.height, Bitmap.Config.ARGB_8888);
        target.setDensity(source.getDensity());
        Canvas canvas = new Canvas(target);
        boolean right = "RIGHT_CENTER".equals(f.legName);
        // Copy all columns touching the factory body verbatim, with integer offset.
        canvas.save();
        canvas.clipRect(right ? 0 : f.split, 0, right ? f.split : f.width, f.height);
        canvas.drawBitmap(source, 0f, f.bodyOffset, null);
        canvas.restore();
        // The shear is zero at the join. Only the original side tail is tilted.
        if (f.cursorSide()) canvas.clipRect(f.sideLeft(), f.sideTop(), f.sideRight(), f.sideBottom());
        else canvas.clipRect(right ? f.split : 0, 0, right ? f.width : f.split, f.height);
        Matrix tail = new Matrix();
        tail.setValues(new float[]{
                1f, 0f, 0f,
                f.shear, 1f, f.bodyOffset - f.shear * f.split,
                0f, 0f, 1f});
        canvas.drawBitmap(source, tail, new Paint(Paint.FILTER_BITMAP_FLAG));
        return target;
    }

    static Bitmap raiseCorner(Bitmap source, MapOverlayPlacementCoordinator.Footprint f) {
        Bitmap target = Bitmap.createBitmap(f.width, f.height, Bitmap.Config.ARGB_8888);
        target.setDensity(source.getDensity());
        Canvas canvas = new Canvas(target);
        // A direct, integer-aligned copy of every row containing the sign.
        canvas.save();
        canvas.clipRect(0, 0, f.width, f.split);
        canvas.drawBitmap(source, f.bodyOffset, 0f, null);
        canvas.restore();
        // Both transforms agree exactly at the join. Only the original tail
        // below it is resampled, including its own colour, alpha and border.
        if (f.tipMasked()) canvas.clipRect(f.tailLeft(), f.split, f.tailRight(), f.tailBottom());
        else canvas.clipRect(0, f.split, f.width, f.height);
        Matrix tail = new Matrix();
        tail.setValues(new float[]{
                1f, f.shear, f.bodyOffset - f.shear * f.split,
                0f, f.stretch, (1f - f.stretch) * f.split,
                0f, 0f, 1f});
        canvas.drawBitmap(source, tail, new Paint(Paint.FILTER_BITMAP_FLAG));
        return target;
    }

    private static Object get(Object target, String method) throws Exception {
        return ReflectMethods.publicMethod(target.getClass(), method, EMPTY).invoke(target);
    }

    private Object anchored(String method, Object anchor) throws Exception {
        return ReflectMethods.publicMethod(texture.getClass(), method, new Class<?>[]{anchor.getClass()})
                .invoke(texture, anchor);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static Object balloonAnchor(String legName) throws Exception {
        String[] parts = legName.split("_");
        String vertical;
        String horizontal;
        if (parts.length == 2) {
            if ("LEFT".equals(parts[0]) || "RIGHT".equals(parts[0])) {
                horizontal = parts[0];
                vertical = parts[1];
            } else {
                vertical = parts[0];
                horizontal = parts[1];
            }
        } else {
            vertical = "CENTER";
            horizontal = "LEFT";
        }
        Class<?> verticalClass = Class.forName(
                "com.yandex.mapkit.navigation.balloons.VerticalPosition");
        Class<?> horizontalClass = Class.forName(
                "com.yandex.mapkit.navigation.balloons.HorizontalPosition");
        Object verticalValue = Enum.valueOf((Class<? extends Enum>) verticalClass, vertical);
        Object horizontalValue = Enum.valueOf((Class<? extends Enum>) horizontalClass, horizontal);
        Class<?> anchorClass = Class.forName(
                "com.yandex.mapkit.navigation.balloons.BalloonAnchor");
        return anchorClass.getConstructor(verticalClass, horizontalClass)
                .newInstance(verticalValue, horizontalValue);
    }
}
