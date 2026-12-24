import { Artwork } from './artwork';

/** Film artwork, first half. Every scene is its own composition and technique. */
export const filmsA: Record<string, Artwork> = {
  // Flat layered landscape whose hills carry contour lines, under a sky with a map grid.
  'the-last-cartographer': {
    title: {
      font: 'Copperplate',
      weight: 700,
      color: '#fdf0d2',
      lines: [
        { text: 'THE LAST', size: 0.5, spacing: 220 },
        { text: 'CARTOGRAPHER', size: 'fit' },
      ],
    },
    place: 'top',
    ink: '#fdf0d2',
    scene: (a) => {
      a.sky('#123c46', '#2b6d6c', '#e9a35c', '#f8d79a');
      const hy = a.h * 0.6;
      for (let i = 1; i < 9; i += 1) {
        a.stroke(
          `M0 ${hy - i * 110}Q${a.w / 2} ${hy - i * 110 - 60} ${a.w} ${hy - i * 110}`,
          '#fff',
          1.4,
          { opacity: 0.16 }
        );
      }
      for (let i = -8; i <= 8; i += 1) {
        a.stroke(
          `M${a.fx + i * 70} ${hy}Q${a.fx + i * 150} ${hy - 400} ${a.fx + i * 260} 0`,
          '#fff',
          1.4,
          { opacity: 0.16 }
        );
      }
      a.glow(a.fx, hy - 90, 520, '#ffe9b0', 0.9);
      a.circle(a.fx, hy - 90, 165, '#fff3cf');
      a.ridge(hy + 30, 210, 0.52, '#c98a5b', { opacity: 0.8 });
      a.ridge(hy + 90, 190, 0.5, '#8d6a5a');
      const contour = (y: number, height: number, waves: number, fill: string, line: string) => {
        const shapes = a.next;
        a.swell(y, height, waves, fill);
        for (let i = 1; i < 12; i += 1) {
          const p = i * 24;
          a.stroke(
            `M0 ${y + p}C${a.w * 0.25} ${y + p - height * (1.4 - i * 0.1)} ${a.w * 0.45} ${y + p + height * 0.7} ${a.w * 0.6} ${y + p - 10}S${a.w * 0.9} ${y + p - height} ${a.w} ${y + p + shapes() * 10}`,
            line,
            2,
            { opacity: 0.4 }
          );
        }
      };
      contour(hy + 190, 55, 1.2, '#2f5a5a', '#8fc0aa');
      contour(hy + 330, 60, 0.9, '#173f48', '#5fa39a');
      const base = hy + 300;
      a.path(
        `M${a.fx - 40} ${a.h}L${a.fx - 70} ${base + 70}Q${a.fx - 40} ${base - 6} ${a.fx + 60} ${base}L${a.fx + 190} ${base + 14}L${a.fx + 150} ${base + 90}L${a.fx + 230} ${a.h}Z`,
        '#0b2229'
      );
      a.person(a.fx + 60, base + 6, 215, '#0b2229', { long: true, hat: true });
      a.stroke(`M${a.fx + 40} ${base - 118}L${a.fx + 120} ${base - 168}`, '#f3dfb0', 11, {
        'stroke-linecap': 'round',
      });
      a.birds(a.fx - 230, hy - 230, 7, 260, '#2a3b3d');
      a.shade(a.h * 0.82, a.h, '#06161b', 0.9);
    },
  },

  // Rain-soaked street, hot signs, reflections.
  'neon-monsoon': {
    title: {
      font: 'SignPainter',
      weight: 400,
      color: '#ffe3f4',
      glow: '#ff2d95',
      tilt: -7,
      leading: 0.02,
      lines: [{ text: 'Neon' }, { text: 'Monsoon', size: 1.12 }],
    },
    place: 'top',
    maxHeight: 0.3,
    ink: '#8ff3ff',
    scene: (a) => {
      a.sky('#0a0620', '#23104a', '#5b1660', '#170a2c');
      const street = a.h * 0.7;
      a.glow(a.fx, street - 180, 700, '#ff2d95', 0.6).glow(
        a.fx - 330,
        street - 420,
        460,
        '#16d9e3',
        0.4
      );
      a.skyline(street, a.h * 0.55, '#1b0d3d', {
        colors: ['#ff6fb5', '#5ce1ff', '#ffd36e'],
        density: 0.18,
      });
      const wall = (x0: number, x1: number, top: number, low: number) =>
        a.poly(
          [
            [x0, 0],
            [x1, top],
            [x1, low],
            [x0, a.h],
          ],
          '#0a0418'
        );
      wall(0, a.fx - 190, a.h * 0.22, street + 20);
      wall(a.w, a.fx + 210, a.h * 0.26, street + 20);
      const signs = ['#ff2d95', '#16e0e8', '#ffb52e', '#b14dff', '#ff5349'];
      for (let i = 0; i < 13; i += 1) {
        const left = i % 2 === 0;
        const t = a.next();
        const reach = left ? a.fx - 190 : a.w - a.fx - 210;
        const x = left ? reach * (0.3 + t * 0.62) : a.w - reach * (0.2 + t * 0.65);
        const y = a.h * (0.3 + a.next() * 0.28);
        const w = 24 + a.next() * 34;
        const h = 80 + a.next() * 170;
        const color = signs[i % signs.length];
        a.glow(x + w / 2, y + h / 2, h * 1.1, color, 0.5);
        a.rect(x, y, w, h, 'none', { stroke: color, 'stroke-width': 5, rx: 6 });
        for (let j = 0; j < h / 34 - 1; j += 1) {
          a.stroke(`M${x + 8} ${y + 20 + j * 32}h${w - 16}m${-(w - 16) / 2} 0v14`, '#fff', 4, {
            opacity: 0.9,
          });
        }
      }
      a.rect(
        0,
        street,
        a.w,
        a.h,
        a.lin([
          [0, '#3a1156'],
          [0.4, '#1a0a33'],
          [1, '#07030f'],
        ])
      );
      for (let i = 0; i < 70; i += 1) {
        const y = street + (a.h - street) * a.next();
        const l = 20 + a.next() * 160;
        a.rect(a.next() * a.w, y, l, 3 + a.next() * 5, signs[Math.floor(a.next() * 5)], {
          opacity: 0.12 + a.next() * 0.4,
          rx: 3,
        });
      }
      a.oval(
        a.fx,
        street + 180,
        150,
        220,
        a.rad([
          [0, '#ff7ac0', 0.5],
          [1, '#ff2d95', 0],
        ])
      );
      const feet = street + 150;
      a.person(a.fx, feet, 400, '#060210', { long: true });
      a.path(
        `M${a.fx - 160} ${feet - 385}Q${a.fx - 130} ${feet - 520} ${a.fx + 10} ${feet - 530}Q${a.fx + 160} ${feet - 520} ${a.fx + 180} ${feet - 385}Q${a.fx + 135} ${feet - 410} ${a.fx + 95} ${feet - 385}Q${a.fx + 50} ${feet - 412} ${a.fx + 10} ${feet - 387}Q${a.fx - 35} ${feet - 412} ${a.fx - 75} ${feet - 387}Q${a.fx - 120} ${feet - 410} ${a.fx - 160} ${feet - 385}Z`,
        '#0d0520'
      );
      a.stroke(
        `M${a.fx - 160} ${feet - 385}Q${a.fx - 130} ${feet - 520} ${a.fx + 10} ${feet - 530}Q${a.fx + 160} ${feet - 520} ${a.fx + 180} ${feet - 385}`,
        '#ff5fb0',
        5,
        { opacity: 0.9 }
      );
      a.stroke(`M${a.fx + 10} ${feet - 520}V${feet - 210}`, '#0d0520', 7);
      a.group({ transform: `translate(0 ${2 * feet + 6}) scale(1 -1)`, opacity: 0.35 }, () =>
        a.person(a.fx, feet, 330, '#060210', { long: true })
      );
      a.rain(420, '#bfefff', 70, 0.14, 0.33);
      a.vignette(0.55);
    },
  },

  // Nearly empty: a planet's edge, one tiny capsule.
  'a-quiet-orbit': {
    title: {
      font: 'Futura',
      weight: 400,
      color: '#eef4ff',
      leading: 0.7,
      lines: [
        { text: 'A QUIET', spacing: 620, size: 'fit' },
        { text: 'ORBIT', spacing: 900 },
      ],
    },
    place: 'middle',
    width: 0.62,
    ink: '#9fb4d6',
    scene: (a) => {
      a.fill('#03050c').stars(260, a.h, '#dfe9ff', 2.4);
      const r = a.tall ? 1250 : 1500;
      const cy = a.h * 0.74 + r;
      a.circle(
        a.fx,
        cy,
        r + 60,
        a.rad([
          [0.9, '#3b8bff', 0],
          [0.955, '#5fb4ff', 0.6],
          [1, '#5fb4ff', 0],
        ])
      );
      a.circle(
        a.fx,
        cy,
        r,
        a.lin([
          [0, '#bfe6ff'],
          [0.03, '#3f86c9'],
          [0.14, '#0e2f5e'],
          [0.35, '#040914'],
        ])
      );
      a.group({ 'clip-path': a.clip(`<circle cx="${a.fx}" cy="${cy}" r="${r - 14}"/>`) }, () =>
        a.group({ opacity: 0.35, filter: a.blur(9) }, () => {
          for (let i = 0; i < 26; i += 1)
            a.oval(
              a.fx + a.between(-900, 900),
              a.h * 0.8 + a.between(0, 300),
              a.between(60, 240),
              a.between(4, 16),
              '#fff'
            );
        })
      );
      a.glow(a.fx + 260, a.h * 0.75, 300, '#fff3d6', 0.95).circle(
        a.fx + 260,
        a.h * 0.752,
        17,
        '#fff'
      );
      const [x, y] = [a.fx - 150, a.h * 0.63];
      a.group({ transform: `rotate(-14 ${x} ${y})` }, () => {
        a.rect(x - 92, y - 9, 62, 18, '#4b6ea6').rect(x + 30, y - 9, 62, 18, '#4b6ea6');
        a.path(
          `M${x - 22} ${y + 20}L${x - 13} ${y - 20}H${x + 13}L${x + 22} ${y + 20}Z`,
          '#e8edf6'
        ).circle(x, y - 2, 5, '#ffcf7a');
      });
    },
  },

  // Tiled wall in Lisbon blue with one tile out of place.
  'the-lisbon-forgery': {
    title: {
      font: 'Futura',
      weight: 700,
      color: '#fff7e6',
      align: 'left',
      leading: 0.16,
      lines: [{ text: 'THE LISBON', size: 0.62 }, { text: 'FORGERY' }],
    },
    place: 'bottom',
    tagline: false,
    ink: '#fff7e6',
    scene: (a) => {
      const t = 160;
      const motif = `<rect width="${t}" height="${t}" fill="#f6f1e2"/><g fill="none" stroke="#1f4fa3" stroke-width="9"><circle cx="0" cy="0" r="58"/><circle cx="${t}" cy="0" r="58"/><circle cx="0" cy="${t}" r="58"/><circle cx="${t}" cy="${t}" r="58"/></g><path d="M80 22Q98 62 138 80Q98 98 80 138Q62 98 22 80Q62 62 80 22Z" fill="#1f4fa3"/><circle cx="80" cy="80" r="13" fill="#f2b632"/><g fill="#5f8bd3"><circle cx="0" cy="0" r="28"/><circle cx="${t}" cy="0" r="28"/><circle cx="0" cy="${t}" r="28"/><circle cx="${t}" cy="${t}" r="28"/></g><rect width="${t}" height="${t}" fill="none" stroke="#c9c2ab" stroke-width="4"/>`;
      a.fill(a.tile(t, t, motif));
      a.fill(
        a.lin([
          [0, '#0b1f4a', 0.05],
          [0.55, '#0b1f4a', 0.1],
          [1, '#0b1f4a', 0.6],
        ])
      );
      const x = a.tall ? 480 : 1280;
      const y = a.tall ? 480 : 320;
      a.rect(x, y, t, t, '#3b2a1d').rect(x + 8, y + 8, t - 8, t - 8, '#1d130c');
      a.group(
        {
          transform: `translate(${x + 24} ${y + 62}) rotate(17)`,
          filter: a.shadow(14, 18, 12, 0.55),
        },
        () => {
          a.rect(0, 0, t, t, '#fbeedd').rect(0, 0, t, t, 'none', {
            stroke: '#c9b48f',
            'stroke-width': 4,
          });
          a.path('M80 22Q98 62 138 80Q98 98 80 138Q62 98 22 80Q62 62 80 22Z', '#d8402f').circle(
            80,
            80,
            13,
            '#fff'
          );
        }
      );
      const by = a.tall ? 1020 : 820;
      const tx = a.tall ? 90 : 760;
      a.rect(0, by, a.w, a.h - by, '#14285a').rect(0, by, a.w, 14, '#f2b632');
      a.group(
        { transform: `translate(${tx} ${by - 292})`, filter: a.shadow(0, 14, 14, 0.4) },
        () => {
          a.rect(0, 70, 520, 190, '#f2b632', { rx: 18 })
            .rect(-8, 48, 536, 30, '#d99a1b', { rx: 14 })
            .rect(0, 175, 520, 18, '#fff7e6');
          for (let i = 0; i < 6; i += 1) a.rect(26 + i * 80, 92, 62, 70, '#17305f', { rx: 6 });
          a.person(140, 176, 82, '#0a1633', { hat: true }).person(372, 176, 78, '#0a1633', {
            bun: true,
          });
          a.circle(118, 266, 30, '#1b1b22')
            .circle(402, 266, 30, '#1b1b22')
            .circle(118, 266, 11, '#8a8a92')
            .circle(402, 266, 11, '#8a8a92');
          a.stroke('M250 48L320 -60M330 48L320 -60', '#1b1b22', 6);
        }
      );
      a.stroke(`M0 ${by - 354}H${a.w}`, '#1b1b22', 4);
    },
  },

  // Folk horror: a figure wades out under a red halo.
  'saint-of-the-shallows': {
    title: {
      font: 'Luminari',
      color: '#f1e3c4',
      leading: 0.18,
      lines: [
        { text: 'Saint', size: 1.3 },
        { text: 'of the', size: 0.42 },
        { text: 'Shallows', size: 1.15 },
      ],
    },
    place: 'bottom',
    ink: '#d7c7a2',
    scene: (a) => {
      a.sky('#0c1413', '#1c3431', '#4a6459', '#a9a383');
      const hy = a.h * 0.55;
      a.circle(a.fx, hy - 250, 236, '#a5231b').circle(a.fx, hy - 250, 236, 'none', {
        stroke: '#e9b866',
        'stroke-width': 7,
      });
      for (let i = 0; i < 48; i += 1) {
        const v = (i / 48) * 6.283;
        const [r0, r1] = [258, i % 2 ? 330 : 296];
        a.stroke(
          `M${a.fx + Math.cos(v) * r0} ${hy - 250 + Math.sin(v) * r0}L${a.fx + Math.cos(v) * r1} ${hy - 250 + Math.sin(v) * r1}`,
          '#e9b866',
          4,
          { opacity: 0.85 }
        );
      }
      a.fog(hy - 10, 150, '#b9b79d', 0.6);
      a.rect(
        0,
        hy,
        a.w,
        a.h - hy,
        a.lin([
          [0, '#8c9684'],
          [0.15, '#3d5750'],
          [1, '#07100f'],
        ])
      );
      a.glitter(a.fx, hy + 10, a.h * 0.85, 420, '#d9574a', 120);
      for (let i = 0; i < 9; i += 1) {
        const x = a.fx + (i - 4) * 170 + a.between(-30, 30);
        if (Math.abs(i - 4) < 1) continue;
        a.stroke(`M${x} ${hy + 60}V${hy - 120 - a.next() * 90}m-26 34h52`, '#141d1b', 9);
      }
      a.person(a.fx, hy + 120, 440, '#080d0c', { dress: true });
      a.path(
        `M${a.fx - 46} ${hy - 332}Q${a.fx} ${hy - 385} ${a.fx + 46} ${hy - 332}L${a.fx + 66} ${hy - 170}Q${a.fx} ${hy - 200} ${a.fx - 66} ${hy - 170}Z`,
        '#080d0c'
      );
      a.stroke(
        `M${a.fx - 46} ${hy - 220}L${a.fx - 180} ${hy - 310}M${a.fx + 46} ${hy - 220}L${a.fx + 180} ${hy - 310}`,
        '#080d0c',
        22,
        { 'stroke-linecap': 'round' }
      );
      a.oval(a.fx, hy + 112, 150, 16, '#a9b3a0', { opacity: 0.6 }).rect(
        a.fx - 200,
        hy + 112,
        400,
        60,
        a.lin([
          [0, '#3d5750'],
          [1, '#3d5750', 0],
        ])
      );
      a.shade(a.h * 0.6, a.h, '#050a09', 0.95);
    },
  },

  // Giallo: red curtain, profile, a spotlight that ends in a blade.
  'the-understudys-knife': {
    title: {
      font: 'Bodoni 72',
      weight: 700,
      color: '#fff4df',
      leading: 0.2,
      align: 'left',
      lines: [
        { text: 'The', size: 0.5, style: 'italic' },
        { text: 'Understudy’s', size: 0.78 },
        { text: 'KNIFE', size: 'fit' },
      ],
    },
    place: 'bottom',
    ink: '#fff4df',
    scene: (a) => {
      a.fill('#5d0710');
      const folds = 22;
      for (let i = 0; i < folds; i += 1) {
        const w = a.w / folds;
        a.rect(
          i * w,
          0,
          w + 1,
          a.h,
          a.lin(
            [
              [0, '#3a0209'],
              [0.35, '#c3172a'],
              [0.55, '#e0303f'],
              [1, '#3a0209'],
            ],
            [0, 0],
            [1, 0]
          )
        );
      }
      a.fill(
        a.rad(
          [
            [0, '#ff5a4a', 0.35],
            [0.5, '#7a0714', 0.1],
            [1, '#120003', 0.85],
          ],
          a.fx / a.w,
          0.35,
          0.7
        )
      );
      a.poly(
        [
          [a.fx - 40, 0],
          [a.fx + 60, 0],
          [a.fx + 330, a.h * 0.92],
          [a.fx - 130, a.h * 0.7],
        ],
        a.lin([
          [0, '#fffbe0', 0.75],
          [1, '#fff2b8', 0.12],
        ])
      );
      const s = a.tall ? 640 : 700;
      a.circle(a.fx - 60 - s * 0.42, a.h * 0.43 - s * 0.3, s * 0.17, '#0d0003');
      a.profile(a.fx - 60, a.h * 0.43, s, '#0d0003');
      a.path(
        `M${a.fx - 60 - s * 0.62} ${a.h}V${a.h * 0.43 + s * 0.78}Q${a.fx - 60 - s * 0.55} ${a.h * 0.43 + s * 0.6} ${a.fx - 60 - s * 0.2} ${a.h * 0.43 + s * 0.52}L${a.fx + s * 0.25} ${a.h * 0.43 + s * 0.6}Q${a.fx + s * 0.42} ${a.h * 0.43 + s * 0.72} ${a.fx + s * 0.44} ${a.h}Z`,
        '#0d0003'
      );
      const [kx, ky] = [a.fx + s * 0.5, a.h * 0.6];
      a.group({ transform: `rotate(14 ${kx} ${ky})` }, () => {
        a.path(
          `M${kx - 24} ${ky}V${ky - 330}Q${kx + 6} ${ky - 420} ${kx + 26} ${ky - 470}V${ky}Z`,
          a.lin(
            [
              [0, '#ffffff'],
              [0.5, '#b9c3cc'],
              [1, '#eef3f6'],
            ],
            [0, 0],
            [1, 0]
          )
        );
        a.rect(kx - 38, ky, 78, 16, '#d8ab4e', { rx: 6 }).rect(
          kx - 22,
          ky + 16,
          46,
          150,
          '#1b0508',
          { rx: 12 }
        );
      });
      a.shade(a.h * 0.62, a.h, '#140104', 0.95);
    },
  },

  // Swiss grid of eleven umbrellas seen from above.
  'eleven-kinds-of-rain': {
    title: {
      font: 'Helvetica Neue',
      weight: 700,
      color: '#1d2b4f',
      align: 'left',
      leading: 0.2,
      spacing: -30,
      lines: [{ text: 'Eleven' }, { text: 'Kinds' }, { text: 'of Rain' }],
    },
    place: 'top',
    width: 0.56,
    maxHeight: 0.33,
    ink: '#1d2b4f',
    scene: (a) => {
      a.fill('#e9e4d8');
      a.rain(260, '#7f95bf', 46, 0.35, 0.5);
      const colors = [
        '#ef6a5b',
        '#f7b538',
        '#2a9d8f',
        '#4267b2',
        '#f4a3b5',
        '#7bc6d8',
        '#8f5fbf',
        '#f28f3b',
        '#5aa469',
        '#d64161',
        '#1d2b4f',
      ];
      const spots = a.tall
        ? [
            [2, 210],
            [2, 480],
            [0, 750],
            [1, 750],
            [2, 750],
            [0, 1010],
            [1, 1010],
            [2, 1010],
            [0, 1270],
            [1, 1270],
            [2, 1270],
          ].map(([c, y]) => [200 + c * 300, y])
        : [
            [0, 200],
            [1, 200],
            [2, 200],
            [3, 200],
            [0, 510],
            [1, 510],
            [2, 510],
            [3, 510],
            [1, 820],
            [2, 820],
            [3, 820],
          ].map(([c, y]) => [790 + c * 300, y]);
      spots.forEach(([x, y], n) => {
        const color = colors[n % 11];
        const turn = a.next() * 45;
        a.group(
          { transform: `translate(${x} ${y}) rotate(${turn})`, filter: a.shadow(16, 26, 12, 0.25) },
          () => {
            for (let i = 0; i < 8; i += 1) {
              const [v, u] = [(i / 8) * 6.283, ((i + 1) / 8) * 6.283];
              const r = 122;
              const m = (v + u) / 2;
              a.path(
                `M0 0L${Math.cos(v) * r} ${Math.sin(v) * r}Q${Math.cos(m) * r * 0.9} ${Math.sin(m) * r * 0.9} ${Math.cos(u) * r} ${Math.sin(u) * r}Z`,
                color
              );
              a.path(
                `M0 0L${Math.cos(v) * r} ${Math.sin(v) * r}Q${Math.cos(m) * r * 0.9} ${Math.sin(m) * r * 0.9} ${Math.cos(u) * r} ${Math.sin(u) * r}Z`,
                i % 2 ? '#000' : '#fff',
                { opacity: i % 2 ? 0.1 : 0.12 }
              );
            }
            a.circle(0, 0, 7, '#fff');
          }
        );
      });
    },
  },

  // Black comedy in black and honey: a coffin that is also a hive.
  'honey-for-the-dead': {
    title: {
      font: 'Rockwell',
      weight: 700,
      color: '#141008',
      leading: 0.16,
      lines: [
        { text: 'HONEY', size: 'fit' },
        { text: 'FOR THE', size: 0.4, spacing: 120 },
        { text: 'DEAD', size: 'fit' },
        { text: '············', size: 0.01 },
      ],
    },
    place: 'top',
    width: 0.74,
    maxHeight: 0.36,
    ink: '#141008',
    scene: (a) => {
      a.fill('#f5b21a');
      const cell = (x: number, y: number, r: number) =>
        `M${[0, 1, 2, 3, 4, 5].map((i) => `${x + r * Math.cos((i / 6) * 6.283)} ${y + r * Math.sin((i / 6) * 6.283)}`).join('L')}Z`;
      const cy = a.tall ? a.h * 0.675 : a.h * 0.5;
      const k = a.tall ? 0.84 : 1.05;
      const [w, top, low] = [210 * k, 400 * k, 430 * k];
      const coffin = `M${a.fx - w * 0.5} ${cy - top}H${a.fx + w * 0.5}L${a.fx + w} ${cy - top * 0.45}L${a.fx + w * 0.6} ${cy + low}H${a.fx - w * 0.6}L${a.fx - w} ${cy - top * 0.45}Z`;
      a.path(coffin, '#141008', { filter: a.shadow(22, 26, 0.1, 0.25) });
      const inner = a.clip(
        `<path d="${coffin}" transform="translate(${a.fx * 0.1} ${cy * 0.1}) scale(0.9)"/>`
      );
      a.group({ 'clip-path': inner }, () => {
        const r = 52;
        for (let i = -6; i < 7; i += 1) {
          for (let j = -10; j < 11; j += 1) {
            const x = a.fx + i * r * 1.56;
            const y = cy + j * r * 1.8 + (i % 2 ? r * 0.9 : 0);
            const light = a.next();
            a.path(
              cell(x, y, r * 0.92),
              light > 0.75 ? '#ffdf6b' : light > 0.4 ? '#f5b21a' : '#c57c0c'
            );
            if (light > 0.86) a.oval(x - 14, y - 16, 14, 7, '#fff', { opacity: 0.7 });
          }
        }
      });
      const drip = `M${a.fx - w * 0.6} ${cy + low - 6}h${w * 1.2}v20q-14 60 -34 16q-10 -22 -24 0q-16 130 -40 6q-12 -20 -26 0q-14 44 -34 0q-14 -20 -26 4q-10 70 -30 0z`;
      a.path(drip, '#ffcb3d');
      for (let i = 0; i < 9; i += 1) {
        const x = a.fx + a.between(-440, 440);
        const y = cy + a.between(-420, 380);
        a.stroke(`M${x - 110} ${y + 40}q50 -70 90 -30`, '#141008', 3, {
          'stroke-dasharray': '3 12',
          'stroke-linecap': 'round',
        });
        a.group({ transform: `translate(${x} ${y}) rotate(${a.between(-30, 30)})` }, () => {
          a.oval(-6, -17, 11, 17, '#fff', { opacity: 0.9 }).oval(10, -17, 11, 17, '#fff', {
            opacity: 0.9,
          });
          a.oval(0, 0, 26, 16, '#141008')
            .rect(-10, -14, 7, 28, '#f5b21a')
            .rect(5, -14, 7, 28, '#f5b21a');
        });
      }
    },
  },

  // Seventies stripes that turn into a rink.
  'rink-queens': {
    title: {
      font: 'Phosphate',
      color: '#fff1d0',
      leading: 0.1,
      tilt: -6,
      lines: [{ text: 'RINK', size: 'fit' }, { text: 'QUEENS' }],
    },
    place: 'top',
    maxHeight: 0.34,
    ink: '#f3c46a',
    scene: (a) => {
      a.fill('#4a1942');
      const colors = ['#e4572e', '#f3a712', '#ffe2a8', '#2ec4b6', '#1b7f8c'];
      const cx = a.tall ? a.w * 0.5 : a.fx;
      const cy = a.tall ? 1060 : 640;
      for (let i = 0; i < 5; i += 1) {
        const r = 560 - i * 62;
        a.stroke(
          `M${cx - r} ${a.h + 10}V${cy}A${r} ${r} 0 0 1 ${cx + r} ${cy}V${a.h + 10}`,
          colors[i],
          63
        );
      }
      a.circle(cx, cy, 250, '#fff1d0');
      for (let i = 0; i < 40; i += 1) {
        const v = (i / 40) * 6.283;
        a.circle(cx + Math.cos(v) * 226, cy + Math.sin(v) * 226, 7, i % 2 ? '#e4572e' : '#f3a712');
      }
      a.rect(0, cy + 330, a.w, a.h, '#2b0f2b').rect(0, cy + 330, a.w, 10, '#f3a712');
      a.group(
        {
          transform: `translate(${cx - 180} ${cy - 215}) scale(1.42)`,
          filter: a.shadow(10, 14, 6, 0.35),
        },
        () => {
          a.path(
            'M70 0H170Q176 60 172 130Q180 170 240 184Q276 194 276 236V250H62Q54 130 70 0Z',
            '#e4572e'
          );
          a.path('M70 0H170L171 34H67Z', '#fff1d0').path('M62 232H276V262H62Z', '#4a1942');
          for (let i = 0; i < 5; i += 1)
            a.stroke(`M150 ${52 + i * 24}l34 14`, '#fff1d0', 7, { 'stroke-linecap': 'round' });
          a.path('M92 60l12 26l28 3l-21 19l6 28l-25 -14l-25 14l6 -28l-21 -19l28 -3z', '#f3a712');
          a.rect(84, 262, 170, 14, '#2b0f2b');
          for (const x of [104, 160, 236])
            a.circle(x, 300, 29, '#2ec4b6').circle(x, 300, 11, '#fff1d0');
        }
      );
    },
  },

  // Documentary: a mountain cut like glass.
  'the-glass-mountaineer': {
    title: {
      font: 'Avenir Next',
      weight: 300,
      color: '#ffffff',
      leading: 0.5,
      lines: [
        { text: 'THE GLASS', size: 'fit', spacing: 300 },
        { text: 'MOUNTAINEER', spacing: 130, weight: 600 },
      ],
    },
    place: 'top',
    ink: '#d9ecf5',
    scene: (a) => {
      a.sky('#0d2b45', '#2f6f95', '#a8d5e2', '#eaf6f6');
      a.stars(80, a.h * 0.35);
      const [px, py] = [a.fx + 30, a.h * 0.3];
      const base = a.h * 0.88;
      const half = a.tall ? 680 : 800;
      const rows = 7;
      const points: [number, number][][] = [];
      for (let j = 0; j <= rows; j += 1) {
        const t = j / rows;
        points.push(
          Array.from({ length: j + 1 }, (_, i): [number, number] => [
            px + (j === 0 ? 0 : (i / j - 0.5) * 2 * half * t) + a.between(-26, 26) * Math.min(j, 1),
            py + (base - py) * t + a.between(-26, 26) * Math.min(j, 1),
          ])
        );
      }
      const light = ['#ffffff', '#d6eef7', '#9fcfe2', '#5fa4c4', '#2f7399', '#184a6d', '#f7d9c4'];
      const facet = (...p: [number, number][]) => {
        const x = (p[0][0] + p[1][0] + p[2][0]) / 3;
        const side = x < px ? 0 : 3;
        a.poly(p, light[Math.min(6, Math.floor(side + a.next() * 3.3))], {
          stroke: '#fff',
          'stroke-width': 1.5,
          'stroke-opacity': 0.5,
        });
      };
      for (let j = 0; j < rows; j += 1) {
        for (let i = 0; i <= j; i += 1) {
          facet(points[j][i], points[j + 1][i], points[j + 1][i + 1]);
          if (i < j) facet(points[j][i], points[j][i + 1], points[j + 1][i + 1]);
        }
      }
      a.fog(base - 40, 220, '#eaf6f6', 0.95);
      const [cx, cy] = points[3][1];
      a.stroke(`M${px} ${py}Q${px - 60} ${(py + cy) / 2} ${cx} ${cy}`, '#e4483a', 4);
      a.person(cx, cy + 14, 78, '#0c1c2b', { child: true }).rect(
        cx - 13,
        cy - 50,
        26,
        34,
        '#e4483a',
        { rx: 6 }
      );
      a.shade(a.h * 0.84, a.h, '#0d2b45', 0.92);
    },
  },

  // Western under a copper moon, printed in two inks.
  'copper-moon-saloon': {
    title: {
      font: 'Rockwell',
      weight: 700,
      color: '#f7d8a8',
      rough: true,
      leading: 0.18,
      lines: [{ text: 'COPPER MOON', size: 'fit' }, { text: 'SALOON' }],
    },
    place: 'bottom',
    maxHeight: 0.26,
    ink: '#f7d8a8',
    scene: (a) => {
      a.sky('#1d0f1c', '#4e1f2a', '#a8432b', '#e2843f');
      a.stars(90, a.h * 0.35, '#ffdcae');
      const my = a.h * 0.36;
      const r = a.tall ? 330 : 310;
      a.glow(a.fx, my, r * 2.1, '#ff9b4a', 0.55);
      a.circle(
        a.fx,
        my,
        r,
        a.lin([
          [0, '#ffd79a'],
          [0.6, '#e8843c'],
          [1, '#b04a22'],
        ])
      );
      for (let i = 0; i < 9; i += 1)
        a.circle(
          a.fx + a.between(-200, 200),
          my + a.between(-200, 200),
          a.between(12, 52),
          '#a84a20',
          { opacity: 0.22 }
        );
      const mesa = (x: number, y: number, w: number, h: number, fill: string) =>
        a.path(
          `M${x - w * 0.8} ${y}L${x - w * 0.55} ${y - h * 0.55}L${x - w * 0.42} ${y - h}H${x + w * 0.4}L${x + w * 0.55} ${y - h * 0.5}L${x + w * 0.85} ${y}Z`,
          fill
        );
      const hy = a.h * 0.66;
      mesa(a.fx - 340, hy, 260, 250, '#7a2b24');
      mesa(a.fx + 390, hy, 330, 190, '#692320');
      a.swell(hy + 10, 14, 1.4, '#451519');
      a.swell(hy + 90, 20, 1, '#260b12');
      const cactus = (x: number, y: number, k: number) =>
        a.stroke(
          `M${x} ${y}v${-200 * k}M${x} ${y - 80 * k}h${-52 * k}v${-64 * k}M${x} ${y - 60 * k}h${50 * k}v${-84 * k}`,
          '#150509',
          27 * k,
          { 'stroke-linecap': 'round', 'stroke-linejoin': 'round' }
        );
      cactus(a.fx + 330, hy + 130, 1.25);
      cactus(a.fx - 420, hy + 80, 0.7);
      const [x, y] = [a.fx - 60, hy + 92];
      a.group({ transform: `translate(${x} ${y}) scale(1.75)` }, () => {
        a.path(
          'M-78 -62Q-60 -84 -20 -78H26Q44 -84 58 -112L66 -128L78 -122Q92 -112 98 -96L88 -88L74 -92Q66 -66 50 -56L52 0H42L38 -44Q8 -36 -22 -42L-34 -24L-28 0H-38L-46 -28L-44 -50Q-58 -44 -60 -20L-70 8Q-82 -20 -78 -62Z',
          '#150509'
        );
        a.path(
          'M-10 -74L-4 -120Q0 -134 14 -132Q28 -130 26 -112L22 -80L34 -40H22L8 -70Z',
          '#150509'
        ).circle(12, -144, 10, '#150509');
        a.path(
          'M-12 -147Q12 -156 36 -147Q12 -140 -12 -147ZM2 -150Q4 -166 12 -162Q22 -166 24 -150Z',
          '#150509'
        );
      });
      a.shade(a.h * 0.64, a.h, '#12040a', 0.9);
    },
  },

  // Tram headlights in green fog.
  'tram-9-to-midnight': {
    title: {
      font: 'DIN Condensed',
      weight: 700,
      color: '#fff2b0',
      leading: 0.14,
      lines: [{ text: 'TRAM 9', size: 'fit' }, { text: 'TO MIDNIGHT' }],
    },
    place: 'top',
    maxHeight: 0.32,
    ink: '#d5e6cf',
    scene: (a) => {
      a.sky('#04100e', '#0d2b26', '#2b5a49', '#0a1c18');
      const gy = a.h * 0.8;
      for (let i = 0; i < 9; i += 1) {
        const side = i % 2 ? 1 : -1;
        const x = a.fx + side * (300 + i * 62);
        a.rect(x - 60, a.h * 0.2 + i * 10, 130, gy, '#06201b', { opacity: 0.35 + i * 0.05 });
      }
      a.fog(a.h * 0.52, 420, '#4f8a70', 0.55);
      a.stroke(`M0 ${a.h * 0.3}L${a.fx} ${a.h * 0.42}L${a.w} ${a.h * 0.3}`, '#02110e', 4);
      const [x, y] = [a.fx, gy];
      a.glow(x, y - 170, 640, '#ffe88a', 0.55);
      a.group({ transform: `translate(${x} ${y})` }, () => {
        a.path(
          'M-165 0V-400Q-160 -470 -90 -482H90Q160 -470 165 -400V0Z',
          a.lin([
            [0, '#17352d'],
            [0.55, '#0c211c'],
            [1, '#050e0c'],
          ])
        );
        a.path(
          'M-138 -392Q-134 -432 -84 -438H84Q134 -432 138 -392V-236H-138Z',
          a.lin([
            [0, '#ffe79a'],
            [1, '#c98f2f'],
          ])
        );
        a.rect(-4, -438, 8, 204, '#0c211c').rect(-86, -474, 172, 28, '#0a0f0d', { rx: 5 });
        a.add(
          '<text x="0" y="-451" text-anchor="middle" font-family="DIN Condensed" font-weight="700" font-size="27" letter-spacing="3" fill="#ffb52e">9  MIDNIGHT</text>'
        );
        a.person(-70, -210, 190, '#1a0f05', { hat: true }).rect(-138, -240, 276, 60, '#0c211c');
        a.rect(-165, -190, 330, 9, '#c9a24a');
        for (const s of [-1, 1])
          a.glow(s * 96, -110, 230, '#fff6c8', 1).circle(s * 96, -110, 33, '#fffdf0');
        a.path('M-150 0H150L170 36H-170Z', '#030a08');
      });
      a.poly(
        [
          [x - 150, y - 60],
          [x + 150, y - 60],
          [x + 620, a.h],
          [x - 620, a.h],
        ],
        a.lin([
          [0, '#fff1b0', 0.5],
          [1, '#fff1b0', 0],
        ])
      );
      a.stroke(
        `M${x - 90} ${y + 30}L${x - 280} ${a.h}M${x + 90} ${y + 30}L${x + 280} ${a.h}`,
        '#e8dca0',
        7,
        { opacity: 0.8 }
      );
      a.person(x + (a.tall ? 0 : 60), a.h * 0.93, a.h * 0.22, '#020706', { long: true });
      a.vignette(0.65);
    },
  },

  // Children's film: flat, round and loud.
  'the-octopus-who-owed-me-money': {
    title: {
      font: 'Marker Felt',
      weight: 700,
      color: '#ffffff',
      leading: 0.12,
      tilt: -3,
      lines: [
        { text: 'The Octopus', size: 'fit' },
        { text: 'WHO OWED ME', size: 0.55, color: '#ffd93d' },
        { text: 'MONEY', size: 'fit' },
      ],
    },
    place: 'top',
    maxHeight: 0.35,
    ink: '#ffffff',
    scene: (a) => {
      a.sky('#23c4d8', '#0f86b6', '#0a4f86');
      for (let i = 0; i < 6; i += 1)
        a.poly(
          [
            [a.w * (i / 6), 0],
            [a.w * (i / 6) + 70, 0],
            [a.w * (i / 6) - 60, a.h],
            [a.w * (i / 6) - 330, a.h],
          ],
          '#fff',
          { opacity: 0.07 }
        );
      for (let i = 0; i < 34; i += 1)
        a.circle(a.next() * a.w, a.next() * a.h, a.between(5, 26), 'none', {
          stroke: '#fff',
          'stroke-width': 3,
          opacity: 0.45,
        });
      const floor = a.h * 0.9;
      a.swell(floor, 24, 1.5, '#f2cf82');
      for (let i = 0; i < 10; i += 1) {
        const x = a.next() * a.w;
        a.stroke(
          `M${x} ${floor + 30}q-40 -80 0 -150t0 -${a.between(60, 160)}`,
          ['#ff7aa2', '#18a68b', '#8f5fe0'][i % 3],
          20,
          { 'stroke-linecap': 'round' }
        );
      }
      const [x, y] = [a.fx, a.tall ? 930 : 520];
      const arms: [string, number, number][] = [
        ['M-90 120C-260 180 -330 60 -390 -40', -390, -40],
        ['M-60 150C-190 330 -330 240 -400 200', -400, 200],
        ['M-30 160C-60 370 -210 420 -270 330', -270, 330],
        ['M30 160C60 370 210 420 270 330', 270, 330],
        ['M60 150C190 330 330 240 400 200', 400, 200],
        ['M90 120C260 180 330 60 390 -40', 390, -40],
      ];
      a.group({ transform: `translate(${x} ${y})` }, () => {
        arms.forEach(([d, ax, ay], i) => {
          a.stroke(d, '#e8551f', 74, { 'stroke-linecap': 'round' }).stroke(d, '#ff7b3a', 52, {
            'stroke-linecap': 'round',
          });
          a.group({ transform: `translate(${ax} ${ay - 46}) rotate(${i * 23 - 60})` }, () => {
            if (i % 2)
              a.circle(0, 0, 46, '#ffd93d')
                .circle(0, 0, 34, 'none', { stroke: '#d79a10', 'stroke-width': 6 })
                .rect(-5, -18, 10, 36, '#d79a10', { rx: 4 });
            else
              a.rect(-68, -34, 136, 68, '#7ed08a', { rx: 7 })
                .rect(-58, -24, 116, 48, 'none', { stroke: '#2b8a4b', 'stroke-width': 5, rx: 5 })
                .circle(0, 0, 15, '#2b8a4b');
          });
        });
        a.path(
          'M-190 40C-240 -240 -110 -330 0 -330C110 -330 240 -240 190 40C180 170 110 190 0 190C-110 190 -180 170 -190 40Z',
          '#ff7b3a'
        );
        a.oval(-70, -230, 70, 40, '#ffa36c', { opacity: 0.8 });
        for (const s of [-1, 1])
          a.oval(s * 78, -30, 62, 74, '#fff')
            .circle(s * 78 + 18, -14, 32, '#23140c')
            .circle(s * 78 + 30, -28, 11, '#fff');
        a.stroke('M-60 92Q0 60 64 96', '#7c2408', 13, { 'stroke-linecap': 'round' });
        a.stroke('M-146 -120L-40 -96M146 -128L42 -108', '#7c2408', 15, {
          'stroke-linecap': 'round',
        });
      });
    },
  },

  // Animated tale: a cloud that is somebody's grandmother.
  'grandmother-thunder': {
    title: {
      font: 'Trattatello',
      weight: 700,
      color: '#fff6d8',
      leading: 0.12,
      lines: [
        { text: 'Grandmother', size: 'fit' },
        { text: 'Thunder', size: 1.05 },
      ],
    },
    place: 'bottom',
    maxHeight: 0.19,
    ink: '#fff6d8',
    scene: (a) => {
      a.sky('#24184f', '#5a3a92', '#d2689a', '#ffb48a');
      a.stars(80, a.h * 0.3);
      const hy = a.h * (a.tall ? 0.665 : 0.78);
      const [x, y] = [a.fx, a.h * (a.tall ? 0.33 : 0.4)];
      const puff = (dx: number, dy: number, r: number, fill: string) =>
        a.circle(x + dx, y + dy, r, fill);
      a.glow(x, y, 640, '#ffd9f0', 0.45);
      for (const [dx, dy, r] of [
        [-330, 110, 120],
        [-230, 20, 150],
        [-120, -120, 170],
        [60, -170, 180],
        [220, -60, 160],
        [340, 90, 130],
        [0, 40, 230],
        [-160, 140, 130],
        [170, 140, 140],
      ] as const)
        puff(dx, dy + 16, r, '#7f5fb8');
      for (const [dx, dy, r] of [
        [-330, 100, 112],
        [-230, 8, 142],
        [-120, -132, 162],
        [60, -182, 172],
        [220, -74, 152],
        [340, 78, 122],
        [0, 24, 222],
        [-160, 120, 122],
        [170, 120, 132],
      ] as const)
        puff(dx, dy, r, '#efe2ff');
      a.circle(x + 30, y - 330, 78, '#efe2ff').circle(x + 30, y - 322, 74, '#d9c3f5', {
        opacity: 0.4,
      });
      a.oval(x, y + 6, 150, 165, '#ffd9c7');
      a.path(
        `M${x - 158} ${y - 20}Q${x - 110} ${y - 190} ${x + 10} ${y - 176}Q${x + 130} ${y - 180} ${x + 158} ${y - 14}Q${x + 90} ${y - 110} ${x} ${y - 104}Q${x - 90} ${y - 110} ${x - 158} ${y - 20}Z`,
        '#fbf5ff'
      );
      for (const s of [-1, 1]) {
        a.circle(x + s * 58, y + 2, 41, '#fff', {
          opacity: 0.55,
          stroke: '#5a3a92',
          'stroke-width': 8,
        });
        a.stroke(`M${x + s * 58 - 20} ${y + 6}q20 -20 40 0`, '#3a2160', 7, {
          'stroke-linecap': 'round',
        });
        a.oval(x + s * 88, y + 66, 26, 15, '#ff9f9f', { opacity: 0.7 });
      }
      a.stroke(`M${x - 17} ${y}h34`, '#5a3a92', 7).stroke(
        `M${x - 40} ${y + 78}q40 38 80 0`,
        '#a33e5e',
        8,
        { 'stroke-linecap': 'round' }
      );
      const bolt = (bx: number, by: number, k: number) => {
        a.glow(bx, by + 110 * k, 190 * k, '#ffe45c', 0.7);
        a.path(
          `M${bx} ${by}l${-52 * k} ${112 * k}h${40 * k}l${-26 * k} ${112 * k}l${88 * k} ${-142 * k}h${-42 * k}l${34 * k} ${-82 * k}z`,
          '#ffe45c'
        );
      };
      bolt(x - 230, y + 230, 1.1);
      bolt(x + 250, y + 210, 1.3);
      a.swell(hy, 40, 1, '#6b3d85').swell(hy + 80, 30, 1.4, '#46286a');
      a.group({ transform: `translate(${x - 20} ${hy + 60})` }, () => {
        a.rect(-62, -86, 124, 96, '#2c1747')
          .poly(
            [
              [-82, -80],
              [0, -160],
              [82, -80],
            ],
            '#1c0e33'
          )
          .rect(28, -160, 20, 54, '#1c0e33')
          .rect(-24, -58, 40, 40, '#ffd36e');
        a.person(120, 12, 74, '#1c0e33', { child: true, dress: true });
      });
      a.shade(a.h * 0.72, a.h, '#1a0d33', 0.92);
    },
  },

  // Beach mystery through an oversized magnifier.
  'low-tide-detectives': {
    title: {
      font: 'Noteworthy',
      weight: 700,
      color: '#173a5e',
      leading: 0.02,
      lines: [
        { text: 'Low Tide', size: 1 },
        { text: 'DETECTIVES', size: 'fit' },
      ],
    },
    place: 'top',
    maxHeight: 0.26,
    ink: '#173a5e',
    scene: (a) => {
      a.sky('#bfe9ee', '#f7f0cf', '#f5d999');
      const hy = a.h * 0.42;
      a.rect(0, hy, a.w, 130, '#3aa6b9')
        .swell(hy + 40, 6, 3, '#2b8ca3')
        .swell(hy + 110, 14, 2, '#fff', { opacity: 0.8 })
        .swell(hy + 130, 16, 2, '#e9c987');
      for (let i = 0; i < 80; i += 1)
        a.circle(a.next() * a.w, hy + 180 + a.next() * a.h * 0.5, a.between(2, 6), '#c79f58', {
          opacity: 0.6,
        });
      a.group({ transform: `translate(${a.fx - 360} ${hy + 20})` }, () =>
        a.path('M0 0h120l-22 30h-80zM58 0v-110l56 88h-56z', '#d9443f')
      );
      const step = (x: number, y: number, turn: number) =>
        a.group({ transform: `translate(${x} ${y}) rotate(${turn})`, opacity: 0.6 }, () => {
          a.oval(0, 0, 20, 36, '#b58a45');
          for (let i = 0; i < 3; i += 1)
            a.oval(-22 + i * 22, -52 + Math.abs(i - 1) * 9, 9, 13, '#b58a45');
        });
      for (let i = 0; i < 6; i += 1)
        step(a.fx - 330 + i * 48 + (i % 2) * 52, a.h * 0.95 - i * 86, 24);
      const [x, y, r] = [a.fx + 60, a.tall ? 960 : 640, 270];
      a.group({ filter: a.shadow(18, 26, 16, 0.35) }, () => {
        a.stroke(
          `M${x + r * 0.74} ${y + r * 0.74}L${x + r * 1.45} ${y + r * 1.45}`,
          '#8a3b22',
          66,
          { 'stroke-linecap': 'round' }
        );
        a.circle(x, y, r + 26, '#d79c2e');
      });
      a.group({ 'clip-path': a.clip(`<circle cx="${x}" cy="${y}" r="${r}"/>`) }, () => {
        a.circle(x, y, r, '#fbe7b7');
        a.group({ transform: `translate(${x} ${y + 30}) scale(1.35)` }, () => {
          a.stroke(
            'M-100 20C-180 -10 -170 -90 -120 -110M100 20C180 -10 170 -90 120 -110',
            '#e4572e',
            24,
            { 'stroke-linecap': 'round' }
          );
          a.path(
            'M-120 -110q-44 -44 -10 -84q8 40 34 34q26 -20 14 -46q48 40 -4 96zM120 -110q44 -44 10 -84q-8 40 -34 34q-26 -20 -14 -46q-48 40 4 96z',
            '#e4572e'
          );
          for (const s of [-1, 1])
            for (let i = 0; i < 3; i += 1)
              a.stroke(
                `M${s * 88} ${30 + i * 20}q${s * 50} ${4 + i * 14} ${s * 66} ${50 + i * 12}`,
                '#c6431d',
                13,
                { 'stroke-linecap': 'round' }
              );
          a.oval(0, 20, 122, 82, '#f0683c').oval(-30, -10, 44, 20, '#ff9a70', { opacity: 0.8 });
          for (const s of [-1, 1])
            a.stroke(`M${s * 36} -46v-34`, '#c6431d', 9)
              .circle(s * 36, -92, 21, '#fff')
              .circle(s * 36 + 5, -90, 10, '#1b1b22');
          a.stroke('M-34 44q34 26 68 0', '#8a2a10', 8, { 'stroke-linecap': 'round' });
          a.path('M-54 -66Q0 -132 54 -66L74 -58H-74Z', '#5b4636', {
            transform: 'translate(0 -56)',
          });
        });
        a.path(
          `M${x - 190} ${y - 110}Q${x - 100} ${y - 230} ${x + 30} ${y - 226}Q${x - 90} ${y - 190} ${x - 150} ${y - 70}Z`,
          '#fff',
          { opacity: 0.6 }
        );
      });
    },
  },

  // Painterly branch in falling ash.
  'ash-and-apricots': {
    title: {
      font: 'Cochin',
      weight: 700,
      color: '#3b2620',
      leading: 0.12,
      lines: [
        { text: 'Ash', size: 1.25 },
        { text: 'and', size: 0.42, style: 'italic' },
        { text: 'Apricots', size: 1.1 },
      ],
    },
    place: 'bottom',
    maxHeight: 0.29,
    ink: '#3b2620',
    scene: (a) => {
      a.sky('#8b8a8c', '#c4b5a9', '#ecd9c0', '#f3e6d2');
      const m = a.h * 0.62;
      a.group({ filter: a.blur(7), opacity: 0.6 }, () => {
        a.path(
          `M${a.fx - 700} ${m + 60}Q${a.fx - 200} ${m - 60} ${a.fx - 110} ${m - 270}H${a.fx + 70}Q${a.fx + 180} ${m - 50} ${a.fx + 700} ${m + 60}Z`,
          '#8d7f7d'
        );
        for (let i = 0; i < 16; i += 1)
          a.circle(
            a.fx - 20 + a.between(-60, 60) - i * 16,
            m - 290 - i * 34,
            52 + i * 11,
            i % 2 ? '#6f686b' : '#807779'
          );
      });
      a.fog(m + 40, 160, '#f3e6d2', 0.9);
      const branch =
        'M-80 40C120 120 260 60 420 150S700 250 860 210M260 84C300 190 270 260 330 330M520 180C560 90 640 60 720 40M620 214C640 300 610 360 660 440M120 78C130 -10 190 -50 220 -110';
      const ox = a.tall ? 60 : 800;
      const oy = a.tall ? 250 : 170;
      a.group({ transform: `translate(${ox} ${oy}) scale(1.1)`, filter: a.rough(9, 0.02) }, () => {
        a.stroke(branch, '#4b352c', 17, { 'stroke-linecap': 'round' }).stroke(
          branch,
          '#7a5a49',
          5,
          { 'stroke-linecap': 'round', transform: 'translate(-3 -5)' }
        );
        for (let i = 0; i < 44; i += 1) {
          const [lx, ly] = [a.between(40, 860), a.between(-90, 420)];
          const near = Math.abs(ly - (90 + lx * 0.16)) < 170;
          if (!near) continue;
          const turn = a.between(0, 360);
          a.path(
            'M0 0Q30 -30 74 0Q30 24 0 0Z',
            ['#6d7f4a', '#8c9a5b', '#55683c', '#a3a368'][i % 4],
            { transform: `translate(${lx} ${ly}) rotate(${turn})` }
          );
        }
        for (const [fx, fy, r] of [
          [330, 372, 64],
          [662, 486, 70],
          [250, 160, 52],
          [474, 214, 60],
          [736, 84, 50],
          [806, 268, 58],
          [128, 150, 48],
        ] as const) {
          a.circle(
            fx,
            fy,
            r,
            a.rad(
              [
                [0, '#ffd08a'],
                [0.5, '#f49a45'],
                [1, '#c95c2b'],
              ],
              0.35,
              0.3,
              0.8
            )
          );
          a.stroke(
            `M${fx - r * 0.1} ${fy - r * 0.95}Q${fx + r * 0.42} ${fy} ${fx} ${fy + r * 0.92}`,
            '#b84c22',
            3,
            { opacity: 0.6 }
          );
        }
      });
      for (let i = 0; i < 190; i += 1)
        a.circle(a.next() * a.w, a.next() * a.h, a.between(1.5, 6), i % 3 ? '#5c5557' : '#fff', {
          opacity: a.between(0.25, 0.7),
        });
    },
  },

  // Umbrellas on leave above a ministry.
  'the-ministry-of-lost-umbrellas': {
    title: {
      font: 'Bodoni 72 Smallcaps',
      color: '#1f2a44',
      leading: 0.2,
      lines: [{ text: 'The Ministry of', size: 0.62 }, { text: 'Lost Umbrellas' }],
    },
    place: 'bottom',
    ink: '#1f2a44',
    scene: (a) => {
      a.fill('#cfe3e0');
      a.group({ opacity: 0.6 }, () => {
        for (let i = 0; i < 8; i += 1) {
          const [x, y] = [a.next() * a.w, a.next() * a.h * 0.55];
          for (let j = 0; j < 4; j += 1) a.oval(x + j * 46, y + (j % 2) * 14, 60, 26, '#fff');
        }
      });
      const by = a.h * 0.7;
      a.group({ transform: `translate(${a.fx} ${by})` }, () => {
        a.rect(-390, -190, 780, 190, '#f2e4c8')
          .rect(-410, -206, 820, 20, '#d8c39a')
          .rect(-430, 0, 860, 26, '#c9b184');
        a.poly(
          [
            [-190, -206],
            [0, -300],
            [190, -206],
          ],
          '#f2e4c8'
        ).stroke('M-190 -206L0 -300L190 -206Z', '#c9b184', 10);
        for (let i = 0; i < 7; i += 1)
          a.rect(-170 + i * 52, -190, 26, 190, '#fff9ea').rect(
            -176 + i * 52,
            -190,
            38,
            12,
            '#c9b184'
          );
        for (const s of [-1, 1])
          for (let i = 0; i < 3; i += 1)
            for (let j = 0; j < 2; j += 1)
              a.rect(s * (236 + i * 58) - 15, -168 + j * 82, 30, 54, '#7b98a5', { rx: 15 });
        a.rect(-3, -400, 6, 104, '#1f2a44').path('M3 -400h76l-18 22l18 22h-76z', '#c8423b');
      });
      a.rect(0, by + 26, a.w, a.h, '#a9c4a4');
      const colors = ['#c8423b', '#1f2a44', '#e3a72f', '#3a7d6b', '#8d4a86', '#e07a5f', '#3d6fa5'];
      const spots = a.tall
        ? [
            [-330, 460, 0.8],
            [-60, 310, 1.25],
            [270, 410, 1],
            [-250, 210, 0.65],
            [330, 210, 0.7],
            [90, 600, 0.6],
            [-400, 670, 0.5],
            [390, 640, 0.5],
            [120, 190, 0.4],
          ]
        : [
            [-420, 300, 0.8],
            [-120, 150, 1.2],
            [230, 230, 0.9],
            [440, 110, 0.7],
            [-330, 90, 0.5],
            [60, 400, 0.5],
            [420, 390, 0.5],
            [-640, 200, 0.5],
            [-700, 480, 0.4],
          ];
      spots.forEach(([dx, y, k], i) => {
        a.group(
          {
            transform: `translate(${a.fx + dx} ${y}) rotate(${(i % 2 ? 1 : -1) * (8 + i * 2)}) scale(${k})`,
            filter: a.shadow(8, 14, 8, 0.2),
          },
          () => {
            a.stroke('M0 0V176q0 34 30 34t30 -32', '#4a3424', 9, { 'stroke-linecap': 'round' });
            a.path(
              'M-150 40Q-140 -100 0 -106Q140 -100 150 40Q122 14 100 40Q76 12 50 40Q26 12 0 40Q-26 12 -50 40Q-76 12 -100 40Q-122 14 -150 40Z',
              colors[i % 7]
            );
            a.path('M0 -106Q-60 -60 -50 40Q-26 12 0 40Q26 12 50 40Q60 -60 0 -106Z', '#fff', {
              opacity: 0.18,
            }).stroke('M0 -106v-20', '#4a3424', 7);
          }
        );
      });
      a.person(a.fx + 130, by + 40, 116, '#1f2a44', { hat: true });
      a.stroke(`M${a.fx + 142} ${by - 32}L${a.fx + 180} ${by - 96}`, '#1f2a44', 8, {
        'stroke-linecap': 'round',
      });
    },
  },

  // Horror on an empty road.
  'hollow-kilometre': {
    title: {
      font: 'Arial Narrow',
      weight: 700,
      color: '#e9e4da',
      rough: true,
      leading: 0.16,
      lines: [{ text: 'HOLLOW', size: 'fit' }, { text: 'KILOMETRE' }],
    },
    place: 'top',
    maxHeight: 0.26,
    ink: '#b8b2a5',
    scene: (a) => {
      a.sky('#050608', '#12161a', '#2f363a');
      const hy = a.h * 0.56;
      a.glow(a.fx, hy, 420, '#a8b7b8', 0.35);
      for (let layer = 0; layer < 3; layer += 1) {
        for (let i = 0; i < 26; i += 1) {
          const x = (i / 25) * a.w + a.between(-30, 30);
          const gap = Math.abs(x - a.fx);
          if (gap < 60 + layer * 90) continue;
          a.pine(
            x,
            hy + 30 + layer * 50,
            (190 + layer * 130) * a.between(0.75, 1.25),
            ['#262d30', '#13181b', '#07090b'][layer]
          );
        }
        a.fog(hy + layer * 40, 90, '#8b9799', 0.22);
      }
      a.rect(0, hy + 60, a.w, a.h, '#060708');
      a.poly(
        [
          [a.fx - 16, hy + 30],
          [a.fx + 16, hy + 30],
          [a.fx + 560, a.h],
          [a.fx - 560, a.h],
        ],
        a.lin([
          [0, '#3e4547'],
          [0.4, '#17191b'],
          [1, '#2b2a27'],
        ])
      );
      for (let i = 0; i < 8; i += 1) {
        const t = (i / 8) ** 2;
        const y = hy + 40 + (a.h - hy) * t;
        a.poly(
          [
            [a.fx - 2 - t * 13, y],
            [a.fx + 2 + t * 13, y],
            [a.fx + 4 + t * 18, y + 8 + t * 80],
            [a.fx - 4 - t * 18, y + 8 + t * 80],
          ],
          '#cfc7a8',
          { opacity: 0.8 }
        );
      }
      a.person(a.fx + 26, hy + 100, 160, '#000', { long: true });
      a.stroke(
        `M${a.fx + 8} ${hy + 20}L${a.fx - 16} ${hy + 104}M${a.fx + 44} ${hy + 20}L${a.fx + 68} ${hy + 104}`,
        '#000',
        7,
        { 'stroke-linecap': 'round' }
      );
      const [x, y] = [a.fx + (a.tall ? 300 : 400), a.h * 0.86];
      a.group(
        { transform: `translate(${x} ${y}) rotate(4)`, filter: a.shadow(-20, 10, 12, 0.7) },
        () => {
          a.path('M-64 110V-60Q-60 -120 0 -124Q60 -120 64 -60V110Z', '#b9b3a4').path(
            'M-64 -46V-60Q-60 -120 0 -124Q60 -120 64 -60V-46Z',
            '#a4231b'
          );
          a.add(
            '<text x="0" y="52" text-anchor="middle" font-family="Arial Narrow" font-weight="700" font-size="88" fill="#17191b">0</text>'
          );
        }
      );
      a.vignette(0.85);
    },
  },
};
