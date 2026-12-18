package ru.natro.renewallab;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Read-only candidate selection. Metadata is untrusted until Trial validates
 * this exact buffer against fresh evidence from the paired phone. */
final class AutoInbox {
    private AutoInbox() {}
    private static final int MAX_FILES = 32;
    private static final long MAX_BYTES = 4L * 1024 * 1024;

    private static List<ProfileInbox.Item> snapshot(File root) throws IOException {
        ProfileInbox.Result scan = ProfileInbox.scanIncoming(root);
        if (!scan.incomingReadable || scan.truncated || scan.items.size() > MAX_FILES)
            throw new IOException();
        long size = 0;
        for (ProfileInbox.Item item : scan.items)
            if ((size += item.size) > MAX_BYTES) throw new IOException();
        return scan.items;
    }

    // Do not choose from a changing directory. Names shown by the manual
    // chooser can coincide after stripping the transfer UUID.
    private static void checkSnapshot(File root, List<ProfileInbox.Item> before) throws IOException {
        List<ProfileInbox.Item> after = snapshot(root);
        if (before.size() != after.size()) throw new IOException();
        for (ProfileInbox.Item item : before) {
            boolean found = false;
            for (ProfileInbox.Item current : after)
                if (item.sameFile(current)) { found = true; break; }
            if (!found) throw new IOException();
        }
    }

    /** Returns null only after a complete scan with no newer matching file.
     * The caller owns and must clear the returned bytes. */
    static byte[] pick(File storageRoot, Profiles.Entry latest) throws IOException {
        byte[] selected = null;
        try {
            if (latest == null || !latest.isTest() || latest.expiry == null ||
                    latest.team.isEmpty() || !Profiles.isTest(latest.bundle())) throw new IOException();
            List<ProfileInbox.Item> files = snapshot(storageRoot);
            LocalDateTime newest = latest.expiry;
            Map<LocalDateTime,String> seen = new HashMap<>();
            for (ProfileInbox.Item file : files) {
                if (Thread.currentThread().isInterrupted()) throw new IOException();
                byte[] raw = null;
                try {
                    try (InputStream in = file.open()) { raw = Trial.load(in); }
                    if (raw.length != file.size) throw new IOException();
                    Profiles.Report parsed = Profiles.inspect(Collections.singletonList(raw));
                    if (!parsed.complete || parsed.entries.size() > 1) throw new IOException();
                    if (parsed.entries.isEmpty()) continue;
                    Profiles.Entry entry = parsed.entries.get(0);
                    if (!entry.isTest() || !latest.appId.equals(entry.appId)
                            || !latest.team.equals(entry.team) || !entry.expiry.isAfter(latest.expiry))
                        continue;
                    String prior = seen.put(entry.expiry, entry.digest);
                    if (prior != null && !entry.digest.equals(prior)) throw new IOException();
                    if (entry.expiry.isAfter(newest)) {
                        if (selected != null) Arrays.fill(selected, (byte)0);
                        selected = raw;
                        raw = null;
                        newest = entry.expiry;
                    }
                } finally {
                    if (raw != null) Arrays.fill(raw, (byte)0);
                }
            }
            checkSnapshot(storageRoot, files);
            if (Thread.currentThread().isInterrupted()) throw new IOException();
            byte[] result = selected;
            selected = null;
            return result;
        } catch (IOException | RuntimeException ignored) {
            // I/O exceptions may embed paths and parser errors may embed identifiers.
            throw new IOException();
        } finally {
            if (selected != null) Arrays.fill(selected, (byte)0);
        }
    }
}
