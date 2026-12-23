/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.settings;

/** Resolve reviewed fields without opening or parsing assets on the UI thread. */
public final class SettingsEditorCatalog {
    private SettingsEditorCatalog() {}

    public static SettingsSection section(String text, SettingsSection fallback) {
        String label = text == null ? "" : text.trim();
        SettingsSection exact = GeneratedEditorSections.exact(label);
        if (exact != null) return exact;
        // Try the longest valid stable label first. A colon/space may belong to the
        // label itself. Only generate candidates at boundaries, never scan all fields.
        for (int end = Math.min(label.length() - 1, GeneratedEditorSections.MAX_LENGTH); end > 0; --end) {
            char previous = label.charAt(end - 1);
            if (previous != ' ' && previous != ':' && ": ·\n(—–=".indexOf(label.charAt(end)) < 0)
                continue;
            SettingsSection match = GeneratedEditorSections.exact(label.substring(0, end));
            if (match != null) return match;
        }
        return fallback;
    }
}
