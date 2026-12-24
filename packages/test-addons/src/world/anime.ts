import { Episode, moment } from './types';

/**
 * Anime seen from two sides. `main` lists shows with seasons, the way Cinemeta does; `anime` lists
 * broadcast blocks that all start at episode 1, the way Anime Kitsu does, and names the counterpart
 * of each episode. The rules behind it are in native/docs/redesign/anime.md.
 *
 * The IMDb-like IDs have ten digits and start with 99999. Real ones have seven or eight digits.
 */

export interface AnimeEpisode extends Episode {
  /** Number at TheTVDB as Cinemeta names it; invented, far above the numbers in use. */
  tvdb: number;
}

export interface AnimeShow {
  id: string;
  art: string;
  name: string;
  native: string;
  years: string;
  running: boolean;
  rating: string;
  genres: string[];
  description: string;
  minutes: number;
  tvdb: number;
  episodes: AnimeEpisode[];
}

export interface BlockEpisode extends Omit<Episode, 'season'> {
  /** Counterpart in `main`; missing when the source names none. */
  imdb?: { id: string; season: number; episode: number };
  absolute?: number;
}

export interface AnimeBlock {
  id: string;
  art: string;
  name: string;
  native: string;
  aliases: string[];
  year: string;
  status: 'finished' | 'current';
  animeType: 'TV' | 'OVA';
  rating: string;
  genres: string[];
  description: string;
  minutes: number;
  /** What the block as a whole claims to be. */
  imdb?: string;
  episodes: BlockEpisode[];
  before?: string;
  after?: string;
}

export const IMDB = {
  lantern: 'tt9999990001',
  cloud: 'tt9999990002',
  signal: 'tt9999990003',
  ramen: 'tt9999990004',
  kettle: 'tt9999990005',
  cloudWinter: 'tt9999990006',
};

interface Run {
  first: string;
  titles: string[];
}

const list = (text: string): string[] => text.split('|');

const LANTERN: Record<number, Run> = {
  1: {
    first: '2021-04-04',
    titles: list(
      'The Girl Who Kept the Flame|Ren Steals Bread|A Town Without Night|Oil and Water|The Toll Bridge|Tomo Laughs Last|Letters to the Dead|The Lamp Thief|Three Shadows|Rain on the Pass|What the Wick Remembers|First Shrine'
    ),
  },
  2: {
    first: '2022-07-03',
    titles: list(
      'Second Road|The Paper Market|Suzu’s Debt|A Door in the Reeds|Fireflies Do Not Lie|The Blind Lantern Maker|Ren Turns Back|Salt Road|The Festival of No Names|Master of the Dark House|The Bell Below|Second Shrine'
    ),
  },
  3: {
    first: '2023-10-01',
    titles: list(
      'The Unlit City|Curfew|A Match for Sale|Rooftops|The Mayor of Shadows|Tomo’s Real Name|Informers|The Glass Lantern|Uprising by Candle|Blackout|Cinders|The Long Stair|Ren Alone|Smoke Signals|The Second Sun|Suzu Does Not Pray|A Truce of Embers|The Eleventh Gate|Everyone’s Light|The Mayor Weeps|Dawn, Almost|Third Shrine'
    ),
  },
  4: {
    first: '2025-04-06',
    titles: list(
      'Last Oil|The Sea of Lamps|An Old Enemy’s Kitchen|Half a Match|What Tomo Saw|The Wind Shrine|Ren Lights the Way|Nobody Follows|The Flame Chooses|Lantern Pilgrims'
    ),
  },
};
const CLOUD: Run = {
  first: '2024-04-07',
  titles: list(
    'Postmark: Sky|The Letter Without a Street|Mina Is Airsick|Parcel for a Whale|Express Delivery|The Dead Letter Loft|Return to Sender|Stamps of Rain|The Rival Pigeon|A Postcard From Below|The Post Office Moves|Autumn Collection|Winter Round|The Frozen Letterbox|Mina Forgets the Bag|A Hundred New Year’s Cards|Snow Has No Address|The Postmaster’s Secret|Thaw|Love Letter, Unsigned|Turbulence|The Longest Route|Everything Arrives|Signed For'
  ),
};
const SIGNAL: Run[] = [
  {
    first: '2025-01-11',
    titles: list(
      'Seeds|Antenna Club|Reception|Weeds in the Band|Noise Is Also a Flower|Two Bars|The Broadcast Bee|Full Bloom|Static Frost|Pruning|The Silent Greenhouse|Hello, World|Graduation Signal'
    ),
  },
  {
    first: '2025-07-05',
    titles: list(
      'New Seeds|A Different Frequency|Overgrown|Airi’s Solo|Echo Hedge|The Rooftop Is Closed|Pollen Alert|Duet|Sunflowers Turn|Cut Flowers|Transfer Student|The Last Antenna|Signal Garden'
    ),
  },
];
const KETTLE: Run[] = [
  {
    first: '2024-01-07',
    titles: list(
      'Sir Steam|The Oath of Tin|Rust|A Kettle Called Justice|The Tea Tax|Lid Up|The Black Teapot|Siege of the Kitchen|Whistle|Two Lumps|The Copper Traitor|Cold Tea'
    ),
  },
  {
    first: '2024-10-06',
    titles: list(
      'Boiling Point|Limescale|The Porcelain Queen|Cracks|Steam Duel|A Cup for the Enemy|Overflow|The Last Coal|Bare Metal|Simmer|The Great Pour|One Hundred Degrees'
    ),
  },
];
const RAMEN_WHO = list(
  'Captain Comet|Miso the First Mate|The Noodle Pirates|Grandma Nebula|The Egg of Destiny|Doctor Chopstick|The Broth Emperor|Little Nori|The Asteroid Cook|Baron Bouillon|The Hungry Moon|Two-Bowl Tetsu|The Spice Twins|Admiral Udon|The Ghost Ladle|Queen Scallion|The Vending Machine'
);
const RAMEN_DOES = list(
  'Strikes Back|Wants Seconds|Goes Too Far|Is Out of Salt|Breaks the Bowl|Takes the Last Slice|Learns to Slurp|Cannot Be Stopped|Boils Over|Is Late Again|Tells the Truth|Loses the Recipe|Flies Home|Fights in the Rain|Pays the Bill|Remembers|Has a Rival|Opens a Branch|Meets the Boss'
);

/** The long one: real episodes until January 2026, then a block of empty entries. */
export const RAMEN_REAL = 1084;
export const RAMEN_PLACEHOLDERS = 200;
export const RAMEN_PLACEHOLDER_TIME = '2026-10-04T00:00:00.000Z';
const RAMEN_SEASON = 52;
const ramenTitle = (n: number): string =>
  `${RAMEN_WHO[((n - 1) * 3) % RAMEN_WHO.length]} ${RAMEN_DOES[((n - 1) * 5) % RAMEN_DOES.length]}${n % 323 === 0 ? '!!' : ''}`;

let nextTvdb = 990_000_000;
const tvdb = (): number => (nextTvdb += 1);

const overview = (name: string, title: string, n: number): string =>
  [
    `“${title}”: the ${name} road gets longer, and somebody has to pay for the last mistake.`,
    `An old promise catches up, and “${title}” turns out to be a warning rather than a title.`,
    `A quiet day, until the end of the street is gone. ${name} at its smallest and best.`,
    `Two friends disagree, both are right, and there is only one way across.`,
  ][n % 4];

const told = (
  art: string,
  name: string,
  season: number,
  run: Run,
  minutes: number,
  offset = 0
): AnimeEpisode[] =>
  run.titles.map((title, i) => ({
    season,
    episode: i + 1 + offset,
    title,
    overview: overview(name, title, i),
    released: moment(run.first, i * 7, 15),
    minutes,
    still: `${art}-${((i + offset + season * 3) % 8) + 1}`,
    tvdb: tvdb(),
  }));

const lanternSpecials: AnimeEpisode[] = [
  {
    season: 0,
    episode: 1,
    title: 'Snowbound Inn',
    overview:
      'Snow closes the pass. The pilgrims, a tax collector and the man they robbed share one stove.',
    released: moment('2022-12-24', 0, 15),
    minutes: 46,
    still: 'lantern-pilgrims-2',
    tvdb: tvdb(),
  },
  {
    season: 0,
    episode: 2,
    title: 'The Road So Far',
    overview: 'Tomo retells the first year. In her version she is taller.',
    released: moment('2022-08-10', 0, 15),
    minutes: 24,
    still: 'lantern-pilgrims-5',
    tvdb: tvdb(),
  },
];

const cloudEpisodes: AnimeEpisode[] = [
  ...told(
    'cloud-post-office',
    'Cloud Post Office',
    1,
    { first: CLOUD.first, titles: CLOUD.titles.slice(0, 12) },
    24
  ),
  ...told(
    'cloud-post-office',
    'Cloud Post Office',
    1,
    { first: '2024-10-13', titles: CLOUD.titles.slice(12) },
    24,
    12
  ),
];

export const shows: AnimeShow[] = [
  {
    id: IMDB.lantern,
    art: 'lantern-pilgrims',
    name: 'Lantern Pilgrims',
    native: '灯火の巡礼',
    years: '2021–2025',
    running: false,
    rating: '8.7',
    genres: ['Animation', 'Adventure', 'Fantasy'],
    minutes: 24,
    tvdb: tvdb(),
    description:
      'Night has stopped ending. Suzu carries the last flame from shrine to shrine, with a thief who wants to sell it and a girl who knows how the story ends. Four seasons and two specials.',
    episodes: [
      ...lanternSpecials,
      ...[1, 2, 3, 4].flatMap((n) =>
        told('lantern-pilgrims', 'Lantern Pilgrims', n, LANTERN[n], 24)
      ),
    ],
  },
  {
    id: IMDB.cloud,
    art: 'cloud-post-office',
    name: 'Cloud Post Office',
    native: 'くもの郵便局',
    years: '2024',
    running: false,
    rating: '8.1',
    genres: ['Animation', 'Comedy', 'Family'],
    minutes: 24,
    tvdb: tvdb(),
    description:
      'Mina is afraid of heights and has just been hired as a letter carrier in the sky. One long season of twenty-four rounds.',
    episodes: cloudEpisodes,
  },
  {
    id: IMDB.signal,
    art: 'signal-garden',
    name: 'Signal Garden',
    native: '電波ガーデン',
    years: '2025',
    running: false,
    rating: '7.8',
    genres: ['Animation', 'Music', 'Romance'],
    minutes: 23,
    tvdb: tvdb(),
    description:
      'The school roof grows antennas that bloom when somebody means what they say. The gardening club has two members and one frequency. Two seasons here, one long list elsewhere.',
    episodes: SIGNAL.flatMap((run, i) => told('signal-garden', 'Signal Garden', i + 1, run, 23)),
  },
  {
    id: IMDB.ramen,
    art: 'captain-comet-ramen',
    name: 'Captain Comet Ramen!',
    native: '彗星船長ラーメン',
    years: '2005–',
    running: true,
    rating: '8.4',
    genres: ['Animation', 'Action', 'Comedy'],
    minutes: 23,
    tvdb: tvdb(),
    description:
      'The greatest pirate in the galaxy wants only one thing: to run a decent noodle stall. Since 2005, every Sunday morning, the galaxy has disagreed.',
    episodes: Array.from({ length: RAMEN_REAL }, (_, i) => ({
      season: Math.floor(i / RAMEN_SEASON) + 1,
      episode: (i % RAMEN_SEASON) + 1,
      title: ramenTitle(i + 1),
      released: moment('2005-04-03', i * 7, 0),
      minutes: 23,
      still: `captain-comet-ramen-${(i % 8) + 1}`,
      tvdb: tvdb(),
    })),
  },
  {
    id: IMDB.kettle,
    art: 'iron-kettle-knights',
    name: 'Iron Kettle Knights',
    native: '鉄瓶騎士団',
    years: '2024',
    running: false,
    rating: '7.9',
    genres: ['Animation', 'Action', 'Fantasy'],
    minutes: 24,
    tvdb: tvdb(),
    description:
      'An order of knights sworn to protect the last clean water of the realm, in armour made from what the kitchen could spare.',
    episodes: KETTLE.flatMap((run, i) =>
      told('iron-kettle-knights', 'Iron Kettle Knights', i + 1, run, 24)
    ),
  },
  {
    id: IMDB.cloudWinter,
    art: 'cloud-post-office-winter',
    name: 'Cloud Post Office: Winter Round',
    native: 'くもの郵便局 冬の配達',
    years: '2024',
    running: false,
    rating: '8.0',
    genres: ['Animation', 'Comedy', 'Family'],
    minutes: 24,
    tvdb: tvdb(),
    description:
      'The second half of the first year, kept here as a title of its own as well. The same twelve episodes exist as 13 to 24 of Cloud Post Office.',
    episodes: told(
      'cloud-post-office',
      'Cloud Post Office',
      1,
      { first: '2024-10-13', titles: CLOUD.titles.slice(12) },
      24
    ),
  },
];

export const showById = new Map(shows.map((show) => [show.id, show]));

/**
 * The same show after its source has renumbered it: two seasons become one. In the `partial` case
 * the external numbers are gone and two release dates coincide, so it cannot be matched completely.
 */
export const renumbered = (show: AnimeShow, how: 'complete' | 'partial'): AnimeEpisode[] =>
  show.episodes.map((entry, i) => ({
    ...entry,
    season: 1,
    episode: i + 1,
    tvdb: how === 'complete' ? entry.tvdb : 0,
    released: how === 'partial' && i === 13 ? show.episodes[12].released : entry.released,
  }));

const counterpart = (
  show: AnimeShow,
  absolute: number,
  entry: AnimeEpisode,
  episode: number
): BlockEpisode => ({
  episode,
  title: entry.title,
  released: entry.released,
  overview: entry.overview,
  minutes: entry.minutes,
  still: entry.still,
  imdb: { id: show.id, season: entry.season, episode: entry.episode },
  absolute,
});

const [lantern, cloud, signal, ramen, kettle] = shows;
const regular = (show: AnimeShow): AnimeEpisode[] =>
  show.episodes.filter((entry) => entry.season > 0);
const block = (show: AnimeShow, from: number, to: number): BlockEpisode[] =>
  regular(show)
    .slice(from - 1, to)
    .map((entry, i) => counterpart(show, from + i, entry, i + 1));

/** The recap sits inside the second block, so everything after it is one number higher there. */
const secondRoad = (): BlockEpisode[] => {
  const entries = block(lantern, 13, 24);
  const [, recap] = lanternSpecials;
  entries.splice(6, 0, { ...counterpart(lantern, 0, recap, 7), absolute: undefined });
  return entries.map((entry, i) => ({ ...entry, episode: i + 1 }));
};

const lanternBlock = {
  animeType: 'TV' as const,
  status: 'finished' as const,
  genres: ['Adventure', 'Fantasy'],
  minutes: 24,
  imdb: IMDB.lantern,
};

export const blocks: AnimeBlock[] = [
  {
    ...lanternBlock,
    id: '101',
    art: 'lantern-pilgrims-1',
    name: 'Lantern Pilgrims',
    native: '灯火の巡礼',
    aliases: ['Touka no Junrei'],
    year: '2021',
    rating: '8.5',
    description: 'Night has stopped ending, and Suzu carries the last flame.',
    episodes: block(lantern, 1, 12),
    after: '102',
  },
  {
    ...lanternBlock,
    id: '102',
    art: 'lantern-pilgrims-2',
    name: 'Lantern Pilgrims: Second Road',
    native: '灯火の巡礼 第二の道',
    aliases: ['Touka no Junrei 2nd Season'],
    year: '2022',
    rating: '8.6',
    description:
      'Suzu owes a debt, Ren knows a shortcut, and neither is what it seems. This list has a recap in the middle.',
    episodes: secondRoad(),
    before: '101',
    after: '104',
  },
  {
    ...lanternBlock,
    id: '103',
    art: 'lantern-pilgrims-special',
    name: 'Lantern Pilgrims: Snowbound Inn',
    native: '灯火の巡礼 雪の宿',
    aliases: ['Touka no Junrei OVA'],
    year: '2022',
    animeType: 'OVA',
    rating: '8.2',
    minutes: 46,
    description: 'One stove, one night, one very embarrassed thief.',
    episodes: [{ ...counterpart(lantern, 0, lanternSpecials[0], 1), absolute: undefined }],
    before: '102',
  },
  {
    ...lanternBlock,
    id: '104',
    art: 'lantern-pilgrims-3a',
    name: 'Lantern Pilgrims: The Unlit City',
    native: '灯火の巡礼 前篇',
    aliases: ['Touka no Junrei 3rd Season'],
    year: '2023',
    rating: '8.8',
    description: 'A city that has forbidden light. First part.',
    episodes: block(lantern, 25, 34),
    before: '102',
    after: '105',
  },
  {
    ...lanternBlock,
    id: '105',
    art: 'lantern-pilgrims-3b',
    name: 'Lantern Pilgrims: The Unlit City Part 2',
    native: '灯火の巡礼 後篇',
    aliases: ['Touka no Junrei 3rd Season Part 2'],
    year: '2023',
    rating: '9.0',
    description: 'A city that has forbidden light. Second part, starting at episode 1 again.',
    episodes: block(lantern, 35, 46),
    before: '104',
    after: '106',
  },
  {
    ...lanternBlock,
    id: '106',
    art: 'lantern-pilgrims-4',
    name: 'Lantern Pilgrims: Last Oil',
    native: '灯火の巡礼 最後の油',
    aliases: ['Touka no Junrei Final Season'],
    year: '2025',
    rating: '8.9',
    description: 'One flask is left. The sea is full of lamps.',
    episodes: block(lantern, 47, 56),
    before: '105',
  },
  {
    id: '201',
    art: 'cloud-post-office',
    name: 'Cloud Post Office',
    native: 'くもの郵便局',
    aliases: ['Kumo no Yuubinkyoku'],
    year: '2024',
    animeType: 'TV',
    status: 'finished',
    rating: '8.0',
    genres: ['Comedy', 'Slice of Life'],
    minutes: 24,
    imdb: IMDB.cloud,
    description: 'Mina is afraid of heights and delivers letters in the sky.',
    episodes: block(cloud, 1, 12),
    after: '202',
  },
  // The contradiction: the block claims to be the separate title, its episodes point into the long season.
  {
    id: '202',
    art: 'cloud-post-office-winter',
    name: 'Cloud Post Office: Winter Round',
    native: 'くもの郵便局 冬の配達',
    aliases: ['Kumo no Yuubinkyoku 2nd Cour'],
    year: '2024',
    animeType: 'TV',
    status: 'finished',
    rating: '8.1',
    genres: ['Comedy', 'Slice of Life'],
    minutes: 24,
    imdb: IMDB.cloudWinter,
    description: 'The letterboxes freeze. The post does not.',
    episodes: block(cloud, 13, 24),
    before: '201',
  },
  {
    id: '301',
    art: 'signal-garden',
    name: 'Signal Garden',
    native: '電波ガーデン',
    aliases: ['Denpa Garden'],
    year: '2025',
    animeType: 'TV',
    status: 'finished',
    rating: '7.7',
    genres: ['Music', 'Romance', 'School'],
    minutes: 23,
    imdb: IMDB.signal,
    description: 'Antennas that bloom when somebody means it. One list of twenty-six.',
    episodes: block(signal, 1, 26),
  },
  {
    id: '401',
    art: 'captain-comet-ramen',
    name: 'Captain Comet Ramen!',
    native: '彗星船長ラーメン',
    aliases: ['Suisei Senchou Ramen'],
    year: '2005',
    animeType: 'TV',
    status: 'current',
    rating: '8.3',
    genres: ['Action', 'Comedy', 'Space'],
    minutes: 23,
    imdb: IMDB.ramen,
    description:
      'The greatest pirate in the galaxy runs a noodle stall. The list ends in two hundred entries that nobody has filled in yet.',
    episodes: [
      ...block(ramen, 1, RAMEN_REAL),
      ...Array.from({ length: RAMEN_PLACEHOLDERS }, (_, i): BlockEpisode => {
        const number = RAMEN_REAL + 1 + i;
        return {
          episode: number,
          title: `Episode ${number}`,
          released: RAMEN_PLACEHOLDER_TIME,
          minutes: 23,
          // Points to entries that `main` does not have.
          imdb: {
            id: IMDB.ramen,
            season: Math.floor((number - 1) / RAMEN_SEASON) + 1,
            episode: ((number - 1) % RAMEN_SEASON) + 1,
          },
          absolute: number,
        };
      }),
    ],
  },
  {
    id: '501',
    art: 'iron-kettle-knights',
    name: 'Iron Kettle Knights',
    native: '鉄瓶騎士団',
    aliases: ['Tetsubin Kishidan'],
    year: '2024',
    animeType: 'TV',
    status: 'finished',
    rating: '7.8',
    genres: ['Action', 'Fantasy'],
    minutes: 24,
    imdb: IMDB.kettle,
    description: 'Knights in armour made from what the kitchen could spare.',
    episodes: block(kettle, 1, 12),
    after: '502',
  },
  {
    id: '502',
    art: 'iron-kettle-knights-boiling-point',
    name: 'Iron Kettle Knights: Boiling Point',
    native: '鉄瓶騎士団 沸点篇',
    aliases: ['Tetsubin Kishidan 2nd Season'],
    year: '2024',
    animeType: 'TV',
    status: 'finished',
    rating: '8.2',
    genres: ['Action', 'Fantasy'],
    minutes: 24,
    imdb: IMDB.kettle,
    description: 'The Porcelain Queen wants her tea hot.',
    episodes: block(kettle, 13, 24),
    before: '501',
  },
];

export const blockById = new Map(blocks.map((entry) => [entry.id, entry]));
