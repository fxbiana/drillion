import { AnswerDock } from "./answer-dock.js";
import { CameraController } from "./camera-controller.js";
import { DrillSprite } from "./drill-sprite.js";
import { GameHUD } from "./game-hud.js";
import { MiningWorld } from "./mining-world.js";
import { ParticleSystem } from "./particle-system.js";
import { QuestionCard } from "./question-card.js";
import { RarityFeedback } from "./rarity-feedback.js";

/** Composes gameplay rendering components within the fixed viewport. */
export class GameViewport {
  constructor(root) {
    this.root = root;
    this.worldElement = root.querySelector("#mining-world");
    this.world = new MiningWorld(this.worldElement, root.querySelector("#world-darkness"));
    this.camera = new CameraController(this.worldElement);
    this.question = new QuestionCard(
      root.querySelector("#question-card"),
      root.querySelector("#question-round"),
      root.querySelector("#question-text")
    );
    this.hud = new GameHUD(root.querySelector("#game-hud"));
    this.drill = new DrillSprite(root.querySelector("#drill-sprite"));
    this.particles = new ParticleSystem(root.querySelector("#particle-layer"));
    this.rarityFeedback = new RarityFeedback(
      root.querySelector("#threshold-markers"),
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

  get cameraY() { return this.camera.position; }
  get questionAnchor() { return this.world.questionAnchor(); }

  onAnswer(handler) { return this.answerDock.onSubmit(handler); }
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
    this.hud.update(state, answerResult, { depthMeters, updateScore });
    this.world.setDarkness(depthMeters);
    this.renderHistory(state.answerHistory);
  }

  updateDescent(startDepth, endDepth, progress) {
    const depth = Math.round(startDepth + (endDepth - startDepth) * progress);
    this.hud.depth.update(depth);
    this.world.setDarkness(depth);
    this.drill.setProgress(progress);
    this.rarityFeedback.markPassed(this.cameraY + Math.round(window.innerHeight * .52));
  }

  setQuestion(question, roundNumber, worldY) {
    this.question.setQuestion(question, roundNumber, worldY);
  }

  async animateQuestionIn() { await this.question.animateIn(); }
  async animateQuestionOut() { await this.question.animateOut(); }

  moveCameraTo(worldY, duration, onProgress) {
    return this.camera.moveTo(worldY, duration, onProgress);
  }

  beginDrilling(answerText, pointsEarned, intensity) {
    const viewportHeight = window.innerHeight;
    const chipWorldY = this.cameraY + Math.round(viewportHeight * .36);
    const drillWorldY = this.cameraY + Math.round(viewportHeight * .52);
    const effects = this.rarityFeedback.prepare(answerText, pointsEarned, chipWorldY, drillWorldY);
    this.drill.show(effects.highestRarity);
    this.drill.start();
    this.particles.start(intensity, effects.highestRarity);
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
    this.particles.burst(highestRarity ? 24 : 7 + Math.round(pointsEarned / 10));
    await this.rarityFeedback.revealBanner({
      answerText,
      pointsEarned,
      metersDrilled,
      worldY: this.cameraY + this.world.feedbackAnchor()
    });
  }

  showNextButton(label) { this.rarityFeedback.showNext(label); }
  async exitRarityFeedback() { await this.rarityFeedback.exit(); }
  clearAnswerEffects() { this.rarityFeedback.clear(); }

  setCountdown(seconds) { this.answerDock.setCountdown(seconds); }
  clearAnswer() { this.answerDock.clearInput(); }
  setAnswerMessage(message) { this.answerDock.showMessage(message); }
  clearAnswerMessage() { this.answerDock.clearMessage(); }

  showFailure(message) {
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
    this.question.hide();
    this.completePanel.hidden = false;
    this.completePanel.querySelector("#complete-score").textContent =
      `${state.totalScore.toLocaleString("en-US")} POINTS · ${state.drillingDepthMeters.toLocaleString("en-US")} METERS DEEP`;
  }

  resetForRestart() {
    this.question.hide();
    this.rarityFeedback.clear();
    this.drill.reset();
    this.particles.stop();
    this.particles.clear();
    this.world.setDarkness(0);
    this.camera.setPosition(0);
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
      points.textContent = `+${record.pointsEarned} m`;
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
    this.particles.destroy();
  }
}
