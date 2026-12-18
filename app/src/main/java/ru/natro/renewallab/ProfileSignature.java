package ru.natro.renewallab;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.interfaces.ECPublicKey;
import java.security.interfaces.RSAPublicKey;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.security.auth.x500.X500Principal;

/**
 * Narrow CMS SignedData verifier for this experiment (RFC 5652 sections 5 and 11).
 * Trust is relative to an authenticated CopyAll result for the installed test app.
 * This pins the exact CMS signing certificate, not a developer certificate from
 * the XML. It does not establish independent Apple PKI trust or revocation status.
 * Never source the reference from a user-selected file or the candidate itself.
 */
final class ProfileSignature {
    private ProfileSignature() {}

    /** Return only the signed encapsulated data. No exception text should be logged. */
    static byte[] verify(byte[] raw, byte[] trustedReference) throws Exception {
        Envelope reference = new Envelope(trustedReference, null);
        if (raw == trustedReference) return reference.body;
        Arrays.fill(reference.body, (byte) 0);
        return new Envelope(raw, reference).body;
    }

    // Only this fixed flag may cross the UI boundary. Provider exceptions can
    // disclose identifiers and certificate details.
    static final class InvalidProfile extends GeneralSecurityException {
        final boolean fromPhone;
        InvalidProfile(boolean fromPhone) { this.fromPhone = fromPhone; }
    }

    /** Only the phone supplies the authenticated reference. Verify both
     * encodings before exposing either XML body to compatibility checks. */
    static byte[][] profiles(byte[] phone, byte[] imported) throws Exception {
        Envelope source;
        try {
            source = new Envelope(phone, null, true);
        } catch (Exception e) {
            throw new InvalidProfile(true);
        }
        try {
            Envelope candidate = new Envelope(imported, source, true);
            return new byte[][]{source.body, candidate.body};
        } catch (Exception e) {
            Arrays.fill(source.body, (byte)0);
            throw new InvalidProfile(false);
        }
    }

    private static final String SIGNED = "2a864886f70d010702";
    private static final String DATA = "2a864886f70d010701";
    private static final String TYPE = "2a864886f70d010903";
    private static final String DIGEST = "2a864886f70d010904";

    private static void check(boolean ok) throws GeneralSecurityException {
        if (!ok) throw new GeneralSecurityException();
    }

    private static String hex(byte[] bytes) {
        String digits = "0123456789abcdef";
        StringBuilder out = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) out.append(digits.charAt((b & 255) >>> 4)).append(digits.charAt(b & 15));
        return out.toString();
    }

    private static final class Envelope {
        final List<byte[]> certs = new ArrayList<>();
        final X509Certificate signer;
        final byte[] body;
        final boolean usesAttributes;

        final boolean legacy;
        final Envelope inner;
        Envelope(byte[] raw, Envelope trusted) throws Exception {
            this(raw, trusted, false);
        }

        Envelope(byte[] raw, Envelope trusted, boolean profile) throws Exception {
            Cursor c = new Cursor(raw);
            int outer = c.open(0x30);
            check(SIGNED.equals(c.oid()));
            int explicit = c.open(0xa0);
            int signed = c.open(0x30);
            int version = c.version();
            int digests = c.open(0x31);
            String digestAlgorithm = c.algorithm();
            c.close(digests); // exactly one algorithm
            int info = c.open(0x30);
            check(DATA.equals(c.oid()));
            int data = c.open(0xa0);
            ByteArrayOutputStream payload = new ByteArrayOutputStream();
            c.octets(payload, 0);
            body = payload.toByteArray();
            check(body.length > 0);
            c.close(data);
            c.close(info);
            int certificates = c.open(0xa0);
            while (c.more(certificates)) {
                check(certs.size() < 8);
                byte[] cert = c.encoded(0x30, 32768);
                check(!contains(cert));
                if (trusted != null) check(trusted.contains(cert));
                certs.add(cert);
            }
            c.close(certificates);
            int signers = c.open(0x31);
            int si = c.open(0x30);
            check(c.version() == version);
            if (trusted == null) {
                signer = identify(c, version);
            } else {
                // Do not feed arbitrary imported certificates to the platform X.509 parser.
                signer = trusted.signer;
                check(contains(signer.getEncoded()));
                check(new Identifier(c, version).matches(signer));
            }
            check(digestAlgorithm.equals(c.algorithm()));
            int bits;
            String rsa, ec;
            legacy = digestAlgorithm.equals("2b0e03021a");
            if (trusted != null) check(legacy == trusted.legacy);
            switch (digestAlgorithm) {
                case "2b0e03021a":
                    // Only the outer CMS of a dual-signed profile. Never a
                    // generic SHA-1 signature or the inner authority.
                    check(profile && version == 1);
                    bits = 1; rsa = "05"; ec = null; break;
                case "608648016503040201": bits = 256; rsa = "0b"; ec = "02"; break;
                case "608648016503040202": bits = 384; rsa = "0c"; ec = "03"; break;
                case "608648016503040203": bits = 512; rsa = "0d"; ec = "04"; break;
                default: throw new GeneralSecurityException();
            }
            // RFC 5652 §5.4 also permits direct signatures on id-data. Never
            // switch from signed attributes to a bare payload during renewal.
            usesAttributes = c.peek() == 0xa0;
            if (trusted != null) check(usesAttributes == trusted.usesAttributes);
            byte[] signedBytes = usesAttributes ? c.signedAttributes(body, bits) : body;
            String algorithm = c.algorithm();
            String keyType;
            if (algorithm.equals("2a864886f70d010101") || algorithm.equals("2a864886f70d0101" + rsa)) {
                check(signer.getPublicKey() instanceof RSAPublicKey);
                check(((RSAPublicKey) signer.getPublicKey()).getModulus().bitLength() >= 2048);
                keyType = "RSA";
            } else {
                check(!legacy && algorithm.equals("2a8648ce3d0403" + ec) && signer.getPublicKey() instanceof ECPublicKey);
                check(((ECPublicKey) signer.getPublicKey()).getParams().getOrder().bitLength() >= 256);
                keyType = "ECDSA";
            }
            byte[] sig = c.bytes(4, 1024);
            c.close(si); // no unsigned attributes
            c.close(signers); // only one signer
            c.close(signed);
            c.close(explicit);
            c.close(outer);
            check(c.pos == raw.length);
            Signature verifier = Signature.getInstance("SHA" + bits + "with" + keyType);
            verifier.initVerify(signer.getPublicKey());
            verifier.update(signedBytes);
            check(verifier.verify(sig));
            if (!profile) { inner = null; return; }
            Map<?,?> xml = ProfilePolicy.Plist.read(body);
            byte[] nested = ProfileDer.embedded(xml);
            if (trusted != null) check((nested != null) == (trusted.inner != null));
            if (nested == null) {
                check(!legacy);
                inner = null;
                return;
            }
            check(usesAttributes);
            inner = new Envelope(nested, trusted == null ? null : trusted.inner);
            try {
                check(inner.usesAttributes && inner.signer.getPublicKey() instanceof ECPublicKey);
                ProfileDer.match(xml, inner.body);
            } finally {
                Arrays.fill(inner.body, (byte)0);
                Arrays.fill(nested, (byte)0);
            }
        }

        private boolean contains(byte[] cert) {
            for (byte[] b : certs) if (Arrays.equals(b, cert)) return true;
            return false;
        }

        private X509Certificate identify(Cursor c, int version) throws Exception {
            Identifier sid = new Identifier(c, version);
            X509Certificate found = null;
            CertificateFactory factory = CertificateFactory.getInstance("X.509");
            for (byte[] der : certs) {
                ByteArrayInputStream in = new ByteArrayInputStream(der);
                X509Certificate cert = (X509Certificate) factory.generateCertificate(in);
                check(in.available() == 0 && Arrays.equals(der, cert.getEncoded()));
                if (!sid.matches(cert)) continue;
                check(found == null);
                found = cert;
            }
            check(found != null && found.getBasicConstraints() < 0);
            boolean[] usage = found.getKeyUsage();
            check(usage == null || (usage.length > 0 && usage[0]));
            found.checkValidity();
            return found;
        }
    }

    /** SignerInfo identifies either an issuer/serial pair or a subject key identifier. */
    private static final class Identifier {
        X500Principal issuer;
        BigInteger serial;
        byte[] key;

        Identifier(Cursor c, int version) throws Exception {
            if (version == 1) {
                int end = c.open(0x30);
                issuer = new X500Principal(c.encoded(0x30, 4096));
                byte[] n = c.bytes(2, 32);
                serial = new BigInteger(n);
                check(serial.signum() > 0 && Arrays.equals(serial.toByteArray(), n));
                c.close(end);
            } else {
                key = c.bytes(0x80, 64);
                check(key.length > 0);
            }
        }

        boolean matches(X509Certificate cert) throws Exception {
            if (key == null) return issuer.equals(cert.getIssuerX500Principal()) && serial.equals(cert.getSerialNumber());
            byte[] ext = cert.getExtensionValue("2.5.29.14");
            return ext != null && Arrays.equals(key, unbox(unbox(ext)));
        }

        private static byte[] unbox(byte[] value) throws Exception {
            Cursor c = new Cursor(value);
            byte[] bytes = c.bytes(4, 96);
            check(c.pos == value.length);
            return bytes;
        }
    }

    /** Bounded BER envelopes and OCTET STRINGs. Signed attributes must be DER. */
    private static final class Cursor {
        final byte[] raw;
        int pos, count;
        boolean der;

        Cursor(byte[] raw) throws GeneralSecurityException {
            check(raw != null && raw.length > 0 && raw.length <= 1024 * 1024);
            this.raw = raw;
        }
        int peek() throws GeneralSecurityException {
            check(pos < raw.length);
            return raw[pos] & 255;
        }
        int take() throws GeneralSecurityException {
            int b = peek();
            pos++;
            return b;
        }
        int open(int tag) throws GeneralSecurityException {
            check(++count <= 4096 && take() == tag && tag != 0 && (tag & 31) != 31);
            int n = take();
            if (n == 128) {
                check(!der && (tag & 32) != 0);
                return -1;
            }
            if (n > 128) {
                int k = n - 128;
                check(k <= 4 && (!der || peek() != 0));
                n = 0;
                for (int i = 0; i < k; i++) n = (n << 8) | take();
                check(!der || n >= 128);
            }
            check(n >= 0 && n <= raw.length - pos);
            return pos + n;
        }
        boolean more(int end) throws GeneralSecurityException {
            return end < 0 ? peek() != 0 : pos < end;
        }
        void close(int end) throws GeneralSecurityException {
            if (end < 0) check(take() == 0 && take() == 0);
            else check(pos == end);
        }
        byte[] bytes(int tag, int limit) throws GeneralSecurityException {
            int end = open(tag);
            check(end >= pos && end - pos <= limit);
            byte[] value = Arrays.copyOfRange(raw, pos, end);
            pos = end;
            return value;
        }
        byte[] encoded(int tag, int limit) throws GeneralSecurityException {
            int start = pos, end = open(tag);
            check(end > pos && end - start <= limit);
            pos = end;
            return Arrays.copyOfRange(raw, start, end);
        }
        int version() throws GeneralSecurityException {
            byte[] value = bytes(2, 1);
            check(value.length == 1 && (value[0] == 1 || value[0] == 3));
            return value[0];
        }
        String oid() throws GeneralSecurityException {
            byte[] value = bytes(6, 64);
            check(value.length > 0 && value[value.length - 1] >= 0);
            for (int i = 0; i < value.length; i++)
                if (i == 0 || value[i - 1] >= 0) check(value[i] != (byte) 128);
            return hex(value);
        }
        String algorithm() throws GeneralSecurityException {
            int end = open(0x30);
            String oid = oid();
            if (more(end)) bytes(5, 0);
            close(end);
            return oid;
        }
        void octets(ByteArrayOutputStream out, int level) throws GeneralSecurityException {
            check(level < 12);
            if (peek() == 4) {
                int end = open(4);
                out.write(raw, pos, end - pos);
                pos = end;
            } else {
                int end = open(0x24);
                while (more(end)) octets(out, level + 1);
                close(end);
            }
        }
        void skipValue(int level) throws GeneralSecurityException {
            check(level < 12);
            int tag = peek(), end = open(tag);
            if ((tag & 32) != 0) while (more(end)) skipValue(level + 1);
            else pos = end;
            close(end);
        }
        byte[] signedAttributes(byte[] body, int bits) throws Exception {
            der = true;
            int start = pos, end = open(0xa0);
            check(end - start <= 65536);
            Set<String> seen = new HashSet<>();
            int previous = -1;
            while (more(end)) {
                int field = pos, attribute = open(0x30);
                check(seen.size() < 64);
                String name = oid();
                check(seen.add(name));
                int values = open(0x31);
                check(more(values));
                if (TYPE.equals(name)) check(DATA.equals(oid()));
                else if (DIGEST.equals(name)) {
                    byte[] actual = MessageDigest.getInstance("SHA-" + bits).digest(body);
                    check(MessageDigest.isEqual(actual, bytes(4, 64)));
                } else {
                    while (more(values)) skipValue(0);
                }
                close(values);
                close(attribute);
                if (previous >= 0) {
                    int a = previous, b = field;
                    while (a < field && b < pos && raw[a] == raw[b]) { a++; b++; }
                    check(a == field || (b < pos && (raw[a] & 255) < (raw[b] & 255)));
                }
                previous = field;
            }
            close(end);
            check(seen.contains(TYPE) && seen.contains(DIGEST));
            der = false;
            byte[] signed = Arrays.copyOfRange(raw, start, end);
            signed[0] = 0x31; // RFC 5652 §5.4 signs the SET tag, not the IMPLICIT tag.
            return signed;
        }
    }
}
