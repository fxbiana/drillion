/** Renders a small CSS-built drill that remains fixed in the viewport. */
export class DrillSprite {
  constructor(root) {
    this.root = root;
  }

  show(gold = false) {
    this.root.classList.toggle("is-gold", gold);
    this.root.classList.add("is-visible");
  }

  start() { this.root.classList.add("is-drilling"); }
  stop() { this.root.classList.remove("is-drilling"); }

  setProgress(progress) {
    const clampedProgress = Math.max(0, Math.min(1, progress));
    this.root.style.setProperty("--drill-drop", `${Math.round(clampedProgress * 96)}px`);
  }

  reset() {
    this.stop();
    this.root.classList.remove("is-visible", "is-gold");
    this.root.style.removeProperty("--drill-drop");
  }
}
