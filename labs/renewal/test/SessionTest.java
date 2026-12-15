package ru.natro.renewallab;
import java.net.*;
import java.io.IOException;
public final class SessionTest {
    static int count;
    static void ok(boolean value) { if (!value) throw new AssertionError(count); count++; }
    public static void main(String[] args) throws Exception {
        Session s = new Session();
        ok(!s.observe(null, 100));
        ok(!s.observe("A", 200)); ok(!s.observe("A", 2199)); ok(s.observe("A",2200));
        ok(!s.observe("A", 4000)); ok(!s.observe(null, 5000)); ok(!s.observe("A",6000));
        ok(!s.observe("A", 8500)); ok(!s.observe(null,9000)); ok(!s.observe("A",19000));
        ok(s.observe("A",21000)); ok(!s.observe("B",22000)); ok(s.observe("B",24000));
        ok(!s.observe("C",25000)); s.manual(); ok(!s.observe("C",31000));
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
