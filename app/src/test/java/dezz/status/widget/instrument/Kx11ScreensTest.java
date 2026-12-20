/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.instrument;

import android.app.Application;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Point;
import android.hardware.display.DisplayManager;
import android.os.Bundle;
import android.view.Display;
import android.view.View;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.car.NoCarIntegration;
import dezz.status.widget.hud.*;
import dezz.status.widget.launcher.PassengerHomeLauncher;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDisplayManager;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

/** API 28. Simulated displays, real Natro routing and native software Canvas. No car I/O. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class, qualifiers="w1920dp-h720dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Kx11ScreensTest {
    private Application app;
    private DisplayManager displays;
    private HudPanelConfig hud;

    @Before public void boot() {
        app = RuntimeEnvironment.getApplication();
        ReflectionHelpers.setStaticField(CarIntegrations.class, "instance", new NoCarIntegration());
        displays = app.getSystemService(DisplayManager.class);
        // Set pixel sizes explicitly. Frequency, touch and OEM composition are outside this model.
        assertEquals(1, ShadowDisplayManager.addDisplay("w1920dp-h720dp-land-mdpi"));
        assertEquals(2, ShadowDisplayManager.addDisplay("w960dp-h540dp-land-xhdpi"));
        assertEquals(3, ShadowDisplayManager.addDisplay("w1920dp-h720dp-land-mdpi"));
        int[] densities = {160, 213, 320, 160};
        for (int i=0; i<4; i++) {
            Display display = displays.getDisplay(i);
            Shadows.shadowOf(display).setDensityDpi(densities[i]);
            Point size = new Point();
            display.getRealSize(size);
            assertEquals("display " + i, new Point(1920, i==2 ? 1080 : 720), size);
        }
        hud = HudPanelConfig.defaults();
        hud.displayId = 3;
        hud.displayUniqueId = "local:3"; // stale imported profile must not redirect HUD
    }

    @Test public void independentRoutesOnOneBoot() {
        class Caller extends ContextWrapper {
            Bundle launch;
            Caller(Context context) { super(context); }
            @Override public void startActivities(Intent[] intents, Bundle options) {
                assertEquals(1, intents.length);
                assertEquals(InstrumentPanelActivity.class.getName(), intents[0].getComponent().getClassName());
                launch = options;
            }
        }
        Caller caller = new Caller(app);
        InstrumentPanelStore store = new InstrumentPanelStore(app);
        InstrumentPanelTaskLauncher.start(caller, store.load().displayId, store.issueLaunchToken());
        assertEquals(2, caller.launch.getInt("android.activity.launchDisplayId", -1));
        assertEquals(5, caller.launch.getInt("android.activity.windowingMode", -1));
        assertEquals(0, caller.launch.getInt("android.activity.SplitScreenShownPosition", -1));
        assertEquals(3, PassengerHomeLauncher.options(app, null).getInt("android.activity.launchDisplayId", -1));
        assertEquals(2, HudDisplaySelector.select(app, hud).id);
        assertThrows(IllegalArgumentException.class, () -> PassengerHomeLauncher.targetOptions(app, null, 2));
        assertEquals(0, PassengerHomeLauncher.targetOptions(app, null, 0).getInt("android.activity.launchDisplayId", -1));
    }

    @Test public void passengerSleepAndDimRemovalNeverRedirectHud() {
        Display passenger = displays.getDisplay(3);
        Shadows.shadowOf(passenger).setState(Display.STATE_OFF);
        assertThrows(IllegalStateException.class, () -> PassengerHomeLauncher.options(app, null));
        assertEquals(2, HudDisplaySelector.select(app, hud).id);
        Shadows.shadowOf(passenger).setState(Display.STATE_ON);
        ShadowDisplayManager.removeDisplay(2);
        assertNull(HudDisplaySelector.select(app, hud));
        assertTrue(PassengerHomeLauncher.available(app));
        assertEquals(3, PassengerHomeLauncher.options(app, null).getInt("android.activity.launchDisplayId", -1));
        ShadowDisplayManager.removeDisplay(3);
        assertFalse(PassengerHomeLauncher.available(app));
        assertNull(HudDisplaySelector.select(app, hud));
        assertTrue(displays.getDisplay(0).isValid());
    }

    private static void draw(View view, Bitmap target) {
        int w = target.getWidth(), h = target.getHeight();
        view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                     View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, w, h);
        view.draw(new Canvas(target));
    }

    @Test public void hudWritesOnlyItsPlaneOverLiveCluster() throws Exception {
        Context dim = app.createDisplayContext(displays.getDisplay(2));
        Bitmap cluster = Bitmap.createBitmap(1920, 720, Bitmap.Config.ARGB_8888);
        draw(new InstrumentClusterView(dim, InstrumentPanelConfig.defaults(), false, null), cluster);
        Bitmap frame = Bitmap.createBitmap(1920, 1080, Bitmap.Config.ARGB_8888);
        frame.eraseColor(0xff352037);
        new Canvas(frame).drawBitmap(cluster, 0f, 0f, null);
        int[] before = new int[1920*1080], after = new int[before.length];
        frame.getPixels(before, 0, 1920, 0, 0, 1920, 1080);
        int visible = 0;
        for (int i=0; i<1920*720; i++) if (before[i] != 0xff352037) visible++;
        assertTrue("empty cluster", visible > 1000);

        HudPanelConfig config = new HudPanelConfig();
        HudElementConfig fill = HudElementConfig.create(HudElementType.BACKDROP, 1,
                config.gridColumns, config.gridRows);
        fill.width = config.gridColumns;
        fill.height = config.gridRows;
        fill.backgroundColor = "#FF146F80";
        fill.backgroundOpacityPercent = 100;
        fill.cornerRadiusPx = 0;
        config.elements.add(fill);
        config.normalize();
        HudRuntimeData data = new HudRuntimeData(dim, config, () -> {});
        draw(new HudCanvasView(dim, config, data, false, null), frame);
        frame.getPixels(after, 0, 1920, 0, 0, 1920, 1080);
        int changed = 0;
        // Independent dump coordinates, never derive the oracle from the class under test.
        for (int i=0; i<after.length; i++) {
            if (before[i] == after[i]) continue;
            int x=i%1920, y=i/1920;
            if (x>=728 || y<720 || y>=910) fail("HUD overwrote " + x + "," + y);
            changed++;
        }
        assertEquals("full rectangular HUD test fill", 728*190, changed);
        String output = System.getenv("KX11_FRAMES");
        if (output != null) try (FileOutputStream stream = new FileOutputStream(new File(output,"display-2.png"))) {
            assertTrue(frame.compress(Bitmap.CompressFormat.PNG, 100, stream));
        }
    }
}
