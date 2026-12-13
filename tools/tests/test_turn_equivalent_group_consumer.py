"""Consume equivalent pixel-proven native output without binding an arbitrary owner.

Observer equality/capture proofs are covered separately. This suite uses actual native
factory wrapping, frozen commands, group samples and currentCard/freshest production.
"""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

from test_turn_command_freshness import ROOT, SOURCES as FRESHNESS_SOURCES

SOURCES = dict(FRESHNESS_SOURCES)
SOURCES['ru/yandex/yandexnavi/ui/guidance/context/ManeuverBalloonViewImpl.java'] = SOURCES[
    'ru/yandex/yandexnavi/ui/guidance/context/ManeuverBalloonViewImpl.java'].replace(
        'getLaneItemsView(){return laneView;}',
        'getLaneItemsView(){ru.natro.navigation.GroupNativeFreezeHook.visit(this);return laneView;}').replace('public String distance=', 'public volatile String distance=')
SOURCES['ru/natro/navigation/GroupNativeFreezeHook.java'] = '''package ru.natro.navigation;
public class GroupNativeFreezeHook {public static Object target;public static Runnable hook;
 public static void visit(Object view){if(view==target&&hook!=null){Runnable r=hook;hook=null;r.run();}}}
'''
native_view = 'ru/yandex/yandexnavi/ui/guidance/context/ManeuverBalloonViewImpl.java'
for old, new in [
    ('setDistance(String d,String u){distance=d;}', 'setDistance(String d,String u){distance=d;ru.natro.navigation.GroupNativeFailureHook.after(this,"setDistance");}'),
    ('setNextRoadName(String road){}', 'setNextRoadName(String road){ru.natro.navigation.GroupNativeFailureHook.after(this,"setNextRoadName");}'),
    ('setManeuverImage(com.yandex.navikit.resources.ResourceId r){}', 'setManeuverImage(com.yandex.navikit.resources.ResourceId r){ru.natro.navigation.GroupNativeFailureHook.after(this,"setManeuverImage");}'),
    ('laneView.add(new android.view.View());}', 'laneView.add(new android.view.View());ru.natro.navigation.GroupNativeFailureHook.after(this,"setItems");}'),
    ('setDirectionSignItems(java.util.List<?> items){}', 'setDirectionSignItems(java.util.List<?> items){ru.natro.navigation.GroupNativeFailureHook.after(this,"setDirectionSignItems");}'),
    ('setScreenSaverModeEnabled(boolean b){}', 'setScreenSaverModeEnabled(boolean b){ru.natro.navigation.GroupNativeFailureHook.after(this,"setScreenSaverModeEnabled");}'),
]:
    assert old in SOURCES[native_view], old
    SOURCES[native_view] = SOURCES[native_view].replace(old, new)
SOURCES['ru/natro/navigation/GroupNativeFailureHook.java'] = '''package ru.natro.navigation;
public class GroupNativeFailureHook {public static Object target;public static String command;
 public static final RuntimeException failure=new IllegalStateException("original native failure");
 public static void after(Object view,String name){if(view==target&&name.equals(command)){command=null;throw failure;}}}
'''
SOURCES['ru/natro/navigation/EquivalentGroupReplay.java'] = '''package ru.natro.navigation;
import java.util.*;import java.lang.reflect.*;import org.json.*;import android.os.SystemClock;
import com.yandex.navikit.ui.balloons.BalloonFactory;
import com.yandex.navikit.ui.guidance.context.Turn;
import com.yandex.navikit.resources.ResourceId;
public class EquivalentGroupReplay {
 static final String ID=FreshnessReplay.A;
 final Object window=new Object();
 final FreshnessReplay.Factory[] factories={new FreshnessReplay.Factory(),new FreshnessReplay.Factory()};
 final BalloonFactory[] wrapped=new BalloonFactory[2];final Turn[] owners=new Turn[2];
 final List<StockTurnTextures.Texture> textures=new ArrayList<>();
 PrimaryTurnSample proof;
 static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
 static JSONObject json(String raw)throws Exception{return new JSONObject(raw);}
 static String distance(String raw)throws Exception{return json(raw).getJSONObject("main").getString("distance");}
 EquivalentGroupReplay()throws Exception {this(false);}
 EquivalentGroupReplay(boolean combined)throws Exception {
  SystemClock.now=10000;CommandsReplay.setup();
  for(int i=0;i<2;i++){
   SystemClock.now=10000+i*100;
   wrapped[i]=(BalloonFactory)StockTurnTextures.replayLegacyFactory(window,factories[i]);
   owners[i]=combined?wrapped[i].createLaneAndManeuverBalloonView(false):wrapped[i].createManeuverBalloonView();
   if(combined)owners[i].setItems(Arrays.asList(new CommandsReplay.Lane(),new CommandsReplay.Lane()));
   owners[i].setManeuverImage(new ResourceId("context_ra_turn_right"));
   owners[i].setNextRoadName("Shared native road");owners[i].setDistance("100","м");
   owners[i].createTexture();
  }
  textures.addAll(StockTurnTextures.forWindow(window));SystemClock.now=10200;
  proof=group(textures,SystemClock.now,3,ID);
 }
 static PrimaryTurnSample group(List<StockTurnTextures.Texture> group,long at,long epoch,String identity){
  PrimaryTurnSample one=FreshnessReplay.observed(group.get(0),at,epoch,identity);
  return new PrimaryTurnSample(one.turn,group,at,epoch);
 }
 String read(PrimaryTurnSample sample){return StockTurnTextures.currentCard(window,3,true,ID,sample,SystemClock.now);}
 int bindingCount()throws Exception {
  Field f=StockTurnTextures.class.getDeclaredField("bindings");f.setAccessible(true);
  return ((List<?>)f.get(null)).size();
 }
 void immutableOutputAndOrdering()throws Exception {
  String selected=read(proof);check(distance(selected).equals("100"),"common frozen native content");
  check(bindingCount()==0,"common output never binds a representative owner");
  check(json(selected).getLong("sourceUpdatedAtElapsedMs")==10000,"oldest frozen command timestamp, not pixel observation");
  check(json(selected).getLong("sourceCommandRevision")==textures.get(0).commandRevision,"oldest timestamp keeps its native revision");
  List<StockTurnTextures.Texture> reverse=Arrays.asList(textures.get(1),textures.get(0));
  check(selected.equals(read(group(reverse,proof.sampledAt,3,ID))),"group iteration order cannot select content or timing");
  check(read(null).isEmpty(),"no implicit live binding remains without group evidence");
  SystemClock.now=10300;CommandsReplay.send(CommandsReplay.owner);
  String fixed=CommandsReplay.external(ID).toString();
  check(distance(StockManeuverCommands.freshest(fixed,read(proof))).equals("600"),"newer fixed command beats older GPU group despite later pixel proof");
  check(json(read(proof)).getLong("sourceUpdatedAtElapsedMs")==10000,"repeated reads never renew command time");
 }
 void bindingReplacementAndUniqueRecovery()throws Exception {
  PrimaryTurnSample unique=FreshnessReplay.observed(textures.get(0),proof.sampledAt,3,ID);
  check(!read(unique).isEmpty()&&bindingCount()==1,"genuine unique observation establishes ordinary binding");
  check(!read(proof).isEmpty()&&bindingCount()==0,"group output clears old unique binding");
  owners[0].setDistance("90","м");check(read(proof).isEmpty(),"one member's live setter cannot supply group output");
  check(read(null).isEmpty()&&bindingCount()==0,"failed group cannot fall back to older arbitrary owner");
  owners[0].createTexture();StockTurnTextures.Texture current=null;
  for(StockTurnTextures.Texture t:StockTurnTextures.forWindow(window))if(t.source==textures.get(0).source)current=t;
  PrimaryTurnSample newUnique=FreshnessReplay.observed(current,SystemClock.now,3,ID);
  check(distance(read(newUnique)).equals("90")&&bindingCount()==1,"new unique proof can resume native binding");
  owners[0].setDistance("80","м");check(distance(read(null)).equals("80"),"normal unique live commands continue");
 }
 void ageAndScope()throws Exception {
  SystemClock.now=proof.sampledAt+1499;check(!read(proof).isEmpty(),"valid only within original proof interval");
  SystemClock.now=proof.sampledAt+1500;check(read(proof).isEmpty(),"exact 1500ms boundary expires");
  SystemClock.now=proof.sampledAt-1;check(read(proof).isEmpty(),"future observation rejected");
  SystemClock.now=proof.sampledAt;
  check(StockTurnTextures.currentCard(window,4,true,ID,proof,SystemClock.now).isEmpty(),"new epoch rejects old group");
  check(StockTurnTextures.currentCard(window,3,true,FreshnessReplay.B,proof,SystemClock.now).isEmpty(),"other maneuver rejects old group");
  check(StockTurnTextures.currentCard(new Object(),3,true,ID,proof,SystemClock.now).isEmpty(),"other window rejects group");
  check(StockTurnTextures.currentCard(window,3,false,ID,proof,SystemClock.now).isEmpty(),"inactive route rejects group");
 }
 void anyOwnerReplacement(int n)throws Exception {
  PrimaryTurnSample unique=FreshnessReplay.observed(textures.get(1-n),proof.sampledAt,3,ID);
  check(!read(unique).isEmpty(),"prior unique binding exists");
  owners[n]=wrapped[n].createManeuverBalloonView();
  check(read(proof).isEmpty()&&bindingCount()==0,"replacement of either owner invalidates group and old binding");
 }
 void firstOwnerReplaced()throws Exception{anyOwnerReplacement(0);}
 void secondOwnerReplaced()throws Exception{anyOwnerReplacement(1);}
 void anyStructureChange(int n)throws Exception {
  owners[n].setNextRoadName("Other maneuver");owners[n].setNextRoadName("Shared native road");
  check(read(proof).isEmpty(),"restored text does not restore revoked group association");
 }
 void firstStructureChanged()throws Exception{anyStructureChange(0);}
 void secondStructureChanged()throws Exception{anyStructureChange(1);}
 void livePayloadChanges()throws Exception {
  owners[1].setDistance("99","м");check(read(proof).isEmpty(),"distance divergence rejected even without texture");
  owners[1].setDistance("100","м");check(read(proof).isEmpty(),"distance ABA cannot resurrect old group proof");
  owners[1].createTexture();textures.clear();textures.addAll(StockTurnTextures.forWindow(window));
  proof=group(textures,SystemClock.now,3,ID);check(!read(proof).isEmpty(),"new native capture and new complete proof permit restored content");
  owners[1].setDistance("100","м");owners[1].createTexture();
  check(!read(proof).isEmpty(),"identical distance setters do not invent content generations");
  owners[1].setScreenSaverModeEnabled(true);check(read(proof).isEmpty(),"nonstructural payload divergence rejected");
  owners[1].setScreenSaverModeEnabled(false);check(read(proof).isEmpty(),"screensaver ABA also invalidates original proof");
  SystemClock.now=proof.sampledAt+1500;check(read(proof).isEmpty(),"restoration cannot extend original pixel time");
 }
 void scopeClearAndCandidateLoss()throws Exception {
  Method discard=StockTurnTextures.class.getDeclaredMethod("discard",Object.class);discard.setAccessible(true);
  discard.invoke(null,owners[1]);check(read(proof).isEmpty(),"owner with discarded current texture cannot remain in group");
  owners[1].createTexture();check(read(proof).isEmpty(),"disappeared and recreated texture cannot resurrect old capture universe");
  StockTurnTextures.clearWindow(window);check(read(proof).isEmpty(),"window clearing invalidates whole group");
 }
 static StockTurnTextures.Texture copy(StockTurnTextures.Texture t,String card,long at,long commandRevision){
  return new StockTurnTextures.Texture(t.bitmap,t.provider,t.anchorX,t.anchorY,t.combined,t.revision,t.artwork,
   t.source,card,t.associationRevision,t.associationKey,at,commandRevision,t.contentRevision);
 }
 PrimaryTurnSample groupWithCurrentUniverse(List<StockTurnTextures.Texture> members){
  return new PrimaryTurnSample(proof.turn,members,proof.sampledAt,3,StockTurnTextures.forWindow(window));
 }
 void invalidFrozenProvenance()throws Exception {
  StockTurnTextures.Texture t=textures.get(1);
  for(long at:new long[]{-1,proof.sampledAt+1})
   check(read(groupWithCurrentUniverse(Arrays.asList(textures.get(0),copy(t,t.card,at,t.commandRevision)))).isEmpty(),"invalid frozen command time rejected");
  check(read(groupWithCurrentUniverse(Arrays.asList(textures.get(0),copy(t,t.card,t.commandUpdatedAtMs,0)))).isEmpty(),"missing native command revision rejected");
  check(read(groupWithCurrentUniverse(Arrays.asList(textures.get(0),textures.get(0)))).isEmpty(),"duplicate owner is not a multiowner group");
  String changed=json(t.card).put("screenSaver",true).toString();
  check(read(groupWithCurrentUniverse(Arrays.asList(textures.get(0),copy(t,changed,t.commandUpdatedAtMs,t.commandRevision)))).isEmpty(),"forged divergent frozen payload rejected");
 }
 void frozenTimingAcrossHistory()throws Exception {
  StockTurnTextures.Texture first=textures.get(0);long initialAt=first.commandUpdatedAtMs,initialRevision=first.commandRevision;
  SystemClock.now=10300;owners[0].setDistance("90","м");owners[0].createTexture();
  StockTurnTextures.Texture current=null;
  for(StockTurnTextures.Texture t:StockTurnTextures.forWindow(window))if(t.source==first.source)current=t;
  check(current.commandUpdatedAtMs==10300&&current.commandRevision>initialRevision,"new texture freezes actual setter provenance");
  check(first.commandUpdatedAtMs==initialAt&&first.commandRevision==initialRevision,"old immutable texture timing never rewritten");
  List<StockTurnTextures.Texture> history=StockTurnTextures.recentForWindow(window,SystemClock.now);
  check(history.contains(first)&&history.get(history.indexOf(first)).commandUpdatedAtMs==initialAt,"preceding history preserves original native command time");
  SystemClock.now=10400;owners[0].setNextRoadName("");owners[0].setNextRoadName("Shared native road");
  StockTurnTextures.Texture restored=null;
  for(StockTurnTextures.Texture t:StockTurnTextures.forWindow(window))if(t.source==first.source)restored=t;
  check(restored!=null&&restored.associationRevision!=current.associationRevision,"restoration supplies only a new candidate generation");
  check(restored.commandUpdatedAtMs==current.commandUpdatedAtMs&&restored.commandRevision==current.commandRevision,"reacquisition preserves original command timing");
 }
 void consumeSourceUniverseIsExact()throws Exception {
  FreshnessReplay.Factory thirdFactory=new FreshnessReplay.Factory();
  BalloonFactory thirdWrapped=(BalloonFactory)StockTurnTextures.replayLegacyFactory(window,thirdFactory);
  Turn third=thirdWrapped.createManeuverBalloonView();third.setManeuverImage(new ResourceId("context_ra_turn_left"));
  third.setNextRoadName("Distinct source");third.setDistance("300","м");third.createTexture();
  check(read(proof).isEmpty(),"new competing texture after pixel observation invalidates group");
  PrimaryTurnSample withNegative=new PrimaryTurnSample(proof.turn,proof.proofGroup,proof.sampledAt,3,StockTurnTextures.forWindow(window));
  check(!read(withNegative).isEmpty(),"unchanged fully checked negative candidate can remain in capture universe");
  third.setDistance("280","м");third.createTexture();
  check(read(withNegative).isEmpty(),"even nonpositive candidate texture replacement requires a new complete pixel observation");
 }
 void originalDelegateMutationFencesWholeSnapshot()throws Exception {
  EquivalentGroupReplay combined=new EquivalentGroupReplay(true);
  final Thread[] setter={null};final boolean[] delegateEntered={false};
  GroupNativeFreezeHook.target=combined.factories[1].combined;
  GroupNativeFreezeHook.hook=()->{
   setter[0]=new Thread(()->combined.owners[0].setDistance("90","м"));setter[0].start();
   long until=System.nanoTime()+1_000_000_000L;
   while(!combined.factories[0].combined.distance.equals("90")&&System.nanoTime()<until)Thread.yield();
   delegateEntered[0]=combined.factories[0].combined.distance.equals("90");
  };
  String frozen=combined.read(combined.proof);
  check(setter[0]!=null,"later owner geometry observed");setter[0].join(1000);
  check(delegateEntered[0]&&!setter[0].isAlive(),"original delegate mutation ran before command observer and eventually completed");
  check(frozen.isEmpty(),"native-before-observer mutation invalidates whole group snapshot");
  check(combined.read(combined.proof).isEmpty(),"changed member remains unavailable after mutation settles");
 }
 void wholeGroupSnapshotIsAtomic()throws Exception {
  EquivalentGroupReplay combined=new EquivalentGroupReplay(true);
  Field commandsField=combined.textures.get(0).source.getClass().getDeclaredField("commands");commandsField.setAccessible(true);
  StockManeuverCommands.MapCard first=(StockManeuverCommands.MapCard)commandsField.get(combined.textures.get(0).source);
  final boolean[] remainedLocked={false};
  java.util.concurrent.CountDownLatch started=new java.util.concurrent.CountDownLatch(1),done=new java.util.concurrent.CountDownLatch(1);
  Thread setter=new Thread(()->{started.countDown();first.observe("setDistance",new Object[]{"90","м"},combined.factories[0].combined);done.countDown();});
  GroupNativeFreezeHook.target=combined.factories[1].combined;
  GroupNativeFreezeHook.hook=()->{
   setter.start();
   try {
    check(started.await(1,java.util.concurrent.TimeUnit.SECONDS),"concurrent native setter entered");
    remainedLocked[0]=!done.await(50,java.util.concurrent.TimeUnit.MILLISECONDS);
   }catch(InterruptedException e){throw new AssertionError(e);}
  };
  String frozen=combined.read(combined.proof);
  setter.join(1000);check(!setter.isAlive()&&done.getCount()==0,"setter completes after whole group snapshot, no lock inversion");
  check(remainedLocked[0],"earlier member must stay locked while later member freezes");
  check(distance(frozen).equals("100"),"atomic group snapshot contains only the before-state");
  check(combined.read(combined.proof).isEmpty(),"subsequent group read rejects the changed member");
 }
 static void setter(Turn owner,String name,boolean recover){
  switch(name){
   case "setDistance":owner.setDistance(recover?"100":"90","м");break;
   case "setNextRoadName":owner.setNextRoadName(recover?"Shared native road":"Changed native road");break;
   case "setManeuverImage":owner.setManeuverImage(new ResourceId(recover?"context_ra_turn_right":"context_ra_turn_left"));break;
   case "setItems":owner.setItems(Collections.emptyList());break;
   case "setDirectionSignItems":owner.setDirectionSignItems(Collections.emptyList());break;
   case "setScreenSaverModeEnabled":owner.setScreenSaverModeEnabled(!recover);break;
   default:throw new AssertionError(name);
  }
 }
 void eachOriginalFailureNeedsMatchingSuccessfulSetter()throws Exception {
  for(String name:new String[]{"setDistance","setNextRoadName","setManeuverImage","setItems","setDirectionSignItems","setScreenSaverModeEnabled"}){
   EquivalentGroupReplay r=new EquivalentGroupReplay();
   PrimaryTurnSample oldUnique=FreshnessReplay.observed(r.textures.get(0),r.proof.sampledAt,3,ID);
   check(!r.read(oldUnique).isEmpty(),"initial unique binding "+name);
   GroupNativeFailureHook.target=r.factories[0].single;GroupNativeFailureHook.command=name;
   try {setter(r.owners[0],name,false);throw new AssertionError("original failure swallowed "+name);}
   catch(RuntimeException failure){check(failure==GroupNativeFailureHook.failure,"original throwable identity "+name);}
   check(r.read(r.proof).isEmpty()&&r.read(oldUnique).isEmpty()&&r.read(null).isEmpty(),"failure clears group and unique binding "+name);
   r.owners[0].createTexture();
   StockTurnTextures.Texture poisoned=null;
   for(StockTurnTextures.Texture t:StockTurnTextures.forWindow(r.window))if(t.source==r.textures.get(0).source)poisoned=t;
   check(poisoned!=null&&poisoned.card.isEmpty(),"new native pixels cannot pair with stale cached command "+name);
   check(r.read(FreshnessReplay.observed(poisoned,SystemClock.now,3,ID)).isEmpty(),"new pixel proof cannot clear field poison "+name);
   if(name.equals("setDistance"))r.owners[0].setNextRoadName("Shared native road");else r.owners[0].setDistance("100","м");
   r.owners[0].createTexture();check(r.read(r.proof).isEmpty(),"unrelated successful setter cannot clear poison "+name);
   setter(r.owners[0],name,true);r.owners[0].createTexture();
   check(r.read(oldUnique).isEmpty()&&r.read(r.proof).isEmpty(),"old proof cannot revive after matching setter recovers "+name);
   r.textures.clear();r.textures.addAll(StockTurnTextures.forWindow(r.window));
   r.proof=group(r.textures,SystemClock.now,3,ID);
   check(distance(r.read(r.proof)).equals("100"),"matching successful setter and fresh proof recover "+name);
   for(StockTurnTextures.Texture t:r.textures){
    Field f=t.source.getClass().getDeclaredField("mutationsInFlight");f.setAccessible(true);
    check(((java.util.concurrent.atomic.AtomicInteger)f.get(t.source)).get()==0,"native mutation guard balanced in finally "+name);
   }
  }
 }
 public static void main(String[] args)throws Exception{
  EquivalentGroupReplay replay=new EquivalentGroupReplay();EquivalentGroupReplay.class.getDeclaredMethod(args[0]).invoke(replay);
 }
}'''


class EquivalentGroupConsumerTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        jar = os.environ.get('JSON_JAR', '')
        if not Path(jar).is_file():
            raise unittest.SkipTest('Set JSON_JAR to the org.json dependency')
        cls.temp = tempfile.TemporaryDirectory()
        out = Path(cls.temp.name)
        paths = []
        for name, body in SOURCES.items():
            path = out / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(body)
            paths.append(str(path))
        mod = ROOT / 'navigator-mod/src/main/java/ru/natro/navigation'
        compiler = [shutil.which('javac')] if shutil.which('javac') else ['java', 'com.sun.tools.javac.Main']
        production = ['TurnCommandDistance', 'StockTurnTextures', 'CommandResources', 'StockManeuverCommands', 'ManeuverDestinationVisibility', 'PrimaryTurnSample']
        subprocess.run(compiler + ['-cp', jar, '-d', str(out), *paths,
                                   *[str(mod / (name + '.java')) for name in production]], check=True)
        cls.classpath = str(out) + os.pathsep + jar

    @classmethod
    def tearDownClass(cls):
        cls.temp.cleanup()

    def replay(self, case):
        subprocess.run(['java', '-cp', self.classpath, 'ru.natro.navigation.EquivalentGroupReplay', case], check=True)

    def test_common_output_never_selects_owner_or_newer_timestamp(self):
        self.replay('immutableOutputAndOrdering')

    def test_old_binding_cleared_and_new_unique_proof_can_rebind(self):
        self.replay('bindingReplacementAndUniqueRecovery')

    def test_original_freshness_and_scope(self):
        self.replay('ageAndScope')

    def test_every_owner_and_association_must_still_exist(self):
        for case in ['firstOwnerReplaced', 'secondOwnerReplaced', 'firstStructureChanged', 'secondStructureChanged']:
            with self.subTest(case=case):
                self.replay(case)

    def test_live_payload_cannot_replace_or_extend_frozen_content(self):
        self.replay('livePayloadChanges')

    def test_current_candidate_and_window_required(self):
        self.replay('scopeClearAndCandidateLoss')

    def test_original_native_setter_failure_poison_and_exact_recovery(self):
        self.replay('eachOriginalFailureNeedsMatchingSuccessfulSetter')

    def test_original_native_mutation_and_full_capture_universe_are_fenced(self):
        self.replay('originalDelegateMutationFencesWholeSnapshot')
        self.replay('consumeSourceUniverseIsExact')

    def test_members_are_validated_under_one_atomic_group_snapshot(self):
        self.replay('wholeGroupSnapshotIsAtomic')

    def test_frozen_command_provenance_is_valid_and_immutable(self):
        self.replay('invalidFrozenProvenance')
        self.replay('frozenTimingAcrossHistory')


if __name__ == '__main__':
    unittest.main()
