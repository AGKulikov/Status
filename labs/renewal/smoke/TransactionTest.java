package ru.natro.renewallab;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

/** Real CMS and XML, synthetic CopyAll and scoped Lookup. No device writes. */
public final class TransactionTest {
    private static int checks;
    private static final long START = 5000;
    private final long now;
    private final String device, other, wire, anchor;
    private final byte[] fresh, reference;
    private final List<byte[]> before;
    private final Profiles.Report after;

    private static void check(boolean success, String step) {
        if (!success) throw new AssertionError(step);
        checks++;
    }
    private static byte[] load(String name) throws IOException {
        try (java.io.InputStream in = Files.newInputStream(Paths.get(name))) {
            return Trial.load(in);
        }
    }
    private TransactionTest(String[] args, String source, String candidate) throws Exception {
        now = Long.parseLong(args[0]);
        String team = args[1], bundle = Profiles.TEST + "." + team;
        wire = "OK\n" + bundle + "\t" + team + "." + bundle + "\t" + team + "\t1.1\t2";
        device = args[2];
        other = args[3];
        reference = load(source);
        anchor = Profiles.digest(reference);
        fresh = load(candidate);
        before = Arrays.asList(load("older"), reference, load("helper"), load("oldest"));
        after = Profiles.inspect(Arrays.asList(reference, fresh, load("helper")));
        check(after.complete && after.entries.size() == 3, "fixture readback");
        Inventory initial = lookup(before);
        check(initial.reference(anchor.substring(0,12)).digest.equals(anchor), "reference among stale records");
    }
    private Inventory lookup(List<byte[]> raw) {
        return Inventory.from(Profiles.inspect(raw), wire);
    }
    private Trial preview() {
        byte[] input = fresh.clone();
        Trial t = new Trial(anchor, input);
        Arrays.fill(input, (byte)0); // Caller releases the import buffer immediately.
        check(t.decide(lookup(before), before, device, now, START) == null, "preview never exports");
        check(t.preview() && !t.submitted() && !t.summary().isEmpty(), "valid preview: " + t.error());
        check(!t.sending() && !t.accepted() && !t.checkReadback(after), "preview cannot skip consent");
        return t;
    }
    private Trial consent() {
        Trial t = preview();
        check(t.authorize(START + 1000) && !t.preview(), "separate consent");
        return t;
    }
    private Trial sent() {
        Trial t = consent();
        byte[] out = t.decide(lookup(before), before, device, now, START + 2000);
        check(Arrays.equals(out, fresh), "byte-exact transfer after second decision");
        check(t.decide(lookup(before), before, device, now, START + 2001) == null, "single-use handoff");
        check(!t.submitted() && !t.accepted(), "no implicit send");
        check(t.sending() && t.submitted() && !t.sending(), "one send");
        check(!t.acknowledged() && !t.checkReadback(after), "no verification before acknowledgement");
        check(t.accepted() && t.acknowledged() && !t.accepted(), "one acknowledgement");
        check(!t.verified(), "acknowledgement alone is insufficient");
        return t;
    }
    private void readback() throws Exception {
        Trial t = sent();
        check(t.checkReadback(after) && t.verified(), "read back exact CMS payload");
        check(!t.checkReadback(after) && !t.sending(), "no duplicate verification or submission");
        for (List<byte[]> raw : Arrays.asList(before, Arrays.asList(load("same-date")),
                Arrays.asList(load("broken-fresh")), Arrays.asList(fresh, new byte[0]))) {
            Trial wrong = sent();
            check(!wrong.checkReadback(Profiles.inspect(raw)) && !wrong.verified(),
                    "missing, different or incomplete response");
            wrong.close();
            check(!wrong.checkReadback(after) && !wrong.sending(), "closed after readback failure");
        }
    }
    private void rejectImport(String name) throws Exception {
        byte[] file = load(name);
        check(Profiles.inspect(Arrays.asList(file)).complete, name + " is a parseable profile");
        Trial t = new Trial(anchor, file);
        check(t.decide(lookup(before), before, device, now, START) == null && !t.preview(),
                name + " must not reach review");
        check(!t.authorize(START + 1) && !t.sending(), name + " must not be sent");
    }
    private void changed(String label, List<byte[]> raw, String result, String phone, long wall, long tick) {
        Trial t = consent();
        Inventory current = Inventory.from(Profiles.inspect(raw), result);
        check(t.decide(current, raw, phone, wall, tick) == null && !t.sending(), label);
        check(t.decide(lookup(before), before, device, now, tick + 1) == null, label + " invalidates consent");
    }
    private void changes() throws Exception {
        for (String n : new String[]{"helper","team","wrong-device","rights","wrong-developer",
                "wrong-signer","broken-fresh","reference","reused-uuid","future","older-creation"})
            rejectImport(n);
        byte[] broken = load("broken-reference");
        List<byte[]> invalid = Arrays.asList(broken);
        Trial bad = new Trial(Profiles.digest(broken), fresh);
        check(bad.decide(lookup(invalid), invalid, device, now, START) == null && !bad.preview(),
                "invalid CMS on the phone");
        long tick = START + 2000;
        changed("device changed", before, wire, other, now, tick);
        changed("device now unidentified", before, wire, "", now, tick);
        changed("device invalid", before, wire, "INVALID", now, tick);
        changed("installation missing", before, "OK", device, now, tick);
        changed("installation changed", before, wire.replace("1.1", "1.2"), device, now, tick);
        changed("lookup unavailable", before, "DENIED", device, now, tick);
        changed("reference missing", Arrays.asList(load("older")), wire, device, now, tick);
        changed("newer profile already present", Arrays.asList(reference, load("newest")), wire, device, now, tick);
        changed("other profile with equal expiry", Arrays.asList(reference, load("same-date")), wire, device, now, tick);
        changed("incomplete CopyAll", Arrays.asList(reference, new byte[0]), wire, device, now, tick);
        changed("consent expired", before, wire, device, now, START + 46001);
        changed("wall clock at expiry", before, wire, device, now + 6 * 86400000L, tick);
        Trial stale = preview();
        check(!stale.authorize(START + 120001), "late review");
        Trial cancelled = consent();
        cancelled.close();
        check(cancelled.decide(lookup(before), before, device, now, tick) == null, "cancelled");
        Trial ambiguous = new Trial(anchor, load("more-devices"));
        check(ambiguous.decide(lookup(before), before, "", now, START) == null && !ambiguous.preview(),
                "missing device ID with multiple candidates");
    }
    private static void nestedProfiles(String[] args) throws Exception {
        TransactionTest dual = new TransactionTest(args, "dual-reference", "dual-fresh");
        Trial sent = dual.sent();
        check(sent.checkReadback(dual.after) && sent.verified(), "nested CMS readback");
        Trial alteredNew = new Trial(dual.anchor, load("dual-different-device"));
        alteredNew.decide(dual.lookup(dual.before), dual.before, dual.device, dual.now, START);
        check(alteredNew.error().startsWith("Новый файл") && !alteredNew.preview(), "safe candidate error");
        TransactionTest invalidOld = new TransactionTest(args, "dual-broken-reference", "dual-fresh");
        Trial alteredOld = new Trial(invalidOld.anchor, invalidOld.fresh);
        alteredOld.decide(invalidOld.lookup(invalidOld.before), invalidOld.before, invalidOld.device, invalidOld.now, START);
        check(alteredOld.error().startsWith("Исходный профиль") && !alteredOld.preview(), "safe phone error");
        for (String name : new String[]{"broken-dual-fresh", "dual-wrong-outer", "dual-wrong-inner",
                "dual-broken-inner", "dual-weak-inner", "dual-trailing", "dual-missing", "dual-stripped"})
            dual.rejectImport(name);
        for (String field : new String[]{"date", "created", "app", "rights", "cert", "device", "uuid",
                "distribution", "extra"})
            dual.rejectImport("dual-different-" + field);
        for (String source : new String[]{"dual-broken-reference", "dual-missing-reference",
                "dual-strong-reference"}) {
            TransactionTest bad = new TransactionTest(args, source, "dual-fresh");
            bad.rejectImport("dual-fresh");
        }
    }
    public static void main(String[] args) throws Exception {
        TransactionTest suite = new TransactionTest(args, "reference", "fresh");
        suite.readback();
        suite.changes();
        nestedProfiles(args);
        for (byte[] input : new byte[][] {new byte[0], {0x30}, {1,2}, new byte[Trial.MAX + 1]}) {
            if (input.length > Trial.MAX) input[0] = 0x30;
            try {
                Trial.load(new ByteArrayInputStream(input));
                throw new AssertionError("invalid input accepted");
            } catch (IOException expected) {
                checks++;
            }
        }
        System.out.println("TransactionTest: " + checks + " checks, synthetic CMS only");
    }
}
