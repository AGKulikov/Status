package ru.natro.renewallab;

/** Host JNI negative-path checks. No connection, account or device. */
final class ApplePortal {
    private static native int request(byte[] login,byte[] password,byte[] session,
                                      String team,String bundle,Object callback);
    static final String TEAM="ABCDE12345", BUNDLE="ru.natro.installtest";
    static final byte[] BAD={0};
    static int count;
    public byte[] askCode(){ throw new AssertionError("Unexpected challenge"); }
    public boolean saveSession(byte[] b){throw new AssertionError("Unexpected session");}
    public boolean receive(byte[] b){throw new AssertionError("Unexpected profile");}
    static void check(int expect,byte[] user,byte[] password,byte[] session,
                      String team,String bundle,Object cb){
        int code=request(user,password,session,team,bundle,cb);
        if(code!=expect) throw new AssertionError("Expected "+expect+", got "+code);
        count++;
    }
    public static void main(String[] args) {
        System.loadLibrary("natroportal");
        Object cb=new ApplePortal();
        check(1,null,null,null,TEAM,BUNDLE,cb);
        check(1,BAD,null,null,TEAM,BUNDLE,cb);
        check(1,BAD,BAD,BAD,TEAM,BUNDLE,cb);
        check(1,new byte[513],BAD,null,TEAM,BUNDLE,cb);
        check(1,BAD,new byte[1025],null,TEAM,BUNDLE,cb);
        check(1,null,null,new byte[65537],TEAM,BUNDLE,cb);
        check(1,null,null,BAD,TEAM,BUNDLE,null);
        check(1,null,null,BAD,null,BUNDLE,cb);
        check(1,null,null,BAD,TEAM,null,cb);
        check(1,null,null,BAD,TEAM,"ru.natro.kx11ancshelper",cb);
        check(1,null,null,BAD,TEAM,BUNDLE+".XYZAB12345",cb);
        check(3,null,null,BAD,TEAM,BUNDLE,cb);
        check(3,null,null,BAD,TEAM,BUNDLE+"."+TEAM,cb);
        check(3,null,null,BAD,TEAM,"@all/org.example.App.Extension",cb);
        check(1,null,null,BAD,TEAM,"@all/Com.Apple.Application",cb);
        check(1,null,null,BAD,TEAM,"@all/org.example.*",cb);
        check(1,null,null,BAD,TEAM,"@all/org..App",cb);
        check(1,null,null,BAD,TEAM,"@all/@all/org.example",cb);
        check(1,null,null,BAD,TEAM,"org.example.App",cb);
        System.out.println("Portal JNI: "+count+" checks (offline, no account)");
    }
}
