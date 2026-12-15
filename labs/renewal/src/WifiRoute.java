package ru.natro.renewallab;

import android.net.*;
import android.os.SystemClock;
import java.io.IOException;
import java.net.*;
import java.util.function.BooleanSupplier;

/** Does not depend on Android's default network or VALIDATED internet access. */
final class WifiRoute {
    final Network net;
    final Inet4Address local, peer;
    final int bits;
    WifiRoute(Network n, Inet4Address src, Inet4Address dst, int mask) {
        net=n; local=src; peer=dst; bits=mask;
    }
    static WifiRoute find(ConnectivityManager cm) {
        if (cm == null) return null;
        try {
            for (Network n : cm.getAllNetworks()) {
                NetworkCapabilities caps = cm.getNetworkCapabilities(n);
                if (caps == null || !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                        || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)) continue;
                LinkProperties props = cm.getLinkProperties(n);
                if (props == null) continue;
                for (RouteInfo route : props.getRoutes()) {
                    if (!route.isDefaultRoute() || !(route.getGateway() instanceof Inet4Address)) continue;
                    for (LinkAddress link : props.getLinkAddresses()) {
                        if (!(link.getAddress() instanceof Inet4Address)) continue;
                        Inet4Address src = (Inet4Address)link.getAddress();
                        try {
                            int mask = link.getPrefixLength();
                            Inet4Address peer = Session.target(route.getGateway().getHostAddress(),src,mask);
                            return new WifiRoute(n,src,peer,mask);
                        } catch (IOException ignored) { }
                    }
                }
            }
        } catch (RuntimeException ignored) { }
        return null;
    }
    WifiRoute withTarget(String ip) throws IOException {
        return ip.isEmpty() ? this : new WifiRoute(net,local,Session.target(ip,local,bits),bits);
    }
    String group() { return local.getHostAddress() + "/" + bits + ">" + peer.getHostAddress(); }
    String key() { return net.getNetworkHandle() + "/" + group(); }

    // Run an ephemeral-port query in parallel with standard multicast to cope with
    // system mDNS daemons that already own port 5353. Neither path scans addresses.
    Bonjour discover(BooleanSupplier stopped) throws IOException {
        NetworkInterface iface = NetworkInterface.getByInetAddress(local);
        if (iface == null) throw new IOException();
        InetSocketAddress group = new InetSocketAddress(InetAddress.getByAddress(
                new byte[]{(byte)224,0,0,(byte)251}),5353);
        Bonjour dns = new Bonjour();
        try (MulticastSocket query = new MulticastSocket(null);
             MulticastSocket multicast = new MulticastSocket(null)) {
            query.bind(new InetSocketAddress(local,0));
            net.bindSocket(query);
            configure(query,iface);
            boolean listen;
            try {
                multicast.setReuseAddress(true);
                multicast.bind(new InetSocketAddress(5353));
                net.bindSocket(multicast);
                configure(multicast,iface);
                multicast.joinGroup(group,iface);
                listen=true;
            } catch (IOException | RuntimeException ignored) { listen=false; }
            long start=SystemClock.elapsedRealtime(), ready=0;
            long[] delay={0,900,2300,4700,8000};
            int next=0;
            byte[] buf = new byte[9001];
            while (!stopped.getAsBoolean()) {
                long now=SystemClock.elapsedRealtime();
                if (now-start >= 11500) break;
                if (next < delay.length && now-start >= delay[next]) {
                    byte[] q = dns.query();
                    query.send(new DatagramPacket(q,q.length,group));
                    if (listen && (next==0 || next==2 || next==4)) {
                        try { multicast.send(new DatagramPacket(q,q.length,group)); }
                        catch (IOException ignored) { listen=false; }
                    }
                    next++;
                }
                collect(query,buf,dns);
                if (listen) collect(multicast,buf,dns);
                if (dns.remotePort()>0 && !dns.remoteIdentifier().isEmpty() && !dns.remoteAuthTag().isEmpty()) {
                    if (ready==0) ready=now;
                    if (now-ready>650) break;
                } else ready=0;
            }
        }
        return dns;
    }
    private void configure(MulticastSocket socket, NetworkInterface iface) throws IOException {
        socket.setNetworkInterface(iface);
        socket.setTimeToLive(255);
        socket.setSoTimeout(100);
    }
    private void collect(MulticastSocket socket, byte[] buf, Bonjour dns) throws IOException {
        DatagramPacket packet = new DatagramPacket(buf,buf.length);
        try { socket.receive(packet); } catch (SocketTimeoutException e) { return; }
        if (peer.equals(packet.getAddress()) && packet.getPort()==5353)
            dns.receive(buf,packet.getLength(),socket.getLocalPort()==5353);
    }
}
