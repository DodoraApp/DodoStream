import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { SURVIVORS } from '../src/addons/broken';
import { DEFAULTS } from '../src/cast';
import { CatalogResponse, MetaDetail, MetaPreview } from '../src/protocol';
import { withLineUp } from './helpers';

const SLOW = 600;
const line = withLineUp(['slow', 'flaky', 'down', 'broken', 'twin-a', 'twin-b', 'large'], 17000, {
  slowMs: SLOW,
});

describe('slow', () => {
  it('installs at once and answers right after the delay', async () => {
    assert.equal(DEFAULTS.slowMs, 8000);
    let started = performance.now();
    await line.manifest('slow');
    assert.ok(performance.now() - started < SLOW / 2);
    for (const path of [
      '/catalog/movie/slow-row.json',
      '/meta/movie/dodo:todaimori.json',
      '/stream/movie/dodo:todaimori.json',
    ]) {
      started = performance.now();
      await line.json('slow', path);
      assert.ok(performance.now() - started >= SLOW - 5, path);
    }
  });
});

describe('flaky', () => {
  it('fails twice for each address in a fixed order, then works', async () => {
    assert.equal((await fetch(line.at('flaky', '/manifest.json'))).status, 200);
    for (const path of ['/catalog/movie/flaky-row.json', '/stream/movie/dodo:dust-derby.json']) {
      const answers = [];
      for (let i = 0; i < 5; i += 1) answers.push(await fetch(line.at('flaky', path)));
      assert.deepEqual(
        answers.map((one) => one.status),
        [500, 429, 200, 200, 200]
      );
      assert.deepEqual(
        answers.map((one) => one.headers.get('retry-after')),
        [null, '2', null, null, null]
      );
    }
  });
});

describe('down', () => {
  it('can be installed and then never answers', async () => {
    await line.manifest('down');
    for (const path of ['/catalog/movie/down-row.json', '/stream/movie/dodo:o.json'])
      await assert.rejects(fetch(line.at('down', path), { signal: AbortSignal.timeout(400) }), {
        name: 'TimeoutError',
      });
  });
});

describe('down with a cut connection', () => {
  const cut = withLineUp(['down'], 18000, { down: 'reset' });
  it('hangs up at once', async () => {
    await cut.manifest('down');
    await assert.rejects(fetch(cut.at('down', '/catalog/movie/down-row.json')), /fetch failed/);
  });
});

describe('broken', () => {
  const text = async (id: string) =>
    (await fetch(line.at('broken', `/catalog/movie/${id}.json`))).text();

  it('mixes good titles with broken ones', async () => {
    const { metas } = await line.json<{ metas: unknown[] }>('broken', '/catalog/movie/mixed.json');
    const usable = metas.filter((one): one is MetaPreview => {
      if (typeof one !== 'object' || one === null) return false;
      const { id, type, name } = one as Record<string, unknown>;
      return typeof id === 'string' && typeof type === 'string' && typeof name === 'string';
    });
    assert.ok(metas.length - usable.length >= 7);
    assert.deepEqual([...new Set(usable.map((one) => one.id))], SURVIVORS);
    assert.equal(usable.length, SURVIVORS.length + 1);
  });

  it('sends answers that are no answers', async () => {
    for (const id of ['not-json', 'cut-off', 'empty', 'web-page'])
      assert.throws(() => JSON.parse(id), id);
    for (const id of ['not-json', 'cut-off', 'empty', 'web-page']) {
      const body = await text(id);
      assert.throws(() => JSON.parse(body), SyntaxError, id);
    }
    assert.equal(await text('null-root'), 'null');
    assert.equal(
      Array.isArray((JSON.parse(await text('wrong-root')) as CatalogResponse).metas),
      false
    );
  });

  it('breaks episodes, streams and subtitles in the same way', async () => {
    const { meta } = await line.json<{ meta: MetaDetail }>(
      'broken',
      '/meta/series/dodobroken:series.json'
    );
    assert.equal(meta.videos?.length, 6);
    assert.ok(meta.videos?.some((one) => one === null));
    assert.deepEqual(await line.json('broken', '/meta/movie/dodo:neon-monsoon.json'), {
      meta: null,
    });
    const { streams } = await line.json<{ streams: ({ url?: unknown } | null)[] }>(
      'broken',
      '/stream/movie/dodo:o.json'
    );
    assert.equal(
      streams.filter((one) => typeof one?.url === 'string' && URL.canParse(one.url)).length,
      2
    );
    const { subtitles } = await line.json<{ subtitles: { url?: string; lang?: string }[] }>(
      'broken',
      '/subtitles/movie/dodo:o.json'
    );
    assert.equal(subtitles.filter((one) => one.url && one.lang).length, 2);
  });
});

describe('twins', () => {
  const setting = (value: object) => `/${encodeURIComponent(JSON.stringify(value))}`;
  it('are one manifest at two addresses, and the settings make the difference', async () => {
    const [a, b] = [await line.manifest('twin-a'), await line.manifest('twin-b')];
    assert.equal(a.id, b.id);
    assert.equal(a.behaviorHints?.configurationRequired, true);
    const [family, thriller] = [
      setting({ genre: 'Family' }),
      setting({ genre: 'Thriller', quality: '480p' }),
    ];
    assert.equal(
      (await line.manifest('twin-a', family)).behaviorHints?.configurationRequired,
      undefined
    );
    const names = async (role: 'twin-a' | 'twin-b', path: string) =>
      (await line.json<CatalogResponse>(role, `${path}/catalog/movie/twin.json`)).metas;
    const [left, right] = [await names('twin-a', family), await names('twin-b', thriller)];
    assert.ok(left.length > 2 && left.every((one) => one.genres?.includes('Family')));
    assert.ok(right.length > 2 && right.every((one) => one.genres?.includes('Thriller')));
    assert.deepEqual(await names('twin-a', ''), []);
  });
});

describe('large', () => {
  it('has 20 catalogs with 1,000 titles each, all different', async () => {
    const { catalogs } = await line.manifest('large');
    assert.equal(catalogs.length, 20);
    const ids = new Set<string>();
    for (const { type, id } of catalogs) {
      const names = new Set<string>();
      for (let skip = 0; ; skip += 100) {
        const page = await line.catalog('large', `${type}/${id}${skip ? `/skip=${skip}` : ''}`);
        if (!page.length) break;
        assert.equal(page.length, 100);
        for (const one of page) {
          ids.add(one.id);
          names.add(one.name);
        }
      }
      assert.equal(names.size, 1000, id);
    }
    assert.equal(ids.size, 20_000);
  });

  it('draws a poster of its own for each title', async () => {
    const [one, two] = await line.catalog('large', 'movie/stack-0');
    const bytes = await Promise.all(
      [one, two, one].map(async ({ poster }) =>
        Buffer.from(await (await fetch(poster ?? '')).arrayBuffer())
      )
    );
    assert.equal(bytes[0].subarray(0, 2).toString('hex'), 'ffd8');
    assert.ok(!bytes[0].equals(bytes[1]));
    assert.ok(bytes[0].equals(bytes[2]));
    assert.equal((await line.meta('large', 'series', 'dodolarge:3:999')).videos?.length, 6);
    assert.equal((await fetch(line.at('large', '/meta/movie/dodolarge:0:1000.json'))).status, 404);
  });
});
