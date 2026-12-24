import { Artwork } from './artwork';
import { Draw } from './draw';
import { hash } from './random';

type Light = [dark: string, middle: string, bright: string];
type Shot = (a: Draw, light: Light) => void;

/** Camera set-ups for episode pictures. The colours come from the series, the staging from here. */
const shots: Shot[] = [
  // Someone waits at a window.
  (a, [dark, middle, bright]) => {
    a.sky(dark, dark);
    const x = a.between(700, 1100);
    a.rect(
      x,
      170,
      560,
      620,
      a.lin([
        [0, middle],
        [1, bright],
      ])
    ).glow(x + 280, 480, 800, bright, 0.5);
    for (const i of [0, 1, 2]) a.rect(x + i * 273, 170, 14, 620, dark);
    a.rect(x, 470, 560, 12, dark);
    a.poly(
      [
        [x, 790],
        [x + 560, 790],
        [x + 260, 1080],
        [x - 700, 1080],
      ],
      bright,
      { opacity: 0.22 }
    );
    a.person(x + a.between(140, 420), 960, 620, dark, {
      long: a.next() > 0.5,
      bun: a.next() > 0.5,
    });
    a.path(`M${x - 60} 150Q${x + 40} 500 ${x - 90} 900H${x - 220}V150Z`, middle, { opacity: 0.45 });
  },
  // Two people, one lamp.
  (a, [dark, middle, bright]) => {
    a.fill(
      a.rad(
        [
          [0, middle],
          [0.7, dark],
          [1, dark],
        ],
        0.5,
        0.42,
        0.65
      )
    );
    a.stroke('M960 0V250', dark, 8).path('M840 330Q860 240 960 236Q1060 240 1080 330Z', dark);
    a.glow(960, 350, 520, bright, 0.95).poly(
      [
        [850, 330],
        [1070, 330],
        [1450, 800],
        [470, 800],
      ],
      bright,
      { opacity: 0.2 }
    );
    a.profile(560, 470, 430, dark).profile(1370, 480, 420, dark, { flip: 1 });
    a.path(
      'M250 1080Q300 760 560 740Q760 770 780 1080ZM1140 1080Q1170 770 1370 740Q1620 760 1680 1080Z',
      dark
    );
    a.rect(300, 830, 1320, 26, dark).rect(300, 856, 1320, 224, dark);
    for (const x of [820, 1080])
      a.path(`M${x - 34} 760H${x + 34}L${x + 26} 830H${x - 26}Z`, bright, { opacity: 0.8 });
  },
  // Corridor towards the light.
  (a, [dark, middle, bright]) => {
    const [x, y] = [a.between(760, 1160), 470];
    a.fill(dark)
      .poly(
        [
          [0, 0],
          [x - 120, y - 170],
          [x - 120, y + 190],
          [0, 1080],
        ],
        middle,
        { opacity: 0.5 }
      )
      .poly(
        [
          [1920, 0],
          [x + 120, y - 170],
          [x + 120, y + 190],
          [1920, 1080],
        ],
        middle,
        { opacity: 0.32 }
      );
    a.rect(x - 120, y - 170, 240, 360, bright).glow(x, y, 560, bright, 0.8);
    a.poly(
      [
        [x - 120, y + 190],
        [x + 120, y + 190],
        [x + 620, 1080],
        [x - 620, 1080],
      ],
      bright,
      { opacity: 0.25 }
    );
    for (let i = 1; i < 5; i += 1) {
      const t = i / 5;
      for (const s of [-1, 1]) {
        const px = x + s * (120 + (s < 0 ? x - 120 : 1800 - x) * t * t);
        const w = 26 + 90 * t * t;
        a.poly(
          [
            [px, y - 90 - 330 * t * t],
            [px + s * w, y - 100 - 390 * t * t],
            [px + s * w, y + 210 + 560 * t * t],
            [px, y + 200 + 500 * t * t],
          ],
          dark,
          { opacity: 0.85 }
        );
      }
    }
    a.person(x + 10, y + 270, 330, dark, { long: true });
  },
  // Headlights in the hills.
  (a, [dark, middle, bright]) => {
    a.sky(dark, middle, bright).stars(70, 400);
    a.ridge(620, 260, 0.5, middle, { opacity: 0.9 }).ridge(760, 200, 0.5, dark, { opacity: 0.75 });
    a.swell(860, 30, 1, dark);
    a.path('M-20 1080Q500 860 900 850T1960 700L1960 730Q1300 900 1000 910T420 1080Z', middle, {
      opacity: 0.55,
    });
    const x = a.between(760, 1100);
    a.glow(x + 200, 800, 380, bright, 0.9).poly(
      [
        [x + 100, 826],
        [x + 760, 700],
        [x + 800, 880],
        [x + 100, 846],
      ],
      bright,
      { opacity: 0.4 }
    );
    a.path(
      `M${x - 160} 850V816Q${x - 150} 800 ${x - 110} 796L${x - 70} 752H${x + 30}L${x + 76} 798L${x + 110} 812V850Z`,
      dark
    )
      .circle(x - 100, 854, 27, dark)
      .circle(x + 56, 854, 27, dark);
  },
  // Something on the desk is still switched on.
  (a, [dark, middle, bright]) => {
    a.fill(
      a.rad(
        [
          [0, middle],
          [1, dark],
        ],
        0.4,
        0.4,
        0.8
      )
    );
    a.group({ filter: a.blur(26), opacity: 0.8 }, () => {
      for (let i = 0; i < 12; i += 1)
        a.circle(a.next() * 1920, a.next() * 560, a.between(20, 90), i % 2 ? bright : middle);
    });
    a.rect(0, 800, 1920, 280, dark);
    const x = a.between(560, 900);
    a.rect(x, 460, 620, 350, dark, { rx: 30 }).rect(x + 14, 474, 592, 322, middle, {
      rx: 24,
      opacity: 0.45,
    });
    a.circle(x + 170, 640, 118, dark).circle(x + 170, 640, 100, middle, { opacity: 0.6 });
    for (let i = 0; i < 6; i += 1)
      a.circle(x + 170, 640, 18 + i * 15, 'none', { stroke: dark, 'stroke-width': 5 });
    a.rect(x + 330, 540, 230, 74, bright, { rx: 8 })
      .glow(x + 445, 577, 330, bright, 0.7)
      .rect(x + 330 + a.between(30, 190), 540, 7, 74, '#d8322a');
    for (let i = 0; i < 9; i += 1) a.rect(x + 348 + i * 24, 596, 3, 12, dark);
    a.circle(x + 380, 702, 32, dark)
      .circle(x + 500, 702, 32, dark)
      .stroke(`M${x + 520} 460L${x + 700} 150`, dark, 9);
    a.path(
      `M${x - 260} 740H${x - 120}V790Q${x - 124} 826 ${x - 160} 828H${x - 220}Q${x - 256} 826 ${x - 260} 790ZM${x - 120} 756q50 0 46 30t-50 24`,
      dark
    );
  },
  // The door was locked.
  (a, [dark, middle, bright]) => {
    const x = a.between(820, 1180);
    a.fill(dark).glow(x, 520, 900, middle, 0.8);
    a.rect(x - 190, 190, 380, 700, bright).poly(
      [
        [x - 190, 890],
        [x + 190, 890],
        [x + 620, 1080],
        [x - 820, 1080],
      ],
      bright,
      { opacity: 0.55 }
    );
    a.person(x - 10, 892, 540, dark, { hat: a.next() > 0.4, long: true });
    a.poly(
      [
        [x - 60, 892],
        [x + 60, 892],
        [x - 90, 1080],
        [x - 380, 1080],
      ],
      dark,
      { opacity: 0.85 }
    );
    a.poly(
      [
        [x + 190, 190],
        [x + 400, 110],
        [x + 400, 1000],
        [x + 190, 890],
      ],
      middle
    );
  },
  // Low sun over water.
  (a, [dark, middle, bright]) => {
    a.sky(dark, middle, bright);
    const x = a.between(500, 1400);
    a.glow(x, 560, 520, '#ffffff', 0.55).circle(x, 560, 92, '#ffffff', { opacity: 0.92 });
    a.rect(
      0,
      640,
      1920,
      440,
      a.lin([
        [0, bright],
        [0.3, middle],
        [1, dark],
      ])
    ).glitter(x, 646, 960, 420, '#ffffff', 120);
    a.path('M0 1080V960Q500 900 900 960T1920 940V1080Z', dark);
    a.person(x - 260, 970, 330, dark, { dress: a.next() > 0.5, long: true }).birds(
      x + 260,
      330,
      8,
      480,
      dark
    );
  },
  // Between the trees.
  (a, [dark, middle, bright]) => {
    a.sky(middle, bright, middle);
    const x = a.between(760, 1200);
    a.glow(x, 520, 640, '#ffffff', 0.5);
    for (let layer = 0; layer < 3; layer += 1) {
      for (let i = 0; i < 15 - layer * 3; i += 1) {
        const tx = a.next() * 1920;
        if (Math.abs(tx - x) < 90 + layer * 120) continue;
        const w = 14 + layer * 24;
        a.rect(tx - w / 2, 0, w, 1080, dark, { opacity: 0.35 + layer * 0.32 });
      }
      a.fog(800 + layer * 60, 120, bright, 0.35);
    }
    a.swell(930, 16, 2, dark);
    a.person(x, 950, 340, dark, { child: a.next() > 0.6 });
  },
  // Rooftops, one light.
  (a, [dark, middle, bright]) => {
    a.sky(dark, middle, bright);
    a.circle(a.between(400, 1500), 260, 96, '#ffffff', { opacity: 0.85 });
    a.group({ opacity: 0.5 }, () => a.skyline(820, 420, middle));
    a.skyline(1000, 460, dark, { colors: [bright, '#fff3cf'], density: 0.13 });
    a.rect(0, 940, 1920, 140, dark).person(a.between(500, 1400), 944, 270, dark, { long: true });
  },
  // Face to face.
  (a, [dark, middle, bright]) => {
    a.fill(
      a.rad(
        [
          [0, bright],
          [0.5, middle],
          [1, dark],
        ],
        0.5,
        0.45,
        0.7
      )
    );
    a.profile(590, 480, 680, dark).profile(1330, 500, 640, dark, { flip: 1, opacity: 0.94 });
    a.path(
      'M60 1080Q160 860 480 830Q760 840 830 1080ZM1100 1080Q1170 860 1420 830Q1740 850 1860 1080Z',
      dark
    );
  },
  // From the back row.
  (a, [dark, middle, bright]) => {
    a.fill(dark)
      .glow(960, 380, 900, middle, 0.9)
      .rect(480, 170, 960, 470, bright, { rx: 10 })
      .glow(960, 400, 760, bright, 0.5);
    a.person(960 + a.between(-240, 240), 640, 330, dark, { dress: a.next() > 0.5 });
    for (let row = 0; row < 3; row += 1)
      for (let i = 0; i < 12 - row * 2; i += 1) {
        const r = 44 + row * 24;
        const x = (i + 0.5 + (row % 2) * 0.4) * (1920 / (12 - row * 2));
        const y = 800 + row * 110 + a.between(-16, 16);
        a.circle(x, y, r, dark).rect(x - r * 1.6, y + r * 0.8, r * 3.2, 400, dark, { rx: r });
      }
  },
  // Two umbrellas.
  (a, [dark, middle, bright]) => {
    a.sky(dark, middle, dark);
    a.group({ filter: a.blur(22), opacity: 0.85 }, () => {
      for (let i = 0; i < 18; i += 1)
        a.circle(a.next() * 1920, a.between(200, 700), a.between(20, 70), i % 3 ? bright : middle);
    });
    a.rect(0, 860, 1920, 220, dark, { opacity: 0.85 });
    for (const x of [a.between(640, 800), a.between(1060, 1240)]) {
      a.person(x, 990, 560, dark, { long: true })
        .path(
          `M${x - 230} 520Q${x - 200} 330 ${x} 320Q${x + 200} 330 ${x + 230} 520Q${x + 150} 480 ${x + 76} 520Q${x} 480 ${x - 76} 520Q${x - 150} 480 ${x - 230} 520Z`,
          dark
        )
        .stroke(`M${x} 330V700`, dark, 9);
    }
    a.rain(330, '#ffffff', 80, 0.12, 0.35);
  },
  // Empty chair.
  (a, [dark, middle, bright]) => {
    a.fill(middle).rect(0, 760, 1920, 320, dark, { opacity: 0.8 });
    const x = a.between(760, 1160);
    a.glow(x + 330, 330, 520, bright, 0.95)
      .stroke(`M${x + 330} 330V860`, dark, 13)
      .path(`M${x + 230} 390L${x + 270} 230H${x + 390}L${x + 430} 390Z`, bright)
      .oval(x + 330, 866, 90, 14, dark);
    a.path(
      `M${x - 170} 480Q${x - 160} 390 ${x - 60} 386H${x + 60}Q${x + 150} 390 ${x + 160} 480V690H${x + 200}V840H${x + 160}V890H${x + 130}V840H${x - 140}V890H${x - 170}V840H${x - 210}V690H${x - 170}Z`,
      dark
    );
    a.rect(300, 190, 230, 300, dark)
      .rect(320, 210, 190, 260, bright, { opacity: 0.5 })
      .profile(415, 350, 170, dark);
  },
  // Lone tree.
  (a, [dark, middle, bright]) => {
    a.sky(middle, bright);
    const x = a.between(560, 1360);
    a.glow(x, 560, 760, '#ffffff', 0.45).swell(820, 40, 0.8, dark);
    a.stroke(
      `M${x} 850C${x - 10} 700 ${x + 20} 600 ${x} 480M${x} 640L${x - 150} 470M${x + 6} 600L${x + 160} 440M${x} 520L${x - 70} 360M${x} 500L${x + 60} 340`,
      dark,
      24,
      { 'stroke-linecap': 'round' }
    );
    for (let i = 0; i < 26; i += 1)
      a.circle(x + a.between(-230, 230), a.between(260, 500), a.between(34, 84), dark, {
        opacity: 0.92,
      });
    a.stroke(`M${x + 130} 470V760M${x + 200} 470V760M${x + 124} 762H${x + 206}`, dark, 7);
    a.person(x - 330, 850, 210, dark, { child: true, dress: a.next() > 0.5 }).birds(
      x + 400,
      250,
      9,
      460,
      dark
    );
  },
];

export const SHOT_COUNT = shots.length;

/** One episode picture; every fourth one is a frame from the main scene of the series. */
export const drawStill = (id: string, art: Artwork, episode: number): Draw => {
  const a = new Draw(1920, 1080, `${id}/${episode}`);
  if (episode % 4 === 1) {
    const zoom = a.between(1.25, 1.9);
    const inside = (at: number, length: number) =>
      Math.min(length - length / 2 / zoom, Math.max(length / 2 / zoom, at * length));
    const x = inside(a.between(0.55, 0.72), 1920);
    const y = inside(a.between(0.4, 0.6), 1080);
    a.group({ transform: `translate(${960 - x * zoom} ${540 - y * zoom}) scale(${zoom})` }, () =>
      art.scene(a)
    );
  } else {
    const start = hash(id) % shots.length;
    shots[(start + episode * 5) % shots.length](a, art.light ?? ['#14181f', '#4a5c70', '#ffd9a0']);
  }
  a.vignette(0.35);
  return a;
};
