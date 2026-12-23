/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget;

import android.app.Application;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.Switch;
import dezz.status.widget.hud.HudElementConfig;
import dezz.status.widget.hud.HudElementType;
import dezz.status.widget.hud.ManeuverCardInsets;
import dezz.status.widget.instrument.InstrumentElementConfig;
import dezz.status.widget.instrument.InstrumentElementType;
import dezz.status.widget.instrument.InstrumentStyleFamily;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class)
public class ManeuverPaddingEditorTest {
    private final List<SeekBar> sliders = new ArrayList<>();
    private Switch mode;
    private ManeuverPaddingEditor open(JSONObject options) {
        Application context = RuntimeEnvironment.getApplication();
        sliders.clear();
        mode = new Switch(context);
        mode.setChecked(options.optBoolean("separateCardPadding", false));
        return new ManeuverPaddingEditor(new LinearLayout(context), options, mode, (group,label,initial) -> {
            SeekBar bar = new SeekBar(context);
            bar.setMax(60);
            bar.setProgress(initial);
            group.addView(bar);
            sliders.add(bar);
            return bar;
        });
    }

    @Test public void firstEnableInheritsLiveMarginAndProfilesKeepBothDrafts() throws Exception {
        HudElementConfig hud = new HudElementConfig("hud", HudElementType.NAV_COMBINED);
        InstrumentElementConfig cluster = new InstrumentElementConfig("cluster",
                InstrumentElementType.NAV_MANEUVER_CARD, InstrumentStyleFamily.values()[0]);
        hud.options.put("cardPaddingPx", 0);
        ManeuverPaddingEditor editor = open(hud.options);
        assertFalse(mode.isChecked());
        assertEquals(0, sliders.get(0).getProgress());
        sliders.get(0).setProgress(11);
        editor.apply(hud.options);
        assertFalse(hud.options.has("cardPaddingLeftPx"));
        sliders.get(0).setProgress(9);
        mode.setChecked(true);
        for (SeekBar slider : sliders) assertEquals(9, slider.getProgress());
        sliders.get(1).setProgress(31);
        sliders.get(2).setProgress(0);
        mode.setChecked(false);
        sliders.get(0).setProgress(4);
        editor.apply(hud.options);
        hud = HudElementConfig.fromJson(hud.toJson(), 200, 100);
        assertEquals(4f, new ManeuverCardInsets(hud.options, 1f).left, 0);
        editor = open(hud.options);
        mode.setChecked(true);
        editor.apply(hud.options);
        ManeuverCardInsets edges = new ManeuverCardInsets(hud.options, 1f);
        assertEquals(31f, edges.left, 0);
        assertEquals(0f, edges.top, 0);
        assertEquals(9f, edges.right, 0);
        assertEquals(9f, edges.bottom, 0);
        editor = open(cluster.options);
        mode.setChecked(true);
        sliders.get(1).setProgress(60);
        editor.apply(cluster.options);
        cluster = InstrumentElementConfig.fromJson(cluster.toJson(), 200, 100);
        assertEquals(60f, new ManeuverCardInsets(cluster.options, 1f).left, 0);
        assertEquals(31f, new ManeuverCardInsets(hud.options, 1f).left, 0);
    }

    @Test public void tightBoundsKeepOnePixelAndNeverBorrowSpaceFromTheOtherAxis() throws Exception {
        JSONObject data = new JSONObject().put("separateCardPadding", true).put("cardPaddingPx", 5)
                .put("cardPaddingLeftPx", 99).put("cardPaddingRightPx", -1);
        ManeuverCardInsets.normalize(data);
        ManeuverCardInsets margins = new ManeuverCardInsets(data, 1.5f);
        assertEquals(90f, margins.left, 0);
        assertEquals(0f, margins.right, 0);
        margins.fit(32f, 200f);
        assertEquals(31f, margins.left, .001f);
        assertEquals(7.5f, margins.top, 0);
        assertEquals(7.5f, margins.bottom, 0);
    }
}
