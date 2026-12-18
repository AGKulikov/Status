package ru.natro.renewallab;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Run via provider.py. No replacement URL handler, trust manager or hostname verifier. */
public final class ProviderTest {
    private static final String HOST="renewal.test";

    private static void check(boolean ok) {
        if(!ok) throw new AssertionError("provider integration check failed");
    }

    private static void refused(String host,String key) {
        try {
            ProfileSource.fetch(host,key);
            throw new AssertionError("unexpected successful download");
        } catch(IOException e) {
            check(e.getMessage()==null && e.getCause()==null && e.getSuppressed().length==0);
        }
    }

    public static void main(String[] args) throws Exception {
        BufferedReader in=new BufferedReader(new InputStreamReader(System.in,StandardCharsets.US_ASCII));
        String key=in.readLine(), wrong=in.readLine();
        refused("mismatch.test",key); // TLS hostname must be checked before sending a header.
        refused(HOST,wrong);
        byte[] downloaded=ProfileSource.fetch(HOST,key);
        refused(HOST,key); // The bridge applies its cooldown after the export.
        check(Arrays.equals(downloaded,Files.readAllBytes(Paths.get("dual-fresh"))));

        byte[] prior=Files.readAllBytes(Paths.get("dual-reference"));
        List<byte[]> installed=Collections.singletonList(prior);
        String team=args[1], bundle=Profiles.TEST+"."+team;
        String lookup="OK\n"+bundle+"\t"+team+"."+bundle+"\t"+team+"\t1.1\t2";
        Inventory inventory=Inventory.from(Profiles.inspect(installed),lookup);
        for(boolean tamper:new boolean[]{false,true}) {
            if(tamper) downloaded[downloaded.length-1]^=1;
            Trial trial=new Trial(Profiles.digest(prior),downloaded);
            try {
                check(trial.decide(inventory,installed,args[2],Long.parseLong(args[0]),0)==null);
                check(trial.preview()!=tamper && !trial.submitted());
            } finally { trial.close(); }
        }
        Arrays.fill(downloaded,(byte)0);
    }
}
