/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.graphics.PointF;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Exact route events rendered with Navigator's own stock images through its real 30.3 API. */
final class RouteRoadEventMapLayer implements RoadEventRouteSynchronizer.Sink {
    private Object map, collection, stockProvider;
    private final String displayName;
    private List<RoadEventRouteSynchronizer.Event> events = Collections.emptyList();
    private RoadEventVisibility visibility;
    private boolean night, unifiedCameras;
    private int scalePercent = 100, cameraScalePercent = 100;
    private float zIndex;
    private final List<Object> images = new ArrayList<>();
    private final List<ReadyEvent> readyEvents = new ArrayList<>();
    private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable placementInvalidationListener;

    void setPlacementInvalidationListener(Runnable listener) { placementInvalidationListener = listener; }

    /** Native events keep their exact point and stock collision policy, but known bodies protect balloons. */
    void relayout(MapOverlayPlacementCoordinator coordinator) {
        coordinator.clearOwner("route_events");
        float zoom = 0f;
        try { zoom = ((Number) invoke(invoke(map, "getCameraPosition", new Class<?>[0]), "getZoom", new Class<?>[0])).floatValue(); }
        catch (Exception unavailable) { return; }
        for (ReadyEvent event : readyEvents) {
            if (!event.ready) continue;
            try {
                invoke(event.placemark, "setVisible", new Class<?>[]{boolean.class}, true);
                float factor = event.scale * zoomScale(event.zoomFunction, zoom);
                if (!Float.isFinite(factor) || factor <= 0f || event.width <= 0 || event.height <= 0) continue;
                double lat = ((Number) invoke(event.point, "getLatitude", new Class<?>[0])).doubleValue();
                double lon = ((Number) invoke(event.point, "getLongitude", new Class<?>[0])).doubleValue();
                coordinator.reserveFixed("route_events", event.key, lat, lon,
                        Math.max(1, Math.round(event.width * factor)), Math.max(1, Math.round(event.height * factor)),
                        event.anchor.x, event.anchor.y);
            } catch (Exception unavailable) { /* Native provider remains responsible for unknown geometry. */ }
        }
    }

    private static float zoomScale(List<?> function, float zoom) throws Exception {
        if (function.isEmpty()) return 1f;
        float previousZoom = Float.NaN, previousScale = Float.NaN;
        for (Object point : function) {
            float z, scale;
            if (point instanceof PointF) { z = ((PointF) point).x; scale = ((PointF) point).y; }
            else {
                z = ((Number) invoke(point, "getZoom", new Class<?>[0])).floatValue();
                scale = ((Number) invoke(point, "getScale", new Class<?>[0])).floatValue();
            }
            if (zoom <= z) {
                if (!Float.isFinite(previousZoom) || z <= previousZoom) return scale;
                return previousScale + (scale - previousScale) * (zoom - previousZoom) / (z - previousZoom);
            }
            previousZoom = z; previousScale = scale;
        }
        return previousScale;
    }

    RouteRoadEventMapLayer(String displayName) { this.displayName = displayName; }

    void attach(Object map, Object provider) throws Exception {
        this.map = map;
        stockProvider = provider;
        render(events);
    }

    void detach() { clear(); collection = null; map = null; stockProvider = null; }

    void configure(Map<String, String> modes, boolean active, boolean night,
                   boolean unifiedCameras, int scale, int cameraScale, int priority) {
        float nextZ = NavigationMapProfile.layerZ(priority);
        if (visibility != null && visibility.matches(modes, active) && this.night == night
                && this.unifiedCameras == unifiedCameras && scalePercent == scale
                && cameraScalePercent == cameraScale && zIndex == nextZ) return;
        visibility = new RoadEventVisibility(modes, active);
        this.night = night; this.unifiedCameras = unifiedCameras;
        scalePercent = scale; cameraScalePercent = cameraScale; zIndex = nextZ;
        try { render(events); }
        catch (Exception failure) { report("configuration_failed=" + failure.getClass().getSimpleName()); }
    }

    @Override public void render(List<RoadEventRouteSynchronizer.Event> next) throws Exception {
        events = next;
        if (map == null || stockProvider == null || visibility == null) return;
        if (collection == null) collection = MapObjectLayerFactory.create(map,
                MapSublayerOrder.ROUTE_EVENTS, MapObjectLayerFactory.EQUAL, zIndex);
        clear();
        MapObjectLayerFactory.setZIndex(collection, zIndex);
        int hidden = 0, replaced = 0, submitted = 0, unavailable = 0;
        String firstFailure = "none";
        Map<String, Integer> submittedTags = new java.util.TreeMap<>();
        for (RoadEventRouteSynchronizer.Event event : next) {
            ArrayList<Object> allowed = new ArrayList<>();
            for (Object tag : event.tags) {
                if (visibility.allows(Collections.singletonList(tag), true)) allowed.add(tag);
            }
            if (allowed.isEmpty()) { hidden++; continue; }
            boolean cameraOwned = unifiedCameras && RouteCameraPolicy.isCameraRecord(event.tags);
            ArrayList<Object> tags = new ArrayList<>();
            for (Object tag : allowed) {
                if (!cameraOwned || !RouteCameraPolicy.isReplacedCameraTag(String.valueOf(tag))) tags.add(tag);
            }
            if (tags.isEmpty()) { replaced++; continue; }
            try {
                Style style = stockStyle(tags);
                if (style.image == null) { unavailable++; continue; }
                Object placemark = invoke(collection, "addEmptyPlacemark", new Class<?>[]{Class.forName(
                        "com.yandex.mapkit.geometry.Point")}, event.point);
                MapObjectLayerFactory.hideUntilTextured(placemark);
                Class<?> iconClass = Class.forName("com.yandex.mapkit.map.IconStyle");
                Object icon = iconClass.getConstructor().newInstance();
                if (style.anchor != null) invoke(icon, "setAnchor", new Class<?>[]{PointF.class}, style.anchor);
                invoke(icon, "setZIndex", new Class<?>[]{Float.class}, Float.valueOf(zIndex));
                int scale = scalePercent;
                for (Object tag : tags) if (RouteCameraPolicy.isControl(String.valueOf(tag))) {
                    scale = cameraScalePercent; break;
                }
                invoke(icon, "setScale", new Class<?>[]{Float.class}, Float.valueOf(scale / 100f));
                images.add(style.image);
                if (!style.zoomFunction.isEmpty()) {
                    invoke(placemark, "setScaleFunction", new Class<?>[]{List.class}, style.zoomFunction);
                }
                ReadyEvent ready = new ReadyEvent();
                ready.key = Integer.toString(readyEvents.size());
                ready.point = event.point; ready.placemark = placemark;
                ready.anchor = style.anchor == null ? new PointF(.5f, .5f) : style.anchor;
                ready.scale = scale / 100f; ready.zoomFunction = style.zoomFunction;
                try {
                    Object bitmap = invoke(style.image, "getImage", new Class<?>[0]);
                    if (bitmap instanceof android.graphics.Bitmap) {
                        ready.width = ((android.graphics.Bitmap) bitmap).getWidth();
                        ready.height = ((android.graphics.Bitmap) bitmap).getHeight();
                    }
                } catch (Exception imageUnavailable) { /* Do not invent a footprint for an opaque provider. */ }
                readyEvents.add(ready);
                Object ownerMap = map;
                ready.callback = PlacemarkImageBinding.load(placemark, style.image, icon, () -> main.post(() -> {
                    if (map != ownerMap || !readyEvents.contains(ready)) return;
                    ready.ready = true;
                    if (placementInvalidationListener != null) placementInvalidationListener.run();
                    else try { invoke(placemark, "setVisible", new Class<?>[]{boolean.class}, true); }
                    catch (Exception visibilityFailure) { ready.ready = false; }
                }));
                submitted++;
                for (Object tag : tags) {
                    String name = String.valueOf(tag);
                    Integer count = submittedTags.get(name);
                    submittedTags.put(name, count == null ? 1 : count + 1);
                }
            } catch (Exception eventFailure) {
                unavailable++;
                if ("none".equals(firstFailure)) {
                    Throwable cause = eventFailure;
                    for (int i = 0; i < 4 && cause.getCause() != null; i++) cause = cause.getCause();
                    firstFailure = cause.getClass().getSimpleName();
                }
            }
        }
        report("source=" + next.size() + ", submitted=" + submitted + ", hidden=" + hidden
                + ", camera_replacements=" + replaced + ", unavailable=" + unavailable
                + ", first_failure=" + firstFailure + ", submitted_tags=" + submittedTags);
        if (placementInvalidationListener != null) placementInvalidationListener.run();
    }

    private Style stockStyle(List<?> tags) throws Exception {
        return stockStyle(stockProvider, tags, night);
    }

    /** Ask the installed Navigator provider which artwork wins for these exact control tags. */
    static String selectedCameraImageId(Object provider, List<String> tags) throws Exception {
        Class<?> tagClass = Class.forName("com.yandex.mapkit.road_events.EventTag");
        List<Object> nativeTags = new ArrayList<>();
        for (String tag : tags) {
            if (!RouteCameraPolicy.isControl(tag)) continue;
            @SuppressWarnings({"rawtypes", "unchecked"})
            Object nativeTag = Enum.valueOf((Class) tagClass, tag);
            nativeTags.add(nativeTag);
        }
        if (provider == null || nativeTags.isEmpty()) return null;
        // Day/night affects colours, not the provider's selected control category.
        Style style = stockStyle(provider, nativeTags, false);
        return style.image == null ? null : String.valueOf(invoke(style.image, "getId", new Class<?>[0]));
    }

    private static Style stockStyle(Object stockProvider, List<?> tags, boolean night) throws Exception {
        Class<?> propertiesClass = Class.forName("com.yandex.mapkit.road_events_layer.RoadEventStylingProperties");
        Object properties = Proxy.newProxyInstance(propertiesClass.getClassLoader(),
                new Class<?>[]{propertiesClass}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getTags": return tags;
                        case "isOnRoute": case "isValid": case "hasSignificanceGreaterOrEqual": return true;
                        case "isSelected": case "isUserEvent": case "isInFuture": return false;
                        case "hashCode": return System.identityHashCode(proxy);
                        case "equals": return proxy == args[0];
                        case "toString": return "NatroDrivingRouteEvent";
                        default: throw new UnsupportedOperationException(method.getName());
                    }
                });
        Class<?> styleClass = Class.forName("com.yandex.mapkit.road_events_layer.RoadEventStyle");
        Style captured = new Style();
        Object style = Proxy.newProxyInstance(styleClass.getClassLoader(), new Class<?>[]{styleClass},
                (proxy, method, args) -> captured.call(proxy, method, args));
        Object accepted = invoke(stockProvider, "provideStyle",
                new Class<?>[]{propertiesClass, boolean.class, float.class, styleClass},
                properties, night, 1f, style);
        if (!Boolean.TRUE.equals(accepted)) captured.image = null;
        return captured;
    }

    private void clear() {
        if (collection != null) {
            try { invoke(collection, "clear", new Class<?>[0]); } catch (Exception ignored) {}
        }
        images.clear();
        readyEvents.clear();
    }
    private void report(String text) {
        NavigationBridgeClient.reportDiagnostic("route-events display=" + displayName + ", " + text);
    }

    private static final class Style {
        Object image, caption;
        PointF anchor;
        int zoomMin;
        List<?> zoomFunction = Collections.emptyList();
        Object call(Object proxy, Method method, Object[] args) {
            switch (method.getName()) {
                case "setIconImage": image = args[0]; return null;
                case "setIconAnchor": anchor = (PointF) args[0]; return null;
                case "getIconAnchor": return anchor;
                case "setZoomScaleFunction": zoomFunction = (List<?>) args[0]; return null;
                case "getZoomScaleFunction": return zoomFunction;
                case "setCaptionStyle": caption = args[0]; return null;
                case "getCaptionStyle": return caption;
                case "setZoomMin": zoomMin = ((Number) args[0]).intValue(); return null;
                case "getZoomMin": return zoomMin;
                case "isValid": return true;
                case "hashCode": return System.identityHashCode(proxy);
                case "equals": return proxy == args[0];
                case "toString": return "NatroCapturedStockEventStyle";
                default: throw new UnsupportedOperationException(method.getName());
            }
        }
    }
    private static final class ReadyEvent {
        String key;
        Object point, placemark, callback;
        PointF anchor;
        int width, height;
        float scale;
        List<?> zoomFunction;
        boolean ready;
    }
    private static Object invoke(Object target, String name, Class<?>[] types, Object... args) throws Exception {
        return ReflectMethods.publicMethod(target.getClass(), name, types).invoke(target, args);
    }
}
