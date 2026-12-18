/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package dezz.status.widget.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Pure JVM contract for the single, searchable settings destination catalog. */
public final class SettingsDestinationCatalogTest {
    private static final Set<String> USER_FACING_ACTIVITIES = new HashSet<>(Arrays.asList(
            "dezz.status.widget.AboutActivity",
            "dezz.status.widget.AllAppsSettingsActivity",
            "dezz.status.widget.PassengerHomeAllAppsSettingsActivity",
            "dezz.status.widget.PassengerAllAppsSettingsActivity",
            "dezz.status.widget.PanelElementSettingsActivity",
            "dezz.status.widget.NavigationPanelSettingsActivity",
            "dezz.status.widget.LiveActivityApnsSettingsActivity",
            "dezz.status.widget.FullBackupActivity",
            "dezz.status.widget.FileManagerActivity",
            "dezz.status.widget.HudLcaPatchActivity",
            "dezz.status.widget.MediaPanelSettingsActivity",
            "dezz.status.widget.FavoriteRoutesSettingsActivity",
            "dezz.status.widget.AdbSettingsActivity",
            "dezz.status.widget.LanTransferActivity",
            "dezz.status.widget.UpdateActivity",
            "dezz.status.widget.drivemode.ui.MainActivity",
            "dezz.status.widget.servicemode.MainActivity",
            "dezz.status.widget.AutomationSettingsActivity",
            "dezz.status.widget.ClimatePanelSettingsActivity",
            "dezz.status.widget.DiagnosticsActivity",
            "dezz.status.widget.DimMenuPanelSettingsActivity",
            "dezz.status.widget.DriverPanelSettingsActivity",
            "dezz.status.widget.DriverFavoritesSettingsActivity",
            "dezz.status.widget.HomeAssistantSettingsActivity",
            "dezz.status.widget.HudPanelSettingsActivity",
            "dezz.status.widget.IntentScenarioSettingsActivity",
            "dezz.status.widget.InstrumentPanelSettingsActivity",
            "dezz.status.widget.LauncherSettingsActivity",
            "dezz.status.widget.PassengerLauncherSettingsActivity",
            "dezz.status.widget.PassengerPanelSettingsActivity",
            "dezz.status.widget.PassengerFavoritesSettingsActivity",
            "dezz.status.widget.MainActivity",
            "dezz.status.widget.MediaButtonsSettingsActivity",
            "dezz.status.widget.MqttSettingsActivity",
            "dezz.status.widget.NavigatorWindowSettingsActivity",
            "dezz.status.widget.PhoneConnectorSettingsActivity",
            "ru.natro.renewallab.Lab",
            "dezz.status.widget.FavoriteAppsSettingsActivity",
            "dezz.status.widget.LauncherShortcutSettingsActivity",
            "dezz.status.widget.VehicleInfoPanelSettingsActivity",
            "dezz.status.widget.InformationPanelSettingsActivity",
            "dezz.status.widget.PhoneNotificationAutomationSettingsActivity",
            "dezz.status.widget.PopupSettingsActivity",
            "dezz.status.widget.PresetsActivity",
            "dezz.status.widget.ScenarioSettingsActivity",
            "dezz.status.widget.SprutHubSettingsActivity",
            "dezz.status.widget.shade.SystemShadeSettingsActivity",
            "dezz.status.widget.VehicleControlActivity"
    ));

    @Test
    public void destinationIdsAreUniqueAndRoundTrip() {
        Set<String> ids = new HashSet<>();
        for (SettingsDestinationCatalog.Destination destination
                : SettingsDestinationCatalog.all()) {
            assertTrue("Duplicate destination id: " + destination.id,
                    ids.add(destination.id));
            assertEquals(destination, SettingsDestinationCatalog.byId(destination.id));
            assertTrue("Destination must have exactly one launch target: " + destination.id,
                    destination.isActivity() ^ destination.action != null);
        }
        assertEquals(SettingsDestinationCatalog.all().size(), ids.size());
    }

    @Test
    public void everyCanonicalUserFacingActivityAppearsExactlyOnce() {
        Map<String, Integer> occurrences = new HashMap<>();
        for (SettingsDestinationCatalog.Destination destination
                : SettingsDestinationCatalog.all()) {
            if (destination.activityClassName == null || !destination.variant().isEmpty()) continue;
            occurrences.put(destination.activityClassName,
                    occurrences.getOrDefault(destination.activityClassName, 0) + 1);
        }

        assertEquals(USER_FACING_ACTIVITIES, occurrences.keySet());
        for (String activity : USER_FACING_ACTIVITIES) {
            assertEquals(activity + " must have one canonical destination",
                    Integer.valueOf(1), occurrences.get(activity));
        }
        assertEquals(USER_FACING_ACTIVITIES,
                SettingsDestinationCatalog.activityClassNames());
    }

    @Test
    public void everyGroupIsNonEmpty() {
        for (SettingsDestinationCatalog.Group group
                : SettingsDestinationCatalog.Group.values()) {
            List<SettingsDestinationCatalog.Destination> destinations =
                    SettingsDestinationCatalog.forGroup(group);
            assertFalse(group + " must contain at least one destination",
                    destinations.isEmpty());
            for (SettingsDestinationCatalog.Destination destination : destinations) {
                assertEquals(group, destination.group);
            }
        }
    }

    @Test
    public void searchSupportsRussianEnglishAndNormalizedSynonyms() {
        assertSearchContains("музыка", "home_behavior");
        assertSearchContains("информация", "home_behavior");
        assertSearchContains("манёвр", "home_behavior");
        assertSearchContains("  РЕЗЕРВНАЯ   КОПИЯ ", "app_export");
        assertSearchContains("backup", "app_export");
        assertSearchContains("Яндекс Диск", "file_manager");
        assertSearchContains("HOME ASSISTANT", "connector_ha");
        assertSearchContains("iphone", "connector_phone");
        assertSearchContains("sms", "connector_phone");
        assertSearchContains("android intent", "automation_intent");
        assertSearchContains("размеры", "home_behavior");
        assertSearchContains("позиции кнопок", "home_behavior");
        assertSearchContains("столбцы", "all_apps");
        assertSearchContains("скругление", "navigator_window");
        assertSearchContains("зафиксировать", "navigator_window");
        assertSearchContains("приборка", "panel_instrument_cluster");
        assertSearchContains("кнопками руля", "panel_dim_menu");
        assertEquals(SettingsDestinationCatalog.all().size(),
                SettingsDestinationCatalog.search("  ").size());
        assertTrue(SettingsDestinationCatalog.search("несуществующий-запрос").isEmpty());
    }

    @Test
    public void testProfileRenewalHasOnePhoneDestinationIndependentOfBluetooth() {
        SettingsDestinationCatalog.Destination entry =
                SettingsDestinationCatalog.byId("iphone_renewal");
        assertNotNull(entry);
        assertEquals(SettingsDestinationCatalog.Group.PHONE, entry.group);
        assertEquals("ru.natro.renewallab.Lab", entry.activityClassName);
        assertTrue(entry.subtitle.contains("Продлить все"));
        assertTrue(entry.subtitle.contains("профилем разработки"));
        assertEquals("dezz.status.widget.PhoneConnectorSettingsActivity",
                SettingsDestinationCatalog.byId("connector_phone").activityClassName);
        for (String query : Arrays.asList("Автопродление", "подпись", "Natro Test",
                "MobileProvision", "срок действия", "Renewal", "Refresh All", "продлить все", "расширения")) {
            assertSearchContains(query, entry.id);
        }
    }

    @Test
    public void launcherMetadataAdvertisesOneFlatHomeScreen() {
        SettingsDestinationCatalog.Destination launcher =
                SettingsDestinationCatalog.byId("home_behavior");
        assertNotNull(launcher);
        assertEquals(11, SettingsDestinationCatalog.forGroup(
                SettingsDestinationCatalog.Group.HOME).size());
        assertNotNull(SettingsDestinationCatalog.byId("vehicle_control"));
        assertEquals("Рабочий стол водителя", launcher.title);
        assertTrue(launcher.keywords.contains("размеры"));
        assertTrue(launcher.keywords.contains("позиции кнопок"));
    }

    @Test public void tenSectionsKeepOldDeepLinksAndMoveOwnership() {
        assertEquals(10,SettingsDestinationCatalog.Group.values().length);
        assertEquals(SettingsDestinationCatalog.Group.PANELS,SettingsDestinationCatalog.Group.fromId("status"));
        assertEquals(SettingsDestinationCatalog.Group.PHONE,SettingsDestinationCatalog.byId("connector_phone").group);
        assertEquals(SettingsDestinationCatalog.Group.VEHICLE,SettingsDestinationCatalog.byId("media_buttons").group);
        assertEquals(SettingsDestinationCatalog.Group.BACKUP,SettingsDestinationCatalog.byId("full_backup").group);
    }

    @Test public void everyEditorHasOneTitleOneRouteAndSearchFindsThatRouteFirst() {
        Set<String> titles = new HashSet<>();
        Set<String> ids = new HashSet<>();
        Set<String> activities = new HashSet<>();
        for (List<SettingsDestinationCatalog.Destination> entries :
                Arrays.asList(SettingsDestinationCatalog.all(), SettingsDestinationCatalog.contextual())) {
            for (SettingsDestinationCatalog.Destination entry : entries) {
                assertTrue(entry.id, ids.add(entry.id));
                assertTrue(entry.title, titles.add(entry.title));
                assertEquals(entry, SettingsDestinationCatalog.byId(entry.id));
                assertEquals(entry, SettingsDestinationCatalog.search(entry.title).get(0));
                if (entry.isActivity()) {
                    assertTrue(entry.activityClassName, activities.add(entry.activityClassName + "#" + entry.variant()));
                    if (entry.variant().isEmpty()) assertEquals(entry, SettingsDestinationCatalog.forActivity(entry.activityClassName));
                    else assertEquals(entry.id, entry.variant());
                }
            }
        }
    }

    @Test public void searchRanksOwnersAndDoesNotInheritOtherRowsDescriptions() {
        assertEquals("music_player", SettingsDestinationCatalog.search("музыка").get(0).id);
        assertEquals("connector_mqtt", SettingsDestinationCatalog.search("MQTT").get(0).id);
        assertEquals("connector_sprut", SettingsDestinationCatalog.search("Sprut.HUB").get(0).id);
        assertEquals("app_transfer", SettingsDestinationCatalog.search("локальный обмен").get(0).id);
        assertFalse(SettingsDestinationCatalog.byId("connector_ha").matches("mqtt"));
        assertFalse(SettingsDestinationCatalog.byId("connector_mqtt").matches("Sprut"));
        assertFalse(SettingsDestinationCatalog.byId("file_manager").matches("уведомления"));
        assertSearchContains("заряд Айфон", "connector_phone");
        assertSearchContains("навигация сетка", "panel_navigation");
        assertSearchContains("основной экран карта", "navigator_map");
        assertSearchContains("между иконками", "all_apps");
        assertSearchContains("Масштаб пассажира", "passenger_home_apps");
        assertSearchContains("Масштаб пассажира", "passenger_panel_apps");
        assertTrue(SettingsDestinationCatalog.search("?!").isEmpty());
    }

    @Test public void previouslyHiddenEditorsKeepSeparateHomesAndScopes() {
        assertEquals(SettingsDestinationCatalog.Group.APP, SettingsDestinationCatalog.byId("hud_lca_patch").group);
        assertEquals(SettingsDestinationCatalog.Group.HOME, SettingsDestinationCatalog.byId("home_elements").group);
        assertEquals(SettingsDestinationCatalog.Group.PHONE, SettingsDestinationCatalog.byId("phone_live_activity").group);
        assertEquals(SettingsDestinationCatalog.Group.HOME, SettingsDestinationCatalog.byId("all_apps").group);
        assertEquals(SettingsDestinationCatalog.Group.PASSENGER, SettingsDestinationCatalog.byId("passenger_home_apps").group);
        assertEquals(SettingsDestinationCatalog.Group.PASSENGER, SettingsDestinationCatalog.byId("passenger_panel_apps").group);
        for (SettingsDestinationCatalog.Destination item : SettingsDestinationCatalog.contextual()) {
            assertFalse(SettingsDestinationCatalog.forGroup(item.group).contains(item));
            assertTrue(Arrays.asList("phone_app_icons","shade_editor").contains(item.id));
        }
    }

    private static void assertSearchContains(String query, String expectedId) {
        SettingsDestinationCatalog.Destination expected =
                SettingsDestinationCatalog.byId(expectedId);
        assertNotNull(expected);
        assertTrue("Search for \"" + query + "\" must include " + expectedId,
                SettingsDestinationCatalog.search(query).contains(expected));
    }
}
