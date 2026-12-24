/** Small seeded generator, so that every rendered image and every generated title is repeatable. */
export type Random = () => number;

export const hash = (text: string): number => {
  let value = 2166136261 >>> 0;
  for (let i = 0; i < text.length; i += 1) {
    value ^= text.charCodeAt(i);
    value = Math.imul(value, 16777619);
  }
  return value >>> 0;
};

export const random = (seed: string): Random => {
  let state = hash(seed) | 0;
  return () => {
    state = (state + 0x6d2b79f5) | 0;
    let t = Math.imul(state ^ (state >>> 15), 1 | state);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
};

export const pick = <T>(next: Random, items: readonly T[]): T =>
  items[Math.floor(next() * items.length)];
