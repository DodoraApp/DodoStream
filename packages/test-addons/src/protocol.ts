/**
 * All protocol types of this package. The base is `@types/stremio-addon-sdk`; every addition below
 * names where the field is documented or seen. Sources:
 *
 * - SDK docs: https://github.com/Stremio/stremio-addon-sdk/tree/master/docs/api
 * - stremio-core: https://github.com/Stremio/stremio-core (types/resource/meta_item.rs, stream.rs)
 * - Cinemeta and Anime Kitsu: answers of their public servers, read on 2026-12-22
 */
import type { IncomingMessage, ServerResponse } from 'node:http';

import type * as Sdk from 'stremio-addon-sdk';
import sdk from 'stremio-addon-sdk';

export type { AddonInterface, Cache, ManifestConfig, MetaLink } from 'stremio-addon-sdk';

/** `anime` is no standard type; Anime Kitsu uses it for its catalogs. `collection` marks a collection. */
export type CatalogType = Sdk.ContentType | 'anime' | 'collection';
/** Titles keep their SDK type; a collection may also be the type of the title itself. */
export type MetaType = Sdk.ContentType | 'collection';

/** docs/architecture/extended-addon-sdk.md: provider IDs may be text or numbers. */
export type MetaIds = Partial<
  Record<
    'imdb' | 'tmdb' | 'tvdb' | 'mal' | 'anilist' | 'kitsu' | 'anidb' | 'simkl' | 'trakt',
    string | number
  >
>;

export interface CollectionSource {
  type: CatalogType;
  catalogId: string;
  genre?: string;
  /** Manifest ID or manifest address. Without it, the add-on that answered is meant. */
  addonId?: string;
  name?: string;
}

export interface CollectionBlock {
  /** Direct entries; an entry may be a collection itself. */
  items?: MetaPreview[];
  sources?: CollectionSource[];
  layout?: 'tabs' | 'rows';
  showAll?: boolean;
  merge?: 'sequential' | 'interleaved';
  shuffle?: boolean;
}

/** SDK docs, requests/defineCatalogHandler.md; `date` comes from docs/epg.md. */
export interface CatalogExtra {
  search?: string;
  genre?: string;
  /** Typed as a number in the SDK types, but it always arrives as text from the URL. */
  skip?: string | number;
  date?: string;
  similar?: string;
}

/** `config` is passed on by the SDK (builder.js) and is missing in its types. */
export interface CatalogArgs {
  type: CatalogType;
  id: string;
  extra: CatalogExtra;
  config?: Record<string, string>;
}

/** SDK docs, responses/meta.md: `trailers`. The source is a YouTube ID. */
export interface Trailer {
  source: string;
  type: 'Trailer' | 'Clip';
}

export interface MetaBehaviorHints {
  /** SDK docs, responses/meta.md. The SDK types misspell the object as `behaviourHints`. */
  defaultVideoId?: string | null;
  /** SDK docs, epg.md. */
  isLive?: boolean;
  /** SDK docs, epg.md; Cinemeta also sends it for running series. */
  hasScheduledVideos?: boolean;
}

/** SDK docs, responses/meta.md (preview): these fields are allowed in catalogs and fill the hero. */
export interface MetaPreview extends Omit<Sdk.MetaPreview, 'type'> {
  type: MetaType;
  /** Extended SDK contract, titles and catalog entries. */
  ids?: MetaIds;
  /** Extended SDK contract, collection block; an empty object still marks a collection. */
  collection?: CollectionBlock;
  /** Extended SDK contract, a moving version of the poster. */
  animatedPoster?: string;
  genres?: string[];
  imdbRating?: string;
  releaseInfo?: string;
  released?: string;
  runtime?: string;
  director?: string[];
  cast?: string[];
  links?: Sdk.MetaLink[];
  trailers?: Trailer[];
  /** stremio-core, meta_item.rs: preferred over `trailers`; Cinemeta sends both. Not in the SDK docs. */
  trailerStreams?: Stream[];
  behaviorHints?: MetaBehaviorHints;
}

/** SDK docs, epg.md: ratings of a programme. */
export interface ProgrammeRating {
  value: string;
  system?: string;
  icon?: string;
}

export interface MetaVideo extends Sdk.MetaVideo {
  /** Extended SDK contract, episodes. */
  ids?: MetaIds;
  /** SDK docs, responses/meta.md (video object). */
  trailers?: Stream[];
  /** SDK docs, epg.md: a programme of a channel. */
  startTime?: string;
  endTime?: string;
  background?: string;
  genres?: string[];
  ratings?: ProgrammeRating[];
  /** SDK docs, epg.md, and Anime Kitsu. */
  runtime?: string;
  /** Cinemeta: number of the episode at TheTVDB, and its second names for known fields. */
  tvdb_id?: number;
  name?: string;
  number?: number;
  firstAired?: string;
  description?: string;
  /** Extended SDK contract: episode rating as text or number; Cinemeta and Anime Kitsu send text. */
  rating?: string | number;
  /** Anime Kitsu: where the same episode is found at IMDb. */
  imdb_id?: string;
  imdbSeason?: number;
  imdbEpisode?: number;
  absoluteEpisode?: number;
}

export interface MetaDetail extends Omit<Sdk.MetaDetail, 'behaviourHints' | 'videos' | 'type'> {
  type: MetaType;
  /** Extended SDK contract, titles and catalog entries. */
  ids?: MetaIds;
  /** Extended SDK contract, collection block; an empty object still marks a collection. */
  collection?: CollectionBlock;
  /** Extended SDK contract, a moving version of the poster. */
  animatedPoster?: string;
  videos?: MetaVideo[];
  /** Extended SDK contract, seasons. */
  seasons?: { season: number; poster?: string }[];
  /** Not part of the protocol, many add-ons send it: poster addresses by season number. */
  app_extras?: { seasonPosters?: Record<string, string> };
  trailers?: Trailer[];
  trailerStreams?: Stream[];
  behaviorHints?: MetaBehaviorHints;
  /** Cinemeta and Anime Kitsu. */
  imdb_id?: string;
  tvdb_id?: number;
  status?: string;
  writer?: string[];
  year?: string;
  aliases?: string[];
  animeType?: string;
}

/** SDK docs, responses/stream.md. */
export interface StreamBehaviorHints {
  countryWhitelist?: string[];
  notWebReady?: boolean;
  bingeGroup?: string;
  proxyHeaders?: { request?: Record<string, string>; response?: Record<string, string> };
  videoHash?: string;
  videoSize?: number;
  filename?: string;
  /** Extended SDK contract, streams. */
  service?: string;
  cached?: boolean;
  indexer?: string;
  publishDate?: string;
  /** In seconds. */
  duration?: number;
  folderName?: string;
}

export interface Stream extends Omit<Sdk.Stream, 'behaviorHints' | 'subtitles'> {
  /** SDK docs, responses/stream.md: replaces `title`. */
  description?: string;
  sources?: string[];
  subtitles?: Subtitle[];
  behaviorHints?: StreamBehaviorHints;
}

export type Subtitle = Sdk.Subtitle;

export interface StreamArgs {
  type: MetaType;
  id: string;
  config?: Record<string, string>;
}

/** SDK docs, requests/defineSubtitlesHandler.md: `filename` is missing in the types. */
export interface SubtitleArgs {
  type: Sdk.ContentType;
  id: string;
  extra: { videoHash?: string; videoSize?: string; filename?: string };
}

export interface ManifestExtra extends Omit<Sdk.ManifestExtra, 'name'> {
  /** `date`: SDK docs, epg.md. `similar`: the ID of a title, extended SDK. */
  name: Sdk.Extra | 'date' | 'similar';
}

export interface ManifestCatalog extends Omit<Sdk.ManifestCatalog, 'type' | 'extra'> {
  type: CatalogType;
  extra?: ManifestExtra[];
  /** Extended SDK: the IDs a catalog of similar titles knows. */
  idPrefixes?: string[];
}

export interface Manifest extends Omit<Sdk.Manifest, 'types' | 'catalogs' | 'behaviorHints'> {
  types: CatalogType[];
  catalogs: ManifestCatalog[];
  behaviorHints?: Sdk.Manifest['behaviorHints'] & {
    /** SDK docs, epg.md. */
    epgProvider?: boolean;
  };
}

export type CatalogResponse = Sdk.Cache & {
  metas: MetaPreview[];
  /** SDK docs, epg.md: full titles with programmes, the answer to a request with `date`. */
  metasDetailed?: MetaDetail[];
};
export type MetaResponse = Sdk.Cache & { meta: MetaDetail };
export type StreamResponse = Sdk.Cache & { streams: Stream[] };
export type SubtitleResponse = Sdk.Cache & { subtitles: Subtitle[] };
export interface AddonCatalogEntry extends Omit<Sdk.AddonCatalog, 'manifest'> {
  manifest: Manifest;
}
export type AddonCatalogResponse = Sdk.Cache & { addons: AddonCatalogEntry[] };

/** What an add-on of this package can answer. `undefined` means: not known here (404). */
export interface Handlers {
  catalog?: (args: CatalogArgs) => Promise<CatalogResponse>;
  meta?: (args: StreamArgs) => Promise<MetaResponse>;
  stream?: (args: StreamArgs) => Promise<StreamResponse>;
  subtitles?: (args: SubtitleArgs) => Promise<SubtitleResponse>;
  addonCatalog?: (args: StreamArgs) => Promise<AddonCatalogResponse>;
}

/** The SDK answers 404 for an error with this mark (getRouter.js). */
export class NotFound extends Error {
  readonly noHandler = true;
}

declare module 'stremio-addon-sdk' {
  // Merged into the class: the types describe `defineResourceHandler` as if it were a handler.
  // SDK docs, README of the API: `builder.defineResourceHandler('addon_catalog', handler)`.

  interface addonBuilder {
    defineResourceHandler(
      resource: 'addon_catalog',
      handler: (args: StreamArgs) => Promise<AddonCatalogResponse>
    ): void;
  }
}

/**
 * `anime`, `collection` and `date` are values the SDK accepts at run time, but its types do not know.
 * The guard and handler assertions are the only bridges; the SDK's own linter still checks the manifest.
 */
const isSdkManifest = (manifest: Manifest): manifest is Manifest & Sdk.Manifest =>
  manifest.types.length > 0 && manifest.catalogs.every((catalog) => catalog.id.length > 0);

export const buildAddon = (manifest: Manifest, handlers: Handlers): Sdk.AddonInterface => {
  if (!isSdkManifest(manifest)) throw new Error(`Manifest of ${manifest.id} is not usable`);
  const builder = new sdk.addonBuilder(manifest);
  if (handlers.catalog)
    builder.defineCatalogHandler(
      handlers.catalog as Parameters<Sdk.addonBuilder['defineCatalogHandler']>[0]
    );
  if (handlers.meta)
    builder.defineMetaHandler(
      handlers.meta as Parameters<Sdk.addonBuilder['defineMetaHandler']>[0]
    );
  if (handlers.stream)
    builder.defineStreamHandler(
      handlers.stream as Parameters<Sdk.addonBuilder['defineStreamHandler']>[0]
    );
  if (handlers.subtitles)
    builder.defineSubtitlesHandler(
      handlers.subtitles as Parameters<Sdk.addonBuilder['defineSubtitlesHandler']>[0]
    );
  if (handlers.addonCatalog) builder.defineResourceHandler('addon_catalog', handlers.addonCatalog);
  return builder.getInterface();
};

/** The SDK types return `any` here; it is a plain Node request handler. */
export type Route = (request: IncomingMessage, response: ServerResponse, next: () => void) => void;

export const routeOf = (addon: Sdk.AddonInterface): Route => sdk.getRouter(addon);
