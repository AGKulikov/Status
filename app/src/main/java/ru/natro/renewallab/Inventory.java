package ru.natro.renewallab;

import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Evidence from a single CopyAll and a scoped Lookup, never an instruction
 * to sign or install. No device list, raw plist or pairing data is retained.
 */
final class Inventory {
    private static final Pattern TEAM = Pattern.compile("[A-Z0-9]{10}");
    private static final Pattern VERSION = Pattern.compile("[A-Za-z0-9.+_-]{0,32}");
    private static final DateTimeFormatter DISPLAY =
            DateTimeFormatter.ofPattern("dd.MM.uuuu HH:mm:ss 'МСК'", Locale.ROOT);
    private static final int LIMIT = 16;

    private static final class App {
        final String bundle, id, team, version, build;
        App(String[] row) {
            bundle=row[0]; id=row[1]; team=row[2]; version=row[3]; build=row[4];
        }
        boolean valid() {
            return Profiles.isTest(bundle) && (id.isEmpty() ||
                    (id.length()==bundle.length()+11 && id.endsWith("."+bundle)
                            && TEAM.matcher(id.substring(0,10)).matches()))
                    && (team.isEmpty() || (TEAM.matcher(team).matches()
                        && (Profiles.TEST.equals(bundle) || bundle.endsWith("."+team))))
                    && VERSION.matcher(version).matches() && VERSION.matcher(build).matches();
        }
        boolean full() { return !id.isEmpty() && !team.isEmpty(); }
        boolean compatible(Profiles.Entry e) {
            return e.isTest() && bundle.equals(e.bundle()) && (id.isEmpty() || id.equals(e.appId))
                    && (team.isEmpty() || e.team.isEmpty() || team.equals(e.team));
        }
        boolean exact(Profiles.Entry e) { return full() && compatible(e) && team.equals(e.team); }
        String displayVersion() {
            // Only expose numbers to the driver, never arbitrary device strings.
            String v = version.matches("[0-9]{1,4}(\\.[0-9]{1,4}){0,3}") ? " " + version : "";
            return v + (build.matches("[0-9]{1,6}") ? " (" + build + ")" : "");
        }
    }

    private final Profiles.Report report;
    private final String status;
    private final Map<String,App> apps;
    private final List<Profiles.Entry> tests = new ArrayList<>();
    private Inventory(Profiles.Report report, String status, Map<String,App> apps) {
        this.report=report; this.status=status; this.apps=apps;
        for (Profiles.Entry e: report.entries) if (e.isTest()) tests.add(e);
    }
    static String targets(Profiles.Report report) {
        if (!report.complete) return "";
        SortedSet<String> ids=new TreeSet<>();
        // The original identifier may exist even without a corresponding profile.
        ids.add(Profiles.TEST);
        for (Profiles.Entry e:report.entries) {
            if (e.isTest()) {
                if (!Profiles.isTest(e.bundle())) return "";
                ids.add(e.bundle());
                if (ids.size()>LIMIT) return "";
            }
        }
        return String.join("\n",ids);
    }

    static Inventory from(Profiles.Report report,String wire) {
        String allow=targets(report);
        if (allow.isEmpty()) return error(report,"SKIP");
        if (wire==null) return error(report,"UNAVAILABLE");
        if (wire.length()>4096) return error(report,"BAD");
        if (wire.equals("DENIED") || wire.equals("UNAVAILABLE") || wire.equals("TIMEOUT")) {
            return error(report,wire);
        }
        String[] lines=wire.split("\n",-1);
        if (!lines[0].equals("OK") || lines.length>LIMIT+1) return error(report,"BAD");
        Set<String> allowed=new HashSet<>(Arrays.asList(allow.split("\n")));
        Map<String,App> map=new LinkedHashMap<>();
        for (int i=1;i<lines.length;i++) {
            String[] parts=lines[i].split("\t",-1);
            if (parts.length!=5 || !allowed.remove(parts[0])) return error(report,"BAD");
            App app=new App(parts);
            if (!app.valid()) return error(report,"BAD");
            map.put(app.bundle,app);
        }
        return new Inventory(report,"OK",map);
    }
    private static Inventory error(Profiles.Report r,String s) {
        return new Inventory(r,s,Collections.emptyMap());
    }
    int result() { return !report.complete ? 36 : status.equals("OK") ? 0 : 37; }
    boolean hasTest() { return report.complete && !tests.isEmpty(); }
    private App one() { return apps.size()==1 ? apps.values().iterator().next() : null; }
    private String explanation() {
        switch (status) {
            case "DENIED": return "iPhone закрыл доступ к сведениям о приложении. Разблокируйте его и повторите проверку.";
            case "TIMEOUT": return "Служба приложений не успела ответить. Повторите проверку.";
            case "UNAVAILABLE": return "Служба приложений недоступна. Можно сверить метку вручную.";
            case "SKIP": return report.complete ? "Слишком много вариантов ID для проверки установки."
                    : "Часть профилей не прочитана. Сверка приостановлена.";
            default: return "Ответ службы приложений не прошёл проверку.";
        }
    }
    private String diagnostic() {
        if (!status.equals("OK")) return "Lookup • "+status;
        if (apps.isEmpty()) return "Lookup • по проверенным ID нет результатов";
        if (apps.size()!=1) return "Lookup • найдено несколько установок";
        return one().full() ? "Lookup • приложение и команда определены" : "Lookup • только часть атрибутов";
    }
    String logLine() {
        return diagnostic()+" • профилей Natro Test "+tests.size();
    }

    static String date(Profiles.Entry e) {
        try { return DISPLAY.format(e.expiry.plusHours(3)); }
        catch (DateTimeException ignored) { return "дата вне диапазона"; }
    }
    private static String mark(Profiles.Entry e) {
        return e.digest.substring(0,4)+" "+e.digest.substring(4,8)+" "+e.digest.substring(8,12);
    }
    String display() {
        StringBuilder out=new StringBuilder();
        App only=one();
        if (!status.equals("OK")) out.append(explanation());
        else if (apps.isEmpty()) out.append("По проверенным ID Natro Test не найден.");
        else if (only!=null) {
            out.append("Установлено • Natro Test").append(only.displayVersion());
            if (!only.full()) out.append("\nНет полных данных о подписи.");
        } else out.append("Установок Natro Test • ").append(apps.size()).append(". Проверьте метку нужной копии.");
        out.append("\nПрофилей теста • ").append(tests.size());
        if (status.equals("OK") && apps.isEmpty() && hasTest()) out.append("\nСтарые записи могут остаться после удаления приложения.");
        else if (hasTest()) out.append("\nОткройте Natro Test 1.1 на iPhone и нажмите «Сверить метку» на магнитоле.");
        if (only!=null && only.full()) {
            int n=0;
            for (Profiles.Entry e:tests) if (only.exact(e)) n++;
            out.append("\nСовпали ID и команда • ").append(n);
        }
        if (!tests.isEmpty()) {
            out.append("\n\nМетки и сроки профилей");
            for (Profiles.Entry e:tests) {
                App app=apps.get(e.bundle());
                out.append('\n').append(mark(e)).append("   ·   ").append(date(e));
                if (app!=null && app.exact(e)) out.append("   ·   ID и команда");
                else if (app!=null && app.compatible(e)) out.append("   ·   ID");
            }
        }
        int other=report.entries.size()-tests.size();
        if (other>0) {
            out.append("\n\nПрофили других приложений • только чтение • ").append(other)
                    .append("\nПрофиль может остаться после удаления приложения. Установка и запуск не проверены.");
            for (Profiles.Entry e: report.entries) if (!e.isTest()) {
                out.append('\n').append(e.label).append("   ·   ").append(date(e));
            }
        }
        return out.toString();
    }

    // Select a reference only. File signatures and policy are checked again
    // in the authenticated connection immediately before a one-shot write.
    Profiles.Entry reference(String mark) {
        App app=one();
        if (result()!=0 || app==null || !app.full() || !"1.1".equals(app.version)
                || !"2".equals(app.build) || mark==null || !mark.matches("[A-F0-9]{12}")) return null;
        Profiles.Entry match=null;
        for (Profiles.Entry e:tests) if(e.digest.startsWith(mark)) {
            if (match!=null || !app.exact(e)) return null;
            match=e;
        }
        return match;
    }

    // Require an exact installation and a unique highest expiry. A profile
    // with the same bundle and a different identity makes this view unsafe.
    Profiles.Entry latest(String digest) {
        if(digest==null || !digest.matches("[A-F0-9]{64}")) return null;
        Profiles.Entry anchor=reference(digest.substring(0,12));
        if(anchor==null || !digest.equals(anchor.digest)) return null;
        Profiles.Entry found=anchor;
        Set<LocalDateTime> dates=new HashSet<>();
        for(Profiles.Entry entry:tests) {
            if(!entry.bundle().equals(anchor.bundle())) continue;
            if(!one().exact(entry) || !dates.add(entry.expiry)) return null;
            if(entry.expiry.isAfter(found.expiry)) found=entry;
        }
        return found;
    }

    boolean newerThanAll(Profiles.Entry candidate) {
        App app=one();
        if (app==null || !app.exact(candidate)) return false;
        for (Profiles.Entry e:tests) if (e.bundle().equals(candidate.bundle())
                && (!app.exact(e) || !candidate.expiry.isAfter(e.expiry))) return false;
        return true;
    }

    // 48-bit prefix for manual comparison only. It must never authorize writes.
    String compare(String input) {
        if (!report.complete) return "Часть данных не прочитана. Повторите проверку.";
        if (input==null || !input.matches("[0-9a-fA-F]{4}([ -]?[0-9a-fA-F]{4}){2}"))
            return "Введите 12 знаков с экрана Natro Test, используйте цифры и буквы A–F.";
        String prefix=input.toUpperCase(Locale.ROOT).replace(" ","").replace("-","");
        Profiles.Entry found=null;
        for (Profiles.Entry e:tests) if (e.digest.startsWith(prefix)) {
            if (found!=null) return "Одна метка подходит нескольким записям. Срок определить нельзя.";
            found=e;
        }
        if (found==null) return "Такой метки среди профилей Natro Test нет. Проверьте ввод и повторите чтение.";
        App app=apps.get(found.bundle());
        String result;
        if (!status.equals("OK")) result="Метка совпала. Установка не подтверждена службой iPhone.";
        else if (app==null) result="Метка совпала, но среди найденных приложений нет соответствующего ID.";
        else if (!app.compatible(found)) result="Метка совпала, но сведения о подписи различаются.";
        else if (!app.exact(found)) result="Совпали метка и ID. Данных для сверки команды недостаточно.";
        else result="Совпали метка, ID и команда Natro Test"+app.displayVersion()+".";
        return result+"\n\nСрок этой записи • "+date(found)
                +"\n\nМетка относится к профилю в приложении. После обновления срок в iOS может отличаться.";
    }

    /** Compare only the exact same single installed identity and version. No expiry heuristic. */
    String delta(Inventory previous) {
        App app=one(), before=previous==null?null:previous.one();
        if (before==null || app==null || !app.full() || !app.id.equals(before.id)
                || !app.team.equals(before.team) || !app.build.equals(before.build)
                || !app.version.equals(before.version)) return "";
        Map<String,LocalDateTime> old=previous.exactProfiles(before);
        Map<String,LocalDateTime> now=exactProfiles(app);
        if (old.isEmpty() || now.isEmpty()) return "";
        if (old.equals(now)) return "Записи с тем же ID и командой не изменились.\n";
        int added=0, removed=0;
        for (String id: now.keySet()) if (!old.containsKey(id)) added++;
        for (String id: old.keySet()) if (!now.containsKey(id)) removed++;
        if (old.size()==1 && now.size()==1) {
            int cmp=now.values().iterator().next().compareTo(old.values().iterator().next());
            return (cmp>0 ? "У нового профиля срок позже." : cmp<0 ? "У нового профиля срок раньше."
                    : "Профиль сменился, срок прежний.") + "\n";
        }
        return "Профили с тем же ID и командой • новых "+added+", исчезло "+removed+".\n";
    }
    private Map<String,LocalDateTime> exactProfiles(App app) {
        Map<String,LocalDateTime> result=new HashMap<>();
        for (Profiles.Entry e:tests) if (app.exact(e)) result.put(e.digest,e.expiry);
        return result;
    }
}
