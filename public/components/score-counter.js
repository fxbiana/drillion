import { isHighestRarity } from "../utils/rarity.js";
import { readCssMilliseconds } from "../utils/motion.js";

/** Animates the authoritative cumulative score returned by the Java API. */
export class ScoreCounter {
  constructor(valueElement) {
    if (!valueElement) throw new Error("ScoreCounter requires a value element.");
    this.valueElement = valueElement;
    this.numberFormatter = new Intl.NumberFormat("en-US");
    this.displayedScore = 0;
    this.animationFrameId = null;
    this.impactTimeoutId = null;
  }

  update(totalScore, { animate = false, pointsEarned = 0 } = {}) {
    this.cancelAnimations();
    if (!animate || totalScore <= this.displayedScore || prefersReducedMotion()) {
      this.displayedScore = totalScore;
      this.renderValue(totalScore);
      return;
    }

    const startScore = this.displayedScore;
    const duration = readCssMilliseconds(
      isHighestRarity(pointsEarned) ? "--duration-score-rare" : "--duration-score-count",
      isHighestRarity(pointsEarned) ? 1100 : 700
    );
    const startedAt = performance.now();
    const animateFrame = (currentTime) => {
      const progress = Math.min((currentTime - startedAt) / duration, 1);
      const easedProgress = 1 - Math.pow(1 - progress, 4);
      this.displayedScore = Math.round(startScore + (totalScore - startScore) * easedProgress);
      this.renderValue(this.displayedScore);
      if (progress < 1) {
        this.animationFrameId = requestAnimationFrame(animateFrame);
      } else {
        this.animationFrameId = null;
        this.displayedScore = totalScore;
        this.renderValue(totalScore);
        if (pointsEarned >= HIGHEST_RARITY_SCORE) this.playImpact();
      }
    };
    this.animationFrameId = requestAnimationFrame(animateFrame);
  }

  destroy() { this.cancelAnimations(); }

  renderValue(score) {
    this.valueElement.textContent = this.numberFormatter.format(score);
  }

  playImpact() {
    this.valueElement.classList.remove("is-impact");
    void this.valueElement.offsetWidth;
    this.valueElement.classList.add("is-impact");
    this.impactTimeoutId = window.setTimeout(() => {
      this.valueElement.classList.remove("is-impact");
      this.impactTimeoutId = null;
    }, readCssMilliseconds("--duration-score-impact", 500));
  }

  cancelAnimations() {
    if (this.animationFrameId !== null) cancelAnimationFrame(this.animationFrameId);
    if (this.impactTimeoutId !== null) window.clearTimeout(this.impactTimeoutId);
    this.animationFrameId = null;
    this.impactTimeoutId = null;
    this.valueElement.classList.remove("is-impact");
  }
}

function prefersReducedMotion() {
  return window.matchMedia("(prefers-reduced-motion: reduce)").matches;
}
