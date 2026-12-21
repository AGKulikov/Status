// SPDX-License-Identifier: GPL-3.0-or-later
package dezz.status.widget.instrument;
import java.util.*;
import java.util.function.*;
import static dezz.status.widget.instrument.InstrumentPanelLaunchCoordinator.*;

/** Pure replay of admission decisions. No Android, display, DIM or ADB. */
public final class History implements InstrumentWakeRecovery.Host, InstrumentPanelLaunchCoordinator.Host, InstrumentPanelLaunchCoordinator.Scheduler {
    record Event(long time, Runnable task) {}
    final PriorityQueue<Event> q = new PriorityQueue<>(Comparator.comparingLong(Event::time));
    long time;
    int release, before, after, resume, refresh, probes, dim, interrupted;
    boolean first;
    final InstrumentWakeRecovery wake = new InstrumentWakeRecovery(this, this);
    final InstrumentPanelLaunchCoordinator gate = new InstrumentPanelLaunchCoordinator(this, this);
    void at(long t) {
        assert t >= time;
        while(!q.isEmpty() && q.peek().time <= t) {
            Event e=q.remove(); time=e.time(); e.task().run();
        }
        time=t;
    }
    public long now(){ return time; }
    public void after(long d, Runnable r){ q.add(new Event(time+d,r)); }
    public void trace(String m){ if (Boolean.getBoolean("verbose")) System.err.println(time+" "+m); }
    public boolean mayProbe(int display){ return false; }
    public void present(int display,BooleanSupplier live,Consumer<Boolean> cb){ probes++; }
    public void resumeLaunch(){ resume++; }
    public boolean requestNavigationEvidence(int display,BooleanSupplier live){ refresh++; return true; }
    public void interruptLaunch(String reason){ interrupted++; gate.cancel(reason); }
    public boolean launchBusy(){ return gate.isPending(); }
    public Settings settings(){ return new Settings(true,true,2); }
    public boolean displayAvailable(int id){ return id==2; }
    public WindowState window(){ return WindowState.absent(); }
    public void prepareDim(BooleanSupplier allowed,Consumer<Boolean> result){
        assert allowed.getAsBoolean(); dim++;
        // Track the decision to prepare. Deliberately do not assert any SDK success.
    }
    public void startPanel(int d,BooleanSupplier current,BooleanSupplier allowed,Consumer<Boolean> result){ throw new AssertionError(); }
    public void reloadPanel(){ throw new AssertionError(); }

    private Object call(String method, Object... args) throws Exception {
        for(var m: InstrumentWakeRecovery.class.getDeclaredMethods())
            if(m.getName().equals(method) && m.getParameterCount()==args.length)
                return m.invoke(wake,args);
        throw new AssertionError(method);
    }
    void host(long t,boolean boot) throws Exception {
        at(t);
        String why=boot?"boot:android.intent.action.BOOT_COMPLETED":"integration-host";
        // 3.9.1/2 sent enabled autostarts directly to the coordinator.
        boolean accept = release<=392 || (release<400 ? (boolean)call("admit",true,false)
                 : (boolean)call("admitLaunch",true,false,why,boot,time));
        if(accept) {
            if(time<17808)before++; else after++;
            gate.request(true,false,why);
        }
    }
    void run(int v,boolean startEarly,boolean confirmed) throws Exception {
        release=v;first=startEarly;
        at(14874); wake.watch(2);
        if(first) host(14884,false);
        at(15035);wake.ignition(2097415);
        at(15408);wake.vendor(null,true,true);
        at(17808);if(v>=393)call("action",33,17800L);
        host(20535,true);host(23148,false);host(30108,true);
        at(30228);if(v>=400)call("navigationHealth",1,30136L,time);
        if (confirmed) {
            at(32000);
            call("navigationReturned",31900L,31901L);
        }
        host(37073,false);
        at(566539);
        System.out.printf("%d early=%s confirmed=%s admittedBefore33=%d admittedAfter33=%d interruptCalls=%d refresh=%d resume=%d%n",
            v,first,confirmed,before,after,interrupted,refresh,resume);
        assert before==(first && v<400 ? 1:0);
        assert interrupted==(v>=393?1:0);
        assert refresh==(v>=398?1:0);
        if(!confirmed) {
            assert after==(v<=392?4:0);
            assert resume==0 && probes==0;
            assert (dim>0)==(v<=392 || first && v<400);
        } else {
            assert after>0 || resume>0;
        }
    }
    public static void main(String[] args) throws Exception {
        int v=Integer.parseInt(args[0]);
        for(boolean early:new boolean[]{true,false}) {
            new History().run(v,early,false);
            if(v>=393) new History().run(v,early,true);
        }
    }
}
