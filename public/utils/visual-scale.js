/** Returns rendered pixels per meter for the 724 × 2172, 1,000 m world art. */
export function visualPixelsPerMeter(viewportWidth = window.innerWidth) {
  return (viewportWidth / 724) * (2172 / 1000);
}
