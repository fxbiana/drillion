# Drillion design plan

## Project structure

```text
src/main/java/       Java classes
src/main/resources/  Local question data
src/test/java/       JUnit tests
public/              HTML, CSS, and vanilla JavaScript frontend
```

The initial Maven build targets Java 17. The classes will use the default package to match the requested flat Java file layout unless the course specifies a package convention.

## Backend ADTs

### QuestionBank

**Abstract state:** An immutable set of questions, their accepted answers, and a starting question.

**Representation:** A map from question IDs to `QuestionNode` values and a starting question ID.

**AF:** The map describes the complete question graph; the starting ID selects the first question.

**RI:** The map and nodes are valid; the starting ID exists; answer targets refer to existing questions or the terminal marker; all reachable game paths permit seven correct answers.

**Public methods:** Retrieve the starting ID and a question; check answer acceptance; retrieve an answer's rarity and next question. Invalid IDs and answers will have documented error behavior.

### QuestionNode

**Abstract state:** One question prompt and its accepted answers.

**Representation:** An ID, prompt text, and a map from normalized answer text to `AnswerNode` values.

**AF:** The fields describe one prompt and the answer choices that can follow it.

**RI:** The ID is valid; the prompt is nonblank; the map is non-null; each key matches its answer's normalized text; normalized keys are unique.

**Public methods:** Get the ID and prompt; check answer acceptance; retrieve an answer node. The answer map will not be exposed mutably.

### AnswerNode

**Abstract state:** One accepted answer, its rarity score, and its next question.

**Representation:** Canonical answer text, a score, and a next question ID or terminal marker.

**AF:** These fields describe the answer's score and progression.

**RI:** The answer text is nonblank; score is 1 through 100; next ID is valid when connected to a bank.

**Public methods:** Get the answer text, rarity score, and next question ID.

### AnswerRecord

**Abstract state:** One successfully answered question in a session's history.

**Representation:** Question ID, answer text, and points earned.

**AF:** The fields record one correct turn.

**RI:** The question ID is valid; answer text is nonblank; points are in the allowed range. The class will be immutable.

**Public methods:** Get each recorded value.

### GameSession

**Abstract state:** A player's progress: current question, completed rounds, accumulated score, ordered history, and completion status.

**Representation:** A `QuestionBank`, current question ID, round count, total score, and ordered `AnswerRecord` list.

**AF:** The fields represent one run of the game and its successful answers.

**RI:** Round count is 0 through 7; score is nonnegative; history size equals rounds completed; the current question exists while the game is active; completed games do not accept further answers.

**Public methods:** Get the current question, completed rounds, score, history, and completion status; submit an answer; restart. Correct answers update history, score, and progression. Incorrect answers leave state unchanged. Submitting after completion throws `IllegalStateException`. Returned history is an unmodifiable defensive copy.

## Question and answer connections

Each `QuestionNode` maps normalized answer text to an `AnswerNode`. An answer stores the ID of the next question, and `QuestionBank` resolves that ID in its question map. Multiple answers can point to the same question. A terminal marker means the game has no next question after the seventh correct answer.

## Answer matching

The first version will trim leading and trailing whitespace and ignore letter case using `Locale.ROOT`. It will not guess intended answers or offer suggestions.

## Web app and data

`DrillionWebApp` will connect the backend to the static files under `public/`. The app should avoid web frameworks and use Java's built-in HTTP server if an HTTP server is needed.

Question content is stored locally in `src/main/resources/questions.json`. `QuestionBankLoader` uses Gson to turn that resource into the immutable question ADTs. The loader does not make network requests. Rarity scores are fixed editorial values stored with each accepted answer; they are not calculated from live player statistics.

The initial bank contains the seven supplied prompts and target answers, with the supplied scores. Each question also includes other accepted answers with curated scores so players can choose less obvious correct responses. The country answer `Japan` leads to the Japanese-car prompt; the other accepted country answers lead to a separate general automobile prompt. Both routes merge at astronomy and end after seven correct answers. Final-round answers use `AnswerNode.NO_NEXT_QUESTION`.

### Deferred transition explanations

After the program works end to end, we can add short explanations between related questions, such as “Subaru is the Japanese name for the Pleiades” and “Orion is a figure in Greek mythology.” These explanations are not part of the current question data or ADTs.

## Testing plan

`QuestionBankTest` will cover question lookup, accepted and rejected answers, scores, progression, invalid IDs/targets, and validation of seven-round routes.

It also checks that the default JSON resource loads, preserves the supplied answer chain and scores, and offers answers with different rarity values.

`GameSessionTest` will cover initial state, correct and incorrect submissions, branch choices, score totals, seven-round completion, submissions after completion, restart, and history exposure.

Constructor and getter invariants for `QuestionNode`, `AnswerNode`, and `AnswerRecord` will also be covered in these test classes unless separate test files are later preferred.

## Decisions to confirm

- Whether CSE 331 requires a particular Java package or build configuration.
- Whether a game submission should return a boolean or a result containing points earned. The current `GameSession` design uses a boolean; score and history are available through getters.
