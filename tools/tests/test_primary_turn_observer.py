"""Exercise the production PrimaryTurnObserver across asynchronous map captures."""
from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
MOD = ROOT / 'navigator-mod/src/main/java/ru/natro/navigation'
JAVA = {}

def fixture(path, body):
    package, _, name = path.rpartition('.')
    JAVA[path.replace('.', '/') + '.java'] = 'package ' + package + ';\n' + body

fixture('android.os.Looper', 'public class Looper { public static Looper getMainLooper(){return new Looper();} }')
fixture('android.os.SystemClock', 'public class SystemClock { public static volatile long now=10000; public static long elapsedRealtime(){return now;} }')
fixture('android.os.Handler', '''
import java.util.*;
public class Handler {
    public Handler(Looper l){}
    private static class Job {
        final Runnable task; final long due;
        Job(Runnable r,long d){task=r; due=d;}
    }
    private static final ArrayList<Job> queue = new ArrayList<>();
    public boolean post(Runnable r){return postDelayed(r,0);}
    public boolean postDelayed(Runnable r,long d){synchronized(queue){queue.add(new Job(r,SystemClock.now+d));}return true;}
    public void removeCallbacks(Runnable r){synchronized(queue){queue.removeIf(j->j.task==r);}}
    public static void drain(){
        while(true){
            Job ready=null;
            synchronized(queue){
                for(Job j:queue)if(j.due<=SystemClock.now){ready=j;break;}
                if(ready==null)return;
                queue.remove(ready);
            }
            ready.task.run();
        }
    }
}''')
fixture('android.graphics.PointF','public class PointF {public float x,y; public PointF(float x,float y){this.x=x;this.y=y;}}')
fixture('android.graphics.Rect', '''
public class Rect {
    public int left,top,right,bottom;
    public Rect(){}
    public Rect(int l,int t,int r,int b){left=l;top=t;right=r;bottom=b;}
    public Rect(Rect r){set(r);}
    public void set(Rect r){left=r.left;top=r.top;right=r.right;bottom=r.bottom;}
    public int width(){return right-left;} public int height(){return bottom-top;}
    public boolean contains(int x,int y){return x>=left&&y>=top&&x<right&&y<bottom;}
    public boolean contains(Rect r){return !isEmpty()&&r.left>=left&&r.top>=top&&r.right<=right&&r.bottom<=bottom;}
    public boolean isEmpty(){return left>=right||top>=bottom;}
    public void inset(int x,int y){left+=x;right-=x;top+=y;bottom-=y;}
    public boolean intersect(Rect r){left=Math.max(left,r.left);top=Math.max(top,r.top);right=Math.min(right,r.right);bottom=Math.min(bottom,r.bottom);return !isEmpty();}
    public void union(Rect r){
        if(r.isEmpty())return;
        if(isEmpty()){set(r);return;}
        left=Math.min(left,r.left);top=Math.min(top,r.top);right=Math.max(right,r.right);bottom=Math.max(bottom,r.bottom);
    }
}''')
fixture('android.graphics.Bitmap', '''
public class Bitmap {
    public enum Config {ARGB_8888}
    public final int w,h;
    public final int[] pixels;
    public static volatile java.util.concurrent.CountDownLatch entered, resume;
    private boolean recycled;
    public Bitmap(int w,int h){this.w=w;this.h=h;pixels=new int[w*h];}
    public static Bitmap createBitmap(int w,int h,Config c){return new Bitmap(w,h);}
    public int getWidth(){return w;} public int getHeight(){return h;}
    public boolean isRecycled(){return recycled;}
    public void recycle(){if(recycled)throw new AssertionError("recycled twice");recycled=true;}
    public void getPixels(int[] o,int off,int stride,int x,int y,int w,int h){
        if(recycled)throw new IllegalStateException("recycled");
        if(!Thread.currentThread().getName().equals("NatroTurnArtwork"))throw new AssertionError("raster extraction on UI thread");
        if(entered!=null){
            entered.countDown();
            try{if(!resume.await(2,java.util.concurrent.TimeUnit.SECONDS))throw new AssertionError("blocked worker");}
            catch(InterruptedException e){throw new AssertionError(e);}
        }
        for(int j=0;j<h;j++)System.arraycopy(pixels,(y+j)*this.w+x,o,off+j*stride,w);
    }
}''')
fixture('android.graphics.Matrix','public class Matrix { public boolean isIdentity(){return true;} }')
fixture('android.graphics.SurfaceTexture','public class SurfaceTexture {public android.graphics.Bitmap buffer;}')
fixture('android.content.Context','public class Context {}')
fixture('android.content.ContextWrapper','public class ContextWrapper extends Context {public Context getBaseContext(){return new Context();}}')
fixture('android.view.WindowManager','public class WindowManager {public static class LayoutParams {public static final int FLAG_SECURE=8192;public int flags;}}')
fixture('android.view.Window','public class Window {public final WindowManager.LayoutParams lp=new WindowManager.LayoutParams();public WindowManager.LayoutParams getAttributes(){return lp;}}')
fixture('android.app.Activity','public class Activity extends android.content.ContextWrapper {public final android.view.Window w=new android.view.Window();public android.view.Window getWindow(){return w;}}')
fixture('android.view.Surface','''
import android.graphics.*;
public class Surface {
    public final Bitmap buffer;
    public Surface(Bitmap b){buffer=b;} public Surface(SurfaceTexture t){buffer=t.buffer;}
    public boolean isValid(){return true;} public void release(){}
}''')
fixture('android.view.View','''
public class View {
    public boolean shown=true,attached=true; public int width=240,height=100;
    public final android.app.Activity activity=new android.app.Activity();
    public android.content.Context getContext(){return activity;}
    public boolean isShown(){return shown;} public boolean isAttachedToWindow(){return attached;}
    public int getWidth(){return width;} public int getHeight(){return height;}
}''')
fixture('android.view.ViewGroup','''
import java.util.*;
public class ViewGroup extends View {public final List<View> children=new ArrayList<>();
    public int getChildCount(){return children.size();} public View getChildAt(int n){return children.get(n);}
}''')
fixture('android.view.SurfaceHolder','''
public interface SurfaceHolder {
    interface Callback {
        void surfaceCreated(SurfaceHolder holder);
        void surfaceChanged(SurfaceHolder holder,int format,int w,int h);
        void surfaceDestroyed(SurfaceHolder holder);
    }
    android.graphics.Rect getSurfaceFrame(); Surface getSurface();
    void addCallback(Callback c); void removeCallback(Callback c);
}''')
fixture('android.view.SurfaceView','''
import android.graphics.*;
public class SurfaceView extends View implements SurfaceHolder {
    public final Surface surface;
    public final java.util.List<Callback> callbacks=new java.util.ArrayList<>();
    public SurfaceView(Bitmap b){width=b.w;height=b.h;surface=new Surface(b);}
    public SurfaceHolder getHolder(){return this;} public Surface getSurface(){return surface;}
    public Rect getSurfaceFrame(){return new Rect(0,0,width,height);}
    public void addCallback(Callback c){callbacks.add(c);}
    public void removeCallback(Callback c){callbacks.remove(c);}
    public void signalResize(){for(Callback c:new java.util.ArrayList<>(callbacks))c.surfaceChanged(this,0,width,height);}
    public void signalDestroy(){for(Callback c:new java.util.ArrayList<>(callbacks))c.surfaceDestroyed(this);}
}''')
fixture('android.view.TextureView','''
import android.graphics.*;
public class TextureView extends View {
    private SurfaceTexture surfaceTexture = new SurfaceTexture();
    public TextureView(Bitmap b){width=b.w;height=b.h;surfaceTexture.buffer=b;}
    public boolean isAvailable(){return true;} public SurfaceTexture getSurfaceTexture(){return surfaceTexture;}
    public Matrix getTransform(Matrix m){return new Matrix();}
    public void recreate(Bitmap b){surfaceTexture=new SurfaceTexture();surfaceTexture.buffer=b;}
}''')
fixture('com.yandex.runtime.view.PlatformGLSurfaceView','public class PlatformGLSurfaceView extends android.view.SurfaceView {public PlatformGLSurfaceView(android.graphics.Bitmap b){super(b);}}')
fixture('com.yandex.runtime.view.PlatformGLSurfaceViewBelowApi34Workaround','public class PlatformGLSurfaceViewBelowApi34Workaround extends PlatformGLSurfaceView {public PlatformGLSurfaceViewBelowApi34Workaround(android.graphics.Bitmap b){super(b);}}')
fixture('com.yandex.runtime.view.PlatformVulkanSurfaceView','public class PlatformVulkanSurfaceView extends android.view.SurfaceView {public PlatformVulkanSurfaceView(android.graphics.Bitmap b){super(b);}}')
fixture('com.yandex.runtime.view.PlatformGLTextureView','public class PlatformGLTextureView {public static class TextureViewImpl extends android.view.TextureView {public TextureViewImpl(android.graphics.Bitmap b){super(b);}}}')
fixture('android.view.PixelCopy','''
import android.graphics.*;
import android.os.Handler;
import java.util.*;
public class PixelCopy {
    public static final int SUCCESS=0;
    public static boolean failNext;
    public interface OnPixelCopyFinishedListener {void onPixelCopyFinished(int status);}
    public static final List<Request> requests=new ArrayList<>();
    public static class Request {
        public final Bitmap target;public final Rect crop;
        public boolean delivered;
        private final OnPixelCopyFinishedListener callback;
        Request(Bitmap b,Rect r,OnPixelCopyFinishedListener cb){target=b;crop=new Rect(r);callback=cb;}
        public void finish(int status){if(delivered)throw new AssertionError("callback repeated");delivered=true;callback.onPixelCopyFinished(status);}
    }
    public static void request(Surface source,Rect crop,Bitmap dest,OnPixelCopyFinishedListener cb,Handler h){
        if(failNext){failNext=false;throw new IllegalArgumentException("surface lost");}
        if(dest.w!=crop.width()||dest.h!=crop.height())throw new AssertionError("unscaled readback required");
        if((long)dest.w*dest.h>512*1024L)throw new AssertionError("readback budget");
        for(int y=0;y<dest.h;y++)
            System.arraycopy(source.buffer.pixels,(crop.top+y)*source.buffer.w+crop.left,dest.pixels,y*dest.w,dest.w);
        requests.add(new Request(dest,crop,cb));
    }
}''')
fixture('android.util.Log','public class Log {public static int d(String t,String s){return 0;}}')
fixture('ru.natro.navigation.NavigationBridgeClient', '''
final class NavigationBridgeClient {
    static final java.util.List<String> diagnostics=new java.util.ArrayList<>();
    static boolean failProof;
    static void reportDiagnostic(String detail){if(failProof&&detail.startsWith("turn-proof "))throw new IllegalStateException("diagnostic failure");diagnostics.add(detail);}
}''')
fixture('com.yandex.mapkit.geometry.Point','public class Point {public final double latitude,longitude;public Point(double a,double b){latitude=a;longitude=b;}}')
fixture('ru.natro.navigation.NavigatorStatePublisher','''
final class NavigatorStatePublisher {
    static final class NavigationFrame {boolean routeActive=true,routeProgressValid;int routeSegmentIndex;double routeSegmentPosition;}
    static final class RouteTurnFrame {
        final String id,action; final double latitude,longitude,routeSegmentPosition; final float bearingDegrees; final int routeSegmentIndex;
        RouteTurnFrame(String id,String action,double lat,double lon,float bearing,int index,double fraction){
            this.id=id;this.action=action;latitude=lat;longitude=lon;bearingDegrees=bearing;routeSegmentIndex=index;routeSegmentPosition=fraction;
        }
        boolean hasContent(){return routeSegmentIndex>=0;}
    }
    static final class LaneGuidanceFrame {
        String id; double latitude,longitude,routeSegmentPosition; float bearingDegrees; int routeSegmentIndex;
        boolean hasMapPosition(){return true;}
    }
}''')
fixture('ru.natro.navigation.StockTurnTextures','''
import android.graphics.Bitmap;import java.util.*;
final class StockTurnTextures {
    static final class Texture {
        final Bitmap bitmap; final Object provider=new Object(); final float anchorX,anchorY;
        final boolean combined; final long revision; long associationRevision; long nonRoadAssociationRevision=-1; Object source=new Object();
        String card="";
        Texture(Bitmap b,long r){this(b,r,0,0,true);}
        Texture(Bitmap b,long r,float x,float y,boolean c){bitmap=b;revision=r;anchorX=x;anchorY=y;combined=c;}
    }
    static final IdentityHashMap<Object,List<Texture>> byWindow=new IdentityHashMap<>();
    static long diagnosticSourceToken(Texture texture){return -1;}
    static List<Texture> forWindow(Object key){return byWindow.getOrDefault(key,Collections.emptyList());}
    static final IdentityHashMap<Object,List<Texture>> recent=new IdentityHashMap<>();
    static List<Texture> recentForWindow(Object key,long now){return recent.getOrDefault(key,Collections.emptyList());}
}''')
fixture('ru.natro.navigation.PrimaryTurnReplay', '''
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import android.graphics.*;
import android.os.*;
import android.view.*;
import com.yandex.mapkit.geometry.Point;
import com.yandex.runtime.view.*;
import ru.natro.navigation.NavigatorStatePublisher.*;

public class PrimaryTurnReplay {
    public static final class Projected {
        final float x,y; Projected(float x,float y){this.x=x;this.y=y;}
        public float getX(){return x;}public float getY(){return y;}
    }
    public static final class Window {
        int w=240,h=100,dx=0,dy=0,alternateDx=0;
        public int width(){return w;} public int height(){return h;}
        public Projected worldToScreen(Point p){
            float x=(float)(p.longitude*8);
            return new Projected(x+dx+(x==32?alternateDx:0),(float)(p.latitude*8)+dy);
        }
    }
    public static final class MapView extends ViewGroup {final Window window; MapView(Window w){window=w;} public Window getMapWindow(){return window;}}
    final Window window=new Window(); final MapView view=new MapView(window);
    final NavigationFrame frame=new NavigationFrame();
    final AtomicInteger updates=new AtomicInteger();
    final PrimaryTurnObserver observer=new PrimaryTurnObserver(updates::incrementAndGet);
    long epoch=1;
    final RouteTurnFrame first=turn(10,32,24), second=turn(11,104,32);
    List<RouteTurnFrame> turns=Arrays.asList(first,second);
    final StockTurnTextures.Texture original=texture(1);
    Bitmap screen;

    PrimaryTurnReplay(String mode){
        if(mode.equals("crowded_edge_large") || mode.equals("revised_anchor_competitor")){window.w=1176;window.h=597;}
        if(mode.equals("budget")||mode.equals("far_unique")||mode.equals("large_budget")||mode.equals("unknown_other_tile")||mode.startsWith("dual_segment_64")||mode.equals("large_cold_history")){window.w=1280;window.h=720;}
        view.width=window.w;view.height=window.h;screen=new Bitmap(window.w,window.h);
        if(mode.equals("textureView")||mode.equals("texture_buffer_swap")) view.children.add(new PlatformGLTextureView.TextureViewImpl(screen));
        else if(mode.equals("vulkan")) view.children.add(new PlatformVulkanSurfaceView(screen));
        else if(mode.equals("api28")) view.children.add(new PlatformGLSurfaceViewBelowApi34Workaround(screen));
        else if(mode.equals("foreign_surface")) view.children.add(new SurfaceView(screen));
        else if(mode.equals("nested_surface")){
            ViewGroup inner=new ViewGroup();inner.children.add(new PlatformGLSurfaceView(screen));view.children.add(inner);
        }else view.children.add(new PlatformGLSurfaceView(screen));
        select(original);
    }
    static void check(boolean v,String why){if(!v)throw new AssertionError(why);}
    static RouteTurnFrame turn(int id,int x,int y){return new RouteTurnFrame("turn"+id,"LEFT",y/8d,x/8d,0,id,0);}
    static StockTurnTextures.Texture texture(int v){
        Bitmap b=new Bitmap(32,24);Arrays.fill(b.pixels,0xff234aca);
        for(int y=3;y<19;y++)for(int x=3;x<29;x++)
            if(x%6==1||y==7||(v>1 && x>18 && y>14)) b.pixels[y*32+x]=0xfff0f2ea;
        return new StockTurnTextures.Texture(b,v);
    }
    // Exact opaque rank-five counterexample: the local feature is absent from
    // the ranking probes, but remains mandatory in the strict all-pixel check.
    static StockTurnTextures.Texture fifthRankTexture()throws Exception{
        int w=64,h=32;Bitmap b=new Bitmap(w,h);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int v=24*(y%8);b.pixels[y*w+x]=0xff000000|(v<<16)|(v<<8)|v;
        }
        StockTurnPixelMatcher.Pattern before=StockTurnPixelMatcher.prepare(b.pixels,w,h);
        java.lang.reflect.Field probes=StockTurnPixelMatcher.Pattern.class.getDeclaredField("probes");probes.setAccessible(true);
        java.lang.reflect.Field edges=StockTurnPixelMatcher.Pattern.class.getDeclaredField("edges");edges.setAccessible(true);
        Set<Integer> sampled=new HashSet<>();
        for(int p:(int[])probes.get(before))sampled.add(p);
        for(int p:(int[])edges.get(before))sampled.add(p);
        int hidden=-1;
        for(int y=2;y<h-3&&hidden<0;y++)for(int x=2;x<w-2;x++){
            if(y%8>4)continue;
            boolean safe=true;
            for(int yy=y-1;yy<=y+2;yy++)for(int xx=x-1;xx<=x;xx++)if(sampled.contains(yy*w+xx))safe=false;
            if(safe){hidden=y*w+x;break;}
        }
        check(hidden>=0,"unsampled local feature exists");
        for(int i=0;i<3;i++){
            int v=24*(((hidden+i*w)/w)%8)+80;b.pixels[hidden+i*w]=0xff000000|(v<<16)|(v<<8)|v;
        }
        StockTurnPixelMatcher.Pattern after=StockTurnPixelMatcher.prepare(b.pixels,w,h);
        check(Arrays.equals((int[])probes.get(before),(int[])probes.get(after)),"feature preserves probe ranking");
        return new StockTurnTextures.Texture(b,3);
    }
    void select(StockTurnTextures.Texture t){StockTurnTextures.byWindow.put(window,Collections.singletonList(t));}
    void paint(RouteTurnFrame t,StockTurnTextures.Texture art){
        Projected p=window.worldToScreen(new Point(t.latitude,t.longitude));
        Bitmap b=art.bitmap;
        int x=Math.round(p.x-art.anchorX*b.w),top=Math.round(p.y-art.anchorY*b.h);
        for(int y=0;y<b.h;y++)System.arraycopy(b.pixels,y*b.w,screen.pixels,(top+y)*screen.w+x,b.w);
    }
    void paintFiltered(RouteTurnFrame t,StockTurnTextures.Texture art,double offsetX,double offsetY){
        Projected p=window.worldToScreen(new Point(t.latitude,t.longitude));
        Bitmap b=art.bitmap;
        int dx=(int)Math.ceil(offsetX),dy=(int)Math.ceil(offsetY);
        double fx=dx-offsetX,fy=dy-offsetY;
        int left=Math.round(p.x-art.anchorX*b.w)+dx,top=Math.round(p.y-art.anchorY*b.h)+dy;
        for(int y=0;y<b.h;y++)for(int x=0;x<b.w;x++){
            int x1=Math.min(x+1,b.w-1),y1=Math.min(y+1,b.h-1),value=0xff000000;
            for(int shift=0;shift<=16;shift+=8){
                double a=(b.pixels[y*b.w+x]>>shift)&255,bv=(b.pixels[y*b.w+x1]>>shift)&255;
                double c=(b.pixels[y1*b.w+x]>>shift)&255,d=(b.pixels[y1*b.w+x1]>>shift)&255;
                double upper=a+(bv-a)*fx,lower=c+(d-c)*fx;
                value|=(int)Math.round(upper+(lower-upper)*fy)<<shift;
            }
            screen.pixels[(top+y)*screen.w+left+x]=value;
        }
    }
    PrimaryTurnSample poll(){return observer.observe(view,window,epoch,turns,null,frame);}
    PixelCopy.Request last(){return PixelCopy.requests.get(PixelCopy.requests.size()-1);}
    void complete(int status)throws Exception {
        int before=updates.get();
        long end=System.nanoTime()+2_000_000_000L;
        while(updates.get()==before && System.nanoTime()<end){
            PixelCopy.Request request=last();
            if(!request.delivered)request.finish(status);
            Handler.drain();Thread.sleep(1);
        }
        check(updates.get()>before,"completion must refresh observer");
    }
    PrimaryTurnSample stored()throws Exception{
        java.lang.reflect.Field f=PrimaryTurnObserver.class.getDeclaredField("latest");f.setAccessible(true);
        return (PrimaryTurnSample)f.get(observer);
    }
    void finishInvalidated()throws Exception{
        java.lang.reflect.Field f=PrimaryTurnObserver.class.getDeclaredField("pending");f.setAccessible(true);
        if(f.getBoolean(observer))complete(0);
        else {PixelCopy.Request request=last();if(!request.delivered)request.finish(0);Handler.drain();}
    }
    Object captured()throws Exception{
        java.lang.reflect.Field cb=PixelCopy.Request.class.getDeclaredField("callback");cb.setAccessible(true);
        Object callback=cb.get(last());
        for(java.lang.reflect.Field f:callback.getClass().getDeclaredFields()){
            if(f.getType().getSimpleName().equals("ObservedScene")){f.setAccessible(true);return f.get(callback);}
        }
        throw new AssertionError("actual PixelCopy closure must own captured scene");
    }
    StockTurnPixelMatcher.WorkBudget limitCapture(long units)throws Exception{
        Object captured=captured();java.lang.reflect.Field f=captured.getClass().getDeclaredField("work");f.setAccessible(true);
        StockTurnPixelMatcher.WorkBudget original=(StockTurnPixelMatcher.WorkBudget)f.get(captured);
        StockTurnPixelMatcher.WorkBudget bounded=new StockTurnPixelMatcher.WorkBudget(units,original::stopped);
        f.set(captured,bounded);return bounded;
    }
    Object firstTrial()throws Exception{
        java.lang.reflect.Field cb=PixelCopy.Request.class.getDeclaredField("callback");cb.setAccessible(true);
        Object callback=cb.get(last());
        for(java.lang.reflect.Field f:callback.getClass().getDeclaredFields()){
            if(f.getType().getSimpleName().equals("Tile")){
                f.setAccessible(true);Object tile=f.get(callback);
                java.lang.reflect.Field trials=tile.getClass().getDeclaredField("trials");trials.setAccessible(true);
                return ((List<?>)trials.get(tile)).get(0);
            }
        }
        throw new AssertionError("actual PixelCopy closure must own tile");
    }
    void stopAfterFirstMatch()throws Exception{
        Object trial=firstTrial();java.lang.reflect.Field result=trial.getClass().getDeclaredField("result");result.setAccessible(true);
        Object scene=captured();java.lang.reflect.Field f=scene.getClass().getDeclaredField("work");f.setAccessible(true);
        StockTurnPixelMatcher.WorkBudget original=(StockTurnPixelMatcher.WorkBudget)f.get(scene);
        f.set(scene,new StockTurnPixelMatcher.WorkBudget(4_194_304L,()->{
            try{return original.stopped()||result.get(trial)==StockTurnPixelMatcher.Result.MATCH;}
            catch(IllegalAccessException impossible){throw new AssertionError(impossible);}
        }));
    }
    int misses()throws Exception{
        java.lang.reflect.Field f=PrimaryTurnObserver.class.getDeclaredField("consecutiveMisses");f.setAccessible(true);
        return f.getInt(observer);
    }
    static StockTurnTextures.Texture blankLike(StockTurnTextures.Texture prior,long revision){
        StockTurnTextures.Texture blank=new StockTurnTextures.Texture(new Bitmap(prior.bitmap.w,prior.bitmap.h),revision);
        Arrays.fill(blank.bitmap.pixels,0xff234aca);blank.source=prior.source;
        return blank;
    }
    void advance(long millis){SystemClock.now+=millis;Handler.drain();}
    List<StockTurnTextures.Texture> distinctTextures() {
        List<StockTurnTextures.Texture> arts = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            StockTurnTextures.Texture art = texture(1);
            for (int y = 19; y < 22; y++) art.bitmap.pixels[y * 32 + 3 + 3 * i] = 0xfff0f2ea;
            arts.add(art);
        }
        return arts;
    }

    void deliverTileAndWaitForNext()throws Exception {
        PixelCopy.Request first = last();
        first.finish(PixelCopy.SUCCESS);
        long deadline = System.nanoTime() + 2_000_000_000L;
        while (last() == first && System.nanoTime() < deadline) {
            Handler.drain();
            Thread.sleep(1);
        }
        check(last() != first, "next tile must start after the previous one completes");
    }

    void revisedAnchorCompetitor()throws Exception {
        List<RouteTurnFrame> points = new ArrayList<>();
        points.add(turn(10, 200, 250));
        points.add(turn(11, 410, 300));
        for (int i = 0; i < 8; i++) points.add(turn(12 + i, window.w - 18, 50 + 55 * i));
        List<StockTurnTextures.Texture> arts = distinctTextures();
        arts.set(0, new StockTurnTextures.Texture(arts.get(0).bitmap, 2, .5f, 0, true));
        StockTurnTextures.Texture revision = new StockTurnTextures.Texture(texture(2).bitmap, 9, .34f, 0, true);
        revision.source = arts.get(0).source;
        turns = points;
        StockTurnTextures.byWindow.put(window, arts);
        Arrays.fill(screen.pixels, 0xff040506);
        paint(points.get(0), arts.get(1));
        paintFiltered(points.get(2), revision, -4, 0);
        poll();
        check(!PixelCopy.requests.isEmpty(), "start the crowded capture with the original anchor");
        List<StockTurnTextures.Texture> updated = new ArrayList<>(arts);
        updated.set(0, revision);
        StockTurnTextures.byWindow.put(window, updated);
        // A new anchor makes the edge competitor observable with the first
        // measurement. Its eligible pixels change before subsequent tiles are read.
        window.dx = -4;
        deliverTileAndWaitForNext();
        window.dx = 0;
        complete(PixelCopy.SUCCESS);
        check(stored() == null, "the later geometry cannot certify that the central hit is unique");
        check(NavigationBridgeClient.diagnostics.stream().anyMatch(x -> x.contains("outcome=match_incomplete")),
                "the revised anchor has to reach the measured conflict check");
    }

    // One on-screen turn, nine near the right edge and eight distinct live textures.
    // All points go through observe()/candidates(); movement only changes the public projection.
    void crowdedEdge(String mode)throws Exception {
        boolean large = mode.equals("crowded_edge_large");
        boolean edgeWinner = mode.equals("crowded_edge_winner");
        boolean lateConflict = mode.equals("crowded_edge_late_conflict");
        boolean conflict = mode.equals("crowded_edge_conflict") || lateConflict;
        boolean exactLimit = mode.equals("crowded_edge_at_limit");
        boolean replacementAtLimit = mode.equals("crowded_edge_revision_at_limit");
        boolean overflow = mode.equals("crowded_edge_overflow");
        boolean timeout = mode.equals("crowded_edge_timeout");
        List<StockTurnTextures.Texture> arts = distinctTextures();
        List<RouteTurnFrame> points = new ArrayList<>();
        points.add(turn(10, large ? window.w / 2 : 32, large ? window.h / 2 : 24));
        int edgePoints = replacementAtLimit ? 7 : 9;
        for (int i = 0; i < edgePoints; i++) {
            int y = large ? 50 + 55 * i : 24 + 8 * (i % 3);
            points.add(turn(11 + i, window.w - 12 - i, y));
        }
        if (lateConflict) {
            // The edge is copied first, the central turn last.
            turns = new ArrayList<>(points.subList(1, points.size()));
            turns.add(points.get(0));
        } else {
            turns = points;
        }
        StockTurnTextures.byWindow.put(window, arts);
        Arrays.fill(screen.pixels, 0xff040506);
        StockTurnTextures.Texture centerArt = arts.get(0);
        if (replacementAtLimit) {
            centerArt = texture(2);
            centerArt.source = arts.get(0).source;
        }
        if (!edgeWinner) paint(points.get(0), centerArt);
        if (edgeWinner || conflict) {
            // The queued frame already contains the last edge image at this offset.
            window.dx = -12;
            paint(points.get(9), arts.get(7));
            window.dx = 0;
        }
        poll();
        check(!PixelCopy.requests.isEmpty(), "speculative edge pairs must not starve a fully visible candidate");
        if (replacementAtLimit) {
            // PixelCopy already sampled the new native image. Its command arrives
            // before callback. Keep the other seven original owners in scope.
            List<StockTurnTextures.Texture> withReplacement = new ArrayList<>(arts);
            withReplacement.set(0, centerArt);
            StockTurnTextures.byWindow.put(window, withReplacement);
        }
        if (timeout) {
            PixelCopy.Request late = last();
            advance(1000);
            late.finish(PixelCopy.SUCCESS);
            Handler.drain();
            check(stored() == null && late.target.isRecycled(), "late readback cannot publish expired proof");
        } else {
            // With 24 px of measured motion all eighty pairs can fit. With 12 only
            // a subset fits, and its first and last positive must both participate.
            if (lateConflict) {
                PixelCopy.Request edgeRequest = last();
                check(edgeRequest.crop.left > 32, "edge tile must precede the center tile");
                deliverTileAndWaitForNext();
                check(last() != edgeRequest && last().crop.left <= 32, "center tile follows stationary edge read");
            }
            // At -17 the +/-1 matcher tolerance admits seven edge points. Together
            // with the center this gives exactly 64 (eight points x eight textures).
            if (overflow) window.dx = -24;
            else if (exactLimit) window.dx = -17;
            else if (edgeWinner || conflict) window.dx = -12;
            complete(PixelCopy.SUCCESS);
            PrimaryTurnSample found = stored();
            int pixels = 0;
            for (PixelCopy.Request request : PixelCopy.requests) {
                pixels += request.target.w * request.target.h;
            }
            check(pixels <= 512 * 1024, "whole readback must stay inside the production pixel cap");
            if (overflow || conflict) {
                check(found == null, overflow ? "an untested eligible rival blocks proof" : "two real winners are ambiguous");
            } else {
                int point = edgeWinner ? 9 : 0;
                StockTurnTextures.Texture expected = edgeWinner ? arts.get(7) : centerArt;
                check(found != null && found.turn == points.get(point) && found.texture == expected,
                        "fresh exact pixels select the correct turn and native source");
            }
        }
        if (overflow || timeout) {
            window.dx = 0;
            advance(1000);
            int requests = PixelCopy.requests.size();
            poll();
            check(PixelCopy.requests.size() > requests, "next stationary frame can be captured after rejection");
            complete(PixelCopy.SUCCESS);
            PrimaryTurnSample recovered = stored();
            check(recovered != null && recovered.turn == points.get(0) && recovered.texture == arts.get(0),
                    "a later eligible scene can recover after budget or deadline");
        }
    }
    void run(String which)throws Exception {
        if (which.equals("revised_anchor_competitor")) { revisedAnchorCompetitor(); return; }
        if (which.startsWith("crowded_edge_")) { crowdedEdge(which); return; }
        paint(second,original);PrimaryTurnSample s;
        switch(which) {
        case "dual_segment_64":
        case "dual_segment_64_cold":
            ArrayList<StockTurnTextures.Texture> allTextures=new ArrayList<>();
            ArrayList<RouteTurnFrame> allTurns=new ArrayList<>();
            for(int i=0;i<8;i++){
                allTurns.add(turn(10+i,40+130*i,40));
                StockTurnTextures.Texture art=texture(1);
                for(int y=19;y<22;y++)art.bitmap.pixels[y*32+3+3*i]=0xfff0f2ea;
                allTextures.add(art);
            }
            turns=allTurns;StockTurnTextures.byWindow.put(window,allTextures);
            RouteTurnFrame lastTurn=turns.get(7);StockTurnTextures.Texture lastArt=allTextures.get(7);
            Arrays.fill(screen.pixels,0xff040506);paint(lastTurn,lastArt);
            poll();complete(0);check(poll()!=null,"prime preceding projection with a strict proof");
            if(which.endsWith("cold")){
                java.lang.reflect.Field patterns=PrimaryTurnObserver.class.getDeclaredField("patterns");patterns.setAccessible(true);
                ((Map<?,?>)patterns.get(observer)).clear();
            }
            window.dx=window.dy=24;Arrays.fill(screen.pixels,0xff040506);
            paintFiltered(lastTurn,lastArt,24,24);advance(350);poll();
            Object dualScene=captured();window.dx=window.dy=48;complete(0);s=poll();
            check(s!=null&&s.turn==lastTurn&&s.texture==lastArt&&s.sampledAt==SystemClock.now,
                "64 trials with both measured segments must renew proof, not merely retain priming pixels");
            java.lang.reflect.Field trialCountField=dualScene.getClass().getDeclaredField("trialCount");trialCountField.setAccessible(true);
            check(trialCountField.getInt(dualScene)==64,"the full trial set participates");
            java.lang.reflect.Field budgetField=dualScene.getClass().getDeclaredField("work");budgetField.setAccessible(true);
            StockTurnPixelMatcher.WorkBudget captureWork=(StockTurnPixelMatcher.WorkBudget)budgetField.get(dualScene);
            check(captureWork.used()<=6_291_456L&&!captureWork.stopped(),"complete capture stays within measured global allowance");
            break;
        case "large_cold_history":
            turns=Collections.singletonList(turn(10,40,40));
            ArrayList<StockTurnTextures.Texture> largeTextures=new ArrayList<>();
            for(int i=0;i<9;i++){
                Bitmap large=new Bitmap(900,450);Arrays.fill(large.pixels,0xff234aca);
                for(int y=3;y<447;y++)for(int x=3;x<897;x++)
                    if(x%60==1||y%60==7)large.pixels[y*900+x]=0xfff0f2ea;
                for(int y=445;y<448;y++)large.pixels[y*900+3+3*i]=0xfff0f2ea;
                largeTextures.add(new StockTurnTextures.Texture(large,i+1));
            }
            largeTextures.get(8).source=largeTextures.get(0).source;
            StockTurnTextures.byWindow.put(window,new ArrayList<>(largeTextures.subList(0,8)));
            StockTurnTextures.recent.put(window,Collections.singletonList(largeTextures.get(8)));
            Arrays.fill(screen.pixels,0xff040506);paint(turns.get(0),largeTextures.get(8));
            poll();Object largeScene=captured();complete(0);s=poll();
            check(s!=null&&s.texture==largeTextures.get(8)&&s.sampledAt==SystemClock.now,
                "cold preparation of eight current sources and eligible history must still reach its strict match");
            java.lang.reflect.Field largeWorkField=largeScene.getClass().getDeclaredField("work");largeWorkField.setAccessible(true);
            StockTurnPixelMatcher.WorkBudget largeWork=(StockTurnPixelMatcher.WorkBudget)largeWorkField.get(largeScene);
            check(largeWork.used()<=25_165_824L&&!largeWork.stopped(),"cold large capture has one bounded complete allowance");
            break;
        case "known_unidentifiable_positive":
            StockTurnTextures.Texture unidentified=blankLike(original,2);unidentified.source=new Object();
            StockTurnTextures.byWindow.put(window,Arrays.asList(original,unidentified));
            poll();complete(0);s=poll();check(s!=null&&s.turn==second,
                "fully prepared unidentifiable texture keeps its established exclusion");
            break;
        case "unknown_positive_competitor":
            turns=Arrays.asList(second,first);poll();Object selected=firstTrial();stopAfterFirstMatch();complete(0);
            java.lang.reflect.Field selectedResult=selected.getClass().getDeclaredField("result");selectedResult.setAccessible(true);
            check(selectedResult.get(selected)==StockTurnPixelMatcher.Result.MATCH,"a real strict positive preceded unknown competitor");
            check(poll()==null,"strict hit plus unknown competing route point is not unique proof");
            check(NavigationBridgeClient.diagnostics.stream().anyMatch(d->d.contains("outcome=match_incomplete")),
                "unknown competitor has its own diagnostic, never pixel_mismatch");
            break;
        case "unknown_different_action":
            RouteTurnFrame otherAction=new RouteTurnFrame("other-action","RIGHT",second.latitude,second.longitude,
                second.bearingDegrees,second.routeSegmentIndex,second.routeSegmentPosition);
            turns=Arrays.asList(second,otherAction);poll();stopAfterFirstMatch();complete(0);
            check(poll()==null,"unknown action cannot inherit the positive identity merely by sharing its route position");
            break;
        case "unknown_other_tile":
            turns=Arrays.asList(second,turn(13,1200,640));
            poll();stopAfterFirstMatch();complete(0);
            check(PixelCopy.requests.size()==1,"stopped work cannot request another tile");
            check(poll()==null,"unread competing tile prevents claiming the first tile is unique");
            break;
        case "unknown_same_identity_history":
            turns=Collections.singletonList(second);
            StockTurnTextures.Texture unknownRevision=texture(2);unknownRevision.source=original.source;
            StockTurnTextures.recent.put(window,Collections.singletonList(unknownRevision));
            poll();stopAfterFirstMatch();complete(0);s=poll();
            check(s!=null&&s.texture==original&&s.turn==second&&s.sampledAt==SystemClock.now,
                "strict current hit settles unknown revision only of the same source and turn");
            break;
        case "unknown_negative":
            poll();complete(0);s=poll();check(s!=null,"initial proof");
            Arrays.fill(screen.pixels,0xff123456);
            advance(350);poll();complete(0);check(misses()==1,"first complete absence counted");
            advance(350);poll();limitCapture(last().crop.width()*last().crop.height()+1L);complete(0);
            check(poll()==s&&misses()==1,"unknown never adds a second absence or renews proof");
            advance(350);poll();complete(0);check(poll()==null,"second complete absence still clears after uncertainty");
            break;
        case "capture_budget_unknown":
            poll();complete(0);s=poll();check(s!=null,"initial proof");
            Arrays.fill(screen.pixels,0xff123456);
            for(int i=0;i<2;i++){
                advance(350);poll();long extracted=(long)last().crop.width()*last().crop.height();
                StockTurnPixelMatcher.WorkBudget limit=limitCapture(extracted+1);complete(0);
                check(poll()==s&&misses()==0,"exhausted whole-capture allowance is not absence or new proof");
                check(limit.used()>extracted&&limit.used()<=extracted+1,"matcher entered after copy but shared allowance never exceeded");
            }
            advance(PrimaryTurnSample.FRESH_MS-700);check(poll()==null,"budget uncertainty does not extend freshness");
            break;
        case "capture_prepare_unknown":
            poll();long copied=(long)last().crop.width()*last().crop.height()+original.bitmap.w*original.bitmap.h;
            StockTurnPixelMatcher.WorkBudget bound=limitCapture(copied+1);complete(0);
            check(poll()==null&&bound.used()>copied&&bound.used()<=copied+1,
                "partial preparation is unknown and respects the capture allowance");
            java.lang.reflect.Field cache=PrimaryTurnObserver.class.getDeclaredField("patterns");cache.setAccessible(true);
            check(!((Map<?,?>)cache.get(observer)).containsKey(original),"interrupted preparation must not cache permanent null");
            advance(350);poll();complete(0);check(poll()!=null,"next capture can prepare and prove the same source");
            break;
        case "worker_route_cancel":
        case "worker_deadline_cancel":
            Bitmap.entered=new java.util.concurrent.CountDownLatch(1);Bitmap.resume=new java.util.concurrent.CountDownLatch(1);
            poll();Object oldScene=captured();last().finish(0);
            check(Bitmap.entered.await(2,java.util.concurrent.TimeUnit.SECONDS),"capture worker entered raster extraction");
            if(which.equals("worker_route_cancel")){epoch++;poll();}else advance(900);
            Bitmap.resume.countDown();
            long cancelDeadline=System.nanoTime()+2_000_000_000L;
            PixelCopy.Request old=PixelCopy.requests.get(0);
            while(!old.target.isRecycled()&&System.nanoTime()<cancelDeadline){Handler.drain();Thread.sleep(1);}
            Handler.drain();check(old.target.isRecycled()&&stored()==null,"cancelled worker cannot commit old route proof");
            java.lang.reflect.Field workField=oldScene.getClass().getDeclaredField("work");workField.setAccessible(true);
            StockTurnPixelMatcher.WorkBudget cancelled=(StockTurnPixelMatcher.WorkBudget)workField.get(oldScene);
            check(cancelled.stopped(),"worker observes deadline or generation cancellation");
            Bitmap.entered=null;Bitmap.resume=null;
            if(which.equals("worker_route_cancel")){complete(0);check(poll().routeEpoch==epoch,"new route proceeds after old worker cancellation");}
            break;
        case "fifth_rank_positive":
        case "fifth_rank_ambiguous":
            StockTurnTextures.Texture fifth=fifthRankTexture();select(fifth);
            Arrays.fill(screen.pixels,0xff000000);
            paintFiltered(second,fifth,-.75,-.25);
            if(which.equals("fifth_rank_ambiguous"))paintFiltered(first,fifth,-.75,-.25);
            poll();complete(0);s=poll();
            if(which.equals("fifth_rank_positive"))
                check(s!=null&&s.turn==second&&s.texture==fifth&&s.sampledAt==SystemClock.now,
                    "full observer must acquire exact native rendering beyond the four ranked candidates");
            else check(s==null,"rank-five hits at two route points remain ambiguous");
            break;
        case "initial_subpixel_sweep":
        case "initial_subpixel_sweep_ambiguity":
            for(int direction:new int[]{-1,1})for(int axis=0;axis<3;axis++)
                for(int distance:new int[]{4,24})
                for(double fraction:new double[]{0.125,0.25,0.375,0.5,0.625,0.75,0.875}){
                    observer.clear();window.dx=window.dy=0;Arrays.fill(screen.pixels,0xff123456);
                    // Keep the original four-pixel coverage holes, and also
                    // exercise both outer ends of the maximum measured sweep.
                    double offset=distance==4?(direction>0?1+fraction:-3+fraction)
                            :(direction>0?distance-2+fraction:-distance+fraction);
                    paintFiltered(second,original,axis==1?0:offset,axis==0?0:offset);
                    if(which.endsWith("ambiguity"))
                        paintFiltered(first,original,axis==1?0:offset,axis==0?0:offset);
                    advance(350);check(poll()==null,"first proof must await exact pixel readback");
                    window.dx=axis==1?0:direction*distance;window.dy=axis==0?0:direction*distance;
                    complete(0);s=poll();
                    if(which.endsWith("ambiguity"))
                        check(s==null,"subpixel coverage must check every competing route point");
                    else check(s!=null&&s.turn==second&&s.texture==original&&s.sampledAt==SystemClock.now,
                            "native subpixel between measured projections must acquire first proof: "+direction+"/"+axis+"/"+distance+"/"+fraction);
                }
            break;
        case "surface":
        case "vulkan":
        case "api28":
        case "textureView":
            check(poll()==null,"sample should require completed readback");
            check(last().crop.width()<window.w&&last().crop.height()<window.h,"small crop instead of full screen");
            for(int i=0;i<50;i++)poll();
            check(PixelCopy.requests.size()==1,"one capture in flight");
            complete(0);s=poll();check(s!=null&&s.turn==second&&s.texture==original,"right geo anchor and artwork");
            int count=PixelCopy.requests.size();
            for(int i=0;i<50;i++)poll();check(PixelCopy.requests.size()==count,"sample rate limited");
            advance(340);Arrays.fill(screen.pixels,0xff123456);poll();complete(0);check(poll()!=null,"one render gap retains confirmation");
            advance(340);poll();complete(0);check(poll()==null,"two verified absences clear marker");
            break;
        case "epoch":
            poll(); PixelCopy.Request obsolete=last();epoch=2;poll();
            check(PixelCopy.requests.size()==2,"new route gets own request");
            obsolete.finish(0);check(obsolete.target.isRecycled(),"discarded route bitmap");
            complete(0);s=poll();check(s!=null&&s.routeEpoch==2,"no stale route commit");break;
        case "new_texture":
            poll();complete(0);check(poll()!=null,"baseline visible");
            StockTurnTextures.Texture revision=texture(2);revision.source=original.source;select(revision);
            check(poll()!=null,"distance update retains the confirmed native view binding");
            advance(350);poll();complete(0);check(poll().texture==original,"one in-flight old frame holds original without accepting new pixels");
            advance(350);paint(second,revision);poll();complete(0);s=poll();
            check(s!=null && s.texture==revision,"fresh texture confirmed at same turn");break;
        case "distance_stream":
            poll();complete(0);check(poll()!=null,"initial native artwork");
            for(int i=0;i<30;i++){
                advance(350);StockTurnTextures.Texture next=texture(2+i);next.source=original.source;
                select(next);check(poll()!=null,"meters change cannot erase confirmed turn "+i);
                complete(0);check(poll()!=null,"old GPU frame during replacement "+i);
                Arrays.fill(screen.pixels,0);paint(second,next);
                advance(350);poll();complete(0);s=poll();
                check(s!=null && s.texture==next,"new distance positively verified "+i);
            }
            break;
        case "revision_during_copy":
        case "revision_during_worker":
            // The worker variant changes commands AFTER its only GPU readback.
            // Changes between distinct tile readbacks have a separate UNKNOWN test.
            if(which.equals("revision_during_worker"))turns=Arrays.asList(turn(10,70,32),second);
            poll();complete(0);check(poll()!=null,"initial confirmed turn");
            for(int i=0;i<12;i++){
                advance(350);PrimaryTurnSample before=poll();
                check(before!=null,"continuous visible sign before revision "+i);
                StockTurnTextures.Texture onScreen=StockTurnTextures.byWindow.get(window).get(0);
                StockTurnTextures.Texture next=texture(2+i);next.source=original.source;
                if(which.equals("revision_during_worker")){
                    Bitmap.entered=new java.util.concurrent.CountDownLatch(1);
                    Bitmap.resume=new java.util.concurrent.CountDownLatch(1);
                    last().finish(0);
                    check(Bitmap.entered.await(2,java.util.concurrent.TimeUnit.SECONDS),"pixel worker entered");
                }
                select(next);
                if(which.equals("revision_during_worker"))Bitmap.resume.countDown();
                complete(0);s=poll();
                Bitmap.entered=null;Bitmap.resume=null;
                check(s!=null&&s.sampledAt==SystemClock.now,"observed pixels renew proof despite texture revision "+i);
                check(s.texture!=next||Arrays.equals(next.bitmap.pixels,onScreen.bitmap.pixels),
                    "a callback revision can replace captured pixels only when its complete bitmap is identical");
                Arrays.fill(screen.pixels,0);paint(second,next);
            }
            break;
        case "initial_gpu_revision_lag":
        case "initial_gpu_revision_ambiguity":
            StockTurnTextures.Texture current=texture(2);current.source=original.source;select(current);
            StockTurnTextures.recent.put(window,Collections.singletonList(original));
            if(which.equals("initial_gpu_revision_ambiguity"))paint(first,current);
            check(stored()==null,"initial acquisition has no previous positive proof");
            poll();complete(0);s=poll();
            if(which.equals("initial_gpu_revision_lag"))
                check(s!=null && s.texture==original && s.sampledAt==SystemClock.now,
                    "fresh GPU pixels can prove preceding native revision before first match");
            else check(s==null,"old and new revisions at different turns are ambiguous before first match");
            break;
        case "history_trial_budget":
            ArrayList<RouteTurnFrame> eightTurns=new ArrayList<>();
            for(int i=0;i<8;i++)eightTurns.add(turn(10+i,16+i*24,32));
            turns=eightTurns;
            ArrayList<StockTurnTextures.Texture> eightTextures=new ArrayList<>(),history=new ArrayList<>();
            for(int i=0;i<8;i++){
                StockTurnTextures.Texture active=texture(2+i),older=texture(1);
                older.source=active.source;eightTextures.add(active);history.add(older);
            }
            StockTurnTextures.byWindow.put(window,eightTextures);StockTurnTextures.recent.put(window,history);
            Arrays.fill(screen.pixels,0);poll();check(!PixelCopy.requests.isEmpty(),"history cannot starve original 64-trial scene");
            complete(0);check(poll()==null,"no pixels do not become proof after fallback");
            check(NavigationBridgeClient.diagnostics.stream().anyMatch(v->v.contains("history_budget_fallback=true")
                &&v.contains("trials=64")&&v.contains("historical_trials=0")),"fallback is whole-history, bounded, and visible in diagnostic");
            break;
        case "initial_revision_projection_lag":
            window.dx=5;poll();
            StockTurnTextures.Texture during=texture(2);during.source=original.source;select(during);
            complete(0);check(poll()==null,"first projection-lagged capture remains unconfirmed despite revision churn");
            StockTurnTextures.recent.put(window,Collections.singletonList(original));
            Arrays.fill(screen.pixels,0);paint(second,original);window.dx=10;
            advance(350);poll();complete(0);s=poll();
            check(s!=null && s.texture==original && s.sampledAt==SystemClock.now,
                "independent geometry survives texture churn and helps first exact old-GPU match");
            break;
        case "gpu_revision_lag":
            poll();complete(0);check(poll()!=null,"initial confirmed turn");
            for(int i=0;i<8;i++){
                advance(350);StockTurnTextures.Texture next=texture(2+i);next.source=original.source;
                select(next);poll();complete(0);s=poll();
                check(s!=null&&s.texture==original,"old texture still visible on GPU must remain "+i);
                check(s.sampledAt==SystemClock.now,"old pixels actually reverified, not TTL extension "+i);
            }
            Arrays.fill(screen.pixels,0);advance(350);poll();complete(0);check(poll()!=null,"one blank frame");
            advance(350);poll();complete(0);check(poll()==null,"confirmed disappearance clears despite revision cache");
            break;
        case "revision_miss_during_copy":
            poll();complete(0);s=poll();
            Arrays.fill(screen.pixels,0);
            for(int i=0;i<2;i++){
                advance(350);poll();StockTurnTextures.Texture next=texture(2+i);next.source=original.source;
                select(next);complete(0);
                check(poll()==s,"changing source is not a verified absence "+i);
            }
            SystemClock.now=s.sampledAt+PrimaryTurnSample.FRESH_MS;
            check(poll()==null,"unmatched revisions cannot extend evidence deadline");break;
        case "revision_ambiguity":
            poll();complete(0);check(poll()!=null,"initial proof");
            paint(first,original);advance(350);poll();
            StockTurnTextures.Texture changed=texture(2);changed.source=original.source;select(changed);
            complete(0);check(poll()==null,"real spatial ambiguity still clears across source revision");break;
        case "revision_cache_ambiguity":
            poll();complete(0);check(poll()!=null,"initial proof");
            StockTurnTextures.Texture competitor=texture(2);competitor.source=original.source;
            select(competitor);paint(first,competitor);advance(350);poll();complete(0);
            check(poll()==null,"different revisions at different route positions remain ambiguous");
            check(NavigationBridgeClient.diagnostics.stream().anyMatch(d->d.contains("cause=ambiguous_pixels")),"journal records the actual hide reason");break;
        case "same_source_same_pixels":
            poll();complete(0);check(poll()!=null,"initial proof");
            StockTurnTextures.Texture equivalent=texture(1);equivalent.source=original.source;
            select(equivalent);advance(350);poll();complete(0);
            check(poll()!=null,"two matching revisions of the same source are not two distinct signs");break;
        case "new_owner":
            poll();complete(0);check(poll()!=null,"initial proof");
            select(texture(2));check(poll()==null,"new native view cannot inherit old route binding");break;
        case "copy_failure":
            poll();complete(0);s=poll();
            advance(350);poll();complete(1);check(poll()==s,"one copy failure does not remove visible sign");
            advance(350);poll();complete(0);check(poll()!=null,"capture recovers without disappearance");break;
        case "ambiguous_after_confirmation":
            poll();complete(0);check(poll()!=null,"initial proof");
            paint(first,original);advance(350);poll();complete(0);
            check(poll()==null,"ambiguity never receives a grace period");break;
        case "passed_after_confirmation":
            poll();complete(0);check(poll()!=null,"initial proof");
            frame.routeProgressValid=true;frame.routeSegmentIndex=12;
            check(poll()==null,"passing the confirmed turn clears immediately");break;
        case "motion_stream":
            for(int i=0;i<30;i++){
                window.dx=(i%5)*6;Arrays.fill(screen.pixels,0);paint(second,original);
                if(i>0)advance(350);poll();window.dx+=5;complete(0);s=poll();
                check(s!=null && s.turn==second,"moving capture must renew proof "+i);
                check(s.sampledAt==SystemClock.now,"motion proof timestamp actually renewed");
            }
            break;
        case "queued_projection_lag":
            poll();complete(0);check(poll()!=null,"initial exact native binding");
            for(int i=0;i<20;i++){
                advance(350);
                Arrays.fill(screen.pixels,0);paint(second,original);
                window.dx=(i%4+1)*5;
                poll();complete(0);s=poll();
                check(s!=null && s.turn==second,"queued GPU image remains visible during camera lag "+i);
                check(s.sampledAt==SystemClock.now,"lagged pixels positively remeasured, never extend old proof "+i);
            }
            Arrays.fill(screen.pixels,0);advance(350);poll();complete(0);
            check(poll()!=null,"one actual blank capture retains existing bounded grace");
            advance(350);poll();complete(0);check(poll()==null,"two actual absences still withdraw lagged binding");
            check(NavigationBridgeClient.diagnostics.stream().anyMatch(v->v.startsWith("turn-proof ")
                &&v.contains("outcome=matched_preceding")&&v.contains("physical_display=unknown")),
                "bounded proof telemetry identifies newly matched queued pixels without physical-display claim");
            break;
        case "proof_diagnostic_failure":
            NavigationBridgeClient.failProof=true;poll();complete(0);s=poll();
            check(s!=null && s.turn==second,"telemetry failure cannot discard exact pixels or suppress refresh");
            advance(350);Arrays.fill(screen.pixels,0);poll();complete(0);
            advance(350);poll();complete(0);check(poll()==null,"real disappearance remains observable without diagnostics");
            break;
        case "upper_edge_visible":
        case "upper_edge_anchor_outside":
        case "upper_edge_competing_turn":
        case "upper_edge_unobservable_rival":
        case "upper_edge_partial":
        case "upper_edge_unmeasured": {
            int projectedY = which.equals("upper_edge_anchor_outside") ? -4 : 15;
            RouteTurnFrame site = turn(13, 104, projectedY);
            StockTurnTextures.Texture art = new StockTurnTextures.Texture(original.bitmap, 2, 0, .75f, true);
            select(art);
            turns = which.equals("upper_edge_competing_turn")
                    ? Arrays.asList(site, turn(14, 104, projectedY - 2)) : Collections.singletonList(site);
            if (which.equals("upper_edge_unobservable_rival"))
                turns = Arrays.asList(site, turn(14, 220, 65));
            Arrays.fill(screen.pixels, 0xff040506);
            int top = Math.round(projectedY - art.anchorY * art.bitmap.h);
            if (which.equals("upper_edge_partial")) {
                for (int row = -top; row < art.bitmap.h; row++)
                    System.arraycopy(art.bitmap.pixels, row * art.bitmap.w, screen.pixels,
                            (row + top) * screen.w + 104, art.bitmap.w);
            } else {
                int gap = which.equals("upper_edge_unmeasured") ? 5 : 0;
                paintFiltered(site, art, 0, -top + gap);
            }
            poll();
            check(!PixelCopy.requests.isEmpty(), "a nearby viewport boundary can still contain complete artwork");
            complete(0);s = stored();
            if (which.equals("upper_edge_visible") || which.equals("upper_edge_anchor_outside")) {
                check(s != null && s.turn == site && s.texture == art && s.sampledAt == SystemClock.now,
                        "full stock bitmap at the upper boundary proves the current native turn");
                check(NavigationBridgeClient.diagnostics.stream().anyMatch(d -> d.contains("matched_upper_edge=true")),
                        "upper-edge proof is identified without recording placement or image data");
            } else {
                check(s == null, "partial, displaced or competing upper-edge artwork cannot become proof");
                String outcome = which.equals("upper_edge_competing_turn") ? "ambiguous"
                        : which.equals("upper_edge_unobservable_rival") ? "match_incomplete" : "pixel_mismatch";
                check(NavigationBridgeClient.diagnostics.stream().anyMatch(d -> d.contains("outcome=" + outcome)),
                        "upper-edge rejection has the correct proof reason");
            }
            break;
        }
        case "unobservable_bound_absence": {
            poll();complete(0);s = stored();
            check(s != null && s.turn == second, "first capture establishes a current binding");
            Arrays.fill(screen.pixels, 0xff040506);
            window.dx = 116;
            for (int i = 0; i < 2; i++) {
                advance(350);poll();complete(0);
                check(stored() == s && misses() == 0,
                        "a checked rival cannot prove absence when the confirmed owner's position is unobservable");
            }
            advance(PrimaryTurnSample.FRESH_MS - 700);poll();
            check(stored() == null, "unobservable trials cannot renew the prior proof");
            break;
        }
        case "edge_capture_motion":
        case "edge_shift_only":
        case "edge_unmeasured": {
            RouteTurnFrame site=turn(13,208,32);turns=Collections.singletonList(site);
            Arrays.fill(screen.pixels,0);paint(site,original);
            window.dx=which.equals("edge_shift_only")?1:12;
            poll();check(!PixelCopy.requests.isEmpty(),"reserve visible portion of bounded edge envelope");
            if(which.equals("edge_capture_motion"))window.dx=0;
            complete(0);s=stored();
            if(which.equals("edge_unmeasured")){
                check(s==null,"crop contains full image but its offset is unmeasured");
                check(NavigationBridgeClient.diagnostics.stream().anyMatch(d -> d.contains("outcome=geometry_unobservable")
                        && d.contains("geometry_unobservable_trials=1") && d.contains("pixel_mismatch_trials=0")),
                        "no measured complete position is a geometry exclusion, distinct from a checked pixel mismatch");
            }
            else check(s!=null && s.turn==site && s.sampledAt==SystemClock.now,
                "accept complete in-frame artwork at a measured or one-pixel raster offset");break;
        }
        case "handoff_projection_no_first_tile": {
            RouteTurnFrame site=turn(12,204,32);turns=Collections.singletonList(site);
            StockTurnTextures.Texture large=new StockTurnTextures.Texture(new Bitmap(64,24),1);
            select(large);Arrays.fill(screen.pixels,0);poll();
            check(PixelCopy.requests.isEmpty()&&stored()==null,"first clipped source has no pixels or proof");
            StockTurnTextures.Texture small=texture(2);
            StockTurnTextures.byWindow.put(window,Arrays.asList(large,small));
            paint(site,small);window.dx=16;advance(350);poll();
            check(!PixelCopy.requests.isEmpty(),"measure new compact source at previous screen projection");
            complete(0);s=stored();
            check(s!=null && s.turn==site && s.texture==small && s.sampledAt==SystemClock.now,
                "only the second capture's full visible bitmap establishes the first binding");break;
        }
        case "handoff_projection_edge":
        case "handoff_projection_added":
        case "handoff_projection_ambiguous":
        case "handoff_projection_changed_action": {
            boolean edge=which.equals("handoff_projection_edge");
            RouteTurnFrame site=edge ? turn(12,204,32) : second;
            turns=Arrays.asList(first,site);
            Arrays.fill(screen.pixels,0);poll();complete(0);
            check(stored()==null,"first capture only measures camera coordinates");
            StockTurnTextures.Texture fresh=texture(2);
            StockTurnTextures.byWindow.put(window,Arrays.asList(original,fresh));
            if(which.equals("handoff_projection_changed_action"))
                turns=Collections.singletonList(new RouteTurnFrame(site.id,"RIGHT",site.latitude,
                    site.longitude,0,site.routeSegmentIndex,site.routeSegmentPosition));
            else turns=Arrays.asList(site,first);
            paint(site,fresh);
            if(which.equals("handoff_projection_ambiguous"))paint(first,original);
            window.dx=16;
            advance(350);poll();complete(0);s=stored();
            if(which.equals("handoff_projection_ambiguous")||which.equals("handoff_projection_changed_action"))
                check(s==null,"competing pixels or different route action cannot become proof");
            else check(s!=null && s.turn==site && s.texture==fresh && s.sampledAt==SystemClock.now,
                "new owner must be proved against fresh pixels at the retained route projection");
            break;
        }
        case "initial_projection_lag":
        case "initial_projection_expired":
        case "initial_projection_owner_changed":
        case "initial_projection_ambiguity":
            if(which.equals("initial_projection_ambiguity"))turns=Arrays.asList(second,turn(12,120,32));
            window.dx=5;poll();complete(0);check(poll()==null,"first lagged frame cannot invent a binding");
            Arrays.fill(screen.pixels,0);paint(second,original);
            window.dx=which.equals("initial_projection_ambiguity")?-11:10;
            if(which.equals("initial_projection_owner_changed"))select(texture(2));
            advance(which.equals("initial_projection_expired")?901:350);poll();complete(0);s=poll();
            if(which.equals("initial_projection_lag"))
                check(s!=null && s.turn==second && s.sampledAt==SystemClock.now,
                    "fresh geometry from unmatched capture enables a new positive acquisition");
            else check(s==null,"geometry-only history cannot bypass lifetime/source/unique-match guards");
            break;
        case "queued_projection_ambiguity":
            turns=Arrays.asList(second,turn(12,120,32));
            poll();complete(0);check(poll()!=null,"unique initial exact binding");
            advance(350);window.dx=-16;poll();complete(0);
            check(poll()==null,"a preceding projection is checked for every competing turn, not just the winner");
            break;
        case "queued_projection_outside_bound":
        case "queued_projection_expired":
        case "queued_projection_owner_changed":
        case "queued_projection_epoch_changed":
            poll();complete(0);s=poll();check(s!=null,"initial exact binding");
            advance(which.equals("queued_projection_expired")?PrimaryTurnSample.FRESH_MS:350);
            window.dx=which.equals("queued_projection_outside_bound")?30:5;
            poll();
            if(which.equals("queued_projection_owner_changed"))select(texture(2));
            if(which.equals("queued_projection_epoch_changed")){epoch++;poll();}
            complete(0);
            if(which.equals("queued_projection_outside_bound")){
                check(poll()==s,"outside trajectory cannot renew proof");
                advance(350);poll();complete(0);
            }
            check(poll()==null,"lag must not authorize excessive motion, expired proof or another owner/epoch");
            break;
        case "swept_ambiguous":
            turns=Arrays.asList(second,turn(12,120,32));poll();window.dx=-16;complete(0);
            check(poll()==null,"two measured sweeps can explain the same visible pixels; reject");break;
        case "expired_transition":
            poll();complete(0);s=poll();
            StockTurnTextures.Texture next=texture(2);next.source=original.source;select(next);
            SystemClock.now+=PrimaryTurnSample.FRESH_MS;
            check(poll()==null,"unconfirmed replacement never extends proof lifetime");break;
        case "changed_during_callback":
            poll();select(texture(2));complete(0);check(poll()==null,"revision changed before callback");break;
        case "confirmed_motion":
            poll();complete(0);s=poll();check(s!=null,"baseline confirmed");
            window.dx=6;check(poll()==s,"camera pan must not erase confirmed route position");
            advance(350);poll();window.dx=10;complete(0);
            check(poll()!=null && poll().sampledAt==SystemClock.now,
                    "the still-visible queued GPU image is positively confirmed along the preceding camera segment");
            SystemClock.now+=PrimaryTurnSample.FRESH_MS;check(poll()==null,"continued misses cannot renew old evidence");break;
        case "wrong_projection":
            poll();window.dx=40;complete(0);check(poll()==null,"camera moved outside bounded capture sweep");break;
        case "competitor_moved":
            poll();window.alternateDx=40;complete(0);
            check(stored()==null,"moving a competitor invalidates batch even if winning turn stayed still");break;
        case "ambiguous":
            paint(first,original);poll();complete(0);check(poll()==null,"two genuine matching turns left ambiguous");break;
        case "adjacent":
            turns=Arrays.asList(second,turn(12,105,32));poll();complete(0);
            check(poll()==null,"subpixel search can match 2 adjacent points; fail closed");break;
        case "anchor":
            StockTurnTextures.Texture reversed=new StockTurnTextures.Texture(original.bitmap,2,.9375f,.875f,true);
            Arrays.fill(screen.pixels,0);paint(second,reversed);select(reversed);poll();complete(0);s=poll();
            check(s!=null&&s.texture==reversed&&s.turn==second,"noncentral stock texture tip in physical pixels");
            advance(350);Arrays.fill(screen.pixels,0);paint(second,original);poll();complete(0);
            check(poll()!=null,"single incomplete frame retains old confirmation");
            advance(350);poll();complete(0);check(poll()==null,"other orientation cannot confirm this tip");break;
        case "lane_site":
            turns=Collections.emptyList();LaneGuidanceFrame lane=new LaneGuidanceFrame();
            lane.id="site";lane.latitude=second.latitude;lane.longitude=second.longitude;lane.routeSegmentIndex=11;
            StockTurnTextures.Texture maneuver=new StockTurnTextures.Texture(original.bitmap,2,0,0,false);
            select(maneuver);observer.observe(view,window,epoch,turns,lane,frame);
            check(PixelCopy.requests.isEmpty(),"maneuver-only candidate cannot be attached to a route lane site");
            select(original);advance(350);observer.observe(view,window,epoch,turns,lane,frame);complete(0);
            s=observer.observe(view,window,epoch,turns,lane,frame);
            check(s!=null&&s.turn.action.equals("LANE_SITE")&&s.texture.combined,"combined stock sign at exact lane route site");break;
        case "view_hidden":
            poll();PixelCopy.Request hidden=last();view.shown=false;check(poll()==null,"hidden primary map");
            hidden.finish(0);check(hidden.target.isRecycled(),"cancelled capture disposed");
            view.shown=true;advance(350);poll();complete(1);check(poll()==null,"failed copy clears");break;
        case "secure":
            view.activity.w.lp.flags=WindowManager.LayoutParams.FLAG_SECURE;
            check(poll()==null && PixelCopy.requests.isEmpty(),"secure window never read");break;
        case "foreign_surface":
        case "nested_surface":
            check(poll()==null && PixelCopy.requests.isEmpty(),"only the actual SDK primary render buffer is eligible");break;
        case "surface_swap":
            poll();view.children.set(0,new PlatformGLSurfaceView(new Bitmap(window.w,window.h)));
            complete(0);check(stored()==null,"replacement render view in same primary MapView rejects old pixels");break;
        case "buffer_resize":
        case "buffer_destroy":
            poll();SurfaceView surface=(SurfaceView)view.children.get(0);
            check(surface.callbacks.size()==1,"one surface lifecycle subscription");
            if(which.equals("buffer_resize"))surface.signalResize();else surface.signalDestroy();
            finishInvalidated();
            check(stored()==null,"same Java holder with changed native buffer rejects old pixels");
            observer.clear();check(surface.callbacks.isEmpty(),"observer unregisters when route detaches");break;
        case "texture_buffer_swap":
            poll();((TextureView)view.children.get(0)).recreate(new Bitmap(window.w,window.h));
            complete(0);check(stored()==null,"recreated TextureView backing invalidates capture");break;
        case "detached":
            poll();view.attached=false;complete(0);
            check(stored()==null && poll()==null,"detached primary rejects result");break;
        case "passed":
            poll();frame.routeProgressValid=true;frame.routeSegmentIndex=12;
            check(poll()==null,"after turn excluded");last().finish(0);check(poll()==null,"old capture excluded");break;
        case "age":
            poll();SystemClock.now+=1200;complete(0);check(poll()==null,"old pixels must be rejected");break;
        case "budget":
            RouteTurnFrame far=turn(12,1200,640);
            turns=Arrays.asList(second,far);paint(far,original);
            poll();if(!PixelCopy.requests.isEmpty())complete(0);
            check(poll()==null,"multiple genuine matches on separated tiles must stay ambiguous");break;
        case "far_unique":
            RouteTurnFrame unique=turn(12,1200,640);
            turns=Arrays.asList(first,unique);paint(unique,original);
            poll();complete(0);s=poll();
            check(s!=null&&s.turn==unique,"matching distant candidate participates");
            check(PixelCopy.requests.size()==2,"independent small distant readbacks");
            int total=0;for(PixelCopy.Request r:PixelCopy.requests)total+=r.target.w*r.target.h;
            check(total<512*1024,"aggregate readback budget");break;
        case "large_budget":
            select(new StockTurnTextures.Texture(new Bitmap(400,470),2));
            turns=Arrays.asList(turn(12,16,16),turn(13,426,16),turn(14,836,16));
            check(poll()==null&&PixelCopy.requests.isEmpty(),"over-budget candidate set discarded as a whole");break;
        case "hung":
            poll();PixelCopy.Request stalled=last();advance(950);poll();check(last()!=stalled,"retry after stalled capture");
            complete(0);check(poll()!=null,"recovered after stall");
            stalled.finish(1);check(stalled.target.isRecycled()&&poll()!=null,"expired callback cannot hide fresh capture");break;
        case "outstanding":
            poll();PixelCopy.Request oldest=last();advance(950);poll();
            advance(950);poll();check(PixelCopy.requests.size()==2,"at most two real outstanding requests");
            oldest.finish(0);poll();check(PixelCopy.requests.size()==3,"room to retry when old native request returns");break;
        case "busy_worker":
            Bitmap.entered=new java.util.concurrent.CountDownLatch(1);Bitmap.resume=new java.util.concurrent.CountDownLatch(1);
            poll();last().finish(0);
            check(Bitmap.entered.await(2,java.util.concurrent.TimeUnit.SECONDS),"worker started");
            advance(950);poll();last().finish(0);
            advance(950);poll();check(PixelCopy.requests.size()==2,"worker queue and native calls share the cap");
            Bitmap.resume.countDown();
            long deadline=System.nanoTime()+2_000_000_000L;
            while(!PixelCopy.requests.get(1).target.isRecycled() && System.nanoTime()<deadline){Handler.drain();Thread.sleep(1);}
            check(PixelCopy.requests.get(1).target.isRecycled(),"timed out worker released captured bitmap");break;
        case "request_throw":
            PixelCopy.failNext=true;check(poll()==null&&PixelCopy.requests.isEmpty(),"readback failure relinquishes batch");
            advance(350);poll();complete(0);check(poll()!=null,"success following failed request");break;
        case "cached_scope":
            turns=Collections.singletonList(second);poll();complete(0);check(poll()!=null,"first result");
            turns=Arrays.asList(second,turn(12,105,32));
            check(poll()==null,"new competitor immediately invalidates cached result");break;
        case "added_alternative":
            turns=Collections.singletonList(second);poll();
            turns=Arrays.asList(second,turn(12,105,32));poll();
            complete(0);check(stored()==null,"new eligible nearby turn invalidates pending sample");break;
        case "added_texture":
            turns=Collections.singletonList(second);poll();
            StockTurnTextures.byWindow.put(window,Arrays.asList(original,texture(1)));poll();
            complete(0);check(stored()==null,"new interchangeable stock artwork invalidates pending sample");break;
        case "removed_negative_source":
        case "returned_negative_source":
        case "removed_winning_source":
        case "changed_remaining_source":
        case "removed_source_expiry":
            turns=Collections.singletonList(second);
            StockTurnTextures.Texture negative=texture(2);
            StockTurnTextures.byWindow.put(window,Arrays.asList(original,negative));
            paint(second,original);poll();complete(0);
            PrimaryTurnSample proved=poll();check(proved!=null,"initial unique source with negative competitor");
            if(which.equals("removed_winning_source")){
                StockTurnTextures.byWindow.put(window,Collections.singletonList(negative));
                check(poll()==null,"removing winner must revoke proof");break;
            }
            if(which.equals("changed_remaining_source")){
                StockTurnTextures.Texture changedNegative=texture(2);changedNegative.source=negative.source;
                changedNegative.associationRevision=negative.associationRevision+1;
                StockTurnTextures.byWindow.put(window,Arrays.asList(original,changedNegative));
                check(poll()==null,"changed competitor is unproved even when its pixels look unchanged");break;
            }
            StockTurnTextures.byWindow.put(window,Collections.singletonList(original));
            check(poll()==proved,"removing only disproved competitor preserves original sample");
            if(which.equals("returned_negative_source")){
                StockTurnTextures.byWindow.put(window,Arrays.asList(original,negative));
                check(poll()==null,"returning competitor must reprove even if it was present in original capture");
            }else if(which.equals("removed_source_expiry")){
                advance(PrimaryTurnSample.FRESH_MS);
                check(poll()==null,"subset retention cannot extend original freshness");
            }
            break;
        case "positive_action_conflict":
        case "positive_action_conflict_reversed":
            original.card="complete native command";
            RouteTurnFrame actionConflict=new RouteTurnFrame("same-position-other-action","RIGHT",
                    second.latitude,second.longitude,second.bearingDegrees,second.routeSegmentIndex,second.routeSegmentPosition);
            turns=which.endsWith("reversed")?Arrays.asList(actionConflict,second):Arrays.asList(second,actionConflict);
            paint(second,original);poll();complete(0);
            check(poll()==null,"two positive actions cannot become a unique source by iteration order");
            check(NavigationBridgeClient.diagnostics.stream().anyMatch(d->d.contains("outcome=ambiguous")
                    &&d.contains("ambiguous_samples=1")&&d.contains("conflict_difference_mask=16")
                    &&d.contains("conflict_scope=within_tile")),"bounded conflicting-action evidence");
            break;
        case "window_conflict_counters":
            original.card="complete native command";
            turns=Collections.singletonList(second);paint(second,original);poll();complete(0);check(poll()!=null,"first capture");
            RouteTurnFrame windowConflict=new RouteTurnFrame("same-position-other-action","RIGHT",
                    second.latitude,second.longitude,second.bearingDegrees,second.routeSegmentIndex,second.routeSegmentPosition);
            advance(350);turns=Arrays.asList(second,windowConflict);poll();complete(0);check(poll()==null,"intermediate conflict");
            advance(350);turns=Collections.singletonList(second);poll();complete(0);check(poll()!=null,"later complete positive");
            advance(1800);poll();complete(0);
            check(NavigationBridgeClient.diagnostics.stream().anyMatch(d->d.contains("outcome=matched;")
                    &&d.contains("ambiguous_samples=1")&&d.contains("window_conflict_difference_mask=16")
                    &&d.contains("within_tile_conflicts=1")),"unprinted ambiguity survives until next summary");
            break;
        case "equivalent_two_owners":
        case "equivalent_three_owners":
        case "equivalent_different_payload":
        case "equivalent_hidden_pixel_difference":
        case "equivalent_different_anchor":
        case "equivalent_different_combined":
        case "equivalent_unknown_third":
        case "equivalent_comparison_incomplete":
        case "equivalent_member_changes":
        case "equivalent_member_removed":
        case "equivalent_added_competitor":
        case "equivalent_expiry":
        case "equivalent_route_reset":
        case "equivalent_distinct_positions":
        case "equivalent_distinct_identity":
            original.card="complete frozen native command";
            StockTurnTextures.Texture twin=texture(1);twin.card=original.card;
            StockTurnTextures.Texture thirdOwner=texture(1);thirdOwner.card=original.card;
            turns=Collections.singletonList(second);
            if(which.equals("equivalent_hidden_pixel_difference")){
                original.bitmap.pixels[0]=0x00000001;twin.bitmap.pixels[0]=0x00000002;
            }
            if(which.equals("equivalent_different_anchor"))
                twin=new StockTurnTextures.Texture(twin.bitmap,2,.000001f,0,true);
            if(which.equals("equivalent_different_combined"))
                twin=new StockTurnTextures.Texture(twin.bitmap,2,0,0,false);
            twin.card=original.card;
            if(which.equals("equivalent_different_payload"))thirdOwner.card="different full native command";
            if(which.equals("equivalent_distinct_positions"))
                turns=Arrays.asList(second,new RouteTurnFrame("another-route-position","LEFT",second.latitude,
                        second.longitude,0,second.routeSegmentIndex+1,0));
            if(which.equals("equivalent_distinct_identity"))
                turns=Arrays.asList(second,new RouteTurnFrame("another-canonical-identity","LEFT",second.latitude,
                        second.longitude,0,second.routeSegmentIndex-1,1));
            boolean threeOwners=which.equals("equivalent_three_owners")||which.equals("equivalent_different_payload")
                    ||which.equals("equivalent_unknown_third");
            StockTurnTextures.byWindow.put(window,threeOwners?Arrays.asList(original,twin,thirdOwner):Arrays.asList(original,twin));
            paint(second,original);poll();
            if(which.equals("equivalent_comparison_incomplete")){
                Object compareScene=captured();java.lang.reflect.Field compareWork=compareScene.getClass().getDeclaredField("work");compareWork.setAccessible(true);
                compareWork.set(compareScene,new StockTurnPixelMatcher.WorkBudget(25_165_824L,()->{
                    for(StackTraceElement at:Thread.currentThread().getStackTrace())
                        if(at.getClassName().endsWith("PrimaryTurnObserver")&&at.getMethodName().equals("equivalentOutput"))return true;
                    return false;
                }));
            }
            if(which.equals("equivalent_unknown_third")){
                Object gs=captured();java.lang.reflect.Field gw=gs.getClass().getDeclaredField("work");gw.setAccessible(true);
                java.lang.reflect.Field members=gs.getClass().getDeclaredField("proofGroup");members.setAccessible(true);
                gw.set(gs,new StockTurnPixelMatcher.WorkBudget(25_165_824L,()->{
                    try{return ((List<?>)members.get(gs)).size()>=2;}catch(Exception bad){throw new RuntimeException(bad);}
                }));
            }
            complete(0);PrimaryTurnSample equivalentGroupProof=poll();
            boolean rejectGroup=which.equals("equivalent_different_payload")||which.equals("equivalent_hidden_pixel_difference")
                    ||which.equals("equivalent_different_anchor")||which.equals("equivalent_different_combined")
                    ||which.equals("equivalent_unknown_third")||which.equals("equivalent_comparison_incomplete")||which.equals("equivalent_distinct_positions")
                    ||which.equals("equivalent_distinct_identity");
            if(rejectGroup){
                check(equivalentGroupProof==null,"all positive and unknown competitors must agree on complete output and identity");
                if(which.equals("equivalent_comparison_incomplete"))
                    check(NavigationBridgeClient.diagnostics.stream().anyMatch(d->d.contains("outcome=match_incomplete")),
                            "incomplete full-output comparison cannot masquerade as a negative or positive");
                break;
            }
            check(equivalentGroupProof!=null&&equivalentGroupProof.ownerUnbound()&&equivalentGroupProof.proofGroup.size()==(threeOwners?3:2),
                    "equal complete positive owners produce frozen output proof, never unique ownership");
            check(equivalentGroupProof.forMap()==null,"equivalent commands do not authorize representative map artwork");
            if(which.equals("equivalent_member_changes")){
                StockTurnTextures.Texture changedMember=texture(1);changedMember.source=twin.source;
                changedMember.card="new distance from one owner";
                StockTurnTextures.byWindow.put(window,Arrays.asList(original,changedMember));
                check(poll()==null,"any member revision change revokes frozen group");
            }else if(which.equals("equivalent_member_removed")){
                StockTurnTextures.byWindow.put(window,Collections.singletonList(original));
                check(poll()==null,"group cannot select remaining owner without a new proof");
            }else if(which.equals("equivalent_added_competitor")){
                StockTurnTextures.byWindow.put(window,Arrays.asList(original,twin,thirdOwner));
                check(poll()==null,"new group competitor requires new proof");
            }else if(which.equals("equivalent_expiry")){
                advance(1500);check(poll()==null,"group expires at original sample time");
            }else if(which.equals("equivalent_route_reset")){
                epoch++;check(poll()==null,"group cannot cross route epoch");
            }
            break;
        default: throw new AssertionError(which);
        }
    }
    public static void main(String[] args)throws Exception {new PrimaryTurnReplay(args[0]).run(args[0]);}
}''')


class PrimaryTurnObserverTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.work = tempfile.TemporaryDirectory()
        out = Path(cls.work.name)
        sources = []
        for name, body in JAVA.items():
            file = out / name
            file.parent.mkdir(parents=True, exist_ok=True)
            file.write_text(body)
            sources.append(str(file))
        for name in ['PrimaryTurnObserver', 'PrimaryTurnSample', 'StockTurnPixelMatcher', 'ReflectMethods']:
            sources.append(str(MOD / (name + '.java')))
        subprocess.run(['java', 'com.sun.tools.javac.Main', '-d', str(out), *sources], check=True)

    @classmethod
    def tearDownClass(cls):
        cls.work.cleanup()

    def run_case(self, case):
        subprocess.run(['java', '-cp', self.work.name, 'ru.natro.navigation.PrimaryTurnReplay', case], check=True)

    def test_proved_source_removal_and_positive_action_conflict(self):
        for case in ['removed_negative_source', 'returned_negative_source', 'removed_winning_source',
                     'changed_remaining_source', 'removed_source_expiry',
                     'positive_action_conflict', 'positive_action_conflict_reversed', 'window_conflict_counters']:
            with self.subTest(case=case):
                self.run_case(case)

    def test_equivalent_frozen_output_group(self):
        for case in ['equivalent_two_owners', 'equivalent_three_owners', 'equivalent_different_payload',
                     'equivalent_hidden_pixel_difference', 'equivalent_different_anchor',
                     'equivalent_different_combined', 'equivalent_unknown_third', 'equivalent_comparison_incomplete', 'equivalent_member_changes',
                     'equivalent_member_removed', 'equivalent_added_competitor', 'equivalent_expiry',
                     'equivalent_route_reset', 'equivalent_distinct_positions', 'equivalent_distinct_identity']:
            with self.subTest(case=case):
                self.run_case(case)

    def test_captures_and_lifecycle(self):
        for case in ['distance_stream','new_owner','copy_failure','ambiguous_after_confirmation','passed_after_confirmation','motion_stream','swept_ambiguous','expired_transition','surface','textureView','vulkan','api28','epoch','new_texture','changed_during_callback','foreign_surface','nested_surface',
                     'surface_swap','buffer_resize','buffer_destroy','texture_buffer_swap',
                     'confirmed_motion','wrong_projection','competitor_moved','ambiguous','adjacent','anchor','lane_site','view_hidden','secure','detached','passed','age',
                     'budget','far_unique','large_budget','hung','outstanding','busy_worker','request_throw','cached_scope','added_alternative','added_texture']:
            with self.subTest(case=case):
                self.run_case(case)

    def test_crowded_edge_trial_budget(self):
        for case in ("crowded_edge_small", "crowded_edge_large", "crowded_edge_winner",
                     "crowded_edge_conflict", "crowded_edge_late_conflict",
                     "crowded_edge_at_limit", "crowded_edge_revision_at_limit",
                     "crowded_edge_overflow", "crowded_edge_timeout", "revised_anchor_competitor"):
            with self.subTest(case=case):
                self.run_case(case)

    def test_projection_acquisition_during_source_handoff(self):
        for case in ['handoff_projection_no_first_tile', 'handoff_projection_edge', 'handoff_projection_added', 'handoff_projection_ambiguous',
                     'handoff_projection_changed_action', 'edge_capture_motion', 'edge_shift_only', 'edge_unmeasured']:
            with self.subTest(case=case):
                self.run_case(case)

    def test_complete_upper_edge_artwork_and_competing_turns(self):
        for case in ('upper_edge_visible', 'upper_edge_anchor_outside', 'upper_edge_competing_turn',
                     'upper_edge_unobservable_rival', 'upper_edge_partial', 'upper_edge_unmeasured',
                     'unobservable_bound_absence'):
            with self.subTest(case=case):
                self.run_case(case)

    def test_initial_source_history(self):
        for case in ['initial_gpu_revision_lag','initial_gpu_revision_ambiguity',
                     'initial_revision_projection_lag','history_trial_budget']:
            with self.subTest(case=case):
                self.run_case(case)

    def test_initial_subpixel_sweep(self):
        self.run_case('initial_subpixel_sweep')
        self.run_case('initial_subpixel_sweep_ambiguity')

    def test_async_distance_revision(self):
        for case in ['revision_during_copy','revision_during_worker','gpu_revision_lag',
                     'revision_miss_during_copy','revision_ambiguity','revision_cache_ambiguity',
                     'same_source_same_pixels']:
            with self.subTest(case=case):
                self.run_case(case)

    def test_queued_gpu_projection(self):
        for case in ['proof_diagnostic_failure','initial_projection_lag','initial_projection_expired','initial_projection_owner_changed','initial_projection_ambiguity',
                     'queued_projection_lag', 'queued_projection_ambiguity', 'queued_projection_outside_bound',
                     'queued_projection_expired', 'queued_projection_owner_changed', 'queued_projection_epoch_changed']:
            with self.subTest(case=case):
                self.run_case(case)

    def test_rank_five_acquisition(self):
        self.run_case('fifth_rank_positive')
        self.run_case('fifth_rank_ambiguous')

    def test_unknown_never_becomes_absence_or_unique_source(self):
        for case in ['known_unidentifiable_positive', 'unknown_positive_competitor', 'unknown_different_action', 'unknown_other_tile', 'unknown_same_identity_history',
                     'unknown_negative', 'capture_budget_unknown', 'capture_prepare_unknown']:
            with self.subTest(case=case):
                self.run_case(case)

    def test_worker_cancellation(self):
        for case in ['worker_route_cancel', 'worker_deadline_cancel']:
            with self.subTest(case=case):
                self.run_case(case)

    def test_complete_dual_segment_64_trials(self):
        self.run_case('dual_segment_64')
        self.run_case('dual_segment_64_cold')
        self.run_case('large_cold_history')
