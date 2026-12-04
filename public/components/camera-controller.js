import { prefersReducedMotion } from "../utils/motion.js";

/** Moves the underground world upward while the camera advances downward. */
export class CameraController {
  constructor(worldElement) {
    this.worldElement = worldElement;
    this.worldY = 0;
    this.activeMove = null;
    this.applyTransform();
  }

  get position() { return this.worldY; }

  moveBy(distance, duration, onProgress = () => {}) {
    return this.moveTo(this.worldY + distance, duration, onProgress);
  }

  moveTo(targetY, duration, onProgress = () => {}) {
    this.cancel();
    const startY = this.worldY;
    if (prefersReducedMotion() || duration <= 0 || targetY === startY) {
      this.worldY = targetY;
      this.applyTransform();
      onProgress(1, this.worldY);
      return Promise.resolve(true);
    }

    const startedAt = performance.now();
    return new Promise((resolve) => {
      const move = { frameId: null, resolve };
      this.activeMove = move;
      const step = (now) => {
        if (this.activeMove !== move) return;
        const progress = Math.min((now - startedAt) / duration, 1);
        const eased = 1 - Math.pow(1 - progress, 3);
        this.worldY = startY + (targetY - startY) * eased;
        this.applyTransform();
        onProgress(progress, this.worldY);
        if (progress < 1) {
          move.frameId = requestAnimationFrame(step);
        } else {
          this.activeMove = null;
          resolve(true);
        }
      };
      move.frameId = requestAnimationFrame(step);
    });
  }

  setPosition(worldY) {
    this.cancel();
    this.worldY = worldY;
    this.applyTransform();
  }

  applyTransform() {
    this.worldElement.style.transform = `translate3d(0, ${-this.worldY}px, 0)`;
  }

  cancel() {
    if (!this.activeMove) return;
    cancelAnimationFrame(this.activeMove.frameId);
    const move = this.activeMove;
    this.activeMove = null;
    move.resolve(false);
  }

  destroy() { this.cancel(); }
}
