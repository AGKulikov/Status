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
                    Object createImage(Object t,Object a,float scale){return null;}
                }
            """,
            "ru.natro.navigation.SidePixels": """
                import android.graphics.*;
                import ru.natro.navigation.MapOverlayPlacementCoordinator.Footprint;
                public class SidePixels {
                    public static void main(String[] args) {
                        int count=0;
                        for(boolean right:new boolean[]{false,true})
                        for(int w:new int[]{102,125,154})
                        for(int reach:new int[]{36,40,54})
                        for(int pad:new int[]{0,3})
                        for(int rise:new int[]{-18,-11,11,18}) {
                            int tail=reach+pad, left=right?0:tail, width=w+tail, h=62;
                            int split=right?w:tail, tip=right?width-pad:pad;
                            Footprint f=new Footprint(right?"RIGHT_CENTER":"LEFT_CENTER",width,h,
                              (float)tip/width,.5f,new RectF(left+.2f,.1f,left+w-.3f,h-.2f),2);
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
                        assert count==144;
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
