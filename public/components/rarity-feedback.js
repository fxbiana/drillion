import { playMotion, prefersReducedMotion, readCssMilliseconds } from "../utils/motion.js";
import { isHighestRarity, rarityForScore, rarityThresholds } from "../utils/rarity.js";
import { visualPixelsPerMeter } from "../utils/visual-scale.js";

/** Renders the answer chip, rarity thresholds, landing banner, and next action. */
export class RarityFeedback {
  constructor(markerLayer, chip, banner, nextWrap, nextButton) {
    this.markerLayer = markerLayer;
    this.chip = chip;
    this.banner = banner;
    this.nextWrap = nextWrap;
    this.nextButton = nextButton;
    this.markers = [];
    this.nextHandler = null;
    this.onNextClick = () => this.nextHandler?.();
    this.nextButton.addEventListener("click", this.onNextClick);
  }

  onNext(handler) {
    this.nextHandler = handler;
    return () => { this.nextHandler = null; };
  }

  prepare(answerText, pointsEarned, chipWorldY, drillWorldY, metersPerPoint) {
    const tier = rarityForScore(pointsEarned);
    this.chip.textContent = `“${answerText.trim().toUpperCase()}”`;
    this.chip.style.top = `${chipWorldY}px`;
    this.chip.style.setProperty("--rarity-color", `var(${tier.colorToken})`);
    this.chip.classList.toggle("is-gold", isHighestRarity(pointsEarned));
    this.chip.hidden = false;

    this.markerLayer.replaceChildren();
    this.markers = rarityThresholds().map((threshold) => {
      const marker = document.createElement("div");
      const label = document.createElement("span");
      marker.className = "mining-world__threshold is-visible";
      const thresholdMeters = threshold.minimumScore * metersPerPoint;
      const markerY = drillWorldY + thresholdMeters * visualPixelsPerMeter();
      marker.style.top = `${markerY}px`;
      marker.dataset.worldY = String(markerY);
      label.className = "mining-world__threshold-label";
      label.textContent = `${threshold.name} · ${thresholdMeters.toLocaleString("en-US")} m`;
      marker.append(label);
      this.markerLayer.append(marker);
      return marker;
    });
    this.banner.hidden = true;
    this.nextWrap.hidden = true;
    return { tier, highestRarity: isHighestRarity(pointsEarned) };
  }

  markPassed(drillWorldY) {
    this.markers.forEach((marker) => {
      if (drillWorldY >= Number(marker.dataset.worldY)) marker.classList.add("is-passed");
    });
  }

  async revealBanner({ answerText, pointsEarned, metersDrilled, worldY }) {
    const tier = rarityForScore(pointsEarned);
    this.banner.style.top = `${worldY}px`;
    this.banner.style.setProperty("--rarity-color", `var(${tier.colorToken})`);
    this.banner.querySelector("#rarity-tier").textContent = tier.name;
    this.banner.querySelector("#rarity-answer").textContent = answerText.trim().toUpperCase();
    const stats = this.banner.querySelector("#rarity-stats");
    const points = document.createElement("strong");
    points.textContent = `+${pointsEarned} POINTS`;
    stats.replaceChildren(points, document.createTextNode(` · ${metersDrilled.toLocaleString("en-US")} METERS DRILLED`));
    this.banner.querySelector("#rarity-description").textContent = tier.description;
    this.banner.hidden = false;
    await playMotion(this.banner, [
      { opacity: 0, transform: "scale(.5)" },
      { opacity: 1, transform: "scale(1)" }
    ], { duration: readCssMilliseconds("--duration-feedback-enter", 800), easing: "cubic-bezier(.2, 1.7, .4, 1)" });
  }

  showNext(label) {
    this.nextButton.textContent = label;
    this.nextWrap.hidden = false;
    this.nextWrap.classList.remove("is-entering");
    if (!prefersReducedMotion()) {
      void this.nextWrap.offsetWidth;
      this.nextWrap.classList.add("is-entering");
    }
  }

  async exit() {
    if (!this.banner.hidden && !prefersReducedMotion()) {
      await playMotion(this.banner, [
        { opacity: 1, transform: "scale(1)" },
        { opacity: 0, transform: "scale(.94)" }
      ], { duration: readCssMilliseconds("--duration-feedback-exit", 600), easing: "ease-in" });
    }
    this.clear();
  }

  clear() {
    this.banner.getAnimations().forEach((animation) => animation.cancel());
    this.chip.getAnimations().forEach((animation) => animation.cancel());
    this.nextWrap.getAnimations().forEach((animation) => animation.cancel());
    this.chip.hidden = true;
    this.chip.classList.remove("is-gold");
    this.banner.hidden = true;
    this.nextWrap.hidden = true;
    this.nextWrap.classList.remove("is-entering");
    this.markerLayer.replaceChildren();
    this.markers = [];
  }

  destroy() {
    this.clear();
    this.nextButton.removeEventListener("click", this.onNextClick);
    this.nextHandler = null;
  }
}
