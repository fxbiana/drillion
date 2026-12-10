# Drillion

Drillion is a seven-round branching trivia game. A run finishes after seven correct answers. Correct answers earn predefined rarity points and provide the keyword for choosing the next unseen prompt. Wrong guesses can be retried while the original timer runs. A timeout logs a zero-point skip and draws an unseen generic question.

## Build and run

The project targets Java 17 and uses Maven. From the project root, run:

```sh
mvn test
```

Maven must be installed to use this command. A Maven Wrapper can be added once the course's preferred setup is confirmed.

To start the local web app, run:

```sh
mvn compile exec:java -Dexec.mainClass=DrillionWebApp
```

Then open <http://127.0.0.1:8080>. The server only listens on your own computer. Press Ctrl+C in the terminal to stop it.

The bank loads local prompts from `src/main/resources/questions.json` and the answer catalog from `src/main/resources/answers.json`. Each distinct answer text maps accepting question IDs to curated rarity scores. New runs and restarts open with a random prompt from the generic fallback pool. Java chooses subsequent questions from unseen prompts containing the accepted keyword as a whole word or phrase. If no unseen match exists, it chooses an unseen generic prompt from the `fallbackQuestionIds` list in `questions.json` and displays ?No vein was found.?

For a larger catalog, set `minimumMatchingPrompts` at the top level of `answers.json` to enforce a positive minimum of matching follow-up prompts per accepted answer. The generated catalog enforces at least one matching follow-up per accepted answer. Skips and fallback prompts never repeat a question. If a timeout or unmatched keyword requires a generic prompt after the pool is exhausted, the run ends with the score earned so far.

## Geography pilot

Before the dedicated fallback pool was added, the local bank contained 33 prompts, 234 distinct answer texts, and 565 question-specific scores. The pilot added 25 geography prompts and expands the opening question to all 193 UN member countries. It uses the [UN member-state list](https://www.un.org/about-us/member-states) and [UN M49 geographic groupings](https://unstats.un.org/unsd/methodology/m49/overview/). Regional prompts accept UN members in the named group, excluding any examples explicitly named in the prompt. Rarity scores are editorial estimates. The catalog uses one display name per country.

The original pilot found 38 keywords with a matching prompt and 58 of 565 question?answer pairings with a matching prompt other than the accepting question. A seeded simulation of 10,000 seven-correct runs with uniformly sampled accepted answers and no skips used the fallback for 56,670 of 60,000 transitions (94.5%). This measures the pilot content under the simulation assumptions. It does not estimate player answer frequencies.

## CSV authoring

Edit `data/questions.csv` (question ID, prompt, and whether it is a generic fallback) and `data/answers.csv` (question ID, accepted answer text, and points). Each answer row supplies its score for that question. The converter groups rows for the same answer text across question IDs. Run from the project root:

```sh
python data/import_question_bank.py --minimum-matching-prompts 1
mvn test
```

The importer is an offline authoring tool. The running app reads only JSON. The added follow-ups were written from Drillion's existing trivia and geography data. They exclude the keyword named in the prompt and inherit the score from the closest existing question where possible, using the opening question's country score when the regional data has no score for that answer. These scores are editorial estimates.

The expanded bank has 295 prompts, 258 distinct answer texts, and 3,113 scores. In a seeded simulation of 10,000 seven-correct runs with a random generic opener, uniformly sampled accepted answers, and no skips, the original bank used fallback on 60,000 of 60,000 transitions. The expanded bank used it on 9,165 of 60,000 transitions (15.3%). The minimum covers the whole bank at load time. A run can still use up every matching prompt for a keyword it encounters.

## AI assistance

AI assistance was used to review the project requirements and draft the initial development plan. AI assistance also implemented the answer catalog, keyword-based progression, skip handling, and related tests following the project author?s design decisions. AI assistance also drafted the geography pilot, assigned its editorial rarity scores, and measured keyword coverage. AI assistance also added the CSV converter and authored and checked follow-up prompts from Drillion?s existing data.
