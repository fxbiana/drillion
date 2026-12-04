/** Displays authoritative meters, optionally synchronized to camera movement. */
export class DepthCounter {
  constructor(valueElement) {
    if (!valueElement) throw new Error("DepthCounter requires a value element.");
    this.valueElement = valueElement;
    this.numberFormatter = new Intl.NumberFormat("en-US");
  }

  update(depthMeters) {
    this.valueElement.textContent = this.numberFormatter.format(depthMeters);
  }
}
