# SPDX-License-Identifier: GPL-3.0-or-later
"""Replay the 16:50 display withdrawal in 3.9.9 with a fake clock, window and vendor. JDK 17+."""
from pathlib import Path
import hashlib
import subprocess
import tempfile

base = Path(__file__).resolve().parents[3] / 'app/src/main/java/dezz/status/widget'
launcher = base / 'instrument/InstrumentDisplayLauncher.java'
if hashlib.sha256(launcher.read_bytes()).hexdigest() != "56e5f21b74f0d9311e60eaf7a78d347fb659a4b2b2bd58b197fab0fa534f9b17":
    raise RuntimeError("Use the 3.9.9 launcher. This probe extracts three source fragments by line.")
source = launcher.read_text()
def part(a,b): return '\n'.join(source.splitlines()[a-1:b])
data='''package dezz.status.widget.instrument;
import java.util.*;
import java.util.function.*;
import java.util.concurrent.RejectedExecutionException;
import static dezz.status.widget.driver.DriverClimateIgnitionPolicy.*;

public class DimBench implements InstrumentPanelLaunchCoordinator.Scheduler, InstrumentWakeRecovery.Host {
    static class Context { String getPackageName(){return "ru.natro.statuswidget";} }
    static final Context app=new Context();
    static int watchedDisplayId=2, dim, switches, sends, task, reloads, probes, evidence;
    static boolean call;
    static long uptime, panelEpoch, kx11WindowEpoch;
    static final long DIM_MODE_TO_WAKE_MS=100, DIM_WAKE_TO_TASK_RESET_MS=200;
    static final int DIM_NAVIGATION_MODE=3;
    static InstrumentPanelLaunchCoordinator coordinator;
    static class SystemClock{
        static long elapsedRealtime(){return uptime;}
        static void sleep(long ms){uptime+=ms;}
    }
    static class MAIN {
        static void post(Runnable r){ r.run(); }
        static void postDelayed(Runnable r,long ms){throw new AssertionError();}
    }
    static class InstrumentPanelActivity {
        static InstrumentPanelLaunchCoordinator.WindowState windowState(){return new InstrumentPanelLaunchCoordinator.WindowState(true,true,true,true,true,2,1920,720);}
        static void requestWakeFrame(int display){}
        static void afterFreshFrame(int display,Runnable r){r.run();}
    }
    static boolean callActive(Context a){return call;}
    static boolean autoEnabled(Context a,int display){return true;}
    static boolean usableDisplay(Context a,int display){return true;}
    static Integer readDimMode(Context a){return dim;}
    static boolean switchDimMode(Context a,int mode){switches++;dim=mode;return true;}
    static boolean sendDimPresentation(Context a,boolean enabled){sends++;return true;}
    static void execute(Runnable r,Runnable rejected){r.run();}
    static void log(String s){}
    static class PresentationAttempt {
        PresentationAttempt(String s,BooleanSupplier a){}
        void result(boolean sent){}
    }
    '''+part(259,367).replace('trace(','log(')+'''
    '''+part(396,401)+'''
    class Launch implements InstrumentPanelLaunchCoordinator.Host {
        public InstrumentPanelLaunchCoordinator.Settings settings(){return new InstrumentPanelLaunchCoordinator.Settings(true,true,2);}
        public boolean displayAvailable(int display){return true;}
        public InstrumentPanelLaunchCoordinator.WindowState window(){return InstrumentPanelActivity.windowState();}
        public void reloadPanel(){reloads++;}
        public void startPanel(int display,BooleanSupplier current,BooleanSupplier allowed,Consumer<Boolean> done){task++;done.accept(true);}
        public void trace(String s){}
        '''+part(448,470)+'''
    }
    record Event(long when,Runnable next){}
    Queue<Event> jobs=new PriorityQueue<>(Comparator.comparingLong(Event::when));
    InstrumentWakeRecovery wake=new InstrumentWakeRecovery(this,this);
    public void after(long offset,Runnable r){jobs.add(new Event(uptime+offset,r));}
    public long now(){return uptime;}
    public boolean mayProbe(int display){return true;}
    public void present(int display,BooleanSupplier current, Consumer<Boolean> done){probes++;refreshPresentation(app,display,current,()->true,done);}
    public void trace(String e){}
    public boolean requestNavigationEvidence(int display, BooleanSupplier valid){evidence++;return true;}
    void to(long ms){while(!jobs.isEmpty() && jobs.peek().when()<=ms){Event e=jobs.remove();uptime=Math.max(uptime,e.when());e.next().run();} uptime=Math.max(uptime,ms);}
    void request(boolean auto){
        if(wake.admit(auto,true))coordinator.request(auto,true,auto?"integration-host":"manual");
    }
    static void check(boolean b){if(!b)throw new AssertionError();}
    void replay(String condition){
        dim=3;switches=sends=task=reloads=probes=evidence=0;uptime=14525; call=false;
        coordinator=new InstrumentPanelLaunchCoordinator(new Launch(),this);
        wake.watch(2);wake.vendor(null,true,false);to(14570);
        long token=wake.presentation.begin(14570,"launch",()->true);
        to(15063);wake.ignition(DRIVE);to(15371);wake.presentation.sent(token,true);
        to(15374);wake.vendor(null,true,true);to(15493);wake.action(35,15218);
        to(17035);wake.presentation.drawn(wake.presentation.currentFrameTicket());
        check(wake.presentation.matched());to(19390);wake.action(33,17940);dim=1;
        to(20947);request(true);to(25799);
        check(!wake.permitsRepair() && evidence==1 && switches==0 && sends==0);
        to(25809);
        if(condition.contains("driver"))wake.yieldDisplay("driver_choice");
        if(condition.contains("3"))dim=3;
        if(condition.contains("pair"))wake.navigationReturned(25800,25804);
        if(condition.contains("manual")){call=condition.contains("call");request(false);to(31000);} else {
        to(31551);request(true);to(46533);request(true);to(49000);}
        int expected=condition.equals("manual")?1:0;
        check(switches==expected && reloads==expected && task==0);
        check(sends==(condition.equals("pair3")?1:expected));
        check(probes==(condition.equals("pair1")?3:condition.equals("pair3")?1:0));
        System.out.println(condition+" evidence="+evidence+" probes="+probes+" switches="+switches+" sends="+sends+" reloads="+reloads+" new_tasks="+task+" result="+dim);
    }
    public static void main(String[] args){
        for(String condition:new String[]{"actual","pair1","pair3","driver_pair1","manual","manual_call"})new DimBench().replay(condition);
        var owner=InstrumentDisplayOwner.forWake(dezz.status.widget.shell.PrivilegedShell.stack,2,app.getPackageName());
        check(!owner.strict && owner.lowerOemTasks);
        check(!InstrumentOemPolicy.restoreNavigation(true,1,true,owner.strict,true));
        System.out.println("PASS "+owner.description);
    }
}
'''
data=data.replace('public boolean mayProbe(int display){return true;}','public boolean mayProbe(int display){return this instanceof ColdHypothesis?false:true;}').replace('WindowState window(){return InstrumentPanelActivity.windowState();}', 'WindowState window(){return DimBench.this instanceof ColdHypothesis && task==0?InstrumentPanelLaunchCoordinator.WindowState.absent():InstrumentPanelActivity.windowState();}')

shell = r"""package dezz.status.widget.shell;
import java.util.function.*;
import java.util.regex.*;
public class PrivilegedShell{
 public static PrivilegedShell get(Object ignored){return new PrivilegedShell();}
 public static String stack=block(1,"com.ecarx.dimmenu/.MainActivity","[728,720][1568,1032]")+block(2,"ru.natro.statuswidget/dezz.status.widget.instrument.InstrumentPanelActivity","[0,0][1920,720]")+block(3,"com.ecarx.hud/.hud.HomeActivity","[0,720][728,906]");
 static String block(int i,String owner,String b){return "Stack id="+i+" bounds=[0,0][1920,1080] displayId=2 userId=0\n taskId="+i+": n bounds="+b+" userId=0 visible=true topActivity=ComponentInfo{"+owner+"}\n";}
 public void runCommand(Supplier<String> cmd, BiConsumer<String,String> result){
  Matcher m=Pattern.compile("NATRO_EXIT_[a-f0-9]{32}").matcher(cmd.get());
  if(!m.find())throw new AssertionError();
  String key=m.group(); result.accept(key+"_BEGIN\n"+stack+"\n"+key+":0",null);
 }
}
"""

cold = r"""package dezz.status.widget.instrument;
import static dezz.status.widget.driver.DriverClimateIgnitionPolicy.*;
public class ColdHypothesis extends DimBench {
    void run(String state) {
        uptime=14525;dim=1;switches=sends=task=reloads=probes=evidence=0;call=false;
        coordinator=new InstrumentPanelLaunchCoordinator(new Launch(),this);
        wake.watch(2);
        to(15063);wake.ignition(DRIVE);
        to(15066);wake.vendor(null,true,false);to(15374);wake.vendor(null,true,true);
        // Experimental gate: first attempt remains reserved and no panel exists.
        to(19390);
        switch(state){
         case "33":wake.action(33,17940);break;
         case "36":wake.action(36,17940);break;
         case "driver":wake.yieldDisplay("driver_choice");break;
         case "off":wake.ignition(OFF);break;
         case "active_call":call=true;break;
         case "menu":wake.vendor(null,false,true);break;
         case "mode2":wake.mode(2,17940);break;
         case "mode4":wake.mode(4,17940);break;
         case "silent":break;
        }
        to(20509);
        if(wake.admit(true,false))coordinator.request(true,true,"boot:android.intent.action.BOOT_COMPLETED");
        to(24400);
        System.out.println(state+" switches="+switches+" sends="+sends+" new_tasks="+task);
        check(probes==0);
        int expected=state.equals("silent")?1:0;
        check(switches==expected&&sends==expected&&task==expected);
    }
    public static void main(String[] args){
        for(String x:new String[]{"silent","33","36","driver","off","active_call","menu","mode2","mode4"})new ColdHypothesis().run(x);
    }
}
"""

classes = ["InstrumentDisplayOwner", "InstrumentOemPolicy", "InstrumentOwnerQuery",
           "InstrumentPanelLaunchCoordinator", "InstrumentPanelCloseCoordinator",
           "InstrumentPresentation", "InstrumentWakeRecovery"]
sources = [base / "instrument" / (c + ".java") for c in classes]
sources += [base / "adb/AdbShellResult.java", base / "driver/DriverClimateIgnitionPolicy.java"]
with tempfile.TemporaryDirectory() as folder:
    for name, text in (("DimBench", data), ("ColdHypothesis", cold), ("PrivilegedShell", shell)):
        temp = Path(folder) / (name + ".java")
        temp.write_text(text)
        sources.append(temp)
    subprocess.run(["java", "com.sun.tools.javac.Main", "-d", folder, *map(str, sources)], check=True)
    subprocess.run(["java", "-cp", folder, "dezz.status.widget.instrument.DimBench"], check=True)
    subprocess.run(["java", "-cp", folder, "dezz.status.widget.instrument.ColdHypothesis"], check=True)
