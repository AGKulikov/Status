/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

/** A historical tail must not collapse twenty seconds of producer records into one live bucket. */
final class NavigatorStartupCaptureBudget {
    private final long readerWall;
    private long rateAt;
    private int backfill, live, critical;
    NavigatorStartupCaptureBudget(long readerWall){this.readerWall=readerWall;}
    boolean accept(long sourceWall,long now,String phase) {
        if(sourceWall<readerWall)return ++backfill<=512;
        if(now-rateAt>=1000){rateAt=now;live=0;critical=0;}
        if("main_stack".equals(phase)||"watch_complete".equals(phase)
                ||"watch_unavailable".equals(phase)||"bridge_connected".equals(phase)
                ||"checkpoint_complete".equals(phase))return ++critical<=12;
        return ++live<=40;
    }
}
