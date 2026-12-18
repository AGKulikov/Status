/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.systemui;

import static org.junit.Assert.*;

import android.app.Application;
import android.content.Context;
import android.provider.Settings;
import dezz.status.widget.Preferences;
import java.util.*;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class SystemStatusBarServiceModeTest {
    private Context context;
    private Preferences preferences;

    @Before public void setup() {
        context = RuntimeEnvironment.getApplication();
        preferences = new Preferences(context);
    }

    private void given(String raw, Set<String> owned) {
        Settings.Secure.putString(context.getContentResolver(), "icon_blacklist", raw);
        assertTrue(preferences.saveVerifiedSystemStatusBarContentState(true, owned));
    }

    private String raw() {
        return Settings.Secure.getString(context.getContentResolver(), "icon_blacklist");
    }

    private void suspend(boolean expected) {
        List<Boolean> replies = new ArrayList<>();
        SystemStatusBarContentPolicy.suspendForServiceMode(context, replies::add);
        assertEquals(Collections.singletonList(expected), replies);
    }

    private void assertPreserved(Set<String> owned) {
        Preferences reopened = new Preferences(context);
        assertTrue(reopened.systemUiHideStockContentGlobally.get());
        assertEquals(owned, reopened.systemUiOwnedHiddenSlots.get());
        assertNull(reopened.pendingSystemStatusBarContentState());
    }

    @Test public void removesOnlyOwnedSlotsAndPreservesChoiceAcrossReentry() {
        Set<String> owned = new HashSet<>(Arrays.asList("clock", "bluetooth"));
        given("clock,ecarx:vehicle status,bluetooth,wifi", owned);
        suspend(true);
        assertEquals("ecarx:vehicle status,wifi", raw());
        assertPreserved(owned);
        suspend(true);
        assertEquals("ecarx:vehicle status,wifi", raw());
        assertPreserved(owned);
    }

    @Test public void originallyAbsentSettingReturnsToAbsent() {
        Set<String> owned = new HashSet<>(Arrays.asList(
                "clock", SystemStatusBarContentState.ORIGINAL_NULL_MARKER));
        given("rotate,headset,clock", owned);
        suspend(true);
        assertNull(raw());
        assertPreserved(owned);
    }

    @Test public void externalResetToFirmwareDefaultsRemainsUntouched() {
        Set<String> owned = Collections.singleton("clock");
        given(null, owned);
        suspend(true);
        assertNull(raw());
        assertPreserved(owned);
    }

    @Test public void noOwnershipDoesNotTurnOffSavedSelection() {
        given("clock", Collections.emptySet());
        suspend(true);
        assertEquals("clock", raw());
        assertPreserved(Collections.emptySet());
    }

    @Test public void rejectsUnsafeInputWithoutChangingChoiceOrSystem() {
        Set<String> owned = Collections.singleton("clock");
        given("clock,'invalid", owned);
        suspend(false);
        assertEquals("clock,'invalid", raw());
        assertPreserved(owned);
    }

    @Test public void unfinishedTransactionRollsBackBeforeTemporaryRelease() {
        Set<String> owned = Collections.singleton("clock");
        given("clock,wifi,bluetooth", owned);
        assertTrue(preferences.beginPendingSystemStatusBarContentState(
                true, "clock,wifi", "clock,wifi,bluetooth",
                new HashSet<>(Arrays.asList("clock", "bluetooth"))));
        suspend(true);
        assertEquals("wifi", raw());
        assertPreserved(owned);
    }

    @Test public void nestedSuspensionWaitsForPreviousCompletionAndNormalOffStillCommits() {
        given("clock,wifi", Collections.singleton("clock"));
        List<String> events = new ArrayList<>();
        SystemStatusBarContentPolicy.suspendForServiceMode(context, success -> {
            assertTrue(success);
            events.add("first");
            SystemStatusBarContentPolicy.suspendForServiceMode(context, second -> {
                assertTrue(second);
                events.add("second");
            });
            events.add("return");
        });
        assertEquals(Arrays.asList("first", "return", "second"), events);
        assertPreserved(Collections.singleton("clock"));
        SystemStatusBarContentPolicy.apply(context, false, (success, detail) -> assertTrue(detail, success));
        assertFalse(preferences.systemUiHideStockContentGlobally.get());
        assertTrue(preferences.systemUiOwnedHiddenSlots.get().isEmpty());
        assertEquals("wifi", raw());
    }
}
