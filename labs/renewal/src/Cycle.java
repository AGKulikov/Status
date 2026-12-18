package ru.natro.renewallab;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;

/** Persistent permission and high-water mark for ONE authenticated pair.
 * No app identifier, account, profile bytes or device serial are persisted.
 * Only the sealed Vault may store the optional private source credential.
 */
final class Cycle {
    interface Store {
        String cycle() throws Exception;
        void saveCycle(String value) throws Exception;
    }
    interface Link {
        boolean current();
        Inventory read() throws Exception;
        byte[] obtain(Cycle scope, Profiles.Entry latest) throws Exception;
        int execute(Trial trial,boolean applying) throws Exception;
        void report(String safe);
    }
    private final String grant;
    final String anchor, digest, host, token;
    final LocalDateTime expiry;
    final boolean enabled, pending;

    private Cycle(boolean on, String anchor, String digest, LocalDateTime expiry,
                  boolean pending,String host,String token,String grant) {
        this.grant=grant;
        this.enabled=on; this.anchor=anchor; this.digest=digest; this.expiry=expiry;
        this.pending=pending; this.host=host; this.token=token;
    }
    private Cycle track(Profiles.Entry e,boolean waiting) {
        return new Cycle(enabled,anchor,e.digest,e.expiry,waiting,host,token,grant);
    }
    private String encoded() {
        return "1|"+(enabled?"Y":"N")+"|"+anchor+"|"+digest+"|"+expiry+"|"+
            (pending?"P":"V")+"|"+host+"|"+token+"|"+grant;
    }
    static Cycle decode(String text) throws IOException {
        if("".equals(text)) return null;
        try {
            String[] f=text.split("[|]",-1);
            if(f.length!=9 || !f[8].matches("[0-9a-f]{32}") || !f[2].matches("[A-F0-9]{64}") || !f[3].matches("[A-F0-9]{64}"))
                throw new IOException();
            Cycle c=new Cycle(f[1].equals("Y"),f[2],f[3],LocalDateTime.parse(f[4]),
                f[5].equals("P"),f[6],f[7],f[8]);
            if(!c.encoded().equals(text)) throw new IOException();
            if(!c.host.isEmpty() || !c.token.isEmpty()) {
                if(!c.enabled) throw new IOException();
                ProfileSource.validate(c.host,c.token);
            }
            return c;
        } catch(RuntimeException e) { throw new IOException(); }
    }
    private boolean matches(Profiles.Entry e) {
        return e!=null && digest.equals(e.digest) && expiry.equals(e.expiry);
    }
    // Disabling and granting the same settings creates a different permission.
    private static String nonce() { return java.util.UUID.randomUUID().toString().replace("-",""); }

    static synchronized boolean enable(Store store,Inventory inv,String anchor,String host,String token)
            throws Exception {
        if(!host.isEmpty() || !token.isEmpty()) ProfileSource.validate(host,token);
        Profiles.Entry last=inv.latest(anchor);
        Cycle old=decode(store.cycle());
        if(last==null || (old!=null && (old.enabled ||
            (!old.matches(last) && !last.expiry.isAfter(old.expiry))))) return false;
        store.saveCycle(new Cycle(true,anchor,last.digest,last.expiry,false,host,token,nonce()).encoded());
        return true;
    }
    static synchronized void disable(Store store) throws Exception {
        Cycle c=decode(store.cycle());
        if(c!=null && c.enabled) store.saveCycle(
            new Cycle(false,c.anchor,c.digest,c.expiry,c.pending,"","",nonce()).encoded());
    }
    // A *manual* code may recover from a missing result, but cannot install
    // an already attempted or older profile even when iOS stops listing it.
    static synchronized boolean manual(Store store,Inventory inv,String anchor,Profiles.Entry next)
            throws Exception {
        Cycle old=decode(store.cycle());
        if(old!=null && (old.enabled || !next.expiry.isAfter(old.expiry))) return false;
        if(inv.latest(anchor)==null || !inv.newerThanAll(next)) return false;
        store.saveCycle(new Cycle(false,anchor,next.digest,next.expiry,true,"","",nonce()).encoded());
        return true;
    }
    private static synchronized boolean swap(Store store,Cycle before,Cycle after,Link link) throws Exception {
        if(!before.encoded().equals(store.cycle()) || !link.current()) return false;
        store.saveCycle(after.encoded());
        return true;
    }

    static void run(Store store,Link link) {
        Trial item=null;
        byte[] bytes=null;
        boolean[] reserved={false};
        try {
            Cycle start=decode(store.cycle());
            if(start==null || !start.enabled || !link.current()) return;
            Inventory inv=link.read();
            if(!link.current()) return;
            Profiles.Entry last=inv==null?null:inv.latest(start.anchor);
            if(!start.matches(last)) {
                link.report("Не подтверждены приложение и прежний профиль. Автозапись остановлена. Сверьте метку.");
                return;
            }
            final Cycle current=start.track(last,false);
            if(start.pending && !swap(store,start,current,link)) return;
            if(!link.current() || !current.encoded().equals(store.cycle())) return;
            link.report("Профиль на iPhone подтверждён • "+Inventory.date(last)+
                (current.host.isEmpty()?" • проверяю локальный обмен":" • запрашиваю новый профиль"));
            try { bytes=link.obtain(current,last); }
            catch(Exception e) {
                link.report(current.host.isEmpty()?"Проверьте папку локального обмена и разрешение на чтение.":
                    "Источник недоступен или отказал в выдаче. Проверьте сервер и авторизацию.");
                return;
            }
            if(!link.current()) return;
            if(bytes==null) {
                link.report("Профиль подтверждён до "+Inventory.date(last)+". Более свежего файла нет.");
                return;
            }
            if(bytes.length>Trial.MAX) throw new IOException();
            Profiles.Report report=Profiles.inspect(Collections.singletonList(bytes));
            if(!report.complete || report.entries.size()!=1) throw new IOException();
            Profiles.Entry next=report.entries.get(0);
            if(!last.appId.equals(next.appId) || !last.team.equals(next.team)) throw new IOException();
            if(!next.expiry.isAfter(last.expiry)) {
                link.report("Срок не увеличился. Повтора нет. На iPhone до "+Inventory.date(last));
                return;
            }
            item=new Trial(current.anchor,bytes);
            Arrays.fill(bytes,(byte)0);
            final Cycle waiting=current.track(next,true);
            item.guard((fresh,anchor,candidate)-> {
                if(!current.anchor.equals(anchor) || !current.matches(fresh.latest(anchor)) ||
                    !waiting.matches(candidate) || !candidate.expiry.isAfter(current.expiry)) return false;
                reserved[0]=swap(store,current,waiting,link);
                return reserved[0] && link.current();
            });
            if(!link.current() || link.execute(item,false)!=54 || !item.preview()) {
                link.report("Проверка файла остановлена. "+item.error()); return;
            }
            if(!link.current() || !current.encoded().equals(store.cycle()) || !item.authorize(Trial.tick())) return;
            int code=link.execute(item,true);
            if(code==56 && reserved[0] && item.verified() && swap(store,waiting,current.track(next,false),link)) {
                link.report("Профиль установлен до "+Inventory.date(next)+
                    ". Полный хеш совпал. Запуск после прежнего срока не проверен.");
            } else if(reserved[0]) {
                link.report("Запись не подтверждена • код "+code+". При подключении сначала проверю результат.");
            } else link.report("Установка отменена до передачи • код "+code+".");
        } catch(Exception e) {
            link.report(reserved[0]?"Результат записи неизвестен. Повтор запрещён.":
                "Недостаточно данных для безопасной записи. Проверьте пару, файл и доступ к хранилищу.");
        } finally {
            if(item!=null) item.close();
            if(bytes!=null) Arrays.fill(bytes,(byte)0);
        }
    }
}
