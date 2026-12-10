import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Integration tests for the local HTTP server and its browser-facing API. */
public class DrillionWebAppTest {

    private DrillionWebApp app;
    private HttpClient client;
    private URI baseUri;

    /** Starts a server on a free local port for each test. */
    @BeforeEach
    public void startServer() throws Exception {
        app = new DrillionWebApp(0, QuestionBankLoader.loadDefault());
        app.start();
        baseUri = URI.create("http://127.0.0.1:" + app.getPort());
        client = HttpClient.newHttpClient();
    }

    /** Stops the test server after each test. */
    @AfterEach
    public void stopServer() {
        app.stop();
    }

    @Test
    public void servesTheFrontendFromTheBundledPublicDirectory() throws Exception {
        HttpResponse<String> page = get("/");
        HttpResponse<String> style = get("/style.css");
        HttpResponse<String> script = get("/game.js");

        assertEquals(200, page.statusCode());
        assertTrue(page.body().contains("DRILLION"));
        assertEquals("text/html; charset=utf-8", page.headers()
                .firstValue("Content-Type").orElse(""));
        assertEquals(200, style.statusCode());
        assertEquals(200, script.statusCode());
    }

    @Test
    public void stateAndAnswerEndpointsUpdateTheSession() throws Exception {
        JsonObject initial = getJson("/api/state");
        assertEquals(0, initial.get("roundsCompleted").getAsInt());
        QuestionBank bank = QuestionBankLoader.loadDefault();
        JsonObject opening = initial.getAsJsonObject("currentQuestion");
        int openingId = opening.get("id").getAsInt();
        assertTrue(bank.getFallbackQuestionIds().contains(openingId));
        QuestionNode question = bank.getQuestion(openingId);
        assertEquals(question.getText(), opening.get("text").getAsString());
        assertFalse(initial.has("category"));

        String answer = question.getAcceptedAnswers().iterator().next();
        int score = question.getAnswer(answer).getRarityScore();
        JsonObject correct = postJson("/api/answer", answer);
        assertTrue(correct.get("correct").getAsBoolean());
        assertEquals(score, correct.get("pointsEarned").getAsInt());
        assertEquals(score * 10, correct.get("drillingDepthMeters").getAsInt());
        assertEquals(score * 10, correct.getAsJsonArray("answerHistory").get(0)
                .getAsJsonObject().get("metersDrilled").getAsInt());
        assertEquals(1, correct.get("roundsCompleted").getAsInt());
        assertTrue(correct.getAsJsonObject("currentQuestion").get("id").getAsInt() != openingId);

        JsonObject incorrect = postJson("/api/answer", "not accepted");
        assertFalse(incorrect.get("correct").getAsBoolean());
        assertEquals(1, incorrect.get("roundsCompleted").getAsInt());
        assertEquals(score, incorrect.get("totalScore").getAsInt());
        assertEquals(0, incorrect.get("pointsEarned").getAsInt());
        assertEquals(correct.getAsJsonObject("currentQuestion"),
                incorrect.getAsJsonObject("currentQuestion"));
        assertEquals(correct.getAsJsonArray("answerHistory"),
                incorrect.getAsJsonArray("answerHistory"));
    }

    @Test
    public void timeoutRecordsASkipWithoutAddingPointsOrCorrectAnswers() throws Exception {
        int openingId = getJson("/api/state").getAsJsonObject("currentQuestion").get("id").getAsInt();
        JsonObject timedOut = postJson("/api/timeout", "{}");

        assertFalse(timedOut.get("correct").getAsBoolean());
        assertEquals(0, timedOut.get("pointsEarned").getAsInt());
        assertEquals(0, timedOut.get("drillingDepthMeters").getAsInt());
        assertEquals(0, timedOut.getAsJsonArray("answerHistory").get(0)
                .getAsJsonObject().get("metersDrilled").getAsInt());
        assertEquals(0, timedOut.get("roundsCompleted").getAsInt());
        assertEquals(0, timedOut.get("totalScore").getAsInt());
        assertEquals(1, timedOut.getAsJsonArray("answerHistory").size());
        JsonObject next = timedOut.getAsJsonObject("currentQuestion");
        int nextId = next.get("id").getAsInt();
        QuestionBank bank = QuestionBankLoader.loadDefault();
        assertTrue(nextId != openingId);
        assertTrue(bank.getFallbackQuestionIds().contains(nextId));
        assertEquals(bank.getQuestion(nextId).getText(), next.get("text").getAsString());
    }

    @Test
    public void restartClearsProgressAndDrawsAnotherGenericOpener() throws Exception {
        QuestionBank bank = QuestionBankLoader.loadDefault();
        int openingId = getJson("/api/state").getAsJsonObject("currentQuestion").get("id").getAsInt();
        QuestionNode opening = bank.getQuestion(openingId);
        String answer = opening.getAcceptedAnswers().iterator().next();
        JsonObject branch = postJson("/api/answer", answer);
        assertTrue(branch.get("correct").getAsBoolean());
        int nextId = branch.getAsJsonObject("currentQuestion").get("id").getAsInt();
        assertTrue(bank.getMatchingQuestionIds(answer).contains(nextId));
        assertTrue(nextId != openingId);

        JsonObject restarted = postJson("/api/restart", "{}");
        assertEquals(0, restarted.get("roundsCompleted").getAsInt());
        assertEquals(0, restarted.get("totalScore").getAsInt());
        JsonObject newOpening = restarted.getAsJsonObject("currentQuestion");
        int newId = newOpening.get("id").getAsInt();
        assertTrue(bank.getFallbackQuestionIds().contains(newId));
        assertEquals(bank.getQuestion(newId).getText(), newOpening.get("text").getAsString());
    }

    @Test
    public void completesAfterSevenAnswersAndRejectsAnEighth() throws Exception {
        QuestionBank bank = QuestionBankLoader.loadDefault();
        JsonObject result = getJson("/api/state");
        int score = 0;
        for (int i = 0; i < QuestionBank.GAME_LENGTH; i++) {
            int id = result.getAsJsonObject("currentQuestion").get("id").getAsInt();
            String answer = bank.getQuestion(id).getAcceptedAnswers().iterator().next();
            score += bank.getRarityScore(id, answer);
            result = postJson("/api/answer", answer);
            assertTrue(result.get("correct").getAsBoolean());
        }

        assertTrue(result.get("complete").getAsBoolean());
        assertEquals(7, result.get("roundsCompleted").getAsInt());
        assertEquals(score * 10, result.get("drillingDepthMeters").getAsInt());
        String extraAnswerBody = new com.google.gson.Gson()
                .toJson(java.util.Map.of("answer", "Japan"));
        HttpResponse<String> extraAnswer = post("/api/answer", extraAnswerBody);
        assertEquals(409, extraAnswer.statusCode());
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(baseUri.resolve(path)).GET().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private JsonObject getJson(String path) throws Exception {
        return JsonParser.parseString(get(path).body()).getAsJsonObject();
    }

    private JsonObject postJson(String path, String answer) throws Exception {
        String body = path.equals("/api/restart")
                ? answer
                : new com.google.gson.Gson().toJson(java.util.Map.of("answer", answer));
        return JsonParser.parseString(post(path, body).body()).getAsJsonObject();
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(baseUri.resolve(path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }
}
