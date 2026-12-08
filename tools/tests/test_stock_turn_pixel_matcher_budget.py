"""Actual matcher regressions: strict oracle, rank-five proof and bounded UNKNOWN."""
from pathlib import Path
import subprocess
import tempfile
import unittest


ROOT = Path(__file__).resolve().parents[2]
MATCHER = ROOT / 'navigator-mod/src/main/java/ru/natro/navigation/StockTurnPixelMatcher.java'
REPLAY = r'''
package ru.natro.navigation;
import java.lang.reflect.Field;
import java.util.*;

public final class BoundedTurnReplay {
    static void check(boolean ok, String why) { if (!ok) throw new AssertionError(why); }
    static int gray(int v) { return 0xff000000 | v << 16 | v << 8 | v; }
    static int[] random(int w, int h, long seed) {
        Random r = new Random(seed); int[] a = new int[w*h];
        for (int i=0;i<a.length;i++) a[i]=0xff000000 | r.nextInt(0x1000000);
        return a;
    }
    static int[] render(int[] a,int w,int h,int fw,int fh,int left,int top,int fx,int fy) {
        int[] image=new int[fw*fh]; Arrays.fill(image,0xff000000);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++) {
            int nx=Math.min(x+1,w-1),ny=Math.min(y+1,h-1),v=0xff000000;
            for(int s=0;s<=16;s+=8) {
                int av=(a[y*w+x]>>>s)&255,bv=(a[y*w+nx]>>>s)&255;
                int cv=(a[ny*w+x]>>>s)&255,dv=(a[ny*w+nx]>>>s)&255;
                v|=((av*(4-fx)*(4-fy)+bv*fx*(4-fy)+cv*(4-fx)*fy+dv*fx*fy+8)/16)<<s;
            }
            image[(top+y)*fw+left+x]=v;
        }
        return image;
    }
    // Independent copy of the pre-change full predicate, without ranking/truncation.
    static boolean full(int[] a,int w,int h,int[] image,int stride,int at,int fx,int fy) {
        for(int y=0;y<h-1;y++)for(int x=0;x<w-1;x++) {
            int p=y*w+x;
            if((a[p]&a[p+1]&a[p+w]&a[p+w+1])>>>24!=255)continue;
            int sample=image[at+y*stride+x]; if(sample>>>24<250)return false;
            for(int s=0;s<=16;s+=8) {
                int av=(a[p]>>>s)&255,bv=(a[p+1]>>>s)&255;
                int cv=(a[p+w]>>>s)&255,dv=(a[p+w+1]>>>s)&255;
                int expected=(av*(4-fx)*(4-fy)+bv*fx*(4-fy)+cv*(4-fx)*fy+dv*fx*fy+8)/16;
                int gx=Math.max(Math.abs(av-bv),Math.abs(cv-dv));
                int gy=Math.max(Math.abs(av-cv),Math.abs(bv-dv));
                if(Math.abs(expected-((sample>>>s)&255))>4+(gx+gy+7)/8)return false;
            }
        }
        return true;
    }
    static int oracle(int[] a,int w,int h,int[] image,int fw,int fh,int left,int top) {
        int matches=0;
        for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++) {
            int x=left+dx,y=top+dy;
            if(x<0||y<0||x+w>fw||y+h>fh)continue;
            for(int fy=0;fy<=4;fy++)for(int fx=0;fx<=4;fx++)
                if(full(a,w,h,image,fw,y*fw+x,fx,fy))matches++;
        }
        return matches;
    }
    static StockTurnPixelMatcher.Result run(int[] raw,int w,int h,int[] image,int fw,int fh,int x,int y) {
        StockTurnPixelMatcher.Pattern pattern=StockTurnPixelMatcher.prepare(raw,w,h);
        check(pattern!=null,"recognizable fixture");
        StockTurnPixelMatcher.WorkBudget budget=new StockTurnPixelMatcher.WorkBudget(Long.MAX_VALUE);
        StockTurnPixelMatcher.Result got=StockTurnPixelMatcher.match(pattern,image,fw,fh,x,y,budget);
        check(budget.strictUsed()<=4L*(w-1)*(h-1),"strict plus witness bound");
        check(budget.used()>=budget.strictUsed(),"strict is charged to shared budget");
        int expected=oracle(raw,w,h,image,fw,fh,x,y);
        check(got!=StockTurnPixelMatcher.Result.MATCH||expected>0,"MATCH needs full unchanged predicate");
        check(got!=StockTurnPixelMatcher.Result.MISMATCH||expected==0,"MISMATCH proves all 225 false");
        return got;
    }
    static int[] rankFive() throws Exception {
        int w=64,h=32;int[] raw=new int[w*h];
        for(int y=0;y<h;y++)for(int x=0;x<w;x++)raw[y*w+x]=gray(24*(y%8));
        StockTurnPixelMatcher.Pattern before=StockTurnPixelMatcher.prepare(raw,w,h);
        Field probes=before.getClass().getDeclaredField("probes"),edges=before.getClass().getDeclaredField("edges");
        probes.setAccessible(true);edges.setAccessible(true);
        Set<Integer> sampled=new HashSet<>();
        for(int p:(int[])probes.get(before))sampled.add(p);
        for(int p:(int[])edges.get(before))sampled.add(p);
        // Same immutable fixture that demonstrated production376's fifth-ranked rejection.
        int hidden=2*w+2;
        for(int y=1;y<=4;y++)for(int x=1;x<=2;x++)check(!sampled.contains(y*w+x),"feature unsampled");
        for(int i=0;i<3;i++)raw[hidden+i*w]=gray(24*(2+i)+80);
        check(Arrays.equals((int[])probes.get(before),(int[])probes.get(StockTurnPixelMatcher.prepare(raw,w,h))),"probe population unchanged");
        return raw;
    }
    static void fifth() throws Exception {
        int[] raw=rankFive(),image=render(raw,64,32,90,90,12,12,3,1);
        check(oracle(raw,64,32,image,90,90,12,12)==1,"exactly one of225 phases passes");
        check(run(raw,64,32,image,90,90,12,12)==StockTurnPixelMatcher.Result.MATCH,"fifth ranked exact phase must match");
        image[(12+20)*90+12+3]=0xffffffff;
        check(run(raw,64,32,image,90,90,12,12)==StockTurnPixelMatcher.Result.MISMATCH,"corruption remains strict negative");
    }
    static void phases() throws Exception {
        int[] raw=rankFive();int count=0;
        for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++)for(int fy=0;fy<=4;fy++)for(int fx=0;fx<=4;fx++) {
            int[] image=render(raw,64,32,90,90,12+dx,12+dy,fx,fy);
            check(run(raw,64,32,image,90,90,12,12)==StockTurnPixelMatcher.Result.MATCH,"all phases/shifts "+dx+","+dy+","+fx+","+fy);
            count++;
        }
        check(count==225,"phase/shift coverage");
    }
    static void properties() {
        Random random=new Random(375376);int positives=0,mutations=0,oraclePositive=0,oracleNegative=0;
        for(int i=0;i<100;i++) {
            int[] raw=random(16,16,random.nextLong());
            int[] image=render(raw,16,16,40,40,10,10,random.nextInt(5),random.nextInt(5));
            check(run(raw,16,16,image,40,40,10,10)==StockTurnPixelMatcher.Result.MATCH,"random positive "+i); positives++;
            image[16*40+16]^=0x00ffffff;
            StockTurnPixelMatcher.Result result=run(raw,16,16,image,40,40,10,10);
            check(result!=StockTurnPixelMatcher.Result.UNKNOWN,"small random control resolves");mutations++;
            if(oracle(raw,16,16,image,40,40,10,10)>0)oraclePositive++;else oracleNegative++;
        }
        check(positives==100&&mutations==100,"200 deterministic oracle comparisons");
        System.out.println("oracle cases=200 positive="+(positives+oraclePositive)+" negative="+oracleNegative+" unknown=0");
    }
    static void guards() {
        int[] raw=random(16,16,3),image=render(raw,16,16,40,40,10,10,0,0);
        StockTurnPixelMatcher.Pattern p=StockTurnPixelMatcher.prepare(raw,16,16);
        int[][] bounds={{-2,10},{Integer.MIN_VALUE,10},{Integer.MAX_VALUE,10},{41,10},{10,-2},{10,Integer.MIN_VALUE},{10,Integer.MAX_VALUE},{10,41},{40,40}};
        for(int[] at:bounds) {
            StockTurnPixelMatcher.WorkBudget b=new StockTurnPixelMatcher.WorkBudget(100000);
            check(StockTurnPixelMatcher.match(p,image,40,40,at[0],at[1],b)==StockTurnPixelMatcher.Result.UNKNOWN,"unobservable bounds");
            check(b.used()==0,"guard before any pixel access");
        }
        check(StockTurnPixelMatcher.match(p,image,Integer.MAX_VALUE,2,10,10,new StockTurnPixelMatcher.WorkBudget(100))==StockTurnPixelMatcher.Result.UNKNOWN,"size overflow");
        check(StockTurnPixelMatcher.match(null,image,40,40,10,10,new StockTurnPixelMatcher.WorkBudget(100))==StockTurnPixelMatcher.Result.UNKNOWN,"missing pattern");
        image[16*40+16]&=0x00ffffff;
        check(run(raw,16,16,image,40,40,10,10)==StockTurnPixelMatcher.Result.MISMATCH,"missing sample alpha is not proof");
    }
    static void preparation() throws Exception {
        int[] raw=rankFive();int area=63*31;
        for(long cap:new long[]{0,1,area-1,area,area+10,2L*area}) {
            StockTurnPixelMatcher.WorkBudget b=new StockTurnPixelMatcher.WorkBudget(cap);
            StockTurnPixelMatcher.Preparation p=StockTurnPixelMatcher.prepare(raw,64,32,b);
            check(!p.complete&&p.pattern==null,"incomplete preparation cannot be cached, cap="+cap);
            check(b.used()<=cap,"prep does not overspend");
        }
        StockTurnPixelMatcher.WorkBudget b=new StockTurnPixelMatcher.WorkBudget(2L*area+raw.length);
        StockTurnPixelMatcher.Preparation p=StockTurnPixelMatcher.prepare(raw,64,32,b);
        check(p.complete&&p.pattern!=null,"new budget retries preparation");
        check(b.used()>area+raw.length&&b.used()<=2L*area+raw.length,"both scans and clone charged");
        int[] image=render(raw,64,32,90,90,12,12,3,1);Arrays.fill(raw,0);
        check(StockTurnPixelMatcher.matches(p.pattern,image,90,90,12,12),"prepared immutable revision");
        int[] blank=new int[64*32];Arrays.fill(blank,0xff000000);
        StockTurnPixelMatcher.Preparation invalid=StockTurnPixelMatcher.prepare(blank,64,32,new StockTurnPixelMatcher.WorkBudget(10000));
        check(invalid.complete&&invalid.pattern==null,"known blank differs from incomplete");
        check(StockTurnPixelMatcher.prepare(null,64,32,new StockTurnPixelMatcher.WorkBudget(100)).complete,"known invalid source");
    }
    static void sharedBudget() throws Exception {
        int[] raw=rankFive(),image=render(raw,64,32,90,90,12,12,3,1);
        StockTurnPixelMatcher.Pattern p=StockTurnPixelMatcher.prepare(raw,64,32);
        StockTurnPixelMatcher.WorkBudget full=new StockTurnPixelMatcher.WorkBudget(Long.MAX_VALUE);
        check(StockTurnPixelMatcher.match(p,image,90,90,12,12,full)==StockTurnPixelMatcher.Result.MATCH,"measure full work");
        long exact=full.used();
        for(long cap:new long[]{0,1,50,exact-1}) {
            StockTurnPixelMatcher.WorkBudget b=new StockTurnPixelMatcher.WorkBudget(cap);
            check(StockTurnPixelMatcher.match(p,image,90,90,12,12,b)==StockTurnPixelMatcher.Result.UNKNOWN,"bounded incomplete cannot reject cap="+cap);
            check(b.used()<=cap,"global work bounded");
        }
        StockTurnPixelMatcher.WorkBudget b=new StockTurnPixelMatcher.WorkBudget(exact);
        check(StockTurnPixelMatcher.match(p,image,90,90,12,12,b)==StockTurnPixelMatcher.Result.MATCH,"exactly finished budget is complete");
        check(b.used()==exact,"ranking selection strict witness all deterministic");
        check(StockTurnPixelMatcher.match(p,image,90,90,12,12,b)==StockTurnPixelMatcher.Result.UNKNOWN,"next trial cannot reset shared budget");
        check(b.used()==exact&&b.stopped(),"denied next reservation halts shared work");
    }
    static void cancellation() throws Exception {
        int[] raw=rankFive(),image=render(raw,64,32,90,90,12,12,3,1);
        StockTurnPixelMatcher.Pattern p=StockTurnPixelMatcher.prepare(raw,64,32);
        StockTurnPixelMatcher.WorkBudget completed=new StockTurnPixelMatcher.WorkBudget(100000);
        check(StockTurnPixelMatcher.match(p,image,90,90,12,12,completed)==StockTurnPixelMatcher.Result.MATCH,"cancellation control completes");
        for(long stopAfter:new long[]{0,1,300,2200,completed.used()}) {
            final StockTurnPixelMatcher.WorkBudget[] holder=new StockTurnPixelMatcher.WorkBudget[1];
            holder[0]=new StockTurnPixelMatcher.WorkBudget(100000,()->holder[0].used()>=stopAfter);
            check(StockTurnPixelMatcher.match(p,image,90,90,12,12,holder[0])==StockTurnPixelMatcher.Result.UNKNOWN,"cancel/deadline is unknown at "+stopAfter);
            check(holder[0].used()<=stopAfter+256,"cooperative scalar polling");
        }
        StockTurnPixelMatcher.WorkBudget throwing=new StockTurnPixelMatcher.WorkBudget(100000,()->{throw new IllegalStateException();});
        check(StockTurnPixelMatcher.match(p,image,90,90,12,12,throwing)==StockTurnPixelMatcher.Result.UNKNOWN,"signal failure cannot manufacture absence");
        final StockTurnPixelMatcher.WorkBudget[] holder=new StockTurnPixelMatcher.WorkBudget[1];
        holder[0]=new StockTurnPixelMatcher.WorkBudget(100000,()->holder[0].used()>4000);
        StockTurnPixelMatcher.Preparation stopped=StockTurnPixelMatcher.prepare(raw,64,32,holder[0]);
        check(!stopped.complete&&stopped.pattern==null,"cancel after clone reservation remains incomplete");
    }
    static void sparse() {
        int w=256,h=128;int[] raw=new int[w*h],detail=random(20,20,73);
        for(int y=0;y<20;y++)System.arraycopy(detail,y*20,raw,(y+60)*w+120,20);
        int[] image=render(raw,w,h,w,h,0,0,0,0);
        StockTurnPixelMatcher.Pattern p=StockTurnPixelMatcher.prepare(raw,w,h);
        StockTurnPixelMatcher.WorkBudget b=new StockTurnPixelMatcher.WorkBudget(8L*512*1024);
        check(StockTurnPixelMatcher.match(p,image,w,h,0,0,b)==StockTurnPixelMatcher.Result.MATCH,"sparse opaque sign");
        check(b.strictUsed()>=(w-1L)*(h-1),"nonopaque visited positions also charged");
        check(b.strictUsed()<=4L*(w-1)*(h-1),"sparse strict bound");
        image[78*w+138]&=0x00ffffff;
        check(run(raw,w,h,image,w,h,0,0)!=StockTurnPixelMatcher.Result.MATCH,"late sparse lettering mutation");
    }
    static void manyCandidates() {
        int w=64,h=32;int[] raw=new int[w*h];
        for(int y=0;y<h;y++)for(int x=0;x<w;x++)raw[y*w+x]=gray(((x+y)%2)*24);
        int[] image=new int[90*90];Arrays.fill(image,gray(12));
        check(oracle(raw,w,h,image,90,90,12,12)>=100,"many tied surviving alignments");
        check(run(raw,w,h,image,90,90,12,12)==StockTurnPixelMatcher.Result.MATCH,"many candidates remain bounded and exact");
        image[(12+h-3)*90+12+w-3]=0x00000000;
        check(oracle(raw,w,h,image,90,90,12,12)==0,"single late missing pixel invalidates all225 alignments");
        StockTurnPixelMatcher.WorkBudget b=new StockTurnPixelMatcher.WorkBudget(Long.MAX_VALUE);
        StockTurnPixelMatcher.Result result=StockTurnPixelMatcher.match(StockTurnPixelMatcher.prepare(raw,w,h),image,90,90,12,12,b);
        check(result==StockTurnPixelMatcher.Result.UNKNOWN,"4A exhaustion must not assert a complete negative");
        check(b.strictUsed()==4L*(w-1)*(h-1)&&!b.stopped(),"local strict bound exhausted independently of shared cap or cancellation");
        for(int y=0;y<3;y++)for(int x=0;x<3;x++)image[(12+10+y)*90+12+10+x]=0;
        check(run(raw,w,h,image,90,90,12,12)==StockTurnPixelMatcher.Result.MISMATCH,"early common witness proves near-identical negative");
    }
    public static void main(String[] args) throws Exception {
        switch(args[0]) {
            case "fifth": fifth();break;
            case "phases": phases();break;
            case "properties": properties();break;
            case "guards": guards();break;
            case "preparation": preparation();break;
            case "shared": sharedBudget();break;
            case "cancel": cancellation();break;
            case "sparse": sparse();break;
            case "many": manyCandidates();break;
            default: throw new AssertionError(args[0]);
        }
    }
}
'''


class BoundedTurnTextureTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.workspace = tempfile.TemporaryDirectory()
        work = Path(cls.workspace.name)
        source = work / 'BoundedTurnReplay.java'
        source.write_text(REPLAY)
        subprocess.run(['java', 'com.sun.tools.javac.Main', '-d', str(work),
                        str(MATCHER), str(source)], check=True, capture_output=True)

    @classmethod
    def tearDownClass(cls):
        cls.workspace.cleanup()

    def replay(self, scenario):
        subprocess.run(['java', '-cp', self.workspace.name,
                        'ru.natro.navigation.BoundedTurnReplay', scenario], check=True)

    def test_fifth_rank_exact_proof_and_corruption(self): self.replay('fifth')
    def test_all_25_phases_at_all_nine_shifts(self): self.replay('phases')
    def test_200_deterministic_strict_oracle_comparisons(self): self.replay('properties')
    def test_bounds_alpha_and_invalid_capture(self): self.replay('guards')
    def test_incomplete_preparation_is_retryable(self): self.replay('preparation')
    def test_shared_budget_is_not_reset_per_call(self): self.replay('shared')
    def test_cancellation_deadline_and_signal_failure(self): self.replay('cancel')
    def test_sparse_and_late_letter_mutation(self): self.replay('sparse')
    def test_many_tied_candidates_and_late_mismatch(self): self.replay('many')


if __name__ == '__main__':
    unittest.main()
