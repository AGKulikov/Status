/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.transfer;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.Assert.*;

public class DriveStoreTest {
    @Rule public TemporaryFolder temporary = new TemporaryFolder();
    private File memory, usb;
    private final List<DriveStore.Volume> volumes = new ArrayList<>();
    private DriveStore drive;
    private BooleanSupplier allowed = () -> true;
    private static final String MEMORY = encode("memory/"), USB = encode("usb:TEST/");
    private static final byte[] EMPTY = {};

    @Before public void start() throws Exception {
        memory = temporary.newFolder("memory");
        usb = temporary.newFolder("usb");
        volumes.add(new DriveStore.Volume("usb:TEST", "USB · TEST", usb, true));
        volumes.add(new DriveStore.Volume("memory", "Память магнитолы", memory, true));
        drive = new DriveStore(() -> volumes);
    }

    private static String encode(String raw) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(UTF_8));
    }

    private byte[] request(int status, String method, String path, long size, InputStream input,
                           String... args) throws Exception {
        Map<String, String> headers = new HashMap<>();
        for (int i = 0; i < args.length; i += 2) headers.put("x-natro-" + args[i], args[i + 1]);
        LanHttpServer.Request r = new LanHttpServer.Request(method, "/v1/" + path, "localhost",
                headers, size, input);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        drive.handle(r, bytes, () -> allowed.getAsBoolean());
        byte[] raw = bytes.toByteArray();
        String response = new String(raw, java.nio.charset.StandardCharsets.ISO_8859_1);
        assertEquals("HTTP/1.1 " + status, response.substring(0, 12));
        int end = response.indexOf("\r\n\r\n") + 4;
        byte[] body = Arrays.copyOfRange(raw, end, raw.length);
        assertTrue(response.substring(0, end).contains("Content-Length: " + body.length + "\r\n"));
        if (status != 200) {
            JSONObject error = new JSONObject(new String(body, UTF_8));
            assertEquals(1, error.length());
            assertEquals(status, error.getInt("error"));
        }
        return body;
    }

    private JSONObject json(int status, String path, byte[] bytes, String... args) throws Exception {
        return new JSONObject(new String(request(status, bytes == null ? "GET" : "POST", path,
                bytes == null ? 0 : bytes.length,
                new ByteArrayInputStream(bytes == null ? EMPTY : bytes), args), UTF_8));
    }

    private JSONObject create(String parent, String name, byte[] content) throws Exception {
        return json(200, "create", content == null ? EMPTY : content, "parent", parent, "name", encode(name),
                "folder", content == null ? "1" : "0");
    }

    private static String id(JSONObject o) throws Exception { return o.getString("id"); }
    private static String rev(JSONObject o) throws Exception { return o.getString("version"); }

    @Test public void rootsAndReadOnlyMountAreCheckedOnEveryCall() throws Exception {
        JSONArray list = json(200, "list", null, "id", "root").getJSONArray("items");
        assertEquals(2, list.length());
        JSONObject device = list.getJSONObject(0);
        assertEquals(MEMORY, id(device));
        assertTrue(device.getBoolean("volume"));
        assertTrue(device.getBoolean("folder"));
        assertEquals("root", device.getString("parent"));
        assertEquals(USB, id(list.getJSONObject(1)));
        json(403, "delete", EMPTY, "id", MEMORY, "version", rev(device));
        json(403, "create", EMPTY, "parent", "root", "name", encode("folder"), "folder", "1");
        JSONObject photo = create(USB, "снимок ①.jpg", new byte[]{1, 2, -1});
        volumes.set(0, new DriveStore.Volume("usb:TEST", "USB", usb, false));
        assertFalse(json(200, "item", null, "id", USB).getBoolean("writable"));
        assertFalse(json(200, "item", null, "id", id(photo)).getBoolean("writable"));
        json(403, "update", EMPTY, "id", id(photo), "version", rev(photo));
        json(403, "create", EMPTY, "parent", USB, "name", encode("test"), "folder", "1");
        assertArrayEquals(new byte[]{1, 2, -1}, request(200, "GET", "read", 0, null,
                "id", id(photo), "version", rev(photo)));
        DriveStore.Volume detached = volumes.remove(0);
        json(503, "item", null, "id", id(photo));
        assertEquals(1, json(200, "list", null, "id", "root").getJSONArray("items").length());
        volumes.add(detached);
        assertEquals("снимок ①.jpg", json(200, "item", null, "id", id(photo)).getString("name"));
    }

    @Test public void unplugBetweenDiscoveryAndRootListKeepsMainMemory() throws Exception {
        // USB mounts are enumerated first. Remove one after it has passed
        // validation but before the response is built, without relying on timing.
        drive = new DriveStore(() -> new AbstractList<DriveStore.Volume>() {
            @Override public int size() { return volumes.size(); }
            @Override public DriveStore.Volume get(int index) {
                if (index == 1 && usb.isDirectory()) assertTrue(usb.delete());
                return volumes.get(index);
            }
        });
        JSONArray page = json(200, "list", null, "id", "root").getJSONArray("items");
        assertEquals(1, page.length());
        assertEquals(MEMORY, id(page.getJSONObject(0)));
        json(503, "item", null, "id", USB);
        assertEquals(MEMORY, id(json(200, "item", null, "id", MEMORY)));
        drive = new DriveStore(() -> volumes);
        assertTrue(usb.mkdir());
        assertEquals(2, json(200, "list", null, "id", "root").getJSONArray("items").length());
    }

    @Test public void revocationWhileEnumeratingVolumesStillRejectsRootRequest() throws Exception {
        drive = new DriveStore(() -> {
            allowed = () -> false;
            return volumes;
        });
        json(401, "list", null, "id", "root");
    }

    @Test public void streamingRoundTripEditsAndMovesKeepConflictingFiles() throws Exception {
        JSONObject folder = create(MEMORY, "Проекты", null);
        byte[] payload = new byte[155555];
        new Random(7).nextBytes(payload);
        JSONObject file = create(id(folder), "план 🐻.zip", payload);
        assertEquals(payload.length, file.getLong("size"));
        assertEquals(id(folder), file.getString("parent"));
        assertArrayEquals(payload, request(200, "GET", "read", 0, null, "id", id(file), "version", rev(file)));
        json(409, "create", EMPTY, "parent", id(folder), "name", encode("план 🐻.zip"), "folder", "0");
        folder = json(200, "item", null, "id", id(folder));
        json(409, "delete", EMPTY, "id", id(folder), "version", rev(folder));
        JSONObject edited = json(200, "update", "OK".getBytes(UTF_8), "id", id(file), "version", rev(file));
        assertEquals(id(file), id(edited));
        assertNotEquals(rev(file), rev(edited));
        for (String op : new String[]{"update", "delete", "move"})
            json(412, op, EMPTY, "id", id(file), "version", rev(file));
        json(412, "read", null, "id", id(file), "version", rev(file));
        create(MEMORY, "taken", EMPTY);
        json(409, "move", EMPTY, "id", id(file), "version", rev(edited), "parent", MEMORY, "name", encode("taken"));
        json(403, "move", EMPTY, "id", id(file), "version", rev(edited), "parent", USB, "name", encode("bad"));
        JSONObject moved = json(200, "move", EMPTY, "id", id(file), "version", rev(edited),
                "parent", MEMORY, "name", encode("new.txt"));
        assertEquals(encode("memory/new.txt"), id(moved));
        assertArrayEquals("OK".getBytes(UTF_8), Files.readAllBytes(memory.toPath().resolve("new.txt")));
        json(404, "item", null, "id", id(file));
        json(200, "delete", EMPTY, "id", id(moved), "version", rev(moved));
        folder = json(200, "item", null, "id", id(folder));
        json(200, "delete", EMPTY, "id", id(folder), "version", rev(folder));
        assertArrayEquals(new String[]{"taken"}, memory.list());
    }

    @Test public void rejectsTraversalAliasesProtectedAndroidAndLinks() throws Exception {
        Path root = memory.toPath();
        Files.createDirectories(root.resolve("Android/data/pkg"));
        Files.createDirectories(root.resolve("Android/obb"));
        Files.createDirectories(root.resolve("Android/media"));
        Files.createSymbolicLink(root.resolve("link"), usb.toPath());
        Files.write(root.resolve(".natro-drive-hidden.part"), new byte[]{7});
        assertEquals(1, json(200, "list", null, "id", MEMORY).getJSONArray("items").length());
        String android = encode("memory/Android");
        JSONArray publicOnly = json(200, "list", null, "id", android).getJSONArray("items");
        assertEquals(1, publicOnly.length());
        assertEquals("media", publicOnly.getJSONObject(0).getString("name"));
        JSONObject folder = json(200, "item", null, "id", android);
        json(403, "move", EMPTY, "id", android, "version", rev(folder), "parent", MEMORY, "name", encode("different"));
        for (String hidden : new String[]{"Android/data/pkg", "Android/OBB", "Android/DATA.",
                "link", "link/secret", ".natro-drive-hidden.part"})
            json(403, "item", null, "id", encode("memory/" + hidden));
        for (String bad : new String[]{"..", ".", "/sdcard", "a/b", "a\\b", "a\nb", "x\0y"})
            json(400, "create", EMPTY, "parent", MEMORY, "name", encode(bad), "folder", "0");
        json(400, "item", null, "id", encode("memory/../usb"));
        json(400, "item", null, "id", MEMORY + "=");
        json(400, "item", null, "id", "_w");
        json(400, "delete", null, "id", MEMORY);
        json(400, "list?secret", null, "id", MEMORY);
        json(400, "list", null, "id", MEMORY, "offset", "-1");
        request(413, "POST", "create", (4L << 30) + 1, null);
        allowed = () -> false;
        json(401, "list", null, "id", "root");
        assertEquals(0, Objects.requireNonNull(usb.list()).length);
    }

    @Test public void paginatesInStableOrderSkippingHiddenEntries() throws Exception {
        for (int i = 203; i >= 0; --i) Files.createFile(memory.toPath().resolve("item-" + (1000 + i)));
        for (int i = 0; i < 5; ++i) Files.createFile(memory.toPath().resolve(".natro-drive-" + i));
        int index = 0;
        for (int count : new int[]{100, 100, 4}) {
            JSONObject page = json(200, "list", null, "id", MEMORY, "offset", String.valueOf(index));
            JSONArray items = page.getJSONArray("items");
            assertEquals(count, items.length());
            for (int i = 0; i < count; i++)
                assertEquals("item-" + (1000 + index++), items.getJSONObject(i).getString("name"));
            if (count == 100) assertEquals(index, page.getInt("next"));
            else assertFalse(page.has("next"));
        }
        assertEquals(204, index);
    }

    private static InputStream intercept(Runnable hook) {
        return new ByteArrayInputStream(new byte[]{1, 2}) {
            @Override public int read(byte[] b, int off, int len) {
                hook.run();
                return super.read(b, off, len);
            }
        };
    }

    @Test public void interruptedAndRevokedTransfersDoNotReplaceTheOriginal() throws Exception {
        JSONObject file = create(USB, "important", new byte[]{42});
        String[] headers = {"id", id(file), "version", rev(file)};
        request(400, "POST", "update", 2, new ByteArrayInputStream(new byte[]{1}), headers);
        request(401, "POST", "update", 2, intercept(() -> allowed = () -> false), headers);
        allowed = () -> true;
        request(503, "POST", "update", 2, intercept(() -> volumes.remove(0)), headers);
        assertArrayEquals(new String[]{"important"}, usb.list());
        assertArrayEquals(new byte[]{42}, Files.readAllBytes(usb.toPath().resolve("important")));
    }

    @Test public void rechecksDestinationAtCommitIncludingConcurrentCreation() throws Exception {
        Path target = memory.toPath().resolve("changed");
        Runnable change = () -> {
            try { Files.write(target, new byte[]{8, 8, 8}); }
            catch (IOException e) { throw new AssertionError(e); }
        };
        request(409, "POST", "create", 2, intercept(change), "parent", MEMORY, "folder", "0",
                "name", encode("changed"));
        assertArrayEquals(new byte[]{8, 8, 8}, Files.readAllBytes(target));
        JSONObject file = create(MEMORY, "old", new byte[]{9});
        request(412, "POST", "update", 2, intercept(() -> {
            try { Files.write(memory.toPath().resolve("old"), new byte[]{5, 5, 5}); }
            catch (IOException e) { throw new AssertionError(e); }
        }), "id", id(file), "version", rev(file));
        assertArrayEquals(new byte[]{5, 5, 5}, Files.readAllBytes(memory.toPath().resolve("old")));
        assertEquals(2, Objects.requireNonNull(memory.list()).length);
    }

    @Test public void blocksReparentingDuringUploadAndKeepsChildrenAfterRename() throws Exception {
        JSONObject parent = create(MEMORY, "folder", null);
        JSONObject result = new JSONObject(new String(request(200, "POST", "create", 2, intercept(() -> {
            try {
                JSONObject now = json(200, "item", null, "id", id(parent));
                json(409, "move", EMPTY, "id", id(now), "version", rev(now), "parent", MEMORY, "name", encode("other"));
                assertEquals(0, json(200, "list", null, "id", id(parent)).getJSONArray("items").length());
            } catch (Exception e) { throw new AssertionError(e); }
        }), "parent", id(parent), "name", encode("file"), "folder", "0"), UTF_8));
        assertEquals(encode("memory/folder/file"), id(result));
        JSONObject now = json(200, "item", null, "id", id(parent));
        JSONObject renamed = json(200, "move", EMPTY, "id", id(now), "version", rev(now),
                "parent", MEMORY, "name", encode("other"));
        JSONObject file = json(200, "list", null, "id", id(renamed)).getJSONArray("items").getJSONObject(0);
        assertEquals(encode("memory/other/file"), id(file));
        assertEquals(id(renamed), file.getString("parent"));
    }

    @Test public void revocationMidDownloadClosesShortWithoutAppendingAnError() throws Exception {
        byte[] payload = new byte[130000];
        Arrays.fill(payload, (byte) 77);
        JSONObject file = create(MEMORY, "test", payload);
        Map<String,String> headers = new HashMap<>();
        headers.put("x-natro-id", id(file));
        headers.put("x-natro-version", rev(file));
        LanHttpServer.Request r = new LanHttpServer.Request("GET", "/v1/read", "localhost", headers, 0, null);
        ByteArrayOutputStream sink = new ByteArrayOutputStream();
        drive.handle(r, sink, () -> sink.size() < 30000);
        byte[] response = sink.toByteArray();
        String wire = new String(response, java.nio.charset.StandardCharsets.ISO_8859_1);
        int body = wire.indexOf("\r\n\r\n") + 4;
        assertTrue(wire.contains("Content-Length: 130000\r\n"));
        assertTrue(response.length - body < payload.length);
        assertArrayEquals(Arrays.copyOf(payload, 65536), Arrays.copyOfRange(response, body, response.length));
    }

    @Test public void rejectsReplacementByLinkDuringUpload() throws Exception {
        JSONObject file = create(MEMORY, "file", new byte[]{0});
        Path other = Files.write(usb.toPath().resolve("outside"), new byte[]{6});
        Path target = memory.toPath().resolve("file");
        request(403, "POST", "update", 2, intercept(() -> {
            try {
                Files.delete(target);
                Files.createSymbolicLink(target, other);
            } catch (IOException e) { throw new AssertionError(e); }
        }), "id", id(file), "version", rev(file));
        assertArrayEquals(new byte[]{6}, Files.readAllBytes(other));
        assertTrue(Files.isSymbolicLink(target));
        assertArrayEquals(new String[]{"file"}, memory.list());
    }
}
