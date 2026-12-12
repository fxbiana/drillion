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
                () -> new AnswerRecord(1, null, 10));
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
        assertEquals(1, session.getRoundsCompleted());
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
    public void sevenTimeoutsCompleteTheRunWithoutRepeats() {
        GameSession session = new GameSession(makeBank());
        for (int i = 0; i < QuestionBank.GAME_LENGTH; i++) {
            assertFalse(session.isComplete());
            session.submitTimeout();
        }
        assertFalse(session.isExhausted());
        assertTrue(session.isComplete());
        assertEquals(0, session.getTotalScore());
        assertEquals(QuestionBank.GAME_LENGTH, session.getRoundsCompleted());
        assertEquals(QuestionBank.GAME_LENGTH, session.getAnswerHistory().stream().map(AnswerRecord::getQuestionId)
                .distinct().count());
        assertThrows(IllegalStateException.class, session::submitTimeout);
    }

    @Test
    public void correctAnswersFollowOneBranchAndAccumulateScoreAndHistory() {
        GameSession session = new GameSession(makeBank(Set.of(1)));

        assertTrue(session.submitAnswer(" BRANCH A "));
        assertEquals(2, session.getCurrentQuestion().getId());
        assertEquals(1, session.getRoundsCompleted());
        assertEquals(10, session.getTotalScore());
        assertEquals(1, session.getAnswerHistory().size());
        assertEquals("Branch A", session.getAnswerHistory().get(0).getAnswerText());

        assertTrue(session.submitAnswer("proceed"));
        assertTrue(session.isExhausted());
        assertEquals(21, session.getTotalScore());
    }

    @Test
    public void sessionCompletesAfterOneTimeoutAndSixCorrectAnswersAndRejectsMore() {
        GameSession session = new GameSession(makeBank());
        session.submitTimeout();
        for (int i = 1; i < QuestionBank.GAME_LENGTH; i++) {
            String answer = session.getCurrentQuestion().getAcceptedAnswers().stream()
                    .filter(guess -> !session.usesBlockedWord(guess)).findFirst().orElseThrow();
            assertTrue(session.submitAnswer(answer));
        }
        assertFalse(session.isExhausted());
        assertEquals(QuestionBank.GAME_LENGTH, session.getAnswerHistory().size());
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
        assertEquals("No vein found. " + session.getCurrentQuestion().getText(), session.getCurrentPrompt());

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
    public void restartClearsBranchRestrictionsAndAllowsTheSameRouteAgain() {
        GameSession session = new GameSession(makeBank(Set.of(1)));
        assertTrue(session.submitAnswer("Branch A"));
        assertEquals(2, session.getCurrentQuestion().getId());
        assertTrue(session.usesBlockedWord("Branch Line"));
        assertFalse(session.usesBlockedWord(null));
        assertFalse(session.submitAnswer(null));
        assertFalse(session.submitAnswer(" "));
        assertEquals(1, session.getRoundsCompleted());

        session.restart();

        assertEquals(1, session.getCurrentQuestion().getId());
        assertFalse(session.usesBlockedWord("Branch Line"));
        assertEquals(0, session.getRoundsCompleted());
        assertEquals(0, session.getTotalScore());
        assertTrue(session.getAnswerHistory().isEmpty());
        assertTrue(session.submitAnswer("Branch A"));
        assertEquals(2, session.getCurrentQuestion().getId());
        assertEquals(10, session.getTotalScore());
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
        assertEquals("No vein found. " + session.getCurrentQuestion().getText(), session.getCurrentPrompt());

        assertTrue(session.submitAnswer("Continue"));
        assertTrue(session.isExhausted());
        assertEquals(session.getCurrentQuestion().getText(), session.getCurrentPrompt());
        assertEquals(2, session.getRoundsCompleted());
    }

    @Test
    public void blackSeaRoutesByAnswerWordsAndBlocksBothWords() {
        QuestionBank fixture = makeBank();
        Map<Integer, QuestionNode> questions = new HashMap<>();
        for (int id : fixture.getQuestionIds()) {
            questions.put(id, fixture.getQuestion(id));
        }
        questions.put(1, new QuestionNode(1, "Name a sea.", "geography",
                Map.of("Black Sea", answer("Black Sea", 20))));
        questions.put(2, new QuestionNode(2, "Name a bird.", "animals-nature",
                Map.of("African black duck", answer("African black duck", 30),
                        "Banda Sea monarch", answer("Banda Sea monarch", 40),
                        "Blackbird", answer("Blackbird", 50))));
        questions.put(3, new QuestionNode(3, "Name a single-answer prompt.", "test",
                Map.of("Sea star", answer("Sea star", 30))));
        GameSession session = new GameSession(new QuestionBank(questions, Set.of(1)));
        assertTrue(session.submitAnswer(" Black Sea "));
        assertEquals(2, session.getCurrentQuestion().getId());
        assertTrue(session.getCurrentPrompt().contains("black, sea"));
        assertFalse(session.submitAnswer("African BLACK duck"));
        assertFalse(session.submitAnswer("Banda Sea monarch"));
        assertEquals(1, session.getRoundsCompleted());
        assertEquals(20, session.getTotalScore());
        assertTrue(session.submitAnswer("Blackbird"));
    }

    @Test
    public void accentedAndUnaccentedBeyonceRecordTheSameCanonicalAnswer()
            throws java.io.IOException {
        GameSession session = new GameSession(defaultBankWithFallback(Set.of(11)));
        for (String guess : List.of("Beyonce", "Beyonc\u00e9")) {
            assertTrue(session.submitAnswer(guess));
            assertEquals(10, session.getTotalScore());
            assertEquals("Beyonc\u00e9", session.getAnswerHistory().get(0).getAnswerText());
            session.restart();
        }
    }

    @Test
    public void freshGenericGroupBeatsSameGroupWordMatch() {
        GameSession session = new GameSession(sameGroupMatchBank(Set.of(1, 4)));
        int opener = session.getCurrentQuestion().getId();
        assertTrue(session.submitAnswer(opener == 1 ? "Branch A" : "Continue"));
        assertEquals(opener == 1 ? 4 : 1, session.getCurrentQuestion().getId());
        assertEquals("No vein found. " + session.getCurrentQuestion().getText(), session.getCurrentPrompt());
    }

    @Test
    public void sameCategoryWordMatchIsNeverUsedEvenWhenFallbackIsExhausted() {
        GameSession session = new GameSession(sameGroupMatchBank(Set.of(1)));
        assertTrue(session.submitAnswer("Branch A"));
        assertTrue(session.isExhausted());
        assertEquals(1, session.getCurrentQuestion().getId());
    }

    private static QuestionBank sameGroupMatchBank(Set<Integer> fallbackIds) {
        QuestionBank fixture = makeBank();
        Map<Integer, QuestionNode> questions = new HashMap<>();
        for (int id : fixture.getQuestionIds()) {
            questions.put(id, fixture.getQuestion(id));
        }
        QuestionNode second = questions.get(2);
        questions.put(2, new QuestionNode(2, second.getText(), questions.get(1).getGroup(),
                Map.of("Proceed", second.getAnswer("Proceed"), "Branch Line", second.getAnswer("Branch Line"))));
        return new QuestionBank(questions, fallbackIds);
    }

    @Test
    public void answersWithoutCrossCategoryMatchesUseFallback() {
        GameSession session = new GameSession(makeBank(Set.of(1, 8)));
        int opener = session.getCurrentQuestion().getId();
        assertTrue(session.submitAnswer(opener == 1 ? "Route B" : "Finish"));
        assertEquals(opener == 1 ? 8 : 1, session.getCurrentQuestion().getId());
        assertEquals("No vein found. " + session.getCurrentQuestion().getText(), session.getCurrentPrompt());
    }

    @Test
    public void defaultCatalogSupportsSevenDistinctQuestionsAcrossSampledRuns()
            throws java.io.IOException {
        QuestionBank bank = QuestionBankLoader.loadDefault();
        java.util.Random random = new java.util.Random(331);
        for (int run = 0; run < 1000; run++) {
            GameSession session = new GameSession(bank);
            Set<Integer> seenQuestions = new java.util.HashSet<>();
            String previousGroup = null;
            for (int round = 0; round < QuestionBank.GAME_LENGTH; round++) {
                QuestionNode question = session.getCurrentQuestion();
                assertTrue(seenQuestions.add(question.getId()));
                assertFalse(question.getGroup().equals(previousGroup));
                previousGroup = question.getGroup();
                List<String> answers = question.getAcceptedAnswers().stream()
                        .filter(guess -> !session.usesBlockedWord(guess)).toList();
                assertTrue(session.submitAnswer(answers.get(random.nextInt(answers.size()))));
            }
            assertTrue(session.isComplete());
            assertFalse(session.isExhausted());
        }
    }

    private static QuestionBank defaultBankWithFallback(Set<Integer> fallbackIds)
            throws java.io.IOException {
        QuestionBank catalog = QuestionBankLoader.loadDefault();
        Map<Integer, QuestionNode> questions = new HashMap<>();
        for (int id : catalog.getQuestionIds()) {
            questions.put(id, catalog.getQuestion(id));
        }
        return new QuestionBank(questions, fallbackIds);
    }

    private static QuestionBank makeBank() {
        return makeBank(Set.of(1, 2, 3, 4, 5, 6, 7, 8));
    }

    private static QuestionBank makeBank(Set<Integer> fallbackIds) {
        Map<Integer, QuestionNode> questions = new HashMap<>();
        questions.put(1, question(1,
                answer("Branch A", 10), answer("Route B", 30)));
        questions.put(2, question(2, answer("Proceed", 11), answer("Branch Line", 16)));
        questions.put(3, question(3, answer("Continue", 12)));
        questions.put(4, question(4, answer("Continue", 14)));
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
                id == 3 ? "What follows Route B?" : "Question " + id, answerMap);
    }

    private static AnswerNode answer(String text, int score) {
        return new AnswerNode(text, score);
    }
}
