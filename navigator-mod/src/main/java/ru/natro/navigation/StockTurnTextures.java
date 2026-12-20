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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/** Tracks native commands and original artwork independently for each turn view. */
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
    private static long directEpoch = -1, directMutation;
    private static Source directSource;
    private static long diagnosticAtMs = Long.MIN_VALUE;
    private static String selectionReason = "INACTIVE";
    private static int sourceCount, bindingCount, availableCount, rejectedMask;
    private static long structuralCallbacks, structuralChanges, distanceCallbacks;
    private static long sourceSequence;
    private static long capacityRefusals, unrecognizedViews, factoryObservationFailures;
    private static String proofAdmission = "no_proof", proofKind = "none", proofAccent = "unknown", proofAction = "none";
    private static boolean proofIdentityMatches;
    private static int proofWidth, proofHeight, proofPayloadMask;
    private static long diagnosticProofAge = -1;
    // Covers original native setters too: they run before our synchronized command copy.
    private static final AtomicLong nativeMutationEpoch = new AtomicLong();
    private static WeakReference<Object> diagnosticWindow = new WeakReference<>(null);

    static final class Texture {
        final Bitmap bitmap;
        final Object provider;
        final float anchorX, anchorY;
        final boolean combined;
        final long revision;
        final long associationRevision;
        final long nonRoadAssociationRevision;
        final String associationKey;
        final int payloadFailureMask;
        final String accent;
        // Native command provenance frozen with the texture, never its later pixel-read time.
        final long commandUpdatedAtMs, commandRevision, contentRevision;
        // Identity of the native view, independent of its changing distance/texture.
        // A token does not keep the view, its Context or its window alive.
        final Object source;
        final String card;
        final CombinedLaneArtwork artwork;

        Texture(Bitmap bitmap, Object provider, float anchorX, float anchorY,
                boolean combined, long revision, CombinedLaneArtwork artwork, Object source, String card,
                long associationRevision, String associationKey,
                long commandUpdatedAtMs, long commandRevision, long contentRevision) {
            this(bitmap, provider, anchorX, anchorY, combined, revision, artwork, source, card,
                    associationRevision, associationKey, commandUpdatedAtMs, commandRevision, contentRevision, -1, -1, "unknown");
        }

        Texture(Bitmap bitmap, Object provider, float anchorX, float anchorY,
                boolean combined, long revision, CombinedLaneArtwork artwork, Object source, String card,
                long associationRevision, String associationKey,
                long commandUpdatedAtMs, long commandRevision, long contentRevision,
                long nonRoadAssociationRevision, int payloadFailureMask, String accent) {
            this.payloadFailureMask = payloadFailureMask;
            this.accent = accent;
            this.associationRevision = associationRevision;
            this.nonRoadAssociationRevision = nonRoadAssociationRevision;
            this.associationKey = associationKey;
            this.commandUpdatedAtMs = commandUpdatedAtMs;
            this.commandRevision = commandRevision;
            this.contentRevision = contentRevision;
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
        Texture acquisition;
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
        final long token = nextSourceToken();
        final ArrayList<PrecedingTexture> reacquisition = new ArrayList<>();
        long structuralCallbacks, structuralChanges, observedAssociationRevision;
        long routeBoundary, distanceGeneration, artworkGeneration, directDistanceRevision = -1;
        String assignedIdentity = "";
        int changedFields;
        boolean selected;
        String accent = "unknown";
        long accentCallbacks;
        int textureWidth, textureHeight, payloadFailureMask = -1;
        final AtomicInteger mutationsInFlight = new AtomicInteger();
        final AtomicLong nativeGeneration = new AtomicLong();

        Source(WeakReference<Object> window, Object view, boolean combined) {
            this.window = window;
            this.view = new WeakReference<>(view);
            this.combined = combined;
        }
        boolean alive() { return window.get() != null && view.get() != null && owner.get() != null; }
        boolean uninterrupted(long generation) {
            return mutationsInFlight.get() == 1 && nativeGeneration.get() == generation;
        }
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

    private static synchronized long nextSourceToken() { return ++sourceSequence; }

    /** Called at the reviewed NaviGuidanceLayerFactory callsite, with its real window and factory. */
    public static Object wrapFactory(Object mapWindow, Object delegate) {
        return observeFactory(mapWindow, delegate, false);
    }

    /** Historical acquisition replays only. The patched 30.3.0 entry point always uses commands. */
    static Object replayLegacyFactory(Object mapWindow, Object delegate) {
        return observeFactory(mapWindow, delegate, true);
    }

    private static Object observeFactory(Object mapWindow, Object delegate, boolean legacyArtwork) {
        if (mapWindow == null || delegate == null) return delegate;
        try {
            ClassLoader loader = delegate.getClass().getClassLoader();
            Class<?> type = Class.forName(FACTORY, false, loader);
            if (!type.isInstance(delegate)) return delegate;
            WeakReference<Object> sourceWindow = new WeakReference<>(mapWindow);
            return forward(type, delegate, (method, result, proxy, args, generation) -> {
                boolean combined = method.getName().equals("createLaneAndManeuverBalloonView");
                if (!combined && !method.getName().equals("createManeuverBalloonView")) return result;
                String owner = VIEWS + (combined ? "LaneAndManeuverBalloonViewImpl" : "ManeuverBalloonViewImpl");
                if (result == null || !result.getClass().getName().equals(owner)) {
                    synchronized (StockTurnTextures.class) { if (unrecognizedViews < Long.MAX_VALUE) unrecognizedViews++; }
                    return result;
                }
                try { return observeView(method.getReturnType(), result, sourceWindow, combined, legacyArtwork); }
                catch (Throwable unavailable) {
                    synchronized (StockTurnTextures.class) { if (factoryObservationFailures < Long.MAX_VALUE) factoryObservationFailures++; }
                    return result;
                }
            });
        } catch (Throwable unavailable) {
            synchronized (StockTurnTextures.class) { if (factoryObservationFailures < Long.MAX_VALUE) factoryObservationFailures++; }
            return delegate;
        }
    }

    private static Object observeView(Class<?> api, Object view, WeakReference<Object> window,
                                      boolean combined, boolean legacyArtwork) throws ReflectiveOperationException {
        Source source = new Source(window, view, combined);
        StockManeuverCommands.MapCard card = source.commands;
        Object proxy = forward(api, view, source, (method, provider, owner, args, generation) -> {
            if (method.getName().equals("setAccent")) observedAccent(source, args);
            if (args != null && card.observe(method.getName(), args, view)) {
                // Native views can be reused for the next turn with an identical arrow.
                // Resource equality is not identity: changed arrow/road/lanes/signs
                // require a new association. Redundant setters and distance stay live.
                observedCommand(source, owner, method.getName(), generation);
                StockManeuverCommands.changed();
            }
            if (legacyArtwork && method.getName().equals("createTexture") && window.get() != null) {
                // The pinned createTexture() allocates a new ARGB bitmap, draws it once and returns
                // ImageProvider.fromBitmap. A placement setter dirties the layout read by getAnchor.
                // Consume only one uninterrupted draw, anchor and command snapshot of this owner.
                if (!source.uninterrupted(generation)) return provider;
                // A failed observation of a replacement must relinquish the previous texture.
                boolean recorded = false;
                try {
                    if (provider == null) return null;
                    Method anchorMethod = api.getMethod("getAnchor");
                    Class<?> point = anchorMethod.getReturnType();
                    Method x = point.getMethod("getX"), y = point.getMethod("getY");
                    Method image = api.getMethod("createTexture").getReturnType().getMethod("getImage");
                    Object anchor = anchorMethod.invoke(view);
                    float ax = ((Number) x.invoke(anchor)).floatValue();
                    float ay = ((Number) y.invoke(anchor)).floatValue();
                    Bitmap bitmap = (Bitmap) image.invoke(provider);
                    if (ax >= 0 && ax <= 1 && ay >= 0 && ay <= 1 && bitmap != null
                            && !bitmap.isRecycled() && bitmap.getWidth() > 0 && bitmap.getHeight() > 0
                            && (long) bitmap.getWidth() * bitmap.getHeight() <= MAX_PIXELS) {
                        record(window, owner, bitmap, provider, ax, ay, combined, view, source, generation,
                                card.snapshot(view, combined));
                        recorded = true;
                    }
                } finally {
                    if (!recorded) synchronized (StockTurnTextures.class) {
                        if (source.uninterrupted(generation)) discard(owner);
                    }
                }
            }
            return provider;
        });
        source.owner = new WeakReference<>(proxy);
        register(source);
        return proxy;
    }

    private static synchronized void observedAccent(Source source, Object[] args) {
        if (!sources.contains(source)) return;
        String value = args != null && args.length > 0 && args[0] instanceof Enum<?>
                ? ((Enum<?>) args[0]).name() : "unknown";
        source.accent = value.equals("PRIMARY") || value.equals("SECONDARY") ? value.toLowerCase(java.util.Locale.ROOT)
                : value.equals("unknown") ? "unknown" : "other";
        if (source.accentCallbacks < Long.MAX_VALUE) source.accentCallbacks++;
    }

    private static synchronized void observedCommand(Source source, Object owner, String method, long generation) {
        if (method.equals("setDistance")) source.distanceGeneration = generation;
        if (!sources.contains(source)) return;
        if (!method.equals("setDistance") && !method.equals("setScreenSaverModeEnabled")) {
            source.structuralCallbacks++;
        }
        long associationRevision = source.commands.associationRevision(source.combined);
        if (source.observedAssociationRevision != associationRevision) {
            source.observedAssociationRevision = associationRevision;
            source.structuralChanges++;
            source.changedFields |= source.commands.takeStructuralFields();
            retainForReacquisition(source, owner);
            remove(owner);
            prunePreceding(SystemClock.elapsedRealtime());
        }
    }

    /** Keep raw candidates, never the revoked proof. A restored exact structure still
     * needs a new unique match against the current route's pixels before it can bind. */
    private static void retainForReacquisition(Source source, Object owner) {
        long now = SystemClock.elapsedRealtime();
        for (Capture capture : captures) if (capture.view.get() == owner) {
            source.reacquisition.add(0, new PrecedingTexture(capture.texture, now));
            for (PrecedingTexture previous : capture.preceding) {
                if (source.reacquisition.size() >= MAX_PRECEDING_TEXTURES) break;
                if (recent(previous, now)) source.reacquisition.add(previous);
            }
            break;
        }
        String key = source.commands.associationKey();
        // A pooled view can finish a different turn before returning to this one.
        // Within the same strict budget, prefer exact current-content candidates;
        // no candidate from the other structure can be used as proof of this turn.
        Collections.sort(source.reacquisition, (a, b) -> {
            boolean am = key.equals(a.texture.associationKey), bm = key.equals(b.texture.associationKey);
            if (am != bm) return am ? -1 : 1;
            return Long.compare(b.retiredAtMs, a.retiredAtMs);
        });
        while (source.reacquisition.size() > MAX_PRECEDING_TEXTURES)
            source.reacquisition.remove(source.reacquisition.size() - 1);
    }

    private static synchronized void register(Source source) {
        pruneSources();
        // Rewrapping the same original owner must not preserve a previous proxy's binding.
        for (Iterator<Source> it = sources.iterator(); it.hasNext();) {
            Source old = it.next();
            if (old.view.get() == source.view.get() && old.window.get() == source.window.get()) {
                discard(old.owner.get());
                it.remove();
            }
        }
        if (sources.size() == MAX_TEXTURES) {
            Source retired = null;
            // A later unrelated native view must not evict the live command owner
            // merely because that owner was registered first.
            for (Source candidate : sources) {
                boolean bound = candidate == directSource;
                for (Binding binding : bindings) if (binding.source == candidate) { bound = true; break; }
                if (!bound) { retired = candidate; break; }
            }
            if (retired == null) for (Source candidate : sources)
                if (!candidate.selected) { retired = candidate; break; }
            // Production has one primary source window and therefore at most one
            // selected owner. Preserve the bound even for an unsupported all-window
            // saturation; the original native factory/view still works unchanged.
            if (retired == null) {
                if (capacityRefusals < Long.MAX_VALUE) capacityRefusals++;
                return;
            }
            discard(retired.owner.get());
            sources.remove(retired);
        }
        sources.add(source);
        pruneSources();
    }

    private static void pruneSources() {
        for (Iterator<Source> it = sources.iterator(); it.hasNext();) if (!it.next().alive()) it.remove();
        for (Iterator<Binding> it = bindings.iterator(); it.hasNext();)
            if (!sources.contains(it.next().source)) it.remove();
    }

    /** Forget all earlier route distances, including ones set at the same clock tick. */
    static synchronized void resetDirect(long epoch) {
        directEpoch = epoch;
        directSource = null;
        for (Source source : sources) {
            source.routeBoundary = source.nativeGeneration.get();
            source.assignedIdentity = "";
            source.directDistanceRevision = -1;
        }
    }

    /** Read actual callbacks, even before the native renderer requests a texture. */
    static synchronized String directCard(Object window, long epoch, String identity,
                                          int meters, int nextMeters, String road, long nowMs) {
        return directCard(window, epoch, identity, meters, nextMeters, -1, road, nowMs);
    }

    static synchronized String directCard(Object window, long epoch, String identity,
                                          int meters, int nextMeters, int otherMeters, String road, long nowMs) {
        directSource = null;
        pruneSources();
        sourceCount = bindingCount = availableCount = rejectedMask = 0;
        structuralCallbacks = structuralChanges = distanceCallbacks = 0;
        diagnosticWindow = new WeakReference<>(window);
        selectionReason = "DIRECT_INACTIVE";
        proofAdmission = "direct_command";
        proofKind = "none";
        proofAccent = "unknown";
        proofAction = "none";
        proofIdentityMatches = false;
        diagnosticProofAge = -1;
        proofWidth = proofHeight = 0;
        proofPayloadMask = -1;
        if (window == null || epoch != directEpoch || epoch < 0 || meters < 0
                || identity == null || !identity.startsWith("maneuver:" + epoch + ':')) return "";

        long mutation = nativeMutationEpoch.get();
        ArrayList<DirectCandidate> matching = new ArrayList<>();
        boolean conflict = false;
        for (Source source : sources) {
            if (source.window.get() != window) continue;
            source.selected = false;
            sourceCount++;
            structuralCallbacks += source.structuralCallbacks;
            structuralChanges += source.structuralChanges;
            distanceCallbacks += source.commands.distanceCallbacks();
            if (source.mutationsInFlight.get() != 0) {
                selectionReason = "DIRECT_UPDATING";
                return "";
            }
            DirectCandidate card = directCandidate(source, identity, meters, nextMeters, otherMeters, road, nowMs);
            if (card == null) continue;
            if (!matching.isEmpty() && !matching.get(0).payload.equals(card.payload)) conflict = true;
            matching.add(card);
        }
        // A setter of any competing owner invalidates the entire selection.
        if (mutation != nativeMutationEpoch.get()) {
            selectionReason = "DIRECT_UPDATING";
            return "";
        }
        availableCount = matching.size();
        if (matching.isEmpty() || conflict) {
            selectionReason = conflict ? "DIRECT_AMBIGUOUS" : "DIRECT_NO_MATCH";
            return "";
        }
        // Identical complete commands can feed one immutable main card. Equal content
        // does not identify a unique source for an additional sign on the map.
        DirectCandidate oldest = matching.get(0);
        long signsRevision = oldest.signsRevision;
        for (DirectCandidate card : matching) {
            signsRevision = Math.min(signsRevision, card.signsRevision);
            card.source.assignedIdentity = identity;
            card.source.directDistanceRevision = card.distanceRevision;
            if (card.updated < oldest.updated || card.updated == oldest.updated
                    && card.distanceRevision < oldest.distanceRevision) oldest = card;
        }
        if (matching.size() == 1) {
            directSource = oldest.source;
            directSource.selected = true;
            directMutation = mutation;
            bindingCount = 1;
            proofKind = directSource.combined ? "combined" : "standalone";
            proofAccent = directSource.accent;
        }
        proofIdentityMatches = true;
        diagnosticProofAge = nowMs - oldest.updated;
        selectionReason = directSource == null ? "DIRECT_EQUIVALENT" : "DIRECT_READY";
        return StockManeuverCommands.mapCard(oldest.payload, oldest.revision, epoch, identity,
                oldest.updated, nowMs, oldest.distanceRevision, signsRevision);
    }

    private static final class DirectCandidate {
        final Source source;
        final String payload;
        final long revision, distanceRevision, signsRevision, updated;

        DirectCandidate(Source source, String payload) {
            this.source = source;
            this.payload = payload;
            revision = source.commands.revision();
            distanceRevision = source.commands.distanceRevision();
            signsRevision = source.commands.signsRevision();
            updated = source.commands.distanceUpdatedAtMs();
        }
    }

    private static DirectCandidate directCandidate(Source source, String identity, int meters,
            int nextMeters, int otherMeters, String road, long nowMs) {
        StockManeuverCommands.MapCard commands = source.commands;
        synchronized (commands) {
            long updated = commands.distanceUpdatedAtMs();
            if (source.distanceGeneration <= source.routeBoundary || updated < 0 || nowMs < updated
                    || nowMs - updated > StockManeuverCommands.COMMAND_FRESH_MS) {
                rejectedMask |= 4;
                return null;
            }
            if (source.directDistanceRevision == commands.distanceRevision()
                    && !identity.equals(source.assignedIdentity)) return null;
            String payload = commands.directPayload(source.combined);
            if (payload.isEmpty()) {
                rejectedMask |= 1;
                return null;
            }
            try {
                org.json.JSONObject main = new org.json.JSONObject(payload).getJSONObject("main");
                String distance = main.optString("distance", "");
                String unit = main.optString("unit", "");
                if (!TurnCommandDistance.matches(distance, unit, meters, nextMeters)) return null;
                if (otherMeters >= 0 && !TurnCommandDistance.matches(distance, unit, meters, otherMeters)) return null;
                String supplied = main.optString("nextRoad", "").trim();
                if (road != null && !road.trim().isEmpty() && !supplied.isEmpty()
                        && !road.trim().equalsIgnoreCase(supplied)) return null;
            } catch (Exception malformed) {
                rejectedMask |= 1;
                return null;
            }
            return new DirectCandidate(source, payload);
        }
    }

    /** Use the matched command's original artwork only while its full content is current. */
    static synchronized PrimaryTurnSample directSample(Object window, long epoch,
            NavigatorStatePublisher.RouteTurnFrame turn, long nowMs) {
        Source source = directSource;
        if (source == null || epoch != directEpoch || turn == null || window == null
                || source.window.get() != window || !source.alive() || !sources.contains(source)
                || source.artworkGeneration <= source.routeBoundary
                || source.mutationsInFlight.get() != 0 || nativeMutationEpoch.get() != directMutation) return null;
        synchronized (source.commands) {
            long updated = source.commands.distanceUpdatedAtMs();
            if (updated < 0 || nowMs < updated || nowMs - updated >= PrimaryTurnSample.FRESH_MS) return null;
            for (Capture capture : captures) {
                Texture image = capture.texture;
                if (image.source != source || capture.window.get() != window || image.bitmap.isRecycled()
                        || image.contentRevision != source.commands.contentRevision()
                        || image.associationRevision != source.commands.associationRevision(source.combined)) continue;
                PrimaryTurnSample sample = new PrimaryTurnSample(turn, image, updated, epoch);
                if (source.assignedIdentity.equals(sample.maneuverIdentity())
                        && directMutation == nativeMutationEpoch.get()) return sample;
            }
        }
        return null;
    }

    /** Original capture-based API used by historical replay fixtures.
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
        proofAdmission = "no_proof"; proofKind = "none"; proofAccent = "unknown"; proofAction = "none";
        proofIdentityMatches = false; proofWidth = proofHeight = 0; proofPayloadMask = -1; diagnosticProofAge = -1;
        if (verified != null) {
            proofKind = verified.texture.combined ? "combined" : "standalone";
            proofAccent = verified.texture.accent;
            proofAction = safeAction(verified.turn.action);
            proofWidth = verified.texture.bitmap == null ? 0 : verified.texture.bitmap.getWidth();
            proofHeight = verified.texture.bitmap == null ? 0 : verified.texture.bitmap.getHeight();
            proofPayloadMask = verified.texture.payloadFailureMask;
            proofIdentityMatches = identity != null && identity.equals(verified.maneuverIdentity());
            diagnosticProofAge = nowMs >= verified.sampledAt ? nowMs - verified.sampledAt : -1;
            proofAdmission = verified.routeEpoch != epoch ? "epoch_mismatch"
                    : !proofIdentityMatches ? "identity_mismatch"
                    : verified.sampledAt <= 0 || nowMs < verified.sampledAt ? "invalid_time"
                    : diagnosticProofAge >= PrimaryTurnSample.FRESH_MS ? "stale_proof"
                    : !(verified.texture.source instanceof Source) ? "unknown_source"
                    : verified.texture.card.isEmpty() ? "empty_payload" : "scope_pending";
        }
        if (diagnosticWindow.get() != window) diagnosticWindow = new WeakReference<>(window);
        for (Iterator<Binding> it = bindings.iterator(); it.hasNext();) {
            Binding value = it.next();
            if (value.source.window.get() != window) continue;
            if (!active || identity == null || identity.isEmpty() || value.epoch != epoch
                    || !value.identity.equals(identity)) {
                value.source.reacquisition.clear();
                it.remove();
            }
        }
        if (window == null || !active || identity == null || identity.isEmpty()) {
            proofAdmission = window == null ? "window_absent" : !active ? "route_inactive" : "primary_identity_absent";
            return "";
        }
        for (Source source : sources) if (source.window.get() == window) {
            source.selected = false;
            sourceCount++;
            structuralCallbacks += source.structuralCallbacks;
            structuralChanges += source.structuralChanges;
            distanceCallbacks += source.commands.distanceCallbacks();
        }
        if (verified != null && verified.ownerUnbound()) {
            // Equal visible output is evidence of content, not of which native owner
            // owns the route. Never leave a previous live binding behind this result.
            for (Iterator<Binding> it = bindings.iterator(); it.hasNext();) {
                Binding binding = it.next();
                if (binding.source.window.get() == window) it.remove();
            }
            String frozen = equivalentCard(window, epoch, identity, verified, nowMs);
            availableCount = frozen.isEmpty() ? 0 : 1;
            selectionReason = frozen.isEmpty() ? "EQUIVALENT_GROUP_INVALID" : "EQUIVALENT_FROZEN";
            if (proofAdmission.equals("scope_pending")) proofAdmission = frozen.isEmpty() ? "equivalent_group_invalid" : "accepted_frozen";
            return frozen;
        }
        if (verified != null && verified.routeEpoch == epoch && identity.equals(verified.maneuverIdentity())
                && verified.sampledAt > 0 && nowMs >= verified.sampledAt
                && nowMs - verified.sampledAt < PrimaryTurnSample.FRESH_MS
                && verified.texture.source instanceof Source && !verified.texture.card.isEmpty()) {
            Source candidate = (Source) verified.texture.source;
            boolean currentGeneration = candidate.commands.associationRevision(candidate.combined)
                    == verified.texture.associationRevision;
            proofAdmission = !sources.contains(candidate) ? "source_gone" : candidate.window.get() != window
                    ? "window_mismatch" : !currentGeneration ? "association_changed" : "accepted_live";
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
        Source selectedSource = null;
        for (Binding current : bindings) {
            if (current.source.window.get() != window || current.epoch != epoch || !current.identity.equals(identity)) continue;
            bindingCount++;
            String candidate = boundCard(current, nowMs);
            if (!candidate.isEmpty()) {
                availableCount++;
                String next = selected.isEmpty() ? candidate : StockManeuverCommands.freshest(selected, candidate);
                if (next.equals(candidate)) selectedSource = current.source;
                selected = next;
            }
        }
        if (selectedSource != null) selectedSource.selected = true;
        selectionReason = !selected.isEmpty() ? "READY" : sourceCount == 0 ? "NO_NATIVE_SOURCE"
                : bindingCount == 0 ? "AWAITING_FIRST_PROOF" : "SOURCE_COMMAND_UNAVAILABLE";
        return selected;
    }

    /** Consume the common immutable output of a fully checked equivalent group.
     * The observer proves full bitmap/anchor/position/action equality on its worker.
     * Here every owner must still exist with the exact same command payload. A later
     * setter cannot replace the frozen content or select an arbitrary group member. */
    private static String equivalentCard(Object window, long epoch, String identity,
                                         PrimaryTurnSample proof, long nowMs) {
        if (proof.routeEpoch != epoch || !identity.equals(proof.maneuverIdentity())
                || proof.sampledAt <= 0 || nowMs < proof.sampledAt
                || nowMs - proof.sampledAt >= PrimaryTurnSample.FRESH_MS
                || proof.proofGroup.size() < 2 || proof.proofGroup.size() > MAX_TEXTURES) return "";
        ArrayList<Source> owners = new ArrayList<>();
        for (Texture texture : proof.proofGroup) {
            if (texture == null || !(texture.source instanceof Source) || texture.card.isEmpty()
                    || texture.bitmap == null || texture.bitmap.isRecycled()
                    || texture.commandUpdatedAtMs < 0 || texture.commandUpdatedAtMs > proof.sampledAt
                    || texture.commandRevision <= 0 || texture.contentRevision <= 0) return "";
            Source source = (Source) texture.source;
            if (!sources.contains(source) || !source.alive() || source.window.get() != window
                    || owners.contains(source)) return "";
            owners.add(source);
        }
        // Native observe() releases its single MapCard monitor before observedCommand()
        // takes this class monitor. Lock every group member in stable registration order
        // so a setter on an earlier member cannot race a later member's validation.
        // The group is bounded by MAX_TEXTURES (8); no owner is held across publication.
        Collections.sort(owners, (a, b) -> Long.compare(a.token, b.token));
        return equivalentWithLocks(owners, 0, window, epoch, identity, proof, nowMs);
    }

    private static String equivalentWithLocks(List<Source> owners, int index, Object window,
            long epoch, String identity, PrimaryTurnSample proof, long nowMs) {
        if (index < owners.size()) synchronized (owners.get(index).commands) {
            return equivalentWithLocks(owners, index + 1, window, epoch, identity, proof, nowMs);
        }
        List<Texture> current = forWindow(window);
        if (current.size() != proof.captureSources.size()
                || !current.containsAll(proof.captureSources)
                || !proof.captureSources.containsAll(current)) return "";
        long mutationEpoch = nativeMutationEpoch.get();
        for (Source owner : sources) if (owner.window.get() == window
                && owner.mutationsInFlight.get() != 0) return "";
        String payload = null;
        long commandAt = Long.MAX_VALUE, commandRevision = Long.MAX_VALUE, revision = 0;
        for (Texture texture : proof.proofGroup) {
            Source source = (Source) texture.source;
            if (!sources.contains(source) || !source.alive() || source.window.get() != window) return "";
            boolean present = false;
            for (Texture candidate : current) if (candidate.source == source
                    && candidate.combined == texture.combined
                    && candidate.associationRevision == texture.associationRevision) {
                present = true;
                break;
            }
            if (!present || texture.bitmap.isRecycled()
                    || source.commands.associationRevision(source.combined) != texture.associationRevision
                    || source.commands.contentRevision() != texture.contentRevision
                    || source.combined != texture.combined
                    || !texture.card.equals(source.commands.freeze(source.view.get(), source.combined))) return "";
            if (payload == null) payload = texture.card;
            else if (!payload.equals(texture.card)) return "";
            // Oldest complete native command is a conservative ordering witness.
            // A new pixel read must not beat a newer fixed command with old GPU text.
            if (texture.commandUpdatedAtMs < commandAt
                    || texture.commandUpdatedAtMs == commandAt && texture.commandRevision < commandRevision) {
                commandAt = texture.commandUpdatedAtMs;
                commandRevision = texture.commandRevision;
            }
            revision = Math.max(revision, texture.revision);
        }
        String result = StockManeuverCommands.mapCard(payload, revision, epoch, identity,
                commandAt, nowMs, commandRevision);
        for (Source owner : sources) if (owner.window.get() == window
                && owner.mutationsInFlight.get() != 0) return "";
        // One final global read is the common linearization point. Per-owner checks
        // alone miss a mutation of an earlier member while checking the next one.
        return nativeMutationEpoch.get() == mutationEpoch ? result : "";
    }

    /** Bounded reason/counters only; no route identity, native text, or pixels. */
    static synchronized String diagnostic(long nowMs) {
        if (diagnosticAtMs != Long.MIN_VALUE && nowMs >= diagnosticAtMs && nowMs - diagnosticAtMs < 2000) return "";
        diagnosticAtMs = nowMs;
        StringBuilder generations = new StringBuilder();
        StringBuilder nativeStates = new StringBuilder();
        StringBuilder pendingDistances = new StringBuilder();
        for (Source source : sources) if (source.window.get() == diagnosticWindow.get()) {
            if (generations.length() != 0) generations.append('|');
            long proof = -1;
            for (Binding binding : bindings) if (binding.source == source && binding.proof != null)
                proof = binding.proof.associationRevision;
            generations.append(source.token).append(':').append(source.observedAssociationRevision)
                    .append(':').append(proof).append(':').append(source.changedFields);
            source.changedFields = 0;
            if (nativeStates.length() != 0) nativeStates.append('|');
            nativeStates.append(source.token).append(':').append(source.combined ? "combined" : "standalone")
                    .append(':').append(source.accent).append(':').append(source.textureWidth).append('x').append(source.textureHeight)
                    .append(':').append(source.payloadFailureMask).append(':').append(source.accentCallbacks);
            if (selectionReason.equals("AWAITING_FIRST_PROOF") || selectionReason.startsWith("DIRECT_")) synchronized (source.commands) {
                if (pendingDistances.length() != 0) pendingDistances.append('|');
                long updatedAtMs = source.commands.distanceUpdatedAtMs();
                long ageMs = updatedAtMs >= 0 && nowMs >= updatedAtMs ? nowMs - updatedAtMs : -1;
                pendingDistances.append(source.token).append(':').append(source.commands.distanceCallbacks())
                        .append(':').append(ageMs).append(':').append(source.commands.requiredFieldMask(source.combined));
            }
        }
        return "stock-map-command reason=" + selectionReason + "; sources=" + sourceCount
                + "; bindings=" + bindingCount + "; available=" + availableCount
                + "; invalid_payload=" + ((rejectedMask & 1) != 0)
                + "; changed_image=" + ((rejectedMask & 2) != 0)
                + "; stale_command=" + ((rejectedMask & 4) != 0)
                + "; structural_reset=" + ((rejectedMask & 8) != 0)
                + "; structural_callbacks=" + structuralCallbacks + "; structural_changes=" + structuralChanges
                + "; distance_callbacks=" + distanceCallbacks
                + "; capacity_refusals=" + capacityRefusals
                + "; source_generations=" + generations
                + "; proof_admission=" + proofAdmission + "; proof_current_identity=" + proofIdentityMatches
                + "; proof_action=" + proofAction + "; proof_kind=" + proofKind + "; proof_accent=" + proofAccent
                + "; proof_size=" + proofWidth + "x" + proofHeight + "; proof_payload_mask=" + proofPayloadMask
                + "; proof_age_ms=" + diagnosticProofAge + "; native_sources=" + nativeStates
                + (pendingDistances.length() == 0 ? "" : "; pending_distances=" + pendingDistances)
                + "; unrecognized_views=" + unrecognizedViews + "; factory_observation_failures=" + factoryObservationFailures;
    }

    static long diagnosticSourceToken(Texture texture) {
        return texture.source instanceof Source ? ((Source) texture.source).token : -1;
    }

    static String safeAction(String action) {
        if (action == null || action.isEmpty() || action.length() > 40) return "unknown";
        for (int i = 0; i < action.length(); i++) {
            char c = action.charAt(i);
            if (c != '_' && (c < 'A' || c > 'Z')) return "unknown";
        }
        return action;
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
        Object after(Method method, Object original, Object proxy, Object[] args, long generation)
                throws ReflectiveOperationException;
    }

    private static Object forward(Class<?> api, Object original, Observation observation) {
        return forward(api, original, null, observation);
    }

    private static boolean mutatesNative(String name) {
        return name.equals("setDistance") || name.equals("setNextRoadName")
                || name.equals("setManeuverImage") || name.equals("setItems")
                || name.equals("setDirectionSignItems") || name.equals("setScreenSaverModeEnabled")
                || name.equals("createTexture") || name.equals("setAccent")
                || name.equals("setLegPlacement") || name.equals("setIsNightMode");
    }

    private static synchronized void failedNativeCall(Source source, Object owner, String method) {
        if (source.commands.invalidateNativeCommand(method)) {
            source.observedAssociationRevision = source.commands.associationRevision(source.combined);
            source.structuralChanges++;
            source.changedFields |= source.commands.takeStructuralFields();
        }
        discard(owner);
        for (Iterator<Binding> it = bindings.iterator(); it.hasNext();)
            if (it.next().source == source) it.remove();
    }

    private static Object forward(Class<?> api, Object original, Source source, Observation observation) {
        InvocationHandler handler = (proxy, method, args) -> {
            if (method.getDeclaringClass() == Object.class) {
                if (method.getName().equals("equals")) return proxy == args[0];
                if (method.getName().equals("hashCode")) return System.identityHashCode(proxy);
                return original.toString();
            }
            boolean mutation = source != null && mutatesNative(method.getName());
            long generation = -1;
            if (mutation) {
                int concurrent = source.mutationsInFlight.incrementAndGet();
                long entered = source.nativeGeneration.incrementAndGet();
                if (concurrent == 1) generation = entered;
                nativeMutationEpoch.incrementAndGet();
            }
            try {
                Object result;
                try {
                    result = method.invoke(original, args);
                } catch (InvocationTargetException failure) {
                    if (mutation) try { failedNativeCall(source, proxy, method.getName()); }
                    catch (Throwable ignored) { /* The original native failure must still propagate. */ }
                    throw failure.getCause();
                }
                try {
                    return observation.after(method, result, proxy, args, generation);
                } catch (Throwable unavailable) {
                    // A failed observation has no effect on Navigator's original render.
                    return result;
                }
            } finally {
                if (mutation) {
                    nativeMutationEpoch.incrementAndGet();
                    source.nativeGeneration.incrementAndGet();
                    source.mutationsInFlight.decrementAndGet();
                }
            }
        };
        return Proxy.newProxyInstance(api.getClassLoader(), new Class<?>[]{api}, handler);
    }

    private static synchronized void record(WeakReference<Object> window, Object owner, Bitmap bitmap,
                                            Object provider, float ax, float ay, boolean combined, Object view,
                                            Source source, long generation, StockManeuverCommands.MapCard.Frozen frame) {
        if (!source.uninterrupted(generation) || !sources.contains(source)
                || source.commands.associationRevision(combined) != frame.associationRevision) return;
        source.artworkGeneration = generation;
        String card = frame.payload;
        source.textureWidth = bitmap.getWidth(); source.textureHeight = bitmap.getHeight();
        source.payloadFailureMask = frame.payloadFailureMask;
        Capture previous = null;
        for (Capture capture : captures) {
            Texture old = capture.texture;
            if (capture.view.get() == owner && capture.window.get() == window.get()) previous = capture;
            if (capture.view.get() == owner && capture.window.get() == window.get()
                    && old.anchorX == ax && old.anchorY == ay && old.combined == combined
                    && old.associationRevision == frame.associationRevision
                    && old.contentRevision == frame.contentRevision
                    && old.card.equals(card) && !old.bitmap.isRecycled() && old.bitmap.sameAs(bitmap)) return;
        }
        CombinedLaneArtwork artwork = CombinedLaneArtwork.capture(view, bitmap);
        if (!source.uninterrupted(generation)) return;
        remove(owner);
        if (captures.size() == MAX_TEXTURES) captures.remove(0);
        Capture next = new Capture(window, owner,
                new Texture(bitmap, provider, ax, ay, combined, ++sequence, artwork, source, card,
                        frame.associationRevision, frame.associationKey,
                        frame.commandUpdatedAtMs, frame.commandRevision, frame.contentRevision, frame.nonRoadAssociationRevision, frame.payloadFailureMask, source.accent));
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
        for (Iterator<PrecedingTexture> it = source.reacquisition.iterator(); it.hasNext();) {
            PrecedingTexture candidate = it.next();
            if (next.preceding.size() == MAX_PRECEDING_TEXTURES) break;
            Texture compatible = reacquisition(source, candidate, now);
            if (compatible != null) {
                next.preceding.add(new PrecedingTexture(compatible, candidate.retiredAtMs));
                it.remove();
            }
        }
        while (next.preceding.size() + source.reacquisition.size() > MAX_PRECEDING_TEXTURES) {
            PrecedingTexture currentOldest = next.preceding.isEmpty() ? null : next.preceding.get(next.preceding.size() - 1);
            PrecedingTexture otherOldest = source.reacquisition.isEmpty() ? null : source.reacquisition.get(source.reacquisition.size() - 1);
            if (otherOldest != null && (currentOldest == null || otherOldest.retiredAtMs <= currentOldest.retiredAtMs))
                source.reacquisition.remove(source.reacquisition.size() - 1);
            else next.preceding.remove(next.preceding.size() - 1);
        }
        captures.add(next);
        prunePreceding(now);
    }

    private static boolean recent(PrecedingTexture candidate, long now) {
        return !candidate.texture.bitmap.isRecycled() && now >= candidate.retiredAtMs
                && now - candidate.retiredAtMs <= PRECEDING_TEXTURE_MS;
    }

    private static Texture reacquisition(Source source, PrecedingTexture candidate, long now) {
        if (!recent(candidate, now) || !source.alive()) return null;
        synchronized (source.commands) {
            Texture old = candidate.texture;
            long generation = source.commands.associationRevision(source.combined);
            if (old.source != source || old.associationKey.isEmpty()
                    || !old.associationKey.equals(source.commands.associationKey())
                    || source.commands.freeze(source.view.get(), source.combined).isEmpty()) return null;
            if (old.associationRevision == generation) return old;
            if (candidate.acquisition == null || candidate.acquisition.associationRevision != generation) {
                // This is a new acquisition candidate, not a promoted confirmation.
                // Its original pixels/payload and expiry remain unchanged.
                candidate.acquisition = new Texture(old.bitmap, old.provider, old.anchorX, old.anchorY,
                        old.combined, ++sequence, old.artwork, source, old.card, generation, old.associationKey,
                        old.commandUpdatedAtMs, old.commandRevision, old.contentRevision,
                        source.commands.nonRoadAssociationRevision(), old.payloadFailureMask, old.accent);
            }
            return candidate.acquisition;
        }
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
        for (Source source : sources) for (Iterator<PrecedingTexture> it = source.reacquisition.iterator(); it.hasNext();) {
            PrecedingTexture candidate = it.next();
            if (!recent(candidate, now)) it.remove();
            else pixels += (long) candidate.texture.bitmap.getWidth() * candidate.texture.bitmap.getHeight();
        }
        // Additional historical references consume at most 512 KiPixels across all
        // windows/owners, independent of the eight current native capture slots.
        while (pixels > MAX_PIXELS) {
            Capture oldestOwner = null;
            Source oldestSource = null;
            PrecedingTexture oldest = null;
            for (Capture capture : captures) for (PrecedingTexture candidate : capture.preceding) {
                if (oldest == null || candidate.retiredAtMs < oldest.retiredAtMs) {
                    oldest = candidate;
                    oldestOwner = capture;
                }
            }
            for (Source source : sources) for (PrecedingTexture candidate : source.reacquisition) {
                if (oldest == null || candidate.retiredAtMs < oldest.retiredAtMs) {
                    oldest = candidate;
                    oldestSource = source;
                    oldestOwner = null;
                }
            }
            if (oldest == null) break;
            pixels -= (long) oldest.texture.bitmap.getWidth() * oldest.texture.bitmap.getHeight();
            if (oldestOwner != null) oldestOwner.preceding.remove(oldest);
            else oldestSource.reacquisition.remove(oldest);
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

    private static synchronized void discard(Object owner) {
        remove(owner);
        for (Source source : sources) if (source.owner.get() == owner) source.reacquisition.clear();
    }

    static synchronized List<Texture> forWindow(Object primaryMapWindow) {
        remove(null);
        prunePreceding(SystemClock.elapsedRealtime());
        if (primaryMapWindow == null) return Collections.emptyList();
        ArrayList<Texture> result = new ArrayList<>();
        for (Capture c : captures) {
            if (c.window.get() == primaryMapWindow && !c.texture.bitmap.isRecycled()) result.add(c.texture);
        }
        long now = SystemClock.elapsedRealtime();
        for (Source source : sources) if (source.window.get() == primaryMapWindow) {
            boolean captured = false;
            for (Texture current : result) if (current.source == source) { captured = true; break; }
            if (!captured) for (PrecedingTexture previous : source.reacquisition) {
                Texture candidate = reacquisition(source, previous, now);
                if (candidate != null) { result.add(candidate); break; }
            }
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
        for (Source source : sources) if (source.window.get() == primaryMapWindow) {
            boolean current = false;
            for (Capture capture : captures) if (capture.texture.source == source) { current = true; break; }
            for (PrecedingTexture previous : source.reacquisition) {
                Texture candidate = reacquisition(source, previous, nowMs);
                if (candidate == null) continue;
                if (!current) { current = true; continue; } // First one is in forWindow().
                result.add(candidate);
            }
        }
        return Collections.unmodifiableList(result);
    }

    static synchronized void clearWindow(Object primaryMapWindow) {
        if (directSource != null && directSource.window.get() == primaryMapWindow) directSource = null;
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
