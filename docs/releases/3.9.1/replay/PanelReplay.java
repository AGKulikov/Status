/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.instrument;

import static dezz.status.widget.driver.DriverClimateIgnitionPolicy.*;
import java.util.*;
import java.util.function.*;

/** Virtual clock only. No signals sent to Android or the vehicle. */
public final class PanelReplay implements InstrumentPanelLaunchCoordinator.Scheduler, InstrumentWakeRecovery.Host {
    private record Job(long time, Runnable task) {}
    private final PriorityQueue<Job> queue = new PriorityQueue<>(Comparator.comparingLong(Job::time));
    private final InstrumentWakeRecovery wake = new InstrumentWakeRecovery(this, this);
    private long time;
    private boolean ready, priority, running;
    private int sends;

    public long now() { return time; }
    public void after(long ms, Runnable task) { queue.add(new Job(time+ms,task)); }
    public void trace(String message) {}
    public boolean mayProbe(int display) { return ready; }
    public void present(int display, BooleanSupplier current, Consumer<Boolean> complete) {
        if (!current.getAsBoolean() || display != 2 || priority || !ready || !running)
            throw new AssertionError("Unexpected presentation");
        sends++;
        complete.accept(true);
    }
    void advance(long ms) {
        long end=time+ms;
        while (!queue.isEmpty() && queue.peek().time<=end) {
            Job job=queue.remove();
            time=job.time;
            job.task.run();
        }
        time=end;
    }
    void cycle(int variant, Random rng, boolean overlap) {
        wake.watch(2);
        wake.vendor(null,true,false);
        wake.ignition(ACC);
        advance(rng.nextInt(600_001));
        wake.ignition(ON);
        wake.ignition(START);
        advance(rng.nextInt(5000));
        running=true;
        wake.ignition(DRIVE);
        advance(rng.nextInt(30_001));
        wake.vendor(true,true,true);
        advance(overlap ? rng.nextInt(75_001) : 1000 + rng.nextInt(74_001));
        ready=true;
        wake.vendor(true,true,true);
        advance(rng.nextInt(800));
        // An older probe can already have succeeded before a disable or a power cycle.
        // Check separately that it never posts again after revocation.
        int previous=sends;
        if ((!overlap && previous!=0) || previous>1) throw new AssertionError("Precondition");
        switch (variant) {
            case 0 -> { running=false; wake.ignition(OFF); }
            case 1 -> wake.watch(-1);
            case 2 -> { priority=true; wake.vendor(true,false,true); }
            case 3 -> { priority=true; wake.vendor(true,false,true); advance(5000);
                        priority=false; wake.vendor(true,true,true); }
            case 4 -> { wake.watch(2,true); ready=false; wake.ignition(DRIVE); advance(1300);
                        ready=true; wake.vendor(true,true,true); }
            case 5 -> { for(int i=0;i<10;i++) { wake.ignition(DRIVE); advance(250); } }
        }
        advance(130_000);
        int expected=variant<3?previous:(variant==4?previous+1:1);
        if (sends!=expected) throw new AssertionError("Variant "+variant+" sent "+sends);
    }
    public static void main(String[] args) {
        Random rng=new Random(391);
        for(int i=0;i<12000;i++) new PanelReplay().cycle(i%6,rng,i>=6000);
        System.out.println("PanelReplay PASS 12000 virtual starts, 2000 per scenario");
    }
}
