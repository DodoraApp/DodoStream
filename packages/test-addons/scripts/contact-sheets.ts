/** Lays the finished pictures out at the size of TV cards: `tsx scripts/contact-sheets.ts <folder>`. */
import { mkdir, readdir } from 'node:fs/promises';
import { join } from 'node:path';

import sharp from 'sharp';

import { ASSETS } from '../src/assets';

const target = process.argv[2];
if (!target) throw new Error('Name a folder for the sheets');
await mkdir(target, { recursive: true });

const sheet = async (
  name: string,
  files: string[],
  [width, height]: [number, number],
  columns: number,
  background = '#101216'
): Promise<void> => {
  const gap = 14;
  const cells = await Promise.all(
    files.map(async (file, i) => ({
      input: await sharp(join(ASSETS, file))
        .resize(width, height, { fit: 'contain', background: '#00000000' })
        .png()
        .toBuffer(),
      left: gap + (i % columns) * (width + gap),
      top: gap + Math.floor(i / columns) * (height + gap),
    }))
  );
  await sharp({
    create: {
      width: gap + columns * (width + gap),
      height: gap + Math.ceil(files.length / columns) * (height + gap),
      channels: 3,
      background,
    },
  })
    .composite(cells)
    .jpeg({ quality: 84 })
    .toFile(join(target, `${name}.jpg`));
};

const inFolder = async (folder: string, ending = ''): Promise<string[]> =>
  (await readdir(join(ASSETS, folder)))
    .filter((file) => file.endsWith(ending))
    .sort()
    .map((file) => `${folder}/${file}`);

const channels = await inFolder('channel', '.jpg');
await sheet('posters', await inFolder('poster'), [180, 270], 10);
await sheet('backdrops', await inFolder('backdrop'), [384, 216], 5);
await sheet('logos', await inFolder('logo'), [300, 130], 6, '#2a3140');
await sheet(
  'stills',
  (await inFolder('still')).filter((_, i) => i % 3 === 0),
  [256, 144],
  8
);
await sheet('second-editions', await inFolder('second'), [180, 270], 10);
await sheet('landscape', await inFolder('landscape'), [320, 180], 4);
await sheet(
  'channels',
  channels.filter((file) => !file.includes('-wide')),
  [180, 180],
  6
);
