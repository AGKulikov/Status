/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.renewallab;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Arrays;

public final class BatchStateTest {
    private static final String TEAM="TEAM012345", OTHER="TEAM987654";
    private static final String APP="org.example.reader", WIDGET=APP+".widget";
    private static final LocalDateTime NOW=LocalDateTime.of(2030,1,1,8,30,27);
    private static int count;
    private static void check(boolean pass) {
        if(!pass) throw new AssertionError("Check "+(count+1));
        ++count;
    }
    private static Profiles.Entry entry(String team,String bundle,int days,int serial) throws Exception {
        return new Profiles.Entry("Synthetic",NOW.plusDays(days),team+"."+bundle,team,
                Profiles.digest(new byte[]{(byte)serial}));
    }
    private static void rejected(String encoded) {
        try {
            BatchState.decode(encoded.getBytes(StandardCharsets.US_ASCII));
            throw new AssertionError("Accepted malformed history");
        } catch(IOException ok) { count++; }
    }

    public static void main(String[] args) throws Exception {
        Profiles.Entry start=entry(TEAM,APP,0,1), renewal=entry(TEAM,APP,1,2),
            fork=entry(TEAM,APP,1,3), external=entry(TEAM,APP,2,4), future=entry(TEAM,APP,3,5),
            widget=entry(TEAM,WIDGET,2,6), unrelated=entry(OTHER,APP,4,7);
        BatchState fresh=BatchState.enable(null,TEAM);
        check(fresh.enabled && fresh.team.equals(TEAM));
        check(!fresh.tracked(APP) && !fresh.pending(APP));
        check(fresh.canContinue(APP,start));
        check(!fresh.canContinue(APP,unrelated));
        check(BatchState.enable(fresh,OTHER)==null);
        check(fresh.reserve(APP,null)==null);
        check(fresh.reserve(APP,widget)==null);
        check(fresh.reserve(APP,unrelated)==null);
        for(String bad:new String[]{"com.apple.Example","org.a*","org..app",".bad","bad\napp","bad|app"})
            check(fresh.reserve(bad,entry(TEAM,bad,1,10))==null);
        check(fresh.confirm(APP,renewal)==null);
        BatchState waiting=fresh.reserve(APP,renewal);
        check(waiting.sameGrant(fresh) && waiting.pending(APP) && !fresh.tracked(APP));
        check(waiting.matches(APP,renewal) && waiting.canContinue(APP,renewal));
        check(!waiting.matches(APP,fork) && !waiting.canContinue(APP,fork));
        check(!waiting.canContinue(APP,external));
        check(waiting.reserve(APP,external)==null && waiting.reserve(APP,renewal)==null);
        check(waiting.confirm(APP,fork)==null && waiting.confirm(APP,external)==null);
        BatchState two=waiting.reserve(WIDGET,widget);
        check(two.pending(APP) && two.pending(WIDGET));
        byte[] encoded=two.encode();
        String text=new String(encoded,StandardCharsets.US_ASCII);
        check(!text.contains(APP));
        BatchState restored=BatchState.decode(encoded);
        check(restored.sameGrant(two) && restored.pending(APP) && restored.pending(WIDGET));
        check(Arrays.equals(restored.encode(),encoded));
        BatchState stopped=restored.disable();
        check(!stopped.enabled && !stopped.sameGrant(two) && stopped.pending(APP));
        check(stopped.reserve(APP,external)==null && stopped.confirm(APP,renewal)==null);
        BatchState other=BatchState.enable(stopped,OTHER);
        check(!other.sameGrant(two) && !other.tracked(APP) && other.canContinue(APP,unrelated));
        BatchState again=BatchState.enable(other.reserve(APP,unrelated).disable(),TEAM);
        check(!again.sameGrant(two) && again.matches(APP,renewal) && again.pending(APP));
        BatchState ok=again.confirm(APP,renewal);
        check(!ok.pending(APP) && ok.pending(WIDGET) && ok.matches(APP,renewal));
        check(ok.confirm(APP,renewal)==null && ok.confirm(WIDGET,renewal)==null);
        check(!ok.canContinue(APP,fork) && !ok.canContinue(APP,start));
        check(ok.canContinue(APP,external) && ok.canContinue(APP,renewal));
        check(ok.reserve(APP,fork)==null && ok.reserve(APP,start)==null && ok.reserve(APP,renewal)==null);
        check(ok.reserve(APP,entry(TEAM,APP,5,2))==null);
        check(ok.reserve(APP,future).pending(APP));
        rejected("");
        rejected(text+"\n");
        rejected(text.replace("B1|","B2|"));
        rejected(text.replace("|Y|","|1|"));
        rejected(text.replace(TEAM,"bad"));
        rejected(text.replace("|PA","|XA"));
        rejected(text.replace(renewal.digest,"x"));
        rejected(text.replace("2030-01","2030-13"));
        rejected(text+"\n"+text.split("\n")[1]);
        String[] rows=text.split("\n");
        rejected(rows[0]+"\n"+rows[2]+"\n"+rows[1]);
        BatchState full=fresh;
        for(int i=0;i<512;i++) full=full.reserve(APP+i,entry(TEAM,APP+i,1,i));
        check(full.reserve(APP,renewal)==null && full.pending(APP+0));
        check(BatchState.decode(full.encode()).pending(APP+511));
        System.out.println("BatchState: "+count+" checks (synthetic)");
    }
}
