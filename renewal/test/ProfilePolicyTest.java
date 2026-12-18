package ru.natro.renewallab;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;

/** Standalone comparison tests, independent of CMS signature tests. No live device data. */
public final class ProfilePolicyTest {
    // Disposable, self-signed EC certificate. No private key retained.
    private static final String CERT =
        "MIIBwjCCAWigAwIBAgIUaYI955O499L+HkuKZ+6SyBFWpsEwCgYIKoZIzj0EAwIwJzElMCMGA1UEAwwc"+
        "TGFiIFN5bnRoZXRpYyBEZXZlbG9wZXIgVGVzdDAeFw0yNjEyMTcwNTIyMDJaFw0yNzEyMTcwNTIyMDJa"+
        "MCcxJTAjBgNVBAMMHExhYiBTeW50aGV0aWMgRGV2ZWxvcGVyIFRlc3QwWTATBgcqhkjOPQIBBggqhkjO"+
        "PQMBBwNCAARy6qIRDmHDWbY3VOl3wYF/Qx0NTJlHKY9G3vQOGkiYd40zkv0/AqkVVxPJ9GWQaDVyC7W2"+
        "+rTaIiWDLUPcoN1ho3IwcDAdBgNVHQ4EFgQUKnrl12bcFCeGLgvxgS/OQQrJ+IQwHwYDVR0jBBgwFoAU"+
        "Knrl12bcFCeGLgvxgS/OQQrJ+IQwDAYDVR0TAQH/BAIwADATBgNVHSUEDDAKBggrBgEFBQcDAzALBgNV"+
        "HQ8EBAMCB4AwCgYIKoZIzj0EAwIDSAAwRQIhAMfs53BxbqM5Pyff/1IIUAQiD2+IvSHRaFy1jgiXoKi4"+
        "AiBzkfoZSoxjUFpYW60zSTFsYdTCQNCrOP++3IT5IvS3Kw==";
    private static final String TEAM="TEST000111", PREFIX="TEST222333";
    private static final String APP=PREFIX+".ru.natro.installtest."+TEAM;
    private static final String PHONE="0123ABCD-1111222233334444";
    private static final String OTHER="0123456789abcdef0123456789abcdef01234567";
    private static final String UUID1="ab01ba23-4567-8901-2345-678901234567";
    private static final String UUID2="ff01ba23-4567-8901-2345-678901234567";
    private static final long NOW=Instant.parse("2027-01-02T12:00:00Z").toEpochMilli();
    private static final String DTD="<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\""
        +" \"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">";
    private static final String START="<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"+DTD
        +"\n<plist version=\"1.0\"><dict>";
    private static final String END="</dict></plist>";
    private static final String GET="<key>get-task-allow</key><true/>";
    private static final String TEAM_KEY="<key>com.apple.developer.team-identifier</key>"+str(TEAM);
    private static final String EXTRA="<key>groups</key><array><string>a</string></array>";
    private static final String COMMON=
        "<key>Platform</key><array><string>iOS</string></array>"+
        "<key>ApplicationIdentifierPrefix</key><array>"+str(PREFIX)+"</array>"+
        "<key>TeamIdentifier</key><array>"+str(TEAM)+"</array>"+
        "<key>ProvisionedDevices</key><array>"+str(PHONE)+"</array>"+
        "<key>DeveloperCertificates</key><array><data>"+CERT+"</data></array>"+
        "<key>TimeToLive</key><integer>7</integer>"+
        "<key>Entitlements</key><dict><key>application-identifier</key>"+str(APP)+GET+TEAM_KEY+EXTRA+"</dict>";
    private static final String OLD=profile(UUID1,"01","08"), NEXT=profile(UUID2,"02","09");

    private static String str(String s) { return "<string>"+s+"</string>"; }
    private static String profile(String uuid,String creation,String expiry) {
        return START+"<key>UUID</key>"+str(uuid)+
            "<key>CreationDate</key><date>2027-01-"+creation+"T10:00:00Z</date>"+
            "<key>ExpirationDate</key><date>2027-01-"+expiry+"T10:00:00Z</date>"+
            COMMON+END;
    }
    private static byte[] bytes(String s) { return s.getBytes(StandardCharsets.UTF_8); }
    private static int count;
    private static void check(boolean ok) {
        if(!ok) throw new AssertionError("ProfilePolicy check "+(count+1));
        count++;
    }
    private static void test(boolean allowed,String old,String candidate,String phone,long now) {
        String error=ProfilePolicy.reject(bytes(old),bytes(candidate),phone,now);
        check(allowed==(error==null) && (error==null || (!error.isEmpty() &&
            !error.contains(PHONE) && !error.contains(TEAM) && !error.contains(PREFIX)
            && !error.contains(UUID2) && !error.contains("untrusted"))));
    }
    private static void bad(String s) { test(false,OLD,s,PHONE,NOW); }
    private static void bothBad(String a,String b) {
        test(false,OLD.replace(a,b),NEXT.replace(a,b),PHONE,NOW);
    }
    private static String repeat(String value,int count) {
        StringBuilder result=new StringBuilder();
        for(int i=0;i<count;i++) result.append(value);
        return result.toString();
    }
    public static void main(String[] args) {
        test(true,OLD,NEXT,PHONE,NOW);
        test(true,OLD,NEXT,PHONE.toLowerCase(Locale.ROOT),NOW);
        test(true,OLD,NEXT,null,NOW);
        test(true,OLD,NEXT,"",NOW);
        test(true,OLD,NEXT.replace(DTD,"").replace(GET+TEAM_KEY,TEAM_KEY+GET),PHONE,NOW);
        test(true,OLD,NEXT.replace(CERT,"\n"+CERT.substring(0,48)+"\r\n\t"+CERT.substring(48)),PHONE,NOW);
        test(true,OLD.replace(PHONE,OTHER),NEXT.replace(PHONE,OTHER),OTHER,NOW);
        test(true,OLD.replace(APP,PREFIX+".ru.natro.installtest"),NEXT.replace(APP,PREFIX+".ru.natro.installtest"),PHONE,NOW);
        test(true,OLD,NEXT,PHONE,Instant.parse("2027-01-08T10:01:00Z").toEpochMilli());
        test(true,OLD,NEXT,PHONE,Instant.parse("2027-01-02T10:00:00Z").toEpochMilli());
        test(false,OLD,NEXT,PHONE,Instant.parse("2027-01-09T10:00:00Z").toEpochMilli());
        test(false,OLD,NEXT,PHONE,NOW-86400000L);
        bad(OLD);
        bad(NEXT.replace(UUID2,UUID1.toUpperCase(Locale.ROOT)));
        bad(NEXT.replace(UUID2,"untrusted"));
        bad(NEXT.replace(UUID2,"00000000-0000-0000-0000-000000000000"));
        bad(profile(UUID2,"02","08"));
        bad(profile(UUID2,"02","07"));
        bad(profile(UUID2,"01","09"));
        bad(profile(UUID2,"02","32"));
        bad(profile(UUID2,"02","01"));
        bad(NEXT.replace("10:00:00Z","25:00:00Z"));
        bad(NEXT.replace("CreationDate","synthetic"));
        bad(NEXT.replace("ExpirationDate","synthetic"));
        bad(NEXT.replace("UUID","synthetic"));
        test(false,OLD.replace("2027-01-01","2027-02-01"),NEXT,PHONE,NOW);
        test(false,OLD.replace("2027-","2028-"),NEXT.replace("2027-","2028-"),PHONE,
            Instant.parse("2028-01-02T12:00:00Z").toEpochMilli());

        bothBad("iOS","macOS");
        bothBad(APP,PREFIX+".ru.natro.kx11ancshelper."+TEAM);
        bothBad(APP,PREFIX+".ru.natro.installtest.TEST999000");
        bothBad(APP,PREFIX+".ru.natro.installtest."+TEAM+".extension");
        bothBad(APP,PREFIX+".*");
        bothBad(APP,TEAM+".ru.natro.installtest."+TEAM);
        bothBad("TeamIdentifier","synthetic");
        bothBad("ApplicationIdentifierPrefix","synthetic");
        bothBad(TEAM_KEY,"");
        bothBad(TEAM_KEY,TEAM_KEY.replace(TEAM,PREFIX));
        bothBad(GET,"");
        bothBad(GET,GET.replace("true","false"));
        bothBad(GET,GET+"<key>beta-reports-active</key><true/>");
        bothBad(END,"<key>ProvisionsAllDevices</key><true/>"+END);
        bad(NEXT.replace(PREFIX,"TEST999111"));
        bad(NEXT.replace(TEAM,"TEST999111"));
        bad(NEXT.replace(EXTRA,""));
        bad(NEXT.replace(EXTRA,EXTRA.replace(str("a"),str("a")+str("b"))));
        bad(NEXT.replace(EXTRA,EXTRA.replace(str("a"),"<true/>")));
        bad(NEXT.replace(EXTRA,EXTRA+"<key>another</key><string>untrusted</string>"));
        test(false,OLD,NEXT,OTHER,NOW);
        test(false,OLD,NEXT,PHONE+" ",NOW);
        bad(NEXT.replace(PHONE,OTHER));
        bothBad(PHONE,"untrusted");
        bothBad(str(PHONE),"");
        bothBad("ProvisionedDevices","other");
        bothBad(str(PHONE),str(PHONE)+str(PHONE.toLowerCase(Locale.ROOT)));
        String multiple=NEXT.replace(str(PHONE),str(PHONE)+str(OTHER));
        test(true,OLD,multiple,PHONE,NOW);
        test(false,OLD,multiple,"",NOW);
        test(false,OLD,NEXT.replace(PHONE,OTHER),"",NOW);
        test(false,OLD.replace(str(PHONE),str(PHONE)+str(OTHER)),multiple,"",NOW);
        bothBad("DeveloperCertificates","other");
        bothBad("<data>"+CERT+"</data>","");
        bothBad(CERT,"AQID");
        bothBad(CERT,CERT+"====");
        bothBad(CERT,"!!");
        bothBad(CERT,CERT+"</data><data>"+CERT);
        bad(NEXT.replace(CERT,CERT.replace("MIIBwj","MIICwj")));
        bad(NEXT.replace(CERT,CERT+"</data><data>AQID"));

        bothBad(TEAM_KEY,TEAM_KEY+TEAM_KEY);
        bothBad(COMMON,COMMON+COMMON);
        bothBad(EXTRA,EXTRA+"<key>nested</key><dict><key>a</key><true/><key>a</key><true/></dict>");
        bothBad(GET,GET+"<key>broken</key>");
        bothBad(GET,GET+"<key>broken</key><string><true/></string>");
        bothBad(GET,GET+"<key>broken</key><unknown/>");
        bothBad(GET,GET+"<key>broken</key><true x=\"0\"/>");
        bothBad(GET,GET+"untrusted");
        bothBad("<true/>","<true>false</true>");
        bothBad(DTD,"<!DOCTYPE plist SYSTEM \"file:///untrusted\">");
        bothBad(DTD,"<!DOCTYPE plist [<!ENTITY a SYSTEM \"file:///untrusted\">]>");
        bothBad(DTD,"<!DOCTYPE plist [<!ENTITY a \"abc\">]>");
        bothBad(DTD,DTD+DTD);
        bothBad("<dict><key>UUID","<dict><?untrusted data?><key>UUID");
        bothBad(str("a"),repeat("<array>",33)+str("a")+repeat("</array>",33));
        bothBad(str("a"),repeat(str("a"),8200));
        bad(NEXT+END);
        bad(NEXT.replace(str("a"),str(repeat("a",16385))));
        bad(NEXT.replace(str("a"),str(repeat("a",1048576))));
        check(ProfilePolicy.reject(null,bytes(NEXT),PHONE,NOW)!=null);
        check(ProfilePolicy.reject(bytes(OLD),new byte[]{(byte)0xff},PHONE,NOW)!=null);
        System.out.println("ProfilePolicy: "+count+" checks");
    }
}
