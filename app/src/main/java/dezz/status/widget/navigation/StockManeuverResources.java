/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.navigation;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.util.LruCache;
import java.util.List;

/** Draw only resources from the installed, signature-matched Navigator at target pixel size. */
public final class StockManeuverResources {
    public enum Availability {
        READY, HIDDEN, NO_MAIN, INVALID_RESOURCE, PACKAGE_UNAVAILABLE,
        UNTRUSTED_PACKAGE, MISSING_DRAWABLE, RESOURCE_ERROR
    }
    private static final String PACKAGE = "ru.yandex.yandexnavi";
    private final Context context;
    private final LruCache<String, Drawable> cache = new LruCache<>(128);
    private final ManeuverArtworkEdge cardEdge = new ManeuverArtworkEdge();
    private Resources resources;
    private long checkedAt, updatedAt;
    private int configuration;
    private Availability lookup = Availability.READY;
    public StockManeuverResources(Context context) { this.context = context.getApplicationContext(); }

    static boolean compatiblePackage(PackageInfo navigator, PackageManager manager, String host) {
        // Release numbers are not the resource contract. A new signed mod keeps the same
        // schema/drawable names; actual missing resources are rejected by get() below.
        return navigator != null && PACKAGE.equals(navigator.packageName)
                && manager.checkSignatures(host, PACKAGE) == PackageManager.SIGNATURE_MATCH;
    }
    /** A distance-only HUD frame has no drawable lookup to verify its source package. */
    private Availability trustedResources() {
        try {
            long now = SystemClock.elapsedRealtime();
            int config = context.getResources().getConfiguration().hashCode();
            if (resources == null || now - checkedAt >= 1000 || configuration != config) {
                PackageManager manager = context.getPackageManager();
                PackageInfo info = manager.getPackageInfo(PACKAGE, 0);
                if (!compatiblePackage(info, manager, context.getPackageName())) {
                    cache.evictAll(); resources = null;
                    return Availability.UNTRUSTED_PACKAGE;
                }
                if (resources == null || updatedAt != info.lastUpdateTime || configuration != config) {
                    cache.evictAll(); resources = manager.getResourcesForApplication(PACKAGE);
                    updatedAt = info.lastUpdateTime; configuration = config;
                }
                checkedAt = now;
            }
            return Availability.READY;
        } catch (PackageManager.NameNotFoundException unavailable) {
            cache.evictAll(); resources = null;
            return Availability.PACKAGE_UNAVAILABLE;
        } catch (Exception unavailable) {
            cache.evictAll(); resources = null;
            return Availability.RESOURCE_ERROR;
        }
    }

    private Drawable get(String name) {
        if (name.isEmpty() || !name.matches("[a-z0-9_]{1,160}")) {
            lookup = Availability.INVALID_RESOURCE;
            return null;
        }
        lookup = trustedResources();
        if (lookup != Availability.READY) return null;
        try {
            Drawable value = cache.get(name);
            if (value == null) {
                int id = resources.getIdentifier(name, "drawable", PACKAGE);
                if (id == 0) { lookup = Availability.MISSING_DRAWABLE; return null; }
                value = resources.getDrawable(id, null).mutate();
                cache.put(name, value);
            }
            lookup = Availability.READY;
            return value;
        } catch (Resources.NotFoundException unavailable) {
            lookup = Availability.MISSING_DRAWABLE;
        } catch (Exception unavailable) {
            lookup = Availability.RESOURCE_ERROR;
        }
        cache.evictAll(); resources = null; return null;
    }
    public boolean available(String name) { return get(name) != null; }
    public boolean available(StockManeuverCardState state) {
        return availability(state) == Availability.READY;
    }
    public Availability availability(StockManeuverCardState state) {
        if (!state.visible) return Availability.HIDDEN;
        if (state.distanceOnly) {
            Availability trust = trustedResources();
            if (trust != Availability.READY) return trust;
        }
        if (state.imageVisible && !available(state.image)) return lookup;
        if (!state.auxiliaryImage.isEmpty() && !available(state.auxiliaryImage)) return lookup;
        for (StockManeuverCardState.Sign sign : state.signs)
            if (!sign.image.isEmpty() && !available(sign.image)) return lookup;
        for (StockManeuverCardState.Sign sign : state.followingSigns)
            if (!sign.image.isEmpty() && !available(sign.image)) return lookup;
        if (!availableLanes(state.lanes) || !availableLanes(state.auxiliaryLanes)) return lookup;
        return Availability.READY;
    }
    private boolean availableLanes(List<StockManeuverCardState.Lane> lanes) {
        for (StockManeuverCardState.Lane lane : lanes) {
            for (String layer : lane.secondary) if (!available(layer)) return false;
            for (String layer : new String[]{lane.highlighted, lane.kind, lane.crop})
                if (!layer.isEmpty() && !available(layer)) return false;
        }
        return true;
    }
    public boolean draw(Canvas canvas, String name, RectF bounds, int alpha) {
        return draw(canvas, name, bounds, alpha, null, true);
    }
    public boolean draw(Canvas canvas, String name, RectF bounds, int alpha, Integer tint, boolean fit) {
        return drawColor(canvas, name, bounds, alpha, tint, fit, PorterDuff.Mode.SRC_ATOP);
    }
    public boolean drawTinted(Canvas canvas, String name, RectF bounds, int alpha,
                              Integer tint, boolean fit) {
        return drawColor(canvas, name, bounds, alpha, tint, fit, PorterDuff.Mode.SRC_IN);
    }
    private boolean drawColor(Canvas canvas, String name, RectF bounds, int alpha,
                              Integer tint, boolean fit, PorterDuff.Mode mode) {
        Drawable value = get(name);
        if (value == null || bounds.isEmpty()) return false;
        return drawFitted(canvas, value, bounds, alpha, tint, fit, mode);
    }

    /** Return the fitted viewport so the via-number moves with its arrow. */
    public RectF drawCardStart(Canvas canvas, String name, RectF slot, int alpha, Integer tint) {
        return drawCardEdge(canvas, name, slot, alpha, tint, false, null);
    }

    public RectF drawCardEdge(Canvas canvas, String name, RectF slot, int alpha,
                              Integer tint, boolean atEnd, RectF ink) {
        Drawable drawable = get(name);
        if (drawable == null || slot.isEmpty()) return slot;
        RectF viewport = cardEdge.align(drawable, slot, atEnd, ink);
        int save = canvas.save();
        try {
            canvas.clipRect(slot);
            drawDrawable(canvas, drawable, viewport, alpha, tint, PorterDuff.Mode.SRC_IN);
        } finally { canvas.restoreToCount(save); }
        return viewport;
    }

    private boolean drawFitted(Canvas canvas, Drawable value, RectF bounds, int alpha,
                               Integer tint, boolean fit, PorterDuff.Mode mode) {
        RectF target = new RectF(bounds);
        if (fit && value.getIntrinsicWidth() > 0 && value.getIntrinsicHeight() > 0) {
            float scale = Math.min(bounds.width() / value.getIntrinsicWidth(), bounds.height() / value.getIntrinsicHeight());
            float width = value.getIntrinsicWidth() * scale, height = value.getIntrinsicHeight() * scale;
            target.set(bounds.centerX() - width / 2, bounds.centerY() - height / 2,
                    bounds.centerX() + width / 2, bounds.centerY() + height / 2);
        }
        int save = canvas.save();
        try {
            canvas.clipRect(bounds);
            drawDrawable(canvas, value, target, alpha, tint, mode);
            return true;
        } finally { canvas.restoreToCount(save); }
    }

    private static void drawDrawable(Canvas canvas, Drawable value, RectF target, int alpha,
                                     Integer tint, PorterDuff.Mode mode) {
        try {
            value.setAlpha(Math.max(0, Math.min(255, alpha)));
            if (tint == null) value.clearColorFilter();
            else value.setColorFilter(tint, mode);
            value.setBounds(Math.round(target.left), Math.round(target.top), Math.round(target.right), Math.round(target.bottom));
            value.draw(canvas);
        } finally { value.clearColorFilter(); value.setAlpha(255); }
    }
    /** Composition of original vector layers; geometry comes from the original lane containers. */
    public void drawLanes(Canvas canvas, List<StockManeuverCardState.Lane> lanes, RectF bounds, int alpha) {
        drawLanes(canvas, lanes, bounds, alpha, null);
    }
    public void drawLanes(Canvas canvas, List<StockManeuverCardState.Lane> lanes, RectF bounds,
                          int alpha, Integer tint) {
        if (lanes.isEmpty() || bounds.isEmpty() || !availableLanes(lanes)) return;
        float width = 0, height = 0;
        for (StockManeuverCardState.Lane lane : lanes) {
            width += lane.width + lane.left + lane.right; height = Math.max(height, lane.height);
        }
        if (width <= 0 || height <= 0) return;
        float scale = Math.min(bounds.width() / width, bounds.height() / height);
        float x = bounds.centerX() - width * scale / 2;
        int all = canvas.saveLayerAlpha(bounds, Math.max(0, Math.min(255, alpha)));
        try {
            canvas.clipRect(bounds);
            for (StockManeuverCardState.Lane lane : lanes) {
                x += lane.left * scale;
                RectF box = new RectF(x, bounds.centerY() - lane.height * scale / 2,
                        x + lane.width * scale, bounds.centerY() + lane.height * scale / 2);
                int save = canvas.saveLayer(box, null);
                try {
                    for (String resource : lane.secondary) drawTinted(canvas, resource, box, 255, tint, false);
                    canvas.clipRect(box);
                    canvas.drawColor(0x66FFFFFF, PorterDuff.Mode.MULTIPLY);
                    if (!lane.highlighted.isEmpty()) drawTinted(canvas, lane.highlighted, box, 255, tint, false);
                    if (!lane.kind.isEmpty()) {
                        if (!lane.crop.isEmpty()) {
                            Paint erase = new Paint();
                            erase.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
                            int mask = canvas.saveLayer(box, erase);
                            draw(canvas, lane.crop, box, 255, null, false);
                            canvas.restoreToCount(mask);
                        }
                        // Stock inactive lane kind is white at 40% alpha (SRC_IN).
                        drawTinted(canvas, lane.kind, box, lane.highlighted.isEmpty() ? 102 : 255,
                                tint != null ? tint : lane.highlighted.isEmpty() ? 0xFFFFFFFF : null, false);
                    }
                } finally { canvas.restoreToCount(save); }
                x += (lane.width + lane.right) * scale;
            }
        } finally { canvas.restoreToCount(all); }
    }
}
