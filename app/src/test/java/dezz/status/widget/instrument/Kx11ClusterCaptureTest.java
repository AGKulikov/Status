/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.instrument;

import android.app.Application;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.hardware.display.DisplayManager;
import android.view.View;
import dezz.status.widget.car.CarIntegration;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.car.NoCarIntegration;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowDisplayManager;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

/** Camera for the API 28 DIM Canvas. The transparent map slot receives the synthetic route later. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class, qualifiers="w1920dp-h720dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public final class Kx11ClusterCaptureTest {
    private static final int W = 1920, H = 720;

    private static InstrumentPanelConfig benchLayout() throws Exception {
        InstrumentPanelConfig config = InstrumentPanelPreset.SLATE_HORIZON.create();
        for (InstrumentElementConfig e : config.elements) {
            // Samples represent settled telemetry. Retain the renderer but skip needle interpolation.
            e.responseMillis = 0;
            if (e.type == InstrumentElementType.NAVIGATION_INFO) e.enabled = false;
            if (e.type == InstrumentElementType.ANALOG_TACHOMETER) e.options.put("showValue", true);
            if (e.type == InstrumentElementType.NAV_MAP) {
                assertArrayEquals(new int[]{6,1,36,16}, new int[]{e.x,e.y,e.width,e.height});
            }
        }
        InstrumentElementConfig gear = new InstrumentElementConfig("bench_gear",
                InstrumentElementType.GEAR, config.defaultStyle);
        gear.x = 5;
        gear.y = 14;
        gear.width = 5;
        gear.height = 3;
        gear.zIndex = 10;
        gear.options.put("showFace", false);
        config.elements.add(gear);
        config.normalize();
        return config;
    }

    @Test public void telemetryFramesOnDisplayTwo() throws Exception {
        Application app = RuntimeEnvironment.getApplication();
        ReflectionHelpers.setStaticField(CarIntegrations.class, "instance", new NoCarIntegration());
        assertEquals(1, ShadowDisplayManager.addDisplay("w1920dp-h720dp-land-mdpi"));
        assertEquals(2, ShadowDisplayManager.addDisplay("w960dp-h540dp-land-xhdpi"));
        Context dim = app.createDisplayContext(app.getSystemService(DisplayManager.class).getDisplay(2));
        InstrumentClusterView view = new InstrumentClusterView(dim, benchLayout(), false, null);
        view.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY),
                     View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
        view.layout(0,0,W,H);
        // Only model visibility. No Activity, vendor subscription or background services are started.
        ReflectionHelpers.setField(view, "attached", true);
        ReflectionHelpers.setField(view, "windowVisible", true);
        CarIntegration.RealtimeTelemetryListener listener =
                ReflectionHelpers.getField(InstrumentTelemetryRepository.get(dim), "listener");
        InstrumentTelemetryRepository.Frame sample = ReflectionHelpers.getField(view, "frame");
        String out = System.getenv("KX11_FRAMES");
        Path directory = out == null ? null : Files.createDirectories(Path.of(out, "dim"));
        List<String> lines = directory == null ? List.of("0,0,0,650,0", "1,20,42,630,0")
                : Files.readAllLines(Path.of(out, "route.csv"));
        assertFalse(lines.isEmpty());
        Set<Integer> ids = new HashSet<>();
        Bitmap bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        long time = 0;
        for (String line : lines) {
            String[] row = line.trim().split(",");
            assertEquals(5,row.length);
            int id = Integer.parseInt(row[0]);
            int metres = Integer.parseInt(row[1]);
            int speed = Integer.parseInt(row[2]);
            assertTrue(id >= 0 && ids.add(id) && speed >= 0 && speed <= 260);
            // Synthetic transmission and RPM, not ECU measurements.
            int ratio = Math.min(8, 1 + speed / 13);
            int gear = speed == 0 && (metres == 0 || metres == 5000) ? 2097712 : 2097664 + ratio;
            float rpm = speed == 0 ? 780 : 970 + speed * 85f / ratio;
            time = 100_000_000L + Math.round(id*4_000_000_000.0/3.0);
            listener.onRealtimeTelemetry("ISensor.speed", speed / 3.72f, time);
            listener.onRealtimeTelemetry("ISensor.gear", gear, time);
            listener.onRealtimeTelemetry("ISensor.rpm", rpm, time);
            view.doFrame(time);
            assertEquals(speed, sample.speed, .01f);
            assertEquals(gear, sample.gear, .01f);
            assertEquals(rpm, sample.rpm, .01f);
            bitmap.eraseColor(Color.TRANSPARENT);
            view.draw(canvas);
            assertEquals("map aperture", 0, Color.alpha(bitmap.getPixel(960,360)));
            assertEquals("panel surround", 255, Color.alpha(bitmap.getPixel(8,8)));
            if (directory != null) {
                try (FileOutputStream stream = new FileOutputStream(directory.resolve(id + ".png").toFile())) {
                    assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,stream));
                }
            }
        }
        bitmap.recycle();
    }
}
