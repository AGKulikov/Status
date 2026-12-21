// SPDX-License-Identifier: GPL-3.0-or-later
package dezz.status.widget.phone.transport.v2;

import static dezz.status.widget.phone.transport.v2.AndroidCentralRoute.*;
import static dezz.status.widget.phone.transport.v2.BleRouteEffect.Type.*;
import static dezz.status.widget.phone.transport.v2.GattResultV2.SUCCESS;

/** JVM replay of the 21 Dec phone.txt final boot. Synthetic callbacks after wait 23. */
public class AncsReplay21 {
    static void check(boolean ok,String text) {
        if (!ok) throw new AssertionError(text);
    }
    static boolean has(BleRouteTransition<State> t, BleRouteEffect.Type kind) {
        return t.effects.stream().anyMatch(e -> e.type == kind);
    }
    static State taken(BleRouteTransition<State> t) {
        check(t.accepted,"transition ignored: " + t.state.phase);
        return t.state;
    }
    static State rediscover(BleRouteTransition<State> t) {
        check(t.effects.stream().filter(e -> e.type == DISCOVER_SERVICES).count()==1, "discovery count");
        check(!has(t,CLOSE_GATT) && !has(t,CONNECT_GATT), "unexpected reconnect");
        State s=taken(t);
        check(s.phase==Phase.DISCOVERING, "discovery");
        return s;
    }
    static State inventory(State s,boolean helper) {
        var inventory=new IphoneGattInventoryV2(helper,helper,helper,helper,helper,true,true,true,true,true);
        var t=servicesDiscovered(s,s.expected,inventory,true);
        check(has(t,SUBSCRIBE_GATT_SERVICE_CHANGED) && !has(t,READ_PEER_PROOF)
                && !has(t,SUBSCRIBE_ANCS_NOTIFICATION_SOURCE),"inventory response");
        return taken(t);
    }
    static State absent(State s,long delay) {
        s=inventory(s,false);
        var t=serviceChangedSubscribed(s,s.expected,SUCCESS);
        check(!has(t,READ_PEER_PROOF) && !has(t,ARM_ANCS_PARSER) && !has(t,SUBSCRIBE_ANCS_NOTIFICATION_SOURCE)
                && !has(t,SUBSCRIBE_ANCS_DATA_SOURCE) && !has(t,CLOSE_GATT), "unexpected delivery or close");
        check(t.effects.stream().filter(e -> e.type==ARM_DEADLINE && e.delayMillis==delay).count()==1, "delay "+delay);
        s=taken(t);
        check(s.phase==Phase.WAIT_HELPER_PUBLICATION && s.helperServiceMissing()
                && !s.notificationsReady() && !s.isReady() && s.consecutiveFailures==0, "wait");
        return s;
    }
    static void recovery(String cause,State s,long expectedOwner) {
        s=inventory(s,true);
        var t=serviceChangedSubscribed(s,s.expected,SUCCESS);
        check(has(t,READ_PEER_PROOF) && !t.state.notificationsReady(), "must verify peer");
        s=taken(t);
        check(s.phase==Phase.VERIFYING_PEER, "verification phase");
        check(!peerProof(s,s.expected,null,SUCCESS).state.notificationsReady(), "absent proof");
        var proof=new IphoneBlePeerProof(IphoneBleProtocolV2.VERSION, IphoneBleMode.ANDROID_CENTRAL,
                BlePeerRole.IPHONE_HELPER_PERIPHERAL,"synthetic-helper",true,true,true);
        s=taken(peerProof(s,s.expected,proof,SUCCESS));
        s=taken(routeControlSubscribed(s,s.expected,SUCCESS));
        s=taken(telemetrySubscribed(s,s.expected,SUCCESS));
        s=taken(notificationSourceSubscribed(s,s.expected,SUCCESS));
        s=taken(dataSourceSubscribed(s,s.expected,SUCCESS));
        check(s.isReady() && s.notificationsReady() && s.activeOwnerId==expectedOwner, "synthetic ready");
        System.out.println("PASS synthetic "+cause+" -> VERIFYING_PEER -> valid proof + subscriptions -> READY; no proof -> blocked");
    }
    public static void main(String[] args) {
        State s=taken(start(new IphoneTransportStartRequest(new BleRouteEpoch(214L,1L),"AA:BB:CC:DD:EE:FF",
                "",true,0L,IphoneAcquisitionModeV2.ENROLLED_LE_IDENTITY)));
        s=taken(startupQuietElapsed(s,s.expected,true));
        s=rediscover(connected(s,s.expected,true));
        var owner=s.expected;
        long[] fast={2000,4000,6000,9000,15000,20000};
        long elapsed=0;
        for(int i=0;i<23;i++) {
            long delay=i<fast.length?fast[i]:30000;
            s=absent(s,delay);
            check(s.activeOwnerId==owner.ownerId, "owner");
            if(i<22) { elapsed+=delay; s=rediscover(deadline(s,s.expected)); }
        }
        System.out.println("PASS observed 23x ANCS visible / F201 absent / Service Changed CCCD OK, 22 timer expiries ("+elapsed+" ms nominal), "+s.phase+", same owner, no proof/notifications, next 30000 ms");
        State timer=rediscover(deadline(s,s.expected));
        recovery("late F201 after timer",timer,owner.ownerId);
        State immediate=rediscover(serviceChanged(s,owner));
        check(!deadline(immediate,s.expected).accepted,"stale timer");
        recovery("late F201 on Service Changed",immediate,owner.ownerId);
        State extra=absent(immediate,2200);
        check(!serviceChanged(extra,owner).accepted,"duplicate indication");
        recovery("F201 2200 ms after Service Changed",rediscover(deadline(extra,extra.expected)),owner.ownerId);
    }
}
