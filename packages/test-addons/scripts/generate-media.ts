/**
 * Makes clips in advance, so nobody waits for the first start:
 *   media                       all files of The Last Cartographer
 *   media <video id>…           the same for other titles, e.g. dodo:salt-and-static:3:1
 *   media --sample              renews the one clip that is part of the repository
 */
import { copyFile, mkdir } from 'node:fs/promises';
import { dirname, join } from 'node:path';

import { ASSETS } from '../src/assets';
import { clipFile, FILES, trailerFile } from '../src/media/clips';
import { subjectOf } from '../src/world/subjects';

const args = process.argv.slice(2);
if (args[0] === '--sample') {
  const subject = subjectOf('dodo:salt-and-static');
  if (!subject) throw new Error('Salt & Static is missing');
  const target = join(ASSETS, 'media', 'skerry-signal.mp4');
  const made = await clipFile(
    { ...subject, id: 'sample', title: 'Skerry Signal' },
    'sample-360p.mp4'
  );
  if (!made) throw new Error('The sample is not described');
  await mkdir(dirname(target), { recursive: true });
  await copyFile(made, target);
  process.stdout.write(`${target}\n`);
} else {
  for (const id of args.length ? args : ['dodo:the-last-cartographer']) {
    const subject = subjectOf(id);
    if (!subject || subject.live) throw new Error(`Nothing to play under ${id}`);
    for (const name of Object.keys(FILES)) {
      const started = performance.now();
      const file = await clipFile(subject, name);
      process.stdout.write(`${((performance.now() - started) / 1000).toFixed(1)} s  ${file}\n`);
    }
    process.stdout.write(`${(await trailerFile(subject)) ?? 'no trailer'}\n`);
  }
}
