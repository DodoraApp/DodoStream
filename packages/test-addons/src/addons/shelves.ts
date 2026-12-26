import { Options, Role } from '../cast';
import { buildAddon, Manifest, NotFound, Route, routeOf } from '../protocol';
import { filmBySlug, films } from '../world/films';
import { subjectOf } from '../world/subjects';
import { addonIdentity } from './identity';
import { filmMeta, filmPreview, ofGenre } from './shape';

/** Small add-ons with a few films each. `slow`, `flaky` and `down` differ only in how they answer. */
const SHELF: Record<
  'slow' | 'flaky' | 'down',
  { name: string; text: string; row: string; films: string[] }
> = {
  slow: {
    name: 'Slow Boat',
    text: 'Everything is right, but it takes eight seconds. Nobody should wait for it.',
    row: 'Worth the wait',
    films: [
      'saint-of-the-shallows',
      'ash-and-apricots',
      'todaimori',
      'nine-bells-for-mara',
      'eleven-kinds-of-rain',
      'tram-9-to-midnight',
    ],
  },
  flaky: {
    name: 'Loose Wire',
    text: 'Each address fails twice, first with 500, then with 429 and Retry-After. The third time it works.',
    row: 'Third time lucky',
    films: [
      'kingfisher-protocol',
      'blue-hour-getaway',
      'dust-derby',
      'grandmother-thunder',
      'rink-queens',
    ],
  },
  down: {
    name: 'Dead Letter',
    text: 'Can be installed, and never answers after that.',
    row: 'You will never see this row',
    films: [],
  },
};

export const shelfManifest = (role: keyof typeof SHELF): Manifest => ({
  ...addonIdentity(role, SHELF[role].name, SHELF[role].text),
  resources: [
    'catalog',
    { name: 'meta', types: ['movie'], idPrefixes: ['dodo:'] },
    { name: 'stream', types: ['movie', 'series'], idPrefixes: ['dodo:', 'tt99999'] },
  ],
  types: ['movie', 'series'],
  catalogs: [
    { type: 'movie', id: `${role}-row`, name: SHELF[role].row },
    {
      type: 'movie',
      id: `${role}-search`,
      name: SHELF[role].name,
      extra: [{ name: 'search', isRequired: true }],
    },
  ],
});

const shelf = (role: keyof typeof SHELF): Route => {
  const own = SHELF[role].films.flatMap((slug) => filmBySlug.get(slug) ?? []);
  return routeOf(
    buildAddon(shelfManifest(role), {
      catalog: async ({ id, extra }) => {
        const query = extra.search?.toLowerCase();
        const found = id.endsWith('-row')
          ? own
          : own.filter((film) => query && film.name.toLowerCase().includes(query));
        return { metas: found.map(filmPreview), cacheMaxAge: 60 };
      },
      meta: async ({ id }) => {
        const film = filmBySlug.get(id.slice(5));
        if (!film) throw new NotFound(`No title ${id}`);
        return { meta: filmMeta(film), cacheMaxAge: 60 };
      },
      stream: async ({ id }) => ({
        streams: subjectOf(id)
          ? [
              {
                name: SHELF[role].name,
                description: `From ${SHELF[role].name} · 480p`,
                url: `{self}/media/${id}/clip-480p.mp4`,
                behaviorHints: { bingeGroup: `${role}-480p` },
              },
            ]
          : [],
      }),
    })
  );
};

const isManifest = (url = ''): boolean => url.endsWith('/manifest.json');

export const slowAddon = ({ slowMs }: Options): Route => {
  const route = shelf('slow');
  return (request, response, next) => {
    if (isManifest(request.url)) return route(request, response, next);
    const timer = setTimeout(() => route(request, response, next), slowMs);
    response.on('close', () => clearTimeout(timer));
    return undefined;
  };
};

/** Counts per address since the start; a restart begins again. */
export const flakyAddon = (): Route => {
  const route = shelf('flaky');
  const seen = new Map<string, number>();
  return (request, response, next) => {
    const url = request.url ?? '';
    if (isManifest(url)) return route(request, response, next);
    const count = (seen.get(url) ?? 0) + 1;
    seen.set(url, count);
    if (count > 2) return route(request, response, next);
    const [status, headers] = count === 1 ? [500, {}] : [429, { 'Retry-After': '2' }];
    response.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8', ...headers });
    response.end(JSON.stringify({ err: count === 1 ? 'internal error' : 'too many requests' }));
    return undefined;
  };
};

export const downAddon = ({ down }: Options): Route => {
  const route = shelf('down');
  return (request, response, next) => {
    if (isManifest(request.url)) route(request, response, next);
    else if (down === 'reset') request.socket.destroy();
    // `silent`: nothing happens until the client gives up.
  };
};

/** One manifest ID at two addresses. Without settings in the address it asks to be configured. */
export const twinManifest: Manifest = {
  ...addonIdentity(
    'twin',
    'Twin Shelf',
    'The same add-on twice, at two addresses and with two settings. The settings are part of the address.'
  ),
  resources: ['catalog', 'stream'],
  types: ['movie'],
  idPrefixes: ['dodo:'],
  catalogs: [{ type: 'movie', id: 'twin', name: 'Twin shelf' }],
  config: [
    {
      key: 'genre',
      type: 'select',
      title: 'What is on the shelf',
      options: ['Family', 'Thriller', 'Comedy', 'Drama'],
      required: 'true',
      default: 'Family',
    },
    {
      key: 'quality',
      type: 'select',
      title: 'Quality',
      options: ['720p', '480p'],
      default: '720p',
    },
  ],
  behaviorHints: { configurable: true, configurationRequired: true },
};

export const TWIN_SETTINGS: Partial<Record<Role, Record<string, string>>> = {
  'twin-a': { genre: 'Family', quality: '720p' },
  'twin-b': { genre: 'Thriller', quality: '480p' },
};

export const twinAddon = (): Route =>
  routeOf(
    buildAddon(twinManifest, {
      catalog: async ({ config = {} }) => ({
        metas: config.genre ? ofGenre(films.map(filmPreview), config.genre) : [],
        cacheMaxAge: 60,
      }),
      stream: async ({ id, config = {} }) => ({
        streams:
          config.genre && subjectOf(id)
            ? [
                {
                  name: `Twin ${config.genre}`,
                  description: `Set to ${config.genre}, ${config.quality ?? '720p'}`,
                  url: `{self}/media/${id}/clip-${config.quality === '480p' ? '480p' : '720p'}.mp4`,
                  behaviorHints: { bingeGroup: `twin-${config.genre}` },
                },
              ]
            : [],
      }),
    })
  );
