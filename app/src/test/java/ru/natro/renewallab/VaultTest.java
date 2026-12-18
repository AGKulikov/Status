/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.renewallab;

import android.app.Application;
import android.content.Context;
import dezz.status.widget.backup.BackupStorage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.*;
import java.security.cert.Certificate;
import java.util.*;
import java.util.concurrent.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** API 28 AtomicFile and real AES-GCM. A temporary JVM key substitutes for device hardware. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class)
public class VaultTest {
    @Test public void suspensionBlocksRestartWithoutChangingStoredConsent() throws Exception {
        Context app = RuntimeEnvironment.getApplication();
        Vault vault = new Vault(app);
        boolean before = vault.exists();
        CompletableFuture<Boolean> done = new CompletableFuture<>();
        AutoService.suspendForServiceMode(done::complete);
        assertTrue(done.get(2, TimeUnit.SECONDS));
        AutoService.refreshNow(app);
        AutoService.start(app);
        assertNull(org.robolectric.Shadows.shadowOf((Application) app).getNextStartedService());
        assertEquals(before, vault.exists());
    }

    private static final String ID="0123456789abcdef0123456789abcdef";
    private static final byte[] PAIR="synthetic-apple-pairing".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] SESSION="synthetic-apple-session".getBytes(StandardCharsets.US_ASCII);
    private static final String HASH="0123456789ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789ABCDEF";
    private static final String CYCLE="1|Y|"+HASH+"|"+HASH+"|2030-01-01T08:30|V|"+Cycle.BUILTIN+"|"+ID+"|"+ID;
    private static SecretKey key;
    private static int reads;
    private static int failRead;
    private final Provider provider=new Provider("NatroRenewalFixture",1.0,"Test only") {{
        put("KeyStore.AndroidKeyStore",Store.class.getName());
    }};
    private Context context;
    private File file;
    private Vault first,second;

    public static final class Store extends KeyStoreSpi {
        public boolean engineContainsAlias(String alias) { return "natro_lab_rp_v1".equals(alias) && key!=null; }
        public Key engineGetKey(String alias,char[] password) {
            if (++reads==failRead) throw new ProviderException("simulated key failure");
            return engineContainsAlias(alias)?key:null;
        }
        public void engineDeleteEntry(String alias) { if (engineContainsAlias(alias)) key=null; }
        public void engineLoad(InputStream in,char[] password) {}
        public void engineStore(OutputStream out,char[] password) { throw new AssertionError(); }
        public Certificate[] engineGetCertificateChain(String alias) { throw new AssertionError(); }
        public Certificate engineGetCertificate(String alias) { throw new AssertionError(); }
        public Date engineGetCreationDate(String alias) { throw new AssertionError(); }
        public void engineSetKeyEntry(String alias,Key k,char[] p,Certificate[] chain) { throw new AssertionError(); }
        public void engineSetKeyEntry(String alias,byte[] k,Certificate[] chain) { throw new AssertionError(); }
        public void engineSetCertificateEntry(String alias,Certificate c) { throw new AssertionError(); }
        public Enumeration<String> engineAliases() { throw new AssertionError(); }
        public int engineSize() { throw new AssertionError(); }
        public boolean engineIsKeyEntry(String alias) { throw new AssertionError(); }
        public boolean engineIsCertificateEntry(String alias) { throw new AssertionError(); }
        public String engineGetCertificateAlias(Certificate c) { throw new AssertionError(); }
    }

    @Before public void setUp() throws Exception {
        context=RuntimeEnvironment.getApplication();
        file=new File(context.getNoBackupFilesDir(),"natro-renewal/state");
        first=new Vault(context);
        second=new Vault(context);
        KeyGenerator generator=KeyGenerator.getInstance("AES");
        generator.init(256);
        key=generator.generateKey();
        reads=failRead=0;
        assertEquals(1,Security.insertProviderAt(provider,1));
    }
    @After public void tearDown() throws Exception {
        try { first.forget(); }
        finally {
            if (Security.getProvider(provider.getName())==provider) Security.removeProvider(provider.getName());
            key=null;
        }
    }
    private void setupRecord() throws Exception {
        first.preflight();
        first.save(PAIR);
        first.saveGrant(CYCLE,SESSION);
    }

    @Test public void oneDeviceRecordIsEncryptedAndNeverExported() throws Exception {
        setupRecord();
        assertTrue(file.isFile());
        String bytes=new String(Files.readAllBytes(file.toPath()),StandardCharsets.ISO_8859_1);
        for (String secret:Arrays.asList("synthetic-apple-pairing","synthetic-apple-session",CYCLE,ID))
            assertFalse(bytes.contains(secret));
        File ordinary=new File(context.getNoBackupFilesDir(),"portable.bin");
        Files.write(ordinary.toPath(),new byte[]{1});
        Map<String,File> files=new BackupStorage(context).transaction().currentFiles();
        assertTrue(files.containsKey("ce_no_backup/portable.bin"));
        for (String path:files.keySet()) assertFalse(path.startsWith("ce_no_backup/natro-renewal/"));
        assertArrayEquals(PAIR,second.read());
        assertEquals(CYCLE,second.cycle());
        assertArrayEquals(SESSION,second.readPortal(ID));
    }

    @Test public void portalIsBoundToGrantAndPairEvenInsideAnAuthenticatedRecord() throws Exception {
        setupRecord();
        assertThrows(Exception.class,()->second.readPortal("ffffffffffffffffffffffffffffffff"));
        assertArrayEquals(SESSION,second.readPortal(ID));
        // Simulate a future bug moving a session to a different pairing, using
        // the synthetic key to generate a valid outer envelope for that pair.
        byte[] sealed=Files.readAllBytes(file.toPath());
        byte[] aad="natro.renewal.record.v1".getBytes(StandardCharsets.US_ASCII);
        Cipher aes=Cipher.getInstance("AES/GCM/NoPadding");
        aes.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,sealed,0,12));
        aes.updateAAD(aad);
        byte[] plain=aes.doFinal(sealed,12,sealed.length-12);
        plain[12]^=1;
        aes.init(Cipher.ENCRYPT_MODE,key);
        aes.updateAAD(aad);
        try(FileOutputStream out=new FileOutputStream(file)) {
            out.write(aes.getIV());
            out.write(aes.doFinal(plain));
        }
        assertFalse(Arrays.equals(PAIR,second.read()));
        assertThrows(Exception.class,()->second.readPortal(ID));
    }

    @Test public void resetAndForgetInvalidateApprovalsAcrossInstances() throws Exception {
        setupRecord();
        second.clearPortal();
        assertThrows(Exception.class,()->first.readPortal(ID));
        assertArrayEquals(PAIR,first.read());
        assertEquals(CYCLE,first.cycle());
        first.saveGrant(CYCLE,SESSION);
        second.clearCycle();
        assertEquals("",first.cycle());
        assertThrows(Exception.class,()->first.readPortal(ID));
        first.saveGrant(CYCLE,SESSION);
        second.forget();
        assertNull(key);
        assertFalse(file.exists());
        assertFalse(first.exists());
        assertEquals("",first.cycle());
        assertThrows(Exception.class,()->first.readPortal(ID));
        assertThrows(Exception.class,()->first.saveGrant(CYCLE,SESSION));
    }

    @Test public void disablingOrSwitchingSourceRevokesSessionInSingleWrite() throws Exception {
        setupRecord();
        String pending=CYCLE.replace("|V|","|P|");
        first.saveCycle(pending);
        assertArrayEquals(SESSION,second.readPortal(ID));
        Cycle.disable(first); // simulate process exit before any UI cleanup
        Cycle stopped=Cycle.decode(second.cycle());
        assertFalse(stopped.enabled);
        assertTrue(stopped.pending);
        assertEquals(HASH,stopped.digest);
        assertThrows(Exception.class,()->second.readPortal(ID));
        for (String replacement:Arrays.asList(CYCLE.replace(Cycle.BUILTIN,"fixture.invalid"),
                CYCLE.replace(Cycle.BUILTIN+"|"+ID,"|"),"test")) {
            first.saveGrant(CYCLE,SESSION);
            second.saveCycle(replacement);
            assertEquals(replacement,first.cycle());
            assertThrows(Exception.class,()->first.readPortal(ID));
            assertArrayEquals(PAIR,first.read());
        }
    }

    @Test public void boundedWritesRejectInvalidInputBeforeChangingAnything() throws Exception {
        assertThrows(Exception.class,()->first.save(new byte[0]));
        assertThrows(Exception.class,()->first.save(new byte[8193]));
        assertThrows(Exception.class,()->first.saveCycle(CYCLE));
        assertThrows(Exception.class,()->first.saveGrant(CYCLE,SESSION));
        first.save(new byte[8192]);
        assertThrows(Exception.class,()->second.save(PAIR));
        byte[] maximum=new byte[65536];
        new Random(27).nextBytes(maximum);
        char[] chars=new char[512];
        Arrays.fill(chars,'a');
        String cycle=new String(chars);
        first.saveCycle(cycle);
        assertThrows(IllegalArgumentException.class,()->second.saveCycle(cycle+"a"));
        assertThrows(IllegalArgumentException.class,()->second.saveCycle("э"));
        assertEquals(cycle,second.cycle());
        first.saveGrant(CYCLE,maximum);
        assertThrows(IllegalArgumentException.class,()->second.saveGrant(CYCLE,new byte[65537]));
        assertThrows(IllegalArgumentException.class,()->second.saveGrant(CYCLE,new byte[0]));
        assertThrows(IllegalArgumentException.class,()->second.saveGrant(CYCLE.replace(ID,ID.toUpperCase(Locale.ROOT)),SESSION));
        assertThrows(IllegalArgumentException.class,()->second.saveGrant(CYCLE.replace(ID,ID.substring(1)),SESSION));
        assertThrows(IllegalArgumentException.class,()->second.saveGrant(cycle,SESSION));
        assertEquals(CYCLE,second.cycle());
        assertArrayEquals(maximum,second.readPortal(ID));
    }

    @Test public void partialWriteRecoversWholePreviousRecord() throws Exception {
        setupRecord();
        assertTrue(file.renameTo(new File(file.getPath()+".bak")));
        Files.write(file.toPath(),new byte[]{1,2,3});
        assertArrayEquals(PAIR,second.read());
        assertEquals(CYCLE,second.cycle());
        assertArrayEquals(SESSION,second.readPortal(ID));
    }

    @Test public void corruptionOrLossOfKeyDoesNotBecomeEmptyConsent() throws Exception {
        setupRecord();
        byte[] old=Files.readAllBytes(file.toPath());
        byte[] bad=old.clone();
        bad[bad.length-1]^=1;
        for (byte[] damage:new byte[][] { bad, new byte[17], new byte[80000] }) {
            Files.write(file.toPath(),damage);
            assertTrue(second.exists());
            assertThrows(Exception.class,second::cycle);
            assertThrows(Exception.class,()->second.readPortal(ID));
            assertThrows(Exception.class,()->second.saveCycle("reset"));
        }
        Files.write(file.toPath(),old);
        key=null;
        assertThrows(Exception.class,second::cycle);
        assertThrows(Exception.class,()->second.readPortal(ID));
        assertThrows(Exception.class,()->second.save(PAIR));
    }

    @Test public void failedCommitBlocksPreviousGrantUntilExplicitReset() throws Exception {
        setupRecord();
        failRead=reads+2; // load succeeds and sealing the replacement fails
        assertThrows(Exception.class,()->first.saveCycle("replacement"));
        assertTrue(new File(file.getParentFile(),"blocked").isFile());
        assertThrows(Exception.class,second::cycle);
        assertThrows(Exception.class,()->second.readPortal(ID));
        second.forget();
        assertFalse(first.exists());
    }

    private static Inventory inventory() {
        String team="TEAM012345", bundle=Profiles.TEST, app=team+"."+bundle;
        Profiles.Entry e=new Profiles.Entry("Natro Test",java.time.LocalDateTime.parse("2030-01-01T08:30"),
            app,team,HASH);
        return Inventory.from(new Profiles.Report(true,"",Collections.singletonList(e)),
                "OK\n"+bundle+"\t"+app+"\t"+team+"\t1.1\t2");
    }

    @Test public void declinedOrFailedGrantLeavesNoOrphanSession() throws Exception {
        first.save(PAIR);
        byte[] before=Files.readAllBytes(file.toPath());
        assertFalse(Cycle.enable(first,inventory(),"BAD",Cycle.BUILTIN,ID,SESSION));
        assertThrows(Exception.class,()->Cycle.enable(first,inventory(),HASH,Cycle.BUILTIN,ID));
        assertThrows(Exception.class,()->Cycle.enable(first,inventory(),HASH,"","",SESSION));
        failRead=reads+2; // load succeeds, then sealing the inner session fails
        assertThrows(Exception.class,()->first.saveGrant(CYCLE,SESSION));
        assertArrayEquals(before,Files.readAllBytes(file.toPath()));
        assertEquals("",second.cycle());
        assertThrows(Exception.class,()->second.readPortal(ID));
        assertTrue(Cycle.enable(first,inventory(),HASH,Cycle.BUILTIN,ID,SESSION));
        assertFalse(Cycle.enable(second,inventory(),HASH,Cycle.BUILTIN,ID,new byte[]{5}));
        assertArrayEquals(SESSION,second.readPortal(ID));
    }

    @Test public void staleFailureCannotDisableReplacedGrantOrUpdatedCheckpoint() throws Exception {
        setupRecord();
        Cycle old=Cycle.decode(first.cycle());
        assertFalse(Cycle.disableIfCurrent(first,null));
        String pending=CYCLE.replace("|V|","|P|");
        second.saveCycle(pending);
        assertFalse(Cycle.disableIfCurrent(first,old));
        assertTrue(Cycle.disableIfCurrent(first,Cycle.decode(pending)));
        Cycle off=Cycle.decode(second.cycle());
        assertFalse(off.enabled);
        assertTrue(off.pending);
        assertFalse(Cycle.disableIfCurrent(first,off));
        assertThrows(Exception.class,()->second.readPortal(ID));
        assertTrue(Cycle.enable(second,inventory(),HASH,Cycle.BUILTIN,ID,SESSION));
        assertFalse(Cycle.disableIfCurrent(first,old));
        assertThrows(Exception.class,()->first.saveCycle(CYCLE));
        assertArrayEquals(SESSION,first.readPortal(ID));
        assertTrue(Cycle.decode(first.cycle()).enabled);
    }

    @Test public void competingGrantsCanOnlyCommitOneMatchingSession() throws Exception {
        first.save(PAIR);
        String other="ffffffffffffffffffffffffffffffff";
        byte[] alternative={6,9};
        ExecutorService pool=Executors.newFixedThreadPool(2);
        boolean won;
        try {
            CountDownLatch go=new CountDownLatch(1);
            Future<Boolean> a=pool.submit(()->{
                go.await(); return Cycle.enable(first,inventory(),HASH,Cycle.BUILTIN,ID,SESSION);
            });
            Future<Boolean> b=pool.submit(()->{
                go.await(); return Cycle.enable(second,inventory(),HASH,Cycle.BUILTIN,other,alternative);
            });
            go.countDown();
            won=a.get(10,TimeUnit.SECONDS);
            assertNotEquals(won,b.get(10,TimeUnit.SECONDS).booleanValue());
        } finally { pool.shutdownNow(); }
        Cycle stored=Cycle.decode(second.cycle());
        assertEquals(won?ID:other,stored.token);
        assertArrayEquals(won?SESSION:alternative,second.readPortal(stored.token));
        assertThrows(Exception.class,()->first.readPortal(won?other:ID));
    }

    @Test public void concurrentCheckpointAndRevocationCannotResurrectSession() throws Exception {
        setupRecord();
        String pending=CYCLE.replace("|V|","|P|");
        ExecutorService pool=Executors.newFixedThreadPool(2);
        try {
            CountDownLatch go=new CountDownLatch(1);
            Future<?> a=pool.submit(()->{ go.await(); Cycle.disable(first); return null; });
            Future<?> b=pool.submit(()->{
                go.await();
                try { second.saveCycle(pending); }
                catch(IOException rejected) { assertFalse(Cycle.decode(second.cycle()).enabled); }
                return null;
            });
            go.countDown();
            a.get(10,TimeUnit.SECONDS);
            b.get(10,TimeUnit.SECONDS);
        } finally { pool.shutdownNow(); }
        assertFalse(Cycle.decode(first.cycle()).enabled);
        assertThrows(Exception.class,()->second.readPortal(ID));
    }

    private static final String TEAM="TEAM012345", APP="org.example.app";
    private static Profiles.Entry profile(String bundle,int days) throws Exception {
        return new Profiles.Entry("Synthetic",java.time.LocalDateTime.of(2030,1,1,8,30).plusDays(days),
                TEAM+"."+bundle,TEAM,Profiles.digest((bundle+days).getBytes(StandardCharsets.US_ASCII)));
    }

    @Test public void batchOpensLegacyStateAndPreservesHistoryAcrossModeSwitches() throws Exception {
        assertNull(first.batch());
        assertFalse(first.enableBatch(TEAM,SESSION));
        setupRecord(); // v1 record without a batch tail
        assertNull(second.batch());
        assertFalse(second.enableBatch(TEAM,SESSION));
        assertArrayEquals(SESSION,first.readPortal(ID));
        Cycle.disable(first);
        String old=first.cycle();
        assertFalse(second.enableBatch(TEAM,new byte[0]));
        assertFalse(second.enableBatch(TEAM,new byte[65537]));
        assertTrue(second.enableBatch(TEAM,SESSION));
        BatchState grant=first.batch();
        assertTrue(grant.enabled && grant.sameGrant(second.batch()));
        assertFalse(first.enableBatch(TEAM,new byte[]{1}));
        assertThrows(Exception.class,()->second.saveGrant(CYCLE,SESSION));
        assertThrows(Exception.class,()->second.saveCycle(CYCLE.replace("|V|","|P|")));
        assertThrows(Exception.class,second::clearPortal);
        assertThrows(Exception.class,second::clearCycle);
        assertEquals(old,first.cycle());
        assertArrayEquals(SESSION,first.batchSession(grant));
        assertThrows(Exception.class,()->second.readPortal(ID));
        assertFalse(first.reserve(grant,Profiles.TEST,profile(Profiles.TEST,0)));
        assertTrue(second.reserve(grant,APP,profile(APP,1)));
        assertFalse(first.reserve(grant,APP,profile(APP,2)));
        assertTrue(first.disableBatch(grant));
        assertThrows(Exception.class,()->second.batchSession(grant));
        assertFalse(second.disableBatch(grant));
        assertTrue(second.batch().pending(APP));
        assertTrue(Cycle.enable(first,inventory(),HASH,Cycle.BUILTIN,ID,SESSION));
        assertFalse(second.enableBatch(TEAM,SESSION));
        Cycle.disable(first);
        assertTrue(second.enableBatch(TEAM,new byte[]{2}));
        BatchState current=first.batch();
        assertTrue(current.pending(APP));
        assertFalse(first.disableBatch(grant));
        assertFalse(first.confirm(grant,APP,profile(APP,1)));
        assertThrows(Exception.class,()->second.batchSession(grant));
        assertArrayEquals(new byte[]{2},first.batchSession(current));
        assertFalse(first.confirm(current,APP,profile(APP,2)));
        assertTrue(second.confirm(current,APP,profile(APP,1)));
        assertFalse(first.confirm(current,APP,profile(APP,1)));
        assertFalse(first.reserve(current,APP,profile(APP,1)));
        assertTrue(second.reserve(current,APP,profile(APP,2)));
        assertArrayEquals(PAIR,first.read());
        String disk=new String(Files.readAllBytes(file.toPath()),StandardCharsets.ISO_8859_1);
        assertFalse(disk.contains(APP) || disk.contains(TEAM) || disk.contains(profile(APP,2).digest));
        first.forget();
        assertNull(second.batch());
        assertFalse(second.disableBatch(current));
    }

    @Test public void failedWriteRestoresOnlyTheAffectedCheckpointAndOnlyForTheSameGrant() throws Exception {
        setupRecord();
        Cycle.disable(first);
        assertTrue(first.enableBatch(TEAM,SESSION));
        BatchState grant=first.batch();
        Profiles.Entry initial=profile(APP,1), proposed=profile(APP,2), later=profile(APP,3);
        String widget=APP+".widget";
        BatchState before=second.reserveForWrite(grant,initial,proposed);
        assertNotNull(before);
        assertNull(first.reserveForWrite(grant,initial,proposed));
        assertTrue(first.reserve(grant,widget,profile(widget,3)));
        assertFalse(second.notInstalled(before,APP,later));
        assertTrue(second.notInstalled(before,APP,proposed));
        assertFalse(second.notInstalled(before,APP,proposed));
        assertFalse(first.batch().tracked(APP));
        assertTrue(first.batch().pending(widget));
        assertNotNull(second.reserveForWrite(grant,initial,proposed));
        assertTrue(first.confirm(grant,APP,proposed));
        assertFalse(second.notInstalled(before,APP,proposed));
        assertNull(first.reserveForWrite(grant,initial,later));
        BatchState confirmed=second.reserveForWrite(grant,proposed,later);
        assertTrue(confirmed.matches(APP,proposed));
        assertTrue(first.notInstalled(confirmed,APP,later));
        assertTrue(second.batch().matches(APP,proposed));
        assertFalse(second.batch().pending(APP));
        assertNotNull(first.reserveForWrite(grant,proposed,later));
        assertTrue(second.disableBatch(grant));
        assertTrue(second.enableBatch(TEAM,SESSION));
        assertFalse(first.notInstalled(confirmed,APP,later));
        assertTrue(second.batch().pending(APP));
        assertTrue(second.batch().matches(APP,later));
    }

    @Test public void switchingModesCannotRepeatPendingNatroTest() throws Exception {
        setupRecord();
        first.saveCycle(CYCLE.replace("|V|","|P|"));
        Cycle.disable(first);
        assertTrue(second.enableBatch(TEAM,SESSION));
        BatchState batch=second.batch();
        assertFalse(first.reserve(batch,Profiles.TEST,profile(Profiles.TEST,3)));
        assertTrue(first.reserve(batch,APP,profile(APP,3)));
        assertTrue(Cycle.decode(first.cycle()).pending);
        assertTrue(second.disableBatch(batch));
        assertTrue(Cycle.decode(first.cycle()).pending);
    }

    @Test public void pendingTestInBatchAlsoBlocksLegacyWrites() throws Exception {
        first.save(PAIR);
        assertTrue(second.enableBatch(TEAM,SESSION));
        BatchState batch=second.batch();
        assertTrue(first.reserve(batch,Profiles.TEST,profile(Profiles.TEST,1)));
        assertTrue(first.disableBatch(batch));
        assertThrows(Exception.class,()->second.saveGrant(CYCLE,SESSION));
        assertThrows(Exception.class,()->second.saveCycle(CYCLE.replace("|V|","|P|")));
        assertTrue(second.batch().pending(Profiles.TEST));
    }

    @Test public void competingBatchReservationsUseTheLatestOnDiskHistory() throws Exception {
        first.save(PAIR);
        assertTrue(first.enableBatch(TEAM,SESSION));
        BatchState grant=second.batch();
        ExecutorService pool=Executors.newFixedThreadPool(2);
        try {
            CountDownLatch go=new CountDownLatch(1);
            Future<Boolean> a=pool.submit(()->{ go.await(); return first.reserve(grant,APP,profile(APP,2)); });
            Future<Boolean> b=pool.submit(()->{ go.await(); return second.reserve(grant,APP,profile(APP,3)); });
            go.countDown();
            boolean firstWon=a.get(10,TimeUnit.SECONDS);
            assertNotEquals(firstWon,b.get(10,TimeUnit.SECONDS).booleanValue());
            assertTrue(first.batch().matches(APP,profile(APP,firstWon?2:3)));
        } finally { pool.shutdownNow(); }
        assertTrue(first.reserve(grant,APP+".widget",profile(APP+".widget",4)));
        assertTrue(second.batch().pending(APP));
        assertTrue(second.batch().pending(APP+".widget"));
    }

    @Test public void failedBatchCommitBlocksReuseOnRestart() throws Exception {
        first.save(PAIR);
        assertTrue(first.enableBatch(TEAM,SESSION));
        BatchState grant=first.batch();
        failRead=reads+2;
        assertThrows(Exception.class,()->second.reserve(grant,APP,profile(APP,3)));
        assertTrue(new File(file.getParentFile(),"blocked").isFile());
        assertThrows(Exception.class,first::batch);
        assertThrows(Exception.class,()->first.batchSession(grant));
    }
}
