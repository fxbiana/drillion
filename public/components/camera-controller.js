import { prefersReducedMotion } from "../utils/motion.js";

/** Interpolates the camera depth in meters. */
export class CameraController {
  constructor(renderDepth, surfaceViewDepth) {
    this.renderDepth = renderDepth;
    this.depth = surfaceViewDepth;
    this.activeMove = null;
    this.renderDepth(this.depth);
  }

  moveTo(targetDepth, duration, onProgress = () => {}) {
    this.cancel();
    const startDepth = this.depth;
    if (prefersReducedMotion() || duration <= 0 || targetDepth === startDepth) {
      this.depth = targetDepth;
      this.renderDepth(this.depth);
      onProgress(1);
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
        this.depth = startDepth + (targetDepth - startDepth) * eased;
        this.renderDepth(this.depth);
        onProgress(eased);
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

  setPosition(depth) {
    this.cancel();
    this.depth = depth;
    this.renderDepth(this.depth);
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
