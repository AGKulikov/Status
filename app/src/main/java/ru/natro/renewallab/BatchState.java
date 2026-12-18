/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.renewallab;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/** Immutable, bounded per-pair history. No bundle names, profiles or account secrets.
 * A permission covers a single team. Its generation changes whenever access is revoked.
 * Checkpoints for other teams remain inaccessible until the owner authorizes that team.
 */
final class BatchState {
    interface Store {
        BatchState batch() throws Exception;
        byte[] batchSession(BatchState grant) throws Exception;
        boolean enableBatch(String team,byte[] session) throws Exception;
        boolean disableBatch(BatchState grant) throws Exception;
        // Return the exact snapshot replaced under the store lock, or null on refusal.
        BatchState reserveForWrite(BatchState grant,Profiles.Entry source,Profiles.Entry next) throws Exception;
        boolean notInstalled(BatchState before,String bundle,Profiles.Entry attempted) throws Exception;
        boolean confirm(BatchState grant,String bundle,Profiles.Entry installed) throws Exception;
    }

    // More than one CopyAll snapshot. Never evict a pending reservation to make space.
    private static final int LIMIT=512;
    static final int MAX_BYTES=64+LIMIT*160;
    private static final String TEAM="[A-Z0-9]{10}", HASH="[0-9A-F]{64}";

    private static final class Checkpoint {
        final String digest;
        final LocalDateTime expiry;
        final boolean pending,test;
        Checkpoint(String digest,LocalDateTime expiry,boolean pending,boolean test) {
            this.digest=digest; this.expiry=expiry; this.pending=pending; this.test=test;
        }
        boolean matches(Profiles.Entry e) {
            return digest.equals(e.digest) && expiry.equals(e.expiry);
        }
    }
    final String team;
    final boolean enabled;
    private final String generation;
    private final Map<String,Checkpoint> history;

    private BatchState(String team,boolean enabled,String generation,Map<String,Checkpoint> history) {
        this.team=team; this.enabled=enabled; this.generation=generation;
        this.history=Collections.unmodifiableMap(history);
    }
    private static String nonce() { return UUID.randomUUID().toString().replace("-",""); }
    static BatchState enable(BatchState previous,String team) throws IOException {
        if(team==null || !team.matches(TEAM)) throw new IOException();
        if(previous!=null && previous.enabled) return null;
        return new BatchState(team,true,nonce(),previous==null?Collections.emptyMap():previous.history);
    }
    BatchState disable() {
        return enabled?new BatchState(team,false,nonce(),history):null;
    }
    boolean sameGrant(BatchState other) {
        return enabled && other!=null && other.enabled && team.equals(other.team)
                && generation.equals(other.generation);
    }
    // Additional authenticated data for the session inside the device-bound record.
    byte[] context() {
        return ("natro.renewal.batch.v1:"+team+":"+generation).getBytes(StandardCharsets.US_ASCII);
    }
    private static boolean validDate(LocalDateTime d) {
        return d!=null && d.getYear()>0 && d.getYear()<=9999 && d.getNano()==0;
    }
    private boolean valid(String bundle,Profiles.Entry e) {
        return Profiles.validBundle(bundle) && e!=null && team.equals(e.team) && e.appId!=null
                && e.appId.length()==11+bundle.length() && e.appId.substring(0,10).matches(TEAM)
                && e.appId.endsWith("."+bundle) && e.digest!=null && e.digest.matches(HASH)
                && validDate(e.expiry);
    }
    private String key(String bundle) {
        try { return Profiles.digest((team+"."+bundle).getBytes(StandardCharsets.US_ASCII)); }
        catch(NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
    private Checkpoint checkpoint(String bundle) {
        return Profiles.validBundle(bundle)?history.get(key(bundle)):null;
    }
    boolean tracked(String bundle) { return checkpoint(bundle)!=null; }
    boolean pending(String bundle) {
        Checkpoint c=checkpoint(bundle);
        return c!=null && c.pending;
    }
    boolean matches(String bundle,Profiles.Entry e) {
        Checkpoint c=checkpoint(bundle);
        return c!=null && valid(bundle,e) && c.matches(e);
    }
    boolean canContinue(String bundle,Profiles.Entry current) {
        if(!valid(bundle,current)) return false;
        Checkpoint c=checkpoint(bundle);
        return c==null || c.matches(current) || (!c.pending && current.expiry.isAfter(c.expiry));
    }
    private BatchState update(String bundle,Profiles.Entry e,boolean pending) {
        Map<String,Checkpoint> copy=new TreeMap<>(history);
        copy.put(key(bundle),new Checkpoint(e.digest,e.expiry,pending,Profiles.isTest(bundle)));
        return new BatchState(team,enabled,generation,copy);
    }
    BatchState reserve(String bundle,Profiles.Entry next) {
        if(!enabled || !valid(bundle,next)) return null;
        Checkpoint c=checkpoint(bundle);
        if(c==null ? history.size()>=LIMIT :
                c.pending || c.digest.equals(next.digest) || !next.expiry.isAfter(c.expiry)) return null;
        return update(bundle,next,true);
    }
    BatchState confirm(String bundle,Profiles.Entry installed) {
        if(!enabled || !pending(bundle) || !matches(bundle,installed)) return null;
        return update(bundle,installed,false);
    }
    // Only the synchronous owner of a definitely unsent/rejected request may
    // restore its previous checkpoint. Preserve writes to every other target.
    BatchState notInstalled(BatchState before,String bundle,Profiles.Entry attempted) {
        if(!sameGrant(before) || !pending(bundle) || !matches(bundle,attempted)
                || before.pending(bundle) || before.reserve(bundle,attempted)==null) return null;
        Map<String,Checkpoint> copy=new TreeMap<>(history);
        Checkpoint prior=before.checkpoint(bundle);
        if(prior==null) copy.remove(key(bundle));
        else copy.put(key(bundle),prior);
        return new BatchState(team,enabled,generation,copy);
    }
    // Legacy Cycle does not carry a Team ID. Fail closed for Natro Test across
    // identities, without preventing the rest of a batch from progressing.
    boolean allowsSingle(String digest,LocalDateTime expiry,boolean pending) {
        for(Checkpoint c:history.values()) if(c.test) {
            if(c.pending || expiry.isBefore(c.expiry)) return false;
            if(c.expiry.equals(expiry) && (pending || !c.digest.equals(digest))) return false;
        }
        return true;
    }
    byte[] encode() {
        StringBuilder s=new StringBuilder("B1|").append(enabled?'Y':'N').append('|')
                .append(team).append('|').append(generation);
        for(Map.Entry<String,Checkpoint> pair:history.entrySet()) {
            Checkpoint c=pair.getValue();
            s.append('\n').append(pair.getKey()).append('|').append(c.digest).append('|')
                    .append(c.expiry).append('|').append(c.pending?'P':'V').append(c.test?'T':'A');
        }
        return s.toString().getBytes(StandardCharsets.US_ASCII);
    }
    static BatchState decode(byte[] data) throws IOException {
        if(data==null || data.length==0 || data.length>MAX_BYTES) throw new IOException();
        try {
            String[] lines=new String(data,StandardCharsets.US_ASCII).split("\n",LIMIT+2);
            if(lines.length>LIMIT+1 || lines[0].length()>64) throw new IOException();
            String[] h=lines[0].split("[|]",-1);
            if(h.length!=4 || !h[2].matches(TEAM) || !h[3].matches("[0-9a-f]{32}"))
                throw new IOException();
            Map<String,Checkpoint> map=new TreeMap<>();
            for(int i=1;i<lines.length;i++) {
                if(lines[i].length()>159) throw new IOException();
                String[] row=lines[i].split("[|]",-1);
                if(row.length!=4 || !row[0].matches(HASH) || !row[1].matches(HASH)
                        || !row[3].matches("[PV][TA]")) throw new IOException();
                LocalDateTime date=LocalDateTime.parse(row[2]);
                if(!validDate(date) || map.put(row[0],new Checkpoint(row[1],date,
                        row[3].charAt(0)=='P',row[3].charAt(1)=='T'))!=null) throw new IOException();
            }
            BatchState restored=new BatchState(h[2],h[1].equals("Y"),h[3],map);
            // Includes version, order, ASCII, flags, dates and delimiters.
            if(!Arrays.equals(data,restored.encode())) throw new IOException();
            return restored;
        } catch(RuntimeException malformed) { throw new IOException(); }
    }
}
