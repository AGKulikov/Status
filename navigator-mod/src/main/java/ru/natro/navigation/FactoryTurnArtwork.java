/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

/** Route-bound input shared by the two maps. No View, Context or display state is shared. */
final class FactoryTurnArtwork {
    final Object balloon;
    final double meters;

    FactoryTurnArtwork(Object balloon, double meters) {
        if (balloon == null || !Double.isFinite(meters) || meters < 0d)
            throw new IllegalArgumentException("Invalid maneuver balloon");
        this.balloon = balloon;
        this.meters = meters;
    }
}
