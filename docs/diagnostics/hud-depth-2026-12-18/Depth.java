// SPDX-License-Identifier: GPL-3.0-or-later
package ru.natro.navigation;

import java.util.*;

/** Synthetic HUD only. Distances are measured along the generated road, independent of screen Y. */
final class Depth {
    static final String mode=System.getProperty("depth","fixed");
    static final boolean inset=mode.equals("inset"), fixed=mode.equals("fixed")||inset, flat=mode.equals("scale"), inclined=mode.equals("tilt");
    static final int levels=Integer.getInteger("levels",16);
    static final int promote=Integer.getInteger("protect",0);
    static final int[][] totals=new int[4][16];
    static final Set<String> markers=new TreeSet<>();
    static final int[] routeTicks=new int[1001], routeFits=new int[1001];
    static int level(double d){
        return fixed?0:distanceLevel(d);
    }
    static int distanceLevel(double d){
        double u=Math.min(1, Math.max(0,(d-35-promote)/(190.0-promote)));
        return (int)Math.round(levels*u*u*(3-2*u));
    }
    static double size(int q,String kind){
        double max=switch(kind){case "turn" -> .24; case "lane" -> .20; case "light" -> .16; default -> .22;};
        return 1-max*q/levels;
    }
    static int dim(double px, int q, String kind, boolean vertical){
        double t=(double)q/levels;
        double s=size(q,kind);
        // The lower edge keeps its width. The upper edge recedes, projects narrower and closer.
        if(inclined && vertical) s*=Math.cos(Math.toRadians(38*t))/(1+.17*t);
        int depth=fixed||flat ? 0 : (int)Math.round(t*(vertical?2:3));
        return Math.max(1,(int)Math.round(px*s)+depth);
    }
    static int w(double px,int q,String k){return dim(px,q,k,false);}
    static int h(double px,int q,String k){return dim(px,q,k,true);}
    static Box marker(Box b,double meters){
        markers.add(b.kind());
        int q=level(meters);
        if(q==0)return b;
        float w=w(b.w(),q,"event"), h=h(b.h(),q,"event");
        float top=b.kind().equals("finish")?b.b()-h:b.y()-h/2;
        return new Box(b.kind(),b.x()-w/2,top,b.x()+w/2,top+h);
    }
    // Extra check. The unmodified planner reserves the original envelope. Draw a smaller face
    // within it. Keep the tip of the stem, the attachment edge and the underlying road event.
    static Result paint(Frame f,Result r){
        if(!inset)return r;
        List<Pin> items=new ArrayList<>();
        for(Pin p:r.pins()){
            double d=switch(p.kind()){
                case "turn" -> f.meters();
                case "lane" -> f.meters()-22;
                case "light" -> f.lights().stream().filter(l->l.id()==p.id()).findFirst().orElseThrow().meters();
                default -> throw new AssertionError();
            };
            int q=distanceLevel(d);
            Box b=p.body();
            float ax=Math.clamp(p.point().x(),b.l(),b.r()),ay=Math.clamp(p.point().y(),b.t(),b.b());
            double s=size(q,p.kind());
            float sx=Math.min(1,Math.round(s*b.w())/b.w()), sy=Math.min(1,Math.round(s*b.h())/b.h());
            Box c=q==0?b:new Box(b.kind(), Math.max(b.l(),ax-(ax-b.l())*sx), Math.max(b.t(),ay-(ay-b.t())*sy),
                Math.min(b.r(),ax+(b.r()-ax)*sx), Math.min(b.b(),ay+(b.b()-ay)*sy));
            if(!c.fits(b)) throw new AssertionError();
            items.add(new Pin(p.kind(),p.id(),p.leg(),p.point(),c,p.compact()));
        }
        return new Result(items,r.reason());
    }
    static String box(Box b){
        return "[\""+b.kind()+"\","+b.l()+","+b.t()+","+b.r()+","+b.b()+"]";
    }
    static String pt(Pt p){return "["+p.x()+","+p.y()+"]";}
    static final boolean collect=Boolean.getBoolean("capture");
    static void snapshot(Frame f,Result r,boolean full){
        if(!collect||(f.route()-1)%100>=3||f.tick()%2!=0)return;
        List<String> a=new ArrayList<>(),w=new ArrayList<>(),v=new ArrayList<>(),ls=new ArrayList<>();
        for(Pt x:f.road())a.add(pt(x));
        for(Box b:f.fixed())w.add(box(b));
        for(Pin p:r.pins())v.add("["+box(p.body())+","+pt(p.point())+","+p.id()+","+Main.conflict(p,f,r.pins())+"]");
        for(Light l:f.lights())ls.add("["+l.id()+","+l.seconds()+","+l.meters()+"]");
        System.err.println("["+f.route()+","+f.tick()+","+f.meters()+","+f.direction()+","+f.lanes()+","+full+","+a+","+w+","+v+","+ls+"]");
    }
    static void record(Frame f,Result r,boolean full,boolean clear,int n,boolean goodLane){
        if(!Main.target(f))return;
        snapshot(f,r,full);
        int meters=f.meters(),band=meters<=60?0:meters<=150?1:meters<=245?2:3;
        int[] a=totals[band];
        a[0]++;
        if(clear)a[1]++;
        if(full)a[2]++;
        if(n>0){a[3]++;if(full)a[4]++;if(clear)a[5]++;}
        if(n==2){a[6]++;if(full)a[7]++;}
        if(f.lane()!=null){a[8]++;if(goodLane)a[9]++;}
        a[10]+=n;
        for(Pin p:r.pins())if(p.kind().equals("light")&&!Main.conflict(p,f,r.pins()))a[11]++;
        if(meters<=150){routeTicks[f.route()]++; if(full)routeFits[f.route()]++;}
        if(f.lights().size()>0 && f.lane()!=null){a[12]++;if(full)a[13]++;}
        if(f.lights().size()==0 && f.lane()==null){a[14]++;if(full)a[15]++;}
    }
    static void print(){
        System.err.println(Arrays.deepToString(totals));
        System.err.println(Arrays.toString(routeTicks));
        System.err.println(Arrays.toString(routeFits));
    }
}
