import { Artwork } from './artwork';

/** Film artwork, second half. */
export const filmsB: Record<string, Artwork> = {
  // Heist at dusk: one car, one line of coast, retro stripes.
  'blue-hour-getaway': {
    title: {
      font: 'Avenir Next Condensed',
      weight: 900,
      color: '#ffffff',
      align: 'left',
      leading: 0.12,
      lines: [
        { text: 'BLUE HOUR', style: 'italic', size: 'fit' },
        { text: 'GETAWAY', style: 'italic' },
      ],
    },
    place: 'top',
    width: 0.8,
    maxHeight: 0.26,
    ink: '#d8e6ff',
    scene: (a) => {
      a.sky('#071445', '#1536a1', '#4b7bf0', '#ffb2a0');
      const hy = a.h * 0.6;
      a.circle(
        a.fx + 40,
        hy - 40,
        260,
        a.lin([
          [0, '#ffe3b0'],
          [1, '#ff6f7d'],
        ])
      );
      for (let i = 0; i < 7; i += 1)
        a.rect(a.fx - 260, hy - 60 - i * 34, 620, 13 - i * 1.6, '#4b74e6', { opacity: 0.9 });
      a.ridge(hy, 110, 0.5, '#12246b');
      a.rect(0, hy - 2, a.w, a.h, '#0b1850');
      a.glitter(a.fx + 40, hy + 4, hy + 150, 420, '#ff9a92', 70);
      const ry = hy + 170;
      a.rect(0, ry, a.w, a.h, '#070d2e').rect(0, ry, a.w, 7, '#5d83ff');
      for (let i = 0; i < 40; i += 1) a.rect(i * 62 - 20, ry - 34, 9, 38, '#070d2e');
      a.rect(0, ry - 36, a.w, 8, '#070d2e');
      for (let i = 0; i < 12; i += 1)
        a.rect(i * 200 - 40, ry + 170, 110, 9, '#e9efff', { opacity: 0.75 });
      for (let i = 0; i < 26; i += 1)
        a.rect(a.next() * a.w, ry + a.between(20, 240), a.between(80, 300), 3, '#7fa0ff', {
          opacity: 0.3,
        });
      a.group({ transform: `translate(${a.fx - 350} ${ry - 72}) scale(1.35)` }, () => {
        a.path(
          'M10 120Q4 84 40 74L128 66Q170 18 226 14H330Q378 18 414 62L486 76Q520 84 514 122Z',
          a.lin([
            [0, '#ff5a4e'],
            [1, '#a81630'],
          ])
        );
        a.path('M150 66Q184 30 228 28H270V66ZM284 28H326Q362 32 388 66H284Z', '#0b1850').path(
          'M150 66Q184 30 228 28H240L200 66Z',
          '#8fb0ff',
          { opacity: 0.6 }
        );
        a.rect(10, 112, 506, 16, '#2a0713', { rx: 7 })
          .rect(22, 88, 40, 12, '#ffdf9a', { rx: 5 })
          .rect(488, 88, 24, 14, '#ff2a3a', { rx: 5 })
          .rect(110, 90, 300, 5, '#ffd0c4', { opacity: 0.7 });
        a.poly(
          [
            [14, 88],
            [-420, 50],
            [-420, 190],
            [14, 104],
          ],
          a.lin(
            [
              [0, '#ffe9b0', 0],
              [1, '#ffe9b0', 0.75],
            ],
            [0, 0],
            [1, 0]
          )
        );
        for (const x of [112, 414])
          a.circle(x, 126, 42, '#05081c')
            .circle(x, 126, 25, '#c9d4f2')
            .circle(x, 126, 9, '#05081c');
        a.circle(238, 48, 11, '#05081c').circle(320, 48, 11, '#05081c');
      });
      a.shade(a.h * 0.84, a.h, '#03061a', 0.9);
    },
  },

  // Choir as sound waves around a dark star.
  'zero-point-choir': {
    title: {
      font: 'Futura',
      weight: 400,
      color: '#ffe9c9',
      leading: 0.55,
      lines: [
        { text: 'ZERO POINT', spacing: 200, size: 'fit' },
        { text: 'CHOIR', spacing: 860 },
      ],
    },
    place: 'bottom',
    ink: '#e7c79b',
    scene: (a) => {
      a.fill(
        a.rad(
          [
            [0, '#6b2412'],
            [0.45, '#2a0d14'],
            [1, '#090409'],
          ],
          a.fx / a.w,
          0.38,
          0.75
        )
      );
      const [cx, cy] = [a.fx, a.h * (a.tall ? 0.36 : 0.42)];
      for (let j = 0; j < 38; j += 1) {
        const r = 150 + j * 13;
        const swing = 4 + j * 1.25;
        const beat = 6 + (j % 5);
        let d = '';
        for (let i = 0; i <= 180; i += 1) {
          const v = (i / 180) * 6.2832;
          const q = r + Math.sin(v * beat + j * 0.4) * swing * Math.sin(v * 2 + j * 0.12);
          d += `${i ? 'L' : 'M'}${(cx + Math.cos(v) * q).toFixed(1)} ${(cy + Math.sin(v) * q).toFixed(1)}`;
        }
        a.stroke(`${d}Z`, j % 4 === 0 ? '#ffd79a' : '#f0803c', 2.2, {
          opacity: Math.max(0.06, 0.95 - j * 0.024),
        });
      }
      a.glow(cx, cy, 300, '#ffb35c', 0.9).circle(cx, cy, 132, '#080305');
      const base = a.h * (a.tall ? 0.695 : 0.94);
      a.swell(base - 6, 8, 1, '#080305');
      for (let i = -5; i <= 5; i += 1)
        a.person(cx + i * 66, base + Math.abs(i) * 5, 190 - Math.abs(i) * 5, '#080305', {
          dress: true,
        });
      a.shade(a.h * 0.66, a.h * 0.8, '#080305', 1).rect(0, a.h * 0.8, a.w, a.h, '#080305');
    },
  },

  // Spy film: a bird built from triangles dives through a target.
  'kingfisher-protocol': {
    title: {
      font: 'DIN Alternate',
      weight: 700,
      color: '#ffffff',
      align: 'left',
      leading: 0.24,
      lines: [{ text: 'KINGFISHER' }, { text: 'PROTOCOL', size: 'fit', color: '#ff7a1a' }],
    },
    place: 'bottom',
    maxHeight: 0.18,
    ink: '#b7d7e2',
    scene: (a) => {
      a.sky('#04222f', '#06495c', '#0a6f80');
      const [cx, cy] = [a.fx, a.h * (a.tall ? 0.42 : 0.5)];
      for (let i = 0; i < 6; i += 1)
        a.circle(cx, cy, 90 + i * 82, 'none', {
          stroke: '#bff3ff',
          'stroke-width': i === 2 ? 7 : 2,
          opacity: 0.42 - i * 0.04,
        });
      a.stroke(`M${cx - 620} ${cy}H${cx + 620}M${cx} ${cy - 620}V${cy + 560}`, '#bff3ff', 2, {
        opacity: 0.35,
      });
      for (let i = 0; i < 72; i += 1) {
        const v = (i / 72) * 6.283;
        const r = i % 6 ? 268 : 284;
        a.stroke(
          `M${cx + Math.cos(v) * 254} ${cy + Math.sin(v) * 254}L${cx + Math.cos(v) * r} ${cy + Math.sin(v) * r}`,
          '#bff3ff',
          3,
          { opacity: 0.6 }
        );
      }
      a.group(
        {
          transform: `translate(${cx} ${cy + 40}) rotate(38) scale(1.35)`,
          filter: a.shadow(20, 26, 18, 0.45),
        },
        () => {
          const t = (points: [number, number][], fill: string) => a.poly(points, fill);
          t(
            [
              [0, 280],
              [-15, 100],
              [15, 100],
            ],
            '#10181d'
          );
          t(
            [
              [-15, 100],
              [-58, 30],
              [0, 0],
            ],
            '#0d8fb8'
          );
          t(
            [
              [15, 100],
              [58, 30],
              [0, 0],
            ],
            '#36c1e0'
          );
          t(
            [
              [-15, 100],
              [15, 100],
              [0, 0],
            ],
            '#1aa7cc'
          );
          t(
            [
              [-22, 82],
              [-58, 30],
              [-30, 40],
            ],
            '#ffffff'
          );
          a.circle(24, 48, 9, '#10181d').circle(27, 45, 3, '#fff');
          t(
            [
              [-58, 30],
              [0, 0],
              [-46, -90],
            ],
            '#ff7a1a'
          );
          t(
            [
              [58, 30],
              [0, 0],
              [46, -90],
            ],
            '#ffa14d'
          );
          t(
            [
              [0, 0],
              [-46, -90],
              [46, -90],
            ],
            '#e85d0c'
          );
          t(
            [
              [-58, 30],
              [-46, -90],
              [-250, -190],
            ],
            '#0b6f97'
          );
          t(
            [
              [-46, -90],
              [-250, -190],
              [-150, -230],
            ],
            '#0d8fb8'
          );
          t(
            [
              [-46, -90],
              [-150, -230],
              [-40, -200],
            ],
            '#0a5876'
          );
          t(
            [
              [58, 30],
              [46, -90],
              [250, -190],
            ],
            '#36c1e0'
          );
          t(
            [
              [46, -90],
              [250, -190],
              [150, -230],
            ],
            '#1aa7cc'
          );
          t(
            [
              [46, -90],
              [150, -230],
              [40, -200],
            ],
            '#0d8fb8'
          );
          t(
            [
              [-46, -90],
              [46, -90],
              [0, -250],
            ],
            '#0b6f97'
          );
          t(
            [
              [0, -250],
              [-26, -330],
              [26, -330],
            ],
            '#1aa7cc'
          );
        }
      );
      a.shade(a.h * 0.66, a.h, '#02141c', 0.95);
    },
  },

  // Banked track as pure colour bands.
  'sunday-at-the-velodrome': {
    title: {
      font: 'Futura',
      weight: 700,
      color: '#1b2a49',
      align: 'left',
      leading: 0.18,
      lines: [
        { text: 'SUNDAY', size: 'fit' },
        { text: 'AT THE', size: 0.45 },
        { text: 'VELODROME' },
      ],
    },
    place: 'top',
    width: 0.76,
    maxHeight: 0.27,
    billing: false,
    ink: '#1b2a49',
    scene: (a) => {
      a.fill('#f7ecd7');
      const bands = [
        '#1b2a49',
        '#e6442e',
        '#f6b63c',
        '#f7ecd7',
        '#2d8fa5',
        '#f7ecd7',
        '#e9b98a',
        '#e2a873',
        '#e9b98a',
        '#e2a873',
      ];
      const ox = a.tall ? -260 : a.w * 0.2;
      const oy = a.h + (a.tall ? 120 : 420);
      const r0 = a.tall ? 1080 : 1240;
      bands.forEach((color, i) => a.oval(ox, oy, r0 - i * 72, (r0 - i * 72) * 0.86, color));
      a.oval(ox, oy, r0 - 750, (r0 - 750) * 0.86, '#6fa36b');
      const rider = (v: number, r: number, color: string, k: number) => {
        const x = ox + Math.cos(v) * r;
        const y = oy + Math.sin(v) * r * 0.86;
        a.group(
          { transform: `translate(${x} ${y}) rotate(${(v * 180) / Math.PI + 90}) scale(${k})` },
          () => {
            a.oval(10, 74, 130, 13, '#000', { opacity: 0.22 });
            for (const wx of [-78, 78])
              a.circle(wx, 26, 50, 'none', { stroke: '#1b2a49', 'stroke-width': 8 }).circle(
                wx,
                26,
                36,
                '#fff',
                { opacity: 0.75 }
              );
            a.stroke(
              'M-78 26L-26 26L36 -34L-34 -34L-26 26M36 -34L78 26M36 -34L52 -52L74 -46',
              '#1b2a49',
              8,
              { 'stroke-linejoin': 'round' }
            );
            a.path('M-46 -52Q-30 -112 56 -98L70 -56L56 -52L40 -78L-8 -46Z', color);
            a.stroke('M-34 -56L20 -16L-14 30', '#1b2a49', 20, {
              'stroke-linecap': 'round',
              'stroke-linejoin': 'round',
            });
            a.stroke('M52 -86L70 -46', color, 13, { 'stroke-linecap': 'round' })
              .circle(78, -106, 19, '#d99b72')
              .path('M54 -100Q56 -134 84 -130Q102 -126 102 -108Z', '#1b2a49');
          }
        );
      };
      const v = a.tall ? -0.98 : -1.12;
      rider(v, r0 - 108, '#2d8fa5', 1.25);
      rider(v - 0.24, r0 - 250, '#e6442e', 1.25);
      rider(v + 0.2, r0 - 330, '#f6b63c', 1.25);
    },
  },

  // The only office on the moon.
  'the-moon-auditor': {
    title: {
      font: 'American Typewriter',
      weight: 700,
      color: '#f5efe0',
      leading: 0.3,
      lines: [{ text: 'THE MOON', size: 'fit' }, { text: 'AUDITOR' }],
    },
    place: 'top',
    maxHeight: 0.24,
    width: 0.72,
    ink: '#d9d2bf',
    scene: (a) => {
      a.sky('#0d1026', '#1b2145', '#343a66').stars(200, a.h * 0.8, '#fff', 2.6);
      const gy = a.h * 0.72;
      const [ex, ey] = [a.fx + (a.tall ? 230 : 330), a.h * (a.tall ? 0.42 : 0.24)];
      a.glow(ex, ey, 230, '#7cc4ff', 0.5).circle(
        ex,
        ey,
        96,
        a.lin(
          [
            [0, '#6cc3ff'],
            [1, '#184e93'],
          ],
          [0, 0],
          [1, 1]
        )
      );
      a.path(
        `M${ex - 70} ${ey - 30}q40 -50 80 -20q20 30 -20 44q-40 10 -60 -24zM${ex + 4} ${ey + 30}q40 -20 60 6q-10 40 -50 36z`,
        '#7fd1a0'
      );
      a.swell(gy, 26, 1.1, '#cfcab8').swell(gy + 80, 18, 1.6, '#b4ae9b');
      for (let i = 0; i < 15; i += 1) {
        const [x, y, r] = [a.next() * a.w, gy + a.between(70, a.h * 0.26), a.between(18, 76)];
        a.oval(x, y, r, r * 0.32, '#8e8875').oval(x, y + r * 0.07, r * 0.92, r * 0.25, '#a59f8b');
      }
      a.group({ transform: `translate(${a.fx - 40} ${gy + 40}) scale(1.2)` }, () => {
        a.oval(0, 6, 270, 26, '#000', { opacity: 0.25 });
        a.rect(-190, -120, 380, 20, '#7a4a2a')
          .rect(-178, -100, 90, 100, '#5e3820')
          .rect(88, -100, 90, 100, '#5e3820');
        for (const y of [-90, -58, -26])
          a.rect(100, y, 66, 22, '#7a4a2a').rect(126, y + 8, 14, 5, '#d8ab4e');
        for (let i = 0; i < 16; i += 1)
          a.rect(-170 + a.between(-5, 5), -128 - i * 9, 78, 8, i % 3 ? '#f5efe0' : '#dcd3bb');
        for (let i = 0; i < 9; i += 1)
          a.rect(-84 + a.between(-5, 5), -128 - i * 9, 70, 8, i % 2 ? '#f5efe0' : '#dcd3bb');
        a.stroke('M150 -120V-190L104 -222', '#2b2d3d', 8, { 'stroke-linecap': 'round' }).path(
          'M66 -226L112 -250L126 -214Z',
          '#c8423b'
        );
        a.poly(
          [
            [74, -224],
            [122, -216],
            [150, -122],
            [-10, -122],
          ],
          a.lin([
            [0, '#ffedb0', 0.8],
            [1, '#ffedb0', 0.05],
          ])
        );
        a.path('M20 -120Q22 -200 62 -204Q102 -200 104 -120Z', '#e9e6de')
          .circle(62, -236, 41, '#f4f2ec')
          .path('M34 -244Q62 -270 92 -240Q88 -212 60 -212Q36 -214 34 -244Z', '#20253f')
          .path('M44 -246q12 -12 24 -10', 'none', {
            stroke: '#fff',
            'stroke-width': 5,
            'stroke-linecap': 'round',
          });
        a.stroke('M30 -160L-14 -128', '#d8d4c8', 20, { 'stroke-linecap': 'round' });
        a.poly(
          [
            [62, -190],
            [54, -150],
            [62, -138],
            [70, -150],
          ],
          '#c8423b'
        );
      });
      a.shade(a.h * 0.86, a.h, '#1b1a24', 0.85);
    },
  },

  // Boarding school between the teeth of a wolf.
  'the-wolf-semester': {
    title: {
      font: 'Baskerville',
      weight: 700,
      color: '#eef3f2',
      leading: 0.26,
      lines: [
        { text: 'THE', size: 0.36, spacing: 300 },
        { text: 'WOLF', size: 'fit' },
        { text: 'SEMESTER', spacing: 60 },
      ],
    },
    place: 'bottom',
    maxHeight: 0.2,
    width: 0.66,
    ink: '#c4d3d4',
    scene: (a) => {
      a.sky('#0b1a2a', '#234a63', '#7ea6ae', '#d8dccb');
      a.stars(90, a.h * 0.3);
      const y = a.h * (a.tall ? 0.42 : 0.5);
      a.circle(a.fx + 190, y - 330, 104, '#f5f0d8').glow(a.fx + 190, y - 330, 330, '#f5f0d8', 0.4);
      a.fog(y + 40, 220, '#dfe6df', 0.6);
      const k = a.tall ? 1.12 : 1;
      a.group({ transform: `translate(${a.fx} ${y}) scale(${k})` }, () => {
        a.path(
          'M-60 460C-330 420 -420 330 -380 210L-330 70L-344 -60L-316 -262L-196 -130Q-90 -180 0 -176Q90 -180 196 -130L316 -262L344 -60L330 70L380 210C420 330 330 420 60 460Z',
          '#132536'
        );
        a.path('M-296 -206L-206 -110L-302 -44ZM296 -206L206 -110L302 -44Z', '#2c4b60');
        a.path('M0 -176L-86 40L-60 330L0 372L60 330L86 40Z', '#1e3a50');
        a.path('M-330 70L-150 120L-96 330L-250 380ZM330 70L150 120L96 330L250 380Z', '#1a3144');
        a.path(
          'M-216 20L-104 62L-140 88Q-196 70 -216 20ZM216 20L104 62L140 88Q196 70 216 20Z',
          '#ffce54'
        );
        a.circle(-150, 60, 10, '#132536').circle(150, 60, 10, '#132536');
        a.path('M-58 300Q0 268 58 300L30 352Q0 372 -30 352Z', '#060c13');
      });
      const sy = a.h * (a.tall ? 0.665 : 0.86);
      a.ridge(sy + 40, 60, 0.5, '#0a1420');
      a.group({ transform: `translate(${a.fx} ${sy + 34})` }, () => {
        a.rect(-230, -110, 460, 130, '#060c13')
          .rect(-34, -210, 68, 220, '#060c13')
          .poly(
            [
              [-46, -210],
              [0, -310],
              [46, -210],
            ],
            '#060c13'
          );
        for (const s of [-1, 1])
          a.rect(s * 206 - 30, -160, 60, 170, '#060c13').poly(
            [
              [s * 206 - 40, -160],
              [s * 206, -230],
              [s * 206 + 40, -160],
            ],
            '#060c13'
          );
        for (let i = 0; i < 11; i += 1)
          if (i !== 5)
            a.rect(-196 + i * 38, -84, 13, 28, '#ffce54', { rx: 6, opacity: i % 3 ? 0.95 : 0.35 });
        a.circle(0, -176, 15, '#ffce54');
      });
      for (let i = 0; i < 16; i += 1)
        a.pine(a.next() * a.w, sy + 100, a.between(80, 200), '#060c13');
      a.shade(sy - 20, a.h, '#04080e', 0.95);
    },
  },

  // Dance drama: brutalist blocks and one white line.
  'concrete-swans': {
    title: {
      font: 'Helvetica Neue',
      weight: 700,
      color: '#ffffff',
      align: 'left',
      spacing: -40,
      leading: 0.14,
      lines: [{ text: 'Concrete' }, { text: 'Swans' }],
    },
    place: 'top',
    maxHeight: 0.19,
    ink: '#fff1e2',
    scene: (a) => {
      a.sky('#d9532c', '#e98a4e', '#f3c089');
      const block = (x: number, y: number, w: number, h: number, face: string, side: string) => {
        a.rect(x, y, w, h, face)
          .poly(
            [
              [x + w, y],
              [x + w + 60, y - 40],
              [x + w + 60, y + h],
              [x + w, y + h],
            ],
            side
          )
          .poly(
            [
              [x, y],
              [x + 60, y - 40],
              [x + w + 60, y - 40],
              [x + w, y],
            ],
            '#c9c1b6'
          );
        for (let i = 0; i < Math.floor(h / 74); i += 1)
          for (let j = 0; j < Math.floor(w / 66); j += 1)
            a.rect(x + 16 + j * 66, y + 22 + i * 74, 40, 40, '#4c4743', { opacity: 0.85 });
      };
      const s = a.fx;
      block(s - 520, a.h * 0.34, 300, a.h, '#a19a91', '#6c665f');
      block(s + 230, a.h * 0.24, 300, a.h, '#8f8880', '#5c5751');
      block(s - 260, a.h * 0.52, 260, a.h, '#b5aea4', '#79736b');
      const gy = a.h * 0.82;
      a.rect(0, gy, a.w, a.h, '#3b3734');
      const swan =
        'M-250 250C-300 120 -170 60 -30 100C60 120 90 60 60 -40C30 -160 60 -290 170 -290C240 -290 262 -230 246 -196C220 -216 190 -214 176 -186C150 -130 190 -60 190 60C190 190 60 260 -60 262C-130 264 -200 262 -250 250Z';
      a.group(
        {
          transform: `translate(${s - 10} ${gy - 280}) scale(1.15)`,
          filter: a.shadow(24, 20, 14, 0.35),
        },
        () => {
          a.path(swan, '#fbf8f3')
            .path('M244 -232L322 -190L238 -196Z', '#1c1a19')
            .circle(214, -248, 9, '#1c1a19');
          a.stroke(
            'M-220 200C-150 120 -60 130 30 170M-190 226C-110 170 -30 180 60 200',
            '#d8d1c8',
            9,
            { 'stroke-linecap': 'round' }
          );
        }
      );
      a.group({ transform: `translate(${s + 250} ${gy + 10}) scale(2.5)` }, () => {
        a.circle(0, -96, 6, '#1c1a19').path(
          'M-7 -86Q0 -90 7 -86L5 -56L18 -46L-18 -46L-5 -56Z',
          '#1c1a19'
        );
        a.stroke(
          'M-5 -84Q-26 -100 -14 -122M5 -84Q28 -96 22 -120M-3 -48L-2 0M3 -48L30 -36L10 -22',
          '#1c1a19',
          5,
          { 'stroke-linecap': 'round', 'stroke-linejoin': 'round' }
        );
      });
      a.shade(a.h * 0.72, a.h, '#1c1a19', 0.85);
    },
  },

  // Ghost story: the girl is the clapper of the bell.
  'nine-bells-for-mara': {
    title: {
      font: 'Didot',
      weight: 400,
      color: '#f4ecff',
      leading: 0.34,
      lines: [{ text: 'Nine Bells' }, { text: 'for Mara', style: 'italic' }],
    },
    place: 'bottom',
    maxHeight: 0.2,
    ink: '#cbbde6',
    scene: (a) => {
      a.fill(
        a.rad(
          [
            [0, '#8a7bc8'],
            [0.45, '#3a2f6b'],
            [1, '#0f0b22'],
          ],
          a.fx / a.w,
          0.42,
          0.8
        )
      );
      const [x, y] = [a.fx, a.h * (a.tall ? 0.36 : 0.44)];
      const k = a.tall ? 1.3 : 1.12;
      a.rect(0, 0, a.w, 34, '#0a0718').rect(x - 9, 0, 18, y - 290 * k, '#0a0718');
      a.group({ transform: `translate(${x} ${y}) scale(${k})` }, () => {
        a.circle(0, -290, 26, 'none', { stroke: '#0a0718', 'stroke-width': 14 });
        a.path(
          'M-62 -262Q0 -300 62 -262Q120 -230 130 -90Q138 60 214 130Q230 150 214 168H-214Q-230 150 -214 130Q-138 60 -130 -90Q-120 -230 -62 -262Z',
          a.lin(
            [
              [0, '#0a0718'],
              [0.45, '#1c1540'],
              [0.62, '#4d4191'],
              [0.75, '#1c1540'],
              [1, '#0a0718'],
            ],
            [0, 0],
            [1, 0]
          )
        );
        a.stroke(
          'M-134 -60Q0 -34 134 -60M-150 10Q0 40 150 10M-206 128Q0 160 206 128',
          '#a797e6',
          3,
          { opacity: 0.55 }
        );
        a.oval(0, 168, 214, 22, '#060412');
        a.glow(0, 250, 230, '#fff7da', 0.6);
        a.person(0, 392, 232, '#060412', { child: true, dress: true });
        a.stroke('M-6 170V190M6 170V190', '#060412', 5);
      });
      for (let i = 1; i <= 9; i += 1)
        a.circle(
          x - 5 * 52 + i * 52,
          a.h * (a.tall ? 0.928 : 0.955),
          8,
          i === 9 ? 'none' : '#cbbde6',
          { stroke: '#cbbde6', 'stroke-width': 3 }
        );
      a.fog(a.h * 0.74, 170, '#8a7bc8', 0.35);
      a.shade(a.h * 0.7, a.h, '#0a0718', 0.9);
    },
  },

  // Halftone, dust and engines.
  'dust-derby': {
    title: {
      font: 'Impact',
      color: '#ffd21f',
      leading: 0.08,
      tilt: -8,
      lines: [
        { text: 'DUST', size: 'fit', style: 'italic' },
        { text: 'DERBY', style: 'italic' },
      ],
    },
    place: 'top',
    width: 0.78,
    maxHeight: 0.37,
    ink: '#2a0f0a',
    scene: (a) => {
      a.fill('#f26a1b');
      const [cx, cy] = [a.fx, a.h * 0.64];
      for (let i = 0; i < 30; i += 1) {
        const [v, u] = [(i / 30) * 6.283, ((i + 0.5) / 30) * 6.283];
        a.poly(
          [
            [cx, cy],
            [cx + Math.cos(v) * 2200, cy + Math.sin(v) * 2200],
            [cx + Math.cos(u) * 2200, cy + Math.sin(u) * 2200],
          ],
          '#d8480f'
        );
      }
      for (let r = 0; r < 26; r += 1)
        for (let c = 0; c < a.w / 34 + 1; c += 1) {
          const size = 15 * (r / 26);
          a.circle(c * 34 + (r % 2) * 17, a.h * 0.52 + r * 22, size, '#ffb43a', { opacity: 0.75 });
        }
      a.swell(a.h * 0.87, 20, 1.2, '#2a0f0a');
      const cloud = (x: number, y: number, k: number, fill: string) => {
        for (let i = 0; i < 9; i += 1)
          a.circle(
            x + a.between(-150, 150) * k,
            y + a.between(-70, 60) * k,
            a.between(46, 100) * k,
            fill
          );
      };
      cloud(cx - 330, a.h * 0.8, 1.2, '#ffe0ad');
      cloud(cx - 230, a.h * 0.83, 0.9, '#ffc877');
      a.group(
        { transform: `translate(${cx - 270} ${a.h * 0.87 - 268}) rotate(-13 270 160) scale(1.18)` },
        () => {
          a.path('M10 190L40 128L150 108L196 40H330L372 104L486 128L512 190Z', '#2a0f0a').path(
            'M36 180L56 140L158 120H380L478 140L492 180Z',
            '#e5202b'
          );
          a.path('M176 112L212 56H262V112ZM276 112V56H318L350 112Z', '#ffe0ad');
          a.stroke('M190 44L150 110M196 40H330L372 108M264 40V-6M250 -8H300', '#2a0f0a', 12, {
            'stroke-linejoin': 'round',
          });
          a.circle(238, 84, 18, '#2a0f0a')
            .circle(420, 158, 26, '#ffd21f')
            .add(
              '<text x="420" y="169" text-anchor="middle" font-family="Impact" font-size="30" fill="#2a0f0a">7</text>'
            );
          a.poly(
            [
              [486, 128],
              [560, 118],
              [512, 150],
            ],
            '#ffd21f'
          );
          for (const x of [104, 420]) {
            a.circle(x, 204, 68, '#2a0f0a');
            for (let i = 0; i < 12; i += 1)
              a.rect(x - 9, 128, 18, 18, '#2a0f0a', { transform: `rotate(${i * 30} ${x} 204)` });
            a.circle(x, 204, 32, '#ffd21f').circle(x, 204, 13, '#2a0f0a');
          }
        }
      );
      for (let i = 0; i < 40; i += 1)
        a.circle(
          cx + a.between(-600, 300),
          a.h * 0.86 - a.next() ** 2 * 420,
          a.between(3, 13),
          '#2a0f0a'
        );
      cloud(cx - 420, a.h * 0.93, 1.1, '#fff1d6');
      a.rect(0, a.h * 0.945, a.w, a.h, '#fff1d6', { opacity: a.tall ? 1 : 0 });
    },
  },

  // Documentary: the sea as folded paper.
  'how-to-fold-an-ocean': {
    title: {
      font: 'Avenir Next',
      weight: 700,
      color: '#0c3553',
      align: 'left',
      leading: 0.3,
      lines: [{ text: 'How to Fold' }, { text: 'an Ocean' }],
    },
    place: 'top',
    width: 0.72,
    maxHeight: 0.17,
    billing: '#d5ecf2',
    ink: '#0c3553',
    scene: (a) => {
      a.fill('#f4efe4').circle(a.fx + 210, a.h * 0.32, 104, '#f0795a', {
        filter: a.shadow(8, 10, 8, 0.2),
      });
      const blues = ['#cfe8ec', '#9ed3dd', '#62b4c9', '#338fb0', '#1b6b92', '#114d72', '#0c3553'];
      blues.forEach((color, i) => {
        const y = a.h * 0.42 + i * a.h * 0.088;
        const step = 130 + i * 22;
        const shift = (i * 73) % step;
        const height = 66 + i * 11;
        a.group({ filter: a.shadow(0, -7, 9, 0.28) }, () => {
          const points: [number, number][] = [[-10, a.h + 10]];
          for (let x = -shift - step; x < a.w + step; x += step)
            points.push([x, y + height], [x + step * 0.62, y]);
          points.push([a.w + 10, a.h + 10]);
          a.poly(points, color);
        });
        for (let x = -shift - step; x < a.w + step; x += step) {
          a.poly(
            [
              [x + step * 0.62, y],
              [x + step, y + height],
              [x + step * 0.7, y + height * 2.4],
            ],
            '#000',
            { opacity: 0.09 }
          );
          a.poly(
            [
              [x, y + height],
              [x + step * 0.62, y],
              [x + step * 0.7, y + height * 2.4],
            ],
            '#fff',
            { opacity: 0.13 }
          );
        }
        if (i === 2) {
          a.group(
            {
              transform: `translate(${a.fx - 60} ${y - 6}) rotate(-6) scale(1.5)`,
              filter: a.shadow(6, 12, 7, 0.3),
            },
            () => {
              a.poly(
                [
                  [-120, 0],
                  [120, 0],
                  [70, 62],
                  [-70, 62],
                ],
                '#ffffff'
              )
                .poly(
                  [
                    [0, -110],
                    [58, 0],
                    [-58, 0],
                  ],
                  '#f7f3ea'
                )
                .poly(
                  [
                    [0, -110],
                    [58, 0],
                    [0, 0],
                  ],
                  '#dcd6c8'
                )
                .poly(
                  [
                    [-120, 0],
                    [-58, 0],
                    [-70, 62],
                  ],
                  '#e6e0d3'
                )
                .poly(
                  [
                    [120, 0],
                    [58, 0],
                    [70, 62],
                  ],
                  '#cfc8b8'
                );
            }
          );
        }
      });
    },
  },

  // Small-town comedy in a bowl.
  'soup-for-the-mayor': {
    title: {
      font: 'Superclarendon',
      weight: 700,
      color: '#fff6e0',
      leading: 0.2,
      lines: [
        { text: 'SOUP', font: 'Rockwell', size: 'fit' },
        { text: 'for the Mayor', font: 'Snell Roundhand', size: 1 },
      ],
    },
    place: 'bottom',
    width: 0.62,
    maxHeight: 0.24,
    ink: '#fff6e0',
    scene: (a) => {
      a.fill('#c22f26');
      const step = 90;
      for (let y = 0; y < a.h / step; y += 1)
        for (let x = 0; x < a.w / step + 1; x += 1)
          if ((x + y) % 2) a.rect(x * step, y * step, step, step, '#b2271f');
      const [x, y] = [a.fx, a.h * (a.tall ? 0.53 : 0.62)];
      a.oval(x, y + 180, 440, 60, '#fff6e0', { filter: a.shadow(0, 18, 14, 0.35) }).oval(
        x,
        y + 170,
        330,
        36,
        '#e6d9bd'
      );
      a.group({ filter: a.blur(12), opacity: 0.55 }, () => {
        for (const s of [-1, 0, 1])
          a.stroke(`M${x + s * 150} ${y - 160}q-60 -90 0 -180t0 -200`, '#fff', 34, {
            'stroke-linecap': 'round',
          });
      });
      a.path(
        `M${x - 370} ${y - 60}H${x + 370}Q${x + 360} ${y + 170} ${x + 130} ${y + 190}H${x - 130}Q${x - 360} ${y + 170} ${x - 370} ${y - 60}Z`,
        a.lin([
          [0, '#fffaf0'],
          [1, '#e9dcc0'],
        ])
      );
      a.stroke(`M${x - 356} ${y + 10}Q${x} ${y + 60} ${x + 356} ${y + 10}`, '#2f6f9f', 14).stroke(
        `M${x - 346} ${y + 40}Q${x} ${y + 92} ${x + 346} ${y + 40}`,
        '#2f6f9f',
        5
      );
      a.oval(x, y - 60, 370, 78, '#fffaf0')
        .oval(x, y - 56, 338, 62, '#f0a63a')
        .oval(x - 60, y - 66, 210, 26, '#ffc566', { opacity: 0.7 });
      const houses = ['#fff6e0', '#7cb7a5', '#f7d160', '#e98a6b', '#a5c4e0'];
      for (let i = 0; i < 9; i += 1) {
        const w = 58;
        const hx = x - 262 + i * 60;
        const lift = 30 * Math.cos(((i - 4) / 4.6) * 1.57);
        const h = 70 + ((i * 37) % 60);
        a.rect(hx, y - 30 - lift - h, w - 6, h, houses[i % 5]).poly(
          [
            [hx - 6, y - 30 - lift - h],
            [hx + w / 2 - 3, y - 72 - lift - h],
            [hx + w, y - 30 - lift - h],
          ],
          i % 2 ? '#7a2a20' : '#4b5a70'
        );
        for (let j = 0; j < Math.floor(h / 40); j += 1)
          a.rect(hx + 10, y - 20 - lift - h + j * 36, 12, 16, '#4b3a30').rect(
            hx + 30,
            y - 20 - lift - h + j * 36,
            12,
            16,
            '#4b3a30'
          );
      }
      a.group({ transform: `translate(${x} ${y - 60})` }, () => {
        a.rect(-24, -250, 48, 200, '#fff6e0')
          .poly(
            [
              [-32, -250],
              [0, -330],
              [32, -250],
            ],
            '#7a2a20'
          )
          .circle(0, -210, 17, '#fff')
          .stroke('M0 -210V-222M0 -210H9', '#4b3a30', 4);
      });
      for (let i = 0; i < 9; i += 1)
        a.circle(
          x + a.between(-280, 280),
          y - 30 + a.between(-8, 16),
          a.between(7, 14),
          ['#e4572e', '#6b8f3a', '#fff6e0'][i % 3]
        );
      a.oval(x, y - 60, 370, 78, 'none', {
        stroke: '#e9dcc0',
        'stroke-width': 9,
        'clip-path': a.clip(`<rect x="0" y="${y - 58}" width="${a.w}" height="200"/>`),
      });
      a.group({ transform: `translate(${x + 330} ${y - 90}) rotate(38)` }, () =>
        a
          .rect(-13, -330, 26, 340, '#cfd6da', { rx: 13 })
          .rect(-5, -320, 7, 300, '#fff', { rx: 3, opacity: 0.7 })
      );
    },
  },

  // Departures hall after the last departure.
  'terminal-garden': {
    title: {
      font: 'Optima',
      weight: 700,
      color: '#ffffff',
      leading: 0.4,
      lines: [
        { text: 'TERMINAL', size: 'fit', spacing: 120 },
        { text: 'GARDEN', spacing: 330 },
      ],
    },
    place: 'top',
    maxHeight: 0.2,
    ink: '#e6f3df',
    scene: (a) => {
      a.sky('#214d43', '#6fa782', '#e7e2a6', '#f8efc9');
      const hy = a.h * 0.64;
      a.glow(a.fx, hy - 130, 620, '#fff6c4', 0.9);
      a.group({ opacity: 0.55 }, () =>
        a.path(
          `M${a.fx - 300} ${hy - 70}q110 -44 300 -40l250 -4q50 2 60 16q-14 14 -60 14h-250q-200 6 -300 14zM${a.fx + 180} ${hy - 110}l70 -110h36l-30 112zM${a.fx - 40} ${hy - 86}l-120 70h50l170 -66z`,
          '#5c8a78'
        )
      );
      const ribs = 9;
      for (let i = 0; i <= ribs; i += 1) {
        const x = (i / ribs) * a.w;
        a.stroke(
          `M${x} ${hy + 10}Q${x + (a.fx - x) * 0.18} ${a.h * 0.2} ${a.fx + (x - a.fx) * 0.35} 0`,
          '#1a3d37',
          13
        );
      }
      for (let i = 0; i < 5; i += 1)
        a.stroke(
          `M0 ${a.h * (0.1 + i * 0.12)}Q${a.fx} ${a.h * (0.03 + i * 0.12)} ${a.w} ${a.h * (0.1 + i * 0.12)}`,
          '#1a3d37',
          5,
          { opacity: 0.8 }
        );
      a.rect(
        0,
        hy,
        a.w,
        a.h,
        a.lin([
          [0, '#b9c48d'],
          [0.4, '#5b8a63'],
          [1, '#17342d'],
        ])
      );
      a.glitter(a.fx, hy, a.h * 0.9, 700, '#fff8d2', 60);
      a.group({ transform: `translate(${a.fx - 40} ${hy + 40})` }, () => {
        a.rect(-210, -400, 420, 120, '#13302b', { rx: 6 })
          .rect(-130, -430, 5, 34, '#13302b')
          .rect(126, -430, 5, 34, '#13302b');
        for (let i = 0; i < 4; i += 1)
          a.add(
            `<text x="-192" y="${-374 + i * 25}" font-family="Andale Mono" font-size="20" fill="${i === 2 ? '#ff9f55' : '#ffe58a'}">${['SEEDLINGS   GATE 4  BOARDING', 'FERNS       GATE 7  ON TIME', 'PEOPLE      ------  CANCELLED', 'MOSS        GATE 1  ARRIVED'][i]}</text>`
          );
      });
      const fern = (x: number, y: number, k: number, fill: string) => {
        for (let i = 0; i < 9; i += 1) {
          const lean = (i - 4) * 0.34;
          const l = k * a.between(0.8, 1.2);
          const [tx, ty] = [x + Math.sin(lean) * l, y - Math.cos(lean) * l];
          a.path(
            `M${x - 6} ${y}Q${x + Math.sin(lean) * l * 0.3 - 26} ${y - l * 0.6} ${tx} ${ty}Q${x + Math.sin(lean) * l * 0.4 + 30} ${y - l * 0.5} ${x + 6} ${y}Z`,
            fill
          );
        }
      };
      for (let i = 0; i < 9; i += 1)
        fern(a.next() * a.w, hy + a.between(20, 100), a.between(90, 210), '#3f7452');
      for (const s of [-1, 1])
        for (let i = 0; i < 3; i += 1)
          a.rect(a.fx + s * (200 + i * 74) - 30, hy + 60, 60, 70, '#13302b', { rx: 10 });
      a.person(a.fx + 20, hy + 150, 200, '#0d211d', { child: true });
      for (let i = 0; i < 11; i += 1) {
        const x = (i / 10) * a.w;
        if (Math.abs(x - a.fx) > 190)
          fern(x, a.h * 0.98, a.between(260, 440), i % 2 ? '#122e27' : '#1c4538');
      }
      a.shade(a.h * 0.85, a.h, '#0a1c18', 0.9);
    },
  },

  // A gothic nave made of cables.
  'cathedral-of-wires': {
    title: {
      font: 'Andale Mono',
      weight: 700,
      color: '#d5ffe6',
      leading: 0.5,
      glow: '#19e68c',
      lines: [
        { text: 'cathedral_of', size: 'fit' },
        { text: 'WIRES', size: 'fit' },
      ],
    },
    place: 'bottom',
    width: 0.66,
    maxHeight: 0.22,
    ink: '#7fdcae',
    scene: (a) => {
      a.fill('#020706');
      const [cx, base] = [a.fx, a.h * 0.9];
      a.glow(cx, a.h * 0.46, 560, '#17e68a', 0.55);
      const arch = (half: number, top: number) =>
        `M${cx - half} ${base}V${top + half * 1.25}Q${cx - half} ${top + half * 0.35} ${cx} ${top}Q${cx + half} ${top + half * 0.35} ${cx + half} ${top + half * 1.25}V${base}`;
      for (let i = 0; i < 26; i += 1) {
        const half = 70 + i * i * 1.15 + i * 5;
        a.stroke(
          arch(half, a.h * 0.3 - i * 15),
          i % 5 === 0 ? '#e6fff2' : ['#17e68a', '#0fae69', '#3df5b0', '#0a7a4a'][i % 4],
          i % 5 === 0 ? 2.6 : 1.8 + a.next() * 3,
          { opacity: 0.95 - i * 0.024 }
        );
      }
      for (let i = 0; i < 46; i += 1) {
        const x = cx + a.between(-1, 1) * a.w * 0.75;
        const sag = a.between(60, 330);
        a.stroke(
          `M${x} 0C${x + 20} ${sag} ${cx + (x - cx) * 0.35} ${sag * 0.6} ${cx + (x - cx) * 0.2} ${a.h * a.between(0.16, 0.34)}`,
          a.next() > 0.8 ? '#ff7d4d' : '#0c5a3a',
          a.between(1.5, 5),
          { opacity: 0.8 }
        );
      }
      for (let i = 0; i < 90; i += 1) {
        const v = a.next();
        const x = cx + a.between(-1, 1) * (90 + v * 620);
        a.circle(
          x,
          a.h * 0.35 + v * a.h * 0.5,
          a.between(1.5, 5),
          a.next() > 0.85 ? '#ff7d4d' : '#b8ffd9'
        );
      }
      a.circle(cx, a.h * 0.44, 56, 'none', { stroke: '#e6fff2', 'stroke-width': 4 });
      for (let i = 0; i < 12; i += 1) {
        const v = (i / 12) * 6.283;
        a.stroke(
          `M${cx} ${a.h * 0.44}L${cx + Math.cos(v) * 56} ${a.h * 0.44 + Math.sin(v) * 56}`,
          '#e6fff2',
          2.5
        );
      }
      a.poly(
        [
          [cx - 70, base],
          [cx + 70, base],
          [cx + 420, a.h],
          [cx - 420, a.h],
        ],
        '#0c5a3a',
        { opacity: 0.4 }
      );
      a.person(cx, base + 10, 210, '#000', { long: true });
      a.shade(a.h * 0.68, a.h, '#010403', 0.92);
    },
  },

  // Typographic broadside; the title is the picture.
  'captain-brack': {
    title: {
      font: 'Rockwell',
      weight: 700,
      color: '#2b1a12',
      leading: 0.24,
      lines: [
        { text: 'The Extraordinarily Long', size: 'fit' },
        { text: 'and only partly truthful', font: 'Snell Roundhand', size: 'fit' },
        { text: 'VOYAGE', font: 'Phosphate', size: 'fit', color: '#b3271e' },
        { text: 'OF CAPTAIN', font: 'Copperplate', size: 'fit' },
        { text: 'Ottoline Brack', font: 'Bodoni 72', size: 'fit' },
        { text: '& her Reluctant', font: 'American Typewriter', size: 'fit' },
        { text: 'GOAT', font: 'Impact', size: 0.62, color: '#1f6f78' },
      ],
    },
    place: 'top',
    width: 0.72,
    maxHeight: 0.58,
    tagline: false,
    billing: false,
    ink: '#2b1a12',
    scene: (a) => {
      a.fill('#efdfb8').fill(
        a.rad(
          [
            [0.5, '#c99c55', 0],
            [1, '#8a5a24', 0.55],
          ],
          0.5,
          0.5,
          0.75
        )
      );
      a.rect(34, 34, a.w - 68, a.h - 68, 'none', { stroke: '#2b1a12', 'stroke-width': 7 }).rect(
        50,
        50,
        a.w - 100,
        a.h - 100,
        'none',
        { stroke: '#2b1a12', 'stroke-width': 2.5 }
      );
      const [x, y] = [a.fx, a.tall ? 1290 : 860];
      const clip = a.clip(`<rect x="54" y="54" width="${a.w - 108}" height="${a.h - 108}"/>`);
      a.group({ 'clip-path': clip }, () => {
        const k = a.tall ? 0.62 : 1.5;
        a.group({ transform: `translate(${x} ${y - 40 * k}) scale(${k}) rotate(-4)` }, () => {
          a.path('M-260 0H270L214 96H-196Z', '#2b1a12')
            .rect(-236, 26, 480, 9, '#efdfb8')
            .path('M270 0L380 -56L352 -6L250 20Z', '#2b1a12');
          for (const [mx, mh] of [
            [-150, 330],
            [10, 420],
            [160, 340],
          ] as const) {
            a.rect(mx - 6, -mh, 12, mh, '#2b1a12');
            for (let i = 0; i < 3; i += 1) {
              const w = 74 - i * 14;
              const top = -mh + 30 + (2 - i) * (mh / 3.4);
              a.path(
                `M${mx - w} ${top}H${mx + w}Q${mx + w + 26} ${top + 46} ${mx + w - 4} ${top + mh / 3.9}H${mx - w + 4}Q${mx - w + 26} ${top + 46} ${mx - w} ${top}Z`,
                i % 2 ? '#efdfb8' : '#b3271e',
                { stroke: '#2b1a12', 'stroke-width': 5 }
              );
            }
          }
          a.path('M10 -420h64l-14 16l14 16h-64z', '#1f6f78');
          a.group({ transform: 'translate(300 -66) scale(0.9)' }, () => {
            a.path(
              'M-60 0V-46Q-64 -84 -20 -84H22L48 -118Q54 -132 76 -126L104 -106L92 -92L68 -92Q56 -60 44 -46V0H32V-34H-44V0Z',
              '#fff8e6',
              { stroke: '#2b1a12', 'stroke-width': 6 }
            );
            a.stroke('M58 -126Q44 -160 16 -154M70 -128Q66 -160 42 -170M88 -94v24', '#2b1a12', 7, {
              'stroke-linecap': 'round',
            }).circle(74, -112, 4, '#2b1a12');
          });
        });
        for (let i = 0; i < 5; i += 1) {
          const wy = y + i * 40;
          const size = 64;
          let d = `M0 ${wy}`;
          for (let j = 0; j < a.w / size + 1; j += 1) d += `q${size / 2} ${-34} ${size} 0`;
          a.path(`${d}V${a.h}H0Z`, i % 2 ? '#2c8790' : '#1f6f78', {
            stroke: '#efdfb8',
            'stroke-width': 4,
            transform: `translate(${-(i % 2) * 32} 0)`,
          });
        }
      });
    },
  },

  // One letter, one idea.
  o: {
    title: {
      font: 'Helvetica Neue',
      weight: 700,
      color: '#111111',
      lines: [{ text: 'Ø' }],
    },
    place: 'middle',
    width: 0.52,
    maxHeight: 0.4,
    ink: '#111111',
    scene: (a) => {
      a.fill('#ecebe7').circle(a.fx, a.h * (a.tall ? 0.46 : 0.5), 360, '#ff3b1d');
    },
  },

  // Summer at a Japanese lighthouse, in the manner of a woodblock print.
  todaimori: {
    title: {
      font: 'Hiragino Mincho ProN',
      weight: 600,
      color: '#12304f',
      leading: 0.42,
      lines: [
        { text: '灯台守の夏' },
        { text: 'THE LIGHTHOUSE KEEPER’S SUMMER', font: 'Optima', size: 'fit', spacing: 60 },
      ],
    },
    place: 'top',
    width: 0.76,
    maxHeight: 0.16,
    billing: '#cfe4ee',
    ink: '#12304f',
    scene: (a) => {
      a.sky('#5fb5dc', '#a9dbe6', '#f9efd8');
      const cloud = (x: number, y: number, k: number) => {
        for (const [dx, dy, r] of [
          [0, 0, 90],
          [80, 20, 70],
          [-85, 24, 72],
          [40, -70, 74],
          [-40, -60, 66],
          [10, -128, 58],
          [150, 50, 48],
          [-160, 52, 46],
        ] as const)
          a.circle(x + dx * k, y + dy * k, r * k, '#fff');
        a.rect(x - 230 * k, y + 60 * k, 460 * k, 60 * k, '#fff', { rx: 30 * k });
      };
      const hy = a.h * 0.66;
      cloud(a.fx - 250, hy - 190, 1.7);
      cloud(a.fx + 400, hy - 110, 1.1);
      a.rect(0, hy, a.w, a.h, '#2f7fae').rect(0, hy, a.w, 5, '#12304f');
      for (let i = 0; i < 6; i += 1) {
        const y = hy + 40 + i * 62;
        const s = 90 + i * 24;
        let d = `M${-s * (i % 2 ? 0.5 : 0)} ${y}`;
        for (let j = 0; j < a.w / s + 2; j += 1) d += `q${s / 2} ${-24 - i * 5} ${s} 0`;
        a.path(
          `${d}V${a.h}H0Z`,
          ['#3f93bf', '#2f7fae', '#256b98', '#1c5882', '#16466b', '#12304f'][i],
          { stroke: '#e9f5f2', 'stroke-width': 4 }
        );
      }
      const x = a.fx + 150;
      a.path(
        `M${x - 330} ${hy + 170}Q${x - 210} ${hy + 10} ${x - 90} ${hy - 20}L${x + 110} ${hy - 26}Q${x + 260} ${hy + 40} ${x + 340} ${hy + 180}Z`,
        '#4d7a4a',
        { stroke: '#12304f', 'stroke-width': 5 }
      );
      a.path(
        `M${x - 62} ${hy - 20}L${x - 40} ${hy - 390}H${x + 40}L${x + 62} ${hy - 20}Z`,
        '#fffdf6',
        { stroke: '#12304f', 'stroke-width': 5 }
      );
      a.path(
        `M${x - 52} ${hy - 180}L${x - 47} ${hy - 270}H${x + 47}L${x + 52} ${hy - 180}Z`,
        '#d8432f'
      );
      a.rect(x - 56, hy - 406, 112, 18, '#12304f')
        .rect(x - 30, hy - 462, 60, 58, '#ffe59a', { stroke: '#12304f', 'stroke-width': 5 })
        .path(`M${x - 42} ${hy - 460}Q${x} ${hy - 520} ${x + 42} ${hy - 460}Z`, '#d8432f', {
          stroke: '#12304f',
          'stroke-width': 5,
        });
      a.rect(x + 74, hy - 90, 96, 66, '#fffdf6', { stroke: '#12304f', 'stroke-width': 5 }).path(
        `M${x + 62} ${hy - 88}L${x + 122} ${hy - 132}L${x + 184} ${hy - 88}Z`,
        '#d8432f',
        { stroke: '#12304f', 'stroke-width': 5 }
      );
      a.person(x - 150, hy + 36, 118, '#12304f', { hat: true });
      a.birds(a.fx - 180, hy - 420, 6, 340, '#12304f');
      a.rect(a.tall ? 836 : a.w - 150, a.h - 210, 62, 62, '#d8432f', { rx: 8 });
      a.add(
        `<text x="${(a.tall ? 836 : a.w - 150) + 31}" y="${a.h - 163}" text-anchor="middle" font-family="Hiragino Mincho ProN" font-weight="600" font-size="42" fill="#fff">夏</text>`
      );
    },
  },

  // Right-to-left title over a sleeping port.
  'moon-over-the-port': {
    title: {
      font: 'Al Nile',
      weight: 700,
      color: '#ffe8b8',
      leading: 0.4,
      lines: [{ text: 'قمر فوق الميناء', font: 'Geeza Pro' }],
    },
    place: 'bottom',
    maxHeight: 0.15,
    ink: '#e6cf9f',
    scene: (a) => {
      a.sky('#0a1a3a', '#1c3e6e', '#4d6f8f', '#c99a72');
      a.stars(150, a.h * 0.45, '#ffe8b8');
      const hy = a.h * 0.6;
      const [mx, my] = [a.fx + 60, a.h * 0.24];
      a.glow(mx, my, 420, '#ffe8b8', 0.4).path(
        `M${mx + 50} ${my - 150}A160 160 0 1 0 ${mx + 50} ${my + 150}A122 122 0 1 1 ${mx + 50} ${my - 150}Z`,
        '#ffe8b8'
      );
      let x = -20;
      while (x < a.w) {
        const w = a.between(70, 150);
        const h = a.between(60, 170);
        a.rect(x, hy - h, w, h + 6, '#13264a');
        const kind = a.next();
        if (kind > 0.72)
          a.path(
            `M${x + 8} ${hy - h}Q${x + w / 2} ${hy - h - w * 0.8} ${x + w - 8} ${hy - h}Z`,
            '#13264a'
          ).rect(x + w / 2 - 2, hy - h - w * 0.62, 4, 40, '#13264a');
        if (kind < 0.16)
          a.rect(x + w / 2 - 13, hy - h - 180, 26, 190, '#13264a').path(
            `M${x + w / 2 - 20} ${hy - h - 178}Q${x + w / 2} ${hy - h - 240} ${x + w / 2 + 20} ${hy - h - 178}Z`,
            '#13264a'
          );
        for (let i = 0; i < 4; i += 1)
          if (a.next() > 0.4)
            a.path(`M${x + 14 + i * 26} ${hy - h * 0.4}v-14q6 -12 12 0v14z`, '#ffc860', {
              opacity: 0.9,
            });
        x += w + a.between(-6, 8);
      }
      a.rect(
        0,
        hy,
        a.w,
        a.h,
        a.lin([
          [0, '#7d6b72'],
          [0.2, '#2f4f78'],
          [1, '#071229'],
        ])
      );
      a.glitter(mx, hy + 8, a.h * 0.86, 330, '#ffe8b8', 120);
      const dhow = (dx: number, dy: number, k: number) =>
        a.group({ transform: `translate(${a.fx + dx} ${hy + dy}) scale(${k})` }, () => {
          a.path('M-170 -34Q-60 14 130 -10L196 -58Q190 30 110 44H-90Q-150 30 -170 -34Z', '#050d1f')
            .path('M-20 -14L-34 -330L-20 -330L-6 -14Z', '#050d1f')
            .path('M-150 -60Q-40 -170 110 -400Q120 -190 60 -46Q-40 -30 -150 -60Z', '#0d1c3a');
          a.stroke('M-150 -60Q-40 -170 110 -400', '#ffe8b8', 4, { opacity: 0.6 }).glow(
            150,
            -70,
            60,
            '#ffc860',
            0.9
          );
        });
      dhow(270, 110, 0.6);
      dhow(-120, 260, 1.05);
      a.shade(a.h * 0.7, a.h, '#050d1f', 0.9);
    },
  },

  // Announced: a needle pulls a comet through the night like thread.
  'the-comet-tailor': {
    title: {
      font: 'Bodoni 72',
      weight: 400,
      color: '#fff5e1',
      leading: 0.24,
      lines: [{ text: 'The', style: 'italic', size: 0.5 }, { text: 'Comet Tailor' }],
    },
    place: 'bottom',
    maxHeight: 0.18,
    ink: '#f0dcb4',
    scene: (a) => {
      a.sky('#0b0f33', '#251a57', '#6a2d6b', '#d5665f');
      a.stars(260, a.h * 0.8, '#fff5e1', 3);
      const [x, y] = [a.fx, a.h * (a.tall ? 0.4 : 0.44)];
      const thread = `M${x + 330} ${y - 330}C${x + 60} ${y - 420} ${x - 260} ${y - 300} ${x - 190} ${y - 90}S${x + 260} ${y - 40} ${x + 210} ${y + 130}S${x - 230} ${y + 220} ${x - 300} ${y + 330}`;
      a.stroke(thread, '#ffd98a', 46, {
        opacity: 0.16,
        filter: a.blur(16),
        'stroke-linecap': 'round',
      });
      a.stroke(thread, '#fff0c4', 7, { 'stroke-linecap': 'round' }).stroke(thread, '#fff', 14, {
        'stroke-dasharray': '2 58',
        'stroke-linecap': 'round',
      });
      a.glow(x + 330, y - 330, 230, '#fff0c4', 1).circle(x + 330, y - 330, 30, '#fff');
      a.group({ transform: `translate(${x - 300} ${y + 330}) rotate(36)` }, () => {
        a.path(
          'M-11 -60Q0 -84 11 -60L7 210L0 250L-7 210Z',
          a.lin(
            [
              [0, '#ffffff'],
              [0.5, '#aab4cc'],
              [1, '#f4f6ff'],
            ],
            [0, 0],
            [1, 0]
          )
        ).path('M-3.5 -52Q0 -62 3.5 -52V-14Q0 -6 -3.5 -14Z', '#251a57');
      });
      for (const [bx, by, r, c] of [
        [-230, -190, 40, '#ffb26b'],
        [180, 30, 32, '#8fd3ff'],
        [60, 260, 26, '#ff8f8f'],
      ] as const) {
        a.circle(x + bx, y + by, r, c).circle(x + bx, y + by, r * 0.76, 'none', {
          stroke: '#0b0f33',
          'stroke-width': 3,
          opacity: 0.4,
        });
        for (const [px, py] of [
          [-1, -1],
          [1, -1],
          [-1, 1],
          [1, 1],
        ])
          a.circle(x + bx + px * r * 0.24, y + by + py * r * 0.24, r * 0.12, '#0b0f33');
      }
      a.swell(a.h * (a.tall ? 0.74 : 0.92), 16, 1.2, '#0b0f33');
      a.person(x + 160, a.h * (a.tall ? 0.745 : 0.93), 120, '#0b0f33', { hat: true, long: true });
      a.shade(a.h * 0.72, a.h, '#0b0f33', 0.95);
    },
  },
};
