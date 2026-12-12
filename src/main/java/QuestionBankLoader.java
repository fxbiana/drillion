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
import java.util.HashSet;
import java.util.Set;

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
     * Loads the bundled question prompts and answer catalog.
     *
     * @return the validated local bank
     * @throws IOException if either resource cannot be read
     * @throws IllegalArgumentException if either resource contains invalid data
     */
    public static QuestionBank loadDefault() throws IOException {
        return loadFromResources(DEFAULT_RESOURCE, "/answers.json");
    }

    /**
     * Loads question prompts and an answer catalog from the classpath.
     *
     * @param questionResource path to the question JSON
     * @param answerResource path to the answer catalog JSON
     * @return the validated question bank
     * @throws IOException if either resource cannot be read
     * @throws IllegalArgumentException if either path or resource data is invalid
     */
    public static QuestionBank loadFromResources(String questionResource, String answerResource)
            throws IOException {
        JsonObject prompts = readResource(questionResource);
        JsonObject catalog = readResource(answerResource);
        Map<Integer, String> texts = new HashMap<>();
        Map<Integer, String> groups = new HashMap<>();
        Map<Integer, Set<String>> sourceGroupsByQuestion = new HashMap<>();
        Map<Integer, Map<String, AnswerNode>> answersByQuestion = new HashMap<>();
        for (JsonElement element : requireArray(prompts, "questions")) {
            JsonObject question = requireObject(element, "question");
            int id = requireInteger(question, "id");
            if (texts.putIfAbsent(id, requireString(question, "text")) != null) {
                throw new IllegalArgumentException("duplicate question ID: " + id);
            }
            if (question.has("group")) {
                groups.put(id, requireString(question, "group"));
            }
            Set<String> sourceGroups = new HashSet<>();
            if (question.has("sourceGroups")) {
                for (JsonElement sourceGroup : requireArray(question, "sourceGroups")) {
                    if (!sourceGroup.isJsonPrimitive() || !sourceGroup.getAsJsonPrimitive().isString()
                            || sourceGroup.getAsString().isBlank()) {
                        throw new IllegalArgumentException("source group must be a nonblank string");
                    }
                    sourceGroups.add(sourceGroup.getAsString());
                }
            }
            sourceGroupsByQuestion.put(id, sourceGroups);
            answersByQuestion.put(id, new HashMap<>());
        }

        Set<String> keywords = new HashSet<>();
        for (JsonElement element : requireArray(catalog, "answers")) {
            JsonObject answer = requireObject(element, "answer");
            String text = requireString(answer, "text");
            if (!keywords.add(QuestionNode.normalizeAnswer(text))) {
                throw new IllegalArgumentException("duplicate catalog answer: " + text);
            }
            JsonObject scores = requireObject(answer.get("rarityByQuestionId"), "rarityByQuestionId");
            if (scores.size() == 0) {
                throw new IllegalArgumentException("answer has no scores: " + text);
            }
            JsonObject followUps = answer.has("followUpByQuestionId")
                    ? requireObject(answer.get("followUpByQuestionId"), "followUpByQuestionId")
                    : new JsonObject();
            if (!scores.keySet().containsAll(followUps.keySet())) {
                throw new IllegalArgumentException("follow-up without matching rarity score: " + text);
            }
            for (String key : scores.keySet()) {
                int id = Integer.parseInt(key);
                Map<String, AnswerNode> answers = answersByQuestion.get(id);
                if (answers == null || !Integer.toString(id).equals(key)) {
                    throw new IllegalArgumentException("invalid question ID in answer catalog: " + key);
                }
                Set<Integer> targets = new HashSet<>();
                if (followUps.has(key)) {
                    for (JsonElement target : requireArray(followUps, key)) {
                        if (!targets.add(requireInteger(target, "follow-up question ID"))) {
                            throw new IllegalArgumentException("duplicate follow-up question ID: " + target);
                        }
                    }
                }
                answers.put(text, new AnswerNode(text, requireInteger(scores, key), targets));
            }
        }

        Map<Integer, QuestionNode> questions = new HashMap<>();
        for (Map.Entry<Integer, String> entry : texts.entrySet()) {
            int id = entry.getKey();
            questions.put(id, new QuestionNode(id, entry.getValue(),
                    groups.getOrDefault(id, "question:" + id), answersByQuestion.get(id),
                    sourceGroupsByQuestion.get(id)));
        }
        Set<Integer> fallbackIds = new HashSet<>();
        for (JsonElement element : requireArray(prompts, "fallbackQuestionIds")) {
            int id = requireInteger(element, "fallback question ID");
            if (!fallbackIds.add(id)) {
                throw new IllegalArgumentException("duplicate fallback question ID: " + id);
            }
        }
        QuestionBank bank = new QuestionBank(questions, fallbackIds);
        if (catalog.has("minimumMatchingPrompts")) {
            bank.validateMinimumMatches(requireInteger(catalog, "minimumMatchingPrompts"));
        }
        return bank;
    }

    /** Reads a JSON object from an absolute or relative classpath path. */
    private static JsonObject readResource(String resourceName) throws IOException {
        if (resourceName == null || resourceName.isBlank()) {
            throw new IllegalArgumentException("resource path must not be blank");
        }
        String absoluteName = resourceName.startsWith("/") ? resourceName : "/" + resourceName;
        InputStream input = QuestionBankLoader.class.getResourceAsStream(absoluteName);
        if (input == null) {
            throw new IOException("resource not found: " + absoluteName);
        }
        try (Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            return requireObject(JsonParser.parseReader(reader), resourceName);
        } catch (JsonParseException exception) {
            throw new IllegalArgumentException("invalid JSON in " + absoluteName, exception);
        }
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
        return requireInteger(object.get(fieldName), fieldName);
    }

    /** Returns a JSON value as an integer, rejecting fractional numbers and strings. */
    private static int requireInteger(JsonElement element, String fieldName) {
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
