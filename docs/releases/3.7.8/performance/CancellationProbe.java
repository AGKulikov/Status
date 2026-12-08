package ru.natro.navigation;
import android.os.*;
import android.graphics.*;
import android.view.*;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.*;
public final class CancellationProbe extends PrimaryTurnReplay {
 CancellationProbe(boolean group){
  super("surface");
  if(group){
   List<StockTurnTextures.Texture> arts=new ArrayList<>();
   for(int i=0;i<8;i++){StockTurnTextures.Texture t=texture(1);t.card="schema=1;action=LEFT;distance=120;road=synthetic;lanes=left;signs=none;aux=none";arts.add(t);}
   StockTurnTextures.byWindow.put(window,arts);
  }
 }
 static Object field(Object object,String name)throws Exception {Field f=object.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(object);}
 public static void main(String[]args)throws Exception{
  boolean generationCancel=args[0].equals("generation"),group=Boolean.parseBoolean(args[1]);
  CancellationProbe r=new CancellationProbe(group);r.paint(r.second,r.original);
  Bitmap.entered=new CountDownLatch(1);Bitmap.resume=new CountDownLatch(1);
  long started=SystemClock.elapsedRealtime();r.poll();PixelCopy.Request request=r.last();
  Object callback=field(request,"callback"),capture=null;
  for(Field f:callback.getClass().getDeclaredFields())if(f.getType().getSimpleName().equals("ObservedScene")){f.setAccessible(true);capture=f.get(callback);}
  check(capture!=null,"capture scene found");
  StockTurnPixelMatcher.WorkBudget budget=(StockTurnPixelMatcher.WorkBudget)field(capture,"work");
  long generation=((Number)field(r.observer,"generation")).longValue();
  request.finish(0);check(Bitmap.entered.await(2,TimeUnit.SECONDS),"worker entered extraction");
  long usedBefore=budget.used();
  if(generationCancel)r.observer.clear();
  else while(SystemClock.elapsedRealtime()-started<950)Thread.sleep(2);
  // No Handler.drain or work.stopped calls while blocked: worker must discover cancellation.
  long resumed=System.nanoTime();Bitmap.resume.countDown();
  long end=System.nanoTime()+2_000_000_000L;
  while(!request.target.isRecycled()&&System.nanoTime()<end){Handler.drain();Thread.sleep(1);}
  Handler.drain();
  check(request.target.isRecycled(),"cancelled worker frees capture");
  check(r.stored()==null,"cancelled worker cannot publish proof");
  check(budget.stopped(),"worker observes monotonic deadline or invalidated generation");
  check(budget.used()==usedBefore,"no preparation/matching after cancellation during extraction");
  boolean changed=((Number)field(r.observer,"generation")).longValue()!=generation;
  check(changed==generationCancel,"only explicit generation cancellation changes generation");
  System.out.println("{\"mode\":\""+args[0]+"\",\"group\":"+group+",\"elapsedMs\":"+(SystemClock.elapsedRealtime()-started)+",\"resumeToRecycleMs\":"+((System.nanoTime()-resumed)/1e6)+",\"workBefore\":"+usedBefore+",\"workAfter\":"+budget.used()+",\"generationChanged\":"+changed+",\"recycled\":true,\"proof\":false}");
 }
}
