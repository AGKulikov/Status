/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.files;

import dezz.status.widget.transfer.LanFileStore;
import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;

/** A flat, read-through view of the two application inboxes, independent of server lifetime.
 * Virtual paths keep a stable volume prefix and the physical transfer id. No name is a path. */
public final class PhoneFiles implements FileBackend {
    public static final String LABEL = "Полученные с телефона";
    private final Map<String,File> roots = new LinkedHashMap<>();

    public PhoneFiles(File downloads, File internal) throws IOException {
        add("/external-", downloads);
        add("/internal-", internal);
    }

    private void add(String prefix, File parent) throws IOException {
        if (parent == null) return;
        File dir = new File(parent.getCanonicalFile(), LanFileStore.INBOX);
        if (!roots.containsValue(dir)) roots.put(prefix, dir);
    }

    List<File> directories() { return new ArrayList<>(roots.values()); }

    public String path(File root, String relative) throws IOException {
        for (Map.Entry<String, File> e : roots.entrySet())
            if (root.equals(e.getValue())) return e.getKey() + FilePaths.name(relative.substring(1));
        throw new IOException("Папка приёма недоступна");
    }

    private static boolean safeDirectory(File dir) throws IOException {
        return Files.isDirectory(dir.toPath(), LinkOption.NOFOLLOW_LINKS)
                && dir.getCanonicalFile().equals(dir);
    }

    static List<FileEntry> completed(File dir) throws IOException {
        List<FileEntry> items = new ArrayList<>();
        if (!safeDirectory(dir)) return items;
        try (DirectoryStream<Path> leaves = Files.newDirectoryStream(dir.toPath())) {
            for (Path f : leaves) {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
                String stored = f.getFileName().toString();
                String name = LanFileStore.originalName(stored);
                if (name == null) continue;
                try {
                    BasicFileAttributes a = Files.readAttributes(f, BasicFileAttributes.class,
                            LinkOption.NOFOLLOW_LINKS);
                    if (a.isRegularFile())
                        items.add(new FileEntry("/" + stored, name, false, a.size(), a.lastModifiedTime().toMillis()));
                } catch (NoSuchFileException removed) { /* deleted during listing */ }
            }
        } catch (DirectoryIteratorException failure) { throw failure.getCause(); }
        return items;
    }

    public File resolve(String path) throws IOException {
        for (Map.Entry<String,File> e : roots.entrySet()) {
            if (!path.startsWith(e.getKey())) continue;
            String leaf = FilePaths.name(path.substring(e.getKey().length()));
            File file = new File(e.getValue(), leaf);
            if (LanFileStore.originalName(leaf) != null && safeDirectory(e.getValue())
                    && Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS)) return file;
        }
        throw new FileNotFoundException("Полученный файл недоступен");
    }

    @Override public String identity() { return "phone-inbox"; }
    @Override public boolean writable() { return false; }
    @Override public List<FileEntry> list(String path) throws IOException {
        if (!"/".equals(path)) throw new FileNotFoundException();
        List<FileEntry> result = new ArrayList<>();
        for (File dir : directories())
            for (FileEntry f : completed(dir))
                result.add(new FileEntry(path(dir, f.path), f.name, false, f.size, f.modified));
        result.sort(Comparator.comparingLong((FileEntry item) -> item.modified).reversed()
                .thenComparing(item -> item.path));
        return result;
    }
    @Override public FileEntry stat(String path) throws IOException {
        if ("/".equals(path)) return new FileEntry("/", LABEL, true, 0, 0);
        try {
            File file = resolve(path);
            return new FileEntry(path, LanFileStore.originalName(file.getName()), false,
                    file.length(), file.lastModified());
        } catch (FileNotFoundException gone) { return null; }
    }
    @Override public InputStream read(String path) throws IOException {
        return Files.newInputStream(resolve(path).toPath(), LinkOption.NOFOLLOW_LINKS);
    }
    private IOException readOnly() { return new IOException("Скопируйте файл из входящих в обычную папку"); }
    @Override public void write(String path,InputStream input,long length,FileOperations.Control c) throws IOException {throw readOnly();}
    @Override public void mkdir(String path) throws IOException { throw readOnly(); }
    @Override public void delete(String path) throws IOException { throw readOnly(); }
}
