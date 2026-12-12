import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * An immutable bank of questions and their accepted answers.
 *
 * <p>Abstract state: a catalog of categorized trivia questions, their answers,
 * rarity scores, follow-up links, and eligible opening and fallback questions.
 *
 * <p>AF: questions maps IDs to prompts and answers, fallbackQuestionIds lists
 * generic opening and fallback prompts, and matches maps each accepted answer
 * to questions with an accepted answer containing any of its words.
 * groupFollowUps indexes prompts by source group.
 * RI: The bank has at least seven questions, all IDs match their questions,
 * the fallback pool is nonempty and all its IDs exist, and the index contains
 * only valid question IDs. Group links refer to known groups and direct answer
 * links refer to another question in the bank.
 * Representation exposure: The constructor copies its map. Its values and
 * the sets returned by this class are immutable.
 */
public final class QuestionBank {

    /** Number of rounds in a complete game. */
    public static final int GAME_LENGTH = 7;

    /** All questions, indexed by their IDs. */
    private final Map<Integer, QuestionNode> questions;

    private static final String WORD = "[\\p{L}\\p{M}\\p{N}_]";
    private static final Pattern WHOLE_WORD = Pattern.compile(WORD + "+(?:'" + WORD + "+)*");
    private static final Set<String> COMMON_WORDS = Set.of(
            "a", "an", "and", "as", "at", "by", "for", "from", "i", "in",
            "into", "of", "on", "or", "the", "to", "with");
    private final Map<String, Set<Integer>> matches;
    private final Set<Integer> fallbackQuestionIds;
    private final Map<String, Set<Integer>> groupFollowUps;

    /**
     * Creates a bank whose questions are eligible as fallback prompts.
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

        for (QuestionNode question : this.questions.values()) {
            for (String answer : question.getAcceptedAnswers()) {
                Set<Integer> targets = question.getAnswer(answer).getFollowUpQuestionIds();
                if (targets.contains(question.getId()) || !this.questions.keySet().containsAll(targets)) {
                    throw new IllegalArgumentException("invalid follow-up for question "
                            + question.getId() + " and answer " + answer);
                }
            }
        }
        matches = indexMatches();
        groupFollowUps = indexGroupFollowUps();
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
        checkRep();
        QuestionNode question = questions.get(questionId);
        if (question == null) {
            throw new IllegalArgumentException("unknown question ID: " + questionId);
        }
        return question;
    }

    /**
     * Reports whether the given question accepts the submitted answer.
     * Answer matching trims whitespace and ignores capitalization and Latin accents.
     *
     * @param questionId ID of the question
     * @param answer submitted answer text
     * @return true if the question exists and accepts the answer; false for an
     *         unknown question ID or an unrecognized, null, or blank answer
     */
    public boolean isAcceptedAnswer(int questionId, String answer) {
        checkRep();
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
        checkRep();
        return questions.keySet();
    }

    /**
     * Returns the generic prompts eligible when a keyword has no unseen match.
     *
     * @return an immutable set of fallback question IDs
     */
    public Set<Integer> getFallbackQuestionIds() {
        checkRep();
        return fallbackQuestionIds;
    }

    /**
     * Returns questions whose answer pools share a whole word with the accepted answer,
     * excluding common words.
     *
     * @param keyword accepted answer text, ignoring case and surrounding whitespace
     * @return immutable matching IDs, or an empty set if none match
     */
    public Set<Integer> getMatchingQuestionIds(String keyword) {
        checkRep();
        return keyword == null ? Set.of() : matches.getOrDefault(normalize(keyword), Set.of());
    }

    /**
     * Returns direct follow-ups and candidates linked by group or answer words.
     *
     * @param questionId ID of the source question
     * @param answer accepted answer to that question
     * @return immutable candidate question IDs
     * @throws IllegalArgumentException if the question ID is unknown
     */
    public Set<Integer> getFollowUpQuestionIds(int questionId, String answer) {
        QuestionNode question = getQuestion(questionId);
        if (!question.accepts(answer)) {
            return Set.of();
        }
        Set<Integer> candidates = new HashSet<>(getMatchingQuestionIds(answer));
        candidates.addAll(question.getAnswer(answer).getFollowUpQuestionIds());
        candidates.addAll(groupFollowUps.getOrDefault(question.getGroup(), Set.of()));
        return Set.copyOf(candidates);
    }

    /** Indexes follow-up prompts by the groups that can lead to them. */
    private Map<String, Set<Integer>> indexGroupFollowUps() {
        Set<String> groups = new HashSet<>();
        questions.values().forEach(question -> groups.add(question.getGroup()));
        Map<String, Set<Integer>> byGroup = new HashMap<>();
        for (QuestionNode question : questions.values()) {
            for (String source : question.getSourceGroups()) {
                if (!groups.contains(source)) {
                    throw new IllegalArgumentException("unknown source group: " + source);
                }
                byGroup.computeIfAbsent(source, ignored -> new HashSet<>()).add(question.getId());
            }
        }
        byGroup.replaceAll((source, ids) -> Set.copyOf(ids));
        return Map.copyOf(byGroup);
    }

    /**
     * Checks that every accepted answer has enough matching follow-up prompts.
     *
     * @param minimum number of matches other than the accepting question
     * @throws IllegalArgumentException if the minimum is below one or any answer falls short
     */
    public void validateMinimumMatches(int minimum) {
        checkRep();
        if (minimum < 1) {
            throw new IllegalArgumentException("minimumMatchingPrompts must be positive");
        }
        for (QuestionNode question : questions.values()) {
            for (String keyword : question.getAcceptedAnswers()) {
                Set<Integer> ids = getFollowUpQuestionIds(question.getId(), keyword);
                int followUps = ids.size() - (ids.contains(question.getId()) ? 1 : 0);
                if (followUps < minimum) {
                    throw new IllegalArgumentException("answer '" + keyword + "' on question "
                            + question.getId() + " has " + followUps + " matching follow-up prompts; "
                            + minimum + " required");
                }
            }
        }
    }

    /** Builds each answer's follow-ups from whole-word matches. */
    private Map<String, Set<Integer>> indexMatches() {
        Map<String, Set<String>> keywordsByAnswer = new HashMap<>();
        for (QuestionNode question : questions.values()) {
            for (String answer : question.getAcceptedAnswers()) {
                keywordsByAnswer.computeIfAbsent(normalize(answer), QuestionBank::branchKeywords);
            }
        }

        Map<String, Set<Integer>> index = new HashMap<>();
        for (QuestionNode question : questions.values()) {
            for (String answer : question.getAcceptedAnswers()) {
                for (String word : keywordsByAnswer.get(answer)) {
                    index.computeIfAbsent(word, ignored -> new HashSet<>()).add(question.getId());
                }
            }
        }

        Map<String, Set<Integer>> matchesByAnswer = new HashMap<>();
        keywordsByAnswer.forEach((answer, keywords) -> {
            Set<Integer> ids = new HashSet<>();
            for (String keyword : keywords) {
                ids.addAll(index.getOrDefault(keyword, Set.of()));
            }
            matchesByAnswer.put(answer, Set.copyOf(ids));
        });
        return Map.copyOf(matchesByAnswer);
    }

    /** Returns the distinct words in a normalized answer. */
    static Set<String> branchKeywords(String answer) {
        Set<String> keywords = new HashSet<>();
        Matcher word = WHOLE_WORD.matcher(normalize(answer).replace('\u2019', '\''));
        while (word.find()) {
            if (!COMMON_WORDS.contains(word.group())) {
                keywords.add(word.group());
            }
        }
        return keywords;
    }

    private static String normalize(String text) {
        return QuestionNode.normalizeAnswer(text);
    }

    /** Checks structural invariants. The constructor validates all immutable links. */
    private void checkRep() {
        assert questions != null && questions.size() >= GAME_LENGTH;
        assert fallbackQuestionIds != null && !fallbackQuestionIds.isEmpty();
        assert matches != null && groupFollowUps != null;
    }
}
