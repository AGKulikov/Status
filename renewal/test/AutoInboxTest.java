package ru.natro.renewallab;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.util.*;
import java.util.stream.Stream;

/** Synthetic metadata only. The transaction suite covers signed input. */
final class AutoInboxTest {
    private static final String IN = "Android/data/ru.natro.statuswidget/files/Download/Natro-Incoming";
    private static final String EXT = ".mobileprovision";
    private static final String TEAM = "ABCDE12345";
    private static final String ID = TEAM + "." + Profiles.TEST;
    private static int checks;
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("AutoInbox check " + (checks + 1));
        checks++;
    }
    private static byte[] profile(String app, String team, int day, boolean ber) {
        String xml = "<plist><dict><key>ExpirationDate</key><date>2026-12-" + day
                + "T08:00:00Z</date><key>Entitlements</key><dict>"
                + "<key>application-identifier</key><string>" + app + "</string>"
                + "<key>com.apple.developer.team-identifier</key><string>" + team
                + "</string></dict></dict></plist>";
        return ProfilesTest.cms(xml.getBytes(StandardCharsets.UTF_8), ber);
    }
    private static byte[] sample(int day) { return profile(ID, TEAM, day, false); }
    private static Profiles.Entry entry(byte[] raw) {
        return Profiles.inspect(Collections.singletonList(raw)).entries.get(0);
    }
    private static final Profiles.Entry BASE = entry(sample(20));
    private static byte[] pick(Path dir) throws IOException { return AutoInbox.pick(dir.toFile(), BASE); }
    private static void reject(Path dir, Profiles.Entry old) {
        try { AutoInbox.pick(dir.toFile(), old); throw new AssertionError("unsafe choice"); }
        catch (IOException expected) { check(expected.getMessage() == null && expected.getCause() == null); }
    }
    private static void choices(Path root) throws IOException {
        reject(root, BASE);
        check(!Files.exists(root));
        Path inbox = Files.createDirectories(root.resolve(IN));
        check(pick(root) == null);
        reject(root, null);
        byte[] helper = profile(TEAM + ".ru.natro.kx11ancshelper", TEAM, 27, false);
        reject(root, entry(helper));
        Path download = Files.createDirectories(root.resolve("Download/Natro"));
        Files.write(download.resolve("other"+EXT), sample(29));
        Files.write(download.getParent().resolve("outside"+EXT), sample(30));
        Files.write(Files.createDirectory(inbox.resolve("nested")).resolve("new"+EXT), sample(26));
        Files.write(inbox.resolve(".hidden"+EXT), sample(26));
        Files.write(inbox.resolve("tmp"+EXT+".part"), sample(26));
        Files.write(inbox.resolve("outside"), sample(26));
        Files.write(inbox.resolve("wrongTeam"+EXT), profile(ID,"XYZAB12345",28,false));
        Files.write(inbox.resolve("wrongApp"+EXT), profile(ID+"."+TEAM,TEAM,25,false));
        Files.write(inbox.resolve("helper"+EXT), helper);
        Files.write(inbox.resolve("equal"+EXT), sample(20));
        Files.write(inbox.resolve("old"+EXT), sample(19));
        check(pick(root) == null);
        Files.write(inbox.resolve("later-mtime"+EXT), sample(21));
        byte[] next = sample(22);
        Path winner = Files.write(inbox.resolve(UUID.randomUUID()+"_test.MOBILEPROVISION"), next);
        Files.setLastModifiedTime(winner,FileTime.fromMillis(1000));
        check(Arrays.equals(next, pick(root)));
        Files.write(inbox.resolve(UUID.randomUUID()+"_test.MOBILEPROVISION"), next);
        check(Arrays.equals(next, pick(root)));
        check(AutoInbox.pick(root.toFile(),entry(next)) == null);
        Files.write(inbox.resolve("conflict"+EXT), profile(ID,TEAM,22,true));
        reject(root, BASE);
        Files.write(inbox.resolve("later"+EXT), sample(23));
        reject(root, BASE);
        check(Arrays.equals(sample(23),AutoInbox.pick(root.toFile(),entry(next))));
        check(Arrays.equals(next,Files.readAllBytes(winner)));
    }
    private static void failures(Path root) throws IOException {
        Path inbox = Files.createDirectories(root.resolve(IN));
        Path ok = Files.write(inbox.resolve("valid"+EXT), sample(21));
        Path bad = inbox.resolve("partial"+EXT);
        for (byte[] invalid : new byte[][]{new byte[0],{48},{48,0},{1,2},new byte[Trial.MAX+1]}) {
            Files.write(bad,invalid);
            reject(root,BASE);
        }
        Files.delete(bad);
        Files.createSymbolicLink(bad,ok);
        reject(root,BASE);
        Files.delete(bad);
        Files.createDirectory(bad);
        reject(root,BASE);
        Files.delete(bad);
        Files.write(inbox.resolve("bad\u202ename"+EXT),sample(22));
        reject(root,BASE);
        Files.delete(inbox.resolve("bad\u202ename"+EXT));
        Thread.currentThread().interrupt();
        try { reject(root,BASE); } finally { Thread.interrupted(); }
        check(Arrays.equals(sample(21),pick(root)));
        reject(Files.createSymbolicLink(root.resolve("link"),root), BASE);
        Path moved = Files.move(root.resolve("Android"),root.resolve("moved"));
        Files.createSymbolicLink(root.resolve("Android"),moved);
        reject(root,BASE);
    }
    private static void limits(Path root) throws IOException {
        Path inbox = Files.createDirectories(root.resolve(IN));
        for (int i=0;i<32;i++) Files.write(inbox.resolve(i+EXT),sample(21));
        check(Arrays.equals(sample(21),pick(root)));
        Files.write(inbox.resolve("extra"+EXT),sample(22));
        reject(root,BASE);
        Files.delete(inbox.resolve("extra"+EXT));
        for (int i=32;i<1025;i++) Files.createFile(inbox.resolve("file"+i));
        reject(root,BASE);
        Path large = Files.createDirectories(root.resolve("more").resolve(IN));
        for (int i=0;i<5;i++) Files.write(large.resolve(i+EXT),new byte[Trial.MAX]);
        reject(root.resolve("more"),BASE);
    }
    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("lab-auto-inbox-");
        try {
            choices(tmp.resolve("selection"));
            failures(tmp.resolve("invalid"));
            limits(tmp.resolve("limits"));
            System.out.println("AutoInboxTest: " + checks + " checks");
        } finally {
            try (Stream<Path> paths = Files.walk(tmp)) {
                for (Path path : (Iterable<Path>)paths.sorted(Comparator.reverseOrder())::iterator)
                    Files.deleteIfExists(path);
            }
        }
    }
}
