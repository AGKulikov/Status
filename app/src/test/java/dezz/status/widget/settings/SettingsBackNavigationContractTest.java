/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package dezz.status.widget.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Source gate complements SettingsScreensInteractionTest, including pages outside its matrix. */
public final class SettingsBackNavigationContractTest {
    private static final Set<String> NOT_SETTINGS = new HashSet<>(Arrays.asList(
            "LauncherActivity", "PassengerLauncherActivity", "instrument.InstrumentPanelActivity",
            "launcher.AppUninstallProxyActivity", "media.ButtonPromptActivity",
            "servicemode.LauncherTrampolineActivity"));

    private static final String[][] INHERITED = {
            {"PassengerLauncherSettingsActivity", "LauncherSettingsActivity"},
            {"PassengerPanelSettingsActivity", "DriverPanelSettingsActivity"},
            {"PassengerFavoritesSettingsActivity", "DriverFavoritesSettingsActivity"},
            {"PassengerAllAppsSettingsActivity", "AllAppsSettingsActivity"},
            {"PassengerHomeAllAppsSettingsActivity", "AllAppsSettingsActivity"}
    };

    private static Set<String> settingsScreens() throws IOException {
        Set<String> screens = new HashSet<>();
        Matcher matcher = Pattern.compile("android:name=\"\\.([A-Za-z0-9_.]+Activity)\"")
                .matcher(source("AndroidManifest.xml"));
        while (matcher.find()) screens.add(matcher.group(1));
        assertTrue(screens.containsAll(NOT_SETTINGS));
        screens.removeAll(NOT_SETTINGS);
        assertTrue(screens.containsAll(Arrays.asList("SettingsHubActivity", "MainActivity",
                "shade.SystemShadeSettingsActivity", "shade.SystemShadeEditorActivity",
                "drivemode.ui.AboutActivity", "drivemode.ui.MainActivity",
                "servicemode.AboutActivity", "servicemode.MainActivity")));
        return screens;
    }

    @Test public void everyManifestScreenInstallsTheHeaderAfterEveryContentReplacement() throws IOException {
        Set<String> screens = settingsScreens();
        for (String[] entry : INHERITED) {
            assertTrue(entry[0], screens.remove(entry[0]));
            String child = javaSource(entry[0]);
            assertTrue(entry[0], child.contains("extends " + entry[1]));
            assertTrue(entry[1], screens.contains(entry[1]));
            assertFalse(entry[0], child.contains("setContentView("));
        }
        for (String screen : screens) {
            String page = javaSource(screen);
            int contents = occurrences(page, "setContentView(");
            assertTrue(screen, contents > 0);
            assertEquals(screen + " needs a fixed header on every render path", contents,
                    occurrences(page, "SettingsBackNavigation.install("));
            assertTrue(screen, page.indexOf("setContentView(") < page.indexOf("SettingsBackNavigation.install("));
        }
    }

    @Test public void screensCannotReintroduceALocalBackButton() throws IOException {
        Pattern legacy = Pattern.compile("(?:button|smallButton|setText|setContentDescription|addButton)"
                + "\\(\\s*\"(?:[←‹]\\s*(?:Назад|Готово)?|Назад)\"\\s*[,)]");
        for (String screen : settingsScreens()) {
            String page = javaSource(screen);
            assertFalse(screen, page.contains("setNavigationOnClickListener("));
            assertFalse(screen, page.contains("applySafeTopInset("));
            assertFalse(screen, page.contains("normalizeBackControls("));
            assertFalse(screen, legacy.matcher(page).find());
        }
        for (String layout : Arrays.asList("activity_about", "activity_app_selection", "activity_presets",
                "section_general", "drive_selector_activity_main", "drive_selector_activity_about",
                "service_mode_activity_about", "service_mode_activity_main")) {
            String xml = source("res/layout/" + layout + ".xml");
            assertFalse(layout, xml.contains("@+id/backButton") || xml.contains("@+id/detailBackButton")
                    || xml.contains("app:navigationIcon=") || xml.contains("android:contentDescription=\"Назад\""));
        }
    }

    @Test public void iconHasAnAccessibleNameAndConsistentTouchTarget() throws IOException {
        String back = javaSource("settings.SettingsBackNavigation");
        assertTrue(back.contains("BACK_SIZE_DP = 52"));
        assertTrue(back.contains("back.setId(R.id.settings_back_button)"));
        assertTrue(back.contains("back.setContentDescription(\"Назад\")"));
        assertTrue(back.contains("back.setImageResource(R.drawable.ic_arrow_back)"));
        assertTrue(back.contains("header.addView(back, new LinearLayout.LayoutParams(side, side))"));
        assertTrue(back.contains("heading.setSingleLine(true)"));
        assertTrue(back.contains("TextUtils.TruncateAt.END"));
        assertTrue(back.contains("host.removeView(previous)"));
        assertTrue(back.contains("host.addView(header,"));
    }

    @Test public void fixedHeaderReservesSpaceOutsideEachFormAndTracksTheLiveOverlay() throws IOException {
        String back = javaSource("settings.SettingsBackNavigation");
        assertTrue(back.contains("Math.max(0, statusOverlayHeight() - systemTop)"));
        assertTrue(back.contains("host.getLocationInWindow(location)"));
        assertTrue(back.contains("margins(host.getChildAt(0), left, top + height, right, bottom)"));
        assertTrue(back.contains("header.postDelayed(updater[0], 750L)"));
        assertTrue(back.contains("onViewDetachedFromWindow"));
        assertTrue(back.contains("view.removeCallbacks(updater[0])"));
        assertTrue(javaSource("MainActivity").contains("SettingsBackNavigation.refreshInsets(this)"));
    }

    @Test public void backUsesTheActivityExitPathWhileHubOwnsItsHistory() throws IOException {
        String back = javaSource("settings.SettingsBackNavigation");
        assertTrue(back.contains("install(activity, content, title, activity::finish)"));
        assertTrue(back.contains("back.setOnClickListener(view -> onBack.run())"));
        for (String host : Arrays.asList("settings.SettingsActivity", "SettingsLauncherProfileActivity")) {
            assertTrue(host, javaSource(host).contains("settingsSession.requestFinish("));
        }
        String popup = javaSource("PopupSettingsActivity");
        assertTrue(popup.contains("selectedOverlayId == null ?"));
        assertTrue(popup.contains("selectedOverlay.name,"));
        assertTrue(popup.contains("this::finish);"));
        assertTrue(javaSource("SettingsHubActivity").contains("this::navigateBack"));
    }

    @Test public void pagingAndDialogNavigationRemainLocal() throws IOException {
        String pager = javaSource("SprutHubSettingsActivity");
        assertTrue(pager.contains("Предыдущая страница"));
        assertTrue(pager.contains("showCatalogPage(page.pageIndex() - 1)"));
        assertTrue(javaSource("ScenarioSettingsActivity").contains("setNegativeButton(\"Назад\""));
        assertTrue(javaSource("IntentScenarioSettingsActivity").contains("setNegativeButton(\"Назад\""));
    }

    private static int occurrences(String text, String token) {
        int result = 0;
        for (int offset = 0; (offset = text.indexOf(token, offset)) >= 0; offset += token.length()) result++;
        return result;
    }

    private static String javaSource(String className) throws IOException {
        return source("java/dezz/status/widget/" + className.replace('.', '/') + ".java");
    }

    private static String source(String relative) throws IOException {
        Path root = Paths.get("app", "src", "main", relative);
        Path path = Files.isRegularFile(root) ? root : Paths.get("src", "main", relative);
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }
}
