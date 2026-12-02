import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * An immutable collection of trivia questions connected by their answers.
 *
 * <p>Abstract state: a finite question graph and the ID of its starting
 * question. Every route beginning at the starting question contains exactly
 * seven answers before reaching a terminal answer.
 *
 * <p>Representation:
 * <ul>
 *   <li>{@code questions} maps each positive question ID to its question.</li>
 *   <li>{@code startingQuestionId} identifies the first question in a game.</li>
 * </ul>
 *
 * <p>AF: {@code questions} is the complete question graph, and
 * {@code startingQuestionId} is its starting vertex. An answer's next
 * question ID is an edge in that graph; {@link AnswerNode#NO_NEXT_QUESTION}
 * marks the end of a route.
 *
 * <p>RI: The map is non-null and nonempty; every key is a positive ID equal
 * to the ID of its non-null question; the starting ID is present; every
 * nonterminal next-question ID exists in the map; and every answer path from
 * the starting question ends after exactly seven answers.
 *
 * <p>Representation exposure: The constructor defensively copies its input
 * map. The map is private and unmodifiable, and its question and answer
 * values are immutable.
 */
public final class QuestionBank {

    /** Number of correct answers in a complete game. */
    public static final int GAME_LENGTH = 7;

    /** All questions, indexed by their IDs. */
    private final Map<Integer, QuestionNode> questions;

    /** ID of the first question in each game. */
    private final int startingQuestionId;

    /**
     * Creates an immutable question bank and validates its connections.
     *
     * @param questions map from positive question IDs to questions
     * @param startingQuestionId ID of the first question
     * @throws IllegalArgumentException if the map is null or empty, an ID is
     *                                  null or mismatched, a question is null,
     *                                  the start ID is missing, a next-question
     *                                  ID is invalid, or a route from the
     *                                  starting question does not end after
     *                                  exactly seven answers
     */
    public QuestionBank(Map<Integer, QuestionNode> questions, int startingQuestionId) {
        if (questions == null || questions.isEmpty()) {
            throw new IllegalArgumentException("questions must not be null or empty");
        }

        Map<Integer, QuestionNode> copiedQuestions = new HashMap<>();
        for (Map.Entry<Integer, QuestionNode> entry : questions.entrySet()) {
            Integer questionId = entry.getKey();
            QuestionNode question = entry.getValue();
            if (questionId == null || questionId <= 0) {
                throw new IllegalArgumentException("question IDs must be positive");
            }
            if (question == null) {
                throw new IllegalArgumentException("questions must not contain null values");
            }
            if (questionId != question.getId()) {
                throw new IllegalArgumentException(
                        "each map key must match its QuestionNode ID");
            }
            copiedQuestions.put(questionId, question);
        }
        if (!copiedQuestions.containsKey(startingQuestionId)) {
            throw new IllegalArgumentException("starting question ID is not in the bank");
        }

        this.questions = Collections.unmodifiableMap(copiedQuestions);
        this.startingQuestionId = startingQuestionId;

        validateConnections();
        if (!allStartingRoutesHaveSevenAnswers()) {
            throw new IllegalArgumentException(
                    "every route from the starting question must contain exactly seven answers");
        }
        checkRep();
    }

    /**
     * Returns the ID of the first question in a game.
     *
     * @return the starting question ID
     */
    public int getStartingQuestionId() {
        return startingQuestionId;
    }

    /**
     * Returns the question with the given ID.
     *
     * @param questionId ID to look up
     * @return the question with that ID
     * @throws IllegalArgumentException if the ID is not in this bank
     */
    public QuestionNode getQuestion(int questionId) {
        QuestionNode question = questions.get(questionId);
        if (question == null) {
            throw new IllegalArgumentException("unknown question ID: " + questionId);
        }
        return question;
    }

    /**
     * Reports whether the given question accepts the submitted answer.
     * Answer matching trims surrounding whitespace and ignores capitalization.
     *
     * @param questionId ID of the question
     * @param answer submitted answer text
     * @return true if the question exists and accepts the answer; false for an
     *         unknown question ID or an unrecognized, null, or blank answer
     */
    public boolean isAcceptedAnswer(int questionId, String answer) {
        QuestionNode question = questions.get(questionId);
        return question != null && question.accepts(answer);
    }

    /**
     * Returns the rarity score for an accepted answer.
     *
     * @param questionId ID of the question
     * @param answer accepted answer text
     * @return the answer's rarity score, from 1 through 100
     * @throws IllegalArgumentException if the question ID is unknown or the
     *                                  answer is null, blank, or not accepted
     */
    public int getRarityScore(int questionId, String answer) {
        return getQuestion(questionId).getAnswer(answer).getRarityScore();
    }

    /**
     * Returns the next question ID for an accepted answer.
     *
     * @param questionId ID of the question
     * @param answer accepted answer text
     * @return the next question ID, or {@link AnswerNode#NO_NEXT_QUESTION} if
     *         the answer ends the game
     * @throws IllegalArgumentException if the question ID is unknown or the
     *                                  answer is null, blank, or not accepted
     */
    public int getNextQuestionId(int questionId, String answer) {
        return getQuestion(questionId).getAnswer(answer).getNextQuestionId();
    }

    /**
     * Checks that every answer either points to a question in this bank or
     * uses the terminal marker.
     */
    private void validateConnections() {
        for (QuestionNode question : questions.values()) {
            for (String answerText : question.getAcceptedAnswers()) {
                int nextQuestionId = question.getAnswer(answerText).getNextQuestionId();
                if (nextQuestionId != AnswerNode.NO_NEXT_QUESTION
                        && !questions.containsKey(nextQuestionId)) {
                    throw new IllegalArgumentException(
                            "answer points to unknown question ID: " + nextQuestionId);
                }
            }
        }
    }

    /**
     * Reports whether every route from the start has exactly GAME_LENGTH
     * answers. Memoization avoids rechecking a shared question at the same
     * remaining round count.
     */
    private boolean allStartingRoutesHaveSevenAnswers() {
        Map<Integer, Map<Integer, Boolean>> memo = new HashMap<>();
        return routesHaveRequiredLength(startingQuestionId, GAME_LENGTH, memo);
    }

    /**
     * Checks all answer paths from {@code questionId} with
     * {@code answersRemaining} turns left.
     */
    private boolean routesHaveRequiredLength(
            int questionId, int answersRemaining,
            Map<Integer, Map<Integer, Boolean>> memo) {
        Map<Integer, Boolean> resultsForRound =
                memo.computeIfAbsent(answersRemaining, ignored -> new HashMap<>());
        Boolean knownResult = resultsForRound.get(questionId);
        if (knownResult != null) {
            return knownResult;
        }

        QuestionNode question = questions.get(questionId);
        for (String answerText : question.getAcceptedAnswers()) {
            int nextQuestionId = question.getAnswer(answerText).getNextQuestionId();
            if (answersRemaining == 1) {
                if (nextQuestionId != AnswerNode.NO_NEXT_QUESTION) {
                    resultsForRound.put(questionId, false);
                    return false;
                }
            } else if (nextQuestionId == AnswerNode.NO_NEXT_QUESTION
                    || !routesHaveRequiredLength(nextQuestionId, answersRemaining - 1, memo)) {
                resultsForRound.put(questionId, false);
                return false;
            }
        }

        resultsForRound.put(questionId, true);
        return true;
    }

    /** Checks the representation invariant. */
    private void checkRep() {
        assert questions != null && !questions.isEmpty();
        assert questions.containsKey(startingQuestionId);
        for (Map.Entry<Integer, QuestionNode> entry : questions.entrySet()) {
            assert entry.getKey() != null && entry.getKey() > 0;
            assert entry.getValue() != null;
            assert entry.getKey() == entry.getValue().getId();
        }
        assert allConnectionsAreValid();
        assert allStartingRoutesHaveSevenAnswers();
    }

    /** Returns whether all nonterminal answer connections are in this bank. */
    private boolean allConnectionsAreValid() {
        for (QuestionNode question : questions.values()) {
            for (String answerText : question.getAcceptedAnswers()) {
                int nextQuestionId = question.getAnswer(answerText).getNextQuestionId();
                if (nextQuestionId != AnswerNode.NO_NEXT_QUESTION
                        && !questions.containsKey(nextQuestionId)) {
                    return false;
                }
            }
        }
        return true;
    }
}
