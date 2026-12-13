/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.shell;

import org.junit.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketAddress;

import static org.junit.Assert.*;

public final class LocalAdbEndpointTest {
    private static ConnectionStorage.Endpoint endpoint(String host, int port) {
        return new ConnectionStorage.Endpoint(host, port, "ADB");
    }

    private static final class RecordingSocket extends Socket {
        InetSocketAddress bound;
        InetSocketAddress target;
        int attempts;

        @Override public void bind(SocketAddress local) {
            assertNull(target);
            bound = (InetSocketAddress) local;
        }

        @Override public void connect(SocketAddress remote, int timeout) {
            assertNotNull(bound);
            assertEquals(1000, timeout);
            assertEquals(1, ++attempts);
            target = (InetSocketAddress) remote;
            assertFalse(target.isUnresolved());
            assertEquals(bound.getAddress(), target.getAddress());
        }
    }

    @Test public void lastSuccessfulLocalInterfaceTakesPriorityOverSavedLoopback() throws IOException {
        InetAddress device = InetAddress.getByAddress(new byte[]{(byte)192, 0, 2, 9});
        String host = device.getHostAddress();
        ConnectionStorage.Endpoint saved = endpoint("127.0.0.1", 5555);
        LocalAdbEndpoint selected = LocalAdbEndpoint.select(endpoint(host, 7777), () -> saved,
                literal -> host.equals(literal) ? device : null);
        assertEquals("priv_shell_interface", selected.source);
        try (RecordingSocket socket = new RecordingSocket()) {
            selected.connect(socket, literal -> device, 1000);
            assertEquals(device, socket.bound.getAddress());
            assertEquals(7777, socket.target.getPort());
        }
    }

    @Test public void inactiveAddressFallsBackToSavedLoopbackBeforeAnyConnect() throws IOException {
        for (String host : new String[]{"127.0.0.1", "::1", "0:0:0:0:0:0:0:1"}) {
            LocalAdbEndpoint selected = LocalAdbEndpoint.select(endpoint("192.0.2.9", 7777),
                    () -> endpoint(host, 5555), literal -> null);
            assertEquals("saved_loopback", selected.source);
            try (RecordingSocket socket = new RecordingSocket()) {
                selected.connect(socket, literal -> { throw new AssertionError(); }, 1000);
                assertTrue(socket.target.getAddress().isLoopbackAddress());
                assertEquals(5555, socket.target.getPort());
            }
        }
    }

    @Test public void disappearingInterfaceCannotRedirectConnect() throws IOException {
        InetAddress device = InetAddress.getByAddress(new byte[]{(byte)192, 0, 2, 3});
        LocalAdbEndpoint selected = LocalAdbEndpoint.select(null,
                () -> endpoint(device.getHostAddress(), 5555), literal -> device);
        assertEquals("saved_interface", selected.source);
        try (RecordingSocket socket = new RecordingSocket()) {
            AdbTransport.EvidenceUnavailable failure = assertThrows(AdbTransport.EvidenceUnavailable.class,
                    () -> selected.connect(socket, literal -> null, 1000));
            assertEquals("endpoint_changed", failure.reason);
            assertEquals(0, socket.attempts);
        }
    }

    @Test public void noHostLookupOrProbeOfOtherDevices() throws IOException {
        InetAddress local = InetAddress.getByAddress(new byte[]{(byte)192, 0, 2, 8});
        for (String host : new String[]{"192.0.2.9", "localhost", "device.local", "127.1", "0.0.0.0",
                "127.0.0.2", "::", "::ffff:192.0.2.9", "fe80::2%nonexistent", "198.18.34.2"}) {
            AdbTransport.EvidenceUnavailable failure = assertThrows(AdbTransport.EvidenceUnavailable.class,
                    () -> LocalAdbEndpoint.select(null, () -> endpoint(host, 5555), literal -> local));
            assertEquals("endpoint_not_local", failure.reason);
            assertFalse(failure.getMessage().contains(host));
        }
    }

    @Test public void rejectsWrongTransportOrPortAndDistinctMissingEndpoint() {
        for (ConnectionStorage.Endpoint invalid : new ConnectionStorage.Endpoint[]{
                endpoint("::1", 22), endpoint("127.0.0.1", 8000), endpoint(null, 5555),
                new ConnectionStorage.Endpoint("127.0.0.1", 5555, "Telnet")}) {
            AdbTransport.EvidenceUnavailable failure = assertThrows(AdbTransport.EvidenceUnavailable.class,
                    () -> LocalAdbEndpoint.select(null, () -> invalid, literal -> null));
            assertEquals("invalid_endpoint", failure.reason);
        }
        AdbTransport.EvidenceUnavailable missing = assertThrows(AdbTransport.EvidenceUnavailable.class,
                () -> LocalAdbEndpoint.select(null, () -> null, literal -> null));
        assertEquals("no_endpoint", missing.reason);
    }

    @Test public void healthyShellDoesNotReadPreferencesOrRequireDiscovery() throws IOException {
        LocalAdbEndpoint selected = LocalAdbEndpoint.select(endpoint("127.0.0.1", 5555),
                () -> { throw new AssertionError(); }, literal -> { throw new AssertionError(); });
        assertEquals("priv_shell_loopback", selected.source);
    }
}
