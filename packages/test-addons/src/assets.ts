import { fileURLToPath } from 'node:url';

import { addonArt, channelArt } from './art/channels';
import { collectionArt } from './art/collections';
import {
  addonLogo,
  animatedPoster,
  backdrop,
  channelBackdrop,
  channelLogo,
  channelTile,
  landscapePoster,
  logo,
  poster,
  secondEdition,
  squarePoster,
  still,
} from './art/compose';
import { allArt, animeArt } from './art/gallery';
import { films } from './world/films';
import { series } from './world/series';
import { Film, Series } from './world/types';

export const ASSETS = fileURLToPath(new URL('../assets', import.meta.url));

/** Films that also exist as a wide card, for the landscape shelf of `main`. */
export const WIDE_FILMS = [
  'neon-monsoon',
  'the-glass-mountaineer',
  'copper-moon-saloon',
  'blue-hour-getaway',
  'dust-derby',
  'the-moon-auditor',
  'how-to-fold-an-ocean',
  'terminal-garden',
  'zero-point-choir',
  'soup-for-the-mayor',
];

/** Films with a purpose-drawn square cover for collection items. */
export const SQUARE_FILMS = [
  'the-last-cartographer',
  'a-quiet-orbit',
  'todaimori',
  'o',
  'zero-point-choir',
];

/** Films whose poster also moves, one in each format the app plays. */
export const ANIMATED_FILMS = [
  { slug: 'neon-monsoon', format: 'webp' },
  { slug: 'the-last-cartographer', format: 'gif' },
] as const;

export interface AssetJob {
  file: string;
  render: () => Promise<Buffer>;
}

const billing = (film: Film): string =>
  `Lantern Row presents a film by ${film.director} with ${film.cast.slice(0, 3).join(', ')} · ${film.country}`;
const seriesBilling = (entry: Series): string =>
  `A series by ${entry.creator} with ${entry.cast.slice(0, 3).join(', ')} · ${entry.country}`;

/** Every picture of the package, by the path it is served under. */
export const assetJobs = (): AssetJob[] => {
  const jobs: AssetJob[] = [];
  const add = (file: string, render: () => Promise<Buffer>) => jobs.push({ file, render });
  const texts = new Map([
    ...films.map((film) => [film.slug, { tagline: film.tagline, billing: billing(film) }] as const),
    ...series.map(
      (entry) => [entry.slug, { tagline: entry.tagline, billing: seriesBilling(entry) }] as const
    ),
  ]);
  const wideOnly = new Set(series.filter((entry) => entry.shape).map((entry) => entry.slug));
  for (const [slug, art] of Object.entries(allArt)) {
    if (!wideOnly.has(slug))
      add(`poster/${slug}.jpg`, () => poster(slug, art, texts.get(slug) ?? {}));
    add(`backdrop/${slug}.jpg`, () => backdrop(slug, art));
    add(`logo/${slug}.png`, () => logo(art));
  }
  for (const { slug, format } of ANIMATED_FILMS)
    add(`animated/${slug}.${format}`, () =>
      animatedPoster(slug, allArt[slug], texts.get(slug) ?? {}, format)
    );
  for (const slug of SQUARE_FILMS)
    add(`square/${slug}.jpg`, () => squarePoster(slug, allArt[slug], texts.get(slug) ?? {}));
  for (const [id, art] of Object.entries(collectionArt)) {
    const slug = `collection-${id}`;
    add(`poster/${slug}.jpg`, () =>
      poster(slug, art, { billing: 'Paper Reel presents an invented collection' })
    );
    add(`backdrop/${slug}.jpg`, () => backdrop(slug, art));
    add(`logo/${slug}.png`, () => logo(art));
  }
  for (const slug of [
    ...WIDE_FILMS,
    ...series.filter((entry) => entry.shape).map((entry) => entry.slug),
  ])
    add(`landscape/${slug}.jpg`, () => landscapePoster(slug, allArt[slug]));
  for (const { slug, second } of [...films, ...series])
    if (second)
      add(`second/${slug}.jpg`, () => secondEdition(slug, allArt[slug], second.name, second.inks));
  for (const entry of series) {
    const pictures = [...new Set(entry.episodes.flatMap((episode) => episode.still ?? []))];
    pictures.forEach((name, i) =>
      add(`still/${name}.jpg`, () => still(entry.slug, allArt[entry.slug], i + 1))
    );
  }
  for (const slug of [
    'lantern-pilgrims',
    'cloud-post-office',
    'signal-garden',
    'captain-comet-ramen',
    'iron-kettle-knights',
  ])
    for (let i = 1; i <= 8; i += 1)
      add(`still/${slug}-${i}.jpg`, () => still(slug, animeArt[slug], i));
  for (const [slug, art] of Object.entries(channelArt)) {
    // The camera is always shown wide.
    if (slug !== 'harbour-cam') add(`channel/${slug}.jpg`, () => channelTile(slug, art));
    add(`channel/${slug}-logo.png`, () => channelLogo(slug, art));
    add(`channel/${slug}-wide.jpg`, () => channelBackdrop(slug, art));
  }
  for (const [role, art] of Object.entries(addonArt)) {
    add(`addon/${role}.png`, () => addonLogo(role, art));
    add(`addon/${role}-wide.jpg`, () => channelBackdrop(role, art));
  }
  return jobs;
};
