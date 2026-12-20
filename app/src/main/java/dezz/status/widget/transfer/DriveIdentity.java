/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.transfer;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.security.keystore.KeyInfo;
import java.math.BigInteger;
import java.net.Socket;
import java.security.*;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import java.util.Date;
import javax.net.ssl.*;
import javax.security.auth.x500.X500Principal;

/** Installation-local, non-exportable TLS identity. Clients pin the exact leaf DER. */
final class DriveIdentity {
    private static final String LEGACY = "natro.files.local.v1";
    private static final String CURRENT = "natro.files.local.v2";
    private final String alias;
    private final PrivateKey key;
    private final X509Certificate leaf;
    final String fingerprint;
    final SSLServerSocketFactory factory;
    DriveIdentity(boolean paired, boolean upgrade) throws GeneralSecurityException, java.io.IOException {
        KeyStore keys = KeyStore.getInstance("AndroidKeyStore");
        keys.load(null);
        // A working installation keeps its pinned identity. Never overwrite or
        // discard the old entry, including after a failed migration.
        alias = !upgrade && !keys.containsAlias(CURRENT) && keys.containsAlias(LEGACY) ? LEGACY : CURRENT;
        if (!keys.containsAlias(alias)) {
            if (paired) throw new KeyStoreException("Нет сохранённого идентификатора магнитолы");
            KeyPairGenerator generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore");
            generator.initialize(new KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN | KeyProperties.PURPOSE_VERIFY)
                    .setAlgorithmParameterSpec(new ECGenParameterSpec("secp256r1"))
                    // Conscrypt can supply the TLS transcript digest itself.
                    .setDigests(KeyProperties.DIGEST_NONE, KeyProperties.DIGEST_SHA256,
                            KeyProperties.DIGEST_SHA384, KeyProperties.DIGEST_SHA512)
                    .setCertificateSubject(new X500Principal("CN=Natro Files"))
                    .setCertificateSerialNumber(new BigInteger(126, new SecureRandom()).add(BigInteger.ONE))
                    .setCertificateNotBefore(new Date(1577836800000L))
                    .setCertificateNotAfter(new Date(2524608000000L)).build());
            generator.generateKeyPair();
        }
        key = (PrivateKey) keys.getKey(alias, null);
        leaf = (X509Certificate) keys.getCertificate(alias);
        if (key == null || leaf == null) throw new KeyStoreException("Нет идентификатора магнитолы");
        fingerprint = DrivePairing.digest(leaf.getEncoded());
        X509ExtendedKeyManager manager = new X509ExtendedKeyManager() {
            @Override public String[] getClientAliases(String algorithm, Principal[] issuers) { return null; }
            @Override public String chooseClientAlias(String[] types, Principal[] issuers, Socket socket) { return null; }
            @Override public String[] getServerAliases(String algorithm, Principal[] issuers) {
                return "EC".equals(algorithm) ? new String[]{alias} : null;
            }
            @Override public String chooseServerAlias(String type, Principal[] issuers, Socket socket) {
                return "EC".equals(type) ? alias : null;
            }
            @Override public String chooseEngineServerAlias(String type, Principal[] issuers, SSLEngine engine) {
                return chooseServerAlias(type, issuers, null);
            }
            @Override public X509Certificate[] getCertificateChain(String alias) {
                return DriveIdentity.this.alias.equals(alias) ? new X509Certificate[]{leaf} : null;
            }
            @Override public PrivateKey getPrivateKey(String alias) { return DriveIdentity.this.alias.equals(alias) ? key : null; }
        };
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(new KeyManager[]{manager}, null, new SecureRandom());
        factory = context.getServerSocketFactory();
    }

    void verify() throws Exception {
        DriveTls.check(factory, leaf);
    }

    boolean legacyWithoutTlsDigest() {
        if (!LEGACY.equals(alias)) return false;
        try {
            KeyInfo info = KeyFactory.getInstance(key.getAlgorithm(), "AndroidKeyStore")
                    .getKeySpec(key, KeyInfo.class);
            String[] digests = info.getDigests();
            return digests.length > 0 && !java.util.Arrays.asList(digests).contains(KeyProperties.DIGEST_NONE);
        } catch (GeneralSecurityException | RuntimeException unavailable) {
            return false;
        }
    }
}
