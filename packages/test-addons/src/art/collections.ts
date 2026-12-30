import { Artwork } from './artwork';

/** One invented identity per collection; none borrows a film's poster, background or logo. */
export const collectionArt: Record<string, Artwork> = {
  tabs: {
    title: {
      font: 'Copperplate',
      weight: 700,
      color: '#fff1c7',
      leading: 0.18,
      lines: [
        { text: 'MAPS AND', size: 0.62, spacing: 180 },
        { text: 'MONSOONS', size: 'fit' },
      ],
    },
    place: 'top',
    ink: '#b8e3dd',
    scene: (a) => {
      a.sky('#102f3a', '#1d5960', '#d08a56', '#f2c078');
      a.rain(150, '#d7f4ef', 90, 0.35, 0.24);
      const x = a.fx;
      const y = a.h * 0.58;
      const s = Math.min(a.w, a.h) * 0.42;
      a.glow(x, y, s * 1.3, '#f7d78a', 0.35);
      a.group(
        { transform: `translate(${x} ${y}) rotate(-8)`, filter: a.shadow(12, 20, 18, 0.45) },
        () => {
          a.poly(
            [
              [-s, -s * 0.62],
              [-s * 0.33, -s * 0.78],
              [-s * 0.33, s * 0.62],
              [-s, s * 0.78],
            ],
            '#f5e7c6'
          );
          a.poly(
            [
              [-s * 0.33, -s * 0.78],
              [s * 0.33, -s * 0.6],
              [s * 0.33, s * 0.8],
              [-s * 0.33, s * 0.62],
            ],
            '#fff5dc'
          );
          a.poly(
            [
              [s * 0.33, -s * 0.6],
              [s, -s * 0.78],
              [s, s * 0.62],
              [s * 0.33, s * 0.8],
            ],
            '#e8d5ae'
          );
          for (let i = -2; i <= 2; i += 1)
            a.stroke(
              `M${-s * 0.85} ${i * s * 0.22}Q0 ${i * s * 0.22 - s * 0.35} ${s * 0.85} ${i * s * 0.18}`,
              '#387b78',
              5,
              { opacity: 0.75 }
            );
          a.stroke(
            `M${-s * 0.33} ${-s * 0.78}V${s * 0.62}M${s * 0.33} ${-s * 0.6}V${s * 0.8}`,
            '#9b7650',
            4
          );
          a.circle(s * 0.42, -s * 0.12, s * 0.09, '#d85c41').circle(
            s * 0.42,
            -s * 0.12,
            s * 0.16,
            'none',
            {
              stroke: '#d85c41',
              'stroke-width': 4,
            }
          );
        }
      );
      a.shade(a.h * 0.82, a.h, '#102f3a', 0.65);
    },
  },

  rows: {
    title: {
      font: 'DIN Condensed',
      weight: 700,
      color: '#ffcf70',
      spacing: 80,
      lines: [
        { text: 'NIGHT', size: 0.72 },
        { text: 'JOURNEYS', size: 'fit' },
      ],
    },
    place: 'top',
    ink: '#8ed8e8',
    scene: (a) => {
      a.fill('#070b1d').stars(120, a.h * 0.65, '#b9d8ff', 2);
      const horizon = a.h * 0.57;
      a.skyline(horizon, a.h * 0.3, '#111a35', {
        colors: ['#ffcf70', '#68d5e8', '#ef6a88'],
        density: 0.22,
      });
      a.glow(a.fx, horizon, Math.min(a.w, a.h) * 0.5, '#5d78c9', 0.28);
      a.poly(
        [
          [a.fx - a.w * 0.04, horizon],
          [a.fx + a.w * 0.04, horizon],
          [a.w, a.h],
          [0, a.h],
        ],
        '#10152a'
      );
      for (let i = 0; i < 7; i += 1) {
        const y = horizon + (i / 7) ** 1.7 * (a.h - horizon);
        a.stroke(`M0 ${y}L${a.w} ${y + a.h * 0.08}`, i % 2 ? '#ef6a88' : '#68d5e8', 3 + i * 1.4, {
          opacity: 0.25 + i * 0.08,
        });
      }
      a.stroke(`M${a.fx} ${horizon}V${a.h}`, '#ffcf70', 7, {
        'stroke-dasharray': '28 30',
        opacity: 0.8,
      });
      a.vignette(0.55);
    },
  },

  'nested-inner': {
    title: {
      font: 'Cochin',
      weight: 700,
      color: '#f4ffdf',
      leading: 0.12,
      lines: [
        { text: 'The Inner', size: 0.72, style: 'italic' },
        { text: 'GARDEN', size: 'fit' },
      ],
    },
    place: 'bottom',
    ink: '#d7efb2',
    scene: (a) => {
      a.sky('#173c35', '#2f6651', '#8cab72', '#d7cf8b');
      const x = a.fx;
      const base = a.h * 0.72;
      const s = Math.min(a.w, a.h);
      a.glow(x, base - s * 0.35, s * 0.55, '#f5efb0', 0.5);
      a.path(
        `M${x - s * 0.42} ${base}V${base - s * 0.34}Q${x} ${base - s * 0.72} ${x + s * 0.42} ${base - s * 0.34}V${base}Z`,
        '#d8f0d0',
        { opacity: 0.28, stroke: '#efffdc', 'stroke-width': 7 }
      );
      for (let i = -3; i <= 3; i += 1)
        a.stroke(
          `M${x + i * s * 0.12} ${base}V${base - s * (0.34 + (3 - Math.abs(i)) * 0.055)}`,
          '#efffdc',
          4,
          {
            opacity: 0.65,
          }
        );
      for (let i = 0; i < 9; i += 1) {
        const angle = (i / 9) * Math.PI * 2;
        const lx = x + Math.cos(angle) * s * 0.34;
        const ly = base - s * 0.12 + Math.sin(angle) * s * 0.12;
        a.group({ transform: `translate(${lx} ${ly}) rotate(${i * 40})` }, () => {
          a.oval(0, 0, s * 0.07, s * 0.15, i % 2 ? '#b7d96c' : '#6faa64');
          a.stroke(`M0 ${s * 0.12}V${s * 0.25}`, '#294d38', 5);
        });
      }
      a.rect(x - s * 0.48, base, s * 0.96, s * 0.05, '#102d27');
      a.shade(a.h * 0.78, a.h, '#102d27', 0.9);
    },
  },

  'nested-outer': {
    title: {
      font: 'Avenir Next',
      weight: 800,
      color: '#ffe8b0',
      align: 'left',
      leading: 0.16,
      lines: [
        { text: 'WITHIN', size: 0.65, spacing: 240 },
        { text: 'THE GARDEN', size: 'fit' },
      ],
    },
    place: 'top',
    width: 0.72,
    ink: '#ffe8b0',
    scene: (a) => {
      a.fill('#201c35');
      const x = a.fx;
      const y = a.h * 0.58;
      const s = Math.min(a.w, a.h);
      const colors = ['#6d597a', '#b56576', '#e56b6f', '#eaac8b', '#f6bd60'];
      for (let i = 0; i < colors.length; i += 1) {
        const size = s * (0.78 - i * 0.12);
        a.group({ transform: `translate(${x} ${y}) rotate(${i * 7 - 12})` }, () => {
          a.rect(-size / 2, -size / 2, size, size, 'none', {
            stroke: colors[i],
            'stroke-width': 12 - i,
            rx: 12,
          });
        });
      }
      a.circle(x, y, s * 0.1, '#fff3c4');
      for (let i = 0; i < 8; i += 1) {
        const angle = (i / 8) * Math.PI * 2;
        a.oval(
          x + Math.cos(angle) * s * 0.18,
          y + Math.sin(angle) * s * 0.18,
          s * 0.035,
          s * 0.08,
          '#8ac6a3',
          {
            transform: `rotate(${i * 45 + 90} ${x + Math.cos(angle) * s * 0.18} ${y + Math.sin(angle) * s * 0.18})`,
          }
        );
      }
      a.vignette(0.5);
    },
  },

  'empty-items': {
    title: {
      font: 'Futura',
      weight: 400,
      color: '#e8f1ff',
      spacing: 420,
      leading: 0.5,
      lines: [
        { text: 'THE EMPTY', size: 'fit' },
        { text: 'ORBIT', size: 0.8 },
      ],
    },
    place: 'top',
    width: 0.7,
    ink: '#a9bcd8',
    scene: (a) => {
      a.fill('#050813').stars(180, a.h, '#d9e6ff', 2.2);
      const x = a.fx;
      const y = a.h * 0.59;
      const s = Math.min(a.w, a.h);
      a.circle(x, y, s * 0.19, '#02040b', { stroke: '#26375c', 'stroke-width': 5 });
      a.group({ transform: `translate(${x} ${y}) rotate(-18) scale(1 0.42)` }, () => {
        a.circle(0, 0, s * 0.38, 'none', { stroke: '#91b7e8', 'stroke-width': 10, opacity: 0.8 });
        a.circle(0, 0, s * 0.45, 'none', { stroke: '#51709d', 'stroke-width': 3, opacity: 0.55 });
      });
      a.glow(x + s * 0.31, y - s * 0.12, s * 0.09, '#fff2c7', 0.9).circle(
        x + s * 0.31,
        y - s * 0.12,
        s * 0.018,
        '#fff'
      );
      a.vignette(0.55);
    },
  },

  'empty-block': {
    title: {
      font: 'Bodoni 72',
      weight: 700,
      color: '#30343b',
      align: 'left',
      leading: 0.14,
      lines: [
        { text: 'The Blank', size: 0.72, style: 'italic' },
        { text: 'MOUNTAIN', size: 'fit' },
      ],
    },
    place: 'bottom',
    ink: '#30343b',
    billing: false,
    scene: (a) => {
      a.fill('#f2f0e9');
      const x = a.fx;
      const base = a.h * 0.72;
      const s = Math.min(a.w, a.h);
      a.poly(
        [
          [x - s * 0.46, base],
          [x - s * 0.08, base - s * 0.5],
          [x + s * 0.06, base - s * 0.28],
          [x + s * 0.2, base - s * 0.42],
          [x + s * 0.48, base],
        ],
        '#e2e2dc'
      );
      a.stroke(
        `M${x - s * 0.46} ${base}L${x - s * 0.08} ${base - s * 0.5}L${x + s * 0.06} ${base - s * 0.28}L${x + s * 0.2} ${base - s * 0.42}L${x + s * 0.48} ${base}`,
        '#7c858b',
        5
      );
      a.stroke(
        `M${x - s * 0.08} ${base - s * 0.5}L${x - s * 0.02} ${base}M${x + s * 0.2} ${base - s * 0.42}L${x + s * 0.27} ${base}`,
        '#b5b8b5',
        3
      );
      a.circle(x + s * 0.31, base - s * 0.55, s * 0.07, '#f7f5ef', {
        stroke: '#c8c5bc',
        'stroke-width': 3,
      });
      a.rect(0, base, a.w, a.h - base, '#d8d8d1');
    },
  },

  'malformed-layout': {
    title: {
      font: 'Marker Felt',
      weight: 700,
      color: '#fff4d6',
      tilt: 4,
      leading: 0.1,
      lines: [
        { text: 'The Unruly', size: 0.72 },
        { text: 'GRID', size: 'fit' },
      ],
    },
    place: 'top',
    ink: '#ffcf56',
    scene: (a) => {
      a.fill('#43285e');
      const s = Math.min(a.w, a.h);
      const x = a.fx;
      const y = a.h * 0.58;
      const colors = ['#ffcf56', '#ef6a88', '#62c6b5', '#8ecae6'];
      for (let row = 0; row < 4; row += 1)
        for (let column = 0; column < 4; column += 1) {
          const px = x + (column - 1.5) * s * 0.2 + (row % 2) * s * 0.05;
          const py = y + (row - 1.5) * s * 0.18;
          a.group(
            { transform: `translate(${px} ${py}) rotate(${((row * 7 + column * 11) % 24) - 12})` },
            () => {
              a.rect(
                -s * 0.075,
                -s * 0.06,
                s * 0.15,
                s * 0.12,
                colors[(row + column) % colors.length],
                {
                  rx: 8,
                  opacity: 0.85,
                  filter: a.shadow(5, 8, 7, 0.35),
                }
              );
            }
          );
        }
      a.stroke(
        `M${x - s * 0.48} ${y + s * 0.42}Q${x} ${y - s * 0.55} ${x + s * 0.48} ${y + s * 0.35}`,
        '#fff4d6',
        7,
        {
          'stroke-dasharray': '20 16',
        }
      );
      a.vignette(0.45);
    },
  },

  'malformed-types': {
    title: {
      font: 'PT Mono',
      weight: 700,
      color: '#d8ffef',
      align: 'left',
      leading: 0.2,
      lines: [
        { text: 'THE CROOKED', size: 0.58 },
        { text: 'INDEX', size: 'fit' },
      ],
    },
    place: 'bottom',
    ink: '#d8ffef',
    scene: (a) => {
      a.fill('#102f2d');
      const x = a.fx;
      const y = a.h * 0.52;
      const s = Math.min(a.w, a.h);
      for (let i = 0; i < 6; i += 1) {
        const px = x + (i % 2 ? 1 : -1) * s * (0.12 + i * 0.035);
        const py = y + (i - 2.5) * s * 0.12;
        if (i % 3 === 0)
          a.rect(px - s * 0.1, py - s * 0.05, s * 0.2, s * 0.1, '#ef6a88', {
            rx: 4,
            transform: `rotate(${i * 9} ${px} ${py})`,
          });
        else if (i % 3 === 1) a.circle(px, py, s * 0.065, '#ffcf56', { opacity: 0.9 });
        else
          a.poly(
            [
              [px, py - s * 0.08],
              [px + s * 0.09, py + s * 0.07],
              [px - s * 0.09, py + s * 0.07],
            ],
            '#62c6b5'
          );
        a.stroke(`M${x - s * 0.42} ${py}H${px - s * 0.12}`, '#d8ffef', 3, { opacity: 0.35 });
      }
      a.stroke(`M${x - s * 0.42} ${y - s * 0.42}V${y + s * 0.42}`, '#d8ffef', 5);
      a.vignette(0.5);
    },
  },

  'poster-mix': {
    title: {
      font: 'Avenir Next',
      weight: 800,
      color: '#fff4d6',
      align: 'left',
      leading: 0.12,
      lines: [
        { text: 'MIXED', size: 0.72, spacing: 180 },
        { text: 'FORMATS', size: 'fit' },
      ],
    },
    place: 'top',
    ink: '#fff4d6',
    scene: (a) => {
      a.fill('#17243a');
      const x = a.fx;
      const y = a.h * 0.58;
      const s = Math.min(a.w, a.h);
      a.group(
        { transform: `translate(${x} ${y}) rotate(-5)`, filter: a.shadow(10, 16, 14, 0.45) },
        () => {
          a.rect(-s * 0.42, -s * 0.32, s * 0.25, s * 0.42, '#ef6a88', { rx: 8 });
          a.rect(-s * 0.08, -s * 0.2, s * 0.3, s * 0.3, '#ffcf56', { rx: 8 });
          a.rect(-s * 0.3, s * 0.2, s * 0.62, s * 0.35, '#62c6b5', { rx: 8 });
          a.circle(-s * 0.295, -s * 0.11, s * 0.055, '#fff4d6');
          a.rect(s * 0.02, -s * 0.1, s * 0.1, s * 0.1, '#fff4d6', { rx: 4 });
          a.poly(
            [
              [-s * 0.22, s * 0.46],
              [-s * 0.02, s * 0.28],
              [s * 0.1, s * 0.46],
            ],
            '#fff4d6'
          );
        }
      );
      a.vignette(0.45);
    },
  },

  'landscape-reel': {
    title: {
      font: 'DIN Condensed',
      weight: 700,
      color: '#fff0c2',
      spacing: 100,
      leading: 0.12,
      lines: [
        { text: 'THE LANDSCAPE', size: 0.58 },
        { text: 'REEL', size: 'fit' },
      ],
    },
    place: 'top',
    ink: '#fff0c2',
    scene: (a) => {
      a.sky('#172b4d', '#315b6d', '#e29a5b', '#f6cf8b');
      const x = a.fx;
      const y = a.h * 0.6;
      const s = Math.min(a.w, a.h);
      a.ridge(y + s * 0.18, s * 0.22, 0.55, '#395c56');
      a.ridge(y + s * 0.34, s * 0.18, 0.5, '#173c3c');
      a.glow(x + s * 0.25, y - s * 0.2, s * 0.18, '#fff1b8', 0.9).circle(
        x + s * 0.25,
        y - s * 0.2,
        s * 0.055,
        '#fff7d6'
      );
      a.rect(x - s * 0.46, y - s * 0.28, s * 0.92, s * 0.52, 'none', {
        stroke: '#fff0c2',
        'stroke-width': 8,
        rx: 8,
      });
      for (let i = 0; i < 8; i += 1) {
        a.rect(x - s * 0.43 + i * s * 0.12, y - s * 0.32, s * 0.055, s * 0.025, '#fff0c2', {
          rx: 3,
        });
        a.rect(x - s * 0.43 + i * s * 0.12, y + s * 0.26, s * 0.055, s * 0.025, '#fff0c2', {
          rx: 3,
        });
      }
    },
  },

  'genre-drama': {
    title: {
      font: 'Bodoni 72',
      weight: 700,
      color: '#fff1df',
      spacing: 220,
      lines: [{ text: 'DRAMA', size: 'fit' }],
    },
    place: 'bottom',
    ink: '#fff1df',
    scene: (a) => {
      a.fill('#390f1d');
      const x = a.fx;
      const y = a.h * 0.52;
      const s = Math.min(a.w, a.h);
      for (let i = 0; i < 12; i += 1)
        a.rect(i * (a.w / 12), 0, a.w / 12 + 1, a.h, i % 2 ? '#6f1d2d' : '#4b1222', {
          opacity: 0.72,
        });
      a.glow(x, y - s * 0.25, s * 0.5, '#ffd89a', 0.42);
      a.poly(
        [
          [x - s * 0.28, y - s * 0.42],
          [x + s * 0.28, y - s * 0.42],
          [x + s * 0.4, y + s * 0.38],
          [x - s * 0.4, y + s * 0.38],
        ],
        '#ffdf9e',
        { opacity: 0.13 }
      );
      a.group(
        { transform: `translate(${x} ${y + s * 0.18})`, filter: a.shadow(8, 12, 10, 0.5) },
        () => {
          a.rect(-s * 0.15, -s * 0.18, s * 0.3, s * 0.12, '#d89b62', { rx: 8 });
          a.rect(-s * 0.17, -s * 0.34, s * 0.34, s * 0.18, '#b97545', { rx: 10 });
          a.stroke(
            `M${-s * 0.12} ${-s * 0.05}V${s * 0.28}M${s * 0.12} ${-s * 0.05}V${s * 0.28}`,
            '#d89b62',
            12
          );
        }
      );
      a.shade(a.h * 0.76, a.h, '#240912', 0.9);
    },
  },

  'genre-comedy': {
    title: {
      font: 'Marker Felt',
      weight: 700,
      color: '#3c2350',
      tilt: -3,
      lines: [{ text: 'COMEDY', size: 'fit' }],
    },
    place: 'top',
    ink: '#3c2350',
    scene: (a) => {
      a.fill('#f6c85f');
      const x = a.fx;
      const y = a.h * 0.58;
      const s = Math.min(a.w, a.h);
      const colors = ['#ef6a88', '#62c6b5', '#8ecae6', '#fff4d6'];
      for (let i = 0; i < 28; i += 1)
        a.rect(a.next() * a.w, a.next() * a.h, 10, 24, colors[i % colors.length], {
          rx: 3,
          transform: `rotate(${a.between(0, 180)} ${a.next() * a.w} ${a.next() * a.h})`,
          opacity: 0.65,
        });
      for (const side of [-1, 1]) {
        const cx = x + side * s * 0.18;
        a.circle(cx, y, s * 0.22, side < 0 ? '#fff4d6' : '#ef8da0', {
          stroke: '#3c2350',
          'stroke-width': 7,
        });
        a.circle(cx - s * 0.07, y - s * 0.05, s * 0.018, '#3c2350');
        a.circle(cx + s * 0.07, y - s * 0.05, s * 0.018, '#3c2350');
        a.stroke(
          `M${cx - s * 0.1} ${y + s * 0.05}Q${cx} ${y + s * 0.17} ${cx + s * 0.1} ${y + s * 0.05}`,
          '#3c2350',
          8,
          { 'stroke-linecap': 'round' }
        );
      }
      a.vignette(0.25, '#7b4b27');
    },
  },

  'genre-sci-fi': {
    title: {
      font: 'Futura',
      weight: 700,
      color: '#d8fbff',
      spacing: 300,
      lines: [{ text: 'SCI-FI', size: 'fit' }],
    },
    place: 'top',
    ink: '#d8fbff',
    scene: (a) => {
      a.fill('#071a2b').stars(180, a.h, '#d8fbff', 2.4);
      const x = a.fx;
      const y = a.h * 0.59;
      const s = Math.min(a.w, a.h);
      a.glow(x, y, s * 0.5, '#3bc8d8', 0.35);
      a.circle(
        x,
        y,
        s * 0.22,
        a.rad([
          [0, '#b8f4ee'],
          [0.35, '#3b8f9f'],
          [1, '#102c4a'],
        ])
      );
      a.group({ transform: `translate(${x} ${y}) rotate(-16) scale(1 0.32)` }, () => {
        a.circle(0, 0, s * 0.4, 'none', { stroke: '#8ef1eb', 'stroke-width': 14 });
        a.circle(0, 0, s * 0.48, 'none', { stroke: '#527da8', 'stroke-width': 5 });
      });
      for (let i = 0; i < 3; i += 1) {
        const angle = i * 2.1 + 0.4;
        a.circle(
          x + Math.cos(angle) * s * 0.38,
          y + Math.sin(angle) * s * 0.25,
          s * 0.025,
          '#ffcf56'
        );
      }
      a.vignette(0.55);
    },
  },

  'era-2010s': {
    title: {
      font: 'Rockwell',
      weight: 700,
      color: '#fff0c7',
      leading: 0.12,
      lines: [
        { text: 'THE', size: 0.45, spacing: 260 },
        { text: '2010s', size: 'fit' },
      ],
    },
    place: 'top',
    ink: '#fff0c7',
    scene: (a) => {
      a.fill('#274b4a');
      const x = a.fx;
      const y = a.h * 0.59;
      const s = Math.min(a.w, a.h);
      for (let i = 0; i < 10; i += 1) {
        const px = x + (i - 4.5) * s * 0.085;
        const py = y + Math.sin(i * 0.8) * s * 0.08;
        a.group({ transform: `translate(${px} ${py}) rotate(${i % 2 ? 4 : -4})` }, () => {
          a.rect(-s * 0.035, -s * 0.25, s * 0.07, s * 0.5, i % 2 ? '#e9d8b4' : '#fff0c7', {
            rx: 4,
            filter: a.shadow(3, 6, 5, 0.35),
          });
          a.rect(-s * 0.035, -s * 0.25, s * 0.07, s * 0.09, '#c76b4a');
          a.circle(0, -s * 0.28, s * 0.012, 'none', { stroke: '#fff0c7', 'stroke-width': 3 });
        });
      }
      a.stroke(
        `M${x - s * 0.46} ${y + s * 0.34}Q${x} ${y + s * 0.22} ${x + s * 0.46} ${y + s * 0.34}`,
        '#e9d8b4',
        5
      );
      a.vignette(0.45);
    },
  },

  'era-2020s': {
    title: {
      font: 'DIN Alternate',
      weight: 700,
      color: '#d9f8ff',
      spacing: 160,
      leading: 0.12,
      lines: [
        { text: 'THE', size: 0.45 },
        { text: '2020s', size: 'fit' },
      ],
    },
    place: 'top',
    ink: '#d9f8ff',
    scene: (a) => {
      a.fill('#101a38');
      const x = a.fx;
      const y = a.h * 0.58;
      const s = Math.min(a.w, a.h);
      for (let i = -5; i <= 5; i += 1) {
        a.stroke(`M${x + i * s * 0.1} ${y - s * 0.42}V${y + s * 0.42}`, '#3c6f8f', 2, {
          opacity: 0.45,
        });
        a.stroke(`M${x - s * 0.5} ${y + i * s * 0.08}H${x + s * 0.5}`, '#3c6f8f', 2, {
          opacity: 0.45,
        });
      }
      a.glow(x, y, s * 0.42, '#36d6e7', 0.28);
      a.path(
        `M${x - s * 0.42} ${y + s * 0.2}L${x - s * 0.2} ${y - s * 0.12}L${x} ${y + s * 0.06}L${x + s * 0.2} ${y - s * 0.26}L${x + s * 0.42} ${y - s * 0.04}`,
        'none',
        { stroke: '#62f0e2', 'stroke-width': 10, 'stroke-linejoin': 'round' }
      );
      for (const [px, py] of [
        [x - s * 0.42, y + s * 0.2],
        [x - s * 0.2, y - s * 0.12],
        [x, y + s * 0.06],
        [x + s * 0.2, y - s * 0.26],
        [x + s * 0.42, y - s * 0.04],
      ])
        a.circle(px, py, s * 0.025, '#fff4a8');
      a.vignette(0.5);
    },
  },

  'era-new-century': {
    title: {
      font: 'Copperplate',
      weight: 700,
      color: '#fff0c7',
      align: 'left',
      leading: 0.14,
      lines: [
        { text: 'NEW', size: 0.72, spacing: 220 },
        { text: 'CENTURY', size: 'fit' },
      ],
    },
    place: 'top',
    ink: '#fff0c7',
    scene: (a) => {
      a.sky('#1d2945', '#465a78', '#c47c5c', '#edbd7a');
      const x = a.fx;
      const y = a.h * 0.62;
      const s = Math.min(a.w, a.h);
      a.circle(x + s * 0.28, y - s * 0.35, s * 0.09, '#fff0c7');
      a.stroke(`M${x - s * 0.48} ${y + s * 0.2}H${x + s * 0.48}`, '#fff0c7', 7);
      for (let i = 0; i < 7; i += 1) {
        const px = x + (i - 3) * s * 0.15;
        const height = s * (0.12 + (i % 3) * 0.07);
        a.stroke(`M${px} ${y + s * 0.2}V${y + s * 0.2 - height}`, '#fff0c7', 5);
        a.circle(px, y + s * 0.2, s * 0.025, i === 0 ? '#ef6a88' : '#fff0c7');
        if (i === 0 || i === 6)
          a.poly(
            [
              [px, y + s * 0.2 - height],
              [px + s * 0.11, y + s * 0.16 - height],
              [px, y + s * 0.1 - height],
            ],
            i === 0 ? '#ef6a88' : '#62c6b5'
          );
      }
      a.ridge(y + s * 0.42, s * 0.14, 0.5, '#17243a');
    },
  },

  'by-genre': {
    title: {
      font: 'Avenir Next',
      weight: 800,
      color: '#fff5d6',
      align: 'left',
      leading: 0.12,
      lines: [
        { text: 'BY', size: 0.55, spacing: 240 },
        { text: 'GENRE', size: 'fit' },
      ],
    },
    place: 'top',
    ink: '#fff5d6',
    scene: (a) => {
      a.fill('#263b35');
      const x = a.fx;
      const y = a.h * 0.58;
      const s = Math.min(a.w, a.h);
      a.rect(x - s * 0.035, y - s * 0.38, s * 0.07, s * 0.76, '#d8b47a', { rx: 6 });
      const colors = ['#ef6a88', '#ffcf56', '#62c6b5', '#8ecae6'];
      for (let i = 0; i < 4; i += 1) {
        const py = y - s * 0.3 + i * s * 0.18;
        const side = i % 2 ? 1 : -1;
        a.group(
          { transform: `translate(${x} ${py}) scale(${side} 1)`, filter: a.shadow(5, 7, 6, 0.35) },
          () => {
            a.poly(
              [
                [0, -s * 0.065],
                [s * 0.38, -s * 0.065],
                [s * 0.48, 0],
                [s * 0.38, s * 0.065],
                [0, s * 0.065],
              ],
              colors[i]
            );
            a.circle(s * 0.12, 0, s * 0.018, '#263b35');
          }
        );
      }
      a.vignette(0.45);
    },
  },

  'by-decade': {
    title: {
      font: 'PT Mono',
      weight: 700,
      color: '#f4ecff',
      align: 'left',
      leading: 0.14,
      lines: [
        { text: 'BY', size: 0.55 },
        { text: 'DECADE', size: 'fit' },
      ],
    },
    place: 'top',
    ink: '#f4ecff',
    scene: (a) => {
      a.fill('#2d2145');
      const x = a.fx;
      const y = a.h * 0.58;
      const s = Math.min(a.w, a.h);
      const colors = ['#8ecae6', '#ef6a88', '#ffcf56'];
      for (let i = 0; i < 3; i += 1) {
        const px = x + (i - 1) * s * 0.25;
        const py = y + (i % 2) * s * 0.12;
        a.group(
          {
            transform: `translate(${px} ${py}) rotate(${(i - 1) * 8})`,
            filter: a.shadow(8, 12, 10, 0.4),
          },
          () => {
            a.rect(-s * 0.15, -s * 0.24, s * 0.3, s * 0.48, colors[i], { rx: 10 });
            a.rect(-s * 0.11, -s * 0.18, s * 0.22, s * 0.08, '#2d2145', { rx: 4 });
            for (let j = 0; j < 3; j += 1)
              a.rect(-s * 0.1 + j * s * 0.075, s * 0.02, s * 0.05, s * 0.12, '#f4ecff', { rx: 3 });
          }
        );
        a.stroke(
          `M${x} ${y - s * 0.36}Q${px} ${y - s * 0.42} ${px} ${py - s * 0.24}`,
          '#f4ecff',
          4,
          {
            opacity: 0.65,
          }
        );
      }
      a.circle(x, y - s * 0.36, s * 0.04, '#f4ecff');
      a.vignette(0.5);
    },
  },

  'missing-addons': {
    title: {
      font: 'Futura',
      weight: 700,
      color: '#f4ecff',
      leading: 0.14,
      lines: [
        { text: 'THE UNINSTALLED', size: 0.54, spacing: 120 },
        { text: 'REEL', size: 'fit' },
      ],
    },
    place: 'top',
    ink: '#f4ecff',
    scene: (a) => {
      a.fill('#171a26');
      const x = a.fx;
      const y = a.h * 0.6;
      const s = Math.min(a.w, a.h);
      a.circle(x, y, s * 0.34, 'none', { stroke: '#8e9ab8', 'stroke-width': 9 });
      a.circle(x, y, s * 0.1, 'none', { stroke: '#f4ecff', 'stroke-width': 7 });
      for (let i = 0; i < 5; i += 1) {
        const angle = (i / 5) * Math.PI * 2 - Math.PI / 2;
        a.circle(
          x + Math.cos(angle) * s * 0.22,
          y + Math.sin(angle) * s * 0.22,
          s * 0.045,
          i === 0 ? '#171a26' : '#8e9ab8',
          { stroke: '#f4ecff', 'stroke-width': 3 }
        );
      }
      a.stroke(`M${x - s * 0.42} ${y + s * 0.42}L${x + s * 0.42} ${y - s * 0.42}`, '#ef8da0', 10, {
        'stroke-dasharray': '24 18',
      });
      a.vignette(0.5);
    },
  },

  'source-states': {
    title: {
      font: 'DIN Condensed',
      weight: 700,
      color: '#fff0c7',
      leading: 0.12,
      lines: [
        { text: 'THE SLOW AND', size: 0.62, spacing: 120 },
        { text: 'SILENT REEL', size: 'fit' },
      ],
    },
    place: 'top',
    ink: '#fff0c7',
    scene: (a) => {
      a.fill('#102f3a');
      const x = a.fx;
      const y = a.h * 0.58;
      const s = Math.min(a.w, a.h);
      const colors = ['#ffcf56', '#ef8da0', '#8ed8e8', '#d7efb2'];
      for (let i = 0; i < colors.length; i += 1) {
        const py = y + (i - 1.5) * s * 0.17;
        a.circle(x - s * 0.34, py, s * 0.045, colors[i]);
        a.stroke(`M${x - s * 0.24} ${py}H${x + s * 0.38}`, colors[i], 8, {
          'stroke-dasharray': i === 1 ? '10 18' : i === 0 ? '30 14' : 'none',
          opacity: 0.9,
        });
      }
      a.vignette(0.45);
    },
  },

  'older-reel': {
    title: {
      font: 'Rockwell',
      weight: 700,
      color: '#ffe6a7',
      leading: 0.16,
      lines: [
        { text: 'THE OLDER', size: 0.62, spacing: 160 },
        { text: 'REEL', size: 'fit' },
      ],
    },
    place: 'top',
    ink: '#ffe6a7',
    scene: (a) => {
      a.sky('#2b1718', '#5b2c28', '#a85d38', '#d69a5e');
      const x = a.fx;
      const y = a.h * 0.6;
      const s = Math.min(a.w, a.h);
      a.glow(x, y, s * 0.55, '#ffc86b', 0.28);
      a.group(
        { transform: `translate(${x} ${y}) rotate(12)`, filter: a.shadow(14, 20, 16, 0.5) },
        () => {
          a.circle(0, 0, s * 0.36, '#d8b47a', { stroke: '#ffe6a7', 'stroke-width': 10 });
          a.circle(0, 0, s * 0.29, '#5b2c28');
          for (let i = 0; i < 5; i += 1) {
            const angle = (i / 5) * Math.PI * 2 - Math.PI / 2;
            a.circle(Math.cos(angle) * s * 0.18, Math.sin(angle) * s * 0.18, s * 0.075, '#d8b47a');
          }
          a.circle(0, 0, s * 0.045, '#ffe6a7');
        }
      );
      a.path(
        `M${x + s * 0.28} ${y + s * 0.2}Q${x + s * 0.55} ${y + s * 0.38} ${x + s * 0.34} ${a.h}`,
        'none',
        { stroke: '#2b1718', 'stroke-width': s * 0.08 }
      );
      a.shade(a.h * 0.82, a.h, '#2b1718', 0.75);
    },
  },
};
