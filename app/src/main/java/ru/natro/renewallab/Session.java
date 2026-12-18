package ru.natro.renewallab;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.io.IOException;
import java.nio.ByteBuffer;

/** One observer per screen or service. Use monotonic clocks only. */
final class Session {
    private static final long STABLE_MS=2000, DEBOUNCE_MS=10000;
    private String currentKey, currentGroup, handledGroup;
    private long changed, handledAt, gone=-1;
    private boolean consumed;
    private long previousSleep=-1;
    private String readBackGroup;

    // elapsedRealtime includes suspend, uptimeMillis does not. A blocked main thread,
    // a wall-clock correction or an unlock broadcast alone cannot start a new visit.
    static boolean deepSleep(long before,long after) {
        return before>=0 && after-before>=DEBOUNCE_MS;
    }
    boolean resumed(long sleep) {
        boolean wake=deepSleep(previousSleep,sleep);
        previousSleep=sleep;
        if(wake) interrupted();
        return wake;
    }
    void requireReadBack(String group) { readBackGroup=group; }
    boolean readBackOnly(String group) { return group.equals(readBackGroup); }
    void completedReadBack(String group) {
        if(readBackOnly(group)) readBackGroup=null;
    }

    // A network handle can change even when the iPhone hands out exactly the same
    // addresses. Only a completed or explicitly stopped check can suppress a duplicate.
    void observe(String key, String group, long now) {
        if (key==null) {
            if (currentKey!=null) gone=now;
            currentKey=null;
            currentGroup=null;
            return;
        }
        if (key.equals(currentKey)) return;
        currentKey=key;
        currentGroup=group;
        changed=now;
        boolean shortLoss=gone>=0 && now-gone<DEBOUNCE_MS;
        consumed=group.equals(handledGroup) && (shortLoss || now-handledAt<DEBOUNCE_MS);
        gone=-1;
    }

    boolean due(long now) { return currentKey!=null && !consumed && now-changed>=STABLE_MS; }

    // A dismissed dialog must not consume the next real network's check.
    void suppressCurrent() { consumed=true; }

    void handled(long now) {
        consumed=true;
        handledGroup=currentGroup;
        handledAt=now;
    }

    void interrupted() {
        currentKey=null;
        currentGroup=null;
        handledGroup=null;
        gone=-1;
        consumed=false;
    }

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
