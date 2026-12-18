package ru.natro.renewallab;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

/** The device replies and time inputs are simulated. No iOS launch is modelled. */
public final class RepeatTest {
    private static final long DAY = 86400000L;
    private final String wire, device, anchor;
    private final long time;
    private int checks;
    private final byte[] a, b, c, sameTime, helper;

    RepeatTest(String[] args) throws Exception {
        time = Long.parseLong(args[0]);
        String team = args[1], bundle = Profiles.TEST + "." + team;
        wire = "OK\n" + bundle + "\t" + team + "." + bundle + "\t" + team + "\t1.1\t2";
        device = args[2];
        a = Files.readAllBytes(Paths.get("dual-reference"));
        b = Files.readAllBytes(Paths.get("dual-fresh"));
        c = Files.readAllBytes(Paths.get("later"));
        sameTime = Files.readAllBytes(Paths.get("equal-time"));
        helper = Files.readAllBytes(Paths.get("helper"));
        anchor = Profiles.digest(a);
    }

    private void expect(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
        checks++;
    }

    private Inventory lookup(List<byte[]> profiles) {
        return Inventory.from(Profiles.inspect(profiles), wire);
    }

    private Trial review(List<byte[]> profiles, byte[] file, long now) {
        Trial trial = new Trial(anchor, file);
        expect(trial.decide(lookup(profiles), profiles, device, now, 0) == null, "preview cannot send");
        return trial;
    }

    private void refuse(List<byte[]> profiles, byte[] file, long now, String reason) {
        Trial trial = review(profiles, file, now);
        expect(!trial.preview() && !trial.authorize(1000) && !trial.submitted(), reason);
        trial.close();
    }

    private Trial acknowledged(List<byte[]> profiles, byte[] file, long now) {
        Trial trial = review(profiles, file, now);
        expect(trial.preview() && trial.authorize(1000), "new explicit consent");
        byte[] data = trial.decide(lookup(profiles), profiles, device, now + 1200, 1200);
        expect(Arrays.equals(file, data), "expected one specific signed file");
        expect(trial.sending() && !trial.sending(), "single handoff");
        expect(trial.accepted() && !trial.verified(), "acknowledgement alone is inconclusive");
        return trial;
    }

    private void check() throws Exception {
        Session s = new Session();
        s.observe("first", "phone", 0);
        expect(s.due(2000), "first route");
        s.handled(3600);
        List<byte[]> initial = Arrays.asList(helper, a);
        List<byte[]> first = Arrays.asList(b, helper, a);
        List<byte[]> second = Arrays.asList(c, b, a, helper);
        Trial ok = acknowledged(initial, b, time);
        expect(ok.checkReadback(Profiles.inspect(first)) && ok.verified(), "A to B");
        ok.close();
        s.observe(null, null, 15000);
        s.observe("flap", "phone", 23000);
        expect(!s.due(26000), "short flap must not repeat a finished check");
        s.observe(null, null, 30000);
        s.observe("next", "phone", 30000 + 3 * DAY);
        expect(s.due(32000 + 3 * DAY), "a new visit allows a read");
        long later = time + 3 * DAY;
        refuse(first, b, later, "unchanged file");
        refuse(first, sameTime, later, "different UUID with equal expiry");
        refuse(first, c, time, "future issuance date");
        refuse(Arrays.asList(b, helper), c, later, "embedded reference absent");
        Trial changed = review(first, c, later);
        expect(changed.authorize(1000), "valid before competing refresh");
        expect(changed.decide(lookup(second), second, device, later, 2000) == null
               && !changed.submitted(), "other client refreshed during confirmation");
        changed.close();
        Trial next = acknowledged(first, c, later);
        expect(next.checkReadback(Profiles.inspect(second)) && next.verified(), "A plus B to C");
        next.close();
        refuse(second, b, later, "rollback");
        refuse(second, c, later, "duplicate second update");
        Trial wrong = acknowledged(initial, b, time);
        expect(!wrong.checkReadback(Profiles.inspect(Arrays.asList(a, helper, sameTime)))
               && !wrong.verified(), "equal expiry is not proof of installation");
        wrong.close();
        // Deliberately report current behaviour, not an invariant for future versions.
        Trial missing = review(initial, b, later);
        System.out.println("B absent on next visit, same B eligible for manual review: " + missing.preview());
        expect(!missing.submitted(), "no unattended send when B vanishes");
        missing.close();
        System.out.println("RepeatTest: " + checks + " checks, synthetic snapshots only, no iOS");
    }

    public static void main(String[] args) throws Exception { new RepeatTest(args).check(); }
}
