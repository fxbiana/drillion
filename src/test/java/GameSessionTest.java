import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Tests for {@link AnswerRecord} and {@link GameSession}. */
public class GameSessionTest {

    @Test
    public void answerRecordStoresValuesAndTrimsText() {
        AnswerRecord record = new AnswerRecord(3, "  Pacific Ocean  ", 55);

        assertEquals(3, record.getQuestionId());
        assertEquals("Pacific Ocean", record.getAnswerText());
        assertEquals(55, record.getPointsEarned());
    }

    @Test
    public void answerRecordRejectsInvalidValues() {
        assertThrows(IllegalArgumentException.class,
                () -> new AnswerRecord(0, "Answer", 10));
        assertThrows(IllegalArgumentException.class,
                () -> new AnswerRecord(1, "  ", 10));
        new AnswerRecord(1, "Answer", 0);
        assertThrows(IllegalArgumentException.class,
                () -> new AnswerRecord(1, "Answer", -1));
        assertThrows(IllegalArgumentException.class,
                () -> new AnswerRecord(1, "Answer", 101));
    }

    @Test
    public void newSessionStartsAtTheBankStartWithEmptyState() {
        GameSession session = new GameSession(makeBank());

        assertEquals(1, session.getCurrentQuestion().getId());
        assertEquals(0, session.getRoundsCompleted());
        assertEquals(0, session.getTotalScore());
        assertTrue(session.getAnswerHistory().isEmpty());
        assertFalse(session.isComplete());
    }

    @Test
    public void timeoutAdvancesWithoutPointsOrHistory() {
        GameSession session = new GameSession(makeBank());

        assertTrue(session.submitTimeout());
        assertEquals(2, session.getCurrentQuestion().getId());
        assertEquals(1, session.getRoundsCompleted());
        assertEquals(0, session.getTotalScore());
        assertTrue(session.getAnswerHistory().isEmpty());
    }

    @Test
    public void constructorRejectsNullBank() {
        assertThrows(IllegalArgumentException.class, () -> new GameSession(null));
    }

    @Test
    public void incorrectAnswerDoesNotChangeAnySessionState() {
        GameSession session = new GameSession(makeBank());

        assertFalse(session.submitAnswer("not an answer"));
        assertEquals(1, session.getCurrentQuestion().getId());
        assertEquals(0, session.getRoundsCompleted());
        assertEquals(0, session.getTotalScore());
        assertTrue(session.getAnswerHistory().isEmpty());

        assertFalse(session.submitAnswer(null));
        assertFalse(session.submitAnswer("   "));
        assertEquals(0, session.getRoundsCompleted());
    }

    @Test
    public void correctAnswersFollowOneBranchAndAccumulateScoreAndHistory() {
        GameSession session = new GameSession(makeBank());

        assertTrue(session.submitAnswer(" BRANCH A "));
        assertEquals(2, session.getCurrentQuestion().getId());
        assertEquals(1, session.getRoundsCompleted());
        assertEquals(10, session.getTotalScore());
        assertEquals(1, session.getAnswerHistory().size());
        assertEquals("Branch A", session.getAnswerHistory().get(0).getAnswerText());

        assertTrue(session.submitAnswer("continue"));
        assertEquals(4, session.getCurrentQuestion().getId());
        assertEquals(21, session.getTotalScore());
    }

    @Test
    public void questionDataUsesPromptsWithoutCategoryLabels() throws Exception {
        GameSession session = new GameSession(QuestionBankLoader.loadDefault());

        assertTrue(session.submitAnswer("Japan"));
        assertEquals("Name a Japanese car manufacturer.",
                session.getCurrentQuestion().getText());
    }

    @Test
    public void alternativeBranchCanBePlayedToCompletion() {
        GameSession session = new GameSession(makeBank());
        String[] answers = {
            "Branch B", "Continue", "Continue", "Continue",
            "Continue", "Continue", "Finish"
        };

        for (String answer : answers) {
            assertTrue(session.submitAnswer(answer));
        }

        assertTrue(session.isComplete());
        assertEquals(QuestionBank.GAME_LENGTH, session.getRoundsCompleted());
        assertEquals(122, session.getTotalScore());
        assertEquals(QuestionBank.GAME_LENGTH, session.getAnswerHistory().size());
        assertEquals(8, session.getCurrentQuestion().getId());
    }

    @Test
    public void localCountryAnswerSelectsTheAlternateAutomobileQuestion() throws Exception {
        GameSession session = new GameSession(QuestionBankLoader.loadDefault());

        assertTrue(session.submitAnswer("Tuvalu"));
        assertEquals(8, session.getCurrentQuestion().getId());
        assertEquals("Name a car manufacturer headquartered outside Japan.",
                session.getCurrentQuestion().getText());
        assertTrue(session.submitAnswer("Koenigsegg"));
        assertEquals(3, session.getCurrentQuestion().getId());

        String[] remainingAnswers = {
            "Orion", "Icarus", "Bessie Coleman", "Scott Joplin", "The Entertainer"
        };
        for (String answer : remainingAnswers) {
            assertTrue(session.submitAnswer(answer));
        }
        assertTrue(session.isComplete());
        assertEquals(470, session.getTotalScore());
    }

    @Test
    public void sessionCompletesAfterSevenCorrectAnswersAndRejectsMore() {
        GameSession session = new GameSession(makeBank());
        String[] answers = {
            "Branch A", "Continue", "Continue", "Continue",
            "Continue", "Continue", "Finish"
        };

        for (String answer : answers) {
            assertTrue(session.submitAnswer(answer));
        }
        int scoreAtCompletion = session.getTotalScore();
        List<AnswerRecord> historyAtCompletion = session.getAnswerHistory();

        assertTrue(session.isComplete());
        assertThrows(IllegalStateException.class,
                () -> session.submitAnswer("anything"));
        assertEquals(scoreAtCompletion, session.getTotalScore());
        assertEquals(historyAtCompletion, session.getAnswerHistory());
    }

    @Test
    public void historyIsDefensiveAndUnmodifiable() {
        GameSession session = new GameSession(makeBank());
        assertTrue(session.submitAnswer("Branch A"));

        List<AnswerRecord> earlierHistory = session.getAnswerHistory();
        assertTrue(session.submitAnswer("Continue"));
        assertEquals(1, earlierHistory.size());
        assertThrows(UnsupportedOperationException.class,
                () -> earlierHistory.clear());
    }

    @Test
    public void restartResetsQuestionScoreRoundsAndHistory() {
        GameSession session = new GameSession(makeBank());
        assertTrue(session.submitAnswer("Branch B"));
        assertTrue(session.submitAnswer("Continue"));

        session.restart();

        assertEquals(1, session.getCurrentQuestion().getId());
        assertEquals(0, session.getRoundsCompleted());
        assertEquals(0, session.getTotalScore());
        assertTrue(session.getAnswerHistory().isEmpty());
        assertFalse(session.isComplete());
    }

    private static QuestionBank makeBank() {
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
        return new QuestionBank(questions, 1);
    }

    private static QuestionNode question(int id, AnswerNode... answers) {
        Map<String, AnswerNode> answerMap = new HashMap<>();
        for (AnswerNode answer : answers) {
            answerMap.put(answer.getAnswerText(), answer);
        }
        return new QuestionNode(id, "Question " + id, answerMap);
    }

    private static AnswerNode answer(String text, int score, int nextQuestionId) {
        return new AnswerNode(text, score, nextQuestionId);
    }
}
