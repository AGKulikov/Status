/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

/** Exact TSV framing shared by the readable journal and export quality counters. */
final class DiagnosticRecordFormat {
    private DiagnosticRecordFormat() {}

    static String[] fields(String line) {
        if (line == null || line.isEmpty()) return null;
        int tabs = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\t') tabs++;
            else if (c == '\0' || c == '\r' || c == '\n') return null;
        }
        // The writer escapes message tabs. A second header joined to a torn first header
        // otherwise passes split(limit=5), falsely assigning the second event to the first.
        if (tabs != 4) return null;
        String[] fields = line.split("\t", -1);
        if (!nonnegativeLong(fields[0]) || !nonnegativeLong(fields[1])
                || fields[3].isEmpty()) return null;
        String level = fields[2];
        if (!level.equals("DEBUG") && !level.equals("INFO")
                && !level.equals("WARN") && !level.equals("ERROR")) return null;
        return fields;
    }

    static int malformedLines(String text) {
        int count = 0;
        for (String line : text.split("\n")) {
            if (!line.isEmpty() && fields(line) == null) count++;
        }
        return count;
    }

    private static boolean nonnegativeLong(String value) {
        if (value.isEmpty()) return false;
        for (int i = 0; i < value.length(); i++) {
            if (value.charAt(i) < '0' || value.charAt(i) > '9') return false;
        }
        try { return Long.parseLong(value) >= 0; }
        catch (NumberFormatException overflow) { return false; }
    }
}
