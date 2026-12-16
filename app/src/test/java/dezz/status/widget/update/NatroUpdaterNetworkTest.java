/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.update;

import android.app.Application;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowConnectivityManager;
import org.robolectric.shadows.ShadowNetworkInfo;
import org.robolectric.util.ReflectionHelpers;
import org.robolectric.util.ReflectionHelpers.ClassParameter;

import static android.net.NetworkCapabilities.*;
import static dezz.status.widget.update.UpdateDnsHandover.Path.*;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 28, application = Application.class)
public class NatroUpdaterNetworkTest {
    private ConnectivityManager manager;
    private ShadowConnectivityManager shadow;
    private NatroUpdater updater;

    @Before public void setup() {
        Application app = RuntimeEnvironment.getApplication();
        manager = app.getSystemService(ConnectivityManager.class);
        shadow = Shadows.shadowOf(manager);
        shadow.setActiveNetworkInfo(ShadowNetworkInfo.newInstance(NetworkInfo.DetailedState.CONNECTED,
                ConnectivityManager.TYPE_WIFI, 0, true, NetworkInfo.State.CONNECTED));
        updater = new NatroUpdater(app, UpdateTarget.NATRO, Runnable::run);
    }

    private UpdateDnsHandover.Path sample(int transport, int... capabilities) {
        Network active = manager.getActiveNetwork();
        assertNotNull(active);
        NetworkCapabilities caps = new NetworkCapabilities();
        ReflectionHelpers.callInstanceMethod(caps, "addTransportType", ClassParameter.from(int.class, transport));
        for (int value : capabilities)
            ReflectionHelpers.callInstanceMethod(caps, "addCapability", ClassParameter.from(int.class, value));
        shadow.setNetworkCapabilities(active, caps);
        return ReflectionHelpers.callInstanceMethod(updater, "networkPath");
    }

    @Test public void onlyValidatedDefaultWifiCanResumeMetadataCheck() {
        assertEquals(ETHERNET, sample(TRANSPORT_ETHERNET, NET_CAPABILITY_INTERNET, NET_CAPABILITY_VALIDATED));
        assertEquals(NOT_READY, sample(TRANSPORT_WIFI, NET_CAPABILITY_INTERNET));
        assertEquals(WIFI_VALIDATED, sample(TRANSPORT_WIFI, NET_CAPABILITY_INTERNET, NET_CAPABILITY_VALIDATED));
        assertEquals(OTHER, sample(TRANSPORT_WIFI, NET_CAPABILITY_INTERNET, NET_CAPABILITY_VALIDATED,
                NET_CAPABILITY_CAPTIVE_PORTAL));
        assertEquals(OTHER, sample(TRANSPORT_VPN, NET_CAPABILITY_INTERNET, NET_CAPABILITY_VALIDATED));
        assertEquals(OTHER, sample(TRANSPORT_CELLULAR, NET_CAPABILITY_INTERNET, NET_CAPABILITY_VALIDATED));
        assertNull(manager.getBoundNetworkForProcess());
    }

    @Test public void processBindingIsRespected() {
        Network bound = manager.getActiveNetwork();
        assertTrue(manager.bindProcessToNetwork(bound));
        try {
            assertEquals(OTHER, sample(TRANSPORT_WIFI, NET_CAPABILITY_INTERNET, NET_CAPABILITY_VALIDATED));
            assertEquals(bound, manager.getBoundNetworkForProcess());
        } finally {
            manager.bindProcessToNetwork(null);
        }
    }
}
