// SPDX-License-Identifier: GPL-3.0-or-later
package dezz.status.widget.instrument;

import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Launch admission only. No display, vehicle or Android services are accessed. */
final class Drive402 implements InstrumentWakeRecovery.Host, InstrumentPanelLaunchCoordinator.Scheduler {
    private record Job(long time, Runnable action) {}
    private final PriorityQueue<Job> jobs = new PriorityQueue<>(Comparator.comparingLong(Job::time));
    private final InstrumentWakeRecovery recovery = new InstrumentWakeRecovery(this, this);
    private long time;
    private int queries, resumes, requests, accepted;
    private boolean trace;

    public long now() { return time; }
    public void after(long delay, Runnable action) { jobs.add(new Job(time + delay, action)); }
    public void trace(String reason) { if (trace) System.out.println(time + " " + reason); }
    public boolean mayProbe(int display) { return false; }
    public void present(int display, BooleanSupplier current, Consumer<Boolean> complete) {
        throw new AssertionError("Unexpected presentation attempt");
    }
    public void resumeLaunch() { resumes++; }
    public boolean requestNavigationEvidence(int display, BooleanSupplier current) {
        if (!recovery.evidenceTargetAllowed(display, false) || !current.getAsBoolean()) return false;
        queries++;
        return true;
    }

    private void at(long target) {
        assert target >= time;
        while (!jobs.isEmpty() && jobs.peek().time() <= target) {
            Job job = jobs.remove();
            time = job.time();
            job.action().run();
        }
        time = target;
    }

    private void gate(long when, String reason) {
        at(when);
        requests++;
        if (recovery.admitLaunch(true, false, reason, false, time)) accepted++;
    }

    private void health(long... samples) {
        for (long sample : samples) {
            at(sample);
            recovery.navigationHealth(1, time, time);
        }
    }

    private void run(String path) {
        String host = "integration-host";
        String boot = "boot:android.intent.action.BOOT_COMPLETED";
        trace = path.equals("observed");
        at(14286);
        recovery.watch(2);
        recovery.vendor(null, false, false, false);
        gate(14289, host);
        at(14602);
        recovery.ignition(2097415);
        at(14662);
        recovery.vendor(null, true, false, true);
        at(14763);
        recovery.vendor(null, true, true, true);
        at(17417);
        recovery.action(33, 17379);
        gate(23491, boot);
        at(29495);
        assert queries == 1 && accepted == 0;
        // Only "observed" follows the recording without a synthetic intervention.
        switch (path) {
            case "both" -> {
                recovery.navigationReturned(29494, 29495);
                assert resumes == 1;
                gate(29496, "power-or-priority-return");
                assert accepted == 1;
                return;
            }
            case "stale-tab" -> recovery.navigationReturned(14513, 29495);
            case "only-tab" -> recovery.navigationReturned(29495, -1);
            case "unpaired-35" -> recovery.action(35, 29495);
        }
        gate(32988, boot);
        health(44771);
        gate(56311, host);
        health(59894, 75011, 90117, 105200, 120297, 135370, 150412);
        health(165555, 180728, 195796, 210873, 225938, 241032, 256079);
        health(271137, 286247, 301306, 316372, 331435, 346509, 361575);
        health(376644, 391675, 406734, 421781, 436867, 451949, 466976);
        health(482032, 497102, 512166, 527295, 542352, 557403, 572482);
        health(587543, 602658, 617735, 632797, 647881, 662943, 678019);
        health(693087, 708142, 723175);
        assert requests == 4 && queries == 1 && resumes == 0 && accepted == 0;
        assert !recovery.permitsRepair();
        if (path.startsWith("manual")) {
            if (path.equals("manual-camera")) recovery.vehiclePriority(true);
            if (path.equals("manual-menu")) recovery.vendor(null, false, true, true);
            boolean admitted = recovery.admitLaunch(false, false, "manual", false, time);
            assert admitted == path.equals("manual");
            System.out.println(path + " manualAdmitted=" + admitted);
        }
    }

    public static void main(String[] args) {
        if (!Drive402.class.desiredAssertionStatus()) throw new IllegalStateException("Use java -ea");
        for (String path : List.of("observed", "only-tab", "stale-tab", "unpaired-35",
                "both", "manual", "manual-camera", "manual-menu")) {
            Drive402 test = new Drive402();
            test.run(path);
            System.out.printf("%s requests=%d queries=%d resumes=%d automaticAccepted=%d%n",
                    path, test.requests, test.queries, test.resumes, test.accepted);
        }
    }
}
