#!/usr/bin/env node
// Draws the pictures in media/ again, with everything that takes. Needs a Mac with ffmpeg and Python 3.12 or newer.
//
// pnpm pictures            all pictures
// pnpm pictures home ...   only the named ones, see media/scripts/compose.py

import { execFileSync, spawn } from 'node:child_process';
import { createServer } from 'node:net';
import path from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { fileURLToPath } from 'node:url';

const ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const KIT = path.join(ROOT, 'build/media-kit');
const PYTHON_ENVIRONMENT = path.join(ROOT, 'build/media-kit-python');
const PYTHON = path.join(PYTHON_ENVIRONMENT, 'bin/python3');
// The add-ons main and live, whose addresses the desktop test knows.
const PORTS = [8770, 8780];
// The day the invented titles are shown on, so that the pictures do not change with the date.
const NOW = '2027-01-15T08:00:00Z';

const say = (text) => void process.stdout.write(`\n== ${text}\n`);

const run = (command, args, options = {}) =>
  execFileSync(command, args, { cwd: ROOT, stdio: 'inherit', ...options });

const isFree = (port) =>
  new Promise((resolve) => {
    const server = createServer();
    server.once('error', () => resolve(false));
    server.listen(port, '127.0.0.1', () => server.close(() => resolve(true)));
  });

const answers = async (port) => {
  for (let attempt = 0; attempt < 120; attempt++) {
    const response = await fetch(`http://localhost:${port}/manifest.json`).catch(() => null);
    if (response?.ok) return;
    await sleep(1000);
  }
  throw new Error(`The test add-on on port ${port} does not answer.`);
};

const draw = async (names) => {
  if (process.platform !== 'darwin')
    throw new Error('The pictures use fonts of macOS: run this on a Mac.');
  try {
    execFileSync('ffmpeg', ['-version'], { stdio: 'ignore' });
  } catch {
    throw new Error('ffmpeg is missing: brew install ffmpeg');
  }
  for (const port of PORTS) {
    if (!(await isFree(port))) {
      throw new Error(
        `Port ${port} is in use, probably by "pnpm test-addons". Stop it and run this again.`
      );
    }
  }

  say('Installing what is needed');
  run('pnpm', ['install', '--frozen-lockfile']);
  run('python3', [
    '-c',
    'import sys; sys.exit(None if sys.version_info >= (3, 12) else "Python 3.12 or newer is needed.")',
  ]);
  run('python3', ['-m', 'venv', PYTHON_ENVIRONMENT]);
  run(PYTHON, ['-m', 'pip', 'install', '--quiet', '-r', 'media/scripts/requirements.txt']);

  say('Starting the test add-ons');
  // A group of its own, so that stopping it also stops what pnpm has started.
  const addons = spawn('pnpm', ['test-addons', '--only', 'main,live', '--now', NOW, '--quiet'], {
    cwd: ROOT,
    detached: true,
    stdio: ['ignore', 'ignore', 'inherit'],
  });
  // Ctrl+C ends the step that runs; the add-ons are then stopped below.
  process.on('SIGINT', () => {});
  try {
    for (const port of PORTS) await answers(port);

    say('Drawing the artwork and the screens');
    run('pnpm', ['exec', 'tsx', 'scripts/media-kit-artwork.ts', path.join(KIT, 'artwork')], {
      cwd: path.join(ROOT, 'packages/test-addons'),
    });
    // --rerun: Gradle does not know the folder of the pictures and would otherwise skip the test.
    run('./gradlew', [':shared:desktopTest', '--tests', '*MediaKitCapture*', '--rerun'], {
      env: { ...process.env, DODO_MEDIA_KIT: KIT },
    });

    say('Putting the pictures together');
    run(PYTHON, ['media/scripts/compose.py', KIT, ...names]);
  } finally {
    process.kill(-addons.pid);
  }
  say('Done. Look at what changed in media/ before you commit it.');
};

try {
  await draw(process.argv.slice(2));
} catch (error) {
  process.stderr.write(`\n${error.message}\n`);
  process.exitCode = 1;
}
