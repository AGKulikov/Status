/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import static dezz.status.widget.diagnostics.NavigatorStartupRejections.Reason;

/** Strict, size-bounded decoder for the private metadata-only startup Log producer. */
final class NavigatorStartupEvent {
    private static final String PHASE="application_enter|application_constructed|application_failed|provider_enter|provider_constructed|provider_failed|activity_enter|activity_constructed|activity_failed|main_checkpoint|checkpoint_complete|main_stack|watch_complete|watch_unavailable|map_activity_start|map_activity_resume|configuration_read_enter|configuration_read_return|bridge_constructor_enter|bridge_constructor_return|bridge_bind_enter|bridge_bind_return|bridge_bind_rejected|bridge_bind_failed|bridge_service_connected|bridge_connected";
    private static final Pattern RECORD=Pattern.compile("^\\s*([0-9]+\\.[0-9]+)\\s+([0-9]{1,10})\\s+[0-9]+\\s+I\\s+NatroNavStartup\\s*:\\s*"
            +"v=1;mod=([0-9]{1,3}\\.[0-9]{1,3}\\.[0-9]{1,3});(?:format=[23];)?role=(main|passport);pid=([0-9]{1,10});elapsed=([0-9]{1,16});uptime=([0-9]{1,16});start=([0-9]{1,16});seq=([0-9]{1,6});phase=("+PHASE+");component=([a-zA-Z_$][a-zA-Z0-9_.$]{0,191});sample=([0-5]);count=([0-9]{1,2});truncated=([01]);dropped=([0-9]{1,6});(?:provider_dropped=([0-9]{1,6});)?(?:spans=([0-9:|]{17,53});)?(?:cpu=([0-9|\\-]{5,17});)?(?:probe=(none|[0-9:\\-]{7,23});)?frames=([a-zA-Z0-9_.$<>:|\\-]{1,1400})$");
    static final class Decoded {
        final NavigatorStartupEvent event;
        final Reason rejection;
        private Decoded(NavigatorStartupEvent event, Reason rejection) {
            this.event=event;this.rejection=rejection;
        }
        static Decoded rejected(Reason reason) { return new Decoded(null,reason); }
    }
    final long wall, elapsed, start;
    final String pid, role, phase, summary, identity;
    private NavigatorStartupEvent(long wall,long elapsed,long start,String pid,String role,String phase,String summary,String identity){
        this.wall=wall;this.elapsed=elapsed;this.start=start;this.pid=pid;this.role=role;this.phase=phase;this.summary=summary;this.identity=identity;
    }
    static NavigatorStartupEvent parse(String line) {
        return decode(line).event;
    }
    static Decoded decode(String line) {
        if(line==null)return Decoded.rejected(Reason.MISSING);
        if(line.length()>2200)return Decoded.rejected(Reason.OVERSIZE);
        Matcher m=RECORD.matcher(line);
        if(!m.matches())return Decoded.rejected(Reason.FORMAT);
        // Release identity is metadata. Only the wire format controls required fields.
        // Unmarked historical records keep their exact original version/shape contract.
        boolean cpuFormat=line.contains(";format=3;role=");
        boolean modern=cpuFormat || line.contains(";format=2;role=");
        if(!modern && !m.group(3).matches("3\\.6\\.[34567]"))return Decoded.rejected(Reason.FORMAT);
        if(!m.group(2).equals(m.group(5)))return Decoded.rejected(Reason.PID);
        try {
            long elapsed=Long.parseLong(m.group(6)),uptime=Long.parseLong(m.group(7)),start=Long.parseLong(m.group(8));
            int count=Integer.parseInt(m.group(13));String frames=m.group(20),phase=m.group(10);
            String providerDropped=m.group(16);
            if((modern || "3.6.6".equals(m.group(3)) || "3.6.7".equals(m.group(3))) != (providerDropped!=null))return Decoded.rejected(Reason.FORMAT);
            if(providerDropped!=null && Integer.parseInt(providerDropped)>Integer.parseInt(m.group(15)))
                return Decoded.rejected(Reason.FORMAT);
            if(elapsed<start)return Decoded.rejected(Reason.BEFORE_START);
            if(uptime>elapsed)return Decoded.rejected(Reason.CLOCK_ORDER);
            String timing="";
            if (cpuFormat != (m.group(18) != null) || cpuFormat != (m.group(19) != null))
                return Decoded.rejected(Reason.FORMAT);
            if(modern || "3.6.7".equals(m.group(3))) {
                timing=NavigatorStartupPhaseTimings.summary(m.group(17),m.group(18),elapsed-start);
                if(timing==null)return Decoded.rejected(Reason.FORMAT);
            } else if(m.group(17)!=null)return Decoded.rejected(Reason.FORMAT);
            if(cpuFormat) {
                String probe=NavigatorStartupPhaseTimings.probeSummary(m.group(19),phase,
                        Integer.parseInt(m.group(12)),elapsed-start);
                if(probe==null)return Decoded.rejected(Reason.FORMAT);
                timing+=probe;
            }
            if(count>32)return Decoded.rejected(Reason.FRAME_LIMIT);
            if(!phase.equals("main_stack") && (!frames.equals("none")||count!=0))return Decoded.rejected(Reason.FRAME_SHAPE);
            if(phase.equals("main_stack") && (frames.equals("none")?count!=0:frames.split("\\|",-1).length!=count))return Decoded.rejected(Reason.FRAME_SHAPE);
            String format=cpuFormat?"3":modern?"2":"legacy";
            String summary="schema=1, wire_format="+format+", module="+m.group(3)+", role="+m.group(4)+", pid="+m.group(5)
                    +", phase="+phase+", component="+m.group(11)
                    +", component_scope=last_named_marker, component_ownership=unproven, source_elapsed_ms="+elapsed
                    +", source_uptime_ms="+uptime+", factory_start_elapsed_ms="+start
                    +", since_factory_ms="+(elapsed-start)+", sequence="+m.group(9)
                    +(cpuFormat?", sample_slots_consumed=":", sample=")+m.group(12)
                    +", frame_count="+count+", truncated="+m.group(14)+", producer_dropped="+m.group(15)
                    +", producer_provider_dropped="+(providerDropped==null?"unknown":providerDropped)
                    +timing+", frames="+frames+", transport=logcat_not_authenticated";
            String identity=format+":"+m.group(3)+":"+m.group(4)+":"+m.group(5)+":"+start+":"+m.group(9);
            return new Decoded(new NavigatorStartupEvent((long)(Double.parseDouble(m.group(1))*1000),elapsed,start,m.group(5),m.group(4),phase,summary,identity),null);
        } catch(NumberFormatException invalid){return Decoded.rejected(Reason.NUMBER);}
    }
    Reason ageRejection(long now) {
        if(elapsed>now+1000L)return Reason.FUTURE;
        return now-elapsed>120_000L?Reason.STALE:null;
    }
    boolean recent(long now) { return ageRejection(now)==null; }
}
