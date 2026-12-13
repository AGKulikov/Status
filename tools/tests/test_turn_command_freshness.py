"""Replay real native command capture after the source pixels stop being refreshed.

The source owner is initially verified independently of either destination. The fixture
then changes native content without createTexture, exercises both destination flags,
and rejects stale commands, recycled owners/arrows, and route/turn transitions.
"""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

from test_stock_maneuver_commands import SOURCES as COMMAND_SOURCES

ROOT = Path(__file__).resolve().parents[2]
SOURCES = dict(COMMAND_SOURCES)
SOURCES.update({
    'android/graphics/Bitmap.java': '''package android.graphics; public class Bitmap {
      public int version; public int getWidth(){return 132;} public int getHeight(){return 56;}
      public boolean isRecycled(){return false;} public boolean sameAs(Bitmap b){return version==b.version;}}
''',
    'com/yandex/runtime/image/ImageProvider.java': '''package com.yandex.runtime.image; public class ImageProvider {
      public android.graphics.Bitmap image=new android.graphics.Bitmap();public android.graphics.Bitmap getImage(){return image;}}
''',
    'com/yandex/mapkit/ScreenPoint.java': '''package com.yandex.mapkit; public class ScreenPoint {
      public float getX(){return .5f;}public float getY(){return 1f;}}
''',
    'com/yandex/navikit/resources/ResourceId.java': '''package com.yandex.navikit.resources; public class ResourceId {
      private final String id;public ResourceId(String id){this.id=id;}public String getInternalId(){return id;}}
''',
    'com/yandex/navikit/ui/guidance/context/Turn.java': '''package com.yandex.navikit.ui.guidance.context;
      public interface Turn {
       com.yandex.mapkit.ScreenPoint getAnchor();com.yandex.runtime.image.ImageProvider createTexture();
       void setDistance(String d,String u);void setNextRoadName(String road);
       void setManeuverImage(com.yandex.navikit.resources.ResourceId image);void setItems(java.util.List<?> items);
       void setDirectionSignItems(java.util.List<?> items);void setScreenSaverModeEnabled(boolean enabled);
      }
''',
    'com/yandex/navikit/ui/balloons/BalloonFactory.java': '''package com.yandex.navikit.ui.balloons;
      public interface BalloonFactory {
       com.yandex.navikit.ui.guidance.context.Turn createManeuverBalloonView();
       com.yandex.navikit.ui.guidance.context.Turn createLaneAndManeuverBalloonView(boolean next);
      }
''',
    'ru/yandex/yandexnavi/ui/guidance/context/ManeuverBalloonViewImpl.java': '''package ru.yandex.yandexnavi.ui.guidance.context;
      public class ManeuverBalloonViewImpl extends android.view.ViewGroup implements com.yandex.navikit.ui.guidance.context.Turn {
       public String distance=""; public int textures;public android.view.ViewGroup laneView=new android.view.ViewGroup();
       public android.view.ViewGroup getLaneItemsView(){return laneView;}public android.view.View getView(){return this;}
       public com.yandex.mapkit.ScreenPoint getAnchor(){return new com.yandex.mapkit.ScreenPoint();}
       public void setDistance(String d,String u){distance=d;}
       public void setNextRoadName(String road){}public void setManeuverImage(com.yandex.navikit.resources.ResourceId r){}
       public void setItems(java.util.List<?> items){laneView.children.clear();for(Object item:items)laneView.add(new android.view.View());}
       public void setDirectionSignItems(java.util.List<?> items){}public void setScreenSaverModeEnabled(boolean b){}
       public com.yandex.runtime.image.ImageProvider createTexture(){textures++;
        com.yandex.runtime.image.ImageProvider p=new com.yandex.runtime.image.ImageProvider();p.image.version=distance.hashCode();return p;}
      }
''',
    'ru/yandex/yandexnavi/ui/guidance/context/LaneAndManeuverBalloonViewImpl.java': '''package ru.yandex.yandexnavi.ui.guidance.context;
      public class LaneAndManeuverBalloonViewImpl extends ManeuverBalloonViewImpl {}
''',
    'ru/natro/navigation/NavigatorStatePublisher.java': '''package ru.natro.navigation; class NavigatorStatePublisher {
      static class RouteTurnFrame {int routeSegmentIndex; double routeSegmentPosition; String action;}}
''',
    'ru/natro/navigation/CombinedLaneArtwork.java': '''package ru.natro.navigation; class CombinedLaneArtwork {
      static CombinedLaneArtwork capture(Object view,android.graphics.Bitmap bitmap){return null;}}
''',
    'ru/natro/navigation/FreshnessReplay.java': '''package ru.natro.navigation;
      import org.json.*;import android.os.SystemClock;import com.yandex.navikit.ui.balloons.BalloonFactory;
      import com.yandex.navikit.ui.guidance.context.Turn;import com.yandex.navikit.resources.ResourceId;
      import ru.yandex.yandexnavi.ui.guidance.context.*;
      public class FreshnessReplay {
       static class Factory implements BalloonFactory {
        ManeuverBalloonViewImpl single=new ManeuverBalloonViewImpl();
        LaneAndManeuverBalloonViewImpl combined=new LaneAndManeuverBalloonViewImpl();
        public Turn createManeuverBalloonView(){return single;}public Turn createLaneAndManeuverBalloonView(boolean b){return combined;}
       }
       static final String A="maneuver:3:1:200000:RIGHT",B="maneuver:3:2:200000:RIGHT";
       static Object window;static Factory factory;static BalloonFactory wrapped;static Turn turn;
       static StockTurnTextures.Texture proof;static long proofAt;
       static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
       static JSONObject json(String value)throws Exception{return new JSONObject(value);}
       static String distance(String value)throws Exception{return json(value).getJSONObject("main").getString("distance");}
       static void setup(boolean combined)throws Exception{
        SystemClock.now=10000;CommandsReplay.setup();window=new Object();factory=new Factory();
        wrapped=(BalloonFactory)StockTurnTextures.replayLegacyFactory(window,factory);
        turn=combined?wrapped.createLaneAndManeuverBalloonView(false):wrapped.createManeuverBalloonView();
        turn.setManeuverImage(new ResourceId("context_ra_turn_right"));turn.setNextRoadName("Original road");
        if(combined)turn.setItems(java.util.Arrays.asList(new CommandsReplay.Lane(),new CommandsReplay.Lane()));
        turn.setDistance("200","м");turn.createTexture();proof=StockTurnTextures.forWindow(window).get(0);proofAt=SystemClock.now;
       }
       static PrimaryTurnSample observed(StockTurnTextures.Texture texture,long at,long epoch,String identity){
        if(texture==null)return null;String[] fields=identity.split(":");
        NavigatorStatePublisher.RouteTurnFrame turn=new NavigatorStatePublisher.RouteTurnFrame();
        turn.routeSegmentIndex=Integer.parseInt(fields[2]);turn.routeSegmentPosition=Double.parseDouble(fields[3])/1000000d;turn.action=fields[4];
        return new PrimaryTurnSample(turn,texture,at,epoch);
       }
       static String source(StockTurnTextures.Texture candidate,long observedAt)throws Exception{
        return StockTurnTextures.currentCard(window,3,true,A,observed(candidate,observedAt,3,A),SystemClock.now);
       }
       static void liveCommandsDoNotWaitForPixelsOrDestination()throws Exception{
        setup(false);String fixed=CommandsReplay.external(A).toString();check(distance(source(proof,proofAt)).equals("200"),"initial owner proof");
        CommandsReplay.owner.isViewContentVisible=false;CommandsReplay.owner.visibility=8;
        SystemClock.now+=2000;
        final int[] notifications={0};StockManeuverCommands.listen(()->notifications[0]++);
        turn.setDistance("150","м");turn.setNextRoadName("Original road");turn.setScreenSaverModeEnabled(true);
        String live=source(null,-1);JSONObject card=json(live);
        check(distance(live).equals("150") && card.getJSONObject("main").getString("nextRoad").equals("Original road"),"live native fields after proof expiration");
        check(card.getBoolean("screenSaver") && card.getLong("sourceAgeMs")==0,"current content age");
        check(factory.single.textures==1 && distance(proof.card).equals("200"),"no texture required; old pixels immutable");
        check(notifications[0]==3,"native setters schedule snapshots");
        fixed=CommandsReplay.external(A).toString();check(!json(fixed).getBoolean("visible"),"hidden old command expired");
        check(distance(StockManeuverCommands.freshest(fixed,live)).equals("150"),"live source wins stale fixed card");
        String root=new JSONObject().put("maneuverIdentity",A).put("maneuverCardJson",live).toString();
        for(boolean hud:new boolean[]{false,true})for(boolean cluster:new boolean[]{false,true}){
         JSONObject routed=json(json(ManeuverDestinationVisibility.apply(root,hud?A:"",cluster?A:"")).getString("maneuverCardJson"));
         check(routed.getBoolean("hudVisible") && routed.getBoolean("clusterVisible"),"fixed card survives either destination readiness");
         check(routed.getJSONObject("main").getString("distance").equals("150"),"destination never chooses source data");
        }
        turn.createTexture();String next=source(proof,proofAt);
        check(distance(next).equals("150"),"delayed old proof cannot roll back command");
       }
       static void allCurrentLaneContentUpdatesTogether()throws Exception{
        setup(true);check(!source(proof,proofAt).isEmpty(),"combined binding");SystemClock.now+=2000;
        turn.setItems(java.util.Arrays.asList(new CommandsReplay.Lane(),new CommandsReplay.Lane(),new CommandsReplay.Lane()));
        turn.setNextRoadName("Second road");turn.setDistance("90","м");
        check(source(null,-1).isEmpty(),"structural lane replacement cannot inherit old association");
        turn.createTexture();
        JSONObject main=json(source(StockTurnTextures.forWindow(window).get(0),SystemClock.now)).getJSONObject("main");
        check(main.getJSONArray("lanes").length()==3 && main.getString("distance").equals("90")
          && main.getString("nextRoad").equals("Second road"),"complete current-generation lanes and text after exact association");
        turn.setItems(java.util.Collections.singletonList(new Object()));check(source(null,-1).isEmpty(),"incomplete lane command unavailable");
        turn.setItems(java.util.Collections.singletonList(new CommandsReplay.Lane()));
        check(source(null,-1).isEmpty(),"valid structural replacement still requires a new association");
        turn.createTexture();
        check(json(source(StockTurnTextures.forWindow(window).get(0),SystemClock.now)).getJSONObject("main").getJSONArray("lanes").length()==1,"valid subsequent native generation recovers");
       }
       static void identityEpochOwnerAndArrowCannotReuseProof()throws Exception{
        setup(false);check(!source(proof,proofAt).isEmpty(),"bound");
        check(StockTurnTextures.currentCard(new Object(),3,true,A,observed(proof,proofAt,3,A),SystemClock.now).isEmpty(),"other window");
        check(StockTurnTextures.currentCard(window,3,true,B,null,SystemClock.now).isEmpty(),"nearby same-action turn cannot inherit");
        check(source(null,-1).isEmpty(),"changed identity clears binding, not temporarily hides it");
        source(proof,proofAt);
        check(StockTurnTextures.currentCard(window,4,true,A,null,SystemClock.now).isEmpty(),"route epoch clears");
        source(proof,proofAt);check(StockTurnTextures.currentCard(window,3,false,A,null,SystemClock.now).isEmpty(),"route inactive clears");
        check(source(null,-1).isEmpty(),"route restart needs a new association");source(proof,proofAt);
        Turn recycled=wrapped.createManeuverBalloonView();recycled.setDistance("80","м");
        check(source(null,-1).isEmpty() && source(proof,proofAt).isEmpty(),"new proxy owner cannot inherit old binding/proof");
        setup(false);source(proof,proofAt);turn.setManeuverImage(new ResourceId("context_ra_turn_left"));turn.setDistance("70","м");
        check(source(null,-1).isEmpty(),"changed arrow needs proof before route progress catches up");turn.createTexture();
        check(distance(source(StockTurnTextures.forWindow(window).get(0),SystemClock.now)).equals("70"),"exact replacement proof restores source");
        StockTurnTextures.clearWindow(window);check(source(null,-1).isEmpty() && source(proof,proofAt).isEmpty(),"detach clears sources");
       }
       static void contentAgeDoesNotBecomeSnapshotAge()throws Exception{
        setup(false);source(proof,proofAt);SystemClock.now+=2000;
        turn.setNextRoadName("Changed road only");check(source(null,-1).isEmpty(),"road command cannot refresh stale meters");
        CommandsReplay.external(A);CommandsReplay.owner.isViewContentVisible=false;
        StockManeuverCommands.onChanged(CommandsReplay.owner);StockManeuverCommands.onLanes(CommandsReplay.owner,java.util.Collections.emptyList());
        check(CommandsReplay.external(A).getString("hiddenReason").equals("COMMAND_STALE"),"visibility/lane event is not a maneuver heartbeat");
        setup(false);source(proof,proofAt);SystemClock.now+=2000;
        String stationary=source(proof,SystemClock.now);
        check(distance(stationary).equals("200") && json(stationary).getLong("sourceAgeMs")==2000,"fresh actual pixels may prove unchanged stationary data without relabeling its age");
        SystemClock.now+=2000;check(source(null,-1).isEmpty(),"all source evidence expires");
        turn.setDistance("", "м");check(source(null,-1).isEmpty(),"empty native distance unavailable");
       }
       static void newerCompleteFixedCommandCanWin()throws Exception{
        setup(false);String live=source(proof,proofAt);CommandsReplay.external(A);CommandsReplay.owner.isViewContentVisible=false;
        SystemClock.now+=100;StockManeuverCommands.onManeuver(CommandsReplay.owner,new CommandsReplay.Description(),"180","м",null);
        String fixed=CommandsReplay.external(A).toString();check(distance(StockManeuverCommands.freshest(fixed,live)).equals("180"),"newer complete fixed command");
        SystemClock.now+=100;turn.setDistance("170","м");
        check(distance(StockManeuverCommands.freshest(fixed,source(proof,proofAt))).equals("170"),"newer complete map command");
       }
       static void lateOtherSourceProofCannotRollBackCommands()throws Exception{
        setup(false);source(proof,proofAt);
        Turn combined=wrapped.createLaneAndManeuverBalloonView(false);
        combined.setManeuverImage(new ResourceId("context_ra_turn_right"));combined.setNextRoadName("Older combined road");
        combined.setItems(java.util.Arrays.asList(new CommandsReplay.Lane(),new CommandsReplay.Lane()));
        combined.setDistance("200","м");combined.createTexture();
        StockTurnTextures.Texture older=StockTurnTextures.forWindow(window).get(1);
        // Native callbacks can share elapsedRealtime's millisecond; command order breaks ties.
        turn.setDistance("150","м");
        combined.setScreenSaverModeEnabled(true); // Other fields must not make its old metres newer.
        check(distance(source(null,-1)).equals("150"),"current live standalone source");
        String selected=source(older,SystemClock.now);
        check(distance(selected).equals("150"),"late pixel proof from older combined source cannot roll back newer native command");
        check(json(selected).getJSONObject("main").getString("nextRoad").equals("Original road"),"single complete source, no field mixing");
        SystemClock.now+=1000;turn.setDistance("140","м");
        check(distance(source(older,SystemClock.now)).equals("140"),"later timestamp of old pixels is not content freshness");
        SystemClock.now+=2000;combined.setDistance("90","м");combined.setNextRoadName("Older combined road");
        selected=source(null,-1);
        check(distance(selected).equals("90") && json(selected).getJSONObject("main").getJSONArray("lanes").length()==2,
          "already bound combined owner can take over on fresh command without new pixels");
        PrimaryTurnSample late=observed(older,SystemClock.now,3,A);
        check(StockTurnTextures.currentCard(window,3,true,B,late,SystemClock.now).isEmpty(),"late old identity proof cannot bind to next turn");
        check(StockTurnTextures.currentCard(window,4,true,A,late,SystemClock.now).isEmpty(),"late old epoch proof cannot bind to new route");
        check(source(null,-1).isEmpty(),"identity transition discarded all old source bindings");
        // A missing current binding also rejects evidence that was already expired at arrival.
        check(source(older,proofAt).isEmpty(),"expired initial source proof cannot associate a view");
       }
       static void semanticStructureChangesRequireCurrentProof()throws Exception{
        setup(false);source(proof,proofAt);SystemClock.now+=100;
        turn.setManeuverImage(new ResourceId("context_ra_turn_right"));turn.setNextRoadName("Original road");turn.setDistance("180","м");
        check(distance(source(null,-1)).equals("180"),"redundant structural callbacks preserve live source association");
        turn.setNextRoadName("Next turn road");turn.setDistance("1800","м");
        check(source(proof,proofAt).isEmpty(),"same arrow with changed road cannot reuse previous structural proof");
        turn.createTexture();StockTurnTextures.Texture next=StockTurnTextures.forWindow(window).get(0);
        check(next.associationRevision!=proof.associationRevision,"changed decoded structure advances native generation");
        check(StockTurnTextures.recentForWindow(window,SystemClock.now).isEmpty(),"old structural generation never enters acquisition history");
        check(distance(source(next,SystemClock.now)).equals("1800"),"new exact source proof restores changed structural content");
        check(distance(source(proof,SystemClock.now)).equals("1800"),"late old-generation proof cannot replace current binding even with the same timestamp");
       }
       static void restoredStructureNeedsNewPixelAssociation()throws Exception{
        setup(false);source(proof,proofAt);SystemClock.now+=100;
        turn.setNextRoadName("");
        check(source(proof,proofAt).isEmpty(),"intermediate structure immediately revokes old proof");
        check(StockTurnTextures.forWindow(window).isEmpty(),"other structure cannot borrow old pixels");
        turn.setNextRoadName("Original road");turn.setDistance("180","м");
        check(source(null,-1).isEmpty()&&source(proof,SystemClock.now).isEmpty(),"restoring old content never revives old proof");
        java.util.List<StockTurnTextures.Texture> candidates=StockTurnTextures.forWindow(window);
        check(candidates.size()==1,"restored structure has bounded raw acquisition candidate without another createTexture");
        StockTurnTextures.Texture renewed=candidates.get(0);
        check(renewed.bitmap==proof.bitmap&&renewed.source==proof.source&&renewed.associationRevision!=proof.associationRevision,
          "original pixels and owner acquire only the new structural generation");
        check(distance(source(renewed,SystemClock.now)).equals("180"),"new independently observed pixels admit latest native distance");
        turn.setNextRoadName("Other visible turn");turn.setDistance("1800","м");
        check(source(renewed,SystemClock.now).isEmpty(),"interleaved other turn cannot use retained proof for nearer turn");
        check(StockTurnTextures.forWindow(window).isEmpty(),"nearer-turn texture never tagged as other-turn structure");
        turn.setNextRoadName("Original road");turn.setDistance("170","м");
        check(source(null,-1).isEmpty(),"return from pooled other turn again requires new pixel association");
        StockTurnTextures.Texture latest=StockTurnTextures.forWindow(window).get(0);
        check(distance(source(latest,SystemClock.now)).equals("170"),"fresh exact current-turn proof restores pooled owner");
       }
       static void rawReacquisitionExpiryAndOwnerGuards()throws Exception{
        setup(false);source(proof,proofAt);SystemClock.now+=100;
        turn.setNextRoadName("");turn.setNextRoadName("Original road");
        check(StockTurnTextures.forWindow(window).size()==1,"raw retained before expiry");
        SystemClock.now+=800;turn.setNextRoadName("");turn.setNextRoadName("Original road");
        check(StockTurnTextures.forWindow(window).size()==1,"repeat change within original retention");
        SystemClock.now+=101;check(StockTurnTextures.forWindow(window).isEmpty(),"changes never renew raw bitmap retention");
        setup(false);source(proof,proofAt);turn.setNextRoadName("");turn.setNextRoadName("Original road");
        wrapped.createManeuverBalloonView();check(StockTurnTextures.forWindow(window).isEmpty(),"rewrapped view clears raw candidates");
        setup(false);source(proof,proofAt);turn.setNextRoadName("");turn.setNextRoadName("Original road");
        StockTurnTextures.currentCard(window,4,true,A,null,SystemClock.now);
        check(StockTurnTextures.forWindow(window).isEmpty(),"route epoch removes retained acquisition from old bound owner");
        setup(false);source(proof,proofAt);turn.setNextRoadName("");turn.setNextRoadName("Original road");
        StockTurnTextures.currentCard(window,3,true,B,null,SystemClock.now);
        check(StockTurnTextures.forWindow(window).isEmpty(),"maneuver identity removes retained acquisition from old owner");
        setup(false);source(proof,proofAt);turn.setManeuverImage(new ResourceId("INVALID!"));
        check(source(null,-1).isEmpty()&&StockTurnTextures.forWindow(window).isEmpty(),"malformed decoded content has no usable candidate");
        turn.setManeuverImage(new ResourceId("context_ra_turn_right"));
        check(source(proof,SystemClock.now).isEmpty(),"invalid to valid cannot restore old proof");
        check(StockTurnTextures.forWindow(window).size()==1,"valid exact structure can only reacquire from fresh pixels");
        StockTurnTextures.clearWindow(window);check(StockTurnTextures.forWindow(window).isEmpty(),"detach clears retained acquisition");
       }
       static void boundOwnerSurvivesUnrelatedCapacityPressure()throws Exception{
        setup(false);source(proof,proofAt);
        java.util.ArrayList<Object> keep=new java.util.ArrayList<>();
        Turn retired=null;Object retiredSource=null;
        for(int i=0;i<12;i++){
         Factory f=new Factory();BalloonFactory w=(BalloonFactory)StockTurnTextures.replayLegacyFactory(window,f);
         Turn other=w.createManeuverBalloonView();keep.add(f);keep.add(w);keep.add(other);
         other.setManeuverImage(new ResourceId("context_ra_turn_left"));other.setNextRoadName("Later road "+i);other.setDistance("900","м");other.createTexture();
         if(i==0){retired=other;for(StockTurnTextures.Texture t:StockTurnTextures.forWindow(window))if(t.source!=proof.source)retiredSource=t.source;}
         String live=source(null,-1);check(!live.isEmpty()&&distance(live).equals("200"),"unrelated factory source cannot evict live bound owner "+i);
         check(StockTurnTextures.forWindow(window).size()<=8,"native candidate count stays bounded");
        }
        retired.setDistance("800","м");retired.createTexture();
        for(StockTurnTextures.Texture t:StockTurnTextures.forWindow(window))check(t.source!=retiredSource,"evicted owner's late texture cannot become orphan source candidate");
        check(distance(source(null,-1)).equals("200"),"late retired source cannot steal primary binding");
       }
       static void selectedOwnerSurvivesAllBoundCapacity()throws Exception{
        setup(false);source(proof,proofAt);java.util.ArrayList<Object> keep=new java.util.ArrayList<>();
        for(int i=0;i<7;i++){
         Factory f=new Factory();BalloonFactory w=(BalloonFactory)StockTurnTextures.replayLegacyFactory(window,f);Turn other=w.createManeuverBalloonView();
         keep.add(f);keep.add(w);keep.add(other);other.setManeuverImage(new ResourceId("context_ra_turn_right"));other.setNextRoadName("Alternative source "+i);other.setDistance("900","м");other.createTexture();
         StockTurnTextures.Texture candidate=null;for(StockTurnTextures.Texture t:StockTurnTextures.forWindow(window))candidate=t;
         check(!source(candidate,SystemClock.now).isEmpty(),"bind overlapping source "+i);
        }
        turn.setDistance("150","м");check(distance(source(null,-1)).equals("150"),"oldest registered owner selected by latest actual command");
        Factory ninthFactory=new Factory();BalloonFactory ninthWrapped=(BalloonFactory)StockTurnTextures.replayLegacyFactory(window,ninthFactory);
        Turn ninth=ninthWrapped.createManeuverBalloonView();
        check(distance(source(null,-1)).equals("150"),"all-bound pool never evicts currently selected source");
        check(StockTurnTextures.forWindow(window).size()==7,"only nonselected capture retired before ninth texture");
        StockTurnTextures.currentCard(window,3,true,B,null,SystemClock.now);
        ninth.setManeuverImage(new ResourceId("context_ra_turn_left"));ninth.setNextRoadName("New current turn");ninth.setDistance("80","м");ninth.createTexture();
        StockTurnTextures.Texture candidate=null;for(StockTurnTextures.Texture t:StockTurnTextures.forWindow(window))candidate=t;
        check(StockTurnTextures.currentCard(window,3,true,B,null,SystemClock.now).isEmpty(),"new turn cannot inherit any old binding");
        String replacement=StockTurnTextures.currentCard(window,3,true,B,observed(candidate,SystemClock.now,3,B),SystemClock.now);
        check(!replacement.isEmpty()&&distance(replacement).equals("80"),"ninth source admitted and can replace primary after exact new-turn proof");
       }
       static void rejectionDiagnosticsAreBoundedAndSpecific()throws Exception{
        setup(false);source(null,-1);
        String waiting=StockTurnTextures.diagnostic(SystemClock.now);
        check(waiting.contains("reason=AWAITING_FIRST_PROOF") && waiting.contains("bindings=0"),"missing initial association is explicit");
        check(StockTurnTextures.diagnostic(SystemClock.now).isEmpty(),"diagnostic bounded to two seconds");
        source(proof,proofAt);SystemClock.now+=2000;source(null,-1);
        String stale=StockTurnTextures.diagnostic(SystemClock.now);
        check(stale.contains("stale_command=true") && stale.contains("bindings=1"),"stale live commands distinct from absent binding");
        SystemClock.now+=2000;turn.setManeuverImage(new ResourceId("context_ra_turn_left"));turn.setDistance("70","м");source(null,-1);
        check(StockTurnTextures.diagnostic(SystemClock.now).contains("structural_reset=true"),"resource setter starts a new generation requiring proof");
        SystemClock.now+=2000;turn.setDistance("","м");source(null,-1);
        check(StockTurnTextures.diagnostic(SystemClock.now).contains("invalid_payload=true"),"incomplete native payload explicit");
       }
       public static void main(String[] args)throws Exception{FreshnessReplay.class.getDeclaredMethod(args[0]).invoke(null);}
      }
''',
})


class TurnCommandFreshnessTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        jar = os.environ.get('JSON_JAR', '')
        if not Path(jar).is_file():
            raise unittest.SkipTest('Set JSON_JAR to the org.json dependency')
        cls.temp = tempfile.TemporaryDirectory()
        cls.root = Path(cls.temp.name)
        paths = []
        for name, body in SOURCES.items():
            path = cls.root / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(body)
            paths.append(str(path))
        compiler = [shutil.which('javac')] if shutil.which('javac') else ['java', 'com.sun.tools.javac.Main']
        sources = ROOT / 'navigator-mod/src/main/java/ru/natro/navigation'
        subprocess.run(compiler + ['-cp', jar, '-d', str(cls.root), *paths,
                       *[str(sources / name) for name in ('TurnCommandDistance.java', 'StockTurnTextures.java', 'CommandResources.java','StockManeuverCommands.java',
                                                         'ManeuverDestinationVisibility.java', 'PrimaryTurnSample.java')]], check=True)
        cls.classpath = str(cls.root) + os.pathsep + jar

    @classmethod
    def tearDownClass(cls):
        cls.temp.cleanup()

    def replay(self, name):
        subprocess.run(['java', '-cp', self.classpath, 'ru.natro.navigation.FreshnessReplay', name], check=True)

    def test_semantic_structure_generation(self):
        self.replay('semanticStructureChangesRequireCurrentProof')

    def test_restored_structure_requires_new_proof(self):
        self.replay('restoredStructureNeedsNewPixelAssociation')

    def test_raw_reacquisition_lifetime_and_guards(self):
        self.replay('rawReacquisitionExpiryAndOwnerGuards')

    def test_bound_source_capacity(self):
        self.replay('boundOwnerSurvivesUnrelatedCapacityPressure')

    def test_selected_source_all_bound_capacity(self):
        self.replay('selectedOwnerSurvivesAllBoundCapacity')

    def test_rejection_diagnostics(self):
        self.replay('rejectionDiagnosticsAreBoundedAndSpecific')

    def test_live_commands_without_pixels_or_viewport(self):
        self.replay('liveCommandsDoNotWaitForPixelsOrDestination')

    def test_entire_lane_card_updates(self):
        self.replay('allCurrentLaneContentUpdatesTogether')

    def test_identity_epoch_owner_arrow_guards(self):
        self.replay('identityEpochOwnerAndArrowCannotReuseProof')

    def test_source_age_and_failures(self):
        self.replay('contentAgeDoesNotBecomeSnapshotAge')

    def test_latest_complete_native_source(self):
        self.replay('newerCompleteFixedCommandCanWin')

    def test_other_source_proof_never_rolls_back_commands(self):
        self.replay('lateOtherSourceProofCannotRollBackCommands')


if __name__ == '__main__':
    unittest.main()
