package ru.natro.renewallab;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Synthetic plist/Lookup fixtures, no credentials or live calls. */
public final class BatchInventoryTest {
    private static final String TEAM = "ABCDEF1234", OTHER = "1234ZYXWVU";
    private static final String HOST = "org.sample.Tool." + TEAM;
    private static final String PLUGIN = "org.sample.Tool.Widget." + TEAM;
    private static final String STANDALONE = "io.other.app";
    private static final String DAY = "2026-12-23T22:05:09Z";
    private static final String OLD = "2026-12-22T22:05:09Z";
    private static int checks;

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("BatchInventory check " + (checks + 1));
        checks++;
    }
    private static byte[] blob(String bundle, String prefix, String team, String date, String uuid) {
        return ("<plist><dict><key>UUID</key><string>" + uuid + "</string>"
                + "<key>Entitlements</key><dict><key>application-identifier</key><string>"
                + prefix + "." + bundle + "</string><key>com.apple.developer.team-identifier</key>"
                + "<string>" + team + "</string><key>get-task-allow</key><true/></dict>"
                + "<key>ExpirationDate</key><date>" + date + "</date></dict></plist>")
                .getBytes(StandardCharsets.UTF_8);
    }
    private static byte[] profile(String bundle) { return blob(bundle, TEAM, TEAM, DAY, "private"); }
    private static String row(String bundle, String parent) {
        return "\n" + bundle + "\t" + TEAM + "." + bundle + "\t" + TEAM + "\t1.4.1\t56\t" + parent;
    }
    private static Profiles.Report read(byte[]... raw) { return Profiles.inspectAll(Arrays.asList(raw)); }
    private static BatchInventory join(String wire, byte[]... raw) { return BatchInventory.from(read(raw), wire); }
    private static String chars(int size) { return String.join("", Collections.nCopies(size, "a")); }

    public static void main(String[] args) throws Exception {
        String max = chars(63) + "." + chars(63) + "." + chars(63) + "." + chars(63);
        for (String good : new String[]{"a.b", "a-b.2", "Com.AppleWatch.app", max, HOST, PLUGIN})
            check(BatchInventory.validBundle(good));
        for (String bad : new String[]{null, "", "*", "a", "a.", "b..c", ".b.c", "a.b.",
                "a.*", "test.a_b", "а.б", "a.b\r", "x.y\t", "com.apple", "coM.APple.TeSt",
                chars(64) + ".b", max + ".c", "aa.b\norg.example"})
            check(!BatchInventory.validBundle(bad));

        byte[] host = profile(HOST), child = profile(PLUGIN), other = profile(STANDALONE);
        byte[] old = blob(HOST, TEAM, TEAM, OLD, "private2");
        byte[] test = profile(Profiles.TEST);
        String hostRow = row(HOST, ""), childRow = row(PLUGIN, HOST), otherRow = row(STANDALONE, "");
        String installed = "ALL" + hostRow + childRow + otherRow;
        byte[] release = new String(profile("com.example.store"), StandardCharsets.UTF_8)
                .replace("<true/>", "<false/>").getBytes(StandardCharsets.UTF_8);
        Profiles.Report group = read(test, host, host, old, child, other, profile("*"),
                profile("com.side.*"), profile("Com.Apple.System"), release);
        check(group.complete && group.entries.size() == 5);
        check(!group.text.contains(TEAM) && !group.text.contains(HOST));
        check(BatchInventory.targets(group).equals("@all\n" + STANDALONE + "\n" + HOST + "\n" + PLUGIN
                + "\n" + Profiles.TEST));
        check(Profiles.inspect(Arrays.asList(host, child, other)).entries.isEmpty());
        check(Inventory.targets(group).equals(Profiles.TEST));
        for (Profiles.Entry e : group.entries)
            check(e.isTest() == e.bundle().equals(Profiles.TEST));
        check(!new Profiles.Entry("Natro Test", null, TEAM + "." + HOST, TEAM, "fake").isTest());
        check(new Profiles.Entry("Fake", null, TEAM + "." + Profiles.TEST, TEAM, "fake").isTest());

        BatchInventory good = BatchInventory.from(group, installed);
        check(good.complete && good.eligible.size() == 3 && good.eligible.get(0).bundle().equals(PLUGIN));
        check(good.latest(Profiles.TEST) == null && good.latest(HOST).digest.equals(Profiles.digest(host)));
        check(good.identity(HOST).equals(hostRow.substring(1)) && good.parent(PLUGIN).equals(HOST));
        check(good.parent(HOST).isEmpty() && good.identity("not.on.phone").isEmpty());
        check(!good.hasUnresolvedChildren(HOST) && !good.hasUnresolvedChildren(STANDALONE));
        check(good.display().contains("24.12.2026 01:05:09 МСК") && good.display().contains("пропуск"));
        for (String secret : new String[]{TEAM, Profiles.digest(host), "private", HOST, "\t"})
            check(!good.display().contains(secret));
        check(BatchInventory.label(good.latest(PLUGIN)).equals("org.sample.Tool.Widget"));
        check(BatchInventory.label(read(profile(max)).entries.get(0)).length() <= 48);
        check(!BatchInventory.label(read(profile("io." + chars(50))).entries.get(0)).contains(chars(24)));
        check(!join(installed.replace("1.4.1", "1.4.2"), host, child, other)
                .identity(HOST).equals(good.identity(HOST)));

        BatchInventory missing = join("ALL" + hostRow, host, child);
        check(missing.complete && missing.hasUnresolvedChildren(HOST) && missing.latest(PLUGIN) == null);
        BatchInventory unknown = join("ALL" + hostRow + "!plugins" + otherRow, host, other);
        check(unknown.complete && unknown.eligible.size() == 2);
        check(unknown.latest(HOST) != null && unknown.parent(HOST).isEmpty());
        check(unknown.hasUnresolvedChildren(HOST) && !unknown.hasUnresolvedChildren(STANDALONE));
        check(!unknown.identity(HOST).equals(good.identity(HOST)));
        check(unknown.identity(STANDALONE).equals(good.identity(STANDALONE)));
        check(unknown.display().contains("не удалось подтвердить все расширения")
                && !unknown.display().contains("!plugins") && !unknown.display().contains(TEAM));
        BatchInventory incomplete = join("ALL" + hostRow + "!plugins" + childRow, host, child);
        check(incomplete.hasUnresolvedChildren(HOST) && incomplete.latest(PLUGIN) == null);
        check(join("ALL" + hostRow + childRow, host, blob(PLUGIN, OTHER, OTHER, DAY, "a"))
                .hasUnresolvedChildren(HOST));
        check(!join("ALL" + hostRow, host, blob(PLUGIN, OTHER, OTHER, DAY, "a")).hasUnresolvedChildren(HOST));
        check(join("ALL" + childRow, host, child).eligible.isEmpty());
        check(join("ALL" + childRow + otherRow, host, child, other).eligible.size() == 1);
        check(join("ALL" + hostRow + row(PLUGIN, STANDALONE) + otherRow, host, child, other)
                .latest(PLUGIN) == null);
        String loose = "org.sample.Tool.Other";
        check(join("ALL" + hostRow + row(loose, HOST), host, profile(loose)).latest(loose) != null);
        check(join("ALL" + hostRow + row(loose, ""), host, profile(loose)).parent(loose).isEmpty());
        String separate = "org.sample.Tools.Widget";
        check(!join("ALL" + hostRow, host, profile(separate)).hasUnresolvedChildren(HOST));
        String wrongTeam = childRow.replace("\t" + TEAM + "\t", "\t" + OTHER + "\t");
        check(join("ALL" + hostRow + wrongTeam, host, child, old).hasUnresolvedChildren(HOST));
        check(join("ALL" + hostRow + childRow.replace("\t56\t", "\t\t"), host, child)
                .hasUnresolvedChildren(HOST));
        check(join("ALL" + hostRow, host, blob(HOST, TEAM, TEAM, DAY, "collision")).eligible.isEmpty());
        check(join("ALL" + hostRow, host, old, blob(HOST, TEAM, TEAM, OLD, "duplicateOld"))
                .latest(HOST).digest.equals(Profiles.digest(host)));
        check(join("ALL" + hostRow, host, blob(HOST, OTHER, TEAM, OLD, "legacy")).eligible.isEmpty());
        check(join("ALL" + hostRow, host, blob(HOST, OTHER, OTHER, OLD, "foreign")).eligible.isEmpty());
        String legacy = hostRow.replace("\t" + TEAM + ".", "\t" + OTHER + ".");
        check(join("ALL" + legacy, blob(HOST, OTHER, TEAM, DAY, "legacy")).eligible.size() == 1);

        for (String bad : new String[]{null, "", "OK", "BAD", "DENIED", "TIMEOUT", "UNAVAILABLE", "ALL\n",
                "ALL" + hostRow + hostRow, "ALL" + hostRow + otherRow, "ALL" + row(HOST, HOST),
                "ALL" + hostRow + "\t", "ALL" + hostRow + "!plugins!", "ALL" + hostRow.replace("56", "56\r"),
                "ALL" + hostRow.replace("1.4.1", chars(33)), "ALL" + row("com.apple.x", ""),
                "ALL" + hostRow.replace("\t" + TEAM + ".", "\tBAD."), chars(131073)}) {
            BatchInventory rejected = join(bad, host);
            check(!rejected.complete && rejected.eligible.isEmpty() && rejected.latest(HOST) == null
                    && !rejected.display().contains(TEAM));
        }
        for (byte[] bad : new byte[][]{null, new byte[0], {1, 2}, profile("a.*.foo"), profile("org..app"),
                blob(HOST, TEAM, TEAM, "invalid", "bad"), blob(HOST, "bad", TEAM, DAY, "bad")}) {
            Profiles.Report partial = read(host, bad);
            check(!partial.complete && BatchInventory.targets(partial).isEmpty()
                    && !BatchInventory.from(partial, "ALL" + hostRow).complete);
        }
        check(BatchInventory.targets(read(profile("foo.*"), profile("*"))).isEmpty());
        check(join("ALL").complete && join("ALL").eligible.isEmpty());
        List<byte[]> many = new ArrayList<>();
        for (int i = 0; i < 128; ++i) many.add(profile("io.example.app" + i));
        check(BatchInventory.targets(Profiles.inspectAll(many)).split("\n").length == 129);
        many.add(host);
        check(BatchInventory.targets(Profiles.inspectAll(many)).isEmpty());
        System.out.println("BatchInventory: " + checks + " checks");
    }
}
