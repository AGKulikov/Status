/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.transfer;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.function.Predicate;

/** Separate single-device, single-use grant. Only the digest is persisted. */
final class DrivePairing {
    private final SecureRandom random = new SecureRandom();
    private final Predicate<String> save;
    private String grant, code;
    private long deadline;
    private int remaining;
    private boolean closed;
    DrivePairing(String hash, Predicate<String> save) {
        this.save = save;
        grant = hash;
    }
    synchronized void start(long now) {
        if (closed) throw new IllegalStateException("Сервер выключен");
        code = String.format(Locale.ROOT, "%08d", random.nextInt(100_000_000));
        deadline = now + 300_000;
        remaining = 5;
    }
    synchronized String pin(long now) { return !closed && remaining > 0 && now < deadline ? code : ""; }
    synchronized long seconds(long now) { return pin(now).isEmpty() ? 0 : (deadline - now + 999) / 1000; }
    synchronized void cancel() { remaining = 0; code = null; }
    synchronized void stop() { closed = true; cancel(); grant = ""; }
    synchronized boolean paired() { return !closed && !grant.isEmpty(); }
    synchronized String pair(String entered, long now) {
        String expected = pin(now);
        if (expected.isEmpty()) return null;
        --remaining;
        if (entered == null || !equal(expected, entered)) return null;
        cancel();
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = hex(bytes);
        String hash = digest(token.getBytes(StandardCharsets.US_ASCII));
        if (!save.test(hash)) {
            grant = "";
            throw new IllegalStateException("Доступ не сохранён");
        }
        grant = hash;
        return token;
    }
    synchronized boolean authorized(String token) {
        return paired() && token != null && token.length() == 64
                && equal(grant, digest(token.getBytes(StandardCharsets.US_ASCII)));
    }
    synchronized boolean revoke() {
        cancel();
        grant = "";
        return save.test("");
    }
    private static boolean equal(String a, String b) {
        return MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
    static String digest(byte[] bytes) {
        try { return hex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
    }
    private static String hex(byte[] bytes) {
        StringBuilder result = new StringBuilder();
        for (byte b : bytes) result.append(Character.forDigit((b >>> 4) & 15, 16))
                .append(Character.forDigit(b & 15, 16));
        return result.toString();
    }
}
