package ru.natro.renewallab;

import java.nio.charset.StandardCharsets;
import java.util.Random;

/** Only synthetic wire data and an injected clock. No phone or network required. */
public final class BonjourTest {
    private static final String TCP = "\004_tcp\005local\000";
    private static final String REMOTE = label("_remotepairing") + TCP;
    private static final String MOBILE = label("_apple-mobdev2") + TCP;
    private static final String LEGACY = label("_apple-mobdev") + TCP;
    private static final String INSTANCE = label("A.b") + REMOTE;
    private static final String HOST = "\005phone\005local\000";
    private static int checks;

    private static String label(String s) { return (char) s.length() + s; }
    private static String word(int n) { return "" + (char) (n >> 8) + (char) (n & 255); }
    private static String rr(String name, int type, int cls, int ttl, String data) {
        return name + word(type) + word(cls) + word(0) + word(ttl) + word(data.length()) + data;
    }
    private static byte[] bytes(String s) { return s.getBytes(StandardCharsets.ISO_8859_1); }
    private static byte[] response(String... answers) {
        return bytes(word(0) + word(0x8400) + word(0) + word(answers.length) +
                word(0) + word(0) + String.join("", answers));
    }
    private static String ptr(String service, String instance) { return rr(service, 12, 1, 10, instance); }
    private static String srv(String instance, int port) {
        return rr(instance, 33, 1, 10, word(0) + word(0) + word(port) + HOST);
    }
    private static String txt(String instance, String tag) {
        return rr(instance, 16, 1, 10, label("other=1") + label("Identifier=test") + label("authTag=" + tag));
    }
    private static void feed(Bonjour b, String... answers) {
        byte[] packet = response(answers);
        b.receive(packet, packet.length);
    }
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Bonjour #" + (checks + 1));
        checks++;
    }

    public static void main(String[] args) {
        long[] now = {100};
        Bonjour b = new Bonjour(() -> now[0]);
        check(b.query()[5] == 3 && !b.remoteSeen() && !b.lockdownSeen());
        feed(b, ptr(REMOTE, INSTANCE));
        check(b.remoteSeen() && b.remotePort() == 0 && b.query()[5] == 5);
        feed(b, srv(label("a.B") + REMOTE, 53900));
        check(b.remotePort() == 53900 && b.query()[5] == 4);
        feed(b, txt(label("other") + REMOTE, "ABCDEFGH"));
        check(b.remoteIdentifier().isEmpty() && b.remoteAuthTag().isEmpty());
        feed(b, txt(INSTANCE, "a+BCdef/"));
        check("test".equals(b.remoteIdentifier()) && "a+BCdef/".equals(b.remoteAuthTag()) && b.query()[5] == 3);
        feed(b, txt(INSTANCE, "12345678"));
        check(b.remoteAuthTag().isEmpty() && b.remoteIdentifier().isEmpty());
        feed(b, rr(INSTANCE, 16, 0x8001, 10, label("identifier=id") + label("AuthTag=12345678")));
        check("id".equals(b.remoteIdentifier()));
        feed(b, rr(INSTANCE, 16, 0x8001, 10, label("identifier=id") + label("authTag=x") + label("authTag=y")));
        check(b.remoteIdentifier().isEmpty());
        feed(b, srv(INSTANCE, 49999));
        check(b.remotePort() == -1);
        feed(b, rr(INSTANCE, 33, 0x8001, 8, word(0) + word(0) + word(55555) + HOST));
        check(b.remotePort() == 55555);
        now[0] += 8;
        check(b.remoteSeen() && b.remotePort() == 0);
        now[0] += 2;
        check(!b.remoteSeen());

        // A question, answer with compressed owner, two additional records.
        String q = REMOTE + word(12) + word(1);
        String ref = word(0xc000 | 12);
        String target = word(0xc000 | (12 + q.length() + 12));
        byte[] packet = bytes(word(0) + word(0x8400) + word(1) + word(1) + word(0) + word(2)
                + q + ptr(ref, label("A.b") + ref) + srv(target, 53900) + txt(target, "abcdefgh"));
        b.receive(packet, packet.length);
        check(b.remotePort() == 53900 && b.remoteAuthTag().equals("abcdefgh"));
        feed(b, rr(REMOTE, 12, 1, 0, INSTANCE));
        check(!b.remoteSeen() && b.remotePort() == 0 && b.remoteAuthTag().isEmpty());

        String m = label("x") + MOBILE, l = label("x") + LEGACY;
        feed(b, srv(m, 62078), ptr(REMOTE, m), ptr(REMOTE, label("nested") + INSTANCE));
        check(!b.remoteSeen() && b.lockdownPort() == 0);
        feed(b, ptr(MOBILE, m), ptr(LEGACY, l), srv(l, 62078));
        check(b.lockdownSeen() && b.lockdownPort() == 62078);
        feed(b, rr(m, 33, 1, 0, word(0) + word(0) + word(62078) + HOST));
        check(b.lockdownPort() == -1);
        feed(b, rr(MOBILE, 12, 1, 0, m));
        check(b.lockdownPort() == 62078);

        b = new Bonjour();
        feed(b, ptr(REMOTE, INSTANCE), srv(word(0xc000 | (12 + ptr(REMOTE, INSTANCE).length())), 53900));
        check(!b.remoteSeen()); // Compression pointer to itself. No partial update.
        feed(b, ptr(REMOTE, INSTANCE), rr(INSTANCE, 16, 1, 1, "\020x"));
        check(!b.remoteSeen());
        feed(b, rr(REMOTE, 12, 3, 5, INSTANCE), srv(INSTANCE, 53900));
        check(!b.remoteSeen());
        b.receive(null, 9);
        b.receive(packet, packet.length + 1);
        for (int n = 0; n < packet.length; n++) b.receive(packet, n);
        check(!b.remoteSeen());
        // A responder with nonzero multicast ID or TC still supplies useful answers.
        byte[] full = response(ptr(REMOTE, INSTANCE), srv(INSTANCE,53900), txt(INSTANCE, "abcd1234"));
        for (int flags : new int[]{0x8400, 0x8600, 0x87f0}) {
            full[1] = 2;
            full[2] = (byte)(flags >> 8);
            full[3] = (byte) flags;
            Bonjour receive = new Bonjour();
            receive.receive(full, full.length, false);
            check(!receive.remoteSeen()); // Wrong ID on the legacy socket.
            receive.receive(full, full.length, true);
            check(receive.remotePort() == 53900 && receive.remoteAuthTag().equals("abcd1234"));
        }
        full[1] = 0;
        for (int flags : new int[]{0x0400, 0x8c00, 0x8403}) {
            full[2] = (byte)(flags >> 8);
            full[3] = (byte) flags;
            Bonjour receive = new Bonjour();
            receive.receive(full, full.length);
            check(!receive.remoteSeen());
        }
        // The target referenced by a compressed SRV can start inside earlier
        // known RDATA. Opaque bytes must never acquire valid label boundaries.
        String alias = label("alias") + label("local") + (char)0;
        String nested = label("blue") + HOST;
        for (int type : new int[]{2,5,39,6,15,18,21,36,17,26,47,1,16,65000}) {
            String before = type==15 || type==18 || type==21 || type==36 || type==26 ? word(0) : "";
            String after = type==6 ? HOST + String.join("",java.util.Collections.nCopies(10,word(1)))
                    : type==17 || type==26 ? HOST : type==47 ? word(1)+(char)2 : "";
            String first = rr(alias,type,1,120,before+nested+after);
            int offset = 12 + alias.length() + 10 + before.length();
            Bonjour receive = new Bonjour();
            feed(receive, first, ptr(REMOTE,INSTANCE), rr(INSTANCE,33,1,120,
                    word(0)+word(0)+word(53900)+word(0xc000|offset)), txt(INSTANCE,"abcdefgh"));
            if (type==1 || type==16 || type==65000) check(!receive.remoteSeen());
            else check(receive.remotePort()==53900 && receive.remoteIdentifier().equals("test"));
        }
        Bonjour hostNames = new Bonjour();
        feed(hostNames, ptr(REMOTE,INSTANCE), rr(INSTANCE,33,1,120,
                word(0)+word(0)+word(53900)+label("notlocal")+(char)0));
        check(hostNames.remotePort()==0);
        feed(hostNames, rr(INSTANCE,33,1,120,word(0)+word(0)+word(53900)+nested));
        check(hostNames.remotePort()==53900);
        Bonjour broken = new Bonjour();
        feed(broken, ptr(REMOTE,INSTANCE),rr(alias,5,1,120,label("short")),srv(INSTANCE,53900));
        check(!broken.remoteSeen());

        Random random = new Random(37);
        for (int i = 0; i < 3000; i++) {
            byte[] mutated = packet.clone();
            mutated[random.nextInt(packet.length)] ^= (byte) (1 + random.nextInt(255));
            Bonjour fuzz = new Bonjour();
            fuzz.receive(mutated, mutated.length);
            fuzz.query(); fuzz.remoteIdentifier(); fuzz.remotePort(); fuzz.lockdownPort();
        }
        System.out.println("BonjourTest OK: " + checks + " checks, all truncations, 3000 mutations");
    }
}
