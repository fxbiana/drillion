import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/**
 * Runs Drillion's local HTTP server and connects browser requests to a game
 * session.
 *
 * <p>The server serves the static files in {@code public/} and provides
 * endpoints to read game state, submit an answer, and restart the session.
 * It uses Java's built-in HTTP server and has no external service dependency.
 */
public final class DrillionWebApp {

    /** JSON encoder used for the small API responses. */
    private static final int METERS_PER_POINT = 10;

    private static final Gson GSON = new Gson();

    /** Server that accepts local browser requests. */
    private final HttpServer server;

    /** Single local game session served by this application. */
    private final GameSession session;

    /**
     * Creates the web app on the requested local port.
     *
     * @param port local TCP port; use 0 to let the operating system select one
     * @param questionBank immutable question bank for the game
     * @throws IOException if the server cannot bind to the requested port
     * @throws IllegalArgumentException if {@code questionBank} is null
     */
    public DrillionWebApp(int port, QuestionBank questionBank) throws IOException {
        if (questionBank == null) {
            throw new IllegalArgumentException("questionBank must not be null");
        }

        this.session = new GameSession(questionBank);
        this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/api/state", this::handleState);
        server.createContext("/api/answer", this::handleAnswer);
        server.createContext("/api/timeout", this::handleTimeout);
        server.createContext("/api/restart", this::handleRestart);
        server.createContext("/", this::handleStaticFile);
    }

    /**
     * Starts accepting browser requests.
     *
     * @modifies this
     * @effects starts the local HTTP server
     * @throws IllegalStateException if the server was already started or stopped
     */
    public void start() {
        server.start();
    }

    /**
     * Stops the server and closes its listening socket.
     *
     * @modifies this
     * @effects closes the listening socket and ends request handling
     */
    public void stop() {
        server.stop(0);
    }

    /**
     * Returns the port the server is using. This is useful when port 0 was
     * supplied to the constructor.
     *
     * @return the bound local port
     */
    public int getPort() {
        return server.getAddress().getPort();
    }

    /**
     * Starts the app on port 8080, or on the port given as the first argument.
     *
     * @param args optional single port number
     * @throws IOException if the local question data cannot be read or the
     *                     server cannot bind to the selected port
     */
    public static void main(String[] args) throws IOException {
        int port = args.length == 0 ? 8080 : Integer.parseInt(args[0]);
        QuestionBank questionBank = QuestionBankLoader.loadDefault();
        DrillionWebApp app = new DrillionWebApp(port, questionBank);
        app.start();
        System.out.println("Drillion is running at http://127.0.0.1:" + app.getPort());
        System.out.println("Press Ctrl+C to stop the server.");
    }

    /** Handles GET /api/state. */
    private void handleState(HttpExchange exchange) throws IOException {
        try {
            if (!"GET".equals(exchange.getRequestMethod())) {
                sendError(exchange, 405, "Use GET for this endpoint.");
                return;
            }
            synchronized (session) {
                sendJson(exchange, 200, stateJson());
            }
        } finally {
            exchange.close();
        }
    }

    /** Handles POST /api/answer with a JSON object containing an answer string. */
    private void handleAnswer(HttpExchange exchange) throws IOException {
        try {
            if (!"POST".equals(exchange.getRequestMethod())) {
                sendError(exchange, 405, "Use POST for this endpoint.");
                return;
            }

            JsonObject request;
            try {
                String body = new String(
                        exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                JsonElement parsed = JsonParser.parseString(body);
                if (!parsed.isJsonObject()) {
                    sendError(exchange, 400, "Request body must be a JSON object.");
                    return;
                }
                request = parsed.getAsJsonObject();
            } catch (JsonParseException exception) {
                sendError(exchange, 400, "Request body must contain valid JSON.");
                return;
            }

            JsonElement answerElement = request.get("answer");
            if (answerElement == null || !answerElement.isJsonPrimitive()
                    || !answerElement.getAsJsonPrimitive().isString()) {
                sendError(exchange, 400, "The answer field must be a string.");
                return;
            }
            String answer = answerElement.getAsString();

            synchronized (session) {
                if (session.isComplete()) {
                    sendError(exchange, 409, "This game is complete. Restart to play again.");
                    return;
                }

                int previousScore = session.getTotalScore();
                boolean correct = session.submitAnswer(answer);
                int pointsEarned = session.getTotalScore() - previousScore;

                JsonObject response = stateJson();
                response.addProperty("correct", correct);
                response.addProperty("pointsEarned", pointsEarned);
                if (!correct && !session.usesBlockedWord(answer)) {
                    session.getCurrentQuestion().suggestAnswer(answer)
                            .filter(suggestion -> !session.usesBlockedWord(suggestion))
                            .ifPresent(suggestion -> response.addProperty("suggestedAnswer", suggestion));
                }
                sendJson(exchange, 200, response);
            }
        } finally {
            exchange.close();
        }
    }

    /** Handles POST /api/timeout. */
    private void handleTimeout(HttpExchange exchange) throws IOException {
        try {
            if (!"POST".equals(exchange.getRequestMethod())) {
                sendError(exchange, 405, "Use POST for this endpoint.");
                return;
            }

            synchronized (session) {
                if (session.isComplete()) {
                    sendError(exchange, 409, "This game is complete. Restart to play again.");
                    return;
                }

                session.submitTimeout();
                JsonObject response = stateJson();
                response.addProperty("correct", false);
                response.addProperty("pointsEarned", 0);
                sendJson(exchange, 200, response);
            }
        } finally {
            exchange.close();
        }
    }

    /** Handles POST /api/restart. */
    private void handleRestart(HttpExchange exchange) throws IOException {
        try {
            if (!"POST".equals(exchange.getRequestMethod())) {
                sendError(exchange, 405, "Use POST for this endpoint.");
                return;
            }
            synchronized (session) {
                session.restart();
                sendJson(exchange, 200, stateJson());
            }
        } finally {
            exchange.close();
        }
    }

    /** Serves only the app's known static files from the bundled public folder. */
    private void handleStaticFile(HttpExchange exchange) throws IOException {
        try {
            if (!"GET".equals(exchange.getRequestMethod())) {
                sendText(exchange, 405, "Method not allowed.", "text/plain; charset=utf-8");
                return;
            }

            String path = exchange.getRequestURI().getPath();
            String fileName;
            if ("/".equals(path)) {
                fileName = "index.html";
            } else {
                fileName = path.substring(1);
            }

            String contentType = contentTypeFor(fileName);
            if (contentType == null) {
                sendText(exchange, 404, "Not found.", "text/plain; charset=utf-8");
                return;
            }

            try (InputStream input = getClass().getResourceAsStream("/public/" + fileName)) {
                if (input == null) {
                    sendText(exchange, 404, "Not found.", "text/plain; charset=utf-8");
                    return;
                }
                byte[] content = input.readAllBytes();
                exchange.getResponseHeaders().set("Content-Type", contentType);
                exchange.sendResponseHeaders(200, content.length);
                try (OutputStream output = exchange.getResponseBody()) {
                    output.write(content);
                }
            }
        } finally {
            exchange.close();
        }
    }

    /** Creates a JSON snapshot of the current session. */
    private JsonObject stateJson() {
        JsonObject state = new JsonObject();
        state.addProperty("roundsCompleted", session.getRoundsCompleted());
        state.addProperty("roundNumber", Math.min(QuestionBank.GAME_LENGTH,
                session.getRoundsCompleted() + 1));
        state.addProperty("totalScore", session.getTotalScore());
        state.addProperty("metersPerPoint", METERS_PER_POINT);
        state.addProperty("drillingDepthMeters", session.getTotalScore() * METERS_PER_POINT);
        state.addProperty("complete", session.isComplete());
        state.addProperty("exhausted", session.isExhausted());

        QuestionNode question = session.getCurrentQuestion();
        JsonObject currentQuestion = new JsonObject();
        currentQuestion.addProperty("id", question.getId());
        currentQuestion.addProperty("text", session.getCurrentPrompt());
        state.add("currentQuestion", currentQuestion);

        com.google.gson.JsonArray history = new com.google.gson.JsonArray();
        for (AnswerRecord record : session.getAnswerHistory()) {
            JsonObject answer = new JsonObject();
            answer.addProperty("questionId", record.getQuestionId());
            answer.addProperty("answerText", record.getAnswerText());
            answer.addProperty("pointsEarned", record.getPointsEarned());
            answer.addProperty("metersDrilled", record.getPointsEarned() * METERS_PER_POINT);
            history.add(answer);
        }
        state.add("answerHistory", history);
        return state;
    }

    /** Sends a JSON response and status code. */
    private static void sendJson(HttpExchange exchange, int status, JsonObject body)
            throws IOException {
        byte[] bytes = GSON.toJson(body).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }

    /** Sends a JSON error response. */
    private static void sendError(HttpExchange exchange, int status, String message)
            throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("error", message);
        sendJson(exchange, status, body);
    }

    /** Sends a plain-text response. */
    private static void sendText(
            HttpExchange exchange, int status, String message, String contentType)
            throws IOException {
        byte[] bytes = message.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }

    /** Returns the content type for a supported static asset, or null. */
    private static String contentTypeFor(String fileName) {
        if (fileName.endsWith(".html")) return "text/html; charset=utf-8";
        if (fileName.endsWith(".css")) return "text/css; charset=utf-8";
        if (fileName.endsWith(".js")) return "text/javascript; charset=utf-8";
        if (fileName.endsWith(".png")) return "image/png";
        return null;
    }
}
