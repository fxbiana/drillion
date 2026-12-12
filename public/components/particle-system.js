import { prefersReducedMotion } from "../utils/motion.js";

/** Emits short-lived CSS particles during drilling and impact moments. */
export class ParticleSystem {
  constructor(layer) {
    this.layer = layer;
    this.intervalId = null;
    this.intensity = 0;
    this.gold = false;
    this.destroyed = false;
  }

  start(intensity, gold = false) {
    this.stop();
    if (prefersReducedMotion() || this.destroyed) return;
    this.intensity = Math.max(.15, Math.min(1, intensity));
    this.gold = gold;
    this.burst(Math.ceil(this.intensity * 5));
    const interval = Math.round(300 - this.intensity * 175);
    this.intervalId = window.setInterval(() => this.burst(1 + Math.ceil(this.intensity * 2)), interval);
  }

  burst(count = 8) {
    if (prefersReducedMotion() || this.destroyed) return;
    for (let index = 0; index < count; index += 1) {
      const particle = document.createElement("span");
      const size = 2 + Math.random() * (2 + this.intensity * 4);
      particle.className = "mining-particle";
      particle.style.left = `calc(var(--shaft-x) + ${Math.random() * 28 - 14}px)`;
      particle.style.top = "var(--drill-level)";
      particle.style.setProperty("--particle-size", `${size}px`);
      particle.style.setProperty("--particle-duration", `${420 + Math.random() * 480}ms`);
      particle.style.setProperty("--particle-x", `${(Math.random() - .5) * (90 + this.intensity * 130)}px`);
      particle.style.setProperty("--particle-y", `${-20 - Math.random() * (60 + this.intensity * 90)}px`);
      particle.style.setProperty("--particle-rotation", `${Math.random() * 260 - 130}deg`);
      particle.style.setProperty("--particle-color", this.gold && Math.random() > .3
        ? "var(--gold)"
        : Math.random() > .5 ? "var(--surface-dirt)" : "var(--sandstone)");
      particle.addEventListener("animationend", () => particle.remove(), { once: true });
      this.layer.append(particle);
    }
  }

  stop() {
    if (this.intervalId !== null) window.clearInterval(this.intervalId);
    this.intervalId = null;
  }

  clear() { this.layer.replaceChildren(); }

  destroy() {
    this.destroyed = true;
    this.stop();
    this.clear();
  }
}
