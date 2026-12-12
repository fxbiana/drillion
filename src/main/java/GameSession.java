import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * A mutable run with a current question, score, and ordered submission history.
 *
 * <p>AF: The bank and current ID identify the current question, shownQuestions
 * tracks the prompts already shown,
 * answerHistory contains one entry per completed round, either a correct answer
 * or a timeout. totalScore is the sum
 * of rarity points. exhausted marks
 * a run that ran out of questions before seven rounds. usedFallback marks a prompt
 * selected from the generic pool after a correct answer had no eligible follow-up.
 * blockedWords holds the previous answer's keywords during a matched follow-up.
 * RI: The current ID is shown and belongs to the bank, history has at most seven
 * entries and one entry per recorded question, and the score agrees with the history.
 * Representation exposure: The bank is immutable and returned history is a
 * defensive copy containing immutable records.
 */
public final class GameSession {

    /** Immutable question data used for this session. */
    private final QuestionBank questionBank;

    /** Current question ID, or the final question ID once complete. */
    private int currentQuestionId;

    /** Sum of rarity scores earned in this session. */
    private int totalScore;

    /** Correct answers and timeouts in play order. */
    private final List<AnswerRecord> answerHistory;
    private final Set<Integer> shownQuestions = new HashSet<>();
    private static final System.Logger LOGGER = System.getLogger(GameSession.class.getName());
    private boolean exhausted;
    private boolean usedFallback;
    private Set<String> blockedWords = Set.of();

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
     * Returns the current question, or the final question once play ends.
     *
     * @return the current or final question
     */
    public QuestionNode getCurrentQuestion() {
        checkRep();
        return questionBank.getQuestion(currentQuestionId);
    }

    /**
     * Returns how many rounds ended with a correct answer or timeout.
     *
     * @return a number from 0 through 7
     */
    public int getRoundsCompleted() {
        checkRep();
        return answerHistory.size();
    }

    /**
     * Returns the total rarity points earned.
     *
     * @return the accumulated score
     */
    public int getTotalScore() {
        checkRep();
        return totalScore;
    }

    /**
     * Returns correct answers and skips in play order.
     *
     * @return an unmodifiable defensive copy of the answer history
     */
    public List<AnswerRecord> getAnswerHistory() {
        checkRep();
        return Collections.unmodifiableList(new ArrayList<>(answerHistory));
    }

    /**
     * Reports whether play has ended.
     *
     * @return true if the game is complete, false otherwise
     */
    public boolean isComplete() {
        checkRep();
        return answerHistory.size() == QuestionBank.GAME_LENGTH || exhausted;
    }

    /**
     * Records an accepted answer and advances the run. An unaccepted answer
     * leaves the session unchanged. The seventh completed round finishes the run.
     * Follow-ups come from another category. The game draws from unused whole-word
     * matches first and uses an unused generic question if there are no matches.
     *
     * @param answer submitted text
     * @return whether the answer was accepted
     * @modifies this
     * @effects records a correct answer and its score, then advances or ends the run
     * @throws IllegalStateException if the run has ended
     */
    public boolean submitAnswer(String answer) {
        checkRep();
        requireActive();
        QuestionNode question = getCurrentQuestion();
        if (!question.accepts(answer) || usesBlockedWord(answer)) {
            return false;
        }
        AnswerNode accepted = question.getAnswer(answer);
        answerHistory.add(new AnswerRecord(currentQuestionId, accepted.getAnswerText(),
                accepted.getRarityScore()));
        totalScore += accepted.getRarityScore();
        usedFallback = false;
        blockedWords = Set.of();
        if (!isComplete()) {
            Set<Integer> matches = questionBank.getMatchingQuestionIds(accepted.getAnswerText());
            Set<String> keywords = QuestionBank.branchKeywords(accepted.getAnswerText());
            if (!selectUnseen(matches, question.getGroup(), keywords)) {
                LOGGER.log(System.Logger.Level.DEBUG,
                        "No matched follow-up for question {0}; checking the fallback pool.",
                        question.getId());
                exhausted = !selectUnseen(questionBank.getFallbackQuestionIds(), question.getGroup());
                usedFallback = !exhausted;
            } else {
                blockedWords = Set.copyOf(keywords);
            }
        }
        checkRep();
        return true;
    }

    /**
     * Records a zero-point skip and advances to a random unseen generic question
     * in a different category when another round remains.
     *
     * @return true after recording the skip
     * @modifies this
     * @effects appends a zero-point skip, then advances or ends the run
     * @throws IllegalStateException if the run has ended
     */
    public boolean submitTimeout() {
        checkRep();
        requireActive();
        answerHistory.add(new AnswerRecord(currentQuestionId, "Skipped", 0));
        usedFallback = false;
        blockedWords = Set.of();
        if (!isComplete()) {
            exhausted = !selectUnseen(questionBank.getFallbackQuestionIds(), getCurrentQuestion().getGroup());
        }
        checkRep();
        return true;
    }

    /**
     * Returns the current prompt with the fallback announcement where applicable.
     *
     * @return display text for the current question
     */
    public String getCurrentPrompt() {
        String prompt = getCurrentQuestion().getText();
        if (usedFallback) {
            prompt = "No vein found. " + prompt;
        }
        if (!blockedWords.isEmpty()) {
            prompt += " Your answer cannot contain these words from the previous answer: "
                    + String.join(", ", new java.util.TreeSet<>(blockedWords)) + ".";
        }
        return prompt;
    }

    /** Reports whether a guess uses a word blocked on the current question. */
    boolean usesBlockedWord(String answer) {
        return answer != null && !blockedWords.isEmpty()
                && !Collections.disjoint(blockedWords, QuestionBank.branchKeywords(answer));
    }

    /**
     * Reports whether play ended because all questions were used.
     *
     * @return true if there is no eligible unseen question and fewer than seven rounds were completed
     */
    public boolean isExhausted() {
        checkRep();
        return exhausted;
    }

    /** Draws uniformly among eligible categories, then among their unseen prompts. */
    private boolean selectUnseen(Set<Integer> candidates, String excludedGroup) {
        return selectUnseen(candidates, excludedGroup, Set.of());
    }

    /** Draws an unseen question with at least one answer outside the word restriction. */
    private boolean selectUnseen(Set<Integer> candidates, String excludedGroup, Set<String> excludedWords) {
        Map<String, List<Integer>> unseenByGroup = new HashMap<>();
        for (int id : candidates) {
            QuestionNode question = questionBank.getQuestion(id);
            String group = question.getGroup();
            if (!shownQuestions.contains(id) && !group.equals(excludedGroup)
                    && (excludedWords.isEmpty() || question.getAcceptedAnswers().stream()
                        .anyMatch(answer -> Collections.disjoint(excludedWords, QuestionBank.branchKeywords(answer))))) {
                unseenByGroup.computeIfAbsent(group, ignored -> new ArrayList<>()).add(id);
            }
        }
        if (unseenByGroup.isEmpty()) {
            return false;
        }
        List<List<Integer>> groups = new ArrayList<>(unseenByGroup.values());
        ThreadLocalRandom random = ThreadLocalRandom.current();
        List<Integer> group = groups.get(random.nextInt(groups.size()));
        currentQuestionId = group.get(random.nextInt(group.size()));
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
     * and all question and answer history.
     *
     * @modifies this
     * @effects resets the session to a new generic opener with no answers or score
     */
    public void restart() {
        if (currentQuestionId != 0) {
            checkRep();
        }
        totalScore = 0;
        answerHistory.clear();
        shownQuestions.clear();
        selectUnseen(questionBank.getFallbackQuestionIds(), null);
        exhausted = false;
        usedFallback = false;
        blockedWords = Set.of();
        checkRep();
    }

    /** Checks the representation invariant. */
    private void checkRep() {
        assert questionBank != null;
        assert questionBank.getQuestion(currentQuestionId) != null;
        assert answerHistory != null;
        assert answerHistory.size() <= QuestionBank.GAME_LENGTH;
        assert shownQuestions.contains(currentQuestionId);
        Set<Integer> loggedQuestions = new HashSet<>();
        int calculatedScore = 0;
        for (AnswerRecord record : answerHistory) {
            assert record != null;
            assert shownQuestions.contains(record.getQuestionId());
            assert loggedQuestions.add(record.getQuestionId());
            calculatedScore += record.getPointsEarned();
        }
        assert totalScore == calculatedScore;
    }
}
