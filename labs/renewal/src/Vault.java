package ru.natro.renewallab;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Single user's explicit pairing. No backup, plaintext file, account login or network export. */
final class Vault implements Cycle.Store {
    private static final String KEY = "natro_lab_rp_v1";
    private static final String CYCLE = "natro_lab_cycle_v1";
    // An old Activity's worker can outlive that Activity. Serialize all instances.
    private static final Object LOCK = new Object();
    private static boolean uncertain;
    private final SharedPreferences prefs;
    Vault(Context context) { prefs = context.getSharedPreferences("pair", Context.MODE_PRIVATE); }
    synchronized boolean exists() { synchronized (LOCK) { return prefs.contains(KEY); } }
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
    // Pair v1 has no AAD. Only initial pairing can create the Keystore key.
    private String seal(byte[] data, byte[] aad) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key(aad==null));
        if (aad!=null) cipher.updateAAD(aad);
        byte[] encrypted = cipher.doFinal(data), iv = cipher.getIV();
        if (iv.length != 12) throw new IllegalStateException();
        byte[] result = Arrays.copyOf(iv, iv.length + encrypted.length);
        System.arraycopy(encrypted,0,result,iv.length,encrypted.length);
        return Base64.encodeToString(result, Base64.NO_WRAP);
    }
    private byte[] open(String encoded, byte[] aad) throws Exception {
        if (encoded == null || encoded.length() > (aad==null ? 12000 : 720)) throw new IllegalStateException();
        byte[] sealed = Base64.decode(encoded, Base64.NO_WRAP);
        if (sealed.length < 28 || !encoded.equals(Base64.encodeToString(sealed,Base64.NO_WRAP)))
            throw new IllegalStateException();
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,sealed,0,12));
        if (aad!=null) cipher.updateAAD(aad);
        return cipher.doFinal(sealed,12,sealed.length-12);
    }
    synchronized void preflight() throws Exception {
        synchronized (LOCK) {
            if (exists() || open(seal(new byte[]{42},null),null)[0] != 42) throw new IllegalStateException();
        }
    }
    synchronized void save(byte[] data) throws Exception {
        synchronized (LOCK) {
            if (data == null || data.length > 8192 || exists()) throw new IllegalStateException();
            String sealed = seal(data,null);
            byte[] check = open(sealed,null);
            boolean ok = Arrays.equals(data, check);
            Arrays.fill(check,(byte)0);
            if (!ok || !prefs.edit().putString(KEY,sealed).remove(CYCLE).commit()) {
                prefs.edit().remove(KEY).commit();
                throw new IllegalStateException();
            }
            uncertain=false;
        }
    }
    synchronized byte[] read() throws Exception {
        synchronized (LOCK) { return open(prefs.getString(KEY,null),null); }
    }
    private byte[] cycleAAD() throws Exception {
        String pair=prefs.getString(KEY,null);
        if (pair==null || pair.length()>12000) throw new IllegalStateException();
        return MessageDigest.getInstance("SHA-256").digest((CYCLE+":"+pair).getBytes(StandardCharsets.UTF_8));
    }
    synchronized boolean hasCycle() {
        synchronized (LOCK) { return uncertain || prefs.contains(CYCLE); }
    }
    public synchronized String cycle() throws Exception {
        synchronized (LOCK) {
            if (uncertain) throw new IllegalStateException();
            if (!prefs.contains(CYCLE)) return "";
            byte[] data=open(prefs.getString(CYCLE,null),cycleAAD());
            try {
                if (data.length==0 || data.length>512) throw new IllegalStateException();
                for (byte b:data) if (b<0) throw new IllegalStateException();
                return new String(data,StandardCharsets.US_ASCII);
            } finally { Arrays.fill(data,(byte)0); }
        }
    }
    public synchronized void saveCycle(String ascii) throws Exception {
        synchronized (LOCK) {
            if (ascii==null || ascii.isEmpty() || ascii.length()>512) throw new IllegalArgumentException();
            for (int i=0;i<ascii.length();i++) if (ascii.charAt(i)>127) throw new IllegalArgumentException();
            cycle(); // Never silently replace a damaged record or another pair's consent.
            Arrays.fill(read(),(byte)0); // Authenticate the existing pair even on first opt-in.
            byte[] data=ascii.getBytes(StandardCharsets.US_ASCII);
            String sealed;
            try { sealed=seal(data,cycleAAD()); }
            finally { Arrays.fill(data,(byte)0); }
            try {
                if (!prefs.edit().putString(CYCLE,sealed).commit() ||
                        !sealed.equals(prefs.getString(CYCLE,null)) || !ascii.equals(cycle()))
                    throw new IllegalStateException();
            } catch (Exception e) {
                blockCycle();
                throw e;
            }
        }
    }
    // A failed commit can still change SharedPreferences in memory. Block every
    // instance until explicit reset and best-effort persist an invalid marker.
    private void blockCycle() {
        uncertain=true;
        try { prefs.edit().putString(CYCLE,"!").commit(); }
        catch (RuntimeException ignored) { }
    }
    synchronized void clearCycle() throws Exception {
        synchronized (LOCK) { clear(false); }
    }
    synchronized void forget() throws Exception {
        synchronized (LOCK) {
            store().deleteEntry(KEY);
            clear(true);
        }
    }
    private void clear(boolean pair) throws Exception {
        try {
            SharedPreferences.Editor edit=prefs.edit().remove(CYCLE);
            if (pair) edit.remove(KEY);
            if (!edit.commit() || prefs.contains(CYCLE) || (pair && exists()))
                throw new IllegalStateException();
            uncertain=false;
        } catch (Exception e) {
            blockCycle();
            throw e;
        }
    }
}
