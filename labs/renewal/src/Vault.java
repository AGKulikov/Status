package ru.natro.renewallab;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.security.KeyStore;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Single user's explicit pairing. No backup, plaintext file, account login or network export. */
final class Vault {
    private static final String KEY = "natro_lab_rp_v1";
    private final SharedPreferences prefs;
    Vault(Context context) { prefs = context.getSharedPreferences("pair", Context.MODE_PRIVATE); }
    synchronized boolean exists() { return prefs.contains(KEY); }
    private KeyStore store() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        return store;
    }
    private SecretKey key(boolean create) throws Exception {
        KeyStore store = store();
        if (store.containsAlias(KEY)) return (SecretKey)store.getKey(KEY, null);
        if (!create) throw new IllegalStateException();
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY,
            KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
        return generator.generateKey();
    }
    private String seal(byte[] data) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key(true));
        byte[] encrypted = cipher.doFinal(data), iv = cipher.getIV();
        if (iv.length != 12) throw new IllegalStateException();
        byte[] result = Arrays.copyOf(iv, iv.length + encrypted.length);
        System.arraycopy(encrypted,0,result,iv.length,encrypted.length);
        return Base64.encodeToString(result, Base64.NO_WRAP);
    }
    private byte[] open(String encoded) throws Exception {
        if (encoded == null || encoded.length() > 12000) throw new IllegalStateException();
        byte[] sealed = Base64.decode(encoded, Base64.NO_WRAP);
        if (sealed.length < 28) throw new IllegalStateException();
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,sealed,0,12));
        return cipher.doFinal(sealed,12,sealed.length-12);
    }
    synchronized void preflight() throws Exception {
        if (exists() || open(seal(new byte[]{42}))[0] != 42) throw new IllegalStateException();
    }
    synchronized void save(byte[] data) throws Exception {
        if (data == null || data.length > 8192 || exists()) throw new IllegalStateException();
        String sealed = seal(data);
        byte[] check = open(sealed);
        boolean ok = Arrays.equals(data, check);
        Arrays.fill(check,(byte)0);
        if (!ok || !prefs.edit().putString(KEY,sealed).commit()) {
            prefs.edit().remove(KEY).commit();
            throw new IllegalStateException();
        }
    }
    synchronized byte[] read() throws Exception { return open(prefs.getString(KEY,null)); }
    synchronized void forget() throws Exception {
        store().deleteEntry(KEY);
        if (!prefs.edit().remove(KEY).commit()) throw new IllegalStateException();
    }
}
