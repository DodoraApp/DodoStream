import {
  buildAddon,
  Manifest,
  MetaDetail,
  MetaPreview,
  NotFound,
  Route,
  routeOf,
} from '../protocol';
import { films } from '../world/films';
import { series, seriesBySlug } from '../world/series';
import { Film, Series } from '../world/types';
import { addonIdentity } from './identity';
import { filmId, matching, pageOf, picture } from './shape';

/**
 * The same IDs as `main`, as a careless second source sends them: German names, two-coloured
 * posters, no backdrop and no logo, and every third title without a description.
 */
const preview = (entry: Film | Series, type: 'movie' | 'series', index: number): MetaPreview[] => {
  if (!entry.second) return [];
  const year = 'released' in entry ? entry.released.slice(0, 4) : entry.years.slice(0, 4);
  const offset = type === 'movie' ? 0 : 5000;
  return [
    {
      id: filmId(entry.slug),
      type,
      // The same provider values as `main`, with their text and number forms reversed.
      ids: {
        tmdb: String(990_000_001 + offset + index),
        trakt: 880_000_001 + offset + index,
      },
      name: entry.second.name,
      poster: picture(`second/${entry.slug}.jpg`),
      ...(entry.second.description && { description: entry.second.description }),
      ...(index % 3 !== 2 && { releaseInfo: year }),
    },
  ];
};

const filmList = films.flatMap((film, i) => preview(film, 'movie', i)).reverse();
const seriesList = series.flatMap((entry, i) => preview(entry, 'series', i));

const manifest: Manifest = {
  ...addonIdentity(
    'overlap',
    'Zweitfassung',
    'Knows the same titles as Lantern Row under German names, with other posters, fewer fields and its own episode numbers.'
  ),
  resources: ['catalog', 'meta'],
  types: ['movie', 'series'],
  idPrefixes: ['dodo:'],
  catalogs: [
    // The first one has the type, ID and name of a catalog in `main`.
    {
      type: 'movie',
      id: 'films',
      name: 'All films',
      extra: [{ name: 'search' }, { name: 'skip' }],
    },
    {
      type: 'series',
      id: 'serien',
      name: 'Serien',
      extra: [{ name: 'search' }, { name: 'skip' }],
    },
  ],
};
export const overlapManifest = manifest;

const seriesDetail = (entry: Series, base: MetaPreview): MetaDetail => {
  let episodes = entry.episodes;
  // Two seasons become one here, so the numbers differ from `main`.
  if (entry.slug === 'moth-season')
    episodes = episodes.map((one, i) => ({ ...one, season: 1, episode: i + 1 }));
  // No specials, and the last season is still missing.
  if (entry.slug === 'salt-and-static')
    episodes = episodes.filter((one) => one.season === 1 || one.season === 2);
  if (entry.slug === 'the-long-ferry') episodes = episodes.filter((one) => one.season === 2026);
  const index = series.indexOf(entry);
  return {
    ...base,
    videos: episodes.map((one) => ({
      id: `${base.id}:${one.season}:${one.episode}`,
      title: `Folge ${one.episode}`,
      season: one.season,
      episode: one.episode,
      released: one.released,
      ids: {
        tvdb: String(991_000_001 + index * 100_000 + one.season * 1000 + one.episode),
      },
      rating: 7.8,
    })),
  };
};

export const overlapAddon = (): Route =>
  routeOf(
    buildAddon(manifest, {
      catalog: async ({ id, extra }) => {
        if (id !== 'films' && id !== 'serien') throw new NotFound(`No catalog ${id}`);
        return {
          metas: pageOf(
            matching(id === 'films' ? filmList : seriesList, extra.search),
            extra.skip,
            10
          ),
          cacheMaxAge: 600,
        };
      },
      meta: async ({ id }) => {
        const base = [...filmList, ...seriesList].find((one) => one.id === id);
        if (!base) throw new NotFound(`No title ${id}`);
        const entry = seriesBySlug.get(id.slice(5));
        return {
          meta: entry ? seriesDetail(entry, base) : { ...base, imdbRating: '5.5' },
          cacheMaxAge: 600,
        };
      },
    })
  );
