// SPDX-License-Identifier: GPL-3.0-or-later
package dezz.status.widget.instrument;
import java.util.*;
import java.util.function.*;
import static dezz.status.widget.instrument.InstrumentWakeRecovery.FirstWindow.*;
import static dezz.status.widget.instrument.InstrumentColdWindowQuery.Result.*;

// Host-only replay. No Android, ADB, SDK or device. Synthetic WindowManager
// fixtures demonstrate possible classes, not the identity of the field window.
public final class Cluster21 implements InstrumentWakeRecovery.Host, InstrumentPanelLaunchCoordinator.Scheduler {
    record Event(long time, Runnable run) {}
    final PriorityQueue<Event> jobs=new PriorityQueue<>(Comparator.comparingLong(Event::time));
    long time, tabAt=-1;
    int refresh, checks, resumes, probes;
    BooleanSupplier current;
    Consumer<InstrumentWakeRecovery.FirstWindow> complete;
    final InstrumentWakeRecovery wake=new InstrumentWakeRecovery(this,this);
    final List<String> log=new ArrayList<>();
    public void trace(String m) { log.add(time+" "+m); }
    public long now() {return time;}
    public void after(long delay,Runnable r) {jobs.add(new Event(time+delay,r));}
    void at(long t) {
        assert t>=time;
        while(!jobs.isEmpty()&&jobs.peek().time<=t) {
            Event e=jobs.remove(); time=e.time(); e.run().run();
        }
        time=t;
    }
    public boolean mayProbe(int display){return false;}
    public void present(int display,BooleanSupplier live,Consumer<Boolean> cb){probes++;}
    public void resumeLaunch(){resumes++;}
    public long firstWindowTabAt(){return tabAt;} // Used by 4.0.4 only.
    public boolean requestNavigationEvidence(int display, BooleanSupplier live) {
        assert live.getAsBoolean() && wake.evidenceTargetAllowed(display,false);
        refresh++; return true;
    }
    public void tryFirstWindow(int display,BooleanSupplier live,Consumer<InstrumentWakeRecovery.FirstWindow> cb){
        assert display==2 && live.getAsBoolean();
        current=live; complete=cb; checks++;
    }
    void host(long t,boolean boot) {
        at(t);
        boolean admitted=wake.admitLaunch(true,false,boot?"boot:android.intent.action.BOOT_COMPLETED":"integration-host",boot,time);
        assert !admitted : log;
    }
    void boot(boolean good){
        at(good?13812:14874);
        wake.watch(2); wake.vendor(null,false,false,false);
        host(good?13817:14884,false);
        at(good?14166:15035); wake.ignition(2097415);
        at(good?14166:15408); tabAt=time-(good?207:169); wake.vendor(null,true,true);
        at(good?17009:17808); wake.action(33,good?16984:17800);
        host(good?19640:20535,true);
        if(good){host(32419,true);host(43061,false);}
        else {host(23148,false);host(30108,true);}
        // First boot: the original SDK read time rotated out, use time of check.
        at(good?44356:30228); wake.navigationHealth(1,good?44356:30136,time);
        assert refresh==1 && checks==1 && !wake.permitsRepair() : log;
    }
    // Logged SDK result times retained after the blocked attempt. Later MAIN
    // dispatch times are not retained, so each poll is delivered immediately.
    static final long[] POLLS={45329,60408,75449,90530,105549,120647,135725,150793,165851,180958,196023,211122,226183,241276,256346,271450,286512,301548,316615,331691,346757,361812,376885,391955,407082,422194,437266,452359,467422,482523,497558,512591,527693,542788,557856};
    void blocked(boolean unavailable) {
        boot(false); at(31664);
        complete.accept(unavailable?UNAVAILABLE:BLOCKED);
        assert !current.getAsBoolean();
        host(37073,false);
        for(long t: POLLS){
            at(t);
            int before=checks;
            wake.navigationHealth(1,t,t);
            if(checks!=before){assert unavailable; complete.accept(UNAVAILABLE);}
        }
        at(566539);
        assert checks==(unavailable?3:1) && resumes==0 && probes==0 && !wake.permitsRepair() : log;
        System.out.printf("%s: laterMode1=%d checks=%d resumes=%d probes=%d repair=%s%n",
            unavailable?"UNAVAILABLE-control":"OCCUPIED->BLOCKED",POLLS.length,checks,resumes,probes,wake.permitsRepair());
    }
    void good(){
        boot(true); at(44708); assert current.getAsBoolean();
        at(44777); long ticket=wake.presentation.begin(44765,"launch",current);
        at(44910); wake.presentation.sent(ticket,true);
        at(45177); wake.action(35,45147);
        at(45579); complete.accept(READY);
        at(45630); wake.presentation.drawn(ticket);
        assert checks==1 && wake.presentation.matched() && wake.permitsRepair() : log;
        System.out.println("VACANT->READY: checks=1 matched=true repair=true");
    }
    static String activity(int i,String pkg,String name,String frame) {
        return "  Window #"+i+" Window{abc u0 "+pkg+"/"+pkg+name+"}:\n"
            +"    mDisplayId=2 stackId="+i+" mSession=Session{abc}\n"
            +"    mOwnerUid=1000 package="+pkg+" appop=NONE\n"
            +"    mAttrs={(0,0) ty=BASE_APPLICATION fmt=TRANSLUCENT}\n"
            +"    mHasSurface=true isReadyForDisplay()=true mWindowRemovalAllowed=false\n"
            +"    mFrame="+frame+" last=[0,0][0,0]\n    isOnScreen=true\n";
    }
    static void parse(){
        String prefix="WINDOW MANAGER WINDOWS (dumpsys window windows)\n"
            +activity(0,"com.ecarx.hud",".hud.HomeActivity","[0,720][728,906]")
            +activity(1,"com.ecarx.dimmenu",".MainActivity","[728,720][1568,1032]");
        String end="  mSystemBooted=true mDisplayEnabled=true\n  mDisplayFrozen=false windows=0\n";
        assert InstrumentColdWindowQuery.inspect(prefix+end)==VACANT;
        assert InstrumentColdWindowQuery.inspect(prefix.replace("[728,906]","[728,907]")+end)==OCCUPIED;
        assert InstrumentColdWindowQuery.inspect(prefix+activity(2,"test.fixture",".Main","[0,0][1920,720]")+end)==OCCUPIED;
        System.out.println("synthetic windows: stock=VACANT alteredFrame=OCCUPIED extraTask=OCCUPIED");
    }
    public static void main(String[] args){
        parse();
        new Cluster21().good();
        new Cluster21().blocked(false);
        new Cluster21().blocked(true);
    }
}
