package ru.natro.renewallab;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.MulticastSocket;
import java.net.NetworkInterface;
import java.net.SocketTimeoutException;
import java.util.concurrent.TimeUnit;

/** Short-lived, explicit pairing invitation. No global NSD registration or persistent service. */
final class HostAd implements AutoCloseable {
    private static final int MDNS = 5353, TTL = 12;
    private static final String SERVICE = Bonjour.label("_remotepairing-pairable-host")
            + Bonjour.label("_tcp") + Bonjour.label("local") + '\0';

    /** The only advertised data comes from the local pairable-host library. */
    static final class Records {
        final Inet4Address gateway;
        final String instance, host;
        final byte[] hello, goodbye;

        Records(Inet4Address local, Inet4Address gateway, int port, String id, String[] txt)
                throws IOException {
            if (local == null || gateway == null || local.equals(gateway)
                    || local.isAnyLocalAddress() || local.isLoopbackAddress() || local.isMulticastAddress()
                    || gateway.isAnyLocalAddress() || gateway.isLoopbackAddress() || gateway.isMulticastAddress()
                    || port < 1 || port > 65535 || id == null || !id.matches("[A-Za-z0-9-]{1,63}")
                    || txt == null || txt.length > 24)
                throw new IOException("Invalid pairing advertisement");
            this.gateway = gateway;
            instance = Bonjour.label(id) + SERVICE;
            host = Bonjour.label(id) + Bonjour.label("local") + '\0';
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bytes);
            boolean identified = false;
            for (String entry : txt) {
                if (entry == null || entry.length() > 255 || entry.indexOf('=') < 1
                        || !entry.matches("[ -~]+")) throw new IOException("Invalid TXT field");
                if (entry.regionMatches(true, 0, "identifier=", 0, 11)) {
                    if (identified || !entry.equals("identifier=" + id))
                        throw new IOException("Inconsistent service identifier");
                    identified = true;
                }
                out.writeByte(entry.length());
                out.writeBytes(entry);
            }
            if (!identified || bytes.size() > 650) throw new IOException("Invalid TXT data");
            hello = response(local, port, bytes.toByteArray(), TTL);
            goodbye = response(local, port, bytes.toByteArray(), 0);
        }

        private byte[] response(Inet4Address local, int port, byte[] txt, int ttl) throws IOException {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(buffer);
            out.writeShort(0);
            out.writeShort(0x8400); // QR, AA
            out.writeShort(0);
            out.writeShort(4);
            out.writeInt(0);
            header(out, SERVICE, 12, ttl, instance.length());
            out.writeBytes(instance);
            header(out, instance, 33, ttl, 6 + host.length());
            out.writeInt(0); // priority and weight
            out.writeShort(port);
            out.writeBytes(host);
            header(out, instance, 16, ttl, txt.length);
            out.write(txt);
            header(out, host, 1, ttl, 4);
            out.write(local.getAddress());
            return buffer.toByteArray();
        }

        private static void header(DataOutputStream out, String name, int type, int ttl, int length)
                throws IOException {
            out.writeBytes(name);
            out.writeShort(type);
            out.writeShort(type == 12 ? 1 : 0x8001); // shared PTR, unique SRV/TXT/A
            out.writeInt(ttl);
            out.writeShort(length);
        }

        /** Only refresh the multicast announcement for questions from this Wi-Fi gateway. */
        boolean requestedBy(DatagramPacket packet) {
            int size = packet.getLength();
            if (!gateway.equals(packet.getAddress()) || packet.getPort() != MDNS
                    || packet.getOffset() != 0 || size < 12 || size > 9000) return false;
            try {
                Bonjour.Decoder dns = new Bonjour.Decoder(packet.getData(), size);
                if (dns.word() != 0 || (dns.word() & ~0x0200) != 0) return false;
                int count = dns.word();
                if (count == 0 || count > 64) return false;
                int extra = dns.word() + dns.word() + dns.word();
                if (extra > 256) return false;
                boolean wanted = false;
                for (int i = 0; i < count; i++) {
                    String owner = dns.name(size);
                    int type = dns.word(), cls = dns.word() & 0x7fff;
                    if (cls != 1 && cls != 255) continue;
                    if (SERVICE.equals(owner) && (type == 12 || type == 255)
                            || instance.equalsIgnoreCase(owner) && (type == 33 || type == 16 || type == 255)
                            || host.equalsIgnoreCase(owner) && (type == 1 || type == 255)) wanted = true;
                }
                // Do not interpret records in a query as new endpoints or inbound data.
                for (int i = 0; i < extra; i++) {
                    dns.name(size);
                    dns.word(); dns.word(); dns.word(); dns.word();
                    int length = dns.word();
                    dns.pos += length;
                }
                return wanted && dns.pos == size;
            } catch (IllegalArgumentException malformed) {
                return false;
            }
        }
    }

    private final Records records;
    private final MulticastSocket socket;
    private final InetSocketAddress group;
    private final boolean listening;
    private final Thread worker;
    private volatile boolean closed;

    static HostAd start(Inet4Address local, Inet4Address gateway, int port, String identifier,
                        String[] txt) throws IOException {
        Records records = new Records(local, gateway, port, identifier, txt);
        NetworkInterface wifi = NetworkInterface.getByInetAddress(local);
        if (wifi == null) throw new IOException("Wi-Fi interface missing");
        InetSocketAddress group = new InetSocketAddress(
                InetAddress.getByAddress(new byte[]{(byte) 224, 0, 0, (byte) 251}), MDNS);
        MulticastSocket socket = new MulticastSocket(null);
        try {
            socket.setReuseAddress(true);
            try {
                socket.bind(new InetSocketAddress(MDNS));
            } catch (IOException inUse) {
                // RFC 6762 responses must originate on UDP 5353.
                socket.close();
                socket = new MulticastSocket(null);
                socket.setReuseAddress(true);
                socket.bind(new InetSocketAddress(local,MDNS));
            }
            socket.setNetworkInterface(wifi);
            socket.setTimeToLive(255);
            socket.setSoTimeout(250);
            boolean listening = false;
            if (socket.getLocalPort() == MDNS) {
                try {
                    socket.joinGroup(group, wifi);
                    listening = true;
                } catch (IOException unavailable) {
                    // Still able to announce with source port 5353.
                }
            }
            return new HostAd(records, socket, group, listening);
        } catch (IOException | RuntimeException failure) {
            socket.close();
            throw failure;
        }
    }

    private HostAd(Records records, MulticastSocket socket, InetSocketAddress group, boolean listening)
            throws IOException {
        this.records = records;
        this.socket = socket;
        this.group = group;
        this.listening = listening;
        worker = new Thread(this::serve, "Pairing advertisement");
        worker.setDaemon(true);
        send(records.hello);
        worker.start();
    }

    private void send(byte[] bytes) throws IOException {
        socket.send(new DatagramPacket(bytes, bytes.length, group));
    }

    private void serve() {
        try {
            long last = System.nanoTime();
            long repeat = TimeUnit.SECONDS.toNanos(1);
            byte[] data = new byte[9001];
            DatagramPacket packet = new DatagramPacket(data, data.length);
            while (!closed) {
                boolean asked = false;
                if (listening) {
                    packet.setLength(data.length);
                    try {
                        socket.receive(packet);
                        asked = records.requestedBy(packet);
                    } catch (SocketTimeoutException tick) {
                        // Enforce both periodic announcements and bounded stop latency.
                    }
                } else {
                    Thread.sleep(250);
                }
                long elapsed = System.nanoTime() - last;
                if (!closed && (elapsed >= repeat || asked && elapsed >= TimeUnit.SECONDS.toNanos(1))) {
                    send(records.hello);
                    last = System.nanoTime();
                    repeat = TimeUnit.SECONDS.toNanos(TTL / 3);
                }
            }
        } catch (InterruptedException stopped) {
            // close() requested during the announce-only wait.
        } catch (IOException | RuntimeException networkLost) {
            // Never migrate to another network or expose identifiers through logs.
        } finally {
            closed = true;
            try {
                send(records.goodbye);
            } catch (IOException | RuntimeException networkLost) {
                // A detached network instead invalidates its cached record by TTL.
            } finally {
                socket.close();
            }
        }
    }

    boolean isClosed() { return closed; }
    boolean isListening() { return listening && !closed; }

    @Override public void close() {
        closed = true;
        if (!listening) worker.interrupt();
    }
}
