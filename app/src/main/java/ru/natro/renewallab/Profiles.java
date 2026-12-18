package ru.natro.renewallab;

import java.io.ByteArrayOutputStream;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

/** Diagnostic metadata only. Never use XML dates as proof of a valid signature or installation. */
final class Profiles {
    private static final int MIB = 1024 * 1024;
    private static final String HELPER = "ru.natro.kx11ancshelper";
    private static final String STORE = "com.SideStore.SideStore";
    static final String TEST = "ru.natro.installtest";
    private static final Pattern TEAM = Pattern.compile("[A-Z0-9]{10}");
    private static final DateTimeFormatter DATE = DateTimeFormatter
            .ofPattern("uuuu-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter DISPLAY =
            DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm:ss 'UTC'", Locale.ROOT);

    private Profiles() {}

    static final class Report {
        final boolean complete;
        final String text;
        final List<Entry> entries;
        Report(boolean complete, String text) { this(complete, text, Collections.emptyList()); }
        Report(boolean complete, String text, List<Entry> entries) {
            this.complete = complete;
            this.text = text;
            this.entries = Collections.unmodifiableList(entries);
        }
    }

    /** Keep data integrity separate from the localized message. */
    static Report inspect(List<byte[]> profiles) {
        return inspect(profiles, false);
    }

    /** Full CopyAll inventory is opt-in. The legacy panel still reads only known labels. */
    static Report inspectAll(List<byte[]> profiles) {
        return inspect(profiles, true);
    }

    private static Report inspect(List<byte[]> profiles, boolean all) {
        if (profiles == null || profiles.size() > 128) return new Report(false,"Список профилей не прочитан");
        List<Entry> entries = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        boolean incomplete = false;
        long total = 0;
        for (byte[] data : profiles) {
            if (data == null || data.length == 0 || data.length > 2 * MIB) {
                incomplete = true;
                continue;
            }
            if ((total += data.length) > 16 * MIB) {
                incomplete = true;
                break;
            }
            try {
                Fields f = Fields.parse(data);
                require(f.app != null && !f.app.isEmpty());
                String label;
                if (all) {
                    require(f.app.length() > 11 && f.app.charAt(10) == '.'
                            && TEAM.matcher(f.app.substring(0, 10)).matches());
                    String bundle = f.app.substring(11);
                    if (bundle.equals("*") || (bundle.endsWith(".*")
                            && wellFormed(bundle.substring(0, bundle.length() - 1) + "x"))) continue;
                    require(wellFormed(bundle));
                    if (!validBundle(bundle) || f.nonDevelopment || f.team == null) continue;
                    require(TEAM.matcher(f.team).matches());
                    label = "Профиль";
                } else {
                    label = label(f.app, f.team);
                    if (label == null) continue;
                }
                require(f.expiry != null && f.expiry.length() == 20);
                LocalDateTime expiry = LocalDateTime.parse(f.expiry, DATE);
                require(expiry.getYear() > 0);
                boolean retain = all || isTest(f.app.substring(11));
                // Hash the unmodified CMS bytes. Two different envelopes can have the
                // same UUID and date. Never collapse different candidate fingerprints.
                String fingerprint = retain ? digest(data) : "";
                String identity = retain ? fingerprint : f.app + "/" + f.expiry + "/" + f.uuid;
                if (seen.add(identity)) entries.add(new Entry(label, expiry, retain ? f.app : "",
                        retain && f.team != null ? f.team : "", fingerprint));
            } catch (Exception ignored) {
                // Parser exceptions may contain device or account data.
                incomplete = true;
            }
        }
        if (all) {
            // Display target details only after joining with the scoped Lookup.
            return new Report(!incomplete, incomplete ? "Часть профилей не прочитана" :
                    "Профилей для сверки • " + entries.size(), entries);
        }
        if (entries.isEmpty()) {
            return new Report(!incomplete, incomplete ? "Не удалось проверить все профили" : "Профили Natro и SideStore не найдены");
        }
        Collections.sort(entries);
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < entries.size(); i++) {
            Entry e = entries.get(i);
            if (i > 0) result.append('\n');
            result.append(e.label).append(" · ").append(DISPLAY.format(e.expiry));
            if ((i > 0 && e.label.equals(entries.get(i - 1).label))
                    || (i + 1 < entries.size() && e.label.equals(entries.get(i + 1).label))) {
                result.append(" · несколько профилей");
            }
        }
        if (incomplete) result.append("\nЧасть данных не прочитана");
        return new Report(!incomplete, result.toString(), entries);
    }

    static boolean isTest(String bundle) {
        return bundle.equals(TEST) || (bundle.startsWith(TEST + ".")
                && TEAM.matcher(bundle.substring(TEST.length() + 1)).matches());
    }

    private static boolean wellFormed(String id) {
        if (id == null || id.length() < 3 || id.length() > 255 || id.indexOf('.') < 0) return false;
        int length = 0;
        for (int i = 0; i < id.length(); ++i) {
            char c = id.charAt(i);
            if (c == '.') {
                if (length == 0) return false;
                length = 0;
            } else {
                if (!(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z'
                        || c >= '0' && c <= '9' || c == '-') || ++length > 63) return false;
            }
        }
        return length > 0;
    }

    static boolean validBundle(String id) {
        return wellFormed(id) && !id.equalsIgnoreCase("com.apple")
                && !id.regionMatches(true, 0, "com.apple.", 0, 10);
    }

    static String digest(byte[] raw) throws java.security.NoSuchAlgorithmException {
        byte[] sum = java.security.MessageDigest.getInstance("SHA-256").digest(raw);
        String hex = "0123456789ABCDEF";
        StringBuilder out = new StringBuilder(64);
        for (byte b : sum) out.append(hex.charAt((b & 255) >>> 4)).append(hex.charAt(b & 15));
        return out.toString();
    }

    static final class Entry implements Comparable<Entry> {
        final String label;
        final LocalDateTime expiry;
        final String appId, team, digest;
        Entry(String label, LocalDateTime expiry, String appId, String team, String digest) {
            this.label = label;
            this.expiry = expiry;
            this.appId = appId;
            this.team = team;
            this.digest = digest;
        }
        boolean isTest() {
            return digest != null && !digest.isEmpty() && appId != null && appId.length() > 11
                    && appId.charAt(10) == '.' && TEAM.matcher(appId.substring(0, 10)).matches()
                    && Profiles.isTest(bundle())
                    && (bundle().equals(TEST) || bundle().equals(TEST + "." + team));
        }
        String bundle() { return appId.substring(11); }
        @Override public int compareTo(Entry other) {
            return label.equals(other.label) ? expiry.compareTo(other.expiry) : label.compareTo(other.label);
        }
    }

    // Match whole identifiers only. Legacy App ID prefixes can differ from Team ID.
    private static String label(String id, String team) {
        if (id == null || id.length() < 12 || id.charAt(10) != '.') return null;
        String prefix = id.substring(0, 10);
        if (!TEAM.matcher(prefix).matches()) return null;
        if (team == null) team = prefix;
        if (!TEAM.matcher(team).matches()) return null;
        String bundle = id.substring(11);
        String suffix = "." + team;
        if (bundle.equals(HELPER)) return "Helper";
        if (bundle.equals(HELPER + suffix)) return "Helper с суффиксом";
        if (bundle.equals(STORE)) return "SideStore";
        if (bundle.equals(STORE + suffix)) return "SideStore с суффиксом";
        if (bundle.equals(TEST)) return "Natro Test";
        if (bundle.equals(TEST + suffix)) return "Natro Test с суффиксом";
        String live = extension(bundle, HELPER, ".liveactivity", suffix, "Live Activity");
        if (live != null) return live;
        String widget = extension(bundle, STORE, ".AltWidget", suffix, "SideStore AltWidget");
        if (widget != null) return widget;
        return extension(bundle, STORE, ".SideBackup", suffix, "SideStore SideBackup");
    }

    // A re-signed extension may carry the same team's suffix on its parent, itself or both.
    private static String extension(String bundle, String parent, String name, String suffix, String label) {
        if (bundle.equals(parent + name)) return label;
        if (bundle.equals(parent + suffix + name)
                || bundle.equals(parent + suffix + name + suffix)
                || bundle.equals(parent + name + suffix)) return label + " с суффиксом";
        return null;
    }

    private static void require(boolean ok) {
        if (!ok) throw new IllegalArgumentException();
    }

    private static final class Fields extends DefaultHandler {
        private static final Pattern PLIST_DTD = Pattern.compile(
                "<!DOCTYPE\\s+plist\\s+PUBLIC\\s+\"-//Apple//DTD PLIST 1\\.0//EN\"\\s+"
                + "\"https?://www\\.apple\\.com/DTDs/PropertyList-1\\.0\\.dtd\"\\s*>");
        private final String[] tags = new String[32];
        private final String[] keys = new String[32];
        private final Set<String> top = new HashSet<>(), entitlements = new HashSet<>();
        private final StringBuilder text = new StringBuilder();
        private int depth, nodes;
        private boolean dict;
        boolean nonDevelopment;
        String app, team, expiry, uuid;

        static Fields parse(byte[] data) throws Exception {
            byte[] body = data[0] == 0x30 ? new Cms(data).payload() : data;
            String xml = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(body)).toString();
            if (xml.startsWith("\ufeff")) xml = xml.substring(1);
            // Never hand a DTD or entity declaration to the Android or JVM XML parser.
            xml = PLIST_DTD.matcher(xml).replaceFirst("");
            require(!xml.contains("<!") && xml.indexOf('\u0000') < 0);
            Fields fields = new Fields();
            SAXParserFactory.newInstance().newSAXParser().parse(new InputSource(new StringReader(xml)), fields);
            require(fields.dict && fields.depth == 0);
            return fields;
        }

        @Override public InputSource resolveEntity(String publicId, String systemId) throws SAXException {
            throw new SAXException();
        }

        @Override public void startElement(String uri, String local, String name, Attributes attrs) {
            require(++nodes <= 8192 && depth < tags.length);
            if (depth == 0) {
                require("plist".equals(name));
            } else if (depth == 1) {
                require(!dict && "dict".equals(name));
                dict = true;
            } else {
                String parent = tags[depth - 1];
                String key = keys[depth - 1];
                if ("dict".equals(parent)) require((key == null) == "key".equals(name));
                else require("array".equals(parent) && !"key".equals(name));
                if (depth == 2 && "Entitlements".equals(key)) require("dict".equals(name));
            }
            tags[depth++] = name;
            text.setLength(0);
        }

        @Override public void characters(char[] buf, int start, int n) {
            if (depth < 3) return;
            String tag = tags[depth - 1];
            // Do not retain certificates, device lists, names or other long strings.
            if ("key".equals(tag) || (depth == 3 && ("ExpirationDate".equals(keys[1])
                    || "UUID".equals(keys[1]))) || (depth == 4 && "Entitlements".equals(keys[1])
                    && ("application-identifier".equals(keys[2])
                    || "com.apple.developer.team-identifier".equals(keys[2])))) {
                require(text.length() + n <= 512);
                text.append(buf, start, n);
            }
        }

        @Override public void endElement(String uri, String local, String name) {
            int at = --depth;
            if ("dict".equals(name)) require(keys[at] == null);
            if (at < 2 || !"dict".equals(tags[at - 1])) return;
            if ("key".equals(name)) {
                String key = text.toString();
                if (at == 2) require(top.add(key));
                if (at == 3 && "Entitlements".equals(keys[1])) require(entitlements.add(key));
                keys[at - 1] = key;
                return;
            }
            String key = keys[at - 1];
            if (at == 2 && "ExpirationDate".equals(key)) expiry = value(name, "date");
            if (at == 2 && "UUID".equals(key)) uuid = value(name, "string");
            if (at == 3 && "Entitlements".equals(keys[1])) {
                if ("application-identifier".equals(key)) app = value(name, "string");
                if ("com.apple.developer.team-identifier".equals(key)) team = value(name, "string");
                if ("get-task-allow".equals(key) && !"true".equals(name)) nonDevelopment = true;
                if ("beta-reports-active".equals(key) && "true".equals(name)) nonDevelopment = true;
            }
            keys[at - 1] = null;
        }

        private String value(String name, String expected) {
            require(expected.equals(name));
            return text.toString();
        }
    }

    // RFC 5652 sections 3 and 5. Extract only id-signedData / id-data eContent.
    // Supports definite DER and streaming BER. Certificates and signatures stay opaque.
    private static final class Cms {
        private final byte[] raw;
        private int pos, nodes;
        Cms(byte[] raw) { this.raw = raw; }

        byte[] payload() {
            int outer = open(0x30);
            oid(2);
            int wrapper = open(0xa0);
            int signed = open(0x30);
            skip(2, 0); // version
            skip(0x31, 0); // digestAlgorithms
            int content = open(0x30);
            oid(1);
            int explicit = open(0xa0);
            ByteArrayOutputStream xml = new ByteArrayOutputStream();
            octets(xml, 0);
            close(explicit);
            close(content);
            if (peek() == 0xa0) skip(0xa0, 0);
            if (peek() == 0xa1) skip(0xa1, 0);
            skip(0x31, 0); // signerInfos
            close(signed);
            close(wrapper);
            close(outer);
            require(pos == raw.length);
            return xml.toByteArray();
        }

        private int peek() { require(pos < raw.length); return raw[pos] & 255; }
        private int next() { int b = peek(); pos++; return b; }

        private int open(int tag) {
            require(++nodes <= 4096 && next() == tag && tag != 0);
            int n = next();
            if (n == 128) {
                require((tag & 32) != 0);
                return -1;
            }
            if (n > 128) {
                int count = n - 128;
                require(count <= 4);
                n = 0;
                for (int i = 0; i < count; i++) n = (n << 8) | next();
            }
            require(n >= 0 && n <= raw.length - pos);
            return pos + n;
        }

        private boolean more(int end) { return end < 0 ? peek() != 0 : pos < end; }
        private void close(int end) {
            if (end < 0) require(next() == 0 && next() == 0);
            else require(pos == end);
        }

        private void skip(int tag, int level) {
            require(level < 16);
            int end = open(tag);
            if (end >= 0) pos = end;
            else while (more(end)) skip(peek(), level + 1);
            close(end);
        }

        private void oid(int last) {
            int end = open(6);
            for (int b : new int[] {42, 134, 72, 134, 247, 13, 1, 7, last}) require(next() == b);
            close(end);
        }

        private void octets(ByteArrayOutputStream xml, int level) {
            require(level < 16);
            if (peek() == 4) {
                int end = open(4);
                xml.write(raw, pos, end - pos);
                pos = end;
            } else {
                int end = open(0x24);
                while (more(end)) octets(xml, level + 1);
                close(end);
            }
        }
    }
}
