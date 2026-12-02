/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Strict, size-bounded decoder for the private metadata-only startup Log producer. */
final class NavigatorStartupEvent {
    private static final String PHASE="application_enter|application_constructed|application_failed|provider_enter|provider_constructed|provider_failed|activity_enter|activity_constructed|activity_failed|main_checkpoint|checkpoint_complete|main_stack|watch_complete|watch_unavailable|map_activity_start|map_activity_resume|configuration_read_enter|configuration_read_return|bridge_constructor_enter|bridge_constructor_return|bridge_bind_enter|bridge_bind_return|bridge_bind_rejected|bridge_bind_failed|bridge_service_connected|bridge_connected";
    private static final Pattern RECORD=Pattern.compile("^\\s*([0-9]+\\.[0-9]+)\\s+([0-9]{1,10})\\s+[0-9]+\\s+I\\s+NatroNavStartup\\s*:\\s*"
            +"v=1;mod=(3\\.6\\.[34]);role=(main|passport);pid=([0-9]{1,10});elapsed=([0-9]{1,16});uptime=([0-9]{1,16});start=([0-9]{1,16});seq=([0-9]{1,6});phase=("+PHASE+");component=([a-zA-Z_$][a-zA-Z0-9_.$]{0,191});sample=([0-5]);count=([0-9]{1,2});truncated=([01]);dropped=([0-9]{1,6});frames=([a-zA-Z0-9_.$<>:|\\-]{1,1400})$");
    final long wall, elapsed, start;
    final String pid, role, phase, summary, identity;
    private NavigatorStartupEvent(long wall,long elapsed,long start,String pid,String role,String phase,String summary,String identity){
        this.wall=wall;this.elapsed=elapsed;this.start=start;this.pid=pid;this.role=role;this.phase=phase;this.summary=summary;this.identity=identity;
    }
    static NavigatorStartupEvent parse(String line) {
        if(line==null||line.length()>2200)return null;
        Matcher m=RECORD.matcher(line);if(!m.matches()||!m.group(2).equals(m.group(5)))return null;
        try {
            long elapsed=Long.parseLong(m.group(6)),uptime=Long.parseLong(m.group(7)),start=Long.parseLong(m.group(8));
            int count=Integer.parseInt(m.group(13));String frames=m.group(16),phase=m.group(10);
            if(elapsed<start || uptime>elapsed || count>32)return null;
            if(!phase.equals("main_stack") && (!frames.equals("none")||count!=0))return null;
            if(phase.equals("main_stack") && (frames.equals("none")?count!=0:frames.split("\\|",-1).length!=count))return null;
            String summary="schema=1, module="+m.group(3)+", role="+m.group(4)+", pid="+m.group(5)
                    +", phase="+phase+", component="+m.group(11)+", source_elapsed_ms="+elapsed
                    +", source_uptime_ms="+uptime+", factory_start_elapsed_ms="+start
                    +", since_factory_ms="+(elapsed-start)+", sequence="+m.group(9)+", sample="+m.group(12)
                    +", frame_count="+count+", truncated="+m.group(14)+", producer_dropped="+m.group(15)
                    +", frames="+frames+", transport=logcat_not_authenticated";
            String identity=m.group(3)+":"+m.group(4)+":"+m.group(5)+":"+start+":"+m.group(9);
            return new NavigatorStartupEvent((long)(Double.parseDouble(m.group(1))*1000),elapsed,start,m.group(5),m.group(4),phase,summary,identity);
        } catch(NumberFormatException invalid){return null;}
    }
    boolean recent(long now) { return elapsed <= now + 1000L && now - elapsed <= 120_000L; }
}
