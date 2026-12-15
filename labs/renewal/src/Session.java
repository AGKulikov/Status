package ru.natro.renewallab;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.io.IOException;
import java.nio.ByteBuffer;

/** A visit is local to the active diagnostic screen. No wall-clock expiry thresholds. */
final class Session {
    private String current, last;
    private long changed, gone = -1;
    boolean observe(String key, long now) {
        if (key == null) {
            if (current != null) gone = now;
            current = null;
            return false;
        }
        if (!key.equals(current)) {
            current = key;
            changed = now;
            if (gone >= 0 && now - gone >= 10000) last = null;
            gone = -1;
        }
        if (key.equals(last) || now - changed < 2000) return false;
        last = key;
        return true;
    }
    void manual() { last = current; }
    static Inet4Address target(String literal, Inet4Address local, int bits) throws IOException {
        if (literal == null || literal.length() > 15 || bits < 8 || bits > 30) throw new IOException();
        String[] parts = literal.split("\\.", -1);
        if (parts.length != 4) throw new IOException();
        byte[] ip = new byte[4];
        for (int i=0; i<4; i++) {
            if (!parts[i].matches("0|[1-9][0-9]{0,2}")) throw new IOException();
            int value = Integer.parseInt(parts[i]);
            if (value > 255) throw new IOException();
            ip[i] = (byte)value;
        }
        Inet4Address peer = (Inet4Address)InetAddress.getByAddress(ip);
        int src = ByteBuffer.wrap(local.getAddress()).getInt(), dst = ByteBuffer.wrap(ip).getInt();
        int mask = -1 << (32-bits);
        if (src == dst || !local.isSiteLocalAddress() || !peer.isSiteLocalAddress()
                || ((src ^ dst) & mask) != 0 || (dst & ~mask) == 0 || (dst & ~mask) == ~mask)
            throw new IOException();
        return peer;
    }
}
