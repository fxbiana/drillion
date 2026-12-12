import { drillCables, drillFrames, drillIdle, drillSparks, fallingRocks } from "../assets/drill-art.js";

/** Displays the supplied drill frames in the side shaft. */
export class DrillSprite {
  constructor(root) {
    this.root = root;
    const frames = [
      ["drill-idle", drillIdle],
      ["drill-cables", drillCables],
      ...drillFrames.map((frame, index) => [`drill-frame-${index + 1}`, frame]),
      ...drillSparks.map((frame, index) => [`spark-frame-${index + 1}`, frame]),
      ...fallingRocks.map((frame, index) => [`rock-frame-${index + 1}`, frame])
    ];
    for (const [name, url] of frames) {
      this.root.style.setProperty(`--${name}`, `url("${url}")`);
    }
  }

  start(gold) {
    this.root.classList.toggle("is-gold", gold);
    this.root.classList.add("is-drilling");
  }

  stop() {
    this.root.classList.remove("is-drilling");
    this.root.style.removeProperty("--drill-travel");
  }

  setDescent(progress) {
    const lift = Math.round(Math.sin(progress * Math.PI) * 14);
    this.root.style.setProperty("--drill-travel", `${-lift}px`);
  }

  reset() {
    this.stop();
    this.root.classList.remove("is-gold");
  }
}
