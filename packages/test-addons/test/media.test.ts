import assert from 'node:assert/strict';
import { execFile, spawnSync } from 'node:child_process';
import { describe, it } from 'node:test';
import { promisify } from 'node:util';

import { subjectOf } from '../src/world/subjects';
import { withLineUp } from './helpers';

const run = promisify(execFile);
const line = withLineUp(['main'], 23000);
const skip = spawnSync('ffmpeg', ['-version']).error ? 'ffmpeg is not installed' : false;
const base = '/media/dodo:the-last-cartographer';
const text = async (path: string) => (await fetch(line.at('main', path))).text();

interface Probe {
  streams: {
    codec_type: string;
    codec_name: string;
    start_time: string;
    duration: string;
    nb_read_packets: string;
    tags?: { language?: string };
  }[];
  chapters: { tags: { title: string } }[];
}
const probe = async (path: string): Promise<Probe> => {
  const { stdout } = await run('ffprobe', [
    '-v',
    'error',
    '-count_packets',
    '-show_streams',
    '-show_chapters',
    '-of',
    'json',
    line.at('main', path),
  ]);
  return JSON.parse(stdout) as Probe;
};

describe('playlists', () => {
  it('describe a film of full length in three sizes, with sound and text in several languages', async () => {
    const master = await text(`${base}/master.m3u8`);
    assert.deepEqual(master.match(/RESOLUTION=\d+x\d+/g), [
      'RESOLUTION=640x360',
      'RESOLUTION=1280x720',
      'RESOLUTION=1920x1080',
    ]);
    assert.equal(master.match(/TYPE=AUDIO/g)?.length, 3);
    assert.equal(master.match(/TYPE=SUBTITLES/g)?.length, 3);
    const uris = [...master.matchAll(/URI="([^"]+)"/g)]
      .map((one) => one[1])
      .concat(master.split('\n').filter((one) => /^\d+p\.m3u8$/.test(one)));
    assert.equal(uris.length, 9);
    for (const uri of uris) {
      const list = await text(`${base}/${uri}`);
      const seconds = [...list.matchAll(/#EXTINF:([\d.]+)/g)].reduce(
        (sum, one) => sum + Number(one[1]),
        0
      );
      assert.ok(
        Math.abs(seconds - (subjectOf('dodo:the-last-cartographer')?.minutes ?? 0) * 60) < 6.4,
        uri
      );
      assert.match(list, /#EXT-X-ENDLIST/);
    }
    assert.match(
      await text(`${base}/text-deu.vtt`),
      /^WEBVTT\nX-TIMESTAMP-MAP=MPEGTS:900000,LOCAL:00:00:00\.000\n/
    );
  });
});

describe('clips', { skip }, () => {
  it('fit together: neighbours have no gap in picture or sound, wherever one starts', async () => {
    for (const [track, packets] of [
      ['360p', 160],
      ['audio-spa', 300],
    ] as const) {
      const [one, two] = [
        (await probe(`${base}/${track}/00700.ts`)).streams[0],
        (await probe(`${base}/${track}/00701.ts`)).streams[0],
      ];
      assert.equal(Number(one.nb_read_packets), packets);
      assert.ok(Math.abs(Number(one.start_time) - (700 * 6.4 + 10)) < 0.001, track);
      assert.ok(Math.abs(Number(one.start_time) + 6.4 - Number(two.start_time)) < 0.001, track);
    }
    assert.equal((await fetch(line.at('main', `${base}/360p/99999.ts`))).status, 404);
  });

  it('give live streams picture and sound in one file', async () => {
    const list = await text('/media/dodo:tv:moss/live.m3u8');
    const { streams } = await probe(`/media/dodo:tv:moss/${/live\/\d+\.ts/.exec(list)?.[0]}`);
    assert.deepEqual(streams.map((one) => one.codec_name).sort(), ['aac', 'h264']);
  });

  it('have every promised track and the chapters', async () => {
    const { streams, chapters } = await probe(`${base}/clip-1080p.mkv`);
    const of = (kind: string) => streams.filter((one) => one.codec_type === kind);
    assert.deepEqual(
      of('audio').map((one) => [one.codec_name, one.tags?.language]),
      [
        ['aac', 'eng'],
        ['ac3', 'deu'],
        ['eac3', 'jpn'],
        ['opus', 'eng'],
        ['dts', 'fra'],
      ]
    );
    assert.deepEqual(
      of('subtitle').map((one) => one.tags?.language),
      ['eng', 'deu', 'spa', 'jpn', 'ara', 'fra']
    );
    assert.equal(of('subtitle').at(-1)?.codec_name, 'hdmv_pgs_subtitle');
    assert.deepEqual([chapters[0].tags.title, chapters.at(-1)?.tags.title], ['Intro', 'Credits']);
    assert.equal(chapters.length, 5);
  });

  it('carry styled subtitles with their font, packets of a disc and a damaged place', async () => {
    const styled = await probe(`${base}/clip-styled.mkv`);
    assert.deepEqual(
      styled.streams.map((one) => one.codec_name ?? one.codec_type),
      ['h264', 'aac', 'subrip', 'ass', 'attachment']
    );
    const bytes = async (name: string) =>
      Buffer.from(await (await fetch(line.at('main', `${base}/${name}`))).arrayBuffer());
    const disc = await bytes('clip-disc.m2ts');
    assert.deepEqual([disc[4], disc[4 + 192], disc[4 + 2 * 192]], [0x47, 0x47, 0x47]);
    const damaged = await bytes('clip-damaged.mkv');
    const middle = Math.floor(damaged.length / 2);
    assert.ok(damaged.subarray(middle, middle + 20_000).every((one) => one === 0));
  });

  it('make a trailer', async () => {
    const { streams } = await probe('/media/dodo:neon-monsoon/trailer.mp4');
    assert.ok(Math.abs(Number(streams[0].duration) - 24) < 0.1);
  });
});
