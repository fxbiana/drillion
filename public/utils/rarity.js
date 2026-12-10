/** Display tiers for the rarity scores curated in answers.json. */
const STALLED = { name: "Stalled", minimumScore: 0, colorToken: "--sandstone",
  description: "Drill jammed. You ran out of time before breaking ground." };
const TIERS = [
  { name: "One in a Drillion", minimumScore: 100, colorToken: "--gold",
    description: "Unstoppable. You punched straight through the planet." },
  { name: "Deep Vein", minimumScore: 85, colorToken: "--gold",
    description: "Red-hot drilling. You're melting through the mantle." },
  { name: "Bedrock", minimumScore: 60, colorToken: "--gold",
    description: "Heavy-duty digging. You broke past the surface crowd." },
  { name: "Boulders", minimumScore: 30, colorToken: "--sandstone",
    description: "Heavy grinding. You're past the dirt and chewing through solid rock." },
  { name: "Mud", minimumScore: 15, colorToken: "--sandstone",
    description: "Thick and heavy. You're out of the dry dirt, now push deeper." },
  { name: "Dirt", minimumScore: 10, colorToken: "--sandstone",
    description: "Barely scratched the surface. Dig deeper next time." }
];
const DIRT = TIERS[TIERS.length - 1];

/** Returns the presentation tier for an authoritative rarity score. */
export function rarityForScore(score) {
  if (score === 0) return STALLED;
  return TIERS.find((tier) => score >= tier.minimumScore) ?? DIRT;
}

/** Returns the positive score milestones in descent order. */
export function rarityThresholds() {
  return [...TIERS].reverse();
}

/** Reports whether the maximum possible rarity score was earned. */
export function isHighestRarity(score) {
  return score === maximumRarityScore();
}

export function maximumRarityScore() { return TIERS[0].minimumScore; }
