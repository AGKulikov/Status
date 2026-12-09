"""Reproduce source boundaries, not the car trip or native compact-mode selection."""
import os,sys,pathlib,argparse
repo=pathlib.Path(__file__).resolve().parents[3]
parser=argparse.ArgumentParser(description=__doc__)
parser.add_argument('--json-jar',default=os.environ.get('JSON_JAR',''))
args=parser.parse_args()
if not pathlib.Path(args.json_jar).is_file():
 parser.error('Supply org.json JAR with --json-jar or JSON_JAR')
sys.path.insert(0,str(repo/'tools/tests'))
os.environ['JSON_JAR']=str(pathlib.Path(args.json_jar).resolve())
import test_turn_card_source_integration as fixture
key='ru/natro/navigation/TurnCardIntegrationReplay.java'
methods=r'''
 void combinedWithoutArrowBinds()throws Exception {
  nativeView=wrapped.createLaneAndManeuverBalloonView(false);
  nativeView.setItems(Arrays.asList(new CommandsReplay.Lane(),new CommandsReplay.Lane()));
  nativeView.setDistance("100","м");nativeView.createTexture();
  StockTurnTextures.Texture captured=StockTurnTextures.forWindow(window).get(0);
  check(!captured.card.isEmpty(),"combined native payload valid without image setter");
  paint(target,captured);poll();complete();PrimaryTurnSample proof=poll();
  check(proof!=null&&!source(proof).isEmpty(),"combined no-arrow primary card accepted after exact proof");
  System.out.println("combined_without_arrow PASS: pixel proof -> primary binding");
 }
 void laneSiteProofBoundary()throws Exception {
  nativeView=wrapped.createLaneAndManeuverBalloonView(false);
  nativeView.setItems(Arrays.asList(new CommandsReplay.Lane(),new CommandsReplay.Lane()));
  nativeView.setDistance("100","м");nativeView.createTexture();
  StockTurnTextures.Texture captured=StockTurnTextures.forWindow(window).get(0);paint(target,captured);
  turns=Collections.emptyList();LaneGuidanceFrame lane=new LaneGuidanceFrame();
  lane.id="test_lane";lane.latitude=target.latitude;lane.longitude=target.longitude;lane.routeSegmentIndex=11;
  observer.observe(map,window,epoch,turns,lane,frame);complete();
  PrimaryTurnSample proof=observer.observe(map,window,epoch,turns,lane,frame);
  check(proof!=null&&proof.turn.action.equals("LANE_SITE")&&!proof.texture.card.isEmpty(),"real observer confirms complete lane-site candidate");
  check(source(proof).isEmpty(),"LANE_SITE identity cannot impersonate actual RIGHT maneuver");
  String diagnostic=StockTurnTextures.diagnostic(SystemClock.now);
  check(diagnostic.contains("AWAITING_FIRST_PROOF")&&diagnostic.contains("invalid_payload=false"),"ambiguous reason hides exact identity predicate");
  System.out.println("lane_site_identity_boundary PASS: matched complete payload, primary rejected; "+diagnostic);
 }
 void emptyPayloadProofBoundary()throws Exception {
  nativeView.setManeuverImage(new ResourceId("context_ra_turn_right"));
  nativeView.setNextRoadName("Test road");nativeView.createTexture();
  StockTurnTextures.Texture captured=StockTurnTextures.forWindow(window).get(0);paint(target,captured);
  check(captured.card.isEmpty(),"no distance setter leaves empty frozen payload");
  poll();complete();PrimaryTurnSample proof=poll();
  check(proof!=null&&proof.maneuverIdentity().equals(identity),"pixels confirmed against exact current maneuver");
  check(source(proof).isEmpty(),"empty captured payload cannot bind");
  String diagnostic=StockTurnTextures.diagnostic(SystemClock.now);
  check(diagnostic.contains("AWAITING_FIRST_PROOF")&&diagnostic.contains("invalid_payload=false"),"prebinding payload failure not reported by bound-payload flag");
  System.out.println("empty_payload_boundary PASS: matched exact identity, primary rejected; "+diagnostic);
 }
'''
methods += r'''
 void compactCurrentBitmapBinds()throws Exception {
  factory.single.compact=true;prepareHistory();poll();complete();PrimaryTurnSample proof=poll();
  check(proof!=null&&proof.texture.bitmap.w==16&&proof.texture.bitmap.h==12&&!source(proof).isEmpty(),"native compact bitmap can create current primary binding");
  System.out.println("compact_native_bitmap PASS: 16x12 native texture -> exact pixels -> primary binding");
 }
 void scaledGpuImageDoesNotMatchUnscaledTexture()throws Exception {
  prepareHistory();Arrays.fill(screen.pixels,0);Bitmap b=old.bitmap;
  int x=(int)target.longitude,y=(int)target.latitude;
  for(int row=0;row<b.h/2;row++)for(int col=0;col<b.w/2;col++)
   screen.pixels[(y+row)*screen.w+x+col]=b.pixels[(row*2)*b.w+col*2];
  poll();complete();PrimaryTurnSample proof=poll();
  check(proof==null&&source(null).isEmpty(),"half-size GPU image cannot prove original32x24 texture");
  System.out.println("gpu_scale_boundary PASS: 32x24 native texture vs16x12 GPU image -> no proof");
 }
'''
native='ru/yandex/yandexnavi/ui/guidance/context/ManeuverBalloonViewImpl.java'
fixture.SOURCES[native]=fixture.SOURCES[native].replace(' public String distance=', ' public boolean compact; public String distance=')
fixture.SOURCES[native]=fixture.SOURCES[native].replace('new android.graphics.Bitmap(32,24)', 'new android.graphics.Bitmap(compact?16:32,compact?12:24)')
fixture.SOURCES[native]=fixture.SOURCES[native].replace('for(int y=3;y<21;y++)for(int x=3;x<29;x++)if(random.nextBoolean())p.image.pixels[y*32+x]', 'for(int y=3;y<p.image.h-3;y++)for(int x=3;x<p.image.w-3;x++)if(random.nextBoolean())p.image.pixels[y*p.image.w+x]')
fixture.SOURCES[key]=fixture.SOURCES[key].replace(' public static void main(',methods+' public static void main(')
cls=fixture.TurnCardSourceIntegrationTest
cls.setUpClass()
try:
 obj=cls()
 for case in ('initialLagAndLiveCard','combinedWithoutArrowBinds','laneSiteProofBoundary','emptyPayloadProofBoundary','compactCurrentBitmapBinds','scaledGpuImageDoesNotMatchUnscaledTexture'):
  obj.replay(case)
 print('6/6 source-boundary scenarios PASS; native/platform fixtures, not field reproduction')
finally:cls.tearDownClass()
