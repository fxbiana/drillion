import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.text.Normalizer;
import java.util.regex.Pattern;

/**
 * An immutable trivia question and the answers accepted for it.
 *
 * <p>Abstract state: a positive question ID, a prompt, a group of related
 * prompts, and accepted answers with their rarity scores and direct links.
 *
 * <p>Representation:
 * <ul>
 *   <li>{@code id} is this question's ID.</li>
 *   <li>{@code text} is this question's prompt.</li>
 *   <li>{@code group} identifies this prompt's trivia category.</li>
 *   <li>{@code answersByNormalizedText} maps normalized accepted answer text
 *       to its {@link AnswerNode}.</li>
 * </ul>
 *
 * <p>AF: The abstract question has ID {@code id}, prompt {@code text}, group
 * {@code group}, source groups {@code sourceGroups}, and
 * exactly the accepted answers represented by the keys of
 * {@code answersByNormalizedText}.
 *
 * <p>RI: {@code id} is positive; {@code text} and {@code group} are non-null and nonblank; the
 * answer map is non-null and nonempty; every key is non-null and nonblank and
 * equals the normalized text of its non-null value; and no two keys normalize
 * to the same string. Source groups are nonblank and trimmed.
 *
 * <p>Representation exposure: All fields are private and final. The
 * constructor defensively copies the supplied map, and answer collections
 * returned by this class are unmodifiable.
 */
public final class QuestionNode {
    private static final Pattern LATIN_ACCENTS = Pattern.compile("(?<=\\p{IsLatin})\\p{M}+");

    /** Positive ID of this question. */
    private final int id;

    /** Prompt shown to the player. */
    private final String text;
    private final String group;
    private final Set<String> sourceGroups;

    /** Accepted normalized answer text mapped to its answer data. */
    private final Map<String, AnswerNode> answersByNormalizedText;

    /**
     * Creates a question with its accepted answers and a group based on its ID.
     *
     * @param id positive question ID
     * @param text nonblank prompt
     * @param answers map from answer text to its answer data; keys are
     *                normalized by trimming surrounding whitespace and
     *                ignoring capitalization
     * @throws IllegalArgumentException if the ID is not positive, the prompt
     *                                  is null or blank, the map is null or
     *                                  empty, an entry is invalid, or two keys
     *                                  normalize to the same answer
     */
    public QuestionNode(int id, String text, Map<String, AnswerNode> answers) {
        this(id, text, "question:" + id, answers);
    }

    /**
     * Creates a question with an explicit group.
     *
     * @param id positive question ID
     * @param text nonblank prompt
     * @param group nonblank group identifier, trimmed before storing
     * @param answers nonempty map of answer texts to answer data, with unique normalized keys
     * @throws IllegalArgumentException if any argument or answer entry is invalid
     */
    public QuestionNode(int id, String text, String group, Map<String, AnswerNode> answers) {
        this(id, text, group, answers, Set.of());
    }

    /**
     * Creates a question with source groups that can lead to it.
     *
     * @param id positive question ID
     * @param text nonblank prompt
     * @param group nonblank group identifier
     * @param answers nonempty map of accepted answer texts to answer data
     * @param sourceGroups source group identifiers, trimmed and copied
     * @throws IllegalArgumentException if any argument is invalid
     */
    public QuestionNode(int id, String text, String group, Map<String, AnswerNode> answers,
            Set<String> sourceGroups) {
        if (id <= 0) {
            throw new IllegalArgumentException("id must be positive");
        }
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("text must not be null or blank");
        }
        if (group == null || group.isBlank()) {
            throw new IllegalArgumentException("group must not be null or blank");
        }
        if (answers == null || answers.isEmpty()) {
            throw new IllegalArgumentException("answers must not be null or empty");
        }
        if (sourceGroups == null || sourceGroups.stream().anyMatch(
                groupName -> groupName == null || groupName.isBlank())) {
            throw new IllegalArgumentException("source groups must be nonblank");
        }

        Map<String, AnswerNode> copiedAnswers = new HashMap<>();
        for (Map.Entry<String, AnswerNode> entry : answers.entrySet()) {
            String answerText = entry.getKey();
            AnswerNode answerNode = entry.getValue();
            if (answerText == null || answerText.trim().isEmpty()) {
                throw new IllegalArgumentException("answer keys must not be null or blank");
            }
            if (answerNode == null) {
                throw new IllegalArgumentException("answer values must not be null");
            }

            String normalizedKey = normalizeAnswer(answerText);
            if (!normalizedKey.equals(normalizeAnswer(answerNode.getAnswerText()))) {
                throw new IllegalArgumentException(
                        "each answer key must match its AnswerNode text after normalization");
            }
            if (copiedAnswers.containsKey(normalizedKey)) {
                throw new IllegalArgumentException(
                        "answer keys must be unique after normalization");
            }
            copiedAnswers.put(normalizedKey, answerNode);
        }

        this.id = id;
        this.text = text.trim();
        this.group = group.strip();
        this.sourceGroups = sourceGroups.stream().map(String::strip)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        this.answersByNormalizedText = Collections.unmodifiableMap(copiedAnswers);
        checkRep();
    }

    /**
     * Returns this question's ID.
     *
     * @return the positive question ID
     */
    public int getId() {
        checkRep();
        return id;
    }

    /**
     * Returns this question's prompt.
     *
     * @return the prompt text
     */
    public String getText() {
        checkRep();
        return text;
    }

    /**
     * Returns the group shared by prompts that ask for the same kind of recall.
     *
     * @return the nonblank group identifier
     */
    public String getGroup() {
        checkRep();
        return group;
    }

    /**
     * Returns the groups that can lead directly to this question.
     *
     * @return immutable source group identifiers
     */
    public Set<String> getSourceGroups() {
        checkRep();
        return sourceGroups;
    }

    /**
     * Reports whether this question accepts {@code answer}.
     * Matching trims surrounding whitespace and ignores capitalization and Latin accents.
     *
     * @param answer submitted answer text
     * @return true if the normalized answer is accepted, false for null, blank,
     *         or unrecognized text
     */
    public boolean accepts(String answer) {
        checkRep();
        if (answer == null || answer.trim().isEmpty()) {
            return false;
        }
        return answersByNormalizedText.containsKey(normalizeAnswer(answer));
    }

    /**
     * Returns the accepted-answer data matching {@code answer}.
     * Matching trims surrounding whitespace and ignores capitalization and Latin accents.
     *
     * @param answer accepted answer text
     * @return the immutable data for the matching answer
     * @throws IllegalArgumentException if the answer is null, blank, or not
     *                                  accepted by this question
     */
    public AnswerNode getAnswer(String answer) {
        checkRep();
        if (answer == null || answer.trim().isEmpty()) {
            throw new IllegalArgumentException("answer must not be null or blank");
        }
        AnswerNode result = answersByNormalizedText.get(normalizeAnswer(answer));
        if (result == null) {
            throw new IllegalArgumentException("answer is not accepted by this question");
        }
        return result;
    }

    /**
     * Suggests the only accepted answer matching a partial or mistyped guess.
     * A partial guess needs at least four characters and must match from
     * the start of the answer or immediately after a space. A typo needs at
     * least five characters and one insertion, deletion, substitution, or adjacent swap.
     *
     * @param answer submitted guess, possibly null
     * @return the canonical suggestion, or an empty optional for an exact,
     *         missing, unmatched, or ambiguous guess
     */
    public Optional<String> suggestAnswer(String answer) {
        checkRep();
        if (answer == null) {
            return Optional.empty();
        }
        String guess = normalizeAnswer(answer);
        if (guess.length() < 4 || answersByNormalizedText.containsKey(guess)) {
            return Optional.empty();
        }
        var candidates = answersByNormalizedText.entrySet().stream()
                .filter(entry -> entry.getKey().startsWith(guess)
                        || entry.getKey().contains(" " + guess)
                        || (guess.length() >= 5 && isOneEditAway(guess, entry.getKey())))
                .map(entry -> entry.getValue().getAnswerText())
                .limit(2)
                .toList();
        return candidates.size() == 1 ? Optional.of(candidates.get(0)) : Optional.empty();
    }

    /** Returns whether two different strings are separated by a single typing edit. */
    private static boolean isOneEditAway(String guess, String candidate) {
        if (Math.abs(guess.length() - candidate.length()) > 1) {
            return false;
        }
        String shorter = guess.length() <= candidate.length() ? guess : candidate;
        String longer = guess.length() <= candidate.length() ? candidate : guess;
        int mismatch = 0;
        while (mismatch < shorter.length()
                && shorter.charAt(mismatch) == longer.charAt(mismatch)) {
            mismatch++;
        }
        if (shorter.length() != longer.length()) {
            return shorter.regionMatches(mismatch, longer, mismatch + 1,
                    shorter.length() - mismatch);
        }
        if (mismatch == shorter.length()) {
            return false;
        }
        if (shorter.regionMatches(mismatch + 1, longer, mismatch + 1,
                shorter.length() - mismatch - 1)) {
            return true;
        }
        return mismatch + 1 < shorter.length()
                && shorter.charAt(mismatch) == longer.charAt(mismatch + 1)
                && shorter.charAt(mismatch + 1) == longer.charAt(mismatch)
                && shorter.regionMatches(mismatch + 2, longer, mismatch + 2,
                        shorter.length() - mismatch - 2);
    }

    /**
     * Returns the normalized keys for all accepted answers.
     *
     * @return an unmodifiable set of accepted answers, in normalized form
     */
    public Set<String> getAcceptedAnswers() {
        checkRep();
        return answersByNormalizedText.keySet();
    }

    /**
     * Normalizes answer text for matching by trimming its ends and ignoring
     * capitalization and Latin accents.
     *
     * @param answer non-null answer text
     * @return normalized answer text
     */
    static String normalizeAnswer(String answer) {
        String decomposed = Normalizer.normalize(answer.trim().toLowerCase(Locale.ROOT),
                Normalizer.Form.NFD);
        return Normalizer.normalize(LATIN_ACCENTS.matcher(decomposed).replaceAll(""),
                Normalizer.Form.NFC);
    }

    /** Checks structural invariants. The constructor validates the immutable entries. */
    private void checkRep() {
        assert id > 0;
        assert text != null && !text.trim().isEmpty();
        assert group != null && !group.isBlank();
        assert answersByNormalizedText != null && !answersByNormalizedText.isEmpty();
        assert sourceGroups != null;
    }
}
