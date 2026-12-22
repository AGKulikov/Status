/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.SystemClock;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;

/** Worker-only. Constrain route selection to a public, direct, validated path to the
 * official WSS relay. Local/custom connections use Android's ordinary routing. */
final class SprutCloudNetworks {
    private SprutCloudNetworks() { }

    static SprutDnsRecovery.Route select(ConnectivityManager manager, Network active,
            NetworkCapabilities caps, LinkProperties links, SprutDnsRecovery.Route system,
            SprutCloudTransport.Policy policy, Object inspectEthernet) {
        if (policy == null || active == null || caps == null || links == null
                || policy.systemOnly(SystemClock.elapsedRealtime()) || !direct(caps, links))
            return system;
        try {
            if (manager.getDefaultProxy() != null || manager.getBoundNetworkForProcess() != null)
                return system;
            if (system.ethernet && (active.equals(inspectEthernet)
                    || policy.seekWifi(active, SystemClock.elapsedRealtime()))) {
                SprutDnsRecovery.Route wifi = null;
                for (Network candidate : manager.getAllNetworks()) {
                    if (candidate == null || active.equals(candidate)) continue;
                    NetworkCapabilities other = manager.getNetworkCapabilities(candidate);
                    if (other == null) continue;
                    if (other.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return system;
                    if (!other.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) continue;
                    LinkProperties properties = manager.getLinkProperties(candidate);
                    if (properties == null || !direct(other, properties)) continue;
                    if (wifi != null) return system; // Ambiguous choice.
                    wifi = bound(manager, candidate, properties, false, true, policy);
                }
                if (!active.equals(manager.getActiveNetwork())) return SprutDnsRecovery.Route.unknown();
                if (wifi != null) return wifi;
            }
            return bound(manager, active, links, system.ethernet, false, policy);
        } catch (RuntimeException unavailable) {
            return system;
        }
    }

    private static boolean direct(NetworkCapabilities caps, LinkProperties links) {
        boolean wifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        boolean wired = caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET);
        return wifi != wired && !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                && !caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)
                && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                && !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)
                && links.getHttpProxy() == null && !links.getDnsServers().isEmpty();
    }

    private static SprutDnsRecovery.Route bound(ConnectivityManager manager, Network network,
            LinkProperties links, boolean ethernet, boolean alternate, SprutCloudTransport.Policy policy) {
        return new SprutDnsRecovery.Route(true, network, true, ethernet, links.getDnsServers(),
                new SprutCloudTransport.Endpoint() {
                    @Override public List<InetAddress> lookup(String host) throws UnknownHostException {
                        try { return Arrays.asList(network.getAllByName(host)); }
                        catch (RuntimeException denied) {
                            policy.bindingUnavailable(SystemClock.elapsedRealtime());
                            throw new UnknownHostException("Sprut network DNS unavailable");
                        }
                    }
                    @Override public Socket socket() throws IOException {
                        try { return network.getSocketFactory().createSocket(); }
                        catch (IOException | RuntimeException denied) {
                            policy.bindingUnavailable(SystemClock.elapsedRealtime());
                            throw new IOException("Sprut network unavailable");
                        }
                    }
                    @Override public boolean gone() { return manager.getNetworkCapabilities(network) == null; }
                    @Override public boolean alternate() { return alternate; }
                });
    }
}
