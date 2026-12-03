/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import org.junit.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

public class SprutProofGuardTest {
    @Test public void finiteReasonsPreserveEveryBase64PrefixAndBodyDecision() {
        String alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/=";
        for (int a = 0; a < alphabet.length(); a++) {
            for (int b = 0; b < alphabet.length(); b++) {
                String proof = "" + alphabet.charAt(a) + alphabet.charAt(b) + "==";
                boolean unsafe = a >= 62 || alphabet.charAt(b) == '/';
                assertEquals(proof, unsafe, SprutProofGuard.classify(proof) != SprutProofGuard.Reason.SAFE);
            }
        }
        assertEquals(SprutProofGuard.Reason.EMPTY, SprutProofGuard.classify(""));
        assertEquals(SprutProofGuard.Reason.PREFIX, SprutProofGuard.classify("+abc=="));
        assertEquals(SprutProofGuard.Reason.SLASH, SprutProofGuard.classify("A/bc=="));
        assertEquals(SprutProofGuard.Reason.PREFIX_AND_SLASH, SprutProofGuard.classify("/+bc=="));
        assertEquals(SprutProofGuard.Reason.SAFE, SprutProofGuard.classify("A+bc=="));
    }

    @Test public void terminalCountersKeepLimitAndExposeNoProofOrChallengeData() throws Exception {
        List<String> lines = new ArrayList<>();
        SprutAuthAttempt auth = new SprutAuthAttempt(1, 2, () -> 10L, lines::add, () -> {});
        for (int n = 0; n <= 24; n++) {
            auth.beginProof();
            auth.observeChallenge(n != 0, false);
            auth.observeGuard(SprutProofGuard.classify("A/private-proof=="));
            if (n < 24) auth.reserveRestart();
        }
        SprutAuthAttempt.RetryLimitException error = assertThrows(
                SprutAuthAttempt.RetryLimitException.class, auth::reserveRestart);
        auth.fail(error, "compatibility_retry_limit");
        String last = lines.get(lines.size() - 1);
        assertTrue(last, last.contains("proof_attempt=25, fresh_challenge_restarts=24"));
        assertTrue(last, last.contains("guard_slash=25"));
        assertTrue(last, last.contains("challenge_repeated=24, challenge_changed=0"));
        assertFalse(lines.toString().contains("private-proof"));
        assertEquals(45000L, SprutAuthAttempt.DEADLINE_MS);
    }
    @Test public void brokenGuardDiagnosticsCannotAbortTheNextProofOrSuccessfulOutcome() throws Exception {
        SprutAuthAttempt auth = new SprutAuthAttempt(1, 2, () -> 10L,
                line -> { throw new AssertionError("diagnostic sink"); }, () -> {});
        auth.beginProof();
        auth.observeChallenge(false, false);
        auth.observeGuard(SprutProofGuard.Reason.PREFIX);
        assertEquals(1, auth.reserveRestart());
        auth.beginProof();
        auth.observeChallenge(true, true);
        auth.observeGuard(SprutProofGuard.Reason.SAFE);
        auth.succeed("fixture-token");
        assertEquals("fixture-token", auth.result.join());
    }

}
