import { playMotion, prefersReducedMotion, readCssMilliseconds } from "../utils/motion.js";

/** Owns the one active question card rendered in the moving underground world. */
export class QuestionCard {
  constructor(root, roundElement, promptElement) {
    this.root = root;
    this.roundElement = roundElement;
    this.promptElement = promptElement;
    this.animationToken = 0;
  }

  setQuestion(question, roundNumber, worldY) {
    this.cancelMotion();
    this.animationToken += 1;
    this.root.hidden = false;
    void worldY;
    this.roundElement.textContent = `ROUND ${roundNumber} OF 7`;
    this.promptElement.textContent = question.text;
  }

  async animateIn() {
    const token = ++this.animationToken;
    this.cancelMotion();
    if (prefersReducedMotion()) return;
    await playMotion(this.root, [
      { opacity: 0, transform: "translateY(46px) scale(.92)" },
      { opacity: 1, transform: "translateY(0) scale(1)" }
    ], { duration: readCssMilliseconds("--duration-question-enter", 700), easing: "cubic-bezier(.2, 1.5, .4, 1)" });
    if (token !== this.animationToken) return;
  }

  async animateOut() {
    const token = ++this.animationToken;
    this.cancelMotion();
    if (!prefersReducedMotion()) {
      await playMotion(this.root, [
        { opacity: 1, filter: "blur(0)", transform: "translateY(0) scale(1)" },
        { opacity: 0, filter: "blur(2px)", transform: "translateY(-28px) scale(.9)" }
      ], { duration: readCssMilliseconds("--duration-question-exit", 600), easing: "ease-in" });
    }
    if (token === this.animationToken) this.root.hidden = true;
  }

  hide() {
    this.animationToken += 1;
    this.cancelMotion();
    this.root.hidden = true;
  }

  cancelMotion() {
    this.root.getAnimations().forEach((animation) => animation.cancel());
  }
}
