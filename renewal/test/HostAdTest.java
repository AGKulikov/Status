package ru.natro.renewallab;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** Synthetic packet tests. No bind, multicast or network lookup. */
public final class HostAdTest {
    private static final String ID = "b2345020-08a8-31e4-970f-1392e61db01f";
    private static final String SERVICE = "_remotepairing-pairable-host._tcp.local";
    private static final String[] TXT = {"name=Natro Auto", "identifier=" + ID, "authTag=AAAAAAAA"};
    private static final int PORT = 58712;
    private static int assertions;

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Check " + (assertions + 1));
        assertions++;
    }

    private static String part(DataInputStream in) throws IOException {
        byte[] data = new byte[in.readUnsignedByte()];
        in.readFully(data);
        return new String(data, StandardCharsets.US_ASCII);
    }

    private static String name(DataInputStream in) throws IOException {
        StringBuilder s = new StringBuilder();
        for (String p = part(in); !p.isEmpty(); p = part(in)) {
            if (s.length() > 0) s.append('.');
            s.append(p);
        }
        return s.toString();
    }

    private static void verify(byte[] ad, int ttl, Inet4Address local) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(ad));
        check(in.readInt() == 0x8400 && in.readInt() == 4 && in.readInt() == 0);
        String inst = ID + "." + SERVICE, host = ID + ".local";
        String[] owners = {SERVICE, inst, inst, host};
        int[] types = {12, 33, 16, 1};
        for (int i = 0; i < types.length; i++) {
            check(owners[i].equals(name(in)));
            check(in.readUnsignedShort() == types[i]);
            check(in.readUnsignedShort() == (i == 0 ? 1 : 0x8001));
            check(in.readInt() == ttl);
            int length = in.readUnsignedShort(), start = in.available();
            if (i == 0) {
                check(inst.equals(name(in)));
            } else if (i == 1) {
                check(in.readInt() == 0 && in.readUnsignedShort() == PORT && host.equals(name(in)));
            } else if (i == 2) {
                for (String field : TXT) check(field.equals(part(in)));
            } else {
                byte[] a = new byte[4];
                in.readFully(a);
                check(Arrays.equals(a, local.getAddress()));
            }
            check(start - in.available() == length);
        }
        check(in.available() == 0 && ad.length < 1400);
    }

    private static DatagramPacket question(Inet4Address from, String owner, int type) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(buf);
        out.writeInt(0);
        out.writeShort(1);
        out.writeInt(0);
        out.writeShort(0);
        for (String label : owner.split("[.]")) {
            out.writeByte(label.length());
            out.writeBytes(label);
        }
        out.writeByte(0);
        out.writeShort(type);
        out.writeShort(0x8001); // unicast-response bit
        return new DatagramPacket(buf.toByteArray(), buf.size(), from, 5353);
    }

    private static DatagramPacket knownQuestion(Inet4Address peer, String typeName, int type,
            byte[] ad, int ttl, boolean authority) throws IOException {
        DatagramPacket query = question(peer,typeName,type);
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        buf.write(query.getData());
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(ad));
        DataOutputStream out = new DataOutputStream(buf);
        in.skipBytes(12);
        for (int i=0; i<4; i++) {
            int start=ad.length-in.available();
            name(in);
            int rrtype=in.readUnsignedShort();
            int cls=ad.length-in.available();
            in.skipBytes(6);
            int n=in.readUnsignedShort();
            if (rrtype==type) {
                out.write(ad,start,cls-start);
                out.writeShort(1);
                out.writeInt(ttl);
                out.writeShort(n);
                out.write(ad,ad.length-in.available(),n);
                byte[] packet = buf.toByteArray();
                packet[authority?9:7]=1;
                return new DatagramPacket(packet,packet.length,peer,5353);
            }
            in.skipBytes(n);
        }
        throw new AssertionError("Missing test record");
    }

    public static void main(String[] args) throws IOException {
        Inet4Address local = (Inet4Address) InetAddress.getByAddress(new byte[]{(byte)192,0,2,20});
        Inet4Address peer = (Inet4Address) InetAddress.getByAddress(new byte[]{(byte)192,0,2,1});
        HostAd.Records r = new HostAd.Records(local, peer, PORT, ID, TXT);
        verify(r.hello, HostAd.TTL, local);
        verify(r.goodbye, 0, local);
        check(r.requestedBy(question(peer, SERVICE.toUpperCase(java.util.Locale.ROOT), 12)));
        check(r.requestedBy(question(peer, ID + "." + SERVICE, 33)));
        check(r.requestedBy(question(peer, ID + "." + SERVICE, 16)));
        check(r.requestedBy(question(peer, ID + ".local", 1)));
        check(r.requestedBy(question(peer, ID + ".local", 255)));
        check(!r.requestedBy(question(peer, "foreign.local", 1)));
        check(!r.requestedBy(question(peer, SERVICE, 33)));
        check(!r.requestedBy(question(peer, "_remotepairing._tcp.local", 12)));
        check(!r.requestedBy(question(local, SERVICE, 12)));
        check(!r.requestedBy(new DatagramPacket(r.hello, r.hello.length, peer, 5353)));
        DatagramPacket q = question(peer, SERVICE, 12);
        q.setPort(40000);
        check(!r.requestedBy(q));
        q.setPort(5353);
        byte[] full = q.getData();
        for (int size = 0; size < full.length; size++) {
            q.setLength(size);
            check(!r.requestedBy(q));
        }
        q.setLength(full.length);
        full[12] = (byte) 0xc0; full[13] = 12;
        check(!r.requestedBy(q)); // self pointer
        for (int type : new int[]{12,33,16,1}) {
            String owner=type==12?SERVICE:type==1?ID+".local":ID+"."+SERVICE;
            DatagramPacket known = knownQuestion(peer,owner,type,r.hello,(HostAd.TTL+1)/2,false);
            check(!r.requestedBy(known)); // fresh and identical
            check(r.requestedBy(knownQuestion(peer,owner,type,r.hello,(HostAd.TTL-1)/2,false)));
            check(r.requestedBy(knownQuestion(peer,owner,type,r.hello,HostAd.TTL,true)));
            check(r.requestedBy(question(peer,owner,type)));
        }
        HostAd.Records changed = new HostAd.Records(local,peer,PORT+1,ID,TXT);
        check(r.requestedBy(knownQuestion(peer,ID+"."+SERVICE,33,changed.hello,HostAd.TTL,false)));
        DatagramPacket nonZero=question(peer,SERVICE,12);
        nonZero.getData()[1]=7;
        nonZero.getData()[2]=1;
        check(r.requestedBy(nonZero));
        nonZero.getData()[2]=8;
        check(!r.requestedBy(nonZero));
        long elapsed = 0;
        check(HostAd.ANNOUNCEMENTS>=2 && HostAd.ANNOUNCEMENTS<=8);
        for (int i=1; i<HostAd.ANNOUNCEMENTS; i++) {
            long delay = java.util.concurrent.TimeUnit.NANOSECONDS.toSeconds(HostAd.interval(i));
            check(delay==(1L<<(i-1)) && delay<HostAd.TTL);
            elapsed+=delay;
        }
        check(elapsed+HostAd.TTL>100);
        for (String[] bad : new String[][]{{}, {"identifier=other"}, {TXT[1], TXT[1]},
                {TXT[1], "a=\n"}, {TXT[1], "a=" + new String(new char[254]).replace('\0', 'x')}}) {
            try {
                new HostAd.Records(local, peer, PORT, ID, bad);
                throw new AssertionError("Invalid TXT accepted");
            } catch (IOException expected) {
                check(true);
            }
        }
        System.out.println("HostAdTest OK (" + assertions + " assertions)");
    }
}
