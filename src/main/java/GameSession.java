import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * A mutable run with a current question, score, and ordered submission history.
 *
 * <p>AF: The bank and current ID identify the current question, shownQuestions
 * tracks the prompts already shown, answerHistory contains correct answers and
 * skips, and roundsCompleted counts correct answers. totalScore is the total
 * depth. usedFallback controls the current announcement and exhausted marks
 * a run that ran out of questions before seven correct answers.
 * RI: The current ID is shown and belongs to the bank, history has at most one
 * entry per question, and the score and correct count agree with the history.
 * Representation exposure: The bank is immutable and returned history is a
 * defensive copy containing immutable records.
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
    private final Set<Integer> shownQuestions = new HashSet<>();
    private boolean usedFallback;
    private boolean exhausted;

    /**
     * Creates a new session with a random generic opening question.
     *
     * @param questionBank immutable bank containing the game questions
     * @throws IllegalArgumentException if {@code questionBank} is null
     */
    public GameSession(QuestionBank questionBank) {
        if (questionBank == null) {
            throw new IllegalArgumentException("questionBank must not be null");
        }
        this.questionBank = questionBank;
        this.answerHistory = new ArrayList<>();
        restart();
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
     * Returns how many questions were answered correctly.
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
     * Returns correct answers and skips in play order.
     *
     * @return an unmodifiable defensive copy of the answer history
     */
    public List<AnswerRecord> getAnswerHistory() {
        return Collections.unmodifiableList(new ArrayList<>(answerHistory));
    }

    /**
     * Reports whether play has ended.
     *
     * @return true if the game is complete, false otherwise
     */
    public boolean isComplete() {
        return roundsCompleted == QuestionBank.GAME_LENGTH || exhausted;
    }

    /**
     * Records an accepted answer and advances the run. An unaccepted answer
     * leaves the session unchanged. The seventh correct answer finishes the run.
     *
     * @param answer submitted text
     * @return whether the answer was accepted
     * @throws IllegalStateException if the run has ended
     */
    public boolean submitAnswer(String answer) {
        requireActive();
        QuestionNode question = getCurrentQuestion();
        if (!question.accepts(answer)) {
            return false;
        }
        AnswerNode accepted = question.getAnswer(answer);
        answerHistory.add(new AnswerRecord(currentQuestionId, accepted.getAnswerText(),
                accepted.getRarityScore()));
        totalScore += accepted.getRarityScore();
        roundsCompleted++;
        if (!isComplete()) {
            Set<Integer> matches = questionBank.getMatchingQuestionIds(accepted.getAnswerText());
            usedFallback = !selectUnseen(matches);
            if (usedFallback) {
                exhausted = !selectUnseen(questionBank.getFallbackQuestionIds());
            }
        }
        checkRep();
        return true;
    }

    /**
     * Records a zero-point skip and advances to a random unseen generic question.
     *
     * @return true after recording the skip
     * @throws IllegalStateException if the run has ended
     */
    public boolean submitTimeout() {
        requireActive();
        answerHistory.add(new AnswerRecord(currentQuestionId, "Skipped", 0));
        usedFallback = false;
        exhausted = !selectUnseen(questionBank.getFallbackQuestionIds());
        checkRep();
        return true;
    }

    /**
     * Returns the current prompt with the fallback announcement where applicable.
     *
     * @return display text for the current question
     */
    public String getCurrentPrompt() {
        return (usedFallback && !isComplete() ? "No vein was found. " : "")
                + getCurrentQuestion().getText();
    }

    /**
     * Reports whether play ended because all questions were used.
     *
     * @return true if there is no eligible unseen question and the run has fewer than seven correct answers
     */
    public boolean isExhausted() {
        return exhausted;
    }

    /** Uniformly selects an unseen ID from the supplied candidates. */
    private boolean selectUnseen(Set<Integer> candidates) {
        List<Integer> unseen = new ArrayList<>();
        for (int id : candidates) {
            if (!shownQuestions.contains(id)) {
                unseen.add(id);
            }
        }
        if (unseen.isEmpty()) {
            return false;
        }
        currentQuestionId = unseen.get(ThreadLocalRandom.current().nextInt(unseen.size()));
        shownQuestions.add(currentQuestionId);
        return true;
    }

    private void requireActive() {
        if (isComplete()) {
            throw new IllegalStateException("game has already ended");
        }
    }

    /**
     * Restarts with a random generic opening question and clears the score
     * and answer history.
     */
    public void restart() {
        roundsCompleted = 0;
        totalScore = 0;
        answerHistory.clear();
        shownQuestions.clear();
        selectUnseen(questionBank.getFallbackQuestionIds());
        usedFallback = false;
        exhausted = false;
        checkRep();
    }

    /** Checks the representation invariant. */
    private void checkRep() {
        assert questionBank != null;
        assert questionBank.getQuestion(currentQuestionId) != null;
        assert roundsCompleted >= 0
                && roundsCompleted <= QuestionBank.GAME_LENGTH;
        assert answerHistory != null;
        assert shownQuestions.contains(currentQuestionId);
        int correctAnswers = 0;
        Set<Integer> loggedQuestions = new HashSet<>();
        int calculatedScore = 0;
        for (AnswerRecord record : answerHistory) {
            assert record != null;
            assert shownQuestions.contains(record.getQuestionId());
            assert loggedQuestions.add(record.getQuestionId());
            calculatedScore += record.getPointsEarned();
            if (record.getPointsEarned() > 0) {
                correctAnswers++;
            }
        }
        assert totalScore == calculatedScore;
        assert roundsCompleted == correctAnswers;
    }
}
