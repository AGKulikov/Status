"""Isolated HUD 3.9.6 interaction. Usage: python -B replay_light_slots.py /path/to/repo [--route].

Runs unchanged Java placement, sign, and traffic-light lifecycle code extracted via
the repository CI fixtures. Screen coordinates only, no map SDK, log file or GPS input.
A model of six measured light legs and eight assumed lane legs, 200-ms GPU and layout.
The --route switch adds a hypothetical right-hand route via A and B. On-screen visibility
and the actual route are unknown. No changes in the source tree or the device.
"""
import sys
sys.dont_write_bytecode=True
from pathlib import Path
from subprocess import check_call
from inspect import getsource
import ast
from tempfile import TemporaryDirectory
D=Path(__file__).resolve().parent
repo=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path.cwd()
sys.path.insert(0,str(repo/'tools/tests'))
import test_traffic_light_handoff as traffic
import test_hud_factory_placement as hud
src=traffic.SRC
files=hud.recording.TestPrimaryTurnPlacemark.recording_sources()
test=getsource(traffic.TrafficLightHandoffTest.setUpClass)
signatures=ast.literal_eval(test.split('signatures = ')[1].split('        live =')[0])
code=(src/'TrafficLightMapLayer.java').read_text()
live='\n'.join(traffic.method(code,signature) for signature in signatures)+traffic.method(code,'private final Runnable expire')+';'
light=traffic.REPLAY.split(' void applyOriginalYandexViews(')[0]
light=light.replace('implements MapObject','extends MapObject').replace('longitude=37,routeSegmentPosition=.5;', 'routeSegmentPosition=.5; double longitude=37;')
light=light.replace('final Route route=new Route();','').replace('final MapOverlayPlacementCoordinator placementCoordinator=new MapOverlayPlacementCoordinator();','final MapOverlayPlacementCoordinator placementCoordinator;')
light=light.replace('TrafficReplay(){placementCoordinator.attach(new Window(),400,200);','TrafficReplay(MapOverlayPlacementCoordinator c){placementCoordinator=c;')
light+=live+r'''
 static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
 static List<MapOverlayPlacementCoordinator.Footprint> stock(int seconds){
   int w=seconds>=10 ? 107 : 94;
   List<MapOverlayPlacementCoordinator.Footprint> out=new ArrayList<>();
   for(String leg:List.of("TOP_LEFT","TOP_RIGHT","BOTTOM_LEFT","BOTTOM_RIGHT","TOP_CENTER","BOTTOM_CENTER")){
     boolean center=leg.endsWith("CENTER");
     int width=center?w-11:w;
     out.add(new MapOverlayPlacementCoordinator.Footprint(
      leg,width,center?86:67,center?.5f:leg.endsWith("LEFT")?8f/w:1f-8f/w,leg.startsWith("TOP")?0f:center?70f/86:51f/67));
   }
   return out;
 }
 int uploads;
 void applyOriginalYandexViews(List<NavigatorStatePublisher.TrafficLightFrame> values)throws Exception {
    reserveRetainedPlacements();
    for(int i=0;i<values.size();i++){
        Marker m=markers.get(i);
        List<MapOverlayPlacementCoordinator.Footprint> footprints=stock(values.get(i).secondsLeft);
        MapOverlayPlacementCoordinator.Placement selected=reservePlacement(values.get(i),m.placement,footprints);
        applyBalloonIcon(m,values.get(i),new ImageProvider(),new IconStyle());
        uploads++;
        m.placement=selected;m.footprints=footprints;reserveRetainedPlacement(m,SystemClock.now);
    }
 }
 static NavigatorStatePublisher.TrafficLightFrame light(String name,int s,double lat,double lon){
   var f=new NavigatorStatePublisher.TrafficLightFrame(name,s,name.equals("A")?7:9,lat);
   f.longitude=lon;
   return f;
 }
 void seed(List<NavigatorStatePublisher.TrafficLightFrame> values,String... legs)throws Exception{
   update(1,true,SystemClock.now,values);
   collection=((MapFixture)map).collection;
   for(int i=0;i<legs.length;i++){
      var f=values.get(i);
      Marker m=new Marker();markers.add(m);m.sourceLight=f;m.sourceEpoch=routeEpoch;
      m.displayedLight=f;m.displayedEpoch=routeEpoch;m.displayedSampleElapsedMs=SystemClock.now;
      m.footprints=stock(f.secondsLeft);
      m.placement=new MapOverlayPlacementCoordinator.Placement(0,0,legs[i]);
      m.displayedFootprint=selectedFootprint(m);
      Pin p=new Pin();p.visible=true;m.placemark=p;
   }
   renderedStructureFingerprint=structureFingerprint(values);
   renderedVisualFingerprint=visualFingerprint(values);
 }
 void seedPending(String... legs)throws Exception{
   for(int i=0;i<legs.length;i++){
     Marker m=markers.get(i);
     applyBalloonIcon(m,m.sourceLight,new ImageProvider(),new IconStyle());
     m.placement=new MapOverlayPlacementCoordinator.Placement(0,0,legs[i]);
   }
 }
 void ready(){for(Marker m:markers)if(m.pendingPlacemark!=null)((Pin)m.pendingPlacemark).callback.onTaskFinished();main.drain();}
 String state(){
   String out="";
   for(Marker m:markers)out+=" "+m.sourceLight.id+"="+(m.displayedFootprint==null?"-":m.displayedFootprint.legName)+(m.pendingPlacemark==null?"":">"+m.placement.legName);
   return out.trim();
 }
}
'''
# Extract only the HUD fixture and the known screen-space obstacles.
hudsrc=hud.REPLAY.split('    private void frame(')[0]
setup=traffic.method(hud.REPLAY,'private void morningFrame(')
hudsrc+=setup[:setup.index('        p.show(')].replace('morningFrame(', 'setupMorning(')+'}\n'
hudsrc+=traffic.method(hud.REPLAY, 'private void obstacle(')
hudsrc+=r'''
    private final TrafficReplay signals=new TrafficReplay(c);
    NavigatorStatePublisher.LaneGuidanceFrame lane=new NavigatorStatePublisher.LaneGuidanceFrame();
    MapOverlayPlacementCoordinator.Placement lp;
    List<MapOverlayPlacementCoordinator.Footprint> laneChoices(int w,int h,int gap){
      var out=new ArrayList<MapOverlayPlacementCoordinator.Footprint>();
      for(String leg:MapOverlayPlacementCoordinator.placementLegNames()){
        var x=new TurnBalloonLayout(w,h,gap,leg);
        out.add(new MapOverlayPlacementCoordinator.Footprint(leg,x.width,x.height,x.anchorX(),x.anchorY()));
      }
      return out;
    }
    private static Object get(Object o,String field)throws Exception{
      var f=o.getClass().getDeclaredField(field);f.setAccessible(true);return f.get(o);
    }
    String hint()throws Exception {
       RectF b=(RectF)get(c,"lightPreference");
       return b==null?"-":String.format("%.0f/%.0f/%.0f/%.0f",b.left,b.top,b.right,b.bottom);
    }
    String stage()throws Exception{
        return p.presentation()+" "+p.placementReason()+" "+get(p,"stableSince")+" "+hint();
    }
    String text()throws Exception{
       return "sign="+stage()+" lane="+(lp==null?"-":lp.legName)+" signals="+signals.state()+" uploads="+signals.uploads+" check="+p.replacesCard(sample,c);
    }
    void renderLane(boolean showLane,int w,int h,int gap){
        c.clearOwner("lanes");
        if(showLane&&!p.replaces(lane)){
            int passes=lp==null?2:1;
            for(int i=0;i<passes;i++){
                c.clearOwner("lanes");
                lp=c.reserve("lanes","same",lane.latitude,lane.longitude,w,h,true,lane.routeSegmentIndex,
                    lane.routeSegmentPosition,lp,laneChoices(w,h,gap));
            }
        }
        else lp=null;
    }
    record P(double getLatitude,double getLongitude){}
    record Geo(List<P> getPoints){}
    record Route(Geo getGeometry){}
    P pt(float x,float y){return new P(lane.latitude+(y-window.y)/1000d,lane.longitude+(x-window.x)/1000d);}
    void addRoute(float ax,float ay,float bx,float by) throws Exception {
        // Hypothetical right departure curving through A and B. Not read from a GPS log.
        P car=pt(364,144.4f);
        c.updateNavigationState(true,true,2,0,car.getLatitude(),car.getLongitude(),0);
        c.updateRoute(1,new Route(new Geo(List.of(pt(364,180),pt(364,160),car,pt(364,141),pt(363,138),pt(361,133),
            pt(window.x,window.y),pt(ax-4,ay+4),pt(ax+4,ay-4),pt(bx-4,by+4),pt(bx+4,by-4),pt(bx+30,by-25)))));
        if(((List<?>)get(c,"routePoints")).size()!=12)throw new AssertionError("route absent");
    }

    void run(int m,int laneAfter,int w,int h,boolean route)throws Exception {
        int gap=16;
        renderer.allowSideReach=true;
        setupMorning(1000,m,false);
        TrafficReplay.SystemClock.now=1000;
        float ax=m==145?422.4967f:m==121?423.11548f:400.61142f;
        float ay=m==145?67.36022f:m==121?71.494286f:71.15796f;
        float bx=m==145?493.82776f:m==121?495.04724f:453.03082f;
        float by=m==145?25.464983f:m==121?28.764595f:16.698414f;
        if(route)addRoute(ax,ay,bx,by);
        var lights=List.of(TrafficReplay.light("A",86,lane.latitude+(ay-window.y)/1000d,lane.longitude+(ax-window.x)/1000d),
            TrafficReplay.light("B",m==145?11:8,lane.latitude+(by-window.y)/1000d,lane.longitude+(bx-window.x)/1000d));
        signals.seed(lights,m==145?"TOP_RIGHT":m==121?"TOP_CENTER":"TOP_LEFT","TOP_LEFT");
        if(m==121)signals.seedPending("TOP_LEFT","TOP_LEFT");
        System.out.printf("%nmeters=%d laneAt=+%d laneBody=%dx%d syntheticRoute=%b%n",m,200*laneAfter,w,h,route);
        boolean waiting=false;
        int resets=0;
        for(int i=0;i<11;i++){
            int t=1000+200*i;
            setupMorning(t,m,false);
            sample.texture.combined=i>=laneAfter; renderer.height=sample.texture.combined ? 72 : 64;
            TrafficReplay.SystemClock.now=t;
            signals.ready();
            if(map.pin!=null&&!map.pin.visible)map.pin.loaded.onTaskFinished();
            signals.reserveRetainedPlacements();
            p.show(map,sample,100,5f,c,style,()->{});
            p.reserve(c);
            renderLane(i>=laneAfter,w,h,gap);
            signals.relayout();
            if(waiting && (long)get(p,"stableSince")==-1L)resets++;
            waiting="waiting_for_stable_room".equals(p.placementReason());
            System.out.println("+"+(t-1000)+" "+text());
        }
        System.out.printf("result=%s resets=%d signalUploads=%d%n",p.presentation(),resets,signals.uploads);
        if(!route&&m==69){
            boolean shown=w==100&&laneAfter==2;
            if(p.replacesCard(sample,c)!=shown || resets!=(w==76?1:0))throw new AssertionError("unexpected 69m state");
        }
    }
    public static void main(String[] args)throws Exception{
       boolean route=args.length>0&&"--route".equals(args[0]);
       for(int m:new int[]{145,121,69})new HudFactoryPlacement().run(m,0,100,48,route);
       for(int i:new int[]{1,2})new HudFactoryPlacement().run(69,i,100,48,route);
       new HudFactoryPlacement().run(69,3,76,76,route);
    }
}
'''
files['ru.natro.navigation.HudFactoryPlacement']=hudsrc
files={'TrafficReplay':light,**{k.split('.')[-1]:'package '+k.rsplit('.',1)[0]+';\n'+v for k,v in files.items()}}
with TemporaryDirectory(prefix='hud-interaction-') as tmp:
    folder=Path(tmp)
    for k,v in files.items():
        (folder/(k+'.java')).write_text(v)
    production=('ReflectMethods','PrimaryTurnPlacemark','FactoryTurnArtwork','TurnBalloonLayout','MapOverlayPlacementCoordinator','PlacemarkImageBinding')
    check_call(['java','com.sun.tools.javac.Main','-d',str(folder),*[str(src/(k+'.java')) for k in production],*[str(folder/(k+'.java')) for k in files]])
    check_call(['java','-cp',str(folder),'ru.natro.navigation.HudFactoryPlacement',*sys.argv[2:]])
