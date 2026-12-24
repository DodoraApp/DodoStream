import { readFileSync, statSync } from 'node:fs';
import { join } from 'node:path';

import { ASSETS } from '../assets';
import { Stream } from '../protocol';

const FILE = join(ASSETS, 'media', 'skerry-signal.mp4');

/** Fingerprint of OpenSubtitles: size plus the first and last 64 KiB as 64-bit numbers. */
export const videoHash = (bytes: Buffer): string => {
  let sum = BigInt(bytes.length);
  for (const from of [0, bytes.length - 65536])
    for (let at = from; at < from + 65536; at += 8)
      sum = (sum + bytes.readBigUInt64LE(at)) & 0xffffffffffffffffn;
  return sum.toString(16).padStart(16, '0');
};

let hints: { videoHash: string; videoSize: number } | undefined;

/** The only clip in the repository. It plays without ffmpeg, and its size and fingerprint are true. */
export const sampleStream = (id: string): Stream => {
  hints ??= { videoHash: videoHash(readFileSync(FILE)), videoSize: statSync(FILE).size };
  return {
    name: 'Sample\n360p',
    description: 'Test clip of 26 seconds, always there',
    url: '{self}/assets/media/skerry-signal.mp4',
    behaviorHints: {
      ...hints,
      filename: `Skerry.Signal.${id.split(':')[1]}.360p.mp4`,
      bingeGroup: 'sample-360p',
    },
  };
};

/** Checked by hand on 2026-12-22: the videos exist and are published under CC BY by Blender. */
export const YOUTUBE = [
  { id: 'aqz-KE-bpKQ', credit: 'Big Buck Bunny, CC BY, Blender Foundation' },
  { id: 'eRsGyueVLvQ', credit: 'Sintel, CC BY, Blender Foundation' },
];
