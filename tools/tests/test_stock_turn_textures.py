"""The observer is scoped to the real factory invocation and preserves native callback results."""
from pathlib import Path
import os
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "navigator-mod/src/main/java/ru/natro/navigation/StockTurnTextures.java"


class StockTurnTexturesTest(unittest.TestCase):
    def test_original_factory_callbacks_surfaces_and_lifetime(self):
        sources = {
            "android.os.SystemClock": "public class SystemClock {public static long now=10000;public static long elapsedRealtime(){return now;}}",
            "android.graphics.Bitmap": """public class Bitmap {
                public int version,width=132,height=56; public boolean sameAs(Bitmap b){return b!=null && version==b.version;}
                public int getWidth() {return width;} public int getHeight() {return height;}
                public boolean isRecycled() {return false;}
            }""",
            "com.yandex.runtime.image.ImageProvider": """public class ImageProvider {
                public android.graphics.Bitmap bitmap = new android.graphics.Bitmap();
                public android.graphics.Bitmap getImage() {return bitmap;}
            }""",
            "com.yandex.mapkit.ScreenPoint": """public class ScreenPoint {
                public float getX() {return .125f;} public float getY() {return .95f;}
            }""",
            "com.yandex.navikit.ui.guidance.context.Turn": """public interface Turn {
                com.yandex.mapkit.ScreenPoint getAnchor();
                com.yandex.runtime.image.ImageProvider createTexture();
                void setDistance(String text, String unit);
            }""",
            "com.yandex.navikit.ui.balloons.BalloonFactory": """
                import com.yandex.navikit.ui.guidance.context.Turn;
                public interface BalloonFactory {
                    Turn createManeuverBalloonView(); Turn createLaneAndManeuverBalloonView(boolean next);
                    Object createLaneBalloonView();
                }
            """,
            "org.json.JSONObject": """
                public class JSONObject {
                    public JSONObject(String value) {}
                    public JSONObject getJSONObject(String key){return this;}
                    public String optString(String key,String fallback){return fallback;}
                }""",
            "ru.natro.navigation.NavigatorStatePublisher": """
                class NavigatorStatePublisher {static class RouteTurnFrame {}}
            """,
            "ru.natro.navigation.PrimaryTurnSample": """
                class PrimaryTurnSample {static final long FRESH_MS=1500;
                 PrimaryTurnSample(NavigatorStatePublisher.RouteTurnFrame turn,StockTurnTextures.Texture texture,long at,long epoch){}
                 static class Turn {String action="RIGHT";} Turn turn=new Turn();
                 long routeEpoch,sampledAt; StockTurnTextures.Texture texture;
                 java.util.List<StockTurnTextures.Texture> proofGroup=java.util.Collections.emptyList(),captureSources=java.util.Collections.emptyList();
                 boolean ownerUnbound(){return false;}String maneuverIdentity(){return "";}}
            """,
            "ru.natro.navigation.StockManeuverCommands": """
                final class StockManeuverCommands {
                  static final long COMMAND_FRESH_MS=1500;static void changed(){}
                  static String mapCard(String p,long r,long e,String i,long u,long n,long c,long... signs){return p;}
                  static String freshest(String a,String b){return b;}
                  static boolean sameManeuverImage(String a,String b){return true;}
                  static class MapCard {
                    String text="";boolean observe(String name,Object[] args,Object view){
                      if(name.equals("setDistance"))text=args[0]+" "+args[1];return true;}
                    long revision(){return 1;}long distanceUpdatedAtMs(){return 1;}long distanceRevision(){return 1;}long signsRevision(){return 1;}
                    long distanceCallbacks(){return 0;}int requiredFieldMask(boolean combined){return 0;}
                    long associationRevision(boolean combined){return 0;}long nonRoadAssociationRevision(){return 0;}long contentRevision(){return 1;}
                    boolean invalidateNativeCommand(String name){return false;}
                    String associationKey(){return "structure";}int takeStructuralFields(){return 0;}
                    static class Frozen {String payload,associationKey="structure";int payloadFailureMask;long nonRoadAssociationRevision,associationRevision,commandUpdatedAtMs=1,commandRevision=1,contentRevision=1;Frozen(String p){payload=p;}}
                    Frozen snapshot(Object view,boolean combined){return new Frozen(freeze(view,combined));}
                    String directPayload(boolean combined){return "";}
                    String freeze(Object view,boolean combined){return text;}
                }}""",
            "ru.yandex.yandexnavi.ui.guidance.context.ManeuverBalloonViewImpl": """
                public class ManeuverBalloonViewImpl implements com.yandex.navikit.ui.guidance.context.Turn {
                    public int calls,failAt=4,width=132,height=56;
                    public String distance;
                    public boolean broken;
                    public com.yandex.runtime.image.ImageProvider image;
                    public final RuntimeException failure = new IllegalStateException("stock callback failed");
                    public void setDistance(String text, String unit) {distance=text+unit;}
                    public com.yandex.mapkit.ScreenPoint getAnchor() {
                        if (broken) throw new AssertionError("unreadable");
                        return new com.yandex.mapkit.ScreenPoint();
                    }
                    public com.yandex.runtime.image.ImageProvider createTexture() {
                        if (calls++==failAt) throw failure;
                        image = new com.yandex.runtime.image.ImageProvider();
                        image.bitmap.version=distance==null?0:distance.hashCode();
                        image.bitmap.width=width;image.bitmap.height=height;return image;
                    }
                }
            """,
            "ru.yandex.yandexnavi.ui.guidance.context.LaneAndManeuverBalloonViewImpl":
                "public class LaneAndManeuverBalloonViewImpl extends ManeuverBalloonViewImpl {}",
            "ru.natro.navigation.CombinedLaneArtwork": "class CombinedLaneArtwork {static CombinedLaneArtwork capture(Object v,android.graphics.Bitmap b){return new CombinedLaneArtwork();}}",
            "ru.natro.navigation.TurnSourceTest": """
                import com.yandex.navikit.ui.balloons.BalloonFactory;
                import com.yandex.navikit.ui.guidance.context.Turn;
                import com.yandex.runtime.image.ImageProvider;
                import ru.yandex.yandexnavi.ui.guidance.context.*;
                public final class TurnSourceTest {
                    static class Factory implements BalloonFactory {
                        final ManeuverBalloonViewImpl single=new ManeuverBalloonViewImpl();
                        final LaneAndManeuverBalloonViewImpl both=new LaneAndManeuverBalloonViewImpl();
                        final Object ordinary=new Object();
                        public Turn createManeuverBalloonView(){return single;}
                        public Turn createLaneAndManeuverBalloonView(boolean b){return both;}
                        public Object createLaneBalloonView(){return ordinary;}
                    }
                    static void check(boolean test, String name){if(!test) throw new AssertionError(name);}
                    public static void main(String[] args){
                        Object primary=new Object(), other=new Object();
                        Factory stock=new Factory();
                        check(StockTurnTextures.replayLegacyFactory(null,stock)==stock,"missing window");
                        check(StockTurnTextures.replayLegacyFactory(primary,other)==other,"unknown factory");
                        BalloonFactory wrapped=(BalloonFactory)StockTurnTextures.replayLegacyFactory(primary,stock);
                        check(wrapped!=stock && wrapped.createLaneBalloonView()==stock.ordinary,"plain lane passes through");
                        Turn joint=wrapped.createLaneAndManeuverBalloonView(true);
                        joint.setDistance("500","м");
                        check("500м".equals(stock.both.distance),"original setter");
                        check(StockTurnTextures.forWindow(primary).isEmpty(),"no pixels on factory/view creation");
                        ImageProvider image=joint.createTexture();
                        StockTurnTextures.Texture first=StockTurnTextures.forWindow(primary).get(0);
                        check(stock.both.calls==1 && first.combined && first.card.equals("500 м") && first.provider==image &&
                              image==stock.both.image && first.bitmap==image.getImage() &&
                              first.anchorX==.125f && first.anchorY==.95f,"genuine stock pixels and anchor");
                        check(StockTurnTextures.forWindow(other).isEmpty(),"distinct map windows");
                        joint.createTexture();
                        check(StockTurnTextures.forWindow(primary).get(0)==first,"same pixels keep observation identity");
                        joint.setDistance("400","м");joint.createTexture();
                        StockTurnTextures.Texture changed=StockTurnTextures.forWindow(primary).get(0);
                        check(changed!=first && changed.source==first.source && changed.card.equals("400 м") && first.card.equals("500 м"),"distance revision preserves native source identity");
                        check(StockTurnTextures.recentForWindow(primary,10000).size()==1
                            && StockTurnTextures.recentForWindow(primary,10000).get(0)==first,
                            "first unobserved revision retained solely as candidate");
                        check(StockTurnTextures.forWindow(primary).size()==1,"source snapshot remains current only");
                        check(StockTurnTextures.recentForWindow(other,10000).isEmpty(),"history window isolation");
                        check(StockTurnTextures.recentForWindow(primary,10901).isEmpty(),"history expires independently of proof");
                        stock.both.broken=true;
                        check(joint.createTexture()==stock.both.image &&
                              StockTurnTextures.forWindow(primary).isEmpty()
                              && StockTurnTextures.recentForWindow(primary,10000).isEmpty(),"failed sample clears all preceding candidates and preserves original result");
                        try {joint.createTexture(); throw new AssertionError("original exception lost");}
                        catch(RuntimeException expected){check(expected==stock.both.failure,"original exception identity");}
                        Turn single=wrapped.createManeuverBalloonView();
                        single.createTexture();
                        StockTurnTextures.Texture second=StockTurnTextures.forWindow(primary).get(0);
                        check(!second.combined && second.revision>first.revision && second.artwork!=null && second.source!=first.source,"ordinary maneuver uses same styling with separate source identity");
                        single.setDistance("90","м");single.createTexture();
                        check(StockTurnTextures.recentForWindow(primary,10000).size()==1,"replacement remembers preceding source pixels");
                        Turn rewrapped=wrapped.createManeuverBalloonView();
                        check(StockTurnTextures.forWindow(primary).isEmpty()
                            && StockTurnTextures.recentForWindow(primary,10000).isEmpty(),"rewrapped owner relinquishes current and preceding captures");
                        rewrapped.createTexture();
                        StockTurnTextures.clearWindow(other);
                        check(StockTurnTextures.forWindow(primary).size()==1,"clear only requested window");
                        stock.single.failAt=-1;
                        for(int i=0;i<6;i++){rewrapped.setDistance(""+(80-i),"м");rewrapped.createTexture();}
                        check(StockTurnTextures.recentForWindow(primary,10000).size()==2,"at most two unobserved prior revisions per source");
                        StockTurnTextures.clearWindow(primary);
                        check(StockTurnTextures.forWindow(primary).isEmpty()
                            && StockTurnTextures.recentForWindow(primary,10000).isEmpty(),"route/view detach clears history");
                        java.util.ArrayList<Turn> retained=new java.util.ArrayList<>();
                        for(int i=0;i<4;i++){
                            Factory large=new Factory();large.single.width=512;large.single.height=512;
                            BalloonFactory largeWrapped=(BalloonFactory)StockTurnTextures.replayLegacyFactory(primary,large);
                            Turn largeTurn=largeWrapped.createManeuverBalloonView();retained.add(largeTurn);
                            largeTurn.setDistance("200","м");largeTurn.createTexture();
                            largeTurn.setDistance("190","м");largeTurn.createTexture();
                        }
                        long historyPixels=0;
                        for(StockTurnTextures.Texture t:StockTurnTextures.recentForWindow(primary,10000))
                            historyPixels+=(long)t.bitmap.getWidth()*t.bitmap.getHeight();
                        check(historyPixels==512*1024 && StockTurnTextures.forWindow(primary).size()==4,
                            "global preceding-pixel cap leaves all current source candidates intact");
                        check(StockTurnTextures.recentForWindow(primary,9999).isEmpty(),"clock regression cannot retain history");
                    }
                }""",
        }
        with tempfile.TemporaryDirectory() as tmp:
            tmp = Path(tmp)
            files = []
            for name, body in sources.items():
                pkg, unit = name.rsplit(".", 1)
                path = tmp.joinpath(*pkg.split("."), unit + ".java")
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text("package " + pkg + ";\n" + body)
                files.append(str(path))
            subprocess.run(["javac", "-encoding", "UTF-8", "-d", str(tmp), str(SOURCE),
                            str(SOURCE.with_name("TurnCommandDistance.java")), *files], check=True)
            subprocess.run(["java", "-cp", os.fspath(tmp), "ru.natro.navigation.TurnSourceTest"], check=True)


if __name__ == "__main__":
    unittest.main()
