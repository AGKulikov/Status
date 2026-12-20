/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;

import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.List;

/** A single coat of the balloon colour, even for a partially transparent map profile. */
final class UniformDirectionBlocks {
    private static final String SIGN =
            "com.yandex.mapkit.styling.automotivenavigation.balloons.DirectionSignView";

    interface Foreground { int resolve() throws Exception; }

    private UniformDirectionBlocks() {}

    static void apply(View root, Foreground foreground) throws Exception {
        if (!(root instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) root;
        if (!SIGN.equals(group.getClass().getName())) {
            for (int i = 0; i < group.getChildCount(); i++)
                apply(group.getChildAt(i), foreground);
            return;
        }
        // The native factory can fit fewer visible children than the model contains.
        // All items are rebuilt by setItems() when the factory changes maneuvers.
        int count = group.getChildCount();
        if (count == 0) return;
        if (count == 1) {
            Object items = group.getClass().getMethod("getItems").invoke(group);
            if (!(items instanceof List) || ((List<?>) items).size() < 2) return;
        }
        for (int i = 0; i < count; i++) {
            View item = group.getChildAt(i);
            if (!(item instanceof TextView || item instanceof ImageView)) return;
        }
        int tint = foreground.resolve();
        for (int i = 0; i < count; i++) {
            View item = group.getChildAt(i);
            Drawable fill = item.getBackground();
            // ShapeDrawable owns native text padding. Keep it in place and make
            // only its paint transparent. Do not blend the profile a second time.
            if (fill != null) fill.mutate().setAlpha(0);
            if (item instanceof TextView) ((TextView) item).setTextColor(tint);
            else ((ImageView) item).setColorFilter(tint, PorterDuff.Mode.SRC_ATOP);
        }
    }
}
