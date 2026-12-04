/** Display-only rarity tiers based on the scores curated in questions.json. */
const RARITY_TIERS = [
  { name: "COMMON", minimumScore: 0, colorToken: "--sandstone", description: "A familiar find. Every answer moves the drill." },
  { name: "UNCOMMON", minimumScore: 30, colorToken: "--surface-dirt", description: "A less common find opened a new seam." },
  { name: "RARE", minimumScore: 50, colorToken: "--gold", description: "A rare answer pushed the drill deeper." },
  { name: "LEGENDARY", minimumScore: 75, colorToken: "--gold", description: "A legendary find struck a golden seam." }
];
const MAX_RARITY_SCORE = 90;

/** Returns the presentation tier for an authoritative rarity score. */
export function rarityForScore(score) {
  return [...RARITY_TIERS].reverse().find((tier) => score >= tier.minimumScore);
}

/** Returns the score boundaries that the descent visualization marks. */
export function rarityThresholds() {
  return RARITY_TIERS.slice(1);
}

/** Reports whether the locally curated question bank's highest score was earned. */
export function isHighestRarity(score) {
  return score >= MAX_RARITY_SCORE;
}

export function maximumRarityScore() { return MAX_RARITY_SCORE; }
