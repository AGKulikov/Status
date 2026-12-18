package ru.natro.renewallab;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Join one authenticated CopyAll snapshot to the narrowly filtered installation
 * proxy response. Matching metadata is only a candidate for signed profile checks.
 * Never log wire, identity(), or any map keys.
 */
final class BatchInventory {
    private static final int LIMIT = 128;
    // Reserved parent field for a host whose declared extensions could not be
    // verified. The native side never discloses out-of-scope extension IDs.
    private static final String UNRESOLVED = "!plugins";
    private static final Pattern CODE = Pattern.compile("[A-Z0-9]{10}");
    private static final Pattern VERSION = Pattern.compile("[A-Za-z0-9.+_-]{0,32}");
    private static final Pattern HASH = Pattern.compile("[A-F0-9]{64}");
    private static final Pattern LONG_HEX = Pattern.compile("[a-fA-F0-9]{24,}");

    final boolean complete;
    final List<Profiles.Entry> eligible;
    private final Map<String, Profiles.Entry> selected;
    private final Map<String, App> apps;
    private final Set<String> unresolved;
    private final String summary;

    static boolean validBundle(String id) { return Profiles.validBundle(id); }

    private static boolean validIdentity(String id, String bundle) {
        return id != null && id.length() == 11 + bundle.length()
                && id.endsWith("." + bundle) && CODE.matcher(id.substring(0, 10)).matches();
    }

    /** The exact parent ID, if its own profile exists, is already in this set.
     * Don't probe arbitrary ancestor IDs or issue an unfiltered Lookup. */
    static String targets(Profiles.Report report) {
        if (report == null || !report.complete || report.entries.size() > LIMIT) return "";
        Set<String> ids = new TreeSet<>();
        for (Profiles.Entry e : report.entries) {
            if (e == null || e.appId == null || e.appId.length() < 14 || e.team == null
                    || e.expiry == null || e.digest == null || !HASH.matcher(e.digest).matches()
                    || !CODE.matcher(e.team).matches() || !validBundle(e.bundle())
                    || !validIdentity(e.appId, e.bundle())) return "";
            ids.add(e.bundle());
        }
        return ids.isEmpty() ? "" : "@all\n" + String.join("\n", ids);
    }

    private static final class App {
        final String wire, bundle, id, team, parent;
        final boolean full, unresolved;

        App(String wire, String[] fields) {
            this.wire = wire;
            bundle = fields[0];
            id = fields[1];
            team = fields[2];
            unresolved = UNRESOLVED.equals(fields[5]);
            parent = unresolved ? "" : fields[5];
            full = !id.isEmpty() && !team.isEmpty() && !fields[3].isEmpty() && !fields[4].isEmpty();
        }

        static App parse(String wire, Set<String> allowed) {
            String[] f = wire.split("\t", -1);
            if (f.length != 6 || !allowed.remove(f[0])
                    || (!f[1].isEmpty() && !validIdentity(f[1], f[0]))
                    || (!f[2].isEmpty() && !CODE.matcher(f[2]).matches())
                    || !VERSION.matcher(f[3]).matches() || !VERSION.matcher(f[4]).matches()
                    || (!f[5].isEmpty() && !UNRESOLVED.equals(f[5])
                        && (!validBundle(f[5]) || f[0].equals(f[5])))) return null;
            return new App(wire, f);
        }
    }

    private static final class Group {
        Profiles.Entry newest;
        boolean conflicting, tied;
        String reason;

        void add(Profiles.Entry profile) {
            if (newest != null && (!profile.team.equals(newest.team)
                    || !profile.appId.equals(newest.appId))) conflicting = true;
            if (newest == null || profile.expiry.isAfter(newest.expiry)) {
                newest = profile;
                tied = false;
            } else if (profile.expiry.equals(newest.expiry) && !profile.digest.equals(newest.digest)) {
                tied = true;
            }
        }

        void check(App app) {
            if (conflicting) reason = "разные команды или префиксы подписи";
            else if (tied) reason = "несколько последних профилей с одним сроком";
            else if (app == null) reason = "установка не подтверждена";
            else if (!app.full) reason = "неполные данные об установке";
            else if (!app.team.equals(newest.team) || !app.id.equals(newest.appId))
                reason = "подпись установленной копии не совпадает";
        }
    }

    private BatchInventory(boolean complete, String message) {
        this.complete = complete;
        summary = message;
        eligible = Collections.emptyList();
        selected = Collections.emptyMap();
        apps = Collections.emptyMap();
        unresolved = Collections.emptySet();
    }

    private static BatchInventory invalid() {
        return new BatchInventory(false, "Не удалось сверить установленные приложения. Отправка запрещена.");
    }

    static BatchInventory from(Profiles.Report report, String wire) {
        if (report == null || !report.complete)
            return new BatchInventory(false, "Список профилей прочитан не полностью. Отправка запрещена.");
        if (report.entries.isEmpty() && (wire == null || wire.isEmpty() || wire.equals("ALL")))
            return new BatchInventory(true, "Подходящих профилей не найдено.");
        if (targets(report).isEmpty() || wire == null || wire.length() > 128 * 1024) return invalid();
        if (wire.equals("DENIED"))
            return new BatchInventory(false, "Доступ закрыт. Разблокируйте iPhone и повторите проверку.");
        if (wire.equals("TIMEOUT") || wire.equals("UNAVAILABLE"))
            return new BatchInventory(false, "Служба приложений не отвечает. Повторите проверку.");
        String[] lines = wire.split("\n", -1);
        if (lines.length > LIMIT + 1 || !lines[0].equals("ALL")) return invalid();
        Map<String, Group> groups = new TreeMap<>();
        for (Profiles.Entry e : report.entries)
            groups.computeIfAbsent(e.bundle(), key -> new Group()).add(e);
        Set<String> allowed = new HashSet<>(groups.keySet());
        Map<String, App> apps = new HashMap<>();
        for (int i = 1; i < lines.length; ++i) {
            App app = App.parse(lines[i], allowed);
            if (app == null) return invalid();
            apps.put(app.bundle, app);
        }
        return new BatchInventory(groups, apps, report.entries);
    }

    // A shared prefix is only a reason for caution. Dependency and installation
    // are proven by Lookup, never guessed from a profile, label or expiry.
    private static boolean possibleChild(String parent, String child, String team) {
        String host = base(parent, team);
        return validBundle(host) && base(child, team).startsWith(host + ".");
    }

    private static String base(String bundle, String team) {
        String suffix = "." + team;
        while (bundle.endsWith(suffix)) bundle = bundle.substring(0, bundle.length() - suffix.length());
        return bundle;
    }

    private BatchInventory(Map<String, Group> groups, Map<String, App> apps, List<Profiles.Entry> entries) {
        this.apps = apps;
        complete = true;
        for (Map.Entry<String, Group> item : groups.entrySet())
            item.getValue().check(apps.get(item.getKey()));
        List<Profiles.Entry> extensions = new ArrayList<>(), hosts = new ArrayList<>();
        selected = new HashMap<>();
        unresolved = new HashSet<>();
        for (App app : apps.values()) if (app.unresolved) unresolved.add(app.bundle);
        for (Map.Entry<String, Group> item : groups.entrySet()) {
            String id = item.getKey();
            Group group = item.getValue();
            if (group.reason != null) continue;
            App app = apps.get(id);
            if (!app.parent.isEmpty()) {
                App host = apps.get(app.parent);
                if (host == null || host.unresolved || !host.parent.isEmpty() || groups.get(app.parent).reason != null
                        || !app.team.equals(host.team) || !possibleChild(app.parent, id, app.team)) {
                    group.reason = "не подтверждена связь с основным приложением";
                    continue;
                }
                extensions.add(group.newest);
            } else {
                hosts.add(group.newest);
            }
            selected.put(id, group.newest);
        }
        // An explicit relationship is stronger evidence than an ID prefix.
        // A mismatching CopyAll team must also block the declared parent.
        for (App app : apps.values()) {
            if (!app.parent.isEmpty() && !selected.containsKey(app.bundle))
                unresolved.add(app.parent);
        }
        for (Profiles.Entry host : hosts) {
            for (Profiles.Entry child : entries) {
                if (!host.team.equals(child.team) || selected.containsKey(child.bundle())) continue;
                App app = apps.get(child.bundle());
                if (possibleChild(host.bundle(), child.bundle(), host.team)
                        || (app != null && host.bundle().equals(app.parent))) {
                    unresolved.add(host.bundle());
                    break;
                }
            }
        }
        extensions.addAll(hosts);
        eligible = Collections.unmodifiableList(extensions);
        StringBuilder text = new StringBuilder("Сверено с iPhone • ").append(eligible.size())
                .append(" из ").append(groups.size());
        for (Group group : groups.values()) {
            Profiles.Entry entry = group.newest;
            text.append('\n').append(label(entry)).append(" · ").append(Inventory.date(entry));
            if (group.reason != null) text.append(" · пропуск, ").append(group.reason);
            else if (unresolved.contains(entry.bundle())) text.append(" · пропуск, не удалось подтвердить все расширения");
            else if (!apps.get(entry.bundle()).parent.isEmpty()) text.append(" · расширение");
        }
        summary = text.toString();
    }

    Profiles.Entry latest(String bundle) { return selected.get(bundle); }
    String parent(String bundle) { return selected.containsKey(bundle) ? apps.get(bundle).parent : ""; }
    String identity(String bundle) { return selected.containsKey(bundle) ? apps.get(bundle).wire : ""; }
    boolean hasUnresolvedChildren(String parentBundle) { return unresolved.contains(parentBundle); }
    String display() { return summary; }

    static String label(Profiles.Entry entry) {
        if (entry == null || entry.appId == null || entry.appId.length() < 14
                || !validBundle(entry.bundle())) return "Приложение";
        StringBuilder text = new StringBuilder();
        for (String part : entry.bundle().split("\\.")) {
            if (part.equals(entry.team) || CODE.matcher(part).matches()) continue;
            if (text.length() != 0) text.append('.');
            text.append(LONG_HEX.matcher(part).replaceAll("…"));
        }
        if (text.length() == 0) return "Приложение";
        if (text.length() <= 48) return text.toString();
        return text.substring(0, 23) + "…" + text.substring(text.length() - 24);
    }
}
