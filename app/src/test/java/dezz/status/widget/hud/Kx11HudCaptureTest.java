// SPDX-License-Identifier: GPL-3.0-or-later
package dezz.status.widget.hud;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import dezz.status.widget.car.CarIntegrations;
import dezz.status.widget.car.NoCarIntegration;
import dezz.status.widget.navigation.NavigationSnapshotV2;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.util.ReflectionHelpers;
import static org.junit.Assert.*;

/** Synthetic route inputs and original test symbols. The live 728x190 Natro view renders each frame. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class, qualifiers="ru-rRU-w1760dp-h720dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class Kx11HudCaptureTest {
    private static HudElementConfig add(HudPanelConfig panel, HudElementType type,
                                         int x, int y, int w, int h, int size) {
        HudElementConfig item = HudElementConfig.create(type, 1, panel.gridColumns, panel.gridRows);
        item.x=x; item.y=y; item.width=w; item.height=h; item.fontSizeSp=size;
        panel.elements.add(item);
        return item;
    }

    // Artwork supplied at the same input boundary as a real maneuver bitmap.
    private static Bitmap symbol(int direction) {
        Bitmap image = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(image);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(Color.WHITE);
        p.setStrokeWidth(15);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStyle(Paint.Style.STROKE);
        Path path = new Path();
        if (direction == 2) {
            c.drawLine(28, 18, 28, 112, p);
            p.setStyle(Paint.Style.FILL);
            for (int i=0; i<4; i++) for (int j=0; j<3; j++)
                if ((i+j)%2 == 0) c.drawRect(35+i*20,15+j*20,55+i*20,35+j*20,p);
        } else if (direction == 0) {
            path.moveTo(64,111); path.lineTo(64,18);
            path.moveTo(30,50); path.lineTo(64,16); path.lineTo(98,50);
            c.drawPath(path,p);
        } else {
            if (direction < 0) c.scale(-1, 1, 64, 64);
            path.moveTo(26,110); path.lineTo(26,76);
            path.quadTo(26,46,56,46); path.lineTo(106,46);
            path.moveTo(78,17); path.lineTo(108,46); path.lineTo(78,75);
            c.drawPath(path,p);
        }
        return image;
    }

    @Test public void capturesLiveHudWithIndependentMapSpace() throws Exception {
        Application app = RuntimeEnvironment.getApplication();
        Object previous = ReflectionHelpers.getStaticField(CarIntegrations.class,"instance");
        ReflectionHelpers.setStaticField(CarIntegrations.class,"instance", new NoCarIntegration());
        try {
            HudPanelConfig panel = new HudPanelConfig();
            panel.gridColumns=104; panel.gridRows=38; // 7x5 physical pixels per cell
            HudElementConfig speed = add(panel,HudElementType.NAV_SPEED,0,4,19,20,82);
            speed.fontWeight=700;
            HudElementConfig unit = add(panel,HudElementType.CUSTOM_TEXT,0,23,19,9,30);
            unit.options.put("customText","км/ч");
            unit.textColor="#FFB6C9DA";
            HudElementConfig card = add(panel,HudElementType.NAV_COMBINED,20,4,42,30,48);
            card.options.put("distanceFontSizeSp",48).put("directionFontSizeSp",32)
                .put("distanceAreaPercent",62).put("arrowAreaPercent",35)
                .put("cardPaddingPx",11).put("cardCornerRadiusPx",20)
                .put("cardOpacityPercent",100).put("textRowGapPx",2);
            panel.normalize();
            // Render the unit as a separate HUD element at its own font size.
            speed.unit = " ";
            HudRuntimeData data = new HudRuntimeData(app,panel,()->{});
            HudCanvasView view = new HudCanvasView(app,panel,data,false,null,true);
            view.measure(View.MeasureSpec.makeMeasureSpec(728,View.MeasureSpec.EXACTLY),
                         View.MeasureSpec.makeMeasureSpec(190,View.MeasureSpec.EXACTLY));
            view.layout(0,0,728,190);
            String root = System.getenv("KX11_FRAMES");
            File out = root == null ? null : new File(root,"hud");
            if (out != null) Files.createDirectories(out.toPath());
            List<String> rows = root == null ? List.of("0,0,0,780,1","1,760,36,20,-1","2,5000,0,0,2")
                    : Files.readAllLines(new File(root,"route.csv").toPath());
            assertFalse(rows.isEmpty());
            Bitmap buffer = Bitmap.createBitmap(728,190,Bitmap.Config.ARGB_8888);
            Canvas canvas = new Canvas(buffer);
            Bitmap[] symbols = {symbol(-1),symbol(0),symbol(1),symbol(2)};
            String[] labels = {"Налево","Прямо","Направо","Финиш"};
            String[] types = {"LEFT", "STRAIGHT", "RIGHT", "FINISH"};
            HudNavigationState state = null;
            int[] pixels = new int[728*190];
            for (String row : rows) {
                int[] v = Arrays.stream(row.trim().split(",")).mapToInt(Integer::parseInt).toArray();
                assertEquals(5,v.length);
                int i=v[0], travelled=v[1], kmh=v[2], turn=v[3], which=v[4]+1;
                int left = 5000-travelled;
                NavigationSnapshotV2 snapshot = new NavigationSnapshotV2(
                        i+1L,1,1000L+Math.round(i*4000.0/3.0),true,0,0,0,kmh,
                        types[which],labels[which],"","","Финиш",turn,
                        5000,left,left/12,-1,-1,-1,-1,-1,"[]","[]",
                        "bench:"+types[which]+":"+(travelled+turn),labels[which],"[]","","","",-1);
                state = HudNavigationState.fromBridge(snapshot,null,state,symbols[which]);
                ReflectionHelpers.setField(data,"navigation",state);
                assertEquals(kmh, state.speedKmh, 0.0);
                assertTrue(data.navigationElementAvailable(card));
                buffer.eraseColor(Color.TRANSPARENT);
                view.draw(canvas);
                buffer.getPixels(pixels,0,728,0,0,728,190);
                int speedInk=0, signInk=0, distanceInk=0;
                for (int n=0; n<pixels.length; n++) {
                    int x=n%728, y=n/728;
                    if (x>=448 && pixels[n]!=0) fail("HUD overlapped map at x="+x);
                    if (Color.alpha(pixels[n])<100 || Color.red(pixels[n])<190) continue;
                    if (x<133 && y<113) speedInk++;
                    if (x>150 && x<240 && y<108) signInk++;
                    if (x>250 && x<430 && y<108) distanceInk++;
                }
                assertTrue("Empty HUD speed at "+i,speedInk>10);
                assertTrue("Empty HUD symbol at "+i,signInk>10);
                assertTrue("Empty HUD distance at "+i,distanceInk>10);
                if (out!=null) try(FileOutputStream stream = new FileOutputStream(new File(out,i+".png"))) {
                    assertTrue(buffer.compress(Bitmap.CompressFormat.PNG,100,stream));
                }
            }
        } finally {
            ReflectionHelpers.setStaticField(CarIntegrations.class,"instance",previous);
        }
    }
}
