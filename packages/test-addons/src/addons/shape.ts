import { MetaDetail, MetaLink, MetaPreview, MetaVideo } from '../protocol';
import { films } from '../world/films';
import { series } from '../world/series';
import { Episode, Film, Series } from '../world/types';

/** Turns the invented world into protocol objects, as a careful add-on would send them. */

export const picture = (path: string): string => `{self}/assets/${path}`;
const search = (name: string): string => `stremio:///search?search=${encodeURIComponent(name)}`;

const links = (
  entry: { name: string; rating?: string; genres: string[]; cast: string[] },
  id: string,
  type: 'movie' | 'series',
  maker: string,
  alike: { id: string; name: string }[]
): MetaLink[] => [
  ...(entry.rating
    ? [
        {
          name: entry.rating,
          category: 'imdb',
          url: `https://example.com/title/${id.split(':')[1]}`,
        },
      ]
    : []),
  { name: entry.name, category: 'share', url: `https://example.com/share/${id.split(':')[1]}` },
  ...entry.genres.map((genre) => ({
    name: genre,
    category: 'Genres',
    url: `stremio:///discover/{self-encoded}%2Fmanifest.json/${type}/${type === 'movie' ? 'films' : 'series'}?genre=${encodeURIComponent(genre)}`,
  })),
  ...entry.cast.map((name) => ({ name, category: 'Cast', url: search(name) })),
  { name: maker, category: type === 'movie' ? 'Directors' : 'Writers', url: search(maker) },
  ...alike.slice(0, 4).map((other) => ({
    name: other.name,
    category: 'similar',
    url: `stremio:///detail/${type}/${other.id}`,
  })),
];

export const trailerOf = (id: string, name: string): NonNullable<MetaPreview['trailerStreams']> => [
  { title: `${name} – Trailer`, url: `{self}/media/${id}/trailer.mp4` },
];

export const filmId = (slug: string): string => `dodo:${slug}`;

export const filmPreview = (film: Film): MetaPreview => {
  const id = filmId(film.slug);
  return {
    id,
    type: 'movie',
    name: film.name,
    poster: picture(`poster/${film.slug}.jpg`),
    background: picture(`backdrop/${film.slug}.jpg`),
    logo: picture(`logo/${film.slug}.png`),
    description: film.description,
    genres: film.genres,
    imdbRating: film.rating,
    releaseInfo: film.released.slice(0, 4),
    released: `${film.released}T00:00:00.000Z`,
    runtime: `${film.minutes} min`,
    director: [film.director],
    cast: film.cast,
    trailerStreams: trailerOf(id, film.name),
  };
};

export const filmMeta = (film: Film): MetaDetail => {
  const { type, ...preview } = filmPreview(film);
  const alike = films.filter(
    (other) => other !== film && other.genres.some((genre) => film.genres.includes(genre))
  );
  return {
    ...preview,
    type,
    description: `${film.tagline}\n\n${film.description}`,
    links: links(
      film,
      preview.id,
      'movie',
      film.director,
      alike.map((other) => ({ id: filmId(other.slug), name: other.name }))
    ),
    country: film.country,
    language: film.language ?? 'English',
    awards: film.awards,
    website: `https://example.com/film/${film.slug}`,
    behaviorHints: { defaultVideoId: preview.id },
  };
};

export const seriesPreview = (entry: Series): MetaPreview => {
  const id = filmId(entry.slug);
  return {
    id,
    type: 'series',
    name: entry.name,
    poster: picture(`${entry.shape ?? 'poster'}/${entry.slug}.jpg`),
    ...(entry.shape && { posterShape: entry.shape }),
    background: picture(`backdrop/${entry.slug}.jpg`),
    logo: picture(`logo/${entry.slug}.png`),
    description: entry.description,
    genres: entry.genres,
    imdbRating: entry.rating,
    releaseInfo: entry.years,
    runtime: `${entry.minutes} min`,
    cast: entry.cast,
    trailerStreams: trailerOf(id, entry.name),
  };
};

const episodeVideo = (id: string, episode: Episode): MetaVideo => ({
  id: `${id}:${episode.season}:${episode.episode}`,
  title: episode.title,
  season: episode.season,
  episode: episode.episode,
  released: episode.released,
  overview: episode.overview,
  thumbnail: episode.still && picture(`still/${episode.still}.jpg`),
  runtime: `${episode.minutes} min`,
});

/** One series for each of the two places add-ons put the posters of seasons. */
const seasonPosters = (entry: Series): Pick<MetaDetail, 'seasons' | 'app_extras'> => {
  const first = picture(`poster/${entry.slug}.jpg`);
  const second = picture(`backdrop/${entry.slug}.jpg`);
  if (entry.slug === 'salt-and-static')
    return { app_extras: { seasonPosters: { '1': first, '2': second } } };
  if (entry.slug === 'moth-season')
    return {
      seasons: [
        { season: 1, poster: first },
        { season: 2, poster: second },
      ],
    };
  return {};
};

export const seriesMeta = (entry: Series): MetaDetail => {
  const preview = seriesPreview(entry);
  const { id } = preview;
  const alike = series.filter(
    (other) => other !== entry && other.genres.some((genre) => entry.genres.includes(genre))
  );
  return {
    ...preview,
    description: `${entry.tagline}\n\n${entry.description}`,
    links: links(
      entry,
      id,
      'series',
      entry.creator,
      alike.map((other) => ({ id: filmId(other.slug), name: other.name }))
    ),
    writer: [entry.creator],
    country: entry.country,
    language: 'English',
    awards: entry.awards,
    status: entry.running ? 'Continuing' : 'Ended',
    ...seasonPosters(entry),
    videos: entry.episodes.map((episode) => ({
      ...episodeVideo(id, episode),
      // The first episode of a new season has a trailer of its own.
      ...(episode.season > 1 &&
        episode.season < 100 &&
        episode.episode === 1 && {
          trailers: trailerOf(id, `${entry.name}, season ${episode.season}`),
        }),
    })),
    behaviorHints: { defaultVideoId: null, hasScheduledVideos: entry.running },
  };
};

export const pageOf = <T>(entries: T[], skip: string | number | undefined, size: number): T[] => {
  const from = Math.max(0, Math.floor(Number(skip ?? 0)) || 0);
  return entries.slice(from, from + size);
};

const fold = (text: string): string => text.normalize('NFKD').replace(/\p{M}/gu, '').toLowerCase();

/** Finds titles by name, people and genre; every word has to occur. */
export const matching = <T extends MetaPreview>(entries: T[], query: string | undefined): T[] => {
  if (!query) return entries;
  const words = fold(query).split(/\s+/).filter(Boolean);
  return entries.filter((entry) => {
    const text = fold(
      [entry.name, ...(entry.cast ?? []), ...(entry.director ?? []), ...(entry.genres ?? [])].join(
        ' '
      )
    );
    return words.every((word) => text.includes(word));
  });
};

export const ofGenre = <T extends MetaPreview>(entries: T[], genre: string | undefined): T[] =>
  genre ? entries.filter((entry) => entry.genres?.includes(genre)) : entries;
