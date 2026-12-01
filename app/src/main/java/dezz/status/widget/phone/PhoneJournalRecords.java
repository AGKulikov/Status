/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Validated disk/live merge. Sequence orders one session; wall clocks never reorder reboots. */
final class PhoneJournalRecords {
    private static final String STAMP = "[0-9]{4}-[0-9]{2}-[0-9]{2} [0-9]{2}:[0-9]{2}:[0-9]{2}\\.[0-9]{3}";
    private static final Pattern MODERN = Pattern.compile("^" + STAMP
            + "  \\[s=([0-9a-f]+-[0-9a-f]+) #([0-9]+)(?: elapsed_ms=[0-9]+)?\\]  \\[[^\\]\\r\\n]*\\]  .*$");
    private static final Pattern LEGACY = Pattern.compile("^" + STAMP
            + "  \\[[A-Za-z0-9_-]{1,80}\\]  .*$");
    private PhoneJournalRecords() {}

    static final class MergeResult {
        final List<String> lines = new ArrayList<>();
        long malformedRecords, duplicateRecords, conflictingRecords;
    }

    static MergeResult merge(List<String> disk, List<String> live, int maximumLines) {
        MergeResult result = new MergeResult();
        // Group order follows first observation on disk, then live. Only a session's own sequence
        // is sorted, including a missing live header before its persisted #2/#3 records.
        Map<String, TreeMap<Long, String>> sessions = new LinkedHashMap<>();
        LinkedHashSet<String> legacy = new LinkedHashSet<>();
        for (List<String> source : java.util.Arrays.asList(disk, live)) {
            for (String line : source) {
                if (line == null || line.indexOf('\0') >= 0 || line.indexOf('\r') >= 0 || line.indexOf('\n') >= 0) {
                    result.malformedRecords++; continue;
                }
                Matcher match = MODERN.matcher(line);
                if (match.matches()) {
                    long sequence;
                    try { sequence = Long.parseLong(match.group(2)); }
                    catch (NumberFormatException malformed) { result.malformedRecords++; continue; }
                    if (sequence < 1) { result.malformedRecords++; continue; }
                    TreeMap<Long, String> records = sessions.get(match.group(1));
                    if (records == null) { records = new TreeMap<>(); sessions.put(match.group(1), records); }
                    String previous = records.put(sequence, line); // Valid live copy takes precedence.
                    if (previous != null) {
                        result.duplicateRecords++;
                        if (!previous.equals(line)) result.conflictingRecords++;
                    }
                } else if (LEGACY.matcher(line).matches()) {
                    if (!legacy.add(line)) result.duplicateRecords++;
                    else {
                        TreeMap<Long, String> records = new TreeMap<>(); records.put(1L, line);
                        sessions.put("legacy:" + legacy.size(), records);
                    }
                } else result.malformedRecords++;
            }
        }
        for (TreeMap<Long, String> records : sessions.values()) result.lines.addAll(records.values());
        int keep = Math.max(1, Math.min(1_600, maximumLines));
        int remove = Math.max(0, result.lines.size() - keep);
        if (remove > 0) result.lines.subList(0, remove).clear();
        return result;
    }
}
