package ru.natro.navigation;
import java.lang.reflect.*;
import java.util.*;
public final class MatcherWitnessPropertyReview {
  public static void main(String[]args)throws Exception {
    Class<?> alignment=Class.forName("ru.natro.navigation.StockTurnPixelMatcher$Alignment");
    Constructor<?> ctor=alignment.getDeclaredConstructor(int.class,int.class,int.class,int.class);ctor.setAccessible(true);
    Method all=StockTurnPixelMatcher.class.getDeclaredMethod("matchesAll",StockTurnPixelMatcher.Pattern.class,int[].class,int.class,alignment);all.setAccessible(true);
    int[] phases={0,2,4,1,3},shifts={0,-1,1};Random r=new Random(375376);
    int cases=0, positives=0, negatives=0, unknown=0;
    for(int seed=0;seed<100;seed++){
      int w=16,h=16,fw=40,fh=40,left=10,top=10;int[] raw=new int[w*h];
      for(int i=0;i<raw.length;i++)raw[i]=0xff000000|r.nextInt(0x1000000);
      StockTurnPixelMatcher.Pattern old=StockTurnPixelMatcher.prepare(raw,w,h);
      StockTurnPixelMatcherWitness.Pattern next=StockTurnPixelMatcherWitness.prepare(raw,w,h);
      int[] captured=MatcherIndependentWideReview.render(raw,w,h,fw,fh,left,top,phases[r.nextInt(5)],phases[r.nextInt(5)]);
      for(int mutation=0;mutation<2;mutation++){
        if(mutation==1)captured[(top+6)*fw+left+6]^=0x00ffffff;
        boolean oracle=false;
        outer:for(int dy:shifts)for(int dx:shifts)for(int fy:phases)for(int fx:phases){
          if((boolean)all.invoke(null,old,captured,fw,ctor.newInstance((top+dy)*fw+left+dx,fx,fy,0))){oracle=true;break outer;}
        }
        long budget=4L*(w-1)*(h-1);
        StockTurnPixelMatcherWitness.BudgetResult got=StockTurnPixelMatcherWitness.matchesBudget(next,captured,fw,fh,left,top,budget);
        if(got.visits>budget)throw new AssertionError("budget");
        if(got.status.equals("MATCH")&&!oracle)throw new AssertionError("false positive");
        if(got.status.equals("MISMATCH")&&oracle)throw new AssertionError("false complete rejection");
        if(got.status.equals("UNKNOWN_BUDGET"))unknown++;
        else if(oracle)positives++;else negatives++;
        cases++;
      }
    }
    int[] guardRaw=new int[16*16];for(int i=0;i<guardRaw.length;i++)guardRaw[i]=0xff000000|r.nextInt(0x1000000);
    StockTurnPixelMatcherWitness.Pattern guardPattern=StockTurnPixelMatcherWitness.prepare(guardRaw,16,16);
    if(guardPattern==null)throw new AssertionError("guard fixture");
    int[][] invalid={{-2,10},{Integer.MIN_VALUE,10},{Integer.MAX_VALUE,10},{41,10},{10,-2},{10,Integer.MIN_VALUE},{10,Integer.MAX_VALUE},{10,41}};
    for(int[] origin:invalid){
      StockTurnPixelMatcherWitness.BudgetResult got=StockTurnPixelMatcherWitness.matchesBudget(guardPattern,new int[40*40],40,40,origin[0],origin[1],Long.MAX_VALUE);
      if(!got.status.equals("UNAVAILABLE")||got.visits!=0)throw new AssertionError("original coordinate guard must reject before index arithmetic");
    }
    System.out.println("invalid_coordinate_guards="+invalid.length+" unavailable_zero_visits=PASS");
    System.out.println("deterministic_property_cases="+cases+" complete_positive="+positives+" complete_negative="+negatives+" unknown="+unknown+" soundness_and_visit_bound=PASS");
  }
}
