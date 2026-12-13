/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone.transport.v2.android;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/**
 * Passive Android 9 btsnooz v2 evidence. The controller does not identify a package,
 * GATT client, or the reason the host sent a cancel. Never export frames or addresses.
 */
final class AncsHciSummaryV2 {
    private static final String BEGIN = "--- BEGIN:BTSNOOP_LOG_SUMMARY";
    private static final String END = "--- END:BTSNOOP_LOG_SUMMARY";
    private static final Pattern HEADER = Pattern.compile(
            Pattern.quote(BEGIN) + " \\(([0-9]{1,6}) bytes in\\) ---\\r?\\n");
    private static final Pattern PEER = Pattern.compile("[0-9a-fA-F]{2}(:[0-9a-fA-F]{2}){5}");
    private static final int MAX_BYTES = 256 * 1024;
    private static final int CREATE = 0x200d, EXT_CREATE = 0x2043, CANCEL = 0x200e;
    private static final long NEAR_MS = 100L;
    static final long POST_133_MS = 500L;

    private AncsHciSummaryV2() {}

    static String summarize(String dump, String peer, long firstRequestWallMs, long callbackWallMs) {
        return summarize(dump, peer, firstRequestWallMs, callbackWallMs, false);
    }

    static String summarize(String dump, String peer, long firstRequestWallMs, long callbackWallMs,
                            boolean contextOnly) {
        return summarize(dump, peer, firstRequestWallMs, callbackWallMs, contextOnly, false);
    }

    /** Only the 133 postmortem may follow a previously accepted direct request past receipt.
     * A late controller event is context. It cannot change the prior Android callback. */
    static String summarize(String dump, String peer, long firstRequestWallMs, long callbackWallMs,
                            boolean contextOnly, boolean follow133) {
        if (dump == null || peer == null || !PEER.matcher(peer).matches()
                || "00:00:00:00:00:00".equals(peer) || "FF:FF:FF:FF:FF:FF".equalsIgnoreCase(peer)
                || firstRequestWallMs <= 0 || callbackWallMs < firstRequestWallMs) {
            return "hci=unavailable";
        }
        int begin = dump.indexOf(BEGIN), end = dump.indexOf(END);
        if (begin < 0 && end < 0) return "hci=absent";
        if (begin != dump.lastIndexOf(BEGIN) || end != dump.lastIndexOf(END)) return "hci=ambiguous";
        int footer = end + END.length() + 4;
        if (begin < 0 || end <= begin || end - begin > MAX_BYTES * 2
                || (begin > 0 && dump.charAt(begin - 1) != '\n') || dump.charAt(end - 1) != '\n'
                || !dump.startsWith(END + " ---", end) || (footer < dump.length()
                && dump.charAt(footer) != '\n' && !dump.startsWith("\r\n", footer))) {
            return "hci=invalid";
        }
        try {
            Matcher header = HEADER.matcher(dump).region(begin, end);
            if (!header.lookingAt()) return "hci=invalid";
            String body = dump.substring(header.end(), end).replace("\r", "").replace("\n", "");
            if ((body.length() & 3) != 0) return "hci=invalid";
            byte[] raw = Base64.getDecoder().decode(body);
            if (raw.length < 9 || raw[0] != 2) return "hci=invalid";
            int size = Integer.parseInt(header.group(1));
            if (size == 0 && raw.length == 9) return "hci=empty";
            if (size <= 0 || size > MAX_BYTES) return "hci=invalid";
            long lastUs = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).getLong(1);
            ByteBuffer records = inflate(raw, size);
            long firstUs = firstTimestamp(records, lastUs);
            if (firstUs <= 0) return "hci=invalid";
            long target = Long.parseLong(peer.replace(":", ""), 16);
            return match(records, firstUs, target, firstRequestWallMs, callbackWallMs,
                    contextOnly, follow133 && !contextOnly);
        } catch (RuntimeException | DataFormatException malformed) {
            return "hci=invalid";
        }
    }

    private static ByteBuffer inflate(byte[] raw, int size) throws DataFormatException {
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(raw, 9, raw.length - 9);
            byte[] decoded = new byte[size + 1]; // allow a final checksum read, reject extra output
            int used = 0;
            while (!inflater.finished() && used < decoded.length) {
                int n = inflater.inflate(decoded, used, decoded.length - used);
                if (n == 0) break;
                used += n;
            }
            if (!inflater.finished() || inflater.getRemaining() != 0 || used != size) {
                throw new DataFormatException();
            }
            return ByteBuffer.wrap(decoded, 0, size).order(ByteOrder.LITTLE_ENDIAN);
        } finally {
            inflater.end();
        }
    }

    // Pie stores microseconds despite the *_ms field names. The oldest delta may
    // refer to an evicted packet. Validate every boundary before matching anything.
    private static long firstTimestamp(ByteBuffer data, long lastUs) {
        while (data.hasRemaining()) {
            int at = data.position();
            int size = (data.getShort() & 0xffff) - 1; // length includes the type byte
            int original = (data.getShort() & 0xffff) - 1;
            long delta = data.getInt() & 0xffffffffL;
            int type = data.get() & 0xff;
            if (at != 0) {
                if (delta > lastUs) return -1;
                lastUs -= delta;
            }
            if (size < 1 || size > original || size > data.remaining()) return -1;
            int p = data.position();
            if (type == 0x20 || type == 0x10) {
                int header = type == 0x20 ? 3 : 2;
                if (size != original || size < header
                        || size != header + (data.get(p + header - 1) & 0xff)) return -1;
            } else if ((type != 0x11 && type != 0x21) || size < 4
                    || original != 4 + (data.getShort(p + 2) & 0xffff)) {
                return -1; // Pie retains ACL prefixes and drops SCO
            }
            data.position(p + size);
        }
        data.rewind();
        return lastUs;
    }

    private static boolean peerMatches(ByteBuffer b, int p, long target) {
        for (int i = 0; i < 6; i++) {
            if (b.get(p + i) != (byte) (target >>> (8 * i))) return false;
        }
        return true;
    }

    private static String hex(int status) {
        return "0x" + (status < 16 ? "0" : "") + Integer.toHexString(status);
    }

    private enum Step { START, COMMAND, ACCEPTED, CANCEL_SENT, CANCEL_ACK, DONE }

    /** Only validated steps of one peer-matched sequence. Times are relative to the first
     * request on this wrapper, including when connect() was reasserted in the meantime. */
    private static final class Trace {
        final long start;
        final boolean extended;
        Step step = Step.START;
        long created = -1, commandStatus = -1, cancel = -1, cancelAck = -1, terminal = -1;

        Trace(long start, boolean extended) {
            this.start = start;
            this.extended = extended;
        }

        String conflict(String reason) {
            return extended ? describe("hci=ambiguous, hci_conflict=" + reason) : "hci=ambiguous";
        }

        String describe(String result) {
            if (!extended) return result;
            return result + ", hci_last_step=" + step
                    + time("create", created) + time("command_status", commandStatus)
                    + time("cancel", cancel) + time("cancel_ack", cancelAck) + time("terminal", terminal);
        }

        private String time(String name, long wall) {
            return wall < 0L ? "" : ", hci_" + name + "_at_ms=" + (wall - start);
        }
    }

    private static String match(ByteBuffer b, long us, long target, long start, long callback,
                                boolean contextOnly, boolean follow133) {
        if (callback - start > 40_000L) return "hci=stale";
        Trace trace = new Trace(start, follow133);
        int createOp = 0, status = -1, complete = -1;
        boolean afterReceipt = false;
        while (b.hasRemaining()) {
            int at = b.position();
            int size = (b.getShort(at) & 0xffff) - 1;
            if (at != 0) us += b.getInt(at + 4) & 0xffffffffL;
            int type = b.get(at + 8) & 0xff;
            int p = at + 9;
            b.position(p + size);
            long ms = us / 1000;
            if (ms < start) continue;
            if (ms > callback) {
                if (!follow133 || ms - callback > POST_133_MS) break;
                // Do not start a match, bind a new request or reinterpret an already completed
                // sequence from packets after the callback. Inspect the remaining tail for
                // competing creates or duplicate completions even after a late terminal.
                if (!afterReceipt && trace.step != Step.ACCEPTED
                        && trace.step != Step.CANCEL_SENT && trace.step != Step.CANCEL_ACK) break;
                afterReceipt = true;
            }
            if (type == 0x20) {
                int op = b.getShort(p) & 0xffff;
                int a = p + 3;
                if (op == CREATE || op == EXT_CREATE) {
                    if (trace.step != Step.START) return trace.conflict("another_create");
                    boolean ext = op == EXT_CREATE;
                    if (ext) {
                        if (size < 29) return "hci=invalid";
                        int phys = b.get(a + 9) & 0xff;
                        if (phys > 7 || size != 13 + 16 * Integer.bitCount(phys)) return "hci=invalid";
                    } else if (size != 28) return "hci=invalid";
                    if (b.get(a + (ext ? 0 : 4)) != 0
                            || !peerMatches(b, a + (ext ? 3 : 6), target)) return "hci=unmatched";
                    createOp = op;
                    trace.created = ms;
                    trace.step = Step.COMMAND;
                } else if (op == CANCEL) {
                    if (size != 3 || trace.step != Step.ACCEPTED) return trace.conflict("cancel_order");
                    trace.cancel = ms;
                    trace.step = Step.CANCEL_SENT;
                }
            } else if (type == 0x10) {
                int code = b.get(p) & 0xff;
                int a = p + 2;
                if (code == 0x0f) {
                    if (size != 6) return "hci=invalid";
                    int op = b.getShort(a + 2) & 0xffff;
                    if (op != CREATE && op != EXT_CREATE && op != CANCEL) continue;
                    if (trace.step != Step.COMMAND || op != createOp) return trace.conflict("status_order");
                    status = b.get(a) & 0xff;
                    trace.commandStatus = ms;
                    trace.step = status == 0 ? Step.ACCEPTED : Step.DONE;
                    if (status != 0) trace.terminal = ms;
                } else if (code == 0x0e) {
                    if (size < 5) return "hci=invalid";
                    int op = b.getShort(a + 1) & 0xffff;
                    if (op == CREATE || op == EXT_CREATE) return trace.conflict("create_ack");
                    if (op != CANCEL) continue;
                    if (size != 6 || trace.step != Step.CANCEL_SENT || b.get(a + 3) != 0) {
                        return trace.conflict("cancel_ack");
                    }
                    trace.cancelAck = ms;
                    trace.step = Step.CANCEL_ACK;
                } else if (code == 0x3e) {
                    if (size < 3) return "hci=invalid";
                    int event = b.get(a) & 0xff;
                    if (event != 1 && event != 0x0a) continue;
                    if (size != (event == 1 ? 21 : 33)) return "hci=invalid";
                    complete = b.get(a + 1) & 0xff;
                    // Failed Connection Complete carries no reliable peer. Only the
                    // preceding, accepted, direct Create can bind this sequence.
                    if (trace.step == Step.CANCEL_ACK ? complete != 2 : trace.step != Step.ACCEPTED) {
                        return trace.conflict("completion_order");
                    }
                    if (complete == 0 && b.get(a + 4) != 0) return trace.conflict("other_role");
                    if (!peerMatches(b, a + 6, target)
                            && (complete == 0 || !peerMatches(b, a + 6, 0))) {
                        return trace.conflict("other_peer");
                    }
                    trace.terminal = ms;
                    trace.step = Step.DONE;
                }
            }
        }
        if (trace.step == Step.START) return "hci=unmatched";
        // Missing later packets do not prove a pending request, cancellation or failure.
        if (contextOnly) {
            return "hci=context, hci_last_step=" + trace.step + ", hci_create_age_ms=" + (callback - trace.created)
                    + (status < 0 ? "" : ", hci_command_status=" + hex(status))
                    + (complete < 0 ? "" : ", hci_complete=" + hex(complete))
                    + (trace.cancel < 0 ? "" : ", hci_cancel_after_ms=" + (trace.cancel - trace.created));
        }
        if (trace.step != Step.DONE) return trace.describe("hci=incomplete");
        if (callback - trace.terminal > NEAR_MS || (trace.cancel >= 0 && callback - trace.cancel > NEAR_MS)) {
            return trace.describe("hci=stale");
        }
        String outcome = status != 0 ? "command_rejected" : trace.cancel >= 0 ? "cancel_sequence" : "le_complete";
        String relation = trace.terminal <= callback ? ", hci_before_callback_ms=" + (callback - trace.terminal)
                : ", hci_after_callback_ms=" + (trace.terminal - callback);
        return trace.describe("hci=" + outcome + ", hci_status=" + hex(status)
                + (complete < 0 ? "" : ", hci_complete=" + hex(complete))
                + (trace.cancel < 0 ? "" : ", hci_cancel_after_ms=" + (trace.cancel - trace.created))
                + relation);
    }
}
