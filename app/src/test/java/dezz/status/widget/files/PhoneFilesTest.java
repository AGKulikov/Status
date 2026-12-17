/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.files;

import dezz.status.widget.transfer.LanFileStore;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class PhoneFilesTest {
    @Rule public TemporaryFolder temp = new TemporaryFolder();

    private static LanFileStore.Item receive(LanFileStore store, String name, int data) throws Exception {
        return store.receive(name, 1, new ByteArrayInputStream(new byte[]{ (byte)data }));
    }

    @Test public void completedTransfersAppearOnceAcrossBothRootsAndRemainCopyable() throws Exception {
        File volume = temp.newFolder("volume");
        File downloads = new File(volume, "Android/data/ru.natro.statuswidget/files/Download");
        File internal = temp.newFolder("files");
        LanFileStore primary = new LanFileStore(new File(downloads, LanFileStore.INBOX));
        LanFileStore fallback = new LanFileStore(new File(internal, LanFileStore.INBOX));
        String[] names = {"Сборка.APK","Natro.ipa","Natro.mobileprovision","1.txt","2.log",
                          "3.jpeg","4.pdf","5.zip","6.json","без расширения","Сборка.APK"};
        PhoneFiles phone = new PhoneFiles(downloads, internal);
        long revision = LanFileStore.receivedRevision();
        for (int i = 0; i < names.length; i++) receive(primary, names[i], i);
        receive(fallback, names[0], 42);
        assertEquals(revision + names.length + 1, LanFileStore.receivedRevision());
        List<File> roots = Arrays.asList(volume, volume, downloads);
        long now = System.currentTimeMillis() + 100;
        RecentFiles recent = RecentFiles.scan(roots, true, RecentFiles.defaultCategories(), "", now, phone);
        Set<String> paths = new HashSet<>();
        Set<String> display = new HashSet<>();
        for (RecentFiles.Group g : recent.groups) {
            assertEquals(RecentFiles.Category.PHONE, g.category);
            List<RecentFiles.Entry> entries = recent.members(g);
            assertEquals(g.count, entries.size());
            for (RecentFiles.Entry e : entries) {
                assertTrue(e.incoming);
                String path = phone.path(e.root, e.file.path);
                assertTrue(paths.add(path));
                assertEquals(e.file.name, phone.stat(path).name);
                display.add(e.file.name);
            }
        }
        assertEquals(names.length + 1, paths.size());
        assertEquals(new HashSet<>(Arrays.asList(names)), display);
        RecentFiles apk = RecentFiles.scan(roots, false, EnumSet.of(RecentFiles.Category.PHONE),
                "сБоРкА.apk", now, phone);
        assertEquals(3, apk.groups.stream().mapToInt(g -> g.count).sum());
        EnumSet<RecentFiles.Category> other = RecentFiles.defaultCategories();
        other.remove(RecentFiles.Category.PHONE);
        assertTrue(RecentFiles.scan(roots, true, other, "", now, phone).groups.isEmpty());
        assertEquals(3, FileOperations.search(phone, "/", "сборка", new FileOperations.Control(null)).size());
        assertFalse(phone.writable());
        File out = temp.newFolder("output");
        for (FileEntry e : phone.list("/")) {
            assertTrue(paths.remove(e.path));
            if (!e.name.equals(names[0])) continue;
            FileOperations.copy(phone, e.path, new LocalFiles(out), "/", e.name, false,
                    new FileOperations.Control(null));
            assertNotNull(phone.stat(e.path));
        }
        assertTrue(paths.isEmpty());
        Set<Integer> copied = new HashSet<>();
        for (File file : Objects.requireNonNull(out.listFiles())) {
            assertTrue(file.getName().startsWith("Сборка"));
            copied.add((int)Files.readAllBytes(file.toPath())[0]);
        }
        assertEquals(new HashSet<>(Arrays.asList(0,10,42)), copied);
    }

    @Test public void historyDoesNotExposePartialsForeignFilesOrSymlinks() throws Exception {
        File internal = temp.newFolder("private");
        File dir = new File(internal, LanFileStore.INBOX);
        LanFileStore store = new LanFileStore(dir);
        LanFileStore.Item item = receive(store, "old.apk", 9);
        long now = System.currentTimeMillis();
        assertTrue(item.file.setLastModified(now - TimeUnit.DAYS.toMillis(32)));
        long revision = LanFileStore.receivedRevision();
        try { store.receive("aborted.apk", 2, new ByteArrayInputStream(new byte[]{1})); fail(); }
        catch (EOFException expected) { assertEquals(revision, LanFileStore.receivedRevision()); }
        File part = new File(dir, "." + UUID.randomUUID() + ".part");
        assertTrue(part.createNewFile());
        assertTrue(new File(dir, "unexpected.apk").createNewFile());
        assertTrue(new File(dir, UUID.randomUUID() + "_folder.apk").mkdir());
        File link = new File(dir, UUID.randomUUID() + "_secret.apk");
        Files.createSymbolicLink(link.toPath(), item.file.toPath());
        PhoneFiles phone = new PhoneFiles(null, internal);
        assertTrue(RecentFiles.scan(Collections.emptyList(), true, RecentFiles.defaultCategories(),
                "", now, phone).groups.isEmpty());
        assertTrue(part.exists());
        assertEquals(1, phone.list("/").size());
        FileEntry entry = phone.list("/").get(0);
        assertEquals("old.apk", entry.name);
        try { phone.read("/internal-" + link.getName()); fail(); } catch (IOException expected) {}
        try { phone.read("/internal-../" + item.file.getName()); fail(); } catch (IOException expected) {}
        try { phone.delete(entry.path); fail(); } catch (IOException expected) {}
        assertTrue(item.file.delete());
        assertNull(phone.stat(entry.path));
        assertTrue(phone.list("/").isEmpty());
    }
}
