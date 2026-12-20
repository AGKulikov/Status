/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.transfer;

import android.content.Context;
import android.os.Environment;
import android.os.storage.StorageManager;
import android.os.storage.StorageVolume;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Storage for the separately authenticated, pinned File Provider endpoint only. */
public final class DriveStore {
    private static final long LIMIT = LanHttpServer.MAX_DRIVE_BYTES;
    private static final int PAGE = 100;
    private static final String ROOT = "root", PART = ".natro-drive-";
    private final Supplier<List<Volume>> mounted;
    private final Object mutations = new Object();
    private final Set<Path> transfers = new HashSet<>(); // guarded by mutations

    public DriveStore(Context context) {
        StorageManager storage = context.getSystemService(StorageManager.class);
        mounted = () -> discover(storage);
    }

    DriveStore(Supplier<List<Volume>> volumes) { mounted = volumes; }

    static final class Volume {
        final String key, label;
        final Path base;
        final boolean writable;
        Volume(String key, String label, File directory, boolean writable) {
            this.key = key;
            this.label = label;
            this.base = directory.toPath().toAbsolutePath().normalize();
            this.writable = writable;
        }
    }

    // API 28 has no StorageVolume.getDirectory(). Validate each public mount by
    // asking StorageManager for that exact path. Never forward SAF/cloud grants.
    private static List<Volume> discover(StorageManager storage) {
        List<Volume> result = new ArrayList<>();
        File memory = Environment.getExternalStorageDirectory();
        String state = Environment.getExternalStorageState();
        if (memory != null && online(state)) result.add(new Volume("memory", "Память магнитолы",
                memory, Environment.MEDIA_MOUNTED.equals(state)));
        if (storage == null) return result;
        File directory = new File("/storage");
        Set<File> candidates = new TreeSet<>();
        try {
            File[] paths = directory.listFiles();
            if (paths != null) Collections.addAll(candidates, paths);
        } catch (SecurityException restricted) {
            // The per-volume API may still report authorized mounts.
        }
        // Some OEMs disallow enumerating /storage but permit opening /storage/<UUID>.
        List<StorageVolume> reported;
        try { reported = storage.getStorageVolumes(); }
        catch (SecurityException restricted) { reported = Collections.emptyList(); }
        for (StorageVolume volume : reported) {
            String uuid = volume.getUuid();
            if (uuid != null && uuid.matches("[A-Za-z0-9_-]+")) candidates.add(new File(directory, uuid));
        }
        Set<String> seen = new HashSet<>();
        for (File path : candidates) {
            if (path.getName().equals("self") || path.getName().equals("emulated")
                    || Files.isSymbolicLink(path.toPath()) || !path.isDirectory() || !path.canRead()) continue;
            StorageVolume volume;
            try { volume = storage.getStorageVolume(path); }
            catch (SecurityException | IllegalArgumentException restricted) { continue; }
            if (volume == null || volume.isPrimary() || !volume.isRemovable() || !online(volume.getState())) continue;
            String id = volume.getUuid();
            if (id == null || id.isEmpty()) id = path.getName();
            if (!id.matches("[A-Za-z0-9_.-]+") || !seen.add(id)) continue;
            result.add(new Volume("usb:" + id, "USB · " + id, path,
                    Environment.MEDIA_MOUNTED.equals(volume.getState())));
        }
        return result;
    }

    private static boolean online(String state) {
        return Environment.MEDIA_MOUNTED.equals(state) || Environment.MEDIA_MOUNTED_READ_ONLY.equals(state);
    }

    private static final class Failure extends IOException {
        final int code;
        Failure(int code) { this.code = code; }
    }

    private static void require(boolean ok, int code) throws Failure {
        if (!ok) throw new Failure(code);
    }

    private static void check(BooleanSupplier allowed) throws Failure {
        require(allowed.getAsBoolean() && !Thread.currentThread().isInterrupted(), 401);
    }

    private static String value(LanHttpServer.Request r, String field) throws Failure {
        String value = r.headers.get("x-natro-" + field);
        require(value != null && !value.isEmpty(), 400);
        return value;
    }

    private static String encode(String value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String decode(String encoded) throws Failure {
        try {
            String value = new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
            require(encode(value).equals(encoded), 400); // Includes invalid UTF-8, padding and aliases.
            return value;
        } catch (IllegalArgumentException invalid) { throw new Failure(400); }
    }

    private static String safe(String name) throws Failure {
        require(!name.isEmpty() && !name.equals(".") && !name.equals("..")
                && !name.contains("/") && !name.contains("\\")
                && name.getBytes(StandardCharsets.UTF_8).length <= 255, 400);
        for (int i = 0; i < name.length(); i++) require(!Character.isISOControl(name.charAt(i)), 400);
        require(!name.toLowerCase(Locale.ROOT).startsWith(PART), 403);
        return name;
    }

    private static boolean androidFolder(Path relative) {
        return relative.getNameCount() == 1
                && "Android".equalsIgnoreCase(relative.toString().replaceFirst("[ .]+$", ""));
    }

    private static void publicChild(Path relative, String name) throws Failure {
        safe(name);
        if (androidFolder(relative)) {
            String lower = name.toLowerCase(Locale.ROOT).replaceFirst("[ .]+$", "");
            require(!lower.equals("data") && !lower.equals("obb") && !lower.equals("sandbox"), 403);
        }
    }

    private List<Volume> roots() {
        List<Volume> roots = new ArrayList<>();
        for (Volume volume : mounted.get()) {
            try {
                if (!Files.isDirectory(volume.base, NOFOLLOW_LINKS) || !Files.isReadable(volume.base)) continue;
                if (!volume.base.toFile().getCanonicalFile().toPath().equals(volume.base)) continue;
                roots.add(volume);
            } catch (IOException | SecurityException inaccessible) {
                // A failing mount must not prevent access to a different, healthy volume.
            }
        }
        roots.sort(Comparator.comparing(v -> v.key));
        return roots;
    }

    private static BasicFileAttributes attributes(Path path) throws IOException {
        BasicFileAttributes a = Files.readAttributes(path, BasicFileAttributes.class, NOFOLLOW_LINKS);
        require(a.isRegularFile() || a.isDirectory(), 403);
        return a;
    }

    private static String version(Path path, BasicFileAttributes a) throws Exception {
        // Preserve sub-second precision, and detect replacement by a different inode.
        Object changeTime;
        try { changeTime = Files.getAttribute(path, "unix:ctime", NOFOLLOW_LINKS); }
        catch (UnsupportedOperationException | IllegalArgumentException unsupported) { changeTime = ""; }
        String metadata = a.fileKey() + "|" + a.lastModifiedTime() + "|" + changeTime + "|" + a.size();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(
                MessageDigest.getInstance("SHA-256").digest(metadata.getBytes(StandardCharsets.UTF_8)));
    }

    private static final class Entry {
        final Volume volume;
        final Path path, relative;
        final BasicFileAttributes info;
        final boolean top, writable;
        final String id, version;

        Entry(Volume volume, Path path) throws Exception {
            this.volume = volume;
            this.path = path;
            this.relative = volume.base.relativize(path);
            top = volume.base.equals(path);
            require(path.startsWith(volume.base) && path.toFile().getCanonicalFile().toPath().equals(path), 403);
            info = attributes(path);
            require(!top || info.isDirectory(), 503);
            require(Files.isReadable(path), 403);
            writable = volume.writable && Files.isWritable(path)
                    && (top || info.isDirectory() || Files.isWritable(path.getParent()));
            id = identifier(volume, path);
            version = version(path, info);
        }

        static String identifier(Volume volume, Path path) {
            return encode(volume.key + "/" + volume.base.relativize(path));
        }

        JSONObject item() throws Exception {
            return new JSONObject().put("id", id).put("parent", top ? ROOT : identifier(volume, path.getParent()))
                    .put("name", top ? volume.label : path.getFileName().toString())
                    .put("folder", info.isDirectory()).put("volume", top).put("writable", writable)
                    .put("size", info.isDirectory() ? 0L : info.size()).put("modified", info.lastModifiedTime().toMillis())
                    .put("version", version);
        }

        void mutable() throws Failure {
            require(!top && !androidFolder(relative) && writable && Files.isWritable(path.getParent()), 403);
        }

        Path child(String name) throws IOException {
            require(info.isDirectory() && writable, 403);
            publicChild(relative, name);
            Path child = path.resolve(name);
            require(!Files.isSymbolicLink(child), 403);
            require(Files.notExists(child, NOFOLLOW_LINKS), 409);
            return child;
        }
    }

    // The client never supplies an absolute path. Resolve each part afresh,
    // including on commit, so disconnects and intervening redirects are visible.
    private Entry resolve(String id) throws Exception {
        require(!ROOT.equals(id), 403);
        String raw = decode(id);
        int index = raw.indexOf('/');
        require(index > 0, 400);
        String key = raw.substring(0, index);
        String relative = raw.substring(index + 1);
        for (Volume volume : roots()) if (volume.key.equals(key)) {
            Path path = volume.base;
            if (!relative.isEmpty()) {
                for (String part : relative.split("/", -1)) {
                    publicChild(volume.base.relativize(path), part);
                    path = path.resolve(part);
                    require(!Files.isSymbolicLink(path), 403);
                }
            }
            Entry result = new Entry(volume, path);
            require(result.id.equals(id), 400);
            return result;
        }
        throw new Failure(503);
    }

    private Entry current(LanHttpServer.Request r) throws Exception {
        Entry entry = resolve(value(r, "id"));
        require(entry.version.equals(value(r, "version")), 412);
        return entry;
    }

    private JSONObject list(LanHttpServer.Request r, BooleanSupplier allowed) throws Exception {
        String id = value(r, "id"), start = r.headers.getOrDefault("x-natro-offset", "0");
        require(start.matches("[0-9]{1,9}"), 400);
        int offset = Integer.parseInt(start), skip = offset;
        JSONArray page = new JSONArray();
        JSONObject result = new JSONObject().put("items", page);
        if (ROOT.equals(id)) {
            for (Volume volume : roots()) {
                check(allowed);
                Entry entry;
                try {
                    entry = new Entry(volume, volume.base);
                } catch (IOException | SecurityException unavailable) {
                    // The drive can disappear between discovery and metadata lookup.
                    // File Provider retains an offline placeholder for detached roots.
                    continue;
                }
                if (skip-- > 0) continue;
                if (page.length() == PAGE) return result.put("next", offset + PAGE);
                page.put(entry.item());
            }
        } else {
            Entry parent = resolve(id);
            require(parent.info.isDirectory(), 400);
            String[] names = parent.path.toFile().list();
            require(names != null, 503);
            Arrays.sort(names);
            int visited = 0;
            for (String name : names) {
                if ((visited++ & 63) == 0) check(allowed);
                try {
                    publicChild(parent.relative, name);
                    Path path = parent.path.resolve(name);
                    if (Files.isSymbolicLink(path) || !Files.isReadable(path)) continue;
                    if (skip > 0) { attributes(path); skip--; continue; }
                    Entry entry = new Entry(parent.volume, path);
                    if (page.length() == PAGE) return result.put("next", offset + PAGE);
                    page.put(entry.item());
                } catch (Failure | NoSuchFileException | AccessDeniedException hidden) {
                    // Never disclose protected, unsupported or concurrently removed entries.
                }
            }
        }
        return result;
    }

    private static void empty(LanHttpServer.Request r) throws Failure { require(r.length == 0, 400); }

    private JSONObject modify(LanHttpServer.Request r, BooleanSupplier allowed) throws Exception {
        synchronized (mutations) {
            empty(r);
            Entry item = current(r);
            item.mutable();
            // A concurrent move of the staging parent would orphan a partial file.
            if (item.info.isDirectory())
                for (Path part : transfers) require(!part.startsWith(item.path), 409);
            if (r.path.equals("/v1/delete")) {
                check(allowed);
                Files.delete(item.path); // Directories must be empty.
                return new JSONObject();
            }
            Entry parent = resolve(value(r, "parent"));
            require(parent.volume.key.equals(item.volume.key), 403);
            String name = decode(value(r, "name"));
            if (item.path.getParent().equals(parent.path) && item.path.getFileName().toString().equals(name))
                return item.item();
            Path target = parent.child(name);
            require(!target.startsWith(item.path), 400);
            current(r).mutable();
            check(allowed);
            Files.move(item.path, target);
            return new Entry(parent.volume, target).item();
        }
    }

    private JSONObject write(LanHttpServer.Request r, BooleanSupplier allowed) throws Exception {
        boolean create = r.path.equals("/v1/create");
        Entry parent;
        String name;
        if (create) {
            name = decode(value(r, "name"));
            String folder = value(r, "folder");
            require(folder.equals("1") || folder.equals("0"), 400);
            synchronized (mutations) {
                parent = resolve(value(r, "parent"));
                Path target = parent.child(name);
                if (folder.equals("1")) {
                    empty(r);
                    check(allowed);
                    Files.createDirectory(target);
                    return new Entry(parent.volume, target).item();
                }
            }
        } else {
            Entry old = current(r);
            old.mutable();
            require(old.info.isRegularFile(), 400);
            parent = new Entry(old.volume, old.path.getParent());
            require(parent.writable, 403);
            name = old.path.getFileName().toString();
        }
        long space = parent.path.toFile().getUsableSpace();
        require(space <= 0 || space >= r.length, 507);
        Path stage;
        synchronized (mutations) {
            Entry fresh = resolve(parent.id);
            require(fresh.path.equals(parent.path) && fresh.writable
                    && Objects.equals(parent.info.fileKey(), fresh.info.fileKey()), 412);
            check(allowed);
            stage = Files.createTempFile(parent.path, PART, ".part");
            transfers.add(stage);
        }
        Object key = null;
        boolean committed = false;
        try {
            key = attributes(stage).fileKey();
            try (FileChannel sink = FileChannel.open(stage, StandardOpenOption.WRITE, NOFOLLOW_LINKS)) {
                long remaining = r.length;
                byte[] bytes = new byte[65536];
                while (remaining > 0) {
                    check(allowed);
                    int n = r.body.read(bytes, 0, (int) Math.min(bytes.length, remaining));
                    if (n <= 0) throw new EOFException();
                    ByteBuffer buffer = ByteBuffer.wrap(bytes, 0, n);
                    while (buffer.hasRemaining()) sink.write(buffer);
                    remaining -= n;
                }
                sink.force(true);
            }
            synchronized (mutations) {
                Entry fresh = resolve(parent.id);
                require(fresh.path.equals(parent.path) && fresh.writable
                        && Objects.equals(parent.info.fileKey(), fresh.info.fileKey()), 412);
                BasicFileAttributes complete = attributes(stage);
                require(complete.isRegularFile() && complete.size() == r.length
                        && Objects.equals(key, complete.fileKey()), 412);
                Path target;
                if (create) target = fresh.child(name);
                else {
                    Entry old = current(r);
                    old.mutable();
                    target = old.path;
                }
                check(allowed);
                if (create) Files.move(stage, target);
                else Files.move(stage, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                committed = true;
                return new Entry(fresh.volume, target).item();
            }
        } finally {
            synchronized (mutations) {
                transfers.remove(stage);
                if (!committed) try {
                    if (stage.toFile().getCanonicalFile().toPath().equals(stage)
                            && Objects.equals(key, attributes(stage).fileKey())) Files.deleteIfExists(stage);
                } catch (IOException ignored) { /* A detached volume may leave an inaccessible partial file. */ }
            }
        }
    }

    private static final class Reply {
        final OutputStream out;
        boolean started;
        Reply(OutputStream out) { this.out = out; }
        void json(int status, JSONObject body) throws IOException {
            started = true;
            LanHttpServer.respond(out, status, "application/json", body.toString());
        }
    }

    private void read(LanHttpServer.Request r, Reply reply, BooleanSupplier allowed) throws Exception {
        Entry entry = current(r);
        require(entry.info.isRegularFile(), 400);
        long remaining = entry.info.size();
        require(remaining <= LIMIT, 413);
        try (InputStream input = Files.newInputStream(entry.path, NOFOLLOW_LINKS)) {
            current(r);
            check(allowed);
            reply.started = true;
            LanHttpServer.header(reply.out, 200, "application/octet-stream", remaining, null);
            byte[] bytes = new byte[65536];
            while (remaining > 0) {
                check(allowed);
                int n = input.read(bytes, 0, (int) Math.min(bytes.length, remaining));
                if (n <= 0) throw new EOFException();
                remaining -= n;
                if (remaining == 0) current(r); // A changed source leaves the response incomplete.
                check(allowed);
                reply.out.write(bytes, 0, n);
            }
            reply.out.flush();
        }
    }

    public void handle(LanHttpServer.Request r, OutputStream out, BooleanSupplier authorized) throws Exception {
        Reply reply = new Reply(out);
        int failure;
        try {
            check(authorized);
            require(r.query.isEmpty() && r.length >= 0, 400);
            require(r.length <= LIMIT, 413);
            JSONObject body;
            if ("GET".equals(r.method)) {
                empty(r);
                switch (r.path) {
                    case "/v1/list": body = list(r, authorized); break;
                    case "/v1/item":
                        String id = value(r, "id");
                        body = ROOT.equals(id) ? new JSONObject().put("id", ROOT).put("parent", ROOT)
                                .put("name", "Natro").put("folder", true).put("size", 0).put("modified", 0)
                                .put("version", "1").put("writable", false).put("volume", false) : resolve(id).item();
                        break;
                    case "/v1/read": read(r, reply, authorized); return;
                    default: throw new Failure(400);
                }
            } else {
                require("POST".equals(r.method), 400);
                switch (r.path) {
                    case "/v1/create":
                    case "/v1/update": body = write(r, authorized); break;
                    case "/v1/move":
                    case "/v1/delete": body = modify(r, authorized); break;
                    default: throw new Failure(400);
                }
            }
            check(authorized);
            reply.json(200, body);
            return;
        } catch (Failure error) { failure = error.code; }
        catch (FileAlreadyExistsException | DirectoryNotEmptyException conflict) { failure = 409; }
        catch (NoSuchFileException | FileNotFoundException missing) { failure = 404; }
        catch (SecurityException | AccessDeniedException | ReadOnlyFileSystemException denied) { failure = 403; }
        catch (EOFException | IllegalArgumentException invalid) { failure = 400; }
        catch (IOException error) {
            String detail = error.getMessage();
            failure = detail != null && (detail.contains("ENOSPC") || detail.contains("No space left")) ? 507 : 503;
        }
        if (!reply.started) reply.json(failure, new JSONObject().put("error", failure));
    }
}
