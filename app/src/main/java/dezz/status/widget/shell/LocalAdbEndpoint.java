/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.shell;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.net.SocketException;
import java.util.Enumeration;
import java.util.function.Supplier;

/** A single known ADB endpoint on this device. No probing, DNS or fallback after connect. */
final class LocalAdbEndpoint {
    interface Interfaces {
        InetAddress find(String literal) throws SocketException;
    }

    private final InetAddress address;
    private final String literal;
    final int port;
    final String source;

    private LocalAdbEndpoint(InetAddress address, String literal, int port, String source) {
        this.address = address;
        this.literal = literal;
        this.port = port;
        this.source = source + (address.isLoopbackAddress() ? "_loopback" : "_interface");
    }

    // Compare the exact numeric representation produced by PrivilegedShell.candidateHosts().
    // Never pass a persisted string to an address resolver, even for an apparent IP literal.
    static InetAddress onDevice(String literal) throws SocketException {
        Enumeration<NetworkInterface> all = NetworkInterface.getNetworkInterfaces();
        while (all != null && all.hasMoreElements()) {
            NetworkInterface network = all.nextElement();
            if (network.isLoopback() || !network.isUp()) continue;
            Enumeration<InetAddress> addresses = network.getInetAddresses();
            while (addresses.hasMoreElements()) {
                InetAddress address = addresses.nextElement();
                if (literal.equals(address.getHostAddress())) return address;
            }
        }
        return null;
    }

    static LocalAdbEndpoint select(ConnectionStorage.Endpoint successful,
                                   Supplier<ConnectionStorage.Endpoint> saved,
                                   Interfaces interfaces) throws IOException {
        LocalAdbEndpoint active = resolve(successful, "priv_shell", interfaces);
        if (active != null) return active;
        ConnectionStorage.Endpoint cached = saved.get();
        LocalAdbEndpoint persisted = resolve(cached, "saved", interfaces);
        if (persisted != null) return persisted;
        if (successful == null && cached == null) throw new AdbTransport.EvidenceUnavailable("no_endpoint");
        if (!eligible(successful) && !eligible(cached))
            throw new AdbTransport.EvidenceUnavailable("invalid_endpoint");
        throw new AdbTransport.EvidenceUnavailable("endpoint_not_local");
    }

    private static boolean eligible(ConnectionStorage.Endpoint endpoint) {
        return endpoint != null && ConnectionStorage.TRANSPORT_ADB.equals(endpoint.transport)
                && endpoint.host != null && !endpoint.host.isEmpty()
                && (endpoint.port == 5555 || endpoint.port == 7777);
    }

    private static LocalAdbEndpoint resolve(ConnectionStorage.Endpoint endpoint, String source,
                                            Interfaces interfaces) throws IOException {
        if (!eligible(endpoint)) return null;
        String host = endpoint.host;
        InetAddress address;
        if ("127.0.0.1".equals(host)) {
            address = InetAddress.getByAddress(new byte[]{127, 0, 0, 1});
        } else if ("::1".equals(host) || "0:0:0:0:0:0:0:1".equals(host)) {
            byte[] loopback = new byte[16];
            loopback[15] = 1;
            address = InetAddress.getByAddress(loopback);
        } else {
            address = interfaces.find(host);
            if (address == null || address.isAnyLocalAddress() || address.isLoopbackAddress()
                    || address.isMulticastAddress() || !host.equals(address.getHostAddress())) return null;
        }
        return new LocalAdbEndpoint(address, host, endpoint.port, source);
    }

    void connect(Socket socket, Interfaces interfaces, int timeoutMs) throws IOException {
        // A DHCP address can disappear between selecting an endpoint and loading the RSA key.
        // Pin both ends to this device, then check it again just before the only TCP attempt.
        socket.bind(new InetSocketAddress(address, 0));
        if (!address.isLoopbackAddress()) {
            InetAddress local = interfaces.find(literal);
            if (!address.equals(local) || !literal.equals(local.getHostAddress()))
                throw new AdbTransport.EvidenceUnavailable("endpoint_changed");
        }
        socket.connect(new InetSocketAddress(address, port), timeoutMs);
    }
}
