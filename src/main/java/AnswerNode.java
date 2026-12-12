import java.util.Set;

/**
 * An immutable accepted answer with a rarity score and optional follow-ups.
 *
 * <p>Abstract state: the accepted answer text, its point value, and its direct
 * follow-up questions.
 *
 * <p>AF: answerText is the canonical answer, rarityScore is its points, and
 * followUpQuestionIds lists the questions it directly leads to.
 * RI: The text is nonblank, the score is between 1 and 100, and every
 * follow-up ID is positive.
 * Representation exposure: Fields are private and final, and the ID set is an immutable copy.
 */
public final class AnswerNode {

    /** Canonical, displayable answer text. */
    private final String answerText;

    /** Number of points awarded for this answer, from 1 to 100. */
    private final int rarityScore;
    private final Set<Integer> followUpQuestionIds;

    /**
     * Creates an accepted answer.
     *
     * @param answerText canonical answer text; surrounding whitespace is removed
     * @param rarityScore rarity points to award, from 1 through 100 inclusive
     * @throws IllegalArgumentException if text is null or blank or score is outside 1 to 100
     */
    public AnswerNode(String answerText, int rarityScore) {
        this(answerText, rarityScore, Set.of());
    }

    /**
     * Creates an accepted answer with direct follow-up questions.
     *
     * @param answerText nonblank canonical answer text
     * @param rarityScore points from 1 to 100 inclusive
     * @param followUpQuestionIds set of positive target IDs
     * @throws IllegalArgumentException if an argument is invalid
     */
    public AnswerNode(String answerText, int rarityScore, Set<Integer> followUpQuestionIds) {
        if (answerText == null || answerText.trim().isEmpty()) {
            throw new IllegalArgumentException("answerText must not be null or blank");
        }
        if (rarityScore < 1 || rarityScore > 100) {
            throw new IllegalArgumentException("rarityScore must be between 1 and 100");
        }
        if (followUpQuestionIds == null
                || followUpQuestionIds.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new IllegalArgumentException("follow-up IDs must be positive");
        }
        this.answerText = answerText.trim();
        this.rarityScore = rarityScore;
        this.followUpQuestionIds = Set.copyOf(followUpQuestionIds);
        checkRep();
    }

    /**
     * Returns this answer's canonical text, without surrounding whitespace.
     *
     * @return the canonical answer text
     */
    public String getAnswerText() {
        checkRep();
        return answerText;
    }

    /**
     * Returns the rarity points awarded for this answer.
     *
     * @return a score from 1 through 100 inclusive
     */
    public int getRarityScore() {
        checkRep();
        return rarityScore;
    }

    /**
     * Returns this answer's direct follow-ups.
     *
     * @return an immutable set of question IDs
     */
    public Set<Integer> getFollowUpQuestionIds() {
        checkRep();
        return followUpQuestionIds;
    }

    /** Checks the representation invariant. */
    private void checkRep() {
        assert answerText != null && !answerText.trim().isEmpty();
        assert rarityScore >= 1 && rarityScore <= 100;
        assert followUpQuestionIds.stream().allMatch(id -> id > 0);
    }
}
