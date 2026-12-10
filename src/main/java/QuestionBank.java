import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An immutable bank of questions and their accepted answers.
 *
 * <p>AF: questions maps IDs to prompts and answers, fallbackQuestionIds lists
 * generic opening and fallback prompts, and matches indexes prompts by keyword.
 * RI: The bank has at least seven questions, all IDs match their questions,
 * the fallback pool is nonempty and all its IDs exist, and the index contains
 * only matching question IDs.
 * Representation exposure: The constructor copies its map. Its values and
 * the sets returned by this class are immutable.
 */
public final class QuestionBank {

    /** Number of correct answers in a complete game. */
    public static final int GAME_LENGTH = 7;

    /** All questions, indexed by their IDs. */
    private final Map<Integer, QuestionNode> questions;

    private static final String WORD = "[\\p{L}\\p{M}\\p{N}_]";
    private static final Pattern TOKEN = Pattern.compile(WORD + "+|[^\\s]");
    private final Map<String, Set<Integer>> matches;
    private final Set<Integer> fallbackQuestionIds;

    /**
     * Creates a bank whose questions are all eligible as fallback prompts.
     *
     * @param questions map from question IDs to immutable questions
     * @throws IllegalArgumentException if the bank has fewer than seven
     *         questions or contains invalid entries
     */
    public QuestionBank(Map<Integer, QuestionNode> questions) {
        this(questions, questions == null ? Set.of() : questions.keySet());
    }

    /**
     * Creates a bank with an explicit pool of generic fallback prompts.
     *
     * @param questions map from question IDs to immutable questions
     * @param fallbackQuestionIds nonempty set of IDs eligible for fallback
     * @throws IllegalArgumentException if the questions or fallback pool are invalid
     */
    public QuestionBank(Map<Integer, QuestionNode> questions,
            Set<Integer> fallbackQuestionIds) {
        if (questions == null || questions.size() < GAME_LENGTH) {
            throw new IllegalArgumentException("the bank must have at least seven questions");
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
        if (fallbackQuestionIds == null || fallbackQuestionIds.isEmpty()
                || !copiedQuestions.keySet().containsAll(fallbackQuestionIds)) {
            throw new IllegalArgumentException("fallback IDs must be a nonempty set of question IDs");
        }
        this.fallbackQuestionIds = Set.copyOf(fallbackQuestionIds);
        this.questions = Collections.unmodifiableMap(copiedQuestions);

        matches = indexMatches();
        checkRep();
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
     * Returns all question IDs in the bank.
     *
     * @return the immutable set of IDs
     */
    public Set<Integer> getQuestionIds() {
        return questions.keySet();
    }

    /**
     * Returns the generic prompts eligible when a keyword has no unseen match.
     *
     * @return an immutable set of fallback question IDs
     */
    public Set<Integer> getFallbackQuestionIds() {
        return fallbackQuestionIds;
    }

    /**
     * Returns the IDs of prompts containing a whole accepted word or phrase.
     *
     * @param keyword accepted answer text, ignoring case and surrounding whitespace
     * @return immutable matching IDs, or an empty set if none match
     */
    public Set<Integer> getMatchingQuestionIds(String keyword) {
        return keyword == null ? Set.of() : matches.getOrDefault(normalize(keyword), Set.of());
    }

    /**
     * Checks that every accepted answer has enough matching follow-up prompts.
     *
     * @param minimum number of matches other than the accepting question
     * @throws IllegalArgumentException if the minimum is below one or any answer falls short
     */
    public void validateMinimumMatches(int minimum) {
        if (minimum < 1) {
            throw new IllegalArgumentException("minimumMatchingPrompts must be positive");
        }
        for (QuestionNode question : questions.values()) {
            for (String keyword : question.getAcceptedAnswers()) {
                Set<Integer> ids = getMatchingQuestionIds(keyword);
                int followUps = ids.size() - (ids.contains(question.getId()) ? 1 : 0);
                if (followUps < minimum) {
                    throw new IllegalArgumentException("answer '" + keyword + "' on question "
                            + question.getId() + " has " + followUps + " matching follow-up prompts; "
                            + minimum + " required");
                }
            }
        }
    }

    /** Indexes matches by looking up only keywords whose first token occurs in a prompt. */
    private Map<String, Set<Integer>> indexMatches() {
        Map<String, Set<String>> byFirstToken = new HashMap<>();
        Map<String, Pattern> patterns = new HashMap<>();
        for (QuestionNode question : questions.values()) {
            for (String answer : question.getAcceptedAnswers()) {
                String keyword = normalize(answer);
                if (patterns.containsKey(keyword)) {
                    continue;
                }
                Matcher first = TOKEN.matcher(keyword);
                if (first.find()) {
                    byFirstToken.computeIfAbsent(first.group(), ignored -> new HashSet<>()).add(keyword);
                    patterns.put(keyword, Pattern.compile("(?<!" + WORD + ")"
                            + Pattern.quote(keyword) + "(?!" + WORD + ")"));
                }
            }
        }
        Map<String, Set<Integer>> index = new HashMap<>();
        for (QuestionNode question : questions.values()) {
            String prompt = normalize(question.getText());
            Matcher token = TOKEN.matcher(prompt);
            Set<String> candidates = new HashSet<>();
            while (token.find()) {
                candidates.addAll(byFirstToken.getOrDefault(token.group(), Set.of()));
            }
            for (String keyword : candidates) {
                if (patterns.get(keyword).matcher(prompt).find()) {
                    index.computeIfAbsent(keyword, ignored -> new HashSet<>()).add(question.getId());
                }
            }
        }
        index.replaceAll((keyword, ids) -> Set.copyOf(ids));
        return Map.copyOf(index);
    }

    private static String normalize(String text) {
        return text.trim().toLowerCase(Locale.ROOT);
    }

    /** Checks the representation invariant. */
    private void checkRep() {
        assert questions.size() >= GAME_LENGTH;
        assert !fallbackQuestionIds.isEmpty() && questions.keySet().containsAll(fallbackQuestionIds);
        for (Set<Integer> ids : matches.values()) {
            assert questions.keySet().containsAll(ids);
        }
    }
}
