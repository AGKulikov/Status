/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.navigation;

import android.app.Application;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, application=Application.class)
public class StockManeuverPackageTest {
    @Test public void consumerCanDistinguishHiddenMissingPackageAndUntrustedResources() throws Exception {
        Application app = RuntimeEnvironment.getApplication();
        PackageManager pm = app.getPackageManager();
        StockManeuverCardState card = StockManeuverCardState.parse(
                StockManeuverCardStateTest.frame().toString(), 3, true);
        StockManeuverResources resources = new StockManeuverResources(app);
        assertEquals(StockManeuverResources.Availability.HIDDEN,
                resources.availability(StockManeuverCardState.HIDDEN));
        assertEquals(StockManeuverResources.Availability.PACKAGE_UNAVAILABLE,
                resources.availability(card));
        install(pm, app.getPackageName(), 22101, 1, "1234");
        install(pm, "ru.yandex.yandexnavi", 22102, Integer.MAX_VALUE, "5678");
        assertEquals(StockManeuverResources.Availability.UNTRUSTED_PACKAGE,
                resources.availability(card));
        assertFalse(resources.available(card));
    }

    @Test public void distanceOnlyHudStillRequiresInstalledTrustedNavigator() throws Exception {
        Application app = RuntimeEnvironment.getApplication();
        PackageManager pm = app.getPackageManager();
        JSONObject frame = StockManeuverCardStateTest.frame().put("source", "fixed_command");
        frame.getJSONObject("main").put("imageVisible", false)
                .put("lanes", new JSONArray().put(new JSONObject()
                        .put("secondary", new JSONArray()).put("highlighted", "unused_lane")
                        .put("width", 36).put("height", 40).put("left", 0).put("right", 0)));
        StockManeuverCardState hud = StockManeuverCardState.parse(
                frame.toString(), 3, true, "hud").forHudCard();
        assertTrue(hud.distanceOnly);
        assertEquals("600 м", hud.distance);
        assertTrue(hud.image.isEmpty() && hud.lanes.isEmpty());
        StockManeuverResources resources = new StockManeuverResources(app);
        assertEquals(StockManeuverResources.Availability.PACKAGE_UNAVAILABLE,
                resources.availability(hud));
        install(pm, app.getPackageName(), 22101, 1, "1234");
        install(pm, "ru.yandex.yandexnavi", 22102, Integer.MAX_VALUE, "5678");
        assertEquals(StockManeuverResources.Availability.UNTRUSTED_PACKAGE,
                resources.availability(hud));
        install(pm, "ru.yandex.yandexnavi", 22102, Integer.MAX_VALUE, "1234");
        assertEquals(StockManeuverResources.Availability.READY, resources.availability(hud));
    }

    private static void install(PackageManager pm, String name, int uid, long code, String signer) {
        PackageInfo info = new PackageInfo();
        info.packageName = name;
        info.setLongVersionCode(code);
        info.signatures = new Signature[]{new Signature(signer)};
        info.applicationInfo = new ApplicationInfo();
        info.applicationInfo.uid = uid;
        info.applicationInfo.packageName = name;
        Shadows.shadowOf(pm).installPackage(info);
    }

    @Test public void installedRepackUsesSameArtworkOnlyWithProjectSignature() throws Exception {
        String host = "test.natro.host", navigator = "ru.yandex.yandexnavi";
        PackageManager pm = RuntimeEnvironment.getApplication().getPackageManager();
        install(pm, host, 22101, 1, "1234");
        for (long code : new long[]{739564630L, 739564631L, 739564632L, 739564633L, 739564634L, 739564635L, 739564636L, 739564637L, 739564638L, 739564639L, 739564640L, 739564641L, 2147483647L}) {
            install(pm, navigator, 22102, code, "1234");
            assertTrue("Signed release "+code, StockManeuverResources.compatiblePackage(
                    pm.getPackageInfo(navigator, 0), pm, host));
        }
        for (long code : new long[]{739564632L, 739564633L, 739564634L, 739564635L, 739564636L, 739564637L, 739564638L, 739564639L, 739564640L, 739564641L, 2147483647L}) {
            install(pm, navigator, 22102, code, "5678");
            assertFalse(StockManeuverResources.compatiblePackage(pm.getPackageInfo(navigator, 0), pm, host));
        }
    }

    @Test public void matchingVersionNeverAuthorizesAnotherPackageOrMissingArtwork() throws Exception {
        Application app=RuntimeEnvironment.getApplication();PackageManager pm=app.getPackageManager();
        install(pm,app.getPackageName(),22101,1,"1234");
        install(pm,"ru.yandex.yandexnavi",22102,739564640L,"1234");
        PackageInfo info=pm.getPackageInfo("ru.yandex.yandexnavi",0);
        assertTrue(StockManeuverResources.compatiblePackage(info,pm,app.getPackageName()));
        StockManeuverResources resources=new StockManeuverResources(app);
        assertFalse(resources.available("natro_fixture_drawable_does_not_exist"));
        assertFalse(resources.available("../outside"));
        info.packageName="other.navigator";
        assertFalse(StockManeuverResources.compatiblePackage(info,pm,app.getPackageName()));
    }

    @Test public void version352SuppliesResourcesForItsOriginalCommandFrame() throws Exception {
        String host = "test.natro.host", navigator = NavigationBridgeContract.NAVIGATOR_PACKAGE;
        PackageManager pm = RuntimeEnvironment.getApplication().getPackageManager();
        install(pm, host, 22101, 1, "1234");
        install(pm, navigator, 22102, 739564633L, "1234");
        assertTrue(StockManeuverResources.compatiblePackage(pm.getPackageInfo(navigator, 0), pm, host));
        StockManeuverCardState card = StockManeuverCardState.parse(
                StockManeuverCardStateTest.frame().toString(), 3, true);
        assertTrue(card.hasMain());
        assertEquals("context_ra_turn_right", card.image);
        assertEquals("Еринское ш.", card.nextRoad);
    }
}
