import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Tests for {@link AnswerNode}, {@link QuestionNode}, and {@link QuestionBank}. */
public class QuestionBankTest {

    @Test
    public void answerNodeStoresValuesAndTrimsText() {
        AnswerNode answer = new AnswerNode("  Paris  ", 42);

        assertEquals("Paris", answer.getAnswerText());
        assertEquals(42, answer.getRarityScore());
    }

    @Test
    public void answerNodeRejectsInvalidValues() {
        assertThrows(IllegalArgumentException.class,
                () -> new AnswerNode(null, 10));
        assertThrows(IllegalArgumentException.class,
                () -> new AnswerNode("  ", 10));
        assertThrows(IllegalArgumentException.class,
                () -> new AnswerNode("Answer", 0));
        assertThrows(IllegalArgumentException.class,
                () -> new AnswerNode("Answer", 101));
    }

    @Test
    public void questionNodeMatchesCaseAndSurroundingWhitespace() {
        QuestionNode question = question(1, answer("Mount Rainier", 20));

        assertTrue(question.accepts("  MOUNT RAINIER "));
        assertEquals("Mount Rainier", question.getAnswer(" mount rainier ")
                .getAnswerText());
        assertFalse(question.accepts("Mount Baker"));
        assertFalse(question.accepts(null));
        assertFalse(question.accepts("   "));
    }

    @Test
    public void questionNodeCopiesMapAndDoesNotExposeItsKeys() {
        Map<String, AnswerNode> suppliedAnswers = new HashMap<>();
        suppliedAnswers.put("Rainier", answer("Rainier", 20));
        QuestionNode question = new QuestionNode(1, "Washington mountain?", suppliedAnswers);

        suppliedAnswers.clear();
        assertTrue(question.accepts("Rainier"));
        assertThrows(UnsupportedOperationException.class,
                () -> question.getAcceptedAnswers().clear());
    }

    @Test
    public void questionNodeRejectsInvalidPromptAndAnswerMap() {
        Map<String, AnswerNode> validAnswers = Map.of("Yes", answer("Yes", 1));
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionNode(0, "Prompt", validAnswers));
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionNode(1, "  ", validAnswers));
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionNode(1, "Prompt", null));
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionNode(1, "Prompt", Map.of()));

        Map<String, AnswerNode> mismatched = Map.of("Yes", answer("No", 1));
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionNode(1, "Prompt", mismatched));
    }

    @Test
    public void questionNodeRejectsKeysThatCollideAfterNormalization() {
        Map<String, AnswerNode> duplicateNormalizedKeys = new HashMap<>();
        duplicateNormalizedKeys.put("yes", answer("yes", 1));
        duplicateNormalizedKeys.put(" YES ", answer("YES", 2));

        assertThrows(IllegalArgumentException.class,
                () -> new QuestionNode(1, "Prompt", duplicateNormalizedKeys));
    }

    @Test
    public void questionNodeThrowsWhenRetrievingUnacceptedAnswer() {
        QuestionNode question = question(1, answer("Yes", 1));

        assertThrows(IllegalArgumentException.class,
                () -> question.getAnswer("No"));
        assertThrows(IllegalArgumentException.class,
                () -> question.getAnswer(null));
    }

    @Test
    public void questionBankLooksUpScoresAndWholePhraseMatches() {
        QuestionBank bank = makeBank();

        assertEquals("Choose a route", bank.getQuestion(1).getText());
        assertTrue(bank.isAcceptedAnswer(1, " BRANCH A "));
        assertFalse(bank.isAcceptedAnswer(1, "unknown"));
        assertFalse(bank.isAcceptedAnswer(99, "branch a"));
        assertEquals(10, bank.getRarityScore(1, "Branch A"));
        assertEquals(Set.of(2), bank.getMatchingQuestionIds("branch a"));
        assertThrows(UnsupportedOperationException.class,
                () -> bank.getMatchingQuestionIds("branch a").clear());
        assertEquals(11, bank.getRarityScore(2, "Continue"));
        assertEquals(12, bank.getRarityScore(3, "Continue"));
    }

    @Test
    public void questionBankCopiesItsQuestionMap() {
        Map<Integer, QuestionNode> questions = sevenRoundQuestions();
        QuestionBank bank = new QuestionBank(questions);

        questions.clear();
        assertEquals("Choose a route", bank.getQuestion(1).getText());
    }

    @Test
    public void questionBankRejectsUnknownQuestionAndAnswer() {
        QuestionBank bank = makeBank();

        assertThrows(IllegalArgumentException.class, () -> bank.getQuestion(99));
        assertThrows(IllegalArgumentException.class,
                () -> bank.getRarityScore(1, "unknown"));
        assertThrows(IllegalArgumentException.class,
                () -> bank.getRarityScore(1, null));
    }

    @Test
    public void questionBankRejectsUnknownFallbackAndMismatchedMapKey() {
        Map<Integer, QuestionNode> questions = sevenRoundQuestions();
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionBank(questions, Set.of(99)));

        Map<Integer, QuestionNode> mismatched = new HashMap<>(questions);
        mismatched.put(99, question(1, answer("Branch A", 10)));
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionBank(mismatched));
    }

    @Test
    public void questionBankRejectsFewerThanSevenQuestions() {
        Map<Integer, QuestionNode> questions = Map.of(
                1, question(1, answer("Finish too soon", 10)));

        assertThrows(IllegalArgumentException.class,
                () -> new QuestionBank(questions));
    }

    @Test
    public void defaultCatalogPreservesAuthoredScoresAndMatches() throws IOException {
        QuestionBank bank = QuestionBankLoader.loadDefault();
        assertEquals(45, bank.getRarityScore(2, "Subaru"));
        assertEquals(90, bank.getRarityScore(6, "Scott Joplin"));
        assertTrue(bank.getMatchingQuestionIds(" JAPAN ").containsAll(Set.of(2, 8, 19)));
        bank.validateMinimumMatches(1);
        assertFalse(bank.isAcceptedAnswer(2, "Japan"));
    }

    @Test
    public void defaultQuestionDataIncludesDifferentRarityChoices() throws IOException {
        QuestionBank bank = QuestionBankLoader.loadDefault();

        assertEquals(85, bank.getRarityScore(1, "Tuvalu"));
        assertEquals(10, bank.getRarityScore(2, "Toyota"));
        assertEquals(90, bank.getRarityScore(3, "Reticulum"));
    }

    @Test
    public void geographyPilotUsesMembershipAndPerQuestionRarity() throws IOException {
        QuestionBank bank = QuestionBankLoader.loadDefault();

        assertEquals(193, bank.getQuestion(1).getAcceptedAnswers().size());
        assertEquals(100, bank.getRarityScore(1, "Sao Tome and Principe"));
        assertEquals(85, bank.getRarityScore(11, "Sao Tome and Principe"));
        assertFalse(bank.isAcceptedAnswer(19, "Japan"));
        assertTrue(bank.isAcceptedAnswer(19, "South Korea"));
        assertTrue(bank.isAcceptedAnswer(14, "Mexico"));
        assertFalse(bank.isAcceptedAnswer(14, "Canada"));
        assertTrue(bank.isAcceptedAnswer(27, "Tuvalu"));
        assertFalse(bank.isAcceptedAnswer(27, "Australia"));
    }

    @Test
    public void rejectsKeywordsWithTooFewMatchingFollowUps() {
        QuestionBank bank = makeBank();
        assertThrows(IllegalArgumentException.class, () -> bank.validateMinimumMatches(1));
        assertThrows(IllegalArgumentException.class, () -> bank.validateMinimumMatches(0));
    }

    @Test
    public void loaderReportsMissingResource() {
        assertThrows(IOException.class,
                () -> QuestionBankLoader.loadFromResources("missing-questions.json", "answers.json"));
    }

    private static QuestionBank makeBank() {
        return new QuestionBank(sevenRoundQuestions());
    }

    private static Map<Integer, QuestionNode> sevenRoundQuestions() {
        Map<Integer, QuestionNode> questions = new HashMap<>();
        questions.put(1, question(1,
                answer("Branch A", 10), answer("Branch B", 30)));
        questions.put(2, question(2, answer("Continue", 11)));
        questions.put(3, question(3, answer("Continue", 12)));
        questions.put(4, question(4, answer("Continue", 14)));
        questions.put(5, question(5, answer("Continue", 15)));
        questions.put(6, question(6, answer("Continue", 16)));
        questions.put(7, question(7, answer("Continue", 17)));
        questions.put(8, question(8,
                answer("Finish", 18)));
        return questions;
    }

    private static QuestionNode question(int id, AnswerNode... answers) {
        Map<String, AnswerNode> answerMap = new HashMap<>();
        for (AnswerNode answer : answers) {
            answerMap.put(answer.getAnswerText(), answer);
        }
        String prompt = switch (id) {
            case 1 -> "Choose a route";
            case 2 -> "What follows Branch A?";
            case 3 -> "What follows Branch AB?";
            default -> "Question " + id;
        };
        return new QuestionNode(id, prompt, answerMap);
    }

    private static AnswerNode answer(String text, int score) {
        return new AnswerNode(text, score);
    }
}
