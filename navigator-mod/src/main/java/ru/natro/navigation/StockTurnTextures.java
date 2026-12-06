/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.graphics.Bitmap;
import java.lang.ref.WeakReference;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

/** The original turn texture is a candidate until it also matches this window's visible map. */
public final class StockTurnTextures {
    private static final String FACTORY = "com.yandex.navikit.ui.balloons.BalloonFactory";
    private static final String VIEWS = "ru.yandex.yandexnavi.ui.guidance.context.";
    private static final int MAX_TEXTURES = 8;
    private static final int MAX_PIXELS = 512 * 1024;
    private static final ArrayList<Capture> captures = new ArrayList<>();
    private static final ArrayList<Source> sources = new ArrayList<>();
    private static final ArrayList<Binding> bindings = new ArrayList<>();
    private static long sequence;

    static final class Texture {
        final Bitmap bitmap;
        final Object provider;
        final float anchorX, anchorY;
        final boolean combined;
        final long revision;
        // Identity of the native view, independent of its changing distance/texture.
        // A token does not keep the view, its Context or its window alive.
        final Object source;
        final String card;
        final CombinedLaneArtwork artwork;

        Texture(Bitmap bitmap, Object provider, float anchorX, float anchorY,
                boolean combined, long revision, CombinedLaneArtwork artwork, Object source, String card) {
            this.source = source;
            this.card = card;
            this.artwork = artwork;
            this.bitmap = bitmap;
            this.provider = provider;
            this.anchorX = anchorX;
            this.anchorY = anchorY;
            this.combined = combined;
            this.revision = revision;
        }
    }

    private static final class Capture {
        final WeakReference<Object> window;
        final WeakReference<Object> view;
        final Texture texture;

        Capture(WeakReference<Object> window, Object owner, Texture texture) {
            this.window = window;
            this.view = new WeakReference<>(owner);
            this.texture = texture;
        }
    }

    private static final class Source {
        final WeakReference<Object> window, view;
        WeakReference<Object> owner = new WeakReference<>(null);
        final boolean combined;
        final StockManeuverCommands.MapCard commands = new StockManeuverCommands.MapCard();

        Source(WeakReference<Object> window, Object view, boolean combined) {
            this.window = window;
            this.view = new WeakReference<>(view);
            this.combined = combined;
        }
        boolean alive() { return window.get() != null && view.get() != null && owner.get() != null; }
    }

    private static final class Binding {
        final Source source;
        final long epoch;
        final String identity;
        Texture proof;
        long proofAtMs;

        Binding(Source source, long epoch, String identity) {
            this.source = source;
            this.epoch = epoch;
            this.identity = identity;
        }
    }

    /** Called at the reviewed NaviGuidanceLayerFactory callsite, with its real window and factory. */
    public static Object wrapFactory(Object mapWindow, Object delegate) {
        if (mapWindow == null || delegate == null) return delegate;
        try {
            ClassLoader loader = delegate.getClass().getClassLoader();
            Class<?> type = Class.forName(FACTORY, false, loader);
            if (!type.isInstance(delegate)) return delegate;
            WeakReference<Object> sourceWindow = new WeakReference<>(mapWindow);
            return forward(type, delegate, (method, result, proxy, args) -> {
                boolean combined = method.getName().equals("createLaneAndManeuverBalloonView");
                if (!combined && !method.getName().equals("createManeuverBalloonView")) return result;
                String owner = VIEWS + (combined ? "LaneAndManeuverBalloonViewImpl" : "ManeuverBalloonViewImpl");
                if (result == null || !result.getClass().getName().equals(owner)) return result;
                return observeView(method.getReturnType(), result, sourceWindow, combined);
            });
        } catch (Throwable unavailable) {
            return delegate;
        }
    }

    private static Object observeView(Class<?> api, Object view, WeakReference<Object> window,
                                      boolean combined) throws ReflectiveOperationException {
        Method anchorMethod = api.getMethod("getAnchor");
        Class<?> point = anchorMethod.getReturnType();
        Method x = point.getMethod("getX"), y = point.getMethod("getY");
        Method image = api.getMethod("createTexture").getReturnType().getMethod("getImage");
        Source source = new Source(window, view, combined);
        StockManeuverCommands.MapCard card = source.commands;
        Object proxy = forward(api, view, (method, provider, owner, args) -> {
            if (args != null && card.observe(method.getName(), args, view)) StockManeuverCommands.changed();
            if (method.getName().equals("createTexture") && window.get() != null) {
                // The pinned createTexture() allocates a new ARGB bitmap, draws it once and returns
                // ImageProvider.fromBitmap. Read the matching normalized anchor after that layout.
                // A failed observation of a replacement must relinquish the previous texture.
                boolean recorded = false;
                try {
                    if (provider == null) return null;
                    Object anchor = anchorMethod.invoke(view);
                    float ax = ((Number) x.invoke(anchor)).floatValue();
                    float ay = ((Number) y.invoke(anchor)).floatValue();
                    Bitmap bitmap = (Bitmap) image.invoke(provider);
                    if (ax >= 0 && ax <= 1 && ay >= 0 && ay <= 1 && bitmap != null
                            && !bitmap.isRecycled() && bitmap.getWidth() > 0 && bitmap.getHeight() > 0
                            && (long) bitmap.getWidth() * bitmap.getHeight() <= MAX_PIXELS) {
                        record(window, owner, bitmap, provider, ax, ay, combined, view, source, card.freeze(view, combined));
                        recorded = true;
                    }
                } finally {
                    if (!recorded) remove(owner);
                }
            }
            return provider;
        });
        source.owner = new WeakReference<>(proxy);
        register(source);
        return proxy;
    }

    private static synchronized void register(Source source) {
        pruneSources();
        // Rewrapping the same original owner must not preserve a previous proxy's binding.
        for (Iterator<Source> it = sources.iterator(); it.hasNext();) {
            Source old = it.next();
            if (old.view.get() == source.view.get() && old.window.get() == source.window.get()) it.remove();
        }
        if (sources.size() == MAX_TEXTURES) sources.remove(0);
        sources.add(source);
        pruneSources();
    }

    private static void pruneSources() {
        for (Iterator<Source> it = sources.iterator(); it.hasNext();) if (!it.next().alive()) it.remove();
        for (Iterator<Binding> it = bindings.iterator(); it.hasNext();)
            if (!sources.contains(it.next().source)) it.remove();
    }

    /** A pixel match establishes the native owner/turn association, not a recurring data gate.
     * The native API has no route identity: an unbound/replaced view can never be selected merely
     * because its distance looks plausible. Once bound, all commands from that same owner are
     * read together until route/turn/window/owner changes. No destination viewport participates. */
    static synchronized String currentCard(Object window, long epoch, boolean active, String identity,
                                           PrimaryTurnSample verified, long nowMs) {
        pruneSources();
        for (Iterator<Binding> it = bindings.iterator(); it.hasNext();) {
            Binding value = it.next();
            if (value.source.window.get() != window) continue;
            if (!active || identity == null || identity.isEmpty() || value.epoch != epoch
                    || !value.identity.equals(identity)) it.remove();
        }
        if (window == null || !active || identity == null || identity.isEmpty()) return "";
        if (verified != null && verified.routeEpoch == epoch && identity.equals(verified.maneuverIdentity())
                && verified.sampledAt > 0 && nowMs >= verified.sampledAt
                && nowMs - verified.sampledAt < PrimaryTurnSample.FRESH_MS
                && verified.texture.source instanceof Source && !verified.texture.card.isEmpty()) {
            Source candidate = (Source) verified.texture.source;
            if (sources.contains(candidate) && candidate.window.get() == window) {
                Binding current = null;
                for (Binding value : bindings) if (value.source == candidate) { current = value; break; }
                if (current == null) {
                    current = new Binding(candidate, epoch, identity);
                    bindings.add(current);
                }
                if (verified.sampledAt >= current.proofAtMs) {
                    current.proof = verified.texture;
                    current.proofAtMs = verified.sampledAt;
                }
            }
        }
        // Standalone and combined native views may overlap during a handoff. A newer pixel
        // observation of the older view does not make its old distance a newer command.
        String selected = "";
        for (Binding current : bindings) {
            if (current.source.window.get() != window || current.epoch != epoch || !current.identity.equals(identity)) continue;
            String candidate = boundCard(current, nowMs);
            if (!candidate.isEmpty()) selected = selected.isEmpty() ? candidate
                    : StockManeuverCommands.freshest(selected, candidate);
        }
        return selected;
    }

    private static String boundCard(Binding current, long nowMs) {
        Source source = current.source;
        synchronized (source.commands) {
            String payload = source.commands.freeze(source.view.get(), source.combined);
            if (payload.isEmpty()) return "";
            // A different main arrow may mean that native code recycled the view for another
            // turn before route progress caught up. Text/lanes/signs may change on this turn;
            // a changed maneuver image needs another exact source association.
            if (current.proof == null || !StockManeuverCommands.sameManeuverImage(payload, current.proof.card)) return "";
            long updatedAtMs = source.commands.distanceUpdatedAtMs();
            long age = nowMs - updatedAtMs;
            boolean commandFresh = updatedAtMs >= 0 && age >= 0 && age <= StockManeuverCommands.COMMAND_FRESH_MS;
            // A stationary distance may not cause another setter. A fresh match of this exact
            // unchanged payload still proves what Navigator displays, without changing its age.
            boolean displayed = current.proof != null && nowMs >= current.proofAtMs
                    && nowMs - current.proofAtMs <= StockManeuverCommands.COMMAND_FRESH_MS
                    && payload.equals(current.proof.card);
            if (!commandFresh && !displayed) return "";
            return StockManeuverCommands.mapCard(payload, source.commands.revision(), current.epoch, current.identity,
                    updatedAtMs, nowMs, source.commands.distanceRevision());
        }
    }

    private interface Observation {
        Object after(Method method, Object original, Object proxy, Object[] args) throws ReflectiveOperationException;
    }

    private static Object forward(Class<?> api, Object original, Observation observation) {
        InvocationHandler handler = (proxy, method, args) -> {
            if (method.getDeclaringClass() == Object.class) {
                if (method.getName().equals("equals")) return proxy == args[0];
                if (method.getName().equals("hashCode")) return System.identityHashCode(proxy);
                return original.toString();
            }
            Object result;
            try {
                result = method.invoke(original, args);
            } catch (InvocationTargetException failure) {
                throw failure.getCause();
            }
            try {
                return observation.after(method, result, proxy, args);
            } catch (Throwable unavailable) {
                // A failed observation has no effect on Navigator's original render.
                return result;
            }
        };
        return Proxy.newProxyInstance(api.getClassLoader(), new Class<?>[]{api}, handler);
    }

    private static synchronized void record(WeakReference<Object> window, Object owner, Bitmap bitmap,
                                            Object provider, float ax, float ay, boolean combined, Object view, Object source, String card) {
        for (Capture capture : captures) {
            Texture old = capture.texture;
            if (capture.view.get() == owner && capture.window.get() == window.get()
                    && old.anchorX == ax && old.anchorY == ay && old.combined == combined
                    && old.card.equals(card) && !old.bitmap.isRecycled() && old.bitmap.sameAs(bitmap)) return;
        }
        CombinedLaneArtwork artwork = CombinedLaneArtwork.capture(view, bitmap);
        remove(owner);
        if (captures.size() == MAX_TEXTURES) captures.remove(0);
        captures.add(new Capture(window, owner, new Texture(bitmap, provider, ax, ay, combined, ++sequence, artwork, source, card)));
    }

    private static synchronized void remove(Object owner) {
        Iterator<Capture> it = captures.iterator();
        while (it.hasNext()) {
            Capture c = it.next();
            Object v = c.view.get();
            if (v == null || v == owner || c.window.get() == null) it.remove();
        }
    }

    static synchronized List<Texture> forWindow(Object primaryMapWindow) {
        remove(null);
        if (primaryMapWindow == null) return Collections.emptyList();
        ArrayList<Texture> result = new ArrayList<>();
        for (Capture c : captures) {
            if (c.window.get() == primaryMapWindow && !c.texture.bitmap.isRecycled()) result.add(c.texture);
        }
        return Collections.unmodifiableList(result);
    }

    static synchronized void clearWindow(Object primaryMapWindow) {
        for (Iterator<Capture> it = captures.iterator(); it.hasNext();) {
            Capture c = it.next();
            if (c.window.get() == null || c.window.get() == primaryMapWindow || c.view.get() == null) it.remove();
        }
        for (Iterator<Source> it = sources.iterator(); it.hasNext();) {
            Source source = it.next();
            if (!source.alive() || source.window.get() == primaryMapWindow) it.remove();
        }
        pruneSources();
    }

    private StockTurnTextures() {}
}
