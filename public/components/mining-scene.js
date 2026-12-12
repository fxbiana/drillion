export const MAX_DEPTH = 7000;
const SHAFT_CENTER = .163;
const SURFACE_POSITION = .051;

// The image is an artistic cross-section, so each landmark has its own depth anchor.
const LANDMARKS = [
  [0, SURFACE_POSITION], [50, .10], [120, .149], [220, .231],
  [450, .32], [720, .38], [920, .438], [1400, .548],
  [2500, .708], [4100, .819], [6000, .881], [MAX_DEPTH, .956]
];

function interpolateLandmarks(value, input, output) {
  const index = LANDMARKS.findIndex(landmark => landmark[input] >= value);
  if (index === 0) return LANDMARKS[0][output];
  if (index < 0) return LANDMARKS.at(-1)[output];
  const start = LANDMARKS[index - 1];
  const end = LANDMARKS[index];
  const fraction = (value - start[input]) / (end[input] - start[input]);
  return start[output] + (end[output] - start[output]) * fraction;
}

/** Scrolls a continuous mine illustration and positions the live drill and ruler. */
export class MiningScene {
  constructor(canvas, initialDepth) {
    this.canvas = canvas;
    this.viewport = canvas.closest(".game-viewport");
    this.context = canvas.getContext("2d");
    this.depth = initialDepth;
    this.artwork = new Image();
    this.artwork.onload = () => this.draw();
    this.artwork.src = "/assets/continuous-mine.png";
    this.viewport.style.setProperty("--shaft-x", (SHAFT_CENTER * 100) + "%");

    this.resize = () => {
      this.width = canvas.clientWidth;
      this.height = canvas.clientHeight;
      this.compact = this.width < 600;
      const ratio = Math.min(window.devicePixelRatio || 1, 2);
      canvas.width = Math.round(this.width * ratio);
      canvas.height = Math.round(this.height * ratio);
      this.context.setTransform(ratio, 0, 0, ratio, 0, 0);
      this.context.imageSmoothingEnabled = false;
      this.draw();
    };
    this.frame = () => {
      if (this.depth !== this.lastDrawnDepth) this.draw();
      this.frameId = requestAnimationFrame(this.frame);
    };
    window.addEventListener("resize", this.resize);
    document.fonts?.ready.then(() => this.draw());
    this.resize();
    this.frameId = requestAnimationFrame(this.frame);
  }

  draw() {
    const { artwork, context: ctx, width, height } = this;
    if (!width || !height || !artwork.naturalWidth) return;
    this.lastDrawnDepth = this.depth;
    const naturalHeight = artwork.naturalHeight;
    const minimumHeight = this.compact ? height * 2.4 : height;
    this.artHeight = Math.max(minimumHeight, width * naturalHeight / artwork.naturalWidth);
    const drillPosition = interpolateLandmarks(this.depth, 0, 1) * this.artHeight;
    this.scroll = Math.min(this.artHeight - height, Math.max(0, drillPosition - height * .60));
    const surface = this.worldY(0);
    this.marker = Math.min(height - 8, drillPosition - this.scroll + 12);

    const questionTop = 18 + 10 * Math.max(0, Math.min(1, surface / (height * .24)));
    this.viewport.style.setProperty("--scene-question-top", questionTop + "%");
    this.viewport.style.setProperty("--shaft-marker-y", this.marker + "px");
    this.viewport.style.setProperty("--shaft-surface-y", surface + "px");
    this.viewport.classList.toggle("has-core-reveal", this.depth >= MAX_DEPTH);

    const sourceScale = naturalHeight / this.artHeight;
    ctx.filter = "saturate(0.68)";
    ctx.drawImage(artwork, 0, this.scroll * sourceScale, artwork.naturalWidth,
      height * sourceScale, 0, 0, width, height);
    ctx.filter = "none";
    if (this.depth >= 0) this.drawRuler(surface);
  }

  worldY(depth) {
    return interpolateLandmarks(depth, 0, 1) * this.artHeight - this.scroll;
  }

  depthAt(screenY) {
    return interpolateLandmarks((this.scroll + screenY) / this.artHeight, 1, 0);
  }

  drawRuler(surface) {
    const { context: ctx, width, height, marker } = this;
    const x = width - (this.compact ? 9 : 26);
    const first = Math.ceil(this.depthAt(0) / 10) * 10;
    const last = this.depthAt(height);
    const labelStep = Math.max(100, Math.ceil((last - first) / 800) * 100);
    ctx.fillStyle = "#f5e6c8";
    ctx.globalAlpha = .63;
    const rulerTop = Math.max(0, surface);
    ctx.fillRect(x, rulerTop, 1, Math.max(0, height - rulerTop));
    ctx.font = '17px VT323, "Courier New", monospace';
    ctx.textAlign = "right";
    let previousTickY = -Infinity;
    let previousLabelY = -Infinity;
    for (let depth = first; depth <= last; depth += 10) {
      const y = this.worldY(depth);
      const isMajor = depth % labelStep === 0;
      if (!isMajor && y - previousTickY < 3) continue;
      const length = isMajor ? 14 : depth % 50 === 0 ? 9 : 4;
      ctx.fillRect(x - length, Math.round(y), length, 1);
      previousTickY = y;
      if (isMajor && y - previousLabelY >= 16 && Math.abs(y - marker) > 16) {
        ctx.fillText(depth.toLocaleString("en-US") + " m", x - length - 4, y + 4);
        previousLabelY = y;
      }
    }
    ctx.globalAlpha = 1;
    if (this.depth > 0) {
      ctx.fillStyle = "#f2b544";
      ctx.fillRect(x - 15, Math.round(marker) - 1, 15, 2);
      ctx.fillRect(x, Math.round(marker) - 3, 4, 7);
      const depthLabel = Math.round(this.depth).toLocaleString("en-US") + " m";
      ctx.fillText(depthLabel, x - 18, marker + 4);
    }
  }

  destroy() {
    cancelAnimationFrame(this.frameId);
    window.removeEventListener("resize", this.resize);
  }
}

