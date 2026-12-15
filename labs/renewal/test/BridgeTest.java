package ru.natro.renewallab;
import java.net.*;
public final class BridgeTest implements Bridge.Observer {
    boolean cancel;
    public boolean stopped() { return cancel; }
    public void phase(int i, String text) { throw new AssertionError(); }
    public void pin(String text) { throw new AssertionError(); }
    public static void main(String[] args) throws Exception {
        Inet4Address a=(Inet4Address)InetAddress.getByAddress(new byte[]{10,1,1,2});
        Inet4Address b=(Inet4Address)InetAddress.getByAddress(new byte[]{10,1,1,1});
        BridgeTest test=new BridgeTest();
        Bridge x = new Bridge(a,b,test);
        if (x.execute(5354,"","",new byte[]{1,2,3})!=20) throw new AssertionError();
        if (new Bridge(a,a,test).execute(0,"","",new byte[0])!=90) throw new AssertionError();
        test.cancel=true;
        if (x.execute(0,"","",new byte[0])!=98) throw new AssertionError();
        if (x.takeRecord()!=null || x.report().text.contains("UTC")) throw new AssertionError();
        System.out.println("JNI: 4 checks");
    }
}
