import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import sharp from 'sharp';

import { manifestOf } from '../src/addons';
import { mainManifest } from '../src/addons/main';
import { ROLES } from '../src/cast';
import { CatalogResponse, MetaDetail, MetaPreview } from '../src/protocol';
import { withLineUp } from './helpers';

const line = withLineUp(['collections', 'main', 'overlap', 'live', 'slow', 'down'], 24000, {
  slowMs: 20,
});

interface RawCollectionBlock {
  items?: { id?: string; type?: string; name?: string }[];
  sources?: unknown;
  layout?: unknown;
  showAll?: unknown;
  merge?: unknown;
  shuffle?: unknown;
}

const rawCollection = async (id: string): Promise<RawCollectionBlock> =>
  (
    await line.json<{ meta: { collection: RawCollectionBlock } }>(
      'collections',
      `/meta/collection/${id}.json`
    )
  ).meta.collection;

const collectionTree = (entry: MetaPreview): MetaPreview[] => [
  entry,
  ...(entry.collection?.items
    ?.filter((item) => item.type === 'collection')
    .flatMap(collectionTree) ?? []),
];

describe('collections', () => {
  it('serves collection catalogs with tabs, rows and all three source forms', async () => {
    const manifest = await line.manifest('collections');
    assert.ok(manifest.catalogs.some((catalog) => catalog.type === 'collection'));
    const shelves = await line.catalog('collections', 'collection/shelves');
    const tabs = shelves.find((entry) => entry.id === 'dodocollection:tabs');
    const rows = shelves.find((entry) => entry.id === 'dodocollection:rows');
    assert.equal(tabs?.collection?.layout, 'tabs');
    assert.equal(tabs?.collection?.showAll, false);
    assert.equal(tabs?.collection?.merge, 'sequential');
    assert.equal(tabs?.collection?.shuffle, false);
    assert.equal(rows?.collection?.layout, 'rows');
    assert.equal(rows?.collection?.showAll, false);
    assert.equal(rows?.collection?.merge, 'interleaved');
    assert.equal(rows?.collection?.shuffle, true);
    const sources = tabs?.collection?.sources ?? [];
    assert.equal(sources[0].addonId, mainManifest.id);
    assert.equal(sources[1].addonId, line.at('overlap', '/manifest.json'));
    assert.equal(sources[2].addonId, undefined);
    assert.equal(sources[2].catalogId, 'local-reels');
  });

  it('names only an add-on that no fixture serves in the missing-add-ons collection', async () => {
    const missing = await line.meta('collections', 'collection', 'dodocollection:missing-addons');
    const sources = missing.collection?.sources ?? [];
    assert.equal(sources.length, 1);
    assert.equal(sources[0].addonId, 'dev.dodostream.test.not-installed');
    assert.ok(ROLES.every((role) => manifestOf(role).id !== sources[0].addonId));
  });

  it('serves slow, refusing, normal and empty-after-load sources side by side', async () => {
    const mixed = await line.meta('collections', 'collection', 'dodocollection:source-states');
    assert.equal(mixed.collection?.layout, 'rows');
    assert.deepEqual(
      mixed.collection?.sources?.map((source) => ({
        catalogId: source.catalogId,
        addonId: source.addonId,
        genre: source.genre,
      })),
      [
        { catalogId: 'slow-row', addonId: manifestOf('slow').id, genre: undefined },
        { catalogId: 'down-row', addonId: manifestOf('down').id, genre: undefined },
        { catalogId: 'films', addonId: mainManifest.id, genre: undefined },
        { catalogId: 'local-reels', addonId: undefined, genre: 'Unfiled' },
      ]
    );
    assert.ok((await line.catalog('slow', 'movie/slow-row')).length > 0);
    assert.ok((await line.catalog('main', 'movie/films')).length > 0);
    assert.deepEqual(await line.catalog('collections', 'movie/local-reels/genre=Unfiled'), []);
    assert.ok(manifestOf('down').catalogs.some((catalog) => catalog.id === 'down-row'));
  });

  it('nests a collection and keeps both forms of an empty collection', async () => {
    const outer = await line.meta('collections', 'collection', 'dodocollection:nested-outer');
    const inner = outer.collection?.items?.[0];
    assert.equal(inner?.type, 'collection');
    assert.equal(inner?.collection?.layout, 'rows');
    assert.ok(inner?.collection?.items?.length);
    assert.equal(outer.collection?.showAll, undefined);
    assert.equal(outer.collection?.merge, undefined);
    assert.equal(outer.collection?.shuffle, undefined);
    assert.equal(
      (await line.meta('collections', 'collection', 'dodocollection:nested-inner')).id,
      inner?.id
    );

    const empty = await line.catalog('collections', 'collection/empty-shelves');
    assert.deepEqual(empty.find((entry) => entry.id === 'dodocollection:empty-items')?.collection, {
      items: [],
    });
    assert.deepEqual(
      empty.find((entry) => entry.id === 'dodocollection:empty-block')?.collection,
      {}
    );
    for (const entry of empty)
      assert.deepEqual(
        (await line.meta('collections', 'collection', entry.id)).collection,
        entry.collection
      );
  });

  it('serves mixed poster shapes with artwork of the matching dimensions', async () => {
    const [mixed, landscape, nested, rows] = await Promise.all(
      ['poster-mix', 'landscape-reel', 'nested-inner', 'rows'].map((id) =>
        line.meta('collections', 'collection', `dodocollection:${id}`)
      )
    );
    const mixedItems = mixed.collection?.items ?? [];
    assert.deepEqual(
      mixedItems.map((item) => item.posterShape ?? 'portrait'),
      ['square', 'landscape', 'portrait']
    );
    assert.equal(nested.collection?.items?.[0].posterShape, 'landscape');
    assert.equal(rows.collection?.items?.[0].posterShape, 'square');

    const landscapeItems = landscape.collection?.items ?? [];
    assert.ok(landscapeItems.length > 0);
    assert.ok(landscapeItems.every((item) => item.posterShape === 'landscape'));
    const cases = [
      { item: mixedItems[0], shape: 'square', directory: 'square', width: 500, height: 500 },
      { item: mixedItems[1], shape: 'landscape', directory: 'landscape', width: 800, height: 450 },
      { item: mixedItems[2], shape: 'portrait', directory: 'poster', width: 500, height: 750 },
      ...landscapeItems.map((item) => ({
        item,
        shape: 'landscape',
        directory: 'landscape',
        width: 800,
        height: 450,
      })),
    ];
    for (const { item, shape, directory, width, height } of cases) {
      assert.ok(item);
      assert.equal(item.posterShape ?? 'portrait', shape, item.id);
      assert.ok(item.poster?.includes(`/assets/${directory}/`), item.poster);
      const response = await fetch(item.poster ?? '');
      assert.equal(response.status, 200, item.poster);
      const metadata = await sharp(Buffer.from(await response.arrayBuffer())).metadata();
      assert.equal(metadata.width, width, item.id);
      assert.equal(metadata.height, height, item.id);
    }
  });

  it('groups catalogs by genre with named and unnamed genre-filtered sources', async () => {
    const thematic = await line.catalog('collections', 'collection/thematic');
    assert.deepEqual(
      thematic.map((entry) => entry.id),
      [
        'dodocollection:poster-mix',
        'dodocollection:landscape-reel',
        'dodocollection:genre-drama',
        'dodocollection:genre-comedy',
        'dodocollection:genre-sci-fi',
        'dodocollection:era-2010s',
        'dodocollection:era-2020s',
        'dodocollection:era-new-century',
        'dodocollection:by-decade',
      ]
    );
    for (const [id, genre] of [
      ['genre-drama', 'Drama'],
      ['genre-comedy', 'Comedy'],
      ['genre-sci-fi', 'Sci-Fi'],
    ]) {
      const meta = await line.meta('collections', 'collection', `dodocollection:${id}`);
      const sources = meta.collection?.sources ?? [];
      assert.ok(sources.length >= 3, id);
      assert.ok(
        sources.every((source) => source.genre === genre),
        id
      );
      assert.ok(
        sources.some((source) => source.name === undefined),
        id
      );
      assert.ok(
        sources.some(
          (source) => source.catalogId === 'films' && source.addonId === mainManifest.id
        ),
        id
      );
    }
  });

  it('keeps era items and sources in period and nests genre groupings by decade', async () => {
    for (const [id, catalogId, first, last] of [
      ['era-2010s', 'local-2010s', 2010, 2019],
      ['era-2020s', 'local-2020s', 2020, 2029],
    ] as const) {
      const meta = await line.meta('collections', 'collection', `dodocollection:${id}`);
      assert.equal(meta.collection?.sources?.[0].catalogId, catalogId);
      for (const item of meta.collection?.items ?? []) {
        const year = Number(item.released?.slice(0, 4));
        assert.ok(year >= first && year <= last, `${id}: ${item.id} is from ${year}`);
      }
      for (const item of await line.catalog('collections', `movie/${catalogId}`)) {
        const year = Number(item.released?.slice(0, 4));
        assert.ok(year >= first && year <= last, `${catalogId}: ${item.id} is from ${year}`);
      }
    }

    const century = await line.meta('collections', 'collection', 'dodocollection:era-new-century');
    assert.deepEqual(
      century.collection?.items?.map((item) => item.id),
      ['dodo:the-long-ferry', 'dodo:todaimori', 'dodo:terminal-garden']
    );
    assert.deepEqual(
      century.collection?.sources?.map((source) => source.catalogId),
      ['local-2010s', 'local-2020s', 'local-series']
    );

    const parent = await line.meta('collections', 'collection', 'dodocollection:by-decade');
    const child = parent.collection?.items?.find((item) => item.id === 'dodocollection:by-genre');
    assert.equal(child?.type, 'collection');
    assert.deepEqual(
      child?.collection?.items?.map((item) => item.id),
      ['dodocollection:genre-drama', 'dodocollection:genre-comedy', 'dodocollection:genre-sci-fi']
    );
    const nestedMeta = await line.meta('collections', 'collection', 'dodocollection:by-genre');
    assert.deepEqual(nestedMeta.collection, child?.collection);
    assert.ok(
      nestedMeta.collection?.items?.[0].collection?.sources?.every(
        (source) => source.genre === 'Drama'
      )
    );
  });

  it('sends malformed fields as-is without damaging their valid neighbours', async () => {
    const unknown = await rawCollection('dodocollection:malformed-layout');
    assert.equal(unknown.layout, 'grid');
    assert.equal(unknown.merge, 'random');
    assert.equal(unknown.showAll, 'yes');
    assert.equal(unknown.shuffle, 1);
    assert.equal(unknown.items?.length, 2);
    assert.equal(unknown.items?.[0].id, 'dodo:copper-moon-saloon');
    assert.ok(Array.isArray(unknown.sources));
    assert.equal(unknown.sources.length, 1);

    const wrong = await rawCollection('dodocollection:malformed-types');
    assert.equal(wrong.layout, 42);
    assert.deepEqual(wrong.sources, {});
    assert.equal(wrong.showAll, false);
    assert.equal(wrong.merge, 'sequential');
    assert.equal(wrong.shuffle, false);
    assert.equal(wrong.items?.length, 2);
    assert.equal(wrong.items?.[0].id, 'dodo:a-quiet-orbit');
    assert.equal(wrong.items?.[1].id, undefined);
    assert.equal(wrong.items?.[1].name, 'Item without an ID');
  });

  it('serves a different poster, background and logo for every collection', async () => {
    const catalogs = await Promise.all(
      [
        'collection/shelves',
        'collection/empty-shelves',
        'collection/field-tolerance',
        'collection/thematic',
        'movie/older-collections',
      ].map((path) => line.catalog('collections', path))
    );
    const entries = [
      ...new Map(
        catalogs
          .flat()
          .filter(
            (entry) => entry.type === 'collection' || entry.id === 'dodocollection:older-reel'
          )
          .flatMap(collectionTree)
          .map((entry) => [entry.id, entry])
      ).values(),
    ];
    assert.equal(entries.length, 21);

    for (const field of ['poster', 'background', 'logo'] as const) {
      const directory = { poster: 'poster', background: 'backdrop', logo: 'logo' }[field];
      const addresses = entries.map((entry) => {
        const address = entry[field];
        assert.ok(address, `${entry.id} has no ${field}`);
        const id = entry.id.slice('dodocollection:'.length);
        assert.ok(address.includes(`/assets/${directory}/collection-${id}.`), address);
        return address;
      });
      assert.equal(new Set(addresses).size, entries.length);
      const pictures = await Promise.all(
        addresses.map(async (address) => {
          const response = await fetch(address);
          assert.equal(response.status, 200, address);
          return Buffer.from(await response.arrayBuffer());
        })
      );
      assert.ok(pictures.every((picture) => picture.length > 100));
      assert.equal(
        new Set(pictures.map((picture) => picture.toString('base64'))).size,
        entries.length,
        `${field} artwork is shared`
      );
    }
  });

  it('keeps the older form as a movie whose videos name other titles', async () => {
    const [preview] = await line.catalog('collections', 'movie/older-collections');
    assert.equal(preview.type, 'movie');
    assert.equal(preview.collection, undefined);
    const meta = await line.meta('collections', 'movie', preview.id);
    assert.equal(meta.collection, undefined);
    assert.deepEqual(
      meta.videos?.map((video) => video.id),
      ['dodo:the-last-cartographer', 'dodo:neon-monsoon', 'dodo:zero-point-choir']
    );
  });

  it('opens every direct item and source catalog', async () => {
    for (const path of [
      'movie/local-reels',
      'series/local-series',
      'movie/local-2010s',
      'movie/local-2020s',
    ]) {
      const [type] = path.split('/');
      for (const entry of await line.catalog('collections', path))
        assert.equal((await line.meta('collections', type, entry.id)).id, entry.id);
    }
    const answer = await line.json<CatalogResponse>(
      'collections',
      '/catalog/collection/shelves/genre=None.json'
    );
    assert.equal(answer.metas.length, 5);
  });
});

describe('extended scalar fields', () => {
  it('sends provider IDs and episode ratings as text and numbers', async () => {
    const mainFilm = await line.meta('main', 'movie', 'dodo:the-last-cartographer');
    const overlapFilm = await line.meta('overlap', 'movie', 'dodo:the-last-cartographer');
    assert.equal(typeof mainFilm.ids?.imdb, 'string');
    assert.equal(typeof mainFilm.ids?.tmdb, 'number');
    assert.equal(overlapFilm.ids?.tmdb, String(mainFilm.ids?.tmdb));
    assert.equal(overlapFilm.ids?.trakt, Number(mainFilm.ids?.trakt));

    const mainSeries = await line.meta('main', 'series', 'dodo:moth-season');
    const overlapSeries = await line.meta('overlap', 'series', 'dodo:moth-season');
    assert.equal(typeof mainSeries.videos?.[0].ids?.tvdb, 'number');
    assert.equal(typeof mainSeries.videos?.[0].rating, 'string');
    assert.equal(typeof overlapSeries.videos?.[0].ids?.tvdb, 'string');
    assert.equal(typeof overlapSeries.videos?.[0].rating, 'number');
  });

  it('sends channel IDs and channel numbers in both scalar forms', async () => {
    const channels = await line.catalog('live', 'tv/channels');
    assert.ok(channels.some((channel) => typeof channel.channelNumber === 'string'));
    assert.ok(channels.some((channel) => typeof channel.channelNumber === 'number'));
    assert.ok(channels.every((channel) => channel.ids));
    const detail: MetaDetail = await line.meta('live', 'tv', 'dodo:tv:kestrel-one');
    assert.equal(detail.channelNumber, channels[0].channelNumber);
    assert.deepEqual(detail.ids, channels[0].ids);
  });
});
