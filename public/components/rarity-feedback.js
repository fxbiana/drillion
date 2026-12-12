import { playMotion, prefersReducedMotion, readCssMilliseconds } from "../utils/motion.js";
import { isHighestRarity, rarityForScore } from "../utils/rarity.js";

/** Renders the answer chip, landing banner, and next action. */
export class RarityFeedback {
  constructor(chip, banner, nextWrap, nextButton) {
    this.chip = chip;
    this.banner = banner;
    this.nextWrap = nextWrap;
    this.nextButton = nextButton;
    this.nextHandler = null;
    this.onNextClick = () => this.nextHandler?.();
    this.nextButton.addEventListener("click", this.onNextClick);
  }

  onNext(handler) {
    this.nextHandler = handler;
    return () => { this.nextHandler = null; };
  }

  prepare(answerText, pointsEarned) {
    const tier = rarityForScore(pointsEarned);
    const highestRarity = isHighestRarity(pointsEarned);
    this.chip.textContent = `“${answerText.trim().toUpperCase()}”`;
    this.chip.style.setProperty("--rarity-color", `var(${tier.colorToken})`);
    this.chip.classList.toggle("is-gold", highestRarity);
    this.chip.hidden = false;

    this.banner.hidden = true;
    this.nextWrap.hidden = true;
    return highestRarity;
  }

  async revealBanner({ answerText, pointsEarned, metersDrilled }) {
    const tier = rarityForScore(pointsEarned);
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
  }

  destroy() {
    this.clear();
    this.nextButton.removeEventListener("click", this.onNextClick);
    this.nextHandler = null;
  }
}
