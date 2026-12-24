/** Draws every picture into `assets/`. An argument limits the run to paths that contain it. */
import { mkdir, readdir, rm, stat, writeFile } from 'node:fs/promises';
import { dirname, join } from 'node:path';

import { assetJobs, ASSETS } from '../src/assets';

const only = process.argv[2];
const jobs = assetJobs();
const wanted = jobs.filter((job) => !only || job.file.includes(only));
const queue = [...wanted];
const worker = async (): Promise<void> => {
  for (let job = queue.shift(); job; job = queue.shift()) {
    const target = join(ASSETS, job.file);
    await mkdir(dirname(target), { recursive: true });
    await writeFile(target, await job.render());
  }
};
await Promise.all(Array.from({ length: 6 }, worker));

const known = new Set(jobs.map((job) => job.file));
let bytes = 0;
for (const entry of await readdir(ASSETS, { recursive: true, withFileTypes: true })) {
  if (!entry.isFile()) continue;
  const path = join(entry.parentPath, entry.name);
  const name = path.slice(ASSETS.length + 1);
  // The sample clip belongs to `pnpm media --sample`.
  if (name.startsWith('media')) continue;
  if (known.has(name)) bytes += (await stat(path)).size;
  else await rm(path);
}
process.stdout.write(
  `${wanted.length} pictures drawn, ${known.size} in all, ${(bytes / 1e6).toFixed(1)} MB\n`
);
