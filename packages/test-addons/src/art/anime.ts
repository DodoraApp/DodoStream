import { Artwork } from './artwork';
import { Draw } from './draw';

/** Anime artwork: cel shading, hard shadows, large eyes, speed lines and bilingual titles. */

interface Look {
  hair: string;
  shine: string;
  shade: string;
  eyes: string;
  cloth: string;
  trim: string;
  style: 'spiky' | 'long' | 'bob' | 'helmet';
  mood?: 'calm' | 'fierce' | 'happy';
  mark?: string;
}

const INK = '#241a2e';

/** Head and shoulders in cel shading; `size` is the height of the head. */
const portrait = (a: Draw, x: number, y: number, size: number, look: Look, flip = 1): void => {
  const line = { stroke: INK, 'stroke-width': 3.2, 'stroke-linejoin': 'round' };
  a.group({ transform: `translate(${x} ${y}) scale(${(size / 200) * flip} ${size / 200})` }, () => {
    if (look.style === 'long')
      a.path(
        'M-96 -20C-120 90 -130 200 -96 300L-40 250L0 290L44 250L100 304C132 200 122 90 98 -20Z',
        look.shade,
        line
      );
    if (look.style === 'bob')
      a.path('M-104 -20C-124 50 -112 96 -84 112H84C112 96 124 50 104 -20Z', look.shade, line);
    a.path('M-27 78V130H27V78Z', '#e9b592', line);
    a.path(
      'M-190 330C-184 200 -128 158 -40 142L0 186L40 142C128 158 184 200 190 330Z',
      look.cloth,
      line
    );
    a.path('M40 142C128 158 184 200 190 330H92C96 250 84 190 28 160Z', INK, { opacity: 0.22 });
    a.path('M-44 140L0 190L44 140L66 158L0 232L-66 158Z', look.trim, line);
    a.path(
      'M-82 -44C-86 30 -62 78 0 112C62 78 86 30 82 -44C70 -110 -70 -110 -82 -44Z',
      '#ffe0c8',
      line
    );
    a.path('M82 -44C86 30 62 78 0 112C38 70 60 20 52 -60Z', '#eeb796', { opacity: 0.75 });
    const fierce = look.mood === 'fierce';
    for (const s of [-1, 1]) {
      const ex = s * 39;
      if (look.mood === 'happy' && s === 1) {
        a.stroke(`M${ex - 22} 18Q${ex} -10 ${ex + 22} 18`, INK, 7, { 'stroke-linecap': 'round' });
      } else {
        a.path(
          `M${ex - 23} 4Q${ex} ${-24} ${ex + 23} 4Q${ex + 19} 38 ${ex} 40Q${ex - 19} 38 ${ex - 23} 4Z`,
          '#fff'
        );
        a.oval(ex, 14, 16, 25, look.eyes)
          .oval(ex, 20, 9, 14, INK)
          .oval(ex, 31, 11, 6, '#fff', { opacity: 0.35 });
        a.oval(ex - 6, 3, 6, 8, '#fff').circle(ex + 7, 26, 3.4, '#fff');
        a.stroke(`M${ex - 25} 5Q${ex} -26 ${ex + 25} 5`, INK, 7, { 'stroke-linecap': 'round' });
      }
      a.stroke(
        fierce
          ? `M${ex - s * 26} -16L${ex + s * 24} -34`
          : `M${ex - 22} -34Q${ex} -44 ${ex + 22} -34`,
        look.shade,
        6,
        { 'stroke-linecap': 'round' }
      );
      a.path(`M${ex - 14} 52l5 -9M${ex} 52l5 -9M${ex + 12} 52l5 -9`, 'none', {
        stroke: '#ff8f8f',
        'stroke-width': 3,
        'stroke-linecap': 'round',
      });
    }
    a.stroke('M-2 44l5 8', '#c98a6a', 4, { 'stroke-linecap': 'round' });
    if (look.mood === 'happy')
      a.path('M-22 66Q0 74 24 66Q20 94 0 94Q-18 94 -22 66Z', '#a83248', line);
    else if (fierce) a.stroke('M-18 78Q2 68 20 76', INK, 5, { 'stroke-linecap': 'round' });
    else a.stroke('M-12 74Q0 82 13 74', INK, 4.5, { 'stroke-linecap': 'round' });
    if (look.style === 'spiky') {
      a.path(
        'M-104 30L-124 -40L-96 -44L-140 -110L-84 -104L-104 -176L-44 -138L-30 -206L14 -148L60 -200L62 -134L122 -156L98 -92L146 -72L104 -38L122 28L88 -6L70 -58L44 -14L26 -62L-8 -8L-22 -62L-54 -6L-66 -50L-88 0Z',
        look.hair,
        line
      );
      a.path(
        'M-60 -118L-38 -94L-24 -124L2 -96L24 -126L38 -100L62 -116L58 -96L30 -84L-40 -82Z',
        look.shine,
        { opacity: 0.8 }
      );
    } else if (look.style === 'helmet') {
      a.path(
        'M-112 26C-128 -120 -70 -176 0 -176S128 -120 112 26L84 34V-34H-84V34Z',
        look.hair,
        line
      );
      a.path('M-84 -34H84V-14H-84Z', look.shade, line).path(
        'M-14 -176H14V-34L0 -14L-14 -34Z',
        look.trim,
        line
      );
      a.path('M-86 -110Q-66 -150 -34 -158L-40 -140Q-66 -130 -76 -104Z', look.shine);
      a.path('M0 -176C-10 -230 40 -250 74 -238C52 -226 40 -204 24 -174Z', '#d8322a', line);
    } else {
      a.path(
        'M-102 44C-124 -60 -96 -166 4 -166S124 -60 102 44L84 60C92 10 88 -30 70 -62C62 -30 48 -16 34 -10C40 -30 40 -46 36 -62C12 -22 -30 -10 -58 -12C-46 -24 -40 -36 -38 -50C-62 -34 -84 0 -84 60Z',
        look.hair,
        line
      );
      a.path(
        'M-74 -96Q0 -146 74 -96Q60 -92 48 -82L32 -96L14 -80L-4 -98L-22 -80L-40 -94L-54 -80Z',
        look.shine,
        { opacity: 0.8 }
      );
    }
    if (look.mark) a.circle(70, -84, 17, look.mark, line).circle(70, -84, 7, '#fff');
  });
};

const speedLines = (
  a: Draw,
  x: number,
  y: number,
  inner: number,
  color: string,
  count = 90
): void => {
  for (let i = 0; i < count; i += 1) {
    const v = a.next() * 6.283;
    const w = a.between(0.006, 0.022);
    const r = inner * a.between(0.9, 1.5);
    a.poly(
      [
        [x + Math.cos(v) * r, y + Math.sin(v) * r],
        [x + Math.cos(v - w) * 2400, y + Math.sin(v - w) * 2400],
        [x + Math.cos(v + w) * 2400, y + Math.sin(v + w) * 2400],
      ],
      color
    );
  }
};

const lanternLight = (a: Draw, x: number, y: number, k: number, color: string): void => {
  a.glow(x, y, 120 * k, color, 0.85);
  a.path(
    `M${x - 24 * k} ${y - 34 * k}Q${x - 38 * k} ${y} ${x - 22 * k} ${y + 36 * k}H${x + 22 * k}Q${x + 38 * k} ${y} ${x + 24 * k} ${y - 34 * k}Z`,
    '#fff3cf'
  );
  a.path(
    `M${x - 24 * k} ${y - 34 * k}Q${x - 38 * k} ${y} ${x - 22 * k} ${y + 36 * k}H${x + 22 * k}Q${x + 38 * k} ${y} ${x + 24 * k} ${y - 34 * k}Z`,
    color,
    { opacity: 0.55 }
  );
  a.rect(x - 25 * k, y - 40 * k, 50 * k, 8 * k, '#4a2320').rect(
    x - 23 * k,
    y + 34 * k,
    46 * k,
    7 * k,
    '#4a2320'
  );
};

const pilgrims = (
  subtitle: string,
  sky: [string, string, string, string],
  glow: string,
  looks: Look[]
): Artwork => ({
  title: {
    font: 'Trattatello',
    weight: 700,
    color: '#fff6df',
    leading: 0.2,
    lines: [
      { text: 'Lantern Pilgrims', size: 'fit' },
      { text: subtitle, font: 'Hiragino Sans', weight: 600, size: 0.42, color: glow },
    ],
  },
  place: 'bottom',
  width: 0.82,
  maxHeight: 0.17,
  ink: '#ffe9c4',
  light: [sky[0], sky[2], glow],
  scene: (a) => {
    a.sky(...sky).stars(160, a.h * 0.6);
    const hy = a.h * 0.66;
    a.ridge(hy, 260, 0.5, sky[1], { opacity: 0.8 }).ridge(hy + 70, 150, 0.52, sky[0]);
    for (let i = 0; i < 24; i += 1)
      lanternLight(a, a.next() * a.w, a.h * a.between(0.05, 0.62), a.between(0.25, 0.85), glow);
    const size = a.tall ? 400 : 420;
    const y = a.h * (a.tall ? 0.52 : 0.55);
    if (looks[2]) portrait(a, a.fx + 260, y - 60, size * 0.7, looks[2], -1);
    if (looks[1]) portrait(a, a.fx - 260, y - 30, size * 0.78, looks[1]);
    portrait(a, a.fx, y, size, looks[0]);
    a.shade(a.h * (a.tall ? 0.66 : 0.84), a.h * (a.tall ? 0.86 : 1), sky[0], 1);
    if (a.tall) a.rect(0, a.h * 0.86, a.w, a.h, sky[0]);
  },
});

const suzu: Look = {
  hair: '#33406f',
  shine: '#7f93d6',
  shade: '#1f274a',
  eyes: '#f0a63a',
  cloth: '#b5382f',
  trim: '#fff0d2',
  style: 'long',
  mood: 'calm',
  mark: '#ffb52e',
};
const ren: Look = {
  hair: '#d96c3a',
  shine: '#ffb27c',
  shade: '#8f3d1c',
  eyes: '#3f9c7c',
  cloth: '#2f4a5f',
  trim: '#e6d2a4',
  style: 'spiky',
  mood: 'fierce',
};
const tomo: Look = {
  hair: '#efe5d3',
  shine: '#ffffff',
  shade: '#a99a84',
  eyes: '#7a5fc0',
  cloth: '#4c3a66',
  trim: '#c9b6ff',
  style: 'bob',
  mood: 'happy',
};

export const animeArt: Record<string, Artwork> = {
  'lantern-pilgrims': pilgrims(
    '灯火の巡礼',
    ['#141433', '#2b2a5f', '#7a4a86', '#f0a070'],
    '#ffb04a',
    [suzu, ren, tomo]
  ),
  'lantern-pilgrims-1': pilgrims(
    '灯火の巡礼',
    ['#101a3a', '#223a6b', '#4f78a8', '#ffd59a'],
    '#ffc45c',
    [suzu]
  ),
  'lantern-pilgrims-2': pilgrims(
    'SECOND ROAD ・ 第二の道',
    ['#0f2a26', '#1f5145', '#5c9a72', '#f5dc9a'],
    '#ffd76a',
    [ren, suzu]
  ),
  'lantern-pilgrims-3a': pilgrims(
    'THE UNLIT CITY ・ 前篇',
    ['#1a0f1f', '#43203f', '#8a3550', '#f28c5c'],
    '#ff7a4a',
    [{ ...suzu, mood: 'fierce' }, tomo]
  ),
  'lantern-pilgrims-3b': pilgrims(
    'THE UNLIT CITY ・ 後篇',
    ['#0c0c14', '#23233a', '#4a4a72', '#b7a3d6'],
    '#b59cff',
    [{ ...tomo, mood: 'fierce' }, ren, suzu]
  ),
  'lantern-pilgrims-4': pilgrims(
    'LAST OIL ・ 最後の油',
    ['#2b0f12', '#6b1f1f', '#c8502f', '#ffd28a'],
    '#fff0a8',
    [{ ...ren, mood: 'calm' }, suzu, tomo]
  ),
  'lantern-pilgrims-special': pilgrims(
    'SNOWBOUND INN ・ 雪の宿',
    ['#1b2c4a', '#3d5f8a', '#9dbbd8', '#f4f7fb'],
    '#ffcf7a',
    [{ ...tomo, mood: 'happy' }]
  ),

  'cloud-post-office': cloudPost('くもの郵便局', 'CLOUD POST OFFICE', [
    '#1467b8',
    '#3d9fe0',
    '#9bd8f2',
    '#e9f8f4',
  ]),
  'cloud-post-office-winter': cloudPost('冬の配達', 'WINTER ROUND', [
    '#2f3f7a',
    '#6f7fc0',
    '#c0b9e4',
    '#ffe3dc',
  ]),

  // Loud long-runner: speed lines, a bowl and a grin.
  'captain-comet-ramen': {
    title: {
      font: 'Impact',
      color: '#ffe11f',
      leading: 0.24,
      tilt: -6,
      lines: [
        { text: 'CAPTAIN COMET', size: 'fit' },
        { text: 'RAMEN!', size: 'fit', color: '#ffffff' },
        {
          text: '彗星船長ラーメン',
          font: 'Hiragino Sans',
          weight: 800,
          size: 'fit',
          color: '#d8202a',
        },
      ],
    },
    place: 'bottom',
    width: 0.8,
    maxHeight: 0.25,
    tagline: false,
    ink: '#3a0d12',
    billing: '#ffe6b0',
    light: ['#7a1420', '#ff7a1f', '#ffe11f'],
    scene: (a) => {
      a.fill('#ffb21f');
      const y = a.h * (a.tall ? 0.28 : 0.42);
      speedLines(a, a.fx, y, 380, '#ff7a1f', 120);
      speedLines(a, a.fx, y, 520, '#fff3b8', 60);
      a.stroke(
        `M${a.fx + 700} ${y - 560}Q${a.fx + 380} ${y - 430} ${a.fx + 210} ${y - 200}`,
        '#ffffff',
        60,
        { opacity: 0.8, 'stroke-linecap': 'round' }
      );
      portrait(a, a.fx, y, a.tall ? 410 : 440, {
        hair: '#d8202a',
        shine: '#ff7f6b',
        shade: '#8a0f1c',
        eyes: '#2f6fd0',
        cloth: '#22315f',
        trim: '#ffe11f',
        style: 'spiky',
        mood: 'happy',
        mark: '#ffe11f',
      });
      const by = y + (a.tall ? 395 : 410);
      a.group({ transform: `translate(${a.fx + 20} ${by})` }, () => {
        for (let i = 0; i < 9; i += 1)
          a.stroke(`M${-150 + i * 38} -10q22 -40 0 -80t10 -60`, i % 2 ? '#ffe9a3' : '#ffd563', 15, {
            'stroke-linecap': 'round',
          });
        a.path('M-300 -20H300Q280 170 120 200H-120Q-280 170 -300 -20Z', '#ffffff', {
          stroke: INK,
          'stroke-width': 9,
        }).oval(0, -20, 300, 52, '#e8802a', { stroke: INK, 'stroke-width': 9 });
        a.path('M-292 30H292L280 74H-280Z', '#d8202a');
        for (let i = 0; i < 7; i += 1) a.stroke(`M${-234 + i * 74} 64v-24h40v18h-22`, '#ffffff', 6);
        a.circle(-120, -28, 52, '#fff8ea', { stroke: INK, 'stroke-width': 6 })
          .circle(-120, -28, 27, '#ffb21f')
          .path('M60 -46q40 -50 110 -20q-10 50 -80 46z', '#ff9fb0', {
            stroke: INK,
            'stroke-width': 6,
          });
        a.stroke('M120 -40L330 -260M160 -26L372 -236', '#8a4a22', 15, {
          'stroke-linecap': 'round',
        });
      });
      if (a.tall)
        a.shade(a.h * 0.6, a.h * 0.8, '#7a1420', 1).rect(0, a.h * 0.8, a.w, a.h, '#7a1420');
    },
  },

  // Pastel: antennas that bloom.
  'signal-garden': {
    title: {
      font: 'Futura',
      weight: 400,
      color: '#5a2f6b',
      leading: 0.32,
      lines: [
        { text: 'signal garden', size: 'fit' },
        { text: '電波ガーデン', font: 'Hiragino Maru Gothic ProN', size: 0.6, color: '#e2558d' },
      ],
    },
    place: 'top',
    width: 0.76,
    maxHeight: 0.15,
    ink: '#5a2f6b',
    billing: '#ffffff',
    light: ['#5a2f6b', '#f2a3c7', '#fff2c9'],
    scene: (a) => {
      a.sky('#ffd9e8', '#ffeedd', '#d6f1ec');
      for (let i = 0; i < 30; i += 1)
        a.circle(a.next() * a.w, a.next() * a.h, a.between(8, 60), '#ffffff', { opacity: 0.4 });
      const bloom = (x: number, base: number, h: number, color: string) => {
        a.stroke(`M${x} ${base}Q${x + h * 0.06} ${base - h * 0.5} ${x} ${base - h}`, '#5e9c86', 8);
        a.stroke(`M${x - 34} ${base - h * 0.55}h68M${x - 24} ${base - h * 0.68}h48`, '#5e9c86', 6);
        for (let i = 0; i < 8; i += 1)
          a.oval(x, base - h - 30, 15, 32, color, {
            transform: `rotate(${i * 45} ${x} ${base - h})`,
            stroke: '#ffffff',
            'stroke-width': 2,
          });
        a.circle(x, base - h, 17, '#ffe07a');
        for (let i = 1; i < 4; i += 1)
          a.stroke(
            `M${x - 40 - i * 17} ${base - h - 52 - i * 7}A${60 + i * 18} ${60 + i * 18} 0 0 1 ${x + 40 + i * 17} ${base - h - 52 - i * 7}`,
            color,
            5,
            { opacity: 0.75 - i * 0.18, 'stroke-linecap': 'round' }
          );
      };
      const base = a.h * 0.98;
      for (let i = 0; i < 9; i += 1)
        bloom(
          (i + 0.5) * (a.w / 9),
          base,
          a.between(a.h * 0.32, a.h * 0.6),
          ['#ff8fb8', '#a98bea', '#6fc6d8', '#ffab7a'][i % 4]
        );
      const y = a.h * (a.tall ? 0.56 : 0.56);
      portrait(a, a.fx - 170, y, 370, {
        hair: '#ff8fb8',
        shine: '#ffd3e4',
        shade: '#c4527f',
        eyes: '#5f7fe0',
        cloth: '#ffffff',
        trim: '#6fc6d8',
        style: 'long',
        mood: 'happy',
      });
      portrait(
        a,
        a.fx + 180,
        y + 20,
        370,
        {
          hair: '#6f6ad6',
          shine: '#b9b5ff',
          shade: '#403a96',
          eyes: '#e2558d',
          cloth: '#ffffff',
          trim: '#ff8fb8',
          style: 'bob',
          mood: 'calm',
        },
        -1
      );
      for (let i = 0; i < 10; i += 1)
        a.circle(
          a.next() * a.w,
          base - a.between(0, 60),
          a.between(50, 110),
          ['#7dbb9f', '#94ccb0', '#6aa88d'][i % 3]
        );
      a.shade(a.h * 0.85, a.h, '#5a2f6b', 0.85);
    },
  },

  'iron-kettle-knights': kettle(
    'IRON KETTLE',
    'KNIGHTS',
    '鉄瓶騎士団',
    '#20222c',
    '#c4302b',
    '#ffcf6a'
  ),
  'iron-kettle-knights-boiling-point': kettle(
    'BOILING POINT',
    'IRON KETTLE KNIGHTS',
    '沸点篇',
    '#2a0b0d',
    '#ff6a2a',
    '#ffffff'
  ),
};

function kettle(
  first: string,
  second: string,
  native: string,
  dark: string,
  hot: string,
  light: string
): Artwork {
  return {
    title: {
      font: 'Avenir Next Condensed',
      weight: 900,
      color: light,
      leading: 0.16,
      lines: [
        { text: first, size: 'fit', style: 'italic' },
        { text: second, size: 'fit', style: 'italic', color: '#ffffff' },
        { text: native, font: 'Hiragino Mincho ProN', weight: 600, size: 0.6, color: hot },
      ],
    },
    place: 'bottom',
    width: 0.78,
    maxHeight: 0.24,
    ink: '#ffffff',
    light: [dark, hot, light],
    scene: (a) => {
      a.fill(dark);
      const y = a.h * (a.tall ? 0.42 : 0.52);
      a.path(`M0 ${a.h * 0.3}L${a.w} ${a.h * 0.02}V${a.h * 0.66}L0 ${a.h * 0.92}Z`, hot);
      a.path(`M0 ${a.h * 0.36}L${a.w} ${a.h * 0.08}V${a.h * 0.12}L0 ${a.h * 0.4}Z`, light, {
        opacity: 0.85,
      });
      speedLines(a, a.fx, y, 420, dark, 70);
      const steel: Look = {
        hair: '#8b95a8',
        shine: '#eef3fa',
        shade: '#4d566b',
        eyes: '#ffb52e',
        cloth: '#5a6378',
        trim: '#d9a441',
        style: 'helmet',
        mood: 'fierce',
      };
      a.group({ transform: `translate(${a.fx + 250} ${y - 20}) rotate(24)` }, () => {
        a.path('M-15 340V-330L0 -400L15 -330V340Z', '#eef3fa', { stroke: INK, 'stroke-width': 6 })
          .path('M0 -400L15 -330V340H0Z', '#8b95a8')
          .rect(-76, 180, 152, 22, '#d9a441', { stroke: INK, 'stroke-width': 6 });
      });
      portrait(a, a.fx - 30, y + 20, 480, steel);
      a.group({ filter: a.blur(18), opacity: 0.7 }, () => {
        for (let i = 0; i < 16; i += 1)
          a.circle(
            a.fx + a.between(-520, 520),
            a.h * (a.tall ? a.between(0.62, 0.78) : a.between(0.9, 1)),
            a.between(40, 110),
            i % 3 ? '#ffffff' : light
          );
      });
      for (let i = 0; i < 50; i += 1)
        a.circle(a.fx + a.between(-600, 600), a.next() * a.h, a.between(2, 8), light, {
          opacity: a.between(0.3, 0.9),
        });
      if (a.tall) a.shade(a.h * 0.6, a.h * 0.8, dark, 1).rect(0, a.h * 0.8, a.w, a.h, dark);
      else a.shade(a.h * 0.75, a.h, dark, 0.9);
    },
  };
}

/** Endless sky, one towering cloud, letters in the wind. */
function cloudPost(native: string, second: string, sky: [string, string, string, string]): Artwork {
  return {
    title: {
      font: 'Avenir Next',
      weight: 700,
      color: '#ffffff',
      leading: 0.26,
      lines: [
        { text: native, font: 'Hiragino Maru Gothic ProN', weight: 400, size: 'fit' },
        { text: second, size: 'fit', spacing: 60 },
      ],
    },
    place: 'top',
    width: 0.8,
    maxHeight: 0.18,
    ink: '#ffffff',
    billing: sky[0],
    light: [sky[0], sky[2], '#fff6dc'],
    scene: (a) => {
      a.sky(...sky);
      const puff = (x: number, y: number, k: number) => {
        const lumps = [
          [0, -330, 100],
          [-90, -260, 110],
          [90, -270, 120],
          [-150, -160, 130],
          [20, -170, 170],
          [170, -150, 130],
          [-240, -50, 130],
          [-80, -40, 170],
          [120, -30, 170],
          [270, -40, 120],
        ] as const;
        for (const [dx, dy, r] of lumps)
          a.circle(x + dx * k + 14, y + dy * k + 26, r * k, '#a8d3ea');
        for (const [dx, dy, r] of lumps) a.circle(x + dx * k, y + dy * k, r * k, '#ffffff');
        for (const [dx, dy, r] of lumps.slice(3))
          a.circle(x + dx * k + 20 * k, y + (dy + 44) * k, r * k * 0.72, '#dbf0f8', {
            opacity: 0.7,
          });
      };
      puff(a.fx + 170, a.h * 0.74, 1.7);
      puff(a.fx - 420, a.h * 0.84, 0.9);
      a.group({ transform: `translate(${a.fx + 230} ${a.h * 0.4}) scale(0.95)` }, () => {
        a.rect(-90, -80, 180, 110, '#fff0d2', { stroke: INK, 'stroke-width': 4 }).path(
          'M-112 -74L0 -160L112 -74Z',
          '#d9483b',
          { stroke: INK, 'stroke-width': 4 }
        );
        a.rect(-22, -34, 44, 64, '#7a4a2a', { stroke: INK, 'stroke-width': 4 })
          .rect(-70, -40, 32, 32, '#8fd0ee', { stroke: INK, 'stroke-width': 4 })
          .rect(38, -40, 32, 32, '#8fd0ee', { stroke: INK, 'stroke-width': 4 });
        a.rect(118, -40, 34, 50, '#d9483b', { rx: 14, stroke: INK, 'stroke-width': 4 }).rect(
          126,
          -24,
          18,
          5,
          INK
        );
      });
      const y = a.h * (a.tall ? 0.62 : 0.58);
      portrait(a, a.fx - 130, y, 370, {
        hair: '#7a4a2a',
        shine: '#c98a52',
        shade: '#4f2d18',
        eyes: '#2f86b5',
        cloth: '#28527a',
        trim: '#ffd34d',
        style: 'bob',
        mood: 'happy',
        mark: '#d9483b',
      });
      a.path(
        `M${a.fx - 330} ${y + 330}L${a.fx + 60} ${y + 520}L${a.fx + 40} ${y + 640}H${a.fx - 420}Z`,
        '#a8652f',
        { stroke: INK, 'stroke-width': 5 }
      );
      for (let i = 0; i < 15; i += 1) {
        const [lx, ly] = [a.fx + a.between(-480, 500), a.h * a.between(a.tall ? 0.3 : 0.2, 0.9)];
        if (Math.abs(lx - a.fx + 130) < 250 && ly > y - 230) continue;
        a.group(
          {
            transform: `translate(${lx} ${ly}) rotate(${a.between(-50, 50)}) scale(${a.between(0.5, 1.15)})`,
          },
          () =>
            a
              .rect(-42, -28, 84, 56, '#fffdf3', { stroke: INK, 'stroke-width': 3 })
              .stroke('M-42 -28L0 6L42 -28', INK, 3)
              .circle(0, 6, 7, '#d9483b')
        );
      }
      a.shade(a.h * 0.88, a.h, '#ffffff', 0.85);
    },
  };
}
