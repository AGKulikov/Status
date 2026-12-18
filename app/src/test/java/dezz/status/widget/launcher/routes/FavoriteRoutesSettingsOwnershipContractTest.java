/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package dezz.status.widget.launcher.routes;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** The favorites detail editor must not duplicate canonical navigation-panel settings. */
public final class FavoriteRoutesSettingsOwnershipContractTest {
    @Test
    public void favoritesOwnRoutesColumnsAndAppearanceAndLinkToSharedGeometry() throws IOException {
        String source = source("dezz/status/widget/FavoriteRoutesSettingsActivity.java");
        String panel = source("dezz/status/widget/NavigationPanelSettingsActivity.java");

        assertFalse(source.contains("launcherNavigationVisible"));
        assertFalse(source.contains("launcherFavoriteRoutesVisible"));
        assertTrue(source.contains("launcherFavoriteRoutesColumns"));
        assertTrue(source.contains("addColorField"));
        // Both states of the shared HOME tile use the navigation panel's geometry.
        assertFalse(source.contains("LauncherActivity.EXTRA_EDIT_MODE"));
        assertTrue(source.contains("Положение блока в настройках навигации"));
        assertTrue(source.contains("new Intent(this, NavigationPanelSettingsActivity.class)"));
        assertTrue(source.contains("putExtra(NavigationPanelSettingsActivity.EXTRA_POSITION, true)"));
        assertTrue(panel.contains("getIntent().getBooleanExtra(EXTRA_POSITION, false)"));
        assertTrue(panel.contains("SettingsEditorLayout.showField(placement)"));
        assertTrue(panel.contains("Размер и положение блока на главном экране"));
        assertTrue(panel.contains("putExtra(LauncherActivity.EXTRA_EDIT_MODE, true)"));
    }

    private static String source(String relative) throws IOException {
        Path fromRoot = Paths.get("app", "src", "main", "java").resolve(relative);
        Path fromApp = Paths.get("src", "main", "java").resolve(relative);
        Path file = Files.isRegularFile(fromRoot) ? fromRoot : fromApp;
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }
}
