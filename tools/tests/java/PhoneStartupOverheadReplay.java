/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;
import java.io.*; import java.nio.file.*; import java.lang.reflect.*; import java.util.*; import java.lang.management.*; import java.util.concurrent.*;
public class PhoneStartupOverheadReplay {
 static File root;
 static Object invoke(String method,Class<?>[] types,Object...args)throws Exception{Method m=PhoneConnectionJournal.class.getDeclaredMethod(method,types);m.setAccessible(true);return m.invoke(null,args);}
 static void stop(String name)throws Exception{Field f=PhoneConnectionJournal.class.getDeclaredField(name);f.setAccessible(true);((ExecutorService)f.get(null)).shutdownNow();}
 static List<PhoneStartupHistory.Snapshot> snapshots(String mode)throws Exception{

  List<PhoneStartupHistory.Snapshot> snapshots=new ArrayList<>();
  for(int s=1;s<=4;s++){
   String session="a"+s+"-bb"; List<String> lines=new ArrayList<>();
   for(int i=1;i<=256;i++){
    String component="ancs-startup",message="sample";
    if(mode.equals("representative")) message="event=CONNECTION_STATE, phase=READY, queue_age_ms=17, callback_age_ms=20, observed=true, details="+"x".repeat(150);
    if(mode.equals("max_message")) message="界".repeat(1960)+" [journal_truncated_chars=400]";
    if(mode.equals("max_component_and_message")){component="界".repeat(1960)+" [journal_truncated_chars=400]";message="界".repeat(1960)+" [journal_truncated_chars=400]";}
    lines.add("2026-12-05 12:00:00.000  [s="+session+" #"+i+" elapsed_ms="+i+"]  ["+component+"]  "+message);
   }
   snapshots.add(new PhoneStartupHistory.Snapshot(session,0,120000,5000,0,true,false,lines));
  }
  return snapshots;
 }
 public static void main(String[]args)throws Exception{
  root = new File(args[0]); root.mkdirs();PhoneConnectionJournal.initialize(new android.content.Context(){public File getFilesDir(){return root;}});
  stop("STARTUP_WRITER");stop("WRITER");stop("INCIDENT_WRITER");
  ThreadMXBean cpu=ManagementFactory.getThreadMXBean();
  for(String mode:new String[]{"representative","max_message","max_component_and_message"}){
   List<PhoneStartupHistory.Snapshot> list=snapshots(mode);
   // Normalize previous snapshots through the production reader exactly as subsequent drains do.
   invoke("writeStartupFile",new Class[]{List.class,long.class},list,0L);
   List<PhoneStartupHistory.Snapshot> normalized=(List<PhoneStartupHistory.Snapshot>)invoke("readStartupFile",new Class[]{});
   normalized=PhoneStartupHistory.merge(normalized,list.get(3));
   invoke("writeStartupFile",new Class[]{List.class,long.class},normalized,0L);
   long bytes=new File(root,"diagnostics/phone-connection-startup.log").length();
   long[] walls=new long[12],cpus=new long[12];
   for(int i=0;i<15;i++){
    long c=cpu.getCurrentThreadCpuTime(),w=System.nanoTime();
    List<PhoneStartupHistory.Snapshot> old=(List<PhoneStartupHistory.Snapshot>)invoke("readStartupFile",new Class[]{});
    List<PhoneStartupHistory.Snapshot> merged=PhoneStartupHistory.merge(old,list.get(3));
    boolean ok=(Boolean)invoke("writeStartupFile",new Class[]{List.class,long.class},merged,0L);
    if(!ok||merged.size()!=4)throw new AssertionError("drain failed "+mode+" sessions="+merged.size());
    if(i>=3){walls[i-3]=System.nanoTime()-w;cpus[i-3]=cpu.getCurrentThreadCpuTime()-c;}
   }
   Arrays.sort(walls);Arrays.sort(cpus);
   System.out.printf(Locale.ROOT,"%s bytes=%d median_wall_ms=%.3f max_wall_ms=%.3f median_cpu_ms=%.3f max_cpu_ms=%.3f estimated_8_attempts_io_bytes=%d estimated_8_attempts_cpu_ms=%.3f%n",mode,bytes,walls[6]/1e6,walls[11]/1e6,cpus[6]/1e6,cpus[11]/1e6,bytes*16,8*cpus[6]/1e6);
  }
 }
}
