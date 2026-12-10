import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
    public void newSessionStartsWithGenericPromptAndEmptyState() {
        QuestionBank bank = makeBank(Set.of(4, 5));
        GameSession session = new GameSession(bank);

        assertTrue(bank.getFallbackQuestionIds().contains(session.getCurrentQuestion().getId()));
        assertEquals(session.getCurrentQuestion().getText(), session.getCurrentPrompt());
        assertEquals(0, session.getRoundsCompleted());
        assertEquals(0, session.getTotalScore());
        assertTrue(session.getAnswerHistory().isEmpty());
        assertFalse(session.isComplete());
    }

    @Test
    public void wrongGuessesLeaveTheQuestionUnchangedUntilTimeout() {
        GameSession session = new GameSession(makeBank());
        int openingId = session.getCurrentQuestion().getId();
        assertFalse(session.submitAnswer("invalid answer"));
        assertFalse(session.submitAnswer("another wrong answer"));
        assertEquals(openingId, session.getCurrentQuestion().getId());
        assertTrue(session.getAnswerHistory().isEmpty());

        assertTrue(session.submitTimeout());
        assertEquals(0, session.getRoundsCompleted());
        assertEquals(0, session.getTotalScore());
        List<AnswerRecord> history = session.getAnswerHistory();
        assertEquals(1, history.size());
        assertEquals(openingId, history.get(0).getQuestionId());
        assertEquals("Skipped", history.get(0).getAnswerText());
        assertEquals(0, history.get(0).getPointsEarned());
        assertTrue(session.getCurrentQuestion().getId() != openingId);
    }

    @Test
    public void constructorRejectsNullBank() {
        assertThrows(IllegalArgumentException.class, () -> new GameSession(null));
    }

    @Test
    public void exhaustingTheBankEndsAnIncompleteRunWithoutRepeats() {
        GameSession session = new GameSession(makeBank());
        for (int i = 0; i < 8; i++) {
            assertFalse(session.isComplete());
            session.submitTimeout();
        }
        assertTrue(session.isExhausted());
        assertTrue(session.isComplete());
        assertEquals(0, session.getRoundsCompleted());
        assertEquals(8, session.getAnswerHistory().stream().map(AnswerRecord::getQuestionId)
                .distinct().count());
    }

    @Test
    public void correctAnswersFollowOneBranchAndAccumulateScoreAndHistory() {
        GameSession session = new GameSession(makeBank(Set.of(1, 4)));

        assertTrue(session.submitAnswer(" BRANCH A "));
        assertEquals(2, session.getCurrentQuestion().getId());
        assertEquals(1, session.getRoundsCompleted());
        assertEquals(10, session.getTotalScore());
        assertEquals(1, session.getAnswerHistory().size());
        assertEquals("Branch A", session.getAnswerHistory().get(0).getAnswerText());

        assertTrue(session.submitAnswer("continue"));
        assertTrue(session.getCurrentPrompt().startsWith("No vein was found. "));
        assertTrue(Set.of(1, 4).contains(session.getCurrentQuestion().getId()));
        assertEquals(21, session.getTotalScore());
    }

    @Test
    public void sessionCompletesAfterSevenCorrectAnswersAndRejectsMore() {
        GameSession session = new GameSession(makeBank());
        session.submitTimeout();
        for (int i = 0; i < QuestionBank.GAME_LENGTH; i++) {
            String answer = session.getCurrentQuestion().getAcceptedAnswers().iterator().next();
            assertTrue(session.submitAnswer(answer));
        }
        assertFalse(session.isExhausted());
        assertEquals(8, session.getAnswerHistory().size());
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
        session.submitTimeout();
        List<AnswerRecord> earlierHistory = session.getAnswerHistory();
        session.submitTimeout();

        assertEquals(1, earlierHistory.size());
        assertThrows(UnsupportedOperationException.class, () -> earlierHistory.clear());
    }

    @Test
    public void restartResetsProgressAndUsesTheGenericPoolAgain() {
        QuestionBank bank = makeBank(Set.of(4, 5));
        GameSession session = new GameSession(bank);
        assertTrue(session.submitAnswer("Continue"));
        assertTrue(session.getCurrentPrompt().startsWith("No vein was found. "));

        session.restart();

        assertTrue(bank.getFallbackQuestionIds().contains(session.getCurrentQuestion().getId()));
        assertEquals(session.getCurrentQuestion().getText(), session.getCurrentPrompt());
        assertEquals(0, session.getRoundsCompleted());
        assertEquals(0, session.getTotalScore());
        assertTrue(session.getAnswerHistory().isEmpty());
        assertFalse(session.isComplete());
        assertTrue(session.submitAnswer("Continue"));
        assertFalse(session.isExhausted());
    }

    @Test
    public void timeoutUsesOnlyUnseenGenericPrompts() {
        GameSession session = new GameSession(makeBank(Set.of(4, 5)));
        int openingId = session.getCurrentQuestion().getId();

        session.submitTimeout();

        assertEquals(openingId == 4 ? 5 : 4, session.getCurrentQuestion().getId());
        assertEquals(session.getCurrentQuestion().getText(), session.getCurrentPrompt());
        assertEquals("Skipped", session.getAnswerHistory().get(0).getAnswerText());

        session.submitTimeout();
        assertTrue(session.isExhausted());
    }

    @Test
    public void fallbackUsesOnlyDesignatedUnseenPrompts() {
        GameSession session = new GameSession(makeBank(Set.of(4, 5)));
        int openingId = session.getCurrentQuestion().getId();

        assertTrue(session.submitAnswer("Continue"));
        assertEquals(openingId == 4 ? 5 : 4, session.getCurrentQuestion().getId());
        assertTrue(session.getCurrentPrompt().startsWith("No vein was found. "));

        assertTrue(session.submitAnswer("Continue"));
        assertTrue(session.isExhausted());
        assertEquals(2, session.getRoundsCompleted());
    }

    private static QuestionBank makeBank() {
        return makeBank(Set.of(1, 2, 3, 4, 5, 6, 7, 8));
    }

    private static QuestionBank makeBank(Set<Integer> fallbackIds) {
        Map<Integer, QuestionNode> questions = new HashMap<>();
        questions.put(1, question(1,
                answer("Branch A", 10), answer("Branch B", 30)));
        questions.put(2, question(2, answer("Continue", 11)));
        questions.put(3, question(3, answer("Continue", 12)));
        questions.put(4, question(4, answer("Continue", 14), answer("Branch A", 10)));
        questions.put(5, question(5, answer("Continue", 15)));
        questions.put(6, question(6, answer("Continue", 16)));
        questions.put(7, question(7, answer("Continue", 17)));
        questions.put(8, question(8,
                answer("Finish", 18)));
        return new QuestionBank(questions, fallbackIds);
    }

    private static QuestionNode question(int id, AnswerNode... answers) {
        Map<String, AnswerNode> answerMap = new HashMap<>();
        for (AnswerNode answer : answers) {
            answerMap.put(answer.getAnswerText(), answer);
        }
        return new QuestionNode(id, id == 2 ? "What follows Branch A?" :
                id == 3 ? "What follows Branch B?" : "Question " + id, answerMap);
    }

    private static AnswerNode answer(String text, int score) {
        return new AnswerNode(text, score);
    }
}
