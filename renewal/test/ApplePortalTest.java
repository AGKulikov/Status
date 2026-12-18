package ru.natro.renewallab;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;

/** Exercise the Java/JNI boundary without connecting to Apple or a phone. */
public final class ApplePortalTest {
    static final String TEAM="ABCD123456";
    static final Profiles.Entry TARGET=entry(TEAM,Profiles.TEST+"."+TEAM);
    static int checks;
    static Profiles.Entry entry(String team,String bundle) {
        return new Profiles.Entry("Test",null,team+"."+bundle,team,"fixture");
    }
    static void ok(boolean v) { if(!v) throw new AssertionError("check "+(checks+1)); checks++; }
    static void erased(byte[] b) { ok(Arrays.equals(b,new byte[b.length])); }
    interface Attempt { void run() throws Cycle.SourceFailure; }
    static void refused(Attempt a,int code) {
        try { a.run(); throw new AssertionError("accepted "+code); }
        catch(Cycle.SourceFailure e) { ok(e.code==code); ok(e.getMessage().equals(ApplePortal.failure(code).getMessage())); }
    }
    public static void main(String[] args) throws Exception {
        byte[] name={65},pass={66},otp={49,50,51,52,53,54};
        byte[] session=ApplePortal.exchange((user,p,bytes,team,bundle,o)->{
            ok(team.equals(TEAM) && bundle.equals(TARGET.bundle()));
            ok(bytes==null && user==name && pass==p);
            ApplePortal.Callbacks cb=(ApplePortal.Callbacks)o;
            byte[] code=cb.askCode();
            ok(code==otp);
            ApplePortal.wipe(code); // simulate caller clearing JNI input
            byte[] saved={6,7};
            ok(cb.saveSession(saved));
            ApplePortal.wipe(saved);
            return 0;
        },TARGET,()->true,name,pass,null,()->otp);
        erased(name); erased(pass); erased(otp);
        ok(Arrays.equals(session,new byte[]{6,7}));
        byte[] profile=ApplePortal.exchange((u,p,s,t,b,o)->{
            ok(u==null && p==null && s==session && b.equals(Profiles.TEST));
            byte[] sent={48,9};
            ok(((ApplePortal.Callbacks)o).receive(sent));
            ApplePortal.wipe(sent);
            return 0;
        },entry(TEAM,Profiles.TEST),()->true,null,null,session,null);
        erased(session); ok(Arrays.equals(profile,new byte[]{48,9}));
        AtomicBoolean valid=new AtomicBoolean(true);
        byte[] late={7};
        refused(()->ApplePortal.exchange((u,p,s,t,b,o)->{
            ok(((ApplePortal.Callbacks)o).receive(new byte[]{48}));
            valid.set(false);
            return 0;
        },TARGET,valid::get,null,null,late,null),7);
        erased(late);
        ApplePortal.Client forbidden=(u,p,s,t,b,o)->{ throw new AssertionError("unexpected I/O"); };
        for(Profiles.Entry entry:new Profiles.Entry[]{null,entry("X",Profiles.TEST),
               entry(TEAM,Profiles.TEST+".OTHER"),entry(TEAM,"ru.natro.kx11ancshelper")}) {
            byte[] secret={5};
            refused(()->ApplePortal.exchange(forbidden,entry,()->true,null,null,secret,null),5);
            erased(secret);
        }
        refused(()->ApplePortal.exchange(forbidden,TARGET,()->false,null,null,new byte[]{1},null),7);
        refused(()->ApplePortal.exchange(forbidden,TARGET,()->true,null,null,new byte[65537],null),3);
        refused(()->ApplePortal.exchange(forbidden,TARGET,()->true,new byte[321],new byte[]{1},null,()->null),1);
        refused(()->ApplePortal.exchange((u,p,s,t,b,o)->{
            ApplePortal.Callbacks cb=(ApplePortal.Callbacks)o;
            ok(cb.askCode()==null && !cb.receive(new byte[]{1}));
            return 0;
        },TARGET,()->true,null,null,new byte[]{1},null),7);
        refused(()->ApplePortal.exchange((u,p,s,t,b,o)->{
            ApplePortal.Callbacks cb=(ApplePortal.Callbacks)o;
            ok(cb.receive(new byte[]{1}) && !cb.receive(new byte[]{2}));
            return 0;
        },TARGET,()->true,null,null,new byte[]{1},null),7);
        refused(()->ApplePortal.exchange((u,p,s,t,b,o)->{
            ApplePortal.Callbacks cb=(ApplePortal.Callbacks)o;
            ok(!cb.receive(new byte[Trial.MAX+1]));
            return 0;
        },TARGET,()->true,null,null,new byte[]{1},null),7);
        valid.set(true);
        byte[] pin={6,5,4,3,2,1};
        refused(()->ApplePortal.exchange((u,p,s,t,b,o)->{
            ApplePortal.Callbacks cb=(ApplePortal.Callbacks)o;
            ok(cb.askCode()==null);
            return 7;
        },TARGET,valid::get,new byte[]{3},new byte[]{4},null,()->{valid.set(false);return pin;}),7);
        erased(pin);
        for(int i=1;i<=9;i++) {
            final int error=i;
            byte[] secret={5};
            refused(()->ApplePortal.exchange((u,p,s,t,b,o)->error,TARGET,()->true,null,null,secret,null),i);
            erased(secret);
        }
        byte[] secret={6};
        refused(()->ApplePortal.exchange((u,p,s,t,b,o)->{throw new ErrorFromNative();},
            TARGET,()->true,null,null,secret,null),9);
        erased(secret);
        Profiles.Entry arbitrary=new Profiles.Entry("App",null,TEAM+".org.any.Reader",TEAM,
            "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA");
        byte[] batch={7,8};
        byte[] renewed=ApplePortal.exchangeAll((u,p,s,t,b,o)->{
            ok(t.equals(TEAM) && b.equals("@all/org.any.Reader") && s==batch);
            ok(((ApplePortal.Callbacks)o).receive(new byte[]{48,7}));
            return 0;
        },arbitrary,()->true,null,null,batch,null);
        erased(batch); ok(renewed.length==2);
        refused(()->ApplePortal.exchange(forbidden,arbitrary,()->true,null,null,new byte[]{9},null),5);
        for(String id:new String[]{"*.all","com.apple.Trusted","@all/org.other.App","bad..name"}) {
            Profiles.Entry invalid=new Profiles.Entry("App",null,TEAM+"."+id,TEAM,arbitrary.digest);
            refused(()->ApplePortal.exchangeAll(forbidden,invalid,()->true,null,null,new byte[]{9},null),5);
        }
        System.out.println("ApplePortalTest: "+checks+" checks, no network");
    }
    static final class ErrorFromNative extends LinkageError {}
}
