import { Draw } from './draw';

export interface ChannelArt {
  name: string[];
  font: string;
  weight?: number;
  back: [string, string];
  ink: string;
  /** Mark in a 200 × 200 field around 0, 0. */
  mark: (a: Draw) => void;
}

/** Channel identities: one simple mark and one word each, as on a real channel list. */
export const channelArt: Record<string, ChannelArt> = {
  'kestrel-one': {
    name: ['KESTREL', 'ONE'],
    font: 'Avenir Next',
    weight: 900,
    back: ['#e5383b', '#a4161a'],
    ink: '#ffffff',
    mark: (a) =>
      a
        .path(
          'M-90 30Q-40 -80 20 -70Q90 -60 92 -90Q104 10 20 44L60 84L-6 60Q-60 70 -90 30Z',
          '#ffffff'
        )
        .circle(26, -40, 9, '#a4161a'),
  },
  'harbour-24': {
    name: ['HARBOUR', '24'],
    font: 'DIN Alternate',
    weight: 700,
    back: ['#0b3954', '#072a40'],
    ink: '#ffffff',
    mark: (a) =>
      a
        .circle(0, 0, 84, 'none', { stroke: '#ffffff', 'stroke-width': 14 })
        .path('M0 -56V46M-46 6Q-40 50 0 50Q40 50 46 6M-24 -30H24', 'none', {
          stroke: '#ff5a36',
          'stroke-width': 16,
          'stroke-linecap': 'round',
        }),
  },
  kettle: {
    name: ['kettle'],
    font: 'Futura',
    weight: 700,
    back: ['#f6bd60', '#f08a4b'],
    ink: '#4a1f1a',
    mark: (a) =>
      a
        .path('M-70 60Q-84 -40 0 -44Q84 -40 70 60Z', '#4a1f1a')
        .stroke('M66 -4Q96 -20 100 -50', '#4a1f1a', 18, { 'stroke-linecap': 'round' })
        .stroke('M-40 -46Q0 -110 40 -46', '#4a1f1a', 13)
        .circle(0, -50, 11, '#ffffff'),
  },
  nightjar: {
    name: ['nightjar', 'films'],
    font: 'Didot',
    back: ['#161a30', '#07080f'],
    ink: '#f3e2b3',
    mark: (a) =>
      a
        .path('M40 -84A86 86 0 1 0 40 84A66 66 0 1 1 40 -84Z', '#f3e2b3')
        .path('M-10 10Q30 -30 90 -26Q60 6 20 30Z', '#f3e2b3'),
  },
  touchline: {
    name: ['TOUCH', 'LINE'],
    font: 'Impact',
    back: ['#2dc653', '#10752f'],
    ink: '#ffffff',
    mark: (a) =>
      a
        .circle(0, 0, 80, '#ffffff')
        .path('M0 -34L32 -10L20 28H-20L-32 -10Z', '#10752f')
        .stroke('M0 -34V-80M32 -10L76 -24M20 28L46 66M-20 28L-46 66M-32 -10L-76 -24', '#10752f', 9),
  },
  tinderbox: {
    name: ['TINDER', 'BOX'],
    font: 'Phosphate',
    back: ['#ff4d8d', '#6a1fd0'],
    ink: '#fff3b0',
    mark: (a) =>
      a.path(
        'M4 -96C60 -40 76 0 60 44C46 84 -46 84 -60 44C-70 10 -40 -8 -34 -40C-10 -24 -8 -2 -2 6C16 -20 20 -60 4 -96Z',
        '#fff3b0'
      ),
  },
  moss: {
    name: ['moss'],
    font: 'Avenir Next',
    weight: 700,
    back: ['#588157', '#2f4a32'],
    ink: '#eaf4d3',
    mark: (a) =>
      a
        .path('M-80 60Q-90 -70 80 -80Q90 70 -56 60Z', '#eaf4d3')
        .stroke('M-80 86Q-40 10 40 -40', '#2f4a32', 10, { 'stroke-linecap': 'round' }),
  },
  'cog-kids': {
    name: ['COG', 'KIDS'],
    font: 'Marker Felt',
    weight: 700,
    back: ['#ffd23f', '#ff9f1c'],
    ink: '#3a2470',
    mark: (a) => {
      for (let i = 0; i < 8; i += 1)
        a.rect(-14, -92, 28, 34, '#3a2470', { rx: 7, transform: `rotate(${i * 45})` });
      a.circle(0, 0, 68, '#3a2470')
        .circle(-22, -10, 14, '#ffffff')
        .circle(22, -10, 14, '#ffffff')
        .circle(-19, -8, 6, '#3a2470')
        .circle(25, -8, 6, '#3a2470')
        .stroke('M-26 20Q0 46 26 20', '#ffffff', 8, { 'stroke-linecap': 'round' });
    },
  },
  'harbour-cam': {
    name: ['harbour', 'cam'],
    font: 'PT Mono',
    weight: 700,
    back: ['#90a8b8', '#4b6273'],
    ink: '#0d1b24',
    mark: (a) =>
      a
        .rect(-86, -44, 122, 88, '#0d1b24', { rx: 14 })
        .path('M44 -14L90 -40V40L44 14Z', '#0d1b24')
        .circle(-52, -14, 11, '#ff3b30'),
  },
  'midnight-matinee': {
    name: ['midnight', 'matinee'],
    font: 'Bodoni 72',
    weight: 700,
    back: ['#5b2333', '#2a0c15'],
    ink: '#f7d9a5',
    mark: (a) => {
      a.circle(0, 0, 84, 'none', { stroke: '#f7d9a5', 'stroke-width': 11 });
      for (let i = 0; i < 5; i += 1)
        a.circle(Math.sin(i * 1.2566) * 46, -Math.cos(i * 1.2566) * 46, 19, '#f7d9a5');
      a.circle(0, 0, 9, '#f7d9a5');
    },
  },
  'tidepool-sessions': {
    name: ['tidepool', 'sessions'],
    font: 'Rockwell',
    weight: 700,
    back: ['#26a6a4', '#145c74'],
    ink: '#fff4d6',
    mark: (a) => {
      for (let i = 0; i < 7; i += 1) {
        const h = [36, 78, 118, 150, 104, 66, 30][i];
        a.rect(-90 + i * 27, -h / 2, 16, h, '#fff4d6', { rx: 8 });
      }
    },
  },
};

export const addonArt: Record<string, ChannelArt> = {
  main: {
    name: ['LANTERN', 'ROW'],
    font: 'Futura',
    weight: 700,
    back: ['#1d3557', '#0b1626'],
    ink: '#ffcf73',
    mark: (a) =>
      a
        .path('M-40 -60H40L56 60H-56Z', '#ffcf73')
        .rect(-52, -78, 104, 18, '#ffcf73', { rx: 6 })
        .rect(-64, 60, 128, 18, '#ffcf73', { rx: 6 })
        .path('M0 -30C24 0 22 34 0 36C-22 34 -24 0 0 -30Z', '#e5533d'),
  },
  overlap: {
    name: ['ZWEIT', 'FASSUNG'],
    font: 'Avenir Next',
    weight: 900,
    back: ['#6d597a', '#355070'],
    ink: '#ffffff',
    mark: (a) =>
      a
        .circle(-30, 0, 60, '#eaac8b', { opacity: 0.9 })
        .circle(30, 0, 60, '#ffffff', { opacity: 0.75 }),
  },
  streams: {
    name: ['BACK', 'CHANNEL'],
    font: 'DIN Condensed',
    weight: 700,
    back: ['#22333b', '#0a0f12'],
    ink: '#7af0c2',
    mark: (a) => a.path('M-50 -76L82 0L-50 76Z', '#7af0c2').rect(-86, -76, 18, 152, '#7af0c2'),
  },
  twin: {
    name: ['TWIN', 'SHELF'],
    font: 'Rockwell',
    weight: 700,
    back: ['#bc6c25', '#7f4f24'],
    ink: '#fefae0',
    mark: (a) =>
      a.rect(-80, -70, 60, 140, '#fefae0', { rx: 6 }).rect(20, -70, 60, 140, '#fefae0', { rx: 6 }),
  },
  slow: {
    name: ['SLOW', 'BOAT'],
    font: 'Cochin',
    weight: 700,
    back: ['#8ecae6', '#219ebc'],
    ink: '#023047',
    mark: (a) =>
      a
        .path('M-80 30H80L52 72H-52Z', '#023047')
        .path('M-4 -80V20H-66Z', '#023047')
        .path('M8 -60V20H56Z', '#ffffff'),
  },
  flaky: {
    name: ['LOOSE', 'WIRE'],
    font: 'American Typewriter',
    weight: 700,
    back: ['#ffb703', '#fb8500'],
    ink: '#1b1b1b',
    mark: (a) => a.path('M14 -90L-50 14H-6L-16 90L52 -20H8Z', '#1b1b1b'),
  },
  down: {
    name: ['DEAD', 'LETTER'],
    font: 'Courier New',
    weight: 700,
    back: ['#6c757d', '#343a40'],
    ink: '#ffffff',
    mark: (a) =>
      a
        .rect(-84, -56, 168, 112, '#ffffff', { rx: 8 })
        .stroke('M-80 -50L0 14L80 -50', '#343a40', 10)
        .stroke('M-60 70L60 -70', '#e5383b', 14),
  },
  broken: {
    name: ['CROOKED', 'SHELF'],
    font: 'Marker Felt',
    weight: 700,
    back: ['#9d0208', '#370617'],
    ink: '#ffba08',
    mark: (a) =>
      a.group({ transform: 'rotate(-14)' }, () =>
        a
          .rect(-86, 30, 172, 16, '#ffba08')
          .rect(-60, -50, 26, 80, '#ffba08')
          .rect(-26, -64, 26, 94, '#ffba08')
          .rect(20, -36, 26, 80, '#ffba08', { transform: 'rotate(24 20 0)' })
      ),
  },
  large: {
    name: ['THE', 'STACKS'],
    font: 'Helvetica Neue',
    weight: 700,
    back: ['#003049', '#001a29'],
    ink: '#fcbf49',
    mark: (a) => {
      for (let i = 0; i < 16; i += 1)
        a.rect(-84 + (i % 4) * 44, -84 + Math.floor(i / 4) * 44, 34, 34, '#fcbf49', {
          rx: 5,
          opacity: 0.4 + (i % 5) * 0.15,
        });
    },
  },
  live: {
    name: ['ON', 'AIR'],
    font: 'Phosphate',
    back: ['#d00000', '#6a040f'],
    ink: '#ffffff',
    mark: (a) =>
      a
        .circle(0, 0, 22, '#ffffff')
        .stroke(
          'M-46 -46A66 66 0 0 0 -46 46M46 -46A66 66 0 0 1 46 46M-72 -72A102 102 0 0 0 -72 72M72 -72A102 102 0 0 1 72 72',
          '#ffffff',
          13,
          { 'stroke-linecap': 'round' }
        ),
  },
  anime: {
    name: ['HOSHI', 'SHELF'],
    font: 'Hiragino Sans',
    weight: 800,
    back: ['#ff8fab', '#7b5bd6'],
    ink: '#ffffff',
    mark: (a) =>
      a.path('M0 -92L25 -32L90 -28L40 14L57 78L0 42L-57 78L-40 14L-90 -28L-25 -32Z', '#ffffff'),
  },
  collections: {
    name: ['PAPER', 'REEL'],
    font: 'Cochin',
    weight: 700,
    back: ['#264653', '#132a33'],
    ink: '#f4a261',
    mark: (a) =>
      a
        .rect(-82, -60, 164, 120, 'none', { stroke: '#f4a261', 'stroke-width': 12, rx: 8 })
        .path('M-82 -30H82M-82 30H82', 'none', { stroke: '#f4a261', 'stroke-width': 8 })
        .circle(-52, 0, 12, '#e9c46a')
        .circle(52, 0, 12, '#e9c46a'),
  },
};
