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
    private static WifiCallback callback;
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

    /** Report initial admission and each completed wait, never an ordinary session poll. */
    static synchronized String release(long owner, long now, boolean initial) {
        String timing = initial ? "observed_wait_ms=unknown" : null;
        if (waitingSince >= 0 && owner == waitOwner && now >= waitingSince) {
            timing = "observed_wait_ms=" + (now - waitingSince) + ", fallback_polls=" + polls
                    + ", duplicate_deliveries=" + duplicates;
        }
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
            // A just-removed Ethernet entry may throw while the new default
            // Wi-Fi is already connected. One stale entry cannot veto the rest.
            Network active = null;
            try { active = cm.getActiveNetwork(); } catch (RuntimeException ignored) {}
            if (connectedWifi(cm, active)) return true;
            for (Network network : cm.getAllNetworks()) {
                if (network != null && !network.equals(active) && connectedWifi(cm, network))
                    return true;
            }
        } catch(RuntimeException ignored) { }
        return false;
    }

    private static boolean connectedWifi(ConnectivityManager cm, Network network) {
        if (network == null) return false;
        try {
            NetworkCapabilities caps = cm.getNetworkCapabilities(network);
            if (caps == null || !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return false;
            android.net.NetworkInfo info = cm.getNetworkInfo(network);
            return info != null && info.isConnected();
        } catch (RuntimeException removed) { return false; }
    }

    private static final class WifiCallback extends ConnectivityManager.NetworkCallback {
        private final Context context;
        private final java.util.function.BiConsumer<Runnable, Long> afterHandover;
        private boolean pending;
        private Network candidate;
        private int probes;
        // Cover the first five-second fallback period with the same six calls.
        // Once Android reports a handover use the original short retry interval.
        private static final long[] COLD_DELAYS = {350, 350, 500, 700, 1000, 1300};
        private boolean cold;
        // A missing first callback can also occur after several 5s alarm periods.
        // Only the first three distinct fallback polls can fill that gap, with
        // three in-process checks apiece. No new alarm or preparation attempt.
        private int coveredPoll;
        private int lateChecks;
        private void coverLateConnection() {
            if (candidate != null || pending || polls < 1 || polls > 3 || coveredPoll >= polls) return;
            coveredPoll = polls;
            lateChecks = 3;
            scheduleProbe();
        }

        WifiCallback(Context context, java.util.function.BiConsumer<Runnable, Long> afterHandover) {
            this.context = context;
            this.afterHandover = afterHandover;
        }

        // Called only under the watcher lock. A probe queued before the handover
        // belongs to the new burst instead of competing with a second timer.
        private void scheduleProbe() {
            if (pending) return;
            if (lateChecks > 0) {
                lateChecks--;
                pending = true;
                afterHandover.accept(() -> changed(null, false), 1_250L);
            } else if (probes < COLD_DELAYS.length) {
                pending = true;
                afterHandover.accept(() -> changed(null, false), cold ? COLD_DELAYS[probes] : 350L);
            }
        }

        private void rearm(boolean firstWait) {
            cold = firstWait;
            lateChecks = 0;
            probes = 0;
            scheduleProbe();
        }

        private void changed(Network network, boolean available) {
            Runnable run;
            synchronized (MediaAutoResumeWifi.class) {
                if (network == null) pending = false;
                if (callback != this || ready == null) return;
                if (network == null) {
                    probes++;
                } else if (!pending || (available && !network.equals(candidate))) {
                    cold = false;
                    lateChecks = 0;
                    candidate = network;
                    probes = 0;
                }
                if (!connected(context)) {
                    scheduleProbe();
                    return;
                }
                run = ready;
                ready = null;
            }
            run.run();
        }

        @Override public void onLost(Network network) {
            synchronized (MediaAutoResumeWifi.class) {
                // An explicit loss ends this availability even if the same netId
                // comes back. A late loss from an older network has no effect.
                if (callback == this && network.equals(candidate)) candidate = null;
            }
        }
        @Override public void onAvailable(Network network) { changed(network, true); }
        @Override public void onCapabilitiesChanged(Network network, NetworkCapabilities caps) {
            changed(network, false);
        }
        // NetworkInfo can still be CONNECTING while addresses and routes arrive.
        @Override public void onLinkPropertiesChanged(Network network, LinkProperties properties) {
            changed(network, false);
        }
    }

    static synchronized void await(Context context, Runnable action,
                                   java.util.function.BiConsumer<Runnable, Long> afterHandover) {
        boolean firstWait = callback == null && waitingSince >= 0;
        boolean rearming = callback != null && ready == null;
        ready = action;
        if (callback == null) {
            try {
                manager = context.getSystemService(ConnectivityManager.class);
                if (manager == null) return;
                callback = new WifiCallback(context, afterHandover);
                manager.registerNetworkCallback(new NetworkRequest.Builder().clearCapabilities()
                        .addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), callback);
            } catch (RuntimeException ignored) { clearSubscription(); return; }
        }
        // Close the check/register race. The caller serializes execution with boot cancellation.
        if (ready != null && connected(context)) {
            ready = null;
            action.run();
        } else if (ready != null && (firstWait || rearming)) {
            // ECARX may omit the very first availability callback as well as
            // the next one after a drop. Use the existing six-probe budget.
            // A duplicate alarm must not start another probe chain.
            callback.rearm(firstWait && callback.candidate == null);
        } else if (ready != null && waitingSince >= 0) {
            callback.coverLateConnection();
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
