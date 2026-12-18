/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.navigation;

import android.app.Application;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28,application=Application.class)
public class HomeWindowWireTest {
    @Test public void transportOnlyFlagPreservesWindowProfile() throws Exception {
        NavigationIntegrationConfig config=new NavigationIntegrationConfig();
        config.mainFloatingWindow.leftPercent=8;
        String original=config.toJson().toString();
        String wire=NavigationConfigurationProvider.forNavigator(original,true);
        JSONObject window=new JSONObject(wire).getJSONObject("mainFloatingWindow");
        assertTrue(window.getBoolean("hideTopBarsOnHome"));
        assertEquals(8,window.getInt("leftPercent"));
        assertEquals(original,NavigationIntegrationConfig.fromJson(wire).toJson().toString());
        assertFalse(new JSONObject(NavigationConfigurationProvider.forNavigator(wire,false))
                .getJSONObject("mainFloatingWindow").getBoolean("hideTopBarsOnHome"));
    }

    @Test public void handlesAbsentAndMalformedConfiguration() throws Exception {
        assertTrue(new JSONObject(NavigationConfigurationProvider.forNavigator("",true))
                .getJSONObject("mainFloatingWindow").getBoolean("hideTopBarsOnHome"));
        assertEquals("bad",NavigationConfigurationProvider.forNavigator("bad",true));
        assertEquals("",NavigationConfigurationProvider.forNavigator("",false));
    }
}
