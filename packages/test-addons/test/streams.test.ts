import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { PASS } from '../src/media/routes';
import { SubtitleResponse } from '../src/protocol';
import { withLineUp } from './helpers';

const line = withLineUp(['streams'], 16000, {
  clockOffset: Date.parse('2026-12-22T12:00:00Z') - Date.now(),
});
const episode = (n: number) => line.streams('streams', 'series', `dodo:night-bus-diner:3:${n}`);

describe('streams', () => {
  it('offers streams and subtitles and nothing else', async () => {
    const manifest = await line.manifest('streams');
    assert.deepEqual(manifest.catalogs, []);
    assert.equal((await fetch(line.at('streams', '/meta/movie/dodo:o.json'))).status, 404);
  });

  it('keeps the group from episode to episode', async () => {
    const groups = async (n: number) =>
      (await episode(n)).map((one) => one.behaviorHints?.bingeGroup);
    assert.deepEqual(await groups(1), await groups(2));
    assert.ok((await groups(1)).filter(Boolean).length >= 8);
  });

  it('covers the ways to name a source and the hints', async () => {
    const all = await episode(1);
    for (const key of [
      'url',
      'infoHash',
      'externalUrl',
      'title',
      'description',
      'subtitles',
    ] as const)
      assert.ok(
        all.some((one) => one[key]),
        key
      );
    for (const key of [
      'bingeGroup',
      'proxyHeaders',
      'notWebReady',
      'filename',
      'videoHash',
      'videoSize',
      'countryWhitelist',
    ] as const)
      assert.ok(
        all.some((one) => one.behaviorHints?.[key]),
        key
      );
    assert.match(all.find((one) => one.infoHash)?.infoHash ?? '', /^0{40}$/);
    assert.match(all[0].behaviorHints?.filename ?? '', /^Night Bus Diner S03E01 /);
    // The SDK docs: request headers need `notWebReady`.
    for (const one of all)
      if (one.behaviorHints?.proxyHeaders) assert.equal(one.behaviorHints.notWebReady, true);
  });

  it('says of some streams what extended add-ons say', async () => {
    const hints = (await episode(1)).flatMap((one) => one.behaviorHints ?? []);
    const values = (key: 'service' | 'cached' | 'indexer') =>
      new Set(hints.map((one) => one[key]).filter((value) => value !== undefined));
    assert.deepEqual(values('service'), new Set(['Kelp', 'Harbour']));
    assert.deepEqual(values('cached'), new Set([true, false]));
    assert.equal(values('indexer').size, 2);
    const dated = hints.filter((one) => one.publishDate);
    assert.equal(dated.length, 3);
    for (const one of dated) assert.ok((one.duration ?? 0) > 0);
  });

  it('has dozens of subtitles, and files in bad shape', async () => {
    const { subtitles } = await line.json<SubtitleResponse>(
      'streams',
      '/subtitles/series/dodo:night-bus-diner:3:1.json'
    );
    assert.ok(subtitles.length > 50);
    assert.equal(new Set(subtitles.map((one) => one.id)).size, subtitles.length);
    const read = async (id: string) => {
      const url = subtitles.find((one) => one.id === id)?.url ?? '';
      return Buffer.from(await (await fetch(url)).arrayBuffer());
    };
    const damaged = (await read('damaged')).toString('utf8');
    assert.match(
      damaged,
      /^1\r\n00:01\.000 --> 00:04\.(799|800)\r\n\{\\an8\}<i>\[de 0:00:01\] .+\r\n2\r\n00:06/
    );
    assert.ok(damaged.endsWith('\r\n00:99'));
    const wide = await read('utf16');
    assert.deepEqual([...wide.subarray(0, 4)], [0xff, 0xfe, 0x31, 0]);
  });

  it('really checks the headers it asks for', async () => {
    const guarded = (await episode(1)).find(
      (one) => one.behaviorHints?.proxyHeaders && one.url?.endsWith('master.m3u8')
    );
    const headers = guarded?.behaviorHints?.proxyHeaders?.request ?? {};
    assert.equal(headers[PASS.name], PASS.value);
    assert.equal((await fetch(guarded?.url ?? '')).status, 403);
    assert.equal(
      (await fetch(guarded?.url ?? '', { headers: { [PASS.name]: 'wrong' } })).status,
      403
    );
    const playlist = await fetch(guarded?.url ?? '', { headers });
    assert.equal(playlist.status, 200);
    // The addresses inside are relative, so the segments are guarded as well.
    assert.doesNotMatch(await playlist.text(), /http/);
    assert.equal((await fetch(new URL('720p.m3u8', guarded?.url))).status, 403);
  });

  it('serves parts of a file', async () => {
    const url = line.at('streams', '/assets/media/skerry-signal.mp4');
    const whole = Buffer.from(await (await fetch(url)).arrayBuffer());
    const part = async (range: string) => fetch(url, { headers: { Range: range } });
    const middle = await part('bytes=1000-1999');
    assert.equal(middle.status, 206);
    assert.equal(middle.headers.get('content-range'), `bytes 1000-1999/${whole.length}`);
    assert.ok(Buffer.from(await middle.arrayBuffer()).equals(whole.subarray(1000, 2000)));
    assert.ok(
      Buffer.from(await (await part('bytes=-10')).arrayBuffer()).equals(whole.subarray(-10))
    );
    assert.equal((await (await part(`bytes=${whole.length - 5}-`)).arrayBuffer()).byteLength, 5);
    assert.equal((await part(`bytes=${whole.length}-`)).status, 416);
    const head = await fetch(url, { method: 'HEAD' });
    assert.equal(Number(head.headers.get('content-length')), whole.length);
  });

  it('has the bad links it describes', async () => {
    const all = await line.streams('streams', 'movie', 'dodo:o');
    const find = (text: string) => all.find((one) => one.description?.includes(text))?.url ?? '';
    assert.equal((await fetch(find('404'))).status, 404);
    assert.match((await fetch(find('web page'))).headers.get('content-type') ?? '', /^text\/html/);
    assert.equal((await fetch(find('403'))).status, 403);
    await assert.rejects(fetch(find('Silent'), { signal: AbortSignal.timeout(300) }), {
      name: 'TimeoutError',
    });
    await assert.rejects(fetch(find('Breaks off')).then((answer) => answer.arrayBuffer()));
    const moved = await fetch(find('redirect'), { redirect: 'manual' });
    assert.equal(moved.status, 302);
    assert.equal(
      decodeURIComponent(moved.headers.get('location') ?? ''),
      '/media/dodo:o/clip-480p.mp4'
    );
  });

  it('stays inside its folders', async () => {
    for (const path of [
      '/assets/..%2f..%2fpackage.json',
      '/assets/%2e%2e%2fpackage.json',
      '/media/..%2f..%2fx/clip-480p.mp4',
      '/media/dodo:o/..%2fpackage.json',
      '/assets/',
    ])
      assert.equal((await fetch(line.at('streams', path))).status, 404, path);
    assert.equal((await fetch(line.at('streams', '/%E0%A4%A'))).status, 400);
    assert.equal(
      (await fetch(line.at('streams', '/manifest.json'), { method: 'POST' })).status,
      405
    );
  });
});
