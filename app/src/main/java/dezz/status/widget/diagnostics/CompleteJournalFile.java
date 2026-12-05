/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** Bounded newline framing. Caller owns writer serialization; readers never alter the file. */
public final class CompleteJournalFile {
    public static final int MAX_RECORD_BYTES = 16_384;
    public static final int MAX_READ_BYTES = 16_000_000;
    private static final int REPAIR_SCAN_BYTES = 65_536;
    private CompleteJournalFile() {}

    /** mkdirs may lose a race to another journal writer that created the same directory. */
    public static boolean ensureDirectory(File directory) {
        return directory.isDirectory() || directory.mkdirs() || directory.isDirectory();
    }

    public static final class ReadResult {
        public final List<String> lines = new ArrayList<>();
        public long windowSkippedBytes, partialTailBytes, malformedRecords, overlongRecords, evictedLines;
    }

    /** Background writer only. Preserve complete records, discard a torn suffix before appending. */
    public static long repairTail(File file) throws IOException {
        if (!file.isFile()) return 0;
        try (RandomAccessFile io = new RandomAccessFile(file, "rw")) {
            long size = io.length();
            if (size == 0) return 0;
            io.seek(size - 1);
            if (io.read() == '\n') return 0;
            int count = (int) Math.min(size, REPAIR_SCAN_BYTES);
            byte[] tail = new byte[count];
            long start = size - count;
            io.seek(start); io.readFully(tail);
            for (int i = count - 1; i >= 0; i--) {
                if (tail[i] == '\n') {
                    long complete = start + i + 1;
                    io.setLength(complete);
                    return size - complete;
                }
            }
            // A small file with no delimiter is entirely incomplete. Refuse to guess a boundary
            // outside the bounded scan of an oversized damaged file; caller reports the failure.
            if (start != 0) throw new IOException("journal_tail_repair_limit");
            io.setLength(0);
            return size;
        }
    }

    public static ReadResult readComplete(File file, int maximumLines) throws IOException {
        ReadResult result = new ReadResult();
        if (!file.isFile()) return result;
        int keep = Math.max(1, Math.min(1_600, maximumLines));
        ArrayDeque<String> retained = new ArrayDeque<>(keep);
        try (RandomAccessFile input = new RandomAccessFile(file, "r")) {
            // A writer may append while this snapshot is read. Never consume its partial suffix
            // or chase a moving EOF. A following export can include the completed record.
            long size = input.length();
            long start = Math.max(0, size - MAX_READ_BYTES);
            boolean skipPrefix = false;
            if (start > 0) { input.seek(start - 1); skipPrefix = input.read() != '\n'; }
            result.windowSkippedBytes = start;
            input.seek(start);
            long remaining = size - start, recordBytes = 0;
            ByteArrayOutputStream record = new ByteArrayOutputStream(256);
            byte[] buffer = new byte[8_192];
            while (remaining > 0) {
                int count = input.read(buffer, 0, (int) Math.min(buffer.length, remaining));
                if (count < 0) break; // Concurrent truncate/replace: retain only complete lines read.
                remaining -= count;
                for (int i = 0; i < count; i++) {
                    byte value = buffer[i];
                    if (skipPrefix) {
                        result.windowSkippedBytes++;
                        if (value == '\n') skipPrefix = false;
                        continue;
                    }
                    if (value == '\n') {
                        if (recordBytes > MAX_RECORD_BYTES) result.overlongRecords++;
                        else {
                            try {
                                String line = StandardCharsets.UTF_8.newDecoder()
                                        .decode(ByteBuffer.wrap(record.toByteArray())).toString();
                                if (retained.size() >= keep) { retained.removeFirst(); result.evictedLines++; }
                                retained.addLast(line);
                            } catch (CharacterCodingException malformed) { result.malformedRecords++; }
                        }
                        record.reset(); recordBytes = 0;
                    } else {
                        recordBytes++;
                        if (recordBytes <= MAX_RECORD_BYTES) record.write(value);
                    }
                }
            }
            result.partialTailBytes = recordBytes;
        }
        result.lines.addAll(retained);
        return result;
    }
}
