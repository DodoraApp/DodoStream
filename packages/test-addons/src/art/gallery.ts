import { animeArt } from './anime';
import { Artwork } from './artwork';
import { filmsA } from './films-a';
import { filmsB } from './films-b';
import { seriesA } from './series-a';
import { seriesB } from './series-b';

export const filmArt: Record<string, Artwork> = { ...filmsA, ...filmsB };
export const seriesArt: Record<string, Artwork> = { ...seriesA, ...seriesB };
export { animeArt };
export const allArt: Record<string, Artwork> = { ...filmArt, ...seriesArt, ...animeArt };
