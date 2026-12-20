#!/usr/bin/env python3
"""Run the production observer against synthetic native values and an Android ownership tree.

Needs JSON_JAR (org.json 20240303). The fixture verifies command/owner lifecycles, not Android drawing.
"""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[2]
SOURCES = {
 'android/os/SystemClock.java': '''package android.os; public class SystemClock {
 public static long now=10000; public static long elapsedRealtime(){return now;}}
''',
 'android/os/Looper.java': '''package android.os; public class Looper {
 static Looper main=new Looper();public static Looper myLooper(){return main;}public static Looper getMainLooper(){return main;}}
''',
 'android/content/res/Resources.java': '''package android.content.res; import java.util.*; public class Resources {
 static Map<String,Integer> ids=new HashMap<>(); public int getIdentifier(String name,String type,String pkg){
 if(!ids.containsKey(name))ids.put(name,ids.size()+1);return ids.get(name);} public String getResourceEntryName(int id){return "icon";}}
''',
 'android/content/Context.java': '''package android.content; public class Context {
 public String getPackageName(){return "ru.yandex.yandexnavi";}}
''',
 'android/view/ViewParent.java': 'package android.view; public interface ViewParent {}',
 'android/view/View.java': '''package android.view; import android.content.*;import android.content.res.*;
 public class View implements ViewParent {public static int VISIBLE=0;public int visibility,id;public ViewParent parent;
 public Resources getResources(){return new Resources();}public Context getContext(){return new Context();}
 public int getVisibility(){return visibility;}public float getAlpha(){return 1;}public ViewParent getParent(){return parent;}
 public int getWidth(){return 30;}public int getHeight(){return 40;}
 public View findViewById(int id){return this.id==id?this:null;}public ViewGroup.LayoutParams getLayoutParams(){return new ViewGroup.MarginLayoutParams();}}
''',
 'android/view/ViewGroup.java': '''package android.view; import java.util.*;public class ViewGroup extends View {
 public List<View> children=new ArrayList<>();public void add(View v){children.add(v);v.parent=this;}
 public int getChildCount(){return children.size();}public View getChildAt(int i){return children.get(i);}
 public View findViewById(int id){if(this.id==id)return this;for(View v:children){View r=v.findViewById(id);if(r!=null)return r;}return null;}
 public static class LayoutParams {public int width=32,height=48;}public static class MarginLayoutParams extends LayoutParams{public int leftMargin,rightMargin;}}
''',
 'android/widget/TextView.java': '''package android.widget;public class TextView extends android.view.View {
 public String text=""; public CharSequence getText(){return text;}}
''',
 'android/view/Window.java': 'package android.view; public class Window {public ViewGroup root=new ViewGroup();public View getDecorView(){return root;}}',
 'android/app/Activity.java': '''package android.app;import android.view.*;public class Activity {
 public boolean destroyed;public Window window=new Window();public boolean isFinishing(){return false;}public boolean isDestroyed(){return destroyed;}
 public Window getWindow(){return window;}}
''',
 'ru/yandex/yandexnavi/ui/guidance/maneuver/ContextManeuverView.java': '''package ru.yandex.yandexnavi.ui.guidance.maneuver;
 import android.view.*;import android.widget.*;
 public class ContextManeuverView extends ViewGroup {
 public boolean isViewContentVisible=true,can=true,screenSaverMode;public String viewMode="MANEUVER";public float viewScale=1;
 public Object presenter=new Object();public Object getPresenter(){return presenter;}public boolean getCanBeVisible(){return can;}
 public String getStyle(){return "SINGLE_UPCOMING_ANNOTATION";}public int getMaxLines(){return 2;}
 public boolean getNextStreetCanBeLarge(){return true;}public boolean isDirectionSignRedisigned(){return false;}
 public void value(String name,String text){TextView v=new TextView();v.id=getResources().getIdentifier(name,"id","");v.text=text;add(v);}
 public ContextManeuverView(){value("text_maneuverballoon_distance","600");value("text_maneuverballoon_metrics","м");
 value("text_nextstreet","Еринское ш.");value("image_maneuverballoon_maneuver","");}}
''',
 'ru/natro/navigation/CommandsReplay.java': '''package ru.natro.navigation;
 import android.app.*;import org.json.*;import ru.yandex.yandexnavi.ui.guidance.maneuver.*;
 public class CommandsReplay {
 public static class Resource {public String getInternalId(){return "context_ra_turn_right";}}
 public static class Regular {public Resource getImageId(){return new Resource();}public String getNextRoadName(){return "Еринское ш.";}}
 public static class Description {public Regular getRegularManeuver(){return new Regular();}public Object getViaPointManeuver(){return null;}}
 static void check(boolean value){if(!value)throw new AssertionError();}
 static Activity activity;static ContextManeuverView owner;
 static void setup(){StockManeuverCommands.reset(3);activity=new Activity();owner=new ContextManeuverView();activity.window.root.add(owner);send(owner);}
 static void send(ContextManeuverView target){StockManeuverCommands.onManeuver(target,new Description(),"600","м",null);}
 static JSONObject read()throws Exception{return new JSONObject(StockManeuverCommands.snapshot(activity,3,true));}
 static void routeNeedsFreshCommand()throws Exception{setup();check(read().getBoolean("visible"));StockManeuverCommands.reset(4);
 check(!new JSONObject(StockManeuverCommands.snapshot(activity,4,true)).getBoolean("visible"));send(owner);
 check(new JSONObject(StockManeuverCommands.snapshot(activity,4,true)).getBoolean("visible"));check(!read().getBoolean("visible"));}
 static void backgroundWindowKeepsContentButNativeHideClears()throws Exception{setup();activity.window.root.visibility=8;
 check(read().getBoolean("visible"));owner.isViewContentVisible=false;StockManeuverCommands.onChanged(owner);check(!read().getBoolean("visible"));}
 static void oldOwnerCannotCrossActivityOrPresenter()throws Exception{setup();long first=read().getLong("generation");owner.presenter=new Object();
 StockManeuverCommands.onChanged(owner);check(!read().getBoolean("visible"));send(owner);check(read().getLong("generation")>first);
 activity=new Activity();check(!read().getBoolean("visible"));}
 static void ineligibleOrientationCannotHideActiveOwner()throws Exception{setup();ContextManeuverView alternate=new ContextManeuverView();
 alternate.can=false;activity.window.root.add(alternate);send(alternate);check(read().getBoolean("visible"));
 owner.parent=null;check(!read().getBoolean("visible"));}
 static void sourceWrappersAreNotRetainedAndFaultsDoNotEscape()throws Exception{setup();Object presenter=owner.presenter;
 StockManeuverCommands.onManeuver(owner,new Object(),"bad","",null);check(!read().getBoolean("visible"));check(presenter==owner.presenter);
 StockManeuverCommands.onManeuver(new Object(),null,null,null,null);}
 static JSONObject external(String identity)throws Exception{
  return new JSONObject(StockManeuverCommands.snapshotForDestinations(activity,3,true,identity));}
 static void destinationKeepsCurrentCommandsDuringPrimaryHide()throws Exception{
  setup();check(external("turn-a").getBoolean("primaryVisible"));
  owner.isViewContentVisible=false;owner.visibility=8;StockManeuverCommands.onChanged(owner);
  JSONObject card=external("turn-a");check(card.getBoolean("visible"));check(!card.getBoolean("primaryVisible"));
  check(card.getJSONObject("main").getBoolean("imageVisible"));
  check(card.getJSONObject("main").getString("distance").equals("600"));
  StockManeuverCommands.onManeuver(owner,new Description(),"500","м",null);
  check(external("turn-a").getJSONObject("main").getString("distance").equals("500"));
  check(!external("turn-b").getBoolean("visible"));
  check(!external("").getBoolean("visible"));
  send(owner);check(external("turn-b").getBoolean("visible"));
  owner.presenter=new Object();StockManeuverCommands.onChanged(owner);
  check(!external("turn-b").getBoolean("visible"));
 }
 public static class Lane {
  public java.util.List<?> getSecondaryLanesImages(){return java.util.Collections.emptyList();}
  public Resource getHighlightedLaneImage(){return new Resource();}public Resource getLaneKindImage(){return null;}
  public Resource getLaneKindCropImage(){return null;}public boolean getHasLeftOffset(){return false;}
  public boolean getHasRightOffset(){return true;}public String getOverlap(){return "";}
 }
 public static class Container {
  public android.view.ViewGroup group=new android.view.ViewGroup();
  public android.view.ViewGroup getLaneItemsView(){return group;}
 }
 static void combinedCardUsesItsOwnLaneLayout()throws Exception{
  Container view=new Container();view.group.add(new android.view.View());view.group.add(new android.view.View());
  StockManeuverCommands.MapCard map=new StockManeuverCommands.MapCard();
  map.observe("setItems",new Object[]{java.util.Arrays.asList(new Lane(),new Lane())},view);
  map.observe("setDistance",new Object[]{"200","м"},view);
  JSONObject main=new JSONObject(map.freeze(view,true)).getJSONObject("main");
  check(!main.getBoolean("imageVisible") && main.getJSONArray("lanes").length()==2);
  check(main.getJSONArray("lanes").getJSONObject(1).getInt("width")==30);
  map.observe("setItems",new Object[]{java.util.Collections.singletonList(new Object())},view);
  check(map.freeze(view,true).isEmpty());
 }
 public static class Item {
  boolean road;
  Item(boolean road){this.road=road;}
  public Item getStyle(){return this;}
  public int getBgColor(){return -123;}public int getTextColor(){return -1;}
  public Object getIcon(){return null;} public Item getRoad(){return road?this:null;}
  public Item getToponym(){return road?null:this;}
  public String getText(){return "Новорязанское шоссе";}public String getName(){return "М5";}
  public android.view.View getView(){return owner;}
 }
 static void separateSignCommands()throws Exception{
  setup();
  java.util.List<Item> items=java.util.Arrays.asList(new Item(true),new Item(false));
  StockManeuverCommands.onSigns(owner,items);
  JSONObject card=new JSONObject(StockManeuverCommands.directSnapshot(3));
  long first=card.getLong("signsRevision");
  check(first>0 && card.getJSONArray("signs").length()==2);
  check(card.getJSONArray("signs").getJSONObject(1).getString("text").equals("Новорязанское шоссе"));
  send(owner);
  StockManeuverCommands.onFollowingSigns(owner,items);
  check(new JSONObject(StockManeuverCommands.directSnapshot(3)).getLong("signsRevision")==first);
  StockManeuverCommands.onSigns(owner,items);
  check(new JSONObject(StockManeuverCommands.directSnapshot(3)).getLong("signsRevision")>first);
  StockManeuverCommands.MapCard map=new StockManeuverCommands.MapCard();
  map.observe("setManeuverImage",new Object[]{new Resource()},owner);
  map.observe("setNextRoadName",new Object[]{"Текущая дорога"},owner);
  map.observe("setDirectionSignItems",new Object[]{items},items.get(0));
  map.observe("setDistance",new Object[]{"200","м"},owner);
  first=map.signsRevision();
  check(first>0 && new JSONObject(map.directPayload(false)).getJSONArray("signs").length()==2);
  map.observe("setDistance",new Object[]{"150","м"},owner);
  map.observe("setDirectionSignItems",new Object[]{items},items.get(0));
  check(map.signsRevision()==first);
  map.observe("setNextRoadName",new Object[]{""},owner);
  check(map.signsRevision()>first);
 }
 static void mapCardKeepsSingleNativeRevision()throws Exception{
  setup();StockManeuverCommands.MapCard map=new StockManeuverCommands.MapCard();
  map.observe("setManeuverImage",new Object[]{new Resource()},owner);
  map.observe("setNextRoadName",new Object[]{"Нагатинская наб."},owner);
  map.observe("setDistance",new Object[]{"200","м"},owner);
  String payload=map.freeze(owner,false);
  map.observe("setDistance",new Object[]{"150","м"},owner);
  JSONObject card=new JSONObject(StockManeuverCommands.mapCard(payload,9,3,"turn-a"));
  JSONObject main=card.getJSONObject("main");
  check(main.getString("distance").equals("200") && main.getString("unit").equals("м"));
  check(main.getString("nextRoad").equals("Нагатинская наб.") && main.getString("image").equals("context_ra_turn_right"));
  check(new JSONObject(map.freeze(owner,false)).getJSONObject("main").getString("distance").equals("150"));
  check(map.freeze(owner,true).isEmpty());
  String root=new JSONObject().put("maneuverIdentity","turn-a").put("maneuverCardJson",card.toString()).toString();
  JSONObject routed=new JSONObject(new JSONObject(ManeuverDestinationVisibility.apply(root,"turn-b","turn-a")).getString("maneuverCardJson"));
  check(routed.getBoolean("hudVisible") && routed.getBoolean("clusterVisible"));
 }
 static void destinationsKeepFixedCardAlongsideReplacement()throws Exception{
  setup();owner.isViewContentVisible=false;
  String root=new JSONObject().put("maneuverIdentity","turn-a").put("maneuverCardJson",external("turn-a").toString()).toString();
  for(boolean h:new boolean[]{false,true})for(boolean c:new boolean[]{false,true}){
   JSONObject card=new JSONObject(new JSONObject(ManeuverDestinationVisibility.apply(root,h?"turn-a":"",c?"turn-a":"")).getString("maneuverCardJson"));
   check(card.getBoolean("hudVisible"));check(card.getBoolean("clusterVisible"));
  }
  JSONObject unrelated=new JSONObject(new JSONObject(ManeuverDestinationVisibility.apply(root,"nearby-lanes","later-turn")).getString("maneuverCardJson"));
  check(unrelated.getBoolean("hudVisible") && unrelated.getBoolean("clusterVisible"));
  String next=new JSONObject(root).put("maneuverIdentity","turn-b").toString();
  unrelated=new JSONObject(new JSONObject(ManeuverDestinationVisibility.apply(next,"turn-a","turn-a")).getString("maneuverCardJson"));
  check(!unrelated.getBoolean("visible") && !unrelated.getBoolean("hudVisible") && !unrelated.getBoolean("clusterVisible"));
  owner.isViewContentVisible=true;
  root=new JSONObject().put("maneuverIdentity","turn-a").put("maneuverCardJson",external("turn-a").toString()).toString();
  JSONObject card=new JSONObject(new JSONObject(ManeuverDestinationVisibility.apply(root,"turn-a","turn-a")).getString("maneuverCardJson"));
  check(card.getBoolean("hudVisible") && card.getBoolean("clusterVisible"));
  for(boolean primary:new boolean[]{false,true}){
   owner.isViewContentVisible=primary;
   for(int step=0;step<20;step++){
    String distance=Integer.toString(200-step*5);
    StockManeuverCommands.onManeuver(owner,new Description(),distance,"м",null);
    ((android.widget.TextView)owner.findViewById(owner.getResources().getIdentifier("text_maneuverballoon_distance","id",""))).text=distance;
    JSONObject source=external("turn-a");
    root=new JSONObject().put("maneuverIdentity","turn-a").put("maneuverCardJson",source.toString()).toString();
    JSONObject repeated=new JSONObject(new JSONObject(ManeuverDestinationVisibility.apply(root,
      step%2==0?"turn-a":"",step%3==0?"turn-a":"")).getString("maneuverCardJson"));
    check(repeated.getBoolean("visible") && repeated.getBoolean("hudVisible") && repeated.getBoolean("clusterVisible"));
    check(repeated.getJSONObject("main").getString("distance").equals(distance));
   }
  }
  check(ManeuverDestinationVisibility.apply("broken","turn-a","turn-a").equals("broken"));
 }
 static void hiddenReasonsPreserveOwnerRouteAndIdentityGuards()throws Exception{
  setup();check(external("turn-a").getBoolean("visible"));
  check(external("turn-b").getString("hiddenReason").equals("MANEUVER_CHANGED"));
  check(external("").getString("hiddenReason").equals("MANEUVER_PENDING"));
  owner.presenter=new Object();StockManeuverCommands.onChanged(owner);
  check(external("turn-b").getString("hiddenReason").equals("COMMAND_PENDING"));
  send(owner);check(external("turn-b").getBoolean("visible"));
  StockManeuverCommands.onManeuver(owner,new Object(),"secret","",null);
  JSONObject invalid=external("turn-b");check(!invalid.getBoolean("visible"));
  check(invalid.getString("hiddenReason").equals("COMMAND_INVALID"));check(!invalid.toString().contains("secret"));
  setup();owner.parent=null;check(external("turn-a").getString("hiddenReason").equals("OWNER_ABSENT"));
  activity.destroyed=true;check(external("turn-a").getString("hiddenReason").equals("ACTIVITY_UNAVAILABLE"));
  setup();owner.isViewContentVisible=false;check(read().getString("hiddenReason").equals("PRIMARY_HIDDEN"));
  check(external("turn-a").getBoolean("visible"));
 }
 static ContextManeuverView additionalOwner(){ContextManeuverView next=new ContextManeuverView();
  activity.window.root.add(next);return next;}
 static void pendingOwnerKeepsOnlyFreshAlreadyBoundCommand()throws Exception{
  for(boolean visible:new boolean[]{true,false}){
   setup();owner.isViewContentVisible=visible;long original=external("turn-a").getLong("generation");
   ContextManeuverView next=additionalOwner();StockManeuverCommands.onChanged(next);
   // Even an invalid lane-only owner has not supplied a replacement maneuver.
   StockManeuverCommands.onLanes(next,java.util.Collections.singletonList(new Object()));
   check(external("turn-a").getLong("generation")==original);
   check(external("turn-b").getString("hiddenReason").equals("MANEUVER_CHANGED"));
   android.os.SystemClock.now+=1501;
   check(external("turn-a").getString("hiddenReason").equals("COMMAND_STALE"));
  }
 }
 static void pendingOwnerCannotRebindOldUnboundCommand()throws Exception{
  setup();ContextManeuverView next=additionalOwner();StockManeuverCommands.onChanged(next);
  check(external("next-turn").getString("hiddenReason").equals("COMMAND_PENDING"));
  check(!read().getBoolean("visible")); // No identity-bearing legacy fallback either.
  send(next);check(external("next-turn").getBoolean("visible"));
  long current=external("next-turn").getLong("generation");
  // A presenter replacement does not inherit that owner's complete command.
  next.presenter=new Object();StockManeuverCommands.onChanged(next);
  check(!external("next-turn").getBoolean("visible"));
  send(next);check(external("next-turn").getLong("generation")>current);
 }
 static void latestFullCommandIgnoresOlderOwnerLayoutEvents()throws Exception{
  setup();long older=external("turn-a").getLong("generation");
  ContextManeuverView next=additionalOwner();send(next);
  long newer=external("turn-b").getLong("generation");check(newer>older);
  StockManeuverCommands.onChanged(owner);StockManeuverCommands.onLanes(owner,java.util.Collections.emptyList());
  check(external("turn-b").getLong("generation")==newer);
  check(external("turn-a").getString("hiddenReason").equals("MANEUVER_CHANGED"));
  next.parent=null; // A detached owner cannot remain authoritative.
  check(external("turn-b").getString("hiddenReason").equals("MANEUVER_CHANGED"));
  check(external("turn-a").getLong("generation")==older);
  activity=new Activity();check(external("turn-a").getString("hiddenReason").equals("OWNER_ABSENT"));
 }
 static void newestInvalidOrStaleFullCommandCannotFallBack()throws Exception{
  setup();check(external("turn-a").getBoolean("visible"));
  ContextManeuverView next=additionalOwner();
  StockManeuverCommands.onManeuver(next,new Object(),"private-distance","",null);
  check(external("turn-a").getString("hiddenReason").equals("COMMAND_INVALID"));
  StockManeuverCommands.onChanged(owner);
  check(external("turn-a").getString("hiddenReason").equals("COMMAND_INVALID"));
  setup();check(external("turn-a").getBoolean("visible"));next=additionalOwner();send(next);
  check(external("turn-a").getBoolean("visible"));next.isViewContentVisible=false;
  android.os.SystemClock.now+=1501;StockManeuverCommands.onChanged(owner);
  check(external("turn-a").getString("hiddenReason").equals("COMMAND_STALE"));
 }
 static void resetNeverReplaysCommandsOrPendingOwners()throws Exception{
  setup();check(external("turn-a").getBoolean("visible"));ContextManeuverView next=additionalOwner();
  StockManeuverCommands.onChanged(next);check(external("turn-a").getBoolean("visible"));
  StockManeuverCommands.reset(4);
  check(new JSONObject(StockManeuverCommands.snapshotForDestinations(activity,4,true,"turn-b"))
   .getString("hiddenReason").equals("OWNER_ABSENT"));
  StockManeuverCommands.onChanged(owner);
  check(new JSONObject(StockManeuverCommands.snapshotForDestinations(activity,4,true,"turn-b"))
   .getString("hiddenReason").equals("COMMAND_PENDING"));
  send(owner);
  check(new JSONObject(StockManeuverCommands.snapshotForDestinations(activity,4,true,"turn-b")).getBoolean("visible"));
  check(!new JSONObject(StockManeuverCommands.snapshotForDestinations(activity,4,false,"turn-b")).getBoolean("visible"));
  check(!external("turn-a").getBoolean("visible"));
 }
 static void fixedSourceChronologyIsBoundedAndSurvivesMapFallback()throws Exception{
  setup();check(external("private-turn").getBoolean("visible"));
  String first=StockManeuverCommands.diagnostic(android.os.SystemClock.now);
  check(first.contains("reason=ACCEPTED") && first.contains("attemptsSinceReset=1")
   && first.contains("successesSinceReset=1"));
  check(StockManeuverCommands.diagnostic(android.os.SystemClock.now+1).isEmpty());
  android.os.SystemClock.now+=500;StockManeuverCommands.reset(4);
  StockManeuverCommands.onChanged(owner);
  String fixed=StockManeuverCommands.snapshotForDestinations(activity,4,true,"private-turn-new");
  String map=new JSONObject().put("visible",true).put("source","route_balloon").toString();
  check(StockManeuverCommands.freshest(fixed,map).equals(map));
  check(StockManeuverCommands.diagnostic(android.os.SystemClock.now).isEmpty());
  android.os.SystemClock.now+=500;
  String reset=StockManeuverCommands.diagnostic(android.os.SystemClock.now);
  check(reset.contains("reason=COMMAND_PENDING") && reset.contains("clearedComplete=1")
   && reset.contains("clearedCommandAgeMs=500") && reset.contains("attemptsSinceReset=0")
   && reset.contains("primaryVisible=VISIBLE"));
  StockManeuverCommands.onManeuver(owner,new Object(),"private-distance","",null);
  StockManeuverCommands.snapshotForDestinations(activity,4,true,"private-turn-new");
  android.os.SystemClock.now+=1000;String invalid=StockManeuverCommands.diagnostic(android.os.SystemClock.now);
  check(invalid.contains("reason=COMMAND_INVALID") && invalid.contains("attemptsSinceReset=1")
   && invalid.contains("successesSinceReset=0") && !invalid.contains("private") && invalid.length()<1000);
  check(StockManeuverCommands.diagnostic(android.os.SystemClock.now+29999).isEmpty());
  check(!StockManeuverCommands.diagnostic(android.os.SystemClock.now+30000).isEmpty());
 }
 static void completeCommandRecoversItsOwnDecodeFailure()throws Exception{
  setup();check(external("turn-a").getBoolean("visible"));
  ContextManeuverView next=additionalOwner();
  StockManeuverCommands.onManeuver(next,new Object(),"300","м",null);
  check(external("turn-a").getString("hiddenReason").equals("COMMAND_INVALID"));
  StockManeuverCommands.onChanged(next);
  check(external("turn-a").getString("hiddenReason").equals("COMMAND_INVALID"));
  send(next);long recovered=external("turn-a").getLong("generation");
  StockManeuverCommands.onChanged(owner);
  check(external("turn-a").getLong("generation")==recovered);
 }
 static void eachMalformedFieldRequiresItsOwnSuccessfulReplacement()throws Exception{
  setup();check(external("turn-a").getBoolean("visible"));
  java.util.List<?> bad=java.util.Collections.singletonList(new Object());
  StockManeuverCommands.onLanes(owner,bad);StockManeuverCommands.onSigns(owner,bad);
  StockManeuverCommands.onFollowingSigns(owner,bad);send(owner);
  check(external("turn-a").getString("hiddenReason").equals("COMMAND_INVALID"));
  StockManeuverCommands.onChanged(owner);
  check(external("turn-a").getString("hiddenReason").equals("COMMAND_INVALID"));
  StockManeuverCommands.onLanes(owner,java.util.Collections.emptyList());
  check(external("turn-a").getString("hiddenReason").equals("COMMAND_INVALID"));
  StockManeuverCommands.onSigns(owner,java.util.Collections.emptyList());
  check(external("turn-a").getString("hiddenReason").equals("COMMAND_INVALID"));
  StockManeuverCommands.onFollowingSigns(owner,java.util.Collections.emptyList());
  check(external("turn-a").getBoolean("visible"));
 }
 public static void main(String[] args)throws Exception{CommandsReplay.class.getDeclaredMethod(args[0]).invoke(null);}}
'''
}


class StockManeuverCommandsTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        jar = os.environ.get('JSON_JAR', '')
        if not Path(jar).is_file(): raise unittest.SkipTest('Set JSON_JAR to the org.json dependency')
        cls.temp = tempfile.TemporaryDirectory(); cls.root = Path(cls.temp.name)
        paths = []
        for name, source in SOURCES.items():
            path = cls.root / name; path.parent.mkdir(parents=True, exist_ok=True); path.write_text(source); paths.append(str(path))
        compiler = [shutil.which('javac')] if shutil.which('javac') else ['java','com.sun.tools.javac.Main']
        subprocess.run(compiler + ['-cp',jar,'-d',str(cls.root),*paths,*[str(ROOT/'navigator-mod/src/main/java/ru/natro/navigation'/n) for n in ('CommandResources.java','StockManeuverCommands.java','ManeuverDestinationVisibility.java')]],check=True,capture_output=True)
        cls.classpath = str(cls.root) + os.pathsep + jar
    @classmethod
    def tearDownClass(cls): cls.temp.cleanup()
    def replay(self, name): subprocess.run(['java','-cp',self.classpath,'ru.natro.navigation.CommandsReplay',name],check=True)
    def test_hidden_reasons(self): self.replay('hiddenReasonsPreserveOwnerRouteAndIdentityGuards')
    def test_map_card_lanes(self): self.replay('combinedCardUsesItsOwnLaneLayout')
    def test_separate_sign_commands(self): self.replay('separateSignCommands')
    def test_map_card_snapshot(self): self.replay('mapCardKeepsSingleNativeRevision')
    def test_epoch(self): self.replay('routeNeedsFreshCommand')
    def test_background_visibility(self): self.replay('backgroundWindowKeepsContentButNativeHideClears')
    def test_owner(self): self.replay('oldOwnerCannotCrossActivityOrPresenter')
    def test_orientation(self): self.replay('ineligibleOrientationCannotHideActiveOwner')
    def test_failure(self): self.replay('sourceWrappersAreNotRetainedAndFaultsDoNotEscape')
    def test_destination_fallback(self): self.replay('destinationKeepsCurrentCommandsDuringPrimaryHide')
    def test_fixed_card_alongside_replacements(self): self.replay('destinationsKeepFixedCardAlongsideReplacement')
    def test_pending_owner_fresh_bound_command(self): self.replay('pendingOwnerKeepsOnlyFreshAlreadyBoundCommand')
    def test_pending_owner_cannot_bind_old_unbound_command(self): self.replay('pendingOwnerCannotRebindOldUnboundCommand')
    def test_full_command_priority_over_layout(self): self.replay('latestFullCommandIgnoresOlderOwnerLayoutEvents')
    def test_new_invalid_or_stale_command_blocks_old_owner(self): self.replay('newestInvalidOrStaleFullCommandCannotFallBack')
    def test_reset_pending_and_complete_owners(self): self.replay('resetNeverReplaysCommandsOrPendingOwners')
    def test_fixed_source_chronology(self): self.replay('fixedSourceChronologyIsBoundedAndSurvivesMapFallback')
    def test_full_command_recovers_its_decode_failure(self): self.replay('completeCommandRecoversItsOwnDecodeFailure')
    def test_each_invalid_field_requires_its_own_replacement(self): self.replay('eachMalformedFieldRequiresItsOwnSuccessfulReplacement')


if __name__ == '__main__': unittest.main()
