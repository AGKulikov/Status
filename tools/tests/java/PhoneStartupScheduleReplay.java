/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.phone;
import java.io.*; import java.nio.file.*; import java.lang.reflect.*; import java.util.concurrent.*;
public class PhoneStartupScheduleReplay {
 static File root;
 static final android.content.Context context=new android.content.Context(){public File getFilesDir(){return root;}};
 static ScheduledThreadPoolExecutor writer()throws Exception{Field f=PhoneConnectionJournal.class.getDeclaredField("STARTUP_WRITER");f.setAccessible(true);return (ScheduledThreadPoolExecutor)f.get(null);}
 static void check(boolean b,String why){if(!b)throw new AssertionError(why+" "+PhoneConnectionJournal.writerState());}
 static String disk()throws Exception{return Files.readString(new File(root,"diagnostics/phone-connection-startup.log").toPath());}
 static void await(long ms)throws Exception{writer().schedule(()->{},ms,TimeUnit.MILLISECONDS).get(5,TimeUnit.SECONDS);}
 static void settled()throws Exception{for(int i=0;i<200;i++){await(10);if(PhoneConnectionJournal.writerState().contains("startup_pending=false"))return;}throw new AssertionError("not persisted");}
 static void force()throws Exception{Field f=PhoneConnectionJournal.class.getDeclaredField("STARTUP_POLICY");f.setAccessible(true);((PhoneStartupWritePolicy)f.get(null)).clear();Method m=PhoneConnectionJournal.class.getDeclaredMethod("scheduleStartupWrite");m.setAccessible(true);m.invoke(null);}
 public static void main(String[]args)throws Exception{
  root = new File(args[0]); root.mkdirs();PhoneConnectionJournal.initialize(context);
  PhoneConnectionJournal.append("ancs-startup","event=APPLICATION_CREATED, short-first");
  await(1200);check(disk().contains("short-first"),"first checkpoint");
  PhoneConnectionJournal.append("ancs-startup","event=RECEIVER_RUNNING, short-second");
  await(2100);check(disk().contains("short-second"),"second checkpoint");
  check(PhoneConnectionJournal.writerState().contains("startup_automatic_attempts=2,"),"two checkpoints");
  PhoneConnectionJournal.append("ancs-startup","event=ROUTE_READY, ready-before-reboot");settled();
  check(disk().contains("ready-before-reboot"),"ready persisted");
  check(PhoneConnectionJournal.writerState().contains("startup_automatic_attempts=3,"),"one urgent");
  for(int i=0;i<1000;i++)PhoneConnectionJournal.append("ancs-startup","event=ROUTE_READY, repeated="+i);
  await(30);check(PhoneConnectionJournal.writerState().contains("startup_automatic_attempts=3,"),"repeated ready bounded");
  check(writer().getQueue().size()<=1,"one future");
  CountDownLatch started=new CountDownLatch(1),release=new CountDownLatch(1);java.util.concurrent.atomic.AtomicBoolean once=new java.util.concurrent.atomic.AtomicBoolean(true);
  PhoneConnectionJournal.initialize(new android.content.Context(){public File getFilesDir(){if(Thread.currentThread().getName().equals("NatroPhoneStartup")&&once.compareAndSet(true,false)){started.countDown();try{release.await(5,TimeUnit.SECONDS);}catch(Exception e){throw new RuntimeException(e);}}return root;}});
  PhoneConnectionJournal.append("ancs-startup","old-active-write");force();check(started.await(3,TimeUnit.SECONDS),"active writer blocked");
  PhoneConnectionJournal.clear();PhoneConnectionJournal.append("ancs-startup","new-after-clear");release.countDown();settled();
  check(!disk().contains("old-active-write")&&disk().contains("new-after-clear"),"stale clear fenced");
  check(!PhoneConnectionJournal.writerState().contains("startup_stale_writes_discarded=0,"),"stale discard");
  check(writer().getQueue().size()<=1,"one future after clear");
  System.out.println("actual adapter PASS: +1/+3s persistence, immediate first READY, repeated READY/one-future bound, clear while IO, pending acknowledgement");
 }
}