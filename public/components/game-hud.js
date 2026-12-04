import { DepthCounter } from "./depth-counter.js";
import { ProgressIndicator } from "./progress-indicator.js";
import { ScoreCounter } from "./score-counter.js";

/**
 * Coordinates the reusable depth, prompt-progress, and score displays.
 * Values come from the Java API response; this component does not calculate
 * game rules or scores.
 */
export class GameHUD {
  constructor(root) {
    if (!root) throw new Error("GameHUD requires a root element.");
    this.root = root;
    this.depth = new DepthCounter(root.querySelector("#hud-depth-value"));
    this.progress = new ProgressIndicator(
      root.querySelector("#hud-progress-squares"),
      root.querySelector("#hud-prompt-label")
    );
    this.score = new ScoreCounter(root.querySelector("#hud-score-value"));
    this.revealFrameId = null;
  }

  /** Displays the current authoritative game snapshot. */
  update(gameState, answerResult = {}, {
    depthMeters = gameState.drillingDepthMeters,
    updateScore = true
  } = {}) {
    this.depth.update(depthMeters);
    this.progress.update(gameState);
    if (updateScore) {
      this.score.update(gameState.totalScore, {
        animate: answerResult.correct === true,
        pointsEarned: answerResult.pointsEarned ?? 0
      });
    }
  }

  /** Reveals the HUD after the first game state has loaded. */
  reveal() {
    this.root.setAttribute("aria-hidden", "false");
    if (this.revealFrameId !== null) return;
    this.revealFrameId = requestAnimationFrame(() => {
      this.root.classList.add("is-visible");
      this.revealFrameId = null;
    });
  }

  hide() {
    if (this.revealFrameId !== null) cancelAnimationFrame(this.revealFrameId);
    this.revealFrameId = null;
    this.root.classList.remove("is-visible");
    this.root.setAttribute("aria-hidden", "true");
  }

  /** Stops any active score animation when the HUD is removed. */
  destroy() {
    this.score.destroy();
    this.progress.destroy();
    if (this.revealFrameId !== null) cancelAnimationFrame(this.revealFrameId);
  }
}
