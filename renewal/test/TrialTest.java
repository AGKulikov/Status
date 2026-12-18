package ru.natro.renewallab;

import java.io.*;
import java.util.*;
import static ru.natro.renewallab.InventoryTest.*;

/** File boundary, reference selection and fail-closed decisions without Apple data. */
public final class TrialTest {
    private static int count;
    private static void expect(boolean value) {
        if(!value) throw new AssertionError("trial "+(count+1));
        count++;
    }
    private static void invalid(InputStream in) throws Exception {
        try { Trial.load(in); throw new AssertionError("invalid input"); }
        catch(IOException expected) { count++; }
    }
    public static void main(String[] args) throws Exception {
        invalid(null);
        invalid(new ByteArrayInputStream(new byte[0]));
        invalid(new ByteArrayInputStream(new byte[]{48}));
        invalid(new ByteArrayInputStream(new byte[]{0,1}));
        invalid(new ByteArrayInputStream(new byte[]{48,1}) {
            @Override public int read(byte[] a,int from,int size) { return 0; }
        });
        byte[] buf=new byte[Trial.MAX+1]; buf[0]=48;
        invalid(new ByteArrayInputStream(buf));
        expect(Trial.load(new ByteArrayInputStream(buf,0,Trial.MAX)).length==Trial.MAX);
        byte[] old=blob(SIDE,TEAM,"2026-12-24T04:55:46Z","id");
        byte[] next=blob(SIDE,TEAM,"2026-12-25T04:55:46Z","new");
        String digest=Profiles.digest(old), tag=mark(old).replace(" ",""), wire="OK"+row(SIDE,TEAM);
        Inventory inv=Inventory.from(read(old),wire);
        expect(inv.reference(tag).digest.equals(digest));
        for(String bad:new String[]{null,"",digest,tag.substring(0,11),mark(old),"000000000000"})
            expect(inv.reference(bad)==null);
        for(String bad:new String[]{"DENIED","OK",wire.replace("1.1","1.2"),wire.replace("\t2","\t3"),wire+row(NAME,TEAM)})
            expect(Inventory.from(read(old),bad).reference(tag)==null);
        expect(!inv.newerThanAll(read(old).entries.get(0)));
        expect(inv.newerThanAll(read(next).entries.get(0)));
        expect(!Inventory.from(read(old,next),wire).newerThanAll(read(next).entries.get(0)));
        for(String bad:new String[]{null,"",tag,digest+"0"}) {
            try {new Trial(bad,next);throw new AssertionError("bad anchor");}
            catch(IllegalArgumentException expected) {count++;}
        }
        Trial t=new Trial(digest,next);
        expect(!t.sending() && !t.accepted() && !t.checkReadback(read(next)));
        expect(t.decide(inv,Collections.singletonList(old),"",0,0)==null);
        expect(!t.preview() && !t.authorize(1) && !t.verified());
        t.close(); t.close();
        expect(!t.submitted() && !t.acknowledged() && !t.sending());
        System.out.println("TrialTest "+count+" checks");
    }
}
