import { clock, Options } from '../cast';
import {
  buildAddon,
  CatalogResponse,
  Manifest,
  MetaDetail,
  MetaPreview,
  MetaVideo,
  NotFound,
  Route,
  routeOf,
} from '../protocol';
import { Channel, channelBySlug, channels, programmeOf } from '../world/channels';
import { DAY } from '../world/types';
import { addonIdentity } from './identity';
import { matching, ofGenre, pageOf, picture } from './shape';

const CHANNEL_GENRES = [...new Set(channels.flatMap((channel) => channel.genres))].sort();
const GUIDE_PAGE = 4;

export const channelId = (channel: Channel): string => `dodo:tv:${channel.slug}`;

export const channelPreview = (channel: Channel): MetaPreview => {
  const index = channels.indexOf(channel);
  return {
    id: channelId(channel),
    type: 'tv',
    ids: { tvdb: 992_000_001 + index, tmdb: String(993_000_001 + index) },
    // Alternating forms prove that a channel number may be text or a number.
    channelNumber: index % 2 === 0 ? String(index + 1) : index + 1,
    name: channel.name,
    poster: picture(`channel/${channel.art}${channel.shape === 'landscape' ? '-wide' : ''}.jpg`),
    ...(channel.shape !== 'poster' && { posterShape: channel.shape }),
    background: picture(`channel/${channel.art}-wide.jpg`),
    logo: picture(`channel/${channel.art}-logo.png`),
    description: channel.description,
    genres: channel.genres,
    behaviorHints: { isLive: !channel.film, hasScheduledVideos: Boolean(channel.guide) },
  };
};

const programme = (channel: Channel, from: number, days: number): MetaVideo[] =>
  Array.from({ length: days }, (_, i) => programmeOf(channel, from + i * DAY))
    .flat()
    .map(({ start, end, show }) => {
      const [startTime, endTime] = [new Date(start).toISOString(), new Date(end).toISOString()];
      return {
        id: `${channelId(channel)}:epg:${startTime}`,
        title: show.title,
        released: startTime,
        startTime,
        endTime,
        overview: show.text,
        thumbnail: picture(`channel/${channel.art}-wide.jpg`),
        runtime: `${Math.round((end - start) / 60_000)} min`,
        genres: [show.genre],
        ...(show.rating && { ratings: [{ value: show.rating, system: 'FSK' }] }),
      };
    });

const startOfDay = (time: number): number => Math.floor(time / DAY) * DAY;

/** Yesterday, today and the two days after it. */
export const channelMeta = (channel: Channel, now: number): MetaDetail => ({
  ...channelPreview(channel),
  country: channel.country,
  language: channel.language,
  ...(channel.guide && { videos: programme(channel, startOfDay(now) - DAY, 4) }),
  behaviorHints: {
    defaultVideoId: channelId(channel),
    isLive: !channel.film,
    hasScheduledVideos: Boolean(channel.guide),
  },
});

const manifest: Manifest = {
  ...addonIdentity(
    'live',
    'On Air',
    'Ten invented channels: some with a full programme, some with gaps, two without any, and one that is not live at all.'
  ),
  resources: ['catalog', 'meta', 'stream'],
  types: ['tv', 'channel'],
  idPrefixes: ['dodo:tv:'],
  catalogs: [
    {
      type: 'tv',
      id: 'channels',
      name: 'Channels',
      extra: [
        { name: 'genre', options: CHANNEL_GENRES },
        { name: 'search' },
        { name: 'skip' },
        { name: 'date' },
      ],
    },
    { type: 'channel', id: 'cams', name: 'Cameras' },
  ],
  behaviorHints: { epgProvider: true },
};
export const liveManifest = manifest;

export const liveAddon = (options: Options): Route => {
  const catalog = (
    id: string,
    extra: { genre?: string; search?: string; skip?: string | number; date?: string }
  ): CatalogResponse => {
    if (id === 'cams')
      return {
        metas: channels
          .filter((one) => one.slug === 'harbour-cam')
          .map((one) => ({ ...channelPreview(one), type: 'channel' })),
      };
    if (id !== 'channels') throw new NotFound(`No catalog ${id}`);
    if (extra.date === undefined)
      return {
        metas: pageOf(
          ofGenre(matching(channels.map(channelPreview), extra.search), extra.genre),
          extra.skip,
          100
        ),
      };
    const day = /^\d{4}-\d{2}-\d{2}$/.test(extra.date) ? Date.parse(extra.date) : Number.NaN;
    if (Number.isNaN(day)) return { metas: [], metasDetailed: [] };
    const page = pageOf(
      channels.filter((channel) => channel.guide),
      extra.skip,
      GUIDE_PAGE
    );
    return {
      metas: [],
      metasDetailed: page.map((channel) => ({
        ...channelMeta(channel, day),
        videos: programme(channel, day, 1),
      })),
    };
  };
  return routeOf(
    buildAddon(manifest, {
      catalog: async ({ id, extra }) => ({
        ...catalog(id, extra),
        cacheMaxAge: 300,
        staleRevalidate: 1800,
        staleError: 604800,
      }),
      meta: async ({ id, type }) => {
        const channel = channelBySlug.get(id.split(':')[2]);
        if (!channel) throw new NotFound(`No channel ${id}`);
        return {
          meta: { ...channelMeta(channel, clock(options)), type },
          cacheMaxAge: 300,
          staleRevalidate: 1800,
        };
      },
      stream: async ({ id }) => {
        const channel = channelBySlug.get(id.split(':')[2]);
        if (!channel) return { streams: [] };
        const url = `{self}/media/${channelId(channel)}`;
        if (channel.film)
          return {
            streams: [
              {
                name: 'On Air',
                description: `Recording, ${channel.film} min`,
                url: `${url}/master.m3u8`,
              },
            ],
          };
        return {
          streams: [
            {
              name: 'On Air\n720p',
              description: 'Live · window of 38 seconds',
              url: `${url}/live.m3u8`,
            },
            {
              name: 'On Air\nTen minutes',
              description: 'Live · window of ten minutes',
              url: `${url}/long.m3u8`,
            },
            {
              name: 'On Air\nOne line',
              description: 'Live · one endless file, nothing to go back to',
              url: `${url}/line.ts`,
            },
            {
              name: 'On Air ⚠️',
              description: 'Breaks off after 45 seconds, every time',
              url: `${url}/breaks.ts`,
            },
            {
              name: 'On Air\nBackup',
              description: 'Silent line: never answers',
              url: '{self}/odd/silent',
            },
          ],
          cacheMaxAge: 0,
        };
      },
    })
  );
};
