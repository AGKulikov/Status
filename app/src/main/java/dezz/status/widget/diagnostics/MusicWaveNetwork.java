/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.SystemClock;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Only the local default route. Never issue HTTP/DNS traffic based on a logcat line. */
final class MusicWaveNetwork {
    private static final ThreadPoolExecutor SAMPLER = new ThreadPoolExecutor(0, 1, 10,
            TimeUnit.SECONDS, new SynchronousQueue<>(), task -> {
                Thread thread = new Thread(task, "diagnostics-music-route");
                thread.setDaemon(true);
                return thread;
            }, new ThreadPoolExecutor.DiscardPolicy());

    private MusicWaveNetwork() {}

    // No queue. A slow Binder cannot block ingestion, the watchdog or the next episode.
    static void request(Context owner, long generation, long ticket, long requested) {
        try {
            SAMPLER.execute(() -> {
                try {
                    if (!DiagnosticJournal.isEnabled() || generation != MusicWaveDiagnostics.captureGeneration()) return;
                    ConnectivityManager cm = owner.getSystemService(ConnectivityManager.class);
                    if (cm == null) return;
                    Network network = cm.getActiveNetwork();
                    NetworkCapabilities caps = network == null ? null : cm.getNetworkCapabilities(network);
                    if (network != null && caps == null) return;
                    if (!java.util.Objects.equals(network, cm.getActiveNetwork())) return;
                    int mask = caps == null ? 0 :
                            (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? 1 : 0)
                            | (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ? 2 : 0)
                            | (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ? 4 : 0)
                            | (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ? 8 : 0);
                    boolean validated = caps != null
                            && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                            && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                            && !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL);
                    MusicWaveDiagnostics.networkSample(generation, ticket, requested,
                            SystemClock.elapsedRealtime(), network, mask, validated);
                } catch (RuntimeException ignored) { /* Inaccessible network state remains unknown. */ }
            });
        } catch (RuntimeException ignored) { /* Diagnostics cannot stop the watchdog. */ }
    }
}
