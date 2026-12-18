package ru.natro.renewallab;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;

/** Synthetic field regressions. Only the in-memory model sees full identifiers. */
public final class InventoryTest {
    static final String TEAM="AABB112233", OTHER="CDCD223344";
    static final String NAME="ru.natro.installtest", SIDE=NAME+"."+TEAM, HELPER="ru.natro.kx11ancshelper";
    static int checks;
    static void check(boolean value) { if (!value) throw new AssertionError("inventory "+(checks+1)); checks++; }
    static byte[] blob(String bundle,String team,String date,String uid) {
        return ("<plist><dict><key>UUID</key><string>"+uid+"</string>"+
            "<key>ExpirationDate</key><date>"+date+"</date><key>Entitlements</key><dict>"+
            "<key>application-identifier</key><string>"+team+"."+bundle+"</string>"+
            "<key>com.apple.developer.team-identifier</key><string>"+team+
            "</string></dict></dict></plist>").getBytes(StandardCharsets.UTF_8);
    }
    static String row(String bundle,String team) {
        return "\n"+bundle+"\t"+team+"."+bundle+"\t"+team+"\t1.1\t2";
    }
    static String mark(byte[] raw) throws Exception {
        byte[] bytes=MessageDigest.getInstance("SHA-256").digest(raw);
        return String.format(Locale.ROOT,"%02X%02X %02X%02X %02X%02X",
            bytes[0],bytes[1],bytes[2],bytes[3],bytes[4],bytes[5]);
    }
    static Profiles.Report read(byte[]... blobs) { return Profiles.inspect(Arrays.asList(blobs)); }
    public static void main(String[] args) throws Exception {
        byte[] old=blob(SIDE,TEAM,"2026-12-21T22:05:01Z","old");
        byte[] fresh=blob(SIDE,TEAM,"2026-12-22T22:05:01Z","fresh");
        byte[] base=blob(NAME,TEAM,"2026-12-20T07:05:00Z","base");
        byte[] helper=blob(HELPER,TEAM,"2026-12-20T07:05:00Z","helper");
        String tag=mark(old), ok="OK"+row(SIDE,TEAM);
        List<byte[]> raw=new ArrayList<>();
        for (int i=0;i<16;i++) raw.add(blob(HELPER,TEAM,"2026-12-22T01:01:01Z","h"+i));
        raw.add(old); raw.add(fresh); raw.add(fresh); raw.add(base);
        Profiles.Report field=Profiles.inspect(raw);
        check(field.complete && field.entries.size()==19 && !field.text.contains("первые 12"));
        check(Inventory.targets(field).equals(NAME+"\n"+SIDE));
        check(Inventory.targets(read(helper)).equals(NAME));
        String store="com.SideStore.SideStore."+TEAM;
        byte[] widget=blob(store+".AltWidget",TEAM,"2026-12-25T22:03:04Z","widget");
        byte[] backup=blob(store+".SideBackup",TEAM,"2026-12-26T22:03:04Z","backup");
        byte[] host=blob(store,TEAM,"2026-12-24T22:03:04Z","store");
        byte[] live=blob(HELPER+".liveactivity",TEAM,"2026-12-23T22:03:04Z","live");
        Profiles.Report others=read(helper,live,host,widget,backup);
        check(others.complete && others.entries.size()==5 && Inventory.targets(others).equals(NAME));
        for (Profiles.Entry e:others.entries)
            check(!e.isTest() && e.team.isEmpty() && e.digest.isEmpty() && e.appId.isEmpty());
        Inventory diagnostic=Inventory.from(others,"OK");
        String screen=diagnostic.display();
        check(!diagnostic.hasTest() && screen.contains("только чтение • 5") && screen.contains("Live Activity"));
        check(screen.contains("SideStore с суффиксом   ·   25.12.2026 01:03:04 МСК"));
        check(screen.contains("SideStore AltWidget с суффиксом   ·   26.12.2026 01:03:04 МСК"));
        check(screen.contains("SideStore SideBackup с суффиксом   ·   27.12.2026 01:03:04 МСК"));
        check(!screen.contains(TEAM) && !screen.contains("com.SideStore") && !screen.contains(mark(host))
            && !diagnostic.logLine().contains("SideStore") && !diagnostic.logLine().contains(TEAM));
        Profiles.Report mixed=read(old,helper,live,host,widget,backup);
        check(Inventory.targets(mixed).equals(NAME+"\n"+SIDE));
        Inventory selected=Inventory.from(mixed,ok);
        check(selected.hasTest() && selected.reference(tag.replace(" ",""))!=null);
        for(byte[] working:new byte[][]{helper,live,host,widget,backup}) {
            check(selected.reference(mark(working).replace(" ",""))==null);
            check(selected.latest(Profiles.digest(working))==null);
        }
        for(String extra:new String[]{HELPER,HELPER+".liveactivity",store,store+".AltWidget",store+".SideBackup"})
            check(Inventory.from(mixed,ok+row(extra,TEAM)).result()==37);
        check(Inventory.targets(read(helper,new byte[1])).isEmpty());
        check(Inventory.targets(read(blob(NAME+".extra",TEAM,"2026-01-01T00:00:00Z","x"))).equals(NAME));
        Inventory absent=Inventory.from(field,"OK");
        check(absent.result()==0 && absent.display().startsWith("По проверенным ID Natro Test не найден."));
        check(absent.display().contains("Старые записи") && absent.logLine().contains("нет результатов"));
        check(absent.compare(tag).contains("нет соответствующего"));
        check(absent.display().contains("Профилей теста • 3"));
        check(!absent.display().contains("Установлено"));
        Inventory found=Inventory.from(field,ok);
        check(found.result()==0 && found.hasTest());
        check(found.display().contains(tag) && found.display().contains(mark(fresh)));
        check(found.display().contains("Natro Test 1.1 (2)") && found.display().contains("ID и команда • 2"));
        check(found.display().indexOf(tag)<found.display().indexOf("Helper"));
        check(found.compare(tag).contains("22.12.2026 01:05:01 МСК"));
        check(!found.compare(tag).contains("23.12.2026"));
        check(found.compare(tag.toLowerCase(Locale.ROOT).replace(' ','-')).contains("метка, ID и команда"));
        check(found.compare(mark(fresh).replace(" ","")).contains("23.12.2026 01:05:01 МСК"));
        check(found.compare(mark(base)).contains("нет соответствующего"));
        check(!found.display().contains(TEAM) && !found.logLine().contains(tag) && !found.logLine().contains(NAME));
        check(!found.compare(tag).contains(TEAM));
        for (String wrong : new String[]{null,"","0000","abcdef01234g","12345 678 9ABC","AAAAAAAAAAAA\n","АААААААААААА"})
            check(found.compare(wrong).startsWith("Введите"));
        check(found.compare("000000000000").contains("метки среди"));
        check(!Inventory.from(read(helper),"OK").hasTest());
        check(Inventory.from(read(old,new byte[0]),ok).result()==36);
        check(!Inventory.from(read(old,new byte[0]),ok).hasTest());
        check(Inventory.from(read(old,new byte[0]),ok).compare(tag).contains("не прочитана"));
        for (String wire : new String[]{null,"BAD","DENIED","TIMEOUT","UNAVAILABLE",ok+"\n",ok+row(SIDE,TEAM),
                "OK"+row(HELPER,TEAM),"OK"+row(SIDE,OTHER),"OK"+row(NAME+"."+OTHER,OTHER),
                "OK\n"+SIDE+"\t"+TEAM+"."+NAME+"\t"+TEAM+"\t1.1\t2",ok+"\tZZZ",ok+"?",ok.replace("1.1","1 0")}) {
            Inventory bad=Inventory.from(field,wire);
            check(bad.result()==37 && bad.hasTest());
            check(!bad.display().contains("Установлено") && !bad.display().contains(TEAM));
            check(bad.compare(tag).contains("не подтверждена"));
        }
        check(Inventory.from(field, "OK\n"+SIDE+"\t\t\t1.1\t2").compare(tag).contains("недостаточно"));
        check(Inventory.from(field, "OK"+row(NAME,OTHER)).compare(mark(base)).contains("различаются"));
        check(Inventory.from(field,ok+row(NAME,TEAM)).display().contains("Установок Natro Test • 2"));
        check(Inventory.from(field,ok+row(NAME,TEAM)).delta(found).isEmpty());
        check(found.delta(absent).isEmpty() && absent.delta(found).isEmpty());
        Inventory before=Inventory.from(read(old),ok), after=Inventory.from(read(fresh),ok);
        check(after.delta(before).contains("позже") && before.delta(after).contains("раньше"));
        check(after.delta(after).contains("не изменились"));
        check(found.delta(before).contains("новых 1"));
        check(Inventory.from(read(old),ok.replace("1.1","1.2")).delta(before).isEmpty());
        check(Inventory.from(read(old),ok.replace(TEAM+"."+SIDE,"")).delta(before).isEmpty());
        check(Inventory.from(field,"DENIED").delta(found).isEmpty());
        byte[] same=blob(SIDE,TEAM,"2026-12-21T22:05:01Z","another");
        check(Inventory.from(read(same),ok).delta(before).contains("срок прежний"));
        check(read(old,same).entries.size()==2);
        List<Profiles.Entry> entries=new ArrayList<>();
        for (int i=0;i<2;i++) entries.add(new Profiles.Entry("Natro Test",
            LocalDateTime.of(2026,12,1,1,i),TEAM+"."+NAME,TEAM,"DEADBEEFCAFE000"+i));
        Inventory collision=Inventory.from(new Profiles.Report(true,"",entries),"OK"+row(NAME,TEAM));
        check(collision.compare("DEAD BEEF CAFE").contains("нескольким"));
        List<byte[]> many=new ArrayList<>();
        for (int i=0;i<16;i++) {
            String team=String.format(Locale.ROOT,"%010d",i);
            many.add(blob(NAME+"."+team,team,"2026-12-20T01:02:03Z","case"));
        }
        check(Inventory.targets(Profiles.inspect(many.subList(0,15))).split("\n").length==16);
        check(Inventory.targets(Profiles.inspect(many)).isEmpty());
        check(Inventory.from(Profiles.inspect(many),ok).result()==37);
        System.out.println("Inventory: "+checks+" checks");
    }
}
