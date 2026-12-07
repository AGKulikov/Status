/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/** Process-only admission fence; an installer lease never changes a user setting. */
public final class PhoneInstallPauseGate {
    public interface Participant {
        void pauseForInstall();
        void resumeAfterInstall();
    }
    public static final PhoneInstallPauseGate PROCESS = new PhoneInstallPauseGate();
    private final Set<Participant> participants =
            Collections.newSetFromMap(new IdentityHashMap<Participant, Boolean>());
    private Object lease;

    /** Register BEFORE creating a worker/owner, including controllers not yet published by service. */
    public synchronized boolean admit(Participant participant) {
        participants.add(participant);
        return lease == null;
    }
    public synchronized void remove(Participant participant) { participants.remove(participant); }
    public synchronized boolean paused() { return lease != null; }

    public synchronized Object begin() {
        if (lease != null) throw new IllegalStateException("An installation is already pending");
        lease = new Object();
        return lease;
    }

    /** Potentially slow controller cleanup is called by the install worker, never the UI. */
    public void pauseParticipants(Object token) {
        final List<Participant> current;
        synchronized (this) {
            if (lease != token) return;
            current = new ArrayList<>(participants);
        }
        for (Participant participant : current) {
            synchronized (this) { if (lease != token) return; }
            participant.pauseForInstall();
        }
    }

    /** Clears admission synchronously even if an earlier controller Binder call is stalled. */
    public Runnable release(Object token) {
        final List<Participant> current;
        synchronized (this) {
            if (token == null || lease != token) return () -> { };
            lease = null;
            current = new ArrayList<>(participants);
        }
        return () -> {
            RuntimeException first = null;
            for (Participant participant : current) {
                try { participant.resumeAfterInstall(); }
                catch (RuntimeException failure) { if (first == null) first = failure; }
            }
            if (first != null) throw first;
        };
    }

    public void end(Object token) { release(token).run(); }
}
