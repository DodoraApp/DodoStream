/**
 * Draws the artwork again for marketing pictures, larger than the add-ons serve it: `media-kit-artwork.ts <folder>`.
 * The scenes are vectors, so they are drawn at the target size and not enlarged. Nothing in `assets/` changes.
 * The mark of the app lands beside the folder as `logo.png`.
 */
import { mkdir, writeFile } from 'node:fs/promises';
import { dirname, join } from 'node:path';

import sharp from 'sharp';

import { backdrop, landscapePoster, logo, poster } from '../src/art/compose';
import { Draw } from '../src/art/draw';
import { allArt } from '../src/art/gallery';
import { drawStill } from '../src/art/stills';
import { WIDE_FILMS } from '../src/assets';
import { films } from '../src/world/films';
import { series } from '../src/world/series';

const target = process.argv[2];
if (!target) throw new Error('Which folder?');

const SCALE = 2;
const drawn = Draw.prototype.svg;
Draw.prototype.svg = function svg(this: Draw): string {
  return drawn
    .call(this)
    .replace(
      `width="${this.w}" height="${this.h}"`,
      `width="${this.w * SCALE}" height="${this.h * SCALE}"`
    );
};

const jobs: [string, () => Promise<Buffer>][] = [];
const taglines = new Map([...films, ...series].map((entry) => [entry.slug, entry.tagline]));
for (const [slug, art] of Object.entries(allArt)) {
  jobs.push([`backdrop/${slug}.jpg`, () => backdrop(slug, art, 3840)]);
  // Without the billing block, which is too small to read on a card.
  jobs.push([`poster/${slug}.jpg`, () => poster(slug, art, { tagline: taglines.get(slug) }, 1200)]);
  jobs.push([`logo/${slug}.png`, () => logo(art, 2200)]);
}
for (const slug of [
  ...WIDE_FILMS,
  ...series.filter((entry) => entry.shape).map((entry) => entry.slug),
])
  jobs.push([`landscape/${slug}.jpg`, () => landscapePoster(slug, allArt[slug]!, 1920)]);
for (const entry of series) {
  const pictures = [...new Set(entry.episodes.flatMap((episode) => episode.still ?? []))];
  pictures.forEach((name, i) =>
    jobs.push([
      `still/${name}.jpg`,
      () =>
        sharp(Buffer.from(drawStill(entry.slug, allArt[entry.slug]!, i + 1).svg()))
          .resize(1280)
          .jpeg({ quality: 88 })
          .toBuffer(),
    ])
  );
}

// The mark of the app, beside the artwork folder's pictures for `media/scripts/compose.py`.
const mark = new URL('../../../assets/app/logo.svg', import.meta.url).pathname;
jobs.push([
  '../logo.png',
  async () => {
    const { width = 100 } = await sharp(mark).metadata();
    return sharp(mark, { density: (72 * 2048) / width })
      .resize(2048)
      .png()
      .toBuffer();
  },
]);

const queue = [...jobs];
await Promise.all(
  Array.from({ length: 4 }, async () => {
    for (let job = queue.shift(); job; job = queue.shift()) {
      const file = join(target, job[0]);
      await mkdir(dirname(file), { recursive: true });
      await writeFile(file, await job[1]());
    }
  })
);
process.stdout.write(`${jobs.length} pictures drawn\n`);
