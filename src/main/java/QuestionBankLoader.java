import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Loads the local question bank from a JSON resource on the application
 * classpath.
 *
 * <p>This class keeps file parsing outside the {@link QuestionBank} ADT.
 */
public final class QuestionBankLoader {

    /** Resource path for the project's default question data. */
    private static final String DEFAULT_RESOURCE = "/questions.json";

    /** This utility class is not instantiated. */
    private QuestionBankLoader() { }

    /**
     * Loads the question bank from {@code src/main/resources/questions.json}.
     *
     * @return the validated question bank from the default local resource
     * @throws IOException if the resource cannot be read
     * @throws IllegalArgumentException if its JSON is invalid or the question
     *                                  graph violates the bank's requirements
     */
    public static QuestionBank loadDefault() throws IOException {
        return loadFromResource(DEFAULT_RESOURCE);
    }

    /**
     * Loads and validates a question bank from a classpath resource.
     *
     * @param resourceName absolute classpath resource name, such as
     *                     {@code /questions.json}
     * @return the validated question bank
     * @throws IOException if the resource does not exist or cannot be read
     * @throws IllegalArgumentException if the JSON is invalid, a required field
     *                                  is missing, or the question graph
     *                                  violates the bank's requirements
     */
    public static QuestionBank loadFromResource(String resourceName) throws IOException {
        if (resourceName == null || resourceName.trim().isEmpty()) {
            throw new IllegalArgumentException("resourceName must not be null or blank");
        }

        String absoluteName = resourceName.startsWith("/")
                ? resourceName
                : "/" + resourceName;
        InputStream input = QuestionBankLoader.class.getResourceAsStream(absoluteName);
        if (input == null) {
            throw new IOException("question resource not found: " + absoluteName);
        }

        try (Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            JsonElement root = JsonParser.parseReader(reader);
            return buildBank(root);
        } catch (JsonParseException | IllegalStateException exception) {
            throw new IllegalArgumentException("invalid question JSON", exception);
        }
    }

    /** Builds ADT objects from the parsed JSON tree. */
    private static QuestionBank buildBank(JsonElement root) {
        JsonObject rootObject = requireObject(root, "root");
        int startingQuestionId = requireInteger(rootObject, "startingQuestionId");
        JsonArray questionArray = requireArray(rootObject, "questions");
        Map<Integer, QuestionNode> questions = new HashMap<>();

        for (JsonElement questionElement : questionArray) {
            JsonObject questionObject = requireObject(questionElement, "question");
            int id = requireInteger(questionObject, "id");
            String text = requireString(questionObject, "text");
            JsonArray answerArray = requireArray(questionObject, "answers");
            Map<String, AnswerNode> answers = new HashMap<>();

            for (JsonElement answerElement : answerArray) {
                JsonObject answerObject = requireObject(answerElement, "answer");
                String answerText = requireString(answerObject, "text");
                int rarityScore = requireInteger(answerObject, "rarityScore");
                int nextQuestionId = requireInteger(answerObject, "nextQuestionId");
                AnswerNode answer = new AnswerNode(answerText, rarityScore, nextQuestionId);
                if (answers.put(answerText, answer) != null) {
                    throw new IllegalArgumentException(
                            "duplicate answer text in question " + id + ": " + answerText);
                }
            }

            QuestionNode question = new QuestionNode(id, text, answers);
            if (questions.put(id, question) != null) {
                throw new IllegalArgumentException("duplicate question ID: " + id);
            }
        }

        return new QuestionBank(questions, startingQuestionId);
    }

    /** Returns the required object field as an object. */
    private static JsonObject requireObject(JsonElement element, String fieldName) {
        if (element == null || !element.isJsonObject()) {
            throw new IllegalArgumentException(fieldName + " must be a JSON object");
        }
        return element.getAsJsonObject();
    }

    /** Returns a required array field. */
    private static JsonArray requireArray(JsonObject object, String fieldName) {
        JsonElement element = object.get(fieldName);
        if (element == null || !element.isJsonArray()) {
            throw new IllegalArgumentException(fieldName + " must be a JSON array");
        }
        return element.getAsJsonArray();
    }

    /** Returns a required integer field. */
    private static int requireInteger(JsonObject object, String fieldName) {
        JsonElement element = object.get(fieldName);
        if (element == null || !element.isJsonPrimitive()
                || !element.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException(fieldName + " must be an integer");
        }
        try {
            return Integer.parseInt(element.getAsString());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(fieldName + " must be an integer", exception);
        }
    }

    /** Returns a required string field. */
    private static String requireString(JsonObject object, String fieldName) {
        JsonElement element = object.get(fieldName);
        if (element == null || !element.isJsonPrimitive()
                || !element.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException(fieldName + " must be a string");
        }
        return element.getAsString();
    }
}
