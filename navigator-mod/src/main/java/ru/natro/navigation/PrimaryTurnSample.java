/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Optional native artwork for a route turn. The main card does not consume this object. */
final class PrimaryTurnSample {
    // A current native distance command renews the map sample. Only artwork with the
    // matching command content can be attached. Route invalidations remain immediate.
    static final long FRESH_MS = 1500L;
    final NavigatorStatePublisher.RouteTurnFrame turn;
    final StockTurnTextures.Texture texture;
    final List<StockTurnTextures.Texture> proofGroup;
    final List<StockTurnTextures.Texture> captureSources;
    final long sampledAt;
    final long routeEpoch;

    String maneuverIdentity() {
        return "maneuver:" + routeEpoch + ':' + turn.routeSegmentIndex + ':'
                + Math.round(turn.routeSegmentPosition * 1_000_000d) + ':' + turn.action;
    }

    PrimaryTurnSample(NavigatorStatePublisher.RouteTurnFrame turn, StockTurnTextures.Texture texture,
                      long sampledAt, long routeEpoch) {
        this(turn, Collections.singletonList(texture), sampledAt, routeEpoch);
    }

    PrimaryTurnSample(NavigatorStatePublisher.RouteTurnFrame turn, List<StockTurnTextures.Texture> proofGroup,
                      long sampledAt, long routeEpoch) {
        this(turn, proofGroup, sampledAt, routeEpoch, proofGroup);
    }

    PrimaryTurnSample(NavigatorStatePublisher.RouteTurnFrame turn, List<StockTurnTextures.Texture> proofGroup,
                      long sampledAt, long routeEpoch, List<StockTurnTextures.Texture> captureSources) {
        if (proofGroup == null || proofGroup.isEmpty()) throw new IllegalArgumentException("Empty proof group");
        this.turn = turn;
        this.proofGroup = Collections.unmodifiableList(new ArrayList<>(proofGroup));
        this.texture = this.proofGroup.get(0);
        this.captureSources = Collections.unmodifiableList(new ArrayList<>(captureSources));
        this.sampledAt = sampledAt;
        this.routeEpoch = routeEpoch;
    }

    boolean ownerUnbound() { return proofGroup.size() > 1; }

    /** Map artwork requires a uniquely identified native owner. */
    PrimaryTurnSample forMap() { return ownerUnbound() ? null : this; }
}
