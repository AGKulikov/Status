/* SPDX-License-Identifier: GPL-3.0-or-later */
package ru.natro.renewallab;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;

/** Production Batch, Trial, CMS verification and checkpoint serialization.
 * Only the profile provider, phone and on-disk storage are simulated. */
public final class BatchTest {
    private static final String HOST="org.example.Notes", CHILD=HOST+".Today";
    private static final String TASKS="org.other.Task-List", FOREIGN="org.foreign.Other";
    private static final String OTHER_TEAM="DEAD123456";
    private static final byte[] SESSION={1,2,3};
    private final String team, device, other;
    private final long now;
    private int checks;

    private BatchTest(String[] args) {
        now=Long.parseLong(args[0]); team=args[1]; device=args[2]; other=args[3];
    }
    private void check(boolean value,String why) {
        if(!value) throw new AssertionError(why);
        checks++;
    }
    private static byte[] fixture(String name) throws IOException {
        return Files.readAllBytes(Paths.get("batch-"+name));
    }
    private static String label(String name) {
        switch(name) {
            case HOST: return "notes";
            case CHILD: return "today";
            case TASKS: return "tasks";
            case FOREIGN: return "foreign";
            default: throw new AssertionError("Unexpected target");
        }
    }
    private static Profiles.Entry entry(byte[] bytes) {
        Profiles.Report r=Profiles.inspectAll(Collections.singletonList(bytes));
        if(!r.complete || r.entries.size()!=1) throw new AssertionError("Invalid CMS fixture");
        return r.entries.get(0);
    }

    // Persist only encoded bytes. Every subsequent read behaves like a service restart.
    private static final class Memory implements BatchState.Store {
        byte[] encoded;
        boolean refuseReserve;
        int reserves,confirms;
        public BatchState batch() throws Exception { return encoded==null?null:BatchState.decode(encoded); }
        public byte[] batchSession(BatchState grant) throws Exception {
            if(!grant.sameGrant(batch())) throw new IOException();
            return SESSION.clone();
        }
        private boolean save(BatchState next) {
            if(next==null) return false;
            encoded=next.encode();
            return true;
        }
        public boolean enableBatch(String team,byte[] session) throws Exception {
            return Arrays.equals(session,SESSION) && save(BatchState.enable(batch(),team));
        }
        public boolean disableBatch(BatchState grant) throws Exception {
            return grant.sameGrant(batch()) && save(batch().disable());
        }
        public boolean reserve(BatchState grant,String bundle,Profiles.Entry next) throws Exception {
            if(refuseReserve || !grant.sameGrant(batch()) || !save(batch().reserve(bundle,next))) return false;
            reserves++;
            return true;
        }
        public boolean confirm(BatchState grant,String bundle,Profiles.Entry installed) throws Exception {
            if(!grant.sameGrant(batch()) || !save(batch().confirm(bundle,installed))) return false;
            confirms++;
            return true;
        }
    }
    private Memory enabled() throws Exception {
        Memory memory=new Memory();
        check(memory.enableBatch(team,SESSION),"explicit batch grant");
        return memory;
    }

    private final class Phone implements Batch.Link {
        final Memory store;
        final Map<String,byte[]> installed=new LinkedHashMap<>(), candidates=new HashMap<>();
        final List<String> requests=new ArrayList<>(), sent=new ArrayList<>();
        final List<byte[]> borrowed=new ArrayList<>();
        String failId="", lostReply="", missing="", faultDevice="";
        boolean wakeReadOnly;
        int failure, previews, applies, logins;
        Phone(Memory store,String... ids) throws Exception {
            this.store=store;
            for(String id:ids) add(id);
        }
        void add(String id) throws Exception {
            installed.put(id,fixture(label(id)+"-old"));
            candidates.put(id,fixture(label(id)+"-new"));
        }
        public boolean current() { return true; }
        public boolean readOnly() { return wakeReadOnly; }
        public BatchInventory readAll() {
            StringBuilder wire=new StringBuilder("ALL");
            for(String bundle:installed.keySet()) {
                if(bundle.equals(missing)) continue;
                String t=bundle.equals(FOREIGN)?OTHER_TEAM:team;
                wire.append('\n').append(bundle).append('\t').append(t).append('.').append(bundle)
                    .append('\t').append(t).append("\t2.4\t9\t").append(bundle.equals(CHILD)?HOST:"");
            }
            return BatchInventory.from(Profiles.inspectAll(raw()),wire.toString());
        }
        private List<byte[]> raw() { return new ArrayList<>(installed.values()); }
        public byte[] request(Profiles.Entry target) throws Exception {
            String id=target.bundle();
            check(team.equals(target.team) && !FOREIGN.equals(id),"no foreign team request");
            check(target.digest.equals(Profiles.digest(installed.get(id))),"request follows exact installation");
            check(!requests.contains(id),"at most one request per ID per visit");
            requests.add(id);
            if(id.equals(failId)) throw new Cycle.SourceFailure(failure,"provider refused");
            byte[] reply=candidates.get(id).clone();
            borrowed.add(reply);
            return reply;
        }
        public void loginRequired() { logins++; }
        public void report(String text) {
            check(!text.contains(team) && !text.contains(OTHER_TEAM) && !text.contains(device),
                    "no team or device ID in diagnostics");
        }
        public int execute(Trial item,boolean applying) throws Exception {
            if(!applying) {
                check(item.decideAll(readAll(),raw(),device,now,Trial.tick())==null,"no bytes during preview");
                if(!item.preview()) return 55;
                previews++;
                return 54;
            }
            applies++;
            check(store!=null,"dry run never applies");
            byte[] outgoing=item.decideAll(readAll(),raw(),faultDevice.isEmpty()?device:other,now,Trial.tick());
            if(outgoing==null) return 55;
            Profiles.Entry next=entry(outgoing);
            String id=next.bundle();
            check(store.batch().pending(id) && store.batch().matches(id,next),"durable per-ID reservation first");
            check(Arrays.equals(outgoing,candidates.get(id)) && !sent.contains(id),"exact bytes once");
            check(item.sending() && !item.sending(),"one JNI handoff");
            sent.add(id);
            check(item.accepted(),"phone acknowledged");
            if(id.equals(lostReply)) return 53;
            installed.put(id,outgoing.clone());
            return item.checkReadback(Profiles.inspectAll(raw()))?56:53;
        }
        void visit() {
            requests.clear(); sent.clear(); borrowed.clear(); previews=applies=logins=0;
            Batch.run(store,this,team,store==null);
            for(byte[] buffer:borrowed) check(Arrays.equals(buffer,new byte[buffer.length]),"wipe provider response");
        }
        void fullBatch() {
            check(requests.size()==3 && requests.containsAll(Arrays.asList(HOST,CHILD,TASKS)),
                    "two independent apps and an extension");
            check(previews==3,"all signed candidates reviewed");
        }
    }
    private void changedFamily() throws Exception {
        Phone phone=new Phone(null,HOST);
        BatchInventory initial=phone.readAll();
        Trial t=Trial.forApp(initial,initial.latest(HOST),fixture("notes-new"),false);
        check(t.decideAll(initial,phone.raw(),device,now,Trial.tick())==null && t.preview(),"batch preview");
        check(t.authorize(Trial.tick()),"batch consent");
        phone.add(CHILD);
        check(t.decideAll(phone.readAll(),phone.raw(),device,now,Trial.tick())==null
              && !t.submitted(),"new child during review aborts the family");
        Trial preview=Trial.forApp(initial,initial.latest(HOST),fixture("notes-new"),true);
        phone.installed.remove(CHILD);
        preview.decideAll(initial,phone.raw(),device,now,Trial.tick());
        check(preview.preview() && !preview.authorize(Trial.tick()),"read-only item cannot be armed");
    }
    private void firstUse() throws Exception {
        Phone preview=new Phone(null,HOST,CHILD,TASKS,FOREIGN);
        check(preview.readAll().eligible.size()==4,"arbitrary apps without Natro Test");
        preview.visit();
        preview.fullBatch();
        check(preview.applies==0 && preview.sent.isEmpty(),"dry run never installs");
        Memory store=enabled();
        Phone phone=new Phone(store,HOST,CHILD,TASKS,FOREIGN);
        phone.visit();
        phone.fullBatch();
        check(phone.sent.size()==3 && phone.sent.indexOf(CHILD)<phone.sent.indexOf(HOST),
                "extension before host");
        check(store.reserves==3 && store.confirms==3 && !store.batch().tracked(FOREIGN),
                "separate confirmed results");
        for(String id:phone.sent)
            check(!store.batch().pending(id) && store.batch().matches(id,entry(phone.installed.get(id))),
                    "checkpoint matches actual readback");
        phone.visit();
        check(phone.requests.size()==3 && phone.sent.isEmpty() && store.reserves==3,
                "reconnect checks every ID without resending the same profile");
        phone.candidates.put(TASKS,fixture("tasks-next"));
        phone.visit();
        check(phone.requests.size()==3 && phone.sent.equals(Collections.singletonList(TASKS))
                && store.confirms==4,"only the newly extended profile is sent");
        check(store.disableBatch(store.batch()),"revoke grant");
        phone.visit();
        check(phone.requests.isEmpty() && phone.sent.isEmpty(),"revoked grant has no work");
    }
    private void families() throws Exception {
        for(String bad:new String[]{"broken","wrong-team","rights","wrong-device","wrong-cert","broken-child"}) {
            Phone phone=new Phone(enabled(),HOST,CHILD,TASKS);
            phone.candidates.put(bad.equals("broken-child")?CHILD:HOST,fixture(bad));
            phone.visit();
            check(phone.sent.equals(Collections.singletonList(TASKS)) && phone.store.reserves==1,
                    "reject entire unsafe family, continue independent application: "+bad);
        }
        Phone absent=new Phone(enabled(),HOST,CHILD,TASKS);
        absent.missing=CHILD;
        absent.visit();
        check(absent.sent.equals(Collections.singletonList(TASKS)),"unresolved extension blocks host");
        Phone denied=new Phone(enabled(),HOST,CHILD,TASKS);
        denied.failId=CHILD; denied.failure=5;
        denied.visit();
        check(denied.sent.equals(Collections.singletonList(TASKS)) && denied.store.batch().enabled,
                "missing App ID affects only its family");
        Phone added=new Phone(enabled(),TASKS);
        added.visit();
        added.add(HOST); added.add(CHILD);
        added.visit();
        check(added.sent.equals(Arrays.asList(CHILD,HOST)),"discover a newly installed app on the next visit");
    }
    private void interrupted() throws Exception {
        Phone phone=new Phone(enabled(),HOST,CHILD);
        phone.lostReply=CHILD;
        phone.visit();
        check(phone.sent.equals(Collections.singletonList(CHILD)) && phone.store.batch().pending(CHILD)
                && !phone.store.batch().tracked(HOST),"uncertain extension prevents host write");
        phone.lostReply="";
        phone.visit();
        check(phone.sent.isEmpty() && phone.store.reserves==1,"uncertain result cannot trigger a duplicate");
        phone.installed.put(CHILD,fixture("today-new"));
        phone.wakeReadOnly=true;
        phone.visit();
        check(!phone.store.batch().pending(CHILD) && phone.requests.isEmpty() && phone.sent.isEmpty(),
                "wake-up readback resolves previous attempt without a request or another send");
        phone.wakeReadOnly=false;
        phone.visit();
        check(phone.sent.equals(Collections.singletonList(HOST)),"only the outstanding host is sent");
        Phone partial=new Phone(enabled(),HOST,CHILD,TASKS);
        partial.lostReply=HOST;
        partial.visit();
        check(partial.store.batch().pending(HOST) && !partial.store.batch().pending(CHILD)
                && partial.store.batch().matches(CHILD,entry(fixture("today-new")))
                && partial.store.batch().matches(TASKS,entry(fixture("tasks-new"))),
                "partial family result leaves independent verified profiles intact");
        partial.visit();
        check(partial.sent.isEmpty() && partial.store.reserves==3,
                "pending host cannot cause other profiles to be sent twice");
        Phone blocked=new Phone(enabled(),TASKS);
        blocked.store.refuseReserve=true;
        blocked.visit();
        check(blocked.applies==1 && blocked.sent.isEmpty(),"storage failure prevents handoff");
        blocked.store.refuseReserve=false;
        blocked.faultDevice=other;
        blocked.visit();
        check(blocked.applies==1 && blocked.sent.isEmpty(),"re-check paired phone before handoff");
        for(int failure:new int[]{2,3}) {
            Phone rejected=new Phone(enabled(),TASKS);
            rejected.failId=TASKS; rejected.failure=failure;
            rejected.visit();
            check(rejected.sent.isEmpty() && rejected.store.batch().enabled==(failure!=3),
                    "only refusal of authorization revokes the grant");
            check(rejected.logins==(failure==3?1:0),"request sign-in only after refused session");
        }
    }
    public static void main(String[] args) throws Exception {
        BatchTest suite=new BatchTest(args);
        suite.changedFamily();
        suite.firstUse();
        suite.families();
        suite.interrupted();
        System.out.println("BatchTest: "+suite.checks+" checks, synthetic CMS and simulated phone only");
    }
}
