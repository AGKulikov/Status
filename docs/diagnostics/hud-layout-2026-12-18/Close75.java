// SPDX-License-Identifier: GPL-3.0-or-later
package ru.natro.navigation;
import java.util.*;
/** Input slices starting at an actual first sample of a specified distance, no placement history. */
public class Close75 {
    static Frame freeze(Frame f,int plus,int meters) {
        return new Frame(f.route(), f.family(), f.turn(), f.tick()+plus, true, meters, 0,
            f.direction(), f.lanes(), f.width(), f.height(), f.delay(), f.tip(), f.road(), f.clip(),
            f.fixed(), f.lights(), f.lane(), f.next(), f.alt());
    }
    static boolean hasSign(Result r) {
        for(Pin p:r.pins()) if(p.kind().equals("turn")) return true;
        return false;
    }
    public static void main(String[] args) throws Exception {
        SizeTest.turn=75; SizeTest.light=75;
        System.out.println("route,turn,start,lights,delayTicks,firstMs,firstMeters,anyClear,staticMs,prior21,windowTicks,delayAt400,at400,at600");
        for(int id=1;id<=1000;id++){
            List<Frame> input=World.route(id,true);
            for(int j=0;j<input.size();j++){
                Frame f=SizeTest.scaled(input.get(j));
                int m=f.meters();
                if(m!=9 && m!=10 && m!=15 && m!=18 && (m<19 || m>25)) continue;
                if(j>0 && input.get(j-1).turn()==f.turn() && input.get(j-1).meters()==m) continue;
                if(!Main.inside(f.tip(),f.clip()))continue;
                Baseline move=new Baseline(), stable=new Baseline(), prior=new Baseline();
                int first=-1,dist=-1,clear=0,stationary=-1,seenPrior=0,window=0,delay=-1; String at400="-",at600="-";
                for(int i=j;i<input.size() && input.get(i).turn()==f.turn();i++){
                    Frame step=SizeTest.scaled(input.get(i));Result r=move.step(step);
                    if(step.meters()>=(m>=20 ? 20:10)) window++;
                    if(i-j==2){delay=step.delay();at400=r.reason();}
                    if(i-j==3)at600=r.reason();
                    if(hasSign(r) && first<0){first=step.now()-f.now();dist=step.meters();}
                    for(Pin p:r.pins())if(p.kind().equals("turn") && !Main.conflict(p,step,r.pins()))clear=1;
                }
                if(m<20) prior.step(freeze(f,0,21));
                for(int i=0;i<=8;i++){
                    if(hasSign(stable.step(freeze(f,i,m))) && stationary<0)stationary=i*200;
                    if(m<20 && hasSign(prior.step(freeze(f,i+1,m))))seenPrior++;
                }
                if(m==9 && (first!=-1 || stationary!=-1))throw new AssertionError("new below 10");
                if(m==9 && seenPrior!=0)throw new AssertionError("first entry below limit");
                if((first>=0 && first<400) || (stationary>=0 && stationary<400))throw new AssertionError("instant");
                System.out.println(id+","+f.turn()+","+m+","+f.lights().size()+","+f.delay()+","+first+","+dist+","+clear+","+stationary+","+seenPrior+","+window+","+delay+","+at400+","+at600);
            }
        }
    }
}
