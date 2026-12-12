/**
 * An immutable record of one finished question in a game session.
 *
 * <p>Abstract state: the question answered, the accepted answer or skip label, and the
 * rarity points earned for that answer.
 *
 * <p>Representation:
 * <ul>
 *   <li>{@code questionId} is the ID of the answered question.</li>
 *   <li>{@code answerText} is the canonical accepted answer text.</li>
 *   <li>{@code pointsEarned} is the answer's rarity score.</li>
 * </ul>
 *
 * <p>AF: This record represents one correct answer or skip on question
 * {@code questionId}, earning {@code pointsEarned} points.
 *
 * <p>RI: {@code questionId} is positive; {@code answerText} is non-null and
 * nonblank; and {@code 0 <= pointsEarned <= 100}.
 *
 * <p>Representation exposure: All fields are private and final, and all
 * field values are immutable.
 */
public final class AnswerRecord {

    /** ID of the question answered. */
    private final int questionId;

    /** Canonical text of the accepted answer. */
    private final String answerText;

    /** Rarity points earned. */
    private final int pointsEarned;

    /**
     * Creates a record for a correct answer or skip.
     *
     * @param questionId positive ID of the question answered
     * @param answerText nonblank canonical accepted answer text; surrounding
     *                   whitespace is removed
     * @param pointsEarned rarity points earned, from 0 through 100 inclusive
     * @throws IllegalArgumentException if the question ID is not positive, the
     *                                  answer text is null or blank, or the
     *                                  points are outside 0 through 100
     */
    public AnswerRecord(int questionId, String answerText, int pointsEarned) {
        if (questionId <= 0) {
            throw new IllegalArgumentException("questionId must be positive");
        }
        if (answerText == null || answerText.trim().isEmpty()) {
            throw new IllegalArgumentException("answerText must not be null or blank");
        }
        if (pointsEarned < 0 || pointsEarned > 100) {
            throw new IllegalArgumentException("pointsEarned must be between 0 and 100");
        }

        this.questionId = questionId;
        this.answerText = answerText.trim();
        this.pointsEarned = pointsEarned;
        checkRep();
    }

    /**
     * Returns the ID of the question answered.
     *
     * @return the positive question ID
     */
    public int getQuestionId() {
        checkRep();
        return questionId;
    }

    /**
     * Returns the canonical accepted answer text.
     *
     * @return the answer text without surrounding whitespace
     */
    public String getAnswerText() {
        checkRep();
        return answerText;
    }

    /**
     * Returns the rarity points earned for the answer.
     *
     * @return a score from 0 through 100 inclusive
     */
    public int getPointsEarned() {
        checkRep();
        return pointsEarned;
    }

    /** Checks the representation invariant. */
    private void checkRep() {
        assert questionId > 0;
        assert answerText != null && !answerText.trim().isEmpty();
        assert pointsEarned >= 0 && pointsEarned <= 100;
    }
}
