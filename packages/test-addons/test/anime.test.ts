import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { MetaVideo } from '../src/protocol';
import { IMDB, RAMEN_PLACEHOLDER_TIME, RAMEN_PLACEHOLDERS, RAMEN_REAL } from '../src/world/anime';
import { withLineUp } from './helpers';

const line = withLineUp(['main', 'anime', 'streams'], 19000);
const main = async (id: string): Promise<MetaVideo[]> =>
  (await line.meta('main', 'series', id)).videos ?? [];
const block = async (id: string): Promise<MetaVideo[]> =>
  (await line.meta('anime', 'series', `dodoanime:${id}`)).videos ?? [];
const regular = (videos: MetaVideo[]) => videos.filter((video) => video.season);

/** The episode in `main` that a video of a block names, found by ID, season and episode. */
const partner = async (video: MetaVideo): Promise<MetaVideo | undefined> =>
  (await main(video.imdb_id ?? '')).find(
    (one) => one.season === video.imdbSeason && one.episode === video.imdbEpisode
  );

describe('anime', () => {
  it('uses IDs that cannot be real', async () => {
    for (const id of Object.values(IMDB)) assert.match(id, /^tt99999\d{5}$/);
    for (const one of await line.catalog('anime', 'anime/hoshi-popular'))
      assert.match(one.id, /^dodoanime:\d+$/);
  });

  it('a: one show with four seasons is several titles that all start at episode 1', async () => {
    const show = await main(IMDB.lantern);
    assert.deepEqual([...new Set(regular(show).map((one) => one.season))], [1, 2, 3, 4]);
    const absolute: number[] = [];
    for (const id of ['101', '102', '104', '105', '106']) {
      const videos = await block(id);
      assert.deepEqual(
        videos.map((one) => one.episode),
        videos.map((_, i) => i + 1)
      );
      assert.ok(videos.every((one) => one.season === 1 && one.imdb_id === IMDB.lantern));
      for (const video of videos) {
        const other = await partner(video);
        assert.equal(other?.title, video.title);
        assert.equal(other?.released, video.released);
      }
      absolute.push(...videos.flatMap((one) => one.absoluteEpisode ?? []));
    }
    assert.deepEqual(
      absolute,
      regular(show).map((_, i) => i + 1)
    );
    // The second half of season 3 starts at 1 and means episode 11.
    const [first] = await block('105');
    assert.deepEqual([first.episode, first.imdbSeason, first.imdbEpisode], [1, 3, 11]);
  });

  it('has a special as a title of its own and a recap inside a season', async () => {
    const [inn] = await block('103');
    assert.deepEqual([inn.imdbSeason, inn.imdbEpisode, inn.absoluteEpisode], [0, 1, undefined]);
    const second = await block('102');
    assert.equal(second.length, 13);
    assert.deepEqual([second[6].imdbSeason, second[6].imdbEpisode], [0, 2]);
    assert.deepEqual([second[7].episode, second[7].imdbEpisode], [8, 7]);
  });

  it('b: one long season stands against two, in both directions', async () => {
    assert.deepEqual(
      (await main(IMDB.cloud)).map((one) => `${one.season}:${one.episode}`),
      Array.from({ length: 24 }, (_, i) => `1:${i + 1}`)
    );
    assert.deepEqual([(await block('201')).length, (await block('202')).length], [12, 12]);
    assert.deepEqual([...new Set((await main(IMDB.signal)).map((one) => one.season))], [1, 2]);
    const long = await block('301');
    assert.equal(long.length, 26);
    assert.deepEqual([long[13].episode, long[13].imdbSeason, long[13].imdbEpisode], [14, 2, 1]);
  });

  it('c: more than 1,000 episodes end in 200 empty entries with one release time', async () => {
    const videos = await block('401');
    const empty = videos.slice(RAMEN_REAL);
    assert.ok(RAMEN_REAL > 1000);
    assert.equal(empty.length, RAMEN_PLACEHOLDERS);
    assert.equal(RAMEN_PLACEHOLDERS, 200);
    assert.ok(
      empty.every(
        (one) =>
          one.title === `Episode ${one.episode}` &&
          one.released === RAMEN_PLACEHOLDER_TIME &&
          !one.thumbnail
      )
    );
    assert.ok(videos.slice(0, RAMEN_REAL).every((one) => !/^Episode \d+$/.test(one.title)));
    const known = new Set((await main(IMDB.ramen)).map((one) => `${one.season}:${one.episode}`));
    assert.equal(known.size, RAMEN_REAL);
    assert.ok(
      videos.slice(0, RAMEN_REAL).every((one) => known.has(`${one.imdbSeason}:${one.imdbEpisode}`))
    );
    assert.ok(empty.every((one) => !known.has(`${one.imdbSeason}:${one.imdbEpisode}`)));
    assert.deepEqual(
      await line.streams('streams', 'series', `dodoanime:401:${RAMEN_REAL + 1}`),
      []
    );
    assert.ok((await line.streams('streams', 'series', `dodoanime:401:${RAMEN_REAL}`)).length > 5);
  });

  it('e: one block claims a title that its episodes contradict', async () => {
    const title = await line.meta('anime', 'series', 'dodoanime:202');
    assert.equal(title.imdb_id, IMDB.cloudWinter);
    assert.ok(title.videos?.every((one) => one.imdb_id === IMDB.cloud));
    // Both exist in `main`, so neither can be thrown out as unknown.
    assert.deepEqual(
      (await main(IMDB.cloudWinter)).map((one) => one.released),
      (await main(IMDB.cloud)).slice(12).map((one) => one.released)
    );
    const others = (await line.catalog('anime', 'anime/hoshi-popular')).filter(
      (one) => one.id !== 'dodoanime:202'
    );
    for (const { id } of others) {
      const meta = await line.meta('anime', 'series', id);
      assert.ok(
        meta.videos?.every((one) => one.imdb_id === meta.imdb_id),
        id
      );
    }
  });

  it('f: episodes in main carry a number of TheTVDB, each only once', async () => {
    const numbers = (await Promise.all(Object.values(IMDB).map(main)))
      .flat()
      .map((one) => one.tvdb_id);
    assert.ok(numbers.every((one) => typeof one === 'number' && one > 990_000_000));
    assert.equal(new Set(numbers).size, numbers.length);
  });

  it('names what came before and after', async () => {
    const { links } = await line.meta('anime', 'series', 'dodoanime:104');
    assert.deepEqual(
      links?.map((link) => [link.category, link.url]),
      [
        ['Franchise', 'stremio:///detail/series/dodoanime:102'],
        ['Franchise', 'stremio:///detail/series/dodoanime:105'],
      ]
    );
  });
});

for (const [how, offset] of [
  ['complete', 20000],
  ['partial', 21000],
] as const) {
  describe(`d: renumbered, ${how}`, () => {
    const later = withLineUp(['main'], offset, { renumber: how });
    it('turns two seasons into one long season', async () => {
      const [before, after] = [
        await main(IMDB.kettle),
        (await later.meta('main', 'series', IMDB.kettle)).videos ?? [],
      ];
      assert.deepEqual(
        before.map((one) => one.season),
        [...Array(12).fill(1), ...Array(12).fill(2)]
      );
      assert.deepEqual(
        after.map((one) => `${one.season}:${one.episode}`),
        Array.from({ length: 24 }, (_, i) => `1:${i + 1}`)
      );
      const dates = new Set(after.map((one) => one.released));
      if (how === 'complete') {
        assert.deepEqual(
          after.map((one) => one.tvdb_id),
          before.map((one) => one.tvdb_id)
        );
        assert.equal(dates.size, 24);
      } else {
        assert.ok(after.every((one) => one.tvdb_id === undefined));
        assert.equal(dates.size, 23);
      }
      assert.ok((await later.streams('main', 'series', `${IMDB.kettle}:1:20`)).length > 0);
      // Nothing else moves.
      assert.deepEqual(
        (await later.meta('main', 'series', IMDB.lantern)).videos?.map((one) => one.id),
        (await main(IMDB.lantern)).map((one) => one.id)
      );
    });
  });
}
