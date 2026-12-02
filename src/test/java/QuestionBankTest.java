import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Tests for {@link AnswerNode}, {@link QuestionNode}, and {@link QuestionBank}. */
public class QuestionBankTest {

    @Test
    public void answerNodeStoresValuesAndTrimsText() {
        AnswerNode answer = new AnswerNode("  Paris  ", 42, 2);

        assertEquals("Paris", answer.getAnswerText());
        assertEquals(42, answer.getRarityScore());
        assertEquals(2, answer.getNextQuestionId());
    }

    @Test
    public void answerNodeAllowsTerminalAnswer() {
        AnswerNode answer = new AnswerNode("Final answer", 100,
                AnswerNode.NO_NEXT_QUESTION);

        assertEquals(AnswerNode.NO_NEXT_QUESTION, answer.getNextQuestionId());
    }

    @Test
    public void answerNodeRejectsInvalidValues() {
        assertThrows(IllegalArgumentException.class,
                () -> new AnswerNode(null, 10, 2));
        assertThrows(IllegalArgumentException.class,
                () -> new AnswerNode("  ", 10, 2));
        assertThrows(IllegalArgumentException.class,
                () -> new AnswerNode("Answer", 0, 2));
        assertThrows(IllegalArgumentException.class,
                () -> new AnswerNode("Answer", 101, 2));
        assertThrows(IllegalArgumentException.class,
                () -> new AnswerNode("Answer", 10, 0));
        assertThrows(IllegalArgumentException.class,
                () -> new AnswerNode("Answer", 10, -2));
    }

    @Test
    public void questionNodeMatchesCaseAndSurroundingWhitespace() {
        QuestionNode question = question(1, answer("Mount Rainier", 20, 2));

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
        suppliedAnswers.put("Rainier", answer("Rainier", 20, 2));
        QuestionNode question = new QuestionNode(1, "Washington mountain?", suppliedAnswers);

        suppliedAnswers.clear();
        assertTrue(question.accepts("Rainier"));
        assertThrows(UnsupportedOperationException.class,
                () -> question.getAcceptedAnswers().clear());
    }

    @Test
    public void questionNodeRejectsInvalidPromptAndAnswerMap() {
        Map<String, AnswerNode> validAnswers = Map.of("Yes", answer("Yes", 1, 2));
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionNode(0, "Prompt", validAnswers));
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionNode(1, "  ", validAnswers));
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionNode(1, "Prompt", null));
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionNode(1, "Prompt", Map.of()));

        Map<String, AnswerNode> mismatched = Map.of("Yes", answer("No", 1, 2));
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionNode(1, "Prompt", mismatched));
    }

    @Test
    public void questionNodeRejectsKeysThatCollideAfterNormalization() {
        Map<String, AnswerNode> duplicateNormalizedKeys = new HashMap<>();
        duplicateNormalizedKeys.put("yes", answer("yes", 1, 2));
        duplicateNormalizedKeys.put(" YES ", answer("YES", 2, 2));

        assertThrows(IllegalArgumentException.class,
                () -> new QuestionNode(1, "Prompt", duplicateNormalizedKeys));
    }

    @Test
    public void questionNodeThrowsWhenRetrievingUnacceptedAnswer() {
        QuestionNode question = question(1, answer("Yes", 1, 2));

        assertThrows(IllegalArgumentException.class,
                () -> question.getAnswer("No"));
        assertThrows(IllegalArgumentException.class,
                () -> question.getAnswer(null));
    }

    @Test
    public void questionBankLooksUpAnswersScoresAndNextQuestions() {
        QuestionBank bank = makeBank();

        assertEquals(1, bank.getStartingQuestionId());
        assertEquals("Choose a route", bank.getQuestion(1).getText());
        assertTrue(bank.isAcceptedAnswer(1, " BRANCH A "));
        assertFalse(bank.isAcceptedAnswer(1, "unknown"));
        assertFalse(bank.isAcceptedAnswer(99, "branch a"));
        assertEquals(10, bank.getRarityScore(1, "Branch A"));
        assertEquals(2, bank.getNextQuestionId(1, "branch a"));
        assertEquals(AnswerNode.NO_NEXT_QUESTION,
                bank.getNextQuestionId(8, "finish"));
    }

    @Test
    public void questionBankCopiesItsQuestionMap() {
        Map<Integer, QuestionNode> questions = sevenRoundQuestions();
        QuestionBank bank = new QuestionBank(questions, 1);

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
                () -> bank.getNextQuestionId(1, null));
    }

    @Test
    public void questionBankRejectsMissingStartAndMismatchedMapKey() {
        Map<Integer, QuestionNode> questions = sevenRoundQuestions();
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionBank(questions, 99));

        Map<Integer, QuestionNode> mismatched = new HashMap<>(questions);
        mismatched.put(99, question(1, answer("Branch A", 10, 2)));
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionBank(mismatched, 1));
    }

    @Test
    public void questionBankRejectsUnknownNextQuestion() {
        Map<Integer, QuestionNode> questions = sevenRoundQuestions();
        questions.put(8, question(8, answer("Finish", 18, 999)));

        assertThrows(IllegalArgumentException.class,
                () -> new QuestionBank(questions, 1));
    }

    @Test
    public void questionBankRejectsRouteThatEndsBeforeSevenAnswers() {
        Map<Integer, QuestionNode> questions = Map.of(
                1, question(1, answer("Finish too soon", 10,
                        AnswerNode.NO_NEXT_QUESTION)));

        assertThrows(IllegalArgumentException.class,
                () -> new QuestionBank(questions, 1));
    }

    @Test
    public void questionBankRejectsRouteThatContinuesAfterSevenAnswers() {
        Map<Integer, QuestionNode> questions = new HashMap<>();
        for (int id = 1; id <= 8; id++) {
            int nextId = id == 8 ? AnswerNode.NO_NEXT_QUESTION : id + 1;
            questions.put(id, question(id, answer("Answer " + id, 10, nextId)));
        }

        assertThrows(IllegalArgumentException.class,
                () -> new QuestionBank(questions, 1));
    }

    @Test
    public void defaultQuestionDataLoadsTheSevenRoundStoryAndScores() throws IOException {
        QuestionBank bank = QuestionBankLoader.loadDefault();
        String[] targetAnswers = {
            "Japan", "Subaru", "Orion", "Icarus", "Bessie Coleman",
            "Scott Joplin", "The Entertainer"
        };
        String[] prompts = {
            "Name a country.",
            "Name a Japanese car manufacturer.",
            "Name a constellation.",
            "Name a figure from Greek mythology.",
            "Name a pioneering aviator.",
            "Name a musician born in Texas.",
            "Name a ragtime composition."
        };
        int[] scores = {15, 45, 30, 55, 85, 90, 40};

        int questionId = bank.getStartingQuestionId();
        for (int round = 0; round < QuestionBank.GAME_LENGTH; round++) {
            QuestionNode question = bank.getQuestion(questionId);
            assertEquals(prompts[round], question.getText());
            assertTrue(bank.isAcceptedAnswer(questionId, targetAnswers[round]));
            assertEquals(scores[round], bank.getRarityScore(questionId, targetAnswers[round]));
            AnswerNode answer = question.getAnswer(targetAnswers[round]);
            if (round < QuestionBank.GAME_LENGTH - 1) {
                questionId = answer.getNextQuestionId();
            } else {
                assertEquals(AnswerNode.NO_NEXT_QUESTION, answer.getNextQuestionId());
            }
        }
    }

    @Test
    public void defaultQuestionDataIncludesDifferentRarityChoices() throws IOException {
        QuestionBank bank = QuestionBankLoader.loadDefault();

        assertEquals(85, bank.getRarityScore(1, "Tuvalu"));
        assertEquals(8, bank.getNextQuestionId(1, "Tuvalu"));
        assertEquals(10, bank.getRarityScore(2, "Toyota"));
        assertEquals(90, bank.getRarityScore(3, "Reticulum"));
        assertEquals(3, bank.getNextQuestionId(8, "Hyundai"));
    }

    @Test
    public void loaderReportsMissingResource() {
        assertThrows(IOException.class,
                () -> QuestionBankLoader.loadFromResource("missing-questions.json"));
    }

    private static QuestionBank makeBank() {
        return new QuestionBank(sevenRoundQuestions(), 1);
    }

    /**
     * Creates a bank with two first-step branches that later share question 4.
     * Both routes contain seven correct answers, ending at question 8.
     */
    private static Map<Integer, QuestionNode> sevenRoundQuestions() {
        Map<Integer, QuestionNode> questions = new HashMap<>();
        questions.put(1, question(1,
                answer("Branch A", 10, 2), answer("Branch B", 30, 3)));
        questions.put(2, question(2, answer("Continue", 11, 4)));
        questions.put(3, question(3, answer("Continue", 12, 4)));
        questions.put(4, question(4, answer("Continue", 14, 5)));
        questions.put(5, question(5, answer("Continue", 15, 6)));
        questions.put(6, question(6, answer("Continue", 16, 7)));
        questions.put(7, question(7, answer("Continue", 17, 8)));
        questions.put(8, question(8,
                answer("Finish", 18, AnswerNode.NO_NEXT_QUESTION)));
        return questions;
    }

    private static QuestionNode question(int id, AnswerNode... answers) {
        Map<String, AnswerNode> answerMap = new HashMap<>();
        for (AnswerNode answer : answers) {
            answerMap.put(answer.getAnswerText(), answer);
        }
        return new QuestionNode(id, id == 1 ? "Choose a route" : "Question " + id,
                answerMap);
    }

    private static AnswerNode answer(String text, int score, int nextQuestionId) {
        return new AnswerNode(text, score, nextQuestionId);
    }
}
