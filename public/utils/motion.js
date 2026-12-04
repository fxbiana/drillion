/** Plays a Web Animations API effect and resolves safely if it is canceled. */
export async function playMotion(element, keyframes, options) {
  if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;
  const animation = element.animate(keyframes, { fill: "both", ...options });
  try {
    await animation.finished;
  } catch (error) {
    if (error.name !== "AbortError") throw error;
  } finally {
    animation.cancel();
  }
}

export function prefersReducedMotion() {
  return window.matchMedia("(prefers-reduced-motion: reduce)").matches;
}

/** Reads a millisecond or second value from the shared CSS timing tokens. */
export function readCssMilliseconds(tokenName, fallback) {
  const token = getComputedStyle(document.documentElement).getPropertyValue(tokenName).trim();
  const match = token.match(/^([\d.]+)(ms|s)$/);
  if (!match) return fallback;
  return Number(match[1]) * (match[2] === "s" ? 1000 : 1);
}
