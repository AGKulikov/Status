package ru.natro.renewallab;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.LongSupplier;

/**
 * One short, single-threaded DNS-SD session. Caller restricts source to the current
 * gateway:5353 and discards this object on network changes. No DNS name is logged
 * or resolved into a connection address. Service discovery does not prove trust.
 */
final class Bonjour {
    static final int PTR = 12, TXT = 16, SRV = 33;
    private static final String LOCAL = label("local") + '\0';
    private static final String TCP = label("_tcp") + LOCAL;
    private static final String REMOTE = label("_remotepairing") + TCP;
    private static final String MOBILE = label("_apple-mobdev2") + TCP;
    private static final String LEGACY = label("_apple-mobdev") + TCP;
    private static final String[] SERVICES = {REMOTE, MOBILE, LEGACY};

    // Each char carries one octet, including the label length. Dots inside an
    // instance name never become label boundaries. Only ASCII letters fold case.
    static String label(String s) { return (char) s.length() + s; }

    private static boolean child(String name, String suffix) {
        return name.charAt(0) > 0 && name.substring(1 + name.charAt(0)).equals(suffix);
    }

    /** Match the last complete DNS label, not an arbitrary suffix of a name. */
    private static boolean localHost(String name) {
        int p = 0;
        while (name.charAt(p) != 0) {
            if (p > 0 && name.length() - p == LOCAL.length()) return name.endsWith(LOCAL);
            p += name.charAt(p) + 1;
        }
        return false;
    }

    private static final class Record {
        final String service, instance, host, identifier, authTag;
        final int type, port;
        final long expires;
        final boolean flush;

        Record(int type, String service, String instance, String host, int port,
               String identifier, String authTag, long expires, boolean flush) {
            this.type = type;
            this.identifier = identifier;
            this.authTag = authTag;
            this.service = service;
            this.instance = instance;
            this.host = host;
            this.port = port;
            this.expires = expires;
            this.flush = flush;
        }

        boolean same(Record r) {
            return type == r.type && instance.equals(r.instance) && port == r.port &&
                    (type != TXT || (identifier.equals(r.identifier) && authTag.equals(r.authTag))) &&
                    (host == null ? r.host == null : host.equals(r.host));
        }
    }

    private final List<Record> cache = new ArrayList<>();
    private final LongSupplier seconds;
    private boolean overflow;

    Bonjour() {
        this(new LongSupplier() {
            @Override public long getAsLong() { return System.nanoTime() / 1_000_000_000L; }
        });
    }
    Bonjour(LongSupplier seconds) { this.seconds = seconds; }

    private void expire(long now) {
        for (Iterator<Record> it = cache.iterator(); it.hasNext(); )
            if (it.next().expires <= now) it.remove();
    }

    private boolean has(int type, String instance) {
        for (Record r : cache)
            if (r.type == type && r.instance.equals(instance)) return true;
        return false;
    }

    /** One-shot query from an ephemeral port (RFC 6762 sections 5.1, 6.7). */
    byte[] query() {
        expire(seconds.getAsLong());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < 12; i++) out.write(0);
        int count = 0;
        for (String service : SERVICES) {
            question(out, service, PTR);
            count++;
        }
        for (Record r : cache) {
            if (r.type != PTR) continue;
            if (!has(SRV, r.instance) && out.size() + r.instance.length() + 4 <= 1200) {
                question(out, r.instance, SRV);
                count++;
            }
            if (REMOTE.equals(r.service) && !has(TXT, r.instance)
                    && out.size() + r.instance.length() + 4 <= 1200) {
                question(out, r.instance, TXT);
                count++;
            }
        }
        byte[] data = out.toByteArray();
        data[5] = (byte) count;
        return data;
    }

    private static void question(ByteArrayOutputStream out, String name, int type) {
        for (int i = 0; i < name.length(); i++) out.write(name.charAt(i));
        out.write(0); out.write(type);
        out.write(0); out.write(1); // IN
    }

    void receive(byte[] packet, int size) { receive(packet, size, true); }

    void receive(byte[] packet, int size, boolean multicast) {
        if (overflow || packet == null || size < 12 || size > packet.length || size > 9000) return;
        // RFC 6762 §18.1. The ephemeral socket sent a legacy query with ID zero.
        // Multicast replies are independent of the query identifier.
        if (!multicast && (packet[0] != 0 || packet[1] != 0)) return;
        long now = seconds.getAsLong();
        List<Record> incoming;
        try {
            incoming = new Decoder(packet, size).parse(now);
        } catch (IllegalArgumentException malformed) {
            return; // Never apply a prefix of a corrupt packet.
        }
        expire(now);
        // Remove old SRV/TXT sets before applying all simultaneous replacements.
        for (Record r : incoming) {
            if (!r.flush) continue;
            for (Iterator<Record> it = cache.iterator(); it.hasNext(); ) {
                Record old = it.next();
                if (old.type == r.type && old.instance.equals(r.instance)) it.remove();
            }
        }
        for (Record r : incoming) {
            for (Iterator<Record> it = cache.iterator(); it.hasNext(); ) {
                Record old = it.next();
                if (r.same(old) || (r.type == PTR && r.expires == now &&
                        old.instance.equals(r.instance))) it.remove();
            }
            if (r.expires == now) continue;
            if (cache.size() >= 48) {
                overflow = true; // Do not silently choose an incomplete answer.
                cache.clear();
                return;
            }
            cache.add(r);
        }
    }

    private int resolve(boolean remote, boolean seenOnly) {
        expire(seconds.getAsLong());
        if (overflow) return seenOnly ? 0 : -1;
        Record match = null;
        boolean pending = false;
        for (Record ptr : cache) {
            if (ptr.type != PTR || REMOTE.equals(ptr.service) != remote) continue;
            if (seenOnly) return 1;
            if (!has(SRV, ptr.instance)) pending = true;
            for (Record srv : cache) {
                if (srv.type != SRV || !srv.instance.equals(ptr.instance)) continue;
                if (match != null && (match.port != srv.port || !match.host.equals(srv.host) ||
                        (remote && !match.instance.equals(srv.instance)))) return -1;
                match = srv;
            }
        }
        return match == null ? 0 : pending ? -1 : match.port;
    }

    int remotePort() { return resolve(true, false); }
    int lockdownPort() { return resolve(false, false); }
    boolean remoteSeen() { return resolve(true, true) == 1; }
    boolean lockdownSeen() { return resolve(false, true) == 1; }

    private Record remoteTxt() {
        if (remotePort() <= 0) return null;
        Record result = null;
        for (Record r : cache) {
            if (r.type != TXT || !has(PTR, r.instance) || !has(SRV, r.instance)) continue;
            if (result != null) return null;
            result = r;
        }
        return result;
    }

    String remoteIdentifier() {
        Record txt = remoteTxt();
        return txt == null ? "" : txt.identifier;
    }

    String remoteAuthTag() {
        Record txt = remoteTxt();
        return txt == null ? "" : txt.authTag;
    }

    static final class Decoder {
        final byte[] data;
        final int size;
        final boolean[] labels;
        int pos;

        Decoder(byte[] data, int size) {
            this.data = data;
            this.size = size;
            labels = new boolean[size];
        }

        static void require(boolean valid) {
            if (!valid) throw new IllegalArgumentException();
        }

        int word() {
            require(pos + 2 <= size);
            return ((data[pos++] & 255) << 8) | (data[pos++] & 255);
        }

        String name(int limit) {
            StringBuilder s = new StringBuilder();
            int p = pos, before = pos, resume = -1, jumps = 0;
            while (true) {
                require(p < limit);
                int offset = p;
                int len = data[p++] & 255;
                if ((len & 192) == 192) {
                    require(p < limit && ++jumps <= 16);
                    int at = ((len & 63) << 8) | (data[p++] & 255);
                    require(at < before && labels[at]);
                    labels[offset] = true;
                    if (resume < 0) resume = p;
                    limit = before;
                    before = p = at;
                    continue;
                }
                require(len < 64 && p + len <= limit && s.length() + len + 1 <= 255);
                labels[offset] = true;
                s.append((char) len);
                if (len == 0) {
                    pos = resume < 0 ? p : resume;
                    return s.toString();
                }
                for (int i = 0; i < len; i++) {
                    int c = data[p++] & 255;
                    s.append((char) (c >= 'A' && c <= 'Z' ? c + 32 : c));
                }
            }
        }

        // Keep both values from ONE TXT record. Unknown keys may contain arbitrary bytes.
        Record txt(String owner, int end, long expiry, boolean flush) {
            String id = "", tag = "";
            boolean valid = true;
            while (pos < end) {
                int n = data[pos++] & 255;
                require(pos + n <= end);
                int stop = pos + n, eq = pos;
                while (eq < stop && data[eq] != '=') eq++;
                String key = new String(data, pos, eq - pos, java.nio.charset.StandardCharsets.US_ASCII);
                if ("identifier".equalsIgnoreCase(key) || "authTag".equalsIgnoreCase(key)) {
                    if (eq + 1 >= stop) valid = false;
                    else {
                        for (int i = eq + 1; i < stop; i++)
                            if (data[i] < 33 || data[i] > 126) valid = false;
                        String value = new String(data, eq + 1, stop - eq - 1,
                                java.nio.charset.StandardCharsets.US_ASCII);
                        if ("identifier".equalsIgnoreCase(key)) {
                            if (!id.isEmpty()) valid = false;
                            id = value;
                        } else {
                            if (!tag.isEmpty()) valid = false;
                            tag = value;
                        }
                    }
                }
                pos = stop;
            }
            valid &= !id.isEmpty() && !tag.isEmpty();
            return new Record(TXT, REMOTE, owner, null, 0, valid ? id : "", valid ? tag : "",
                    expiry, flush);
        }

        // RFC 6762 §18.14. Track valid targets of compression pointers even
        // inside unrelated RDATA. Never interpret CNAME as a change of peer.
        void skipRdata(int type, int end) {
            require(end >= pos && end <= size);
            switch (type) {
                case 2: case 5: case PTR: case 39: // NS, CNAME, PTR, DNAME
                    name(end); break;
                case 6: // SOA: MNAME, RNAME, five 32-bit fields
                    name(end); name(end); pos += 20; break;
                case 15: case 18: case 21: case 36: // MX, AFSDB, RT, KX
                    pos += 2; name(end); break;
                case 17: // RP
                    name(end); name(end); break;
                case 26: // PX
                    pos += 2; name(end); name(end); break;
                case SRV:
                    pos += 6; name(end); break;
                case 47: // NSEC: next name followed by opaque type bit maps
                    name(end); pos = end; break;
                default:
                    pos = end;
            }
            require(pos == end);
        }

        // Only QR, OPCODE and RCODE are significant on reception (§18.2–11).
        boolean validHeader(boolean response) {
            word();
            return (word() & 0xf80f) == (response ? 0x8000 : 0);
        }

        List<Record> parse(long now) {
            List<Record> answer = new ArrayList<>();
            require(validHeader(true));
            int questions = word(), records = word(), authority = word(), additional = word();
            int total = records + authority + additional;
            require(questions <= 64 && total <= 256);
            for (int i = 0; i < questions; i++) { name(size); word(); word(); }
            for (int i = 0; i < total; i++) {
                String owner = name(size);
                int type = word(), cls = word();
                long ttl = ((long) word() << 16) | word();
                int length = word(), end = pos + length;
                require(end <= size);
                boolean eligible = (cls & 0x7fff) == 1 && (i < records || i >= records + authority);
                boolean flush = (cls & 0x8000) != 0 && ttl > 0;
                // Other service records can supply suffixes for compressed names.
                // Parse their label boundaries but never add their data to the cache.
                if (type == PTR) {
                    String instance = name(end);
                    require(pos == end);
                    if (eligible && child(instance, owner))
                        for (String service : SERVICES)
                            if (service.equals(owner))
                                answer.add(new Record(PTR, service, instance, null, 0,
                                        null, null, now + ttl, false));
                } else if (type == SRV) {
                    require(length >= 7);
                    word(); word(); // priority and weight
                    int port = word();
                    String host = name(end);
                    require(pos == end);
                    if (eligible && port != 0 && localHost(host))
                        for (String service : SERVICES)
                            if (child(owner, service))
                                answer.add(new Record(SRV, service, owner, host, port,
                                        null, null, now + ttl, flush));
                } else if (type == TXT && eligible && child(owner, REMOTE)) {
                    answer.add(txt(owner, end, now + ttl, flush));
                } else {
                    skipRdata(type, end);
                }
            }
            require(pos == size);
            return answer;
        }
    }
}
