/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.settings;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.*;

public final class SettingsNestedSearchTest {
    private static SettingsNestedSearch.Match field(String editor, String title, String route,
                                                    String... kinds) {
        return new SettingsNestedSearch.Match("dezz.status.widget." + editor + "SettingsActivity",
                title, route, "", Arrays.asList(kinds));
    }

    @Test public void ownerScopesSearchOnlyWithSomeMatchingFieldText() {
        SettingsNestedSearch.Match hud = field("HudPanel", "Между строками", "editElement", "NAV_COMBINED");
        SettingsNestedSearch.Match cluster = field("InstrumentPanel", "Между строками", "editSelected");
        List<SettingsNestedSearch.Match> index = Arrays.asList(hud, cluster);
        assertTrue(SettingsNestedSearch.ranked(index, "hud").isEmpty());
        assertEquals(Collections.singletonList(hud), SettingsNestedSearch.ranked(index, "строками hud"));
        assertEquals(Collections.singletonList(cluster), SettingsNestedSearch.ranked(index, "приборка между"));
        assertEquals(2, SettingsNestedSearch.ranked(index, "между строками").size());
        assertTrue(hud.accepts("NAV_COMBINED"));
        assertFalse(hud.accepts("CLOCK"));
    }

    @Test public void genuinelyDifferentFormsAreNamedAndRepeatedRowsAreRemoved() {
        SettingsNestedSearch.Match backdrop = field("HudPanel", "Ширина", "editBackdrop");
        SettingsNestedSearch.Match map = field("HudPanel", "Ширина", "editMapSurface");
        SettingsNestedSearch.Match repeat = field("HudPanel", " ШИРИНА: ", "editMapSurface");
        List<SettingsNestedSearch.Match> hits =
                SettingsNestedSearch.ranked(Arrays.asList(backdrop, map, repeat), "ширина");
        assertEquals(Arrays.asList(backdrop, map), hits);
        assertNotEquals(backdrop.owner(), map.owner());
        assertTrue(map.owner().contains("Карта"));
    }

    @Test public void exactFieldIsNeverBuriedUnderFirstSixtyPartialMatches() {
        List<SettingsNestedSearch.Match> index = new ArrayList<>();
        for (int i = 0; i < 80; i++) index.add(field("HudPanel", "Цвет " + i, "editElement"));
        SettingsNestedSearch.Match exact = field("InstrumentPanel", "Цвет", "editSelected");
        index.add(exact);
        List<SettingsNestedSearch.Match> hits = SettingsNestedSearch.ranked(index, "цвет");
        assertSame(exact, hits.get(0));
        assertEquals(60, hits.size());
    }

    @Test public void widgetRoutesUseRealNamesAndDifferentPassengerScopesStayDistinct() {
        SettingsNestedSearch.Match action = field("LauncherShortcut", "Цвет плитки", "editAppearance");
        assertTrue(action.owner().contains("Кнопки"));
        SettingsNestedSearch.Match home = field("PassengerHomeAllApps", "Столбцы", "");
        SettingsNestedSearch.Match panel = field("PassengerAllApps", "Столбцы", "");
        SettingsNestedSearch.Match driver = field("AllApps", "Столбцы", "");
        assertEquals(Arrays.asList(home, panel), SettingsNestedSearch.ranked(
                Arrays.asList(home, panel, driver), "пассажира столбцы"));
    }
}
