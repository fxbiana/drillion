import { AnswerDock } from "./answer-dock.js";
import { CameraController } from "./camera-controller.js";
import { DrillSprite } from "./drill-sprite.js";
import { GameHUD } from "./game-hud.js";
import { MAX_DEPTH, MiningScene } from "./mining-scene.js";
import { ParticleSystem } from "./particle-system.js";
import { QuestionCard } from "./question-card.js";
import { RarityFeedback } from "./rarity-feedback.js";

const SURFACE_VIEW_DEPTH = -100;

const DIVE_RESULTS = [
  { depth: MAX_DEPTH, headline: "YOU REACHED THE CORE",
    encouragement: "That’s as deep as it goes." },
  { depth: 6000, headline: "AT THE CORE’S EDGE",
    encouragement: "You made it to the final stretch of the descent." },
  { depth: 4100, headline: "INTO THE LOWER CRUST",
    encouragement: "You pushed far enough to leave the upper mine behind." },
  { depth: 2500, headline: "THROUGH SOLID BEDROCK",
    encouragement: "You drilled through solid rock into the lower mine." },
  { depth: 1000, headline: "INTO THE DEEP CAVERNS",
    encouragement: "You found your way into the caverns beneath the mine." },
  { depth: 10, headline: "BELOW THE SURFACE",
    encouragement: "Every deep dive starts with breaking ground." },
  { depth: 0, headline: "BACK AT BASE CAMP",
    encouragement: "Your next dive is another chance to break ground." }
];

/** Composes gameplay rendering components within the fixed viewport. */
export class GameViewport {
  constructor(root) {
    this.root = root;
    this.scene = new MiningScene(root.querySelector("#mining-scene"), SURFACE_VIEW_DEPTH);
    this.camera = new CameraController((depth) => { this.scene.depth = depth; }, SURFACE_VIEW_DEPTH);
    this.question = new QuestionCard(
      root.querySelector("#question-card"),
      root.querySelector("#question-round"),
      root.querySelector("#question-text")
    );
    this.hud = new GameHUD(root.querySelector("#game-hud"));
    this.drill = new DrillSprite(root.querySelector("#drill-sprite"));
    this.particles = new ParticleSystem(root.querySelector("#particle-layer"));
    this.rarityFeedback = new RarityFeedback(
      root.querySelector("#answer-chip"),
      root.querySelector("#rarity-banner"),
      root.querySelector("#next-round"),
      root.querySelector("#next-round-button")
    );
    this.answerDock = new AnswerDock(
      root.querySelector("#answer-form"),
      root.querySelector("#answer-input"),
      root.querySelector("#submit-button"),
      root.querySelector("#answer-timer"),
      root.querySelector("#feedback")
    );
    this.intro = root.querySelector("#intro-panel");
    this.startDiveButton = root.querySelector("#start-dive-button");
    this.screenFeedback = root.querySelector("#screen-feedback");
    this.completePanel = root.querySelector("#complete-panel");
    this.historyPanel = root.querySelector("#answer-history");
    this.historyToggle = root.querySelector("#history-toggle");
    this.restartButton = root.querySelector("#restart-button");
    this.playAgainButton = root.querySelector("#play-again-button");
    this.historyToggleHandler = () => this.toggleHistory();
    this.historyToggle.addEventListener("click", this.historyToggleHandler);
    this.onHistoryKeyDown = (event) => {
      if (event.key === "Escape") {
        this.historyPanel.hidden = true;
        this.historyToggle.setAttribute("aria-expanded", "false");
        this.historyToggle.focus();
      }
    };
    this.historyPanel.addEventListener("keydown", this.onHistoryKeyDown);
    this.failureTimeout = null;
  }

  onAnswer(handler) { return this.answerDock.onSubmit(handler); }
  showAnswerSuggestion(original, answer) { this.answerDock.showSuggestion(original, answer); }
  onNextRound(handler) { return this.rarityFeedback.onNext(handler); }
  onStartDive(handler) {
    this.startDiveButton.addEventListener("click", handler);
    return () => this.startDiveButton.removeEventListener("click", handler);
  }

  onRestart(handler) {
    const onClick = () => handler();
    this.restartButton.addEventListener("click", onClick);
    this.playAgainButton.addEventListener("click", onClick);
    return () => {
      this.restartButton.removeEventListener("click", onClick);
      this.playAgainButton.removeEventListener("click", onClick);
    };
  }

  setPhase(phase) {
    this.root.dataset.phase = phase;
    this.answerDock.setActive(phase === "ANSWERING");
    this.intro.classList.toggle("is-hidden", phase !== "INTRO");
    if (phase === "INTRO") this.hud.hide();
    if (["PREVIEW", "ANSWERING", "FEEDBACK", "COMPLETE"].includes(phase)) this.hud.reveal();
    if (phase !== "COMPLETE") this.completePanel.hidden = true;
  }

  updateGameState(
    state,
    answerResult = {},
    depthMeters = state.drillingDepthMeters,
    { updateScore = true } = {}
  ) {
    this.startDiveButton.disabled = state.complete;
    this.hud.update(state, answerResult, { depthMeters, updateScore });
    this.renderHistory(state.answerHistory);
  }

  updateDescent(startDepth, endDepth, progress) {
    const depth = Math.round(startDepth + (endDepth - startDepth) * progress);
    this.hud.depth.update(depth);
    this.drill.setDescent(progress);
  }

  setQuestion(question, roundNumber) {
    this.question.setQuestion(question, roundNumber);
  }

  async animateQuestionIn() { await this.question.animateIn(); }
  async animateQuestionOut() { await this.question.animateOut(); }

  moveCameraTo(depth, duration, onProgress) {
    return this.camera.moveTo(depth, duration, onProgress);
  }

  beginDrilling(answerText, pointsEarned, intensity) {
    const highestRarity = this.rarityFeedback.prepare(answerText, pointsEarned);
    this.drill.start(highestRarity);
    this.particles.start(intensity, highestRarity);
  }

  animateScore(state, answerResult) {
    this.hud.score.update(state.totalScore, {
      animate: answerResult.correct === true,
      pointsEarned: answerResult.pointsEarned ?? 0
    });
  }

  async finishDrilling({ answerText, pointsEarned, metersDrilled, highestRarity }) {
    this.drill.stop();
    this.particles.stop();
    if (pointsEarned > 0) {
      this.particles.burst(highestRarity ? 24 : 7 + Math.round(pointsEarned / 10));
    }
    await this.rarityFeedback.revealBanner({
      answerText,
      pointsEarned,
      metersDrilled
    });
  }

  showNextButton(label) { this.rarityFeedback.showNext(label); }
  async exitRarityFeedback() { await this.rarityFeedback.exit(); }
  clearAnswerEffects() {
    this.rarityFeedback.clear();
    this.drill.reset();
  }

  setCountdown(seconds) { this.answerDock.setCountdown(seconds); }
  clearAnswer() { this.answerDock.clearInput(); }
  setAnswerMessage(message) { this.answerDock.showMessage(message); }
  clearAnswerMessage() { this.answerDock.clearMessage(); }

  showFailure(message = "") {
    this.setAnswerMessage(message);
    this.screenFeedback.textContent = message;
    this.root.classList.remove("is-shaking");
    void this.root.offsetWidth;
    this.root.classList.add("is-shaking");
    if (this.failureTimeout !== null) window.clearTimeout(this.failureTimeout);
    this.failureTimeout = window.setTimeout(() => {
      this.root.classList.remove("is-shaking");
      this.screenFeedback.textContent = "";
      this.failureTimeout = null;
    }, 520);
  }

  showError(message) {
    this.screenFeedback.textContent = message;
    this.answerDock.showMessage(message);
  }

  showComplete(state) {
    const depth = state.drillingDepthMeters;
    const result = DIVE_RESULTS.find(tier => depth >= tier.depth);
    this.question.hide();
    this.completePanel.querySelector(".complete-panel__eyebrow").textContent =
      state.exhausted ? "NO ELIGIBLE QUESTIONS REMAIN" : "DIVE COMPLETE";
    this.completePanel.querySelector("h1").textContent = result.headline;
    this.completePanel.querySelector("#complete-score").textContent =
      `${depth.toLocaleString("en-US")} METERS DEEP · ${state.totalScore.toLocaleString("en-US")} POINTS`;
    this.completePanel.querySelector("#complete-outcome").textContent =
      depth >= MAX_DEPTH ? "You reached the bottom." : "You didn’t reach the bottom.";
    this.completePanel.querySelector("#complete-encouragement").textContent = result.encouragement;
    this.completePanel.hidden = false;
  }

  resetForRestart() {
    this.startDiveButton.disabled = true;
    this.question.hide();
    this.clearAnswerEffects();
    if (this.failureTimeout !== null) window.clearTimeout(this.failureTimeout);
    this.failureTimeout = null;
    this.root.classList.remove("is-shaking");
    this.particles.stop();
    this.particles.clear();
    this.camera.setPosition(SURFACE_VIEW_DEPTH);
    this.historyPanel.hidden = true;
    this.historyToggle.setAttribute("aria-expanded", "false");
    this.completePanel.hidden = true;
    this.screenFeedback.textContent = "";
    this.clearAnswerMessage();
    this.clearAnswer();
  }

  renderHistory(answerHistory) {
    const list = this.historyPanel.querySelector("#history-list");
    list.replaceChildren();
    if (answerHistory.length === 0) {
      const empty = document.createElement("li");
      empty.textContent = "No completed rounds yet.";
      list.append(empty);
      return;
    }
    answerHistory.forEach((record, index) => {
      const item = document.createElement("li");
      item.append(`R${index + 1} · ${record.answerText} `);
      const points = document.createElement("span");
      points.className = "history-panel__points";
      points.textContent = `+${record.metersDrilled} m`;
      item.append(points);
      list.append(item);
    });
  }

  toggleHistory() {
    this.historyPanel.hidden = !this.historyPanel.hidden;
    this.historyToggle.setAttribute("aria-expanded", String(!this.historyPanel.hidden));
    if (!this.historyPanel.hidden) this.historyPanel.focus();
  }

  destroy() {
    if (this.failureTimeout !== null) window.clearTimeout(this.failureTimeout);
    this.historyToggle.removeEventListener("click", this.historyToggleHandler);
    this.historyPanel.removeEventListener("keydown", this.onHistoryKeyDown);
    this.answerDock.destroy();
    this.rarityFeedback.destroy();
    this.question.hide();
    this.hud.destroy();
    this.camera.destroy();
    this.scene.destroy();
    this.particles.destroy();
  }
}
