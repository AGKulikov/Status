"""Keep the historical comparison reproducible and verify the actual native-choice path."""
import os
from pathlib import Path
import subprocess
import tempfile
import unittest

from test_direct_guidance_wiring import body
from test_guidance_turn import SDK
from test_route_factory import CONTEXT, DETAIL_SOURCES, NAV, REPLAY as BOUNDARY, ROOT


REPLAY = r"""
public final class RouteProgressReplay {
    enum Action { RIGHT, LEFT, EXIT_RIGHT, UTURN_LEFT, FORK_LEFT, ENTER_ROUNDABOUT, LEAVE_ROUNDABOUT }
    static class At implements RoutePosition {
        final long segment;
        final double offset;
        At(long segment, double offset) { this.segment=segment; this.offset=offset; }
        public Point getPoint() { return new Point(50,30); } // all intersections look alike
        public boolean onRoute(String id) { return "A".equals(id) && segment != -2; }
        public Double distanceTo(RoutePosition to) {
            return to.onRoute("A") ? ((At)to).offset - offset : null;
        }
    }
    static class Turn {
        final At position;
        final Action action;
        Turn(int segment, double at, Action what) { position=new At(segment,at); action=what; }
        public At getPosition(){return position;}
        public Turn getAnnotation(){return this;}
        public Action getAction(){return action;}
    }
    static class Guidance {
        final double distance;
        Guidance(double d){distance=d;}
        public Guidance route(){return this;}
        public String getRouteId(){return "A";}
        public Guidance getNextManeuver(){return this;}
        public double getDistance(){return distance;}
        public Point getPoint(){return new Point(50,30);}
    }

    static long key(Object position) {
        long i=((At)position).segment;
        return i<0?i:(i<<20)|500000;
    }
    static void check(boolean ok,String label) { if(!ok) throw new AssertionError(label); }
    final RouteTurnProgress progress=new RouteTurnProgress();
    final Context context=new Context();
    final RouteFactoryCard producer=new RouteFactoryCard();
    final NavigatorStatePublisher.RouteTurnFrame frame=new NavigatorStatePublisher.RouteTurnFrame();
    long epoch=7;
    int screens, crossings;
    boolean onRoute=true;

    GuidanceTurn select(long ms, int cursor, Turn target, Turn... all) {
        At here=new At(0,cursor);
        List<Turn> current=Arrays.asList(all);
        GuidanceTurn raw=GuidanceTurn.select(new Guidance(here.distanceTo(target.position)),here,current);
        check(raw.manoeuvre==target,"bad SDK fixture "+raw.reason);
        return progress.compare(epoch,ms,onRoute,15000-cursor,here,current,raw,RouteProgressReplay::key);
    }

    void card(long ms, GuidanceTurn chosen, Turn expected, int meters) {
        card(ms, chosen, expected, meters, progress.fixedRowDuringGap());
    }

    void card(long ms, GuidanceTurn chosen, Turn expected, int meters, boolean fixedOnly) {
        check(chosen.manoeuvre==expected && chosen.meters==meters,"wrong or cached maneuver at "+ms);
        frame.routeSegmentIndex=(int)expected.position.segment;
        frame.action=expected.action.name();
        String key="maneuver:7:"+frame.routeSegmentIndex+":500000:"+frame.action;
        String road="road-"+ms;
        String label=meters+" м";
        String raw=producer.update(context,7,key,frame.action,meters,label,road,RouteCardDetails.EMPTY,
                null,new JSONArray(),null,fixedOnly?null:frame,"",ms);
        for(String screen:new String[]{"hud","cluster"}){
            StockManeuverCardState state=StockManeuverCardState.parse(raw,7,true,screen);
            check(state.hasMain() && state.nextRoad.equals(road) && state.distance.equals(label)
                  && state.image.equals("native_"+frame.action.toLowerCase(Locale.ROOT)),screen+" stale "+ms);
            screens++;
        }
        check((producer.sample!=null)==(meters<=800 && !fixedOnly),"800m admission");
        if(meters==800) crossings++;
        if(producer.sample!=null){
            check(producer.sample.maneuverIdentity().equals(key),"map identity");
            check(((FactoryTurnArtwork)producer.sample.texture.provider).meters==meters,"map distance");
        }
    }

    // FIELD 3.8.9, second transition. One early side road at a stationary 21 m
    // must not suppress the explicit U-turn over the next 3377 ms.
    void stationary(){
        Turn a=new Turn(196,100,Action.UTURN_LEFT);
        Turn b=new Turn(234,1050,Action.FORK_LEFT);
        card(0,select(0,79,a,a,b),a,21);
        Turn fresh=new Turn(196,100,Action.UTURN_LEFT);
        card(100,select(100,79,b,b,fresh),fresh,21);
        check(progress.diagnostic().contains("advance_pending"),"early upstream switch");
        for(int dt=0;dt<3377;dt+=100){
            Turn latest=new Turn(196,100,Action.UTURN_LEFT);
            card(229+dt,select(229+dt,79,latest,latest,b),latest,21);
            check(dt==0?progress.diagnostic().contains("advance_cancelled"):progress.diagnostic().isEmpty(),
                    "early proposal cancelled");
        }
        card(3606,select(3606,79,b,b,a),a,21);
        card(3706,select(3706,80,b,b,a),a,20);
        card(3806,select(3806,81,b,b,a),b,969);
        check(progress.diagnostic().contains("advanced"),"three consistent selections");
        card(3906,select(3906,81,a,b,a),a,19);
        check(progress.diagnostic().contains("still_ahead"),"explicit A still ahead");
    }

    // FIELD 3.8.9, first transition. Preserve the observed interval, simulate a moving
    // cursor from 6 m to the crossing band. Rebuild the successor on every sample.
    void moving(){
        Turn a=new Turn(111,100,Action.LEFT);
        Turn b=new Turn(196,1050,Action.UTURN_LEFT);
        card(0,select(0,94,a,a,b),a,6);
        card(100,select(100,94,b,b,a),a,6);
        card(200,select(200,95,b,b,a),b,955);
        check(progress.diagnostic().contains("advanced"),"crossing bypasses confirmation");
        for(int dt=0;dt<797;dt+=100){
            Turn fresh=new Turn(196,1050,Action.UTURN_LEFT);
            int cursor=Math.min(100,95+dt/100);
            GuidanceTurn selected=select(549+dt,cursor,a,a,fresh);
            card(549+dt,selected,fresh,1050-cursor);
            check(selected.nextMeters==100-cursor,"rebuild rivals");
            check(dt==0?progress.diagnostic().contains("reselected"):progress.diagnostic().isEmpty(),
                    "diagnostic on change");
        }
        card(1346,select(1346,100,b,a,b),b,950);
        check(progress.diagnostic().contains("confirmed"),"confirmed");
    }

    void proposalEdges(){
        card(0,select(0,79,old,old,current),old,21);
        card(100,select(100,79,current,old,current),old,21);
        card(500,select(500,79,current,old,current),old,21);
        check(progress.diagnostic().contains("advance_pending"),"gap resets confirmation");
        card(600,select(600,79,current,current),current,721);
        check(progress.diagnostic().contains("advanced"),"no waiting for absent turn");
        card(700,select(700,79,old,old,current),old,21);
        card(800,select(800,79,current,old,current),old,21);
        card(900,select(900,101,current,old,current),current,699);
        check(progress.diagnostic().contains("advanced"),"no waiting after crossing");
        advance();
        At cursor=new At(0,94);
        List<Turn> both=Arrays.asList(old,current);
        GuidanceTurn close=GuidanceTurn.select(new Guidance(5),cursor,both);
        check(close.manoeuvre==old,"near fixture");
        check(progress.compare(7,200,true,14906,cursor,both,close,RouteProgressReplay::key)==close,
                "annotation is still 6 m ahead despite SDK reading 5");
    }

    final Turn old=new Turn(111,100,Action.LEFT), current=new Turn(196,800,Action.UTURN_LEFT);
    void advance(){
        epoch=7;onRoute=true;
        progress.reset();
        check(select(0,90,old,old,current).manoeuvre==old,"old");
        check(select(100,95,current,current,old).manoeuvre==current,"forward U-turn");
    }

    void edges(){
        advance();
        check(select(200,95,old,old).manoeuvre==old,"never preserve a missing candidate");
        advance();
        check(select(200,95,old,old,current,new Turn(196,800,Action.UTURN_LEFT)).manoeuvre==old,"ambiguous");
        advance();
        check(select(200,95,old,old,new Turn(196,800,Action.RIGHT)).manoeuvre==old,"changed action");
        advance();
        check(select(200,95,old,old,current,new Turn(130,190,Action.LEFT)).manoeuvre==old,"intermediate");
        advance();
        check(select(200,95,old,old,current,new Turn(-1,500,Action.LEFT)).manoeuvre==old,"unresolved");
        advance();
        check(select(200,95,old,old,current,new Turn(-2,500,Action.LEFT)).manoeuvre==current,"foreign ignored");
        advance();
        check(select(200,95,old,old,new Turn(196,900,Action.UTURN_LEFT)).manoeuvre==old,"jump");
        advance();
        check(select(200,95,old,old,new Turn(196,700,Action.UTURN_LEFT)).manoeuvre==old,"offset changed");
        advance();
        check(select(200,82,old,old,current).manoeuvre==old,"reversing on same route");
        advance();
        Turn wrong=new Turn(111,100,Action.RIGHT);
        check(select(200,95,wrong,wrong,current).manoeuvre==wrong,"same segment new action");
        advance();
        Turn loop=new Turn(265,900,Action.LEFT);
        check(select(200,95,loop,loop,current,old).manoeuvre==loop,"same action new segment");
        advance();
        epoch++;
        check(select(200,95,old,current,old).manoeuvre==old,"reroute");
        advance();
        onRoute=false;
        check(select(200,95,old,current,old).manoeuvre==old,"route lost");
        onRoute=true;
        check(select(300,95,old,current,old).manoeuvre==old,"return to route");
        advance();
        check(select(1600,95,old,current,old).manoeuvre==old,"gap");
        advance();
        check(select(99,95,old,current,old).manoeuvre==old,"clock reset");
        advance();
        for(int i=1;i<=4;i++) check(select(100+i*1000,95,old,old,current).manoeuvre==current,"bounded");
        check(select(4101,95,old,old,current).manoeuvre==old,"timeout");
        advance();
        GuidanceTurn invalid=GuidanceTurn.select(null,null,null);
        check(progress.compare(7,200,true,10,null,null,invalid,RouteProgressReplay::key)==invalid,"no hold");
        check(select(250,95,old,current,old).manoeuvre==old,"invalidated source");
        advance();
        Turn tight=new Turn(300,860,Action.RIGHT);
        check(select(300,795,current,current,tight).manoeuvre==current,"approach");
        check(select(400,795,tight,current,tight).manoeuvre==tight,"linked turn");
        check(select(500,796,current,current,tight).manoeuvre==tight,"fresh successor");
        check(select(600,785,current,current,tight).manoeuvre==current,"back up");
    }

    final Turn uturn=new Turn(65,100,Action.UTURN_LEFT), exit=new Turn(91,274,Action.EXIT_RIGHT);
    void pastUturn(){
        progress.reset();
        select(0,98,uturn,uturn,exit);
        card(100,select(100,100,exit,uturn,exit),exit,174);
        for(int i=1;i<=11;i++) select(100+i*100,100+i,exit,exit);
    }

    // 3.9.1 08:25:04.697–07.319. Timing and turn distances from the log.
    // Intermediate cursor samples and annotation availability are synthetic.
    void rewind(){
        pastUturn();
        for(int dt=0;dt<1459;dt+=100){
            Turn live=new Turn(91,274,Action.EXIT_RIGHT);
            int m=83+dt/200;
            card(1287+dt,select(1287+dt,m,uturn,uturn,live),live,274-m);
            if(dt==0) check(progress.diagnostic().contains("rewind_corrected")
                    && progress.diagnostic().contains("reverse_m=28"),"28 m one-step rewind");
        }
        card(2746,select(2746,110,exit,exit),exit,164);
        check(progress.diagnostic().contains("confirmed"),"exit restored");
        pastUturn();
        card(1287,select(1287,83,exit,exit),exit,191);
        card(1387,select(1387,83,uturn,uturn,exit),exit,191);
        check(progress.diagnostic().contains("rewind_corrected"),"delayed SDK choice");
        pastUturn();
        for(int dt=0;dt<1600;dt+=100)
            check(select(1287+dt,83,uturn,uturn,exit).manoeuvre==exit,"bounded rewind");
        card(2887,select(2887,83,uturn,uturn,exit),uturn,17);
        pastUturn();
        card(1287,select(1287,83,uturn,uturn),uturn,17);
        pastUturn();
        card(1287,select(1287,83,uturn,uturn,exit,new Turn(80,165,Action.LEFT)),uturn,17);
        pastUturn();
        card(1287,select(1287,83,uturn,uturn,new Turn(91,290,Action.EXIT_RIGHT)),uturn,17);
        pastUturn();
        card(1500,select(1500,83,uturn,uturn,exit),uturn,17);
        pastUturn();
        card(1287,select(1287,74,uturn,uturn,exit),uturn,26);
        pastUturn();
        for(int i=1;i<=6;i++) select(1200+100*i,111-4*i,exit,exit);
        card(1900,select(1900,83,uturn,uturn,exit),uturn,17);
    }

    GuidanceTurn off(long ms, int m, Turn next, double separation, String status, boolean fallback) {
        At here=new At(0,m);
        List<Turn> events=Collections.singletonList(next);
        GuidanceTurn raw=fallback?GuidanceTurn.fallback(here,events,next):
                GuidanceTurn.select(new Guidance(here.distanceTo(next.position)),here,events);
        return progress.compare(epoch,ms,false,15000-m,here,events,raw,RouteProgressReplay::key,
                               status,separation);
    }

    void statusGaps(){
        String gap="NOT_ON_ROUTE";
        Turn right=new Turn(172,1027,Action.RIGHT);
        select(0,100,right,right);
        for(int dt=0;dt<=1400;dt+=100){
            Turn live=new Turn(172,1027,Action.RIGHT);
            int m=102+dt/10;
            GuidanceTurn chosen=off(100+dt,m,live,6,gap,false);
            check(progress.fixedRowDuringGap(),"fixed only");
            card(100+dt,chosen,live,1027-m);
        }
        off(1600,243,right,6,gap,false);
        check(!progress.fixedRowDuringGap(),"cannot extend gap");
        check(progress.diagnostic().contains("reason=timeout"),"diagnose timeout");
        card(1700,select(1700,244,right,right),right,783);
        for(int i=0;i<10;i++){
            progress.reset();
            select(0,100,right,right);
            if(i==0) epoch++;
            Turn next=i==1?new Turn(172,1027,Action.LEFT):i==2?new Turn(173,1027,Action.RIGHT):
                      i==3?new Turn(172,1100,Action.RIGHT):right;
            off(i==4?251:100,i==5?98:101,next,i==6?Double.NaN:i==7?15:4,
                    i==8?"ROUTE_LOST":gap,i==9);
            if(i==5) off(200,94,right,4,gap,false);
            check(!progress.fixedRowDuringGap(),"unverified gap "+i);
            off(300,102,right,4,gap,false);
            check(!progress.fixedRowDuringGap(),"cannot restart without on-route");
        }
        select(400,100,right,right);
        for(int i=1;i<=3;i++) off(400+100*i,100,right,0,gap,false);
        check(!progress.fixedRowDuringGap(),"stalled route progress");
        check(progress.diagnostic().contains("reason=stalled"),"diagnose frozen route progress");
        select(800,998,right,right);
        off(900,999,right,0,gap,false);
        check(!progress.fixedRowDuringGap(),"near crossing");
        select(1000,100,right,right);
        off(1100,101,new Turn(172,1031,Action.RIGHT),0,gap,false);
        off(1200,102,new Turn(172,1035,Action.RIGHT),0,gap,false);
        check(!progress.fixedRowDuringGap(),"reject cumulative target drift");
        select(1300,100,right,right);
        At here=new At(0,101);
        List<Turn> events=Arrays.asList(right,exit);
        GuidanceTurn raw=GuidanceTurn.select(new Guidance(926),here,events);
        progress.compare(epoch,1400,false,14899,here,events,raw,RouteProgressReplay::key,gap,5);
        check(!progress.fixedRowDuringGap(),"another maneuver before target");
    }

    // 3.9.3, 08:17:58.371. The SDK picked RIGHT at 927 m. At +731 ms the
    // same selection was confirmed at 921 m, then rejected at +811 ms.
    // The status gap lasted 1,352 ms. Intermediate cursor values are synthetic.
    final Turn right393 = new Turn(188, 1027, Action.RIGHT);
    void approach393() {
        select(0,100,right393,right393);
        select(150,102,right393,right393);
        select(300,103,right393,right393);
        select(425,105,right393,right393);
        select(525,106,right393,right393);
        select(635,106,right393,right393);
    }
    void shortGap393() {
        approach393();
        for (int dt=0;dt<1352;dt+=(dt==0?80:100)) {
            Turn live=new Turn(188,1027,Action.RIGHT);
            int m=106+dt/150;
            GuidanceTurn chosen=off(731+dt,m,live,3,"NOT_ON_ROUTE",false);
            check(progress.fixedRowDuringGap(),"premature loss after "+dt+" ms: "+progress.diagnostic());
            if(dt==0) check(progress.diagnostic().contains("progress_age_ms=206")
                       && progress.diagnostic().contains("separation_dm=30"),"first gap evidence");
            card(731+dt,chosen,live,1027-m);
        }
        card(2083,select(2083,115,right393,right393),right393,912);
        check(!progress.fixedRowDuringGap(),"normal route resumed");
        check(progress.diagnostic().contains("status_gap_returned")
              && progress.diagnostic().contains("gap_ms=1352"),"duration of same-turn gap");
    }

    GuidanceTurn fractional(long now,double cursor){
        At here=new At(0,cursor);
        List<Turn> events=Collections.singletonList(right393);
        GuidanceTurn raw=GuidanceTurn.select(new Guidance(Math.round(here.distanceTo(right393.position))),
                                             here,events);
        return progress.compare(epoch,now,false,15000d-cursor,here,events,raw,RouteProgressReplay::key,
                               "NOT_ON_ROUTE",4d);
    }

    void fractionalProgress(){
        // The route advances at 1.25 m/s. Neither rounded label changes every sample.
        select(0,100,right393,right393);
        for(int i=1;i<=15;i++){
            double cursor=100+i*0.125;
            GuidanceTurn live=fractional(i*100,cursor);
            check(progress.fixedRowDuringGap(),"fractional progress "+i);
            card(i*100,live,right393,(int)Math.round(1027-cursor));
        }
        fractional(1600,102);
        check(!progress.fixedRowDuringGap() && progress.diagnostic().contains("reason=timeout"),
              "fresh fractional samples cannot extend deadline");

        progress.reset();
        select(0,100,right393,right393);
        // Despite alternating integer labels the real cursor only jitters by two centimetres.
        fractional(100,100.51);
        fractional(200,100.49);
        fractional(300,100.51);
        fractional(400,100.49);
        check(!progress.fixedRowDuringGap() && progress.diagnostic().contains("reason=stalled"),
              "rounded jitter cannot prove motion");
    }

    void lostRoute393(){
        // 08:14:08 — reject an apparent match at the crossing. Subsequent route
        // loss and replacement must never reattach the old turn.
        select(0,1023,right393,right393);
        off(100,1024,right393,0,"NOT_ON_ROUTE",false);
        check(!progress.fixedRowDuringGap() && progress.diagnostic().contains("reason=junction"),
              "no extrapolation at the junction");
        off(3169,1025,right393,0,"ROUTE_LOST",false);
        check(!progress.fixedRowDuringGap(),"lost route");
        epoch++;
        Turn rerouted=new Turn(81,1234,Action.UTURN_LEFT);
        off(3362,1026,rerouted,0,"NOT_ON_ROUTE",false);
        check(!progress.fixedRowDuringGap(),"wait for the new route");
        check(select(3687,1027,rerouted,rerouted).manoeuvre==rerouted,"fresh U-turn");
    }

    void movingGapGuards(){
        for(int i=0;i<9;i++){
            progress.reset();
            approach393();
            off(731,106,right393,3,"NOT_ON_ROUTE",false);
            check(progress.fixedRowDuringGap(),"initial match");
            if(i==0) {
                off(981,106,right393,3,"NOT_ON_ROUTE",false);
                check(progress.fixedRowDuringGap(),"entry budget edge");
                off(982,106,right393,3,"NOT_ON_ROUTE",false);
                check(progress.diagnostic().contains("reason=stalled")
                      && progress.diagnostic().contains("progress_age_ms=457")
                      && progress.diagnostic().contains("gap_ms=251"),"frozen after moving");
            } else {
                if(i==1) epoch++;
                Turn t=i==2?new Turn(188,1027,Action.LEFT):i==3?new Turn(189,1027,Action.RIGHT):right393;
                off(i==4?982:811,107,t,i==5?10.01:3,i==6?"ROUTE_LOST":i==7?"UNKNOWN":"NOT_ON_ROUTE",i==8);
            }
            check(!progress.fixedRowDuringGap(),"unsafe continuation "+i);
            off(1000,108,right393,0,"NOT_ON_ROUTE",false);
            check(!progress.fixedRowDuringGap(),"rejected gap must not restart "+i);
        }
        progress.reset();
        approach393();
        off(776,106,right393,3,"NOT_ON_ROUTE",false);
        check(!progress.fixedRowDuringGap(),"stale before first match");
    }

    // The SDK's distance to the selected turn and RoutePosition.distanceToFinish()
    // come from different calls. Simulate asynchronous progress in either source.
    GuidanceTurn gap395(long now, double cursor, Turn live, double distance, double separation) {
        At here=new At(0,cursor);
        List<Turn> events=Collections.singletonList(live);
        GuidanceTurn raw=GuidanceTurn.select(new Guidance(distance),here,events);
        return progress.compare(epoch,now,false,15000d-cursor,here,events,raw,RouteProgressReplay::key,
                               "NOT_ON_ROUTE",separation);
    }

    void approach395() {
        progress.reset();
        for(int m=100;m<108;m++) select((m-100)*110,m,right393,right393);
        select(849,108,right393,right393);
        off(900,108,right393,7.3,"NOT_ON_ROUTE",false);
        check(progress.fixedRowDuringGap() && progress.diagnostic().contains("progress_age_ms=51")
              && progress.diagnostic().contains("separation_dm=73"),"3.9.5 gap entry");
    }

    // 08:23:14.545 advanced to RIGHT in 927 m. At +900 ms the same turn
    // was 919 m away. At +1159 ms progress age was 310 ms. Raw intermediate
    // distances and all readings after the rejection are simulated.
    void shortGap395() {
        approach395();
        off(1040,108,right393,8,"NOT_ON_ROUTE",false);
        Turn live=new Turn(188,1027,Action.RIGHT);
        GuidanceTurn current=gap395(1159,108,live,917,8.8);
        check(progress.fixedRowDuringGap(),"independent turn progress at +259 ms: "+progress.diagnostic());
        check(progress.diagnostic().contains("status_gap_turn_progress")
              && progress.diagnostic().contains("progress_age_ms=310")
              && progress.diagnostic().contains("gap_ms=259")
              && progress.diagnostic().contains("separation_dm=88"),"independent proof diagnostic");
        card(1159,current,live,917);
        for(int dt=359;dt<1440;dt+=100){
            int m=108+dt/120;
            live=new Turn(188,1027,Action.RIGHT);
            current=gap395(900+dt,m,live,1027-m,7);
            check(progress.fixedRowDuringGap(),"same-turn loss after "+dt);
            card(900+dt,current,live,1027-m);
        }
        card(2340,select(2340,120,right393,right393),right393,907);
        check(progress.diagnostic().contains("status_gap_returned")
              && progress.diagnostic().contains("gap_ms=1440"),"same-turn return");
    }

    void reject395(String reason, long at, int cursor, Turn turn, double distance, double separation) {
        approach395();
        off(1040,108,right393,8,"NOT_ON_ROUTE",false);
        gap395(at,cursor,turn,distance,separation);
        check(!progress.fixedRowDuringGap(),reason);
    }

    void gap395Guards() {
        reject395("different segment",1159,108,new Turn(189,1027,Action.RIGHT),917,8.8);
        reject395("different action",1159,108,new Turn(188,1027,Action.LEFT),917,8.8);
        reject395("frozen",1159,108,right393,919,8.8);
        reject395("jitter",1159,108,right393,918.99,8.8);
        reject395("further away",1159,108,right393,920,8.8);
        reject395("disagrees with cursor",1159,108,right393,912,8.8);
        reject395("missed sample",1291,108,right393,917,8.8);
        reject395("backtracking",1159,107,right393,917,8.8);
        reject395("too far off route",1159,108,right393,917,10.01);
        approach395();
        gap395(1040,108,right393,918,8);
        epoch++;
        gap395(1159,108,right393,917,8.8);
        check(!progress.fixedRowDuringGap(),"route changed");
        progress.reset();
        select(849,108,right393,right393);
        gap395(900,108,right393,919,7.3);
        gap395(1040,108,right393,918,8);
        gap395(1159,108,right393,917,8.8);
        check(!progress.fixedRowDuringGap(),"no confirmed travel before stall");
        approach395();
        gap395(1040,108,right393,917,8);
        gap395(1159,108,right393,917,8.8);
        check(progress.fixedRowDuringGap(),"recent turn progress");
        gap395(1291,108,right393,917,8.8);
        check(!progress.fixedRowDuringGap() && progress.diagnostic().contains("reason=stalled"),
              "unchanged turn cannot renew progress");
        approach395();
        gap395(1040,108,right393,917,8);
        gap395(1159,108,right393,918,8.8);
        check(!progress.fixedRowDuringGap(),"turn distance reversed");
        // Only distance advances. The 1.5 s absolute deadline remains decisive.
        approach395();
        for (int i=1;i<=8;i++) {
            gap395(900+i*200,108,right393,919-i*0.6,8);
            check(progress.fixedRowDuringGap()==(i<8),"independent proof absolute limit "+i);
        }
        check(progress.diagnostic().contains("reason=timeout"),"independent deadline diagnostic");

        // 08:19:11.584. A match at a junction with a 9.8 m separation
        // cannot justify an instruction after loss and route replacement.
        progress.reset();
        select(0,995,right393,right393);
        select(100,996,right393,right393);
        gap395(200,997,right393,29,9.8);
        check(!progress.fixedRowDuringGap() && progress.diagnostic().contains("reason=junction"),
              "do not cross a junction on a distance-only change");
        off(2682,999,right393,0,"ROUTE_LOST",false);
        check(!progress.fixedRowDuringGap(),"lost route must stay empty");
        epoch++;
        Turn rerouted=new Turn(81,1234,Action.UTURN_LEFT);
        gap395(3072,1000,rerouted,234,2);
        check(!progress.fixedRowDuringGap(),"wait for confirmed reroute");
        check(select(3350,1001,rerouted,rerouted).manoeuvre==rerouted,"accept confirmed new route");
    }

    // Reproduce the field timing, with synthetic directed distances and fresh
    // objects. The gap can bridge only while the original target remains ahead.
    void junction397(){
        Turn left=new Turn(373,100,Action.LEFT);
        select(0,88,left,left);
        select(100,89,left,left);
        for(int dt=0;dt<=600;dt+=100){
            Turn live=new Turn(373,100,Action.LEFT);
            int m=90+dt/100;
            GuidanceTurn chosen=off(200+dt,m,live,4.3,"NOT_ON_ROUTE",false);
            check(progress.fixedRowDuringGap(),"613ms gap "+dt+" "+progress.diagnostic());
            if(dt==0) check(progress.diagnostic().contains("status_gap_junction"),"tight evidence");
            card(200+dt,chosen,live,100-m);
        }
        card(813,select(813,96,left,left),left,4);
        check(progress.diagnostic().contains("gap_ms=613"),"first gap time");
        select(913,97,left,left);
        for(int dt=0;dt<=300;dt+=100){
            int m=97+dt/150;
            GuidanceTurn chosen=off(959+dt,m,left,5.4,"NOT_ON_ROUTE",false);
            check(progress.fixedRowDuringGap(),"320ms gap "+dt+" "+progress.diagnostic());
            card(959+dt,chosen,left,100-m);
        }
        Turn right=new Turn(410,115,Action.RIGHT);
        card(1279,select(1279,100,right,left,right),right,15);
        check(!progress.fixedRowDuringGap(),"immediate next maneuver, no stale left");
    }

    void junction397Guards(){
        Turn left=new Turn(373,100,Action.LEFT);
        for(int i=0;i<14;i++){
            progress.reset();
            select(0,80,left,left);
            select(100,i==0?80:81,left,left);
            if(i==1) epoch++;
            Turn target=i==2?new Turn(373,100,Action.RIGHT):i==3?new Turn(374,100,Action.LEFT):left;
            int m=i==4?80:i==5?100:82;
            At here=new At(i==6?373:i==7?-1:0,m);
            List<Turn> events=Collections.singletonList(target);
            if(i==13) events=Arrays.asList(left,new Turn(374,105.3,Action.RIGHT));
            GuidanceTurn raw=GuidanceTurn.select(new Guidance(100-m+(i==8?-1.5:0)),here,events);
            check(raw.manoeuvre==target,"explicit match "+i);
            // Simulate a rival arriving between reads of the annotation list.
            if(i==9) events=Arrays.asList(left,new Turn(374,104,Action.RIGHT));
            progress.compare(epoch,200,false,15000-m,here,events,raw,RouteProgressReplay::key,
                            "NOT_ON_ROUTE",i==10?6.01:4.3);
            if(i==11 || i==12){
                check(progress.fixedRowDuringGap(),"valid entry "+i);
                for(int dt=100;dt<=(i==11?300:700);dt+=100)
                    off(200+dt,i==11?82:82+dt/100,left,4.3,"NOT_ON_ROUTE",false);
                if(i==12) off(950,90,left,4.3,"NOT_ON_ROUTE",false);
                check(progress.diagnostic().contains(i==11?"reason=stalled":"reason=junction_timeout"),
                      "bounded gap "+i);
            }
            if(i==13) check(progress.diagnostic().contains("reason=junction_rival"),"rounded rival");
            check(!progress.fixedRowDuringGap(),"reject crossing "+i);
            off(1000,92,left,4.3,"NOT_ON_ROUTE",false);
            check(!progress.fixedRowDuringGap(),"no restart without confirmation "+i);
        }
    }

    void final397(){
        Turn left=new Turn(414,100,Action.LEFT);
        Turn right=new Turn(417,139,Action.RIGHT);
        for(int i=0;i<5;i++){
            progress.reset();
            select(0,98,left,left,right);
            select(100,100,right,left,right);
            card(200,select(200,100,left,left,right),right,39);
            check(progress.diagnostic().contains("reselected"),"correct #414");
            GuidanceTurn chosen=off(300,i==1||i==2?100:101,i==1?left:right,
                                    i==3?10.5:4,"NOT_ON_ROUTE",false);
            if(i==0 || i==4){
                check(progress.fixedRowDuringGap() && progress.diagnostic().contains("status_gap_reconfirmed"),
                      "fresh SDK confirmation of #417 "+progress.diagnostic());
                card(300,chosen,right,38);
                if(i==4) off(400,102,right,7,"NOT_ON_ROUTE",false);
                else off(400,102,right,4,"ROUTE_FINISHED",false);
            } else {
                check(progress.diagnostic().contains("previous_segment=417")
                      && progress.diagnostic().contains("correcting=true"),"diagnose #417 "+i);
            }
            check(!progress.fixedRowDuringGap(),"drop unconfirmed final maneuver "+i);
            off(3706,102,right,4,"NOT_ON_ROUTE",false);
            check(!progress.fixedRowDuringGap(),"no 3406ms hold to finish");
        }
    }

    final GuidanceDecision live=new GuidanceDecision();

    GuidanceTurn nativeChoice(long at, double here, Turn target, Turn... all){
        At cursor=new At(0,here);
        GuidanceTurn raw=GuidanceTurn.select(new Guidance(cursor.distanceTo(target.position)),cursor,
                                             Arrays.asList(all));
        check(raw.manoeuvre==target,"fixture not unique");
        check(live.accept(epoch,at,true,"ON_ROUTE",raw,id(target),15000-here,Double.NaN,"",""),
                "no UI required");
        check(!live.fixedOnly(),"on route must retain placement input");
        card(at,raw,target,(int)Math.round(raw.meters),false);
        return raw;
    }

    String id(Turn t){
        return "maneuver:"+epoch+":"+t.position.segment+":500000:"+t.action;
    }

    void noReselection(){
        nativeChoice(0,79,old,old,current);
        check(nativeChoice(100,79,current,old,current).meters==721,"721 must not become 21");
        nativeChoice(200,100,current,old,current);
        check(nativeChoice(300,100,old,current,old).meters==0,"0 must not become 700");
        nativeChoice(400,98,uturn,uturn,exit);
        nativeChoice(500,100,exit,uturn,exit);
        for(int i=1;i<=11;i++)nativeChoice(500+i*100,100+i,exit,exit);
        check(nativeChoice(1687,83,uturn,uturn,exit).meters==17,"17 must not become 191");
        Turn left=new Turn(414,100,Action.LEFT), right=new Turn(417,139,Action.RIGHT);
        nativeChoice(1700,98,left,left,right);
        nativeChoice(1800,100,right,left,right);
        nativeChoice(1900,100,left,left,right);
        nativeChoice(1957,100,right,left,right);
        long start=2000;
        for(int meters:new int[]{21,39,335}){
            Turn b=new Turn(417,100+meters,Action.RIGHT);
            nativeChoice(start,100,b,left,b);
            nativeChoice(start+100,100,left,left,b);
            nativeChoice(start+200,100,b,left,b);
            start+=300;
        }
    }

    boolean gap(long at, double remaining, int meters, double separation, String command, Turn target){
        At here=new At(0,target.position.offset-meters);
        GuidanceTurn raw=GuidanceTurn.select(new Guidance(meters),here,Collections.singletonList(target));
        boolean accepted=live.accept(epoch,at,false,"NOT_ON_ROUTE",raw,id(target),remaining,separation,
                                      command,"native_right");
        check(accepted==live.fixedOnly(),"only fixed row can survive status loss");
        if(accepted)card(at,raw,target,meters,true);
        return accepted;
    }

    String command(long at,int revision,int meters) {
        return "{'schema':1,'routeEpoch':7,'visible':true,'generation':8,'source':'fixed_command',"
                +"'package':'ru.yandex.yandexnavi','sourceCommandRevision':"+revision
                +",'sourceUpdatedAtElapsedMs':"+at+",'main':{'distance':'"+meters
                +"','unit':'m','image':'native_right'}}";
    }

    void status399(){
        // Reconstruct measured distances/times. The +7 m change in remaining route is synthetic.
        Turn t=new Turn(179,3500,Action.RIGHT);
        for(int age:new int[]{29160,536}){
            int d=age==536?566:2023;
            double here=3500-d, remaining=15000-here;
            live.reset();
            for(int i=0;i<age;i+=100)nativeChoice(i,here,t,t);
            check(!gap(age,remaining+7,d,2.2,"",t),"offset jump");
            check(!gap(age+100,remaining+7,d,2.2,"",t),"unchanged values");
            check(gap(age+200,remaining+6,d-1,2.2,"",t),"reconfirm after progress");
        }
        live.reset();
        nativeChoice(0,2933,t,t);
        nativeChoice(100,2934,t,t);
        check(gap(207,12066,566,2.4,"",t),"first sample");
        check(!gap(517,12066,566,2.4,"",t),"stalled");
        check(gap(617,12065,565,2.4,"",t),"progress after stalled");
        for(int i=717;i<19617;i+=100) {
            boolean shown=gap(i,12065,565,2.4,command(200,1,565),t);
            if(i>=917)check(!shown,"polling never re-arms the row");
        }
        String fresh=command(19610,2,565);
        check(gap(19617,12065,565,2.4,fresh,t),"fresh SDK and presenter without ON_ROUTE");
        check(!gap(19917,12065,565,2.4,fresh,t),"stale full command");
        check(!gap(20017,12065,565,2.4,command(20010,2,565),t),"restamped revision");
        check(!gap(20117,12065,565,2.4,command(20110,3,525),t),"other distance");
        check(!gap(20217,12065,565,2.4,command(20210,4,565).replace("native_right","native_left"),t),
              "other arrow");
        check(!gap(20317,12065,565,2.4,command(20310,5,565).replace("Epoch':7","Epoch':6"),t),
              "other epoch");
        check(!gap(20417,12065,565,2.4,command(20418,6,565),t),"future command");
        check(!gap(20517,12065,565,10.1,command(20510,7,565),t),"far off route");
        check(!gap(20617,12065,0,2.4,command(20610,8,0),t),"crossing");
        check(!gap(20717,12065,15,6.1,command(20710,9,15),t),"junction separation");
        check(!gap(20817,12065,565,2.4,"bad",t),"malformed");
        GuidanceTurn missing=GuidanceTurn.select(null,null,null);
        check(!live.accept(epoch,20917,false,"ROUTE_LOST",missing,"",0,0,"",""),"lost");
        check(!gap(21017,12065,565,2.4,command(21010,10,565),t),"cannot restore after loss");
        nativeChoice(21117,2935,t,t);
        check(!live.accept(epoch,21217,true,"ON_ROUTE",missing,"",0,0,"",""),"no native choice");
        epoch++;
        check(!gap(21317,12064,564,2.4,command(21310,11,564),t),"no inheritance on reroute");
    }

    void freshEvidence(){
        Turn right=new Turn(179,3500,Action.RIGHT);
        nativeChoice(0,2933,right,right);
        nativeChoice(100,2934,right,right);
        check(gap(200,12066,566,2.4,"",right),"gap entry");
        check(gap(400,12066,565,2.4,"",right),"independent distance advances");
        for(int i=0;i<5;i++){
            check(!gap(500+i*200,12066,566,2.4,"",right),"distance grew");
            check(!gap(600+i*200,12066,565,2.4,"",right),"do not rearm on jitter");
        }
        check(gap(1500,12065,564,2.4,"",right),"new low from fresh matched turn");
        String other=command(1590,14,564);
        check(!gap(1600,12065,564,12,other,right),"invalid sample");
        check(!gap(1700,12065,564,2.4,other,right),"cannot reuse invalid sample's command");
        check(gap(1800,12065,564,2.4,command(1790,15,564),right),"new confirmation");
        check(!gap(1900,12065,564,2.4,command(1790,15,564).replace("generation':8","generation':9"),
                   right),"other owner requires a new command");
        check(!gap(2000,12065,564,2.4,command(1790,15,564),right),"no owner resurrection");
        Turn close=new Turn(322,100,Action.LEFT);
        At here=new At(0,83);
        GuidanceTurn divergent=GuidanceTurn.select(new Guidance(15),here,Collections.singletonList(close));
        check("matched".equals(divergent.reason) && divergent.directedMeters==17,"junction fixture");
        check(!live.accept(epoch,2100,false,"NOT_ON_ROUTE",divergent,id(close),11999,3,
                            command(2099,16,15),"native_right"),"directed distance conflicts near junction");
        GuidanceTurn fallback=GuidanceTurn.fallback(here,Collections.singletonList(close),close);
        check(!live.accept(epoch,2200,true,"ON_ROUTE",fallback,id(close),11999,3,"",""),
               "never publish the comparison's nearest annotation");
        check(!live.accept(epoch,2300,false,"ROUTE_FINISHED",fallback,id(close),0,3,"",""),
                "finish");
        check(!gap(2400,12065,564,2.4,command(2390,17,564),right),"no resurrection after finish");
    }

    void lost(long at,Turn target,int meters,int remaining,boolean callback) {
        if(callback)live.routeLost();
        At cursor=new At(0,target.position.offset-meters);
        GuidanceTurn raw=GuidanceTurn.select(new Guidance(meters),cursor,Collections.singletonList(target));
        check(!live.accept(epoch,at,false,"ROUTE_LOST",raw,id(target),remaining,3,"","")
                && !live.fixedOnly(),"real route loss must clear the current row");
    }

    void routeLoss401() {
        // 16:22:02.532 to 16:22:04.155. The two endpoint distances came from
        // the trace. Intermediate progress and separation are simulated.
        Turn t=new Turn(178,14427,Action.RIGHT);
        nativeChoice(0,13400,t,t);
        nativeChoice(100,13401,t,t);
        lost(200,t,1026,1599,true);
        check(!gap(277,1599,1026,3,command(260,1,1026),t),"do not hold pre-loss values");
        for(int i=1;i<=14;i++){
            check(gap(277+i*100,1599-i,1026-i,3,"",new Turn(178,14427,Action.RIGHT)),
                    "new coherent measurements "+i);
            check("reconfirmed_after_loss".equals(live.reason()),"wrong gap evidence");
        }
        nativeChoice(1761,13416,t,t);
        // 16:21:33.305. Old 1185 m was replaced by a 12 m turn on
        // another route. No presenter, even a fresh one, can bridge epochs.
        nativeChoice(2000,13242,t,t);
        lost(2100,t,1185,1758,false);
        check(!gap(2200,1758,1185,3,"",t),"frozen old distance");
        epoch++;
        Turn replacement=new Turn(1,13023,Action.RIGHT);
        check(!gap(3150,1989,12,3,command(3140,2,12),replacement),"await confirmed new route");
        nativeChoice(3250,13011,replacement,replacement);
        At cursor=new At(0,13242);
        GuidanceTurn stale=GuidanceTurn.select(new Guidance(1185),cursor,Collections.singletonList(t));
        check(!live.accept(epoch-1,3300,true,"ON_ROUTE",stale,"maneuver:7:178:500000:RIGHT",
                1758,3,"",""),"late old epoch with newer arrival");
        nativeChoice(3350,13012,replacement,replacement);
        check(!live.accept(epoch,3400,false,"ROUTE_FINISHED",stale,id(t),1758,3,"",""),"finish");
        check(!gap(3500,1987,10,3,"",replacement),"no restart after finish");
        check(!live.accept(epoch,3600,true,"ON_ROUTE",stale,id(t),1758,3,"",""),
                "stale on-route wrapper cannot reactivate a finished epoch");
        epoch++;
        nativeChoice(3700,13012,replacement,replacement);
        live.routeFinished(epoch);
        check(!live.accept(epoch,3800,true,"ON_ROUTE",stale,id(t),1758,3,"",""),
                "finish callback fences same epoch even before status changes");
    }

    void routeLossGuards401() {
        Turn t=new Turn(178,14427,Action.RIGHT);
        nativeChoice(0,13400,t,t);
        live.routeLost(); // A callback can jump directly to NOT_ON_ROUTE.
        check(!gap(100,1599,1026,3,"",t),"baseline only");
        check(!gap(200,1599,1025,3,"",t),"distance alone cannot recover after loss");
        check(gap(300,1597,1024,3,"",t),"fixed row re-proven");
        check(!gap(551,1597,1024,3,command(540,1,1024),t),"expired, no polling or presenter extension");
        check(!gap(650,1596,1023,12,"",t),"too far from progress point");
        check(!gap(750,1595,1022,3,"",t),"require new baseline after invalid data");
        check(gap(850,1594,1021,3,"",t),"valid progress after invalid data");
        check(!gap(950,1593,1020,3,"",new Turn(179,14427,Action.RIGHT)),"different segment");
        check(!gap(1050,1592,1019,3,"",t) && !gap(1150,1591,1018,3,"",t),
                "no resurrection after a target change");
        nativeChoice(1250,14405,t,t);
        lost(1350,t,21,594,true);
        check(!gap(1450,593,20,3,"",t) && !gap(1550,592,19,3,"",t),
                "no speculative arrow at a junction");
    }

    void recovery403() {
        Turn t=new Turn(178,14427,Action.RIGHT);
        // Repeat the recorded loss at 9 m. Simulated times and the replacement
        // target prove that even an identical fresh-looking arrow cannot cross epochs.
        GuidanceTurn prior=nativeChoice(0,14417,t,t);
        nativeChoice(100,14418,t,t);
        check(!gap(200,582,9,15.7,"",t) && live.reason().equals("position"),"junction offset");
        live.routeLost();
        check(!gap(16100,582,9,3,command(16099,1,9),t),"no replay at a lost junction");
        check(!gap(16200,582,9,3,"",new Turn(179,14427,Action.RIGHT)),"changed target");
        check(!live.accept(epoch,100,true,"ON_ROUTE",prior,id(t),583,3,"",""),
                "old timestamp cannot restore previous target");
        check(!live.accept(epoch-1,16300,true,"ON_ROUTE",prior,id(t),583,3,"",""),
                "old epoch cannot restore previous target");
        check(!gap(16400,582,9,3,"",t),"no target");
        check(!live.accept(epoch,100,true,"ON_ROUTE",prior,id(t),583,3,"",""),
                "timestamp fence survives an empty target");
        nativeChoice(16500,14310,t,t);
        nativeChoice(16600,14311,t,t);
        check(gap(16700,689,116,3,"",t) && live.progressAgeMs(16700)==100,"new baseline");
        check(!gap(16950,689,116,3,"",t) && live.progressAgeMs(16950)==350,"stalled");
        String wrong=command(16990,2,116).replace("'schema':1","'schema':1,'maneuverIdentity':'maneuver:7:179:500000:RIGHT'");
        check(!gap(17000,689,116,3,wrong,t),"other turn with identical distance and image");
        check(gap(17100,689,116,3,command(17090,3,116),t),"fresh command reauthorizes fixed row");
        check(!gap(17200,689,116,12,"",t) && live.progressAgeMs(17200)==-1,"separation invalidates proof");
    }

    boolean rounded(long at, Turn target, double directed, double remaining, boolean on) {
        At here = new At(0,target.position.offset-directed);
        GuidanceTurn raw=GuidanceTurn.select(new Guidance(Math.round(directed)),here,
                Collections.singletonList(target));
        boolean accepted=live.accept(epoch,at,on,on?"ON_ROUTE":"NOT_ON_ROUTE",raw,id(target),
                remaining,3,"","");
        if(accepted) {
            check(on != live.fixedOnly(), "status gap may only supply the fixed row");
            card(at,raw,target,(int)Math.round(directed),!on);
        }
        return accepted;
    }

    void rounded406(){
        Turn t = new Turn(11,1000,Action.RIGHT);
        check(rounded(0,t,388.4,3587.4,true),"baseline");
        check(rounded(100,t,387.8,3586.8,false),"two coherent fresh distances, one rounded metre");
        check(rounded(350,t,387.8,3586.8,false),"exact deadline");
        check(!rounded(351,t,387.8,3586.8,false),"poll cannot extend");
        check(!rounded(450,t,388.4,3587.4,false),"rewind");
        check(!rounded(550,t,387.8,3586.8,false),"jitter is not new evidence");
        live.reset();
        rounded(0,t,388.4,3587.4,true);
        check(!rounded(100,t,387.8,3587.4,false),"only one measurement advanced");
        check(!rounded(200,t,387.8,3586.2,false),"different amounts of progress");
        live.reset();
        rounded(0,t,20.4,66.4,true);
        check(!rounded(100,t,19.8,65.8,false),"near junction still requires explicit progress");
        live.reset();
        rounded(0,t,388.4,3587.4,true);
        live.routeLost();
        check(!rounded(100,t,388.4,3587.4,false) && !rounded(200,t,387.8,3586.8,false),
                "route loss still needs all three measurements");
        live.reset();
        rounded(0,t,388.4,3587.4,true);
        check(!rounded(251,t,387.8,3586.8,false),"stale baseline");
        live.reset();
        rounded(0,t,388.4,3587.4,true);
        check(!rounded(100,new Turn(12,1000,Action.RIGHT),387.8,3586.8,false),"new segment");
        live.reset();
        rounded(0,t,388.4,3587.4,true);
        epoch++;
        check(!rounded(100,t,387.8,3586.8,false),"no carry into new epoch");
    }

    void drive(){
        int[] ends={2680,2740,4520,4640,7980,9000,9150,12450,12510,15000};
        Action[] actions={Action.LEFT, Action.RIGHT, Action.ENTER_ROUNDABOUT, Action.LEAVE_ROUNDABOUT,
                Action.UTURN_LEFT,Action.ENTER_ROUNDABOUT, Action.LEAVE_ROUNDABOUT,Action.FORK_LEFT,
                Action.LEFT,Action.RIGHT};
        int start=0;
        long ms=100;
        for(int i=0;i<ends.length;i++){
            Turn next=new Turn(5+i,ends[i],actions[i]);
            for(int m=start;m<=ends[i];m++){
                nativeChoice(ms,m,next,next);
                ms+=100;
            }
            start=ends[i];
        }
        check(screens==30020&&crossings==6,"route coverage");
    }

    public static void main(String[] args) {
        new RouteProgressReplay().stationary();
        new RouteProgressReplay().moving();
        new RouteProgressReplay().proposalEdges();
        new RouteProgressReplay().edges();
        new RouteProgressReplay().rewind();
        new RouteProgressReplay().statusGaps();
        new RouteProgressReplay().shortGap393();
        new RouteProgressReplay().fractionalProgress();
        new RouteProgressReplay().lostRoute393();
        new RouteProgressReplay().movingGapGuards();
        new RouteProgressReplay().shortGap395();
        new RouteProgressReplay().gap395Guards();
        new RouteProgressReplay().junction397();
        new RouteProgressReplay().junction397Guards();
        new RouteProgressReplay().final397();
        new RouteProgressReplay().noReselection();
        new RouteProgressReplay().status399();
        new RouteProgressReplay().freshEvidence();
        new RouteProgressReplay().routeLoss401();
        new RouteProgressReplay().routeLossGuards401();
        new RouteProgressReplay().recovery403();
        new RouteProgressReplay().rounded406();
        new RouteProgressReplay().drive();
    }
}
"""


class RouteTurnProgressTest(unittest.TestCase):
    def test_crossings_and_15km(self):
        publisher = 'NavigatorStatePublisher.java'
        frame = body(publisher, 'private JSONObject buildSnapshot(')
        self.assertNotIn('GuidanceTurn.fallback(', frame)
        self.assertNotIn('turn = comparison.', frame)
        self.assertLess(frame.index('GuidanceTurn.select('), frame.index('readManoeuvre(turn)'))
        self.assertLess(frame.index('readManoeuvre(turn)'), frame.index('comparison.compare('))
        self.assertIn('decision.reset();', body(publisher, 'private void resetCardSources('))
        self.assertIn('liveRouteSeparation(frame)', frame)
        self.assertIn('decision.accept(routeEpoch, at, onRoute, routeStatus, turn,', frame)
        self.assertIn('Manoeuvre manoeuvre = accepted ? candidate : Manoeuvre.EMPTY;', frame)
        self.assertIn('int remainingDistance = nonNegativeInt(remainingMeters);', frame)
        card = body(publisher, 'private String routeCard(')
        self.assertIn('onRoute ? anchor : null', card)
        self.assertIn('onRoute ? lane : null', card)
        jar = os.environ.get('JSON_JAR', '')
        if not Path(jar).is_file():
            raise unittest.SkipTest('Set JSON_JAR to the org.json dependency')
        with tempfile.TemporaryDirectory() as work:
            folder = Path(work)
            sources = list(DETAIL_SOURCES)
            for qualified, declaration in SDK.items():
                package, name = qualified.rsplit('.', 1)
                path = folder / (name + '.java')
                path.write_text(f'package {package};\n{declaration}', encoding='utf-8')
                sources.append(path)
            replay = folder / 'RouteProgressReplay.java'
            boundary = BOUNDARY.split('public class RouteFactoryReplay')[0]
            imports = ('import com.yandex.mapkit.geometry.Point;\n'
                       'import com.yandex.mapkit.navigation.RoutePosition;\nimport java.util.*;\n')
            replay.write_text(boundary.replace('class NavigatorStatePublisher {',
                                               imports + 'class NavigatorStatePublisher {') + REPLAY)
            (folder/'Context.java').write_text(CONTEXT)
            subprocess.run(['java', 'com.sun.tools.javac.Main', '-source', '8', '-target', '8',
                            '-Xlint:-options', '-d', folder, '-cp', jar, *sources, replay,
                            NAV/'GuidanceDecision.java', NAV/'TurnCommandDistance.java',
                            folder/'Context.java', NAV/'RouteTurnProgress.java', NAV/'RouteFactoryCard.java',
                            NAV/'PrimaryTurnSample.java', NAV/'FactoryTurnArtwork.java',
                            ROOT/'app/src/main/java/dezz/status/widget/navigation/StockManeuverCardState.java'],
                           check=True, timeout=30)
            subprocess.run(['java', '-Xmx192m', '-cp', work + os.pathsep + jar,
                            'ru.natro.navigation.RouteProgressReplay'], check=True, timeout=60)


if __name__ == '__main__':
    unittest.main()
