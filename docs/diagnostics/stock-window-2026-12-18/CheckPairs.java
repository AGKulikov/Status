// SPDX-License-Identifier: GPL-3.0-or-later
package ru.natro.navigation;
import java.io.*;
import java.util.*;
/** Independent feasibility count for the geometry sent to the native selector. */
public class CheckPairs {
    record Slot(float l, float t, float r, float b, float y) {
        boolean hits(Slot s) {
            return l < s.r && r > s.l && t < s.b && b > s.t;
        }
    }
    static Slot[] read(DataInputStream input) throws IOException {
        Slot[] row = new Slot[input.readUnsignedByte()];
        for (int j = 0; j < row.length; j++) {
            int leg = input.readUnsignedByte();
            input.readUnsignedByte();
            float l = input.readFloat(), t = input.readFloat(), r = input.readFloat(), b = input.readFloat();
            int gap = leg == 2 || leg == 3 || leg == 4 || leg == 7 ? 22 : 16;
            if (leg == 0 || leg == 3 || leg == 5)
                l -= gap;
            if (leg == 1 || leg == 4 || leg == 6)
                r += gap;
            if (leg == 5 || leg == 6 || leg == 7)
                t -= gap;
            if (leg == 0 || leg == 1 || leg == 2)
                b += gap;
            row[j] = new Slot(l, t, r, b, leg < 3 ? b : leg < 5 ? (t + b) * .5f : t);
        }
        return row;
    }
    public static void main(String[] args) throws Exception {
        int[][] stats = new int[4][4];
        try (DataInputStream input =
                 new DataInputStream(new BufferedInputStream(new FileInputStream(args[0])))) {
            for (int m; (m = input.read()) >= 0;) {
                input.skipNBytes(5);
                Slot[] a = read(input), b = read(input);
                boolean clear = false, order = false, valid = false;
                for (Slot p : a)
                    for (Slot q : b) {
                        boolean ok = !p.hits(q), ranked = p.y >= q.y;
                        clear |= ok;
                        order |= ranked;
                        valid |= ok && ranked;
                    }
                stats[m][valid ? 0 : !clear ? 1 : !order ? 2 : 3]++;
            }
        }
        for (int i = 0; i < 4; i++)
            System.out.println(
                i + " valid, overlapping all, inverted only, mixed: " + Arrays.toString(stats[i]));
    }
}
