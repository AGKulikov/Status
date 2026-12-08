/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.navigation;
import java.util.*;

/** Synthetic correctness replay; no real capture pixels or private payload. */
public final class IndependentMatcherCorrectness {
    static void check(boolean ok, String why) { if (!ok) throw new AssertionError(why); }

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
    static void independentFuzz() {
        Random r=new Random(377819);int total=0,matched=0,mismatched=0,unknown=0;
        for(int i=0;i<1200;i++) {
            int w=12+r.nextInt(29),h=12+r.nextInt(21),fw=w+8,fh=h+8;
            int[] raw=random(w,h,r.nextLong());
            if(i%3==0)for(int y=0;y<h;y++)for(int x=0;x<w;x++)
                if(x>=10&&r.nextBoolean())raw[y*w+x]&=0x00ffffff;
            StockTurnPixelMatcher.Pattern p=StockTurnPixelMatcher.prepare(raw,w,h);
            check(p!=null,"recognizable fuzz source");
            int left=r.nextInt(9),top=r.nextInt(9),fx=r.nextInt(5),fy=r.nextInt(5);
            int[] image=render(raw,w,h,fw,fh,left,top,fx,fy);
            if(i%2!=0)for(int k=0;k<1+i%7;k++)image[(top+r.nextInt(h))*fw+left+r.nextInt(w)]^=0xffffffff;
            int anchorX=left+r.nextInt(3)-1,anchorY=top+r.nextInt(3)-1;
            long cap=i%4==0?r.nextInt(10000):Long.MAX_VALUE;
            StockTurnPixelMatcher.WorkBudget b=new StockTurnPixelMatcher.WorkBudget(cap);
            StockTurnPixelMatcher.Result got=StockTurnPixelMatcher.match(p,image,fw,fh,anchorX,anchorY,b);
            int truth=oracle(raw,w,h,image,fw,fh,anchorX,anchorY);
            check(got!=StockTurnPixelMatcher.Result.MATCH||truth>0,"false MATCH case "+i);
            check(got!=StockTurnPixelMatcher.Result.MISMATCH||truth==0,"false MISMATCH case "+i);
            check(b.strictUsed()<=4L*(w-1)*(h-1)&&b.used()<=cap,"budget violation case "+i);
            if(got==StockTurnPixelMatcher.Result.MATCH)matched++;
            else if(got==StockTurnPixelMatcher.Result.MISMATCH)mismatched++;else unknown++;
            total++;
        }
        check(total==1200&&matched==622&&mismatched==548&&unknown==30,"deterministic corpus changed");
        System.out.println("Independent synthetic oracle: "+total+" cases; MATCH="+matched+", MISMATCH="+mismatched+", UNKNOWN="+unknown+"; no wrong proof or budget excess");
    }

    public static void main(String[] args) { independentFuzz(); }
}
