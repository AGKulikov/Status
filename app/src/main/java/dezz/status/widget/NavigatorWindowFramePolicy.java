/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package dezz.status.widget;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;

/**
 * Pure geometry policy for the ECARX window inventory.
 *
 * <p>Yandex uses the same content Activity classes in its normal task and in the vendor freeform
 * task, so neither package nor class identity describes the presentation mode. The ECARX window
 * service does expose the actual frame. This policy intentionally leaves the middle band unknown:
 * a synthetic "Navigator in window" rule may match only an unmistakably bounded frame, while a
 * nearly display-sized frame is explicitly full-screen.</p>
 */
final class NavigatorWindowFramePolicy {
    enum State { UNKNOWN, ABSENT, WINDOWED, FULLSCREEN }

    static final class Frame {
        final int left;
        final int top;
        final int right;
        final int bottom;

        Frame(int left, int top, int right, int bottom) {
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }

        int width() { return Math.max(0, right - left); }
        int height() { return Math.max(0, bottom - top); }
        long area() { return (long) width() * (long) height(); }
        boolean isValid() { return right > left && bottom > top; }

        @NonNull @Override public String toString() {
            return "[" + left + "," + top + "][" + right + "," + bottom + "]";
        }
    }

    static final class WindowSample {
        @NonNull final String packageName;
        final int displayId;
        final int type;
        final int visibility;
        final boolean yandexOwned;
        @Nullable final Frame frame;

        WindowSample(@NonNull String packageName, int displayId, int type, int visibility,
                     boolean yandexOwned, @Nullable Frame frame) {
            this.packageName = packageName;
            this.displayId = displayId;
            this.type = type;
            this.visibility = visibility;
            this.yandexOwned = yandexOwned;
            this.frame = frame;
        }
    }

    static final class Result {
        @NonNull final State state;
        @Nullable final WindowSample evidence;
        final int visibleCandidateCount;

        Result(@NonNull State state, @Nullable WindowSample evidence,
               int visibleCandidateCount) {
            this.state = state;
            this.evidence = evidence;
            this.visibleCandidateCount = visibleCandidateCount;
        }
    }

    private static final int VIEW_VISIBLE = 0;
    // Keep the classifier JVM-only: these are Android's stable FIRST/LAST_APPLICATION_WINDOW
    // values, copied here so geometry tests do not need android.jar.
    private static final int FIRST_APPLICATION_WINDOW = 1;
    private static final int LAST_APPLICATION_WINDOW = 99;

    private NavigatorWindowFramePolicy() {}

    @NonNull
    static Result classify(@Nullable Frame displayBounds, int targetDisplayId,
                           @Nullable List<WindowSample> windows) {
        if (displayBounds == null || !displayBounds.isValid() || windows == null) {
            return new Result(State.UNKNOWN, null, 0);
        }
        WindowSample largest = null;
        WindowSample uncertain = null;
        int candidates = 0;
        boolean candidateWithoutFrame = false;
        for (WindowSample sample : windows) {
            if (sample == null || !sample.yandexOwned
                    || sample.displayId != targetDisplayId
                    || sample.visibility != VIEW_VISIBLE) {
                continue;
            }
            candidates++;
            if (!isApplicationWindowType(sample.type)) {
                if (uncertain == null) uncertain = sample;
                continue;
            }
            if (sample.frame == null || !sample.frame.isValid()) {
                candidateWithoutFrame = true;
                if (uncertain == null) uncertain = sample;
                continue;
            }
            if (largest == null || sample.frame.area() > largest.frame.area()) {
                largest = sample;
            }
        }
        if (largest == null) {
            return new Result(candidates == 0 ? State.ABSENT : State.UNKNOWN,
                    uncertain, candidates);
        }
        if (isNearFullscreen(largest.frame, displayBounds)) {
            return new Result(State.FULLSCREEN, largest, candidates);
        }
        // Never call a small auxiliary frame "Navigator in window" while another visible
        // Yandex application window has no usable geometry.
        if (candidateWithoutFrame) {
            return new Result(State.UNKNOWN, largest, candidates);
        }
        if (isClearlyWindowed(largest.frame, displayBounds, largest.type)) {
            return new Result(State.WINDOWED, largest, candidates);
        }
        return new Result(State.UNKNOWN, largest, candidates);
    }

    private static boolean isApplicationWindowType(int type) {
        return type >= FIRST_APPLICATION_WINDOW && type <= LAST_APPLICATION_WINDOW;
    }

    private static boolean isNearFullscreen(@NonNull Frame frame, @NonNull Frame display) {
        int horizontalTolerance = Math.max(24, display.width() / 25); // 4%
        int verticalTolerance = Math.max(24, display.height() / 25);
        return Math.abs(frame.left - display.left) <= horizontalTolerance
                && Math.abs(frame.top - display.top) <= verticalTolerance
                && Math.abs(frame.right - display.right) <= horizontalTolerance
                && Math.abs(frame.bottom - display.bottom) <= verticalTolerance;
    }

    // A foreign full-size app on the driver display can interrupt an explicit cold launch.
    // Ignore overlays, background/secondary apps, and unqualified Android 9 package events.
    static boolean otherDriverApp(@Nullable Frame display, @NonNull List<WindowSample> windows,
                                  @NonNull String host) {
        return driverCoverage(display, windows, host) == DriverCoverage.OTHER;
    }

    enum DriverCoverage { CLEAR, OTHER, AMBIGUOUS }

    /** Two complete observations on the same HOME handoff. No cross-display carry. */
    static final class DriverAbsence {
        private long ticket, at;
        boolean confirmed(long current, long sampled, boolean absent) {
            boolean confirmed = current != 0L && absent && current == ticket
                    && sampled > at && sampled - at <= 1_500L;
            ticket = absent ? current : 0L;
            at = sampled;
            return confirmed;
        }
    }

    static DriverCoverage driverCoverage(@Nullable Frame display, @NonNull List<WindowSample> windows,
                                         @NonNull String host) {
        if (display == null || !display.isValid()) return DriverCoverage.AMBIGUOUS;
        boolean other = false, hostVisible = false;
        for (WindowSample w : windows) {
            if (w == null || w.yandexOwned || w.displayId != 0 || w.visibility != VIEW_VISIBLE
                    || (w.type != 1 && w.type != 2) || w.frame == null || !w.frame.isValid()
                    || w.packageName.isEmpty() || w.packageName.equals("android")
                    || w.packageName.equals("com.android.systemui")) continue;
            Frame f = w.frame;
            if (Math.abs(f.left - display.left) > display.width() / 25
                    || Math.abs(f.right - display.right) > display.width() / 25
                    || Math.abs(f.top - display.top) > display.height() / 8
                    || Math.abs(f.bottom - display.bottom) > display.height() / 8) continue;
            if (host.equals(w.packageName)) hostVisible = true;
            else other = true;
        }
        if (!other) return DriverCoverage.CLEAR;
        // Both apps are in the inventory but there is no reliable Z order.
        return hostVisible ? DriverCoverage.AMBIGUOUS : DriverCoverage.OTHER;
    }

    private static boolean isClearlyWindowed(@NonNull Frame frame, @NonNull Frame display, int type) {
        int containmentTolerance = Math.max(16,
                Math.max(display.width(), display.height()) / 100);
        if (frame.left < display.left - containmentTolerance
                || frame.top < display.top - containmentTolerance
                || frame.right > display.right + containmentTolerance
                || frame.bottom > display.bottom + containmentTolerance) {
            return false;
        }
        long displayArea = display.area();
        if (displayArea <= 0L) return false;
        // A dialog/toast from the Yandex process is also an application window. It is not the
        // actual navigation surface, so require a substantial content-sized frame.
        boolean contentSized = (long) frame.width() * 100L
                >= (long) display.width() * 35L
                && (long) frame.height() * 100L
                >= (long) display.height() * 35L
                && frame.area() * 100L >= displayArea * 20L;
        if (!contentSized) return false;
        boolean materiallyNarrower = (long) frame.width() * 100L
                <= (long) display.width() * 90L;
        boolean materiallyShorter = (long) frame.height() * 100L
                <= (long) display.height() * 90L;
        boolean materiallySmallerArea = frame.area() * 100L <= displayArea * 88L;
        if (materiallySmallerArea && materiallyNarrower && materiallyShorter) return true;
        // KX11: [182,31][1360,692] on 1760x720. A tall base application window
        // is unambiguous only with substantial gutters on BOTH sides and both ends inset.
        return type == FIRST_APPLICATION_WINDOW && !materiallyShorter
                && frame.width() * 100L <= display.width() * 75L
                && (frame.left - display.left) * 100L >= display.width() * 5L
                && (display.right - frame.right) * 100L >= display.width() * 5L
                && (frame.top - display.top) * 100L >= display.height() * 2L
                && (display.bottom - frame.bottom) * 100L >= display.height() * 2L;
    }
}
