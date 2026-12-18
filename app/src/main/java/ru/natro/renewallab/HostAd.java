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
    private static final int MDNS = 5353;
    static final int TTL = 45;
    // §8.3: seven unsolicited announcements. The final TTL covers the entire 100 s window.
    static final int ANNOUNCEMENTS = 7;
    private static final String SERVICE = Bonjour.label("_remotepairing-pairable-host")
            + Bonjour.label("_tcp") + Bonjour.label("local") + '\0';

    /** The only advertised data comes from the local pairable-host library. */
    static final class Records {
        private static final int PTR = 1, SRV = 2, TXT = 4, A = 8, ALL = 15;
        private final byte[] ip, properties;
        private final int port;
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
            this.port = port;
            ip = local.getAddress();
            properties = bytes.toByteArray();
            hello = response(ALL, TTL);
            goodbye = response(ALL, 0);
        }

        private byte[] response(int mask, int ttl) throws IOException {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(buffer);
            out.writeShort(0);
            out.writeShort(0x8400); // QR, AA
            out.writeShort(0);
            out.writeShort(Integer.bitCount(mask));
            out.writeInt(0);
            if ((mask & PTR) != 0) {
                header(out, SERVICE, Bonjour.PTR, ttl, instance.length());
                out.writeBytes(instance);
            }
            if ((mask & SRV) != 0) {
                header(out, instance, Bonjour.SRV, ttl, 6 + host.length());
                out.writeInt(0); // priority and weight
                out.writeShort(port);
                out.writeBytes(host);
            }
            if ((mask & TXT) != 0) {
                header(out, instance, Bonjour.TXT, ttl, properties.length);
                out.write(properties);
            }
            if ((mask & A) != 0) {
                header(out, host, 1, ttl, ip.length);
                out.write(ip);
            }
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

        private int match(String owner, int type) {
            if (SERVICE.equals(owner) && (type == Bonjour.PTR || type == 255)) return PTR;
            if (instance.equalsIgnoreCase(owner)) {
                if (type == Bonjour.SRV) return SRV;
                if (type == Bonjour.TXT) return TXT;
                if (type == 255) return SRV | TXT;
            }
            if (host.equalsIgnoreCase(owner) && (type == 1 || type == 255)) return A;
            return 0;
        }

        private int knownAnswer(Bonjour.Decoder dns, String owner, int type, int end) {
            int mask = match(owner, type);
            if (mask == PTR && type == Bonjour.PTR) {
                String target = dns.name(end);
                Bonjour.Decoder.require(dns.pos == end);
                return instance.equalsIgnoreCase(target) ? PTR : 0;
            }
            if (mask == SRV) {
                Bonjour.Decoder.require(end - dns.pos >= 7);
                int priority = dns.word(), weight = dns.word(), remotePort = dns.word();
                String target = dns.name(end);
                Bonjour.Decoder.require(dns.pos == end);
                return priority == 0 && weight == 0 && remotePort == port &&
                        host.equalsIgnoreCase(target) ? SRV : 0;
            }
            int start = dns.pos;
            dns.skipRdata(type, end);
            if (type != 255 && (mask == TXT || mask == A)) {
                byte[] expected = mask == TXT ? properties : ip;
                if (expected.length != end - start) return 0;
                for (int i = 0; i < expected.length; i++)
                    if (expected[i] != dns.data[start + i]) return 0;
                return mask;
            }
            return 0;
        }

        boolean requestedBy(DatagramPacket packet) { return requestedRecords(packet) != 0; }

        /** Only answer multicast questions from this Wi-Fi peer. Never reuse its endpoint data. */
        int requestedRecords(DatagramPacket packet) {
            int size = packet.getLength();
            if (!gateway.equals(packet.getAddress()) || packet.getPort() != MDNS
                    || packet.getOffset() != 0 || size < 12 || size > 9000) return 0;
            try {
                Bonjour.Decoder dns = new Bonjour.Decoder(packet.getData(), size);
                if (!dns.validHeader(false)) return 0;
                int count = dns.word();
                if (count == 0 || count > 64) return 0;
                int answers = dns.word(), extra = answers + dns.word() + dns.word();
                if (extra > 256) return 0;
                int wanted = 0, known = 0;
                for (int i = 0; i < count; i++) {
                    String owner = dns.name(size);
                    int type = dns.word(), cls = dns.word() & 0x7fff;
                    if (cls == 1 || cls == 255) wanted |= match(owner, type);
                }
                for (int i = 0; i < extra; i++) {
                    String owner = dns.name(size);
                    int type = dns.word(), cls = dns.word() & 0x7fff;
                    long ttl = ((long)dns.word() << 16) | dns.word();
                    int length = dns.word(), end = dns.pos + length;
                    Bonjour.Decoder.require(end <= size);
                    // Only sufficiently fresh, identical answers suppress replies (§7.1).
                    if (i < answers && cls == 1 && ttl * 2 >= TTL)
                        known |= knownAnswer(dns, owner, type, end);
                    else dns.skipRdata(type, end);
                }
                if (dns.pos != size || (wanted & ~known) == 0) return 0;
                return ALL & ~known;
            } catch (IllegalArgumentException malformed) {
                return 0;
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

    static long interval(int announced) {
        return TimeUnit.SECONDS.toNanos(1L << (announced - 1));
    }

    private void serve() {
        try {
            long last = System.nanoTime();
            long lastAnnouncement = last;
            int announced = 1, pending = 0;
            byte[] data = new byte[9001];
            DatagramPacket packet = new DatagramPacket(data, data.length);
            while (!closed) {
                if (listening) {
                    packet.setLength(data.length);
                    try {
                        socket.receive(packet);
                        pending |= records.requestedRecords(packet);
                    } catch (SocketTimeoutException tick) {
                        // Enforce both periodic announcements and bounded stop latency.
                    }
                } else {
                    Thread.sleep(250);
                }
                long now = System.nanoTime();
                if (closed || now - last < TimeUnit.SECONDS.toNanos(1)) continue;
                if (announced < ANNOUNCEMENTS && now - lastAnnouncement >= interval(announced)) {
                    send(records.hello);
                    lastAnnouncement = now;
                    announced++;
                } else if (pending != 0) {
                    send(records.response(pending, TTL));
                } else continue;
                last = now;
                pending = 0;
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
