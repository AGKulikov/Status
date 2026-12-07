/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.graphics.Bitmap;
import android.os.SystemClock;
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
    private static final int MAX_PRECEDING_TEXTURES = 2;
    private static final long PRECEDING_TEXTURE_MS = 900;
    private static final ArrayList<Capture> captures = new ArrayList<>();
    private static final ArrayList<Source> sources = new ArrayList<>();
    private static final ArrayList<Binding> bindings = new ArrayList<>();
    private static long sequence;
    private static long diagnosticAtMs = Long.MIN_VALUE;
    private static String selectionReason = "INACTIVE";
    private static int sourceCount, bindingCount, availableCount, rejectedMask;
    private static long structuralCallbacks, structuralChanges, distanceCallbacks;

    static final class Texture {
        final Bitmap bitmap;
        final Object provider;
        final float anchorX, anchorY;
        final boolean combined;
        final long revision;
        final long associationRevision;
        // Identity of the native view, independent of its changing distance/texture.
        // A token does not keep the view, its Context or its window alive.
        final Object source;
        final String card;
        final CombinedLaneArtwork artwork;

        Texture(Bitmap bitmap, Object provider, float anchorX, float anchorY,
                boolean combined, long revision, CombinedLaneArtwork artwork, Object source, String card,
                long associationRevision) {
            this.associationRevision = associationRevision;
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
        final ArrayList<PrecedingTexture> preceding = new ArrayList<>();

        Capture(WeakReference<Object> window, Object owner, Texture texture) {
            this.window = window;
            this.view = new WeakReference<>(owner);
            this.texture = texture;
        }
    }

    private static final class PrecedingTexture {
        final Texture texture;
        final long retiredAtMs;
        PrecedingTexture(Texture texture, long retiredAtMs) {
            this.texture = texture;
            this.retiredAtMs = retiredAtMs;
        }
    }

    private static final class Source {
        final WeakReference<Object> window, view;
        WeakReference<Object> owner = new WeakReference<>(null);
        final boolean combined;
        final StockManeuverCommands.MapCard commands = new StockManeuverCommands.MapCard();
        long structuralCallbacks, structuralChanges, distanceCallbacks, observedAssociationRevision;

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
            if (args != null && card.observe(method.getName(), args, view)) {
                // Native views can be reused for the next turn with an identical arrow.
                // Resource equality is not identity: changed arrow/road/lanes/signs
                // require a new association. Redundant setters and distance stay live.
                observedCommand(source, owner, method.getName());
                StockManeuverCommands.changed();
            }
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
                        record(window, owner, bitmap, provider, ax, ay, combined, view, source,
                                card.snapshot(view, combined));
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

    private static synchronized void observedCommand(Source source, Object owner, String method) {
        if (method.equals("setDistance")) source.distanceCallbacks++;
        if (!method.equals("setDistance") && !method.equals("setScreenSaverModeEnabled")) {
            source.structuralCallbacks++;
        }
        long associationRevision = source.commands.associationRevision(source.combined);
        if (source.observedAssociationRevision != associationRevision) {
            source.observedAssociationRevision = associationRevision;
            source.structuralChanges++;
            remove(owner);
        }
    }

    private static synchronized void register(Source source) {
        pruneSources();
        // Rewrapping the same original owner must not preserve a previous proxy's binding.
        for (Iterator<Source> it = sources.iterator(); it.hasNext();) {
            Source old = it.next();
            if (old.view.get() == source.view.get() && old.window.get() == source.window.get()) {
                remove(old.owner.get());
                it.remove();
            }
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
     * read together until route/turn/window/owner or structural command generation changes.
     * No destination viewport participates. */
    static synchronized String currentCard(Object window, long epoch, boolean active, String identity,
                                           PrimaryTurnSample verified, long nowMs) {
        pruneSources();
        sourceCount = bindingCount = availableCount = rejectedMask = 0;
        structuralCallbacks = structuralChanges = distanceCallbacks = 0;
        selectionReason = "INACTIVE";
        for (Iterator<Binding> it = bindings.iterator(); it.hasNext();) {
            Binding value = it.next();
            if (value.source.window.get() != window) continue;
            if (!active || identity == null || identity.isEmpty() || value.epoch != epoch
                    || !value.identity.equals(identity)) it.remove();
        }
        if (window == null || !active || identity == null || identity.isEmpty()) return "";
        for (Source source : sources) if (source.window.get() == window) {
            sourceCount++;
            structuralCallbacks += source.structuralCallbacks;
            structuralChanges += source.structuralChanges;
            distanceCallbacks += source.distanceCallbacks;
        }
        if (verified != null && verified.routeEpoch == epoch && identity.equals(verified.maneuverIdentity())
                && verified.sampledAt > 0 && nowMs >= verified.sampledAt
                && nowMs - verified.sampledAt < PrimaryTurnSample.FRESH_MS
                && verified.texture.source instanceof Source && !verified.texture.card.isEmpty()) {
            Source candidate = (Source) verified.texture.source;
            boolean currentGeneration = candidate.commands.associationRevision(candidate.combined)
                    == verified.texture.associationRevision;
            if (!currentGeneration) rejectedMask |= 8;
            if (sources.contains(candidate) && candidate.window.get() == window && currentGeneration) {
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
            bindingCount++;
            String candidate = boundCard(current, nowMs);
            if (!candidate.isEmpty()) {
                availableCount++;
                selected = selected.isEmpty() ? candidate : StockManeuverCommands.freshest(selected, candidate);
            }
        }
        selectionReason = !selected.isEmpty() ? "READY" : sourceCount == 0 ? "NO_NATIVE_SOURCE"
                : bindingCount == 0 ? "AWAITING_FIRST_PROOF" : "SOURCE_COMMAND_UNAVAILABLE";
        return selected;
    }

    /** Bounded reason/counters only; no route identity, native text, or pixels. */
    static synchronized String diagnostic(long nowMs) {
        if (diagnosticAtMs != Long.MIN_VALUE && nowMs >= diagnosticAtMs && nowMs - diagnosticAtMs < 2000) return "";
        diagnosticAtMs = nowMs;
        return "stock-map-command reason=" + selectionReason + "; sources=" + sourceCount
                + "; bindings=" + bindingCount + "; available=" + availableCount
                + "; invalid_payload=" + ((rejectedMask & 1) != 0)
                + "; changed_image=" + ((rejectedMask & 2) != 0)
                + "; stale_command=" + ((rejectedMask & 4) != 0)
                + "; structural_reset=" + ((rejectedMask & 8) != 0)
                + "; structural_callbacks=" + structuralCallbacks + "; structural_changes=" + structuralChanges
                + "; distance_callbacks=" + distanceCallbacks;
    }

    private static String boundCard(Binding current, long nowMs) {
        Source source = current.source;
        synchronized (source.commands) {
            String payload = source.commands.freeze(source.view.get(), source.combined);
            if (payload.isEmpty()) { rejectedMask |= 1; return ""; }
            if (current.proof != null && current.proof.associationRevision
                    != source.commands.associationRevision(source.combined)) {
                rejectedMask |= 8;
                return "";
            }
            // The generation above covers changed arrow/road/lanes/signs. Keep the image
            // check as a separate payload guard; equality alone is never turn identity.
            if (current.proof == null || !StockManeuverCommands.sameManeuverImage(payload, current.proof.card)) {
                rejectedMask |= 2;
                return "";
            }
            long updatedAtMs = source.commands.distanceUpdatedAtMs();
            long age = nowMs - updatedAtMs;
            boolean commandFresh = updatedAtMs >= 0 && age >= 0 && age <= StockManeuverCommands.COMMAND_FRESH_MS;
            // A stationary distance may not cause another setter. A fresh match of this exact
            // unchanged payload still proves what Navigator displays, without changing its age.
            boolean displayed = current.proof != null && nowMs >= current.proofAtMs
                    && nowMs - current.proofAtMs <= StockManeuverCommands.COMMAND_FRESH_MS
                    && payload.equals(current.proof.card);
            if (!commandFresh && !displayed) { rejectedMask |= 4; return ""; }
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
                                            Object provider, float ax, float ay, boolean combined, Object view,
                                            Source source, StockManeuverCommands.MapCard.Frozen frame) {
        if (source.commands.associationRevision(combined) != frame.associationRevision) return;
        String card = frame.payload;
        Capture previous = null;
        for (Capture capture : captures) {
            Texture old = capture.texture;
            if (capture.view.get() == owner && capture.window.get() == window.get()) previous = capture;
            if (capture.view.get() == owner && capture.window.get() == window.get()
                    && old.anchorX == ax && old.anchorY == ay && old.combined == combined
                    && old.associationRevision == frame.associationRevision
                    && old.card.equals(card) && !old.bitmap.isRecycled() && old.bitmap.sameAs(bitmap)) return;
        }
        CombinedLaneArtwork artwork = CombinedLaneArtwork.capture(view, bitmap);
        remove(owner);
        if (captures.size() == MAX_TEXTURES) captures.remove(0);
        Capture next = new Capture(window, owner,
                new Texture(bitmap, provider, ax, ay, combined, ++sequence, artwork, source, card,
                        frame.associationRevision));
        long now = SystemClock.elapsedRealtime();
        // createTexture can run before its preceding bitmap reaches the GPU, including
        // before the very first successful observation. Keep bounded candidates, never
        // a proof: only a new exact map-pixel match may associate them with a turn.
        if (previous != null && previous.texture.source == source
                && previous.texture.associationRevision == frame.associationRevision) {
            next.preceding.add(new PrecedingTexture(previous.texture, now));
            for (PrecedingTexture older : previous.preceding) {
                if (next.preceding.size() == MAX_PRECEDING_TEXTURES) break;
                if (recent(older, now)) next.preceding.add(older);
            }
        }
        captures.add(next);
        prunePreceding(now);
    }

    private static boolean recent(PrecedingTexture candidate, long now) {
        return !candidate.texture.bitmap.isRecycled() && now >= candidate.retiredAtMs
                && now - candidate.retiredAtMs <= PRECEDING_TEXTURE_MS;
    }

    private static void prunePreceding(long now) {
        long pixels = 0;
        for (Capture capture : captures) {
            for (Iterator<PrecedingTexture> it = capture.preceding.iterator(); it.hasNext();) {
                PrecedingTexture candidate = it.next();
                if (!recent(candidate, now)) it.remove();
                else pixels += (long) candidate.texture.bitmap.getWidth() * candidate.texture.bitmap.getHeight();
            }
        }
        // Additional historical references consume at most 512 KiPixels across all
        // windows/owners, independent of the eight current native capture slots.
        while (pixels > MAX_PIXELS) {
            Capture oldestOwner = null;
            PrecedingTexture oldest = null;
            for (Capture capture : captures) for (PrecedingTexture candidate : capture.preceding) {
                if (oldest == null || candidate.retiredAtMs < oldest.retiredAtMs) {
                    oldest = candidate;
                    oldestOwner = capture;
                }
            }
            if (oldest == null) break;
            pixels -= (long) oldest.texture.bitmap.getWidth() * oldest.texture.bitmap.getHeight();
            oldestOwner.preceding.remove(oldest);
        }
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
        prunePreceding(SystemClock.elapsedRealtime());
        if (primaryMapWindow == null) return Collections.emptyList();
        ArrayList<Texture> result = new ArrayList<>();
        for (Capture c : captures) {
            if (c.window.get() == primaryMapWindow && !c.texture.bitmap.isRecycled()) result.add(c.texture);
        }
        return Collections.unmodifiableList(result);
    }

    /** Previous revisions of still-current sources, for fresh pixel matching only. */
    static synchronized List<Texture> recentForWindow(Object primaryMapWindow, long nowMs) {
        remove(null);
        prunePreceding(nowMs);
        if (primaryMapWindow == null) return Collections.emptyList();
        ArrayList<Texture> result = new ArrayList<>();
        for (Capture capture : captures) {
            if (capture.window.get() != primaryMapWindow || capture.texture.bitmap.isRecycled()) continue;
            for (PrecedingTexture previous : capture.preceding) result.add(previous.texture);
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
