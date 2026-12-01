/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;

/** Temporal correlation is observational and MUST NOT be used as launch/renderer policy. */
final class NavigatorStartupTimeline {
    private final ArrayDeque<long[]> dispatches = new ArrayDeque<>();
    private final LinkedHashMap<String,Long> processStarts = new LinkedHashMap<>();
    synchronized void dispatch(long attempt,long elapsed) {
        dispatches.addLast(new long[]{attempt,elapsed});
        while(dispatches.size()>16)dispatches.removeFirst();
    }
    synchronized String launch(long elapsed) {
        long[] latest=null;
        for(long[] value:dispatches)if(value[1]<=elapsed)latest=value;
        if(latest==null||elapsed-latest[1]>60_000L)
            return "launch_attempt=unknown, since_dispatch_ms=unknown, correlation=temporal_only";
        return "launch_attempt="+latest[0]+", dispatch_elapsed_ms="+latest[1]
                +", since_dispatch_ms="+(elapsed-latest[1])+", correlation=temporal_only";
    }
    synchronized String process(SystemProcessEvent.Facts event,long wall) {
        if(event.pid==null)return "process_lifetime_ms=unknown";
        String key=event.pid+":"+event.name;
        if("process_start".equals(event.event)) {
            processStarts.put(key,wall);
            while(processStarts.size()>64)processStarts.remove(processStarts.keySet().iterator().next());
            return "process_start_wall_ms="+wall;
        }
        Long started=processStarts.get(key);
        if("process_died".equals(event.event))processStarts.remove(key);
        if(started==null||wall<started)return "process_lifetime_ms=unknown";
        return "process_start_wall_ms="+started+", process_lifetime_ms="+(wall-started)
                +", lifetime_clock=source_wall";
    }
    synchronized void clear(){dispatches.clear();processStarts.clear();}
}
