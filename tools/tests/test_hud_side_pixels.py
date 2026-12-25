# SPDX-License-Identifier: GPL-3.0-or-later
"""Check the production side transform with a synthetic raster and an affine canvas.
This is a JDK pixel/anchor test, not a MapKit or Android device renderer.
"""
from pathlib import Path
import subprocess
import tempfile
import unittest

if __package__:
    from . import test_primary_turn_placemark as recording
else:
    import test_primary_turn_placemark as recording


class HudSidePixelTest(unittest.TestCase):
    def test_split_pixels_and_anchor(self):
        base = recording.TestPrimaryTurnPlacemark.recording_sources()
        fixtures = {
            "com.yandex.mapkit.geometry.Point": base["com.yandex.mapkit.geometry.Point"],
            "android.content.Context": "public class Context {}",
            "android.view.View": "public class View {}",
            "android.graphics.PointF": base["android.graphics.PointF"],
            "android.graphics.RectF": base["android.graphics.RectF"].replace("public void inset", """
                public float width(){return right-left;}
                public float height(){return bottom-top;}
                public boolean isEmpty(){return width()<=0 || height()<=0;}
                public void inset"""),
            "android.graphics.Paint": """
                public class Paint { public static final int FILTER_BITMAP_FLAG=2; public Paint(int flags){} }
            """,
            "android.graphics.Matrix": """
                public class Matrix {
                    java.awt.geom.AffineTransform affine;
                    public void setValues(float[] v) {
                        affine=new java.awt.geom.AffineTransform(v[0],v[3],v[1],v[4],v[2],v[5]);
                    }
                }
            """,
            "android.graphics.Bitmap": """
                public class Bitmap extends java.awt.image.BufferedImage {
                    int density;
                    public enum Config {ARGB_8888}
                    public Bitmap(int w,int h){super(w,h,TYPE_INT_ARGB);}
                    public static Bitmap createBitmap(int w,int h,Config config){return new Bitmap(w,h);}
                    public void getPixels(int[] pixels,int offset,int stride,int x,int y,int w,int h){
                        getRGB(x,y,w,h,pixels,offset,stride);
                    }
                    public boolean isRecycled(){return false;}
                    public void setDensity(int d){density=d;}
                    public int getDensity(){return density;}
                }
            """,
            "android.graphics.Canvas": """
                public class Canvas {
                    java.awt.Graphics2D g;
                    public Canvas(Bitmap b){ g=b.createGraphics(); }
                    public void save(){}
                    public void restore(){g.setClip(null);}
                    public void clipRect(int x,int y,int r,int b){g.clipRect(x,y,r-x,b-y);}
                    public void drawBitmap(Bitmap src,float x,float y,Paint p){
                        assert (int)x==x && (int)y==y;
                        g.drawImage(src,(int)x,(int)y,null);
                    }
                    public void drawBitmap(Bitmap src,Matrix m,Paint p){
                        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
                                           java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                        g.drawImage(src,m.affine,null);
                        g.dispose();
                    }
                }
            """,
            "ru.natro.navigation.LaneGuidanceAppearance": """
                class LaneGuidanceAppearance {
                    int cornerRadius; Object cardColor;
                    boolean same(Object o){return false;}
                    void configureTurnFactory(Object f,float a,float b){}
                    void configureView(android.view.View v){}
                    void configureDirectionBlocks(android.view.View v,Object f,boolean night){}
                    Object createImage(Object t,Object a,float scale){return null;}
                }
            """,
            "ru.natro.navigation.SidePixels": """
                import android.graphics.*;
                import ru.natro.navigation.MapOverlayPlacementCoordinator.Footprint;
                public class SidePixels {
                    public record Pixel(float getX,float getY){}
                    public static class Projection {
                        public Pixel worldToScreen(com.yandex.mapkit.geometry.Point p) {
                            return new Pixel(364+(float)((p.y-37)*1000),128.1f+(float)((p.x-55)*1000));
                        }
                    }

                    static void maskedTip(boolean right, boolean fractional, int variant){
                        var c=new MapOverlayPlacementCoordinator(true);
                        c.attach(new Projection(),728,190);
                        c.updateNavigationState(true,true,0,0,55.0163,37,24);
                        c.beginLayout();
                        int width=132, h=80, split=62;
                        int left=right?0:16, tip=right?width:0;
                        Footprint raw=new Footprint(right?"BOTTOM_RIGHT":"BOTTOM_LEFT",width,h,
                                (float)tip/width,78f/h,new RectF(left,0,left+116,fractional?61.75f:62),0);
                        Footprint raised=raw.raisedCorner(variant,190);
                        var plan=c.new TurnPlan("primary_turn",55,37,0,0,null,1000);
                        plan.consider(java.util.List.of(raised));
                        Footprint f=plan.finish(false);
                        assert f!=null && f.maskedRows>=4 && f.maskedRows<=6 && f.sideRise()==0 : "v="+variant+" fractional="+fractional+" "+c.rejectedTurnGeometry();
                        assert f.anchorX==raised.anchorX && f.anchorY==raised.anchorY;
                        assert f.width==raised.width && f.height==raised.height;
                        assert Math.abs(f.anchorX*f.width-tip)<.001f;
                        assert Math.abs(f.anchorY*f.height-(split+16*f.stretch))<.001f;
                        assert c.reserveExactIfClear("primary_turn","test",55,37,f);
                        // Make every pixel in the source tail opaque. Even an oversized
                        // native tail cannot bleed through the measured raster mask.
                        Bitmap src=new Bitmap(width,h);
                        src.setDensity(240);
                        for(int y=0;y<h;y++)for(int x=0;x<width;x++){
                            if(y>=split)src.setRGB(x,y,0xffff0033);
                            else if(x>=left && x<left+116)src.setRGB(x,y,0xff010100+x*256+y);
                        }
                        Bitmap out=FactoryTurnRenderer.raiseCorner(src,f);
                        assert out.getDensity()==240 && out.getWidth()==width;
                        int tailPixels=0;
                        for(int y=0;y<out.getHeight();y++)for(int x=0;x<width;x++){
                            if(y<split)assert out.getRGB(x,y)==src.getRGB(x,y);
                            else if(x<f.tailLeft() || x>=f.tailRight() || y>=f.tailBottom())
                                assert out.getRGB(x,y)==0;
                            else if(out.getRGB(x,y)!=0){
                                tailPixels++;
                                assert 128.1f-f.anchorY*f.height+y+1<=124.4f;
                            }
                        }
                        assert tailPixels>0;
                        c.updateNavigationState(true,true,0,0,55.010,37,24);
                        c.beginLayout();
                        assert !c.stillClear("primary_turn",55,37,f);
                        assert !c.reserveExactIfClear("primary_turn","test",55,37,f);
                    }

                    static void maskedSide(boolean right,int pad,boolean corridor) {
                        var c=new MapOverlayPlacementCoordinator(true);
                        c.attach(new Projection(),728,190);
                        c.updateNavigationState(true,true,0,0,55.0163,37,24);
                        if(corridor)c.setProtectedAreas(new float[]{0,0,728,190,0,15,15},
                            new float[]{0,0,728,54, 0,149,728,190});
                        c.beginLayout();
                        int arm=52+pad,w=73+arm,h=90,left=right?0:arm,tip=right?w-pad:pad;
                        Footprint raw=new Footprint(right?"RIGHT_CENTER":"LEFT_CENTER",w,h,
                                (float)tip/w,.5f,new RectF(left,0,left+73,h),3);
                        var plan=c.new TurnPlan("primary_turn",55,37,0,0,null,1000);
                        assert plan.needsCursorSide();
                        if(corridor)plan.considerCursorStrip(java.util.List.of(raw));
                        else plan.consider(plan.cursorSides(java.util.List.of(raw)));
                        Footprint f=plan.finish(false);
                        assert f!=null && f.cursorSide() && f.sideRise()>0;
                        if(corridor)assert f.sideRise()>=25 && f.sideRise()<=29;
                        assert c.reserveExactIfClear("primary_turn","test",55,37,f);
                        assert Math.abs(f.anchorX*w-tip)<.001f;
                        assert Math.abs(f.anchorY*f.height-(45+f.sideRise()))<.001f;
                        Bitmap src=new Bitmap(w,h);
                        for(int x=0;x<w;x++)for(int y=0;y<h;y++)src.setRGB(x,y,0xff010100+x*256+y);
                        Bitmap out=FactoryTurnRenderer.tiltSide(src,f);
                        for(int x=0;x<w;x++)for(int y=0;y<f.height;y++){
                            int pixel=out.getRGB(x,y);
                            if(x>=left && x<left+73 && y<h)assert pixel==src.getRGB(x,y);
                            else if(x>=f.sideLeft() && x<f.sideRight() && y>=f.sideTop() && y<f.sideBottom()){
                                assert pixel!=0;
                                float sx=364-f.anchorX*w+x;
                                assert right?sx+1<=344:sx>=384;
                            }else assert pixel==0;
                        }
                        c.updateNavigationState(true,true,0,0,55.0163,37.006,24);
                        c.beginLayout();
                        assert !c.stillClear("primary_turn",55,37,f);
                        assert !c.reserveExactIfClear("primary_turn","test",55,37,f);
                    }

                    static void centrePixels(int delta, int span, int reach) {
                        int w=125,split=62;
                        Footprint raw=new Footprint("BOTTOM_CENTER",w,split+span,.5f,1f,
                                new RectF(0,0,w,61.9f),1);
                        Footprint f=raw.shiftCentre(reach,delta);
                        assert f!=null && f.shiftedCentre() && f.sideRise()==0;
                        Footprint again=raw.repeatCentre(f);
                        assert again!=null && again.variant==f.variant && again.anchorX==f.anchorX;
                        assert Math.abs(f.anchorX*f.width-(w*.5f+f.bodyOffset+delta))<.001f;
                        assert Math.abs(f.anchorY*f.height-(61.9f+reach))<.001f;
                        Bitmap input=new Bitmap(w,split+span);
                        input.setDensity(240);
                        for(int y=0;y<split+span;y++) for(int x=0;x<w;x++){
                            if(y<split)input.setRGB(x,y,0xff010100+x*256+y);
                            else if(Math.abs(x-w/2)<=3)input.setRGB(x,y,0xffff0033);
                        }
                        Bitmap out=FactoryTurnRenderer.raiseCorner(input,f);
                        assert out.getWidth()==f.width && out.getHeight()==f.height && out.getDensity()==240;
                        for(int y=0;y<split;y++) for(int x=0;x<w;x++)
                            assert out.getRGB(x+f.bodyOffset,y)==input.getRGB(x,y);
                        for(int y=split;y<f.tailBottom();y++){
                            int center=(int)(f.bodyOffset+w*.5f+(y+.5f-split)*f.shear/f.stretch);
                            assert out.getRGB(center,y)>>>24 != 0;
                            for(int x=0;x<f.width;x++) if(x<f.tailLeft()||x>=f.tailRight())
                                assert out.getRGB(x,y)==0;
                        }
                    }

                    public static void main(String[] args) {
                        for(int d:new int[]{-32,-28,0,28,32}) for(int span:new int[]{29,38})
                            for(int reach:new int[]{32,40}) centrePixels(d,span,reach);
                        for(boolean right:new boolean[]{false,true})
                            for(int pad:new int[]{0,3})for(boolean corridor:new boolean[]{false,true})
                                maskedSide(right,pad,corridor);
                        for(boolean right:new boolean[]{false,true})
                            for(boolean fractional:new boolean[]{false,true})
                                for(int variant=Footprint.FIRST_TIP_MASK;variant<=Footprint.LAST_TIP_MASK;variant++)
                                    maskedTip(right,fractional,variant);
                        int count=0;
                        for(boolean right:new boolean[]{false,true})
                        for(int w:new int[]{102,125,154})
                        for(int reach:new int[]{36,40,54,70})
                        for(int pad:new int[]{0,3})
                        for(int rise:new int[]{-18,-11,11,18}) {
                            int tail=reach+pad, left=right?0:tail, width=w+tail, h=62;
                            int split=right?w:tail, tip=right?width-pad:pad;
                            Footprint f=new Footprint(right?"RIGHT_CENTER":"LEFT_CENTER",width,h,
                              (float)tip/width,.5f,new RectF(left+.2f,.1f,left+w-.3f,h-.2f),reach==70 ? 3 : 2);
                            Footprint n=f.tiltSide(rise);
                            assert n!=null && n.sideRise()==rise && n.split==split;
                            Bitmap input=new Bitmap(width,h);
                            input.setDensity(240);
                            for(int x=0;x<width;x++) for(int y=0;y<h;y++) {
                                if(x>=left && x<left+w)input.setRGB(x,y,0xff010100+x*256+y);
                                else if(Math.abs(y-31)<3)input.setRGB(x,y,0xffff0033);
                            }
                            Bitmap out=FactoryTurnRenderer.tiltSide(input,n);
                            assert out.getDensity()==240 && out.getWidth()==width && out.getHeight()==n.height;
                            assert Math.abs(n.anchorX*width-tip)<.001f;
                            assert Math.abs(n.anchorY*n.height-(31+n.bodyOffset+rise))<.001f;
                            for(int x=left;x<left+w;x++) for(int y=0;y<h;y++)
                                assert out.getRGB(x,y+n.bodyOffset)==input.getRGB(x,y);
                            for(int x=0;x<width;x++) if(x<left || x>=left+w) {
                                int y=Math.round(n.bodyOffset+31+rise*(x-split)/(float)(tip-split));
                                assert out.getRGB(x,y)==0xffff0033;
                            }
                            count++;
                        }
                        assert count==192;
                    }
                }
            """
        }
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            for cls, body in fixtures.items():
                pkg, name = cls.rsplit(".", 1)
                (root/(name+".java")).write_text("package "+pkg+";\n"+body)
            files = [recording.SOURCE/(name+".java") for name in (
                "MapOverlayPlacementCoordinator","FactoryTurnArtwork",
                "FactoryTurnRenderer","TurnBalloonLayout","ReflectMethods")]
            subprocess.run(["java", "com.sun.tools.javac.Main", "-d", root,
                            *files, *root.glob("*.java")], check=True)
            subprocess.run(["java", "-ea", "-Djava.awt.headless=true", "-cp", root,
                            "ru.natro.navigation.SidePixels"],check=True)
