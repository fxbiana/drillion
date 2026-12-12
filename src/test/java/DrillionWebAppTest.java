import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Set;
import java.util.stream.Collectors;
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
    public void rejectsNullQuestionBank() {
        assertThrows(IllegalArgumentException.class, () -> new DrillionWebApp(0, null));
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
    public void servesMiningSceneAssetsWithBrowserContentTypes() throws Exception {
        HttpResponse<String> scene = get("/components/mining-scene.js");
        assertEquals(200, scene.statusCode());
        assertEquals("text/javascript; charset=utf-8",
                scene.headers().firstValue("Content-Type").orElse(""));

        HttpResponse<String> drill = get("/assets/drill-art.js");
        assertEquals(200, drill.statusCode());
        assertTrue(drill.body().contains("data:image/png;base64,"));

        HttpResponse<String> font = get("/assets/vt323.css");
        assertEquals(200, font.statusCode());
        assertEquals("text/css; charset=utf-8",
                font.headers().firstValue("Content-Type").orElse(""));

        HttpRequest imageRequest = HttpRequest.newBuilder(
                baseUri.resolve("/assets/continuous-mine.png")).GET().build();
        HttpResponse<byte[]> image = client.send(imageRequest,
                HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(200, image.statusCode());
        assertEquals("image/png", image.headers().firstValue("Content-Type").orElse(""));
        assertTrue(image.body().length > 8);
        assertEquals("PNG", new String(image.body(), 1, 3, StandardCharsets.US_ASCII));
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
    public void timeoutAdvancesTheRoundWithoutAddingPoints() throws Exception {
        int openingId = getJson("/api/state").getAsJsonObject("currentQuestion").get("id").getAsInt();
        JsonObject timedOut = postJson("/api/timeout", "{}");

        assertFalse(timedOut.get("correct").getAsBoolean());
        assertEquals(0, timedOut.get("pointsEarned").getAsInt());
        assertEquals(0, timedOut.get("drillingDepthMeters").getAsInt());
        assertEquals(0, timedOut.getAsJsonArray("answerHistory").get(0)
                .getAsJsonObject().get("metersDrilled").getAsInt());
        assertEquals(1, timedOut.get("roundsCompleted").getAsInt());
        assertEquals(2, timedOut.get("roundNumber").getAsInt());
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
        Set<Integer> crossCategoryMatches = bank.getMatchingQuestionIds(answer).stream()
                .filter(id -> !bank.getQuestion(id).getGroup().equals(opening.getGroup()))
                .filter(id -> bank.getQuestion(id).getAcceptedAnswers().stream().anyMatch(candidate ->
                        java.util.Collections.disjoint(QuestionBank.branchKeywords(answer),
                                QuestionBank.branchKeywords(candidate))))
                .collect(Collectors.toSet());
        if (crossCategoryMatches.isEmpty()) {
            assertTrue(bank.getFallbackQuestionIds().contains(nextId));
        } else {
            assertTrue(crossCategoryMatches.contains(nextId));
        }
        assertFalse(opening.getGroup().equals(bank.getQuestion(nextId).getGroup()));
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
        String previousAnswer = "";
        for (int i = 0; i < QuestionBank.GAME_LENGTH; i++) {
            JsonObject current = result.getAsJsonObject("currentQuestion");
            int id = current.get("id").getAsInt();
            Set<String> blocked = current.get("text").getAsString().contains("cannot contain")
                    ? QuestionBank.branchKeywords(previousAnswer) : Set.of();
            String answer = bank.getQuestion(id).getAcceptedAnswers().stream()
                    .filter(guess -> java.util.Collections.disjoint(blocked, QuestionBank.branchKeywords(guess)))
                    .findFirst().orElseThrow();
            score += bank.getRarityScore(id, answer);
            result = postJson("/api/answer", answer);
            assertTrue(result.get("correct").getAsBoolean());
            previousAnswer = answer;
        }

        assertTrue(result.get("complete").getAsBoolean());
        assertEquals(7, result.get("roundsCompleted").getAsInt());
        assertEquals(score * 10, result.get("drillingDepthMeters").getAsInt());
        String extraAnswerBody = new com.google.gson.Gson()
                .toJson(java.util.Map.of("answer", "Japan"));
        HttpResponse<String> extraAnswer = post("/api/answer", extraAnswerBody);
        assertEquals(409, extraAnswer.statusCode());
        assertEquals(409, post("/api/timeout", "").statusCode());
    }

    @Test
    public void malformedAnswersAndUnsupportedMethodsLeaveTheSessionUnchanged() throws Exception {
        JsonObject initial = getJson("/api/state");
        assertEquals(400, post("/api/answer", "[]").statusCode());
        assertEquals(400, post("/api/answer", "{}").statusCode());
        assertEquals(400, post("/api/answer", "{\"answer\":null}").statusCode());
        assertEquals(400, post("/api/answer", "{\"answer\":7}").statusCode());
        assertEquals(400, post("/api/answer", "{").statusCode());
        for (String endpoint : new String[]{"/api/answer", "/api/timeout", "/api/restart"}) {
            assertEquals(405, get(endpoint).statusCode());
        }
        assertEquals(405, post("/api/state", "").statusCode());
        assertEquals(initial, getJson("/api/state"));
    }

    @Test
    public void sevenTimeoutsFinishTheDiveAndRestartClearsTheLog() throws Exception {
        Set<Integer> questions = new java.util.HashSet<>();
        for (int round = 1; round <= 7; round++) {
            JsonObject before = getJson("/api/state");
            int questionId = before.getAsJsonObject("currentQuestion").get("id").getAsInt();
            assertTrue(questions.add(questionId), "Each round should have a new question");

            HttpResponse<String> response = post("/api/timeout", "");
            assertEquals(200, response.statusCode());
            JsonObject state = JsonParser.parseString(response.body()).getAsJsonObject();
            assertEquals(round, state.get("roundsCompleted").getAsInt());
            assertEquals(round == 7, state.get("complete").getAsBoolean());
            assertEquals(0, state.get("totalScore").getAsInt());
            assertEquals(0, state.get("drillingDepthMeters").getAsInt());
            assertEquals(round, state.getAsJsonArray("answerHistory").size());
            JsonObject entry = state.getAsJsonArray("answerHistory").get(round - 1)
                    .getAsJsonObject();
            assertEquals(questionId, entry.get("questionId").getAsInt());
            assertEquals(0, entry.get("pointsEarned").getAsInt());
        }

        JsonObject finished = getJson("/api/state");
        assertEquals(409, post("/api/timeout", "").statusCode());
        assertEquals(finished, getJson("/api/state"));

        JsonObject restarted = postJson("/api/restart", "");
        assertFalse(restarted.get("complete").getAsBoolean());
        assertEquals(0, restarted.get("roundsCompleted").getAsInt());
        assertEquals(0, restarted.getAsJsonArray("answerHistory").size());
        assertEquals(restarted, getJson("/api/state"));
    }

    @Test
    public void unknownFrontendResourcesReturnNotFound() throws Exception {
        assertEquals(404, get("/missing.js").statusCode());
        assertEquals(404, get("/missing.txt").statusCode());
        assertEquals(405, post("/", "").statusCode());
    }

    @Test
    public void partialAnswerOffersCorrectionWithoutChangingTheRound() throws Exception {
        startAtQuestion(11);
        JsonObject before = getJson("/api/state");
        String canonical = "Beyoncé";

        for (String guess : new String[]{" BEYO ", "beyonc", "beyonnce", "beyonze", "beoynce"}) {
            JsonObject suggested = postJson("/api/answer", guess);
            assertFalse(suggested.get("correct").getAsBoolean());
            assertEquals(0, suggested.get("pointsEarned").getAsInt());
            assertEquals(canonical, suggested.get("suggestedAnswer").getAsString());
            assertEquals(before, getJson("/api/state"));
        }

        assertFalse(postJson("/api/answer", "Bey").has("suggestedAnswer"));
        JsonObject accepted = postJson("/api/answer", canonical);
        assertTrue(accepted.get("correct").getAsBoolean());
        assertEquals(1, accepted.get("roundsCompleted").getAsInt());
        assertFalse(accepted.has("suggestedAnswer"));
    }

    @Test
    public void phraseInsideAnswerOffersCorrectionWithoutChangingTheRound() throws Exception {
        startAtQuestion(97);
        JsonObject before = getJson("/api/state");

        JsonObject suggested = postJson("/api/answer", "new south");
        assertFalse(suggested.get("correct").getAsBoolean());
        assertEquals(0, suggested.get("pointsEarned").getAsInt());
        String canonical = suggested.get("suggestedAnswer").getAsString();
        assertEquals("Art Gallery of New South Wales", canonical);
        assertEquals(before, getJson("/api/state"));

        JsonObject accepted = postJson("/api/answer", canonical);
        assertTrue(accepted.get("correct").getAsBoolean());
        assertEquals(1, accepted.get("roundsCompleted").getAsInt());
    }

    private void startAtQuestion(int questionId) throws Exception {
        QuestionBank catalog = QuestionBankLoader.loadDefault();
        var questions = new HashMap<Integer, QuestionNode>();
        for (int id : catalog.getQuestionIds()) {
            questions.put(id, catalog.getQuestion(id));
        }
        app.stop();
        app = new DrillionWebApp(0, new QuestionBank(questions, Set.of(questionId)));
        app.start();
        baseUri = URI.create("http://127.0.0.1:" + app.getPort());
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
