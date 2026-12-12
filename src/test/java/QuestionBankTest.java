import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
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
    public void answerNodeCopiesFollowUpIdsAndRejectsInvalidTargets() {
        Set<Integer> targets = new HashSet<>(Set.of(2, 3));
        AnswerNode answer = new AnswerNode("Example", 100, targets);
        targets.clear();

        assertEquals(Set.of(2, 3), answer.getFollowUpQuestionIds());
        assertThrows(UnsupportedOperationException.class,
                () -> answer.getFollowUpQuestionIds().clear());
        assertThrows(IllegalArgumentException.class,
                () -> new AnswerNode("Example", 10, null));
        assertThrows(IllegalArgumentException.class,
                () -> new AnswerNode("Example", 10, Set.of(0)));
        targets.add(null);
        assertThrows(IllegalArgumentException.class,
                () -> new AnswerNode("Example", 10, targets));
    }

    @Test
    public void suggestsOnlyUniqueMatchesAndLeavesExactAnswersAlone() {
        QuestionNode mountain = question(1, answer("Mount Rainier", 20),
                answer("Mount Baker", 30));

        assertEquals(Optional.empty(), mountain.suggestAnswer(null));
        assertEquals(Optional.empty(), mountain.suggestAnswer("mount"));
        assertEquals(Optional.empty(), mountain.suggestAnswer("  MOUNT RAINIER "));
        assertEquals(Optional.empty(), mountain.suggestAnswer("ount"));
        assertEquals(Optional.of("Mount Rainier"), mountain.suggestAnswer("rain"));
        assertEquals(Optional.of("Mount Baker"), mountain.suggestAnswer("mount bakre"));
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
    public void questionNodeRejectsNullFieldsAndInvalidSourceGroups() {
        Map<String, AnswerNode> answers = Map.of("Yes", answer("Yes", 1));
        assertThrows(IllegalArgumentException.class, () -> new QuestionNode(1, null, answers));
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionNode(1, "Prompt", null, answers));
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionNode(1, "Prompt", " ", answers));
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionNode(1, "Prompt", "group", answers, null));
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionNode(1, "Prompt", "group", answers, Set.of(" ")));
        Set<String> sourceGroups = new HashSet<>();
        sourceGroups.add(null);
        assertThrows(IllegalArgumentException.class,
                () -> new QuestionNode(1, "Prompt", "group", answers, sourceGroups));
    }

    @Test
    public void questionNodeRejectsNullAndBlankAnswerEntries() {
        Map<String, AnswerNode> answers = new HashMap<>();
        answers.put(null, answer("Yes", 1));
        assertThrows(IllegalArgumentException.class, () -> new QuestionNode(1, "Prompt", answers));
        answers.clear();
        answers.put(" ", answer("Yes", 1));
        assertThrows(IllegalArgumentException.class, () -> new QuestionNode(1, "Prompt", answers));
        answers.clear();
        answers.put("Yes", null);
        assertThrows(IllegalArgumentException.class, () -> new QuestionNode(1, "Prompt", answers));
    }

    @Test
    public void questionBankRejectsNullAndInvalidMapEntries() {
        assertThrows(IllegalArgumentException.class, () -> new QuestionBank(null));
        Map<Integer, QuestionNode> questions = sevenRoundQuestions();
        QuestionNode validQuestion = questions.get(1);
        questions.put(null, validQuestion);
        assertThrows(IllegalArgumentException.class, () -> new QuestionBank(questions));
        questions.remove(null);
        questions.put(0, validQuestion);
        assertThrows(IllegalArgumentException.class, () -> new QuestionBank(questions));
        questions.remove(0);
        questions.put(1, null);
        assertThrows(IllegalArgumentException.class, () -> new QuestionBank(questions));
    }

    @Test
    public void questionBankRejectsMissingFallbacksAndUnknownSourceGroups() {
        Map<Integer, QuestionNode> questions = sevenRoundQuestions();
        assertThrows(IllegalArgumentException.class, () -> new QuestionBank(questions, null));
        assertThrows(IllegalArgumentException.class, () -> new QuestionBank(questions, Set.of()));
        questions.put(1, new QuestionNode(1, "Prompt", "first",
                Map.of("Yes", answer("Yes", 1)), Set.of("missing")));
        assertThrows(IllegalArgumentException.class, () -> new QuestionBank(questions));
    }

    @Test
    public void questionBankLooksUpScoresAndWordMatches() {
        QuestionBank bank = makeBank();

        assertEquals("Choose a route", bank.getQuestion(1).getText());
        assertTrue(bank.isAcceptedAnswer(1, " BRANCH A "));
        assertFalse(bank.isAcceptedAnswer(1, "unknown"));
        assertFalse(bank.isAcceptedAnswer(99, "branch a"));
        assertEquals(Set.of(), bank.getMatchingQuestionIds(null));
        assertEquals(Set.of(), bank.getFollowUpQuestionIds(1, "unknown"));
        assertEquals(10, bank.getRarityScore(1, "Branch A"));
        assertEquals(Set.of(1, 2), bank.getMatchingQuestionIds("branch a"));
        assertThrows(UnsupportedOperationException.class,
                () -> bank.getMatchingQuestionIds("branch a").clear());
        assertEquals(11, bank.getRarityScore(2, "Continue"));
        assertEquals(12, bank.getRarityScore(3, "Continue"));
    }

    @Test
    public void questionBankMatchesEitherWordAndCountsSharedPromptsOnce() {
        Map<Integer, QuestionNode> questions = sevenRoundQuestions();
        questions.put(1, new QuestionNode(1, "Name an aquatic sport.",
                Map.of("Water Polo", answer("Water Polo", 20))));
        for (int id = 2; id <= 5; id++) {
            String prompt = switch (id) {
                case 2 -> "Name a player who competed in water polo.";
                case 3 -> "Name a body of water in Europe.";
                case 4 -> "Name a piece of equipment used in horseback polo.";
                default -> "Name a waterproof item with a polonaise pattern.";
            };
            String accepted = switch (id) {
                case 2 -> "Water Polo athlete";
                case 3 -> "Water buffalo";
                case 4 -> "Polo saddle";
                default -> "Waterproof polonaise";
            };
            questions.put(id, new QuestionNode(id, prompt,
                    Map.of(accepted, answer(accepted, 10))));
        }

        QuestionBank bank = new QuestionBank(questions);
        assertEquals(Set.of(1, 2, 3, 4), bank.getMatchingQuestionIds(" WATER POLO "));
        assertFalse(bank.isAcceptedAnswer(1, "water"));
    }

    @Test
    public void branchKeywordsKeepInternalApostrophes() {
        assertEquals(Set.of("women's", "art", "movement"),
                QuestionBank.branchKeywords("Women's Art Movement"));
        assertEquals(Set.of("women's", "art", "movement"),
                QuestionBank.branchKeywords("Women\u2019s Art Movement"));
        assertEquals(Set.of("women"), QuestionBank.branchKeywords("'Women'"));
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
        assertEquals(15, bank.getRarityScore(101, "Subaru"));
        assertEquals(60, bank.getRarityScore(11, "Scott Joplin"));
        assertTrue(bank.getMatchingQuestionIds(" SCIENCE FICTION ").contains(21));
        assertTrue(bank.isAcceptedAnswer(101, "Toyota"));
        assertFalse(bank.isAcceptedAnswer(101, "Japan"));
    }

    @Test
    public void bundledCatalogAcceptsCommonAnswersAcrossSubjects() throws IOException {
        QuestionBank bank = QuestionBankLoader.loadDefault();
        assertTrue(bank.isAcceptedAnswer(18, "  RAP "));
        assertEquals(bank.getRarityScore(18, "Hip hop"), bank.getRarityScore(18, "Hip-hop"));
        assertEquals(bank.getRarityScore(18, "R&B"), bank.getRarityScore(18, "Rhythm and blues"));
        assertTrue(bank.isAcceptedAnswer(9, "Toy Story"));
        assertTrue(bank.isAcceptedAnswer(43, "Pickleball"));
        assertTrue(bank.isAcceptedAnswer(47, "Basketball"));
        assertTrue(bank.isAcceptedAnswer(52, "Dolphin"));
        assertTrue(bank.isAcceptedAnswer(90, "Red Sea"));
        assertFalse(bank.isAcceptedAnswer(1, "By subject"));
    }

    @Test
    public void bundledQuestionsAreStandaloneAndExcludeUnMemberPrompts() throws IOException {
        QuestionBank bank = QuestionBankLoader.loadDefault();
        assertEquals(120, bank.getQuestionIds().size());
        assertEquals(bank.getQuestionIds(), bank.getFallbackQuestionIds());
        Map<String, Integer> categories = new HashMap<>();
        for (int id = 1; id <= 120; id++) {
            assertTrue(bank.getQuestionIds().contains(id));
        }
        for (int id : bank.getQuestionIds()) {
            QuestionNode question = bank.getQuestion(id);
            categories.merge(question.getGroup(), 1, Integer::sum);
            for (String answer : question.getAcceptedAnswers()) {
                assertTrue(bank.getQuestionIds().containsAll(
                        question.getAnswer(answer).getFollowUpQuestionIds()));
            }
        }
        assertEquals(Set.of("film-tv", "music", "books-theater", "food-cooking", "sports-games",
                "animals-nature", "space", "history-mythology", "geography", "art-design",
                "technology-transport", "language"), categories.keySet());
        for (int count : categories.values()) {
            assertEquals(10, count);
        }
        for (int id : bank.getQuestionIds()) {
            QuestionNode question = bank.getQuestion(id);
            assertTrue(question.getText().startsWith("Name "));
            assertFalse(question.getText().contains("ignoring accents"));
            assertFalse(question.getText().contains("whose name contains"));
            assertFalse(question.getText().startsWith("Name a UN member country"));
            assertFalse(question.getText().startsWith("Name a United Nations member country"));
            assertFalse(question.getGroup().startsWith("number-"));
            assertFalse(question.getGroup().startsWith("calendar-"));
        }
    }

    @Test
    public void answerLinksRejectUnknownAndSelfTargets() {
        Map<Integer, QuestionNode> questions = sevenRoundQuestions();
        for (int invalidTarget : new int[]{1, 99}) {
            questions.put(1, new QuestionNode(1, "Name an answer.",
                    Map.of("Example", new AnswerNode("Example", 10, Set.of(invalidTarget)))));
            assertThrows(IllegalArgumentException.class, () -> new QuestionBank(questions));
        }
    }

    @Test
    public void defaultQuestionDataIncludesDifferentRarityChoices() throws IOException {
        QuestionBank bank = QuestionBankLoader.loadDefault();

        assertEquals(10, bank.getRarityScore(101, "Toyota"));
        assertEquals(85, bank.getRarityScore(61, "Reticulum"));
    }

    @Test
    public void languageNamesAndAliasesHaveTheSameScore() throws IOException {
        QuestionBank bank = QuestionBankLoader.loadDefault();

        QuestionNode languages = bank.getQuestion(111);
        AnswerNode spanish = languages.getAnswer("Spanish");
        AnswerNode alternate = languages.getAnswer("Espa\u00f1ol");
        assertEquals(spanish.getRarityScore(), alternate.getRarityScore());
        assertEquals(spanish.getFollowUpQuestionIds(), alternate.getFollowUpQuestionIds());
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
        questions.put(2, question(2, answer("Continue", 11), answer("Branch Line", 16)));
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
            case 3 -> "What follows Branching AB?";
            default -> "Question " + id;
        };
        return new QuestionNode(id, prompt, answerMap);
    }

    private static AnswerNode answer(String text, int score) {
        return new AnswerNode(text, score);
    }
}
