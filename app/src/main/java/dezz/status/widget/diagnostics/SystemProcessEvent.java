/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.diagnostics;
import java.util.Locale;
import java.util.regex.*;
/** Extracts allowlisted lifecycle facts; never copies raw Intent, kill reason or exception text. */
final class SystemProcessEvent {
    private static final String NAME="(?:ru\\.natro\\.statuswidget|ru\\.yandex\\.(?:yandexnavi|music)|plus\\.monjaro|com\\.ecarx\\.(?:dimmenu|hud)|ecarx\\.xsf\\.[a-zA-Z0-9_.]+)(?::[a-zA-Z0-9_.]+)?";
    private static final Pattern START=Pattern.compile("\\bStart proc (\\d+):("+NAME+")(?:/|\\s)");
    private static final Pattern DIED=Pattern.compile("\\bProcess ("+NAME+") \\(pid (\\d+)\\) has died");
    private static final Pattern KILL=Pattern.compile("\\bKilling (\\d+):("+NAME+")(?:/|\\s)");
    private static final Pattern ANR=Pattern.compile("\\bANR in ("+NAME+")(?:\\s|$|\\()");
    private static final Pattern KILL_REASON=Pattern.compile("\\(adj -?[0-9]+\\): (.*)$");
    private static final Pattern HOST=Pattern.compile("\\bfor (activity|service|content provider|broadcast) ([a-zA-Z][a-zA-Z0-9_.]*/[a-zA-Z_.$][a-zA-Z0-9_.$]*)(?:\\s|$)");
    static final class Facts {
        final String event, name, pid, extra;
        Facts(String event,String name,String pid,String extra){this.event=event;this.name=name;this.pid=pid;this.extra=extra;}
        String summary(){return "event="+event+", package="+name+(pid==null?"":", pid="+pid)+extra;}
    }
    static String parse(String line) { Facts facts=facts(line);return facts==null?null:facts.summary(); }
    static Facts facts(String line) {
        if(line==null||line.length()>4096)return null;
        Matcher match=START.matcher(line);
        if(match.find()) {
            String extra="";Matcher host=HOST.matcher(line);
            if(host.find() && host.group(2).length()<=256)
                extra=", hosting_type="+host.group(1).replace(' ','_')+", hosting_component="+host.group(2);
            return new Facts("process_start",match.group(2),match.group(1),extra);
        }
        match=DIED.matcher(line);if(match.find())return new Facts("process_died",match.group(1),match.group(2),"");
        match=KILL.matcher(line);if(match.find())return new Facts("process_killed",match.group(2),match.group(1),", reason="+killReason(line));
        match=ANR.matcher(line);if(match.find())return new Facts("anr",match.group(1),null,", cause=unproven");
        return null;
    }
    private static String killReason(String line) {
        Matcher reason=KILL_REASON.matcher(line);
        if(!reason.find())return "unknown";
        String value=reason.group(1).toLowerCase(Locale.ROOT);
        if(value.contains("timeout publishing content providers"))return "provider_publish_timeout";
        if(value.contains("remove task")||value.contains("remove-task"))return "remove_task";
        if(value.contains("force-stop")||value.contains("force stop"))return "force_stop";
        if(value.contains("low memory")||value.contains("low-memory"))return "low_memory";
        if(value.contains("cached")||value.contains("empty #"))return "cached_process_trim";
        if(value.contains("anr"))return "anr";
        return "unknown";
    }
}
