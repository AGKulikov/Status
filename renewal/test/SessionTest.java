package ru.natro.renewallab;
import java.net.*;
import java.io.IOException;
public final class SessionTest {
    static int count;
    static void ok(boolean value) { if (!value) throw new AssertionError(count); count++; }
    private static Session failedVisit() {
        Session s=new Session();
        s.observe("1/A","A",0);
        ok(s.due(2000));
        s.handled(2000);
        ok(s.retryLater("1/A",3000)==10);
        return s;
    }
    private static void retryChecks() {
        Session s=new Session();
        ok(s.retryLater("1/A",0)==0);
        s.observe("1/A","A",100);
        ok(s.retryLater("1/A",110)==0); // not yet handled
        s.handled(2100);
        ok(s.retryLater("2/A",2200)==0); // stale callback
        long now=3000;
        for(int seconds:new int[]{10,30,90,180}) {
            ok(s.retryLater("1/A",now)==seconds);
            ok(s.retryPending());
            ok(s.retryLater("1/A",now+1)==0); // two failed families share a deadline
            now+=seconds*1000L;
            s.observe("1/A","A",now-1);
            ok(!s.due(now-1));
            ok(s.due(now));
            s.handled(now);
            ok(!s.retryPending() && !s.due(now));
            now+=7500; // delay starts after the last attempt finishes
        }
        ok(s.retryLater("1/A",now)==0 && !s.retryPending());
        ok(!s.due(now+3600000));
        for(int gap:new int[]{0,1,1000,5000,9999}) {
            Session reconnect=failedVisit();
            if(gap>0) reconnect.observe(null,null,4000);
            long back=4000+gap;
            reconnect.observe("2/A","A",back);
            ok(!reconnect.retryPending() && !reconnect.due(back+1999));
            ok(reconnect.due(back+2000));
            reconnect.handled(back+2000);
            ok(!reconnect.due(back+300000));
        }
        s.interrupted(); // manual or fresh start
        s.observe("1/A","A",now);
        ok(s.due(now+2000));
        s.handled(now+2000);
        ok(s.retryLater("1/A",now+3000)==10);
        s.interrupted();
        ok(!s.retryPending() && !s.due(now+13000));
        s=failedVisit();
        s.observe(null,null,4000);
        ok(!s.retryPending() && !s.due(13000));
        s.observe("2/A","A",14000);
        ok(!s.due(15999) && s.due(16000));
        s.handled(16000);
        ok(s.retryLater("2/A",16001)==10);
        s.observe("3/B","B",17000);
        ok(!s.retryPending() && !s.due(18999) && s.due(19000));
        s.handled(19000);
        ok(!s.due(26001)); // no old retry for a different phone
        s=failedVisit();
        ok(!s.resumed(500));
        ok(s.resumed(10500) && !s.retryPending());
        s.requireReadBack("A");
        s.observe("1/A","A",13000);
        ok(!s.due(14999) && s.due(15000));
        s.handled(15000);
        ok(s.retryLater("1/A",15100)==0); // wake readback has no Apple request
        s.completedReadBack("A");
        ok(!s.due(40000));
        s=failedVisit();
        s.suppressCurrent();
        ok(!s.retryPending() && !s.due(13000));
    }
    private static void wakeChecks() {
        Session s = new Session();
        ok(!s.resumed(123000)); // baseline after process creation
        s.observe("1/A","A",124000);
        ok(s.due(126000));
        s.handled(126000);
        ok(!s.resumed(123000)); // a long busy main thread is not sleep
        s.observe("1/A","A",190000);
        ok(!s.due(190000));
        ok(!s.resumed(132999)); // short suspend / network chatter
        ok(!s.due(200000));
        ok(s.resumed(142999));
        s.observe("1/A","A",210000); // same Wi-Fi, same OS handle
        ok(!s.due(211999));
        ok(s.due(212000));
        ok(!s.readBackOnly("A"));
        s.handled(212000);
        ok(!s.resumed(142999));
        s.observe("2/A","A",213000); // duplicate handle update after resume
        ok(!s.due(215000));
        ok(s.resumed(202999));
        s.requireReadBack("A"); // source started before suspend
        s.observe(null,null,275000);
        s.observe("3/A","A",276000);
        ok(s.due(278000) && s.readBackOnly("A"));
        s.handled(278000);
        s.interrupted(); // read was interrupted, still no second request
        ok(s.readBackOnly("A") && !s.readBackOnly("B"));
        s.completedReadBack("B");
        ok(s.readBackOnly("A"));
        s.observe("4/A","A",278500);
        ok(s.due(280500));
        s.handled(280500);
        s.completedReadBack("A");
        ok(!s.readBackOnly("A") && !s.due(350000));
    }
    public static void main(String[] args) throws Exception {
        wakeChecks();
        retryChecks();
        Session s = new Session();
        s.observe(null, null, 100);
        ok(!s.due(100));
        s.observe("1/A","A",200);
        ok(!s.due(2199));
        s.observe("1/A","A",2200);
        ok(s.due(2200));
        s.handled(2400);
        ok(!s.due(4000));
        s.observe(null,null,5000);
        ok(!s.due(5000));
        s.observe("2/A","A",6000);
        ok(!s.due(8500));
        ok(!s.due(30000));
        s.observe(null,null,32000);
        s.observe("3/A","A",41999);
        ok(!s.due(44000)); // gap <10 s, previous operation finished
        s.observe(null,null,45000);
        s.observe("4/A","A",55000);
        ok(!s.due(56999));
        ok(s.due(57000));
        s.interrupted();
        s.observe("5/A","A",57100);
        ok(!s.due(59099));
        ok(s.due(59100)); // interrupted read is retried even with same IPs
        s.handled(59200);
        s.observe("6/A","A",60000);
        ok(!s.due(62000));
        s.observe("7/A","A",69200);
        ok(s.due(71200)); // new handle, cooldown complete
        s.handled(71300);
        s.observe("7/B","B",71400);
        ok(s.due(73400)); // another endpoint
        s.handled(73500); // explicit stop blocks repetition on the same route
        s.observe("7/B","B",180000);
        ok(!s.due(180000));
        s.interrupted();
        s.observe(null,null,185000);
        s.observe("8/B","B",186000);
        ok(s.due(188000));
        s.suppressCurrent();
        ok(!s.due(188100));
        s.observe("9/B","B",188200);
        ok(s.due(190200));
        Inet4Address local=(Inet4Address)InetAddress.getByAddress(new byte[]{(byte)172,20,10,2});
        ok(Session.target("172.20.10.1",local,28).isSiteLocalAddress());
        for (String bad : new String[]{"172.20.10.2","172.20.10.0","172.20.10.15","172.20.10.16",
                "172.20.10.256","10.0.0.3","172.20.10.01","0","host","127.0.0.1","172.20.10.-1","172.20.10.1."}) {
            try { Session.target(bad,local,28); throw new AssertionError(bad); }
            catch (IOException expected) { count++; }
        }
        System.out.println("Session: " + count + " checks");
    }
}
