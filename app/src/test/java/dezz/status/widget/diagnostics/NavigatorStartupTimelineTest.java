/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;
import org.junit.Test;
import static org.junit.Assert.*;
public class NavigatorStartupTimelineTest {
    @Test public void delayedBackfillUsesEventClockNotLatestDispatchOrReadTime() {
        NavigatorStartupTimeline t=new NavigatorStartupTimeline();t.dispatch(17,15829);t.dispatch(18,50000);
        assertTrue(t.launch(34550).contains("launch_attempt=17"));
        assertTrue(t.launch(34550).contains("since_dispatch_ms=18721"));
        assertTrue(t.launch(34550).contains("temporal_only"));
        assertTrue(t.launch(100).contains("unknown"));assertTrue(t.launch(120000).contains("unknown"));
        t.clear();assertTrue(t.launch(34550).contains("unknown"));
    }
    @Test public void providerTimeoutUsesMatchingProcessAndPidWithoutInventedStart() {
        NavigatorStartupTimeline t=new NavigatorStartupTimeline();
        SystemProcessEvent.Facts start=SystemProcessEvent.facts("Start proc 75:ru.yandex.yandexnavi:passport/u0a1 for content provider ru.yandex.yandexnavi/com.yandex.PassportProvider");
        SystemProcessEvent.Facts killed=SystemProcessEvent.facts("Killing 75:ru.yandex.yandexnavi:passport/u0a1 (adj 0): timeout publishing content providers");
        assertTrue(t.process(killed,10000).contains("unknown"));
        t.process(start,2000);assertTrue(t.process(killed,10000).contains("process_lifetime_ms=8000"));
        SystemProcessEvent.Facts main=SystemProcessEvent.facts("Killing 75:ru.yandex.yandexnavi/u0a1 (adj 0): remove task");
        assertTrue(t.process(main,10000).contains("unknown"));
        t.process(SystemProcessEvent.facts("Process ru.yandex.yandexnavi:passport (pid 75) has died"),11000);
        assertTrue(t.process(killed,12000).contains("unknown"));
        t.process(start,15000);assertTrue(t.process(killed,16000).contains("process_lifetime_ms=1000"));
    }
}
