export interface Film {
  slug: string;
  name: string;
  /** ISO day. */
  released: string;
  minutes: number;
  rating?: string;
  genres: string[];
  tagline: string;
  description: string;
  director: string;
  cast: string[];
  country: string;
  language?: string;
  awards?: string;
  /** How `overlap` names, colours and describes the film; the description may be missing there. */
  second?: { name: string; inks: [dark: string, light: string]; description?: string };
}

export interface Episode {
  season: number;
  episode: number;
  title: string;
  /** Full moment of release, in UTC. */
  released: string;
  overview?: string;
  minutes: number;
  /** Which picture of the series is shown; `undefined` means the source has none. */
  still?: string;
}

export interface Series {
  slug: string;
  name: string;
  /** "2023–", "2019–2021", "2024" */
  years: string;
  running: boolean;
  rating?: string;
  genres: string[];
  tagline: string;
  description: string;
  creator: string;
  cast: string[];
  country: string;
  minutes: number;
  awards?: string;
  shape?: 'landscape';
  episodes: Episode[];
  second?: { name: string; inks: [dark: string, light: string]; description?: string };
}

export const DAY = 86_400_000;

/** Moment `days` after an ISO day, at a fixed hour. */
export const moment = (day: string, days: number, hour = 20): string =>
  new Date(Date.parse(`${day}T00:00:00.000Z`) + days * DAY + hour * 3_600_000).toISOString();
