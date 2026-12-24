import { Artwork } from './artwork';

/** Series artwork, second half. */
export const seriesB: Record<string, Artwork> = {
  // A crown that grew.
  'the-thorn-regency': {
    title: {
      font: 'Luminari',
      color: '#f0d9a0',
      leading: 0.26,
      lines: [
        { text: 'THE', size: 0.4, spacing: 300 },
        { text: 'THORN', size: 'fit' },
        { text: 'REGENCY' },
      ],
    },
    place: 'bottom',
    width: 0.68,
    maxHeight: 0.26,
    ink: '#cfb274',
    light: ['#12060c', '#6e1f35', '#f0c66a'],
    scene: (a) => {
      a.fill(
        a.rad(
          [
            [0, '#6e1f35'],
            [0.5, '#2c0d1b'],
            [1, '#0b0408'],
          ],
          a.fx / a.w,
          0.4,
          0.75
        )
      );
      const [x, y] = [a.fx, a.h * (a.tall ? 0.4 : 0.55)];
      a.glow(x, y - 40, 460, '#f0a55a', 0.4);
      const gold = a.lin([
        [0, '#fff0bd'],
        [0.35, '#d9a441'],
        [0.7, '#8a5a1c'],
        [1, '#e8c063'],
      ]);
      a.group({ transform: `translate(${x} ${y}) scale(${a.tall ? 1.15 : 1.1})` }, () => {
        a.path(
          'M-250 120L-290 -120L-180 -10L-110 -210L-30 -40L0 -270L30 -40L110 -210L180 -10L290 -120L250 120Q0 170 -250 120Z',
          gold,
          { stroke: '#3b230a', 'stroke-width': 6 }
        );
        a.path('M-252 118Q0 170 252 118L262 176Q0 232 -262 176Z', gold, {
          stroke: '#3b230a',
          'stroke-width': 6,
        });
        for (const [gx, gy, c] of [
          [-290, -132, '#b3203a'],
          [-110, -222, '#d8dfe8'],
          [0, -284, '#b3203a'],
          [110, -222, '#d8dfe8'],
          [290, -132, '#b3203a'],
        ] as const)
          a.circle(gx, gy, 19, c, { stroke: '#3b230a', 'stroke-width': 5 }).circle(
            gx - 6,
            gy - 6,
            5,
            '#fff'
          );
        for (let i = -3; i <= 3; i += 1)
          a.oval(i * 68, 168 - Math.abs(i) * 5, 18, 14, i % 2 ? '#b3203a' : '#2f6d5a', {
            stroke: '#3b230a',
            'stroke-width': 4,
          });
        const vine = (d: string) =>
          a
            .stroke(d, '#0c1a10', 20, { 'stroke-linecap': 'round' })
            .stroke(d, '#2f5a37', 9, { 'stroke-linecap': 'round' });
        vine('M-330 260C-190 150 -240 20 -120 60S-60 190 60 110S140 -70 240 10S300 180 380 120');
        vine('M-300 -40C-200 -130 -150 -90 -100 -20S40 40 90 -60S220 -190 330 -210');
        for (const [tx, ty, r] of [
          [-250, 170, -40],
          [-196, 60, 20],
          [-120, 60, -10],
          [-60, 130, 60],
          [10, 138, -20],
          [80, 90, 40],
          [130, -20, -30],
          [240, 8, 10],
          [300, 100, 70],
          [-240, -92, -30],
          [-160, -86, 30],
          [-60, 10, -10],
          [60, -10, 50],
          [130, -120, -40],
          [240, -180, 10],
        ] as const)
          a.path('M-9 0L2 -44L10 0Z', '#0c1a10', {
            transform: `translate(${tx} ${ty}) rotate(${r})`,
          });
        for (const [rx, ry, r] of [
          [-150, 96, 38],
          [170, -34, 44],
          [70, 120, 30],
          [-250, -90, 30],
        ] as const) {
          a.circle(rx, ry, r, '#8f1530')
            .circle(rx, ry, r * 0.72, '#c1294a')
            .circle(rx - 3, ry - 2, r * 0.44, '#e35a72')
            .stroke(`M${rx - r * 0.3} ${ry}q${r * 0.3} ${-r * 0.4} ${r * 0.5} 0`, '#8f1530', 4);
        }
      });
      for (let i = 0; i < 46; i += 1)
        a.circle(a.next() * a.w, a.next() * a.h, a.between(1.5, 5), '#f0b45a', {
          opacity: a.between(0.1, 0.7),
        });
      a.shade(a.h * 0.64, a.h, '#0b0408', 0.95);
    },
  },

  // The office where weather is approved.
  'division-of-weather': {
    title: {
      font: 'Helvetica Neue',
      weight: 700,
      color: '#22313f',
      align: 'left',
      leading: 0.22,
      spacing: -20,
      lines: [{ text: 'Division' }, { text: 'of Weather' }],
    },
    place: 'top',
    width: 0.7,
    maxHeight: 0.19,
    ink: '#22313f',
    light: ['#22313f', '#6d93a6', '#fff0c2'],
    scene: (a) => {
      a.fill('#cddbd9');
      const gy = a.h * 0.78;
      for (let i = 0; i < 24; i += 1) a.rect(i * 84, 0, 3, gy, '#bccdca');
      a.rect(0, gy, a.w, a.h, '#8fa6a3').rect(0, gy - 16, a.w, 16, '#f3f5ee');
      const x = a.fx - 20;
      const cabinet = (cx: number, h: number, open: number) => {
        a.rect(cx + 14, gy + 24, 176, 24, '#000', { opacity: 0.16 })
          .rect(cx, gy + 34 - h, 180, h, '#5f7a80')
          .rect(cx + 180, gy + 34 - h, 18, h, '#48606a');
        for (let i = 0; i < Math.round(h / 120); i += 1) {
          const y = gy + 44 - h + i * 120;
          if (i === open)
            a.rect(cx - 8, y + 4, 196, 100, '#22313f')
              .rect(cx - 30, y + 46, 240, 78, '#7f9aa0', { filter: a.shadow(0, 10, 8, 0.35) })
              .rect(cx + 40, y + 60, 100, 26, '#f3f5ee');
          else
            a.rect(cx + 10, y, 160, 104, '#7f9aa0')
              .rect(cx + 40, y + 16, 100, 26, '#f3f5ee')
              .rect(cx + 64, y + 58, 52, 11, '#33464f', { rx: 5 });
        }
      };
      cabinet(x - 330, 360, 9);
      cabinet(x - 90, 480, 0);
      cabinet(x + 150, 360, 9);
      const cloud = (cx: number, cy: number, k: number) => {
        for (const [dx, dy, r] of [
          [-120, 20, 74],
          [-40, -30, 92],
          [70, -20, 86],
          [140, 26, 62],
          [20, 30, 90],
          [-70, 40, 70],
        ] as const)
          a.circle(cx + dx * k, cy + (dy + 14) * k, r * k, '#d5dfe0');
        for (const [dx, dy, r] of [
          [-120, 14, 70],
          [-40, -38, 86],
          [70, -28, 80],
          [140, 20, 56],
          [20, 20, 82],
        ] as const)
          a.circle(cx + dx * k, cy + dy * k, r * k, '#ffffff');
      };
      const cy = gy - (a.tall ? 640 : 600);
      cloud(x + 10, cy, 1.5);
      for (let i = 0; i < 20; i += 1)
        a.stroke(`M${x + a.between(-190, 200)} ${cy + a.between(125, 200)}l-7 26`, '#4a86a8', 6, {
          'stroke-linecap': 'round',
          opacity: 0.8,
        });
      a.group({ transform: `translate(${x + 230} ${gy + 100})` }, () => {
        a.person(0, 20, 290, '#22313f').rect(-46, -186, 92, 66, '#f3f5ee', {
          transform: 'rotate(-6)',
        });
        a.stroke('M0 -436V-200', '#22313f', 6).path(
          'M-100 -330Q-90 -430 0 -436Q90 -430 100 -330Q50 -354 0 -330Q-50 -354 -100 -330Z',
          '#e8a33a'
        );
      });
      a.circle(x - 240, gy - 460, 34, '#f3bf4a');
      cloud(x - 250, gy - 400, 0.42);
    },
  },

  // Preschool court; the judge is a mouse.
  'tiny-courtroom': {
    title: {
      font: 'Marker Felt',
      weight: 700,
      color: '#ffffff',
      leading: 0.1,
      lines: [{ text: 'TINY', size: 'fit', color: '#ffe14d' }, { text: 'Courtroom' }],
    },
    place: 'top',
    width: 0.76,
    maxHeight: 0.27,
    ink: '#ffffff',
    light: ['#5a2a7a', '#ff8a5c', '#ffe14d'],
    scene: (a) => {
      a.fill('#ff7a59');
      for (let i = 0; i < 14; i += 1)
        for (let j = 0; j < 10; j += 1)
          a.circle(i * 150 + (j % 2) * 75, j * 150 + 60, 18, '#ff9071');
      const gy = a.h * 0.86;
      a.rect(0, gy, a.w, a.h, '#7a3fa0');
      const x = a.fx;
      const judge = gy - (a.tall ? 360 : 330);
      a.group({ transform: `translate(${x} ${judge})` }, () => {
        for (const s of [-1, 1])
          a.circle(s * 130, -210, 94, '#8f97a8').circle(s * 130, -210, 60, '#ffb3c1');
        a.path('M-180 60Q-200 -190 0 -200Q200 -190 180 60Z', '#a9b1c2');
        for (const [cx, cy] of [
          [-132, -170],
          [-70, -214],
          [0, -230],
          [70, -214],
          [132, -170],
          [-166, -100],
          [166, -100],
          [-172, -30],
          [172, -30],
        ] as const)
          a.circle(cx, cy, 46, '#fffaf0').circle(cx, cy, 24, '#f0e6d2');
        for (const s of [-1, 1])
          a.oval(s * 62, -72, 27, 34, '#2a1a3a')
            .circle(s * 62 + 9, -84, 9, '#fff')
            .oval(s * 104, -14, 27, 16, '#ff9fb0', { opacity: 0.8 });
        a.circle(0, -30, 21, '#ff7d95')
          .stroke('M0 -8V14M-36 16Q0 46 36 16', '#2a1a3a', 7, { 'stroke-linecap': 'round' })
          .rect(-14, 18, 28, 24, '#fff', { rx: 4 });
        for (const s of [-1, 1])
          a.stroke(`M${s * 36} -14L${s * 142} -34M${s * 36} -4L${s * 146} 2`, '#6d7486', 5, {
            'stroke-linecap': 'round',
          });
      });
      a.path(
        `M${x - 330} ${gy}V${judge + 60}Q${x - 330} ${judge + 36} ${x - 300} ${judge + 36}H${x + 300}Q${x + 330} ${judge + 36} ${x + 330} ${judge + 60}V${gy}Z`,
        '#8a4a22'
      ).rect(x - 352, judge + 28, 704, 34, '#a9602f', { rx: 14 });
      a.circle(x, judge + 170, 68, '#ffe14d').add(
        `<text x="${x}" y="${judge + 196}" text-anchor="middle" font-family="Marker Felt" font-weight="700" font-size="80" fill="#8a4a22">§</text>`
      );
      a.group({ transform: `translate(${x + 230} ${judge + 14}) rotate(-32)` }, () =>
        a
          .rect(-10, -14, 170, 20, '#d18a4a', { rx: 9 })
          .rect(-66, -46, 74, 84, '#6d3516', { rx: 10 })
      );
      a.group({ transform: `translate(${x - 290} ${gy + 20})` }, () => {
        a.oval(0, -60, 76, 88, '#ffd34d')
          .circle(0, -158, 58, '#ffd34d')
          .poly(
            [
              [44, -164],
              [100, -148],
              [44, -132],
            ],
            '#ff8a1f'
          )
          .circle(16, -174, 9, '#2a1a3a')
          .stroke('M-14 20v20M16 20v20', '#ff8a1f', 9);
      });
      a.group({ transform: `translate(${x + 300} ${gy + 20})` }, () => {
        a.oval(0, -54, 88, 82, '#7ecb6f')
          .circle(-44, -140, 34, '#7ecb6f')
          .circle(44, -140, 34, '#7ecb6f')
          .circle(-44, -144, 19, '#fff')
          .circle(44, -144, 19, '#fff')
          .circle(-44, -142, 10, '#2a1a3a')
          .circle(44, -142, 10, '#2a1a3a')
          .stroke('M-50 -80Q0 -40 50 -80', '#2c6b2f', 9, { 'stroke-linecap': 'round' });
      });
    },
  },

  // Light cone in deep water.
  'fathom-nine': {
    title: {
      font: 'DIN Condensed',
      weight: 700,
      color: '#ffffff',
      leading: 0.2,
      lines: [
        { text: 'FATHOM', spacing: 40 },
        { text: '9', size: 1.8, color: '#ffb02e' },
      ],
    },
    place: 'bottom',
    width: 0.5,
    maxHeight: 0.27,
    ink: '#8fc3d0',
    light: ['#010a12', '#0d4a60', '#ffd98a'],
    scene: (a) => {
      a.sky('#1b7f96', '#0a4259', '#04192a', '#01060c');
      for (let i = 0; i < 9; i += 1) {
        const x = a.w * (i / 8) + a.between(-60, 60);
        a.poly(
          [
            [x, 0],
            [x + 60, 0],
            [x + a.between(-120, 200), a.h * 0.45],
            [x - 80, a.h * 0.45],
          ],
          a.lin([
            [0, '#c7f6ff', 0.22],
            [1, '#c7f6ff', 0],
          ])
        );
      }
      const [x, y] = [a.fx - 10, a.h * (a.tall ? 0.33 : 0.36)];
      a.poly(
        [
          [x - 250, y + 20],
          [x - 250, y + 50],
          [x - 760, y + 560],
          [x - 1000, y + 250],
        ],
        a.lin(
          [
            [0, '#fff0c0', 0],
            [1, '#fff0c0', 0.65],
          ],
          [0, 1],
          [1, 0]
        )
      );
      a.group({ transform: `translate(${x} ${y}) rotate(-5) scale(1.12)` }, () => {
        a.path(
          'M-270 20Q-260 -58 -160 -64H180Q300 -50 360 0Q300 60 180 76H-160Q-250 74 -270 20Z',
          a.lin([
            [0, '#4f7d8c'],
            [0.4, '#23424f'],
            [1, '#0a1820'],
          ])
        );
        a.path('M-90 -62L-70 -146H50L74 -62Z', '#23424f')
          .rect(-30, -206, 9, 64, '#23424f')
          .rect(14, -186, 7, 44, '#23424f')
          .rect(-32, -210, 34, 9, '#23424f');
        a.path('M320 -10L404 -76V96L320 24Z', '#1a333e').oval(414, 8, 9, 60, '#0a1820');
        for (let i = 0; i < 7; i += 1)
          a.circle(-150 + i * 60, 4, 12, i === 4 ? '#ff5a3c' : '#ffd98a').glow(
            -150 + i * 60,
            4,
            44,
            '#ffd98a',
            0.5
          );
        a.circle(-256, 26, 17, '#fffbe6').glow(-256, 26, 130, '#fff0c0', 1);
      });
      for (let i = 0; i < 60; i += 1)
        a.circle(x + a.between(200, 560), y + a.between(-280, 60), a.between(2, 10), 'none', {
          stroke: '#c7f6ff',
          'stroke-width': 2,
          opacity: a.between(0.2, 0.7),
        });
      a.group({ filter: a.blur(3) }, () => {
        const [ex, ey] = [a.fx + (a.tall ? -20 : 40), a.h * (a.tall ? 0.6 : 0.86)];
        a.path(
          `M${ex - 420} ${ey}Q${ex} ${ey - 170} ${ex + 420} ${ey}Q${ex} ${ey + 170} ${ex - 420} ${ey}Z`,
          '#0a3140',
          { opacity: 0.9 }
        )
          .circle(ex, ey, 82, '#0f5a6b')
          .oval(ex, ey, 19, 72, '#010a12')
          .circle(ex - 26, ey - 28, 12, '#c7f6ff', { opacity: 0.8 });
      });
      for (let i = 0; i < 110; i += 1)
        a.circle(a.next() * a.w, a.next() * a.h, a.between(0.8, 3), '#d9fbff', {
          opacity: a.between(0.1, 0.5),
        });
      a.shade(a.h * 0.64, a.h, '#01060c', 0.95);
    },
  },

  // Bread, but epic.
  'bread-and-thunder': {
    title: {
      font: 'Rockwell',
      weight: 700,
      color: '#fff3dc',
      leading: 0.2,
      lines: [
        { text: 'BREAD', size: 'fit' },
        { text: '& thunder', font: 'American Typewriter', size: 1 },
      ],
    },
    place: 'top',
    width: 0.76,
    maxHeight: 0.26,
    ink: '#e8cfa6',
    light: ['#1d1310', '#9a5a2c', '#ffe2a6'],
    scene: (a) => {
      a.fill(
        a.rad(
          [
            [0, '#6b4a3a'],
            [0.55, '#33211c'],
            [1, '#120b0a'],
          ],
          a.fx / a.w,
          0.62,
          0.8
        )
      );
      const [x, y] = [a.fx, a.h * (a.tall ? 0.66 : 0.6)];
      a.glow(x, y - 20, 560, '#ffb560', 0.55);
      a.rect(0, y + 200, a.w, a.h, '#1d1310').rect(0, y + 196, a.w, 9, '#5c3a26');
      a.oval(x, y + 214, 420, 34, '#000', { opacity: 0.45 });
      const crust = a.rad(
        [
          [0, '#f2b765'],
          [0.45, '#c97a2f'],
          [0.8, '#7f4016'],
          [1, '#4a220c'],
        ],
        0.42,
        0.25,
        0.85
      );
      const loaf = `M${x - 390} ${y + 90}Q${x - 410} ${y - 190} ${x} ${y - 230}Q${x + 410} ${y - 190} ${x + 390} ${y + 90}Q${x + 380} ${y + 210} ${x} ${y + 212}Q${x - 380} ${y + 210} ${x - 390} ${y + 90}Z`;
      a.path(loaf, crust);
      a.group({ 'clip-path': a.clip(`<path d="${loaf}"/>`) }, () => {
        for (let i = 0; i < 260; i += 1)
          a.circle(
            x + a.between(-390, 390),
            y + a.between(-230, 210),
            a.between(1.5, 7),
            i % 3 ? '#fff3dc' : '#4a220c',
            { opacity: a.between(0.06, 0.4) }
          );
        const bolt = `M${x + 70} ${y - 260}L${x - 130} ${y - 20}L${x - 10} ${y - 30}L${x - 110} ${y + 220}L${x + 160} ${y - 80}L${x + 34} ${y - 70}L${x + 170} ${y - 250}Z`;
        a.path(bolt, '#ffe9b8', {
          stroke: '#8a4a1c',
          'stroke-width': 16,
          'stroke-linejoin': 'round',
        }).path(bolt, '#fff3dc');
        a.path(
          loaf,
          a.lin([
            [0, '#fff', 0.18],
            [0.3, '#fff', 0],
            [1, '#1d0c04', 0.55],
          ])
        );
      });
      a.group({ filter: a.blur(16), opacity: 0.35 }, () => {
        for (const s of [-1, 0, 1])
          a.stroke(`M${x + s * 170} ${y - 250}q-60 -80 0 -160t0 -170`, '#fff', 38, {
            'stroke-linecap': 'round',
          });
      });
      for (const s of [-1, 1]) {
        a.group({ transform: `translate(${x + s * 300} ${y + 250}) rotate(${s * 66})` }, () => {
          a.stroke('M0 0V-300', '#d9a441', 7);
          for (let i = 0; i < 9; i += 1)
            for (const t of [-1, 1])
              a.oval(t * 15, -150 - i * 19, 9, 19, '#e8bd5c', {
                transform: `rotate(${t * 24} ${t * 15} ${-150 - i * 19})`,
              });
        });
      }
      for (let i = 0; i < 120; i += 1)
        a.circle(
          x + a.between(-560, 560),
          y + 210 - a.next() ** 3 * 560,
          a.between(1, 4),
          '#fff3dc',
          { opacity: a.between(0.1, 0.7) }
        );
      a.shade(a.h * 0.84, a.h, '#0d0706', 0.9);
    },
  },

  // Art deco night express.
  'the-varna-sleeper': {
    title: {
      font: 'Phosphate',
      color: '#f6d58a',
      leading: 0.26,
      lines: [
        { text: 'THE VARNA', size: 'fit' },
        { text: 'SLEEPER', size: 1 },
      ],
    },
    place: 'bottom',
    width: 0.76,
    maxHeight: 0.2,
    ink: '#e6cd96',
    light: ['#0c1a2b', '#7a3040', '#f6d58a'],
    scene: (a) => {
      a.fill('#0c1a2b');
      const [x, y] = [a.fx, a.h * (a.tall ? 0.4 : 0.5)];
      for (let i = 0; i < 30; i += 1) {
        const v = Math.PI + (i / 29) * Math.PI;
        a.poly(
          [
            [x, y + 250],
            [x + Math.cos(v - 0.026) * 1700, y + 250 + Math.sin(v - 0.026) * 1700],
            [x + Math.cos(v + 0.026) * 1700, y + 250 + Math.sin(v + 0.026) * 1700],
          ],
          i % 2 ? '#7a3040' : '#1d3854'
        );
      }
      a.circle(x, y + 60, 372, '#0c1a2b')
        .circle(x, y + 60, 372, 'none', { stroke: '#f6d58a', 'stroke-width': 9 })
        .circle(x, y + 60, 350, 'none', { stroke: '#f6d58a', 'stroke-width': 3 });
      const steel = a.lin(
        [
          [0, '#05080f'],
          [0.3, '#32475f'],
          [0.5, '#c9d3dc'],
          [0.7, '#32475f'],
          [1, '#05080f'],
        ],
        [0, 0],
        [1, 0]
      );
      a.group({ transform: `translate(${x} ${y + 40})` }, () => {
        a.poly(
          [
            [-190, 300],
            [190, 300],
            [560, 760],
            [-560, 760],
          ],
          '#05080f'
        );
        a.stroke('M-120 300L-330 760M120 300L330 760', '#c9d3dc', 9);
        for (let i = 0; i < 7; i += 1)
          a.rect(-150 - i * 42, 322 + i * i * 9, 300 + i * 84, 8 + i * 3, '#7a5a3a');
        a.path('M-210 260V-90Q-200 -290 0 -300Q200 -290 210 -90V260L150 310H-150Z', steel, {
          stroke: '#05080f',
          'stroke-width': 6,
        });
        a.path('M-150 -120Q-140 -226 -20 -236V-120ZM150 -120Q140 -226 20 -236V-120Z', '#ffd98a');
        a.path('M-210 40L0 130L210 40V80L0 172L-210 80Z', '#7a3040').path(
          'M-210 92L0 184L210 92V104L0 196L-210 104Z',
          '#f6d58a'
        );
        a.glow(0, 20, 300, '#fff4cc', 1).circle(0, 20, 48, '#fffbe6', {
          stroke: '#f6d58a',
          'stroke-width': 9,
        });
        for (const s of [-1, 1])
          a.circle(s * 148, 196, 21, '#fff4cc', { stroke: '#f6d58a', 'stroke-width': 5 }).glow(
            s * 148,
            196,
            90,
            '#fff4cc',
            0.8
          );
        a.add(
          '<text x="0" y="262" text-anchor="middle" font-family="Phosphate" font-size="46" letter-spacing="6" fill="#f6d58a">VARNA 41</text>'
        );
      });
      a.group({ filter: a.blur(24), opacity: 0.55 }, () => {
        for (let i = 0; i < 12; i += 1)
          a.circle(
            x + (i % 2 ? 1 : -1) * a.between(230, 560),
            y + a.between(280, 480),
            a.between(50, 120),
            '#dfe6ea'
          );
      });
      a.shade(a.h * 0.62, a.h, '#060c16', 0.97);
      if (a.tall)
        a.rect(34, 34, a.w - 68, a.h - 68, 'none', { stroke: '#f6d58a', 'stroke-width': 4 });
    },
  },
};
