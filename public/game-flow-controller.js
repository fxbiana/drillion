import { readCssMilliseconds, prefersReducedMotion } from "./utils/motion.js";
import { isHighestRarity, maximumRarityScore } from "./utils/rarity.js";
import { visualPixelsPerMeter } from "./utils/visual-scale.js";

const TOTAL_ROUNDS = 7;

const VALID_TRANSITIONS = {
  INTRO: ["DESCENDING", "COMPLETE"],
  DESCENDING: ["PREVIEW"],
  PREVIEW: ["ANSWERING"],
  ANSWERING: ["SUBMITTING"],
  SUBMITTING: ["DRILLING", "FEEDBACK"],
  DRILLING: ["FEEDBACK"],
  FEEDBACK: ["ANSWERING", "DESCENDING", "COMPLETE"],
  COMPLETE: ["INTRO"]
};

/** Coordinates phases and rendering while leaving game rules in the backend. */
export class GameFlowController {
  constructor(api, viewport) {
    this.api = api;
    this.viewport = viewport;
    this.phase = null;
    this.gameState = null;
    this.generation = 0;
    this.requestPending = false;
    this.advancingRound = false;
    this.startRequested = false;
    this.countdownInterval = null;
    this.answerDeadline = null;
    this.delayTimers = new Map();
    this.removeStartListener = viewport.onStartDive(() => this.startDive());
    this.removeAnswerListener = viewport.onAnswer((answer) => this.submitAnswer(answer));
    this.removeNextListener = viewport.onNextRound(() => this.advanceRound());
    this.removeRestartListener = viewport.onRestart(() => this.restart());
  }

  async start() {
    const generation = ++this.generation;
    try {
      const state = await this.api.getState();
      if (!this.isCurrent(generation)) return;
      this.gameState = state;
      this.viewport.updateGameState(state);
      this.transition("INTRO");
      if (state.complete) {
        this.transition("COMPLETE");
        this.viewport.showComplete(state);
      }
    } catch (error) {
      if (this.isCurrent(generation)) this.viewport.showError(error.message);
    }
  }

  startDive() {
    if (this.phase !== "INTRO" || this.startRequested || !this.gameState || this.gameState.complete) return;
    this.startRequested = true;
    void this.beginDive(this.gameState, this.generation, true);
  }

  async beginDive(state, generation, firstEntry) {
    if (firstEntry) {
      await this.delay(readCssMilliseconds("--duration-intro", 550), generation);
      if (!this.isCurrent(generation)) return;
    }
    const pixelsPerMeter = visualPixelsPerMeter();
    const restoreY = state.totalScore * 10 * pixelsPerMeter
      + state.roundsCompleted * Math.round(window.innerHeight * .42);
    const targetY = firstEntry
      ? Math.max(190, restoreY + 190)
      : this.viewport.cameraY + this.viewport.roundTravelDistance();

    this.transition("DESCENDING");
    const moved = await this.viewport.moveCameraTo(
      targetY,
      firstEntry
        ? readCssMilliseconds("--duration-first-drop", 1800)
        : readCssMilliseconds("--duration-round-travel", 2200)
    );
    if (!moved || !this.isCurrent(generation)) return;
    this.viewport.setQuestion(
      state.currentQuestion,
      Math.min(state.roundNumber, TOTAL_ROUNDS),
      this.viewport.cameraY + this.viewport.questionAnchor
    );
    await this.viewport.animateQuestionIn();
    if (!this.isCurrent(generation)) return;
    this.transition("PREVIEW");
    await this.delay(readCssMilliseconds("--duration-preview", 3000), generation);
    if (!this.isCurrent(generation)) return;
    this.transition("ANSWERING");
    this.startCountdown(generation);
  }

  async submitAnswer(answer) {
    if (this.phase !== "ANSWERING" || this.requestPending) return;
    if (this.answerDeadline !== null && performance.now() >= this.answerDeadline) {
      await this.submitTimeout();
      return;
    }
    const generation = this.generation;
    this.requestPending = true;
    this.viewport.clearAnswerMessage();
    this.transition("SUBMITTING");

    try {
      const result = await this.api.submitAnswer(answer);
      if (!this.isCurrent(generation)) return;
      this.requestPending = false;
      if (result.correct) {
        this.stopCountdown();
        this.answerDeadline = null;
        await this.handleAcceptedAnswer(result, answer, generation);
      } else {
        await this.handleRejectedAnswer(generation);
      }
    } catch (error) {
      if (!this.isCurrent(generation)) return;
      this.requestPending = false;
      this.transition("FEEDBACK");
      this.viewport.showFailure(error.message);
      await this.delay(1400, generation);
      if (this.isCurrent(generation)) {
        this.viewport.clearAnswerMessage();
        this.transition("ANSWERING");
        this.startCountdown(generation, true);
      }
    } finally {
      if (this.isCurrent(generation)) this.requestPending = false;
    }
  }

  async handleAcceptedAnswer(result, answer, generation) {
    const previousState = this.gameState;
    this.gameState = result;
    this.viewport.updateGameState(result, result, previousState.drillingDepthMeters, { updateScore: false });
    this.viewport.clearAnswer();
    await this.viewport.animateQuestionOut();
    if (!this.isCurrent(generation)) return;

    this.transition("DRILLING");
    const pointsEarned = result.pointsEarned;
    const metersDrilled = result.drillingDepthMeters - previousState.drillingDepthMeters;
    const highestRarity = isHighestRarity(pointsEarned);
    const intensity = Math.min(1, Math.max(.16, pointsEarned / maximumRarityScore()));
    this.viewport.beginDrilling(answer, pointsEarned, intensity, result.metersPerPoint);
    this.viewport.animateScore(result, result);

    const startDepth = previousState.drillingDepthMeters;
    const targetDepth = result.drillingDepthMeters;
    const visualDistance = metersDrilled * visualPixelsPerMeter();
    const duration = prefersReducedMotion() ? 0 : Math.min(2400, 700 + pointsEarned * 15);
    const moved = await this.viewport.moveCameraTo(
      this.viewport.cameraY + visualDistance,
      duration,
      (progress) => this.viewport.updateDescent(startDepth, targetDepth, progress)
    );
    if (!moved || !this.isCurrent(generation)) return;
    this.viewport.updateDescent(startDepth, targetDepth, 1);
    await this.viewport.finishDrilling({ answerText: answer, pointsEarned, metersDrilled, highestRarity });
    if (!this.isCurrent(generation)) return;
    this.viewport.showNextButton(result.complete ? "VIEW RESULTS" : "NEXT ROUND");
    this.transition("FEEDBACK");
  }

  async handleRejectedAnswer(generation) {
    this.transition("FEEDBACK");
    this.viewport.clearAnswer();
    this.viewport.showFailure("NO VEIN · TRY AGAIN");
    await this.delay(3600, generation);
    if (!this.isCurrent(generation)) return;
    this.viewport.clearAnswerMessage();
    this.transition("ANSWERING");
    if (this.answerDeadline !== null && this.answerDeadline <= performance.now()) {
      void this.submitTimeout();
    } else {
      this.startCountdown(generation, true);
    }
  }

  async handleSkippedQuestion(result, generation) {
    this.gameState = result;
    this.viewport.updateGameState(result, result);
    this.viewport.clearAnswer();
    await this.viewport.animateQuestionOut();
    if (!this.isCurrent(generation)) return;
    await this.viewport.finishDrilling({
      answerText: "SKIPPED",
      pointsEarned: 0,
      metersDrilled: 0,
      highestRarity: false
    });
    if (!this.isCurrent(generation)) return;
    this.viewport.showNextButton(result.complete ? "VIEW RESULTS" : "NEXT ROUND");
    this.transition("FEEDBACK");
  }

  async submitTimeout() {
    if (this.phase !== "ANSWERING" || this.requestPending) return;
    const generation = this.generation;
    this.requestPending = true;
    this.answerDeadline = null;
    this.stopCountdown();
    this.viewport.clearAnswerMessage();
    this.transition("SUBMITTING");
    try {
      const result = await this.api.timeout();
      if (!this.isCurrent(generation)) return;
      await this.handleSkippedQuestion(result, generation);
    } catch (error) {
      if (!this.isCurrent(generation)) return;
      this.transition("FEEDBACK");
      this.viewport.showFailure(error.message);
      await this.delay(1400, generation);
      if (this.isCurrent(generation)) {
        this.viewport.clearAnswerMessage();
        this.transition("ANSWERING");
        this.startCountdown(generation);
      }
    } finally {
      if (this.isCurrent(generation)) this.requestPending = false;
    }
  }

  async advanceRound() {
    if (this.phase !== "FEEDBACK" || this.requestPending || this.advancingRound || !this.gameState) return;
    this.advancingRound = true;
    const generation = this.generation;
    if (this.gameState.complete) {
      this.advancingRound = false;
      this.transition("COMPLETE");
      this.viewport.showComplete(this.gameState);
      return;
    }

    await this.viewport.exitRarityFeedback();
    if (!this.isCurrent(generation)) return;
    this.viewport.clearAnswerEffects();
    this.viewport.clearAnswerMessage();
    const nextDive = this.beginDive(this.gameState, generation, false);
    this.advancingRound = false;
    await nextDive;
  }

  async restart() {
    const generation = ++this.generation;
    this.cancelTimers();
    this.requestPending = false;
    this.advancingRound = false;
    this.startRequested = false;
    this.viewport.camera.cancel();
    this.viewport.particles.stop();
    this.viewport.resetForRestart();
    this.gameState = null;
    this.transition("INTRO", true);
    try {
      const state = await this.api.restart();
      if (!this.isCurrent(generation)) return;
      this.gameState = state;
      this.viewport.updateGameState(state);
      this.transition("INTRO", true);
    } catch (error) {
      if (this.isCurrent(generation)) this.viewport.showError(error.message);
    }
  }

  startCountdown(generation, preserveDeadline = false) {
    this.stopCountdown();
    const answerDuration = readCssMilliseconds("--duration-answer", 25000);
    if (!preserveDeadline || this.answerDeadline === null) {
      this.answerDeadline = performance.now() + answerDuration;
    }
    const update = () => {
      if (!this.isCurrent(generation) || this.answerDeadline === null) {
        this.stopCountdown();
        return;
      }
      const remaining = Math.max(0, Math.ceil((this.answerDeadline - performance.now()) / 1000));
      this.viewport.setCountdown(remaining);
      if (remaining === 0 && this.phase === "ANSWERING") {
        this.stopCountdown();
        void this.submitTimeout();
      }
    };
    this.countdownInterval = window.setInterval(update, 200);
    update();
  }

  stopCountdown() {
    if (this.countdownInterval !== null) window.clearInterval(this.countdownInterval);
    this.countdownInterval = null;
  }

  delay(milliseconds, generation) {
    if (prefersReducedMotion() && milliseconds < 2500) return Promise.resolve(this.isCurrent(generation));
    return new Promise((resolve) => {
      const timer = window.setTimeout(() => {
        this.delayTimers.delete(timer);
        resolve(this.isCurrent(generation));
      }, milliseconds);
      this.delayTimers.set(timer, resolve);
    });
  }

  cancelTimers() {
    this.stopCountdown();
    this.answerDeadline = null;
    for (const [timer, resolve] of this.delayTimers) {
      window.clearTimeout(timer);
      resolve(false);
    }
    this.delayTimers.clear();
  }

  transition(nextPhase, force = false) {
    if (!force && this.phase !== null && !VALID_TRANSITIONS[this.phase]?.includes(nextPhase)) {
      throw new Error(`Invalid game phase transition: ${this.phase} Ã¢â€ â€™ ${nextPhase}`);
    }
    if (force && nextPhase === "INTRO" && this.phase !== "COMPLETE") {
      this.phase = "INTRO";
    } else {
      this.phase = nextPhase;
    }
    this.viewport.setPhase(nextPhase);
  }

  isCurrent(generation) { return generation === this.generation; }

  destroy() {
    this.generation += 1;
    this.cancelTimers();
    this.advancingRound = false;
    this.removeAnswerListener();
    this.removeNextListener();
    this.removeStartListener();
    this.removeRestartListener();
    this.viewport.destroy();
  }
}

