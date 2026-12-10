/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

/** Verifies the native texture at one projected point in physical map pixels. */
final class StockTurnPixelMatcher {
    private static final int MAX_PIXELS = 512 * 1024;
    private static final int PROBES = 40;
    // The nearest quarter-pixel phase is within 1/8 pixel of hardware filtering.
    private static final int[] PHASES = {0, 2, 4, 1, 3};
    private static final int[] SHIFTS = {0, -1, 1};

    static final class Pattern {
        final int width, height;
        private final int[] pixels;
        private final int[] probes;
        private final int[] edges;

        private Pattern(int width, int height, int[] pixels, int[] probes, int[] edges) {
            this.width = width;
            this.height = height;
            this.pixels = pixels;
            this.probes = probes;
            this.edges = edges;
        }
    }

    enum Result { MATCH, MISMATCH, UNKNOWN }

    /** Equality of complete native textures, including pixels outside the strict
     * opaque identification region. Only the pixel worker calls this method. */
    static Result sameContent(Pattern a, Pattern b, WorkBudget budget) {
        if (a == null || b == null) return Result.UNKNOWN;
        if (a.width != b.width || a.height != b.height) return Result.MISMATCH;
        for (int i = 0; i < a.pixels.length; i++) {
            if (!budget.take(1)) return Result.UNKNOWN;
            if (a.pixels[i] != b.pixels[i]) return Result.MISMATCH;
        }
        return budget.stopped() ? Result.UNKNOWN : Result.MATCH;
    }

    /** One worker-owned budget, shared by preparation, motion sweeps and all capture trials. */
    static final class WorkBudget {
        private final long limit;
        private final java.util.function.BooleanSupplier stopSignal;
        private long used, strictUsed;
        private int untilPoll;
        private boolean halted;

        WorkBudget(long maxUnits) { this(maxUnits, null); }
        WorkBudget(long maxUnits, java.util.function.BooleanSupplier stopSignal) {
            limit = Math.max(0, maxUnits);
            this.stopSignal = stopSignal;
        }

        boolean take(long units) {
            if (units < 0) throw new IllegalArgumentException("negative work");
            if (halted) return false;
            // Large bulk copies are reserved before starting; scalar loops poll at most
            // 256 positions apart. The caller checks stopped() again after a bulk copy.
            if (units >= untilPoll) {
                if (stopped()) return false;
                untilPoll = 256;
            }
            if (units > limit - used) { halted = true; return false; }
            used += units;
            untilPoll -= (int)Math.min(units, 256);
            return true;
        }

        long used() { return used; }
        long remaining() { return limit - used; }
        long strictUsed() { return strictUsed; }

        boolean stopped() {
            if (!halted && stopSignal != null) {
                try { halted = stopSignal.getAsBoolean(); }
                catch (Throwable unavailable) { halted = true; }
            }
            // Exactly finishing the last unit is valid; only a denied reservation,
            // cancellation or deadline makes an otherwise complete result unknown.
            return halted;
        }
    }

    static final class Preparation {
        final Pattern pattern;
        final boolean complete;
        // 1 invalid shape/size, 2 opaque blocks, 4 detail count, 8 detail spread.
        // Zero with complete=false means interrupted work, never a known exclusion.
        final int rejectionMask;
        private Preparation(Pattern pattern, boolean complete) {
            this(pattern, complete, 0);
        }
        private Preparation(Pattern pattern, boolean complete, int rejectionMask) {
            this.pattern = pattern;
            this.complete = complete;
            this.rejectionMask = rejectionMask;
        }
    }

    static Pattern prepare(int[] texture, int width, int height) {
        return prepare(texture, width, height, new WorkBudget(Long.MAX_VALUE)).pattern;
    }

    static Preparation prepare(int[] texture, int width, int height, WorkBudget budget) {
        if (budget == null || budget.stopped()) return new Preparation(null, false);
        if (!valid(texture, width, height) || width < 8 || height < 8)
            return new Preparation(null, true, 1);
        int opaqueBlocks = 0, details = 0;
        int first = -1, last = -1, leftmost = -1, rightmost = -1;
        int minX = width, minY = height, maxX = -1, maxY = -1;
        for (int y = 0; y < height - 1; y++) {
            for (int x = 0; x < width - 1; x++) {
                if (!budget.take(1)) return new Preparation(null, false);
                int p = y * width + x;
                if (!opaque(texture, p, width)) continue;
                opaqueBlocks++;
                if (first < 0) first = p;
                last = p;
                if (leftmost < 0 || x < leftmost % width) leftmost = p;
                if (rightmost < 0 || x >= rightmost % width) rightmost = p;
                if (!detail(texture, p, width)) continue;
                details++;
                minX = Math.min(minX, x);
                maxX = Math.max(maxX, x);
                minY = Math.min(minY, y);
                maxY = Math.max(maxY, y);
            }
        }
        // A blank panel, a shadow or a single horizontal/vertical edge cannot identify a sign.
        int rejected = (opaqueBlocks < 64 ? 2 : 0) | (details < 16 ? 4 : 0)
                | (maxX - minX < 4 || maxY - minY < 4 ? 8 : 0);
        if (rejected != 0) return new Preparation(null, !budget.stopped(), rejected);
        int[] probes = new int[Math.min(details, PROBES)];
        int seen = 0, used = 0;
        for (int y = 0; y < height - 1 && used < probes.length; y++) {
            for (int x = 0; x < width - 1 && used < probes.length; x++) {
                if (!budget.take(1)) return new Preparation(null, false);
                int p = y * width + x;
                if (opaque(texture, p, width) && detail(texture, p, width)) {
                    if (seen == (long)used * (details - 1) / (probes.length - 1)) probes[used++] = p;
                    seen++;
                }
            }
        }
        if (!budget.take((long)width * height)) return new Preparation(null, false);
        int[] pixels = texture.clone();
        if (budget.stopped()) return new Preparation(null, false);
        return new Preparation(new Pattern(width, height, pixels, probes,
                new int[]{first, last, leftmost, rightmost}), true);
    }

    /** Compatibility for callers that need only a positive proof, never an absence proof. */
    static boolean matches(Pattern texture, int[] captured, int width, int height, int left, int top) {
        return match(texture, captured, width, height, left, top,
                new WorkBudget(Long.MAX_VALUE)) == Result.MATCH;
    }

    static Result match(Pattern texture, int[] captured, int width, int height,
                        int left, int top, WorkBudget budget) {
        if (budget == null || budget.stopped() || texture == null || !valid(captured, width, height)
                || left < -1 || left > width || top < -1 || top > height) return Result.UNKNOWN;
        // All 225 phases/shifts may survive the necessary probes. Do not truncate
        // tied rankings: the first exact match can be fifth or later.
        Alignment[] candidates = null;
        int count = 0;
        boolean observable = false;
        for (int dy : SHIFTS) {
            int y = top + dy;
            if (y < 0 || y + texture.height > height) continue;
            for (int dx : SHIFTS) {
                int x = left + dx;
                if (x < 0 || x + texture.width > width) continue;
                observable = true;
                int start = y * width + x;
                for (int fy : PHASES) {
                    for (int fx : PHASES) {
                        if (!budget.take(1)) return Result.UNKNOWN;
                        int error = probeError(texture, captured, width, start, fx, fy, budget);
                        if (error == -2) return Result.UNKNOWN;
                        if (error < 0) continue;
                        // Most negative sweep points fail a probe: allocate only for survivors.
                        if (candidates == null) candidates = new Alignment[225];
                        candidates[count++] = new Alignment(start, fx, fy, error);
                    }
                }
            }
        }
        if (!observable) return Result.UNKNOWN;
        StrictWork strict = new StrictWork(budget, 4L * (texture.width - 1) * (texture.height - 1));
        int alive = count;
        while (alive > 0) {
            int best = -1;
            for (int i = 0; i < count; i++) {
                if (!budget.take(1)) return Result.UNKNOWN;
                if (candidates[i] != null && (best < 0 || candidates[i].error < candidates[best].error)) best = i;
            }
            Alignment alignment = candidates[best];
            int witness = firstMismatch(texture, captured, width, alignment, strict);
            if (witness == -2) return Result.UNKNOWN;
            if (witness < 0) return budget.stopped() ? Result.UNKNOWN : Result.MATCH;
            candidates[best] = null;
            alive--;
            // One failed opaque pixel is a necessary-condition witness for every
            // remaining alignment. Reuse it instead of another whole-texture pass.
            for (int i = 0; i < count; i++) {
                if (!budget.take(1)) return Result.UNKNOWN;
                Alignment other = candidates[i];
                if (other == null) continue;
                if (!strict.take()) return Result.UNKNOWN;
                int q = other.start + (witness / texture.width) * width + witness % texture.width;
                if (pixelError(texture, witness, captured[q], other.fx, other.fy) < 0) {
                    candidates[i] = null;
                    alive--;
                }
            }
        }
        return budget.stopped() ? Result.UNKNOWN : Result.MISMATCH;
    }

    private static final class StrictWork {
        private final WorkBudget shared;
        private long remaining;
        StrictWork(WorkBudget shared, long limit) { this.shared = shared; remaining = limit; }
        boolean take() {
            if (remaining == 0 || !shared.take(1)) return false;
            remaining--;
            shared.strictUsed++;
            return true;
        }
    }

    private static final class Alignment {
        final int start, fx, fy, error;
        Alignment(int start, int fx, int fy, int error) {
            this.start = start;
            this.fx = fx;
            this.fy = fy;
            this.error = error;
        }
    }

    private static int probeError(Pattern t, int[] image, int stride, int start, int fx, int fy, WorkBudget budget) {
        // Interior detail can rank a shifted edge ahead of the correct phase.
        // These opaque blocks are also required by matchesAll: reject only
        // impossible alignments, without changing the surviving ranking scores.
        for (int p : t.edges) {
            if (!budget.take(1)) return -2;
            int q = start + (p / t.width) * stride + (p % t.width);
            if (pixelError(t, p, image[q], fx, fy) < 0) return -1;
        }
        int sum = 0;
        for (int p : t.probes) {
            if (!budget.take(1)) return -2;
            int q = start + (p / t.width) * stride + (p % t.width);
            int error = pixelError(t, p, image[q], fx, fy);
            if (error < 0) return -1;
            sum += error;
        }
        return sum;
    }

    private static int firstMismatch(Pattern t, int[] image, int stride, Alignment alignment, StrictWork budget) {
        // An early match on the arrows/background is insufficient. Check every opaque
        // neighbourhood, including the actual lettering and the distance for this revision.
        for (int y = 0; y < t.height - 1; y++) {
            int p = y * t.width, q = alignment.start + y * stride;
            for (int x = 0; x < t.width - 1; x++, p++, q++) {
                if (!budget.take()) return -2;
                if (opaque(t.pixels, p, t.width) && pixelError(t, p, image[q], alignment.fx, alignment.fy) < 0) return p;
            }
        }
        return -1;
    }

    private static int pixelError(Pattern t, int p, int sample, int fx, int fy) {
        if (sample >>> 24 < 250) return -1;
        int error = 0;
        int a = t.pixels[p], b = t.pixels[p + 1], c = t.pixels[p + t.width], d = t.pixels[p + t.width + 1];
        for (int shift = 0; shift <= 16; shift += 8) {
            int av = (a >> shift) & 255, bv = (b >> shift) & 255;
            int cv = (c >> shift) & 255, dv = (d >> shift) & 255;
            int upper = av * (4 - fx) + bv * fx, lower = cv * (4 - fx) + dv * fx;
            int expected = (upper * (4 - fy) + lower * fy + 8) / 16;
            int gradientX = Math.max(Math.abs(av - bv), Math.abs(cv - dv));
            int gradientY = Math.max(Math.abs(av - cv), Math.abs(bv - dv));
            int tolerance = 4 + (gradientX + gradientY + 7) / 8;
            int delta = Math.abs(expected - ((sample >> shift) & 255));
            if (delta > tolerance) return -1;
            error += delta;
        }
        return error;
    }

    private static boolean opaque(int[] a, int p, int w) {
        return (a[p] & a[p + 1] & a[p + w] & a[p + w + 1]) >>> 24 == 255;
    }

    private static boolean detail(int[] a, int p, int w) {
        for (int shift = 0; shift <= 16; shift += 8) {
            int v = (a[p] >> shift) & 255;
            if (Math.abs(v - ((a[p + 1] >> shift) & 255)) >= 24
                    || Math.abs(v - ((a[p + w] >> shift) & 255)) >= 24) return true;
        }
        return false;
    }

    private static boolean valid(int[] pixels, int width, int height) {
        long size = (long) width * height;
        return pixels != null && width > 0 && height > 0 && size <= MAX_PIXELS && size == pixels.length;
    }

    private StockTurnPixelMatcher() {}
}
