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
        long now, lookupDuration;
        boolean alternate, fail, absent, denied;
        @Override public List<InetAddress> lookup(String host) throws UnknownHostException {
            assertEquals(HOST, host);
            queries++;
            now += lookupDuration;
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

    @Test public void bothDefaultAndAlternateWifiAreEligibleForTheDrainingEthernetGuard()
            throws Exception {
        assertFalse(transport.wifi());
        for (boolean alternate : new boolean[]{false, true}) {
            endpoint.alternate = alternate;
            route.set(selected("wifi", false, endpoint));
            recovery.observe(transport).lookup(HOST);
            assertTrue(transport.wifi());
        }
        endpoint.alternate = false;
        route.set(selected("wired", true, endpoint));
        recovery.observe(transport).lookup(HOST);
        assertFalse(transport.wifi());
        route.set(new SprutDnsRecovery.Route(true, "system", true));
        recovery.observe(transport).lookup(HOST);
        assertFalse(transport.wifi());
        assertEquals(0, endpoint.sockets);
    }

    @Test public void dec24WifiReturnDuringInspectionDiscardsStaleWiredSample() throws Exception {
        SprutDnsRecovery.Route wifi = selected("wifi", false, endpoint);
        SprutDnsRecovery.Route wired = selected("ethernet", true, new Endpoint());
        assertTrue(wired.improvesOn(wifi));
        assertSame(wifi, SprutCloudTransport.Policy.latestDefault(wired, wifi));
        assertFalse(SprutCloudTransport.Policy.latestDefault(wired, wifi).improvesOn(wifi));
        assertFalse(SprutCloudTransport.Policy.latestDefault(wired, SprutDnsRecovery.Route.unknown())
                .improvesOn(wifi));
        Endpoint alternate = new Endpoint();
        alternate.alternate = true;
        assertSame(wired, SprutCloudTransport.Policy.latestDefault(wired, selected("other", false, alternate)));
    }

    @Test public void dec24OnlyAnIndependentlyRecheckedBoundWifiMaySurviveEthernetHandover() throws Exception {
        SprutDnsRecovery.Route wifi = selected("wifi", false, endpoint);
        SprutDnsRecovery.Route ethernet = selected("ethernet", true, new Endpoint());
        Endpoint alternative = new Endpoint();
        alternative.alternate = true;
        assertTrue(SprutCloudTransport.Policy.transientWiredDefault(wifi, ethernet));
        assertTrue(SprutCloudTransport.Policy.sameUsableWifi(wifi, selected("wifi", false, alternative)));
        assertFalse(SprutCloudTransport.Policy.sameUsableWifi(wifi, selected("other", false, alternative)));
        assertFalse(SprutCloudTransport.Policy.sameUsableWifi(wifi, ethernet));
        assertFalse(SprutCloudTransport.Policy.sameUsableWifi(wifi, wifi));
        assertFalse(SprutCloudTransport.Policy.transientWiredDefault(ethernet, wifi));
        assertFalse(SprutCloudTransport.Policy.transientWiredDefault(wifi, SprutDnsRecovery.Route.unknown()));
        assertFalse(SprutCloudTransport.Policy.transientWiredDefault(null, ethernet));
        assertFalse(SprutCloudTransport.Policy.sameUsableWifi(wifi, null));
        assertFalse(SprutCloudTransport.Policy.sameUsableWifi(wifi, new SprutDnsRecovery.Route(
                true, "wifi", true, false, Collections.singletonList(InetAddress.getByAddress(new byte[]{10,1,0,1})), alternative)));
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

    @Test public void repeatedLongEthernetLookupsCoolDownButWifiCanClaimTheTicket() throws Exception {
        SprutCloudTransport timed = new SprutCloudTransport(recovery, host -> ANSWER,
                log::add, () -> endpoint.now);
        SprutCloudTransport.Policy policy = new SprutCloudTransport.Policy();
        // Both four-failure sequences in the Dec 25 recording. Simulate the
        // resolver itself, independently of the delay before onDisconnected.
        for (long[] durations : new long[][]{{20_017,20_020,20_017,20_017},
                {20_019,20_020,20_023,20_011}}) {
            long[] floors = {5_000,45_000,90_000,90_000};
            endpoint.fail = true;
            for (int i = 0; i < durations.length; i++) {
                SprutDnsRecovery.Route wired = selected("lan", true, endpoint);
                route.set(wired);
                endpoint.lookupDuration = durations[i];
                int before = endpoint.queries;
                assertThrows(UnknownHostException.class, () -> recovery.observe(timed).lookup(HOST));
                assertEquals(before + 1, endpoint.queries);
                assertEquals(durations[i], timed.failedLookupMillis());
                assertSame(wired, recovery.failedRoute());
                policy.failed(wired, false, endpoint.now, timed.failedLookupMillis());
                assertEquals(floors[i], policy.retryDelay(wired, wired.retryDelay(1_000L)));
                assertTrue(policy.seekWifi("lan", endpoint.now + floors[i] - 1));
                endpoint.now += floors[i];
            }
            SprutDnsRecovery.Route wifi = selected("wifi", false, endpoint);
            assertTrue(wifi.improvesOn(route.get()));
            assertEquals(1_000, policy.retryDelay(wifi, 1_000));
            SprutReconnectGate gate = new SprutReconnectGate();
            long ticket = gate.arm();
            assertTrue(gate.take(ticket));
            assertFalse(gate.take(ticket));
            endpoint.fail = false;
            route.set(wifi);
            assertEquals(ANSWER, recovery.observe(timed).lookup(HOST));
            assertEquals(0L, timed.failedLookupMillis());
            policy.resetFailures();
        }
    }

    @Test public void fastReplyNewServerAndUnboundFailureBreakLongTimeoutStreak() throws Exception {
        SprutCloudTransport.Policy policy = new SprutCloudTransport.Policy();
        SprutDnsRecovery.Route wired = selected("lan", true, endpoint);
        policy.failed(wired, false, 20_000, 20_000);
        policy.failed(wired, false, 45_000, 18_999);
        assertEquals(15_000L, policy.retryDelay(wired, 5_000));
        policy.failed(wired, false, 80_000, 20_000);
        assertEquals(30_000L, policy.retryDelay(wired, 5_000));
        SprutDnsRecovery.Route changed = new SprutDnsRecovery.Route(true, "lan", true,
                true, Collections.singletonList(InetAddress.getByAddress(new byte[]{10,0,0,2})), endpoint);
        policy.failed(changed, false, 130_000, 20_000);
        assertEquals(5_000L, policy.retryDelay(changed, 5_000));
        policy.failed(null, false, 131_000, 20_000);
        policy.failed(changed, false, 154_000, 20_000);
        assertEquals(5_000L, policy.retryDelay(changed, 5_000));
    }

    @Test public void fourWiredDnsTimeoutsCannotPenalizeReturningWifiOrNewDns() {
        SprutCloudTransport.Policy policy = new SprutCloudTransport.Policy();
        long[] expected = {5_000, 15_000, 30_000, 60_000, 60_000};
        long time = 0;
        SprutDnsRecovery.Route previous = null;
        for (long delay : expected) {
            SprutDnsRecovery.Route route = selected("ethernet", true, endpoint);
            policy.failed(route,false,time += 20_000);
            assertEquals(delay, policy.retryDelay(route,route.retryDelay(1000)));
            assertEquals(1000, policy.retryDelay(previous,1000));
            assertTrue(selected("wifi",false,endpoint).improvesOn(route));
            assertTrue(policy.seekWifi("ethernet",time+delay));
            previous = route;
            time += delay;
        }
        SprutDnsRecovery.Route wifi = selected("wifi", false, endpoint);
        policy.failed(wifi, true, time);
        assertEquals(1000, policy.retryDelay(wifi,1000));
        assertFalse(policy.seekWifi("ethernet",time));
    }

    @Test public void repeatedEthernetFailuresBackOffWithoutPenalizingANewPath() throws Exception {
        SprutCloudTransport.Policy policy = new SprutCloudTransport.Policy();
        SprutDnsRecovery.Route first = selected("ethernet", true, endpoint);
        // A slow lookup was already inspected before DNS actually failed in the field.
        policy.inspectSlowDns(first, 0, 5_500);
        policy.failed(first, false, 20_014);
        assertEquals(5_000L, policy.retryDelay(first, first.retryDelay(2_100L)));
        SprutDnsRecovery.Route second = selected("ethernet", true, endpoint);
        policy.failed(second, false, 45_034);
        assertEquals(15_000L, policy.retryDelay(second, second.retryDelay(4_339L)));
        assertEquals(5_000L, policy.retryDelay(first, 5_000L));
        assertTrue(policy.seekWifi("ethernet", 45_035));
        SprutDnsRecovery.Route third = selected("ethernet", true, endpoint);
        policy.failed(third, false, 80_034);
        assertEquals(30_000L, policy.retryDelay(third, 8_200L));
        assertEquals(34_000L, policy.retryDelay(third, 34_000L));
        // A different DNS server on the same physical network may work again.
        SprutDnsRecovery.Route changed = new SprutDnsRecovery.Route(true, "ethernet", true,
                true, Collections.singletonList(InetAddress.getByAddress(new byte[]{10,0,0,2})), endpoint);
        policy.failed(changed, false, 80_035);
        assertEquals(5_000L, policy.retryDelay(changed, 5_000L));
        SprutDnsRecovery.Route moved = selected("other", true, endpoint);
        policy.failed(moved, false, 80_036);
        assertEquals(5_000L, policy.retryDelay(moved, 5_000L));
    }

    @Test public void resetOrStaleFailuresDoNotDelayRecovery() {
        SprutCloudTransport.Policy policy = new SprutCloudTransport.Policy();
        SprutDnsRecovery.Route path = selected("ethernet", true, endpoint);
        policy.failed(path, false, 0);
        policy.failed(path, false, 120_000);
        assertEquals(5_000L, policy.retryDelay(path, 5_000L));
        policy.failed(path, false, 120_010);
        assertEquals(15_000L, policy.retryDelay(path, 5_000L));
        policy.resetFailures();
        assertEquals(5_000L, policy.retryDelay(path, 5_000L));
        policy.failed(path, false, 120_020);
        assertEquals(5_000L, policy.retryDelay(path, 5_000L));
        policy.failed(path, false, 120_030);
        policy.clear();
        assertFalse(policy.seekWifi("ethernet", 120_031));
        assertEquals(5_000L, policy.retryDelay(path, 5_000L));
        policy.failed(path, false, 120_041);
        policy.failed(null, false, 120_042);
        policy.failed(path, false, 120_043);
        assertEquals(5_000L, policy.retryDelay(path, 5_000L));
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

    @Test public void validationDuringBlockedEthernetOnlyAdvancesWifiInspection() throws Exception {
        SprutCloudTransport.Policy policy = new SprutCloudTransport.Policy();
        route.set(selected("lan",true,endpoint));
        recovery.observe(host -> {
            SprutDnsRecovery.Route pending = recovery.activeOrigin();
            assertFalse(policy.mayInspectEarly(pending,250,1249));
            assertFalse(policy.seekWifi("lan",1249));
            assertTrue(policy.mayInspectEarly(pending,250,1250));
            policy.confirmAlternate(pending, pending, 250, 1250);
            policy.confirmAlternate(pending, SprutDnsRecovery.Route.unknown(), 250, 1250);
            policy.confirmAlternate(pending, selected("wifi",false,endpoint), 250, 1250);
            assertFalse(policy.seekWifi("lan",1250));
            Endpoint alternate = new Endpoint();
            alternate.alternate = true;
            policy.confirmAlternate(pending, selected("wifi",false,alternate), 250, 1250);
            assertTrue(policy.seekWifi("lan",1250));
            assertFalse(policy.seekWifi("other",1250));
            assertFalse(recovery.retireIfNetworkImproved(pending));
            assertFalse(recovery.retireIfNetworkImproved(
                    new SprutDnsRecovery.Route(true,"wifi",false)));
            return transport.lookup(host);
        }).lookup(HOST);
        assertEquals(1,endpoint.queries);
        policy.bindingUnavailable(1300);
        assertFalse(policy.mayInspectEarly(route.get(),250,1500));
        assertFalse(policy.seekWifi("lan",1500));
    }
}
