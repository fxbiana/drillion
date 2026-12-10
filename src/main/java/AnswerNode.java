/**
 * An immutable accepted answer and its rarity score for a question.
 *
 * <p>AF: The canonical answer is answerText and earns rarityScore points.
 * RI: The text is nonblank and the score is between 1 and 100.
 * Representation exposure: Both fields are private, final, and immutable.
 */
public final class AnswerNode {

    /** Canonical, displayable answer text. */
    private final String answerText;

    /** Number of points awarded for this answer, from 1 to 100. */
    private final int rarityScore;

    /**
     * Creates an accepted answer.
     *
     * @param answerText canonical answer text; surrounding whitespace is removed
     * @param rarityScore rarity points to award, from 1 through 100 inclusive
     * @throws IllegalArgumentException if text is null or blank or score is outside 1 to 100
     */
    public AnswerNode(String answerText, int rarityScore) {
        if (answerText == null || answerText.trim().isEmpty()) {
            throw new IllegalArgumentException("answerText must not be null or blank");
        }
        if (rarityScore < 1 || rarityScore > 100) {
            throw new IllegalArgumentException("rarityScore must be between 1 and 100");
        }
        this.answerText = answerText.trim();
        this.rarityScore = rarityScore;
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

    /** Checks the representation invariant. */
    private void checkRep() {
        assert answerText != null && !answerText.trim().isEmpty();
        assert rarityScore >= 1 && rarityScore <= 100;
    }
}
