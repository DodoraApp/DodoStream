import { ANIMATED_FILMS, WIDE_FILMS } from '../assets';
import { clock, JOBS, Options, PORTS, Role } from '../cast';
import {
  buildAddon,
  CatalogExtra,
  CatalogType,
  Manifest,
  MetaDetail,
  MetaPreview,
  MetaVideo,
  NotFound,
  Route,
  routeOf,
  Stream,
  Subtitle,
} from '../protocol';
import { AnimeShow, renumbered, showById, shows } from '../world/anime';
import { channelBySlug, channels } from '../world/channels';
import { BARE_FILM, filmBySlug, films, GENRES } from '../world/films';
import { series, seriesBySlug } from '../world/series';
import { subjectOf } from '../world/subjects';
import { Film, Series } from '../world/types';
import { addonIdentity } from './identity';
import { channelMeta, channelPreview } from './live';
import { sampleStream, YOUTUBE } from './sample';
import {
  filmMeta as baseFilmMeta,
  filmPreview as baseFilmPreview,
  matching,
  ofGenre,
  pageOf,
  picture,
  seriesMeta as baseSeriesMeta,
  seriesPreview as baseSeriesPreview,
  trailerOf,
} from './shape';

const PAGE = 20;
const FEATURED = [
  'the-last-cartographer',
  'neon-monsoon',
  'zero-point-choir',
  'the-glass-mountaineer',
  'grandmother-thunder',
  'terminal-garden',
  'cathedral-of-wires',
  'how-to-fold-an-ocean',
];
const SIMILAR = ['a-quiet-orbit', 'saint-of-the-shallows', 'the-glass-mountaineer', 'neon-monsoon'];
const CURIOUS = ['captain-brack', 'o', 'todaimori', 'moon-over-the-port', 'cathedral-of-wires'];
const SERIES_GENRES = [...new Set([...series, ...shows].flatMap((entry) => entry.genres))].sort();

/** Moving posters: two that play, one whose file is missing and one above the app's limit. */
const ANIMATED = new Map<string, string>([
  ...ANIMATED_FILMS.map(
    ({ slug, format }) => [slug, picture(`animated/${slug}.${format}`)] as const
  ),
  ['a-quiet-orbit', picture('animated/missing.webp')],
  ['the-glass-mountaineer', '{self}/oversized.gif'],
]);

/** Extended fields belong to `main`; the shared shapes stay unchanged for the other shelves. */
const filmPreview = (film: Film): MetaPreview => {
  const index = films.indexOf(film);
  return {
    ...baseFilmPreview(film),
    animatedPoster: ANIMATED.get(film.slug),
    ids: {
      imdb: `tt999999${String(1000 + index)}`,
      tmdb: 990_000_001 + index,
      trakt: String(880_000_001 + index),
    },
  };
};

const filmMeta = (film: Film): MetaDetail => ({
  ...baseFilmMeta(film),
  ids: filmPreview(film).ids,
});

const seriesPreview = (entry: Series): MetaPreview => {
  const index = series.indexOf(entry);
  return {
    ...baseSeriesPreview(entry),
    ids: {
      imdb: `tt999999${String(5000 + index)}`,
      tmdb: 990_005_001 + index,
      trakt: String(880_005_001 + index),
    },
  };
};

const seriesMeta = (entry: Series): MetaDetail => {
  const base = baseSeriesMeta(entry);
  const index = series.indexOf(entry);
  return {
    ...base,
    ids: seriesPreview(entry).ids,
    videos: base.videos?.map((video) => ({
      ...video,
      ids: {
        tvdb: 991_000_001 + index * 100_000 + (video.season ?? 0) * 1000 + (video.episode ?? 0),
      },
      rating: '7.8',
    })),
  };
};

const manifest: Manifest = {
  ...addonIdentity(
    'main',
    'Lantern Row',
    'An invented film library with everything the add-on protocol can say: catalogs, details, streams, subtitles, live TV and an add-on list.'
  ),
  resources: [
    'catalog',
    { name: 'meta', types: ['movie', 'series', 'channel', 'tv'], idPrefixes: ['dodo:', 'tt99999'] },
    {
      name: 'stream',
      types: ['movie', 'series', 'channel', 'tv'],
      idPrefixes: ['dodo:', 'tt99999'],
    },
    {
      name: 'subtitles',
      types: ['movie', 'series'],
      idPrefixes: ['dodo:', 'tt99999', 'dodoanime:'],
    },
    'addon_catalog',
  ],
  types: ['movie', 'series', 'channel', 'tv'],
  catalogs: [
    { type: 'movie', id: 'featured', name: 'Tonight at Lantern Row' },
    {
      type: 'movie',
      id: 'films',
      name: 'All films',
      extra: [{ name: 'search' }, { name: 'genre', options: GENRES }, { name: 'skip' }],
    },
    {
      type: 'series',
      id: 'series',
      name: 'All series',
      extra: [{ name: 'search' }, { name: 'genre', options: SERIES_GENRES }, { name: 'skip' }],
    },
    { type: 'movie', id: 'new', name: 'New and coming' },
    { type: 'series', id: 'running', name: 'Still running' },
    { type: 'movie', id: 'wide', name: 'Wide screen' },
    { type: 'series', id: 'anime', name: 'Anime' },
    {
      type: 'movie',
      id: 'by-genre',
      name: 'Pick a genre first',
      extra: [
        { name: 'genre', isRequired: true, options: GENRES, optionsLimit: 1 },
        { name: 'skip' },
      ],
    },
    {
      type: 'movie',
      id: 'people',
      name: 'Found by person',
      extra: [{ name: 'search', isRequired: true }],
    },
    ...(['movie', 'series'] as const).map((type) => ({
      type,
      id: 'similar',
      name: 'More like this',
      extra: [{ name: 'similar' as const, isRequired: true }],
      idPrefixes: ['dodo:'],
    })),
    { type: 'movie', id: 'curious', name: 'Unusual names' },
    { type: 'channel', id: 'uploads', name: 'Behind the scenes' },
    { type: 'tv', id: 'tv', name: 'Live now' },
  ],
  addonCatalogs: [{ type: 'movie', id: 'cast', name: 'The cast' }],
  config: [
    { key: 'nickname', type: 'text', title: 'Your name, shown in every stream', default: 'Guest' },
    { key: 'page', type: 'number', title: 'Titles per page', default: '20' },
    { key: 'secret', type: 'password', title: 'A secret that must never appear in a log' },
    { key: 'calm', type: 'checkbox', title: 'Hide horror' },
    {
      key: 'quality',
      type: 'select',
      title: 'Best quality',
      options: ['1080p', '720p', '480p'],
      default: '1080p',
    },
  ],
  behaviorHints: { configurable: true, adult: false, p2p: false },
};

const bare: MetaPreview = { id: `dodo:${BARE_FILM.slug}`, type: 'movie', name: BARE_FILM.name };

export const showPreview = (show: AnimeShow): MetaPreview => ({
  id: show.id,
  type: 'series',
  ids: { imdb: show.id, tvdb: show.tvdb, anilist: String(show.tvdb) },
  name: show.name,
  poster: picture(`poster/${show.art}.jpg`),
  background: picture(`backdrop/${show.art}.jpg`),
  logo: picture(`logo/${show.art}.png`),
  description: show.description,
  genres: show.genres,
  imdbRating: show.rating,
  releaseInfo: show.years,
  runtime: `${show.minutes} min`,
  trailerStreams: trailerOf(show.id, show.name),
});

/** Anime as Cinemeta sends it: seasons, a TheTVDB number for each episode, some fields twice. */
export const showMeta = (show: AnimeShow, renumber: Options['renumber']): MetaDetail => {
  const episodes =
    renumber !== 'off' && show.art === 'iron-kettle-knights'
      ? renumbered(show, renumber)
      : show.episodes;
  return {
    ...showPreview(show),
    imdb_id: show.id,
    tvdb_id: show.tvdb,
    status: show.running ? 'Continuing' : 'Ended',
    year: show.years,
    country: 'Japan',
    videos: episodes.map((episode): MetaVideo => ({
      id: `${show.id}:${episode.season}:${episode.episode}`,
      name: episode.title,
      title: episode.title,
      season: episode.season,
      number: episode.episode,
      episode: episode.episode,
      firstAired: episode.released,
      released: episode.released,
      ...(episode.tvdb && {
        tvdb_id: episode.tvdb,
        ids: { tvdb: episode.tvdb, imdb: String(episode.tvdb) },
      }),
      rating: '0',
      overview: episode.overview,
      description: episode.overview,
      thumbnail: episode.still && picture(`still/${episode.still}.jpg`),
    })),
    behaviorHints: { defaultVideoId: null, hasScheduledVideos: show.running },
  };
};

/** A `channel` in the old sense: a list of uploads with dates, without seasons. */
const UPLOADS_ID = 'dodo:backstage';
const uploads: MetaDetail = {
  id: UPLOADS_ID,
  type: 'channel',
  name: 'Lantern Row Backstage',
  posterShape: 'square',
  poster: picture('channel/tidepool-sessions.jpg'),
  background: picture('channel/tidepool-sessions-wide.jpg'),
  logo: picture('channel/tidepool-sessions-logo.png'),
  description:
    'Short films about long films. New uploads now and then; each one carries its own stream.',
  genres: ['Documentary'],
  videos: [
    'the-last-cartographer',
    'zero-point-choir',
    'salt-and-static',
    'rink-queens',
    'the-varna-sleeper',
    'how-to-fold-an-ocean',
  ].map((slug, i) => ({
    id: `${UPLOADS_ID}:${slug}`,
    title: `How we made: ${(filmBySlug.get(slug) ?? seriesBySlug.get(slug))?.name}`,
    released: new Date(Date.UTC(2026, 10 - i, 3 + i * 4, 9)).toISOString(),
    thumbnail: picture(`backdrop/${slug}.jpg`),
    overview: 'Two minutes from the workshop.',
    streams: [
      { name: 'Backstage', title: 'Clip, 13 seconds', url: `{self}/media/dodo:${slug}/notice.mp4` },
    ],
  })),
};

const videoIsOut = (id: string, now: number): boolean => {
  const [prefix, name, first, second] = id.split(':');
  const film = prefix === 'dodo' ? filmBySlug.get(name) : undefined;
  if (film) return Date.parse(film.released) <= now;
  const show = showById.get(prefix);
  const [entry, season, episode] = show
    ? [show, Number(name), Number(first)]
    : [seriesBySlug.get(name), Number(first), Number(second)];
  const found = entry?.episodes.find((one) => one.season === season && one.episode === episode);
  return !found || Date.parse(found.released) <= now;
};
export { videoIsOut };

const streamsOf = (id: string, options: Options, config: Record<string, string>): Stream[] => {
  const subject = subjectOf(id);
  if (!subject || !videoIsOut(id, clock(options))) return [];
  if (subject.live)
    return [
      { name: 'Lantern Row', description: 'Live · 720p', url: `{self}/media/${id}/live.m3u8` },
    ];
  const guest = config.nickname ? `\nFor ${config.nickname}` : '';
  const base = `{self}/media/${id}`;
  const allowed = config.quality ?? '1080p';
  return [
    {
      name: 'Lantern Row\nAuto',
      description: `Adaptive up to 1080p, full length\nEnglish, German, Spanish${guest}`,
      url: `${base}/master.m3u8`,
      behaviorHints: { bingeGroup: 'lantern-row-auto' },
    },
    ...(allowed === '480p'
      ? []
      : [
          {
            name: 'Lantern Row\n720p',
            description: `Clip of three minutes, MP4\nEnglish${guest}`,
            url: `${base}/clip-720p.mp4`,
            behaviorHints: {
              bingeGroup: 'lantern-row-720p',
              filename: `${id.replaceAll(':', '.')}.720p.mp4`,
            },
          },
        ]),
    {
      name: 'Lantern Row\n480p',
      description: `Clip of three minutes, MP4\nEnglish${guest}`,
      url: `${base}/clip-480p.mp4`,
      behaviorHints: { bingeGroup: 'lantern-row-480p' },
    },
    sampleStream(id),
    ...(id === 'dodo:o'
      ? YOUTUBE.map(({ id: ytId, credit }): Stream => ({
          name: 'YouTube',
          description: `Not this film, but a test of the YouTube player:\n${credit}`,
          ytId,
        }))
      : []),
  ];
};

export const subtitlesOf = (id: string, videoHash?: string, hash?: string): Subtitle[] => {
  const base = `{self}/subs/${id}`;
  return [
    // A source that knows the file by its fingerprint puts the exact match first.
    ...(hash && videoHash === hash
      ? [{ id: 'exact-eng', lang: 'eng', url: `${base}/eng.srt?exact` }]
      : []),
    { id: 'eng', lang: 'eng', url: `${base}/eng.srt` },
    { id: 'eng-sdh', lang: 'English (SDH)', url: `${base}/eng.vtt` },
    { id: 'deu', lang: 'deu', url: `${base}/deu.vtt` },
    { id: 'deu-latin1', lang: 'ger', url: `${base}/deu-latin1.srt` },
    { id: 'spa', lang: 'spa', url: `${base}/spa.srt` },
    { id: 'pob', lang: 'pob', url: `${base}/por.srt` },
    { id: 'fra', lang: 'fra', url: `${base}/fra.srt` },
    { id: 'jpn', lang: 'jpn', url: `${base}/jpn.srt` },
    { id: 'ara', lang: 'ara', url: `${base}/ara.srt` },
  ];
};

export const mainAddon = (options: Options, manifestOf: (role: Role) => Manifest): Route => {
  const allFilms = [...films.map(filmPreview), bare];
  const allSeries = [...series.map(seriesPreview), ...shows.map(showPreview)];
  const pick = (slugs: string[]) =>
    slugs.flatMap((slug) => filmBySlug.get(slug) ?? []).map(filmPreview);
  const shared = channels.filter((channel) =>
    ['kestrel-one', 'nightjar-films', 'moss'].includes(channel.slug)
  );

  /** Three others of the same kind, the same for every title but itself. */
  const similarTo = (type: CatalogType, title: string): MetaPreview[] =>
    (type === 'series' ? allSeries : pick(SIMILAR)).filter((one) => one.id !== title).slice(0, 3);

  const catalog = (
    type: CatalogType,
    id: string,
    extra: CatalogExtra,
    size: number
  ): MetaPreview[] => {
    switch (id) {
      case 'featured':
        return pick(FEATURED);
      case 'films':
        return pageOf(ofGenre(matching(allFilms, extra.search), extra.genre), extra.skip, size);
      case 'series':
        return pageOf(ofGenre(matching(allSeries, extra.search), extra.genre), extra.skip, size);
      case 'new':
        return [...films]
          .sort((a, b) => b.released.localeCompare(a.released))
          .slice(0, 10)
          .map(filmPreview);
      case 'running':
        return [...series, ...shows]
          .filter((entry) => entry.running)
          .map((entry) => ('id' in entry ? showPreview(entry) : seriesPreview(entry)));
      case 'wide':
        return pick(WIDE_FILMS).map((film) => ({
          ...film,
          posterShape: 'landscape' as const,
          animatedPoster: undefined,
          poster: film.poster?.replace('/poster/', '/landscape/'),
        }));
      case 'anime':
        return shows.map(showPreview);
      case 'by-genre':
        return extra.genre ? pageOf(ofGenre(allFilms, extra.genre), extra.skip, size) : [];
      case 'similar':
        return extra.similar ? similarTo(type, extra.similar) : [];
      case 'people':
        return extra.search
          ? matching(
              allFilms.map((film) => ({ ...film, name: '' })),
              extra.search
            ).flatMap((hit) => allFilms.find((film) => film.id === hit.id) ?? [])
          : [];
      case 'curious':
        return [...pick(CURIOUS), bare];
      case 'uploads':
        return [{ ...uploads, behaviorHints: undefined, trailers: undefined }];
      case 'tv':
        return shared.map((channel) => channelPreview(channel));
      default:
        throw new NotFound(`No catalog ${id}`);
    }
  };

  const meta = (id: string): MetaDetail => {
    if (id === UPLOADS_ID) return uploads;
    if (id === bare.id) return { ...bare, behaviorHints: { defaultVideoId: bare.id } };
    const show = showById.get(id);
    if (show) return showMeta(show, options.renumber);
    const [, slug, channelSlug] = id.split(':');
    const film = filmBySlug.get(slug);
    if (film) {
      const full = filmMeta(film);
      // The only title with a YouTube trailer: the clip is real and says what it is.
      return slug === 'o'
        ? {
            ...full,
            trailers: [{ source: YOUTUBE[0].id, type: 'Trailer' }],
            trailerStreams: [
              ...(full.trailerStreams ?? []),
              { title: `YouTube: ${YOUTUBE[0].credit}`, ytId: YOUTUBE[0].id },
            ],
          }
        : full;
    }
    const entry = seriesBySlug.get(slug);
    if (entry) return seriesMeta(entry);
    const channel = slug === 'tv' ? channelBySlug.get(channelSlug) : undefined;
    if (channel) return channelMeta(channel, clock(options));
    throw new NotFound(`No title ${id}`);
  };

  return routeOf(
    buildAddon(manifest, {
      catalog: async ({ type, id, extra, config = {} }) => {
        const size = Math.min(100, Math.max(1, Number(config.page) || PAGE));
        const metas = catalog(type, id, extra, size);
        return {
          metas: config.calm ? metas.filter((one) => !one.genres?.includes('Horror')) : metas,
          cacheMaxAge: 3600,
          staleRevalidate: 14400,
          staleError: 604800,
        };
      },
      meta: async ({ id }) => ({
        meta: meta(id),
        cacheMaxAge: 3600,
        staleRevalidate: 14400,
        staleError: 604800,
      }),
      stream: async ({ id, config = {} }) => ({
        streams: streamsOf(id, options, config),
        cacheMaxAge: 60,
        staleError: 3600,
      }),
      subtitles: async ({ id, extra }) => ({
        subtitles: subjectOf(id)
          ? subtitlesOf(id, extra.videoHash, sampleStream(id).behaviorHints?.videoHash)
          : [],
        cacheMaxAge: 3600,
      }),
      addonCatalog: async () => ({
        addons: (Object.keys(PORTS) as Role[])
          .filter((role) => role !== 'main')
          .map((role) => ({
            transportName: 'http',
            transportUrl: `{at:${role}}/manifest.json`,
            manifest: { ...manifestOf(role), description: JOBS[role] },
          })),
        cacheMaxAge: 3600,
      }),
    })
  );
};

export const mainManifest = manifest;
