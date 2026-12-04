/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.HandlerThread;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Default-route callbacks only: no requestNetwork, binding, resolver or reachability probe. */
final class SprutDefaultNetworkObserver {
    private final SprutNetworkObservation observation;

    SprutDefaultNetworkObserver(Context context, long generation, SprutNetworkDiagnostics diagnostics,
                               Supplier<SprutNetworkObservation.State> state, Consumer<String> sink) {
        HandlerThread thread = new HandlerThread("spruthub-network-observer",
                android.os.Process.THREAD_PRIORITY_BACKGROUND);
        thread.start();
        Handler handler = new Handler(thread.getLooper());
        ConnectivityManager[] manager = new ConnectivityManager[1];
        ConnectivityManager.NetworkCallback callback = new ConnectivityManager.NetworkCallback() {
            private void event(SprutNetworkDiagnostics.Event kind, Network network,
                               NetworkCapabilities caps, LinkProperties links) {
                // Callbacks already execute on this Handler; never enqueue per-event work.
                observation.event(() -> diagnostics.event(generation, kind,
                        reading(network, caps, links)));
            }
            @Override public void onAvailable(Network network) {
                event(SprutNetworkDiagnostics.Event.AVAILABLE, network, null, null);
            }
            @Override public void onLost(Network network) {
                event(SprutNetworkDiagnostics.Event.LOST, network, null, null);
            }
            @Override public void onCapabilitiesChanged(Network network, NetworkCapabilities caps) {
                event(SprutNetworkDiagnostics.Event.CAPABILITIES, network, caps, null);
            }
            @Override public void onLinkPropertiesChanged(Network network, LinkProperties links) {
                event(SprutNetworkDiagnostics.Event.LINK_PROPERTIES, network, null, links);
            }
        };
        observation = new SprutNetworkObservation(new SprutNetworkObservation.Worker() {
            public void post(Runnable task, long delay) { handler.postDelayed(task, delay); }
            public void stop() { handler.removeCallbacksAndMessages(null); thread.quitSafely(); }
        }, new SprutNetworkObservation.Registration() {
            public void register() {
                manager[0] = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
                if (manager[0] == null) throw new IllegalStateException("connectivity unavailable");
                manager[0].registerDefaultNetworkCallback(callback, handler);
            }
            public void unregister() { if (manager[0] != null) manager[0].unregisterNetworkCallback(callback); }
        }, state, sink);
        observation.start();
    }

    void close() { observation.close(); }

    static SprutNetworkDiagnostics.Reading reading(Network network, NetworkCapabilities caps,
                                                   LinkProperties links) {
        int transports = caps == null ? -1
                : (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? 1 : 0)
                | (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ? 2 : 0)
                | (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ? 4 : 0)
                | (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ? 8 : 0);
        return new SprutNetworkDiagnostics.Reading(network, transports,
                capability(caps, NetworkCapabilities.NET_CAPABILITY_INTERNET),
                capability(caps, NetworkCapabilities.NET_CAPABILITY_VALIDATED),
                capability(caps, NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL),
                links == null ? -1 : links.getDnsServers().size());
    }

    private static int capability(NetworkCapabilities caps, int key) {
        return caps == null ? -1 : (caps.hasCapability(key) ? 1 : 0);
    }
}
