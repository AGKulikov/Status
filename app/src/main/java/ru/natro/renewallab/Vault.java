/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.renewallab;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * One device-bound record. The Activity, boot receiver and worker all run in
 * :renewal. A single monitor serializes their read/modify/write operations.
 * No migration from the standalone Lab's UID, credentials or consent.
 */
final class Vault implements Cycle.Store, BatchState.Store {
    private static final Object LOCK = new Object();
    static void awaitActiveWrite() {
        synchronized (LOCK) { /* leave any in-flight AtomicFile commit before shutdown */ }
    }
    private static final String KEY = "natro_lab_rp_v1";
    private static final byte[] RECORD = "natro.renewal.record.v1".getBytes(StandardCharsets.US_ASCII);
    private static final int PAIR_MAX=8192, CYCLE_MAX=512, PORTAL_MAX=65536;
    private static final int IV=12, OVERHEAD=IV+16;
    private static final int MAX_FILE=12+PAIR_MAX+CYCLE_MAX+PORTAL_MAX+2*OVERHEAD+BatchState.MAX_BYTES;
    private static boolean uncertain;
    private final AtomicFile file;
    private final File blocked;

    Vault(Context context) {
        File parent=context.getNoBackupFilesDir();
        if (parent==null) throw new IllegalStateException();
        File root=new File(parent,"natro-renewal");
        file=new AtomicFile(new File(root,"state"));
        blocked=new File(root,"blocked");
    }

    boolean exists() {
        synchronized (LOCK) {
            return uncertain || blocked.exists() || file.getBaseFile().exists()
                    || new File(file.getBaseFile().getPath()+".bak").exists();
        }
    }

    private KeyStore store() throws Exception {
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        return store;
    }
    private SecretKey key(boolean create) throws Exception {
        KeyStore store=store();
        if (store.containsAlias(KEY)) return (SecretKey)store.getKey(KEY,null);
        if (!create) throw new IllegalStateException();
        KeyGenerator generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
        return generator.generateKey();
    }
    private byte[] seal(byte[] data,byte[] aad,boolean create) throws Exception {
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key(create));
        cipher.updateAAD(aad);
        byte[] encrypted=cipher.doFinal(data), iv=cipher.getIV();
        if (iv.length!=IV || encrypted.length!=data.length+16) throw new IllegalStateException();
        return ByteBuffer.allocate(data.length+OVERHEAD).put(iv).put(encrypted).array();
    }
    private byte[] open(byte[] sealed,byte[] aad) throws Exception {
        if (sealed.length<=OVERHEAD) throw new IOException();
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,sealed,0,IV));
        cipher.updateAAD(aad);
        return cipher.doFinal(sealed,IV,sealed.length-IV);
    }

    // The portal session is itself sealed. Reading the pairing or updating the
    // high-water mark never materializes an Apple session in plaintext.
    private static final class Record implements AutoCloseable {
        final byte[] pair;
        byte[] cycle=new byte[0], portal=new byte[0];
        BatchState batch;
        Record(byte[] pair) { this.pair=pair; }
        boolean batchActive() { return batch!=null && batch.enabled; }
        Cycle single() throws IOException {
            return Cycle.decode(new String(cycle,StandardCharsets.US_ASCII));
        }
        byte[] batchAAD() throws Exception {
            MessageDigest h=MessageDigest.getInstance("SHA-256");
            h.update(batch.context());
            return h.digest(pair);
        }
        byte[] sessionAAD(String id) throws Exception {
            if (id==null || !id.matches("[0-9a-f]{32}")) throw new IllegalArgumentException();
            MessageDigest h=MessageDigest.getInstance("SHA-256");
            h.update(("natro.renewal.portal.v1:"+id).getBytes(StandardCharsets.US_ASCII));
            return h.digest(pair);
        }
        @Override public void close() {
            Arrays.fill(pair,(byte)0);
            Arrays.fill(cycle,(byte)0);
        }
    }

    private byte[] disk() throws IOException {
        if (uncertain || blocked.exists()) throw new IOException();
        try (DataInputStream in=new DataInputStream(file.openRead())) {
            long length=file.getBaseFile().length();
            if (length<=OVERHEAD || length>MAX_FILE) throw new IOException();
            byte[] data=new byte[(int)length];
            in.readFully(data);
            if (in.read()!=-1) throw new IOException();
            return data;
        }
    }

    private Record load() throws Exception {
        byte[] plain=open(disk(),RECORD);
        try {
            if (plain.length<12) throw new IOException();
            ByteBuffer b=ByteBuffer.wrap(plain);
            int p=b.getInt(), c=b.getInt(), s=b.getInt();
            if (p<=0 || p>PAIR_MAX || c<0 || c>CYCLE_MAX || s<0 || s>PORTAL_MAX+OVERHEAD
                    || (s>0 && s<=OVERHEAD) || p+c+s>b.remaining()
                    || b.remaining()-p-c-s>BatchState.MAX_BYTES) throw new IOException();
            Record r=new Record(new byte[p]);
            r.cycle=new byte[c];
            r.portal=new byte[s];
            b.get(r.pair).get(r.cycle).get(r.portal);
            // v1 ends after the session. A versioned, authenticated tail appears
            // only once bulk renewal is authorized. Never silently drop it.
            if(b.hasRemaining()) {
                try {
                    r.batch=BatchState.decode(Arrays.copyOfRange(plain,b.position(),plain.length));
                    if(r.batchActive()) {
                        Cycle single=r.single();
                        if(s==0 || (single!=null && single.enabled)) throw new IOException();
                    }
                } catch(IOException invalid) {
                    r.close();
                    throw invalid;
                }
            }
            return r;
        } finally { Arrays.fill(plain,(byte)0); }
    }
    private void commit(Record r,boolean create) throws Exception {
        byte[] batch=r.batch==null?new byte[0]:r.batch.encode();
        byte[] plain=ByteBuffer.allocate(12+r.pair.length+r.cycle.length+r.portal.length+batch.length)
                .putInt(r.pair.length).putInt(r.cycle.length).putInt(r.portal.length)
                .put(r.pair).put(r.cycle).put(r.portal).put(batch).array();
        try {
            byte[] encrypted=seal(plain,RECORD,create);
            FileOutputStream out=file.startWrite();
            try {
                out.write(encrypted);
                out.getFD().sync();
                file.finishWrite(out);
            } catch (Exception e) {
                file.failWrite(out);
                throw e;
            }
            // API 28 AtomicFile may only log a failed rename, sync or close.
            byte[] check=open(disk(),RECORD);
            try {
                if (!MessageDigest.isEqual(plain,check)) throw new IOException();
            } finally { Arrays.fill(check,(byte)0); }
        } catch (Exception e) {
            // A failed commit must never permit automatic replay of stale consent.
            uncertain=true;
            try { blocked.createNewFile(); }
            catch (IOException ignored) { /* no usable local storage */ }
            throw e;
        } finally { Arrays.fill(plain,(byte)0); }
    }

    void preflight() throws Exception {
        synchronized (LOCK) {
            if (exists() || open(seal(new byte[]{42},RECORD,true),RECORD)[0]!=42)
                throw new IllegalStateException();
        }
    }
    void save(byte[] data) throws Exception {
        synchronized (LOCK) {
            if (data==null || data.length==0 || data.length>PAIR_MAX || exists())
                throw new IllegalStateException();
            try (Record r=new Record(data.clone())) { commit(r,true); }
        }
    }
    byte[] read() throws Exception {
        synchronized (LOCK) {
            try (Record r=load()) { return r.pair.clone(); }
        }
    }
    boolean hasCycle() {
        synchronized (LOCK) {
            try { return !cycle().isEmpty(); }
            catch (Exception unavailable) { return true; }
        }
    }
    @Override public String cycle() throws Exception {
        synchronized (LOCK) {
            if (!exists()) return "";
            try (Record r=load()) { return new String(r.cycle,StandardCharsets.US_ASCII); }
        }
    }
    private static Cycle portalGrant(String ascii) {
        try {
            Cycle grant=Cycle.decode(ascii);
            return grant!=null && grant.enabled && grant.builtin()?grant:null;
        } catch (IOException unknown) {
            // The store accepts opaque ASCII, but unknown grants cannot retain a session.
            return null;
        }
    }
    @Override public void saveCycle(String ascii) throws Exception {
        saveGrant(ascii,null);
    }
    // The caller owns the session buffer and erases it after the synchronous commit.
    @Override public void saveGrant(String ascii,byte[] session) throws Exception {
        synchronized (LOCK) {
            if (ascii==null || ascii.isEmpty() || ascii.length()>CYCLE_MAX) throw new IllegalArgumentException();
            for (int i=0;i<ascii.length();i++) if (ascii.charAt(i)>127) throw new IllegalArgumentException();
            Cycle next=portalGrant(ascii);
            if (session!=null && (session.length==0 || session.length>PORTAL_MAX || next==null))
                throw new IllegalArgumentException();
            try (Record r=load()) {
                // Also protects the manual authorization path, which must
                // reserve via Cycle.saveCycle before sending any bytes.
                if (r.batchActive()) throw new IOException();
                if (r.batch!=null) {
                    Cycle item=Cycle.decode(ascii);
                    if ((item.enabled || item.pending)
                            && !r.batch.allowsSingle(item.digest,item.expiry,item.pending)) throw new IOException();
                }
                if (session!=null) {
                    // Seal the grant and its session in a single AtomicFile replacement.
                    r.portal=seal(session,r.sessionAAD(next.token),false);
                } else if (next!=null) {
                    // A checkpoint update may retain only the current grant's sealed session.
                    Cycle prior=portalGrant(new String(r.cycle,StandardCharsets.US_ASCII));
                    if (r.portal.length==0 || !next.continuesPortal(prior)) throw new IOException();
                } else r.portal=new byte[0];
                Arrays.fill(r.cycle,(byte)0);
                r.cycle=ascii.getBytes(StandardCharsets.US_ASCII);
                commit(r,false);
            }
        }
    }
    // The caller owns and clears the returned session after a single request.
    byte[] readPortal(String id) throws Exception {
        synchronized (LOCK) {
            try (Record r=load()) {
                Cycle active=portalGrant(new String(r.cycle,StandardCharsets.US_ASCII));
                if (active==null || !active.token.equals(id)) throw new IOException();
                return open(r.portal,r.sessionAAD(id));
            }
        }
    }
    void clearPortal() throws Exception {
        synchronized (LOCK) {
            if (!exists()) return;
            try (Record r=load()) {
                if (r.batchActive()) throw new IOException();
                if (r.portal.length==0) return;
                r.portal=new byte[0];
                commit(r,false);
            }
        }
    }
    void clearCycle() throws Exception {
        synchronized (LOCK) {
            if (!exists()) return;
            try (Record r=load()) {
                if (r.batchActive()) throw new IOException();
                Arrays.fill(r.cycle,(byte)0);
                r.cycle=r.portal=new byte[0];
                commit(r,false);
            }
        }
    }
    @Override public BatchState batch() throws Exception {
        synchronized (LOCK) {
            if (!exists()) return null;
            try (Record r=load()) { return r.batch; }
        }
    }
    @Override public boolean enableBatch(String team,byte[] session) throws Exception {
        synchronized (LOCK) {
            if (!exists() || session==null || session.length==0 || session.length>PORTAL_MAX) return false;
            try (Record r=load()) {
                Cycle single=r.single();
                if (single!=null && single.enabled) return false;
                BatchState next=BatchState.enable(r.batch,team);
                if (next==null) return false;
                r.batch=next;
                r.portal=seal(session,r.batchAAD(),false);
                commit(r,false);
                return true;
            }
        }
    }
    @Override public byte[] batchSession(BatchState grant) throws Exception {
        synchronized (LOCK) {
            try (Record r=load()) {
                if (grant==null || !grant.sameGrant(r.batch)) throw new IOException();
                return open(r.portal,r.batchAAD());
            }
        }
    }
    @Override public boolean disableBatch(BatchState grant) throws Exception {
        synchronized (LOCK) {
            if (grant==null || !exists()) return false;
            try (Record r=load()) {
                if (!grant.sameGrant(r.batch)) return false;
                r.batch=r.batch.disable();
                r.portal=new byte[0];
                commit(r,false);
                return true;
            }
        }
    }
    @Override public BatchState reserveForWrite(BatchState grant,Profiles.Entry source,Profiles.Entry next) throws Exception {
        if(source==null || next==null || !source.appId.equals(next.appId)
                || !next.expiry.isAfter(source.expiry)) return null;
        return checkpoint(grant,source.bundle(),next,false,source);
    }
    boolean reserve(BatchState grant,String bundle,Profiles.Entry next) throws Exception {
        return checkpoint(grant,bundle,next,false,null)!=null;
    }
    @Override public boolean confirm(BatchState grant,String bundle,Profiles.Entry installed) throws Exception {
        return checkpoint(grant,bundle,installed,true,null)!=null;
    }
    @Override public boolean notInstalled(BatchState before,String bundle,Profiles.Entry attempted) throws Exception {
        synchronized (LOCK) {
            if(before==null || !exists()) return false;
            try(Record r=load()) {
                if(!before.sameGrant(r.batch)) return false;
                BatchState next=r.batch.notInstalled(before,bundle,attempted);
                if(next==null) return false;
                r.batch=next;
                commit(r,false);
                return true;
            }
        }
    }
    private BatchState checkpoint(BatchState grant,String bundle,Profiles.Entry entry,boolean confirm,
                                  Profiles.Entry source)
            throws Exception {
        synchronized (LOCK) {
            if (grant==null || !exists()) return null;
            try (Record r=load()) {
                BatchState prior=r.batch;
                if (!grant.sameGrant(prior) || (source!=null && !prior.canContinue(bundle,source))) return null;
                // Compare the current on-disk history, never a visit's older snapshot.
                BatchState next=confirm?r.batch.confirm(bundle,entry):r.batch.reserve(bundle,entry);
                if (next==null) return null;
                if (!confirm && Profiles.isTest(bundle)) {
                    Cycle single=r.single();
                    if (single!=null && (single.pending || single.digest.equals(entry.digest)
                            || !entry.expiry.isAfter(single.expiry))) return null;
                }
                r.batch=next;
                commit(r,false);
                return prior;
            }
        }
    }
    void forget() throws Exception {
        synchronized (LOCK) {
            uncertain=true;
            store().deleteEntry(KEY);
            file.delete();
            if (blocked.exists() && !blocked.delete()) throw new IOException();
            uncertain=false;
            if (exists() || store().containsAlias(KEY)) {
                uncertain=true;
                throw new IOException();
            }
        }
    }
}
