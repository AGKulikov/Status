package ru.natro.navigation;
import android.os.*;
import android.graphics.*;
import android.view.*;
import java.lang.reflect.*;
import java.util.concurrent.*;
public final class RealDeadlineProbe extends PrimaryTurnReplay {
 RealDeadlineProbe(){super("surface");}
 static Object field(Object object,String name)throws Exception {Field f=object.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(object);}
 public static void main(String[]args)throws Exception{
  RealDeadlineProbe r=new RealDeadlineProbe();r.paint(r.second,r.original);
  Bitmap.entered=new CountDownLatch(1);Bitmap.resume=new CountDownLatch(1);
  long started=SystemClock.elapsedRealtime();r.poll();PixelCopy.Request request=r.last();
  Object callback=field(request,"callback"),capture=null;
  for(Field f:callback.getClass().getDeclaredFields())if(f.getType().getSimpleName().equals("ObservedScene")){f.setAccessible(true);capture=f.get(callback);}
  check(capture!=null,"capture scene found");
  StockTurnPixelMatcher.WorkBudget budget=(StockTurnPixelMatcher.WorkBudget)field(capture,"work");
  long generation=((Number)field(r.observer,"generation")).longValue();
  request.finish(0);check(Bitmap.entered.await(2,TimeUnit.SECONDS),"worker entered extraction");
  long usedBefore=budget.used();
  // No Handler.drain or work.stopped calls here: the worker must discover the real deadline itself.
  while(SystemClock.elapsedRealtime()-started<950)Thread.sleep(2);
  long resumed=System.nanoTime();Bitmap.resume.countDown();
  long end=System.nanoTime()+2_000_000_000L;
  while(!request.target.isRecycled()&&System.nanoTime()<end){Handler.drain();Thread.sleep(1);}
  Handler.drain();
  check(request.target.isRecycled(),"expired worker frees capture");
  check(r.stored()==null,"expired worker cannot publish proof");
  check(budget.stopped(),"worker observes actual monotonic deadline");
  check(budget.used()==usedBefore,"no matching/preparation work after blocked extraction deadline");
  check(((Number)field(r.observer,"generation")).longValue()==generation,"main timeout was not needed");
  System.out.println("{\"elapsedMs\":"+(SystemClock.elapsedRealtime()-started)+",\"resumeToRecycleMs\":"+((System.nanoTime()-resumed)/1e6)+",\"workBefore\":"+usedBefore+",\"workAfter\":"+budget.used()+",\"generationUnchanged\":true,\"proof\":false}");
 }
}
