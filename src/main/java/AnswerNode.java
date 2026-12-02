/**
 * An immutable accepted answer, its rarity score, and the question reached
 * after that answer.
 *
 * <p>Abstract state: one accepted answer and its effect on game progression.
 *
 * <p>Representation:
 * <ul>
 *   <li>{@code answerText} is the canonical text for this answer.</li>
 *   <li>{@code rarityScore} is the number of points awarded for this answer.</li>
 *   <li>{@code nextQuestionId} identifies the next question, or is
 *       {@link #NO_NEXT_QUESTION} when there is no next question.</li>
 * </ul>
 *
 * <p>AF: The abstract answer is {@code answerText}, worth {@code rarityScore}
 * points, followed by question {@code nextQuestionId}, unless that value is
 * {@link #NO_NEXT_QUESTION}.
 *
 * <p>RI: {@code answerText} is non-null and nonblank;
 * {@code 1 <= rarityScore <= 100}; and {@code nextQuestionId} is either
 * {@link #NO_NEXT_QUESTION} or a positive question ID.
 *
 * <p>Representation exposure: All fields are private and final. The class
 * contains only immutable values and returns no mutable representation.
 */
public final class AnswerNode {

    /** Value used when an answer does not lead to another question. */
    public static final int NO_NEXT_QUESTION = -1;

    /** Canonical, displayable answer text. */
    private final String answerText;

    /** Number of points awarded for this answer, from 1 to 100. */
    private final int rarityScore;

    /** Next question ID, or {@link #NO_NEXT_QUESTION} if this answer is terminal. */
    private final int nextQuestionId;

    /**
     * Creates an accepted answer.
     *
     * @param answerText canonical answer text; surrounding whitespace is removed
     * @param rarityScore rarity points to award, from 1 through 100 inclusive
     * @param nextQuestionId positive ID of the next question, or
     *                       {@link #NO_NEXT_QUESTION} if there is no next question
     * @throws IllegalArgumentException if the text is null or blank, the score
     *                                  is outside 1 through 100, or the next
     *                                  question ID is neither positive nor
     *                                  {@link #NO_NEXT_QUESTION}
     */
    public AnswerNode(String answerText, int rarityScore, int nextQuestionId) {
        if (answerText == null || answerText.trim().isEmpty()) {
            throw new IllegalArgumentException("answerText must not be null or blank");
        }
        if (rarityScore < 1 || rarityScore > 100) {
            throw new IllegalArgumentException("rarityScore must be between 1 and 100");
        }
        if (nextQuestionId != NO_NEXT_QUESTION && nextQuestionId <= 0) {
            throw new IllegalArgumentException(
                    "nextQuestionId must be positive or NO_NEXT_QUESTION");
        }

        this.answerText = answerText.trim();
        this.rarityScore = rarityScore;
        this.nextQuestionId = nextQuestionId;
        checkRep();
    }

    /**
     * Returns this answer's canonical text, without surrounding whitespace.
     *
     * @return the canonical answer text
     */
    public String getAnswerText() {
        return answerText;
    }

    /**
     * Returns the rarity points awarded for this answer.
     *
     * @return a score from 1 through 100 inclusive
     */
    public int getRarityScore() {
        return rarityScore;
    }

    /**
     * Returns the ID of the question reached after this answer.
     *
     * @return a positive question ID, or {@link #NO_NEXT_QUESTION} if there is
     *         no next question
     */
    public int getNextQuestionId() {
        return nextQuestionId;
    }

    /** Checks the representation invariant. */
    private void checkRep() {
        assert answerText != null && !answerText.trim().isEmpty();
        assert rarityScore >= 1 && rarityScore <= 100;
        assert nextQuestionId == NO_NEXT_QUESTION || nextQuestionId > 0;
    }
}
