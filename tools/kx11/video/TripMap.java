// SPDX-License-Identifier: GPL-3.0-or-later
// Original synthetic city. Coordinates in metres, never read from a user's journey.
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import static java.lang.Math.*;

final class TripMap {
    final double[][] line;
    final int[] turns;
    final BufferedImage[] city = new BufferedImage[2];
    final Path2D track = new Path2D.Double();
    final String[] streets = {"Лесная улица","Северный проспект","улица Маяковского","Садовая улица","Речной проезд","Набережная"};
    static final int ORIGIN_X=1100, ORIGIN_Y=2590;
    static final Color WHITE=Color.WHITE;
    static void style(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }
    static Color c(int hex){return new Color(hex);}
    static void stroke(Graphics2D g,Shape p,int color,float w) {
        g.setColor(c(color)); g.setStroke(new BasicStroke(w,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.draw(p);
    }
    static double[][] read(Path path)throws Exception{
        return Files.readAllLines(path).stream().map(row->Arrays.stream(row.split(","))
                .mapToDouble(Double::parseDouble).toArray()).toArray(double[][]::new);
    }
    TripMap(Path folder)throws Exception{
        line=read(folder.resolve("path.csv"));
        turns=Arrays.stream(read(folder.resolve("turns.csv"))).mapToInt(r->(int)r[0]).toArray();
        if(line.length!=5001||turns[turns.length-1]!=5000)throw new IOException("route");
        track.moveTo(0,0);
        for(double[] point:line)track.lineTo(point[0],point[1]);
        for(int mode=0;mode<2;mode++)city[mode]=makeCity(mode==1);
    }
    static int[] streets(int... main){
        ArrayList<Integer> coords = new ArrayList<>();
        for(int i=1;i<main.length;i++){
            int delta=main[i]-main[i-1],n=max(1,round(delta/146f));
            for(int j=0;j<n;j++)coords.add(main[i-1]+Math.round((float)delta*j/n));
        }
        coords.add(main[main.length-1]);
        return coords.stream().mapToInt(Integer::intValue).toArray();
    }
    BufferedImage makeCity(boolean dark) {
        BufferedImage map=new BufferedImage(5150,3700,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=map.createGraphics();style(g);
        g.setColor(c(dark?0x142133:0xe8eceb));g.fillRect(0,0,5150,3700);
        g.translate(ORIGIN_X,ORIGIN_Y);
        int[] xs=streets(-1200,0,1114,1977,4100), ys=streets(-2700,-1521,-837,1150);
        Random rng=new Random(802);
        for(int i=0;i<xs.length-1;i++)for(int j=0;j<ys.length-1;j++){
            int l=xs[i]+9,t=ys[j]+9,w=xs[i+1]-l-9,h=ys[j+1]-t-9;
            if(rng.nextInt(6)==0) {
                g.setColor(c(dark?0x123d3e:0xb6ddba));g.fillRoundRect(l,t,w,h,19,19);
                g.setColor(c(dark?0x1a4b45:0x9bceaa));
                for(int k=0;k<55;k++)g.fillOval(l+4+rng.nextInt(w-21),t+4+rng.nextInt(h-20),13,13);
                stroke(g,new Line2D.Float(l+5,t+h-5,l+w-5,t+5),dark?0x285351:0xd4eacb,3);
            } else {
                int n=2+rng.nextInt(3);
                for(int a=0;a<n;a++)for(int b=0;b<3;b++){
                    if(rng.nextInt(6)==0)continue;
                    g.setColor(c(dark?(rng.nextBoolean()?0x1c2c40:0x223347):(rng.nextBoolean()?0xd0d9df:0xd7dfe2)));
                    int x=l+a*w/n+3,y=t+b*h/3+3,bw=w/n-7,bh=h/3-7;
                    g.fillRoundRect(x,y,bw,bh,4,4);
                    g.setColor(c(dark?0x18273b:0xe6ebee));
                    if(rng.nextBoolean())g.fillRect(x+6,y+6,bw-12,bh-12);
                }
            }
        }
        Path2D river=new Path2D.Double();
        river.moveTo(60,-2700); river.curveTo(770,-2000,100,-900,680,-525);
        river.curveTo(1400,-28,2200,-910,4020,-501);
        stroke(g,river,dark?0x153c4a:0xaedac9,131);
        stroke(g,river,dark?0x0b4564:0x8dcff0,97);
        for(int tier=0;tier<2;tier++)for(int axis=0;axis<2;axis++){
            int[] coordinates=axis==0?xs:ys;
            for(int i=0;i<coordinates.length;i++){
                if(tier==0 && i%3==0 || tier==1 && i%3!=0)continue;
                int n=coordinates[i]; Shape road=axis==0?new Line2D.Float(n,-2700,n,1150):new Line2D.Float(-1150,n,4100,n);
                float width=tier==0?7:15;
                stroke(g,road,dark?0x142537:0xc7d0d7,width+2);
                stroke(g,road,dark?(tier==0?0x314156:0x42536a):0xffffff,width);
            }
        }
        stroke(g,track,dark?0x0a1627:0xadc0d3,33);
        stroke(g,track,dark?0x42536a:0xffffff,30);
        g.dispose();
        return map;
    }
    static void pointer(Graphics2D g,double angle,float size){
        Graphics2D b=(Graphics2D)g.create();b.rotate(angle); b.scale(size/28,size/28);
        Path2D p=new Path2D.Float();p.moveTo(0,-28);p.lineTo(21,22);p.lineTo(0,14);p.lineTo(-21,22);p.closePath();
        stroke(b,p,0x123259,7);stroke(b,p,0xffffff,4); b.setColor(c(0xff922e));b.fill(p);
        b.setColor(c(0xffb754));p.reset();p.moveTo(0,-28);p.lineTo(0,14);p.lineTo(-21,22);p.closePath();b.fill(p); b.dispose();
    }
    void draw(Graphics2D base,int x,int y,int w,int h,int mode,double metres,int remaining,int direction,int speed){
        Graphics2D g=(Graphics2D)base.create(x,y,w,h);style(g);
        boolean dark=mode!=0;
        double zoom=mode==0?0.99:mode==1?0.86:0.71;
        int centerX=w/2, centerY=(int)(h*(mode==0?.65:.68));
        int s=(int)round(metres),ahead=min(5000,s+60),behind=max(0,s-60);
        double angle=atan2(line[ahead][1]-line[behind][1],line[ahead][0]-line[behind][0]);
        double dx=line[s][0],dy=line[s][1];
        if(s<5000) {dx+=(metres-s)*(line[s+1][0]-dx); dy+=(metres-s)*(line[s+1][1]-dy);}
        Graphics2D m=(Graphics2D)g.create();
        m.translate(centerX,centerY); m.rotate(-PI/2-angle); m.scale(zoom,zoom); m.translate(-dx,-dy);
        m.drawImage(city[dark?1:0],-ORIGIN_X,-ORIGIN_Y,null);
        int start=max(0,s-760), end=min(5000,s+900);
        Path2D rest=new Path2D.Double(),done=new Path2D.Double();
        done.moveTo(line[start][0],line[start][1]);
        for(int i=start;i<=s;i+=2)done.lineTo(line[i][0],line[i][1]);
        rest.moveTo(dx,dy);
        for(int i=s;i<=end;i+=2)rest.lineTo(line[i][0],line[i][1]);
        stroke(m,done,dark?0x697d8a:0x91a4bc,11);
        float width=mode==2?12:17;
        stroke(m,rest,dark?0x062e44:0x1c59ab,width+5);
        stroke(m,rest,dark?0x36ddc2:0x3384f8,width);
        for(int i=((s+34)/100+1)*100;i<end;i+=100){
            Graphics2D tri=(Graphics2D)m.create();
            tri.translate(line[i][0],line[i][1]);tri.rotate(line[i][2]);
            Path2D arrow=new Path2D.Double();arrow.moveTo(-3,-4);arrow.lineTo(2,0);arrow.lineTo(-3,4);
            stroke(tri,arrow,0xffffff,2.4f);tri.dispose();
        }
        if(end==5000){
            m.setColor(c(0xffffff));m.fill(new Ellipse2D.Double(line[5000][0]-19,line[5000][1]-19,38,38));
            m.setColor(c(0xe74c42));m.fill(new Ellipse2D.Double(line[5000][0]-15,line[5000][1]-15,30,30));
            m.setColor(WHITE);m.fill(new Ellipse2D.Double(line[5000][0]-6,line[5000][1]-6,12,12));
        }
        m.dispose();
        Graphics2D car=(Graphics2D)g.create(); car.translate(centerX,centerY);
        pointer(car,line[s][2]-angle,mode==0?23:mode==1?21:15);car.dispose();
        if(mode==0){
            int idx=0;while(idx<5&&metres>=turns[idx])idx++;
            String caption=direction==2?"До финиша":direction==1?"Направо":"Налево";
            g.setColor(c(0x123356));g.fillRoundRect(12,12,198,75,23,23);
            Trip.text(g,caption,28,40,20,0xbcd5f5,false);
            Trip.text(g,remaining+" м",27,75,32,0xffffff,true);
            String road=streets[idx];
            int rw=Trip.width(g,road,18,true)+35;
            g.setColor(c(0xffffff));g.fillRoundRect((w-rw)/2,h-40,rw,33,16,16);
            Trip.center(g,road,w/2,h-17,18,0x203a51,true);
            g.setColor(c(0x102d4c));g.fillOval(w-82,13,68,68);
            Trip.center(g,""+speed,w-48,57,30,0xffffff,true);
        }
        g.dispose();
    }
}
