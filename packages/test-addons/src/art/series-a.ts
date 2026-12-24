import { Artwork } from './artwork';

/** Series artwork. `light` colours the generic episode pictures in the look of the series. */
export const seriesA: Record<string, Artwork> = {
  // Coastal radio mast; the surf is the wave form.
  'salt-and-static': {
    title: {
      font: 'Avenir Next Condensed',
      weight: 700,
      color: '#f4f1e6',
      leading: 0.22,
      spacing: 40,
      lines: [
        { text: 'SALT &', size: 'fit' },
        { text: 'STATIC', size: 1 },
      ],
    },
    place: 'top',
    width: 0.66,
    maxHeight: 0.28,
    ink: '#d5dfdc',
    light: ['#0a1a22', '#3d6a74', '#ffb35c'],
    scene: (a) => {
      a.sky('#0b2029', '#27525c', '#6f989a', '#cdbf9a');
      a.fog(a.h * 0.4, 260, '#a9c1bd', 0.35);
      const hy = a.h * 0.7;
      const x = a.fx + 70;
      const top = a.h * (a.tall ? 0.36 : 0.13);
      a.glow(x, top, 260, '#ff5a3c', 0.8);
      const ground = hy - 60;
      for (const s of [-1, 1])
        for (let i = 1; i <= 3; i += 1)
          a.stroke(`M${x} ${top + 40 + i * 70}L${x + s * i * 140} ${ground + 40}`, '#0a1a22', 2.5, {
            opacity: 0.7,
          });
      a.stroke(
        `M${x - 34} ${ground}L${x - 5} ${top}M${x + 34} ${ground}L${x + 5} ${top}`,
        '#0a1a22',
        8
      );
      const steps = 17;
      for (let i = 0; i < steps; i += 1) {
        const at = (t: number, s: number) => `${x + s * (5 + 29 * t)} ${top + (ground - top) * t}`;
        a.stroke(
          `M${at(i / steps, -1)}L${at((i + 1) / steps, 1)}M${at(i / steps, 1)}L${at((i + 1) / steps, -1)}`,
          '#0a1a22',
          3.5
        );
      }
      a.circle(x, top - 6, 10, '#ff5a3c').circle(x, top - 6, 5, '#fff');
      for (let i = 1; i <= 4; i += 1)
        a.stroke(
          `M${x - i * 44} ${top - 50 - i * 16}A${i * 62} ${i * 62} 0 0 0 ${x - i * 44} ${top + 40 + i * 16}M${x + i * 44} ${top - 50 - i * 16}A${i * 62} ${i * 62} 0 0 1 ${x + i * 44} ${top + 40 + i * 16}`,
          '#f4f1e6',
          3.5,
          { opacity: 0.55 - i * 0.1 }
        );
      a.path(
        `M${x - 420} ${a.h}L${x - 330} ${hy + 40}L${x - 210} ${hy - 26}L${x - 110} ${hy - 66}H${x + 180}L${x + 270} ${hy - 10}L${x + 330} ${hy + 60}L${x + 470} ${a.h}Z`,
        '#0a1a22'
      );
      a.group({ transform: `translate(${x + 92} ${hy - 62})` }, () => {
        a.rect(-52, -66, 120, 72, '#122a34')
          .poly(
            [
              [-64, -62],
              [8, -108],
              [80, -62],
            ],
            '#0a1a22'
          )
          .rect(-34, -48, 32, 28, '#ffb35c')
          .rect(14, -48, 32, 28, '#ffb35c');
        a.glow(-18, -34, 90, '#ffb35c', 0.7)
          .glow(30, -34, 90, '#ffb35c', 0.7)
          .rect(50, -124, 14, 40, '#0a1a22');
      });
      a.person(x - 190, hy - 24, 96, '#0a1a22', { long: true });
      for (let row = 0; row < 7; row += 1) {
        const y = hy + 56 + row * (a.h * 0.036);
        let d = `M0 ${y}`;
        for (let i = 0; i <= 240; i += 1) {
          const px = (i / 240) * a.w;
          const near = Math.exp(-(((px - x) / 420) ** 2));
          d += `L${px.toFixed(1)} ${(y - Math.abs(Math.sin(i * 0.9 + row) * Math.sin(i * 0.23 + row * 2)) * (12 + 74 * near) * (1 - row * 0.07)).toFixed(1)}`;
        }
        a.path(
          `${d}V${a.h}H0Z`,
          ['#2f5c66', '#275059', '#1f434c', '#18363f', '#122a33', '#0c1f27', '#08161c'][row],
          { stroke: '#dfeae4', 'stroke-width': 2.4, 'stroke-opacity': 0.85 - row * 0.08 }
        );
      }
      a.shade(a.h * 0.86, a.h, '#050e12', 0.85);
    },
  },

  // A moth whose wings are the windows of a house.
  'moth-season': {
    title: {
      font: 'Cochin',
      weight: 700,
      color: '#f3e3c3',
      leading: 0.3,
      lines: [
        { text: 'MOTH', size: 'fit', spacing: 90 },
        { text: 'SEASON', spacing: 60 },
      ],
    },
    place: 'bottom',
    width: 0.6,
    maxHeight: 0.2,
    ink: '#d9c39a',
    light: ['#1c120f', '#7a4a34', '#f3c777'],
    scene: (a) => {
      a.fill(
        a.rad(
          [
            [0, '#8f5a3a'],
            [0.4, '#4a2a20'],
            [1, '#140b0a'],
          ],
          a.fx / a.w,
          0.4,
          0.75
        )
      );
      const [x, y] = [a.fx, a.h * (a.tall ? 0.4 : 0.52)];
      a.glow(x, y - 60, 480, '#ffd98a', 0.55);
      a.group({ transform: `translate(${x} ${y}) scale(${a.tall ? 1.18 : 1.05})` }, () => {
        const upper =
          'M14 -70C80 -190 230 -290 380 -270C392 -160 350 -40 250 20C160 60 60 40 14 10Z';
        const lower = 'M14 10C90 40 200 60 236 130C240 230 170 300 110 300C60 260 20 150 10 60Z';
        for (const s of [1, -1]) {
          a.group({ transform: `scale(${s} 1)` }, () => {
            a.path(lower, '#a9764b', { stroke: '#2a1712', 'stroke-width': 5 }).path(
              upper,
              '#d8b07c',
              { stroke: '#2a1712', 'stroke-width': 5 }
            );
            a.group({ 'clip-path': a.clip(`<path d="${upper}"/>`) }, () => {
              for (let i = 0; i < 6; i += 1)
                a.stroke(
                  `M${20 + i * 70} ${60 - i * 22}Q${90 + i * 62} ${-90 - i * 14} ${70 + i * 66} -300`,
                  '#8a5a3a',
                  9 - i,
                  { opacity: 0.6 }
                );
              for (let c = 0; c < 5; c += 1)
                for (let r = 0; r < 4; r += 1) {
                  const [wx, wy] = [62 + c * 62, -236 + r * 62 + c * 4];
                  a.rect(wx, wy, 34, 44, (c * 3 + r) % 4 === 0 ? '#2a1712' : '#ffe2a0', {
                    rx: 17,
                    stroke: '#5c3626',
                    'stroke-width': 5,
                  }).stroke(`M${wx + 17} ${wy}v44M${wx} ${wy + 24}h34`, '#5c3626', 3);
                }
              a.path('M330 -300Q300 -140 200 40H420V-300Z', '#2a1712', { opacity: 0.22 });
            });
            a.circle(150, 170, 44, '#2a1712')
              .circle(150, 170, 31, '#ffcf73')
              .circle(150, 170, 13, '#2a1712');
            a.stroke('M8 -112C30 -190 80 -230 120 -238', '#2a1712', 6, {
              'stroke-linecap': 'round',
            });
            for (let i = 0; i < 8; i += 1)
              a.stroke(`M${20 + i * 12} ${-150 - i * 11}l16 10`, '#2a1712', 3);
          });
        }
        a.oval(0, 40, 24, 120, '#2a1712')
          .oval(0, -82, 25, 34, '#5c3626')
          .circle(-9, -104, 6, '#ffcf73')
          .circle(9, -104, 6, '#ffcf73');
        for (let i = 0; i < 6; i += 1)
          a.stroke(`M-18 ${-20 + i * 26}q18 10 36 0`, '#d8b07c', 4, { opacity: 0.7 });
      });
      for (let i = 0; i < 90; i += 1)
        a.circle(x + a.between(-560, 560), y + a.between(-520, 520), a.between(1, 4.5), '#ffe2a0', {
          opacity: a.between(0.15, 0.8),
        });
      a.shade(a.h * 0.66, a.h, '#120908', 0.95);
      a.vignette(0.4);
    },
  },

  // The soap: a ferry, every day, for twenty-two years.
  'the-long-ferry': {
    title: {
      font: 'Snell Roundhand',
      weight: 700,
      color: '#ffffff',
      leading: 0.05,
      lines: [
        { text: 'The Long', size: 0.8 },
        { text: 'Ferry', size: 1.35 },
      ],
    },
    place: 'top',
    width: 0.66,
    maxHeight: 0.27,
    ink: '#fff3e3',
    light: ['#1f3350', '#c06f7a', '#ffe0a8'],
    scene: (a) => {
      a.sky('#4f6fa8', '#c48bab', '#ffb98f', '#ffe3b3');
      const hy = a.h * 0.6;
      a.glow(a.fx - 180, hy - 60, 420, '#fff2c9', 0.95).circle(a.fx - 180, hy - 60, 70, '#fffbe6');
      a.ridge(hy, 130, 0.5, '#a47c9b', { opacity: 0.75 }).ridge(hy + 4, 70, 0.55, '#74618c');
      a.rect(
        0,
        hy,
        a.w,
        a.h,
        a.lin([
          [0, '#ffd0a0'],
          [0.2, '#c78fa3'],
          [1, '#2c4470'],
        ])
      );
      a.glitter(a.fx - 180, hy + 6, a.h * 0.92, 330, '#fff6d6', 130);
      a.group({ transform: `translate(${a.fx + 10} ${hy + 130}) scale(1.28)` }, () => {
        a.path('M-300 -50H300L262 40H-256Z', '#1f3350').rect(-292, -34, 588, 11, '#e4574c');
        a.rect(-230, -108, 440, 60, '#fdf6ea')
          .rect(-180, -154, 330, 48, '#fdf6ea')
          .rect(-60, -196, 130, 44, '#fdf6ea')
          .rect(-68, -204, 146, 10, '#1f3350');
        for (let i = 0; i < 16; i += 1) a.rect(-214 + i * 26, -92, 15, 18, '#f5b04f', { rx: 3 });
        for (let i = 0; i < 12; i += 1) a.rect(-166 + i * 26, -140, 15, 16, '#4a6b8f', { rx: 3 });
        for (let i = 0; i < 5; i += 1) a.rect(-50 + i * 23, -184, 16, 18, '#4a6b8f', { rx: 2 });
        a.path('M88 -154L96 -240H140L146 -154Z', '#e4574c').rect(94, -240, 47, 16, '#1f3350');
        a.group({ opacity: 0.5, filter: a.blur(8) }, () => {
          for (let i = 0; i < 7; i += 1) a.circle(122 + i * 32, -262 - i * 15, 18 + i * 7, '#fff');
        });
        for (let i = 0; i < 7; i += 1) a.person(-280 + i * 18 + (i % 3) * 6, -50, 34, '#1f3350');
        for (let i = 0; i < 6; i += 1)
          a.stroke(`M${-340 + i * 130} ${52 + (i % 2) * 10}q40 -10 90 0`, '#fff', 5, {
            opacity: 0.8,
            'stroke-linecap': 'round',
          });
      });
      a.birds(a.fx + 200, hy - 270, 9, 420, '#43507e');
      a.shade(a.h * 0.8, a.h, '#1b2a4a', 0.85);
    },
  },

  // Forest floor; something large sleeps under it.
  understory: {
    title: {
      font: 'Avenir Next',
      weight: 600,
      color: '#eafbe6',
      lines: [{ text: 'UNDERSTORY', spacing: 170 }],
    },
    place: 'top',
    width: 0.84,
    ink: '#d3efce',
    light: ['#06140f', '#2f6b48', '#d8ff9e'],
    scene: (a) => {
      a.sky('#0e2c22', '#2b6a4b', '#a9cf83', '#1b4a35');
      const gy = a.h * 0.58;
      a.glow(a.fx, gy - 220, 560, '#f3ffc4', 0.75);
      for (let i = 0; i < 7; i += 1) {
        const x = a.fx + a.between(-420, 420);
        a.poly(
          [
            [x, 0],
            [x + 70, 0],
            [x - 150, gy + 40],
            [x - 330, gy + 40],
          ],
          '#f3ffc4',
          { opacity: 0.12 }
        );
      }
      for (let layer = 0; layer < 3; layer += 1) {
        for (let i = 0; i < 7 - layer; i += 1) {
          const x = (i + 0.5 + a.between(-0.3, 0.3)) * (a.w / (7 - layer));
          if (Math.abs(x - a.fx) < 60 + layer * 90) continue;
          const w = 22 + layer * 34;
          a.path(
            `M${x - w} 0L${x - w * 0.8} ${gy - 60}Q${x - w} ${gy} ${x - w * 2} ${gy + 40}H${x + w * 2}Q${x + w} ${gy} ${x + w * 0.8} ${gy - 60}L${x + w} 0Z`,
            ['#3f7d57', '#1f5139', '#0c2a1e'][layer]
          );
        }
        a.fog(gy - 30 + layer * 14, 110, '#d8f0b8', 0.2);
      }
      a.swell(gy + 20, 10, 2, '#0a2018');
      a.person(a.fx, gy + 24, 170, '#06140f', { long: true })
        .glow(a.fx + 34, gy - 46, 140, '#ffd27a', 1)
        .circle(a.fx + 34, gy - 46, 9, '#fff3d0');
      const [bx, by] = [a.fx, a.h * 0.84];
      a.glow(bx, by, 480, '#58ff9a', 0.28);
      a.oval(bx, by, 330, 118, '#0f3a2a').stroke(
        `M${bx - 330} ${by}Q${bx} ${by + 66} ${bx + 330} ${by}`,
        '#8dffb8',
        5,
        { 'stroke-linecap': 'round' }
      );
      for (let i = -6; i <= 6; i += 1)
        a.stroke(`M${bx + i * 48} ${by + 32 - Math.abs(i) * 4}l${i * 7} 32`, '#8dffb8', 4, {
          'stroke-linecap': 'round',
          opacity: 0.8,
        });
      for (let i = 0; i < 16; i += 1) {
        const x = a.next() * a.w;
        let d = `M${x} ${gy + 30}`;
        for (let j = 0; j < 6; j += 1)
          d += `q${a.between(-46, 46)} ${a.between(22, 40)} ${a.between(-34, 34)} ${a.between(40, 74)}`;
        a.stroke(d, i % 3 ? '#1b5a3e' : '#4fd68a', a.between(2, 6), {
          opacity: 0.7,
          'stroke-linecap': 'round',
        });
      }
      a.vignette(0.55);
    },
  },

  // A diner on wheels, warm in a blue night.
  'night-bus-diner': {
    title: {
      font: 'SignPainter',
      color: '#fff2d6',
      glow: '#ff7a3c',
      tilt: -5,
      leading: 0.04,
      lines: [
        { text: 'Night Bus', size: 1 },
        { text: 'Diner', size: 1.3 },
      ],
    },
    place: 'top',
    width: 0.74,
    maxHeight: 0.3,
    ink: '#a9c4ff',
    light: ['#0b1030', '#35408c', '#ffb45c'],
    scene: (a) => {
      a.sky('#0a0f2e', '#1c2560', '#38418f');
      a.stars(140, a.h * 0.5);
      const gy = a.h * 0.8;
      a.skyline(gy, a.h * 0.34, '#141b4a', { colors: ['#ffd98a', '#8fb0ff'], density: 0.1 });
      a.rect(0, gy, a.w, a.h, '#0a0d24');
      a.glow(a.fx, gy - 170, 640, '#ff9b4a', 0.55);
      a.group({ transform: `translate(${a.fx} ${gy}) scale(${a.tall ? 1.3 : 1.45})` }, () => {
        a.rect(
          -330,
          -262,
          660,
          240,
          a.lin([
            [0, '#e8453c'],
            [1, '#9c1f2c'],
          ]),
          { rx: 34 }
        )
          .rect(-330, -124, 660, 24, '#fff2d6')
          .rect(-330, -96, 660, 5, '#fff2d6');
        a.rect(-300, -232, 520, 96, '#ffd27a', { rx: 10 }).rect(236, -232, 76, 180, '#ffe7ae', {
          rx: 8,
        });
        for (let i = 1; i < 5; i += 1) a.rect(-300 + i * 104 - 4, -232, 8, 96, '#9c1f2c');
        a.person(-240, -112, 116, '#3a1420', { hat: true })
          .person(-140, -112, 112, '#3a1420', { bun: true })
          .person(70, -112, 118, '#3a1420')
          .person(168, -112, 108, '#3a1420', { hat: true });
        a.rect(-300, -150, 520, 14, '#7a1a26')
          .rect(-300, -136, 520, 12, '#c22d33')
          .rect(-330, -126, 660, 26, '#fff2d6');
        for (const x of [-190, -60, 20, 120]) a.rect(x, -166, 16, 17, '#fff', { rx: 3 });
        a.group({ filter: a.blur(3), opacity: 0.8 }, () => {
          for (const x of [-182, -52, 128])
            a.stroke(`M${x} -172q-10 -16 0 -30t0 -26`, '#fff', 5, { 'stroke-linecap': 'round' });
        });
        for (const x of [-210, 200]) a.circle(x, -20, 50, '#0a0d24').circle(x, -20, 24, '#c9d1ea');
        a.circle(320, -66, 15, '#fff7d6').glow(326, -66, 130, '#fff2b0', 0.9);
        a.rect(-150, -318, 270, 52, '#0a0d24', { rx: 10, stroke: '#ff7a3c', 'stroke-width': 5 });
        a.add(
          '<text x="-15" y="-281" text-anchor="middle" font-family="Phosphate" font-size="34" letter-spacing="5" fill="#ffe08a">OPEN LATE</text>'
        );
      });
      a.group({ opacity: 0.4 }, () => {
        for (let i = 0; i < 40; i += 1)
          a.rect(
            a.fx + a.between(-480, 480),
            gy + a.between(16, a.h - gy),
            a.between(30, 200),
            4,
            i % 3 ? '#ff9b4a' : '#fff2d6',
            { rx: 2, opacity: a.between(0.2, 0.8) }
          );
      });
      a.shade(a.h * 0.86, a.h, '#05071a', 0.9);
    },
  },

  // Crime among cabbages, as a seed packet.
  'allotment-nine': {
    title: {
      font: 'Rockwell',
      weight: 700,
      color: '#2d3b1f',
      leading: 0.22,
      lines: [
        { text: 'ALLOTMENT', size: 'fit' },
        { text: 'NINE', size: 1.5, color: '#c13d2b' },
      ],
    },
    place: 'top',
    width: 0.7,
    maxHeight: 0.24,
    tagline: false,
    billing: false,
    ink: '#2d3b1f',
    light: ['#22301a', '#7d9a52', '#ffe6a3'],
    scene: (a) => {
      a.fill('#f1e6c8');
      const gy = a.h * 0.8;
      if (a.tall)
        a.rect(40, 40, a.w - 80, a.h - 80, 'none', {
          stroke: '#5f7d3a',
          'stroke-width': 16,
          rx: 20,
        }).rect(64, 64, a.w - 128, a.h - 128, 'none', {
          stroke: '#5f7d3a',
          'stroke-width': 4,
          rx: 10,
        });
      a.group(
        {
          'clip-path': a.clip(
            a.tall
              ? `<rect x="66" y="66" width="${a.w - 132}" height="${a.h - 132}" rx="9"/>`
              : `<rect width="${a.w}" height="${a.h}"/>`
          ),
        },
        () => {
          a.circle(a.fx, gy - 330, 330, '#f6cf6a', { opacity: 0.85 });
          for (let i = 0; i < 20; i += 1)
            a.rect(i * 100 - 10, gy - 150, 52, 160, '#fbf6e6', {
              stroke: '#c9b98d',
              'stroke-width': 4,
            }).poly(
              [
                [i * 100 - 10, gy - 150],
                [i * 100 + 16, gy - 184],
                [i * 100 + 42, gy - 150],
              ],
              '#fbf6e6',
              { stroke: '#c9b98d', 'stroke-width': 4 }
            );
          a.rect(0, gy - 104, a.w, 18, '#fbf6e6', { stroke: '#c9b98d', 'stroke-width': 4 });
          a.rect(0, gy, a.w, a.h, '#5b3b24').swell(gy + 8, 9, 5, '#6d4a2f');
          a.group({ transform: `translate(${a.fx} ${gy + 26}) scale(1.35)` }, () => {
            a.path('M-92 0Q-104 -132 -56 -168H56Q104 -132 92 0Z', '#3f6fa3')
              .rect(-92, -76, 184, 22, '#33261b')
              .rect(-18, -80, 36, 30, '#e0b13c', { rx: 4 });
            a.path('M-74 -214Q-96 -80 0 -56Q96 -80 74 -214Z', '#fbf7ee')
              .circle(0, -214, 62, '#eebd96')
              .path(
                'M-62 -220Q-30 -196 0 -200Q30 -196 62 -220Q60 -170 0 -166Q-60 -170 -62 -220Z',
                '#fbf7ee'
              )
              .circle(0, -210, 17, '#de8f6d');
            a.path('M-76 -236Q-30 -270 8 -420Q30 -300 78 -236Q0 -262 -76 -236Z', '#c13d2b');
            a.rect(-58, -240, 46, 26, '#1b1b1b', { rx: 8 })
              .rect(12, -240, 46, 26, '#1b1b1b', { rx: 8 })
              .rect(-14, -234, 28, 6, '#1b1b1b');
            a.rect(118, -300, 13, 300, '#8a5a34')
              .path('M96 -40H153V6Q124 58 96 6Z', '#a9b0b3')
              .stroke('M94 -300H155', '#8a5a34', 15, { 'stroke-linecap': 'round' });
            a.stroke('M78 -130Q120 -140 124 -176', '#3f6fa3', 32, {
              'stroke-linecap': 'round',
            }).circle(125, -184, 17, '#eebd96');
          });
          const cabbage = (x: number, y: number, k: number) => {
            for (const [dx, dy, r, c] of [
              [-46, 0, 44, '#5f8f3f'],
              [46, 0, 44, '#5f8f3f'],
              [0, -26, 56, '#7fb055'],
              [-22, -10, 38, '#9cc76c'],
              [20, -8, 36, '#b7da88'],
              [0, -14, 22, '#d5ecab'],
            ] as const)
              a.circle(x + dx * k, y + dy * k, r * k, c, { stroke: '#3f6a28', 'stroke-width': 3 });
          };
          for (const [dx, k] of [
            [-330, 1],
            [-210, 0.85],
            [290, 0.95],
            [410, 1.05],
            [-450, 0.9],
          ] as const)
            cabbage(a.fx + dx, gy + 40, k);
          for (let i = 0; i < 5; i += 1)
            a.group({ transform: `translate(${a.fx - 420 + i * 200} ${gy + 150})` }, () =>
              a
                .path('M-24 0Q0 130 6 150Q20 120 28 0Z', '#e9782c')
                .stroke('M0 0q-20 -40 -34 -54M2 0v-62M6 0q18 -40 32 -50', '#5f8f3f', 8, {
                  'stroke-linecap': 'round',
                })
            );
        }
      );
    },
  },
};
