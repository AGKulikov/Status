/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.music;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.SystemClock;

/** One bounded opportunity for the already running online creation during boot.
 * No request, PLAY, queue replacement, retry, or persistent setting is performed. */
public final class ColdStartWaveGrace {
    private static final long BOOT_LIMIT_MS=120000, ARM_LIMIT_MS=20000;
    private static Context context;
    private static long armedAt=-1, deadline=-1;
    private static boolean used;
    private ColdStartWaveGrace() {}
    static synchronized void arm(Context owner,boolean coldBoot,long requestDeadline) {
        try {
            long now=SystemClock.elapsedRealtime();
            if(!coldBoot) { context=null;deadline=-1;return; }
            if(used || armedAt>=0 || now<0 || now>BOOT_LIMIT_MS || requestDeadline<=now)return;
            context=owner.getApplicationContext();armedAt=now;
            deadline=Math.min(BOOT_LIMIT_MS,Math.min(requestDeadline,now+ARM_LIMIT_MS));
        } catch(Throwable ignored) { context=null;deadline=-1; }
    }
    public static synchronized long delay(long nativeDelay) {
        long effective=nativeDelay;String reason="NATIVE_UNCHANGED";
        try {
            long now=SystemClock.elapsedRealtime();
            if(used)reason="BUDGET_USED";
            else if(armedAt<0 || context==null)reason="NOT_ARMED";
            else {
                used=true;
                if(now<armedAt || now>=deadline)reason="BOOT_WINDOW_EXPIRED";
                else if(nativeDelay!=5000)reason="NATIVE_DELAY_UNREVIEWED";
                else if(!validated(context))reason="NETWORK_UNVERIFIED";
                else {
                    long afterQuery=SystemClock.elapsedRealtime();
                    effective=afterQuery<now?nativeDelay:Math.max(nativeDelay,Math.min(10000,deadline-afterQuery));
                    reason=effective>nativeDelay?"COLD_BOOT_VALIDATED_GRACE":"BOOT_WINDOW_EXPIRED";
                }
                context=null;
            }
            NativeWaveDiagnostics.onCreationDelay(reason,nativeDelay,effective);
        } catch(Throwable ignored) { return nativeDelay; }
        return effective;
    }
    private static boolean validated(Context owner) {
        try {
            ConnectivityManager cm=(ConnectivityManager)owner.getSystemService(Context.CONNECTIVITY_SERVICE);
            if(cm==null)return false;
            Network network=cm.getActiveNetwork();
            NetworkCapabilities caps=network==null?null:cm.getNetworkCapabilities(network);
            return caps!=null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                && !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL);
        }catch(Throwable ignored){return false;}
    }
}
