import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A mutable session representing one player's progress through a game.
 *
 * <p>Abstract state: the current question, number of correct answers, total
 * rarity score, ordered history of correct answers, and whether the game is
 * complete.
 *
 * <p>Representation:
 * <ul>
 *   <li>{@code questionBank} is the immutable bank used for this game.</li>
 *   <li>{@code currentQuestionId} identifies the question currently shown,
 *       or the last question after the game is complete.</li>
 *   <li>{@code roundsCompleted} is the number of rounds progressed.</li>
 *   <li>{@code totalScore} is the sum of the rarity points earned.</li>
 *   <li>{@code answerHistory} records successful answers in order.</li>
 * </ul>
 *
 * <p>AF: The fields represent the player's progress through one game using
 * {@code questionBank}. The history contains one record for each correct answer;
 * timed-out rounds are counted in progress but have no history record.
 *
 * <p>RI: {@code questionBank} is non-null; the current question ID exists in
 * the bank; {@code 0 <= roundsCompleted <= QuestionBank.GAME_LENGTH}; the
 * history size equals {@code roundsCompleted}; {@code totalScore} equals the
 * sum of points in the history; and a session is complete exactly when seven
 * rounds have been completed.
 *
 * <p>Representation exposure: The bank is immutable. The history list is
 * private and final, and callers receive an unmodifiable defensive copy.
 */
public final class GameSession {

    /** Immutable question data used for this session. */
    private final QuestionBank questionBank;

    /** Current question ID, or the final question ID once complete. */
    private int currentQuestionId;

    /** Number of correct answers submitted. */
    private int roundsCompleted;

    /** Sum of rarity scores earned in this session. */
    private int totalScore;

    /** Correct answers in the order they were submitted. */
    private final List<AnswerRecord> answerHistory;

    /**
     * Creates a new session at the bank's starting question.
     *
     * @param questionBank immutable bank containing the game questions
     * @throws IllegalArgumentException if {@code questionBank} is null
     */
    public GameSession(QuestionBank questionBank) {
        if (questionBank == null) {
            throw new IllegalArgumentException("questionBank must not be null");
        }
        this.questionBank = questionBank;
        this.currentQuestionId = questionBank.getStartingQuestionId();
        this.roundsCompleted = 0;
        this.totalScore = 0;
        this.answerHistory = new ArrayList<>();
        checkRep();
    }

    /**
     * Returns the current question. After the seventh correct answer, this
     * returns the last question that was answered.
     *
     * @return the current or most recently answered question
     */
    public QuestionNode getCurrentQuestion() {
        return questionBank.getQuestion(currentQuestionId);
    }

    /**
     * Returns how many rounds have progressed.
     *
     * @return a number from 0 through 7
     */
    public int getRoundsCompleted() {
        return roundsCompleted;
    }

    /**
     * Returns the total rarity points earned.
     *
     * @return the accumulated score
     */
    public int getTotalScore() {
        return totalScore;
    }

    /**
     * Returns the successful answers in submission order.
     *
     * @return an unmodifiable defensive copy of the answer history
     */
    public List<AnswerRecord> getAnswerHistory() {
        return Collections.unmodifiableList(new ArrayList<>(answerHistory));
    }

    /**
     * Reports whether seven rounds have been progressed.
     *
     * @return true if the game is complete, false otherwise
     */
    public boolean isComplete() {
        return roundsCompleted == QuestionBank.GAME_LENGTH;
    }

    /**
     * Submits an answer for the current question.
     *
     * <p>A correct answer earns its rarity score, adds a history record, and
     * advances to its next question. An incorrect, null, or blank answer
     * returns false and does not change the session. Answer matching ignores
     * capitalization and surrounding whitespace. Submitting after the game
     * is complete is an error.
     *
     * @param answer submitted answer text
     * @return true if the answer is accepted; false if it is not accepted
     * @throws IllegalStateException if the game is already complete
     */
    public boolean submitAnswer(String answer) {
        if (isComplete()) {
            throw new IllegalStateException("game is already complete");
        }

        QuestionNode currentQuestion = getCurrentQuestion();
        if (!currentQuestion.accepts(answer)) {
            return false;
        }

        AnswerNode acceptedAnswer = currentQuestion.getAnswer(answer);
        int nextRoundsCompleted = roundsCompleted + 1;
        int nextQuestionId = acceptedAnswer.getNextQuestionId();

        // Keep session state unchanged if the bank's graph violates its
        // seven-round guarantee.
        if (nextRoundsCompleted == QuestionBank.GAME_LENGTH
                && nextQuestionId != AnswerNode.NO_NEXT_QUESTION) {
            throw new IllegalStateException(
                    "the final answer must lead to NO_NEXT_QUESTION");
        }
        if (nextRoundsCompleted < QuestionBank.GAME_LENGTH
                && nextQuestionId == AnswerNode.NO_NEXT_QUESTION) {
            throw new IllegalStateException(
                    "a nonfinal answer must lead to another question");
        }

        answerHistory.add(new AnswerRecord(
                currentQuestionId,
                acceptedAnswer.getAnswerText(),
                acceptedAnswer.getRarityScore()));
        totalScore += acceptedAnswer.getRarityScore();
        roundsCompleted = nextRoundsCompleted;
        if (nextQuestionId != AnswerNode.NO_NEXT_QUESTION) {
            currentQuestionId = nextQuestionId;
        }

        checkRep();
        return true;
    }

    /**
     * Advances one round after the answer timer expires.
     *
     * <p>The timeout uses the lexicographically first accepted answer as a
     * deterministic fallback for question progression. It earns no points and
     * adds no answer-history record.
     *
     * @return true if the timeout advances the session, false if already complete
     * @throws IllegalStateException if the timeout occurs after the game is complete
     */
    public boolean submitTimeout() {
        if (isComplete()) {
            throw new IllegalStateException("game is already complete");
        }

        QuestionNode currentQuestion = getCurrentQuestion();
        String fallbackAnswer = currentQuestion.getAcceptedAnswers().stream()
                .min(String::compareTo)
                .orElseThrow(() -> new IllegalStateException(
                        "the current question must have an accepted answer"));
        int fallbackNextQuestionId = currentQuestion
                .getAnswer(fallbackAnswer)
                .getNextQuestionId();

        int nextRoundsCompleted = roundsCompleted + 1;
        if (nextRoundsCompleted == QuestionBank.GAME_LENGTH
                && fallbackNextQuestionId != AnswerNode.NO_NEXT_QUESTION) {
            throw new IllegalStateException(
                    "the final timeout must lead to NO_NEXT_QUESTION");
        }
        if (nextRoundsCompleted < QuestionBank.GAME_LENGTH
                && fallbackNextQuestionId == AnswerNode.NO_NEXT_QUESTION) {
            throw new IllegalStateException(
                    "a nonfinal timeout must lead to another question");
        }

        roundsCompleted = nextRoundsCompleted;
        if (fallbackNextQuestionId != AnswerNode.NO_NEXT_QUESTION) {
            currentQuestionId = fallbackNextQuestionId;
        }
        checkRep();
        return true;
    }

    /**
     * Restarts the session at the bank's starting question with no score or
     * answer history.
     */
    public void restart() {
        currentQuestionId = questionBank.getStartingQuestionId();
        roundsCompleted = 0;
        totalScore = 0;
        answerHistory.clear();
        checkRep();
    }

    /** Checks the representation invariant. */
    private void checkRep() {
        assert questionBank != null;
        assert questionBank.getQuestion(currentQuestionId) != null;
        assert roundsCompleted >= 0
                && roundsCompleted <= QuestionBank.GAME_LENGTH;
        assert answerHistory != null;
        assert answerHistory.size() <= roundsCompleted;
        int calculatedScore = 0;
        for (AnswerRecord record : answerHistory) {
            assert record != null;
            calculatedScore += record.getPointsEarned();
        }
        assert totalScore == calculatedScore;
    }
}
