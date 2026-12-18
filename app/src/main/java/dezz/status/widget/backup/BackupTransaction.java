/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.backup;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.*;
import org.json.*;

/** Recoverable file-set transaction. Callers must coordinate writers for capture and stop them for restore. */
public final class BackupTransaction {
    public interface FaultProbe { void afterStep(int step) throws IOException; }
    public interface SnapshotFreeze { AutoCloseable acquire() throws Exception; }
    public interface Participant {
        void apply(JSONObject metadata) throws Exception;
        void finish(JSONObject metadata, boolean committed) throws Exception;
    }
    private Participant participant;
    public BackupTransaction withParticipant(Participant value) {participant=value;return this;}
    private final File journalDirectory;
    private final Map<String, File> roots;
    private final Map<String, Set<String>> exclusions;
    private final FaultProbe probe;
    private Set<String> localRecords = Collections.emptySet();

    // A full export still documents these records. Neither replacement nor user-initiated
    // undo may write or delete either generation, even for points created before this policy.
    BackupTransaction preserveLocalRecords(Set<String> names) {
        Set<String> paths = new HashSet<>();
        for (String owner : Arrays.asList("ce_prefs", "de_prefs")) {
            for (String name : names) {
                paths.add(owner + "/" + name);
                paths.add(owner + "/" + name + ".bak");
            }
        }
        localRecords = Collections.unmodifiableSet(paths);
        return this;
    }
    private int step;

    public BackupTransaction(File journalDirectory, Map<String, File> roots,
                             Map<String, Set<String>> exclusions, FaultProbe probe) {
        this.journalDirectory = journalDirectory;
        this.roots = new LinkedHashMap<>(roots);
        this.exclusions = new LinkedHashMap<>();
        for (String name : this.roots.keySet())
            this.exclusions.put(name, new LinkedHashSet<>(exclusions.getOrDefault(name, Collections.emptySet())));
        this.probe = probe == null ? ignored -> {} : probe;
    }

    /** The exclusion policy comes from the local application, never a list supplied in the archive. */
    public BackupTransaction forSnapshot(Map<String, Set<String>> additionalExclusions) throws IOException {
        return forRestore(new JSONArray(roots.keySet()), additionalExclusions);
    }

    /** A volume first attached after the export is outside the replacement, even if it has new files. */
    public BackupTransaction forRestore(JSONArray sourceNamespaces, Map<String, Set<String>> additionalExclusions)
            throws IOException {
        Map<String, File> selected = new LinkedHashMap<>();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < sourceNamespaces.length(); i++) {
            Object value = sourceNamespaces.opt(i);
            if (!(value instanceof String) || !seen.add((String) value))
                throw new IOException("Invalid or duplicate storage namespace");
            String name = (String) value;
            if (roots.containsKey(name)) selected.put(name, roots.get(name));
            // A removable volume may have been empty. Every actual file is checked by target() before apply.
            else if (!name.matches("external_[0-9]+")) throw new IOException("Unavailable storage: " + name);
        }
        if (selected.isEmpty()) throw new IOException("No available backup namespaces");
        BackupTransaction scoped = new BackupTransaction(journalDirectory, selected, exclusions, probe)
                .withParticipant(participant);
        scoped.localRecords = localRecords;
        for (String name : selected.keySet()) {
            for (String path : additionalExclusions.getOrDefault(name, Collections.emptySet()))
                scoped.exclusions.get(name).add(BackupFiles.safePath(path));
        }
        return scoped;
    }

    // Android recycles removable-volume indices. Bind backups and local undo points to
    // the original mount path, without ever using an archive-provided path as a target.
    JSONObject removableRoots() throws Exception {
        JSONObject mounts = new JSONObject();
        for (Map.Entry<String,File> root : roots.entrySet())
            if (root.getKey().startsWith("external_") && !root.getKey().equals("external_0"))
                mounts.put(root.getKey(),root.getValue().getCanonicalPath());
        return mounts;
    }

    void verifyVolumes(JSONObject metadata) throws Exception {
        if (!metadata.has("removableRoots")) return;
        JSONObject mounts=metadata.getJSONObject("removableRoots");
        for (Iterator<String> it=mounts.keys(); it.hasNext();) {
            String name=it.next();
            File target=roots.get(name);
            if (target!=null && !target.getCanonicalPath().equals(mounts.getString(name)))
                throw new IOException("Подключён другой съёмный накопитель. Верните прежний носитель.");
        }
    }

    /** Undo must leave the same non-settings paths alone, including after a process restart. */
    public BackupTransaction forRollback() throws Exception {
        JSONObject point = json(new File(journalDirectory, "last-rollback.json"));
        verifyVolumes(point);
        if (!point.has("namespaces")) {
            // Older full undo points have no volume list. A later USB drive cannot be distinguished
            // from a previously empty one: preserve its contents in the absence of an archived file.
            Set<String> legacy = new LinkedHashSet<>(roots.keySet());
            legacy.removeIf(name -> name.startsWith("external_"));
            for (String path : checkedRollback(rollbackId(point.getString("id"))).keySet()) {
                int slash = path.indexOf('/');
                if (slash > 0) legacy.add(path.substring(0, slash));
            }
            return forRestore(new JSONArray(legacy), Collections.emptyMap());
        }
        JSONObject paths = point.getJSONObject("excluded");
        Map<String, Set<String>> preserved = new LinkedHashMap<>();
        JSONArray names = point.getJSONArray("namespaces");
        for (int i = 0; i < names.length(); i++) {
            String name = names.getString(i);
            JSONArray entries = paths.getJSONArray(name);
            Set<String> excluded = new LinkedHashSet<>();
            for (int j = 0; j < entries.length(); j++) excluded.add(entries.getString(j));
            preserved.put(name, excluded);
        }
        return forRestore(names, preserved);
    }

    private JSONObject rollbackPoint(String id) throws Exception {
        JSONObject paths = new JSONObject();
        for (String name : roots.keySet()) paths.put(name, new JSONArray(exclusions.get(name)));
        return new JSONObject().put("id", id).put("namespaces", new JSONArray(roots.keySet()))
                .put("removableRoots",removableRoots()).put("excluded", paths);
    }

    public Map<String, File> currentFiles() throws IOException {
        Map<String, File> files = new LinkedHashMap<>();
        for (Map.Entry<String, File> root : roots.entrySet()) {
            BackupFiles.safePath(root.getKey());
            walk(root.getKey(), root.getValue(), "", files);
        }
        return files;
    }

    private void walk(String owner, File file, String relative, Map<String, File> files) throws IOException {
        if (exclusions.getOrDefault(owner, Collections.emptySet()).contains(relative)) return;
        if (Files.isSymbolicLink(file.toPath())) throw new IOException("Symlink in application storage");
        if (relative.isEmpty() && Files.notExists(file.toPath())) return;
        if (!relative.isEmpty()) BackupFiles.safePath(owner + "/" + relative);
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children == null) throw new IOException("Cannot inspect application storage");
            Arrays.sort(children, Comparator.comparing(File::getName));
            for (File child : children) walk(owner, child, relative.isEmpty() ? child.getName()
                    : relative + "/" + child.getName(), files);
        } else if (file.isFile()) {
            if (relative.isEmpty()) throw new IOException("Storage root must be a directory");
            if (files.size() >= BackupFiles.MAX_FILES || file.length() > BackupFiles.MAX_FILE_BYTES)
                throw new IOException("Application file limit exceeded");
            files.put(owner + "/" + relative, file);
        } else throw new IOException("Unknown application storage entry");
    }

    private File target(String path) throws IOException {
        BackupFiles.safePath(path); int slash = path.indexOf('/');
        if (slash < 1) throw new IOException("Storage namespace missing");
        String owner = path.substring(0, slash), relative = path.substring(slash + 1);
        File root = roots.get(owner);
        if (root == null) throw new IOException("Unknown storage namespace: " + owner);
        for (String excluded : exclusions.getOrDefault(owner, Collections.emptySet()))
            if (relative.equals(excluded) || relative.startsWith(excluded + "/") || excluded.startsWith(relative + "/"))
                throw new IOException("Archive targets a protected path");
        return BackupFiles.child(root, relative);
    }

    private static void requireEmpty(File emptyDestination) throws IOException {
        BackupFiles.directory(emptyDestination);
        String[] existing = emptyDestination.list();
        if (existing == null || existing.length != 0) throw new IOException("Snapshot must be empty");
    }

    public void snapshot(File emptyDestination) throws IOException {
        requireEmpty(emptyDestination);
        copyFiles(currentFiles(), emptyDestination, true);
        verifySnapshot(emptyDestination);
    }

    private static void copyFiles(Map<String, File> source, File destination, boolean durable) throws IOException {
        long total = 0;
        for (File file : source.values()) total += file.length();
        if (total > BackupFiles.MAX_TOTAL_BYTES) throw new IOException("Snapshot too large");
        if (total > destination.getUsableSpace()) throw new IOException("Недостаточно места для снимка настроек");
        for (Map.Entry<String, File> entry : source.entrySet()) {
            File target = BackupFiles.child(destination, entry.getKey());
            if (durable) {
                BackupFiles.atomicCopy(entry.getValue(), target);
            } else {
                // Ephemeral private staging is discarded on any failure. Avoid a per-file fsync while
                // preferences are paused. The final encrypted archive is separately read back.
                BackupFiles.directory(target.getParentFile());
                try (InputStream in = Files.newInputStream(entry.getValue().toPath(), java.nio.file.LinkOption.NOFOLLOW_LINKS);
                     OutputStream out = Files.newOutputStream(target.toPath(), StandardOpenOption.CREATE_NEW)) {
                    BackupFiles.copy(in, out, BackupFiles.MAX_FILE_BYTES);
                }
            }
        }
    }

    // These files need the same writer fence as preferences. Every other new file is still captured
    // automatically. A change to such a file during capture invalidates the entire attempt.
    private static final List<String> CATALOG = Arrays.asList("spruthub_catalog_v1.json",
            "spruthub_catalog_v1.json.bak", "spruthub_catalog_v1.json.new");

    private Map<String, File> frozenFiles() throws IOException {
        Map<String, File> files = new LinkedHashMap<>();
        for (Map.Entry<String, File> root : roots.entrySet()) {
            String owner = root.getKey();
            if (owner.endsWith("_prefs")) walk(owner, root.getValue(), "", files);
            if (owner.equals("de_files")) {
                for (String name : CATALOG) {
                    File file = BackupFiles.child(root.getValue(), name);
                    if (!Files.notExists(file.toPath())) walk(owner, file, name, files);
                }
            }
        }
        return files;
    }

    /** Copy large assets outside the caller's time-bounded writer fence. No partial result is usable. */
    public void liveSnapshot(File emptyDestination, SnapshotFreeze freeze) throws Exception {
        requireEmpty(emptyDestination);
        BackupTransaction stable = new BackupTransaction(journalDirectory, roots, exclusions, probe);
        stable.roots.keySet().removeIf(name -> name.endsWith("_prefs"));
        if (stable.roots.containsKey("de_files")) stable.exclusions.get("de_files").addAll(CATALOG);
        Map<String, File> assets = stable.currentFiles();
        copyFiles(assets, emptyDestination, false);
        Map<String, File> frozen;
        try (AutoCloseable ignored = Objects.requireNonNull(freeze.acquire())) {
            frozen = frozenFiles();
            copyFiles(frozen, emptyDestination, false);
            verifyContents(frozen, emptyDestination);
            if (!frozen.keySet().equals(frozenFiles().keySet())) throw new IOException("Settings changed during freeze");
        }
        Set<String> expected = new HashSet<>(assets.keySet());
        expected.addAll(frozen.keySet());
        if (!expected.equals(BackupFiles.inventory(emptyDestination).keySet()))
            throw new IOException("Incomplete staged settings");
        verifyContents(assets, emptyDestination);
        if (!assets.keySet().equals(stable.currentFiles().keySet())) throw new IOException("Files changed during backup");
    }

    /** Catch same-name rewrites of an earlier file while a later, larger file was being copied. */
    public void verifySnapshot(File snapshot) throws IOException {
        if (!snapshot.isDirectory()) throw new IOException("Snapshot is unavailable");
        Map<String, File> staged = BackupFiles.inventory(snapshot);
        Map<String, File> live = currentFiles();
        if (!staged.keySet().equals(live.keySet())) throw new IOException("Storage changed during snapshot");
        verifyContents(live, snapshot);
        if (!staged.keySet().equals(currentFiles().keySet())) throw new IOException("Storage changed during verification");
    }

    private static void verifyContents(Map<String,File> live, File snapshot) throws IOException {
        for (Map.Entry<String, File> entry : live.entrySet()) {
            File staged = BackupFiles.child(snapshot, entry.getKey());
            File source = entry.getValue();
            if (Files.isSymbolicLink(source.toPath()) || staged.length() != source.length()
                    || !BackupFiles.sha256(source).equals(BackupFiles.sha256(staged)))
                throw new IOException("Storage contents changed during snapshot");
        }
    }

    public boolean hasUnfinishedRestore() { return new File(journalDirectory, "journal.json").isFile(); }
    public boolean hasRollbackPoint() { return new File(journalDirectory, "last-rollback.json").isFile(); }

    public JSONObject rollbackParticipant() throws Exception {
        String id=rollbackId(json(new File(journalDirectory,"last-rollback.json")).getString("id"));
        return json(new File(journalDirectory,"rollback-"+id+"-participant.json"));
    }

    public void copyRollbackPoint(File destination) throws Exception {
        String id=rollbackId(json(new File(journalDirectory,"last-rollback.json")).getString("id"));
        Map<String,File> originals = checkedRollback(id);
        requireEmpty(destination);
        for (Map.Entry<String,File> file : originals.entrySet()) {
            if (localRecords.contains(file.getKey())) continue;
            target(file.getKey());
            File copy = BackupFiles.child(destination, file.getKey());
            BackupFiles.atomicCopy(file.getValue(), copy);
            if (!BackupFiles.sha256(file.getValue()).equals(BackupFiles.sha256(copy)))
                throw new IOException("Rollback staging read-back differs");
        }
    }

    public void apply(File checkedSnapshot, JSONObject metadata) throws Exception {
        if (hasUnfinishedRestore()) throw new IOException("Recover the previous transaction first");
        if (!checkedSnapshot.isDirectory()) throw new IOException("Restore stage is missing");
        // Invalid input must not replace the user's previous undo point or leave an unrecoverable journal.
        Map<String, File> replacement = BackupFiles.inventory(checkedSnapshot);
        replacement.keySet().removeAll(localRecords);
        for (String path : replacement.keySet()) {
            File destination = target(path);
            if (destination.exists() && !destination.isFile()) throw new IOException("Restore target is not a file");
            File parent = destination.getParentFile();
            while (parent != null && !parent.exists()) parent = parent.getParentFile();
            if (parent == null || !parent.isDirectory()) throw new IOException("Restore target parent is unavailable");
        }
        BackupFiles.directory(journalDirectory);
        String rollbackId = UUID.randomUUID().toString();
        File rollback = new File(journalDirectory, "rollback-" + rollbackId);
        snapshot(rollback);
        JSONObject old = BackupArchive.manifest(rollback, new JSONObject());
        writeRecord(new File(journalDirectory, "rollback-" + rollbackId + ".json"), old);
        JSONObject participantBefore=metadata.optJSONObject("participantBefore");
        writeRecord(new File(journalDirectory,"rollback-"+rollbackId+"-participant.json"),
                participantBefore==null?new JSONObject():participantBefore);
        LinkedHashSet<String> affected = new LinkedHashSet<>(checkedRollback(rollbackId).keySet());
        affected.addAll(replacement.keySet());
        affected.removeAll(localRecords);
        for (String path : affected) target(path);
        JSONObject journal = new JSONObject().put("schema", 1).put("phase", "PREPARED")
                .put("affected", new JSONArray(affected)).put("replacement", metadata).put("rollbackId", rollbackId)
                .put("removableRoots",removableRoots());
        writeRecord(new File(journalDirectory, "last-rollback.json"), rollbackPoint(rollbackId));
        writeJournal(journal); probe.afterStep(++step);
        journal.put("phase", "APPLYING"); writeJournal(journal); probe.afterStep(++step);
        for (String path : affected) {
            File source = replacement.get(path), destination = target(path);
            if (source == null) BackupFiles.delete(destination);
            else BackupFiles.atomicCopy(source, destination, ".natro-restore-" + rollbackId);
            probe.afterStep(++step);
        }
        Map<String, File> written = currentFiles();
        written.keySet().removeAll(localRecords);
        if (!written.keySet().equals(replacement.keySet())) throw new IOException("Restore inventory read-back differs");
        for (String path : replacement.keySet()) if (!BackupFiles.sha256(replacement.get(path)).equals(BackupFiles.sha256(target(path))))
            throw new IOException("Restore read-back differs");
        if(participant!=null)participant.apply(metadata);
        journal.put("phase", "COMMITTED"); writeJournal(journal); probe.afterStep(++step);
        if(participant!=null)participant.finish(metadata,true);
        BackupFiles.delete(new File(journalDirectory, "journal.json"));
    }

    public void recover() throws Exception {
        File journalFile = new File(journalDirectory, "journal.json");
        if (!journalFile.isFile()) return;
        JSONObject journal = json(journalFile);
        if (journal.getInt("schema") != 1) throw new IOException("Unknown recovery journal");
        if (journal.getString("phase").equals("COMMITTED")) {
            if(participant!=null)participant.finish(journal.optJSONObject("replacement"),true);
            BackupFiles.delete(journalFile); return;
        }
        verifyVolumes(journal);
        restoreRollback(journal.getJSONArray("affected"), journal.getString("rollbackId"));
        if(participant!=null)participant.finish(journal.optJSONObject("replacement"),false);
        BackupFiles.delete(journalFile);
    }

    public void rollback() throws Exception {
        if (hasUnfinishedRestore()) { recover(); return; }
        String rollbackId = rollbackId(json(new File(journalDirectory, "last-rollback.json")).getString("id"));
        BackupTransaction scoped = forRollback();
        LinkedHashSet<String> affected = new LinkedHashSet<>(scoped.currentFiles().keySet());
        affected.addAll(checkedRollback(rollbackId).keySet());
        affected.removeAll(localRecords);
        for (String path : affected) scoped.target(path);
        JSONObject journal = new JSONObject().put("schema", 1).put("phase", "ROLLBACK")
                .put("affected", new JSONArray(affected)).put("rollbackId", rollbackId)
                .put("removableRoots",scoped.removableRoots());
        writeJournal(journal); scoped.restoreRollback(journal.getJSONArray("affected"), journal.getString("rollbackId"));
        BackupFiles.delete(new File(journalDirectory, "journal.json"));
    }

    private static String rollbackId(String value) throws IOException {
        if (!value.matches("[a-f0-9-]{36}")) throw new IOException("Invalid rollback generation");
        return value;
    }

    private Map<String,File> checkedRollback(String id) throws Exception {
        JSONObject manifest = json(new File(journalDirectory, "rollback-" + id + ".json"));
        File rollback = new File(journalDirectory, "rollback-" + id);
        if (!rollback.isDirectory() || manifest.getInt("format") != BackupArchive.FORMAT)
            throw new IOException("Rollback point unavailable");
        Map<String, File> originals = BackupFiles.inventory(rollback);
        JSONArray records = manifest.getJSONArray("files");
        if (records.length() != originals.size()) throw new IOException("Rollback point is incomplete");
        Set<String> seen = new HashSet<>();
        long bytes = 0;
        for (int index = 0; index < records.length(); index++) {
            JSONObject record = records.getJSONObject(index);
            String path = record.getString("path");
            File file = originals.get(path);
            if (file == null || !seen.add(path) || file.length() != record.getLong("bytes")
                    || !BackupFiles.sha256(file).equals(record.getString("sha256")))
                throw new IOException("Rollback point is corrupt");
            bytes += file.length();
        }
        if (manifest.getLong("totalBytes") != bytes) throw new IOException("Rollback size differs");
        return originals;
    }

    private void restoreRollback(JSONArray affected, String rawId) throws Exception {
        String id = rollbackId(rawId);
        Map<String, File> originals = checkedRollback(id);
        // Validate the complete original first. A retained historical permission is
        // evidence only, never authority to overwrite the current device decision.
        originals.keySet().removeAll(localRecords);
        Set<String> paths = new LinkedHashSet<>();
        for (int index = 0; index < affected.length(); index++) {
            String path = affected.getString(index);
            if (localRecords.contains(path)) continue;
            if (!paths.add(path)) throw new IOException("Duplicate rollback target");
            target(path);
        }
        if (!paths.containsAll(originals.keySet())) throw new IOException("Incomplete recovery journal");
        for (String path : paths) {
            File original = originals.get(path), destination = target(path);
            BackupFiles.delete(BackupFiles.temporary(destination, ".natro-restore-" + id));
            if (original == null) BackupFiles.delete(destination);
            else BackupFiles.atomicCopy(original, destination, ".natro-restore-" + id);
            probe.afterStep(++step);
        }
        for (String path : paths) {
            File original = originals.get(path), restored = target(path);
            if (original == null ? !Files.notExists(restored.toPath())
                    : !BackupFiles.sha256(original).equals(BackupFiles.sha256(restored)))
                throw new IOException("Rollback read-back differs");
        }
    }

    private void writeJournal(JSONObject journal) throws IOException {
        writeRecord(new File(journalDirectory, "journal.json"), journal);
    }
    private static void writeRecord(File file, JSONObject value) throws IOException {
        String text = value.toString();
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > 16 * 1024 * 1024) throw new IOException("Recovery metadata too large");
        BackupJson.validate(text);
        BackupFiles.atomicWrite(file, bytes);
    }
    private static JSONObject json(File file) throws Exception {
        String text = new String(BackupFiles.read(file, 16 * 1024 * 1024), StandardCharsets.UTF_8);
        BackupJson.validate(text); return new JSONObject(text);
    }
}
