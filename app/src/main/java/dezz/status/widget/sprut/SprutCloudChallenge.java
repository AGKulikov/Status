/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import org.bouncycastle.crypto.generators.Argon2BytesGenerator;
import org.bouncycastle.crypto.params.Argon2Parameters;
import org.bouncycastle.math.ec.rfc8032.Ed25519;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.LongSupplier;
import java.util.function.Consumer;

/**
 * Answers the proof-of-password challenge used by Sprut's current cloud client.
 *
 * <p>The server-provided salt and KDF settings are public authentication parameters. Password
 * bytes and derived keys remain local. The temporary key is scoped to one authentication dialogue.</p>
 */
final class SprutCloudChallenge implements AutoCloseable {
    private static final int DERIVED_KEY_BYTES = 32;
    private static final int MAX_QUESTION_DATA_CHARS = 16_384;
    private static final int MAX_BINARY_FIELD_BYTES = 4_096;
    private static final int MAX_MEMORY_KIB = 262_144;
    private static final int MAX_ITERATIONS = 16;
    private static final int MAX_PARALLELISM = 16;

    private String password;
    private byte[] cachedKey;
    private byte[] cachedSalt;
    private KdfSettings cachedSettings;
    private byte[] previousChallenge; // Bounded to MAX_BINARY_FIELD_BYTES; dialogue lifetime only.

    SprutCloudChallenge(String password) {
        this.password = Objects.requireNonNull(password, "password");
    }

    static String answer(String password, String questionData) throws IOException {
        try (SprutCloudChallenge dialogue = new SprutCloudChallenge(password)) {
            return dialogue.sign(questionData);
        }
    }

    interface TimingObserver {
        void onTiming(String stage, long durationMs, boolean cacheHit);
        default void onWorkTiming(String stage, long durationMs, long cpuMs, boolean cacheHit) {
            onTiming(stage, durationMs, cacheHit);
        }
        default void onChallenge(boolean previous, boolean changed) { }
        default void onKeyParameters(int memoryKib, int iterations, int parallelism,
                                     String cacheReason) { }
        default void onMonitorWait(String stage, long waitMs) { }
    }

    String sign(String questionData) throws IOException {
        return sign(questionData, System::nanoTime, null);
    }

    String sign(String questionData, LongSupplier nanos, TimingObserver observer) throws IOException {
        return sign(questionData, nanos, () -> -1L, observer);
    }

    String sign(String questionData, LongSupplier nanos, LongSupplier cpuNanos,
                TimingObserver observer) throws IOException {
        return sign(questionData, nanos, cpuNanos, observer, Runnable::run);
    }

    String sign(String questionData, LongSupplier nanos, LongSupplier cpuNanos,
                TimingObserver observer, Consumer<Runnable> derivationWork) throws IOException {
        long parseStarted = nanos.getAsLong();
        long parseCpuStarted = cpuTime(cpuNanos);
        if (questionData == null || questionData.isEmpty()
                || questionData.length() > MAX_QUESTION_DATA_CHARS) {
            throw invalid("question data is missing or too large");
        }

        final JSONObject data;
        try {
            data = new JSONObject(questionData);
        } catch (JSONException malformed) {
            throw invalid("question data is not valid JSON", malformed);
        }

        byte[] rootSalt = decode(data, "rootSalt");
        byte[] challenge = decode(data, "challenge");
        KdfSettings settings = KdfSettings.parse(requiredString(data, "kdfParams"));
        if (rootSalt.length < 8 || rootSalt.length > MAX_BINARY_FIELD_BYTES) {
            throw invalid("rootSalt length is outside the supported range");
        }
        if (challenge.length == 0 || challenge.length > MAX_BINARY_FIELD_BYTES) {
            throw invalid("challenge length is outside the supported range");
        }

        timing(observer, "parse", nanos.getAsLong() - parseStarted,
                cpuDelta(cpuNanos, parseCpuStarted), false);
        observeChallenge(challenge, observer);
        byte[] argonResult = keyFor(rootSalt, settings, nanos, cpuNanos, observer, derivationWork);
        byte[] signature = new byte[Ed25519.SIGNATURE_SIZE];
        long signStarted = nanos.getAsLong();
        long signCpuStarted = cpuTime(cpuNanos);
        try {
            Ed25519.sign(argonResult, 0, challenge, 0, challenge.length, signature, 0);
            String proof = Base64.getEncoder().encodeToString(signature);
            timing(observer, "sign", nanos.getAsLong() - signStarted,
                    cpuDelta(cpuNanos, signCpuStarted), false);
            return proof;
        } catch (RuntimeException failure) {
            throw invalid("cryptographic proof failed", failure);
        } finally {
            Arrays.fill(argonResult, (byte) 0);
            Arrays.fill(signature, (byte) 0);
        }
    }

    private void observeChallenge(byte[] challenge, TimingObserver observer) {
        if (observer == null) return;
        try {
            final boolean previous, changed;
            synchronized (this) {
                if (password == null) return;
                previous = previousChallenge != null;
                changed = previous && !Arrays.equals(previousChallenge, challenge);
                byte[] next = challenge.clone();
                if (previousChallenge != null) Arrays.fill(previousChallenge, (byte) 0);
                previousChallenge = next;
            }
            // No challenge bytes/hash leave this object; a failed observer cannot affect signing.
            observer.onChallenge(previous, changed);
        } catch (Throwable ignored) { /* Diagnostic comparison is fail-open. */ }
    }

    private byte[] keyFor(byte[] salt, KdfSettings settings, LongSupplier nanos, LongSupplier cpuNanos,
                          TimingObserver observer, Consumer<Runnable> derivationWork) throws IOException {
        long keyStarted = nanos.getAsLong();
        long keyCpuStarted = cpuTime(cpuNanos);
        byte[] passwordBytes;
        byte[] reused = null;
        final String cacheReason;
        final long lookupWait;
        long lookupWaiting = nanos.getAsLong();
        synchronized (this) {
            lookupWait = nanos.getAsLong() - lookupWaiting;
            if (password == null) throw invalid("authentication dialogue closed");
            if (password.isEmpty()) throw invalid("password is empty");
            if (settings.sameAs(cachedSettings) && Arrays.equals(cachedSalt, salt)) {
                reused = cachedKey.clone();
                passwordBytes = null;
                cacheReason = "same_parameters";
            } else {
                passwordBytes = password.getBytes(StandardCharsets.UTF_8);
                cacheReason = cachedKey == null ? "first_derivation"
                        : !settings.sameAs(cachedSettings) ? "cost_changed" : "salt_changed";
            }
        }
        monitorTiming(observer, "key_lookup", lookupWait);
        if (observer != null) {
            try { observer.onKeyParameters(settings.memoryKib, settings.iterations,
                    settings.parallelism, cacheReason); }
            catch (Throwable ignored) { /* Diagnostics do not alter key selection. */ }
        }
        if (reused != null) {
            timing(observer, "key", nanos.getAsLong() - keyStarted,
                    cpuDelta(cpuNanos, keyCpuStarted), true);
            return reused;
        }
        // Derivation can be slow. Closing a socket on the UI thread must never wait for it.
        byte[] key = new byte[DERIVED_KEY_BYTES];
        try {
            Argon2Parameters parameters = new Argon2Parameters.Builder(Argon2Parameters.ARGON2_id)
                    .withVersion(Argon2Parameters.ARGON2_VERSION_13)
                    .withMemoryAsKB(settings.memoryKib)
                    .withIterations(settings.iterations)
                    .withParallelism(settings.parallelism)
                    .withSalt(salt)
                    .build();
            long deriveStarted = nanos.getAsLong();
            long deriveCpuStarted = cpuTime(cpuNanos);
            derivationWork.accept(() -> {
                long initStarted = nanos.getAsLong();
                long initCpuStarted = cpuTime(cpuNanos);
                Argon2BytesGenerator argon2 = new Argon2BytesGenerator();
                try { argon2.init(parameters); }
                finally {
                    timing(observer, "derive_init", nanos.getAsLong() - initStarted,
                            cpuDelta(cpuNanos, initCpuStarted), false);
                }
                long fillStarted = nanos.getAsLong();
                long fillCpuStarted = cpuTime(cpuNanos);
                // In BC 1.85 generateBytes includes allocation, fill, digest and zeroisation.
                // parallelism is Argon2 lanes, not a claim about additional CPU threads.
                try { argon2.generateBytes(passwordBytes, key); }
                finally {
                    timing(observer, "derive_generate", nanos.getAsLong() - fillStarted,
                            cpuDelta(cpuNanos, fillCpuStarted), false);
                }
            });
            timing(observer, "derive", nanos.getAsLong() - deriveStarted,
                    cpuDelta(cpuNanos, deriveCpuStarted), false);
            long publishWaiting = nanos.getAsLong();
            final long publishWait;
            synchronized (this) {
                publishWait = nanos.getAsLong() - publishWaiting;
                if (password == null) throw invalid("authentication dialogue closed");
                if (cachedKey != null) Arrays.fill(cachedKey, (byte) 0);
                cachedKey = key.clone();
                cachedSalt = salt;
                cachedSettings = settings;
            }
            monitorTiming(observer, "key_publish", publishWait);
            timing(observer, "key", nanos.getAsLong() - keyStarted,
                    cpuDelta(cpuNanos, keyCpuStarted), false);
            return key;
        } catch (IOException | RuntimeException failure) {
            Arrays.fill(key, (byte) 0);
            if (failure instanceof IOException) throw (IOException) failure;
            throw invalid("cryptographic proof failed", failure);
        } finally {
            Arrays.fill(passwordBytes, (byte) 0);
        }
    }

    private static long cpuTime(LongSupplier clock) {
        try { return clock.getAsLong(); }
        catch (Throwable unavailable) { return -1L; }
    }

    private static void monitorTiming(TimingObserver observer, String stage, long nanos) {
        if (observer == null) return;
        try { observer.onMonitorWait(stage, Math.max(0L, nanos / 1_000_000L)); }
        catch (Throwable ignored) { /* No monitor is held while reporting. */ }
    }

    private static long cpuDelta(LongSupplier clock, long started) {
        long ended = cpuTime(clock);
        return started < 0L || ended < started ? -1L : ended - started;
    }

    private static void timing(TimingObserver observer, String stage, long nanos,
                               long cpuNanos, boolean hit) {
        if (observer == null) return;
        try { observer.onWorkTiming(stage, Math.max(0L, nanos / 1_000_000L),
                cpuNanos < 0L ? -1L : cpuNanos / 1_000_000L, hit); }
        catch (Throwable ignored) { /* Diagnostics cannot change a cryptographic result. */ }
    }

    @Override public synchronized void close() {
        if (cachedKey != null) Arrays.fill(cachedKey, (byte) 0);
        cachedKey = null;
        if (previousChallenge != null) Arrays.fill(previousChallenge, (byte) 0);
        previousChallenge = null;
        cachedSalt = null;
        cachedSettings = null;
        password = null;
    }

    private static byte[] decode(JSONObject data, String name) throws IOException {
        String encoded = requiredString(data, name);
        try {
            byte[] decoded = Base64.getDecoder().decode(encoded);
            if (decoded.length > MAX_BINARY_FIELD_BYTES) {
                throw invalid(name + " is too large");
            }
            return decoded;
        } catch (IllegalArgumentException malformed) {
            throw invalid(name + " is not valid base64", malformed);
        }
    }

    private static String requiredString(JSONObject data, String name) throws IOException {
        String value = data.optString(name, "");
        if (value.isEmpty()) throw invalid("missing " + name);
        return value;
    }

    private static IOException invalid(String detail) {
        return new IOException("Invalid Sprut.hub password challenge: " + detail);
    }

    private static IOException invalid(String detail, Throwable cause) {
        return new IOException("Invalid Sprut.hub password challenge: " + detail, cause);
    }

    private static final class KdfSettings {
        final int memoryKib;
        final int iterations;
        final int parallelism;

        KdfSettings(int memoryKib, int iterations, int parallelism) {
            this.memoryKib = memoryKib;
            this.iterations = iterations;
            this.parallelism = parallelism;
        }

        boolean sameAs(KdfSettings other) {
            return other != null && memoryKib == other.memoryKib
                    && iterations == other.iterations && parallelism == other.parallelism;
        }

        static KdfSettings parse(String raw) throws IOException {
            Map<String, Integer> values = new LinkedHashMap<>();
            for (String entry : raw.split(",")) {
                String[] pair = entry.trim().split("=", -1);
                if (pair.length != 2) throw invalid("malformed kdfParams");
                String key = pair[0].trim();
                if (!"m".equals(key) && !"t".equals(key) && !"p".equals(key)) continue;
                if (values.containsKey(key)) throw invalid("duplicate kdfParams field " + key);
                try {
                    values.put(key, Integer.parseInt(pair[1].trim()));
                } catch (NumberFormatException malformed) {
                    throw invalid("non-integer kdfParams field " + key, malformed);
                }
            }
            int memory = values.getOrDefault("m", 0);
            int iterations = values.getOrDefault("t", 0);
            int parallelism = values.getOrDefault("p", 0);
            if (parallelism < 1 || parallelism > MAX_PARALLELISM) {
                throw invalid("parallelism is outside the supported range");
            }
            if (iterations < 1 || iterations > MAX_ITERATIONS) {
                throw invalid("iterations are outside the supported range");
            }
            if (memory < 8 * parallelism || memory > MAX_MEMORY_KIB) {
                throw invalid("memory cost is outside the supported range");
            }
            return new KdfSettings(memory, iterations, parallelism);
        }
    }
}
