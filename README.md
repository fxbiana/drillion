# Drillion

Drillion is a seven-round branching trivia game. Correct answers add predefined rarity points and determine the next question.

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

The question bank is stored in `src/main/resources/questions.json` and loaded locally by `QuestionBankLoader`. Each accepted answer has a fixed rarity score and a next-question ID. Scores are curated project data, not live player statistics.

## AI assistance

AI assistance was used to review the project requirements and draft the initial development plan. Implementation choices and code will be reviewed by the project author.
