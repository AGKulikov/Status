/* SPDX-License-Identifier: GPL-3.0-or-later */
package dezz.status.widget.sprut;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Guards the cloud reconnect fixes added after the HA1132 field regression. */
public final class SprutConnectionRegressionContractTest {
    @Test public void automaticSerialIsSessionOnlyAndClientInfoCannotBlockSnapshot()
            throws Exception {
        String controller = source("SprutHubController.java");
        String selectHub = between(controller,
                "private CompletableFuture<Void> selectHub(",
                "private CompletableFuture<JSONObject> registerClientInfoBestEffort(");

        assertTrue(selectHub.contains("SprutHubSelection.selectForSession("));
        assertTrue(selectHub.contains("selectedSessionSerial = selectedSerial"));
        assertFalse(selectHub.contains("prefs.sprutHubSerial.set("));
        assertTrue(controller.contains("registerClientInfoBestEffort(current)"));
        assertTrue(controller.contains(
                "server.clientInfo was unavailable; continuing with routed snapshot"));
    }

    @Test public void legacyLoginFallbackOnlyCoversTheInitialAuthProbe() throws Exception {
        String controller = source("SprutHubController.java");
        String orchestration = between(controller,
                "private void authenticateAndSync(",
                "private CompletableFuture<String> authenticate(");
        String fallback = between(controller,
                "private CompletableFuture<String> authenticate(",
                "private CompletableFuture<String> authenticateModern(");
        String modernAnswers = between(controller,
                "private CompletableFuture<String> authenticateModern(",
                "private CompletableFuture<String> authenticateLegacy(");

        assertTrue(orchestration.contains("authenticate(current)"));
        assertFalse(orchestration.contains("authenticateLegacy(current, attempt,"));
        assertTrue(fallback.contains("SprutProtocolAdapter.buildAuthParams()"));
        assertTrue(fallback.contains("if (current.isOfficialCloud())"));
        assertTrue(fallback.contains("legacy_login=not_valid"));
        assertTrue(fallback.contains("authenticateLegacy(current, attempt,"));
        assertFalse(modernAnswers.contains("authenticateLegacy(current, attempt,"));
    }

    @Test public void modernLoginAcceptsPasswordProofChallengeWithoutLoggingItsData()
            throws Exception {
        String controller = source("SprutHubController.java");
        String modernAnswers = between(controller,
                "private CompletableFuture<String> authenticateModern(",
                "private CompletableFuture<String> authenticateLegacy(");

        assertTrue(modernAnswers.contains("\"QUESTION_TYPE_PASSWORD\""));
        assertTrue(modernAnswers.contains("\"QUESTION_TYPE_CHALLENGE\""));
        assertTrue(modernAnswers.contains("dialogue.sign(challengeData,"));
        assertTrue(modernAnswers.contains("CompletableFuture.supplyAsync("));
        assertTrue(modernAnswers.contains("restartCloudChallenge("));
        assertRelayGuardBeforeProofSend(modernAnswers, source("SprutProofGuard.java"));
        assertFalse(modernAnswers.contains("JSONObject.quote(answer)"));
        assertFalse(modernAnswers.contains("challengeData +"));
    }

    @Test public void proofGuardContractRejectsBypassAndMissingSlashProtection() throws Exception {
        String modernAnswers = between(source("SprutHubController.java"),
                "private CompletableFuture<String> authenticateModern(",
                "private CompletableFuture<String> authenticateLegacy(");
        String guard = source("SprutProofGuard.java");
        assertRelayGuardBeforeProofSend(modernAnswers, guard);
        assertThrows(AssertionError.class, () -> assertRelayGuardBeforeProofSend(
                modernAnswers.replace("guard != SprutProofGuard.Reason.SAFE",
                        "guard == SprutProofGuard.Reason.SAFE"), guard));
        assertThrows(AssertionError.class, () -> assertRelayGuardBeforeProofSend(
                modernAnswers, guard.replace("proof.indexOf('/') >= 0", "false")));
        assertThrows(AssertionError.class, () -> assertRelayGuardBeforeProofSend(
                modernAnswers.replace("return restartCloudChallenge(", "restartCloudChallenge("), guard));
    }

    private static void assertRelayGuardBeforeProofSend(String answers, String guard) {
        int classify = answers.indexOf("SprutProofGuard.classify(answer)");
        int unsafe = answers.indexOf("if (guard != SprutProofGuard.Reason.SAFE)", classify);
        int restart = answers.indexOf("return restartCloudChallenge(", unsafe);
        int proofSend = answers.indexOf("SprutProtocolAdapter.buildAuthAnswerParams(answer)", classify);
        assertTrue("Every generated proof must be classified", classify >= 0);
        assertTrue("Unsafe proof must return through restart before any proof send",
                unsafe > classify && restart > unsafe && proofSend > restart);
        String unsafeBranch = answers.substring(unsafe, proofSend);
        assertTrue(unsafeBranch.contains("\"local_parser_guard\""));
        assertTrue("Slash anywhere remains forbidden", guard.contains("proof.indexOf('/') >= 0"));
        assertTrue("Non-alphanumeric prefix remains forbidden", guard.contains("boolean prefix = !((first >= 'A'"));
        assertTrue(guard.contains("PREFIX_AND_SLASH"));
        assertTrue(guard.contains("slash ? Reason.SLASH : Reason.SAFE"));
    }

    @Test public void exportedJournalContainsTransportRpcAndStateStages() throws Exception {
        String controller = source("SprutHubController.java");
        String rpc = source("SprutHubRpcClient.java");

        assertTrue(controller.contains("DiagnosticJournal.warn(\"spruthub.state\""));
        assertTrue(rpc.contains("DiagnosticJournal.info(\"spruthub.transport\""));
        assertTrue(rpc.contains("DiagnosticJournal.debug(\"spruthub.rpc\""));
        assertTrue(rpc.contains("response.code()"));
        assertTrue(rpc.contains("diagnosticEndpoint("));
    }

    @Test public void settingsExposeOneTapReturnToAutomaticHubSelection() throws Exception {
        String settings = widgetSource("SprutHubSettingsActivity.java");
        assertTrue(settings.contains("serial.setHint(\"Выбрать автоматически\")"));
        assertTrue(settings.contains("Button autoHub = smallButton(\"Выбрать хаб автоматически\")"));
        int handler = settings.indexOf("autoHub.setOnClickListener(");
        int end = settings.indexOf("});", handler);
        assertTrue(handler >= 0 && end > handler);
        assertTrue(settings.substring(handler, end).contains("serial.setText(\"\")"));
        assertTrue(settings.contains("connectionActions.addView(autoHub,"));
    }

    private static String source(String file) throws Exception {
        Path root = Paths.get("app", "src", "main", "java", "dezz", "status", "widget",
                "sprut");
        if (!Files.isDirectory(root)) {
            root = Paths.get("src", "main", "java", "dezz", "status", "widget", "sprut");
        }
        return new String(Files.readAllBytes(root.resolve(file)), StandardCharsets.UTF_8);
    }

    private static String widgetSource(String file) throws Exception {
        Path root = Paths.get("app", "src", "main", "java", "dezz", "status", "widget");
        if (!Files.isDirectory(root)) {
            root = Paths.get("src", "main", "java", "dezz", "status", "widget");
        }
        return new String(Files.readAllBytes(root.resolve(file)), StandardCharsets.UTF_8);
    }

    private static String between(String source, String start, String end) {
        int from = source.indexOf(start);
        int to = source.indexOf(end, Math.max(0, from + start.length()));
        if (from < 0 || to <= from) {
            throw new AssertionError("Missing range: " + start + " -> " + end);
        }
        return source.substring(from, to);
    }
}
