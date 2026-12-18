/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.renewallab;

import java.util.*;

/** One visit, one team. There is no multi-profile transaction in the phone protocol.
 * Check each family before any handoff, then confirm each extension before its host.
 * Only signed data from a fresh, authenticated snapshot may serve as the reference. */
final class Batch {
    interface Link {
        boolean current();
        BatchInventory readAll() throws Exception;
        byte[] request(Profiles.Entry target) throws Exception;
        int execute(Trial item, boolean applying) throws Exception;
        void report(String text);
        void loginRequired();
        default boolean readOnly() { return false; }
    }

    private final BatchState.Store store;
    private final Link link;
    private final String team;
    private final boolean preview;
    private BatchState grant;
    private BatchInventory initial;
    private final StringBuilder lines=new StringBuilder();
    private int verified, checked, unchanged, failed;

    private Batch(BatchState.Store store,Link link,String team,boolean preview) {
        this.store=store; this.link=link; this.team=team; this.preview=preview;
    }
    static void run(BatchState.Store store,Link link,String team,boolean preview) {
        Batch job=new Batch(store,link,team,preview);
        try { job.run(); }
        catch(Exception failure) {
            if(link.current()) job.finish("Проверка прервана. Перед следующей отправкой нужна сверка с iPhone.");
        }
    }
    private boolean current() throws Exception {
        return link.current() && (preview || grant.sameGrant(store.batch()));
    }
    private void finish(String message) {
        if(link.current()) link.report(message+"\n"+(preview?"Без записи • подходят "+checked:
            "Подтверждено новых профилей "+verified)+" • срок прежний "+unchanged+
            " • проблемных групп "+failed+lines);
    }
    private void note(Profiles.Entry app,String text) {
        lines.append('\n').append(BatchInventory.label(app)).append(" • ").append(text);
    }
    private void run() throws Exception {
        if(team==null || !team.matches("[A-Z0-9]{10}") || !link.current()) return;
        if(!preview) {
            grant=store.batch();
            if(grant==null || !grant.enabled || !team.equals(grant.team)) return;
        }
        initial=link.readAll();
        if(!current()) return;
        if(initial==null || !initial.complete) {
            link.report(initial==null?"iPhone не ответил. Записи нет.":initial.display());
            return;
        }
        Map<String,List<Profiles.Entry>> groups=new LinkedHashMap<>();
        for(Profiles.Entry e:initial.eligible) {
            if(!team.equals(e.team)) { note(e,"другая команда • пропуск"); continue; }
            String parent=initial.parent(e.bundle());
            groups.computeIfAbsent(parent.isEmpty()?e.bundle():parent,k->new ArrayList<>()).add(e);
        }
        if(groups.isEmpty()) {
            link.report("Нет подходящих приложений выбранной команды.\n"+initial.display()); return;
        }
        int index=0;
        for(Map.Entry<String,List<Profiles.Entry>> group:groups.entrySet()) {
            if(!current()) return;
            String host=group.getKey();
            Profiles.Entry root=initial.latest(host);
            if(root==null || !team.equals(root.team)) { failed++; continue; }
            link.report((preview?"Проверка без записи":"Продлить все")+" • "+(++index)+" из "+groups.size()+
                    "\n"+BatchInventory.label(root)+lines);
            if(initial.hasUnresolvedChildren(host)) {
                failed++; note(root,"не удалось подтвердить все расширения • пропуск"); continue;
            }
            List<Profiles.Entry> family=group.getValue();
            family.sort(Comparator.comparing(e->host.equals(e.bundle())));
            int before=verified;
            try {
                if(!process(family)) {
                    failed++;
                    if(verified>before) note(root,"обновлена только часть профилей");
                    else if(family.size()>1) note(root,"группа не завершена");
                }
            } catch(Cycle.SourceFailure e) {
                failed++;
                if(!current()) return;
                if(!preview && (e.code==3 || e.code==4)) {
                    if(store.disableBatch(grant)) link.loginRequired();
                    return;
                }
                note(root,e.getMessage());
                if(e.code!=5 && e.code!=6) { finish("Ошибка источника. Остальные запросы остановлены."); return; }
            }
        }
        if(current()) finish(link.readOnly()?"После сна выполнено только чтение.":
            preview?"Проверка завершена. На iPhone ничего не записано.":
            "Сверка завершена. Запуск приложений проверяется отдельно.");
    }

    private boolean process(List<Profiles.Entry> family) throws Exception {
        Map<Profiles.Entry,Trial> work=new LinkedHashMap<>();
        int size=0;
        try {
            // Resolve interrupted sends from the exact digest and date, before fetching.
            if(!preview) for(Profiles.Entry e:family) {
                String id=e.bundle();
                BatchState state=store.batch();
                if(!grant.sameGrant(state) || !link.current()) return false;
                if(!state.canContinue(id,e)) {
                    note(e,"предыдущая запись не подтверждена • повтор запрещён"); return false;
                }
                if(state.pending(id)) {
                    if(!state.matches(id,e) || !store.confirm(grant,id,e)) return false;
                    note(e,"подтверждена прежняя запись");
                }
            }
            if(link.readOnly()) return true;
            for(Profiles.Entry e:family) {
                if(!current()) return false;
                byte[] source=null;
                try {
                    source=link.request(e);
                    if(!current()) return false;
                    if(source==null || source.length>Trial.MAX || (size+=source.length)>16*Trial.MAX) {
                        note(e,"нет допустимого ответа от источника"); return false;
                    }
                    Profiles.Report r=Profiles.inspectAll(Collections.singletonList(source));
                    if(!r.complete || r.entries.size()!=1 || !e.appId.equals(r.entries.get(0).appId)
                             || !team.equals(r.entries.get(0).team)) {
                        note(e,"профиль не соответствует приложению"); return false;
                    }
                    Profiles.Entry candidate=r.entries.get(0);
                    if(!candidate.expiry.isAfter(e.expiry)) {
                        unchanged++; note(e,"без записи • на iPhone до "+Inventory.date(e)); continue;
                    }
                    Trial trial=Trial.forApp(initial,e,source,preview);
                    work.put(e,trial);
                    if(link.execute(trial,false)!=54 || !trial.preview()) {
                        note(e,"проверка не пройдена • "+trial.error()); return false;
                    }
                    checked++;
                    if(preview) note(e,"подходит до "+Inventory.date(candidate));
                } finally { ApplePortal.wipe(source); }
            }
            if(preview) return true;
            for(Map.Entry<Profiles.Entry,Trial> pair:work.entrySet()) {
                Profiles.Entry e=pair.getKey();
                Trial trial=pair.getValue();
                if(!current()) return false;
                final Profiles.Entry[] sent={null};
                trial.guard((unused,anchor,next)->{
                    if(!current() || !anchor.equals(e.digest) || !team.equals(next.team) ||
                        !e.appId.equals(next.appId) || !next.expiry.isAfter(e.expiry) ||
                        !store.reserve(grant,e.bundle(),next)) return false;
                    sent[0]=next;
                    return current();
                });
                if(!trial.authorize(Trial.tick())) { note(e,"истекло время проверки"); return false; }
                int result=link.execute(trial,true);
                if(!current()) return false;
                if(result!=56 || sent[0]==null || !trial.verified()
                        || !store.confirm(grant,e.bundle(),sent[0])) {
                    note(e,(sent[0]==null?"отправка отменена":"запись не подтверждена")+" • код "+result);
                    return false;
                }
                verified++;
                note(e,"подтверждено до "+Inventory.date(sent[0]));
            }
            return true;
        } finally { for(Trial t:work.values()) t.close(); }
    }
}
