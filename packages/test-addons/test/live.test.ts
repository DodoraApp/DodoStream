import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { livePlaylist } from '../src/media/routes';
import { CatalogResponse, MetaVideo } from '../src/protocol';
import { withLineUp } from './helpers';

const DAY = '2026-12-24';
const line = withLineUp(['live'], 22000, {
  clockOffset: Date.parse(`${DAY}T20:15:00Z`) - Date.now(),
});
const programmeIsWhole = (videos: MetaVideo[]): number => {
  let gaps = 0;
  videos.forEach((video, i) => {
    assert.ok((video.startTime ?? '') < (video.endTime ?? ''), video.id);
    assert.match(video.id, /^dodo:tv:[a-z0-9-]+:epg:\d{4}-/);
    const next = videos[i + 1];
    if (!next) return;
    assert.ok((video.endTime ?? '') <= (next.startTime ?? ''), 'programmes overlap');
    if (video.endTime !== next.startTime) gaps += 1;
  });
  return gaps;
};

describe('live', () => {
  it('has channels with, without and with holes in the programme', async () => {
    assert.equal((await line.manifest('live')).behaviorHints?.epgProvider, true);
    const kestrel = await line.meta('live', 'tv', 'dodo:tv:kestrel-one');
    assert.equal(programmeIsWhole(kestrel.videos ?? []), 0);
    assert.equal(kestrel.behaviorHints?.isLive, true);
    assert.equal(kestrel.behaviorHints?.defaultVideoId, kestrel.id);
    const now = `${DAY}T20:15:00.000Z`;
    assert.equal(
      kestrel.videos?.filter((one) => (one.startTime ?? '') <= now && now < (one.endTime ?? ''))
        .length,
      1
    );
    assert.equal(
      programmeIsWhole((await line.meta('live', 'tv', 'dodo:tv:cog-kids')).videos ?? []),
      3
    );
    for (const id of ['moss', 'harbour-cam'])
      assert.equal((await line.meta('live', 'tv', `dodo:tv:${id}`)).videos, undefined);
    assert.equal(
      (await line.meta('live', 'tv', 'dodo:tv:midnight-matinee')).behaviorHints?.isLive,
      false
    );
  });

  it('answers for one day, page by page until nothing is left', async () => {
    const seen: string[] = [];
    for (let skip = 0; ;) {
      const { metas, metasDetailed = [] } = await line.json<CatalogResponse>(
        'live',
        `/catalog/tv/channels/date=${DAY}${skip ? `&skip=${skip}` : ''}.json`
      );
      assert.deepEqual(metas, []);
      if (!metasDetailed.length) break;
      for (const one of metasDetailed) {
        seen.push(one.id);
        assert.ok(
          one.videos?.length && one.videos.every((video) => video.startTime?.startsWith(DAY))
        );
      }
      skip += metasDetailed.length;
    }
    assert.equal(seen.length, 7);
    assert.equal(
      (await fetch(line.at('live', `/catalog/tv/channels/date=${DAY}.json`))).headers.get(
        'cache-control'
      ),
      'max-age=300, stale-while-revalidate=1800, stale-if-error=604800, public'
    );
    assert.deepEqual(
      (await line.json<CatalogResponse>('live', '/catalog/tv/channels/date=soon.json'))
        .metasDetailed,
      []
    );
  });

  it('moves the window of the stream with the clock', async () => {
    const [channel] = await line.streams('live', 'tv', 'dodo:tv:kestrel-one');
    const text = await (await fetch(channel.url ?? '')).text();
    assert.equal(text.match(/#EXTINF/g)?.length, 6);
    assert.doesNotMatch(text, /ENDLIST/);
    const first = (list: string) => Number(/MEDIA-SEQUENCE:(\d+)/.exec(list)?.[1]);
    const at = Date.parse(`${DAY}T20:15:00Z`);
    assert.equal(first(livePlaylist(at + 6400)), first(livePlaylist(at)) + 1);
    assert.equal(livePlaylist(at), livePlaylist(at));
  });

  it('marks midnight, where the time stamps start again', () => {
    const midnight = Date.parse('2026-12-25T00:00:00Z');
    const counter = (list: string) => Number(/DISCONTINUITY-SEQUENCE:(\d+)/.exec(list)?.[1]);
    const cuts = (list: string) => list.match(/#EXT-X-DISCONTINUITY$/gm)?.length ?? 0;
    const [before, during, after] = [-1, 3, 8].map((n) => livePlaylist(midnight + n * 6400));
    assert.deepEqual([before, during, after].map(cuts), [0, 1, 0]);
    // The counter rises once the mark has left the list.
    assert.deepEqual([counter(during) - counter(before), counter(after) - counter(before)], [0, 1]);
  });

  it('has a window of ten minutes beside the short one', async () => {
    const list = await (await fetch(line.at('live', '/media/dodo:tv:moss/long.m3u8'))).text();
    assert.equal(list.match(/#EXTINF/g)?.length, 94);
  });

  it('sends one endless file without saying how long it is', async () => {
    const answer = await fetch(line.at('live', '/media/dodo:tv:moss/line.ts'));
    assert.equal(answer.headers.get('content-length'), null);
    assert.equal(answer.headers.get('accept-ranges'), null);
    const reader = answer.body?.getReader();
    const first = await reader?.read();
    // Every packet of a transport stream begins with this byte.
    assert.equal(first?.value?.[0], 0x47);
    await reader?.cancel();
  });

  it('does not make segments from outside the window', async () => {
    for (const number of ['1', '999999999999'])
      assert.equal(
        (await fetch(line.at('live', `/media/dodo:tv:kestrel-one/live/${number}.ts`))).status,
        404
      );
  });
});
