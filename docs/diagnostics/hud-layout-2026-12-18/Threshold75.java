// SPDX-License-Identifier: GPL-3.0-or-later
package ru.natro.navigation;
import java.util.*;
/** Match each route and projection to itself. Vary only the initial distance and the scale. */
public class Threshold75 {
    public static void main(String[] args) throws Exception {
        System.out.println("route,turn,scale,initial,firstMs,firstMeters,second");
        for(int id=1;id<=1000;id++){
            List<Frame> a=World.route(id,true);
            for(int j=0;j+1<a.size();j++){
                Frame first=a.get(j),next=a.get(j+1);
                if(first.meters()!=20 || next.turn()!=first.turn() || next.meters()>=20 || !Main.inside(first.tip(),first.clip()))continue;
                if(j>0 && a.get(j-1).turn()==first.turn() && a.get(j-1).meters()==20)continue;
                for(int[] sc: new int[][]{{75,75},{80,80},{95,60}}){
                    SizeTest.turn=sc[0]; SizeTest.light=sc[1];
                    for(int m:new int[]{19,20}){
                        Baseline cold=new Baseline();int ms=-1,dist=-1;
                        for(int i=j;i<a.size() && first.turn()==a.get(i).turn();i++){
                            Frame f=SizeTest.scaled(a.get(i));
                            if(i==j)f=new Frame(f.route(), f.family(), f.turn(), f.tick(), true, m, f.speed(),
                                f.direction(), f.lanes(), f.width(), f.height(), f.delay(), f.tip(), f.road(), f.clip(),
                                f.fixed(), f.lights(), f.lane(), f.next(), f.alt());
                            Result r=cold.step(f);
                            if(Close75.hasSign(r)){ms=f.now()-first.now();dist=f.meters();break;}
                        }
                        System.out.println(id+","+first.turn()+","+sc[0]+"/"+sc[1]+","+m+","+ms+","+dist+","+next.meters());
                    }
                }
            }
        }
    }
}
