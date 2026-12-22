/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.backup;
import android.app.Application;
import dezz.status.widget.PortableBackupDefaults;
import java.io.*;
import java.util.*;
import org.json.JSONObject;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class)
public class BackupDefaultsMigrationTest {
    @Test public void restores393AndOlderDefaultsOn394WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021427);
    }

    @Test public void restores407AndOlderDefaultsOn408WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021441);
    }

    @Test public void restores406AndOlderDefaultsOn407WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021440);
    }

    @Test public void restores405AndOlderDefaultsOn406WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021439);
    }

    @Test public void restores404AndOlderDefaultsOn405WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021438);
    }

    @Test public void restores403AndOlderDefaultsOn404WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021437);
    }

    @Test public void restores402AndOlderDefaultsOn403WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021436);
    }

    @Test public void restores401AndOlderDefaultsOn402WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021435);
    }

    @Test public void restores400AndOlderDefaultsOn401WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021434);
    }

    @Test public void restores399AndOlderDefaultsOn400WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021433);
    }

    @Test public void restores398AndOlderDefaultsOn399WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021432);
    }

    @Test public void restores397AndOlderDefaultsOn398WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021431);
    }

    @Test public void restores396AndOlderDefaultsOn397WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021430);
    }

    @Test public void restores395AndOlderDefaultsOn396WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021429);
    }

    @Test public void restores394AndOlderDefaultsOn395WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021428);
    }

    @Test public void restores392AndOlderDefaultsOn393WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021426);
    }

    @Test public void restores391AndOlderDefaultsOn392WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021425);
    }

    @Test public void restores390AndOlderDefaultsOn391WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021424);
    }

    @Test public void restores389AndOlderDefaultsOn390WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021423);
    }

    @Test public void restores388AndOlderDefaultsOn389WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021422);
    }

    @Test public void restores387AndOlderDefaultsOn388WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021421);
    }

    @Test public void restores386AndOlderDefaultsOn387WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021420);
    }

    @Test public void restores385AndOlderDefaultsOn386WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021419);
    }

    @Test public void restores384AndOlderDefaultsOn385WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021418);
    }

    @Test public void restores383AndOlderDefaultsOn384WithoutMutatingRejectedSnapshots() throws Exception {
        verifyRestoreAndRejection(208021417);
    }

    private void verifyRestoreAndRejection(int target) throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("missing-old-default", 7);
        defaults.put("explicit-user-choice", false);
        for (int source = 208021335; source < target; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), target + "-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("explicit-user-choice", true);
            expected.put("unknown-key", "preserved");
            expected.put("unknown-long", Long.MAX_VALUE);
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, target);
            expected.put("missing-old-default", 7);
            assertEquals("source " + source, expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", target)
                .put("defaultsSchema", target).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), target + "-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, target);
        assertFalse("same version must not create an absent XML", sameMain.exists());
        File invalidSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), target + "-rejected");
        File invalidMain = BackupFiles.child(invalidSnapshot, "de_prefs/example_preferences.xml");
        Map<String,Object> unchanged = Collections.singletonMap("keep", Long.MAX_VALUE);
        BackupPreferencesXml.write(invalidMain, unchanged);
        byte[] before = java.nio.file.Files.readAllBytes(invalidMain.toPath());
        for (int source : new int[]{208021334, target + 1}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", metadata, target); fail(); }
            catch (IOException expected) { }
            assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
        }
        JSONObject mismatch = new JSONObject().put("sourceVersionCode", 208021400)
                .put("defaultsSchema", 208021399).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", mismatch, target); fail(); }
        catch (IOException expected) { }
        assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
    }

    @Test public void restores382AndOlderDefaultsOn383WithoutMutatingRejectedSnapshots() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("missing-old-default", 7);
        defaults.put("explicit-user-choice", false);
        for (int source = 208021335; source <= 208021415; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "383-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("explicit-user-choice", true);
            expected.put("unknown-key", "preserved");
            expected.put("unknown-long", Long.MAX_VALUE);
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021416);
            expected.put("missing-old-default", 7);
            assertEquals("source " + source, expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", 208021416)
                .put("defaultsSchema", 208021416).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "383-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, 208021416);
        assertFalse("same version must not create an absent XML", sameMain.exists());
        File invalidSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "383-rejected");
        File invalidMain = BackupFiles.child(invalidSnapshot, "de_prefs/example_preferences.xml");
        Map<String,Object> unchanged = Collections.singletonMap("keep", Long.MAX_VALUE);
        BackupPreferencesXml.write(invalidMain, unchanged);
        byte[] before = java.nio.file.Files.readAllBytes(invalidMain.toPath());
        for (int source : new int[]{208021334, 208021417}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", metadata, 208021416); fail(); }
            catch (IOException expected) { }
            assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
        }
        JSONObject mismatch = new JSONObject().put("sourceVersionCode", 208021400)
                .put("defaultsSchema", 208021399).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", mismatch, 208021416); fail(); }
        catch (IOException expected) { }
        assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
    }

    @Test public void restores381AndOlderDefaultsOn382WithoutMutatingRejectedSnapshots() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("missing-old-default", 7);
        defaults.put("explicit-user-choice", false);
        for (int source = 208021335; source <= 208021414; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "382-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("explicit-user-choice", true);
            expected.put("unknown-key", "preserved");
            expected.put("unknown-long", Long.MAX_VALUE);
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021415);
            expected.put("missing-old-default", 7);
            assertEquals("source " + source, expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", 208021415)
                .put("defaultsSchema", 208021415).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "382-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, 208021415);
        assertFalse("same version must not create an absent XML", sameMain.exists());
        File invalidSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "382-rejected");
        File invalidMain = BackupFiles.child(invalidSnapshot, "de_prefs/example_preferences.xml");
        Map<String,Object> unchanged = Collections.singletonMap("keep", Long.MAX_VALUE);
        BackupPreferencesXml.write(invalidMain, unchanged);
        byte[] before = java.nio.file.Files.readAllBytes(invalidMain.toPath());
        for (int source : new int[]{208021334, 208021416}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", metadata, 208021415); fail(); }
            catch (IOException expected) { }
            assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
        }
        JSONObject mismatch = new JSONObject().put("sourceVersionCode", 208021400)
                .put("defaultsSchema", 208021399).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", mismatch, 208021415); fail(); }
        catch (IOException expected) { }
        assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
    }

    @Test public void restores380AndOlderDefaultsOn381WithoutMutatingRejectedSnapshots() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("missing-old-default", 7);
        defaults.put("explicit-user-choice", false);
        for (int source = 208021335; source <= 208021413; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "381-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("explicit-user-choice", true);
            expected.put("unknown-key", "preserved");
            expected.put("unknown-long", Long.MAX_VALUE);
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021414);
            expected.put("missing-old-default", 7);
            assertEquals("source " + source, expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", 208021414)
                .put("defaultsSchema", 208021414).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "381-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, 208021414);
        assertFalse("same version must not create an absent XML", sameMain.exists());
        File invalidSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "381-rejected");
        File invalidMain = BackupFiles.child(invalidSnapshot, "de_prefs/example_preferences.xml");
        Map<String,Object> unchanged = Collections.singletonMap("keep", Long.MAX_VALUE);
        BackupPreferencesXml.write(invalidMain, unchanged);
        byte[] before = java.nio.file.Files.readAllBytes(invalidMain.toPath());
        for (int source : new int[]{208021334, 208021415}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", metadata, 208021414); fail(); }
            catch (IOException expected) { }
            assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
        }
        JSONObject mismatch = new JSONObject().put("sourceVersionCode", 208021400)
                .put("defaultsSchema", 208021399).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", mismatch, 208021414); fail(); }
        catch (IOException expected) { }
        assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
    }

    @Test public void restores379AndOlderDefaultsOn380WithoutMutatingRejectedSnapshots() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("missing-old-default", 7);
        defaults.put("explicit-user-choice", false);
        for (int source = 208021335; source <= 208021412; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "380-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("explicit-user-choice", true);
            expected.put("unknown-key", "preserved");
            expected.put("unknown-long", Long.MAX_VALUE);
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021413);
            expected.put("missing-old-default", 7);
            assertEquals("source " + source, expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", 208021413)
                .put("defaultsSchema", 208021413).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "380-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, 208021413);
        assertFalse("same version must not create an absent XML", sameMain.exists());
        File invalidSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "380-rejected");
        File invalidMain = BackupFiles.child(invalidSnapshot, "de_prefs/example_preferences.xml");
        Map<String,Object> unchanged = Collections.singletonMap("keep", Long.MAX_VALUE);
        BackupPreferencesXml.write(invalidMain, unchanged);
        byte[] before = java.nio.file.Files.readAllBytes(invalidMain.toPath());
        for (int source : new int[]{208021334, 208021414}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", metadata, 208021413); fail(); }
            catch (IOException expected) { }
            assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
        }
        JSONObject mismatch = new JSONObject().put("sourceVersionCode", 208021400)
                .put("defaultsSchema", 208021399).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", mismatch, 208021413); fail(); }
        catch (IOException expected) { }
        assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
    }

    @Test public void restores378AndOlderDefaultsOn379WithoutMutatingRejectedSnapshots() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("missing-old-default", 7);
        defaults.put("explicit-user-choice", false);
        for (int source = 208021335; source <= 208021411; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "379-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("explicit-user-choice", true);
            expected.put("unknown-key", "preserved");
            expected.put("unknown-long", Long.MAX_VALUE);
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021412);
            expected.put("missing-old-default", 7);
            assertEquals("source " + source, expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", 208021412)
                .put("defaultsSchema", 208021412).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "379-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, 208021412);
        assertFalse("same version must not create an absent XML", sameMain.exists());
        File invalidSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "379-rejected");
        File invalidMain = BackupFiles.child(invalidSnapshot, "de_prefs/example_preferences.xml");
        Map<String,Object> unchanged = Collections.singletonMap("keep", Long.MAX_VALUE);
        BackupPreferencesXml.write(invalidMain, unchanged);
        byte[] before = java.nio.file.Files.readAllBytes(invalidMain.toPath());
        for (int source : new int[]{208021334, 208021413}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", metadata, 208021412); fail(); }
            catch (IOException expected) { }
            assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
        }
        JSONObject mismatch = new JSONObject().put("sourceVersionCode", 208021400)
                .put("defaultsSchema", 208021399).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", mismatch, 208021412); fail(); }
        catch (IOException expected) { }
        assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
    }

    @Test public void restores377AndOlderDefaultsOn378WithoutMutatingRejectedSnapshots() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("missing-old-default", 7);
        defaults.put("explicit-user-choice", false);
        for (int source = 208021335; source <= 208021410; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "378-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("explicit-user-choice", true);
            expected.put("unknown-key", "preserved");
            expected.put("unknown-long", Long.MAX_VALUE);
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021411);
            expected.put("missing-old-default", 7);
            assertEquals("source " + source, expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", 208021411)
                .put("defaultsSchema", 208021411).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "378-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, 208021411);
        assertFalse("same version must not create an absent XML", sameMain.exists());
        File invalidSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "378-rejected");
        File invalidMain = BackupFiles.child(invalidSnapshot, "de_prefs/example_preferences.xml");
        Map<String,Object> unchanged = Collections.singletonMap("keep", Long.MAX_VALUE);
        BackupPreferencesXml.write(invalidMain, unchanged);
        byte[] before = java.nio.file.Files.readAllBytes(invalidMain.toPath());
        for (int source : new int[]{208021334, 208021412}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", metadata, 208021411); fail(); }
            catch (IOException expected) { }
            assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
        }
        JSONObject mismatch = new JSONObject().put("sourceVersionCode", 208021400)
                .put("defaultsSchema", 208021399).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", mismatch, 208021411); fail(); }
        catch (IOException expected) { }
        assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
    }

    @Test public void restores376AndOlderDefaultsOn377WithoutMutatingRejectedSnapshots() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("missing-old-default", 7);
        defaults.put("explicit-user-choice", false);
        for (int source = 208021335; source <= 208021409; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "377-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("explicit-user-choice", true);
            expected.put("unknown-key", "preserved");
            expected.put("unknown-long", Long.MAX_VALUE);
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021410);
            expected.put("missing-old-default", 7);
            assertEquals("source " + source, expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", 208021410)
                .put("defaultsSchema", 208021410).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "377-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, 208021410);
        assertFalse("same version must not create an absent XML", sameMain.exists());
        File invalidSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "377-rejected");
        File invalidMain = BackupFiles.child(invalidSnapshot, "de_prefs/example_preferences.xml");
        Map<String,Object> unchanged = Collections.singletonMap("keep", Long.MAX_VALUE);
        BackupPreferencesXml.write(invalidMain, unchanged);
        byte[] before = java.nio.file.Files.readAllBytes(invalidMain.toPath());
        for (int source : new int[]{208021334, 208021411}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", metadata, 208021410); fail(); }
            catch (IOException expected) { }
            assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
        }
        JSONObject mismatch = new JSONObject().put("sourceVersionCode", 208021400)
                .put("defaultsSchema", 208021399).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", mismatch, 208021410); fail(); }
        catch (IOException expected) { }
        assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
    }

    @Test public void restores375AndOlderDefaultsOn376WithoutMutatingRejectedSnapshots() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("missing-old-default", 7);
        defaults.put("explicit-user-choice", false);
        for (int source = 208021335; source <= 208021408; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "376-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("explicit-user-choice", true);
            expected.put("unknown-key", "preserved");
            expected.put("unknown-long", Long.MAX_VALUE);
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021409);
            expected.put("missing-old-default", 7);
            assertEquals("source " + source, expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", 208021409)
                .put("defaultsSchema", 208021409).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "376-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, 208021409);
        assertFalse("same version must not create an absent XML", sameMain.exists());
        File invalidSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "376-rejected");
        File invalidMain = BackupFiles.child(invalidSnapshot, "de_prefs/example_preferences.xml");
        Map<String,Object> unchanged = Collections.singletonMap("keep", Long.MAX_VALUE);
        BackupPreferencesXml.write(invalidMain, unchanged);
        byte[] before = java.nio.file.Files.readAllBytes(invalidMain.toPath());
        for (int source : new int[]{208021334, 208021410}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", metadata, 208021409); fail(); }
            catch (IOException expected) { }
            assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
        }
        JSONObject mismatch = new JSONObject().put("sourceVersionCode", 208021400)
                .put("defaultsSchema", 208021399).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", mismatch, 208021409); fail(); }
        catch (IOException expected) { }
        assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
    }

    @Test public void restores374AndOlderDefaultsOn375WithoutMutatingRejectedSnapshots() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("missing-old-default", 7);
        defaults.put("explicit-user-choice", false);
        for (int source = 208021335; source <= 208021407; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "375-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("explicit-user-choice", true);
            expected.put("unknown-key", "preserved");
            expected.put("unknown-long", Long.MAX_VALUE);
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021408);
            expected.put("missing-old-default", 7);
            assertEquals("source " + source, expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", 208021408)
                .put("defaultsSchema", 208021408).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "375-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, 208021408);
        assertFalse("same version must not create an absent XML", sameMain.exists());
        File invalidSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "375-rejected");
        File invalidMain = BackupFiles.child(invalidSnapshot, "de_prefs/example_preferences.xml");
        Map<String,Object> unchanged = Collections.singletonMap("keep", Long.MAX_VALUE);
        BackupPreferencesXml.write(invalidMain, unchanged);
        byte[] before = java.nio.file.Files.readAllBytes(invalidMain.toPath());
        for (int source : new int[]{208021334, 208021409}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", metadata, 208021408); fail(); }
            catch (IOException expected) { }
            assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
        }
        JSONObject mismatch = new JSONObject().put("sourceVersionCode", 208021400)
                .put("defaultsSchema", 208021399).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", mismatch, 208021408); fail(); }
        catch (IOException expected) { }
        assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
    }

    @Test public void restores373AndOlderDefaultsOn374WithoutMutatingRejectedSnapshots() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("missing-old-default", 7);
        defaults.put("explicit-user-choice", false);
        for (int source = 208021335; source <= 208021406; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "374-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("explicit-user-choice", true);
            expected.put("unknown-key", "preserved");
            expected.put("unknown-long", Long.MAX_VALUE);
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021407);
            expected.put("missing-old-default", 7);
            assertEquals("source " + source, expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", 208021407)
                .put("defaultsSchema", 208021407).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "374-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, 208021407);
        assertFalse("same version must not create an absent XML", sameMain.exists());
        File invalidSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "374-rejected");
        File invalidMain = BackupFiles.child(invalidSnapshot, "de_prefs/example_preferences.xml");
        Map<String,Object> unchanged = Collections.singletonMap("keep", Long.MAX_VALUE);
        BackupPreferencesXml.write(invalidMain, unchanged);
        byte[] before = java.nio.file.Files.readAllBytes(invalidMain.toPath());
        for (int source : new int[]{208021334, 208021408}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", metadata, 208021407); fail(); }
            catch (IOException expected) { }
            assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
        }
        JSONObject mismatch = new JSONObject().put("sourceVersionCode", 208021400)
                .put("defaultsSchema", 208021399).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", mismatch, 208021407); fail(); }
        catch (IOException expected) { }
        assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
    }

    @Test public void restores372AndOlderDefaultsOn373WithoutMutatingRejectedSnapshots() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("missing-old-default", 7);
        defaults.put("explicit-user-choice", false);
        for (int source = 208021335; source <= 208021405; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "373-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("explicit-user-choice", true);
            expected.put("unknown-key", "preserved");
            expected.put("unknown-long", Long.MAX_VALUE);
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021406);
            expected.put("missing-old-default", 7);
            assertEquals("source " + source, expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", 208021406)
                .put("defaultsSchema", 208021406).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "373-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, 208021406);
        assertFalse("same version must not create an absent XML", sameMain.exists());
        File invalidSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "373-rejected");
        File invalidMain = BackupFiles.child(invalidSnapshot, "de_prefs/example_preferences.xml");
        Map<String,Object> unchanged = Collections.singletonMap("keep", Long.MAX_VALUE);
        BackupPreferencesXml.write(invalidMain, unchanged);
        byte[] before = java.nio.file.Files.readAllBytes(invalidMain.toPath());
        for (int source : new int[]{208021334, 208021407}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", metadata, 208021406); fail(); }
            catch (IOException expected) { }
            assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
        }
        JSONObject mismatch = new JSONObject().put("sourceVersionCode", 208021400)
                .put("defaultsSchema", 208021399).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", mismatch, 208021406); fail(); }
        catch (IOException expected) { }
        assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
    }

    @Test public void restores371AndOlderDefaultsOn372WithoutMutatingRejectedSnapshots() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("missing-old-default", 7);
        defaults.put("explicit-user-choice", false);
        for (int source = 208021335; source <= 208021404; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "372-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("explicit-user-choice", true);
            expected.put("unknown-key", "preserved");
            expected.put("unknown-long", Long.MAX_VALUE);
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021405);
            expected.put("missing-old-default", 7);
            assertEquals("source " + source, expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", 208021405)
                .put("defaultsSchema", 208021405).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "372-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, 208021405);
        assertFalse("same version must not create an absent XML", sameMain.exists());
        File invalidSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "372-rejected");
        File invalidMain = BackupFiles.child(invalidSnapshot, "de_prefs/example_preferences.xml");
        Map<String,Object> unchanged = Collections.singletonMap("keep", Long.MAX_VALUE);
        BackupPreferencesXml.write(invalidMain, unchanged);
        byte[] before = java.nio.file.Files.readAllBytes(invalidMain.toPath());
        for (int source : new int[]{208021334, 208021406}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", metadata, 208021405); fail(); }
            catch (IOException expected) { }
            assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
        }
        JSONObject mismatch = new JSONObject().put("sourceVersionCode", 208021400)
                .put("defaultsSchema", 208021399).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", mismatch, 208021405); fail(); }
        catch (IOException expected) { }
        assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
    }

    @Test public void restores370AndOlderDefaultsOn371WithoutMutatingRejectedSnapshots() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("missing-old-default", 7);
        defaults.put("explicit-user-choice", false);
        for (int source = 208021335; source <= 208021403; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "371-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("explicit-user-choice", true);
            expected.put("unknown-key", "preserved");
            expected.put("unknown-long", Long.MAX_VALUE);
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021404);
            expected.put("missing-old-default", 7);
            assertEquals("source " + source, expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", 208021404)
                .put("defaultsSchema", 208021404).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "371-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, 208021404);
        assertFalse("same version must not create an absent XML", sameMain.exists());
        File invalidSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "371-rejected");
        File invalidMain = BackupFiles.child(invalidSnapshot, "de_prefs/example_preferences.xml");
        Map<String,Object> unchanged = Collections.singletonMap("keep", Long.MAX_VALUE);
        BackupPreferencesXml.write(invalidMain, unchanged);
        byte[] before = java.nio.file.Files.readAllBytes(invalidMain.toPath());
        for (int source : new int[]{208021334, 208021405}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", metadata, 208021404); fail(); }
            catch (IOException expected) { }
            assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
        }
        JSONObject mismatch = new JSONObject().put("sourceVersionCode", 208021400)
                .put("defaultsSchema", 208021399).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", mismatch, 208021404); fail(); }
        catch (IOException expected) { }
        assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
    }

    @Test public void restores369AndOlderDefaultsOn370WithoutMutatingRejectedSnapshots() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("missing-old-default", 7);
        defaults.put("explicit-user-choice", false);
        for (int source = 208021335; source <= 208021402; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "370-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("explicit-user-choice", true);
            expected.put("unknown-key", "preserved");
            expected.put("unknown-long", Long.MAX_VALUE);
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021403);
            expected.put("missing-old-default", 7);
            assertEquals("source " + source, expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", 208021403)
                .put("defaultsSchema", 208021403).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "370-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, 208021403);
        assertFalse("same version must not create an absent XML", sameMain.exists());
        File invalidSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "370-rejected");
        File invalidMain = BackupFiles.child(invalidSnapshot, "de_prefs/example_preferences.xml");
        Map<String,Object> unchanged = Collections.singletonMap("keep", Long.MAX_VALUE);
        BackupPreferencesXml.write(invalidMain, unchanged);
        byte[] before = java.nio.file.Files.readAllBytes(invalidMain.toPath());
        for (int source : new int[]{208021334, 208021404}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", metadata, 208021403); fail(); }
            catch (IOException expected) { }
            assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
        }
        JSONObject mismatch = new JSONObject().put("sourceVersionCode", 208021400)
                .put("defaultsSchema", 208021399).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", mismatch, 208021403); fail(); }
        catch (IOException expected) { }
        assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
    }

    @Test public void restores368AndOlderDefaultsOn369WithoutMutatingRejectedSnapshots() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("missing-old-default", 7);
        defaults.put("explicit-user-choice", false);
        for (int source = 208021335; source <= 208021401; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "369-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("explicit-user-choice", true);
            expected.put("unknown-key", "preserved");
            expected.put("unknown-long", Long.MAX_VALUE);
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021402);
            expected.put("missing-old-default", 7);
            assertEquals("source " + source, expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", 208021402)
                .put("defaultsSchema", 208021402).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "369-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, 208021402);
        assertFalse("same version must not create an absent XML", sameMain.exists());
        File invalidSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "369-rejected");
        File invalidMain = BackupFiles.child(invalidSnapshot, "de_prefs/example_preferences.xml");
        Map<String,Object> unchanged = Collections.singletonMap("keep", Long.MAX_VALUE);
        BackupPreferencesXml.write(invalidMain, unchanged);
        byte[] before = java.nio.file.Files.readAllBytes(invalidMain.toPath());
        for (int source : new int[]{208021334, 208021403}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", metadata, 208021402); fail(); }
            catch (IOException expected) { }
            assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
        }
        JSONObject mismatch = new JSONObject().put("sourceVersionCode", 208021400)
                .put("defaultsSchema", 208021399).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", mismatch, 208021402); fail(); }
        catch (IOException expected) { }
        assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
    }

    @Test public void restores367AndOlderDefaultsOn368WithoutMutatingRejectedSnapshots() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("missing-old-default", 7);
        defaults.put("explicit-user-choice", false);
        for (int source = 208021335; source <= 208021400; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "368-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("explicit-user-choice", true);
            expected.put("unknown-key", "preserved");
            expected.put("unknown-long", Long.MAX_VALUE);
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021401);
            expected.put("missing-old-default", 7);
            assertEquals("source " + source, expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", 208021401)
                .put("defaultsSchema", 208021401).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "368-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, 208021401);
        assertFalse("same version must not create an absent XML", sameMain.exists());
        File invalidSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "368-rejected");
        File invalidMain = BackupFiles.child(invalidSnapshot, "de_prefs/example_preferences.xml");
        Map<String,Object> unchanged = Collections.singletonMap("keep", Long.MAX_VALUE);
        BackupPreferencesXml.write(invalidMain, unchanged);
        byte[] before = java.nio.file.Files.readAllBytes(invalidMain.toPath());
        for (int source : new int[]{208021334, 208021402}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", metadata, 208021401); fail(); }
            catch (IOException expected) { }
            assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
        }
        JSONObject mismatch = new JSONObject().put("sourceVersionCode", 208021400)
                .put("defaultsSchema", 208021399).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", mismatch, 208021401); fail(); }
        catch (IOException expected) { }
        assertArrayEquals(before, java.nio.file.Files.readAllBytes(invalidMain.toPath()));
    }

    @Test public void restoresSupportedBackupsIncluding366On367WithoutChangingUserValues() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("old-default", 7);
        defaults.put("user-choice", false);
        for (int source = 208021335; source <= 208021399; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "367-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("user-choice", true);
            expected.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021400);
            expected.put("old-default", 7);
            assertEquals(expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", 208021400)
                .put("defaultsSchema", 208021400).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "367-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, 208021400);
        assertFalse("same version must not materialize absent XML", sameMain.exists());
        File invalidSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "367-invalid");
        File invalidMain = BackupFiles.child(invalidSnapshot, "de_prefs/example_preferences.xml");
        Map<String,Object> unchanged = Collections.singletonMap("keep", Long.MAX_VALUE);
        BackupPreferencesXml.write(invalidMain, unchanged);
        for (int invalid : new int[]{208021334, 208021401}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid)
                    .put("defaultsSchema", invalid).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.materialize(invalidSnapshot, "example", metadata, 208021400); fail(); }
            catch (IOException expected) { }
            assertEquals(unchanged, BackupPreferencesXml.read(invalidMain));
        }
    }

    @Test public void restoresSupportedBackupsIncluding365On366() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("old-default", 7);
        defaults.put("user-choice", false);
        for (int source = 208021335; source <= 208021398; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "366-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("user-choice", true);
            expected.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021399);
            expected.put("old-default", 7);
            assertEquals(expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", 208021399)
                .put("defaultsSchema", 208021399).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "366-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, 208021399);
        assertFalse("same version must not materialize absent XML", sameMain.exists());
        for (int invalid : new int[]{208021334, 208021400}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid)
                    .put("defaultsSchema", invalid).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.validate(metadata, 208021399); fail(); } catch (IOException expected) {}
        }
    }

    @Test public void restoresSupportedBackupsIncluding364On365() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("old-default", 7);
        defaults.put("user-choice", false);
        for (int source = 208021335; source <= 208021397; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "365-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("user-choice", true);
            expected.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021398);
            expected.put("old-default", 7);
            assertEquals(expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", 208021398)
                .put("defaultsSchema", 208021398).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "365-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, 208021398);
        assertFalse("same version must not materialize absent XML", sameMain.exists());
        for (int invalid : new int[]{208021334, 208021399}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid)
                    .put("defaultsSchema", invalid).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.validate(metadata, 208021398); fail(); } catch (IOException expected) {}
        }
    }

    @Test public void restoresSupportedBackupsIncluding363On364() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("old-default", 7);
        defaults.put("user-choice", false);
        for (int source = 208021335; source <= 208021396; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "364-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("user-choice", true);
            expected.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021397);
            expected.put("old-default", 7);
            assertEquals(expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", 208021397)
                .put("defaultsSchema", 208021397).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "364-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, 208021397);
        assertFalse("same version must not materialize absent XML", sameMain.exists());
        for (int invalid : new int[]{208021334, 208021398}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid)
                    .put("defaultsSchema", invalid).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.validate(metadata, 208021397); fail(); } catch (IOException expected) {}
        }
    }

    @Test public void restoresSupportedBackupsIncluding362On363() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("old-default", 7);
        defaults.put("user-choice", false);
        for (int source = 208021335; source <= 208021395; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "363-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("user-choice", true);
            expected.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021396);
            expected.put("old-default", 7);
            assertEquals(expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", 208021396)
                .put("defaultsSchema", 208021396).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "363-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, 208021396);
        assertFalse("same version must not materialize absent XML", sameMain.exists());
        for (int invalid : new int[]{208021334, 208021397}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid)
                    .put("defaultsSchema", invalid).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.validate(metadata, 208021396); fail(); } catch (IOException expected) {}
        }
    }

    @Test public void restoresSupportedBackupsIncluding361On362() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("old-default", 7);
        defaults.put("user-choice", false);
        for (int source = 208021335; source <= 208021394; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "362-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("user-choice", true);
            expected.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021395);
            expected.put("old-default", 7);
            assertEquals(expected, BackupPreferencesXml.read(main));
        }
        JSONObject sameMetadata = new JSONObject().put("sourceVersionCode", 208021395)
                .put("defaultsSchema", 208021395).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
        File sameSnapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "362-same");
        File sameMain = BackupFiles.child(sameSnapshot, "de_prefs/example_preferences.xml");
        BackupDefaultsMigration.materialize(sameSnapshot, "example", sameMetadata, 208021395);
        assertFalse("same version must not materialize absent XML", sameMain.exists());
        for (int invalid : new int[]{208021334, 208021396}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid)
                    .put("defaultsSchema", invalid).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.validate(metadata, 208021395); fail(); } catch (IOException expected) {}
        }
    }

    @Test public void restoresSupportedBackupsIncluding360On361() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("old-default", 7);
        defaults.put("user-choice", false);
        for (int source = 208021335; source <= 208021393; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "361-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("user-choice", true);
            expected.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021394);
            expected.put("old-default", 7);
            assertEquals(expected, BackupPreferencesXml.read(main));
        }
        for (int invalid : new int[]{208021334, 208021395}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid)
                    .put("defaultsSchema", invalid).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.validate(metadata, 208021394); fail(); } catch (IOException expected) {}
        }
    }

    @Test public void restoresSupportedBackupsIncluding359On360() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("old-default", 7);
        defaults.put("user-choice", false);
        for (int source = 208021335; source <= 208021392; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "360-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("user-choice", true);
            expected.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021393);
            expected.put("old-default", 7);
            assertEquals(expected, BackupPreferencesXml.read(main));
        }
        for (int invalid : new int[]{208021334, 208021394}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid)
                    .put("defaultsSchema", invalid).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.validate(metadata, 208021393); fail(); } catch (IOException expected) {}
        }
    }

    @Test public void restoresSupportedBackupsIncluding357On358() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("old-default", 7);
        defaults.put("user-choice", false);
        for (int source = 208021335; source <= 208021390; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "358-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("user-choice", true);
            expected.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021391);
            expected.put("old-default", 7);
            assertEquals(expected, BackupPreferencesXml.read(main));
        }
        for (int invalid : new int[]{208021334, 208021392}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid)
                    .put("defaultsSchema", invalid).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.validate(metadata, 208021391); fail(); } catch (IOException expected) {}
        }
    }

    @Test public void restoresSupportedBackupsIncluding356On356() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("old-default", 7);
        defaults.put("user-choice", false);
        for (int source = 208021335; source <= 208021388; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "356-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("user-choice", true);
            expected.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021389);
            expected.put("old-default", 7);
            assertEquals(expected, BackupPreferencesXml.read(main));
        }
        for (int invalid : new int[]{208021334, 208021390}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid)
                    .put("defaultsSchema", invalid).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.validate(metadata, 208021389); fail(); } catch (IOException expected) {}
        }
    }

    @Test public void fresh358SnapshotLeavesUnconfiguredPreferencesAbsent() throws Exception {
        File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "358-fresh");
        File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
        assertFalse(main.exists());
        JSONObject metadata = new JSONObject().put("sourceVersionCode", 208021391)
                .put("defaultsSchema", 208021391)
                .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.singletonMap("example-default", true)));
        BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021391);
        assertFalse(main.exists());
    }

    @Test public void fresh357SnapshotLeavesUnconfiguredPreferencesAbsent() throws Exception {
        File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "357-fresh");
        File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
        assertFalse(main.exists());
        JSONObject metadata = new JSONObject().put("sourceVersionCode", 208021390)
                .put("defaultsSchema", 208021390)
                .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.singletonMap("example-default", true)));
        BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021390);
        assertFalse(main.exists());
    }

    @Test public void fresh356SnapshotLeavesUnconfiguredPreferencesAbsent() throws Exception {
        File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "356-fresh");
        File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
        assertFalse(main.exists());
        JSONObject metadata = new JSONObject().put("sourceVersionCode", 208021389)
                .put("defaultsSchema", 208021389)
                .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.singletonMap("example-default", true)));
        BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021389);
        assertFalse(main.exists());
    }

    @Test public void restoresSupportedBackupsIncluding355On355() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("old-default", 7);
        defaults.put("user-choice", false);
        for (int source = 208021335; source <= 208021387; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "355-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("user-choice", true);
            expected.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021388);
            expected.put("old-default", 7);
            assertEquals(expected, BackupPreferencesXml.read(main));
        }
        for (int invalid : new int[]{208021334, 208021389}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid)
                    .put("defaultsSchema", invalid).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.validate(metadata, 208021388); fail(); } catch (IOException expected) {}
        }
    }

    @Test public void fresh355SnapshotLeavesUnconfiguredPreferencesAbsent() throws Exception {
        File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "355-fresh");
        File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
        assertFalse(main.exists());
        JSONObject metadata = new JSONObject().put("sourceVersionCode", 208021388)
                .put("defaultsSchema", 208021388)
                .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.singletonMap("example-default", true)));
        BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021388);
        assertFalse(main.exists());
    }

    @Test public void restoresSupportedBackupsIncluding353On354() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("old-default", 7);
        defaults.put("user-choice", false);
        for (int source = 208021335; source <= 208021386; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "354-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("user-choice", true);
            expected.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021387);
            expected.put("old-default", 7);
            assertEquals(expected, BackupPreferencesXml.read(main));
        }
        for (int invalid : new int[]{208021334, 208021388}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid)
                    .put("defaultsSchema", invalid).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.validate(metadata, 208021387); fail(); } catch (IOException expected) {}
        }
    }

    @Test public void fresh354SnapshotLeavesUnconfiguredPreferencesAbsent() throws Exception {
        File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "354-fresh");
        File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
        assertFalse(main.exists());
        JSONObject metadata = new JSONObject().put("sourceVersionCode", 208021387)
                .put("defaultsSchema", 208021387)
                .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.singletonMap("example-default", true)));
        BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021387);
        assertFalse(main.exists());
    }

    @Test public void restoresSupportedBackupsIncluding352On353() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("old-default", 7);
        defaults.put("user-choice", false);
        for (int source = 208021335; source <= 208021385; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "353-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("user-choice", true);
            expected.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021386);
            expected.put("old-default", 7);
            assertEquals(expected, BackupPreferencesXml.read(main));
        }
        for (int invalid : new int[]{208021334, 208021387}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid)
                    .put("defaultsSchema", invalid).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.validate(metadata, 208021386); fail(); } catch (IOException expected) {}
        }
    }

    @Test public void fresh353SnapshotLeavesUnconfiguredPreferencesAbsent() throws Exception {
        File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "353-fresh");
        File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
        assertFalse(main.exists());
        JSONObject metadata = new JSONObject().put("sourceVersionCode", 208021386)
                .put("defaultsSchema", 208021386)
                .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.singletonMap("example-default", true)));
        BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021386);
        assertFalse(main.exists());
    }

    @Test public void restoresSupportedBackupsIncluding351On352() throws Exception {
        Map<String,Object> defaults = new LinkedHashMap<>();
        defaults.put("old-default", 7);
        defaults.put("user-choice", false);
        for (int source = 208021335; source <= 208021384; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source)
                    .put("defaultsSchema", source).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "352-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> expected = new LinkedHashMap<>();
            expected.put("user-choice", true);
            expected.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, expected);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021385);
            expected.put("old-default", 7);
            assertEquals(expected, BackupPreferencesXml.read(main));
        }
        for (int invalid : new int[]{208021334, 208021386}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid)
                    .put("defaultsSchema", invalid).put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            try { BackupDefaultsMigration.validate(metadata, 208021385); fail(); } catch (IOException expected) {}
        }
    }

    @Test public void fresh352SnapshotLeavesUnconfiguredPreferencesAbsent() throws Exception {
        File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "352-fresh");
        File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
        assertFalse(main.exists());
        JSONObject metadata = new JSONObject().put("sourceVersionCode", 208021385)
                .put("defaultsSchema", 208021385)
                .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.singletonMap("example-default", true)));
        BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021385);
        assertFalse(main.exists());
    }

    @Test public void recentFiles351PreservesDefaults() throws Exception {
        for (int source = 208021335; source <= 208021384; source++) {
            Map<String,Object> defaults = new LinkedHashMap<>(); defaults.put("old-default", 7);
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source).put("defaultsSchema", source)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "351-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> values = new LinkedHashMap<>(); values.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, values);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021384);
            if (source != 208021384) values.put("old-default", 7);
            assertEquals(values, BackupPreferencesXml.read(main));
        }
        for (int invalid : new int[]{208021334, 208021385}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid).put("defaultsSchema", invalid)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.emptyMap()));
            try { BackupDefaultsMigration.validate(metadata, 208021384); fail(); } catch (IOException expected) {}
        }
    }
    @Test public void recentFiles350PreservesDefaults() throws Exception {
        for (int source = 208021335; source <= 208021383; source++) {
            Map<String,Object> defaults = new LinkedHashMap<>(); defaults.put("old-default", 7);
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source).put("defaultsSchema", source)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "350-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> values = new LinkedHashMap<>(); values.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, values);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021383);
            if (source != 208021383) values.put("old-default", 7);
            assertEquals(values, BackupPreferencesXml.read(main));
        }
        for (int invalid : new int[]{208021334, 208021384}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid).put("defaultsSchema", invalid)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.emptyMap()));
            try { BackupDefaultsMigration.validate(metadata, 208021383); fail(); } catch (IOException expected) {}
        }
    }
    @Test public void updateCenter349PreservesDefaults() throws Exception {
        for (int source = 208021335; source <= 208021382; source++) {
            Map<String,Object> defaults = new LinkedHashMap<>(); defaults.put("old-default", 7);
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source).put("defaultsSchema", source)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "349-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> values = new LinkedHashMap<>(); values.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, values);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021382);
            if (source != 208021382) values.put("old-default", 7);
            assertEquals(values, BackupPreferencesXml.read(main));
        }
        for (int invalid : new int[]{208021334, 208021383}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid).put("defaultsSchema", invalid)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.emptyMap()));
            try { BackupDefaultsMigration.validate(metadata, 208021382); fail(); } catch (IOException expected) {}
        }
    }
    @Test public void musicWave348PreservesDefaults() throws Exception {
        for (int source = 208021335; source <= 208021381; source++) {
            Map<String,Object> defaults = new LinkedHashMap<>(); defaults.put("old-default", 7);
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source).put("defaultsSchema", source)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "348-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> values = new LinkedHashMap<>(); values.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, values);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021381);
            if (source != 208021381) values.put("old-default", 7);
            assertEquals(values, BackupPreferencesXml.read(main));
        }
        for (int invalid : new int[]{208021334, 208021382}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid).put("defaultsSchema", invalid)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.emptyMap()));
            try { BackupDefaultsMigration.validate(metadata, 208021381); fail(); } catch (IOException expected) {}
        }
    }
    @Test public void wifiBoot347PreservesDefaults() throws Exception {
        for (int source = 208021335; source <= 208021380; source++) {
            Map<String,Object> defaults = new LinkedHashMap<>(); defaults.put("old-default", 7);
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source).put("defaultsSchema", source)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "347-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> values = new LinkedHashMap<>(); values.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, values);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021380);
            if (source != 208021380) values.put("old-default", 7);
            assertEquals(values, BackupPreferencesXml.read(main));
        }
        for (int invalid : new int[]{208021334, 208021381}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid).put("defaultsSchema", invalid)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.emptyMap()));
            try { BackupDefaultsMigration.validate(metadata, 208021380); fail(); } catch (IOException expected) {}
        }
    }
    @Test public void coldBoot346PreservesDefaults() throws Exception {
        for (int source = 208021335; source <= 208021379; source++) {
            Map<String,Object> defaults = new LinkedHashMap<>(); defaults.put("old-default", 7);
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source).put("defaultsSchema", source)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "346-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> values = new LinkedHashMap<>(); values.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, values);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021379);
            if (source != 208021379) values.put("old-default", 7);
            assertEquals(values, BackupPreferencesXml.read(main));
        }
        for (int invalid : new int[]{208021334, 208021380}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid).put("defaultsSchema", invalid)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.emptyMap()));
            try { BackupDefaultsMigration.validate(metadata, 208021379); fail(); } catch (IOException expected) {}
        }
    }
    @Test public void coldBoot344PreservesDefaults() throws Exception {
        for (int source = 208021335; source <= 208021377; source++) {
            Map<String,Object> defaults = new LinkedHashMap<>(); defaults.put("old-default", 7);
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source).put("defaultsSchema", source)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "344-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> values = new LinkedHashMap<>(); values.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, values);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021377);
            if (source != 208021377) values.put("old-default", 7);
            assertEquals(values, BackupPreferencesXml.read(main));
        }
        for (int invalid : new int[]{208021334, 208021378}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid).put("defaultsSchema", invalid)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.emptyMap()));
            try { BackupDefaultsMigration.validate(metadata, 208021377); fail(); } catch (IOException expected) {}
        }
    }
    @Test public void fileManager340PreservesDefaults() throws Exception {
        for (int source = 208021335; source <= 208021373; source++) {
            Map<String,Object> defaults = new LinkedHashMap<>(); defaults.put("old-default", 7);
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source).put("defaultsSchema", source)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "340-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> values = new LinkedHashMap<>(); values.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, values);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021373);
            if (source != 208021373) values.put("old-default", 7);
            assertEquals(values, BackupPreferencesXml.read(main));
        }
        for (int invalid : new int[]{208021334, 208021374}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid).put("defaultsSchema", invalid)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.emptyMap()));
            try { BackupDefaultsMigration.validate(metadata, 208021373); fail(); } catch (IOException expected) {}
        }
    }
    @Test public void mediaActions339PreservesDefaults() throws Exception {
        for (int source = 208021335; source <= 208021372; source++) {
            Map<String,Object> defaults = new LinkedHashMap<>(); defaults.put("old-default", 7);
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source).put("defaultsSchema", source)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "339-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> values = new LinkedHashMap<>(); values.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, values);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021372);
            if (source != 208021372) values.put("old-default", 7);
            assertEquals(values, BackupPreferencesXml.read(main));
        }
        for (int invalid : new int[]{208021334, 208021373}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid).put("defaultsSchema", invalid)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.emptyMap()));
            try { BackupDefaultsMigration.validate(metadata, 208021372); fail(); } catch (IOException expected) {}
        }
    }
    @Test public void mediaActions338PreservesDefaults() throws Exception {
        for (int source = 208021335; source <= 208021371; source++) {
            Map<String,Object> defaults = new LinkedHashMap<>(); defaults.put("old-default", 7);
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source).put("defaultsSchema", source)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "338-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> values = new LinkedHashMap<>(); values.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, values);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021371);
            if (source != 208021371) values.put("old-default", 7);
            assertEquals(values, BackupPreferencesXml.read(main));
        }
        for (int invalid : new int[]{208021334, 208021372}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid).put("defaultsSchema", invalid)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.emptyMap()));
            try { BackupDefaultsMigration.validate(metadata, 208021371); fail(); } catch (IOException expected) {}
        }
    }
    @Test public void mediaActions337PreservesDefaults() throws Exception {
        for (int source = 208021335; source <= 208021370; source++) {
            Map<String,Object> defaults = new LinkedHashMap<>(); defaults.put("old-default", 7);
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source).put("defaultsSchema", source)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "337-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> values = new LinkedHashMap<>(); values.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, values);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021370);
            if (source != 208021370) values.put("old-default", 7);
            assertEquals(values, BackupPreferencesXml.read(main));
        }
        for (int invalid : new int[]{208021334, 208021371}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid).put("defaultsSchema", invalid)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.emptyMap()));
            try { BackupDefaultsMigration.validate(metadata, 208021370); fail(); } catch (IOException expected) {}
        }
    }
    @Test public void mediaGestures336PreservesDefaults() throws Exception {
        for (int source = 208021335; source <= 208021369; source++) {
            Map<String,Object> defaults = new LinkedHashMap<>(); defaults.put("old-default", 7);
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source).put("defaultsSchema", source)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "336-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> values = new LinkedHashMap<>(); values.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, values);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021369);
            if (source != 208021369) values.put("old-default", 7);
            assertEquals(values, BackupPreferencesXml.read(main));
        }
        for (int invalid : new int[]{208021334, 208021370}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid).put("defaultsSchema", invalid)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.emptyMap()));
            try { BackupDefaultsMigration.validate(metadata, 208021369); fail(); } catch (IOException expected) {}
        }
    }
    @Test public void mediaDelivery335PreservesDefaults() throws Exception {
        for (int source = 208021335; source <= 208021368; source++) {
            Map<String,Object> defaults = new LinkedHashMap<>(); defaults.put("old-default", 7);
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source).put("defaultsSchema", source)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "335-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> values = new LinkedHashMap<>(); values.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, values);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021368);
            if (source != 208021368) values.put("old-default", 7);
            assertEquals(values, BackupPreferencesXml.read(main));
        }
        for (int invalid : new int[]{208021334, 208021369}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid).put("defaultsSchema", invalid)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.emptyMap()));
            try { BackupDefaultsMigration.validate(metadata, 208021368); fail(); } catch (IOException expected) {}
        }
    }
    @Test public void dimExport334PreservesDefaults() throws Exception {
        for (int source = 208021335; source <= 208021367; source++) {
            Map<String,Object> defaults = new LinkedHashMap<>(); defaults.put("old-default", 7);
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source).put("defaultsSchema", source)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(defaults));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "334-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            Map<String,Object> values = new LinkedHashMap<>(); values.put("unknown-key", "preserved");
            BackupPreferencesXml.write(main, values);
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021367);
            if (source != 208021367) values.put("old-default", 7);
            assertEquals(values, BackupPreferencesXml.read(main));
        }
        for (int invalid : new int[]{208021334, 208021368}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid).put("defaultsSchema", invalid)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.emptyMap()));
            try { BackupDefaultsMigration.validate(metadata, 208021367); fail(); } catch (IOException expected) {}
        }
    }
    @Test public void dimRecording333PreservesEffectiveAndExplicitDefaults() throws Exception {
        for(int source=208021335;source<=208021366;source++) {
            Map<String,Object> defaults=new LinkedHashMap<>();defaults.put("enabled",false);defaults.put("old-default",7);
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(defaults));
            File snapshot=new File(RuntimeEnvironment.getApplication().getCacheDir(),"333-"+source);
            File main=BackupFiles.child(snapshot,"de_prefs/example_preferences.xml");
            Map<String,Object> values=new LinkedHashMap<>();values.put("enabled",true);values.put("unknown-key","preserved");
            BackupPreferencesXml.write(main,values);
            BackupDefaultsMigration.materialize(snapshot,"example",metadata,208021366);
            if(source!=208021366)values.put("old-default",7);
            assertEquals(values,BackupPreferencesXml.read(main));
        }
        for(int invalid:new int[]{208021334,208021367}) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",invalid).put("defaultsSchema",invalid)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            try {BackupDefaultsMigration.validate(metadata,208021366);fail();}catch(IOException expected){}
        }
    }
    @Test public void instrument332PreservesEffectiveAndExplicitDefaults() throws Exception {
        for(int source=208021335;source<=208021365;source++) {
            Map<String,Object> defaults=new LinkedHashMap<>();defaults.put("enabled",false);defaults.put("old-default",7);
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(defaults));
            File snapshot=new File(RuntimeEnvironment.getApplication().getCacheDir(),"332-"+source);
            File main=BackupFiles.child(snapshot,"de_prefs/example_preferences.xml");
            Map<String,Object> values=new LinkedHashMap<>();values.put("enabled",true);values.put("unknown-key","preserved");
            BackupPreferencesXml.write(main,values);
            BackupDefaultsMigration.materialize(snapshot,"example",metadata,208021365);
            if(source!=208021365)values.put("old-default",7);
            assertEquals(values,BackupPreferencesXml.read(main));
        }
        for(int invalid:new int[]{208021334,208021366}) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",invalid).put("defaultsSchema",invalid)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            try {BackupDefaultsMigration.validate(metadata,208021365);fail();}catch(IOException expected){}
        }
    }
    @Test public void instrument331PreservesEffectiveAndExplicitDefaults() throws Exception {
        for(int source=208021335;source<=208021364;source++) {
            Map<String,Object> defaults=new LinkedHashMap<>();defaults.put("enabled",false);defaults.put("old-default",7);
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(defaults));
            File snapshot=new File(RuntimeEnvironment.getApplication().getCacheDir(),"331-"+source);
            File main=BackupFiles.child(snapshot,"de_prefs/example_preferences.xml");
            Map<String,Object> values=new LinkedHashMap<>();values.put("enabled",true);values.put("unknown-key","preserved");
            BackupPreferencesXml.write(main,values);
            BackupDefaultsMigration.materialize(snapshot,"example",metadata,208021364);
            if(source!=208021364)values.put("old-default",7);
            assertEquals(values,BackupPreferencesXml.read(main));
        }
        for(int invalid:new int[]{208021334,208021365}) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",invalid).put("defaultsSchema",invalid)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            try {BackupDefaultsMigration.validate(metadata,208021364);fail();}catch(IOException expected){}
        }
    }
    @Test public void wingsCollector330PreservesDefaultsAndRejectsFuture() throws Exception {
        for(int source=208021335;source<=208021363;source++) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.singletonMap("enabled",false)));
            File snapshot=new File(RuntimeEnvironment.getApplication().getCacheDir(),"330-"+source);
            File main=BackupFiles.child(snapshot,"de_prefs/example_preferences.xml");
            Map<String,Object> values=new LinkedHashMap<>();values.put("enabled",true);values.put("future-key","preserved");
            BackupPreferencesXml.write(main,values);
            BackupDefaultsMigration.materialize(snapshot,"example",metadata,208021363);
            assertEquals(values,BackupPreferencesXml.read(main));
        }
        for(int invalid:new int[]{208021334,208021364}) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",invalid).put("defaultsSchema",invalid)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            try {BackupDefaultsMigration.validate(metadata,208021363);fail();}catch(IOException expected){}
        }
    }
    @Test public void mediaAndCollector329PreservesDefaultsAndRejectsFuture() throws Exception {
        for(int source=208021335;source<=208021362;source++) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.singletonMap("enabled",false)));
            File snapshot=new File(RuntimeEnvironment.getApplication().getCacheDir(),"329-"+source);
            File main=BackupFiles.child(snapshot,"de_prefs/example_preferences.xml");
            Map<String,Object> values=new LinkedHashMap<>();values.put("enabled",true);values.put("future-key","preserved");
            BackupPreferencesXml.write(main,values);
            BackupDefaultsMigration.materialize(snapshot,"example",metadata,208021362);
            assertEquals(values,BackupPreferencesXml.read(main));
        }
        for(int invalid:new int[]{208021334,208021363}) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",invalid).put("defaultsSchema",invalid)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            try {BackupDefaultsMigration.validate(metadata,208021362);fail();}catch(IOException expected){}
        }
    }
    @Test public void qnxCollector328PreservesDefaultsAndRejectsFuture() throws Exception {
        for(int source=208021335;source<=208021361;source++) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.singletonMap("enabled",false)));
            File snapshot=new File(RuntimeEnvironment.getApplication().getCacheDir(),"328-"+source);
            File main=BackupFiles.child(snapshot,"de_prefs/example_preferences.xml");
            Map<String,Object> values=new LinkedHashMap<>();values.put("enabled",true);values.put("future-key","preserved");
            BackupPreferencesXml.write(main,values);
            BackupDefaultsMigration.materialize(snapshot,"example",metadata,208021361);
            assertEquals(values,BackupPreferencesXml.read(main));
        }
        for(int invalid:new int[]{208021334,208021362}) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",invalid).put("defaultsSchema",invalid)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            try {BackupDefaultsMigration.validate(metadata,208021361);fail();}catch(IOException expected){}
        }
    }
    @Test public void qnxMissingReleasePreservesDefaultsAndRejectsFuture() throws Exception {
        for(int source=208021335;source<=208021360;source++) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.singletonMap("enabled",false)));
            File snapshot=new File(RuntimeEnvironment.getApplication().getCacheDir(),"327-"+source);
            File main=BackupFiles.child(snapshot,"de_prefs/example_preferences.xml");
            Map<String,Object> values=new LinkedHashMap<>();values.put("enabled",true);values.put("future-key","preserved");
            BackupPreferencesXml.write(main,values);
            BackupDefaultsMigration.materialize(snapshot,"example",metadata,208021360);
            assertEquals(values,BackupPreferencesXml.read(main));
        }
        for(int invalid:new int[]{208021334,208021361}) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",invalid).put("defaultsSchema",invalid)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            try {BackupDefaultsMigration.validate(metadata,208021360);fail();}catch(IOException expected){}
        }
    }
    @Test public void updaterCompatibilityReleasePreservesDefaultsAndRejectsFuture() throws Exception {
        for(int source=208021335;source<=208021359;source++) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.singletonMap("enabled",false)));
            File snapshot=new File(RuntimeEnvironment.getApplication().getCacheDir(),"326-"+source);
            File main=BackupFiles.child(snapshot,"de_prefs/example_preferences.xml");
            Map<String,Object> values=new LinkedHashMap<>();values.put("enabled",true);values.put("future-key","preserved");
            BackupPreferencesXml.write(main,values);
            BackupDefaultsMigration.materialize(snapshot,"example",metadata,208021359);
            assertEquals(values,BackupPreferencesXml.read(main));
        }
        for(int invalid:new int[]{208021334,208021360}) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",invalid).put("defaultsSchema",invalid)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            try {BackupDefaultsMigration.validate(metadata,208021359);fail();}catch(IOException expected){}
        }
    }
    @Test public void fullVehicleArchiveReleasePreservesDefaultsAndRejectsFuture() throws Exception {
        for(int source=208021335;source<=208021358;source++) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.singletonMap("enabled",false)));
            File snapshot=new File(RuntimeEnvironment.getApplication().getCacheDir(),"325-"+source);
            File main=BackupFiles.child(snapshot,"de_prefs/example_preferences.xml");
            Map<String,Object> values=new LinkedHashMap<>();values.put("enabled",true);values.put("future-key","preserved");
            BackupPreferencesXml.write(main,values);
            BackupDefaultsMigration.materialize(snapshot,"example",metadata,208021358);
            assertEquals(values,BackupPreferencesXml.read(main));
        }
        for(int invalid:new int[]{208021334,208021359}) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",invalid).put("defaultsSchema",invalid)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            try {BackupDefaultsMigration.validate(metadata,208021358);fail();}catch(IOException expected){}
        }
    }
    @Test public void qnxReaderReleaseAcceptsReviewedSchemasOnly() throws Exception {
        for(int source=208021335;source<=208021354;source++) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.singletonMap("enabled",false)));
            File snapshot=new File(RuntimeEnvironment.getApplication().getCacheDir(),"321-"+source);
            File main=BackupFiles.child(snapshot,"de_prefs/example_preferences.xml");
            BackupPreferencesXml.write(main,Collections.singletonMap("enabled",true));
            BackupDefaultsMigration.materialize(snapshot,"example",metadata,208021354);
            assertEquals(Boolean.TRUE,BackupPreferencesXml.read(main).get("enabled"));
        }
        for(int invalid:new int[]{208021334,208021355}) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",invalid).put("defaultsSchema",invalid)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            try {BackupDefaultsMigration.validate(metadata,208021354);fail();}catch(IOException expected){}
        }
    }
    @Test public void fullCompositionReleaseAcceptsReviewedSchemasOnly() throws Exception {
        for(int source=208021335;source<=208021353;source++) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.singletonMap("enabled",false)));
            File snapshot=new File(RuntimeEnvironment.getApplication().getCacheDir(),"320-"+source);
            File main=BackupFiles.child(snapshot,"de_prefs/example_preferences.xml");
            BackupPreferencesXml.write(main,Collections.singletonMap("enabled",true));
            BackupDefaultsMigration.materialize(snapshot,"example",metadata,208021353);
            assertEquals(Boolean.TRUE,BackupPreferencesXml.read(main).get("enabled"));
        }
        for(int invalid:new int[]{208021334,208021354}) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",invalid).put("defaultsSchema",invalid)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            try {BackupDefaultsMigration.validate(metadata,208021353);fail();}catch(IOException expected){}
        }
    }
    @Test public void expandedGraphicsReleaseAcceptsReviewedSchemasOnly() throws Exception {
        for(int source=208021335;source<=208021352;source++) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.singletonMap("enabled",false)));
            File snapshot=new File(RuntimeEnvironment.getApplication().getCacheDir(),"319-"+source);
            File main=BackupFiles.child(snapshot,"de_prefs/example_preferences.xml");
            BackupPreferencesXml.write(main,Collections.singletonMap("enabled",true));
            BackupDefaultsMigration.materialize(snapshot,"example",metadata,208021352);
            assertEquals(Boolean.TRUE,BackupPreferencesXml.read(main).get("enabled"));
        }
        for(int invalid:new int[]{208021334,208021353}) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",invalid).put("defaultsSchema",invalid)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            try {BackupDefaultsMigration.validate(metadata,208021352);fail();}catch(IOException expected){}
        }
    }
    @Test public void graphicsDumpReleaseAcceptsReviewedSchemasOnly() throws Exception {
        for(int source=208021335;source<=208021351;source++) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.singletonMap("enabled",false)));
            File snapshot=new File(RuntimeEnvironment.getApplication().getCacheDir(),"318-"+source);
            File main=BackupFiles.child(snapshot,"de_prefs/example_preferences.xml");
            BackupPreferencesXml.write(main,Collections.singletonMap("enabled",true));
            BackupDefaultsMigration.materialize(snapshot,"example",metadata,208021351);
            assertEquals(Boolean.TRUE,BackupPreferencesXml.read(main).get("enabled"));
        }
        for(int invalid:new int[]{208021334,208021352}) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",invalid).put("defaultsSchema",invalid)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            try {BackupDefaultsMigration.validate(metadata,208021351);fail();}catch(IOException expected){}
        }
    }
    @Test public void exactBatteryReleaseAcceptsReviewedSchemasOnly() throws Exception {
        for(int source=208021335;source<=208021350;source++) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.singletonMap("enabled",false)));
            File snapshot=new File(RuntimeEnvironment.getApplication().getCacheDir(),"317-"+source);
            File main=BackupFiles.child(snapshot,"de_prefs/example_preferences.xml");
            BackupPreferencesXml.write(main,Collections.singletonMap("enabled",true));
            BackupDefaultsMigration.materialize(snapshot,"example",metadata,208021350);
            assertEquals(Boolean.TRUE,BackupPreferencesXml.read(main).get("enabled"));
        }
        for(int invalid:new int[]{208021334,208021351}) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",invalid).put("defaultsSchema",invalid)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            try { BackupDefaultsMigration.validate(metadata,208021350);fail(); } catch(IOException expected) {}
        }
    }
    @Test public void diagnosticReleaseAccepts315AndRejectsUnknownSchemas() throws Exception {
        for(int source=208021335;source<=208021349;source++) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            BackupDefaultsMigration.validate(metadata,208021349);
        }
        for(int invalid:new int[]{208021334,208021350}) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",invalid).put("defaultsSchema",invalid)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            try {BackupDefaultsMigration.validate(metadata,208021349);fail();}catch(IOException expected){}
        }
    }
    @Test public void qnxReleaseAcceptsReviewedSchemasOnly() throws Exception {
        for(int source=208021335;source<=208021348;source++) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            BackupDefaultsMigration.validate(metadata,208021348);
        }
        for(int invalid:new int[]{208021334,208021349}) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",invalid).put("defaultsSchema",invalid)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            try {BackupDefaultsMigration.validate(metadata,208021348);fail();}catch(IOException expected){}
        }
    }
    @Test public void systemDumpReleasePreservesDefaultsAndRejectsFuture() throws Exception {
        for(int source=208021335;source<=208021347;source++) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.singletonMap("enabled",false)));
            File snapshot=new File(RuntimeEnvironment.getApplication().getCacheDir(),"314-"+source);
            File main=BackupFiles.child(snapshot,"de_prefs/example_preferences.xml");
            BackupPreferencesXml.write(main,Collections.singletonMap("enabled",true));
            BackupDefaultsMigration.materialize(snapshot,"example",metadata,208021347);
            assertEquals(Boolean.TRUE,BackupPreferencesXml.read(main).get("enabled"));
        }
        for(int invalid:new int[]{208021334,208021348}) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",invalid).put("defaultsSchema",invalid)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            try { BackupDefaultsMigration.validate(metadata,208021347);fail(); } catch(IOException expected) {}
        }
    }
    @Test public void startupIconsReleasePreservesOldDefaultsAndRejectsFuture() throws Exception {
        for(int source=208021335;source<=208021346;source++) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.singletonMap("enabled",false)));
            File snapshot=new File(RuntimeEnvironment.getApplication().getCacheDir(),"313-"+source);
            File main=BackupFiles.child(snapshot,"de_prefs/example_preferences.xml");
            BackupPreferencesXml.write(main,Collections.singletonMap("enabled",true));
            BackupDefaultsMigration.materialize(snapshot,"example",metadata,208021346);
            assertEquals(Boolean.TRUE,BackupPreferencesXml.read(main).get("enabled"));
        }
        for(int invalid:new int[]{208021334,208021347}) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",invalid).put("defaultsSchema",invalid)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            try { BackupDefaultsMigration.validate(metadata,208021346);fail(); } catch(IOException expected) {}
        }
    }
    @Test public void hudDimReleasePreservesOldDefaultsAndRejectsFuture() throws Exception {
        for(int source=208021335;source<=208021345;source++) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.singletonMap("enabled",false)));
            File snapshot=new File(RuntimeEnvironment.getApplication().getCacheDir(),"312-"+source);
            File main=BackupFiles.child(snapshot,"de_prefs/example_preferences.xml");
            BackupPreferencesXml.write(main,Collections.singletonMap("enabled",true));
            BackupDefaultsMigration.materialize(snapshot,"example",metadata,208021345);
            assertEquals(Boolean.TRUE,BackupPreferencesXml.read(main).get("enabled"));
        }
        for(int invalid:new int[]{208021334,208021346}) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",invalid).put("defaultsSchema",invalid)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            try { BackupDefaultsMigration.validate(metadata,208021345);fail(); } catch(IOException expected) {}
        }
    }
    @Test public void diagnosticReleasePreservesOldDefaultsAndRejectsFuture() throws Exception {
        for(int source=208021335;source<=208021344;source++) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.singletonMap("enabled",false)));
            File snapshot=new File(RuntimeEnvironment.getApplication().getCacheDir(),"311-"+source);
            File main=BackupFiles.child(snapshot,"de_prefs/example_preferences.xml");
            BackupPreferencesXml.write(main,Collections.singletonMap("enabled",true));
            BackupDefaultsMigration.materialize(snapshot,"example",metadata,208021344);
            assertEquals(Boolean.TRUE,BackupPreferencesXml.read(main).get("enabled"));
        }
        for(int invalid:new int[]{208021334,208021345}) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",invalid).put("defaultsSchema",invalid)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            try { BackupDefaultsMigration.validate(metadata,208021344);fail(); } catch(IOException expected) {}
        }
    }
    @Test public void hudVolumeReleaseAcceptsThrough309ButRejectsFuture() throws Exception {
        for (int source = 208021335; source <= 208021343; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source).put("defaultsSchema", source)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.emptyMap()));
            BackupDefaultsMigration.validate(metadata, 208021343);
        }
        JSONObject future = new JSONObject().put("sourceVersionCode", 208021344).put("defaultsSchema", 208021344)
                .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.emptyMap()));
        try { BackupDefaultsMigration.validate(future, 208021343); fail(); } catch (IOException expected) { }
    }
    @Test public void followupReleaseAcceptsReviewedVersionsAndPreservesExplicitDefaults() throws Exception {
        for (int source = 208021335; source <= 208021342; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source).put("defaultsSchema", source)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.singletonMap("enabled", false)));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "309-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            BackupPreferencesXml.write(main, Collections.singletonMap("enabled", true));
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021342);
            assertEquals(Boolean.TRUE, BackupPreferencesXml.read(main).get("enabled"));
        }
        for (int invalid : new int[]{208021334, 208021343}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid).put("defaultsSchema", invalid)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.emptyMap()));
            try { BackupDefaultsMigration.validate(metadata, 208021342); fail(); } catch (IOException expected) {}
        }
    }
    @Test public void logFixReleaseAcceptsReviewedVersionsAndPreservesExplicitDefaults() throws Exception {
        for (int source = 208021335; source <= 208021341; source++) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", source).put("defaultsSchema", source)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.singletonMap("enabled", false)));
            File snapshot = new File(RuntimeEnvironment.getApplication().getCacheDir(), "308-" + source);
            File main = BackupFiles.child(snapshot, "de_prefs/example_preferences.xml");
            BackupPreferencesXml.write(main, Collections.singletonMap("enabled", true));
            BackupDefaultsMigration.materialize(snapshot, "example", metadata, 208021341);
            assertEquals(Boolean.TRUE, BackupPreferencesXml.read(main).get("enabled"));
        }
        for (int invalid : new int[]{208021334, 208021342}) {
            JSONObject metadata = new JSONObject().put("sourceVersionCode", invalid).put("defaultsSchema", invalid)
                    .put("declaredMainDefaults", BackupPreferencesXml.encode(Collections.emptyMap()));
            try { BackupDefaultsMigration.validate(metadata, 208021341); fail(); } catch (IOException expected) {}
        }
    }
    @Test public void fullQnxInventoryReleaseAcceptsReviewedSchemas()throws Exception{
        for(int source=208021335;source<=208021356;source++){
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            BackupDefaultsMigration.validate(metadata,208021356);
        }
        for(int invalid:new int[]{208021334,208021357}){
            JSONObject metadata=new JSONObject().put("sourceVersionCode",invalid).put("defaultsSchema",invalid)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            try{BackupDefaultsMigration.validate(metadata,208021356);fail();}catch(IOException expected){}
        }
    }
    @Test public void wideMappingsReleaseAcceptsReviewedSchemas()throws Exception{
        for(int source=208021335;source<=208021355;source++){
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            BackupDefaultsMigration.validate(metadata,208021355);
        }
        for(int invalid:new int[]{208021334,208021356}){
            JSONObject metadata=new JSONObject().put("sourceVersionCode",invalid).put("defaultsSchema",invalid)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            try{BackupDefaultsMigration.validate(metadata,208021355);fail();}catch(IOException expected){}
        }
    }
    @Test public void declaredDefaultsUseRealGettersWithoutWritingOrProxyIdentityFailure()throws Exception{
        Map<String,Object> values=PortableBackupDefaults.capture(RuntimeEnvironment.getApplication());
        assertTrue(values.size()>100);assertTrue(values.containsKey("launcherLayoutJson"));
        assertFalse(new File(RuntimeEnvironment.getApplication().createDeviceProtectedStorageContext().getDataDir(),"shared_prefs").exists());
    }
    @Test public void loggingReleaseAcceptsAllReviewedPredecessorsAndRejectsFutureSchema()throws Exception{
        for(int source:new int[]{208021335,208021336,208021337,208021338}){
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.singletonMap("debugModeEnabled",false)));
            BackupDefaultsMigration.validate(metadata,208021338);
        }
        JSONObject future=new JSONObject().put("sourceVersionCode",208021339).put("defaultsSchema",208021339)
                .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
        try{BackupDefaultsMigration.validate(future,208021338);fail();}catch(IOException expected){}
    }
    @Test public void oldEffectiveDefaultsAndUnknownValuesSurviveOnTheNewVersion()throws Exception{
        File snapshot=new File(RuntimeEnvironment.getApplication().getCacheDir(),"migration");
        File main=BackupFiles.child(snapshot,"de_prefs/example_preferences.xml");
        Map<String,Object> oldDefaults=new LinkedHashMap<>();oldDefaults.put("enabled",false);oldDefaults.put("size",18);oldDefaults.put("passenger_layout","old");
        Map<String,Object> written=new LinkedHashMap<>();written.put("size",26);written.put("future-key",Long.MAX_VALUE);
        BackupPreferencesXml.write(main,written);
        JSONObject metadata=new JSONObject().put("sourceVersionCode",208021335).put("defaultsSchema",208021335)
                .put("declaredMainDefaults",BackupPreferencesXml.encode(oldDefaults));
        BackupDefaultsMigration.materialize(snapshot,"example",metadata,208021337);
        Map<String,Object> restored=BackupPreferencesXml.read(main);
        assertEquals(false,restored.get("enabled"));assertEquals(26,restored.get("size"));
        assertEquals("old",restored.get("passenger_layout"));assertEquals(Long.MAX_VALUE,restored.get("future-key"));
        assertFalse(restored.containsKey("new-target-only-default"));
        for(int invalid:new int[]{208021334,208021338}){
            metadata.put("sourceVersionCode",invalid).put("defaultsSchema",invalid);
            try{BackupDefaultsMigration.materialize(snapshot,"example",metadata,208021337);fail();}catch(IOException expected){}
            assertEquals(restored,BackupPreferencesXml.read(main));
        }
    }
    @Test public void passengerStartupReleasePreservesExplicitOptInAndRejectsFuture()throws Exception {
        for(int source:new int[]{208021335,208021336,208021337,208021338,208021339}) {
            JSONObject metadata=new JSONObject().put("sourceVersionCode",source).put("defaultsSchema",source)
                    .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
            File snapshot=new File(RuntimeEnvironment.getApplication().getCacheDir(),"pass-start-"+source);
            File main=BackupFiles.child(snapshot,"de_prefs/example_preferences.xml");
            BackupPreferencesXml.write(main,Collections.singletonMap("passengerLauncherAutoStart",true));
            BackupDefaultsMigration.materialize(snapshot,"example",metadata,208021339);
            assertEquals(Boolean.TRUE,BackupPreferencesXml.read(main).get("passengerLauncherAutoStart"));
        }
        JSONObject future=new JSONObject().put("sourceVersionCode",208021340).put("defaultsSchema",208021340)
                .put("declaredMainDefaults",BackupPreferencesXml.encode(Collections.emptyMap()));
        try{BackupDefaultsMigration.validate(future,208021339);fail();}catch(IOException expected){}
    }
}
