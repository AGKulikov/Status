package ru.natro.renewallab;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.util.*;
import java.util.stream.Stream;

final class ProfileInboxTest {
    private static int checks;
    private static final String EXT = ".mobileprovision";
    private static final String INCOMING = "Android/data/ru.natro.statuswidget/files/Download/Natro-Incoming";
    private static final byte[] BODY = {0x30, 0, 1};
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Inbox check " + (checks + 1));
        checks++;
    }
    private static ProfileInbox.Result scan(Path root) { return ProfileInbox.scan(root.toFile()); }
    private static Path put(Path dir, String name, long seconds) throws IOException {
        Path file = Files.write(dir.resolve(name), BODY);
        return Files.setLastModifiedTime(file, FileTime.fromMillis(seconds * 1000));
    }
    private static void reject(ProfileInbox.Item item) throws IOException {
        try (InputStream ignored = item.open()) { throw new AssertionError("stale selection"); }
        catch (IOException expected) { checks++; }
    }
    private static void files(Path root) throws Exception {
        check(ProfileInbox.scan(null).items.isEmpty());
        check(!scan(root).incomingReadable && !Files.exists(root.resolve("Android")));
        Path in = Files.createDirectories(root.resolve(INCOMING));
        check(scan(root).incomingReadable && scan(root).items.isEmpty());
        Path downloads = Files.createDirectory(root.resolve("Download"));
        Path natro = Files.createDirectory(downloads.resolve("Natro"));
        String prefix = UUID.randomUUID() + "_";
        Path current = put(in, prefix + "Natro-Test" + EXT, 8);
        put(natro, "NATRO.MOBILEPROVISION", 3);
        put(downloads, "Профиль" + EXT, 5);
        put(root, "outside" + EXT, 10);
        put(Files.createDirectory(in.resolve("subdir" + EXT)), "nested" + EXT, 10);
        for (String name : new String[]{"not.zip", "x" + EXT + ".part", ".x" + EXT,
                prefix + ".hidden" + EXT, "a\nb" + EXT, "a\u202eb" + EXT, "a\u2066b" + EXT,
                "a\u2028b" + EXT, "a\\b" + EXT, ".part", "other" + EXT + ".txt"})
            put(in, name, 9);
        Files.createFile(in.resolve("empty" + EXT));
        Files.write(in.resolve("one" + EXT), new byte[1]);
        Files.write(in.resolve("too-large" + EXT), new byte[Trial.MAX+1]);
        Files.createSymbolicLink(in.resolve("link"+EXT), root.resolve("outside" + EXT));
        ProfileInbox.Result list = scan(root);
        check(list.items.size() == 3 && !list.truncated);
        ProfileInbox.Item selected = list.items.get(0);
        check(selected.name.equals("Natro-Test" + EXT) && selected.location.equals("Локальный обмен"));
        check(selected.modified == 8000 && selected.size == BODY.length);
        check(list.items.get(1).location.equals("Загрузки"));
        check(list.items.get(2).location.equals("Загрузки/Natro"));
        try (InputStream inStream = selected.open()) {
            check(Arrays.equals(BODY, Trial.load(inStream)));
        }
        Files.setLastModifiedTime(current, FileTime.fromMillis(9000));
        reject(selected);
        selected = scan(root).items.get(0);
        Files.write(current, new byte[]{48, 1});
        Files.setLastModifiedTime(current, FileTime.fromMillis(9000));
        reject(selected);
        selected = scan(root).items.get(0);
        Files.delete(current);
        reject(selected);
        Files.createSymbolicLink(current, root.resolve("outside" + EXT));
        reject(selected);
        Files.delete(current);
        Files.write(current, new byte[Trial.MAX]);
        check(scan(root).items.get(0).size == Trial.MAX);
        selected = scan(root).items.get(0);
        Path moved = Files.move(root.resolve("Android"), root.resolve("moved"));
        Files.createSymbolicLink(root.resolve("Android"), moved);
        reject(selected);
        check(!scan(root).incomingReadable && scan(root).items.size() == 2);
        check(scan(Files.createSymbolicLink(root.resolve("root-link"), root)).items.isEmpty());
    }
    private static void limits(Path root) throws Exception {
        Path in = Files.createDirectories(root.resolve(INCOMING));
        for (int i=0; i<101; i++) put(in, i+EXT, i+1);
        ProfileInbox.Result result = scan(root);
        check(result.truncated && result.items.size()==100);
        check(result.items.get(0).name.equals("100" + EXT));
        check(result.items.get(99).name.equals("1" + EXT));
        Path extra = Files.createDirectories(root.resolve("extra/Download"));
        for (int i=0; i<1025; i++) Files.createFile(extra.resolve("ignored" + i));
        check(scan(extra.getParent()).truncated);
    }
    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("lab-inbox-");
        try {
            files(tmp);
            limits(tmp.resolve("other"));
            System.out.println("ProfileInboxTest: " + checks + " checks");
        } finally {
            try (Stream<Path> paths = Files.walk(tmp)) {
                for (Path path : (Iterable<Path>)paths.sorted(Comparator.reverseOrder())::iterator)
                    Files.deleteIfExists(path);
            }
        }
    }
}
