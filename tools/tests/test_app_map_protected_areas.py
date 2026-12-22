"""Production app geometry with affine View doubles; no GPU/physical-display assertion."""
from pathlib import Path
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "app/src/main/java/dezz/status/widget/navigation"

STUBS = {
    "android/graphics/RectF.java": """package android.graphics;
public class RectF { public float left,top,right,bottom;
 public void set(float l,float t,float r,float b){left=l;top=t;right=r;bottom=b;}
 public void setEmpty(){set(0,0,0,0);}
 public void offset(float x,float y){left+=x;right+=x;top+=y;bottom+=y;}
 public boolean intersect(float l,float t,float r,float b){
  if(left<r&&l<right&&top<b&&t<bottom){set(Math.max(left,l),Math.max(top,t),Math.min(right,r),Math.min(bottom,b));return true;}return false;}
} """,
    "android/graphics/Matrix.java": """package android.graphics;
public class Matrix { public float a=1,b=0,c=0,d=1,x=0,y=0;
 public boolean invert(Matrix out){float det=a*d-b*c;if(det==0)return false;
  out.a=d/det;out.b=-b/det;out.c=-c/det;out.d=a/det;
  out.x=-(out.a*x+out.c*y);out.y=-(out.b*x+out.d*y);return true;}
 public void mapRect(RectF r){float[] xx={r.left,r.right,r.right,r.left},yy={r.top,r.top,r.bottom,r.bottom};
  float l=Float.POSITIVE_INFINITY,t=l,ri=Float.NEGATIVE_INFINITY,bo=ri;
  for(int i=0;i<4;i++){float u=a*xx[i]+c*yy[i]+x,v=b*xx[i]+d*yy[i]+y;l=Math.min(l,u);t=Math.min(t,v);ri=Math.max(ri,u);bo=Math.max(bo,v);}r.set(l,t,ri,bo);}
} """,
    "android/view/View.java": """package android.view;
import android.graphics.Matrix;
public class View {public static final int VISIBLE=0;public int width=500,height=300,left,top,visibility;
 public float alpha=1;public boolean shown=true;public Matrix matrix=new Matrix();
 public int getWidth(){return width;}public int getHeight(){return height;}public int getLeft(){return left;}public int getTop(){return top;}
 public int getVisibility(){return visibility;}public float getAlpha(){return alpha;}public boolean isShown(){return shown;}public Matrix getMatrix(){return matrix;}}
""",
    "android/view/ViewGroup.java": """package android.view;
public class ViewGroup extends View {public int pad;
public int getPaddingLeft(){return pad;}public int getPaddingTop(){return pad;}public int getPaddingRight(){return pad;}public int getPaddingBottom(){return pad;}}
""",
    "android/view/Surface.java": "package android.view; public class Surface {}",
    "dezz/status/widget/navigation/NavigationHudEndpointService.java": """package dezz.status.widget.navigation;
import android.view.Surface;import java.util.Arrays;
public class NavigationHudEndpointService {public static float[] viewport,areas;public static int count;
 public static void publishMapProtectedAreas(Surface s,boolean cluster,int w,int h,float[] v,float[] r,int n){
  viewport=v.clone();areas=Arrays.copyOf(r,n*4);count=n;}}
""",
    "dezz/status/widget/navigation/ProtectedAreasReplay.java": """package dezz.status.widget.navigation;
import android.view.*;import java.util.Arrays;
public class ProtectedAreasReplay {
 static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);}
 static void near(float want,float got){check(Math.abs(want-got)<.001f,"expected "+want+" actual "+got);}
 static void rect(float l,float t,float r,float b){float[] a=NavigationHudEndpointService.areas;check(a.length==4,"one footprint");near(l,a[0]);near(t,a[1]);near(r,a[2]);near(b,a[3]);}
 public static void main(String[] ignored){
  MapProtectedAreasCollector collector=new MapProtectedAreasCollector();final float[][] captured={null};
  collector.setListener((a,n,l,t,r,b)->captured[0]=Arrays.copyOf(a,n*4));
  collector.begin(10,20,100,80);collector.add(-50,-50,30,40);collector.add(101,25,150,40);collector.add(Float.NaN,0,20,20);collector.finish();
  check(Arrays.equals(captured[0],new float[]{10,20,30,40}),"clip actual canvas and reject invisible/nonfinite");
  collector.begin(0,0,1000,1000);for(int i=0;i<100;i++)collector.add(i,i,i+1,i+1);collector.finish();
  check(captured[0].length==256,"bounded frame");near(63,captured[0][252]);near(100,captured[0][254]);
  collector.begin(0,0,1000,1000);collector.finish();check(captured[0].length==0,"hidden/removed regions disappear next pass");
  ViewGroup parent=new ViewGroup();View canvas=new View(),map=new View();Surface surface=new Surface();
  map.left=100;map.top=50;map.width=200;map.height=100;
  MapProtectedAreasPublisher pub=new MapProtectedAreasPublisher();
  float[] areas={110,60,160,90,0,0,30,30};
  pub.publish(parent,canvas,map,surface,false,400,200,true,12,20,0,0,0,areas,2,0,0,500,300);
  rect(20,20,120,80);float[] v=NavigationHudEndpointService.viewport;
  near(0,v[0]);near(0,v[1]);near(400,v[2]);near(200,v[3]);near(24,v[4]);near(40,v[5]);near(40,v[6]);
  map.left=-50;map.top=-25;
  pub.publish(parent,canvas,map,surface,true,400,200,true,0,0,0,0,0,new float[]{0,0,25,25},1,0,0,500,300);
  rect(100,50,150,100);v=NavigationHudEndpointService.viewport;near(100,v[0]);near(50,v[1]);near(400,v[2]);near(200,v[3]);
  map.left=20;map.top=10;map.matrix.a=map.matrix.d=2;map.matrix.x=10;map.matrix.y=5;
  canvas.left=5;canvas.top=5;canvas.matrix.a=canvas.matrix.d=2;
  pub.publish(parent,canvas,map,surface,false,200,100,true,0,0,0,0,0,new float[]{22.5f,15,32.5f,25},1,0,0,500,300);
  rect(10,10,20,20);
  canvas.left=canvas.top=0;canvas.matrix.a=canvas.matrix.d=1;map.left=100;map.top=50;map.matrix.a=map.matrix.d=1;map.matrix.x=map.matrix.y=0;
  pub.publish(parent,canvas,map,surface,true,400,200,true,0,0,10,15,0,areas,1,0,0,500,300);
  v=NavigationHudEndpointService.viewport;near(20,v[0]);near(30,v[1]);near(380,v[2]);near(200,v[3]);
  check(v.length==11,"independent cluster attachment envelope");near(15,v[7]);near(22.5f,v[8]);near(385,v[9]);near(200,v[10]);
  pub.publish(parent,canvas,map,surface,true,400,200,true,0,0,10,15,0,
        new float[]{112,61,135,64},1,0,0,500,300);
  rect(24,22.5f,70,28);
  pub.publish(parent,canvas,map,surface,true,400,200,true,0,0,10,15,0,areas,1,109,64,500,300);
  v=NavigationHudEndpointService.viewport;near(18,v[7]);near(28,v[8]);
  pub.publish(parent,canvas,map,surface,true,400,200,false,0,0,10,15,0,areas,1,0,0,500,300);
  v=NavigationHudEndpointService.viewport;near(0,v[2]);near(0,v[9]);check(NavigationHudEndpointService.count==0,"hidden");
  map.alpha=0;pub.publish(parent,canvas,map,surface,false,400,200,true,0,0,0,0,0,areas,1,0,0,500,300);
  check(NavigationHudEndpointService.count==0,"hidden map has no occupied pixels");v=NavigationHudEndpointService.viewport;near(0,v[2]);near(0,v[3]);
  map.alpha=1;pub.publish(parent,canvas,map,surface,false,400,200,true,0,0,0,0,0,new float[0],0,0,0,500,300);
  check(NavigationHudEndpointService.count==0,"removing last widget clears previous IPC snapshot");near(400,NavigationHudEndpointService.viewport[2]);
 }
} """,
}


class AppMapProtectedAreasTest(unittest.TestCase):
    def test_actual_canvas_to_buffer_transform_visibility_and_bounded_frame(self):
        with tempfile.TemporaryDirectory() as temporary:
            folder = Path(temporary)
            files = []
            for name, content in STUBS.items():
                target = folder / name
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_text(content)
                files.append(str(target))
            files += [str(SOURCE / name) for name in (
                "MapProtectedAreasCollector.java", "MapProtectedAreasPublisher.java")]
            compiled = subprocess.run(["java", "com.sun.tools.javac.Main", "-d", temporary, *files],
                                      capture_output=True, text=True)
            self.assertEqual(compiled.returncode, 0, compiled.stderr)
            result = subprocess.run(["java", "-cp", temporary,
                                     "dezz.status.widget.navigation.ProtectedAreasReplay"],
                                    capture_output=True, text=True, timeout=10)
            self.assertEqual(result.returncode, 0, result.stderr)


    def test_production_endpoint_coalesces_and_rejects_retired_surface_and_geometry(self):
        from test_map_visibility_recovery import method
        production = (SOURCE / "NavigationHudEndpointService.java").read_text()
        publish = method(production, "public static void publishMapProtectedAreas(")
        publish = publish.replace("@NonNull ", "")
        replay = r"""import java.util.Arrays;
class EndpointReplay {
 static class Surface {boolean valid=true;boolean isValid(){return valid;}}
 static class MapProtectedAreasCollector {static final int MAX_RECTS=64;}
 static class SurfaceLease {Surface surface;int width=200,height=100;
  float[] protectedViewport,protectedRects;long protectedRevision;
  SurfaceLease(Surface s){surface=s;}}
 static final Object SURFACE_LOCK=new Object();
 static SurfaceLease publishedSurface,publishedClusterSurface;
 static EndpointReplay instance;
 boolean protectedAreasSendPosted;Handler handler=new Handler();Runnable sendLatestProtectedAreas=()->{};
 static class Handler {int posts;void postDelayed(Runnable run,long delay){if(delay!=80)throw new AssertionError();posts++;}}
 PUBLISH
 static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);}
 public static void main(String[] args){
  instance=new EndpointReplay();Surface s=new Surface();publishedSurface=new SurfaceLease(s);
  float[] v={0,0,200,100,8,10,10},r={20,20,50,40};
  publishMapProtectedAreas(s,false,200,100,v,r,1);
  check(publishedSurface.protectedRevision==1 && instance.handler.posts==1,"first frame queued");
  publishMapProtectedAreas(s,false,200,100,v,r,1);
  check(publishedSurface.protectedRevision==1 && instance.handler.posts==1,"identical frames do not allocate/queue/revise");
  r[0]=22;check(publishedSurface.protectedRects[0]==20,"snapshot immutable across canvas reuse");
  publishMapProtectedAreas(s,false,200,100,v,r,1);
  check(publishedSurface.protectedRevision==2 && instance.handler.posts==1,"changed latest replaces pending, one task");
  publishMapProtectedAreas(s,false,199,100,v,r,1);
  publishMapProtectedAreas(new Surface(),false,200,100,v,r,1);
  publishMapProtectedAreas(s,false,200,100,v,r,65);
  v[4]=Float.NaN;publishMapProtectedAreas(s,false,200,100,v,r,1);v[4]=8;
  check(publishedSurface.protectedRevision==2,"wrong size/owner/oversize/nonfinite rejected");
  Surface replacement=new Surface();publishedSurface=new SurfaceLease(replacement);
  publishMapProtectedAreas(s,false,200,100,v,r,1);
  check(publishedSurface.protectedRevision==0,"retired surface cannot populate replacement generation");
  publishMapProtectedAreas(replacement,false,200,100,v,new float[0],0);
  check(publishedSurface.protectedRevision==1 && publishedSurface.protectedRects.length==0,"empty current frame clears occupied geometry");
  publishedClusterSurface=new SurfaceLease(s);publishMapProtectedAreas(s,true,200,100,v,r,1);
  check(publishedClusterSurface.protectedRects.length==4 && publishedSurface.protectedRects.length==0,"two displays independent");
  float[] extended={20,10,180,90,0,0,0,15,7.5f,185,92.5f};
  publishMapProtectedAreas(s,true,200,100,extended,r,1);
  check(publishedClusterSurface.protectedRevision==2 && publishedClusterSurface.protectedViewport[8]==7.5f,"both masks stored");
  extended[8]=9;publishMapProtectedAreas(s,true,200,100,extended,r,1);
  check(publishedClusterSurface.protectedRevision==3,"a changed parent clip alone invalidates old geometry");
  publishedClusterSurface=null;publishMapProtectedAreas(s,true,200,100,v,r,1);
  check(publishedClusterSurface==null,"revoked lease never resurrected");
 }
}
""".replace("PUBLISH", publish).replace("NavigationHudEndpointService current = instance;", "EndpointReplay current = instance;")
        with tempfile.TemporaryDirectory() as temporary:
            target = Path(temporary) / "EndpointReplay.java"
            target.write_text(replay)
            result = subprocess.run(["java", "com.sun.tools.javac.Main", "-d", temporary, str(target)],
                                    capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stderr)
            result = subprocess.run(["java", "-cp", temporary, "EndpointReplay"], capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stderr)

    def test_actual_bridge_routes_bounded_finite_geometry_and_rejects_malformed_payload(self):
        from test_map_visibility_recovery import method
        production = (ROOT / "navigator-mod/src/main/java/ru/natro/navigation/NavigationBridgeClient.java").read_text()
        apply = method(production, "private void applyProtectedAreas(")
        replay = r"""import java.util.HashMap;
class BridgeReplay {
 static final String KEY_SURFACE_GENERATION="generation",KEY_SURFACE_WIDTH="width",KEY_SURFACE_HEIGHT="height";
 static class Bundle extends HashMap<String,Object> {
  float[] getFloatArray(String k){return (float[])get(k);}
  boolean getBoolean(String k,boolean d){return containsKey(k)?(Boolean)get(k):d;}
  long getLong(String k,long d){return containsKey(k)?(Long)get(k):d;}
  int getInt(String k,int d){return containsKey(k)?(Integer)get(k):d;}}
 static class HudMapRenderer {int calls;long generation,revision;int width,height;float[] mask;
  void updateProtectedAreas(long g,long r,int w,int h,float[] v,float[] a){calls++;mask=v;generation=g;revision=r;width=w;height=h;}}
 HudMapRenderer hudMapRenderer=new HudMapRenderer(),clusterMapRenderer=new HudMapRenderer();
 APPLY
 static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);}
 public static void main(String[] args){BridgeReplay client=new BridgeReplay();Bundle b=new Bundle();
  b.put("map_viewport",new float[]{0,0,200,100,8,10,10});b.put("map_protected_rects",new float[]{20,20,40,40});
  b.put("generation",7L);b.put("sequence",12L);b.put("width",200);b.put("height",100);
  client.applyProtectedAreas(b);check(client.hudMapRenderer.calls==1&&client.clusterMapRenderer.calls==0,"default HUD only");
  check(client.hudMapRenderer.generation==7&&client.hudMapRenderer.revision==12&&client.hudMapRenderer.width==200&&client.hudMapRenderer.height==100,"lease identity unchanged");
  b.put("map_cluster",true);b.put("map_protected_rects",new float[0]);client.applyProtectedAreas(b);
  check(client.hudMapRenderer.calls==1&&client.clusterMapRenderer.calls==1,"empty frame routed to cluster independently");
  b.put("map_protected_rects",new float[260]);client.applyProtectedAreas(b);
  b.put("map_protected_rects",new float[3]);client.applyProtectedAreas(b);
  b.put("map_protected_rects",new float[]{0,0,Float.NaN,10});client.applyProtectedAreas(b);
  b.put("map_protected_rects","malformed");client.applyProtectedAreas(b);
  b.put("map_protected_rects",new float[0]);b.put("map_viewport",new float[6]);client.applyProtectedAreas(b);
  b.put("map_viewport",new float[]{0,0,200,100,Float.POSITIVE_INFINITY,0,0});client.applyProtectedAreas(b);
  check(client.clusterMapRenderer.calls==1,"oversize/partial/nonfinite/wrong-typed payload never reaches renderer");
  check(client.clusterMapRenderer.mask.length==7,"4.0.8 sender still supplies the strict composition");
  b.put("map_viewport",new float[]{20,10,180,90,0,0,0});
  b.put("map_tip_viewport",new float[]{15,7.5f,185,92.5f});
  client.applyProtectedAreas(b);check(client.clusterMapRenderer.mask.length==11
      && client.clusterMapRenderer.mask[8]==7.5f,"extra area belongs to this cluster frame only");
  b.put("map_cluster",false);client.applyProtectedAreas(b);check(client.hudMapRenderer.mask.length==7,"HUD ignores cluster envelope");
  b.put("map_cluster",true);
  for(float[] invalid:new float[][]{new float[3],{Float.NaN,7,185,92},{15,7,201,92},{15,12,185,92}}){
    b.put("map_tip_viewport",invalid);client.applyProtectedAreas(b);
    check(client.clusterMapRenderer.mask.length==7,"strict fallback for invalid optional data");
  }
 }}""".replace("APPLY", apply)
        with tempfile.TemporaryDirectory() as temporary:
            target = Path(temporary) / "BridgeReplay.java"
            target.write_text(replay)
            compiled = subprocess.run(["java", "com.sun.tools.javac.Main", "-d", temporary, str(target)],
                                      capture_output=True, text=True)
            self.assertEqual(compiled.returncode, 0, compiled.stderr)
            result = subprocess.run(["java", "-cp", temporary, "BridgeReplay"], capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stderr)

    def test_actual_composite_metrics_use_current_layout_without_handoff_padding(self):
        from test_map_visibility_recovery import method
        production = (ROOT / "app/src/main/java/dezz/status/widget/instrument/InstrumentClusterView.java").read_text()
        guard = method(production, "private void protectNavigationMetrics(")
        protect = method(production, "private void protectDrawnBounds(")
        replay = r"""import dezz.status.widget.navigation.MapProtectedAreasCollector;
import java.util.Arrays;
class HandoffReplay {
 static class RectF {float left,top,right,bottom;RectF(float l,float t,float r,float b){left=l;top=t;right=r;bottom=b;}}
 boolean editorMode;MapProtectedAreasCollector protectedAreas=new MapProtectedAreasCollector();float[] frame;
 HandoffReplay(){protectedAreas.setListener((a,n,l,t,r,b)->frame=Arrays.copyOf(a,n*4));}
 GUARD
 PROTECT
 static void check(boolean yes,String why){if(!yes)throw new AssertionError(why);}
 void render(RectF current,boolean own,int count,int alpha){
  protectedAreas.begin(0,0,300,200);
  protectNavigationMetrics(current,count,alpha);
  protectedAreas.finish();}
 boolean blocked(float l,float t,float r,float b){for(int i=0;i<frame.length;i+=4)
  if(frame[i]<r&&l<frame[i+2]&&frame[i+1]<b&&t<frame[i+3])return true;return false;}
 public static void main(String[] args){HandoffReplay h=new HandoffReplay();
  RectF shown=new RectF(20,95,180,160),hidden=new RectF(20,20,180,160);
  h.render(shown,true,3,255);float[] before=h.frame;
  check(Arrays.equals(before,new float[]{20,95,180,160}),"protect current metrics instead of counterfactual expanded area");
  check(h.blocked(30,100,100,140),"current metrics remain mandatory");
  check(!h.blocked(30,40,100,80)&&!h.blocked(0,0,15,15),"separately protected main card and empty outer padding are not synthesized metrics");
  h.render(shown,false,3,255);check(Arrays.equals(before,h.frame),"destination ready/unready cannot change current metrics geometry");
  h.render(shown,true,3,255);check(Arrays.equals(before,h.frame),"repeated ready state does not oscillate metrics mask");
  h.render(hidden,true,3,255);check(Arrays.equals(h.frame,new float[]{20,20,180,160}),"real changed geometry is still reflected");
  h.render(new RectF(20,175,180,175),true,3,255);check(h.frame.length==0,"empty current metrics reserve no hypothetical area");
  h.render(shown,true,0,255);check(h.frame.length==0,"disabled metric options reserve no area");
  h.render(shown,true,3,0);check(h.frame.length==0,"transparent metrics reserve no area");
  h.editorMode=true;h.render(shown,true,3,255);check(h.frame.length==0,"editor reserves no live handoff geometry");
 }
}""".replace("GUARD", guard).replace("PROTECT", protect)
        with tempfile.TemporaryDirectory() as temporary:
            target = Path(temporary) / "HandoffReplay.java"
            target.write_text(replay)
            compiled = subprocess.run(["java", "com.sun.tools.javac.Main", "-d", temporary,
                                       str(target), str(SOURCE / "MapProtectedAreasCollector.java")],
                                      capture_output=True, text=True)
            self.assertEqual(compiled.returncode, 0, compiled.stderr)
            result = subprocess.run(["java", "-cp", temporary, "HandoffReplay"], capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stderr)


if __name__ == "__main__":
    unittest.main()
