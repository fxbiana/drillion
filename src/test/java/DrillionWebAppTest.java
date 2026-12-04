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
import java.util.List;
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
        assertEquals("Name a country.", initial.getAsJsonObject("currentQuestion")
                .get("text").getAsString());
        assertFalse(initial.has("category"));

        JsonObject correct = postJson("/api/answer", "Japan");
        assertTrue(correct.get("correct").getAsBoolean());
        assertEquals(15, correct.get("pointsEarned").getAsInt());
        assertEquals(1, correct.get("roundsCompleted").getAsInt());
        assertEquals("Name a Japanese car manufacturer.",
                correct.getAsJsonObject("currentQuestion").get("text").getAsString());

        JsonObject incorrect = postJson("/api/answer", "not accepted");
        assertFalse(incorrect.get("correct").getAsBoolean());
        assertEquals(1, incorrect.get("roundsCompleted").getAsInt());
        assertEquals(15, incorrect.get("totalScore").getAsInt());
    }

    @Test
    public void timeoutAdvancesTheRoundWithoutChangingScoreOrHistory() throws Exception {
        JsonObject timedOut = postJson("/api/timeout", "{}");

        assertFalse(timedOut.get("correct").getAsBoolean());
        assertEquals(0, timedOut.get("pointsEarned").getAsInt());
        assertEquals(1, timedOut.get("roundsCompleted").getAsInt());
        assertEquals(0, timedOut.get("totalScore").getAsInt());
        assertEquals(0, timedOut.getAsJsonArray("answerHistory").size());
        assertEquals("Name a car manufacturer headquartered outside Japan.",
                timedOut.getAsJsonObject("currentQuestion").get("text").getAsString());
    }

    @Test
    public void restartClearsProgressAndTheAlternateAnswerChangesTheNextQuestion()
            throws Exception {
        JsonObject branch = postJson("/api/answer", "Tuvalu");
        assertEquals("Name a car manufacturer headquartered outside Japan.",
                branch.getAsJsonObject("currentQuestion").get("text").getAsString());

        JsonObject restarted = postJson("/api/restart", "{}");
        assertEquals(0, restarted.get("roundsCompleted").getAsInt());
        assertEquals(0, restarted.get("totalScore").getAsInt());
        assertEquals("Name a country.", restarted.getAsJsonObject("currentQuestion")
                .get("text").getAsString());
    }

    @Test
    public void completesAfterSevenAnswersAndRejectsAnEighth() throws Exception {
        List<String> answers = List.of(
                "Japan", "Subaru", "Orion", "Icarus", "Bessie Coleman",
                "Scott Joplin", "The Entertainer");
        JsonObject result = null;
        for (String answer : answers) {
            result = postJson("/api/answer", answer);
            assertTrue(result.get("correct").getAsBoolean());
        }

        assertTrue(result.get("complete").getAsBoolean());
        assertEquals(7, result.get("roundsCompleted").getAsInt());
        assertEquals(360, result.get("drillingDepthMeters").getAsInt());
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
