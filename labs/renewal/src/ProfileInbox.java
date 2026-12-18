package ru.natro.renewallab;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.regex.Pattern;

/** Metadata only. The manual picker and the opt-in inbox reader run off the UI thread. */
final class ProfileInbox {
    private ProfileInbox() {}
    private static final String[] FOLDERS = {
        "Android/data/ru.natro.statuswidget/files/Download/Natro-Incoming",
        "Download/Natro", "Download"
    };
    private static final String[] LABELS = {"Локальный обмен", "Загрузки/Natro", "Загрузки"};
    private static final Pattern PREFIX = Pattern.compile(
            "(?i)^[a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12}_");
    private static final Pattern UNSAFE = Pattern.compile("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}/\\\\]");
    private static final String SUFFIX = ".mobileprovision";
    private static final int VISIT_LIMIT = 1024, SHOW_LIMIT = 100;

    static final class Result {
        final List<Item> items;
        final boolean incomingReadable, truncated;
        private Result(List<Item> found, boolean readable, boolean limited) {
            found.sort(Comparator.comparingLong((Item i) -> i.modified).reversed()
                    .thenComparing(i -> i.location).thenComparing(i -> i.name));
            items = Collections.unmodifiableList(new ArrayList<>(
                    found.subList(0, Math.min(found.size(), SHOW_LIMIT))));
            incomingReadable = readable;
            truncated = limited || found.size() > SHOW_LIMIT;
        }
    }

    static final class Item {
        final String name, location;
        final long modified, size;
        private final Path root, file;
        private final Object key;

        private Item(Path root, Path file, String name, String location, BasicFileAttributes attrs) {
            this.root = root;
            this.file = file;
            this.name = name;
            this.location = location;
            modified = attrs.lastModifiedTime().toMillis();
            size = attrs.size();
            key = attrs.fileKey();
        }

        private void recheck() throws IOException {
            if (!directory(root, file.getParent())) throw new IOException();
            BasicFileAttributes attrs = attributes(file);
            if (!attrs.isRegularFile() || size != attrs.size() ||
                    modified != attrs.lastModifiedTime().toMillis() ||
                    !Objects.equals(key, attrs.fileKey())) throw new IOException();
        }

        boolean sameFile(Item other) {
            return file.equals(other.file) && size == other.size && modified == other.modified
                    && Objects.equals(key, other.key);
        }

        // Metadata is only a stale-selection check. Trial still caps the actual
        // stream and verifies the signed payload and the phone independently.
        InputStream open() throws IOException {
            recheck();
            InputStream in = Files.newInputStream(file, StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS);
            try {
                recheck();
                return in;
            } catch (IOException | RuntimeException e) {
                in.close();
                throw e;
            }
        }
    }

    private static BasicFileAttributes attributes(Path file) throws IOException {
        return Files.readAttributes(file, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
    }

    private static boolean directory(Path root, Path folder) throws IOException {
        if (!folder.startsWith(root) || !attributes(root).isDirectory()) return false;
        Path current = root;
        for (Path part : root.relativize(folder)) {
            current = current.resolve(part);
            if (!attributes(current).isDirectory()) return false;
        }
        return true;
    }

    static Result scan(File storageRoot) {
        return scan(storageRoot, false);
    }

    // The automatic path must never fall back to a download folder or pick
    // from the remaining entries after a partial scan.
    static Result scanIncoming(File storageRoot) {
        return scan(storageRoot, true);
    }

    private static Result scan(File storageRoot, boolean incomingOnly) {
        List<Item> items = new ArrayList<>();
        boolean readable = false, limited = false;
        if (storageRoot == null) return new Result(items, false, false);
        Path root = storageRoot.toPath().toAbsolutePath().normalize();
        for (int i = 0; i < (incomingOnly ? 1 : FOLDERS.length); i++) {
            Path folder = root.resolve(FOLDERS[i]);
            try {
                if (!directory(root, folder)) continue;
                try (DirectoryStream<Path> entries = Files.newDirectoryStream(folder)) {
                    int visited = 0;
                    for (Path file : entries) {
                        if (++visited > VISIT_LIMIT) { limited = true; break; }
                        String name = file.getFileName().toString();
                        if (i == 0) name = PREFIX.matcher(name).replaceFirst("");
                        if (name.trim().startsWith(".") || name.length() <= SUFFIX.length() ||
                                !name.toLowerCase(Locale.ROOT).endsWith(SUFFIX)) continue;
                        if (UNSAFE.matcher(name).find()) {
                            if (incomingOnly) limited = true;
                            continue;
                        }
                        try {
                            BasicFileAttributes attrs = attributes(file);
                            if (attrs.isRegularFile() && attrs.size() >= 2 && attrs.size() <= Trial.MAX)
                                items.add(new Item(root, file, name, LABELS[i], attrs));
                            else if (incomingOnly) limited = true;
                        } catch (IOException | SecurityException ignored) {
                            // The manual chooser can still show other entries.
                            if (incomingOnly) limited = true;
                        }
                    }
                }
                if (i == 0) readable = true;
            } catch (IOException | SecurityException | DirectoryIteratorException ignored) {
                // Each optional folder is independent. Do not create or modify it.
            }
        }
        return new Result(items, readable, limited);
    }
}
