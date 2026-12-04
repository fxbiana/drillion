const TOTAL_QUESTIONS = 7;

/** Renders completed, current, and upcoming question markers. */
export class ProgressIndicator {
  constructor(squaresElement, promptLabelElement) {
    if (!squaresElement || !promptLabelElement) {
      throw new Error("ProgressIndicator requires its list and prompt label.");
    }
    this.squaresElement = squaresElement;
    this.promptLabelElement = promptLabelElement;
    this.squares = Array.from({ length: TOTAL_QUESTIONS }, (_, index) => {
      const square = document.createElement("li");
      square.className = "progress-indicator__square is-upcoming";
      square.setAttribute("aria-label", `Round ${index + 1}`);
      this.squaresElement.append(square);
      return square;
    });
  }

  /** Uses completed-round count and prompt number from the backend snapshot. */
  update(gameState) {
    const completedQuestions = Math.min(gameState.roundsCompleted, TOTAL_QUESTIONS);
    this.squares.forEach((square, index) => {
      square.classList.remove("is-completed", "is-current", "is-upcoming");
      if (index < completedQuestions) {
        square.classList.add("is-completed");
        square.setAttribute("aria-label", `Round ${index + 1}, completed`);
        square.removeAttribute("aria-current");
      } else if (!gameState.complete && index === completedQuestions) {
        square.classList.add("is-current");
        square.setAttribute("aria-label", `Round ${index + 1}, current`);
        square.setAttribute("aria-current", "step");
      } else {
        square.classList.add("is-upcoming");
        square.setAttribute("aria-label", `Round ${index + 1}, upcoming`);
        square.removeAttribute("aria-current");
      }
    });

    const promptNumber = Math.min(gameState.roundNumber, TOTAL_QUESTIONS);
    this.promptLabelElement.textContent = `ROUND ${promptNumber} OF ${TOTAL_QUESTIONS}`;
  }

  /** Removes the pulsing state if this component is unmounted. */
  destroy() {
    this.squares.forEach((square) => square.classList.remove("is-current"));
  }
}
