import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests validation at the bundled JSON catalog boundary. */
public class QuestionBankLoaderTest {
    private static final String QUESTIONS = "/catalog/questions.json";
    private static final String ANSWERS = "/catalog/answers.json";

    @Test
    public void loadsSavedFollowUpsAndQuestionGroups() throws IOException {
        QuestionBank bank = QuestionBankLoader.loadFromResources(QUESTIONS, ANSWERS);

        assertEquals(10, bank.getRarityScore(1, "Shared"));
        assertEquals(Set.of(2), bank.getQuestion(1).getAnswer("Shared").getFollowUpQuestionIds());
        assertEquals(Set.of("second"), bank.getQuestion(1).getSourceGroups());
        assertEquals("question:3", bank.getQuestion(3).getGroup());
        assertEquals(Set.of(1, 2, 3, 4, 5, 6, 7), bank.getFallbackQuestionIds());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    public void rejectsMissingResourceNames(String name) {
        assertThrows(IllegalArgumentException.class,
                () -> QuestionBankLoader.loadFromResources(name, ANSWERS));
    }

    @ParameterizedTest
    @CsvSource({
        "questions, duplicate-question, duplicate question ID",
        "questions, duplicate-fallback, duplicate fallback question ID",
        "questions, non-string-source, source group must be",
        "questions, blank-source, source group must be",
        "questions, object-source, source group must be",
        "questions, missing-questions, questions",
        "questions, non-array-questions, questions",
        "questions, non-object-question, question",
        "questions, missing-id, id",
        "questions, non-numeric-id, id",
        "questions, object-id, id",
        "questions, missing-text, text",
        "questions, non-string-text, text",
        "questions, object-text, text",
        "answers, duplicate-answer, duplicate catalog answer",
        "answers, no-scores, answer has no scores",
        "answers, missing-scores, rarityByQuestionId",
        "answers, unscored-link, follow-up without matching rarity score",
        "answers, unknown-question, invalid question ID",
        "answers, noncanonical-question, invalid question ID",
        "answers, duplicate-link, duplicate follow-up question ID"
    })
    public void rejectsMalformedCatalogData(String kind, String fixture, String diagnostic) {
        String path = "/catalog/" + fixture + ".json";
        String questions = kind.equals("questions") ? path : QUESTIONS;
        String answers = kind.equals("answers") ? path : ANSWERS;

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> QuestionBankLoader.loadFromResources(questions, answers));
        assertTrue(error.getMessage().contains(diagnostic), error::getMessage);
    }
}
