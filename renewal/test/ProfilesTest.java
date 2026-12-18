package ru.natro.renewallab;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;

/** Synthetic profiles only. CMS cases exercise the container, never signature verification. */
public final class ProfilesTest {
    private static final String TEAM = "ABCDE12345";
    private static final String APP = TEAM + ".ru.natro.kx11ancshelper";
    private static final String STORE = TEAM + ".com.SideStore.SideStore";
    private static final String END = "2026-12-22T12:34:56Z";
    private static final String DATE = "22.12.2026 12:34:56 UTC";
    private static final String DTD = "<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\" "
            + "\"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">";
    private static int checks;

    private static void check(boolean valid) {
        if (!valid) throw new AssertionError("Profile check " + (checks + 1));
        checks++;
    }

    private static String profile(String id) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" + DTD + "\n<plist version=\"1.0\"><dict>"
                + "<key>UUID</key><string>PRIVATE</string>"
                + "<key>Name</key><string>not public &amp; private</string>"
                + "<key>DeveloperCertificates</key><array><data>QWI=</data></array>"
                + "<key>ProvisionedDevices</key><array><string>DEVICE</string></array>"
                + "<key>Entitlements</key><dict><key>application-identifier</key><string>" + id
                + "</string><key>get-task-allow</key><true/>"
                + "<key>com.apple.developer.team-identifier</key><string>" + TEAM + "</string></dict>"
                + "<key>ExpirationDate</key><date>" + END + "</date></dict></plist>";
    }

    private static byte[] bytes(String xml) { return xml.getBytes(StandardCharsets.UTF_8); }
    private static String read(byte[]... blobs) { return Profiles.inspect(Arrays.asList(blobs)).text; }
    private static byte[] cat(byte[]... chunks) {
        int n = 0;
        for (byte[] c : chunks) n += c.length;
        byte[] b = new byte[n];
        n = 0;
        for (byte[] c : chunks) { System.arraycopy(c, 0, b, n, c.length); n += c.length; }
        return b;
    }

    private static byte[] node(int tag, byte[]... content) {
        byte[] b = cat(content);
        return cat(b.length < 128 ? new byte[] {(byte) tag, (byte) b.length}
                : new byte[] {(byte) tag, (byte) 130, (byte) (b.length >> 8), (byte) b.length}, b);
    }

    private static byte[] oid(int last) {
        return node(6, new byte[] {42, -122, 72, -122, -9, 13, 1, 7, (byte) last});
    }

    static byte[] cms(byte[] content, boolean stream) {
        byte[] data = stream
                ? cat(new byte[] {0x24, -128}, node(4, Arrays.copyOf(content, 10)),
                      node(4, Arrays.copyOfRange(content, 10, content.length)), new byte[2])
                : node(4, content);
        byte[] s = node(0x30, node(2, new byte[] {1}), node(0x31), node(0x30, oid(1), node(0xa0, data)),
                node(0xa0, bytes(profile(APP + ".liveactivity"))), node(0x31, node(0x30)));
        return stream ? cat(new byte[] {0x30, -128}, oid(2), node(0xa0, s), new byte[2])
                : node(0x30, oid(2), node(0xa0, s));
    }

    public static void main(String[] args) {
        String xml = profile(APP);
        byte[] helper = bytes(xml), der = cms(helper, false), ber = cms(helper, true);
        String one = "Helper · " + DATE;
        check(read(helper).equals(one));
        check(read(der).equals(one));
        check(read(ber).equals(one));
        check(read(helper, helper, der, ber).equals(one));
        check(read(bytes(xml.replace(DTD, ""))).equals(one));
        check(read(bytes(profile(APP + ".liveactivity"))).equals("Live Activity · " + DATE));
        check(read(bytes(profile(APP + "." + TEAM + ".liveactivity"))).equals("Live Activity с суффиксом · " + DATE));
        check(read(bytes(profile(APP + ".liveactivity." + TEAM))).equals("Live Activity с суффиксом · " + DATE));
        check(read(bytes(profile(TEAM + ".ru.natro.installtest"))).equals("Natro Test · " + DATE));
        check(read(bytes(profile(TEAM + ".ru.natro.installtest." + TEAM))).equals("Natro Test с суффиксом · " + DATE));
        check(read(helper, bytes(profile(APP + "." + TEAM))).equals(one + "\nHelper с суффиксом · " + DATE));
        check(read(bytes(profile(APP + "." + TEAM + ".liveactivity." + TEAM))).equals("Live Activity с суффиксом · " + DATE));
        String suffix = "." + TEAM;
        check(read(bytes(profile(STORE))).equals("SideStore · " + DATE));
        check(read(bytes(profile(STORE + suffix))).equals("SideStore с суффиксом · " + DATE));
        for (String name : new String[] {"AltWidget", "SideBackup"}) {
            for (String parent : new String[] {"", suffix}) {
                for (String child : new String[] {"", suffix}) {
                    String id = STORE + parent + "." + name + child;
                    String qualifier = parent.isEmpty() && child.isEmpty() ? "" : " с суффиксом";
                    check(read(cms(bytes(profile(id)), false)).equals("SideStore " + name + qualifier + " · " + DATE));
                }
            }
        }
        String storeXml = profile(STORE + suffix);
        String multiple = read(bytes(storeXml), bytes(storeXml), bytes(storeXml.replace(END, "2026-12-24T01:02:03Z")));
        check(multiple.split("\n").length == 2 && multiple.contains("несколько профилей")
                && multiple.contains(DATE) && multiple.contains("24.12.2026"));
        check(!multiple.contains(TEAM) && !multiple.contains("PRIVATE") && !multiple.contains("com.SideStore"));
        check(read(bytes(storeXml.replace(STORE, "ZYXWV54321.com.SideStore.SideStore")))
                .equals("SideStore с суффиксом · " + DATE));
        String two = read(helper, bytes(xml.replace(END, "2026-12-23T01:02:03Z")));
        check(two.contains("несколько профилей") && two.contains(DATE) && two.contains("23.12.2026"));
        check(read(helper, bytes(xml.replace("PRIVATE", "OTHER"))).contains("несколько профилей"));
        check(!two.contains("DEVICE") && !two.contains("PRIVATE") && !two.contains(TEAM) && !two.contains("natro"));
        for (String id : new String[] {"ru.natro.kx11ancshelper", APP + "2", APP + ".0000000000",
                APP + ".liveactivity.unknown", APP + ".extra", TEAM + ".ru.natro.installtest.tmp",
                APP + suffix + ".liveactivity.0000000000", STORE + ".liveactivity",
                STORE + "2", STORE + ".extra", STORE + ".0000000000", STORE + suffix + suffix,
                STORE + ".AltWidget.More", STORE + ".0000000000.AltWidget" + suffix,
                STORE + suffix + ".SideBackup.0000000000", STORE + ".sidebackup",
                TEAM + ".com.sidestore.sidestore", TEAM + ".com.other.SideStore",
                TEAM + ".com.other", TEAM + ".*"}) {
            check(read(cms(bytes(profile(id)), false)).equals(read()));
        }
        String evil = "<!DOCTYPE plist [<!ENTITY x SYSTEM \"file:///none\">]>";
        for (String malformed : new String[] {xml.replace(DTD, evil).replace(APP, "&x;"),
                xml.replace(DTD, DTD + evil), xml.replace(END, "2026-02-29T00:00:00Z"),
                xml.replace(END, "2026-01-02T03:04:05+01:00"), xml.replace("date>", "string>"),
                xml.replace("<key>ExpirationDate", "<key>ExpirationDate</key><date>" + END + "</date><key>ExpirationDate"),
                xml.replace("<key>application-identifier", "<key>application-identifier</key><string>fake</string><key>application-identifier"),
                xml.replace("</plist>", "</plist>" + xml),
                xml.replace("<array>", String.join("", Collections.nCopies(33, "<array>")))
                .replace("</array>", String.join("", Collections.nCopies(33, "</array>")))}) {
            check(!read(bytes(malformed)).contains("UTC"));
        }
        check(read(Arrays.copyOf(der, der.length - 1)).indexOf("UTC") < 0);
        check(read(Arrays.copyOf(ber, ber.length - 2)).indexOf("UTC") < 0);
        check(read(cat(der, helper)).indexOf("UTC") < 0);
        check(read(cat(new byte[] {48, -124, -1, -1, -1, -1}, der)).indexOf("UTC") < 0);
        check(!read(cat(bytes("garbage"), helper)).contains("UTC"));
        check(!read(new byte[2 * 1024 * 1024 + 1]).contains("UTC"));
        check(!Profiles.inspect(Collections.nCopies(129, helper)).complete);
        check(read(null, new byte[0], der).contains("Часть данных"));
        check(!Profiles.inspect(null).complete);
        check(Profiles.inspect(Collections.emptyList()).complete);
        check(Profiles.inspect(Collections.singletonList(der)).complete);
        check(!Profiles.inspect(Collections.singletonList(bytes("<plist><dict/></plist>"))).complete);
        check(!Profiles.inspect(Arrays.asList(der, bytes("broken"))).complete);
        check(!Profiles.inspect(Collections.singletonList(bytes(xml.replace(END, "bad")))).complete);
        check(Profiles.inspect(Collections.singletonList(bytes(profile(TEAM + ".other.app")))).complete);
        System.out.println("ProfilesTest OK (" + checks + ")");
    }
}
