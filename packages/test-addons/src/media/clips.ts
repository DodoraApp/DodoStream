import { spawn } from 'node:child_process';
import { existsSync } from 'node:fs';
import { mkdir, open, readdir, rename, rm, writeFile } from 'node:fs/promises';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

import sharp from 'sharp';

import { compactLogo } from '../art/compose';
import { allArt } from '../art/gallery';
import { drawStill } from '../art/stills';
import { Subject } from '../world/subjects';
import { Language, languageOf, languages, subtitleText } from './languages';
import { pictureSubtitles } from './pgs';
import { digitStrip, Label, labelPlate } from './picture';
import { STYLED_FONT, styledSubtitles } from './styled';

/**
 * Clips are made when somebody asks for them and kept in `.media/`. Everything is built from
 * segments of 6.4 seconds: 160 pictures at 25 a second and exactly 300 AAC frames at 48 kHz, so
 * sound and picture fit without a gap. That lets a film of 134 minutes start at once and be
 * searched anywhere, although nothing of it exists beforehand.
 */
export const SEGMENT = 6.4;
const RATE = 25;
/** Time stamps start here, so nothing before the first segment becomes negative. */
export const TIME_BASE = 10;
/** Lengths of the files, chosen so that a file is ready before a player gives up waiting (8 s). */
export const CLIP_SECONDS = 28 * SEGMENT;
const HD_SECONDS = 14 * SEGMENT;
export const HEIGHTS = [360, 720, 1080] as const;

/** Segments end in .mpegts here, because tools take .ts for TypeScript. */
export const CACHE = fileURLToPath(new URL('../../.media', import.meta.url));
export class NoEncoder extends Error {}

const waiting: (() => void)[] = [];
let running = 0;
/** Number of ffmpeg processes at a time. */
const LIMIT = Number(process.env.TEST_ADDONS_FFMPEG) || 9;
const turn = async (): Promise<void> => {
  if (running >= LIMIT) await new Promise<void>((resolve) => waiting.push(resolve));
  else running += 1;
};
const done = (): void => {
  const next = waiting.shift();
  if (next) next();
  else running -= 1;
};

const ffmpeg = async (args: string[]): Promise<void> => {
  await turn();
  try {
    await new Promise<void>((resolve, reject) => {
      const child = spawn(
        'ffmpeg',
        ['-hide_banner', '-loglevel', 'error', '-nostdin', '-y', ...args],
        {
          stdio: ['ignore', 'ignore', 'pipe'],
        }
      );
      let errors = '';
      child.stderr.on('data', (chunk: Buffer) => (errors += chunk.toString()));
      child.on('error', () => reject(new NoEncoder('ffmpeg is not installed')));
      child.on('close', (code) =>
        code === 0 ? resolve() : reject(new Error(`ffmpeg: ${errors.slice(0, 1200)}`))
      );
    });
  } finally {
    done();
  }
};

/** Makes a file once, even when several requests want it at the same time. */
const inFlight = new Map<string, Promise<string>>();
const once = (file: string, make: (target: string) => Promise<void>): Promise<string> => {
  if (existsSync(file)) return Promise.resolve(file);
  const known = inFlight.get(file);
  if (known) return known;
  const work = (async () => {
    await mkdir(dirname(file), { recursive: true });
    const dot = file.lastIndexOf('.');
    const draft = `${file.slice(0, dot)}.${process.pid}.draft${file.slice(dot)}`;
    try {
      await make(draft);
      await rename(draft, file);
    } finally {
      await rm(draft, { force: true });
    }
    return file;
  })().finally(() => inFlight.delete(file));
  inFlight.set(file, work);
  return work;
};

const folderOf = (subject: Subject): string => join(CACHE, subject.id.replaceAll(':', '_'));

const strip = (cell: number): Promise<string> =>
  once(join(CACHE, `digits-${cell}.png`), async (file) => writeFile(file, await digitStrip(cell)));

const plate = (
  subject: Subject,
  name: string,
  height: number,
  variant: string
): Promise<string> => {
  const label: Label = { title: subject.title, episode: subject.episode, variant };
  return once(join(folderOf(subject), `label-${name}.png`), async (file) =>
    writeFile(file, await labelPlate(label, widthOf(height), height))
  );
};

const widthOf = (height: number): number => Math.round((height * 8) / 9) * 2;

interface Shot {
  subject: Subject;
  /** Names the set of files this segment belongs to. */
  name: string;
  variant: string;
  height: number;
  /** Position in seconds; for live streams the second of the day. */
  from: number;
  total: number;
  /** Number of segments in one go; files are made from longer pieces than streams. */
  segments?: number;
  /** Pictures per second, 25 unless given. */
  rate?: number;
  codec?: string[];
}

/** One segment of moving picture: slow pan, running clock, progress bar, a flash every second. */
const drawSegment = async (file: string, shot: Shot): Promise<void> => {
  const { height, from, rate = RATE } = shot;
  const frames = SEGMENT * rate;
  const width = widthOf(height);
  const cell = Math.round(height * 0.11);
  const t = `(t+${from})`;
  const even = (value: number) => Math.round(value / 2) * 2;
  const digits: [unit: number, modulo: number, x: number][] = [
    [36000, 10, 96],
    [3600, 10, 158],
    [600, 6, 282],
    [60, 10, 344],
    [10, 6, 468],
    [1, 10, 530],
    [0.1, 10, 654],
  ];
  const chain = [
    `[0:v]format=yuv420p,scale=${even(width * 1.2)}:${even(height * 1.2)},setsar=1,loop=-1:1,fps=${rate},crop=${width}:${height}:'(iw-ow)/2*(1+sin(${t}/6))':'(ih-oh)/2*(1+cos(${t}/8))'[pan]`,
    `[1:v]format=yuva420p,loop=-1:1,fps=${rate},split=${digits.length}${digits.map((_, i) => `[s${i}]`).join('')}`,
    ...digits.map(
      ([unit, modulo], i) =>
        `[s${i}]crop=${cell}:${cell}:0:'${cell}*mod(floor(${t}/${unit}+0.001)\\,${modulo})'[d${i}]`
    ),
    // Only the two places with text are blended, which halves the time for a segment.
    `[2:v]format=yuva420p,split[upper][lower]`,
    `[upper]crop=${even(width * 0.42)}:${even(height * 0.16)}:${even(width * 0.03)}:${even(height * 0.06)},loop=-1:1,fps=${rate}[clock]`,
    `[lower]crop=${width}:${even(height * 0.3)}:0:${even(height * 0.7)},loop=-1:1,fps=${rate}[names]`,
    `[pan][clock]overlay=${even(width * 0.03)}:${even(height * 0.06)}[c0]`,
    `[c0][names]overlay=0:${even(height * 0.7)}[v0]`,
    ...digits.map(
      ([, , x], i) =>
        `[v${i}][d${i}]overlay=${Math.round((x / 1920) * width - cell * 0.18)}:${Math.round(0.087 * height)}[v${i + 1}]`
    ),
    `color=c=0xffb35c:s=${width}x${Math.max(2, even(height / 108))}:r=${rate}[bar]`,
    `color=c=white:s=${even(height / 24)}x${even(height / 24)}:r=${rate}[flash]`,
    // The bar is pushed in from the left edge; the plate below it shows the rest of the track.
    `[v${digits.length}][bar]overlay=x='-w*(1-min(1\\,${t}/${shot.total}))':y=${Math.round((1012 / 1080) * height)}:eval=frame[w]`,
    `[w][flash]overlay=x=${Math.round(0.402 * width)}:y=${Math.round(0.117 * height)}:enable='lt(mod(${t}+0.001\\,1)\\,0.12)'[v]`,
  ];
  await ffmpeg([
    '-i',
    shot.subject.picture,
    '-i',
    await strip(cell),
    '-i',
    await plate(shot.subject, shot.name, height, shot.variant),
    '-filter_complex',
    chain.join(';'),
    '-map',
    '[v]',
    '-frames:v',
    String(frames * (shot.segments ?? 1)),
    ...(shot.codec ?? ['-c:v', 'libx264', '-preset', 'ultrafast', '-crf', '25']),
    '-bf',
    '0',
    '-g',
    String(frames),
    '-keyint_min',
    String(frames),
    '-sc_threshold',
    '0',
    '-threads',
    '1',
    '-filter_threads',
    '1',
    '-filter_complex_threads',
    '1',
    '-muxdelay',
    '0',
    '-muxpreload',
    '0',
    '-output_ts_offset',
    String(from + TIME_BASE),
    '-f',
    'mpegts',
    file,
  ]);
};

/**
 * One second of sound: the beeps of the language over a quiet drone. All pitches are whole numbers,
 * so the second can be repeated without a click, and beeps always fall on the full second.
 */
const second = (language: Language): Promise<string> =>
  once(join(CACHE, 'sound', `${language.code}.pcm`), async (file) => {
    const samples = new Int16Array(48000);
    for (let i = 0; i < samples.length; i += 1) {
      const t = i / samples.length;
      const wave = (pitch: number) => Math.sin(2 * Math.PI * pitch * t);
      const inBeep = t < language.beeps * 0.12 ? t % 0.12 : 1;
      const beep = inBeep < 0.07 ? Math.min(1, inBeep * 400, (0.07 - inBeep) * 400) : 0;
      const drone = wave(Math.round(language.pitch / 4)) * (0.8 + 0.2 * wave(2));
      samples[i] = Math.round((0.24 * beep * wave(language.pitch) + 0.03 * drone) * 32767);
    }
    await writeFile(file, Buffer.from(samples.buffer));
  });

/** Input that plays the sound endlessly, and the filter that starts it at a position. */
const soundInput = async (language: Language): Promise<string[]> => [
  '-stream_loop',
  '-1',
  '-f',
  's16le',
  '-ar',
  '48000',
  '-ac',
  '1',
  '-i',
  await second(language),
];

const FRAME = 1024 / 48000;
const drawSound = async (file: string, language: Language, from: number): Promise<void> => {
  const phase = (((from - FRAME) % 1) + 1) % 1;
  await ffmpeg([
    ...(await soundInput(language)),
    '-af',
    `atrim=start=${phase.toFixed(7)}:duration=${SEGMENT + 3 * FRAME},asetpts=PTS-STARTPTS`,
    '-ac',
    '2',
    '-c:a',
    'aac',
    '-b:a',
    '96k',
    // Drop the encoder's run-in and its tail; what stays are the 300 frames of this segment.
    '-bsf:a',
    "noise=drop='lt(n\\,2)+gte(n\\,302)'",
    '-muxdelay',
    '0',
    '-muxpreload',
    '0',
    '-output_ts_offset',
    String(from - FRAME + TIME_BASE),
    '-f',
    'mpegts',
    file,
  ]);
};

const number = (index: number): string => String(index).padStart(5, '0');
export const lengthOf = (subject: Subject): number =>
  Math.round((subject.minutes * 60) / SEGMENT) * SEGMENT;

export const videoSegment = (subject: Subject, height: number, index: number): Promise<string> =>
  once(join(folderOf(subject), `${height}p`, `${number(index)}.mpegts`), (file) =>
    drawSegment(file, {
      subject,
      name: `${height}p`,
      variant: `${height}p · HLS · ${Math.round(lengthOf(subject) / 60)} min`,
      height,
      from: index * SEGMENT,
      total: lengthOf(subject),
    })
  );

export const audioSegment = (language: Language, index: number): Promise<string> =>
  once(join(CACHE, 'sound', language.code, `${number(index)}.mpegts`), (file) =>
    drawSound(file, language, index * SEGMENT)
  );

/** A live segment carries the time of day; picture and sound sit in one file, as many senders do it. */
export const liveSegment = async (subject: Subject, sequence: number): Promise<string> => {
  const perDay = 86400 / SEGMENT;
  const from = (sequence % perDay) * SEGMENT;
  const folder = join(folderOf(subject), 'live');
  const file = await once(join(folder, `${sequence}.mpegts`), async (target) => {
    const picture = target.replace(/\.mpegts$/, '.v.mpegts');
    const sound = target.replace(/\.mpegts$/, '.a.mpegts');
    try {
      await Promise.all([
        drawSegment(picture, {
          subject,
          name: 'live',
          variant: 'LIVE · time of day in UTC',
          height: 720,
          from,
          total: 86400,
        }),
        drawSound(sound, languages[0], from),
      ]);
      await ffmpeg([
        '-copyts',
        '-i',
        picture,
        '-i',
        sound,
        '-map',
        '0:v',
        '-map',
        '1:a',
        '-c',
        'copy',
        '-muxdelay',
        '0',
        '-muxpreload',
        '0',
        '-f',
        'mpegts',
        target,
      ]);
    } finally {
      await Promise.all([rm(picture, { force: true }), rm(sound, { force: true })]);
    }
  });
  for (const old of await readdir(folder))
    if (/^\d+\.mpegts$/.test(old) && Number.parseInt(old, 10) < sequence - 60)
      await rm(join(folder, old), { force: true });
  return file;
};

/** An intro to skip and credits that lead to the next episode, with the story between them. */
const chapters = (seconds: number): string => {
  const parts: [name: string, from: number][] = [
    ['Intro', 0],
    ['The First Line', 0.2],
    ['High Water', 0.45],
    ['What the Map Left Out', 0.65],
    ['Credits', 0.83],
  ];
  const at = (i: number) => Math.round((parts[i]?.[1] ?? 1) * seconds * 1000);
  return `;FFMETADATA1\n${parts.map(([name], i) => `[CHAPTER]\nTIMEBASE=1/1000\nSTART=${at(i)}\nEND=${at(i + 1)}\ntitle=${name}\n`).join('')}`;
};

export interface FileKind {
  height: number;
  seconds: number;
  variant: string;
  /** Codec of the sound tracks in order. */
  sound: { language: string; codec: 'aac' | 'ac3' | 'eac3' | 'libopus' | 'dca'; title?: string }[];
  subtitles?: string[];
  /** Language of subtitles that are pictures, only in .mkv. */
  pictures?: string;
  chapters?: boolean;
  /** Subtitles with their own look and the font they ask for, only in .mkv. */
  styled?: boolean;
  /** Zeros in the middle of the file, where most readers give up. */
  damaged?: boolean;
  codec?: string[];
  rate?: number;
}

const HEVC = [
  '-c:v',
  'libx265',
  '-preset',
  'ultrafast',
  '-crf',
  '30',
  '-x265-params',
  'log-level=error:bframes=0',
  '-tag:v',
  'hvc1',
];

/** Every file the add-ons offer, by its name in the address. */
export const FILES: Record<string, FileKind> = {
  'clip-480p.mp4': {
    height: 480,
    seconds: CLIP_SECONDS,
    variant: '480p · MP4 · one track',
    sound: [{ language: 'eng', codec: 'aac' }],
  },
  'clip-720p.mp4': {
    height: 720,
    seconds: CLIP_SECONDS,
    variant: '720p · MP4 · one track',
    sound: [{ language: 'eng', codec: 'aac' }],
  },
  'clip-1080p.mp4': {
    height: 1080,
    seconds: HD_SECONDS,
    variant: '1080p · MP4 · two tracks, two text tracks',
    sound: [
      { language: 'eng', codec: 'aac' },
      { language: 'deu', codec: 'aac' },
    ],
    subtitles: ['eng', 'deu'],
  },
  'clip-1080p.mkv': {
    height: 1080,
    seconds: HD_SECONDS,
    variant: '1080p · MKV · five tracks, six subtitles, chapters',
    chapters: true,
    sound: [
      { language: 'eng', codec: 'aac' },
      { language: 'deu', codec: 'ac3' },
      { language: 'jpn', codec: 'eac3' },
      { language: 'eng', codec: 'libopus', title: 'Commentary by the director' },
      { language: 'fra', codec: 'dca' },
    ],
    subtitles: ['eng', 'deu', 'spa', 'jpn', 'ara'],
    pictures: 'fra',
  },
  'clip-styled.mkv': {
    height: 1080,
    seconds: HD_SECONDS,
    variant: '1080p · MKV · styled subtitles with a font',
    sound: [{ language: 'jpn', codec: 'aac' }],
    subtitles: ['eng'],
    styled: true,
  },
  // Packets as on a disc: four bytes longer than in other transport streams.
  'clip-disc.m2ts': {
    height: 720,
    seconds: CLIP_SECONDS,
    variant: '720p · M2TS · as on a disc',
    sound: [
      { language: 'eng', codec: 'ac3' },
      { language: 'deu', codec: 'ac3' },
    ],
  },
  'clip-damaged.mkv': {
    height: 720,
    seconds: CLIP_SECONDS,
    variant: '720p · MKV · damaged in the middle',
    sound: [
      { language: 'eng', codec: 'aac' },
      { language: 'deu', codec: 'aac' },
    ],
    subtitles: ['eng', 'deu'],
    damaged: true,
  },
  'clip-2160p-hevc.mp4': {
    height: 2160,
    seconds: 2 * SEGMENT,
    variant: '2160p · HEVC · 13 seconds',
    sound: [{ language: 'eng', codec: 'aac' }],
    codec: HEVC,
  },
  'full-360p.mp4': {
    height: 360,
    seconds: 0,
    rate: 5,
    variant: '360p · MP4 · full length',
    sound: [{ language: 'eng', codec: 'aac' }],
  },
  // The clip in the repository is a copy of this one, see scripts/generate-media.ts.
  'sample-360p.mp4': {
    height: 360,
    seconds: 4 * SEGMENT,
    variant: 'Test clip of 26 seconds · 360p · MP4',
    sound: [{ language: 'eng', codec: 'aac' }],
  },
  'notice.mp4': {
    height: 480,
    seconds: 2 * SEGMENT,
    variant: 'Not the film: a notice of 13 seconds',
    sound: [{ language: 'eng', codec: 'aac' }],
  },
};

export const clipFile = (subject: Subject, name: string): Promise<string> | undefined => {
  const kind = Object.hasOwn(FILES, name) ? FILES[name] : undefined;
  if (!kind) return undefined;
  const seconds = kind.seconds || lengthOf(subject);
  return once(join(folderOf(subject), name), async (file) => {
    const parts = join(folderOf(subject), `parts-${name}`);
    await mkdir(parts, { recursive: true });
    try {
      const count = Math.round(seconds / SEGMENT);
      // Few long pieces: starting ffmpeg costs more than a short piece of small picture.
      const size = Math.max(1, Math.min(40, Math.ceil(count / LIMIT)));
      const pieces = Array.from({ length: Math.ceil(count / size) }, (_, i) =>
        Math.min(size, count - i * size)
      );
      const files = pieces.map((_, i) => join(parts, `${number(i)}.mpegts`));
      await Promise.all(
        files.map((target, i) =>
          drawSegment(target, {
            subject,
            name,
            variant: kind.variant,
            height: kind.height,
            from: i * size * SEGMENT,
            segments: pieces[i],
            total: seconds,
            codec: kind.codec,
            rate: kind.rate,
          })
        )
      );
      const all = join(parts, 'all.txt');
      await writeFile(
        all,
        `ffconcat version 1.0\n${files.map((part, i) => `file '${part}'\nduration ${pieces[i] * SEGMENT}\n`).join('')}`
      );
      const inputs = ['-f', 'concat', '-safe', '0', '-i', all];
      const maps = ['-map', '0:v'];
      const options: string[] = [];
      for (const [i, { language, codec, title }] of kind.sound.entries()) {
        const spoken = languageOf(language) ?? languages[0];
        inputs.push('-t', String(seconds), ...(await soundInput(spoken)));
        maps.push('-map', `${i + 1}:a`);
        options.push(
          `-c:a:${i}`,
          codec,
          `-metadata:s:a:${i}`,
          `language=${spoken.code}`,
          `-metadata:s:a:${i}`,
          `title=${title ?? spoken.name}`,
          `-metadata:s:a:${i}`,
          `handler_name=${title ?? spoken.name}`,
          `-disposition:a:${i}`,
          title ? 'comment' : i === 0 ? 'default' : '0'
        );
      }
      const texts = kind.subtitles ?? [];
      for (const [i, code] of texts.entries()) {
        const language = languageOf(code) ?? languages[0];
        const text = join(parts, `${code}.srt`);
        await writeFile(text, subtitleText(language, seconds, 'srt'));
        inputs.push('-i', text);
        maps.push('-map', `${1 + kind.sound.length + i}:s`);
        options.push(
          `-metadata:s:s:${i}`,
          `language=${language.code}`,
          `-metadata:s:s:${i}`,
          `title=${language.name}`
        );
      }
      if (texts.length) options.push('-c:s', name.endsWith('.mkv') ? 'srt' : 'mov_text');
      if (kind.pictures) {
        const language = languageOf(kind.pictures) ?? languages[0];
        const pictures = join(parts, 'pictures.sup');
        await writeFile(pictures, await pictureSubtitles(language.lines, seconds));
        inputs.push('-i', pictures);
        maps.push('-map', `${1 + kind.sound.length + texts.length}:s`);
        options.push(
          `-c:s:${texts.length}`,
          'copy',
          `-metadata:s:s:${texts.length}`,
          `language=${language.code}`,
          `-metadata:s:s:${texts.length}`,
          `title=${language.name}`
        );
      }
      if (kind.styled) {
        const text = join(parts, 'styled.ass');
        await writeFile(text, styledSubtitles(seconds));
        inputs.push('-i', text);
        maps.push('-map', `${1 + kind.sound.length + texts.length}:s`);
        options.push(
          `-c:s:${texts.length}`,
          'copy',
          `-metadata:s:s:${texts.length}`,
          'language=eng',
          `-metadata:s:s:${texts.length}`,
          'title=English (styled)',
          '-attach',
          STYLED_FONT,
          '-metadata:s:t:0',
          'mimetype=font/ttf'
        );
      }
      if (kind.chapters) {
        const marks = join(parts, 'chapters.txt');
        await writeFile(marks, chapters(seconds));
        inputs.push('-i', marks);
        options.push('-map_chapters', String(inputs.filter((part) => part === '-i').length - 1));
      }
      await ffmpeg([
        ...inputs,
        ...maps,
        '-c:v',
        'copy',
        ...(kind.codec ? ['-tag:v', 'hvc1'] : []),
        '-ac',
        '2',
        '-ar',
        '48000',
        ...options,
        // DTS counts as an experiment in ffmpeg.
        '-strict',
        '-2',
        '-metadata',
        `title=${subject.title}`,
        '-t',
        String(seconds),
        ...(name.endsWith('.mp4') ? ['-movflags', '+faststart'] : []),
        file,
      ]);
      if (kind.damaged) {
        const video = await open(file, 'r+');
        try {
          const { size } = await video.stat();
          await video.write(Buffer.alloc(20_000), 0, 20_000, Math.floor(size / 2));
        } finally {
          await video.close();
        }
      }
    } finally {
      await rm(parts, { recursive: true, force: true });
    }
  });
};

/** A trailer of 24 seconds, cut from the scene, three episode pictures and the title on black. */
export const trailerFile = (subject: Subject): Promise<string> | undefined => {
  const art = subject.art && allArt[subject.art];
  if (!art || !subject.art) return undefined;
  const slug = subject.art;
  return once(join(CACHE, 'trailers', `${slug}.mp4`), async (file) => {
    const frame = (svg: string) =>
      sharp(Buffer.from(svg)).resize(1536, 864).jpeg({ quality: 88 }).toBuffer();
    const pictures = [
      await sharp(subject.picture).resize(1536, 864).jpeg({ quality: 88 }).toBuffer(),
      await frame(drawStill(slug, art, 2).svg()),
      await frame(drawStill(slug, art, 3).svg()),
      await frame(drawStill(slug, art, 4).svg()),
      await sharp({ create: { width: 1536, height: 864, channels: 3, background: '#050506' } })
        .composite([{ input: await compactLogo(art, 760, 330), gravity: 'centre' }])
        .jpeg({ quality: 92 })
        .toBuffer(),
    ];
    const names = pictures.map((_, i) => file.replace(/\.mp4$/, `.${i}.jpg`));
    try {
      await Promise.all(pictures.map((picture, i) => writeFile(names[i], picture)));
      const length = 4.8;
      const chain = names.map((_, i) => {
        const move =
          i === 4
            ? `'(iw-ow)/2':'(ih-oh)/2'`
            : i % 2
              ? `'(iw-ow)*t/${length}':'(ih-oh)/2'`
              : `'(iw-ow)*(1-t/${length})':'(ih-oh)*t/${length}'`;
        return `[${i}:v]loop=-1:1,fps=${RATE},trim=duration=${length},setsar=1,crop=1280:720:${move},fade=in:st=0:d=0.5,fade=out:st=${length - 0.5}:d=0.5[p${i}]`;
      });
      await ffmpeg([
        ...names.flatMap((name) => ['-i', name]),
        '-f',
        'lavfi',
        '-i',
        `aevalsrc=exprs='0.16*sin(2*PI*(110+4*floor(t/4.8)*7)*t)*(0.5+0.5*sin(t*2.6))+0.12*sin(2*PI*55*t)*exp(-6*mod(t\\,1.2))':s=48000:d=${5 * length}`,
        '-filter_complex',
        `${chain.join(';')};${names.map((_, i) => `[p${i}]`).join('')}concat=n=${names.length}:v=1,format=yuv420p[v]`,
        '-map',
        '[v]',
        '-map',
        `${names.length}:a`,
        '-c:v',
        'libx264',
        '-preset',
        'superfast',
        '-crf',
        '25',
        '-c:a',
        'aac',
        '-ac',
        '2',
        '-metadata',
        `title=${subject.title} – Trailer`,
        '-movflags',
        '+faststart',
        '-t',
        String(5 * length),
        file,
      ]);
    } finally {
      await Promise.all(names.map((name) => rm(name, { force: true })));
    }
  });
};
