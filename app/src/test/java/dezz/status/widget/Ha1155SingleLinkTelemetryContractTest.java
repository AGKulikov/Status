/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import org.junit.Test;

import dezz.status.widget.driver.DriverControlSpacingPolicy;
import dezz.status.widget.settings.SettingsNumericRange;

/** Retained driver-control and popup-rendering coverage. */
public final class Ha1155SingleLinkTelemetryContractTest {
    @Test public void driverControlInsetsAreInsideNaturalHeightButtons() throws Exception {
        String overlay = source("driver/DriverPanelOverlayController.java");
        String settings = source("DriverPanelSettingsActivity.java");
        assertTrue(overlay.contains("button.setPadding(button.getPaddingLeft(), internalTop"));
        assertTrue(overlay.contains("itemParams.setMargins(4, 0, 4, 0)"));
        assertTrue(overlay.contains("ViewGroup.LayoutParams.WRAP_CONTENT"));
        assertTrue(overlay.contains("DriverControlSpacingPolicy.resolve("));
        String slider = between(settings, "private void buttonGapSlider(", "private void spacingSlider(");
        assertTrue(slider.contains("Внутренний отступ сверху"));
        assertTrue(slider.contains("Внутренний отступ снизу"));
        // The common value control now renders Auto instead of repeating it in both labels.
        assertTrue(slider.contains("SettingsSeekBar(this, -1, 1, \" px\").firstValue(\"Авто\")"));
        assertTrue(slider.contains("seek.setMax(81)"));
        assertTrue(slider.contains("seek.setProgress(current + 1)"));
        assertTrue(slider.contains("selected = progress - 1"));
        assertTrue(slider.contains("shortcut.gapBeforePx = selected"));
        assertTrue(slider.contains("shortcut.gapAfterPx = selected"));
        SettingsNumericRange range = new SettingsNumericRange(-1, 1, 81);
        int auto = (int) range.value(0);
        int zero = (int) range.value(range.progress("0"));
        assertEquals(-1, auto);
        assertEquals(0, zero);
        DriverControlSpacingPolicy.Layout layout = DriverControlSpacingPolicy.resolve(
                120, new int[]{40}, new int[]{auto}, new int[]{auto});
        assertEquals(40, layout.topPadding[0]);
        assertEquals(40, layout.bottomPadding[0]);
        layout = DriverControlSpacingPolicy.resolve(120, new int[]{40}, new int[]{zero}, new int[]{auto});
        assertEquals(0, layout.topPadding[0]);
        assertEquals(80, layout.bottomPadding[0]);
        assertTrue(settings.contains("DriverControlSpacingPolicy.resolve("));
        assertFalse(settings.contains("boolean compactSpacing"));
    }

    @Test public void popupRefreshUsesFrameSafeDoubleBufferInsteadOfBlinking() throws Exception {
        String popup = source("popup/PopupOverlayController.java");
        String render = between(popup, "private void renderItems()",
                "/**\n     * Adds launcher-style edit chrome");
        assertFalse(render.contains("detachRootImmediately();"));
        assertTrue(render.contains("retireOlderRootsAfterFirstDraw(root)"));
        assertTrue(popup.contains("addOnPreDrawListener"));
        assertTrue(popup.contains("attachedRoots.add(root)"));
    }

    private static String source(String relative) throws Exception {
        Path root = Paths.get("app", "src", "main", "java", "dezz", "status", "widget")
                .resolve(relative);
        Path app = Paths.get("src", "main", "java", "dezz", "status", "widget")
                .resolve(relative);
        Path file = Files.isRegularFile(root) ? root : app;
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    }

    private static String between(String source, String start, String end) {
        int from = source.indexOf(start);
        int to = source.indexOf(end, from + Math.max(1, start.length()));
        assertTrue("Missing section start: " + start, from >= 0);
        assertTrue("Missing section end: " + end, to > from);
        return source.substring(from, to);
    }
}
