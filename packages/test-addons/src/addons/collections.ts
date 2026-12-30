import { SQUARE_FILMS, WIDE_FILMS } from '../assets';
import {
  buildAddon,
  CollectionBlock,
  Manifest,
  MetaDetail,
  MetaPreview,
  NotFound,
  Route,
  routeOf,
} from '../protocol';
import { filmBySlug, films } from '../world/films';
import { seriesBySlug } from '../world/series';
import { addonIdentity } from './identity';
import { mainManifest } from './main';
import { filmMeta, filmPreview, pageOf, picture, seriesMeta, seriesPreview } from './shape';
import { shelfManifest } from './shelves';

const filmItem = (slug: string, shape?: 'square' | 'landscape'): MetaPreview => {
  const film = filmBySlug.get(slug);
  if (!film) throw new Error(`No invented film ${slug}`);
  const preview = filmPreview(film);
  if (!shape) return preview;
  const available = shape === 'square' ? SQUARE_FILMS : WIDE_FILMS;
  if (!available.includes(slug)) throw new Error(`No ${shape} artwork for ${slug}`);
  return {
    ...preview,
    posterShape: shape,
    poster: preview.poster?.replace('/poster/', `/${shape}/`),
  };
};

const seriesItem = (slug: string): MetaPreview => {
  const entry = seriesBySlug.get(slug);
  if (!entry) throw new Error(`No invented series ${slug}`);
  return seriesPreview(entry);
};

const collectionPreview = (id: string, name: string, collection: CollectionBlock): MetaPreview => ({
  id: `dodocollection:${id}`,
  type: 'collection',
  name,
  poster: picture(`poster/collection-${id}.jpg`),
  background: picture(`backdrop/collection-${id}.jpg`),
  logo: picture(`logo/collection-${id}.png`),
  description: `An invented shelf: ${name}.`,
  genres: ['Collection'],
  collection,
});

const localFilms = [
  filmItem('the-last-cartographer'),
  filmItem('neon-monsoon'),
  filmItem('a-quiet-orbit'),
  filmItem('grandmother-thunder'),
];
const localSeries = [seriesItem('moth-season'), seriesItem('salt-and-static')];
const filmsBetween = (first: string, last: string): MetaPreview[] =>
  films
    .filter((film) => film.released >= first && film.released <= last)
    .map((film) => filmItem(film.slug));
const local2010s = filmsBetween('2010-01-01', '2019-12-31');
const local2020s = filmsBetween('2020-01-01', '2029-12-31');

const nested = collectionPreview('nested-inner', 'The Inner Garden', {
  items: [filmItem('terminal-garden', 'landscape'), filmItem('how-to-fold-an-ocean')],
  layout: 'rows',
});

const tabs = collectionPreview('tabs', 'Maps and Monsoons', {
  sources: [
    {
      type: 'movie',
      catalogId: 'films',
      genre: 'Adventure',
      addonId: mainManifest.id,
      name: 'Maps from the first shelf',
    },
    {
      type: 'movie',
      catalogId: 'films',
      addonId: '{at:overlap}/manifest.json',
      name: 'The same shelf in another language',
    },
    { type: 'movie', catalogId: 'local-reels', name: 'Titles beside this shelf' },
  ],
  layout: 'tabs',
  showAll: false,
  merge: 'sequential',
  shuffle: false,
});

const rows = collectionPreview('rows', 'Night Journeys', {
  items: [filmItem('zero-point-choir', 'square'), seriesItem('night-bus-diner')],
  sources: [
    { type: 'movie', catalogId: 'local-reels', genre: 'Drama' },
    { type: 'series', catalogId: 'local-series' },
  ],
  layout: 'rows',
  showAll: false,
  merge: 'interleaved',
  shuffle: true,
});

const nestedOuter = collectionPreview('nested-outer', 'Within the Garden', {
  items: [nested],
  layout: 'tabs',
});
const missingAddons = collectionPreview('missing-addons', 'The Uninstalled Reel', {
  sources: [
    {
      type: 'movie',
      catalogId: 'films',
      addonId: 'dev.dodostream.test.not-installed',
      name: 'Not installed',
    },
  ],
  layout: 'rows',
});
const sourceStates = collectionPreview('source-states', 'The Slow and Silent Reel', {
  sources: [
    {
      type: 'movie',
      catalogId: 'slow-row',
      addonId: shelfManifest('slow').id,
      name: 'Slow arrivals',
    },
    {
      type: 'movie',
      catalogId: 'down-row',
      addonId: shelfManifest('down').id,
      name: 'No answer',
    },
    { type: 'movie', catalogId: 'films', addonId: mainManifest.id, name: 'Lantern Row' },
    {
      type: 'movie',
      catalogId: 'local-reels',
      genre: 'Unfiled',
      name: 'Empty after loading',
    },
  ],
  layout: 'rows',
});
const emptyItems = collectionPreview('empty-items', 'The Empty Orbit', {
  items: [],
});
const emptyBlock = collectionPreview('empty-block', 'The Blank Mountain', {});

const posterMix = collectionPreview('poster-mix', 'Mixed Poster Formats', {
  items: [
    filmItem('the-last-cartographer', 'square'),
    filmItem('neon-monsoon', 'landscape'),
    filmItem('the-lisbon-forgery'),
  ],
  layout: 'rows',
});
const landscapeReel = collectionPreview('landscape-reel', 'The Landscape Reel', {
  items: [
    filmItem('neon-monsoon', 'landscape'),
    filmItem('copper-moon-saloon', 'landscape'),
    filmItem('how-to-fold-an-ocean', 'landscape'),
    filmItem('terminal-garden', 'landscape'),
  ],
  layout: 'rows',
});

const genreCollection = (id: string, name: string, genre: string): MetaPreview =>
  collectionPreview(id, name, {
    sources: [
      { type: 'movie', catalogId: 'films', genre, addonId: mainManifest.id },
      { type: 'series', catalogId: 'series', genre, addonId: mainManifest.id },
      { type: 'movie', catalogId: 'local-reels', genre },
    ],
    layout: 'tabs',
  });
const genreDrama = genreCollection('genre-drama', 'Drama', 'Drama');
const genreComedy = genreCollection('genre-comedy', 'Comedy', 'Comedy');
const genreSciFi = genreCollection('genre-sci-fi', 'Sci-Fi', 'Sci-Fi');

const era2010s = collectionPreview('era-2010s', 'The 2010s', {
  items: [
    filmItem('todaimori', 'square'),
    filmItem('o', 'square'),
    filmItem('soup-for-the-mayor', 'landscape'),
    filmItem('copper-moon-saloon', 'landscape'),
    filmItem('honey-for-the-dead'),
  ],
  sources: [{ type: 'movie', catalogId: 'local-2010s', name: '2010s films' }],
  layout: 'rows',
});
const era2020s = collectionPreview('era-2020s', 'The 2020s', {
  items: [
    filmItem('the-last-cartographer', 'square'),
    filmItem('a-quiet-orbit', 'square'),
    filmItem('neon-monsoon', 'landscape'),
    filmItem('concrete-swans'),
  ],
  sources: [{ type: 'movie', catalogId: 'local-2020s', name: '2020s films' }],
  layout: 'rows',
});
const eraNewCentury = collectionPreview('era-new-century', 'New Century', {
  items: [
    seriesItem('the-long-ferry'),
    filmItem('todaimori', 'square'),
    filmItem('terminal-garden', 'landscape'),
  ],
  sources: [
    { type: 'movie', catalogId: 'local-2010s', name: '2010s films' },
    { type: 'movie', catalogId: 'local-2020s', name: '2020s films' },
    { type: 'series', catalogId: 'local-series', name: 'New century series' },
  ],
  layout: 'tabs',
});

const byGenre = collectionPreview('by-genre', 'By genre', {
  items: [genreDrama, genreComedy, genreSciFi],
  layout: 'tabs',
});
const byDecade = collectionPreview('by-decade', 'By decade', {
  items: [era2010s, era2020s, byGenre],
  layout: 'rows',
});
const thematicShelves = [
  posterMix,
  landscapeReel,
  genreDrama,
  genreComedy,
  genreSciFi,
  era2010s,
  era2020s,
  eraNewCentury,
  byDecade,
];

// Valid fields around the bad ones stay typed and are asserted beside the malformed values.
const malformedLayoutBlock: CollectionBlock = {
  items: [filmItem('copper-moon-saloon'), seriesItem('moth-season')],
  sources: [{ type: 'movie', catalogId: 'local-reels', genre: 'Adventure', name: 'Still valid' }],
  layout: 'rows',
  showAll: true,
  merge: 'sequential',
  shuffle: false,
};
const malformedTypesBlock: CollectionBlock = {
  items: [filmItem('a-quiet-orbit')],
  sources: [{ type: 'series', catalogId: 'local-series', name: 'Also valid' }],
  layout: 'rows',
  showAll: false,
  merge: 'sequential',
  shuffle: false,
};

/*
 * ── Outside the protocol types, on purpose ──────────────────────────────────────────────────────
 * These two fixtures send bad fields verbatim. The app must leave them out one by one, not drop
 * the collection or the valid fields around them.
 */
const malformedCollection = (preview: MetaPreview, collection: unknown): MetaPreview => ({
  ...preview,
  collection: collection as CollectionBlock,
});

const malformedLayout = malformedCollection(
  collectionPreview('malformed-layout', 'The Unruly Grid', malformedLayoutBlock),
  {
    ...malformedLayoutBlock,
    layout: 'grid',
    merge: 'random',
    showAll: 'yes',
    shuffle: 1,
  }
);
const malformedTypes = malformedCollection(
  collectionPreview('malformed-types', 'The Crooked Index', malformedTypesBlock),
  {
    ...malformedTypesBlock,
    items: [
      ...(malformedTypesBlock.items ?? []),
      {
        type: 'movie',
        name: 'Item without an ID',
        poster: picture('poster/collection-malformed-types.jpg'),
      },
    ],
    layout: 42,
    sources: {},
  }
);
/* ── End of the part outside the types ────────────────────────────────────────────────────────── */

const olderPreview: MetaPreview = {
  id: 'dodocollection:older-reel',
  type: 'movie',
  name: 'The Older Reel',
  poster: picture('poster/collection-older-reel.jpg'),
  background: picture('backdrop/collection-older-reel.jpg'),
  logo: picture('logo/collection-older-reel.png'),
  description: 'An older collection: a film-shaped entry whose videos name its titles.',
  genres: ['Collection'],
};

const shelves = [tabs, rows, nestedOuter, missingAddons, sourceStates];
const emptyShelves = [emptyItems, emptyBlock];
const fieldToleranceShelves = [malformedLayout, malformedTypes];
const collections = [
  nested,
  ...shelves,
  ...emptyShelves,
  ...fieldToleranceShelves,
  ...thematicShelves,
  byGenre,
];

const manifest: Manifest = {
  ...addonIdentity(
    'collections',
    'Paper Reel',
    'Invented collections with every block field, mixed poster shapes, genre and era groupings, nested and empty shelves, missing and slow sources, malformed fields, and the older video-list form.'
  ),
  resources: ['catalog', 'meta'],
  types: ['collection', 'movie', 'series'],
  idPrefixes: ['dodocollection:', 'dodo:'],
  catalogs: [
    {
      type: 'collection',
      id: 'shelves',
      name: 'Collection shelves',
      extra: [
        { name: 'genre', isRequired: true, options: ['None', 'Collection'], optionsLimit: 1 },
        { name: 'skip' },
      ],
    },
    { type: 'collection', id: 'empty-shelves', name: 'Empty collection shelves' },
    {
      type: 'collection',
      id: 'field-tolerance',
      name: 'Collection field tolerance',
    },
    { type: 'collection', id: 'thematic', name: 'Thematic collections' },
    {
      type: 'movie',
      id: 'local-2010s',
      name: '2010s films',
      extra: [{ name: 'genre' }, { name: 'skip' }],
    },
    {
      type: 'movie',
      id: 'local-2020s',
      name: '2020s films',
      extra: [{ name: 'genre' }, { name: 'skip' }],
    },
    {
      type: 'movie',
      id: 'local-reels',
      name: 'Titles beside the collections',
      extra: [{ name: 'genre' }, { name: 'skip' }],
    },
    { type: 'series', id: 'local-series', name: 'Series beside the collections' },
    { type: 'movie', id: 'older-collections', name: 'Older collection' },
  ],
};
export const collectionsManifest = manifest;

const olderDetail = (): MetaDetail => ({
  ...olderPreview,
  videos: ['the-last-cartographer', 'neon-monsoon', 'zero-point-choir'].map((slug) => {
    const film = filmBySlug.get(slug);
    if (!film) throw new Error(`No invented film ${slug}`);
    return {
      id: filmItem(slug).id,
      title: film.name,
      released: `${film.released}T00:00:00.000Z`,
      thumbnail: picture(`backdrop/${slug}.jpg`),
    };
  }),
});

export const collectionsAddon = (): Route =>
  routeOf(
    buildAddon(manifest, {
      catalog: async ({ id, extra }) => {
        let metas: MetaPreview[];
        switch (id) {
          case 'shelves':
            metas = shelves;
            break;
          case 'empty-shelves':
            metas = emptyShelves;
            break;
          case 'field-tolerance':
            metas = fieldToleranceShelves;
            break;
          case 'thematic':
            metas = thematicShelves;
            break;
          case 'local-2010s':
            metas = local2010s;
            break;
          case 'local-2020s':
            metas = local2020s;
            break;
          case 'local-reels':
            metas = localFilms;
            break;
          case 'local-series':
            metas = localSeries;
            break;
          case 'older-collections':
            metas = [olderPreview];
            break;
          default:
            throw new NotFound(`No catalog ${id}`);
        }
        const genre = extra.genre && extra.genre !== 'None' ? extra.genre : undefined;
        return {
          metas: pageOf(
            genre ? metas.filter((entry) => entry.genres?.includes(genre)) : metas,
            extra.skip,
            20
          ),
          cacheMaxAge: 600,
        };
      },
      meta: async ({ id }) => {
        const collection = collections.find((entry) => entry.id === id);
        if (collection) return { meta: { ...collection }, cacheMaxAge: 600 };
        if (id === olderPreview.id) return { meta: olderDetail(), cacheMaxAge: 600 };
        const slug = id.startsWith('dodo:') ? id.slice(5) : '';
        const film = filmBySlug.get(slug);
        if (film) return { meta: filmMeta(film), cacheMaxAge: 600 };
        const entry = seriesBySlug.get(slug);
        if (entry) return { meta: seriesMeta(entry), cacheMaxAge: 600 };
        throw new NotFound(`No title ${id}`);
      },
    })
  );
