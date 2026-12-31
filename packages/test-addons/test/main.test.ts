import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { videoHash } from '../src/addons/sample';
import { PORTS } from '../src/cast';
import { AddonCatalogResponse, SubtitleResponse } from '../src/protocol';
import { films } from '../src/world/films';
import { series } from '../src/world/series';
import { withLineUp } from './helpers';

const OFFSET = 15000;
const NOW = '2026-12-22T12:00:00.000Z';
const line = withLineUp(['main', 'overlap', 'streams'], OFFSET, {
  clockOffset: Date.parse(NOW) - Date.now(),
});

describe('main', () => {
  it('has the promised amount of titles', () => {
    assert.ok(films.length >= 30);
    assert.ok(series.length >= 12);
    assert.ok(series.some((entry) => entry.episodes.length > 1000));
    assert.ok(series.some((entry) => entry.episodes.some((episode) => episode.season === 0)));
  });

  it('pages, searches and filters', async () => {
    const [first, second] = [
      await line.catalog('main', 'movie/films'),
      await line.catalog('main', 'movie/films/skip=20'),
    ];
    assert.equal(first.length, 20);
    assert.equal(first.length + second.length, films.length + 1);
    assert.deepEqual(await line.catalog('main', 'movie/films/skip=400'), []);
    assert.deepEqual(
      (await line.catalog('main', 'movie/films/search=neon%20monsoon')).map((one) => one.id),
      ['dodo:neon-monsoon']
    );
    assert.deepEqual(
      (await line.catalog('main', 'movie/films/search=%E7%81%AF%E5%8F%B0')).map((one) => one.id),
      ['dodo:todaimori']
    );
    assert.deepEqual(await line.catalog('main', 'movie/films/search=nothing%20like%20this'), []);
    const horror = await line.catalog('main', 'movie/films/genre=Horror');
    assert.ok(horror.length > 2 && horror.every((one) => one.genres?.includes('Horror')));
    assert.deepEqual(await line.catalog('main', 'movie/by-genre'), []);
    assert.ok((await line.catalog('main', 'movie/people/search=Marcus%20Obuya')).length === 2);
  });

  it('lists similar titles for a film and for a series, without the title itself', async () => {
    const { catalogs } = await line.manifest('main');
    const similar = catalogs.filter((one) => one.extra?.some((extra) => extra.name === 'similar'));
    assert.deepEqual(
      similar.map((one) => [one.type, one.idPrefixes]),
      [
        ['movie', ['dodo:']],
        ['series', ['dodo:']],
      ]
    );
    for (const [type, id] of [
      ['movie', 'dodo:neon-monsoon'],
      ['series', 'dodo:moth-season'],
    ]) {
      const found = await line.catalog('main', `${type}/similar/similar=${encodeURIComponent(id)}`);
      assert.equal(found.length, 3);
      assert.ok(found.every((one) => one.type === type && one.id !== id));
    }
    assert.deepEqual(await line.catalog('main', 'movie/similar'), []);
  });

  it('sends moving posters: two that play, a missing one and one that is too large', async () => {
    const films = await line.catalog('main', 'movie/films');
    const rest = await line.catalog('main', 'movie/films/skip=20');
    const moving = new Map(
      [...films, ...rest].flatMap((one) =>
        one.animatedPoster ? [[one.id.split(':')[1], one.animatedPoster]] : []
      )
    );
    assert.equal(moving.size, 4);
    for (const [slug, type] of [
      ['neon-monsoon', 'image/webp'],
      ['the-last-cartographer', 'image/gif'],
    ]) {
      const answer = await fetch(moving.get(slug)!);
      assert.equal(answer.headers.get('content-type'), type);
      assert.ok((await answer.arrayBuffer()).byteLength < 2_000_000, slug);
    }
    assert.equal((await fetch(moving.get('a-quiet-orbit')!)).status, 404);
    const large = await fetch(moving.get('the-glass-mountaineer')!);
    assert.equal(large.headers.get('content-length'), null);
    assert.ok((await large.arrayBuffer()).byteLength > 8_000_000);
  });

  it('sends posters of seasons, one series in each of the two places', async () => {
    const salt = await line.meta('main', 'series', 'dodo:salt-and-static');
    const moth = await line.meta('main', 'series', 'dodo:moth-season');
    const posters = [
      ...Object.values(salt.app_extras?.seasonPosters ?? {}),
      ...(moth.seasons ?? []).flatMap((season) => season.poster ?? []),
    ];
    assert.equal(posters.length, 4);
    for (const poster of posters) assert.equal((await fetch(poster)).status, 200, poster);
  });

  it('sends every field of a film', async () => {
    const film = await line.meta('main', 'movie', 'dodo:the-last-cartographer');
    for (const key of [
      'name',
      'poster',
      'background',
      'logo',
      'description',
      'genres',
      'imdbRating',
      'releaseInfo',
      'released',
      'runtime',
      'director',
      'cast',
      'country',
      'language',
      'awards',
      'website',
      'links',
      'trailerStreams',
    ] as const)
      assert.ok(film[key], key);
    assert.equal(film.behaviorHints?.defaultVideoId, film.id);
    assert.deepEqual(
      new Set(film.links?.map((link) => link.category)),
      new Set(['imdb', 'share', 'Genres', 'Cast', 'Directors', 'similar'])
    );
    const genre = film.links?.find((link) => link.category === 'Genres');
    assert.ok(genre?.url.includes(encodeURIComponent(line.at('main', '/manifest.json'))));
  });

  it('has a title with nothing but a name, and titles in other shapes', async () => {
    assert.deepEqual(
      Object.keys((await line.catalog('main', 'movie/curious')).at(-1) ?? {}).sort(),
      ['id', 'name', 'type']
    );
    assert.ok(
      (await line.catalog('main', 'movie/wide')).every((one) => one.posterShape === 'landscape')
    );
    assert.ok((await line.catalog('main', 'tv/tv')).every((one) => one.posterShape === 'square'));
  });

  it('answers with cache times and 404 for unknown titles', async () => {
    const answer = await fetch(line.at('main', '/catalog/movie/featured.json'));
    assert.equal(
      answer.headers.get('cache-control'),
      'max-age=3600, stale-while-revalidate=14400, stale-if-error=604800, public'
    );
    assert.equal((await fetch(line.at('main', '/meta/movie/dodo:unknown.json'))).status, 404);
  });

  it('has no streams for what is not out yet', async () => {
    assert.ok((await line.streams('main', 'series', 'dodo:salt-and-static:3:3')).length > 2);
    for (const id of ['dodo:salt-and-static:3:4', 'dodo:salt-and-static:3:10'])
      for (const role of ['main', 'streams'] as const)
        assert.deepEqual(await line.streams(role, 'series', id), []);
    assert.deepEqual(await line.streams('main', 'movie', 'dodo:the-comet-tailor'), []);
  });

  it('follows its settings', async () => {
    const settings = `/${encodeURIComponent(JSON.stringify({ page: '5', calm: 'on', quality: '480p', nickname: 'Ada' }))}`;
    const { metas } = await line.json<{ metas: { genres?: string[] }[] }>(
      'main',
      `${settings}/catalog/movie/films/genre=Horror.json`
    );
    assert.deepEqual(metas, []);
    assert.equal(
      (
        await line.json<{ metas: unknown[] }>(
          'main',
          `${settings}/catalog/movie/films/genre=Drama.json`
        )
      ).metas.length,
      5
    );
    const { streams } = await line.json<{ streams: { description?: string; url?: string }[] }>(
      'main',
      `${settings}/stream/movie/dodo:o.json`
    );
    assert.ok(streams[0].description?.includes('Ada'));
    assert.ok(streams.every((one) => !one.url?.includes('720p')));
    assert.equal((await line.manifest('main')).behaviorHints?.configurable, true);
    assert.equal((await line.manifest('main', settings)).behaviorHints?.configurable, undefined);
    const page = await (await fetch(line.at('main', '/configure'))).text();
    for (const key of ['nickname', 'page', 'secret', 'calm', 'quality'])
      assert.ok(page.includes(`name="${key}"`), key);
  });

  it('lists the other add-ons under the address the device used', async () => {
    const { addons } = await line.json<AddonCatalogResponse>(
      'main',
      '/addon_catalog/movie/cast.json'
    );
    assert.equal(addons.length, Object.keys(PORTS).length - 1);
    assert.equal(addons[0].transportUrl, line.at('overlap', '/manifest.json'));
  });

  it('puts the subtitle that matches the file first', async () => {
    const sample = (await line.streams('main', 'movie', 'dodo:o')).find(
      (one) => one.behaviorHints?.videoHash
    );
    const bytes = Buffer.from(await (await fetch(sample?.url ?? '')).arrayBuffer());
    assert.equal(bytes.length, sample?.behaviorHints?.videoSize);
    assert.equal(videoHash(bytes), sample?.behaviorHints?.videoHash);
    const path = '/subtitles/movie/dodo:o';
    const matched = await line.json<SubtitleResponse>(
      'main',
      `${path}/videoHash=${sample?.behaviorHints?.videoHash}&videoSize=${bytes.length}.json`
    );
    assert.equal(matched.subtitles[0].id, 'exact-eng');
    const { subtitles } = await line.json<SubtitleResponse>('main', `${path}.json`);
    assert.equal(subtitles[0].id, 'eng');
    for (const { url } of subtitles) {
      const text = Buffer.from(await (await fetch(url)).arrayBuffer());
      assert.match(
        text.toString('latin1').slice(0, 60),
        url.includes('.vtt') ? /^WEBVTT\n\n1\n00:00:01\.000 --> / : /^1\n00:00:01,000 --> /
      );
      const isUtf8 = text.equals(Buffer.from(text.toString('utf8')));
      assert.equal(isUtf8, !url.includes('latin1'), url);
    }
  });
});

describe('overlap', () => {
  it('has the IDs of main with other names, other pictures and gaps', async () => {
    const theirs = await line.catalog('overlap', 'movie/films');
    const mine = new Map(
      (await Promise.all([0, 20].map((skip) => line.catalog('main', `movie/films/skip=${skip}`))))
        .flat()
        .map((one) => [one.id, one])
    );
    assert.equal(theirs.length, 10);
    for (const one of theirs) {
      const other = mine.get(one.id);
      assert.ok(other, one.id);
      assert.notEqual(one.name, other.name);
      assert.notEqual(one.poster, other.poster);
      assert.equal(one.background, undefined);
      assert.equal(one.logo, undefined);
    }
    assert.ok(theirs.some((one) => !one.releaseInfo) && theirs.some((one) => !one.description));
  });

  it('counts episodes in its own way', async () => {
    const [mine, theirs] = [
      await line.meta('main', 'series', 'dodo:moth-season'),
      await line.meta('overlap', 'series', 'dodo:moth-season'),
    ];
    assert.deepEqual(new Set(mine.videos?.map((one) => one.season)), new Set([1, 2]));
    assert.deepEqual(
      theirs.videos?.map((one) => one.season),
      Array(12).fill(1)
    );
    assert.deepEqual(
      theirs.videos?.map((one) => one.released),
      mine.videos?.map((one) => one.released)
    );
  });
});
