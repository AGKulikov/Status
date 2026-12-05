/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.fail;

import org.json.JSONObject;
import org.junit.Test;

import java.io.IOException;

public final class SprutCloudChallengeTest {
    /**
     * Vector generated independently with hash-wasm Argon2id and Node's Ed25519 implementation,
     * matching the direct Argon2id-to-Ed25519 flow in Sprut's current web client.
     */
    @Test public void matchesCurrentSprutWebClientProof() throws Exception {
        JSONObject data = new JSONObject()
                .put("rootSalt", "AAECAwQFBgcICQoLDA0ODw==")
                .put("challenge", "//79/Pv6+fj39vX08/Lx8O/u7ezr6uno5+bl5OPi4eA=")
                .put("kdfParams", "m=32,t=2,p=1");

        assertEquals(
                "ldfelFZ82knxzp4BQR8CuDVx0ggCAcIUvJm/AQvoyA7l/DcsbkZ2n31RlakKq2gw"
                        + "mAumvr3hxLfLlm7zMrkOAA==",
                SprutCloudChallenge.answer("пароль-StatusWidget-2026", data.toString()));
    }

    @Test public void rejectsServerParametersThatCouldExhaustTheHeadUnit() throws Exception {
        JSONObject data = new JSONObject()
                .put("rootSalt", "AAECAwQFBgcICQoLDA0ODw==")
                .put("challenge", "AQIDBAUGBwg=")
                .put("kdfParams", "m=2147483647,t=2,p=1")
                .put("info", "test");
        try {
            SprutCloudChallenge.answer("secret", data.toString());
            fail("Expected an excessive memory cost to be rejected");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("memory cost"));
            assertTrue(!expected.getMessage().contains("secret"));
        }
    }

    @Test public void legacyInfoFieldDoesNotChangeOfficialProof() throws Exception {
        JSONObject withoutInfo = new JSONObject()
                .put("rootSalt", "AAECAwQFBgcICQoLDA0ODw==")
                .put("challenge", "//79/Pv6+fj39vX08/Lx8O/u7ezr6uno5+bl5OPi4eA=")
                .put("kdfParams", "m=32,t=2,p=1");
        JSONObject withLegacyInfo = new JSONObject(withoutInfo.toString())
                .put("info", "legacy client context");

        String missingAnswer = SprutCloudChallenge.answer("secret", withoutInfo.toString());
        String legacyAnswer = SprutCloudChallenge.answer("secret", withLegacyInfo.toString());

        assertEquals(legacyAnswer, missingAnswer);
        assertEquals(64, java.util.Base64.getDecoder().decode(missingAnswer).length);
    }

    @Test public void ignoresUnknownChallengeFields() throws Exception {
        JSONObject base = new JSONObject()
                .put("rootSalt", "AAECAwQFBgcICQoLDA0ODw==")
                .put("challenge", "AQIDBAUGBwg=")
                .put("kdfParams", "m=32,t=2,p=1");
        JSONObject withUnknownFields = new JSONObject(base.toString())
                .put("info", new JSONObject());

        assertEquals(
                SprutCloudChallenge.answer("secret", base.toString()),
                SprutCloudChallenge.answer("secret", withUnknownFields.toString()));
    }

    @Test public void retriesReuseOnlyTheKeyForThisSaltAndCostAndWipeItOnClose() throws Exception {
        JSONObject data = new JSONObject()
                .put("rootSalt", "AAECAwQFBgcICQoLDA0ODw==")
                .put("challenge", "AQIDBAUGBwg=").put("kdfParams", "m=32,t=2,p=1");
        SprutCloudChallenge dialogue = new SprutCloudChallenge("test-password");
        java.lang.reflect.Field key = SprutCloudChallenge.class.getDeclaredField("cachedKey");
        key.setAccessible(true);
        byte[] lastKey;
        try (dialogue) {
            String first = dialogue.sign(data.toString());
            byte[] initialKey = (byte[]) key.get(dialogue);
            data.put("challenge", "AgIDBAUGBwg=");
            String next = dialogue.sign(data.toString());
            assertSame(initialKey, key.get(dialogue));
            assertNotEquals(first, next);
            assertEquals(SprutCloudChallenge.answer("test-password", data.toString()), next);

            data.put("kdfParams", "m=64,t=1,p=1");
            assertEquals(SprutCloudChallenge.answer("test-password", data.toString()),
                    dialogue.sign(data.toString()));
            assertArrayEquals(new byte[32], initialKey);
            data.put("rootSalt", "AQECAwQFBgcICQoLDA0ODw==");
            assertEquals(SprutCloudChallenge.answer("test-password", data.toString()),
                    dialogue.sign(data.toString()));
            lastKey = (byte[]) key.get(dialogue);
        }
        assertArrayEquals(new byte[32], lastKey);
        assertThrows(IOException.class, () -> dialogue.sign(data.toString()));
    }
    @Test public void timingsSeparateDerivationCacheAndSigningWithoutPayload() throws Exception {
        JSONObject data = new JSONObject().put("rootSalt", "AAECAwQFBgcICQoLDA0ODw==")
                .put("challenge", "AQIDBAUGBwg=").put("kdfParams", "m=32,t=2,p=1");
        java.util.List<String> observed = new java.util.ArrayList<>();
        SprutCloudChallenge.TimingObserver observer = (stage, ms, hit) ->
                observed.add(stage + ":" + hit);
        try (SprutCloudChallenge dialogue = new SprutCloudChallenge("timing-secret")) {
            String first = dialogue.sign(data.toString(), System::nanoTime, observer);
            assertEquals(java.util.List.of("parse:false", "derive_init:false", "derive_generate:false",
                    "derive:false", "key:false", "sign:false"), observed);
            observed.clear();
            assertEquals(first, dialogue.sign(data.toString(), System::nanoTime, observer));
            assertEquals(java.util.List.of("parse:false", "key:true", "sign:false"), observed);
            assertEquals(first, dialogue.sign(data.toString(), System::nanoTime,
                    (stage, ms, hit) -> { throw new IllegalStateException("broken diagnostics"); }));
            assertTrue(!observed.toString().contains("timing-secret"));
            assertTrue(!observed.toString().contains(data.getString("rootSalt")));
        }
    }

    @Test public void closingDoesNotWaitForTheTimingObserver() throws Exception {
        JSONObject data = new JSONObject().put("rootSalt", "AAECAwQFBgcICQoLDA0ODw==")
                .put("challenge", "AQIDBAUGBwg=").put("kdfParams", "m=32,t=2,p=1");
        SprutCloudChallenge dialogue = new SprutCloudChallenge("secret");
        java.util.concurrent.CountDownLatch inObserver = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.CountDownLatch release = new java.util.concurrent.CountDownLatch(1);
        java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            java.util.concurrent.Future<?> signed = executor.submit(() -> {
                try { dialogue.sign(data.toString(), System::nanoTime, (stage, ms, hit) -> {
                    if (!"key".equals(stage)) return;
                    inObserver.countDown();
                    try { release.await(3, java.util.concurrent.TimeUnit.SECONDS); }
                    catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
                }); } catch (IOException ignored) { }
            });
            assertTrue(inObserver.await(3, java.util.concurrent.TimeUnit.SECONDS));
            dialogue.close();
            assertThrows(IOException.class, () -> dialogue.sign(data.toString()));
            release.countDown();
            signed.get(3, java.util.concurrent.TimeUnit.SECONDS);
        } finally {
            release.countDown();
            dialogue.close();
            executor.shutdownNow();
        }
    }

    @Test public void workMetricsDistinguishCpuFromElapsedAndExposeOnlyCostAndCacheReason() throws Exception {
        JSONObject data = new JSONObject().put("rootSalt", "AAECAwQFBgcICQoLDA0ODw==")
                .put("challenge", "AQIDBAUGBwg=").put("kdfParams", "m=32,t=2,p=1");
        java.util.List<String> metrics = new java.util.ArrayList<>();
        java.util.List<long[]> durations = new java.util.ArrayList<>();
        java.util.concurrent.atomic.AtomicInteger legacyTimingCalls = new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.atomic.AtomicLong wall = new java.util.concurrent.atomic.AtomicLong();
        java.util.concurrent.atomic.AtomicLong cpu = new java.util.concurrent.atomic.AtomicLong();
        SprutCloudChallenge.TimingObserver observer = new SprutCloudChallenge.TimingObserver() {
            public void onTiming(String stage, long ms, boolean hit) { legacyTimingCalls.incrementAndGet(); }
            public void onWorkTiming(String stage, long ms, long cpuMs, boolean hit) {
                durations.add(new long[]{ms, cpuMs});
                metrics.add(stage + ":" + ms + ":" + cpuMs + ":" + hit);
            }
            public void onKeyParameters(int memory, int iterations, int parallelism, String reason) {
                metrics.add(memory + ":" + iterations + ":" + parallelism + ":" + reason);
            }
        };
        try (SprutCloudChallenge dialogue = new SprutCloudChallenge("private-password")) {
            for (int n = 0; n < 2; n++) {
                assertEquals(SprutCloudChallenge.answer("private-password", data.toString()),
                        dialogue.sign(data.toString(), () -> wall.addAndGet(10_000_000L),
                                () -> cpu.addAndGet(1_000_000L), observer));
            }
            data.put("kdfParams", "m=64,t=2,p=1");
            dialogue.sign(data.toString(), () -> wall.addAndGet(10_000_000L),
                    () -> cpu.addAndGet(1_000_000L), observer);
            data.put("rootSalt", "AQECAwQFBgcICQoLDA0ODw==");
            dialogue.sign(data.toString(), () -> wall.addAndGet(10_000_000L),
                    () -> cpu.addAndGet(1_000_000L), observer);
        }
        assertTrue(metrics.contains("32:2:1:first_derivation"));
        assertTrue(metrics.contains("32:2:1:same_parameters"));
        assertTrue(metrics.contains("64:2:1:cost_changed"));
        assertTrue(metrics.contains("64:2:1:salt_changed"));
        assertEquals(0, legacyTimingCalls.get());
        assertEquals(21, durations.size());
        for (long[] duration : durations) assertTrue(duration[0] > duration[1]);
        assertFalse(metrics.toString().contains("private-password"));
        assertFalse(metrics.toString().contains(data.getString("rootSalt")));
        assertFalse(metrics.toString().contains(data.getString("challenge")));
    }

    @Test public void unavailableCpuClockAndFailingParametersObserverCannotChangeProof() throws Exception {
        JSONObject data = new JSONObject().put("rootSalt", "AAECAwQFBgcICQoLDA0ODw==")
                .put("challenge", "AQIDBAUGBwg=").put("kdfParams", "m=32,t=2,p=1");
        java.util.List<Long> cpuTimes = new java.util.ArrayList<>();
        SprutCloudChallenge.TimingObserver observer = new SprutCloudChallenge.TimingObserver() {
            public void onTiming(String stage, long ms, boolean hit) { }
            public void onWorkTiming(String stage, long ms, long cpuMs, boolean hit) { cpuTimes.add(cpuMs); }
            public void onKeyParameters(int memory, int iterations, int parallelism, String reason) {
                throw new IllegalStateException("observer unavailable");
            }
        };
        try (SprutCloudChallenge dialogue = new SprutCloudChallenge("secret")) {
            assertEquals(SprutCloudChallenge.answer("secret", data.toString()),
                    dialogue.sign(data.toString(), System::nanoTime,
                            () -> { throw new UnsupportedOperationException(); }, observer));
        }
        assertEquals(java.util.List.of(-1L, -1L, -1L, -1L, -1L, -1L), cpuTimes);
    }

    @Test public void diagnosticErrorsCannotFailAuthenticationOrChangeTheProof() throws Exception {
        JSONObject data = new JSONObject().put("rootSalt", "AAECAwQFBgcICQoLDA0ODw==")
                .put("challenge", "AQIDBAUGBwg=").put("kdfParams", "m=32,t=2,p=1");
        java.util.concurrent.atomic.AtomicInteger timings = new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.atomic.AtomicInteger parameters = new java.util.concurrent.atomic.AtomicInteger();
        SprutCloudChallenge.TimingObserver observer = new SprutCloudChallenge.TimingObserver() {
            public void onTiming(String stage, long ms, boolean hit) { }
            public void onWorkTiming(String stage, long ms, long cpuMs, boolean hit) {
                timings.incrementAndGet();
                throw new AssertionError("observer failure");
            }
            public void onKeyParameters(int memory, int iterations, int parallelism, String reason) {
                parameters.incrementAndGet();
                throw new LinkageError("observer linkage failure");
            }
        };
        try (SprutCloudChallenge dialogue = new SprutCloudChallenge("secret")) {
            String expected = SprutCloudChallenge.answer("secret", data.toString());
            for (int n = 0; n < 2; n++) {
                assertEquals(expected, dialogue.sign(data.toString(), System::nanoTime,
                        () -> { throw new AssertionError("cpu clock failure"); }, observer));
            }
        }
        assertEquals(9, timings.get()); // Six first-derivation stages, then three cache-hit stages.
        assertEquals(2, parameters.get());
    }

    @Test public void challengeEqualityUsesDecodedBytesAndWipesEachPreviousCopy() throws Exception {
        JSONObject data = new JSONObject().put("rootSalt", "AAECAwQFBgcICQoLDA0ODw==")
                .put("challenge", "AQIDBAUGBwg=").put("kdfParams", "m=32,t=2,p=1");
        java.util.List<String> changes = new java.util.ArrayList<>();
        SprutCloudChallenge.TimingObserver observer = new SprutCloudChallenge.TimingObserver() {
            public void onTiming(String stage, long ms, boolean hit) { }
            public void onChallenge(boolean previous, boolean changed) { changes.add(previous + ":" + changed); }
        };
        java.lang.reflect.Field retained = SprutCloudChallenge.class.getDeclaredField("previousChallenge");
        retained.setAccessible(true);
        SprutCloudChallenge dialogue = new SprutCloudChallenge("fixture-password");
        byte[] last;
        try (dialogue) {
            String first = dialogue.sign(data.toString(), System::nanoTime, observer);
            byte[] firstCopy = (byte[]) retained.get(dialogue);
            data.put("challenge", "AQIDBAUGBwg"); // Same bytes, legal missing Base64 padding.
            assertEquals(first, dialogue.sign(data.toString(), System::nanoTime, observer));
            assertArrayEquals(new byte[8], firstCopy);
            byte[] secondCopy = (byte[]) retained.get(dialogue);
            data.put("challenge", "AgIDBAUGBwg=");
            assertNotEquals(first, dialogue.sign(data.toString(), System::nanoTime, observer));
            assertArrayEquals(new byte[8], secondCopy);
            last = (byte[]) retained.get(dialogue);
        }
        assertEquals(java.util.List.of("false:false", "true:false", "true:true"), changes);
        assertArrayEquals(new byte[8], last);
        assertEquals(null, retained.get(dialogue));
        assertThrows(IOException.class, () -> dialogue.sign(data.toString(), System::nanoTime, observer));
        assertEquals(null, retained.get(dialogue));
    }

    @Test public void challengeObserverFailureCannotChangeProofOrRetainAfterClose() throws Exception {
        JSONObject data = new JSONObject().put("rootSalt", "AAECAwQFBgcICQoLDA0ODw==")
                .put("challenge", "AQIDBAUGBwg=").put("kdfParams", "m=32,t=2,p=1");
        try (SprutCloudChallenge dialogue = new SprutCloudChallenge("fixture-password")) {
            assertEquals(SprutCloudChallenge.answer("fixture-password", data.toString()),
                    dialogue.sign(data.toString(), System::nanoTime, new SprutCloudChallenge.TimingObserver() {
                        public void onTiming(String stage, long ms, boolean hit) { }
                        public void onChallenge(boolean previous, boolean changed) { throw new AssertionError("sink"); }
                    }));
        }
    }

}
