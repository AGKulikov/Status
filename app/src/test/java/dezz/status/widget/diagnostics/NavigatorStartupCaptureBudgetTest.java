/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;
import org.junit.Test;
import static org.junit.Assert.*;
public class NavigatorStartupCaptureBudgetTest {
    @Test public void rapidBackfillPreservesTwentySecondsOfEarlyMarkersStacksAndTerminal() {
        NavigatorStartupCaptureBudget budget=new NavigatorStartupCaptureBudget(30000);
        for(int i=0;i<100;i++)assertTrue(budget.accept(10000+i,40000,"provider_constructed"));
        for(int i=0;i<5;i++)assertTrue(budget.accept(12000+i*3000,40000,"main_stack"));
        assertTrue(budget.accept(29000,40000,"watch_complete"));
        for(int i=106;i<512;i++)assertTrue(budget.accept(29000,40000,"provider_enter"));
        assertFalse(budget.accept(29000,40000,"provider_enter"));
        assertFalse(budget.accept(29000,99999,"provider_enter"));
        assertTrue(budget.accept(29000,100000,"provider_enter"));
    }
    @Test public void liveFloodIsBoundedWithoutStarvingTerminalAndStackRecords() {
        NavigatorStartupCaptureBudget budget=new NavigatorStartupCaptureBudget(30000);
        for(int i=0;i<40;i++)assertTrue(budget.accept(31000,40000,"provider_enter"));
        assertFalse(budget.accept(31000,40000,"provider_enter"));
        for(int i=0;i<12;i++)assertTrue(budget.accept(31000,40000,"main_stack"));
        assertFalse(budget.accept(31000,40000,"watch_complete"));
        assertTrue(budget.accept(32000,41000,"watch_complete"));
    }
}
