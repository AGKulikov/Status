package ru.natro.navigation;
import java.lang.reflect.*;
import java.util.*;
public final class MatcherWitnessReview {
  static int pack(int v) { return 0xff000000 | (v << 16) | (v << 8) | v; }
  static int[] render(int[] raw,int w,int h,int fw,int fh,int left,int top,int fx,int fy) {
    int[] capture=new int[fw*fh];Arrays.fill(capture,0xff000000);
    for(int y=0;y<h;y++)for(int x=0;x<w;x++) {
      int p=y*w+x, nx=Math.min(x+1,w-1),ny=Math.min(y+1,h-1);
      int a=raw[p],b=raw[y*w+nx],c=raw[ny*w+x],d=raw[ny*w+nx];
      int pixel=0xff000000;
      for(int s=0;s<=16;s+=8) {
        int av=(a>>>s)&255,bv=(b>>>s)&255,cv=(c>>>s)&255,dv=(d>>>s)&255;
        int v=(av*(4-fx)*(4-fy)+bv*fx*(4-fy)+cv*(4-fx)*fy+dv*fx*fy+8)/16;
        pixel|=v<<s;
      }
      capture[(top+y)*fw+left+x]=pixel;
    }
    return capture;
  }
  public static void main(String[] args)throws Exception {
    int w=64,h=32;int[] raw=new int[w*h];
    for(int y=0;y<h;y++)for(int x=0;x<w;x++)raw[y*w+x]=pack(24*(y%8));
    StockTurnPixelMatcher.Pattern before=StockTurnPixelMatcher.prepare(raw,w,h);
    Field probes=StockTurnPixelMatcher.Pattern.class.getDeclaredField("probes");probes.setAccessible(true);
    Field edges=StockTurnPixelMatcher.Pattern.class.getDeclaredField("edges");edges.setAccessible(true);
    Set<Integer> sampled=new HashSet<>();for(int p:(int[])probes.get(before))sampled.add(p);for(int p:(int[])edges.get(before))sampled.add(p);
    int[] plain=raw.clone();
    int[] beforeProbes=((int[])probes.get(before)).clone();
    int hidden=-1;
    for(int y=2;y<h-3&&hidden<0;y++)for(int x=2;x<w-2;x++) {
      if(y%8>4)continue;
      boolean safe=true;for(int yy=y-1;yy<=y+2;yy++)for(int xx=x-1;xx<=x;xx++)if(sampled.contains(yy*w+xx))safe=false;
      if(safe){hidden=y*w+x;break;}
    }
    if(hidden<0)throw new AssertionError("no unsampled stripe");
    for(int i=0;i<3;i++)raw[hidden+i*w]=pack(24*(((hidden+i*w)/w)%8)+80);
    StockTurnPixelMatcher.Pattern pattern=StockTurnPixelMatcher.prepare(raw,w,h);
    if(!Arrays.equals(beforeProbes,(int[])probes.get(pattern)))throw new AssertionError("probe population changed");
    if(sampled.contains(hidden))throw new AssertionError("feature sampled");
    int fw=90,fh=90,left=12,top=12;int[] captured=render(raw,w,h,fw,fh,left,top,3,1);
    Class<?> alignment=Class.forName("ru.natro.navigation.StockTurnPixelMatcher$Alignment");
    Constructor<?> ctor=alignment.getDeclaredConstructor(int.class,int.class,int.class,int.class);ctor.setAccessible(true);
    Method all=StockTurnPixelMatcher.class.getDeclaredMethod("matchesAll",StockTurnPixelMatcher.Pattern.class,int[].class,int.class,alignment);all.setAccessible(true);
    boolean exact=(boolean)all.invoke(null,pattern,captured,fw,ctor.newInstance(top*fw+left,3,1,0));
    boolean actual=StockTurnPixelMatcher.matches(pattern,captured,fw,fh,left,top);
    if(!exact||actual)throw new AssertionError("exact phase must match but rank-limited production must reject");
    Method probe=StockTurnPixelMatcher.class.getDeclaredMethod("probeError",StockTurnPixelMatcher.Pattern.class,int[].class,int.class,int.class,int.class,int.class);probe.setAccessible(true);
    int[] phases={0,2,4,1,3}, shifts={0,-1,1};
    List<int[]> ranked=new ArrayList<>();int exhaustive=0, survivors=0;
    for(int dy:shifts)for(int dx:shifts)for(int fy:phases)for(int fx:phases){
      int at=(top+dy)*fw+left+dx;
      int score=(int)probe.invoke(null,pattern,captured,fw,at,fx,fy);
      boolean match=(boolean)all.invoke(null,pattern,captured,fw,ctor.newInstance(at,fx,fy,score));
      if(match)exhaustive++;
      if(score>=0){survivors++;ranked.add(new int[]{score,dx,dy,fx,fy,match?1:0});}
    }
    ranked.sort(Comparator.comparingInt(a->a[0]));
    System.out.println("full_capture_clamp_edges=true exact_phase_full_match="+exact+" production_matches="+actual+" exhaustive225_matches="+exhaustive+" probe_survivors="+survivors);
    for(int i=0;i<Math.min(6,ranked.size());i++)System.out.println("rank"+(i+1)+" score,dx,dy,fx,fy,fullMatch="+Arrays.toString(ranked.get(i)));
    boolean plainPass=StockTurnPixelMatcher.matches(StockTurnPixelMatcher.prepare(plain,w,h),render(plain,w,h,fw,fh,left,top,3,1),fw,fh,left,top);
    boolean includedPhase=StockTurnPixelMatcher.matches(pattern,render(raw,w,h,fw,fh,left,top,0,1),fw,fh,left,top);
    int[] wrong=captured.clone();wrong[(top+20)*fw+left+3]=0xffffffff;
    int wrongFull=0;for(int dy:shifts)for(int dx:shifts)for(int fy:phases)for(int fx:phases)if((boolean)all.invoke(null,pattern,wrong,fw,ctor.newInstance((top+dy)*fw+left+dx,fx,fy,0)))wrongFull++;
    boolean wrongProduction=StockTurnPixelMatcher.matches(pattern,wrong,fw,fh,left,top);
    System.out.println("plain_control="+plainPass+" included_phase_control="+includedPhase+" wrong_capture_production="+wrongProduction+" wrong_capture_exhaustive="+wrongFull);
    if(!plainPass||!includedPhase||wrongProduction||wrongFull!=0)throw new AssertionError("controls failed");
    StockTurnPixelMatcherWitness.Pattern witnessPattern=StockTurnPixelMatcherWitness.prepare(raw,w,h);
    long budget=4L*(w-1)*(h-1);
    StockTurnPixelMatcherWitness.BudgetResult witness=StockTurnPixelMatcherWitness.matchesBudget(witnessPattern,captured,fw,fh,left,top,budget);
    StockTurnPixelMatcherWitness.BudgetResult negative=StockTurnPixelMatcherWitness.matchesBudget(witnessPattern,wrong,fw,fh,left,top,budget);
    StockTurnPixelMatcherWitness.BudgetResult incomplete=StockTurnPixelMatcherWitness.matchesBudget(witnessPattern,captured,fw,fh,left,top,1);
    System.out.println("witness_positive "+witness);
    System.out.println("witness_wrong_capture "+negative);
    System.out.println("witness_forced_budget "+incomplete);
    if(!witness.status.equals("MATCH")||!negative.status.equals("MISMATCH")||!incomplete.status.equals("UNKNOWN_BUDGET"))throw new AssertionError("witness controls");
    if(witness.visits>budget||negative.visits>budget||incomplete.visits>1)throw new AssertionError("budget exceeded");

  }
}
