/* eslint-env node */
/* eslint-disable no-console -- command line script */
// Renders the sketches to PNG with a Chromium that is already on this machine, in a profile of its own.
// CHROME=<path to the binary> node render.mjs [name-filter]
// The artwork of the sample titles in the Dev channel comes from here as well: OUT=<folder> node render.mjs sample-
import { Buffer } from 'node:buffer';
import { spawn } from 'node:child_process';
import { existsSync, mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const out = process.env.OUT ?? resolve(here, '../../../build/evidence/hero');
const TV = [960, 540, 2],
  TABLET = [1280, 800, 1.5],
  PHONE = [412, 915, 2];
const shots = [
  ...['a', 'b', 'c'].flatMap((d) => [
    [`${d}-tv-hero`, ...TV],
    [`${d}-tv-card`, ...TV],
    [`${d}-tablet`, ...TABLET],
    [`${d}-phone`, ...PHONE],
  ]),
  ['a-tv-rows-continue', ...TV],
  ['a-tv-rows', ...TV],
  ['a-tv-trailer', ...TV],
  ['a-tv-poor-data', ...TV],
  ['a-tv-bright', ...TV],
  ['art', 1600, 1384, 1],
  // Overviews are made of the PNGs above, so they come last.
  ['a-overview', 1920, 1810, 1],
  ['b-overview', 1920, 1250, 1],
  ['c-overview', 1920, 1250, 1],
];
// Sample artwork: backdrops at 1280 x 720, posters at 360 x 540, title logos cut to their ink.
const SCENES = [
  ...['salt', 'carto', 'neon', 'moth', 'ferry', 'thunder', 'glasshouse', 'orchard', 'engine'],
  'kite',
];
const samples = [
  ...SCENES.flatMap((s) => [
    [`sample-backdrop-${s}`, 960, 540, 4 / 3],
    [`sample-poster-${s}`, 240, 360, 1.5],
    [`sample-logo-${s}`, 720, 720, 1],
  ]),
  ['sample-poster-account', 256, 384, 2],
];
const filter = process.argv[2] && new RegExp(process.argv[2]);
if (!process.env.CHROME || !existsSync(process.env.CHROME))
  throw new Error('Set CHROME to a Chromium binary.');
mkdirSync(out, { recursive: true });

const profile = mkdtempSync(join(process.env.TMP_PROFILE ?? tmpdir(), 'hero-profile-'));
const chrome = spawn(
  process.env.CHROME,
  [
    '--headless=new',
    `--user-data-dir=${profile}`,
    '--remote-debugging-port=0',
    '--allow-file-access-from-files',
    '--no-first-run',
    '--no-default-browser-check',
    '--disable-background-networking',
    '--hide-scrollbars',
    'about:blank',
  ],
  { stdio: ['ignore', 'ignore', 'pipe'] }
);
try {
  const url = await new Promise((ok, fail) => {
    let log = '';
    chrome.stderr.on('data', (d) => {
      log += d;
      const m = log.match(/ws:\/\/\S+/);
      if (m) ok(m[0]);
    });
    chrome.on('exit', () => fail(new Error(log)));
  });
  const socket = new WebSocket(url);
  await new Promise((ok) => (socket.onopen = ok));
  let id = 0;
  const waiting = new Map();
  socket.onmessage = ({ data }) => {
    const m = JSON.parse(data);
    if (waiting.has(m.id)) {
      waiting.get(m.id)(m);
      waiting.delete(m.id);
    }
  };
  const send = (method, params = {}, sessionId) =>
    new Promise((ok, fail) => {
      waiting.set(++id, (m) =>
        m.error ? fail(new Error(`${method}: ${m.error.message}`)) : ok(m.result)
      );
      socket.send(JSON.stringify({ id, method, params, sessionId }));
    });
  for (const [name, width, height, deviceScaleFactor] of [...shots, ...samples]) {
    if (filter ? !filter.test(name) : name.startsWith('sample-')) continue;
    const { targetId } = await send('Target.createTarget', { url: 'about:blank' });
    const { sessionId } = await send('Target.attachToTarget', { targetId, flatten: true });
    await send(
      'Emulation.setDeviceMetricsOverride',
      { width, height, deviceScaleFactor, mobile: false },
      sessionId
    );
    await send(
      'Page.navigate',
      { url: `file://${join(here, 'sketches.html')}?out=${encodeURIComponent(out)}#${name}` },
      sessionId
    );
    let state;
    do {
      await new Promise((ok) => setTimeout(ok, 150));
      state = (
        await send(
          'Runtime.evaluate',
          { expression: 'window.ready', returnByValue: true },
          sessionId
        )
      ).result.value;
    } while (!state);
    if (state !== true) throw new Error(`${name}: ${state}`);
    const problems = (
      await send(
        'Runtime.evaluate',
        { expression: 'JSON.stringify(window.problems)', returnByValue: true },
        sessionId
      )
    ).result.value;
    // A title logo is saved without its background and without empty space around it.
    const logo = name.startsWith('sample-logo-');
    if (logo)
      await send(
        'Emulation.setDefaultBackgroundColorOverride',
        { color: { r: 0, g: 0, b: 0, a: 0 } },
        sessionId
      );
    const clip = logo
      ? (
          await send(
            'Runtime.evaluate',
            { expression: 'logoClip()', returnByValue: true },
            sessionId
          )
        ).result.value
      : undefined;
    const { data } = await send('Page.captureScreenshot', { format: 'png', clip }, sessionId);
    writeFileSync(join(out, `${name}.png`), Buffer.from(data, 'base64'));
    console.log(`${name}.png`, problems === '[]' ? '' : problems);
    await send('Target.closeTarget', { targetId });
  }
  socket.close();
} finally {
  chrome.kill();
  await new Promise((ok) =>
    chrome.exitCode === null && chrome.signalCode === null ? chrome.on('exit', ok) : ok()
  );
  rmSync(profile, { recursive: true, force: true, maxRetries: 5 });
}
