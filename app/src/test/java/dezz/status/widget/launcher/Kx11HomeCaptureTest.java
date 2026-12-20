/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.launcher;

import android.app.Application;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.hardware.display.DisplayManager;
import android.os.Looper;
import android.view.Display;
import android.view.View;
import android.view.ViewGroup;
import dezz.status.widget.LauncherActivity;
import dezz.status.widget.LauncherHomeSurface;
import dezz.status.widget.Preferences;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.car.NoCarIntegration;
import java.io.File;
import java.io.FileOutputStream;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.LooperMode;
import org.robolectric.shadows.ShadowChoreographer;
import org.robolectric.shadows.ShadowDisplayManager;
import org.robolectric.shadows.ShadowSettings;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

/** Native-canvas HOME captures. Separate fresh test profiles, never a device backup. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class, qualifiers="ru-rRU-w1760dp-h720dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public class Kx11HomeCaptureTest {
    private static final class Owner implements PassengerHomeWindow.Owner {
        public void recreate(PassengerHomeWindow window) {}
        public void closed(PassengerHomeWindow window) {}
        public void launchedExternal(PassengerHomeWindow window) {}
        public void displayInvalidated(PassengerHomeWindow window) {}
    }

    private static void layout(View root, int width) {
        root.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, width, 720);
    }

    private static void capture(View root, int width, String name) throws Exception {
        layout(root, width);
        Bitmap bitmap = Bitmap.createBitmap(width, 720, Bitmap.Config.ARGB_8888);
        try {
            root.draw(new Canvas(bitmap));
            assertTrue("empty HOME surface", (bitmap.getPixel(3, 3) >>> 24) != 0);
            String folder = System.getenv("KX11_FRAMES");
            if (folder != null && !folder.isEmpty()) {
                try (FileOutputStream out = new FileOutputStream(new File(folder, name))) {
                    assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out));
                }
            }
        } finally {
            bitmap.recycle();
        }
    }

    private static void prepare(LauncherHomeSurface surface, int width) throws Exception {
        View root = ReflectionHelpers.getField(surface, "launcherRoot");
        ExecutorService worker = ReflectionHelpers.getField(surface, "launcherWorker");
        ViewGroup workspace = ReflectionHelpers.getField(surface, "workspace");
        String label = surface.isPassengerLauncherProfile() ? "passenger" : "driver";
        layout(root, width);
        // A synchronous idle() cannot cross ViewRootImpl's traversal barrier without
        // vsync. Drive actual frame callbacks and drain the single worker in between.
        // The first draw can precede attach on a manually measured Presentation.
        ReflectionHelpers.callInstanceMethod(root.getViewTreeObserver(), "dispatchOnDraw");
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16));
        for (int i=0; i<24; i++) {
            worker.submit(() -> {}).get(10, TimeUnit.SECONDS);
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(32));
            layout(root, width);
            ReflectionHelpers.callInstanceMethod(surface, "applyPendingLauncherBootstrapAfterFirstDraw");
            if ((boolean) ReflectionHelpers.getField(surface, "panelsInitialized")) {
                Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(64));
                layout(root, width);
                break;
            }
        }
        StringBuilder state = new StringBuilder(label + " HOME " + workspace.getWidth() + "x" + workspace.getHeight());
        for (String key : new String[]{"activityStarted","launcherFirstDrawCompleted","launcherBootstrapReady",
                "panelsInitializing","panelGeometryReady","panelInitializationStage","panelsInitialized"}) {
            Object value = ReflectionHelpers.getField(surface, key);
            state.append(" ").append(key).append("=").append(value);
        }
        assertTrue(state.toString(), (boolean) ReflectionHelpers.getField(surface, "panelsInitialized"));
        assertTrue("No HOME panels " + state, workspace.getChildCount()>0);
    }

    @Test public void bothHomeWindowsInOneSession() throws Exception {
        Application app = RuntimeEnvironment.getApplication();
        ShadowChoreographer.setPaused(true);
        ReflectionHelpers.setStaticField(CarIntegrations.class, "instance", new NoCarIntegration());
        ShadowSettings.setCanDrawOverlays(true);
        assertEquals(1, ShadowDisplayManager.addDisplay("w1920dp-h720dp-land-mdpi"));
        assertEquals(2, ShadowDisplayManager.addDisplay("w960dp-h540dp-land-xhdpi"));
        assertEquals(3, ShadowDisplayManager.addDisplay("w1920dp-h720dp-land-mdpi"));
        Display passenger = app.getSystemService(DisplayManager.class).getDisplay(3);
        Preferences prefs = new Preferences(app);
        prefs.launcherHideTopBarsOnHome.set(true);
        LauncherLayoutStore saved = new LauncherLayoutStore(prefs);
        saved.load(1760, 720);
        saved.put(LauncherLayoutStore.CLOCK, new LauncherLayoutStore.Geometry(1220, 16, 510, 155));
        saved.put(LauncherLayoutStore.ACTIONS, new LauncherLayoutStore.Geometry(1220, 186, 510, 235));
        saved.put(LauncherLayoutStore.MEDIA, new LauncherLayoutStore.Geometry(1220, 442, 510, 235));
        Preferences passPrefs = Preferences.forPassengerLauncher(app);
        passPrefs.launcherBackgroundColor.set("#122C36");
        passPrefs.launcherClimateVisible.set(true);
        try (ActivityController<LauncherActivity> controller = Robolectric.buildActivity(LauncherActivity.class)) {
            LauncherActivity main = controller.setup().get();
            LauncherHomeSurface driver = ReflectionHelpers.getField(main, "surface");
            View driverRoot = ReflectionHelpers.getField(driver, "launcherRoot");
            capture(driverRoot, 1760, "main-shell.png");
            prepare(driver, 1760);
            PassengerHomeWindow pass = new PassengerHomeWindow(app, passenger,
                    new Intent(Intent.ACTION_MAIN), null, new Owner());
            try {
                pass.show();
                LauncherHomeSurface rider = ReflectionHelpers.getField(pass, "surface");
                View riderRoot = ReflectionHelpers.getField(rider, "launcherRoot");
                assertEquals(0, main.getWindowManager().getDefaultDisplay().getDisplayId());
                assertEquals(3, pass.windowManager().getDefaultDisplay().getDisplayId());
                assertFalse(driver.isPassengerLauncherProfile());
                assertTrue(rider.isPassengerLauncherProfile());
                prepare(rider, 1920);
                capture(driverRoot, 1760, "main.png");
                capture(riderRoot, 1920, "passenger.png");
                assertFalse(main.isFinishing());
                assertTrue(pass.isShowing());
            } finally {
                pass.dismiss();
            }
        }
    }
}
