package ru.natro.renewallab;

import java.io.InputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Memory-only one-shot transaction. A preview can never return bytes.
 * A second connection requires fresh evidence and explicit user consent.
 */
final class Trial {
    interface Guard {
        boolean reserve(Inventory current, String anchor, Profiles.Entry next) throws Exception;
    }
    private Guard guard;
    private Inventory finalInventory;
    synchronized void guard(Guard guard) {
        if(this.guard!=null || guard==null || sent) throw new IllegalStateException();
        this.guard=guard;
    }

    synchronized boolean guarded() { return guard!=null; }

    static long tick() { return System.nanoTime()/1000000L; }
    static final int MAX=1024*1024;
    private enum State { DRAFT, REVIEW, ARMED, HANDED_OFF, SENDING, ACK, FOUND, CLOSED }
    private State state=State.DRAFT;
    private final String anchor;
    private byte[] file;
    private String bundle, identity, parentIdentity;
    private java.util.Set<String> family;
    private static java.util.Set<String> members(BatchInventory snapshot,String bundle) {
        String parent=snapshot.parent(bundle);
        String host=parent.isEmpty()?bundle:parent;
        java.util.Set<String> result=new java.util.TreeSet<>();
        for(Profiles.Entry e:snapshot.eligible) {
            if(host.equals(e.bundle()) || host.equals(snapshot.parent(e.bundle()))) {
                result.add(snapshot.identity(e.bundle()));
            }
        }
        return result;
    }
    private boolean inspectOnly;
    boolean all() { return bundle!=null; }
    static Trial forApp(BatchInventory snapshot, Profiles.Entry current,byte[] next,boolean inspectOnly) {
        Trial result=new Trial(current.digest,next);
        result.bundle=current.bundle();
        result.identity=snapshot.identity(result.bundle);
        result.family=members(snapshot,result.bundle);
        result.parentIdentity=snapshot.identity(snapshot.parent(result.bundle));
        result.inspectOnly=inspectOnly;
        result.reason="Не удалось повторно подтвердить приложение и его профиль.";
        return result;
    }
    private Profiles.Entry candidate;
    private String prior, reviewedDevice;
    private long deadline;
    private String reason="Не подтверждена единственная установка Natro Test 1.1 (2).";
    private boolean sent, accepted;

    Trial(String anchor,byte[] file) {
        if (anchor==null || !anchor.matches("[A-F0-9]{64}") || file==null || file.length==0
                || file.length>MAX) throw new IllegalArgumentException();
        this.anchor=anchor;
        this.file=file.clone();
    }

    static byte[] load(InputStream stream) throws IOException {
        if (stream==null) throw new IOException();
        byte[] bytes = new byte[MAX+1];
        try {
            int used=0;
            while(used<bytes.length) {
                int n=stream.read(bytes,used,bytes.length-used);
                if(n<0) break;
                if(n==0) throw new IOException();
                used+=n;
            }
            if(used<2 || used>MAX || bytes[0]!=0x30) throw new IOException();
            return Arrays.copyOf(bytes,used);
        } finally { Arrays.fill(bytes,(byte)0); }
    }

    private void erase() {
        if (file!=null) Arrays.fill(file,(byte)0);
        file=null;
    }
    synchronized void close() { erase(); reviewedDevice=null; finalInventory=null; state=State.CLOSED; }
    private byte[] reject(String cause) { reason=cause; close(); return null; }
    synchronized boolean preview() { return state==State.REVIEW; }
    synchronized boolean submitted() { return sent; }
    synchronized boolean acknowledged() { return accepted; }
    synchronized boolean verified() { return state==State.FOUND; }
    synchronized String error() { return reason; }
    synchronized String summary() {
        return candidate==null ? "" : "Встроенный профиль до "+prior+"\nНовый профиль до "+Inventory.date(candidate);
    }
    synchronized boolean authorize(long tick) {
        if (inspectOnly || state!=State.REVIEW || tick>deadline) { close(); return false; }
        state=State.ARMED;
        deadline=tick+45000;
        return true;
    }

    // Called on the I/O worker after CopyAll + exact, nonempty Lookup.
    synchronized byte[] decide(Inventory inv,List<byte[]> raw,String device,long now,long tick) {
        if(all()) return null;
        return decide(inv,null,raw,device,now,tick);
    }
    synchronized byte[] decideAll(BatchInventory batch,List<byte[]> raw,String device,long now,long tick) {
        if(!all() || batch==null || !batch.complete || identity.isEmpty()
                || !identity.equals(batch.identity(bundle)) || !family.equals(members(batch,bundle))
                || !parentIdentity.equals(batch.identity(batch.parent(bundle)))
                || batch.hasUnresolvedChildren(batch.parent(bundle).isEmpty()?bundle:batch.parent(bundle)))
            return reject("Установка приложения или расширений изменилась.");
        return decide(null,batch,raw,device,now,tick);
    }
    private byte[] decide(Inventory inv,BatchInventory batch,List<byte[]> raw,String device,long now,long tick) {
        if (state!=State.DRAFT && state!=State.ARMED) return null;
        if(state==State.ARMED && tick>deadline) return reject("Подтверждение устарело.");
        if(device==null || "INVALID".equals(device)) return reject("Не удалось подтвердить устройство.");
        if (state==State.ARMED && !device.equals(reviewedDevice))
            return reject("Данные устройства изменились. Повторите проверку.");
        Profiles.Entry ref=all()?batch.latest(bundle):inv.reference(anchor.substring(0,12));
        if(ref==null || !anchor.equals(ref.digest))
            return reject("Установка или исходный профиль изменились. Повторите сверку.");
        byte[] oldBody=null, nextBody=null;
        try {
            byte[] old=null;
            for(byte[] item:raw) if(anchor.equals(Profiles.digest(item))) { old=item; break; }
            if(old==null) return reject("Исходный профиль отсутствует.");
            Profiles.Report report=all()?Profiles.inspectAll(Collections.singletonList(file)):Profiles.inspect(Collections.singletonList(file));
            if(!report.complete || report.entries.size()!=1 || (!all() && !report.entries.get(0).isTest()))
                return reject("Нужен профиль выбранного приложения.");
            Profiles.Entry next=report.entries.get(0);
            if(!ref.appId.equals(next.appId) || !ref.team.equals(next.team))
                return reject("ID приложения или команда подписи различаются.");
            if(all()?!next.expiry.isAfter(ref.expiry):!inv.newerThanAll(next))
                return reject("Срок не увеличился или профили противоречат друг другу. Запись отменена.");
            if(candidate!=null && !next.digest.equals(candidate.digest)) return reject("Файл изменился.");
            byte[][] checked=ProfileSignature.profiles(old,file);
            oldBody=checked[0];
            nextBody=checked[1];
            // The parser used for display and the verified signature must
            // refer to exactly the same signed content (including the date).
            if(!consistent(ref,oldBody) || !consistent(next,nextBody))
                return reject("Подписанные данные не совпали с описанием профиля.");
            String error=ProfilePolicy.reject(oldBody,nextBody,device,now,bundle);
            if(error!=null) return reject(error);
            if(state==State.DRAFT) {
                reviewedDevice=device; candidate=next; prior=Inventory.date(ref);
                state=State.REVIEW; deadline=tick+120000;
                return null;
            }
            // Transfer checked bytes only to the local encoder. Commit the guard
            // on the same worker when the authenticated socket is ready (event 11).
            // The single-app guard uses this exact snapshot, never a cached lookup.
            if(all() && guard==null) return reject("Нет разрешения на передачу профиля.");
            finalInventory=inv;
            byte[] pass=file.clone();
            erase();
            state=State.HANDED_OFF;
            return pass;
        } catch(ProfileSignature.InvalidProfile ex) {
            return reject(ex.fromPhone
                    ? "Исходный профиль с iPhone не прошёл проверку подписей и содержимого."
                    : "Новый файл не прошёл сверку подписей и содержимого с профилем iPhone.");
        } catch(Exception ex) {
            return reject("Не удалось проверить профили. Запись отменена.");
        } finally {
            if(oldBody!=null) Arrays.fill(oldBody,(byte)0);
            if(nextBody!=null) Arrays.fill(nextBody,(byte)0);
        }
    }
    private boolean consistent(Profiles.Entry e,byte[] body) {
        Profiles.Report check=all()?Profiles.inspectAll(Collections.singletonList(body)):Profiles.inspect(Collections.singletonList(body));
        if(!check.complete || check.entries.size()!=1) return false;
        Profiles.Entry x=check.entries.get(0);
        return e.appId.equals(x.appId) && e.team.equals(x.team) && e.expiry.equals(x.expiry);
    }
    synchronized boolean sending() {
        if(state!=State.HANDED_OFF) return false;
        if(guard!=null) {
            try {
                if(tick()>deadline || !guard.reserve(finalInventory,anchor,candidate)) {
                    reject("Срок проверки истёк или разрешение изменилось.");
                    return false;
                }
            } catch(Exception failed) {
                reject("Не удалось сохранить попытку. Передача отменена.");
                return false;
            } finally { finalInventory=null; }
        }
        state=State.SENDING;
        return sent=true;
    }
    synchronized boolean accepted() {
        if(state!=State.SENDING) return false;
        state=State.ACK;
        return accepted=true;
    }
    synchronized boolean checkReadback(Profiles.Report after) {
        if (state!=State.ACK || !after.complete) return false;
        for (Profiles.Entry entry:after.entries) {
            if(candidate.digest.equals(entry.digest) && candidate.expiry.equals(entry.expiry)
                    && candidate.appId.equals(entry.appId) && candidate.team.equals(entry.team)) {
                state=State.FOUND; return true;
            }
        }
        return false;
    }
}
