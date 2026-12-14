/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.hud;

import java.util.Random;
import static dezz.status.widget.hud.ManeuverCardSpacing.*;

/** Check the same row solver as production without any Android font mocks. */
public final class CardReplay {
    public static void main(String[] args) {
        Random rng=new Random(391);
        for(int i=0;i<100_000;i++) {
            Block[] b=new Block[5];
            float h=rng.nextInt(800), requested=rng.nextInt(61)*(rng.nextBoolean()?1f:1.5f);
            float icon=rng.nextBoolean()?0:rng.nextInt(140)+1, base=icon;
            int gaps=icon>0?1:0;
            for(int j=0;j<5;j++) {
                boolean present=j==0 || rng.nextBoolean();
                b[j]=new Block(present?rng.nextInt(125)+1:0);
                if(present && rng.nextBoolean()) b[j].wrapped=rng.nextInt(120)+5;
                if(present && j>0) gaps++;
                base+=b[j].height(0);
            }
            Rows r=new Rows(h,requested,icon,b[0],b[1],b[2],b[3],b[4]);
            float sum=r.main+r.road+r.signs+r.auxiliary+r.following+(gaps-(icon>0?1:0))*r.gap;
            if (!Float.isFinite(sum)||Math.abs(sum-r.height)>.005f || sum>h+.005f ||
                    r.gap<0 || r.gap>requested+.005f || r.verticalIcon<0 ||
                    (h>=base && r.verticalIcon+.005f<icon) ||
                    (h<base && r.gap>.005f) || (h>0 && icon>0 && r.verticalIcon==0))
                throw new AssertionError("Layout "+i+" gap="+r.gap+" height="+r.height+" available="+h);
            float needed=icon+requested*gaps;
            for(Block row:b) needed+=row.height(requested);
            if(h>=needed && gaps>0 && Math.abs(r.gap-requested)>.005f)
                throw new AssertionError("Lost interval "+i);
        }
        System.out.println("CardReplay PASS 100000 virtual layouts, 1 to 5 rows");
    }
}
