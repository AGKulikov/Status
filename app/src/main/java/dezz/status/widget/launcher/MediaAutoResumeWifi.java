/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.launcher;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;

/** One transient watcher, installed only after the user's startup delay expires. */
final class MediaAutoResumeWifi {
    private static ConnectivityManager manager;
    private static ConnectivityManager.NetworkCallback callback;
    private static Runnable ready;
    private static long waitOwner, waitingSince = -1;
    private static int polls, duplicates;

    enum Wait { FIRST, POLL, DUPLICATE }

    /** An exact alarm and the in-process timer can both deliver the same pending attempt.
     * The first delivery has already moved the persisted poll deadline. A live Wi-Fi
     * event always bypasses this method. No in-memory evidence survives process death. */
    static synchronized Wait offline(long owner, long now, long nextDeadline) {
        if (waitingSince < 0 || waitOwner != owner || now < waitingSince) {
            waitOwner = owner;
            waitingSince = now;
            polls = duplicates = 0;
            return Wait.FIRST;
        }
        if (now < nextDeadline) {
            duplicates++;
            return Wait.DUPLICATE;
        }
        polls++;
        return Wait.POLL;
    }

    static synchronized String release(long owner, long now) {
        String timing = waitingSince >= 0 && owner == waitOwner && now >= waitingSince
                ? "observed_wait_ms=" + (now - waitingSince) + ", fallback_polls=" + polls
                        + ", duplicate_deliveries=" + duplicates
                : "observed_wait_ms=unknown";
        stop();
        return timing;
    }

    /** Diagnostic snapshot only. It does not replace the user's connected-Wi-Fi gate. */
    static String snapshot(Context context) {
        try {
            ConnectivityManager cm=context.getSystemService(ConnectivityManager.class);
            Network active=cm==null?null:cm.getActiveNetwork();
            NetworkCapabilities caps=active==null?null:cm.getNetworkCapabilities(active);
            return "wifi_connected="+connected(context)+", active_network="+(active!=null)
                    +", active_wifi="+(caps!=null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))
                    +", active_ethernet="+(caps!=null && caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
                    +", internet_capability="+(caps!=null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
                    +", validated="+(caps!=null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED));
        } catch(RuntimeException error) { return "network_snapshot_error="+error.getClass().getSimpleName(); }
    }

    static boolean connected(Context context) {
        try {
            ConnectivityManager cm=context.getSystemService(ConnectivityManager.class);
            if(cm==null)return false;
            for(Network network:cm.getAllNetworks()) {
                NetworkCapabilities caps=cm.getNetworkCapabilities(network);
                if(caps==null || !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))continue;
                android.net.NetworkInfo info=cm.getNetworkInfo(network);
                if(info!=null && info.isConnected())return true;
            }
        } catch(RuntimeException ignored) { }
        return false;
    }

    static synchronized void await(Context context, Runnable action,
                                   java.util.function.Consumer<Runnable> afterHandover) {
        ready=action;
        if(callback==null) {
            try {
                manager=context.getSystemService(ConnectivityManager.class);
                if(manager==null)return;
                ConnectivityManager.NetworkCallback next=new ConnectivityManager.NetworkCallback() {
                    private boolean pending;
                    private Network candidate;
                    private int probes;
                    // A null network marks our scheduled probe. A new onAvailable can
                    // arrive just before the previous network's sixth probe runs.
                    // Reuse that pending callback, but charge it to the new network.
                    private void changed(Network network, boolean available){
                        Runnable run;
                        synchronized(MediaAutoResumeWifi.class){
                            if(network==null)pending=false;
                            if(callback!=this || ready==null)return;
                            if(network==null){
                                probes++;
                            } else if(!pending || (available && !network.equals(candidate))){
                                candidate=network;
                                probes=0;
                            }
                            if(!connected(context)){
                                // At most six short probes per burst, with the 5 s
                                // fallback alarm left intact. Late properties and
                                // duplicate callbacks do not extend a pending burst.
                                if(!pending && probes < 6) {
                                    pending=true;
                                    afterHandover.accept(()->changed(null,false));
                                }
                                return;
                            }
                            run=ready;
                            ready=null;
                        }
                        run.run();
                    }
                    @Override public void onAvailable(Network network){changed(network,true);}
                    @Override public void onCapabilitiesChanged(Network network,NetworkCapabilities caps){changed(network,false);}
                    // NetworkInfo can still be CONNECTING during the initial callbacks.
                    // Check again when addresses/routes arrive instead of waiting for the poll.
                    @Override public void onLinkPropertiesChanged(Network network,LinkProperties properties){changed(network,false);}
                };
                callback=next;
                manager.registerNetworkCallback(new NetworkRequest.Builder().clearCapabilities()
                        .addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(),next);
            } catch(RuntimeException ignored) {clearSubscription();return;}
        }
        // Close the check/register race. The caller serializes execution with boot cancellation.
        if(ready!=null && connected(context)){
            ready=null;
            action.run();
        }
    }

    static synchronized void stop() {
        waitingSince = -1;
        clearSubscription();
    }

    private static void clearSubscription() {
        ConnectivityManager cm=manager;
        ConnectivityManager.NetworkCallback old=callback;
        callback=null;manager=null;ready=null;
        if(cm!=null && old!=null)try{cm.unregisterNetworkCallback(old);}catch(RuntimeException ignored){}
    }
}
