package ru.natro.renewallab;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Narrow codec for the local, LIMITED iOS development profile observed by Lab.
 * Reconstruct the exact signed DER payload from the parsed XML. Never accept
 * unknown differences between the system's profile and the displayed one.
 */
final class ProfileDer {
    private ProfileDer() {}
    private static final String EMBEDDED = "DER-Encoded-Profile";
    private static final DateTimeFormatter UTC = DateTimeFormatter
            .ofPattern("yyMMddHHmmss'Z'", Locale.ROOT).withZone(ZoneOffset.UTC);

    private static void require(boolean ok) throws GeneralSecurityException {
        if (!ok) throw new GeneralSecurityException();
    }

    static byte[] embedded(Map<?,?> fields) throws GeneralSecurityException {
        if (!fields.containsKey(EMBEDDED)) return null;
        Object value = fields.get(EMBEDDED);
        require(value instanceof ByteBuffer && ((ByteBuffer)value).remaining() > 0);
        return ((ByteBuffer)value).array();
    }

    static void match(Map<?,?> xml, byte[] body) throws Exception {
        require(Boolean.TRUE.equals(xml.get("LocalProvision")));
        require(!xml.containsKey("ProfileDistributionType"));
        List<byte[]> pairs = new ArrayList<>();
        for (Map.Entry<?,?> item : xml.entrySet()) {
            String name = (String)item.getKey();
            if (EMBEDDED.equals(name)) continue;
            Object value = item.getValue();
            byte[] encoded;
            if ("DeveloperCertificates".equals(name)) {
                List<?> certs = (List<?>)value;
                require(!certs.isEmpty() && certs.size() <= 32);
                List<byte[]> hashes = new ArrayList<>();
                for (Object cert : certs) {
                    byte[] der = ((ByteBuffer)cert).array();
                    require(der.length > 0 && der.length <= 16384);
                    hashes.add(tag(4, MessageDigest.getInstance("SHA-256").digest(der)));
                }
                encoded = tag(0x30, join(hashes));
            } else if ("Entitlements".equals(name)) {
                Map<?,?> ent = (Map<?,?>)value;
                SortedMap<String,byte[]> entries = new TreeMap<>();
                for (Map.Entry<?,?> e : ent.entrySet()) {
                    String key = (String)e.getKey();
                    require(key.matches("[a-zA-Z0-9_.-]+"));
                    entries.put(key, pair(key, encode(e.getValue(), 0)));
                }
                encoded = tag(0x70, encode(1L,0), tag(0xb0, join(entries.values())));
            } else {
                encoded = encode(value, 0);
            }
            pairs.add(pair(name, encoded));
        }
        pairs.add(pair("ProfileDistributionType", encode("LIMITED", 0)));
        // DER SET OF sorts the complete encodings, including their lengths.
        Collections.sort(pairs, (a,b) -> {
            for (int i=0; i<Math.min(a.length,b.length); ++i) {
                int delta = (a[i] & 255) - (b[i] & 255);
                if (delta != 0) return delta;
            }
            return a.length - b.length;
        });
        require(MessageDigest.isEqual(body, tag(0x31, join(pairs))));
    }

    private static byte[] encode(Object value, int depth) throws GeneralSecurityException {
        require(depth <= 4);
        if (value instanceof String) return tag(12, ((String)value).getBytes(StandardCharsets.UTF_8));
        if (value instanceof Long) return tag(2, BigInteger.valueOf((Long)value).toByteArray());
        if (value instanceof Boolean) return tag(1, new byte[]{(byte)((Boolean)value ? 255 : 0)});
        if (value instanceof Instant) {
            Instant time = (Instant)value;
            int year = time.atOffset(ZoneOffset.UTC).getYear();
            require(year >= 1950 && year < 2050 && time.getNano() == 0);
            return tag(23, UTC.format(time).getBytes(StandardCharsets.US_ASCII));
        }
        if (value instanceof List<?>) {
            List<byte[]> entries = new ArrayList<>();
            for (Object v : (List<?>)value) entries.add(encode(v, depth+1));
            return tag(0x30, join(entries));
        }
        throw new GeneralSecurityException();
    }

    private static byte[] pair(String name, byte[] value) throws GeneralSecurityException {
        return tag(0x30, encode(name,0), value);
    }

    private static byte[] join(Collection<byte[]> parts) throws GeneralSecurityException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) {
            require(part.length <= 1024*1024 - out.size());
            out.write(part,0,part.length);
        }
        return out.toByteArray();
    }

    private static byte[] tag(int type, byte[]... parts) throws GeneralSecurityException {
        byte[] bytes = join(Arrays.asList(parts));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(type);
        int n = bytes.length;
        if (n < 128) out.write(n);
        else {
            int width = n <= 255 ? 1 : n <= 65535 ? 2 : 3;
            out.write(128 | width);
            for (int i=width-1; i>=0; --i) out.write(n >>> (8*i));
        }
        out.write(bytes,0,n);
        return out.toByteArray();
    }
}
