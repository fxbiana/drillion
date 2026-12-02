import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * An immutable trivia question and the answers accepted for it.
 *
 * <p>Abstract state: a positive question ID, a prompt, and a set of accepted
 * answers. Each accepted answer has a rarity score and a next-question ID.
 *
 * <p>Representation:
 * <ul>
 *   <li>{@code id} is this question's ID.</li>
 *   <li>{@code text} is this question's prompt.</li>
 *   <li>{@code answersByNormalizedText} maps normalized accepted answer text
 *       to its {@link AnswerNode}.</li>
 * </ul>
 *
 * <p>AF: The abstract question has ID {@code id}, prompt {@code text}, and
 * exactly the accepted answers represented by the keys of
 * {@code answersByNormalizedText}.
 *
 * <p>RI: {@code id} is positive; {@code text} is non-null and nonblank; the
 * answer map is non-null and nonempty; every key is non-null and nonblank and
 * equals the normalized text of its non-null value; and no two keys normalize
 * to the same string.
 *
 * <p>Representation exposure: All fields are private and final. The
 * constructor defensively copies the supplied map, and answer collections
 * returned by this class are unmodifiable.
 */
public final class QuestionNode {

    /** Positive ID of this question. */
    private final int id;

    /** Prompt shown to the player. */
    private final String text;

    /** Accepted normalized answer text mapped to its answer data. */
    private final Map<String, AnswerNode> answersByNormalizedText;

    /**
     * Creates a question with its accepted answers.
     *
     * @param id positive question ID
     * @param text nonblank prompt
     * @param answers map from answer text to its answer data; keys are
     *                normalized by trimming surrounding whitespace and
     *                ignoring capitalization
     * @throws IllegalArgumentException if the ID is not positive, the prompt
     *                                  is null or blank, the map is null or
     *                                  empty, an entry is invalid, or two keys
     *                                  normalize to the same answer
     */
    public QuestionNode(int id, String text, Map<String, AnswerNode> answers) {
        if (id <= 0) {
            throw new IllegalArgumentException("id must be positive");
        }
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("text must not be null or blank");
        }
        if (answers == null || answers.isEmpty()) {
            throw new IllegalArgumentException("answers must not be null or empty");
        }

        Map<String, AnswerNode> copiedAnswers = new HashMap<>();
        for (Map.Entry<String, AnswerNode> entry : answers.entrySet()) {
            String answerText = entry.getKey();
            AnswerNode answerNode = entry.getValue();
            if (answerText == null || answerText.trim().isEmpty()) {
                throw new IllegalArgumentException("answer keys must not be null or blank");
            }
            if (answerNode == null) {
                throw new IllegalArgumentException("answer values must not be null");
            }

            String normalizedKey = normalizeAnswer(answerText);
            if (!normalizedKey.equals(normalizeAnswer(answerNode.getAnswerText()))) {
                throw new IllegalArgumentException(
                        "each answer key must match its AnswerNode text after normalization");
            }
            if (copiedAnswers.containsKey(normalizedKey)) {
                throw new IllegalArgumentException(
                        "answer keys must be unique after normalization");
            }
            copiedAnswers.put(normalizedKey, answerNode);
        }

        this.id = id;
        this.text = text.trim();
        this.answersByNormalizedText = Collections.unmodifiableMap(copiedAnswers);
        checkRep();
    }

    /**
     * Returns this question's ID.
     *
     * @return the positive question ID
     */
    public int getId() {
        return id;
    }

    /**
     * Returns this question's prompt.
     *
     * @return the prompt text
     */
    public String getText() {
        return text;
    }

    /**
     * Reports whether this question accepts {@code answer}.
     * Matching trims surrounding whitespace and ignores capitalization.
     *
     * @param answer submitted answer text
     * @return true if the normalized answer is accepted, false for null, blank,
     *         or unrecognized text
     */
    public boolean accepts(String answer) {
        if (answer == null || answer.trim().isEmpty()) {
            return false;
        }
        return answersByNormalizedText.containsKey(normalizeAnswer(answer));
    }

    /**
     * Returns the accepted-answer data matching {@code answer}.
     * Matching trims surrounding whitespace and ignores capitalization.
     *
     * @param answer accepted answer text
     * @return the immutable data for the matching answer
     * @throws IllegalArgumentException if the answer is null, blank, or not
     *                                  accepted by this question
     */
    public AnswerNode getAnswer(String answer) {
        if (answer == null || answer.trim().isEmpty()) {
            throw new IllegalArgumentException("answer must not be null or blank");
        }
        AnswerNode result = answersByNormalizedText.get(normalizeAnswer(answer));
        if (result == null) {
            throw new IllegalArgumentException("answer is not accepted by this question");
        }
        return result;
    }

    /**
     * Returns the normalized keys for all accepted answers.
     *
     * @return an unmodifiable set of accepted answers, in normalized form
     */
    public Set<String> getAcceptedAnswers() {
        return answersByNormalizedText.keySet();
    }

    /**
     * Normalizes answer text for matching by trimming its ends and ignoring
     * capitalization.
     *
     * @param answer non-null answer text
     * @return normalized answer text
     */
    static String normalizeAnswer(String answer) {
        return answer.trim().toLowerCase(Locale.ROOT);
    }

    /** Checks the representation invariant. */
    private void checkRep() {
        assert id > 0;
        assert text != null && !text.trim().isEmpty();
        assert answersByNormalizedText != null && !answersByNormalizedText.isEmpty();
        for (Map.Entry<String, AnswerNode> entry : answersByNormalizedText.entrySet()) {
            assert entry.getKey() != null && !entry.getKey().trim().isEmpty();
            assert entry.getValue() != null;
            assert entry.getKey().equals(normalizeAnswer(entry.getValue().getAnswerText()));
        }
    }
}
