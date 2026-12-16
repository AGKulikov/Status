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
        test.cancel=false;
        Bridge sample = new Bridge(a,b,test);
        java.lang.reflect.Method receive=Bridge.class.getDeclaredMethod("receive",int.class,byte[].class);
        receive.setAccessible(true);
        java.lang.reflect.Method targets=Bridge.class.getDeclaredMethod("lookupTargets");
        targets.setAccessible(true);
        byte[] profile=InventoryTest.blob(InventoryTest.SIDE, InventoryTest.TEAM,
                "2026-12-22T18:02:10Z","fake");
        String tag=InventoryTest.mark(profile);
        receive.invoke(sample,2,profile);
        if (!targets.invoke(sample).equals(InventoryTest.NAME+"\n"+InventoryTest.SIDE)) throw new AssertionError();
        if (!java.util.Arrays.equals(profile,new byte[profile.length])) throw new AssertionError();
        byte[] reply=("OK"+InventoryTest.row(InventoryTest.SIDE,InventoryTest.TEAM)).getBytes("US-ASCII");
        receive.invoke(sample,3,reply);
        if (!java.util.Arrays.equals(reply,new byte[reply.length])) throw new AssertionError();
        if (sample.inventory().result()!=0 || !sample.inventory().compare(tag).contains("21:02:10 МСК"))
            throw new AssertionError();
        receive.invoke(sample,3,new byte[]{79,75});
        if (sample.inventory().result()!=37) throw new AssertionError();
        sample.clear();
        if (sample.inventory().hasTest()) throw new AssertionError();
        Bridge blocked=new Bridge(a,b,test);
        receive.invoke(blocked,2,new byte[]{0,1,2});
        if (!targets.invoke(blocked).equals("") || blocked.inventory().result()!=36) throw new AssertionError();
        System.out.println("JNI: 11 checks");
    }
}
