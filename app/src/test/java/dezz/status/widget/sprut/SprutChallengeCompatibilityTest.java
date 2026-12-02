package dezz.status.widget.sprut;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;

import org.junit.Test;
import org.json.JSONObject;

public final class SprutChallengeCompatibilityTest {
    @Test public void successfulIntermediateQuestionIsNotReportedAsAuthenticated() throws Exception {
        for (String type : new String[]{"QUESTION_TYPE_EMAIL", "QUESTION_TYPE_CHALLENGE"}) {
            JSONObject body = new JSONObject().put("status", "ACCOUNT_RESPONSE_SUCCESS")
                    .put("question", new JSONObject().put("type", type).put("data", "private-challenge"));
            String metadata = SprutHubController.authReplyMetadata(new JSONObject().put("result",
                    new JSONObject().put("account", new JSONObject().put("answer", body))), null);
            assertTrue(metadata.contains("response_success=true"));
            assertTrue(metadata.contains("authenticated=false"));
            assertFalse(metadata.contains("private-challenge"));
        }
    }

    @Test public void onlyFinalSuccessfulTokenConfirmsAuthenticationWithoutLoggingIt() throws Exception {
        JSONObject body = new JSONObject().put("status", "ACCOUNT_RESPONSE_SUCCESS");
        JSONObject reply = new JSONObject().put("result",
                new JSONObject().put("account", new JSONObject().put("answer", body)));
        assertTrue(SprutHubController.authReplyMetadata(reply, null).contains("authenticated=false"));
        body.put("token", "private-token");
        String metadata = SprutHubController.authReplyMetadata(reply, null);
        assertTrue(metadata.contains("authenticated=true"));
        assertFalse(metadata.contains("private-token"));
        body.put("status", "ACCOUNT_RESPONSE_FAILED");
        assertTrue(SprutHubController.authReplyMetadata(reply, null).contains("authenticated=false"));
    }

    @Test public void standardBase64RelayOperatorsRequestAFreshChallenge() {
        assertTrue(SprutHubController.hasParserUnsafeProofCharacters("/abc"));
        assertTrue(SprutHubController.hasParserUnsafeProofCharacters("+abc"));
        assertTrue(SprutHubController.hasParserUnsafeProofCharacters(""));
        assertTrue(SprutHubController.hasParserUnsafeProofCharacters("A/+/="));
        assertTrue(SprutHubController.hasParserUnsafeProofCharacters("7/+/="));
        assertFalse(SprutHubController.hasParserUnsafeProofCharacters("A+bc=="));
    }

    @Test public void retriesOnlyTheCloudResultParserRegression() {
        assertTrue(SprutHubController.isChallengeResultParserFailure(
                new SprutHubRpcClient.RpcException(
                        -32602,
                        "Failed to parse: Unknown character format in result: /",
                        null)));
        assertTrue(SprutHubController.isChallengeResultParserFailure(
                new SprutHubRpcClient.RpcException(
                        -32602,
                        "FAILED TO PARSE: unknown CHARACTER FORMAT in RESULT",
                        null)));
    }

    @Test public void wrongPasswordAndUnrelatedProtocolErrorsAreNeverRetried() {
        assertFalse(SprutHubController.isChallengeResultParserFailure(
                new SprutHubRpcClient.RpcException(
                        -32602, "Access denied: wrong answer", null)));
        assertFalse(SprutHubController.isChallengeResultParserFailure(
                new SprutHubRpcClient.RpcException(
                        -32000,
                        "Failed to parse: Unknown character format in result: /",
                        null)));
        assertFalse(SprutHubController.isChallengeResultParserFailure(
                new IOException("connection reset")));
    }
}
