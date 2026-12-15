/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import org.junit.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

public final class SprutCloudTransportTest {
    private static final String HOST = "private.invalid";
    private static final List<InetAddress> ANSWER =
            Collections.singletonList(InetAddress.getLoopbackAddress());

    private static final class Endpoint implements SprutCloudTransport.Endpoint {
        int queries, sockets;
        boolean alternate, fail, absent, denied;
        @Override public List<InetAddress> lookup(String host) throws UnknownHostException {
            assertEquals(HOST, host);
            queries++;
            if (fail) throw new UnknownHostException();
            return ANSWER;
        }
        @Override public Socket socket() {
            sockets++;
            return new Socket();
        }
        @Override public boolean gone() {
            if (denied) throw new SecurityException();
            return absent;
        }
        @Override public boolean alternate() { return alternate; }
    }

    private final Endpoint endpoint = new Endpoint();
    private final AtomicReference<SprutDnsRecovery.Route> route = new AtomicReference<>();
    private final SprutDnsRecovery recovery = new SprutDnsRecovery(route::get);
    private final List<String> log = new ArrayList<>();
    private int ordinaryQueries;
    private final SprutCloudTransport transport = new SprutCloudTransport(recovery, host -> {
        ordinaryQueries++;
        return ANSWER;
    }, log::add);

    private SprutDnsRecovery.Route selected(String network, boolean wired, Endpoint target) {
        return new SprutDnsRecovery.Route(true, network, true, wired, ANSWER, target);
    }

    @Test public void lookupAndEveryRawSocketUseTheSameSelectedNetwork() throws Exception {
        endpoint.alternate = true;
        route.set(selected("sensitive", false, endpoint));
        assertSame(ANSWER, recovery.observe(transport).lookup(HOST));
        // Subsequent snapshots wrap the same physical network in a new endpoint.
        Endpoint later = new Endpoint();
        route.set(selected("sensitive", false, later));
        try (Socket first = transport.createSocket(); Socket second = transport.createSocket()) {
            assertTrue(first.getTcpNoDelay());
            assertTrue(second.getTcpNoDelay());
        }
        assertEquals(1, endpoint.queries);
        assertEquals(2, endpoint.sockets);
        assertEquals(0, later.sockets);
        assertEquals(0, ordinaryQueries);
        assertTrue(transport.bound());
        assertTrue(transport.alternate());
        assertFalse(transport.ethernet());
        assertEquals(Collections.singletonList("cloud_route=wifi_recovery"), log);
    }

    @Test public void boundDnsFailureCannotSendOnTheDefaultRoute() {
        endpoint.fail = true;
        route.set(selected("lan", true, endpoint));
        assertThrows(UnknownHostException.class, () -> recovery.observe(transport).lookup(HOST));
        assertSame(route.get(), recovery.failedRoute());
        assertThrows(IOException.class, transport::createSocket);
        assertEquals(0, ordinaryQueries);
        assertEquals(0, endpoint.sockets);
    }

    @Test public void switchOrProxyAfterLookupFencesOldAnswerBeforeConnect() throws Exception {
        route.set(selected("lan", true, endpoint));
        recovery.observe(transport).lookup(HOST);
        assertTrue(transport.ethernet());
        route.set(selected("wifi", false, new Endpoint()));
        assertThrows(IOException.class, transport::createSocket);
        route.set(selected("lan", true, null));
        assertThrows(IOException.class, transport::createSocket);
        route.set(SprutDnsRecovery.Route.unknown());
        assertThrows(IOException.class, transport::createSocket);
        assertEquals(0, endpoint.sockets);
        assertEquals(0, ordinaryQueries);
    }

    @Test public void unboundVpnProxyAndUnknownRoutesKeepTheSystemPath() throws Exception {
        route.set(selected("vpn", false, null));
        recovery.observe(transport).lookup(HOST);
        try (Socket socket = transport.createSocket()) { assertFalse(socket.isConnected()); }
        route.set(SprutDnsRecovery.Route.unknown());
        recovery.observe(transport).lookup(HOST);
        assertEquals(2, ordinaryQueries);
        assertFalse(transport.bound());
        assertFalse(transport.networkGone());
        assertEquals("cloud_route=system", log.get(0));
    }

    @Test public void onlyFailedEthernetCanSelectWifiForABoundedWindow() {
        SprutCloudTransport.Policy policy = new SprutCloudTransport.Policy();
        assertFalse(policy.seekWifi("lan", 0));
        policy.failed(selected("lan", true, null), false, 1); // System proxy, unbound.
        assertFalse(policy.seekWifi("lan", 2));
        policy.failed(selected("lan", true, endpoint), false, 100);
        assertFalse(policy.seekWifi("other", 101));
        assertFalse(policy.seekWifi("lan", 99));
        assertTrue(policy.seekWifi("lan", 100));
        assertTrue(policy.seekWifi("lan", 120099));
        assertFalse(policy.seekWifi("lan", 120100));
        policy.failed(selected("lan", true, endpoint), false, 120200);
        policy.clear(); // Ethernet WebSocket opened.
        assertFalse(policy.seekWifi("lan", 120201));
    }

    @Test public void slowLookupCanSeekAnAlternateButCannotRetireWithoutARealImprovement()
            throws Exception {
        SprutCloudTransport.Policy policy = new SprutCloudTransport.Policy();
        route.set(selected("lan", true, endpoint));
        recovery.observe(host -> {
            SprutDnsRecovery.Route pending = recovery.activeOrigin();
            policy.inspectSlowDns(pending, 700, 5699);
            assertFalse(policy.seekWifi("lan", 5699));
            policy.inspectSlowDns(pending, 700, 5700);
            assertTrue(policy.seekWifi("lan", 5700));
            assertFalse(recovery.retireIfNetworkImproved(pending));
            assertFalse(recovery.retireIfNetworkImproved(
                    new SprutDnsRecovery.Route(true, "wifi", false)));
            return transport.lookup(host);
        }).lookup(HOST);
        assertTrue(transport.ethernet());
        assertEquals(1, endpoint.queries);
        assertEquals(0, ordinaryQueries);
    }

    @Test public void staleEthernetAnswerCannotWinAgainstConfirmedWifiDuringLookup() {
        SprutCloudTransport.Policy policy = new SprutCloudTransport.Policy();
        route.set(selected("lan", true, endpoint));
        assertThrows(UnknownHostException.class, () -> recovery.observe(host -> {
            policy.inspectSlowDns(recovery.activeOrigin(), 100, 5500);
            assertTrue(policy.seekWifi("lan", 5500));
            Endpoint wifi = new Endpoint();
            wifi.alternate = true;
            route.set(selected("wifi", false, wifi));
            assertTrue(recovery.retireIfNetworkImproved(route.get()));
            return transport.lookup(host);
        }).lookup(HOST));
        assertEquals(0, ordinaryQueries);
        assertEquals(0, endpoint.sockets);
        assertNull(recovery.failedRoute());
        assertThrows(IOException.class, transport::createSocket);
    }

    @Test public void rejectedPlatformBindingRestoresSystemRoutingOnTheNextAttempt() {
        SprutCloudTransport.Policy policy = new SprutCloudTransport.Policy();
        policy.failed(selected("lan", true, endpoint), false, 100);
        assertTrue(policy.seekWifi("lan", 101));
        policy.bindingUnavailable(110);
        policy.failed(selected("lan", true, endpoint), false, 110);
        assertTrue(policy.systemOnly(111));
        assertFalse(policy.seekWifi("lan", 111));
        assertFalse(policy.systemOnly(120110));
        assertFalse(policy.seekWifi("lan", 120110));
    }

    @Test public void alternateDnsOrSocketFailureAllowsEthernetAgain() {
        SprutCloudTransport.Policy policy = new SprutCloudTransport.Policy();
        Endpoint wifi = new Endpoint();
        wifi.alternate = true;
        policy.failed(selected("lan", true, endpoint), false, 100);
        policy.failed(selected("wifi", false, wifi), false, 200);
        assertFalse(policy.seekWifi("lan", 201));
        policy.failed(selected("lan", true, endpoint), false, 300);
        policy.failed(null, true, 400);
        assertFalse(policy.seekWifi("lan", 401));
    }

    @Test public void authLossRequiresConsecutiveConfirmedMissesOnTheBoundNetwork()
            throws Exception {
        route.set(selected("lan", true, endpoint));
        recovery.observe(transport).lookup(HOST);
        SprutCloudTransport.LossCheck loss = new SprutCloudTransport.LossCheck();
        route.set(selected("wifi", false, new Endpoint()));
        assertFalse(loss.confirmed(transport.networkGone()));
        endpoint.absent = true;
        assertFalse(loss.confirmed(transport.networkGone()));
        endpoint.denied = true;
        assertFalse(loss.confirmed(transport.networkGone()));
        endpoint.denied = false;
        assertFalse(loss.confirmed(transport.networkGone()));
        assertTrue(loss.confirmed(transport.networkGone()));
    }
}
