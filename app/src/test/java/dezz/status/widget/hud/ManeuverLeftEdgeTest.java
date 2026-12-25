/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.hud;

import android.app.Application;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.Signature;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.util.LruCache;

import dezz.status.widget.navigation.ManeuverCardDiagnostics;
import dezz.status.widget.navigation.StockManeuverCardState;
import dezz.status.widget.navigation.StockManeuverResources;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.util.ReflectionHelpers;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ManeuverLeftEdgeTest {
    private static void install(Application app, String name, int uid) {
        PackageInfo info = new PackageInfo();
        info.packageName = name;
        info.signatures = new Signature[]{new Signature("1234")};
        info.applicationInfo = new ApplicationInfo();
        info.applicationInfo.uid = uid;
        info.applicationInfo.packageName = name;
        Shadows.shadowOf(app.getPackageManager()).installPackage(info);
    }

    private static int left(Bitmap image, int color) {
        int first = image.getWidth();
        int[] pixels = new int[image.getWidth()*image.getHeight()];
        image.getPixels(pixels,0,image.getWidth(),0,0,image.getWidth(),image.getHeight());
        for (int i=0; i<pixels.length; ++i)
            if (Color.alpha(pixels[i]) >= 64 && (pixels[i] & 0xffffff) == (color & 0xffffff))
                first = Math.min(first, i % image.getWidth());
        assertTrue("missing row " + Integer.toHexString(color), first < image.getWidth());
        return first;
    }

    @Test public void transparentArrowDestinationAndExitShareVisibleStartOnBothDisplays() throws Exception {
        Application app = RuntimeEnvironment.getApplication();
        install(app, app.getPackageName(), 22101);
        install(app, "ru.yandex.yandexnavi", 22102);
        StockManeuverCardState card = StockManeuverCardState.parse("""
                {"schema":1,"routeEpoch":1,"generation":1,"revision":1,"visible":true,
                 "package":"ru.yandex.yandexnavi","main":{"imageVisible":true,
                 "image":"test_art","distance":"7 км"},
                 "signs":[{"kind":"Toponym","text":"Пример","bg":0,"color":-16711936}],
                 "auxiliary":{"kind":"EXIT","text":"2-й съезд"}}
                """, 1, true);
        assertTrue(card.hasMain());
        for (ManeuverCardDiagnostics.Target display : new ManeuverCardDiagnostics.Target[]{
                ManeuverCardDiagnostics.Target.HUD, ManeuverCardDiagnostics.Target.CLUSTER}) {
            StockManeuverCardRenderer renderer = new StockManeuverCardRenderer(app, display, false);
            StockManeuverResources resources = ReflectionHelpers.getField(renderer,"resources");
            resources.available("test_art"); // Initialize trusted package lookup before seeding the test asset.
            LruCache<String, Drawable> cache = ReflectionHelpers.getField(resources, "cache");
            Bitmap art = Bitmap.createBitmap(64,64,Bitmap.Config.ARGB_8888);
            Paint paint = new Paint();
            paint.setColor(Color.RED);
            new Canvas(art).drawRect(16,4,48,60,paint);
            cache.put("test_art", new BitmapDrawable(app.getResources(), art));
            assertTrue(renderer.available(card));
            for (int configured : new int[]{6, 0, 20}) {
            for (String position : new String[]{"LEFT","RIGHT","LEFT"}) {
                JSONObject options = new JSONObject().put("arrowLayout", position)
                        .put("arrowTextGapPx", configured).put("arrowAreaPercent", 45).put("auxiliaryColor",0)
                        .put("auxiliaryTextColor",Color.BLUE).put("roadBadgeFontSizeSp",28)
                        .put("auxiliaryFontSizeSp",28).put("distanceFontSizeSp",48);
                Bitmap out = Bitmap.createBitmap(460,210,Bitmap.Config.ARGB_8888);
                renderer.draw(new Canvas(out), card, new RectF(24,10,436,200), options, 1,
                        48, 600, Color.WHITE, Color.WHITE);
                if ("LEFT".equals(position)) assertEquals(24, left(out,Color.RED), 1);
                else assertTrue(left(out,Color.RED) > 240);
                assertEquals(24, left(out,Color.GREEN), 1);
                assertEquals(24, left(out,Color.BLUE), 1);
                int last = 0;
                int before = "LEFT".equals(position) ? Color.RED : Color.WHITE;
                int after = before == Color.RED ? Color.WHITE : Color.RED;
                for (int y = 10; y < 70; y++) {
                    for (int x = 24; x < 436; x++) {
                        int px = out.getPixel(x, y);
                        if (Color.alpha(px) >= 64 && (px & 0xffffff) == (before & 0xffffff))
                            last = Math.max(last, x);
                    }
                }
                int gap = left(out, after) - last - 1;
                assertTrue("gap=" + gap + ", side=" + position,
                        gap >= configured - 1 && gap <= configured + 6);
                out.recycle();
            }
            }
        }
    }
}
