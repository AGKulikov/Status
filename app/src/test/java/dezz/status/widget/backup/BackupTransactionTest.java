/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.backup;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class BackupTransactionTest {
    @Rule public TemporaryFolder tmp = new TemporaryFolder();
    private final Map<String,File> roots = new LinkedHashMap<>();
    private final Map<String,Set<String>> policy = new LinkedHashMap<>();
    private File journal, live, prefs, usb;

    @Before public void createRoots() throws Exception {
        roots.put("de_files", live = tmp.newFolder("files"));
        roots.put("ce_prefs", prefs = tmp.newFolder("prefs"));
        roots.put("external_1", usb = tmp.newFolder("new-usb"));
        journal = tmp.newFolder("journal");
        policy.put("de_files", new HashSet<>(Arrays.asList("diagnostics", "incoming")));
    }

    private BackupTransaction transaction() {
        return new BackupTransaction(journal, roots, Collections.emptyMap(), null);
    }

    private static void put(File root, String path, String text) throws Exception {
        BackupFiles.atomicWrite(BackupFiles.child(root,path), text.getBytes(StandardCharsets.UTF_8));
    }

    private static String read(File root, String path) throws Exception {
        return new String(Files.readAllBytes(BackupFiles.child(root,path).toPath()), StandardCharsets.UTF_8);
    }

    @Test public void dailyRestoreAndUndoLeaveNewVolumeAndExcludedDirectoriesAlone() throws Exception {
        put(live,"future/новое поле.tmp","first");
        put(live,"diagnostics/log","initial log");
        put(live,"incoming/file","initial file");
        put(prefs,"new-feature.xml","first settings");
        File daily = tmp.newFolder("daily");
        roots.remove("external_1");
        transaction().forSnapshot(policy).snapshot(daily);
        assertEquals(new HashSet<>(Arrays.asList("de_files/future/новое поле.tmp","ce_prefs/new-feature.xml")),
                BackupFiles.inventory(daily).keySet());
        roots.put("external_1",usb);
        put(usb,"later","new volume");
        put(live,"future/новое поле.tmp","later");
        put(live,"diagnostics/log","later log");
        put(live,"incoming/file","later file");
        put(prefs,"new-feature.xml","later settings");
        JSONArray names = new JSONArray(Arrays.asList("de_files","ce_prefs","external_0"));
        transaction().forRestore(names,policy).apply(daily,new JSONObject());
        assertEquals("first",read(live,"future/новое поле.tmp"));
        assertEquals("first settings",read(prefs,"new-feature.xml"));
        assertEquals("new volume",read(usb,"later"));
        assertEquals("later log",read(live,"diagnostics/log"));
        assertEquals("later file",read(live,"incoming/file"));

        put(live,"diagnostics/after","latest log");
        put(live,"incoming/file","latest file");
        File undo = tmp.newFolder("undo");
        BackupTransaction scoped = transaction().forRollback();
        scoped.copyRollbackPoint(undo);
        scoped.apply(undo,new JSONObject());
        assertEquals("later",read(live,"future/новое поле.tmp"));
        assertEquals("later settings",read(prefs,"new-feature.xml"));
        assertEquals("latest log",read(live,"diagnostics/after"));
        assertEquals("latest file",read(live,"incoming/file"));
        assertEquals("new volume",read(usb,"later"));
    }

    @Test public void oldFullUndoPointCannotRestoreRevokedTrustOrEraseLaterServiceState() throws Exception {
        String trust = "natro_lan_trust_v1.xml", service = "natro_service_mode_self.xml";
        Set<String> protectedNames = new HashSet<>(Arrays.asList(trust, service));
        put(prefs,trust,"old-grant");
        put(prefs,trust+".bak","old-recovery-grant");
        put(prefs,"other.xml","before");
        File stage = tmp.newFolder("old-archive");
        put(stage,"ce_prefs/other.xml","after");
        transaction().apply(stage,new JSONObject()); // An old build saved both generations.
        String id = new JSONObject(read(journal,"last-rollback.json")).getString("id");
        put(journal,"last-rollback.json",new JSONObject().put("id",id).toString());
        put(prefs,service,"latest");
        put(prefs,service+".bak","latest-baseline");

        BackupTransaction guarded = transaction().preserveLocalRecords(protectedNames);
        File preview = tmp.newFolder("undo-preview");
        guarded.forRollback().copyRollbackPoint(preview);
        assertEquals(Collections.singleton("ce_prefs/other.xml"),BackupFiles.inventory(preview).keySet());
        guarded.rollback();
        assertEquals("before",read(prefs,"other.xml"));
        assertFalse(new File(prefs,trust).exists());
        assertFalse(new File(prefs,trust+".bak").exists());
        assertEquals("latest",read(prefs,service));
        assertEquals("latest-baseline",read(prefs,service+".bak"));
    }

    @Test public void recoveryOfInterruptedApplyPreservesNewLocalDecisions() throws Exception {
        String trust = "natro_lan_trust_v1.xml";
        Set<String> protectedNames = Collections.singleton(trust);
        put(prefs,trust,"existing");
        put(prefs,"settings.xml","old");
        File stage = tmp.newFolder("interrupted");
        put(stage,"ce_prefs/"+trust,"historical");
        put(stage,"ce_prefs/"+trust+".bak","historical-bak");
        put(stage,"ce_prefs/settings.xml","new");
        BackupTransaction broken = new BackupTransaction(journal,roots,Collections.emptyMap(),step -> {
            if (step == 3) throw new IOException("power loss");
        }).preserveLocalRecords(protectedNames);
        assertThrows(IOException.class,()->broken.apply(stage,new JSONObject()));
        assertEquals("existing",read(prefs,trust));
        assertFalse(new File(prefs,trust+".bak").exists());
        put(prefs,trust,"new-owner");
        transaction().preserveLocalRecords(protectedNames).recover();
        assertEquals("new-owner",read(prefs,trust));
        assertFalse(new File(prefs,trust+".bak").exists());
        assertEquals("old",read(prefs,"settings.xml"));
    }

    @Test public void liveCaptureUsesFlushedValuesAndReleasesBeforeComparingLargeAssets() throws Exception {
        put(live,"future/profile.json","profile");
        put(prefs,"old.xml","before flush");
        put(live,"spruthub_catalog_v1.json","previous");
        File stage = tmp.newFolder("capture");
        transaction().forSnapshot(policy).liveSnapshot(stage, () -> {
            assertEquals("profile",read(stage,"de_files/future/profile.json"));
            assertFalse(new File(stage,"ce_prefs/old.xml").exists());
            assertFalse(new File(stage,"de_files/spruthub_catalog_v1.json").exists());
            put(prefs,"old.xml","flushed");
            put(prefs,"new.xml","new");
            put(live,"spruthub_catalog_v1.json","flushed catalog");
            return () -> {
                assertEquals("flushed",read(stage,"ce_prefs/old.xml"));
                put(prefs,"old.xml","after resume");
                put(live,"spruthub_catalog_v1.json","new catalog");
                put(live,"diagnostics/log","new log");
            };
        });
        assertEquals("flushed",read(stage,"ce_prefs/old.xml"));
        assertEquals("new",read(stage,"ce_prefs/new.xml"));
        assertEquals("flushed catalog",read(stage,"de_files/spruthub_catalog_v1.json"));
        assertEquals("after resume",read(prefs,"old.xml"));
    }

    @Test public void concurrentFilesAndExpiredWriterFenceFailClosed() throws Exception {
        put(live,"asset","AAAA");
        File stage = tmp.newFolder("stage");
        BackupTransaction tx = transaction().forSnapshot(policy);
        assertThrows(IOException.class, () -> tx.liveSnapshot(stage, () -> () -> put(live,"asset","BBBB")));
        assertThrows(IOException.class, () -> tx.verifySnapshot(stage));
        assertThrows(IOException.class, () -> tx.liveSnapshot(tmp.newFolder("added"), () -> () -> put(live,"other","x")));
        assertThrows(IOException.class, () -> tx.liveSnapshot(tmp.newFolder("expired"), () -> () -> {
            throw new IOException("writer fence expired");
        }));
    }

    @Test public void invalidStageDoesNotDestroyLastGoodUndoOrTouchLiveData() throws Exception {
        put(live,"setting","previous");
        File restored = tmp.newFolder("valid");
        put(restored,"de_files/setting","restored");
        BackupTransaction tx = transaction().forRestore(
                new JSONArray(Arrays.asList("de_files","ce_prefs","external_0")), policy);
        tx.apply(restored,new JSONObject());
        String previous = read(journal,"last-rollback.json");
        File missing = new File(tmp.getRoot(),"missing");
        assertThrows(IOException.class, () -> tx.apply(missing,new JSONObject()));
        for (String path : Arrays.asList("de_files/diagnostics/log","external_0/file","external_1/file","de_files/setting/child")) {
            File invalid = tmp.newFolder();
            put(invalid,path,"unexpected");
            assertThrows(IOException.class, () -> tx.apply(invalid,new JSONObject()));
        }
        assertFalse(tx.hasUnfinishedRestore());
        assertEquals("restored",read(live,"setting"));
        assertEquals(previous,read(journal,"last-rollback.json"));
        transaction().rollback();
        assertEquals("previous",read(live,"setting"));
    }

    @Test public void lengthyNamesAndExistingWritingSuffixSurviveCopyAndRecovery() throws Exception {
        String longName = String.join("",Collections.nCopies(248,"x"));
        put(live,longName,"before");
        put(live,"profile.natro-writing","real file");
        put(live,"profile","old");
        assertEquals("real file",read(live,"profile.natro-writing"));
        put(live,"incoming/keep","stay");
        File stage = tmp.newFolder("replacement");
        put(stage,"de_files/"+longName,"after");
        BackupTransaction broken = new BackupTransaction(journal,roots,Collections.emptyMap(),step -> {
            if (step == 5) throw new IOException("interrupted");
        }).forSnapshot(policy);
        assertThrows(IOException.class, () -> broken.apply(stage,new JSONObject()));
        assertTrue(transaction().hasUnfinishedRestore());
        assertEquals("after",read(live,longName));
        put(live,"incoming/keep","newer");
        transaction().recover();
        assertEquals("before",read(live,longName));
        assertEquals("real file",read(live,"profile.natro-writing"));
        assertEquals("newer",read(live,"incoming/keep"));
        assertFalse(transaction().hasUnfinishedRestore());
    }

    @Test public void damagedUndoIsRejectedBeforeFirstReplacement() throws Exception {
        File stage = tmp.newFolder("replacement");
        put(live,"setting","initial");
        put(stage,"de_files/setting","restored");
        transaction().apply(stage,new JSONObject());
        String id = new JSONObject(read(journal,"last-rollback.json")).getString("id");
        put(journal,"rollback-"+id+"/de_files/setting","broken");
        assertThrows(IOException.class, () -> transaction().rollback());
        assertFalse(transaction().hasUnfinishedRestore());
        assertEquals("restored",read(live,"setting"));
    }

    @Test public void oldUndoPointHasNoAuthorityOverLaterUsbFiles() throws Exception {
        roots.remove("external_1");
        put(live,"setting","initial");
        File stage = tmp.newFolder("replacement");
        put(stage,"de_files/setting","restored");
        transaction().apply(stage,new JSONObject());
        String id = new JSONObject(read(journal,"last-rollback.json")).getString("id");
        put(journal,"last-rollback.json",new JSONObject().put("id",id).toString());
        roots.put("external_1",usb);
        put(usb,"later","keep");
        transaction().rollback();
        assertEquals("initial",read(live,"setting"));
        assertEquals("keep",read(usb,"later"));
    }

    @Test public void recycledRemovableIndexCannotRedirectRestoreOrUndo() throws Exception {
        put(usb,"a","original");
        JSONObject mounts=new JSONObject().put("removableRoots",transaction().removableRoots());
        File snapshot=tmp.newFolder("mounted");
        transaction().snapshot(snapshot);
        transaction().apply(snapshot,new JSONObject());
        File replacement=tmp.newFolder("replacement");
        roots.put("external_1",replacement);
        put(replacement,"a","current");
        assertThrows(IOException.class,()->transaction().verifyVolumes(mounts));
        assertThrows(IOException.class,()->transaction().forRollback());
        assertEquals("current",read(replacement,"a"));
    }
}
