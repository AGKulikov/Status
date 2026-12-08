package ru.natro.navigation;
import java.util.*;
import java.lang.management.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import ru.natro.navigation.NavigatorStatePublisher.*;
public final class ObserverBench extends PrimaryTurnReplay {
 long workUsed=-1, workLimit=-1; int trialCount, historicalTrials;
 final String mode; final List<StockTurnTextures.Texture> arts=new ArrayList<>();
 ObserverBench(String mode){
  super("large_budget");this.mode=mode;
  int nturn=mode.contains("64")?8:1,ntex=mode.contains("64")?8:mode.contains("5")?5:1;
  if(mode.contains("large")&&mode.contains("history"))ntex=mode.contains("8")?9:2;
  turns=new ArrayList<>(); for(int i=0;i<nturn;i++)turns.add(turn(10+i,40+i*130,40));
  if(mode.equals("nominal2")){turns.add(turn(20,200,40));}
  for(int i=0;i<ntex;i++){
   StockTurnTextures.Texture t=texture(1);
   if(mode.contains("large")||mode.contains("medium")){
    int w=mode.contains("large")?900:192,h=mode.contains("large")?450:96;
    Bitmap b=new Bitmap(w,h);Arrays.fill(b.pixels,0xff234aca);
    for(int y=3;y<h-3;y++)for(int x=3;x<w-3;x++)if(x%60==1||y%60==7)b.pixels[y*w+x]=0xfff0f2ea;
    t=new StockTurnTextures.Texture(b,1);
   }
   if(ntex>1)for(int y=t.bitmap.h-5;y<t.bitmap.h-2;y++)t.bitmap.pixels[y*t.bitmap.w+3+3*i]=0xfff0f2ea;
   arts.add(t);
  }
  if(mode.contains("history")){
   int current=mode.contains("large")?ntex-1:2;
   for(int i=current;i<arts.size();i++)arts.get(i).source=arts.get((i-current)%current).source;
   StockTurnTextures.byWindow.put(window,new ArrayList<>(arts.subList(0,current)));
   StockTurnTextures.recent.put(window,new ArrayList<>(arts.subList(current,arts.size())));
  }else StockTurnTextures.byWindow.put(window,arts);
 }
 static long workerId(){for(Thread t:Thread.getAllStackTraces().keySet())if(t.getName().equals("NatroTurnArtwork"))return t.threadId();return -1;}
 static long cpu(long id){return id<0?0:ManagementFactory.getThreadMXBean().getThreadCpuTime(id);}
 static long alloc(long id){return id<0?0:((com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean()).getThreadAllocatedBytes(id);}
 void one()throws Exception{
  observer.clear();
  if(mode.contains("cold")){java.lang.reflect.Field f=PrimaryTurnObserver.class.getDeclaredField("patterns");f.setAccessible(true);((Map<?,?>)f.get(observer)).clear();}
  window.dx=window.dy=0;Arrays.fill(screen.pixels,0xff040506);
  RouteTurnFrame target=turns.get(turns.size()-1);
  if(mode.contains("twosegment")){
   paint(target,arts.get(arts.size()-1));advance(350);poll();complete(0);
   window.dx=window.dy=24;Arrays.fill(screen.pixels,0xff040506);
   if(mode.contains("cold")){java.lang.reflect.Field f=PrimaryTurnObserver.class.getDeclaredField("patterns");f.setAccessible(true);((Map<?,?>)f.get(observer)).clear();}
  }
  if(mode.contains("moving")||mode.contains("twosegment"))paintFiltered(target,arts.get(arts.size()-1),24,24);else paint(target,arts.get(arts.size()-1));
  advance(350);poll();if(mode.contains("moving"))window.dx=window.dy=24;else if(mode.contains("twosegment"))window.dx=window.dy=48;
  complete(0);
  java.lang.reflect.Field scene=PrimaryTurnObserver.class.getDeclaredField("precedingProjection");scene.setAccessible(true);Object capture=scene.get(observer);
  if(capture!=null){
   java.lang.reflect.Field c=capture.getClass().getDeclaredField("trialCount");c.setAccessible(true);trialCount=c.getInt(capture);
   c=capture.getClass().getDeclaredField("historicalTrials");c.setAccessible(true);historicalTrials=c.getInt(capture);
   try{java.lang.reflect.Field f=capture.getClass().getDeclaredField("work");f.setAccessible(true);Object b=f.get(capture);java.lang.reflect.Method used=b.getClass().getDeclaredMethod("used");used.setAccessible(true);workUsed=((Number)used.invoke(b)).longValue();}catch(NoSuchFieldException expected){}
  }
 }
 public static void main(String[]args)throws Exception{
  ObserverBench r=new ObserverBench(args[0]);int count=Integer.parseInt(args[1]);
  for(int i=0;i<(args.length>2?Integer.parseInt(args[2]):3);i++)r.one();
  long id=workerId(),cpu=cpu(id),bytes=alloc(id);long[]times=new long[count];int matches=0,retained=0;long observed=0;
  for(int i=0;i<count;i++){long t=System.nanoTime();r.one();times[i]=System.nanoTime()-t;if(r.stored()!=null){if(r.stored().sampledAt==SystemClock.now)matches++;else retained++;} observed+=r.updates.get();}
  long nanos=cpu(id)-cpu,allocated=alloc(id)-bytes;Arrays.sort(times);
  System.out.println("{\"mode\":\""+args[0]+"\",\"iterations\":"+count+",\"matches\":"+matches+",\"retained\":"+retained+",\"workerCpuMs\":"+(nanos/1e6)+",\"workerAllocatedBytes\":"+allocated+",\"p50Ms\":"+(times[count/2]/1e6)+",\"maxMs\":"+(times[count-1]/1e6)+",\"workUsed\":"+r.workUsed+",\"trialCount\":"+r.trialCount+",\"historicalTrials\":"+r.historicalTrials+",\"diagnostics\":\""+(NavigationBridgeClient.diagnostics.isEmpty()?"none":NavigationBridgeClient.diagnostics.get(NavigationBridgeClient.diagnostics.size()-1)).replace("\"","'")+"\"}");
 }
}
