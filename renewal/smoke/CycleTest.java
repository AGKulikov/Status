package ru.natro.renewallab;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Real Trial and CMS checks against simulated device snapshots and durable state.
 * Neither iOS launch, Android storage nor a profile issuer is simulated here. */
public final class CycleTest {
    private static final long DAY = 86400000L;
    private static final String APPLE_HANDLE = "b4de013acd5b64859fce30d9b5771a5b";
    private static final String CHALLENGE = "Apple запрашивает подтверждение. Войдите заново и проверьте код.";
    private final String wire, device, other, team, anchor;
    private final long now;
    private final byte[] a, b, c, equal, helper;
    private int checks;

    private static byte[] fixture(String name) throws IOException {
        return Files.readAllBytes(Paths.get(name));
    }
    private CycleTest(String[] args) throws Exception {
        now = Long.parseLong(args[0]);
        team = args[1];
        device = args[2];
        other = args[3];
        String bundle = Profiles.TEST + "." + team;
        wire = "OK\n" + bundle + "\t" + team + "." + bundle + "\t" + team + "\t1.1\t2";
        a = fixture("dual-reference");
        b = fixture("dual-fresh");
        c = fixture("later");
        equal = fixture("equal-time");
        helper = fixture("helper");
        anchor = Profiles.digest(a);
    }

    private void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
        checks++;
    }
    private Inventory inventory(byte[]... raw) {
        return Inventory.from(Profiles.inspect(Arrays.asList(raw)), wire);
    }
    private static Profiles.Entry entry(byte[] raw) {
        return Profiles.inspect(Collections.singletonList(raw)).entries.get(0);
    }
    private static final class Memory implements Cycle.Store {
        String value = "";
        int writes, failAt;
        public String cycle() { return value; }
        public void saveCycle(String next) throws IOException {
            if (++writes == failAt) throw new IOException("private error");
            value = next;
        }
        Cycle state() throws IOException { return Cycle.decode(value); }
        Memory restart() {
            Memory copy = new Memory();
            copy.value = value;
            return copy;
        }
    }
    private Memory enabled(byte[]... raw) throws Exception {
        Memory store = new Memory();
        check(Cycle.enable(store, inventory(raw), anchor, "", ""), "enable for known pair");
        check(store.state().enabled && !store.state().pending, "no pending attempt at enable");
        return store;
    }
    private void recorded(Memory store, byte[] expected, boolean pending) throws Exception {
        Cycle state = store.state();
        check(state.pending == pending && state.anchor.equals(anchor)
                && state.digest.equals(Profiles.digest(expected)) && state.expiry.equals(entry(expected).expiry),
                "expected checkpoint");
    }

    private enum Fault {
        NONE, READ, SOURCE, CHALLENGE_REQUIRED, EXPIRED, OFFLINE, LATE_AUTH, CANCEL, DISABLE, REGRANT, RESET, DEVICE, LOST_B, TIMEOUT,
        CONNECT_FAIL, REFUSED, BEFORE_ACK, AFTER_ACK, WRONG_READBACK, FALSE_SUCCESS
    }
    private final class Phone implements Cycle.Link {
        final Memory store;
        final byte[] file;
        final byte[][] profiles;
        final long clock;
        final Fault fault;
        byte[] imported;
        int reads, obtains, previews, applies, sends;
        int appleRequests;
        boolean live = true;
        String message = "";

        Phone(Memory store, Fault fault, long clock, byte[] file, byte[]... profiles) {
            this.store = store;
            this.file = file;
            this.profiles = profiles;
            this.fault = fault;
            this.clock = clock;
        }
        public boolean current() { return live; }
        public Inventory read() throws IOException {
            reads++;
            if (fault == Fault.READ) throw new IOException("private error");
            return inventory(profiles);
        }
        public byte[] obtain(Cycle scope, Profiles.Entry latest) throws IOException {
            obtains++;
            check(scope.enabled && !scope.pending && scope.digest.equals(latest.digest),
                    "read back expected profile before fetching");
            if (scope.builtin()) {
                check(APPLE_HANDLE.equals(scope.token) && scope.sameGrant(store),
                        "Apple request uses the current local session handle");
                check(message.contains("запрашиваю профиль у Apple"), "built-in source selected");
                appleRequests++;
                if (fault == Fault.CHALLENGE_REQUIRED) throw new Cycle.SourceFailure(CHALLENGE);
                if (fault == Fault.OFFLINE) throw new Cycle.SourceFailure(2,"Нет сети");
                if (fault == Fault.LATE_AUTH) {
                    try {
                        Cycle.disable(store);
                        check(Cycle.enable(store, inventory(a), anchor, Cycle.BUILTIN, APPLE_HANDLE),"new consent");
                    } catch(Exception e) { throw new IOException(); }
                }
                if(fault == Fault.EXPIRED || fault == Fault.LATE_AUTH) throw new Cycle.SourceFailure(3,"Сеанс отклонён");
            }
            if (fault == Fault.SOURCE) throw new IOException("private error");
            return imported = file == null ? null : file.clone();
        }
        public void report(String safe) {
            check(!safe.contains(team) && !safe.contains(device) && !safe.contains(anchor)
                    && !safe.contains(APPLE_HANDLE) && !safe.contains("private error"), "diagnostic privacy");
            message = safe;
        }
        public int execute(Trial trial, boolean applying) throws Exception {
            if (!applying) {
                previews++;
                check(trial.decide(inventory(profiles), Arrays.asList(profiles), device, clock,
                        Trial.tick()) == null, "preview cannot emit profile");
                if (fault == Fault.CANCEL) live = false;
                if (fault == Fault.DISABLE || fault == Fault.REGRANT) Cycle.disable(store);
                if (fault == Fault.REGRANT)
                    check(Cycle.enable(store,inventory(profiles),anchor,"",""),"new consent, different generation");
                return trial.preview() ? 54 : 55;
            }
            applies++;
            if (fault == Fault.RESET) store.value = ""; // Pair cleared during final checks.
            byte[][] current = fault == Fault.LOST_B ? new byte[][]{a} : profiles;
            long tick = Trial.tick() + (fault == Fault.TIMEOUT ? 60000 : 0);
            byte[] out = trial.decide(inventory(current), Arrays.asList(current),
                    fault == Fault.DEVICE ? other : device, clock + 1000, tick);
            if (out == null) return 55;
            if(fault==Fault.CONNECT_FAIL) return 50;
            if(!trial.sending()) return 55;
            recorded(store, file, true); // Durable before the first socket write.
            check(Arrays.equals(out, file) && trial.submitted() && !trial.sending(), "one exact handoff");
            sends++;
            if(fault==Fault.REFUSED) return 51;
            if (fault == Fault.BEFORE_ACK) throw new IOException("private error");
            check(trial.accepted(), "acknowledgement");
            if (fault == Fault.AFTER_ACK) return 53;
            if (fault == Fault.FALSE_SUCCESS) return 56;
            List<byte[]> result = Arrays.asList(a, helper, fault == Fault.WRONG_READBACK ? equal : out);
            return trial.checkReadback(Profiles.inspect(result)) ? 56 : 53;
        }
    }
    private Phone cycle(Memory store, Fault fault, long clock, byte[] file, byte[]... profiles) {
        Phone phone = new Phone(store, fault, clock, file, profiles);
        Cycle.run(store, phone);
        check(phone.imported == null || Arrays.equals(phone.imported, new byte[phone.imported.length]),
                "import buffer cleared");
        return phone;
    }
    private void normal() throws Exception {
        Memory store = new Memory();
        check(cycle(store, Fault.NONE, now, b, a).reads == 0, "default off");
        check(!Cycle.enable(store, inventory(helper), anchor, "", ""), "no anchor");
        check(!Cycle.enable(store, inventory(a,b,equal), anchor, "", ""), "ambiguous latest");
        check(!Cycle.enable(store, inventory(a), anchor.substring(0,12), "", ""), "short tag insufficient");
        store = enabled(a,helper);
        check(!Cycle.enable(store, inventory(a), anchor, "", ""), "already enabled");
        check(!Cycle.manual(store, inventory(a), anchor, entry(b)), "no parallel manual permission");
        Phone first = cycle(store, Fault.NONE, now, b, a,helper);
        check(first.reads == 1 && first.obtains == 1 && first.previews == 1
                && first.applies == 1 && first.sends == 1, "A to B");
        recorded(store, b, false);
        store = store.restart();
        long later = now + 3 * DAY;
        for (byte[] stale : new byte[][]{null,a,b,equal}) {
            Phone again = cycle(store, Fault.NONE, later, stale, a,helper,b);
            check(again.obtains == 1 && again.previews == 0 && again.sends == 0, "no newer file");
        }
        for (byte[][] absent : new byte[][][]{{a},{b},{a,equal},{a,b,equal},{a,b,c},{a,b,{48,0}}}) {
            Phone missing = cycle(store, Fault.NONE, later, c, absent);
            check(missing.obtains == 0 && missing.sends == 0, "missing anchor, changed or incomplete state");
        }
        Phone race = cycle(store, Fault.LOST_B, later, c, a,b);
        check(race.applies == 1 && race.sends == 0, "B vanished between preview and handoff");
        recorded(store, b, false);
        check(cycle(store, Fault.NONE, later, c, a,b,helper).sends == 1, "B to C");
        recorded(store, c, false);
        check(cycle(store, Fault.NONE, later, c, a,b,c).sends == 0, "no duplicate C");
        Cycle.disable(store);
        check(cycle(store, Fault.NONE, later, c, a,b).reads == 0, "disabled after restart");
        check(!Cycle.enable(store, inventory(a,b), anchor, "", ""), "no reset to older checkpoint");
        check(!Cycle.manual(store, inventory(a,b), anchor, entry(c)), "manual cannot repeat C");
    }
    private void apple() throws Exception {
        Memory login=new Memory();
        check(Cycle.enable(login,inventory(a),anchor,Cycle.BUILTIN,APPLE_HANDLE),"authorize account");
        String old=login.value;
        check(cycle(login,Fault.OFFLINE,now,b,a).sends==0 && old.equals(login.value),"network loss preserves session");
        check(cycle(login,Fault.LATE_AUTH,now,b,a).sends==0 && login.state().enabled
            && !old.equals(login.value),"late error cannot revoke replacement");
        Phone expired=cycle(login,Fault.EXPIRED,now,b,a);
        check(!login.state().enabled && !login.state().builtin() && !login.value.contains(APPLE_HANDLE)
            && expired.sends==0 && expired.message.contains("заново"),"session revocation before next connection");
        check(cycle(login.restart(),Fault.NONE,now,b,a).reads==0,"no background auth loop");
        recorded(login,a,false);
        Memory store = new Memory();
        for (String id : new String[]{"", APPLE_HANDLE.substring(1), APPLE_HANDLE+"0", "z"+APPLE_HANDLE.substring(1)}) {
            try {
                Cycle.enable(store, inventory(a), anchor, Cycle.BUILTIN, id);
                throw new AssertionError("invalid Apple handle accepted");
            } catch (IOException expected) {
                check(store.writes == 0 && store.value.isEmpty(), "invalid handle never stored");
            }
        }
        check(Cycle.enable(store, inventory(a,helper), anchor, "@apple", APPLE_HANDLE), "enable built-in source");
        check(store.state().builtin() && store.state().enabled && !store.state().pending,
                "persist built-in grant before first connection");
        recorded(store,a,false);

        // Two connections, with a new service instance before each. No new grant between renewals.
        store = store.restart();
        Phone first = cycle(store, Fault.NONE, now, b, a,helper);
        check(first.appleRequests == 1 && first.previews == 1 && first.applies == 1 && first.sends == 1
                && first.message.startsWith("Профиль установлен"), "Apple A to B verified");
        recorded(store,b,false);
        store = store.restart();
        long later = now + 3 * DAY;
        Phone second = cycle(store, Fault.NONE, later, c, a,b,helper);
        check(second.appleRequests == 1 && second.previews == 1 && second.applies == 1 && second.sends == 1
                && second.message.startsWith("Профиль установлен"), "Apple B to C verified");
        recorded(store,c,false);
        store = store.restart();
        String checkpoint = store.value;
        Phone duplicate = cycle(store, Fault.NONE, later, c, a,b,c);
        check(duplicate.appleRequests == 1 && duplicate.previews == 0 && duplicate.sends == 0,
                "next connection requests a profile but cannot repeat C");
        check(store.writes == 0 && checkpoint.equals(store.value), "duplicate does not change permission");
        Cycle.disable(store);
        check(!store.state().enabled && !store.state().builtin() && !store.value.contains(APPLE_HANDLE),
                "disable removes Apple handle");
        check(cycle(store.restart(), Fault.NONE, later, c, a,b,c).reads == 0, "no work after revocation");

        store = new Memory();
        check(Cycle.enable(store, inventory(a), anchor, Cycle.BUILTIN, APPLE_HANDLE), "independent test grant");
        store = store.restart();
        checkpoint = store.value;
        Phone blocked = cycle(store, Fault.CHALLENGE_REQUIRED, now, b, a);
        check(blocked.appleRequests == 1 && blocked.obtains == 1 && blocked.previews == 0
                && blocked.applies == 0 && blocked.sends == 0 && blocked.message.equals(CHALLENGE),
                "login challenge reported without fallback or install");
        Phone broken = cycle(store, Fault.NONE, now, fixture("dual-broken-inner"), a);
        check(broken.appleRequests == 1 && broken.sends == 0, "invalid signature from built-in source rejected");
        check(store.writes == 0 && checkpoint.equals(store.value), "failed Apple requests do not advance checkpoint");
        store = store.restart();
        check(cycle(store, Fault.NONE, now, b, a).sends == 1, "fresh verified response allowed on reconnect");
        recorded(store,b,false);
    }
    private void interruptions() throws Exception {
        for (Fault fault : new Fault[]{Fault.BEFORE_ACK, Fault.AFTER_ACK, Fault.WRONG_READBACK,
                Fault.FALSE_SUCCESS, Fault.NONE}) {
            Memory store = enabled(a);
            if (fault == Fault.NONE) store.failAt = 3; // Commit after verified readback fails.
            Phone first = cycle(store, fault, now, b, a);
            check(first.sends == 1 && !first.message.contains("Профиль установлен"), "no unverified success");
            recorded(store, b, true);
            store = store.restart();
            check(cycle(store, Fault.NONE, now, b, a).obtains == 0, "unconfirmed send never repeated");
            check(cycle(store, Fault.NONE, now, b, a,equal).obtains == 0, "same date not enough");
            recorded(store, b, true);
            Phone confirm = cycle(store, Fault.NONE, now, b, a,b);
            check(confirm.obtains == 1 && confirm.sends == 0, "reconcile by read only");
            recorded(store, b, false);
        }
        Memory manual = new Memory();
        check(Cycle.manual(manual, inventory(a), anchor, entry(b)), "manual reservation");
        manual = manual.restart();
        recorded(manual,b,true);
        check(!Cycle.manual(manual, inventory(a), anchor, entry(b)), "no manual replay");
        check(!Cycle.manual(manual, inventory(a), anchor, entry(equal)), "no same-time replacement");
        check(!Cycle.enable(manual, inventory(a), anchor, "", ""), "no rollback via enable");
        check(Cycle.enable(manual, inventory(a,b), anchor, "", ""), "manual confirmed at opt-in");
        recorded(manual,b,false);
    }
    private void failures() throws Exception {
        for(Fault fault:new Fault[]{Fault.CONNECT_FAIL,Fault.REFUSED}) {
            Memory prior=enabled(a);
            check(cycle(prior,fault,now,b,a).sends==(fault==Fault.REFUSED?1:0),"known install refusal");
            recorded(prior,a,false);
            check(cycle(prior.restart(),Fault.NONE,now,b,a).sends==1,"later single renewal still works");
        }
        for (Fault fault : new Fault[]{Fault.READ, Fault.SOURCE, Fault.CANCEL, Fault.DISABLE, Fault.REGRANT,
                Fault.RESET, Fault.DEVICE, Fault.TIMEOUT, Fault.NONE}) {
            Memory store = enabled(a);
            if (fault == Fault.NONE) store.failAt = 2; // No write-ahead, no bytes.
            Phone rejected = cycle(store, fault, now, b, a);
            check(rejected.sends == 0, "send blocked on " + fault);
            if (fault == Fault.RESET) check(store.value.isEmpty(), "pair reset preserved");
            else recorded(store,a,false);
            if (fault == Fault.DISABLE) check(!store.state().enabled, "disable preserved");
        }
        Memory store = enabled(a);
        for (byte[] bad : new byte[][]{helper, fixture("team"), fixture("broken-dual-fresh"),
                fixture("dual-broken-inner"), fixture("dual-wrong-outer"), c, {48,0}, new byte[Trial.MAX+1]}) {
            check(cycle(store, Fault.NONE, now, bad, a).sends == 0, "foreign, invalid, future or oversized input");
            recorded(store,a,false);
        }
        store.value = "corrupt";
        check(cycle(store, Fault.NONE, now, b, a).reads == 0 && store.value.equals("corrupt"),
                "corrupt checkpoint fails closed");
    }
    public static void main(String[] args) throws Exception {
        CycleTest test = new CycleTest(args);
        test.normal();
        test.apple();
        test.interruptions();
        test.failures();
        System.out.println("CycleTest: " + test.checks + " checks, synthetic snapshots and CMS only, no iOS");
    }
}
