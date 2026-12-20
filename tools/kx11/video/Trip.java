// SPDX-License-Identifier: GPL-3.0-or-later
// Four screen playback of CI frames. Synthetic trip and boot sequence, not an OEM boot trace.
import java.io.*;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.nio.file.*;
import javax.imageio.ImageIO;
import java.util.Locale;
import static java.lang.Math.*;

public final class Trip {
    static final int W=1920, H=1080, FPS=24, BOOT=144, TAIL=72;
    static final int INK=0xf1f6fa, SOFT=0x9fb1c3, AQUA=0x46e3c7;
    static final Font[] fonts = {font(false),font(true)};
    final Path folder;
    final TripMap map;
    final double[][] rows;
    final BufferedImage frame=new BufferedImage(W,H,BufferedImage.TYPE_3BYTE_BGR);
    final BufferedImage shell;
    BufferedImage main,pass;
    int homeTick=-1;
    BufferedImage dim,hud;
    int loaded=-1;
    static Font font(boolean bold) {
        String path=System.getenv("KX11_FONT_DIR");
        if(path!=null)try{
            return Font.createFont(Font.TRUETYPE_FONT,new File(path,bold?"Inter_700Bold.ttf":"Inter_400Regular.ttf"));
        } catch(Exception e){throw new IllegalStateException(e);}
        return new Font("SansSerif",bold?Font.BOLD:Font.PLAIN,1);
    }
    static void text(Graphics2D g,String t,int x,int y,int size,int col,boolean bold) {
        g.setFont(fonts[bold?1:0].deriveFont((float)size));g.setColor(new Color(col));g.drawString(t,x,y);
    }
    static int width(Graphics2D g,String t,int size,boolean bold) {
        return g.getFontMetrics(fonts[bold?1:0].deriveFont((float)size)).stringWidth(t);
    }
    static void center(Graphics2D g,String t,int x,int y,int size,int col,boolean bold) {
        text(g,t,x-width(g,t,size,bold)/2,y,size,col,bold);
    }
    static void right(Graphics2D g,String t,int x,int y,int size,int col,boolean bold) {
        text(g,t,x-width(g,t,size,bold),y,size,col,bold);
    }
    static void box(Graphics2D g,int x,int y,int w,int h,int radius,int color) {
        g.setColor(new Color(color));g.fillRoundRect(x,y,w,h,radius*2,radius*2);
    }
    static String clock(double seconds) {
        int n=(int)seconds;
        return String.format(Locale.ROOT,"%02d:%02d",n/60,n%60);
    }
    static String km(double m){
        return String.format(Locale.ROOT,"%.2f",m/1000.).replace('.',',');
    }
    BufferedImage load(String filename)throws IOException{
        BufferedImage image=ImageIO.read(folder.resolve(filename).toFile());
        if(image==null)throw new IOException(filename);
        return image;
    }
    Trip(Path src)throws Exception{
        folder=src;map=new TripMap(src);
        rows=TripMap.read(src.resolve("route.csv"));
        shell=load("main-shell.png");
        if(rows.length!=256 || rows[255][1]!=5000)throw new IOException("incomplete trip");
    }
    static Graphics2D panel(Graphics2D g,int x,int y,int w,int h,String label,String info,boolean active){
        g.setColor(new Color(active?AQUA:0x455363));g.fillOval(x+2,y-31,11,11);
        text(g,label,x+25,y-16,26,INK,true);
        right(g,info,x+w-2,y-16,20,SOFT,false);
        box(g,x-2,y-2,w+4,h+4,17,0x2a3d4c);
        box(g,x,y,w,h,15,0x010406);
        Graphics2D p=(Graphics2D)g.create(x,y,w,h);
        p.clip(new RoundRectangle2D.Float(0,0,w,h,30,30));
        return p;
    }
    void render(int n)throws Exception{
        double time=n/(double)FPS, movie=(n-BOOT)/4.;
        double pos=min(rows.length-1,max(0,movie));
        int k=(int)floor(pos),id=(int)round(pos);
        int speed=(int)rows[id][2],remaining=(int)rows[id][3],direction=(int)rows[id][4];
        double distance=rows[k][1]+(pos-k)*(rows[min(k+1,255)][1]-rows[k][1]);
        int tick=(int)(pos*4/30)*10;
        if(tick!=homeTick){
            String suffix=tick==0?".png":"-"+tick+".png";
            main=load("main"+suffix); pass=load("passenger"+suffix); homeTick=tick;
        }
        if(loaded!=id){dim=load("dim/"+id+".png");hud=load("hud/"+id+".png");loaded=id;}
        Graphics2D g=frame.createGraphics();TripMap.style(g);
        g.setPaint(new GradientPaint(0,0,new Color(0x111e2a),0,1080,new Color(0x081019)));
        g.fillRect(0,0,W,H);
        for(int i=0;i<3;i++)box(g,40+i*10,44-i*7,6,15+i*7,2,AQUA);
        text(g,"Natro",81,60,42,INK,true);
        text(g,"KX11",218,58,31,SOFT,false);
        box(g,318,22,226,46,12,0x1d3340);
        center(g,"СТЕНД   /   4.0.4",431,53,21,AQUA,true);
        boolean finished=pos>=255, released=n>=BOOT, online=time>=4.7;
        String phase=time<1.2?"Включение питания":time<2.3?"Запуск Natro":time<3.2?"Загрузка рабочих столов":
            time<4.0?"Запуск приборки":time<4.7?"Подключение HUD":time<6.?"Маршрут построен":finished?"Финиш":"Тестовая поездка";
        center(g,phase,960,57,30,INK,true);
        right(g,"Тестовая карта",1735,55,24,SOFT,false);
        box(g,1761,20,119,47,12,0x193c40);center(g,"×8",1820,54,28,AQUA,true);
        box(g,40,85,1840,2,0,0x273747);
        // Preserve each panel's pixel aspect. The instrument area and HUD are crops of display 2.
        Graphics2D cluster=panel(g,40,144,904,339,"Приборная панель","1920 × 720",time>=3.2);
        if(time>=3.2){
            if(online)map.draw(cluster,113,19,678,301,1,distance,remaining,direction,speed);
            cluster.drawImage(dim,0,0,904,339,null);
        }
        cluster.dispose();
        Graphics2D center=panel(g,976,144,904,370,"Главный экран","1760 × 720",time>=1.2);
        if(time>=1.2)center.drawImage(time<2.3?shell:main,0,0,904,370,null);
        if(online){
            Graphics2D window=(Graphics2D)center.create();
            window.clip(new RoundRectangle2D.Float(8,15,605,340,24,24));
            map.draw(window,8,15,605,340,0,distance,remaining,direction,speed);
            window.dispose();
        }
        center.dispose();
        Graphics2D rider=panel(g,976,572,904,339,"Экран пассажира","1920 × 720",time>=2.7);
        if(time>=2.7)rider.drawImage(pass,0,0,904,339,null);
        rider.dispose();
        Graphics2D head=panel(g,40,545,904,236,"Проекция HUD","728 × 190",time>=4);
        if(time>=4){
            if(online){
                map.draw(head,556,0,348,236,2,distance,remaining,direction,speed);
                head.drawImage(hud,0,0,904,236,null);
            } else {
                head.setClip(0,0,164,236);
                head.drawImage(hud,0,0,904,236,null);
            }
        }
        head.dispose();
        box(g,40,800,904,111,15,0x13212e);
        text(g,"Время в пути",63,837,21,SOFT,false);
        text(g,clock(pos*4./3),62,887,37,INK,true);
        box(g,261,822,2,65,0,0x28404e);
        text(g,"Осталось",291,837,21,SOFT,false);
        text(g,!online?"—":km(5000-distance)+" км",290,887,36,INK,true);
        box(g,525,822,2,65,0,0x28404e);
        text(g,"Скорость",554,837,21,SOFT,false);
        text(g,time<3.2?"—":speed+" км/ч",553,887,36,INK,true);
        // Whole-route overview. The running marker follows path coordinates, not screen time.
        Path2D overview=new Path2D.Double();
        for(int j=0;j<map.line.length;j+=5){
            double xx=765+map.line[j][0]*.049,yy=892+map.line[j][1]*.049;
            if(j==0)overview.moveTo(xx,yy);else overview.lineTo(xx,yy);
        }
        TripMap.stroke(g,overview,0x506779,4);
        int loc=(int)round(distance);
        g.setColor(new Color(AQUA));g.fillOval(758+(int)(map.line[loc][0]*.049),885+(int)(map.line[loc][1]*.049),14,14);
        String road=finished?"Маршрут завершён":!released?"Модель холодного запуска":map.streets[index(distance)];
        text(g,road,40,978,30,INK,true);
        right(g,km(distance)+"  /  5,00 км",1880,978,32,finished?AQUA:INK,true);
        box(g,42,1016,1836,9,4,0x304454);
        int done=(int)round(1836*distance/5000.);
        if(done>0)box(g,42,1016,done,9,4,AQUA);
        for(int turn:map.turns){
            int xx=42+(int)round(1836*turn/5000.);
            g.setColor(new Color(turn<=distance?AQUA:0x66849c));g.fillOval(xx-8,1012,16,16);
        }
        g.setColor(new Color(AQUA));g.fillOval(30+done,1008,24,24);
        g.dispose();
    }
    int index(double s){int k=0;while(k<5&&s>=map.turns[k])k++;return k;}
    public static void main(String[] args)throws Exception{
        ImageIO.setUseCache(false);
        Trip t=new Trip(Path.of(args[0]));
        if(args.length>1){
            for(int i=1;i<args.length;i++){
                int n=Integer.parseInt(args[i]);
                t.render(n); ImageIO.write(t.frame,"png",new File("preview-"+n+".png"));
            }
        }else{
            OutputStream out=new BufferedOutputStream(System.out,1<<20);
            for(int n=0;n<BOOT+(t.rows.length-1)*4+TAIL;n++){
                t.render(n);out.write(((DataBufferByte)t.frame.getRaster().getDataBuffer()).getData());
            }
            out.flush();
        }
    }
}
