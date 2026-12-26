import { join } from 'node:path';

import { ASSETS } from '../assets';
import { subjectOf } from '../world/subjects';
import {
  audioSegment,
  clipFile,
  HEIGHTS,
  lengthOf,
  liveSegment,
  SEGMENT,
  TIME_BASE,
  trailerFile,
  videoSegment,
} from './clips';
import { languageOf, languages, subtitleText } from './languages';

export type Answer =
  | { file: string }
  | { text: string | Buffer; type: string; cache?: string }
  | { redirect: string }
  /** `silent`: never answers. `cut`: sends half of the file and hangs up. */
  | { odd: 'silent' }
  | { odd: 'cut'; file: string }
  /** One endless file, sent as fast as it is on air. `lastsMs`: then the server hangs up. */
  | { odd: 'line'; segment: (sequence: number) => Promise<string>; lastsMs?: number };

const HLS = 'application/vnd.apple.mpegurl';
const PER_DAY = 86400 / SEGMENT;
const LIVE_WINDOW = 6;
/** Ten minutes. */
const LONG_WINDOW = 94;
const BREAKS_AFTER = 45_000;
const BANDWIDTH: Record<number, number> = { 360: 500_000, 720: 1_300_000, 1080: 2_600_000 };
/** Sound tracks and text tracks of the HLS streams. */
export const HLS_SOUND = ['eng', 'deu', 'spa'];
export const HLS_TEXT = ['eng', 'deu', 'jpn'];

const master = (): string =>
  [
    '#EXTM3U',
    '#EXT-X-VERSION:6',
    '#EXT-X-INDEPENDENT-SEGMENTS',
    ...HLS_SOUND.map((code, i) => {
      const language = languageOf(code);
      return `#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="sound",NAME="${language?.name}",LANGUAGE="${language?.short}",DEFAULT=${i ? 'NO' : 'YES'},AUTOSELECT=YES,CHANNELS="2",URI="audio-${code}.m3u8"`;
    }),
    ...HLS_TEXT.map((code) => {
      const language = languageOf(code);
      return `#EXT-X-MEDIA:TYPE=SUBTITLES,GROUP-ID="text",NAME="${language?.name}",LANGUAGE="${language?.short}",DEFAULT=NO,AUTOSELECT=YES,FORCED=NO,URI="text-${code}.m3u8"`;
    }),
    ...HEIGHTS.flatMap((height) => [
      `#EXT-X-STREAM-INF:BANDWIDTH=${BANDWIDTH[height]},RESOLUTION=${(height * 16) / 9}x${height},FRAME-RATE=25.000,CODECS="avc1.42c0${height === 1080 ? '28' : '1f'},mp4a.40.2",AUDIO="sound",SUBTITLES="text"`,
      `${height}p.m3u8`,
    ]),
    '',
  ].join('\n');

const playlist = (seconds: number, folder: string): string => {
  const count = Math.round(seconds / SEGMENT);
  const parts = Array.from(
    { length: count },
    (_, i) => `#EXTINF:${SEGMENT.toFixed(3)},\n${folder}/${String(i).padStart(5, '0')}.ts`
  );
  return `#EXTM3U\n#EXT-X-VERSION:6\n#EXT-X-TARGETDURATION:7\n#EXT-X-MEDIA-SEQUENCE:0\n#EXT-X-PLAYLIST-TYPE:VOD\n#EXT-X-INDEPENDENT-SEGMENTS\n${parts.join('\n')}\n#EXT-X-ENDLIST\n`;
};

/** The newest segment that is finished. */
export const newestSegment = (now: number): number => Math.floor(now / (SEGMENT * 1000)) - 1;

/** The last finished segments, six of them unless told otherwise. The list depends on the clock alone, so a restart changes nothing. */
export const livePlaylist = (now: number, window = LIVE_WINDOW): string => {
  const first = newestSegment(now) + 1 - window;
  const lines = Array.from({ length: window }, (_, i) => {
    const sequence = first + i;
    // At midnight the time stamps start again.
    const cut = i > 0 && sequence % PER_DAY === 0 ? '#EXT-X-DISCONTINUITY\n' : '';
    return `${cut}#EXT-X-PROGRAM-DATE-TIME:${new Date(sequence * SEGMENT * 1000).toISOString()}\n#EXTINF:${SEGMENT.toFixed(3)},\nlive/${sequence}.ts`;
  });
  return `#EXTM3U\n#EXT-X-VERSION:6\n#EXT-X-TARGETDURATION:7\n#EXT-X-MEDIA-SEQUENCE:${first}\n#EXT-X-DISCONTINUITY-SEQUENCE:${Math.floor((first - 1) / PER_DAY)}\n${lines.join('\n')}\n`;
};

/** A header the `streams` add-on asks the player to send. Without it the server answers 403. */
export const PASS = { name: 'X-Harbour-Pass', value: 'lantern-row-7' };

/** As careless programs write SRT: old line ends, no empty lines, no hours, points, tags and an unfinished end. */
const damaged = (text: string): string =>
  text
    .replace(/\n\n/g, '\n')
    .replace(/00:(\d\d:\d\d),(\d{3})/g, '$1.$2')
    .replace(/^\[/gm, '{\\an8}<i>[')
    .replace(/$/, '\n9999\n00:99')
    .replace(/\n/g, '\r\n');

/** `media/<video id>/…`, `subs/<video id>/<language>.<srt|vtt>` and the odd cases below `odd/`. */
export const mediaAnswer = async (path: string[], now: number): Promise<Answer | undefined> => {
  const [area, id, name, part] = path;
  if (area === 'odd') {
    if (id === 'silent') return { odd: 'silent' };
    if (id === 'page.mp4')
      return {
        text: '<!doctype html><title>Sign in</title><h1>Please sign in to the hotel network</h1>',
        type: 'text/html; charset=utf-8',
      };
    if (id === 'moved')
      return { redirect: `/${['media', ...path.slice(2)].map(encodeURIComponent).join('/')}` };
    if (id === 'cut.mp4') return { odd: 'cut', file: join(ASSETS, 'media', 'skerry-signal.mp4') };
    return undefined;
  }
  const subject = id ? subjectOf(id) : undefined;
  if (!subject || !name || path.length > 4) return undefined;
  const seconds = lengthOf(subject);

  if (area === 'subs') {
    const match = /^([a-z]{3})(-latin1|-utf16|-damaged)?\.(srt|vtt)$/.exec(name);
    const language = match && languageOf(match[1]);
    if (!match || !language) return undefined;
    const format = match[3] === 'srt' ? 'srt' : 'vtt';
    const text = subtitleText(language, seconds, format);
    if (match[2] === '-damaged') return { text: damaged(text), type: 'application/x-subrip' };
    if (match[2] === '-utf16')
      return { text: Buffer.from(`\uFEFF${text}`, 'utf16le'), type: 'application/x-subrip' };
    if (match[2])
      return {
        text: Buffer.from(text.replaceAll('–', '-'), 'latin1'),
        type: 'application/x-subrip',
      };
    return format === 'srt'
      ? { text, type: 'application/x-subrip; charset=utf-8' }
      : { text: `WEBVTT\n\n${text}`, type: 'text/vtt; charset=utf-8' };
  }
  if (area !== 'media') return undefined;

  if (subject.live) {
    if (name === 'live.m3u8') return { text: livePlaylist(now), type: HLS, cache: 'no-cache' };
    if (name === 'long.m3u8')
      return { text: livePlaylist(now, LONG_WINDOW), type: HLS, cache: 'no-cache' };
    if (name === 'line.ts' || name === 'breaks.ts')
      return {
        odd: 'line',
        segment: (one) => liveSegment(subject, one),
        ...(name === 'breaks.ts' && { lastsMs: BREAKS_AFTER }),
      };
    const sequence = /^(\d{1,12})\.ts$/.exec(part ?? '');
    const newest = newestSegment(now);
    if (name !== 'live' || !sequence) return undefined;
    const wanted = Number(sequence[1]);
    return wanted <= newest && wanted > newest - LONG_WINDOW - 6
      ? { file: await liveSegment(subject, wanted) }
      : undefined;
  }

  const height = HEIGHTS.find((one) => name === `${one}p` || name === `${one}p.m3u8`);
  const track = /^(audio|text)-([a-z]{3})(\.m3u8|\.vtt)?$/.exec(name);
  const language = track ? languageOf(track[2]) : undefined;
  const index = /^(\d{5})\.ts$/.exec(part ?? '');
  if (index) {
    const wanted = Number(index[1]);
    if (wanted >= Math.round(seconds / SEGMENT)) return undefined;
    if (height && name === `${height}p`)
      return { file: await videoSegment(subject, height, wanted) };
    return language && name === `audio-${language.code}`
      ? { file: await audioSegment(language, wanted) }
      : undefined;
  }
  if (part) return undefined;
  if (name === 'master.m3u8') return { text: master(), type: HLS };
  if (height && name.endsWith('.m3u8')) return { text: playlist(seconds, `${height}p`), type: HLS };
  if (language && track?.[1] === 'audio' && track[3] === '.m3u8')
    return { text: playlist(seconds, `audio-${language.code}`), type: HLS };
  if (language && track?.[1] === 'text' && track[3] === '.m3u8')
    return {
      text: `#EXTM3U\n#EXT-X-VERSION:6\n#EXT-X-TARGETDURATION:${Math.ceil(seconds)}\n#EXT-X-MEDIA-SEQUENCE:0\n#EXT-X-PLAYLIST-TYPE:VOD\n#EXTINF:${seconds.toFixed(3)},\ntext-${language.code}.vtt\n#EXT-X-ENDLIST\n`,
      type: HLS,
    };
  if (language && track?.[1] === 'text' && track[3] === '.vtt')
    return {
      text: `WEBVTT\nX-TIMESTAMP-MAP=MPEGTS:${TIME_BASE * 90000},LOCAL:00:00:00.000\n\n${subtitleText(language, seconds, 'vtt')}`,
      type: 'text/vtt; charset=utf-8',
    };
  if (name === 'trailer.mp4') {
    const file = trailerFile(subject);
    return file && { file: await file };
  }
  const file = clipFile(subject, name);
  return file && { file: await file };
};

export const SUBTITLE_LANGUAGES = languages.map((language) => language.code);
