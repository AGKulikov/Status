/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.backup;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/** Bounded strict syntax check before Android's permissive org.json decoder is allowed to run. */
public final class BackupJson {
    private final String text; private int index, values;
    interface StringMapper { String map(String field,String value) throws IOException; }
    private final StringMapper mapper;
    private StringBuilder output;
    private int copiedThrough;

    private BackupJson(String text, StringMapper mapper) { this.text = text; this.mapper = mapper; }
    public static void validate(String text) throws IOException {
        mapStrings(text, null);
    }

    // Rewrite only matching value tokens. Parsing a document through JSONObject.toString()
    // would also round unrelated large numbers and change unknown fields in newer formats.
    static String mapStrings(String text, StringMapper mapper) throws IOException {
        return process(text, mapper, null);
    }

    /** Only insert missing fields. Existing numbers, strings, member order and arrays stay intact. */
    static String fillMissing(String text, Object previous) throws IOException {
        return process(text, null, previous);
    }

    private static String process(String text, StringMapper mapper, Object previous) throws IOException {
        if (text == null || text.length() > 16 * 1024 * 1024) throw new IOException("JSON size limit");
        BackupJson parser = new BackupJson(text, mapper); parser.value(0, "", previous); parser.space();
        if (parser.index != text.length()) throw new IOException("Trailing JSON data");
        return parser.output == null ? text : parser.output.append(text, parser.copiedThrough, text.length()).toString();
    }
    private void space() { while (index < text.length() && " \r\n\t".indexOf(text.charAt(index)) >= 0) index++; }
    private char peek() throws IOException { space(); if (index >= text.length()) throw new IOException("Truncated JSON"); return text.charAt(index); }
    private void take(char expected) throws IOException { if (peek() != expected) throw new IOException("Invalid JSON token"); index++; }
    private void insertDefaults(JSONObject previous, Set<String> keys) {
        if (previous == null) return;
        boolean comma = !keys.isEmpty();
        java.util.Iterator<String> names = previous.keys();
        while (names.hasNext()) {
            String key = names.next();
            if (keys.contains(key)) continue;
            if (output == null) output = new StringBuilder();
            output.append(text, copiedThrough, index);
            copiedThrough = index;
            if (comma) output.append(',');
            comma = true;
            Object value = previous.opt(key);
            output.append(JSONObject.quote(key)).append(':');
            output.append(value instanceof String ? JSONObject.quote((String)value) : String.valueOf(value));
        }
    }
    private void value(int depth, String field, Object previous) throws IOException {
        if (depth > 64 || ++values > 500000) throw new IOException("JSON complexity limit");
        char next = peek();
        if (next == '{') {
            index++; Set<String> keys = new HashSet<>();
            JSONObject old = previous instanceof JSONObject ? (JSONObject)previous : null;
            if (peek() == '}') { insertDefaults(old, keys); index++; return; }
            for (;;) {
                String key = string(); if (!keys.add(key)) throw new IOException("Duplicate JSON key");
                take(':'); value(depth + 1, key, old == null ? null : old.opt(key)); next = peek();
                if (next == '}') { insertDefaults(old, keys); index++; return; }
                index++;
                if (next != ',') throw new IOException("Invalid JSON object");
            }
        } else if (next == '[') {
            index++; if (peek() == ']') { index++; return; }
            JSONArray old = previous instanceof JSONArray ? (JSONArray)previous : null;
            for (int item = 0;;item++) {
                value(depth + 1, field, old == null ? null : old.opt(item));
                next = peek(); index++; if (next == ']') return;
                if (next != ',') throw new IOException("Invalid JSON array"); }
        } else if (next == '"') {
            int start = index;
            String original = string();
            if (mapper != null) {
                String updated = mapper.map(field, original);
                if (!original.equals(updated)) {
                    if (output == null) output = new StringBuilder();
                    output.append(text, copiedThrough, start).append(JSONObject.quote(updated));
                    copiedThrough = index;
                }
            }
        }
        else if (text.startsWith("true", index)) index += 4;
        else if (text.startsWith("false", index)) index += 5;
        else if (text.startsWith("null", index)) index += 4;
        else {
            int start = index;
            while (index < text.length() && "-+0123456789.eE".indexOf(text.charAt(index)) >= 0) index++;
            String number = text.substring(start, index);
            if (number.length() > 128 || !number.matches("-?(0|[1-9][0-9]*)(\\.[0-9]+)?([eE][+-]?[0-9]+)?"))
                throw new IOException("Invalid JSON number");
        }
    }
    private String string() throws IOException {
        take('"'); int start = index - 1; boolean escaped = false;
        while (index < text.length()) {
            char value = text.charAt(index++);
            if (value < 32) throw new IOException("Control character in JSON");
            if (escaped) {
                if (value == 'u') { for (int digit = 0; digit < 4; digit++) {
                    if (index >= text.length() || Character.digit(text.charAt(index++), 16) < 0)
                        throw new IOException("Invalid JSON escape");
                } } else if ("\"\\/bfnrt".indexOf(value) < 0) throw new IOException("Invalid JSON escape");
                escaped = false;
            } else if (value == '\\') escaped = true;
            else if (value == '"') {
                try { return new JSONArray("[" + text.substring(start, index) + "]").getString(0); }
                catch (org.json.JSONException invalid) { throw new IOException(invalid); }
            }
        }
        throw new IOException("Unterminated JSON string");
    }
}
