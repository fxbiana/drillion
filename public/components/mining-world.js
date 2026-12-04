/** Controls the terrain layers and depth lighting in the scrolling world. */
export class MiningWorld {
  constructor(worldElement, darknessElement) {
    this.worldElement = worldElement;
    this.darknessElement = darknessElement;
  }

  setDarkness(depthMeters) {
    const darkness = Math.min(.7, Math.max(0, depthMeters / 630 * .7));
    this.darknessElement.style.opacity = String(darkness);
  }

  questionAnchor() { return Math.round(window.innerHeight * .28); }

  feedbackAnchor() { return Math.round(window.innerHeight * .24); }

  roundTravelDistance() { return Math.round(window.innerHeight * .72); }
}
