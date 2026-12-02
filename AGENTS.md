# Drillion — Development Instructions

## Project Overview

Drillion is a branching trivia web application inspired by Krillion, developed for the University of Washington CSE 331 final project.

Players answer seven trivia questions and attempt to provide the most obscure correct answers possible. Rarer answers earn more points, which represent drilling depth. Each correct answer determines the subsequent question.

Questions span multiple subjects and become progressively more challenging. Connections between questions are predefined rather than dynamically generated.

## Non-Negotiable Requirements

- Java backend.
- HTML, CSS, and vanilla JavaScript frontend.
- Seven rounds per game.
- Answer-dependent question progression.
- Predefined rarity scoring.
- Locally stored questions and answers.
- No runtime LLM or external API dependencies.
- No mineral collection system.
- No unnecessary frameworks or libraries.
- The grader must be able to compile and run the application independently.

## Backend Architecture

### QuestionBank

An immutable ADT representing interconnected trivia questions.

Internal representation:
- Map<Integer, QuestionNode> questions
- int startingQuestionId

Responsibilities:
- Retrieve questions.
- Validate answers.
- Retrieve rarity scores.
- Determine subsequent questions.

Multiple answers may reference the same subsequent question. This allows question reuse and prevents exponential growth.

### QuestionNode

An immutable supporting class representing an individual question.

Fields:
- Question ID.
- Question text.
- Map of normalized answer strings to AnswerNode objects.

### AnswerNode

An immutable supporting class representing an accepted answer.

Fields:
- Answer text.
- Rarity score between 1 and 100.
- Next question ID, or a terminal value.

### GameSession

A mutable ADT representing a player's game.

Responsibilities:
- Track the current question.
- Process submitted answers.
- Maintain the accumulated score.
- Track round progression.
- Maintain ordered answer history.
- Determine whether the game is complete.
- Restart the game.

The game must end after seven correct answers. Invalid answers must not change the game state.

## CSE 331 Code Quality

All public methods must have specifications using course conventions.

Every ADT must include:
- Client-facing documentation describing the abstract state.
- Implementor-facing abstraction function (AF).
- Representation invariant (RI).
- Representation exposure safety.
- checkRep() where appropriate.

Use defensive copying where necessary.

## Testing

Use JUnit and follow the course coverage requirements.

Test normal cases, invalid inputs, alternative branches, scoring, completion, restarting, representation exposure, and invalid question-bank connections.

All reachable paths must support seven rounds.

## Frontend

The frontend should have a minimalist mining aesthetic inspired by Krillion.

Include:
- Current question.
- Answer input and submission button.
- Current drilling depth.
- Seven-round progress indicator.
- Underground visualization with a movable drill.
- Previous answer history.
- Restart functionality.
- Final results.

Minerals may be decorative environmental elements, but there is no collection mechanic.

## AI Collaboration Rules

Before modifying files, explain the proposed changes.

Work on one component at a time.

Do not generate the entire application in one step.

Explain unfamiliar Java methods and concepts.

Run relevant tests after implementation changes and report actual results.

Do not claim that tests pass unless they have been executed successfully.

Keep the implementation understandable enough for me to explain every part of it to my TA.

Document AI assistance in the README.