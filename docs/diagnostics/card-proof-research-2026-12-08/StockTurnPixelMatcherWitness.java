/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

/** Verifies the native texture at one projected point in physical map pixels. */
final class StockTurnPixelMatcherWitness {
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

    static Pattern prepare(int[] texture, int width, int height) {
        if (!valid(texture, width, height) || width < 8 || height < 8) return null;
        int opaqueBlocks = 0, details = 0;
        int first = -1, last = -1, leftmost = -1, rightmost = -1;
        int minX = width, minY = height, maxX = -1, maxY = -1;
        for (int y = 0; y < height - 1; y++) {
            for (int x = 0; x < width - 1; x++) {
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
        if (opaqueBlocks < 64 || details < 16 || maxX - minX < 4 || maxY - minY < 4) return null;
        int[] probes = new int[Math.min(details, PROBES)];
        int seen = 0, used = 0;
        for (int y = 0; y < height - 1 && used < probes.length; y++) {
            for (int x = 0; x < width - 1 && used < probes.length; x++) {
                int p = y * width + x;
                if (opaque(texture, p, width) && detail(texture, p, width)) {
                    if (seen == (long)used * (details - 1) / (probes.length - 1)) probes[used++] = p;
                    seen++;
                }
            }
        }
        return new Pattern(width, height, texture.clone(), probes,
                new int[]{first, last, leftmost, rightmost});
    }

    static final class BudgetResult {
        final String status; final long visits, budget; final int survivors, scans, witnesses;
        BudgetResult(String status,long visits,long budget,int survivors,int scans,int witnesses) {
            this.status=status;this.visits=visits;this.budget=budget;this.survivors=survivors;this.scans=scans;this.witnesses=witnesses;
        }
        public String toString(){return "status="+status+" visits="+visits+" budget="+budget+" initial_survivors="+survivors+" strict_scans="+scans+" witnesses="+witnesses;}
    }

    // Scratch prototype only. UNKNOWN must be propagated through motion/trial/uniqueness.
    static BudgetResult matchesBudget(Pattern texture,int[] captured,int width,int height,int left,int top,long requestedBudget) {
        long ceiling=texture==null?0:4L*(texture.width-1)*(texture.height-1);
        long budget=Math.min(Math.max(0,requestedBudget),ceiling), visits=0;
        if(texture==null||!valid(captured,width,height)
                ||left < -1||left > width||top < -1||top > height)
            return new BudgetResult("UNAVAILABLE",0,budget,0,0,0);
        java.util.ArrayList<Alignment> ranked=new java.util.ArrayList<>();
        for(int dy:SHIFTS){int y=top+dy;if(y<0||y+texture.height>height)continue;
            for(int dx:SHIFTS){int x=left+dx;if(x<0||x+texture.width>width)continue;
                for(int fy:PHASES)for(int fx:PHASES){int at=y*width+x;
                    int score=probeError(texture,captured,width,at,fx,fy);
                    if(score>=0)ranked.add(new Alignment(at,fx,fy,score));
                }
            }
        }
        ranked.sort(java.util.Comparator.comparingInt(a->a.error));
        int survivors=ranked.size(), scans=0,witnesses=0;
        boolean[] removed=new boolean[survivors];
        for(int i=0;i<survivors;i++){
            if(removed[i])continue;
            Alignment a=ranked.get(i);scans++;int witness=-1;
            scan:for(int y=0;y<texture.height-1;y++)for(int x=0;x<texture.width-1;x++){
                if(visits>=budget)return new BudgetResult("UNKNOWN_BUDGET",visits,budget,survivors,scans,witnesses);
                visits++;int p=y*texture.width+x,q=a.start+y*width+x;
                if(opaque(texture.pixels,p,texture.width)&&pixelError(texture,p,captured[q],a.fx,a.fy)<0){witness=p;break scan;}
            }
            if(witness<0)return new BudgetResult("MATCH",visits,budget,survivors,scans,witnesses);
            removed[i]=true;witnesses++;
            for(int j=i+1;j<survivors;j++){
                if(removed[j])continue;
                if(visits>=budget)return new BudgetResult("UNKNOWN_BUDGET",visits,budget,survivors,scans,witnesses);
                visits++;Alignment other=ranked.get(j);
                int q=other.start+(witness/texture.width)*width+witness%texture.width;
                if(pixelError(texture,witness,captured[q],other.fx,other.fy)<0)removed[j]=true;
            }
        }
        return new BudgetResult("MISMATCH",visits,budget,survivors,scans,witnesses);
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

    private static int probeError(Pattern t, int[] image, int stride, int start, int fx, int fy) {
        // Interior detail can rank a shifted edge ahead of the correct phase.
        // These opaque blocks are also required by matchesAll: reject only
        // impossible alignments, without changing the surviving ranking scores.
        for (int p : t.edges) {
            int q = start + (p / t.width) * stride + (p % t.width);
            if (pixelError(t, p, image[q], fx, fy) < 0) return -1;
        }
        int sum = 0;
        for (int p : t.probes) {
            int q = start + (p / t.width) * stride + (p % t.width);
            int error = pixelError(t, p, image[q], fx, fy);
            if (error < 0) return -1;
            sum += error;
        }
        return sum;
    }

    private static boolean matchesAll(Pattern t, int[] image, int stride, Alignment alignment) {
        // An early match on the arrows/background is insufficient. Check every opaque
        // neighbourhood, including the actual lettering and the distance for this revision.
        for (int y = 0; y < t.height - 1; y++) {
            int p = y * t.width, q = alignment.start + y * stride;
            for (int x = 0; x < t.width - 1; x++, p++, q++) {
                if (opaque(t.pixels, p, t.width) && pixelError(t, p, image[q], alignment.fx, alignment.fy) < 0) return false;
            }
        }
        return true;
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

    private StockTurnPixelMatcherWitness() {}
}
