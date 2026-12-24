import { hash } from '../art/random';
import { DAY } from './types';

export interface Channel {
  slug: string;
  art: string;
  name: string;
  genres: string[];
  description: string;
  country: string;
  language: string;
  /** Programme lengths in minutes and what is on; missing for channels without programme data. */
  guide?: { minutes: number[]; shows: Show[] };
  /** Minutes, when the "channel" is in truth a recording with an end. */
  film?: number;
  shape: 'square' | 'landscape' | 'poster';
}

interface Show {
  title: string;
  text: string;
  genre: string;
  rating?: string;
}

const show = (title: string, text: string, genre: string, rating?: string): Show => ({
  title,
  text,
  genre,
  rating,
});

export const channels: Channel[] = [
  {
    slug: 'kestrel-one',
    art: 'kestrel-one',
    name: 'Kestrel One',
    genres: ['General'],
    country: 'United Kingdom',
    language: 'English',
    shape: 'square',
    description:
      'The big one: news at the top of the hour, drama at nine and a quiz nobody admits to watching.',
    guide: {
      minutes: [60, 30, 45, 45, 60, 90, 30],
      shows: [
        show('Kestrel Breakfast', 'Headlines, weather and one interview that runs over.', 'News'),
        show(
          'The Quarter Question',
          'Four rounds, four teams, one buzzer that works.',
          'Game show'
        ),
        show(
          'Homes in the Wrong Place',
          'A couple wants a sea view in the mountains.',
          'Lifestyle'
        ),
        show('Kestrel News', 'The day in thirty minutes.', 'News'),
        show('Salt & Static', 'Radio Skerry gets a request from next week.', 'Drama', '12'),
        show(
          'Late Papers',
          'Tomorrow’s front pages, read by people who would rather be in bed.',
          'Talk'
        ),
      ],
    },
  },
  {
    slug: 'harbour-24',
    art: 'harbour-24',
    name: 'Harbour 24',
    genres: ['News'],
    country: 'Ireland',
    language: 'English',
    shape: 'square',
    description: 'News around the clock, with the shipping forecast on every half hour.',
    guide: {
      minutes: [30],
      shows: [
        show('Harbour Now', 'What happened while you were looking away.', 'News'),
        show('Market Tide', 'Prices, up and down.', 'Business'),
        show('The Long Interview', 'One guest, one glass of water.', 'Talk'),
        show('Shipping Forecast', 'Skerry, falling slowly. Good.', 'Weather'),
      ],
    },
  },
  {
    slug: 'kettle',
    art: 'kettle',
    name: 'Kettle',
    genres: ['Lifestyle'],
    country: 'United Kingdom',
    language: 'English',
    shape: 'square',
    description: 'Cooking, baking and arguing about gravy.',
    guide: {
      minutes: [30, 45, 60],
      shows: [
        show('One Pan, No Plan', 'Whatever is in the fridge.', 'Cooking'),
        show('Bread & Thunder', 'Brinzola: two brothers, one oven.', 'Documentary'),
        show('The Gravy Tribunal', 'Three judges. No survivors.', 'Cooking'),
        show('Late Toast', 'For those who are still up.', 'Cooking'),
      ],
    },
  },
  {
    slug: 'nightjar-films',
    art: 'nightjar',
    name: 'Nightjar Films',
    genres: ['Movies'],
    country: 'France',
    language: 'English',
    shape: 'square',
    description: 'Films without interruption, from the slightly forgotten to the entirely unknown.',
    guide: {
      minutes: [134, 118, 109, 101, 97],
      shows: [
        show(
          'The Last Cartographer',
          'A mapmaker follows a line that will not stay put.',
          'Movie',
          '12'
        ),
        show('Neon Monsoon', 'Forty nights of rain and one drowned man.', 'Movie', '16'),
        show('A Quiet Orbit', 'Four hundred days and one voice.', 'Movie', '6'),
        show('The Lisbon Forgery', 'The copy was worth more.', 'Movie', '12'),
        show('The Understudy’s Knife', 'Everyone knows their lines but one.', 'Movie', '16'),
      ],
    },
  },
  {
    slug: 'touchline',
    art: 'touchline',
    name: 'Touchline',
    genres: ['Sports'],
    country: 'Germany',
    language: 'German',
    shape: 'square',
    description: 'Every ball, every bounce, some opinions.',
    guide: {
      minutes: [105, 15, 60, 30],
      shows: [
        show('Brinzola United – Skerry Rovers', 'Matchday nine of the Lantern League.', 'Football'),
        show('Ninety Seconds', 'All goals of the day.', 'Football'),
        show('Rink Queens Live', 'Thunderpumps against the Rolling Pins.', 'Roller derby'),
        show('Velodrome Classics', 'Ghent, Sunday, rain on the roof.', 'Cycling'),
      ],
    },
  },
  {
    slug: 'tinderbox',
    art: 'tinderbox',
    name: 'Tinderbox',
    genres: ['Music'],
    country: 'Spain',
    language: 'Spanish',
    shape: 'square',
    description: 'Music television that still plays music.',
    guide: {
      minutes: [60, 120],
      shows: [
        show('First Spark', 'New videos.', 'Music'),
        show('Slow Burn', 'Two hours without a chorus.', 'Music'),
        show('Encore', 'Festival recordings.', 'Music'),
      ],
    },
  },
  {
    slug: 'moss',
    art: 'moss',
    name: 'Moss',
    genres: ['Nature'],
    country: 'Finland',
    language: 'English',
    shape: 'square',
    description:
      'Slow television: one forest, one camera, no comment. This channel sends no programme data.',
  },
  {
    slug: 'harbour-cam',
    art: 'harbour-cam',
    name: 'Harbour Cam',
    genres: ['Nature'],
    country: 'Denmark',
    language: 'None',
    shape: 'landscape',
    description: 'The quay at Skerry. Sometimes a boat. No programme data either.',
  },
  {
    slug: 'cog-kids',
    art: 'cog-kids',
    name: 'Cog Kids',
    genres: ['Kids'],
    country: 'Australia',
    language: 'English',
    shape: 'square',
    description: 'For small people with big questions. Its programme has a gap every night.',
    guide: {
      minutes: [15, 15, 30],
      shows: [
        show('Tiny Courtroom', 'Order! Order! And a biscuit.', 'Kids'),
        show('Why Is It Round?', 'Wheels, moons and pancakes.', 'Kids'),
        show('The Octopus Hour', 'It is half an hour long.', 'Kids'),
      ],
    },
  },
  {
    slug: 'midnight-matinee',
    art: 'midnight-matinee',
    name: 'Midnight Matinee',
    genres: ['Movies'],
    country: 'United States',
    language: 'English',
    shape: 'square',
    film: 12,
    description: 'Sold as a channel, but it is a recording with a beginning and an end.',
  },
];

export const channelBySlug = new Map(channels.map((channel) => [channel.slug, channel]));

export interface Programme {
  start: number;
  end: number;
  show: Show;
}

/** The programme of one UTC day. It depends only on the channel and the day, never on chance. */
export const programmeOf = (channel: Channel, dayStart: number): Programme[] => {
  if (!channel.guide) return [];
  const { minutes, shows } = channel.guide;
  const day = Math.floor(dayStart / DAY);
  const programme: Programme[] = [];
  let at = dayStart;
  for (let i = day * 3 + (hash(channel.slug) % 7); at < dayStart + DAY; i += 1) {
    const length = minutes[((i % minutes.length) + minutes.length) % minutes.length];
    const end = Math.min(at + length * 60_000, dayStart + DAY);
    const hour = new Date(at).getUTCHours();
    // The children's channel sleeps from 21 to 5 o'clock: a real gap in the data.
    if (channel.slug !== 'cog-kids' || (hour >= 5 && hour < 21))
      programme.push({
        start: at,
        end,
        show: shows[((i % shows.length) + shows.length) % shows.length],
      });
    at = end;
  }
  return programme;
};
