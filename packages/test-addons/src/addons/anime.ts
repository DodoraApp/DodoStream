import {
  buildAddon,
  Manifest,
  MetaDetail,
  MetaPreview,
  MetaVideo,
  NotFound,
  Route,
  routeOf,
} from '../protocol';
import { AnimeBlock, blockById, blocks } from '../world/anime';
import { addonIdentity } from './identity';
import { matching, ofGenre, pageOf, picture, trailerOf } from './shape';

const PREFIX = 'dodoanime:';
const GENRES = [...new Set(blocks.flatMap((block) => block.genres))].sort();

const manifest: Manifest = {
  ...addonIdentity(
    'anime',
    'Hoshi Shelf',
    'Anime by broadcast block: every block starts at episode 1 and names its counterpart elsewhere, as Kitsu-based sources do.'
  ),
  resources: ['catalog', { name: 'meta', types: ['series', 'movie'], idPrefixes: [PREFIX] }],
  types: ['series', 'movie', 'anime'],
  catalogs: [
    {
      type: 'anime',
      id: 'hoshi-popular',
      name: 'Hoshi most popular',
      extra: [{ name: 'genre', options: GENRES }, { name: 'skip' }],
    },
    { type: 'anime', id: 'hoshi-airing', name: 'Hoshi airing' },
    {
      type: 'anime',
      id: 'hoshi-list',
      name: 'Hoshi',
      extra: [{ name: 'search', isRequired: true }, { name: 'skip' }],
    },
  ],
};
export const animeManifest = manifest;

const preview = (block: AnimeBlock): MetaPreview => ({
  id: `${PREFIX}${block.id}`,
  type: 'series',
  name: block.name,
  poster: picture(`poster/${block.art}.jpg`),
  background: picture(`backdrop/${block.art}.jpg`),
  logo: picture(`logo/${block.art}.png`),
  description: block.description,
  genres: block.genres,
  imdbRating: block.rating,
  releaseInfo: block.status === 'current' ? `${block.year}-` : block.year,
  trailerStreams: trailerOf(`${PREFIX}${block.id}`, block.name),
});

const meta = (block: AnimeBlock): MetaDetail => {
  const base = preview(block);
  const relative = (kind: string, id?: string) => {
    const other = id && blockById.get(id);
    return other
      ? [
          {
            name: `${kind}: ${other.name}`,
            category: 'Franchise',
            url: `stremio:///detail/series/${PREFIX}${other.id}`,
          },
        ]
      : [];
  };
  return {
    ...base,
    aliases: [block.native, ...block.aliases],
    animeType: block.animeType,
    status: block.status,
    year: block.year,
    runtime: `${block.minutes} min`,
    imdb_id: block.imdb,
    links: [...relative('Prequel', block.before), ...relative('Sequel', block.after)],
    videos: block.episodes.map((episode): MetaVideo => ({
      id: `${base.id}:${episode.episode}`,
      title: episode.title,
      released: episode.released,
      // Every block is season 1, whatever its name says.
      season: 1,
      episode: episode.episode,
      thumbnail: episode.still && picture(`still/${episode.still}.jpg`),
      overview: episode.overview,
      runtime: `${episode.minutes} min`,
      ...(episode.imdb && {
        imdb_id: episode.imdb.id,
        imdbSeason: episode.imdb.season,
        imdbEpisode: episode.imdb.episode,
      }),
      ...(episode.absolute && { absoluteEpisode: episode.absolute }),
    })),
  };
};

export const animeAddon = (): Route =>
  routeOf(
    buildAddon(manifest, {
      catalog: async ({ id, extra }) => {
        if (id === 'hoshi-airing')
          return {
            metas: blocks.filter((block) => block.status === 'current').map(preview),
            cacheMaxAge: 3600,
          };
        if (id !== 'hoshi-popular' && id !== 'hoshi-list') throw new NotFound(`No catalog ${id}`);
        if (id === 'hoshi-list' && !extra.search) return { metas: [] };
        return {
          metas: pageOf(
            ofGenre(matching(blocks.map(preview), extra.search), extra.genre),
            extra.skip,
            20
          ),
          cacheMaxAge: 3600,
        };
      },
      meta: async ({ id }) => {
        const block = blockById.get(id.slice(PREFIX.length));
        if (!block) throw new NotFound(`No title ${id}`);
        return { meta: meta(block), cacheMaxAge: 3600 };
      },
    })
  );
