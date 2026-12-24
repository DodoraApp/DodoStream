import { hash } from '../art/random';
import { Episode, moment, Series } from './types';

type Told = [title: string, overview: string];

/** A told season: one episode every `every` days from the first day on. */
const season = (
  slug: string,
  number: number,
  first: string,
  every: number,
  minutes: number,
  told: Told[]
): Episode[] =>
  told.map(([title, overview], i) => ({
    season: number,
    episode: i + 1,
    title,
    overview,
    released: moment(first, i * every),
    minutes: minutes + ((hash(title) % 9) - 4),
    still: `${slug}-${number}-${i + 1}`,
  }));

const ferryPeople = [
  'Marta',
  'Captain Oduya',
  'the twins',
  'Old Henk',
  'Solveig',
  'the new cook',
  'Dr. Amsel',
  'Ruben',
  'the harbour master',
  'Aunt Fee',
  'the stowaway',
  'Priya',
];
const ferryDeeds = [
  'misses the last crossing',
  'reads the wrong letter',
  'comes back',
  'keeps a secret on deck B',
  'says yes',
  'says no',
  'hears it from the radio',
  'loses the ring',
  'takes the wheel',
  'leaves before breakfast',
  'finds the photograph',
  'refuses the soup',
  'is not who we thought',
  'waits in the fog',
  'buys the ticket',
  'sells the house',
  'learns to swim',
  'apologises, almost',
  'counts the lifebelts',
];

/** Weekly since 2004, seasons named after years, listed until summer 2027: well over a thousand. */
const ferry = (): Episode[] => {
  const all: Episode[] = [];
  let year = 0;
  let inYear = 0;
  for (let week = 0; ; week += 1) {
    const released = moment('2004-01-09', week * 7, 17);
    if (released > '2027-06-30') return all;
    const at = Number(released.slice(0, 4));
    if (at !== year) [year, inYear] = [at, 0];
    inYear += 1;
    const who = ferryPeople[(week * 5) % ferryPeople.length];
    const deed = ferryDeeds[(week * 7) % ferryDeeds.length];
    all.push({
      season: year,
      episode: inYear,
      title: `${who[0].toUpperCase()}${who.slice(1)} ${deed}`,
      overview:
        week % 9 === 4
          ? undefined
          : `Crossing no. ${week + 1}. ${ferryPeople[(week * 5 + 3) % ferryPeople.length][0].toUpperCase()}${ferryPeople[(week * 5 + 3) % ferryPeople.length].slice(1)} knows more than is good for the crew, and the fog does not lift until Friday.`,
      released,
      minutes: 24,
      still: `the-long-ferry-${(week % 16) + 1}`,
    });
  }
};

export const series: Series[] = [
  {
    slug: 'salt-and-static',
    name: 'Salt & Static',
    years: '2023–',
    running: true,
    rating: '8.6',
    minutes: 52,
    genres: ['Mystery', 'Drama'],
    tagline: 'Somebody is still broadcasting.',
    description:
      'Radio Skerry has one mast, one presenter and, officially, no listeners. Then the night programme starts to receive requests for songs that will only be written next week. Wren Halvorsen writes them down, and one of them mentions her brother, who went out in a boat eleven years ago.',
    creator: 'Fintan Aldershaw',
    cast: ['Saoirse Lund', 'Bashir Oyelaran', 'Ottilie Brandt', 'Henrik Sorley'],
    country: 'Ireland, Norway',
    awards: '2 Golden Lanterns, 9 nominations',
    second: {
      name: 'Salz und Rauschen',
      inks: ['#0b2029', '#d5e8e4'],
      description: 'Ein Küstensender bekommt Musikwünsche aus der nächsten Woche.',
    },
    episodes: [
      ...season('salt-and-static', 0, '2023-12-22', 364, 24, [
        [
          'The Tide Tables',
          'A Christmas crossing: Wren and the postman are cut off by the spring tide with a turkey and one microphone.',
        ],
        [
          'Behind the Static',
          'How the sound of the show is made, from a rusty mast to forty metres of wet rope.',
        ],
        [
          'The Lost Broadcast',
          'A complete night programme from 1987, exactly as it went out. Nobody remembers sending it.',
        ],
      ]),
      ...season('salt-and-static', 1, '2023-09-15', 7, 52, [
        [
          'Dead Air',
          'Eleven minutes of silence at 3:14 a.m. It is the most popular programme the station has ever had.',
        ],
        [
          'Requests',
          'A caller wants to hear a song that does not exist. Wren hums it without knowing why.',
        ],
        [
          'The Shipping Forecast',
          'The forecast names a sea area that is on no chart, and warns of small boats.',
        ],
        [
          'Skerry, Falling Slowly',
          'The barometer drops, the mast hums, and the village agrees not to talk about 2012.',
        ],
        [
          'A Voice Like Yours',
          'The night caller laughs at a joke Wren told her brother when they were seven.',
        ],
        [
          'Interference',
          'An inspector arrives to switch off the transmitter. His own car radio objects.',
        ],
        ['Low Water', 'At the lowest tide of the century, a second mast stands in the bay.'],
        [
          'Sign-Off',
          'Wren reads the last announcement of the season. It is dated three years from now.',
        ],
      ]),
      ...season('salt-and-static', 2, '2024-11-08', 7, 54, [
        [
          'Carrier Wave',
          'The station is officially closed. Somebody has forgotten to tell the listeners.',
        ],
        [
          'Numbers',
          'A child reads digits on 1611 kHz. They are the depths of the harbour, one hour from now.',
        ],
        [
          'The Other Presenter',
          'Wren meets the woman who has the same shift, the same mug and another year.',
        ],
        [
          'Salt',
          'The generator fails. Everything that can still make a sound is carried into one room.',
        ],
        ['Skip Distance', 'A signal from Brazil answers a question from 1987.'],
        ['Nobody at Sea', 'The lifeboat goes out for a boat that has already been rescued.'],
        ['Feedback', 'Two broadcasts meet. The village hears both of them, and chooses.'],
        ['Static', 'All frequencies are quiet. Wren opens the window and listens instead.'],
      ]),
      ...season('salt-and-static', 3, '2026-12-04', 7, 55, [
        [
          'Return Signal',
          'Two years after the silence a fisherman tunes his radio to nothing, and gets Wren.',
        ],
        [
          'Long Wave',
          'The mast is taller than it was yesterday. Nobody has a receipt for the steel.',
        ],
        [
          'The Relief Crew',
          'Three technicians arrive by boat. Only two of them cast a reflection in the control room.',
        ],
        ['Midwinter Programme', 'The longest night of the year needs the longest playlist.'],
        ['Repeat After Me', 'Wren hears tomorrow’s programme and decides to say something else.'],
        ['Sea Area Unknown', 'An expedition to the place the forecast keeps naming.'],
        ['The Eighth Buoy', 'There are seven. Everyone has counted.'],
        ['Off the Record', 'Henrik finally tells what he took from the archive.'],
        ['Closedown', 'The transmitter gets one last hour of power.'],
        ['Good Morning, Skerry', 'Somebody is listening.'],
      ]),
    ],
  },
  {
    slug: 'moth-season',
    name: 'Moth Season',
    years: '2021–2024',
    running: false,
    rating: '8.2',
    minutes: 58,
    genres: ['Drama'],
    tagline: 'Every house has a light it should not leave on.',
    description:
      'Three sisters inherit a guesthouse that opens for six weeks a year, when the moths come through the valley. The guests come for the light. The sisters stay for reasons they have never told each other.',
    creator: 'Ludmila Ferreira',
    cast: ['Danika Obi', 'Marisol Kent', 'Greta Lindqvist-Moon'],
    country: 'Slovenia, Austria',
    second: {
      name: 'Zeit der Falter',
      inks: ['#1c120f', '#f3dcb0'],
      description: 'Drei Schwestern, ein Gasthaus, sechs Wochen Licht.',
    },
    episodes: [
      ...season('moth-season', 1, '2021-10-03', 7, 58, [
        ['Porch Light', 'The keys are where they always were. So is the unpaid bill from 1996.'],
        ['The Collector', 'A guest with forty empty boxes books the room without a window.'],
        ['Paper Wings', 'Ana finds her mother’s letters, all of them addressed to the house.'],
        ['Room Six', 'There are five rooms.'],
        ['Dust', 'Whoever touches the wings takes something away.'],
        ['First Frost', 'The season ends on the day the first secret does.'],
      ]),
      ...season('moth-season', 2, '2024-10-06', 7, 60, [
        ['Out of Season', 'The house is lit in March. None of the sisters is there.'],
        ['The Fourth Chair', 'A woman arrives with their father’s laugh.'],
        ['Lure', 'What the lamp in the attic is really for.'],
        ['Wintering', 'Snowed in with one stove and two versions of the same evening.'],
        ['Emergence', 'The valley hums. Even the bank manager opens his window.'],
        ['Lights Out', 'Somebody has to turn the switch.'],
      ]),
    ],
  },
  {
    slug: 'the-long-ferry',
    name: 'The Long Ferry',
    years: '2004–',
    running: true,
    rating: '6.1',
    minutes: 24,
    genres: ['Drama', 'Romance'],
    tagline: 'Every Friday, whatever the weather.',
    description:
      'The MS Sieglinde crosses the same strait every day. Since 2004 people have fallen in love, out of love and occasionally overboard. No crossing is ever only a crossing.',
    creator: 'Helga Brandreth',
    cast: ['Marta Eskildsen', 'Ruben Castellane', 'Solveig Oduya', 'Henk Vanterpool'],
    country: 'Denmark, Germany',
    second: { name: 'Die lange Fähre', inks: ['#1f3350', '#ffe0c4'] },
    episodes: ferry(),
  },
  {
    slug: 'understory',
    name: 'Understory',
    years: '2025',
    running: false,
    rating: '7.9',
    minutes: 48,
    genres: ['Sci-Fi', 'Mystery'],
    tagline: 'The forest is only the part you can see.',
    description:
      'A soil scientist follows a glowing root for eleven kilometres and arrives where she started, one year earlier. Something under the forest is dreaming, and it has learned her name.',
    creator: 'Halima Strand',
    cast: ['Eira Mbatha', 'Miro Tanaka-Bell', 'Ines Rautio'],
    country: 'Finland',
    second: { name: 'Unterholz', inks: ['#06140f', '#d8f0c0'] },
    episodes: season('understory', 1, '2025-02-07', 7, 48, [
      ['Topsoil', 'A core sample with eleven rings too many.'],
      ['Mycelium', 'The mushrooms have formed a word. It is spelled correctly.'],
      ['Canopy', 'From above, the clearing has an eyelid.'],
      ['Windthrow', 'The storm fells four hundred trees, all in the same direction.'],
      ['Rootstock', 'Eira meets the previous scientist, who has not left yet.'],
      ['Nurse Log', 'What falls here is not dead. It is looked after.'],
      ['Taproot', 'Down, with one lamp.'],
      ['Clearing', 'It wakes up.'],
    ]),
  },
  {
    slug: 'night-bus-diner',
    name: 'Night Bus Diner',
    years: '2022–',
    running: true,
    rating: '8.0',
    minutes: 31,
    genres: ['Comedy', 'Drama'],
    tagline: 'Next stop: pancakes.',
    description:
      'A decommissioned double route bus serves breakfast from midnight to six, and parks wherever somebody needs it most. Dolores cooks, Amir drives, and nobody has ever paid with money.',
    creator: 'Dee Falconetti',
    cast: ['Carla Montrose', 'Raj Pemberton', 'Pepper Lowell'],
    country: 'United States',
    second: { name: 'Nachtbus-Diner', inks: ['#0b1030', '#ffd9b0'] },
    episodes: [
      ...season('night-bus-diner', 1, '2022-09-09', 7, 31, [
        ['Two Eggs, Any Way', 'A groom orders for sixty and sits down alone.'],
        ['Decaf', 'A surgeon cannot sleep, and says so four times.'],
        ['The Regular', 'He has the same seat every night. Nobody has seen him get on.'],
        ['Lost Property', 'Whoever left the trombone, please come back.'],
        ['Short Stack', 'A six-year-old runs away for nearly forty minutes.'],
        ['Last Orders', 'The engine stops. The kitchen does not.'],
      ]),
      ...season('night-bus-diner', 2, '2023-09-08', 7, 32, [
        ['Specials', 'Dolores writes the menu in her mother’s handwriting.'],
        ['Table for One', 'A food critic hides behind a fake moustache and a real one.'],
        ['Out of Service', 'The city wants its bus back.'],
        ['Refill', 'Three strangers, one birthday.'],
        ['Rain Check', 'It pours. The queue stays.'],
        ['Hash', 'Everything that was left over goes into one pan.'],
      ]),
      ...season('night-bus-diner', 3, '2026-09-11', 7, 33, [
        ['New Route', 'Amir turns left. In eleven years he has never turned left.'],
        ['Sunny Side', 'A power cut turns the block into a village.'],
        ['Allergies', 'The truth, and nuts.'],
        ['Tip Jar', 'What people leave when they cannot pay.'],
        ['The Other Bus', 'It is blue. It serves soup.'],
        ['Breakfast', 'The sun comes up while they are still open.'],
      ]),
    ],
  },
  {
    slug: 'allotment-nine',
    name: 'Allotment Nine',
    years: '2024',
    running: false,
    rating: '7.5',
    minutes: 45,
    genres: ['Crime', 'Comedy'],
    tagline: 'He knew his onions. Someone knew better.',
    description:
      'The chairman of the allotment society is found among his prize cabbages. Retired detective Winnie Achebe only wanted a quiet plot. Now she has eleven suspects, all of them armed with spades.',
    creator: 'Hattie Bloomquist',
    cast: ['Marnie Achebe', 'Hugh Sommerby', 'Edith Varga'],
    country: 'United Kingdom',
    second: { name: 'Parzelle Neun', inks: ['#22301a', '#ffe6a3'] },
    episodes: season('allotment-nine', 1, '2024-04-14', 7, 45, [
      ['Hardening Off', 'A body, a marrow and a broken gnome.'],
      ['Slug Pellets', 'The alibis are all organic.'],
      ['Companion Planting', 'Beans and corn help each other. So do the Pemberton sisters.'],
      ['Bolting', 'The lettuce runs to seed. A suspect runs to Portugal.'],
      ['Blight', 'It spreads at night, like the rumour.'],
      ['Harvest', 'Winnie digs in the one place nobody has watered.'],
    ]),
  },
  {
    slug: 'the-thorn-regency',
    name: 'The Thorn Regency',
    years: '2025–',
    running: true,
    rating: '8.3',
    minutes: 57,
    genres: ['Fantasy', 'Drama'],
    tagline: 'Whoever wears it, bleeds.',
    description:
      'The king is asleep, the heir is nine, and the crown has started to grow. Until one of them wakes or bears the thorns, the realm belongs to a gardener who only wanted to cut it back.',
    creator: 'Silas Thornquist',
    cast: ['Thea Vandermeer', 'Casimir Roth', 'Nell Abernathy', 'Zaven Aslan'],
    country: 'Hungary, United Kingdom',
    awards: 'Best Costume, Golden Lanterns',
    second: { name: 'Die Dornenkrone', inks: ['#2a0614', '#f0d9a0'] },
    episodes: season('the-thorn-regency', 1, '2025-10-05', 7, 57, [
      ['Graft', 'A gardener is called to the throne room with her smallest knife.'],
      ['The Sleeping King', 'He speaks once a day. The council votes on what he meant.'],
      ['Rosewater', 'A betrothal, a poisoning and a recipe with one ingredient in common.'],
      ['Hedge Law', 'Whoever passes the hedge is outside the realm. The hedge moves.'],
      ['Deadhead', 'The gardener cuts one bloom too many.'],
      ['Rootbound', 'Under the palace the crown is much older than the kings.'],
      ['Thirteen Petals', 'One for each house. One for nobody.'],
      ['Coronation', 'The heir turns ten.'],
    ]),
  },
  {
    slug: 'division-of-weather',
    name: 'Division of Weather',
    years: '2023–2025',
    running: false,
    rating: '7.8',
    minutes: 29,
    genres: ['Comedy', 'Fantasy'],
    tagline: 'Your drizzle is being processed.',
    description:
      'Rain needs a form, wind needs two signatures and nobody has approved a rainbow since the merger. Welcome to the third floor of the Division of Weather, where the coffee machine has its own climate.',
    creator: 'Wilhelmina Tuck',
    cast: ['Percival Nwosu', 'Edith Varga', 'Dagny Oleander'],
    country: 'United Kingdom',
    second: { name: 'Amt für Wetter', inks: ['#22313f', '#fff0c2'] },
    episodes: [
      ...season('division-of-weather', 1, '2023-03-02', 7, 29, [
        ['Partly Cloudy', 'The new trainee is given a small cloud and no instructions.'],
        ['Fog, Pending', 'A fog has been waiting for approval since 1962.'],
        ['Ombudsman of Hail', 'A complaint, with dents attached.'],
        ['High Pressure', 'Appraisal week.'],
        ['Rainbow, in Triplicate', 'Seven departments have to agree on a colour each.'],
        ['Act of God', 'The auditor from upstairs. Quite far upstairs.'],
      ]),
      ...season('division-of-weather', 2, '2025-03-06', 7, 30, [
        ['Restructuring', 'Snow is merged with Accounts.'],
        ['Out of Office', 'Nobody has cancelled the thunderstorm.'],
        ['Local Showers', 'It rains only on Gerald.'],
        ['The Minutes', 'A meeting about time zones lasts until yesterday.'],
        ['Heat Record', 'Somebody has lost the folder. It was warm.'],
        ['Outlook', 'What will it be like tomorrow?'],
      ]),
    ],
  },
  {
    slug: 'tiny-courtroom',
    name: 'Tiny Courtroom',
    years: '2024',
    running: false,
    rating: '7.7',
    minutes: 11,
    shape: 'landscape',
    genres: ['Animation', 'Family'],
    tagline: 'Order! Order! And a biscuit.',
    description:
      'Judge Pip is a mouse with a very large wig and a very small hammer. Every day somebody has taken something, broken something or fibbed about it, and by the end everybody says sorry properly.',
    creator: 'Barnaby Loos',
    cast: ['Tilly Amankwah', 'Walt Brandreth'],
    country: 'Australia',
    second: { name: 'Das kleine Gericht', inks: ['#5a2a7a', '#ffe14d'] },
    episodes: season('tiny-courtroom', 1, '2024-01-08', 1, 11, [
      ['The Case of the Missing Crumb', 'Duck saw nothing. Duck has a crumb on his beak.'],
      ['Frog v. Puddle', 'Can a puddle belong to somebody?'],
      ['The Loud Yawn', 'It was during nap time.'],
      ['Who Drew on the Moon?', 'The moon is asked, too.'],
      ['The Very Late Snail', 'He set off last Tuesday.'],
      ['Two Hats, One Head', 'Sharing is harder than it looks.'],
      ['The Broken Kite', 'Everybody was holding the string.'],
      ['Duck Says Sorry', 'He means it the third time.'],
      ['The Invisible Friend', 'She needs a chair as well.'],
      ['The Day Nobody Did Anything', 'Judge Pip has to find something to do.'],
    ]),
  },
  {
    slug: 'fathom-nine',
    name: 'Fathom Nine',
    years: '2026',
    running: false,
    rating: '7.4',
    minutes: 50,
    genres: ['Sci-Fi', 'Thriller'],
    tagline: 'Do not look out of the window.',
    description:
      'The research submarine Fathom Nine loses contact at 3,900 metres. The crew has air for six days and a rule nobody will explain: the forward window stays covered.',
    creator: 'Perrin Okonjo',
    cast: ['Signe Abara', 'Viktor Hale', 'Matteo Lindholm'],
    country: 'Canada, Iceland',
    second: { name: 'Faden Neun', inks: ['#010a12', '#bfe6ee'] },
    episodes: season('fathom-nine', 1, '2026-08-21', 0, 50, [
      ['Dive', 'Eight people go down. The log counts nine.'],
      ['Neutral Buoyancy', 'Neither up nor down, and something is knocking.'],
      ['Sonar', 'The echo comes back before the ping.'],
      ['The Forward Window', 'Somebody has moved the curtain.'],
      ['Crush Depth', 'The hull talks. The captain answers.'],
      ['Surface', 'There is daylight. It is on the wrong side.'],
    ]),
  },
  {
    slug: 'bread-and-thunder',
    name: 'Bread & Thunder',
    years: '2022',
    running: false,
    rating: '8.1',
    minutes: 38,
    shape: 'landscape',
    genres: ['Documentary'],
    tagline: 'Flour, water, salt and temper.',
    description:
      'Six bakers on six continents, each with one loaf and one person they no longer speak to. A documentary about bread that is not really about bread.',
    creator: 'Noor van Aalst',
    cast: ['Gianna Bellweather', 'Bashir Oyelaran'],
    country: 'Belgium',
    awards: 'Best Documentary Series, Riverbank Festival',
    second: { name: 'Brot und Donner', inks: ['#1d1310', '#ffe2a6'] },
    episodes: season('bread-and-thunder', 1, '2022-11-01', 0, 38, [
      ['Crust', 'Brinzola: a wood oven, two brothers, one chimney.'],
      ['Crumb', 'Osaka: the softest loaf in the world has a hard history.'],
      ['Starter', 'Tbilisi: a sourdough older than the state it lives in.'],
      ['Knead', 'Oaxaca: a boxer bakes with her left hand.'],
      ['Proof', 'Lagos: waiting is a skill.'],
      ['Stale', 'Hobart: what to do with yesterday.'],
    ]),
  },
  {
    slug: 'the-varna-sleeper',
    name: 'The Varna Sleeper',
    years: '2023',
    running: false,
    rating: '7.6',
    minutes: 60,
    genres: ['Thriller', 'Mystery'],
    tagline: 'Fourteen compartments. Thirteen passengers.',
    description:
      'Winter 1934. The night express to the Black Sea stops in open country, and compartment 14 is locked from the inside with nobody in it. The conductor has until the border to find out who paid for the bed.',
    creator: 'Milos Hartwig',
    cast: ['Annika Dvorsky', 'Rupert Osei', 'Petra Novikova-Reyes'],
    country: 'Czech Republic, Bulgaria',
    second: { name: 'Nachtzug nach Varna', inks: ['#0c1a2b', '#f6d58a'] },
    episodes: season('the-varna-sleeper', 1, '2023-01-15', 7, 60, [
      ['Departure', 'All aboard. Somebody has changed the reservation list.'],
      ['Dining Car', 'Seven courses, one of them untouched.'],
      ['The Communication Cord', 'It was pulled from both ends.'],
      ['Snowbound', 'Footprints lead away from the train. None come back.'],
      ['Customs', 'Everybody has something to declare.'],
      ['Varna', 'The sea, at last, and a fourteenth passenger.'],
    ]),
  },
];

export const seriesBySlug = new Map(series.map((entry) => [entry.slug, entry]));
