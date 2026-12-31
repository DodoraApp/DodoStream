/** The cast: one job per add-on and one port per add-on, because the app limits requests by port. */
export const PORTS = {
  main: 8770,
  overlap: 8771,
  streams: 8772,
  'twin-a': 8773,
  'twin-b': 8774,
  slow: 8775,
  flaky: 8776,
  down: 8777,
  broken: 8778,
  large: 8779,
  live: 8780,
  anime: 8781,
  collections: 8782,
} as const;

export type Role = keyof typeof PORTS;
export const ROLES = Object.keys(PORTS).filter((role): role is Role => role in PORTS);

const normal: Role[] = ['main', 'overlap', 'streams'];
const rough: Role[] = [...normal, 'slow', 'flaky', 'down', 'broken'];
const many: Role[] = [...rough, 'twin-a', 'twin-b', 'large', 'live', 'anime'];
export const LINE_UPS = { normal, rough, many };
export type LineUp = keyof typeof LINE_UPS;

/** What each add-on proves; shown in the console, the README and the add-on catalog of `main`. */
export const JOBS: Record<Role, string> = {
  main: 'The whole catalogue, fast and complete',
  overlap: 'The same titles with other names, other artwork and gaps',
  streams: 'Streams and dozens of subtitles: groups, headers, odd and dead links',
  'twin-a': 'One manifest ID, first address',
  'twin-b': 'The same manifest ID, second address, other settings',
  slow: 'Right answers after eight seconds',
  flaky: '500, then 429 with Retry-After, then right',
  down: 'Installs, then never answers',
  broken: 'Invalid JSON, missing fields, wrong types',
  large: '20 catalogs with 1,000 titles each',
  live: 'Channels with and without programme data',
  anime: 'Anime split into blocks, numbered in its own way',
  collections: 'Collections with tabs, rows, nested and empty parts, and older video lists',
};

/** How the servers behave. Everything has a fixed default; nothing here is left to chance. */
export interface Options {
  /** Delay of `slow` in milliseconds. */
  slowMs: number;
  /** How `down` fails: it holds the request open, or cuts the connection. */
  down: 'silent' | 'reset';
  /** Numbering of one anime in `main`: two seasons, one long season, or one long season without IDs. */
  renumber: 'off' | 'complete' | 'partial';
  /** Milliseconds between the clock of the servers and the real one; 0 unless `--now` is given. */
  clockOffset: number;
}

export const DEFAULTS: Options = { slowMs: 8000, down: 'silent', renumber: 'off', clockOffset: 0 };
export const clock = (options: Options): number => Date.now() + options.clockOffset;
