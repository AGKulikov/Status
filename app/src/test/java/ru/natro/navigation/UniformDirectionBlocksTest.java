/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.ShapeDrawable;
import android.graphics.drawable.shapes.RectShape;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;
import com.yandex.mapkit.styling.automotivenavigation.balloons.DirectionSignView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class UniformDirectionBlocksTest {
    static final class Factory {
        final Palette textColor = new Palette();
    }

    static final class Palette {
        public int get(boolean night) { return night ? Color.WHITE : Color.BLACK; }
    }

    private static ShapeDrawable fill(View view, int color) {
        ShapeDrawable block = new ShapeDrawable(new RectShape());
        block.getPaint().setColor(color);
        block.setPadding(4, 1, 4, 1);
        view.setBackground(block);
        block.setBounds(0, 0, 12, 12);
        return block;
    }

    private static int painted(View view, int base) {
        Bitmap bitmap = Bitmap.createBitmap(12, 12, Bitmap.Config.ARGB_8888);
        bitmap.eraseColor(base);
        view.getBackground().draw(new Canvas(bitmap));
        return bitmap.getPixel(6, 6);
    }

    @Test public void multiPartMapLabelsKeepOneBackingAndNativeInsets() {
        Application app = RuntimeEnvironment.getApplication();
        LaneGuidanceAppearance style = new LaneGuidanceAppearance(new NavigationMapProfile());
        for (boolean night : new boolean[]{false, true}) {
            int base = night ? 0x99000000 : Color.WHITE;
            FrameLayout root = new FrameLayout(app);
            DirectionSignView sign = new DirectionSignView(app);
            TextView road = new TextView(app), street = new TextView(app);
            road.setText("М5");
            street.setText("Новорязанское шоссе");
            ImageView icon = new ImageView(app), lane = new ImageView(app);
            root.addView(lane);
            root.addView(sign);
            sign.addView(road);
            sign.addView(street);
            sign.addView(icon);
            ShapeDrawable original = fill(road, Color.BLUE);
            int padding = road.getPaddingLeft();
            fill(street, Color.GREEN);
            fill(icon, Color.YELLOW);
            fill(lane, Color.RED);
            assertEquals(Color.BLUE, painted(road, base));
            style.configureDirectionBlocks(root, new Factory(), night);
            assertSame(original, road.getBackground());
            assertEquals(padding, road.getPaddingLeft());
            assertEquals("М5", road.getText().toString());
            assertEquals("Новорязанское шоссе", street.getText().toString());
            assertEquals(night ? Color.WHITE : Color.BLACK, road.getCurrentTextColor());
            assertEquals(road.getCurrentTextColor(), street.getCurrentTextColor());
            for (View item : new View[]{road, street, icon}) assertEquals(base, painted(item, base));
            assertEquals(Color.RED, painted(lane, base));
        }
    }
}
