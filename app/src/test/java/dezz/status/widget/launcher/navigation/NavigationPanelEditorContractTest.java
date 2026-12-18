/*
 * Copyright © 2025-2026 Dezz (https://github.com/DezzK)
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package dezz.status.widget.launcher.navigation;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Source-level guard for the real-HOME editing and stale-bitmap lifecycle contract. */
public final class NavigationPanelEditorContractTest {
    @Test public void launcherUsesActualNavigationRectangleAndGenericOverlay()
            throws IOException {
        String launcher = source("dezz/status/widget/LauncherHomeSurface.java");
        assertTrue(launcher.contains("new PanelGridLayout(this)"));
        assertTrue(launcher.contains("new PanelContentEditOverlay(this)"));
        assertTrue(launcher.contains("EXTRA_EDIT_NAVIGATION_CONTENT"));
        assertTrue(launcher.contains("navigationContentEditOverlay.setEditing(enabled)"));
        assertTrue(launcher.contains(
                "if (enabled && editMode) setEditMode(false)"));
        assertTrue(launcher.contains("if (!navigationContentEditMode)"));
    }

    @Test public void maneuverAndLaneBitmapsAreRenderedAndClearedSeparately()
            throws IOException {
        String launcher = source("dezz/status/widget/LauncherHomeSurface.java");
        assertTrue(launcher.contains("showNavigationImage(navigationManeuverImage"));
        assertTrue(launcher.contains("showNavigationImage(navigationLanesImage"));
        assertTrue(launcher.contains("hideNavigationImage(navigationManeuverImage)"));
        assertTrue(launcher.contains("hideNavigationImage(navigationLanesImage)"));
        assertTrue(launcher.contains("clearNavigationRouteViews()"));
    }

    @Test public void liveModulesRequireTheirOwnCurrentPayload() throws IOException {
        String launcher = source("dezz/status/widget/LauncherHomeSurface.java");
        assertTrue(launcher.contains("hasVisibleNavigationData(state)"));
        assertTrue(launcher.contains("hasTrafficLightData(state)"));
        assertTrue(launcher.contains("validTrafficSignal"));
        assertTrue(launcher.contains("state.available && !state.arrival.isEmpty()"));
        assertTrue(launcher.contains("&& !state.turnDistance.isEmpty()"));
        assertTrue(launcher.contains("navigationManeuverDistance.setText(state.turnDistance)"));
        assertTrue(launcher.contains("joinNavigationText(state.distance, state.duration)"));
        assertTrue(launcher.contains("default: return;"));
    }

    @Test public void directBridgeOutranksLegacyAndExpiresWithoutPolling() throws IOException {
        String launcher = source("dezz/status/widget/LauncherHomeSurface.java");
        String endpoint = source("dezz/status/widget/navigation/"
                + "NavigationHudEndpointService.java");
        assertTrue(launcher.contains("NavigationBridgeStateStore.snapshot()"));
        assertTrue(launcher.contains("NavigationBridgeStateStore.sessionId()"));
        assertTrue(launcher.contains("NavigationDataRepository.emptyDirectSnapshot()"));
        assertTrue(launcher.contains("DIRECT_NAVIGATION_FRESH_MS = 3_000L"));
        assertTrue(launcher.contains("scheduleDirectNavigationExpiry"));
        assertTrue(launcher.contains("!directNavigationSourceActive && state.routeActive"));
        assertTrue(endpoint.contains("NavigationDataRepository.clear(this)"));
    }

    @Test public void bothHomeEditorsShareAllLiveSafeEdges() throws IOException {
        String launcher = source("dezz/status/widget/LauncherHomeSurface.java");
        assertTrue(launcher.contains("LauncherSafeAreaResolver.resolveInsets"));
        assertTrue(launcher.contains("applySafeMargins(workspace, safe)"));
        assertTrue(launcher.contains("applySafeMargins(editorGrid, safe)"));
        assertTrue(launcher.contains("doneParams.topMargin = safe.top + dp(12)"));
        assertTrue(launcher.contains("navigationUiHandler.post(safeAreaRefresh)"));
    }

    @Test public void gridSeparatesPanelAndElementPlacement() throws IOException {
        String settings = source("dezz/status/widget/NavigationPanelSettingsActivity.java");
        assertTrue(settings.contains("Расставить элементы на главном экране"));
        assertTrue(settings.contains("Размер и положение блока на главном экране"));
        assertTrue(settings.indexOf("Показывать навигацию") < settings.indexOf("Избранные маршруты"));
        assertTrue(settings.contains("EXTRA_EDIT_NAVIGATION_CONTENT"));
        assertTrue(settings.contains("previewGrid = new PanelGridLayout(this)"));
        assertTrue(settings.contains("previewOverlay = new PanelContentEditOverlay(this)"));
        assertTrue(settings.contains("previewOverlay.setEditing(true)"));
        assertTrue(settings.contains("config.setPlacement(id, column, row, columnSpan, rowSpan)"));
        assertTrue(settings.contains("store.save(config)"));
        assertTrue(settings.contains("\"Столбец\""));
        assertTrue(settings.contains("\"Ширина\""));
        assertTrue(settings.contains("\"Высота\""));
        assertTrue(settings.contains("\"Масштаб\""));
    }

    private static String source(String relative) throws IOException {
        Path fromRoot = Paths.get("app", "src", "main", "java").resolve(relative);
        Path fromApp = Paths.get("src", "main", "java").resolve(relative);
        Path file = Files.isRegularFile(fromRoot) ? fromRoot : fromApp;
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }
}
