import { Manifest, Route } from '../protocol';
import { films } from '../world/films';
import { addonIdentity } from './identity';
import { filmId, filmMeta, filmPreview, picture } from './shape';

/** The manifest is fine, so the add-on can be installed. Everything after it has a fault. */
export const brokenManifest: Manifest = {
  ...addonIdentity(
    'broken',
    'Crooked Shelf',
    'Good titles between broken ones, and answers that are no JSON at all. One bad entry must not take the others with it.'
  ),
  resources: [
    'catalog',
    { name: 'meta', types: ['movie', 'series'], idPrefixes: ['dodo:', 'dodobroken:'] },
    { name: 'stream', types: ['movie', 'series'], idPrefixes: ['dodo:', 'dodobroken:'] },
    { name: 'subtitles', types: ['movie', 'series'], idPrefixes: ['dodo:', 'dodobroken:'] },
  ],
  types: ['movie', 'series'],
  catalogs: [
    { type: 'movie', id: 'mixed', name: 'Good between broken' },
    { type: 'series', id: 'broken-series', name: 'Series with broken episodes' },
    { type: 'movie', id: 'not-json', name: 'Not JSON' },
    { type: 'movie', id: 'cut-off', name: 'Cut off' },
    { type: 'movie', id: 'empty', name: 'Empty answer' },
    { type: 'movie', id: 'web-page', name: 'A web page' },
    { type: 'movie', id: 'wrong-root', name: 'Wrong root' },
    { type: 'movie', id: 'null-root', name: 'Null' },
  ],
};

const good = films.slice(8, 13).map(filmPreview);
/** The entries that have to survive, in this order. */
export const SURVIVORS = good.map((film) => film.id);

/*
 * ── Outside the protocol types, on purpose ──────────────────────────────────────────────────────
 * This is the only place of the package that sends what the types forbid, hence `unknown`.
 */
const mixed: unknown[] = [
  good[0],
  { type: 'movie', name: 'No ID', poster: picture('poster/o.jpg') },
  { id: 'dodobroken:no-type', name: 'No type' },
  good[1],
  { id: 'dodobroken:no-name', type: 'movie' },
  { id: 42, type: 'movie', name: 'The ID is a number' },
  { id: 'dodobroken:name-object', type: 'movie', name: { en: 'The name is an object' } },
  null,
  'just a text',
  good[2],
  // Repairable: the required fields are fine, only the extras are wrong.
  {
    ...good[3],
    genres: 'Comedy',
    cast: null,
    imdbRating: 7.4,
    releaseInfo: 2021,
    released: 'yesterday',
    poster: '',
    posterShape: 'triangle',
    links: {},
    trailerStreams: [null],
  },
  [],
  good[4],
  // The same title a second time.
  good[0],
];

const brokenSeries = {
  id: 'dodobroken:series',
  type: 'series',
  name: 'Crooked Series',
  poster: picture('poster/o.jpg'),
  description: 'Six entries, three of them usable.',
};
const brokenVideos: unknown[] = [
  {
    id: 'dodobroken:series:1:1',
    title: 'Usable',
    season: 1,
    episode: 1,
    released: '2024-01-01T00:00:00.000Z',
  },
  { title: 'No ID', season: 1, episode: 2, released: '2024-01-08T00:00:00.000Z' },
  {
    id: 'dodobroken:series:1:3',
    title: 'Numbers as text, impossible date',
    season: '1',
    episode: '3',
    released: '2024-02-31T99:00:00Z',
  },
  null,
  { id: 'dodobroken:series:1:4', name: 'No title, no date, no number' },
  { id: ['dodobroken:series:1:5'], title: 'The ID is a list', season: 1, episode: 5 },
];

const brokenStreams: unknown[] = [
  { name: 'Crooked', description: 'Nothing to play' },
  { name: 'Crooked', description: 'The address is a number', url: 12 },
  {
    name: 'Crooked\nUsable',
    description: 'Between the broken ones',
    url: '{self}/assets/media/skerry-signal.mp4',
    behaviorHints: 'none',
  },
  null,
  { name: 'Crooked', description: 'Not an address', url: 'http//nowhere' },
  {
    name: 'Crooked\nUsable',
    title: 'Headers are a list',
    url: '{self}/assets/media/skerry-signal.mp4',
    behaviorHints: { proxyHeaders: [], bingeGroup: 7 },
  },
];

const brokenSubtitles: unknown[] = [
  { id: 'no-address', lang: 'eng' },
  { id: 'usable', lang: 'eng', url: '{self}/subs/dodo:rink-queens/eng.srt' },
  { id: 'no-language', url: '{self}/subs/dodo:rink-queens/deu.srt' },
  { id: 'gone', lang: 'fra', url: '{self}/subs/dodo:rink-queens/xxx.srt' },
];

const JSON_TYPE = 'application/json; charset=utf-8';
const page = '<!doctype html><title>502</title><h1>Bad gateway</h1>';
const answers = (kind: string, id: string): [body: string, type: string] | undefined => {
  if (kind === 'catalog') {
    const list = JSON.stringify({ metas: mixed });
    const bodies: Record<string, [string, string]> = {
      mixed: [list, JSON_TYPE],
      'broken-series': [JSON.stringify({ metas: [brokenSeries] }), JSON_TYPE],
      'not-json': ["{metas: [{'id': 'dodo:o', type: movie}],}", JSON_TYPE],
      'cut-off': [list.slice(0, Math.floor(list.length / 2)), JSON_TYPE],
      empty: ['', JSON_TYPE],
      'web-page': [page, 'text/html; charset=utf-8'],
      'wrong-root': [JSON.stringify({ metas: { 0: good[0] } }), JSON_TYPE],
      'null-root': ['null', JSON_TYPE],
    };
    return Object.hasOwn(bodies, id) ? bodies[id] : undefined;
  }
  if (kind === 'meta') {
    if (id === brokenSeries.id)
      return [
        JSON.stringify({ meta: { ...brokenSeries, videos: brokenVideos, behaviorHints: [] } }),
        JSON_TYPE,
      ];
    const film = films.find((one) => filmId(one.slug) === id);
    // Every second title has details that are not usable.
    return film && films.indexOf(film) % 2 === 0
      ? [
          JSON.stringify({
            meta: { ...filmMeta(film), runtime: 97, director: 'One name', links: null },
          }),
          JSON_TYPE,
        ]
      : [JSON.stringify({ meta: null }), JSON_TYPE];
  }
  if (kind === 'stream') return [JSON.stringify({ streams: brokenStreams }), JSON_TYPE];
  if (kind === 'subtitles') return [JSON.stringify({ subtitles: brokenSubtitles }), JSON_TYPE];
  return undefined;
};
/* ── End of the part outside the types ────────────────────────────────────────────────────────── */

export const brokenAddon = (): Route => (request, response, next) => {
  const url = request.url ?? '';
  if (url === '/manifest.json') {
    response.writeHead(200, { 'Content-Type': JSON_TYPE }).end(JSON.stringify(brokenManifest));
    return;
  }
  const match = /^\/([a-z]+)\/[^/]+\/([^/]+?)(\/[^/]*)?\.json$/.exec(url);
  const answer = match && answers(match[1], decodeURIComponent(match[2]));
  if (!answer) return next();
  response.writeHead(200, { 'Content-Type': answer[1] }).end(answer[0]);
};
