"""Replay native DirectionSignView children on the real map appearance path."""
from pathlib import Path
import subprocess
import tempfile
import unittest

NAV = Path(__file__).resolve().parents[2] / "navigator-mod/src/main/java/ru/natro/navigation"

class DirectionBlockTest(unittest.TestCase):
    def test_multi_part_sign_uses_one_surface(self):
        renderer = (NAV / "FactoryTurnRenderer.java").read_text()
        self.assertLess(renderer.index('style.configureDirectionBlocks(turnView, factory, night)'),
                        renderer.index('style.createImage(texture, anchor, scale)'))
        stubs = {
            "android.graphics.PorterDuff": "public class PorterDuff { public enum Mode { SRC_ATOP } }",
            "android.graphics.drawable.Drawable": """public class Drawable {
                public int alpha = 255;
                public Drawable mutate(){ return this; }
                public void setAlpha(int a){ alpha = a; }
            }""",
            "android.view.View": """public class View {
                public final android.graphics.drawable.Drawable bg = new android.graphics.drawable.Drawable();
                public android.graphics.drawable.Drawable getBackground(){ return bg; }
                public int color = 1;
            }""",
            "android.view.ViewGroup": """public class ViewGroup extends View {
                public View[] views;
                public ViewGroup(View... v){ views = v; }
                public View getChildAt(int i){ return views[i]; }
                public int getChildCount(){ return views.length; }
            }""",
            "android.widget.TextView": """public class TextView extends android.view.View {
                public final String text;
                public TextView(String s){ text = s; }
                public void setTextColor(int c){ color = c; }
            }""",
            "android.widget.ImageView": """public class ImageView extends android.view.View {
                public void setColorFilter(int c, android.graphics.PorterDuff.Mode mode){ color = c; }
            }""",
            "com.yandex.mapkit.styling.automotivenavigation.balloons.DirectionSignView": """
                public class DirectionSignView extends android.view.ViewGroup {
                    public int size;
                    public DirectionSignView(int n,android.view.View... v){ super(v); size = n; }
                    public java.util.List<Integer> getItems(){ return java.util.Collections.nCopies(size, 1); }
                }""",
            "ru.natro.navigation.Replay": """
                import com.yandex.mapkit.styling.automotivenavigation.balloons.DirectionSignView;
                import android.view.*;
                import android.widget.*;
                public class Replay {
                    public static void main(String[] unused) throws Exception {
                        for(int color: new int[]{0xff001122, 0xffffffff, 0x98ffc800}){
                            TextView road=new TextView("М5"), name=new TextView("Новорязанское шоссе");
                            TextView exit=new TextView("2"), distance=new TextView("150 м");
                            ImageView icon=new ImageView(), lane=new ImageView();
                            DirectionSignView sign=new DirectionSignView(4,road,name,exit,icon);
                            ViewGroup body=new ViewGroup(distance,new ViewGroup(sign,lane));
                            for(int attempt=0;attempt<2;attempt++) {
                                UniformDirectionBlocks.apply(body,()->color);
                                for(View v:sign.views) assert v.color==color && v.bg.alpha==0;
                                for(View v:new View[]{distance,lane,body,sign}) assert v.color==1 && v.bg.alpha==255;
                                assert sign.views[0]==road && sign.views[1]==name;
                                assert (road.text+" — "+name.text).equals("М5 — Новорязанское шоссе");
                            }
                            TextView single=new TextView("М5");
                            sign.views=new View[]{single}; sign.size=1;
                            UniformDirectionBlocks.apply(body,()->{throw new AssertionError();});
                            assert single.bg.alpha==255 && single.color==1;
                            sign.size=2;
                            UniformDirectionBlocks.apply(body,()->color);
                            assert single.bg.alpha==0 && single.color==color;
                        }
                    }
                }""",
        }
        with tempfile.TemporaryDirectory() as tmp:
            sources = [NAV / "UniformDirectionBlocks.java"]
            for cls, content in stubs.items():
                package, name = cls.rsplit('.',1)
                path = Path(tmp, name + '.java')
                path.write_text("package " + package + ";\n" + content)
                sources.append(path)
            subprocess.run(["javac", "-encoding","UTF-8","-d", tmp, *sources], check=True)
            subprocess.run(["java","-ea","-cp",tmp,"ru.natro.navigation.Replay"], check=True)
