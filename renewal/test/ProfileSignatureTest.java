package ru.natro.renewallab;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;

/** Use smoke/signatures.py which creates all input files in a temporary directory. */
public final class ProfileSignatureTest {
    private static int positive, negative;

    private static byte[] load(String file) throws Exception { return Files.readAllBytes(Paths.get(file)); }

    private static void accept(String name, String reference) throws Exception {
        byte[] encoded = load(name), ref = load(reference);
        byte[] decoded = ProfileSignature.verify(encoded, ref);
        if (!Arrays.equals(decoded, load("expect")) || !Arrays.equals(encoded, load(name))
                || !Arrays.equals(ref, load(reference))) throw new AssertionError(name);
        positive++;
    }

    private static void reject(byte[] profile, byte[] ref, String description) throws Exception {
        try {
            ProfileSignature.verify(profile, ref);
            throw new AssertionError(description);
        } catch (java.security.GeneralSecurityException expected) {
            negative++;
        }
    }

    public static void main(String[] args) throws Exception {
        for (String name : new String[] {"der", "ber", "ski", "sha512"}) accept(name, "ref");
        accept("ec", "ec-ref");
        accept("no-attrs", "direct-ref");
        byte[] ref = load("ref"), valid = load("der");
        if (!Arrays.equals(ProfileSignature.verify(valid, valid), load("expect"))) throw new AssertionError();
        positive++;
        reject(load("direct-changed"), load("direct-ref"), "direct signature mismatch");
        reject(valid, load("direct-ref"), "changed signing mode");
        for (String name : new String[] {"wrong", "extra-cert", "multi", "no-cert", "no-attrs",
                "weak", "detached", "wrong-type", "altered-body", "bad-signature", "duplicate", "expect"}) {
            reject(load(name), ref, name);
        }
        reject(valid, load("bad-signature"), "reference signature");
        reject(valid, load("wrong"), "reference signer");
        reject(valid, load("altered-body"), "reference content");
        reject(null, ref, "null");
        reject(new byte[0], ref, "empty");
        reject(new byte[1024*1024+1], ref, "size");
        reject(Arrays.copyOf(valid,valid.length + 1), ref, "trailing byte");
        for (int n : new int[] {1, 3, 128, valid.length/2, valid.length - 1}) {
            reject(Arrays.copyOf(valid, n), ref, "truncated");
        }
        for (int n : new int[] {0, 1, 3, 10, 13, 17, valid.length/2, valid.length-2}) {
            byte[] changed = valid.clone();
            changed[n] ^= 1;
            reject(changed, ref, "mutation");
        }
        System.out.println("ProfileSignature: " + positive + " valid, " + negative + " refused");
    }
}
