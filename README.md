# Drillion

Drillion is a local trivia game with a mining theme. A dive lasts seven rounds. Correct answers earn predefined rarity points and can influence the next question. Timeouts advance the round without awarding points. The dive log shows your answers and the depth you gained.

## Run locally

Install JDK 17 or newer and Maven 3.9 or newer. From the project directory, run:

```sh
mvn test
mvn compile exec:java "-Dexec.mainClass=DrillionWebApp"
```

Open <http://127.0.0.1:8080>. Stop the server with Ctrl+C. Maven may download dependencies on the first build. The running game uses bundled data and assets.

## Project structure

- `src/main/java/` contains the Java server and game logic.
- `src/main/resources/` contains the question bank used by the game.
- `src/test/java/` contains JUnit tests for the game logic and HTTP interface.
- `public/` contains the HTML, CSS, JavaScript, and artwork.

## Edit the question bank

Edit `data/questions.csv` or `data/answers.csv`, then regenerate the bundled JSON and run the tests:

```sh
python data/import_question_bank.py
mvn test
```

Answer points are editorial estimates. See the [catalog sources](data/wikipedia_answer_sources.csv) and [rarity scoring notes](data/rarity_scoring.md).

## AI assistance

I used OpenAI Codex to help develop and revise the backend, frontend, question catalog, artwork, tests, and documentation. Codex also assisted with build checks.
